// Бизнес-логика совместного списка покупок:
// - уникальные ID товаров (никаких индексов массива)
// - транзакционное обновление с retry при конфликтах и per-item слиянием конкурентных правок
// - статусы списка: created | sent | shopping | partial | completed
// - история действий, TTL состояний ожидания, дедупликация событий, очередь уведомлений
import crypto from 'node:crypto';
import { getPartnerId } from './config.mjs';

export function sanitizeText(str, maxLen = 80) {
  return String(str || '').replace(/[\u0000-\u001F\u007F]/g, '').replace(/\s+/g, ' ').trim().slice(0, maxLen);
}

export function normalizeItem(raw, actorId, cfg) {
  const now = Date.now();
  const name = sanitizeText(raw.name, cfg.maxItemNameLen);
  if (!name) return null;
  const qty = sanitizeText(raw.qty || '', 30);
  const note = sanitizeText(raw.note || '', 120);
  const category = sanitizeText(raw.category || '', 60) || 'other';
  const status = raw.status === 'bought' ? 'bought' : (raw.status === 'missing' ? 'missing' : 'pending');
  return {
    id: sanitizeText(raw.id || '', 64) || crypto.randomUUID(),
    name,
    qty,
    note,
    category,
    status,
    updatedAt: Number(raw.updatedAt) || now,
    updatedBy: Number(raw.updatedBy) || actorId || 0,
    qtyUpdatedAt: Number(raw.qtyUpdatedAt) || now,
    statusUpdatedAt: Number(raw.statusUpdatedAt) || now
  };
}

export function computeListStatus(list) {
  if (!list.items.length) return list.status === 'completed' ? 'completed' : 'created';
  const bought = list.items.filter(i => i.status === 'bought').length;
  if (bought === list.items.length) return 'completed';
  if (bought > 0) return 'partial';
  return list.status === 'sent' || list.status === 'shopping' ? list.status : 'created';
}

/**
 * Конкурентное слияние (per-item field merge):
 * Если один пользователь отметил товар купленным (statusUpdatedAt),
 * а второй одновременно изменил его количество (qtyUpdatedAt) — сохраняются ОБА изменения!
 */
export function mergeItemFields(serverItem, clientItem) {
  if (!serverItem) return clientItem;
  if (!clientItem) return serverItem;
  const useClientQty = (clientItem.qtyUpdatedAt || 0) >= (serverItem.qtyUpdatedAt || 0);
  const useClientStatus = (clientItem.statusUpdatedAt || 0) >= (serverItem.statusUpdatedAt || 0);
  return {
    id: serverItem.id,
    name: clientItem.name || serverItem.name,
    qty: useClientQty ? clientItem.qty : serverItem.qty,
    note: useClientQty ? (clientItem.note || '') : (serverItem.note || ''),
    category: (clientItem.category && clientItem.category !== 'other')
      ? clientItem.category
      : (serverItem.category || clientItem.category || 'other'),
    qtyUpdatedAt: Math.max(serverItem.qtyUpdatedAt || 0, clientItem.qtyUpdatedAt || 0),
    status: useClientStatus ? clientItem.status : serverItem.status,
    statusUpdatedAt: Math.max(serverItem.statusUpdatedAt || 0, clientItem.statusUpdatedAt || 0),
    updatedAt: Math.max(serverItem.updatedAt || 0, clientItem.updatedAt || 0),
    updatedBy: (clientItem.updatedAt || 0) >= (serverItem.updatedAt || 0) ? clientItem.updatedBy : serverItem.updatedBy
  };
}

export class ShoppingService {
  constructor(cfg, storage) {
    this.cfg = cfg;
    this.storage = storage;
  }

