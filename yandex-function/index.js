// Адаптер для Yandex Cloud Functions (Node.js 22)
// В редакторе Yandex Cloud Functions:
// 1. Создайте файлы: index.js, worker.js, shop-ui.js (скопируйте worker.js и shop-ui.js из папки cloudflare-worker/)
//    ИЛИ используйте точку входа: index.handler
// 2. В переменных окружения добавьте: VK_TOKEN = <ваш ключ доступа сообщества VK>
// 3. Во вкладке «Обзор» включите переключатель «Публичная функция»
// 4. Ссылку для вызова (https://functions.yandexcloud.net/...) вставьте в VK Callback API -> Адрес.

import worker from './worker.js';

export async function handler(event, context) {
  const method = (event.httpMethod || 'GET').toUpperCase();
  const q = event.queryStringParameters || {};
  const host = (event.headers && (event.headers.Host || event.headers.host)) || 'functions.yandexcloud.net';
  const funcId = (context && context.functionName) || '';
  const basePath = funcId ? `/${funcId}` : '';

  // В Yandex Cloud Functions один URL — используем ?page=shop и ?api=shop
  let path = '/';
  if (q.page === 'shop') path = '/shop';
  else if (q.api === 'shop') path = '/api/shop';

  const qs = new URLSearchParams(q).toString();
  const url = `https://${host}${path}${qs ? '?' + qs : ''}`;

  const body = event.body
    ? (event.isBase64Encoded ? Buffer.from(event.body, 'base64').toString('utf8') : event.body)
    : undefined;

  const req = new Request(url, {
    method,
    headers: event.headers || {},
    body: method === 'GET' || method === 'HEAD' ? undefined : body
  });

  const pending = [];
  const ctx = { waitUntil: (p) => pending.push(p) };
  const env = {
    VK_TOKEN: process.env.VK_TOKEN || '',
    VK_SECRET: process.env.VK_SECRET || '',
    YC_FUNC_URL: `https://${host}${basePath}`
  };

  const resp = await worker.fetch(req, env, ctx);
  if (pending.length) await Promise.allSettled(pending);

  const text = await resp.text();
  const headers = {};
  resp.headers.forEach((v, k) => { headers[k] = v; });

  return {
    statusCode: resp.status,
    headers,
    body: text
  };
}
