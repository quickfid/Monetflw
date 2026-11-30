const GAS_URL = 'https://script.google.com/macros/s/AKfycbzVYPJTTEU3JSgtWtaNbEZlUexxo0NL183--537a5objGmKqFZv9fLvOI-Hq7WgNqHQ/exec';
const VK_CONFIRMATION = '17bffcde';

const BASIC_WEEKLY_PACK = [
  'Молоко — 2 л',
  'Яйца куриные — 2 десятка',
  'Колбаса сырокопченая — 3 упаковки',
  'Сыр — 2 упаковки',
  'Сыр творожный — 2 пачки',
  'Йогурты — 5 шт',
  'Творожки — 4 шт',
  'Газированные напитки — 3 бутылки',
  'Макароны — 3 пачки',
  'Печенье — 2 упаковки',
  'Семечки — 3 упаковки',
  'Огурцы — 0.5 кг',
  'Томаты — 0.5 кг'
];

// Удобные пресеты количества под каждый тип товара
const Q = {
  L4: ['1 л', '2 л', '3 л', '4 л'],
  KG_VEG: ['0.5 кг', '1 кг', '2 кг', '3 кг'],
  KG_MEAT: ['0.5 кг', '1 кг', '1.5 кг', '2 кг', '2.5 кг', '3 кг'],
  KG2: ['1 кг', '2 кг'],
  P2: ['1 пачка', '2 пачки'],
  P3: ['1 пачка', '2 пачки', '3 пачки'],
  P4: ['1 пачка', '2 пачки', '3 пачки', '4 пачки'],
  P5: ['1 пачка', '2 пачки', '3 пачки', '4 пачки', '5 пачек'],
  U2: ['1 упаковка', '2 упаковки'],
  U3: ['1 упаковка', '2 упаковки', '3 упаковки'],
  U4: ['1 упаковка', '2 упаковки', '3 упаковки', '4 упаковки'],
  S2: ['1 шт', '2 шт'],
  S3: ['1 шт', '2 шт', '3 шт'],
  S4: ['1 шт', '2 шт', '3 шт', '4 шт'],
  B3: ['1 банка', '2 банки', '3 банки'],
  BT4: ['1 бутылка', '2 бутылки', '3 бутылки', '4 бутылки'],
  PK4: ['1 пакетик', '2 пакетика', '3 пакетика', '4 пакетика']
};

