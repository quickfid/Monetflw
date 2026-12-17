package ru.familybudget.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Кольцевая диаграмма с мягкими просветами между сегментами, скруглёнными концами и плавной анимацией.
 */
@Composable
fun DonutChart(values: List<Float>, colors: List<Color>, modifier: Modifier = Modifier.size(198.dp)) {
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
    val total = values.sum()
    val reveal by animateFloatAsState(
        targetValue = if (total > 0f) 1f else 0f,
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "donutReveal"
    )
    Canvas(modifier) {
        val stroke = size.minDimension * 0.18f
        val diameter = size.minDimension - stroke - 8f
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val arcSize = Size(diameter, diameter)

        // Деликатная подложка кольца для глубины
        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke)
        )

        if (total <= 0f) {
            drawArc(emptyColor, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
        } else {
            val nonZeroCount = values.count { it > 0f }
            val gapDeg = if (nonZeroCount > 1) 3.6f else 0f
            var start = -90f
            values.forEachIndexed { i, v ->
                if (v <= 0f) return@forEachIndexed
                val rawSweep = 360f * (v / total) * reveal
                val drawSweep = (rawSweep - gapDeg).coerceAtLeast(1.5f)
                val segColor = colors[i % colors.size]
                drawArc(
                    color = segColor,
                    startAngle = start + gapDeg / 2f,
                    sweepAngle = drawSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                start += rawSweep
            }
        }
    }
}

/**
 * Капсульная столбчатая диаграмма с вертикальным градиентом и мягкой подсветкой пикового значения.
 */
@Composable
fun BarChart(
    values: List<Long>,
    labels: List<String>,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 128.dp
) {
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val maxIdx = values.indices.maxByOrNull { values[it] } ?: -1
    val shape = RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 2.dp, bottomEnd = 2.dp)
    val barSpacing = if (values.size > 20) 2.dp else 5.dp

    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().height(height),
            horizontalArrangement = Arrangement.spacedBy(barSpacing),
            verticalAlignment = Alignment.Bottom
        ) {
            values.forEachIndexed { idx, v ->
                if (v <= 0L) {
                    Spacer(Modifier.weight(1f))
                } else {
                    val fraction = (v.toFloat() / max).coerceIn(0.05f, 1f)
                    val isPeak = idx == maxIdx && values.count { it > 0L } > 1
                    val brush = if (isPeak) {
                        Brush.verticalGradient(listOf(color, color.copy(alpha = 0.62f)))
                    } else {
                        Brush.verticalGradient(listOf(color.copy(alpha = 0.78f), color.copy(alpha = 0.28f)))
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(fraction)
                            .background(brush, shape)
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(barSpacing)
        ) {
            labels.forEachIndexed { idx, l ->
                val isPeak = idx == maxIdx && values.getOrNull(idx)?.let { it > 0L } == true
                Text(
                    l,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 9.5.sp,
                    fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    softWrap = false,
                    color = if (isPeak) color else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Плавный график трат за месяц (кривая Безье + градиентная заливка под линией + пунктир прогноза и бюджета).
 */
@Composable
fun BurnChart(
    actual: List<Long>,
    daysInMonth: Int,
    projectedEnd: Long?,
    budget: Long,
    actualColor: Color,
    projectionColor: Color,
    budgetColor: Color,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    Canvas(modifier.fillMaxWidth().height(176.dp)) {
        val maxValue = maxOf(budget, projectedEnd ?: 0L, actual.lastOrNull() ?: 0L, 1L).toFloat() * 1.10f
        val w = size.width
        val h = size.height
        val padY = 10f
        val usableH = (h - padY * 2f).coerceAtLeast(1f)
        val lastIndex = (daysInMonth - 1).coerceAtLeast(1)
        fun px(i: Int): Float = w * i / lastIndex
        fun py(v: Long): Float = h - padY - usableH * (v.toFloat() / maxValue)

        for (g in 0..3) {
            val y = padY + usableH * g / 3f
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 7f))
            )
        }
        if (budget > 0) {
            val by = py(budget)
            drawLine(
                budgetColor.copy(alpha = 0.85f),
                Offset(0f, by),
                Offset(w, by),
                strokeWidth = 2.8f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
            )
        }
        if (actual.isNotEmpty()) {
            val coords = actual.mapIndexed { i, v -> Offset(px(i), py(v)) }
            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 1 until coords.size) {
                    val p0 = coords[i - 1]
                    val p1 = coords[i]
                    val cx = (p0.x + p1.x) / 2f
                    cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, h)
                lineTo(coords.first().x, h)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(actualColor.copy(alpha = 0.28f), Color.Transparent),
                    startY = padY,
                    endY = h
                )
            )
            drawPath(linePath, actualColor, style = Stroke(width = 6f, cap = StrokeCap.Round))

            val lastPt = coords.last()
            if (projectedEnd != null && actual.size < daysInMonth) {
                val to = Offset(px(daysInMonth - 1), py(projectedEnd))
                drawLine(
                    projectionColor, lastPt, to, strokeWidth = 4.5f, cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                )
                drawCircle(projectionColor.copy(alpha = 0.24f), radius = 14f, center = to)
                drawCircle(projectionColor, radius = 6.5f, center = to)
            }
            // Светящаяся точка текущего дня
            drawCircle(actualColor.copy(alpha = 0.26f), radius = 15f, center = lastPt)
            drawCircle(Color.White, radius = 8.5f, center = lastPt)
            drawCircle(actualColor, radius = 5.5f, center = lastPt)
        }
    }
}
