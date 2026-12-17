package ru.familybudget.app.logic

import ru.familybudget.app.data.Deposit
import ru.familybudget.app.data.InterestEntry
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth

data class DepositInfo(
    val deposit: Deposit,
    /** Сумма сейчас: для вклада с капитализацией — тело плюс начисленные проценты, иначе — тело вклада. */
    val balance: Long,
    /** Сколько ожидается в этом месяце (придёт в день выплаты или после конца месяца). */
    val expectedMonthly: Long,
    /** Сколько процентов уже пришло за всё время. */
    val received: Long,
    val entries: List<InterestEntry>
)

object Deposits {
    private const val MAX_MISSING_MONTHS = 600
    private val BD_100 = BigDecimal(100)
    private val BD_12 = BigDecimal(12)

    /** Ставка за один месяц в долях (0,005 = 0,5%). Годовая ставка делится на 12. */
    fun monthlyRate(d: Deposit): Double {
        if (!d.ratePercent.isFinite() || d.ratePercent <= 0.0) return 0.0
        return if (d.ratePeriod == 1) d.ratePercent / 100.0 else d.ratePercent / 100.0 / 12.0
    }

    private fun calcMonthlyInterestCents(baseCents: Long, d: Deposit): Long {
        if (baseCents <= 0L || !d.ratePercent.isFinite() || d.ratePercent <= 0.0) return 0L
        val rate = BigDecimal.valueOf(d.ratePercent)
            .divide(BD_100, MathContext.DECIMAL128)
            .let { if (d.ratePeriod == 1) it else it.divide(BD_12, MathContext.DECIMAL128) }
        return BigDecimal.valueOf(baseCents)
            .multiply(rate, MathContext.DECIMAL128)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /**
     * Проценты за все завершённые месяцы после базового (и текущий месяц, если наступил payoutDay при переданном [today]),
     * которых ещё нет в списке.
     * Уже существующие (в том числе за месяцы <= baselineYm и исправленные вручную) сохраняются и учитываются в капитализации.
     */
    fun missing(
        d: Deposit,
        existing: List<InterestEntry>,
        now: YearMonth,
        today: LocalDate? = null
    ): List<InterestEntry> {
        val baseline = runCatching { YearMonth.parse(d.baselineYm) }.getOrNull() ?: return emptyList()
        val mine = existing.filter { it.depositId == d.id }
        val byYm = mine.associateBy { it.ym }
        val baselineStr = baseline.toString()
        // Учитываем проценты, начисленные ранее (<= baselineYm), чтобы после пополнения/корректировки не терялась капитализация.
        var sum = mine.filter { it.ym <= baselineStr }.sumOf { it.amountCents }

        val includeCurrentMonth = today != null &&
            YearMonth.from(today) == now &&
            baseline.isBefore(now) &&
            today.dayOfMonth >= d.payoutDay.coerceIn(1, now.lengthOfMonth())
        val endExclusive = if (includeCurrentMonth) now.plusMonths(1) else now

        val out = ArrayList<InterestEntry>()
        var month = baseline.plusMonths(1)
        var steps = 0
        while (month.isBefore(endExclusive) && steps < MAX_MISSING_MONTHS) {
            steps++
            val ymKey = month.toString()
            val found = byYm[ymKey]
            if (found != null) {
                sum += found.amountCents
            } else {
                val base = if (d.compound) (d.principalCents + sum).coerceAtLeast(0L) else d.principalCents.coerceAtLeast(0L)
                val amount = calcMonthlyInterestCents(base, d)
                out.add(InterestEntry(depositId = d.id, ym = ymKey, amountCents = amount))
                sum += amount
            }
            month = month.plusMonths(1)
        }
        return out
    }

    fun info(d: Deposit, allEntries: List<InterestEntry>): DepositInfo {
        val mine = allEntries.filter { it.depositId == d.id }.sortedBy { it.ym }
        val received = mine.sumOf { it.amountCents }
        val balance = (if (d.compound) d.principalCents + received else d.principalCents).coerceAtLeast(0L)
        return DepositInfo(d, balance, calcMonthlyInterestCents(balance, d), received, mine)
    }

    fun rateText(d: Deposit): String {
        val safeRate = if (d.ratePercent.isFinite() && d.ratePercent >= 0.0) d.ratePercent else 0.0
        val v = BigDecimal.valueOf(safeRate)
            .setScale(2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
            .replace('.', ',')
        return v + if (d.ratePeriod == 1) "% в месяц" else "% годовых"
    }
}
