package ru.familybudget.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.data.InstallmentItem
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.data.OpType
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.MonthData
import java.time.YearMonth

/**
 * Карточка «Рассрочки и сплит» на Главной с рабочим прогрессом погашения,
 * защитой от двойной оплаты в одном месяце и формой редактирования.
 */
@Composable
internal fun HomeInstallmentsCard(
    vm: BudgetViewModel,
    installments: List<InstallmentItem>,
    mandatory: List<Mandatory>,
    md: MonthData,
    iconOverrides: Map<String, String>,
    cur: String,
    money: (Long, Boolean) -> String
) {
    val incomeColor = AppColors.income()
    val warnColor = AppColors.warning()
    var editInstallment by remember { mutableStateOf<InstallmentItem?>(null) }
    var showInstallmentDialog by remember { mutableStateOf(false) }
    val totalRemaining = installments.sumOf { (it.totalDebtCents - it.paidCents).coerceAtLeast(0L) }

    // Определяем, какие рассрочки уже оплачены в выбранном месяце (по галочке обязательных или по кнопке «Оплатить»)
    val paidThisMonthTitles = remember(mandatory, md) {
        val set = HashSet<String>()
        mandatory.filter { it.id in md.paid }.forEach { set.add(it.name.trim().lowercase()) }
        md.ops.filter { it.type == OpType.EXPENSE && it.category.equals("Сплит и рассрочки", ignoreCase = true) }
            .forEach { if (it.comment.isNotBlank()) set.add(it.comment.trim().lowercase()) }
        set
    }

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
        val validEndMonth = endMonth.isBlank() || endMonth.trim().matches(Regex("^\\d{4}-\\d{2}$"))

        FormDialog(
            title = if (curItem == null) "Новая рассрочка / сплит" else "Рассрочка / сплит",
            onDismiss = { showInstallmentDialog = false; editInstallment = null },
            confirmEnabled = title.isNotBlank() && debtCents > 0L && validEndMonth,
            onConfirm = {
                val prevPaid = curItem?.paidCents ?: 0L
                val prevRem = curItem?.let { (it.totalDebtCents - it.paidCents).coerceAtLeast(0L) } ?: 0L
                val (nextTotal, nextPaid) = if (curItem != null && debtCents == prevRem) {
                    curItem.totalDebtCents to prevPaid
                } else {
                    (debtCents + prevPaid) to prevPaid
                }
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
                        endMonth = endMonth.trim(),
                        linkToMandatory = linkToMandatory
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
                                endMonth = YearMonth.now().plusMonths((n - 1).toLong()).toString()
                            }
                        }
                    },
                    label = { Text("Кол-во платежей") },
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
        shape = RoundedCornerShape(22.dp),
        color = Sheet.glass(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryBadge("Сплит и рассрочки", iconOverrides, size = 30.dp)
                    Column {
                        Text("Рассрочки и сплит", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (installments.isEmpty()) "Добавьте рассрочку или сплит"
                            else if (totalRemaining == 0L) "Все рассрочки погашены ✅"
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
                val paidThisMonth = inst.title.trim().lowercase() in paidThisMonthTitles
                val targetProgress = when {
                    rem == 0L -> 1f
                    inst.totalDebtCents > 0L -> (inst.paidCents.toFloat() / inst.totalDebtCents).coerceIn(0f, 1f)
                    else -> 0f
                }
                val animProgress by animateFloatAsState(
                    targetValue = targetProgress,
                    animationSpec = tween(420),
                    label = "instProg_${inst.id}"
                )
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { editInstallment = inst; showInstallmentDialog = true }
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f).padding(end = 6.dp)) {
                            Text(inst.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val sub = buildString {
                                if (rem == 0L) {
                                    append("Погашено ✅")
                                } else {
                                    append("до ${inst.paymentDay} числа")
                                    if (inst.monthlyPaymentCents > 0L) append(" · ${money(inst.monthlyPaymentCents, false)}/мес")
                                    if (inst.endMonth.isNotBlank()) append(" · до ${inst.endMonth}")
                                }
                                if (inst.comment.isNotBlank()) append(" · ${inst.comment}")
                            }
                            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                if (rem == 0L) "0" else money(rem, false),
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
                                            "✅ Оплачено",
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = incomeColor,
                                            maxLines = 1
                                        )
                                    }
                                } else {
                                    Button(
                                        onClick = { vm.payInstallment(inst.id, inst.monthlyPaymentCents) },
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFFD97706),
                                            contentColor = Color.White
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                                    ) {
                                        Text("Оплатить", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { animProgress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = if (rem == 0L || paidThisMonth) incomeColor else warnColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                }
            }
        }
    }
}
