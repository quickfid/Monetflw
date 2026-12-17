package ru.familybudget.app.logic

import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.Operation
import ru.familybudget.app.data.PlanItem
import java.time.LocalDate
import java.time.YearMonth

enum class TrophyTier(val label: String, val xp: Int) {
    BRONZE("Бронза", 15),
    SILVER("Серебро", 30),
    GOLD("Золото", 90),
    PLATINUM("Платина", 300)
}

data class Badge(
    val emoji: String,
    val title: String,
    val unlocked: Boolean,
    val hint: String = "",
    val tier: TrophyTier = TrophyTier.BRONZE
)

data class GameState(
    val xp: Int,
    val level: Int,
    val title: String,
    val avatar: String,
    val progress: Float,
    val xpToNext: Int,
    val streak: Int,
    val badges: List<Badge>
)

/** Игровой слой: опыт, уровни, серия дней и награды. Всё считается из данных, ничего отдельно не хранится. */
object Game {
    private const val XP_PER_LEVEL = 300

    private val titles = listOf(
        "Новичок", "Копилка", "Экономист", "Финансист",
        "Мастер бюджета", "Гроссмейстер", "Финансовый магнат", "Легенда"
    )
    private val avatars = listOf("🐣", "🐷", "🦊", "🦉", "🐉", "🦁", "💎", "👑")

