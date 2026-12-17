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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ru.familybudget.app.R

val LocalGlassAlpha = compositionLocalOf { 0.40f }
val LocalAccentTheme = compositionLocalOf { "indigo" }
val LocalUiStyle = compositionLocalOf { "modern" }
val LocalAdaptiveDark = compositionLocalOf { false }

/** Авторский геометрический финтех-шрифт Manrope (полная кириллица + ₽, 100% оффлайн). */
val ManropeFamily = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
    Font(R.font.manrope_extrabold, FontWeight.ExtraBold)
)

/** Финтех-типографика на базе Manrope: табличные цифры (tnum), чистая вертикальная ритмика и уверенная иерархия. */
private val BudgetTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 33.sp,
        lineHeight = 39.sp,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.6).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.4).sp,
        fontFeatureSettings = "tnum"
    ),
    titleLarge = TextStyle(
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp,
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

object Sheet {
    @Composable fun header(): Color {
        val a = LocalGlassAlpha.current
        return if (LocalAdaptiveDark.current) Color(0xFF1A1E36).copy(alpha = (a * 0.78f).coerceIn(0.20f, 0.78f))
        else Color.White.copy(alpha = a)
    }
    /** Полупрозрачное «жидкое стекло» (Liquid Glass) в спокойной индиго-лавандовой базе. */
    @Composable fun glass(): Color {
        val a = LocalGlassAlpha.current
        return if (LocalAdaptiveDark.current) Color(0xFF141729).copy(alpha = (a * 0.88f).coerceIn(0.52f, 0.88f))
        else Color.White.copy(alpha = a.coerceIn(0.70f, 0.92f))
    }
    @Composable fun border(): Color = if (LocalAdaptiveDark.current) Color(0x4DE0E7FF) else Color(0xD9FFFFFF)
    @Composable fun glassBorderBrush(): Brush {
        val calm = LocalUiStyle.current == "modern"
        return if (LocalAdaptiveDark.current) {
            if (calm) Brush.linearGradient(listOf(Color(0x45C7D2FE), Color(0x14A5B4FC), Color(0x2EE0E7FF)))
            else Brush.linearGradient(listOf(Color(0x73E0E7FF), Color(0x1AC7D2FE), Color(0x45A5B4FC)))
        } else {
            if (calm) Brush.linearGradient(listOf(Color(0xD9FFFFFF), Color(0x47C7D2FE), Color(0xA6FFFFFF)))
            else Brush.linearGradient(listOf(Color(0xFAFFFFFF), Color(0x59C7D2FE), Color(0xCCFFFFFF)))
        }
    }
    @Composable fun tone(t: Tone): Color {
        val a = LocalGlassAlpha.current
        return if (LocalAdaptiveDark.current) {
            val da = (a * 0.82f).coerceIn(0.24f, 0.82f)
            when (t) {
                Tone.NEUTRAL -> Color(0xFF171A2E).copy(alpha = da)
                Tone.INCOME -> Color(0xFF28285C).copy(alpha = da)
                Tone.EXPENSE -> Color(0xFF542032).copy(alpha = da)
                Tone.WARN -> Color(0xFF523C18).copy(alpha = da)
                Tone.SAVINGS -> Color(0xFF4A361A).copy(alpha = da)
            }
        } else {
            val la = a.coerceIn(0.60f, 0.90f)
            when (t) {
                Tone.NEUTRAL -> Color.White.copy(alpha = la)
                Tone.INCOME -> Color(0xFFDCE1FF).copy(alpha = la)
                Tone.EXPENSE -> Color(0xFFFCD6DF).copy(alpha = la)
                Tone.WARN -> Color(0xFFFEE9BE).copy(alpha = la)
                Tone.SAVINGS -> Color(0xFFFCE8C4).copy(alpha = la)
            }
        }
    }
}

object AppColors {
    @Composable fun income(): Color = if (LocalAdaptiveDark.current) Color(0xFFA5B4FC) else Color(0xFF4F46E5)
    @Composable fun expense(): Color = if (LocalAdaptiveDark.current) Color(0xFFFB7185) else Color(0xFFD63E5B)
    @Composable fun warning(): Color = if (LocalAdaptiveDark.current) Color(0xFFFBBF24) else Color(0xFFC4730A)
    @Composable fun savings(): Color = if (LocalAdaptiveDark.current) Color(0xFFF5B74F) else Color(0xFFB36D0E)
    @Composable fun accentBlue(): Color = if (LocalAdaptiveDark.current) Color(0x47282A52) else Color(0x66DCE1FF)

    /** Спокойный атмосферный индиго-лавандовый градиент фона. */
    @Composable fun ambientBackground(): Brush = if (LocalAdaptiveDark.current) {
        Brush.verticalGradient(listOf(Color(0xFF0E1024), Color(0xFF15122B), Color(0xFF0B0F1F)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFDDE3FF), Color(0xFFECE4FF), Color(0xFFDCEBFF)))
    }

    @Composable fun heroBrush(): Brush {
        val accent = LocalAccentTheme.current
        val dark = LocalAdaptiveDark.current
        return when (accent) {
            "calm_glass", "graphite" -> if (dark) Brush.linearGradient(
                listOf(Color(0xD4242C40), Color(0xCC1A2032), Color(0xD4121624))
            ) else Brush.linearGradient(
                listOf(Color(0xDE334059), Color(0xD6263147), Color(0xDE1D2538))
            )
            "violet" -> if (dark) Brush.linearGradient(
                listOf(Color(0xCF4C1D95), Color(0xC9371875), Color(0xD423104F))
            ) else Brush.linearGradient(
                listOf(Color(0xD97C3AED), Color(0xD45B21B6), Color(0xD943188A))
            )
            "ocean" -> if (dark) Brush.linearGradient(
                listOf(Color(0xCF1E3A8A), Color(0xC91A2F6E), Color(0xD4132048))
            ) else Brush.linearGradient(
                listOf(Color(0xD92563EB), Color(0xD41D4ED8), Color(0xD91E3A8A))
            )
            "rose" -> if (dark) Brush.linearGradient(
                listOf(Color(0xCF701A4F), Color(0xC9581641), Color(0xD43B102E))
            ) else Brush.linearGradient(
                listOf(Color(0xD9BE185D), Color(0xD49D174D), Color(0xD9701A4F))
            )
            "amber" -> if (dark) Brush.linearGradient(
                listOf(Color(0xCF6B3A10), Color(0xC9542D0E), Color(0xD43B1F0A))
            ) else Brush.linearGradient(
                listOf(Color(0xD9B45309), Color(0xD492400E), Color(0xD970300C))
            )
            // По умолчанию ("indigo"): фирменный Индиго и лаванда
            else -> if (dark) Brush.linearGradient(
                listOf(Color(0xCF3730A3), Color(0xC927236E), Color(0xD4191845))
            ) else Brush.linearGradient(
                listOf(Color(0xD94F46E5), Color(0xD43F38B8), Color(0xD92E2A85))
            )
        }
    }

    val chart: List<Color> = listOf(
        Color(0xFF6366F1), Color(0xFFE15B78), Color(0xFFF59E0B), Color(0xFFA78BFA),
        Color(0xFF38BDF8), Color(0xFFEC4899), Color(0xFF818CF8), Color(0xFFF97316),
        Color(0xFF60A5FA), Color(0xFFC084FC), Color(0xFFFB7185), Color(0xFF64748B)
    )
}

