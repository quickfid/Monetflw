package ru.familybudget.app.logic

import ru.familybudget.app.data.Account
import ru.familybudget.app.data.AppSettings
import ru.familybudget.app.data.Category
import ru.familybudget.app.data.InterestEntry
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.Operation
import ru.familybudget.app.data.PlanItem
import java.time.LocalDate
import java.time.YearMonth

/** Все расчёты по одному месяцу в одном месте: считаются один раз и используются несколькими экранами. */
data class MonthData(
    val ym: YearMonth,
    val ops: List<Operation>,
    val summary: MonthSummary,
    val paid: Set<Long>,
    val hasPlan: Boolean,
    /** План по категориям на этот месяц (если плана нет — лимиты категорий по умолчанию). */
    val limits: Map<String, Long>,
    val planTotal: Long,
    val budget: Long,
    val spentByCategory: Map<String, Long>,
    val forecast: Forecast,
    /** ID операций месяца, зачтённых в счёт обязательных платежей (по галочке или авто-зачёту). */
    val mandatoryOpIds: Set<Long> = emptySet(),
    /** Начисленные проценты по вкладам за этот месяц (учитываются в доходе, если выключен excludeInterestFromIncome). */
    val depositInterestCents: Long = 0L,
    /** Слой 1 плана: сумма активных обязательных платежей и сплитов за этот месяц. */
    val mandatoryPlanTotal: Long = 0L,
    /** Слой 2 плана: гибкие лимиты по категориям (без дублирования сумм, уже учтённых в обязательных платежах). */
    val flexLimits: Map<String, Long> = emptyMap(),
    /** Сумма гибких лимитов (Слой 2). */
    val flexPlanTotal: Long = 0L,
    /** Итоговый план месяца = обязательные и сплиты + лимиты на жизнь. */
    val combinedPlanTotal: Long = 0L,
    /** Свободные расходы месяца (исключая операции обязательных платежей) по категориям. */
    val flexSpentByCategory: Map<String, Long> = emptyMap(),
    /** Свободные расходы в категориях без лимита («Вне плана»). */
    val offPlanSpentByCategory: Map<String, Long> = emptyMap(),
    /** Сумма всех трат вне плана. */
    val offPlanSpent: Long = 0L,
    /** Все фактические расходы месяца (обязательные + по плану + вне плана). */
    val totalSpent: Long = 0L,
    /** Эффективный доход месяца (зарплата/пособие + премии/доп.доходы + проценты при настройке). */
    val effectiveIncome: Long = 0L,
    /** Слой 3 плана: резерв (доход − итоговый план; может быть отрицательным при дефиците). */
    val planReserve: Long = 0L
)

/** Результат расчёта премии по KPI (единая формула для «Зарплата и премия» и «Настройка месяца»). */
data class KpiBonusResult(
    val bonusCents: Long,
    val personalCoeff: Double,
    val companyCoeff: Double
)

object Plans {
    fun key(ym: YearMonth): String = ym.toString()

    /** Единый расчёт KPI-премии: личный оборот × 0,5% × коэфф. продаж × коэфф. плана компании. */
    fun calculateKpiBonus(
        turnoverCents: Long,
        companyPlanDone: Boolean,
        wasOnVacation: Boolean = false
    ): KpiBonusResult {
        val safeTurnover = turnoverCents.coerceAtLeast(0L)
        val turnoverRub = safeTurnover.toDouble() / 100.0
        val rawPersonalCoeff = when {
            turnoverRub < 2_000_000.0 -> 0.5
            turnoverRub < 3_000_000.0 -> 0.8
            turnoverRub < 5_000_000.0 -> 1.0
            turnoverRub < 6_000_000.0 -> 1.3
            turnoverRub < 7_000_000.0 -> 1.4
            turnoverRub < 8_000_000.0 -> 1.5
            turnoverRub < 9_000_000.0 -> 1.6
            turnoverRub < 10_000_000.0 -> 1.7
            else -> 2.0
        }
        val personalCoeff = if (wasOnVacation && rawPersonalCoeff < 1.0) 1.0 else rawPersonalCoeff
        val companyCoeff = if (companyPlanDone) 1.1 else 1.0
        val bonusCents = if (safeTurnover > 0L) {
            (safeTurnover.toDouble() * 0.005 * personalCoeff * companyCoeff).toLong()
        } else {
            0L
        }
        return KpiBonusResult(bonusCents, personalCoeff, companyCoeff)
    }