  /** Выполняет атомарную мутацию состояния с автоматическим retry при конфликте версий (до 5 попыток). */
  async mutate(actorId, mutator) {
    for (let attempt = 0; attempt < 5; attempt++) {
      const state = await this.storage.load();
      const expectedVersion = state.version;
      this._pruneExpired(state);
      const result = mutator(state);
      if (result && result.noChange) {
        return { ok: true, state, ...result };
      }
      state.activeList.updatedAt = Date.now();
      state.activeList.status = computeListStatus(state.activeList);
      const cas = await this.storage.compareAndSwap(expectedVersion, state);
      if (cas.ok) {
        return { ok: true, state: cas.state, ...(result || {}) };
      }
    }
    return { ok: false, error: 'conflict_retry_exhausted' };
  }

  _pruneExpired(state) {
    const now = Date.now();
    for (const [evId, exp] of Object.entries(state.processedEvents || {})) {
      if (exp < now) delete state.processedEvents[evId];
    }
    for (const [uid, st] of Object.entries(state.userStates || {})) {
      if (st && st.expiresAt && st.expiresAt < now) delete state.userStates[uid];
    }
    if (Array.isArray(state.history) && state.history.length > 100) {
      state.history = state.history.slice(-100);
    }
  }

  _pushHistory(state, actorId, action, details = '') {
    state.history = state.history || [];
    state.history.push({ ts: Date.now(), actorId, action, details: sanitizeText(details, 160) });
  }

  /** Персистентная защита от повторной обработки Callback API событий. */
  async markEventProcessed(eventId) {
    if (!eventId) return { duplicate: false };
    let duplicate = false;
    const res = await this.mutate(0, (state) => {
      if (state.processedEvents[eventId]) {
        duplicate = true;
        return { noChange: true };
      }
      state.processedEvents[eventId] = Date.now() + this.cfg.eventDedupTtlMs;
      return {};
    });
    return { duplicate, ok: res.ok };
  }

  async getState() {
    const state = await this.storage.load();
    this._pruneExpired(state);
    return state;
  }

  async addItem(actorId, { name, qty = '', category = '' }) {
    const cleanName = sanitizeText(name, this.cfg.maxItemNameLen);
    const cleanQty = sanitizeText(qty, 30);
    const cleanCategory = sanitizeText(category, 60);
    if (!cleanName) return { ok: false, error: 'invalid_name' };

    return this.mutate(actorId, (state) => {
      if (state.activeList.items.length >= this.cfg.maxItems) {
        return { noChange: true, error: 'list_limit_reached' };
      }
      const existing = state.activeList.items.find(i => i.name.toLowerCase() === cleanName.toLowerCase());
      const now = Date.now();
      if (existing) {
        existing.qty = cleanQty || existing.qty;
        if (cleanCategory && (!existing.category || existing.category === 'other')) {
          existing.category = cleanCategory;
        }
        existing.qtyUpdatedAt = now;
        existing.updatedAt = now;
        existing.updatedBy = actorId;
        this._pushHistory(state, actorId, 'update_qty', `${existing.name} ${existing.qty}`);
        return { item: existing };
      }
      const item = normalizeItem({ name: cleanName, qty: cleanQty, category: cleanCategory, status: 'pending' }, actorId, this.cfg);
      state.activeList.items.push(item);
      const key = cleanName.toLowerCase();
      state.frequentItems[key] = (state.frequentItems[key] || 0) + 1;
      if (!state.activeList.authorId) state.activeList.authorId = actorId;
      this._pushHistory(state, actorId, 'add_item', `${item.name} ${item.qty}`);
      return { item };
    });
  }

  async updateItemQty(actorId, itemId, qty) {
    const cleanQty = sanitizeText(qty, 30);
    return this.mutate(actorId, (state) => {
      const item = state.activeList.items.find(i => i.id === itemId);
      if (!item) return { noChange: true, notFound: true };
      const now = Date.now();
      item.qty = cleanQty;
      item.qtyUpdatedAt = now;
      item.updatedAt = now;
      item.updatedBy = actorId;
      this._pushHistory(state, actorId, 'update_qty', `${item.name} -> ${cleanQty}`);
      return { item };
    });
  }

