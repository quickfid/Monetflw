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
import androidx.compose.ui.unit.dp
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
 * Чистые матовые поверхности без тяжёлых рамок в светлой теме и с мягкой тональной глубиной в тёмной.
 */
object Sheet {
    @Composable fun header(): Color = MaterialTheme.colorScheme.surface

    @Composable fun glass(): Color = MaterialTheme.colorScheme.surface

    @Composable fun inset(): Color = MaterialTheme.colorScheme.surfaceVariant

    @Composable fun border(): Color =
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (LocalAdaptiveDark.current) 0.72f else 0.50f)

    @Composable fun cardBorder(): androidx.compose.foundation.BorderStroke? =
        if (LocalAdaptiveDark.current) androidx.compose.foundation.BorderStroke(1.dp, border()) else null

    @Composable fun cardElevation(): androidx.compose.ui.unit.Dp =
        if (LocalAdaptiveDark.current) 0.dp else 1.5.dp

    @Composable fun glassBorderBrush(): Brush = SolidColor(border())

    /** Спокойные матовые карточки статуса: мягкий оттенок без «кислотности». */
    @Composable fun tone(t: Tone): Color =
        if (LocalAdaptiveDark.current) {
            when (t) {
                Tone.NEUTRAL -> MaterialTheme.colorScheme.surface
                Tone.INCOME -> Color(0xFF15231C)
                Tone.EXPENSE -> Color(0xFF241717)
                Tone.WARN -> Color(0xFF231D14)
                Tone.SAVINGS -> Color(0xFF151D26)
            }
        } else {
            when (t) {
                Tone.NEUTRAL -> Color(0xFFFFFFFF)
                Tone.INCOME -> Color(0xFFF3FAF6)
                Tone.EXPENSE -> Color(0xFFFDF5F4)
                Tone.WARN -> Color(0xFFFDF9F1)
                Tone.SAVINGS -> Color(0xFFF4F8FD)
            }
        }
}

private data class ThemeSpec(
    val id: String,
    // Light
    val bgLight: Color,
    val surfaceLight: Color,
    val insetLight: Color,
    val onBgLight: Color,
    val mutedLight: Color,
    val outlineLight: Color,
    val outlineVarLight: Color,
    val primaryLight: Color,
    val onPrimaryLight: Color,
    val primaryContLight: Color,
    val onPrimaryContLight: Color,
    val incomeLight: Color,
    val expenseLight: Color,
    val warnLight: Color,
    val savingsLight: Color,
    // Dark
    val bgDark: Color,
    val surfaceDark: Color,
    val insetDark: Color,
    val onBgDark: Color,
    val mutedDark: Color,
    val outlineDark: Color,
    val outlineVarDark: Color,
    val primaryDark: Color,
    val onPrimaryDark: Color,
    val primaryContDark: Color,
    val onPrimaryContDark: Color,
    val incomeDark: Color,
    val expenseDark: Color,
    val warnDark: Color,
    val savingsDark: Color
)

private val ScandiThemeSpec = ThemeSpec(
    id = "scandi",
    bgLight = Color(0xFFF4F5F7),
    surfaceLight = Color(0xFFFFFFFF),
    insetLight = Color(0xFFECEEF2),
    onBgLight = Color(0xFF14161A),
    mutedLight = Color(0xFF686D76),
    outlineLight = Color(0xFFC8CDD6),
    outlineVarLight = Color(0xFFE2E5EC),
    primaryLight = Color(0xFF1C2029),
    onPrimaryLight = Color.White,
    primaryContLight = Color(0xFFE6E9F0),
    onPrimaryContLight = Color(0xFF14161A),
    incomeLight = Color(0xFF168A53),
    expenseLight = Color(0xFFD9483B),
    warnLight = Color(0xFFC97A16),
    savingsLight = Color(0xFF2457B8),
    bgDark = Color(0xFF0E1014),
    surfaceDark = Color(0xFF181B22),
    insetDark = Color(0xFF222630),
    onBgDark = Color(0xFFF1F3F6),
    mutedDark = Color(0xFF9EA4B0),
    outlineDark = Color(0xFF3E4452),
    outlineVarDark = Color(0xFF2A2F3B),
    primaryDark = Color(0xFF75B3FF),
    onPrimaryDark = Color(0xFF0B1C36),
    primaryContDark = Color(0xFF1C2A42),
    onPrimaryContDark = Color(0xFFD6E7FF),
    incomeDark = Color(0xFF4CC38A),
    expenseDark = Color(0xFFF0675B),
    warnDark = Color(0xFFE8A849),
    savingsDark = Color(0xFF75B3FF)
)

