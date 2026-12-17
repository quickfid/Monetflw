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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val LocalGlassAlpha = compositionLocalOf { 0.40f }
val LocalAccentTheme = compositionLocalOf { "teal" }
val LocalUiStyle = compositionLocalOf { "modern" }
val LocalAdaptiveDark = compositionLocalOf { false }

/** Финтех-типографика: табличные цифры (tnum), чистая вертикальная ритмика и уверенная иерархия. */
private val BudgetTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.6).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp,
        fontFeatureSettings = "tnum"
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.25).sp,
        fontFeatureSettings = "tnum"
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.15).sp,
        fontFeatureSettings = "tnum"
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp,
        fontFeatureSettings = "tnum"
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.5.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.05.sp,
        fontFeatureSettings = "tnum"
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum"
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.15.sp,
        fontFeatureSettings = "tnum"
    )
)

enum class Tone { NEUTRAL, INCOME, EXPENSE, WARN, SAVINGS }

object Sheet {
    @Composable fun header(): Color {
        val a = LocalGlassAlpha.current
        return if (LocalAdaptiveDark.current) Color(0xFF223631).copy(alpha = (a * 0.75f).coerceIn(0.18f, 0.75f))
        else Color.White.copy(alpha = a)
    }
    /** Настоящее полупрозрачное «жидкое стекло» (Apple Liquid Glass) с повышенным контрастом текста на фото-обоях. */
    @Composable fun glass(): Color {
        val a = LocalGlassAlpha.current
        return if (LocalAdaptiveDark.current) Color(0xFF101C24).copy(alpha = (a * 0.88f).coerceIn(0.50f, 0.88f))
        else Color.White.copy(alpha = a.coerceIn(0.68f, 0.92f))
    }
    @Composable fun border(): Color = if (LocalAdaptiveDark.current) Color(0x4DFFFFFF) else Color(0xD9FFFFFF)
    @Composable fun glassBorderBrush(): Brush {
        val calm = LocalUiStyle.current == "modern"
        return if (LocalAdaptiveDark.current) {
            if (calm) Brush.linearGradient(listOf(Color(0x40FFFFFF), Color(0x14FFFFFF), Color(0x2BFFFFFF)))
            else Brush.linearGradient(listOf(Color(0x73FFFFFF), Color(0x1AFFFFFF), Color(0x45FFFFFF)))
        } else {
            if (calm) Brush.linearGradient(listOf(Color(0xD9FFFFFF), Color(0x47FFFFFF), Color(0xA6FFFFFF)))
            else Brush.linearGradient(listOf(Color(0xFAFFFFFF), Color(0x59FFFFFF), Color(0xCCFFFFFF)))
        }
    }
    @Composable fun tone(t: Tone): Color {
        val a = LocalGlassAlpha.current
        return if (LocalAdaptiveDark.current) {
            val da = (a * 0.80f).coerceIn(0.22f, 0.80f)
            when (t) {
                Tone.NEUTRAL -> Color(0xFF14222A).copy(alpha = da)
                Tone.INCOME -> Color(0xFF124735).copy(alpha = da)
                Tone.EXPENSE -> Color(0xFF5C2229).copy(alpha = da)
                Tone.WARN -> Color(0xFF594316).copy(alpha = da)
                Tone.SAVINGS -> Color(0xFF543D14).copy(alpha = da)
            }
        } else {
            val la = a.coerceIn(0.58f, 0.90f)
            when (t) {
                Tone.NEUTRAL -> Color.White.copy(alpha = la)
                Tone.INCOME -> Color(0xFFC2F5DC).copy(alpha = la)
                Tone.EXPENSE -> Color(0xFFFCD2D2).copy(alpha = la)
                Tone.WARN -> Color(0xFFFEE9B5).copy(alpha = la)
                Tone.SAVINGS -> Color(0xFFFDE9BA).copy(alpha = la)
            }
        }
    }
}

object AppColors {
    @Composable fun income(): Color = if (LocalAdaptiveDark.current) Color(0xFF34D399) else Color(0xFF0A7547)
    @Composable fun expense(): Color = if (LocalAdaptiveDark.current) Color(0xFFF87171) else Color(0xFFC93D3B)
    @Composable fun warning(): Color = if (LocalAdaptiveDark.current) Color(0xFFFBBF24) else Color(0xFFB46909)
    @Composable fun savings(): Color = if (LocalAdaptiveDark.current) Color(0xFFF59E0B) else Color(0xFFA86F0D)
    @Composable fun accentBlue(): Color = if (LocalAdaptiveDark.current) Color(0x471B3B4D) else Color(0x66CBE8FA)

