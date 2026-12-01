// Централизованная конфигурация из переменных окружения (Yandex Cloud Functions / Lockbox)
// Ни один секрет, токен или VK ID не зашит в коде.

export function loadConfig(env = process.env) {
  const userA = Number(env.USER_A_VK_ID || 0);
  const userB = Number(env.USER_B_VK_ID || 0);
  const allowedUsers = new Map();
  if (userA > 0) allowedUsers.set(userA, { vkId: userA, name: env.USER_A_NAME || 'Пользователь 1', role: 'shopper' });
  if (userB > 0) allowedUsers.set(userB, { vkId: userB, name: env.USER_B_NAME || 'Пользователь 2', role: 'author' });

  return Object.freeze({
    vkToken: String(env.VK_TOKEN || '').trim(),
    vkSecret: String(env.VK_SECRET || '').trim(),
    vkConfirmation: String(env.VK_CONFIRMATION || '').trim(),
    publicFunctionUrl: String(env.PUBLIC_FUNCTION_URL || '').trim().replace(/\/+$/, ''),
    appSigningSecret: String(env.APP_SIGNING_SECRET || env.VK_SECRET || '').trim(),
    gasUrl: String(env.GAS_URL || '').trim(),
    gasToken: String(env.GAS_TOKEN || '').trim(),
    storageBackend: String(env.STORAGE_BACKEND || (env.YDB_ENDPOINT ? 'ydb' : (env.GAS_URL ? 'gas' : 'memory'))).toLowerCase(),
    ydbEndpoint: String(env.YDB_ENDPOINT || '').trim(),
    ydbDatabase: String(env.YDB_DATABASE || '').trim(),
    ycIamToken: String(env.YC_IAM_TOKEN || '').trim(),
    allowedUsers,
    userAVkId: userA,
    userBVkId: userB,
    maxBodyBytes: Number(env.MAX_BODY_BYTES || 65536),
    maxItems: Number(env.MAX_ITEMS || 150),
    maxItemNameLen: Number(env.MAX_ITEM_NAME_LEN || 80),
    awaitTtlMs: Number(env.AWAIT_TTL_MS || 15 * 60 * 1000),
    eventDedupTtlMs: Number(env.EVENT_DEDUP_TTL_MS || 24 * 60 * 60 * 1000),
    rateLimitPerMin: Number(env.RATE_LIMIT_PER_MIN || 90)
  });
}

export function getPartnerId(cfg, vkId) {
  for (const id of cfg.allowedUsers.keys()) {
    if (id !== vkId) return id;
  }
  return 0;
}
