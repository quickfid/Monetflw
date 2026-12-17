/**
 * Family Budget API — Google Apps Script
 * Android-приложение + отчёт в таблицу + Telegram и VK боты «с характером».
 *
 * КАК ПОДКЛЮЧИТЬ БОТОВ
 * 1. Вставьте токены TELEGRAM_BOT_TOKEN и VK_TOKEN.
 * 2. Напишите боту любое сообщение: он ответит вашим ID (Telegram или VK).
 *    Впишите ID в PEOPLE ниже (поля tg и vk). Незнакомым ботом не пользоваться.
 * 3. Развернуть → Управление развёртываниями → Изменить → Новая версия.
 * 4. Один раз запустите из редактора: setTelegramWebhook() и setTelegramCommands().
 * 5. VK: Управление сообществом → Callback API → адрес /exec, событие «Входящее сообщение»,
 *    при желании задайте секретный ключ и впишите его в VK_SECRET.
 *
 * Имена в sheetName должны совпадать с «Людьми» в приложении (Ещё → Люди).
 */

// ═════════════════════════ 1. НАСТРОЙКИ ═════════════════════════
const SPREADSHEET_ID = '1OWiAB52zn03KBZC8WQa6kyl3yx5E6oWUIDIqYVrrkSk';
const OPERATIONS_SHEET = 'Операции';
const REQUESTS_SHEET = '_API_Requests';
const API_TOKEN = 'mf9kX2pQ7vL4nR8wZ3cB6yH1jT5dN0sA4eG8';

const TELEGRAM_BOT_TOKEN = 'ВСТАВЬТЕ_СЮДА_ТОКЕН_TELEGRAM_БОТА';
const VK_TOKEN = 'ВСТАВЬТЕ_СЮДА_ТОКЕН_VK_СООБЩЕСТВА';
const VK_CONFIRMATION = '';  // строка подтверждения Callback API
const VK_SECRET = '';        // секретный ключ Callback API (необязательно)

function secretProp_(key, fallback) {
  try {
    const v = PropertiesService.getScriptProperties().getProperty(key);
    if (v && String(v).trim()) return String(v).trim();
  } catch (_) {}
  return fallback;
}
function apiToken_() { return secretProp_('API_TOKEN', API_TOKEN); }
function tgToken_() { return secretProp_('TELEGRAM_BOT_TOKEN', TELEGRAM_BOT_TOKEN); }
function vkToken_() { return secretProp_('VK_TOKEN', VK_TOKEN); }
function vkConfirmation_() { return secretProp_('VK_CONFIRMATION', VK_CONFIRMATION); }
function vkSecret_() { return secretProp_('VK_SECRET', VK_SECRET); }

const DEFAULT_ACCOUNT = 'Карта';
const CASH_ACCOUNT = 'Наличные';
const CURRENCY = '₽';
const BIG_EXPENSE = 5000;
const HUGE_EXPENSE = 15000;
// Сообщать второму человеку о крупной трате от этой суммы (0 = выключено).
const NOTIFY_PARTNER_FROM = 3000;

const BASIC_WEEKLY_PACK = [
  'Молоко — 1 л', 'Хлеб — 1 шт', 'Яйца куриные — 1 уп', 'Сыр — 1 шт',
  'Куриное филе — 1 кг', 'Бананы — 1 кг', 'Огурцы — 0.5 кг', 'Томаты — 0.5 кг'
];

const PEOPLE = {
  anton: { key: 'anton', sheetName: 'Антон', aliases: [], nick: 'Антон', wrote: 'записал', tg: '1042855366', vk: '202608178' },
  dasha: { key: 'dasha', sheetName: 'Дарья', aliases: ['Даша', 'Жена'], nick: 'Даша', wrote: 'записала', tg: '', vk: '101021773' }
};

// ═════════════════════════ 2. ВХОДНАЯ ТОЧКА ═════════════════════════
function doPost(e) {
  try {
    const data = JSON.parse((e && e.postData && e.postData.contents) || '{}');
    if (data.type === 'confirmation') return ContentService.createTextOutput(vkConfirmation_());
    if (data.type === 'message_new') {
      try {
        AI_HINT_CATEGORY_ = String(data.aiCategory || '').trim();
        return handleVkUpdate_(data);
      } finally {
        AI_HINT_CATEGORY_ = '';
      }
    }
    if (data.callback_query || data.message) return handleTelegramUpdate_(data);

    if (!constantTimeEqual_(String(data.token || ''), apiToken_())) return json_({ ok: false, error: 'unauthorized' });
    // Автосинхронизация параметров бюджета из Android-приложения (доход, обязательные, свободный лимит)
    const props = PropertiesService.getScriptProperties();
    if (data.monthlyIncomeRub !== undefined) {
      const miRub = Number(data.monthlyIncomeRub);
      if (isFinite(miRub) && miRub > 0) props.setProperty('MONTHLY_INCOME_RUB', String(Math.round(miRub)));
    }
    if (data.mandatoryTotalRub !== undefined && data.mandatoryTotalRub !== null && String(data.mandatoryTotalRub).trim() !== '') {
      const mtRub = Number(data.mandatoryTotalRub);
      if (isFinite(mtRub) && mtRub >= 0) props.setProperty('MANDATORY_TOTAL_RUB', String(Math.round(mtRub)));
    }
    if (data.monthlyBudgetRub !== undefined) {
      const mbRub = Number(data.monthlyBudgetRub);
      if (isFinite(mbRub) && mbRub > 0) props.setProperty('MONTHLY_BUDGET_RUB', String(Math.round(mbRub)));
    }
    switch (data.action) {
      case 'exportReport': return exportReport_(data);
      case 'getOperations': return getOperations_(data);
      case 'deleteOperation': return deleteOperation_(data);
      case 'deleteOperationsBatch': return deleteOperationsBatch_(data);
      case 'getSummary': return getSummary_();
      case 'clearAll': return clearAll_();
      case 'getShopState': return json_({ ok: true, state: props.getProperty('VK_SHOP_STATE') || '' });
      case 'setShopState':
        props.setProperty('VK_SHOP_STATE', String(data.state || ''));
        return json_({ ok: true });
      case 'addOperations': return addOperations_(data);
      case 'addOperation': return addOperation_(data);
      default: return json_({ ok: false, error: 'unknown_action' });
    }
  } catch (err) {
    return json_({ ok: false, error: 'server_error', message: String((err && err.message) || err) });
  }
}

function doGet(e) {
  const token = String((e && e.parameter && e.parameter.token) || '');
  if (!constantTimeEqual_(token, apiToken_())) return json_({ ok: false, error: 'unauthorized' });
  try {
    const action = String((e && e.parameter && e.parameter.action) || '');
    if (action === 'getSummary') return getSummary_();
    const sheet = openSpreadsheet_().getSheetByName(OPERATIONS_SHEET);
    return json_({ ok: true, sheet: OPERATIONS_SHEET, rows: sheet ? Math.max(0, sheet.getLastRow() - 1) : 0 });
  } catch (err) {
    return json_({ ok: false, error: 'server_error', message: String((err && err.message) || err) });
  }
}

// ═════════════════════════ 3. API ДЛЯ ANDROID ═════════════════════════
function addOperation_(data) {
  const op = validateOp_(data);
  if (op.error) return json_({ ok: false, error: op.error });
  const res = withLock_(20, function () { return upsertOps_([op]); });
  const x = res.results[0];
  return json_({ ok: true, duplicate: x.updated, updated: x.updated, row: x.row, updatedAt: res.updatedAt });
}

function addOperations_(data) {
  const items = Array.isArray(data.operations) ? data.operations : [];
  if (!items.length || items.length > 100) return json_({ ok: false, error: 'invalid_batch_size' });
  const byId = {};
  for (let i = 0; i < items.length; i++) {
    const op = validateOp_(items[i]);
    if (op.error) return json_({ ok: false, error: op.error, index: i });
    byId[op.requestId] = op; // повтор в пакете: побеждает последний
  }
  const parsed = Object.keys(byId).map(function (k) { return byId[k]; });
  const res = withLock_(25, function () { return upsertOps_(parsed); });
  return json_({ ok: true, count: res.results.length, updatedAt: res.updatedAt, results: res.results });
}

function clearAll_() {
  return withLock_(25, function () {
    const ss = openSpreadsheet_();
    let clearedOps = 0;

    // 1. Очищаем лист операций (оставляя заголовок)
    const opSheet = ss.getSheetByName(OPERATIONS_SHEET);
    if (opSheet && opSheet.getLastRow() > 1) {
      clearedOps = opSheet.getLastRow() - 1;
      opSheet.deleteRows(2, clearedOps);
    }

    // 2. Очищаем служебный лист запросов (история синхронизации)
    const reqSheet = ss.getSheetByName(REQUESTS_SHEET);
    if (reqSheet && reqSheet.getLastRow() > 1) {
      reqSheet.deleteRows(2, reqSheet.getLastRow() - 1);
    }

    // 3. Очищаем листы отчётов, лимитов и бюджетов, если они есть
    ['Отчёт', 'Отчет', 'Лимиты', 'Бюджет', 'Итоги'].forEach(function (name) {
      const sh = ss.getSheetByName(name);
      if (sh && sh.getLastRow() > 1) {
        sh.deleteRows(2, sh.getLastRow() - 1);
      }
    });

    // 4. Сбрасываем кэш и лимиты/состояния ботов (не трогая токены и ID чатов)
    try {
      const props = PropertiesService.getScriptProperties();
      const all = props.getProperties();
      Object.keys(all).forEach(function (k) {
        if (/^(limit|budget|spent|daily|month|mandatory|report|plan|balance|bot_|state_|shop_|last_)/i.test(k)) {
          props.deleteProperty(k);
        }
      });
    } catch (_) {}

    return json_({ ok: true, cleared: clearedOps });
  });
}

/**
 * Единая формула свободного бюджета месяца (синхронизирована с Android BudgetControl):
 * Доход − Обязательные − Свободные траты, без двойного вычитания уже оплаченных обязательных.
 */
function computeMonthBudgetInfo_(st, props) {
  const fixedCats = {};
  for (let i = 0; i < CATEGORY_RULES.length; i++) {
    if (FIXED_GROUPS.indexOf(CATEGORY_RULES[i].group) >= 0) {
      fixedCats[CATEGORY_RULES[i].name.toLowerCase()] = true;
    }
  }
  let mandatorySpent = 0;
  for (const cat in st.cats) {
    if (fixedCats[String(cat || '').trim().toLowerCase()]) {
      mandatorySpent += st.cats[cat];
    }
  }
  const freeSpent = Math.max(0, st.monthFam - mandatorySpent);
  const storedIncome = Number(props.getProperty('MONTHLY_INCOME_RUB')) || 0;
  const storedMandatoryRaw = props.getProperty('MANDATORY_TOTAL_RUB');
  const hasStoredMandatory = storedMandatoryRaw !== null && storedMandatoryRaw !== '' && isFinite(Number(storedMandatoryRaw));
  const storedMandatory = hasStoredMandatory ? Math.max(0, Number(storedMandatoryRaw)) : 0;
  const storedFreeBudget = Number(props.getProperty('MONTHLY_BUDGET_RUB')) || 0;

  const effectiveIncome = Math.max(st.monthIncome, storedIncome);
  let freeBudget;
  let remaining;
  if (effectiveIncome > 0 && hasStoredMandatory) {
    freeBudget = Math.max(0, effectiveIncome - storedMandatory);
    const mandatoryUnpaid = Math.max(0, storedMandatory - mandatorySpent);
    remaining = effectiveIncome - st.monthFam - mandatoryUnpaid;
  } else if (storedFreeBudget > 0) {
    // Android передаёт в MONTHLY_BUDGET_RUB свободный лимит (Доход − Обязательные): вычитаем только свободные траты.
    freeBudget = storedFreeBudget;
    remaining = storedFreeBudget - freeSpent;
  } else {
    const fallbackTotal = st.monthIncome > 0 ? st.monthIncome : 94000;
    const legacyMandatoryLeft = Number(props.getProperty('MANDATORY_REMAINING_RUB')) || 0;
    freeBudget = Math.max(0, fallbackTotal - legacyMandatoryLeft);
    remaining = fallbackTotal - st.monthFam - legacyMandatoryLeft;
  }
  return {
    effectiveIncome: Math.round(effectiveIncome),
    mandatorySpent: Math.round(mandatorySpent),
    freeSpent: Math.round(freeSpent),
    freeBudget: Math.round(freeBudget),
    remaining: Math.round(remaining)
  };
}

function getSummary_() {
  const ss = openSpreadsheet_();
  const tz = ss.getSpreadsheetTimeZone() || 'Europe/Moscow';
  const todayStr = Utilities.formatDate(new Date(), tz, 'yyyy-MM-dd');
  const ops = readOps_(ss, tz, prevMonthStart_(todayStr));
  const st = computeStats_(ops, PEOPLE.anton, todayStr);
  const props = PropertiesService.getScriptProperties();
  const budget = computeMonthBudgetInfo_(st, props);
  const topCats = Object.keys(st.cats)
    .sort(function (a, b) { return st.cats[b] - st.cats[a]; })
    .slice(0, 6)
    .map(function (c) { return { name: c, sum: Math.round(st.cats[c]) }; });
  return json_({
    ok: true,
    today: todayStr,
    daySpent: Math.round(st.dayFam),
    monthSpent: Math.round(st.monthFam),
    freeSpent: budget.freeSpent,
    mandatorySpent: budget.mandatorySpent,
    monthIncome: Math.round(st.monthIncome),
    monthBudget: budget.freeBudget,
    remaining: budget.remaining,
    topCats: topCats
  });
}

function deleteOperation_(data) {
  const requestId = String(data.requestId || data.uid || '').trim();
  if (!requestId) return json_({ ok: false, error: 'invalid_request_id' });
  const res = withLock_(20, function () { return deleteByRequestId_(openSpreadsheet_(), requestId, data); });
  return json_({ ok: true, deleted: res.deleted, notFound: !!res.notFound, updatedAt: res.updatedAt });
}

function deleteOperationsBatch_(data) {
  const items = Array.isArray(data.items) ? data.items : [];
  if (!items.length) return json_({ ok: true, deleted: 0, updatedAt: Date.now() });
  return withLock_(25, function () {
    const ss = openSpreadsheet_();
    let deleted = 0;
    const nowMs = Date.now();
    for (let i = 0; i < items.length; i++) {
      const it = items[i] || {};
      const rid = String(it.requestId || it.uid || '').trim();
      if (!rid) continue;
      const res = deleteByRequestId_(ss, rid, it);
      if (res.deleted) deleted++;
    }
    return json_({ ok: true, deleted: deleted, updatedAt: nowMs });
  });
}

function getOperations_(data) {
  const ss = openSpreadsheet_();
  const sheet = ss.getSheetByName(OPERATIONS_SHEET);
  if (!sheet) return json_({ ok: true, operations: [], serverTime: Date.now() });
  const tz = ss.getSpreadsheetTimeZone();
  const since = Number(data && data.since) || 0;
  const reqs = getRequestsSheet_(ss);
  const rowToMeta = {};
  const tombstones = [];
  if (reqs.getLastRow() > 1) {
    const rv = reqs.getRange(2, 1, reqs.getLastRow() - 1, 5).getValues();
    for (let i = 0; i < rv.length; i++) {
      const id = String(rv[i][0] || '').trim();
      const rowNum = Number(rv[i][1]) || 0;
      const isDel = rv[i][3] === true || String(rv[i][3]).toLowerCase() === 'true';
      const upd = Number(rv[i][4]) || (rv[i][2] instanceof Date ? rv[i][2].getTime() : 0);
      if (!id) continue;
      if (isDel) {
        if (!since || upd >= since) tombstones.push({ id: id, uid: id, deleted: true, updatedAt: upd });
      } else if (rowNum > 1) {
        rowToMeta[rowNum] = { id: id, updatedAt: upd };
      }
    }
  }
  const ops = [];
  const lastRow = sheet.getLastRow();
  if (lastRow > 1) {
    const vals = sheet.getRange(2, 1, lastRow - 1, 9).getValues();
    for (let i = 0; i < vals.length; i++) {
      const r = vals[i];
      const amount = Number(r[1]);
      if (!r[0] || !isFinite(amount) || amount <= 0) continue;
      const rowNum = i + 2;
      const meta = rowToMeta[rowNum];
      if (since > 0 && meta && meta.updatedAt > 0 && meta.updatedAt < since) continue;
      const uid = meta ? meta.id : ('row-' + rowNum);
      ops.push({
        id: uid,
        uid: uid, // текущая версия приложения читает uid
        date: r[0] instanceof Date ? Utilities.formatDate(r[0], tz, 'yyyy-MM-dd') : String(r[0]).slice(0, 10),
        amount: amount,
        type: String(r[2] || 'Расход'),
        category: String(r[3] || ''),
        comment: String(r[4] || ''),
        paymentMethod: String(r[5] || ''),
        person: String(r[6] || ''),
        sourceAccount: String(r[7] || ''),
        destinationAccount: String(r[8] || ''),
        deleted: false,
        updatedAt: meta ? meta.updatedAt : 0
      });
    }
  }
  for (let i = 0; i < tombstones.length; i++) ops.push(tombstones[i]);
  return json_({ ok: true, operations: ops, serverTime: Date.now() });
}

function validateOp_(data) {
  const requestId = String((data && data.requestId) || '').trim();
  if (!/^[A-Za-z0-9_-]{3,80}$/.test(requestId)) return { error: 'invalid_request_id' };
  const amount = Number(String(data.amount).replace(',', '.'));
  const type = String(data.type || '');
  if (!isFinite(amount) || amount <= 0 || amount > 1e9 || ['Доход', 'Расход', 'Перевод'].indexOf(type) < 0) return { error: 'invalid_operation' };
  const category = clean_(data.category, 100);
  const person = clean_(data.person, 100);
  const source = clean_(data.sourceAccount, 100);
  const dest = clean_(data.destinationAccount, 100);
  if (!category || !person) return { error: 'category_and_person_required' };
  if (type === 'Перевод' && (!source || !dest || source === dest)) return { error: 'transfer_accounts_invalid' };
  const when = /^\d{4}-\d{2}-\d{2}$/.test(String(data.date || '')) ? new Date(String(data.date) + 'T12:00:00') : new Date();
  return {
    requestId: requestId,
    rowValues: [when, amount, type, category, clean_(data.comment, 500), clean_(data.paymentMethod, 100), person,
      type === 'Перевод' ? source : '', type === 'Перевод' ? dest : '']
  };
}

/** Единая запись операций: и для приложения, и для ботов. Вызывать под блокировкой. */
function upsertOps_(ops, opts) {
  const ss = openSpreadsheet_();
  const sheet = ss.getSheetByName(OPERATIONS_SHEET);
  if (!sheet) throw new Error('Не найден лист «Операции»');
  const reqs = getRequestsSheet_(ss);
  const map = (opts && opts.fresh) ? {} : buildRequestMap_(reqs); // fresh: новые UUID, искать дубли не нужно
  const nowMs = Date.now();
  const results = [];
  const newRows = [];
  const newReqs = [];
  const startRow = Math.max(2, sheet.getLastRow() + 1); // строка 1 — заголовки
  let nextRow = startRow;

  ops.forEach(function (op) {
    const ex = map[op.requestId];
    if (ex && !ex.deleted && ex.sheetRow > 1) {
      sheet.getRange(ex.sheetRow, 1, 1, 9).setValues([op.rowValues]);
      reqs.getRange(ex.reqRow, 3, 1, 3).setValues([[new Date(nowMs), false, nowMs]]);
      results.push({ requestId: op.requestId, row: ex.sheetRow, updated: true });
      return;
    }
    const rowMatch = /^row-(\d+)$/.exec(op.requestId);
    if (rowMatch) {
      const targetRow = Number(rowMatch[1]);
      if (targetRow > 1 && targetRow <= sheet.getLastRow()) {
        sheet.getRange(targetRow, 1, 1, 9).setValues([op.rowValues]);
        newReqs.push([op.requestId, targetRow, new Date(nowMs), false, nowMs]);
        results.push({ requestId: op.requestId, row: targetRow, updated: true });
        return;
      }
    }
    const row = nextRow++;
    newRows.push(op.rowValues);
    if (ex) { // ранее удалённый requestId: оживляем запись реестра на новой строке
      reqs.getRange(ex.reqRow, 2, 1, 4).setValues([[row, new Date(nowMs), false, nowMs]]);
    } else {
      newReqs.push([op.requestId, row, new Date(nowMs), false, nowMs]);
    }
    results.push({ requestId: op.requestId, row: row, updated: false });
  });

  if (newRows.length) {
    sheet.getRange(startRow, 1, newRows.length, 9).setValues(newRows);
    sheet.getRange(startRow, 1, newRows.length, 1).setNumberFormat('yyyy-mm-dd');
    sheet.getRange(startRow, 2, newRows.length, 1).setNumberFormat('#,##0.00');
  }
  if (newReqs.length) {
    reqs.getRange(reqs.getLastRow() + 1, 1, newReqs.length, 5).setValues(newReqs);
  }
  return { results: results, updatedAt: nowMs };
}

