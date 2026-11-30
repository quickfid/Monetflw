const GAS_URL = 'https://script.google.com/macros/s/AKfycbzVYPJTTEU3JSgtWtaNbEZlUexxo0NL183--537a5objGmKqFZv9fLvOI-Hq7WgNqHQ/exec';
const VK_CONFIRMATION = '17bffcde';

const BASIC_WEEKLY_PACK = [
  'Молоко — 1 л', 'Хлеб — 1 шт', 'Яйца куриные — 1 уп', 'Сыр — 1 шт',
  'Куриное филе — 1 кг', 'Бананы — 1 кг', 'Огурцы — 0.5 кг', 'Томаты — 0.5 кг'
];

const PRODUCT_CATALOG = [
  { num: 1, icon: '🥛', name: 'Молочные продукты и яйца', items: ['Молоко', 'Сливки', 'Творог', 'Творожки', 'Йогурты', 'Кефир', 'Ряженка', 'Сыр', 'Сыр творожный', 'Молоко сгущенное', 'Пудинг', 'Яйца куриные'] },
  { num: 2, icon: '🥩', name: 'Мясо, птица и колбасы', items: ['Куриное филе', 'Говядина', 'Стейк из говядины', 'Свинина', 'Ветчина', 'Колбаса вареная', 'Колбаса сырокопченая', 'Колбаски', 'Куриный рулет', 'Куриное карпаччо', 'Мясное ассорти'] },
  { num: 3, icon: '🐟', name: 'Рыба и морепродукты', items: ['Форель', 'Паштет из лосося', 'Крабовые палочки'] },
  { num: 4, icon: '🥬', name: 'Овощи, фрукты, зелень', items: ['Картофель', 'Огурцы', 'Томаты', 'Лук репчатый', 'Морковь', 'Бананы', 'Яблоки', 'Виноград', 'Авокадо', 'Розмарин свежий'] },
  { num: 5, icon: '🌾', name: 'Бакалея, крупы и макароны', items: ['Рис', 'Гречка', 'Хлопья овсяные', 'Макароны', 'Мука пшеничная', 'Сахар', 'Соль', 'Масло подсолнечное', 'Кукуруза консервированная', 'Сухари панировочные'] },
  { num: 6, icon: '🥫', name: 'Соусы, приправы и специи', items: ['Кетчуп', 'Паста томатная', 'Мякоть томатов', 'Соусы (майонез, соевый и др.)', 'Приправа для курицы', 'Чеснок сушеный', 'Лук сушеный', 'Сок лимона (концентрат)'] },
  { num: 7, icon: '🥖', name: 'Хлеб и выпечка', items: ['Хлеб', 'Хлебцы', 'Батон нарезной', 'Багет', 'Булочка французская', 'Тесто дрожжевое', 'Тарталетки', 'Торт бисквитный', 'Баранки', 'Крекер'] },
  { num: 8, icon: '🍫', name: 'Снеки и сладости', items: ['Чипсы', 'Кукурузные палочки', 'Жевательная резинка', 'Жевательные конфеты', 'Шоколад', 'Шоколадные батончики', 'Печенье', 'Пряники', 'Кексы / Слойки', 'Семечки', 'Смесь орехов и сухофруктов'] },
  { num: 9, icon: '🥤', name: 'Напитки', items: ['Газированные напитки', 'Сок', 'Чай черный', 'Детские безалкогольные напитки'] },
  { num: 10, icon: '🥗', name: 'Готовая еда', items: ['Салат', 'Шоти-пури (лепешка)', 'Супы быстрого приготовления', 'Лапша быстрого приготовления', 'Брускетта'] },
  { num: 11, icon: '🐱', name: 'Зоотовары', items: ['Корм для кошек', 'Лакомство для кошек'] },
  { num: 12, icon: '🧻', name: 'Бытовая химия и гигиена', items: ['Туалетная бумага', 'Бумажные полотенца', 'Пакеты-майки (фасовочные)', 'Средство для чистки сантехники', 'Прокладки женские', 'Детские пеленки', 'Вкладыши для груди', 'Вилки одноразовые'] }
];

// Быстрое состояние в памяти воркера (0.1 сек отклик)
let SHOP_LIST = [];
let SHOP_BOUGHT = [];
const SHOP_CMID = {};
const LAST_PEER = {};

