// Мобильный веб-интерфейс списка покупок (v2 — уровень нативного приложения):
// - 100% XSS-безопасный DOM (createElement + textContent, без innerHTML с пользовательскими данными)
// - Светлая и автоматическая тёмная тема, sticky header/footer, bottom sheet для выбора фасовки
// - X-Shop-Token + ?t=... (без Authorization, совместимо с Yandex Cloud Functions)
// - Очередь сохранений (SaveQueue), авто-синхронизация каждые 5с, Undo удаления, прогресс-бар в магазине

function safeJsonForScript(obj) {
  return JSON.stringify(obj)
    .replace(/</g, '\\u003c')
    .replace(/>/g, '\\u003e')
    .replace(/&/g, '\\u0026')
    .replace(/\u2028/g, '\\u2028')
    .replace(/\u2029/g, '\\u2029');
}

export function renderShopHtml({ catalog, basicPack, initialState, userToken, userName, partnerName }) {
  const bootstrap = safeJsonForScript({
    catalog,
    basicPack,
    version: initialState.version || 1,
    status: (initialState.activeList && initialState.activeList.status) || 'created',
    items: (initialState.activeList && initialState.activeList.items) || [],
    userToken,
    userName,
    partnerName
  });

  return `<!doctype html>
<html lang="ru">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<title>Список покупок</title>
<style>
:root {
  --bg: #F3F5F9;
  --card: #FFFFFF;
  --card-alt: #F8FAFC;
  --text: #0F172A;
  --muted: #64748B;
  --border: #E2E8F0;
  --primary: #10B981;
  --primary-dark: #059669;
  --primary-soft: #ECFDF5;
  --accent: #2563EB;
  --danger: #EF4444;
  --danger-soft: #FEF2F2;
  --shadow: 0 2px 10px rgba(15,23,42,.05);
  --radius: 16px;
}
@media (prefers-color-scheme: dark) {
  :root {
    --bg: #0B1117;
    --card: #151D27;
    --card-alt: #1C2633;
    --text: #F1F5F9;
    --muted: #94A3B8;
    --border: #263242;
    --primary: #10B981;
    --primary-dark: #059669;
    --primary-soft: rgba(16,185,129,.14);
    --accent: #3B82F6;
    --danger: #F87171;
    --danger-soft: rgba(239,68,68,.15);
    --shadow: 0 4px 14px rgba(0,0,0,.35);
  }
}
* { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
body {
  margin: 0;
  font-family: -apple-system, BlinkMacSystemFont, 'SF Pro Text', 'Segoe UI', Roboto, sans-serif;
  background: var(--bg);
  color: var(--text);
  padding-bottom: calc(92px + env(safe-area-inset-bottom, 0px));
}
.topbar {
  position: sticky; top: 0; z-index: 30;
  background: color-mix(in srgb, var(--card) 88%, transparent);
  backdrop-filter: blur(14px); -webkit-backdrop-filter: blur(14px);
  border-bottom: 1px solid var(--border);
  padding: 12px 14px 10px;
}
.top-row { display: flex; align-items: center; justify-content: space-between; gap: 10px; margin-bottom: 10px; }
.title { font-size: 19px; font-weight: 800; letter-spacing: -.02em; }
.sync-pill {
  display: inline-flex; align-items: center; gap: 6px;
  font-size: 12px; font-weight: 600; color: var(--muted);
  background: var(--card-alt); border: 1px solid var(--border);
  padding: 4px 10px; border-radius: 999px;
}
.dot { width: 8px; height: 8px; border-radius: 50%; background: var(--primary); }
.dot.saving { background: #F59E0B; }
.dot.err { background: var(--danger); }

.tabs {
  display: grid; grid-template-columns: 1fr 1fr; gap: 6px;
  background: var(--bg); padding: 4px; border-radius: 12px;
}
.tab {
  border: 0; background: transparent; color: var(--muted);
  font-size: 14px; font-weight: 700; padding: 9px 10px; border-radius: 9px;
  cursor: pointer; transition: all .15s ease;
  display: flex; align-items: center; justify-content: center; gap: 6px;
}
.tab.active { background: var(--card); color: var(--text); box-shadow: 0 1px 4px rgba(0,0,0,.08); }
.badge {
  background: var(--primary); color: #fff; font-size: 11px; font-weight: 800;
  padding: 2px 7px; border-radius: 999px; min-width: 20px; text-align: center;
}

.wrap { max-width: 680px; margin: 0 auto; padding: 12px 14px; }

.search-box {
  display: flex; gap: 8px; margin-bottom: 12px;
}
.search-input {
  flex: 1; height: 44px; padding: 0 14px; border-radius: 12px;
  border: 1px solid var(--border); background: var(--card); color: var(--text);
  font-size: 15px; outline: none;
}
.search-input:focus { border-color: var(--primary); }
.add-quick-btn {
  height: 44px; padding: 0 14px; border-radius: 12px; border: 0;
  background: var(--primary); color: #fff; font-size: 14px; font-weight: 700;
  cursor: pointer; white-space: nowrap;
}

.quick-actions { display: flex; gap: 8px; margin-bottom: 10px; }
.chip-btn {
  flex: 1; border: 1px solid var(--border); background: var(--card); color: var(--text);
  padding: 9px 10px; border-radius: 12px; font-size: 13px; font-weight: 700;
  cursor: pointer; text-align: center; box-shadow: var(--shadow);
}
.cat-grid {
  display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-bottom: 14px;
}
.cat-tile {
  position: relative; background: var(--card); border: 1.5px solid var(--border);
  border-radius: 14px; padding: 10px 6px; cursor: pointer; color: var(--text);
  display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 4px;
  box-shadow: var(--shadow); transition: all .12s ease; min-height: 64px;
}
.cat-tile:active { transform: scale(.96); }
.cat-tile.active { border-color: var(--primary); background: var(--primary-soft); color: var(--primary-dark); }
.cat-tile-ico { font-size: 20px; line-height: 1; }
.cat-tile-lbl { font-size: 12px; font-weight: 700; text-align: center; line-height: 1.15; }
.cat-tile-cnt {
  position: absolute; top: 5px; right: 6px; background: var(--primary); color: #fff;
  font-size: 10px; font-weight: 800; padding: 1px 5px; border-radius: 999px;
}

.cat-section { margin-bottom: 16px; }
.cat-head {
  font-size: 15px; font-weight: 800; margin: 4px 2px 10px;
  display: flex; align-items: center; gap: 6px;
}
.grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px; }
.prod {
  background: var(--card); border: 1.5px solid var(--border); border-radius: 14px;
  padding: 12px; cursor: pointer; text-align: left; color: var(--text);
  box-shadow: var(--shadow); transition: transform .1s ease, border-color .15s ease;
  display: flex; flex-direction: column; justify-content: space-between; min-height: 64px;
}
.prod:active { transform: scale(.97); }
.prod.in-cart { border-color: var(--primary); background: var(--primary-soft); }
.prod-name { font-size: 14px; font-weight: 700; line-height: 1.25; }
.prod-sub { font-size: 12px; color: var(--muted); margin-top: 4px; }
.prod.in-cart .prod-sub { color: var(--primary-dark); font-weight: 700; }
.stepper { display: flex; align-items: center; gap: 6px; margin-top: 8px; }
.step-btn {
  width: 30px; height: 28px; border-radius: 8px; border: 1px solid var(--primary);
  background: var(--card); color: var(--primary-dark); font-size: 16px; font-weight: 800;
  cursor: pointer; display: inline-flex; align-items: center; justify-content: center;
}
.step-val { flex: 1; text-align: center; font-size: 12px; font-weight: 700; color: var(--primary-dark); }
.freq-wrap { margin-bottom: 12px; }
.freq-title { font-size: 12px; font-weight: 800; color: var(--muted); text-transform: uppercase; letter-spacing: .04em; margin: 0 2px 6px; }
.freq-row { display: flex; gap: 6px; overflow-x: auto; padding-bottom: 2px; scrollbar-width: none; }
.freq-row::-webkit-scrollbar { display: none; }
.freq-pill {
  border: 1px solid var(--border); background: var(--card); color: var(--text);
  padding: 6px 11px; border-radius: 999px; font-size: 12px; font-weight: 700;
  cursor: pointer; white-space: nowrap; flex-shrink: 0;
}
.freq-pill.in-cart { border-color: var(--primary); background: var(--primary-soft); color: var(--primary-dark); }
.cart-grp-title {
  font-size: 12px; font-weight: 800; color: var(--muted); text-transform: uppercase;
  letter-spacing: .04em; margin: 12px 4px 6px;
}
.receipt-input {
  width: 100%; height: 48px; padding: 0 14px; border-radius: 12px;
  border: 1.5px solid var(--border); background: var(--card-alt); color: var(--text);
  font-size: 18px; font-weight: 700; margin-bottom: 10px; outline: none;
}
.receipt-input:focus { border-color: var(--primary); }

.progress-card {
  background: var(--card); border: 1px solid var(--border); border-radius: var(--radius);
  padding: 12px 14px; margin-bottom: 12px; box-shadow: var(--shadow);
}
.progress-top { display: flex; justify-content: space-between; font-size: 13px; font-weight: 700; margin-bottom: 8px; }
.progress-bar { height: 8px; background: var(--bg); border-radius: 999px; overflow: hidden; }
.progress-fill { height: 100%; background: var(--primary); border-radius: 999px; transition: width .2s ease; }

.cart-card {
  background: var(--card); border: 1px solid var(--border); border-radius: var(--radius);
  overflow: hidden; box-shadow: var(--shadow);
}
.cart-row {
  display: flex; align-items: center; gap: 10px; padding: 12px 14px;
  border-bottom: 1px solid var(--border); min-height: 54px;
}
.cart-row:last-child { border-bottom: 0; }
.cart-row.bought .cart-name { text-decoration: line-through; color: var(--muted); }
.cart-main { flex: 1; display: flex; align-items: center; gap: 12px; min-width: 0; }
.chk {
  width: 24px; height: 24px; border-radius: 7px; border: 2px solid var(--muted);
  display: inline-flex; align-items: center; justify-content: center;
  font-size: 14px; font-weight: 800; color: #fff; flex-shrink: 0; transition: all .15s ease;
}
.chk.on { background: var(--primary); border-color: var(--primary); }
.cart-name { font-size: 15px; font-weight: 600; word-break: break-word; }
.cart-qty { font-size: 12px; color: var(--muted); margin-top: 2px; }
.cart-note { font-size: 12px; color: var(--accent); font-style: italic; margin-top: 2px; }
.cart-row.missing { background: rgba(245,158,11,.08); }
.cart-row.missing .cart-name { color: #D97706; }
.note-btn {
  width: 34px; height: 34px; border-radius: 10px; border: 0;
  background: var(--card-alt); color: var(--muted);
  font-size: 14px; cursor: pointer; flex-shrink: 0;
}
.miss-btn {
  height: 30px; padding: 0 9px; border-radius: 9px; border: 1px solid #F59E0B;
  background: transparent; color: #D97706; font-size: 12px; font-weight: 700;
  cursor: pointer; flex-shrink: 0;
}
.miss-btn.on { background: #F59E0B; color: #fff; }
.bought-toggle {
  width: 100%; margin-top: 14px; padding: 10px 14px; border-radius: 12px;
  border: 1px solid var(--border); background: var(--card); color: var(--muted);
  font-size: 13px; font-weight: 700; cursor: pointer;
  display: flex; align-items: center; justify-content: space-between;
}
.del-btn {
  width: 34px; height: 34px; border-radius: 10px; border: 0;
  background: var(--danger-soft); color: var(--danger);
  font-size: 15px; font-weight: 700; cursor: pointer; flex-shrink: 0;
}
.empty { text-align: center; padding: 36px 16px; color: var(--muted); font-size: 15px; }

.footer {
  position: fixed; left: 0; right: 0; bottom: 0; z-index: 30;
  background: color-mix(in srgb, var(--card) 92%, transparent);
  backdrop-filter: blur(14px); -webkit-backdrop-filter: blur(14px);
  border-top: 1px solid var(--border);
  padding: 10px 14px calc(10px + env(safe-area-inset-bottom, 0px));
}
.footer-inner { max-width: 680px; margin: 0 auto; display: flex; gap: 8px; }
.btn-primary {
  flex: 1; height: 46px; border-radius: 13px; border: 0;
  background: var(--primary); color: #fff; font-size: 15px; font-weight: 700; cursor: pointer;
}
.btn-primary:disabled { opacity: .5; cursor: not-allowed; }
.btn-danger {
  height: 46px; padding: 0 16px; border-radius: 13px; border: 0;
  background: var(--danger-soft); color: var(--danger); font-size: 14px; font-weight: 700; cursor: pointer;
}

.sheet-bg {
  position: fixed; inset: 0; z-index: 50; background: rgba(0,0,0,.45);
  display: none; align-items: flex-end; justify-content: center;
}
.sheet-bg.open { display: flex; }
.sheet {
  width: 100%; max-width: 680px; background: var(--card);
  border-radius: 20px 20px 0 0; padding: 16px 16px calc(18px + env(safe-area-inset-bottom, 0px));
}
.sheet-title { font-size: 17px; font-weight: 800; margin-bottom: 12px; }
.sheet-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px; margin-bottom: 12px; }
.sheet-opt {
  height: 44px; border-radius: 12px; border: 1.5px solid var(--border);
  background: var(--card-alt); color: var(--text); font-size: 15px; font-weight: 700; cursor: pointer;
}
.sheet-cancel {
  width: 100%; height: 42px; border-radius: 12px; border: 0;
  background: var(--bg); color: var(--muted); font-size: 14px; font-weight: 700; cursor: pointer;
}

.toast {
  position: fixed; left: 50%; bottom: calc(74px + env(safe-area-inset-bottom, 0px));
  transform: translateX(-50%); z-index: 60;
  background: #0F172A; color: #fff; padding: 10px 16px; border-radius: 12px;
  font-size: 13px; font-weight: 600; display: none; align-items: center; gap: 10px;
  box-shadow: 0 6px 20px rgba(0,0,0,.25); max-width: 92vw;
}
.toast.show { display: flex; }
.toast-undo {
  border: 0; background: var(--primary); color: #fff;
  padding: 4px 10px; border-radius: 8px; font-size: 12px; font-weight: 700; cursor: pointer;
}
</style>
</head>
<body>
<div class="topbar">
  <div class="top-row">
    <div class="title">🛒 Список покупок</div>
    <div class="sync-pill"><span id="syncDot" class="dot"></span><span id="syncText">Сохранено</span></div>
  </div>
  <div class="tabs">
    <button id="tabCatalog" class="tab active" type="button">🛍 Каталог</button>
    <button id="tabCart" class="tab" type="button">🛒 Корзина <span id="cartBadge" class="badge">0</span></button>
  </div>
</div>

<div class="wrap">
  <div id="viewCatalog">
    <div class="search-box">
      <input id="searchInput" class="search-input" type="search" placeholder="Поиск или свой продукт...">
      <button id="addCustomBtn" class="add-quick-btn" type="button">+ Добавить</button>
    </div>
    <div id="quickBar" class="quick-actions"></div>
    <div id="freqWrap" class="freq-wrap"></div>
    <div id="catGrid" class="cat-grid"></div>
    <div id="catalogRoot"></div>
  </div>

  <div id="viewCart" style="display:none">
    <div id="progressWrap"></div>
    <div id="cartRoot"></div>
  </div>
</div>

<div class="footer">
  <div class="footer-inner">
    <button id="sendBtn" class="btn-primary" type="button">📨 Отправить</button>
    <button id="clearBtn" class="btn-danger" type="button">🧹 Очистить</button>
  </div>
</div>

<div id="sheetBg" class="sheet-bg">
  <div class="sheet">
    <div id="sheetTitle" class="sheet-title"></div>
    <div id="sheetGrid" class="sheet-grid"></div>
    <button id="sheetCancel" class="sheet-cancel" type="button">Отмена</button>
  </div>
</div>

<div id="sendBg" class="sheet-bg">
  <div class="sheet">
    <div id="sendStep1">
      <div class="sheet-title">📨 Кому отправить список?</div>
      <div style="display:flex;flex-direction:column;gap:8px;margin-bottom:10px">
        <button id="sendPartner" class="btn-primary" type="button">👤 Партнёру</button>
        <button id="sendSelf" class="sheet-opt" type="button">🙋 Для себя (в магазин)</button>
        <button id="sendBoth" class="sheet-opt" type="button">👥 Обоим (идём вместе)</button>
      </div>
      <button id="sendCancel" class="sheet-cancel" type="button">Отмена</button>
    </div>
    <div id="sendStep2" style="display:none">
      <div id="sendConfirmTitle" class="sheet-title"></div>
      <div style="display:flex;gap:8px;margin-bottom:10px">
        <button id="sendConfirmOk" class="btn-primary" type="button">✅ Да, отправить</button>
        <button id="sendConfirmBack" class="sheet-cancel" style="width:auto;padding:0 16px" type="button">✏️ Изменить</button>
      </div>
    </div>
  </div>
</div>

<div id="noteBg" class="sheet-bg">
  <div class="sheet">
    <div id="noteTitle" class="sheet-title">✏️ Комментарий к товару</div>
    <input id="noteInput" class="receipt-input" type="text" maxlength="100" placeholder="Например: Простоквашино 3.2% или зелёные">
    <div style="display:flex;gap:8px">
      <button id="noteSave" class="btn-primary" type="button">Сохранить</button>
      <button id="noteCancel" class="sheet-cancel" style="width:auto;padding:0 18px" type="button">Отмена</button>
    </div>
  </div>
</div>

<div id="receiptBg" class="sheet-bg">
  <div class="sheet">
    <div class="sheet-title">💳 Записать чек в «Продукты»?</div>
    <input id="receiptInput" class="receipt-input" type="number" inputmode="decimal" placeholder="Сумма чека, ₽">
    <button id="carryMissingBtn" class="sheet-opt" style="width:100%;margin-bottom:10px;display:none" type="button">🔄 Перенести некупленное в новый список</button>
    <div style="display:flex;gap:8px">
      <button id="receiptSave" class="btn-primary" type="button">Записать</button>
      <button id="receiptSkip" class="sheet-cancel" style="width:auto;padding:0 18px" type="button">Пропустить</button>
    </div>
  </div>
</div>

<div id="toast" class="toast"><span id="toastText"></span><button id="toastUndo" class="toast-undo" type="button" style="display:none">Отменить</button></div>

<script>
const BOOT = ${bootstrap};
const API_URL = location.pathname + '?api=shop';

let version = BOOT.version || 1;
let listStatus = BOOT.status || 'created';
let items = Array.isArray(BOOT.items) ? BOOT.items : [];
let deletedIds = [];
let activeTab = 'catalog';
let selectedCat = 'all';
let searchQuery = '';
let saveTimer = null;
let saving = false;
let pendingSave = false;
let lastRemoved = null;
let toastTimer = null;
let showBoughtBlock = false;
let editingNoteId = null;
let lastUnboughtSnapshot = [];

const $ = id => document.getElementById(id);

function setSync(state, text) {
  const dot = $('syncDot');
  dot.className = 'dot' + (state === 'saving' ? ' saving' : state === 'err' ? ' err' : '');
  $('syncText').textContent = text;
}

function showToast(msg, withUndo) {
  $('toastText').textContent = msg;
  $('toastUndo').style.display = withUndo ? 'inline-block' : 'none';
  $('toast').classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => $('toast').classList.remove('show'), 3200);
}

function uid() {
  return (crypto && crypto.randomUUID) ? crypto.randomUUID() : ('id-' + Date.now() + '-' + Math.random().toString(36).slice(2, 8));
}

function findInCart(name) {
  const low = String(name || '').toLowerCase();
  return items.find(i => String(i.name || '').toLowerCase() === low);
}

function bumpFreq(name, qty) {
  try {
    const map = JSON.parse(localStorage.getItem('mf_freq_v1') || '{}');
    const cur = map[name] || { c: 0, q: qty || '' };
    cur.c += 1;
    if (qty) cur.q = qty;
    map[name] = cur;
    localStorage.setItem('mf_freq_v1', JSON.stringify(map));
  } catch {}
}

function getFrequentList() {
  try {
    const map = JSON.parse(localStorage.getItem('mf_freq_v1') || '{}');
    const entries = Object.entries(map).sort((a, b) => b[1].c - a[1].c).slice(0, 8);
    if (entries.length >= 3) return entries.map(([n, v]) => ({ n, q: v.q || '' }));
  } catch {}
  return (BOOT.basicPack || []).slice(0, 8).map(raw => {
    const [n, q = ''] = String(raw).split('—').map(s => s.trim());
    return { n, q };
  });
}

function renderFreqBar() {
  const wrap = $('freqWrap');
  wrap.textContent = '';
  if (searchQuery.trim()) return;
  const list = getFrequentList();
  if (!list.length) return;
  const t = document.createElement('div'); t.className = 'freq-title'; t.textContent = '⭐ Частые товары';
  const row = document.createElement('div'); row.className = 'freq-row';
  list.forEach(f => {
    const inC = findInCart(f.n);
    const b = document.createElement('button');
    b.type = 'button';
    b.className = 'freq-pill' + (inC ? ' in-cart' : '');
    b.textContent = (inC ? '✓ ' : '+ ') + f.n;
    b.addEventListener('click', () => {
      if (inC) removeItemById(inC.id);
      else addOrUpdateItem(f.n, f.q, 'frequent');
    });
    row.appendChild(b);
  });
  wrap.appendChild(t);
  wrap.appendChild(row);
}

function addOrUpdateItem(name, qty, category) {
  const now = Date.now();
  bumpFreq(name, qty);
  const ex = findInCart(name);
  if (ex) {
    if (qty) { ex.qty = qty; ex.qtyUpdatedAt = now; ex.updatedAt = now; }
    showToast('Обновлено: ' + name + (qty ? ' — ' + qty : ''));
  } else {
    items.push({
      id: uid(), name: String(name).trim(), qty: String(qty || '').trim(),
      category: category || 'other', status: 'pending',
      createdAt: now, updatedAt: now, qtyUpdatedAt: now, statusUpdatedAt: now
    });
    showToast('✓ В корзине: ' + name + (qty ? ' — ' + qty : ''));
  }
  renderAll();
  scheduleSave();
}

function removeItemById(id) {
  const idx = items.findIndex(i => i.id === id);
  if (idx < 0) return;
  lastRemoved = { item: items[idx], idx };
  items.splice(idx, 1);
  deletedIds.push(id);
  renderAll();
  scheduleSave();
  showToast('Удалено: ' + lastRemoved.item.name, true);
}

$('toastUndo').addEventListener('click', () => {
  if (!lastRemoved) return;
  items.splice(lastRemoved.idx, 0, lastRemoved.item);
  deletedIds = deletedIds.filter(x => x !== lastRemoved.item.id);
  lastRemoved = null;
  $('toast').classList.remove('show');
  renderAll();
  scheduleSave();
});

function openQtySheet(prod, catName) {
  const name = prod.n || prod.name;
  const qtys = Array.isArray(prod.q) && prod.q.length ? prod.q : ['1 шт'];
  if (qtys.length <= 1) { addOrUpdateItem(name, qtys[0] || '', catName); return; }
  $('sheetTitle').textContent = name + ' — выберите количество';
  const grid = $('sheetGrid');
  grid.textContent = '';
  qtys.forEach(q => {
    const b = document.createElement('button');
    b.type = 'button';
    b.className = 'sheet-opt';
    b.textContent = q;
    b.addEventListener('click', () => {
      $('sheetBg').classList.remove('open');
      addOrUpdateItem(name, q, catName);
    });
    grid.appendChild(b);
  });
  $('sheetBg').classList.add('open');
}

$('sheetCancel').addEventListener('click', () => $('sheetBg').classList.remove('open'));
$('sheetBg').addEventListener('click', e => { if (e.target === $('sheetBg')) $('sheetBg').classList.remove('open'); });

const SHORT_CAT = {
  1: 'Овощи', 2: 'Молочка', 3: 'Мясо', 4: 'Рыба',
  5: 'Хлеб', 6: 'Бакалея', 7: 'Соусы', 8: 'Сладости',
  9: 'Напитки', 10: 'Готовое', 11: 'Зоо', 12: 'Химия'
};

function renderQuickBar() {
  const bar = $('quickBar');
  bar.textContent = '';

  const basic = document.createElement('button');
  basic.type = 'button'; basic.className = 'chip-btn'; basic.textContent = '🧺 Базовый набор';
  basic.addEventListener('click', () => {
    (BOOT.basicPack || []).forEach(raw => {
      const [n, q = ''] = String(raw).split('—').map(s => s.trim());
      if (n && !findInCart(n)) {
        const now = Date.now();
        items.push({ id: uid(), name: n, qty: q, category: 'basic', status: 'pending', createdAt: now, updatedAt: now, qtyUpdatedAt: now, statusUpdatedAt: now });
      }
    });
    showToast('🧺 Базовый набор добавлен');
    renderAll(); scheduleSave();
  });
  bar.appendChild(basic);

  const rep = document.createElement('button');
  rep.type = 'button'; rep.className = 'chip-btn'; rep.textContent = '🔁 Прошлый список';
  rep.addEventListener('click', async () => {
    try {
      const r = await fetch(API_URL, { method: 'POST', headers: { 'Content-Type': 'application/json', 'X-Shop-Token': BOOT.userToken }, body: JSON.stringify({ action: 'repeat' }) });
      const j = await r.json();
      if (j.ok) { version = j.version; items = j.items || []; renderAll(); showToast('🔁 Прошлый список загружен'); }
      else showToast('История списков пока пуста');
    } catch { showToast('Ошибка сети'); }
  });
  bar.appendChild(rep);
}

function renderCatGrid() {
  const grid = $('catGrid');
  grid.textContent = '';
  if (searchQuery.trim()) { grid.style.display = 'none'; return; }
  grid.style.display = 'grid';

  (BOOT.catalog || []).forEach((c, idx) => {
    const isAct = selectedCat === String(idx);
    const cnt = (c.items || []).reduce((acc, it) => acc + (findInCart(it.n || it.name) ? 1 : 0), 0);
    const tile = document.createElement('button');
    tile.type = 'button';
    tile.className = 'cat-tile' + (isAct ? ' active' : '');
    const ico = document.createElement('div'); ico.className = 'cat-tile-ico'; ico.textContent = c.icon || '📦';
    const lbl = document.createElement('div'); lbl.className = 'cat-tile-lbl'; lbl.textContent = SHORT_CAT[c.num] || String(c.name || '').split(',')[0];
    tile.appendChild(ico); tile.appendChild(lbl);
    if (cnt > 0) {
      const b = document.createElement('span'); b.className = 'cat-tile-cnt'; b.textContent = String(cnt);
      tile.appendChild(b);
    }
    tile.addEventListener('click', () => {
      selectedCat = isAct ? 'all' : String(idx);
      renderCatGrid();
      renderCatalog();
      if (!isAct) {
        const el = $('catalogRoot');
        if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' });
      }
    });
    grid.appendChild(tile);
  });
}

function renderCatalog() {
  const root = $('catalogRoot');
  root.textContent = '';
  const q = searchQuery.trim().toLowerCase();
  let shown = 0;

  (BOOT.catalog || []).forEach((cat, idx) => {
    if (!q && selectedCat !== 'all' && selectedCat !== String(idx)) return;
    const filtered = (cat.items || []).filter(it => {
      const n = String(it.n || it.name || '').toLowerCase();
      return !q || n.includes(q);
    });
    if (!filtered.length) return;
    shown += filtered.length;

    const sec = document.createElement('div');
    sec.className = 'cat-section';
    const head = document.createElement('div');
    head.className = 'cat-head';
    head.textContent = (cat.icon ? cat.icon + ' ' : '') + cat.name;
    sec.appendChild(head);

    const grid = document.createElement('div');
    grid.className = 'grid';
    filtered.forEach(it => {
      const name = it.n || it.name;
      const qtys = Array.isArray(it.q) && it.q.length ? it.q : ['1 шт'];
      const inCart = findInCart(name);
      const card = document.createElement('div');
      card.className = 'prod' + (inCart ? ' in-cart' : '');
      const nm = document.createElement('div');
      nm.className = 'prod-name';
      nm.textContent = name;
      card.appendChild(nm);

      if (inCart) {
        const stepper = document.createElement('div');
        stepper.className = 'stepper';
        const minus = document.createElement('button');
        minus.type = 'button'; minus.className = 'step-btn'; minus.textContent = '−';
        minus.addEventListener('click', e => {
          e.stopPropagation();
          const qi = qtys.indexOf(inCart.qty);
          if (qi > 0) addOrUpdateItem(name, qtys[qi - 1], cat.name);
          else removeItemById(inCart.id);
        });
        const val = document.createElement('span');
        val.className = 'step-val';
        val.textContent = inCart.qty || '✓';
        const plus = document.createElement('button');
        plus.type = 'button'; plus.className = 'step-btn'; plus.textContent = '+';
        plus.addEventListener('click', e => {
          e.stopPropagation();
          const qi = qtys.indexOf(inCart.qty);
          if (qi >= 0 && qi < qtys.length - 1) addOrUpdateItem(name, qtys[qi + 1], cat.name);
          else openQtySheet(it, cat.name);
        });
        stepper.appendChild(minus); stepper.appendChild(val); stepper.appendChild(plus);
        card.appendChild(stepper);
      } else {
        const sub = document.createElement('div');
        sub.className = 'prod-sub';
        sub.textContent = qtys[0] || '1 шт';
        card.appendChild(sub);
      }
      card.addEventListener('click', () => openQtySheet(it, cat.name));
      grid.appendChild(card);
    });
    sec.appendChild(grid);
    root.appendChild(sec);
  });

  if (!shown) {
    const emp = document.createElement('div');
    emp.className = 'empty';
    emp.textContent = 'Ничего не найдено — нажмите «+ Добавить» сверху, чтобы добавить свой товар.';
    root.appendChild(emp);
  }
}

function renderCart() {
  $('cartBadge').textContent = String(items.length);
  const isShopping = listStatus === 'sent' || listStatus === 'shopping' || listStatus === 'partial' || listStatus === 'completed';
  const pWrap = $('progressWrap');
  pWrap.textContent = '';

  if (isShopping && items.length > 0) {
    const bought = items.filter(i => i.status === 'bought').length;
    const pct = Math.round((bought / items.length) * 100);
    const pc = document.createElement('div'); pc.className = 'progress-card';
    const top = document.createElement('div'); top.className = 'progress-top';
    const l = document.createElement('span'); l.textContent = 'Прогресс покупок';
    const r = document.createElement('span'); r.textContent = bought + ' из ' + items.length;
    top.appendChild(l); top.appendChild(r);
    const bar = document.createElement('div'); bar.className = 'progress-bar';
    const fill = document.createElement('div'); fill.className = 'progress-fill'; fill.style.width = pct + '%';
    bar.appendChild(fill);
    pc.appendChild(top); pc.appendChild(bar);
    pWrap.appendChild(pc);
  }

  const root = $('cartRoot');
  root.textContent = '';
  if (!items.length) {
    const emp = document.createElement('div');
    emp.className = 'empty';
    emp.textContent = 'Корзина пуста — выберите продукты во вкладке «Каталог».';
    root.appendChild(emp);
    return;
  }

  // В режиме покупок купленные уходят в свёрнутый блок внизу — сверху только то, что ещё нужно найти!
  const activeItems = isShopping ? items.filter(i => i.status !== 'bought') : items;
  const boughtItems = isShopping ? items.filter(i => i.status === 'bought') : [];

  function buildRow(it) {
    const row = document.createElement('div');
    row.className = 'cart-row' + (isShopping && it.status === 'bought' ? ' bought' : '') + (isShopping && it.status === 'missing' ? ' missing' : '');

    const main = document.createElement('div');
    main.className = 'cart-main';
    if (isShopping) {
      main.style.cursor = 'pointer';
      const chk = document.createElement('span');
      chk.className = 'chk' + (it.status === 'bought' ? ' on' : '');
      chk.textContent = it.status === 'bought' ? '✓' : '';
      main.appendChild(chk);
      main.addEventListener('click', () => {
        const now = Date.now();
        it.status = it.status === 'bought' ? 'pending' : 'bought';
        it.statusUpdatedAt = now; it.updatedAt = now;
        renderCart(); scheduleSave();
      });
    }

    const col = document.createElement('div');
    const nm = document.createElement('div'); nm.className = 'cart-name';
    nm.textContent = (isShopping && it.status === 'missing' ? '⚠️ ' : '') + it.name;
    col.appendChild(nm);
    if (it.qty) {
      const q = document.createElement('div'); q.className = 'cart-qty'; q.textContent = it.qty;
      col.appendChild(q);
    }
    if (it.note) {
      const nt = document.createElement('div'); nt.className = 'cart-note'; nt.textContent = it.note;
      col.appendChild(nt);
    }
    main.appendChild(col);
    row.appendChild(main);

    if (isShopping) {
      if (it.status !== 'bought') {
        const mb = document.createElement('button');
        mb.type = 'button';
        mb.className = 'miss-btn' + (it.status === 'missing' ? ' on' : '');
        mb.textContent = it.status === 'missing' ? 'Нет ✕' : 'Нет';
        mb.addEventListener('click', () => {
          const now = Date.now();
          it.status = it.status === 'missing' ? 'pending' : 'missing';
          it.statusUpdatedAt = now; it.updatedAt = now;
          renderCart(); scheduleSave();
        });
        row.appendChild(mb);
      }
    } else {
      const nb = document.createElement('button');
      nb.type = 'button'; nb.className = 'note-btn'; nb.textContent = '✏️';
      nb.addEventListener('click', () => {
        editingNoteId = it.id;
        $('noteTitle').textContent = '✏️ ' + it.name;
        $('noteInput').value = it.note || '';
        $('noteBg').classList.add('open');
        $('noteInput').focus();
      });
      row.appendChild(nb);

      const del = document.createElement('button');
      del.type = 'button'; del.className = 'del-btn'; del.textContent = '✕';
      del.addEventListener('click', () => removeItemById(it.id));
      row.appendChild(del);
    }
    return row;
  }

  // Группировка активных позиций по отделам (как в магазине)
  const catOrder = new Map();
  (BOOT.catalog || []).forEach((c, idx) => {
    catOrder.set(c.name, idx);
    (c.items || []).forEach(ci => catOrder.set('item:' + String(ci.n || ci.name || '').toLowerCase(), idx));
  });
  const groups = new Map();
  activeItems.forEach(it => {
    const low = String(it.name || '').toLowerCase();
    const cIdx = catOrder.has('item:' + low) ? catOrder.get('item:' + low) : (catOrder.has(it.category) ? catOrder.get(it.category) : 99);
    const gTitle = cIdx < 99 && BOOT.catalog[cIdx] ? ((BOOT.catalog[cIdx].icon ? BOOT.catalog[cIdx].icon + ' ' : '') + BOOT.catalog[cIdx].name) : '📝 Своё / разное';
    if (!groups.has(cIdx)) groups.set(cIdx, { title: gTitle, list: [] });
    groups.get(cIdx).list.push(it);
  });

  Array.from(groups.keys()).sort((a, b) => a - b).forEach(k => {
    const grp = groups.get(k);
    const gt = document.createElement('div');
    gt.className = 'cart-grp-title';
    gt.textContent = grp.title;
    root.appendChild(gt);

    const card = document.createElement('div');
    card.className = 'cart-card';
    grp.list.forEach(it => card.appendChild(buildRow(it)));
    root.appendChild(card);
  });

  if (boughtItems.length > 0) {
    const tog = document.createElement('button');
    tog.type = 'button'; tog.className = 'bought-toggle';
    const tl = document.createElement('span'); tl.textContent = '✓ Куплено (' + boughtItems.length + ')';
    const tr = document.createElement('span'); tr.textContent = showBoughtBlock ? '▲ Скрыть' : '▼ Показать';
    tog.appendChild(tl); tog.appendChild(tr);
    tog.addEventListener('click', () => { showBoughtBlock = !showBoughtBlock; renderCart(); });
    root.appendChild(tog);
    if (showBoughtBlock) {
      const bCard = document.createElement('div');
      bCard.className = 'cart-card';
      bCard.style.marginTop = '6px';
      boughtItems.forEach(it => bCard.appendChild(buildRow(it)));
      root.appendChild(bCard);
    }
  }
}

function renderAll() {
  renderFreqBar();
  renderCatGrid();
  renderCatalog();
  renderCart();
  const isShopping = listStatus === 'sent' || listStatus === 'shopping' || listStatus === 'partial' || listStatus === 'completed';
  $('sendBtn').disabled = items.length === 0;
  $('sendBtn').textContent = isShopping
    ? '✅ Всё купил'
    : (items.length > 0 ? ('📨 Отправить (' + items.length + ')') : '📨 Отправить');
}

function scheduleSave() {
  setSync('saving', 'Сохранение…');
  clearTimeout(saveTimer);
  saveTimer = setTimeout(() => { saveTimer = null; flushSave(); }, 350);
}

async function flushSave() {
  if (saving) { pendingSave = true; return; }
  saving = true; pendingSave = false;
  const delCopy = deletedIds.slice();
  try {
    const r = await fetch(API_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Shop-Token': BOOT.userToken },
      body: JSON.stringify({ action: 'sync', baseVersion: version, items, deletedIds: delCopy })
    });
    if (!r.ok) throw new Error('HTTP ' + r.status);
    const j = await r.json();
    if (j.ok) {
      version = j.version;
      deletedIds = deletedIds.filter(id => !delCopy.includes(id));
      if (!pendingSave) {
        items = j.items || items;
        if (j.status) listStatus = j.status;
        setSync('ok', 'Сохранено');
        renderAll();
      }
    } else {
      throw new Error(j.error || 'sync_error');
    }
  } catch (e) {
    setSync('err', 'Офлайн');
  } finally {
    saving = false;
    if (pendingSave) flushSave();
  }
}

async function pollServer() {
  if (document.hidden || saving || pendingSave || saveTimer) return;
  try {
    const r = await fetch(API_URL, { headers: { 'X-Shop-Token': BOOT.userToken } });
    if (!r.ok || saving || pendingSave || saveTimer) return;
    const j = await r.json();
    if (j.ok && (j.version !== version || j.status !== listStatus)) {
      version = j.version;
      listStatus = j.status || listStatus;
      items = j.items || [];
      renderAll();
    }
  } catch {}
}

function switchTab(tab) {
  activeTab = tab;
  if (tab === 'cart') {
    $('tabCart').classList.add('active'); $('tabCatalog').classList.remove('active');
    $('viewCart').style.display = 'block'; $('viewCatalog').style.display = 'none';
  } else {
    $('tabCatalog').classList.add('active'); $('tabCart').classList.remove('active');
    $('viewCatalog').style.display = 'block'; $('viewCart').style.display = 'none';
  }
}

$('tabCatalog').addEventListener('click', () => switchTab('catalog'));
$('tabCart').addEventListener('click', () => switchTab('cart'));

$('searchInput').addEventListener('input', e => {
  searchQuery = e.target.value || '';
  renderCatGrid();
  renderCatalog();
});
$('addCustomBtn').addEventListener('click', () => {
  const val = ($('searchInput').value || '').trim();
  if (!val) { $('searchInput').focus(); return; }
  addOrUpdateItem(val, '', 'custom');
  $('searchInput').value = ''; searchQuery = '';
  renderCatalog();
});

async function doSendWithTarget(target) {
  $('sendBg').classList.remove('open');
  $('sendBtn').disabled = true;
  setSync('saving', 'Отправка…');
  try {
    await flushSave();
    const r = await fetch(API_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Shop-Token': BOOT.userToken },
      body: JSON.stringify({ action: 'send', target })
    });
    const j = await r.json();
    if (!r.ok || !j.ok) throw new Error('HTTP ' + r.status + (j.error ? ' ' + j.error : ''));
    version = j.version || version;
    listStatus = 'sent';
    setSync('ok', 'Отправлено');
    showToast(target === 'self' ? '🙋 Режим покупок включён!' : target === 'both' ? '👥 Список отправлен обоим!' : '📨 Список отправлен!');
    renderAll();
  } catch (e) {
    setSync('err', 'Ошибка');
    showToast('Ошибка: ' + e.message);
  } finally {
    $('sendBtn').disabled = items.length === 0;
  }
}

let pendingSendTarget = 'partner';

function openSendConfirm(target) {
  pendingSendTarget = target;
  const label = target === 'self' ? '🙋 Для себя (в магазин)' : target === 'both' ? '👥 Обоим' : ('👤 ' + (BOOT.partnerName || 'Партнёру'));
  $('sendConfirmTitle').textContent = 'Отправить список (' + items.length + ' поз.) → ' + label + '?';
  $('sendStep1').style.display = 'none';
  $('sendStep2').style.display = 'block';
}

$('sendPartner').textContent = '👤 ' + (BOOT.partnerName || 'Партнёру');
$('sendPartner').addEventListener('click', () => openSendConfirm('partner'));
$('sendSelf').addEventListener('click', () => openSendConfirm('self'));
$('sendBoth').addEventListener('click', () => openSendConfirm('both'));
$('sendConfirmOk').addEventListener('click', () => doSendWithTarget(pendingSendTarget));
$('sendConfirmBack').addEventListener('click', () => {
  $('sendStep2').style.display = 'none';
  $('sendStep1').style.display = 'block';
});
$('sendCancel').addEventListener('click', () => $('sendBg').classList.remove('open'));
$('sendBg').addEventListener('click', e => { if (e.target === $('sendBg')) $('sendBg').classList.remove('open'); });

$('sendBtn').addEventListener('click', async () => {
  if (!items.length) return;
  const isShopping = listStatus === 'sent' || listStatus === 'shopping' || listStatus === 'partial' || listStatus === 'completed';
  if (!isShopping) {
    $('sendStep2').style.display = 'none';
    $('sendStep1').style.display = 'block';
    $('sendBg').classList.add('open');
    return;
  }
  lastUnboughtSnapshot = items.filter(i => i.status !== 'bought').map(i => ({ name: i.name, qty: i.qty, note: i.note || '', category: i.category || 'other' }));
  $('sendBtn').disabled = true;
  setSync('saving', 'Завершение…');
  try {
    await flushSave();
    const r = await fetch(API_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Shop-Token': BOOT.userToken },
      body: JSON.stringify({ action: 'complete' })
    });
    const j = await r.json();
    if (!r.ok || !j.ok) throw new Error('HTTP ' + r.status + (j.error ? ' ' + j.error : ''));
    version = j.version || version;
    items = j.items || [];
    listStatus = 'created';
    setSync('ok', 'Завершено');
    renderAll();
    $('receiptInput').value = '';
    $('carryMissingBtn').style.display = lastUnboughtSnapshot.length > 0 ? 'block' : 'none';
    $('carryMissingBtn').textContent = '🔄 Перенести некупленное (' + lastUnboughtSnapshot.length + ') в новый список';
    $('receiptBg').classList.add('open');
    $('receiptInput').focus();
  } catch (e) {
    setSync('err', 'Ошибка');
    showToast('Ошибка: ' + e.message);
  } finally {
    $('sendBtn').disabled = items.length === 0;
  }
});

$('noteCancel').addEventListener('click', () => $('noteBg').classList.remove('open'));
$('noteBg').addEventListener('click', e => { if (e.target === $('noteBg')) $('noteBg').classList.remove('open'); });
$('noteSave').addEventListener('click', () => {
  const it = items.find(x => x.id === editingNoteId);
  if (it) {
    const now = Date.now();
    it.note = ($('noteInput').value || '').trim();
    it.qtyUpdatedAt = now; it.updatedAt = now;
    renderCart(); scheduleSave();
  }
  $('noteBg').classList.remove('open');
});

$('carryMissingBtn').addEventListener('click', () => {
  const now = Date.now();
  lastUnboughtSnapshot.forEach(m => {
    items.push({ id: uid(), name: m.name, qty: m.qty, note: m.note, category: m.category, status: 'pending', createdAt: now, updatedAt: now, qtyUpdatedAt: now, statusUpdatedAt: now });
  });
  lastUnboughtSnapshot = [];
  $('carryMissingBtn').style.display = 'none';
  renderAll(); scheduleSave();
  showToast('🔄 Некупленное перенесено в новый список');
});

$('receiptSkip').addEventListener('click', () => $('receiptBg').classList.remove('open'));
$('receiptBg').addEventListener('click', e => { if (e.target === $('receiptBg')) $('receiptBg').classList.remove('open'); });
$('receiptSave').addEventListener('click', async () => {
  const val = ($('receiptInput').value || '').trim();
  if (!val) { $('receiptBg').classList.remove('open'); return; }
  $('receiptBg').classList.remove('open');
  try {
    const r = await fetch(API_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Shop-Token': BOOT.userToken },
      body: JSON.stringify({ action: 'recordReceipt', sum: val })
    });
    const j = await r.json();
    if (j.ok) showToast('💳 Записано в бюджет: Продукты — ' + j.recorded + ' ₽');
    else showToast('Не удалось записать чек');
  } catch { showToast('Ошибка сети при записи чека'); }
});

$('clearBtn').addEventListener('click', async () => {
  if (!items.length) return;
  if (!confirm('Очистить весь список покупок?')) return;
  if (saveTimer) { clearTimeout(saveTimer); saveTimer = null; }
  pendingSave = false;
  items = []; deletedIds = []; listStatus = 'created';
  renderAll();
  try {
    const r = await fetch(API_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Shop-Token': BOOT.userToken },
      body: JSON.stringify({ action: 'clear' })
    });
    const j = await r.json();
    if (j.ok) { version = j.version; setSync('ok', 'Очищено'); showToast('🧹 Корзина очищена'); }
  } catch { setSync('err', 'Офлайн'); }
});

renderQuickBar();
renderAll();
if (items.length > 0) switchTab('cart');
setInterval(pollServer, 5000);
document.addEventListener('visibilitychange', () => { if (!document.hidden) pollServer(); });
window.addEventListener('online', () => { setSync('saving', 'Синхронизация…'); flushSave(); });
</script>
</body>
</html>`;
}
