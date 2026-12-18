package ru.familybudget.app

import android.app.Application
import android.database.sqlite.SQLiteConstraintException
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import kotlinx.coroutines.launch
import ru.familybudget.app.data.Account
import ru.familybudget.app.data.AppSettings
import ru.familybudget.app.data.Category
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.Operation
import ru.familybudget.app.logic.ReminderScheduler
import ru.familybudget.app.logic.Stats
import java.time.LocalDate
import java.time.YearMonth

/** Идемпотентная галочка оплаты обязательного платежа внутри транзакции + синхронизация рассрочек. */
internal fun BudgetViewModel.doToggleMandatory(m: Mandatory, ym: YearMonth, paid: Boolean) {
    viewModelScope.launch {
        val start = ym.atDay(1).toEpochDay()
        val end = ym.atEndOfMonth().toEpochDay()
        val now = System.currentTimeMillis()
        var inserted = false
        var updated = false
        var removed = false
        var autoMatchedNotice = false
        db.withTransaction {
            val existing = dao.findMandatoryOperationsInRange(m.id, start, end)
            val monthOps = Stats.opsInMonth(dao.operationsOnce(), ym)
            val (_, matchedIds) = Stats.matchMandatoryPayments(monthOps, listOf(m))
            if (paid) {
                if (existing.isEmpty()) {
                    val autoOp = monthOps.firstOrNull { it.id in matchedIds }
                    if (autoOp != null) {
                        dao.updateOperation(autoOp.copy(mandatoryId = m.id, synced = false, updatedAt = now))
                        updated = true
                    } else {
                        val today = LocalDate.now()
                        val date = if (YearMonth.from(today) == ym) today else ym.atDay(m.day.coerceIn(1, ym.lengthOfMonth()))
                        val acc = dao.accountsOnce().firstOrNull()?.name.orEmpty()
                        dao.insertOperation(
                            Operation(
                                date = date.toEpochDay(),
                                amountCents = m.amountCents,
                                type = OpType.EXPENSE,
                                category = m.category.ifBlank { "Обязательные платежи" },
                                comment = m.name,
                                person = settings.value.persons.firstOrNull().orEmpty(),
                                account = acc,
                                mandatoryId = m.id,
                                createdAt = now,
                                updatedAt = now
                            )
                        )
                        inserted = true
                    }
                }
            } else {
                if (existing.isNotEmpty()) {
                    dao.softDeleteMandatoryInRange(m.id, start, end, now)
                    removed = true
                } else if (matchedIds.isNotEmpty()) {
                    val stalePinned = monthOps.filter { it.id in matchedIds && it.mandatoryId != null }
                    if (stalePinned.isNotEmpty()) {
                        stalePinned.forEach { dao.softDeleteOperation(it.id, now) }
                        removed = true
                    } else {
                        autoMatchedNotice = true
                    }
                }
            }
        }
        if (autoMatchedNotice) {
            message = "Платёж зачтён по ручной операции — отредактируйте или удалите её в «Тратах»"
        }
        // Двусторонняя синхронизация связанного Сплита / рассрочки (долг + сегмент месяца)
        if (inserted || updated || removed) {
            val ymStr = ym.toString()
            store.update { s ->
                val hasMatch = s.installments.any { it.title.trim().equals(m.name.trim(), ignoreCase = true) }
                if (!hasMatch) s
                else s.copy(installments = s.installments.map { inst ->
                    if (inst.title.trim().equals(m.name.trim(), ignoreCase = true)) {
                        if (inserted || updated) {
                            val alreadyInMonth = ymStr in inst.paidMonths
                            val rawPaid = if (alreadyInMonth) inst.paidCents else inst.paidCents + m.amountCents
                            val nextPaid = if (inst.totalDebtCents > 0L) rawPaid.coerceAtMost(inst.totalDebtCents) else rawPaid
                            inst.copy(paidCents = nextPaid, paidMonths = inst.paidMonths + ymStr)
                        } else {
                            val wasInMonth = ymStr in inst.paidMonths
                            val nextPaid = if (wasInMonth) (inst.paidCents - m.amountCents).coerceAtLeast(0L) else inst.paidCents
                            inst.copy(
                                paidCents = nextPaid,
                                paidMonths = inst.paidMonths - ymStr
                            )
                        }
                    } else inst
                })
            }
        }
        if ((inserted || updated) && settings.value.autoSync) {
            sync()
        } else if (removed) {
            if (settings.value.autoSync) sync() else syncOnBackground()
        }
    }
}

internal fun BudgetViewModel.doSetMandatoryEndMonth(name: String, endYm: String) {
    val key = name.trim().lowercase()
    if (key.isBlank()) return
    val clean = endYm.trim()
    val validYm = runCatching { YearMonth.parse(clean).toString() }.getOrNull()
    store.update { st ->
        val next = st.mandatoryEndMonths.toMutableMap()
        if (validYm != null) next[key] = validYm else next.remove(key)
        st.copy(mandatoryEndMonths = next)
    }
}

