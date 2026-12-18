package ru.familybudget.app.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.familybudget.app.data.Account
import ru.familybudget.app.data.AppSettings
import ru.familybudget.app.data.Category
import ru.familybudget.app.data.InterestEntry
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.Operation
import java.time.LocalDate
import java.time.YearMonth

class BudgetControlTest {

    private fun makeMonthData(
        ops: List<Operation>,
        mandatory: List<Mandatory> = emptyList(),
        ym: YearMonth = YearMonth.of(2026, 5),
        today: LocalDate = LocalDate.of(2026, 5, 9),
        monthlyIncome: Long = 150_000_00L
    ): Pair<MonthData, AppSettings> {
        val settings = AppSettings(monthlyIncome = monthlyIncome)
        val md = Plans.monthData(
            ops = ops,
            accounts = listOf(Account(id = 1, name = "Карта", initialCents = 0L)),
            mandatory = mandatory,
            plans = emptyList(),
            categories = listOf(Category(id = 1, name = "Продукты", isIncome = false, limitCents = 0L)),
            settings = settings,
            ym = ym,
            today = today
        )
        return md to settings
    }

    @Test
    fun `mandatory payments are not subtracted twice when paid`() {
        val today = LocalDate.of(2026, 5, 9)
        val rent = Mandatory(id = 1, name = "Аренда квартиры", day = 5, amountCents = 50_000_00L)
        val (mdUnpaid, st) = makeMonthData(
            ops = listOf(
                Operation(id = 1, date = today.toEpochDay(), amountCents = 10_000_00L, type = OpType.EXPENSE, category = "Продукты", account = "Карта", person = "Антон")
            ),
            mandatory = listOf(rent),
            today = today,
            monthlyIncome = 150_000_00L
        )
        val snapUnpaid = BudgetControl.compute(mdUnpaid, st, today)

        val (mdPaid, _) = makeMonthData(
            ops = listOf(
                Operation(id = 1, date = today.toEpochDay(), amountCents = 10_000_00L, type = OpType.EXPENSE, category = "Продукты", account = "Карта", person = "Антон"),
                Operation(id = 2, date = today.toEpochDay(), amountCents = 50_000_00L, type = OpType.EXPENSE, category = "Аренда квартиры", account = "Карта", person = "Антон", mandatoryId = 1L)
            ),
            mandatory = listOf(rent),
            today = today,
            monthlyIncome = 150_000_00L
        )
        val snapPaid = BudgetControl.compute(mdPaid, st, today)

        assertEquals(100_000_00L, snapUnpaid.monthlyLimit)
        assertEquals(90_000_00L, snapUnpaid.remainingMonth)
        assertEquals(snapUnpaid.remainingMonth, snapPaid.remainingMonth)
        assertEquals(snapUnpaid.dailyLimit, snapPaid.dailyLimit)
    }

    @Test
    fun `daily and weekly limits and today spending match spec`() {
        val today = LocalDate.of(2026, 5, 9) // 23 дня осталось (9..31 включительно)
        val (md, st) = makeMonthData(
            ops = listOf(
                Operation(id = 1, date = LocalDate.of(2026, 5, 5).toEpochDay(), amountCents = 15_416_00L, type = OpType.EXPENSE, category = "Продукты", account = "Карта", person = "Антон"),
                Operation(id = 2, date = today.toEpochDay(), amountCents = 2_000_00L, type = OpType.EXPENSE, category = "Кофейни и пекарни", account = "Карта", person = "Антон")
            ),
            today = today,
            monthlyIncome = 103_300_00L
        )
        val snap = BudgetControl.compute(md, st, today)

        assertEquals(23, snap.daysLeft)
        assertEquals(103_300_00L, snap.monthlyLimit)
        assertEquals(17_416_00L, snap.spentMonth)
        assertEquals(85_884_00L, snap.remainingMonth)
        assertEquals(2_000_00L, snap.spentToday)
        assertTrue(snap.weeklyLimit <= snap.remainingMonth)
        assertEquals(BudgetPaceStatus.ON_TRACK, snap.status)
    }

    @Test
    fun `zero budget does not divide by zero`() {
        val today = LocalDate.of(2026, 5, 9)
        val (md, st) = makeMonthData(ops = emptyList(), today = today, monthlyIncome = 0L)
        val snap = BudgetControl.compute(md, st, today)

        assertEquals(0L, snap.monthlyLimit)
        assertEquals(0L, snap.dailyLimit)
        assertEquals(0L, snap.weeklyLimit)
        assertEquals(BudgetPaceStatus.NO_BUDGET, snap.status)
    }

