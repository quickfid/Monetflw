package ru.familybudget.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Единый авторский набор векторных иконок приложения в стиле «Фарфоровое Оригами со световым ребром»
 * (Luminous Matte Porcelain-Origami): гранёная геометрия, две сложенные плоскости разной плотности
 * и тончайшее жемчужное ребро сгиба.
 */
object AppIcons {
    private val stroke = SolidColor(Color.Black)
    private val facetLight = SolidColor(Color.Black)
    private val facetDeep = SolidColor(Color.Black)

    private fun origami(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(block).build()

    // ─── Нижняя навигация ─────────────────────────────────────────────────────

    /** Главная: гранёный дом-оригами со световым ребром крыши. */
    val Home: ImageVector by lazy {
        origami("OrigamiHome") {
            path(fill = facetLight, fillAlpha = 0.22f) {
                moveTo(12f, 3f); lineTo(3.5f, 10.5f); lineTo(5.5f, 10.5f); lineTo(5.5f, 20f)
                lineTo(12f, 20f); close()
            }
            path(fill = facetDeep, fillAlpha = 0.12f) {
                moveTo(12f, 3f); lineTo(20.5f, 10.5f); lineTo(18.5f, 10.5f); lineTo(18.5f, 20f)
                lineTo(12f, 20f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.5f, 10.5f); lineTo(12f, 3f); lineTo(20.5f, 10.5f)
                moveTo(5.5f, 9.2f); lineTo(5.5f, 19.5f); lineTo(18.5f, 19.5f); lineTo(18.5f, 9.2f)
            }
            // Световое ребро сгиба
            path(stroke = stroke, strokeAlpha = 0.55f, strokeLineWidth = 1.15f, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 3.6f); lineTo(12f, 19.2f)
            }
        }
    }

    /** План: гранёный календарь-оригами с двумя плоскостями. */
    val Plan: ImageVector by lazy {
        origami("OrigamiPlan") {
            path(fill = facetLight, fillAlpha = 0.24f) {
                moveTo(4f, 5.5f); lineTo(20f, 5.5f); lineTo(20f, 10f); lineTo(4f, 10f); close()
            }
            path(fill = facetDeep, fillAlpha = 0.12f) {
                moveTo(4f, 10f); lineTo(14f, 10f); lineTo(4f, 20f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 5.5f); lineTo(20f, 5.5f); lineTo(20f, 19.5f); lineTo(4f, 19.5f); close()
                moveTo(4f, 10f); lineTo(20f, 10f)
                moveTo(8f, 3.2f); lineTo(8f, 6.2f)
                moveTo(16f, 3.2f); lineTo(16f, 6.2f)
            }
            // Диагональное ребро + отметка
            path(stroke = stroke, strokeAlpha = 0.55f, strokeLineWidth = 1.15f, strokeLineCap = StrokeCap.Round) {
                moveTo(14.5f, 10f); lineTo(4.5f, 19.2f)
            }
            path(stroke = stroke, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(11f, 15f); lineTo(13.2f, 17f); lineTo(17f, 12.8f)
            }
        }
    }

    /** Траты: гранёный чек-оригами со сгибом. */
    val Expenses: ImageVector by lazy {
        origami("OrigamiExpenses") {
            path(fill = facetLight, fillAlpha = 0.22f) {
                moveTo(5f, 3.5f); lineTo(15f, 3.5f); lineTo(19f, 7.5f); lineTo(19f, 20.5f)
                lineTo(15.5f, 18.5f); lineTo(12f, 20.5f); lineTo(8.5f, 18.5f); lineTo(5f, 20.5f); close()
            }
            path(fill = facetDeep, fillAlpha = 0.16f) {
                moveTo(15f, 3.5f); lineTo(19f, 7.5f); lineTo(15f, 7.5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 3.5f); lineTo(15f, 3.5f); lineTo(19f, 7.5f); lineTo(19f, 20.5f)
                lineTo(15.5f, 18.5f); lineTo(12f, 20.5f); lineTo(8.5f, 18.5f); lineTo(5f, 20.5f); close()
                moveTo(15f, 3.5f); lineTo(15f, 7.5f); lineTo(19f, 7.5f)
                moveTo(8.5f, 11.5f); lineTo(15.5f, 11.5f)
                moveTo(8.5f, 15f); lineTo(13.5f, 15f)
            }
        }
    }

