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
            // 1. Компактная шапка + переключатель месяца прямо вверху
            item(key = "home_header") {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (settings.userName.isBlank()) "Добрый день!" else "Привет, ${settings.userName}!",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(18.dp),
                            color = Sheet.glass(),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(1.dp, Sheet.glassBorderBrush())
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Image(
                                    painter = painterResource(levelDrawable(game.level)),
                                    contentDescription = "Уровень ${game.level}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(24.dp).clip(CircleShape)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        "Ур. ${game.level} · ${game.title}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        "🔥 ${game.streak} дн.",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Sheet.glass(),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(1.2.dp, Sheet.glassBorderBrush()),
                            modifier = Modifier.bouncyClickable { vm.toggleHideAmounts() }
                        ) {
                            Text(
                                if (hidden) "🙈 Скрыто" else "👁 Суммы",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                        if (settings.apiUrl.isNotBlank() && settings.token.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Sheet.glass(),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                border = BorderStroke(1.2.dp, Sheet.glassBorderBrush()),
                                modifier = Modifier.bouncyClickable(enabled = !vm.syncing) { vm.syncAll() }
                            ) {
                                Text(
                                    when {
                                        vm.syncing -> "🔄 Синк…"
                                        unsynced > 0 -> "☁️ $unsynced"
                                        else -> "☁️ Облако"
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    MonthSwitcher(Fmt.monthTitle(ym), onPrev = { vm.shiftMonth(-1) }, onNext = { vm.shiftMonth(1) })
                }
            }

            // 2. Главная карточка контроля бюджета (единая логика BudgetControl + прозрачная формула по нажатию)
            item(key = "hero_balance") {
                val snap = budgetSnap
                var limitHint by remember { mutableStateOf<String?>(null) }
                val progress = if (snap.monthlyLimit > 0L) (snap.usedPercent / 100.0).toFloat().coerceIn(0f, 1f) else 0f
                val statusColor = when (snap.status) {
                    BudgetPaceStatus.NO_BUDGET -> Color.White.copy(alpha = 0.85f)
                    BudgetPaceStatus.EXCEEDED -> Color(0xFFFCA5A5)
                    BudgetPaceStatus.RISK -> Color(0xFFFDBA74)
                    BudgetPaceStatus.ABOVE_PACE -> Color(0xFFFDE68A)
                    BudgetPaceStatus.ON_TRACK -> Color.White
                }

                limitHint?.let { hintText ->
                    AlertDialog(
                        onDismissRequest = { limitHint = null },
                        title = { Text("Как считается бюджет") },
                        text = { Text(hintText, style = MaterialTheme.typography.bodyMedium) },
                        confirmButton = {
                            TextButton(onClick = { limitHint = null }) { Text("Понятно") }
                        }
                    )
                }

                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.4.dp, Sheet.glassBorderBrush()),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = {},
                            onLongClick = { showEditHeroDialog = true }
                        )
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(AppColors.heroBrush())
                    ) {
                        // Мягкий световой блик «стеклянной банковской карты»
                        androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                            drawCircle(
                                brush = androidx.compose.ui.graphics.Brush.radialGradient(
                                    colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                                    center = androidx.compose.ui.geometry.Offset(size.width * 0.90f, size.height * 0.08f),
                                    radius = size.width * 0.62f
                                ),
                                radius = size.width * 0.62f,
                                center = androidx.compose.ui.geometry.Offset(size.width * 0.90f, size.height * 0.08f)
                            )
                            drawCircle(
                                brush = androidx.compose.ui.graphics.Brush.radialGradient(
                                    colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.16f), Color.Transparent),
                                    center = androidx.compose.ui.geometry.Offset(size.width * 0.08f, size.height * 0.94f),
                                    radius = size.width * 0.50f
                                ),
                                radius = size.width * 0.50f,
                                center = androidx.compose.ui.geometry.Offset(size.width * 0.08f, size.height * 0.94f)
                            )
                        }
                        if (isModernStyle && f.cumulative.size >= 2) {
                            HeroSpendingSparkline(
                                points = f.cumulative,
                                lineColor = Color.White.copy(alpha = 0.42f),
                                modifier = Modifier.matchParentSize()
                            )
                        }
                        Column(
                            Modifier.fillMaxWidth().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (snap.monthlyLimit > 0L) "Можно потратить ⓘ" else "План на месяц ⓘ",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            val interestNote = if (!settings.excludeInterestFromIncome && md.depositInterestCents > 0L) {
                                                "\n(включая % по вкладам: +${money(md.depositInterestCents, false)})"
                                            } else ""
                                            limitHint = "Прозрачный расчёт на месяц:\n\n" +
                                                "Доход месяца: ${money(snap.effectiveIncome, false)}$interestNote\n" +
                                                "− Обязательные платежи: ${money(snap.mandatoryTotal, false)}\n" +
                                                "= Свободный бюджет: ${money(snap.monthlyLimit, false)}\n" +
                                                "− Потрачено свободных: ${money(snap.spentMonth, false)}\n" +
                                                "= Осталось: ${money(snap.remainingMonth, false)}"
                                        }
                                        .padding(vertical = 2.dp)
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = statusColor.copy(alpha = 0.22f),
                                    border = BorderStroke(0.9.dp, statusColor.copy(alpha = 0.55f))
                                ) {
                                    Text(
                                        snap.status.badge,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = statusColor
                                    )
                                }
                            }

                            val animatedLeft by animateFloatAsState(
                                targetValue = if (snap.monthlyLimit > 0L) snap.remainingMonth.toFloat() else snap.spentMonth.toFloat(),
                                animationSpec = tween(550, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                label = "heroPlanLeft"
                            )
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showEditHeroDialog = true }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    if (snap.monthlyLimit > 0L) money(animatedLeft.toLong(), false)
                                    else "Потрачено: ${money(animatedLeft.toLong(), false)}",
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (snap.monthlyLimit > 0L && snap.remainingMonth < 0L) Color(0xFFFCA5A5) else Color.White
                                )
                                Text(
                                    "✏️",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                            }

                            if (snap.monthlyLimit > 0L) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "Бюджет: ${money(snap.monthlyLimit, false)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                    Text(
                                        "Потрачено: ${money(snap.spentMonth, false)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                                GlowProgressBar(
                                    progress = progress,
                                    color = statusColor,
                                    trackColor = Color.White.copy(alpha = 0.22f),
                                    height = 8.dp
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        "Использовано ${BudgetControl.formatPercent(snap.usedPercent)} · Осталось ${BudgetControl.formatPercent(snap.leftPercent)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.84f)
                                    )
                                    if (snap.mandatoryTotal > 0L) {
                                        Text(
                                            "Обязательные отложены: ${money(snap.mandatoryTotal, false)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.74f)
                                        )
                                    }
                                }
                            }

                            if (snap.monthlyLimit > 0L && snap.daysLeft > 0) {
                                HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(
                                        Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                limitHint = "Осталось на сегодня = Дневной лимит (${money(snap.dailyLimit, false)}) − Потрачено сегодня (${money(snap.spentToday, false)}).\n\nС завтрашнего дня лимит пересчитается на ${money(snap.tomorrowDailyLimit, false)}/день с учётом всех сегодняшних трат.\n\nОбязательные платежи (${money(snap.mandatoryTotal, false)}) уже отложены отдельно."
                                            }
                                            .padding(vertical = 2.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            if (snap.isCurrentMonth) "Осталось на сегодня ⓘ" else "Можно в день (${snap.daysLeft} дн.) ⓘ",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.78f)
                                        )
                                        val todayVal = if (snap.isCurrentMonth) snap.remainingToday else snap.dailyLimit
                                        Text(
                                            money(todayVal, false),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (snap.isCurrentMonth && todayVal < 0L) Color(0xFFFCA5A5) else Color.White
                                        )
                                        if (snap.isCurrentMonth && snap.daysLeft > 1) {
                                            Text(
                                                "С завтра: ${money(snap.tomorrowDailyLimit, false)}/день",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.72f)
                                            )
                                        }
                                    }
                                    Column(
                                        Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                limitHint = "Недельный ориентир = Дневной лимит × ${snap.weekDaysCount} дн. (не больше общего остатка ${money(snap.remainingMonth.coerceAtLeast(0L), false)})."
                                            }
                                            .padding(vertical = 2.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            "Можно в неделю (${snap.weekDaysCount} дн.) ⓘ",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.78f)
                                        )
                                        Text(
                                            money(snap.weeklyLimit, false),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF93C5FD)
                                        )
                                    }
                                }

                                if (snap.isCurrentMonth) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.White.copy(alpha = 0.1f),
                                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.18f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                Text("Потрачено сегодня", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
                                                Text(money(snap.spentToday, false), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                Text("Лимит дня", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
                                                Text(money(snap.dailyLimit, false), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.92f))
                                            }
                                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                Text(
                                                    if (snap.remainingToday >= 0L) "Осталось" else "Перерасход",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White.copy(alpha = 0.75f)
                                                )
                                                Text(
                                                    if (snap.remainingToday >= 0L) money(snap.remainingToday, false)
                                                    else "+${money(-snap.remainingToday, false)}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (snap.remainingToday >= 0L) Color.White else Color(0xFFFCA5A5)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (snap.status == BudgetPaceStatus.ABOVE_PACE || snap.status == BudgetPaceStatus.RISK || snap.status == BudgetPaceStatus.EXCEEDED) {
                                Text(
                                    snap.status.message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor
                                )
                            }

                            if (snap.effectiveIncome > 0L || settings.expectedBonus > 0L) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    color = Color.White.copy(alpha = 0.18f)
                                )
                                if (snap.effectiveIncome > 0L) {
                                    Text(
                                        "Общий доход в этом месяце: ${money(snap.effectiveIncome, false)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.88f),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                if (settings.expectedBonus > 0L) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(top = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "🎁 Ожид. премия: +${money(settings.expectedBonus, false)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFFDE68A),
                                            fontWeight = FontWeight.Medium
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = if (today.dayOfMonth >= 15) Color(0xFF22C55E).copy(alpha = 0.32f) else Color.White.copy(alpha = 0.16f),
                                            border = BorderStroke(
                                                0.8.dp,
                                                if (today.dayOfMonth >= 15) Color(0xFF86EFAC) else Color.White.copy(alpha = 0.35f)
                                            ),
                                            modifier = Modifier.bouncyClickable { vm.confirmExpectedBonus() }
                                        ) {
                                            Text(
                                                if (today.dayOfMonth >= 15) "✓ Зафиксировать (15-е)" else "✓ В доход",
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }

                            if (depositInfos.isNotEmpty()) {
                                Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        "🏦 Накопительные: ${money(savings, false)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFFDE68A),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (expectedInterest > 0) {
                                        Text(
                                            "+${money(expectedInterest, false)}/мес",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFA7F3D0),
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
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
            item(key = "plus_strategy_advice") {
                val snap = budgetSnap
                val advices = remember(snap, cur, settings.savingsPercent) {
                    BudgetControl.buildPlusAdvices(snap, cur, snap.effectiveIncome, settings.savingsPercent)
                }
                var visible by remember { mutableStateOf(false) }
                var dismissed by remember { mutableStateOf(false) }
                var strategyIdx by remember { mutableStateOf(0) }

                LaunchedEffect(Unit) {
                    delay(320)
                    if (!dismissed) visible = true
                }

                AnimatedVisibility(
                    visible = visible && !dismissed && advices.isNotEmpty(),
                    enter = fadeIn(tween(420)) + expandVertically(tween(420)) + slideInVertically(tween(420)) { -it / 4 },
                    exit = fadeOut(tween(240)) + shrinkVertically(tween(240))
                ) {
                    val advice = advices[strategyIdx % advices.size]
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Sheet.glass(),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.1.dp, Sheet.glassBorderBrush()),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (advices.size > 1) strategyIdx = (strategyIdx + 1) % advices.size
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("💡", fontSize = 18.sp, modifier = Modifier.padding(top = 1.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        advice.strategy,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    if (advices.size > 1) {
                                        Text(
                                            "${(strategyIdx % advices.size) + 1}/${advices.size} ›",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                            maxLines = 1
                                        )
                                    }
                                }
                                Text(
                                    advice.headline,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    advice.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .clickable { dismissed = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "✕",
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                }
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

            // 10. Сводка за месяц (Доходы / Расходы / Остаток)
            item(key = "month_summary") {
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
                        StatCard("⚖️ Остаток", money(md.summary.closing, false), Modifier.weight(1f))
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

/** Плавный фоновый спарклайн расходов по дням со световой точкой (как на эскизе). */
@Composable
private fun HeroSpendingSparkline(
    points: List<Long>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        if (points.size < 2) return@Canvas
        val maxVal = (points.maxOrNull() ?: 1L).coerceAtLeast(1L).toFloat()
        val startX = size.width * 0.42f
        val endX = size.width * 0.94f
        val topY = size.height * 0.22f
        val bottomY = size.height * 0.68f
        val stepX = (endX - startX) / (points.size - 1).coerceAtLeast(1)

        val coords = points.mapIndexed { i, v ->
            val x = startX + i * stepX
            val y = bottomY - (v.toFloat() / maxVal) * (bottomY - topY)
            androidx.compose.ui.geometry.Offset(x, y)
        }

        val linePath = androidx.compose.ui.graphics.Path().apply {
            moveTo(coords.first().x, coords.first().y)
            for (i in 1 until coords.size) {
                val p0 = coords[i - 1]
                val p1 = coords[i]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }
        val fillPath = androidx.compose.ui.graphics.Path().apply {
            addPath(linePath)
            lineTo(coords.last().x, bottomY + 12f)
            lineTo(coords.first().x, bottomY + 12f)
            close()
        }

        drawPath(
            path = fillPath,
            brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.24f), Color.Transparent),
                startY = topY,
                endY = bottomY + 12f
            )
        )
        drawPath(
            path = linePath,
            color = lineColor.copy(alpha = 0.85f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = 2.2.dp.toPx(),
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        )
        val tip = coords.last()
        drawCircle(color = lineColor.copy(alpha = 0.28f), radius = 9.dp.toPx(), center = tip)
        drawCircle(color = lineColor, radius = 3.8.dp.toPx(), center = tip)
    }
}
