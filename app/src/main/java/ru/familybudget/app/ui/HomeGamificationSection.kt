package ru.familybudget.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.R
import ru.familybudget.app.logic.Badge
import ru.familybudget.app.logic.GameState
import ru.familybudget.app.logic.TrophyTier

internal fun trophyDrawable(tier: TrophyTier): Int = when (tier) {
    TrophyTier.PLATINUM -> R.drawable.trophy_platinum
    TrophyTier.GOLD -> R.drawable.trophy_gold
    TrophyTier.SILVER -> R.drawable.trophy_silver
    TrophyTier.BRONZE -> R.drawable.trophy_bronze
}

internal fun levelDrawable(level: Int): Int = when {
    level >= 7 -> R.drawable.level_platinum
    level >= 5 -> R.drawable.level_gold
    level >= 3 -> R.drawable.level_silver
    else -> R.drawable.level_bronze
}

/**
 * Единая сворачиваемая секция прогресса уровня, заданий дня и витрины трофеев на Главной.
 */
@Composable
internal fun HomeGamificationSection(
    game: GameState,
    hasPlan: Boolean,
    canPlan: Boolean,
    hasOpToday: Boolean,
    withinDailyLimit: Boolean,
    canMarkNoSpend: Boolean,
    isEvening: Boolean,
    mandatoryTotalCount: Int,
    mandatoryPaidCount: Int,
    hasBudget: Boolean,
    withinBudget: Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onMarkNoSpend: () -> Unit,
    onOpenPlan: () -> Unit,
    onAddOperation: () -> Unit
) {
    val incomeColor = AppColors.income()
    val animatedXp by animateFloatAsState(
        targetValue = game.progress,
        animationSpec = tween(450),
        label = "xpProgress"
    )
    val unlockedCount = remember(game.badges) { game.badges.count { it.unlocked } }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Sheet.glass(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, Sheet.border())
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onToggleExpanded),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Задания и трофеи · $unlockedCount/${game.badges.size}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Star,
                            contentDescription = null,
                            tint = AppColors.savings(),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            "${game.xp} XP · ещё ${game.xpToNext} до ур. ${game.level + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    if (expanded) "Свернуть ▴" else "Развернуть ▾",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            LinearProgressIndicator(
                progress = { animatedXp },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            )
            AnimatedVisibility(visible = expanded) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuestRow(hasPlan, "План на месяц", "+100 XP", if (!hasPlan && canPlan) "Создать" else null, onOpenPlan)
                    QuestRow(hasOpToday, "Записать траты или день без трат", "+10 XP", "Добавить", onAddOperation)
                    QuestRow(withinDailyLimit, "Уложиться в дневной лимит", "Цель дня", null) {}
                    if (mandatoryTotalCount > 0) {
                        QuestRow(
                            mandatoryPaidCount == mandatoryTotalCount,
                            "Платежи оплачены: $mandatoryPaidCount из $mandatoryTotalCount",
                            "+15 XP",
                            null
                        ) {}
                    }
                    if (hasBudget) {
                        QuestRow(withinBudget, "Уложиться в план месяца", "Трофей", null) {}
                    }
                    if (canMarkNoSpend) {
                        androidx.compose.material3.OutlinedButton(
                            onClick = onMarkNoSpend,
                            enabled = isEvening,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.Leaf,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    if (isEvening) "Сегодня без трат (+20 XP)"
                                    else "«День без трат» откроется после 18:00"
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = Sheet.border().copy(alpha = 0.5f))

        // Сводка трофеев в стиле PS5: Платина / Золото / Серебро / Бронза
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                TrophyTier.PLATINUM,
                TrophyTier.GOLD,
                TrophyTier.SILVER,
                TrophyTier.BRONZE
            ).forEach { tier ->
                val earned = game.badges.count { it.tier == tier && it.unlocked }
                val total = game.badges.count { it.tier == tier }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Image(
                        painter = painterResource(trophyDrawable(tier)),
                        contentDescription = tier.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(22.dp).clip(CircleShape)
                    )
                    Text(
                        "$earned/$total",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        var selectedBadge by remember { mutableStateOf<Badge?>(null) }
        selectedBadge?.let { b ->
            AlertDialog(
                onDismissRequest = { selectedBadge = null },
                icon = {
                    Image(
                        painter = painterResource(trophyDrawable(b.tier)),
                        contentDescription = b.tier.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .alpha(if (b.unlocked) 1f else 0.45f)
                    )
                },
                title = { Text(b.title, textAlign = TextAlign.Center) },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (b.unlocked) AppIcons.CheckBadge else AppIcons.Lock,
                                contentDescription = null,
                                tint = if (b.unlocked) incomeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "${b.tier.label} · +${b.tier.xp} XP · " +
                                    if (b.unlocked) "Получено" else "Не получено",
                                fontWeight = FontWeight.SemiBold,
                                color = if (b.unlocked) incomeColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (b.hint.isNotBlank()) {
                            Text(b.hint, textAlign = TextAlign.Center)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { selectedBadge = null }) { Text("Отлично") }
                }
            )
        }

        var trophiesExpanded by remember { mutableStateOf(false) }
        Row(
            Modifier.fillMaxWidth().clickable { trophiesExpanded = !trophiesExpanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Трофеи ($unlockedCount/${game.badges.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                InfoHintIcon(
                    "Получайте бронзовые (+15 XP), серебряные (+30 XP), золотые (+90 XP) и платиновый (+300 XP) трофеи за ведение бюджета, серию дней и выполнение плана.",
                    title = "Система трофеев"
                )
            }
            Text(
                if (trophiesExpanded) "Свернуть ▴" else "Развернуть ▾",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(visible = trophiesExpanded) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val hasUnlockedPlatinum = remember(game.badges) {
                    game.badges.any { it.unlocked && it.tier == TrophyTier.PLATINUM }
                }
                val platScale = if (hasUnlockedPlatinum) 1.03f else 1.0f
                val platGlowAlpha = if (hasUnlockedPlatinum) 0.55f else 0f
                game.badges.chunked(3).forEach { rowBadges ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowBadges.forEach { b ->
                            TrophyCard(
                                badge = b,
                                platScale = platScale,
                                platGlowAlpha = platGlowAlpha,
                                modifier = Modifier.weight(1f).height(132.dp),
                                onClick = { selectedBadge = b }
                            )
                        }
                        repeat(3 - rowBadges.size) {
                            Spacer(Modifier.weight(1f))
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

@Composable
private fun TrophyCard(
    badge: Badge,
    platScale: Float,
    platGlowAlpha: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val cardTone = when {
        !badge.unlocked -> Sheet.glass()
        badge.tier == TrophyTier.PLATINUM -> AppColors.accentBlue()
        badge.tier == TrophyTier.GOLD -> Sheet.tone(Tone.SAVINGS)
        badge.tier == TrophyTier.SILVER -> Sheet.glass()
        else -> Sheet.tone(Tone.WARN)
    }
    val badgeBg = when (badge.tier) {
        TrophyTier.GOLD -> Color(0xFFFFD54F).copy(alpha = if (badge.unlocked) 0.35f else 0.14f)
        TrophyTier.SILVER -> Color(0xFFB0BEC5).copy(alpha = if (badge.unlocked) 0.38f else 0.14f)
        TrophyTier.BRONZE -> Color(0xFFD78852).copy(alpha = if (badge.unlocked) 0.32f else 0.14f)
        TrophyTier.PLATINUM -> Color(0xFF4FC3F7).copy(alpha = platGlowAlpha)
    }
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = cardTone,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            if (badge.tier == TrophyTier.PLATINUM) 1.6.dp else 1.dp,
            if (badge.tier == TrophyTier.PLATINUM) {
                SolidColor(Color(0xFF81D4FA).copy(alpha = if (badge.unlocked) 0.55f else 0.28f))
            } else {
                Sheet.glassBorderBrush()
            }
        )
    ) {
        Column(
            Modifier.fillMaxSize().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (badge.tier == TrophyTier.PLATINUM) {
                Box(modifier = Modifier.size(50.dp), contentAlignment = Alignment.Center) {
                    Surface(
                        modifier = Modifier
                            .size(46.dp)
                            .graphicsLayer {
                                scaleX = platScale
                                scaleY = platScale
                            },
                        shape = CircleShape,
                        color = badgeBg
                    ) {}
                    Image(
                        painter = painterResource(R.drawable.trophy_platinum),
                        contentDescription = badge.tier.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .graphicsLayer {
                                scaleX = platScale
                                scaleY = platScale
                            }
                            .alpha(if (badge.unlocked) 1f else 0.72f)
                    )
                }
            } else {
                Box(modifier = Modifier.size(50.dp), contentAlignment = Alignment.Center) {
                    Surface(
                        modifier = Modifier.size(44.dp),
                        shape = CircleShape,
                        color = badgeBg,
                        border = BorderStroke(1.dp, Sheet.border())
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            OrigamiTrophyIcon(
                                title = badge.title,
                                unlocked = badge.unlocked,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .size(20.dp)
                            .align(Alignment.BottomEnd),
                        shape = CircleShape,
                        color = Sheet.glass(),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(0.8.dp, Sheet.glassBorderBrush())
                    ) {
                        Image(
                            painter = painterResource(trophyDrawable(badge.tier)),
                            contentDescription = badge.tier.label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .alpha(if (badge.unlocked) 1f else 0.45f)
                        )
                    }
                }
            }
            Text(
                badge.title,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (badge.unlocked) FontWeight.SemiBold else FontWeight.Normal,
                color = if (badge.unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "+${badge.tier.xp} XP",
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun QuestRow(done: Boolean, title: String, reward: String, action: String?, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = AppIcons.CheckBadge,
            contentDescription = if (done) "Выполнено" else "Не выполнено",
            tint = if (done) AppColors.income() else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(22.dp)
        )
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
        )
        if (!done && action != null) {
            Button(onClick = onAction, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)) {
                Text(action, fontSize = 12.sp)
            }
        } else {
            Text(reward, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