private val SapphireThemeSpec = ThemeSpec(
    id = "sapphire",
    bgLight = Color(0xFFF2F4F8),
    surfaceLight = Color(0xFFFFFFFF),
    insetLight = Color(0xFFEEF1F6),
    onBgLight = Color(0xFF11141C),
    mutedLight = Color(0xFF656C7A),
    outlineLight = Color(0xFFC7CDD9),
    outlineVarLight = Color(0xFFE1E5EE),
    primaryLight = Color(0xFF2457D6),
    onPrimaryLight = Color.White,
    primaryContLight = Color(0xFFE4ECFC),
    onPrimaryContLight = Color(0xFF112D73),
    incomeLight = Color(0xFF168A53),
    expenseLight = Color(0xFFDF3F40),
    warnLight = Color(0xFFD48215),
    savingsLight = Color(0xFF2457D6),
    bgDark = Color(0xFF0E1117),
    surfaceDark = Color(0xFF171B24),
    insetDark = Color(0xFF212734),
    onBgDark = Color(0xFFF0F3F8),
    mutedDark = Color(0xFF9DA5B4),
    outlineDark = Color(0xFF3C4456),
    outlineVarDark = Color(0xFF293040),
    primaryDark = Color(0xFF5E8FF7),
    onPrimaryDark = Color(0xFF0A1B40),
    primaryContDark = Color(0xFF1A2A4B),
    onPrimaryContDark = Color(0xFFD6E4FF),
    incomeDark = Color(0xFF49C58F),
    expenseDark = Color(0xFFF26465),
    warnDark = Color(0xFFEBAB4C),
    savingsDark = Color(0xFF6B9CF8)
)

private val MinimalThemeSpec = ThemeSpec(
    id = "minimal",
    bgLight = Color(0xFFF7F5F2),
    surfaceLight = Color(0xFFFFFFFF),
    insetLight = Color(0xFFF0EDE8),
    onBgLight = Color(0xFF1C1A18),
    mutedLight = Color(0xFF706B65),
    outlineLight = Color(0xFFD2CCC4),
    outlineVarLight = Color(0xFFE7E2DA),
    primaryLight = Color(0xFF2B2724),
    onPrimaryLight = Color.White,
    primaryContLight = Color(0xFFEFE9E2),
    onPrimaryContLight = Color(0xFF2B2724),
    incomeLight = Color(0xFF188652),
    expenseLight = Color(0xFFD64545),
    warnLight = Color(0xFFC4761C),
    savingsLight = Color(0xFF3A5C8C),
    bgDark = Color(0xFF121110),
    surfaceDark = Color(0xFF1C1B19),
    insetDark = Color(0xFF262421),
    onBgDark = Color(0xFFF4F1EC),
    mutedDark = Color(0xFFA8A29A),
    outlineDark = Color(0xFF45413C),
    outlineVarDark = Color(0xFF302D29),
    primaryDark = Color(0xFFE8B268),
    onPrimaryDark = Color(0xFF241806),
    primaryContDark = Color(0xFF362A1B),
    onPrimaryContDark = Color(0xFFFAE6C8),
    incomeDark = Color(0xFF4DC38A),
    expenseDark = Color(0xFFEF6666),
    warnDark = Color(0xFFE8A64A),
    savingsDark = Color(0xFF78A9E6)
)