internal fun BudgetViewModel.doSaveCategory(c: Category, oldName: String?) {
    val cleanName = c.name.trim()
    if (cleanName.isEmpty()) return
    val cleanCat = c.copy(name = cleanName, limitCents = c.limitCents.coerceAtLeast(0L))
    viewModelScope.launch {
        try {
            val renamed = oldName != null && oldName != cleanName
            val now = System.currentTimeMillis()
            db.withTransaction {
                if (cleanCat.id == 0L) {
                    dao.insertCategory(cleanCat)
                } else {
                    dao.updateCategory(cleanCat)
                    if (renamed && oldName != null) {
                        dao.renameCategoryInOperations(oldName, cleanName, now)
                        dao.renameCategoryInMandatory(oldName, cleanName)
                        dao.deleteConflictingPlans(oldName, cleanName)
                        dao.renameCategoryInPlans(oldName, cleanName)
                    }
                }
            }
            if (renamed && oldName != null) {
                store.update { st ->
                    val icon = st.categoryIcons[oldName]
                    if (icon != null) st.copy(categoryIcons = (st.categoryIcons - oldName) + (cleanName to icon))
                    else st
                }
                if (settings.value.autoSync) sync()
            }
        } catch (_: SQLiteConstraintException) {
            message = "Категория «$cleanName» уже существует"
        }
    }
}

internal fun BudgetViewModel.doSaveAccount(a: Account, oldName: String?) {
    val cleanName = a.name.trim()
    if (cleanName.isEmpty()) return
    val cleanAcc = a.copy(name = cleanName)
    viewModelScope.launch {
        try {
            val renamed = oldName != null && oldName != cleanName
            val now = System.currentTimeMillis()
            db.withTransaction {
                if (cleanAcc.id == 0L) {
                    dao.insertAccount(cleanAcc)
                } else {
                    dao.updateAccount(cleanAcc)
                    if (renamed && oldName != null) {
                        dao.renameAccountInOperations(oldName, cleanName, now)
                        dao.renameDestAccountInOperations(oldName, cleanName, now)
                    }
                }
            }
            if (renamed && settings.value.autoSync) sync()
        } catch (_: SQLiteConstraintException) {
            message = "Счёт «$cleanName» уже существует"
        }
    }
}

internal fun BudgetViewModel.doSetDailyReminder(enabled: Boolean) {
    store.update { it.copy(dailyReminder = enabled) }
    val ctx = getApplication<Application>()
    ReminderScheduler.rescheduleAll(ctx, settings.value)
}

internal fun BudgetViewModel.doUpdateNotifications(change: (AppSettings) -> AppSettings) {
    store.update(change)
    ReminderScheduler.rescheduleAll(getApplication(), settings.value)
}

internal fun BudgetViewModel.doSendTestNotification() {
    ReminderScheduler.sendTest(getApplication())
    message = "Тестовое уведомление отправлено"
}

internal fun BudgetViewModel.doSetBankAutoTrack(enabled: Boolean) {
    store.update { it.copy(bankAutoTrackEnabled = enabled) }
    message = if (enabled) "Авто-учёт оплат из банков включён" else "Авто-учёт оплат из банков выключен"
}

internal fun BudgetViewModel.doSetIncomeDates(
    salary1Days: String,
    salary2Days: String,
    benefitsDay: String,
    bonusDay: String
) {
    store.update {
        it.copy(
            salary1Days = salary1Days.trim(),
            salary2Days = salary2Days.trim(),
            benefitsDay = benefitsDay.trim(),
            bonusDay = bonusDay.trim()
        )
    }
    message = "Даты поступлений сохранены"
}

internal fun defaultBudgetCategories(): List<Category> {
    fun exp(name: String) = Category(name = name, isIncome = false, limitCents = 0)
    return listOf(
        exp("Аренда квартиры"), exp("Транспорт"), exp("Связь и интернет"),
        exp("Стрижка, маникюр"), exp("Продукты"), exp("Развлечения"),
        exp("Коммунальные платежи"), exp("Кафе и рестораны"), exp("Здоровье"),
        exp("Одежда и обувь"), exp("Дом и быт"), exp("Подписки"), exp("Подарки"),
        exp("Спорт"), exp("Кредит"), exp("Подушка безопасности"), exp("Прочие расходы"),
        Category(name = "Зарплата", isIncome = true),
        Category(name = "Аванс", isIncome = true),
        Category(name = "Подработка", isIncome = true),
        Category(name = "Прочие доходы", isIncome = true)
    )
}