const PRODUCT_CATALOG = [
  { num: 1, icon: '🥬', name: 'Овощи, фрукты, зелень', items: [
    { n: 'Картофель', q: Q.KG_VEG },
    { n: 'Огурцы', q: Q.KG_VEG },
    { n: 'Томаты', q: Q.KG_VEG },
    { n: 'Лук репчатый', q: Q.KG_VEG },
    { n: 'Морковь', q: Q.KG_VEG },
    { n: 'Бананы', q: Q.KG_VEG },
    { n: 'Яблоки', q: Q.KG_VEG },
    { n: 'Виноград', q: Q.KG_VEG },
    { n: 'Авокадо', q: Q.S4 },
    { n: 'Розмарин свежий', q: ['1 веточка', '2 веточки', '3 веточки', '4 веточки'] }
  ]},
  { num: 2, icon: '🥛', name: 'Молочные продукты и яйца', items: [
    { n: 'Молоко', q: Q.L4 },
    { n: 'Яйца куриные', q: ['1 десяток', '2 десятка'] },
    { n: 'Сыр', q: Q.P3 },
    { n: 'Сыр творожный', q: Q.P3 },
    { n: 'Творог', q: Q.S4 },
    { n: 'Творожки', q: ['1 шт', '2 шт', '4 шт'] },
    { n: 'Йогурты', q: ['1 шт', '2 шт', '4 шт', '5 шт'] },
    { n: 'Сливки', q: ['Маленькая уп.', 'Упаковка 0.5 л'] },
    { n: 'Кефир', q: Q.L4 },
    { n: 'Ряженка', q: ['Маленькая уп.', 'Большая уп.'] },
    { n: 'Молоко сгущенное', q: Q.U3 },
    { n: 'Пудинг', q: Q.S4 }
  ]},
  { num: 3, icon: '🥩', name: 'Мясо, птица и колбасы', items: [
    { n: 'Куриное филе', q: Q.KG_MEAT },
    { n: 'Говядина', q: Q.KG_MEAT },
    { n: 'Стейк из говядины', q: Q.U3 },
    { n: 'Свинина', q: Q.KG_MEAT },
    { n: 'Ветчина', q: Q.P3 },
    { n: 'Колбаса вареная', q: Q.P3 },
    { n: 'Колбаса сырокопченая', q: Q.P3 },
    { n: 'Куриный рулет', q: Q.P3 },
    { n: 'Куриное карпаччо', q: Q.P3 },
    { n: 'Мясное ассорти', q: Q.P3 }
  ]},
  { num: 4, icon: '🐟', name: 'Рыба и морепродукты', items: [
    { n: 'Форель', q: Q.S2 },
    { n: 'Паштет из лосося (риет)', q: Q.U2 },
    { n: 'Крабовые палочки', q: Q.U4 }
  ]},
  { num: 5, icon: '🥖', name: 'Хлеб и выпечка', items: [
    { n: 'Хлеб', q: Q.S3 },
    { n: 'Батон нарезной', q: Q.S3 },
    { n: 'Багет', q: Q.S3 },
    { n: 'Булочка французская', q: Q.S3 },
    { n: 'Хлебцы', q: Q.S3 },
    { n: 'Тесто дрожжевое', q: Q.S3 },
    { n: 'Тарталетки', q: Q.S3 },
    { n: 'Баранки', q: Q.S3 },
    { n: 'Крекер', q: Q.S3 }
  ]},
  { num: 6, icon: '🌾', name: 'Бакалея, крупы и макароны', items: [
    { n: 'Макароны', q: Q.P5 },
    { n: 'Рис', q: Q.U2 },
    { n: 'Гречка', q: Q.U2 },
    { n: 'Хлопья овсяные', q: Q.U2 },
    { n: 'Мука пшеничная', q: Q.KG2 },
    { n: 'Сахар', q: Q.KG2 },
    { n: 'Соль', q: Q.KG2 },
    { n: 'Масло подсолнечное', q: Q.P3 },
    { n: 'Кукуруза консервированная', q: Q.B3 },
    { n: 'Сухари панировочные', q: Q.U2 }
  ]},
  { num: 7, icon: '🥫', name: 'Соусы, приправы и специи', items: [
    { n: 'Кетчуп', q: Q.S2 },
    { n: 'Паста томатная', q: Q.S3 },
    { n: 'Мякоть томатов', q: Q.S3 },
    { n: 'Соусы (майонез, соевый и др.)', q: Q.S3 },
    { n: 'Приправа для курицы', q: Q.S3 },
    { n: 'Чеснок сушеный', q: Q.S3 },
    { n: 'Лук сушеный', q: Q.S3 },
    { n: 'Сок лимона (концентрат)', q: Q.S3 }
  ]},
  { num: 8, icon: '🍫', name: 'Снеки и сладости', items: [
    { n: 'Шоколад', q: Q.U4 },
    { n: 'Шоколадные батончики', q: Q.U4 },
    { n: 'Печенье', q: Q.U4 },
    { n: 'Пряники', q: Q.U4 },
    { n: 'Кексы / Слойки', q: Q.U4 },
    { n: 'Чипсы', q: Q.U3 },
    { n: 'Кукурузные палочки', q: Q.U3 },
    { n: 'Семечки', q: Q.U4 },
    { n: 'Смесь орехов и сухофруктов', q: Q.P3 }
  ]},
  { num: 9, icon: '🥤', name: 'Напитки', items: [
    { n: 'Сок', q: Q.P4 },
    { n: 'Газированные напитки', q: Q.BT4 },
    { n: 'Чай черный', q: Q.P2 }
  ]},
  { num: 10, icon: '🥗', name: 'Готовая еда', items: [
    { n: 'Супы быстрого приготовления', q: Q.PK4 },
    { n: 'Лапша быстрого приготовления', q: Q.U4 }
  ]},
  { num: 11, icon: '🐱', name: 'Зоотовары', items: [
    { n: 'Корм для кошек', q: Q.PK4 }
  ]},
  { num: 12, icon: '🧻', name: 'Бытовая химия и гигиена', items: [
    { n: 'Туалетная бумага', q: Q.U2 },
    { n: 'Бумажные полотенца', q: Q.U3 },
    { n: 'Средство для чистки сантехники', q: Q.S2 },
    { n: 'Прокладки женские', q: Q.S2 }
  ]}
];

