package ru.familybudget.app

import android.app.Application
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
        var removed = false
        var autoMatchedNotice = false
        db.withTransaction {
            val existing = dao.findMandatoryOperationsInRange(m.id, start, end)
            val monthOps = Stats.opsInMonth(dao.operationsOnce(), ym)
            val (_, matchedIds) = Stats.matchMandatoryPayments(monthOps, listOf(m))
            if (paid) {
                if (existing.isEmpty()) {
                    val autoOp = monthOps.firstOrNull { it.id in matchedIds && it.mandatoryId == null }
                    if (autoOp != null) {
                        dao.updateOperation(autoOp.copy(mandatoryId = m.id, synced = false, updatedAt = now))
                    } else {
                        val today = LocalDate.now()
                        val date = if (YearMonth.from(today) == ym) today else ym.atDay(minOf(m.day, ym.lengthOfMonth()))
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
                    autoMatchedNotice = true
                }
            }
        }
        if (autoMatchedNotice) {
            message = "Платёж зачтён по ручной операции — отредактируйте или удалите её в «Тратах»"
        }
        // Если это связанный Сплит/рассрочка — обновляем оплаченную часть долга и отметку конкретного месяца
        if (inserted || removed) {
            val ymStr = ym.toString()
            store.update { s ->
                val hasMatch = s.installments.any { it.title.equals(m.name.trim(), ignoreCase = true) }
                if (!hasMatch) s
                else s.copy(installments = s.installments.map { inst ->
                    if (inst.title.equals(m.name.trim(), ignoreCase = true)) {
                        if (inserted) {
                            val nextPaid = (inst.paidCents + m.amountCents).coerceAtMost(inst.totalDebtCents)
                            inst.copy(paidCents = nextPaid, paidMonths = inst.paidMonths + ymStr)
                        } else {
                            val nextMonths = inst.paidMonths - ymStr
                            inst.copy(
                                paidCents = (inst.paidCents - m.amountCents).coerceAtLeast(0L),
                                paidMonths = nextMonths
                            )
                        }
                    } else inst
                })
            }
        }
        if (inserted && settings.value.autoSync) sync()
    }
}

internal fun BudgetViewModel.doSetMandatoryEndMonth(name: String, endYm: String) {
    val key = name.trim().lowercase()
    if (key.isBlank()) return
    val clean = endYm.trim()
    store.update { st ->
        val next = st.mandatoryEndMonths.toMutableMap()
        if (clean.matches(Regex("^\\d{4}-\\d{2}$"))) next[key] = clean else next.remove(key)
        st.copy(mandatoryEndMonths = next)
    }
}

internal fun BudgetViewModel.doSaveCategory(c: Category, oldName: String?) {
    viewModelScope.launch {
        if (c.id == 0L) {
            dao.insertCategory(c)
        } else {
            dao.updateCategory(c)
            if (oldName != null && oldName != c.name) {
                dao.renameCategoryInOperations(oldName, c.name)
                dao.renameCategoryInMandatory(oldName, c.name)
                dao.renameCategoryInPlans(oldName, c.name)
            }
        }
    }
}

internal fun BudgetViewModel.doSaveAccount(a: Account, oldName: String?) {
    viewModelScope.launch {
        if (a.id == 0L) {
            dao.insertAccount(a)
        } else {
            dao.updateAccount(a)
            if (oldName != null && oldName != a.name) {
                dao.renameAccountInOperations(oldName, a.name)
                dao.renameDestAccountInOperations(oldName, a.name)
            }
        }
    }
}

internal fun BudgetViewModel.doSetDailyReminder(enabled: Boolean) {
    store.update { it.copy(dailyReminder = enabled) }
    val ctx = getApplication<Application>()
    if (enabled) ReminderScheduler.scheduleDaily20(ctx) else ReminderScheduler.cancel(ctx)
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
