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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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
import java.time.LocalDate
import java.time.YearMonth

/**
 * Главная Hero-карточка контроля бюджета на Главной:
 * - встроенный компактный переключатель месяца,
 * - прозрачная формула расчёта по нажатию,
 * - 2 чистые плитки дневного и недельного ориентира без дублирования,
 * - фиксация премии и сводка накопительных.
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
    money: (Long, Boolean) -> String
) {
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

    val heroShape = RoundedCornerShape(28.dp)
    Surface(
        shape = heroShape,
        color = Color.Transparent,
        border = BorderStroke(1.2.dp, Sheet.glassBorderBrush()),
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(heroShape)
            .combinedClickable(
                onClick = {},
                onLongClick = { onEditHero() }
            )
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(heroShape)
                .background(AppColors.heroBrush())
        ) {
            // Мягкое бесшовное свечение стеклянной карты без резких границ
            androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                val r1 = size.maxDimension * 0.95f
                drawCircle(
                    brush = androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.13f), Color.White.copy(alpha = 0.03f), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(size.width * 0.92f, size.height * 0.04f),
                        radius = r1
                    ),
                    radius = r1,
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.92f, size.height * 0.04f)
                )
                val r2 = size.maxDimension * 0.85f
                drawCircle(
                    brush = androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(Color(0xFF818CF8).copy(alpha = 0.14f), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(size.width * 0.05f, size.height * 0.98f),
                        radius = r2
                    ),
                    radius = r2,
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.05f, size.height * 0.98f)
                )
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Верхняя строка: встроенный переключатель месяца + статус темпа
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = onPrevMonth)
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "‹",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Text(
                                Fmt.monthTitle(ym),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 3.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = onNextMonth)
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "›",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = statusColor.copy(alpha = 0.20f),
                        border = BorderStroke(0.9.dp, statusColor.copy(alpha = 0.50f))
                    ) {
                        Text(
                            snap.status.badge,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor,
                            maxLines = 1
                        )
                    }
                }

                // Главная цифра и подпись с прозрачной формулой
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        if (snap.monthlyLimit > 0L) "Можно потратить ⓘ" else "План на месяц ⓘ",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.80f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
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

                    val animatedLeft by animateFloatAsState(
                        targetValue = if (snap.monthlyLimit > 0L) snap.remainingMonth.toFloat() else snap.spentMonth.toFloat(),
                        animationSpec = tween(550, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                        label = "heroPlanLeft"
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onEditHero() }
                            .padding(vertical = 1.dp),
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
                        Icon(
                            imageVector = AppIcons.Edit,
                            contentDescription = "Редактировать бюджет",
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Прогресс-бар + компактная сводка бюджета
                if (snap.monthlyLimit > 0L) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        GlowProgressBar(
                            progress = progress,
                            color = statusColor,
                            trackColor = Color.White.copy(alpha = 0.22f),
                            height = 7.dp
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Бюджет ${money(snap.monthlyLimit, false)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.80f),
                                maxLines = 1
                            )
                            Text(
                                "Потрачено ${money(snap.spentMonth, false)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                        val mandatoryPart = if (snap.mandatoryTotal > 0L) " · Обязательные ${money(snap.mandatoryTotal, false)}" else ""
                        Text(
                            "Использовано ${BudgetControl.formatPercent(snap.usedPercent)}$mandatoryPart",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 2 чистые плитки: на сегодня и на неделю (без дублирования цифр)
                if (snap.monthlyLimit > 0L && snap.daysLeft > 0) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val todayVal = if (snap.isCurrentMonth) snap.remainingToday else snap.dailyLimit
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.11f),
                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.18f)),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    limitHint = "Осталось на сегодня = Дневной лимит на начало дня (${money(snap.dailyLimit, false)}) − Потрачено сегодня (${money(snap.spentToday, false)}).\n\nС завтрашнего дня лимит пересчитается на ${money(snap.tomorrowDailyLimit, false)}/день с учётом всех сегодняшних трат.\n\nОбязательные платежи (${money(snap.mandatoryTotal, false)}) уже отложены отдельно."
                                }
                        ) {
                            Column(
                                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    if (snap.isCurrentMonth) "На сегодня ⓘ" else "В день (${snap.daysLeft} дн.) ⓘ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.76f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    money(todayVal, false),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (snap.isCurrentMonth && todayVal < 0L) Color(0xFFFCA5A5) else Color.White,
                                    maxLines = 1
                                )
                                Text(
                                    if (snap.isCurrentMonth) {
                                        if (snap.spentToday > 0L) "лимит ${money(snap.dailyLimit, false)} · −${money(snap.spentToday, false)}"
                                        else "лимит ${money(snap.dailyLimit, false)}/д"
                                    } else "свободный темп",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.70f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.11f),
                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.18f)),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    limitHint = "Ориентир на ${snap.weekDaysCount} дн. — пропорциональная доля текущего остатка месяца (${money(snap.remainingMonth.coerceAtLeast(0L), false)} ÷ ${snap.daysLeft} дн. × ${snap.weekDaysCount})."
                                }
                        ) {
                            Column(
                                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    "На ${snap.weekDaysCount} дн. ⓘ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.76f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    money(snap.weeklyLimit, false),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFC7D2FE),
                                    maxLines = 1
                                )
                                Text(
                                    if (snap.isCurrentMonth && snap.daysLeft > 1) "завтра ${money(snap.tomorrowDailyLimit, false)}/д"
                                    else "ориентир недели",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.70f),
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
                        color = statusColor
                    )
                }

                // Компактный футер: доход + накопительные в одну строку + премия (если указана)
                if (snap.effectiveIncome > 0L || depositInfos.isNotEmpty() || settings.expectedBonus > 0L) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
                    if (snap.effectiveIncome > 0L || depositInfos.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (snap.effectiveIncome > 0L) {
                                Text(
                                    "Доход ${money(snap.effectiveIncome, false)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.86f),
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                            if (depositInfos.isNotEmpty()) {
                                val interestPart = if (expectedInterest > 0) " (+${money(expectedInterest, false)}/м)" else ""
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Bank,
                                        contentDescription = null,
                                        tint = Color(0xFFFDE68A),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        "${money(savings, false)}$interestPart",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFFFDE68A),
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
                                    tint = Color(0xFFFDE68A),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    "Премия: +${money(settings.expectedBonus, false)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFFDE68A),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (today.dayOfMonth >= 15) Color(0xFF818CF8).copy(alpha = 0.36f) else Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(
                                    0.8.dp,
                                    if (today.dayOfMonth >= 15) Color(0xFFC7D2FE) else Color.White.copy(alpha = 0.35f)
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
            }
        }
    }
}

/**
 * Плавно всплывающий совет по стратегиям выхода в плюс (изолирован в отдельный Composable
 * для предотвращения лишних рекомпозиций остального экрана).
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
                Icon(
                    imageVector = AppIcons.Bulb,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 2.dp).size(19.dp)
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
