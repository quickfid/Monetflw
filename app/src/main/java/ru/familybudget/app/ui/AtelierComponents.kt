package ru.familybudget.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Фирменная перфорированная линия отрыва Thermal Atelier:
 * пунктирная строчка + полукруглые выемки-насечки по левому и правому краям тикета.
 */
@Composable
internal fun TicketPerforationDivider(
    modifier: Modifier = Modifier,
    notchColor: Color = MaterialTheme.colorScheme.background,
    lineColor: Color = Sheet.border(),
    notchRadius: Dp = 7.dp
) {
    Canvas(modifier = modifier.fillMaxWidth().height(notchRadius * 2)) {
        val cy = size.height / 2f
        val r = notchRadius.toPx()
        val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()), 0f)
        drawLine(
            color = lineColor,
            start = Offset(r + 4.dp.toPx(), cy),
            end = Offset(size.width - r - 4.dp.toPx(), cy),
            strokeWidth = 1.2.dp.toPx(),
            pathEffect = dash
        )
        // Левый и правый полукруглые вырезы в цвет фона экрана + тонкая окантовка
        drawCircle(color = notchColor, radius = r, center = Offset(0f, cy))
        drawCircle(color = notchColor, radius = r, center = Offset(size.width, cy))
    }
}

/** Тонкая пунктирная чековая линейка для разделения строк операций. */
@Composable
internal fun AtelierDottedDivider(
    modifier: Modifier = Modifier,
    color: Color = Sheet.border()
) {
    Canvas(modifier = modifier.fillMaxWidth().height(1.dp)) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx()), 0f)
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dash
        )
    }
}

/** Мягкий статусный бейдж-капсула. */
@Composable
internal fun AtelierStampBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.12f)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1
        )
    }
}

/** Спокойная подпись секции или метрики. */
@Composable
internal fun AtelierMonoCaption(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.3.sp,
        color = color,
        maxLines = 1
    )
}

/**
 * Живая 31-дневная спектрограмма трат месяца с пунктирной линией дневного лимита:
 * дни в норме — спокойным графитом, дни выше лимита — мягким янтарём, сегодня — акцентом темы.
 */
@Composable
internal fun DailySpendSpectrogram(
    dailyCents: List<Long>,
    daysInMonth: Int,
    todayDay: Int,
    isCurrentMonth: Boolean,
    isPastMonth: Boolean,
    modifier: Modifier = Modifier,
    dailyLimitCents: Long = 0L
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val track = MaterialTheme.colorScheme.surfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    val warn = AppColors.warning()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    val count = daysInMonth.coerceIn(28, 31)
    val maxDayVal = dailyCents.take(count).maxOrNull() ?: 0L
    val maxVal = maxOf(maxDayVal, dailyLimitCents).coerceAtLeast(1L)
    val hasAnySpend = dailyCents.any { it > 0L }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.fillMaxWidth().height(48.dp)) {
            val gap = 2.5.dp.toPx()
            val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2.5f)
            val minPastH = 5.dp.toPx()
            val minFutureH = 3.5.dp.toPx()
            val maxH = size.height
            val cr = CornerRadius(barW / 2f, barW / 2f)

            // Пунктирная линия дневного лимита
            if (dailyLimitCents > 0L && hasAnySpend) {
                val limitRatio = (dailyLimitCents.toFloat() / maxVal.toFloat()).coerceIn(0.12f, 0.92f)
                val limitY = maxH - (minPastH + limitRatio * (maxH - minPastH))
                drawLine(
                    color = muted.copy(alpha = 0.35f),
                    start = Offset(0f, limitY),
                    end = Offset(size.width, limitY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f)
                )
            }

            for (i in 0 until count) {
                val dayNum = i + 1
                val cents = dailyCents.getOrElse(i) { 0L }
                val isToday = isCurrentMonth && dayNum == todayDay
                val isElapsed = isPastMonth || (isCurrentMonth && dayNum <= todayDay)
                val isOverDaily = dailyLimitCents > 0L && cents > dailyLimitCents

                val h = when {
                    !isElapsed -> minFutureH
                    !hasAnySpend -> if (isToday) 12.dp.toPx() else minPastH
                    cents <= 0L -> if (isToday) 10.dp.toPx() else minPastH
                    else -> (minPastH + (cents.toFloat() / maxVal.toFloat()) * (maxH - minPastH)).coerceIn(minPastH, maxH)
                }
                val col = when {
                    isToday -> primary
                    isElapsed && isOverDaily -> warn.copy(alpha = 0.85f)
                    isElapsed && cents > 0L -> ink.copy(alpha = 0.65f)
                    isElapsed -> ink.copy(alpha = 0.16f)
                    else -> track
                }
                val x = i * (barW + gap)
                drawRoundRect(
                    color = col,
                    topLeft = Offset(x, maxH - h),
                    size = Size(barW, h),
                    cornerRadius = cr
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "1",
                style = MaterialTheme.typography.labelSmall,
                color = muted
            )
            Text(
                text = when {
                    isCurrentMonth -> "Сегодня, $todayDay"
                    isPastMonth -> "Итог месяца"
                    else -> "Будущий период"
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (isCurrentMonth) primary else muted
            )
            Text(
                count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = muted
            )
        }
    }
}

