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

/** Типографский прямоугольный штамп-бейдж в стиле печатной квитанции. */
@Composable
internal fun AtelierStampBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(5.dp),
        color = color.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.85f))
    ) {
        Text(
            text = text.uppercase(),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            fontFamily = AtelierMonoFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = color,
            maxLines = 1
        )
    }
}

/** Моноширинная техническая подпись (uppercase) для метрик тикета. */
@Composable
internal fun AtelierMonoCaption(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        fontFamily = AtelierMonoFamily,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.7.sp,
        color = color,
        maxLines = 1
    )
}

/**
 * Живая 31-дневная спектрограмма трат месяца (ключевой визуальный маркер Концепта A):
 * каждый день месяца — вертикальная полоска пропорциональной высоты;
 * текущий день подсвечен сигнальным вермильоном.
 */
@Composable
internal fun DailySpendSpectrogram(
    dailyCents: List<Long>,
    daysInMonth: Int,
    todayDay: Int,
    isCurrentMonth: Boolean,
    isPastMonth: Boolean,
    modifier: Modifier = Modifier
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val track = Sheet.border()
    val accent = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    val count = daysInMonth.coerceIn(28, 31)
    val maxVal = dailyCents.take(count).maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val hasAnySpend = dailyCents.any { it > 0L }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Canvas(Modifier.fillMaxWidth().height(42.dp)) {
            val gap = 2.5.dp.toPx()
            val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
            val minPastH = 5.dp.toPx()
            val minFutureH = 3.5.dp.toPx()
            val maxH = size.height
            val cr = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())

            for (i in 0 until count) {
                val dayNum = i + 1
                val cents = dailyCents.getOrElse(i) { 0L }
                val isToday = isCurrentMonth && dayNum == todayDay
                val isElapsed = isPastMonth || (isCurrentMonth && dayNum <= todayDay)

                val h = when {
                    !isElapsed -> minFutureH
                    !hasAnySpend -> if (isToday) 10.dp.toPx() else minPastH
                    cents <= 0L -> if (isToday) 9.dp.toPx() else minPastH
                    else -> (minPastH + (cents.toFloat() / maxVal.toFloat()) * (maxH - minPastH)).coerceIn(minPastH, maxH)
                }
                val col = when {
                    isToday -> accent
                    isElapsed && cents > 0L -> ink.copy(alpha = 0.80f)
                    isElapsed -> ink.copy(alpha = 0.24f)
                    else -> track.copy(alpha = 0.85f)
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
                "01",
                fontFamily = AtelierMonoFamily,
                fontSize = 10.sp,
                color = muted
            )
            Text(
                text = when {
                    isCurrentMonth -> "▲ ${todayDay.toString().padStart(2, '0')} СЕГОДНЯ"
                    isPastMonth -> "ИТОГ МЕСЯЦА"
                    else -> "БУДУЩИЙ ПЕРИОД"
                },
                fontFamily = AtelierMonoFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                color = if (isCurrentMonth) accent else muted
            )
            Text(
                count.toString(),
                fontFamily = AtelierMonoFamily,
                fontSize = 10.sp,
                color = muted
            )
        }
    }
}
