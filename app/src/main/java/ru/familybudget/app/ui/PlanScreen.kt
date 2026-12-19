package ru.familybudget.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.Plans
import java.time.YearMonth
import kotlin.math.abs

/** Вкладка «План»: 3-слойный бюджет — обязательные и сплиты, лимиты на жизнь и резерв. */
@Composable
fun PlanScreen(vm: BudgetViewModel, padding: PaddingValues) {
    val plans by vm.plans.collectAsState()
    val settings by vm.settings.collectAsState()
    val monthState by vm.monthState.collectAsState()
    val today by vm.today.collectAsState()
    val cur = settings.currency
    val hidden = settings.hideAmounts
    fun money(cents: Long): String = if (hidden) "•••• $cur" else Fmt.money(cents, cur, false)

    val ym = vm.month
    val md = monthState.md
    val activeMandatory = monthState.activeMandatory
    val sortedMandatory = remember(activeMandatory, md.paid) {
        activeMandatory.sortedWith(compareBy<ru.familybudget.app.data.Mandatory> { it.id in md.paid }.thenBy { it.day }.thenBy { it.name })
    }
    val flexRows = remember(md.flexLimits, md.flexSpentByCategory) {
        md.flexLimits.keys.toList().sortedWith(
            compareByDescending<String> { name ->
                val lim = md.flexLimits[name] ?: 0L
                val sp = md.flexSpentByCategory[name] ?: 0L
                when {
                    lim > 0L && sp > lim -> 2
                    lim > 0L && (sp.toDouble() / lim.toDouble()) >= 0.85 -> 1
                    else -> 0
                }
            }.thenBy { Fmt.planRank(it) }
        )
    }
    val offPlanRows = remember(md.offPlanSpentByCategory) {
        md.offPlanSpentByCategory.entries
            .filter { it.value > 0L }
            .sortedByDescending { it.value }
            .map { it.key }
    }
    var showOffPlan by remember { mutableStateOf(false) }

    val hasPrevPlan = remember(plans, ym) {
        val prevYm = ym.minusMonths(1).toString()
        plans.any { it.ym == prevYm && it.amountCents > 0L }
    }
    val suggestedSetupYm = remember(today, plans, settings.monthSetupDoneYm) {
        val hasCurPlan = Plans.hasPlan(plans, YearMonth.from(today))
        Plans.suggestedSetupMonth(today, hasPlanForCurrentMonth = hasCurPlan)
            ?.takeIf { settings.monthSetupDoneYm != it.toString() }
    }

    val totalIncome = md.effectiveIncome.takeIf { it > 0L } ?: monthState.snap.effectiveIncome
    val combinedPlan = md.combinedPlanTotal
    val totalSpent = md.totalSpent
    val planRemaining = combinedPlan - totalSpent
    val reserve = totalIncome - combinedPlan
    val flexSpentTotal = remember(flexRows, md.flexSpentByCategory) {
        flexRows.sumOf { md.flexSpentByCategory[it] ?: 0L }
    }
    val paidMandCount = remember(activeMandatory, md.paid) {
        activeMandatory.count { it.id in md.paid }
    }

    val expenseColor = AppColors.expense()
    val incomeColor = AppColors.income()
    val warnColor = AppColors.warning()

    var showOffPlanInfo by remember { mutableStateOf(false) }
    if (showOffPlanInfo) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showOffPlanInfo = false },
            title = { Text("Траты без лимита") },
            text = {
                Text(
                    "В этом месяце потрачено ${money(md.offPlanSpent)} в категориях, для которых не задан отдельный лимит.\n\nОни уже включены в общую сумму «Потрачено» (${money(totalSpent)}) и уменьшают «Остаток плана» (${money(abs(planRemaining))}).",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showOffPlanInfo = false }) { Text("Понятно") }
            }
        )
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(
            start = AppSpacing.screenHorizontal,
            end = AppSpacing.screenHorizontal,
            top = AppSpacing.md,
            bottom = AppSpacing.listBottomClearance
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "plan_month") {
            MonthSwitcher(Fmt.monthTitle(ym), onPrev = { vm.shiftMonth(-1) }, onNext = { vm.shiftMonth(1) })
        }

        if (suggestedSetupYm != null) {
            item(key = "plan_month_setup_banner") {
                MonthSetupBanner(
                    targetYm = suggestedSetupYm,
                    onStart = { vm.openMonthSetup(suggestedSetupYm) },
                    onDismiss = { vm.dismissMonthSetup(suggestedSetupYm) }
                )
            }
        }

        // Главная карточка сводки плана (показываем, если есть план или обязательные платежи)
        if (combinedPlan > 0L) {
            item(key = "plan_stats") {
                val spentRatio = if (combinedPlan > 0L) (totalSpent.toFloat() / combinedPlan.toFloat()).coerceIn(0f, 1f) else 0f
                val spentPct = if (combinedPlan > 0L) kotlin.math.round(totalSpent.toDouble() * 100.0 / combinedPlan.toDouble()).toInt().coerceAtLeast(0) else 0
                val isOverPlan = planRemaining < 0L
                val isCurMonthStats = ym == YearMonth.from(today)
                val paceTickPlan = if (isCurMonthStats) (today.dayOfMonth.toFloat() / ym.lengthOfMonth().coerceAtLeast(1).toFloat()).coerceIn(0.03f, 0.97f) else null
                val savingsColor = AppColors.savings()
                val paceBarColor = when {
                    isOverPlan || spentPct > 95 -> expenseColor
                    spentPct >= 80 -> warnColor
                    else -> incomeColor
                }
                val headerStatusText = when {
                    isOverPlan -> "Перерасход плана"
                    spentPct > 95 -> "Почти выбран лимит"
                    spentPct >= 80 -> "Близко к лимиту"
                    else -> "В рамках плана"
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppRadius.cardShape,
                    color = Sheet.glass(),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = Sheet.cardBorder(),
                    shadowElevation = Sheet.cardElevation()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("План на месяц", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    headerStatusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = paceBarColor
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (hasPrevPlan) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(Sheet.inset())
                                            .clickable { vm.copyPlanFromPreviousMonth(ym) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            AppIcons.Copy,
                                            contentDescription = "Перенести с прошлого месяца",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Surface(
                                    shape = AppRadius.pillShape,
                                    color = Sheet.inset(),
                                    modifier = Modifier
                                        .clip(AppRadius.pillShape)
                                        .clickable { vm.openPlan(ym) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            AppIcons.Edit,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            "Изменить",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        // 3-колоночный KPI: План · Потрачено · Остаток плана
                        Surface(
                            shape = AppRadius.mediumShape,
                            color = Sheet.inset(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("План", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    Text(
                                        money(combinedPlan),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Потрачено", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    Text(
                                        money(totalSpent),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        if (!isOverPlan) "Остаток плана" else "Перерасход",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Text(
                                        (if (isOverPlan) "+" else "") + money(abs(planRemaining)),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (!isOverPlan) MaterialTheme.colorScheme.onSurface else expenseColor,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        GlowProgressBar(
                            progress = spentRatio,
                            color = paceBarColor,
                            height = 7.dp,
                            paceRatio = paceTickPlan
                        )

                        // Кольцо показывает только состав Плана: Обязательные + Лимиты (100% плана)
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlanDonutChart(
                                mandatoryCents = md.mandatoryPlanTotal,
                                flexCents = md.flexPlanTotal,
                                reserveCents = 0L,
                                centerLabel = "$spentPct%",
                                centerSub = "плана",
                                mandatoryColor = warnColor,
                                flexColor = savingsColor,
                                reserveColor = Color.Transparent,
                                sizeDp = 84.dp
                            )
                            Column(
                                Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                @Composable
                                fun LegendDotRow(dotColor: Color, label: String, amount: String, amountColor: Color = MaterialTheme.colorScheme.onSurface) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
                                        Text(
                                            label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            amount,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = amountColor,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                LegendDotRow(warnColor, "Обязательные", money(md.mandatoryPlanTotal))
                                LegendDotRow(savingsColor, "Лимиты", money(md.flexPlanTotal))
                                if (md.offPlanSpent > 0L) {
                                    Text(
                                        "В т.ч. без лимита: ${money(md.offPlanSpent)} ⓘ",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = warnColor,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { showOffPlanInfo = true }
                                            .padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        // Отдельная строка «Резерв от дохода» — не смешивается с кольцом плана
                        if (totalIncome > 0L) {
                            val resColor = if (reserve >= 0L) savingsColor else expenseColor
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = resColor.copy(alpha = if (LocalAdaptiveDark.current) 0.14f else 0.08f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        if (reserve >= 0L) "Резерв от дохода" else "Превышение дохода",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        (if (reserve >= 0L) "+" else "−") + money(abs(reserve)),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = resColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Если лимитов на этот месяц ещё нет — предлагаем настроить месяц или скопировать прошлый
        if (!md.hasPlan) {
            item(key = "plan_empty") {
                Banner(
                    if (activeMandatory.isNotEmpty()) "Лимиты на жизнь ещё не заданы" else "Плана на месяц ещё нет",
                    Tone.WARN,
                    icon = AppIcons.Plan
                ) {
                    Text(
                        if (activeMandatory.isNotEmpty())
                            "Обязательные платежи уже учтены (${money(md.mandatoryPlanTotal)}). Добавьте лимиты на продукты, транспорт и прочее."
                        else
                            "Заполните доход, премию и лимиты по категориям на месяц."
                    )
                    Button(
                        onClick = { vm.openMonthSetup(ym) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(AppIcons.Calendar, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Настроить месяц")
                        }
                    }
                    if (hasPrevPlan) {
                        OutlinedButton(
                            onClick = { vm.copyPlanFromPreviousMonth(ym) },
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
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
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                    ) { Text("Задать лимиты вручную") }
                }
            }
        }

        // Слой 1: Обязательные и сплиты (единый статус с Главной, клик переключает оплату)
        if (sortedMandatory.isNotEmpty()) {
            val paidMandSum = sortedMandatory.filter { it.id in md.paid }.sumOf { it.amountCents }
            val nextUnpaidId = sortedMandatory.firstOrNull { it.id !in md.paid }?.id
            item(key = "plan_mandatory_header") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AtelierMonoCaption("Обязательные и сплиты")
                    Text(
                        "Оплачено ${money(paidMandSum)} из ${money(md.mandatoryPlanTotal)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item(key = "plan_mandatory_card") {
                val mandRatio = if (md.mandatoryPlanTotal > 0L) (paidMandSum.toFloat() / md.mandatoryPlanTotal.toFloat()).coerceIn(0f, 1f) else 0f
                val isCurMonth = ym == YearMonth.from(today)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = Sheet.glass(),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = Sheet.cardBorder(),
                    shadowElevation = Sheet.cardElevation()
                ) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        GlowProgressBar(
                            progress = mandRatio,
                            color = incomeColor,
                            height = 5.dp,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                        sortedMandatory.forEachIndexed { idx, m ->
                            if (idx > 0) AtelierDottedDivider(Modifier.padding(horizontal = 16.dp))
                            val isPaid = m.id in md.paid
                            val isNext = !isPaid && m.id == nextUnpaidId
                            val catName = m.category.ifBlank { m.name }
                            val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                            val daysUntil = if (isCurMonth && !isPaid) {
                                val dueDay = m.day.coerceIn(1, ym.lengthOfMonth())
                                dueDay - today.dayOfMonth
                            } else null
                            val urgencyText = when {
                                daysUntil == null -> if (isNext) "Следующий" else null
                                daysUntil < 0 -> "Просрочен"
                                daysUntil == 0 -> "Сегодня"
                                daysUntil == 1 -> "Завтра"
                                daysUntil in 2..3 -> "Через $daysUntil дн."
                                isNext -> "Следующий"
                                else -> null
                            }
                            val urgencyColor = when {
                                daysUntil != null && daysUntil <= 0 -> expenseColor
                                daysUntil != null && daysUntil in 1..3 -> warnColor
                                else -> MaterialTheme.colorScheme.primary
                            }
                            val rowAlpha = if (isPaid) 0.56f else 1f
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                        vm.toggleMandatory(m, ym, !isPaid)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(Modifier.size(32.dp)) {
                                    CategoryBadge(catName, settings.categoryIcons, size = 32.dp)
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        m.name,
                                        fontWeight = if (isPaid) FontWeight.Medium else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = rowAlpha)
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            "до ${m.day}-го",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = rowAlpha)
                                        )
                                        if (urgencyText != null) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = urgencyColor.copy(alpha = 0.12f)
                                            ) {
                                                Text(
                                                    urgencyText,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = urgencyColor
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    money(m.amountCents),
                                    fontSize = 13.sp,
                                    fontWeight = if (isPaid) FontWeight.Medium else FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = rowAlpha)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = if (isPaid) incomeColor.copy(alpha = 0.82f) else Color.Transparent,
                                    border = BorderStroke(
                                        1.5.dp,
                                        if (isPaid) incomeColor.copy(alpha = 0.82f) else MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    if (isPaid) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                "✓",
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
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

        // Слой 2: Лимиты на жизнь
        if (flexRows.isNotEmpty()) {
            item(key = "plan_flex_header") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AtelierMonoCaption("Лимиты на жизнь")
                    Text(
                        "Потрачено ${money(flexSpentTotal)} из ${money(md.flexPlanTotal)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        items(flexRows, key = { "flex_$it" }) { name ->
            val plan = md.flexLimits[name] ?: 0L
            val spent = md.flexSpentByCategory[name] ?: 0L
            val ratio = if (plan > 0L) spent.toFloat() / plan.toFloat() else 0f
            val over = plan > 0L && spent > plan
            val exactDone = plan > 0L && spent == plan
            val rawPct = if (plan > 0L) kotlin.math.round(spent.toDouble() * 100.0 / plan.toDouble()).toInt() else 0
            val pct = when {
                plan <= 0L -> 0
                over -> rawPct.coerceAtLeast(101)
                exactDone -> 100
                else -> rawPct.coerceIn(0, 99)
            }
            val isCurMonthFlex = ym == YearMonth.from(today)
            val isBillCat = Fmt.isBill(name)
            val elapsedRatio = if (isCurMonthFlex) (today.dayOfMonth.toFloat() / ym.lengthOfMonth().coerceAtLeast(1).toFloat()).coerceIn(0.03f, 0.97f) else null
            val elapsedPct = if (elapsedRatio != null) (elapsedRatio * 100f).toInt() else 100
            val paceFast = isCurMonthFlex && !isBillCat && !over && !exactDone && spent > 0L && elapsedPct in 10..85 && pct > elapsedPct + 20
            val nearLimit = !over && !exactDone && (pct >= 85 || paceFast)

            val statusText = when {
                over -> "$pct% · перерасход лимита"
                exactDone -> "100% · лимит выбран"
                paceFast -> "$pct% · быстрее темпа месяца"
                pct >= 85 -> "$pct% · близко к лимиту"
                spent == 0L -> "0% · трат пока нет"
                else -> "$pct% · в рамках плана"
            }
            val statusColor = when {
                over || pct > 95 -> expenseColor
                nearLimit -> warnColor
                exactDone -> incomeColor
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val statusIcon = when {
                over -> AppIcons.Flame
                exactDone -> AppIcons.CheckBadge
                nearLimit -> AppIcons.Warning
                spent == 0L -> null
                else -> AppIcons.CheckBadge
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AppRadius.cardShape)
                    .clickable { vm.openCategoryOperations(name) },
                shape = AppRadius.cardShape,
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = Sheet.cardBorder(),
                shadowElevation = Sheet.cardElevation()
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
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
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "${money(spent)} / ${money(plan)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            val diff = plan - spent
                            Text(
                                if (diff >= 0L) "Осталось ${money(diff)}"
                                else "Перерасход +${money(-diff)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (diff >= 0L) incomeColor else expenseColor
                            )
                        }
                    }
                    GlowProgressBar(
                        progress = ratio.coerceIn(0f, 1f),
                        color = when {
                            over || pct > 95 -> expenseColor
                            nearLimit -> warnColor
                            else -> incomeColor
                        },
                        height = 6.dp,
                        paceRatio = if (!isBillCat) elapsedRatio else null
                    )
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
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor
                            )
                        }
                        Text(
                            "Операции ›",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }

        // Слой 3: Траты вне плана
        if (offPlanRows.isNotEmpty()) {
            item(key = "plan_unbudgeted_toggle") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { showOffPlan = !showOffPlan },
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
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                "Вне плана (${offPlanRows.size})",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Потрачено ${money(md.offPlanSpent)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = warnColor
                            )
                        }
                        Text(
                            if (showOffPlan) "Свернуть ▴" else "Показать ▾",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            if (showOffPlan) {
                items(offPlanRows, key = { "unb_$it" }) { name ->
                    val spent = md.offPlanSpentByCategory[name] ?: 0L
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
                                fontWeight = FontWeight.Medium,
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
    val mandatoryAll by vm.mandatory.collectAsState()
    val settings by vm.settings.collectAsState()
    val cur = settings.currency
    val activeMandatory = remember(mandatoryAll, settings.mandatoryEndMonths, ym) {
        mandatoryAll.filter { settings.isMandatoryActive(it.name, ym) && it.amountCents > 0L }
    }
    val mandatoryTotal = remember(activeMandatory) { activeMandatory.sumOf { it.amountCents } }
    val allNames = remember(categories) { Plans.orderedExpenseCategories(categories) }
    val names = remember(allNames, activeMandatory) {
        allNames.filter { name -> Plans.mandatorySumForCategory(name, activeMandatory) <= 0L }
    }
    val suggestion = remember(plans, categories, ym) { Plans.suggest(plans, categories, ym) }
    val values = remember(ym) { mutableStateMapOf<String, String>() }
    LaunchedEffect(ym, names, suggestion) {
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
    val flexTotal = names.sumOf { Fmt.parseCents(values[it].orEmpty()) ?: 0L }
    val combinedTotal = mandatoryTotal + flexTotal
    val reserve = totalIncomeWithAllowance - combinedTotal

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
            if (activeMandatory.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Sheet.glass(),
                    border = BorderStroke(1.dp, Sheet.border()),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Обязательные и сплиты (${activeMandatory.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Text("Учитываются в плане автоматически", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(Fmt.money(mandatoryTotal, cur, false), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
            PlanFields(names, values, cur, settings.categoryIcons)
            Banner("Итого", if (totalIncomeWithAllowance > 0 && reserve < 0) Tone.EXPENSE else Tone.INCOME) {
                if (mandatoryTotal > 0L) {
                    KeyValueRow("Обязательные и сплиты", Fmt.money(mandatoryTotal, cur, false))
                }
                KeyValueRow("Лимиты на жизнь", Fmt.money(flexTotal, cur, false))
                KeyValueRow("Всего план", Fmt.money(combinedTotal, cur, false))
                if (totalIncomeWithAllowance > 0) {
                    KeyValueRow(
                        if (reserve >= 0) "В резерв по плану" else "Дефицит плана",
                        (if (reserve >= 0) "+" else "−") + Fmt.money(abs(reserve), cur, false)
                    )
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
                enabled = flexTotal > 0L || mandatoryTotal > 0L,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Готово") }
        }
    }
}