function deleteByRequestId_(ss, requestId, fallback) {
  const sheet = ss.getSheetByName(OPERATIONS_SHEET);
  const reqs = getRequestsSheet_(ss);
  const entry = buildRequestMap_(reqs)[requestId];
  const nowMs = Date.now();
  if (!entry) {
    const m = /^row-(\d+)$/.exec(String(requestId || ''));
    if (m && sheet) {
      const rowNum = Number(m[1]);
      if (rowNum > 1 && rowNum <= sheet.getLastRow()) {
        sheet.getRange(rowNum, 1, 1, 9).clearContent();
        reqs.appendRow([requestId, rowNum, new Date(nowMs), true, nowMs]);
        return { deleted: true, updatedAt: nowMs };
      }
    }
    // Запасной поиск по дате + сумме + категории, если uid не совпал с Requests
    if (fallback && sheet && sheet.getLastRow() > 1) {
      const fDate = String(fallback.date || '').slice(0, 10);
      const fAmt = Number(fallback.amount);
      const fCat = String(fallback.category || '').trim();
      if (fDate && isFinite(fAmt) && fAmt > 0) {
        const tz = ss.getSpreadsheetTimeZone() || 'Europe/Moscow';
        const vals = sheet.getRange(2, 1, sheet.getLastRow() - 1, 9).getValues();
        for (let i = vals.length - 1; i >= 0; i--) {
          const r = vals[i];
          const rAmt = Number(r[1]);
          if (!r[0] || !isFinite(rAmt)) continue;
          const rDate = r[0] instanceof Date ? Utilities.formatDate(r[0], tz, 'yyyy-MM-dd') : String(r[0]).slice(0, 10);
          const rCat = String(r[3] || '').trim();
          if (rDate === fDate && Math.abs(rAmt - fAmt) < 0.01 && (!fCat || rCat === fCat)) {
            const rowNum = i + 2;
            sheet.getRange(rowNum, 1, 1, 9).clearContent();
            reqs.appendRow([requestId, rowNum, new Date(nowMs), true, nowMs]);
            return { deleted: true, updatedAt: nowMs };
          }
        }
      }
    }
    return { deleted: false, notFound: true, updatedAt: nowMs };
  }
  if (sheet && entry.sheetRow > 1 && entry.sheetRow <= sheet.getLastRow()) {
    sheet.getRange(entry.sheetRow, 1, 1, 9).clearContent();
  }
  if (!entry.deleted) {
    reqs.getRange(entry.reqRow, 3, 1, 3).setValues([[new Date(nowMs), true, nowMs]]);
  }
  return { deleted: true, updatedAt: nowMs };
}

// ═════════════════════════ 4. ОТЧЁТ В ТАБЛИЦУ ═════════════════════════
function exportReport_(data) {
  const ss = openSpreadsheet_();
  const meta = data.meta || {};
  const ym = String(meta.ym || Utilities.formatDate(new Date(), ss.getSpreadsheetTimeZone(), 'yyyy-MM'));
  const title = '📊 ' + ym;
  let sh = ss.getSheetByName(title);
  if (sh) {
    sh.getCharts().forEach(function (c) { sh.removeChart(c); });
    sh.clear();
  } else {
    sh = ss.insertSheet(title);
  }
  const num = function (v) { return Number(v) || 0; };

  sh.getRange(1, 1).setValue((meta.title || ym) + (meta.name ? ' · ' + meta.name : '')).setFontSize(16).setFontWeight('bold');
  let r = 3;

  r = putTable_(sh, r, ['Доходы', 'Расходы', 'Остаток на конец', 'План расходов', 'Прогноз расходов'],
    [[num(meta.income), num(meta.expense), num(meta.closing), num(meta.budget), num(meta.projected)]], [1, 2, 3, 4, 5]);

  const plan = Array.isArray(data.plan) ? data.plan : [];
  const planStart = r;
  if (plan.length) {
    const rows = plan.map(function (p) {
      const pl = num(p.plan), fa = num(p.fact);
      return [String(p.label || p.category || ''), pl, fa, pl - fa, pl > 0 ? fa / pl : ''];
    });
    r = putTable_(sh, r, ['Категория', 'План', 'Факт', 'Остаток', '% плана'], rows, [2, 3, 4]);
    sh.getRange(planStart + 1, 5, rows.length, 1).setNumberFormat('0%');
    rows.forEach(function (row, i) { if (row[3] < 0) sh.getRange(planStart + 1 + i, 3).setFontColor('#C0392B'); });
    sh.insertChart(sh.newChart().setChartType(Charts.ChartType.BAR)
      .addRange(sh.getRange(planStart, 1, rows.length + 1, 3))
      .setPosition(3, 9, 0, 0).setOption('title', 'План и факт по категориям')
      .setOption('width', 640).setOption('height', 380).build());
  }

  const daily = Array.isArray(data.daily) ? data.daily : [];
  if (daily.length) {
    const dStart = r;
    let run = 0;
    const rows = daily.map(function (v, i) { run += num(v); return [i + 1, run, num(v)]; });
    r = putTable_(sh, r, ['День', 'Нарастающим', 'За день'], rows, [2, 3]);
    sh.insertChart(sh.newChart().setChartType(Charts.ChartType.LINE)
      .addRange(sh.getRange(dStart, 1, rows.length + 1, 2))
      .setPosition(23, 9, 0, 0).setOption('title', 'Расходы нарастающим итогом')
      .setOption('width', 640).setOption('height', 340).build());
  }

  const year = data.year || {};
  if (Array.isArray(year.months) && year.months.length) {
    const yStart = r;
    const rows = year.months.map(function (m) { return [String(m.name || ''), num(m.income), num(m.expense)]; });
    r = putTable_(sh, r, ['Месяц ' + (year.year || ''), 'Доходы', 'Расходы'], rows, [2, 3]);
    sh.insertChart(sh.newChart().setChartType(Charts.ChartType.COLUMN)
      .addRange(sh.getRange(yStart, 1, rows.length + 1, 3))
      .setPosition(41, 9, 0, 0).setOption('title', 'Год по месяцам')
      .setOption('width', 640).setOption('height', 340).build());
  }
  if (Array.isArray(year.top) && year.top.length) {
    r = putTable_(sh, r, ['Топ категорий года', 'Сумма'],
      year.top.map(function (t) { return [String(t.label || ''), num(t.amount)]; }), [2]);
  }
  if (Array.isArray(data.deposits) && data.deposits.length) {
    r = putTable_(sh, r, ['Вклад', 'Тип', 'Остаток', 'Ставка', 'Ожидается в месяц', 'Получено'],
      data.deposits.map(function (d) {
        return [String(d.label || ''), String(d.kind || ''), num(d.balance), String(d.rate || ''), num(d.monthly), num(d.received)];
      }), [3, 5, 6]);
  }
  if (Array.isArray(data.operations) && data.operations.length) {
    putTable_(sh, r, ['Дата', 'Тип', 'Категория', 'Комментарий', 'Кто', 'Счёт', 'Сумма'],
      data.operations.map(function (o) {
        return [String(o.date || ''), String(o.type || ''), String(o.category || ''), String(o.comment || ''),
          String(o.person || ''), String(o.account || ''), num(o.amount)];
      }), [7]);
  }
  sh.autoResizeColumns(1, 7);
  return json_({ ok: true, url: ss.getUrl() + '#gid=' + sh.getSheetId() });
}

function putTable_(sh, r, header, rows, moneyCols) {
  const w = header.length;
  sh.getRange(r, 1, 1, w).setValues([header]).setFontWeight('bold').setBackground('#1B7F79').setFontColor('#FFFFFF');
  if (rows.length) {
    sh.getRange(r + 1, 1, rows.length, w).setValues(rows);
    (moneyCols || []).forEach(function (c) { sh.getRange(r + 1, c, rows.length, 1).setNumberFormat('#,##0.00'); });
  }
  return r + 1 + rows.length + 1;
}

// ═════════════════════════ 5. БОТЫ: КАНАЛЫ ═════════════════════════
function personByName_(firstName) {
  const n = String(firstName || '').trim().toLowerCase();
  if (/даш|дарь|dasha|daria|darya/.test(n)) return PEOPLE.dasha;
  if (/антон|anton/.test(n)) return PEOPLE.anton;
  return null;
}
function personByTg_(id) {
  const sid = String(id || '').trim();
  if (!sid) return null;
  for (const k in PEOPLE) if (PEOPLE[k].tg && PEOPLE[k].tg === sid) return PEOPLE[k];
  return null; // строгая авторизация только по ID (незнакомому бот пришлёт его ID)
}
function personByVk_(id) {
  const sid = String(id || '').trim();
  if (!sid) return null;
  for (const k in PEOPLE) if (PEOPLE[k].vk && PEOPLE[k].vk === sid) return PEOPLE[k];
  return null; // строгая авторизация только по ID (незнакомому бот пришлёт его ID)
}
function partnerOf_(p) { return p.key === 'anton' ? PEOPLE.dasha : PEOPLE.anton; }
function isPerson_(p, name) {
  const n = String(name || '').trim().toLowerCase();
  if (!n) return false;
  return [p.sheetName].concat(p.aliases || []).some(function (a) { return a.toLowerCase() === n; });
}

function handleTelegramUpdate_(update) {
  try {
    if (update.callback_query) return handleTgCallback_(update.callback_query);
    const msg = update.message;
    if (!msg || !msg.chat || msg.chat.type !== 'private') return json_({ ok: true });
    const chatId = String(msg.chat.id);
    const who = personByTg_(chatId);
    if (!who) {
      handleStranger_('Telegram', chatId, msg.text, function (t) { sendTg_(chatId, t); });
      return json_({ ok: true });
    }
    const out = withLock_(25, function () {
      if (update.update_id && seenBefore_('tg_' + update.update_id)) return null;
      if (msg.text && /^очистить чат$/i.test(normalizeCommand_(msg.text))) {
        clearTgChat_(chatId, msg.message_id);
        return { text: '🧹 Чат очищен! Данные в таблице сохранены.', keyboard: true };
      }
      return msg.text ? respond_(who, String(msg.text).trim()) : { text: say_(who, 'media', VOICE[who.key].media, { nick: who.nick }) };
    });
    deliver_(out, function (t, o) { sendTg_(chatId, t, o); });
  } catch (err) {
    console.error(err);
  }
  return json_({ ok: true });
}

function handleTgCallback_(cb) {
  const who = personByTg_(cb.from && cb.from.id);
  const dataStr = String(cb.data || '');
  if (!who) {
    tgApi_('answerCallbackQuery', { callback_query_id: cb.id });
    return json_({ ok: true });
  }
  if (dataStr.indexOf('shop:') === 0) {
    const out = withLock_(20, function () { return handleShopAction_(who, dataStr.slice(5)); });
    tgApi_('answerCallbackQuery', { callback_query_id: cb.id, text: (out && out.toast) || '' });
    if (cb.message && out && out.text) {
      const payload = { chat_id: cb.message.chat.id, message_id: cb.message.message_id, text: clip_(out.text) };
      if (out.tgInline) payload.reply_markup = { inline_keyboard: out.tgInline };
      tgApi_('editMessageText', payload);
    }
    return json_({ ok: true });
  }
  if (dataStr.indexOf('undo:') !== 0) {
    tgApi_('answerCallbackQuery', { callback_query_id: cb.id });
    return json_({ ok: true });
  }
  const res = withLock_(20, function () { return deleteByRequestId_(openSpreadsheet_(), dataStr.slice(5)); });
  const first = cb.message ? String(cb.message.text || '').split('\n')[0] : '';
  tgApi_('answerCallbackQuery', { callback_query_id: cb.id, text: res.deleted ? 'Отменено' : 'Уже отменено' });
  if (cb.message) {
    tgApi_('editMessageText', {
      chat_id: cb.message.chat.id, message_id: cb.message.message_id,
      text: res.deleted ? '↩️ Отменено: ' + first : 'Эта запись уже удалена'
    });
  }
  return json_({ ok: true });
}

function handleVkUpdate_(data) {
  try {
    const secret = vkSecret_();
    if (secret && !constantTimeEqual_(String(data.secret || ''), secret)) return ContentService.createTextOutput('ok');
    const msg = data.object && (data.object.message || data.object);
    if (!msg || !msg.peer_id) return ContentService.createTextOutput('ok');
    const fromId = String(msg.from_id || msg.peer_id);
    const who = personByVk_(fromId);
    if (!who) {
      handleStranger_('VK', fromId, msg.text, function (t) { sendVk_(msg.peer_id, t); });
      return ContentService.createTextOutput('ok');
    }
    try {
      const peerKey = 'vkpeer_' + who.key + '_' + msg.peer_id;
      const peerCache = CacheService.getScriptCache();
      if (!peerCache.get(peerKey)) {
        PropertiesService.getScriptProperties().setProperty('LAST_VK_PEER_' + who.key, String(msg.peer_id));
        peerCache.put(peerKey, '1', 21600);
      }
    } catch (e) {}
    let shopAct = '';
    try {
      const pl = msg.payload ? JSON.parse(msg.payload) : null;
      if (pl && pl.shop) shopAct = String(pl.shop);
    } catch (e) {}
    let out = null;
    if (shopAct) {
      if (!(data.event_id && seenBefore_('vk_' + data.event_id))) out = handleShopAction_(who, shopAct);
    } else if (msg.text && /^очистить чат$/i.test(normalizeCommand_(msg.text))) {
      if (!(data.event_id && seenBefore_('vk_' + data.event_id))) {
        clearVkChat_(msg.peer_id);
        out = { text: '🧹 Чат очищен! Данные в таблице сохранены.' };
      }
    } else {
      out = withLock_(25, function () {
        if (data.event_id && seenBefore_('vk_' + data.event_id)) return null;
        return msg.text ? respond_(who, String(msg.text).trim()) : { text: say_(who, 'media', VOICE[who.key].media, { nick: who.nick }) };
      });
    }
    deliver_(out, function (t, o) {
      if (shopAct && o && o.vkInline && editVkShopMsg_(msg.peer_id, t, o.vkInline)) return;
      const cmid = sendVk_(msg.peer_id, t, o);
      if (cmid && o && o.vkInline) {
        try { CacheService.getScriptCache().put('vk_shop_cmid_' + msg.peer_id, String(cmid), 21600); } catch (e) {}
      }
    });
  } catch (err) {
    console.error(err);
  }
  return ContentService.createTextOutput('ok');
}

function deliver_(out, send) {
  if (!out) return;
  send(out.text, out);
  if (out.notify) notifyPerson_(out.notify.to, out.notify.text);
}

function handleStranger_(channel, id, text, reply) {
  reply('Привет! Я бот семейного бюджета, но тебя пока не знаю 🙈\nТвой ID: ' + id +
    '\nПередай его владельцу, и он добавит тебя в список.');
  const cache = CacheService.getScriptCache();
  if (!cache.get('stranger_' + id)) {
    cache.put('stranger_' + id, '1', 3600);
    notifyPerson_(PEOPLE.anton, '🔔 Незнакомый пользователь пишет боту (' + channel + ', ID ' + id + '): «' + String(text || '').slice(0, 80) + '»');
  }
}

function notifyPerson_(p, text) {
  try {
    if (p.tg && isConfigured_(tgToken_())) {
      sendTg_(p.tg, text);
    } else if (isConfigured_(vkToken_())) {
      const vkPeer = p.vk || PropertiesService.getScriptProperties().getProperty('LAST_VK_PEER_' + p.key);
      if (vkPeer) sendVk_(vkPeer, text);
    }
  } catch (err) { console.error(err); }
}

function clearTgChat_(chatId, lastMsgId) {
  if (!isConfigured_(tgToken_()) || !lastMsgId) return;
  const from = Math.max(1, Number(lastMsgId) - 99);
  const ids = [];
  for (let id = Number(lastMsgId); id >= from; id--) ids.push(id);
  // deleteMessages (Bot API 7.0+) удаляет до 100 сообщений одним запросом
  tgApi_('deleteMessages', { chat_id: chatId, message_ids: ids });
}

function clearVkChat_(peerId) {
  const token = vkToken_();
  if (!isConfigured_(token)) return;
  try {
    const cache = CacheService.getScriptCache();
    // Получаем последние 200 сообщений диалога и удаляем все сообщения бота (delete_for_all: 1)
    const histResp = UrlFetchApp.fetch('https://api.vk.com/method/messages.getHistory', {
      method: 'post',
      payload: { peer_id: String(peerId), count: '200', access_token: token, v: '5.199' },
      muteHttpExceptions: true
    });
    const hj = JSON.parse(histResp.getContentText() || '{}');
    const items = (hj.response && hj.response.items) || [];
    const botCmids = [];
    for (let i = 0; i < items.length; i++) {
      if (items[i] && Number(items[i].from_id) < 0 && items[i].conversation_message_id) {
        botCmids.push(items[i].conversation_message_id);
      }
    }
    if (botCmids.length > 0) {
      UrlFetchApp.fetch('https://api.vk.com/method/messages.delete', {
        method: 'post',
        payload: {
          peer_id: String(peerId),
          cmids: botCmids.slice(0, 100).join(','),
          delete_for_all: '1',
          access_token: token,
          v: '5.199'
        },
        muteHttpExceptions: true
      });
    }
    cache.remove('vk_bot_cmids_' + peerId);
    cache.remove('vk_shop_cmid_' + peerId);
    UrlFetchApp.fetch('https://api.vk.com/method/messages.deleteConversation', {
      method: 'post',
      payload: { peer_id: String(peerId), access_token: token, v: '5.199' },
      muteHttpExceptions: true
    });
  } catch (e) { console.error(e); }
}

function trackVkBotCmid_(peerId, cmid) {
  if (!cmid) return;
  try {
    const cache = CacheService.getScriptCache();
    const key = 'vk_bot_cmids_' + peerId;
    const raw = cache.get(key);
    const arr = raw ? JSON.parse(raw) : [];
    arr.push(Number(cmid));
    while (arr.length > 35) arr.shift();
    cache.put(key, JSON.stringify(arr), 21600);
  } catch (e) {}
}

function editVkShopMsg_(peerId, text, vkInline) {
  const token = vkToken_();
  if (!isConfigured_(token)) return false;
  try {
    const cmid = CacheService.getScriptCache().get('vk_shop_cmid_' + peerId);
    if (!cmid) return false;
    const resp = UrlFetchApp.fetch('https://api.vk.com/method/messages.edit', {
      method: 'post',
      payload: {
        peer_id: String(peerId),
        conversation_message_id: String(cmid),
        message: clip_(text),
        keyboard: JSON.stringify({ inline: true, buttons: vkInline }),
        access_token: token,
        v: '5.199'
      },
      muteHttpExceptions: true
    });
    const j = JSON.parse(resp.getContentText() || '{}');
    return j && j.response === 1;
  } catch (e) { return false; }
}

function isConfigured_(t) { return !!t && String(t).indexOf('ВСТАВЬТЕ') !== 0; }

function tgApi_(method, payload) {
  const token = tgToken_();
  if (!isConfigured_(token)) return;
  try {
    UrlFetchApp.fetch('https://api.telegram.org/bot' + token + '/' + method, {
      method: 'post', contentType: 'application/json', payload: JSON.stringify(payload), muteHttpExceptions: true
    });
  } catch (err) { console.error(err); }
}

function sendTg_(chatId, text, opts) {
  const payload = { chat_id: chatId, text: clip_(text) };
  if (opts && opts.tgInline) {
    payload.reply_markup = { inline_keyboard: opts.tgInline };
  } else if (opts && opts.undoId) {
    payload.reply_markup = { inline_keyboard: [[{ text: '↩️ Отменить', callback_data: 'undo:' + opts.undoId }]] };
  } else if (opts && opts.keyboard) {
    payload.reply_markup = {
      keyboard: [
        [{ text: '🛒 Список покупок' }, { text: '🧹 Очистить чат' }],
        [{ text: '📊 Сегодня' }, { text: '📅 Месяц' }],
        [{ text: '↩️ Отмена' }, { text: '❓ Помощь' }]
      ],
      resize_keyboard: true, is_persistent: true
    };
  }
  tgApi_('sendMessage', payload);
}