private val LocalThemeSpec = compositionLocalOf { ScandiThemeSpec }

fun resolveThemeKey(raw: String): String = when (raw) {
    "sapphire", "cobalt", "ocean" -> "sapphire"
    "minimal", "terracotta", "amber" -> "minimal"
    else -> "scandi"
}

object AppColors {
    @Composable fun income(): Color =
        if (LocalAdaptiveDark.current) LocalThemeSpec.current.incomeDark else LocalThemeSpec.current.incomeLight

    @Composable fun expense(): Color =
        if (LocalAdaptiveDark.current) LocalThemeSpec.current.expenseDark else LocalThemeSpec.current.expenseLight

    @Composable fun warning(): Color =
        if (LocalAdaptiveDark.current) LocalThemeSpec.current.warnDark else LocalThemeSpec.current.warnLight

    @Composable fun savings(): Color =
        if (LocalAdaptiveDark.current) LocalThemeSpec.current.savingsDark else LocalThemeSpec.current.savingsLight

    @Composable fun accentBlue(): Color = MaterialTheme.colorScheme.surfaceVariant

    @Composable fun ambientBackground(): Brush = SolidColor(MaterialTheme.colorScheme.background)

    @Composable fun heroBrush(): Brush = heroGradient()

    /** Непрозрачный базовый цвет Hero-карты (воздушный светлый в дневной теме и спокойный тёмный в ночной). */
    @Composable fun heroBaseColor(): Color {
        val dark = LocalAdaptiveDark.current
        if (!dark) return Color(0xFFFFFFFF)
        return when (LocalThemeSpec.current.id) {
            "sapphire" -> Color(0xFF151C2C)
            "minimal" -> Color(0xFF1C1A18)
            else -> Color(0xFF181B22)
        }
    }

    /** Деликатный градиент Hero-карты: лёгкий оттеночный светлый фон днём, мягкая глубина ночью. */
    @Composable fun heroGradient(): Brush {
        val dark = LocalAdaptiveDark.current
        val id = LocalThemeSpec.current.id
        val colors = if (dark) {
            when (id) {
                "sapphire" -> listOf(Color(0xFF172033), Color(0xFF131A29))
                "minimal" -> listOf(Color(0xFF1F1D1A), Color(0xFF1A1816))
                else -> listOf(Color(0xFF1A1E27), Color(0xFF161922))
            }
        } else {
            when (id) {
                "sapphire" -> listOf(Color(0xFFFFFFFF), Color(0xFFF1F5FF))
                "minimal" -> listOf(Color(0xFFFFFFFF), Color(0xFFFAF5EE))
                else -> listOf(Color(0xFFFFFFFF), Color(0xFFF5F7FB))
            }
        }
        return Brush.linearGradient(colors = colors)
    }

    /** Акцентный цвет линии графика и ключевых подписей на Hero-карте. */
    @Composable fun heroAccent(): Color {
        val dark = LocalAdaptiveDark.current
        val id = LocalThemeSpec.current.id
        return if (dark) {
            when (id) {
                "sapphire" -> Color(0xFF7CC4FF)
                "minimal" -> Color(0xFFEBB76C)
                else -> Color(0xFF75B3FF)
            }
        } else {
            when (id) {
                "sapphire" -> Color(0xFF2457D6)
                "minimal" -> Color(0xFFB87628)
                else -> Color(0xFF2B5FD9)
            }
        }
    }

    /** Непрозрачный базовый цвет карты вкладов (убирает артефакт тени Surface). */
    @Composable fun savingsCardBaseColor(): Color = Color(0xFF193860)

    /** Градиентная карта для сводки вкладов и накоплений. */
    @Composable fun savingsCardGradient(): Brush {
        val dark = LocalAdaptiveDark.current
        val colors = if (dark) listOf(Color(0xFF162842), Color(0xFF1E3A5F))
        else listOf(Color(0xFF193860), Color(0xFF275894))
        return Brush.linearGradient(colors = colors)
    }

