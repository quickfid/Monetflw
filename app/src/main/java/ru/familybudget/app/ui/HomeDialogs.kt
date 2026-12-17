package ru.familybudget.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
                        TextButton(onClick = { vm.deleteMandatory(m) }) { Text("✕") }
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
 * Нижняя шторка быстрого добавления расхода за 2 секунды (поддерживает умную строку «продукты 1450»).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun QuickExpenseSheet(
    vm: BudgetViewModel,
    expenseCats: List<String>,
    preselectedCat: String?,
    cur: String,
    onDismiss: () -> Unit
) {
    var quickCat by remember(preselectedCat, expenseCats) {
        mutableStateOf(preselectedCat ?: expenseCats.firstOrNull() ?: "Продукты")
    }
    var quickAmt by remember { mutableStateOf("") }
    var smartLine by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("⚡ Быстрый расход", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = { onDismiss(); vm.startNew(OpType.EXPENSE) }) {
                    Text("Подробно →")
                }
            }
            TextField2(
                value = smartLine,
                onChange = { raw ->
                    smartLine = raw
                    val numMatch = Regex("""(\d+(?:[.,]\d{1,2})?)""").find(raw)
                    if (numMatch != null) {
                        quickAmt = numMatch.groupValues[1]
                    }
                    val wordPart = raw.replace(Regex("""\d+(?:[.,]\d{1,2})?"""), "").trim().lowercase()
                    if (wordPart.length >= 2) {
                        val matched = expenseCats.firstOrNull { it.lowercase().contains(wordPart) }
                        if (matched != null) quickCat = matched
                    }
                },
                label = "Быстрая строка (напр. продукты 1450)"
            )
            MoneyField(quickAmt, { quickAmt = it }, "Сумма ($cur)")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(200L, 500L, 1_000L, 2_000L, 5_000L).forEach { v ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            val curCents = Fmt.parseCents(quickAmt) ?: 0L
                            quickAmt = Fmt.plain(curCents + v * 100L)
                        },
                        label = { Text("+${v}") }
                    )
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
            Button(
                onClick = {
                    val cents = Fmt.parseCents(quickAmt) ?: 0L
                    if (cents > 0L) {
                        vm.quickAddExpense(cents, quickCat)
                        onDismiss()
                    }
                },
                enabled = (Fmt.parseCents(quickAmt) ?: 0L) > 0L,
                modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
                shape = RoundedCornerShape(50)
            ) {
                Text("Записать (+10 XP)", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
