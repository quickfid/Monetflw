import { renderShopHtml } from './shop-ui.mjs';

const GAS_URL = 'https://script.google.com/macros/s/AKfycbzVYPJTTEU3JSgtWtaNbEZlUexxo0NL183--537a5objGmKqFZv9fLvOI-Hq7WgNqHQ/exec';
const VK_CONFIRMATION = 'd8f81618';
let WORKER_ORIGIN = '';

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
    { n: 'Чеснок', q: ['1 головка', '2 головки', '3 головки'] },
    { n: 'Зелень (укроп/петрушка/лук)', q: ['1 пучок', '2 пучка', '3 пучка'] },
    { n: 'Капуста', q: ['1 кочан', '2 кочана'] },
    { n: 'Перец болгарский', q: Q.KG_VEG },
    { n: 'Шампиньоны', q: Q.U2 },
    { n: 'Бананы', q: Q.KG_VEG },
    { n: 'Яблоки', q: Q.KG_VEG },
    { n: 'Груши', q: Q.KG_VEG },
    { n: 'Виноград', q: Q.KG_VEG },
    { n: 'Апельсины / мандарины', q: Q.KG_VEG },
    { n: 'Лимоны', q: Q.S4 },
    { n: 'Авокадо', q: Q.S4 },
    { n: 'Розмарин свежий', q: ['1 веточка', '2 веточки', '3 веточки', '4 веточки'] }
  ]},
  { num: 2, icon: '🥛', name: 'Молочные продукты и яйца', items: [
    { n: 'Молоко', q: Q.L4 },
    { n: 'Яйца куриные', q: ['1 десяток', '2 десятка'] },
    { n: 'Сметана', q: ['1 банка', '2 банки'] },
    { n: 'Сливочное масло', q: Q.P3 },
    { n: 'Сыр', q: Q.P3 },
    { n: 'Сыр творожный', q: Q.P3 },
    { n: 'Сыр плавленый', q: Q.U3 },
    { n: 'Творог', q: Q.S4 },
    { n: 'Творожки', q: ['1 шт', '2 шт', '4 шт'] },
    { n: 'Сырки глазированные', q: ['2 шт', '4 шт', '6 шт'] },
    { n: 'Йогурты', q: ['1 шт', '2 шт', '4 шт', '5 шт'] },
    { n: 'Сливки', q: ['Маленькая уп.', 'Упаковка 0.5 л'] },
    { n: 'Кефир', q: Q.L4 },
    { n: 'Ряженка', q: ['Маленькая уп.', 'Большая уп.'] },
    { n: 'Молоко сгущенное', q: Q.U3 },
    { n: 'Пудинг', q: Q.S4 }
  ]},
  { num: 3, icon: '🥩', name: 'Мясо, птица и колбасы', items: [
    { n: 'Куриное филе', q: Q.KG_MEAT },
    { n: 'Куриные бёдра / голени', q: Q.KG_MEAT },
    { n: 'Индейка', q: Q.KG_MEAT },
    { n: 'Говядина', q: Q.KG_MEAT },
    { n: 'Стейк из говядины', q: Q.U3 },
    { n: 'Свинина', q: Q.KG_MEAT },
    { n: 'Фарш (говяжий / домашний)', q: ['0.5 кг', '1 кг', '1.5 кг'] },
    { n: 'Сосиски / сардельки', q: Q.U2 },
    { n: 'Ветчина', q: Q.P3 },
    { n: 'Бекон', q: Q.U2 },
    { n: 'Колбаса вареная', q: Q.P3 },
    { n: 'Колбаса сырокопченая', q: Q.P3 },
    { n: 'Куриный рулет', q: Q.P3 },
    { n: 'Куриное карпаччо', q: Q.P3 },
    { n: 'Мясное ассорти', q: Q.P3 }
  ]},
  { num: 4, icon: '🐟', name: 'Рыба и морепродукты', items: [
    { n: 'Стейки форели замороженные', q: ['2 шт', '4 шт', '6 шт'] },
    { n: 'Форель слабосолёная', q: Q.U2 },
    { n: 'Сельдь', q: Q.U2 },
    { n: 'Тунец консервированный', q: Q.B3 },
    { n: 'Минтай / треска', q: Q.KG_MEAT },
    { n: 'Паштет из лосося (риет)', q: Q.U2 },
    { n: 'Крабовые палочки', q: Q.U4 }
  ]},
  { num: 5, icon: '🥖', name: 'Хлеб и выпечка', items: [
    { n: 'Хлеб', q: Q.S3 },
    { n: 'Батон нарезной', q: Q.S3 },
    { n: 'Багет', q: Q.S3 },
    { n: 'Лаваш', q: Q.U2 },
    { n: 'Булочка французская', q: Q.S3 },
    { n: 'Круассаны / слойки', q: Q.S4 },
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
    { n: 'Масло подсолнечное', q: ['1 бутылка', '2 бутылки'] },
    { n: 'Кукуруза консервированная', q: Q.B3 },
    { n: 'Сухари панировочные', q: Q.U2 }
  ]},
  { num: 7, icon: '🥫', name: 'Соусы, приправы и специи', items: [
    { n: 'Масло оливковое', q: ['1 бутылка', '2 бутылки'] },
    { n: 'Майонез', q: Q.U2 },
    { n: 'Кетчуп', q: Q.S2 },
    { n: 'Паста томатная', q: Q.S3 },
    { n: 'Мякоть томатов', q: Q.S3 },
    { n: 'Соевый соус', q: ['1 бутылка', '2 бутылки'] },
    { n: 'Горчица', q: Q.S2 },
    { n: 'Уксус', q: ['1 бутылка'] },
    { n: 'Перец чёрный / паприка / лавр', q: Q.PK4 },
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
    { n: 'Пельмени', q: Q.U2 },
    { n: 'Вареники', q: Q.U2 },
    { n: 'Блинчики', q: Q.U2 },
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
    { n: 'Санокс', q: Q.S2 },
    { n: 'Азелит', q: ['1 шт'] },
    { n: 'Прокладки женские', q: Q.S2 }
  ]}
];

