package ru.familybudget.app

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import ru.familybudget.app.data.Deposit
import ru.familybudget.app.data.InterestEntry
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.Operation
import ru.familybudget.app.logic.Deposits
import ru.familybudget.app.logic.Fmt
import java.time.LocalDate
import java.time.YearMonth

internal suspend fun BudgetViewModel.doEnsureInterest() {
    val now = YearMonth.now()
    val all = dao.interestOnce()
    dao.depositsOnce().forEach { d ->
        val add = Deposits.missing(d, all.filter { it.depositId == d.id }, now)
        if (add.isNotEmpty()) dao.insertInterest(add)
    }
}

/** balanceCents = null означает «сумму не меняли». История прошлых процентов сохраняется. */
internal fun BudgetViewModel.doSaveDeposit(d: Deposit, balanceCents: Long?) {
    viewModelScope.launch {
        val now = YearMonth.now().toString()
        if (d.id == 0L) {
            dao.insertDeposit(d.copy(principalCents = balanceCents ?: 0L, baselineYm = now))
        } else if (balanceCents != null) {
            val existingReceived = dao.interestOnce().filter { it.depositId == d.id }.sumOf { it.amountCents }
            if (d.compound) {
                if (balanceCents >= existingReceived) {
                    dao.updateDeposit(d.copy(principalCents = balanceCents - existingReceived, baselineYm = now))
                } else {
                    dao.updateDeposit(d.copy(principalCents = balanceCents, baselineYm = now))
                    dao.clearInterest(d.id)
                }
            } else {
                dao.updateDeposit(d.copy(principalCents = balanceCents, baselineYm = now))
            }
        } else {
            dao.updateDeposit(d)
        }
        doEnsureInterest()
        message = "Сохранено"
    }
}

/** Пополнение или снятие с вклада / накопительного счёта с опциональным переводом по карте. */
internal fun BudgetViewModel.doTransferDeposit(
    d: Deposit,
    amountCents: Long,
    isTopUp: Boolean,
    accountName: String,
    linkAccount: Boolean = true
) {
    if (amountCents <= 0L) return
    viewModelScope.launch {
        val allInterest = dao.interestOnce()
        val info = Deposits.info(d, allInterest)
        val actualAmount = if (isTopUp) amountCents else minOf(amountCents, info.balance.coerceAtLeast(0L))
        if (actualAmount <= 0L) {
            message = "На вкладе недостаточно средств для снятия"
            return@launch
        }
        val nowYm = YearMonth.now().toString()
        if (isTopUp) {
            dao.updateDeposit(d.copy(principalCents = d.principalCents + actualAmount, baselineYm = nowYm))
        } else {
            val nextBalance = (info.balance - actualAmount).coerceAtLeast(0L)
            if (d.compound) {
                if (nextBalance >= info.received) {
                    dao.updateDeposit(d.copy(principalCents = nextBalance - info.received, baselineYm = nowYm))
                } else {
                    dao.updateDeposit(d.copy(principalCents = nextBalance, baselineYm = nowYm))
                    dao.clearInterest(d.id)
                }
            } else {
                dao.updateDeposit(d.copy(principalCents = nextBalance, baselineYm = nowYm))
            }
        }
        if (linkAccount && accountName.isNotBlank()) {
            val person = settings.value.persons.firstOrNull().orEmpty()
            saveOperation(
                Operation(
                    date = LocalDate.now().toEpochDay(),
                    amountCents = actualAmount,
                    type = OpType.TRANSFER,
                    category = "Вклады и накопления",
                    comment = if (isTopUp) "Пополнение: ${d.name}" else "Снятие: ${d.name}",
                    person = person,
                    account = if (isTopUp) accountName else d.name,
                    destAccount = if (isTopUp) d.name else accountName
                )
            )
        }
        val cur = settings.value.currency
        message = if (isTopUp) {
            "Вклад «${d.name}» пополнен на ${Fmt.money(actualAmount, cur, false)}"
        } else {
            "Снято ${Fmt.money(actualAmount, cur, false)} с «${d.name}»"
        }
    }
}

internal fun BudgetViewModel.doDeleteDeposit(d: Deposit) {
    viewModelScope.launch {
        dao.clearInterest(d.id)
        dao.deleteDeposit(d)
    }
}

/** Исправить сумму процентов за конкретный месяц. */
internal fun BudgetViewModel.doSaveInterest(e: InterestEntry, amountCents: Long) {
    viewModelScope.launch { dao.updateInterest(e.copy(amountCents = amountCents, manual = true)) }
}

/** Записать доход по процентам на вклад за месяц (учёт в доходе зависит от настройки excludeInterestFromIncome). */
internal fun BudgetViewModel.doRecordDepositInterest(depositId: Long, ym: YearMonth, amountCents: Long) {
    viewModelScope.launch {
        val ymStr = ym.toString()
        val existing = interest.value.firstOrNull { it.depositId == depositId && it.ym == ymStr }
        if (existing != null) {
            dao.updateInterest(existing.copy(amountCents = amountCents, manual = true))
        } else {
            dao.insertInterest(
                listOf(InterestEntry(depositId = depositId, ym = ymStr, amountCents = amountCents, manual = true))
            )
        }
        message = if (settings.value.excludeInterestFromIncome) {
            "Проценты записаны во вклад (без учёта в доходе месяца)"
        } else {
            "Проценты записаны во вклад и учтены в доходе месяца"
        }
    }
}

/** Пересчитать проценты заново, кроме тех, что вы исправили вручную. */
internal fun BudgetViewModel.doRecalcInterest(d: Deposit) {
    viewModelScope.launch {
        dao.clearAutoInterest(d.id)
        doEnsureInterest()
        message = "Проценты пересчитаны"
    }
}

internal fun BudgetViewModel.doSetCushionCents(cents: Long) {
    store.update { it.copy(cushionCents = cents.coerceAtLeast(0L)) }
    message = "Финансовая подушка обновлена"
}