@Composable
fun BudgetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) {
        // Премиальный ночной индиго-графит (в стиле Linear / Arc)
        darkColorScheme(
            primary = Color(0xFF7C83FF),
            onPrimary = Color.White,
            primaryContainer = Color(0xFF252652),
            onPrimaryContainer = Color(0xFFE0E7FF),
            secondary = Color(0xFFA78BFA),
            onSecondary = Color(0xFF1A1033),
            secondaryContainer = Color(0xFF2B214A),
            onSecondaryContainer = Color(0xFFEDE9FE),
            tertiary = Color(0xFFF5B74F),
            onTertiary = Color(0xFF261704),
            tertiaryContainer = Color(0xFF3A2B12),
            onTertiaryContainer = Color(0xFFFEF3C7),
            background = Color(0xFF0C0E18),
            onBackground = Color(0xFFF8FAFC),
            surface = Color(0xFF141726),
            onSurface = Color(0xFFF8FAFC),
            surfaceVariant = Color(0xFF1E2236),
            onSurfaceVariant = Color(0xFFC7CEEA),
            surfaceContainer = Color(0xFF111422),
            outline = Color(0xFF313754),
            outlineVariant = Color(0xFF232842)
        )
    } else {
        // Воздушный жемчужно-лавандовый финтех с высоким контрастом
        lightColorScheme(
            primary = Color(0xFF4F46E5),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE6E8FF),
            onPrimaryContainer = Color(0xFF2E2785),
            secondary = Color(0xFF7C3AED),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFF0E9FF),
            onSecondaryContainer = Color(0xFF4C1D95),
            tertiary = Color(0xFFC4730A),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFEF5E2),
            onTertiaryContainer = Color(0xFF523205),
            background = Color(0xFFF2F3FA),
            onBackground = Color(0xFF0E1124),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF0E1124),
            surfaceVariant = Color(0xFFECEEF8),
            onSurfaceVariant = Color(0xFF3B4160),
            surfaceContainer = Color(0xFFF4F5FC),
            outline = Color(0xFFC8CDE2),
            outlineVariant = Color(0xFFE0E4F2)
        )
    }
    CompositionLocalProvider(LocalAdaptiveDark provides darkTheme) {
        MaterialTheme(colorScheme = scheme, typography = BudgetTypography, content = content)
    }
}

