package ru.familybudget.app

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.familybudget.app.data.Account
import ru.familybudget.app.data.AppSettings
import ru.familybudget.app.data.AppUpdater
import ru.familybudget.app.data.BackupManager
import ru.familybudget.app.data.BudgetDb
import ru.familybudget.app.data.UpdateInfo
import ru.familybudget.app.data.Category
import ru.familybudget.app.data.Deposit
import ru.familybudget.app.data.InterestEntry
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.PlanItem
import ru.familybudget.app.logic.Deposits
import ru.familybudget.app.logic.Game
import ru.familybudget.app.logic.GameState
import ru.familybudget.app.logic.Plans
import ru.familybudget.app.logic.Stats
import ru.familybudget.app.data.Operation
import ru.familybudget.app.data.SheetsSync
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

class BudgetViewModel(app: Application) : AndroidViewModel(app) {
    private val db = BudgetDb.get(app)
    private val dao = db.dao()
    private val store = FamilyBudgetApp.settingsStore(app)

    val settings: StateFlow<AppSettings> = store.flow
    // Автоматически останавливает подписки Room Flow через 5 сек после сворачивания приложения (экономия АКБ)
    private val shared = SharingStarted.WhileSubscribed(5_000L)
    val operations: StateFlow<List<Operation>> =
        dao.operations().stateIn(viewModelScope, shared, emptyList())
    val categories: StateFlow<List<Category>> =
        dao.categories().stateIn(viewModelScope, shared, emptyList())
    val accounts: StateFlow<List<Account>> =
        dao.accounts().stateIn(viewModelScope, shared, emptyList())
    val mandatory: StateFlow<List<Mandatory>> =
        dao.mandatory().stateIn(viewModelScope, shared, emptyList())
    val plans: StateFlow<List<PlanItem>> =
        dao.plans().stateIn(viewModelScope, shared, emptyList())
    val deposits: StateFlow<List<Deposit>> =
        dao.deposits().stateIn(viewModelScope, shared, emptyList())
    val interest: StateFlow<List<InterestEntry>> =
        dao.interest().stateIn(viewModelScope, shared, emptyList())

    private val _today = MutableStateFlow(LocalDate.now())
    /** Актуальная дата: обновляется при возврате приложения на передний план (переживает смену суток и месяца). */
    val today: StateFlow<LocalDate> = _today

    /** Единое состояние геймификации (считается на Dispatchers.Default, а не повторно на UI-потоке). */
    val gameState: StateFlow<GameState> = combine(operations, plans, mandatory, _today) { ops, pl, mand, date ->
        Game.compute(ops, pl, mand, date)
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        shared,
        Game.compute(emptyList(), emptyList(), emptyList(), LocalDate.now())
    )

    val unsyncedCount: StateFlow<Int> =
        operations.map { list -> list.count { !it.synced } }.stateIn(viewModelScope, shared, 0)

    var month by mutableStateOf(YearMonth.now())
        private set
    var year by mutableIntStateOf(LocalDate.now().year)
        private set
    var editing by mutableStateOf<Operation?>(null)
        private set
    var syncing by mutableStateOf(false)
        private set
    var manualRefreshing by mutableStateOf(false)
        private set
    var message by mutableStateOf("")
        private set
    var updateInfo by mutableStateOf<UpdateInfo?>(null)
        private set
    var updateProgress by mutableStateOf<Int?>(null)
        private set
    var checkingUpdate by mutableStateOf(false)
        private set
    /** Месяц, для которого сейчас открыт редактор плана (null — закрыт). */
    var planEditing by mutableStateOf<YearMonth?>(null)
        private set
    /** Выгрузка красивого отчёта в Google Таблицу: 0 — нет, 1 — идёт, 2 — готово, 3 — ошибка. */
    var exportState by mutableIntStateOf(0)
        private set
    var exportUrl by mutableStateOf("")
        private set
    var exportMessage by mutableStateOf("")
        private set

