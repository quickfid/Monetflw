package ru.familybudget.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.data.AppSettings
import ru.familybudget.app.data.Deposit
import ru.familybudget.app.data.InterestEntry
import ru.familybudget.app.data.SavingsGoal
import ru.familybudget.app.logic.Deposits
import ru.familybudget.app.logic.Fmt
import java.time.YearMonth

/** Диалог пополнения или задания суммы финансовой подушки. */
@Composable
internal fun CushionEditDialog(
    vm: BudgetViewModel,
    isAdd: Boolean,
    initialInput: String,
    cur: String,
    savingsColor: Color,
    onDismiss: () -> Unit
) {
    var cushionInput by remember(isAdd, initialInput) { mutableStateOf(initialInput) }
    var deductFromCard by remember(isAdd) { mutableStateOf(true) }
    val parsedCushion = Fmt.parseCents(cushionInput)
    val canConfirmCushion = parsedCushion != null && (if (isAdd) parsedCushion > 0L else parsedCushion >= 0L)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(AppIcons.Shield, contentDescription = null, tint = savingsColor, modifier = Modifier.height(20.dp))
                Text(if (isAdd) "Пополнить подушку" else "Сумма в подушке")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (isAdd) "Сколько вы внесли в финансовую подушку?"
                    else "Укажите текущую / стартовую сумму в вашей финансовой подушке (независимо от вкладов):",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MoneyField(cushionInput, { cushionInput = it }, "Сумма ($cur)")
                if (isAdd) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5_000L, 10_000L, 20_000L).forEach { v ->
                            TextButton(onClick = {
                                val curCents = Fmt.parseCents(cushionInput) ?: 0L
                                cushionInput = Fmt.plain(curCents + v * 100L)
                            }) { Text("+${v / 1000}к") }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = deductFromCard, onCheckedChange = { deductFromCard = it })
                        Text("Списать с карты (как перевод, не расход)", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canConfirmCushion,
                onClick = {
                    val cents = parsedCushion ?: return@TextButton
                    if (isAdd) vm.addToCushion(cents, deductFromCard) else vm.setCushionCents(cents)
                    onDismiss()
                }
            ) { Text(if (isAdd) "Внести" else "Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

/** Диалог записи начисленных процентов по вкладу за текущий месяц. */
@Composable
internal fun DepositInterestDialog(
    vm: BudgetViewModel,
    deposit: Deposit,
    suggestedCents: Long,
    settings: AppSettings,
    cur: String,
    onDismiss: () -> Unit
) {
    var amountText by remember(deposit.id, suggestedCents) {
        mutableStateOf(if (suggestedCents > 0) Fmt.plain(suggestedCents) else "")
    }
    val todayNow by vm.today.collectAsState()
    val ymNow = remember(todayNow) { YearMonth.from(todayNow) }
    val parsed = Fmt.parseCents(amountText)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Проценты · ${deposit.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (settings.excludeInterestFromIncome) {
                        "Запишется в историю вклада за ${Fmt.monthTitle(ymNow)} и не будет учитываться в общем доходе за месяц."
                    } else {
                        "Запишется в историю вклада за ${Fmt.monthTitle(ymNow)} и учтётся в общем доходе за месяц."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MoneyField(amountText, { amountText = it }, "Сумма процентов, $cur")
            }
        },
        confirmButton = {
            TextButton(
                enabled = parsed != null && parsed > 0,
                onClick = {
                    if (parsed != null && parsed > 0) {
                        vm.recordDepositInterest(deposit.id, ymNow, parsed)
                        onDismiss()
                    }
                }
            ) { Text("Записать") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

/** Диалог пополнения или снятия с вклада со связкой с банковским счётом. */
@Composable
internal fun DepositTransferDialog(
    vm: BudgetViewModel,
    deposit: Deposit,
    interest: List<InterestEntry>,
    cur: String,
    savingsColor: Color,
    money: (Long, Boolean) -> String,
    initialTopUp: Boolean = true,
    onDismiss: () -> Unit
) {
    val info = Deposits.info(deposit, interest)
    val accountsList by vm.accounts.collectAsState()
    val accountNames = remember(accountsList) { accountsList.map { it.name } }
    var isTopUp by remember(deposit.id, initialTopUp) { mutableStateOf(initialTopUp) }
    var amountText by remember(deposit.id) { mutableStateOf("") }
    var selectedAccount by remember(deposit.id, accountNames) { mutableStateOf(accountNames.firstOrNull().orEmpty()) }
    var linkAccount by remember(deposit.id, accountNames) { mutableStateOf(accountNames.isNotEmpty()) }
    val parsed = Fmt.parseCents(amountText)
    val exceedsBalance = !isTopUp && parsed != null && parsed > info.balance

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(AppIcons.Savings, contentDescription = null, tint = savingsColor, modifier = Modifier.size(20.dp))
                Text(deposit.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.fillMaxWidth().padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(true to "Пополнить", false to "Снять").forEach { (topUpOpt, label) ->
                            val sel = isTopUp == topUpOpt
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { isTopUp = topUpOpt },
                                shape = RoundedCornerShape(50),
                                color = if (sel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                            ) {
                                Box(Modifier.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                Text(
                    "Сейчас на вкладе: ${money(info.balance, true)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MoneyField(
                    amountText,
                    { amountText = it },
                    if (isTopUp) "Сумма пополнения, $cur" else "Сумма снятия, $cur"
                )
                if (exceedsBalance) {
                    Text(
                        "Сумма превышает остаток на вкладе",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.expense()
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(5_000L, 10_000L, 25_000L).forEach { v ->
                        TextButton(onClick = {
                            val curCents = Fmt.parseCents(amountText) ?: 0L
                            val next = curCents + v * 100L
                            amountText = Fmt.plain(if (!isTopUp && info.balance > 0L) minOf(next, info.balance) else next)
                        }) { Text("+${v / 1000}к") }
                    }
                    if (!isTopUp && info.balance > 0L) {
                        TextButton(onClick = { amountText = Fmt.plain(info.balance) }) { Text("Всё") }
                    }
                }
                if (accountNames.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = linkAccount, onCheckedChange = { linkAccount = it })
                        Text(
                            "Отразить переводом по счёту (без учёта в расходах)",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (linkAccount) {
                        ChipPicker(
                            if (isTopUp) "Списать со счёта" else "Зачислить на счёт",
                            selectedAccount,
                            accountNames,
                            { selectedAccount = it }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = parsed != null && parsed > 0L && (isTopUp || (info.balance > 0L && parsed <= info.balance)),
                onClick = {
                    if (parsed != null && parsed > 0L) {
                        vm.transferDeposit(
                            d = deposit,
                            amountCents = parsed,
                            isTopUp = isTopUp,
                            accountName = selectedAccount,
                            linkAccount = linkAccount && accountNames.isNotEmpty()
                        )
                        onDismiss()
                    }
                }
            ) { Text(if (isTopUp) "Пополнить" else "Снять") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

/** Диалог создания/редактирования вклада или накопительного счёта. */
@Composable
internal fun DepositEditDialog(
    vm: BudgetViewModel,
    deposit: Deposit,
    interest: List<InterestEntry>,
    cur: String,
    incomeColor: Color,
    onDismiss: () -> Unit
) {
    val isNew = deposit.id == 0L
    val info = Deposits.info(deposit, interest)
    var name by remember(deposit) { mutableStateOf(deposit.name) }
    var kind by remember(deposit) {
        mutableStateOf(if (deposit.kind.startsWith("Накопительный")) "Накопительный счёт" else "Вклад")
    }
    var balance by remember(deposit) { mutableStateOf(if (isNew) "" else Fmt.plain(info.balance)) }
    var rate by remember(deposit) { mutableStateOf(if (deposit.ratePercent > 0) deposit.ratePercent.toString().replace('.', ',') else "") }
    var period by remember(deposit) { mutableStateOf(if (deposit.ratePeriod == 1) "в месяц" else "в год") }
    var compound by remember(deposit) { mutableStateOf(deposit.compound) }
    var payoutDay by remember(deposit) { mutableStateOf(deposit.payoutDay.coerceIn(1, 31).toString()) }
    val balanceCents = Fmt.parseCents(balance) ?: 0L
    val rateValue = rate.replace(',', '.').toDoubleOrNull() ?: 0.0
    val payoutDayInt = (payoutDay.toIntOrNull() ?: 1).coerceIn(1, 31)
    val draft = deposit.copy(
        name = name.trim(),
        kind = kind,
        ratePercent = rateValue,
        ratePeriod = if (period == "в месяц") 1 else 0,
        compound = compound,
        payoutDay = payoutDayInt
    )
    val preview = Math.round(balanceCents * Deposits.monthlyRate(draft))
    FormDialog(
        title = if (isNew) "Новый вклад" else "Вклад",
        onDismiss = onDismiss,
        confirmEnabled = name.isNotBlank() && rateValue >= 0.0,
        onConfirm = {
            val newBalance: Long? = if (isNew) balanceCents else if (balanceCents != info.balance) balanceCents else null
            vm.saveDeposit(draft, newBalance)
            onDismiss()
        },
        onDelete = if (!isNew) ({ vm.deleteDeposit(deposit); onDismiss() }) else null
    ) {
        TextField2(name, { name = it }, "Название (банк, счёт)")
        ChipPicker("Тип", kind, listOf("Вклад", "Накопительный счёт"), { kind = it })
        MoneyField(balance, { balance = it }, "Сумма сейчас, $cur")
        OutlinedTextField(
            value = rate,
            onValueChange = { v -> if (Regex("^\\d{0,3}([.,]\\d{0,2})?$").matches(v)) rate = v },
            label = { Text("Процент, %") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        ChipPicker("Ставка", period, listOf("в год", "в месяц"), { period = it })
        OutlinedTextField(
            value = payoutDay,
            onValueChange = { v -> payoutDay = v.filter { it.isDigit() }.take(2) },
            label = { Text("День начисления процентов (1–31)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        ChipPicker(
            "Проценты",
            if (compound) "Остаются на вкладе" else "Вывод на карту",
            listOf("Остаются на вкладе", "Вывод на карту"),
            { compound = (it == "Остаются на вкладе") }
        )
        Text("Примерно в месяц: +" + Fmt.money(preview, cur), fontSize = 13.sp, color = incomeColor)
        if (!isNew) Text("Если сумма на самом деле другая, просто впишите верную.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Диалог истории начисленных процентов с возможностью ручной правки. */
@Composable
internal fun DepositHistoryDialog(
    vm: BudgetViewModel,
    deposit: Deposit,
    interest: List<InterestEntry>,
    cur: String,
    incomeColor: Color,
    hidden: Boolean = false,
    onDismiss: () -> Unit
) {
    val info = Deposits.info(deposit, interest)
    var fixing by remember(deposit) { mutableStateOf<InterestEntry?>(null) }
    fun fmtAmount(cents: Long): String = if (hidden) "•••• $cur" else "+" + Fmt.money(cents, cur)
    fun safeYmTitle(ymStr: String): String =
        runCatching { Fmt.monthTitle(YearMonth.parse(ymStr)) }.getOrDefault(ymStr)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Проценты · " + deposit.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Ожидается в этом месяце: ${fmtAmount(info.expectedMonthly)}",
                    color = incomeColor,
                    fontWeight = FontWeight.SemiBold
                )
                if (info.entries.isEmpty()) {
                    Text("Первые проценты придут после конца месяца.", fontSize = 13.sp)
                }
                info.entries.reversed().forEach { e ->
                    Row(
                        Modifier.fillMaxWidth().clickable { fixing = e }.padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(safeYmTitle(e.ym))
                            if (e.manual) {
                                Icon(
                                    imageVector = AppIcons.Edit,
                                    contentDescription = "Исправлено вручную",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.height(13.dp)
                                )
                            }
                        }
                        Text(fmtAmount(e.amountCents), fontWeight = FontWeight.SemiBold)
                    }
                }
                if (info.entries.isNotEmpty()) {
                    Text("Нажмите на месяц, чтобы исправить сумму.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = { TextButton(onClick = { vm.recalcInterest(deposit) }) { Text("Пересчитать") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )
    fixing?.let { e ->
        var amount by remember(e) { mutableStateOf(Fmt.plain(e.amountCents)) }
        FormDialog(
            title = safeYmTitle(e.ym),
            onDismiss = { fixing = null },
            confirmEnabled = Fmt.parseCents(amount) != null,
            onConfirm = { vm.saveInterest(e, Fmt.parseCents(amount) ?: 0L); fixing = null }
        ) {
            MoneyField(amount, { amount = it }, "Пришло процентов, $cur")
        }
    }
}

/** Диалог создания/редактирования финансовой цели (копилки). */
@Composable
internal fun SavingsGoalDialog(
    vm: BudgetViewModel,
    goal: SavingsGoal,
    cur: String,
    onDismiss: () -> Unit
) {
    val isNewGoal = goal.id == 0L
    var title by remember(goal) { mutableStateOf(goal.title) }
    var target by remember(goal) { mutableStateOf(if (goal.targetCents > 0) Fmt.plain(goal.targetCents) else "") }
    var saved by remember(goal) { mutableStateOf(if (goal.savedCents > 0) Fmt.plain(goal.savedCents) else "") }
    val targetCents = Fmt.parseCents(target) ?: 0L
    val savedCents = Fmt.parseCents(saved) ?: 0L
    FormDialog(
        title = if (isNewGoal) "Новая цель" else goal.title,
        onDismiss = onDismiss,
        confirmEnabled = title.isNotBlank() && targetCents > 0L,
        onConfirm = {
            vm.saveGoal(goal.copy(title = title.trim(), targetCents = targetCents, savedCents = savedCents))
            onDismiss()
        },
        onDelete = if (!isNewGoal) ({ vm.deleteGoal(goal.id); onDismiss() }) else null
    ) {
        TextField2(title, { title = it }, "Название цели (например, Отпуск)")
        MoneyField(target, { target = it }, "Нужная сумма, $cur")
        MoneyField(saved, { saved = it }, "Уже накоплено, $cur")
    }
}
