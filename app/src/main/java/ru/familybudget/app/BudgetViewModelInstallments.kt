package ru.familybudget.app

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.Operation
import ru.familybudget.app.logic.Fmt
import java.time.LocalDate
import java.time.YearMonth

/**
 * Расширения BudgetViewModel для рассрочек, целей, подушки безопасности,
 * геймификации и быстрого добавления расхода.
 */
internal fun BudgetViewModel.doMarkBadgesSeen(titles: Set<String>) {
    if (titles.isEmpty()) return
    store.update { it.copy(seenBadges = it.seenBadges + titles) }
}

internal fun BudgetViewModel.doSetMenuOrder(order: List<String>) {
    store.update { it.copy(menuOrder = order) }
}

internal fun BudgetViewModel.doMarkNoSpendToday() {
    val todayStr = LocalDate.now().toString()
    store.update { it.copy(noSpendDays = it.noSpendDays + todayStr) }
    message = "🧘 День без трат засчитан! +20 XP"
}

internal fun BudgetViewModel.doSaveInstallment(item: ru.familybudget.app.data.InstallmentItem) {
    val oldItem = settings.value.installments.firstOrNull { it.id == item.id }
    store.update { s ->
        val list = s.installments.toMutableList()
        val idx = list.indexOfFirst { it.id == item.id }
        if (idx >= 0) list[idx] = item else list.add(item.copy(id = System.currentTimeMillis()))
        s.copy(installments = list)
    }
    // Автоматическая привязка / отвязка от «Обязательных платежей»
    viewModelScope.launch {
        val allMand = dao.mandatoryOnce()
        val matchName = (oldItem?.title ?: item.title).trim()
        val existing = allMand.firstOrNull { it.name.equals(matchName, ignoreCase = true) }
        if (item.linkToMandatory && item.monthlyPaymentCents > 0L) {
            if (existing != null) {
                dao.updateMandatory(
                    existing.copy(
                        name = item.title.trim(),
                        day = item.paymentDay,
                        amountCents = item.monthlyPaymentCents,
                        category = "Сплит и рассрочки"
                    )
                )
            } else {
                dao.insertMandatory(
                    Mandatory(
                        name = item.title.trim(),
                        day = item.paymentDay,
                        amountCents = item.monthlyPaymentCents,
                        category = "Сплит и рассрочки"
                    )
                )
            }
            if (oldItem != null && !oldItem.title.trim().equals(item.title.trim(), ignoreCase = true)) {
                setMandatoryEndMonth(oldItem.title, "")
            }
            setMandatoryEndMonth(item.title, item.endMonth)
        } else if (existing != null && oldItem?.linkToMandatory == true) {
            dao.deleteMandatory(existing)
            setMandatoryEndMonth(existing.name, "")
        }
    }
    message = if (item.linkToMandatory) "Рассрочка сохранена и добавлена в обязательные" else "Рассрочка сохранена"
}

internal fun BudgetViewModel.doDeleteInstallment(id: Long) {
    val target = settings.value.installments.firstOrNull { it.id == id }
    store.update { s -> s.copy(installments = s.installments.filterNot { it.id == id }) }
    if (target != null && target.linkToMandatory) {
        viewModelScope.launch {
            dao.mandatoryOnce()
                .firstOrNull { it.name.equals(target.title.trim(), ignoreCase = true) }
                ?.let { dao.deleteMandatory(it) }
            setMandatoryEndMonth(target.title, "")
        }
    }
    message = "Рассрочка удалена"
}

