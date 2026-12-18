package ru.familybudget.app.logic

import ru.familybudget.app.data.AppSettings
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.Operation
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class BudgetPeriod(val label: String) {
    TODAY("Сегодня"),
    WEEK("Неделя"),
    MONTH("Месяц")
}

enum class BudgetPaceStatus(val badge: String, val message: String) {
    NO_BUDGET("Задайте бюджет", "Укажите доход или план на месяц для контроля расходов."),
    ON_TRACK("В рамках бюджета", "Вы укладываетесь в бюджет."),
    ABOVE_PACE("Расходы выше плана", "Расходы идут быстрее запланированного. Рекомендуем немного сократить траты."),
    RISK("Риск превышения", "При текущем темпе бюджет может быть превышен до конца месяца."),
    EXCEEDED("Бюджет превышен", "Вы превысили установленный бюджет.")
}

@androidx.compose.runtime.Immutable
data class CategoryShare(
    val name: String,
    val spentCents: Long,
    val percent: Double
)

/** Сравнение темпа расходов текущего месяца с прошлым месяцем на ту же дату. */
@androidx.compose.runtime.Immutable
data class PaceComparison(
    val currentSpent: Long,
    val previousSpent: Long,
    val deltaCents: Long,
    val deltaPercent: Double,
    val comparedDay: Int,
    val prevYm: YearMonth
)

@androidx.compose.runtime.Immutable
data class BudgetSnapshot(
    val monthlyLimit: Long,
    val mandatoryTotal: Long,
    val spentMonth: Long,
    val remainingMonth: Long,
    val usedPercent: Double,
    val leftPercent: Double,
    val daysInMonth: Int,
    val elapsedDays: Int,
    val daysLeft: Int,
    val spentToday: Long,
    val dailyLimit: Long,
    val remainingToday: Long,
    val tomorrowDailyLimit: Long,
    val weeklyLimit: Long,
    val weekDaysCount: Int,
    val avgPerDay: Long,
    val projectedMonth: Long,
    val projectedRemaining: Long,
    val hasEnoughDataForForecast: Boolean,
    val status: BudgetPaceStatus,
    val isCurrentMonth: Boolean,
    /** Реальный эффективный доход месяца (фикс/зарплата + премии/подработки + проценты при выключенном excludeInterestFromIncome). */
    val effectiveIncome: Long = 0L,
    /** Единый прогноз всех трат за месяц: прогноз свободных трат + обязательные платежи. */
    val projectedTotalWithMandatory: Long = 0L
)

/**
 * Единый централизованный расчёт контроля бюджета (свободные расходы, лимиты, прогноз, структура).
 * Обязательные платежи и переводы/накопления НЕ смешиваются со свободными расходами и не вычитаются дважды.
 */
object BudgetControl {
    val DEFAULT_QUICK_CATEGORIES = listOf(
        "Продукты", "Транспорт", "Кафе и рестораны", "Покупки", "Прочие расходы"
    )

    fun isFreeExpense(op: Operation, mandatoryOpIds: Set<Long> = emptySet()): Boolean =
        op.type == OpType.EXPENSE && op.mandatoryId == null && op.id !in mandatoryOpIds

    /** Категории регулярного фиксированного дохода (не суммируются повторно с настройкой monthlyIncome + fixedAllowance). */
    private fun isFixedSalaryCategory(category: String): Boolean {
        val c = category.trim().lowercase()
        return c.contains("зарплат") ||
            c.contains("аванс") ||
            c.contains("пособи") ||
            c.contains("оклад") ||
            c == "зп" || c.startsWith("зп ") || c.endsWith(" зп") || c.contains(" зп ")
    }

