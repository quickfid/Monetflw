// Нативный адаптер Yandex Cloud Functions (Node.js 22, точка входа: index.handler)
// Без имитации Cloudflare Workers: чистая маршрутизация, авторизация, валидация, логирование и обработка ошибок.
'use strict';

let modulesPromise = null;
const _seenEvents = new Set();
const _lastMenuCmid = new Map();

async function sendSingleMenu(vk, token, peerId, payload, vkOpts) {
  const prevCmid = _lastMenuCmid.get(peerId);
  if (prevCmid) {
    await vk.vkCall(token, 'messages.delete', {
      peer_id: String(peerId),
      cmids: String(prevCmid),
      delete_for_all: '1'
    }, vkOpts).catch(() => {});
  }
  const res = await vk.sendOrEditMessage(token, peerId, payload, vkOpts);
  if (res && res.ok && res.cmid) {
    _lastMenuCmid.set(peerId, res.cmid);
  }
  return res;
}
async function getModules() {
  if (!modulesPromise) {
    modulesPromise = Promise.all([
      import('./config.mjs'),
      import('./auth.mjs'),
      import('./storage.mjs'),
      import('./shopping-service.mjs'),
      import('./vk-api.mjs'),
      import('./catalog.mjs'),
      import('./shop-ui.mjs')
    ]).then(([config, auth, storage, service, vk, catalog, ui]) => ({
      config, auth, storage, service, vk, catalog, ui
    }));
  }
  return modulesPromise;
}

const SECURITY_HEADERS = {
  'X-Content-Type-Options': 'nosniff',
  'X-Frame-Options': 'DENY',
  'Referrer-Policy': 'no-referrer',
  'Cache-Control': 'no-store'
};

function jsonResp(statusCode, payload) {
  return {
    statusCode,
    headers: { 'Content-Type': 'application/json; charset=utf-8', ...SECURITY_HEADERS },
    body: JSON.stringify(payload)
  };
}

function textResp(statusCode, body, contentType = 'text/plain; charset=utf-8') {
  return {
    statusCode,
    headers: { 'Content-Type': contentType, ...SECURITY_HEADERS },
    body: String(body)
  };
}

function buildChecklistPayload(list, cfg, auth, vkId, page = 0) {
  const token = auth.signUserToken(cfg, vkId);
  const shopUrl = cfg.publicFunctionUrl ? `${cfg.publicFunctionUrl}?page=shop&t=${encodeURIComponent(token)}` : '';
  const bought = list.items.filter(i => i.status === 'bought');
  const isShopping = list.items.length > 0 && (list.status === 'sent' || list.status === 'shopping' || list.status === 'partial' || list.status === 'completed');

  const lines = list.items.length
    ? [`🛒 Список покупок (${bought.length}/${list.items.length}):`]
    : ['🛒 Список покупок пуст.\nВыберите продукты по отделам или откройте полную версию:'];
  list.items.forEach(i => {
    const mark = isShopping ? (i.status === 'bought' ? '☑ ' : '☐ ') : '• ';
    lines.push(`${mark}${i.name}${i.qty ? ' — ' + i.qty : ''}`);
  });

  const buttons = [];
  const perPage = 6;
  const totalPages = Math.max(1, Math.ceil(list.items.length / perPage));
  const safePage = Math.max(0, Math.min(page, totalPages - 1));

  if (list.items.length > 0 && isShopping) {
    // Кнопки отметки отдельных позиций с пагинацией (влезают ВСЕ позиции, сколько бы их ни было)
    const start = safePage * perPage;
    const slice = list.items.slice(start, start + perPage);
    for (let i = 0; i < slice.length; i += 2) {
      const row = [];
      for (let j = i; j < Math.min(i + 2, slice.length); j++) {
        const isBought = slice[j].status === 'bought';
        const mark = isBought ? '☑' : '☐';
        row.push({
          action: { type: 'callback', label: clipBtn(`${mark} ${slice[j].name}`, 13), payload: JSON.stringify({ shop: `buy:${slice[j].id}:${safePage}` }) },
          color: isBought ? 'positive' : 'secondary'
        });
      }
      buttons.push(row);
    }
    if (totalPages > 1) {
      const pRow = [];
      if (safePage > 0) pRow.push({ action: { type: 'callback', label: '⬅️ Пред.', payload: JSON.stringify({ shop: `cart:${safePage - 1}` }) }, color: 'secondary' });
      if (safePage < totalPages - 1) pRow.push({ action: { type: 'callback', label: `Ещё (${safePage + 2}/${totalPages}) ➡️`, payload: JSON.stringify({ shop: `cart:${safePage + 1}` }) }, color: 'secondary' });
      if (pRow.length) buttons.push(pRow);
    }
  }
  if (isShopping) {
    const ctrlRow = [
      { action: { type: 'callback', label: '✅ Всё купил', payload: JSON.stringify({ shop: 'done' }) }, color: 'positive' }
    ];
    if (shopUrl) {
      ctrlRow.push({ action: { type: 'open_link', link: shopUrl, label: '📱 Полная' } });
    }
    buttons.push(ctrlRow);
  } else {
    const row1 = [];
    if (shopUrl) row1.push({ action: { type: 'open_link', link: shopUrl, label: '📱 Полная' } });
    row1.push({ action: { type: 'callback', label: '📋 Отделы', payload: JSON.stringify({ shop: 'cats:0' }) }, color: 'primary' });
    buttons.push(row1);

    if (list.items.length > 0) {
      buttons.push([
        { action: { type: 'callback', label: '📨 Отправить', payload: JSON.stringify({ shop: 'send' }) }, color: 'positive' },
        { action: { type: 'callback', label: '🧹 Очистить', payload: JSON.stringify({ shop: 'clear' }) }, color: 'negative' }
      ]);
    } else {
      buttons.push([
        { action: { type: 'callback', label: '🧺 Базовый', payload: JSON.stringify({ shop: 'basic' }) }, color: 'secondary' },
        { action: { type: 'callback', label: '🔁 Прошлый', payload: JSON.stringify({ shop: 'repeat' }) }, color: 'secondary' }
      ]);
    }
  }
  return { text: lines.join('\n'), keyboard: { inline: true, buttons } };
}

function userNameById(cfg, id) {
  const numId = Number(id);
  const byMap = cfg && cfg.allowedUsers && typeof cfg.allowedUsers.get === 'function'
    ? cfg.allowedUsers.get(numId)
    : null;
  if (byMap && byMap.name) return byMap.name;
  const byArr = Array.isArray(cfg && cfg.users) ? cfg.users.find(x => Number(x.vkId) === numId) : null;
  return (byArr && byArr.name) || 'Партнёр';
}

function clipBtn(str, max = 13) {
  const s = String(str || '').trim();
  return s.length > max ? s.slice(0, max - 1).trimEnd() + '…' : s;
}

function shortCatLabel(cat, idx) {
  const exactMap = {
    1: '🥬 Овощи',
    2: '🥛 Молочка',
    3: '🥩 Мясо',
    4: '🐟 Рыба',
    5: '🥖 Хлеб',
    6: '🌾 Бакалея',
    7: '🥫 Соусы',
    8: '🍫 Сладости',
    9: '🥤 Напитки',
    10: '🥗 Готовое',
    11: '🐱 Зоо',
    12: '🧻 Химия'
  };
  return exactMap[cat.num] || clipBtn(`${cat.icon || ''} ${cat.name || `Отдел ${idx + 1}`}`, 12);
}

function buildCategoriesPayload(catalog, page = 0, list = { items: [] }, cfg = null, auth = null, vkId = 0) {
  const perPage = 6;
  const totalPages = Math.max(1, Math.ceil(catalog.length / perPage));
  const safePage = Math.max(0, Math.min(page, totalPages - 1));
  const start = safePage * perPage;
  const slice = catalog.slice(start, start + perPage);
  const buttons = [];
  for (let i = 0; i < slice.length; i += 2) {
    const row = [];
    for (let j = i; j < Math.min(i + 2, slice.length); j++) {
      const idx = start + j;
      row.push({
        action: { type: 'callback', label: shortCatLabel(slice[j], idx), payload: JSON.stringify({ shop: `cat:${idx}:0` }) },
        color: 'primary'
      });
    }
    buttons.push(row);
  }
  const nav = [];
  if (safePage > 0) {
    nav.push({ action: { type: 'callback', label: '⬅️ 1–6', payload: JSON.stringify({ shop: `cats:${safePage - 1}` }) }, color: 'secondary' });
  } else if (start + perPage < catalog.length) {
    nav.push({ action: { type: 'callback', label: 'Ещё 7–12 ➡️', payload: JSON.stringify({ shop: `cats:${safePage + 1}` }) }, color: 'secondary' });
  }
  nav.push({ action: { type: 'callback', label: '🧺 Базовый', payload: JSON.stringify({ shop: 'basic' }) }, color: 'secondary' });
  buttons.push(nav);

  const items = (list && list.items) ? list.items : [];
  const count = items.length;
  const bottom = [
    { action: { type: 'callback', label: count > 0 ? `🛒 Корзина (${count})` : '🛒 Корзина', payload: JSON.stringify({ shop: 'home' }) }, color: 'positive' }
  ];
  if (cfg && auth && vkId && cfg.publicFunctionUrl) {
    const token = auth.signUserToken(cfg, vkId);
    const shopUrl = `${cfg.publicFunctionUrl}?page=shop&t=${encodeURIComponent(token)}`;
    bottom.push({ action: { type: 'open_link', link: shopUrl, label: '📱 Полная' } });
  }
  buttons.push(bottom);

  const lines = count > 0
    ? [`🛒 Список покупок • ${count} поз.`, `Выберите отдел (${safePage + 1}/${totalPages}):`]
    : [`🛒 Список покупок`, `Выберите отдел (${safePage + 1}/${totalPages}):`];
  if (count > 0) {
    const preview = items.slice(-3).map(i => `• ${i.name}${i.qty ? ' — ' + i.qty : ''}`);
    if (count > 3) preview.unshift(`… и ещё ${count - 3}`);
    lines.push('', ...preview);
  }
  return { text: lines.join('\n'), keyboard: { inline: true, buttons } };
}