function vkBtn(label, color, shopAct) {
  return { action: { type: 'text', label: String(label).slice(0, 40), payload: JSON.stringify({ shop: shopAct }) }, color };
}
function findInList(baseName) {
  const low = baseName.toLowerCase();
  return SHOP_LIST.findIndex(x => { const e = x.toLowerCase(); return e === low || e.startsWith(low + ' — '); });
}
function detectCat(item) {
  const base = item.split(' — ')[0].trim().toLowerCase();
  for (const c of PRODUCT_CATALOG) if (c.items.some(i => i.toLowerCase() === base)) return `${c.icon} ${c.name}`;
  for (const c of PRODUCT_CATALOG) if (c.items.some(i => i.toLowerCase().includes(base) || base.includes(i.toLowerCase()))) return `${c.icon} ${c.name}`;
  return '📝 Дополнительно';
}
function formatGrouped(header) {
  if (!SHOP_LIST.length) return '🛒 Список покупок пока пуст.';
  const groups = new Map();
  for (const it of SHOP_LIST) {
    const k = detectCat(it);
    if (!groups.has(k)) groups.set(k, []);
    groups.get(k).push(it);
  }
  const lines = [header];
  for (const [cat, items] of groups) {
    lines.push('', `${cat}:`);
    for (const it of items) lines.push(`☐ ${it}`);
  }
  return lines.join('\n');
}

function menuOut(page) {
  const p = page ? 1 : 0;
  const slice = PRODUCT_CATALOG.slice(p * 6, p * 6 + 6);
  const rows = [];
  for (let i = 0; i < slice.length; i += 2) {
    const a = slice[i], b = slice[i + 1];
    const r = [vkBtn(`${a.icon} ${a.name.split(',')[0]}`, 'primary', `cat:${a.num}:0`)];
    if (b) r.push(vkBtn(`${b.icon} ${b.name.split(',')[0]}`, 'primary', `cat:${b.num}:0`));
    rows.push(r);
  }
  rows.push([
    vkBtn(p === 0 ? 'Ещё отделы ➡️' : '⬅️ Первые отделы', 'secondary', `menu:${1 - p}`),
    SHOP_LIST.length > 0 ? vkBtn('📨 Отправить Антону', 'positive', 'send') : vkBtn('⭐ Базовый набор', 'primary', 'basic')
  ]);
  rows.push([vkBtn(`📋 Список (${SHOP_LIST.length})`, 'secondary', 'show'), vkBtn('🗑 Сброс', 'negative', 'clear')]);
  return { text: `🛒 Выберите отдел (в списке: ${SHOP_LIST.length} поз.)\nИли допишите текстом: «купить кофе, салфетки»`, vkInline: rows };
}

function catOut(catNum, page) {
  const c = PRODUCT_CATALOG[catNum - 1];
  if (!c) return menuOut(0);
  const per = 6, maxP = Math.max(0, Math.ceil(c.items.length / per) - 1);
  const p = Math.min(Math.max(0, page || 0), maxP);
  const rows = [];
  for (let i = p * per; i < Math.min(c.items.length, (p + 1) * per); i += 2) {
    const r = [];
    for (let j = i; j < Math.min(c.items.length, (p + 1) * per, i + 2); j++) {
      const name = c.items[j], on = findInList(name) >= 0;
      r.push(vkBtn(`${on ? '✅ ' : '☐ '}${name}`, on ? 'positive' : 'secondary', `tog:${catNum}:${j}:${p}`));
    }
    rows.push(r);
  }
  const nav = [vkBtn('⬅️ Отделы', 'secondary', `menu:${catNum > 6 ? 1 : 0}`)];
  if (p < maxP) nav.push(vkBtn('Ещё ➡️', 'primary', `cat:${catNum}:${p + 1}`));
  else if (p > 0) nav.push(vkBtn('⬅️ Назад', 'primary', `cat:${catNum}:${p - 1}`));
  rows.push(nav);
  rows.push([vkBtn(`📋 Список (${SHOP_LIST.length})`, 'secondary', 'show'), vkBtn('📨 Антону', 'positive', 'send')]);
  return { text: `${c.icon} ${c.name} (в списке: ${SHOP_LIST.length}):`, vkInline: rows };
}

function qtyOut(catNum, idx, page) {
  const c = PRODUCT_CATALOG[catNum - 1], item = c && c.items[idx];
  if (!item) return catOut(catNum, page);
  const presets = (catNum === 2 || catNum === 3 || catNum === 4)
    ? ['0.5 кг', '1 кг', '2 кг', '1 шт', '2 шт', '3 шт']
    : (catNum === 5 || catNum === 8 || catNum === 11 || catNum === 12)
      ? ['1 пачка', '2 пачки', '3 пачки', '1 шт', '2 шт', '3 шт']
      : ['1 шт', '2 шт', '3 шт', '1 уп', '2 уп', '1 л'];
  const rows = [];
  for (let i = 0; i < presets.length; i += 2) {
    rows.push([
      vkBtn(presets[i], 'primary', `qty:${catNum}:${idx}:${page}:${presets[i]}`),
      vkBtn(presets[i + 1], 'primary', `qty:${catNum}:${idx}:${page}:${presets[i + 1]}`)
    ]);
  }
  rows.push([vkBtn('Без уточнения', 'positive', `qty:${catNum}:${idx}:${page}:`), vkBtn('⬅️ Назад', 'secondary', `cat:${catNum}:${page}`)]);
  return { text: `⚖️ Сколько нужно: ${item}?`, vkInline: rows };
}