    @Test
    fun `exceeded budget sets EXCEEDED status`() {
        val today = LocalDate.of(2026, 5, 10)
        val (md, st) = makeMonthData(
            ops = listOf(
                Operation(id = 1, date = today.toEpochDay(), amountCents = 60_000_00L, type = OpType.EXPENSE, category = "Продукты", account = "Карта", person = "Антон")
            ),
            today = today,
            monthlyIncome = 50_000_00L
        )
        val snap = BudgetControl.compute(md, st, today)
        assertEquals(BudgetPaceStatus.EXCEEDED, snap.status)
        assertEquals(-10_000_00L, snap.remainingMonth)
    }

    @Test
    fun `leap year february has 29 days`() {
        val today = LocalDate.of(2028, 2, 1)
        val (md, st) = makeMonthData(ops = emptyList(), ym = YearMonth.of(2028, 2), today = today, monthlyIncome = 29_000_00L)
        val snap = BudgetControl.compute(md, st, today)
        assertEquals(29, snap.daysInMonth)
        assertEquals(29, snap.daysLeft)
        assertEquals(1_000_00L, snap.dailyLimit)
    }

    @Test
    fun `manually paid mandatory payment without mandatoryId is not subtracted twice`() {
        val today = LocalDate.of(2026, 5, 9)
        val rent = Mandatory(id = 1, name = "Аренда квартиры", day = 5, amountCents = 50_000_00L, category = "Аренда квартиры")
        val (mdUnpaid, st) = makeMonthData(
            ops = listOf(
                Operation(id = 1, date = today.toEpochDay(), amountCents = 10_000_00L, type = OpType.EXPENSE, category = "Продукты", account = "Карта", person = "Антон")
            ),
            mandatory = listOf(rent),
            today = today,
            monthlyIncome = 150_000_00L
        )
        val snapUnpaid = BudgetControl.compute(mdUnpaid, st, today)

        // Оплата аренды записана вручную / через бота без привязки mandatoryId
        val (mdManualPaid, _) = makeMonthData(
            ops = listOf(
                Operation(id = 1, date = today.toEpochDay(), amountCents = 10_000_00L, type = OpType.EXPENSE, category = "Продукты", account = "Карта", person = "Антон"),
                Operation(id = 2, date = today.toEpochDay(), amountCents = 50_000_00L, type = OpType.EXPENSE, category = "Аренда квартиры", account = "Карта", person = "Антон", mandatoryId = null)
            ),
            mandatory = listOf(rent),
            today = today,
            monthlyIncome = 150_000_00L
        )
        val snapManualPaid = BudgetControl.compute(mdManualPaid, st, today)

        assertTrue(1L in mdManualPaid.paid)
        assertTrue(2L in mdManualPaid.mandatoryOpIds)
        assertEquals(snapUnpaid.monthlyLimit, snapManualPaid.monthlyLimit)
        assertEquals(snapUnpaid.spentMonth, snapManualPaid.spentMonth)
        assertEquals(snapUnpaid.remainingMonth, snapManualPaid.remainingMonth)
    }

    @Test
    fun `expired mandatory installment is excluded from current month budget`() {
        val today = LocalDate.of(2026, 5, 9)
        val ym = YearMonth.of(2026, 5)
        val split = Mandatory(id = 7, name = "Сплит телефон", day = 10, amountCents = 15_000_00L, category = "Сплит и рассрочки")
        val settings = AppSettings(
            monthlyIncome = 100_000_00L,
            mandatoryEndMonths = mapOf("сплит телефон" to "2026-04")
        )
        val md = Plans.monthData(
            ops = emptyList(),
            accounts = listOf(Account(id = 1, name = "Карта", initialCents = 0L)),
            mandatory = listOf(split),
            plans = emptyList(),
            categories = emptyList(),
            settings = settings,
            ym = ym,
            today = today
        )
        val snap = BudgetControl.compute(md, settings, today)
        assertEquals(0L, snap.mandatoryTotal)
        assertEquals(100_000_00L, snap.monthlyLimit)
    }

