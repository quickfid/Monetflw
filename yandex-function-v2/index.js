// Нативный адаптер Yandex Cloud Functions (Node.js 22, точка входа: index.handler)
// Без имитации Cloudflare Workers: чистая маршрутизация, авторизация, валидация, логирование и обработка ошибок.
'use strict';

let modulesPromise = null;
const _seenEvents = new Set();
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

function buildChecklistPayload(list, cfg, auth, vkId) {
  const token = auth.signUserToken(cfg, vkId);
  const shopUrl = cfg.publicFunctionUrl ? `${cfg.publicFunctionUrl}?page=shop&t=${encodeURIComponent(token)}` : '';
  const pending = list.items.filter(i => i.status !== 'bought');
  const bought = list.items.filter(i => i.status === 'bought');
  const lines = [`🛒 Список покупок (${bought.length}/${list.items.length}):`];
  list.items.forEach(i => {
    const mark = i.status === 'bought' ? '✅' : '⬜';
    lines.push(`${mark} ${i.name}${i.qty ? ' — ' + i.qty : ''}`);
  });

  const buttons = [];
  // По 2 кнопки в ряд — максимум 6 товаров + управляющие кнопки (лимит VK inline keyboard = 10 кнопок)
  const slice = pending.slice(0, 6);
  for (let i = 0; i < slice.length; i += 2) {
    const row = [];
    for (let j = i; j < Math.min(i + 2, slice.length); j++) {
      row.push({
        action: { type: 'callback', label: `⬜ ${slice[j].name}`.slice(0, 40), payload: JSON.stringify({ shop: `buy:${slice[j].id}` }) },
        color: 'primary'
      });
    }
    buttons.push(row);
  }
  const ctrlRow = [
    { action: { type: 'callback', label: '✅ Всё купил', payload: JSON.stringify({ shop: 'done' }) }, color: 'positive' }
  ];
  if (shopUrl) {
    ctrlRow.push({ action: { type: 'open_link', link: shopUrl, label: '📱 Открыть список' } });
  }
  buttons.push(ctrlRow);
  return { text: lines.join('\n'), keyboard: { inline: true, buttons } };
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
      const authHeader = String(headers['authorization'] || '');
      const bearer = authHeader.startsWith('Bearer ') ? authHeader.slice(7).trim() : String(q.t || '');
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
          const res = await service.syncFromClient(authUser.vkId, {
            items: body.items,
            deletedIds: body.deletedIds,
            baseVersion: Number(body.baseVersion) || 0
          });
          if (!res.ok) return jsonResp(409, { ok: false, error: res.error, requestId: reqId });
          return jsonResp(200, { ok: true, version: res.state.version, items: res.state.activeList.items });
        }
        if (action === 'clear') {
          const res = await service.clearList(authUser.vkId);
          return jsonResp(200, { ok: true, version: res.state.version, items: res.state.activeList.items });
        }
        if (action === 'clearBought') {
          const res = await service.clearBought(authUser.vkId);
          return jsonResp(200, { ok: true, version: res.state.version, items: res.state.activeList.items });
        }
        if (action === 'repeat') {
          const res = await service.repeatLastList(authUser.vkId);
          if (res.empty) return jsonResp(404, { ok: false, error: 'no_previous_list' });
          return jsonResp(200, { ok: true, version: res.state.version, items: res.state.activeList.items });
        }
        if (action === 'send') {
          const prep = await service.prepareSend(authUser.vkId);
          if (!prep.ok || prep.error) return jsonResp(400, { ok: false, error: prep.error || 'send_failed' });
          const msg = buildChecklistPayload(prep.listSnapshot, cfg, m.auth, prep.recipientId);
          const vkRes = await m.vk.sendOrEditMessage(cfg.vkToken, prep.recipientId, {
            ...msg,
            idempotencyKey: `send:${prep.listSnapshot.id}:${prep.state.version}`
          }, vkOpts);
          if (!vkRes.ok) {
            await service.enqueueNotification(prep.recipientId, msg.text);
            return jsonResp(502, { ok: false, error: 'vk_delivery_failed', retryable: vkRes.retryable, requestId: reqId });
          }
          return jsonResp(200, { ok: true, version: prep.state.version, delivered: true, cmid: vkRes.cmid });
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

        if (act.startsWith('buy:')) {
          const itemId = act.slice(4);
          const res = await service.toggleBought(userId, itemId);
          const snack = res.notFound ? 'Позиция уже удалена' : (res.item && res.item.status === 'bought' ? '✅ Отмечено купленным' : '⬜ Возвращено в список');
          await m.vk.vkCall(cfg.vkToken, 'messages.sendMessageEventAnswer', {
            event_id: String(ev.event_id || ''), user_id: String(userId), peer_id: String(peerId),
            event_data: JSON.stringify({ type: 'show_snackbar', text: snack })
          }, vkOpts);
          if (res.ok && res.state) {
            const msg = buildChecklistPayload(res.state.activeList, cfg, m.auth, userId);
            await m.vk.sendOrEditMessage(cfg.vkToken, peerId, { ...msg, cmid: ev.conversation_message_id }, vkOpts);
          }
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
              idempotencyKey: `done:${data.event_id}`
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
        const cleanText = text.replace(/^[^\p{L}\p{N}]+/u, '').trim();

        if (/^список покупок$/i.test(cleanText)) {
          let activeList = { items: [], status: 'created' };
          try {
            const st = await service.getState();
            if (st && st.activeList) activeList = st.activeList;
          } catch {}
          const payload = buildChecklistPayload(activeList, cfg, m.auth, fromId);
          await m.vk.sendOrEditMessage(cfg.vkToken, peerId, { ...payload, idempotencyKey: `open:${data.event_id}` }, vkOpts);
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

        // Остальные сообщения (траты) проксируем в Google Apps Script, если настроен
        if (cfg.gasUrl) {
          const fetchImpl = deps.fetchImpl || globalThis.fetch;
          await fetchImpl(cfg.gasUrl, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: rawBody,
            redirect: 'follow'
          }).catch(() => {});
        }
        return textResp(200, 'ok');
      }

      return textResp(200, 'ok');
    }

    return textResp(200, 'ok');
  }

  return { cfg, storage, service, handleHttp };
}

module.exports.createApp = createApp;
module.exports.handler = async function (event, context) {
  try {
    const env = { ...process.env };
    if (!env.PUBLIC_FUNCTION_URL && context && context.functionName) {
      env.PUBLIC_FUNCTION_URL = `https://functions.yandexcloud.net/${context.functionName}`;
    }
    const app = await createApp(env);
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
