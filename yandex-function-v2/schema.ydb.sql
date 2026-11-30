-- Схема базы данных Yandex Database (YDB Serverless) для семейного VK-бота покупок (v2)
-- Выполнить в консоли Yandex Cloud -> YDB -> Навигация -> Новый SQL-запрос

CREATE TABLE Users (
    vk_id Uint64,
    display_name Utf8,
    role Utf8,
    dm_peer_id Uint64,
    updated_at Timestamp,
    PRIMARY KEY (vk_id)
);

CREATE TABLE ShoppingLists (
    list_id Utf8,
    status Utf8,
    author_vk_id Uint64,
    recipient_vk_id Uint64,
    version Uint64,
    created_at Timestamp,
    updated_at Timestamp,
    PRIMARY KEY (list_id)
);

CREATE TABLE ShoppingItems (
    list_id Utf8,
    item_id Utf8,
    name Utf8,
    qty Utf8,
    status Utf8,
    updated_by Uint64,
    qty_updated_at Uint64,
    status_updated_at Uint64,
    updated_at Timestamp,
    PRIMARY KEY (list_id, item_id)
);

CREATE TABLE ListHistory (
    event_id Utf8,
    list_id Utf8,
    actor_vk_id Uint64,
    action Utf8,
    details Utf8,
    created_at Timestamp,
    PRIMARY KEY (event_id)
);

CREATE TABLE ProcessedEvents (
    event_id Utf8,
    expires_at Timestamp,
    PRIMARY KEY (event_id)
) WITH (
    TTL = Interval("PT24H") ON expires_at
);

CREATE TABLE PendingNotifications (
    notification_id Utf8,
    target_vk_id Uint64,
    message_text Utf8,
    attempts Uint32,
    created_at Timestamp,
    PRIMARY KEY (notification_id)
);

CREATE TABLE UserSessions (
    vk_id Uint64,
    mode Utf8,
    last_cmid Uint64,
    expires_at Timestamp,
    PRIMARY KEY (vk_id)
);

CREATE TABLE Settings (
    key Utf8,
    version Uint64,
    state_json Utf8,
    updated_at Timestamp,
    PRIMARY KEY (key)
);