    @Test
    fun `extra income increases budget without double counting fixed salary`() {
        val today = LocalDate.of(2026, 5, 15)
        val day = today.toEpochDay()
        val ops = listOf(
            Operation(id = 1, date = day, amountCents = 100_000_00L, type = OpType.INCOME, category = "Зарплата", account = "Карта"),
            Operation(id = 2, date = day, amountCents = 30_000_00L, type = OpType.INCOME, category = "Премия", account = "Карта")
        )
        val (md, st) = makeMonthData(ops = ops, today = today, monthlyIncome = 100_000_00L)
        val snap = BudgetControl.compute(md, st, today)

        // Зарплата 100k не задваивается с фиксом 100k, а премия 30k прибавляется сверху = 130k
        assertEquals(130_000_00L, snap.effectiveIncome)
        assertEquals(130_000_00L, snap.monthlyLimit)

        // Если фактическая зарплата выше фикса (110k > 100k), берётся 110k + 30k = 140k
        val higherSalaryOps = listOf(
            Operation(id = 1, date = day, amountCents = 110_000_00L, type = OpType.INCOME, category = "Зарплата", account = "Карта"),
            Operation(id = 2, date = day, amountCents = 30_000_00L, type = OpType.INCOME, category = "Подработка", account = "Карта")
        )
        assertEquals(140_000_00L, BudgetControl.computeEffectiveIncome(higherSalaryOps, st, 0L))
    }

    @Test
    fun `deposit interest toggle controls inclusion in effective income`() {
        val today = LocalDate.of(2026, 5, 15)
        val ym = YearMonth.of(2026, 5)
        val interest = listOf(
            InterestEntry(id = 1, depositId = 1, ym = "2026-05", amountCents = 8_500_00L),
            InterestEntry(id = 2, depositId = 1, ym = "2026-04", amountCents = 7_000_00L)
        )
        val includeSettings = AppSettings(monthlyIncome = 100_000_00L, excludeInterestFromIncome = false)
        val mdIncluded = Plans.monthData(
            ops = emptyList(),
            accounts = listOf(Account(id = 1, name = "Карта", initialCents = 0L)),
            mandatory = emptyList(),
            plans = emptyList(),
            categories = emptyList(),
            settings = includeSettings,
            ym = ym,
            today = today,
            interest = interest
        )
        val snapIncluded = BudgetControl.compute(mdIncluded, includeSettings, today)
        assertEquals(8_500_00L, mdIncluded.depositInterestCents)
        assertEquals(108_500_00L, snapIncluded.effectiveIncome)
        assertEquals(108_500_00L, snapIncluded.monthlyLimit)

        val excludeSettings = includeSettings.copy(excludeInterestFromIncome = true)
        val snapExcluded = BudgetControl.compute(mdIncluded, excludeSettings, today)
        assertEquals(100_000_00L, snapExcluded.effectiveIncome)
        assertEquals(100_000_00L, snapExcluded.monthlyLimit)
    }

    @Test
    fun `projectedTotalWithMandatory equals projectedMonth plus mandatoryTotal`() {
        val today = LocalDate.of(2026, 5, 10)
        val rent = Mandatory(id = 1, name = "Аренда", day = 5, amountCents = 40_000_00L)
        val (md, st) = makeMonthData(
            ops = listOf(
                Operation(id = 1, date = today.toEpochDay(), amountCents = 20_000_00L, type = OpType.EXPENSE, category = "Продукты", account = "Карта")
            ),
            mandatory = listOf(rent),
            today = today,
            monthlyIncome = 140_000_00L
        )
        val snap = BudgetControl.compute(md, st, today)
        assertEquals(snap.projectedMonth + snap.mandatoryTotal, snap.projectedTotalWithMandatory)
        assertEquals(62_000_00L, snap.projectedMonth) // 20_000 / 10 * 31
        assertEquals(102_000_00L, snap.projectedTotalWithMandatory)
    }

