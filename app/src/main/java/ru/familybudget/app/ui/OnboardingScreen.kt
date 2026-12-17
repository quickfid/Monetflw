package ru.familybudget.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.OnboardingData
import ru.familybudget.app.OnboardingDeposit
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.logic.Fmt
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToLong

private val ONBOARD_CATS = listOf(
    "Аренда квартиры",
    "Коммунальные платежи",
    "Связь и интернет",
    "Продукты",
    "Транспорт",
    "Кредит"
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(vm: BudgetViewModel) {
    val settings by vm.settings.collectAsState()
    val cur = settings.currency.ifBlank { "₽" }
    val initialName = settings.userName
    val initialPartner = settings.persons.getOrNull(1).orEmpty()
    val onFinish: (OnboardingData) -> Unit = { vm.completeOnboarding(it) }
    val onSkip: () -> Unit = { vm.skipOnboarding() }
    val today = remember { LocalDate.now() }
    val isEndOfMonth = today.dayOfMonth >= 28

    var step by remember { mutableIntStateOf(0) }
    BackHandler(enabled = step > 0) { step-- }

    // Шаг 1: Доход месяца
    var salary by remember { mutableStateOf("") }
    var allowance by remember { mutableStateOf("") }
    var forNextMonth by remember { mutableStateOf(isEndOfMonth) }

    // Шаг 2: Обязательные категории + даты платежей + свои доп. категории + сплиты и рассрочки
    val selectedCats = remember { mutableStateMapOf<String, Boolean>() }
    val catAmounts = remember { mutableStateMapOf<String, String>() }
    val catDays = remember { mutableStateMapOf<String, String>() }
    val customCats = remember { mutableStateListOf<Pair<String, Long>>() }
    var customCatName by remember { mutableStateOf("") }
    var customCatAmount by remember { mutableStateOf("") }
    val splits = remember { mutableStateListOf<Mandatory>() }
    var splitName by remember { mutableStateOf("") }
    var splitAmount by remember { mutableStateOf("") }
    var splitDay by remember { mutableStateOf("10") }

    // Шаг 3: Вклады и накопительные счета
    val deposits = remember { mutableStateListOf<OnboardingDeposit>() }
    var depIsSavings by remember { mutableStateOf(false) }
    var depName by remember { mutableStateOf("") }
    var depAmount by remember { mutableStateOf("") }
    var depRate by remember { mutableStateOf("18") }
    var depPayoutDay by remember { mutableStateOf("1") }
    var depWithdraw by remember { mutableStateOf(false) } // true = снимаю в доход, false = капитализация

    val baseIncomeCents = (Fmt.parseCents(salary) ?: 0L) + (Fmt.parseCents(allowance) ?: 0L)
    val depositsMonthlyInterestCents = deposits
        .sumOf { (it.principalCents * (it.ratePercent / 100.0) / 12.0).roundToLong() }
    // Доход по вкладам и накопительным счетам — это накопление, в доход месяца на траты не включаем.
    val totalIncomeCents = baseIncomeCents

    val planMap: Map<String, Long> = buildMap {
        ONBOARD_CATS
            .filter { selectedCats[it] == true }
            .forEach { cat ->
                val amt = Fmt.parseCents(catAmounts[cat].orEmpty()) ?: 0L
                if (amt > 0L) put(cat, amt)
            }
        customCats.forEach { (name, amt) ->
            val clean = name.trim()
            if (clean.isNotEmpty() && amt > 0L) put(clean, amt)
        }
    }
    val mandatoryCatsTotal = planMap.values.sum()
    val splitsTotal = splits.sumOf { it.amountCents }
    val totalCommittedCents = mandatoryCatsTotal + splitsTotal
    val freeToSpendCents = (totalIncomeCents - totalCommittedCents).coerceAtLeast(0L)

    val targetYm = if (forNextMonth) YearMonth.now().plusMonths(1) else YearMonth.now()
    val remainingCurrentDays = (today.lengthOfMonth() - today.dayOfMonth + 1).coerceAtLeast(1)
    val daysInTarget = if (forNextMonth && isEndOfMonth) {
        remainingCurrentDays + targetYm.lengthOfMonth()
    } else {
        targetYm.lengthOfMonth().coerceAtLeast(1)
    }
    val perDayCents = freeToSpendCents / daysInTarget

    val stepTitles = listOf(
        "Сколько придёт в этом месяце",
        "Обязательные расходы и сплиты",
        "Вклады и накопительные счета",
        "Готовый план месяца"
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (step > 0) {
                        OutlinedButton(
                            onClick = { step-- },
                            modifier = Modifier.weight(1f).height(52.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Назад", style = MaterialTheme.typography.titleMedium)
                        }
                    } else {
                        TextButton(
                            onClick = onSkip,
                            modifier = Modifier.height(52.dp)
                        ) {
                            Text("Пропустить", style = MaterialTheme.typography.titleMedium)
                        }
                    }

                    Button(
                        onClick = {
                            if (step < 3) {
                                step++
                            } else {
                                onFinish(
                                    OnboardingData(
                                        name = initialName.ifBlank { "Я" },
                                        partner = initialPartner,
                                        currency = cur,
                                        cardCents = 0L,
                                        cashCents = 0L,
                                        incomeCents = totalIncomeCents,
                                        recordIncome = false,
                                        plan = planMap,
                                        billsAlreadyPaid = false,
                                        savingsPercent = 10,
                                        initialDeposits = deposits.toList(),
                                        forNextMonth = forNextMonth,
                                        monthlyBudgetCents = totalIncomeCents,
                                        splits = splits.toList(),
                                        planDays = catDays.mapNotNull { (k, v) ->
                                            v.toIntOrNull()?.coerceIn(1, 31)?.let { k to it }
                                        }.toMap()
                                    )
                                )
                            }
                        },
                        modifier = Modifier.weight(1.4f).height(52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            if (step < 3) "Далее" else "Начать месяц",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Прогресс-бар шагов
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(4) { i ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (i <= step) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                }
            }

            Text(
                "Шаг ${step + 1} из 4",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                stepTitles[step],
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            when (step) {
                0 -> {
                    Text(
                        "Укажите сумму, которая должна прийти в этом месяце — от неё рассчитаем план и дневной лимит.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MoneyField(
                        value = salary,
                        onChange = { salary = it },
                        label = "Ожидаемый доход за месяц ($cur)"
                    )
                    MoneyField(
                        value = allowance,
                        onChange = { allowance = it },
                        label = "Пособия, подработки, доп. доход ($cur)"
                    )
                    if (isEndOfMonth) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Планирую на следующий месяц", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text("Сегодня ${today.dayOfMonth}-е — можно сразу открыть ${Fmt.monthTitle(YearMonth.now().plusMonths(1))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = forNextMonth, onCheckedChange = { forNextMonth = it })
                            }
                        }
                    }
                    if (baseIncomeCents > 0L) {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(18.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Доход за месяц", style = MaterialTheme.typography.titleMedium)
                                Text(Fmt.money(baseIncomeCents, cur), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                1 -> {
                    Text(
                        "Выберите категории, на которые точно нужно выделить деньги, и добавьте сплиты или рассрочки.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ONBOARD_CATS.forEach { cat ->
                            val sel = selectedCats[cat] == true
                            FilterChip(
                                selected = sel,
                                onClick = { selectedCats[cat] = !sel },
                                label = { Text(cat, style = MaterialTheme.typography.bodyMedium) }
                            )
                        }
                    }

                    ONBOARD_CATS.filter { selectedCats[it] == true }.forEach { cat ->
                        val isBillCat = Fmt.isBill(cat)
                        if (isBillCat) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.weight(1.4f)) {
                                    MoneyField(
                                        value = catAmounts[cat].orEmpty(),
                                        onChange = { catAmounts[cat] = it },
                                        label = "$cat ($cur)"
                                    )
                                }
                                Box(Modifier.weight(0.75f)) {
                                    TextField2(
                                        value = catDays[cat] ?: Fmt.billDay(cat).toString(),
                                        onChange = { s -> catDays[cat] = s.filter { it.isDigit() }.take(2) },
                                        label = "День"
                                    )
                                }
                            }
                        } else {
                            MoneyField(
                                value = catAmounts[cat].orEmpty(),
                                onChange = { catAmounts[cat] = it },
                                label = "$cat ($cur/мес)"
                            )
                        }
                    }

                    // Свои дополнительные категории
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Своя категория", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.weight(1.3f)) {
                                    TextField2(
                                        value = customCatName,
                                        onChange = { customCatName = it },
                                        label = "Название (напр., Спортзал)"
                                    )
                                }
                                Box(Modifier.weight(1f)) {
                                    MoneyField(
                                        value = customCatAmount,
                                        onChange = { customCatAmount = it },
                                        label = "Сумма ($cur)"
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = {
                                    val amt = Fmt.parseCents(customCatAmount) ?: 0L
                                    if (customCatName.isNotBlank() && amt > 0L) {
                                        customCats.add(customCatName.trim() to amt)
                                        customCatName = ""
                                        customCatAmount = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(46.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Add, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Добавить свою категорию")
                            }
                        }
                    }

                    customCats.forEachIndexed { idx, (cName, cAmt) ->
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(cName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text("${Fmt.money(cAmt, cur)}/мес", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { customCats.removeAt(idx) }) {
                                    Icon(Icons.Rounded.Delete, "Удалить", tint = AppColors.expense())
                                }
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Сплиты и рассрочки", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            TextField2(
                                value = splitName,
                                onChange = { splitName = it },
                                label = "Название (например, Яндекс Сплит)"
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.weight(1.4f)) {
                                    MoneyField(
                                        value = splitAmount,
                                        onChange = { splitAmount = it },
                                        label = "Платёж ($cur)"
                                    )
                                }
                                Box(Modifier.weight(0.9f)) {
                                    TextField2(
                                        value = splitDay,
                                        onChange = { s -> splitDay = s.filter { it.isDigit() }.take(2) },
                                        label = "День (1–31)"
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = {
                                    val amt = Fmt.parseCents(splitAmount) ?: 0L
                                    if (splitName.isNotBlank() && amt > 0L) {
                                        val d = (splitDay.toIntOrNull() ?: 10).coerceIn(1, 31)
                                        splits.add(Mandatory(name = splitName.trim(), day = d, amountCents = amt, category = "Сплит и рассрочки"))
                                        splitName = ""
                                        splitAmount = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Add, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Добавить сплит / рассрочку")
                            }
                        }
                    }

                    splits.forEachIndexed { idx, sp ->
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(sp.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text("${sp.day}-го числа • ${Fmt.money(sp.amountCents, cur)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { splits.removeAt(idx) }) {
                                    Icon(Icons.Rounded.Delete, "Удалить", tint = AppColors.expense())
                                }
                            }
                        }
                    }

                    if (totalCommittedCents > 0L) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                        ) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Обязательно и сплиты: ${Fmt.money(totalCommittedCents, cur)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                if (totalIncomeCents > 0L) {
                                    Text("Остаётся свободно: ${Fmt.money(freeToSpendCents, cur)}", style = MaterialTheme.typography.bodyMedium, color = AppColors.income())
                                }
                            }
                        }
                    }
                }

                2 -> {
                    Text(
                        "Внесите ваши вклады и накопительные счета. Если вы снимаете проценты — они автоматически прибавятся к доходу этого месяца.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !depIsSavings,
                            onClick = { depIsSavings = false },
                            label = { Text("Вклад") }
                        )
                        FilterChip(
                            selected = depIsSavings,
                            onClick = { depIsSavings = true },
                            label = { Text("Накопительный счёт") }
                        )
                    }

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            TextField2(
                                value = depName,
                                onChange = { depName = it },
                                label = if (depIsSavings) "Название счёта (например, Сбер Накопительный)" else "Название вклада (например, Вклад Т-Банк)"
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.weight(1.4f)) {
                                    MoneyField(
                                        value = depAmount,
                                        onChange = { depAmount = it },
                                        label = "Сумма ($cur)"
                                    )
                                }
                                Box(Modifier.weight(0.9f)) {
                                    TextField2(
                                        value = depRate,
                                        onChange = { s -> depRate = s.filter { it.isDigit() || it == '.' || it == ',' }.take(5) },
                                        label = "% годовых"
                                    )
                                }
                            }
                            TextField2(
                                value = depPayoutDay,
                                onChange = { s -> depPayoutDay = s.filter { it.isDigit() }.take(2) },
                                label = "День начисления процентов (1–31)"
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (depWithdraw) "Снимаю проценты в доход месяца" else "Проценты остаются на счёте (под %)",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Switch(checked = depWithdraw, onCheckedChange = { depWithdraw = it })
                            }
                            FilledTonalButton(
                                onClick = {
                                    val amt = Fmt.parseCents(depAmount) ?: 0L
                                    val rate = depRate.replace(',', '.').toDoubleOrNull() ?: 0.0
                                    if (depName.isNotBlank() && amt > 0L) {
                                        deposits.add(
                                            OnboardingDeposit(
                                                name = depName.trim(),
                                                principalCents = amt,
                                                ratePercent = rate,
                                                compound = !depWithdraw,
                                                isSavings = depIsSavings,
                                                payoutDay = (depPayoutDay.toIntOrNull() ?: 1).coerceIn(1, 31)
                                            )
                                        )
                                        depName = ""
                                        depAmount = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Add, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Добавить в список")
                            }
                        }
                    }

                    deposits.forEachIndexed { idx, d ->
                        val monthlyPct = (d.principalCents * (d.ratePercent / 100.0) / 12.0).roundToLong()
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${if (d.isSavings) "Накопительный" else "Вклад"} • ${d.name}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "${Fmt.money(d.principalCents, cur)} под ${d.ratePercent}% (~${Fmt.money(monthlyPct, cur)}/мес) • ${if (d.compound) "остаются под %" else "снимаю в доход"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { deposits.removeAt(idx) }) {
                                    Icon(Icons.Rounded.Delete, "Удалить", tint = AppColors.expense())
                                }
                            }
                        }
                    }
                }

                3 -> {
                    Text(
                        "Так будет выглядеть ваш главный экран на ${Fmt.monthTitle(targetYm)}:",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.13f))
                    ) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                "План • ${Fmt.monthTitle(targetYm)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Общий доход в этом месяце", style = MaterialTheme.typography.bodyLarge)
                                Text(Fmt.money(totalIncomeCents, cur), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            if (depositsMonthlyInterestCents > 0L) {
                                Text(
                                    "Накопления (проценты по вкладам, не в тратах): +${Fmt.money(depositsMonthlyInterestCents, cur)}/мес",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.income()
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Обязательные и сплиты", style = MaterialTheme.typography.bodyLarge)
                                Text(Fmt.money(totalCommittedCents, cur), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            }
                            HorizontalDivider()
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                                Column {
                                    Text("Можно потратить", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("~${Fmt.money(perDayCents, cur)} в день", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    Fmt.money(freeToSpendCents, cur),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = AppColors.income()
                                )
                            }
                        }
                    }

                    if (splits.isNotEmpty() || deposits.isNotEmpty()) {
                        Text("В таймлайн месяца добавится:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        splits.sortedBy { it.day }.forEach { sp ->
                            Text("• ${sp.day}-го числа — ${sp.name}: ${Fmt.money(sp.amountCents, cur)}", style = MaterialTheme.typography.bodyMedium)
                        }
                        deposits.forEach { d ->
                            val monthlyPct = (d.principalCents * (d.ratePercent / 100.0) / 12.0).roundToLong()
                            Text("• Проценты по «${d.name}»: +${Fmt.money(monthlyPct, cur)} (${if (d.compound) "на счёт" else "в доход"})", style = MaterialTheme.typography.bodyMedium, color = AppColors.income())
                        }
                    }
                }
            }
        }
    }
}
