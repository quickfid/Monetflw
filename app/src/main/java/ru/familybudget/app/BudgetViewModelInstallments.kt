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
    viewModelScope.launch {
        val todayDate = _today.value
        val todayEpoch = todayDate.toEpochDay()
        val hasExpenseToday = dao.operationsOnce().any { it.type == OpType.EXPENSE && it.date == todayEpoch }
        if (hasExpenseToday) {
            message = "Сегодня уже есть расходы — день без трат не засчитан"
            return@launch
        }
        val todayStr = todayDate.toString()
        store.update { it.copy(noSpendDays = it.noSpendDays + todayStr) }
        message = "🧘 День без трат засчитан! +20 XP"
    }
}

internal suspend fun BudgetViewModel.doSyncInstallmentsToMandatory() {
    val current = settings.value.installments
    if (current.isEmpty()) return
    val allMand = dao.mandatoryOnce().toMutableList()
    var updatedSettings = false
    val nextInstallments = current.map { inst ->
        val rem = if (inst.totalDebtCents > 0L) (inst.totalDebtCents - inst.paidCents).coerceAtLeast(0L) else inst.monthlyPaymentCents
        val active = inst.title.isNotBlank() && inst.monthlyPaymentCents > 0L && rem > 0L
        if (!active) return@map inst

        val existing = allMand.firstOrNull { it.name.trim().equals(inst.title.trim(), ignoreCase = true) }
        val targetDay = inst.paymentDay.coerceIn(1, 31)
        if (existing == null) {
            val insertedId = dao.insertMandatory(
                Mandatory(
                    name = inst.title.trim(),
                    day = targetDay,
                    amountCents = inst.monthlyPaymentCents,
                    category = "Сплит и рассрочки"
                )
            )
            allMand.add(
                Mandatory(
                    id = insertedId,
                    name = inst.title.trim(),
                    day = targetDay,
                    amountCents = inst.monthlyPaymentCents,
                    category = "Сплит и рассрочки"
                )
            )
        } else if (existing.amountCents != inst.monthlyPaymentCents || existing.day != targetDay) {
            dao.updateMandatory(
                existing.copy(
                    day = targetDay,
                    amountCents = inst.monthlyPaymentCents,
                    category = existing.category.ifBlank { "Сплит и рассрочки" }
                )
            )
        }
        val effectiveEnd = inst.endMonth.trim().ifBlank {
            if (inst.startMonth.isNotBlank() && inst.paymentsCount > 0) {
                runCatching { YearMonth.parse(inst.startMonth.trim()).plusMonths((inst.paymentsCount - 1).toLong()).toString() }
                    .getOrDefault("")
            } else ""
        }
        if (effectiveEnd.isNotBlank() && settings.value.mandatoryEndMonth(inst.title.trim()).isBlank()) {
            setMandatoryEndMonth(inst.title.trim(), effectiveEnd)
        }
        if (!inst.linkToMandatory) {
            updatedSettings = true
            inst.copy(linkToMandatory = true)
        } else inst
    }
    if (updatedSettings) {
        store.update { it.copy(installments = nextInstallments) }
    }
}

internal fun BudgetViewModel.doSaveInstallment(item: ru.familybudget.app.data.InstallmentItem) {
    val oldItem = settings.value.installments.firstOrNull { it.id == item.id }
    val autoLink = item.monthlyPaymentCents > 0L
    val normalizedItem = item.copy(
        title = item.title.trim(),
        paymentDay = item.paymentDay.coerceIn(1, 31),
        linkToMandatory = autoLink
    )
    if (normalizedItem.title.isEmpty()) return
    store.update { s ->
        val list = s.installments.toMutableList()
        val idx = list.indexOfFirst { it.id == normalizedItem.id }
        if (idx >= 0) list[idx] = normalizedItem else list.add(normalizedItem.copy(id = System.currentTimeMillis()))
        s.copy(installments = list)
    }
    // Автоматическая синхронизация рассрочки / сплита с «Обязательными платежами»
    viewModelScope.launch {
        val allMand = dao.mandatoryOnce()
        val matchName = (oldItem?.title ?: normalizedItem.title).trim()
        val existing = allMand.firstOrNull { it.name.trim().equals(matchName, ignoreCase = true) }
        val rem = if (normalizedItem.totalDebtCents > 0L) (normalizedItem.totalDebtCents - normalizedItem.paidCents).coerceAtLeast(0L) else normalizedItem.monthlyPaymentCents
        if (autoLink && rem > 0L) {
            if (existing != null) {
                dao.updateMandatory(
                    existing.copy(
                        name = normalizedItem.title,
                        day = normalizedItem.paymentDay,
                        amountCents = normalizedItem.monthlyPaymentCents,
                        category = "Сплит и рассрочки"
                    )
                )
            } else {
                dao.insertMandatory(
                    Mandatory(
                        name = normalizedItem.title,
                        day = normalizedItem.paymentDay,
                        amountCents = normalizedItem.monthlyPaymentCents,
                        category = "Сплит и рассрочки"
                    )
                )
            }
            if (oldItem != null && !oldItem.title.trim().equals(normalizedItem.title, ignoreCase = true)) {
                setMandatoryEndMonth(oldItem.title, "")
            }
            setMandatoryEndMonth(normalizedItem.title, normalizedItem.endMonth)
        } else if (existing != null) {
            dao.deleteMandatory(existing)
            setMandatoryEndMonth(existing.name, "")
        }
    }
    message = if (autoLink) "Рассрочка сохранена и учтена в обязательных" else "Рассрочка сохранена"
}

