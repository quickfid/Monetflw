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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.R
import ru.familybudget.app.data.UpdateInfo
import ru.familybudget.app.logic.Badge
import ru.familybudget.app.logic.TrophyTier

internal data class NavTab(val title: String, val icon: ImageVector)

internal val mainNavTabs = listOf(
    NavTab("Обзор", AppIcons.Home),
    NavTab("План", AppIcons.Plan),
    NavTab("История", AppIcons.Expenses),
    NavTab("Вклады", AppIcons.Savings),
    NavTab("Ещё", AppIcons.More)
)

/**
 * Нижняя док-панель навигации Monetflw:
 * матовая панель вкладок + отдельная тактильная кнопка быстрого добавления «+».
 */
@Composable
internal fun FloatingBottomNavBar(
    selectedTab: Int,
    isDarkTheme: Boolean,
    onSelect: (Int) -> Unit,
    onQuickAdd: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    val primary = MaterialTheme.colorScheme.primary
    val bg = MaterialTheme.colorScheme.background
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, bg.copy(alpha = 0.88f), bg)
                )
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(24.dp),
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = Sheet.cardBorder(),
                shadowElevation = if (isDarkTheme) 0.dp else 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    mainNavTabs.forEachIndexed { i, t ->
                        val selected = selectedTab == i
                        val contentTint by animateColorAsState(
                            targetValue = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(200, easing = FastOutSlowInEasing),
                            label = "tabTint_$i"
                        )
                        val pillBg by animateColorAsState(
                            targetValue = if (selected) primary.copy(alpha = 0.12f) else Color.Transparent,
                            animationSpec = tween(200, easing = FastOutSlowInEasing),
                            label = "tabPill_$i"
                        )
                        val iconScale by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = if (selected) 1.09f else 1f,
                            animationSpec = androidx.compose.animation.core.spring(
                                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
                            ),
                            label = "tabScale_$i"
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(pillBg)
                                .bouncyClickable {
                                    if (!selected) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(i)
                                }
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                t.icon,
                                contentDescription = t.title,
                                tint = contentTint,
                                modifier = Modifier
                                    .size(19.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                            Text(
                                t.title,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = contentTint
                            )
                        }
                    }
                }
            }
            // Тактильная круглая кнопка быстрого добавления в акценте текущей темы
            Surface(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .bouncyClickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onQuickAdd()
                    },
                shape = CircleShape,
                color = primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shadowElevation = if (isDarkTheme) 0.dp else 4.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = AppIcons.Add,
                        contentDescription = "Добавить операцию",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }
        }
    }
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
                shape = RoundedCornerShape(18.dp),
                color = Color(0xEB101B24),
                border = BorderStroke(1.dp, Sheet.border())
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
