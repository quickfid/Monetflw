package ru.familybudget.app.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.familybudget.app.data.Account
import ru.familybudget.app.data.AppSettings
import ru.familybudget.app.data.Deposit
import ru.familybudget.app.data.InstallmentItem
import ru.familybudget.app.data.InterestEntry
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.Operation
import ru.familybudget.app.data.PlanItem
import java.time.LocalDate
import java.time.YearMonth

class LogicTests {

    @Test
    fun parseAndFormatCents() {
        assertEquals(1400000L, Fmt.parseCents("14000"))
        assertEquals(1400050L, Fmt.parseCents("14000.50"))
        assertEquals(1400050L, Fmt.parseCents("14000,5"))
        assertEquals(0L, Fmt.parseCents("0"))
        assertEquals(null, Fmt.parseCents("abc"))
    }

    @Test
    fun operationDeltaAndAccountBalance() {
        val acc = Account(id = 1, name = "Карта", initialCents = 100_000L)
        val cash = Account(id = 2, name = "Наличные", initialCents = 50_000L)
        val today = LocalDate.of(2026, 5, 10).toEpochDay()
        val ops = listOf(
            Operation(id = 1, date = today, amountCents = 200_000L, type = OpType.INCOME, category = "Зарплата", account = "Карта"),
            Operation(id = 2, date = today, amountCents = 40_000L, type = OpType.EXPENSE, category = "Продукты", account = "Карта"),
            Operation(id = 3, date = today, amountCents = 30_000L, type = OpType.TRANSFER, category = "Перевод", account = "Карта", destAccount = "Наличные")
        )
        assertEquals(200_000L, ops[0].delta())
        assertEquals(-40_000L, ops[1].delta())
        assertEquals(0L, ops[2].delta())
        assertEquals(230_000L, Stats.accountBalance(acc, ops))
        assertEquals(80_000L, Stats.accountBalance(cash, ops))
    }

    @Test
    fun depositInterestCalculation() {
        val depSimple = Deposit(id = 1, name = "Вклад", principalCents = 12_000_000L, baselineYm = "2026-01", ratePercent = 12.0, ratePeriod = 0, compound = false)
        val missingSimple = Deposits.missing(depSimple, emptyList(), YearMonth.of(2026, 4))
        assertEquals(2, missingSimple.size) // 2026-02 and 2026-03
        assertEquals(120_000L, missingSimple[0].amountCents)
        val infoSimple = Deposits.info(depSimple, missingSimple)
        // При выводе процентов на карту (compound = false) тело вклада не раздувается
        assertEquals(12_000_000L, infoSimple.balance)
        assertEquals(240_000L, infoSimple.received)
        assertEquals(120_000L, infoSimple.expectedMonthly)

        val depCompound = depSimple.copy(id = 2, compound = true)
        val missingCompound = Deposits.missing(depCompound, emptyList(), YearMonth.of(2026, 4))
        val infoCompound = Deposits.info(depCompound, missingCompound)
        assertEquals(12_241_200L, infoCompound.balance)
        assertEquals(241_200L, infoCompound.received)
    }

    @Test
    fun gameXpDeduplicatesMandatoryPayments() {
        val today = LocalDate.of(2026, 5, 10)
        val day = today.toEpochDay()
        val ops = listOf(
            Operation(id = 1, date = day, amountCents = 10_000L, type = OpType.EXPENSE, category = "Связь", mandatoryId = 1L),
            Operation(id = 2, date = day, amountCents = 10_000L, type = OpType.EXPENSE, category = "Связь", mandatoryId = 1L)
        )
        val state = Game.compute(ops, emptyList(), emptyList(), today)
        // 2 ops * 10 + 1 distinct mandatory * 15 + 1 streak * 5 + 2 unlocked bronze badges ("Первый шаг" + "Первый платёж", +30 XP) = 70 XP
        assertEquals(70, state.xp)
        assertTrue(state.streak == 1)
        assertEquals(39, state.badges.size)
    }