/**
 * Деликатный векторный гильоширный паттерн и мягкое свечение в углу фирменной «карты».
 */
@Composable
internal fun HeroCardWavePattern(
    accentColor: Color,
    modifier: Modifier = Modifier,
    isDarkSurface: Boolean = true
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val glowAlpha = if (isDarkSurface) 0.16f else 0.08f
        drawCircle(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                colors = listOf(accentColor.copy(alpha = glowAlpha), Color.Transparent),
                center = Offset(w * 0.90f, h * 0.12f),
                radius = w * 0.56f
            ),
            radius = w * 0.56f,
            center = Offset(w * 0.90f, h * 0.12f)
        )
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
        val cx = w * 0.92f
        val cy = h * 0.08f
        val arcBase = if (isDarkSurface) Color.White else accentColor
        val baseAlpha = if (isDarkSurface) 0.06f else 0.07f
        listOf(0.28f, 0.44f, 0.60f, 0.76f).forEachIndexed { idx, factor ->
            drawCircle(
                color = arcBase.copy(alpha = (baseAlpha - idx * 0.012f).coerceAtLeast(0.01f)),
                radius = w * factor,
                center = Offset(cx, cy),
                style = stroke
            )
        }
    }
}

/**
 * Плавная кривая расходов месяца (Area Chart) для Hero-карты:
 * сглаженная кривая Безье + градиентная заливка под линией + пунктир дневного лимита + точка «Сегодня».
 */
