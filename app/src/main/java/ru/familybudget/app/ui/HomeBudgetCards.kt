package ru.familybudget.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.data.Account
import ru.familybudget.app.data.AppSettings
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.data.Operation
import ru.familybudget.app.logic.BudgetControl
import ru.familybudget.app.logic.BudgetPaceStatus
import ru.familybudget.app.logic.BudgetPeriod
import ru.familybudget.app.logic.BudgetSnapshot
import ru.familybudget.app.logic.DepositInfo
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.MonthData
import ru.familybudget.app.logic.Stats
import java.time.LocalDate
import java.time.YearMonth

/**
 * Сворачиваемая карточка структуры расходов (с иконками категорий и переключением периода) + прогноз.
 */
@Composable
internal fun SpendingStructureCard(
    md: MonthData,
    snap: BudgetSnapshot,
    today: LocalDate,
    iconOverrides: Map<String, String>,
    money: (Long, Boolean) -> String
) {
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

            AnimatedVisibility(visible = expanded) {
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
                            "За период «${selectedPeriod.label}» трат пока нет.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            shares.forEach { cat ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CategoryBadge(cat.name, iconOverrides, size = 28.dp)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                                            )
                                            Text(
                                                "${money(cat.spentCents, false)} · ${BudgetControl.formatPercent(cat.percent)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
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

/**
 * Карточка обязательных платежей месяца и ближайших начислений по вкладам.
 */
@Composable
internal fun TimelineAndBillsCard(
    vm: BudgetViewModel,
    mandatory: List<Mandatory>,
    md: MonthData,
    ym: YearMonth,
    depositInfos: List<DepositInfo>,
    billsOpen: Boolean,
    money: (Long, Boolean) -> String
) {
    val incomeColor = AppColors.income()
    val expenseColor = AppColors.expense()
    val paidBillsCount = mandatory.count { it.id in md.paid }
    val allBills = remember(mandatory) { mandatory.sortedBy { it.day } }
    val interestEvents = remember(depositInfos) { depositInfos.filter { it.expectedMonthly > 0L }.take(3) }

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
                            if (md.summary.mandatoryUnpaid > 0) "Осталось оплатить: ${money(md.summary.mandatoryUnpaid, false)}"
                            else "Все платежи оплачены ✅",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (md.summary.mandatoryUnpaid > 0) AppColors.warning() else incomeColor
                        )
                    }
                }
                Text(
                    if (billsOpen) "Свернуть ▴" else "Развернуть ▾",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = billsOpen) {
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
                                    if (m.endDay > m.day) "с ${m.day} по ${m.endDay}" else "${m.day}-го",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isPaid) incomeColor else MaterialTheme.colorScheme.onSurfaceVariant,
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

/**
 * Статус бюджета, круговой индикатор и подробный прогноз (полностью поддерживает режим приватности).
 */
@Composable
internal fun BudgetForecastCard(
    md: MonthData,
    snap: BudgetSnapshot,
    settings: AppSettings,
    prevExpense: Long,
    money: (Long, Boolean) -> String
) {
    val f = md.forecast
    val incomeColor = AppColors.income()
    val expenseColor = AppColors.expense()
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
                        Canvas(Modifier.fillMaxSize()) {
                            val stroke = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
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
                            "$leftPct%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (over) expenseColor else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            if (over) "Перерасход плана: ${money(-leftAmount, false)}"
                            else "Осталось по плану: ${money(leftAmount, false)}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (over) expenseColor else incomeColor
                        )
                        Text(
                            "Потрачено ${money(snap.spentMonth, false)} из ${money(snap.monthlyLimit, false)} (${BudgetControl.formatPercent(snap.usedPercent)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val freeOverPlan = (settings.monthlyIncome + settings.fixedAllowance) - md.budget
                        if ((settings.monthlyIncome + settings.fixedAllowance) > 0 && freeOverPlan > 0) {
                            Text(
                                "Сверх плана (от дохода): +${money(freeOverPlan, false)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                KeyValueRow("Потрачено за месяц", money(md.summary.expense, false))
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (f.isPast) "Итог месяца" else "Прогноз: ${money(f.projectedExpense, false)}",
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

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(color = Sheet.border().copy(alpha = 0.4f))
                    if (md.summary.mandatoryTotal > 0L) {
                        KeyValueRow(
                            "Обязательные платежи",
                            "${money(mandatoryPaid, false)} из ${money(md.summary.mandatoryTotal, false)}"
                        )
                        if (md.summary.mandatoryUnpaid > 0L) {
                            KeyValueRow(
                                "Ещё к оплате",
                                money(md.summary.mandatoryUnpaid, false),
                                AppColors.warning()
                            )
                        }
                    }
                    KeyValueRow("Свободные траты", money(freeSpent, false))
                    if (!f.isPast) {
                        KeyValueRow(
                            "Потратим к концу месяца",
                            money(f.projectedExpense, false) + if (md.budget > 0) " из ${money(md.budget, false)}" else ""
                        )
                        if (f.isCurrent) {
                            KeyValueRow(
                                "Останется к концу месяца",
                                money(f.projectedBalance, false),
                                if (f.projectedBalance >= 0) incomeColor else expenseColor
                            )
                            if (!f.reliable) {
                                HelpText("В начале месяца прогноз ориентировочный — через пару дней он станет точнее.")
                            }
                        }
                    }
                    if (prevExpense > 0L) {
                        KeyValueRow("В прошлом месяце", money(prevExpense, false))
                    }
                }
            }
        }
    }
}

/**
 * Карточка «Мои деньги» (карты, наличные, вклады и накопительные счета) с ручной корректировкой остатков.
 */
@Composable
internal fun AccountsAndSavingsCard(
    vm: BudgetViewModel,
    accounts: List<Account>,
    ops: List<Operation>,
    depositInfos: List<DepositInfo>,
    savings: Long,
    cur: String,
    money: (Long, Boolean) -> String
) {
    val incomeColor = AppColors.income()
    var showAdjustDialog by remember { mutableStateOf(false) }
    val accBalances = remember(accounts, ops) {
        accounts.map { it to Stats.accountBalance(it, ops) }
    }
    val cardsTotal = accBalances.sumOf { it.second }
    val depositsOnlyTotal = depositInfos.filter { !it.deposit.kind.startsWith("Накопительный") }.sumOf { it.balance }
    val savingsAccTotal = depositInfos.filter { it.deposit.kind.startsWith("Накопительный") }.sumOf { it.balance }
    val grandTotal = cardsTotal + savings

    if (showAdjustDialog) {
        val accInputs = remember(showAdjustDialog) {
            mutableStateMapOf<Long, String>().apply {
                accBalances.forEach { (acc, bal) ->
                    put(acc.id, Fmt.plain(bal))
                }
            }
        }
        val depInputs = remember(showAdjustDialog) {
            mutableStateMapOf<Long, String>().apply {
                depositInfos.forEach { info ->
                    put(info.deposit.id, Fmt.plain(info.balance))
                }
            }
        }
        AlertDialog(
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
