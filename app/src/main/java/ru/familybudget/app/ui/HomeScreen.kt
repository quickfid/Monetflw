package ru.familybudget.app.ui

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.data.OpType
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.Plans

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(vm: BudgetViewModel, padding: PaddingValues) {
    val ops by vm.operations.collectAsState()
    val accounts by vm.accounts.collectAsState()
    val categories by vm.categories.collectAsState()
    val plans by vm.plans.collectAsState()
    val settings by vm.settings.collectAsState()
    val monthState by vm.monthState.collectAsState()
    val topCats by vm.topQuickCategories.collectAsState()
    val mandatory = monthState.activeMandatory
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

    val md = monthState.md
    val depositInfos = monthState.depositInfos
    val savings = monthState.savings
    val expectedInterest = monthState.expectedInterest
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
    val isEvening = java.time.LocalTime.now().hour >= 18
    val paidCount = mandatory.count { it.id in md.paid }
    val canPlan = !f.isPast
    val budgetSnap = monthState.snap
    val suggestedSetupYm = remember(today, plans, settings.monthSetupDoneYm) {
        val hasCurPlan = Plans.hasPlan(plans, java.time.YearMonth.from(today))
        Plans.suggestedSetupMonth(today, hasPlanForCurrentMonth = hasCurPlan)
            ?.takeIf { settings.monthSetupDoneYm != it.toString() }
    }

    val topGlowColor = MaterialTheme.colorScheme.primary.copy(alpha = if (LocalAdaptiveDark.current) 0.14f else 0.08f)
    PullToRefreshBox(
        isRefreshing = vm.manualRefreshing,
        onRefresh = { vm.syncAll() },
        modifier = Modifier.fillMaxSize().padding(padding)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(210.dp)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        colors = listOf(topGlowColor, androidx.compose.ui.graphics.Color.Transparent)
                    )
                )
        )
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppSpacing.screenHorizontal,
                end = AppSpacing.screenHorizontal,
                top = AppSpacing.md,
                bottom = AppSpacing.listBottomClearance
            ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            // 1. Спокойная редакционная шапка без геймификационного шума
            item(key = "home_header") {
                val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            if (settings.userName.isBlank()) "Обзор бюджета" else "Привет, ${settings.userName}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (f.isCurrent) "${today.dayOfMonth} ${Fmt.shortMonth(today.monthValue).lowercase()} · осталось ${budgetSnap.daysLeft} дн."
                            else Fmt.monthTitle(ym),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = Sheet.glass(),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = Sheet.cardBorder(),
                        shadowElevation = Sheet.cardElevation(),
                        modifier = Modifier.size(42.dp).clip(CircleShape).bouncyClickable {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            vm.toggleHideAmounts()
                        }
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
                            shape = AppRadius.pillShape,
                            color = Sheet.glass(),
                            contentColor = MaterialTheme.colorScheme.primary,
                            border = Sheet.cardBorder(),
                            shadowElevation = Sheet.cardElevation(),
                            modifier = (if (showCount) Modifier.height(42.dp) else Modifier.size(42.dp))
                                .clip(AppRadius.pillShape)
                                .bouncyClickable(enabled = !vm.syncing) { vm.syncAll() }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                modifier = if (showCount) Modifier.padding(horizontal = 11.dp) else Modifier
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
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (suggestedSetupYm != null) {
                item(key = "home_month_setup_banner") {
                    MonthSetupBanner(
                        targetYm = suggestedSetupYm,
                        onStart = { vm.openMonthSetup(suggestedSetupYm) },
                        onDismiss = { vm.dismissMonthSetup(suggestedSetupYm) }
                    )
                }
            }

            // 2. Главный финансовый блок: остаток месяца + пара ориентиров (Сегодня / 7 дней) + Подушка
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
                    money = { c, dec -> money(c, dec) },
                    paceComparison = monthState.paceComparison
                )
            }

            // 3. Контекстный блок «Важно сейчас» (только срочные платежи, премия или категории в риске)
            val isCurrentYm = ym == java.time.YearMonth.from(today)
            val urgentBills = remember(mandatory, md.paid, isCurrentYm, today, ym) {
                if (!isCurrentYm) emptyList()
                else mandatory.filter { m ->
                    if (m.id in md.paid) return@filter false
                    val dueStart = m.day.coerceIn(1, ym.lengthOfMonth())
                    val dueEnd = if (m.endDay > m.day) m.endDay.coerceIn(dueStart, ym.lengthOfMonth()) else dueStart
                    today.dayOfMonth > dueEnd || today.dayOfMonth in dueStart..dueEnd || (dueStart - today.dayOfMonth) in 1..3
                }.sortedBy { it.day }.take(2)
            }
            val riskyCategory = remember(md.flexLimits, md.flexSpentByCategory) {
                md.flexLimits.entries
                    .mapNotNull { (cat, lim) ->
                        if (lim <= 0L) return@mapNotNull null
                        val sp = md.flexSpentByCategory[cat] ?: 0L
                        val pct = (sp.toDouble() * 100.0 / lim.toDouble())
                        if (pct >= 90.0) Triple(cat, sp, lim) else null
                    }
                    .maxByOrNull { (_, sp, lim) -> sp.toDouble() / lim.toDouble() }
            }
            val hasUrgentSignals = urgentBills.isNotEmpty() || settings.expectedBonus > 0L || riskyCategory != null
            if (hasUrgentSignals) {
                item(key = "important_now") {
                    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Важно сейчас",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        if (settings.expectedBonus > 0L) {
                            Surface(
                                shape = AppRadius.mediumShape,
                                color = Sheet.glass(),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                border = Sheet.cardBorder(),
                                shadowElevation = Sheet.cardElevation(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = incomeColor.copy(alpha = 0.14f),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(AppIcons.Gift, contentDescription = null, tint = incomeColor, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text("Ожидается премия", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            money(settings.expectedBonus, false),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = incomeColor,
                                            maxLines = 1
                                        )
                                    }
                                    Surface(
                                        shape = AppRadius.pillShape,
                                        color = incomeColor,
                                        contentColor = androidx.compose.ui.graphics.Color.White,
                                        modifier = Modifier
                                            .clip(AppRadius.pillShape)
                                            .bouncyClickable {
                                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                                vm.confirmExpectedBonus()
                                            }
                                    ) {
                                        Text(
                                            "В доход",
                                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                        urgentBills.forEach { m ->
                            val dueStart = m.day.coerceIn(1, ym.lengthOfMonth())
                            val dueEnd = if (m.endDay > m.day) m.endDay.coerceIn(dueStart, ym.lengthOfMonth()) else dueStart
                            val isOverdue = today.dayOfMonth > dueEnd
                            val badgeColor = if (isOverdue) expenseColor else warnColor
                            val dueLabel = when {
                                isOverdue -> "Просрочено · до ${dueEnd}-го"
                                today.dayOfMonth in dueStart..dueEnd -> "К оплате сегодня"
                                else -> "Через ${dueStart - today.dayOfMonth} дн. · ${dueStart}-го"
                            }
                            Surface(
                                shape = AppRadius.mediumShape,
                                color = Sheet.glass(),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                border = Sheet.cardBorder(),
                                shadowElevation = Sheet.cardElevation(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = badgeColor.copy(alpha = 0.14f),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                dueStart.toString(),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = badgeColor
                                            )
                                        }
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(m.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "$dueLabel · ${money(m.amountCents, false)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = badgeColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        shape = AppRadius.pillShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier
                                            .clip(AppRadius.pillShape)
                                            .bouncyClickable {
                                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                                vm.toggleMandatory(m, ym, true)
                                            }
                                    ) {
                                        Text(
                                            "Оплатил",
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                        riskyCategory?.let { (cat, spent, lim) ->
                            val pct = kotlin.math.round(spent.toDouble() * 100.0 / lim.toDouble()).toInt()
                            val over = spent > lim
                            val toneColor = if (over) expenseColor else warnColor
                            Surface(
                                shape = AppRadius.mediumShape,
                                color = Sheet.glass(),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                border = Sheet.cardBorder(),
                                shadowElevation = Sheet.cardElevation(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(AppRadius.mediumShape)
                                    .clickable { vm.openCategoryOperations(cat) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CategoryBadge(cat, settings.categoryIcons, size = 34.dp)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(
                                            "$cat · $pct% лимита",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            if (over) "Превышение на ${money(spent - lim, false)}"
                                            else "Осталось ${money(lim - spent, false)} из ${money(lim, false)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = toneColor,
                                            maxLines = 1
                                        )
                                    }
                                    Text(
                                        "История ›",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Компактный быстрый ввод без дублирования нижней кнопки «+»
            item(key = "quick_actions") {
                val quickHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Быстрый расход",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "+ Доход",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = incomeColor,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        quickHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                        vm.startNew(OpType.INCOME)
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                            Text(
                                "⇄ Перевод",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        quickHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                        vm.startNew(OpType.TRANSFER)
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (topCats.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            topCats.take(4).forEach { cat ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(78.dp)
                                        .clip(AppRadius.mediumShape)
                                        .bouncyClickable {
                                            quickHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                            quickPreselectedCat = cat
                                            showQuickExpense = true
                                        },
                                    shape = AppRadius.mediumShape,
                                    color = Sheet.glass(),
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    border = Sheet.cardBorder(),
                                    shadowElevation = Sheet.cardElevation()
                                ) {
                                    val shortLabel = remember(cat) { shortQuickCategoryLabel(cat) }
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
                                    ) {
                                        CategoryBadge(cat, settings.categoryIcons, size = 32.dp)
                                        Text(
                                            shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Обязательные платежи и рассрочки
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

            // 6. Последние операции (единый компонент OperationRowItem + переход в «История»)
            item(key = "recent_operations") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppRadius.cardShape,
                    color = Sheet.glass(),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = Sheet.cardBorder(),
                    shadowElevation = Sheet.cardElevation()
                ) {
                    Column(Modifier.fillMaxWidth().padding(AppSpacing.lg), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Последние операции",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Вся история ›",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { vm.selectTab(2) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                        if (recentOps.isEmpty()) {
                            HelpText("В этом месяце пока нет операций. Нажмите «+» внизу экрана или выберите категорию выше.")
                        } else {
                            recentOps.forEachIndexed { idx, op ->
                                if (idx > 0) HorizontalDivider(color = Sheet.border().copy(alpha = 0.45f))
                                val opDate = java.time.LocalDate.ofEpochDay(op.date)
                                val shortDate = when (opDate) {
                                    today -> "Сегодня"
                                    today.minusDays(1) -> "Вчера"
                                    else -> "${opDate.dayOfMonth} ${Fmt.shortMonth(opDate.monthValue).lowercase()}"
                                }
                                OperationRow(
                                    op = op,
                                    currency = cur,
                                    hidden = hidden,
                                    iconOverrides = settings.categoryIcons,
                                    isMandatory = op.id in md.mandatoryOpIds,
                                    dateLabel = shortDate,
                                    compact = true,
                                    onClick = { vm.edit(op) }
                                )
                            }
                        }
                    }
                }
            }

            // 7. Капитал и накопления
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

            // 8. Аналитика месяца (свёрнута по умолчанию — второй уровень информации)
            item(key = "spending_structure_and_forecast") {
                SpendingStructureCard(
                    md = md,
                    snap = budgetSnap,
                    today = today,
                    iconOverrides = settings.categoryIcons,
                    money = { c, dec -> money(c, dec) },
                    paceComparison = monthState.paceComparison,
                    allOps = ops,
                    onCategoryClick = { vm.openCategoryOperations(it) }
                )
            }

            // 9. Геймификация (ненавязчивая, свёрнута по умолчанию)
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
        val bgFade = MaterialTheme.colorScheme.background
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(18.dp)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        colors = listOf(
                            androidx.compose.ui.graphics.Color.Transparent,
                            bgFade.copy(alpha = 0.55f),
                            bgFade.copy(alpha = 0.88f)
                        )
                    )
                )
        )
    }
}

/**
 * Короткие аккуратные подписи только для плиток быстрого ввода (без обрезки многоточием).
 */
private fun shortQuickCategoryLabel(name: String): String {
    val trimmed = name.trim()
    val lower = trimmed.lowercase()
    return when {
        lower.startsWith("связь") -> "Связь"
        lower.startsWith("кафе") || lower.startsWith("ресторан") -> "Кафе"
        lower.startsWith("маркетплейс") -> "Маркет"
        lower.startsWith("здоровье") || lower.startsWith("аптек") -> "Здоровье"
        lower.startsWith("одежда") || lower.startsWith("обувь") -> "Одежда"
        lower.startsWith("развлечен") -> "Досуг"
        lower.startsWith("дом и ") || lower.startsWith("жиль") -> "Дом"
        lower.startsWith("красота") -> "Красота"
        lower.startsWith("дети") -> "Дети"
        lower.startsWith("авто") -> "Авто"
        lower.startsWith("подписк") -> "Подписки"
        lower.startsWith("коммунал") || lower == "жкх" -> "ЖКХ"
        trimmed.length <= 10 -> trimmed
        trimmed.contains(' ') -> trimmed.substringBefore(' ')
        else -> trimmed
    }
}