function buildCategoryItemsPayload(catalog, catIdx, page = 0) {
  const cat = catalog[catIdx] || catalog[0];
  const catTitle = cat.name || cat.title || 'Отдел';
  const perPage = 6;
  const totalPages = Math.max(1, Math.ceil(cat.items.length / perPage));
  const safePage = Math.max(0, Math.min(page, totalPages - 1));
  const start = safePage * perPage;
  const slice = cat.items.slice(start, start + perPage);
  const buttons = [];
  for (let i = 0; i < slice.length; i += 2) {
    const row = [];
    for (let j = i; j < Math.min(i + 2, slice.length); j++) {
      const itemIdx = start + j;
      const it = slice[j];
      const name = typeof it === 'string' ? it : (it.n || it.name || 'Товар');
      const hasQtyChoices = typeof it === 'object' && Array.isArray(it.q) && it.q.length > 1;
      row.push({
        action: { type: 'callback', label: clipBtn(name, 13), payload: JSON.stringify({ shop: hasQtyChoices ? `pick:${catIdx}:${itemIdx}:${safePage}` : `add:${catIdx}:${itemIdx}` }) },
        color: 'secondary'
      });
    }
    buttons.push(row);
  }
  if (totalPages > 1) {
    const pgRow = [];
    if (safePage > 0) pgRow.push({ action: { type: 'callback', label: '⬅️ Назад', payload: JSON.stringify({ shop: `cat:${catIdx}:${safePage - 1}` }) }, color: 'secondary' });
    if (safePage < totalPages - 1) pgRow.push({ action: { type: 'callback', label: 'Далее ➡️', payload: JSON.stringify({ shop: `cat:${catIdx}:${safePage + 1}` }) }, color: 'secondary' });
    if (pgRow.length) buttons.push(pgRow);
  }
  buttons.push([
    { action: { type: 'callback', label: '📋 Отделы', payload: JSON.stringify({ shop: 'cats:0' }) }, color: 'primary' },
    { action: { type: 'callback', label: '🛒 Корзина', payload: JSON.stringify({ shop: 'home' }) }, color: 'positive' }
  ]);
  const pgNote = totalPages > 1 ? ` (${safePage + 1}/${totalPages})` : '';
  return { text: `${cat.icon || ''} ${catTitle}${pgNote}\nВыберите товар:`.trim(), keyboard: { inline: true, buttons } };
}

function buildQtyPickerPayload(catalog, catIdx, itemIdx, returnPage = 0) {
  const cat = catalog[catIdx] || catalog[0];
  const it = cat.items[itemIdx] || {};
  const name = typeof it === 'string' ? it : (it.n || it.name || 'Товар');
  const qtys = Array.isArray(it.q) && it.q.length ? it.q : ['1 шт'];
  const buttons = [];
  for (let i = 0; i < qtys.length; i += 2) {
    const row = [];
    for (let j = i; j < Math.min(i + 2, qtys.length); j++) {
      row.push({
        action: { type: 'callback', label: qtys[j].slice(0, 40), payload: JSON.stringify({ shop: `addq:${catIdx}:${itemIdx}:${j}:${returnPage}` }) },
        color: 'primary'
      });
    }
    buttons.push(row);
  }
  buttons.push([
    { action: { type: 'callback', label: '⬅️ К отделу', payload: JSON.stringify({ shop: `cat:${catIdx}:${returnPage}` }) }, color: 'secondary' },
    { action: { type: 'callback', label: '🛒 Корзина', payload: JSON.stringify({ shop: 'home' }) }, color: 'positive' }
  ]);
  return { text: `⚖️ ${name} — выберите вес / фасовку:`, keyboard: { inline: true, buttons } };
}

// Память последних реплик для YandexGPT (по peerId, живёт в тёплом инстансе функции)
const aiHistoryMap = new Map();
// Трекер сообщений бота для авто-подчистки после долгой паузы (> 3 часов)
const botMessagesMap = new Map(); // peerId -> { lastAt: number, cmids: number[] }
let budgetSummaryCache = { ts: 0, text: '' };

function trackBotMessage(peerId, cmid) {
  if (!cmid) return;
  const key = String(peerId);
  const entry = botMessagesMap.get(key) || { lastAt: Date.now(), cmids: [] };
  entry.lastAt = Date.now();
  entry.cmids.push(Number(cmid));
  if (entry.cmids.length > 40) entry.cmids.splice(0, entry.cmids.length - 40);
  botMessagesMap.set(key, entry);
}

async function cleanupOldBotMessagesIfIdle(vkMod, vkToken, peerId, vkOpts, force = false) {
  const key = String(peerId);
  const entry = botMessagesMap.get(key);
  if (!entry || !entry.cmids.length) return;
  const idleMs = Date.now() - entry.lastAt;
  // Если пауза больше 3 часов (или вызвано принудительно) — подчищаем старые сообщения бота
  if (!force && idleMs < 3 * 60 * 60 * 1000) return;
  const toDelete = entry.cmids.slice();
  entry.cmids = [];
  entry.lastAt = Date.now();
  await vkMod.vkCall(vkToken, 'messages.delete', {
    peer_id: peerId,
    cmids: toDelete.join(','),
    delete_for_all: 1
  }, vkOpts).catch(() => {});
}

function pushAiHistory(peerId, role, text) {
  const key = String(peerId);
  const list = aiHistoryMap.get(key) || [];
  list.push({ role, text: String(text || '').slice(0, 1000) });
  if (list.length > 12) list.splice(0, list.length - 12);
  aiHistoryMap.set(key, list);
  return list;
}

function getAiHistory(peerId) {
  return (aiHistoryMap.get(String(peerId)) || []).slice(-12);
}

