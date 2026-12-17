package ru.familybudget.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.R

val LocalGlassAlpha = compositionLocalOf { 0.40f }
val LocalAccentTheme = compositionLocalOf { "atelier" }
val LocalUiStyle = compositionLocalOf { "modern" }
val LocalAdaptiveDark = compositionLocalOf { false }
val LocalWallpaperMode = compositionLocalOf { false }

/** Авторский геометрический финтех-шрифт Manrope (полная кириллица + ₽, 100% оффлайн). */
val ManropeFamily = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
    Font(R.font.manrope_extrabold, FontWeight.ExtraBold)
)

/** Моноширинный технический шрифт для штампов, дат и меток Thermal Atelier. */
val AtelierMonoFamily: FontFamily = FontFamily.Monospace

/** Типографика Thermal Atelier: плакатные табличные цифры (tnum) + строгая редакционная иерархия. */
private val BudgetTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        letterSpacing = (-1.2).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        lineHeight = 33.sp,
        letterSpacing = (-0.7).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    ),
    titleLarge = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.35).sp,
        fontFeatureSettings = "tnum"
    ),
    titleMedium = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = "tnum"
    ),
    titleSmall = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = (-0.15).sp,
        fontFeatureSettings = "tnum"
    ),
    bodyLarge = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.05).sp,
        fontFeatureSettings = "tnum"
    ),
    bodyMedium = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    bodySmall = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.5.sp,
        letterSpacing = 0.05.sp,
        fontFeatureSettings = "tnum"
    ),
    labelLarge = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = (-0.05).sp,
        fontFeatureSettings = "tnum"
    ),
    labelMedium = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.05.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum"
    )
)

enum class Tone { NEUTRAL, INCOME, EXPENSE, WARN, SAVINGS }

/**
 * Тактильные бумажные и графитовые поверхности Thermal Atelier:
 * в обычном режиме — 100% матовая бумага/картон с чёткой 1dp hairline-границей;
 * при включённом режиме системных обоев — мягкая полупрозрачность.
 */
object Sheet {
    @Composable fun header(): Color {
        val wp = LocalWallpaperMode.current
        val a = if (wp) LocalGlassAlpha.current.coerceIn(0.60f, 0.92f) else 1f
        return if (LocalAdaptiveDark.current) Color(0xFF161614).copy(alpha = a)
        else Color(0xFFFAF8F3).copy(alpha = a)
    }

    @Composable fun glass(): Color {
        val wp = LocalWallpaperMode.current
        val a = if (wp) LocalGlassAlpha.current.coerceIn(0.68f, 0.94f) else 1f
        return if (LocalAdaptiveDark.current) Color(0xFF161614).copy(alpha = a)
        else Color(0xFFFAF8F3).copy(alpha = a)
    }

    @Composable fun border(): Color =
        if (LocalAdaptiveDark.current) Color(0xFF2B2A26) else Color(0xFFDEDAD0)

    @Composable fun glassBorderBrush(): Brush = SolidColor(border())

    @Composable fun tone(t: Tone): Color {
        val wp = LocalWallpaperMode.current
        val a = if (wp) LocalGlassAlpha.current.coerceIn(0.72f, 0.94f) else 1f
        return if (LocalAdaptiveDark.current) {
            when (t) {
                Tone.NEUTRAL -> Color(0xFF161614).copy(alpha = a)
                Tone.INCOME -> Color(0xFF16241D).copy(alpha = a)
                Tone.EXPENSE -> Color(0xFF2A1615).copy(alpha = a)
                Tone.WARN -> Color(0xFF282013).copy(alpha = a)
                Tone.SAVINGS -> Color(0xFF15202B).copy(alpha = a)
            }
        } else {
            when (t) {
                Tone.NEUTRAL -> Color(0xFFFAF8F3).copy(alpha = a)
                Tone.INCOME -> Color(0xFFEAF4EE).copy(alpha = a)
                Tone.EXPENSE -> Color(0xFFFBEDEB).copy(alpha = a)
                Tone.WARN -> Color(0xFFFBF3E4).copy(alpha = a)
                Tone.SAVINGS -> Color(0xFFEBF2F8).copy(alpha = a)
            }
        }
    }
}

object AppColors {
    /** Глубокий типографский зелёный для дохода и статуса «В норме». */
    @Composable fun income(): Color = if (LocalAdaptiveDark.current) Color(0xFF58C18B) else Color(0xFF1E7A4D)
    /** Сигнальный вермильон — фирменный акцент Thermal Atelier. */
    @Composable fun expense(): Color = if (LocalAdaptiveDark.current) Color(0xFFF05A4C) else Color(0xFFE63B2E)
    /** Типографская охра для предупреждений. */
    @Composable fun warning(): Color = if (LocalAdaptiveDark.current) Color(0xFFE8A348) else Color(0xFFB86A14)
    /** Стальной чернильно-синий для вкладов и накоплений. */
    @Composable fun savings(): Color = if (LocalAdaptiveDark.current) Color(0xFF6AB0EB) else Color(0xFF235C8C)
    @Composable fun accentBlue(): Color = if (LocalAdaptiveDark.current) Color(0xFF22221E) else Color(0xFFEDE9DF)

