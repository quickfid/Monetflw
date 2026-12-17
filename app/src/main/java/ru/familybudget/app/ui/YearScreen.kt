package ru.familybudget.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.data.OpType
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.Stats

@Composable
fun YearScreen(vm: BudgetViewModel, padding: PaddingValues) {
    val ops by vm.operations.collectAsState()
    val settings by vm.settings.collectAsState()
    val today by vm.today.collectAsState()
    val cur = settings.currency
    val hidden = settings.hideAmounts
    fun money(cents: Long): String = if (hidden) "•••• $cur" else Fmt.money(cents, cur, false)
    val year = vm.year

    val yearOps = remember(ops, year) { Stats.opsInYear(ops, year) }
    val expenses = remember(yearOps) { Stats.monthlyTotals(yearOps, OpType.EXPENSE) }
    val incomes = remember(yearOps) { Stats.monthlyTotals(yearOps, OpType.INCOME) }
    val top = remember(yearOps) { Stats.categoryStats(yearOps, OpType.EXPENSE).take(15) }
    val monthsLabels = (1..12).map { Fmt.shortMonth(it) }
    val totalExpense = expenses.sum()
    val totalIncome = incomes.sum()
    val activeMonths = expenses.count { it > 0 }
    val isCurrentYear = year == today.year
    val isPastYear = year < today.year
    val isFutureYear = year > today.year
    val monthsDone = if (isPastYear) 12 else if (isCurrentYear) today.monthValue else 0
    val currentMonthWeight = if (isCurrentYear) {
        today.dayOfMonth.toDouble() / today.lengthOfMonth().coerceAtLeast(1).toDouble()
    } else 0.0
    val completedExpenseMonths = if (isCurrentYear) {
        (0 until (monthsDone - 1).coerceAtLeast(0)).count { expenses[it] > 0L }
    } else activeMonths
    // Честный вес прошедших активных месяцев (неполный текущий месяц не искажает среднее в начале месяца)
    val effectiveExpenseMonths = if (isCurrentYear) {
        val curWeight = if (monthsDone > 0 && expenses[monthsDone - 1] > 0L) currentMonthWeight else 0.0
        completedExpenseMonths.toDouble() + curWeight
    } else {
        activeMonths.toDouble()
    }
    val elapsedExpense = if (isCurrentYear) (0 until monthsDone).sumOf { expenses[it] } else totalExpense
    val elapsedIncome = if (isCurrentYear) (0 until monthsDone).sumOf { incomes[it] } else totalIncome
    val elapsedSaved = elapsedIncome - elapsedExpense
    val hasReliableMonthlyAvg = isPastYear || completedExpenseMonths >= 1 || (isCurrentYear && today.dayOfMonth >= 5)
    val avgExpense = if (hasReliableMonthlyAvg && effectiveExpenseMonths > 0.05) {
        kotlin.math.round(elapsedExpense.toDouble() / effectiveExpenseMonths).toLong()
    } else if (activeMonths > 0) {
        totalExpense / activeMonths
    } else 0L
    val saved = totalIncome - totalExpense
    val incomeColor = AppColors.income()
    val expenseColor = AppColors.expense()

    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { MonthSwitcher(year.toString(), onPrev = { vm.shiftYear(-1) }, onNext = { vm.shiftYear(1) }) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("Доходы за год", money(totalIncome), Modifier.weight(1f), Tone.INCOME)
                    StatCard("Расходы за год", money(totalExpense), Modifier.weight(1f), Tone.EXPENSE)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard(
                        "Накоплено за год",
                        if (hidden) money(saved) else (if (saved > 0) "+" else "") + Fmt.money(saved, cur, false),
                        Modifier.weight(1f),
                        if (saved >= 0) Tone.INCOME else Tone.EXPENSE
                    )
                    StatCard("Среднемесячные расходы", money(avgExpense), Modifier.weight(1f), Tone.WARN)
                }
            }
        }
        item {
            val completedActive = if (isCurrentYear) {
                (0 until (monthsDone - 1).coerceAtLeast(0))
                    .count { incomes[it] != 0L || expenses[it] != 0L }
            } else {
                (0 until monthsDone).count { incomes[it] != 0L || expenses[it] != 0L }
            }
            val effectiveActiveMonths = if (isCurrentYear) {
                val curWeight = if (monthsDone > 0 && (incomes[monthsDone - 1] != 0L || expenses[monthsDone - 1] != 0L)) currentMonthWeight else 0.0
                completedActive.toDouble() + curWeight
            } else {
                completedActive.toDouble()
            }
            val remainingMonthsFraction = if (isCurrentYear) {
                (12 - today.monthValue).toDouble() + (1.0 - currentMonthWeight)
            } else 0.0
            val avgSavedPerMonth = if (effectiveActiveMonths > 0.05) {
                elapsedSaved.toDouble() / effectiveActiveMonths
            } else 0.0
            val projectedSaved = elapsedSaved + kotlin.math.round(avgSavedPerMonth * remainingMonthsFraction).toLong()
            val projectedExpense = elapsedExpense + kotlin.math.round(avgExpense.toDouble() * remainingMonthsFraction).toLong()
            Section("Прогноз на год", icon = AppIcons.Sparkle) {
                when {
                    isPastYear -> EmptyHint("Год завершён")
                    isFutureYear -> EmptyHint("Год ещё не начался")
                    effectiveActiveMonths < 0.05 -> EmptyHint("Пока нет данных за этот год")
                    completedActive == 0 && today.dayOfMonth < 5 -> EmptyHint("Прогноз станет точнее после 5 дней учёта")
                    else -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatCard(
                                "Накопления к концу года",
                                money(projectedSaved),
                                Modifier.weight(1f),
                                if (projectedSaved >= 0) Tone.INCOME else Tone.EXPENSE
                            )
                            StatCard("Расходы за весь год", money(projectedExpense), Modifier.weight(1f), Tone.WARN)
                        }
                    }
                }
            }
        }
        item {
            Section("Траты помесячно", icon = AppIcons.ChartBar, iconTint = expenseColor) { BarChart(expenses, monthsLabels, expenseColor) }
        }
        item {
            Section("Доходы помесячно", icon = AppIcons.ChartUp, iconTint = incomeColor) { BarChart(incomes, monthsLabels, incomeColor) }
        }
        item {
            Section("По месяцам", icon = AppIcons.Calendar) {
                var running = 0L
                (0 until 12).forEach { i ->
                    val diff = incomes[i] - expenses[i]
                    running += diff
                    if (incomes[i] != 0L || expenses[i] != 0L) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(Fmt.fullMonth(i + 1), fontWeight = FontWeight.Medium)
                                Text(
                                    if (hidden) money(diff) else (if (diff > 0) "+" else "") + Fmt.money(diff, cur, false),
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (diff >= 0) incomeColor else expenseColor
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    if (hidden) "•••• $cur" else "+${Fmt.money(incomes[i], cur, false)}  −${Fmt.money(expenses[i], cur, false)}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!hidden) {
                                    Icon(
                                        imageVector = AppIcons.Wallet,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        Fmt.money(running, cur, false),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                if (activeMonths == 0 && totalIncome == 0L) EmptyHint("Пока пусто")
            }
        }
        item {
            Section("Траты — ТОП-15 категорий", icon = AppIcons.Trophy) {
                if (top.isEmpty()) {
                    EmptyHint("Пока пусто")
                } else {
                    top.forEachIndexed { i, s ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "${i + 1}. ${s.name}",
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(money(s.sum), fontWeight = FontWeight.SemiBold)
                            }
                            LinearProgressIndicator(
                                progress = { s.share },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            )
                        }
                    }
                    KeyValueRow("Итого за год", money(totalExpense))
                }
            }
        }
    }
}
