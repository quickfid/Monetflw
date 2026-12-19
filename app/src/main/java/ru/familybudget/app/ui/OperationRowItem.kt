package ru.familybudget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.Operation
import ru.familybudget.app.logic.Fmt

/** Строка операции со свайпами: влево — удалить, вправо — повторить на сегодня. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeableOperationRow(
    op: Operation,
    currency: String,
    hidden: Boolean,
    iconOverrides: Map<String, String>,
    isPossibleDuplicate: Boolean,
    isMandatory: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onRepeatToday: () -> Unit
) {
    val latestDelete by rememberUpdatedState(onDelete)
    val latestRepeat by rememberUpdatedState(onRepeatToday)
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.EndToStart -> {
                    latestDelete()
                    true
                }
                SwipeToDismissBoxValue.StartToEnd -> {
                    latestRepeat()
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )
    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val dir = dismissState.dismissDirection
            val bgColor = when (dir) {
                SwipeToDismissBoxValue.EndToStart -> AppColors.expense().copy(alpha = 0.22f)
                SwipeToDismissBoxValue.StartToEnd -> AppColors.income().copy(alpha = 0.22f)
                else -> Color.Transparent
            }
            val align = if (dir == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
            val swipeColor = if (dir == SwipeToDismissBoxValue.EndToStart) AppColors.expense() else AppColors.income()
            val label = when (dir) {
                SwipeToDismissBoxValue.EndToStart -> "Удалить"
                SwipeToDismissBoxValue.StartToEnd -> "Повторить сегодня"
                else -> ""
            }
            val swipeIcon = when (dir) {
                SwipeToDismissBoxValue.EndToStart -> AppIcons.Trash
                SwipeToDismissBoxValue.StartToEnd -> AppIcons.Repeat
                else -> null
            }
            Box(
                Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)).background(bgColor).padding(horizontal = 16.dp),
                contentAlignment = align
            ) {
                if (label.isNotEmpty() && swipeIcon != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = swipeIcon,
                            contentDescription = null,
                            tint = swipeColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            label,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = swipeColor
                        )
                    }
                }
            }
        },
        content = {
            OperationRow(
                op = op,
                currency = currency,
                hidden = hidden,
                iconOverrides = iconOverrides,
                isPossibleDuplicate = isPossibleDuplicate,
                isMandatory = isMandatory,
                onClick = onClick
            )
        }
    )
}

@Composable
internal fun OperationRow(
    op: Operation,
    currency: String,
    hidden: Boolean,
    iconOverrides: Map<String, String>,
    isPossibleDuplicate: Boolean = false,
    isMandatory: Boolean = false,
    dateLabel: String? = null,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val transfer = op.type == OpType.TRANSFER
    val title = if (transfer) "Перевод: ${op.account} → ${op.destAccount}" else op.category.ifBlank { "Без категории" }
    val cleanComment = cleanOperationComment(op.comment, op.category, transfer)
    val subtitleParts = if (compact) {
        listOf(cleanComment, dateLabel.orEmpty())
    } else {
        listOf(
            cleanComment,
            op.person,
            if (transfer) "" else op.account,
            dateLabel.orEmpty()
        )
    }
    val subtitle = subtitleParts.filter { it.isNotBlank() }.distinct().joinToString(" · ")
    // Обычные расходы — нейтральным цветом текста (красный остаётся для перерасхода и предупреждений).
    val color = when (op.type) {
        OpType.INCOME -> AppColors.income()
        OpType.EXPENSE -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val sign = when (op.type) {
        OpType.INCOME -> "+"
        OpType.EXPENSE -> "−"
        else -> "⇄ "
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = if (compact) 8.dp else 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryBadge(
            categoryName = if (transfer) "Перевод" else op.category.ifBlank { "Прочее" },
            overrides = iconOverrides,
            size = if (compact) 34.dp else 36.dp
        )
        Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isMandatory) {
                    Icon(
                        imageVector = AppIcons.Pin,
                        contentDescription = "Обязательный платёж",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            if (subtitle.isNotEmpty()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isPossibleDuplicate) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Warning,
                        contentDescription = null,
                        tint = AppColors.expense(),
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        "Возможный дубль · свайп влево чтобы удалить",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = AppColors.expense()
                    )
                }
            }
        }
        Text(
            if (hidden) "•••• $currency" else sign + Fmt.money(op.amountCents, currency, false),
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

private val BANK_PUSH_PREFIX = Regex("^Сумма\\s*[.,·]?\\s*", RegexOption.IGNORE_CASE)
private val INLINE_DATE_RE = Regex("\\b\\d{2}\\.\\d{2}\\.\\d{4}\\b")
private val AUTO_TAG_RE = Regex("\\((авто|зафиксирована|автозапись)\\)", RegexOption.IGNORE_CASE)
private val MULTI_DOTS_RE = Regex("•{3,}")
private val CLEAN_SEP_RE = Regex("^[,.;·\\s]+|[,.;·\\s]+$")

/** Очищает банковские push-подписи, убирает дубль категории и дату (она уже в заголовке дня). */
private fun cleanOperationComment(raw: String, category: String, isTransfer: Boolean): String {
    var s = raw.trim()
    if (s.isEmpty()) return ""
    s = BANK_PUSH_PREFIX.replace(s, "")
    s = INLINE_DATE_RE.replace(s, "")
    s = AUTO_TAG_RE.replace(s, "")
    s = MULTI_DOTS_RE.replace(s, "••")
    s = s.replace(Regex("\\s*[.,·]+\\s*"), " · ")
    s = CLEAN_SEP_RE.replace(s, "").trim()
    val cat = category.trim()
    if (!isTransfer && cat.isNotEmpty()) {
        if (s.equals(cat, ignoreCase = true)) return ""
        if (s.lowercase().startsWith(cat.lowercase() + " · ")) {
            s = s.substring(cat.length + 3).trim()
        }
    }
    return s
}
