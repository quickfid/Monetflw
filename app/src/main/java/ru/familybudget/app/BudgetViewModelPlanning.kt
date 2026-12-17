package ru.familybudget.app

import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.familybudget.app.data.Account
import ru.familybudget.app.data.Deposit
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.Operation
import ru.familybudget.app.data.PlanItem
import ru.familybudget.app.logic.Fmt
import java.time.LocalDate
import java.time.YearMonth

/** Вклад, добавленный на стартовом экране. */
data class OnboardingDeposit(
    val name: String,
    val principalCents: Long,
    val ratePercent: Double,
    val compound: Boolean = true,
    val isSavings: Boolean = false,
    val payoutDay: Int = 1
)

/** Всё, что человек ввёл на экране первоначальной настройки. */
data class OnboardingData(
    val name: String,
    val partner: String,
    val currency: String,
    val cardCents: Long,
    val cashCents: Long,
    val incomeCents: Long,
    val recordIncome: Boolean,
    /** План расходов на текущий месяц: категория → сумма в копейках. */
    val plan: Map<String, Long>,
    /** Обязательные платежи в этом месяце уже оплачены (остаток указан уже после них). */
    val billsAlreadyPaid: Boolean = false,
    /** Сколько % от дохода откладывать на подушку безопасности (5, 10, 15, 20). */
    val savingsPercent: Int = 10,
    /** Вклады и накопительные счета, введённые на старте. */
    val initialDeposits: List<OnboardingDeposit> = emptyList(),
    /** Настроить план сразу на следующий месяц (если сейчас 28–31 число). */
    val forNextMonth: Boolean = false,
    /** Общий план трат на месяц (в копейках), заданный вручную. */
    val monthlyBudgetCents: Long = 0L,
    /** Сплиты, рассрочки и обязательные платежи с датой списания. */
    val splits: List<Mandatory> = emptyList(),
    /** Пользовательские даты (день месяца 1–31) для обязательных категорий. */
    val planDays: Map<String, Int> = emptyMap()
)

internal fun BudgetViewModel.doSaveSalaryAndBonus(
    monthlyIncomeCents: Long,
    fixedAllowanceCents: Long,
    expectedBonusCents: Long,
    bonusBaseCents: Long,
    bonusPercent: Float,
    bonusDeductNdfl: Boolean
) {
    store.update { s ->
        s.copy(
            monthlyIncome = monthlyIncomeCents.coerceAtLeast(0L),
            fixedAllowance = fixedAllowanceCents.coerceAtLeast(0L),
            expectedBonus = expectedBonusCents.coerceAtLeast(0L),
            bonusBase = bonusBaseCents.coerceAtLeast(0L),
            bonusPercent = bonusPercent.coerceAtLeast(0f),
            bonusDeductNdfl = bonusDeductNdfl
        )
    }
    message = "Сохранено"
}

internal fun BudgetViewModel.doConfirmExpectedBonus(customCents: Long? = null) {
    val s = settings.value
    val amount = (customCents ?: s.expectedBonus).coerceAtLeast(0L)
    if (amount <= 0L) return
    val accName = accounts.value.firstOrNull()?.name ?: "Основной"
    val person = s.persons.firstOrNull() ?: "Я"
    saveOperation(
        Operation(
            date = LocalDate.now().toEpochDay(),
            type = OpType.INCOME,
            amountCents = amount,
            category = "Премия",
            account = accName,
            person = person,
            comment = "Премия (зафиксирована)"
        )
    )
    store.update { it.copy(expectedBonus = 0L) }
    message = "Премия зафиксирована в доход"
}