    @Test
    fun `past month uses actual income instead of current fixed salary and matches spentMonth`() {
        val today = LocalDate.of(2026, 6, 15)
        val pastYm = YearMonth.of(2026, 4)
        val pastDay = LocalDate.of(2026, 4, 10).toEpochDay()
        val ops = listOf(
            Operation(id = 1, date = pastDay, amountCents = 80_000_00L, type = OpType.INCOME, category = "Зарплата", account = "Карта"),
            Operation(id = 2, date = pastDay, amountCents = 33_333_33L, type = OpType.EXPENSE, category = "Продукты", account = "Карта")
        )
        val (md, st) = makeMonthData(ops = ops, ym = pastYm, today = today, monthlyIncome = 150_000_00L)
        val snap = BudgetControl.compute(md, st, today)

        assertEquals(80_000_00L, snap.effectiveIncome)
        assertEquals(80_000_00L, snap.monthlyLimit)
        assertEquals(33_333_33L, snap.projectedMonth) // без потери копеек на делении
    }

    @Test
    fun `daily limit reflects start-of-day pool even after large overspend today`() {
        val today = LocalDate.of(2026, 5, 22) // 10 дней осталось (22..31)
        val ops = listOf(
            Operation(id = 1, date = today.toEpochDay(), amountCents = 12_000_00L, type = OpType.EXPENSE, category = "Покупки", account = "Карта")
        )
        val (md, st) = makeMonthData(ops = ops, ym = YearMonth.of(2026, 5), today = today, monthlyIncome = 10_000_00L)
        val snap = BudgetControl.compute(md, st, today)

        assertEquals(1_000_00L, snap.dailyLimit) // 10_000 / 10 дней на начало дня
        assertEquals(-11_000_00L, snap.remainingToday) // 1_000 - 12_000
        assertEquals(0L, snap.tomorrowDailyLimit)
        assertEquals(BudgetPaceStatus.EXCEEDED, snap.status)
    }

    @Test
    fun `last week weeklyLimit equals exact remainingMonth without truncation`() {
        val today = LocalDate.of(2026, 5, 27) // 5 дней осталось (27..31)
        val (md, st) = makeMonthData(
            ops = listOf(
                Operation(id = 1, date = LocalDate.of(2026, 5, 5).toEpochDay(), amountCents = 89_999_97L, type = OpType.EXPENSE, category = "Продукты", account = "Карта")
            ),
            ym = YearMonth.of(2026, 5),
            today = today,
            monthlyIncome = 100_000_00L
        )
        val snap = BudgetControl.compute(md, st, today)
        assertEquals(5, snap.weekDaysCount)
        assertEquals(snap.remainingMonth, snap.weeklyLimit)
    }

    @Test
    fun `compareWithPreviousMonth compares up to same day and excludes mandatory when freeOnly`() {
        val today = LocalDate.of(2026, 5, 10)
        val rent = Mandatory(id = 1, name = "Аренда", day = 5, amountCents = 50_000_00L, category = "Аренда")
        val ops = listOf(
            // Апрель (до 10 числа): 20k свободные + 50k аренда; после 10 числа: 40k (не должно попасть)
            Operation(id = 1, date = LocalDate.of(2026, 4, 3).toEpochDay(), amountCents = 20_000_00L, type = OpType.EXPENSE, category = "Продукты", account = "Карта"),
            Operation(id = 2, date = LocalDate.of(2026, 4, 5).toEpochDay(), amountCents = 50_000_00L, type = OpType.EXPENSE, category = "Аренда", account = "Карта", mandatoryId = 1L),
            Operation(id = 3, date = LocalDate.of(2026, 4, 20).toEpochDay(), amountCents = 40_000_00L, type = OpType.EXPENSE, category = "Покупки", account = "Карта"),
            // Май (до 10 числа): 15k свободные + 50k аренда
            Operation(id = 4, date = LocalDate.of(2026, 5, 4).toEpochDay(), amountCents = 15_000_00L, type = OpType.EXPENSE, category = "Продукты", account = "Карта"),
            Operation(id = 5, date = LocalDate.of(2026, 5, 5).toEpochDay(), amountCents = 50_000_00L, type = OpType.EXPENSE, category = "Аренда", account = "Карта", mandatoryId = 1L)
        )
        val settings = AppSettings()

        val freeCmp = BudgetControl.compareWithPreviousMonth(ops, YearMonth.of(2026, 5), today, listOf(rent), settings, freeOnly = true)
        assertTrue(freeCmp != null)
        assertEquals(15_000_00L, freeCmp!!.currentSpent)
        assertEquals(20_000_00L, freeCmp.previousSpent)
        assertEquals(-5_000_00L, freeCmp.deltaCents)
        assertEquals(-25.0, freeCmp.deltaPercent, 0.01)
        assertEquals(10, freeCmp.comparedDay)
        assertEquals(YearMonth.of(2026, 4), freeCmp.prevYm)

        val totalCmp = BudgetControl.compareWithPreviousMonth(ops, YearMonth.of(2026, 5), today, listOf(rent), settings, freeOnly = false)
        assertTrue(totalCmp != null)
        assertEquals(65_000_00L, totalCmp!!.currentSpent)
        assertEquals(70_000_00L, totalCmp.previousSpent)
        assertEquals(-5_000_00L, totalCmp.deltaCents)

        // Если в прошлом месяце трат не было — возвращается null
        val noPrev = BudgetControl.compareWithPreviousMonth(ops, YearMonth.of(2026, 4), today, listOf(rent), settings, freeOnly = true)
        assertEquals(null, noPrev)
    }

