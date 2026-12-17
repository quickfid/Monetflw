package ru.familybudget.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.data.InstallmentItem
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.data.Operation
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.InstallmentMonthStatus
import ru.familybudget.app.logic.InstallmentSchedule
import ru.familybudget.app.logic.Installments
import java.time.LocalDate
import java.time.YearMonth

/**
 * Карточка «Рассрочки и сплит» на Главной с помесячной сегментированной шкалой прогресса,
 * отметкой оплаченных месяцев, защитой от двойной оплаты и формой редактирования.
 */
@Composable
internal fun HomeInstallmentsCard(
    vm: BudgetViewModel,
    installments: List<InstallmentItem>,
    mandatory: List<Mandatory>,
    allOps: List<Operation>,
    ym: YearMonth,
    today: LocalDate,
    iconOverrides: Map<String, String>,
    cur: String,
    money: (Long, Boolean) -> String
) {
    val incomeColor = AppColors.income()
    val warnColor = AppColors.warning()
    val expenseColor = AppColors.expense()
    var editInstallment by remember { mutableStateOf<InstallmentItem?>(null) }
    var showInstallmentDialog by remember { mutableStateOf(false) }
    val totalRemaining = installments.sumOf { (it.totalDebtCents - it.paidCents).coerceAtLeast(0L) }

    if (showInstallmentDialog) {
        val curItem = editInstallment
        var title by remember(curItem) { mutableStateOf(curItem?.title.orEmpty()) }
        var debt by remember(curItem) {
            val v = curItem?.let { (it.totalDebtCents - it.paidCents).coerceAtLeast(0L) } ?: 0L
            mutableStateOf(if (v > 0L) Fmt.plain(v) else "")
        }
        var monthly by remember(curItem) {
            val v = curItem?.monthlyPaymentCents ?: 0L
            mutableStateOf(if (v > 0L) Fmt.plain(v) else "")
        }
        var payDay by remember(curItem) { mutableStateOf((curItem?.paymentDay ?: 10).toString()) }
        var paymentsCountText by remember(curItem) {
            val c = curItem?.paymentsCount ?: 0
            mutableStateOf(if (c > 0) c.toString() else "")
        }
        var endMonth by remember(curItem) { mutableStateOf(curItem?.endMonth.orEmpty()) }
        var linkToMandatory by remember(curItem) { mutableStateOf(curItem?.linkToMandatory ?: false) }
        var comment by remember(curItem) { mutableStateOf(curItem?.comment.orEmpty()) }
        val debtCents = Fmt.parseCents(debt) ?: 0L
        val monthlyCents = Fmt.parseCents(monthly) ?: 0L
        val dayNum = payDay.toIntOrNull()?.coerceIn(1, 31) ?: 10
        val pCount = paymentsCountText.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val validEndMonth = endMonth.isBlank() || runCatching { YearMonth.parse(endMonth.trim()) }.isSuccess

        FormDialog(
            title = if (curItem == null) "Новая рассрочка / сплит" else "Рассрочка / сплит",
            onDismiss = { showInstallmentDialog = false; editInstallment = null },
            confirmEnabled = title.isNotBlank() && (curItem != null || debtCents > 0L) && validEndMonth,
            onConfirm = {
                val prevPaid = curItem?.paidCents ?: 0L
                val prevRem = curItem?.let { (it.totalDebtCents - it.paidCents).coerceAtLeast(0L) } ?: 0L
                val (nextTotal, nextPaid) = if (curItem != null && debtCents == prevRem) {
                    curItem.totalDebtCents to prevPaid
                } else {
                    (debtCents + prevPaid) to prevPaid
                }
                val cleanEnd = endMonth.trim()
                val nextStart = curItem?.startMonth?.takeIf { it.isNotBlank() }
                    ?: if (cleanEnd.isNotBlank() && pCount > 0) {
                        runCatching { YearMonth.parse(cleanEnd).minusMonths((pCount - 1).toLong()).toString() }
                            .getOrDefault(ym.toString())
                    } else ym.toString()
                vm.saveInstallment(
                    InstallmentItem(
                        id = curItem?.id ?: 0L,
                        title = title.trim(),
                        totalDebtCents = nextTotal,
                        paidCents = nextPaid,
                        monthlyPaymentCents = monthlyCents,
                        paymentDay = dayNum,
                        comment = comment.trim(),
                        paymentsCount = pCount,
                        endMonth = cleanEnd,
                        linkToMandatory = linkToMandatory,
                        startMonth = nextStart,
                        paidMonths = curItem?.paidMonths ?: emptySet()
                    )
                )
                showInstallmentDialog = false
                editInstallment = null
            },
            onDelete = if (curItem != null) ({
                vm.deleteInstallment(curItem.id)
                showInstallmentDialog = false
                editInstallment = null
            }) else null
        ) {
            TextField2(title, { title = it }, "Название (напр. Яндекс Сплит, iPhone)")
            MoneyField(debt, { debt = it }, "Остаток долга, $cur")
            MoneyField(monthly, { monthly = it }, "Платёж в месяц, $cur")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = payDay,
                    onValueChange = { if (it.length <= 2 && it.all { ch -> ch.isDigit() }) payDay = it },
                    label = { Text("Число (1–31)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = paymentsCountText,
                    onValueChange = { v ->
                        if (v.length <= 3 && v.all { ch -> ch.isDigit() }) {
                            paymentsCountText = v
                            val n = v.toIntOrNull()
                            if (n != null && n > 0) {
                                val baseStart = curItem?.startMonth?.takeIf { it.isNotBlank() }?.let { raw ->
                                    runCatching { YearMonth.parse(raw) }.getOrNull()
                                } ?: ym
                                endMonth = baseStart.plusMonths((n - 1).toLong()).toString()
                            }
                        }
                    },
                    label = { Text("Кол-во платежей") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            TextField2(endMonth, { endMonth = it }, "Дата окончания (ГГГГ-ММ)")
            Row(
                Modifier.fillMaxWidth().clickable { linkToMandatory = !linkToMandatory }.padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Checkbox(checked = linkToMandatory, onCheckedChange = { linkToMandatory = it })
                Column(Modifier.weight(1f)) {
                    Text("Добавить в обязательные платежи", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(
                        "Появится в «Платежах в этом месяце» с галочкой и учтётся в лимите",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            TextField2(comment, { comment = it }, "Комментарий (опционально)", singleLine = false)
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Sheet.glass(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, Sheet.border())
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryBadge("Сплит и рассрочки", iconOverrides, size = 32.dp)
                    Column {
                        Text("Рассрочки и сплит", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (installments.isEmpty()) "Добавьте рассрочку или сплит"
                            else if (totalRemaining == 0L) "Все рассрочки погашены ✓"
                            else "Остаток долга: ${money(totalRemaining, false)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (installments.isNotEmpty() && totalRemaining == 0L) incomeColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(onClick = { editInstallment = null; showInstallmentDialog = true }) {
                    Text("+ Добавить")
                }
            }
            installments.sortedBy { it.paymentDay }.forEach { inst ->
                val rem = (inst.totalDebtCents - inst.paidCents).coerceAtLeast(0L)
                val schedule = remember(inst, ym, today, allOps, mandatory) {
                    Installments.buildSchedule(inst, ym, today, allOps, mandatory)
                }
                val paidThisMonth = schedule.isPaidForSelectedMonth
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { editInstallment = inst; showInstallmentDialog = true }
                        .padding(vertical = 3.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f).padding(end = 6.dp)) {
                            Text(
                                inst.title,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = buildString {
                                if (rem == 0L) {
                                    append("Погашено ✓")
                                } else {
                                    append("до ${inst.paymentDay} числа")
                                    if (inst.monthlyPaymentCents > 0L) append(" · ${money(inst.monthlyPaymentCents, false)}/мес")
                                    if (schedule.totalCount > 1) append(" · ${schedule.paidCount}/${schedule.totalCount} мес.")
                                }
                                if (inst.comment.isNotBlank()) append(" · ${inst.comment}")
                            }
                            Text(
                                sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                if (rem == 0L) "0" else money(rem, false),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (rem == 0L) incomeColor else warnColor
                            )
                            if (rem > 0L && inst.monthlyPaymentCents > 0L) {
                                if (paidThisMonth) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = incomeColor.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            "✓ Оплачено",
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = incomeColor,
                                            maxLines = 1
                                        )
                                    }
                                } else {
                                    val payNowAmount = minOf(inst.monthlyPaymentCents, rem)
                                    Button(
                                        onClick = { vm.payInstallment(inst.id, payNowAmount, ym) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.onSurface,
                                            contentColor = MaterialTheme.colorScheme.surface
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                                    ) {
                                        Text("Оплатить", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }

                    SegmentedInstallmentProgress(
                        schedule = schedule,
                        paidColor = incomeColor,
                        currentColor = warnColor,
                        overdueColor = expenseColor
                    )
                }
            }
        }
    }
}

/**
 * Помесячная сегментированная шкала прогресса рассрочки:
 * каждый месяц — отдельный блок, который отмечается после оплаты.
 */
@Composable
private fun SegmentedInstallmentProgress(
    schedule: InstallmentSchedule,
    paidColor: Color,
    currentColor: Color,
    overdueColor: Color
) {
    val slots = schedule.slots
    if (slots.isEmpty()) return
    val showAllLabels = slots.size <= 8
    val showCompactLabels = slots.size in 9..12
    val trackBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val subtleText = MaterialTheme.colorScheme.onSurfaceVariant

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (slots.size > 12) 2.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            slots.forEach { slot ->
                val fillColor = when (slot.status) {
                    InstallmentMonthStatus.PAID -> paidColor
                    InstallmentMonthStatus.CURRENT -> currentColor.copy(alpha = 0.28f)
                    InstallmentMonthStatus.OVERDUE -> overdueColor.copy(alpha = 0.35f)
                    InstallmentMonthStatus.UPCOMING -> trackBg
                }
                val borderColor = when (slot.status) {
                    InstallmentMonthStatus.PAID -> paidColor
                    InstallmentMonthStatus.CURRENT -> currentColor
                    InstallmentMonthStatus.OVERDUE -> overdueColor
                    InstallmentMonthStatus.UPCOMING -> Color.Transparent
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (showAllLabels) 10.dp else 8.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(fillColor)
                            .then(
                                if (borderColor != Color.Transparent) {
                                    Modifier.border(1.dp, borderColor, RoundedCornerShape(5.dp))
                                } else Modifier
                            )
                    )
                    if (showAllLabels || showCompactLabels) {
                        val labelText = when {
                            slot.status == InstallmentMonthStatus.PAID && showAllLabels -> "${slot.label}✓"
                            else -> slot.label
                        }
                        Text(
                            text = labelText,
                            fontSize = if (showAllLabels) 9.5.sp else 8.5.sp,
                            lineHeight = 11.sp,
                            fontWeight = if (slot.status == InstallmentMonthStatus.PAID || slot.status == InstallmentMonthStatus.CURRENT) {
                                FontWeight.SemiBold
                            } else FontWeight.Normal,
                            color = when (slot.status) {
                                InstallmentMonthStatus.PAID -> paidColor
                                InstallmentMonthStatus.CURRENT -> currentColor
                                InstallmentMonthStatus.OVERDUE -> overdueColor
                                InstallmentMonthStatus.UPCOMING -> subtleText.copy(alpha = 0.72f)
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
        if (!showAllLabels && !showCompactLabels) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val first = slots.first().ym
                val last = slots.last().ym
                Text(
                    "${Fmt.shortMonth(first.monthValue)} ${first.year % 100}",
                    style = MaterialTheme.typography.labelSmall,
                    color = subtleText
                )
                Text(
                    "Оплачено ${schedule.paidCount} из ${schedule.totalCount} мес.",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = if (schedule.paidCount == schedule.totalCount) paidColor else subtleText
                )
                Text(
                    "${Fmt.shortMonth(last.monthValue)} ${last.year % 100}",
                    style = MaterialTheme.typography.labelSmall,
                    color = subtleText
                )
            }
        }
    }
}
