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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.data.AppSettings
import ru.familybudget.app.logic.BudgetControl
import ru.familybudget.app.logic.BudgetPaceStatus
import ru.familybudget.app.logic.BudgetSnapshot
import ru.familybudget.app.logic.DepositInfo
import ru.familybudget.app.logic.Forecast
import ru.familybudget.app.logic.MonthData
import java.time.LocalDate

/**
 * Главная Hero-карточка контроля бюджета на Главной:
 * - прозрачная формула расчёта по нажатию,
 * - световой блик и спарклайн темпа трат,
 * - дневной/недельный ориентир, фиксация премии и сводка накопительных.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeHeroBudgetCard(
    vm: BudgetViewModel,
    budgetSnap: BudgetSnapshot,
    md: MonthData,
    f: Forecast,
    settings: AppSettings,
    today: LocalDate,
    depositInfos: List<DepositInfo>,
    savings: Long,
    expectedInterest: Long,
    isModernStyle: Boolean,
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

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color.Transparent,
        border = BorderStroke(1.4.dp, Sheet.glassBorderBrush()),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = {},
                onLongClick = { onEditHero() }
            )
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(AppColors.heroBrush())
        ) {
            // Мягкий световой блик «стеклянной банковской карты»
            androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                drawCircle(
                    brush = androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(size.width * 0.90f, size.height * 0.08f),
                        radius = size.width * 0.62f
                    ),
                    radius = size.width * 0.62f,
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.90f, size.height * 0.08f)
                )
                drawCircle(
                    brush = androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.16f), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(size.width * 0.08f, size.height * 0.94f),
                        radius = size.width * 0.50f
                    ),
                    radius = size.width * 0.50f,
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.08f, size.height * 0.94f)
                )
            }
            if (isModernStyle && f.cumulative.size >= 2) {
                HeroSpendingSparkline(
                    points = f.cumulative,
                    lineColor = Color.White.copy(alpha = 0.42f),
                    modifier = Modifier.matchParentSize()
                )
            }
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (snap.monthlyLimit > 0L) "Можно потратить ⓘ" else "План на месяц ⓘ",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val interestNote = if (!settings.excludeInterestFromIncome && md.depositInterestCents > 0L) {
                                    "\n(включая % по вкладам: +${money(md.depositInterestCents, false)})"
                                } else ""
                                limitHint = "Прозрачный расчёт на месяц:\n\n" +
                                    "Доход месяца: ${money(snap.effectiveIncome, false)}$interestNote\n" +
                                    "− Обязательные платежи: ${money(snap.mandatoryTotal, false)}\n" +
                                    "= Свободный бюджет: ${money(snap.monthlyLimit, false)}\n" +
                                    "− Потрачено свободных: ${money(snap.spentMonth, false)}\n" +
                                    "= Осталось: ${money(snap.remainingMonth, false)}"
                            }
                            .padding(vertical = 2.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = statusColor.copy(alpha = 0.22f),
                        border = BorderStroke(0.9.dp, statusColor.copy(alpha = 0.55f))
                    ) {
                        Text(
                            snap.status.badge,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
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
                        .clickable { onEditHero() }
                        .padding(vertical = 2.dp),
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
                    Text(
                        "✏️",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.78f)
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
                    GlowProgressBar(
                        progress = progress,
                        color = statusColor,
                        trackColor = Color.White.copy(alpha = 0.22f),
                        height = 8.dp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Использовано ${BudgetControl.formatPercent(snap.usedPercent)} · Осталось ${BudgetControl.formatPercent(snap.leftPercent)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.84f)
                        )
                        if (snap.mandatoryTotal > 0L) {
                            Text(
                                "Обязательные отложены: ${money(snap.mandatoryTotal, false)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.74f)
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
                                    limitHint = "Осталось на сегодня = Дневной лимит (${money(snap.dailyLimit, false)}) − Потрачено сегодня (${money(snap.spentToday, false)}).\n\nС завтрашнего дня лимит пересчитается на ${money(snap.tomorrowDailyLimit, false)}/день с учётом всех сегодняшних трат.\n\nОбязательные платежи (${money(snap.mandatoryTotal, false)}) уже отложены отдельно."
                                }
                                .padding(vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                if (snap.isCurrentMonth) "Осталось на сегодня ⓘ" else "Можно в день (${snap.daysLeft} дн.) ⓘ",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                            val todayVal = if (snap.isCurrentMonth) snap.remainingToday else snap.dailyLimit
                            Text(
                                money(todayVal, false),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (snap.isCurrentMonth && todayVal < 0L) Color(0xFFFCA5A5) else Color.White
                            )
                            if (snap.isCurrentMonth && snap.daysLeft > 1) {
                                Text(
                                    "С завтра: ${money(snap.tomorrowDailyLimit, false)}/день",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }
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
                                    Text("Лимит дня", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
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

                if (snap.effectiveIncome > 0L || settings.expectedBonus > 0L) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = Color.White.copy(alpha = 0.18f)
                    )
                    if (snap.effectiveIncome > 0L) {
                        Text(
                            "Общий доход в этом месяце: ${money(snap.effectiveIncome, false)}",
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
                                color = Color(0xFFC7D2FE),
                                fontWeight = FontWeight.Medium
                            )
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
                Text("💡", fontSize = 18.sp, modifier = Modifier.padding(top = 1.dp))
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
                    Text(
                        "✕",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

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