    /** Мягкая подложка для карточки ожидаемой премии. */
    @Composable fun bonusCardGradient(): Brush {
        val dark = LocalAdaptiveDark.current
        val colors = if (dark) listOf(Color(0xFF1A2433), Color(0xFF212E42))
        else listOf(Color(0xFFF0F4FC), Color(0xFFE6EEFA))
        return Brush.linearGradient(colors = colors)
    }

    /** Спокойная финтех-палитра для графиков категорий. */
    val chart: List<Color> = listOf(
        Color(0xFF163326), // Хвойный
        Color(0xFF2457D6), // Сапфир
        Color(0xFF168A53), // Изумруд
        Color(0xFFC97A16), // Янтарь
        Color(0xFFD9483B), // Коралл
        Color(0xFF1B7A6E), // Морская волна
        Color(0xFF6B5CE7), // Индиго
        Color(0xFF4B6B8A), // Сталь
        Color(0xFFA85432), // Терракота
        Color(0xFF8C3B5A), // Слива
        Color(0xFFB38B3A), // Латунь
        Color(0xFF666C68)  // Графит
    )
}

@Composable
fun BudgetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentTheme: String = "scandi",
    content: @Composable () -> Unit
) {
    val spec = when (resolveThemeKey(accentTheme)) {
        "sapphire" -> SapphireThemeSpec
        "minimal" -> MinimalThemeSpec
        else -> ScandiThemeSpec
    }

    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = spec.primaryDark,
            onPrimary = spec.onPrimaryDark,
            primaryContainer = spec.primaryContDark,
            onPrimaryContainer = spec.onPrimaryContDark,
            secondary = spec.incomeDark,
            onSecondary = Color(0xFF0A2115),
            secondaryContainer = Color(0xFF182C22),
            onSecondaryContainer = Color(0xFFCDEEE0),
            tertiary = spec.warnDark,
            onTertiary = Color(0xFF281804),
            tertiaryContainer = Color(0xFF302413),
            onTertiaryContainer = Color(0xFFFAE4BE),
            error = spec.expenseDark,
            onError = Color.White,
            background = spec.bgDark,
            onBackground = spec.onBgDark,
            surface = spec.surfaceDark,
            onSurface = spec.onBgDark,
            surfaceVariant = spec.insetDark,
            onSurfaceVariant = spec.mutedDark,
            surfaceContainer = spec.surfaceDark,
            outline = spec.outlineDark,
            outlineVariant = spec.outlineVarDark
        )
    } else {
        lightColorScheme(
            primary = spec.primaryLight,
            onPrimary = spec.onPrimaryLight,
            primaryContainer = spec.primaryContLight,
            onPrimaryContainer = spec.onPrimaryContLight,
            secondary = spec.incomeLight,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE5F4EC),
            onSecondaryContainer = Color(0xFF0F442A),
            tertiary = spec.warnLight,
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFBF1E1),
            onTertiaryContainer = Color(0xFF573206),
            error = spec.expenseLight,
            onError = Color.White,
            background = spec.bgLight,
            onBackground = spec.onBgLight,
            surface = spec.surfaceLight,
            onSurface = spec.onBgLight,
            surfaceVariant = spec.insetLight,
            onSurfaceVariant = spec.mutedLight,
            surfaceContainer = spec.insetLight,
            outline = spec.outlineLight,
            outlineVariant = spec.outlineVarLight
        )
    }
    CompositionLocalProvider(
        LocalAdaptiveDark provides darkTheme,
        LocalThemeSpec provides spec
    ) {
        MaterialTheme(colorScheme = scheme, typography = BudgetTypography, content = content)
    }
}

/** Чистый матовый фон приложения. */
@Composable
fun AmbientAuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        content()
    }
}