async function createApp(env = process.env, deps = {}) {
  const m = await getModules();
  const cfg = m.config.loadConfig(env);
  const storage = deps.storage || m.storage.createStorage(cfg, deps.fetchImpl);
  const service = new m.service.ShoppingService(cfg, storage);
  const vkOpts = deps.fetchImpl ? { fetchImpl: deps.fetchImpl } : {};

  async function handleHttp(event, context = {}) {
    const reqId = (context && context.requestId) || `req-${Date.now()}`;
    const method = String(event.httpMethod || 'GET').toUpperCase();
    const q = event.queryStringParameters || {};
    const headers = Object.fromEntries(Object.entries(event.headers || {}).map(([k, v]) => [k.toLowerCase(), v]));
    const rawBody = event.body
      ? (event.isBase64Encoded ? Buffer.from(event.body, 'base64').toString('utf8') : String(event.body))
      : '';

    if (Buffer.byteLength(rawBody, 'utf8') > cfg.maxBodyBytes) {
      return jsonResp(413, { ok: false, error: 'payload_too_large', requestId: reqId });
    }

    const clientKey = headers['x-forwarded-for'] || 'unknown';
    if (!m.auth.checkRateLimit(cfg, clientKey)) {
      return jsonResp(429, { ok: false, error: 'rate_limit_exceeded', requestId: reqId });
    }

    // 1. GET ?page=shop — мобильный веб-интерфейс (только по подписанному токену)
    if (method === 'GET' && q.page === 'shop') {
      const authUser = m.auth.verifyUserToken(cfg, q.t);
      if (!authUser) return textResp(403, 'Доступ запрещён. Откройте список по кнопке в VK-боте.');
      const state = await service.getState();
      const partnerId = m.config.getPartnerId(cfg, authUser.vkId);
      const partner = cfg.allowedUsers.get(partnerId);
      const html = m.ui.renderShopHtml({
        catalog: m.catalog.PRODUCT_CATALOG,
        basicPack: m.catalog.BASIC_WEEKLY_PACK,
        initialState: state,
        userToken: q.t,
        userName: authUser.user.name,
        partnerName: partner ? partner.name : 'Партнёр'
      });
      return {
        statusCode: 200,
        headers: {
          'Content-Type': 'text/html; charset=utf-8',
          'Content-Security-Policy': "default-src 'self' 'unsafe-inline'; connect-src 'self'; img-src 'self' data:; frame-ancestors 'none'",
          ...SECURITY_HEADERS
        },
        body: html
      };
    }

    // 2. GET/POST ?api=shop — защищённый API списка покупок
    if (q.api === 'shop') {
      const authHeader = String(headers['x-shop-token'] || headers['authorization'] || '');
      const bearer = authHeader.startsWith('Bearer ') ? authHeader.slice(7).trim() : (authHeader.trim() || String(q.t || ''));
      const authUser = m.auth.verifyUserToken(cfg, bearer);
      if (!authUser) return jsonResp(401, { ok: false, error: 'unauthorized', requestId: reqId });

      if (method === 'GET') {
        const state = await service.getState();
        return jsonResp(200, {
          ok: true,
          version: state.version,
          status: state.activeList.status,
          items: state.activeList.items
        });
      }

      if (method === 'POST') {
        let body;
        try { body = JSON.parse(rawBody || '{}'); } catch { return jsonResp(400, { ok: false, error: 'invalid_json', requestId: reqId }); }
        const action = String(body.action || '');

        if (action === 'sync') {
          const prevSt = await service.getState();
          const prevIds = new Set((prevSt.activeList.items || []).map(i => i.id));
          const res = await service.syncFromClient(authUser.vkId, {
            items: body.items,
            deletedIds: body.deletedIds,
            baseVersion: Number(body.baseVersion) || 0
          });
          if (!res.ok) return jsonResp(409, { ok: false, error: res.error, requestId: reqId });
          // Если список уже в магазине и кто-то докинул новые товары — уведомляем покупателя в VK
          const active = res.state.activeList;
          const isShopping = active.status === 'sent' || active.status === 'shopping' || active.status === 'partial';
          if (isShopping) {
            const added = (active.items || []).filter(i => !prevIds.has(i.id));
            if (added.length > 0) {
              const buyers = Array.isArray(active.buyerIds) && active.buyerIds.length ? active.buyerIds : (active.recipientId ? [active.recipientId] : []);
              const actorName = userNameById(cfg, authUser.vkId);
              const addedText = added.map(i => `${i.name}${i.qty ? ' — ' + i.qty : ''}`).join(', ');
              for (const bId of buyers) {
                if (bId && bId !== authUser.vkId) {
                  await m.vk.sendOrEditMessage(cfg.vkToken, bId, {
                    text: `➕ ${actorName} добавил(а) в список: ${addedText}`,
                    idempotencyKey: `add_live:${res.state.version}:${bId}`
                  }, vkOpts).catch(() => {});
                }
              }
            }
          }
          return jsonResp(200, { ok: true, version: res.state.version, items: res.state.activeList.items, status: res.state.activeList.status });
        }
        if (action === 'clear') {
          const res = await service.clearList(authUser.vkId);
          return jsonResp(200, { ok: true, version: res.state.version, items: res.state.activeList.items });
        }
        if (action === 'clearBought') {
          const res = await service.clearBought(authUser.vkId);
          return jsonResp(200, { ok: true, version: res.state.version, items: res.state.activeList.items });
        }
        if (action === 'complete') {
          const res = await service.completeShopping(authUser.vkId);
          if (res.ok && res.partnerId) {
            const note = res.missing.length
              ? `✅ Покупки завершены (${res.boughtEffective}/${res.total}). Не нашлось: ${res.missing.map(x => x.name).join(', ')}`
              : `✅ Всё куплено по списку (${res.boughtEffective}/${res.total})!`;
            const pRes = await m.vk.sendOrEditMessage(cfg.vkToken, res.partnerId, {
              text: note,
              idempotencyKey: `done_web:${res.state.version}`
            }, vkOpts);
            if (!pRes.ok) await service.enqueueNotification(res.partnerId, note);
          }
          return jsonResp(200, { ok: true, version: res.state.version, items: res.state.activeList.items, status: res.state.activeList.status });
        }
        if (action === 'recordReceipt') {
          const sum = String(body.sum || '').replace(/\s+/g, '').replace(',', '.');
          if (!/^\d+(\.\d{1,2})?$/.test(sum)) return jsonResp(400, { ok: false, error: 'invalid_sum' });
          if (cfg.gasUrl) {
            const fetchImpl = deps.fetchImpl || globalThis.fetch;
            await fetchImpl(cfg.gasUrl, {
              method: 'POST',
              headers: { 'Content-Type': 'application/json' },
              body: JSON.stringify({ type: 'message_new', object: { message: { peer_id: authUser.vkId, from_id: authUser.vkId, text: `Продукты ${sum} Магазин` } } }),
              redirect: 'follow'
            }).catch(() => {});
          }
          return jsonResp(200, { ok: true, recorded: sum });
        }
        if (action === 'repeat') {
          const res = await service.repeatLastList(authUser.vkId);
          if (res.empty) return jsonResp(404, { ok: false, error: 'no_previous_list' });
          return jsonResp(200, { ok: true, version: res.state.version, items: res.state.activeList.items });
        }
        if (action === 'send') {
          const target = ['partner', 'self', 'both'].includes(body.target) ? body.target : 'partner';
          const prep = await service.prepareSend(authUser.vkId, target);
          if (!prep.ok || prep.error) return jsonResp(400, { ok: false, error: prep.error || 'send_failed' });
          const recipients = Array.isArray(prep.recipientIds) && prep.recipientIds.length ? prep.recipientIds : [prep.recipientId];
          let lastCmid = 0;
          for (const rId of recipients) {
            const msg = buildChecklistPayload(prep.listSnapshot, cfg, m.auth, rId);
            const vkRes = await m.vk.sendOrEditMessage(cfg.vkToken, rId, {
              ...msg,
              idempotencyKey: `send:${prep.listSnapshot.id}:${prep.state.version}:${rId}`
            }, vkOpts);
            if (!vkRes.ok) {
              await service.enqueueNotification(rId, msg.text);
              return jsonResp(502, { ok: false, error: 'vk_delivery_failed', retryable: vkRes.retryable, requestId: reqId });
            }
            lastCmid = vkRes.cmid || lastCmid;
          }
          if (target === 'partner' && authUser.vkId && authUser.vkId !== prep.recipientId) {
            const pName = userNameById(cfg, prep.recipientId);
            const selfMsg = buildChecklistPayload(prep.listSnapshot, cfg, m.auth, authUser.vkId);
            await m.vk.sendOrEditMessage(cfg.vkToken, authUser.vkId, {
              ...selfMsg,
              text: `📨 Список (${prep.listSnapshot.items.length} поз.) отправлен: ${pName}\n\n${selfMsg.text}`,
              idempotencyKey: `send_self:${prep.listSnapshot.id}:${prep.state.version}`
            }, vkOpts).catch(() => {});
          }
          return jsonResp(200, { ok: true, version: prep.state.version, delivered: true, target, cmid: lastCmid });
        }
        return jsonResp(400, { ok: false, error: 'unknown_action', requestId: reqId });
      }
      return jsonResp(405, { ok: false, error: 'method_not_allowed' });
    }

    // 3. POST / — VK Callback API
    if (method === 'POST') {
      let data;
      try { data = JSON.parse(rawBody || '{}'); } catch { return textResp(400, 'invalid_json'); }

      if (data.type === 'confirmation') {
        return textResp(200, cfg.vkConfirmation || 'not_configured');
      }
      if (cfg.vkSecret && !m.auth.constantTimeEqual(data.secret, cfg.vkSecret)) {
        return textResp(403, 'invalid_secret');
      }

      // Быстрая дедупликация Callback API событий (без лишнего round-trip в GAS)
      if (data.event_id) {
        const eid = String(data.event_id);
        if (cfg.storageBackend === 'gas') {
          if (_seenEvents.has(eid)) return textResp(200, 'ok');
          _seenEvents.add(eid);
          if (_seenEvents.size > 500) _seenEvents.delete(_seenEvents.values().next().value);
        } else {
          const dedup = await service.markEventProcessed(eid);
          if (dedup.duplicate) return textResp(200, 'ok');
        }
      }

      if (data.type === 'message_event') {
        const ev = data.object || {};
        const userId = Number(ev.user_id || 0);
        const peerId = Number(ev.peer_id || userId);
        if (!m.auth.isAllowedUser(cfg, userId)) return textResp(200, 'ok');

        let pl = {};
        try { pl = typeof ev.payload === 'string' ? JSON.parse(ev.payload) : (ev.payload || {}); } catch {}
        const act = String(pl.shop || '');

        if (act === 'home' || act.startsWith('cart:')) {
          const page = act.startsWith('cart:') ? Number(act.split(':')[1] || 0) : 0;
          const st = await service.getState();
          const msg = buildChecklistPayload(st.activeList, cfg, m.auth, userId, page);
          await Promise.all([
            m.vk.vkCall(cfg.vkToken, 'messages.sendMessageEventAnswer', {
              event_id: String(ev.event_id || ''), user_id: String(userId), peer_id: String(peerId)
            }, vkOpts),
            m.vk.sendOrEditMessage(cfg.vkToken, peerId, { ...msg, cmid: ev.conversation_message_id }, vkOpts)
          ]);
          return textResp(200, 'ok');
        }

        if (act.startsWith('cats:')) {
          const page = Number(act.split(':')[1] || 0);
          const st = await service.getState();
          const msg = buildCategoriesPayload(m.catalog.PRODUCT_CATALOG, page, st.activeList, cfg, m.auth, userId);
          await Promise.all([
            m.vk.vkCall(cfg.vkToken, 'messages.sendMessageEventAnswer', {
              event_id: String(ev.event_id || ''), user_id: String(userId), peer_id: String(peerId)
            }, vkOpts),
            m.vk.sendOrEditMessage(cfg.vkToken, peerId, { ...msg, cmid: ev.conversation_message_id }, vkOpts)
          ]);
          return textResp(200, 'ok');
        }

        if (act.startsWith('pick:')) {
          const [, ci, ii, pg] = act.split(':');
          const msg = buildQtyPickerPayload(m.catalog.PRODUCT_CATALOG, Number(ci || 0), Number(ii || 0), Number(pg || 0));
          await Promise.all([
            m.vk.vkCall(cfg.vkToken, 'messages.sendMessageEventAnswer', {
              event_id: String(ev.event_id || ''), user_id: String(userId), peer_id: String(peerId)
            }, vkOpts),
            m.vk.sendOrEditMessage(cfg.vkToken, peerId, { ...msg, cmid: ev.conversation_message_id }, vkOpts)
          ]);
          return textResp(200, 'ok');
        }

        if (act.startsWith('addq:')) {
          const [, ci, ii, qi, pg] = act.split(':');
          const cat = m.catalog.PRODUCT_CATALOG[Number(ci || 0)];
          const raw = cat && cat.items[Number(ii || 0)];
          const name = typeof raw === 'string' ? raw : (raw && (raw.n || raw.name));
          const qty = (raw && Array.isArray(raw.q) && raw.q[Number(qi || 0)]) || '';
          if (name) await service.addItem(userId, { name, qty, category: cat.name || 'other' });
          const msg = buildCategoryItemsPayload(m.catalog.PRODUCT_CATALOG, Number(ci || 0), Number(pg || 0));
          await Promise.all([
            m.vk.vkCall(cfg.vkToken, 'messages.sendMessageEventAnswer', {
              event_id: String(ev.event_id || ''), user_id: String(userId), peer_id: String(peerId),
              event_data: JSON.stringify({ type: 'show_snackbar', text: name ? `✓ В корзине: ${name}${qty ? ' — ' + qty : ''}` : 'Ошибка' })
            }, vkOpts),
            m.vk.sendOrEditMessage(cfg.vkToken, peerId, { ...msg, cmid: ev.conversation_message_id }, vkOpts)
          ]);
          return textResp(200, 'ok');
        }

        if (act.startsWith('cat:')) {
          const [, ci, pg] = act.split(':');
          const msg = buildCategoryItemsPayload(m.catalog.PRODUCT_CATALOG, Number(ci || 0), Number(pg || 0));
          await Promise.all([
            m.vk.vkCall(cfg.vkToken, 'messages.sendMessageEventAnswer', {
              event_id: String(ev.event_id || ''), user_id: String(userId), peer_id: String(peerId)
            }, vkOpts),
            m.vk.sendOrEditMessage(cfg.vkToken, peerId, { ...msg, cmid: ev.conversation_message_id }, vkOpts)
          ]);
          return textResp(200, 'ok');
        }

        if (act.startsWith('add:')) {
          const [, ci, ii] = act.split(':');
          const cat = m.catalog.PRODUCT_CATALOG[Number(ci || 0)];
          const raw = cat && cat.items[Number(ii || 0)];
          const name = typeof raw === 'string' ? raw : (raw && (raw.n || raw.name));
          const qty = typeof raw === 'object' && raw ? ((Array.isArray(raw.q) && raw.q[0]) || raw.qty || '') : '';
          if (name) await service.addItem(userId, { name, qty, category: cat.name || 'other' });
          await m.vk.vkCall(cfg.vkToken, 'messages.sendMessageEventAnswer', {
            event_id: String(ev.event_id || ''), user_id: String(userId), peer_id: String(peerId),
            event_data: JSON.stringify({ type: 'show_snackbar', text: name ? `✅ В корзине: ${name}${qty ? ' (' + qty + ')' : ''}` : 'Ошибка' })
          }, vkOpts);
          return textResp(200, 'ok');
        }

        if (act === 'basic') {
          const cur = await service.getState();
          const now = Date.now();
          const existing = new Set(cur.activeList.items.map(i => i.name.toLowerCase()));
          const mergedItems = [...cur.activeList.items];
          for (const raw of m.catalog.BASIC_WEEKLY_PACK) {
            const str = typeof raw === 'string' ? raw : `${raw.name}${raw.qty ? ' — ' + raw.qty : ''}`;
            const [pName, pQty = ''] = str.split('—').map(s => s.trim());
            if (pName && !existing.has(pName.toLowerCase())) {
              existing.add(pName.toLowerCase());
              mergedItems.push({
                id: require('node:crypto').randomUUID(),
                name: pName,
                qty: pQty,
                category: 'basic',
                status: 'pending',
                addedBy: userId,
                createdAt: now,
                updatedAt: now,
                qtyUpdatedAt: now,
                statusUpdatedAt: now
              });
            }
          }
          const res = await service.syncFromClient(userId, { baseVersion: cur.version, items: mergedItems });
          await m.vk.vkCall(cfg.vkToken, 'messages.sendMessageEventAnswer', {
            event_id: String(ev.event_id || ''), user_id: String(userId), peer_id: String(peerId),
            event_data: JSON.stringify({ type: 'show_snackbar', text: '🧺 Базовый набор добавлен!' })
          }, vkOpts);
          const msg = buildChecklistPayload((res.state || cur).activeList, cfg, m.auth, userId);
          await m.vk.sendOrEditMessage(cfg.vkToken, peerId, { ...msg, cmid: ev.conversation_message_id }, vkOpts);
          return textResp(200, 'ok');
        }

        if (act === 'clear') {
          const res = await service.clearList(userId);
          await m.vk.vkCall(cfg.vkToken, 'messages.sendMessageEventAnswer', {
            event_id: String(ev.event_id || ''), user_id: String(userId), peer_id: String(peerId),
            event_data: JSON.stringify({ type: 'show_snackbar', text: '🧹 Список очищен' })
          }, vkOpts);
          if (res.ok && res.state) {
            const msg = buildCategoriesPayload(m.catalog.PRODUCT_CATALOG, 0, res.state.activeList, cfg, m.auth, userId);
            await m.vk.sendOrEditMessage(cfg.vkToken, peerId, { ...msg, cmid: ev.conversation_message_id }, vkOpts);
          }
          return textResp(200, 'ok');
        }

        if (act === 'repeat') {
          const res = await service.repeatLastList(userId);
          await m.vk.vkCall(cfg.vkToken, 'messages.sendMessageEventAnswer', {
            event_id: String(ev.event_id || ''), user_id: String(userId), peer_id: String(peerId),
            event_data: JSON.stringify({ type: 'show_snackbar', text: res.ok ? '🔁 Прошлый список загружен' : 'История пуста' })
          }, vkOpts);
          if (res.ok && res.state) {
            const msg = buildChecklistPayload(res.state.activeList, cfg, m.auth, userId);
            await m.vk.sendOrEditMessage(cfg.vkToken, peerId, { ...msg, cmid: ev.conversation_message_id }, vkOpts);
          }
          return textResp(200, 'ok');
        }

        if (act === 'send') {
          const pId = m.config.getPartnerId(cfg, userId);
          const pName = pId ? userNameById(cfg, pId) : 'Партнёру';
          const pickMsg = {
            text: '📨 Кому отправить список покупок?',
            keyboard: {
              inline: true,
              buttons: [
                [
                  { action: { type: 'callback', label: clipBtn(`👤 ${pName}`, 13), payload: JSON.stringify({ shop: 'send_to:partner' }) }, color: 'primary' },
                  { action: { type: 'callback', label: '🙋 Для себя', payload: JSON.stringify({ shop: 'send_to:self' }) }, color: 'positive' }
                ],
                [
                  { action: { type: 'callback', label: '👥 Обоим', payload: JSON.stringify({ shop: 'send_to:both' }) }, color: 'secondary' },
                  { action: { type: 'callback', label: '⬅️ Назад', payload: JSON.stringify({ shop: 'home' }) }, color: 'secondary' }
                ]
              ]
            }
          };
          await Promise.all([
            m.vk.vkCall(cfg.vkToken, 'messages.sendMessageEventAnswer', {
              event_id: String(ev.event_id || ''), user_id: String(userId), peer_id: String(peerId)
            }, vkOpts),
            m.vk.sendOrEditMessage(cfg.vkToken, peerId, { ...pickMsg, cmid: ev.conversation_message_id }, vkOpts)
          ]);
          return textResp(200, 'ok');
        }

        if (act.startsWith('send_to:')) {
          const target = act.split(':')[1] || 'partner';
          const st = await service.getState();
          const cnt = (st.activeList && st.activeList.items) ? st.activeList.items.length : 0;
          const pId = m.config.getPartnerId(cfg, userId);
          const pName = pId ? userNameById(cfg, pId) : 'Партнёру';
          const targetLabel = target === 'self' ? '🙋 Для себя' : target === 'both' ? '👥 Обоим' : `👤 ${pName}`;
          const confMsg = {
            text: `📨 Подтвердите отправку (${cnt} поз.):\nПолучатель: ${targetLabel}`,
            keyboard: {
              inline: true,
              buttons: [
                [
                  { action: { type: 'callback', label: '✅ Отправить', payload: JSON.stringify({ shop: `confirm_send:${target}` }) }, color: 'positive' },
                  { action: { type: 'callback', label: '✏️ Изменить', payload: JSON.stringify({ shop: 'send' }) }, color: 'secondary' }
                ],
                [
                  { action: { type: 'callback', label: '🛒 К корзине', payload: JSON.stringify({ shop: 'home' }) }, color: 'secondary' }
                ]
              ]
            }
          };
          await Promise.all([
            m.vk.vkCall(cfg.vkToken, 'messages.sendMessageEventAnswer', {
              event_id: String(ev.event_id || ''), user_id: String(userId), peer_id: String(peerId)
            }, vkOpts),
            m.vk.sendOrEditMessage(cfg.vkToken, peerId, { ...confMsg, cmid: ev.conversation_message_id }, vkOpts)
          ]);
          return textResp(200, 'ok');
        }

        if (act.startsWith('confirm_send:')) {
          const target = act.split(':')[1] || 'partner';
          const prep = await service.prepareSend(userId, target);
          if (prep.ok && Array.isArray(prep.recipientIds)) {
            for (const rId of prep.recipientIds) {
              if (rId !== peerId) {
                const pMsg = buildChecklistPayload(prep.state.activeList, cfg, m.auth, rId);
                await m.vk.sendOrEditMessage(cfg.vkToken, rId, { ...pMsg, idempotencyKey: `send:${data.event_id}:${rId}` }, vkOpts);
              }
            }
          }
          const snack = !prep.ok ? 'Список пуст' : (target === 'self' ? '🙋 Режим покупок включён!' : target === 'both' ? '👥 Отправлено обоим!' : '📨 Список отправлен!');
          const tasks = [
            m.vk.vkCall(cfg.vkToken, 'messages.sendMessageEventAnswer', {
              event_id: String(ev.event_id || ''), user_id: String(userId), peer_id: String(peerId),
              event_data: JSON.stringify({ type: 'show_snackbar', text: snack })
            }, vkOpts)
          ];
          if (prep.ok && prep.state) {
            const msg = buildChecklistPayload(prep.state.activeList, cfg, m.auth, userId);
            tasks.push(m.vk.sendOrEditMessage(cfg.vkToken, peerId, { ...msg, cmid: ev.conversation_message_id }, vkOpts));
          }
          await Promise.all(tasks);
          return textResp(200, 'ok');
        }

        if (act.startsWith('buy:')) {
          const parts = act.split(':');
          const itemId = parts[1];
          const page = Number(parts[2] || 0);
          const res = await service.toggleBought(userId, itemId);
          const allDone = res.ok && res.state && res.state.activeList.items.length > 0 && res.state.activeList.items.every(i => i.status === 'bought');
          const snack = res.notFound
            ? 'Позиция уже удалена'
            : (allDone ? '🎉 Всё куплено! Нажмите «✅ Всё купил»' : (res.item && res.item.status === 'bought' ? '☑ Отмечено купленным' : '☐ Возвращено в список'));
          const tasks = [
            m.vk.vkCall(cfg.vkToken, 'messages.sendMessageEventAnswer', {
              event_id: String(ev.event_id || ''), user_id: String(userId), peer_id: String(peerId),
              event_data: JSON.stringify({ type: 'show_snackbar', text: snack })
            }, vkOpts)
          ];
          if (res.ok && res.state) {
            const msg = buildChecklistPayload(res.state.activeList, cfg, m.auth, userId, page);
            tasks.push(m.vk.sendOrEditMessage(cfg.vkToken, peerId, { ...msg, cmid: ev.conversation_message_id }, vkOpts));
          }
          await Promise.all(tasks);
          return textResp(200, 'ok');
        }

        if (act === 'done') {
          const res = await service.completeShopping(userId);
          await m.vk.vkCall(cfg.vkToken, 'messages.sendMessageEventAnswer', {
            event_id: String(ev.event_id || ''), user_id: String(userId), peer_id: String(peerId),
            event_data: JSON.stringify({ type: 'show_snackbar', text: '✅ Покупки завершены!' })
          }, vkOpts);
          if (res.ok) {
            await m.vk.sendOrEditMessage(cfg.vkToken, peerId, {
              text: `✅ Список закрыт (${res.boughtEffective}/${res.total})! Напишите сумму чека, чтобы записать в бюджет (или «отмена»).`,
              cmid: ev.conversation_message_id,
              keyboard: { inline: true, buttons: [[{ action: { type: 'callback', label: '📋 Новый список', payload: JSON.stringify({ shop: 'cats:0' }) }, color: 'primary' }]] }
            }, vkOpts);
            if (res.partnerId) {
              const note = res.missing.length
                ? `✅ Покупки завершены (${res.boughtEffective}/${res.total}). Не нашлось: ${res.missing.map(x => x.name).join(', ')}`
                : `✅ Всё куплено по списку (${res.boughtEffective}/${res.total})!`;
              const pRes = await m.vk.sendOrEditMessage(cfg.vkToken, res.partnerId, {
                text: note,
                idempotencyKey: `done_partner:${data.event_id}`
              }, vkOpts);
              if (!pRes.ok) await service.enqueueNotification(res.partnerId, note);
            }
          }
          return textResp(200, 'ok');
        }
        return textResp(200, 'ok');
      }

      if (data.type === 'message_new') {
        const msg = (data.object && (data.object.message || data.object)) || {};
        const fromId = Number(msg.from_id || 0);
        const peerId = Number(msg.peer_id || fromId);
        if (!m.auth.isAllowedUser(cfg, fromId)) return textResp(200, 'ok');

        const text = String(msg.text || '').trim();
        const cleanText = text.replace(/^[^\p{L}\p{N}/]+/u, '').trim();

        // Авто-подчистка старых сообщений бота, если диалога не было больше 3 часов
        await cleanupOldBotMessagesIfIdle(m.vk, cfg.vkToken, peerId, vkOpts, false);

        // Команда /очистить — вручную подчистить старые сообщения бота, память ИИ в YDB и кэш бюджета
        if (/^(\/очистить|очистить чат)$/i.test(cleanText)) {
          await cleanupOldBotMessagesIfIdle(m.vk, cfg.vkToken, peerId, vkOpts, true);
          aiHistoryMap.delete(String(peerId));
          budgetSummaryCache = { ts: 0, text: '' };
          try {
            await service.mutate(fromId, (s) => {
              if (s.aiHistory && typeof s.aiHistory === 'object') delete s.aiHistory[String(peerId)];
              return {};
            });
          } catch {}
          const speakerName = userNameById(cfg, fromId);
          const hi = await m.vk.sendOrEditMessage(cfg.vkToken, peerId, {
            text: `✨ Чат и память почистил! Привет, ${speakerName} 👋 Чем займёмся сегодня — траты, список покупок или просто поболтаем?`,
            idempotencyKey: `clr:${data.event_id || Date.now()}`
          }, vkOpts).catch(() => null);
          if (hi && hi.cmid) trackBotMessage(peerId, hi.cmid);
          return textResp(200, 'ok');
        }

        // Диагностическая команда /статус (или просто «статус») — показывает, что реально видит ИИ
        if (/^\/?статус$/i.test(cleanText)) {
          let stInfo = 'YDB недоступна';
          try {
            const st = await service.getState();
            const act = st && st.activeList && Array.isArray(st.activeList.items) ? st.activeList.items.map(i => i.name) : [];
            const last = st && Array.isArray(st.lastBoughtItems) ? st.lastBoughtItems.map(i => i.name) : [];
            const mem = st && st.aiHistory && Array.isArray(st.aiHistory[String(peerId)]) ? st.aiHistory[String(peerId)].length : 0;
            stInfo = `Активная корзина (${act.length}): ${act.join(', ') || 'пусто'}\nПоследняя покупка (${last.length}): ${last.join(', ') || 'пусто'}\nПамять ИИ в YDB: ${mem} реплик`;
          } catch {}
          let gasInfo = 'GAS_URL не задан';
          if (cfg.gasUrl) {
            try {
              const fetchImpl = deps.fetchImpl || globalThis.fetch;
              const r = await fetchImpl(cfg.gasUrl, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ action: 'getSummary', token: cfg.gasToken || '' }),
                redirect: 'follow'
              });
              const j = await r.json().catch(() => null);
              gasInfo = j ? JSON.stringify(j).slice(0, 400) : `HTTP ${r.status}`;
            } catch (e) { gasInfo = String(e.message || e); }
          }
          await m.vk.sendOrEditMessage(cfg.vkToken, peerId, {
            text: `🔍 Диагностика ИИ:\n\n${stInfo}\n\nGoogle Таблица (getSummary):\n${gasInfo}`,
            idempotencyKey: `stat:${data.event_id || Date.now()}`
          }, vkOpts).catch(() => null);
          return textResp(200, 'ok');
        }

        // Команда /id — подсказывает peer_id чата/беседы
        if (/^\/id$/i.test(cleanText)) {
          await m.vk.sendOrEditMessage(cfg.vkToken, peerId, {
            text: `ID этого чата (peer_id): ${peerId}`,
            idempotencyKey: `id:${data.event_id || Date.now()}`
          }, vkOpts);
          return textResp(200, 'ok');
        }

        // Вспомогательная функция запроса к YandexGPT Lite (семья + реальные финансы + список покупок + память диалога)
        async function askYandexGpt(userText) {
          const folderId = String(env.YC_FOLDER_ID || '').trim();
          const apiKey = String(env.YC_GPT_API_KEY || '').trim();
          const iamToken = String(env.YC_IAM_TOKEN || '').trim();
          if (!folderId || (!apiKey && !iamToken)) return null;
          const fetchImpl = deps.fetchImpl || globalThis.fetch;
          const authHeader = apiKey ? `Api-Key ${apiKey}` : `Bearer ${iamToken}`;
          const speakerName = userNameById(cfg, fromId);
          let cartContext = '';
          try {
            const st = await service.getState();
            const items = st && st.activeList && Array.isArray(st.activeList.items) ? st.activeList.items : [];
            const activeNamesLower = new Set(items.map(it => String(it.name || '').trim().toLowerCase()));
            const parts = [];
            if (items.length > 0) {
              const names = items.slice(0, 25).map(it => it.name + (it.qty ? ` (${it.qty})` : '')).join(', ');
              parts.push(`Сейчас в активной корзине: ${names}.`);
            }
            if (st && Array.isArray(st.lastBoughtItems) && st.lastBoughtItems.length > 0) {
              const names = st.lastBoughtItems.slice(0, 25).map(it => it.name + (it.qty ? ` (${it.qty})` : '')).join(', ');
              parts.push(`Последняя завершённая покупка (то, что уже купили и есть дома): ${names}.`);
            }
            if (st && st.frequentItems && typeof st.frequentItems === 'object') {
              const topFreq = Object.entries(st.frequentItems)
                .sort((a, b) => b[1] - a[1])
                .slice(0, 15)
                .map(([name]) => name);
              if (topFreq.length > 0) {
                parts.push(`Семья обычно регулярно покупает: ${topFreq.join(', ')}.`);
                if (items.length > 0) {
                  const missingUsual = topFreq.filter(n => !activeNamesLower.has(n.toLowerCase())).slice(0, 10);
                  if (missingUsual.length > 0) {
                    parts.push(`Из обычных покупок сейчас НЕ добавлено в корзину: ${missingUsual.join(', ')}.`);
                  }
                }
              }
            }
            if (parts.length > 0) cartContext = ' ' + parts.join(' ');
          } catch {}
          let budgetContext = '';
          if (cfg.gasUrl) {
            const nowTs = Date.now();
            if (budgetSummaryCache.text && (nowTs - budgetSummaryCache.ts) < 120000) {
              budgetContext = budgetSummaryCache.text;
            } else {
              try {
                const ctrl = new AbortController();
                const timer = setTimeout(() => ctrl.abort(), 6000);
                const sResp = await fetchImpl(cfg.gasUrl, {
                  method: 'POST',
                  headers: { 'Content-Type': 'application/json' },
                  body: JSON.stringify({ action: 'getSummary', token: cfg.gasToken || '' }),
                  redirect: 'follow',
                  signal: ctrl.signal
                }).then(r => r.json()).catch(() => null);
                clearTimeout(timer);
                if (sResp && sResp.ok) {
                  const fmtRub = (n) => `${Math.round(Number(n) || 0)} рублей`;
                  const nowD = new Date();
                  const dim = new Date(nowD.getFullYear(), nowD.getMonth() + 1, 0).getDate();
                  const dLeft = Math.max(1, dim - nowD.getDate() + 1);
                  const rem = Math.round(Number(sResp.remaining) || 0);
                  const perDay = rem > 0 ? Math.floor(rem / dLeft) : 0;
                  const catsStr = Array.isArray(sResp.topCats) && sResp.topCats.length
                    ? ' Главные категории трат: ' + sResp.topCats.map(c => `${c.name} — ${fmtRub(c.sum)}`).join(', ') + '.'
                    : '';
                  budgetContext = ` Реальные финансы семьи за этот месяц (${sResp.today}, до конца месяца ${dLeft} дн.): потрачено ${fmtRub(sResp.monthSpent)} (сегодня ${fmtRub(sResp.daySpent)}), доходы ${fmtRub(sResp.monthIncome)}, план на месяц ${fmtRub(sResp.monthBudget)}, осталось по плану на весь месяц ${fmtRub(rem)}, это примерно ${fmtRub(perDay)} в день.${catsStr}`;
                  budgetSummaryCache = { ts: nowTs, text: budgetContext };
                }
              } catch {}
            }
          }
          // Читаем постоянную историю диалога из YDB (не теряется при перезапуске контейнера!)
          let persistedHistory = getAiHistory(peerId);
          try {
            const stH = await service.getState();
            const mapH = stH && stH.aiHistory && Array.isArray(stH.aiHistory[String(peerId)]) ? stH.aiHistory[String(peerId)] : null;
            if (mapH && mapH.length > persistedHistory.length) persistedHistory = mapH.slice(-6);
          } catch {}
          const nowDate = new Date();
          const daysInMonth = new Date(nowDate.getFullYear(), nowDate.getMonth() + 1, 0).getDate();
          const daysLeft = Math.max(1, daysInMonth - nowDate.getDate() + 1);
          if (budgetContext && !budgetContext.includes('дн.')) {
            budgetContext += ` До конца месяца осталось ${daysLeft} дн.`;
          }
          const systemPrompt = [
            `Ты — весёлый, общительный, остроумный и максимально понятливый личный семейный помощник Антона и Даши в чате ВКонтакте.`,
            `Сейчас тебе пишет ${speakerName}. Общайся на «ты», легко, живо, с тёплым юмором и уместными эмодзи — как близкий друг семьи.`,
            ``,
            `Что ты знаешь о системе семьи:`,
            `• В этом чате ВК короткие сообщения с суммой записывают трату (например: «кофе 250», «продукты 1500», «аптека 800»), а с плюсом — доход («+50000 аванс»).`,
            `• Команды статистики: «сегодня», «неделя», «месяц». Кнопка «🛒 Список покупок» открывает общий список с каталогом, весом и чек-листом. Команда «/очистить» чистит старые сообщения бота.`,
            `• Всё синхронизируется с Android-приложением «Семейный бюджет» (Главная, План, Траты, Вклады, Сплиты/рассрочки, Обязательные платежи) и с Google Таблицей.`,
            `• Категории: Продукты (включая напитки, соки, пиво, снеки), Кофейни и пекарни (кофе, капучино, выпечка), Аренда квартиры, Кредит, Сплит и рассрочки, Коммунальные платежи, Связь и интернет, Транспорт, Маркетплейсы, Траты на ребёнка, Здоровье, Кафе и рестораны, Дом и быт, Одежда и обувь, Подарки, Развлечения, Прочие расходы.`,
            budgetContext
              ? `\nТвои актуальные знания о деньгах семьи сейчас:${budgetContext}`
              : `\nСейчас цифры бюджета из Google Таблицы временно не подгрузились (не выдумывай их — если спросят про точные суммы, скажи с юмором, что таблица задумалась, и предложи написать «месяц» или переспросить через пару секунд).`,
            cartContext ? `\nТекущий список покупок:${cartContext}` : '',
            ``,
            `Строгие правила и сценарии:`,
            `1. НИКОГДА не упоминай слова «блок», «промпт», «инструкция» или «системное сообщение» и не отправляй пользователя «смотреть блок» — называй цифры и продукты прямо в ответе.`,
            `2. НИКОГДА не отвечай шаблонно («Привет! Всё в порядке!») на конкретный вопрос — отвечай строго по сути вопроса и по контексту предыдущих сообщений.`,
            `3. ДЕНЬГИ И ЛИМИТЫ: на вопросы «сколько могу потратить», «можно ли купить за X», «куда уходят деньги» — опирайся ТОЛЬКО на свежие цифры выше (никогда не повторяй старые ошибочные суммы).`,
            `4. ЕДА И РЕЦЕПТЫ: на вопросы «что приготовить на ужин/завтрак/обед» — предлагай 2–3 конкретных вкусных блюда из продуктов в «Последней завершённой покупке» или в «Активной корзине».`,
            `5. ЗАБЫТЫЕ ПОКУПКИ: на вопросы «что я забыл купить?» или «что ещё взять?» — сравни текущую корзину с регулярными покупками семьи и подскажи, чего не хватает.`,
            `6. БЫТ, СЕМЬЯ И ОБЩЕНИЕ: помогай с идеями подарков, досугом с ребёнком, планированием покупок, авто, домом и любыми жизненными вопросами. Отвечай живо, по делу, по пунктам — и обязательно с классной, смешной шуткой или дерзкой подколкой (даже чуть через край, лишь бы было реально смешно!).`
          ].filter(Boolean).join('\n');
          const messages = [
            { role: 'system', text: systemPrompt },
            ...persistedHistory.slice(-10),
            { role: 'user', text: userText }
          ];
          const rawResp = await fetchImpl('https://llm.api.cloud.yandex.net/foundationModels/v1/completion', {
            method: 'POST',
            headers: {
              'Content-Type': 'application/json',
              'Authorization': authHeader,
              'x-folder-id': folderId
            },
            body: JSON.stringify({
              modelUri: `gpt://${folderId}/yandexgpt-lite/latest`,
              completionOptions: { stream: false, temperature: 0.65, maxTokens: 1000 },
              messages
            })
          }).catch(e => ({ _err: String(e && e.message || e) }));
          if (rawResp && rawResp._err) return { error: `Сетевая ошибка: ${rawResp._err}` };
          const status = rawResp ? rawResp.status : 0;
          const aiResp = rawResp && typeof rawResp.json === 'function' ? await rawResp.json().catch(() => null) : null;
          const reply = aiResp && aiResp.result && aiResp.result.alternatives && aiResp.result.alternatives[0] &&
            aiResp.result.alternatives[0].message && aiResp.result.alternatives[0].message.text;
          if (reply) {
            const cleanReply = String(reply).trim();
            pushAiHistory(peerId, 'user', userText);
            pushAiHistory(peerId, 'assistant', cleanReply);
            // Сохраняем историю диалога в YDB, чтобы не терялась при перезапуске контейнера
            try {
              await service.mutate(fromId, (s) => {
                if (!s.aiHistory || typeof s.aiHistory !== 'object') s.aiHistory = {};
                const arr = Array.isArray(s.aiHistory[String(peerId)]) ? s.aiHistory[String(peerId)] : [];
                arr.push({ role: 'user', text: String(userText).slice(0, 600) });
                arr.push({ role: 'assistant', text: cleanReply.slice(0, 800) });
                s.aiHistory[String(peerId)] = arr.slice(-10);
                return {};
              });
            } catch {}
            return { text: cleanReply };
          }
          const errMsg = (aiResp && aiResp.error && (aiResp.error.message || JSON.stringify(aiResp.error))) ||
            (aiResp && aiResp.message) || `HTTP ${status}`;
          return { error: errMsg };
        }

        // Отдельный чат / беседа сообщества (peer_id >= 2000000000) → живой ИИ YandexGPT Lite
        if (peerId >= 2000000000) {
          const allowedAiPeer = Number(env.AI_CHAT_PEER_ID || 0);
          if (allowedAiPeer > 0 && peerId !== allowedAiPeer) return textResp(200, 'ok');
          if (!cleanText) return textResp(200, 'ok');
          const res = await askYandexGpt(cleanText);
          const sentAi = await m.vk.sendOrEditMessage(cfg.vkToken, peerId, {
            text: res === null
              ? '⚠️ Для работы YandexGPT Lite добавьте переменную YC_FOLDER_ID в настройках функции Яндекс Облака (и роль ai.languageModels.user сервисному аккаунту).'
              : (res.text || `⚠️ YandexGPT ответил ошибкой: ${res.error}`),
            idempotencyKey: `ai:${data.event_id || Date.now()}`
          }, vkOpts);
          if (sentAi && sentAi.cmid) trackBotMessage(peerId, sentAi.cmid);
          return textResp(200, 'ok');
        }

        if (/^список покупок$/i.test(cleanText)) {
          let activeList = { items: [], status: 'created' };
          try {
            const st = await service.getState();
            if (st && st.activeList) activeList = st.activeList;
          } catch {}
          // Сразу открываем каталог отделов (как было изначально), а если список уже отправлен — чек-лист покупок
          const isShopping = activeList.items.length > 0 && (activeList.status === 'sent' || activeList.status === 'shopping' || activeList.status === 'partial' || activeList.status === 'completed');
          const payload = isShopping
            ? buildChecklistPayload(activeList, cfg, m.auth, fromId)
            : buildCategoriesPayload(m.catalog.PRODUCT_CATALOG, 0, activeList, cfg, m.auth, fromId);
          await sendSingleMenu(m.vk, cfg.vkToken, peerId, { ...payload, idempotencyKey: `open:${data.event_id}` }, vkOpts);
          return textResp(200, 'ok');
        }

        const state = await service.getState().catch(() => ({ userStates: {} }));
        const uState = state.userStates[String(fromId)];

        if (/^отмена$/i.test(cleanText) && uState) {
          await service.setUserMode(fromId, null);
          await m.vk.sendOrEditMessage(cfg.vkToken, peerId, { text: 'Ок, отменил.' }, vkOpts);
          return textResp(200, 'ok');
        }

        if (uState && uState.mode === 'await_sum' && /^\d+([.,]\d{1,2})?$/.test(text.replace(/\s+/g, ''))) {
          const sum = text.replace(/\s+/g, '').replace(',', '.');
          await service.setUserMode(fromId, null);
          if (cfg.gasUrl) {
            const fetchImpl = deps.fetchImpl || globalThis.fetch;
            await fetchImpl(cfg.gasUrl, {
              method: 'POST',
              headers: { 'Content-Type': 'application/json' },
              body: JSON.stringify({ type: 'message_new', object: { message: { peer_id: peerId, from_id: fromId, text: `Продукты ${sum} Магазин` } } }),
              redirect: 'follow'
            }).catch(() => {});
          }
          await m.vk.sendOrEditMessage(cfg.vkToken, peerId, { text: `💳 Записал в бюджет: Продукты — ${sum} ₽` }, vkOpts);
          return textResp(200, 'ok');
        }

        // Если в личном чате обычный вопрос или фраза (а не короткая запись траты и не команда бюджета) — отвечает YandexGPT Lite
        const isBudgetCommand = /^(привет|здравствуй|добрый|доброе|хай|hi|hello|сегодня|вчера|неделя|месяц|итоги|баланс|статистика|отмена|удалить|помощь|help|меню|старт|начать|покупки|список|спасибо|спс)(\s|$)/i.test(cleanText);
        const isQuestion = /\?/.test(cleanText) || /^(почему|зачем|сколько|как|что|где|когда|какой|какая|какие|кто|куда|откуда|можно|могу|можем|подскажи|расскажи|объясни|посчитай|придумай|посоветуй|а\s+почему|а\s+сколько|а\s+как)(\s|$)/i.test(cleanText);
        const wordsCount = cleanText.split(/\s+/).filter(Boolean).length;
        const isTimeOrDateOnly = /\b\d{1,2}:\d{2}\b|\b\d{4}\s*год|\b\d{1,2}\s+(январ|феврал|март|апрел|ма[йя]|июн|июл|август|сентябр|октябр|ноябр|декабр)/i.test(cleanText);
        // Трата — это короткая запись (1–5 слов) с числом, БЕЗ вопросительных слов/знака вопроса и не дата/время
        const looksLikeTx = !isQuestion && !isTimeOrDateOnly && /\d/.test(cleanText) && wordsCount <= 5 && cleanText.length <= 60;
        if (!looksLikeTx && !isBudgetCommand && cleanText.length >= 2 && String(env.YC_FOLDER_ID || '').trim()) {
          const res = await askYandexGpt(cleanText);
          if (res && res.text) {
            const sentDm = await m.vk.sendOrEditMessage(cfg.vkToken, peerId, {
              text: res.text,
              idempotencyKey: `aidm:${data.event_id || Date.now()}`
            }, vkOpts);
            if (sentDm && sentDm.cmid) trackBotMessage(peerId, sentDm.cmid);
            return textResp(200, 'ok');
          }
        }

        // Остальные сообщения (траты и команды бюджета) проксируем в Google Apps Script, если настроен
        if (cfg.gasUrl) {
          let ackCmid = null;
          if (looksLikeTx) {
            const ack = await m.vk.sendOrEditMessage(cfg.vkToken, peerId, {
              text: `⏳ Записываю: ${cleanText}...`,
              idempotencyKey: `txack:${data.event_id || Date.now()}`
            }, vkOpts).catch(() => null);
            ackCmid = ack && ack.cmid ? ack.cmid : null;
          }
          const fetchImpl = deps.fetchImpl || globalThis.fetch;
          // ИИ-классификация с вечным кэшем слов в YDB (повторные слова = 0 токенов, 0 ₽!)
          let gasBody = rawBody;
          if (looksLikeTx && !cleanText.startsWith('+') && String(env.YC_FOLDER_ID || '').trim()) {
            try {
              const wordKey = cleanText.replace(/\d+([.,]\d+)?/g, '').replace(/\s+/g, ' ').trim().toLowerCase().slice(0, 40);
              let cachedCat = '';
              if (wordKey) {
                const stC = await service.getState().catch(() => null);
                if (stC && stC.catCache && stC.catCache[wordKey]) cachedCat = String(stC.catCache[wordKey]);
              }
              if (cachedCat) {
                gasBody = JSON.stringify({ ...data, aiCategory: cachedCat });
              } else {
                const apiKey = String(env.YC_GPT_API_KEY || '').trim();
                const iamToken = String(env.YC_IAM_TOKEN || '').trim();
                const authHeader = apiKey ? `Api-Key ${apiKey}` : (iamToken ? `Bearer ${iamToken}` : '');
                if (authHeader) {
                  const catsList = 'Продукты, Кофейни и пекарни, Кафе и рестораны, Транспорт, Маркетплейсы, Траты на ребёнка, Здоровье, Дом и быт, Одежда и обувь, Стрижка, маникюр, Спорт, Подарки, Развлечения, Связь и интернет, Коммунальные платежи, Подписки, Аренда квартиры, Кредит, Сплит и рассрочки, Прочие расходы';
                  const ctrl = new AbortController();
                  const t = setTimeout(() => ctrl.abort(), 4000);
                  const cResp = await fetchImpl('https://llm.api.cloud.yandex.net/foundationModels/v1/completion', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json', Authorization: authHeader, 'x-folder-id': String(env.YC_FOLDER_ID).trim() },
                    body: JSON.stringify({
                      modelUri: `gpt://${String(env.YC_FOLDER_ID).trim()}/yandexgpt-lite/latest`,
                      completionOptions: { stream: false, temperature: 0.0, maxTokens: '15' },
                      messages: [
                        { role: 'system', text: `Категория из списка: ${catsList}. Еда/напитки/алкоголь/закуски=Продукты; кофе/выпечка=Кофейни и пекарни. Ответь ТОЛЬКО названием.` },
                        { role: 'user', text: wordKey || cleanText }
                      ]
                    }),
                    signal: ctrl.signal
                  }).then(r => r.json()).catch(() => null);
                  clearTimeout(t);
                  const allowedCats = ['Продукты', 'Кофейни и пекарни', 'Кафе и рестораны', 'Транспорт', 'Маркетплейсы', 'Траты на ребёнка', 'Здоровье', 'Дом и быт', 'Одежда и обувь', 'Стрижка, маникюр', 'Спорт', 'Подарки', 'Развлечения', 'Связь и интернет', 'Коммунальные платежи', 'Подписки', 'Аренда квартиры', 'Кредит', 'Сплит и рассрочки', 'Прочие расходы'];
                  const rawCat = cResp && cResp.result && cResp.result.alternatives && cResp.result.alternatives[0] && cResp.result.alternatives[0].message && cResp.result.alternatives[0].message.text;
                  const cleanCat = rawCat ? String(rawCat).trim().replace(/[.«»"']/g, '') : '';
                  const matchedCat = allowedCats.find(c => c.toLowerCase() === cleanCat.toLowerCase()) || allowedCats.find(c => cleanCat.toLowerCase().includes(c.toLowerCase()));
                  if (matchedCat) {
                    gasBody = JSON.stringify({ ...data, aiCategory: matchedCat });
                    if (wordKey) {
                      await service.mutate(fromId, (s) => {
                        if (!s.catCache || typeof s.catCache !== 'object') s.catCache = {};
                        s.catCache[wordKey] = matchedCat;
                        const keys = Object.keys(s.catCache);
                        if (keys.length > 300) delete s.catCache[keys[0]];
                        return {};
                      }).catch(() => {});
                    }
                  }
                }
              }
            } catch {}
          }
          await fetchImpl(cfg.gasUrl, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: gasBody,
            redirect: 'follow'
          }).catch(() => {});
          if (ackCmid) {
            await m.vk.vkCall(cfg.vkToken, 'messages.delete', {
              peer_id: peerId,
              cmids: ackCmid,
              delete_for_all: 1
            }, vkOpts).catch(() => {});
          }
        }
        return textResp(200, 'ok');
      }

      return textResp(200, 'ok');
    }

    return textResp(200, 'ok');
  }

  async function processPendingNotifications() {
    const st = await service.getState();
    const pending = Array.isArray(st.pendingNotifications) ? st.pendingNotifications : [];
    let delivered = 0;
    let dropped = 0;
    for (const n of pending) {
      const targetId = n && (n.targetVkId || n.recipientId);
      if (!n || !targetId || !n.text) {
        if (n && n.id) {
          dropped++;
          await service.mutate(0, (s) => {
            s.pendingNotifications = (s.pendingNotifications || []).filter(x => x.id !== n.id);
            return {};
          });
        }
        continue;
      }
      const r = await m.vk.sendOrEditMessage(cfg.vkToken, targetId, {
        text: n.text,
        idempotencyKey: `retry:${n.id}`
      }, vkOpts).catch(() => null);
      if (r && r.ok) {
        delivered++;
        await service.mutate(0, (s) => {
          s.pendingNotifications = (s.pendingNotifications || []).filter(x => x.id !== n.id);
          return {};
        });
      } else {
        const nextAttempts = (Number(n.attempts) || 0) + 1;
        if (nextAttempts >= 10) dropped++;
        await service.mutate(0, (s) => {
          s.pendingNotifications = (s.pendingNotifications || []).reduce((acc, x) => {
            if (x.id !== n.id) { acc.push(x); return acc; }
            if (nextAttempts < 10) acc.push({ ...x, attempts: nextAttempts });
            return acc;
          }, []);
          return {};
        });
      }
    }
    return { checked: pending.length, delivered, dropped };
  }

  return { cfg, storage, service, handleHttp, processPendingNotifications };
}