function sendVk_(peerId, text, opts) {
  const token = vkToken_();
  if (!isConfigured_(token)) return;
  const btn = function (label, color, pl) {
    return { action: { type: 'text', label: label.slice(0, 40), payload: JSON.stringify(pl || {}) }, color: color };
  };
  let keyboard;
  if (opts && opts.vkInline) {
    keyboard = JSON.stringify({ inline: true, buttons: opts.vkInline });
  } else {
    keyboard = JSON.stringify({
      one_time: false,
      buttons: [
        [btn('🛒 Список покупок', 'positive'), btn('🧹 Очистить чат', 'negative')],
        [btn('📊 Сегодня', 'primary'), btn('📅 Месяц', 'primary')],
        [btn('↩️ Отмена', 'secondary'), btn('❓ Помощь', 'secondary')]
      ]
    });
  }
  try {
    const basePayload = {
      peer_ids: String(peerId),
      random_id: String(Math.floor(Math.random() * 1e9)),
      message: clip_(text),
      access_token: token,
      v: '5.199'
    };
    const resp = UrlFetchApp.fetch('https://api.vk.com/method/messages.send', {
      method: 'post',
      payload: Object.assign({}, basePayload, { keyboard: keyboard }),
      muteHttpExceptions: true
    });
    const j = JSON.parse(resp.getContentText() || '{}');
    if (j.error) {
      console.error('VK sendVk_ error:', resp.getContentText());
      if (j.error.error_code === 911 || j.error.error_code === 912) {
        UrlFetchApp.fetch('https://api.vk.com/method/messages.send', {
          method: 'post',
          payload: basePayload,
          muteHttpExceptions: true
        });
      }
      return 0;
    }
    const cmid = (j.response && j.response[0] && j.response[0].conversation_message_id) || 0;
    if (cmid) trackVkBotCmid_(peerId, cmid);
    return cmid;
  } catch (err) { console.error(err); return 0; }
}

/** Запустить один раз из редактора. */
function setTelegramWebhook() {
  const token = tgToken_();
  if (!isConfigured_(token)) throw new Error('TELEGRAM_BOT_TOKEN не задан');
  const url = ScriptApp.getService().getUrl();
  const res = UrlFetchApp.fetch('https://api.telegram.org/bot' + token + '/setWebhook?url=' + encodeURIComponent(url) +
    '&allowed_updates=' + encodeURIComponent('["message","callback_query"]'));
  Logger.log(res.getContentText());
}

/** Запустить один раз: меню команд в Telegram. */
function setTelegramCommands() {
  tgApi_('setMyCommands', {
    commands: [
      { command: 'today', description: 'Траты за сегодня' },
      { command: 'week', description: 'Итоги за 7 дней' },
      { command: 'month', description: 'Сводка за месяц' },
      { command: 'undo', description: 'Отменить последнюю запись' },
      { command: 'help', description: 'Подсказка' }
    ]
  });
}

// ═════════════════════════ 6. БОТЫ: ОБРАБОТКА СООБЩЕНИЙ ═════════════════════════
function respond_(who, rawText) {
  const ss = openSpreadsheet_();
  const tz = ss.getSpreadsheetTimeZone();
  const now = new Date();
  const ctx = { who: who, ss: ss, tz: tz, today: Utilities.formatDate(now, tz, 'yyyy-MM-dd'), hour: Number(Utilities.formatDate(now, tz, 'H')) };
  const cmd = normalizeCommand_(rawText);

  if (/^(start|help|помощь|справка|что умеешь|команды)$/.test(cmd)) return { text: helpText_(ctx), keyboard: true };
  if (/^(today|сегодня|за сегодня)$/.test(cmd)) return { text: todayText_(ctx) };
  if (/^(week|неделя|за неделю)$/.test(cmd)) return { text: weekText_(ctx) };
  if (/^(month|месяц|сводка|итоги|за месяц)$/.test(cmd)) return { text: monthText_(ctx) };
  if (/^(undo|отмена|отменить|удалить|удали|откат)$/.test(cmd)) return { text: undoLast_(ctx) };
  if (/^(список|список покупок|создать список|создать список покупок|список продуктов|покупки)$/.test(cmd)) return shopMenuOut_(0);
  if (/^(каталог|продукты|отделы|категории продуктов)$/.test(cmd)) return shopMenuOut_(0);
  if (/^каталог\s+\d+$/.test(cmd)) return { text: shoppingCategoryByNum_(Number(cmd.split(' ')[1])) };
  if (/^(очистить список|сбросить список|сбросить корзину|очистить корзину)$/.test(cmd)) return { text: shoppingClear_() };
  if (/^(отправить список|отправить антону|отправь список|отправь антону)$/.test(cmd)) return { text: shoppingSend_(ctx) };
  if (/^(купить|дописать|\+список)\s+/i.test(rawText.trim())) return { text: shoppingAdd_(rawText) };
  if (/^(убрать|-список)\s+/i.test(rawText.trim())) return { text: shoppingRemove_(rawText) };
  const catHit = findCatalogCategory_(cmd);
  if (catHit) return { text: shoppingCategoryByNum_(catHit.num) };

  if (/^(нет|не надо|не нужно|пропустить|без чека)$/.test(cmd)) {
    const cancelled = cancelReceipt_(ctx);
    if (cancelled) return { text: cancelled };
  }
  // Если после «Всё купил» пришла просто сумма чека (например, 3450), это покупки по списку.
  // Проверка стоит ДО parseQuick_, иначе голое число станет «Прочими расходами».
  const receiptSum = checkReceiptReply_(ctx, rawText);
  if (receiptSum) return receiptSum;

  const parsed = parseQuick_(rawText);
  if (parsed) return saveAndReply_(ctx, parsed);

  const talk = smallTalk_(ctx, cmd);
  if (talk) return { text: talk };
  return { text: say_(who, 'unknown', VOICE[who.key].unknown, { nick: who.nick }) };
}

function normalizeCommand_(text) {
  return String(text || '').toLowerCase().replace(/ё/g, 'е').replace(/@\w+/g, ' ')
    .replace(/[^a-zа-я0-9 ]+/g, ' ').replace(/\s+/g, ' ').trim();
}

// ═════════════════════════ 6.1 СПИСОК ПРОДУКТОВ (ПЕРСОНАЛЬНЫЙ КАТАЛОГ) ═════════════════════════
const PRODUCT_CATALOG = [
  { num: 1, icon: '🥛', name: 'Молочные продукты и яйца', keys: ['молочка', 'молочные', 'молоко и яйца'], items: [
    'Молоко', 'Сливки', 'Творог', 'Творожки', 'Йогурты', 'Кефир', 'Ряженка',
    'Сыр', 'Сыр творожный', 'Молоко сгущенное', 'Пудинг', 'Яйца куриные'
  ]},
  { num: 2, icon: '🥩', name: 'Мясо, птица и колбасы', keys: ['мясо', 'птица', 'колбасы', 'колбаса'], items: [
    'Куриное филе', 'Говядина', 'Стейк из говядины', 'Свинина', 'Ветчина',
    'Колбаса вареная', 'Колбаса сырокопченая', 'Колбаски', 'Куриный рулет',
    'Куриное карпаччо', 'Мясное ассорти'
  ]},
  { num: 3, icon: '🐟', name: 'Рыба и морепродукты', keys: ['рыба', 'морепродукты'], items: [
    'Форель', 'Паштет из лосося', 'Крабовые палочки'
  ]},
  { num: 4, icon: '🥬', name: 'Овощи, фрукты, зелень', keys: ['овощи', 'фрукты', 'зелень'], items: [
    'Картофель', 'Огурцы', 'Томаты', 'Лук репчатый', 'Морковь',
    'Бананы', 'Яблоки', 'Виноград', 'Авокадо', 'Розмарин свежий'
  ]},
  { num: 5, icon: '🌾', name: 'Бакалея, крупы и макароны', keys: ['бакалея', 'крупы', 'макароны'], items: [
    'Рис', 'Гречка', 'Хлопья овсяные', 'Макароны', 'Мука пшеничная',
    'Сахар', 'Соль', 'Масло подсолнечное', 'Кукуруза консервированная', 'Сухари панировочные'
  ]},
  { num: 6, icon: '🥫', name: 'Соусы, приправы и специи', keys: ['соусы', 'приправы', 'специи'], items: [
    'Кетчуп', 'Паста томатная', 'Мякоть томатов', 'Соусы (майонез, соевый и др.)',
    'Приправа для курицы', 'Чеснок сушеный', 'Лук сушеный', 'Сок лимона (концентрат)'
  ]},
  { num: 7, icon: '🥖', name: 'Хлеб и выпечка', keys: ['хлеб', 'выпечка'], items: [
    'Хлеб', 'Хлебцы', 'Батон нарезной', 'Багет', 'Булочка французская',
    'Тесто дрожжевое', 'Тарталетки', 'Торт бисквитный', 'Баранки', 'Крекер'
  ]},
  { num: 8, icon: '🍫', name: 'Снеки и сладости', keys: ['снеки', 'сладости', 'сладкое'], items: [
    'Чипсы', 'Кукурузные палочки', 'Жевательная резинка', 'Жевательные конфеты',
    'Шоколад', 'Шоколадные батончики', 'Печенье', 'Пряники',
    'Кексы / Слойки', 'Семечки', 'Смесь орехов и сухофруктов'
  ]},
  { num: 9, icon: '🥤', name: 'Напитки', keys: ['напитки'], items: [
    'Газированные напитки', 'Сок', 'Чай черный', 'Детские безалкогольные напитки'
  ]},
  { num: 10, icon: '🥗', name: 'Готовая еда', keys: ['готовая еда', 'готовое'], items: [
    'Салат', 'Шоти-пури (лепешка)', 'Супы быстрого приготовления',
    'Лапша быстрого приготовления', 'Брускетта'
  ]},
  { num: 11, icon: '🐱', name: 'Зоотовары', keys: ['зоотовары', 'зоо', 'кошка', 'коту'], items: [
    'Корм для кошек', 'Лакомство для кошек'
  ]},
  { num: 12, icon: '🧻', name: 'Бытовая химия и гигиена', keys: ['бытовое', 'химия', 'гигиена', 'бытовая химия'], items: [
    'Туалетная бумага', 'Бумажные полотенца', 'Пакеты-майки (фасовочные)',
    'Средство для чистки сантехники', 'Прокладки женские', 'Детские пеленки',
    'Вкладыши для груди', 'Вилки одноразовые'
  ]}
];

function getShoppingList_() {
  try {
    const cache = CacheService.getScriptCache();
    let raw = cache.get('SHOPPING_LIST');
    if (raw === null) {
      raw = PropertiesService.getScriptProperties().getProperty('SHOPPING_LIST') || '[]';
      cache.put('SHOPPING_LIST', raw, 21600);
    }
    const arr = raw ? JSON.parse(raw) : [];
    return Array.isArray(arr) ? arr : [];
  } catch (e) { return []; }
}

function saveShoppingList_(list) {
  const raw = JSON.stringify(list);
  try { CacheService.getScriptCache().put('SHOPPING_LIST', raw, 21600); } catch (e) {}
  PropertiesService.getScriptProperties().setProperty('SHOPPING_LIST', raw);
}

function findCatalogCategory_(cmd) {
  for (let i = 0; i < PRODUCT_CATALOG.length; i++) {
    const c = PRODUCT_CATALOG[i];
    if (c.keys.indexOf(cmd) >= 0) return c;
  }
  return null;
}

function detectItemCategory_(itemName) {
  const base = String(itemName || '').split(' — ')[0].trim().toLowerCase();
  for (let i = 0; i < PRODUCT_CATALOG.length; i++) {
    const c = PRODUCT_CATALOG[i];
    for (let j = 0; j < c.items.length; j++) {
      if (c.items[j].toLowerCase() === base) return c.icon + ' ' + c.name;
    }
  }
  for (let i = 0; i < PRODUCT_CATALOG.length; i++) {
    const c = PRODUCT_CATALOG[i];
    for (let j = 0; j < c.items.length; j++) {
      const ci = c.items[j].toLowerCase();
      if (ci.indexOf(base) >= 0 || base.indexOf(ci) >= 0) return c.icon + ' ' + c.name;
    }
  }
  return '📝 Дополнительно';
}

function resolveCatalogCode_(token) {
  const m = String(token || '').trim().match(/^(\d{1,2})\.(\d{1,2})$/);
  if (!m) return null;
  const cat = PRODUCT_CATALOG[Number(m[1]) - 1];
  if (!cat) return null;
  const item = cat.items[Number(m[2]) - 1];
  return item || null;
}

function shoppingCatalog_() {
  const lines = ['🗂 Ваши обычные покупки по отделам:', ''];
  for (let i = 0; i < PRODUCT_CATALOG.length; i++) {
    const c = PRODUCT_CATALOG[i];
    lines.push(c.num + '. ' + c.icon + ' ' + c.name + ' (' + c.items.length + ')');
  }
  lines.push('');
  lines.push('Откройте отдел: «каталог 1» или просто «молочка», «мясо», «овощи»');
  lines.push('Добавить в список: «купить 1.1, 1.8, 4.6, салфетки»');
  return lines.join('\n');
}

function shoppingCategoryByNum_(num) {
  const c = PRODUCT_CATALOG[num - 1];
  if (!c) return 'Отдела №' + num + ' нет. Напишите «каталог» чтобы увидеть все 12 отделов.';
  const lines = [c.icon + ' ' + c.name + ':', ''];
  for (let i = 0; i < c.items.length; i++) {
    lines.push(c.num + '.' + (i + 1) + ' — ' + c.items[i]);
  }
  lines.push('');
  lines.push('➕ Добавить: «купить ' + c.num + '.1, ' + c.num + '.2» или словами');
  return lines.join('\n');
}

function catRank_(label) {
  for (let i = 0; i < PRODUCT_CATALOG.length; i++) {
    if (label === PRODUCT_CATALOG[i].icon + ' ' + PRODUCT_CATALOG[i].name) return i;
  }
  return 99; // «Дополнительно» — в конце
}

function sortedByCategory_(list) {
  return list.map(function (x, i) { return { x: x, i: i, r: catRank_(detectItemCategory_(x)) }; })
    .sort(function (a, b) { return a.r - b.r || a.i - b.i; })
    .map(function (o) { return o.x; });
}

/** Устойчивый короткий ключ позиции: кнопки не «съезжают», если список изменили после отправки. */
function itemKey_(s) {
  const t = String(s || '').toLowerCase();
  let h = 5381;
  for (let i = 0; i < t.length; i++) h = ((h * 33) ^ t.charCodeAt(i)) >>> 0;
  return h.toString(36);
}

function formatGroupedList_(list, header, forSend) {
  if (!list.length) {
    return '🛒 Список покупок пока пуст.\nНапишите «каталог» чтобы выбрать из обычных покупок, или сразу «купить молоко, хлеб».';
  }
  const groups = {};
  const order = [];
  sortedByCategory_(list).forEach(function (item) {
    const cat = detectItemCategory_(item);
    if (!groups[cat]) { groups[cat] = []; order.push(cat); }
    groups[cat].push(item);
  });
  const lines = [header || '🛒 Список покупок:'];
  order.forEach(function (cat) {
    lines.push('');
    lines.push(cat + ':');
    groups[cat].forEach(function (it) { lines.push('☐ ' + it); });
  });
  if (!forSend) {
    lines.push('');
    lines.push('➕ Дописать: «купить молоко 2 л, 1.1» · ➖ «убрать молоко»');
    lines.push('📨 Отправить: «отправить антону» · 🗂 «каталог»');
  }
  return lines.join('\n');
}

function shoppingShow_() {
  return formatGroupedList_(getShoppingList_(), '🛒 Текущий список покупок:', false);
}

/** «молоко 2 л» → {name:'молоко', qty:'2 л'} */
function splitQty_(part) {
  const m = String(part).trim().match(/^(.*?)\s*[—–-]?\s*(\d+(?:[.,]\d+)?\s*(?:кг|гр|г|мл|л|шт|уп|упак\S*|пач\S*|бут\S*|пак\S*|банк\S*))$/i);
  if (m && m[1].trim()) return { name: m[1].trim(), qty: m[2].replace(/\s+/g, ' ').trim() };
  return { name: String(part).trim(), qty: '' };
}

function shoppingAdd_(rawText) {
  let body = rawText.trim().replace(/^(купить|дописать|\+список)\s+/i, '');
  body = body.replace(/(\d),(\d+)(?=\s*(?:кг|гр|г|мл|л)(?![а-яa-z]))/gi, '$1.$2'); // «1,5 л» не разрезаем запятой
  const parts = body.split(/[,;\n]+/).map(function (x) { return x.trim(); }).filter(Boolean);
  if (!parts.length) return 'Напишите, что добавить, например: «купить 1.1, 4.6, кофе» или «купить молоко 2 л»';
  const list = getShoppingList_();
  for (let i = 0; i < parts.length; i++) {
    const code = resolveCatalogCode_(parts[i]);
    let name, qty = '';
    if (code) {
      name = code;
    } else {
      const q = splitQty_(parts[i]);
      name = q.name.charAt(0).toUpperCase() + q.name.slice(1);
      qty = q.qty;
    }
    if (!name) continue;
    const entry = qty ? name + ' — ' + qty : name;
    const pos = findItemInList_(list, name);
    if (pos < 0) list.push(entry);
    else if (qty) list[pos] = entry; // та же позиция с новым количеством: обновляем, а не дублируем
  }
  saveShoppingList_(list);
  return formatGroupedList_(list, '✅ Добавил в список:', false);
}

function shoppingRemove_(rawText) {
  const arg = rawText.trim().replace(/^(убрать|-список)\s+/i, '').trim();
  const list = getShoppingList_();
  if (!list.length) return 'Список и так пуст.';
  const resolved = resolveCatalogCode_(arg);
  const q = (resolved || arg).toLowerCase();
  for (let i = list.length - 1; i >= 0; i--) {
    if (list[i].toLowerCase().indexOf(q) >= 0) list.splice(i, 1);
  }
  saveShoppingList_(list);
  return formatGroupedList_(list, '🗑 Обновил список:', false);
}

function shoppingClear_() {
  saveShoppingList_([]);
  return '🧹 Список покупок очищен.';
}

function shoppingSend_(ctx) {
  const list = getShoppingList_();
  if (!list.length) return 'Список пуст — сначала выберите продукты кнопками или напишите «купить ...».';
  saveBoughtKeys_([]);
  const props = PropertiesService.getScriptProperties();
  props.setProperty('SHOPPING_SENDER_KEY', ctx.who.key);
  const out = buildAntonChecklistOut_(list, [], ctx.who.nick, 0);
  const antonVk = (PEOPLE.anton && PEOPLE.anton.vk) || props.getProperty('LAST_VK_PEER_anton');
  if (antonVk && isConfigured_(vkToken_())) {
    sendVk_(antonVk, out.text, { vkInline: out.vkInline });
    return '📨 Готово! Интерактивный чек-лист по отделам (' + list.length + ' поз.) отправлен Антону в VK.';
  }
  const antonTg = PEOPLE.anton && PEOPLE.anton.tg;
  if (antonTg && isConfigured_(tgToken_())) {
    sendTg_(antonTg, out.text, { tgInline: out.tgInline });
    return '📨 Список отправлен Антону в Telegram (чтобы приходило в VK — Антону достаточно 1 раз написать боту в VK).';
  }
  return 'Не удалось отправить: Антону нужно 1 раз написать боту в VK (или указать PEOPLE.anton.vk).';
}

function getBoughtKeys_() {
  try {
    const raw = PropertiesService.getScriptProperties().getProperty('SHOPPING_BOUGHT');
    const arr = raw ? JSON.parse(raw) : [];
    return Array.isArray(arr) ? arr.filter(function (k) { return typeof k === 'string'; }) : [];
  } catch (e) { return []; }
}

function saveBoughtKeys_(arr) {
  PropertiesService.getScriptProperties().setProperty('SHOPPING_BOUGHT', JSON.stringify(arr));
}

