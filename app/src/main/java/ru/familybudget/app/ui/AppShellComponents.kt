package ru.familybudget.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.R
import ru.familybudget.app.data.AppSettings
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.Operation
import ru.familybudget.app.data.PlanItem
import ru.familybudget.app.data.UpdateInfo
import ru.familybudget.app.logic.Badge
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.TrophyTier
import java.time.LocalDate
import java.time.YearMonth

internal data class NavTab(val title: String, val icon: ImageVector)

internal val mainNavTabs = listOf(
    NavTab("Обзор", AppIcons.Home),
    NavTab("План", AppIcons.Plan),
    NavTab("Траты", AppIcons.Expenses),
    NavTab("Вклады", AppIcons.Savings),
    NavTab("Ещё", AppIcons.More)
)

/**
 * Фирменная нижняя док-панель Thermal Atelier:
 * матовая панель вкладок с моноширинными подписями + отдельная вермильоновая кнопка-штамп «+».
 */
@Composable
internal fun FloatingBottomNavBar(
    selectedTab: Int,
    isDarkTheme: Boolean,
    onSelect: (Int) -> Unit,
    onQuickAdd: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        MaterialTheme.colorScheme.background.copy(alpha = 0.80f),
                        MaterialTheme.colorScheme.background.copy(alpha = 0.96f)
                    )
                )
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, Sheet.border()),
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    mainNavTabs.forEachIndexed { i, t ->
                        val selected = selectedTab == i
                        val contentTint by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(200, easing = FastOutSlowInEasing),
                            label = "tabTint_$i"
                        )
                        val indicatorColor by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.primary
                            else Color.Transparent,
                            animationSpec = tween(200, easing = FastOutSlowInEasing),
                            label = "tabBar_$i"
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .bouncyClickable { onSelect(i) }
                                .padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                t.icon,
                                contentDescription = t.title,
                                tint = contentTint,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                t.title.uppercase(),
                                fontFamily = AtelierMonoFamily,
                                fontSize = 8.5.sp,
                                letterSpacing = 0.3.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = contentTint
                            )
                            Box(
                                modifier = Modifier
                                    .width(16.dp)
                                    .height(2.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(indicatorColor)
                            )
                        }
                    }
                }
            }
            // Отдельная тактильная вермильоновая кнопка-штамп быстрого добавления операции
            Surface(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .bouncyClickable(onClick = onQuickAdd),
                shape = RoundedCornerShape(15.dp),
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shadowElevation = 0.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = AppIcons.Add,
                        contentDescription = "Добавить операцию",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

/** Диалог начала нового месяца: итоги прошлого месяца, фикс-зарплата, премия и перенос плана. */
@Composable
internal fun MonthlyBonusDialog(
    vm: BudgetViewModel,
    nowMonth: YearMonth,
    settings: AppSettings,
    opsNow: List<Operation>,
    plansNow: List<PlanItem>
) {
    val prevYm = remember(nowMonth) { nowMonth.minusMonths(1) }
    val prevOps = remember(opsNow, prevYm) {
        opsNow.filter { YearMonth.from(LocalDate.ofEpochDay(it.date)) == prevYm }
    }
    val prevInc = remember(prevOps) { prevOps.filter { it.type == OpType.INCOME }.sumOf { it.amountCents } }
    val prevExp = remember(prevOps) { prevOps.filter { it.type == OpType.EXPENSE }.sumOf { it.amountCents } }
    val prevSaved = prevInc - prevExp
    val canCopyPlan = remember(plansNow, prevYm, nowMonth) {
        plansNow.any { it.ym == prevYm.toString() } && plansNow.none { it.ym == nowMonth.toString() }
    }
    var salaryText by remember(nowMonth, settings.monthlyIncome) {
        mutableStateOf(if (settings.monthlyIncome > 0L) Fmt.plain(settings.monthlyIncome) else "")
    }
    var bonusText by remember(nowMonth) { mutableStateOf("") }
    var copyPlan by remember(nowMonth, canCopyPlan) { mutableStateOf(canCopyPlan) }

    AlertDialog(
        onDismissRequest = { vm.submitMonthlyBonus(nowMonth, 0L) },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(AppIcons.Sparkle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text("Новый месяц · ${Fmt.monthTitle(nowMonth)}")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (prevInc > 0L || prevExp > 0L) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Sheet.glass(),
                        border = BorderStroke(1.dp, Sheet.glassBorderBrush())
                    ) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(AppIcons.Trophy, contentDescription = null, tint = AppColors.savings(), modifier = Modifier.size(16.dp))
                                Text(
                                    "Итоги ${Fmt.monthTitle(prevYm)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                "Доход: ${Fmt.money(prevInc, settings.currency, false)} · Расход: ${Fmt.money(prevExp, settings.currency, false)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                if (prevSaved >= 0L) "В плюсе: +${Fmt.money(prevSaved, settings.currency, false)}"
                                else "Баланс: −${Fmt.money(-prevSaved, settings.currency, false)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (prevSaved >= 0L) AppColors.income() else AppColors.expense()
                            )
                        }
                    }
                }
                MoneyField(
                    value = salaryText,
                    onChange = { salaryText = it },
                    label = "Фикс. зарплата, ${settings.currency}"
                )
                MoneyField(
                    value = bonusText,
                    onChange = { bonusText = it },
                    label = "Премия за прошлый месяц (необязательно)"
                )
                if (canCopyPlan) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = copyPlan, onCheckedChange = { copyPlan = it })
                        Text(
                            "Перенести план с ${Fmt.monthTitle(prevYm)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bonusCents = Fmt.parseCents(bonusText) ?: 0L
                    val salCents = Fmt.parseCents(salaryText)
                    vm.submitMonthlyBonus(nowMonth, bonusCents, salCents, copyPlan)
                }
            ) { Text("Начать месяц") }
        },
        dismissButton = {
            TextButton(onClick = { vm.submitMonthlyBonus(nowMonth, 0L) }) { Text("Пропустить") }
        }
    )
}

/** Диалог напоминания заполнить план расходов в начале нового месяца. */
@Composable
internal fun MonthlyGoalsPromptDialog(
    vm: BudgetViewModel,
    nowMonth: YearMonth
) {
    AlertDialog(
        onDismissRequest = { vm.dismissFixed(nowMonth) },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(AppIcons.Calendar, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text("Цели на ${Fmt.monthTitle(nowMonth)}")
            }
        },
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
}

/** Диалог доступного обновления приложения с прогрессом загрузки. */
@Composable
internal fun AppUpdateDialog(
    vm: BudgetViewModel,
    update: UpdateInfo
) {
    val prog = vm.updateProgress
    AlertDialog(
        onDismissRequest = { vm.dismissUpdate() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(AppIcons.Sparkle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text("Доступно обновление ${update.version}")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (update.notes.isNotBlank()) {
                    Text(update.notes)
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

/** Всплывающее уведомление о получении нового трофея. */
@Composable
internal fun BoxScope.TrophyToastBanner(
    trophyToast: Badge?,
    onDismiss: () -> Unit
) {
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
                modifier = Modifier.clickable(onClick = onDismiss),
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