    /** Накопления: гранёный кристалл-бриллиант оригами. */
    val Savings: ImageVector by lazy {
        origami("OrigamiSavings") {
            path(fill = facetLight, fillAlpha = 0.24f) {
                moveTo(7f, 4.5f); lineTo(17f, 4.5f); lineTo(21f, 9.5f); lineTo(12f, 20.5f); lineTo(3f, 9.5f); close()
            }
            path(fill = facetDeep, fillAlpha = 0.14f) {
                moveTo(12f, 4.5f); lineTo(17f, 4.5f); lineTo(21f, 9.5f); lineTo(12f, 20.5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(7f, 4.5f); lineTo(17f, 4.5f); lineTo(21f, 9.5f); lineTo(12f, 20.5f); lineTo(3f, 9.5f); close()
                moveTo(3f, 9.5f); lineTo(21f, 9.5f)
            }
            path(stroke = stroke, strokeAlpha = 0.55f, strokeLineWidth = 1.15f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9.5f, 9.5f); lineTo(12f, 4.5f); lineTo(14.5f, 9.5f); lineTo(12f, 20.5f); close()
            }
        }
    }

    /** Ещё: 4 гранёных ромба-оригами. */
    val More: ImageVector by lazy {
        origami("OrigamiMore") {
            path(fill = facetLight, fillAlpha = 0.24f) {
                moveTo(7.5f, 3.5f); lineTo(11f, 7f); lineTo(7.5f, 10.5f); lineTo(4f, 7f); close()
                moveTo(16.5f, 13.5f); lineTo(20f, 17f); lineTo(16.5f, 20.5f); lineTo(13f, 17f); close()
            }
            path(fill = facetDeep, fillAlpha = 0.14f) {
                moveTo(16.5f, 3.5f); lineTo(20f, 7f); lineTo(16.5f, 10.5f); lineTo(13f, 7f); close()
                moveTo(7.5f, 13.5f); lineTo(11f, 17f); lineTo(7.5f, 20.5f); lineTo(4f, 17f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.75f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(7.5f, 3.5f); lineTo(11f, 7f); lineTo(7.5f, 10.5f); lineTo(4f, 7f); close()
                moveTo(16.5f, 3.5f); lineTo(20f, 7f); lineTo(16.5f, 10.5f); lineTo(13f, 7f); close()
                moveTo(7.5f, 13.5f); lineTo(11f, 17f); lineTo(7.5f, 20.5f); lineTo(4f, 17f); close()
                moveTo(16.5f, 13.5f); lineTo(20f, 17f); lineTo(16.5f, 20.5f); lineTo(13f, 17f); close()
            }
        }
    }

    // ─── Действия, навигация, галочки, обязательные платежи ──────────────────

    val Add: ImageVector by lazy {
        origami("OrigamiAdd") {
            path(fill = facetLight, fillAlpha = 0.18f) {
                moveTo(12f, 3.5f); lineTo(20.5f, 12f); lineTo(12f, 20.5f); lineTo(3.5f, 12f); close()
            }
            path(stroke = stroke, strokeLineWidth = 2.0f, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 6.5f); lineTo(12f, 17.5f)
                moveTo(6.5f, 12f); lineTo(17.5f, 12f)
            }
        }
    }

    val Close: ImageVector by lazy {
        origami("OrigamiClose") {
            path(stroke = stroke, strokeLineWidth = 2.0f, strokeLineCap = StrokeCap.Round) {
                moveTo(6.5f, 6.5f); lineTo(17.5f, 17.5f)
                moveTo(17.5f, 6.5f); lineTo(6.5f, 17.5f)
            }
        }
    }