    /**
     * Единый расчёт дохода месяца без двойного учёта зарплаты:
     * - для текущего и будущих месяцев: max(фикс. зарплата + пособие, записанные операции зарплаты/аванса/пособий) + доп. доходы + проценты;
     * - для прошлых месяцев: только реальные операции месяца + проценты (текущая зарплата из настроек не искажает историю).
     */
    fun computeEffectiveIncome(
        monthOps: List<Operation>,
        settings: AppSettings,
        depositInterestCents: Long = 0L,
        isPastMonth: Boolean = false
    ): Long {
        val plannedFixed = (settings.monthlyIncome + settings.fixedAllowance).coerceAtLeast(0L)
        var salaryOps = 0L
        var extraOps = 0L
        for (op in monthOps) {
            if (op.type != OpType.INCOME) continue
            if (isFixedSalaryCategory(op.category)) salaryOps += op.amountCents
            else extraOps += op.amountCents
        }
        val interestIncome = if (!settings.excludeInterestFromIncome) depositInterestCents.coerceAtLeast(0L) else 0L
        val baseSalary = if (isPastMonth) salaryOps else maxOf(plannedFixed, salaryOps)
        return baseSalary + extraOps + interestIncome
    }

    fun compute(
        md: MonthData,
        settings: AppSettings,
        today: LocalDate
    ): BudgetSnapshot {
        val ym = md.ym
        val currentYm = YearMonth.from(today)
        val isCurrent = ym == currentYm
        val isPast = ym.isBefore(currentYm)
        val daysInMonth = ym.lengthOfMonth().coerceAtLeast(1)
        val elapsedDays = when {
            isCurrent -> today.dayOfMonth.coerceIn(1, daysInMonth)
            isPast -> daysInMonth
            else -> 0
        }
        val daysLeft = when {
            isCurrent -> (daysInMonth - today.dayOfMonth + 1).coerceAtLeast(1)
            isPast -> 0
            else -> daysInMonth
        }

        val effectiveIncome = computeEffectiveIncome(md.ops, settings, md.depositInterestCents, isPastMonth = isPast)
        val totalIncome = if (effectiveIncome > 0L) effectiveIncome else md.budget
        val mandatoryTotal = md.summary.mandatoryTotal
        val rawMonthlyLimit = if (totalIncome > 0L) totalIncome - mandatoryTotal else 0L
        val monthlyLimit = rawMonthlyLimit.coerceAtLeast(0L)

        val freeOps = md.ops.filter { isFreeExpense(it, md.mandatoryOpIds) }
        val spentMonth = freeOps.sumOf { it.amountCents }
        val remainingMonth = if (totalIncome > 0L) rawMonthlyLimit - spentMonth else 0L

        val usedPercent = when {
            monthlyLimit > 0L -> (spentMonth.toDouble() / monthlyLimit.toDouble()) * 100.0
            totalIncome > 0L && remainingMonth < 0L -> 100.0
            else -> 0.0
        }
        val leftPercent = if (monthlyLimit > 0L) (100.0 - usedPercent).coerceAtLeast(0.0) else 0.0

        val todayEpoch = today.toEpochDay()
        val spentToday = if (isCurrent) {
            freeOps.filter { it.date == todayEpoch }.sumOf { it.amountCents }
        } else 0L

        // Дневной ориентир на начало сегодняшнего дня (сохраняет честный лимит дня, даже если сегодня случился перерасход)
        val remainingAtDayStart = remainingMonth + spentToday
        val dailyLimit = if (monthlyLimit > 0L && daysLeft > 0 && remainingAtDayStart > 0L) {
            remainingAtDayStart / daysLeft
        } else 0L
        val remainingToday = dailyLimit - spentToday
        val tomorrowDailyLimit = if (monthlyLimit > 0L && daysLeft > 1 && remainingMonth > 0L) {
            remainingMonth / (daysLeft - 1)
        } else 0L

        val weekDaysCount = if (daysLeft > 0) minOf(7, daysLeft) else 0
        val weeklyLimit = if (monthlyLimit > 0L && daysLeft > 0 && remainingMonth > 0L) {
            if (weekDaysCount >= daysLeft) remainingMonth
            else Math.round(remainingMonth.toDouble() * weekDaysCount.toDouble() / daysLeft.toDouble())
                .coerceAtMost(remainingMonth)
        } else 0L

        // Будущие операции внутри текущего месяца не должны завышать темп «в день» на ранних числах
        val paceSpent = if (isCurrent) {
            freeOps.filter { it.date <= todayEpoch }.sumOf { it.amountCents }
        } else spentMonth
        val avgPerDay = if (elapsedDays > 0) Math.round(paceSpent.toDouble() / elapsedDays.toDouble()) else 0L
        val projectedMonth = when {
            isPast -> spentMonth
            elapsedDays > 0 -> maxOf(spentMonth, Math.round(paceSpent.toDouble() * daysInMonth.toDouble() / elapsedDays.toDouble()))
            else -> 0L
        }
        val projectedTotalWithMandatory = projectedMonth + mandatoryTotal
        val projectedRemaining = (if (totalIncome > 0L) rawMonthlyLimit else 0L) - projectedMonth
        val hasEnoughData = elapsedDays >= 3 && paceSpent > 0L

        val elapsedPct = if (daysInMonth > 0) (elapsedDays.toDouble() / daysInMonth.toDouble()) * 100.0 else 0.0
        val status = when {
            totalIncome <= 0L -> BudgetPaceStatus.NO_BUDGET
            remainingMonth < 0L -> BudgetPaceStatus.EXCEEDED
            monthlyLimit <= 0L -> BudgetPaceStatus.ON_TRACK
            isCurrent && elapsedDays == 1 && usedPercent >= 50.0 -> BudgetPaceStatus.RISK
            isCurrent && elapsedDays == 1 && usedPercent >= 30.0 -> BudgetPaceStatus.ABOVE_PACE
            isCurrent && elapsedDays >= 2 && (usedPercent > elapsedPct + 20.0 || (hasEnoughData && projectedMonth.toDouble() > monthlyLimit.toDouble() * 1.10)) ->
                BudgetPaceStatus.RISK
            isCurrent && elapsedDays >= 2 && usedPercent > elapsedPct + 8.0 ->
                BudgetPaceStatus.ABOVE_PACE
            else -> BudgetPaceStatus.ON_TRACK
        }

        return BudgetSnapshot(
            monthlyLimit = monthlyLimit,
            mandatoryTotal = mandatoryTotal,
            spentMonth = spentMonth,
            remainingMonth = remainingMonth,
            usedPercent = usedPercent,
            leftPercent = leftPercent,
            daysInMonth = daysInMonth,
            elapsedDays = elapsedDays,
            daysLeft = daysLeft,
            spentToday = spentToday,
            dailyLimit = dailyLimit,
            remainingToday = remainingToday,
            tomorrowDailyLimit = tomorrowDailyLimit,
            weeklyLimit = weeklyLimit,
            weekDaysCount = weekDaysCount,
            avgPerDay = avgPerDay,
            projectedMonth = projectedMonth,
            projectedRemaining = projectedRemaining,
            hasEnoughDataForForecast = hasEnoughData,
            status = status,
            isCurrentMonth = isCurrent,
            effectiveIncome = effectiveIncome,
            projectedTotalWithMandatory = projectedTotalWithMandatory
        )
    }