  async toggleBought(actorId, itemId) {
    return this.mutate(actorId, (state) => {
      const item = state.activeList.items.find(i => i.id === itemId);
      if (!item) return { noChange: true, notFound: true };
      const now = Date.now();
      item.status = item.status === 'bought' ? 'pending' : 'bought';
      item.statusUpdatedAt = now;
      item.updatedAt = now;
      item.updatedBy = actorId;
      this._pushHistory(state, actorId, item.status === 'bought' ? 'mark_bought' : 'unmark_bought', item.name);
      return { item };
    });
  }

  async removeItem(actorId, itemId) {
    return this.mutate(actorId, (state) => {
      const idx = state.activeList.items.findIndex(i => i.id === itemId);
      if (idx < 0) return { noChange: true, notFound: true };
      const [removed] = state.activeList.items.splice(idx, 1);
      this._pushHistory(state, actorId, 'remove_item', removed.name);
      return { removed };
    });
  }

  /**
   * Синхронизация списка с веб-клиента с учётом baseVersion и per-item слияния.
   * Не позволяет устаревшему запросу затереть изменения второго пользователя!
   */
  async syncFromClient(actorId, { items, deletedIds = [], baseVersion }) {
    if (!Array.isArray(items)) return { ok: false, error: 'invalid_items' };
    if (items.length > this.cfg.maxItems) return { ok: false, error: 'list_limit_reached' };

    return this.mutate(actorId, (state) => {
      const serverById = new Map(state.activeList.items.map(i => [i.id, i]));
      const deletedSet = new Set(Array.isArray(deletedIds) ? deletedIds : []);
      const mergedMap = new Map();

      // 1. Сохраняем серверные позиции, которые клиент не удалял
      for (const [id, srv] of serverById) {
        if (!deletedSet.has(id)) mergedMap.set(id, srv);
      }
      // 2. Сливаем клиентские позиции по полям (qty vs status не перезаписывают друг друга!)
      for (const raw of items) {
        const norm = normalizeItem(raw, actorId, this.cfg);
        if (!norm) continue;
        const srv = serverById.get(norm.id);
        mergedMap.set(norm.id, mergeItemFields(srv, norm));
      }

      state.activeList.items = Array.from(mergedMap.values()).slice(0, this.cfg.maxItems);
      if (!state.activeList.authorId) state.activeList.authorId = actorId;
      this._pushHistory(state, actorId, 'sync_web', `items=${state.activeList.items.length}, baseV=${baseVersion || 0}`);
      return { merged: true };
    });
  }

  async clearList(actorId) {
    return this.mutate(actorId, (state) => {
      state.activeList.items = [];
      state.activeList.status = 'created';
      this._pushHistory(state, actorId, 'clear_list', '');
      return {};
    });
  }

  async clearBought(actorId) {
    return this.mutate(actorId, (state) => {
      const before = state.activeList.items.length;
      state.activeList.items = state.activeList.items.filter(i => i.status !== 'bought');
      this._pushHistory(state, actorId, 'clear_bought', `removed=${before - state.activeList.items.length}`);
      return {};
    });
  }

  async repeatLastList(actorId) {
    return this.mutate(actorId, (state) => {
      if (!state.lastSentItems || !state.lastSentItems.length) return { noChange: true, empty: true };
      const now = Date.now();
      state.activeList.items = state.lastSentItems.map(i => ({
        ...i,
        id: crypto.randomUUID(),
        status: 'pending',
        updatedAt: now,
        updatedBy: actorId,
        qtyUpdatedAt: now,
        statusUpdatedAt: now
      }));
      state.activeList.status = 'created';
      this._pushHistory(state, actorId, 'repeat_last', `items=${state.activeList.items.length}`);
      return {};
    });
  }

