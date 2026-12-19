package ru.familybudget.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
    var searchOpen by rememberSaveable { mutableStateOf(false) }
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
        val numericQuery = trimmedQuery
            .replace(" ", "")
            .replace("\u00A0", "")
            .replace("\u202F", "")
            .replace("\u2009", "")
            .replace(',', '.')
        monthOps.filter { o ->
            (catFilter == null || o.category.trim().equals(catFilter.trim(), ignoreCase = true)) &&
                (!hideMandatory || o.id !in mandatoryOpIds) &&
                (!onlyDuplicates || o.id in duplicateIds) &&
                (onlyDuplicates || filter == ALL || o.type == filter) &&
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
        // Закреплённая шапка: переключатель месяца + кнопка сворачиваемого поиска
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = AppSpacing.screenHorizontal, end = AppSpacing.screenHorizontal, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MonthSwitcher(
                title = Fmt.monthTitle(ym),
                onPrev = { vm.shiftMonth(-1) },
                onNext = { vm.shiftMonth(1) },
                modifier = Modifier.weight(1f)
            )
            val searchActive = searchOpen || query.isNotBlank()
            Surface(
                shape = CircleShape,
                color = if (searchActive) MaterialTheme.colorScheme.primaryContainer else Sheet.glass(),
                contentColor = if (searchActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                border = Sheet.cardBorder(),
                shadowElevation = Sheet.cardElevation(),
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable {
                        if (searchActive) {
                            query = ""
                            searchOpen = false
                        } else {
                            searchOpen = true
                        }
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (searchActive) AppIcons.Close else AppIcons.Search,
                        contentDescription = if (searchActive) "Закрыть поиск" else "Поиск по операциям",
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(visible = searchOpen || query.isNotBlank()) {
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
                placeholder = { Text("Категория, комментарий, сумма…", maxLines = 1) },
                singleLine = true,
                shape = AppRadius.mediumShape,
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        androidx.compose.material3.IconButton(onClick = { query = "" }) {
                            Icon(AppIcons.Close, contentDescription = "Очистить", modifier = Modifier.size(16.dp))
                        }
                    }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.screenHorizontal, vertical = 4.dp)
            )
        }
    LazyColumn(
        Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(
            start = AppSpacing.screenHorizontal,
            end = AppSpacing.screenHorizontal,
            top = 4.dp,
            bottom = AppSpacing.listBottomClearance
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Компактная сводка месяца + тонкая полоса топ-3 категорий
        item(key = "ops_summary") {
            val filteredExp = remember(list) { list.filter { it.type == OpType.EXPENSE }.sumOf { it.amountCents } }
            val filteredInc = remember(list) { list.filter { it.type == OpType.INCOME }.sumOf { it.amountCents } }
            Surface(
                shape = AppRadius.cardShape,
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = Sheet.cardBorder(),
                shadowElevation = Sheet.cardElevation()
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                if (hideMandatory) "Необязательные" else "Расходы",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                money(filteredExp, false),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        if (filteredInc > 0L) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text("Доходы", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                Text(
                                    if (hidden) money(filteredInc, false) else "+${Fmt.money(filteredInc, cur, false)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = AppColors.income(),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text("Операций", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            Text("${list.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                    if (filteredExp > 0L) {
                        val topCatShares = remember(list, filteredExp) {
                            list.filter { it.type == OpType.EXPENSE }
                                .groupBy { it.category.trim().ifBlank { "Прочее" } }
                                .mapValues { e -> e.value.sumOf { it.amountCents } }
                                .entries
                                .sortedByDescending { it.value }
                                .take(3)
                        }
                        val covered = topCatShares.sumOf { it.value }
                        val rest = (filteredExp - covered).coerceAtLeast(0L)
                        val otherColor = MaterialTheme.colorScheme.outlineVariant
                        if (topCatShares.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    Modifier.fillMaxWidth().height(6.dp).clip(AppRadius.pillShape),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    topCatShares.forEachIndexed { idx, (_, amt) ->
                                        val w = (amt.toFloat() / filteredExp.toFloat()).coerceAtLeast(0.04f)
                                        Box(
                                            Modifier
                                                .weight(w)
                                                .fillMaxSize()
                                                .background(AppColors.chart[idx % AppColors.chart.size])
                                        )
                                    }
                                    if (rest > 0L) {
                                        Box(
                                            Modifier
                                                .weight((rest.toFloat() / filteredExp.toFloat()).coerceAtLeast(0.03f))
                                                .fillMaxSize()
                                                .background(otherColor)
                                        )
                                    }
                                }
                                androidx.compose.foundation.layout.FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    topCatShares.forEachIndexed { idx, (name, amt) ->
                                        val pct = ((amt * 100L) / filteredExp).toInt().coerceAtLeast(1)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(AppColors.chart[idx % AppColors.chart.size])
                                            )
                                            Text(
                                                "${shortLegendCategory(name)} $pct%",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    if (rest > 0L) {
                                        val restPct = ((rest * 100L) / filteredExp).toInt().coerceAtLeast(1)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(otherColor)
                                            )
                                            Text(
                                                "Другое $restPct%",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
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

        // 2. Вкладки типа и фильтры
        item(key = "ops_filters") {
            val filteredExp = remember(list) { list.filter { it.type == OpType.EXPENSE }.sumOf { it.amountCents } }
            val filteredInc = remember(list) { list.filter { it.type == OpType.INCOME }.sumOf { it.amountCents } }
            val tabItems = remember {
                listOf(
                    ALL to "Все",
                    OpType.EXPENSE to "Расходы",
                    OpType.INCOME to "Доходы",
                    OpType.TRANSFER to "Переводы"
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = AppRadius.pillShape,
                    color = Sheet.glass(),
                    border = Sheet.cardBorder(),
                    shadowElevation = Sheet.cardElevation(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        tabItems.forEach { (typeKey, label) ->
                            val sel = filter == typeKey && !onlyDuplicates
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        onlyDuplicates = false
                                        filter = typeKey
                                    },
                                shape = RoundedCornerShape(50),
                                color = if (sel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                            ) {
                                Box(
                                    Modifier.padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        label,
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (catFilter != null) {
                        FilterChip(
                            selected = true,
                            onClick = { vm.clearOperationsCategoryFilter() },
                            label = { Text("Категория: $catFilter", maxLines = 1) },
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
                                if (mandatoryOpIds.isNotEmpty()) "Скрыть обязательные (${mandatoryOpIds.size})"
                                else "Скрыть обязательные",
                                maxLines = 1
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
                            label = { Text("Дубли (${duplicateIds.size})", maxLines = 1) },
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
                                label = { Text(if (p == ALL) "Все люди" else p, maxLines = 1) },
                                border = androidx.compose.material3.FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = sel,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant
                                )
                            )
                        }
                    }
                }
                val hasActiveFilter = catFilter != null || filter != ALL || personFilter != ALL ||
                    query.isNotBlank() || onlyDuplicates || hideMandatory
                if (hasActiveFilter) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            buildString {
                                append("Найдено: ${list.size}")
                                if (filteredExp > 0L) append(" · −${money(filteredExp, false)}")
                                if (filteredInc > 0L) append(" · +${money(filteredInc, false)}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "Сбросить",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    vm.clearOperationsCategoryFilter()
                                    filter = ALL
                                    personFilter = ALL
                                    query = ""
                                    onlyDuplicates = false
                                    hideMandatory = false
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
        if (list.isEmpty()) {
            item(key = "ops_empty") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Sheet.glass(),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, Sheet.border()),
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
                        } else if (catFilter != null || filter != ALL || personFilter != ALL || query.isNotBlank() || onlyDuplicates || hideMandatory) {
                            androidx.compose.material3.OutlinedButton(onClick = {
                                vm.clearOperationsCategoryFilter()
                                filter = ALL
                                personFilter = ALL
                                query = ""
                                onlyDuplicates = false
                                hideMandatory = false
                            }) {
                                Text("Сбросить фильтры")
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
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val dayTotalText = if (hidden) money(dayTotal, false)
                        else (if (dayTotal > 0L) "+" else "") + Fmt.money(dayTotal, cur, false)
                        val pillColor = when {
                            hidden || dayTotal == 0L -> MaterialTheme.colorScheme.onSurfaceVariant
                            dayTotal > 0L -> AppColors.income()
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Surface(
                            shape = AppRadius.pillShape,
                            color = if (hidden || dayTotal <= 0L) Sheet.inset() else pillColor.copy(alpha = 0.12f)
                        ) {
                            Text(
                                dayTotalText,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = pillColor
                            )
                        }
                    }
                    Surface(
                        shape = AppRadius.cardShape,
                        color = Sheet.glass(),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = Sheet.cardBorder(),
                        shadowElevation = Sheet.cardElevation(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                            dayOps.forEachIndexed { idx, op ->
                                key(op.id) {
                                    if (idx > 0) HorizontalDivider(color = Sheet.border().copy(alpha = 0.45f))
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

/** Короткие понятные названия категорий для легенды расходов без обрезки многоточием. */
private fun shortLegendCategory(name: String): String {
    val trimmed = name.trim()
    val lower = trimmed.lowercase()
    return when {
        lower.contains("ребенк") || lower.contains("ребёнк") || lower.startsWith("дети") -> "На ребёнка"
        lower.startsWith("кафе") || lower.startsWith("ресторан") -> "Кафе"
        lower.startsWith("связь") -> "Связь"
        lower.startsWith("маркетплейс") -> "Маркет"
        lower.startsWith("здоровье") || lower.startsWith("аптек") -> "Здоровье"
        lower.startsWith("одежда") || lower.startsWith("обувь") -> "Одежда"
        lower.startsWith("развлечен") -> "Досуг"
        lower.startsWith("коммунал") || lower == "жкх" -> "ЖКХ"
        lower.startsWith("сплит") || lower.startsWith("рассроч") -> "Сплит"
        trimmed.length <= 13 -> trimmed
        else -> trimmed.substringBefore(' ')
    }
}