// Быстрое состояние: в памяти изолята (0 мс) + синхронизация с Cloudflare KV (SHOP_KV)
let STATE_LOADED = false;
let SHOP_LIST = [];
let SHOP_BOUGHT = [];
let LAST_SENT_LIST = [];
const SHOP_CMID = {};
const LAST_PEER = {};
const AWAIT_CUSTOM = {};
const AWAIT_SUM = {};
const SEEN_EVENTS = new Map(); // Защита от двойных нажатий (TTL 30 сек)
const STATE_CACHE_URL = 'https://shop-state.monetflw.internal/v1';

function isDupEvent(eventId) {
  if (!eventId) return false;
  const now = Date.now();
  for (const [k, ts] of SEEN_EVENTS) if (now - ts > 30000) SEEN_EVENTS.delete(k);
  if (SEEN_EVENTS.has(eventId)) return true;
  SEEN_EVENTS.set(eventId, now);
  return false;
}

async function loadState(env, forceFresh) {
  if (STATE_LOADED && !forceFresh) return;
  try {
    if (env && env.SHOP_KV) {
      const raw = await env.SHOP_KV.get('state');
      if (raw) {
        const s = JSON.parse(raw);
        SHOP_LIST = Array.isArray(s.list) ? s.list : [];
        SHOP_BOUGHT = Array.isArray(s.bought) ? s.bought : [];
        LAST_SENT_LIST = Array.isArray(s.lastSent) ? s.lastSent : [];
        Object.assign(SHOP_CMID, s.cmid || {});
        Object.assign(LAST_PEER, s.peer || {});
        Object.assign(AWAIT_CUSTOM, s.custom || {});
        Object.assign(AWAIT_SUM, s.sum || {});
      }
      STATE_LOADED = true;
      return;
    }
    if (typeof caches !== 'undefined' && caches.default) {
      const cached = await caches.default.match(STATE_CACHE_URL);
      if (cached) {
        const s = await cached.json();
        SHOP_LIST = Array.isArray(s.list) ? s.list : [];
        SHOP_BOUGHT = Array.isArray(s.bought) ? s.bought : [];
        LAST_SENT_LIST = Array.isArray(s.lastSent) ? s.lastSent : [];
        Object.assign(SHOP_CMID, s.cmid || {});
        Object.assign(LAST_PEER, s.peer || {});
        Object.assign(AWAIT_CUSTOM, s.custom || {});
        Object.assign(AWAIT_SUM, s.sum || {});
      }
      STATE_LOADED = true;
      return;
    }
    // Постоянное хранилище для Yandex Cloud Functions через Google Apps Script (PropertiesService)
    const r = await fetch(GAS_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ action: 'getShopState', token: 'mf9kX2pQ7vL4nR8wZ3cB6yH1jT5dN0sA4eG8' }),
      redirect: 'follow'
    });
    const j = await r.json().catch(() => null);
    if (j && j.ok && j.state) {
      const s = JSON.parse(j.state);
      SHOP_LIST = Array.isArray(s.list) ? s.list : [];
      SHOP_BOUGHT = Array.isArray(s.bought) ? s.bought : [];
      LAST_SENT_LIST = Array.isArray(s.lastSent) ? s.lastSent : [];
      Object.assign(SHOP_CMID, s.cmid || {});
      Object.assign(LAST_PEER, s.peer || {});
      Object.assign(AWAIT_CUSTOM, s.custom || {});
      Object.assign(AWAIT_SUM, s.sum || {});
    }
    STATE_LOADED = true;
  } catch (e) {}
}