    /**
     * Окно авто-напоминания настройки нового месяца:
     * - 28..31 число → предлагаем настроить следующий месяц;
     * - 1..5 число → предлагаем настроить текущий месяц;
     * - 6..27 число → предлагаем текущий месяц, только если плана на него ещё нет (и настройка не отложена).
     */
    fun suggestedSetupMonth(today: LocalDate, hasPlanForCurrentMonth: Boolean = true): YearMonth? = when {
        today.dayOfMonth >= 28 -> YearMonth.from(today).plusMonths(1)
        today.dayOfMonth <= 5 -> YearMonth.from(today)
        !hasPlanForCurrentMonth -> YearMonth.from(today)
        else -> null
    }

    /** Сумма активных обязательных платежей/сплитов, относящихся к указанной категории. */
    fun mandatorySumForCategory(categoryName: String, activeMandatory: List<Mandatory>): Long {
        val key = categoryName.trim().lowercase()
        if (key.isEmpty()) return 0L
        return activeMandatory
            .filter { m ->
                val mCat = m.category.trim().lowercase()
                val mName = m.name.trim().lowercase()
                mCat == key || mName == key
            }
            .sumOf { it.amountCents }
    }

    fun hasPlan(plans: List<PlanItem>, ym: YearMonth): Boolean =
        plans.any { it.ym == key(ym) && it.amountCents > 0L }

    fun limitsFor(plans: List<PlanItem>, categories: List<Category>, ym: YearMonth): Map<String, Long> {
        val rows = plans.filter { it.ym == key(ym) && it.amountCents > 0L }
        return if (rows.isNotEmpty()) {
            rows.associate { it.category.trim() to it.amountCents }
        } else {
            categories.filter { !it.isIncome && it.limitCents > 0L }.associate { it.name.trim() to it.limitCents }
        }
    }