/**
 * Атмосферный многослойный фон «Aurora Mesh» с мягкими световыми пятнами под акцентную тему.
 * Сквозь него стеклянные карточки выглядят объёмно и живо без нагрузки на батарею.
 */
@Composable
fun AmbientAuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val dark = LocalAdaptiveDark.current
    val accent = LocalAccentTheme.current
    val baseBrush = AppColors.ambientBackground()
    val (orb1, orb2, orb3) = when (accent) {
        "violet" -> if (dark) Triple(Color(0x478B5CF6), Color(0x38EC4899), Color(0x2E6366F1))
            else Triple(Color(0x52C4B5FD), Color(0x42F9A8D4), Color(0x42A5B4FC))
        "ocean" -> if (dark) Triple(Color(0x423B82F6), Color(0x336366F1), Color(0x2E38BDF8))
            else Triple(Color(0x5293C5FD), Color(0x42A5B4FC), Color(0x42BAE6FD))
        "calm_glass", "graphite" -> if (dark) Triple(Color(0x3664748B), Color(0x2E6366F1), Color(0x2494A3B8))
            else Triple(Color(0x47CBD5E1), Color(0x3DC7D2FE), Color(0x3DE2E8F0))
        "rose" -> if (dark) Triple(Color(0x42EC4899), Color(0x33A855F7), Color(0x2BF472B6))
            else Triple(Color(0x4CF9A8D4), Color(0x42D8B4FE), Color(0x40FBCFE8))
        "amber" -> if (dark) Triple(Color(0x3DF59E0B), Color(0x33A855F7), Color(0x2B6366F1))
            else Triple(Color(0x4CFDE68A), Color(0x40DDD6FE), Color(0x40C7D2FE))
        // Фирменная палитра Индиго и лаванда (Linear / Arc)
        else -> if (dark) Triple(Color(0x456366F1), Color(0x38A855F7), Color(0x2B38BDF8))
            else Triple(Color(0x52A5B4FC), Color(0x47D8B4FE), Color(0x40BAE6FD))
    }

    Box(modifier.fillMaxSize().background(baseBrush)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb1, Color.Transparent),
                    center = Offset(w * 0.14f, h * 0.12f),
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = Offset(w * 0.14f, h * 0.12f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb2, Color.Transparent),
                    center = Offset(w * 0.88f, h * 0.34f),
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.88f, h * 0.34f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb3, Color.Transparent),
                    center = Offset(w * 0.25f, h * 0.82f),
                    radius = w * 0.68f
                ),
                radius = w * 0.68f,
                center = Offset(w * 0.25f, h * 0.82f)
            )
        }
        content()
    }
}