    init {
        viewModelScope.launch(Dispatchers.IO) {
            db.withTransaction {
                if (dao.accountCount() == 0) {
                    dao.insertAccount(Account(name = "Карта"))
                    dao.insertAccount(Account(name = "Наличные"))
                }
                if (dao.categoryCount() == 0) {
                    dao.insertCategories(defaultCategories())
                }

                // 1. Гарантируем наличие актуальных ключевых категорий (без дублирования устаревших имён)
                val existingLower = dao.categoriesOnce().filter { !it.isIncome }.map { it.name.lowercase() }.toMutableSet()
                val requiredCategories = listOf(
                    "Аренда квартиры", "Транспорт", "Связь и интернет",
                    "Стрижка, маникюр", "Продукты", "Развлечения", "Коммунальные платежи",
                    "Кафе и рестораны", "Подписки", "Подарки", "Спорт", "Кредит", "Прочие расходы",
                    "Маркетплейсы", "Траты на ребёнка", "Сплит и рассрочки", "Кофейни и пекарни"
                )
                requiredCategories.forEach { name ->
                    if (name.lowercase() !in existingLower) {
                        dao.insertCategory(Category(name = name, isIncome = false))
                        existingLower.add(name.lowercase())
                    }
                }

                // 2. Аккуратно мигрируем устаревшие дубли категорий с сохранением планов по месяцам
                val dupPairs = listOf(
                    "Коммуналка" to "Коммунальные платежи",
                    "Развлечения и досуг" to "Развлечения",
                    "Транспорт и бензин" to "Транспорт"
                )
                val catsNow = dao.categoriesOnce()
                val mandNow = dao.mandatoryOnce()
                dupPairs.forEach { (oldName, newName) ->
                    val hasOldCat = catsNow.any { it.name.equals(oldName, ignoreCase = true) }
                    if (catsNow.none { it.name.equals(newName, ignoreCase = true) }) {
                        dao.insertCategory(Category(name = newName, isIncome = false))
                    }
                    dao.renameCategoryInOperations(oldName, newName)
                    dao.renameCategoryInMandatory(oldName, newName)
                    dao.deleteConflictingPlans(oldName, newName)
                    dao.renameCategoryInPlans(oldName, newName)
                    if (hasOldCat) {
                        catsNow.filter { it.name.equals(oldName, ignoreCase = true) }
                            .forEach { dao.deleteCategory(it) }
                    }
                    mandNow.filter { it.name.equals(oldName, ignoreCase = true) }
                        .forEach { dao.deleteMandatory(it) }
                }
            }
            ensureInterest()
        }
    }

    // ---------- навигация по периодам
    fun shiftMonth(delta: Int) { month = month.plusMonths(delta.toLong()) }
    fun shiftYear(delta: Int) { year += delta }

    // ---------- редактор операции
    fun startNew(type: String = OpType.EXPENSE) {
        val firstAccount = accounts.value.firstOrNull()?.name.orEmpty()
        editing = Operation(
            date = LocalDate.now().toEpochDay(),
            amountCents = 0,
            type = type,
            category = "",
            person = settings.value.persons.firstOrNull().orEmpty(),
            account = firstAccount
        )
    }

    fun edit(op: Operation) { editing = op }
    fun closeEditor() { editing = null }

    fun saveOperation(op: Operation) {
        viewModelScope.launch {
            val catName = op.category.trim()
            if (op.type != OpType.TRANSFER && catName.isNotEmpty()) {
                val isInc = op.type == OpType.INCOME
                val exists = dao.categoriesOnce().any { it.isIncome == isInc && it.name.equals(catName, ignoreCase = true) }
                if (!exists) dao.insertCategory(Category(name = catName, isIncome = isInc))
            }
            val now = System.currentTimeMillis()
            val clean = op.copy(
                category = catName,
                synced = false,
                deleted = false,
                createdAt = if (op.id == 0L) now else op.createdAt,
                updatedAt = now
            )
            if (clean.id == 0L) dao.insertOperation(clean) else dao.updateOperation(clean)
            editing = null
            if (settings.value.autoSync) sync()
        }
    }

    fun deleteOperation(op: Operation) {
        viewModelScope.launch {
            dao.softDeleteOperation(op.id, System.currentTimeMillis())
            editing = null
            syncOnBackground()
        }
    }

