package ru.familybudget.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

data class SavingsGoal(
    val id: Long,
    val title: String,
    val targetCents: Long,
    val savedCents: Long
)

private const val DEFAULT_API_URL =
    "https://script.google.com/macros/s/AKfycbwIJnvApZaZbpIF5C0k2zT2LPvn0GTNXVB0ffjC2BE1qDd0QI21pp057a6JQfcigDaV/exec"
private const val DEFAULT_API_TOKEN = "family-budget-secret-2026-xyz123456"

/** Рассрочка / сплит (как кредит: сумма долга, ежемесячный платёж, число оплаты, график по месяцам и комментарий). */
data class InstallmentItem(
    val id: Long,
    val title: String,
    val totalDebtCents: Long,
    val paidCents: Long = 0L,
    val monthlyPaymentCents: Long = 0L,
    val paymentDay: Int = 10,
    val comment: String = "",
    val paymentsCount: Int = 0,
    val endMonth: String = "",
    val linkToMandatory: Boolean = false,
    val startMonth: String = "",
    val paidMonths: Set<String> = emptySet()
)

data class AppSettings(
    val apiUrl: String = DEFAULT_API_URL,
    val token: String = DEFAULT_API_TOKEN,
    val persons: List<String> = listOf("Я"),
    val currency: String = "₽",
    val autoSync: Boolean = false,
    val userName: String = "",
    val onboarded: Boolean = false,
    /** Ожидаемый ежемесячный доход, в копейках. */
    val monthlyIncome: Long = 0,
    /** Не учитывать выплату процентов по вкладам в ежемесячный доход (но учитывать в общем балансе). */
    val excludeInterestFromIncome: Boolean = true,
    /** Месяц окончания для Сплита / рассрочки (ключ = name.lowercase(), значение = "ГГГГ-ММ"). */
    val mandatoryEndMonths: Map<String, String> = emptyMap(),
    /** План трат на месяц, в копейках (доход минус желаемые накопления). */
    val monthlyBudget: Long = 0,
    val hideTips: Boolean = false,
    /** Месяц «ГГГГ-ММ», для которого уже спросили суммы фиксированных платежей. */
    val fixedPromptYm: String = "",
    /** Месяц «ГГГГ-ММ», для которого уже спросили ежемесячную премию (1-го числа). */
    val bonusPromptYm: String = "",
    /** Месяц «ГГГГ-ММ», для которого уже пройдена или отложена настройка месяца (доход, премия, план). */
    val monthSetupDoneYm: String = "",
    /** Вечернее напоминание каждый день в 20:00. */
    val dailyReminder: Boolean = false,
    /** Сколько процентов от дохода откладывать на подушку безопасности (5..50). */
    val savingsPercent: Int = 10,
    /** Выбранная стратегия накоплений подушки на главном экране. */
    val savingsStrategyId: String = "rule_50_30_20",
    /** Резервировать подушку в расчёте свободного остатка и дневного лимита. */
    val reserveSavingsInDaily: Boolean = false,
    /** Выбранная игровая стратегия накоплений (пусто — не выбрана). */
    val activeStrategy: String = "",
    /** Финансовые цели (копилки на мечту). */
    val goals: List<SavingsGoal> = emptyList(),
    /** Пользовательские иконки категорий: название категории → ключ иконки. */
    val categoryIcons: Map<String, String> = emptyMap(),
    /** Использовать размытые обои рабочего стола как фон приложения. */
    val wallpaperBackground: Boolean = false,
    /** Режим приватности: скрывать суммы на главном экране. */
    val hideAmounts: Boolean = false,
    /** Прозрачность стеклянных карточек (0.20f .. 0.85f). */
    val glassOpacity: Float = 0.40f,
    /** Сила размытия обоев рабочего стола на Android 12+ (0 .. 120). */
    val blurRadius: Int = 48,
    /** Акцентная цветовая тема: indigo, violet, ocean, calm_glass, amber. */
    val accentTheme: String = "indigo",
    /** Стиль интерфейса: classic (исходный) или modern (новое матовое стекло). */
    val uiStyle: String = "modern",
    /** Отдельная сумма финансовой подушки безопасности (в копейках, не зависит от вкладов). */
    val cushionCents: Long = 0L,
    // Умные локальные уведомления
    val notifMorningEnabled: Boolean = false,
    val notifMorningHour: Int = 9,
    val notifEveningEnabled: Boolean = false,
    val notifEveningHour: Int = 21,
    val notifBillsEnabled: Boolean = true,
    val notifBillsHour: Int = 10,
    val notifBillsDaysBefore: Int = 1,
    val notifLimitEnabled: Boolean = true,
    val notifLimitHour: Int = 18,
    val notifWeeklyEnabled: Boolean = false,
    val notifWeeklyDay: Int = 7, // 1=Пн .. 7=Вс
    val notifWeeklyHour: Int = 19,
    val notifCushionEnabled: Boolean = false,
    val notifCushionDay: Int = 1, // 1..28
    val notifCushionHour: Int = 11,
    // Даты регулярных поступлений (зарплата для двоих, пособия, премии)
    val salary1Days: String = "",
    val salary2Days: String = "",
    val benefitsDay: String = "",
    val bonusDay: String = "",
    /** Уже показанные трофеи (чтобы не показывать «Первый шаг» при каждом запуске). */
    val seenBadges: Set<String> = emptySet(),
    /** Пользовательский порядок пунктов в разделе «Ещё». */
    val menuOrder: List<String> = emptyList(),
    /** Дни, отмеченные кнопкой «🧘 Сегодня без трат» (ISO yyyy-MM-dd). */
    val noSpendDays: Set<String> = emptySet(),
    /** Рассрочки и сплит-платежи. */
    val installments: List<InstallmentItem> = emptyList(),
    /** Автоматическая запись оплат из Push-уведомлений банков (без переводов). */
    val bankAutoTrackEnabled: Boolean = false,
    /** Состояние сворачиваемых блоков на Главной. */
    val homeBillsExpanded: Boolean = true,
    val homeQuestsExpanded: Boolean = false,
    val homeChartExpanded: Boolean = false,
    /** Ежемесячное пособие (фикс), в копейках. */
    val fixedAllowance: Long = 0L,
    /** Ожидаемая премия на текущий месяц, в копейках (15-го фиксируется в основной доход). */
    val expectedBonus: Long = 0L,
    /** Параметры калькулятора премии (база в копейках, %, вычет НДФЛ 13%). */
    val bonusBase: Long = 0L,
    val bonusPercent: Float = 0f,
    val bonusDeductNdfl: Boolean = true,
    /** Серверное время последней успешной загрузки из таблицы (для инкрементального pull между перезапусками). */
    val lastPullServerMs: Long = 0L
) {
    fun mandatoryEndMonth(name: String): String = mandatoryEndMonths[name.trim().lowercase()].orEmpty()
    fun isMandatoryActive(name: String, ym: java.time.YearMonth): Boolean {
        val end = mandatoryEndMonth(name)
        if (end.isBlank()) return true
        val endYm = runCatching { java.time.YearMonth.parse(end) }.getOrNull() ?: return true
        return !ym.isAfter(endYm)
    }
}

