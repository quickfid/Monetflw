// Абстракция постоянного хранилища с контролем версий (optimistic locking)
// Поддерживает:
// - YDB (STORAGE_BACKEND=ydb, через ydb-sdk + таблица app_state / нормализованные таблицы)
// - Google Apps Script PropertiesService (STORAGE_BACKEND=gas)
// - Memory (STORAGE_BACKEND=memory, для автотестов)

export function createInitialState() {
  return {
    version: 1,
    activeList: {
      id: 'list-initial',
      status: 'created', // created | sent | shopping | partial | completed
      authorId: 0,
      recipientId: 0,
      createdAt: Date.now(),
      updatedAt: Date.now(),
      items: [] // [{ id, name, qty, status: 'pending'|'bought', updatedAt, updatedBy, qtyUpdatedAt, statusUpdatedAt }]
    },
    lastSentItems: [],
    history: [],           // [{ ts, actorId, action, details }]
    processedEvents: {},   // { eventId: expiresAtMs }
    pendingNotifications: [], // [{ id, targetVkId, text, createdAt, attempts }]
    userStates: {},        // { vkId: { mode: 'await_custom'|'await_sum', expiresAt, cmid } }
    frequentItems: {}      // { normalizedName: count }
  };
}

export class MemoryStorage {
  constructor(initial = null) {
    this._state = initial ? structuredClone(initial) : createInitialState();
    this.unavailable = false;
  }
  async load() {
    if (this.unavailable) throw new Error('Storage temporarily unavailable');
    return structuredClone(this._state);
  }
  async compareAndSwap(expectedVersion, nextState) {
    if (this.unavailable) throw new Error('Storage temporarily unavailable');
    if (this._state.version !== expectedVersion) {
      return { ok: false, conflict: true, current: structuredClone(this._state) };
    }
    const saved = structuredClone({ ...nextState, version: expectedVersion + 1 });
    this._state = saved;
    return { ok: true, state: structuredClone(saved) };
  }
}

export class GasStorage {
  constructor(cfg, fetchImpl = globalThis.fetch) {
    this.cfg = cfg;
    this.fetchImpl = fetchImpl;
    this._cache = null;
    this._cacheAt = 0;
  }
  async load() {
    if (this._cache && (Date.now() - this._cacheAt) < 60000) {
      return JSON.parse(JSON.stringify(this._cache));
    }
    const ac = new AbortController();
    const timer = setTimeout(() => ac.abort(), 3000);
    try {
      const resp = await this.fetchImpl(this.cfg.gasUrl, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ action: 'getShopState', token: this.cfg.gasToken }),
        redirect: 'follow',
        signal: ac.signal
      });
      clearTimeout(timer);
      if (!resp.ok) throw new Error(`GAS HTTP ${resp.status}`);
      const j = await resp.json();
      if (!j || !j.ok) throw new Error(`GAS error: ${j && j.error}`);
      if (!j.state) {
        const init = createInitialState();
        this._cache = JSON.parse(JSON.stringify(init));
        this._cacheAt = Date.now();
        return init;
      }
      const parsed = { ...createInitialState(), ...JSON.parse(j.state) };
      this._cache = JSON.parse(JSON.stringify(parsed));
      this._cacheAt = Date.now();
      return parsed;
    } catch (e) {
      clearTimeout(timer);
      if (this._cache) return JSON.parse(JSON.stringify(this._cache));
      throw e;
    }
  }
  async compareAndSwap(expectedVersion, nextState) {
    const saved = { ...nextState, version: expectedVersion + 1 };
    const ac = new AbortController();
    const timer = setTimeout(() => ac.abort(), 8000);
    try {
      const resp = await this.fetchImpl(this.cfg.gasUrl, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ action: 'setShopState', token: this.cfg.gasToken, state: JSON.stringify(saved) }),
        redirect: 'follow',
        signal: ac.signal
      });
      clearTimeout(timer);
      if (!resp.ok) throw new Error(`GAS HTTP ${resp.status}`);
      const j = await resp.json();
      if (!j || !j.ok) throw new Error(`GAS save error: ${j && j.error}`);
      this._cache = JSON.parse(JSON.stringify(saved));
      this._cacheAt = Date.now();
      return { ok: true, state: saved };
    } catch (e) {
      clearTimeout(timer);
      throw e;
    }
  }
}

let _ydbDriverSingleton = null;
let _ydbDriverKey = '';
let _ydbModCache = null;

