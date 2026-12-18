package ru.familybudget.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@androidx.compose.runtime.Immutable
data class CategoryIconSpec(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val accentIcon: ImageVector,
    val lightBg: Color,
    val lightFg: Color,
    val darkBg: Color,
    val darkFg: Color
)

/**
 * 25 полностью уникальных двухцветных векторных иконок категорий в стиле
 * «Thermal Atelier 2026 — Чернильный дуотон на матовой бумаге».
 * Ни один силуэт не повторяется; вместо пёстрых пастельных квадратов —
 * единая бумажная марка с графитовым контуром и благородным цветовым акцентом.
 */
object CategoryIcons {
    private val ink = SolidColor(Color.Black)

    private val paperLight = Color(0xFFF4F2EC)
    private val paperDark = Color(0xFF22211E)

    private val vermilionL = Color(0xFFD93829)
    private val vermilionD = Color(0xFFF06556)
    private val emeraldL = Color(0xFF1B7A4B)
    private val emeraldD = Color(0xFF4EC289)
    private val ochreL = Color(0xFFB56914)
    private val ochreD = Color(0xFFE5A446)
    private val cobaltL = Color(0xFF215A8A)
    private val cobaltD = Color(0xFF6AAEE6)
    private val terracottaL = Color(0xFFB35327)
    private val terracottaD = Color(0xFFE68A5C)
    private val burgundyL = Color(0xFF8E3B46)
    private val burgundyD = Color(0xFFD97C89)
    private val slateL = Color(0xFF4E5A65)
    private val slateD = Color(0xFF9BA8B4)

