// Автоматические тесты всех 24 сценариев из технического задания (node --test)
import test from 'node:test';
import assert from 'node:assert/strict';
import { createRequire } from 'node:module';
import { MemoryStorage } from '../storage.mjs';
import { signUserToken, verifyUserToken } from '../auth.mjs';
import { loadConfig } from '../config.mjs';
import { renderShopHtml } from '../shop-ui.mjs';
import { PRODUCT_CATALOG, BASIC_WEEKLY_PACK } from '../catalog.mjs';
import { normalizeItem } from '../shopping-service.mjs';

const require = createRequire(import.meta.url);
const { createApp, buildChecklistPayload, userNameById } = require('../index.js');

const TEST_ENV = {
  VK_TOKEN: 'test_vk_token',
  VK_SECRET: 'test_secret_123',
  VK_CONFIRMATION: 'confirm_abc',
  PUBLIC_FUNCTION_URL: 'https://functions.yandexcloud.net/testfunc',
  APP_SIGNING_SECRET: 'super_signing_secret_xyz',
  USER_A_VK_ID: '1001',
  USER_A_NAME: 'Антон',
  USER_B_VK_ID: '2002',
  USER_B_NAME: 'Даша',
  STORAGE_BACKEND: 'memory'
};

function makeMockFetch({ vkFail = false } = {}) {
  const calls = [];
  const fetchImpl = async (url, opts) => {
    calls.push({ url, body: opts && opts.body ? String(opts.body) : '' });
    if (vkFail) {
      return { ok: false, status: 503, json: async () => ({ error: { error_code: 10, error_msg: 'Internal server error' } }) };
    }
    return {
      ok: true,
      status: 200,
      json: async () => ({ response: [{ peer_id: 1001, message_id: 42, conversation_message_id: 77 }] })
    };
  };
  return { fetchImpl, calls };
}

test('1-5. Создание списка, добавление товаров, изменение количества, удаление, свои позиции', async () => {
  const storage = new MemoryStorage();
  const app = await createApp(TEST_ENV, { storage });

  const added = await app.service.addItem(2002, { name: 'Молоко', qty: '1 л' });
  assert.equal(added.ok, true);
  assert.ok(added.item.id);

  const custom = await app.service.addItem(2002, { name: 'Свой товар <script>alert(1)</script>', qty: '2 шт' });
  assert.equal(custom.ok, true);

  const upd = await app.service.updateItemQty(2002, added.item.id, '2 л');
  assert.equal(upd.item.qty, '2 л');

  const rem = await app.service.removeItem(2002, custom.item.id);
  assert.equal(rem.ok, true);

  const st = await app.service.getState();
  assert.equal(st.activeList.items.length, 1);
  assert.equal(st.activeList.items[0].qty, '2 л');
});

test('6-9. Отправка списка партнёру, получение в VK, отметка купленным, синхронизация у автора', async () => {
  const storage = new MemoryStorage();
  const { fetchImpl, calls } = makeMockFetch();
  const app = await createApp(TEST_ENV, { storage, fetchImpl });
  const cfg = loadConfig(TEST_ENV);
  const tokenDasha = signUserToken(cfg, 2002);
  const tokenAnton = signUserToken(cfg, 1001);

  await app.service.addItem(2002, { name: 'Хлеб', qty: '1 шт' });
  const itemId = (await app.service.getState()).activeList.items[0].id;

  // Даша отправляет список Антону через API
  const sendResp = await app.handleHttp({
    httpMethod: 'POST',
    queryStringParameters: { api: 'shop' },
    headers: { authorization: `Bearer ${tokenDasha}` },
    body: JSON.stringify({ action: 'send' })
  });
  assert.equal(sendResp.statusCode, 200);
  assert.ok(calls.some(c => c.url.includes('messages.send') && c.body.includes('peer_ids=1001')));

  // Антон отмечает товар купленным по ID через VK callback
  const cbResp = await app.handleHttp({
    httpMethod: 'POST',
    body: JSON.stringify({
      type: 'message_event',
      secret: TEST_ENV.VK_SECRET,
      event_id: 'ev-buy-1',
      object: { user_id: 1001, peer_id: 1001, event_id: 'ev-buy-1', conversation_message_id: 77, payload: { shop: `buy:${itemId}` } }
    })
  });
  assert.equal(cbResp.statusCode, 200);

  // Даша опрашивает API и видит статус bought
  const pollResp = await app.handleHttp({
    httpMethod: 'GET',
    queryStringParameters: { api: 'shop' },
    headers: { authorization: `Bearer ${tokenDasha}` }
  });
  const data = JSON.parse(pollResp.body);
  assert.equal(data.items[0].status, 'bought');
  assert.ok(tokenAnton.length > 10);
});