function buildAntonChecklistOut_(list, bought, fromNick, page) {
  const sorted = sortedByCategory_(list);
  const isDone = function (x) { return bought.indexOf(itemKey_(x)) >= 0; };
  const doneCount = sorted.filter(isDone).length;
  const header = '🛒 Список покупок' + (fromNick ? ' (от ' + fromNick + ')' : '') + ' — отмечай купленное:';
  const lines = [header];
  const groups = {};
  const order = [];
  sorted.forEach(function (x) {
    const cat = detectItemCategory_(x);
    if (!groups[cat]) { groups[cat] = []; order.push(cat); }
    groups[cat].push(x);
  });
  order.forEach(function (cat) {
    lines.push('');
    lines.push(cat + ':');
    groups[cat].forEach(function (x) { lines.push((isDone(x) ? '✅ ' : '☐ ') + x); });
  });
  const tgRows = [];
  for (let i = 0; i < sorted.length; i += 2) {
    const row = [];
    for (let j = i; j < Math.min(sorted.length, i + 2); j++) {
      row.push(tgBtn_((isDone(sorted[j]) ? '✅ ' : '☐ ') + sorted[j], 'buy:' + itemKey_(sorted[j]) + ':0'));
    }
    tgRows.push(row);
  }
  tgRows.push([tgBtn_('✅ Всё купил (' + doneCount + '/' + sorted.length + ')', 'done')]);

  // VK inline: максимум 10 кнопок (6 товаров на страницу + навигация + «Всё купил»)
  const perPage = 6;
  const maxPage = Math.max(0, Math.ceil(sorted.length / perPage) - 1);
  const p = Math.min(Math.max(0, page || 0), maxPage);
  const start = p * perPage;
  const end = Math.min(sorted.length, start + perPage);
  const vkRows = [];
  for (let i = start; i < end; i += 2) {
    const row = [];
    for (let j = i; j < Math.min(end, i + 2); j++) {
      const done = isDone(sorted[j]);
      row.push(vkBtn_((done ? '✅ ' : '☐ ') + sorted[j], done ? 'positive' : 'secondary', 'buy:' + itemKey_(sorted[j]) + ':' + p));
    }
    vkRows.push(row);
  }
  const footer = [vkBtn_('✅ Всё купил (' + doneCount + '/' + sorted.length + ')', 'positive', 'done')];
  if (p < maxPage) footer.push(vkBtn_('Ещё ➡️', 'primary', 'bpage:' + (p + 1)));
  else if (p > 0) footer.push(vkBtn_('⬅️ Назад', 'primary', 'bpage:' + (p - 1)));
  vkRows.push(footer);

  return { text: lines.join('\n'), tgInline: tgRows, vkInline: vkRows };
}

const RECEIPT_REMIND_AFTER_MIN = 30;

/** Разовый таймер: если чек не прислали, бот напомнит один раз. Нужны права на триггеры (см. инструкцию). */
function scheduleReceiptReminder_(minutes) {
  try {
    ScriptApp.newTrigger('receiptReminderTick_').timeBased().after(minutes * 60 * 1000).create();
  } catch (err) { console.error('Напоминание о чеке не запланировано: ' + err); }
}

function receiptReminderTick_() {
  try {
    withLock_(20, function () {
      const props = PropertiesService.getScriptProperties();
      const all = props.getProperties();
      let pending = false;
      Object.keys(all).forEach(function (k) {
        if (k.indexOf('AWAIT_RECEIPT_') !== 0) return;
        let info;
        try { info = JSON.parse(all[k]); } catch (e) { props.deleteProperty(k); return; }
        if (!info || info.reminded) return;
        if ((Date.now() - (info.ts || 0)) / 60000 >= RECEIPT_REMIND_AFTER_MIN - 2) {
          const person = PEOPLE[k.slice('AWAIT_RECEIPT_'.length)];
          if (person) notifyPerson_(person, '💳 ' + person.nick + ', напомню про чек: пришли сумму покупок по списку (например 3450) или напиши «нет».');
          info.reminded = true;
          props.setProperty(k, JSON.stringify(info));
        } else {
          pending = true;
        }
      });
      ScriptApp.getProjectTriggers().forEach(function (t) {
        if (t.getHandlerFunction() === 'receiptReminderTick_') ScriptApp.deleteTrigger(t);
      });
      if (pending) scheduleReceiptReminder_(5);
    });
  } catch (err) { console.error(err); }
}

function cancelReceipt_(ctx) {
  const props = PropertiesService.getScriptProperties();
  const k = 'AWAIT_RECEIPT_' + ctx.who.key;
  if (!props.getProperty(k)) return null;
  props.deleteProperty(k);
  return ctx.who.key === 'dasha' ? 'Хорошо, чек не записываю 🙂' : 'Ок, чек не записываю.';
}

function checkReceiptReply_(ctx, rawText) {
  const m = String(rawText || '').trim().match(/^(\d+(?:[.,]\d{1,2})?)\s*(?:₽|р|руб\.?)?$/i);
  if (!m) return null;
  const props = PropertiesService.getScriptProperties();
  const raw = props.getProperty('AWAIT_RECEIPT_' + ctx.who.key);
  if (!raw) return null;
  try {
    const info = JSON.parse(raw);
    if (!info || Date.now() - (info.ts || 0) > 3 * 3600000) {
      props.deleteProperty('AWAIT_RECEIPT_' + ctx.who.key);
      return null;
    }
    const amount = Number(m[1].replace(',', '.'));
    if (!Number.isFinite(amount) || amount <= 0) return null;
    props.deleteProperty('AWAIT_RECEIPT_' + ctx.who.key);
    return saveAndReply_(ctx, {
      type: 'Расход', amount: amount, category: 'Продукты', group: 'food',
      comment: info.comment || 'Покупки по списку', account: DEFAULT_ACCOUNT, dayOffset: 0
    });
  } catch (e) { return null; }
}

// ── Интерактивные кнопки выбора продуктов (VK inline + Telegram inline) ──
function vkBtn_(label, color, shopAct) {
  return { action: { type: 'text', label: String(label).slice(0, 40), payload: JSON.stringify({ shop: shopAct }) }, color: color };
}
function tgBtn_(label, shopAct) {
  return { text: String(label).slice(0, 40), callback_data: 'shop:' + shopAct };
}

function shopMenuOut_(page) {
  const p = page ? 1 : 0; // 0 = отделы 1..6, 1 = отделы 7..12 (чтобы влезало в лимит 10 кнопок VK inline)
  const slice = PRODUCT_CATALOG.slice(p * 6, p * 6 + 6);
  const list = getShoppingList_();
  const vkRows = [];
  const tgRows = [];
  for (let i = 0; i < slice.length; i += 2) {
    const a = slice[i], b = slice[i + 1];
    const vRow = [vkBtn_(a.icon + ' ' + a.name.split(',')[0], 'primary', 'cat:' + a.num + ':0')];
    const tRow = [tgBtn_(a.icon + ' ' + a.name.split(',')[0], 'cat:' + a.num + ':0')];
    if (b) {
      vRow.push(vkBtn_(b.icon + ' ' + b.name.split(',')[0], 'primary', 'cat:' + b.num + ':0'));
      tRow.push(tgBtn_(b.icon + ' ' + b.name.split(',')[0], 'cat:' + b.num + ':0'));
    }
    vkRows.push(vRow);
    tgRows.push(tRow);
  }
  const navLabel = p === 0 ? 'Ещё отделы ➡️' : '⬅️ Первые отделы';
  vkRows.push([vkBtn_(navLabel, 'secondary', 'menu:' + (1 - p)), vkBtn_('⭐ Базовый набор', 'primary', 'basic')]);
  tgRows.push([tgBtn_(navLabel, 'menu:' + (1 - p)), tgBtn_('⭐ Базовый набор', 'basic')]);
  vkRows.push([vkBtn_('📋 Список (' + list.length + ')', 'secondary', 'show'), vkBtn_('🗑 Сброс', 'negative', 'clear')]);
  tgRows.push([tgBtn_('📋 Список (' + list.length + ')', 'show'), tgBtn_('🗑 Сброс', 'clear')]);
  if (list.length > 0) {
    // Заменяем кнопку «Базовый набор» на «Отправить Антону» когда корзина не пуста, чтобы остаться в лимите 10 кнопок VK
    vkRows[vkRows.length - 2][1] = vkBtn_('📨 Отправить Антону', 'positive', 'send');
    tgRows[tgRows.length - 2][1] = tgBtn_('📨 Отправить Антону', 'send');
  }
  const text = '🛒 Выберите отдел (сейчас в списке: ' + list.length + ' поз.)\nИли допишите своё текстом: «купить салфетки, кофе»';
  return { text: text, vkInline: vkRows, tgInline: tgRows };
}

function shopCategoryOut_(catNum, page) {
  const c = PRODUCT_CATALOG[catNum - 1];
  if (!c) return shopMenuOut_(0);
  const perPage = 6;
  const maxPage = Math.max(0, Math.ceil(c.items.length / perPage) - 1);
  const p = Math.min(Math.max(0, page || 0), maxPage);
  const list = getShoppingList_();
  const vkRows = [];
  const tgRows = [];
  const start = p * perPage;
  const end = Math.min(c.items.length, start + perPage);
  for (let i = start; i < end; i += 2) {
    const vRow = [], tRow = [];
    for (let j = i; j < Math.min(end, i + 2); j++) {
      const name = c.items[j];
      const on = findItemInList_(list, name) >= 0;
      const lbl = (on ? '✅ ' : '☐ ') + name;
      const act = 'tog:' + catNum + ':' + j + ':' + p;
      vRow.push(vkBtn_(lbl, on ? 'positive' : 'secondary', act));
      tRow.push(tgBtn_(lbl, act));
    }
    vkRows.push(vRow);
    tgRows.push(tRow);
  }
  const navV = [vkBtn_('⬅️ Отделы', 'secondary', 'menu:' + (catNum > 6 ? 1 : 0))];
  const navT = [tgBtn_('⬅️ Отделы', 'menu:' + (catNum > 6 ? 1 : 0))];
  if (p < maxPage) {
    navV.push(vkBtn_('Ещё ➡️', 'primary', 'cat:' + catNum + ':' + (p + 1)));
    navT.push(tgBtn_('Ещё ➡️', 'cat:' + catNum + ':' + (p + 1)));
  } else if (p > 0) {
    navV.push(vkBtn_('⬅️ Назад', 'primary', 'cat:' + catNum + ':' + (p - 1)));
    navT.push(tgBtn_('⬅️ Назад', 'cat:' + catNum + ':' + (p - 1)));
  }
  vkRows.push(navV);
  tgRows.push(navT);
  vkRows.push([vkBtn_('📋 Список (' + list.length + ')', 'secondary', 'show'), vkBtn_('📨 Антону', 'positive', 'send')]);
  tgRows.push([tgBtn_('📋 Список (' + list.length + ')', 'show'), tgBtn_('📨 Антону', 'send')]);
  return { text: c.icon + ' ' + c.name + ' — нажимайте на нужные продукты (в списке: ' + list.length + '):', vkInline: vkRows, tgInline: tgRows };
}

function findItemInList_(list, baseName) {
  const low = String(baseName || '').toLowerCase();
  for (let i = 0; i < list.length; i++) {
    const entry = String(list[i] || '').toLowerCase();
    if (entry === low || entry.indexOf(low + ' — ') === 0) return i;
  }
  return -1;
}

const UNIT_WEIGHT = ['0.5 кг', '1 кг', '2 кг', '300 г', '500 г', '1 шт'];
const UNIT_RULES = [
  { re: kwRegex_(['сгущен', 'паштет', 'консервир', 'паста томатная', 'мякоть']), presets: ['1 шт', '2 шт', '3 шт', '4 шт', '1 банка', '2 банки'] },
  { re: kwRegex_(['яйца']), presets: ['10 шт', '20 шт', '30 шт', '6 шт', '1 уп', '2 уп'] },
  { re: kwRegex_(['молоко', 'сливки', 'кефир', 'ряженка', 'сок', 'газированные', 'напитки', 'масло подсолнечное', 'лимона']), presets: ['0.5 л', '1 л', '1.5 л', '2 л', '1 шт', '2 шт'] },
  { re: kwRegex_(['хлеб', 'батон', 'багет', 'булочка', 'тесто', 'торт', 'баранки', 'крекер', 'хлебцы', 'сухари', 'тарталетки']), presets: ['1 шт', '2 шт', '3 шт', '5 шт', '1 уп', '2 уп'] },
  { re: kwRegex_(['говядина', 'свинина', 'куриное филе', 'стейк', 'ветчина', 'колбаса', 'колбаски', 'форель', 'творог$', 'сыр$', 'картофель', 'огурцы', 'томаты', 'лук репчатый', 'морковь', 'бананы', 'яблоки', 'виноград', 'авокадо', 'рис$', 'гречка', 'хлопья', 'макароны', 'мука', 'сахар', 'соль$', 'чеснок', 'смесь орехов', 'мясное ассорти', 'семечки']), presets: UNIT_WEIGHT }
];

function unitPresets_(catNum, item) {
  const t = norm_(item);
  for (let i = 0; i < UNIT_RULES.length; i++) if (UNIT_RULES[i].re.test(t)) return UNIT_RULES[i].presets;
  if (catNum === 4) return UNIT_WEIGHT;
  if (catNum === 11) return ['1 уп', '2 уп', '1 шт', '3 шт', '5 шт', '1 кг'];
  return ['1 шт', '2 шт', '3 шт', '1 уп', '2 уп', '4 шт'];
}

function shopQtyOut_(catNum, idx, page) {
  const c = PRODUCT_CATALOG[catNum - 1];
  const item = c && c.items[idx];
  if (!item) return shopCategoryOut_(catNum, page);
  const presets = unitPresets_(catNum, item);
  const vkRows = [], tgRows = [];
  for (let i = 0; i < presets.length; i += 2) {
    const q1 = presets[i], q2 = presets[i + 1];
    vkRows.push([
      vkBtn_(q1, 'primary', 'qty:' + catNum + ':' + idx + ':' + page + ':' + q1),
      vkBtn_(q2, 'primary', 'qty:' + catNum + ':' + idx + ':' + page + ':' + q2)
    ]);
    tgRows.push([
      tgBtn_(q1, 'qty:' + catNum + ':' + idx + ':' + page + ':' + q1),
      tgBtn_(q2, 'qty:' + catNum + ':' + idx + ':' + page + ':' + q2)
    ]);
  }
  vkRows.push([
    vkBtn_('Без уточнения', 'positive', 'qty:' + catNum + ':' + idx + ':' + page + ':'),
    vkBtn_('⬅️ Назад', 'secondary', 'cat:' + catNum + ':' + page)
  ]);
  tgRows.push([
    tgBtn_('Без уточнения', 'qty:' + catNum + ':' + idx + ':' + page + ':'),
    tgBtn_('⬅️ Назад', 'cat:' + catNum + ':' + page)
  ]);
  return {
    text: '⚖️ Сколько нужно: ' + item + '?\nНажмите кнопку или допишите текстом: «купить ' + item.toLowerCase() + ' 1.5 ' + (presets[0].split(' ')[1] || 'шт') + '»',
    vkInline: vkRows, tgInline: tgRows
  };
}

function handleShopAction_(who, act) {
  if (act.indexOf('menu:') === 0) return shopMenuOut_(Number(act.split(':')[1]) || 0);
  if (act.indexOf('cat:') === 0) {
    const parts = act.split(':');
    return shopCategoryOut_(Number(parts[1]), Number(parts[2]) || 0);
  }
  if (act.indexOf('qty:') === 0) {
    const parts = act.split(':');
    const catNum = Number(parts[1]), idx = Number(parts[2]), page = Number(parts[3]) || 0;
    const qty = parts.slice(4).join(':').trim();
    const c = PRODUCT_CATALOG[catNum - 1];
    if (c && c.items[idx]) {
      const item = c.items[idx];
      const entry = qty ? (item + ' — ' + qty) : item;
      const list = getShoppingList_();
      const pos = findItemInList_(list, item);
      if (pos >= 0) list[pos] = entry; else list.push(entry);
      saveShoppingList_(list);
      const out = shopCategoryOut_(catNum, page);
      out.toast = 'Добавлено: ' + entry;
      return out;
    }
    return shopMenuOut_(0);
  }
  if (act.indexOf('tog:') === 0) {
    const parts = act.split(':');
    const catNum = Number(parts[1]), idx = Number(parts[2]), page = Number(parts[3]) || 0;
    const c = PRODUCT_CATALOG[catNum - 1];
    if (c && c.items[idx]) {
      const item = c.items[idx];
      const list = getShoppingList_();
      const pos = findItemInList_(list, item);
      if (pos >= 0) {
        list.splice(pos, 1);
        saveShoppingList_(list);
        const out = shopCategoryOut_(catNum, page);
        out.toast = 'Убрано: ' + item;
        return out;
      }
      // Для всех позиций каталога предлагаем выбрать количество (или «Без уточнения»)
      return shopQtyOut_(catNum, idx, page);
    }
    return shopMenuOut_(0);
  }
  if (act === 'basic') {
    const list = getShoppingList_();
    for (let i = 0; i < BASIC_WEEKLY_PACK.length; i++) {
      const base = BASIC_WEEKLY_PACK[i].split(' — ')[0];
      if (findItemInList_(list, base) < 0) list.push(BASIC_WEEKLY_PACK[i]);
    }
    saveShoppingList_(list);
    const out = shopMenuOut_(0);
    out.text = '⭐ Добавлен базовый набор на неделю!\n' + out.text;
    out.toast = 'Базовый набор добавлен';
    return out;
  }
  if (act.indexOf('bpage:') === 0) {
    const page = Number(act.split(':')[1]) || 0;
    return buildAntonChecklistOut_(getShoppingList_(), getBoughtKeys_(), '', page);
  }
  if (act.indexOf('buy:') === 0) {
    const parts = act.split(':');
    const key = parts[1], page = Number(parts[2]) || 0;
    const list = getShoppingList_();
    const entry = list.filter(function (x) { return itemKey_(x) === key; })[0];
    const bought = getBoughtKeys_().filter(function (k) { return list.some(function (x) { return itemKey_(x) === k; }); });
    if (!entry) { // список изменили после отправки
      const upd = buildAntonChecklistOut_(list, bought, '', page);
      upd.toast = 'Список изменился — обновил';
      return upd;
    }
    const pos = bought.indexOf(key);
    if (pos >= 0) bought.splice(pos, 1); else bought.push(key);
    saveBoughtKeys_(bought);
    const out = buildAntonChecklistOut_(list, bought, '', page);
    out.toast = (pos >= 0 ? 'Снято: ' : 'Куплено: ') + entry;
    return out;
  }
  if (act === 'done') {
    const list = getShoppingList_();
    const bought = getBoughtKeys_();
    const notBought = list.filter(function (x) { return bought.indexOf(itemKey_(x)) < 0; });
    const boughtCount = list.length - notBought.length;
    const baseName = function (x) { return x.split(' — ')[0]; };
    const props = PropertiesService.getScriptProperties();
    const senderKey = props.getProperty('SHOPPING_SENDER_KEY') || 'dasha';
    const summary = list.slice(0, 6).map(baseName).join(', ');
    props.setProperty('AWAIT_RECEIPT_' + who.key, JSON.stringify({ ts: Date.now(), comment: summary || 'Покупки по списку' }));
    saveShoppingList_([]);
    saveBoughtKeys_([]);
    scheduleReceiptReminder_(RECEIPT_REMIND_AFTER_MIN);
    const partial = boughtCount > 0 && notBought.length > 0;
    if (PEOPLE[senderKey] && senderKey !== who.key) {
      notifyPerson_(PEOPLE[senderKey], partial
        ? '🛍 ' + who.nick + ' закончил покупки: куплено ' + boughtCount + ' из ' + list.length + '.\nНе отмечено: ' + notBought.map(baseName).join(', ')
        : '🛍 ' + who.nick + ' всё купил! (' + list.length + ' поз.)');
    }
    return {
      text: '✅ Отлично, список закрыт (' + list.length + ' поз.)!' +
        (partial ? '\n⚠️ Не отмечено: ' + notBought.map(baseName).join(', ') : '') +
        '\n💳 Напиши сумму чека (например: 3450), и я сразу запишу трату в «Продукты». Если записывать не нужно — напиши «нет».',
      toast: 'Всё куплено!'
    };
  }
  if (act === 'show') {
    const list = getShoppingList_();
    return {
      text: formatGroupedList_(list, '🛒 Текущий список покупок:', false),
      vkInline: [
        [vkBtn_('➕ Выбрать ещё', 'primary', 'menu:0'), vkBtn_('📨 Отправить Антону', 'positive', 'send')],
        [vkBtn_('🧹 Очистить список', 'negative', 'clear')]
      ],
      tgInline: [
        [tgBtn_('➕ Выбрать ещё', 'menu:0'), tgBtn_('📨 Отправить Антону', 'send')],
        [tgBtn_('🧹 Очистить список', 'clear')]
      ]
    };
  }
  if (act === 'clear') {
    saveShoppingList_([]);
    const out = shopMenuOut_(0);
    out.text = '🧹 Список очищен.\n' + out.text;
    out.toast = 'Список очищен';
    return out;
  }
  if (act === 'send') {
    const msg = shoppingSend_({ who: who });
    return { text: msg, toast: 'Отправлено Антону' };
  }
  return shopMenuOut_(0);
}