    private fun vec(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(block).build()

    private fun spec(
        key: String,
        label: String,
        accentLight: Color,
        accentDark: Color,
        inkBlock: ImageVector.Builder.() -> Unit,
        accentBlock: ImageVector.Builder.() -> Unit
    ) = CategoryIconSpec(
        key = key,
        label = label,
        icon = vec("CatInk_$key", inkBlock),
        accentIcon = vec("CatAcc_$key", accentBlock),
        lightBg = paperLight,
        lightFg = accentLight,
        darkBg = paperDark,
        darkFg = accentDark
    )

    val all: List<CategoryIconSpec> by lazy {
        listOf(
            // 1. Продукты — корзина с ручками
            spec("food", "Продукты", vermilionL, vermilionD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(4.5f, 10f); lineTo(19.5f, 10f); lineTo(17.8f, 19f); lineTo(6.2f, 19f); close()
                    moveTo(12f, 13f); lineTo(12f, 16f)
                }
            }, {
                path(fill = ink, fillAlpha = 0.16f) {
                    moveTo(4.5f, 10f); lineTo(19.5f, 10f); lineTo(17.8f, 19f); lineTo(6.2f, 19f); close()
                }
                path(stroke = ink, strokeLineWidth = 1.95f, strokeLineCap = StrokeCap.Round) {
                    moveTo(8.5f, 10f); lineTo(11f, 5.2f)
                    moveTo(15.5f, 10f); lineTo(13f, 5.2f)
                }
            }),

            // 2. Жильё — дом с дверью
            spec("home", "Жильё", ochreL, ochreD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(3.8f, 11f); lineTo(12f, 4.2f); lineTo(20.2f, 11f)
                    moveTo(5.8f, 9.8f); lineTo(5.8f, 19.5f); lineTo(18.2f, 19.5f); lineTo(18.2f, 9.8f)
                }
            }, {
                path(fill = ink) {
                    moveTo(9.8f, 13f); lineTo(14.2f, 13f); lineTo(14.2f, 19.5f); lineTo(9.8f, 19.5f); close()
                }
            }),

            // 3. Транспорт — автомобиль
            spec("car", "Транспорт", cobaltL, cobaltD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(4.2f, 12.5f); lineTo(7f, 7f); lineTo(17f, 7f); lineTo(19.8f, 12.5f)
                    lineTo(19.8f, 17.2f); lineTo(4.2f, 17.2f); close()
                    moveTo(6.5f, 17.2f); lineTo(6.5f, 19.2f)
                    moveTo(17.5f, 17.2f); lineTo(17.5f, 19.2f)
                }
            }, {
                path(stroke = ink, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round) {
                    moveTo(6.2f, 11.5f); lineTo(17.8f, 11.5f)
                }
                path(fill = ink) {
                    moveTo(7.8f, 14.8f); horizontalLineToRelative(0.01f)
                    moveTo(7.8f, 13.6f); lineTo(9.1f, 14.8f); lineTo(7.8f, 16f); lineTo(6.5f, 14.8f); close()
                    moveTo(16.2f, 13.6f); lineTo(17.5f, 14.8f); lineTo(16.2f, 16f); lineTo(14.9f, 14.8f); close()
                }
            }),

            // 4. Развлечения — билет с вырезами и звездой
            spec("fun", "Развлечения", terracottaL, terracottaD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(4f, 7f); lineTo(20f, 7f); lineTo(20f, 10.2f); lineTo(18.2f, 12f); lineTo(20f, 13.8f)
                    lineTo(20f, 17f); lineTo(4f, 17f); lineTo(4f, 13.8f); lineTo(5.8f, 12f); lineTo(4f, 10.2f); close()
                }
            }, {
                path(fill = ink) {
                    moveTo(12f, 9f); lineTo(13.1f, 11.1f); lineTo(15.2f, 12f); lineTo(13.1f, 12.9f)
                    lineTo(12f, 15f); lineTo(10.9f, 12.9f); lineTo(8.8f, 12f); lineTo(10.9f, 11.1f); close()
                }
            }),

            // 5. Здоровье — аптечка с чётким крестом
            spec("health", "Здоровье", vermilionL, vermilionD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(4.5f, 7.5f); lineTo(19.5f, 7.5f); lineTo(19.5f, 19f); lineTo(4.5f, 19f); close()
                    moveTo(9f, 7.5f); lineTo(9f, 5.2f); lineTo(15f, 5.2f); lineTo(15f, 7.5f)
                }
            }, {
                path(stroke = ink, strokeLineWidth = 2.3f, strokeLineCap = StrokeCap.Round) {
                    moveTo(12f, 10.4f); lineTo(12f, 16.2f)
                    moveTo(9.1f, 13.3f); lineTo(14.9f, 13.3f)
                }
            }),

            // 6. Одежда — вешалка-плечики
            spec("cloth", "Одежда", burgundyL, burgundyD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(12f, 9.5f); lineTo(20f, 15.8f); lineTo(19.2f, 17.5f); lineTo(4.8f, 17.5f); lineTo(4f, 15.8f); close()
                }
            }, {
                path(stroke = ink, strokeLineWidth = 1.95f, strokeLineCap = StrokeCap.Round) {
                    moveTo(12f, 9.5f); lineTo(12f, 7.5f)
                    curveTo(12f, 5.6f, 14.5f, 5.2f, 14.5f, 6.8f)
                }
                path(fill = ink, fillAlpha = 0.20f) {
                    moveTo(12f, 9.5f); lineTo(18.5f, 15.5f); lineTo(5.5f, 15.5f); close()
                }
            }),

            // 7. Связь — антенна и радиоволны
            spec("net", "Связь", cobaltL, cobaltD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(12f, 12.5f); lineTo(12f, 19.5f)
                    moveTo(8.5f, 19.5f); lineTo(15.5f, 19.5f)
                    moveTo(7.2f, 10.2f); curveTo(9.5f, 7.2f, 14.5f, 7.2f, 16.8f, 10.2f)
                    moveTo(4.2f, 7.6f); curveTo(8.2f, 3.2f, 15.8f, 3.2f, 19.8f, 7.6f)
                }
            }, {
                path(fill = ink) {
                    moveTo(12f, 10.2f); lineTo(14.2f, 12.4f); lineTo(12f, 14.6f); lineTo(9.8f, 12.4f); close()
                }
            }),

            // 8. Маркетплейсы — посылка-куб со скотчем
            spec("marketplace", "Маркетплейсы", ochreL, ochreD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(12f, 3.8f); lineTo(19.6f, 7.8f); lineTo(19.6f, 16.4f); lineTo(12f, 20.2f)
                    lineTo(4.4f, 16.4f); lineTo(4.4f, 7.8f); close()
                    moveTo(4.4f, 7.8f); lineTo(12f, 11.8f); lineTo(19.6f, 7.8f)
                    moveTo(12f, 11.8f); lineTo(12f, 20.2f)
                }
            }, {
                path(stroke = ink, strokeLineWidth = 2.0f, strokeLineCap = StrokeCap.Round) {
                    moveTo(8.2f, 5.8f); lineTo(15.8f, 9.8f)
                }
                path(fill = ink, fillAlpha = 0.18f) {
                    moveTo(12f, 11.8f); lineTo(19.6f, 7.8f); lineTo(19.6f, 16.4f); lineTo(12f, 20.2f); close()
                }
            }),

            // 9. Сплит и рассрочки — три сегмента долей
            spec("installment", "Сплит и рассрочки", emeraldL, emeraldD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(3.8f, 8.5f); lineTo(20.2f, 8.5f); lineTo(20.2f, 15.5f); lineTo(3.8f, 15.5f); close()
                    moveTo(9.3f, 8.5f); lineTo(9.3f, 15.5f)
                    moveTo(14.7f, 8.5f); lineTo(14.7f, 15.5f)
                }
            }, {
                path(fill = ink) {
                    moveTo(4.4f, 9.2f); lineTo(8.8f, 9.2f); lineTo(8.8f, 14.8f); lineTo(4.4f, 14.8f); close()
                }
                path(fill = ink, fillAlpha = 0.45f) {
                    moveTo(9.8f, 9.2f); lineTo(14.2f, 9.2f); lineTo(14.2f, 14.8f); lineTo(9.8f, 14.8f); close()
                }
            }),

            // 10. Дети — пирамидка-кубики
            spec("kids", "Дети", terracottaL, terracottaD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(4.5f, 13f); lineTo(11f, 13f); lineTo(11f, 19.2f); lineTo(4.5f, 19.2f); close()
                    moveTo(13f, 13f); lineTo(19.5f, 13f); lineTo(19.5f, 19.2f); lineTo(13f, 19.2f); close()
                    moveTo(8.8f, 5f); lineTo(15.2f, 5f); lineTo(15.2f, 11.2f); lineTo(8.8f, 11.2f); close()
                }
            }, {
                path(fill = ink, fillAlpha = 0.28f) {
                    moveTo(8.8f, 5f); lineTo(15.2f, 5f); lineTo(15.2f, 11.2f); lineTo(8.8f, 11.2f); close()
                }
                path(fill = ink) {
                    moveTo(12f, 7.1f); lineTo(13.1f, 8.1f); lineTo(12f, 9.1f); lineTo(10.9f, 8.1f); close()
                }
            }),

            // 11. Питомцы — лапка
            spec("pets", "Питомцы", ochreL, ochreD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(12f, 11.5f)
                    curveTo(15.2f, 11.5f, 17.2f, 14.5f, 16.5f, 17.4f)
                    curveTo(15.8f, 19.5f, 13.8f, 19.2f, 12f, 18.6f)
                    curveTo(10.2f, 19.2f, 8.2f, 19.5f, 7.5f, 17.4f)
                    curveTo(6.8f, 14.5f, 8.8f, 11.5f, 12f, 11.5f); close()
                }
            }, {
                path(fill = ink) {
                    // 4 подушечки пальцев
                    moveTo(6.2f, 8.2f); lineTo(8f, 9.5f); lineTo(7.2f, 11.4f); lineTo(5.2f, 10.2f); close()
                    moveTo(9.8f, 5.2f); lineTo(11.6f, 6.4f); lineTo(10.8f, 8.8f); lineTo(8.8f, 7.6f); close()
                    moveTo(14.2f, 5.2f); lineTo(15.2f, 7.6f); lineTo(13.2f, 8.8f); lineTo(12.4f, 6.4f); close()
                    moveTo(17.8f, 8.2f); lineTo(18.8f, 10.2f); lineTo(16.8f, 11.4f); lineTo(16f, 9.5f); close()
                }
            }),

            // 12. Образование — академическая шапочка
            spec("edu", "Образование", cobaltL, cobaltD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(12f, 5f); lineTo(20.5f, 9.5f); lineTo(12f, 14f); lineTo(3.5f, 9.5f); close()
                    moveTo(7f, 11.8f); lineTo(7f, 16.8f); lineTo(12f, 19.2f); lineTo(17f, 16.8f); lineTo(17f, 11.8f)
                }
            }, {
                path(stroke = ink, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round) {
                    moveTo(19.5f, 10f); lineTo(19.5f, 16.5f)
                }
                path(fill = ink, fillAlpha = 0.22f) {
                    moveTo(12f, 5f); lineTo(20.5f, 9.5f); lineTo(12f, 14f); lineTo(3.5f, 9.5f); close()
                }
            }),

            // 13. Подарки — коробка с бантом
            spec("gift", "Подарки", vermilionL, vermilionD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(4.5f, 9.5f); lineTo(19.5f, 9.5f); lineTo(19.5f, 19.5f); lineTo(4.5f, 19.5f); close()
                    moveTo(3.8f, 9.5f); lineTo(20.2f, 9.5f)
                }
            }, {
                path(stroke = ink, strokeLineWidth = 2.0f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(12f, 9.5f); lineTo(12f, 19.5f)
                    moveTo(12f, 9.5f); lineTo(7.8f, 6.2f); lineTo(10.5f, 4.8f); lineTo(12f, 9.5f)
                    moveTo(12f, 9.5f); lineTo(16.2f, 6.2f); lineTo(13.5f, 4.8f); lineTo(12f, 9.5f)
                }
            }),

            // 14. Доход — банкнота с изумрудной печатью
            spec("salary", "Доход", emeraldL, emeraldD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(3.8f, 6.5f); lineTo(20.2f, 6.5f); lineTo(20.2f, 17.5f); lineTo(3.8f, 17.5f); close()
                }
            }, {
                path(fill = ink) {
                    moveTo(12f, 9.2f); lineTo(14.8f, 12f); lineTo(12f, 14.8f); lineTo(9.2f, 12f); close()
                }
                path(stroke = ink, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round) {
                    moveTo(6.8f, 9.5f); lineTo(6.8f, 10.2f)
                    moveTo(17.2f, 13.8f); lineTo(17.2f, 14.5f)
                }
            }),

            // 15. Перевод — две встречные стрелы
            spec("transfer", "Перевод", cobaltL, cobaltD, {
                path(stroke = ink, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(4.5f, 9f); lineTo(19.5f, 9f); lineTo(15.5f, 5.2f)
                }
            }, {
                path(stroke = ink, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(19.5f, 15f); lineTo(4.5f, 15f); lineTo(8.5f, 18.8f)
                }
            }),

            // 16. Коммунальные платежи — капля воды/энергии
            spec("utilities", "Коммунальные платежи", ochreL, ochreD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(12f, 3.8f)
                    curveTo(12f, 3.8f, 18.2f, 10.6f, 18.2f, 14.4f)
                    curveTo(18.2f, 17.8f, 15.4f, 20.2f, 12f, 20.2f)
                    curveTo(8.6f, 20.2f, 5.8f, 17.8f, 5.8f, 14.4f)
                    curveTo(5.8f, 10.6f, 12f, 3.8f, 12f, 3.8f); close()
                }
            }, {
                path(fill = ink, fillAlpha = 0.24f) {
                    moveTo(12f, 10f); lineTo(16f, 14.8f); lineTo(12f, 18.5f); lineTo(8f, 14.8f); close()
                }
                path(stroke = ink, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round) {
                    moveTo(9.2f, 15.2f); curveTo(9.8f, 16.8f, 11f, 17.4f, 12.2f, 17.4f)
                }
            }),

            // 17. Кредит — банковская карта с чипом
            spec("credit", "Кредит", slateL, slateD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(3.8f, 6.2f); lineTo(20.2f, 6.2f); lineTo(20.2f, 17.8f); lineTo(3.8f, 17.8f); close()
                    moveTo(3.8f, 10.2f); lineTo(20.2f, 10.2f)
                }
            }, {
                path(fill = ink) {
                    moveTo(6.5f, 13f); lineTo(10.5f, 13f); lineTo(10.5f, 15.5f); lineTo(6.5f, 15.5f); close()
                }
            }),

            // 18. Кафе и рестораны — чашка кофе с паром
            spec("cafe", "Кафе и рестораны", terracottaL, terracottaD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(4.8f, 9.5f); lineTo(15.8f, 9.5f); lineTo(15.8f, 15.2f)
                    curveTo(15.8f, 17.6f, 14f, 19.2f, 11.6f, 19.2f); lineTo(9f, 19.2f)
                    curveTo(6.6f, 19.2f, 4.8f, 17.6f, 4.8f, 15.2f); close()
                    moveTo(15.8f, 11f); lineTo(18.4f, 11f)
                    curveTo(19.6f, 11f, 20.2f, 11.8f, 20.2f, 13f)
                    curveTo(20.2f, 14.2f, 19.6f, 15f, 18.4f, 15f); lineTo(15.8f, 15f)
                }
            }, {
                path(stroke = ink, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round) {
                    moveTo(8.5f, 6.8f); lineTo(8.5f, 4.8f)
                    moveTo(12f, 6.8f); lineTo(12f, 4.4f)
                }
            }),

            // 19. Спорт — гантель
            spec("sport", "Спорт", emeraldL, emeraldD, {
                path(stroke = ink, strokeLineWidth = 1.95f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(7.5f, 12f); lineTo(16.5f, 12f)
                    moveTo(3.8f, 9.5f); lineTo(3.8f, 14.5f)
                    moveTo(20.2f, 9.5f); lineTo(20.2f, 14.5f)
                }
            }, {
                path(fill = ink) {
                    moveTo(5.5f, 7.5f); lineTo(8f, 7.5f); lineTo(8f, 16.5f); lineTo(5.5f, 16.5f); close()
                    moveTo(16f, 7.5f); lineTo(18.5f, 7.5f); lineTo(18.5f, 16.5f); lineTo(16f, 16.5f); close()
                }
            }),

            // 20. Уход и красота — флакон парфюма
            spec("beauty", "Уход и красота", burgundyL, burgundyD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(6.5f, 9.5f); lineTo(17.5f, 9.5f); lineTo(17.5f, 19.5f); lineTo(6.5f, 19.5f); close()
                    moveTo(9.5f, 9.5f); lineTo(9.5f, 6.8f); lineTo(14.5f, 6.8f); lineTo(14.5f, 9.5f)
                    moveTo(12f, 6.8f); lineTo(12f, 4.5f)
                }
            }, {
                path(fill = ink, fillAlpha = 0.25f) {
                    moveTo(8.5f, 12.2f); lineTo(15.5f, 12.2f); lineTo(15.5f, 17.5f); lineTo(8.5f, 17.5f); close()
                }
                path(stroke = ink, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round) {
                    moveTo(10.5f, 4.5f); lineTo(13.5f, 4.5f)
                }
            }),

            // 21. Подписки — циклическое кольцо обновления
            spec("subscriptions", "Подписки", cobaltL, cobaltD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(18.5f, 9.5f); curveTo(17.2f, 6.2f, 14f, 4.5f, 10.5f, 5.2f)
                    curveTo(6.8f, 6f, 4.8f, 9.5f, 5.5f, 13.2f)
                    moveTo(16.2f, 9.5f); lineTo(19f, 9.8f); lineTo(19.2f, 7f)
                }
            }, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(5.5f, 14.5f); curveTo(6.8f, 17.8f, 10f, 19.5f, 13.5f, 18.8f)
                    curveTo(17.2f, 18f, 19.2f, 14.5f, 18.5f, 10.8f)
                    moveTo(7.8f, 14.5f); lineTo(5f, 14.2f); lineTo(4.8f, 17f)
                }
            }),

            // 22. Путешествия — самолёт
            spec("travel", "Путешествия", cobaltL, cobaltD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(12f, 4f); lineTo(14f, 10f); lineTo(20f, 12.5f); lineTo(20f, 14.5f)
                    lineTo(13.8f, 13.5f); lineTo(13.8f, 17.8f); lineTo(16.2f, 19.4f); lineTo(16.2f, 20.5f)
                    lineTo(12f, 19.2f); lineTo(7.8f, 20.5f); lineTo(7.8f, 19.4f); lineTo(10.2f, 17.8f)
                    lineTo(10.2f, 13.5f); lineTo(4f, 14.5f); lineTo(4f, 12.5f); lineTo(10f, 10f); close()
                }
            }, {
                path(fill = ink, fillAlpha = 0.22f) {
                    moveTo(12f, 4f); lineTo(14f, 10f); lineTo(20f, 12.5f); lineTo(13.8f, 13.5f); lineTo(12f, 19.2f); close()
                }
            }),

            // 23. Техника — смартфон/гаджет
            spec("electronics", "Техника", slateL, slateD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(7f, 3.8f); lineTo(17f, 3.8f); lineTo(17f, 20.2f); lineTo(7f, 20.2f); close()
                    moveTo(10.5f, 17.5f); lineTo(13.5f, 17.5f)
                }
            }, {
                path(fill = ink, fillAlpha = 0.22f) {
                    moveTo(8.5f, 6f); lineTo(15.5f, 6f); lineTo(15.5f, 15.2f); lineTo(8.5f, 15.2f); close()
                }
            }),

            // 24. Налоги и документы — бланк с печатью
            spec("taxes", "Налоги и документы", burgundyL, burgundyD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(5.5f, 4f); lineTo(15.5f, 4f); lineTo(18.5f, 7f); lineTo(18.5f, 20f); lineTo(5.5f, 20f); close()
                    moveTo(8.5f, 9.2f); lineTo(15.5f, 9.2f)
                    moveTo(8.5f, 12.6f); lineTo(13f, 12.6f)
                }
            }, {
                path(fill = ink) {
                    moveTo(14.5f, 14.2f); lineTo(16.8f, 16.5f); lineTo(14.5f, 18.8f); lineTo(12.2f, 16.5f); close()
                }
            }),

            // 25. Прочее — минималистичная сетка 2×2
            spec("other", "Прочее", slateL, slateD, {
                path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(5f, 5f); lineTo(10.5f, 5f); lineTo(10.5f, 10.5f); lineTo(5f, 10.5f); close()
                    moveTo(13.5f, 13.5f); lineTo(19f, 13.5f); lineTo(19f, 19f); lineTo(13.5f, 19f); close()
                }
            }, {
                path(fill = ink, fillAlpha = 0.85f) {
                    moveTo(13.5f, 5f); lineTo(19f, 5f); lineTo(19f, 10.5f); lineTo(13.5f, 10.5f); close()
                    moveTo(5f, 13.5f); lineTo(10.5f, 13.5f); lineTo(10.5f, 19f); lineTo(5f, 19f); close()
                }
            })
        )
    }

    private val byKeyMap: Map<String, CategoryIconSpec> by lazy { all.associateBy { it.key } }

    private val autoRules: List<Pair<String, List<String>>> = listOf(
        "transfer" to listOf("перевод", "пополн"),
        "cafe" to listOf("кафе", "ресторан", "кофе", "доставк"),
        "food" to listOf("продукт", "еда", "супермарк"),
        "utilities" to listOf("коммун", "жкх", "свет", "водо", "вода", "электрич"),
        "home" to listOf("жил", "кварт", "аренд", "ипотек", "дом", "ремонт"),
        "credit" to listOf("кредит", "займ", "долг"),
        "installment" to listOf("сплит", "рассрочк", "долями", "подели"),
        "travel" to listOf("путеш", "отпуск", "авиа", "билет", "отел", "гостиниц"),
        "car" to listOf("трансп", "авто", "бенз", "такси", "метро", "проезд", "парков"),
        "fun" to listOf("развлеч", "кино", "игр", "хобби", "отдых", "досуг"),
        "sport" to listOf("спорт", "фитнес", "тренир", "зал"),
        "health" to listOf("здоров", "аптек", "врач", "медиц", "стомат"),
        "beauty" to listOf("стрижк", "маникюр", "красот", "парикм", "космет", "уход"),
        "cloth" to listOf("одежд", "обув"),
        "electronics" to listOf("техник", "гаджет", "электрон", "смартфон", "ноутбук"),
        "taxes" to listOf("налог", "штраф", "пошлин", "страхов", "документ"),
        "subscriptions" to listOf("подпис"),
        "net" to listOf("связ", "интерн", "телеф"),
        "marketplace" to listOf("маркетплейс", "ozon", "озон", "wildberries", "wb", "вайлдберриз", "яндекс маркет"),
        "kids" to listOf("дет", "ребён", "ребен", "сад", "школ"),
        "pets" to listOf("питом", "кот", "собак", "живот", "вет"),
        "edu" to listOf("образ", "курс", "учёб", "учеб", "книг"),
        "gift" to listOf("подар", "праздн", "цвет"),
        "salary" to listOf("зарпл", "доход", "прем", "аванс", "подработ", "кэшбэк", "процент")
    )

    fun byKey(key: String): CategoryIconSpec = byKeyMap[key] ?: all.last()

    fun autoKey(name: String): String {
        val n = name.lowercase()
        for ((key, keywords) in autoRules) {
            if (keywords.any { it in n }) return key
        }
        return "other"
    }

    fun resolve(categoryName: String, overrides: Map<String, String>): CategoryIconSpec {
        val key = overrides[categoryName]?.takeIf { it.isNotBlank() } ?: autoKey(categoryName)
        return byKey(key)
    }
}

@Composable
fun CategoryBadge(
    categoryName: String,
    overrides: Map<String, String> = emptyMap(),
    size: Dp = 40.dp
) {
    val spec = CategoryIcons.resolve(categoryName, overrides)
    val dark = LocalAdaptiveDark.current
    val bg = if (dark) spec.darkBg else spec.lightBg
    val border = if (dark) Color(0xFF34322C) else Color(0xFFE0DDD5)
    val inkTint = if (dark) Color(0xFFEAE7DF) else Color(0xFF1A1A18)
    val accentTint = if (dark) spec.darkFg else spec.lightFg

    Surface(
        modifier = Modifier.size(size),
        shape = RoundedCornerShape(size * 0.30f),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = spec.accentIcon,
                contentDescription = null,
                tint = accentTint,
                modifier = Modifier.size(size * 0.56f)
            )
            Icon(
                imageVector = spec.icon,
                contentDescription = null,
                tint = inkTint,
                modifier = Modifier.size(size * 0.56f)
            )
        }
    }
}
