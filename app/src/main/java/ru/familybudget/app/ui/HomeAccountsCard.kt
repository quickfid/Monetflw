package ru.familybudget.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.data.Account
import ru.familybudget.app.data.Operation
import ru.familybudget.app.logic.DepositInfo
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.Stats

/**
 * Карточка «Мои деньги» (карты, наличные, вклады, накопительные счета и финансовая подушка)
 * с честным общим капиталом и ручной корректировкой остатков.
 */
@Composable
internal fun AccountsAndSavingsCard(
    vm: BudgetViewModel,
    accounts: List<Account>,
    ops: List<Operation>,
    depositInfos: List<DepositInfo>,
    savings: Long,
    cushionCents: Long,
    cur: String,
    money: (Long, Boolean) -> String
) {
    val incomeColor = AppColors.income()
    val expenseColor = AppColors.expense()
    val savingsColor = AppColors.savings()
    var showAdjustDialog by remember { mutableStateOf(false) }
    val accBalances = remember(accounts, ops) {
        accounts.map { it to Stats.accountBalance(it, ops) }
    }
    val cardsTotal = accBalances.sumOf { it.second }
    val depositsOnlyTotal = depositInfos.filter { !it.deposit.kind.startsWith("Накопительный") }.sumOf { it.balance }
    val savingsAccTotal = depositInfos.filter { it.deposit.kind.startsWith("Накопительный") }.sumOf { it.balance }
    val grandTotal = cardsTotal + savings + cushionCents

    if (showAdjustDialog) {
        val accInputs = remember(showAdjustDialog) {
            mutableStateMapOf<Long, String>().apply {
                accBalances.forEach { (acc, bal) ->
                    put(acc.id, if (bal >= 0L) Fmt.plain(bal) else "0")
                }
            }
        }
        val editedAccIds = remember(showAdjustDialog) { mutableStateMapOf<Long, Boolean>() }
        val depInputs = remember(showAdjustDialog) {
            mutableStateMapOf<Long, String>().apply {
                depositInfos.forEach { info ->
                    put(info.deposit.id, Fmt.plain(info.balance.coerceAtLeast(0L)))
                }
            }
        }
        val editedDepIds = remember(showAdjustDialog) { mutableStateMapOf<Long, Boolean>() }
        var cushionInput by remember(showAdjustDialog) { mutableStateOf(Fmt.plain(cushionCents.coerceAtLeast(0L))) }
        var cushionEdited by remember(showAdjustDialog) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAdjustDialog = false },
            title = { Text("Скорректировать счета") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (accBalances.isNotEmpty()) {
                        Text("Карты и наличные", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        accBalances.forEach { (acc, _) ->
                            MoneyField(
                                value = accInputs[acc.id].orEmpty(),
                                onChange = {
                                    accInputs[acc.id] = it
                                    editedAccIds[acc.id] = true
                                },
                                label = "${acc.name} ($cur)"
                            )
                        }
                    }
                    if (depositInfos.isNotEmpty()) {
                        Text("Вклады и накопительные", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        depositInfos.forEach { info ->
                            MoneyField(
                                value = depInputs[info.deposit.id].orEmpty(),
                                onChange = {
                                    depInputs[info.deposit.id] = it
                                    editedDepIds[info.deposit.id] = true
                                },
                                label = "${info.deposit.name} ($cur)"
                            )
                        }
                    }
                    Text("Подушка безопасности", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    MoneyField(
                        value = cushionInput,
                        onChange = {
                            cushionInput = it
                            cushionEdited = true
                        },
                        label = "Подушка ($cur)"
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    accBalances.forEach { (acc, curBal) ->
                        if (editedAccIds[acc.id] == true) {
                            val raw = accInputs[acc.id].orEmpty()
                            val target = if (raw.isBlank()) 0L else Fmt.parseCents(raw)
                            if (target != null && target != curBal) {
                                val deltaOps = curBal - acc.initialCents
                                vm.saveAccount(acc.copy(initialCents = target - deltaOps), acc.name)
                            }
                        }
                    }
                    depositInfos.forEach { info ->
                        if (editedDepIds[info.deposit.id] == true) {
                            val raw = depInputs[info.deposit.id].orEmpty()
                            val target = if (raw.isBlank()) 0L else Fmt.parseCents(raw)
                            if (target != null && target != info.balance) {
                                vm.saveDeposit(info.deposit, target)
                            }
                        }
                    }
                    if (cushionEdited) {
                        val target = if (cushionInput.isBlank()) 0L else Fmt.parseCents(cushionInput)
                        if (target != null && target != cushionCents) {
                            vm.setCushionCents(target)
                        }
                    }
                    showAdjustDialog = false
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { showAdjustDialog = false }) { Text("Отмена") }
            }
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = AppRadius.cardShape,
        color = Sheet.glass(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = Sheet.cardBorder(),
        shadowElevation = Sheet.cardElevation()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Мои деньги",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Всего: ${money(grandTotal, false)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (grandTotal >= 0L) incomeColor else expenseColor
                    )
                }
                TextButton(onClick = { showAdjustDialog = true }) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(AppIcons.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text("Изменить")
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(AppIcons.Card, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                    Text("Карты и наличные", style = MaterialTheme.typography.bodyMedium)
                }
                Text(money(cardsTotal, false), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
            if (depositsOnlyTotal > 0L) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(AppIcons.Bank, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                        Text("Вклады", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(money(depositsOnlyTotal, false), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }
            if (savingsAccTotal > 0L) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(AppIcons.Wallet, contentDescription = null, tint = savingsColor, modifier = Modifier.size(17.dp))
                        Text("Накопительные счета", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(money(savingsAccTotal, false), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }
            if (cushionCents > 0L) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(AppIcons.Shield, contentDescription = null, tint = savingsColor, modifier = Modifier.size(17.dp))
                        Text("Подушка безопасности", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(money(cushionCents, false), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = savingsColor)
                }
            }
        }
    }
}
