// Оптимизированная мобильная полноэкранная страница списка покупок (GET /shop)
export function renderShopHtml(catalog, basicPack, initialList = [], initialLastSent = []) {
  const catJson = JSON.stringify(catalog);
  const basicJson = JSON.stringify(basicPack);
  const initListJson = JSON.stringify(initialList);
  const initLastJson = JSON.stringify(initialLastSent);
  return `<!DOCTYPE html>
<html lang="ru">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no,viewport-fit=cover">
<title>Список покупок</title>
<style>
  :root {
    --bg: #f4f6f9; --card: #ffffff; --text: #16181d; --sub: #6b7280;
    --border: #e5e7eb; --accent: #2688eb; --green: #16a34a; --red: #ef4444;
    --chip: #eef2f6; --chip-on: #dbeafe; --chip-on-text: #1d4ed8;
  }
  @media (prefers-color-scheme: dark) {
    :root {
      --bg: #0f1115; --card: #1a1d24; --text: #f3f4f6; --sub: #9ca3af;
      --border: #2a2f3a; --accent: #4aa3ff; --green: #22c55e; --red: #f87171;
      --chip: #252a34; --chip-on: #1e3a5f; --chip-on-text: #93c5fd;
    }
  }
  * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
  html { scroll-behavior: smooth; }
  body { margin: 0; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; background: var(--bg); color: var(--text); padding-bottom: 96px; touch-action: manipulation; }
  button { touch-action: manipulation; font-family: inherit; }
  header { position: sticky; top: 0; z-index: 20; background: var(--card); border-bottom: 1px solid var(--border); padding: 10px 14px 8px; }
  .top-row { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 8px; }
  h1 { margin: 0; font-size: 18px; font-weight: 700; }
  .badge { background: var(--accent); color: #fff; border-radius: 999px; padding: 3px 10px; font-size: 13px; font-weight: 700; }
  .search-wrap { position: relative; }
  .search { width: 100%; padding: 10px 36px 10px 14px; border-radius: 12px; border: 1px solid var(--border); background: var(--bg); color: var(--text); font-size: 16px; outline: none; }
  .search-clr { position: absolute; right: 6px; top: 50%; transform: translateY(-50%); border: none; background: none; color: var(--sub); font-size: 18px; padding: 6px 8px; display: none; cursor: pointer; }
  .pills { display: flex; gap: 6px; overflow-x: auto; padding: 8px 0 2px; scrollbar-width: none; }
  .pills::-webkit-scrollbar { display: none; }
  .pill { flex: 0 0 auto; padding: 6px 11px; border-radius: 999px; border: 1px solid var(--border); background: var(--bg); color: var(--text); font-size: 13px; font-weight: 600; cursor: pointer; white-space: nowrap; }
  .pill.has { border-color: var(--green); color: var(--green); }
  .actions { display: flex; gap: 8px; padding: 10px 14px 4px; }
  .btn-sm { flex: 1; padding: 10px 8px; border-radius: 12px; border: 1px solid var(--border); background: var(--card); color: var(--text); font-size: 13.5px; font-weight: 600; cursor: pointer; text-align: center; }
  .btn-sm.primary { background: var(--accent); color: #fff; border-color: var(--accent); }
  .btn-sm.danger { color: var(--red); flex: 0.7; }
  .custom-box { display: flex; gap: 8px; padding: 6px 14px 10px; }
  .custom-box input { flex: 1; padding: 10px 14px; border-radius: 12px; border: 1px solid var(--border); background: var(--card); color: var(--text); font-size: 15px; outline: none; }
  .custom-box button { padding: 0 18px; border-radius: 12px; border: none; background: var(--accent); color: #fff; font-size: 20px; font-weight: 700; cursor: pointer; }
  .depts { padding: 2px 12px; display: flex; flex-direction: column; gap: 10px; }
  .dept { background: var(--card); border-radius: 14px; border: 1px solid var(--border); overflow: hidden; scroll-margin-top: 148px; }
  .dept.hidden { display: none; }
  .dept-head { display: flex; align-items: center; justify-content: space-between; padding: 13px 14px; cursor: pointer; user-select: none; }
  .dept-title { font-size: 15.5px; font-weight: 600; display: flex; align-items: center; gap: 8px; }
  .dept-meta { display: flex; align-items: center; gap: 8px; font-size: 12px; color: var(--sub); }
  .dept-cnt { background: var(--green); color: #fff; border-radius: 999px; padding: 2px 8px; font-size: 12px; font-weight: 700; display: none; }
  .dept-cnt.show { display: inline-block; }
  .dept-body { display: none; border-top: 1px solid var(--border); }
  .dept.open .dept-body { display: block; }
  .item { padding: 11px 14px; border-bottom: 1px solid var(--border); }
  .item:last-child { border-bottom: none; }
  .item.hidden { display: none; }
  .item-row { display: flex; align-items: center; justify-content: space-between; gap: 10px; cursor: pointer; }
  .item-name { font-size: 15.5px; line-height: 1.3; }
  .item-qty { font-size: 13px; color: var(--accent); font-weight: 600; margin-top: 2px; min-height: 0; }
  .check { width: 26px; height: 26px; border-radius: 8px; border: 2px solid var(--border); display: flex; align-items: center; justify-content: center; flex-shrink: 0; font-size: 15px; transition: background .12s, border-color .12s; }
  .item.on .check { background: var(--green); border-color: var(--green); color: #fff; }
  .chips { display: none; flex-wrap: wrap; gap: 7px; margin-top: 9px; }
  .item.on .chips { display: flex; }
  .chip { padding: 8px 12px; border-radius: 10px; background: var(--chip); color: var(--text); font-size: 14px; font-weight: 500; border: none; cursor: pointer; }
  .chip.active { background: var(--chip-on); color: var(--chip-on-text); font-weight: 700; }
  .bar { position: fixed; left: 0; right: 0; bottom: 0; z-index: 30; background: var(--card); border-top: 1px solid var(--border); padding: 10px 14px calc(10px + env(safe-area-inset-bottom)); display: flex; gap: 10px; }
  .bar button { flex: 1; padding: 14px 12px; border-radius: 14px; border: none; font-size: 15px; font-weight: 700; cursor: pointer; }
  .bar .cart-btn { background: var(--chip); color: var(--text); flex: 0.85; }
  .bar .send-btn { background: var(--green); color: #fff; flex: 1.35; }
  .bar .send-btn:disabled { opacity: 0.45; }
  .modal-bg { position: fixed; inset: 0; z-index: 40; background: rgba(0,0,0,0.52); display: none; align-items: flex-end; }
  .modal-bg.open { display: flex; }
  .modal { background: var(--card); width: 100%; max-height: 82vh; border-radius: 20px 20px 0 0; padding: 16px; overflow-y: auto; }
  .modal-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
  .cart-cat { font-size: 13px; font-weight: 700; color: var(--sub); margin: 12px 0 4px; text-transform: uppercase; letter-spacing: .02em; }
  .cart-item { display: flex; justify-content: space-between; align-items: center; padding: 9px 0; border-bottom: 1px solid var(--border); font-size: 15px; }
  .rm-btn { border: none; background: none; color: var(--red); font-size: 18px; padding: 4px 10px; cursor: pointer; }
  .toast { position: fixed; top: 14px; left: 50%; transform: translateX(-50%); z-index: 50; background: #111827; color: #fff; padding: 10px 16px; border-radius: 12px; font-size: 14px; font-weight: 600; display: none; box-shadow: 0 6px 20px rgba(0,0,0,0.28); white-space: nowrap; }
</style>
</head>
<body>
<div class="toast" id="toast"></div>
<header>
  <div class="top-row">
    <h1>🛒 Список покупок</h1>
    <span class="badge" id="cntBadge">0 поз.</span>
  </div>
  <div class="search-wrap">
    <input class="search" id="search" type="search" placeholder="🔍 Поиск по всем отделам...">
    <button class="search-clr" id="searchClr" onclick="clearSearch()">✕</button>
  </div>
  <div class="pills" id="pills"></div>
</header>

<div class="actions">
  <button class="btn-sm primary" onclick="addBasic()">⭐ Базовый</button>
  <button class="btn-sm" id="repeatBtn" onclick="addRepeat()" style="display:none">🔁 Прошлый</button>
  <button class="btn-sm danger" onclick="clearAll()">🗑 Сброс</button>
</div>

<div class="custom-box">
  <input id="customInput" type="text" placeholder="✏️ Дописать своё (через запятую)...">
  <button onclick="addCustom()">+</button>
</div>

<div class="depts" id="depts"></div>

<div class="bar">
  <button class="cart-btn" onclick="openCart()">📋 Корзина (<span id="barCnt">0</span>)</button>
  <button class="send-btn" id="sendBtn" onclick="sendToAnton()">📨 Отправить Антону</button>
</div>

<div class="modal-bg" id="cartModal" onclick="if(event.target===this)closeCart()">
  <div class="modal">
    <div class="modal-head">
      <h2 style="margin:0;font-size:18px">📋 Корзина</h2>
      <div>
        <button class="btn-sm" style="padding:6px 10px;margin-right:6px" onclick="copyCart()">📋 Копировать</button>
        <button class="rm-btn" style="color:var(--sub)" onclick="closeCart()">✕</button>
      </div>
    </div>
    <div id="cartList"></div>
  </div>
</div>

<script>
const CATALOG = ${catJson};
const BASIC = ${basicJson};
const peerId = new URLSearchParams(location.search).get('peer') || '';
const API_URL = location.pathname.endsWith('/shop') ? '/api/shop' : (location.pathname + '?api=shop');
const LS_KEY = 'monetflw_shop_v1';
let list = [];
let lastSent = [];
const itemEls = new Map();
const deptEls = new Map();
const pillEls = new Map();
let saveTimer = null;

function buzz() { try { if (navigator.vibrate) navigator.vibrate(10); } catch (e) {} }
function toast(msg) {
  const t = document.getElementById('toast');
  t.textContent = msg; t.style.display = 'block';
  clearTimeout(t._tm); t._tm = setTimeout(() => t.style.display = 'none', 2200);
}
function findIdx(baseName) {
  const low = baseName.toLowerCase();
  return list.findIndex(x => { const e = x.toLowerCase(); return e === low || e.startsWith(low + ' — '); });
}
function getQty(baseName) {
  const i = findIdx(baseName);
  if (i < 0) return null;
  const parts = list[i].split(' — ');
  return parts.length > 1 ? parts.slice(1).join(' — ') : '';
}
function scheduleSave() {
  try { localStorage.setItem(LS_KEY, JSON.stringify({ list, lastSent })); } catch (e) {}
  clearTimeout(saveTimer);
  saveTimer = setTimeout(() => {
    fetch(API_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ action: 'save', list, peerId })
    }).catch(() => {});
  }, 300);
}

// Строим DOM один раз — потом обновляем только конкретный элемент (<1 мс, без дёрганья скролла!)
function buildOnce() {
  const pillsBox = document.getElementById('pills');
  const deptsBox = document.getElementById('depts');
  const pFrag = document.createDocumentFragment();
  const dFrag = document.createDocumentFragment();

  for (const d of CATALOG) {
    const p = document.createElement('button');
    p.className = 'pill';
    p.textContent = d.icon + ' ' + d.name.split(',')[0].split(' ')[0];
    p.onclick = () => {
      const card = deptEls.get(d.num);
      if (!card) return;
      card.classList.add('open');
      card.querySelector('.arrow').textContent = '▲';
      card.scrollIntoView({ behavior: 'smooth', block: 'start' });
    };
    pillEls.set(d.num, p);
    pFrag.appendChild(p);

    const card = document.createElement('div');
    card.className = 'dept' + (d.num === 1 ? ' open' : '');
    const head = document.createElement('div');
    head.className = 'dept-head';
    head.innerHTML = '<div class="dept-title"><span>' + d.icon + '</span><span>' + d.name + '</span></div>'
      + '<div class="dept-meta"><span class="dept-cnt"></span><span class="arrow">' + (d.num === 1 ? '▲' : '▼') + '</span></div>';
    head.onclick = () => {
      const open = card.classList.toggle('open');
      head.querySelector('.arrow').textContent = open ? '▲' : '▼';
    };
    card.appendChild(head);

    const body = document.createElement('div');
    body.className = 'dept-body';
    for (const it of d.items) {
      const el = document.createElement('div');
      el.className = 'item';
      el.dataset.low = it.n.toLowerCase();

      const row = document.createElement('div');
      row.className = 'item-row';
      row.innerHTML = '<div><div class="item-name">' + it.n + '</div><div class="item-qty"></div></div><div class="check"></div>';
      row.onclick = () => toggleItem(it.n, (it.q && it.q[0]) || '', d.num);
      el.appendChild(row);

      if (it.q && it.q.length) {
        const chips = document.createElement('div');
        chips.className = 'chips';
        for (const opt of it.q) {
          const b = document.createElement('button');
          b.className = 'chip';
          b.textContent = opt;
          b.dataset.opt = opt;
          b.onclick = (e) => { e.stopPropagation(); setQty(it.n, opt, d.num); };
          chips.appendChild(b);
        }
        el.appendChild(chips);
      }
      itemEls.set(it.n, el);
      body.appendChild(el);
    }
    card.appendChild(body);
    deptEls.set(d.num, card);
    dFrag.appendChild(card);
  }
  pillsBox.appendChild(pFrag);
  deptsBox.appendChild(dFrag);
}

function syncItemEl(name) {
  const el = itemEls.get(name);
  if (!el) return;
  const q = getQty(name);
  const on = q !== null;
  el.classList.toggle('on', on);
  el.querySelector('.check').textContent = on ? '✓' : '';
  el.querySelector('.item-qty').textContent = on && q ? q : '';
  const chips = el.querySelectorAll('.chip');
  for (const b of chips) b.classList.toggle('active', on && b.dataset.opt === q);
}

function syncCounters() {
  document.getElementById('cntBadge').textContent = list.length + ' поз.';
  document.getElementById('barCnt').textContent = list.length;
  document.getElementById('sendBtn').disabled = list.length === 0;
  document.getElementById('repeatBtn').style.display = lastSent.length ? '' : 'none';
  for (const d of CATALOG) {
    let cnt = 0;
    for (const it of d.items) if (findIdx(it.n) >= 0) cnt++;
    const card = deptEls.get(d.num);
    if (card) {
      const cEl = card.querySelector('.dept-cnt');
      cEl.textContent = cnt || '';
      cEl.classList.toggle('show', cnt > 0);
    }
    const pill = pillEls.get(d.num);
    if (pill) pill.classList.toggle('has', cnt > 0);
  }
}

function syncAll() {
  for (const name of itemEls.keys()) syncItemEl(name);
  syncCounters();
}

function toggleItem(name, defaultQty) {
  buzz();
  const i = findIdx(name);
  if (i >= 0) list.splice(i, 1);
  else list.push(defaultQty ? name + ' — ' + defaultQty : name);
  syncItemEl(name); syncCounters(); scheduleSave();
}

function setQty(name, q) {
  buzz();
  const i = findIdx(name);
  const entry = q ? name + ' — ' + q : name;
  if (i >= 0) list[i] = entry; else list.push(entry);
  syncItemEl(name); syncCounters(); scheduleSave();
}

function addBasic() {
  buzz();
  let added = 0;
  for (const x of BASIC) if (findIdx(x.split(' — ')[0]) < 0) { list.push(x); added++; }
  toast(added ? '⭐ Добавлен базовый (+' + added + ')' : '⭐ Базовый уже в списке');
  syncAll(); scheduleSave();
}
function addRepeat() {
  buzz();
  let added = 0;
  for (const x of lastSent) if (findIdx(x.split(' — ')[0]) < 0) { list.push(x); added++; }
  toast('🔁 Прошлый список (+' + added + ')');
  syncAll(); scheduleSave();
}
function clearAll() {
  if (!list.length) return;
  buzz(); list = [];
  toast('🗑 Список очищен');
  syncAll(); scheduleSave();
}
function addCustom() {
  const inp = document.getElementById('customInput');
  const raw = inp.value.trim();
  if (!raw) return;
  buzz();
  for (const p of raw.split(/[,;\\n]+/).map(s => s.trim()).filter(Boolean)) {
    const item = p.charAt(0).toUpperCase() + p.slice(1);
    if (findIdx(item.split(' — ')[0]) < 0) list.push(item);
  }
  inp.value = '';
  toast('✅ Добавлено в список');
  syncAll(); scheduleSave();
}
document.getElementById('customInput').addEventListener('keydown', e => { if (e.key === 'Enter') addCustom(); });

function applySearch() {
  const inp = document.getElementById('search');
  const q = inp.value.trim().toLowerCase();
  document.getElementById('searchClr').style.display = q ? 'block' : 'none';
  for (const d of CATALOG) {
    const card = deptEls.get(d.num);
    let visible = 0;
    for (const it of d.items) {
      const el = itemEls.get(it.n);
      const match = !q || el.dataset.low.includes(q);
      el.classList.toggle('hidden', !match);
      if (match) visible++;
    }
    card.classList.toggle('hidden', q && visible === 0);
    if (q && visible > 0) { card.classList.add('open'); card.querySelector('.arrow').textContent = '▲'; }
  }
}
function clearSearch() { document.getElementById('search').value = ''; applySearch(); }
document.getElementById('search').addEventListener('input', applySearch);

function deptTitleFor(item) {
  const base = item.split(' — ')[0].trim().toLowerCase();
  for (const d of CATALOG) if (d.items.some(i => i.n.toLowerCase() === base)) return d.icon + ' ' + d.name;
  return '📦 Дополнительно';
}

function openCart() {
  const cl = document.getElementById('cartList');
  if (!list.length) {
    cl.innerHTML = '<p style="color:var(--sub);text-align:center">Список пока пуст</p>';
  } else {
    cl.innerHTML = '';
    const groups = new Map();
    list.forEach((item, idx) => {
      const k = deptTitleFor(item);
      if (!groups.has(k)) groups.set(k, []);
      groups.get(k).push({ item, idx });
    });
    for (const [cat, arr] of groups) {
      const h = document.createElement('div');
      h.className = 'cart-cat'; h.textContent = cat;
      cl.appendChild(h);
      for (const { item, idx } of arr) {
        const r = document.createElement('div');
        r.className = 'cart-item';
        r.innerHTML = '<span>' + item + '</span>';
        const rm = document.createElement('button');
        rm.className = 'rm-btn'; rm.textContent = '✕';
        rm.onclick = () => { buzz(); list.splice(idx, 1); syncAll(); openCart(); scheduleSave(); };
        r.appendChild(rm);
        cl.appendChild(r);
      }
    }
  }
  document.getElementById('cartModal').classList.add('open');
}
function closeCart() { document.getElementById('cartModal').classList.remove('open'); }
function copyCart() {
  if (!list.length) return;
  const txt = '🛒 Список покупок:\\n' + list.map(x => '☐ ' + x).join('\\n');
  if (navigator.clipboard && navigator.clipboard.writeText) {
    navigator.clipboard.writeText(txt).then(() => toast('📋 Скопировано!')).catch(() => {});
  }
}

async function sendToAnton() {
  if (!list.length) return;
  buzz();
  const btn = document.getElementById('sendBtn');
  btn.disabled = true; btn.textContent = 'Отправляем...';
  const ac = new AbortController();
  const tm = setTimeout(() => ac.abort(), 8000);
  try {
    const r = await fetch(API_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ action: 'send', list, peerId }),
      signal: ac.signal
    });
    clearTimeout(tm);
    if (r.ok) {
      toast('📨 Список отправлен Антону в VK!');
      lastSent = list.slice();
      syncCounters();
    } else {
      toast('⚠️ Ошибка отправки (' + r.status + ')');
    }
  } catch (e) { toast('⚠️ Таймаут сети, попробуйте ещё раз'); }
  btn.disabled = list.length === 0; btn.textContent = '📨 Отправить Антону';
}

// Мгновенный старт: данные уже вшиты в HTML с сервера (0 лишних запросов, без белого экрана!)
buildOnce();
list = ${initListJson};
lastSent = ${initLastJson};
if (!list.length) {
  try {
    const cached = JSON.parse(localStorage.getItem(LS_KEY) || 'null');
    if (cached && Array.isArray(cached.list) && cached.list.length) list = cached.list;
    if (cached && Array.isArray(cached.lastSent) && !lastSent.length) lastSent = cached.lastSent;
  } catch (e) {}
}
syncAll();
try { localStorage.setItem(LS_KEY, JSON.stringify({ list, lastSent })); } catch (e) {}
</script>
</body>
</html>`;
}