function checklistOut(page) {
  const per = 6, maxP = Math.max(0, Math.ceil(SHOP_LIST.length / per) - 1);
  const p = Math.min(Math.max(0, page || 0), maxP);
  const rows = [];
  for (let i = p * per; i < Math.min(SHOP_LIST.length, (p + 1) * per); i += 2) {
    const r = [];
    for (let j = i; j < Math.min(SHOP_LIST.length, (p + 1) * per, i + 2); j++) {
      const done = SHOP_BOUGHT.includes(j);
      r.push(vkBtn(`${done ? '✅ ' : '☐ '}${SHOP_LIST[j]}`, done ? 'positive' : 'secondary', `buy:${j}:${p}`));
    }
    rows.push(r);
  }
  const foot = [vkBtn(`✅ Всё купил (${SHOP_BOUGHT.length}/${SHOP_LIST.length})`, 'positive', 'done')];
  if (p < maxP) foot.push(vkBtn('Ещё ➡️', 'primary', `bpage:${p + 1}`));
  else if (p > 0) foot.push(vkBtn('⬅️ Назад', 'primary', `bpage:${p - 1}`));
  rows.push(foot);
  return { text: formatGrouped('🛒 Список покупок — отмечай купленное:'), vkInline: rows };
}

async function vkApi(token, method, params) {
  const body = new URLSearchParams({ ...params, access_token: token, v: '5.199' });
  const r = await fetch(`https://api.vk.com/method/${method}`, { method: 'POST', body });
  return r.json().catch(() => ({}));
}

async function sendOrEditVk(token, peerId, out, isEdit) {
  const kb = out.vkInline ? JSON.stringify({ inline: true, buttons: out.vkInline }) : undefined;
  if (isEdit && kb && SHOP_CMID[peerId]) {
    const res = await vkApi(token, 'messages.edit', { peer_id: String(peerId), conversation_message_id: String(SHOP_CMID[peerId]), message: out.text, keyboard: kb });
    if (res && res.response === 1) return;
  }
  const params = { peer_ids: String(peerId), random_id: String(Math.floor(Math.random() * 1e9)), message: out.text };
  if (kb) params.keyboard = kb;
  const res = await vkApi(token, 'messages.send', params);
  const cmid = res && res.response && res.response[0] && res.response[0].conversation_message_id;
  if (cmid && kb) SHOP_CMID[peerId] = cmid;
}

