package ru.familybudget.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.data.AppSettings
import ru.familybudget.app.logic.BudgetControl
import ru.familybudget.app.logic.BudgetPaceStatus
import ru.familybudget.app.logic.BudgetSnapshot
import ru.familybudget.app.logic.DepositInfo
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.MonthData
import ru.familybudget.app.logic.PaceComparison
import ru.familybudget.app.logic.Stats
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

/**
 * Главная карточка бюджета в стиле Thermal Atelier (Концепт A):
 * - матовый бумажный/графитовый тикет без градиентного фона,
 * - встроенный моно-переключатель месяца и прямоугольный штамп статуса,
 * - плакатная цифра свободного остатка + живая 31-дневная спектрограмма трат,
 * - перфорированная линия отрыва с вырезами по краям,
 * - 3 технические колонки метрик (Лимит/день, На неделю, Темп vs прошлый месяц).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeHeroBudgetCard(
    vm: BudgetViewModel,
    ym: YearMonth,
    budgetSnap: BudgetSnapshot,
    md: MonthData,
    settings: AppSettings,
    today: LocalDate,
    depositInfos: List<DepositInfo>,
    savings: Long,
    expectedInterest: Long,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onEditHero: () -> Unit,
    money: (Long, Boolean) -> String,
    paceComparison: PaceComparison? = null
) {
    val snap = budgetSnap
    var limitHint by remember { mutableStateOf<String?>(null) }
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val okColor = AppColors.income()
    val alertColor = AppColors.expense()
    val warnColor = AppColors.warning()
    val savingsColor = AppColors.savings()

    val stampColor = when (snap.status) {
        BudgetPaceStatus.NO_BUDGET -> muted
        BudgetPaceStatus.EXCEEDED -> alertColor
        BudgetPaceStatus.RISK -> alertColor
        BudgetPaceStatus.ABOVE_PACE -> warnColor
        BudgetPaceStatus.ON_TRACK -> okColor
    }
    val stampLabel = when (snap.status) {
        BudgetPaceStatus.NO_BUDGET -> "Нет плана"
        BudgetPaceStatus.EXCEEDED -> "Превышение"
        BudgetPaceStatus.RISK -> "Риск"
        BudgetPaceStatus.ABOVE_PACE -> "Быстрее плана"
        BudgetPaceStatus.ON_TRACK -> "В норме"
    }

    val dailyExpenses = remember(md.ops, ym) { Stats.dailyExpenses(md.ops, ym) }
    val isCurrentMonth = ym == YearMonth.from(today)
    val isPastMonth = ym.isBefore(YearMonth.from(today))

    var showStrategySheet by remember { mutableStateOf(false) }
    val savingsStrategies = remember(snap, settings.currency, snap.effectiveIncome, settings.savingsPercent) {
        BudgetControl.buildSavingsStrategies(
            snap = snap,
            cur = settings.currency,
            totalIncomeCents = snap.effectiveIncome,
            customPercent = settings.savingsPercent
        )
    }
    val activeStrategy = remember(savingsStrategies, settings.savingsStrategyId) {
        BudgetControl.resolveActiveSavingsStrategy(savingsStrategies, settings.savingsStrategyId)
    }
    val reserveActive = settings.reserveSavingsInDaily &&
        !isPastMonth &&
        snap.monthlyLimit > 0L &&
        snap.remainingMonth > 0L &&
        activeStrategy.achievableCents > 0L

    val effectiveRemainingMonth = if (reserveActive) {
        (snap.remainingMonth - activeStrategy.achievableCents).coerceAtLeast(0L)
    } else snap.remainingMonth
    val effectiveDailyLimit = if (reserveActive) activeStrategy.dailyTargetCents else snap.dailyLimit
    val effectiveTodayVal = if (reserveActive) {
        if (snap.isCurrentMonth) activeStrategy.dailyTargetCents - snap.spentToday else activeStrategy.dailyTargetCents
    } else {
        if (snap.isCurrentMonth) snap.remainingToday else snap.dailyLimit
    }
    val effectiveWeeklyLimit = if (reserveActive) {
        if (snap.daysLeft <= 0 || snap.weekDaysCount >= snap.daysLeft) effectiveRemainingMonth
        else Math.round(effectiveRemainingMonth.toDouble() * snap.weekDaysCount.toDouble() / snap.daysLeft.toDouble())
            .coerceAtMost(effectiveRemainingMonth)
    } else snap.weeklyLimit
    val effectiveTomorrowLimit = if (reserveActive) {
        if (snap.daysLeft > 1) effectiveRemainingMonth / (snap.daysLeft - 1) else 0L
    } else snap.tomorrowDailyLimit

    if (showStrategySheet) {
        SavingsStrategySheet(
            snap = snap,
            cur = settings.currency,
            activeStrategyId = activeStrategy.id,
            initialCustomPercent = settings.savingsPercent,
            initialReserveInDaily = settings.reserveSavingsInDaily,
            money = money,
            onApply = { strategyId, customPct, reserveInDaily ->
                vm.setSavingsStrategy(
                    strategyId = strategyId,
                    customPercent = customPct,
                    reserveInDaily = reserveInDaily
                )
            },
            onDismiss = { showStrategySheet = false }
        )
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

    val isDark = LocalAdaptiveDark.current
    val heroBg = AppColors.heroGradient()
    val heroAccent = AppColors.heroAccent()
    val onHero = ink
    val onHeroMuted = muted
    val onHeroDivider = Sheet.border()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Компактная строка периода и статуса над картой — разгружает главный блок
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Sheet.glass(),
                contentColor = ink,
                border = Sheet.cardBorder(),
                shadowElevation = Sheet.cardElevation()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onPrevMonth)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(AppIcons.ChevronLeft, contentDescription = "Предыдущий месяц", tint = muted, modifier = Modifier.size(15.dp))
                    }
                    Text(
                        Fmt.monthTitle(ym),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = ink,
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onNextMonth)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(AppIcons.ChevronRight, contentDescription = "Следующий месяц", tint = muted, modifier = Modifier.size(15.dp))
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = stampColor.copy(alpha = if (isDark) 0.18f else 0.12f)
            ) {
                Text(
                    stampLabel,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = stampColor,
                    maxLines = 1
                )
            }
        }

        val ticketShape = RoundedCornerShape(24.dp)
        Surface(
            shape = ticketShape,
            color = AppColors.heroBaseColor(),
            contentColor = onHero,
            border = BorderStroke(1.dp, Sheet.border()),
            shadowElevation = Sheet.cardElevation(),
            modifier = Modifier
                .fillMaxWidth()
                .clip(ticketShape)
                .combinedClickable(
                    onClick = {},
                    onLongClick = { onEditHero() }
                )
        ) {
            Box(Modifier.fillMaxWidth().background(heroBg)) {
                HeroCardWavePattern(
                    accentColor = heroAccent,
                    isDarkSurface = isDark,
                    modifier = Modifier.matchParentSize()
                )
                Column(Modifier.fillMaxWidth()) {
                    // Верхняя секция: подпись + доход справа, крупная цифра остатка и плавный график
                    Column(
                        Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    when {
                                        reserveActive -> "Свободно сверх подушки ⓘ"
                                        snap.monthlyLimit > 0L -> "Свободный остаток ⓘ"
                                        else -> "Потрачено за месяц ⓘ"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = onHeroMuted,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            val baseLine = if (snap.effectiveIncome > 0L) {
                                                val interestNote = if (!settings.excludeInterestFromIncome && md.depositInterestCents > 0L) {
                                                    "\n(включая % по вкладам: +${money(md.depositInterestCents, false)})"
                                                } else ""
                                                "Доход месяца: ${money(snap.effectiveIncome, false)}$interestNote"
                                            } else {
                                                "План трат на месяц: ${money(md.budget, false)}"
                                            }
                                            val cushionLine = if (reserveActive) {
                                                "\n− В подушку (${activeStrategy.name}): ${money(activeStrategy.achievableCents, false)}\n= Свободно сверх подушки: ${money(effectiveRemainingMonth, false)}"
                                            } else ""
                                            limitHint = "Прозрачный расчёт на месяц:\n\n" +
                                                "$baseLine\n" +
                                                "− Обязательные платежи: ${money(snap.mandatoryTotal, false)}\n" +
                                                "= Свободный бюджет: ${money(snap.monthlyLimit, false)}\n" +
                                                "− Потрачено свободных: ${money(snap.spentMonth, false)}\n" +
                                                "= Осталось: ${money(snap.remainingMonth, false)}$cushionLine"
                                        }
                                        .padding(vertical = 2.dp)
                                )
                                if (snap.effectiveIncome > 0L) {
                                    Text(
                                        "Доход ${money(snap.effectiveIncome, false)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = onHeroMuted,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }

                            val targetHeroCents = if (snap.monthlyLimit > 0L) effectiveRemainingMonth else snap.spentMonth
                            var displayedHeroCents by remember { mutableStateOf(targetHeroCents) }
                            val animProgress = remember { androidx.compose.animation.core.Animatable(1f) }
                            LaunchedEffect(targetHeroCents) {
                                val start = displayedHeroCents
                                if (start != targetHeroCents) {
                                    animProgress.snapTo(0f)
                                    animProgress.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing)) {
                                        displayedHeroCents = start + ((targetHeroCents - start).toDouble() * value.toDouble()).toLong()
                                    }
                                    displayedHeroCents = targetHeroCents
                                }
                            }
                            val heroFormatted = money(displayedHeroCents, false)
                            val curSymbol = settings.currency
                            val mainColor = if (snap.monthlyLimit > 0L && effectiveRemainingMonth < 0L) alertColor else onHero
                            val heroAnnotated = remember(heroFormatted, curSymbol, mainColor, onHeroMuted) {
                                androidx.compose.ui.text.buildAnnotatedString {
                                    val idx = heroFormatted.lastIndexOf(curSymbol)
                                    if (idx > 0 && curSymbol.isNotEmpty()) {
                                        append(heroFormatted.substring(0, idx))
                                        pushStyle(
                                            androidx.compose.ui.text.SpanStyle(
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = onHeroMuted
                                            )
                                        )
                                        append(heroFormatted.substring(idx))
                                        pop()
                                    } else {
                                        append(heroFormatted)
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onEditHero() }
                                        .padding(vertical = 1.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        heroAnnotated,
                                        style = MaterialTheme.typography.displaySmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = mainColor,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = AppIcons.Edit,
                                        contentDescription = "Редактировать бюджет",
                                        tint = onHeroMuted.copy(alpha = 0.75f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (settings.homeChartExpanded) heroAccent.copy(alpha = if (isDark) 0.22f else 0.14f) else Sheet.inset(),
                                    border = BorderStroke(
                                        1.dp,
                                        if (settings.homeChartExpanded) heroAccent.copy(alpha = 0.45f) else Sheet.border()
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { vm.setHomeChartExpanded(!settings.homeChartExpanded) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.ChartUp,
                                            contentDescription = "График трат",
                                            tint = if (settings.homeChartExpanded) heroAccent else onHeroMuted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            if (settings.homeChartExpanded) "Скрыть" else "График",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (settings.homeChartExpanded) heroAccent else onHeroMuted,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            if (snap.monthlyLimit > 0L) {
                                val mandatoryPart = if (snap.mandatoryTotal > 0L) " · обяз. ${money(snap.mandatoryTotal, false)}" else ""
                                val pctPart = if (settings.homeChartExpanded) " (${BudgetControl.formatPercent(snap.usedPercent)})" else ""
                                Text(
                                    "Потрачено ${money(snap.spentMonth, false)} из ${money(snap.monthlyLimit, false)}$pctPart$mandatoryPart",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = onHeroMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Компактная полоска прогресса (когда график свёрнут) или интерактивный график по тапу
                        if (!settings.homeChartExpanded && snap.monthlyLimit > 0L) {
                            val daysInMonth = ym.lengthOfMonth().coerceAtLeast(1)
                            val paceTick = if (isCurrentMonth) (today.dayOfMonth.toFloat() / daysInMonth.toFloat()).coerceIn(0.03f, 0.97f) else null
                            val barColor = if (snap.usedPercent > 100.0) alertColor else heroAccent
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                GlowProgressBar(
                                    progress = (snap.usedPercent / 100.0).toFloat().coerceIn(0f, 1f),
                                    color = barColor,
                                    trackColor = Sheet.inset(),
                                    height = 7.dp,
                                    paceRatio = paceTick
                                )
                                if (isCurrentMonth) {
                                    val elapsedPct = ((today.dayOfMonth.toDouble() / daysInMonth.toDouble()) * 100.0).roundToInt()
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Расходы ${BudgetControl.formatPercent(snap.usedPercent)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = barColor,
                                            maxLines = 1
                                        )
                                        Text(
                                            "● ${today.dayOfMonth} ${Fmt.shortMonth(ym.monthValue).lowercase()} · $elapsedPct% месяца",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = onHeroMuted,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        val dayTopCategories = remember(md.ops, ym) {
                            val count = ym.lengthOfMonth().coerceIn(28, 31)
                            val byDay = Array(count) { HashMap<String, Long>() }
                            md.ops.forEach { op ->
                                if (op.type == ru.familybudget.app.data.OpType.EXPENSE && op.mandatoryId == null) {
                                    val d = LocalDate.ofEpochDay(op.date)
                                    if (YearMonth.from(d) == ym) {
                                        val idx = d.dayOfMonth - 1
                                        if (idx in 0 until count) {
                                            val catName = op.category.trim().ifBlank { "Прочее" }
                                            byDay[idx][catName] = (byDay[idx][catName] ?: 0L) + op.amountCents
                                        }
                                    }
                                }
                            }
                            byDay.map { m -> m.maxByOrNull { it.value }?.key.orEmpty() }
                        }

                        AnimatedVisibility(
                            visible = settings.homeChartExpanded,
                            enter = fadeIn(tween(220)) + expandVertically(tween(240)),
                            exit = fadeOut(tween(160)) + shrinkVertically(tween(200))
                        ) {
                            SmoothSpendAreaChart(
                                dailyCents = dailyExpenses,
                                daysInMonth = ym.lengthOfMonth(),
                                todayDay = today.dayOfMonth,
                                isCurrentMonth = isCurrentMonth,
                                isPastMonth = isPastMonth,
                                lineColor = heroAccent,
                                dailyLimitCents = effectiveDailyLimit,
                                dayTopCategories = dayTopCategories,
                                monthShortName = Fmt.shortMonth(ym.monthValue),
                                formatMoney = { cents -> money(cents, false) }
                            )
                        }
                    }

                    // Нижняя секция: лёгкий островок с 3 метриками + компактная строка «Подушка»
                    Column(
                        Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 0.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Sheet.inset().copy(alpha = if (isDark) 0.72f else 0.78f),
                            contentColor = onHero,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                val todayVal = effectiveTodayVal
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            val reserveNote = if (reserveActive) {
                                                "\n\nУчтён резерв на подушку (${activeStrategy.name}: ${money(activeStrategy.achievableCents, false)})."
                                            } else ""
                                            limitHint = "Осталось на сегодня = Дневной лимит (${money(effectiveDailyLimit, false)}) − Потрачено сегодня (${money(snap.spentToday, false)}).\n\nС завтрашнего дня лимит пересчитается на ${money(effectiveTomorrowLimit, false)}/день с учётом всех сегодняшних трат.\n\nОбязательные платежи (${money(snap.mandatoryTotal, false)}) отложены отдельно.$reserveNote"
                                        }
                                        .padding(end = 6.dp, top = 2.dp, bottom = 2.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        when {
                                            !snap.isCurrentMonth -> "В день"
                                            todayVal < 0L -> "Сверх дня ⓘ"
                                            else -> "Сегодня ⓘ"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = onHeroMuted,
                                        maxLines = 1
                                    )
                                    Text(
                                        if (snap.monthlyLimit > 0L) money(todayVal, false) else "—",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (snap.isCurrentMonth && todayVal < 0L) alertColor else onHero,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    if (snap.isCurrentMonth && snap.monthlyLimit > 0L) {
                                        Text(
                                            when {
                                                reserveActive -> "лимит ${money(effectiveDailyLimit, false)}"
                                                snap.spentToday > 0L -> "траты ${money(snap.spentToday, false)}"
                                                else -> "из ${money(effectiveDailyLimit, false)}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = onHeroMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Box(
                                    Modifier
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                        .width(1.dp)
                                        .height(40.dp)
                                        .background(onHeroDivider)
                                )

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            limitHint = "Ориентир на ${snap.weekDaysCount} дн. — пропорциональная доля текущего остатка месяца (${money(effectiveRemainingMonth.coerceAtLeast(0L), false)} ÷ ${snap.daysLeft.coerceAtLeast(1)} дн. × ${snap.weekDaysCount}).\n\nЗавтрашний дневной ориентир: ${money(effectiveTomorrowLimit, false)}/д."
                                        }
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text("На ${snap.weekDaysCount} дн. ⓘ", style = MaterialTheme.typography.labelSmall, color = onHeroMuted, maxLines = 1)
                                    Text(
                                        if (snap.monthlyLimit > 0L) money(effectiveWeeklyLimit, false) else "—",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (snap.monthlyLimit > 0L) onHero else onHeroMuted,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        when {
                                            snap.monthlyLimit <= 0L -> "нет плана"
                                            snap.isCurrentMonth && snap.daysLeft > 1 -> "завтра ${money(effectiveTomorrowLimit, false)}"
                                            else -> "до конца мес."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = onHeroMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Box(
                                    Modifier
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                        .width(1.dp)
                                        .height(40.dp)
                                        .background(onHeroDivider)
                                )

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 6.dp, top = 2.dp, bottom = 2.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    if (paceComparison != null) {
                                        val pctInt = paceComparison.deltaPercent.roundToInt()
                                        val isBetter = paceComparison.deltaCents <= 0L
                                        Text("К ${Fmt.shortMonth(paceComparison.prevYm.monthValue)}", style = MaterialTheme.typography.labelSmall, color = onHeroMuted, maxLines = 1)
                                        Text(
                                            "${if (pctInt > 0) "+" else ""}$pctInt%",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isBetter) okColor else alertColor,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            if (isBetter) "экономнее" else "быстрее",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = onHeroMuted,
                                            maxLines = 1
                                        )
                                    } else {
                                        Text("Вклады", style = MaterialTheme.typography.labelSmall, color = onHeroMuted, maxLines = 1)
                                        Text(
                                            if (depositInfos.isNotEmpty()) money(savings, false) else "—",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (depositInfos.isNotEmpty()) savingsColor else onHeroMuted,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            if (expectedInterest > 0L) "+${money(expectedInterest, false)}/м" else "накопления",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = onHeroMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Компактная кликабельная строка «Подушка» — открывает выбор стратегии накоплений
                        if (!isPastMonth) {
                            val dotColor = when (activeStrategy.pace) {
                                BudgetControl.SavingsStrategyPace.ON_TRACK,
                                BudgetControl.SavingsStrategyPace.REALISTIC -> okColor
                                BudgetControl.SavingsStrategyPace.SLOW_DOWN -> warnColor
                                BudgetControl.SavingsStrategyPace.STRICT -> alertColor
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = okColor.copy(alpha = if (isDark) 0.13f else 0.08f),
                                border = BorderStroke(1.dp, okColor.copy(alpha = if (isDark) 0.28f else 0.22f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { showStrategySheet = true }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(okColor.copy(alpha = if (isDark) 0.22f else 0.15f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.Shield,
                                                contentDescription = "Стратегия подушки",
                                                tint = okColor,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    "Подушка · ${activeStrategy.name}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = onHero,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Box(
                                                    Modifier
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(dotColor)
                                                )
                                            }
                                            Text(
                                                if (snap.monthlyLimit > 0L && snap.remainingMonth > 0L) {
                                                    "Цель дня: до ${money(activeStrategy.dailyTargetCents, false)} → +${money(activeStrategy.achievableCents, false)}/мес"
                                                } else {
                                                    "Нажмите, чтобы выбрать стратегию накоплений"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = onHeroMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            "${activeStrategy.targetPercent}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = okColor,
                                            maxLines = 1
                                        )
                                        Icon(
                                            imageVector = AppIcons.ChevronRight,
                                            contentDescription = "Выбрать стратегию",
                                            tint = onHeroMuted,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (snap.status == BudgetPaceStatus.ABOVE_PACE || snap.status == BudgetPaceStatus.RISK || snap.status == BudgetPaceStatus.EXCEEDED) {
                            Text(
                                snap.status.message,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = stampColor,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }

                        // Компактный футер вкладов (только когда правая колонка занята сравнением темпа)
                        if (paceComparison != null && depositInfos.isNotEmpty()) {
                            val interestPart = if (expectedInterest > 0) " (+${money(expectedInterest, false)}/м)" else ""
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = AppIcons.Bank,
                                    contentDescription = null,
                                    tint = savingsColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Box(Modifier.width(5.dp))
                                Text(
                                    "${money(savings, false)}$interestPart",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = savingsColor,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Плавно всплывающий совет по стратегиям выхода в плюс в стиле Thermal Atelier.
 */
@Composable
internal fun PlusStrategyAdviceCard(
    budgetSnap: BudgetSnapshot,
    settings: AppSettings,
    cur: String
) {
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
        visible = visible && !dismissed && !settings.hideAmounts && advices.isNotEmpty(),
        enter = fadeIn(tween(380)) + expandVertically(tween(380)) + slideInVertically(tween(380)) { -it / 4 },
        exit = fadeOut(tween(220)) + shrinkVertically(tween(220))
    ) {
        val advice = advices[strategyIdx % advices.size]
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Sheet.glass(),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, Sheet.border()),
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
                Icon(
                    imageVector = AppIcons.Bulb,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 2.dp).size(18.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AtelierMonoCaption(advice.strategy)
                        if (advices.size > 1) {
                            Text(
                                "${(strategyIdx % advices.size) + 1}/${advices.size} ›",
                                fontFamily = AtelierMonoFamily,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        advice.headline,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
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
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { dismissed = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = "Скрыть совет",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}
