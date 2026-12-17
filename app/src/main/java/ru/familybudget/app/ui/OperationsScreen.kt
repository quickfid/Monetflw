package ru.familybudget.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.Operation
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.Stats

private const val ALL = "Все"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OperationsScreen(vm: BudgetViewModel, padding: PaddingValues) {
    val settings by vm.settings.collectAsState()
    val monthState by vm.monthState.collectAsState()
    val cur = settings.currency
    val hidden = settings.hideAmounts
    fun money(cents: Long, decimals: Boolean = true): String =
        if (hidden) "•••• $cur" else Fmt.money(cents, cur, decimals)
    val ym = vm.month
    val catFilter = vm.operationsCategoryFilter
    var filter by rememberSaveable { mutableStateOf(ALL) }
    var personFilter by rememberSaveable { mutableStateOf(ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var onlyDuplicates by rememberSaveable { mutableStateOf(false) }
    var hideMandatory by rememberSaveable { mutableStateOf(false) }
    var lastDeleted by remember { mutableStateOf<Operation?>(null) }
    var lastRepeated by remember { mutableStateOf<String?>(null) }
    val today by vm.today.collectAsState()

    androidx.compose.runtime.LaunchedEffect(lastDeleted?.id, lastDeleted?.amountCents) {
        if (lastDeleted != null) {
            kotlinx.coroutines.delay(4500L)
            lastDeleted = null
        }
    }
    androidx.compose.runtime.LaunchedEffect(lastRepeated) {
        if (lastRepeated != null) {
            kotlinx.coroutines.delay(2500L)
            lastRepeated = null
        }
    }

    val monthOps = monthState.md.ops
    val mandatoryOpIds = monthState.md.mandatoryOpIds
    // Похожие операции в один день: одинаковые дата + сумма + тип + категория
    val duplicateIds = remember(monthOps) {
        monthOps
            .groupBy { "${it.date}|${it.amountCents}|${it.type}|${it.category.trim().lowercase()}" }
            .values
            .filter { it.size > 1 }
            .flatten()
            .map { it.id }
            .toSet()
    }
    androidx.compose.runtime.LaunchedEffect(duplicateIds.isEmpty()) {
        if (onlyDuplicates && duplicateIds.isEmpty()) {
            onlyDuplicates = false
        }
    }
    val list = remember(monthOps, filter, personFilter, catFilter, query, onlyDuplicates, hideMandatory, duplicateIds, mandatoryOpIds) {
        val trimmedQuery = query.trim()
        val numericQuery = trimmedQuery.replace(" ", "").replace("\u00A0", "").replace(',', '.')
        monthOps.filter { o ->
            (catFilter == null || o.category.trim().equals(catFilter.trim(), ignoreCase = true)) &&
                (!hideMandatory || o.id !in mandatoryOpIds) &&
                (!onlyDuplicates || o.id in duplicateIds) &&
                (filter == ALL || o.type == filter) &&
                (personFilter == ALL || o.person == personFilter) &&
                (trimmedQuery.isBlank() ||
                    o.category.contains(trimmedQuery, ignoreCase = true) ||
                    o.comment.contains(trimmedQuery, ignoreCase = true) ||
                    o.person.contains(trimmedQuery, ignoreCase = true) ||
                    o.account.contains(trimmedQuery, ignoreCase = true) ||
                    o.destAccount.contains(trimmedQuery, ignoreCase = true) ||
                    (numericQuery.any { it.isDigit() } && Fmt.plain(o.amountCents).contains(numericQuery)))
        }
    }
    val grouped = remember(list) { list.groupBy { it.date } }

    Box(Modifier.fillMaxSize().padding(padding)) {
    Column(Modifier.fillMaxSize()) {
        // Закреплённая шапка: переключатель месяца + кнопка «+» (всегда под рукой и не перекрывает суммы)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MonthSwitcher(
                title = Fmt.monthTitle(ym),
                onPrev = { vm.shiftMonth(-1) },
                onNext = { vm.shiftMonth(1) },
                modifier = Modifier.weight(1f)
            )
            Surface(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .clickable { vm.startNew() },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shadowElevation = 4.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        AppIcons.Add,
                        contentDescription = "Добавить операцию"
                    )
                }
            }
        }
    LazyColumn(
        Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "ops_header") {
            val filteredExp = remember(list) { list.filter { it.type == OpType.EXPENSE }.sumOf { it.amountCents } }
            val filteredInc = remember(list) { list.filter { it.type == OpType.INCOME }.sumOf { it.amountCents } }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                if (hideMandatory) "Свободные траты" else "Расходы",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(money(filteredExp, false), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = AppColors.expense())
                        }
                        if (filteredInc > 0L) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Доходы", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(if (hidden) money(filteredInc, false) else "+${Fmt.money(filteredInc, cur, false)}", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = AppColors.income())
                            }
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Операций", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${list.size}", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                        }
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        leadingIcon = {
                            Icon(
                                imageVector = AppIcons.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        placeholder = { Text("Категория, счёт, сумма или комментарий") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                androidx.compose.material3.IconButton(onClick = { query = "" }) {
                                    Icon(AppIcons.Close, contentDescription = "Очистить", modifier = Modifier.size(16.dp))
                                }
                            }
                        } else null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    // 1. Полная ширина без обрезания: единый сегментированный переключатель типа
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            (listOf(ALL) + OpType.all).forEach { t ->
                                val sel = filter == t && !onlyDuplicates
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            onlyDuplicates = false
                                            filter = t
                                        },
                                    shape = RoundedCornerShape(50),
                                    color = if (sel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                ) {
                                    Box(
                                        Modifier.padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            t,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                    // 2. Активный фильтр категории (при переходе с Главной/Плана/Отчётов), «Без обязательных», дубли и фильтр по людям
                    androidx.compose.foundation.layout.FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (catFilter != null) {
                            FilterChip(
                                selected = true,
                                onClick = { vm.clearOperationsCategoryFilter() },
                                label = { Text("Категория: $catFilter") },
                                trailingIcon = {
                                    Icon(
                                        imageVector = AppIcons.Close,
                                        contentDescription = "Сбросить категорию",
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                border = androidx.compose.material3.FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = true,
                                    borderColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                        FilterChip(
                            selected = hideMandatory,
                            onClick = { hideMandatory = !hideMandatory },
                            label = {
                                Text(
                                    if (mandatoryOpIds.isNotEmpty()) "Без обязательных (${mandatoryOpIds.size})"
                                    else "Без обязательных"
                                )
                            },
                            border = androidx.compose.material3.FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = hideMandatory,
                                borderColor = MaterialTheme.colorScheme.outlineVariant
                            )
                        )
                        if (duplicateIds.isNotEmpty()) {
                            FilterChip(
                                selected = onlyDuplicates,
                                onClick = { onlyDuplicates = !onlyDuplicates },
                                leadingIcon = {
                                    Icon(
                                        imageVector = AppIcons.Warning,
                                        contentDescription = null,
                                        tint = AppColors.warning(),
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = { Text("Дубли (${duplicateIds.size})") },
                                border = androidx.compose.material3.FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = onlyDuplicates,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant
                                )
                            )
                        }
                        if (settings.persons.size > 1) {
                            (listOf(ALL) + settings.persons).forEach { p ->
                                val sel = personFilter == p
                                FilterChip(
                                    selected = sel,
                                    onClick = { personFilter = p },
                                    label = { Text(if (p == ALL) "Все люди" else p) },
                                    border = androidx.compose.material3.FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = sel,
                                        borderColor = MaterialTheme.colorScheme.outlineVariant
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
        if (list.isEmpty()) {
            item(key = "ops_empty") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Sheet.glass(),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.2.dp, Sheet.glassBorderBrush()),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 24.dp, horizontal = 16.dp),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Expenses,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                            modifier = Modifier.size(40.dp)
                        )
                        EmptyHint(
                            when {
                                monthOps.isEmpty() -> "Пока пусто. Запишите первую трату!"
                                catFilter != null -> "В категории «$catFilter» за этот месяц записей нет"
                                else -> "Ничего не найдено"
                            }
                        )
                        if (monthOps.isEmpty()) {
                            androidx.compose.material3.Button(onClick = { vm.startNew() }) { Text("Добавить операцию") }
                        } else if (catFilter != null) {
                            androidx.compose.material3.OutlinedButton(onClick = { vm.clearOperationsCategoryFilter() }) {
                                Text("Показать все категории")
                            }
                        }
                    }
                }
            }
        }
        grouped.forEach { (day, dayOps) ->
            item(key = "day_$day") {
                val dayTotal = remember(dayOps) {
                    dayOps.sumOf {
                        when (it.type) {
                            OpType.EXPENSE -> -it.amountCents
                            OpType.INCOME -> it.amountCents
                            else -> 0L
                        }
                    }
                }
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            Fmt.date(day),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                        )
                        Text(
                            if (hidden) money(dayTotal, false) else (if (dayTotal > 0) "+" else "") + Fmt.money(dayTotal, cur, false),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Sheet.glass(),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.2.dp, Sheet.glassBorderBrush()),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                            dayOps.forEachIndexed { idx, op ->
                                key(op.id) {
                                    if (idx > 0) HorizontalDivider(color = Sheet.border().copy(alpha = 0.35f))
                                    SwipeableOperationRow(
                                        op = op,
                                        currency = cur,
                                        hidden = hidden,
                                        iconOverrides = settings.categoryIcons,
                                        isPossibleDuplicate = op.id in duplicateIds,
                                        isMandatory = op.id in mandatoryOpIds,
                                        onClick = { vm.edit(op) },
                                        onDelete = {
                                            lastDeleted = op
                                            vm.deleteOperation(op)
                                        },
                                        onRepeatToday = {
                                            val nowMs = System.currentTimeMillis()
                                            vm.saveOperation(
                                                op.copy(
                                                    id = 0,
                                                    uid = java.util.UUID.randomUUID().toString(),
                                                    date = today.toEpochDay(),
                                                    mandatoryId = null,
                                                    synced = false,
                                                    createdAt = nowMs,
                                                    updatedAt = nowMs,
                                                    deleted = false
                                                )
                                            )
                                            lastRepeated = "Повторено на сегодня: ${op.category.ifBlank { op.type }} (${money(op.amountCents, false)})"
                                        }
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
    lastDeleted?.let { del ->
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 6.dp
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Удалено: ${del.category} (${money(del.amountCents, false)})",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                androidx.compose.material3.TextButton(onClick = {
                    vm.restoreOperation(del)
                    lastDeleted = null
                }) {
                    Text("Отменить", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.inversePrimary)
                }
            }
        }
    } ?: lastRepeated?.let { repeatedMsg ->
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AppIcons.Repeat,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    repeatedMsg,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableOperationRow(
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
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.EndToStart -> {
                    onDelete()
                    true
                }
                SwipeToDismissBoxValue.StartToEnd -> {
                    onRepeatToday()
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
            OperationRow(op, currency, hidden, iconOverrides, isPossibleDuplicate, isMandatory, onClick)
        }
    )
}

@Composable
private fun OperationRow(
    op: Operation,
    currency: String,
    hidden: Boolean,
    iconOverrides: Map<String, String>,
    isPossibleDuplicate: Boolean,
    isMandatory: Boolean,
    onClick: () -> Unit
) {
    val transfer = op.type == OpType.TRANSFER
    val title = if (transfer) "Перевод: ${op.account} → ${op.destAccount}" else op.category.ifBlank { "Без категории" }
    val cleanComment = op.comment.trim().takeUnless { !transfer && it.equals(op.category.trim(), ignoreCase = true) }.orEmpty()
    val subtitle = listOf(
        cleanComment,
        op.person,
        if (transfer) "" else op.account
    ).filter { it.isNotBlank() }.joinToString(" · ")
    val color = when (op.type) {
        OpType.INCOME -> AppColors.income()
        OpType.EXPENSE -> AppColors.expense()
        else -> MaterialTheme.colorScheme.onSurface
    }
    val sign = when (op.type) {
        OpType.INCOME -> "+"
        OpType.EXPENSE -> "−"
        else -> ""
    }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        CategoryBadge(
            categoryName = if (transfer) "Перевод" else op.category.ifBlank { "Прочее" },
            overrides = iconOverrides,
            size = 36.dp
        )
        Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    title,
                    fontWeight = FontWeight.Medium,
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
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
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
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = AppColors.expense()
                    )
                }
            }
        }
        Text(
            if (hidden) "•••• $currency" else sign + Fmt.money(op.amountCents, currency),
            color = color,
            fontWeight = FontWeight.SemiBold
        )
    }
}