    @Test
    fun `compareWithPreviousMonth clamps cutoff day for shorter previous month`() {
        val today = LocalDate.of(2026, 3, 31) // В феврале 2026 только 28 дней
        val ops = listOf(
            Operation(id = 1, date = LocalDate.of(2026, 2, 28).toEpochDay(), amountCents = 10_000_00L, type = OpType.EXPENSE, category = "Продукты", account = "Карта"),
            Operation(id = 2, date = LocalDate.of(2026, 3, 31).toEpochDay(), amountCents = 12_000_00L, type = OpType.EXPENSE, category = "Продукты", account = "Карта")
        )
        val cmp = BudgetControl.compareWithPreviousMonth(ops, YearMonth.of(2026, 3), today, emptyList(), AppSettings(), freeOnly = true)
        assertTrue(cmp != null)
        assertEquals(12_000_00L, cmp!!.currentSpent)
        assertEquals(10_000_00L, cmp.previousSpent)
        assertEquals(2_000_00L, cmp.deltaCents)
        assertEquals(20.0, cmp.deltaPercent, 0.01)
    }

    @Test
    fun `topFrequentExpenseCategories ranks by frequency then amount, excludes mandatory and fills fallback`() {
        val today = LocalDate.of(2026, 5, 15)
        val ops = listOf(
            // «Кофе» — 3 раза (самая частая)
            Operation(id = 1, date = today.minusDays(1).toEpochDay(), amountCents = 300_00L, type = OpType.EXPENSE, category = "Кофе", account = "Карта"),
            Operation(id = 2, date = today.minusDays(2).toEpochDay(), amountCents = 300_00L, type = OpType.EXPENSE, category = "кофе", account = "Карта"),
            Operation(id = 3, date = today.minusDays(3).toEpochDay(), amountCents = 300_00L, type = OpType.EXPENSE, category = "Кофе", account = "Карта"),
            // «Такси» — 2 раза, 2000₽
            Operation(id = 4, date = today.minusDays(5).toEpochDay(), amountCents = 1_000_00L, type = OpType.EXPENSE, category = "Такси", account = "Карта"),
            Operation(id = 5, date = today.minusDays(6).toEpochDay(), amountCents = 1_000_00L, type = OpType.EXPENSE, category = "Такси", account = "Карта"),
            // «Аптека» — 2 раза, 5000₽ (при равной частоте выше Такси по сумме)
            Operation(id = 6, date = today.minusDays(4).toEpochDay(), amountCents = 2_500_00L, type = OpType.EXPENSE, category = "Аптека", account = "Карта"),
            Operation(id = 7, date = today.minusDays(7).toEpochDay(), amountCents = 2_500_00L, type = OpType.EXPENSE, category = "Аптека", account = "Карта"),
            // Обязательный платёж — должен игнорироваться
            Operation(id = 8, date = today.minusDays(1).toEpochDay(), amountCents = 50_000_00L, type = OpType.EXPENSE, category = "Аренда", account = "Карта", mandatoryId = 1L),
            // Старая операция > 60 дней — должна игнорироваться
            Operation(id = 9, date = today.minusDays(90).toEpochDay(), amountCents = 99_000_00L, type = OpType.EXPENSE, category = "Отпуск", account = "Карта")
        )
        val top = BudgetControl.topFrequentExpenseCategories(ops, today, limit = 5)
        assertEquals(5, top.size)
        assertEquals("Кофе", top[0])
        assertEquals("Аптека", top[1])
        assertEquals("Такси", top[2])
        assertTrue("Аренда" !in top)
        assertTrue("Отпуск" !in top)
        // Оставшиеся 2 слота дополняются из DEFAULT_QUICK_CATEGORIES без дублей
        assertEquals(BudgetControl.DEFAULT_QUICK_CATEGORIES[0], top[3])
        assertEquals(BudgetControl.DEFAULT_QUICK_CATEGORIES[1], top[4])
    }

