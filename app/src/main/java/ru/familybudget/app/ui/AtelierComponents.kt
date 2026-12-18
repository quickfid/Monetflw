package ru.familybudget.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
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