    @Test
    fun bankPushParserHandlesPaymentsAndSbpWhileIgnoringTransfers() {
        // Обычная покупка картой с тонким пробелом \u202F и балансом в конце
        val p1 = BankPushParser.parsePayment("Т-Банк", "Покупка 1\u202F250,50 ₽ · Пятёрочка. Баланс 45 000 ₽")
        assertTrue(p1 != null)
        assertEquals(125_050L, p1!!.amountCents)
        assertEquals("Продукты", p1.category)
        assertEquals("Пятёрочка", p1.merchant)

        // Оплата по СБП / QR учитывается
        val p2 = BankPushParser.parsePayment("СберБанк", "Оплата по СБП 890 ₽ ВкусВилл")
        assertTrue(p2 != null)
        assertEquals(89_000L, p2!!.amountCents)
        assertEquals("Продукты", p2.category)
        assertEquals("ВкусВилл", p2.merchant)

        // Перевод (включая «Перевод по СБП»), пополнение и кэшбэк строго игнорируются
        assertEquals(null, BankPushParser.parsePayment("СберБанк", "Перевод по СБП 5 000 ₽ Иван И."))
        assertEquals(null, BankPushParser.parsePayment("Т-Банк", "Пополнение 20 000 ₽"))
        assertEquals(null, BankPushParser.parsePayment("Альфа-Банк", "Начислен кэшбэк 350 ₽"))
        assertEquals(null, BankPushParser.parsePayment("СберБанк", "Код подтверждения 4829 для оплаты 1 000 ₽"))
    }

    @Test
    fun statsAndForecastCalculations() {
        val ym = YearMonth.of(2026, 5)
        val d1 = LocalDate.of(2026, 5, 1).toEpochDay()
        val d10 = LocalDate.of(2026, 5, 10).toEpochDay()
        val ops = listOf(
            Operation(id = 1, date = d1, amountCents = 10_000_000L, type = OpType.INCOME, category = "Зарплата"),
            Operation(id = 2, date = d1, amountCents = 1_500_000L, type = OpType.EXPENSE, category = "Продукты"),
            Operation(id = 3, date = d10, amountCents = 500_000L, type = OpType.EXPENSE, category = "Транспорт"),
            Operation(id = 4, date = d10, amountCents = 1_000_000L, type = OpType.TRANSFER, category = "Перевод")
        )
        // Переводы не искажают доходы и расходы месяца
        val catStats = Stats.categoryStats(ops, OpType.EXPENSE)
        assertEquals(2, catStats.size)
        assertEquals("Продукты", catStats[0].name)
        assertEquals(1_500_000L, catStats[0].sum)
        assertEquals(500_000L, catStats[1].sum)

        // Ежедневные расходы и прогноз по категории
        val daily = Stats.dailyExpenses(ops, ym)
        assertEquals(31, daily.size)
        assertEquals(1_500_000L, daily[0])
        assertEquals(500_000L, daily[9])
        assertEquals(3_100_000L, Stats.projectCategory(1_000_000L, elapsed = 10, daysInMonth = 31))

        // Форматирование целых рублей без «,00»
        assertTrue(!Fmt.money(150_000L, "₽", false).contains(",00"))
    }

    @Test
    fun bankPushParserHandlesPaymentsAndIgnoresNoise() {
        // Сбер: покупка с балансом в конце
        val sber = BankPushParser.parsePayment("СберБанк", "MIR-1234 14:20 Покупка 845,50р PYATEROCHKA Баланс: 12 340р")
        assertEquals(84_550L, sber?.amountCents)
        assertEquals("Продукты", sber?.category)

        // Т-Банк: магазин в заголовке, сумма и «Доступно» в тексте
        val tbank = BankPushParser.parsePayment("Пятёрочка", "Покупка на 1 250 ₽. Доступно 45 000 ₽")
        assertEquals(125_000L, tbank?.amountCents)
        assertEquals("Пятёрочка", tbank?.merchant)
        assertEquals("Продукты", tbank?.category)

        // Оплата по СБП / QR и через Mir Pay
        val sbp = BankPushParser.parsePayment("Альфа-Банк", "Оплата по СБП 390 ₽. Яндекс Go")
        assertEquals(39_000L, sbp?.amountCents)
        assertEquals("Транспорт", sbp?.category)
        assertTrue(BankPushParser.isSupportedBank("ru.nspk.mirpay"))
        val mirPay = BankPushParser.parsePayment("Mir Pay", "Оплата 520,00 ₽ · ВкусВилл")
        assertEquals(52_000L, mirPay?.amountCents)
        assertEquals("Продукты", mirPay?.category)

        // Строго игнорируются переводы, возвраты, кэшбэк, коды и рекламные пуши
        assertEquals(null, BankPushParser.parsePayment("СберБанк", "Перевод по СБП 5 000 ₽ Иван И."))
        assertEquals(null, BankPushParser.parsePayment("Т-Банк", "Возврат 1 200 ₽ Ozon"))
        assertEquals(null, BankPushParser.parsePayment("Альфа-Банк", "Кэшбэк 350 ₽ зачислен на счёт"))
        assertEquals(null, BankPushParser.parsePayment("СберБанк", "Никому не сообщайте код 4589 для оплаты 1000р"))
        assertEquals(null, BankPushParser.parsePayment("Т-Банк", "Оплата телефоном — получите скидку 500 ₽!"))
        // Точный парсинг сумм из Google Таблицы без погрешности Double
        assertEquals(123_456L, ru.familybudget.app.data.SheetsSync.parseRemoteCents("1234.56"))
        assertEquals(123_456L, ru.familybudget.app.data.SheetsSync.parseRemoteCents("1234,56"))
        assertEquals(19_99L, ru.familybudget.app.data.SheetsSync.parseRemoteCents(19.99))
        assertEquals(0L, ru.familybudget.app.data.SheetsSync.parseRemoteCents("abc"))
    }