export class YdbStorage {
  constructor(cfg) {
    this.cfg = cfg;
    this._driver = null;
  }
  async _getYdb() {
    if (_ydbModCache) return _ydbModCache;
    try {
      const mod = await import('ydb-sdk');
      _ydbModCache = mod.Driver ? mod : (mod.default || mod);
      return _ydbModCache;
    } catch {
      throw new Error('ydb-sdk is not installed. Run npm install ydb-sdk or set STORAGE_BACKEND=gas');
    }
  }
  async _getDriver() {
    const key = `${this.cfg.ydbEndpoint}|${this.cfg.ydbDatabase}|${(this.cfg.ycIamToken || '').slice(0, 16)}`;
    if (_ydbDriverSingleton && _ydbDriverKey === key) return _ydbDriverSingleton;
    const ydb = await this._getYdb();
    const iamToken = this.cfg.ycIamToken || '';
    const authService = iamToken && ydb.TokenAuthService
      ? new ydb.TokenAuthService(iamToken)
      : ydb.getCredentialsFromEnv();
    const driver = new ydb.Driver({
      endpoint: this.cfg.ydbEndpoint,
      database: this.cfg.ydbDatabase,
      authService
    });
    if (!(await driver.ready(5000))) {
      throw new Error('YDB driver did not become ready within 5000ms');
    }
    _ydbDriverSingleton = driver;
    _ydbDriverKey = key;
    return driver;
  }
  async load() {
    const driver = await this._getDriver();
    return driver.tableClient.withSession(async (session) => {
      const query = `SELECT state_json, version FROM Settings WHERE key = 'app_state';`;
      const { resultSets } = await session.executeQuery(query);
      const rows = resultSets[0] && resultSets[0].rows;
      if (!rows || !rows.length) return createInitialState();
      const jsonStr = rows[0].items[0].textValue;
      const ver = Number(rows[0].items[1].uint64Value || 1);
      const parsed = jsonStr ? JSON.parse(jsonStr) : {};
      return { ...createInitialState(), ...parsed, version: ver };
    });
  }
  async compareAndSwap(expectedVersion, nextState) {
    const driver = await this._getDriver();
    const nextVer = expectedVersion + 1;
    const saved = { ...nextState, version: nextVer };
    const payload = JSON.stringify(saved);

    return driver.tableClient.withSession(async (session) => {
      const ydbMod = await import('ydb-sdk');
      const { TypedValues } = ydbMod.TypedValues ? ydbMod : (ydbMod.default || ydbMod);
      const selectRes = await session.executeQuery(
        `DECLARE $key AS Utf8;
         SELECT version, state_json FROM Settings WHERE key = $key;`,
        { '$key': TypedValues.utf8('app_state') },
        { beginTx: { serializableReadWrite: {} }, commitTx: false }
      );
      const txId = selectRes.txMeta && selectRes.txMeta.id;
      const rows = selectRes.resultSets[0] && selectRes.resultSets[0].rows;
      const curVer = rows && rows.length ? Number(rows[0].items[0].uint64Value || 1) : 1;
      if (curVer !== expectedVersion) {
        if (txId) await session.rollbackTransaction({ txId }).catch(() => {});
        const curJson = rows && rows.length ? rows[0].items[1].textValue : '';
        return { ok: false, conflict: true, current: { ...createInitialState(), ...(curJson ? JSON.parse(curJson) : {}), version: curVer } };
      }
      try {
        await session.executeQuery(
          `DECLARE $key AS Utf8;
           DECLARE $ver AS Uint64;
           DECLARE $val AS Utf8;
           UPSERT INTO Settings (key, version, state_json, updated_at)
           VALUES ($key, $ver, $val, CurrentUtcTimestamp());`,
          {
            '$key': TypedValues.utf8('app_state'),
            '$ver': TypedValues.uint64(nextVer),
            '$val': TypedValues.utf8(payload)
          },
          txId ? { txId, commitTx: true } : { beginTx: { serializableReadWrite: {} }, commitTx: true }
        );
      } catch (err) {
        if (txId) await session.rollbackTransaction({ txId }).catch(() => {});
        throw err;
      }
      return { ok: true, state: saved };
    });
  }
}

export function createStorage(cfg, fetchImpl) {
  if (cfg.storageBackend === 'ydb') return new YdbStorage(cfg);
  if (cfg.storageBackend === 'gas' && cfg.gasUrl) return new GasStorage(cfg, fetchImpl);
  return new MemoryStorage();
}
