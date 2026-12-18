package ru.familybudget.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.data.Deposit
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.SavingsGoal
import ru.familybudget.app.logic.Deposits
import ru.familybudget.app.logic.BudgetControl
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.Stats
import java.time.YearMonth
import java.util.Locale

/** Страница «Вклады и накопления»: список, пополнение/снятие, стратегии, подушка и цели. */
@Composable
fun DepositsPage(vm: BudgetViewModel, padding: PaddingValues = PaddingValues(0.dp)) {
    val deposits by vm.deposits.collectAsState()
    val interest by vm.interest.collectAsState()
    val mandatory by vm.mandatory.collectAsState()
    val settings by vm.settings.collectAsState()
    val ops by vm.operations.collectAsState()
    val today by vm.today.collectAsState()
    val cur = settings.currency
    val hidden = settings.hideAmounts
    fun money(cents: Long, decimals: Boolean = true): String =
        if (hidden) "•••• $cur" else Fmt.money(cents, cur, decimals)

    var editing by remember { mutableStateOf<Deposit?>(null) }
    var history by remember { mutableStateOf<Deposit?>(null) }
    var interestPrompt by remember { mutableStateOf<Pair<Deposit, Long>?>(null) }
    var transferPrompt by remember { mutableStateOf<Pair<Deposit, Boolean>?>(null) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var cushionDialogMode by remember { mutableStateOf<String?>(null) } // "add" | "set"
    var cushionInitialInput by remember { mutableStateOf("") }

    val incomeColor = AppColors.income()
    val savingsColor = AppColors.savings()
    val infos = remember(deposits, interest) { deposits.map { Deposits.info(it, interest) } }
    val totalSavings = remember(infos) { infos.sumOf { it.balance } }
    val totalExpected = remember(infos) { infos.sumOf { it.expectedMonthly } }
    val totalReceived = remember(infos) { infos.sumOf { it.received } }
    val nowYm = remember(today) { YearMonth.from(today) }
    val nowYmKey = remember(nowYm) { nowYm.toString() }
    val activeMandatoryNow = remember(mandatory, settings.mandatoryEndMonths, nowYm) {
        mandatory.filter { settings.isMandatoryActive(it.name, nowYm) }
    }
    val monthlyBase = remember(settings.monthlyBudget, activeMandatoryNow) {
        val mSum = activeMandatoryNow.sumOf { it.amountCents }
        if (settings.monthlyBudget > 0) settings.monthlyBudget else mSum
    }
    val cushionGoal = monthlyBase * 3L

    val monthOps = remember(ops, nowYm) { Stats.opsInMonth(ops, nowYm) }
    val nowMonthInterest = remember(interest, nowYmKey) {
        interest.filter { it.ym == nowYmKey }.sumOf { it.amountCents }
    }
    val monthIncome = remember(monthOps, settings, nowMonthInterest) {
        BudgetControl.computeEffectiveIncome(monthOps, settings, nowMonthInterest, isPastMonth = false)
    }
    val currentFreeBalance = remember(monthOps, activeMandatoryNow, monthIncome) {
        val (_, mandOpIds) = Stats.matchMandatoryPayments(monthOps, activeMandatoryNow)
        val mandTotal = activeMandatoryNow.sumOf { it.amountCents }
        val freeSpent = monthOps.filter { it.type == OpType.EXPENSE && it.id !in mandOpIds }.sumOf { it.amountCents }
        (monthIncome - mandTotal - freeSpent).coerceAtLeast(0L)
    }
    val monthExpense = remember(monthOps) { monthOps.filter { it.type == OpType.EXPENSE }.sumOf { it.amountCents } }
    val savedThisMonth = (monthIncome - monthExpense).coerceAtLeast(0L)
    val daysLogged = remember(monthOps) { monthOps.map { it.date }.distinct().size }

    val strategies = remember(settings.savingsPercent) {
        listOf(
            Triple("pay_yourself", "1. Сначала заплати себе", "Откладывайте ${settings.savingsPercent}% от дохода сразу в день получения, до основных трат."),
            Triple("rule_50_30_20", "2. Правило 50 / 30 / 20", "50% дохода — на нужды, 30% — на желания, 20% — в накопления и вклады."),
            Triple("rule_24h", "3. Правило 24 часов", "Откладывайте незапланированную покупку на сутки — половина импульсивных трат отпадёт сама."),
            Triple("weekly_round", "4. Округление в конце недели", "Каждое воскресенье переводите «хвостик» с карты на накопительный счёт.")
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 136.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (infos.isNotEmpty()) {
            val depCardShape = RoundedCornerShape(26.dp)
            val cardAccent = AppColors.savingsCardAccent()
            Surface(
                shape = depCardShape,
                color = AppColors.savingsCardBaseColor(),
                contentColor = androidx.compose.ui.graphics.Color.White,
                shadowElevation = if (LocalAdaptiveDark.current) 0.dp else 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(depCardShape)
            ) {
                androidx.compose.foundation.layout.Box(
                    Modifier.fillMaxWidth().background(AppColors.savingsCardGradient())
                ) {
                    HeroCardWavePattern(
                        accentColor = cardAccent,
                        modifier = Modifier.matchParentSize()
                    )
                    Column(
                        Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Общая сумма накоплений",
                            style = MaterialTheme.typography.labelMedium,
                            color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.78f)
                        )
                        Text(
                            money(totalSavings, false),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = androidx.compose.ui.graphics.Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.12f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Прогноз за месяц", style = MaterialTheme.typography.labelSmall, color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.76f))
                                    Text(
                                        if (hidden) money(totalExpected, false) else "≈ +" + Fmt.money(totalExpected, cur, false),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = cardAccent,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.12f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    val paidLabel = if (nowMonthInterest > 0L || totalReceived == 0L) {
                                        "Выплачено в ${Fmt.shortMonth(nowYm.monthValue).lowercase()}"
                                    } else {
                                        "Выплачено за всё время"
                                    }
                                    val paidAmount = if (nowMonthInterest > 0L || totalReceived == 0L) nowMonthInterest else totalReceived
                                    Text(paidLabel, style = MaterialTheme.typography.labelSmall, color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.76f), maxLines = 1)
                                    Text(
                                        if (hidden) money(paidAmount, false) else "+" + Fmt.money(paidAmount, cur, false),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = androidx.compose.ui.graphics.Color.White,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val activeStrategy = settings.activeStrategy
        if (activeStrategy.isNotBlank()) {
            val activeInfo = strategies.firstOrNull { it.first == activeStrategy }
            if (activeInfo != null) {
                val targetPct = when (activeStrategy) {
                    "rule_50_30_20" -> 20
                    "pay_yourself" -> settings.savingsPercent.coerceAtLeast(5)
                    else -> 0
                }
                val progressVal = when (activeStrategy) {
                    "pay_yourself", "rule_50_30_20" -> {
                        val goal = (if (monthIncome > 0) monthIncome else settings.monthlyIncome) * targetPct / 100L
                        if (goal > 0) (savedThisMonth.toFloat() / goal).coerceIn(0f, 1f) else 0f
                    }
                    else -> (daysLogged.toFloat() / 14f).coerceIn(0f, 1f)
                }
                val animatedStrat by animateFloatAsState(
                    targetValue = progressVal,
                    animationSpec = tween(550),
                    label = "strategyProgress"
                )
                val pctDone = (progressVal * 100).toInt()
                Banner("Активный вызов: ${activeInfo.second}", Tone.INCOME, icon = AppIcons.Trophy) {
                    Text(activeInfo.third, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LinearProgressIndicator(
                        progress = { animatedStrat },
                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(5.dp))
                    )
                    KeyValueRow("Прогресс месяца", "$pctDone%", incomeColor)
                    TextButton(onClick = { vm.setStrategy("") }) { Text("Отказаться от вызова") }
                }
            }
        }

        if (deposits.isEmpty()) {
            EmptyHint("Добавьте банковский вклад или накопительный счёт, чтобы видеть общую сумму накоплений и начисленные проценты.")
        }
        infos.forEach { info ->
            val d = info.deposit
            val displayName = remember(d.name) { normalizeDepositTitle(d.name) }
            Surface(
                modifier = Modifier.fillMaxWidth().clickable { editing = d },
                shape = RoundedCornerShape(20.dp),
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = Sheet.cardBorder(),
                shadowElevation = Sheet.cardElevation()
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        if (info.expectedMonthly > 0L) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = incomeColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    if (hidden) money(info.expectedMonthly, false) else "≈ +${Fmt.money(info.expectedMonthly, cur, false)}/мес",
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = incomeColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    Text(d.kind + " · " + Deposits.rateText(d), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    KeyValueRow("Сумма сейчас", money(info.balance, false))
                    if (info.expectedMonthly > 0L) {
                        KeyValueRow("Прогноз за месяц", if (hidden) money(info.expectedMonthly, false) else "≈ +" + Fmt.money(info.expectedMonthly, cur, false), incomeColor)
                    }
                    if (info.received > 0L) {
                        KeyValueRow("Выплачено процентов", if (hidden) money(info.received, false) else "+" + Fmt.money(info.received, cur, false), incomeColor)
                    }
                    // Две явные кнопки: Пополнить (+) и Снять (−)
                    Row(
                        Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = incomeColor.copy(alpha = if (LocalAdaptiveDark.current) 0.18f else 0.11f),
                            border = BorderStroke(1.dp, incomeColor.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .clickable { transferPrompt = d to true }
                        ) {
                            Row(
                                Modifier.padding(vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                            ) {
                                Text("+", fontWeight = FontWeight.Black, color = incomeColor)
                                Text("Пополнить", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Sheet.inset(),
                            border = BorderStroke(1.dp, Sheet.border()),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .clickable { transferPrompt = d to false }
                        ) {
                            Row(
                                Modifier.padding(vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                            ) {
                                Text("−", fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Снять", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    // Аккуратные pill-чипы вместо веб-ссылок
                    Row(
                        Modifier.fillMaxWidth().padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        @Composable
                        fun ActionPill(text: String, onClick: () -> Unit) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Sheet.inset(),
                                border = BorderStroke(1.dp, Sheet.border()),
                                modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick)
                            ) {
                                Text(
                                    text,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                        ActionPill("+ Проценты") { interestPrompt = d to info.expectedMonthly }
                        ActionPill("История") { history = d }
                        ActionPill("Изменить") { editing = d }
                    }
                }
            }
        }
        OutlinedButton(
            onClick = {
                editing = Deposit(name = "", principalCents = 0, baselineYm = YearMonth.now().toString(), ratePercent = 0.0)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(AppIcons.Add, contentDescription = null)
            Text("  Добавить вклад или счёт")
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = Sheet.glass(),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, Sheet.border())
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Не учитывать выплату по процентам в ежемесячный доход",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "Проценты не считаются приходом денег за месяц, но увеличивают общий баланс",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.excludeInterestFromIncome,
                    onCheckedChange = { vm.setExcludeInterestFromIncome(it) }
                )
            }
        }

        Section("Стратегии накоплений (выберите вызов)", icon = AppIcons.Trophy) {
            strategies.forEachIndexed { idx, (id, title, desc) ->
                if (idx > 0) HorizontalDivider(color = Sheet.border().copy(alpha = 0.5f))
                val isActive = activeStrategy == id
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isActive) {
                            TextButton(onClick = { vm.setStrategy("") }) { Text("Отказаться") }
                        } else {
                            OutlinedButton(onClick = { vm.setStrategy(id) }) { Text("Принять вызов") }
                        }
                    }
                }
            }
        }

        val cushionNow = settings.cushionCents
        val fraction = if (cushionGoal > 0) (cushionNow.toFloat() / cushionGoal).coerceIn(0f, 1f) else 0f
        val animatedCushion by animateFloatAsState(
            targetValue = fraction,
            animationSpec = tween(500),
            label = "cushionProgress"
        )
        val monthsCovered = if (monthlyBase > 0) cushionNow.toDouble() / monthlyBase else 0.0
        Section("Финансовая подушка (цель: 3 месяца)", icon = AppIcons.Shield, iconTint = savingsColor) {
            KeyValueRow("Накоплено в подушке", money(cushionNow, false), savingsColor)
            if (cushionGoal > 0) {
                LinearProgressIndicator(
                    progress = { animatedCushion },
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                    color = savingsColor
                )
                KeyValueRow(
                    "Покрыто месяцев",
                    String.format(Locale.forLanguageTag("ru-RU"), "%.1f из 3,0 мес.", monthsCovered),
                    savingsColor
                )
                KeyValueRow("Цель (3 месяца бюджета)", money(cushionGoal, false))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { cushionInitialInput = ""; cushionDialogMode = "add" },
                    modifier = Modifier.weight(1f)
                ) { Text("+ Пополнить") }
                TextButton(
                    onClick = {
                        cushionInitialInput = if (cushionNow > 0) Fmt.plain(cushionNow) else ""
                        cushionDialogMode = "set"
                    }
                ) { Text("Изменить") }
            }
            if (currentFreeBalance > 0L) {
                TextButton(
                    onClick = {
                        cushionInitialInput = Fmt.plain(currentFreeBalance)
                        cushionDialogMode = "add"
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(AppIcons.Sparkle, contentDescription = null, modifier = Modifier.height(15.dp))
                        Text("Перенести свободный остаток (${money(currentFreeBalance, false)}) в подушку")
                    }
                }
            }
        }

        Section("Финансовые цели", icon = AppIcons.Target, iconTint = savingsColor) {
            if (settings.goals.isEmpty()) {
                HelpText("Создайте копилку на конкретную цель — например, отпуск, ремонт или новый телефон.")
            } else {
                settings.goals.forEachIndexed { idx, g ->
                    if (idx > 0) HorizontalDivider(color = Sheet.border().copy(alpha = 0.5f))
                    val gRatio = if (g.targetCents > 0) (g.savedCents.toFloat() / g.targetCents).coerceIn(0f, 1f) else 0f
                    val gPct = (gRatio * 100).toInt()
                    Column(
                        Modifier.fillMaxWidth().clickable { editingGoal = g },
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(g.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                            Text("$gPct%", color = savingsColor, fontWeight = FontWeight.SemiBold)
                        }
                        LinearProgressIndicator(
                            progress = { gRatio },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = savingsColor
                        )
                        KeyValueRow("Накоплено", "${money(g.savedCents, false)} из ${money(g.targetCents, false)}")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                val next = g.savedCents + 100_000L
                                val capped = if (g.targetCents > 0L) next.coerceAtMost(g.targetCents) else next
                                vm.saveGoal(g.copy(savedCents = capped))
                            }) { Text("+1 000 $cur") }
                            TextButton(onClick = {
                                val next = g.savedCents + 500_000L
                                val capped = if (g.targetCents > 0L) next.coerceAtMost(g.targetCents) else next
                                vm.saveGoal(g.copy(savedCents = capped))
                            }) { Text("+5 000 $cur") }
                            TextButton(onClick = { editingGoal = g }) { Text("Изменить") }
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = { editingGoal = SavingsGoal(0L, "", 0L, 0L) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(AppIcons.Add, contentDescription = null)
                Text("  Добавить цель")
            }
        }
    }

    // Диалоги (см. DepositsDialogs.kt)
    cushionDialogMode?.let { mode ->
        CushionEditDialog(
            vm = vm,
            isAdd = mode == "add",
            initialInput = cushionInitialInput,
            cur = cur,
            savingsColor = savingsColor,
            onDismiss = { cushionDialogMode = null }
        )
    }
    interestPrompt?.let { (d, suggestedCents) ->
        DepositInterestDialog(
            vm = vm,
            deposit = d,
            suggestedCents = suggestedCents,
            settings = settings,
            cur = cur,
            onDismiss = { interestPrompt = null }
        )
    }
    transferPrompt?.let { (d, isTopUp) ->
        DepositTransferDialog(
            vm = vm,
            deposit = d,
            interest = interest,
            cur = cur,
            savingsColor = savingsColor,
            money = { c, dec -> money(c, dec) },
            initialTopUp = isTopUp,
            onDismiss = { transferPrompt = null }
        )
    }
    editing?.let { d ->
        DepositEditDialog(
            vm = vm,
            deposit = d,
            interest = interest,
            cur = cur,
            incomeColor = incomeColor,
            onDismiss = { editing = null }
        )
    }
    history?.let { d ->
        DepositHistoryDialog(
            vm = vm,
            deposit = d,
            interest = interest,
            cur = cur,
            hidden = hidden,
            incomeColor = incomeColor,
            onDismiss = { history = null }
        )
    }
    editingGoal?.let { g ->
        SavingsGoalDialog(
            vm = vm,
            goal = g,
            cur = cur,
            onDismiss = { editingGoal = null }
        )
    }
}

/** Нормализация пользовательских названий вкладов: регистр и «ё». */
private fun normalizeDepositTitle(raw: String): String {
    val t = raw.trim()
    if (t.isEmpty()) return "Вклад"
    val fixedYo = t
        .replace(Regex("\\bребенок\\b", RegexOption.IGNORE_CASE), "Ребёнок")
        .replace(Regex("\\bребенку\\b", RegexOption.IGNORE_CASE), "Ребёнку")
        .replace(Regex("\\bребенка\\b", RegexOption.IGNORE_CASE), "Ребёнка")
    return fixedYo.replaceFirstChar { ch ->
        if (ch.isLowerCase()) ch.titlecase(Locale.forLanguageTag("ru-RU")) else ch.toString()
    }
}
