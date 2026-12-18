package ru.familybudget.app.ui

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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ru.familybudget.app.R

val LocalGlassAlpha = compositionLocalOf { 1f }
val LocalAccentTheme = compositionLocalOf { "graphite" }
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
 * 100% плотные матовые поверхности Thermal Atelier (без стекла и полупрозрачности).
 */
object Sheet {
    @Composable fun header(): Color =
        if (LocalAdaptiveDark.current) Color(0xFF191917) else Color(0xFFFFFFFF)

    @Composable fun glass(): Color =
        if (LocalAdaptiveDark.current) Color(0xFF191917) else Color(0xFFFFFFFF)

    @Composable fun border(): Color =
        if (LocalAdaptiveDark.current) Color(0xFF33312C) else Color(0xFFE0DDD5)

    @Composable fun glassBorderBrush(): Brush = SolidColor(border())

    /** Спокойные матовые карточки: без «конфетных» цветных заливок — цвет передаётся только через текст и акцентные маркеры. */
    @Composable fun tone(t: Tone): Color =
        if (LocalAdaptiveDark.current) {
            when (t) {
                Tone.NEUTRAL -> Color(0xFF171715)
                Tone.INCOME -> Color(0xFF171D1A)
                Tone.EXPENSE -> Color(0xFF1F1717)
                Tone.WARN -> Color(0xFF1F1C15)
                Tone.SAVINGS -> Color(0xFF161B21)
            }
        } else {
            when (t) {
                Tone.NEUTRAL -> Color(0xFFFFFFFF)
                Tone.INCOME -> Color(0xFFF7FBF8)
                Tone.EXPENSE -> Color(0xFFFDF8F7)
                Tone.WARN -> Color(0xFFFDFBF5)
                Tone.SAVINGS -> Color(0xFFF7FAFD)
            }
        }
}

object AppColors {
    /** Глубокий типографский зелёный — только для доходов, «В норме» и «Оплачено». */
    @Composable fun income(): Color = if (LocalAdaptiveDark.current) Color(0xFF4EC289) else Color(0xFF1B7A4B)
    /** Сигнальный вермильон — только для перерасхода, просрочки и фирменной кнопки «+». */
    @Composable fun expense(): Color = if (LocalAdaptiveDark.current) Color(0xFFF05E50) else Color(0xFFD93829)
    /** Сдержанная охра — только для предупреждений (≥85%) и рассрочек. */
    @Composable fun warning(): Color = if (LocalAdaptiveDark.current) Color(0xFFE5A446) else Color(0xFFB56914)
    /** Стальной чернильно-синий — только для вкладов и накоплений. */
    @Composable fun savings(): Color = if (LocalAdaptiveDark.current) Color(0xFF6AAEE6) else Color(0xFF215A8A)
    @Composable fun accentBlue(): Color = if (LocalAdaptiveDark.current) Color(0xFF22221E) else Color(0xFFEDEAE2)

    @Composable fun ambientBackground(): Brush = SolidColor(
        if (LocalAdaptiveDark.current) Color(0xFF0E0E0D) else Color(0xFFECEAE4)
    )

    @Composable fun heroBrush(): Brush = SolidColor(Sheet.glass())

    /** Благородная редакционная палитра графиков. */
    val chart: List<Color> = listOf(
        Color(0xFF1F2421), // Уголь
        Color(0xFF215A8A), // Стальной синий
        Color(0xFF1B7A4B), // Изумруд
        Color(0xFFC47A1E), // Охра
        Color(0xFFD93829), // Вермильон
        Color(0xFF5A6B5C), // Шалфей
        Color(0xFF7D6F5D), // Тауп
        Color(0xFF4B6478), // Грифель
        Color(0xFFA64B2A), // Терракота
        Color(0xFF8C3B4B), // Бордо
        Color(0xFFB38B3A), // Латунь
        Color(0xFF64625B)  // Графит
    )
}

private data class AtelierAccentPalette(
    val pLight: Color,
    val pcLight: Color,
    val onPcLight: Color,
    val pDark: Color,
    val onPDark: Color,
    val pcDark: Color,
    val onPcDark: Color
)