internal fun BudgetViewModel.doCompleteOnboarding(d: OnboardingData) {
    viewModelScope.launch {
        val nowYm = if (d.forNextMonth) YearMonth.now().plusMonths(1) else YearMonth.now()
        if (d.forNextMonth) {
            month = nowYm
            _month.value = nowYm
        }
        val name = d.name.trim()
        val people = listOf(name, d.partner.trim()).filter { it.isNotEmpty() }.distinct()
        val personName = name.ifEmpty { settings.value.persons.firstOrNull().orEmpty() }
        store.update { st ->
            st.copy(
                userName = name,
                persons = if (people.isEmpty()) st.persons else people,
                currency = d.currency.ifBlank { "₽" },
                monthlyIncome = d.incomeCents,
                monthlyBudget = if (d.monthlyBudgetCents > 0L) d.monthlyBudgetCents else d.plan.values.sum(),
                savingsPercent = d.savingsPercent,
                fixedPromptYm = nowYm.toString(),
                onboarded = true
            )
        }
        var accs = dao.accountsOnce()
        if (accs.isEmpty()) {
            dao.insertAccount(Account(name = "Карта"))
            dao.insertAccount(Account(name = "Наличные"))
            accs = dao.accountsOnce()
        }
        val primaryAccount = accs.firstOrNull()?.name.orEmpty()

        // Сначала сохраняем план (он создаёт обязательные платежи с указанными датами).
        doSavePlanInternal(nowYm, d.plan, d.incomeCents, d.planDays)

        // Сохраняем сплиты и рассрочки, добавленные на стартовом экране.
        for (sp in d.splits) {
            if (sp.name.isNotBlank() && sp.amountCents > 0) {
                dao.insertMandatory(sp)
            }
        }

        // Сохраняем вклады и накопительные счета, добавленные на стартовом экране.
        val baselineYm = nowYm.toString()
        for (dep in d.initialDeposits) {
            if (dep.name.isNotBlank() && dep.principalCents > 0) {
                dao.insertDeposit(
                    Deposit(
                        name = dep.name.trim(),
                        kind = if (dep.isSavings) "Накопительный" else "Вклад",
                        principalCents = dep.principalCents,
                        baselineYm = baselineYm,
                        ratePercent = dep.ratePercent,
                        ratePeriod = 0,
                        compound = dep.compound,
                        payoutDay = dep.payoutDay.coerceIn(1, 31)
                    )
                )
            }
        }

        // Если обязательные платежи уже оплачены и остаток на карте указан уже после них,
        // отмечаем их оплаченными и компенсируем стартовый баланс, чтобы остаток не уходил в минус.
        var paidBillsCents = 0L
        if (d.billsAlreadyPaid) {
            val todayEpoch = LocalDate.now().toEpochDay()
            val bills = dao.mandatoryOnce().filter { it.amountCents > 0 }
            for (m in bills) {
                dao.insertOperation(
                    Operation(
                        date = todayEpoch,
                        amountCents = m.amountCents,
                        type = OpType.EXPENSE,
                        category = m.category.ifBlank { m.name },
                        comment = "Оплачено до начала учёта",
                        person = personName,
                        account = primaryAccount,
                        mandatoryId = m.id
                    )
                )
                paidBillsCents += m.amountCents
            }
        }

        val recordIncome = d.recordIncome && d.incomeCents > 0
        val cardInitial = d.cardCents - (if (recordIncome) d.incomeCents else 0L) + paidBillsCents
        if (accs.isNotEmpty()) dao.updateAccount(accs[0].copy(initialCents = cardInitial))
        if (accs.size > 1) dao.updateAccount(accs[1].copy(initialCents = d.cashCents))
        if (recordIncome) {
            dao.insertOperation(
                Operation(
                    date = LocalDate.now().toEpochDay(),
                    amountCents = d.incomeCents,
                    type = OpType.INCOME,
                    category = categories.value.firstOrNull { it.isIncome }?.name ?: "Зарплата",
                    comment = "Доход за месяц",
                    person = personName,
                    account = primaryAccount
                )
            )
        }
    }
}

internal fun BudgetViewModel.doSaveProfile(name: String, incomeCents: Long, budgetCents: Long) {
    store.update { st ->
        val n = name.trim()
        val people = if (n.isEmpty() || n in st.persons) st.persons else listOf(n) + st.persons
        st.copy(userName = n, persons = people, monthlyIncome = incomeCents, monthlyBudget = budgetCents)
    }
    message = "Сохранено"
}

internal fun BudgetViewModel.doSavePlan(ym: YearMonth, items: Map<String, Long>, incomeCents: Long) {
    viewModelScope.launch {
        doSavePlanInternal(ym, items, incomeCents)
        planEditing = null
    }
}

internal fun BudgetViewModel.doCopyPlanFromPreviousMonth(ym: YearMonth) {
    val prevYm = ym.minusMonths(1).toString()
    val prevItems = plans.value.filter { it.ym == prevYm && it.amountCents > 0 }
    if (prevItems.isEmpty()) {
        message = "За прошлый месяц плана нет"
        return
    }
    viewModelScope.launch {
        val map = prevItems.associate { it.category to it.amountCents }
        doSavePlanInternal(ym, map, settings.value.monthlyIncome)
        message = "План прошлого месяца скопирован"
    }
}

