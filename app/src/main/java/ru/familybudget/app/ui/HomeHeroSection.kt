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

    val ticketShape = RoundedCornerShape(24.dp)
    Surface(
        shape = ticketShape,
        color = Sheet.glass(),
        contentColor = ink,
        border = Sheet.cardBorder(),
        shadowElevation = Sheet.cardElevation(),
        modifier = Modifier
            .fillMaxWidth()
            .clip(ticketShape)
            .combinedClickable(
                onClick = {},
                onLongClick = { onEditHero() }
            )
    ) {
        Column(Modifier.fillMaxWidth()) {
            // Тонкая акцентная полоса статуса сверху карточки
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(stampColor.copy(alpha = 0.80f))
            )

            // Верхняя секция: месяц + статус + остаток + спектрограмма
            Column(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Строка 1: переключение месяца + мягкий бейдж статуса
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onPrevMonth)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(AppIcons.ChevronLeft, contentDescription = "Предыдущий месяц", tint = muted, modifier = Modifier.size(16.dp))
                        }
                        Text(
                            Fmt.monthTitle(ym),
                            style = MaterialTheme.typography.titleSmall,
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
                            Icon(AppIcons.ChevronRight, contentDescription = "Следующий месяц", tint = muted, modifier = Modifier.size(16.dp))
                        }
                    }

                    AtelierStampBadge(text = stampLabel, color = stampColor)
                }

                // Строка 2: свободный остаток с приглушённой валютой и кликом на формулу
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        if (snap.monthlyLimit > 0L) "Свободный остаток ⓘ" else "Потрачено за месяц ⓘ",
                        style = MaterialTheme.typography.labelMedium,
                        color = muted,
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
                                limitHint = "Прозрачный расчёт на месяц:\n\n" +
                                    "$baseLine\n" +
                                    "− Обязательные платежи: ${money(snap.mandatoryTotal, false)}\n" +
                                    "= Свободный бюджет: ${money(snap.monthlyLimit, false)}\n" +
                                    "− Потрачено свободных: ${money(snap.spentMonth, false)}\n" +
                                    "= Осталось: ${money(snap.remainingMonth, false)}"
                            }
                            .padding(vertical = 2.dp)
                    )

                    val targetHeroCents = if (snap.monthlyLimit > 0L) snap.remainingMonth else snap.spentMonth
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
                    val mainColor = if (snap.monthlyLimit > 0L && snap.remainingMonth < 0L) alertColor else ink
                    val heroAnnotated = remember(heroFormatted, curSymbol, mainColor, muted) {
                        androidx.compose.ui.text.buildAnnotatedString {
                            val idx = heroFormatted.lastIndexOf(curSymbol)
                            if (idx > 0 && curSymbol.isNotEmpty()) {
                                append(heroFormatted.substring(0, idx))
                                pushStyle(
                                    androidx.compose.ui.text.SpanStyle(
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = muted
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
                        modifier = Modifier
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
                            tint = muted.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    if (snap.monthlyLimit > 0L) {
                        val mandatoryPart = if (snap.mandatoryTotal > 0L) " · обяз. ${money(snap.mandatoryTotal, false)}" else ""
                        Text(
                            "Потрачено ${money(snap.spentMonth, false)} из ${money(snap.monthlyLimit, false)} (${BudgetControl.formatPercent(snap.usedPercent)})$mandatoryPart",
                            style = MaterialTheme.typography.bodySmall,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Строка 3: живая 31-дневная спектрограмма трат с линией дневного лимита
                DailySpendSpectrogram(
                    dailyCents = dailyExpenses,
                    daysInMonth = ym.lengthOfMonth(),
                    todayDay = today.dayOfMonth,
                    isCurrentMonth = isCurrentMonth,
                    isPastMonth = isPastMonth,
                    dailyLimitCents = snap.dailyLimit,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            // Нижняя секция: мягкий тонированный островок с 3 метриками
            Column(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 0.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Sheet.inset(),
                    contentColor = ink,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                    val todayVal = if (snap.isCurrentMonth) snap.remainingToday else snap.dailyLimit
                    // Колонка 1: На сегодня / Лимит дня
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                limitHint = "Осталось на сегодня = Дневной лимит на начало дня (${money(snap.dailyLimit, false)}) − Потрачено сегодня (${money(snap.spentToday, false)}).\n\nС завтрашнего дня лимит пересчитается на ${money(snap.tomorrowDailyLimit, false)}/день с учётом всех сегодняшних трат.\n\nОбязательные платежи (${money(snap.mandatoryTotal, false)}) отложены отдельно."
                            }
                            .padding(end = 6.dp, top = 2.dp, bottom = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        AtelierMonoCaption(if (snap.isCurrentMonth) "СЕГОДНЯ ⓘ" else "ЛИМИТ/ДЕНЬ")
                        Text(
                            if (snap.monthlyLimit > 0L) money(todayVal, false) else "—",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (snap.isCurrentMonth && todayVal < 0L) alertColor else ink,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (snap.isCurrentMonth && snap.monthlyLimit > 0L) {
                            Text(
                                if (snap.spentToday > 0L) "−${money(snap.spentToday, false)}" else "из ${money(snap.dailyLimit, false)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Вертикальная 1dp перегородка
                    Box(
                        Modifier
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .width(1.dp)
                            .height(40.dp)
                            .background(Sheet.border())
                    )

                    // Колонка 2: Ориентир на неделю
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                limitHint = "Ориентир на ${snap.weekDaysCount} дн. — пропорциональная доля текущего остатка месяца (${money(snap.remainingMonth.coerceAtLeast(0L), false)} ÷ ${snap.daysLeft.coerceAtLeast(1)} дн. × ${snap.weekDaysCount}).\n\nЗавтрашний дневной ориентир: ${money(snap.tomorrowDailyLimit, false)}/д."
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        AtelierMonoCaption("НА ${snap.weekDaysCount} ДН. ⓘ")
                        Text(
                            if (snap.monthlyLimit > 0L) money(snap.weeklyLimit, false) else "—",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (snap.monthlyLimit > 0L) ink else muted,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            when {
                                snap.monthlyLimit <= 0L -> "нет плана"
                                snap.isCurrentMonth && snap.daysLeft > 1 -> "завтра ${money(snap.tomorrowDailyLimit, false)}"
                                else -> "до конца мес."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Вертикальная 1dp перегородка
                    Box(
                        Modifier
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .width(1.dp)
                            .height(40.dp)
                            .background(Sheet.border())
                    )

                    // Колонка 3: Темп vs прошлый месяц (или Вклады если нет истории за прошлый месяц)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 6.dp, top = 2.dp, bottom = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (paceComparison != null) {
                            val pctInt = paceComparison.deltaPercent.roundToInt()
                            val isBetter = paceComparison.deltaCents <= 0L
                            AtelierMonoCaption("К ${Fmt.shortMonth(paceComparison.prevYm.monthValue)}")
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
                                color = muted,
                                maxLines = 1
                            )
                        } else {
                            AtelierMonoCaption("Вклады")
                            Text(
                                if (depositInfos.isNotEmpty()) money(savings, false) else "—",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (depositInfos.isNotEmpty()) savingsColor else muted,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                if (expectedInterest > 0L) "+${money(expectedInterest, false)}/м" else "накопления",
                                style = MaterialTheme.typography.labelSmall,
                                color = muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                        color = stampColor
                    )
                }

                // Компактный футер: доход, вклады (только если вклады не уже в колонке 3) и фиксация премии
                val showDepositsInFooter = paceComparison != null && depositInfos.isNotEmpty()
                if (snap.effectiveIncome > 0L || showDepositsInFooter || settings.expectedBonus > 0L) {
                    AtelierDottedDivider()
                    if (snap.effectiveIncome > 0L || showDepositsInFooter) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (snap.effectiveIncome > 0L) {
                                Text(
                                    "Доход ${money(snap.effectiveIncome, false)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = muted,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                            if (showDepositsInFooter) {
                                val interestPart = if (expectedInterest > 0) " (+${money(expectedInterest, false)}/м)" else ""
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Bank,
                                        contentDescription = null,
                                        tint = savingsColor,
                                        modifier = Modifier.size(14.dp)
                                    )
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
                    if (settings.expectedBonus > 0L) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.Gift,
                                    contentDescription = null,
                                    tint = warnColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    "Премия: +${money(settings.expectedBonus, false)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ink,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (today.dayOfMonth >= 15) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, if (today.dayOfMonth >= 15) MaterialTheme.colorScheme.primary else Sheet.border()),
                                modifier = Modifier.bouncyClickable { vm.confirmExpectedBonus() }
                            ) {
                                Text(
                                    if (today.dayOfMonth >= 15) "ЗАФИКСИРОВАТЬ" else "В ДОХОД",
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    fontFamily = AtelierMonoFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.4.sp,
                                    color = if (today.dayOfMonth >= 15) MaterialTheme.colorScheme.onPrimary else ink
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
