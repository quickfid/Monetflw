package ru.familybudget.app

import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import ru.familybudget.app.logic.Badge
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.Plans
import ru.familybudget.app.ui.AmbientAuroraBackground
import ru.familybudget.app.ui.AppUpdateDialog
import ru.familybudget.app.ui.BudgetTheme
import ru.familybudget.app.ui.DepositsPage
import ru.familybudget.app.ui.ExportDialog
import ru.familybudget.app.ui.FixedPaymentsDialog
import ru.familybudget.app.ui.FloatingBottomNavBar
import ru.familybudget.app.ui.HomeScreen
import ru.familybudget.app.ui.LocalAccentTheme
import ru.familybudget.app.ui.LocalGlassAlpha
import ru.familybudget.app.ui.LocalUiStyle
import ru.familybudget.app.ui.MonthSetupScreen
import ru.familybudget.app.ui.MonthlyBonusDialog
import ru.familybudget.app.ui.MonthlyGoalsPromptDialog
import ru.familybudget.app.ui.OnboardingScreen
import ru.familybudget.app.ui.OperationEditor
import ru.familybudget.app.ui.OperationsScreen
import ru.familybudget.app.ui.PlanEditor
import ru.familybudget.app.ui.PlanScreen
import ru.familybudget.app.ui.SettingsScreen
import ru.familybudget.app.ui.TrophyToastBanner
import java.time.YearMonth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // Если суммы скрыты, закрываем окно от скриншотов и превью в списке последних приложений.
            val appSettings by FamilyBudgetApp.settingsStore(applicationContext).flow.collectAsState()
            val hideAmounts = appSettings.hideAmounts
            LaunchedEffect(hideAmounts) {
                if (hideAmounts) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            BudgetApp()
        }
    }

    override fun onResume() {
        super.onResume()
        ViewModelProvider(this)[BudgetViewModel::class.java].syncOnForeground()
    }

    override fun onStop() {
        super.onStop()
        ViewModelProvider(this)[BudgetViewModel::class.java].syncOnBackground()
    }
}