function saveAndReply_(ctx, p) {
  const who = ctx.who;
  const date = p.dayOffset ? shiftDate_(ctx.today, p.dayOffset) : ctx.today;
  const requestId = Utilities.getUuid();
  upsertOps_([{
    requestId: requestId,
    rowValues: [new Date(date + 'T12:00:00'), p.amount, p.type, p.category, p.comment, p.account, who.sheetName, '', '']
  }], { fresh: true });
  CacheService.getScriptCache().put('last_' + who.key, requestId, 21600);

  const st = computeStats_(readOps_(ctx.ss, ctx.tz, prevMonthStart_(date)), who, date);
  const out = { text: composeReply_(ctx, p, date, st), undoId: requestId };

  if (NOTIFY_PARTNER_FROM > 0 && p.type === 'Расход' && p.amount >= NOTIFY_PARTNER_FROM && FIXED_GROUPS.indexOf(p.group) < 0) {
    out.notify = { to: partnerOf_(who), text: '👀 ' + who.nick + ' ' + who.wrote + ': −' + fmt_(p.amount) + ' · ' + p.category };
  }
  return out;
}

function undoLast_(ctx) {
  const who = ctx.who;
  const cache = CacheService.getScriptCache();
  const id = cache.get('last_' + who.key);
  if (!id) return say_(who, 'undoNone', VOICE[who.key].undoNone, { nick: who.nick });
  const res = deleteByRequestId_(ctx.ss, id);
  cache.remove('last_' + who.key);
  return res.deleted ? say_(who, 'undoOk', VOICE[who.key].undoOk, { nick: who.nick })
    : say_(who, 'undoNone', VOICE[who.key].undoNone, { nick: who.nick });
}

// ───────── разбор сообщения ─────────
const NUM_RE = '(\\d{1,3}(?:[ \\u00A0]\\d{3})+|\\d+)(?:[.,](\\d{1,2}))?';
const SUF_RE = '(?:\\s*(к|k|тысяч|тыс\\.?)(?![a-zа-яё]))?(?:\\s*(?:₽|руб(?:лей|ля|ль)?\\.?|р\\.?)(?![a-zа-яё]))?';
const RE_START = new RegExp('^([+\\-−–])?\\s*' + NUM_RE + SUF_RE + '(?:\\s+(.*))?$', 'i');
const RE_END = new RegExp('^(.*?)\\s+([+\\-−–])?\\s*' + NUM_RE + SUF_RE + '$', 'i');
const RE_ANY = new RegExp('(^|\\s)([+\\-−–])?\\s*' + NUM_RE + SUF_RE + '(?=$|[\\s,.;:!?])', 'i');

function amountFrom_(intPart, dec, suf) {
  let a = Number(String(intPart).replace(/[ \u00A0]/g, '') + (dec ? '.' + dec : ''));
  if (suf) a *= 1000;
  return a;
}

/** Понимает: «кофе 350», «350 кофе», «1 450 продукты», «+50000 зарплата», «вчера такси 400», «нал 200 хлеб», «2к подарок». */
function parseQuick_(text) {
  let t = String(text || '').trim();
  if (!t) return null;

  let dayOffset = 0;
  t = t.replace(/(^|\s)(позавчера|вчера|сегодня)(?=\s|$|[,.!])/i, function (m, pre, w) {
    w = w.toLowerCase();
    dayOffset = w === 'вчера' ? -1 : (w === 'позавчера' ? -2 : 0);
    return pre;
  }).trim();

  let sign = '', amount = 0, rest = '';
  const ms = t.match(RE_START);
  const me = t.match(RE_END);
  const candS = ms ? { sign: ms[1] || '', amount: amountFrom_(ms[2], ms[3], ms[4]), rest: ms[5] || '' } : null;
  const candE = me ? { sign: me[2] || '', amount: amountFrom_(me[3], me[4], me[5]), rest: me[1] || '' } : null;
  let pick = null;
  if (candS && candE) pick = candE.amount > candS.amount ? candE : candS;
  else pick = candS || candE;
  if (!pick) {
    const ma = t.match(RE_ANY);
    if (ma) {
      pick = {
        sign: ma[2] || '', amount: amountFrom_(ma[3], ma[4], ma[5]),
        rest: (t.slice(0, ma.index) + ' ' + t.slice(ma.index + ma[0].length)).trim()
      };
    }
  }
  if (!pick || !isFinite(pick.amount) || pick.amount <= 0 || pick.amount > 1e9) return null;
  sign = pick.sign; amount = pick.amount; rest = pick.rest;

  let account = DEFAULT_ACCOUNT;
  const cashRe = /(^|[^а-яё])(налом|наличкой|наличными|наличные|наличка|нал)(?=$|[^а-яё])/i;
  if (cashRe.test(rest)) {
    account = CASH_ACCOUNT;
    rest = rest.replace(cashRe, ' ');
  }
  rest = rest.replace(/\s+/g, ' ').replace(/^[\s,.;:\-–—]+|[\s,.;:\-–—]+$/g, '');

  const isIncome = sign === '+' || /доход|зарплат|аванс|преми|подработ|фриланс/i.test(rest);
  if (isIncome) {
    const inc = detectIncome_(rest);
    return { amount: amount, type: 'Доход', category: inc.name, group: inc.group, comment: rest, account: account, dayOffset: dayOffset };
  }
  const exp = detectExpense_(rest);
  return { amount: amount, type: 'Расход', category: exp.name, group: exp.group, comment: rest, account: account, dayOffset: dayOffset };
}

function norm_(s) { return String(s || '').toLowerCase().replace(/ё/g, 'е').replace(/[^a-zа-я0-9]+/g, ' ').trim(); }

function kwRegex_(kws) {
  return new RegExp(kws.map(function (k) {
    const exact = k.slice(-1) === '$';
    const w = (exact ? k.slice(0, -1) : k).replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    return '(?:^|[^a-zа-я0-9])' + w + (exact ? '(?![a-zа-я0-9])' : '');
  }).join('|'));
}

// Порядок важен: первое совпадение побеждает. «$» на конце = слово целиком.
const CATEGORY_RULES = [
  { name: 'Сплит и рассрочки', group: 'split', kw: ['сплит', 'рассроч', 'долями', 'долям', 'подели', 'плати частями'] },
  { name: 'Траты на ребёнка', group: 'kids', kw: ['ребен', 'ребён', 'детск', 'подгузн', 'памперс', 'смесь', 'пюре', 'игрушк', 'садик', 'детсад', 'няня', 'кружок', 'педиатр', 'коляск', 'малыш', 'сыну', 'дочке', 'школ', 'канцеляр'] },
  { name: 'Маркетплейсы', group: 'market', kw: ['озон', 'озончик', 'ozon', 'wildberries', 'вайлдб', 'вб$', 'wb$', 'яндекс маркет', 'ямаркет', 'мегамаркет', 'сбермегамаркет', 'aliexpress', 'алиэкспресс', 'lamoda', 'ламода', 'казаньэкспресс', 'магнит маркет', 'авито', 'юла', 'пункт выдачи', 'пвз$', 'маркетплейс'] },
  { name: 'Кредит', group: 'credit', kw: ['кредит', 'ипотек', 'займ'] },
  { name: 'Аренда квартиры', group: 'rent', kw: ['аренд', 'за квартиру'] },
  { name: 'Коммунальные платежи', group: 'utilities', kw: ['жкх', 'коммунал', 'квартплат', 'электричеств', 'водоканал', 'отоплен', 'капремонт', 'домофон', 'газ$', 'свет$', 'вода$'] },
  { name: 'Связь и интернет', group: 'connect', kw: ['связь', 'интернет', 'мобильн', 'мтс', 'билайн', 'мегафон', 'теле2', 'tele2', 'yota', 'йота', 'ростелеком', 'тариф', 'сим$'] },
  { name: 'Подписки', group: 'subs', kw: ['подписк', 'кинопоиск', 'иви$', 'ivi$', 'okko', 'spotify', 'яндекс плюс', 'netflix', 'youtube', 'впн$', 'vpn$', 'chatgpt', 'icloud'] },
  { name: 'Здоровье', group: 'health', kw: ['аптек', 'лекарств', 'врач', 'клиник', 'поликлиник', 'терапевт', 'окулист', 'лор$', 'стоматолог', 'зуб', 'анализ', 'узи$', 'мрт$', 'кт$', 'кровь', 'инвитро', 'хеликс', 'гемотест', 'линзы', 'очки', 'оптик', 'мазь', 'спрей', 'капли', 'пластыр', 'бад$', 'омега', 'медицин', 'больниц', 'таблетк', 'витамин', 'здоровь'] },
  { name: 'Стрижка, маникюр', group: 'beauty', kw: ['маникюр', 'педикюр', 'стрижк', 'парикмахер', 'барбер', 'салон', 'косметик', 'косметолог', 'бров', 'ресниц', 'массаж', 'спа$', 'лэтуаль', 'золотое яблоко', 'рив гош', 'духи', 'шампун'] },
  { name: 'Одежда и обувь', group: 'clothes', kw: ['одежд', 'обув', 'куртк', 'кроссовк', 'джинс', 'платье', 'футболк', 'свитер', 'пальто', 'ботинк', 'сапог', 'zara', 'шапк', 'сумк'] },
  { name: 'Спорт', group: 'sport', kw: ['спорт', 'зал$', 'фитнес', 'тренер', 'бассейн', 'йога', 'абонемент', 'секци'] },
  { name: 'Подарки', group: 'gifts', kw: ['подарок', 'подарк', 'цветы', 'цветов', 'букет', 'день рождения', 'др$'] },
  { name: 'Развлечения', group: 'fun', kw: ['кино', 'театр', 'концерт', 'игра$', 'игры', 'steam', 'ps$', 'psn', 'боулинг', 'клуб', 'развлечен', 'билет', 'квест', 'выставк', 'аттракцион', 'караоке'] },
  { name: 'Кофейни и пекарни', group: 'coffee', kw: ['кофе', 'капучин', 'латте', 'раф$', 'эспрессо', 'американо', 'флэт', 'кофейн', 'выпечк', 'булочк', 'булочн', 'пекарн', 'круассан', 'эклер', 'пирожок', 'пирожн', 'слойк', 'ватрушк', 'буше', 'цех 85', 'хлебник', 'вольчек', 'люди любят', 'cofix', 'кофикс', 'surf coffee', 'stars coffee', 'one price', 'шоколадниц'] },
  { name: 'Прочие расходы', group: 'other', kw: ['комисси', 'почта', 'сдэк', 'cdek', 'boxberry', 'нотариус', 'госпошлин', 'штраф', 'сигарет', 'вейп', 'табак', 'химчистк', 'ремонт обуви', 'ключи'] },
  { name: 'Кафе и рестораны', group: 'cafe', kw: ['кафе', 'ресторан', 'пицц', 'суши', 'роллы', 'бургер', 'макдон', 'бургер кинг', 'ростикс', 'kfc', 'вкусно и точка', 'додо', 'шаурм', 'шаверм', 'обед', 'ужин', 'завтрак', 'ланч', 'столовая', 'яндекс еда', 'delivery', 'деливери', 'доставка еды', 'бар$', 'паб$', 'хинкал', 'хачапур', 'теремок', 'крошка картошка', 'десерт'] },
  { name: 'Продукты', group: 'food', kw: ['продукт', 'пятероч', 'магнит', 'вкусвилл', 'лента$', 'ашан', 'перекресток', 'самокат', 'лавка', 'яндекс лавка', 'дикси', 'окей', 'о\'кей', 'метро кэш', 'красное и белое', 'кб$', 'бристоль', 'ароматный мир', 'светофор', 'чижик', 'верн', 'спар', 'spar', 'глобус', 'призма', 'сбермаркет', 'купер', 'супермаркет', 'овощ', 'фрукт', 'молок', 'хлеб', 'мясо', 'колбас', 'сыр$', 'рыба', 'рыбк', 'куриц', 'яйц', 'круп', 'макарон', 'сахар', 'рынок', 'еда$', 'магазин', 'сок$', 'соки', 'пиво', 'пивк', 'пивас', 'сидр', 'вино', 'алкогол', 'водк', 'коньяк', 'виск', 'шампанск', 'напитк', 'минералк', 'кола$', 'лимонад', 'квас', 'чай$', 'энергет', 'чипс', 'сухарик', 'снек', 'закуск', 'фисташк', 'кальмар', 'гренк', 'орешк', 'семечк', 'морожен', 'шоколад', 'конфет', 'печенье', 'торт'] },
  { name: 'Транспорт', group: 'transport', kw: ['бензин', 'топлив', 'дизель', 'азс', 'заправк', 'газпром', 'лукойл', 'роснефть', 'татнефть', 'несте', 'шелл', 'такси', 'uber', 'убер', 'яндекс go', 'метро', 'подорожник', 'тройка', 'проездн', 'автобус', 'трамвай', 'троллейбус', 'маршрутк', 'парковк', 'каршеринг', 'whoosh', 'юрент', 'платная дорога', 'зсд', 'м11', 'ржд', 'электричк', 'проезд', 'транспорт', 'мойка', 'шиномонтаж', 'автосервис', 'сто$', 'омывайк', 'осаго', 'каско', 'эвакуатор', 'запчаст'] },
  { name: 'Прочие расходы', group: 'pets', kw: ['корм', 'кошк', 'собак', 'ветеринар', 'ветклиник', 'зоомагазин', 'наполнитель', 'лоток'] },
  { name: 'Дом и быт', group: 'home', kw: ['дом$', 'быт', 'хозтовар', 'ремонт', 'мебель', 'икеа', 'ikea', 'посуда', 'леруа', 'лемана', 'петрович', 'оби$', 'obi$', 'максидом', 'стройматериал', 'инструмент', 'хозяйств', 'уборк', 'порошок', 'гель для стирки', 'средство для посуды', 'лампочк', 'лампа', 'батарейк', 'салфетк', 'бумага туалетн', 'мыло', 'губк', 'пакеты', 'швабр', 'ведро', 'текстиль', 'постельн', 'полотенц', 'фикс прайс'] }
];
CATEGORY_RULES.forEach(function (r) { r.re = kwRegex_(r.kw); });

const INCOME_RULES = [
  { name: 'Зарплата', group: 'salary', re: kwRegex_(['зарплат', 'зп$']) },
  { name: 'Аванс', group: 'advance', re: kwRegex_(['аванс']) },
  { name: 'Премия', group: 'bonus', re: kwRegex_(['преми', 'бонус']) },
  { name: 'Подработка', group: 'side', re: kwRegex_(['подработ', 'фриланс', 'халтур']) }
];

var AI_HINT_CATEGORY_ = '';

function detectExpense_(text) {
  if (AI_HINT_CATEGORY_) {
    const hintLow = AI_HINT_CATEGORY_.toLowerCase();
    for (let i = 0; i < CATEGORY_RULES.length; i++) {
      if (CATEGORY_RULES[i].name.toLowerCase() === hintLow) {
        return { name: CATEGORY_RULES[i].name, group: CATEGORY_RULES[i].group };
      }
    }
    return { name: AI_HINT_CATEGORY_, group: 'other' };
  }
  const t = norm_(text);
  for (let i = 0; i < CATEGORY_RULES.length; i++) {
    if (CATEGORY_RULES[i].re.test(t)) return { name: CATEGORY_RULES[i].name, group: CATEGORY_RULES[i].group };
  }
  return { name: 'Прочие расходы', group: 'other' };
}
function detectIncome_(text) {
  const t = norm_(text);
  for (let i = 0; i < INCOME_RULES.length; i++) {
    if (INCOME_RULES[i].re.test(t)) return { name: INCOME_RULES[i].name, group: INCOME_RULES[i].group };
  }
  return { name: 'Прочие доходы', group: 'base' };
}

// ───────── статистика ─────────
/** Читает операции. fromDs ('yyyy-MM-dd') — не читать то, что заведомо старше (быстро на больших таблицах). */
function readOps_(ss, tz, fromDs) {
  const sh = ss.getSheetByName(OPERATIONS_SHEET);
  const last = sh ? sh.getLastRow() : 0;
  if (last < 2) return [];
  let first = 2, lastIdx = last;
  if (fromDs) {
    const cutoff = new Date(fromDs + 'T00:00:00').getTime() - 36 * 3600 * 1000; // запас на часовые пояса
    const dates = sh.getRange(2, 1, last - 1, 1).getValues(); // один столбец вместо девяти
    let lo = -1, hi = -1;
    for (let i = 0; i < dates.length; i++) {
      const v = dates[i][0];
      if (v === '' || v === null) continue;
      if (v instanceof Date && v.getTime() < cutoff) continue;
      if (lo < 0) lo = i;
      hi = i;
    }
    if (lo < 0) return [];
    first = 2 + lo;
    lastIdx = 2 + hi;
  }
  const vals = sh.getRange(first, 1, lastIdx - first + 1, 9).getValues();
  const out = [];
  for (let i = 0; i < vals.length; i++) {
    const r = vals[i];
    const amount = Number(r[1]);
    if (!r[0] || !isFinite(amount) || amount <= 0) continue;
    out.push({
      row: first + i,
      ds: r[0] instanceof Date ? Utilities.formatDate(r[0], tz, 'yyyy-MM-dd') : String(r[0]).slice(0, 10),
      amount: amount, type: String(r[2] || ''), category: String(r[3] || ''),
      comment: String(r[4] || ''), account: String(r[5] || ''), person: String(r[6] || '')
    });
  }
  return out;
}

function prevMonthStart_(ds) { return shiftMonth_(ds.slice(0, 7), -1) + '-01'; }

function computeStats_(ops, who, ds) {
  const ym = ds.slice(0, 7);
  const prevYm = shiftMonth_(ym, -1);
  const prevLimit = prevYm + '-' + pad2_(Math.min(Number(ds.slice(8, 10)), daysIn_(prevYm)));
  const st = { dayCount: 0, daySum: 0, dayFam: 0, monthMe: 0, monthFam: 0, monthIncome: 0, prevToDate: 0, cats: {} };
  for (let i = 0; i < ops.length; i++) {
    const o = ops[i];
    const sameMonth = o.ds.slice(0, 7) === ym;
    if (o.type === 'Расход') {
      const mine = isPerson_(who, o.person);
      if (o.ds === ds) {
        st.dayFam += o.amount;
        if (mine) { st.dayCount++; st.daySum += o.amount; }
      }
      if (sameMonth) {
        st.monthFam += o.amount;
        if (mine) st.monthMe += o.amount;
        st.cats[o.category] = (st.cats[o.category] || 0) + o.amount;
      } else if (o.ds >= prevYm + '-01' && o.ds <= prevLimit) {
        st.prevToDate += o.amount;
      }
    } else if (o.type === 'Доход' && sameMonth) {
      st.monthIncome += o.amount;
    }
  }
  return st;
}

// ───────── ответы: подтверждение записи ─────────
const FIXED_GROUPS = ['rent', 'utilities', 'credit', 'connect', 'split'];

function tierOf_(n) { return n <= 1 ? 'first' : (n <= 3 ? 'few' : (n <= 5 ? 'many' : 'lots')); }

function composeReply_(ctx, p, date, st) {
  const who = ctx.who, V = VOICE[who.key];
  const isInc = p.type === 'Доход';
  const label = dayLabel_(ctx, date);
  let head = (isInc ? '💰 +' : '✅ −') + fmt_(p.amount) + ' · ' + p.category;
  if (date !== ctx.today) head += ' (' + label.toLowerCase() + ')';

  const vars = { nick: who.nick, n: st.dayCount, sum: fmt_(st.daySum), amt: fmt_(p.amount), cat: p.category };
  let line;
  if (isInc) {
    line = say_(who, 'inc_' + p.group, V.income[p.group] || V.income.base, vars);
  } else {
    line = expenseLine_(who, V, p, st, vars);
  }

  let stat;
  const monthWord = MONTHS_PREP[Number(date.slice(5, 7)) - 1];
  if (isInc) {
    stat = 'Доходы за ' + MONTHS_ACC[Number(date.slice(5, 7)) - 1] + ': ' + fmt_(st.monthIncome);
  } else if (who.key === 'dasha') {
    stat = label + ': ' + st.dayCount + ' ' + plural_(st.dayCount, TRATA) + ' · ' + fmt_(st.daySum);
  } else {
    stat = label + ': ' + fmt_(st.daySum) + ' (' + st.dayCount + ' ' + plural_(st.dayCount, TRATA) + ')\n' +
      'Вы потратили вдвоём за ' + MONTHS_ACC[Number(date.slice(5, 7)) - 1] + ': ' + fmt_(st.monthFam);
    if (st.prevToDate > 0) {
      const d = Math.round((st.monthFam - st.prevToDate) / st.prevToDate * 100);
      stat += ' · ' + (d === 0 ? 'как и в прошлом месяце к этому дню' : (d > 0 ? '+' : '') + d + '% к этому дню прошлого месяца');
    }
  }
  return head + '\n' + line + '\n' + stat;
}