  /** Помечает список отправленным партнёру (никогда не отправляет самому себе!). */
  async prepareSend(actorId, target = 'partner') {
    const partnerId = getPartnerId(this.cfg, actorId);
    let recipientIds = [];
    if (target === 'self') {
      recipientIds = [actorId];
    } else if (target === 'both') {
      recipientIds = partnerId && partnerId !== actorId ? [actorId, partnerId] : [actorId];
    } else {
      if (!partnerId) return { ok: false, error: 'partner_not_configured' };
      recipientIds = [partnerId];
    }
    const recipientId = recipientIds[0];

    return this.mutate(actorId, (state) => {
      if (!state.activeList.items.length) return { noChange: true, error: 'empty_list' };
      state.activeList.authorId = actorId;
      state.activeList.recipientId = recipientId;
      state.activeList.buyerIds = recipientIds;
      state.activeList.target = target;
      state.activeList.status = 'sent';
      state.lastSentItems = state.activeList.items.map(i => ({ ...i }));
      this._pushHistory(state, actorId, 'send_list', `to=${target}, count=${state.activeList.items.length}`);
      return { recipientId, recipientIds, target, listSnapshot: structuredClone(state.activeList) };
    });
  }

  /** Завершение покупок («Всё купил»). */
  async completeShopping(actorId) {
    const partnerId = getPartnerId(this.cfg, actorId);
    return this.mutate(actorId, (state) => {
      const items = state.activeList.items;
      const boughtCount = items.filter(i => i.status === 'bought').length;
      const missing = boughtCount === 0 ? [] : items.filter(i => i.status !== 'bought');
      const total = items.length;
      const boughtEffective = boughtCount === 0 ? total : boughtCount;
      const boughtList = boughtCount === 0 ? items : items.filter(i => i.status === 'bought');
      if (boughtList.length > 0) {
        // Перезаписываем последний купленный список свежими продуктами
        state.lastBoughtItems = boughtList.slice(0, 30).map(i => ({ name: i.name, qty: i.qty || '' }));
        state.lastBoughtAt = Date.now();
        // Запоминаем регулярные покупки семьи (счётчик частоты)
        if (!state.frequentItems || typeof state.frequentItems !== 'object') state.frequentItems = {};
        for (const it of boughtList) {
          const key = String(it.name || '').trim();
          if (!key) continue;
          state.frequentItems[key] = (Number(state.frequentItems[key]) || 0) + 1;
        }
        // Оставляем топ-50 самых частых продуктов, чтобы не раздувать YDB
        const entries = Object.entries(state.frequentItems).sort((a, b) => b[1] - a[1]).slice(0, 50);
        state.frequentItems = Object.fromEntries(entries);
      }

      state.activeList = {
        id: crypto.randomUUID(),
        status: 'created',
        authorId: 0,
        recipientId: 0,
        createdAt: Date.now(),
        updatedAt: Date.now(),
        items: []
      };
      state.userStates[String(actorId)] = {
        mode: 'await_sum',
        expiresAt: Date.now() + this.cfg.awaitTtlMs
      };
      this._pushHistory(state, actorId, 'complete_shopping', `${boughtEffective}/${total}`);
      return { partnerId, total, boughtEffective, missing };
    });
  }

  async setUserMode(actorId, mode) {
    return this.mutate(actorId, (state) => {
      if (!mode) delete state.userStates[String(actorId)];
      else state.userStates[String(actorId)] = { mode, expiresAt: Date.now() + this.cfg.awaitTtlMs };
      return {};
    });
  }

  async enqueueNotification(targetVkId, text) {
    return this.mutate(0, (state) => {
      state.pendingNotifications.push({
        id: crypto.randomUUID(),
        targetVkId,
        text,
        createdAt: Date.now(),
        attempts: 0
      });
      if (state.pendingNotifications.length > 50) state.pendingNotifications.shift();
      return {};
    });
  }
}