    @Test
    fun `deficit with positive income sets EXCEEDED status instead of NO_BUDGET`() {
        val today = LocalDate.of(2026, 5, 10)
        val rent = Mandatory(id = 1, name = "Аренда квартиры", day = 5, amountCents = 80_000_00L)
        val (md, st) = makeMonthData(
            ops = emptyList(),
            mandatory = listOf(rent),
            today = today,
            monthlyIncome = 60_000_00L
        )
        val snap = BudgetControl.compute(md, st, today)
        assertEquals(0L, snap.monthlyLimit)
        assertEquals(-20_000_00L, snap.remainingMonth)
        assertEquals(BudgetPaceStatus.EXCEEDED, snap.status)
    }

    @Test
    fun `day one large spending flags RISK and ABOVE_PACE`() {
        val day1 = LocalDate.of(2026, 5, 1)
        val (mdRisk, st) = makeMonthData(
            ops = listOf(
                Operation(id = 1, date = day1.toEpochDay(), amountCents = 55_000_00L, type = OpType.EXPENSE, category = "Покупки", account = "Карта")
            ),
            today = day1,
            monthlyIncome = 100_000_00L
        )
        assertEquals(BudgetPaceStatus.RISK, BudgetControl.compute(mdRisk, st, day1).status)

        val (mdAbove, _) = makeMonthData(
            ops = listOf(
                Operation(id = 2, date = day1.toEpochDay(), amountCents = 35_000_00L, type = OpType.EXPENSE, category = "Покупки", account = "Карта")
            ),
            today = day1,
            monthlyIncome = 100_000_00L
        )
        assertEquals(BudgetPaceStatus.ABOVE_PACE, BudgetControl.compute(mdAbove, st, day1).status)
    }

    @Test
    fun `future dated expense does not inflate daily pace extrapolation`() {
        val today = LocalDate.of(2026, 5, 2)
        val ops = listOf(
            Operation(id = 1, date = LocalDate.of(2026, 5, 1).toEpochDay(), amountCents = 2_000_00L, type = OpType.EXPENSE, category = "Продукты", account = "Карта"),
            Operation(id = 2, date = LocalDate.of(2026, 5, 20).toEpochDay(), amountCents = 20_000_00L, type = OpType.EXPENSE, category = "Подарки", account = "Карта")
        )
        val (md, st) = makeMonthData(ops = ops, today = today, monthlyIncome = 100_000_00L)
        val snap = BudgetControl.compute(md, st, today)

        // Средний расход в день считается только по тратам <= today (2000 / 2 = 1000₽/день), а не 22000 / 2
        assertEquals(1_000_00L, snap.avgPerDay)
        assertEquals(22_000_00L, snap.spentMonth)
        assertEquals(31_000_00L, snap.projectedMonth)
    }

    @Test
    fun `weekly category breakdown spans previous month when allOps is provided`() {
        val today = LocalDate.of(2026, 5, 2) // неделя: 26 апреля .. 2 мая
        val aprOp = Operation(id = 1, date = LocalDate.of(2026, 4, 28).toEpochDay(), amountCents = 3_000_00L, type = OpType.EXPENSE, category = "Продукты", account = "Карта")
        val mayOp = Operation(id = 2, date = LocalDate.of(2026, 5, 1).toEpochDay(), amountCents = 2_000_00L, type = OpType.EXPENSE, category = "Транспорт", account = "Карта")
        val (total, shares) = BudgetControl.categoryBreakdown(
            monthOps = listOf(mayOp),
            period = BudgetPeriod.WEEK,
            today = today,
            allOps = listOf(aprOp, mayOp)
        )
        assertEquals(5_000_00L, total)
        assertEquals(2, shares.size)
        assertEquals("Продукты", shares[0].name)
    }

