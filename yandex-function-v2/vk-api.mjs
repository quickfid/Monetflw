// Надёжный клиент VK API: HTTP-статус, проверка res.error, таймаут, retry и идемпотентный random_id
import crypto from 'node:crypto';

const RETRYABLE_VK_CODES = new Set([1, 6, 9, 10]); // unknown, too many reqs, flood, internal

export function deterministicRandomId(seed) {
  const hash = crypto.createHash('sha256').update(String(seed)).digest();
  return hash.readUInt32BE(0) & 0x7fffffff;
}

export async function vkCall(token, method, params = {}, opts = {}) {
  const timeoutMs = opts.timeoutMs || 8000;
  const maxRetries = opts.maxRetries ?? 2;
  const fetchImpl = opts.fetchImpl || globalThis.fetch;

  if (!token) {
    return { ok: false, errorCode: -1, errorMsg: 'VK_TOKEN is not configured', retryable: false };
  }

  let lastErr = null;
  for (let attempt = 0; attempt <= maxRetries; attempt++) {
    const ac = new AbortController();
    const timer = setTimeout(() => ac.abort(), timeoutMs);
    try {
      const form = new URLSearchParams({ ...params, access_token: token, v: '5.199' });
      const resp = await fetchImpl(`https://api.vk.com/method/${method}`, {
        method: 'POST',
        body: form,
        signal: ac.signal
      });
      clearTimeout(timer);

      if (!resp.ok) {
        const retryable = resp.status >= 500 || resp.status === 429;
        lastErr = { ok: false, errorCode: resp.status, errorMsg: `HTTP ${resp.status}`, retryable };
        if (retryable && attempt < maxRetries) {
          await new Promise(r => setTimeout(r, 250 * (attempt + 1)));
          continue;
        }
        return lastErr;
      }

      const json = await resp.json().catch(() => null);
      if (!json || typeof json !== 'object') {
        return { ok: false, errorCode: -2, errorMsg: 'Invalid JSON from VK API', retryable: true };
      }
      if (json.error) {
        const code = Number(json.error.error_code) || -3;
        const msg = String(json.error.error_msg || 'VK API error');
        const retryable = RETRYABLE_VK_CODES.has(code);
        lastErr = { ok: false, errorCode: code, errorMsg: msg, retryable };
        if (retryable && attempt < maxRetries) {
          await new Promise(r => setTimeout(r, 300 * (attempt + 1)));
          continue;
        }
        return lastErr;
      }
      return { ok: true, response: json.response };
    } catch (err) {
      clearTimeout(timer);
      const isTimeout = err && err.name === 'AbortError';
      lastErr = {
        ok: false,
        errorCode: isTimeout ? -4 : -5,
        errorMsg: isTimeout ? 'VK API timeout' : String(err && err.message || err),
        retryable: true
      };
      if (attempt < maxRetries) {
        await new Promise(r => setTimeout(r, 250 * (attempt + 1)));
        continue;
      }
    }
  }
  return lastErr || { ok: false, errorCode: -99, errorMsg: 'Unknown VK API error', retryable: false };
}

/**
 * Отправляет или редактирует сообщение VK.
 * Всегда возвращает структурированный результат: { ok, cmid, messageId, errorCode, errorMsg, retryable }.
 */
export async function sendOrEditMessage(token, peerId, { text, keyboard, cmid, idempotencyKey }, opts = {}) {
  const kbJson = keyboard ? JSON.stringify(keyboard) : undefined;
  if (cmid && kbJson) {
    const editRes = await vkCall(token, 'messages.edit', {
      peer_id: String(peerId),
      conversation_message_id: String(cmid),
      message: text,
      keyboard: kbJson
    }, opts);
    if (editRes.ok && editRes.response === 1) {
      return { ok: true, cmid, edited: true };
    }
    // Если редактирование не удалось из-за временной ошибки — не шлём дубль!
    if (editRes.retryable) {
      return { ok: false, errorCode: editRes.errorCode, errorMsg: editRes.errorMsg, retryable: true };
    }
  }

  const randomId = idempotencyKey
    ? deterministicRandomId(`${peerId}:${idempotencyKey}`)
    : deterministicRandomId(`${peerId}:${Date.now()}:${Math.random()}`);

  const params = {
    peer_ids: String(peerId),
    random_id: String(randomId),
    message: text
  };
  if (kbJson) params.keyboard = kbJson;

  const sendRes = await vkCall(token, 'messages.send', params, opts);
  if (!sendRes.ok) return sendRes;

  const item = Array.isArray(sendRes.response) ? sendRes.response[0] : sendRes.response;
  if (item && item.error) {
    return { ok: false, errorCode: item.error.code || -6, errorMsg: item.error.description || 'Send failed', retryable: false };
  }
  return {
    ok: true,
    cmid: item ? item.conversation_message_id : null,
    messageId: item ? item.message_id : null,
    edited: false
  };
}