// Быстрое состояние: в памяти изолята (0 мс) + синхронизация с Cloudflare KV (SHOP_KV)
let STATE_LOADED = false;
let SHOP_LIST = [];
let SHOP_BOUGHT = [];
const SHOP_CMID = {};
const LAST_PEER = {};
const AWAIT_CUSTOM = {};
const STATE_CACHE_URL = 'https://shop-state.monetflw.internal/v1';

async function loadState(env) {
  if (STATE_LOADED) return;
  try {
    if (env && env.SHOP_KV) {
      const raw = await env.SHOP_KV.get('state');
      if (raw) {
        const s = JSON.parse(raw);
        SHOP_LIST = Array.isArray(s.list) ? s.list : [];
        SHOP_BOUGHT = Array.isArray(s.bought) ? s.bought : [];
        Object.assign(SHOP_CMID, s.cmid || {});
        Object.assign(LAST_PEER, s.peer || {});
        Object.assign(AWAIT_CUSTOM, s.custom || {});
      }
      STATE_LOADED = true;
      return;
    }
    const cached = await caches.default.match(STATE_CACHE_URL);
    if (cached) {
      const s = await cached.json();
      SHOP_LIST = Array.isArray(s.list) ? s.list : [];
      SHOP_BOUGHT = Array.isArray(s.bought) ? s.bought : [];
      Object.assign(SHOP_CMID, s.cmid || {});
      Object.assign(LAST_PEER, s.peer || {});
      Object.assign(AWAIT_CUSTOM, s.custom || {});
    }
    STATE_LOADED = true;
  } catch (e) {}
}

async function saveState(env) {
  STATE_LOADED = true;
  const payload = JSON.stringify({ list: SHOP_LIST, bought: SHOP_BOUGHT, cmid: SHOP_CMID, peer: LAST_PEER, custom: AWAIT_CUSTOM });
  try {
    if (env && env.SHOP_KV) { await env.SHOP_KV.put('state', payload); return; }
    await caches.default.put(STATE_CACHE_URL, new Response(payload, { headers: { 'Cache-Control': 'max-age=86400' } }));
  } catch (e) {}
}

