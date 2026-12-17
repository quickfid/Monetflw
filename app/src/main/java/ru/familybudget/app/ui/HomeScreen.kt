package ru.familybudget.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.data.OpType
import ru.familybudget.app.logic.BudgetControl
import ru.familybudget.app.logic.BudgetPaceStatus
import ru.familybudget.app.logic.Deposits
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.Plans

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(vm: BudgetViewModel, padding: PaddingValues) {
    val ops by vm.operations.collectAsState()
    val accounts by vm.accounts.collectAsState()
    val rawMandatory by vm.mandatory.collectAsState()
    val categories by vm.categories.collectAsState()
    val plans by vm.plans.collectAsState()
    val deposits by vm.deposits.collectAsState()
    val interest by vm.interest.collectAsState()
    val settings by vm.settings.collectAsState()
    val mandatory = remember(rawMandatory, settings.mandatoryEndMonths, vm.month) {
        rawMandatory.filter { settings.isMandatoryActive(it.name, vm.month) }
    }
    val unsynced by vm.unsyncedCount.collectAsState()
    val cur = settings.currency
    val hidden = settings.hideAmounts
    val isModernStyle = LocalUiStyle.current == "modern"
    fun money(cents: Long, showCents: Boolean = true): String =
        if (hidden) "•••• $cur" else Fmt.money(cents, cur, showCents)

    var showQuickExpense by remember { mutableStateOf(false) }
    var showEditHeroDialog by remember { mutableStateOf(false) }
    var quickPreselectedCat by remember { mutableStateOf<String?>(null) }

    if (showEditHeroDialog) {
        EditHeroBudgetDialog(
            vm = vm,
            settings = settings,
            mandatory = mandatory,
            cur = cur,
            onDismiss = { showEditHeroDialog = false }
        )
    }
    val expenseCats = remember(categories) { Plans.orderedExpenseCategories(categories) }
    val accountNames = remember(accounts) { accounts.map { it.name } }
    val topCats = remember {
        listOf("Продукты", "Транспорт", "Прочие расходы", "Покупки", "Сплит и рассрочки")
    }
    if (showQuickExpense) {
        QuickExpenseSheet(
            vm = vm,
            expenseCats = expenseCats,
            accountNames = accountNames,
            recentOps = ops,
            preselectedCat = quickPreselectedCat,
            cur = cur,
            onDismiss = { showQuickExpense = false; quickPreselectedCat = null }
        )
    }
    val ym = vm.month
    val today by vm.today.collectAsState()
    val game by vm.gameState.collectAsState()

    val md = remember(ops, accounts, mandatory, plans, categories, settings, ym, today, interest) {
        Plans.monthData(ops, accounts, mandatory, plans, categories, settings, ym, today, interest)
    }
    val depositInfos = remember(deposits, interest) { deposits.map { Deposits.info(it, interest) } }
    val savings = remember(depositInfos) { depositInfos.sumOf { it.balance } }
    val expectedInterest = remember(depositInfos) {
        depositInfos.sumOf { it.expectedMonthly }
    }
    val recentOps = remember(md.ops) {
        md.ops.sortedWith(compareByDescending<ru.familybudget.app.data.Operation> { it.date }.thenByDescending { it.id }).take(5)
    }

    val f = md.forecast
    val incomeColor = AppColors.income()
    val expenseColor = AppColors.expense()
    val warnColor = AppColors.warning()
    val todayDay = today.toEpochDay()
    val todayIso = today.toString()
    val todayOps = remember(ops, todayDay) { ops.filter { it.date == todayDay } }
    val todayExpense = remember(todayOps) {
        todayOps.filter { it.type == OpType.EXPENSE }.sumOf { it.amountCents }
    }
    val markedNoSpend = todayIso in settings.noSpendDays
    val isEvening = remember { java.time.LocalTime.now().hour >= 18 }
    val paidCount = mandatory.count { it.id in md.paid }
    val canPlan = !f.isPast
    // Единый снимок контроля бюджета на весь экран (вместо 4 повторных вычислений при рекомпозе)
    val budgetSnap = remember(md, settings, today) { BudgetControl.compute(md, settings, today) }

    PullToRefreshBox(
        isRefreshing = vm.manualRefreshing,
        onRefresh = { vm.syncAll() },
        modifier = Modifier.fillMaxSize().padding(padding)
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Чистая компактная шапка (1 строка: приветствие + статус, справа — иконки)
            item(key = "home_header") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            if (settings.userName.isBlank()) "Добрый день" else "Привет, ${settings.userName}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Image(
                                painter = painterResource(levelDrawable(game.level)),
                                contentDescription = "Уровень ${game.level}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(18.dp).clip(CircleShape)
                            )
                            Text(
                                "Ур. ${game.level} · ${game.title} ·",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = AppIcons.Flame,
                                contentDescription = "Серия дней",
                                tint = warnColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                "${game.streak} дн.",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = Sheet.glass(),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.dp, Sheet.glassBorderBrush()),
                        modifier = Modifier.size(40.dp).bouncyClickable { vm.toggleHideAmounts() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (hidden) AppIcons.EyeOff else AppIcons.Eye,
                                contentDescription = if (hidden) "Показать суммы" else "Скрыть суммы",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (settings.apiUrl.isNotBlank() && settings.token.isNotBlank()) {
                        val showCount = !vm.syncing && unsynced > 0
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Sheet.glass(),
                            contentColor = MaterialTheme.colorScheme.primary,
                            border = BorderStroke(1.dp, Sheet.glassBorderBrush()),
                            modifier = (if (showCount) Modifier.height(40.dp) else Modifier.size(40.dp))
                                .bouncyClickable(enabled = !vm.syncing) { vm.syncAll() }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                modifier = if (showCount) Modifier.padding(horizontal = 10.dp) else Modifier
                            ) {
                                Icon(
                                    imageVector = if (vm.syncing) AppIcons.Sync else AppIcons.Cloud,
                                    contentDescription = "Синхронизация",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                if (showCount) {
                                    Text(
                                        unsynced.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Главная карточка контроля бюджета со встроенным переключателем месяца
            item(key = "hero_balance") {
                HomeHeroBudgetCard(
                    vm = vm,
                    ym = ym,
                    budgetSnap = budgetSnap,
                    md = md,
                    settings = settings,
                    today = today,
                    depositInfos = depositInfos,
                    savings = savings,
                    expectedInterest = expectedInterest,
                    onPrevMonth = { vm.shiftMonth(-1) },
                    onNextMonth = { vm.shiftMonth(1) },
                    onEditHero = { showEditHeroDialog = true },
                    money = { c, dec -> money(c, dec) }
                )
            }

            // 3. Быстрые действия (− Расход / + Доход / ⇄ Перевод) + частые категории в 1 тап
            item(key = "quick_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            modifier = Modifier.weight(1f).height(48.dp).bouncyClickable { showQuickExpense = true },
                            shape = RoundedCornerShape(50),
                            color = Sheet.tone(Tone.EXPENSE),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(1.3.dp, Sheet.glassBorderBrush())
                        ) {
                            Row(
                                Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                            ) {
                                Surface(
                                    modifier = Modifier.size(22.dp),
                                    shape = CircleShape,
                                    color = expenseColor.copy(alpha = 0.26f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("−", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = expenseColor)
                                    }
                                }
                                Text(
                                    "Расход",
                                    maxLines = 1,
                                    softWrap = false,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f).height(48.dp).bouncyClickable { vm.startNew(OpType.INCOME) },
                            shape = RoundedCornerShape(50),
                            color = Sheet.tone(Tone.INCOME),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(1.3.dp, Sheet.glassBorderBrush())
                        ) {
                            Row(
                                Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                            ) {
                                Surface(
                                    modifier = Modifier.size(22.dp),
                                    shape = CircleShape,
                                    color = incomeColor.copy(alpha = 0.26f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("+", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = incomeColor)
                                    }
                                }
                                Text(
                                    "Доход",
                                    maxLines = 1,
                                    softWrap = false,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.width(54.dp).height(48.dp).bouncyClickable { vm.startNew(OpType.TRANSFER) },
                            shape = RoundedCornerShape(50),
                            color = Sheet.glass(),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(1.3.dp, Sheet.glassBorderBrush())
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    "⇄",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (topCats.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            topCats.forEach { cat ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .bouncyClickable {
                                            quickPreselectedCat = cat
                                            showQuickExpense = true
                                        }
                                        .padding(horizontal = 2.dp, vertical = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Sheet.glass(),
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        border = BorderStroke(1.1.dp, Sheet.glassBorderBrush())
                                    ) {
                                        Box(Modifier.padding(4.dp), contentAlignment = Alignment.Center) {
                                            CategoryBadge(cat, settings.categoryIcons, size = 34.dp)
                                        }
                                    }
                                    Text(
                                        cat,
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        minLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Плавно всплывающий совет по стратегиям выхода в плюс (можно закрыть)
            // 4. Плавно всплывающий совет по стратегиям выхода в плюс (можно закрыть)
            item(key = "plus_strategy_advice") {
                PlusStrategyAdviceCard(
                    budgetSnap = budgetSnap,
                    settings = settings,
                    cur = cur
                )
            }

            // 5. Обязательные платежи месяца с индикацией срочности (сначала неоплаченные)
            if (mandatory.isNotEmpty() || depositInfos.isNotEmpty()) {
                item(key = "timeline_and_bills") {
                    TimelineAndBillsCard(
                        vm = vm,
                        mandatory = mandatory,
                        md = md,
                        ym = ym,
                        today = today,
                        depositInfos = depositInfos,
                        billsOpen = settings.homeBillsExpanded,
                        money = { c, dec -> money(c, dec) }
                    )
                }
            }

            // 6. Последние операции (сразу видно свежие расходы и автозаписи из пушей)
            item(key = "recent_operations") {
                Section("Последние операции") {
                    if (recentOps.isEmpty()) {
                        HelpText("В этом месяце пока нет записей. Нажмите «− Расход» или «+ Доход» выше.")
                    } else {
                        recentOps.forEachIndexed { idx, op ->
                            if (idx > 0) HorizontalDivider(color = Sheet.border().copy(alpha = 0.5f))
                            val amountColor = when (op.type) {
                                OpType.INCOME -> incomeColor
                                OpType.EXPENSE -> expenseColor
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            val sign = when (op.type) {
                                OpType.INCOME -> "+"
                                OpType.EXPENSE -> "−"
                                else -> ""
                            }
                            Row(
                                Modifier.fillMaxWidth().clickable { vm.edit(op) }.padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CategoryBadge(
                                    categoryName = if (op.type == OpType.TRANSFER) "Перевод" else op.category.ifBlank { "Прочее" },
                                    overrides = settings.categoryIcons,
                                    size = 36.dp
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (op.type == OpType.TRANSFER) "Перевод: ${op.account} → ${op.destAccount}"
                                        else op.category.ifBlank { "Без категории" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        Fmt.date(op.date) + if (op.comment.isNotBlank()) " · ${op.comment}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (hidden) money(op.amountCents, false) else sign + Fmt.money(op.amountCents, cur, false),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = amountColor
                                )
                            }
                        }
                    }
                }
            }

            // 7. Мои деньги (карты, наличные, вклады, накопительные, подушка безопасности)
            item(key = "accounts_and_savings_card") {
                AccountsAndSavingsCard(
                    vm = vm,
                    accounts = accounts,
                    ops = ops,
                    depositInfos = depositInfos,
                    savings = savings,
                    cushionCents = settings.cushionCents,
                    cur = cur,
                    money = { c, dec -> money(c, dec) }
                )
            }

            // 8. Структура расходов и единый прогноз до конца месяца
            item(key = "spending_structure_and_forecast") {
                SpendingStructureCard(
                    md = md,
                    snap = budgetSnap,
                    today = today,
                    iconOverrides = settings.categoryIcons,
                    money = { c, dec -> money(c, dec) }
                )
            }

            // 9. Рассрочки и сплит (с помесячной шкалой прогресса и защитой от двойной оплаты)
            item(key = "installments") {
                HomeInstallmentsCard(
                    vm = vm,
                    installments = settings.installments,
                    mandatory = mandatory,
                    allOps = ops,
                    ym = ym,
                    today = today,
                    iconOverrides = settings.categoryIcons,
                    cur = cur,
                    money = { c, dec -> money(c, dec) }
                )
            }

            // 10. Сводка за месяц (Доходы / Расходы / Итог месяца)
            item(key = "month_summary") {
                val monthNet = md.summary.income - md.summary.expense
                val netText = if (hidden) money(monthNet, false)
                else (if (monthNet > 0L) "+" else "") + Fmt.money(monthNet, cur, false)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Сводка за ${Fmt.monthTitle(ym).lowercase()}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatCard("↓ Доходы", money(md.summary.income, false), Modifier.weight(1f), Tone.INCOME)
                        StatCard("↑ Расходы", money(md.summary.expense, false), Modifier.weight(1f), Tone.EXPENSE)
                        StatCard(
                            label = "Итог",
                            value = netText,
                            modifier = Modifier.weight(1f),
                            tone = if (monthNet >= 0L) Tone.INCOME else Tone.EXPENSE,
                            icon = AppIcons.Balance
                        )
                    }
                }
            }

            // 11. График трат по дням (для классического стиля)
            if (!isModernStyle && (f.isCurrent || f.isPast) && f.spent > 0) {
                item(key = "burn_chart") {
                    Section("Как тратим по дням") {
                        BurnChart(
                            actual = f.cumulative,
                            daysInMonth = f.daysInMonth,
                            projectedEnd = if (f.isCurrent) f.projectedExpense else null,
                            budget = md.budget,
                            actualColor = MaterialTheme.colorScheme.primary,
                            projectionColor = warnColor,
                            budgetColor = expenseColor
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text("● факт", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                            if (f.isCurrent) Text("┅ прогноз", color = warnColor, fontSize = 12.sp)
                            if (md.budget > 0) Text("┅ план", color = expenseColor, fontSize = 12.sp)
                        }
                    }
                }
            }

            // 12. Единая сворачиваемая секция: задания дня, «День без трат» и трофеи
            item(key = "gamification") {
                val hasOpToday = todayOps.isNotEmpty() || markedNoSpend
                val withinDailyLimit = hasOpToday && (budgetSnap.dailyLimit <= 0L || budgetSnap.spentToday <= budgetSnap.dailyLimit)
                HomeGamificationSection(
                    game = game,
                    hasPlan = md.hasPlan,
                    canPlan = canPlan,
                    hasOpToday = hasOpToday,
                    withinDailyLimit = withinDailyLimit,
                    canMarkNoSpend = todayExpense == 0L && !markedNoSpend,
                    isEvening = isEvening,
                    mandatoryTotalCount = mandatory.size,
                    mandatoryPaidCount = paidCount,
                    hasBudget = md.budget > 0,
                    withinBudget = md.summary.expense <= md.budget,
                    expanded = settings.homeQuestsExpanded,
                    onToggleExpanded = { vm.setHomeQuestsExpanded(!settings.homeQuestsExpanded) },
                    onMarkNoSpend = { vm.markNoSpendToday() },
                    onOpenPlan = { vm.openPlan(ym) },
                    onAddOperation = { vm.startNew() }
                )
            }
        }
    }
}

