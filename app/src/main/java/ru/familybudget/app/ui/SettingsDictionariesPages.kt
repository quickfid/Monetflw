package ru.familybudget.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.data.Account
import ru.familybudget.app.data.Category
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.logic.Fmt


// ---------------------------------------------------------------- категории
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategoriesPage(vm: BudgetViewModel) {
    val categories by vm.categories.collectAsState()
    val settings by vm.settings.collectAsState()
    val cur = settings.currency
    var income by rememberSaveable { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<Category?>(null) }
    val list = categories
        .filter { it.isIncome == income }
        .sortedWith(compareByDescending<Category> { it.limitCents > 0L }.thenBy { it.name })

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !income, onClick = { income = false }, label = { Text("Расходы") })
            FilterChip(selected = income, onClick = { income = true }, label = { Text("Доходы") })
        }
        list.forEach { c ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
            ) {
                ListItem(
                    leadingContent = { CategoryBadge(c.name, settings.categoryIcons, size = 36.dp) },
                    headlineContent = { Text(c.name) },
                    supportingContent = {
                        if (!c.isIncome) Text(if (c.limitCents > 0) "Лимит: " + Fmt.money(c.limitCents, cur, false) else "Без лимита")
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { dialog = c }
                )
            }
        }
        OutlinedButton(onClick = { dialog = Category(name = "", isIncome = income) }, modifier = Modifier.fillMaxWidth()) {
            Icon(AppIcons.Add, contentDescription = null)
            Text(if (income) "  Новая категория дохода" else "  Новая категория расхода")
        }
    }

    dialog?.let { c ->
        var name by remember(c) { mutableStateOf(c.name) }
        var limit by remember(c) { mutableStateOf(if (c.limitCents > 0) Fmt.plain(c.limitCents) else "") }
        var chosenIcon by remember(c) {
            mutableStateOf(settings.categoryIcons[c.name] ?: CategoryIcons.autoKey(c.name))
        }
        FormDialog(
            title = if (c.id == 0L) "Новая категория" else "Категория",
            onDismiss = { dialog = null },
            confirmEnabled = name.isNotBlank(),
            onConfirm = {
                val trimmed = name.trim()
                vm.setCategoryIcon(trimmed, chosenIcon)
                vm.saveCategory(c.copy(name = trimmed, limitCents = if (c.isIncome) 0L else (Fmt.parseCents(limit) ?: 0L)), c.name.ifBlank { null })
                dialog = null
            },
            onDelete = if (c.id != 0L) ({ vm.deleteCategory(c); dialog = null }) else null
        ) {
            TextField2(name, {
                name = it
                if (c.id == 0L) chosenIcon = CategoryIcons.autoKey(it)
            }, "Название")
            if (!c.isIncome) MoneyField(limit, { limit = it }, "Месячный лимит, $cur (пусто — без лимита)")
            Text("Иконка категории", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CategoryIcons.all.forEach { spec ->
                    val selected = chosenIcon == spec.key
                    Surface(
                        shape = CircleShape,
                        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier.size(40.dp).clickable { chosenIcon = spec.key }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            CategoryBadge(spec.label, mapOf(spec.label to spec.key), size = 34.dp)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- обязательные платежи
@Composable
internal fun MandatoryPage(vm: BudgetViewModel) {
    val items by vm.mandatory.collectAsState()
    val categories by vm.categories.collectAsState()
    val settings by vm.settings.collectAsState()
    val cur = settings.currency
    var dialog by remember { mutableStateOf<Mandatory?>(null) }
    val expenseCategories = categories.filter { !it.isIncome }.map { it.name }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (items.isEmpty()) EmptyHint("Пока пусто. Отмеченный на обзоре платёж сам превращается в расход.")
        items.sortedBy { it.day }.forEach { m ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
            ) {
                ListItem(
                    headlineContent = { Text(m.name) },
                    supportingContent = {
                        val dateStr = if (m.endDay > m.day) "с ${m.day} по ${m.endDay} числа" else "до ${m.day} числа"
                        val endYm = settings.mandatoryEndMonth(m.name)
                        val endStr = if (endYm.isNotBlank()) " · до $endYm" else ""
                        Text("$dateStr$endStr · ${m.category}")
                    },
                    trailingContent = { Text(Fmt.money(m.amountCents, cur)) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { dialog = m }
                )
            }
        }
        OutlinedButton(
            onClick = { dialog = Mandatory(name = "", day = 1, amountCents = 0, category = expenseCategories.firstOrNull().orEmpty()) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(AppIcons.Add, contentDescription = null)
            Text("  Новый платёж")
        }
    }

    dialog?.let { m ->
        var name by remember(m) { mutableStateOf(m.name) }
        var day by remember(m) { mutableStateOf(m.day.toString()) }
        var endDay by remember(m) { mutableStateOf(if (m.endDay > m.day) m.endDay.toString() else "") }
        var amount by remember(m) { mutableStateOf(if (m.amountCents > 0) Fmt.plain(m.amountCents) else "") }
        var category by remember(m) { mutableStateOf(m.category) }
        var endMonth by remember(m) { mutableStateOf(settings.mandatoryEndMonth(m.name)) }
        val cents = Fmt.parseCents(amount)
        val dayNum = day.toIntOrNull()
        val endDayNum = endDay.toIntOrNull() ?: 0
        val validEnd = endDay.isBlank() || (endDayNum in 1..31 && dayNum != null && endDayNum >= dayNum)
        val validEndMonth = endMonth.isBlank() || endMonth.trim().matches(Regex("^\\d{4}-\\d{2}$"))
        FormDialog(
            title = if (m.id == 0L) "Новый платёж" else "Платёж",
            onDismiss = { dialog = null },
            confirmEnabled = name.isNotBlank() && cents != null && cents > 0 && dayNum != null && dayNum in 1..31 && validEnd && validEndMonth,
            onConfirm = {
                val finalEnd = if (endDayNum > (dayNum ?: 1)) endDayNum else 0
                val trimmedName = name.trim()
                vm.saveMandatory(
                    m.copy(
                        name = trimmedName,
                        day = dayNum ?: 1,
                        endDay = finalEnd,
                        amountCents = cents ?: 0L,
                        category = category
                    )
                )
                vm.setMandatoryEndMonth(trimmedName, endMonth.trim())
                dialog = null
            },
            onDelete = if (m.id != 0L) ({ vm.deleteMandatory(m); dialog = null }) else null
        ) {
            TextField2(name, { name = it }, "Название (например, Сплит / Рассрочка)")
            MoneyField(amount, { amount = it }, "Сумма, $cur")
            TextField2(endMonth, { endMonth = it }, "Окончание (ГГГГ-ММ, для Сплита / рассрочки)")
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = endMonth.isBlank(), onClick = { endMonth = "" }, label = { Text("Без срока") })
                listOf(2L, 4L, 6L, 12L).forEach { months ->
                    val target = java.time.YearMonth.now().plusMonths(months).toString()
                    FilterChip(
                        selected = endMonth == target,
                        onClick = { endMonth = target },
                        label = { Text("+${months} мес") }
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = day,
                    onValueChange = { if (it.length <= 2 && it.all { ch -> ch.isDigit() }) day = it },
                    label = { Text("С числа", maxLines = 1) },
                    placeholder = { Text("1–31") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = endDay,
                    onValueChange = { if (it.length <= 2 && it.all { ch -> ch.isDigit() }) endDay = it },
                    label = { Text("По число", maxLines = 1) },
                    placeholder = { Text("опц.") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                "Если указать «По число», уведомления «Обязательные платежи» и «Утренний брифинг» будут напоминать в течение этого окна, пока платёж не оплачен.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Picker("Категория расхода", category, expenseCategories, { category = it })
        }
    }
}

// ---------------------------------------------------------------- счета
@Composable
internal fun AccountsPage(vm: BudgetViewModel) {
    val accounts by vm.accounts.collectAsState()
    val ops by vm.operations.collectAsState()
    val cur = vm.settings.collectAsState().value.currency
    var dialog by remember { mutableStateOf<Account?>(null) }
    var reconcileAccount by remember { mutableStateOf<Account?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        accounts.forEach { a ->
            val currentBal = ru.familybudget.app.logic.Stats.accountBalance(a, ops)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, Sheet.border())
            ) {
                Column(Modifier.fillMaxWidth()) {
                    ListItem(
                        headlineContent = { Text(a.name, fontWeight = FontWeight.SemiBold) },
                        supportingContent = {
                            Text(
                                if (a.initialCents >= 0L) "Начальный остаток: " + Fmt.money(a.initialCents, cur)
                                else "Баланс скорректирован под стартовые операции"
                            )
                        },
                        trailingContent = {
                            Text(
                                Fmt.money(currentBal, cur),
                                fontWeight = FontWeight.Bold,
                                color = if (currentBal < 0L) AppColors.expense() else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { dialog = a }
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 12.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { reconcileAccount = a },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Icon(AppIcons.Balance, contentDescription = null, modifier = Modifier.size(15.dp))
                            Text("  Сверить баланс", style = MaterialTheme.typography.labelMedium)
                        }
                        TextButton(onClick = { dialog = a }) {
                            Text("Изменить", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
        OutlinedButton(onClick = { dialog = Account(name = "") }, modifier = Modifier.fillMaxWidth()) {
            Icon(AppIcons.Add, contentDescription = null)
            Text("  Новый счёт")
        }
    }

    reconcileAccount?.let { a ->
        val currentBal = ru.familybudget.app.logic.Stats.accountBalance(a, ops)
        val opsDelta = currentBal - a.initialCents
        var actualText by remember(a) { mutableStateOf(Fmt.plain(currentBal.coerceAtLeast(0L))) }
        val actualCents = Fmt.parseCents(actualText)
        FormDialog(
            title = "Сверить баланс: ${a.name}",
            onDismiss = { reconcileAccount = null },
            confirmEnabled = actualCents != null,
            onConfirm = {
                val target = actualCents ?: 0L
                val newInitial = target - opsDelta
                vm.saveAccount(a.copy(initialCents = newInitial), a.name)
                reconcileAccount = null
            }
        ) {
            Text(
                "Сейчас в приложении: ${Fmt.money(currentBal, cur)}. Введите реальную сумму, которая сейчас на счёте — начальный остаток скорректируется автоматически без лишних операций.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            MoneyField(actualText, { actualText = it }, "Фактический баланс сейчас, $cur")
        }
    }

    dialog?.let { a ->
        var name by remember(a) { mutableStateOf(a.name) }
        var initial by remember(a) { mutableStateOf(if (a.initialCents != 0L) Fmt.plain(a.initialCents) else "") }
        FormDialog(
            title = if (a.id == 0L) "Новый счёт" else "Счёт",
            onDismiss = { dialog = null },
            confirmEnabled = name.isNotBlank(),
            onConfirm = {
                vm.saveAccount(a.copy(name = name.trim(), initialCents = Fmt.parseCents(initial) ?: 0L), a.name.ifBlank { null })
                dialog = null
            },
            onDelete = if (a.id != 0L && accounts.size > 1) ({ vm.deleteAccount(a); dialog = null }) else null
        ) {
            TextField2(name, { name = it }, "Название")
            MoneyField(initial, { initial = it }, "Начальный остаток, $cur")
        }
    }
}

// ---------------------------------------------------------------- люди
@Composable
internal fun PeoplePage(vm: BudgetViewModel) {
    val settings by vm.settings.collectAsState()
    var newName by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        settings.persons.forEach { p ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
            ) {
                ListItem(
                    headlineContent = { Text(p) },
                    trailingContent = {
                        if (settings.persons.size > 1) TextButton(onClick = { vm.removePerson(p) }) { Text("Удалить") }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("Имя (например, Аня)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { vm.addPerson(newName); newName = "" }, enabled = newName.isNotBlank()) { Text("Добавить") }
        }
    }
}

