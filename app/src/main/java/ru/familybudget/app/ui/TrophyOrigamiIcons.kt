package ru.familybudget.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Векторные иконки достижений в стиле «Фарфоровое Оригами со световым ребром».
 * Рисуются на Compose Canvas из гранёных бумажных полигонов (светлая грань + теневая грань + световое ребро),
 * идеально чёткие на любом DPI и не увеличивают размер APK.
 */
@Composable
fun OrigamiTrophyIcon(
    title: String,
    unlocked: Boolean,
    modifier: Modifier = Modifier
) {
    val alpha = if (unlocked) 1f else 0.42f
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val edge = Color.White.copy(alpha = if (unlocked) 0.78f else 0.35f)
        val stroke = Stroke(width = w * 0.042f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun facet(points: List<Pair<Float, Float>>, color: Color) {
            val p = Path().apply {
                moveTo(points[0].first * w, points[0].second * h)
                for (i in 1 until points.size) {
                    lineTo(points[i].first * w, points[i].second * h)
                }
                close()
            }
            drawPath(p, color.copy(alpha = alpha))
            drawPath(p, edge, style = stroke)
        }

        val t = title.lowercase()
        when {
            // Росток / Лист / Без трат
            "шаг" in t || "без трат" in t -> {
                facet(listOf(0.50f to 0.14f, 0.84f to 0.34f, 0.50f to 0.72f), Color(0xFF4ADE80))
                facet(listOf(0.50f to 0.14f, 0.16f to 0.34f, 0.50f to 0.72f), Color(0xFF158055))
                facet(listOf(0.50f to 0.58f, 0.64f to 0.86f, 0.36f to 0.86f), Color(0xFF0E5A3C))
            }
            // Доход / Копилка / Накопитель / Стабильный доход
            "доход" in t || "копил" in t || "накоп" in t -> {
                facet(listOf(0.50f to 0.12f, 0.84f to 0.44f, 0.50f to 0.56f), Color(0xFFFDE68A))
                facet(listOf(0.50f to 0.12f, 0.16f to 0.44f, 0.50f to 0.56f), Color(0xFFF59E0B))
                facet(listOf(0.16f to 0.44f, 0.50f to 0.56f, 0.50f to 0.88f), Color(0xFFD97706))
                facet(listOf(0.84f to 0.44f, 0.50f to 0.56f, 0.50f to 0.88f), Color(0xFFB45309))
            }
            // Огонь / Серии / Дни подряд / Неделя
            "подряд" in t || "привычк" in t || "дисциплин" in t -> {
                facet(listOf(0.50f to 0.10f, 0.78f to 0.54f, 0.50f to 0.88f), Color(0xFFFB923C))
                facet(listOf(0.50f to 0.10f, 0.22f to 0.54f, 0.50f to 0.88f), Color(0xFFEA580C))
                facet(listOf(0.50f to 0.40f, 0.66f to 0.68f, 0.50f to 0.88f, 0.34f to 0.68f), Color(0xFFFDE047))
            }
            // План / Календарь / Стратег / Год / В рамках плана
            "план" in t || "стратег" in t || "год" in t -> {
                facet(listOf(0.18f to 0.22f, 0.82f to 0.22f, 0.82f to 0.42f, 0.18f to 0.42f), Color(0xFF38BDF8))
                facet(listOf(0.18f to 0.42f, 0.82f to 0.42f, 0.50f to 0.86f, 0.18f to 0.86f), Color(0xFFE0F2FE))
                facet(listOf(0.82f to 0.42f, 0.82f to 0.86f, 0.50f to 0.86f), Color(0xFF93C5FD))
            }
            // Заметки / Детали / Архив / Записи
            "заметк" in t || "детал" in t || "архив" in t || "запис" in t || "десятк" in t || "профи" in t -> {
                facet(listOf(0.22f to 0.14f, 0.64f to 0.14f, 0.64f to 0.86f, 0.22f to 0.86f), Color(0xFFF8FAFC))
                facet(listOf(0.64f to 0.14f, 0.82f to 0.32f, 0.64f to 0.32f), Color(0xFF94A3B8))
                facet(listOf(0.64f to 0.32f, 0.82f to 0.32f, 0.82f to 0.86f, 0.64f to 0.86f), Color(0xFFCBD5E1))
            }
            // Обязательные платежи / Щит / Без просрочек
            "платёж" in t || "платеж" in t || "просроч" in t -> {
                facet(listOf(0.50f to 0.12f, 0.84f to 0.26f, 0.50f to 0.88f), Color(0xFF34D399))
                facet(listOf(0.50f to 0.12f, 0.16f to 0.26f, 0.50f to 0.88f), Color(0xFF059669))
            }
            // Семья / Командная работа
            "команд" in t -> {
                facet(listOf(0.50f to 0.16f, 0.86f to 0.48f, 0.50f to 0.48f), Color(0xFFF472B6))
                facet(listOf(0.50f to 0.16f, 0.14f to 0.48f, 0.50f to 0.48f), Color(0xFFEC4899))
                facet(listOf(0.24f to 0.48f, 0.76f to 0.48f, 0.76f to 0.86f, 0.24f to 0.86f), Color(0xFFFCE7F3))
            }
            // Перевод / Два счёта
            "перевод" in t || "счёт" in t -> {
                facet(listOf(0.14f to 0.36f, 0.62f to 0.18f, 0.62f to 0.50f), Color(0xFF60A5FA))
                facet(listOf(0.86f to 0.64f, 0.38f to 0.46f, 0.38f to 0.82f), Color(0xFF2563EB))
            }
            // Категории / Разнообразие
            "разнообраз" in t || "категор" in t -> {
                facet(listOf(0.16f to 0.28f, 0.50f to 0.14f, 0.50f to 0.54f, 0.16f to 0.68f), Color(0xFFA78BFA))
                facet(listOf(0.84f to 0.28f, 0.50f to 0.14f, 0.50f to 0.54f, 0.84f to 0.68f), Color(0xFF7C3AED))
                facet(listOf(0.16f to 0.68f, 0.50f to 0.54f, 0.84f to 0.68f, 0.50f to 0.88f), Color(0xFFC4B5FD))
            }
            // Мастер экономии / Оригами-журавлик / Корона по умолчанию
            else -> {
                facet(listOf(0.50f to 0.12f, 0.86f to 0.42f, 0.50f to 0.62f), Color(0xFF67E8F9))
                facet(listOf(0.50f to 0.12f, 0.14f to 0.42f, 0.50f to 0.62f), Color(0xFF06B6D4))
                facet(listOf(0.14f to 0.42f, 0.50f to 0.62f, 0.50f to 0.88f), Color(0xFF0E7490))
                facet(listOf(0.86f to 0.42f, 0.50f to 0.62f, 0.50f to 0.88f), Color(0xFF22D3EE))
            }
        }
    }
}