module.exports.createApp = createApp;
module.exports.buildChecklistPayload = buildChecklistPayload;
module.exports.userNameById = userNameById;
module.exports.handler = async function (event, context) {
  try {
    const env = { ...process.env };
    if (!env.PUBLIC_FUNCTION_URL && context && context.functionName) {
      env.PUBLIC_FUNCTION_URL = `https://functions.yandexcloud.net/${context.functionName}`;
    }
    if (context && context.token && context.token.access_token) {
      env.YC_IAM_TOKEN = context.token.access_token;
    }
    const app = await createApp(env);

    // Поддержка триггера-таймера Yandex Cloud для автодоставки PendingNotifications
    const isTimer = Boolean(
      (event && event.event_metadata && String(event.event_metadata.event_type || '').includes('Timer')) ||
      (event && Array.isArray(event.messages) && event.messages[0] && event.messages[0].event_metadata && String(event.messages[0].event_metadata.event_type || '').includes('Timer'))
    );
    if (isTimer) {
      const res = await app.processPendingNotifications();
      return jsonResp(200, { ok: true, timer: true, ...res });
    }

    return await app.handleHttp(event, context);
  } catch (err) {
    console.error(JSON.stringify({
      level: 'ERROR',
      requestId: context && context.requestId,
      message: String(err && err.message || err)
    }));
    return jsonResp(500, { ok: false, error: 'internal_error' });
  }
};
