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
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 132.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Чистая шапка с медальоном уровня слева и тактильными кнопками справа
            item(key = "home_header") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Sheet.glass(),
                        border = Sheet.cardBorder(),
                        shadowElevation = Sheet.cardElevation(),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(4.dp)) {
                            Image(
                                painter = painterResource(levelDrawable(game.level)),
                                contentDescription = "Уровень ${game.level}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        }
                    }
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            if (settings.userName.isBlank()) "Добрый день" else "Привет, ${settings.userName}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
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
                                tint = AppColors.warning(),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                "${game.streak} дн.",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                    Surface(
                        shape = CircleShape,
                        color = Sheet.glass(),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = Sheet.cardBorder(),
                        shadowElevation = Sheet.cardElevation(),
                        modifier = Modifier.size(40.dp).clip(CircleShape).bouncyClickable {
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
                            shape = RoundedCornerShape(50),
                            color = Sheet.glass(),
                            contentColor = MaterialTheme.colorScheme.primary,
                            border = Sheet.cardBorder(),
                            shadowElevation = Sheet.cardElevation(),
                            modifier = (if (showCount) Modifier.height(40.dp) else Modifier.size(40.dp))
                                .clip(RoundedCornerShape(50))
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

            // 2. Главный тикет бюджета Thermal Atelier со спектрограммой 31 дня и перфорацией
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

            // 2б. Акцентная карточка ожидаемой премии с фиксацией в доход в 1 тап
            if (settings.expectedBonus > 0L) {
                item(key = "expected_bonus_pill") {
                    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                    val bonusShape = RoundedCornerShape(20.dp)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(bonusShape)
                            .background(AppColors.bonusCardGradient()),
                        shape = bonusShape,
                        color = androidx.compose.ui.graphics.Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.dp, incomeColor.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = incomeColor.copy(alpha = 0.16f),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = AppIcons.Gift,
                                        contentDescription = null,
                                        tint = incomeColor,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    "Ожидается премия",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    money(settings.expectedBonus, false),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = incomeColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = incomeColor,
                                contentColor = androidx.compose.ui.graphics.Color.White,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .bouncyClickable {
                                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                        vm.confirmExpectedBonus()
                                    }
                            ) {
                                Text(
                                    "В доход",
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // 3. Тактильные быстрые действия (Расход / Доход / Перевод) + частые категории
            item(key = "quick_actions") {
                val quickHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(50))
                                .bouncyClickable {
                                    quickHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    showQuickExpense = true
                                },
                            shape = RoundedCornerShape(50),
                            color = Sheet.tone(Tone.EXPENSE),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(1.dp, expenseColor.copy(alpha = if (LocalAdaptiveDark.current) 0.32f else 0.24f)),
                            shadowElevation = Sheet.cardElevation()
                        ) {
                            Row(
                                Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                            ) {
                                Text("−", fontWeight = FontWeight.Black, fontSize = 17.sp, color = expenseColor)
                                Text(
                                    "Расход",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    softWrap = false,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(50))
                                .bouncyClickable {
                                    quickHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    vm.startNew(OpType.INCOME)
                                },
                            shape = RoundedCornerShape(50),
                            color = Sheet.glass(),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = Sheet.cardBorder(),
                            shadowElevation = Sheet.cardElevation()
                        ) {
                            Row(
                                Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                            ) {
                                Text("+", fontWeight = FontWeight.Black, fontSize = 17.sp, color = incomeColor)
                                Text(
                                    "Доход",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    softWrap = false,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .bouncyClickable {
                                    quickHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    vm.startNew(OpType.TRANSFER)
                                },
                            shape = CircleShape,
                            color = Sheet.glass(),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = Sheet.cardBorder(),
                            shadowElevation = Sheet.cardElevation()
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    "⇄",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (topCats.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            topCats.forEach { cat ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(80.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .bouncyClickable {
                                            quickHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                            quickPreselectedCat = cat
                                            showQuickExpense = true
                                        },
                                    shape = RoundedCornerShape(18.dp),
                                    color = Sheet.glass(),
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    border = Sheet.cardBorder(),
                                    shadowElevation = Sheet.cardElevation()
                                ) {
                                    val shortLabel = remember(cat) { shortQuickCategoryLabel(cat) }
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 3.dp, vertical = 9.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically)
                                    ) {
                                        CategoryBadge(cat, settings.categoryIcons, size = 32.dp)
                                        Text(
                                            shortLabel,
                                            fontSize = if (shortLabel.length >= 9) 9.5.sp else 10.5.sp,
                                            lineHeight = 12.sp,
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

            // 4. Обязательства месяца: регулярные платежи + рассрочки и сплит рядом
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

            // 5. Последние записи (чековый реестр без дублирования названия категории в комментарии)
            item(key = "recent_operations") {
                Section("Последние записи") {
                    if (recentOps.isEmpty()) {
                        HelpText("В этом месяце пока нет записей. Нажмите «− Расход» или «+» внизу экрана.")
                    } else {
                        recentOps.forEachIndexed { idx, op ->
                            if (idx > 0) AtelierDottedDivider()
                            val amountColor = when (op.type) {
                                OpType.INCOME -> incomeColor
                                OpType.EXPENSE -> MaterialTheme.colorScheme.onSurface
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            val sign = when (op.type) {
                                OpType.INCOME -> "+"
                                OpType.EXPENSE -> "−"
                                else -> ""
                            }
                            val opDate = java.time.LocalDate.ofEpochDay(op.date)
                            val shortDate = "${opDate.dayOfMonth.toString().padStart(2, '0')}.${opDate.monthValue.toString().padStart(2, '0')}"
                            val cleanComment = op.comment.trim()
                                .takeUnless { op.type != OpType.TRANSFER && it.equals(op.category.trim(), ignoreCase = true) }
                                .orEmpty()
                            Row(
                                Modifier.fillMaxWidth().clickable { vm.edit(op) }.padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Text(
                                    shortDate,
                                    fontFamily = AtelierMonoFamily,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                CategoryBadge(
                                    categoryName = if (op.type == OpType.TRANSFER) "Перевод" else op.category.ifBlank { "Прочее" },
                                    overrides = settings.categoryIcons,
                                    size = 30.dp
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (op.type == OpType.TRANSFER) "Перевод: ${op.account} → ${op.destAccount}"
                                        else op.category.ifBlank { "Без категории" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (cleanComment.isNotBlank()) {
                                        Text(
                                            cleanComment,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (hidden) money(op.amountCents, false) else sign + Fmt.money(op.amountCents, cur, false),
                                    fontFamily = AtelierMonoFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = amountColor
                                )
                            }
                        }
                    }
                }
            }

            // 6. Аналитика месяца: структура расходов, сводка и график по дням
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

            item(key = "month_summary") {
                val summaryIncome = if (budgetSnap.effectiveIncome > 0L) budgetSnap.effectiveIncome else md.summary.income
                val monthNet = summaryIncome - md.summary.expense
                val netText = if (hidden) money(monthNet, false)
                else (if (monthNet > 0L) "+" else "") + Fmt.money(monthNet, cur, false)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AtelierMonoCaption(
                        "Сводка · ${Fmt.monthTitle(ym)}",
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatCard("Доходы", money(summaryIncome, false), Modifier.weight(1f), Tone.INCOME, icon = AppIcons.ChartUp)
                        StatCard("Расходы", money(md.summary.expense, false), Modifier.weight(1f), Tone.EXPENSE, icon = AppIcons.Expenses)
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

            // 7. Капитал и задания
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