function vkBtn(label, color, shopAct) {
  return { action: { type: 'callback', label: String(label).slice(0, 40), payload: JSON.stringify({ shop: shopAct }) }, color };
}
function findInList(baseName) {
  const low = baseName.toLowerCase();
  return SHOP_LIST.findIndex(x => { const e = x.toLowerCase(); return e === low || e.startsWith(low + ' — '); });
}
function detectCat(item) {
  const base = item.split(' — ')[0].trim().toLowerCase();
  for (const c of PRODUCT_CATALOG) if (c.items.some(i => i.n.toLowerCase() === base)) return `${c.icon} ${c.name}`;
  for (const c of PRODUCT_CATALOG) if (c.items.some(i => i.n.toLowerCase().includes(base) || base.includes(i.n.toLowerCase()))) return `${c.icon} ${c.name}`;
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

function shortDeptName(c) {
  const map = {
    1: 'Овощи/фрукты', 2: 'Молочка', 3: 'Мясо/колбасы', 4: 'Рыба',
    5: 'Хлеб/выпечка', 6: 'Бакалея', 7: 'Соусы/специи', 8: 'Сладости',
    9: 'Напитки', 10: 'Готовая еда', 11: 'Зоотовары', 12: 'Бытовое'
  };
  return `${c.icon} ${map[c.num] || c.name.split(',')[0]}`;
}

function packButtons(items, maxRows) {
  // Короткие названия (≤14 симв.) — по 2 в ряд, длинные — на всю ширину (1 в ряд), чтобы текст не обрезался!
  const rows = [];
  let pending = null;
  for (const btn of items) {
    const isLong = btn.action.label.length > 14;
    if (isLong) {
      if (pending) { rows.push([pending]); pending = null; }
      rows.push([btn]);
    } else if (pending) {
      rows.push([pending, btn]);
      pending = null;
    } else {
      pending = btn;
    }
  }
  if (pending) rows.push([pending]);
  return maxRows ? rows.slice(0, maxRows) : rows;
}

function menuOut(page) {
  // По 1 широкой кнопке отдела в ряд (4 отдела на страницу, 3 страницы) + Назад / Вперёд снизу
  const per = 4, maxP = Math.ceil(PRODUCT_CATALOG.length / per) - 1;
  const p = Math.min(Math.max(0, Number(page) || 0), maxP);
  const slice = PRODUCT_CATALOG.slice(p * per, (p + 1) * per);
  const rows = slice.map(c => [vkBtn(`${c.icon} ${c.name}`, 'primary', `cat:${c.num}:0`)]);
  const prevP = p > 0 ? p - 1 : maxP;
  const nextP = p < maxP ? p + 1 : 0;
  rows.push([
    vkBtn('⬅️ Назад', 'secondary', `menu:${prevP}`),
    vkBtn('Вперёд ➡️', 'secondary', `menu:${nextP}`)
  ]);
  if (SHOP_LIST.length > 0) {
    rows.push([
      vkBtn(`📋 Список (${SHOP_LIST.length})`, 'secondary', 'show'),
      vkBtn('✏️ Дописать', 'primary', 'custom'),
      vkBtn('📨 Антону', 'positive', 'send')
    ]);
  } else {
    rows.push([
      vkBtn('⭐ Базовый', 'primary', 'basic'),
      vkBtn('✏️ Дописать', 'primary', 'custom'),
      vkBtn('🗑 Сброс', 'negative', 'clear')
    ]);
  }
  return { text: `🛒 Отделы (${p + 1}/${maxP + 1}) · в списке: ${SHOP_LIST.length} поз.`, vkInline: rows };
}

function catOut(catNum, page) {
  const c = PRODUCT_CATALOG[catNum - 1];
  if (!c) return menuOut(0);
  // По 1 широкой кнопке товара в ряд (4 товара на страницу) + Назад / Вперёд снизу
  const per = 4, maxP = Math.max(0, Math.ceil(c.items.length / per) - 1);
  const p = Math.min(Math.max(0, page || 0), maxP);
  const rows = c.items.slice(p * per, (p + 1) * per).map((it, idx) => {
    const j = p * per + idx;
    const on = findInList(it.n) >= 0;
    return [vkBtn(`${on ? '✅ ' : '☐ '}${it.n}`, on ? 'positive' : 'secondary', `tog:${catNum}:${j}:${p}`)];
  });
  const menuPage = Math.floor((catNum - 1) / 4);
  if (maxP > 0) {
    const prevP = p > 0 ? p - 1 : maxP;
    const nextP = p < maxP ? p + 1 : 0;
    rows.push([
      vkBtn('⬅️ Назад', 'secondary', `cat:${catNum}:${prevP}`),
      vkBtn('Вперёд ➡️', 'secondary', `cat:${catNum}:${nextP}`)
    ]);
  }
  rows.push([
    vkBtn('🗂 Отделы', 'secondary', `menu:${menuPage}`),
    vkBtn(`📋 (${SHOP_LIST.length})`, 'secondary', 'show'),
    vkBtn('📨 Антону', 'positive', 'send')
  ]);
  return { text: `${c.icon} ${c.name} (${p + 1}/${maxP + 1}) · в списке: ${SHOP_LIST.length}:`, vkInline: rows };
}

function qtyOut(catNum, idx, page) {
  const c = PRODUCT_CATALOG[catNum - 1], itemObj = c && c.items[idx];
  if (!itemObj) return catOut(catNum, page);
  const presets = itemObj.q || Q.S3;
  const rows = [];
  for (let i = 0; i < presets.length; i += 2) {
    const r = [vkBtn(presets[i], 'primary', `qty:${catNum}:${idx}:${page}:${presets[i]}`)];
    if (presets[i + 1]) r.push(vkBtn(presets[i + 1], 'primary', `qty:${catNum}:${idx}:${page}:${presets[i + 1]}`));
    rows.push(r);
  }
  rows.push([vkBtn('Без уточнения', 'positive', `qty:${catNum}:${idx}:${page}:`), vkBtn('⬅️ Назад', 'secondary', `cat:${catNum}:${page}`)]);
  return { text: `⚖️ Сколько нужно: ${itemObj.n}?`, vkInline: rows };
}

function checklistOut(page) {
  // В чек-листе товары с количеством — ставим по 1 в ряд (5 товаров + нижняя строка = 6 рядов), чтобы текст влезал полностью!
  const per = 5, maxP = Math.max(0, Math.ceil(SHOP_LIST.length / per) - 1);
  const p = Math.min(Math.max(0, page || 0), maxP);
  const rows = [];
  for (let i = p * per; i < Math.min(SHOP_LIST.length, (p + 1) * per); i++) {
    const done = SHOP_BOUGHT.includes(i);
    rows.push([vkBtn(`${done ? '✅ ' : '☐ '}${SHOP_LIST[i]}`, done ? 'positive' : 'secondary', `buy:${i}:${p}`)]);
  }
  const foot = [vkBtn(`✅ Всё купил (${SHOP_BOUGHT.length}/${SHOP_LIST.length})`, 'positive', 'done')];
  if (p < maxP) foot.push(vkBtn('Ещё ➡️', 'primary', `bpage:${p + 1}`));
  else if (p > 0) foot.push(vkBtn('⬅️ Назад', 'primary', `bpage:${p - 1}`));
  rows.push(foot);

  // В тексте тоже отмечаем купленные позиции галочкой ✅
  const groups = new Map();
  for (let i = 0; i < SHOP_LIST.length; i++) {
    const k = detectCat(SHOP_LIST[i]);
    if (!groups.has(k)) groups.set(k, []);
    groups.get(k).push({ text: SHOP_LIST[i], done: SHOP_BOUGHT.includes(i) });
  }
  const lines = ['🛒 Список покупок — отмечай купленное:'];
  for (const [cat, items] of groups) {
    lines.push('', `${cat}:`);
    for (const it of items) lines.push(`${it.done ? '✅' : '☐'} ${it.text}`);
  }
  return { text: lines.join('\n'), vkInline: rows };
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

async function handleFastShop(env, peerId, act, text) {
  const token = env.VK_TOKEN;
  await loadState(env);
  if (!act && /^(список|список покупок|создать список|каталог|продукты)$/i.test(text)) {
    const oldCmid = SHOP_CMID[peerId];
    const tasks = [sendOrEditVk(token, peerId, menuOut(0), false)];
    if (oldCmid) {
      tasks.push(vkApi(token, 'messages.delete', { peer_id: String(peerId), cmids: String(oldCmid), delete_for_all: '1' }));
    }
    await Promise.all(tasks);
    await saveState(env);
    return true;
  }
  if (!act && (AWAIT_CUSTOM[peerId] || /^(купить|дописать)\s+/i.test(text))) {
    const body = text.replace(/^(купить|дописать)\s+/i, '');
    const parts = body.split(/[,;\n]+/).map(s => s.trim()).filter(Boolean);
    for (const raw of parts) {
      const item = raw.charAt(0).toUpperCase() + raw.slice(1);
      if (findInList(item.split(' — ')[0]) < 0) SHOP_LIST.push(item);
    }
    const out = {
      text: formatGrouped('✅ Добавлено! Можете писать ещё позиции (сколько угодно раз):'),
      vkInline: [
        [vkBtn('✅ Готово (к отделам)', 'positive', 'custom_done'), vkBtn('📨 Антону', 'primary', 'send')],
        [vkBtn('🗑 Сброс', 'negative', 'clear')]
      ]
    };
    await Promise.all([sendOrEditVk(token, peerId, out, true), saveState(env)]);
    return true;
  }
  if (!act) return false;

  if (act === 'custom') {
    AWAIT_CUSTOM[peerId] = true;
    const out = {
      text: `✏️ Напишите любые позиции (через запятую или по одной, сколько угодно раз) — они сразу добавятся в список (${SHOP_LIST.length} поз.):`,
      vkInline: [[vkBtn('✅ Готово (к отделам)', 'positive', 'custom_done'), vkBtn(`📋 Список (${SHOP_LIST.length})`, 'secondary', 'show')]]
    };
    await Promise.all([sendOrEditVk(token, peerId, out, true), saveState(env)]);
    return true;
  }
  if (act === 'custom_done') {
    delete AWAIT_CUSTOM[peerId];
    await Promise.all([sendOrEditVk(token, peerId, menuOut(0), true), saveState(env)]);
    return true;
  }
  if (AWAIT_CUSTOM[peerId]) delete AWAIT_CUSTOM[peerId];

  if (act.startsWith('menu:')) { await sendOrEditVk(token, peerId, menuOut(Number(act.split(':')[1]) || 0), true); return true; }
  if (act.startsWith('cat:')) { const [, c, p] = act.split(':'); await sendOrEditVk(token, peerId, catOut(Number(c), Number(p) || 0), true); return true; }
  if (act.startsWith('tog:')) {
    const [, c, i, p] = act.split(':');
    const cat = PRODUCT_CATALOG[Number(c) - 1], itemObj = cat && cat.items[Number(i)];
    if (!itemObj) return true;
    const pos = findInList(itemObj.n);
    if (pos >= 0) { SHOP_LIST.splice(pos, 1); await Promise.all([sendOrEditVk(token, peerId, catOut(Number(c), Number(p) || 0), true), saveState(env)]); }
    else { await sendOrEditVk(token, peerId, qtyOut(Number(c), Number(i), Number(p) || 0), true); }
    return true;
  }
  if (act.startsWith('qty:')) {
    const parts = act.split(':'), c = Number(parts[1]), i = Number(parts[2]), p = Number(parts[3]) || 0, q = parts.slice(4).join(':').trim();
    const cat = PRODUCT_CATALOG[c - 1], itemObj = cat && cat.items[i];
    if (itemObj) {
      const entry = q ? `${itemObj.n} — ${q}` : itemObj.n, pos = findInList(itemObj.n);
      if (pos >= 0) SHOP_LIST[pos] = entry; else SHOP_LIST.push(entry);
    }
    await Promise.all([sendOrEditVk(token, peerId, catOut(c, p), true), saveState(env)]);
    return true;
  }
  if (act === 'basic') {
    for (const x of BASIC_WEEKLY_PACK) if (findInList(x.split(' — ')[0]) < 0) SHOP_LIST.push(x);
    await Promise.all([sendOrEditVk(token, peerId, menuOut(0), true), saveState(env)]);
    return true;
  }
  if (act === 'clear') { SHOP_LIST = []; SHOP_BOUGHT = []; await Promise.all([sendOrEditVk(token, peerId, menuOut(0), true), saveState(env)]); return true; }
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
    await saveState(env);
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
    await saveState(env);
    await sendOrEditVk(token, peerId, checklistOut(Number(p) || 0), true);
    return true;
  }
  if (act === 'done') {
    const cnt = SHOP_LIST.length;
    SHOP_LIST = []; SHOP_BOUGHT = [];
    await saveState(env);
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

      // Мгновенные callback-кнопки (message_event): без лишних сообщений в чате + параллельный ответ VK
      if (data.type === 'message_event' && env && env.VK_TOKEN) {
        const ev = data.object || {};
        const pl = typeof ev.payload === 'string' ? JSON.parse(ev.payload || '{}') : (ev.payload || {});
        if (ev.peer_id && pl && pl.shop) {
          if (ev.conversation_message_id) SHOP_CMID[ev.peer_id] = ev.conversation_message_id;
          ctx.waitUntil(Promise.all([
            vkApi(env.VK_TOKEN, 'messages.sendMessageEventAnswer', {
              event_id: String(ev.event_id || ''),
              user_id: String(ev.user_id || ev.peer_id),
              peer_id: String(ev.peer_id)
            }),
            handleFastShop(env, ev.peer_id, String(pl.shop), '')
          ]));
          return new Response('ok', { status: 200 });
        }
      }

      if (data.type === 'message_new' && env && env.VK_TOKEN) {
        const msg = data.object && (data.object.message || data.object);
        if (msg && msg.peer_id) {
          let act = '';
          try { const pl = msg.payload ? JSON.parse(msg.payload) : null; if (pl && pl.shop) act = String(pl.shop); } catch (e) {}
          const cleanText = String(msg.text || '').replace(/[^a-zа-яё0-9 ,.;-]+/gi, '').trim();
          await loadState(env);
          const isCustomMode = !!AWAIT_CUSTOM[msg.peer_id] && !/^(сегодня|месяц|отмена|помощь|список|список покупок|очистить чат)$/i.test(cleanText);
          if (act || isCustomMode || /^(список|список покупок|создать список|каталог|продукты|купить\s+|дописать\s+)/i.test(cleanText)) {
            ctx.waitUntil(handleFastShop(env, msg.peer_id, act, cleanText));
            return new Response('ok', { status: 200 });
          }
        }
      }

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