internal fun BudgetViewModel.doDeleteInstallment(id: Long) {
    val target = settings.value.installments.firstOrNull { it.id == id }
    store.update { s -> s.copy(installments = s.installments.filterNot { it.id == id }) }
    if (target != null) {
        viewModelScope.launch {
            dao.mandatoryOnce()
                .firstOrNull { it.name.trim().equals(target.title.trim(), ignoreCase = true) }
                ?.let { dao.deleteMandatory(it) }
            setMandatoryEndMonth(target.title, "")
        }
    }
    message = "Рассрочка удалена"
}

internal fun BudgetViewModel.doPayInstallment(id: Long, amountCents: Long, targetYm: YearMonth = month) {
    if (amountCents <= 0L) return
    if (!payingInstallmentIds.add(id)) return
    val target = settings.value.installments.firstOrNull { it.id == id }
    if (target == null) {
        payingInstallmentIds.remove(id)
        return
    }
    val ymStr = targetYm.toString()
    if (ymStr in target.paidMonths) {
        payingInstallmentIds.remove(id)
        message = "Платёж по «${target.title}» за ${Fmt.monthTitle(targetYm).lowercase()} уже отмечен"
        return
    }
    val remaining = (target.totalDebtCents - target.paidCents).coerceAtLeast(0L)
    if (target.totalDebtCents > 0L && remaining == 0L) {
        payingInstallmentIds.remove(id)
        message = "Рассрочка «${target.title}» уже полностью погашена"
        return
    }
    val actualAmount = if (remaining > 0L) minOf(amountCents, remaining) else amountCents
    if (actualAmount <= 0L) {
        payingInstallmentIds.remove(id)
        return
    }

    viewModelScope.launch {
        try {
            val linkedMandatoryId = dao.mandatoryOnce()
                .firstOrNull { it.name.trim().equals(target.title.trim(), ignoreCase = true) }
                ?.id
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
                        val rawPaid = it.paidCents + actualAmount
                        val nextPaid = if (alreadyRecorded) it.paidCents
                        else if (it.totalDebtCents > 0L) rawPaid.coerceAtMost(it.totalDebtCents) else rawPaid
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
            val account = dao.accountsOnce().firstOrNull()?.name.orEmpty()
            val nowDate = _today.value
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
        } finally {
            payingInstallmentIds.remove(id)
        }
    }
}

internal fun BudgetViewModel.doAddToCushion(deltaCents: Long, deductFromAccount: Boolean = false) {
    if (deltaCents <= 0L) return
    viewModelScope.launch {
        store.update { it.copy(cushionCents = (it.cushionCents + deltaCents).coerceAtLeast(0L)) }
        var createdTransfer = false
        if (deductFromAccount) {
            val person = settings.value.persons.firstOrNull().orEmpty()
            val primaryAccount = dao.accountsOnce().firstOrNull()?.name.orEmpty()
            if (primaryAccount.isNotBlank()) {
                saveOperation(
                    Operation(
                        date = _today.value.toEpochDay(),
                        amountCents = deltaCents,
                        type = OpType.TRANSFER,
                        category = "Подушка безопасности",
                        comment = "Пополнение финансовой подушки",
                        person = person,
                        account = primaryAccount,
                        destAccount = "Подушка безопасности"
                    )
                )
                createdTransfer = true
            }
        }
        message = if (createdTransfer) "Подушка пополнена (перевод с карты) 🛡️" else "Подушка пополнена 🛡️"
    }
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
    viewModelScope.launch {
        val account = accountName.trim().ifBlank { dao.accountsOnce().firstOrNull()?.name.orEmpty() }
        saveOperation(
            Operation(
                date = _today.value.toEpochDay(),
                amountCents = amountCents,
                type = OpType.EXPENSE,
                category = cat,
                comment = comment.trim(),
                person = person,
                account = account
            )
        )
    }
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

