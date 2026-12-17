package ru.familybudget.app.logic

import ru.familybudget.app.data.InstallmentItem
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.Operation
import java.time.LocalDate
import java.time.YearMonth

enum class InstallmentMonthStatus { PAID, CURRENT, OVERDUE, UPCOMING }

data class InstallmentMonthSlot(
    val ym: YearMonth,
    val label: String,
    val status: InstallmentMonthStatus
)

data class InstallmentSchedule(
    val slots: List<InstallmentMonthSlot>,
    val paidCount: Int,
    val totalCount: Int,
    val isPaidForSelectedMonth: Boolean
)

/**
 * Построение помесячного графика рассрочки / сплита и определение оплаченных месяцев.
 */
object Installments {

    fun buildSchedule(
        item: InstallmentItem,
        selectedYm: YearMonth,
        today: LocalDate,
        allOps: List<Operation>,
        mandatory: List<Mandatory>
    ): InstallmentSchedule {
        val currentYm = YearMonth.from(today)
        val parsedEnd = item.endMonth.trim().takeIf { it.isNotBlank() }?.let {
            runCatching { YearMonth.parse(it) }.getOrNull()
        }
        val parsedStart = item.startMonth.trim().takeIf { it.isNotBlank() }?.let {
            runCatching { YearMonth.parse(it) }.getOrNull()
        }

        // Определяем общее количество месяцев-сегментов (ограничиваем разумным максимумом 36 для шкалы)
        val countFromDebt = if (item.totalDebtCents > 0L && item.monthlyPaymentCents > 0L) {
            ((item.totalDebtCents + item.monthlyPaymentCents - 1L) / item.monthlyPaymentCents)
                .coerceIn(1L, 36L).toInt()
        } else 0
        val countFromBounds = if (parsedStart != null && parsedEnd != null && !parsedEnd.isBefore(parsedStart)) {
            ((parsedEnd.year - parsedStart.year) * 12 + (parsedEnd.monthValue - parsedStart.monthValue) + 1).coerceAtLeast(1)
        } else 0

        val totalMonths = when {
            item.paymentsCount > 0 -> item.paymentsCount
            countFromBounds > 0 -> countFromBounds
            countFromDebt > 0 -> countFromDebt
            else -> 1
        }.coerceIn(1, 36)

        // Собираем все месяцы, в которых зафиксирована оплата этой рассрочки:
        // 1) явно в item.paidMonths
        // 2) по операциям расхода (связанный mandatoryId или категория "Сплит и рассрочки" + comment == title)
        val paidYms = HashSet<YearMonth>()
        item.paidMonths.forEach { raw ->
            runCatching { YearMonth.parse(raw.trim()) }.getOrNull()?.let { paidYms.add(it) }
        }
        val titleNorm = item.title.trim().lowercase()
        if (titleNorm.isNotEmpty()) {
            val linkedMandIds = mandatory
                .filter { it.name.trim().lowercase() == titleNorm }
                .map { it.id }
                .toSet()

            allOps.forEach { op ->
                if (op.type != OpType.EXPENSE) return@forEach
                val byMandatory = op.mandatoryId != null && op.mandatoryId in linkedMandIds
                val byComment = op.category.equals("Сплит и рассрочки", ignoreCase = true) &&
                    op.comment.trim().lowercase() == titleNorm
                if (byMandatory || byComment) {
                    paidYms.add(YearMonth.from(LocalDate.ofEpochDay(op.date)))
                }
            }
        }

        // Сколько платежей уже внесено по сумме (на случай, если рассрочка заведена до появления paidMonths)
        val paidByAmount = if (item.monthlyPaymentCents > 0L && item.paidCents > 0L) {
            (item.paidCents / item.monthlyPaymentCents).coerceAtMost(totalMonths.toLong()).toInt()
        } else if (item.totalDebtCents > 0L && item.paidCents >= item.totalDebtCents) {
            totalMonths
        } else 0

        // Определяем стартовый месяц шкалы стабильно (без «плавания» при листании месяцев)
        val startYm = when {
            parsedEnd != null -> parsedEnd.minusMonths((totalMonths - 1).toLong())
            parsedStart != null -> parsedStart
            paidYms.isNotEmpty() -> minOf(paidYms.min(), currentYm)
            else -> currentYm.minusMonths(paidByAmount.toLong().coerceAtMost((totalMonths - 1).toLong()))
        }

        val months = (0 until totalMonths).map { startYm.plusMonths(it.toLong()) }
        val isFullyPaid = item.totalDebtCents > 0L && item.paidCents >= item.totalDebtCents

        // Если часть оплат известна только по сумме paidCents (без явных paidYms), отмечаем первые N неоплаченных слотов
        var extraPaidToAssign = (paidByAmount - months.count { it in paidYms }).coerceAtLeast(0)

        val slots = months.map { ym ->
            val paid = isFullyPaid || ym in paidYms || (extraPaidToAssign > 0 && run {
                extraPaidToAssign--
                true
            })
            val status = when {
                paid -> InstallmentMonthStatus.PAID
                ym.isBefore(currentYm) -> InstallmentMonthStatus.OVERDUE
                ym == currentYm -> InstallmentMonthStatus.CURRENT
                else -> InstallmentMonthStatus.UPCOMING
            }
            InstallmentMonthSlot(
                ym = ym,
                label = Fmt.shortMonth(ym.monthValue),
                status = status
            )
        }

        val paidCount = slots.count { it.status == InstallmentMonthStatus.PAID }
        val isPaidSelected = isFullyPaid ||
            selectedYm in paidYms ||
            slots.any { it.ym == selectedYm && it.status == InstallmentMonthStatus.PAID }

        return InstallmentSchedule(
            slots = slots,
            paidCount = paidCount,
            totalCount = slots.size,
            isPaidForSelectedMonth = isPaidSelected
        )
    }
}