    @Test
    fun bankPushParserPreservesPurchasesWithBonusTailAndUsesWordBoundaries() {
        // Реальная покупка с хвостом о начисленных бонусах / кэшбэке не должна отбрасываться
        val withBonus = BankPushParser.parsePayment("Т-Банк", "Покупка 1 250 ₽ · Пятёрочка. Начислено 12 бонусов")
        assertTrue(withBonus != null)
        assertEquals(125_000L, withBonus!!.amountCents)
        assertEquals("Продукты", withBonus.category)

        val withCashback = BankPushParser.parsePayment("Альфа-Банк", "Оплата 500 ₽ Магнит · Кэшбэк +5 ₽")
        assertTrue(withCashback != null)
        assertEquals(50_000L, withCashback!!.amountCents)
        assertEquals("Продукты", withCashback.category)

        // Чистые уведомления о начислении бонусов по-прежнему игнорируются
        assertEquals(null, BankPushParser.parsePayment("СберБанк", "Вам начислено 500 бонусов Спасибо"))

        // Короткие аббревиатуры («t2», «мтс») не срабатывают внутри других слов
        val part2 = BankPushParser.parsePayment("Т-Банк", "Покупка 990 ₽ · Part2 Store")
        assertEquals("Прочие расходы", part2?.category)
        val t2Real = BankPushParser.parsePayment("СберБанк", "Оплата 600 ₽ T2")
        assertEquals("Связь и интернет", t2Real?.category)
    }

