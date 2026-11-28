package ru.familybudget.app

import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.delay
import ru.familybudget.app.logic.Badge
import ru.familybudget.app.logic.Game
import ru.familybudget.app.logic.TrophyTier
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.familybudget.app.ui.AppColors
import ru.familybudget.app.ui.AppIcons
import ru.familybudget.app.ui.BudgetTheme
import ru.familybudget.app.ui.Sheet
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.ui.ExportDialog
import ru.familybudget.app.ui.FixedPaymentsDialog
import ru.familybudget.app.ui.HomeScreen
import ru.familybudget.app.ui.OnboardingScreen
import ru.familybudget.app.ui.PlanEditor
import ru.familybudget.app.ui.PlanScreen
import ru.familybudget.app.ui.OperationEditor
import ru.familybudget.app.ui.OperationsScreen
import ru.familybudget.app.ui.SettingsScreen
import ru.familybudget.app.ui.DepositsPage
import ru.familybudget.app.ui.bouncyClickable

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BudgetTheme { BudgetApp() }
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

private class Tab(val title: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("Главная", AppIcons.Home),
    Tab("План", AppIcons.Plan),
    Tab("Траты", AppIcons.Expenses),
    Tab("Накопления", AppIcons.Savings),
    Tab("Ещё", AppIcons.More)
)

