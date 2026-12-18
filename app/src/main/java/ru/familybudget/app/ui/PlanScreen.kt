package ru.familybudget.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.Plans
import java.time.YearMonth

/** Вкладка «План»: каждая категория — как задание с полосой прогресса. */
@Composable
fun PlanScreen(vm: BudgetViewModel, padding: PaddingValues) {
    val plans by vm.plans.collectAsState()
    val settings by vm.settings.collectAsState()
    val monthState by vm.monthState.collectAsState()
    val cur = settings.currency
    val hidden = settings.hideAmounts
    fun money(cents: Long): String = if (hidden) "•••• $cur" else Fmt.money(cents, cur, false)
    val ym = vm.month
    val md = monthState.md
    val rows = remember(md) { (md.limits.keys + md.spentByCategory.keys).toList().sortedBy { Fmt.planRank(it) } }
    val plannedRows = remember(rows, md) { rows.filter { (md.limits[it] ?: 0L) > 0L } }
    val unbudgetedRows = remember(rows, md) { rows.filter { (md.limits[it] ?: 0L) <= 0L } }
    var showUnbudgeted by remember { mutableStateOf(false) }
    val hasPrevPlan = remember(plans, ym) {
        val prevYm = ym.minusMonths(1).toString()
        plans.any { it.ym == prevYm && it.amountCents > 0 }
    }
    val totalIncome = monthState.snap.effectiveIncome
    val free = totalIncome - md.planTotal
    val expenseColor = AppColors.expense()
    val incomeColor = AppColors.income()
    val warnColor = AppColors.warning()

    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "plan_month") { MonthSwitcher(Fmt.monthTitle(ym), onPrev = { vm.shiftMonth(-1) }, onNext = { vm.shiftMonth(1) }) }
        if (!md.hasPlan) {
            item(key = "plan_empty") {
                Banner("Плана на месяц ещё нет", Tone.WARN, icon = AppIcons.Plan) {
                    Text("Аренда, кредит, транспорт, связь, коммунальные, прочее")
                    if (hasPrevPlan) {
                        Button(
                            onClick = { vm.copyPlanFromPreviousMonth(ym) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(AppIcons.Copy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Скопировать план прошлого месяца")
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { vm.openPlan(ym) },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) { Text("Создать план вручную") }
                }
            }
        } else {
            item(key = "plan_stats") {
                val planRatio = if (totalIncome > 0) (md.planTotal.toFloat() / totalIncome).coerceIn(0f, 1f) else 0f
                val planPct = if (totalIncome > 0) ((md.planTotal * 100L) / totalIncome).toInt().coerceIn(0, 999) else 0
                val spentInPlan = plannedRows.sumOf { md.spentByCategory[it] ?: 0L }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = Sheet.glass(),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, Sheet.border())
                ) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text("План на месяц", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (totalIncome > 0) {
                                    Text(
                                        if (free >= 0) "$planPct% от дохода" else "Превышение дохода",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (free >= 0) incomeColor else expenseColor
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (hasPrevPlan) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        border = BorderStroke(1.dp, Sheet.border()),
                                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { vm.copyPlanFromPreviousMonth(ym) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(AppIcons.Copy, contentDescription = "Перенести с прошлого месяца", modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    border = BorderStroke(1.dp, Sheet.border()),
                                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { vm.openPlan(ym) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(AppIcons.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Text(
                                            "Изменить",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (totalIncome > 0) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Доход", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(money(totalIncome), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("В плане", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(money(md.planTotal), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            if (totalIncome > 0) {
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        if (free >= 0) "Свободно" else "Минус",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        money(kotlin.math.abs(free)),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (free >= 0) incomeColor else expenseColor
                                    )
                                }
                            }
                        }
                        if (totalIncome > 0) {
                            GlowProgressBar(
                                progress = planRatio,
                                color = if (free >= 0) incomeColor else expenseColor,
                                height = 6.dp
                            )
                        }
                        Text(
                            "Потрачено по плану: ${money(spentInPlan)} из ${money(md.planTotal)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        items(plannedRows, key = { it }) { name ->
            val plan = md.limits[name] ?: 0L
            val spent = md.spentByCategory[name] ?: 0L
            val ratio = if (plan > 0) spent.toFloat() / plan else 0f
            val over = plan > 0 && spent > plan
            val exactDone = plan > 0 && spent == plan
            val rawPct = if (plan > 0) kotlin.math.round(spent.toDouble() * 100.0 / plan.toDouble()).toInt() else 0
            val pct = when {
                plan <= 0 -> 0
                over -> rawPct.coerceAtLeast(101)
                exactDone -> 100
                else -> rawPct.coerceIn(0, 99)
            }
            val statusText = when {
                plan <= 0 -> "Вне плана"
                over -> "$pct% · перерасход лимита"
                exactDone -> "100% · оплачено полностью"
                ratio >= 0.85f -> "$pct% · близко к лимиту"
                spent == 0L -> "0% · трат пока нет"
                else -> "$pct% · в рамках плана"
            }
            val statusColor = when {
                over -> expenseColor
                plan <= 0 || ratio >= 0.85f && !exactDone -> warnColor
                exactDone -> incomeColor
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val statusIcon = when {
                over -> AppIcons.Flame
                plan <= 0 -> AppIcons.Add
                exactDone -> AppIcons.CheckBadge
                ratio >= 0.85f -> AppIcons.Warning
                spent == 0L -> null
                else -> AppIcons.CheckBadge
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { vm.openCategoryOperations(name) },
                shape = RoundedCornerShape(18.dp),
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, Sheet.border())
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryBadge(name, settings.categoryIcons, size = 32.dp)
                        Text(
                            name,
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                money(spent) + if (plan > 0) " / " + money(plan) else "",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            if (plan > 0) {
                                val diff = plan - spent
                                Text(
                                    if (diff >= 0L) "Осталось ${money(diff)}"
                                    else "Перерасход +${money(-diff)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (diff >= 0L) incomeColor else expenseColor
                                )
                            }
                        }
                    }
                    if (plan > 0) {
                        GlowProgressBar(
                            progress = ratio.coerceIn(0f, 1f),
                            color = when {
                                over -> expenseColor
                                exactDone -> incomeColor
                                ratio >= 0.85f -> warnColor
                                else -> MaterialTheme.colorScheme.primary
                            },
                            height = 6.dp
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (statusIcon != null) {
                                Icon(
                                    imageVector = statusIcon,
                                    contentDescription = null,
                                    tint = statusColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                statusText,
                                fontSize = 12.sp,
                                color = statusColor
                            )
                        }
                        Text(
                            "Операции ›",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }
        if (unbudgetedRows.isNotEmpty()) {
            item(key = "plan_unbudgeted_toggle") {
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable { showUnbudgeted = !showUnbudgeted },
                    shape = RoundedCornerShape(18.dp),
                    color = Sheet.glass(),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, Sheet.border())
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Без лимита (${unbudgetedRows.size})",
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            if (showUnbudgeted) "Свернуть ▴" else "Показать ▾",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            if (showUnbudgeted) {
                items(unbudgetedRows, key = { "unb_$it" }) { name ->
                    val spent = md.spentByCategory[name] ?: 0L
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { vm.openCategoryOperations(name) },
                        shape = RoundedCornerShape(18.dp),
                        color = Sheet.glass(),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.dp, Sheet.border())
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryBadge(name, settings.categoryIcons, size = 30.dp)
                            Text(
                                name,
                                modifier = Modifier.weight(1f),
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                money(spent),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "›",
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Поля плана: иконка, название и сумма. Используется и в мастере настройки, и в редакторе плана. */
@Composable
fun PlanFields(
    names: List<String>,
    values: MutableMap<String, String>,
    currency: String,
    iconOverrides: Map<String, String> = emptyMap()
) {
    names.forEach { n ->
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CategoryBadge(n, iconOverrides, size = 32.dp)
            Text(n, Modifier.weight(1f), fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            MoneyField(values[n].orEmpty(), { values[n] = it }, currency, Modifier.width(140.dp))
        }
    }
}

/** Полноэкранный редактор плана на месяц. Значения подставляются из прошлого месяца. */
@Composable
fun PlanEditor(vm: BudgetViewModel, ym: YearMonth) {
    val categories by vm.categories.collectAsState()
    val plans by vm.plans.collectAsState()
    val settings by vm.settings.collectAsState()
    val cur = settings.currency
    val names = remember(categories) { Plans.orderedExpenseCategories(categories) }
    val suggestion = remember(plans, categories, ym) { Plans.suggest(plans, categories, ym) }
    val values = remember(ym) { mutableStateMapOf<String, String>() }
    androidx.compose.runtime.LaunchedEffect(ym, names, suggestion) {
        names.forEach { n ->
            if (values[n].isNullOrBlank()) {
                val v = suggestion[n] ?: 0L
                if (v > 0L) values[n] = Fmt.plain(v)
            }
        }
    }
    var income by remember(ym) {
        mutableStateOf(if (settings.monthlyIncome > 0) Fmt.plain(settings.monthlyIncome) else "")
    }
    val incomeCents = Fmt.parseCents(income) ?: 0L
    val totalIncomeWithAllowance = incomeCents + settings.fixedAllowance
    val total = names.sumOf { Fmt.parseCents(values[it].orEmpty()) ?: 0L }
    val free = totalIncomeWithAllowance - total

    BackHandler { vm.closePlan() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = { vm.closePlan() }) { Icon(AppIcons.Close, contentDescription = "Закрыть") }
                Icon(AppIcons.Plan, contentDescription = null, modifier = Modifier.size(22.dp))
                Text("План · " + Fmt.monthTitle(ym), style = MaterialTheme.typography.titleLarge)
            }
            MoneyField(income, { income = it }, "Основной доход в месяц, $cur")
            if (settings.fixedAllowance > 0L) {
                Text(
                    "+ фиксированное пособие ${Fmt.money(settings.fixedAllowance, cur, false)} учтётся автоматически",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PlanFields(names, values, cur, settings.categoryIcons)
            Banner("Итого", if (totalIncomeWithAllowance > 0 && free < 0) Tone.EXPENSE else Tone.INCOME) {
                KeyValueRow("План", Fmt.money(total, cur, false))
                if (totalIncomeWithAllowance > 0) {
                    KeyValueRow(if (free >= 0) "Свободно" else "Не хватает", Fmt.money(kotlin.math.abs(free), cur, false))
                }
            }
            Button(
                onClick = {
                    val map = HashMap<String, Long>()
                    names.forEach { n ->
                        val c = Fmt.parseCents(values[n].orEmpty()) ?: 0L
                        if (c > 0) map[n] = c
                    }
                    vm.savePlan(ym, map, incomeCents)
                },
                enabled = total > 0,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Готово") }
        }
    }
}
