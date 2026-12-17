package ru.familybudget.app.data

import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject
import ru.familybudget.app.logic.Deposits
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.Plans
import ru.familybudget.app.logic.Stats
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

/**
 * Экспорт CSV, полная резервная копия JSON (v3, обратно совместима с v1/v2)
 * и формирование JSON-отчёта для Google Таблицы.
 */
object BackupManager {

    private data class BackupSnapshot(
        val accounts: List<Account>,
        val categories: List<Category>,
        val mandatory: List<Mandatory>,
        val plans: List<PlanItem>,
        val deposits: List<Deposit>,
        val interest: List<InterestEntry>,
        val operations: List<Operation>
    )

    fun buildCsv(ops: List<Operation>): String {
        fun safeCell(s: String): String {
            val guarded = if (s.isNotEmpty() && s[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) "'$s" else s
            return if (guarded.contains(';') || guarded.contains('"') || guarded.contains('\n') || guarded.contains('\r')) {
                "\"" + guarded.replace("\"", "\"\"") + "\""
            } else guarded
        }

        val sb = StringBuilder("\uFEFF")
        sb.append("Дата;Сумма;Тип;Категория;Комментарий;Кто;Счёт;На счёт\n")
        for (o in ops.sortedBy { it.date }) {
            val cells = listOf(
                LocalDate.ofEpochDay(o.date).toString(), Fmt.plain(o.amountCents), o.type,
                o.category, o.comment, o.person, o.account, o.destAccount
            )
            sb.append(cells.joinToString(";") { safeCell(it) }).append('\n')
        }
        return sb.toString()
    }

    suspend fun buildBackup(db: BudgetDb, dao: BudgetDao, st: AppSettings): String {
        val (accsList, catsList, mandList, plansList, depsList, intsList, opsList) = db.withTransaction {
            BackupSnapshot(
                dao.accountsOnce(), dao.categoriesOnce(), dao.mandatoryOnce(),
                dao.plansOnce(), dao.depositsOnce(), dao.interestOnce(), dao.operationsOnce()
            )
        }
        val root = JSONObject()
        root.put("app", "family-budget")
        root.put("version", 3)
        root.put("currency", st.currency)
        root.put("persons", JSONArray(st.persons))
        root.put("userName", st.userName)
        root.put("monthlyIncome", st.monthlyIncome)
        root.put("monthlyBudget", st.monthlyBudget)
        root.put("fixedAllowance", st.fixedAllowance)
        root.put("expectedBonus", st.expectedBonus)
        root.put("bonusBase", st.bonusBase)
        root.put("bonusPercent", st.bonusPercent.toDouble())
        root.put("bonusDeductNdfl", st.bonusDeductNdfl)
        root.put("savingsPercent", st.savingsPercent)
        root.put("cushionCents", st.cushionCents)
        root.put("activeStrategy", st.activeStrategy)
        root.put("excludeInterestFromIncome", st.excludeInterestFromIncome)
        root.put("salary1Days", st.salary1Days)
        root.put("salary2Days", st.salary2Days)
        root.put("benefitsDay", st.benefitsDay)
        root.put("bonusDay", st.bonusDay)
        root.put("noSpendDays", JSONArray(st.noSpendDays.sorted()))

        val endMonthsObj = JSONObject()
        st.mandatoryEndMonths.forEach { (k, v) -> endMonthsObj.put(k, v) }
        root.put("mandatoryEndMonths", endMonthsObj)

        val iconsObj = JSONObject()
        st.categoryIcons.forEach { (k, v) -> iconsObj.put(k, v) }
        root.put("categoryIcons", iconsObj)

        val goalsArr = JSONArray()
        st.goals.forEach { g ->
            goalsArr.put(
                JSONObject()
                    .put("id", g.id)
                    .put("title", g.title)
                    .put("targetCents", g.targetCents)
                    .put("savedCents", g.savedCents)
            )
        }
        root.put("goals", goalsArr)

        val instArr = JSONArray()
        st.installments.forEach { item ->
            val paidMonthsArr = JSONArray().apply { item.paidMonths.sorted().forEach { put(it) } }
            instArr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("totalDebtCents", item.totalDebtCents)
                    .put("paidCents", item.paidCents)
                    .put("monthlyPaymentCents", item.monthlyPaymentCents)
                    .put("paymentDay", item.paymentDay)
                    .put("comment", item.comment)
                    .put("paymentsCount", item.paymentsCount)
                    .put("endMonth", item.endMonth)
                    .put("linkToMandatory", item.linkToMandatory)
                    .put("startMonth", item.startMonth)
                    .put("paidMonths", paidMonthsArr)
            )
        }
        root.put("installments", instArr)

        val accs = JSONArray()
        accsList.forEach { accs.put(JSONObject().put("name", it.name).put("initial", it.initialCents)) }
        root.put("accounts", accs)

        val cats = JSONArray()
        catsList.forEach {
            cats.put(JSONObject().put("name", it.name).put("income", it.isIncome).put("limit", it.limitCents))
        }
        root.put("categories", cats)

        val mand = JSONArray()
        mandList.forEach {
            mand.put(
                JSONObject().put("id", it.id).put("name", it.name).put("day", it.day)
                    .put("endDay", it.endDay)
                    .put("amount", it.amountCents).put("category", it.category)
            )
        }
        root.put("mandatory", mand)

        val planArr = JSONArray()
        plansList.forEach {
            planArr.put(JSONObject().put("ym", it.ym).put("category", it.category).put("amount", it.amountCents))
        }
        root.put("plans", planArr)

        val depArr = JSONArray()
        depsList.forEach {
            depArr.put(
                JSONObject().put("id", it.id).put("name", it.name).put("kind", it.kind)
                    .put("principal", it.principalCents).put("baseline", it.baselineYm)
                    .put("rate", it.ratePercent).put("period", it.ratePeriod).put("compound", it.compound)
                    .put("payoutDay", it.payoutDay)
            )
        }
        root.put("deposits", depArr)

        val intArr = JSONArray()
        intsList.forEach {
            intArr.put(
                JSONObject().put("deposit", it.depositId).put("ym", it.ym)
                    .put("amount", it.amountCents).put("manual", it.manual)
            )
        }
        root.put("interest", intArr)

        val opsArr = JSONArray()
        opsList.sortedBy { it.date }.forEach { o ->
            val j = JSONObject()
                .put("uid", o.uid).put("date", o.date).put("amount", o.amountCents).put("type", o.type)
                .put("category", o.category).put("comment", o.comment).put("person", o.person)
                .put("account", o.account).put("dest", o.destAccount).put("synced", o.synced)
                .put("createdAt", o.createdAt).put("updatedAt", o.updatedAt)
            if (o.mandatoryId != null) j.put("mandatoryId", o.mandatoryId)
            opsArr.put(j)
        }
        root.put("operations", opsArr)
        return root.toString()
    }

