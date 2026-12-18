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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.familybudget.app.data.Account
import ru.familybudget.app.data.AppSettings
import ru.familybudget.app.data.BudgetDb
import ru.familybudget.app.data.Category
import ru.familybudget.app.data.Deposit
import ru.familybudget.app.data.InstallmentItem
import ru.familybudget.app.data.InterestEntry
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.Operation
import ru.familybudget.app.data.PlanItem
import ru.familybudget.app.data.SavingsGoal
import ru.familybudget.app.data.UpdateInfo
import ru.familybudget.app.logic.BudgetControl
import ru.familybudget.app.logic.BudgetSnapshot
import ru.familybudget.app.logic.DepositInfo
import ru.familybudget.app.logic.Deposits
import ru.familybudget.app.logic.Game
import ru.familybudget.app.logic.GameState
import ru.familybudget.app.logic.MonthData
import ru.familybudget.app.logic.PaceComparison
import ru.familybudget.app.logic.Plans
import java.time.LocalDate
import java.time.YearMonth

/** Единый снимок экрана месяца, вычисляемый на фоновом потоке Dispatchers.Default. */
@androidx.compose.runtime.Immutable
data class MonthUiState(
    val md: MonthData,
    val snap: BudgetSnapshot,
    val activeMandatory: List<Mandatory>,
    val depositInfos: List<DepositInfo>,
    val savings: Long,
    val expectedInterest: Long,
    val paceComparison: PaceComparison?
)

/**
 * Ядро состояния приложения.
 * Специализированная бизнес-логика вынесена в модульные extension-файлы:
 * - [BudgetViewModelPlanning.kt] — онбординг, план месяца, зарплата и премия
 * - [BudgetViewModelSavings.kt] — вклады, переводы по вкладам, проценты, подушка
 * - [BudgetViewModelSettings.kt] — обязательные платежи, справочники, настройки и уведомления
 * - [BudgetViewModelInstallments.kt] — рассрочки, цели, бейджи, быстрый расход
 * - [BudgetViewModelSync.kt] — Google Таблицы, экспорт/бэкап, обновления
 */
class BudgetViewModel(app: Application) : AndroidViewModel(app) {
    internal val db = BudgetDb.get(app)
    internal val dao = db.dao()
    internal val store = FamilyBudgetApp.settingsStore(app)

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

    internal val _today = MutableStateFlow(LocalDate.now())
    /** Актуальная дата: обновляется при возврате приложения на передний план (переживает смену суток и месяца). */
    val today: StateFlow<LocalDate> = _today

    internal val _month = MutableStateFlow(YearMonth.now())

    private data class MonthDbBundle(
        val ops: List<Operation>,
        val accounts: List<Account>,
        val mandatory: List<Mandatory>,
        val plans: List<PlanItem>,
        val categories: List<Category>
    )

    private data class MonthAuxBundle(
        val deposits: List<Deposit>,
        val interest: List<InterestEntry>,
        val settings: AppSettings,
        val ym: YearMonth,
        val today: LocalDate
    )

    private fun buildMonthUiState(dbB: MonthDbBundle, aux: MonthAuxBundle): MonthUiState {
        val activeMand = dbB.mandatory.filter { aux.settings.isMandatoryActive(it.name, aux.ym) }
        val md = Plans.monthData(
            ops = dbB.ops,
            accounts = dbB.accounts,
            mandatory = activeMand,
            plans = dbB.plans,
            categories = dbB.categories,
            settings = aux.settings,
            ym = aux.ym,
            today = aux.today,
            interest = aux.interest
        )
        val snap = BudgetControl.compute(md, aux.settings, aux.today)
        val depInfos = aux.deposits.map { Deposits.info(it, aux.interest) }
        val savings = depInfos.sumOf { it.balance }
        val expectedInterest = depInfos.sumOf { it.expectedMonthly }
        val paceComparison = BudgetControl.compareWithPreviousMonth(
            allOps = dbB.ops,
            ym = aux.ym,
            today = aux.today,
            mandatory = dbB.mandatory,
            settings = aux.settings,
            freeOnly = true
        )
        return MonthUiState(md, snap, activeMand, depInfos, savings, expectedInterest, paceComparison)
    }