internal fun BudgetViewModel.doPayInstallment(id: Long, amountCents: Long, targetYm: YearMonth = month) {
    if (amountCents <= 0L) return
    val target = settings.value.installments.firstOrNull { it.id == id } ?: return
    val ymStr = targetYm.toString()
    if (ymStr in target.paidMonths) {
        message = "Платёж по «${target.title}» за ${Fmt.monthTitle(targetYm).lowercase()} уже отмечен"
        return
    }
    val remaining = (target.totalDebtCents - target.paidCents).coerceAtLeast(0L)
    if (target.totalDebtCents > 0L && remaining == 0L) {
        message = "Рассрочка «${target.title}» уже полностью погашена"
        return
    }
    val actualAmount = if (remaining > 0L) minOf(amountCents, remaining) else amountCents
    if (actualAmount <= 0L) return

    viewModelScope.launch {
        val linkedMandatoryId = if (target.linkToMandatory) {
            dao.mandatoryOnce().firstOrNull { it.name.equals(target.title.trim(), ignoreCase = true) }?.id
        } else null
        val start = targetYm.atDay(1).toEpochDay()
        val end = targetYm.atEndOfMonth().toEpochDay()
        val monthOps = dao.operationsOnce().filter { it.date in start..end && it.type == OpType.EXPENSE }
        val alreadyRecorded = monthOps.any { op ->
            (linkedMandatoryId != null && op.mandatoryId == linkedMandatoryId) ||
                (op.category.equals("Сплит и рассрочки", ignoreCase = true) &&
                    op.comment.trim().equals(target.title.trim(), ignoreCase = true))
        }
        store.update { s ->
            val list = s.installments.map {
                if (it.id == id) {
                    val nextPaid = if (alreadyRecorded) it.paidCents else (it.paidCents + actualAmount).coerceAtMost(it.totalDebtCents)
                    it.copy(paidCents = nextPaid, paidMonths = it.paidMonths + ymStr)
                } else it
            }
            s.copy(installments = list)
        }
        if (alreadyRecorded) {
            message = "Платёж по «${target.title}» за ${Fmt.monthTitle(targetYm).lowercase()} уже записан в тратах"
            return@launch
        }
        val person = settings.value.persons.firstOrNull().orEmpty()
        val account = accounts.value.firstOrNull()?.name.orEmpty()
        val nowDate = LocalDate.now()
        val opDate = if (YearMonth.from(nowDate) == targetYm) {
            nowDate
        } else {
            targetYm.atDay(target.paymentDay.coerceIn(1, targetYm.lengthOfMonth()))
        }
        saveOperation(
            Operation(
                date = opDate.toEpochDay(),
                amountCents = actualAmount,
                type = OpType.EXPENSE,
                category = "Сплит и рассрочки",
                comment = target.title.trim(),
                person = person,
                account = account,
                mandatoryId = linkedMandatoryId
            )
        )
        message = "Платёж по «${target.title}» (${Fmt.money(actualAmount, settings.value.currency, false)}) записан (+10 XP)"
    }
}

internal fun BudgetViewModel.doAddToCushion(deltaCents: Long, deductFromAccount: Boolean = false) {
    if (deltaCents <= 0L) return
    store.update { it.copy(cushionCents = (it.cushionCents + deltaCents).coerceAtLeast(0L)) }
    if (deductFromAccount) {
        val person = settings.value.persons.firstOrNull().orEmpty()
        val primaryAccount = accounts.value.firstOrNull()?.name.orEmpty()
        if (primaryAccount.isNotBlank()) {
            saveOperation(
                Operation(
                    date = LocalDate.now().toEpochDay(),
                    amountCents = deltaCents,
                    type = OpType.TRANSFER,
                    category = "Подушка безопасности",
                    comment = "Пополнение финансовой подушки",
                    person = person,
                    account = primaryAccount,
                    destAccount = "Подушка безопасности"
                )
            )
        }
    }
    message = if (deductFromAccount) "Подушка пополнена (перевод с карты) 🛡️" else "Подушка пополнена 🛡️"
}

/** Быстрая запись расхода за 2 секунды из нижней шторки (с выбором счёта и комментарием). */
internal fun BudgetViewModel.doQuickAddExpense(
    amountCents: Long,
    category: String,
    accountName: String = "",
    comment: String = ""
) {
    if (amountCents <= 0L) return
    val cat = category.trim().ifBlank { "Продукты" }
    val person = settings.value.persons.firstOrNull().orEmpty()
    val account = accountName.trim().ifBlank { accounts.value.firstOrNull()?.name.orEmpty() }
    saveOperation(
        Operation(
            date = LocalDate.now().toEpochDay(),
            amountCents = amountCents,
            type = OpType.EXPENSE,
            category = cat,
            comment = comment.trim(),
            person = person,
            account = account
        )
    )
}


internal fun BudgetViewModel.doSetStrategy(id: String) { store.update { it.copy(activeStrategy = id) } }
internal fun BudgetViewModel.doSaveGoal(goal: ru.familybudget.app.data.SavingsGoal) {
    store.update { st ->
        val id = if (goal.id == 0L) (st.goals.maxOfOrNull { it.id } ?: 0L) + 1L else goal.id
        val next = goal.copy(id = id)
        val list = if (st.goals.any { it.id == id }) st.goals.map { if (it.id == id) next else it } else st.goals + next
        st.copy(goals = list)
    }
}
internal fun BudgetViewModel.doDeleteGoal(id: Long) {
    store.update { st -> st.copy(goals = st.goals.filterNot { it.id == id }) }
}
internal fun BudgetViewModel.doSetCategoryIcon(categoryName: String, iconKey: String) {
    store.update { st ->
        val next = st.categoryIcons.toMutableMap()
        if (iconKey.isBlank()) next.remove(categoryName) else next[categoryName] = iconKey
        st.copy(categoryIcons = next)
    }
}