    /** Чистый матовый фон без градиентов (бумага в светлой теме, угольный графит в тёмной). */
    @Composable fun ambientBackground(): Brush = SolidColor(
        if (LocalAdaptiveDark.current) Color(0xFF0D0D0C) else Color(0xFFE7E4DC)
    )

    /** Матовая поверхность главного тикета (без AI-градиента). */
    @Composable fun heroBrush(): Brush = SolidColor(Sheet.glass())

    /** Редакционная палитра графиков без кислотных и лавандовых оттенков. */
    val chart: List<Color> = listOf(
        Color(0xFFE63B2E), // Вермильон
        Color(0xFF1F2421), // Уголь
        Color(0xFF1E7A4D), // Изумруд
        Color(0xFFC47A1E), // Охра
        Color(0xFF235C8C), // Стальной синий
        Color(0xFFA64B2A), // Терракота
        Color(0xFF4D6A58), // Шалфей
        Color(0xFF7A6F5D), // Тёплый тауп
        Color(0xFF4B6478), // Грифельный
        Color(0xFF8C3B4B), // Бордо
        Color(0xFFB38B3A), // Латунь
        Color(0xFF5E5C55)  // Графит
    )
}

@Composable
fun BudgetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) {
        // Ночной Thermal Atelier: глубокий угольный графит + матовый картон + сигнальный вермильон
        darkColorScheme(
            primary = Color(0xFFF04E40),
            onPrimary = Color.White,
            primaryContainer = Color(0xFF3A1A17),
            onPrimaryContainer = Color(0xFFFFDAD6),
            secondary = Color(0xFF58C18B),
            onSecondary = Color(0xFF0A2115),
            secondaryContainer = Color(0xFF192B22),
            onSecondaryContainer = Color(0xFFCDEEE0),
            tertiary = Color(0xFFE8A348),
            onTertiary = Color(0xFF281804),
            tertiaryContainer = Color(0xFF302413),
            onTertiaryContainer = Color(0xFFFAE4BE),
            background = Color(0xFF0D0D0C),
            onBackground = Color(0xFFF3F1EA),
            surface = Color(0xFF161614),
            onSurface = Color(0xFFF3F1EA),
            surfaceVariant = Color(0xFF21201D),
            onSurfaceVariant = Color(0xFF969288),
            surfaceContainer = Color(0xFF131311),
            outline = Color(0xFF3A3832),
            outlineVariant = Color(0xFF2B2A26)
        )
    } else {
        // Дневной Thermal Atelier: тёплая плотная бумага + молочный лист чека + чернила + вермильон
        lightColorScheme(
            primary = Color(0xFFE63B2E),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFAE5E2),
            onPrimaryContainer = Color(0xFF8C1D14),
            secondary = Color(0xFF1E7A4D),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE5F3EC),
            onSecondaryContainer = Color(0xFF0F442A),
            tertiary = Color(0xFFB86A14),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFF9EFE0),
            onTertiaryContainer = Color(0xFF573206),
            background = Color(0xFFE7E4DC),
            onBackground = Color(0xFF121211),
            surface = Color(0xFFFAF8F3),
            onSurface = Color(0xFF121211),
            surfaceVariant = Color(0xFFEEEAE0),
            onSurfaceVariant = Color(0xFF6E6B62),
            surfaceContainer = Color(0xFFF2EFE7),
            outline = Color(0xFFC9C4B8),
            outlineVariant = Color(0xFFDEDAD0)
        )
    }
    CompositionLocalProvider(LocalAdaptiveDark provides darkTheme) {
        MaterialTheme(colorScheme = scheme, typography = BudgetTypography, content = content)
    }
}

/**
 * Тактильный матовый фон Thermal Atelier (без AI-авроры и цветных пятен):
 * однородный бумажный/графитовый тон с едва заметной миллиметровой точечной сеткой.
 */
@Composable
fun AmbientAuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bgColor = MaterialTheme.colorScheme.background
    val dotColor = MaterialTheme.colorScheme.onBackground.copy(alpha = if (LocalAdaptiveDark.current) 0.045f else 0.055f)

    Box(modifier.fillMaxSize().background(bgColor)) {
        Canvas(Modifier.fillMaxSize()) {
            val step = 22.dp.toPx()
            val radius = 0.85.dp.toPx()
            var y = step * 0.5f
            while (y < size.height) {
                var x = step * 0.5f
                while (x < size.width) {
                    drawCircle(color = dotColor, radius = radius, center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }
        content()
    }
}