    /** Единый расчёт месяца, бюджета, вкладов и сравнения с прошлым месяцем на Dispatchers.Default. */
    val monthState: StateFlow<MonthUiState> = combine(
        combine(operations, accounts, mandatory, plans, categories, ::MonthDbBundle),
        combine(deposits, interest, settings, _month, _today, ::MonthAuxBundle),
        ::buildMonthUiState
    ).flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        shared,
        buildMonthUiState(
            MonthDbBundle(emptyList(), emptyList(), emptyList(), emptyList(), emptyList()),
            MonthAuxBundle(emptyList(), emptyList(), store.flow.value, YearMonth.now(), LocalDate.now())
        )
    )

    /** Динамические топ-5 частых категорий расходов за последние 60 дней (считаются на фоне). */
    val topQuickCategories: StateFlow<List<String>> = combine(operations, _today) { ops, date ->
        BudgetControl.topFrequentExpenseCategories(ops, date)
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        shared,
        BudgetControl.DEFAULT_QUICK_CATEGORIES
    )

    /** Единое состояние геймификации (считается на Dispatchers.Default, а не повторно на UI-потоке). */
    val gameState: StateFlow<GameState> = combine(operations, plans, mandatory, _today, settings) { ops, pl, mand, date, st ->
        Game.compute(ops, pl, mand, date, st.noSpendDays)
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        shared,
        Game.compute(emptyList(), emptyList(), emptyList(), LocalDate.now())
    )

    /** Количество всех неотправленных операций, включая мягко удалённые (tombstones). */
    val unsyncedCount: StateFlow<Int> =
        dao.unsyncedCount().stateIn(viewModelScope, shared, 0)

    var selectedTab by mutableIntStateOf(0)
        private set
    /** Активный фильтр по категории для быстрого перехода (drill-down) в раздел «Траты». */
    var operationsCategoryFilter by mutableStateOf<String?>(null)
        internal set

    var month by mutableStateOf(YearMonth.now())
        internal set
    var year by mutableIntStateOf(LocalDate.now().year)
        internal set
    var editing by mutableStateOf<Operation?>(null)
        internal set
    var syncing by mutableStateOf(false)
        internal set
    var manualRefreshing by mutableStateOf(false)
        internal set
    var message by mutableStateOf("")
        internal set
    var updateInfo by mutableStateOf<UpdateInfo?>(null)
        internal set
    var updateProgress by mutableStateOf<Int?>(null)
        internal set
    var checkingUpdate by mutableStateOf(false)
        internal set
    /** Месяц, для которого сейчас открыт редактор плана (null — закрыт). */
    var planEditing by mutableStateOf<YearMonth?>(null)
        internal set
    /** Месяц, для которого сейчас открыт мастер настройки месяца (доход, премия, план). */
    var monthSetupYm by mutableStateOf<YearMonth?>(null)
        internal set
    /** Последняя удалённая операция для кнопки «Отменить» в Snackbar. */
    var lastDeletedOp by mutableStateOf<Operation?>(null)
        internal set
    fun clearLastDeletedOp() { lastDeletedOp = null }
    /** Выгрузка красивого отчёта в Google Таблицу: 0 — нет, 1 — идёт, 2 — готово, 3 — ошибка. */
    var exportState by mutableIntStateOf(0)
        internal set
    var exportUrl by mutableStateOf("")
        internal set
    var exportMessage by mutableStateOf("")
        internal set

    internal var lastForegroundSyncMs = 0L
    internal var lastPullServerMs = store.flow.value.lastPullServerMs
    internal val payingInstallmentIds = mutableSetOf<Long>()

    internal fun recordPullServerMs(ms: Long) {
        val safe = ms.coerceAtLeast(0L)
        lastPullServerMs = safe
        if (store.flow.value.lastPullServerMs != safe) {
            store.update { it.copy(lastPullServerMs = safe) }
        }
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            db.withTransaction {
                if (dao.accountCount() == 0) {
                    dao.insertAccount(Account(name = "Карта"))
                    dao.insertAccount(Account(name = "Наличные"))
                }
                if (dao.categoryCount() == 0) {
                    dao.insertCategories(defaultBudgetCategories())
                }

                // Однократная миграция и дозаполнение новых системных категорий (удалённые вручную больше не воскрешаются)
                if (!store.isOneTimeDone("categories_v2")) {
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

                    val dupPairs = listOf(
                        "Коммуналка" to "Коммунальные платежи",
                        "Развлечения и досуг" to "Развлечения",
                        "Транспорт и бензин" to "Транспорт"
                    )
                    val catsNow = dao.categoriesOnce()
                    val now = System.currentTimeMillis()
                    dupPairs.forEach { (oldName, newName) ->
                        val hasOldCat = catsNow.any { it.name.equals(oldName, ignoreCase = true) }
                        if (catsNow.none { it.name.equals(newName, ignoreCase = true) }) {
                            dao.insertCategory(Category(name = newName, isIncome = false))
                        }
                        dao.renameCategoryInOperations(oldName, newName, now)
                        dao.renameCategoryInMandatory(oldName, newName)
                        dao.deleteConflictingPlans(oldName, newName)
                        dao.renameCategoryInPlans(oldName, newName)
                        if (hasOldCat) {
                            catsNow.filter { it.name.equals(oldName, ignoreCase = true) }
                                .forEach { dao.deleteCategory(it) }
                        }
                    }
                    store.markOneTimeDone("categories_v2")
                }
            }
            ensureInterest()
            doSyncInstallmentsToMandatory()
        }
    }

    // ---------- навигация по периодам и вкладкам
    fun shiftMonth(delta: Int) {
        val next = month.plusMonths(delta.toLong())
        month = next
        _month.value = next
    }
    fun shiftYear(delta: Int) { year += delta }
    fun selectTab(index: Int) { selectedTab = index.coerceIn(0, 4) }
    fun openCategoryOperations(category: String) {
        val clean = category.trim()
        operationsCategoryFilter = clean.ifBlank { null }
        selectedTab = 2
    }
    fun clearOperationsCategoryFilter() { operationsCategoryFilter = null }

    // ---------- редактор и CRUD операций
    fun startNew(type: String = OpType.EXPENSE) {
        val firstAccount = accounts.value.firstOrNull()?.name.orEmpty()
        editing = Operation(
            date = _today.value.toEpochDay(),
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
        if (op.amountCents <= 0L) return
        val accTrim = op.account.trim()
        val destTrim = op.destAccount.trim()
        if (op.type == OpType.TRANSFER && (accTrim.isEmpty() || destTrim.isEmpty() || accTrim.equals(destTrim, ignoreCase = true))) {
            return
        }
        viewModelScope.launch {
            val catName = op.category.trim()
            val now = System.currentTimeMillis()
            val clean = op.copy(
                category = catName,
                account = accTrim,
                destAccount = if (op.type == OpType.TRANSFER) destTrim else "",
                comment = op.comment.trim(),
                person = op.person.trim().ifBlank { settings.value.persons.firstOrNull().orEmpty() },
                synced = false,
                deleted = false,
                createdAt = if (op.id == 0L) now else op.createdAt,
                updatedAt = now
            )
            var previous: Operation? = null
            var saved = false
            db.withTransaction {
                if (clean.type != OpType.TRANSFER && catName.isNotEmpty()) {
                    val isInc = clean.type == OpType.INCOME
                    val exists = dao.categoriesOnce().any { it.isIncome == isInc && it.name.equals(catName, ignoreCase = true) }
                    if (!exists) dao.insertCategory(Category(name = catName, isIncome = isInc))
                }
                if (clean.id == 0L) {
                    // Защита от двойного нажатия кнопки «Сохранить» для одной и той же операции
                    if (dao.operationByUid(clean.uid) == null) {
                        dao.insertOperation(clean)
                        saved = true
                    }
                } else {
                    previous = dao.operationById(clean.id)
                    dao.updateOperation(clean)
                    saved = true
                }
            }
            if (saved && previous != null && !previous!!.deleted) {
                val prev = previous!!
                val linkedChanged = prev.type != clean.type ||
                    prev.amountCents != clean.amountCents ||
                    prev.account != clean.account ||
                    prev.destAccount != clean.destAccount ||
                    prev.category != clean.category ||
                    prev.comment != clean.comment ||
                    prev.date != clean.date ||
                    prev.mandatoryId != clean.mandatoryId
                if (linkedChanged) {
                    syncLinkedStateForOperation(prev, removed = true)
                    syncLinkedStateForOperation(clean, removed = false)
                }
            }
            editing = null
            if (saved && settings.value.autoSync) sync()
        }
    }

    fun deleteOperation(op: Operation) {
        viewModelScope.launch {
            val affected = dao.softDeleteOperationIfActive(op.id, System.currentTimeMillis())
            if (affected > 0) {
                syncLinkedStateForOperation(op, removed = true)
                lastDeletedOp = op
            }
            editing = null
            if (affected > 0) syncOnBackground()
        }
    }

    /** Восстанавливает мягко удалённую операцию с сохранением её исходного id, uid и mandatoryId. */
    fun restoreOperation(op: Operation) {
        viewModelScope.launch {
            val affected = dao.restoreOperationIfDeleted(op.id, System.currentTimeMillis())
            if (affected > 0) {
                syncLinkedStateForOperation(op, removed = false)
                if (settings.value.autoSync) sync()
            }
        }
    }

    /** Синхронизирует связанные рассрочки, вклады и подушку безопасности при удалении, правке или восстановлении операции. */
    internal suspend fun syncLinkedStateForOperation(op: Operation, removed: Boolean) {
        if (op.type == OpType.TRANSFER) {
            val destTrim = op.destAccount.trim()
            val srcTrim = op.account.trim()
            if (destTrim.equals("Подушка безопасности", ignoreCase = true) ||
                srcTrim.equals("Подушка безопасности", ignoreCase = true)
            ) {
                store.update { s ->
                    var next = s.cushionCents
                    if (destTrim.equals("Подушка безопасности", ignoreCase = true)) {
                        next = if (removed) next - op.amountCents else next + op.amountCents
                    }
                    if (srcTrim.equals("Подушка безопасности", ignoreCase = true)) {
                        next = if (removed) next + op.amountCents else next - op.amountCents
                    }
                    s.copy(cushionCents = next.coerceAtLeast(0L))
                }
            }
            if (op.category.equals("Вклады и накопления", ignoreCase = true)) {
                db.withTransaction {
                    val allDeps = dao.depositsOnce()
                    val destDep = allDeps.firstOrNull { it.name.trim().equals(destTrim, ignoreCase = true) }
                    val srcDep = allDeps.firstOrNull { it.name.trim().equals(srcTrim, ignoreCase = true) }
                    if (destDep != null) {
                        val nextPrincipal = if (removed) (destDep.principalCents - op.amountCents).coerceAtLeast(0L)
                        else destDep.principalCents + op.amountCents
                        dao.updateDeposit(destDep.copy(principalCents = nextPrincipal))
                    }
                    if (srcDep != null && srcDep.id != destDep?.id) {
                        val nextPrincipal = if (removed) srcDep.principalCents + op.amountCents
                        else (srcDep.principalCents - op.amountCents).coerceAtLeast(0L)
                        dao.updateDeposit(srcDep.copy(principalCents = nextPrincipal))
                    }
                }
            }
            return
        }
        if (op.type != OpType.EXPENSE) return
        val mandList = dao.mandatoryOnce()
        val mandName = op.mandatoryId?.let { id -> mandList.firstOrNull { it.id == id }?.name?.trim() }
        val opYm = YearMonth.from(LocalDate.ofEpochDay(op.date))
        val opYmStr = opYm.toString()
        val commentTrim = op.comment.trim()
        val isSplitCat = op.category.equals("Сплит и рассрочки", ignoreCase = true)
        val start = opYm.atDay(1).toEpochDay()
        val end = opYm.atEndOfMonth().toEpochDay()
        val remainingMonthExpenses = if (removed) {
            dao.operationsOnce().filter { it.id != op.id && it.type == OpType.EXPENSE && it.date in start..end }
        } else emptyList()

        store.update { s ->
            var changed = false
            val updated = s.installments.map { inst ->
                val titleTrim = inst.title.trim()
                val matches = (mandName != null && titleTrim.equals(mandName, ignoreCase = true)) ||
                    (isSplitCat && commentTrim.equals(titleTrim, ignoreCase = true))
                if (!matches) inst else {
                    changed = true
                    if (removed) {
                        val linkedMandId = mandList.firstOrNull { it.name.trim().equals(titleTrim, ignoreCase = true) }?.id
                        val stillPaidInMonth = remainingMonthExpenses.any { other ->
                            (linkedMandId != null && other.mandatoryId == linkedMandId) ||
                                (other.category.equals("Сплит и рассрочки", ignoreCase = true) &&
                                    other.comment.trim().equals(titleTrim, ignoreCase = true))
                        }
                        inst.copy(
                            paidCents = (inst.paidCents - op.amountCents).coerceAtLeast(0L),
                            paidMonths = if (stillPaidInMonth) inst.paidMonths else inst.paidMonths - opYmStr
                        )
                    } else {
                        val rawPaid = inst.paidCents + op.amountCents
                        val cappedPaid = if (inst.totalDebtCents > 0L) rawPaid.coerceAtMost(inst.totalDebtCents) else rawPaid
                        inst.copy(
                            paidCents = cappedPaid,
                            paidMonths = inst.paidMonths + opYmStr
                        )
                    }
                }
            }
            if (changed) s.copy(installments = updated) else s
        }
    }

    // ---------- онбординг, план месяца, зарплата и премия (см. BudgetViewModelPlanning.kt)
    fun saveSalaryAndBonus(
        monthlyIncomeCents: Long,
        fixedAllowanceCents: Long,
        expectedBonusCents: Long,
        bonusBaseCents: Long,
        bonusPercent: Float,
        bonusDeductNdfl: Boolean
    ) = doSaveSalaryAndBonus(monthlyIncomeCents, fixedAllowanceCents, expectedBonusCents, bonusBaseCents, bonusPercent, bonusDeductNdfl)
    fun confirmExpectedBonus(customCents: Long? = null) = doConfirmExpectedBonus(customCents)
    fun completeOnboarding(d: OnboardingData) = doCompleteOnboarding(d)
    fun skipOnboarding() { store.update { it.copy(onboarded = true) } }
    fun saveProfile(name: String, incomeCents: Long, budgetCents: Long) = doSaveProfile(name, incomeCents, budgetCents)
    fun hideTips() { store.update { it.copy(hideTips = true) } }
    fun openPlan(ym: YearMonth) { planEditing = ym }
    fun closePlan() { planEditing = null }
    fun openMonthSetup(ym: YearMonth) { monthSetupYm = ym }
    fun closeMonthSetup() { monthSetupYm = null }
    fun dismissMonthSetup(ym: YearMonth) = doDismissMonthSetup(ym)
    fun completeMonthSetup(data: MonthSetupData) = doCompleteMonthSetup(data)
    fun savePlan(ym: YearMonth, items: Map<String, Long>, incomeCents: Long) = doSavePlan(ym, items, incomeCents)
    fun copyPlanFromPreviousMonth(ym: YearMonth) = doCopyPlanFromPreviousMonth(ym)
    fun saveFixed(ym: YearMonth, items: Map<String, Long>) = doSaveFixed(ym, items)
    fun dismissFixed(ym: YearMonth) { store.update { it.copy(fixedPromptYm = ym.toString()) } }
    fun submitMonthlyBonus(
        ym: YearMonth,
        bonusCents: Long,
        newSalaryCents: Long? = null,
        copyPrevPlan: Boolean = false
    ) = doSubmitMonthlyBonus(ym, bonusCents, newSalaryCents, copyPrevPlan)

    // ---------- вклады, проценты и подушка (см. BudgetViewModelSavings.kt)
    internal suspend fun ensureInterest() = doEnsureInterest()
    fun saveDeposit(d: Deposit, balanceCents: Long?) = doSaveDeposit(d, balanceCents)
    fun transferDeposit(
        d: Deposit,
        amountCents: Long,
        isTopUp: Boolean,
        accountName: String,
        linkAccount: Boolean = true
    ) = doTransferDeposit(d, amountCents, isTopUp, accountName, linkAccount)
    fun deleteDeposit(d: Deposit) = doDeleteDeposit(d)
    fun saveInterest(e: InterestEntry, amountCents: Long) = doSaveInterest(e, amountCents)
    fun recordDepositInterest(depositId: Long, ym: YearMonth, amountCents: Long) = doRecordDepositInterest(depositId, ym, amountCents)
    fun recalcInterest(d: Deposit) = doRecalcInterest(d)
    fun setExcludeInterestFromIncome(exclude: Boolean) { store.update { it.copy(excludeInterestFromIncome = exclude) } }
    fun setCushionCents(cents: Long) = doSetCushionCents(cents)

    // ---------- обязательные платежи, справочники и настройки (см. BudgetViewModelSettings.kt)
    fun toggleMandatory(m: Mandatory, ym: YearMonth, paid: Boolean) = doToggleMandatory(m, ym, paid)
    fun setMandatoryEndMonth(name: String, endYm: String) = doSetMandatoryEndMonth(name, endYm)
    fun saveCategory(c: Category, oldName: String?) = doSaveCategory(c, oldName)
    fun deleteCategory(c: Category) {
        viewModelScope.launch {
            db.withTransaction {
                dao.deleteCategory(c)
                dao.deletePlanCategory(c.name)
            }
            store.update { st ->
                if (c.name in st.categoryIcons) st.copy(categoryIcons = st.categoryIcons - c.name) else st
            }
        }
    }
    fun saveAccount(a: Account, oldName: String?) = doSaveAccount(a, oldName)
    fun deleteAccount(a: Account) { viewModelScope.launch { dao.deleteAccount(a) } }
    fun saveMandatory(m: Mandatory) {
        viewModelScope.launch { if (m.id == 0L) dao.insertMandatory(m) else dao.updateMandatory(m) }
    }
    fun deleteMandatory(m: Mandatory) { viewModelScope.launch { dao.deleteMandatory(m) } }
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
    fun setDailyReminder(enabled: Boolean) = doSetDailyReminder(enabled)
    fun setSavingsPercent(pct: Int) { store.update { it.copy(savingsPercent = pct) } }
    fun setSavingsStrategy(strategyId: String, customPercent: Int? = null, reserveInDaily: Boolean? = null) {
        store.update { s ->
            s.copy(
                savingsStrategyId = strategyId.ifBlank { "rule_50_30_20" },
                savingsPercent = customPercent?.coerceIn(5, 50) ?: s.savingsPercent,
                reserveSavingsInDaily = reserveInDaily ?: s.reserveSavingsInDaily
            )
        }
    }
    fun setHomeChartExpanded(expanded: Boolean) { store.update { it.copy(homeChartExpanded = expanded) } }
    fun setWallpaperBackground(enabled: Boolean) { store.update { it.copy(wallpaperBackground = enabled) } }
    fun toggleHideAmounts() { store.update { it.copy(hideAmounts = !it.hideAmounts) } }
    fun setGlassOpacity(alpha: Float) { store.update { it.copy(glassOpacity = alpha.coerceIn(0.20f, 0.85f)) } }
    fun setBlurRadius(radius: Int) { store.update { it.copy(blurRadius = radius.coerceIn(0, 120)) } }
    fun setAccentTheme(theme: String) { store.update { it.copy(accentTheme = theme) } }
    fun setUiStyle(style: String) { store.update { it.copy(uiStyle = style) } }
    fun setFixedSalary(salaryCents: Long) {
        store.update { it.copy(monthlyIncome = salaryCents.coerceAtLeast(0L)) }
        message = "Фиксированная зарплата обновлена"
    }
    fun updateNotifications(change: (AppSettings) -> AppSettings) = doUpdateNotifications(change)
    fun sendTestNotification() = doSendTestNotification()
    fun setBankAutoTrack(enabled: Boolean) = doSetBankAutoTrack(enabled)
    fun setHomeBillsExpanded(expanded: Boolean) { store.update { it.copy(homeBillsExpanded = expanded) } }
    fun setHomeQuestsExpanded(expanded: Boolean) { store.update { it.copy(homeQuestsExpanded = expanded) } }
    fun setIncomeDates(salary1Days: String, salary2Days: String, benefitsDay: String, bonusDay: String) =
        doSetIncomeDates(salary1Days, salary2Days, benefitsDay, bonusDay)

    // ---------- рассрочки, цели, подушка и быстрый расход (см. BudgetViewModelInstallments.kt)
    fun markBadgesSeen(titles: Set<String>) = doMarkBadgesSeen(titles)
    fun setMenuOrder(order: List<String>) = doSetMenuOrder(order)
    fun markNoSpendToday() = doMarkNoSpendToday()
    fun saveInstallment(item: InstallmentItem) = doSaveInstallment(item)
    fun deleteInstallment(id: Long) = doDeleteInstallment(id)
    fun payInstallment(id: Long, amountCents: Long, targetYm: YearMonth = month) = doPayInstallment(id, amountCents, targetYm)
    fun addToCushion(deltaCents: Long, deductFromAccount: Boolean = false) = doAddToCushion(deltaCents, deductFromAccount)
    fun quickAddExpense(amountCents: Long, category: String, accountName: String = "", comment: String = "") =
        doQuickAddExpense(amountCents, category, accountName, comment)
    fun setStrategy(id: String) = doSetStrategy(id)
    fun saveGoal(goal: SavingsGoal) = doSaveGoal(goal)
    fun deleteGoal(id: Long) = doDeleteGoal(id)
    fun setCategoryIcon(categoryName: String, iconKey: String) = doSetCategoryIcon(categoryName, iconKey)

    // ---------- синхронизация, бэкапы, отчёты и обновления (см. BudgetViewModelSync.kt)
    fun checkForUpdate(silent: Boolean = true) = doCheckForUpdate(silent)
    fun startAppUpdate() = doStartAppUpdate()
    fun dismissUpdate() = doDismissUpdate()
    fun resetAllData(alsoClearCloud: Boolean = false) = doResetAllData(alsoClearCloud)
    fun sync() = doSync()
    fun pullFromSheets() = doPullFromSheets()
    fun syncAll() = doSyncAll()
    fun forcePushAllToSheets() = doForcePushAllToSheets()
    fun syncOnForeground() = doSyncOnForeground()
    fun syncOnBackground() = doSyncOnBackground()
    fun testConnection() = doTestConnection()
    fun exportCsv(uri: Uri) = doExportCsv(uri)
    fun exportBackup(uri: Uri) = doExportBackup(uri)
    fun importBackup(uri: Uri) = doImportBackup(uri)
    fun exportReport(ym: YearMonth) = doExportReport(ym)
    fun closeExport() = doCloseExport()

    fun clearMessage() { message = "" }
}
