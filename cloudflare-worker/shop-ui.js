// Мобильная полноэкранная страница списка покупок (отдаётся по GET /shop)
export function renderShopHtml(catalog, basicPack) {
  const catJson = JSON.stringify(catalog);
  const basicJson = JSON.stringify(basicPack);
  return `<!DOCTYPE html>
<html lang="ru">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<title>Список покупок</title>
<style>
  :root {
    --bg: #f5f6f8; --card: #ffffff; --text: #1a1d21; --sub: #6b7280;
    --border: #e5e7eb; --accent: #2688eb; --green: #22c55e; --red: #ef4444;
    --chip: #f1f5f9; --chip-on: #dbeafe; --chip-on-text: #1d4ed8;
  }
  @media (prefers-color-scheme: dark) {
    :root {
      --bg: #111317; --card: #1c1f26; --text: #f3f4f6; --sub: #9ca3af;
      --border: #2c313c; --accent: #4aa3ff; --green: #22c55e; --red: #f87171;
      --chip: #262a34; --chip-on: #1e3a5f; --chip-on-text: #93c5fd;
    }
  }
  * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
  body { margin: 0; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; background: var(--bg); color: var(--text); padding-bottom: 92px; }
  header { position: sticky; top: 0; z-index: 20; background: var(--card); border-bottom: 1px solid var(--border); padding: 12px 14px; }
  .top-row { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 10px; }
  h1 { margin: 0; font-size: 19px; font-weight: 700; }
  .badge { background: var(--accent); color: #fff; border-radius: 999px; padding: 3px 10px; font-size: 13px; font-weight: 600; }
  .search { width: 100%; padding: 11px 14px; border-radius: 12px; border: 1px solid var(--border); background: var(--bg); color: var(--text); font-size: 16px; outline: none; }
  .actions { display: flex; gap: 8px; padding: 10px 14px 4px; flex-wrap: wrap; }
  .btn-sm { flex: 1; min-width: 120px; padding: 11px 10px; border-radius: 12px; border: 1px solid var(--border); background: var(--card); color: var(--text); font-size: 14px; font-weight: 600; cursor: pointer; text-align: center; }
  .btn-sm.primary { background: var(--accent); color: #fff; border-color: var(--accent); }
  .btn-sm.danger { color: var(--red); }
  .custom-box { display: flex; gap: 8px; padding: 8px 14px 10px; }
  .custom-box input { flex: 1; padding: 11px 14px; border-radius: 12px; border: 1px solid var(--border); background: var(--card); color: var(--text); font-size: 15px; outline: none; }
  .custom-box button { padding: 0 18px; border-radius: 12px; border: none; background: var(--accent); color: #fff; font-size: 20px; font-weight: 700; cursor: pointer; }
  .depts { padding: 4px 12px; display: flex; flex-direction: column; gap: 10px; }
  .dept { background: var(--card); border-radius: 14px; border: 1px solid var(--border); overflow: hidden; }
  .dept-head { display: flex; align-items: center; justify-content: space-between; padding: 14px; cursor: pointer; user-select: none; }
  .dept-title { font-size: 16px; font-weight: 600; display: flex; align-items: center; gap: 8px; }
  .dept-meta { display: flex; align-items: center; gap: 8px; font-size: 13px; color: var(--sub); }
  .dept-cnt { background: var(--green); color: #fff; border-radius: 999px; padding: 2px 8px; font-size: 12px; font-weight: 700; }
  .dept-body { display: none; border-top: 1px solid var(--border); }
  .dept.open .dept-body { display: block; }
  .item { padding: 12px 14px; border-bottom: 1px solid var(--border); }
  .item:last-child { border-bottom: none; }
  .item-row { display: flex; align-items: center; justify-content: space-between; gap: 10px; cursor: pointer; }
  .item-name { font-size: 16px; line-height: 1.3; }
  .item-qty { font-size: 13px; color: var(--accent); font-weight: 600; margin-top: 2px; }
  .check { width: 26px; height: 26px; border-radius: 8px; border: 2px solid var(--border); display: flex; align-items: center; justify-content: center; flex-shrink: 0; font-size: 16px; }
  .item.on .check { background: var(--green); border-color: var(--green); color: #fff; }
  .chips { display: none; flex-wrap: wrap; gap: 7px; margin-top: 10px; }
  .item.on .chips { display: flex; }
  .chip { padding: 8px 12px; border-radius: 10px; background: var(--chip); color: var(--text); font-size: 14px; font-weight: 500; border: none; cursor: pointer; }
  .chip.active { background: var(--chip-on); color: var(--chip-on-text); font-weight: 700; }
  .bar { position: fixed; left: 0; right: 0; bottom: 0; z-index: 30; background: var(--card); border-top: 1px solid var(--border); padding: 10px 14px calc(10px + env(safe-area-inset-bottom)); display: flex; gap: 10px; }
  .bar button { flex: 1; padding: 14px 12px; border-radius: 14px; border: none; font-size: 15px; font-weight: 700; cursor: pointer; }
  .bar .cart-btn { background: var(--chip); color: var(--text); flex: 0.85; }
  .bar .send-btn { background: var(--green); color: #fff; flex: 1.3; }
  .bar .send-btn:disabled { opacity: 0.5; }
  .modal-bg { position: fixed; inset: 0; z-index: 40; background: rgba(0,0,0,0.5); display: none; align-items: flex-end; }
  .modal-bg.open { display: flex; }
  .modal { background: var(--card); width: 100%; max-height: 82vh; border-radius: 20px 20px 0 0; padding: 16px; overflow-y: auto; }
  .modal-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
  .cart-item { display: flex; justify-content: space-between; align-items: center; padding: 11px 0; border-bottom: 1px solid var(--border); font-size: 15px; }
  .rm-btn { border: none; background: none; color: var(--red); font-size: 18px; padding: 4px 10px; cursor: pointer; }
  .toast { position: fixed; top: 16px; left: 50%; transform: translateX(-50%); z-index: 50; background: #111827; color: #fff; padding: 10px 16px; border-radius: 12px; font-size: 14px; font-weight: 600; display: none; box-shadow: 0 6px 20px rgba(0,0,0,0.25); }
</style>
</head>
<body>
<div class="toast" id="toast"></div>
<header>
  <div class="top-row">
    <h1>🛒 Список покупок</h1>
    <span class="badge" id="cntBadge">0 поз.</span>
  </div>
  <input class="search" id="search" type="search" placeholder="🔍 Поиск товара по всем отделам...">
</header>

<div class="actions">
  <button class="btn-sm primary" onclick="addBasic()">⭐ Базовый набор</button>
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
      <h2 style="margin:0;font-size:18px">📋 Выбранные товары</h2>
      <button class="rm-btn" style="color:var(--sub)" onclick="closeCart()">✕</button>
    </div>
    <div id="cartList"></div>
  </div>
</div>

<script>
const CATALOG = ${catJson};
const BASIC = ${basicJson};
const peerId = new URLSearchParams(location.search).get('peer') || '';
let list = [];
let lastSent = [];
const openDepts = new Set([1]);
let saveTimer = null;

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
  clearTimeout(saveTimer);
  saveTimer = setTimeout(() => {
    fetch('/api/shop', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ action: 'save', list, peerId })
    }).catch(() => {});
  }, 350);
}

function toggleItem(name, defaultQty) {
  const i = findIdx(name);
  if (i >= 0) { list.splice(i, 1); }
  else { list.push(defaultQty ? name + ' — ' + defaultQty : name); }
  render(); scheduleSave();
}

function setQty(name, q) {
  const i = findIdx(name);
  const entry = q ? name + ' — ' + q : name;
  if (i >= 0) list[i] = entry; else list.push(entry);
  render(); scheduleSave();
}

function addBasic() {
  let added = 0;
  for (const x of BASIC) {
    if (findIdx(x.split(' — ')[0]) < 0) { list.push(x); added++; }
  }
  toast(added ? '⭐ Добавлен базовый набор (+' + added + ')' : '⭐ Базовый набор уже в списке');
  render(); scheduleSave();
}

function addRepeat() {
  let added = 0;
  for (const x of lastSent) {
    if (findIdx(x.split(' — ')[0]) < 0) { list.push(x); added++; }
  }
  toast('🔁 Прошлый список загружен (+' + added + ')');
  render(); scheduleSave();
}

function clearAll() {
  if (!list.length) return;
  list = [];
  toast('🗑 Список очищен');
  render(); scheduleSave();
}

function addCustom() {
  const inp = document.getElementById('customInput');
  const raw = inp.value.trim();
  if (!raw) return;
  const parts = raw.split(/[,;\\n]+/).map(s => s.trim()).filter(Boolean);
  for (const p of parts) {
    const item = p.charAt(0).toUpperCase() + p.slice(1);
    if (findIdx(item.split(' — ')[0]) < 0) list.push(item);
  }
  inp.value = '';
  toast('✅ Добавлено в список');
  render(); scheduleSave();
}

document.getElementById('customInput').addEventListener('keydown', e => {
  if (e.key === 'Enter') addCustom();
});
document.getElementById('search').addEventListener('input', render);

function toggleDept(num) {
  if (openDepts.has(num)) openDepts.delete(num); else openDepts.add(num);
  render();
}

function render() {
  const q = document.getElementById('search').value.trim().toLowerCase();
  document.getElementById('cntBadge').textContent = list.length + ' поз.';
  document.getElementById('barCnt').textContent = list.length;
  document.getElementById('sendBtn').disabled = list.length === 0;
  document.getElementById('repeatBtn').style.display = lastSent.length ? '' : 'none';

  const box = document.getElementById('depts');
  box.innerHTML = '';
  for (const d of CATALOG) {
    const items = q ? d.items.filter(it => it.n.toLowerCase().includes(q)) : d.items;
    if (q && !items.length) continue;
    const selectedInDept = d.items.filter(it => findIdx(it.n) >= 0).length;
    const isOpen = q ? true : openDepts.has(d.num);

    const card = document.createElement('div');
    card.className = 'dept' + (isOpen ? ' open' : '');

    const head = document.createElement('div');
    head.className = 'dept-head';
    head.onclick = () => toggleDept(d.num);
    head.innerHTML = '<div class="dept-title"><span>' + d.icon + '</span><span>' + d.name + '</span></div>'
      + '<div class="dept-meta">' + (selectedInDept ? '<span class="dept-cnt">' + selectedInDept + '</span>' : '')
      + '<span>' + (isOpen ? '▲' : '▼') + '</span></div>';
    card.appendChild(head);

    if (isOpen) {
      const body = document.createElement('div');
      body.className = 'dept-body';
      for (const it of items) {
        const curQty = getQty(it.n);
        const on = curQty !== null;
        const el = document.createElement('div');
        el.className = 'item' + (on ? ' on' : '');

        const row = document.createElement('div');
        row.className = 'item-row';
        row.onclick = () => toggleItem(it.n, (it.q && it.q[0]) || '');
        row.innerHTML = '<div><div class="item-name">' + it.n + '</div>'
          + (on && curQty ? '<div class="item-qty">' + curQty + '</div>' : '') + '</div>'
          + '<div class="check">' + (on ? '✓' : '') + '</div>';
        el.appendChild(row);

        if (on && it.q && it.q.length) {
          const chips = document.createElement('div');
          chips.className = 'chips';
          for (const opt of it.q) {
            const b = document.createElement('button');
            b.className = 'chip' + (curQty === opt ? ' active' : '');
            b.textContent = opt;
            b.onclick = (e) => { e.stopPropagation(); setQty(it.n, opt); };
            chips.appendChild(b);
          }
          el.appendChild(chips);
        }
        body.appendChild(el);
      }
      card.appendChild(body);
    }
    box.appendChild(card);
  }
}

function openCart() {
  const cl = document.getElementById('cartList');
  if (!list.length) {
    cl.innerHTML = '<p style="color:var(--sub);text-align:center">Список пока пуст</p>';
  } else {
    cl.innerHTML = '';
    list.forEach((item, idx) => {
      const r = document.createElement('div');
      r.className = 'cart-item';
      r.innerHTML = '<span>' + item + '</span>';
      const rm = document.createElement('button');
      rm.className = 'rm-btn'; rm.textContent = '✕';
      rm.onclick = () => { list.splice(idx, 1); render(); openCart(); scheduleSave(); };
      r.appendChild(rm);
      cl.appendChild(r);
    });
  }
  document.getElementById('cartModal').classList.add('open');
}
function closeCart() { document.getElementById('cartModal').classList.remove('open'); }

async function sendToAnton() {
  if (!list.length) return;
  const btn = document.getElementById('sendBtn');
  btn.disabled = true; btn.textContent = 'Отправляем...';
  try {
    const r = await fetch('/api/shop', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ action: 'send', list, peerId })
    });
    if (r.ok) {
      toast('📨 Список отправлен Антону в VK!');
      lastSent = list.slice();
    } else {
      toast('⚠️ Ошибка отправки');
    }
  } catch (e) { toast('⚠️ Нет сети'); }
  btn.disabled = false; btn.textContent = '📨 Отправить Антону';
}

fetch('/api/shop').then(r => r.json()).then(d => {
  list = Array.isArray(d.list) ? d.list : [];
  lastSent = Array.isArray(d.lastSent) ? d.lastSent : [];
  render();
}).catch(() => render());
</script>
</body>
</html>`;
}
