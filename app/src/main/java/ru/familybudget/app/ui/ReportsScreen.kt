package ru.familybudget.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.data.OpType
import ru.familybudget.app.logic.BudgetControl
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.Plans
import ru.familybudget.app.logic.Stats
import kotlin.math.abs
import kotlin.math.roundToInt

/** Вкладка «Отчёты»: переключатель Месяц / Год и кнопка выгрузки красивого отчёта в таблицу. */
@Composable
fun ReportsHost(vm: BudgetViewModel, padding: PaddingValues) {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().padding(padding)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(selected = mode == 0, onClick = { mode = 0 }, label = { Text("Месяц") })
            FilterChip(selected = mode == 1, onClick = { mode = 1 }, label = { Text("Год") })
            Spacer(Modifier.weight(1f))
            OutlinedButton(
                onClick = { vm.exportReport(vm.month) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(AppIcons.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                    Text("В таблицу", fontSize = 13.sp)
                }
            }
        }
        Box(Modifier.weight(1f)) {
            if (mode == 0) ReportsScreen(vm, PaddingValues(0.dp)) else YearScreen(vm, PaddingValues(0.dp))
        }
    }
}

@Composable
fun ReportsScreen(vm: BudgetViewModel, padding: PaddingValues) {
    val ops by vm.operations.collectAsState()
    val rawMandatory by vm.mandatory.collectAsState()
    val categories by vm.categories.collectAsState()
    val plans by vm.plans.collectAsState()
    val settings by vm.settings.collectAsState()
    val cur = settings.currency
    val hidden = settings.hideAmounts
    fun money(cents: Long): String = if (hidden) "•••• $cur" else Fmt.money(cents, cur, false)
    val ym = vm.month
    val activeMandatory = remember(rawMandatory, settings.mandatoryEndMonths, ym) {
        rawMandatory.filter { settings.isMandatoryActive(it.name, ym) }
    }
    var showIncome by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var hideMandatory by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val type = if (showIncome) OpType.INCOME else OpType.EXPENSE

    val monthOps = remember(ops, ym) { Stats.opsInMonth(ops, ym) }
    val mandatoryOpIds = remember(monthOps, activeMandatory) {
        Stats.matchedMandatoryOpIds(monthOps, activeMandatory)
    }
    val reportOps = remember(monthOps, hideMandatory, showIncome, mandatoryOpIds) {
        if (!showIncome && hideMandatory) monthOps.filter { it.id !in mandatoryOpIds } else monthOps
    }
    val stats = remember(reportOps, type) { Stats.categoryStats(reportOps, type) }
    val total = stats.sumOf { it.sum }
    val daily = remember(reportOps, ym) { Stats.dailyExpenses(reportOps, ym) }
    val spentByCategoryLower = remember(monthOps) {
        monthOps
            .filter { it.type == OpType.EXPENSE }
            .groupBy { it.category.trim().lowercase() }
            .mapValues { e -> e.value.sumOf { it.amountCents } }
    }
    val limits = remember(plans, categories, ym) { Plans.limitsFor(plans, categories, ym) }
    val limitRows = remember(limits) {
        limits.filter { it.value > 0 }.toList().sortedBy { Fmt.planRank(it.first) }
    }
    val today by vm.today.collectAsState()
    val paceComparison = remember(ops, ym, today, rawMandatory, settings, hideMandatory, showIncome) {
        if (showIncome) null
        else BudgetControl.compareWithPreviousMonth(ops, ym, today, rawMandatory, settings, freeOnly = hideMandatory)
    }
    val elapsed = Stats.elapsedDays(ym, today)
    val isCurrentMonth = ym == java.time.YearMonth.from(today)
    val expenseColor = AppColors.expense()
    val incomeColor = AppColors.income()

    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MonthSwitcher(Fmt.monthTitle(ym), onPrev = { vm.shiftMonth(-1) }, onNext = { vm.shiftMonth(1) })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !showIncome, onClick = { showIncome = false }, label = { Text("Расходы") })
                    FilterChip(selected = showIncome, onClick = { showIncome = true }, label = { Text("Доходы") })
                    if (!showIncome) {
                        FilterChip(
                            selected = hideMandatory,
                            onClick = { hideMandatory = !hideMandatory },
                            label = { Text("Без обязательных") }
                        )
                    }
                }
            }
        }
        if (paceComparison != null) {
            item(key = "reports_pace_comparison") {
                val isBetter = paceComparison.deltaCents <= 0L
                val toneColor = if (isBetter) incomeColor else expenseColor
                val pctInt = paceComparison.deltaPercent.roundToInt()
                val pctText = if (pctInt == 0) "" else " (${if (pctInt > 0) "+" else ""}$pctInt%)"
                val prevLabel = Fmt.shortMonth(paceComparison.prevYm.monthValue)
                val summaryLine = if (paceComparison.deltaCents == 0L) {
                    "На уровне прошлого месяца ($prevLabel)"
                } else {
                    val dir = if (isBetter) "меньше" else "больше"
                    "На ${money(abs(paceComparison.deltaCents))} $dir$pctText, чем в $prevLabel к ${paceComparison.comparedDay}-му"
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = toneColor.copy(alpha = 0.11f),
                    border = BorderStroke(1.dp, toneColor.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isBetter) AppIcons.CheckBadge else AppIcons.ChartUp,
                            contentDescription = null,
                            tint = toneColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Темп трат к ${paceComparison.comparedDay}-му числу",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                summaryLine,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Сейчас ${money(paceComparison.currentSpent)} · было ${money(paceComparison.previousSpent)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        item {
            Section(
                title = when {
                    showIncome -> "Доходы"
                    hideMandatory -> "Свободные траты"
                    else -> "Расходы"
                },
                icon = AppIcons.Expenses
            ) {
                if (stats.isEmpty()) {
                    EmptyHint("Пока пусто")
                } else {
                    Box(Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                        DonutChart(stats.map { it.sum.toFloat() }, AppColors.chart)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                when {
                                    showIncome -> "Доходы"
                                    hideMandatory -> "Свободные"
                                    else -> "Всего"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                money(total),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    stats.forEachIndexed { i, s ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { vm.openCategoryOperations(s.name) }
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(10.dp).background(AppColors.chart[i % AppColors.chart.size], CircleShape))
                            Spacer(Modifier.width(8.dp))
                            CategoryBadge(s.name, settings.categoryIcons, size = 28.dp)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(s.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${s.count} · ${Fmt.percent(s.share)}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(money(s.sum), fontWeight = FontWeight.SemiBold, color = if (showIncome) incomeColor else expenseColor)
                            Spacer(Modifier.width(4.dp))
                            Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }
        if (!showIncome) {
            item {
                Section("По дням", icon = AppIcons.Calendar) {
                    if (daily.all { it == 0L }) {
                        EmptyHint("Пока пусто")
                    } else {
                        val labels = daily.indices.map { d -> if ((d + 1) == 1 || (d + 1) % 5 == 0) (d + 1).toString() else "" }
                        BarChart(daily, labels, expenseColor)
                        val maxDay = daily.indices.maxByOrNull { daily[it] } ?: 0
                        KeyValueRow("Самый затратный день", "${maxDay + 1}-е · " + money(daily[maxDay]))
                    }
                }
            }
            item {
                Section("План и факт", icon = AppIcons.Target) {
                    if (limitRows.isEmpty()) {
                        EmptyHint("Составьте план на вкладке «План»")
                    } else {
                        limitRows.forEach { row ->
                            val name = row.first
                            val limit = row.second
                            val spent = spentByCategoryLower[name.trim().lowercase()] ?: 0L
                            val left = limit - spent
                            val fraction = (spent.toFloat() / limit).coerceIn(0f, 1f)
                            val over = left < 0
                            val warn = !over && fraction >= 0.85f
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { vm.openCategoryOperations(name) }
                                    .padding(vertical = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CategoryBadge(name, settings.categoryIcons, size = 24.dp)
                                        Text(
                                            name,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(money(spent) + " / " + money(limit), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                        Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                                    }
                                }
                                GlowProgressBar(
                                    progress = fraction,
                                    color = if (over) expenseColor else if (warn) AppColors.warning() else MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    height = 8.dp
                                )
                                if (isCurrentMonth && elapsed >= 5 && !over && !Fmt.isBill(name)) {
                                    val projected = Stats.projectCategory(spent, elapsed, ym.lengthOfMonth())
                                    if (projected > limit) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.Sparkle,
                                                contentDescription = null,
                                                tint = AppColors.warning(),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                "К концу месяца выйдет около " + money(projected),
                                                fontSize = 12.sp,
                                                color = AppColors.warning()
                                            )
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
}
