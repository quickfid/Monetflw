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
    val depositInterestCents: Long = 0L
)

object Plans {
    fun key(ym: YearMonth): String = ym.toString()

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
        val spent = monthOps.filter { it.type == OpType.EXPENSE }
            .groupBy { op ->
                val raw = op.category.trim()
                if (raw.isBlank()) "Прочие расходы" else (canonicalByLower[raw.lowercase()] ?: raw)
            }
            .mapValues { entry -> entry.value.sumOf { it.amountCents } }
        val ymKey = key(ym)
        val depInterest = interest.filter { it.ym == ymKey }.sumOf { it.amountCents }
        val isPastMonth = ym.isBefore(YearMonth.from(today))
        val effectiveIncome = BudgetControl.computeEffectiveIncome(monthOps, settings, depInterest, isPastMonth = isPastMonth)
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
        return MonthData(ym, monthOps, summary, paid, monthHasPlan, limits, planTotal, budget, spent, forecast, mandatoryOpIds, depInterest)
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