function expenseLine_(who, V, p, st, vars) {
  if (FIXED_GROUPS.indexOf(p.group) >= 0) return say_(who, 'fixed', V.group.fixed, vars);
  if (p.amount >= HUGE_EXPENSE) return say_(who, 'huge', V.expense.huge, vars);
  if (p.amount >= BIG_EXPENSE) return say_(who, 'big', V.expense.big, vars);
  if (st.dayCount >= 6) return say_(who, 'lots', V.expense.lots, vars);
  const g = V.group[p.group];
  const chance = who.key === 'dasha' ? 0.7 : 0.5;
  if (g && Math.random() < chance) return say_(who, 'g_' + p.group, g, vars);
  const tier = tierOf_(st.dayCount);
  return say_(who, 'tier_' + tier, V.expense[tier], vars);
}

// ───────── ответы: команды ─────────
function helpText_(ctx) {
  const who = ctx.who;
  const shop = '\n\n🛒 Список покупок:\n• «список» — выбрать продукты кнопками\n• «купить молоко 2 л, яйца 10 шт, 1.1» — дописать текстом\n• «убрать молоко» · «очистить список»\n• «отправить антону» — он получит чек-лист с галочками';
  if (who.key === 'dasha') {
    return 'Привет, ' + who.nick + '! Я записываю траты в семейную таблицу 💛\n\n' +
      'Пиши как удобно:\n• кофе 350\n• 1 450 продукты\n• вчера такси 400\n• +50000 зарплата\n• нал 200 хлеб (со счёта «Наличные»)\n\n' +
      'Команды: сегодня · неделя · месяц · отмена' + shop;
  }
  return who.nick + ', формат: «что сумма» или «сумма что».\n' +
    '• кофе 350 · 1 450 продукты · вчера бензин 2000\n• +50000 зарплата · 2к подарок · нал 200 хлеб\n\n' +
    'Команды: сегодня · неделя · месяц · отмена' + shop +
    '\nПосле «Всё купил» пришли сумму чека, она запишется в «Продукты» («нет» — не записывать).';
}

function todayText_(ctx) {
  const who = ctx.who;
  const ops = readOps_(ctx.ss, ctx.tz, ctx.today).filter(function (o) { return o.ds === ctx.today && o.type === 'Расход'; });
  const mine = ops.filter(function (o) { return isPerson_(who, o.person); });
  const other = ops.filter(function (o) { return !isPerson_(who, o.person); });
  const sum = function (a) { return a.reduce(function (s, o) { return s + o.amount; }, 0); };
  const partner = partnerOf_(who);
  if (!ops.length) return say_(who, 'todayEmpty', VOICE[who.key].todayEmpty, { nick: who.nick });
  let lines = [who.key === 'dasha' ? '📅 Сегодня у тебя:' : '📅 Сегодня:'];
  if (!mine.length) lines.push('пока ничего');
  mine.slice(0, 10).forEach(function (o) {
    lines.push('• ' + fmt_(o.amount) + ' — ' + o.category + (o.comment && norm_(o.comment) !== norm_(o.category) ? ' (' + o.comment + ')' : ''));
  });
  if (mine.length > 10) lines.push('…и ещё ' + (mine.length - 10));
  if (mine.length) lines.push('Итого: ' + fmt_(sum(mine)) + ' · ' + mine.length + ' ' + plural_(mine.length, TRATA));
  if (other.length) lines.push(partner.nick + ': ' + fmt_(sum(other)));
  return lines.join('\n');
}

function weekText_(ctx) {
  const who = ctx.who;
  const from = shiftDate_(ctx.today, -6);
  const ops = readOps_(ctx.ss, ctx.tz, from).filter(function (o) { return o.type === 'Расход' && o.ds >= from && o.ds <= ctx.today; });
  if (!ops.length) return 'За последние 7 дней трат нет. ' + (who.key === 'dasha' ? 'Вот это экономия 🌿' : 'Отличный результат.');
  let me = 0, other = 0, meCount = 0;
  const cats = {};
  ops.forEach(function (o) {
    if (isPerson_(who, o.person)) { me += o.amount; meCount++; } else other += o.amount;
    cats[o.category] = (cats[o.category] || 0) + o.amount;
  });
  const total = me + other;
  const top = Object.keys(cats).sort(function (a, b) { return cats[b] - cats[a]; }).slice(0, 3);
  const lines = ['📆 За 7 дней'];
  lines.push((who.key === 'dasha' ? 'Ты' : who.nick) + ': ' + fmt_(me) + ' (' + meCount + ' ' + plural_(meCount, TRATA) + ')');
  lines.push(partnerOf_(who).nick + ': ' + fmt_(other));
  lines.push('Всего: ' + fmt_(total) + ' · в среднем ' + fmt_(total / 7) + ' в день');
  lines.push('Больше всего: ' + top.map(function (c) { return c + ' ' + fmt_(cats[c]); }).join(', '));
  return lines.join('\n');
}

function monthText_(ctx) {
  const who = ctx.who;
  const st = computeStats_(readOps_(ctx.ss, ctx.tz, prevMonthStart_(ctx.today)), who, ctx.today);
  const mi = Number(ctx.today.slice(5, 7)) - 1;
  const lines = ['📅 ' + MONTHS_NOM[mi] + ' ' + ctx.today.slice(0, 4)];
  lines.push('Доходы: ' + fmt_(st.monthIncome));
  lines.push('Расходы: ' + fmt_(st.monthFam));
  lines.push('Баланс месяца: ' + fmt_(st.monthIncome - st.monthFam));
  lines.push((who.key === 'dasha' ? 'Твои расходы' : who.nick) + ': ' + fmt_(st.monthMe) + ' · ' + partnerOf_(who).nick + ': ' + fmt_(st.monthFam - st.monthMe));
  const cats = Object.keys(st.cats).sort(function (a, b) { return st.cats[b] - st.cats[a]; }).slice(0, 5);
  if (cats.length) {
    lines.push('');
    cats.forEach(function (c) {
      const share = st.monthFam > 0 ? st.cats[c] / st.monthFam : 0;
      lines.push(bar_(share) + ' ' + c + ' ' + fmt_(st.cats[c]) + ' (' + Math.round(share * 100) + '%)');
    });
  }
  lines.push('');
  lines.push(say_(who, 'monthEnd' + (st.monthIncome - st.monthFam >= 0 ? 'Plus' : 'Minus'),
    VOICE[who.key]['monthEnd' + (st.monthIncome - st.monthFam >= 0 ? 'Plus' : 'Minus')], { nick: who.nick }));
  return lines.join('\n');
}

function smallTalk_(ctx, cmd) {
  const who = ctx.who, V = VOICE[who.key];
  if (/^(привет|здравствуй|здравствуйте|добрый день|доброе утро|добрый вечер|хай|hi|hello|ку|здарова|салют|приветик|приветствую)( |$)/.test(cmd)) {
    const st = computeStats_(readOps_(ctx.ss, ctx.tz, prevMonthStart_(ctx.today)), who, ctx.today);
    const status = st.dayFam > 0 ? 'Сегодня уже потрачено ' + fmt_(st.dayFam) + '.' : 'Сегодня трат пока нет.';
    return say_(who, 'hi', V.hi, { nick: who.nick, greet: greet_(ctx.hour) }) + '\n' + status;
  }
  if (/(спасибо|благодар|спс|thx|thanks)/.test(cmd)) return say_(who, 'thanks', V.thanks, { nick: who.nick });
  if (/(как дела|как ты|как жизнь|как настроение)/.test(cmd)) return say_(who, 'howare', V.howare, { nick: who.nick });
  if (/(кто ты|ты кто|что ты)/.test(cmd)) return say_(who, 'whoami', V.whoami, { nick: who.nick });
  return null;
}

// ───────── «голос» ботов ─────────
const VOICE = {
  anton: {
    expense: {
      first: ['Записал.', 'Принято.', 'Есть. Учёл.', 'Готово.'],
      few: ['Записал. Уже {n}-я за день.', 'Учтено, {n}-я операция за сегодня.', 'Окей, {n}-я трата за день.'],
      many: ['{n} трат за день — {sum}. Активно.', 'Записал. Сегодня уже {n} операций.'],
      lots: ['{n} трат за день. Бюджет смотрит с подозрением 🧐', 'Рекорд дня: {n} операций на {sum}.'],
      big: ['Серьёзная сумма — {amt}. Записал.', 'Крупная трата. Надеюсь, по плану.'],
      huge: ['Вот это размах: {amt}. Записал и затаил дыхание.', 'Крупнейшая трата дня — {amt}. Учтено.']
    },
    group: {
      food: ['Холодильник пополнен 🛒', 'Продукты — дело святое.', 'Затарились, можно жить спокойно 🥦'],
      coffee: ['Кофе — топливо дня ☕ Записал!', 'Бодрый заряд учтён ☕', 'Перекус на бегу — записал!'],
      kids: ['На ребёнка — самое важное 🧸 Записал!', 'Детские покупки учтены 👶', 'Малышу всё лучшее 💛'],
      split: ['Сплит учтён 💳 Ещё на шаг ближе к закрытию!', 'Платёж по рассрочке записан 💳'],
      cafe: ['Приятного аппетита 🍽️', 'Вкусно поесть — святое дело 🍕', 'Обед по расписанию — записал!'],
      transport: ['Дорога — расходный материал 🚗', 'Бензин снова дорожает? Записал.', 'Поехали дальше 🚕'],
      market: ['Посылки на подходе 📦', 'Маркетплейс снова победил 😄', 'Очередной квест до ПВЗ 📦'],
      fun: ['Отдых тоже в бюджете 🎮', 'Развлечения — часть плана.'],
      subs: ['Подписки: пора ревизии? 🔁'],
      health: ['Здоровье — вложение без сомнений 💊'],
      gifts: ['Подарок — хорошее вложение 🎁'],
      sport: ['Вложения в форму 💪'],
      home: ['Дом и быт 🏠 Записал.'],
      clothes: ['Гардероб обновляется 👕'],
      beauty: ['Записал. Красота — дело семейное 💅'],
      pets: ['Питомцу — самое лучшее 🐾'],
      fixed: ['Обязательный платёж. Учтено.', 'Постоянные расходы — скучно, но надо.']
    },
    income: {
      base: ['Приход зафиксирован: {amt} 💰', 'Деньги пришли. Приятно.'],
      salary: ['Зарплата {amt}! Бюджет выдохнул 😌'],
      advance: ['Аванс {amt} — держим курс.'],
      bonus: ['Премия {amt} — заслуженно 👏'],
      side: ['Подработка {amt} — плюс к бюджету.']
    },
    unknown: ['Не вижу суммы. Формат: «кофе 350» или «+50000 зарплата».', 'Не понял. Пример: «продукты 1 450» или «вчера бензин 2000».'],
    media: ['Читаю только текст.', 'Картинки не разбираю. Нужен текст: «что сумма».'],
    undoOk: ['Отменил.', 'Удалил последнюю запись.'],
    undoNone: ['Отменять нечего.', 'Нет свежей записи для отмены.'],
    todayEmpty: ['Сегодня трат нет.', 'Пока чисто.'],
    monthEndPlus: ['Месяц в плюсе. Так держать.', 'Баланс положительный.'],
    monthEndMinus: ['Месяц пока в минусе. Стоит присмотреться.', 'Расходы обгоняют доходы.'],
    hi: ['{greet}, {nick}.', 'Привет, {nick}.'],
    thanks: ['Обращайся.', 'Всегда на связи.'],
    howare: ['Работаю. Считаю. Жаловаться не на что.', 'Стабильно. Как курс бюджета.'],
    whoami: ['Бот семейного бюджета. Пишу траты в вашу таблицу.']
  },
  dasha: {
    expense: {
      first: ['Записала, {nick} ✨', 'Готово 💛', 'Всё записала 📝', 'Есть! Записано 🙂'],
      few: ['Записала! Это уже {n}-я трата за день, но кто считает 😉', '{n}-я на сегодня. Продолжаем в том же духе 🙂', 'Записано 💛 День идёт бодро'],
      many: ['Уже {n} трат сегодня — {sum}! День явно насыщенный 😄', 'Я всё записываю, ты просто живи 💛 ({n}-я за день)'],
      lots: ['Ух, {n} трат за день! Может, на сегодня хватит? 😅', 'Кошелёк тихонько просит передышки 🥺 Записано, но давай на сегодня сделаем паузу?'],
      big: ['Ого, крупная покупка — {amt}! Надеюсь, она радует 💎', 'Записала {amt}. Серьёзно, красиво, но немного страшно 😄'],
      huge: ['Вот это масштаб — {amt}! 😮 Записала. Дыши, всё под контролем 💛', '{amt}… Записано. Надеюсь, это что-то очень-очень важное 🥹']
    },
    group: {
      food: ['Холодильник скажет спасибо 🛒', 'Продукты — это всегда нужно 🥦', 'Вкусный запас домой готов 🥗'],
      coffee: ['Кофе для настроения ☕ Записала!', 'Маленькая радость дня ☕', 'Вкусный перерыв — заслужила 🍰'],
      kids: ['Для малыша — с любовью 🧸 Записала!', 'Детские покупки учтены 👶💛', 'Всё лучшее ребёнку ✨'],
      split: ['Сплит записан 💳 Стало меньше долга!', 'Платёж по рассрочке учтён 💳'],
      cafe: ['Вкусный перерыв — это важно 🍰', 'Приятного аппетита! 🍽️', 'Отличный выбор 🍕'],
      beauty: ['Красота требует вложений 💅 Будешь сиять', 'Забота о себе — это правильно ✨'],
      clothes: ['Обновка! Потом покажешь? 👗', 'Новая вещь — новое настроение 🛍️'],
      market: ['Скоро позвонит курьер 📦', 'Ждём посылку! Только не говори, сколько их едет 😄'],
      gifts: ['Дарить приятнее, чем получать 🎁', 'Кому-то очень повезло 💝'],
      health: ['Здоровье — в приоритете 💊 Береги себя', 'Правильно, о себе надо заботиться 🌿'],
      fun: ['Отдыхать тоже нужно 🎬', 'Хорошего вечера! 🎉'],
      subs: ['Подписки — проверь, что всеми пользуешься 🔁'],
      home: ['Уют в дом 🏠'],
      pets: ['Питомцы — тоже члены семьи 🐾'],
      sport: ['Спорт — это круто 💪'],
      transport: ['Хорошей дороги 🚕'],
      fixed: ['Обязательные платежи — тоже важно, записала 🙂', 'Это нужно оплатить, так что всё правильно 💛']
    },
    income: {
      base: ['Ура, деньги пришли! +{amt} 🎉', 'Приятное пополнение: {amt} 💰'],
      salary: ['Зарплата! {amt} 🥳 Праздник к нам приходит'],
      advance: ['Аванс {amt} — как раз вовремя ✨'],
      bonus: ['Премия {amt}!! Ты умница 🏆'],
      side: ['Подработка {amt} — красота 👏']
    },
    unknown: ['Хм, суммы не нашла 🤔 Напиши, например: «кофе 350» или «вчера продукты 1 200»', 'Не поняла 🙈 Формат простой: «что» и «сколько», например «такси 450»'],
    media: ['Красивое! Но я читаю только текст 😅', 'Картинку вижу, но считать по ней не умею 🙈 Напиши: «что» и «сколько»'],
    undoOk: ['Отменила ↩️ Как будто ничего и не было', 'Убрала последнюю запись 🙂'],
    undoNone: ['Нечего отменять 🙂', 'Свежих записей нет, всё чисто ✨'],
    todayEmpty: ['Сегодня пока без трат — красота 🌿', 'Ничего не потрачено. Приятный день 😊'],
    monthEndPlus: ['Месяц в плюсе, вы молодцы 💛', 'Баланс приятный 🌿'],
    monthEndMinus: ['Месяц пока в минусе, но всё поправимо 🙂', 'Чуть больше расходов, чем доходов. Присмотримся вместе 💛'],
    hi: ['{greet}, {nick}! ☀️', 'Привет, {nick}! 💛'],
    thanks: ['Всегда пожалуйста 💛', 'Обращайся, {nick} 🙂'],
    howare: ['Отлично! Считаю цифры и радуюсь, когда они сходятся 😊', 'Прекрасно, а у тебя как день?'],
    whoami: ['Я бот семейного бюджета 🤖 Записываю ваши траты в таблицу и иногда комментирую 😉']
  }
};

// ═════════════════════════ 7. УТИЛИТЫ ═════════════════════════
const TRATA = ['трата', 'траты', 'трат'];
const MONTHS_NOM = ['Январь', 'Февраль', 'Март', 'Апрель', 'Май', 'Июнь', 'Июль', 'Август', 'Сентябрь', 'Октябрь', 'Ноябрь', 'Декабрь'];
const MONTHS_PREP = ['январе', 'феврале', 'марте', 'апреле', 'мае', 'июне', 'июле', 'августе', 'сентябре', 'октябре', 'ноябре', 'декабре'];
const MONTHS_ACC = ['январь', 'февраль', 'март', 'апрель', 'май', 'июнь', 'июль', 'август', 'сентябрь', 'октябрь', 'ноябрь', 'декабрь'];

/** Берёт фразу из пула, не повторяя предыдущую, и подставляет {переменные}. */
function say_(who, key, arr, vars) {
  let i = Math.floor(Math.random() * arr.length);
  if (arr.length > 1) {
    const cache = CacheService.getScriptCache();
    const k = 'pick_' + who.key + '_' + key;
    if (i === Number(cache.get(k))) i = (i + 1) % arr.length;
    cache.put(k, String(i), 21600);
  }
  return arr[i].replace(/\{(\w+)\}/g, function (m, name) { return vars && vars[name] !== undefined ? vars[name] : m; });
}

function greet_(h) { return h >= 5 && h < 12 ? 'Доброе утро' : (h >= 12 && h < 18 ? 'Добрый день' : (h >= 18 && h < 23 ? 'Добрый вечер' : 'Доброй ночи')); }

function fmt_(n) {
  const neg = n < 0;
  n = Math.abs(n);
  const hasDec = Math.round(n * 100) % 100 !== 0;
  const parts = n.toFixed(hasDec ? 2 : 0).split('.');
  return (neg ? '−' : '') + parts[0].replace(/\B(?=(\d{3})+(?!\d))/g, '\u00A0') + (parts[1] ? ',' + parts[1] : '') + '\u00A0' + CURRENCY;
}

function plural_(n, f) {
  n = Math.abs(n) % 100;
  const n1 = n % 10;
  if (n > 10 && n < 20) return f[2];
  if (n1 > 1 && n1 < 5) return f[1];
  if (n1 === 1) return f[0];
  return f[2];
}

function bar_(share) {
  const k = Math.max(0, Math.min(10, Math.round(share * 10)));
  return '▓'.repeat(k) + '░'.repeat(10 - k);
}

function pad2_(n) { return (n < 10 ? '0' : '') + n; }
function shiftDate_(ds, delta) {
  const d = new Date(ds + 'T12:00:00Z');
  d.setUTCDate(d.getUTCDate() + delta);
  return d.toISOString().slice(0, 10);
}
function shiftMonth_(ym, delta) {
  const y = Number(ym.slice(0, 4)), m = Number(ym.slice(5, 7)) - 1 + delta;
  const d = new Date(Date.UTC(y, m, 1));
  return d.getUTCFullYear() + '-' + pad2_(d.getUTCMonth() + 1);
}
function daysIn_(ym) { return new Date(Date.UTC(Number(ym.slice(0, 4)), Number(ym.slice(5, 7)), 0)).getUTCDate(); }

function dayLabel_(ctx, ds) {
  if (ds === ctx.today) return 'Сегодня';
  if (ds === shiftDate_(ctx.today, -1)) return 'Вчера';
  return ds.slice(8, 10) + '.' + ds.slice(5, 7);
}

