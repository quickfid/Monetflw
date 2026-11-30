// Авторизация строго двух разрешённых пользователей, HMAC-подпись ссылок/сессий и rate limiting
import crypto from 'node:crypto';

const RATE_BUCKETS = new Map();

export function constantTimeEqual(a, b) {
  const ba = Buffer.from(String(a || ''), 'utf8');
  const bb = Buffer.from(String(b || ''), 'utf8');
  if (ba.length !== bb.length) return false;
  return crypto.timingSafeEqual(ba, bb);
}

export function isAllowedUser(cfg, vkId) {
  const id = Number(vkId);
  return Number.isInteger(id) && id > 0 && cfg.allowedUsers.has(id);
}

/** Генерирует подписанный HMAC-SHA256 токен для доступа к /shop и /api/shop. */
export function signUserToken(cfg, vkId, ttlSec = 7 * 24 * 3600) {
  if (!cfg.appSigningSecret) throw new Error('APP_SIGNING_SECRET is not configured');
  const exp = Math.floor(Date.now() / 1000) + ttlSec;
  const payload = `${vkId}.${exp}`;
  const sig = crypto.createHmac('sha256', cfg.appSigningSecret).update(payload).digest('base64url');
  return `${payload}.${sig}`;
}

/** Проверяет подписанный токен и принадлежность пользователя к allowlist из 2 человек. */
export function verifyUserToken(cfg, token) {
  if (!token || typeof token !== 'string' || !cfg.appSigningSecret) return null;
  const parts = token.split('.');
  if (parts.length !== 3) return null;
  const [idStr, expStr, sig] = parts;
  const vkId = Number(idStr);
  const exp = Number(expStr);
  if (!isAllowedUser(cfg, vkId) || !Number.isFinite(exp)) return null;
  if (exp < Math.floor(Date.now() / 1000)) return null;
  const expected = crypto.createHmac('sha256', cfg.appSigningSecret).update(`${idStr}.${expStr}`).digest('base64url');
  if (!constantTimeEqual(sig, expected)) return null;
  return { vkId, user: cfg.allowedUsers.get(vkId) };
}

/** Проверка частоты запросов на пользователя/IP (защита от флуда). */
export function checkRateLimit(cfg, key) {
  const now = Date.now();
  const win = 60_000;
  let bucket = RATE_BUCKETS.get(key);
  if (!bucket || now - bucket.start >= win) {
    bucket = { start: now, count: 0 };
    RATE_BUCKETS.set(key, bucket);
  }
  bucket.count++;
  if (RATE_BUCKETS.size > 500) {
    for (const [k, b] of RATE_BUCKETS) if (now - b.start >= win) RATE_BUCKETS.delete(k);
  }
  return bucket.count <= cfg.rateLimitPerMin;
}