async function saveState(env) {
  STATE_LOADED = true;
  const payload = JSON.stringify({
    list: SHOP_LIST, bought: SHOP_BOUGHT, lastSent: LAST_SENT_LIST,
    cmid: SHOP_CMID, peer: LAST_PEER, custom: AWAIT_CUSTOM, sum: AWAIT_SUM
  });
  try {
    if (env && env.SHOP_KV) { await env.SHOP_KV.put('state', payload); return; }
    if (typeof caches !== 'undefined' && caches.default) {
      await caches.default.put(STATE_CACHE_URL, new Response(payload, { headers: { 'Cache-Control': 'max-age=86400' } }));
      return;
    }
    await fetch(GAS_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ action: 'setShopState', token: 'mf9kX2pQ7vL4nR8wZ3cB6yH1jT5dN0sA4eG8', state: payload }),
      redirect: 'follow'
    });
  } catch (e) {}
}

function vkBtn(label, color, shopAct) {
  return { action: { type: 'callback', label: String(label).slice(0, 40), payload: JSON.stringify({ shop: shopAct }) }, color };
}
function findInList(baseName) {
  const low = baseName.toLowerCase();
  return SHOP_LIST.findIndex(x => { const e = x.toLowerCase(); return e === low || e.startsWith(low + ' — '); });
}
const DEPT_KEYWORDS = [
  [1, /(яблок|груш|манго|киви|лимон|апельсин|мандарин|клубник|малин|ягод|зелен|укроп|петрушк|салат|капуст|перец|кабач|баклаж|чеснок|свекл|тыкв|редис|шампиньон|гриб)/i],
  [2, /(молок|кефир|ряженк|йогурт|творог|сметан|сливк|сыр|масл|яйц|маргарин)/i],
  [3, /(мяс|куриц|индейк|говядин|свинин|фарш|колбас|сосиск|сардельк|бекон|ветчин|карпачч|рулет|стейк|шашлык)/i],
  [4, /(рыб|форел|сёмг|семг|лосос|креветк|кальмар|миди|икр|сельд|тунец|краб|морепродукт)/i],
  [5, /(хлеб|батон|багет|булочк|лаваш|круассан|пирож|тест|сухар|сушк|баранк|крекер|тортиль)/i],
  [6, /(рис|гречк|макарон|спагетт|круп|овсян|мук|сахар|соль|горох|фасол|чечевиц|кускус|булгур|хлопь)/i],
  [7, /(соус|кетчуп|майонез|горчиц|уксус|масло олив|масло подсол|спец|приправ|перец мол|кориц|паприк|томатн|песто|соев)/i],
  [8, /(шоколад|конфет|печень|вафл|торт|пирожн|зефир|мармелад|пастил|халв|морожен|орех|сухофрукт|чипс|снек)/i],
  [9, /(вод|сок|морс|компот|чай|кофе|какао|лимонад|кол|энергетик|пиво|вино|напиток|квас)/i],
  [10, /(салат готов|пицц|ролл|суши|блин|сырник|пельмен|вареник|котлет|шаурм|сэндвич)/i],
  [11, /(корм|наполнител|кошк|кот|собак|лакомств|зоо)/i],
  [12, /(бумаг|салфетк|полотенц|порошок|гел|мыл|шампун|паст|щётк|щетк|губк|мешк|пакет|фольг|плёнк|пленк|батарейк|лампочк|средств|таблетк|кондиционер|отбеливат)/i]
];