    /** Структура всех расходов по категориям за выбранный период (совпадает с разделом «Траты»). */
    fun categoryBreakdown(
        monthOps: List<Operation>,
        period: BudgetPeriod,
        today: LocalDate,
        allOps: List<Operation>? = null
    ): Pair<Long, List<CategoryShare>> {
        val todayEpoch = today.toEpochDay()
        val weekStartEpoch = today.minusDays(6).toEpochDay()
        val source = if (period == BudgetPeriod.WEEK && allOps != null) allOps else monthOps
        val filtered = source.filter { op ->
            if (op.type != OpType.EXPENSE) return@filter false
            when (period) {
                BudgetPeriod.TODAY -> op.date == todayEpoch
                BudgetPeriod.WEEK -> op.date in weekStartEpoch..todayEpoch
                BudgetPeriod.MONTH -> true
            }
        }
        val total = filtered.sumOf { it.amountCents }
        if (total <= 0L) return 0L to emptyList()
        val shares = filtered
            .groupBy { it.category.trim().ifBlank { "Прочие расходы" } }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amountCents }
                CategoryShare(cat, sum, (sum.toDouble() / total.toDouble()) * 100.0)
            }
            .sortedByDescending { it.spentCents }
        return total to shares
    }

    fun formatPercent(p: Double): String {
        if (!p.isFinite()) return "0%"
        val tenths = (p * 10.0).roundToLong()
        return if (tenths % 10L == 0L) "${tenths / 10L}%"
        else String.format(Locale.US, "%.1f", tenths / 10.0).replace('.', ',') + "%"
    }

    /**
     * Совет по стратегиям выхода в плюс на основе текущего снимка бюджета.
     */
    data class PlusAdvice(
        val strategy: String,
        val headline: String,
        val detail: String,
        val dailyTargetCents: Long,
        val targetPlusCents: Long
    )

    fun buildPlusAdvices(
        snap: BudgetSnapshot,
        cur: String,
        totalIncomeCents: Long = 0L,
        savingsPercent: Int = 10
    ): List<PlusAdvice> {
        if (!snap.isCurrentMonth && snap.daysLeft == 0) {
            return emptyList()
        }
        if (snap.monthlyLimit <= 0L) {
            return listOf(
                PlusAdvice(
                    strategy = "Старт бюджета",
                    headline = "Добавьте доход или лимит на месяц",
                    detail = "Тогда рассчитаю, сколько можно тратить в день, чтобы закрыть месяц в плюс.",
                    dailyTargetCents = 0L,
                    targetPlusCents = 0L
                )
            )
        }
        val days = snap.daysLeft.coerceAtLeast(1)
        val rem = snap.remainingMonth
        val list = mutableListOf<PlusAdvice>()
        val nbsp = "\u00A0"
        fun fmtNbsp(cents: Long): String = Fmt.money(cents, cur, false).replace(" ", nbsp)

        if (rem <= 0L) {
            val deficit = -rem
            list += PlusAdvice(
                strategy = "Антикризис · Заморозка",
                headline = "Лимит превышен на ${fmtNbsp(deficit)}",
                detail = "Устройте 2–3 дня без лишних трат, чтобы не увеличивать минус до конца месяца.",
                dailyTargetCents = 0L,
                targetPlusCents = 0L
            )
            return list
        }

        // Стратегия 1 (главная): выбранный % на подушку безопасности + реальный прогноз по текущим тратам
        val pct = savingsPercent.coerceIn(1, 50)
        val baseForCushion = if (totalIncomeCents > 0L) totalIncomeCents else snap.monthlyLimit
        val idealCushionTarget = (baseForCushion * pct.toLong()) / 100L
        val achievableCushion = minOf(idealCushionTarget, rem)
        val dailyForCushion = ((rem - achievableCushion).coerceAtLeast(0L)) / days
        val yearTarget = idealCushionTarget * 12L
        val paceText = if (snap.hasEnoughDataForForecast) {
            val projStr = if (snap.projectedRemaining >= 0L) {
                "+${fmtNbsp(snap.projectedRemaining)}"
            } else {
                "−${fmtNbsp(-snap.projectedRemaining)}"
            }
            "Сейчас: ~${fmtNbsp(snap.avgPerDay)}/день → итог месяца $projStr\nЗа год с подушкой: +${fmtNbsp(yearTarget)}"
        } else {
            "Держите этот лимит $days дн. — за год накопите +${fmtNbsp(yearTarget)}"
        }
        val cushionHeadline = if (idealCushionTarget > rem) {
            "Максимум в подушку сейчас: +${fmtNbsp(achievableCushion)} (цель $pct% = ${fmtNbsp(idealCushionTarget)})"
        } else {
            "До ${fmtNbsp(dailyForCushion)}/день → +${fmtNbsp(achievableCushion)} в мес."
        }
        list += PlusAdvice(
            strategy = "Ваша подушка · $pct%",
            headline = cushionHeadline,
            detail = paceText,
            dailyTargetCents = dailyForCushion,
            targetPlusCents = achievableCushion
        )

        // Стратегия 2: Правило 50/30/20 (отложить 20% от остатка в плюс)
        val save20 = (rem * 20L) / 100L
        val daily20 = (rem - save20) / days
        list += PlusAdvice(
            strategy = "Стратегия 50/30/20",
            headline = "До ${fmtNbsp(daily20)}/день → выйдете в +${fmtNbsp(save20)}",
            detail = "20% остатка уходит в накопления, а на каждый из $days дн. остаётся комфортный лимит.",
            dailyTargetCents = daily20,
            targetPlusCents = save20
        )

        // Стратегия 3: Мягкая подушка +10%
        val save10 = (rem * 10L) / 100L
        val daily10 = (rem - save10) / days
        list += PlusAdvice(
            strategy = "Мягкая подушка +10%",
            headline = "До ${fmtNbsp(daily10)}/день → гарантированный +${fmtNbsp(save10)}",
            detail = "Легко держать без стресса: режем дневной лимит всего на 10%.",
            dailyTargetCents = daily10,
            targetPlusCents = save10
        )

        // Стратегия 4: Ускоренный плюс +30% («Сначала заплати себе»)
        val save30 = (rem * 30L) / 100L
        val daily30 = (rem - save30) / days
        list += PlusAdvice(
            strategy = "Сначала заплати себе +30%",
            headline = "Держите ${fmtNbsp(daily30)}/день → накопите +${fmtNbsp(save30)}",
            detail = "Интенсивный режим на $days дн.: переводите остаток дня в копилку вечером.",
            dailyTargetCents = daily30,
            targetPlusCents = save30
        )

        return list
    }

    enum class SavingsStrategyPace { ON_TRACK, REALISTIC, SLOW_DOWN, STRICT }

    /**
     * Выбираемая стратегия накопления подушки безопасности с живыми расчётами и рекомендацией под текущий темп.
     */
    data class SavingsStrategyOption(
        val id: String,
        val name: String,
        val tag: String,
        val recommended: Boolean,
        val description: String,
        val targetPercent: Int,
        val targetMonthCents: Long,
        val achievableCents: Long,
        val dailyTargetCents: Long,
        val yearForecastCents: Long,
        val pace: SavingsStrategyPace,
        val paceLabel: String,
        val recommendationTip: String
    )

    fun buildSavingsStrategies(
        snap: BudgetSnapshot,
        cur: String,
        totalIncomeCents: Long = 0L,
        customPercent: Int = 15
    ): List<SavingsStrategyOption> {
        val days = snap.daysLeft.coerceAtLeast(1)
        val rem = snap.remainingMonth.coerceAtLeast(0L)
        val baseIncome = if (totalIncomeCents > 0L) totalIncomeCents else snap.monthlyLimit.coerceAtLeast(0L)
        val nbsp = "\u00A0"
        fun fmtNbsp(cents: Long): String = Fmt.money(cents, cur, false).replace(" ", nbsp)

        fun evalPace(dailyTarget: Long): Pair<SavingsStrategyPace, String> {
            if (snap.monthlyLimit <= 0L || rem <= 0L) {
                return SavingsStrategyPace.STRICT to "Нужен запас"
            }
            if (!snap.hasEnoughDataForForecast || snap.avgPerDay <= 0L) {
                return SavingsStrategyPace.REALISTIC to "Реалистично"
            }
            val diff = snap.avgPerDay - dailyTarget
            return when {
                diff <= 0L -> SavingsStrategyPace.ON_TRACK to "Идёте с опережением"
                diff <= 700_00L -> SavingsStrategyPace.REALISTIC to "Реалистично"
                diff <= 1400_00L -> SavingsStrategyPace.SLOW_DOWN to "Нужно замедлить темп"
                else -> SavingsStrategyPace.STRICT to "Строгий режим"
            }
        }

        fun makeIncomeStrategy(
            id: String,
            name: String,
            tag: String,
            recommended: Boolean,
            pct: Int,
            desc: String,
            tipBuilder: (Long) -> String
        ): SavingsStrategyOption {
            val safePct = pct.coerceIn(5, 50)
            val targetMonth = (baseIncome * safePct.toLong()) / 100L
            val achievable = minOf(targetMonth, rem)
            val daily = ((rem - achievable).coerceAtLeast(0L)) / days
            val (pace, paceLabel) = evalPace(daily)
            return SavingsStrategyOption(
                id = id,
                name = name,
                tag = tag,
                recommended = recommended,
                description = desc,
                targetPercent = safePct,
                targetMonthCents = targetMonth,
                achievableCents = achievable,
                dailyTargetCents = daily,
                yearForecastCents = targetMonth * 12L,
                pace = pace,
                paceLabel = paceLabel,
                recommendationTip = tipBuilder(daily)
            )
        }

        val list = mutableListOf<SavingsStrategyOption>()

        // 1. Мягкий старт · 10%
        list += makeIncomeStrategy(
            id = "soft_10",
            name = "Мягкий старт",
            tag = "Без стресса",
            recommended = false,
            pct = 10,
            desc = "Откладываете 10% дохода. Легко соблюдать без резких ограничений в привычках."
        ) { daily ->
            val cut = (snap.avgPerDay - daily).coerceAtLeast(0L)
            if (cut > 0L && snap.hasEnoughDataForForecast) {
                "Самый комфортный темп: достаточно снизить средние траты всего на ${fmtNbsp(cut)}/день."
            } else {
                "Отлично вписывается в ваш текущий ритм — подушка растёт незаметно для бюджета."
            }
        }

        // 2. Классика 50/30/20 (Рекомендуем)
        list += makeIncomeStrategy(
            id = "rule_50_30_20",
            name = "Классика 50/30/20",
            tag = "Рекомендуем",
            recommended = true,
            pct = 20,
            desc = "Золотой стандарт: 50% на базовые нужды, 30% на жизнь, 20% в подушку безопасности."
        ) { daily ->
            val boosted = (daily.toDouble() * 1.28).roundToLong()
            if (daily > 0L) {
                "Если устроить 2 дня без лишних трат в неделю, комфортный лимит в остальные дни вырастет до ${fmtNbsp(boosted)}/день."
            } else {
                "Начните с начала следующего месяца: 20% дохода сразу откладывайте на отдельный счёт."
            }
        }

        // 3. 6 конвертов (Джар-метод · 25%)
        list += makeIncomeStrategy(
            id = "jars_25",
            name = "6 конвертов (Джар)",
            tag = "Порядок",
            recommended = false,
            pct = 25,
            desc = "15% в подушку + 10% на крупные цели и инвестиции. Чёткая дисциплина по долям."
        ) { _ ->
            "Разделите отложенную сумму в конце месяца: 60% на накопительный счёт, 40% на отдельную цель."
        }

        // 4. Сначала заплати себе · 30%
        list += makeIncomeStrategy(
            id = "pay_yourself_30",
            name = "Сначала заплати себе",
            tag = "Ускоренный рост",
            recommended = false,
            pct = 30,
            desc = "Интенсивный режим 30% от дохода. Подходит для быстрого рывка к финансовой цели."
        ) { _ ->
            "Переводите остаток дневного лимита на накопительный счёт каждый вечер — так проще удержать строгий темп."
        }

        // 5. Антистресс · −15% темпа (гибкая стратегия от реального ритма)
        val basePace = if (snap.avgPerDay > 0L) snap.avgPerDay else snap.dailyLimit
        val targetDailyCut = ((basePace.toDouble() * 0.85).roundToLong()).coerceAtLeast(0L)
        val projectedRestSpend = targetDailyCut * days.toLong()
        val cutSavings = (rem - projectedRestSpend).coerceAtLeast(0L)
        val cutPct = if (baseIncome > 0L) ((cutSavings.toDouble() / baseIncome.toDouble()) * 100.0).roundToInt().coerceIn(1, 50) else 15
        val (cutPace, cutPaceLabel) = evalPace(targetDailyCut)
        list += SavingsStrategyOption(
            id = "tails_flex",
            name = "Антистресс · −15% темпа",
            tag = "Гибкий",
            recommended = false,
            description = "Снижаете текущий средний темп на 15% и отправляете сэкономленные «хвостики» в копилку.",
            targetPercent = cutPct,
            targetMonthCents = cutSavings,
            achievableCents = minOf(cutSavings, rem),
            dailyTargetCents = targetDailyCut,
            yearForecastCents = cutSavings * 12L,
            pace = cutPace,
            paceLabel = cutPaceLabel,
            recommendationTip = "Не привязан к жёсткому % от дохода — адаптируется под реальный ритм трат этого месяца."
        )

        // 6. Своя цель (5..50%)
        val safeCustom = customPercent.coerceIn(5, 50)
        list += makeIncomeStrategy(
            id = "custom",
            name = "Своя цель",
            tag = "Настройка",
            recommended = false,
            pct = safeCustom,
            desc = "Задайте любой комфортный процент от дохода (от 5% до 50%) ползунком ниже."
        ) { daily ->
            "Ваш персональный ориентир — до ${fmtNbsp(daily)}/день на ближайшие $days дн."
        }

        return list
    }

    fun resolveActiveSavingsStrategy(
        strategies: List<SavingsStrategyOption>,
        strategyId: String
    ): SavingsStrategyOption {
        return strategies.firstOrNull { it.id == strategyId }
            ?: strategies.firstOrNull { it.id == "rule_50_30_20" }
            ?: strategies.first()
    }

    /**
     * Сравнивает расходы выбранного месяца до текущей даты (или конца месяца для прошлых)
     * с расходами прошлого месяца за аналогичное число дней.
     */
    fun compareWithPreviousMonth(
        allOps: List<Operation>,
        ym: YearMonth,
        today: LocalDate,
        mandatory: List<Mandatory>,
        settings: AppSettings,
        freeOnly: Boolean = true
    ): PaceComparison? {
        val currentYm = YearMonth.from(today)
        if (ym.isAfter(currentYm)) return null
        val cutoffDay = if (ym == currentYm) today.dayOfMonth else ym.lengthOfMonth()
        val prevYm = ym.minusMonths(1)
        val prevCutoff = minOf(cutoffDay, prevYm.lengthOfMonth())

        val curMonthOps = Stats.opsInMonth(allOps, ym)
        val curMandIds = if (freeOnly) {
            val active = mandatory.filter { settings.isMandatoryActive(it.name, ym) }
            Stats.matchedMandatoryOpIds(curMonthOps, active)
        } else emptySet()
        val curCutoffEpoch = ym.atDay(cutoffDay).toEpochDay()
        val curSpent = curMonthOps.filter { op ->
            op.type == OpType.EXPENSE && op.date <= curCutoffEpoch && (!freeOnly || isFreeExpense(op, curMandIds))
        }.sumOf { it.amountCents }

        val prevMonthOps = Stats.opsInMonth(allOps, prevYm)
        val prevMandIds = if (freeOnly) {
            val activePrev = mandatory.filter { settings.isMandatoryActive(it.name, prevYm) }
            Stats.matchedMandatoryOpIds(prevMonthOps, activePrev)
        } else emptySet()
        val prevCutoffEpoch = prevYm.atDay(prevCutoff).toEpochDay()
        val prevSpent = prevMonthOps.filter { op ->
            op.type == OpType.EXPENSE && op.date <= prevCutoffEpoch && (!freeOnly || isFreeExpense(op, prevMandIds))
        }.sumOf { it.amountCents }

        if (prevSpent <= 0L) return null
        val delta = curSpent - prevSpent
        val pct = (delta.toDouble() / prevSpent.toDouble()) * 100.0
        return PaceComparison(
            currentSpent = curSpent,
            previousSpent = prevSpent,
            deltaCents = delta,
            deltaPercent = pct,
            comparedDay = cutoffDay,
            prevYm = prevYm
        )
    }

    /**
     * Динамический топ частых расходных категорий за последние 60 дней (без обязательных).
     * Если частых категорий меньше [limit], дополняет из [fallback] без дублей.
     */
    fun topFrequentExpenseCategories(
        ops: List<Operation>,
        today: LocalDate,
        fallback: List<String> = DEFAULT_QUICK_CATEGORIES,
        limit: Int = 5
    ): List<String> {
        if (limit <= 0) return emptyList()
        val fromEpoch = today.minusDays(59).toEpochDay()
        val toEpoch = today.toEpochDay()
        val recent = ops.filter {
            it.type == OpType.EXPENSE &&
                it.mandatoryId == null &&
                it.category.isNotBlank() &&
                it.date in fromEpoch..toEpoch
        }
        val ranked = recent
            .groupBy { it.category.trim().lowercase() }
            .entries
            .sortedWith(
                compareByDescending<Map.Entry<String, List<Operation>>> { it.value.size }
                    .thenByDescending { e -> e.value.sumOf { it.amountCents } }
            )
            .map { e ->
                e.value.groupingBy { it.category.trim() }.eachCount().maxByOrNull { it.value }?.key
                    ?: e.value.first().category.trim()
            }

        val out = ArrayList<String>(limit)
        val seenLower = HashSet<String>()
        for (c in ranked) {
            if (out.size >= limit) break
            if (seenLower.add(c.lowercase())) out.add(c)
        }
        for (fb in fallback) {
            if (out.size >= limit) break
            if (seenLower.add(fb.lowercase())) out.add(fb)
        }
        return out
    }
}
