package ru.familybudget.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.Operation
import ru.familybudget.app.logic.Fmt
import java.time.LocalDate

private val editorAmountRegex = Regex("""^[\d.,+\-−]{0,24}$""")

@Composable
fun OperationEditor(vm: BudgetViewModel, initial: Operation) {
    val categories by vm.categories.collectAsState()
    val accounts by vm.accounts.collectAsState()
    val settings by vm.settings.collectAsState()
    val todayDate by vm.today.collectAsState()
    val isNew = initial.id == 0L

    var type by remember(initial) { mutableStateOf(initial.type) }
    var amount by remember(initial) {
        mutableStateOf(if (initial.amountCents > 0) Fmt.plain(initial.amountCents) else "")
    }
    var category by remember(initial) { mutableStateOf(initial.category) }
    var date by remember(initial) { mutableStateOf(initial.date) }
    var account by remember(initial) { mutableStateOf(initial.account) }
    var destAccount by remember(initial) { mutableStateOf(initial.destAccount) }
    var person by remember(initial) { mutableStateOf(initial.person) }
    var comment by remember(initial) { mutableStateOf(initial.comment) }

    val accountNames = accounts.map { it.name }
    val categoryNames = categories.filter { it.isIncome == (type == OpType.INCOME) }.map { it.name }

    LaunchedEffect(type, categoryNames) {
        if (type != OpType.TRANSFER && category.isBlank() && categoryNames.isNotEmpty()) {
            category = categoryNames.first()
        }
    }

    val cents = Fmt.parseMathCents(amount)
    val isMathExpr = amount.contains('+') || amount.contains('-') || amount.contains('−')
    val isTransfer = type == OpType.TRANSFER
    val valid = cents != null && cents > 0 && person.isNotBlank() &&
        (if (isTransfer) (account.isNotBlank() && destAccount.isNotBlank() && account != destAccount) else category.isNotBlank())

    val expenseColor = AppColors.expense()
    val incomeColor = AppColors.income()
    val accentColor by animateColorAsState(
        targetValue = when (type) {
            OpType.INCOME -> incomeColor
            OpType.TRANSFER -> MaterialTheme.colorScheme.primary
            else -> expenseColor
        },
        animationSpec = tween(220),
        label = "editorAccent"
    )

    val today = todayDate.toEpochDay()
    val amountFocus = remember { FocusRequester() }
    LaunchedEffect(isNew) {
        if (isNew) {
            runCatching { amountFocus.requestFocus() }
        }
    }
    var confirmDelete by remember { mutableStateOf(false) }
    BackHandler { vm.closeEditor() }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить операцию?") },
            text = { Text("Это действие нельзя отменить.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.deleteOperation(initial) }) { Text("Удалить") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } }
        )
    }

    AmbientAuroraBackground {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Sheet.glass(),
                    border = BorderStroke(1.dp, Sheet.border())
                ) {
                    IconButton(onClick = { vm.closeEditor() }) {
                        Icon(AppIcons.Close, contentDescription = "Закрыть")
                    }
                }
                Text(
                    if (isNew) "Новая операция" else "Редактирование",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }

            // Единый стеклянный сегментированный переключатель типа операции
            Surface(
                shape = RoundedCornerShape(50),
                color = Sheet.glass(),
                border = BorderStroke(1.dp, Sheet.border()),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OpType.all.forEach { t ->
                        val selected = type == t
                        val segColor = when (t) {
                            OpType.INCOME -> incomeColor
                            OpType.TRANSFER -> MaterialTheme.colorScheme.primary
                            else -> expenseColor
                        }
                        val bg by animateColorAsState(
                            targetValue = if (selected) segColor.copy(alpha = 0.22f) else Color.Transparent,
                            animationSpec = tween(200),
                            label = "seg_$t"
                        )
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { if (t != type) { type = t; category = "" } },
                            shape = RoundedCornerShape(50),
                            color = bg,
                            border = if (selected) BorderStroke(1.dp, segColor.copy(alpha = 0.55f)) else null
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = when (t) {
                                        OpType.EXPENSE -> "− Расход"
                                        OpType.INCOME -> "+ Доход"
                                        else -> "⇄ Перевод"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) segColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Стеклянная карточка суммы с поддержкой мини-калькулятора (450+320)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Sheet.glass(),
                border = BorderStroke(1.dp, Sheet.border()),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { v ->
                            val cleaned = v
                                .replace(" ", "")
                                .replace("\u00A0", "")
                                .replace("\u202F", "")
                                .replace("\u2009", "")
                            if (editorAmountRegex.matches(cleaned)) amount = cleaned
                        },
                        label = {
                            Text(
                                if (isMathExpr && cents != null) "Итого: ${Fmt.money(cents, settings.currency, true)}"
                                else "Сумма или выражение 450+320 (${settings.currency})"
                            )
                        },
                        textStyle = MaterialTheme.typography.headlineMedium.copy(
                            color = accentColor,
                            textAlign = TextAlign.Start
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().focusRequester(amountFocus)
                    )
                    if (isNew) {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(100L, 500L, 1000L, 5000L).forEach { addRub ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val curCents = Fmt.parseMathCents(amount) ?: 0L
                                        amount = Fmt.plain(curCents + addRub * 100L)
                                    },
                                    label = { Text("+${addRub} ${settings.currency}") }
                                )
                            }
                        }
                    }
                    if (isNew && type == OpType.EXPENSE) {
                        val templates = remember(categoryNames) {
                            listOf(
                                Triple("Кофе", "250", categoryNames.firstOrNull { it.contains("кофей", true) || it.contains("кафе", true) || it.contains("продукт", true) } ?: categoryNames.firstOrNull().orEmpty()),
                                Triple("Продукты", "1500", categoryNames.firstOrNull { it.contains("продукт", true) } ?: categoryNames.firstOrNull().orEmpty()),
                                Triple("Обед", "500", categoryNames.firstOrNull { it.contains("кафе", true) || it.contains("продукт", true) } ?: categoryNames.firstOrNull().orEmpty()),
                                Triple("Такси", "400", categoryNames.firstOrNull { it.contains("транспорт", true) } ?: categoryNames.firstOrNull().orEmpty())
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            templates.forEach { (label, sum, cat) ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        amount = sum
                                        if (cat.isNotBlank()) category = cat
                                        comment = label
                                    },
                                    leadingIcon = {
                                        CategoryBadge(cat.ifBlank { label }, settings.categoryIcons, size = 18.dp)
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }

            // Детали операции в единой стеклянной карточке
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Sheet.glass(),
                border = BorderStroke(1.dp, Sheet.border()),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (isTransfer) {
                        ChipPicker("Со счёта", account, accountNames, { account = it })
                        ChipPicker("На счёт", destAccount, accountNames, { destAccount = it })
                    } else {
                        ChipPicker(if (type == OpType.INCOME) "Откуда деньги" else "На что потратили", category, categoryNames, { category = it })
                        TextField2(
                            value = category,
                            onChange = { category = it },
                            label = "Или введите свою категорию вручную"
                        )
                        ChipPicker("Счёт", account, accountNames, { account = it })
                    }
                    if (settings.persons.size > 1) {
                        ChipPicker("Кто", person, settings.persons, { person = it })
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Когда", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = date == today, onClick = { date = today }, label = { Text("Сегодня") })
                            FilterChip(selected = date == today - 1, onClick = { date = today - 1 }, label = { Text("Вчера") })
                        }
                        DateField(date, { date = it })
                    }
                    TextField2(comment, { comment = it }, "Название / комментарий (например: Пятёрочка, Кино)", singleLine = false)
                }
            }

            val validationHint = when {
                cents == null || cents <= 0L -> "Введите сумму больше 0, чтобы сохранить операцию"
                isTransfer && (account.isBlank() || destAccount.isBlank() || account == destAccount) ->
                    "Выберите два разных счёта для перевода"
                !isTransfer && category.isBlank() -> "Выберите или введите категорию"
                person.isBlank() -> "Укажите участника"
                else -> null
            }
            if (validationHint != null) {
                Text(
                    validationHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.warning(),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
            Button(
                onClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    vm.saveOperation(
                        initial.copy(
                            date = date,
                            amountCents = cents ?: 0L,
                            type = type,
                            category = if (isTransfer) {
                                if (initial.type == OpType.TRANSFER) initial.category.ifBlank { "Перевод" } else "Перевод"
                            } else category,
                            comment = comment.trim(),
                            person = person,
                            account = account,
                            destAccount = if (isTransfer) destAccount else ""
                        )
                    )
                },
                enabled = valid,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = if (type == OpType.TRANSFER) MaterialTheme.colorScheme.onPrimary else Color.White
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text(
                    if (isNew) {
                        if (cents != null && cents > 0L) "Добавить · ${Fmt.money(cents, settings.currency, cents % 100L != 0L)}"
                        else "Добавить"
                    } else "Сохранить изменения",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (!isNew) {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Удалить операцию") }
            }
        }
    }
}