@Composable
fun BudgetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentTheme: String = "graphite",
    content: @Composable () -> Unit
) {
    val palette = when (accentTheme) {
        "emerald" -> AtelierAccentPalette(
            pLight = Color(0xFF1B7A4B), pcLight = Color(0xFFE4F2EB), onPcLight = Color(0xFF0E4027),
            pDark = Color(0xFF4EC289), onPDark = Color(0xFF0A2115), pcDark = Color(0xFF163124), onPcDark = Color(0xFFC8F2DD)
        )
        "cobalt", "ocean" -> AtelierAccentPalette(
            pLight = Color(0xFF1E54A8), pcLight = Color(0xFFE5EDF9), onPcLight = Color(0xFF0F2D63),
            pDark = Color(0xFF629AF5), onPDark = Color(0xFF0B1C3A), pcDark = Color(0xFF162540), onPcDark = Color(0xFFD1E3FF)
        )
        "terracotta", "amber" -> AtelierAccentPalette(
            pLight = Color(0xFFB35327), pcLight = Color(0xFFF6E9E2), onPcLight = Color(0xFF5D260C),
            pDark = Color(0xFFE28152), onPDark = Color(0xFF281207), pcDark = Color(0xFF361F14), onPcDark = Color(0xFFFAD8C7)
        )
        "vermilion" -> AtelierAccentPalette(
            pLight = Color(0xFFD93829), pcLight = Color(0xFFFAE6E4), onPcLight = Color(0xFF7D1B12),
            pDark = Color(0xFFF05E50), onPDark = Color.White, pcDark = Color(0xFF3A1A17), onPcDark = Color(0xFFFFDAD6)
        )
        // По умолчанию ("graphite" и миграция старых значений): строгий чернильный графит без «кровавой» пестроты
        else -> AtelierAccentPalette(
            pLight = Color(0xFF1A1A18), pcLight = Color(0xFFE7E4DC), onPcLight = Color(0xFF121211),
            pDark = Color(0xFFEAE7DF), onPDark = Color(0xFF121211), pcDark = Color(0xFF2A2925), onPcDark = Color(0xFFF3F1EA)
        )
    }

    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.pDark,
            onPrimary = palette.onPDark,
            primaryContainer = palette.pcDark,
            onPrimaryContainer = palette.onPcDark,
            secondary = Color(0xFF4EC289),
            onSecondary = Color(0xFF0A2115),
            secondaryContainer = Color(0xFF192B22),
            onSecondaryContainer = Color(0xFFCDEEE0),
            tertiary = Color(0xFFE5A446),
            onTertiary = Color(0xFF281804),
            tertiaryContainer = Color(0xFF302413),
            onTertiaryContainer = Color(0xFFFAE4BE),
            error = Color(0xFFF05E50),
            onError = Color.White,
            background = Color(0xFF0E0E0D),
            onBackground = Color(0xFFF3F1EA),
            surface = Color(0xFF191917),
            onSurface = Color(0xFFF3F1EA),
            surfaceVariant = Color(0xFF252420),
            onSurfaceVariant = Color(0xFFABA79D),
            surfaceContainer = Color(0xFF151513),
            outline = Color(0xFF45433C),
            outlineVariant = Color(0xFF33312C)
        )
    } else {
        lightColorScheme(
            primary = palette.pLight,
            onPrimary = Color.White,
            primaryContainer = palette.pcLight,
            onPrimaryContainer = palette.onPcLight,
            secondary = Color(0xFF1B7A4B),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE5F3EC),
            onSecondaryContainer = Color(0xFF0F442A),
            tertiary = Color(0xFFB56914),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFF8EFE0),
            onTertiaryContainer = Color(0xFF573206),
            error = Color(0xFFD93829),
            onError = Color.White,
            background = Color(0xFFECEAE4),
            onBackground = Color(0xFF121211),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF121211),
            surfaceVariant = Color(0xFFF0EDE6),
            onSurfaceVariant = Color(0xFF6B6860),
            surfaceContainer = Color(0xFFF5F3EE),
            outline = Color(0xFFC8C3B8),
            outlineVariant = Color(0xFFE0DDD5)
        )
    }
    CompositionLocalProvider(LocalAdaptiveDark provides darkTheme) {
        MaterialTheme(colorScheme = scheme, typography = BudgetTypography, content = content)
    }
}

/** Чистый плотный матовый фон Thermal Atelier (без стекла, без градиентов и без ряби). */
@Composable
fun AmbientAuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        content()
    }
}
