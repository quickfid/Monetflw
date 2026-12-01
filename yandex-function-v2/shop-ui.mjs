// Безопасный мобильный веб-интерфейс совместного списка покупок (v2)
// - Нулевой риск XSS: пользовательский ввод вставляется ТОЛЬКО через textContent / createElement
// - Управляемая очередь сохранений (SaveQueue) с версионированием и защитой от out-of-order
// - Сервер — главный источник истины; авто-опрос каждые 5 сек для синхронизации между двумя людьми
// - Отмена удаления (Undo), статус синхронизации, восстановление при потере сети

function safeJsonForHtml(obj) {
  return JSON.stringify(obj)
    .replace(/</g, '\\u003c')
    .replace(/>/g, '\\u003e')
    .replace(/&/g, '\\u0026')
    .replace(/\u2028/g, '\\u2028')
    .replace(/\u2029/g, '\\u2029');
}

export function renderShopHtml({ catalog, basicPack, initialState, userToken, userName, partnerName }) {
  const initPayload = safeJsonForHtml({
    catalog,
    basicPack,
    version: initialState.version || 1,
    items: (initialState.activeList && initialState.activeList.items) || [],
    status: (initialState.activeList && initialState.activeList.status) || 'created',
    lastSentCount: (initialState.lastSentItems && initialState.lastSentItems.length) || 0,
    frequent: Object.entries(initialState.frequentItems || {})
      .sort((a, b) => b[1] - a[1]).slice(0, 8).map(([n]) => n),
    userToken,
    userName,
    partnerName
  });

  return `<!DOCTYPE html>
<html lang="ru">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<title>Список покупок</title>
<style>
:root{--bg:#0b1220;--card:#131d31;--card2:#1b2842;--text:#f1f5f9;--muted:#94a3b8;--accent:#2dd4bf;--accent2:#38bdf8;--green:#34d399;--red:#f87171;--border:rgba(255,255,255,.09)}
*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}
body{margin:0;background:var(--bg);color:var(--text);font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;padding-bottom:92px}
.top{position:sticky;top:0;z-index:20;background:rgba(11,18,32,.95);backdrop-filter:blur(12px);border-bottom:1px solid var(--border);padding:12px 14px 10px}
.hdr{display:flex;align-items:center;justify-content:space-between;gap:8px;margin-bottom:8px}
.title{font-size:18px;font-weight:700}
.sync-pill{font-size:11px;padding:4px 9px;border-radius:999px;background:var(--card2);color:var(--muted)}
.sync-pill.ok{color:var(--green)}
.sync-pill.err{color:var(--red)}
.search-row{display:flex;gap:8px}
.input{flex:1;background:var(--card);border:1px solid var(--border);border-radius:12px;color:var(--text);padding:10px 12px;font-size:15px;outline:none}
.btn{border:none;border-radius:12px;padding:10px 14px;font-size:14px;font-weight:600;cursor:pointer;color:#06201d;background:var(--accent)}
.btn.sec{background:var(--card2);color:var(--text)}
.btn.danger{background:rgba(248,113,113,.16);color:var(--red)}
.btn:disabled{opacity:.5;cursor:not-allowed}
.actions{display:flex;gap:8px;overflow-x:auto;padding:10px 14px 4px;scrollbar-width:none}
.actions::-webkit-scrollbar{display:none}
.chip{flex:0 0 auto;background:var(--card);border:1px solid var(--border);color:var(--text);border-radius:999px;padding:7px 12px;font-size:13px;cursor:pointer}
.chip.active{background:rgba(45,212,191,.18);border-color:var(--accent);color:var(--accent)}
.section{padding:8px 14px}
.sec-title{font-size:13px;color:var(--muted);text-transform:uppercase;letter-spacing:.04em;margin:8px 0}
.item{display:flex;align-items:center;justify-content:space-between;gap:10px;background:var(--card);border:1px solid var(--border);border-radius:14px;padding:11px 12px;margin-bottom:8px}
.item.bought{opacity:.55}
.item-main{flex:1;min-width:0}
.item-name{font-size:15px;font-weight:600;word-break:break-word}
.item.bought .item-name{text-decoration:line-through}
.item-qty{font-size:12px;color:var(--accent2);margin-top:2px}
.qty-row{display:flex;gap:6px;flex-wrap:wrap;margin-top:6px}
.qbtn{background:var(--card2);border:1px solid var(--border);color:var(--text);border-radius:8px;padding:4px 8px;font-size:12px;cursor:pointer}
.qbtn.on{background:var(--accent);color:#06201d;font-weight:700}
.bottom{position:fixed;left:0;right:0;bottom:0;z-index:25;background:rgba(19,29,49,.96);backdrop-filter:blur(12px);border-top:1px solid var(--border);padding:10px 14px;display:flex;gap:10px;align-items:center}
.toast{position:fixed;top:14px;left:50%;transform:translateX(-50%);z-index:50;background:#1e293b;color:#fff;padding:10px 16px;border-radius:12px;border:1px solid var(--border);font-size:13px;display:none;align-items:center;gap:10px;box-shadow:0 10px 30px rgba(0,0,0,.4)}
.toast.show{display:flex}
</style>
</head>
<body>
<div class="toast" id="toast"><span id="toastText"></span><button class="qbtn" id="undoBtn" style="display:none">Отменить</button></div>

<div class="top">
  <div class="hdr">
    <div class="title">🛒 Список покупок</div>
    <div class="sync-pill" id="syncPill">Синхронизировано</div>
  </div>
  <div class="search-row">
    <input class="input" id="searchInput" type="text" placeholder="Поиск или добавить свой товар..." autocomplete="off">
    <button class="btn" id="quickAddBtn">+</button>
  </div>
</div>

<div class="actions" id="quickBar"></div>
<div class="actions" id="deptBar"></div>

<div class="section">
  <div class="sec-title" id="cartTitle">Корзина</div>
  <div id="cartList"></div>
</div>

<div class="section">
  <div class="sec-title" id="catTitle">Каталог</div>
  <div id="catList"></div>
</div>

<div class="bottom">
  <button class="btn sec" id="clearBoughtBtn">Убрать купл.</button>
  <button class="btn" id="sendBtn" style="flex:1">📨 Отправить партнёру</button>
</div>

<script>
const BOOT = ${initPayload};
const API_URL = location.pathname + '?api=shop&t=' + encodeURIComponent(BOOT.userToken);
const LS_KEY = 'monetflw_shop_v2';

let serverVersion = BOOT.version || 1;
let items = Array.isArray(BOOT.items) ? BOOT.items : [];
let activeDept = 0;
let searchQuery = '';
let pendingDeletes = new Set();
let lastDeletedItem = null;
let saveInFlight = false;
let saveQueued = false;
let isSending = false;

const toastEl = document.getElementById('toast');
const toastText = document.getElementById('toastText');
const undoBtn = document.getElementById('undoBtn');
const syncPill = document.getElementById('syncPill');
const searchInput = document.getElementById('searchInput');
const quickAddBtn = document.getElementById('quickAddBtn');
const quickBar = document.getElementById('quickBar');
const deptBar = document.getElementById('deptBar');
const cartTitle = document.getElementById('cartTitle');
const cartList = document.getElementById('cartList');
const catTitle = document.getElementById('catTitle');
const catList = document.getElementById('catList');
const clearBoughtBtn = document.getElementById('clearBoughtBtn');
const sendBtn = document.getElementById('sendBtn');

let toastTimer = null;
function showToast(msg, withUndo) {
  toastText.textContent = msg;
  undoBtn.style.display = withUndo ? 'inline-block' : 'none';
  toastEl.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toastEl.classList.remove('show'), withUndo ? 5000 : 2800);
}

function setSyncStatus(text, cls) {
  syncPill.textContent = text;
  syncPill.className = 'sync-pill' + (cls ? ' ' + cls : '');
}

function genId() {
  return (crypto && crypto.randomUUID) ? crypto.randomUUID() : ('id-' + Date.now() + '-' + Math.random().toString(16).slice(2));
}

function saveLocalCache() {
  try {
    localStorage.setItem(LS_KEY, JSON.stringify({ version: serverVersion, items, ts: Date.now() }));
  } catch (e) {}
}

async function apiPost(body) {
  const r = await fetch(API_URL, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'X-Shop-Token': BOOT.userToken
    },
    body: JSON.stringify(body)
  });
  const data = await r.json().catch(() => ({ ok: false, error: 'invalid_response' }));
  if (!r.ok || !data.ok) throw new Error(data.error || ('HTTP ' + r.status));
  return data;
}

// Управляемая очередь сохранений: исключает гонки и out-of-order перезапись
async function flushSaveQueue() {
  if (saveInFlight) { saveQueued = true; return; }
  saveInFlight = true;
  setSyncStatus('Сохранение...', '');
  try {
    do {
      saveQueued = false;
      const delIds = Array.from(pendingDeletes);
      const res = await apiPost({
        action: 'sync',
        baseVersion: serverVersion,
        items,
        deletedIds: delIds
      });
      pendingDeletes.clear();
      serverVersion = res.version;
      items = res.items;
      saveLocalCache();
      renderCart();
      renderCatalog();
    } while (saveQueued);
    setSyncStatus('Синхронизировано ✓', 'ok');
  } catch (e) {
    setSyncStatus('Нет сети — повтор...', 'err');
    showToast('Ошибка сохранения: ' + e.message, false);
  } finally {
    saveInFlight = false;
  }
}

function scheduleSave() {
  saveLocalCache();
  flushSaveQueue();
}

// Периодическая синхронизация с сервером (изменения второго пользователя без перезагрузки)
async function pollServer() {
  if (saveInFlight || isSending || document.hidden) return;
  try {
    const r = await fetch(API_URL + '&since=' + serverVersion, {
      headers: { 'X-Shop-Token': BOOT.userToken }
    });
    if (!r.ok) return;
    const data = await r.json();
    if (data && data.ok && data.version > serverVersion) {
      serverVersion = data.version;
      items = data.items || [];
      saveLocalCache();
      renderCart();
      renderCatalog();
      setSyncStatus('Обновлено ✓', 'ok');
    }
  } catch (e) {
    setSyncStatus('Офлайн', 'err');
  }
}
setInterval(pollServer, 5000);
window.addEventListener('online', () => { setSyncStatus('Подключено', 'ok'); flushSaveQueue(); });

function addOrUpdateItem(name, qty) {
  const cleanName = String(name || '').trim();
  if (!cleanName) return;
  const now = Date.now();
  const idx = items.findIndex(i => i.name.toLowerCase() === cleanName.toLowerCase());
  if (idx >= 0) {
    items[idx].qty = qty || items[idx].qty;
    items[idx].qtyUpdatedAt = now;
    items[idx].updatedAt = now;
  } else {
    items.push({ id: genId(), name: cleanName, qty: qty || '', status: 'pending', updatedAt: now, qtyUpdatedAt: now, statusUpdatedAt: now });
  }
  renderCart();
  renderCatalog();
  scheduleSave();
}

function removeItemById(id) {
  const idx = items.findIndex(i => i.id === id);
  if (idx < 0) return;
  lastDeletedItem = items[idx];
  items.splice(idx, 1);
  pendingDeletes.add(id);
  renderCart();
  renderCatalog();
  showToast('Удалено: ' + lastDeletedItem.name, true);
  scheduleSave();
}

undoBtn.addEventListener('click', () => {
  if (!lastDeletedItem) return;
  pendingDeletes.delete(lastDeletedItem.id);
  items.push(lastDeletedItem);
  lastDeletedItem = null;
  toastEl.classList.remove('show');
  renderCart();
  renderCatalog();
  scheduleSave();
});

function renderQuickBar() {
  quickBar.textContent = '';
  const actions = [
    { label: '⭐ Базовый набор', onClick: () => {
      BOOT.basicPack.forEach(entry => {
        const parts = entry.split(' — ');
        addOrUpdateItem(parts[0], parts[1] || '');
      });
      showToast('Базовый набор добавлен', false);
    }},
    { label: '🔁 Прошлый список', onClick: async () => {
      try {
        const res = await apiPost({ action: 'repeat' });
        serverVersion = res.version;
        items = res.items;
        renderCart(); renderCatalog();
        showToast('Прошлый список восстановлен', false);
      } catch (e) { showToast('Прошлого списка пока нет', false); }
    }},
    { label: '🗑 Очистить всё', onClick: async () => {
      if (!items.length) return;
      try {
        const res = await apiPost({ action: 'clear' });
        serverVersion = res.version;
        items = res.items;
        pendingDeletes.clear();
        renderCart(); renderCatalog();
        showToast('Список очищен', false);
      } catch (e) { showToast('Ошибка очистки', false); }
    }}
  ];
  actions.forEach(a => {
    const b = document.createElement('button');
    b.className = 'chip';
    b.textContent = a.label;
    b.addEventListener('click', a.onClick);
    quickBar.appendChild(b);
  });
}

function renderDeptBar() {
  deptBar.textContent = '';
  BOOT.catalog.forEach((dept, idx) => {
    const b = document.createElement('button');
    b.className = 'chip' + (idx === activeDept ? ' active' : '');
    b.textContent = dept.icon + ' ' + dept.name.split(',')[0];
    b.addEventListener('click', () => { activeDept = idx; renderDeptBar(); renderCatalog(); });
    deptBar.appendChild(b);
  });
}

function renderCart() {
  cartList.textContent = '';
  const pendingCount = items.filter(i => i.status !== 'bought').length;
  cartTitle.textContent = 'Корзина (' + items.length + ', осталось: ' + pendingCount + ')';
  sendBtn.textContent = '📨 Отправить (' + items.length + ')';
  sendBtn.disabled = !items.length || isSending;

  if (!items.length) {
    const empty = document.createElement('div');
    empty.style.color = 'var(--muted)';
    empty.style.fontSize = '13px';
    empty.textContent = 'Список пуст — выберите товары ниже или добавьте свой.';
    cartList.appendChild(empty);
    return;
  }

  items.forEach(it => {
    const row = document.createElement('div');
    row.className = 'item' + (it.status === 'bought' ? ' bought' : '');

    const isShoppingMode = BOOT.status === 'sent' || BOOT.status === 'shopping' || BOOT.status === 'partial';
    const main = document.createElement('div');
    main.className = 'item-main';
    main.style.cssText = 'display:flex;align-items:center;gap:12px;flex:1;min-height:44px' + (isShoppingMode ? ';cursor:pointer' : '');
    if (isShoppingMode) {
      main.addEventListener('click', () => {
        const now = Date.now();
        it.status = it.status === 'bought' ? 'pending' : 'bought';
        it.statusUpdatedAt = now;
        it.updatedAt = now;
        renderCart();
        scheduleSave();
      });
      const chk = document.createElement('span');
      chk.style.cssText = 'display:inline-flex;align-items:center;justify-content:center;width:24px;height:24px;border-radius:7px;border:2px solid ' + (it.status === 'bought' ? '#16a34a' : '#94a3b8') + ';background:' + (it.status === 'bought' ? '#16a34a' : '#fff') + ';color:#fff;font-size:15px;font-weight:700;flex-shrink:0;transition:all .15s ease';
      chk.textContent = it.status === 'bought' ? '✓' : '';
      main.appendChild(chk);
    }

    const textCol = document.createElement('div');
    const nm = document.createElement('div');
    nm.className = 'item-name';
    nm.textContent = it.name;
    textCol.appendChild(nm);

    if (it.qty) {
      const q = document.createElement('div');
      q.className = 'item-qty';
      q.textContent = it.qty;
      textCol.appendChild(q);
    }
    main.appendChild(textCol);

    const del = document.createElement('button');
    del.className = 'btn danger';
    del.style.padding = '6px 10px';
    del.textContent = '✕';
    del.addEventListener('click', () => removeItemById(it.id));

    row.appendChild(main);
    row.appendChild(del);
    cartList.appendChild(row);
  });
}

function renderCatalog() {
  catList.textContent = '';
  const q = searchQuery.trim().toLowerCase();
  const sourceItems = q
    ? BOOT.catalog.flatMap(d => d.items).filter(x => x.n.toLowerCase().includes(q))
    : (BOOT.catalog[activeDept] ? BOOT.catalog[activeDept].items : []);

  catTitle.textContent = q ? ('Поиск: «' + searchQuery.trim() + '»') : (BOOT.catalog[activeDept].icon + ' ' + BOOT.catalog[activeDept].name);

  sourceItems.forEach(prod => {
    const existing = items.find(i => i.name.toLowerCase() === prod.n.toLowerCase());
    const card = document.createElement('div');
    card.className = 'item';
    card.style.flexDirection = 'column';
    card.style.alignItems = 'stretch';

    const top = document.createElement('div');
    top.style.display = 'flex';
    top.style.justifyContent = 'space-between';
    top.style.alignItems = 'center';

    const nm = document.createElement('div');
    nm.className = 'item-name';
    nm.textContent = prod.n;
    top.appendChild(nm);

    if (existing) {
      const badge = document.createElement('span');
      badge.className = 'item-qty';
      badge.textContent = '✓ ' + (existing.qty || 'в списке');
      top.appendChild(badge);
    }
    card.appendChild(top);

    const qRow = document.createElement('div');
    qRow.className = 'qty-row';
    (prod.q || ['1 шт']).forEach(qv => {
      const b = document.createElement('button');
      b.className = 'qbtn' + (existing && existing.qty === qv ? ' on' : '');
      b.textContent = qv;
      b.addEventListener('click', () => addOrUpdateItem(prod.n, qv));
      qRow.appendChild(b);
    });
    card.appendChild(qRow);
    catList.appendChild(card);
  });
}

searchInput.addEventListener('input', () => {
  searchQuery = searchInput.value;
  renderCatalog();
});

quickAddBtn.addEventListener('click', () => {
  const val = searchInput.value.trim();
  if (!val) return;
  val.split(/[,;\\n]+/).map(s => s.trim()).filter(Boolean).forEach(part => addOrUpdateItem(part, ''));
  searchInput.value = '';
  searchQuery = '';
  renderCatalog();
  showToast('Добавлено в список', false);
});

clearBoughtBtn.addEventListener('click', async () => {
  try {
    const res = await apiPost({ action: 'clearBought' });
    serverVersion = res.version;
    items = res.items;
    renderCart(); renderCatalog();
    showToast('Купленные позиции убраны', false);
  } catch (e) { showToast('Ошибка: ' + e.message, false); }
});

sendBtn.addEventListener('click', async () => {
  if (isSending || !items.length) return;
  isSending = true;
  sendBtn.disabled = true;
  try {
    await flushSaveQueue();
    const res = await apiPost({ action: 'send' });
    serverVersion = res.version;
    showToast('📨 Список доставлен в VK!', false);
  } catch (e) {
    showToast('❌ Не удалось отправить: ' + e.message, false);
  } finally {
    isSending = false;
    renderCart();
  }
});

renderQuickBar();
renderDeptBar();
renderCart();
renderCatalog();
</script>
</body>
</html>`;
}
