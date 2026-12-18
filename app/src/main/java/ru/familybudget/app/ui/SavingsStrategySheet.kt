package ru.familybudget.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.familybudget.app.logic.BudgetControl
import ru.familybudget.app.logic.BudgetSnapshot
import kotlin.math.roundToInt

/**
 * Шторка выбора стратегии накоплений подушки безопасности:
 * - живая сводка и рекомендация под текущий темп трат,
 * - переключатель учёта подушки в дневном лимите Hero-карты,
 * - 6 стратегий накоплений (включая настраиваемую ползунком 5–50%).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SavingsStrategySheet(
    snap: BudgetSnapshot,
    cur: String,
    activeStrategyId: String,
    initialCustomPercent: Int,
    initialReserveInDaily: Boolean,
    money: (Long, Boolean) -> String,
    onApply: (strategyId: String, customPercent: Int, reserveInDaily: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val isDark = LocalAdaptiveDark.current
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    val incomeColor = AppColors.income()
    val warnColor = AppColors.warning()
    val expenseColor = AppColors.expense()

    var draftId by remember(activeStrategyId) { mutableStateOf(activeStrategyId) }
    var draftCustomPct by remember(initialCustomPercent) { mutableIntStateOf(initialCustomPercent.coerceIn(5, 50)) }
    var draftReserve by remember(initialReserveInDaily) { mutableStateOf(initialReserveInDaily) }
    var showHowItWorks by remember { mutableStateOf(false) }

    val strategies = remember(snap, cur, snap.effectiveIncome, draftCustomPct) {
        BudgetControl.buildSavingsStrategies(
            snap = snap,
            cur = cur,
            totalIncomeCents = snap.effectiveIncome,
            customPercent = draftCustomPct
        )
    }
    val selected = remember(strategies, draftId) {
        BudgetControl.resolveActiveSavingsStrategy(strategies, draftId)
    }

    val paceColor = when (selected.pace) {
        BudgetControl.SavingsStrategyPace.ON_TRACK,
        BudgetControl.SavingsStrategyPace.REALISTIC -> incomeColor
        BudgetControl.SavingsStrategyPace.SLOW_DOWN -> warnColor
        BudgetControl.SavingsStrategyPace.STRICT -> expenseColor
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = ink,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            // Шапка
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Стратегия накоплений",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = ink
                    )
                    val paceSubtitle = if (snap.hasEnoughDataForForecast && snap.avgPerDay > 0L) {
                        "Осталось ${snap.daysLeft} дн. · темп ~${money(snap.avgPerDay, false)}/день"
                    } else {
                        "Осталось ${snap.daysLeft} дн. в этом месяце"
                    }
                    Text(
                        paceSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (showHowItWorks) primary.copy(alpha = 0.14f) else Sheet.inset())
                            .clickable { showHowItWorks = !showHowItWorks },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "?",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (showHowItWorks) primary else muted
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Sheet.inset())
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.Close,
                            contentDescription = "Закрыть",
                            tint = muted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (showHowItWorks) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Sheet.inset(),
                    border = BorderStroke(1.dp, Sheet.border()),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        "Подушка — это часть дохода, которую вы откладываете в этом месяце. Приложение делит оставшиеся деньги на оставшиеся дни и показывает, сколько можно тратить в день, чтобы спокойно достичь цели.",
                        style = MaterialTheme.typography.labelSmall,
                        color = muted,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = Sheet.border())

            // Прокручиваемый список
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Персональная карточка рекомендации под выбранную стратегию
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = incomeColor.copy(alpha = if (isDark) 0.14f else 0.08f),
                    border = BorderStroke(1.dp, incomeColor.copy(alpha = if (isDark) 0.28f else 0.22f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = paceColor.copy(alpha = if (isDark) 0.22f else 0.16f)
                            ) {
                                Text(
                                    selected.paceLabel,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = paceColor,
                                    maxLines = 1
                                )
                            }
                            if (selected.yearForecastCents > 0L) {
                                Text(
                                    "+${money(selected.yearForecastCents, false)} / год",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = incomeColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        Text(
                            if (snap.monthlyLimit > 0L && snap.remainingMonth > 0L) {
                                "Лимит ${money(selected.dailyTargetCents, false)}/день → +${money(selected.achievableCents, false)} в мес."
                            } else {
                                "Цель подушки: ${selected.targetPercent}% от дохода"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = ink
                        )
                        Text(
                            selected.recommendationTip,
                            style = MaterialTheme.typography.bodySmall,
                            color = muted
                        )
                    }
                }

                // Переключатель учёта подушки в дневном лимите
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Sheet.inset().copy(alpha = if (isDark) 0.7f else 0.65f),
                    border = BorderStroke(1.dp, Sheet.border()),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            draftReserve = !draftReserve
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Учитывать в дневном лимите",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = ink
                            )
                            Text(
                                "Резервировать подушку в «Сегодня» и «На 7 дн.»",
                                style = MaterialTheme.typography.labelSmall,
                                color = muted
                            )
                        }
                        Switch(
                            checked = draftReserve,
                            onCheckedChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                draftReserve = it
                            }
                        )
                    }
                }

                // Список 6 стратегий
                strategies.forEach { option ->
                    val isSelected = option.id == selected.id
                    val cardBg = if (isSelected) {
                        primary.copy(alpha = if (isDark) 0.16f else 0.08f)
                    } else {
                        Sheet.inset().copy(alpha = if (isDark) 0.45f else 0.45f)
                    }
                    val cardBorder = if (isSelected) {
                        BorderStroke(1.5.dp, primary)
                    } else {
                        BorderStroke(1.dp, Sheet.border())
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        border = cardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                draftId = option.id
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            option.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = if (option.recommended) {
                                                incomeColor.copy(alpha = if (isDark) 0.22f else 0.14f)
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                            border = if (option.recommended) null else BorderStroke(1.dp, Sheet.border())
                                        ) {
                                            Text(
                                                option.tag,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (option.recommended) incomeColor else muted,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Text(
                                        option.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = muted
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        if (snap.monthlyLimit > 0L) "+${money(option.achievableCents, false)}" else "${option.targetPercent}%",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = incomeColor,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        if (snap.monthlyLimit > 0L) "${money(option.dailyTargetCents, false)}/д" else "от дохода",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = muted,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            if (option.id == "custom" && isSelected) {
                                HorizontalDivider(color = Sheet.border())
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        "Цель: $draftCustomPct%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = ink,
                                        maxLines = 1
                                    )
                                    Slider(
                                        value = draftCustomPct.toFloat(),
                                        onValueChange = { draftCustomPct = it.roundToInt().coerceIn(5, 50) },
                                        valueRange = 5f..50f,
                                        steps = 44,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Кнопка применения
            HorizontalDivider(color = Sheet.border())
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onApply(selected.id, draftCustomPct, draftReserve)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(
                        "Следовать «${selected.name}» (${selected.targetPercent}%)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