    /** Насыщенный атмосферный градиент фона, сквозь который ярко просвечивают прозрачные стеклянные карточки. */
    @Composable fun ambientBackground(): Brush = if (LocalAdaptiveDark.current) {
        Brush.verticalGradient(listOf(Color(0xFF0A2433), Color(0xFF0D2824), Color(0xFF0B1C2B)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFAADDFB), Color(0xFFC8EFE9), Color(0xFFBADAFB)))
    }

    @Composable fun heroBrush(): Brush {
        val accent = LocalAccentTheme.current
        val dark = LocalAdaptiveDark.current
        return when (accent) {
            "calm_glass" -> if (dark) Brush.linearGradient(listOf(Color(0xC218232A), Color(0xC2121B21)))
                else Brush.linearGradient(listOf(Color(0xD4253842), Color(0xD41B2B33)))
            "emerald" -> if (dark) Brush.linearGradient(listOf(Color(0xB30E4D36), Color(0xB30A3828)))
                else Brush.linearGradient(listOf(Color(0xCC0F724C), Color(0xCC0B563B)))
            "indigo" -> if (dark) Brush.linearGradient(listOf(Color(0xB32A2D6B), Color(0xB31D2252)))
                else Brush.linearGradient(listOf(Color(0xCC3B41A4), Color(0xCC2A2F82)))
            "graphite" -> if (dark) Brush.linearGradient(listOf(Color(0xBD222A33), Color(0xBD161C24)))
                else Brush.linearGradient(listOf(Color(0xCC2A3642), Color(0xCC1B2430)))
            else -> if (dark) Brush.linearGradient(listOf(Color(0xB31B4D42), Color(0xB312394A)))
                else Brush.linearGradient(listOf(Color(0xCC166373), Color(0xCC0F506B)))
        }
    }

    val chart: List<Color> = listOf(
        Color(0xFF1B6B7A), Color(0xFFDC5B57), Color(0xFFF59E0B), Color(0xFF34D399),
        Color(0xFF7C6EE6), Color(0xFF3B82F6), Color(0xFFEC4899), Color(0xFF14B8A6),
        Color(0xFFF97316), Color(0xFF6366F1), Color(0xFF84CC16), Color(0xFF64748B)
    )
}

@Composable
fun BudgetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) {
        // Премиальный тёмный (высокий контраст, мягкий вторичный текст Slate-300)
        darkColorScheme(
            primary = Color(0xFF199464),
            onPrimary = Color.White,
            primaryContainer = Color(0xFF16382C),
            onPrimaryContainer = Color.White,
            secondary = Color(0xFF3B82F6),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFF1A2B3D),
            onSecondaryContainer = Color.White,
            tertiary = Color(0xFFF59E0B),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFF382910),
            onTertiaryContainer = Color.White,
            background = Color(0xFF0E1412),
            onBackground = Color(0xFFF8FAFC),
            surface = Color(0xFF17201D),
            onSurface = Color(0xFFF8FAFC),
            surfaceVariant = Color(0xFF212E2A),
            onSurfaceVariant = Color(0xFFCBD5E1),
            surfaceContainer = Color(0xFF151E1B),
            outline = Color(0xFF334740),
            outlineVariant = Color(0xFF263630)
        )
    } else {
        // Современный финтех (чистый светлый + высокий WCAG AA контраст)
        lightColorScheme(
            primary = Color(0xFF0E4D5D),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE2F1F4),
            onPrimaryContainer = Color(0xFF0E3C46),
            secondary = Color(0xFF0A6E43),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE6F6EE),
            onSecondaryContainer = Color(0xFF0D4A2E),
            tertiary = Color(0xFFB47409),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFEF6E4),
            onTertiaryContainer = Color(0xFF523605),
            background = Color(0xFFECF1F7),
            onBackground = Color(0xFF0B141C),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF0B141C),
            surfaceVariant = Color(0xFFEDF1F7),
            onSurfaceVariant = Color(0xFF334155),
            surfaceContainer = Color(0xFFF1F5F9),
            outline = Color(0xFFCBD5E1),
            outlineVariant = Color(0xFFE2E8F0)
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
        "emerald" -> if (dark) Triple(Color(0x3D10B981), Color(0x330EA5E9), Color(0x2B34D399))
            else Triple(Color(0x526EE7B7), Color(0x477DD3FC), Color(0x40A7F3D0))
        "indigo" -> if (dark) Triple(Color(0x426366F1), Color(0x33EC4899), Color(0x2B38BDF8))
            else Triple(Color(0x4CA5B4FC), Color(0x40F9A8D4), Color(0x4293C5FD))
        "graphite" -> if (dark) Triple(Color(0x3364748B), Color(0x2938BDF8), Color(0x2494A3B8))
            else Triple(Color(0x47CBD5E1), Color(0x3DBAE6FD), Color(0x3DE2E8F0))
        "calm_glass" -> if (dark) Triple(Color(0x332DD4BF), Color(0x293B82F6), Color(0x2464748B))
            else Triple(Color(0x4799F6E4), Color(0x40BAE6FD), Color(0x3DD1FAE5))
        else -> if (dark) Triple(Color(0x3D14B8A6), Color(0x333B82F6), Color(0x2BF59E0B))
            else Triple(Color(0x525EEAD4), Color(0x4793C5FD), Color(0x3DFDE68A))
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