    val Back: ImageVector by lazy {
        origami("OrigamiBack") {
            path(fill = facetLight, fillAlpha = 0.18f) {
                moveTo(11.5f, 5.5f); lineTo(5f, 12f); lineTo(11.5f, 18.5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.95f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(11.5f, 5.5f); lineTo(5f, 12f); lineTo(11.5f, 18.5f)
                moveTo(5.5f, 12f); lineTo(19.5f, 12f)
            }
        }
    }

    val ChevronLeft: ImageVector by lazy {
        origami("OrigamiChevronLeft") {
            path(fill = facetLight, fillAlpha = 0.16f) {
                moveTo(14.5f, 6f); lineTo(8.5f, 12f); lineTo(14.5f, 18f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.95f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(14.5f, 6f); lineTo(8.5f, 12f); lineTo(14.5f, 18f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        origami("OrigamiChevronRight") {
            path(fill = facetLight, fillAlpha = 0.16f) {
                moveTo(9.5f, 6f); lineTo(15.5f, 12f); lineTo(9.5f, 18f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.95f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9.5f, 6f); lineTo(15.5f, 12f); lineTo(9.5f, 18f)
            }
        }
    }

    val ArrowDropDown: ImageVector by lazy {
        origami("OrigamiDropDown") {
            path(fill = facetLight, fillAlpha = 0.24f) {
                moveTo(6.5f, 9f); lineTo(17.5f, 9f); lineTo(12f, 15.5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6.5f, 9f); lineTo(12f, 15.5f); lineTo(17.5f, 9f)
            }
        }
    }

    val Calendar: ImageVector by lazy { Plan }

    /** Галочка выполнения в гранёном шестиугольнике-оригами. */
    val CheckBadge: ImageVector by lazy {
        origami("OrigamiCheckBadge") {
            path(fill = facetLight, fillAlpha = 0.24f) {
                moveTo(12f, 2.5f); lineTo(20f, 7.2f); lineTo(20f, 16.8f); lineTo(12f, 21.5f)
                lineTo(4f, 16.8f); lineTo(4f, 7.2f); close()
            }
            path(fill = facetDeep, fillAlpha = 0.12f) {
                moveTo(12f, 2.5f); lineTo(20f, 7.2f); lineTo(20f, 16.8f); lineTo(12f, 21.5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 2.5f); lineTo(20f, 7.2f); lineTo(20f, 16.8f); lineTo(12f, 21.5f)
                lineTo(4f, 16.8f); lineTo(4f, 7.2f); close()
                moveTo(8.2f, 12.2f); lineTo(11f, 15f); lineTo(16.2f, 9.5f)
            }
        }
    }

    /** Обязательный платёж: гранёный щит-календарь. */
    val Mandatory: ImageVector by lazy {
        origami("OrigamiMandatory") {
            path(fill = facetLight, fillAlpha = 0.24f) {
                moveTo(12f, 3f); lineTo(19.5f, 6f); lineTo(18.5f, 14f); lineTo(12f, 21f)
                lineTo(5.5f, 14f); lineTo(4.5f, 6f); close()
            }
            path(fill = facetDeep, fillAlpha = 0.12f) {
                moveTo(12f, 3f); lineTo(19.5f, 6f); lineTo(18.5f, 14f); lineTo(12f, 21f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f); lineTo(19.5f, 6f); lineTo(18.5f, 14f); lineTo(12f, 21f)
                lineTo(5.5f, 14f); lineTo(4.5f, 6f); close()
            }
            path(stroke = stroke, strokeAlpha = 0.55f, strokeLineWidth = 1.15f, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 3.6f); lineTo(12f, 20.2f)
            }
        }
    }

    // ─── Расширенный набор иконок (замена всех эмодзи в интерфейсе) ──────────

    val Eye: ImageVector by lazy {
        origami("OrigamiEye") {
            path(fill = facetLight, fillAlpha = 0.20f) {
                moveTo(2.5f, 12f); lineTo(7.5f, 6.5f); lineTo(16.5f, 6.5f); lineTo(21.5f, 12f)
                lineTo(16.5f, 17.5f); lineTo(7.5f, 17.5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(2.5f, 12f); lineTo(7.5f, 6.5f); lineTo(16.5f, 6.5f); lineTo(21.5f, 12f)
                lineTo(16.5f, 17.5f); lineTo(7.5f, 17.5f); close()
                moveTo(12f, 9f); lineTo(15f, 12f); lineTo(12f, 15f); lineTo(9f, 12f); close()
            }
        }
    }

    val EyeOff: ImageVector by lazy {
        origami("OrigamiEyeOff") {
            path(fill = facetLight, fillAlpha = 0.16f) {
                moveTo(2.5f, 12f); lineTo(7.5f, 6.5f); lineTo(16.5f, 6.5f); lineTo(21.5f, 12f)
                lineTo(16.5f, 17.5f); lineTo(7.5f, 17.5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(2.5f, 12f); lineTo(7.5f, 6.5f); lineTo(16.5f, 6.5f); lineTo(21.5f, 12f)
                lineTo(16.5f, 17.5f); lineTo(7.5f, 17.5f); close()
                moveTo(4f, 4f); lineTo(20f, 20f)
            }
        }
    }

    val Cloud: ImageVector by lazy {
        origami("OrigamiCloud") {
            path(fill = facetLight, fillAlpha = 0.22f) {
                moveTo(6.5f, 18f); lineTo(18f, 18f); lineTo(20.5f, 14.5f); lineTo(18.5f, 11f)
                lineTo(15.5f, 11f); lineTo(13.5f, 6.5f); lineTo(8.5f, 7.5f); lineTo(6.5f, 11.5f)
                lineTo(3.5f, 14f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6.5f, 18f); lineTo(18f, 18f); lineTo(20.5f, 14.5f); lineTo(18.5f, 11f)
                lineTo(15.5f, 11f); lineTo(13.5f, 6.5f); lineTo(8.5f, 7.5f); lineTo(6.5f, 11.5f)
                lineTo(3.5f, 14f); close()
            }
        }
    }

    val Sync: ImageVector by lazy {
        origami("OrigamiSync") {
            path(stroke = stroke, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5.5f, 11.5f); lineTo(7f, 6.5f); lineTo(13f, 5f); lineTo(18f, 8.5f)
                moveTo(15.5f, 5.5f); lineTo(18.5f, 8.5f); lineTo(14.5f, 9.5f)
                moveTo(18.5f, 12.5f); lineTo(17f, 17.5f); lineTo(11f, 19f); lineTo(6f, 15.5f)
                moveTo(8.5f, 18.5f); lineTo(5.5f, 15.5f); lineTo(9.5f, 14.5f)
            }
        }
    }

    val Edit: ImageVector by lazy {
        origami("OrigamiEdit") {
            path(fill = facetLight, fillAlpha = 0.22f) {
                moveTo(4.5f, 19.5f); lineTo(6f, 14.5f); lineTo(15.5f, 5f); lineTo(19f, 8.5f); lineTo(9.5f, 18f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4.5f, 19.5f); lineTo(6f, 14.5f); lineTo(15.5f, 5f); lineTo(19f, 8.5f); lineTo(9.5f, 18f); close()
                moveTo(13.2f, 7.3f); lineTo(16.7f, 10.8f)
            }
        }
    }

    val Bank: ImageVector by lazy {
        origami("OrigamiBank") {
            path(fill = facetLight, fillAlpha = 0.24f) {
                moveTo(3f, 9f); lineTo(12f, 3.5f); lineTo(21f, 9f); close()
            }
            path(fill = facetDeep, fillAlpha = 0.14f) {
                moveTo(4f, 18f); lineTo(20f, 18f); lineTo(21f, 20.5f); lineTo(3f, 20.5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3f, 9f); lineTo(12f, 3.5f); lineTo(21f, 9f); close()
                moveTo(6f, 9f); lineTo(6f, 18f)
                moveTo(10f, 9f); lineTo(10f, 18f)
                moveTo(14f, 9f); lineTo(14f, 18f)
                moveTo(18f, 9f); lineTo(18f, 18f)
                moveTo(3.5f, 18f); lineTo(20.5f, 18f)
                moveTo(2.5f, 20.5f); lineTo(21.5f, 20.5f)
            }
        }
    }

    val Card: ImageVector by lazy {
        origami("OrigamiCard") {
            path(fill = facetLight, fillAlpha = 0.22f) {
                moveTo(3f, 6f); lineTo(21f, 6f); lineTo(21f, 18f); lineTo(3f, 18f); close()
            }
            path(fill = facetDeep, fillAlpha = 0.16f) {
                moveTo(3f, 9.5f); lineTo(21f, 9.5f); lineTo(21f, 12f); lineTo(3f, 12f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3f, 6f); lineTo(21f, 6f); lineTo(21f, 18f); lineTo(3f, 18f); close()
                moveTo(3f, 10f); lineTo(21f, 10f)
                moveTo(6.5f, 14.5f); lineTo(10.5f, 14.5f)
            }
        }
    }

    val Wallet: ImageVector by lazy {
        origami("OrigamiWallet") {
            path(fill = facetLight, fillAlpha = 0.22f) {
                moveTo(3.5f, 6.5f); lineTo(19f, 6.5f); lineTo(20.5f, 8f); lineTo(20.5f, 18f)
                lineTo(19f, 19.5f); lineTo(3.5f, 19.5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.5f, 6.5f); lineTo(18.5f, 6.5f); lineTo(20.5f, 8.5f); lineTo(20.5f, 17.5f)
                lineTo(18.5f, 19.5f); lineTo(3.5f, 19.5f); close()
                moveTo(15f, 11f); lineTo(20.5f, 11f); lineTo(20.5f, 15f); lineTo(15f, 15f); close()
                moveTo(5.5f, 6.5f); lineTo(16f, 4f); lineTo(17.5f, 6.5f)
            }
        }
    }

    val Shield: ImageVector by lazy { Mandatory }

    val Gift: ImageVector by lazy {
        origami("OrigamiGift") {
            path(fill = facetLight, fillAlpha = 0.22f) {
                moveTo(4f, 9f); lineTo(20f, 9f); lineTo(20f, 12.5f); lineTo(4f, 12.5f); close()
            }
            path(fill = facetDeep, fillAlpha = 0.14f) {
                moveTo(5.5f, 12.5f); lineTo(18.5f, 12.5f); lineTo(18.5f, 20f); lineTo(5.5f, 20f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 9f); lineTo(20f, 9f); lineTo(20f, 12.5f); lineTo(4f, 12.5f); close()
                moveTo(5.5f, 12.5f); lineTo(5.5f, 20f); lineTo(18.5f, 20f); lineTo(18.5f, 12.5f)
                moveTo(12f, 9f); lineTo(12f, 20f)
                moveTo(12f, 9f); lineTo(9f, 5f); lineTo(6.5f, 6.5f); lineTo(8.5f, 9f)
                moveTo(12f, 9f); lineTo(15f, 5f); lineTo(17.5f, 6.5f); lineTo(15.5f, 9f)
            }
        }
    }

    val Bulb: ImageVector by lazy {
        origami("OrigamiBulb") {
            path(fill = facetLight, fillAlpha = 0.24f) {
                moveTo(12f, 3f); lineTo(17.5f, 7f); lineTo(16.5f, 13f); lineTo(14.5f, 15.5f)
                lineTo(9.5f, 15.5f); lineTo(7.5f, 13f); lineTo(6.5f, 7f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f); lineTo(17.5f, 7f); lineTo(16.5f, 13f); lineTo(14.5f, 15.5f)
                lineTo(9.5f, 15.5f); lineTo(7.5f, 13f); lineTo(6.5f, 7f); close()
                moveTo(9.5f, 18.2f); lineTo(14.5f, 18.2f)
                moveTo(10.5f, 20.8f); lineTo(13.5f, 20.8f)
            }
        }
    }

    val Flame: ImageVector by lazy {
        origami("OrigamiFlame") {
            path(fill = facetLight, fillAlpha = 0.24f) {
                moveTo(12f, 3f); lineTo(17.5f, 10.5f); lineTo(16.5f, 17.5f); lineTo(12f, 21f)
                lineTo(7.5f, 17.5f); lineTo(6.5f, 11.5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f); lineTo(17.5f, 10.5f); lineTo(16.5f, 17.5f); lineTo(12f, 21f)
                lineTo(7.5f, 17.5f); lineTo(6.5f, 11.5f); close()
                moveTo(12f, 11f); lineTo(14.2f, 15f); lineTo(12f, 17.8f); lineTo(9.8f, 15f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        origami("OrigamiSearch") {
            path(fill = facetLight, fillAlpha = 0.18f) {
                moveTo(10.5f, 4f); lineTo(16f, 6.5f); lineTo(17f, 12.5f); lineTo(12.5f, 16.5f)
                lineTo(6.5f, 15.5f); lineTo(4.5f, 10f); lineTo(7f, 5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(10.5f, 4f); lineTo(16f, 6.5f); lineTo(17f, 12.5f); lineTo(12.5f, 16.5f)
                lineTo(6.5f, 15.5f); lineTo(4.5f, 10f); lineTo(7f, 5f); close()
                moveTo(15.5f, 15.5f); lineTo(20.5f, 20.5f)
            }
        }
    }

    val Warning: ImageVector by lazy {
        origami("OrigamiWarning") {
            path(fill = facetLight, fillAlpha = 0.24f) {
                moveTo(12f, 3.5f); lineTo(21f, 19.5f); lineTo(3f, 19.5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3.5f); lineTo(21f, 19.5f); lineTo(3f, 19.5f); close()
                moveTo(12f, 9.5f); lineTo(12f, 14f)
                moveTo(12f, 16.8f); lineTo(12f, 17.2f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        origami("OrigamiTrash") {
            path(fill = facetLight, fillAlpha = 0.20f) {
                moveTo(6f, 7f); lineTo(18f, 7f); lineTo(17f, 20f); lineTo(7f, 20f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4.5f, 7f); lineTo(19.5f, 7f)
                moveTo(9f, 7f); lineTo(9.8f, 4.2f); lineTo(14.2f, 4.2f); lineTo(15f, 7f)
                moveTo(6.5f, 7f); lineTo(7.5f, 20f); lineTo(16.5f, 20f); lineTo(17.5f, 7f)
                moveTo(10.2f, 10.5f); lineTo(10.5f, 16.5f)
                moveTo(13.8f, 10.5f); lineTo(13.5f, 16.5f)
            }
        }
    }

    val Repeat: ImageVector by lazy { Sync }

    val Pin: ImageVector by lazy {
        origami("OrigamiPin") {
            path(fill = facetLight, fillAlpha = 0.24f) {
                moveTo(8f, 4f); lineTo(16f, 4f); lineTo(14.5f, 10f); lineTo(17.5f, 13.5f)
                lineTo(6.5f, 13.5f); lineTo(9.5f, 10f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(8f, 4f); lineTo(16f, 4f); lineTo(14.5f, 10f); lineTo(17.5f, 13.5f)
                lineTo(6.5f, 13.5f); lineTo(9.5f, 10f); close()
                moveTo(12f, 13.5f); lineTo(12f, 20.5f)
            }
        }
    }

    val ChartUp: ImageVector by lazy {
        origami("OrigamiChartUp") {
            path(fill = facetLight, fillAlpha = 0.18f) {
                moveTo(3.5f, 17f); lineTo(9f, 11.5f); lineTo(13f, 14.5f); lineTo(20f, 6.5f)
                lineTo(20f, 19.5f); lineTo(3.5f, 19.5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.5f, 17f); lineTo(9f, 11.5f); lineTo(13f, 14.5f); lineTo(20f, 6.5f)
                moveTo(15.5f, 6.5f); lineTo(20f, 6.5f); lineTo(20f, 11f)
            }
        }
    }

    val ChartBar: ImageVector by lazy {
        origami("OrigamiChartBar") {
            path(fill = facetLight, fillAlpha = 0.24f) {
                moveTo(4.5f, 13f); lineTo(8.5f, 13f); lineTo(8.5f, 20f); lineTo(4.5f, 20f); close()
                moveTo(10f, 8.5f); lineTo(14f, 8.5f); lineTo(14f, 20f); lineTo(10f, 20f); close()
                moveTo(15.5f, 4.5f); lineTo(19.5f, 4.5f); lineTo(19.5f, 20f); lineTo(15.5f, 20f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4.5f, 13f); lineTo(8.5f, 13f); lineTo(8.5f, 20f); lineTo(4.5f, 20f); close()
                moveTo(10f, 8.5f); lineTo(14f, 8.5f); lineTo(14f, 20f); lineTo(10f, 20f); close()
                moveTo(15.5f, 4.5f); lineTo(19.5f, 4.5f); lineTo(19.5f, 20f); lineTo(15.5f, 20f); close()
            }
        }
    }

    val Target: ImageVector by lazy {
        origami("OrigamiTarget") {
            path(fill = facetLight, fillAlpha = 0.20f) {
                moveTo(12f, 3f); lineTo(20f, 8f); lineTo(20f, 16f); lineTo(12f, 21f)
                lineTo(4f, 16f); lineTo(4f, 8f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f); lineTo(20f, 8f); lineTo(20f, 16f); lineTo(12f, 21f)
                lineTo(4f, 16f); lineTo(4f, 8f); close()
                moveTo(12f, 7.5f); lineTo(16f, 10f); lineTo(16f, 14f); lineTo(12f, 16.5f)
                lineTo(8f, 14f); lineTo(8f, 10f); close()
                moveTo(12f, 11.2f); lineTo(12.8f, 12f); lineTo(12f, 12.8f); lineTo(11.2f, 12f); close()
            }
        }
    }

    val Sparkle: ImageVector by lazy {
        origami("OrigamiSparkle") {
            path(fill = facetLight, fillAlpha = 0.26f) {
                moveTo(12f, 3f); lineTo(14.5f, 9.5f); lineTo(21f, 12f); lineTo(14.5f, 14.5f)
                lineTo(12f, 21f); lineTo(9.5f, 14.5f); lineTo(3f, 12f); lineTo(9.5f, 9.5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f); lineTo(14.5f, 9.5f); lineTo(21f, 12f); lineTo(14.5f, 14.5f)
                lineTo(12f, 21f); lineTo(9.5f, 14.5f); lineTo(3f, 12f); lineTo(9.5f, 9.5f); close()
            }
        }
    }

    val Trophy: ImageVector by lazy {
        origami("OrigamiTrophy") {
            path(fill = facetLight, fillAlpha = 0.24f) {
                moveTo(6.5f, 4f); lineTo(17.5f, 4f); lineTo(16f, 12.5f); lineTo(12f, 15f); lineTo(8f, 12.5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6.5f, 4f); lineTo(17.5f, 4f); lineTo(16f, 12.5f); lineTo(12f, 15f); lineTo(8f, 12.5f); close()
                moveTo(6.5f, 6f); lineTo(3.5f, 6.5f); lineTo(4.5f, 10.5f); lineTo(7.5f, 11f)
                moveTo(17.5f, 6f); lineTo(20.5f, 6.5f); lineTo(19.5f, 10.5f); lineTo(16.5f, 11f)
                moveTo(12f, 15f); lineTo(12f, 19.5f)
                moveTo(8f, 19.5f); lineTo(16f, 19.5f)
            }
        }
    }

    val Share: ImageVector by lazy {
        origami("OrigamiShare") {
            path(fill = facetLight, fillAlpha = 0.20f) {
                moveTo(8f, 8f); lineTo(12f, 3.5f); lineTo(16f, 8f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 14.5f); lineTo(12f, 4f)
                moveTo(8f, 8f); lineTo(12f, 3.5f); lineTo(16f, 8f)
                moveTo(5f, 13.5f); lineTo(5f, 19.5f); lineTo(19f, 19.5f); lineTo(19f, 13.5f)
            }
        }
    }

    val Bell: ImageVector by lazy {
        origami("OrigamiBell") {
            path(fill = facetLight, fillAlpha = 0.22f) {
                moveTo(12f, 4f); lineTo(17.5f, 8.5f); lineTo(18.5f, 16.5f); lineTo(5.5f, 16.5f); lineTo(6.5f, 8.5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 4f); lineTo(17.5f, 8.5f); lineTo(18.5f, 16.5f); lineTo(5.5f, 16.5f); lineTo(6.5f, 8.5f); close()
                moveTo(4f, 16.5f); lineTo(20f, 16.5f)
                moveTo(10f, 19.5f); lineTo(14f, 19.5f)
            }
        }
    }

    val Sun: ImageVector by lazy {
        origami("OrigamiSun") {
            path(fill = facetLight, fillAlpha = 0.24f) {
                moveTo(12f, 7.5f); lineTo(16.5f, 12f); lineTo(12f, 16.5f); lineTo(7.5f, 12f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 7.5f); lineTo(16.5f, 12f); lineTo(12f, 16.5f); lineTo(7.5f, 12f); close()
                moveTo(12f, 3f); lineTo(12f, 5f)
                moveTo(12f, 19f); lineTo(12f, 21f)
                moveTo(3f, 12f); lineTo(5f, 12f)
                moveTo(19f, 12f); lineTo(21f, 12f)
                moveTo(5.6f, 5.6f); lineTo(7.2f, 7.2f)
                moveTo(16.8f, 16.8f); lineTo(18.4f, 18.4f)
                moveTo(18.4f, 5.6f); lineTo(16.8f, 7.2f)
                moveTo(7.2f, 16.8f); lineTo(5.6f, 18.4f)
            }
        }
    }

    val Moon: ImageVector by lazy {
        origami("OrigamiMoon") {
            path(fill = facetLight, fillAlpha = 0.24f) {
                moveTo(15.5f, 4f); lineTo(12.5f, 9f); lineTo(13.5f, 14.5f); lineTo(19f, 16.5f)
                lineTo(13.5f, 20f); lineTo(7f, 17.5f); lineTo(5.5f, 11f); lineTo(9f, 5.5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(15.5f, 4f); lineTo(12.5f, 9f); lineTo(13.5f, 14.5f); lineTo(19f, 16.5f)
                lineTo(13.5f, 20f); lineTo(7f, 17.5f); lineTo(5.5f, 11f); lineTo(9f, 5.5f); close()
            }
        }
    }

    val Lock: ImageVector by lazy {
        origami("OrigamiLock") {
            path(fill = facetLight, fillAlpha = 0.22f) {
                moveTo(5.5f, 10.5f); lineTo(18.5f, 10.5f); lineTo(18.5f, 20f); lineTo(5.5f, 20f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5.5f, 10.5f); lineTo(18.5f, 10.5f); lineTo(18.5f, 20f); lineTo(5.5f, 20f); close()
                moveTo(8.5f, 10.5f); lineTo(8.5f, 6.5f); lineTo(12f, 4f); lineTo(15.5f, 6.5f); lineTo(15.5f, 10.5f)
                moveTo(12f, 14f); lineTo(12f, 16.5f)
            }
        }
    }

    val Bolt: ImageVector by lazy {
        origami("OrigamiBolt") {
            path(fill = facetLight, fillAlpha = 0.26f) {
                moveTo(13.5f, 3f); lineTo(5.5f, 13f); lineTo(11.5f, 13f); lineTo(10.5f, 21f)
                lineTo(18.5f, 11f); lineTo(12.5f, 11f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(13.5f, 3f); lineTo(5.5f, 13f); lineTo(11.5f, 13f); lineTo(10.5f, 21f)
                lineTo(18.5f, 11f); lineTo(12.5f, 11f); close()
            }
        }
    }

    val Star: ImageVector by lazy {
        origami("OrigamiStar") {
            path(fill = facetLight, fillAlpha = 0.24f) {
                moveTo(12f, 3f); lineTo(14.8f, 8.8f); lineTo(21f, 9.6f); lineTo(16.4f, 14f)
                lineTo(17.6f, 20.2f); lineTo(12f, 17.2f); lineTo(6.4f, 20.2f); lineTo(7.6f, 14f)
                lineTo(3f, 9.6f); lineTo(9.2f, 8.8f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f); lineTo(14.8f, 8.8f); lineTo(21f, 9.6f); lineTo(16.4f, 14f)
                lineTo(17.6f, 20.2f); lineTo(12f, 17.2f); lineTo(6.4f, 20.2f); lineTo(7.6f, 14f)
                lineTo(3f, 9.6f); lineTo(9.2f, 8.8f); close()
            }
        }
    }

    val Leaf: ImageVector by lazy {
        origami("OrigamiLeaf") {
            path(fill = facetLight, fillAlpha = 0.24f) {
                moveTo(5.5f, 18.5f); lineTo(6.5f, 9.5f); lineTo(13.5f, 4.5f); lineTo(19.5f, 4.5f)
                lineTo(18.5f, 12.5f); lineTo(13f, 17.5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5.5f, 18.5f); lineTo(6.5f, 9.5f); lineTo(13.5f, 4.5f); lineTo(19.5f, 4.5f)
                lineTo(18.5f, 12.5f); lineTo(13f, 17.5f); close()
                moveTo(4.5f, 19.5f); lineTo(14.5f, 9.5f)
            }
        }
    }

    val Save: ImageVector by lazy {
        origami("OrigamiSave") {
            path(fill = facetLight, fillAlpha = 0.22f) {
                moveTo(4.5f, 4.5f); lineTo(16.5f, 4.5f); lineTo(19.5f, 7.5f); lineTo(19.5f, 19.5f)
                lineTo(4.5f, 19.5f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4.5f, 4.5f); lineTo(16.5f, 4.5f); lineTo(19.5f, 7.5f); lineTo(19.5f, 19.5f)
                lineTo(4.5f, 19.5f); close()
                moveTo(8f, 4.5f); lineTo(8f, 9.5f); lineTo(15f, 9.5f); lineTo(15f, 4.5f)
                moveTo(8f, 19.5f); lineTo(8f, 14f); lineTo(16f, 14f); lineTo(16f, 19.5f)
            }
        }
    }

    val Balance: ImageVector by lazy {
        origami("OrigamiBalance") {
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 4f); lineTo(12f, 19.5f)
                moveTo(7.5f, 19.5f); lineTo(16.5f, 19.5f)
                moveTo(4.5f, 7.5f); lineTo(19.5f, 7.5f)
                moveTo(6f, 7.5f); lineTo(3.5f, 13.5f); lineTo(8.5f, 13.5f); close()
                moveTo(18f, 7.5f); lineTo(15.5f, 13.5f); lineTo(20.5f, 13.5f); close()
            }
        }
    }

    val Copy: ImageVector by lazy {
        origami("OrigamiCopy") {
            path(fill = facetLight, fillAlpha = 0.20f) {
                moveTo(8.5f, 8.5f); lineTo(19.5f, 8.5f); lineTo(19.5f, 20f); lineTo(8.5f, 20f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(8.5f, 8.5f); lineTo(19.5f, 8.5f); lineTo(19.5f, 20f); lineTo(8.5f, 20f); close()
                moveTo(15.5f, 8.5f); lineTo(15.5f, 4.5f); lineTo(4.5f, 4.5f); lineTo(4.5f, 15.5f); lineTo(8.5f, 15.5f)
            }
        }
    }
}