    /** Восстанавливает мягко удалённую операцию с сохранением её исходного id, uid и mandatoryId. */
    fun restoreOperation(op: Operation) {
        viewModelScope.launch {
            dao.restoreOperation(op.id, System.currentTimeMillis())
            if (settings.value.autoSync) sync()
        }
    }

    /** Сохраняет фикс-зарплату, пособие, ожидаемую премию и параметры калькулятора премии. */
    fun saveSalaryAndBonus(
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

    /** Фиксирует ожидаемую премию в основной доход (удобно 15-го числа) и обнуляет ожидаемую. */
    fun confirmExpectedBonus(customCents: Long? = null) {
        val s = settings.value
        val amount = (customCents ?: s.expectedBonus).coerceAtLeast(0L)
        if (amount <= 0L) return
        val accName = accounts.value.firstOrNull()?.name ?: "Основной"
        val person = s.persons.firstOrNull() ?: "Я"
        saveOperation(
            Operation(
                date = java.time.LocalDate.now().toEpochDay(),
                type = OpType.INCOME,
                amountCents = amount,
                category = "Премия",
                account = accName,
                person = person,
                comment = "Премия (зафиксирована)"
            )
        )
        store.update { it.copy(expectedBonus = 0L) }
        message = "Премия зафиксирована в доход!"
    }

    // ---------- обязательные платежи: идемпотентная галочка внутри транзакции
    fun toggleMandatory(m: Mandatory, ym: YearMonth, paid: Boolean) {
        viewModelScope.launch {
            val start = ym.atDay(1).toEpochDay()
            val end = ym.atEndOfMonth().toEpochDay()
            val now = System.currentTimeMillis()
            var inserted = false
            var removed = false
            db.withTransaction {
                val existing = dao.findMandatoryOperationsInRange(m.id, start, end)
                if (paid) {
                    if (existing.isEmpty()) {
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
                } else {
                    if (existing.isNotEmpty()) {
                        dao.softDeleteMandatoryInRange(m.id, start, end, now)
                        removed = true
                    }
                }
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
                                if (inst.paidCents >= m.amountCents) {
                                    inst.copy(paidCents = inst.paidCents - m.amountCents, paidMonths = nextMonths)
                                } else {
                                    inst.copy(
                                        totalDebtCents = inst.totalDebtCents + (m.amountCents - inst.paidCents),
                                        paidCents = 0L,
                                        paidMonths = nextMonths
                                    )
                                }
                            }
                        } else inst
                    })
                }
            }
            if (inserted && settings.value.autoSync) sync()
        }
    }

    // ---------- первая настройка и профиль
    fun completeOnboarding(d: OnboardingData) {
        viewModelScope.launch {
            val nowYm = if (d.forNextMonth) YearMonth.now().plusMonths(1) else YearMonth.now()
            if (d.forNextMonth) month = nowYm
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
            savePlanInternal(nowYm, d.plan, d.incomeCents, d.planDays)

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

    fun skipOnboarding() { store.update { it.copy(onboarded = true) } }

    fun saveProfile(name: String, incomeCents: Long, budgetCents: Long) {
        store.update { st ->
            val n = name.trim()
            val people = if (n.isEmpty() || n in st.persons) st.persons else listOf(n) + st.persons
            st.copy(userName = n, persons = people, monthlyIncome = incomeCents, monthlyBudget = budgetCents)
        }
        message = "Сохранено ✅"
    }

    fun hideTips() { store.update { it.copy(hideTips = true) } }

    // ---------- план на месяц
    fun openPlan(ym: YearMonth) { planEditing = ym }
    fun closePlan() { planEditing = null }

    fun savePlan(ym: YearMonth, items: Map<String, Long>, incomeCents: Long) {
        viewModelScope.launch {
            savePlanInternal(ym, items, incomeCents)
            planEditing = null
        }
    }

    fun copyPlanFromPreviousMonth(ym: YearMonth) {
        val prevYm = ym.minusMonths(1).toString()
        val prevItems = plans.value.filter { it.ym == prevYm && it.amountCents > 0 }
        if (prevItems.isEmpty()) {
            message = "За прошлый месяц плана нет"
            return
        }
        viewModelScope.launch {
            val map = prevItems.associate { it.category to it.amountCents }
            savePlanInternal(ym, map, settings.value.monthlyIncome)
            message = "План прошлого месяца скопирован ✅"
        }
    }

    private suspend fun savePlanInternal(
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
        syncBills(ym, rows, dayOverrides)
        message = "План сохранён 🎉"
    }

    /** Ежемесячные платежи (аренда, кредит, связь, коммунальные) получают галочку «оплачено». */
    private suspend fun syncBills(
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
    fun saveFixed(ym: YearMonth, items: Map<String, Long>) {
        viewModelScope.launch {
            val key = ym.toString()
            val rows = items.filter { it.value > 0 }.map { PlanItem(ym = key, category = it.key, amountCents = it.value) }
            db.withTransaction {
                items.keys.forEach { dao.deletePlanItem(key, it) }
                if (rows.isNotEmpty()) dao.insertPlans(rows)
            }
            syncBills(ym, rows)
            store.update { it.copy(fixedPromptYm = key) }
            message = "Платежи сохранены ✅"
        }
    }

    fun dismissFixed(ym: YearMonth) { store.update { it.copy(fixedPromptYm = ym.toString()) } }

    // ---------- вклады и накопительные счета
    private suspend fun ensureInterest() {
        val now = YearMonth.now()
        val all = dao.interestOnce()
        dao.depositsOnce().forEach { d ->
            val add = Deposits.missing(d, all.filter { it.depositId == d.id }, now)
            if (add.isNotEmpty()) dao.insertInterest(add)
        }
    }

    /** balanceCents = null означает «сумму не меняли». Новая сумма становится точкой отсчёта с этого месяца. */
    fun saveDeposit(d: Deposit, balanceCents: Long?) {
        viewModelScope.launch {
            val now = YearMonth.now().toString()
            if (d.id == 0L) {
                dao.insertDeposit(d.copy(principalCents = balanceCents ?: 0L, baselineYm = now))
            } else if (balanceCents != null) {
                dao.updateDeposit(d.copy(principalCents = balanceCents, baselineYm = now))
                dao.clearInterest(d.id)
            } else {
                dao.updateDeposit(d)
            }
            ensureInterest()
            message = "Сохранено ✅"
        }
    }

    fun deleteDeposit(d: Deposit) {
        viewModelScope.launch {
            dao.clearInterest(d.id)
            dao.deleteDeposit(d)
        }
    }

    /** Исправить сумму процентов за конкретный месяц. */
    fun saveInterest(e: InterestEntry, amountCents: Long) {
        viewModelScope.launch { dao.updateInterest(e.copy(amountCents = amountCents, manual = true)) }
    }

    /** Записать доход по процентам на вклад за месяц (не учитывается в месячном общем доходе). */
    fun recordDepositInterest(depositId: Long, ym: YearMonth, amountCents: Long) {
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
            message = "Проценты записаны во вклад (без учёта в доходе месяца) ✅"
        }
    }

    /** Пересчитать проценты заново, кроме тех, что вы исправили вручную. */
    fun recalcInterest(d: Deposit) {
        viewModelScope.launch {
            dao.clearAutoInterest(d.id)
            ensureInterest()
            message = "Проценты пересчитаны"
        }
    }

    fun setExcludeInterestFromIncome(exclude: Boolean) {
        store.update { it.copy(excludeInterestFromIncome = exclude) }
    }

    fun setMandatoryEndMonth(name: String, endYm: String) {
        val key = name.trim().lowercase()
        if (key.isBlank()) return
        val clean = endYm.trim()
        store.update { st ->
            val next = st.mandatoryEndMonths.toMutableMap()
            if (clean.matches(Regex("^\\d{4}-\\d{2}$"))) next[key] = clean else next.remove(key)
            st.copy(mandatoryEndMonths = next)
        }
    }

    // ---------- справочники
    fun saveCategory(c: Category, oldName: String?) {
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

    fun deleteCategory(c: Category) { viewModelScope.launch { dao.deleteCategory(c) } }

    fun saveAccount(a: Account, oldName: String?) {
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

    fun deleteAccount(a: Account) { viewModelScope.launch { dao.deleteAccount(a) } }

    fun saveMandatory(m: Mandatory) {
        viewModelScope.launch { if (m.id == 0L) dao.insertMandatory(m) else dao.updateMandatory(m) }
    }

    fun deleteMandatory(m: Mandatory) { viewModelScope.launch { dao.deleteMandatory(m) } }

    // ---------- настройки
    fun addPerson(name: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        store.update { s -> if (n in s.persons) s else s.copy(persons = s.persons + n) }
    }

    fun removePerson(name: String) {
        store.update { s -> if (s.persons.size > 1) s.copy(persons = s.persons - name) else s }
    }

    fun setCurrency(value: String) { store.update { it.copy(currency = value.trim().ifBlank { "₽" }) } }
    fun setApi(url: String, token: String) { store.update { it.copy(apiUrl = url.trim(), token = token.trim()) } }
    fun setAutoSync(value: Boolean) { store.update { it.copy(autoSync = value) } }
    fun setDailyReminder(enabled: Boolean) {
        store.update { it.copy(dailyReminder = enabled) }
        val ctx = getApplication<Application>()
        if (enabled) ru.familybudget.app.logic.ReminderScheduler.scheduleDaily20(ctx)
        else ru.familybudget.app.logic.ReminderScheduler.cancel(ctx)
    }
    fun setSavingsPercent(pct: Int) { store.update { it.copy(savingsPercent = pct) } }

    fun setWallpaperBackground(enabled: Boolean) {
        store.update { it.copy(wallpaperBackground = enabled) }
    }

    fun toggleHideAmounts() {
        store.update { it.copy(hideAmounts = !it.hideAmounts) }
    }

    fun setGlassOpacity(alpha: Float) {
        store.update { it.copy(glassOpacity = alpha.coerceIn(0.20f, 0.85f)) }
    }

    fun setBlurRadius(radius: Int) {
        store.update { it.copy(blurRadius = radius.coerceIn(0, 120)) }
    }

    fun setAccentTheme(theme: String) {
        store.update { it.copy(accentTheme = theme) }
    }

    fun setUiStyle(style: String) {
        store.update { it.copy(uiStyle = style) }
    }

    /** Изменить фиксированную ежемесячную зарплату в настройках. */
    fun setFixedSalary(salaryCents: Long) {
        val clean = salaryCents.coerceAtLeast(0L)
        store.update { it.copy(monthlyIncome = clean) }
        message = "Фиксированная зарплата обновлена"
    }

    /** Записать (или пропустить) ежемесячную премию 1-го числа, обновить фикс. зарплату и при желании перенести план. */
    fun submitMonthlyBonus(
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

    fun setCushionCents(cents: Long) {
        store.update { it.copy(cushionCents = cents.coerceAtLeast(0L)) }
        message = "Финансовая подушка обновлена 🛡️"
    }

    fun updateNotifications(change: (AppSettings) -> AppSettings) {
        store.update(change)
        ru.familybudget.app.logic.ReminderScheduler.rescheduleAll(getApplication(), settings.value)
    }

    fun sendTestNotification() {
        ru.familybudget.app.logic.ReminderScheduler.sendTest(getApplication())
        message = "Тестовое уведомление отправлено 🔔"
    }

    fun setBankAutoTrack(enabled: Boolean) {
        store.update { it.copy(bankAutoTrackEnabled = enabled) }
        message = if (enabled) "Авто-учёт оплат из банков включён 🏦" else "Авто-учёт оплат из банков выключен"
    }

    fun setHomeBillsExpanded(expanded: Boolean) {
        store.update { it.copy(homeBillsExpanded = expanded) }
    }

    fun setHomeQuestsExpanded(expanded: Boolean) {
        store.update { it.copy(homeQuestsExpanded = expanded) }
    }

    fun setIncomeDates(salary1Days: String, salary2Days: String, benefitsDay: String, bonusDay: String) {
        store.update {
            it.copy(
                salary1Days = salary1Days.trim(),
                salary2Days = salary2Days.trim(),
                benefitsDay = benefitsDay.trim(),
                bonusDay = bonusDay.trim()
            )
        }
        message = "Даты поступлений сохранены 📅"
    }

    fun markBadgesSeen(titles: Set<String>) {
        if (titles.isEmpty()) return
        store.update { it.copy(seenBadges = it.seenBadges + titles) }
    }

    fun setMenuOrder(order: List<String>) {
        store.update { it.copy(menuOrder = order) }
    }

    fun markNoSpendToday() {
        val todayStr = LocalDate.now().toString()
        store.update { it.copy(noSpendDays = it.noSpendDays + todayStr) }
        message = "🧘 День без трат засчитан! +20 XP"
    }

    fun saveInstallment(item: ru.familybudget.app.data.InstallmentItem) {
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
                setMandatoryEndMonth(item.title, item.endMonth)
            } else if (existing != null && oldItem?.linkToMandatory == true) {
                dao.deleteMandatory(existing)
                setMandatoryEndMonth(existing.name, "")
            }
        }
        message = if (item.linkToMandatory) "Рассрочка сохранена и добавлена в обязательные 💳" else "Рассрочка сохранена 💳"
    }

    fun deleteInstallment(id: Long) {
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

    fun payInstallment(id: Long, amountCents: Long, targetYm: YearMonth = month) {
        if (amountCents <= 0L) return
        val target = settings.value.installments.firstOrNull { it.id == id } ?: return
        val ymStr = targetYm.toString()
        store.update { s ->
            val list = s.installments.map {
                if (it.id == id) {
                    val nextPaid = (it.paidCents + amountCents).coerceAtMost(it.totalDebtCents)
                    it.copy(paidCents = nextPaid, paidMonths = it.paidMonths + ymStr)
                } else it
            }
            s.copy(installments = list)
        }
        viewModelScope.launch {
            val linkedMandatoryId = if (target.linkToMandatory) {
                dao.mandatoryOnce().firstOrNull { it.name.equals(target.title.trim(), ignoreCase = true) }?.id
            } else null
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
                    amountCents = amountCents,
                    type = OpType.EXPENSE,
                    category = "Сплит и рассрочки",
                    comment = target.title.trim(),
                    person = person,
                    account = account,
                    mandatoryId = linkedMandatoryId
                )
            )
        }
        message = "Платёж по «${target.title}» за ${Fmt.monthTitle(targetYm).lowercase()} записан (+10 XP) 💳"
    }

    fun addToCushion(deltaCents: Long, deductFromAccount: Boolean = false) {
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
    fun quickAddExpense(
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

    fun checkForUpdate(silent: Boolean = true) {
        if (checkingUpdate || updateProgress != null) return
        viewModelScope.launch {
            checkingUpdate = true
            try {
                val info = withContext(Dispatchers.IO) { AppUpdater.checkLatest(getApplication()) }
                updateInfo = info
                if (info == null && !silent) {
                    message = "У вас установлена последняя версия (${AppUpdater.currentVersion(getApplication())})"
                }
            } catch (_: Exception) {
                if (!silent) message = "Не удалось проверить обновления"
            } finally {
                checkingUpdate = false
            }
        }
    }

    fun startAppUpdate() {
        val info = updateInfo ?: return
        if (updateProgress != null) return
        viewModelScope.launch {
            updateProgress = 0
            try {
                withContext(Dispatchers.IO) {
                    AppUpdater.downloadAndInstall(getApplication(), info.apkUrl) { pct ->
                        viewModelScope.launch(Dispatchers.Main) { updateProgress = pct }
                    }
                }
                updateInfo = null
            } catch (e: Exception) {
                message = "Ошибка обновления: ${e.message ?: "не удалось скачать"}"
            } finally {
                updateProgress = null
            }
        }
    }

    fun dismissUpdate() {
        if (updateProgress == null) updateInfo = null
    }

    /** Полный сброс локальных данных и возврат к экрану первоначальной настройки. */
    fun resetAllData(alsoClearCloud: Boolean = false) {
        viewModelScope.launch {
            var cloudNote = ""
            if (alsoClearCloud) {
                cloudNote = " " + SheetsSync.clearRemote(settings.value)
            }
            db.withTransaction {
                dao.clearOperations()
                dao.clearMandatory()
                dao.clearCategories()
                dao.clearAccounts()
                dao.clearAllPlans()
                dao.clearDeposits()
                dao.clearAllInterest()
                dao.insertAccount(Account(name = "Карта"))
                dao.insertAccount(Account(name = "Наличные"))
                listOf("Продукты", "Аренда квартиры", "Коммунальные платежи", "Транспорт", "Связь и интернет", "Кредит", "Развлечения")
                    .forEach { dao.insertCategory(Category(name = it, isIncome = false)) }
                dao.insertCategory(Category(name = "Зарплата", isIncome = true))
            }
            store.update { st ->
                st.copy(
                    onboarded = false,
                    monthlyIncome = 0L,
                    monthlyBudget = 0L,
                    fixedAllowance = 0L,
                    expectedBonus = 0L,
                    bonusBase = 0L,
                    bonusPercent = 0f,
                    cushionCents = 0L,
                    fixedPromptYm = "",
                    bonusPromptYm = "",
                    goals = emptyList(),
                    installments = emptyList(),
                    mandatoryEndMonths = emptyMap(),
                    noSpendDays = emptySet(),
                    seenBadges = emptySet(),
                    activeStrategy = ""
                )
            }
            editing = null
            planEditing = null
            message = "Данные сброшены" + cloudNote
        }
    }
    fun setStrategy(id: String) { store.update { it.copy(activeStrategy = id) } }
    fun saveGoal(goal: ru.familybudget.app.data.SavingsGoal) {
        store.update { st ->
            val id = if (goal.id == 0L) (st.goals.maxOfOrNull { it.id } ?: 0L) + 1L else goal.id
            val next = goal.copy(id = id)
            val list = if (st.goals.any { it.id == id }) st.goals.map { if (it.id == id) next else it } else st.goals + next
            st.copy(goals = list)
        }
    }
    fun deleteGoal(id: Long) {
        store.update { st -> st.copy(goals = st.goals.filterNot { it.id == id }) }
    }
    fun setCategoryIcon(categoryName: String, iconKey: String) {
        store.update { st ->
            val next = st.categoryIcons.toMutableMap()
            if (iconKey.isBlank()) next.remove(categoryName) else next[categoryName] = iconKey
            st.copy(categoryIcons = next)
        }
    }

    // ---------- синхронизация с Google-таблицей
    fun sync() {
        if (syncing) return
        viewModelScope.launch {
            syncing = true
            message = SheetsSync.push(db, dao, settings.value)
            syncing = false
        }
    }

    fun pullFromSheets() {
        if (syncing) return
        viewModelScope.launch {
            syncing = true
            message = SheetsSync.pull(db, dao, settings.value, lastPullServerMs) { lastPullServerMs = it }
            syncing = false
        }
    }

    fun syncAll() {
        if (syncing) return
        viewModelScope.launch {
            syncing = true
            manualRefreshing = true
            try {
                // При ручном обновлении делаем полный pull (sinceMs = 0), чтобы 100% подтянуть всё из таблицы
                message = SheetsSync.syncBoth(db, dao, settings.value, 0L) { lastPullServerMs = it }
            } finally {
                syncing = false
                manualRefreshing = false
            }
        }
    }

    /** Принудительная полная перевыгрузка всех локальных операций в Google Таблицу (без дублей по uid). */
    fun forcePushAllToSheets() {
        if (syncing) return
        viewModelScope.launch {
            syncing = true
            try {
                dao.markAllUnsynced()
                message = SheetsSync.syncBoth(db, dao, settings.value, 0L) { lastPullServerMs = it }
            } finally {
                syncing = false
            }
        }
    }

    private var lastForegroundSyncMs = 0L
    private var lastPullServerMs = 0L

    /** Тихая синхронизация при открытии приложения: обновляет текущую дату, подтягивает операции и отправляет локальные. */
    fun syncOnForeground() {
        val currentDate = LocalDate.now()
        if (_today.value != currentDate) {
            val prevYm = YearMonth.from(_today.value)
            val newYm = YearMonth.from(currentDate)
            _today.value = currentDate
            if (newYm != prevYm) {
                if (month == prevYm) month = newYm
                viewModelScope.launch(Dispatchers.IO) { ensureInterest() }
            }
        }
        val st = settings.value
        if (syncing || st.apiUrl.isBlank() || st.token.isBlank()) return
        val now = System.currentTimeMillis()
        // Пауза 45 сек между автосинхронизациями при возврате в приложение (бережет радиомодуль и АКБ)
        if (now - lastForegroundSyncMs < 45_000L) return
        lastForegroundSyncMs = now
        viewModelScope.launch {
            syncing = true
            try {
                SheetsSync.syncBoth(db, dao, st, lastPullServerMs) { lastPullServerMs = it }
            } finally {
                syncing = false
            }
        }
    }

    /** Тихая синхронизация при сворачивании: не будит радиомодуль впустую, если нет неотправленных операций. */
    fun syncOnBackground() {
        val st = settings.value
        if (syncing || st.apiUrl.isBlank() || st.token.isBlank()) return
        if (unsyncedCount.value == 0) return
        viewModelScope.launch {
            syncing = true
            try {
                SheetsSync.syncBoth(db, dao, st, lastPullServerMs) { lastPullServerMs = it }
            } finally {
                syncing = false
            }
        }
    }

    fun testConnection() {
        if (syncing) return
        viewModelScope.launch {
            syncing = true
            message = SheetsSync.test(settings.value)
            syncing = false
        }
    }

    // ---------- экспорт CSV
    fun exportCsv(uri: Uri) {
        viewModelScope.launch {
            message = withContext(Dispatchers.IO) {
                try {
                    val ops = dao.operationsOnce()
                    val text = BackupManager.buildCsv(ops)
                    val stream = getApplication<Application>().contentResolver.openOutputStream(uri)
                        ?: return@withContext "Не удалось открыть файл для записи."
                    stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                    "Файл сохранён (${ops.size} операций)."
                } catch (e: Exception) {
                    "Не удалось сохранить файл: ${e.localizedMessage ?: "ошибка"}"
                }
            }
        }
    }

    // ---------- резервная копия (JSON)
    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            message = withContext(Dispatchers.IO) {
                try {
                    val text = BackupManager.buildBackup(db, dao, settings.value)
                    val stream = getApplication<Application>().contentResolver.openOutputStream(uri)
                        ?: return@withContext "Не удалось открыть файл для записи."
                    stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                    "Резервная копия сохранена."
                } catch (e: Exception) {
                    "Не удалось сохранить копию: ${e.localizedMessage ?: "ошибка"}"
                }
            }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            message = withContext(Dispatchers.IO) {
                try {
                    val text = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.use { it.readBytes().toString(Charsets.UTF_8) }
                        ?: return@withContext "Не удалось открыть файл."
                    BackupManager.restoreBackup(text, db, dao, store)
                } catch (e: Exception) {
                    "Не удалось прочитать копию: ${e.localizedMessage ?: "неверный файл"}"
                }
            }
        }
    }

    // ---------- красивый отчёт в Google Таблицу
    fun exportReport(ym: YearMonth) {
        if (exportState == 1) return
        val st = settings.value
        if (st.apiUrl.isBlank() || st.token.isBlank()) {
            exportState = 3
            exportMessage = "Сначала подключите таблицу: Ещё → Google Таблица."
            return
        }
        exportState = 1
        exportUrl = ""
        viewModelScope.launch {
            val payload = withContext(Dispatchers.IO) {
                BackupManager.buildReportJson(ym, st, dao, deposits.value, interest.value)
            }
            val result = SheetsSync.exportReport(st, payload)
            exportUrl = result.url
            exportMessage = result.message
            exportState = if (result.url.isNotEmpty()) 2 else 3
        }
    }

    fun closeExport() { exportState = 0 }

    fun clearMessage() { message = "" }

    private fun defaultCategories(): List<Category> {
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
}
