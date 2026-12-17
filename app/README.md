# Monetflw (`ru.familybudget.app`) — Архитектура модуля `app`

Android-приложение для учёта семейного бюджета на **Kotlin + Jetpack Compose + Room + DataStore**.
Дизайн-система: **Thermal Atelier (2026)** — матовая бумага/угольный графит + сигнальный вермильон (`#E63B2E`) + типографский зелёный, шрифты **Manrope** (5 начертаний офлайн) и **Monospace** для штампов, перфорированный тикет бюджета с 31-дневной спектрограммой трат, векторные иконки **Porcelain-Origami** (`AppIcons.kt` + `CategoryIcons.kt`, без эмодзи в UI).

## 1. Ядро и состояние (`ru.familybudget.app`)

| Файл | Назначение |
| --- | --- |
| `FamilyBudgetApp.kt` | Точка входа `Application`, синглтон `SettingsStore`, каналы уведомлений |
| `MainActivity.kt` | Хост-Activity, `FLAG_SECURE` при скрытии сумм, обои/размытие, корневой `BudgetApp` |
| `BudgetViewModel.kt` | Ядро состояния: Room `StateFlow`, фоновый `monthState` (`MonthUiState`), `topQuickCategories`, `gameState`, навигация/фильтры, CRUD операций |
| `BudgetViewModelPlanning.kt` | Онбординг (`OnboardingData`), план месяца, зарплата и премия |
| `BudgetViewModelSavings.kt` | Вклады, переводы по вкладам (`transferDeposit`), проценты, финансовая подушка |
| `BudgetViewModelSettings.kt` | Обязательные платежи (`toggleMandatory`), справочники, настройки, уведомления |
| `BudgetViewModelInstallments.kt` | Рассрочки/сплит, финансовые цели, бейджи, быстрый расход |
| `BudgetViewModelSync.kt` | Синхронизация Google Таблиц, экспорт CSV/JSON-бэкап, автообновление |

## 2. Данные и хранение (`ru.familybudget.app.data`)

- `Models.kt` — Room-сущности (`Operation`, `Account`, `Category`, `Mandatory`, `PlanItem`, `Deposit`, `InterestEntry`) и `BudgetDao` / `BudgetDb`.
- `Settings.kt` — `AppSettings` и `SettingsStore` (DataStore), хранение профиля, рассрочек, целей, темы и флагов UI.
- `SecretStore.kt` — защищённое хранение токена синхронизации.
- `Sync.kt` — двусторонняя синхронизация с Google Apps Script / Sheets.
- `BackupManager.kt` — экспорт/импорт полного JSON-бэкапа и CSV.
- `AppUpdater.kt` — проверка и скачивание новых версий с GitHub Releases.

## 3. Бизнес-логика и расчёты (`ru.familybudget.app.logic`)

- `BudgetControl.kt` — централизованный расчёт контроля бюджета (`BudgetSnapshot`), лимитов на день/неделю/месяц, прогноза, сравнения темпа с прошлым месяцем (`compareWithPreviousMonth`) и топ-5 быстрых категорий (`topFrequentExpenseCategories`).
- `Plan.kt` — сборка `MonthData` (план/факт, лимиты категорий, обязательные платежи, прогноз).
- `Stats.kt` — фильтрация операций по месяцам, балансы счетов, автосопоставление обязательных платежей (`matchMandatoryPayments`), статистика по категориям и дням.
- `Deposits.kt` — расчёт баланса вкладов, капитализации, ожидаемых и начисленных процентов.
- `Installments.kt` — помесячный график слотов рассрочек и сплитов.
- `Game.kt` — уровни, серии дней и система трофеев.
- `Format.kt` — форматирование сумм (`Fmt.money`), парсер выражений (`parseMathCents`), ранжирование категорий.
- `BankPushParser.kt` & `BankNotificationListener.kt` — автопарсинг банковских push-уведомлений.
- `Reminder.kt` — планировщик локальных напоминаний.

## 4. Интерфейс (`ru.familybudget.app.ui`)

- **Оболочка и тема:** `Theme.kt`, `AtelierComponents.kt`, `Common.kt`, `AppShellComponents.kt`, `AppIcons.kt`, `CategoryIcons.kt`, `TrophyOrigamiIcons.kt`, `Charts.kt`.
- **Главная:** `HomeScreen.kt`, `HomeHeroSection.kt`, `HomeBudgetCards.kt`, `HomeAccountsCard.kt`, `HomeInstallmentsCard.kt`, `HomeGamificationSection.kt`, `HomeDialogs.kt`.
- **План и онбординг:** `PlanScreen.kt`, `OnboardingScreen.kt`, `FixedPaymentsDialog.kt`.
- **Операции:** `OperationsScreen.kt`, `OperationRowItem.kt`, `OperationEditor.kt`.
- **Вклады и накопления:** `DepositsUi.kt`, `DepositsDialogs.kt`.
- **Отчёты и настройки:** `ReportsScreen.kt`, `YearScreen.kt`, `ExportDialog.kt`, `SettingsScreen.kt`, `SettingsAppearanceAndProfile.kt`, `SettingsDictionariesPages.kt`, `SettingsSyncAndNotifications.kt`.

## 5. Правила разработки и UI

- Тяжёлые агрегации месяца считаются на `Dispatchers.Default` в `BudgetViewModel.monthState`, а не на UI-потоке.
- Все поверхности Thermal Atelier — матовые, без градиентных подложек и `shadowElevation = 0.dp` на прозрачных карточках.
- Все иконки интерфейса — векторные `AppIcons.*` / `CategoryBadge` (без системных эмодзи).