async function handleFastShop(token, peerId, act, text) {
  if (!act && /^(список|список покупок|создать список|каталог|продукты)$/i.test(text)) {
    await sendOrEditVk(token, peerId, menuOut(0), false);
    return true;
  }
  if (!act && /^(купить|дописать)\s+/i.test(text)) {
    const parts = text.replace(/^(купить|дописать)\s+/i, '').split(/[,;\n]+/).map(s => s.trim()).filter(Boolean);
    for (const raw of parts) {
      const item = raw.charAt(0).toUpperCase() + raw.slice(1);
      if (findInList(item.split(' — ')[0]) < 0) SHOP_LIST.push(item);
    }
    await sendOrEditVk(token, peerId, { text: formatGrouped('✅ Добавил в список:'), vkInline: [[vkBtn('➕ Выбрать ещё', 'primary', 'menu:0'), vkBtn('📨 Отправить Антону', 'positive', 'send')]] }, false);
    return true;
  }
  if (!act) return false;

  if (act.startsWith('menu:')) { await sendOrEditVk(token, peerId, menuOut(Number(act.split(':')[1]) || 0), true); return true; }
  if (act.startsWith('cat:')) { const [, c, p] = act.split(':'); await sendOrEditVk(token, peerId, catOut(Number(c), Number(p) || 0), true); return true; }
  if (act.startsWith('tog:')) {
    const [, c, i, p] = act.split(':');
    const cat = PRODUCT_CATALOG[Number(c) - 1], item = cat && cat.items[Number(i)];
    if (!item) return true;
    const pos = findInList(item);
    if (pos >= 0) { SHOP_LIST.splice(pos, 1); await sendOrEditVk(token, peerId, catOut(Number(c), Number(p) || 0), true); }
    else { await sendOrEditVk(token, peerId, qtyOut(Number(c), Number(i), Number(p) || 0), true); }
    return true;
  }
  if (act.startsWith('qty:')) {
    const parts = act.split(':'), c = Number(parts[1]), i = Number(parts[2]), p = Number(parts[3]) || 0, q = parts.slice(4).join(':').trim();
    const cat = PRODUCT_CATALOG[c - 1], item = cat && cat.items[i];
    if (item) {
      const entry = q ? `${item} — ${q}` : item, pos = findInList(item);
      if (pos >= 0) SHOP_LIST[pos] = entry; else SHOP_LIST.push(entry);
    }
    await sendOrEditVk(token, peerId, catOut(c, p), true);
    return true;
  }
  if (act === 'basic') {
    for (const x of BASIC_WEEKLY_PACK) if (findInList(x.split(' — ')[0]) < 0) SHOP_LIST.push(x);
    await sendOrEditVk(token, peerId, menuOut(0), true);
    return true;
  }
  if (act === 'clear') { SHOP_LIST = []; SHOP_BOUGHT = []; await sendOrEditVk(token, peerId, menuOut(0), true); return true; }
  if (act === 'show') {
    await sendOrEditVk(token, peerId, {
      text: formatGrouped('🛒 Текущий список покупок:'),
      vkInline: [[vkBtn('➕ Выбрать ещё', 'primary', 'menu:0'), vkBtn('📨 Отправить Антону', 'positive', 'send')], [vkBtn('🗑 Сброс', 'negative', 'clear')]]
    }, true);
    return true;
  }
  if (act === 'send') {
    if (!SHOP_LIST.length) { await sendOrEditVk(token, peerId, menuOut(0), true); return true; }
    SHOP_BOUGHT = [];
    const cl = checklistOut(0);
    const target = LAST_PEER.anton || peerId;
    await sendOrEditVk(token, target, cl, false);
    if (target !== peerId) await sendOrEditVk(token, peerId, { text: `📨 Список (${SHOP_LIST.length} поз.) отправлен Антону!` }, true);
    return true;
  }
  if (act.startsWith('bpage:')) { await sendOrEditVk(token, peerId, checklistOut(Number(act.split(':')[1]) || 0), true); return true; }
  if (act.startsWith('buy:')) {
    const [, i, p] = act.split(':'), idx = Number(i);
    const pos = SHOP_BOUGHT.indexOf(idx);
    if (pos >= 0) SHOP_BOUGHT.splice(pos, 1); else SHOP_BOUGHT.push(idx);
    await sendOrEditVk(token, peerId, checklistOut(Number(p) || 0), true);
    return true;
  }
  if (act === 'done') {
    const cnt = SHOP_LIST.length;
    SHOP_LIST = []; SHOP_BOUGHT = [];
    await sendOrEditVk(token, peerId, { text: `✅ Отлично, список закрыт (${cnt} поз.)!\n💳 Напиши сумму чека (например: 3450 продукты), чтобы записать трату в бюджет.` }, true);
    return true;
  }
  return false;
}

export default {
  async fetch(request, env, ctx) {
    if (request.method !== 'POST') return new Response('ok');
    const body = await request.text();
    try {
      const data = JSON.parse(body);
      if (data.type === 'confirmation') return new Response(VK_CONFIRMATION, { status: 200 });

      // Мгновенный список покупок прямо на Cloudflare (0.1–0.2 сек) если задан секрет VK_TOKEN
      if (data.type === 'message_new' && env && env.VK_TOKEN) {
        const msg = data.object && (data.object.message || data.object);
        if (msg && msg.peer_id) {
          let act = '';
          try { const pl = msg.payload ? JSON.parse(msg.payload) : null; if (pl && pl.shop) act = String(pl.shop); } catch (e) {}
          const cleanText = String(msg.text || '').replace(/[^a-zа-яё0-9 ,.;-]+/gi, '').trim();
          if (act || /^(список|список покупок|создать список|каталог|продукты|купить\s+|дописать\s+)/i.test(cleanText)) {
            ctx.waitUntil(handleFastShop(env.VK_TOKEN, msg.peer_id, act, cleanText));
            return new Response('ok', { status: 200 });
          }
        }
      }

      // Все финансовые команды (траты, сегодня, месяц, отмена) идут в Google Apps Script
      ctx.waitUntil(
        fetch(GAS_URL, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: body,
          redirect: 'follow'
        })
      );
    } catch (e) {}
    return new Response('ok', { status: 200 });
  }
};