    @Test
    fun `formatPercent guards NaN and Infinity and uses Russian comma`() {
        assertEquals("0%", BudgetControl.formatPercent(Double.NaN))
        assertEquals("0%", BudgetControl.formatPercent(Double.POSITIVE_INFINITY))
        assertEquals("12%", BudgetControl.formatPercent(12.0))
        assertEquals("12,5%", BudgetControl.formatPercent(12.5))
    }

    @Test
    fun `stale mandatoryId on paid operation still matches active mandatory bill`() {
        val rent = Mandatory(id = 42, name = "Аренда квартиры", day = 10, amountCents = 35_000_00L, category = "Аренда квартиры")
        val opWithStaleId = Operation(
            id = 100,
            date = LocalDate.of(2026, 12, 18).toEpochDay(),
            amountCents = 35_000_00L,
            type = OpType.EXPENSE,
            category = "Аренда квартиры",
            comment = "",
            account = "Карта",
            mandatoryId = 7L // старый ID после реимпорта/пересоздания
        )
        val (paidIds, matchedOpIds) = Stats.matchMandatoryPayments(listOf(opWithStaleId), listOf(rent))
        assertTrue(42L in paidIds)
        assertTrue(100L in matchedOpIds)
    }

    @Test
    fun `bank push parser strips date, spaced card bullets, and standalone Сумма`() {
        val parsed = BankPushParser.parsePayment(
            title = "Покупка 1 516 ₽",
            text = "Сумма . 17.12.2026, . Mir • • • • 8537 Яндекс Go"
        )
        assertTrue(parsed != null)
        assertEquals(1_516_00L, parsed!!.amountCents)
        assertEquals("Транспорт", parsed.category)
        assertTrue(!parsed.merchant.contains("8537"))
        assertTrue(!parsed.merchant.contains("17.12.2026"))
        assertTrue(!parsed.merchant.lowercase().contains("сумма"))
        assertTrue(parsed.merchant.contains("Яндекс Go"))
    }

    @Test
    fun `three-layer plan deduplicates mandatory bills, includes splits, and tracks off-plan spending`() {
        val ym = YearMonth.of(2026, 12)
        val today = LocalDate.of(2026, 12, 18)
        val rent = Mandatory(id = 1, name = "Аренда", day = 5, amountCents = 30_000_00L, category = "Аренда")
        val split = Mandatory(id = 2, name = "Яндекс Сплит", day = 15, amountCents = 5_200_00L, category = "Сплит")
        val plans = listOf(
            ru.familybudget.app.data.PlanItem(ym = "2026-12", category = "Аренда", amountCents = 30_000_00L),
            ru.familybudget.app.data.PlanItem(ym = "2026-12", category = "Продукты", amountCents = 25_000_00L)
        )
        val ops = listOf(
            Operation(id = 1, date = LocalDate.of(2026, 12, 5).toEpochDay(), amountCents = 30_000_00L, type = OpType.EXPENSE, category = "Аренда", account = "Карта", mandatoryId = 1L),
            Operation(id = 2, date = LocalDate.of(2026, 12, 10).toEpochDay(), amountCents = 12_000_00L, type = OpType.EXPENSE, category = "Продукты", account = "Карта"),
            Operation(id = 3, date = LocalDate.of(2026, 12, 12).toEpochDay(), amountCents = 3_500_00L, type = OpType.EXPENSE, category = "Подарки", account = "Карта")
        )
        val settings = AppSettings(monthlyIncome = 100_000_00L)
        val md = Plans.monthData(
            ops = ops,
            accounts = listOf(Account(id = 1, name = "Карта")),
            mandatory = listOf(rent, split),
            plans = plans,
            categories = listOf(
                Category(id = 1, name = "Аренда", isIncome = false),
                Category(id = 2, name = "Продукты", isIncome = false),
                Category(id = 3, name = "Подарки", isIncome = false)
            ),
            settings = settings,
            ym = ym,
            today = today
        )
        // Обязательные + сплит = 35 200
        assertEquals(35_200_00L, md.mandatoryPlanTotal)
        // Аренда не дублируется в flexLimits, остаётся только Продукты = 25 000
        assertEquals(25_000_00L, md.flexPlanTotal)
        assertTrue("Аренда" !in md.flexLimits)
        // Итоговый план = 35 200 + 25 000 = 60 200
        assertEquals(60_200_00L, md.combinedPlanTotal)
        // Вне плана = Подарки 3 500
        assertEquals(3_500_00L, md.offPlanSpent)
        // Всего потрачено = 30 000 + 12 000 + 3 500 = 45 500
        assertEquals(45_500_00L, md.totalSpent)
        // Резерв = 100 000 - 60 200 = 39 800
        assertEquals(39_800_00L, md.planReserve)
    }