@Composable
internal fun SmoothSpendAreaChart(
    dailyCents: List<Long>,
    daysInMonth: Int,
    todayDay: Int,
    isCurrentMonth: Boolean,
    isPastMonth: Boolean,
    lineColor: Color,
    dailyLimitCents: Long = 0L,
    modifier: Modifier = Modifier,
    dayTopCategories: List<String> = emptyList(),
    monthShortName: String = "",
    formatMoney: (Long) -> String = { "" }
) {
    val dark = LocalAdaptiveDark.current
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val dotCenterColor = MaterialTheme.colorScheme.surface
    val count = daysInMonth.coerceIn(28, 31)
    val lastIdx = when {
        isPastMonth -> count - 1
        isCurrentMonth -> (todayDay - 1).coerceIn(0, count - 1)
        else -> 0
    }
    val values = remember(dailyCents, count) {
        (0 until count).map { i -> dailyCents.getOrElse(i) { 0L }.coerceAtLeast(0L) }
    }
    val maxDay = values.take(lastIdx + 1).maxOrNull() ?: 0L
    val peakIdx = remember(values, lastIdx) {
        if (lastIdx < 0) -1
        else (0..lastIdx).maxByOrNull { values[it] } ?: -1
    }
    val maxVal = maxOf(maxDay, dailyLimitCents).coerceAtLeast(1L)
    val hasSpend = values.take(lastIdx + 1).any { it > 0L }
    var selectedIdx by remember(dailyCents, count) { mutableStateOf<Int?>(null) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Интерактивная подсказка по выбранному дню или подсказка для пика
        val activeIdx = selectedIdx?.coerceIn(0, lastIdx)
        if (activeIdx != null && hasSpend) {
            val dayNum = activeIdx + 1
            val dayVal = values[activeIdx]
            val topCat = dayTopCategories.getOrElse(activeIdx) { "" }
            val monthPart = if (monthShortName.isNotBlank()) " $monthShortName" else ""
            val catPart = if (topCat.isNotBlank() && dayVal > 0L) " · $topCat" else ""
            val amountPart = if (dayVal > 0L) formatMoney(dayVal) else "без трат"
            Surface(
                shape = RoundedCornerShape(50),
                color = lineColor.copy(alpha = if (dark) 0.18f else 0.11f),
                border = BorderStroke(1.dp, lineColor.copy(alpha = 0.28f))
            ) {
                Text(
                    "$dayNum$monthPart · $amountPart$catPart",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else if (hasSpend && peakIdx in 0..lastIdx && dailyLimitCents > 0L && maxDay > (dailyLimitCents * 15L) / 10L) {
            val peakDayNum = peakIdx + 1
            val peakCat = dayTopCategories.getOrElse(peakIdx) { "" }
            val monthPart = if (monthShortName.isNotBlank()) " $monthShortName" else ""
            val catPart = if (peakCat.isNotBlank()) " ($peakCat)" else ""
            Text(
                "Пик: $peakDayNum$monthPart · ${formatMoney(maxDay)}$catPart · нажмите на график",
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Canvas(
            Modifier
                .fillMaxWidth()
                .height(54.dp)
                .pointerInput(count, lastIdx) {
                    detectTapGestures { offset ->
                        if (count <= 1 || size.width <= 0) return@detectTapGestures
                        val stepX = size.width.toFloat() / (count - 1).toFloat()
                        val idx = kotlin.math.round(offset.x / stepX).toInt().coerceIn(0, lastIdx)
                        selectedIdx = if (selectedIdx == idx) null else idx
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val padTop = 7.dp.toPx()
            val padBottom = 5.dp.toPx()
            val usableH = (h - padTop - padBottom).coerceAtLeast(10f)
            val stepX = if (count > 1) w / (count - 1).toFloat() else w

            // Пунктирная линия дневного лимита
            if (dailyLimitCents > 0L && hasSpend) {
                val limitRatio = (dailyLimitCents.toFloat() / maxVal.toFloat()).coerceIn(0.10f, 0.92f)
                val limitY = h - padBottom - limitRatio * usableH
                drawLine(
                    color = mutedColor.copy(alpha = if (dark) 0.30f else 0.28f),
                    start = Offset(0f, limitY),
                    end = Offset(w, limitY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f)
                )
            }

            // Базовая тонкая направляющая ось всего месяца
            drawLine(
                color = mutedColor.copy(alpha = if (dark) 0.18f else 0.16f),
                start = Offset(0f, h - padBottom),
                end = Offset(w, h - padBottom),
                strokeWidth = 1.dp.toPx()
            )

            // Точки до текущего дня включительно
            val pts = ArrayList<Offset>(lastIdx + 1)
            for (i in 0..lastIdx) {
                val x = i * stepX
                val ratio = if (hasSpend) (values[i].toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) else 0.08f
                val y = h - padBottom - ratio * usableH
                pts.add(Offset(x, y))
            }

            if (pts.size >= 2) {
                val strokePath = androidx.compose.ui.graphics.Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    for (i in 1 until pts.size) {
                        val prev = pts[i - 1]
                        val curr = pts[i]
                        val midX = (prev.x + curr.x) / 2f
                        cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                    }
                }
                val fillPath = androidx.compose.ui.graphics.Path().apply {
                    addPath(strokePath)
                    lineTo(pts.last().x, h - padBottom)
                    lineTo(pts.first().x, h - padBottom)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = if (dark) 0.28f else 0.18f), Color.Transparent),
                        startY = padTop,
                        endY = h - padBottom
                    )
                )
                drawPath(
                    path = strokePath,
                    color = lineColor,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 2.2.dp.toPx(),
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                )
            }

            // Точка «Сегодня» (или последний день)
            pts.lastOrNull()?.let { p ->
                drawCircle(color = lineColor.copy(alpha = 0.22f), radius = 6.5.dp.toPx(), center = p)
                drawCircle(color = lineColor, radius = 3.5.dp.toPx(), center = p)
                drawCircle(color = dotCenterColor, radius = 1.6.dp.toPx(), center = p)
            }

            // Выбранный тапом день — вертикальная направляющая + акцентная точка
            activeIdx?.let { idx ->
                pts.getOrNull(idx)?.let { p ->
                    drawLine(
                        color = lineColor.copy(alpha = 0.45f),
                        start = Offset(p.x, padTop),
                        end = Offset(p.x, h - padBottom),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawCircle(color = lineColor.copy(alpha = 0.28f), radius = 8.dp.toPx(), center = p)
                    drawCircle(color = lineColor, radius = 4.2.dp.toPx(), center = p)
                    drawCircle(color = dotCenterColor, radius = 2.dp.toPx(), center = p)
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("1", style = MaterialTheme.typography.labelSmall, color = mutedColor)
            Text(
                text = when {
                    isCurrentMonth -> "Сегодня, $todayDay"
                    isPastMonth -> "Итог месяца"
                    else -> "Будущий период"
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (isCurrentMonth) lineColor else mutedColor,
                maxLines = 1
            )
            Text(count.toString(), style = MaterialTheme.typography.labelSmall, color = mutedColor)
        }
    }
}

/**
 * Кольцевая диаграмма 3 слоёв плана (Обязательные · Лимиты на жизнь · Резерв) с процентом в центре.
 */
@Composable
internal fun PlanDonutChart(
    mandatoryCents: Long,
    flexCents: Long,
    reserveCents: Long,
    centerLabel: String,
    centerSub: String,
    mandatoryColor: Color,
    flexColor: Color,
    reserveColor: Color,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 94.dp
) {
    val total = (mandatoryCents.coerceAtLeast(0L) + flexCents.coerceAtLeast(0L) + reserveCents.coerceAtLeast(0L)).coerceAtLeast(1L)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val mSweep by androidx.compose.animation.core.animateFloatAsState(
        targetValue = (mandatoryCents.coerceAtLeast(0L).toFloat() / total.toFloat()) * 360f,
        animationSpec = androidx.compose.animation.core.tween(480),
        label = "donutMand"
    )
    val fSweep by androidx.compose.animation.core.animateFloatAsState(
        targetValue = (flexCents.coerceAtLeast(0L).toFloat() / total.toFloat()) * 360f,
        animationSpec = androidx.compose.animation.core.tween(480),
        label = "donutFlex"
    )
    val rSweep by androidx.compose.animation.core.animateFloatAsState(
        targetValue = (reserveCents.coerceAtLeast(0L).toFloat() / total.toFloat()) * 360f,
        animationSpec = androidx.compose.animation.core.tween(480),
        label = "donutRes"
    )

    androidx.compose.foundation.layout.Box(
        modifier = modifier.size(sizeDp),
        contentAlignment = androidx.compose.ui.Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(sizeDp)) {
            val strokePx = 10.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
                width = strokePx,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
            // Фоновый трек
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = stroke
            )
            val gap = 6f
            var start = -90f
            if (mSweep > 1f) {
                drawArc(
                    color = mandatoryColor,
                    startAngle = start,
                    sweepAngle = (mSweep - gap).coerceAtLeast(2f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = stroke
                )
                start += mSweep
            }
            if (fSweep > 1f) {
                drawArc(
                    color = flexColor,
                    startAngle = start,
                    sweepAngle = (fSweep - gap).coerceAtLeast(2f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = stroke
                )
                start += fSweep
            }
            if (rSweep > 1f) {
                drawArc(
                    color = reserveColor,
                    startAngle = start,
                    sweepAngle = (rSweep - gap).coerceAtLeast(2f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = stroke
                )
            }
        }
        Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
            Text(
                centerLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                centerSub,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
