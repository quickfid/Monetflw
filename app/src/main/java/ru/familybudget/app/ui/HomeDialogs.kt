package ru.familybudget.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.data.AppSettings
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.data.OpType
import ru.familybudget.app.logic.Fmt

/**
 * Диалог быстрого редактирования бюджета, дохода и обязательных платежей с главной карточки.
 */
@Composable
internal fun EditHeroBudgetDialog(
    vm: BudgetViewModel,
    settings: AppSettings,
    mandatory: List<Mandatory>,
    cur: String,
    onDismiss: () -> Unit
) {
    var budgetTxt by remember(settings.monthlyBudget) {
        mutableStateOf(if (settings.monthlyBudget > 0L) Fmt.plain(settings.monthlyBudget) else "")
    }
    var salTxt by remember(settings.monthlyIncome) {
        mutableStateOf(if (settings.monthlyIncome > 0L) Fmt.plain(settings.monthlyIncome) else "")
    }
    var allwTxt by remember(settings.fixedAllowance) {
        mutableStateOf(if (settings.fixedAllowance > 0L) Fmt.plain(settings.fixedAllowance) else "")
    }
    var bonusTxt by remember(settings.expectedBonus) {
        mutableStateOf(if (settings.expectedBonus > 0L) Fmt.plain(settings.expectedBonus) else "")
    }
    var newBillName by remember { mutableStateOf("") }
    var newBillAmt by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Бюджет и обязательные") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MoneyField(salTxt, { salTxt = it }, "Зарплата без премий ($cur)")
                MoneyField(allwTxt, { allwTxt = it }, "Пособие / доп. доход ($cur)")
                MoneyField(budgetTxt, { budgetTxt = it }, "План трат (если без дохода) ($cur)")
                MoneyField(bonusTxt, { bonusTxt = it }, "Ожидаемая премия ($cur)")

                HorizontalDivider(color = Sheet.border().copy(alpha = 0.5f))
                val mandSum = mandatory.sumOf { it.amountCents }
                Text(
                    "Обязательные расходы: ${Fmt.money(mandSum, cur, false)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Вычитаются из дохода сразу, чтобы «Можно потратить» показывало чистые свободные деньги.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                mandatory.forEach { m ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${m.name} (${Fmt.money(m.amountCents, cur, false)})",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { vm.deleteMandatory(m) }) {
                            Icon(AppIcons.Close, contentDescription = "Удалить", modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newBillName,
                        onValueChange = { newBillName = it },
                        placeholder = { Text("Название") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = newBillAmt,
                        onValueChange = { newBillAmt = it },
                        placeholder = { Text("Сумма") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                TextButton(
                    onClick = {
                        val cents = Fmt.parseCents(newBillAmt) ?: 0L
                        if (newBillName.isNotBlank() && cents > 0L) {
                            vm.saveMandatory(
                                Mandatory(
                                    name = newBillName.trim(),
                                    day = 1,
                                    amountCents = cents,
                                    category = newBillName.trim()
                                )
                            )
                            newBillName = ""
                            newBillAmt = ""
                        }
                    }
                ) { Text("+ Добавить обязательный расход") }
            }
        },
        confirmButton = {
            Button(onClick = {
                val b = if (budgetTxt.isBlank()) 0L else (Fmt.parseCents(budgetTxt) ?: settings.monthlyBudget)
                val s = Fmt.parseCents(salTxt) ?: 0L
                val a = Fmt.parseCents(allwTxt) ?: 0L
                val e = Fmt.parseCents(bonusTxt) ?: 0L
                vm.saveProfile(settings.userName, s, b)
                vm.saveSalaryAndBonus(s, a, e, settings.bonusBase, settings.bonusPercent, settings.bonusDeductNdfl)
                onDismiss()
            }) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

/**
 * Нижняя шторка быстрого добавления расхода за 2 секунды:
 * - умная строка («пятёрочка 450+320») с автоподбором категории по истории операций;
 * - встроенный мини-калькулятор (+ / −) прямо в поле суммы;
 * - выбор счёта и опциональный комментарий.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun QuickExpenseSheet(
    vm: BudgetViewModel,
    expenseCats: List<String>,
    accountNames: List<String>,
    recentOps: List<ru.familybudget.app.data.Operation>,
    preselectedCat: String?,
    cur: String,
    onDismiss: () -> Unit
) {
    var quickCat by remember(preselectedCat, expenseCats) {
        mutableStateOf(preselectedCat ?: expenseCats.firstOrNull() ?: "Продукты")
    }
    var quickAccount by remember(accountNames) {
        mutableStateOf(accountNames.firstOrNull().orEmpty())
    }
    var quickAmt by remember { mutableStateOf("") }
    var quickComment by remember { mutableStateOf("") }
    var smartLine by remember { mutableStateOf("") }

    // Словарь автоподбора категории по прошлым комментариям (например «пятёрочка» → «Продукты»)
    val commentToCat = remember(recentOps) {
        val map = LinkedHashMap<String, String>()
        for (op in recentOps) {
            if (op.type != OpType.EXPENSE || op.comment.isBlank() || op.category.isBlank()) continue
            val key = op.comment.trim().lowercase()
            if (key.length >= 2 && key !in map) map[key] = op.category
        }
        map
    }

    // Авто-шаблоны частых сумм (повторялись ≥2 раза за последние 45 дней, напр. «88 ₽ · Транспорт»)
    val frequentPresets = remember(recentOps) {
        val cutoff = java.time.LocalDate.now().minusDays(45).toEpochDay()
        recentOps
            .filter { it.type == OpType.EXPENSE && it.mandatoryId == null && it.date >= cutoff && it.amountCents > 0L && it.category.isNotBlank() }
            .groupBy { it.category.trim().lowercase() to it.amountCents }
            .values
            .filter { it.size >= 2 }
            .sortedWith(compareByDescending<List<ru.familybudget.app.data.Operation>> { it.size }.thenByDescending { it.maxOf { op -> op.date } })
            .take(4)
            .map { group ->
                val sample = group.maxBy { it.date }
                Triple(sample.category, sample.amountCents, sample.comment.takeIf { it.length <= 24 }.orEmpty())
            }
    }

    val parsedCents = Fmt.parseMathCents(quickAmt)
    val isMathExpr = quickAmt.contains('+') || quickAmt.contains('-') || quickAmt.contains('−')

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(
                        imageVector = AppIcons.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                    Text("Быстрый расход", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { onDismiss(); vm.startNew(OpType.EXPENSE) }) {
                    Text("Подробно →")
                }
            }
            if (frequentPresets.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    AtelierMonoCaption("В 1 касание · частые траты")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                        frequentPresets.forEach { (cat, cents, note) ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                    vm.quickAddExpense(cents, cat, quickAccount, note)
                                    onDismiss()
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = AppIcons.Bolt,
                                        contentDescription = null,
                                        tint = AppColors.expense(),
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                label = { Text("${Fmt.money(cents, cur, false)} · $cat", maxLines = 1) }
                            )
                        }
                    }
                }
            }
            TextField2(
                value = smartLine,
                onChange = { raw ->
                    smartLine = raw
                    val exprMatch = Regex("""(\d+(?:[.,]\d{1,2})?(?:\s*[+\-−]\s*\d+(?:[.,]\d{1,2})?)*)""").find(raw)
                    if (exprMatch != null) {
                        quickAmt = exprMatch.groupValues[1].replace(" ", "")
                    }
                    val wordPart = raw.replace(Regex("""\d+(?:[.,]\d{1,2})?|[+\-−]"""), " ")
                        .replace(Regex("""\s+"""), " ")
                        .trim()
                    val wordLower = wordPart.lowercase()
                    if (wordLower.length >= 2) {
                        val matchedCat = expenseCats.firstOrNull { it.lowercase().contains(wordLower) }
                            ?: commentToCat.entries.firstOrNull { (k, _) -> k.contains(wordLower) || wordLower.contains(k) }?.value
                        if (matchedCat != null) quickCat = matchedCat
                        quickComment = wordPart
                    } else if (wordPart.isEmpty()) {
                        quickComment = ""
                    }
                },
                label = "Быстро (напр. пятёрочка 450+320)"
            )
            OutlinedTextField(
                value = quickAmt,
                onValueChange = { v ->
                    val cleaned = v.replace(" ", "").replace("\u00A0", "")
                    if (Regex("""^[\d.,+\-−]{0,24}$""").matches(cleaned)) quickAmt = cleaned
                },
                label = {
                    Text(
                        if (isMathExpr && parsedCents != null) "Сумма ($cur) = ${Fmt.money(parsedCents, cur, true)}"
                        else "Сумма или 450+320 ($cur)"
                    )
                },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Text
                ),
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(200L, 500L, 1_000L, 2_000L, 5_000L).forEach { v ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            val curCents = Fmt.parseMathCents(quickAmt) ?: 0L
                            quickAmt = Fmt.plain(curCents + v * 100L)
                        },
                        label = { Text("+${v}") }
                    )
                }
            }
            if (accountNames.size > 1) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Счёт:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        accountNames.forEach { acc ->
                            FilterChip(
                                selected = quickAccount == acc,
                                onClick = { quickAccount = acc },
                                label = { Text(acc) }
                            )
                        }
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                expenseCats.take(8).forEach { c ->
                    FilterChip(
                        selected = quickCat == c,
                        onClick = { quickCat = c },
                        label = { Text(c) }
                    )
                }
            }
            TextField2(
                value = quickComment,
                onChange = { quickComment = it },
                label = "Комментарий (необязательно)"
            )
            val saveHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
            Button(
                onClick = {
                    val cents = parsedCents ?: 0L
                    if (cents > 0L) {
                        saveHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        vm.quickAddExpense(cents, quickCat, quickAccount, quickComment)
                        onDismiss()
                    }
                },
                enabled = (parsedCents ?: 0L) > 0L,
                modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
                shape = RoundedCornerShape(50)
            ) {
                val sumLabel = parsedCents?.takeIf { it > 0L }?.let { " · ${Fmt.money(it, cur, true)}" }.orEmpty()
                Text("Записать$sumLabel", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