    @Test
    fun `suggestedSetupMonth triggers on end of month 28-31 and start of month 1-5`() {
        assertEquals(YearMonth.of(2027, 1), Plans.suggestedSetupMonth(LocalDate.of(2026, 12, 28)))
        assertEquals(YearMonth.of(2027, 1), Plans.suggestedSetupMonth(LocalDate.of(2026, 12, 31)))
        assertEquals(YearMonth.of(2027, 1), Plans.suggestedSetupMonth(LocalDate.of(2027, 1, 1)))
        assertEquals(YearMonth.of(2027, 1), Plans.suggestedSetupMonth(LocalDate.of(2027, 1, 5)))
        assertEquals(null, Plans.suggestedSetupMonth(LocalDate.of(2026, 12, 18)))
        assertEquals(YearMonth.of(2026, 12), Plans.suggestedSetupMonth(LocalDate.of(2026, 12, 18), hasPlanForCurrentMonth = false))
        assertEquals(null, Plans.suggestedSetupMonth(LocalDate.of(2027, 1, 6)))
        assertEquals(null, Plans.suggestedSetupMonth(LocalDate.of(2027, 1, 27)))
    }

    @Test
    fun `calculateKpiBonus matches turnover tiers, company plan multiplier, and vacation floor`() {
        // Оборот 5 000 000 ₽ -> коэфф 1.3, план компании выполнен (1.1): 5_000_000 * 0.005 * 1.3 * 1.1 = 35 750 ₽
        val r1 = Plans.calculateKpiBonus(5_000_000_00L, companyPlanDone = true, wasOnVacation = false)
        assertEquals(1.3, r1.personalCoeff, 0.0001)
        assertEquals(1.1, r1.companyCoeff, 0.0001)
        assertEquals(35_750_00L, r1.bonusCents)

        // Оборот 1 500 000 ₽ без отпуска -> коэфф 0.5; в отпуске -> минимум 1.0
        val r2 = Plans.calculateKpiBonus(1_500_000_00L, companyPlanDone = false, wasOnVacation = false)
        assertEquals(0.5, r2.personalCoeff, 0.0001)
        assertEquals(3_750_00L, r2.bonusCents)

        val r3 = Plans.calculateKpiBonus(1_500_000_00L, companyPlanDone = false, wasOnVacation = true)
        assertEquals(1.0, r3.personalCoeff, 0.0001)
        assertEquals(7_500_00L, r3.bonusCents)
    }

    @Test
    fun `buildSavingsStrategies returns 6 strategies with consistent daily targets and fallback`() {
        val today = LocalDate.of(2026, 12, 18)
        val (md, st) = makeMonthData(
            ops = listOf(
                Operation(id = 1, date = today.toEpochDay(), amountCents = 50_000_00L, type = OpType.EXPENSE, category = "Продукты", account = "Карта")
            ),
            mandatory = listOf(Mandatory(id = 1, name = "Аренда", day = 5, amountCents = 50_000_00L)),
            ym = YearMonth.of(2026, 12),
            today = today,
            monthlyIncome = 160_000_00L
        )
        val snap = BudgetControl.compute(md, st, today)
        val list = BudgetControl.buildSavingsStrategies(snap, "₽", snap.effectiveIncome, customPercent = 18)
        assertEquals(6, list.size)

        val rule20 = BudgetControl.resolveActiveSavingsStrategy(list, "rule_50_30_20")
        assertEquals(20, rule20.targetPercent)
        assertEquals(32_000_00L, rule20.targetMonthCents)
        assertEquals(32_000_00L * 12L, rule20.yearForecastCents)
        assertEquals((snap.remainingMonth - 32_000_00L) / snap.daysLeft, rule20.dailyTargetCents)

        val custom = BudgetControl.resolveActiveSavingsStrategy(list, "custom")
        assertEquals(18, custom.targetPercent)

        // Неизвестный ID откатывается к рекомендуемой 50/30/20
        val fallback = BudgetControl.resolveActiveSavingsStrategy(list, "unknown_id")
        assertEquals("rule_50_30_20", fallback.id)
    }
}
