package ru.familybudget.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.R
import ru.familybudget.app.data.OpType
import ru.familybudget.app.logic.BudgetControl
import ru.familybudget.app.logic.BudgetPaceStatus
import ru.familybudget.app.logic.BudgetPeriod
import ru.familybudget.app.logic.Deposits
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.Game
import ru.familybudget.app.logic.Plans
import ru.familybudget.app.logic.TrophyTier
import ru.familybudget.app.logic.Verdict
import ru.familybudget.app.logic.delta
import java.time.LocalDate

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
        var budgetTxt by remember(settings.monthlyBudget) {
            mutableStateOf(if (settings.monthlyBudget > 0L) (settings.monthlyBudget / 100L).toString() else "")
        }
        var salTxt by remember(settings.monthlyIncome) {
            mutableStateOf(if (settings.monthlyIncome > 0L) (settings.monthlyIncome / 100L).toString() else "")
        }
        var allwTxt by remember(settings.fixedAllowance) {
            mutableStateOf(if (settings.fixedAllowance > 0L) (settings.fixedAllowance / 100L).toString() else "")
        }
        var bonusTxt by remember(settings.expectedBonus) {
            mutableStateOf(if (settings.expectedBonus > 0L) (settings.expectedBonus / 100L).toString() else "")
        }
        var newBillName by remember { mutableStateOf("") }
        var newBillAmt by remember { mutableStateOf("") }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showEditHeroDialog = false },
            title = { Text("Бюджет и обязательные") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MoneyField(salTxt, { salTxt = it }, "Зарплата без премий ($cur)")
                    MoneyField(allwTxt, { allwTxt = it }, "Пособие / доп. доход ($cur)")
                    MoneyField(budgetTxt, { budgetTxt = it }, "План трат (если без дохода) ($cur)")
                    MoneyField(bonusTxt, { bonusTxt = it }, "Ожидаемая премия ($cur)")

                    HorizontalDivider(color = Sheet.border().copy(alpha = 0.5f))
                    val mandSum = mandatory.sumOf { it.amountCents }
                    Text(
                        "Обязательные расходы: ${Fmt.money(mandSum, cur, false)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Вычитаются из дохода сразу, чтобы «Можно потратить» показывало чистые свободные деньги.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    mandatory.forEach { m ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${m.name} (${Fmt.money(m.amountCents, cur, false)})",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { vm.deleteMandatory(m) }) { Text("✕") }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.OutlinedTextField(
                            value = newBillName,
                            onValueChange = { newBillName = it },
                            placeholder = { Text("Название") },
                            singleLine = true,
                            modifier = Modifier.weight(1.3f)
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = newBillAmt,
                            onValueChange = { newBillAmt = it },
                            placeholder = { Text("Сумма") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    TextButton(
                        onClick = {
                            val cents = Fmt.parseCents(newBillAmt) ?: 0L
                            if (newBillName.isNotBlank() && cents > 0L) {
                                vm.saveMandatory(
                                    ru.familybudget.app.data.Mandatory(
                                        name = newBillName.trim(),
                                        day = 1,
                                        amountCents = cents,
                                        category = newBillName.trim()
                                    )
                                )
                                newBillName = ""
                                newBillAmt = ""
                            }
                        }
                    ) { Text("+ Добавить обязательный расход") }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val b = Fmt.parseCents(budgetTxt) ?: settings.monthlyBudget
                    val s = Fmt.parseCents(salTxt) ?: 0L
                    val a = Fmt.parseCents(allwTxt) ?: 0L
                    val e = Fmt.parseCents(bonusTxt) ?: 0L
                    vm.saveProfile(settings.userName, s, b)
                    vm.saveSalaryAndBonus(s, a, e, settings.bonusBase, settings.bonusPercent, settings.bonusDeductNdfl)
                    showEditHeroDialog = false
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { showEditHeroDialog = false }) { Text("Отмена") }
            }
        )
    }
    val expenseCats = remember(categories) { Plans.orderedExpenseCategories(categories) }
    val topCats = remember {
        listOf("Продукты", "Транспорт", "Прочие расходы", "Покупки", "Сплит и рассрочки")
    }
    if (showQuickExpense) {
        var quickCat by remember(quickPreselectedCat) {
            mutableStateOf(quickPreselectedCat ?: expenseCats.firstOrNull() ?: "Продукты")
        }
        var quickAmt by remember { mutableStateOf("") }
        var smartLine by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { showQuickExpense = false; quickPreselectedCat = null }) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("⚡ Быстрый расход", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showQuickExpense = false; quickPreselectedCat = null; vm.startNew(OpType.EXPENSE) }) {
                        Text("Подробно →")
                    }
                }
                TextField2(
                    value = smartLine,
                    onChange = { raw ->
                        smartLine = raw
                        val numMatch = Regex("""(\d+(?:[.,]\d{1,2})?)""").find(raw)
                        if (numMatch != null) {
                            quickAmt = numMatch.groupValues[1]
                        }
                        val wordPart = raw.replace(Regex("""\d+(?:[.,]\d{1,2})?"""), "").trim().lowercase()
                        if (wordPart.length >= 2) {
                            val matched = expenseCats.firstOrNull { it.lowercase().contains(wordPart) }
                            if (matched != null) quickCat = matched
                        }
                    },
                    label = "Быстрая строка (напр. продукты 1450)"
                )
                MoneyField(quickAmt, { quickAmt = it }, "Сумма ($cur)")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(200L, 500L, 1_000L, 2_000L, 5_000L).forEach { v ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                val curRub = (Fmt.parseCents(quickAmt) ?: 0L) / 100L
                                quickAmt = (curRub + v).toString()
                            },
                            label = { Text("+${v}") }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    expenseCats.take(8).forEach { c ->
                        FilterChip(
                            selected = quickCat == c,
                            onClick = { quickCat = c },
                            label = { Text(c) }
                        )
                    }
                }
                Button(
                    onClick = {
                        val cents = Fmt.parseCents(quickAmt) ?: 0L
                        if (cents > 0L) {
                            vm.quickAddExpense(cents, quickCat)
                            showQuickExpense = false
                        }
                    },
                    enabled = (Fmt.parseCents(quickAmt) ?: 0L) > 0L,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Записать (+10 XP)", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
    val ym = vm.month
    val today = remember { LocalDate.now() }

    val md = remember(ops, accounts, mandatory, plans, categories, settings, ym) {
        Plans.monthData(ops, accounts, mandatory, plans, categories, settings, ym, today)
    }
    val prevExpense = remember(ops, ym) {
        ru.familybudget.app.logic.Stats.opsInMonth(ops, ym.minusMonths(1))
            .filter { it.type == OpType.EXPENSE }
            .sumOf { it.amountCents }
    }
    val game = remember(ops, plans, mandatory) { Game.compute(ops, plans, mandatory, today) }
    val balance = remember(accounts, ops) { accounts.sumOf { it.initialCents } + ops.sumOf { it.delta() } }
    val depositInfos = remember(deposits, interest) { deposits.map { Deposits.info(it, interest) } }
    val savings = remember(depositInfos) { depositInfos.sumOf { it.balance } }
    val expectedInterest = remember(depositInfos, settings.excludeInterestFromIncome) {
        if (settings.excludeInterestFromIncome) 0L else depositInfos.sumOf { it.expectedMonthly }
    }
    val recentOps = remember(md.ops) {
        md.ops.sortedWith(compareByDescending<ru.familybudget.app.data.Operation> { it.date }.thenByDescending { it.id }).take(5)
    }

    val f = md.forecast
    val incomeColor = AppColors.income()
    val expenseColor = AppColors.expense()
    val warnColor = AppColors.warning()
    val savingsColor = AppColors.savings()
    val todayDay = today.toEpochDay()
    val paidCount = mandatory.count { it.id in md.paid }
    val canPlan = !f.isPast

    val tip = remember(md, f, savings, cur) {
        when {
            !md.hasPlan && canPlan -> "Составьте план на месяц — так приложение сможет точно подсказывать, сколько безопасно тратить каждый день."
            f.isCurrent && f.verdict == Verdict.BAD -> "Темп трат выше плана. Попробуйте держаться в пределах ${Fmt.money(f.safeDaily, cur, false)} в день, чтобы вернуться в бюджет."
            f.isCurrent && f.verdict == Verdict.WARN -> "Расходы близки к границе плана. Проверьте необязательные покупки на ближайшие дни."
            f.isCurrent && md.summary.mandatoryUnpaid > 0 -> "В этом месяце остались неоплаченные обязательные платежи на ${Fmt.money(md.summary.mandatoryUnpaid, cur, false)}."
            savings == 0L && md.summary.closing > 0 -> "У вас есть свободный остаток. Даже небольшая сумма на накопительном счёте создаёт финансовую подушку."
            f.isCurrent && f.verdict == Verdict.GOOD -> "Отличный темп! Вы уверенно укладываетесь в бюджет и можете спокойно тратить до ${Fmt.money(f.safeDaily, cur, false)} в день."
            else -> "Записывайте покупки сразу — это занимает пару секунд и помогает видеть реальную картину месяца."
        }
    }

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
        // 1. Компактная шапка: приветствие сверху, ниже в один уровень капсула уровня + Суммы + Облако
        item {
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
            }
        }

        // 2. Главная карточка контроля бюджета (единая логика BudgetControl)
        item(key = "hero_balance") {
            val snap = remember(md, settings, today) { BudgetControl.compute(md, settings, today) }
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
                    title = { Text("Как считается лимит") },
                    text = { Text(hintText, style = MaterialTheme.typography.bodyMedium) },
                    confirmButton = {
                        TextButton(onClick = { limitHint = null }) { Text("Понятно") }
                    }
                )
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.Transparent,
                border = BorderStroke(1.4.dp, Sheet.glassBorderBrush()),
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
                    if (f.cumulative.size >= 2 && snap.spentMonth > 0) {
                        HeroSpendingSparkline(
                            points = f.cumulative,
                            lineColor = Color(0xFF6EE7B7).copy(alpha = 0.25f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .align(Alignment.BottomCenter)
                        )
                    }
                Column(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (snap.monthlyLimit > 0L) "Можно потратить" else "План на месяц",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = statusColor.copy(alpha = 0.2f),
                            border = BorderStroke(0.8.dp, statusColor.copy(alpha = 0.5f))
                        ) {
                            Text(
                                snap.status.badge,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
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
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (snap.monthlyLimit > 0L && snap.remainingMonth < 0L) Color(0xFFFCA5A5) else Color.White
                        )
                        Text(
                            "✏️",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.75f)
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
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                            color = statusColor,
                            trackColor = Color.White.copy(alpha = 0.2f)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Использовано ${BudgetControl.formatPercent(snap.usedPercent)} · Осталось ${BudgetControl.formatPercent(snap.leftPercent)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                            if (snap.mandatoryTotal > 0L) {
                                Text(
                                    "Обязательные отложены: ${money(snap.mandatoryTotal, false)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.72f)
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
                                        limitHint = "Дневной ориентир = Остаток на начало дня (${money(snap.remainingMonth + snap.spentToday, false)}) ÷ ${snap.daysLeft} дн. до конца месяца (включая сегодня).\n\nОбязательные платежи (${money(snap.mandatoryTotal, false)}) уже отложены отдельно и не уменьшают этот лимит."
                                    }
                                    .padding(vertical = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    "Можно в день (${snap.daysLeft} дн.) ⓘ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                                Text(
                                    money(snap.dailyLimit, false),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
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
                                        Text("Доступно", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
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

                    val plannedIncome = settings.monthlyIncome + settings.fixedAllowance
                    val monthTotalIncome = maxOf(plannedIncome, md.summary.income)
                    if (monthTotalIncome > 0L || settings.expectedBonus > 0L) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = Color.White.copy(alpha = 0.18f)
                        )
                        if (monthTotalIncome > 0L) {
                            Text(
                                "Общий доход в этом месяце: ${money(monthTotalIncome, false)}",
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

        // 3. Практичные быстрые кнопки-капсулы в стиле Liquid Glass
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
            }
        }

        // 2б. Плавно всплывающий совет при открытии приложения: сколько тратить, чтобы выйти в плюс
        item(key = "plus_strategy_advice") {
            val snap = remember(md, settings, today) { BudgetControl.compute(md, settings, today) }
            val advices = remember(snap, cur) { BudgetControl.buildPlusAdvices(snap, cur) }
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
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    advice.strategy,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (advices.size > 1) {
                                    Text(
                                        "· нажми для другой (${(strategyIdx % advices.size) + 1}/${advices.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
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
                        Text(
                            "✕",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier
                                .clickable { dismissed = true }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // 2а. Структура свободных расходов (свёрнута по умолчанию в 1 строчку) + Прогноз
        item(key = "spending_structure_and_forecast") {
            val snap = remember(md, settings, today) { BudgetControl.compute(md, settings, today) }
            var expanded by remember { mutableStateOf(false) }
            var selectedPeriod by remember { mutableStateOf(BudgetPeriod.MONTH) }
            val (periodTotal, shares) = remember(md.ops, selectedPeriod, today) {
                BudgetControl.categoryBreakdown(md.ops, selectedPeriod, today)
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.2.dp, Sheet.glassBorderBrush()),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { expanded = !expanded }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Структура расходов",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                money(periodTotal, false),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = AppColors.expense()
                            )
                            Text(
                                if (expanded) "▴" else "▾",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(visible = expanded) {
                        Column(
                            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(BudgetPeriod.MONTH, BudgetPeriod.WEEK, BudgetPeriod.TODAY).forEach { p ->
                                    val sel = selectedPeriod == p
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent,
                                        border = BorderStroke(
                                            1.dp,
                                            if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(50))
                                            .clickable { selectedPeriod = p }
                                    ) {
                                        Text(
                                            p.label,
                                            modifier = Modifier.padding(vertical = 6.dp),
                                            textAlign = TextAlign.Center,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                            color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            if (shares.isEmpty()) {
                                Text(
                                    "За период «${selectedPeriod.label}» свободных трат пока нет.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    shares.forEach { cat ->
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    cat.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    "${money(cat.spentCents, false)} · ${BudgetControl.formatPercent(cat.percent)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            LinearProgressIndicator(
                                                progress = { (cat.percent / 100.0).toFloat().coerceIn(0f, 1f) },
                                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                                color = MaterialTheme.colorScheme.primary,
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = Sheet.border().copy(alpha = 0.5f))

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Прогноз до конца месяца", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                if (!snap.hasEnoughDataForForecast) {
                                    Text(
                                        "Недостаточно данных для точного прогноза — появится после 3 дней учёта расходов.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text("В среднем/день", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(money(snap.avgPerDay, false), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text("Прогноз трат", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(money(snap.projectedMonth, false), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        }
                                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text(
                                                if (snap.projectedRemaining >= 0L) "Остаток" else "Превышение",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                if (snap.projectedRemaining >= 0L) money(snap.projectedRemaining, false)
                                                else "+${money(-snap.projectedRemaining, false)}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (snap.projectedRemaining >= 0L) AppColors.income() else AppColors.expense()
                                            )
                                        }
                                    }
                                    Text(
                                        "Ориентировочный расчёт по текущему темпу — не является гарантированным результатом.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2б. Объединённый блок: Таймлайн и обязательные платежи месяца (сворачиваемый)
        if (mandatory.isNotEmpty() || depositInfos.isNotEmpty()) {
            item(key = "timeline_and_bills") {
                val billsOpen = settings.homeBillsExpanded
                val paidBillsCount = mandatory.count { it.id in md.paid }
                val allBills = remember(mandatory, md.paid) {
                    mandatory.sortedBy { it.day }
                }
                val interestEvents = remember(depositInfos) {
                    depositInfos.filter { it.expectedMonthly > 0L }.take(3)
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = Sheet.glass(),
                    border = BorderStroke(1.dp, Sheet.glassBorderBrush())
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { vm.setHomeBillsExpanded(!billsOpen) },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (mandatory.isNotEmpty()) "Платежи в этом месяце ($paidBillsCount/${mandatory.size})"
                                    else "Календарь платежей",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (mandatory.isNotEmpty()) {
                                    Text(
                                        if (md.summary.mandatoryUnpaid > 0) "Осталось оплатить: ${Fmt.money(md.summary.mandatoryUnpaid, cur, false)}"
                                        else "Все платежи оплачены ✅",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (md.summary.mandatoryUnpaid > 0) AppColors.warning() else incomeColor
                                    )
                                }
                            }
                            Text(
                                if (billsOpen) "Свернуть ▴" else "Развернуть ▾",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        androidx.compose.animation.AnimatedVisibility(visible = billsOpen) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                allBills.forEach { m ->
                                    val isPaid = m.id in md.paid
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { vm.toggleMandatory(m, ym, !isPaid) }
                                            .padding(vertical = 4.dp, horizontal = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.CheckBadge,
                                                contentDescription = if (isPaid) "Оплачено" else "Не оплачено",
                                                tint = if (isPaid) incomeColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                "${m.day}-го",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isPaid) incomeColor else MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                m.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (isPaid) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            "−${money(m.amountCents, false)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isPaid) MaterialTheme.colorScheme.onSurfaceVariant else expenseColor
                                        )
                                    }
                                }
                                interestEvents.forEach { info ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "${info.deposit.payoutDay}-го 📈 % «${info.deposit.name}» (${if (info.deposit.compound) "на счёт" else "в доход"})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "+${money(info.expectedMonthly, false)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = incomeColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Статус бюджета и прогресс плана (единый источник BudgetControl — 100% совпадает с «Можно потратить»)
        item(key = "budget_forecast_card") {
            val snap = remember(md, settings, today) { BudgetControl.compute(md, settings, today) }
            var expanded by remember { mutableStateOf(false) }
            val tone = when (snap.status) {
                BudgetPaceStatus.ON_TRACK -> Tone.INCOME
                BudgetPaceStatus.ABOVE_PACE, BudgetPaceStatus.RISK -> Tone.WARN
                BudgetPaceStatus.EXCEEDED -> Tone.EXPENSE
                BudgetPaceStatus.NO_BUDGET -> Tone.NEUTRAL
            }
            val title = when {
                f.isPast -> "Итоги месяца"
                !f.isCurrent -> "План по тратам"
                snap.status == BudgetPaceStatus.ON_TRACK -> "Всё по плану"
                snap.status == BudgetPaceStatus.ABOVE_PACE -> "Близко к лимиту"
                snap.status == BudgetPaceStatus.RISK -> "Риск превышения"
                snap.status == BudgetPaceStatus.EXCEEDED -> "Бюджет превышен"
                else -> "Прогноз месяца"
            }
            val mandatoryPaid = (md.summary.mandatoryTotal - md.summary.mandatoryUnpaid).coerceAtLeast(0L)
            val freeSpent = snap.spentMonth

            Banner(title, tone) {
                Column(
                    modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (snap.monthlyLimit > 0L) {
                        val fraction = (snap.usedPercent / 100.0).toFloat().coerceIn(0f, 1f)
                        val animatedFraction by animateFloatAsState(
                            targetValue = fraction,
                            animationSpec = tween(450),
                            label = "budgetProgress"
                        )
                        val leftPct = snap.leftPercent.toInt().coerceIn(0, 100)
                        val over = snap.remainingMonth < 0L
                        val leftAmount = snap.remainingMonth
                        val ringColor = if (over) expenseColor else MaterialTheme.colorScheme.primary
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                                    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
                                        width = 7.dp.toPx(),
                                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                                    )
                                    drawArc(
                                        color = Color.White.copy(alpha = 0.35f),
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = stroke
                                    )
                                    drawArc(
                                        color = ringColor,
                                        startAngle = -90f,
                                        sweepAngle = 360f * animatedFraction,
                                        useCenter = false,
                                        style = stroke
                                    )
                                }
                                Text(
                                    "${leftPct}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (over) expenseColor else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    if (over) "Перерасход плана: ${Fmt.money(-leftAmount, cur, false)}"
                                    else "Осталось по плану: ${Fmt.money(leftAmount, cur, false)}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (over) expenseColor else incomeColor
                                )
                                Text(
                                    "Потрачено ${Fmt.money(snap.spentMonth, cur, false)} из ${Fmt.money(snap.monthlyLimit, cur, false)} (${BudgetControl.formatPercent(snap.usedPercent)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val freeOverPlan = settings.monthlyIncome - md.budget
                                if (settings.monthlyIncome > 0 && freeOverPlan > 0) {
                                    Text(
                                        "Сверх плана (от дохода): +${Fmt.money(freeOverPlan, cur, false)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        KeyValueRow("Потрачено за месяц", Fmt.money(md.summary.expense, cur, false))
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (f.isPast) "Итог месяца" else "Прогноз: ${Fmt.money(f.projectedExpense, cur, false)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            if (expanded) "Свернуть ▴" else "Подробнее ▾",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    androidx.compose.animation.AnimatedVisibility(visible = expanded) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HorizontalDivider(color = Sheet.border().copy(alpha = 0.4f))
                            if (md.summary.mandatoryTotal > 0L) {
                                KeyValueRow(
                                    "Обязательные платежи",
                                    "${Fmt.money(mandatoryPaid, cur, false)} из ${Fmt.money(md.summary.mandatoryTotal, cur, false)}"
                                )
                                if (md.summary.mandatoryUnpaid > 0L) {
                                    KeyValueRow(
                                        "Ещё к оплате",
                                        Fmt.money(md.summary.mandatoryUnpaid, cur, false),
                                        AppColors.warning()
                                    )
                                }
                            }
                            KeyValueRow("Свободные траты", Fmt.money(freeSpent, cur, false))
                            if (!f.isPast) {
                                KeyValueRow(
                                    "Потратим к концу месяца",
                                    Fmt.money(f.projectedExpense, cur, false) + if (md.budget > 0) " из ${Fmt.money(md.budget, cur, false)}" else ""
                                )
                                if (f.isCurrent) {
                                    KeyValueRow(
                                        "Останется к концу месяца",
                                        Fmt.money(f.projectedBalance, cur, false),
                                        if (f.projectedBalance >= 0) incomeColor else expenseColor
                                    )
                                    if (!f.reliable) {
                                        HelpText("В начале месяца прогноз ориентировочный — через пару дней он станет точнее.")
                                    }
                                }
                            }
                            if (prevExpense > 0L) {
                                KeyValueRow("В прошлом месяце", Fmt.money(prevExpense, cur, false))
                            }
                        }
                    }
                }
            }
        }

        // 2в. Отдельный блок «Счета и накопления» (Карты + Вклады + Накопительные с ручной корректировкой)
        item(key = "accounts_and_savings_card") {
            var showAdjustDialog by remember { mutableStateOf(false) }
            val accBalances = remember(accounts, ops) {
                accounts.map { it to ru.familybudget.app.logic.Stats.accountBalance(it, ops) }
            }
            val cardsTotal = accBalances.sumOf { it.second }
            val depositsOnlyTotal = depositInfos.filter { !it.deposit.kind.startsWith("Накопительный") }.sumOf { it.balance }
            val savingsAccTotal = depositInfos.filter { it.deposit.kind.startsWith("Накопительный") }.sumOf { it.balance }
            val grandTotal = cardsTotal + savings

            if (showAdjustDialog) {
                val accInputs = remember(showAdjustDialog) {
                    mutableStateMapOf<Long, String>().apply {
                        accBalances.forEach { (acc, bal) ->
                            put(acc.id, (bal / 100L).toString())
                        }
                    }
                }
                val depInputs = remember(showAdjustDialog) {
                    mutableStateMapOf<Long, String>().apply {
                        depositInfos.forEach { info ->
                            put(info.deposit.id, (info.balance / 100L).toString())
                        }
                    }
                }
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { showAdjustDialog = false },
                    title = { Text("Скорректировать счета") },
                    text = {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (accBalances.isNotEmpty()) {
                                Text("Карты и наличные", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                accBalances.forEach { (acc, _) ->
                                    MoneyField(
                                        value = accInputs[acc.id].orEmpty(),
                                        onChange = { accInputs[acc.id] = it },
                                        label = "${acc.name} ($cur)"
                                    )
                                }
                            }
                            if (depositInfos.isNotEmpty()) {
                                Text("Вклады и накопительные", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                depositInfos.forEach { info ->
                                    MoneyField(
                                        value = depInputs[info.deposit.id].orEmpty(),
                                        onChange = { depInputs[info.deposit.id] = it },
                                        label = "${info.deposit.name} ($cur)"
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            accBalances.forEach { (acc, curBal) ->
                                val target = Fmt.parseCents(accInputs[acc.id].orEmpty())
                                if (target != null && target != curBal) {
                                    val deltaOps = curBal - acc.initialCents
                                    vm.saveAccount(acc.copy(initialCents = target - deltaOps), acc.name)
                                }
                            }
                            depositInfos.forEach { info ->
                                val target = Fmt.parseCents(depInputs[info.deposit.id].orEmpty())
                                if (target != null && target != info.balance) {
                                    vm.saveDeposit(info.deposit, target)
                                }
                            }
                            showAdjustDialog = false
                        }) { Text("Сохранить") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAdjustDialog = false }) { Text("Отмена") }
                    }
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = Sheet.glass(),
                border = BorderStroke(1.dp, Sheet.glassBorderBrush())
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "Мои деньги",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Всего: ${money(grandTotal, false)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = incomeColor
                            )
                        }
                        TextButton(onClick = { showAdjustDialog = true }) {
                            Text("✏️ Изменить")
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("💳 Карты и наличные", style = MaterialTheme.typography.bodyMedium)
                        Text(money(cardsTotal, false), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                    if (depositsOnlyTotal > 0L) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("🏦 Вклады", style = MaterialTheme.typography.bodyMedium)
                            Text(money(depositsOnlyTotal, false), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (savingsAccTotal > 0L) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("💰 Накопительные счета", style = MaterialTheme.typography.bodyMedium)
                            Text(money(savingsAccTotal, false), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // 3.5. Умные кнопки частых категорий (1А: 1 тап → сразу ввод суммы)
        if (topCats.isNotEmpty()) {
            item {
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

        // 3.6. Компактные «Квесты дня» (сворачиваемые, без визуального шума) + «День без трат»
        item(key = "daily_quests") {
            val todayIso = today.toString()
            val todayOps = remember(ops, todayDay) { ops.filter { it.date == todayDay } }
            val todayExpense = remember(todayOps) {
                todayOps.filter { it.type == OpType.EXPENSE }.sumOf { it.amountCents }
            }
            val markedNoSpend = todayIso in settings.noSpendDays
            val isEvening = remember { java.time.LocalTime.now().hour >= 18 }
            val q1Done = todayOps.isNotEmpty() || markedNoSpend
            val q2Done = q1Done && (f.safeDaily <= 0L || todayExpense <= f.safeDaily)
            val q3Done = mandatory.isEmpty() || paidCount >= mandatory.size
            val doneCount = listOf(q1Done, q2Done, q3Done).count { it }
            val leftCount = 3 - doneCount
            val questsOpen = settings.homeQuestsExpanded

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.1.dp, Sheet.glassBorderBrush())
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.setHomeQuestsExpanded(!questsOpen) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "🎯 Задания дня ($doneCount/3)" + if (doneCount == 3) " · ✅" else "",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                if (leftCount == 0) "Все задания выполнены" else "Выполнено $doneCount · осталось $leftCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val questProgress by androidx.compose.animation.core.animateFloatAsState(
                                targetValue = doneCount / 3f,
                                animationSpec = androidx.compose.animation.core.spring(
                                    dampingRatio = 0.85f,
                                    stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                                ),
                                label = "questProgress"
                            )
                            LinearProgressIndicator(
                                progress = { questProgress },
                                modifier = Modifier.fillMaxWidth(0.82f).height(5.dp).clip(RoundedCornerShape(3.dp)),
                                color = if (doneCount == 3) incomeColor else savingsColor
                            )
                        }
                        Text(
                            if (questsOpen) "Свернуть ▴" else "Развернуть ▾",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    androidx.compose.animation.AnimatedVisibility(visible = questsOpen) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            QuestRow(q1Done, "Записать операцию или день без трат", "+15 XP", null) {}
                            QuestRow(q2Done, "Уложиться в дневной лимит", "+25 XP", null) {}
                            QuestRow(q3Done, "Отметить обязательные платежи", "+10 XP", null) {}
                            if (todayExpense == 0L && !markedNoSpend) {
                                OutlinedButton(
                                    onClick = { vm.markNoSpendToday() },
                                    enabled = isEvening,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        if (isEvening) "Сегодня без трат (+20 XP)"
                                        else "«День без трат» откроется после 18:00"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3.7. Компактный виджет «💳 Рассрочки и сплит» (как кредит: долг, дата платежа, комментарий)
        item(key = "installments") {
            var editInstallment by remember { mutableStateOf<ru.familybudget.app.data.InstallmentItem?>(null) }
            var showInstallmentDialog by remember { mutableStateOf(false) }
            val installments = settings.installments
            val totalRemaining = installments.sumOf { (it.totalDebtCents - it.paidCents).coerceAtLeast(0L) }

            if (showInstallmentDialog) {
                val curItem = editInstallment
                var title by remember(curItem) { mutableStateOf(curItem?.title.orEmpty()) }
                var debt by remember(curItem) {
                    val v = curItem?.let { (it.totalDebtCents - it.paidCents).coerceAtLeast(0L) } ?: 0L
                    mutableStateOf(if (v > 0L) Fmt.plain(v) else "")
                }
                var monthly by remember(curItem) {
                    val v = curItem?.monthlyPaymentCents ?: 0L
                    mutableStateOf(if (v > 0L) Fmt.plain(v) else "")
                }
                var payDay by remember(curItem) { mutableStateOf((curItem?.paymentDay ?: 10).toString()) }
                var paymentsCountText by remember(curItem) {
                    val c = curItem?.paymentsCount ?: 0
                    mutableStateOf(if (c > 0) c.toString() else "")
                }
                var endMonth by remember(curItem) { mutableStateOf(curItem?.endMonth.orEmpty()) }
                var linkToMandatory by remember(curItem) { mutableStateOf(curItem?.linkToMandatory ?: false) }
                var comment by remember(curItem) { mutableStateOf(curItem?.comment.orEmpty()) }
                val debtCents = Fmt.parseCents(debt) ?: 0L
                val monthlyCents = Fmt.parseCents(monthly) ?: 0L
                val dayNum = payDay.toIntOrNull()?.coerceIn(1, 31) ?: 10
                val pCount = paymentsCountText.toIntOrNull()?.coerceAtLeast(0) ?: 0
                val validEndMonth = endMonth.isBlank() || endMonth.trim().matches(Regex("^\\d{4}-\\d{2}$"))

                FormDialog(
                    title = if (curItem == null) "Новая рассрочка / сплит" else "Рассрочка / сплит",
                    onDismiss = { showInstallmentDialog = false; editInstallment = null },
                    confirmEnabled = title.isNotBlank() && debtCents > 0L && validEndMonth,
                    onConfirm = {
                        vm.saveInstallment(
                            ru.familybudget.app.data.InstallmentItem(
                                id = curItem?.id ?: 0L,
                                title = title.trim(),
                                totalDebtCents = debtCents,
                                paidCents = 0L,
                                monthlyPaymentCents = monthlyCents,
                                paymentDay = dayNum,
                                comment = comment.trim(),
                                paymentsCount = pCount,
                                endMonth = endMonth.trim(),
                                linkToMandatory = linkToMandatory
                            )
                        )
                        showInstallmentDialog = false
                        editInstallment = null
                    },
                    onDelete = if (curItem != null) ({
                        vm.deleteInstallment(curItem.id)
                        showInstallmentDialog = false
                        editInstallment = null
                    }) else null
                ) {
                    TextField2(title, { title = it }, "Название (напр. Яндекс Сплит, iPhone)")
                    MoneyField(debt, { debt = it }, "Остаток долга, $cur")
                    MoneyField(monthly, { monthly = it }, "Платёж в месяц, $cur")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        androidx.compose.material3.OutlinedTextField(
                            value = payDay,
                            onValueChange = { if (it.length <= 2 && it.all { ch -> ch.isDigit() }) payDay = it },
                            label = { Text("Число (1–31)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = paymentsCountText,
                            onValueChange = { v ->
                                if (v.length <= 3 && v.all { ch -> ch.isDigit() }) {
                                    paymentsCountText = v
                                    val n = v.toIntOrNull()
                                    if (n != null && n > 0) {
                                        endMonth = java.time.YearMonth.now().plusMonths((n - 1).toLong()).toString()
                                    }
                                }
                            },
                            label = { Text("Кол-во платежей") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    TextField2(endMonth, { endMonth = it }, "Дата окончания (ГГГГ-ММ)")
                    Row(
                        Modifier.fillMaxWidth().clickable { linkToMandatory = !linkToMandatory }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(checked = linkToMandatory, onCheckedChange = { linkToMandatory = it })
                        Column(Modifier.weight(1f)) {
                            Text("Добавить в обязательные платежи", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                "Появится в «Платежах в этом месяце» с галочкой и в «Всё по плану»",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TextField2(comment, { comment = it }, "Комментарий (опционально)", singleLine = false)
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CategoryBadge("Сплит и рассрочки", settings.categoryIcons, size = 30.dp)
                            Column {
                                Text("Рассрочки и сплит", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (installments.isEmpty()) "Добавьте рассрочку или сплит"
                                    else "Остаток долга: ${money(totalRemaining, false)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(onClick = { editInstallment = null; showInstallmentDialog = true }) {
                            Text("+ Добавить")
                        }
                    }
                    installments.sortedBy { it.paymentDay }.forEach { inst ->
                        val rem = (inst.totalDebtCents - inst.paidCents).coerceAtLeast(0L)
                        val progress = if (inst.totalDebtCents > 0L) (inst.paidCents.toFloat() / inst.totalDebtCents).coerceIn(0f, 1f) else 0f
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable { editInstallment = inst; showInstallmentDialog = true }
                                .padding(vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(inst.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                    val sub = buildString {
                                        append("до ${inst.paymentDay} числа")
                                        if (inst.monthlyPaymentCents > 0L) append(" · ${money(inst.monthlyPaymentCents, false)}/мес")
                                        if (inst.endMonth.isNotBlank()) append(" · до ${inst.endMonth}")
                                        if (inst.comment.isNotBlank()) append(" · ${inst.comment}")
                                    }
                                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(money(rem, false), fontWeight = FontWeight.Bold, color = if (rem == 0L) incomeColor else warnColor)
                                    if (rem > 0L && inst.monthlyPaymentCents > 0L) {
                                        Button(
                                            onClick = { vm.payInstallment(inst.id, inst.monthlyPaymentCents) },
                                            shape = RoundedCornerShape(50),
                                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                                containerColor = Color(0xFFD97706),
                                                contentColor = Color.White
                                            ),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                                        ) { Text("Оплатить", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false) }
                                    }
                                }
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                color = if (rem == 0L) incomeColor else warnColor
                            )
                        }
                    }
                }
            }
        }

        // 4. Переключатель месяца + Сводка (Доходы / Расходы / Остаток)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Сводка за ${Fmt.monthTitle(ym).lowercase()}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                MonthSwitcher(Fmt.monthTitle(ym), onPrev = { vm.shiftMonth(-1) }, onNext = { vm.shiftMonth(1) })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("↓ Доходы", Fmt.money(md.summary.income, cur, false), Modifier.weight(1f), Tone.INCOME)
                    StatCard("↑ Расходы", Fmt.money(md.summary.expense, cur, false), Modifier.weight(1f), Tone.EXPENSE)
                    StatCard("⚖️ Остаток", Fmt.money(md.summary.closing, cur, false), Modifier.weight(1f))
                }
            }
        }

        // 6. Последние операции (подняты выше для быстрого доступа)
        item {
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
                                sign + Fmt.money(op.amountCents, cur, false),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = amountColor
                            )
                        }
                    }
                }
            }
        }

        // (Обязательные платежи объединены с блоком «Таймлайн и платежи» выше)

        // 8. График трат по дням (в стиле «Матовое стекло» встроен фоном в карточку баланса)
        if (!isModernStyle && (f.isCurrent || f.isPast) && f.spent > 0) {
            item {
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

        // 9. Краткая сводка по накоплениям
        if (depositInfos.isNotEmpty()) {
            item {
                Section("Накопления и вклады") {
                    KeyValueRow("Общая сумма накоплений", Fmt.money(savings, cur, false), savingsColor)
                    KeyValueRow("Ожидаемые проценты за месяц", "+" + Fmt.money(expectedInterest, cur, false), incomeColor)
                }
            }
        }

        // 10. Полезная финансовая подсказка и совет дня
        item {
            var tipIdx by remember { mutableIntStateOf(0) }
            val extraTips = remember {
                listOf(
                    "Переводите 10% от любого дохода в накопления в тот же день — привычка работает лучше силы воли.",
                    "Правило 24 часов: отложите спонтанную покупку на сутки — часто оказывается, что она не так уж нужна.",
                    "Раз в неделю заглядывайте в «Траты»: 2 минуты анализа экономят до 15% месячного бюджета.",
                    "Финансовая подушка на 3 месяца расходов даёт спокойствие при любых неожиданных ситуациях.",
                    "Поддерживайте серию дней: ежедневная запись трат занимает 10 секунд и приносит +10 XP.",
                    "Правило 24 часов: перед покупкой на маркетплейсе подождите сутки — 60% импульсивных трат отпадают сами.",
                    "Переводите 10% от каждого дохода в финансовую подушку сразу в день зарплаты, пока деньги не разошлись.",
                    "День без трат — лучший тренажёр дисциплины: нажмите «🧘 Сегодня без трат» в квестах дня и получите +20 XP.",
                    "Проверяйте активные подписки раз в месяц: часто 2–3 ненужные подписки съедают 1 500–3 000 ₽.",
                    "Отмечайте рассрочки и сплит в виджете на Главной, чтобы видеть реальную нагрузку на бюджет.",
                    "Свободный остаток в конце месяца можно в 1 касание перенести в финансовую подушку в разделе «Накопления».",
                    "Используйте быструю строку вроде «продукты 1450» — так запись расхода занимает меньше 3 секунд.",
                    "Разделяйте крупные цели на этапы: когда видите прогресс-бар цели, копить гораздо проще и приятнее.",
                    "Сравнивайте траты текущего месяца с прошлым — даже небольшое снижение на 5% даёт заметный плюс за год."
                )
            }
            val shownTip = if (tipIdx == 0) tip else extraTips[(tipIdx - 1) % extraTips.size]
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { tipIdx = (tipIdx + 1) % (extraTips.size + 1) },
                shape = RoundedCornerShape(16.dp),
                color = AppColors.accentBlue(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (tipIdx == 0) "💡 Персональная подсказка" else "✨ Совет по финансам",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = { tipIdx = (tipIdx + 1) % (extraTips.size + 1) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("Другой совет", fontSize = 12.sp)
                        }
                    }
                    AnimatedContent(targetState = shownTip, label = "tipText") { text ->
                        Text(
                            text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // 11. Прогресс уровня, задания и достижения
        item {
            val animatedXp by animateFloatAsState(
                targetValue = game.progress,
                animationSpec = tween(450),
                label = "xpProgress"
            )
            Section("Задания и достижения · ${game.badges.count { it.unlocked }} из ${game.badges.size}") {
                LinearProgressIndicator(
                    progress = { animatedXp },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                )
                HelpText("⭐ ${game.xp} XP · ещё ${game.xpToNext} до уровня ${game.level + 1}")
                QuestRow(md.hasPlan, "План на месяц", "+100 XP", if (!md.hasPlan && canPlan) "Создать" else null) { vm.openPlan(ym) }
                QuestRow(ops.any { it.date == todayDay }, "Записать траты за сегодня", "+10 XP", "Добавить") { vm.startNew() }
                if (mandatory.isNotEmpty()) {
                    QuestRow(paidCount == mandatory.size, "Платежи оплачены: $paidCount из ${mandatory.size}", "+15 XP", null) {}
                }
                if (md.budget > 0) {
                    QuestRow(md.summary.expense <= md.budget, "Уложиться в план месяца", "🏅", null) {}
                }
                HorizontalDivider(color = Sheet.border().copy(alpha = 0.5f))
                // Сводка трофеев в стиле PS5: Платина / Золото / Серебро / Бронза
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        TrophyTier.PLATINUM,
                        TrophyTier.GOLD,
                        TrophyTier.SILVER,
                        TrophyTier.BRONZE
                    ).forEach { tier ->
                        val earned = game.badges.count { it.tier == tier && it.unlocked }
                        val total = game.badges.count { it.tier == tier }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Image(
                                painter = painterResource(trophyDrawable(tier)),
                                contentDescription = tier.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(22.dp).clip(CircleShape)
                            )
                            Text(
                                "$earned/$total",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                var selectedBadge by remember { mutableStateOf<ru.familybudget.app.logic.Badge?>(null) }
                selectedBadge?.let { b ->
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { selectedBadge = null },
                        icon = {
                            Image(
                                painter = painterResource(trophyDrawable(b.tier)),
                                contentDescription = b.tier.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .alpha(if (b.unlocked) 1f else 0.45f)
                            )
                        },
                        title = { Text(b.title, textAlign = TextAlign.Center) },
                        text = {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "${b.tier.label} · +${b.tier.xp} XP · " +
                                        if (b.unlocked) "✅ Получено" else "🔒 Не получено",
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (b.unlocked) incomeColor else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (b.hint.isNotBlank()) {
                                    Text(b.hint, textAlign = TextAlign.Center)
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { selectedBadge = null }) { Text("Отлично") }
                        }
                    )
                }
                var trophiesExpanded by remember { mutableStateOf(false) }
                Row(
                    Modifier.fillMaxWidth().clickable { trophiesExpanded = !trophiesExpanded },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Трофеи (${game.badges.count { it.unlocked }}/${game.badges.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        InfoHintIcon(
                            "Получайте бронзовые (+15 XP), серебряные (+30 XP), золотые (+90 XP) и платиновый (+300 XP) трофеи за ведение бюджета, серию дней и выполнение плана.",
                            title = "Система трофеев"
                        )
                    }
                    Text(
                        if (trophiesExpanded) "Свернуть ▴" else "Развернуть ▾",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                androidx.compose.animation.AnimatedVisibility(visible = trophiesExpanded) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val hasUnlockedPlatinum = remember(game.badges) {
                        game.badges.any { it.unlocked && it.tier == TrophyTier.PLATINUM }
                    }
                    val platScale: Float
                    val platGlowAlpha: Float
                    if (hasUnlockedPlatinum) {
                        val infiniteTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "platGlow")
                        platScale = infiniteTransition.animateFloat(
                            initialValue = 1.0f,
                            targetValue = 1.09f,
                            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                                animation = tween(1400, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                            ),
                            label = "platScale"
                        ).value
                        platGlowAlpha = infiniteTransition.animateFloat(
                            initialValue = 0.35f,
                            targetValue = 0.85f,
                            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                                animation = tween(1400, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                            ),
                            label = "platGlowAlpha"
                        ).value
                    } else {
                        platScale = 1.0f
                        platGlowAlpha = 0f
                    }
                    game.badges.chunked(3).forEach { rowBadges ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowBadges.forEach { b ->
                        val cardTone = when {
                            !b.unlocked -> Sheet.glass()
                            b.tier == TrophyTier.PLATINUM -> AppColors.accentBlue()
                            b.tier == TrophyTier.GOLD -> Sheet.tone(Tone.SAVINGS)
                            b.tier == TrophyTier.SILVER -> Sheet.glass()
                            else -> Sheet.tone(Tone.WARN)
                        }
                        val badgeBg = when (b.tier) {
                            TrophyTier.GOLD -> Color(0xFFFFD54F).copy(alpha = if (b.unlocked) 0.35f else 0.14f)
                            TrophyTier.SILVER -> Color(0xFFB0BEC5).copy(alpha = if (b.unlocked) 0.38f else 0.14f)
                            TrophyTier.BRONZE -> Color(0xFFD78852).copy(alpha = if (b.unlocked) 0.32f else 0.14f)
                            TrophyTier.PLATINUM -> Color(0xFF4FC3F7).copy(alpha = platGlowAlpha)
                        }
                        Surface(
                            modifier = Modifier.weight(1f).height(132.dp).clickable { selectedBadge = b },
                            shape = RoundedCornerShape(16.dp),
                            color = cardTone,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(
                                if (b.tier == TrophyTier.PLATINUM) 1.6.dp else 1.dp,
                                if (b.tier == TrophyTier.PLATINUM) {
                                    androidx.compose.ui.graphics.SolidColor(Color(0xFF81D4FA).copy(alpha = platGlowAlpha))
                                } else {
                                    Sheet.glassBorderBrush()
                                }
                            )
                        ) {
                            Column(
                                Modifier.fillMaxSize().padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                if (b.tier == TrophyTier.PLATINUM) {
                                    // Платиновый трофей: ТОЛЬКО яркий анимированный кубок с сиянием
                                    Box(
                                        modifier = Modifier.size(50.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .graphicsLayer {
                                                    scaleX = platScale
                                                    scaleY = platScale
                                                },
                                            shape = CircleShape,
                                            color = badgeBg
                                        ) {}
                                        Image(
                                            painter = painterResource(R.drawable.trophy_platinum),
                                            contentDescription = b.tier.label,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .graphicsLayer {
                                                    scaleX = platScale
                                                    scaleY = platScale
                                                }
                                                .alpha(if (b.unlocked) 1f else 0.72f)
                                        )
                                    }
                                } else {
                                    // Уникальная иконка достижения в стиле PS5 + значок кубка (Бронза/Серебро/Золото)
                                    Box(
                                        modifier = Modifier.size(50.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            modifier = Modifier.size(44.dp),
                                            shape = CircleShape,
                                            color = badgeBg,
                                            border = BorderStroke(1.dp, Sheet.glassBorderBrush())
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                OrigamiTrophyIcon(
                                                    title = b.title,
                                                    unlocked = b.unlocked,
                                                    modifier = Modifier.size(28.dp)
                                                )
                                            }
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .align(Alignment.BottomEnd),
                                            shape = CircleShape,
                                            color = Sheet.glass(),
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                            border = BorderStroke(0.8.dp, Sheet.glassBorderBrush())
                                        ) {
                                            Image(
                                                painter = painterResource(trophyDrawable(b.tier)),
                                                contentDescription = b.tier.label,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(CircleShape)
                                                    .alpha(if (b.unlocked) 1f else 0.45f)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    b.title,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (b.unlocked) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (b.unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "+${b.tier.xp} XP",
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                            }
                            repeat(3 - rowBadges.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                }
            }
        }
    }
    }
}

private fun trophyDrawable(tier: TrophyTier): Int = when (tier) {
    TrophyTier.PLATINUM -> R.drawable.trophy_platinum
    TrophyTier.GOLD -> R.drawable.trophy_gold
    TrophyTier.SILVER -> R.drawable.trophy_silver
    TrophyTier.BRONZE -> R.drawable.trophy_bronze
}

private fun levelDrawable(level: Int): Int = when {
    level >= 7 -> R.drawable.level_platinum
    level >= 5 -> R.drawable.level_gold
    level >= 3 -> R.drawable.level_silver
    else -> R.drawable.level_bronze
}

@Composable
private fun QuestRow(done: Boolean, title: String, reward: String, action: String?, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = AppIcons.CheckBadge,
            contentDescription = if (done) "Выполнено" else "Не выполнено",
            tint = if (done) AppColors.income() else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(22.dp)
        )
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
        )
        if (!done && action != null) {
            Button(onClick = onAction, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)) { Text(action, fontSize = 12.sp) }
        } else {
            Text(reward, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
