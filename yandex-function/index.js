// Адаптер для Yandex Cloud Functions (Node.js 22, CommonJS entry: index.handler)
let workerPromise = null;

module.exports.handler = async function (event, context) {
  if (!workerPromise) workerPromise = import('./worker.mjs');
  const { default: worker } = await workerPromise;

  const method = (event.httpMethod || 'GET').toUpperCase();
  const q = event.queryStringParameters || {};
  const host = (event.headers && (event.headers.Host || event.headers.host)) || 'functions.yandexcloud.net';
  const funcId = (context && context.functionName) || '';
  const basePath = funcId ? `/${funcId}` : '';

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
    YC_FUNC_URL: `https://functions.yandexcloud.net/${funcId || 'd4edva9rhuc7mcsqvaqg'}`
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
};