    @Test
    fun accountBalanceIsCaseInsensitiveAndCsvEscapesSpecialChars() {
        val acc = Account(id = 1, name = "Карта", initialCents = 10_000L)
        val day = LocalDate.of(2026, 5, 10).toEpochDay()
        val ops = listOf(
            Operation(id = 1, date = day, amountCents = 5_000L, type = OpType.INCOME, category = "Зарплата", account = "карта", comment = "Премия; \"май\"\nстрока 2"),
            Operation(id = 2, date = day, amountCents = 2_000L, type = OpType.EXPENSE, category = "Продукты", account = "КАРТА")
        )
        assertEquals(13_000L, Stats.accountBalance(acc, ops))

        val csv = ru.familybudget.app.data.BackupManager.buildCsv(ops)
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("\"Премия; \"\"май\"\"\nстрока 2\""))
    }

    @Test
    fun parseMathCentsSupportsQuickCalculatorExpressions() {
        assertEquals(77_000L, Fmt.parseMathCents("450+320"))
        assertEquals(150_000L, Fmt.parseMathCents("1200,50 + 350 - 50,50"))
        assertEquals(6_000L, Fmt.parseMathCents("100−40"))
        assertEquals(125_050L, Fmt.parseMathCents("1 250.50"))
        assertEquals(null, Fmt.parseMathCents("100-250"))
        assertEquals(null, Fmt.parseMathCents("450+"))
        assertEquals(null, Fmt.parseMathCents(""))
    }

    @Test
    fun installmentScheduleSplitsByMonthsAndMarksPaidMonths() {
        val inst = ru.familybudget.app.data.InstallmentItem(
            id = 1L,
            title = "Яндекс Сплит",
            totalDebtCents = 24_000_00L,
            paidCents = 4_000_00L,
            monthlyPaymentCents = 4_000_00L,
            paymentDay = 15,
            paymentsCount = 6,
            endMonth = "2026-09",
            paidMonths = setOf("2026-04")
        )
        val ops = listOf(
            Operation(
                id = 10,
                date = LocalDate.of(2026, 5, 15).toEpochDay(),
                amountCents = 4_000_00L,
                type = OpType.EXPENSE,
                category = "Сплит и рассрочки",
                comment = "Яндекс Сплит"
            )
        )
        val schedule = Installments.buildSchedule(
            item = inst,
            selectedYm = YearMonth.of(2026, 6),
            today = LocalDate.of(2026, 6, 10),
            allOps = ops,
            mandatory = emptyList()
        )
        assertEquals(6, schedule.totalCount)
        assertEquals(2, schedule.paidCount) // 2026-04 (paidMonths) + 2026-05 (operation)
        assertEquals(YearMonth.of(2026, 4), schedule.slots.first().ym)
        assertEquals(YearMonth.of(2026, 9), schedule.slots.last().ym)
        assertEquals(InstallmentMonthStatus.PAID, schedule.slots[0].status)
        assertEquals(InstallmentMonthStatus.PAID, schedule.slots[1].status)
        assertEquals(InstallmentMonthStatus.CURRENT, schedule.slots[2].status)
        assertEquals(InstallmentMonthStatus.UPCOMING, schedule.slots[3].status)
        assertEquals(false, schedule.isPaidForSelectedMonth)
    }

    @Test
    fun multipleMandatoryBillsInSameCategoryAreSummedAndDisambiguatedByComment() {
        val ym = YearMonth.of(2026, 5)
        val today = LocalDate.of(2026, 5, 10)
        val m1 = ru.familybudget.app.data.Mandatory(id = 1, name = "Сплит телефон", day = 5, amountCents = 5_000_00L, category = "Сплит и рассрочки")
        val m2 = ru.familybudget.app.data.Mandatory(id = 2, name = "Сплит наушники", day = 10, amountCents = 5_000_00L, category = "Сплит и рассрочки")
        val op = Operation(
            id = 50,
            date = today.toEpochDay(),
            amountCents = 5_000_00L,
            type = OpType.EXPENSE,
            category = "Сплит и рассрочки",
            comment = "Сплит наушники"
        )
        val (paidIds, matchedOps) = Stats.matchMandatoryPayments(listOf(op), listOf(m1, m2))
        assertEquals(setOf(2L), paidIds)
        assertEquals(setOf(50L), matchedOps)

        // Два обязательных счёта в одной категории «Кредит» должны суммироваться, а не перезаписывать друг друга
        val c1 = ru.familybudget.app.data.Mandatory(id = 3, name = "Кредит авто", day = 5, amountCents = 20_000_00L, category = "Кредит")
        val c2 = ru.familybudget.app.data.Mandatory(id = 4, name = "Кредит техника", day = 15, amountCents = 10_000_00L, category = "Кредит")
        val summary = Stats.monthSummary(emptyList(), ym, 0L, listOf(c1, c2), emptySet())
        val fc = Stats.forecast(emptyList(), ym, today, summary, 0L, 100_000_00L, emptyMap(), listOf(c1, c2))
        assertEquals(30_000_00L, fc.projectedExpense)
    }

    @Test
    fun gameNoSpendDaysAwardXpAndKeepStreakAndRejectDaysWithExpenses() {
        val today = LocalDate.of(2026, 5, 10)
        val yesterday = today.minusDays(1)
        val ops = listOf(
            Operation(id = 1, date = yesterday.toEpochDay(), amountCents = 50_000L, type = OpType.EXPENSE, category = "Продукты")
        )
        val base = Game.compute(ops, emptyList(), emptyList(), today, emptySet())
        val withNoSpend = Game.compute(
            ops = ops,
            plans = emptyList(),
            mandatory = emptyList(),
            today = today,
            noSpendDays = setOf(today.toString(), yesterday.toString()) // yesterday has expense -> ignored
        )
        assertEquals(1, base.streak)
        assertEquals(2, withNoSpend.streak)
        assertTrue(withNoSpend.xp >= base.xp + 25) // +20 XP no-spend + 5 XP streak (+ optional badge)
        assertTrue(withNoSpend.badges.any { it.title == "День без трат" && it.unlocked })
    }

    @Test
    fun externalTransferToCushionAlignsMonthSummaryWithAccountBalance() {
        val ym = YearMonth.of(2026, 5)
        val day = LocalDate.of(2026, 5, 10).toEpochDay()
        val card = Account(id = 1, name = "Карта", initialCents = 100_000_00L)
        val ops = listOf(
            Operation(id = 1, date = day, amountCents = 20_000_00L, type = OpType.TRANSFER, category = "Подушка безопасности", account = "Карта", destAccount = "Подушка безопасности")
        )
        val bal = Stats.accountBalance(card, ops)
        val summary = Stats.monthSummary(ops, ym, card.initialCents, emptyList(), emptySet(), accountNames = setOf("Карта"))
        assertEquals(80_000_00L, bal)
        assertEquals(bal, summary.closing)
        assertEquals(0L, summary.expense)
    }

    @Test
    fun bankPushParserMatchesCoffeeCafeAndSalonCategories() {
        assertEquals("Кофейни и пекарни", BankPushParser.parsePayment("Т-Банк", "Покупка 350 ₽ · Surf Coffee")?.category)
        assertEquals("Кафе и рестораны", BankPushParser.parsePayment("СберБанк", "Оплата 890 ₽ Додо Пицца")?.category)
        assertEquals("Стрижка, маникюр", BankPushParser.parsePayment("Альфа-Банк", "Покупка 1 800 ₽ Барбершоп")?.category)
    }

    @Test
    fun fmtHandlesNarrowNbspAndPreventsMathOverflow() {
        assertEquals(125_050L, Fmt.parseCents("1\u202F250,50"))
        assertEquals(125_050L, Fmt.parseCents("1\u2009250.50"))
        assertEquals(200_000L, Fmt.parseMathCents("1\u202F500 + 500"))
        // Переполнение Long при суммировании гигантских чисел не даёт тихого wrap-around
        assertEquals(null, Fmt.parseMathCents("90000000000000000 + 90000000000000000"))
        // Форматирование с русской запятой для дробных сумм
        assertTrue(Fmt.money(123_45L, "₽", true).contains(",45"))
    }

    @Test
    fun depositMissingPreservesCompoundHistoryAfterTopUpAndRespectsPayoutDay() {
        val dep = Deposit(
            id = 1,
            name = "Накопительный",
            principalCents = 10_000_000L,
            baselineYm = "2026-03",
            ratePercent = 12.0,
            ratePeriod = 0,
            compound = true,
            payoutDay = 15
        )
        val prior = listOf(
            InterestEntry(id = 1, depositId = 1, ym = "2026-02", amountCents = 100_000L),
            // Чужой вклад не должен влиять на капитализацию текущего
            InterestEntry(id = 2, depositId = 99, ym = "2026-02", amountCents = 500_000L)
        )
        // До дня выплаты (10-е < 15-го) текущий месяц ещё не начисляется
        val beforePayout = Deposits.missing(dep, prior, YearMonth.of(2026, 4), LocalDate.of(2026, 4, 10))
        assertTrue(beforePayout.isEmpty())

        // В день выплаты (15-е >= 15-го) начисляется 1% от (100 000 + 1 000) = 1 010 ₽
        val onPayout = Deposits.missing(dep, prior, YearMonth.of(2026, 4), LocalDate.of(2026, 4, 15))
        assertEquals(1, onPayout.size)
        assertEquals("2026-04", onPayout[0].ym)
        assertEquals(101_000L, onPayout[0].amountCents)
    }

    @Test
    fun installmentScheduleMarksPastUnpaidMonthAsOverdueEvenWhenSelected() {
        val inst = InstallmentItem(
            id = 2L,
            title = "Сплит",
            totalDebtCents = 12_000_00L,
            paidCents = 0L,
            monthlyPaymentCents = 4_000_00L,
            paymentDay = 10,
            paymentsCount = 3,
            endMonth = "2026-06",
            paidMonths = emptySet()
        )
        val schedule = Installments.buildSchedule(
            item = inst,
            selectedYm = YearMonth.of(2026, 4),
            today = LocalDate.of(2026, 5, 15),
            allOps = emptyList(),
            mandatory = emptyList()
        )
        assertEquals(InstallmentMonthStatus.OVERDUE, schedule.slots[0].status)
        assertEquals(InstallmentMonthStatus.CURRENT, schedule.slots[1].status)
        assertEquals(InstallmentMonthStatus.UPCOMING, schedule.slots[2].status)
    }

    @Test
    fun statsForecastTracksPerBillUnpaidAndDailyExpensesGuardsBounds() {
        val ym = YearMonth.of(2026, 5)
        val today = LocalDate.of(2026, 5, 10)
        // Операция из апреля в списке не вызывает выход за границы массива 31 дня мая
        val crossMonthOps = listOf(
            Operation(id = 1, date = LocalDate.of(2026, 4, 30).toEpochDay(), amountCents = 5_000_00L, type = OpType.EXPENSE, category = "Продукты"),
            Operation(id = 2, date = LocalDate.of(2026, 5, 10).toEpochDay(), amountCents = 2_000_00L, type = OpType.EXPENSE, category = "Продукты")
        )
        val daily = Stats.dailyExpenses(crossMonthOps, ym)
        assertEquals(31, daily.size)
        assertEquals(2_000_00L, daily[9])
        assertEquals(2_000_00L, daily.sum())

        // Переплата по кредиту №1 не должна маскировать неоплаченный кредит №2 в той же категории
        val c1 = Mandatory(id = 3, name = "Кредит авто", day = 5, amountCents = 20_000_00L, category = "Кредит")
        val c2 = Mandatory(id = 4, name = "Кредит техника", day = 20, amountCents = 10_000_00L, category = "Кредит")
        val overpayOp = Operation(id = 10, date = today.toEpochDay(), amountCents = 30_000_00L, type = OpType.EXPENSE, category = "Кредит", mandatoryId = 3L)
        val summary = Stats.monthSummary(listOf(overpayOp), ym, 0L, listOf(c1, c2), setOf(3L))
        val fc = Stats.forecast(listOf(overpayOp), ym, today, summary, 0L, 100_000_00L, emptyMap(), listOf(c1, c2))
        assertEquals(40_000_00L, fc.projectedExpense)
    }

    @Test
    fun plansMonthDataIsolatesCurrentMonthBudgetFromFuturePlan() {
        val may = YearMonth.of(2026, 5)
        val june = YearMonth.of(2026, 6)
        val today = LocalDate.of(2026, 5, 10)
        val settings = AppSettings(monthlyIncome = 150_000_00L, monthlyBudget = 90_000_00L)
        val plans = listOf(
            PlanItem(ym = "2026-05", category = "Продукты", amountCents = 30_000_00L),
            PlanItem(ym = "2026-06", category = "Продукты", amountCents = 55_000_00L)
        )
        val mdMay = Plans.monthData(emptyList(), emptyList(), emptyList(), plans, emptyList(), settings, may, today)
        val mdJune = Plans.monthData(emptyList(), emptyList(), emptyList(), plans, emptyList(), settings, june, today)
        assertEquals(30_000_00L, mdMay.budget)
        assertEquals(55_000_00L, mdJune.budget)
    }

    @Test
    fun gameRequiresCompletedMonthForSaverAndPreservesBestStreakXp() {
        val today = LocalDate.of(2026, 5, 10)
        // Текущий незавершённый месяц не должен сразу разблокировать «Накопитель»
        val curMonthOps = listOf(
            Operation(id = 1, date = LocalDate.of(2026, 5, 1).toEpochDay(), amountCents = 100_000_00L, type = OpType.INCOME, category = "Зарплата"),
            Operation(id = 2, date = LocalDate.of(2026, 5, 2).toEpochDay(), amountCents = 10_000_00L, type = OpType.EXPENSE, category = "Продукты")
        )
        val stCur = Game.compute(curMonthOps, emptyList(), emptyList(), today)
        assertFalse(stCur.badges.any { it.title == "Накопитель" && it.unlocked })

        // Прошлый завершённый месяц с экономией >= 10% разблокирует «Накопитель»
        val pastMonthOps = listOf(
            Operation(id = 1, date = LocalDate.of(2026, 4, 1).toEpochDay(), amountCents = 100_000_00L, type = OpType.INCOME, category = "Зарплата"),
            Operation(id = 2, date = LocalDate.of(2026, 4, 2).toEpochDay(), amountCents = 50_000_00L, type = OpType.EXPENSE, category = "Продукты")
        )
        val stPast = Game.compute(pastMonthOps, emptyList(), emptyList(), today)
        assertTrue(stPast.badges.any { it.title == "Накопитель" && it.unlocked })

        // Прошлый стрик 3 дня не теряет XP после пропуска одного дня (считается по best)
        val streakOps = listOf(
            Operation(id = 1, date = LocalDate.of(2026, 5, 1).toEpochDay(), amountCents = 100_00L, type = OpType.EXPENSE, category = "Продукты"),
            Operation(id = 2, date = LocalDate.of(2026, 5, 2).toEpochDay(), amountCents = 100_00L, type = OpType.EXPENSE, category = "Продукты"),
            Operation(id = 3, date = LocalDate.of(2026, 5, 3).toEpochDay(), amountCents = 100_00L, type = OpType.EXPENSE, category = "Продукты")
        )
        val onDay3 = Game.compute(streakOps, emptyList(), emptyList(), LocalDate.of(2026, 5, 3))
        val onDay10 = Game.compute(streakOps, emptyList(), emptyList(), LocalDate.of(2026, 5, 10))
        assertEquals(3, onDay3.streak)
        assertEquals(0, onDay10.streak)
        assertEquals(onDay3.xp, onDay10.xp)
    }

    @Test
    fun bankPushParserStripsCardSuffixesExcludesBankTitlesAndGuardsWordBoundaries() {
        // Заголовок «Озон Банк» не должен ложно относить обычную покупку к «Маркетплейсы»
        val ozonBank = BankPushParser.parsePayment("Озон Банк", "Покупка 1 500 ₽ · Магазин У Дома")
        assertTrue(ozonBank != null)
        assertEquals(150_000L, ozonBank!!.amountCents)
        assertEquals("Прочие расходы", ozonBank.category)

        // Номер карты VISA1234 и время 12:30 не мешают распознать сумму
        val visa = BankPushParser.parsePayment("Т-Банк", "VISA1234 12:30 Покупка 450 ₽ · Кофейня")
        assertTrue(visa != null)
        assertEquals(45_000L, visa!!.amountCents)
        assertEquals("Кофейни и пекарни", visa.category)

        // «Транзакция» не путается со стоп-словом «акция»
        val tx = BankPushParser.parsePayment("ВТБ", "Транзакция: оплата 700 ₽ · Аптека")
        assertTrue(tx != null)
        assertEquals(70_000L, tx!!.amountCents)
        assertEquals("Здоровье", tx.category)
        // Но рекламная «Акция» по-прежнему игнорируется
        assertEquals(null, BankPushParser.parsePayment("ВТБ", "Акция! Оплата 700 ₽ и подарок"))
    }

    @Test
    fun reminderLogicHandlesShortMonthClampingAndCrossMonthBills() {
        // В феврале (28 дней) платёж на 31-е число срабатывает 28-го
        assertTrue(ReminderLogic.isDayInWindow(dayOfMonth = 28, startDay = 31, endDay = 0, monthLength = 28))
        assertFalse(ReminderLogic.isDayInWindow(dayOfMonth = 27, startDay = 31, endDay = 0, monthLength = 28))

        // 30 апреля за 3 дня до 2 мая платёж следующего месяца попадает в список напоминаний
        val rent = Mandatory(id = 1, name = "Аренда квартиры", day = 2, amountCents = 40_000_00L, category = "Аренда квартиры")
        val aprilRentPaid = Operation(id = 1, date = LocalDate.of(2026, 4, 2).toEpochDay(), amountCents = 40_000_00L, type = OpType.EXPENSE, category = "Аренда квартиры", mandatoryId = 1L)
        val lines = ReminderLogic.buildUpcomingBillsLines(
            allOps = listOf(aprilRentPaid),
            allMand = listOf(rent),
            settings = AppSettings(),
            today = LocalDate.of(2026, 4, 30),
            leadDays = 3,
            cur = "₽"
        )
        assertEquals(1, lines.size)
        assertTrue(lines[0].contains("Аренда квартиры"))
    }

    @Test
    fun csvExportSanitizesSpreadsheetFormulaInjection() {
        val day = LocalDate.of(2026, 5, 10).toEpochDay()
        val ops = listOf(
            Operation(id = 1, date = day, amountCents = 10_000L, type = OpType.EXPENSE, category = "Прочие расходы", comment = "=CMD|' /C calc'!A0"),
            Operation(id = 2, date = day, amountCents = 10_000L, type = OpType.EXPENSE, category = "Прочие расходы", comment = "+SUM(A1:A2)")
        )
        val csv = ru.familybudget.app.data.BackupManager.buildCsv(ops)
        assertTrue(csv.contains("'=CMD|' /C calc'!A0"))
        assertTrue(csv.contains("'+SUM(A1:A2)"))
    }
}