    fun monthData(
        ops: List<Operation>,
        accounts: List<Account>,
        mandatory: List<Mandatory>,
        plans: List<PlanItem>,
        categories: List<Category>,
        settings: AppSettings,
        ym: YearMonth,
        today: LocalDate,
        interest: List<InterestEntry> = emptyList()
    ): MonthData {
        val monthOps = Stats.opsInMonth(ops, ym)
        val activeMandatory = mandatory.filter { settings.isMandatoryActive(it.name, ym) }
        val matched = Stats.matchMandatoryPayments(monthOps, activeMandatory)
        val (paid, mandatoryOpIds) = matched
        val accountNames = accounts.map { it.name }.toSet()
        val summary = Stats.monthSummary(ops, ym, accounts.sumOf { it.initialCents }, activeMandatory, paid, accountNames)
        val monthHasPlan = hasPlan(plans, ym)
        val limits = limitsFor(plans, categories, ym)
        val planTotal = limits.values.sum()
        // Если у месяца есть свой план — используем его, чтобы план будущего месяца не переписывал прошлые/текущий.
        val budget = when {
            monthHasPlan && planTotal > 0L -> planTotal
            settings.monthlyBudget > 0L -> settings.monthlyBudget
            else -> planTotal
        }
        val canonicalByLower = HashMap<String, String>()
        categories.forEach { c -> canonicalByLower[c.name.trim().lowercase()] = c.name.trim() }
        limits.keys.forEach { k -> canonicalByLower[k.trim().lowercase()] = k.trim() }
        fun canonicalCat(rawCategory: String): String {
            val raw = rawCategory.trim()
            return if (raw.isBlank()) "Прочие расходы" else (canonicalByLower[raw.lowercase()] ?: raw)
        }
        val expenseOps = monthOps.filter { it.type == OpType.EXPENSE }
        val spent = expenseOps
            .groupBy { canonicalCat(it.category) }
            .mapValues { entry -> entry.value.sumOf { it.amountCents } }

        // 3-слойная модель плана:
        // 1) Обязательные платежи и сплиты
        val mandatoryPlanTotal = activeMandatory.sumOf { it.amountCents }
        // 2) Гибкие лимиты на жизнь (вычитаем суммы, уже покрытые обязательными платежами, чтобы не было двойного счёта)
        val flexLimits = LinkedHashMap<String, Long>()
        for ((cat, limitAmt) in limits) {
            if (limitAmt <= 0L) continue
            val mandCovered = mandatorySumForCategory(cat, activeMandatory)
            val remainingFlex = limitAmt - mandCovered
            if (remainingFlex > 0L) {
                flexLimits[cat] = remainingFlex
            }
        }
        val flexPlanTotal = flexLimits.values.sum()
        val combinedPlanTotal = mandatoryPlanTotal + flexPlanTotal
        val freeSpentByCategory = expenseOps
            .filter { BudgetControl.isFreeExpense(it, mandatoryOpIds) }
            .groupBy { canonicalCat(it.category) }
            .mapValues { entry -> entry.value.sumOf { it.amountCents } }
        val offPlanSpentByCategory = freeSpentByCategory.filter { (cat, amt) ->
            amt > 0L && cat !in flexLimits
        }
        val offPlanSpent = offPlanSpentByCategory.values.sum()
        val totalSpent = summary.expense

        val ymKey = key(ym)
        val depInterest = interest.filter { it.ym == ymKey }.sumOf { it.amountCents }
        val isPastMonth = ym.isBefore(YearMonth.from(today))
        val effectiveIncome = BudgetControl.computeEffectiveIncome(monthOps, settings, depInterest, isPastMonth = isPastMonth)
        val planReserve = effectiveIncome - combinedPlanTotal
        val forecast = Stats.forecast(
            monthOps = monthOps,
            ym = ym,
            today = today,
            summary = summary,
            budget = budget,
            expectedIncome = effectiveIncome,
            limits = limits,
            mandatory = activeMandatory,
            precomputedMatch = matched
        )
        return MonthData(
            ym = ym,
            ops = monthOps,
            summary = summary,
            paid = paid,
            hasPlan = monthHasPlan,
            limits = limits,
            planTotal = planTotal,
            budget = budget,
            spentByCategory = spent,
            forecast = forecast,
            mandatoryOpIds = mandatoryOpIds,
            depositInterestCents = depInterest,
            mandatoryPlanTotal = mandatoryPlanTotal,
            flexLimits = flexLimits,
            flexPlanTotal = flexPlanTotal,
            combinedPlanTotal = combinedPlanTotal,
            flexSpentByCategory = freeSpentByCategory,
            offPlanSpentByCategory = offPlanSpentByCategory,
            offPlanSpent = offPlanSpent,
            totalSpent = totalSpent,
            effectiveIncome = effectiveIncome,
            planReserve = planReserve
        )
    }

    /** Заготовка плана для месяца: прошлый план → лимиты категорий → пусто. */
    fun suggest(plans: List<PlanItem>, categories: List<Category>, ym: YearMonth): Map<String, Long> {
        val current = plans.filter { it.ym == key(ym) && it.amountCents > 0L }
        if (current.isNotEmpty()) return current.associate { it.category.trim() to it.amountCents }
        val previous = plans.asSequence()
            .filter { it.amountCents > 0L }
            .mapNotNull { runCatching { YearMonth.parse(it.ym) }.getOrNull() }
            .filter { it.isBefore(ym) }
            .maxOrNull()
        if (previous != null) {
            val prevKey = key(previous)
            return plans.filter { it.ym == prevKey && it.amountCents > 0L }.associate { it.category.trim() to it.amountCents }
        }
        return categories.filter { !it.isIncome && it.limitCents > 0L }.associate { it.name.trim() to it.limitCents }
    }

    /** Расходные категории в порядке плана. */
    fun orderedExpenseCategories(categories: List<Category>): List<String> =
        categories.filter { !it.isIncome }.map { it.name }.sortedBy { Fmt.planRank(it) }
}