function seenBefore_(key) {
  const c = CacheService.getScriptCache();
  if (c.get(key)) return true;
  c.put(key, '1', 21600);
  return false;
}

function withLock_(seconds, fn) {
  const lock = LockService.getScriptLock();
  lock.waitLock(seconds * 1000);
  try { return fn(); } finally { lock.releaseLock(); }
}

function openSpreadsheet_() {
  const props = PropertiesService.getScriptProperties();
  const candidates = [
    String(SPREADSHEET_ID || '').trim(),
    String(props.getProperty('AUTO_SPREADSHEET_ID') || '').trim()
  ];
  for (let i = 0; i < candidates.length; i++) {
    const id = candidates[i];
    if (!id) continue;
    try {
      const ss = SpreadsheetApp.openById(id);
      if (ss) return ss;
    } catch (e) {}
  }
  try {
    const active = SpreadsheetApp.getActiveSpreadsheet();
    if (active) {
      props.setProperty('AUTO_SPREADSHEET_ID', active.getId());
      return active;
    }
  } catch (e) {}
  // Если таблица ещё не привязана — создаём новую красивую таблицу автоматически!
  const created = SpreadsheetApp.create('Семейный бюджет (Monetflw)');
  props.setProperty('AUTO_SPREADSHEET_ID', created.getId());
  formatBeautifulSheets_(created);
  return created;
}

/** Создаёт и красиво оформляет листы «Операции» и «📊 Сводка» — запустите 1 раз, чтобы получить ссылку на таблицу. */
function setupBeautifulSheet() {
  const ss = openSpreadsheet_();
  formatBeautifulSheets_(ss);
  Logger.log('✅ Готово! Ваша таблица: ' + ss.getUrl());
  return ss.getUrl();
}

function formatBeautifulSheets_(ss) {
  const BG_BEIGE = '#F5EFE6';      // тёплый бежевый фон листа
  const BG_CARD = '#FFFDF9';       // кремово-белые карточки и таблицы
  const BG_HEADER = '#2C241E';     // благородный тёмно-шоколадный заголовок
  const BG_SUBHDR = '#3E332A';     // тёплый кофейный заголовок таблиц
  const BORDER_WARM = '#E3D8C8';   // мягкая тёплая рамка
  const TEXT_MAIN = '#2C241E';     // мягкий тёмный текст (не режет глаза)
  const TEXT_MUTED = '#7A6B5D';    // приглушённый подзаголовок

  // 1. Лист «Операции» — чистый реестр в тёплой бежевой палитре
  let opsSh = ss.getSheetByName(OPERATIONS_SHEET);
  if (!opsSh) {
    opsSh = ss.getSheets()[0];
    opsSh.setName(OPERATIONS_SHEET);
  }
  if (opsSh.getLastRow() === 0) {
    opsSh.appendRow(['Дата', 'Сумма', 'Тип', 'Категория', 'Комментарий', 'Счёт', 'Кто', 'Счёт списания', 'Счёт зачисления']);
  }
  opsSh.setFrozenRows(1);
  const cols = Math.max(opsSh.getLastColumn(), 9);
  opsSh.getRange(1, 1, 1, cols)
    .setBackground(BG_HEADER).setFontColor('#FAF7F2').setFontWeight('bold')
    .setFontFamily('Roboto').setFontSize(10).setHorizontalAlignment('center').setVerticalAlignment('middle');
  opsSh.setRowHeight(1, 34);
  opsSh.getRange(2, 1, 999, cols)
    .setBackground(BG_CARD).setFontColor(TEXT_MAIN).setFontFamily('Roboto').setFontSize(10).setVerticalAlignment('middle');
  opsSh.setRowHeightsForced(2, 100, 25);
  opsSh.setColumnWidth(1, 115); // Дата
  opsSh.setColumnWidth(2, 120); // Сумма
  opsSh.setColumnWidth(3, 95);  // Тип
  opsSh.setColumnWidth(4, 180); // Категория
  opsSh.setColumnWidth(5, 230); // Комментарий
  opsSh.setColumnWidth(6, 110); // Счёт
  opsSh.setColumnWidth(7, 110); // Кто
  opsSh.setColumnWidth(8, 125); // Счёт списания
  opsSh.setColumnWidth(9, 135); // Счёт зачисления
  opsSh.getRange('A2:A').setNumberFormat('yyyy-mm-dd').setHorizontalAlignment('center');
  opsSh.getRange('B2:B').setNumberFormat('#,##0" ₽"').setHorizontalAlignment('right').setFontWeight('bold');
  opsSh.getRange('C2:C').setHorizontalAlignment('center');
  // Условное форматирование: Доход = мягкий шалфейный, Расход = мягкий терракотовый
  const typeRange = opsSh.getRange('C2:C1000');
  const ruleInc = SpreadsheetApp.newConditionalFormatRule()
    .whenTextEqualTo('Доход').setBackground('#E6F4EA').setFontColor('#1F6E43').setRanges([typeRange]).build();
  const ruleExp = SpreadsheetApp.newConditionalFormatRule()
    .whenTextEqualTo('Расход').setBackground('#FCE8E6').setFontColor('#A63A2E').setRanges([typeRange]).build();
  opsSh.setConditionalFormatRules([ruleInc, ruleExp]);

  // 2. Лист «📊 Дашборд» — премиальный финансовый центр на тёплом бежевом фоне
  const oldSummary = ss.getSheetByName('📊 Сводка по категориям');
  if (oldSummary && ss.getSheetByName('📊 Дашборд')) ss.deleteSheet(oldSummary);
  let dash = ss.getSheetByName('📊 Дашборд') || ss.getSheetByName('📊 Сводка по категориям') || ss.getSheetByName('📊 Сводка');
  if (!dash) {
    dash = ss.insertSheet('📊 Дашборд', 0);
  } else {
    dash.setName('📊 Дашборд');
    dash.clear();
    dash.getCharts().forEach(function (c) { dash.removeChart(c); });
  }
  dash.setHiddenGridlines(true);

  // Тёплый бежевый фон всего полотна дашборда
  dash.getRange('A1:I36').setBackground(BG_BEIGE).setFontFamily('Roboto').setFontColor(TEXT_MAIN);

  // Верхний отступ и главная шапка (B2:H2 — с аккуратными бежевыми полями по краям!)
  dash.setRowHeight(1, 14);
  dash.getRange('B2:H2').merge()
    .setValue('📊   СЕМЕЙНЫЙ БЮДЖЕТ  ·  ФИНАНСОВЫЙ ДАШБОРД')
    .setBackground(BG_HEADER).setFontColor('#FAF7F2').setFontWeight('bold').setFontSize(14)
    .setVerticalAlignment('middle').setHorizontalAlignment('left');
  dash.setRowHeight(2, 48);
  dash.setRowHeight(3, 14);

  // 4 KPI-карточки (текущий месяц) — ровная сетка B | C:D | (E отступ) | F:G | H
  // Операции: A=Дата, B=Сумма, C=Тип, D=Категория, E=Комментарий, F=Счёт, G=Кто
  const locale = String(ss.getSpreadsheetLocale() || 'ru_RU').toLowerCase();
  const sep = (locale.indexOf('en_') === 0 || locale === 'en') ? ',' : ';';

  dash.getRange('C4:D4').merge();
  dash.getRange('C5:D5').merge();
  dash.getRange('F4:G4').merge();
  dash.getRange('F5:G5').merge();

  dash.getRange('B4').setValue('💰 ДОХОДЫ (МЕС.)');
  dash.getRange('C4').setValue('💸 РАСХОДЫ (МЕС.)');
  dash.getRange('F4').setValue('⚖️ БАЛАНС МЕСЯЦА');
  dash.getRange('H4').setValue('📈 ОПЕРАЦИЙ');
  dash.getRange('B4:H4').setFontWeight('bold').setFontSize(9).setFontColor(TEXT_MUTED)
    .setHorizontalAlignment('center').setVerticalAlignment('bottom');
  dash.setRowHeight(4, 24);

  dash.getRange('B5').setFormula("=SUMIFS('Операции'!B:B" + sep + "'Операции'!C:C" + sep + "\"Доход\"" + sep + "'Операции'!A:A" + sep + "\">=\"&EOMONTH(TODAY()" + sep + "-1)+1" + sep + "'Операции'!A:A" + sep + "\"<=\"&EOMONTH(TODAY()" + sep + "0))");
  dash.getRange('C5').setFormula("=SUMIFS('Операции'!B:B" + sep + "'Операции'!C:C" + sep + "\"Расход\"" + sep + "'Операции'!A:A" + sep + "\">=\"&EOMONTH(TODAY()" + sep + "-1)+1" + sep + "'Операции'!A:A" + sep + "\"<=\"&EOMONTH(TODAY()" + sep + "0))");
  dash.getRange('F5').setFormula('=B5-C5');
  dash.getRange('H5').setFormula("=COUNTA('Операции'!A2:A)");
  dash.getRange('B5:H5').setFontWeight('bold').setFontSize(16).setVerticalAlignment('middle').setHorizontalAlignment('center');
  dash.setRowHeight(5, 40);

  // Оформление карточек: кремовый фон + тонкая тёплая рамка
  ['B4:B5', 'C4:D5', 'F4:G5', 'H4:H5'].forEach(function (rng) {
    dash.getRange(rng).setBackground(BG_CARD)
      .setBorder(true, true, true, true, false, false, BORDER_WARM, SpreadsheetApp.BorderStyle.SOLID);
  });
  dash.getRange('B5').setNumberFormat('#,##0" ₽"').setFontColor('#1F6E43');
  dash.getRange('C5:D5').setNumberFormat('#,##0" ₽"').setFontColor('#B43B2E');
  dash.getRange('F5:G5').setNumberFormat('#,##0" ₽"').setFontColor(TEXT_MAIN);
  dash.getRange('H5').setNumberFormat('#,##0').setFontColor('#5C4B3B');
  dash.setRowHeight(6, 16);

  // Блок 1: Топ категорий расходов за всё время (колонки B-D)
  dash.getRange('B7:D7').setValues([['Категория расходов', 'Сумма', 'Доля']])
    .setBackground(BG_SUBHDR).setFontColor('#FAF7F2').setFontWeight('bold').setFontSize(10).setVerticalAlignment('middle');
  dash.getRange('C7:D7').setHorizontalAlignment('right');
  dash.setRowHeight(7, 32);
  dash.getRange('B8').setFormula("=IFERROR(QUERY('Операции'!A2:G" + sep + "\"select D, sum(B) where C='Расход' group by D order by sum(B) desc label D '', sum(B) ''\"" + sep + "0)" + sep + "\"Пока нет расходов\")");
  dash.getRange('B8:D24').setBackground(BG_CARD).setFontSize(10).setVerticalAlignment('middle')
    .setBorder(true, true, true, true, false, true, BORDER_WARM, SpreadsheetApp.BorderStyle.SOLID);
  dash.getRange('C8:C24').setNumberFormat('#,##0" ₽"').setFontWeight('bold').setHorizontalAlignment('right');
  const catPctFormulas = [];
  for (let r = 8; r <= 24; r++) {
    catPctFormulas.push(['=IF(C' + r + '=""' + sep + '""' + sep + 'IFERROR(C' + r + '/SUM($C$8:$C$24)' + sep + '0))']);
  }
  dash.getRange('D8:D24').setFormulas(catPctFormulas).setNumberFormat('0.0%').setFontColor(TEXT_MUTED).setHorizontalAlignment('right');
  dash.setRowHeightsForced(8, 17, 27);

  // Блок 2: Расходы по членам семьи (колонки F-H)
  dash.getRange('F7:H7').setValues([['Кто', 'Потрачено', 'Доля']])
    .setBackground(BG_SUBHDR).setFontColor('#FAF7F2').setFontWeight('bold').setFontSize(10).setVerticalAlignment('middle');
  dash.getRange('G7:H7').setHorizontalAlignment('right');
  dash.getRange('F8').setFormula("=IFERROR(QUERY('Операции'!A2:G" + sep + "\"select G, sum(B) where C='Расход' and G is not null group by G order by sum(B) desc label G '', sum(B) ''\"" + sep + "0)" + sep + "\"\")");
  dash.getRange('F8:H12').setBackground(BG_CARD).setFontSize(10).setVerticalAlignment('middle')
    .setBorder(true, true, true, true, false, true, BORDER_WARM, SpreadsheetApp.BorderStyle.SOLID);
  dash.getRange('G8:G12').setNumberFormat('#,##0" ₽"').setFontWeight('bold').setHorizontalAlignment('right');
  const memPctFormulas = [];
  for (let r = 8; r <= 12; r++) {
    memPctFormulas.push(['=IF(G' + r + '=""' + sep + '""' + sep + 'IFERROR(G' + r + '/SUM($G$8:$G$12)' + sep + '0))']);
  }
  dash.getRange('H8:H12').setFormulas(memPctFormulas).setNumberFormat('0.0%').setFontColor(TEXT_MUTED).setHorizontalAlignment('right');

  // Ширины колонок дашборда (A и I — уютные бежевые поля по бокам)
  dash.setColumnWidth(1, 24);  // левое поле
  dash.setColumnWidth(2, 225); // Категория / Доходы
  dash.setColumnWidth(3, 130); // Сумма / Расходы
  dash.setColumnWidth(4, 85);  // Доля
  dash.setColumnWidth(5, 24);  // воздушный разделитель
  dash.setColumnWidth(6, 165); // Кто / Баланс
  dash.setColumnWidth(7, 130); // Потрачено
  dash.setColumnWidth(8, 115); // Доля / Операций
  dash.setColumnWidth(9, 24);  // правое поле

  // Живая круговая диаграмма расходов в тёплой благородной палитре
  const pieChart = dash.newChart()
    .setChartType(Charts.ChartType.PIE)
    .addRange(dash.getRange('B7:C21'))
    .setOption('title', 'Структура расходов по категориям')
    .setOption('titleTextStyle', { color: TEXT_MAIN, fontSize: 12, bold: true })
    .setOption('backgroundColor', BG_CARD)
    .setOption('pieHole', 0.48)
    .setOption('colors', ['#C85A32', '#D99B26', '#4E8068', '#5B768C', '#8C6248', '#A6637A', '#7A8C56', '#B87D4B', '#6B5B95', '#9E9E8E'])
    .setOption('legend', { position: 'right', textStyle: { color: TEXT_MAIN, fontSize: 10 } })
    .setPosition(14, 6, 0, 0)
    .setOption('width', 410)
    .setOption('height', 295)
    .build();
  dash.insertChart(pieChart);
}

function getRequestsSheet_(ss) {
  let sh = ss.getSheetByName(REQUESTS_SHEET);
  if (!sh) {
    sh = ss.insertSheet(REQUESTS_SHEET);
    sh.hideSheet();
    sh.appendRow(['requestId', 'row', 'createdAt', 'deleted', 'updatedAt']);
  }
  return sh;
}

/** requestId → {reqRow, sheetRow, deleted} */
function buildRequestMap_(reqs) {
  const map = {};
  if (reqs.getLastRow() <= 1) return map;
  const vals = reqs.getRange(2, 1, reqs.getLastRow() - 1, 4).getValues();
  for (let i = 0; i < vals.length; i++) {
    const id = String(vals[i][0] || '').trim();
    if (!id) continue;
    map[id] = {
      reqRow: i + 2,
      sheetRow: Number(vals[i][1]) || 0,
      deleted: vals[i][3] === true || String(vals[i][3]).toLowerCase() === 'true'
    };
  }
  return map;
}

/** Лимит Telegram и VK — 4096 символов. */
function clip_(t) { t = String(t || ''); return t.length > 3900 ? t.slice(0, 3890) + '\n…' : t; }

function clean_(v, max) { return String(v == null ? '' : v).replace(/[\r\n\t]+/g, ' ').trim().slice(0, max); }

function constantTimeEqual_(a, b) {
  if (!b || a.length !== b.length) return false;
  let r = 0;
  for (let i = 0; i < a.length; i++) r |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return r === 0;
}

function json_(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj)).setMimeType(ContentService.MimeType.JSON);
}

// ═════════════════════════ 13. POLLING-ТРИГГЕРЫ (VK И TELEGRAM) ═════════════════════════
function pollVkUpdates() {
  const token = vkToken_();
  if (!isConfigured_(token)) return;
  const props = PropertiesService.getScriptProperties();
  let groupId = props.getProperty('VK_GROUP_ID');
  if (!groupId) {
    const gResp = UrlFetchApp.fetch('https://api.vk.com/method/groups.getById?access_token=' + encodeURIComponent(token) + '&v=5.199', { muteHttpExceptions: true });
    const gj = JSON.parse(gResp.getContentText() || '{}');
    const g = (gj.response && gj.response.groups && gj.response.groups[0]) || (gj.response && gj.response[0]);
    if (!g || !g.id) throw new Error('VK groups.getById failed: ' + gResp.getContentText());
    groupId = String(g.id);
    props.setProperty('VK_GROUP_ID', groupId);
  }
  const cache = CacheService.getScriptCache();
  let lpInfo = null;
  try { const cached = cache.get('vk_lp_srv'); if (cached) lpInfo = JSON.parse(cached); } catch (e) {}
  if (!lpInfo || !lpInfo.server) {
    const lpResp = UrlFetchApp.fetch(
      'https://api.vk.com/method/groups.getLongPollServer?group_id=' + encodeURIComponent(groupId) +
      '&access_token=' + encodeURIComponent(token) + '&v=5.199',
      { muteHttpExceptions: true }
    );
    const lpj = JSON.parse(lpResp.getContentText() || '{}');
    if (!lpj.response || !lpj.response.server) throw new Error('VK getLongPollServer failed: ' + lpResp.getContentText());
    lpInfo = { server: lpj.response.server, key: lpj.response.key, ts: String(lpj.response.ts) };
    cache.put('vk_lp_srv', JSON.stringify(lpInfo), 1800);
  }
  const server = lpInfo.server;
  const key = lpInfo.key;
  let ts = props.getProperty('VK_LP_TS') || lpInfo.ts;
  // Умный режим: в покое 1 быстрый опрос (~2 сек, экономит квоту),
  // а если в последние 3 минуты был диалог — держим Long Poll 52 сек для мгновенных ответов!
  const lastAct = Number(props.getProperty('VK_LAST_ACTIVE')) || 0;
  let active = (Date.now() - lastAct) < 180000;
  let deadline = Date.now() + (active ? 52000 : 2000);
  do {
    const wait = active ? Math.min(25, Math.max(1, Math.floor((deadline - Date.now()) / 1000))) : 1;
    const resp = UrlFetchApp.fetch(server + '?act=a_check&key=' + encodeURIComponent(key) + '&ts=' + encodeURIComponent(ts) + '&wait=' + wait, { muteHttpExceptions: true });
    const data = JSON.parse(resp.getContentText() || '{}');
    if (data.failed) {
      if (data.failed === 1 && data.ts) { ts = String(data.ts); props.setProperty('VK_LP_TS', ts); continue; }
      props.deleteProperty('VK_LP_TS');
      return;
    }
    if (data.ts) { ts = String(data.ts); props.setProperty('VK_LP_TS', ts); }
    const updates = Array.isArray(data.updates) ? data.updates : [];
    if (updates.length > 0) {
      console.log('VK LongPoll updates:', updates.length, updates.map(function (u) { return u && u.type; }).join(','));
      props.setProperty('VK_LAST_ACTIVE', String(Date.now()));
      if (!active) { active = true; deadline = Date.now() + 50000; }
      for (let i = 0; i < updates.length; i++) {
        if (updates[i] && updates[i].type === 'message_new') handleVkUpdate_(updates[i]);
      }
    }
  } while (active && Date.now() < deadline);
}

function pollTelegramUpdates() {
  const token = tgToken_();
  if (!isConfigured_(token)) return;
  const props = PropertiesService.getScriptProperties();
  let offset = Number(props.getProperty('TG_POLL_OFFSET')) || 0;
  const deadline = Date.now() + 48000;
  while (Date.now() < deadline) {
    const timeout = Math.min(25, Math.max(1, Math.floor((deadline - Date.now()) / 1000)));
    const url = 'https://api.telegram.org/bot' + token + '/getUpdates?timeout=' + timeout +
      '&allowed_updates=' + encodeURIComponent('["message","callback_query"]') +
      (offset ? '&offset=' + offset : '');
    const resp = UrlFetchApp.fetch(url, { muteHttpExceptions: true });
    const data = JSON.parse(resp.getContentText() || '{}');
    if (!data.ok) {
      // Если был установлен webhook, getUpdates вернёт 409 — снимаем webhook и выходим
      if (data.error_code === 409) UrlFetchApp.fetch('https://api.telegram.org/bot' + token + '/deleteWebhook', { muteHttpExceptions: true });
      break;
    }
    const updates = Array.isArray(data.result) ? data.result : [];
    for (let i = 0; i < updates.length; i++) {
      const u = updates[i];
      if (u && u.update_id >= offset) {
        offset = u.update_id + 1;
        props.setProperty('TG_POLL_OFFSET', String(offset));
      }
      handleTelegramUpdate_(u);
    }
  }
}

