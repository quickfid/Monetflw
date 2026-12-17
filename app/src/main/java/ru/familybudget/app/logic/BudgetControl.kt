package ru.familybudget.app.logic

import ru.familybudget.app.data.AppSettings
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.Operation
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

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

data class CategoryShare(
    val name: String,
    val spentCents: Long,
    val percent: Double
)

/** Сравнение темпа расходов текущего месяца с прошлым месяцем на ту же дату. */
data class PaceComparison(
    val currentSpent: Long,
    val previousSpent: Long,
    val deltaCents: Long,
    val deltaPercent: Double,
    val comparedDay: Int,
    val prevYm: YearMonth
)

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
        return c.contains("зарплат") || c.contains("аванс") || c.contains("пособи") || c.contains("оклад")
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
        val monthlyLimit = if (totalIncome > 0L) (totalIncome - mandatoryTotal).coerceAtLeast(0L) else 0L

        val freeOps = md.ops.filter { isFreeExpense(it, md.mandatoryOpIds) }
        val spentMonth = freeOps.sumOf { it.amountCents }
        val remainingMonth = monthlyLimit - spentMonth

        val usedPercent = if (monthlyLimit > 0L) (spentMonth.toDouble() / monthlyLimit.toDouble()) * 100.0 else 0.0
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

        val avgPerDay = if (elapsedDays > 0) Math.round(spentMonth.toDouble() / elapsedDays.toDouble()) else 0L
        val projectedMonth = when {
            isPast -> spentMonth
            elapsedDays > 0 -> Math.round(spentMonth.toDouble() * daysInMonth.toDouble() / elapsedDays.toDouble())
            else -> 0L
        }
        val projectedTotalWithMandatory = projectedMonth + mandatoryTotal
        val projectedRemaining = monthlyLimit - projectedMonth
        val hasEnoughData = elapsedDays >= 3 && spentMonth > 0L

        val elapsedPct = if (daysInMonth > 0) (elapsedDays.toDouble() / daysInMonth.toDouble()) * 100.0 else 0.0
        val status = when {
            monthlyLimit <= 0L -> BudgetPaceStatus.NO_BUDGET
            remainingMonth < 0L -> BudgetPaceStatus.EXCEEDED
            isCurrent && elapsedDays >= 2 && (usedPercent > elapsedPct + 20.0 || (hasEnoughData && projectedMonth > (monthlyLimit * 110L) / 100L)) ->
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
        today: LocalDate
    ): Pair<Long, List<CategoryShare>> {
        val todayEpoch = today.toEpochDay()
        val weekStartEpoch = today.minusDays(6).toEpochDay()
        val filtered = monthOps.filter { op ->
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
            .groupBy { it.category.ifBlank { "Прочие расходы" } }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amountCents }
                CategoryShare(cat, sum, (sum.toDouble() / total.toDouble()) * 100.0)
            }
            .sortedByDescending { it.spentCents }
        return total to shares
    }

    fun formatPercent(p: Double): String {
        val rounded = (p * 10.0).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) "${rounded.toInt()}%" else "${"%.1f".format(rounded).replace('.', ',')}%"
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

        if (rem <= 0L) {
            val deficit = -rem
            list += PlusAdvice(
                strategy = "Антикризис · Заморозка",
                headline = "Лимит превышен на ${Fmt.money(deficit, cur, false)}",
                detail = "Устройте 2–3 дня без лишних трат, чтобы не увеличивать минус до конца месяца.",
                dailyTargetCents = 0L,
                targetPlusCents = 0L
            )
            return list
        }

        // Стратегия 1 (главная): выбранный % на подушку безопасности + реальный прогноз по текущим тратам
        val pct = savingsPercent.coerceIn(1, 50)
        val baseForCushion = if (totalIncomeCents > 0L) totalIncomeCents else snap.monthlyLimit
        val cushionTarget = (baseForCushion * pct.toLong()) / 100L
        val dailyForCushion = ((rem - cushionTarget).coerceAtLeast(0L)) / days
        val yearTarget = cushionTarget * 12L
        val nbsp = "\u00A0"
        val paceText = if (snap.hasEnoughDataForForecast) {
            val projStr = if (snap.projectedRemaining >= 0L) {
                "+${Fmt.money(snap.projectedRemaining, cur, false).replace(" ", nbsp)}"
            } else {
                "−${Fmt.money(-snap.projectedRemaining, cur, false).replace(" ", nbsp)}"
            }
            "Сейчас: ~${Fmt.money(snap.avgPerDay, cur, false).replace(" ", nbsp)}/день → итог месяца $projStr\nЗа год с подушкой: +${Fmt.money(yearTarget, cur, false).replace(" ", nbsp)}"
        } else {
            "Держите этот лимит $days дн. — за год накопите +${Fmt.money(yearTarget, cur, false).replace(" ", nbsp)}"
        }
        list += PlusAdvice(
            strategy = "Ваша подушка · $pct%",
            headline = "До ${Fmt.money(dailyForCushion, cur, false).replace(" ", nbsp)}/день → +${Fmt.money(cushionTarget, cur, false).replace(" ", nbsp)} в мес.",
            detail = paceText,
            dailyTargetCents = dailyForCushion,
            targetPlusCents = cushionTarget
        )

        // Стратегия 1: Правило 50/30/20 (отложить 20% от остатка в плюс)
        val save20 = (rem * 20L) / 100L
        val daily20 = (rem - save20) / days
        list += PlusAdvice(
            strategy = "Стратегия 50/30/20",
            headline = "До ${Fmt.money(daily20, cur, false)}/день → выйдете в +${Fmt.money(save20, cur, false)}",
            detail = "20% остатка уходит в накопления, а на каждый из $days дн. остаётся комфортный лимит.",
            dailyTargetCents = daily20,
            targetPlusCents = save20
        )

        // Стратегия 2: Мягкая подушка +10%
        val save10 = (rem * 10L) / 100L
        val daily10 = (rem - save10) / days
        list += PlusAdvice(
            strategy = "Мягкая подушка +10%",
            headline = "До ${Fmt.money(daily10, cur, false)}/день → гарантированный +${Fmt.money(save10, cur, false)}",
            detail = "Легко держать без стресса: режем дневной лимит всего на 10%.",
            dailyTargetCents = daily10,
            targetPlusCents = save10
        )

        // Стратегия 3: Ускоренный плюс +30% («Сначала заплати себе»)
        val save30 = (rem * 30L) / 100L
        val daily30 = (rem - save30) / days
        list += PlusAdvice(
            strategy = "Сначала заплати себе +30%",
            headline = "Держите ${Fmt.money(daily30, cur, false)}/день → накопите +${Fmt.money(save30, cur, false)}",
            detail = "Интенсивный режим на $days дн.: переводите остаток дня в копилку вечером.",
            dailyTargetCents = daily30,
            targetPlusCents = save30
        )

        return list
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
        val fromEpoch = today.minusDays(60).toEpochDay()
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