    fun compute(
        ops: List<Operation>,
        plans: List<PlanItem>,
        mandatory: List<Mandatory>,
        today: LocalDate,
        noSpendDays: Set<String> = emptySet()
    ): GameState {
        val todayDay = today.toEpochDay()
        val expenseDays = HashSet<Long>()
        val expenseByMonth = HashMap<String, Long>()
        val incomeByMonth = HashMap<String, Long>()
        val expenseCategories = HashSet<String>()
        val persons = HashSet<String>()
        val accounts = HashSet<String>()
        val opsByMonth = HashMap<YearMonth, MutableList<Operation>>()
        var withNotes = 0
        var hasIncome = false
        var hasTransfer = false

        val pastOrTodayOps = ops.filter { it.date <= todayDay }
        for (o in pastOrTodayOps) {
            val ym = YearMonth.from(LocalDate.ofEpochDay(o.date))
            val k = ym.toString()
            opsByMonth.getOrPut(ym) { ArrayList() }.add(o)
            if (o.type == OpType.EXPENSE) {
                expenseByMonth[k] = (expenseByMonth[k] ?: 0L) + o.amountCents
                expenseDays.add(o.date)
                val cat = o.category.trim().lowercase()
                if (cat.isNotEmpty()) expenseCategories.add(cat)
            }
            if (o.type == OpType.INCOME) {
                incomeByMonth[k] = (incomeByMonth[k] ?: 0L) + o.amountCents
                hasIncome = true
            }
            if (o.type == OpType.TRANSFER) {
                hasTransfer = true
            }
            if (o.comment.isNotBlank()) withNotes++
            val p = o.person.trim().lowercase()
            if (p.isNotEmpty()) persons.add(p)
            val acc = o.account.trim().lowercase()
            if (acc.isNotEmpty()) accounts.add(acc)
            val dest = o.destAccount.trim().lowercase()
            if (dest.isNotEmpty()) accounts.add(dest)
        }

        // Подтверждённые дни без трат: дата корректна, не в будущем и реально без расходов
        val verifiedNoSpendEpochs = noSpendDays.mapNotNull { raw ->
            runCatching { LocalDate.parse(raw.trim()).toEpochDay() }.getOrNull()
        }.filter { it <= todayDay && it !in expenseDays }.toHashSet()

        // Оплаченные обязательные платежи (и по галочке, и по авто-зачёту за каждый месяц)
        val paidOps = if (mandatory.isEmpty()) {
            pastOrTodayOps.filter { it.mandatoryId != null }
                .map { YearMonth.from(LocalDate.ofEpochDay(it.date)) to it.mandatoryId }
                .distinct()
                .size
        } else {
            opsByMonth.values.sumOf { mOps ->
                Stats.matchMandatoryPayments(mOps, mandatory).first.size
            }
        }
        val validPlans = plans.filter { it.amountCents > 0L && runCatching { YearMonth.parse(it.ym) }.isSuccess }
        val planMonths = validPlans.map { it.ym }.distinct().size
        val days = (pastOrTodayOps.map { it.date } + verifiedNoSpendEpochs).distinct().sorted()
        val daySet = days.toHashSet()

        var streak = 0
        var cursor = if (daySet.contains(todayDay)) todayDay else todayDay - 1
        while (daySet.contains(cursor)) {
            streak++
            cursor--
        }
        var best = 0
        var run = 0
        var prev = Long.MIN_VALUE
        for (d in days) {
            run = if (d == prev + 1) run + 1 else 1
            if (run > best) best = run
            prev = d
        }

        val currentYm = YearMonth.from(today)
        fun isCompletedMonth(k: String): Boolean =
            runCatching { YearMonth.parse(k).isBefore(currentYm) }.getOrDefault(false)

        val planTotals = validPlans.groupBy { it.ym }.mapValues { e -> e.value.sumOf { it.amountCents } }
        val keptPlan = planTotals.any { (k, total) ->
            isCompletedMonth(k) && total > 0 && (expenseByMonth[k] ?: 0L) > 0 && (expenseByMonth[k] ?: 0L) <= total
        }
        val saver = incomeByMonth.any { (k, income) ->
            isCompletedMonth(k) && income > 0 && (expenseByMonth[k] ?: 0L) > 0 && (expenseByMonth[k] ?: 0L) * 10L <= income * 9L
        }
        val superSaver = incomeByMonth.any { (k, income) ->
            isCompletedMonth(k) && income > 0 && (expenseByMonth[k] ?: 0L) > 0 && (expenseByMonth[k] ?: 0L) * 4L <= income * 3L
        }
        // Дни без трат считаются только по реально подтверждённым дням (пропуск приложения не даёт бесплатные трофеи)
        val zeroSpendDays = verifiedNoSpendEpochs.size
        val weekendZeroSpend = verifiedNoSpendEpochs.any { d ->
            val dow = LocalDate.ofEpochDay(d).dayOfWeek
            dow == java.time.DayOfWeek.SATURDAY || dow == java.time.DayOfWeek.SUNDAY
        }
        val zeroSpendDay = zeroSpendDays >= 1
        val incomeMonths = incomeByMonth.size

        val coreBadges = listOf(
            // Бронза (+15 XP) — первые шаги и базовые привычки
            Badge("🌱", "Первый шаг", pastOrTodayOps.isNotEmpty(), "Запишите свою первую операцию", TrophyTier.BRONZE),
            Badge("💰", "Первый доход", hasIncome, "Добавьте первый доход в бюджет", TrophyTier.BRONZE),
            Badge("🔟", "Десятка", pastOrTodayOps.size >= 10, "Запишите 10 операций", TrophyTier.BRONZE),
            Badge("📝", "Первая заметка", withNotes >= 3, "Добавьте заметки к 3 операциям", TrophyTier.BRONZE),
            Badge("🔥", "3 дня подряд", best >= 3, "Ведите учёт 3 дня без перерыва", TrophyTier.BRONZE),
            Badge("📋", "План месяца", planMonths >= 1, "Составьте первый план бюджета", TrophyTier.BRONZE),
            Badge("🧘", "День без трат", zeroSpendDay, "Подтвердите хотя бы 1 день без единого расхода", TrophyTier.BRONZE),
            Badge("🛒", "Разнообразие", expenseCategories.size >= 5, "Используйте 5 разных категорий расходов", TrophyTier.BRONZE),
            Badge("☑️", "Первый платёж", paidOps >= 1, "Отметьте первый обязательный платёж", TrophyTier.BRONZE),
            Badge("✅", "Платежи в срок", paidOps >= 3, "Отметьте 3 обязательных платежа", TrophyTier.BRONZE),
            Badge("👨‍👩‍👧", "Командная работа", persons.size >= 2, "Добавьте операции от 2 и более участников", TrophyTier.BRONZE),
            Badge("🔄", "Первый перевод", hasTransfer, "Сделайте перевод между своими счетами", TrophyTier.BRONZE),
            Badge("💳", "Два счёта", accounts.size >= 2, "Ведите учёт по 2 и более счетам", TrophyTier.BRONZE),
            Badge("🌿", "Выходной без трат", weekendZeroSpend, "Подтвердите субботу или воскресенье без расходов", TrophyTier.BRONZE),

            // Серебро (+30 XP) — уверенная финансовая дисциплина
            Badge("⚡", "Неделя подряд", best >= 7, "Ведите учёт 7 дней подряд", TrophyTier.SILVER),
            Badge("🏆", "Железная привычка", best >= 14, "Серия из 14 дней подряд", TrophyTier.SILVER),
            Badge("✍️", "Внимание к деталям", withNotes >= 10, "Добавьте заметку к 10 операциям", TrophyTier.SILVER),
            Badge("📚", "Аккуратный архив", withNotes >= 30, "Добавьте заметки к 30 операциям", TrophyTier.SILVER),
            Badge("📒", "25 записей", pastOrTodayOps.size >= 25, "Зафиксируйте 25 операций", TrophyTier.SILVER),
            Badge("🧾", "50 записей", pastOrTodayOps.size >= 50, "Зафиксируйте 50 операций", TrophyTier.SILVER),
            Badge("🗂️", "10 категорий", expenseCategories.size >= 10, "Используйте 10 разных категорий расходов", TrophyTier.SILVER),
            Badge("📆", "Два месяца плана", planMonths >= 2, "Запланируйте бюджет на 2 месяца", TrophyTier.SILVER),
            Badge("📅", "Стратег", planMonths >= 3, "Запланируйте бюджет на 3 разных месяца", TrophyTier.SILVER),
            Badge("🛡️", "Без просрочек", paidOps >= 10, "Отметьте 10 обязательных платежей", TrophyTier.SILVER),
            Badge("🐷", "Накопитель", saver, "Закройте месяц с экономией от 10% дохода", TrophyTier.SILVER),
            Badge("📈", "Стабильный доход", incomeMonths >= 3, "Зафиксируйте доходы в 3 разных месяцах", TrophyTier.SILVER),
            Badge("🍃", "3 дня без трат", zeroSpendDays >= 3, "Подтвердите 3 дня без единого расхода", TrophyTier.SILVER),

            // Золото (+90 XP) — мастерство бюджета
            Badge("💎", "Месяц дисциплины", best >= 30, "Серия из 30 дней подряд", TrophyTier.GOLD),
            Badge("🌟", "2 месяца подряд", best >= 60, "Серия из 60 дней подряд", TrophyTier.GOLD),
            Badge("☀️", "100 дней подряд", best >= 100, "Ведите учёт 100 дней без перерыва", TrophyTier.GOLD),
            Badge("💯", "100 записей", pastOrTodayOps.size >= 100, "Зафиксируйте 100 операций", TrophyTier.GOLD),
            Badge("🚀", "Профи учёта", pastOrTodayOps.size >= 250, "Зафиксируйте 250 операций", TrophyTier.GOLD),
            Badge("🏛️", "500 записей", pastOrTodayOps.size >= 500, "Зафиксируйте 500 операций", TrophyTier.GOLD),
            Badge("🗓️", "Полгода плана", planMonths >= 6, "Запланируйте бюджет на 6 месяцев", TrophyTier.GOLD),
            Badge("🗓", "Год с бюджетом", planMonths >= 12, "Запланируйте бюджет на 12 месяцев", TrophyTier.GOLD),
            Badge("🎯", "В рамках плана", keptPlan, "Закройте месяц без превышения плана", TrophyTier.GOLD),
            Badge("👑", "Супер-копилка", superSaver, "Закройте месяц с экономией от 25% дохода", TrophyTier.GOLD),
            Badge("🕊️", "Мастер экономии", zeroSpendDays >= 10, "Подтвердите 10 дней без единого расхода", TrophyTier.GOLD)
        )

        val allUnlocked = coreBadges.all { it.unlocked }
        val platinum = Badge(
            "🏆",
            "Платина · Мастер",
            allUnlocked,
            "Соберите все ${coreBadges.size} бронзовых, серебряных и золотых трофеев",
            TrophyTier.PLATINUM
        )
        val badges = listOf(platinum) + coreBadges

        val badgeXp = badges.filter { it.unlocked }.sumOf { it.tier.xp }
        val noSpendXp = verifiedNoSpendEpochs.size * 20
        val xp = pastOrTodayOps.size * 10 + paidOps * 15 + planMonths * 100 + best * 5 + noSpendXp + badgeXp
        val level = xp / XP_PER_LEVEL + 1
        val idx = (level - 1).coerceAtMost(titles.size - 1)

        return GameState(
            xp = xp,
            level = level,
            title = titles[idx],
            avatar = avatars[idx],
            progress = (xp % XP_PER_LEVEL).toFloat() / XP_PER_LEVEL,
            xpToNext = XP_PER_LEVEL - xp % XP_PER_LEVEL,
            streak = streak,
            badges = badges
        )
    }
}
