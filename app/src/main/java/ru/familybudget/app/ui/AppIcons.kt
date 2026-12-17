package ru.familybudget.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Единый авторский набор из 47 уникальных векторных UI-иконок приложения
 * в стиле «Thermal Atelier 2026» (швейцарская печатная графика):
 * оптически выверенный контур 1.85dp, деликатная дуотон-подложка (0.14 alpha)
 * и полное отсутствие повторяющихся силуэтов.
 */
object AppIcons {
    private val ink = SolidColor(Color.Black)

    private fun atelier(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(block).build()

    // ─── Нижняя навигация (5 уникальных) ──────────────────────────────────────

    /** Главная: архитектурный дом с порталом. */
    val Home: ImageVector by lazy {
        atelier("AtelierHome") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(4f, 10.5f); lineTo(12f, 3.8f); lineTo(20f, 10.5f)
                lineTo(20f, 19.5f); lineTo(4f, 19.5f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.5f, 10.8f); lineTo(12f, 3.8f); lineTo(20.5f, 10.8f)
                moveTo(5.5f, 9.5f); lineTo(5.5f, 19.5f); lineTo(18.5f, 19.5f); lineTo(18.5f, 9.5f)
                moveTo(9.8f, 19.5f); lineTo(9.8f, 13.8f); lineTo(14.2f, 13.8f); lineTo(14.2f, 19.5f)
            }
        }
    }

    /** План: календарь с отметкой выполнения. */
    val Plan: ImageVector by lazy {
        atelier("AtelierPlan") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(4f, 5.5f); lineTo(20f, 5.5f); lineTo(20f, 10f); lineTo(4f, 10f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 5.5f); lineTo(20f, 5.5f); lineTo(20f, 19.5f); lineTo(4f, 19.5f); close()
                moveTo(4f, 10f); lineTo(20f, 10f)
                moveTo(8f, 3.5f); lineTo(8f, 6.5f)
                moveTo(16f, 3.5f); lineTo(16f, 6.5f)
                moveTo(9.2f, 14.8f); lineTo(11.4f, 16.8f); lineTo(15.4f, 12.6f)
            }
        }
    }

    /** Операции / Траты: кассовый чек с зубчатым краем. */
    val Expenses: ImageVector by lazy {
        atelier("AtelierExpenses") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(5f, 3.5f); lineTo(19f, 3.5f); lineTo(19f, 20.5f)
                lineTo(15.5f, 18.5f); lineTo(12f, 20.5f); lineTo(8.5f, 18.5f); lineTo(5f, 20.5f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 3.5f); lineTo(19f, 3.5f); lineTo(19f, 20.5f)
                lineTo(15.5f, 18.5f); lineTo(12f, 20.5f); lineTo(8.5f, 18.5f); lineTo(5f, 20.5f); close()
                moveTo(8.5f, 8.8f); lineTo(15.5f, 8.8f)
                moveTo(8.5f, 12.5f); lineTo(15.5f, 12.5f)
                moveTo(8.5f, 16f); lineTo(12.8f, 16f)
            }
        }
    }

    /** Накопления: огранённый алмаз-резерв. */
    val Savings: ImageVector by lazy {
        atelier("AtelierSavings") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(7f, 4.5f); lineTo(17f, 4.5f); lineTo(20.5f, 9.5f); lineTo(12f, 20f); lineTo(3.5f, 9.5f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(7f, 4.5f); lineTo(17f, 4.5f); lineTo(20.5f, 9.5f); lineTo(12f, 20f); lineTo(3.5f, 9.5f); close()
                moveTo(3.5f, 9.5f); lineTo(20.5f, 9.5f)
                moveTo(9.5f, 9.5f); lineTo(12f, 4.5f); lineTo(14.5f, 9.5f); lineTo(12f, 20f); close()
            }
        }
    }

    /** Ещё / Настройки: 3 прецизионных регулятора ателье. */
    val More: ImageVector by lazy {
        atelier("AtelierMore") {
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 6.5f); lineTo(8.5f, 6.5f)
                moveTo(13.5f, 6.5f); lineTo(20f, 6.5f)
                moveTo(4f, 12f); lineTo(14.5f, 12f)
                moveTo(19.5f, 12f); lineTo(20f, 12f)
                moveTo(4f, 17.5f); lineTo(6.5f, 17.5f)
                moveTo(11.5f, 17.5f); lineTo(20f, 17.5f)
            }
            path(fill = ink, fillAlpha = 0.18f, stroke = ink, strokeLineWidth = 1.85f) {
                moveTo(11f, 4.3f); lineTo(13.2f, 6.5f); lineTo(11f, 8.7f); lineTo(8.8f, 6.5f); close()
                moveTo(17f, 9.8f); lineTo(19.2f, 12f); lineTo(17f, 14.2f); lineTo(14.8f, 12f); close()
                moveTo(9f, 15.3f); lineTo(11.2f, 17.5f); lineTo(9f, 19.7f); lineTo(6.8f, 17.5f); close()
            }
        }
    }

    // ─── Базовые действия и навигация ─────────────────────────────────────────

    val Add: ImageVector by lazy {
        atelier("AtelierAdd") {
            path(stroke = ink, strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 5f); lineTo(12f, 19f)
                moveTo(5f, 12f); lineTo(19f, 12f)
            }
        }
    }

    val Close: ImageVector by lazy {
        atelier("AtelierClose") {
            path(stroke = ink, strokeLineWidth = 2.0f, strokeLineCap = StrokeCap.Round) {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }
    }

    val Back: ImageVector by lazy {
        atelier("AtelierBack") {
            path(stroke = ink, strokeLineWidth = 2.0f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(19f, 12f); lineTo(5.5f, 12f)
                moveTo(11.5f, 6f); lineTo(5.5f, 12f); lineTo(11.5f, 18f)
            }
        }
    }

    val ChevronLeft: ImageVector by lazy {
        atelier("AtelierChevronLeft") {
            path(stroke = ink, strokeLineWidth = 2.0f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(15f, 5.5f); lineTo(8.5f, 12f); lineTo(15f, 18.5f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        atelier("AtelierChevronRight") {
            path(stroke = ink, strokeLineWidth = 2.0f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9f, 5.5f); lineTo(15.5f, 12f); lineTo(9f, 18.5f)
            }
        }
    }

    val ArrowDropDown: ImageVector by lazy {
        atelier("AtelierDropDown") {
            path(stroke = ink, strokeLineWidth = 2.0f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6.5f, 9.5f); lineTo(12f, 15f); lineTo(17.5f, 9.5f)
            }
        }
    }

    // ─── Финансы, время, безопасность и сервисы ───────────────────────────────

    /** Календарь (сетка дат — отличается от иконки «План» с галочкой). */
    val Calendar: ImageVector by lazy {
        atelier("AtelierCalendar") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(4f, 5.5f); lineTo(20f, 5.5f); lineTo(20f, 9.8f); lineTo(4f, 9.8f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 5.5f); lineTo(20f, 5.5f); lineTo(20f, 19.5f); lineTo(4f, 19.5f); close()
                moveTo(4f, 9.8f); lineTo(20f, 9.8f)
                moveTo(8f, 3.5f); lineTo(8f, 6.5f)
                moveTo(16f, 3.5f); lineTo(16f, 6.5f)
            }
            path(fill = ink) {
                moveTo(7.5f, 12.5f); lineTo(9.5f, 12.5f); lineTo(9.5f, 14.5f); lineTo(7.5f, 14.5f); close()
                moveTo(11f, 12.5f); lineTo(13f, 12.5f); lineTo(13f, 14.5f); lineTo(11f, 14.5f); close()
                moveTo(14.5f, 12.5f); lineTo(16.5f, 12.5f); lineTo(16.5f, 14.5f); lineTo(14.5f, 14.5f); close()
                moveTo(7.5f, 16f); lineTo(9.5f, 16f); lineTo(9.5f, 18f); lineTo(7.5f, 18f); close()
            }
        }
    }

    /** Галочка в круге-печати. */
    val CheckBadge: ImageVector by lazy {
        atelier("AtelierCheckBadge") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(12f, 3.5f); curveTo(16.7f, 3.5f, 20.5f, 7.3f, 20.5f, 12f)
                curveTo(20.5f, 16.7f, 16.7f, 20.5f, 12f, 20.5f)
                curveTo(7.3f, 20.5f, 3.5f, 16.7f, 3.5f, 12f)
                curveTo(3.5f, 7.3f, 7.3f, 3.5f, 12f, 3.5f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3.5f); curveTo(16.7f, 3.5f, 20.5f, 7.3f, 20.5f, 12f)
                curveTo(20.5f, 16.7f, 16.7f, 20.5f, 12f, 20.5f)
                curveTo(7.3f, 20.5f, 3.5f, 16.7f, 3.5f, 12f)
                curveTo(3.5f, 7.3f, 7.3f, 3.5f, 12f, 3.5f); close()
                moveTo(8.4f, 12.2f); lineTo(11f, 14.8f); lineTo(16f, 9.4f)
            }
        }
    }

    /** Обязательный платёж: бланк со штампом-часами. */
    val Mandatory: ImageVector by lazy {
        atelier("AtelierMandatory") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(5f, 4f); lineTo(19f, 4f); lineTo(19f, 16.5f); lineTo(12f, 20.5f); lineTo(5f, 16.5f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 4f); lineTo(19f, 4f); lineTo(19f, 16.5f); lineTo(12f, 20.5f); lineTo(5f, 16.5f); close()
                moveTo(12f, 7.8f); lineTo(12f, 12f); lineTo(15f, 13.5f)
            }
        }
    }

    val Eye: ImageVector by lazy {
        atelier("AtelierEye") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(2.5f, 12f); curveTo(5.5f, 6.8f, 18.5f, 6.8f, 21.5f, 12f)
                curveTo(18.5f, 17.2f, 5.5f, 17.2f, 2.5f, 12f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(2.5f, 12f); curveTo(5.5f, 6.8f, 18.5f, 6.8f, 21.5f, 12f)
                curveTo(18.5f, 17.2f, 5.5f, 17.2f, 2.5f, 12f); close()
            }
            path(fill = ink) {
                moveTo(12f, 9.8f); curveTo(13.2f, 9.8f, 14.2f, 10.8f, 14.2f, 12f)
                curveTo(14.2f, 13.2f, 13.2f, 14.2f, 12f, 14.2f)
                curveTo(10.8f, 14.2f, 9.8f, 13.2f, 9.8f, 12f)
                curveTo(9.8f, 10.8f, 10.8f, 9.8f, 12f, 9.8f); close()
            }
        }
    }

    val EyeOff: ImageVector by lazy {
        atelier("AtelierEyeOff") {
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(2.5f, 12f); curveTo(5.5f, 7.2f, 18.5f, 7.2f, 21.5f, 12f)
                curveTo(18.5f, 16.8f, 5.5f, 16.8f, 2.5f, 12f); close()
                moveTo(4.5f, 19.5f); lineTo(19.5f, 4.5f)
            }
        }
    }

    val Cloud: ImageVector by lazy {
        atelier("AtelierCloud") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(6.5f, 18f); lineTo(17.5f, 18f)
                curveTo(19.6f, 18f, 21f, 16.5f, 21f, 14.5f)
                curveTo(21f, 12.6f, 19.7f, 11.2f, 17.8f, 11f)
                curveTo(17.2f, 7.6f, 14.2f, 5.5f, 10.8f, 6.2f)
                curveTo(8.3f, 6.7f, 6.5f, 8.8f, 6.3f, 11.2f)
                curveTo(4.4f, 11.6f, 3f, 13.1f, 3f, 15f)
                curveTo(3f, 16.8f, 4.6f, 18f, 6.5f, 18f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6.5f, 18f); lineTo(17.5f, 18f)
                curveTo(19.6f, 18f, 21f, 16.5f, 21f, 14.5f)
                curveTo(21f, 12.6f, 19.7f, 11.2f, 17.8f, 11f)
                curveTo(17.2f, 7.6f, 14.2f, 5.5f, 10.8f, 6.2f)
                curveTo(8.3f, 6.7f, 6.5f, 8.8f, 6.3f, 11.2f)
                curveTo(4.4f, 11.6f, 3f, 13.1f, 3f, 15f)
                curveTo(3f, 16.8f, 4.6f, 18f, 6.5f, 18f); close()
            }
        }
    }

    val Sync: ImageVector by lazy {
        atelier("AtelierSync") {
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(19f, 9f); curveTo(17.8f, 5.8f, 14.5f, 4f, 10.8f, 4.6f)
                curveTo(7.4f, 5.2f, 4.8f, 8f, 4.6f, 11.5f)
                moveTo(16.2f, 9f); lineTo(19.4f, 9.4f); lineTo(19.8f, 6.2f)
                moveTo(5f, 15f); curveTo(6.2f, 18.2f, 9.5f, 20f, 13.2f, 19.4f)
                curveTo(16.6f, 18.8f, 19.2f, 16f, 19.4f, 12.5f)
                moveTo(7.8f, 15f); lineTo(4.6f, 14.6f); lineTo(4.2f, 17.8f)
            }
        }
    }

    val Edit: ImageVector by lazy {
        atelier("AtelierEdit") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(4.5f, 19.5f); lineTo(5.8f, 14.4f); lineTo(15.6f, 4.6f); lineTo(19.4f, 8.4f); lineTo(9.6f, 18.2f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4.5f, 19.5f); lineTo(5.8f, 14.4f); lineTo(15.6f, 4.6f); lineTo(19.4f, 8.4f); lineTo(9.6f, 18.2f); close()
                moveTo(13.5f, 6.7f); lineTo(17.3f, 10.5f)
            }
        }
    }

    val Bank: ImageVector by lazy {
        atelier("AtelierBank") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(3.5f, 9.2f); lineTo(12f, 4f); lineTo(20.5f, 9.2f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.5f, 9.2f); lineTo(12f, 4f); lineTo(20.5f, 9.2f); close()
                moveTo(6f, 9.5f); lineTo(6f, 17.5f)
                moveTo(10f, 9.5f); lineTo(10f, 17.5f)
                moveTo(14f, 9.5f); lineTo(14f, 17.5f)
                moveTo(18f, 9.5f); lineTo(18f, 17.5f)
                moveTo(3.5f, 17.5f); lineTo(20.5f, 17.5f)
                moveTo(3f, 20f); lineTo(21f, 20f)
            }
        }
    }

    val Card: ImageVector by lazy {
        atelier("AtelierCard") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(3.5f, 6f); lineTo(20.5f, 6f); lineTo(20.5f, 10f); lineTo(3.5f, 10f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.5f, 6f); lineTo(20.5f, 6f); lineTo(20.5f, 18f); lineTo(3.5f, 18f); close()
                moveTo(3.5f, 10f); lineTo(20.5f, 10f)
                moveTo(7f, 14.5f); lineTo(11f, 14.5f)
            }
        }
    }

    val Wallet: ImageVector by lazy {
        atelier("AtelierWallet") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(3.8f, 6.2f); lineTo(18.5f, 6.2f); lineTo(18.5f, 18.5f); lineTo(3.8f, 18.5f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.8f, 6.2f); lineTo(18.5f, 6.2f); lineTo(18.5f, 9.5f)
                moveTo(18.5f, 15f); lineTo(18.5f, 18.5f); lineTo(3.8f, 18.5f); lineTo(3.8f, 6.2f)
                moveTo(14.5f, 9.8f); lineTo(20.2f, 9.8f); lineTo(20.2f, 14.8f); lineTo(14.5f, 14.8f); close()
            }
        }
    }

    val Shield: ImageVector by lazy {
        atelier("AtelierShield") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(12f, 3.5f); lineTo(19.5f, 6.5f); lineTo(19.5f, 12.2f)
                curveTo(19.5f, 16.5f, 12f, 20.5f, 12f, 20.5f)
                curveTo(12f, 20.5f, 4.5f, 16.5f, 4.5f, 12.2f); lineTo(4.5f, 6.5f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3.5f); lineTo(19.5f, 6.5f); lineTo(19.5f, 12.2f)
                curveTo(19.5f, 16.5f, 12f, 20.5f, 12f, 20.5f)
                curveTo(12f, 20.5f, 4.5f, 16.5f, 4.5f, 12.2f); lineTo(4.5f, 6.5f); close()
                moveTo(9f, 12f); lineTo(11.2f, 14.2f); lineTo(15.5f, 9.8f)
            }
        }
    }

    val Gift: ImageVector by lazy {
        atelier("AtelierGift") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(4.5f, 9.5f); lineTo(19.5f, 9.5f); lineTo(19.5f, 19.5f); lineTo(4.5f, 19.5f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4.5f, 9.5f); lineTo(19.5f, 9.5f); lineTo(19.5f, 19.5f); lineTo(4.5f, 19.5f); close()
                moveTo(12f, 9.5f); lineTo(12f, 19.5f)
                moveTo(12f, 9.5f); lineTo(7.8f, 6f); lineTo(10.5f, 4.5f); lineTo(12f, 9.5f)
                moveTo(12f, 9.5f); lineTo(16.2f, 6f); lineTo(13.5f, 4.5f); lineTo(12f, 9.5f)
            }
        }
    }

    val Bulb: ImageVector by lazy {
        atelier("AtelierBulb") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(12f, 3.5f); curveTo(15.6f, 3.5f, 18.2f, 6.2f, 18.2f, 9.6f)
                curveTo(18.2f, 12f, 16.6f, 13.6f, 15.2f, 15.5f); lineTo(8.8f, 15.5f)
                curveTo(7.4f, 13.6f, 5.8f, 12f, 5.8f, 9.6f)
                curveTo(5.8f, 6.2f, 8.4f, 3.5f, 12f, 3.5f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3.5f); curveTo(15.6f, 3.5f, 18.2f, 6.2f, 18.2f, 9.6f)
                curveTo(18.2f, 12f, 16.6f, 13.6f, 15.2f, 15.5f); lineTo(8.8f, 15.5f)
                curveTo(7.4f, 13.6f, 5.8f, 12f, 5.8f, 9.6f)
                curveTo(5.8f, 6.2f, 8.4f, 3.5f, 12f, 3.5f); close()
                moveTo(9.2f, 18f); lineTo(14.8f, 18f)
                moveTo(10.4f, 20.5f); lineTo(13.6f, 20.5f)
            }
        }
    }

    val Flame: ImageVector by lazy {
        atelier("AtelierFlame") {
            path(fill = ink, fillAlpha = 0.16f) {
                moveTo(12f, 3.2f); curveTo(15.2f, 7.2f, 18.5f, 10.2f, 18.5f, 14.5f)
                curveTo(18.5f, 18.2f, 15.6f, 20.8f, 12f, 20.8f)
                curveTo(8.4f, 20.8f, 5.5f, 18.2f, 5.5f, 14.5f)
                curveTo(5.5f, 11.4f, 7.6f, 8.8f, 9.2f, 7f)
                curveTo(9.6f, 9f, 10.6f, 9.8f, 11.2f, 9.8f)
                curveTo(10.6f, 7.4f, 11.2f, 5f, 12f, 3.2f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3.2f); curveTo(15.2f, 7.2f, 18.5f, 10.2f, 18.5f, 14.5f)
                curveTo(18.5f, 18.2f, 15.6f, 20.8f, 12f, 20.8f)
                curveTo(8.4f, 20.8f, 5.5f, 18.2f, 5.5f, 14.5f)
                curveTo(5.5f, 11.4f, 7.6f, 8.8f, 9.2f, 7f)
                curveTo(9.6f, 9f, 10.6f, 9.8f, 11.2f, 9.8f)
                curveTo(10.6f, 7.4f, 11.2f, 5f, 12f, 3.2f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        atelier("AtelierSearch") {
            path(fill = ink, fillAlpha = 0.12f) {
                moveTo(10.8f, 4.2f); curveTo(14.4f, 4.2f, 17.4f, 7.2f, 17.4f, 10.8f)
                curveTo(17.4f, 14.4f, 14.4f, 17.4f, 10.8f, 17.4f)
                curveTo(7.2f, 17.4f, 4.2f, 14.4f, 4.2f, 10.8f)
                curveTo(4.2f, 7.2f, 7.2f, 4.2f, 10.8f, 4.2f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(10.8f, 4.2f); curveTo(14.4f, 4.2f, 17.4f, 7.2f, 17.4f, 10.8f)
                curveTo(17.4f, 14.4f, 14.4f, 17.4f, 10.8f, 17.4f)
                curveTo(7.2f, 17.4f, 4.2f, 14.4f, 4.2f, 10.8f)
                curveTo(4.2f, 7.2f, 7.2f, 4.2f, 10.8f, 4.2f); close()
                moveTo(15.6f, 15.6f); lineTo(20f, 20f)
            }
        }
    }

    val Warning: ImageVector by lazy {
        atelier("AtelierWarning") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(12f, 3.8f); lineTo(20.5f, 19.2f); lineTo(3.5f, 19.2f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3.8f); lineTo(20.5f, 19.2f); lineTo(3.5f, 19.2f); close()
                moveTo(12f, 9.8f); lineTo(12f, 14.2f)
                moveTo(12f, 16.8f); lineTo(12f, 17f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        atelier("AtelierTrash") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(6.2f, 7.5f); lineTo(17.8f, 7.5f); lineTo(16.8f, 20f); lineTo(7.2f, 20f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4.2f, 7.5f); lineTo(19.8f, 7.5f)
                moveTo(9.2f, 7.5f); lineTo(9.2f, 4.8f); lineTo(14.8f, 4.8f); lineTo(14.8f, 7.5f)
                moveTo(6.2f, 7.5f); lineTo(7.2f, 20f); lineTo(16.8f, 20f); lineTo(17.8f, 7.5f)
                moveTo(10.2f, 11f); lineTo(10.2f, 16.5f)
                moveTo(13.8f, 11f); lineTo(13.8f, 16.5f)
            }
        }
    }

    val Repeat: ImageVector by lazy {
        atelier("AtelierRepeat") {
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(17f, 4.5f); lineTo(20f, 7.5f); lineTo(17f, 10.5f)
                moveTo(4.5f, 11.5f); lineTo(4.5f, 7.5f); lineTo(20f, 7.5f)
                moveTo(7f, 19.5f); lineTo(4f, 16.5f); lineTo(7f, 13.5f)
                moveTo(19.5f, 12.5f); lineTo(19.5f, 16.5f); lineTo(4f, 16.5f)
            }
        }
    }

    val Pin: ImageVector by lazy {
        atelier("AtelierPin") {
            path(fill = ink, fillAlpha = 0.16f) {
                moveTo(8f, 4.5f); lineTo(16f, 4.5f); lineTo(14.8f, 11f); lineTo(17.5f, 14f); lineTo(6.5f, 14f); lineTo(9.2f, 11f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(8f, 4.5f); lineTo(16f, 4.5f); lineTo(14.8f, 11f); lineTo(17.5f, 14f); lineTo(6.5f, 14f); lineTo(9.2f, 11f); close()
                moveTo(12f, 14f); lineTo(12f, 20.5f)
            }
        }
    }

    val ChartUp: ImageVector by lazy {
        atelier("AtelierChartUp") {
            path(fill = ink, fillAlpha = 0.12f) {
                moveTo(4f, 17f); lineTo(9.5f, 11.5f); lineTo(13.5f, 14.5f); lineTo(20f, 7f); lineTo(20f, 19.5f); lineTo(4f, 19.5f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 17f); lineTo(9.5f, 11.5f); lineTo(13.5f, 14.5f); lineTo(20f, 7f)
                moveTo(15.2f, 7f); lineTo(20f, 7f); lineTo(20f, 11.8f)
            }
        }
    }

    val ChartBar: ImageVector by lazy {
        atelier("AtelierChartBar") {
            path(fill = ink, fillAlpha = 0.16f) {
                moveTo(4.5f, 13.5f); lineTo(8f, 13.5f); lineTo(8f, 19.5f); lineTo(4.5f, 19.5f); close()
                moveTo(10.2f, 9f); lineTo(13.8f, 9f); lineTo(13.8f, 19.5f); lineTo(10.2f, 19.5f); close()
                moveTo(16f, 4.5f); lineTo(19.5f, 4.5f); lineTo(19.5f, 19.5f); lineTo(16f, 19.5f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4.5f, 13.5f); lineTo(8f, 13.5f); lineTo(8f, 19.5f); lineTo(4.5f, 19.5f); close()
                moveTo(10.2f, 9f); lineTo(13.8f, 9f); lineTo(13.8f, 19.5f); lineTo(10.2f, 19.5f); close()
                moveTo(16f, 4.5f); lineTo(19.5f, 4.5f); lineTo(19.5f, 19.5f); lineTo(16f, 19.5f); close()
            }
        }
    }

    val Target: ImageVector by lazy {
        atelier("AtelierTarget") {
            path(fill = ink, fillAlpha = 0.12f) {
                moveTo(12f, 3.8f); curveTo(16.5f, 3.8f, 20.2f, 7.5f, 20.2f, 12f)
                curveTo(20.2f, 16.5f, 16.5f, 20.2f, 12f, 20.2f)
                curveTo(7.5f, 20.2f, 3.8f, 16.5f, 3.8f, 12f)
                curveTo(3.8f, 7.5f, 7.5f, 3.8f, 12f, 3.8f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 3.8f); curveTo(16.5f, 3.8f, 20.2f, 7.5f, 20.2f, 12f)
                curveTo(20.2f, 16.5f, 16.5f, 20.2f, 12f, 20.2f)
                curveTo(7.5f, 20.2f, 3.8f, 16.5f, 3.8f, 12f)
                curveTo(3.8f, 7.5f, 7.5f, 3.8f, 12f, 3.8f); close()
                moveTo(12f, 7.8f); curveTo(14.3f, 7.8f, 16.2f, 9.7f, 16.2f, 12f)
                curveTo(16.2f, 14.3f, 14.3f, 16.2f, 12f, 16.2f)
                curveTo(9.7f, 16.2f, 7.8f, 14.3f, 7.8f, 12f)
                curveTo(7.8f, 9.7f, 9.7f, 7.8f, 12f, 7.8f); close()
            }
            path(fill = ink) {
                moveTo(12f, 10.6f); lineTo(13.4f, 12f); lineTo(12f, 13.4f); lineTo(10.6f, 12f); close()
            }
        }
    }

    val Sparkle: ImageVector by lazy {
        atelier("AtelierSparkle") {
            path(fill = ink, fillAlpha = 0.16f) {
                moveTo(12f, 3.2f); lineTo(14.4f, 9.6f); lineTo(20.8f, 12f); lineTo(14.4f, 14.4f)
                lineTo(12f, 20.8f); lineTo(9.6f, 14.4f); lineTo(3.2f, 12f); lineTo(9.6f, 9.6f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3.2f); lineTo(14.4f, 9.6f); lineTo(20.8f, 12f); lineTo(14.4f, 14.4f)
                lineTo(12f, 20.8f); lineTo(9.6f, 14.4f); lineTo(3.2f, 12f); lineTo(9.6f, 9.6f); close()
            }
        }
    }

    val Trophy: ImageVector by lazy {
        atelier("AtelierTrophy") {
            path(fill = ink, fillAlpha = 0.16f) {
                moveTo(7f, 4.5f); lineTo(17f, 4.5f); lineTo(16.2f, 11.5f)
                curveTo(15.8f, 13.8f, 14f, 15f, 12f, 15f)
                curveTo(10f, 15f, 8.2f, 13.8f, 7.8f, 11.5f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(7f, 4.5f); lineTo(17f, 4.5f); lineTo(16.2f, 11.5f)
                curveTo(15.8f, 13.8f, 14f, 15f, 12f, 15f)
                curveTo(10f, 15f, 8.2f, 13.8f, 7.8f, 11.5f); close()
                moveTo(7f, 6.2f); lineTo(4f, 6.2f); lineTo(4f, 9.2f); curveTo(4f, 10.8f, 5.4f, 11.8f, 7.6f, 11.8f)
                moveTo(17f, 6.2f); lineTo(20f, 6.2f); lineTo(20f, 9.2f); curveTo(20f, 10.8f, 18.6f, 11.8f, 16.4f, 11.8f)
                moveTo(12f, 15f); lineTo(12f, 19f)
                moveTo(8.2f, 19.5f); lineTo(15.8f, 19.5f)
            }
        }
    }

    val Share: ImageVector by lazy {
        atelier("AtelierShare") {
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 15f); lineTo(12f, 4.2f)
                moveTo(8f, 8.2f); lineTo(12f, 4.2f); lineTo(16f, 8.2f)
                moveTo(5f, 13.5f); lineTo(5f, 19.5f); lineTo(19f, 19.5f); lineTo(19f, 13.5f)
            }
        }
    }

    val Bell: ImageVector by lazy {
        atelier("AtelierBell") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(12f, 4f); curveTo(15.2f, 4f, 17.5f, 6.6f, 17.5f, 10f)
                lineTo(17.5f, 14.8f); lineTo(19.5f, 17f); lineTo(4.5f, 17f)
                lineTo(6.5f, 14.8f); lineTo(6.5f, 10f); curveTo(6.5f, 6.6f, 8.8f, 4f, 12f, 4f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 4f); curveTo(15.2f, 4f, 17.5f, 6.6f, 17.5f, 10f)
                lineTo(17.5f, 14.8f); lineTo(19.5f, 17f); lineTo(4.5f, 17f)
                lineTo(6.5f, 14.8f); lineTo(6.5f, 10f); curveTo(6.5f, 6.6f, 8.8f, 4f, 12f, 4f); close()
                moveTo(9.8f, 19.5f); curveTo(10.5f, 20.5f, 13.5f, 20.5f, 14.2f, 19.5f)
            }
        }
    }

    val Sun: ImageVector by lazy {
        atelier("AtelierSun") {
            path(fill = ink, fillAlpha = 0.16f) {
                moveTo(12f, 8f); curveTo(14.2f, 8f, 16f, 9.8f, 16f, 12f)
                curveTo(16f, 14.2f, 14.2f, 16f, 12f, 16f)
                curveTo(9.8f, 16f, 8f, 14.2f, 8f, 12f)
                curveTo(8f, 9.8f, 9.8f, 8f, 12f, 8f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 8f); curveTo(14.2f, 8f, 16f, 9.8f, 16f, 12f)
                curveTo(16f, 14.2f, 14.2f, 16f, 12f, 16f)
                curveTo(9.8f, 16f, 8f, 14.2f, 8f, 12f)
                curveTo(8f, 9.8f, 9.8f, 8f, 12f, 8f); close()
                moveTo(12f, 3.2f); lineTo(12f, 5.2f)
                moveTo(12f, 18.8f); lineTo(12f, 20.8f)
                moveTo(3.2f, 12f); lineTo(5.2f, 12f)
                moveTo(18.8f, 12f); lineTo(20.8f, 12f)
                moveTo(5.8f, 5.8f); lineTo(7.2f, 7.2f)
                moveTo(16.8f, 16.8f); lineTo(18.2f, 18.2f)
                moveTo(18.2f, 5.8f); lineTo(16.8f, 7.2f)
                moveTo(7.2f, 16.8f); lineTo(5.8f, 18.2f)
            }
        }
    }

    val Moon: ImageVector by lazy {
        atelier("AtelierMoon") {
            path(fill = ink, fillAlpha = 0.16f) {
                moveTo(19.5f, 14.8f); curveTo(18.2f, 18f, 15f, 20f, 11.4f, 19.8f)
                curveTo(7f, 19.5f, 3.8f, 15.8f, 4.2f, 11.4f)
                curveTo(4.5f, 7.8f, 7.2f, 4.8f, 10.8f, 4.2f)
                curveTo(9.4f, 7.6f, 10.6f, 11.6f, 13.8f, 13.6f)
                curveTo(15.6f, 14.7f, 17.6f, 15.1f, 19.5f, 14.8f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(19.5f, 14.8f); curveTo(18.2f, 18f, 15f, 20f, 11.4f, 19.8f)
                curveTo(7f, 19.5f, 3.8f, 15.8f, 4.2f, 11.4f)
                curveTo(4.5f, 7.8f, 7.2f, 4.8f, 10.8f, 4.2f)
                curveTo(9.4f, 7.6f, 10.6f, 11.6f, 13.8f, 13.6f)
                curveTo(15.6f, 14.7f, 17.6f, 15.1f, 19.5f, 14.8f); close()
            }
        }
    }

    val Lock: ImageVector by lazy {
        atelier("AtelierLock") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(5.5f, 10.8f); lineTo(18.5f, 10.8f); lineTo(18.5f, 20f); lineTo(5.5f, 20f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5.5f, 10.8f); lineTo(18.5f, 10.8f); lineTo(18.5f, 20f); lineTo(5.5f, 20f); close()
                moveTo(8.2f, 10.8f); lineTo(8.2f, 7.6f); curveTo(8.2f, 5.4f, 10f, 3.8f, 12f, 3.8f)
                curveTo(14f, 3.8f, 15.8f, 5.4f, 15.8f, 7.6f); lineTo(15.8f, 10.8f)
                moveTo(12f, 14.2f); lineTo(12f, 16.8f)
            }
        }
    }

    val Bolt: ImageVector by lazy {
        atelier("AtelierBolt") {
            path(fill = ink, fillAlpha = 0.16f) {
                moveTo(13.2f, 3.5f); lineTo(5.8f, 13f); lineTo(11.4f, 13f)
                lineTo(10.8f, 20.5f); lineTo(18.2f, 11f); lineTo(12.6f, 11f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(13.2f, 3.5f); lineTo(5.8f, 13f); lineTo(11.4f, 13f)
                lineTo(10.8f, 20.5f); lineTo(18.2f, 11f); lineTo(12.6f, 11f); close()
            }
        }
    }

    val Star: ImageVector by lazy {
        atelier("AtelierStar") {
            path(fill = ink, fillAlpha = 0.16f) {
                moveTo(12f, 3.6f); lineTo(14.6f, 9f); lineTo(20.5f, 9.8f); lineTo(16.2f, 14f)
                lineTo(17.2f, 19.8f); lineTo(12f, 17f); lineTo(6.8f, 19.8f); lineTo(7.8f, 14f)
                lineTo(3.5f, 9.8f); lineTo(9.4f, 9f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3.6f); lineTo(14.6f, 9f); lineTo(20.5f, 9.8f); lineTo(16.2f, 14f)
                lineTo(17.2f, 19.8f); lineTo(12f, 17f); lineTo(6.8f, 19.8f); lineTo(7.8f, 14f)
                lineTo(3.5f, 9.8f); lineTo(9.4f, 9f); close()
            }
        }
    }

    val Leaf: ImageVector by lazy {
        atelier("AtelierLeaf") {
            path(fill = ink, fillAlpha = 0.16f) {
                moveTo(19.2f, 4.8f); curveTo(11.5f, 4.8f, 5.5f, 8.5f, 5.5f, 15.5f)
                curveTo(5.5f, 17.5f, 6.2f, 18.8f, 7.2f, 19.2f)
                curveTo(14.5f, 19.2f, 19.2f, 13.5f, 19.2f, 4.8f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(19.2f, 4.8f); curveTo(11.5f, 4.8f, 5.5f, 8.5f, 5.5f, 15.5f)
                curveTo(5.5f, 17.5f, 6.2f, 18.8f, 7.2f, 19.2f)
                curveTo(14.5f, 19.2f, 19.2f, 13.5f, 19.2f, 4.8f); close()
                moveTo(4.8f, 19.5f); lineTo(14.5f, 9.8f)
            }
        }
    }

    val Save: ImageVector by lazy {
        atelier("AtelierSave") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(4.5f, 4.5f); lineTo(16.5f, 4.5f); lineTo(19.5f, 7.5f); lineTo(19.5f, 19.5f); lineTo(4.5f, 19.5f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4.5f, 4.5f); lineTo(16.5f, 4.5f); lineTo(19.5f, 7.5f); lineTo(19.5f, 19.5f); lineTo(4.5f, 19.5f); close()
                moveTo(8f, 4.5f); lineTo(8f, 9.2f); lineTo(14.8f, 9.2f); lineTo(14.8f, 4.5f)
                moveTo(8f, 19.5f); lineTo(8f, 13.5f); lineTo(16f, 13.5f); lineTo(16f, 19.5f)
            }
        }
    }

    val Balance: ImageVector by lazy {
        atelier("AtelierBalance") {
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 4f); lineTo(12f, 19.5f)
                moveTo(8f, 19.5f); lineTo(16f, 19.5f)
                moveTo(5f, 7.5f); lineTo(19f, 7.5f)
                moveTo(5f, 7.5f); lineTo(3.2f, 13.5f); lineTo(8.2f, 13.5f); close()
                moveTo(19f, 7.5f); lineTo(15.8f, 13.5f); lineTo(20.8f, 13.5f); close()
            }
        }
    }

    val Copy: ImageVector by lazy {
        atelier("AtelierCopy") {
            path(fill = ink, fillAlpha = 0.14f) {
                moveTo(8.5f, 8.5f); lineTo(19.5f, 8.5f); lineTo(19.5f, 19.5f); lineTo(8.5f, 19.5f); close()
            }
            path(stroke = ink, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(8.5f, 8.5f); lineTo(19.5f, 8.5f); lineTo(19.5f, 19.5f); lineTo(8.5f, 19.5f); close()
                moveTo(15.5f, 8.5f); lineTo(15.5f, 4.5f); lineTo(4.5f, 4.5f); lineTo(4.5f, 15.5f); lineTo(8.5f, 15.5f)
            }
        }
    }
}
