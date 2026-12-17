package ru.familybudget.app

import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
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
    val todayDate = LocalDate.now()
    val now = YearMonth.from(todayDate)
    val all = dao.interestOnce()
    dao.depositsOnce().forEach { d ->
        val add = Deposits.missing(d, all, now, todayDate)
        if (add.isNotEmpty()) dao.insertInterest(add)
    }
}

/** balanceCents = null означает «сумму не меняли». История прошлых процентов сохраняется. */
internal fun BudgetViewModel.doSaveDeposit(d: Deposit, balanceCents: Long?) {
    viewModelScope.launch {
        val now = YearMonth.now().toString()
        val clean = d.copy(
            name = d.name.trim(),
            ratePercent = d.ratePercent.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0,
            payoutDay = d.payoutDay.coerceIn(1, 31)
        )
        db.withTransaction {
            if (clean.id == 0L) {
                dao.insertDeposit(clean.copy(principalCents = (balanceCents ?: 0L).coerceAtLeast(0L), baselineYm = now))
            } else if (balanceCents != null) {
                val safeBalance = balanceCents.coerceAtLeast(0L)
                val existingReceived = dao.interestOnce().filter { it.depositId == clean.id }.sumOf { it.amountCents }
                if (clean.compound) {
                    if (safeBalance >= existingReceived) {
                        dao.updateDeposit(clean.copy(principalCents = safeBalance - existingReceived, baselineYm = now))
                    } else {
                        dao.updateDeposit(clean.copy(principalCents = safeBalance, baselineYm = now))
                        dao.clearInterest(clean.id)
                    }
                } else {
                    dao.updateDeposit(clean.copy(principalCents = safeBalance, baselineYm = now))
                }
            } else {
                dao.updateDeposit(clean)
            }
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
        var actualAmount = 0L
        var depositName = d.name
        var createdTransfer = false
        db.withTransaction {
            val fresh = dao.depositById(d.id) ?: return@withTransaction
            depositName = fresh.name
            val allInterest = dao.interestOnce()
            val info = Deposits.info(fresh, allInterest)
            actualAmount = if (isTopUp) amountCents else minOf(amountCents, info.balance.coerceAtLeast(0L))
            if (actualAmount <= 0L) return@withTransaction

            val nowYm = YearMonth.now().toString()
            if (isTopUp) {
                dao.updateDeposit(fresh.copy(principalCents = fresh.principalCents + actualAmount, baselineYm = nowYm))
            } else {
                val nextBalance = (info.balance - actualAmount).coerceAtLeast(0L)
                if (fresh.compound) {
                    if (nextBalance >= info.received) {
                        dao.updateDeposit(fresh.copy(principalCents = nextBalance - info.received, baselineYm = nowYm))
                    } else {
                        dao.updateDeposit(fresh.copy(principalCents = nextBalance, baselineYm = nowYm))
                        dao.clearInterest(fresh.id)
                    }
                } else {
                    dao.updateDeposit(fresh.copy(principalCents = nextBalance, baselineYm = nowYm))
                }
            }
            val accTrim = accountName.trim()
            if (linkAccount && accTrim.isNotBlank() && !accTrim.equals(fresh.name.trim(), ignoreCase = true)) {
                val nowMs = System.currentTimeMillis()
                val person = settings.value.persons.firstOrNull().orEmpty()
                dao.insertOperation(
                    Operation(
                        date = _today.value.toEpochDay(),
                        amountCents = actualAmount,
                        type = OpType.TRANSFER,
                        category = "Вклады и накопления",
                        comment = if (isTopUp) "Пополнение: ${fresh.name}" else "Снятие: ${fresh.name}",
                        person = person,
                        account = if (isTopUp) accTrim else fresh.name,
                        destAccount = if (isTopUp) fresh.name else accTrim,
                        synced = false,
                        createdAt = nowMs,
                        updatedAt = nowMs
                    )
                )
                createdTransfer = true
            }
        }
        if (actualAmount <= 0L) {
            message = "На вкладе недостаточно средств для снятия"
            return@launch
        }
        if (createdTransfer && settings.value.autoSync) sync()
        val cur = settings.value.currency
        message = if (isTopUp) {
            "Вклад «$depositName» пополнен на ${Fmt.money(actualAmount, cur, false)}"
        } else {
            "Снято ${Fmt.money(actualAmount, cur, false)} с «$depositName»"
        }
    }
}

internal fun BudgetViewModel.doDeleteDeposit(d: Deposit) {
    viewModelScope.launch {
        db.withTransaction {
            dao.clearInterest(d.id)
            dao.deleteDeposit(d)
        }
    }
}

/** Исправить сумму процентов за конкретный месяц. */
internal fun BudgetViewModel.doSaveInterest(e: InterestEntry, amountCents: Long) {
    viewModelScope.launch { dao.updateInterest(e.copy(amountCents = amountCents.coerceAtLeast(0L), manual = true)) }
}

/** Записать доход по процентам на вклад за месяц (учёт в доходе зависит от настройки excludeInterestFromIncome). */
internal fun BudgetViewModel.doRecordDepositInterest(depositId: Long, ym: YearMonth, amountCents: Long) {
    viewModelScope.launch {
        val ymStr = ym.toString()
        val safeCents = amountCents.coerceAtLeast(0L)
        db.withTransaction {
            val existing = dao.interestOnce().firstOrNull { it.depositId == depositId && it.ym == ymStr }
            if (existing != null) {
                dao.updateInterest(existing.copy(amountCents = safeCents, manual = true))
            } else {
                dao.insertInterest(
                    listOf(InterestEntry(depositId = depositId, ym = ymStr, amountCents = safeCents, manual = true))
                )
            }
        }
        message = if (settings.value.excludeInterestFromIncome) {
            "Проценты записаны во вклад (без учёта в доходе месяца)"
        } else {
            "Проценты записаны во вклад и учтены в доходе месяца"
        }
    }
}

/** Пересчитать проценты после базового месяца заново, сохраняя исторические и ручные записи. */
internal fun BudgetViewModel.doRecalcInterest(d: Deposit) {
    viewModelScope.launch {
        val fresh = dao.depositById(d.id) ?: d
        dao.clearAutoInterestAfter(fresh.id, fresh.baselineYm)
        doEnsureInterest()
        message = "Проценты пересчитаны"
    }
}

internal fun BudgetViewModel.doSetCushionCents(cents: Long) {
    store.update { it.copy(cushionCents = cents.coerceAtLeast(0L)) }
    message = "Финансовая подушка обновлена"
}