    private fun optStr(o: JSONObject, key: String, fallback: String = ""): String =
        if (o.isNull(key)) fallback else o.optString(key, fallback)

    suspend fun restoreBackup(text: String, db: BudgetDb, dao: BudgetDao, store: SettingsStore): String {
        val root = JSONObject(text)
        if (optStr(root, "app") != "family-budget") return "Это не резервная копия «Семейного бюджета»."
        val accs = root.getJSONArray("accounts")
        val cats = root.getJSONArray("categories")
        val mand = root.getJSONArray("mandatory")
        val opsArr = root.getJSONArray("operations")
        var restored = 0
        db.withTransaction {
            dao.clearOperations()
            dao.clearMandatory()
            dao.clearCategories()
            dao.clearAccounts()
            dao.clearAllPlans()
            dao.clearDeposits()
            dao.clearAllInterest()

            val depJson = root.optJSONArray("deposits")
            val interestJson = root.optJSONArray("interest")
            if (depJson != null) {
                val idMap2 = HashMap<Long, Long>()
                for (i in 0 until depJson.length()) {
                    val o = depJson.getJSONObject(i)
                    val newId = dao.insertDeposit(
                        Deposit(
                            name = o.getString("name").trim(),
                            kind = optStr(o, "kind", "Вклад").ifBlank { "Вклад" },
                            principalCents = o.optLong("principal").coerceAtLeast(0L),
                            baselineYm = o.getString("baseline").trim(),
                            ratePercent = o.optDouble("rate", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
                            ratePeriod = o.optInt("period", 0).coerceIn(0, 1),
                            compound = o.optBoolean("compound", true),
                            payoutDay = o.optInt("payoutDay", 1).coerceIn(1, 31)
                        )
                    )
                    idMap2[o.optLong("id")] = newId
                }
                if (interestJson != null) {
                    val entries = ArrayList<InterestEntry>()
                    for (i in 0 until interestJson.length()) {
                        val o = interestJson.getJSONObject(i)
                        val newDep = idMap2[o.optLong("deposit")] ?: continue
                        entries.add(
                            InterestEntry(
                                depositId = newDep,
                                ym = o.getString("ym").trim(),
                                amountCents = o.optLong("amount").coerceAtLeast(0L),
                                manual = o.optBoolean("manual")
                            )
                        )
                    }
                    if (entries.isNotEmpty()) dao.insertInterest(entries)
                }
            }

            val planJson = root.optJSONArray("plans")
            if (planJson != null) {
                val list = ArrayList<PlanItem>()
                for (i in 0 until planJson.length()) {
                    val o = planJson.getJSONObject(i)
                    val amt = o.optLong("amount")
                    if (amt > 0L) {
                        list.add(PlanItem(ym = o.getString("ym").trim(), category = o.getString("category").trim(), amountCents = amt))
                    }
                }
                if (list.isNotEmpty()) dao.insertPlans(list)
            }

            for (i in 0 until accs.length()) {
                val o = accs.getJSONObject(i)
                val name = o.getString("name").trim()
                if (name.isNotEmpty()) {
                    dao.insertAccount(Account(name = name, initialCents = o.optLong("initial")))
                }
            }

            for (i in 0 until cats.length()) {
                val o = cats.getJSONObject(i)
                val name = o.getString("name").trim()
                if (name.isNotEmpty()) {
                    dao.insertCategory(
                        Category(
                            name = name,
                            isIncome = o.optBoolean("income"),
                            limitCents = o.optLong("limit").coerceAtLeast(0L)
                        )
                    )
                }
            }

            val idMap = HashMap<Long, Long>()
            for (i in 0 until mand.length()) {
                val o = mand.getJSONObject(i)
                val newId = dao.insertMandatory(
                    Mandatory(
                        name = o.getString("name").trim(),
                        day = o.optInt("day", 1).coerceIn(1, 31),
                        endDay = o.optInt("endDay", 0).coerceIn(0, 31),
                        amountCents = o.optLong("amount").coerceAtLeast(0L),
                        category = optStr(o, "category").trim()
                    )
                )
                idMap[o.optLong("id")] = newId
            }

            val seenUids = HashSet<String>()
            for (i in 0 until opsArr.length()) {
                val o = opsArr.getJSONObject(i)
                val oldMandatory = if (!o.isNull("mandatoryId")) o.optLong("mandatoryId") else null
                val rawUid = optStr(o, "uid").trim()
                val uid = if (rawUid.isNotEmpty() && seenUids.add(rawUid)) rawUid else {
                    UUID.randomUUID().toString().also { seenUids.add(it) }
                }
                val rawType = optStr(o, "type", OpType.EXPENSE).trim()
                val safeType = if (rawType in OpType.all) rawType else OpType.EXPENSE
                val amount = o.getLong("amount")
                if (amount <= 0L) continue
                val restoredCreated = o.optLong("createdAt", 0L).coerceAtLeast(0L)
                val restoredUpdated = o.optLong("updatedAt", restoredCreated).coerceAtLeast(0L)
                dao.insertOperation(
                    Operation(
                        uid = uid,
                        date = o.getLong("date"),
                        amountCents = amount,
                        type = safeType,
                        category = optStr(o, "category").trim(),
                        comment = optStr(o, "comment"),
                        person = optStr(o, "person").trim(),
                        account = optStr(o, "account").trim(),
                        destAccount = optStr(o, "dest").trim(),
                        mandatoryId = if (oldMandatory != null) idMap[oldMandatory] else null,
                        synced = o.optBoolean("synced"),
                        createdAt = restoredCreated,
                        updatedAt = restoredUpdated
                    )
                )
                restored++
            }
        }

        val persons = root.optJSONArray("persons")
        val personList = ArrayList<String>()
        if (persons != null) {
            for (i in 0 until persons.length()) {
                val n = if (persons.isNull(i)) "" else persons.optString(i).trim()
                if (n.isNotEmpty()) personList.add(n)
            }
        }
        val restoredGoals = root.optJSONArray("goals")?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val title = optStr(o, "title").trim()
                if (title.isEmpty()) return@mapNotNull null
                SavingsGoal(
                    id = o.optLong("id", i.toLong() + 1L),
                    title = title,
                    targetCents = o.optLong("targetCents", 0L).coerceAtLeast(0L),
                    savedCents = o.optLong("savedCents", 0L).coerceAtLeast(0L)
                )
            }
        }
        val restoredInstallments = root.optJSONArray("installments")?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val title = optStr(o, "title").trim()
                if (title.isEmpty()) return@mapNotNull null
                val paidMonthsSet = o.optJSONArray("paidMonths")?.let { pm ->
                    (0 until pm.length()).mapNotNull { j ->
                        if (pm.isNull(j)) null else pm.optString(j).trim().takeIf { it.isNotEmpty() }
                    }.toSet()
                } ?: emptySet()
                InstallmentItem(
                    id = o.optLong("id", i.toLong() + 1L),
                    title = title,
                    totalDebtCents = o.optLong("totalDebtCents", 0L).coerceAtLeast(0L),
                    paidCents = o.optLong("paidCents", 0L).coerceAtLeast(0L),
                    monthlyPaymentCents = o.optLong("monthlyPaymentCents", 0L).coerceAtLeast(0L),
                    paymentDay = o.optInt("paymentDay", 10).coerceIn(1, 31),
                    comment = optStr(o, "comment"),
                    paymentsCount = o.optInt("paymentsCount", 0).coerceAtLeast(0),
                    endMonth = optStr(o, "endMonth").trim(),
                    linkToMandatory = o.optBoolean("linkToMandatory", false),
                    startMonth = optStr(o, "startMonth").trim(),
                    paidMonths = paidMonthsSet
                )
            }
        }
        val restoredEndMonths = root.optJSONObject("mandatoryEndMonths")?.let { parseStringMap(it) }
        val restoredIcons = root.optJSONObject("categoryIcons")?.let { parseStringMap(it) }
        val restoredNoSpend = root.optJSONArray("noSpendDays")?.let { arr ->
            (0 until arr.length()).mapNotNull {
                if (arr.isNull(it)) null else arr.optString(it).trim().takeIf { s -> s.isNotEmpty() }
            }.toSet()
        }

        val currency = optStr(root, "currency", "₽")
        store.update { st ->
            st.copy(
                persons = if (personList.isEmpty()) listOf("Я") else personList,
                currency = currency.ifBlank { "₽" },
                userName = optStr(root, "userName"),
                monthlyIncome = root.optLong("monthlyIncome", 0L).coerceAtLeast(0L),
                monthlyBudget = root.optLong("monthlyBudget", 0L).coerceAtLeast(0L),
                fixedAllowance = root.optLong("fixedAllowance", 0L).coerceAtLeast(0L),
                expectedBonus = root.optLong("expectedBonus", 0L).coerceAtLeast(0L),
                bonusBase = root.optLong("bonusBase", 0L).coerceAtLeast(0L),
                bonusPercent = root.optDouble("bonusPercent", 0.0).takeIf { it.isFinite() }?.toFloat()?.coerceAtLeast(0f) ?: 0f,
                bonusDeductNdfl = root.optBoolean("bonusDeductNdfl", true),
                savingsPercent = root.optInt("savingsPercent", 10).coerceIn(1, 50),
                cushionCents = root.optLong("cushionCents", 0L).coerceAtLeast(0L),
                activeStrategy = optStr(root, "activeStrategy"),
                excludeInterestFromIncome = root.optBoolean("excludeInterestFromIncome", true),
                salary1Days = optStr(root, "salary1Days"),
                salary2Days = optStr(root, "salary2Days"),
                benefitsDay = optStr(root, "benefitsDay"),
                bonusDay = optStr(root, "bonusDay"),
                goals = restoredGoals ?: emptyList(),
                installments = restoredInstallments ?: emptyList(),
                mandatoryEndMonths = restoredEndMonths ?: emptyMap(),
                categoryIcons = restoredIcons ?: emptyMap(),
                noSpendDays = restoredNoSpend ?: emptySet(),
                lastPullServerMs = 0L,
                onboarded = true
            )
        }
        return "Восстановлено операций: $restored."
    }

    suspend fun buildReportJson(
        ym: YearMonth,
        st: AppSettings,
        dao: BudgetDao,
        depositsList: List<Deposit>,
        interestList: List<InterestEntry>
    ): String {
        val today = LocalDate.now()
        val allOps = dao.operationsOnce()
        val liveDeposits = depositsList.ifEmpty { dao.depositsOnce() }
        val liveInterest = interestList.ifEmpty { dao.interestOnce() }
        val activeMandatory = dao.mandatoryOnce().filter { st.isMandatoryActive(it.name, ym) }
        val md = Plans.monthData(
            allOps, dao.accountsOnce(), activeMandatory, dao.plansOnce(), dao.categoriesOnce(), st, ym, today, liveInterest
        )
        fun rub(c: Long): Double = BigDecimal.valueOf(c, 2).toDouble()
        val root = JSONObject()
        root.put("token", st.token)
        root.put("action", "exportReport")

        val meta = JSONObject()
        meta.put("name", st.userName)
        meta.put("currency", st.currency)
        meta.put("ym", ym.toString())
        meta.put("title", Fmt.monthTitle(ym))
        meta.put("generated", today.toString())
        meta.put("income", rub(md.summary.income))
        meta.put("expense", rub(md.summary.expense))
        meta.put("opening", rub(md.summary.opening))
        meta.put("closing", rub(md.summary.closing))
        meta.put("budget", rub(md.budget))
        meta.put("projected", rub(md.forecast.projectedExpense))
        meta.put("elapsed", md.forecast.elapsed)
        meta.put("days", md.forecast.daysInMonth)
        meta.put("verdict", md.forecast.verdict.name.lowercase())
        root.put("meta", meta)

        val names = (md.limits.keys + md.spentByCategory.keys).toList().sortedBy { Fmt.planRank(it) }
        val planArr = JSONArray()
        names.forEach { n ->
            planArr.put(
                JSONObject().put("category", n).put("label", Fmt.emoji(n) + " " + n)
                    .put("plan", rub(md.limits[n] ?: 0L)).put("fact", rub(md.spentByCategory[n] ?: 0L))
            )
        }
        root.put("plan", planArr)

        val daily = Stats.dailyExpenses(md.ops, ym)
        root.put("daily", JSONArray(daily.map { rub(it) }))

        val yearOps = Stats.opsInYear(allOps, ym.year)
        val exp = Stats.monthlyTotals(yearOps, OpType.EXPENSE)
        val inc = Stats.monthlyTotals(yearOps, OpType.INCOME)
        val months = JSONArray()
        for (i in 0 until 12) {
            months.put(JSONObject().put("name", Fmt.shortMonth(i + 1)).put("income", rub(inc[i])).put("expense", rub(exp[i])))
        }
        val top = JSONArray()
        Stats.categoryStats(yearOps, OpType.EXPENSE).take(15).forEach {
            top.put(JSONObject().put("label", Fmt.emoji(it.name) + " " + it.name).put("amount", rub(it.sum)))
        }
        root.put("year", JSONObject().put("year", ym.year).put("months", months).put("top", top))

        val depRows = JSONArray()
        liveDeposits.forEach { d ->
            val info = Deposits.info(d, liveInterest)
            depRows.put(
                JSONObject().put("label", "🐷 " + d.name).put("kind", d.kind).put("balance", rub(info.balance))
                    .put("rate", Deposits.rateText(d)).put("monthly", rub(info.expectedMonthly))
                    .put("received", rub(info.received))
            )
        }
        root.put("deposits", depRows)

        val opsArr = JSONArray()
        md.ops.sortedBy { it.date }.forEach { o ->
            opsArr.put(
                JSONObject().put("date", LocalDate.ofEpochDay(o.date).toString()).put("type", o.type)
                    .put("category", o.category).put("comment", o.comment).put("person", o.person)
                    .put("account", if (o.type == OpType.TRANSFER) o.account + " → " + o.destAccount else o.account)
                    .put("amount", rub(o.amountCents))
            )
        }
        root.put("operations", opsArr)
        return root.toString()
    }

    private fun parseStringMap(obj: JSONObject): Map<String, String> {
        val map = HashMap<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (!obj.isNull(k)) map[k] = obj.optString(k)
        }
        return map
    }
}