/** Простое хранилище настроек. URL и токен вводятся в приложении, пересобирать APK не нужно. */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val secrets = SecretStore(context)
    private val updateLock = Any()
    private val state = MutableStateFlow(load())

    /** Токен хранится зашифрованным; значение из старых открытых prefs переносится один раз. */
    private fun loadToken(): String {
        secrets.get("token")?.let { return it }
        val legacy = prefs.getString("token", null).orEmpty()
        if (legacy.isNotBlank()) {
            secrets.put("token", legacy)
            if (secrets.get("token") == legacy) prefs.edit().remove("token").apply()
        }
        return legacy
    }
    val flow: StateFlow<AppSettings> = state

    fun isOneTimeDone(flag: String): Boolean = prefs.getBoolean("once_$flag", false)
    fun markOneTimeDone(flag: String) {
        prefs.edit().putBoolean("once_$flag", true).apply()
    }

    private fun load(): AppSettings {
        val persons = prefs.getString("persons", null)
            ?.split("\n")?.map { it.trim() }?.filter { it.isNotEmpty() }
            ?.ifEmpty { null } ?: listOf("Я")
        val hasSavedApiUrl = prefs.contains("apiUrl")
        val savedApiUrl = if (hasSavedApiUrl) prefs.getString("apiUrl", "").orEmpty() else DEFAULT_API_URL
        val savedToken = if (hasSavedApiUrl) loadToken() else loadToken().ifBlank { DEFAULT_API_TOKEN }
        return AppSettings(
            apiUrl = savedApiUrl,
            token = savedToken,
            persons = persons,
            currency = prefs.getString("currency", "₽").orEmpty().ifBlank { "₽" },
            autoSync = prefs.getBoolean("autoSync", false),
            userName = prefs.getString("userName", "").orEmpty(),
            onboarded = prefs.getBoolean("onboarded", false),
            monthlyIncome = prefs.getLong("monthlyIncome", 0L).coerceAtLeast(0L),
            excludeInterestFromIncome = prefs.getBoolean("excludeInterestFromIncome", true),
            mandatoryEndMonths = parseIcons(prefs.getString("mandatoryEndMonths", "").orEmpty()),
            monthlyBudget = prefs.getLong("monthlyBudget", 0L).coerceAtLeast(0L),
            hideTips = prefs.getBoolean("hideTips", false),
            fixedPromptYm = prefs.getString("fixedPromptYm", "").orEmpty(),
            bonusPromptYm = prefs.getString("bonusPromptYm", "").orEmpty(),
            monthSetupDoneYm = prefs.getString("monthSetupDoneYm", "").orEmpty(),
            dailyReminder = prefs.getBoolean("dailyReminder", false),
            savingsPercent = prefs.getInt("savingsPercent", 10).coerceIn(1, 50),
            savingsStrategyId = prefs.getString("savingsStrategyId", "rule_50_30_20").orEmpty().ifBlank { "rule_50_30_20" },
            reserveSavingsInDaily = prefs.getBoolean("reserveSavingsInDaily", false),
            activeStrategy = prefs.getString("activeStrategy", "").orEmpty(),
            goals = parseGoals(prefs.getString("goals_json", "").orEmpty()),
            categoryIcons = parseIcons(prefs.getString("category_icons_json", "").orEmpty()),
            wallpaperBackground = prefs.getBoolean("wallpaperBackground", false),
            hideAmounts = prefs.getBoolean("hideAmounts", false),
            glassOpacity = prefs.getFloat("glassOpacity", 0.40f).coerceIn(0.20f, 0.85f),
            blurRadius = prefs.getInt("blurRadius", 48).coerceIn(0, 120),
            accentTheme = prefs.getString("accentTheme", "indigo").orEmpty().ifBlank { "indigo" },
            uiStyle = prefs.getString("uiStyle", "modern").orEmpty().ifBlank { "modern" },
            cushionCents = prefs.getLong("cushionCents", 0L).coerceAtLeast(0L),
            notifMorningEnabled = prefs.getBoolean("notifMorningEnabled", false),
            notifMorningHour = prefs.getInt("notifMorningHour", 9).coerceIn(0, 23),
            notifEveningEnabled = prefs.getBoolean("notifEveningEnabled", false),
            notifEveningHour = prefs.getInt("notifEveningHour", 21).coerceIn(0, 23),
            notifBillsEnabled = prefs.getBoolean("notifBillsEnabled", true),
            notifBillsHour = prefs.getInt("notifBillsHour", 10).coerceIn(0, 23),
            notifBillsDaysBefore = prefs.getInt("notifBillsDaysBefore", 1).coerceIn(0, 7),
            notifLimitEnabled = prefs.getBoolean("notifLimitEnabled", true),
            notifLimitHour = prefs.getInt("notifLimitHour", 18).coerceIn(0, 23),
            notifWeeklyEnabled = prefs.getBoolean("notifWeeklyEnabled", false),
            notifWeeklyDay = prefs.getInt("notifWeeklyDay", 7).coerceIn(1, 7),
            notifWeeklyHour = prefs.getInt("notifWeeklyHour", 19).coerceIn(0, 23),
            notifCushionEnabled = prefs.getBoolean("notifCushionEnabled", false),
            notifCushionDay = prefs.getInt("notifCushionDay", 1).coerceIn(1, 28),
            notifCushionHour = prefs.getInt("notifCushionHour", 11).coerceIn(0, 23),
            salary1Days = prefs.getString("salary1Days", "").orEmpty(),
            salary2Days = prefs.getString("salary2Days", "").orEmpty(),
            benefitsDay = prefs.getString("benefitsDay", "").orEmpty(),
            bonusDay = prefs.getString("bonusDay", "").orEmpty(),
            seenBadges = prefs.getStringSet("seenBadges", emptySet())?.toSet() ?: emptySet(),
            menuOrder = prefs.getString("menuOrder", "").orEmpty()
                .split(",").map { it.trim() }.filter { it.isNotEmpty() },
            noSpendDays = prefs.getStringSet("noSpendDays", emptySet())?.toSet() ?: emptySet(),
            installments = parseInstallments(prefs.getString("installments_json", "").orEmpty()),
            bankAutoTrackEnabled = prefs.getBoolean("bankAutoTrackEnabled", false),
            homeBillsExpanded = prefs.getBoolean("homeBillsExpanded", true),
            homeQuestsExpanded = prefs.getBoolean("homeQuestsExpanded", false),
            homeChartExpanded = prefs.getBoolean("homeChartExpanded", false),
            fixedAllowance = prefs.getLong("fixedAllowance", 0L).coerceAtLeast(0L),
            expectedBonus = prefs.getLong("expectedBonus", 0L).coerceAtLeast(0L),
            bonusBase = prefs.getLong("bonusBase", 0L).coerceAtLeast(0L),
            bonusPercent = prefs.getFloat("bonusPercent", 0f).coerceAtLeast(0f),
            bonusDeductNdfl = prefs.getBoolean("bonusDeductNdfl", true),
            lastPullServerMs = prefs.getLong("lastPullServerMs", 0L).coerceAtLeast(0L)
        )
    }

    private fun parseInstallments(raw: String): List<InstallmentItem> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val title = o.optString("title").trim()
                if (title.isEmpty()) return@mapNotNull null
                val paidMonthsSet = o.optJSONArray("paidMonths")?.let { pm ->
                    (0 until pm.length()).mapNotNull { j -> pm.optString(j).trim().takeIf { it.isNotEmpty() } }.toSet()
                } ?: emptySet()
                InstallmentItem(
                    id = o.optLong("id", i.toLong() + 1L),
                    title = title,
                    totalDebtCents = o.optLong("totalDebtCents", 0L).coerceAtLeast(0L),
                    paidCents = o.optLong("paidCents", 0L).coerceAtLeast(0L),
                    monthlyPaymentCents = o.optLong("monthlyPaymentCents", 0L).coerceAtLeast(0L),
                    paymentDay = o.optInt("paymentDay", 10).coerceIn(1, 31),
                    comment = o.optString("comment", ""),
                    paymentsCount = o.optInt("paymentsCount", 0).coerceAtLeast(0),
                    endMonth = o.optString("endMonth", ""),
                    linkToMandatory = o.optBoolean("linkToMandatory", false),
                    startMonth = o.optString("startMonth", ""),
                    paidMonths = paidMonthsSet
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeInstallments(items: List<InstallmentItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            val pmArr = JSONArray().apply { item.paidMonths.sorted().forEach { put(it) } }
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("totalDebtCents", item.totalDebtCents)
                    .put("paidCents", item.paidCents)
                    .put("monthlyPaymentCents", item.monthlyPaymentCents)
                    .put("paymentDay", item.paymentDay)
                    .put("comment", item.comment)
                    .put("paymentsCount", item.paymentsCount)
                    .put("endMonth", item.endMonth)
                    .put("linkToMandatory", item.linkToMandatory)
                    .put("startMonth", item.startMonth)
                    .put("paidMonths", pmArr)
            )
        }
        return arr.toString()
    }

    private fun parseIcons(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = HashMap<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optString(k)
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun serializeIcons(icons: Map<String, String>): String {
        val obj = JSONObject()
        icons.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun parseGoals(raw: String): List<SavingsGoal> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val title = o.optString("title").trim()
                if (title.isEmpty()) return@mapNotNull null
                SavingsGoal(
                    id = o.optLong("id", i.toLong() + 1L),
                    title = title,
                    targetCents = o.optLong("targetCents", 0L).coerceAtLeast(0L),
                    savedCents = o.optLong("savedCents", 0L).coerceAtLeast(0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeGoals(goals: List<SavingsGoal>): String {
        val arr = JSONArray()
        goals.forEach { g ->
            arr.put(
                JSONObject()
                    .put("id", g.id)
                    .put("title", g.title)
                    .put("targetCents", g.targetCents)
                    .put("savedCents", g.savedCents)
            )
        }
        return arr.toString()
    }

    fun update(change: (AppSettings) -> AppSettings) = synchronized(updateLock) {
        val prev = state.value
        val raw = change(prev)
        val next = raw.copy(
            monthlyIncome = raw.monthlyIncome.coerceAtLeast(0L),
            monthlyBudget = raw.monthlyBudget.coerceAtLeast(0L),
            savingsPercent = raw.savingsPercent.coerceIn(1, 50),
            glassOpacity = raw.glassOpacity.coerceIn(0.20f, 0.85f),
            blurRadius = raw.blurRadius.coerceIn(0, 120),
            cushionCents = raw.cushionCents.coerceAtLeast(0L),
            notifMorningHour = raw.notifMorningHour.coerceIn(0, 23),
            notifEveningHour = raw.notifEveningHour.coerceIn(0, 23),
            notifBillsHour = raw.notifBillsHour.coerceIn(0, 23),
            notifBillsDaysBefore = raw.notifBillsDaysBefore.coerceIn(0, 7),
            notifLimitHour = raw.notifLimitHour.coerceIn(0, 23),
            notifWeeklyDay = raw.notifWeeklyDay.coerceIn(1, 7),
            notifWeeklyHour = raw.notifWeeklyHour.coerceIn(0, 23),
            notifCushionDay = raw.notifCushionDay.coerceIn(1, 28),
            notifCushionHour = raw.notifCushionHour.coerceIn(0, 23),
            salary1Days = raw.salary1Days.trim(),
            salary2Days = raw.salary2Days.trim(),
            benefitsDay = raw.benefitsDay.trim(),
            bonusDay = raw.bonusDay.trim(),
            fixedAllowance = raw.fixedAllowance.coerceAtLeast(0L),
            expectedBonus = raw.expectedBonus.coerceAtLeast(0L),
            bonusBase = raw.bonusBase.coerceAtLeast(0L),
            bonusPercent = raw.bonusPercent.coerceAtLeast(0f),
            lastPullServerMs = raw.lastPullServerMs.coerceAtLeast(0L)
        )
        if (next.token != prev.token) {
            secrets.put("token", next.token)
        }
        prefs.edit()
            .putString("apiUrl", next.apiUrl)
            .putString("persons", next.persons.joinToString("\n"))
            .putString("currency", next.currency)
            .putBoolean("autoSync", next.autoSync)
            .putString("userName", next.userName)
            .putBoolean("onboarded", next.onboarded)
            .putLong("monthlyIncome", next.monthlyIncome)
            .putBoolean("excludeInterestFromIncome", next.excludeInterestFromIncome)
            .putString("mandatoryEndMonths", serializeIcons(next.mandatoryEndMonths))
            .putLong("monthlyBudget", next.monthlyBudget)
            .putBoolean("hideTips", next.hideTips)
            .putString("fixedPromptYm", next.fixedPromptYm)
            .putString("bonusPromptYm", next.bonusPromptYm)
            .putString("monthSetupDoneYm", next.monthSetupDoneYm)
            .putBoolean("dailyReminder", next.dailyReminder)
            .putInt("savingsPercent", next.savingsPercent)
            .putString("savingsStrategyId", next.savingsStrategyId)
            .putBoolean("reserveSavingsInDaily", next.reserveSavingsInDaily)
            .putString("activeStrategy", next.activeStrategy)
            .putString("goals_json", serializeGoals(next.goals))
            .putString("category_icons_json", serializeIcons(next.categoryIcons))
            .putBoolean("wallpaperBackground", next.wallpaperBackground)
            .putBoolean("hideAmounts", next.hideAmounts)
            .putFloat("glassOpacity", next.glassOpacity)
            .putInt("blurRadius", next.blurRadius)
            .putString("accentTheme", next.accentTheme)
            .putString("uiStyle", next.uiStyle)
            .putLong("cushionCents", next.cushionCents)
            .putBoolean("notifMorningEnabled", next.notifMorningEnabled)
            .putInt("notifMorningHour", next.notifMorningHour)
            .putBoolean("notifEveningEnabled", next.notifEveningEnabled)
            .putInt("notifEveningHour", next.notifEveningHour)
            .putBoolean("notifBillsEnabled", next.notifBillsEnabled)
            .putInt("notifBillsHour", next.notifBillsHour)
            .putInt("notifBillsDaysBefore", next.notifBillsDaysBefore)
            .putBoolean("notifLimitEnabled", next.notifLimitEnabled)
            .putInt("notifLimitHour", next.notifLimitHour)
            .putBoolean("notifWeeklyEnabled", next.notifWeeklyEnabled)
            .putInt("notifWeeklyDay", next.notifWeeklyDay)
            .putInt("notifWeeklyHour", next.notifWeeklyHour)
            .putBoolean("notifCushionEnabled", next.notifCushionEnabled)
            .putInt("notifCushionDay", next.notifCushionDay)
            .putInt("notifCushionHour", next.notifCushionHour)
            .putString("salary1Days", next.salary1Days)
            .putString("salary2Days", next.salary2Days)
            .putString("benefitsDay", next.benefitsDay)
            .putString("bonusDay", next.bonusDay)
            .putStringSet("seenBadges", next.seenBadges)
            .putString("menuOrder", next.menuOrder.joinToString(","))
            .putStringSet("noSpendDays", next.noSpendDays)
            .putString("installments_json", serializeInstallments(next.installments))
            .putBoolean("bankAutoTrackEnabled", next.bankAutoTrackEnabled)
            .putBoolean("homeBillsExpanded", next.homeBillsExpanded)
            .putBoolean("homeQuestsExpanded", next.homeQuestsExpanded)
            .putBoolean("homeChartExpanded", next.homeChartExpanded)
            .putLong("fixedAllowance", next.fixedAllowance)
            .putLong("expectedBonus", next.expectedBonus)
            .putLong("bonusBase", next.bonusBase)
            .putFloat("bonusPercent", next.bonusPercent)
            .putBoolean("bonusDeductNdfl", next.bonusDeductNdfl)
            .putLong("lastPullServerMs", next.lastPullServerMs)
            .apply()
        state.value = next
    }
}