internal suspend fun BudgetViewModel.doSavePlanInternal(
    ym: YearMonth,
    items: Map<String, Long>,
    incomeCents: Long,
    dayOverrides: Map<String, Int> = emptyMap()
) {
    val rows = items.filter { it.value > 0 }.map { PlanItem(ym = ym.toString(), category = it.key, amountCents = it.value) }
    db.withTransaction {
        dao.clearPlan(ym.toString())
        if (rows.isNotEmpty()) dao.insertPlans(rows)
    }
    val total = rows.sumOf { it.amountCents }
    store.update { st ->
        st.copy(
            monthlyIncome = if (incomeCents > 0) incomeCents else st.monthlyIncome,
            monthlyBudget = if (total > 0 && ym >= YearMonth.now()) total else st.monthlyBudget,
            fixedPromptYm = if (ym == YearMonth.now()) ym.toString() else st.fixedPromptYm
        )
    }
    doSyncBills(ym, rows, dayOverrides)
    message = "План сохранён"
}

/** Ежемесячные платежи (аренда, кредит, связь, коммунальные) получают галочку «оплачено». */
internal suspend fun BudgetViewModel.doSyncBills(
    ym: YearMonth,
    rows: List<PlanItem>,
    dayOverrides: Map<String, Int> = emptyMap()
) {
    if (ym < YearMonth.now()) return
    val existing = dao.mandatoryOnce()
    rows.filter { Fmt.isBill(it.category) }.forEach { r ->
        val customDay = dayOverrides[r.category]?.coerceIn(1, 31)
        val found = existing.firstOrNull { it.category == r.category }
        if (found != null) {
            dao.updateMandatory(found.copy(amountCents = r.amountCents, day = customDay ?: found.day))
        } else {
            dao.insertMandatory(
                Mandatory(name = r.category, day = customDay ?: Fmt.billDay(r.category), amountCents = r.amountCents, category = r.category)
            )
        }
    }
}

/** Ежемесячный вопрос про аренду, кредит, связь и коммунальные: сохраняем только эти строки плана. */
internal fun BudgetViewModel.doSaveFixed(ym: YearMonth, items: Map<String, Long>) {
    viewModelScope.launch {
        val key = ym.toString()
        val rows = items.filter { it.value > 0 }.map { PlanItem(ym = key, category = it.key, amountCents = it.value) }
        db.withTransaction {
            items.keys.forEach { dao.deletePlanItem(key, it) }
            if (rows.isNotEmpty()) dao.insertPlans(rows)
        }
        doSyncBills(ym, rows)
        store.update { it.copy(fixedPromptYm = key) }
        message = "Платежи сохранены"
    }
}

/** Записать (или пропустить) ежемесячную премию 1-го числа, обновить фикс. зарплату и при желании перенести план. */
internal fun BudgetViewModel.doSubmitMonthlyBonus(
    ym: YearMonth,
    bonusCents: Long,
    newSalaryCents: Long? = null,
    copyPrevPlan: Boolean = false
) {
    store.update { st ->
        st.copy(
            bonusPromptYm = ym.toString(),
            monthlyIncome = if (newSalaryCents != null && newSalaryCents > 0L) newSalaryCents else st.monthlyIncome
        )
    }
    viewModelScope.launch(Dispatchers.IO) {
        if (copyPrevPlan) {
            val curKey = ym.toString()
            val prevKey = ym.minusMonths(1).toString()
            val allPlans = plans.value
            val hasCur = allPlans.any { it.ym == curKey }
            if (!hasCur) {
                val prevRows = allPlans.filter { it.ym == prevKey }
                if (prevRows.isNotEmpty()) {
                    dao.insertPlans(prevRows.map { PlanItem(ym = curKey, category = it.category, amountCents = it.amountCents) })
                }
            }
        }
        if (bonusCents > 0L) {
            val acc = dao.accountsOnce().firstOrNull()?.name.orEmpty()
            val person = settings.value.persons.firstOrNull().orEmpty()
            dao.insertOperation(
                Operation(
                    date = LocalDate.now().toEpochDay(),
                    amountCents = bonusCents,
                    type = OpType.INCOME,
                    category = "Премия",
                    comment = "Ежемесячная премия",
                    person = person,
                    account = acc
                )
            )
            message = "Новый месяц настроен · премия +${Fmt.money(bonusCents, settings.value.currency, false)}"
        } else if (copyPrevPlan) {
            message = "Новый месяц настроен · план перенесён"
        }
    }
}
