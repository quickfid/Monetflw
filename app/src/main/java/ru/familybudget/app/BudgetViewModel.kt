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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.familybudget.app.data.Account
import ru.familybudget.app.data.AppSettings
import ru.familybudget.app.data.AppUpdater
import ru.familybudget.app.data.BudgetDb
import ru.familybudget.app.data.UpdateInfo
import ru.familybudget.app.data.Category
import ru.familybudget.app.data.Deposit
import ru.familybudget.app.data.InterestEntry
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.PlanItem
import ru.familybudget.app.logic.Deposits
import ru.familybudget.app.logic.Plans
import ru.familybudget.app.logic.Stats
import ru.familybudget.app.data.Operation
import ru.familybudget.app.data.SettingsStore
import ru.familybudget.app.data.SheetsSync
import ru.familybudget.app.logic.Fmt
import org.json.JSONArray
import org.json.JSONObject
import androidx.room.withTransaction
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

    init {
        viewModelScope.launch {
            val existing = dao.categoriesOnce().map { it.name.lowercase() }.toSet()
            listOf("Маркетплейсы", "Траты на ребёнка", "Сплит и рассрочки", "Кофейни и пекарни").forEach { name ->
                if (name.lowercase() !in existing) {
                    dao.insertCategory(Category(name = name, isIncome = false))
                }
            }
            // Убираем дубли категорий: «Коммуналка» → «Коммунальные платежи», «Развлечения и досуг» → «Развлечения»
            val dupPairs = listOf(
                "Коммуналка" to "Коммунальные платежи",
                "Развлечения и досуг" to "Развлечения",
                "Транспорт и бензин" to "Транспорт"
            )
            val catsNow = dao.categoriesOnce()
            val mandNow = dao.mandatoryOnce()
            dupPairs.forEach { (oldName, newName) ->
                if (catsNow.none { it.name.equals(newName, ignoreCase = true) }) {
                    dao.insertCategory(Category(name = newName, isIncome = false))
                }
                dao.renameCategoryInOperations(oldName, newName)
                dao.renameCategoryInMandatory(oldName, newName)
                dao.deletePlanCategory(oldName)
                catsNow.filter { it.name.equals(oldName, ignoreCase = true) }
                    .forEach { dao.deleteCategory(it) }
                mandNow.filter { it.name.equals(oldName, ignoreCase = true) }
                    .forEach { dao.deleteMandatory(it) }
            }
        }
    }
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
            if (dao.accountCount() == 0) {
                dao.insertAccount(Account(name = "Карта"))
                dao.insertAccount(Account(name = "Наличные"))
            }
            if (dao.categoryCount() == 0) dao.insertCategories(defaultCategories())
            // Для тех, кто обновился: гарантируем наличие ключевых категорий.
            val existing = dao.categoriesOnce().filter { !it.isIncome }.map { it.name }
            listOf(
                "Аренда квартиры", "Транспорт и бензин", "Связь и интернет",
                "Стрижка, маникюр", "Продукты", "Развлечения", "Коммунальные платежи",
                "Кафе и рестораны", "Подписки", "Подарки", "Спорт", "Кредит", "Прочие расходы"
            ).forEach { n ->
                if (n !in existing) dao.insertCategory(Category(name = n, isIncome = false))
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
            // Если это связанный Сплит/рассрочка — вычитаем (или возвращаем) платёж из суммы долга
            if (inserted || removed) {
                store.update { s ->
                    val hasMatch = s.installments.any { it.title.equals(m.name.trim(), ignoreCase = true) }
                    if (!hasMatch) s
                    else s.copy(installments = s.installments.map { inst ->
                        if (inst.title.equals(m.name.trim(), ignoreCase = true)) {
                            val currentRem = (inst.totalDebtCents - inst.paidCents).coerceAtLeast(0L)
                            val nextDebt = if (inserted) (currentRem - m.amountCents).coerceAtLeast(0L)
                                           else currentRem + m.amountCents
                            inst.copy(totalDebtCents = nextDebt, paidCents = 0L)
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

    fun payInstallment(id: Long, amountCents: Long) {
        if (amountCents <= 0L) return
        val target = settings.value.installments.firstOrNull { it.id == id } ?: return
        store.update { s ->
            val list = s.installments.map {
                if (it.id == id) {
                    val rem = (it.totalDebtCents - it.paidCents).coerceAtLeast(0L)
                    it.copy(totalDebtCents = (rem - amountCents).coerceAtLeast(0L), paidCents = 0L)
                } else it
            }
            s.copy(installments = list)
        }
        quickAddExpense(amountCents, "Сплит и рассрочки")
        message = "Платёж по «${target.title}» записан (+10 XP) 💳"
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

    /** Быстрая запись расхода за 2 секунды из нижней шторки. */
    fun quickAddExpense(amountCents: Long, category: String) {
        if (amountCents <= 0L) return
        val cat = category.trim().ifBlank { "Продукты" }
        val person = settings.value.persons.firstOrNull().orEmpty()
        val account = accounts.value.firstOrNull()?.name.orEmpty()
        saveOperation(
            Operation(
                date = LocalDate.now().toEpochDay(),
                amountCents = amountCents,
                type = OpType.EXPENSE,
                category = cat,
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
                    fixedPromptYm = "",
                    goals = emptyList(),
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

    /** Тихая синхронизация при открытии приложения: подтягивает операции из Telegram/ВК/таблицы и отправляет локальные. */
    fun syncOnForeground() {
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
                    val text = buildCsv(ops)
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

    private fun buildCsv(ops: List<Operation>): String {
        fun q(s: String): String =
            if (s.contains(';') || s.contains('"') || s.contains('\n')) "\"" + s.replace("\"", "\"\"") + "\"" else s

        val sb = StringBuilder("\uFEFF")
        sb.append("Дата;Сумма;Тип;Категория;Комментарий;Кто;Счёт;На счёт\n")
        for (o in ops.sortedBy { it.date }) {
            val cells = listOf(
                LocalDate.ofEpochDay(o.date).toString(), Fmt.plain(o.amountCents), o.type,
                o.category, o.comment, o.person, o.account, o.destAccount
            )
            sb.append(cells.joinToString(";") { q(it) }).append('\n')
        }
        return sb.toString()
    }

    // ---------- резервная копия (JSON)
    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            message = withContext(Dispatchers.IO) {
                try {
                    val text = buildBackup()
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
                    restoreBackup(text)
                } catch (e: Exception) {
                    "Не удалось прочитать копию: ${e.localizedMessage ?: "неверный файл"}"
                }
            }
        }
    }

    private suspend fun buildBackup(): String {
        val st = settings.value
        val (accsList, catsList, mandList, plansList, depsList, intsList, opsList) = db.withTransaction {
            BackupSnapshot(
                dao.accountsOnce(), dao.categoriesOnce(), dao.mandatoryOnce(),
                dao.plansOnce(), dao.depositsOnce(), dao.interestOnce(), dao.operationsOnce()
            )
        }
        val root = JSONObject()
        root.put("app", "family-budget")
        root.put("version", 2)
        root.put("currency", st.currency)
        root.put("persons", JSONArray(st.persons))
        root.put("userName", st.userName)
        root.put("monthlyIncome", st.monthlyIncome)
        root.put("monthlyBudget", st.monthlyBudget)
        val accs = JSONArray()
        accsList.forEach { accs.put(JSONObject().put("name", it.name).put("initial", it.initialCents)) }
        root.put("accounts", accs)
        val cats = JSONArray()
        catsList.forEach {
            cats.put(JSONObject().put("name", it.name).put("income", it.isIncome).put("limit", it.limitCents))
        }
        root.put("categories", cats)
        val mand = JSONArray()
        mandList.forEach {
            mand.put(
                JSONObject().put("id", it.id).put("name", it.name).put("day", it.day)
                    .put("endDay", it.endDay)
                    .put("amount", it.amountCents).put("category", it.category)
            )
        }
        root.put("mandatory", mand)
        val planArr = JSONArray()
        plansList.forEach {
            planArr.put(JSONObject().put("ym", it.ym).put("category", it.category).put("amount", it.amountCents))
        }
        root.put("plans", planArr)
        val depArr = JSONArray()
        depsList.forEach {
            depArr.put(
                JSONObject().put("id", it.id).put("name", it.name).put("kind", it.kind)
                    .put("principal", it.principalCents).put("baseline", it.baselineYm)
                    .put("rate", it.ratePercent).put("period", it.ratePeriod).put("compound", it.compound)
            )
        }
        root.put("deposits", depArr)
        val intArr = JSONArray()
        intsList.forEach {
            intArr.put(
                JSONObject().put("deposit", it.depositId).put("ym", it.ym)
                    .put("amount", it.amountCents).put("manual", it.manual)
            )
        }
        root.put("interest", intArr)
        val opsArr = JSONArray()
        opsList.sortedBy { it.date }.forEach { o ->
            val j = JSONObject()
                .put("uid", o.uid).put("date", o.date).put("amount", o.amountCents).put("type", o.type)
                .put("category", o.category).put("comment", o.comment).put("person", o.person)
                .put("account", o.account).put("dest", o.destAccount).put("synced", o.synced)
            if (o.mandatoryId != null) j.put("mandatoryId", o.mandatoryId)
            opsArr.put(j)
        }
        root.put("operations", opsArr)
        return root.toString()
    }

    private data class BackupSnapshot(
        val accounts: List<Account>,
        val categories: List<Category>,
        val mandatory: List<Mandatory>,
        val plans: List<PlanItem>,
        val deposits: List<Deposit>,
        val interest: List<InterestEntry>,
        val operations: List<Operation>
    )

    private suspend fun restoreBackup(text: String): String {
        val root = JSONObject(text)
        if (root.optString("app") != "family-budget") return "Это не резервная копия «Семейного бюджета»."
        val accs = root.getJSONArray("accounts")
        val cats = root.getJSONArray("categories")
        val mand = root.getJSONArray("mandatory")
        val opsArr = root.getJSONArray("operations")
        var restored = 0
        db.withTransaction {
            dao.clearOperations()
            dao.clearMandatory()
            dao.clearCategories()
            dao.clearAccounts()
            dao.clearAllPlans()
            dao.clearDeposits()
            dao.clearAllInterest()
            val depJson = root.optJSONArray("deposits")
            val interestJson = root.optJSONArray("interest")
            if (depJson != null) {
                val idMap2 = HashMap<Long, Long>()
                for (i in 0 until depJson.length()) {
                    val o = depJson.getJSONObject(i)
                    val newId = dao.insertDeposit(
                        Deposit(
                            name = o.getString("name"), kind = o.optString("kind", "Вклад"),
                            principalCents = o.optLong("principal"), baselineYm = o.getString("baseline"),
                            ratePercent = o.optDouble("rate", 0.0), ratePeriod = o.optInt("period", 0),
                            compound = o.optBoolean("compound", true)
                        )
                    )
                    idMap2[o.optLong("id")] = newId
                }
                if (interestJson != null) {
                    val entries = ArrayList<InterestEntry>()
                    for (i in 0 until interestJson.length()) {
                        val o = interestJson.getJSONObject(i)
                        val newDep = idMap2[o.optLong("deposit")] ?: continue
                        entries.add(
                            InterestEntry(depositId = newDep, ym = o.getString("ym"), amountCents = o.optLong("amount"), manual = o.optBoolean("manual"))
                        )
                    }
                    if (entries.isNotEmpty()) dao.insertInterest(entries)
                }
            }
            val planJson = root.optJSONArray("plans")
            if (planJson != null) {
                val list = ArrayList<PlanItem>()
                for (i in 0 until planJson.length()) {
                    val o = planJson.getJSONObject(i)
                    list.add(PlanItem(ym = o.getString("ym"), category = o.getString("category"), amountCents = o.optLong("amount")))
                }
                if (list.isNotEmpty()) dao.insertPlans(list)
            }
            for (i in 0 until accs.length()) {
                val o = accs.getJSONObject(i)
                dao.insertAccount(Account(name = o.getString("name"), initialCents = o.optLong("initial")))
            }
            for (i in 0 until cats.length()) {
                val o = cats.getJSONObject(i)
                dao.insertCategory(
                    Category(name = o.getString("name"), isIncome = o.optBoolean("income"), limitCents = o.optLong("limit"))
                )
            }
            val idMap = HashMap<Long, Long>()
            for (i in 0 until mand.length()) {
                val o = mand.getJSONObject(i)
                val newId = dao.insertMandatory(
                    Mandatory(
                        name = o.getString("name"), day = o.optInt("day", 1),
                        endDay = o.optInt("endDay", 0),
                        amountCents = o.optLong("amount"), category = o.optString("category")
                    )
                )
                idMap[o.optLong("id")] = newId
            }
            for (i in 0 until opsArr.length()) {
                val o = opsArr.getJSONObject(i)
                val oldMandatory = if (o.has("mandatoryId")) o.optLong("mandatoryId") else null
                dao.insertOperation(
                    Operation(
                        uid = o.optString("uid").ifBlank { java.util.UUID.randomUUID().toString() },
                        date = o.getLong("date"),
                        amountCents = o.getLong("amount"),
                        type = o.getString("type"),
                        category = o.optString("category"),
                        comment = o.optString("comment"),
                        person = o.optString("person"),
                        account = o.optString("account"),
                        destAccount = o.optString("dest"),
                        mandatoryId = if (oldMandatory != null) idMap[oldMandatory] else null,
                        synced = o.optBoolean("synced")
                    )
                )
                restored++
            }
        }
        val persons = root.optJSONArray("persons")
        val list = ArrayList<String>()
        if (persons != null) {
            for (i in 0 until persons.length()) {
                val n = persons.optString(i).trim()
                if (n.isNotEmpty()) list.add(n)
            }
        }
        val currency = root.optString("currency", "₽")
        store.update { st ->
            st.copy(
                persons = if (list.isEmpty()) st.persons else list,
                currency = currency.ifBlank { "₽" },
                userName = root.optString("userName", st.userName),
                monthlyIncome = root.optLong("monthlyIncome", st.monthlyIncome),
                monthlyBudget = root.optLong("monthlyBudget", st.monthlyBudget),
                onboarded = true
            )
        }
        return "Восстановлено операций: $restored."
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
            val payload = withContext(Dispatchers.IO) { buildReportJson(ym, st) }
            val result = SheetsSync.exportReport(st, payload)
            exportUrl = result.url
            exportMessage = result.message
            exportState = if (result.url.isNotEmpty()) 2 else 3
        }
    }

    fun closeExport() { exportState = 0 }

    private suspend fun buildReportJson(ym: YearMonth, st: AppSettings): String {
        val today = LocalDate.now()
        val allOps = dao.operationsOnce()
        val md = Plans.monthData(
            allOps, dao.accountsOnce(), dao.mandatoryOnce(), dao.plansOnce(), dao.categoriesOnce(), st, ym, today
        )
        fun rub(c: Long): Double = c / 100.0
        val root = JSONObject()
        root.put("token", st.token)
        root.put("action", "exportReport")

        val meta = JSONObject()
        meta.put("name", st.userName)
        meta.put("currency", st.currency)
        meta.put("ym", ym.toString())
        meta.put("title", Fmt.monthTitle(ym))
        meta.put("generated", today.toString())
        meta.put("income", rub(md.summary.income))
        meta.put("expense", rub(md.summary.expense))
        meta.put("opening", rub(md.summary.opening))
        meta.put("closing", rub(md.summary.closing))
        meta.put("budget", rub(md.budget))
        meta.put("projected", rub(md.forecast.projectedExpense))
        meta.put("elapsed", md.forecast.elapsed)
        meta.put("days", md.forecast.daysInMonth)
        meta.put("verdict", md.forecast.verdict.name.lowercase())
        root.put("meta", meta)

        val names = (md.limits.keys + md.spentByCategory.keys).toList().sortedBy { Fmt.planRank(it) }
        val planArr = JSONArray()
        names.forEach { n ->
            planArr.put(
                JSONObject().put("category", n).put("label", Fmt.emoji(n) + " " + n)
                    .put("plan", rub(md.limits[n] ?: 0L)).put("fact", rub(md.spentByCategory[n] ?: 0L))
            )
        }
        root.put("plan", planArr)

        val daily = Stats.dailyExpenses(md.ops, ym)
        root.put("daily", JSONArray(daily.map { rub(it) }))

        val yearOps = Stats.opsInYear(allOps, ym.year)
        val exp = Stats.monthlyTotals(yearOps, OpType.EXPENSE)
        val inc = Stats.monthlyTotals(yearOps, OpType.INCOME)
        val months = JSONArray()
        for (i in 0 until 12) {
            months.put(JSONObject().put("name", Fmt.shortMonth(i + 1)).put("income", rub(inc[i])).put("expense", rub(exp[i])))
        }
        val top = JSONArray()
        Stats.categoryStats(yearOps, OpType.EXPENSE).take(15).forEach {
            top.put(JSONObject().put("label", Fmt.emoji(it.name) + " " + it.name).put("amount", rub(it.sum)))
        }
        root.put("year", JSONObject().put("year", ym.year).put("months", months).put("top", top))

        val depRows = JSONArray()
        deposits.value.forEach { d ->
            val info = Deposits.info(d, interest.value)
            depRows.put(
                JSONObject().put("label", "🐷 " + d.name).put("kind", d.kind).put("balance", rub(info.balance))
                    .put("rate", Deposits.rateText(d)).put("monthly", rub(info.expectedMonthly))
                    .put("received", rub(info.received))
            )
        }
        root.put("deposits", depRows)

        val opsArr = JSONArray()
        md.ops.sortedBy { it.date }.forEach { o ->
            opsArr.put(
                JSONObject().put("date", LocalDate.ofEpochDay(o.date).toString()).put("type", o.type)
                    .put("category", o.category).put("comment", o.comment).put("person", o.person)
                    .put("account", if (o.type == OpType.TRANSFER) o.account + " → " + o.destAccount else o.account)
                    .put("amount", rub(o.amountCents))
            )
        }
        root.put("operations", opsArr)
        return root.toString()
    }

    fun clearMessage() { message = "" }

    private fun defaultCategories(): List<Category> {
        fun exp(name: String) = Category(name = name, isIncome = false, limitCents = 0)
        return listOf(
            exp("Аренда квартиры"), exp("Транспорт и бензин"), exp("Связь и интернет"),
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
