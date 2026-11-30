# Инструкция по развёртыванию VK-бота совместных покупок (v2) на Yandex Cloud

## 1. Создание Yandex Database (YDB Serverless)
1. В Yandex Cloud Console откройте **Managed Service for YDB → Создать базу данных**.
2. Тип: **Serverless** (бесплатный лимит 1 млн RU/мес и 1 ГБ).
3. После создания скопируйте **Эндпоинт** (`YDB_ENDPOINT`) и **Путь базы данных** (`YDB_DATABASE`).
4. Откройте вкладку **Навигация → Новый SQL-запрос**, вставьте содержимое `schema.ydb.sql` и нажмите **Выполнить**.

## 2. Сервисный аккаунт и права
1. Откройте **IAM → Сервисные аккаунты → Создать аккаунт** (например, `monetflw-fn-sa`).
2. Назначьте роли: `ydb.editor`, `lockbox.payloadViewer`, `serverless.functions.invoker`.

## 3. Секреты (Yandex Lockbox или переменные окружения)
Задайте в настройках функции следующие переменные окружения:
- `VK_TOKEN` — ключ доступа сообщества VK (с правами на сообщения сообщества)
- `VK_SECRET` — секретный ключ Callback API VK
- `VK_CONFIRMATION` — строка подтверждения Callback API VK
- `PUBLIC_FUNCTION_URL` — публичный URL функции (`https://functions.yandexcloud.net/<id>`)
- `APP_SIGNING_SECRET` — случайная строка 32+ символов (для HMAC-подписи ссылок `/shop`)
- `USER_A_VK_ID`, `USER_A_NAME` — VK ID и имя 1-го пользователя
- `USER_B_VK_ID`, `USER_B_NAME` — VK ID и имя 2-го пользователя
- `STORAGE_BACKEND` — `ydb` (для YDB) или `gas` (для работы через текущий Google Apps Script без настройки YDB)
- `YDB_ENDPOINT`, `YDB_DATABASE` — если выбран `STORAGE_BACKEND=ydb`
- `GAS_URL`, `GAS_TOKEN` — для интеграции учёта расходов (и для `STORAGE_BACKEND=gas`)

## 4. Загрузка функции в Yandex Cloud Functions
1. Откройте **Cloud Functions → `monetflw` → Редактор**.
2. Среда выполнения: **Node.js 22**, точка входа: **`index.handler`**, таймаут: **`20` секунд**, память: **`128 МБ`**.
3. Выберите **Источник кода → ZIP-архив** и загрузите `yandex-function-v2.zip`.
4. Во вкладке **Обзор** включите **Публичная функция**.

## 5. Настройка VK Callback API
1. **VK → Сообщество → Управление → Работа с API → Callback API → Настройки сервера**.
2. Адрес: ваш `PUBLIC_FUNCTION_URL`. Секретный ключ: ваш `VK_SECRET`. Нажмите **Подтвердить**.
3. Во вкладке **Типы событий** включите: `message_new` и `message_event`.