function detectCat(item) {
  const base = item.split(' — ')[0].trim().toLowerCase();
  for (const c of PRODUCT_CATALOG) if (c.items.some(i => i.n.toLowerCase() === base)) return `${c.icon} ${c.name}`;
  for (const c of PRODUCT_CATALOG) if (c.items.some(i => i.n.toLowerCase().includes(base) || base.includes(i.n.toLowerCase()))) return `${c.icon} ${c.name}`;
  for (const [num, re] of DEPT_KEYWORDS) {
    if (re.test(base)) {
      const c = PRODUCT_CATALOG[num - 1];
      if (c) return `${c.icon} ${c.name}`;
    }
  }
  return '📦 Дополнительно';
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

function removeOut(page) {
  if (!SHOP_LIST.length) return menuOut(0);
  const per = 4, maxP = Math.max(0, Math.ceil(SHOP_LIST.length / per) - 1);
  const p = Math.min(Math.max(0, Number(page) || 0), maxP);
  const rows = SHOP_LIST.slice(p * per, (p + 1) * per).map((item, idx) => [
    vkBtn(`❌ ${item}`, 'negative', `rm:${p * per + idx}:${p}`)
  ]);
  if (maxP > 0) {
    const prevP = p > 0 ? p - 1 : maxP;
    const nextP = p < maxP ? p + 1 : 0;
    rows.push([vkBtn('⬅️ Назад', 'secondary', `rmlist:${prevP}`), vkBtn('Вперёд ➡️', 'secondary', `rmlist:${nextP}`)]);
  }
  rows.push([vkBtn('📋 К списку', 'secondary', 'show'), vkBtn('🗂 Отделы', 'primary', 'menu:0')]);
  return { text: `➖ Нажмите на позицию, чтобы удалить её (${p + 1}/${maxP + 1}):`, vkInline: rows };
}

function menuOut(page, peerId) {
  // 3 широких отдела на страницу (4 страницы) + 3 ряда по 2 широкие кнопки — НИ ОДНОЙ узкой кнопки!
  const per = 3, maxP = Math.ceil(PRODUCT_CATALOG.length / per) - 1;
  const p = Math.min(Math.max(0, Number(page) || 0), maxP);
  const slice = PRODUCT_CATALOG.slice(p * per, (p + 1) * per);
  const rows = slice.map(c => [vkBtn(`${c.icon} ${c.name}`, 'primary', `cat:${c.num}:0`)]);
  const prevP = p > 0 ? p - 1 : maxP;
  const nextP = p < maxP ? p + 1 : 0;
  rows.push([
    vkBtn('⬅️ Назад', 'secondary', `menu:${prevP}`),
    vkBtn('Вперёд ➡️', 'secondary', `menu:${nextP}`)
  ]);
  const shopLink = WORKER_ORIGIN.includes('functions.yandexcloud.net')
    ? `${WORKER_ORIGIN}?page=shop&peer=${peerId || ''}`
    : `${WORKER_ORIGIN}/shop?peer=${peerId || ''}`;
  const fullScreenBtn = WORKER_ORIGIN
    ? { action: { type: 'open_link', link: shopLink, label: '📱 На весь экран' } }
    : vkBtn('✏️ Дописать', 'primary', 'custom');
  rows.push([
    fullScreenBtn,
    vkBtn('⭐ Базовый набор', 'primary', 'basic')
  ]);
  rows.push([
    vkBtn(`📋 Список (${SHOP_LIST.length})`, 'secondary', 'show'),
    SHOP_LIST.length > 0 ? vkBtn('📨 Антону', 'positive', 'send') : vkBtn('✏️ Дописать', 'primary', 'custom')
  ]);
  return { text: `🛒 Отделы (${p + 1}/${maxP + 1}) · в списке: ${SHOP_LIST.length} поз.`, vkInline: rows };
}

function catOut(catNum, page) {
  const c = PRODUCT_CATALOG[catNum - 1];
  if (!c) return menuOut(0);
  // По 1 широкой кнопке товара в ряд (4 товара на страницу) + по 2 широкие кнопки навигации снизу
  const per = 4, maxP = Math.max(0, Math.ceil(c.items.length / per) - 1);
  const p = Math.min(Math.max(0, page || 0), maxP);
  const rows = c.items.slice(p * per, (p + 1) * per).map((it, idx) => {
    const j = p * per + idx;
    const on = findInList(it.n) >= 0;
    return [vkBtn(`${on ? '✅ ' : '☐ '}${it.n}`, on ? 'positive' : 'secondary', `tog:${catNum}:${j}:${p}`)];
  });
  const menuPage = Math.floor((catNum - 1) / 3);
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
    vkBtn(`📋 Список (${SHOP_LIST.length})`, 'secondary', 'show')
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
  if (res && res.error) console.error('VK ERR:', JSON.stringify(res.error), 'KB:', kb);
  const cmid = res && res.response && res.response[0] && res.response[0].conversation_message_id;
  if (cmid && kb) SHOP_CMID[peerId] = cmid;
  return res;
}

function snackbarFor(act) {
  if (act === 'basic') return '⭐ Добавлен базовый набор';
  if (act === 'repeat') return '🔁 Прошлый список восстановлен';
  if (act === 'clear') return '🗑 Список очищен';
  if (act === 'send') return '📨 Список отправлен Антону!';
  if (act === 'done') return '✅ Покупки завершены!';
  if (act.startsWith('rm:')) return '➖ Позиция удалена';
  if (act.startsWith('qty:')) return '✅ Добавлено в список';
  return '';
}

async function handleFastShop(env, peerId, act, text) {
  const token = env.VK_TOKEN;
  const needFresh = !act || /^(show|send|done|repeat)$/.test(act) || /^(buy|bpage|rm|rmlist):/.test(act);
  await loadState(env, needFresh);
  if (peerId) LAST_PEER.any = peerId;

  // Автозапись суммы чека в бюджет после нажатия «✅ Всё купил»
  if (!act && AWAIT_SUM[peerId] && /^\d+([.,]\d{1,2})?$/.test(text.replace(/\s+/g, ''))) {
    const sum = text.replace(/\s+/g, '').replace(',', '.');
    delete AWAIT_SUM[peerId];
    const gasBody = JSON.stringify({
      type: 'message_new',
      object: { message: { peer_id: peerId, from_id: peerId, text: `Продукты ${sum} Магазин` } }
    });
    await Promise.all([
      saveState(env),
      fetch(GAS_URL, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: gasBody, redirect: 'follow' }),
      sendOrEditVk(token, peerId, { text: `💳 Записал в бюджет: Продукты — ${sum} ₽ (Магазин)!` }, false)
    ]);
    return true;
  }

  if (!act && /^(список|список покупок|создать список|каталог|продукты)$/i.test(text)) {
    delete AWAIT_SUM[peerId];
    const oldCmid = SHOP_CMID[peerId];
    const tasks = [sendOrEditVk(token, peerId, menuOut(0, peerId), false)];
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

  if (act.startsWith('menu:')) { await sendOrEditVk(token, peerId, menuOut(Number(act.split(':')[1]) || 0, peerId), true); return true; }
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
  if (act === 'repeat') {
    if (LAST_SENT_LIST.length) {
      for (const x of LAST_SENT_LIST) if (findInList(x.split(' — ')[0]) < 0) SHOP_LIST.push(x);
    }
    await Promise.all([sendOrEditVk(token, peerId, menuOut(0), true), saveState(env)]);
    return true;
  }
  if (act.startsWith('rmlist:')) {
    await sendOrEditVk(token, peerId, removeOut(Number(act.split(':')[1]) || 0), true);
    return true;
  }
  if (act.startsWith('rm:')) {
    const [, idx, p] = act.split(':');
    const i = Number(idx);
    if (i >= 0 && i < SHOP_LIST.length) SHOP_LIST.splice(i, 1);
    await Promise.all([sendOrEditVk(token, peerId, removeOut(Number(p) || 0), true), saveState(env)]);
    return true;
  }
  if (act === 'show') {
    const showRows = [[vkBtn('➕ Выбрать ещё', 'primary', 'menu:0'), vkBtn('📨 Антону', 'positive', 'send')]];
    if (SHOP_LIST.length > 0) {
      showRows.push([vkBtn('➖ Убрать позицию', 'secondary', 'rmlist:0'), vkBtn('🗑 Сброс', 'negative', 'clear')]);
    } else if (LAST_SENT_LIST.length > 0) {
      showRows.push([vkBtn('🔁 Прошлый список', 'primary', 'repeat')]);
    }
    await sendOrEditVk(token, peerId, { text: formatGrouped('🛒 Текущий список покупок:'), vkInline: showRows }, true);
    return true;
  }
  if (act === 'send') {
    if (!SHOP_LIST.length) { await sendOrEditVk(token, peerId, menuOut(0), true); return true; }
    SHOP_BOUGHT = [];
    LAST_SENT_LIST = SHOP_LIST.slice();
    LAST_PEER.sender = peerId;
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
    await Promise.all([sendOrEditVk(token, peerId, checklistOut(Number(p) || 0), true), saveState(env)]);
    return true;
  }
  if (act === 'done') {
    const cnt = SHOP_LIST.length;
    const boughtCnt = SHOP_BOUGHT.length === 0 ? cnt : SHOP_BOUGHT.length;
    const missing = SHOP_BOUGHT.length === 0 ? [] : SHOP_LIST.filter((_, idx) => !SHOP_BOUGHT.includes(idx));
    const senderPeer = LAST_PEER.sender;
    SHOP_LIST = []; SHOP_BOUGHT = [];
    AWAIT_SUM[peerId] = true;
    const summaryText = cnt > 0 ? ` (${boughtCnt}/${cnt})` : '';
    const tasks = [
      saveState(env),
      sendOrEditVk(token, peerId, {
        text: `✅ Отлично, список закрыт${summaryText}!\n💰 Записать поход в магазин в бюджет? Просто напиши сумму чека (например: 4850).`
      }, true)
    ];
    if (senderPeer && senderPeer !== peerId) {
      const note = missing.length
        ? `✅ Антон закончил покупки (${boughtCnt}/${cnt})!\n⚠️ Не нашлось:\n• ${missing.join('\n• ')}`
        : `✅ Антон всё купил по списку${summaryText}!`;
      tasks.push(sendOrEditVk(token, senderPeer, { text: note }, false));
    }
    await Promise.all(tasks);
    return true;
  }
  return false;
}

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    WORKER_ORIGIN = (env && env.YC_FUNC_URL) || url.origin;

    // Полноэкранная мобильная страница списка покупок (GET /shop) — таймаут KV 400 мс, чтобы страница открывалась мгновенно!
    if (request.method === 'GET' && url.pathname === '/shop') {
      await Promise.race([loadState(env, true), new Promise(r => setTimeout(r, 400))]);
      const html = renderShopHtml(PRODUCT_CATALOG, BASIC_WEEKLY_PACK, SHOP_LIST, LAST_SENT_LIST);
      return new Response(html, {
        headers: {
          'Content-Type': 'text/html; charset=utf-8',
          'Cache-Control': 'no-store',
          'X-Content-Type-Options': 'nosniff'
        }
      });
    }

    // API для мобильной страницы: получить актуальный список из SHOP_KV
    if (request.method === 'GET' && url.pathname === '/api/shop') {
      await loadState(env, true);
      return new Response(JSON.stringify({ list: SHOP_LIST, lastSent: LAST_SENT_LIST }), {
        headers: { 'Content-Type': 'application/json; charset=utf-8' }
      });
    }

    // API для мобильной страницы: сохранить список или отправить Антону в VK
    if (request.method === 'POST' && url.pathname === '/api/shop') {
      try {
        const body = await request.json();
        await loadState(env, true);
        if (Array.isArray(body.list)) SHOP_LIST = body.list.map(x => String(x).trim()).filter(Boolean);
        if (body.action === 'send' && SHOP_LIST.length > 0 && env && env.VK_TOKEN) {
          SHOP_BOUGHT = [];
          LAST_SENT_LIST = SHOP_LIST.slice();
          const sender = Number(body.peerId) || 0;
          if (sender) LAST_PEER.sender = sender;
          const ANTON_VK_ID = 202608178;
          const target = LAST_PEER.anton || ANTON_VK_ID || sender || LAST_PEER.any || 0;
          await saveState(env);
          if (target) {
            try {
              const r = await sendOrEditVk(env.VK_TOKEN, target, checklistOut(0), false);
              console.log('VK SEND RESULT:', JSON.stringify(r));
              if (sender && target !== sender) {
                await sendOrEditVk(env.VK_TOKEN, sender, { text: `📨 Список (${SHOP_LIST.length} поз.) отправлен Антону!` }, false);
              }
            } catch (e) {
              console.error('VK SEND ERROR:', String(e));
            }
          }
          return new Response(JSON.stringify({ ok: true, sent: true, target }), { headers: { 'Content-Type': 'application/json' } });
        }
        await saveState(env);
        return new Response(JSON.stringify({ ok: true }), { headers: { 'Content-Type': 'application/json' } });
      } catch (e) {
        return new Response(JSON.stringify({ ok: false, error: String(e) }), { status: 400, headers: { 'Content-Type': 'application/json' } });
      }
    }

    if (request.method !== 'POST') return new Response('ok');
    const body = await request.text();
    try {
      const data = JSON.parse(body);
      if (data.type === 'confirmation') return new Response(VK_CONFIRMATION, { status: 200 });
      // Проверка секретного ключа VK Callback API (если задан env.VK_SECRET)
      if (env && env.VK_SECRET && data.secret !== env.VK_SECRET) {
        return new Response('forbidden', { status: 403 });
      }

      // Мгновенные callback-кнопки (message_event): без лишних сообщений + snackbar + защита от дублей
      if (data.type === 'message_event' && env && env.VK_TOKEN) {
        const ev = data.object || {};
        if (isDupEvent(ev.event_id)) return new Response('ok', { status: 200 });
        const pl = typeof ev.payload === 'string' ? JSON.parse(ev.payload || '{}') : (ev.payload || {});
        if (ev.peer_id && pl && pl.shop) {
          if (ev.conversation_message_id) SHOP_CMID[ev.peer_id] = ev.conversation_message_id;
          const act = String(pl.shop);
          const snack = snackbarFor(act);
          const ansParams = {
            event_id: String(ev.event_id || ''),
            user_id: String(ev.user_id || ev.peer_id),
            peer_id: String(ev.peer_id)
          };
          if (snack) ansParams.event_data = JSON.stringify({ type: 'show_snackbar', text: snack });
          ctx.waitUntil(Promise.all([
            vkApi(env.VK_TOKEN, 'messages.sendMessageEventAnswer', ansParams),
            handleFastShop(env, ev.peer_id, act, '')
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
          const isSumMode = !!AWAIT_SUM[msg.peer_id] && /^\d+([.,]\d{1,2})?$/.test(cleanText.replace(/\s+/g, ''));
          if (act || isCustomMode || isSumMode || /^(список|список покупок|создать список|каталог|продукты)$/i.test(cleanText) || /^(купить|дописать)\s+/i.test(cleanText)) {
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
