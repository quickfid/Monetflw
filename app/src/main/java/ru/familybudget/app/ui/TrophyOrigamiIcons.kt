package ru.familybudget.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import ru.familybudget.app.logic.TrophyTier
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 38 полностью уникальных коллекционных иконок достижений в стиле
 * «Ювелирные эмалевые пины Ателье» (Cloisonné Enamel, Thermal Atelier 2026).
 * Каждый ранг имеет собственную металлическую оправу (медь, титан, 18K латунь, чёрный родий)
 * и эмалевую палитру, а каждое из 38 достижений — неповторяющийся ювелирный символ внутри.
 */
@Composable
fun OrigamiTrophyIcon(
    title: String,
    unlocked: Boolean,
    modifier: Modifier = Modifier,
    tier: TrophyTier = TrophyTier.BRONZE
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = minOf(w, h) * 0.48f

        // 1. Металлическая оправа и поле эмали по рангу
        val wireColor: Color
        val enamelAccent: Color
        val enamelSecondary: Color

        if (!unlocked) {
            // Слепое тиснение на матовом камне (закрытое достижение)
            val lockedRim = Color(0xFFA8A399).copy(alpha = 0.48f)
            val lockedBg = Color(0xFFDCD8CE).copy(alpha = 0.24f)
            if (tier == TrophyTier.GOLD || tier == TrophyTier.PLATINUM) {
                val poly = regularPolygon(cx, cy, r, if (tier == TrophyTier.GOLD) 12 else 8, -PI / 2.0)
                drawPath(poly, lockedBg)
                drawPath(poly, lockedRim, style = Stroke(width = w * 0.032f, join = StrokeJoin.Round))
            } else {
                drawCircle(lockedBg, radius = r, center = Offset(cx, cy))
                drawCircle(lockedRim, radius = r, center = Offset(cx, cy), style = Stroke(width = w * 0.032f))
            }
            wireColor = Color(0xFF8A857B).copy(alpha = 0.62f)
            enamelAccent = Color(0xFFB5B0A6).copy(alpha = 0.34f)
            enamelSecondary = Color(0xFF9C978D).copy(alpha = 0.26f)
        } else {
            when (tier) {
                TrophyTier.BRONZE -> {
                    // Круглая патинированная медь + кремовый кант + изумрудная эмаль
                    drawCircle(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFFE0A77D), Color(0xFFB36D40), Color(0xFF7D4320)),
                            start = Offset(0f, 0f), end = Offset(w, h)
                        ),
                        radius = r, center = Offset(cx, cy)
                    )
                    drawCircle(Color(0xFFF5EFE0), radius = r * 0.85f, center = Offset(cx, cy))
                    drawCircle(Color(0xFF176142), radius = r * 0.72f, center = Offset(cx, cy))
                    drawCircle(Color(0xFFD4966A), radius = r * 0.72f, center = Offset(cx, cy), style = Stroke(w * 0.025f))
                    wireColor = Color(0xFFE7B38B)
                    enamelAccent = Color(0xFFF5EFE0)
                    enamelSecondary = Color(0xFF288B61)
                }
                TrophyTier.SILVER -> {
                    // Круглый матовый титан + кобальтовая эмаль
                    drawCircle(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFFE7ECF2), Color(0xFF9AA3AE), Color(0xFF606973)),
                            start = Offset(0f, 0f), end = Offset(w, h)
                        ),
                        radius = r, center = Offset(cx, cy)
                    )
                    drawCircle(Color(0xFF2B527E), radius = r * 0.84f, center = Offset(cx, cy))
                    drawCircle(Color(0xFF203E61), radius = r * 0.70f, center = Offset(cx, cy))
                    drawCircle(Color(0xFFD5DCE4), radius = r * 0.70f, center = Offset(cx, cy), style = Stroke(w * 0.024f))
                    wireColor = Color(0xFFE8EEF5)
                    enamelAccent = Color(0xFF4982BF)
                    enamelSecondary = Color(0xFFC5D4E6)
                }
                TrophyTier.GOLD -> {
                    // 12-угольная латунь 18K + глубокий обсидиан + золотой и киноварный эмалевый декор
                    val outer = regularPolygon(cx, cy, r, 12, -PI / 2.0)
                    drawPath(
                        outer,
                        brush = Brush.linearGradient(
                            listOf(Color(0xFFF6DC88), Color(0xFFC89B2E), Color(0xFF8B6410)),
                            start = Offset(0f, 0f), end = Offset(w, h)
                        )
                    )
                    val inner = regularPolygon(cx, cy, r * 0.84f, 12, -PI / 2.0)
                    drawPath(inner, Color(0xFF161513))
                    drawPath(inner, Color(0xFFE8C662), style = Stroke(w * 0.024f, join = StrokeJoin.Round))
                    drawCircle(Color(0xFF1F1D19), radius = r * 0.68f, center = Offset(cx, cy))
                    drawCircle(Color(0xFFEED074), radius = r * 0.68f, center = Offset(cx, cy), style = Stroke(w * 0.024f))
                    wireColor = Color(0xFFF4D77B)
                    enamelAccent = Color(0xFFD94524)
                    enamelSecondary = Color(0xFFE9C252)
                }
                TrophyTier.PLATINUM -> {
                    // 8-угольный чёрный родий + золотой кант + киноварь + слоновая кость
                    val outer = regularPolygon(cx, cy, r, 8, -PI / 8.0)
                    drawPath(
                        outer,
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF474642), Color(0xFF1F1E1C), Color(0xFF0E0E0C)),
                            start = Offset(0f, 0f), end = Offset(w, h)
                        )
                    )
                    val mid = regularPolygon(cx, cy, r * 0.85f, 8, -PI / 8.0)
                    drawPath(mid, Color(0xFFC92E22))
                    drawPath(mid, Color(0xFFE2C36B), style = Stroke(w * 0.024f, join = StrokeJoin.Round))
                    val core = regularPolygon(cx, cy, r * 0.72f, 8, -PI / 8.0)
                    drawPath(core, Color(0xFFF6F2E7))
                    drawPath(core, Color(0xFFDFBE62), style = Stroke(w * 0.022f, join = StrokeJoin.Round))
                    wireColor = Color(0xFF1A1917)
                    enamelAccent = Color(0xFFD93829)
                    enamelSecondary = Color(0xFFD5B14F)
                }
            }
        }

        val strokeW = w * 0.036f
        val wireStroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun poly(pts: List<Pair<Float, Float>>, fill: Color? = null, stroke: Color = wireColor) {
            val p = Path().apply {
                moveTo(pts[0].first * w, pts[0].second * h)
                for (i in 1 until pts.size) lineTo(pts[i].first * w, pts[i].second * h)
                close()
            }
            if (fill != null) drawPath(p, fill)
            drawPath(p, stroke, style = wireStroke)
        }

        fun seg(x1: Float, y1: Float, x2: Float, y2: Float, color: Color = wireColor, width: Float = strokeW) {
            drawLine(color, Offset(x1 * w, y1 * h), Offset(x2 * w, y2 * h), strokeWidth = width, cap = StrokeCap.Round)
        }

        fun dot(x: Float, y: Float, rad: Float, fill: Color, stroke: Color? = null) {
            drawCircle(fill, radius = rad * w, center = Offset(x * w, y * h))
            if (stroke != null) drawCircle(stroke, radius = rad * w, center = Offset(x * w, y * h), style = wireStroke)
        }

        // 2. 38 полностью уникальных перегородчатых символов (вписаны в центральную зону 0.24..0.76)
        when (title) {
            // ═══ БРОНЗА (14 уникальных) ═══
            "Первый шаг" -> { // Росток с двумя листьями
                seg(0.50f, 0.72f, 0.50f, 0.34f)
                poly(listOf(0.50f to 0.44f, 0.70f to 0.30f, 0.66f to 0.48f), enamelSecondary)
                poly(listOf(0.50f to 0.52f, 0.30f to 0.38f, 0.34f to 0.56f), enamelAccent)
            }
            "Первый доход" -> { // Монета-ромб с гранью
                poly(listOf(0.50f to 0.24f, 0.72f to 0.50f, 0.50f to 0.76f, 0.28f to 0.50f), enamelAccent)
                seg(0.50f, 0.32f, 0.50f, 0.68f, enamelSecondary)
                seg(0.42f, 0.50f, 0.58f, 0.50f, enamelSecondary)
            }
            "Десятка" -> { // Бабочка / двойной флажок «X»
                poly(listOf(0.28f to 0.30f, 0.50f to 0.50f, 0.28f to 0.70f), enamelAccent)
                poly(listOf(0.72f to 0.30f, 0.50f to 0.50f, 0.72f to 0.70f), enamelSecondary)
                dot(0.50f, 0.50f, 0.06f, wireColor)
            }
            "Первая заметка" -> { // Лист с загнутым уголком и строками
                poly(listOf(0.32f to 0.26f, 0.58f to 0.26f, 0.68f to 0.36f, 0.68f to 0.74f, 0.32f to 0.74f), enamelAccent)
                seg(0.58f, 0.26f, 0.58f, 0.36f)
                seg(0.58f, 0.36f, 0.68f, 0.36f)
                seg(0.40f, 0.48f, 0.60f, 0.48f, enamelSecondary)
                seg(0.40f, 0.58f, 0.54f, 0.58f, enamelSecondary)
            }
            "3 дня подряд" -> { // Тройной язычок пламени
                poly(listOf(0.50f to 0.24f, 0.68f to 0.52f, 0.60f to 0.72f, 0.40f to 0.72f, 0.32f to 0.52f), enamelAccent)
                poly(listOf(0.50f to 0.42f, 0.58f to 0.58f, 0.50f to 0.70f, 0.42f to 0.58f), enamelSecondary)
            }
            "План месяца" -> { // Планшет с зажимом и отметкой
                poly(listOf(0.32f to 0.30f, 0.68f to 0.30f, 0.68f to 0.74f, 0.32f to 0.74f), enamelAccent)
                poly(listOf(0.42f to 0.24f, 0.58f to 0.24f, 0.58f to 0.33f, 0.42f to 0.33f), enamelSecondary)
                seg(0.41f, 0.52f, 0.48f, 0.59f, enamelSecondary)
                seg(0.48f, 0.59f, 0.60f, 0.44f, enamelSecondary)
            }
            "День без трат" -> { // Лотос дзен из 3 лепестков
                poly(listOf(0.50f to 0.26f, 0.60f to 0.58f, 0.40f to 0.58f), enamelAccent)
                poly(listOf(0.26f to 0.46f, 0.46f to 0.58f, 0.38f to 0.70f), enamelSecondary)
                poly(listOf(0.74f to 0.46f, 0.54f to 0.58f, 0.62f to 0.70f), enamelSecondary)
            }
            "Разнообразие" -> { // Четырёхлопастная вертушка
                poly(listOf(0.50f to 0.50f, 0.50f to 0.26f, 0.68f to 0.34f), enamelAccent)
                poly(listOf(0.50f to 0.50f, 0.74f to 0.50f, 0.66f to 0.68f), enamelSecondary)
                poly(listOf(0.50f to 0.50f, 0.50f to 0.74f, 0.32f to 0.66f), enamelAccent)
                poly(listOf(0.50f to 0.50f, 0.26f to 0.50f, 0.34f to 0.32f), enamelSecondary)
            }
            "Первый платёж" -> { // Крупная ювелирная галочка-лента
                poly(
                    listOf(0.26f to 0.52f, 0.34f to 0.44f, 0.45f to 0.56f, 0.66f to 0.30f, 0.74f to 0.38f, 0.45f to 0.72f),
                    enamelAccent
                )
            }
            "Платежи в срок" -> { // Песочные часы
                poly(listOf(0.32f to 0.26f, 0.68f to 0.26f, 0.50f to 0.50f), enamelAccent)
                poly(listOf(0.32f to 0.74f, 0.68f to 0.74f, 0.50f to 0.50f), enamelSecondary)
            }
            "Командная работа" -> { // Семейный дом с двумя окнами
                poly(listOf(0.50f to 0.25f, 0.74f to 0.47f, 0.26f to 0.47f), enamelSecondary)
                poly(listOf(0.32f to 0.47f, 0.68f to 0.47f, 0.68f to 0.73f, 0.32f to 0.73f), enamelAccent)
                dot(0.43f, 0.58f, 0.045f, enamelSecondary)
                dot(0.57f, 0.58f, 0.045f, enamelSecondary)
            }
            "Первый перевод" -> { // Две встречные стрелы обмена
                seg(0.28f, 0.40f, 0.70f, 0.40f)
                seg(0.58f, 0.30f, 0.70f, 0.40f)
                seg(0.58f, 0.50f, 0.70f, 0.40f)
                seg(0.72f, 0.60f, 0.30f, 0.60f, enamelAccent)
                seg(0.42f, 0.50f, 0.30f, 0.60f, enamelAccent)
                seg(0.42f, 0.70f, 0.30f, 0.60f, enamelAccent)
            }
            "Два счёта" -> { // Две перекрывающиеся карты
                poly(listOf(0.26f to 0.32f, 0.64f to 0.32f, 0.64f to 0.58f, 0.26f to 0.58f), enamelSecondary)
                poly(listOf(0.36f to 0.44f, 0.74f to 0.44f, 0.74f to 0.70f, 0.36f to 0.70f), enamelAccent)
            }
            "Выходной без трат" -> { // Парусник на волне
                poly(listOf(0.50f to 0.25f, 0.70f to 0.56f, 0.50f to 0.56f), enamelAccent)
                poly(listOf(0.46f to 0.34f, 0.46f to 0.56f, 0.30f to 0.56f), enamelSecondary)
                poly(listOf(0.26f to 0.61f, 0.74f to 0.61f, 0.64f to 0.73f, 0.36f to 0.73f), enamelAccent)
            }

            // ═══ СЕРЕБРО (13 уникальных) ═══
            "Неделя подряд" -> { // Молния энергии
                poly(
                    listOf(0.55f to 0.24f, 0.32f to 0.52f, 0.49f to 0.52f, 0.45f to 0.76f, 0.68f to 0.48f, 0.51f to 0.48f),
                    enamelSecondary
                )
            }
            "Железная привычка" -> { // Стальной гранёный шестиугольник
                val hex = regularPolygon(cx, cy, w * 0.23f, 6, -PI / 2.0)
                drawPath(hex, enamelAccent)
                drawPath(hex, wireColor, style = wireStroke)
                dot(0.50f, 0.50f, 0.07f, enamelSecondary, wireColor)
            }
            "Внимание к деталям" -> { // Лупа / кристалл-глаз
                poly(listOf(0.24f to 0.50f, 0.50f to 0.32f, 0.76f to 0.50f, 0.50f to 0.68f), enamelAccent)
                dot(0.50f, 0.50f, 0.09f, enamelSecondary, wireColor)
            }
            "Аккуратный архив" -> { // Раскрытая книга учёта
                poly(listOf(0.26f to 0.32f, 0.50f to 0.39f, 0.50f to 0.70f, 0.26f to 0.63f), enamelAccent)
                poly(listOf(0.74f to 0.32f, 0.50f to 0.39f, 0.50f to 0.70f, 0.74f to 0.63f), enamelSecondary)
            }
            "25 записей" -> { // Бумажный самолётик
                poly(listOf(0.25f to 0.48f, 0.75f to 0.27f, 0.46f to 0.58f), enamelSecondary)
                poly(listOf(0.75f to 0.27f, 0.58f to 0.73f, 0.46f to 0.58f), enamelAccent)
            }
            "50 записей" -> { // Сложенный кассовый чек
                poly(
                    listOf(0.32f to 0.25f, 0.68f to 0.25f, 0.68f to 0.73f, 0.59f to 0.67f, 0.50f to 0.73f, 0.41f to 0.67f, 0.32f to 0.73f),
                    enamelAccent
                )
                seg(0.40f, 0.39f, 0.60f, 0.39f)
                seg(0.40f, 0.51f, 0.56f, 0.51f)
            }
            "10 категорий" -> { // Изометрический куб
                poly(listOf(0.50f to 0.25f, 0.72f to 0.37f, 0.50f to 0.49f, 0.28f to 0.37f), enamelSecondary)
                poly(listOf(0.28f to 0.37f, 0.50f to 0.49f, 0.50f to 0.74f, 0.28f to 0.62f), enamelAccent)
                poly(listOf(0.72f to 0.37f, 0.50f to 0.49f, 0.50f to 0.74f, 0.72f to 0.62f), enamelAccent.copy(alpha = 0.75f))
            }
            "Два месяца плана" -> { // Две горные вершины
                poly(listOf(0.24f to 0.70f, 0.42f to 0.36f, 0.58f to 0.70f), enamelAccent)
                poly(listOf(0.44f to 0.70f, 0.62f to 0.28f, 0.76f to 0.70f), enamelSecondary)
            }
            "Стратег" -> { // Шахматная ладья
                poly(listOf(0.34f to 0.27f, 0.66f to 0.27f, 0.62f to 0.40f, 0.38f to 0.40f), enamelSecondary)
                poly(listOf(0.39f to 0.40f, 0.61f to 0.40f, 0.64f to 0.64f, 0.36f to 0.64f), enamelAccent)
                poly(listOf(0.30f to 0.64f, 0.70f to 0.64f, 0.72f to 0.74f, 0.28f to 0.74f), enamelSecondary)
            }
            "Без просрочек" -> { // Щит защитника
                poly(listOf(0.50f to 0.25f, 0.72f to 0.34f, 0.68f to 0.56f, 0.50f to 0.74f, 0.32f to 0.56f, 0.28f to 0.34f), enamelAccent)
                seg(0.50f, 0.28f, 0.50f, 0.70f)
            }
            "Накопитель" -> { // Копилка-лиса (геометрический силуэт)
                poly(listOf(0.30f to 0.28f, 0.44f to 0.42f, 0.28f to 0.50f), enamelSecondary)
                poly(listOf(0.70f to 0.28f, 0.56f to 0.42f, 0.72f to 0.50f), enamelSecondary)
                poly(listOf(0.28f to 0.50f, 0.50f to 0.39f, 0.72f to 0.50f, 0.50f to 0.74f), enamelAccent)
            }
            "Стабильный доход" -> { // Три ступени роста
                poly(listOf(0.28f to 0.58f, 0.40f to 0.58f, 0.40f to 0.72f, 0.28f to 0.72f), enamelAccent)
                poly(listOf(0.44f to 0.44f, 0.56f to 0.44f, 0.56f to 0.72f, 0.44f to 0.72f), enamelSecondary)
                poly(listOf(0.60f to 0.28f, 0.72f to 0.28f, 0.72f to 0.72f, 0.60f to 0.72f), enamelAccent)
            }
            "3 дня без трат" -> { // Трилистник равновесия
                dot(0.50f, 0.36f, 0.095f, enamelSecondary, wireColor)
                dot(0.39f, 0.54f, 0.095f, enamelAccent, wireColor)
                dot(0.61f, 0.54f, 0.095f, enamelAccent, wireColor)
                seg(0.50f, 0.62f, 0.50f, 0.74f)
            }

            // ═══ ЗОЛОТО (11 уникальных) ═══
            "Месяц дисциплины" -> { // Гранёный бриллиант
                poly(listOf(0.36f to 0.28f, 0.64f to 0.28f, 0.74f to 0.44f, 0.50f to 0.74f, 0.26f to 0.44f), enamelSecondary)
                seg(0.26f, 0.44f, 0.74f, 0.44f)
                seg(0.36f, 0.28f, 0.50f, 0.44f)
                seg(0.64f, 0.28f, 0.50f, 0.44f)
            }
            "2 месяца подряд" -> { // Полярная 4-лучевая звезда
                poly(
                    listOf(
                        0.50f to 0.22f, 0.57f to 0.43f, 0.78f to 0.50f, 0.57f to 0.57f,
                        0.50f to 0.78f, 0.43f to 0.57f, 0.22f to 0.50f, 0.43f to 0.43f
                    ),
                    enamelSecondary
                )
                dot(0.50f, 0.50f, 0.055f, enamelAccent)
            }
            "100 дней подряд" -> { // Восходящее солнце с лучами
                dot(0.50f, 0.52f, 0.14f, enamelAccent, wireColor)
                seg(0.26f, 0.68f, 0.74f, 0.68f)
                seg(0.50f, 0.24f, 0.50f, 0.33f)
                seg(0.30f, 0.34f, 0.36f, 0.40f)
                seg(0.70f, 0.34f, 0.64f, 0.40f)
            }
            "100 записей" -> { // Орденская медаль с лентами
                poly(listOf(0.36f to 0.52f, 0.46f to 0.52f, 0.40f to 0.76f, 0.32f to 0.72f), enamelAccent)
                poly(listOf(0.54f to 0.52f, 0.64f to 0.52f, 0.68f to 0.72f, 0.60f to 0.76f), enamelAccent)
                dot(0.50f, 0.40f, 0.14f, enamelSecondary, wireColor)
            }
            "Профи учёта" -> { // Ракета
                poly(listOf(0.50f to 0.23f, 0.61f to 0.44f, 0.61f to 0.62f, 0.39f to 0.62f, 0.39f to 0.44f), enamelSecondary)
                poly(listOf(0.39f to 0.54f, 0.29f to 0.68f, 0.39f to 0.64f), enamelAccent)
                poly(listOf(0.61f to 0.54f, 0.71f to 0.68f, 0.61f to 0.64f), enamelAccent)
                dot(0.50f, 0.45f, 0.045f, enamelAccent)
            }
            "500 записей" -> { // Античный храм-колоннада
                poly(listOf(0.50f to 0.25f, 0.74f to 0.40f, 0.26f to 0.40f), enamelSecondary)
                seg(0.34f, 0.40f, 0.34f, 0.66f)
                seg(0.50f, 0.40f, 0.50f, 0.66f)
                seg(0.66f, 0.40f, 0.66f, 0.66f)
                poly(listOf(0.26f to 0.66f, 0.74f to 0.66f, 0.74f to 0.74f, 0.26f to 0.74f), enamelAccent)
            }
            "Полгода плана" -> { // Компас-роза ветров
                poly(listOf(0.50f to 0.24f, 0.57f to 0.50f, 0.43f to 0.50f), enamelAccent)
                poly(listOf(0.50f to 0.76f, 0.57f to 0.50f, 0.43f to 0.50f), enamelSecondary)
                seg(0.28f, 0.50f, 0.72f, 0.50f)
            }
            "Год с бюджетом" -> { // Глобус с меридианом
                dot(0.50f, 0.50f, 0.22f, enamelSecondary.copy(alpha = 0.28f), wireColor)
                drawOval(wireColor, topLeft = Offset(0.39f * w, 0.28f * h), size = Size(0.22f * w, 0.44f * h), style = wireStroke)
                seg(0.28f, 0.50f, 0.72f, 0.50f)
            }
            "В рамках плана" -> { // Мишень снайпера
                dot(0.50f, 0.50f, 0.22f, enamelAccent.copy(alpha = 0.22f), wireColor)
                dot(0.50f, 0.50f, 0.13f, enamelSecondary.copy(alpha = 0.28f), wireColor)
                dot(0.50f, 0.50f, 0.055f, enamelAccent)
            }
            "Супер-копилка" -> { // Корона хранителя
                poly(
                    listOf(0.28f to 0.64f, 0.25f to 0.38f, 0.39f to 0.49f, 0.50f to 0.30f, 0.61f to 0.49f, 0.75f to 0.38f, 0.72f to 0.64f),
                    enamelSecondary
                )
                seg(0.28f, 0.70f, 0.72f, 0.70f, enamelAccent)
            }
            else -> { // Мастер экономии — Парящий журавлик
                poly(listOf(0.50f to 0.48f, 0.24f to 0.34f, 0.36f to 0.58f), enamelSecondary)
                poly(listOf(0.50f to 0.48f, 0.76f to 0.34f, 0.64f to 0.58f), enamelAccent)
                poly(listOf(0.36f to 0.58f, 0.50f to 0.48f, 0.64f to 0.58f, 0.50f to 0.74f), enamelSecondary)
            }
        }
    }
}

private fun DrawScope.regularPolygon(
    cx: Float,
    cy: Float,
    radius: Float,
    sides: Int,
    startAngleRad: Double
): Path = Path().apply {
    for (i in 0 until sides) {
        val a = startAngleRad + 2.0 * PI * i / sides
        val x = cx + (radius * cos(a)).toFloat()
        val y = cy + (radius * sin(a)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}