@Composable
private fun BudgetApp() {
    val vm: BudgetViewModel = viewModel()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val editing = vm.editing
    val settings by vm.settings.collectAsState()
    val view = LocalView.current

    val isDarkTheme = isSystemInDarkTheme()
    LaunchedEffect(settings.wallpaperBackground, settings.blurRadius, isDarkTheme) {
        val activity = view.context as? ComponentActivity ?: return@LaunchedEffect
        val window = activity.window ?: return@LaunchedEffect
        window.setFormat(PixelFormat.TRANSLUCENT)
        if (settings.wallpaperBackground) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                val attrs = window.attributes
                attrs.blurBehindRadius = settings.blurRadius
                window.attributes = attrs
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                val attrs = window.attributes
                attrs.blurBehindRadius = 0
                window.attributes = attrs
            }
            window.setBackgroundDrawable(
                ColorDrawable(if (isDarkTheme) 0xFF0A1216.toInt() else 0xFFEAF4F8.toInt())
            )
        }
    }

    LaunchedEffect(Unit) {
        vm.checkForUpdate(silent = true)
    }

    LaunchedEffect(vm.message) {
        if (vm.message.isNotBlank()) {
            snackbarHostState.showSnackbar(vm.message)
            vm.clearMessage()
        }
    }

    val planMonth = vm.planEditing
    val opsNow by vm.operations.collectAsState()
    val mandatoryNow by vm.mandatory.collectAsState()
    val categoriesNow by vm.categories.collectAsState()
    val plansNow by vm.plans.collectAsState()
    val nowMonth = remember { YearMonth.now() }

    // Всплывающее уведомление «Трофей получен!» в стиле PS5 — только при фактическом новом получении
    val unlockedNow = remember(opsNow, plansNow, mandatoryNow) {
        Game.compute(opsNow, plansNow, mandatoryNow, LocalDate.now()).badges.filter { it.unlocked }
    }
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
            delay(3500)
            if (trophyToast?.title == newlyUnlocked.title) trophyToast = null
        }
    }
    val askMonthlyGoals = settings.onboarded && settings.fixedPromptYm != nowMonth.toString() &&
        !ru.familybudget.app.logic.Plans.hasPlan(plansNow, nowMonth)
    val askFixed = settings.onboarded && !askMonthlyGoals && settings.fixedPromptYm != nowMonth.toString() &&
        categoriesNow.any { !it.isIncome && Fmt.isBill(it.name) }
    val todayDate = remember { LocalDate.now() }
    val askMonthlyBonus = settings.onboarded && !askMonthlyGoals && !askFixed &&
        settings.bonusPromptYm != nowMonth.toString() &&
        (settings.bonusPromptYm.isBlank() || todayDate.dayOfMonth == 1)

    if (askMonthlyBonus) {
        var bonusText by remember(nowMonth) { mutableStateOf("") }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { vm.submitMonthlyBonus(nowMonth, 0L) },
            title = { Text("Ежемесячная премия") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Начался новый месяц (${Fmt.monthTitle(nowMonth)}). Введите сумму премии за прошлый месяц — она сразу запишется в доходы.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    ru.familybudget.app.ui.MoneyField(
                        value = bonusText,
                        onChange = { bonusText = it },
                        label = "Сумма премии, ${settings.currency}"
                    )
                }
            },
            confirmButton = {
                androidx.compose.material3.Button(
                    onClick = {
                        val cents = Fmt.parseCents(bonusText) ?: 0L
                        vm.submitMonthlyBonus(nowMonth, cents)
                    }
                ) { Text("Записать") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { vm.submitMonthlyBonus(nowMonth, 0L) }
                ) { Text("Без премии") }
            }
        )
    }
    ExportDialog(vm)

    val screenKey = when {
        !settings.onboarded -> 0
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
            1 -> planMonth?.let { PlanEditor(vm, it) }
            2 -> editing?.let { OperationEditor(vm, it) }
            else -> {
                val isDark = isSystemInDarkTheme()
    val bgModifier = if (settings.wallpaperBackground) {
        Modifier.fillMaxSize().background(
            if (isDark) Color.Black.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.28f)
        )
    } else {
        Modifier.fillMaxSize().background(AppColors.ambientBackground())
    }
    androidx.compose.runtime.CompositionLocalProvider(
        ru.familybudget.app.ui.LocalGlassAlpha provides settings.glassOpacity,
        ru.familybudget.app.ui.LocalAccentTheme provides settings.accentTheme,
        ru.familybudget.app.ui.LocalUiStyle provides settings.uiStyle,
        androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onBackground
    ) {
        Box(bgModifier) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            Surface(
                                shape = RoundedCornerShape(32.dp),
                                color = Sheet.glass(),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                border = BorderStroke(1.3.dp, Sheet.glassBorderBrush()),
                                modifier = Modifier
                                    .navigationBarsPadding()
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    tabs.forEachIndexed { i, t ->
                                        val selected = tab == i
                                        val circleBg by androidx.compose.animation.animateColorAsState(
                                            targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
                                            else Color.Transparent,
                                            animationSpec = tween(260, easing = FastOutSlowInEasing),
                                            label = "tabBg_$i"
                                        )
                                        val contentTint by androidx.compose.animation.animateColorAsState(
                                            targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            animationSpec = tween(260, easing = FastOutSlowInEasing),
                                            label = "tabTint_$i"
                                        )
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .bouncyClickable { tab = i }
                                                .padding(vertical = 2.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Surface(
                                                modifier = Modifier.size(38.dp),
                                                shape = CircleShape,
                                                color = circleBg,
                                                border = if (selected) BorderStroke(1.dp, Sheet.glassBorderBrush()) else null
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        t.icon,
                                                        contentDescription = t.title,
                                                        tint = contentTint,
                                                        modifier = Modifier.size(21.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                t.title,
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (settings.uiStyle == "modern") {
                                                Box(
                                                    modifier = Modifier
                                                        .width(22.dp)
                                                        .height(2.5.dp)
                                                        .clip(RoundedCornerShape(50))
                                                        .background(
                                                            if (selected) MaterialTheme.colorScheme.primary
                                                            else Color.Transparent
                                                        )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        },
                    floatingActionButton = {
                        AnimatedVisibility(
                            visible = tab == 2,
                            enter = scaleIn(tween(200)) + fadeIn(tween(200)),
                            exit = scaleOut(tween(160)) + fadeOut(tween(160))
                        ) {
                            FloatingActionButton(onClick = { vm.startNew() }) {
                                Icon(AppIcons.Add, contentDescription = "Добавить операцию")
                            }
                        }
                    }
                ) { padding ->
                    AnimatedContent(
                        targetState = tab,
                        transitionSpec = {
                            val dir = if (targetState > initialState) 1 else -1
                            (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { dir * it / 18 }) togetherWith
                                (fadeOut(tween(160, easing = FastOutSlowInEasing)) +
                                    slideOutHorizontally(tween(160, easing = FastOutSlowInEasing)) { -dir * it / 22 })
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
                    AlertDialog(
                        onDismissRequest = { vm.dismissFixed(nowMonth) },
                        title = { Text("🗓️ Цели на ${Fmt.monthTitle(nowMonth)}") },
                        text = { Text("Начался новый месяц, а цели расходов ещё не заполнены. Хотите запланировать бюджет сейчас?") },
                        confirmButton = {
                            TextButton(onClick = { vm.dismissFixed(nowMonth); vm.openPlan(nowMonth) }) {
                                Text("Заполнить цели")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { vm.dismissFixed(nowMonth) }) { Text("Позже") }
                        }
                    )
                } else if (askFixed) {
                    FixedPaymentsDialog(vm, nowMonth)
                }
                val upd = vm.updateInfo
                if (upd != null) {
                    val prog = vm.updateProgress
                    AlertDialog(
                        onDismissRequest = { vm.dismissUpdate() },
                        title = { Text("✨ Доступно обновление ${upd.version}") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (upd.notes.isNotBlank()) {
                                    Text(upd.notes)
                                } else {
                                    Text("Вышла новая версия приложения. Все ваши данные и настройки сохранятся.")
                                }
                                if (prog != null) {
                                    LinearProgressIndicator(
                                        progress = { prog / 100f },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text("Загрузка: $prog%")
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = { vm.startAppUpdate() },
                                enabled = prog == null
                            ) {
                                Text(if (prog == null) "Обновить" else "Загрузка…")
                            }
                        },
                        dismissButton = {
                            if (prog == null) {
                                TextButton(onClick = { vm.dismissUpdate() }) { Text("Позже") }
                            }
                        }
                    )
                }
                AnimatedVisibility(
                    visible = trophyToast != null,
                    enter = slideInVertically(tween(300)) { -it } + fadeIn(tween(250)),
                    exit = slideOutVertically(tween(260)) { -it } + fadeOut(tween(200)),
                    modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    trophyToast?.let { t ->
                        val iconRes = when (t.tier) {
                            TrophyTier.PLATINUM -> R.drawable.trophy_platinum
                            TrophyTier.GOLD -> R.drawable.trophy_gold
                            TrophyTier.SILVER -> R.drawable.trophy_silver
                            TrophyTier.BRONZE -> R.drawable.trophy_bronze
                        }
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xEB101B24),
                            border = BorderStroke(1.3.dp, Sheet.glassBorderBrush())
                        ) {
                            Row(
                                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Image(
                                    painter = painterResource(iconRes),
                                    contentDescription = t.tier.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(38.dp).clip(CircleShape)
                                )
                                Column {
                                    Text(
                                        "Трофей получен!",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF93C5FD),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        t.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "${t.tier.label} · +${t.tier.xp} XP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFDE68A)
                                    )
                                }
                            }
                        }
                    }
                }
                }
                }
            }
        }
    }
}