@Composable
private fun BudgetApp() {
    val vm: BudgetViewModel = viewModel()
    val tab = vm.selectedTab
    val snackbarHostState = remember { SnackbarHostState() }
    val editing = vm.editing
    val settings by vm.settings.collectAsState()
    val view = LocalView.current

    val systemDark = isSystemInDarkTheme()
    var wallpaperLightBg by remember { mutableStateOf<Boolean?>(null) }

    DisposableEffect(settings.wallpaperBackground, view) {
        if (!settings.wallpaperBackground || Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) {
            wallpaperLightBg = null
            onDispose {}
        } else {
            val wm = android.app.WallpaperManager.getInstance(view.context.applicationContext)
            fun evaluate(colors: android.app.WallpaperColors?): Boolean? {
                if (colors == null) return null
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val hints = colors.colorHints
                    if ((hints and android.app.WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0) return true
                    if ((hints and android.app.WallpaperColors.HINT_SUPPORTS_DARK_THEME) != 0) return false
                }
                val lum = androidx.core.graphics.ColorUtils.calculateLuminance(colors.primaryColor.toArgb())
                return lum > 0.52
            }
            wallpaperLightBg = try {
                evaluate(wm.getWallpaperColors(android.app.WallpaperManager.FLAG_SYSTEM))
            } catch (_: Exception) {
                null
            }
            val listener = android.app.WallpaperManager.OnColorsChangedListener { colors, which ->
                if ((which and android.app.WallpaperManager.FLAG_SYSTEM) != 0) {
                    wallpaperLightBg = evaluate(colors)
                }
            }
            try {
                wm.addOnColorsChangedListener(listener, android.os.Handler(android.os.Looper.getMainLooper()))
            } catch (_: Exception) {
                // Игнорируем на прошивках с ограничениями
            }
            onDispose {
                try {
                    wm.removeOnColorsChangedListener(listener)
                } catch (_: Exception) {}
            }
        }
    }

    // Если включён фон-обои, шрифты и стекло автоматически подстраиваются под реальную яркость обоев
    val isDarkTheme = if (settings.wallpaperBackground && wallpaperLightBg != null) {
        wallpaperLightBg == false
    } else {
        systemDark
    }

    LaunchedEffect(settings.wallpaperBackground, settings.blurRadius, isDarkTheme) {
        val activity = view.context as? ComponentActivity ?: return@LaunchedEffect
        val window = activity.window ?: return@LaunchedEffect
        androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !isDarkTheme
            isAppearanceLightNavigationBars = !isDarkTheme
        }
        if (settings.wallpaperBackground) {
            window.setFormat(PixelFormat.TRANSLUCENT)
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                val attrs = window.attributes
                attrs.blurBehindRadius = settings.blurRadius
                window.attributes = attrs
            }
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                val attrs = window.attributes
                attrs.blurBehindRadius = 0
                window.attributes = attrs
            }
            window.setFormat(PixelFormat.OPAQUE)
            window.setBackgroundDrawable(
                ColorDrawable(if (isDarkTheme) 0xFF0D0D0C.toInt() else 0xFFE7E4DC.toInt())
            )
        }
    }

    LaunchedEffect(Unit) { vm.checkForUpdate(silent = true) }

    LaunchedEffect(vm.message) {
        if (vm.message.isNotBlank()) {
            snackbarHostState.showSnackbar(vm.message)
            vm.clearMessage()
        }
    }

    BudgetTheme(darkTheme = isDarkTheme, accentTheme = settings.accentTheme) {
        CompositionLocalProvider(
            LocalGlassAlpha provides settings.glassOpacity,
            LocalAccentTheme provides settings.accentTheme,
            LocalUiStyle provides settings.uiStyle,
            ru.familybudget.app.ui.LocalWallpaperMode provides settings.wallpaperBackground,
            LocalContentColor provides MaterialTheme.colorScheme.onBackground
        ) {
            val planMonth = vm.planEditing
            val opsNow by vm.operations.collectAsState()
            val categoriesNow by vm.categories.collectAsState()
            val plansNow by vm.plans.collectAsState()
            val todayDate by vm.today.collectAsState()
            val nowMonth = remember(todayDate) { YearMonth.from(todayDate) }
            val gameNow by vm.gameState.collectAsState()

            // Всплывающее уведомление «Трофей получен!» — только при фактическом новом получении
            val unlockedNow = remember(gameNow) { gameNow.badges.filter { it.unlocked } }
            var badgesInitialized by remember { mutableStateOf(false) }
            var trophyToast by remember { mutableStateOf<Badge?>(null) }
            LaunchedEffect(unlockedNow) {
                val currentTitles = unlockedNow.map { it.title }.toSet()
                if (currentTitles.isEmpty()) return@LaunchedEffect
                val persisted = settings.seenBadges
                if (!badgesInitialized && persisted.isEmpty()) {
                    // Первый запуск после обновления: тихо запоминаем уже полученные трофеи без спама
                    badgesInitialized = true
                    vm.markBadgesSeen(currentTitles)
                    return@LaunchedEffect
                }
                badgesInitialized = true
                val newlyUnlocked = unlockedNow.firstOrNull { it.title !in persisted }
                if (newlyUnlocked != null) {
                    vm.markBadgesSeen(currentTitles)
                    trophyToast = newlyUnlocked
                }
            }
            LaunchedEffect(trophyToast) {
                if (trophyToast != null) {
                    delay(3500)
                    trophyToast = null
                }
            }

            val setupMonth = vm.monthSetupYm
            val inSetupWindow = remember(todayDate) { Plans.suggestedSetupMonth(todayDate) != null }
            val setupDoneForNow = settings.monthSetupDoneYm == nowMonth.toString()
            val askMonthlyGoals = settings.onboarded && !inSetupWindow && !setupDoneForNow &&
                settings.fixedPromptYm != nowMonth.toString() && !Plans.hasPlan(plansNow, nowMonth)
            val askFixed = settings.onboarded && !inSetupWindow && !setupDoneForNow &&
                !askMonthlyGoals && settings.fixedPromptYm != nowMonth.toString() &&
                categoriesNow.any { !it.isIncome && Fmt.isBill(it.name) }
            val askMonthlyBonus = settings.onboarded && !inSetupWindow && !setupDoneForNow &&
                !askMonthlyGoals && !askFixed && settings.bonusPromptYm != nowMonth.toString()

            if (askMonthlyBonus) {
                MonthlyBonusDialog(vm, nowMonth, settings, opsNow, plansNow)
            }
            ExportDialog(vm)

            val screenKey = when {
                !settings.onboarded -> 0
                setupMonth != null -> 4
                planMonth != null -> 1
                editing != null -> 2
                else -> 3
            }

            AnimatedContent(
                targetState = screenKey,
                transitionSpec = {
                    (fadeIn(tween(240, easing = FastOutSlowInEasing)) + slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 28 }) togetherWith
                        (fadeOut(tween(180, easing = FastOutSlowInEasing)) + slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { -it / 32 })
                },
                label = "rootScreen"
            ) { screen ->
                when (screen) {
                    0 -> OnboardingScreen(vm)
                    4 -> setupMonth?.let { MonthSetupScreen(vm, it) }
                    1 -> planMonth?.let { PlanEditor(vm, it) }
                    2 -> editing?.let { OperationEditor(vm, it) }
                    else -> {
                        BackHandler(enabled = tab != 0) { vm.selectTab(0) }
                        val shellContent: @Composable BoxScope.() -> Unit = {
                            Scaffold(
                                containerColor = Color.Transparent,
                                snackbarHost = { SnackbarHost(snackbarHostState) },
                                bottomBar = {
                                    FloatingBottomNavBar(
                                        selectedTab = tab,
                                        isDarkTheme = isDarkTheme,
                                        onSelect = { vm.selectTab(it) },
                                        onQuickAdd = { vm.startNew() }
                                    )
                                }
                            ) { padding ->
                                AnimatedContent(
                                    targetState = tab,
                                    transitionSpec = {
                                        fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                                            fadeOut(tween(110, easing = FastOutSlowInEasing))
                                    },
                                    label = "mainTab"
                                ) { currentTab ->
                                    when (currentTab) {
                                        0 -> HomeScreen(vm, padding)
                                        1 -> PlanScreen(vm, padding)
                                        2 -> OperationsScreen(vm, padding)
                                        3 -> DepositsPage(vm, padding)
                                        else -> SettingsScreen(vm, padding)
                                    }
                                }
                            }
                            if (askMonthlyGoals) {
                                MonthlyGoalsPromptDialog(vm, nowMonth)
                            } else if (askFixed) {
                                FixedPaymentsDialog(vm, nowMonth)
                            }
                            vm.updateInfo?.let { upd -> AppUpdateDialog(vm, upd) }
                            TrophyToastBanner(trophyToast = trophyToast, onDismiss = { trophyToast = null })
                        }
                        if (settings.wallpaperBackground) {
                            Box(
                                Modifier.fillMaxSize().background(
                                    if (isDarkTheme) Color.Black.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.28f)
                                ),
                                content = shellContent
                            )
                        } else {
                            AmbientAuroraBackground(content = shellContent)
                        }
                    }
                }
            }
        }
    }
}
