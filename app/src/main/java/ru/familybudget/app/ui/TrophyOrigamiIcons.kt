package ru.familybudget.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * 38 полностью уникальных векторных иконок достижений в стиле «Фарфоровое Оригами со световым ребром».
 * Каждое достижение имеет собственный неповторяющийся силуэт и палитру из гранёных бумажных полигонов.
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
        val stroke = Stroke(width = w * 0.04f, cap = StrokeCap.Round, join = StrokeJoin.Round)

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

        when (title) {
            // --- БРОНЗА (14 уникальных) ---
            "Первый шаг" -> { // Росток
                facet(listOf(0.50f to 0.14f, 0.84f to 0.36f, 0.50f to 0.68f), Color(0xFF4ADE80))
                facet(listOf(0.50f to 0.14f, 0.16f to 0.36f, 0.50f to 0.68f), Color(0xFF158055))
                facet(listOf(0.50f to 0.58f, 0.62f to 0.88f, 0.38f to 0.88f), Color(0xFF0E5A3C))
            }
            "Первый доход" -> { // Золотая монета-ромб
                facet(listOf(0.50f to 0.12f, 0.84f to 0.50f, 0.50f to 0.50f), Color(0xFFFDE68A))
                facet(listOf(0.50f to 0.12f, 0.16f to 0.50f, 0.50f to 0.50f), Color(0xFFF59E0B))
                facet(listOf(0.16f to 0.50f, 0.50f to 0.50f, 0.50f to 0.88f), Color(0xFFD97706))
                facet(listOf(0.84f to 0.50f, 0.50f to 0.50f, 0.50f to 0.88f), Color(0xFFB45309))
            }
            "Десятка" -> { // Оригами-бантик / песочная лента
                facet(listOf(0.14f to 0.22f, 0.50f to 0.50f, 0.14f to 0.78f), Color(0xFF60A5FA))
                facet(listOf(0.86f to 0.22f, 0.50f to 0.50f, 0.86f to 0.78f), Color(0xFF2563EB))
                facet(listOf(0.38f to 0.38f, 0.62f to 0.38f, 0.50f to 0.62f), Color(0xFFBFDBFE))
            }
            "Первая заметка" -> { // Лист с загнутым уголком
                facet(listOf(0.20f to 0.14f, 0.64f to 0.14f, 0.64f to 0.86f, 0.20f to 0.86f), Color(0xFFFEF9C3))
                facet(listOf(0.64f to 0.14f, 0.82f to 0.32f, 0.64f to 0.32f), Color(0xFFEAB308))
                facet(listOf(0.64f to 0.32f, 0.82f to 0.32f, 0.82f to 0.86f, 0.64f to 0.86f), Color(0xFFFDE047))
            }
            "3 дня подряд" -> { // Огонёк
                facet(listOf(0.50f to 0.10f, 0.78f to 0.56f, 0.50f to 0.88f), Color(0xFFFB923C))
                facet(listOf(0.50f to 0.10f, 0.22f to 0.56f, 0.50f to 0.88f), Color(0xFFEA580C))
                facet(listOf(0.50f to 0.42f, 0.64f to 0.70f, 0.50f to 0.88f, 0.36f to 0.70f), Color(0xFFFDE047))
            }
            "План месяца" -> { // Планшет с зажимом
                facet(listOf(0.34f to 0.12f, 0.66f to 0.12f, 0.66f to 0.26f, 0.34f to 0.26f), Color(0xFF0284C7))
                facet(listOf(0.20f to 0.22f, 0.80f to 0.22f, 0.80f to 0.88f, 0.20f to 0.88f), Color(0xFFE0F2FE))
                facet(listOf(0.20f to 0.56f, 0.80f to 0.22f, 0.80f to 0.88f), Color(0xFF7DD3FC))
            }
            "День без трат" -> { // Лотос дзен
                facet(listOf(0.50f to 0.16f, 0.66f to 0.68f, 0.34f to 0.68f), Color(0xFF5EEAD4))
                facet(listOf(0.14f to 0.42f, 0.46f to 0.54f, 0.34f to 0.82f), Color(0xFF14B8A6))
                facet(listOf(0.86f to 0.42f, 0.54f to 0.54f, 0.66f to 0.82f), Color(0xFF0D9488))
            }
            "Разнообразие" -> { // 4-цветная вертушка
                facet(listOf(0.50f to 0.50f, 0.50f to 0.14f, 0.82f to 0.26f), Color(0xFFF472B6))
                facet(listOf(0.50f to 0.50f, 0.86f to 0.50f, 0.74f to 0.82f), Color(0xFFFBBF24))
                facet(listOf(0.50f to 0.50f, 0.50f to 0.86f, 0.18f to 0.74f), Color(0xFF34D399))
                facet(listOf(0.50f to 0.50f, 0.14f to 0.50f, 0.26f to 0.18f), Color(0xFF60A5FA))
            }
            "Первый платёж" -> { // Галочка-лента
                facet(listOf(0.16f to 0.52f, 0.30f to 0.40f, 0.44f to 0.64f, 0.38f to 0.80f), Color(0xFF10B981))
                facet(listOf(0.38f to 0.80f, 0.44f to 0.64f, 0.84f to 0.22f, 0.86f to 0.36f), Color(0xFF34D399))
            }
            "Платежи в срок" -> { // Песочные часы
                facet(listOf(0.22f to 0.14f, 0.78f to 0.14f, 0.50f to 0.50f), Color(0xFF38BDF8))
                facet(listOf(0.22f to 0.86f, 0.78f to 0.86f, 0.50f to 0.50f), Color(0xFFF59E0B))
            }
            "Командная работа" -> { // Семейный домик
                facet(listOf(0.50f to 0.14f, 0.86f to 0.48f, 0.50f to 0.48f), Color(0xFFF472B6))
                facet(listOf(0.50f to 0.14f, 0.14f to 0.48f, 0.50f to 0.48f), Color(0xFFEC4899))
                facet(listOf(0.24f to 0.48f, 0.76f to 0.48f, 0.76f to 0.86f, 0.24f to 0.86f), Color(0xFFFCE7F3))
            }
            "Первый перевод" -> { // Две встречные стрелки
                facet(listOf(0.14f to 0.34f, 0.64f to 0.16f, 0.64f to 0.48f), Color(0xFF38BDF8))
                facet(listOf(0.86f to 0.66f, 0.36f to 0.52f, 0.36f to 0.84f), Color(0xFF0284C7))
            }
            "Два счёта" -> { // Две перекрывающиеся карты
                facet(listOf(0.14f to 0.22f, 0.72f to 0.22f, 0.72f to 0.64f, 0.14f to 0.64f), Color(0xFF818CF8))
                facet(listOf(0.28f to 0.38f, 0.86f to 0.38f, 0.86f to 0.80f, 0.28f to 0.80f), Color(0xFF34D399))
            }
            "Выходной без трат" -> { // Парусник
                facet(listOf(0.50f to 0.14f, 0.80f to 0.62f, 0.50f to 0.62f), Color(0xFFF8FAFC))
                facet(listOf(0.46f to 0.24f, 0.46f to 0.62f, 0.22f to 0.62f), Color(0xFFBAE6FD))
                facet(listOf(0.16f to 0.68f, 0.84f to 0.68f, 0.70f to 0.86f, 0.30f to 0.86f), Color(0xFF0284C7))
            }

            // --- СЕРЕБРО (13 уникальных) ---
            "Неделя подряд" -> { // Молния
                facet(listOf(0.58f to 0.10f, 0.24f to 0.54f, 0.52f to 0.54f), Color(0xFFFDE047))
                facet(listOf(0.42f to 0.90f, 0.76f to 0.46f, 0.48f to 0.46f), Color(0xFFF59E0B))
            }
            "Железная привычка" -> { // Стальной шестиугольник
                facet(listOf(0.50f to 0.12f, 0.84f to 0.30f, 0.50f to 0.50f), Color(0xFFE2E8F0))
                facet(listOf(0.50f to 0.12f, 0.16f to 0.30f, 0.50f to 0.50f), Color(0xFF94A3B8))
                facet(listOf(0.16f to 0.30f, 0.50f to 0.50f, 0.16f to 0.70f), Color(0xFF64748B))
                facet(listOf(0.84f to 0.30f, 0.50f to 0.50f, 0.84f to 0.70f), Color(0xFFCBD5E1))
                facet(listOf(0.16f to 0.70f, 0.50f to 0.50f, 0.84f to 0.70f, 0.50f to 0.88f), Color(0xFF475569))
            }
            "Внимание к деталям" -> { // Кристалл-глаз / лупа
                facet(listOf(0.12f to 0.50f, 0.50f to 0.22f, 0.88f to 0.50f), Color(0xFFA5F3FC))
                facet(listOf(0.12f to 0.50f, 0.50f to 0.78f, 0.88f to 0.50f), Color(0xFF06B6D4))
                facet(listOf(0.50f to 0.36f, 0.64f to 0.50f, 0.50f to 0.64f, 0.36f to 0.50f), Color(0xFF0E7490))
            }
            "Аккуратный архив" -> { // Раскрытая книга
                facet(listOf(0.14f to 0.24f, 0.50f to 0.34f, 0.50f to 0.82f, 0.14f to 0.72f), Color(0xFFDDD6FE))
                facet(listOf(0.86f to 0.24f, 0.50f to 0.34f, 0.50f to 0.82f, 0.86f to 0.72f), Color(0xFF8B5CF6))
            }
            "25 записей" -> { // Бумажный самолётик
                facet(listOf(0.14f to 0.48f, 0.86f to 0.16f, 0.44f to 0.60f), Color(0xFFF8FAFC))
                facet(listOf(0.86f to 0.16f, 0.62f to 0.84f, 0.44f to 0.60f), Color(0xFF38BDF8))
                facet(listOf(0.44f to 0.60f, 0.48f to 0.82f, 0.56f to 0.70f), Color(0xFF0284C7))
            }
            "50 записей" -> { // Сложенный чек-лента
                facet(listOf(0.24f to 0.14f, 0.76f to 0.14f, 0.76f to 0.46f, 0.24f to 0.36f), Color(0xFFF1F5F9))
                facet(listOf(0.24f to 0.36f, 0.76f to 0.46f, 0.76f to 0.72f, 0.24f to 0.62f), Color(0xFFCBD5E1))
                facet(listOf(0.24f to 0.62f, 0.76f to 0.72f, 0.64f to 0.88f, 0.36f to 0.88f), Color(0xFF94A3B8))
            }
            "10 категорий" -> { // 3D изометрический куб
                facet(listOf(0.50f to 0.12f, 0.84f to 0.30f, 0.50f to 0.48f, 0.16f to 0.30f), Color(0xFFC4B5FD))
                facet(listOf(0.16f to 0.30f, 0.50f to 0.48f, 0.50f to 0.88f, 0.16f to 0.70f), Color(0xFF7C3AED))
                facet(listOf(0.84f to 0.30f, 0.50f to 0.48f, 0.50f to 0.88f, 0.84f to 0.70f), Color(0xFF5B21B6))
            }
            "Два месяца плана" -> { // Две горные вершины
                facet(listOf(0.12f to 0.82f, 0.40f to 0.28f, 0.64f to 0.82f), Color(0xFF38BDF8))
                facet(listOf(0.42f to 0.82f, 0.68f to 0.20f, 0.88f to 0.82f), Color(0xFF0369A1))
                facet(listOf(0.68f to 0.20f, 0.76f to 0.40f, 0.60f to 0.40f), Color(0xFFF8FAFC))
            }
            "Стратег" -> { // Шахматная фигура / башня
                facet(listOf(0.26f to 0.16f, 0.74f to 0.16f, 0.68f to 0.36f, 0.32f to 0.36f), Color(0xFF6366F1))
                facet(listOf(0.34f to 0.36f, 0.66f to 0.36f, 0.74f to 0.74f, 0.26f to 0.74f), Color(0xFFA5B4FC))
                facet(listOf(0.20f to 0.74f, 0.80f to 0.74f, 0.84f to 0.88f, 0.16f to 0.88f), Color(0xFF4338CA))
            }
            "Без просрочек" -> { // Щит защитника
                facet(listOf(0.50f to 0.12f, 0.84f to 0.26f, 0.50f to 0.88f), Color(0xFF34D399))
                facet(listOf(0.50f to 0.12f, 0.16f to 0.26f, 0.50f to 0.88f), Color(0xFF059669))
            }
            "Накопитель" -> { // Оригами-лисичка / копилка
                facet(listOf(0.20f to 0.18f, 0.44f to 0.40f, 0.18f to 0.52f), Color(0xFFFB7185))
                facet(listOf(0.80f to 0.18f, 0.56f to 0.40f, 0.82f to 0.52f), Color(0xFFE11D48))
                facet(listOf(0.18f to 0.52f, 0.50f to 0.36f, 0.82f to 0.52f, 0.50f to 0.86f), Color(0xFFFDA4AF))
            }
            "Стабильный доход" -> { // Ступени роста
                facet(listOf(0.16f to 0.64f, 0.36f to 0.64f, 0.36f to 0.86f, 0.16f to 0.86f), Color(0xFF6EE7B7))
                facet(listOf(0.40f to 0.44f, 0.60f to 0.44f, 0.60f to 0.86f, 0.40f to 0.86f), Color(0xFF34D399))
                facet(listOf(0.64f to 0.20f, 0.84f to 0.20f, 0.84f to 0.86f, 0.64f to 0.86f), Color(0xFF059669))
            }
            "3 дня без трат" -> { // Трилистник
                facet(listOf(0.50f to 0.14f, 0.68f to 0.42f, 0.50f to 0.56f, 0.32f to 0.42f), Color(0xFF86EFAC))
                facet(listOf(0.16f to 0.46f, 0.48f to 0.56f, 0.36f to 0.82f), Color(0xFF22C55E))
                facet(listOf(0.84f to 0.46f, 0.52f to 0.56f, 0.64f to 0.82f), Color(0xFF16A34A))
            }

            // --- ЗОЛОТО (11 уникальных) ---
            "Месяц дисциплины" -> { // Гранёный бриллиант
                facet(listOf(0.30f to 0.18f, 0.70f to 0.18f, 0.50f to 0.42f), Color(0xFFE0F2FE))
                facet(listOf(0.14f to 0.42f, 0.30f to 0.18f, 0.50f to 0.42f), Color(0xFF7DD3FC))
                facet(listOf(0.86f to 0.42f, 0.70f to 0.18f, 0.50f to 0.42f), Color(0xFF38BDF8))
                facet(listOf(0.14f to 0.42f, 0.50f to 0.42f, 0.50f to 0.88f), Color(0xFF0284C7))
                facet(listOf(0.86f to 0.42f, 0.50f to 0.42f, 0.50f to 0.88f), Color(0xFF0369A1))
            }
            "2 месяца подряд" -> { // Полярная звезда
                facet(listOf(0.50f to 0.10f, 0.62f to 0.38f, 0.50f to 0.50f, 0.38f to 0.38f), Color(0xFFFEF08A))
                facet(listOf(0.90f to 0.50f, 0.62f to 0.62f, 0.50f to 0.50f, 0.62f to 0.38f), Color(0xFFFACC15))
                facet(listOf(0.50f to 0.90f, 0.38f to 0.62f, 0.50f to 0.50f, 0.62f to 0.62f), Color(0xFFEAB308))
                facet(listOf(0.10f to 0.50f, 0.38f to 0.38f, 0.50f to 0.50f, 0.38f to 0.62f), Color(0xFFFDE047))
            }
            "100 дней подряд" -> { // Восходящее солнце
                facet(listOf(0.50f to 0.12f, 0.64f to 0.36f, 0.36f to 0.36f), Color(0xFFFDE047))
                facet(listOf(0.18f to 0.38f, 0.82f to 0.38f, 0.68f to 0.74f, 0.32f to 0.74f), Color(0xFFF97316))
                facet(listOf(0.12f to 0.74f, 0.88f to 0.74f, 0.78f to 0.88f, 0.22f to 0.88f), Color(0xFFEA580C))
            }
            "100 записей" -> { // Медаль с лентами
                facet(listOf(0.28f to 0.52f, 0.44f to 0.52f, 0.36f to 0.88f, 0.22f to 0.82f), Color(0xFFEF4444))
                facet(listOf(0.56f to 0.52f, 0.72f to 0.52f, 0.78f to 0.82f, 0.64f to 0.88f), Color(0xFFDC2626))
                facet(listOf(0.50f to 0.14f, 0.78f to 0.38f, 0.50f to 0.62f, 0.22f to 0.38f), Color(0xFFFACC15))
            }
            "Профи учёта" -> { // Ракета
                facet(listOf(0.50f to 0.10f, 0.68f to 0.58f, 0.50f to 0.58f), Color(0xFFF8FAFC))
                facet(listOf(0.50f to 0.10f, 0.32f to 0.58f, 0.50f to 0.58f), Color(0xFFCBD5E1))
                facet(listOf(0.32f to 0.58f, 0.18f to 0.74f, 0.36f to 0.74f), Color(0xFFEF4444))
                facet(listOf(0.68f to 0.58f, 0.82f to 0.74f, 0.64f to 0.74f), Color(0xFFDC2626))
                facet(listOf(0.40f to 0.64f, 0.60f to 0.64f, 0.50f to 0.90f), Color(0xFFF97316))
            }
            "500 записей" -> { // Античный храм
                facet(listOf(0.50f to 0.14f, 0.86f to 0.36f, 0.14f to 0.36f), Color(0xFFFDE68A))
                facet(listOf(0.22f to 0.36f, 0.38f to 0.36f, 0.38f to 0.74f, 0.22f to 0.74f), Color(0xFFF8FAFC))
                facet(listOf(0.62f to 0.36f, 0.78f to 0.36f, 0.78f to 0.74f, 0.62f to 0.74f), Color(0xFFE2E8F0))
                facet(listOf(0.14f to 0.74f, 0.86f to 0.74f, 0.86f to 0.88f, 0.14f to 0.88f), Color(0xFFD97706))
            }
            "Полгода плана" -> { // Роза ветров / Компас
                facet(listOf(0.50f to 0.12f, 0.60f to 0.50f, 0.40f to 0.50f), Color(0xFFEF4444))
                facet(listOf(0.50f to 0.88f, 0.60f to 0.50f, 0.40f to 0.50f), Color(0xFFE2E8F0))
                facet(listOf(0.14f to 0.50f, 0.50f to 0.40f, 0.50f to 0.60f), Color(0xFF94A3B8))
                facet(listOf(0.86f to 0.50f, 0.50f to 0.40f, 0.50f to 0.60f), Color(0xFFCBD5E1))
            }
            "Год с бюджетом" -> { // Октагон-глобус
                facet(listOf(0.32f to 0.14f, 0.68f to 0.14f, 0.86f to 0.50f, 0.14f to 0.50f), Color(0xFF34D399))
                facet(listOf(0.14f to 0.50f, 0.86f to 0.50f, 0.68f to 0.86f, 0.32f to 0.86f), Color(0xFF0284C7))
                facet(listOf(0.50f to 0.14f, 0.66f to 0.50f, 0.50f to 0.86f, 0.34f to 0.50f), Color(0xFFA7F3D0))
            }
            "В рамках плана" -> { // Мишень
                facet(listOf(0.50f to 0.12f, 0.88f to 0.50f, 0.50f to 0.88f, 0.12f to 0.50f), Color(0xFFF87171))
                facet(listOf(0.50f to 0.28f, 0.72f to 0.50f, 0.50f to 0.72f, 0.28f to 0.50f), Color(0xFFF8FAFC))
                facet(listOf(0.50f to 0.40f, 0.60f to 0.50f, 0.50f to 0.60f, 0.40f to 0.50f), Color(0xFFDC2626))
            }
            "Супер-копилка" -> { // Королевская корона
                facet(listOf(0.14f to 0.32f, 0.34f to 0.56f, 0.22f to 0.82f), Color(0xFFF59E0B))
                facet(listOf(0.86f to 0.32f, 0.66f to 0.56f, 0.78f to 0.82f), Color(0xFFD97706))
                facet(listOf(0.50f to 0.18f, 0.78f to 0.82f, 0.22f to 0.82f), Color(0xFFFDE047))
            }
            else -> { // Мастер экономии — Оригами-журавлик
                facet(listOf(0.50f to 0.44f, 0.12f to 0.22f, 0.28f to 0.60f), Color(0xFF67E8F9))
                facet(listOf(0.50f to 0.44f, 0.88f to 0.22f, 0.72f to 0.60f), Color(0xFF22D3EE))
                facet(listOf(0.28f to 0.60f, 0.50f to 0.44f, 0.72f to 0.60f, 0.50f to 0.84f), Color(0xFF06B6D4))
            }
        }
    }
}