// ═════════════════════════ КРАСИВЫЙ ШАБЛОН ТАБЛИЦЫ + СВОДКА ПО КАТЕГОРИЯМ ═════════════════════════
/**
 * Запустите 1 раз из редактора Apps Script (выбрать setupBeautifulTemplate → ▶ Выполнить):
 * 1) Красиво оформляет лист «Операции» (шапка, ширины, форматы, зебра, подсветка Расход/Доход).
 * 2) Создаёт/обновляет живой лист «📊 Сводка по категориям» с автоматическими формулами SUMIFS.
 */
function setupBeautifulTemplate() {
  const ss = openSpreadsheet_();
  let opSheet = ss.getSheetByName(OPERATIONS_SHEET);
  if (!opSheet) opSheet = ss.insertSheet(OPERATIONS_SHEET);

  // 1. Оформление листа «Операции»
  const headers = [['Дата', 'Сумма', 'Тип', 'Категория', 'Комментарий', 'Счёт', 'Кто', 'Счёт списания', 'Счёт зачисления']];
  opSheet.getRange(1, 1, 1, 9).setValues(headers)
    .setBackground('#1E293B').setFontColor('#FFFFFF').setFontWeight('bold')
    .setHorizontalAlignment('center').setVerticalAlignment('middle');
  opSheet.setRowHeight(1, 32);
  opSheet.setFrozenRows(1);

  const widths = [110, 115, 95, 165, 240, 120, 100, 125, 125];
  for (let i = 0; i < widths.length; i++) opSheet.setColumnWidth(i + 1, widths[i]);

  const maxRows = Math.max(opSheet.getMaxRows(), 500);
  opSheet.getRange(2, 1, maxRows - 1, 1).setNumberFormat('yyyy-mm-dd').setHorizontalAlignment('center');
  opSheet.getRange(2, 2, maxRows - 1, 1).setNumberFormat('#,##0" ₽"').setHorizontalAlignment('right');

  // Условное форматирование: Расход — мягкий красный, Доход — мягкий зелёный
  const typeRange = opSheet.getRange(2, 3, maxRows - 1, 1);
  const rules = [
    SpreadsheetApp.newConditionalFormatRule()
      .whenTextEqualTo('Расход').setBackground('#FEE2E2').setFontColor('#991B1B').setRanges([typeRange]).build(),
    SpreadsheetApp.newConditionalFormatRule()
      .whenTextEqualTo('Доход').setBackground('#DCFCE7').setFontColor('#166534').setRanges([typeRange]).build(),
    SpreadsheetApp.newConditionalFormatRule()
      .whenTextEqualTo('Перевод').setBackground('#E0F2FE').setFontColor('#075985').setRanges([typeRange]).build()
  ];
  opSheet.setConditionalFormatRules(rules);

  // 2. Живой лист «📊 Сводка по категориям»
  const dashName = '📊 Сводка по категориям';
  let dash = ss.getSheetByName(dashName);
  if (!dash) dash = ss.insertSheet(dashName, 0);
  dash.clear();
  dash.setHiddenGridlines(true);

  const locale = String(ss.getSpreadsheetLocale() || 'ru_RU').toLowerCase();
  const sep = (locale.indexOf('en_') === 0 || locale === 'en') ? ',' : ';';

  dash.getRange('A1:D1').merge().setValue('💰 Семейный бюджет — Сводка по категориям')
    .setBackground('#0F172A').setFontColor('#FFFFFF').setFontSize(14).setFontWeight('bold')
    .setVerticalAlignment('middle');
  dash.setRowHeight(1, 40);

  // Карточки итогов (живые формулы)
  dash.getRange('A3:C3').setValues([['📈 Всего доходов', '📉 Всего расходов', '💎 Баланс']])
    .setBackground('#F1F5F9').setFontColor('#475569').setFontWeight('bold').setHorizontalAlignment('center');
  dash.getRange('A4:C4').setFormulas([[
    '=SUMIF(Операции!C:C' + sep + '"Доход"' + sep + 'Операции!B:B)',
    '=SUMIF(Операции!C:C' + sep + '"Расход"' + sep + 'Операции!B:B)',
    '=A4-B4'
  ]]).setNumberFormat('#,##0" ₽"').setFontSize(13).setFontWeight('bold').setHorizontalAlignment('center');
  dash.getRange('A4').setBackground('#DCFCE7').setFontColor('#166534');
  dash.getRange('B4').setBackground('#FEE2E2').setFontColor('#991B1B');
  dash.getRange('C4').setBackground('#E0F2FE').setFontColor('#075985');
  dash.setRowHeight(4, 34);

  // Таблица по категориям
  dash.getRange('A6:D6').setValues([['Категория', 'Потрачено всего', 'Доля', 'Операций']])
    .setBackground('#1E293B').setFontColor('#FFFFFF').setFontWeight('bold').setHorizontalAlignment('center');
  dash.setRowHeight(6, 30);

  // Собираем все категории из листа Операции + актуальный базовый список приложения
  const baseCats = [
    'Продукты', 'Аренда квартиры', 'Кредит', 'Сплит и рассрочки', 'Транспорт',
    'Кафе и рестораны', 'Кофейни и пекарни', 'Связь и интернет', 'Коммунальные платежи',
    'Здоровье', 'Одежда и обувь', 'Маркетплейсы', 'Траты на ребёнка',
    'Развлечения', 'Дом и быт', 'Подарки', 'Прочие расходы'
  ];
  const seen = {};
  const cats = [];
  for (let i = 0; i < baseCats.length; i++) { seen[baseCats[i]] = true; cats.push(baseCats[i]); }
  if (opSheet.getLastRow() > 1) {
    const cVals = opSheet.getRange(2, 4, opSheet.getLastRow() - 1, 1).getValues();
    for (let i = 0; i < cVals.length; i++) {
      const c = String(cVals[i][0] || '').trim();
      if (c && !seen[c]) { seen[c] = true; cats.push(c); }
    }
  }

  const rows = [];
  for (let i = 0; i < cats.length; i++) {
    const r = 7 + i;
    rows.push([
      cats[i],
      '=SUMIFS(Операции!$B:$B' + sep + 'Операции!$C:$C' + sep + '"Расход"' + sep + 'Операции!$D:$D' + sep + 'A' + r + ')',
      '=IF($B$4>0' + sep + 'B' + r + '/$B$4' + sep + '0)',
      '=COUNTIFS(Операции!$C:$C' + sep + '"Расход"' + sep + 'Операции!$D:$D' + sep + 'A' + r + ')'
    ]);
  }
  if (rows.length > 0) {
    const tbl = dash.getRange(7, 1, rows.length, 4);
    tbl.setValues(rows);
    dash.getRange(7, 2, rows.length, 1).setNumberFormat('#,##0" ₽"').setHorizontalAlignment('right');
    dash.getRange(7, 3, rows.length, 1).setNumberFormat('0.0%').setHorizontalAlignment('center');
    dash.getRange(7, 4, rows.length, 1).setNumberFormat('0').setHorizontalAlignment('center');
    for (let i = 0; i < rows.length; i++) {
      dash.getRange(7 + i, 1, 1, 4).setBackground(i % 2 === 0 ? '#FFFFFF' : '#F8FAFC');
    }
    tbl.setBorder(true, true, true, true, true, true, '#CBD5E1', SpreadsheetApp.BorderStyle.SOLID);
  }

  dash.setColumnWidth(1, 210);
  dash.setColumnWidth(2, 150);
  dash.setColumnWidth(3, 95);
  dash.setColumnWidth(4, 100);
}

// ═════════════════════════ УТРЕННЯЯ СВОДКА ДЛЯ ОБОИХ (08:30–09:00) ═════════════════════════
/**
 * Настраивает ежедневные триггеры:
 * - Утренняя сводка в ~08:30 (sendMorningDigest)
 * - Вечерняя сводка и пожелания в ~21:00 (sendEveningDigest)
 * Запустите 1 раз из редактора Apps Script: выбрать setupMorningDigestTrigger → ▶ Выполнить.
 */
function setupMorningDigestTrigger() {
  const managed = {
    sendMorningDigest: true,
    cleanupMorningDigest: true,
    sendEveningDigest: true,
    cleanupEveningDigest: true
  };
  const triggers = ScriptApp.getProjectTriggers();
  for (let i = 0; i < triggers.length; i++) {
    if (managed[triggers[i].getHandlerFunction()]) {
      ScriptApp.deleteTrigger(triggers[i]);
    }
  }
  ScriptApp.newTrigger('sendMorningDigest').timeBased().everyDays(1).atHour(8).nearMinute(0).create();
  ScriptApp.newTrigger('cleanupEveningDigest').timeBased().everyDays(1).atHour(9).nearMinute(0).create();
  ScriptApp.newTrigger('cleanupMorningDigest').timeBased().everyDays(1).atHour(18).nearMinute(0).create();
  ScriptApp.newTrigger('sendEveningDigest').timeBased().everyDays(1).atHour(21).nearMinute(0).create();
}

function deleteDigestMessages_(propKey) {
  const token = vkToken_();
  if (!isConfigured_(token)) return;
  const props = PropertiesService.getScriptProperties();
  const raw = props.getProperty(propKey);
  if (!raw) return;
  props.deleteProperty(propKey);
  let list = [];
  try { list = JSON.parse(raw) || []; } catch (e) { return; }
  for (let i = 0; i < list.length; i++) {
    const it = list[i];
    if (!it || !it.peerId || !it.cmid) continue;
    UrlFetchApp.fetch('https://api.vk.com/method/messages.delete', {
      method: 'post',
      payload: {
        peer_id: String(it.peerId),
        cmids: String(it.cmid),
        delete_for_all: '1',
        access_token: token,
        v: '5.199'
      },
      muteHttpExceptions: true
    });
  }
}

/** Удаляет утреннюю сводку в 18:00 этого же дня. */
function cleanupMorningDigest() {
  deleteDigestMessages_('MORNING_DIGEST_IDS');
}

/** Удаляет вчерашнюю вечернюю сводку в 09:00 следующего дня. */
function cleanupEveningDigest() {
  deleteDigestMessages_('EVENING_DIGEST_IDS');
}

/**
 * Утреннее уведомление для Антона и Даши в VK:
 * - сколько уже потрачено за месяц и сколько осталось до лимита (и в день),
 * - ближайшие обязательные платежи в следующие 3 дня.
 */
function sendMorningDigest() {
  const ss = openSpreadsheet_();
  const tz = ss.getSpreadsheetTimeZone() || 'Europe/Moscow';
  const now = new Date();
  const todayStr = Utilities.formatDate(now, tz, 'yyyy-MM-dd');
  const dayOfMonth = Number(todayStr.slice(8, 10));
  const year = Number(todayStr.slice(0, 4));
  const month = Number(todayStr.slice(5, 7));
  const daysInMonth = new Date(year, month, 0).getDate();
  const daysLeft = Math.max(1, daysInMonth - dayOfMonth + 1);

  const ops = readOps_(ss, tz, prevMonthStart_(todayStr));
  const st = computeStats_(ops, PEOPLE.anton, todayStr);

  // Единая формула свободного бюджета без двойного вычитания обязательных платежей
  const props = PropertiesService.getScriptProperties();
  const budget = computeMonthBudgetInfo_(st, props);
  const remaining = budget.remaining;
  const perDay = remaining > 0 ? Math.floor(remaining / daysLeft) : 0;

  // Ближайшие обязательные платежи (в следующие 3 дня или в активном окне оплаты, если ещё не оплачены)
  const upcomingBills = [
    { name: 'Аренда квартиры', day: 10, endDay: 15, cat: 'Аренда квартиры' },
    { name: 'Связь и интернет', day: 10, endDay: 0, cat: 'Связь и интернет' },
    { name: 'Коммунальные платежи', day: 15, endDay: 0, cat: 'Коммунальные платежи' },
    { name: 'Кредит', day: 25, endDay: 0, cat: 'Кредит' }
  ].filter(function (b) {
    const paidAlready = (st.cats[b.cat] || 0) > 0;
    if (paidAlready) return false;
    if (b.endDay && b.endDay > b.day) {
      return dayOfMonth >= (b.day - 2) && dayOfMonth <= b.endDay;
    }
    const diff = b.day - dayOfMonth;
    return diff >= 0 && diff <= 3;
  });

  const sentMorning = [];
  const recipients = [PEOPLE.anton, PEOPLE.dasha];
  for (let i = 0; i < recipients.length; i++) {
    const who = recipients[i];
    if (!who || !who.vk) continue;
    const lines = [];
    lines.push('☀️ Доброе утро, ' + who.nick + '!');
    lines.push('');
    lines.push(
      budget.mandatorySpent > 0
        ? ('💰 Потрачено в этом месяце: ' + fmt_(st.monthFam) + ' (свободные: ' + fmt_(budget.freeSpent) + ')')
        : ('💰 Потрачено в этом месяце: ' + fmt_(st.monthFam))
    );
    if (remaining >= 0) {
      lines.push('✅ Осталось по плану: ' + fmt_(remaining) + ' (≈ ' + fmt_(perDay) + '/день на ' + daysLeft + ' дн.)');
    } else {
      lines.push('⚠️ План превышен на ' + fmt_(-remaining) + ' — держим темп поспокойнее!');
    }
    if (upcomingBills.length > 0) {
      lines.push('');
      lines.push('🔔 Ближайшие обязательные платежи:');
      for (let j = 0; j < upcomingBills.length; j++) {
        const b = upcomingBills[j];
        const when = (b.endDay && b.endDay > b.day)
          ? ('с ' + b.day + ' по ' + b.endDay + '-е число')
          : (b.day === dayOfMonth ? 'сегодня' : ('до ' + b.day + '-го числа'));
        lines.push('• ' + b.name + ' — ' + when);
      }
    } else {
      lines.push('');
      lines.push('✨ Ближайших обязательных платежей в следующие 3 дня нет. Хорошего дня!');
    }
    if (typeof sendVk_ === 'function') {
      const cmid = sendVk_(who.vk, lines.join('\n'));
      if (cmid) sentMorning.push({ peerId: who.vk, cmid: cmid });
    }
  }
  if (sentMorning.length) props.setProperty('MORNING_DIGEST_IDS', JSON.stringify(sentMorning));
}

/**
 * Вечерняя сводка и пожелания для Антона и Даши в VK (~21:00):
 * - итоги трат за сегодня (или похвала за день без трат),
 * - остаток по плану на месяц,
 * - тёплое вечернее пожелание.
 */
function sendEveningDigest() {
  const ss = openSpreadsheet_();
  const tz = ss.getSpreadsheetTimeZone() || 'Europe/Moscow';
  const now = new Date();
  const todayStr = Utilities.formatDate(now, tz, 'yyyy-MM-dd');
  const dayOfMonth = Number(todayStr.slice(8, 10));
  const year = Number(todayStr.slice(0, 4));
  const month = Number(todayStr.slice(5, 7));
  const daysInMonth = new Date(year, month, 0).getDate();
  const daysLeft = Math.max(1, daysInMonth - dayOfMonth);

  const ops = readOps_(ss, tz, prevMonthStart_(todayStr));
  const props = PropertiesService.getScriptProperties();

  const wishesAnton = [
    'Спокойного вечера и хорошего отдыха! 🌙',
    'Отличный день позади — пора перезагрузиться и отдохнуть 🛋️',
    'Хорошего вечера! Завтра новый день и новые победы ✨',
    'Уютного вечера вам обоим! Не забудь отдохнуть 🌙'
  ];
  const wishesDasha = [
    'Уютного и тёплого вечера! Отдохни как следует 🌙✨',
    'Спокойной ночи и сладких снов! Ты сегодня умница 💛',
    'Тёплого вечера, чашечку чая и полного отдыха 🍵🌙',
    'Пусть вечер будет лёгким и приятным! Хорошего отдыха ✨'
  ];

  const sentEvening = [];
  const recipients = [PEOPLE.anton, PEOPLE.dasha];
  for (let i = 0; i < recipients.length; i++) {
    const who = recipients[i];
    if (!who || !who.vk) continue;
    const st = computeStats_(ops, who, todayStr);
    const budget = computeMonthBudgetInfo_(st, props);
    const remaining = budget.remaining;
    const wishes = who.key === 'dasha' ? wishesDasha : wishesAnton;
    const wish = wishes[dayOfMonth % wishes.length];

    const lines = [];
    lines.push('🌙 Вечерняя сводка, ' + who.nick + '!');
    lines.push('');
    if (st.dayFam > 0) {
      lines.push('🧾 Сегодня потрачено: ' + fmt_(st.dayFam) + ' (из них твои: ' + fmt_(st.daySum) + ')');
    } else {
      lines.push('🎉 Сегодня вообще без трат — отличный результат!');
    }
    if (remaining >= 0) {
      lines.push('💰 Осталось по плану: ' + fmt_(remaining) + ' (на ' + daysLeft + ' дн.)');
    } else {
      lines.push('⚠️ План превышен на ' + fmt_(-remaining));
    }
    lines.push('');
    lines.push(wish);

    if (typeof sendVk_ === 'function') {
      const cmid = sendVk_(who.vk, lines.join('\n'));
      if (cmid) sentEvening.push({ peerId: who.vk, cmid: cmid });
    }
  }
  if (sentEvening.length) props.setProperty('EVENING_DIGEST_IDS', JSON.stringify(sentEvening));
}




/**
 * Разовая очистка 100% дублей в листе «Операции» (одинаковые дата, сумма, тип, категория, комментарий, кто).
 * Очищает содержимое лишних строк под блокировкой и записывает tombstone в _API_Requests для синхронизации с Android.
 */
function removeDuplicates() {
  withLock_(25, function () {
    const ss = openSpreadsheet_();
    const sh = ss.getSheetByName(OPERATIONS_SHEET);
    if (!sh || sh.getLastRow() < 3) return;
    const reqs = getRequestsSheet_(ss);
    const rowToReq = {};
    if (reqs.getLastRow() > 1) {
      const rv = reqs.getRange(2, 1, reqs.getLastRow() - 1, 4).getValues();
      for (let i = 0; i < rv.length; i++) {
        const sheetRow = Number(rv[i][1]) || 0;
        const isDel = rv[i][3] === true || String(rv[i][3]).toLowerCase() === 'true';
        if (sheetRow > 1 && !isDel) {
          rowToReq[sheetRow] = { reqRow: i + 2, id: String(rv[i][0] || '').trim() };
        }
      }
    }
    const tz = ss.getSpreadsheetTimeZone() || 'Europe/Moscow';
    const lastRow = sh.getLastRow();
    const vals = sh.getRange(2, 1, lastRow - 1, 9).getValues();
    const seen = {};
    const nowMs = Date.now();
    const newTombstones = [];
    let removed = 0;
    for (let i = 0; i < vals.length; i++) {
      const r = vals[i];
      if (!r[0] || !r[1]) continue;
      const ds = r[0] instanceof Date ? Utilities.formatDate(r[0], tz, 'yyyy-MM-dd') : String(r[0]).slice(0, 10);
      const key = [ds, Number(r[1]).toFixed(2), String(r[2] || '').trim(), String(r[3] || '').trim(), String(r[4] || '').trim(), String(r[6] || '').trim()].join('|');
      if (seen[key]) {
        const rowNum = i + 2;
        sh.getRange(rowNum, 1, 1, 9).clearContent();
        const existingReq = rowToReq[rowNum];
        if (existingReq) {
          reqs.getRange(existingReq.reqRow, 3, 1, 3).setValues([[new Date(nowMs), true, nowMs]]);
        } else {
          newTombstones.push(['row-' + rowNum, rowNum, new Date(nowMs), true, nowMs]);
        }
        removed++;
      } else {
        seen[key] = true;
      }
    }
    if (newTombstones.length > 0) {
      reqs.getRange(reqs.getLastRow() + 1, 1, newTombstones.length, 5).setValues(newTombstones);
    }
    Logger.log('Удалено дублей: ' + removed);
  });
}