test('10-11. Конкурентное изменение одного товара (status + qty) и удаление во время отметки', async () => {
  const storage = new MemoryStorage();
  const app = await createApp(TEST_ENV, { storage });
  const { item } = await app.service.addItem(2002, { name: 'Яблоки', qty: '1 кг' });
  const baseVersion = (await app.service.getState()).version;

  // Антон отмечает товар купленным на сервере
  await app.service.toggleBought(1001, item.id);

  // Даша одновременно отправляет изменение количества на основе старой версии (status ещё pending, но qtyUpdatedAt новее)
  const res = await app.service.syncFromClient(2002, {
    baseVersion,
    items: [{ ...item, qty: '3 кг', qtyUpdatedAt: Date.now() + 50, status: 'pending', statusUpdatedAt: item.statusUpdatedAt - 10 }]
  });
  assert.equal(res.ok, true);
  const merged = res.state.activeList.items.find(i => i.id === item.id);
  assert.equal(merged.qty, '3 кг', 'Изменение количества Даши сохранилось');
  assert.equal(merged.status, 'bought', 'Отметка покупки Антона НЕ затёрлась!');

  // Удаление товара и попытка отметить уже удалённый (устаревшая кнопка VK)
  await app.service.removeItem(2002, item.id);
  const stale = await app.service.toggleBought(1001, item.id);
  assert.equal(stale.notFound, true);
});

test('12-16. Перезапуск функции, недоступность хранилища, недоступность VK API, дубль Callback API', async () => {
  const storage = new MemoryStorage();
  const app1 = await createApp(TEST_ENV, { storage });
  await app1.service.addItem(2002, { name: 'Сыр', qty: '1 уп' });

  // Симуляция перезапуска функции (новый инстанс приложения с тем же постоянным хранилищем)
  const app2 = await createApp(TEST_ENV, { storage });
  const stAfterRestart = await app2.service.getState();
  assert.equal(stAfterRestart.activeList.items.length, 1);

  // Временная недоступность хранилища
  storage.unavailable = true;
  await assert.rejects(() => app2.service.getState(), /unavailable/);
  storage.unavailable = false;

  // Недоступность VK API: send возвращает 502 (НЕ ok: true!) и ставит в PendingNotifications
  const { fetchImpl: failFetch } = makeMockFetch({ vkFail: true });
  const appFail = await createApp(TEST_ENV, { storage, fetchImpl: failFetch });
  const tokenDasha = signUserToken(loadConfig(TEST_ENV), 2002);
  const failResp = await appFail.handleHttp({
    httpMethod: 'POST',
    queryStringParameters: { api: 'shop' },
    headers: { authorization: `Bearer ${tokenDasha}` },
    body: JSON.stringify({ action: 'send' })
  });
  assert.equal(failResp.statusCode, 502);
  assert.equal((await appFail.service.getState()).pendingNotifications.length, 1);

  // Повторное событие Callback API с тем же event_id не обрабатывается дважды
  const d1 = await app2.service.markEventProcessed('dup-ev-999');
  const d2 = await app2.service.markEventProcessed('dup-ev-999');
  assert.equal(d1.duplicate, false);
  assert.equal(d2.duplicate, true);
});

test('17-24. Очистка, новый список, история, безопасность (3-й пользователь, подмена ID, XSS)', async () => {
  const storage = new MemoryStorage();
  const { fetchImpl } = makeMockFetch();
  const app = await createApp(TEST_ENV, { storage, fetchImpl });
  const cfg = loadConfig(TEST_ENV);

  // Попытка доступа без токена / третьего пользователя / поддельного токена
  const unauthPage = await app.handleHttp({ httpMethod: 'GET', queryStringParameters: { page: 'shop', t: 'fake.123.sig' } });
  assert.equal(unauthPage.statusCode, 403);

  const unauthApi = await app.handleHttp({ httpMethod: 'GET', queryStringParameters: { api: 'shop' } });
  assert.equal(unauthApi.statusCode, 401);

  const thirdUserToken = signUserToken(cfg, 999999);
  assert.equal(verifyUserToken(cfg, thirdUserToken), null);

  // XSS-экранирование в renderShopHtml
  await app.service.addItem(2002, { name: '</script><img src=x onerror=alert(1)>', qty: '1' });
  const html = renderShopHtml({
    catalog: PRODUCT_CATALOG,
    basicPack: BASIC_WEEKLY_PACK,
    initialState: await app.service.getState(),
    userToken: signUserToken(cfg, 2002),
    userName: 'Даша',
    partnerName: 'Антон'
  });
  assert.equal(html.includes('</script><img'), false, 'HTML injection экранирован');

  // Проверка синтаксиса встроенного JS в shop-ui.mjs
  const scriptMatch = html.match(/<script>([\s\S]*?)<\/script>/);
  assert.ok(scriptMatch);
  new Function(scriptMatch[1]);

  // Завершение, очистка и восстановление прошлого списка из истории
  await app.service.prepareSend(2002);
  await app.service.clearList(2002);
  assert.equal((await app.service.getState()).activeList.items.length, 0);

  const rep = await app.service.repeatLastList(2002);
  assert.equal(rep.state.activeList.items.length, 1);
  assert.ok(rep.state.history.length >= 4);
});

test('25. userNameById читает allowedUsers, completed сохраняет кнопку «Всё купил», normalizeItem сохраняет category', () => {
  const cfg = loadConfig(TEST_ENV);
  assert.equal(userNameById(cfg, 1001), 'Антон');
  assert.equal(userNameById(cfg, 2002), 'Даша');
  assert.equal(userNameById(cfg, 9999), 'Партнёр');

  const norm = normalizeItem({ name: 'Молоко', qty: '1 л', category: 'dairy' }, 2002, cfg);
  assert.equal(norm.category, 'dairy');

  const checklist = buildChecklistPayload(
    { status: 'completed', items: [{ id: 'i1', name: 'Молоко', qty: '1 л', status: 'bought' }] },
    cfg,
    { signUserToken },
    1001
  );
  const allLabels = checklist.keyboard.buttons.flat().map(b => b.action && b.action.label);
  assert.ok(allLabels.includes('✅ Всё купил'), 'При статусе completed должна оставаться кнопка «Всё купил»');
});

test('26. /статус шлёт POST getSummary без токена в URL, а таймер доставляет pendingNotifications по targetVkId', async () => {
  const storage = new MemoryStorage();
  const calls = [];
  const fetchImpl = async (url, opts = {}) => {
    calls.push({ url: String(url), method: opts.method || 'GET', body: opts.body ? String(opts.body) : '' });
    if (String(url).includes('script.google.com')) {
      return {
        ok: true,
        status: 200,
        json: async () => ({ ok: true, today: '2026-05-10', remaining: 54321 })
      };
    }
    return {
      ok: true,
      status: 200,
      json: async () => ({ response: [{ peer_id: 1001, message_id: 55, conversation_message_id: 88 }] })
    };
  };
  const envWithGas = {
    ...TEST_ENV,
    GAS_URL: 'https://script.google.com/macros/s/test-deploy/exec',
    GAS_TOKEN: 'secret_gas_tok_999'
  };
  const app = await createApp(envWithGas, { storage, fetchImpl });

  const statusResp = await app.handleHttp({
    httpMethod: 'POST',
    body: JSON.stringify({
      type: 'message_new',
      secret: TEST_ENV.VK_SECRET,
      event_id: 'ev-status-1',
      object: { message: { from_id: 1001, peer_id: 1001, text: '/статус' } }
    })
  });
  assert.equal(statusResp.statusCode, 200);
  const gasCall = calls.find(c => c.url.includes('script.google.com'));
  assert.ok(gasCall, 'Запрос к GAS getSummary выполнен');
  assert.equal(gasCall.method, 'POST');
  assert.equal(gasCall.url.includes('secret_gas_tok_999'), false, 'Токен не должен утекать в query URL');
  assert.ok(gasCall.body.includes('"action":"getSummary"'));
  assert.ok(gasCall.body.includes('"token":"secret_gas_tok_999"'));
  assert.ok(calls.some(c => c.url.includes('messages.send') && c.body.includes('54321')));

  // Проверяем ретрай уведомлений с реальным полем targetVkId из enqueueNotification
  await app.service.enqueueNotification(2002, 'Тестовое отложенное уведомление');
  assert.equal((await app.service.getState()).pendingNotifications.length, 1);
  const retryRes = await app.processPendingNotifications();
  assert.equal(retryRes.checked, 1);
  assert.equal(retryRes.delivered, 1);
  assert.equal((await app.service.getState()).pendingNotifications.length, 0);
  assert.ok(calls.some(c => c.url.includes('messages.send') && c.body.includes('peer_ids=2002')));
});
