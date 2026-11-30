package ru.familybudget.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.OnboardingData
import ru.familybudget.app.OnboardingDeposit
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.Plans

private const val LAST_STEP = 2

/** Упрощённая стартовая настройка в 3 шага: деньги сейчас → вклады и подушка → лимиты с быстрыми чипами. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(vm: BudgetViewModel) {
    val categories by vm.categories.collectAsState()
    val settings by vm.settings.collectAsState()
    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    var partner by rememberSaveable { mutableStateOf("") }
    var currency by rememberSaveable { mutableStateOf("₽") }
    var card by rememberSaveable { mutableStateOf("") }
    var cash by rememberSaveable { mutableStateOf("") }
    var income by rememberSaveable { mutableStateOf("") }
    var allowance by rememberSaveable { mutableStateOf("") }
    val todayDate = remember { java.time.LocalDate.now() }
    val isMonthEnd = todayDate.dayOfMonth >= 28
    var forNextMonth by rememberSaveable { mutableStateOf(isMonthEnd) }
    var repeatPlanNextMonth by rememberSaveable { mutableStateOf(true) }
    var billsAlreadyPaid by rememberSaveable { mutableStateOf(false) }
    var savingsPercent by rememberSaveable { mutableIntStateOf(10) }
    var salary1Days by rememberSaveable { mutableStateOf("") }
    var salary2Days by rememberSaveable { mutableStateOf("") }
    var benefitsDay by rememberSaveable { mutableStateOf("") }
    var bonusDay by rememberSaveable { mutableStateOf("") }

    // Вклады на старте (Шаг 2)
    val deposits = remember { mutableStateListOf<OnboardingDeposit>() }
    var depName by rememberSaveable { mutableStateOf("") }
    var depAmount by rememberSaveable { mutableStateOf("") }
    var depRate by rememberSaveable { mutableStateOf("18") }

    // Обязательные и базовые категории на старте (без дубля «Коммуналка»!)
    val coreGoals = remember {
        listOf(
            "Аренда квартиры",
            "Коммунальные платежи",
            "Продукты",
            "Транспорт",
            "Связь и интернет",
            "Ребёнок"
        )
    }
    val names = remember(categories) {
        val rest = Plans.orderedExpenseCategories(categories)
            .filter { it !in coreGoals && !it.equals("Коммуналка", ignoreCase = true) }
        coreGoals + rest
    }
    val values = remember { mutableStateMapOf<String, String>() }

    val incomeCents = Fmt.parseCents(income) ?: 0L
    val cushionCents = incomeCents * savingsPercent / 100L
    val total = names.sumOf { Fmt.parseCents(values[it].orEmpty()) ?: 0L }
    val free = incomeCents - total - cushionCents

    fun addDelta(current: String, deltaRub: Long): String {
        val curRub = (Fmt.parseCents(current) ?: 0L) / 100L
        return (curRub + deltaRub).coerceAtLeast(0L).toString()
    }

    fun applyPreset(mode: String) {
        val baseRub = (incomeCents / 100L).takeIf { it > 0L } ?: 100_000L
        val mult = when (mode) {
            "eco" -> 0.75
            "comfort" -> 0.95
            else -> 0.85
        }
        val avail = (baseRub * mult).toLong()
        fun roundK(v: Double): String = (((v / 1000.0).toLong()).coerceAtLeast(1L) * 1000L).toString()
        values["Аренда квартиры"] = roundK(avail * 0.30)
        values["Коммунальные платежи"] = roundK(avail * 0.06)
        values["Продукты"] = roundK(avail * 0.25)
        values["Транспорт"] = roundK(avail * 0.08)
        values["Связь и интернет"] = roundK(avail * 0.03)
        values["Развлечения"] = roundK(avail * 0.10)
    }

    BackHandler(enabled = step > 0) { step -= 1 }

    Box(Modifier.fillMaxSize().background(AppColors.ambientBackground())) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "🚀 Шаг ${step + 1} из ${LAST_STEP + 1}",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = { vm.skipOnboarding() }) { Text("Пропустить") }
            }
            LinearProgressIndicator(
                progress = { (step + 1).toFloat() / (LAST_STEP + 1) },
                modifier = Modifier.fillMaxWidth()
            )

            when (step) {
                0 -> {
                    Text("Привет! Настроим бюджет за минуту", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Sheet.glass(),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            TextField2(name, { name = it }, "Ваше имя")
                            TextField2(partner, { partner = it }, "Партнёр / семья (необязательно)")
                            ChipPicker("Валюта", currency, listOf("₽", "$", "€", "₸", "₴", "Br"), { currency = it })
                            Text("Стиль интерфейса", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = settings.uiStyle != "classic",
                                    onClick = { vm.setUiStyle("modern") },
                                    label = { Text("Матовое стекло") }
                                )
                                FilterChip(
                                    selected = settings.uiStyle == "classic",
                                    onClick = { vm.setUiStyle("classic") },
                                    label = { Text("Классика") }
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Sheet.glass(),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("💼 Официальная зарплата", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Укажите постоянную зарплату без премий (премию вы сможете рассчитывать и фиксировать отдельно). Изменить можно в любой момент в «Ещё» → «Зарплата и премия».",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            MoneyField(income, { income = it }, "Официальная зарплата без премий ($currency)")
                            QuickChips(listOf(50_000L, 100_000L, 150_000L, 200_000L)) { d -> income = addDelta(income, d) }
                            MoneyField(allowance, { allowance = it }, "Пособие в месяц, если есть ($currency)")
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Sheet.glass(),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("📅 Даты поступлений (необязательно)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Укажите числа месяца (через запятую, если аванс и зарплата, напр. 10, 25). Потом их всегда можно изменить в «Ещё» → «Профиль».",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextField2(salary1Days, { salary1Days = it }, "Зарплата 1-го участника (напр. 10, 25)")
                            TextField2(salary2Days, { salary2Days = it }, "Зарплата 2-го участника (напр. 5, 20)")
                            TextField2(benefitsDay, { benefitsDay = it }, "Пособия (число месяца, напр. 3)")
                            TextField2(bonusDay, { bonusDay = it }, "Ежемесячные премии (число, напр. 15)")
                        }
                    }
                }

                1 -> {
                    Text("🏦 Вклады и подушка безопасности", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Добавьте текущие вклады или накопительные счета — они будут считаться отдельно от свободных денег на траты.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Sheet.glass(),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            TextField2(depName, { depName = it }, "Название (например, Накопительный счёт)")
                            MoneyField(depAmount, { depAmount = it }, "Сумма на вкладе ($currency)")
                            QuickChips(listOf(10_000L, 50_000L, 100_000L, 250_000L)) { d -> depAmount = addDelta(depAmount, d) }
                            MoneyField(depRate, { depRate = it }, "Ставка % годовых (например, 18)")
                            OutlinedButton(
                                onClick = {
                                    val cents = Fmt.parseCents(depAmount) ?: 0L
                                    val rate = depRate.replace(',', '.').toDoubleOrNull() ?: 0.0
                                    if (cents > 0L) {
                                        deposits.add(
                                            OnboardingDeposit(
                                                name = depName.trim().ifBlank { "Вклад ${deposits.size + 1}" },
                                                principalCents = cents,
                                                ratePercent = rate
                                            )
                                        )
                                        depName = ""
                                        depAmount = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("+ Добавить вклад")
                            }
                            if (deposits.isNotEmpty()) {
                                HorizontalDivider(color = Sheet.border().copy(alpha = 0.5f))
                                deposits.forEachIndexed { idx, d ->
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(d.name, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                "${Fmt.money(d.principalCents, currency, false)} · ${d.ratePercent}% годовых",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        TextButton(onClick = { deposits.removeAt(idx) }) { Text("Убрать") }
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Sheet.glass(),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("🛡️ Откладывать на подушку безопасности", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(5, 10, 15, 20).forEach { pct ->
                                    FilterChip(
                                        selected = savingsPercent == pct,
                                        onClick = { savingsPercent = pct },
                                        label = { Text("$pct%") }
                                    )
                                }
                            }
                            if (incomeCents > 0L) {
                                Text(
                                    "Это ${Fmt.money(cushionCents, currency, false)} в месяц",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.income(),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                else -> {
                    Text("🎯 Лимиты на месяц", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Выберите готовый шаблон в 1 касание или наберите суммы быстрыми кнопками:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = false, onClick = { applyPreset("eco") }, label = { Text("🌱 Экономный") })
                        FilterChip(selected = false, onClick = { applyPreset("balanced") }, label = { Text("⚖️ Сбалансированный") })
                        FilterChip(selected = false, onClick = { applyPreset("comfort") }, label = { Text("✨ Комфортный") })
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Sheet.tone(if (free >= 0) Tone.INCOME else Tone.EXPENSE),
                        border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Запланировано: ${Fmt.money(total, currency, false)}", fontWeight = FontWeight.SemiBold)
                            if (incomeCents > 0L) {
                                Text("Подушка ($savingsPercent%): ${Fmt.money(cushionCents, currency, false)}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    if (free >= 0) "Свободный остаток: ${Fmt.money(free, currency, false)}"
                                    else "Превышение на: ${Fmt.money(-free, currency, false)}",
                                    fontWeight = FontWeight.Bold,
                                    color = if (free >= 0) AppColors.income() else AppColors.expense()
                                )
                            }
                        }
                    }

                    if (isMonthEnd) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = forNextMonth, onCheckedChange = { forNextMonth = it })
                                Column {
                                    Text("📅 Конец месяца (${todayDate.dayOfMonth}-е число)", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        "Настроить план сразу на следующий месяц (${Fmt.monthTitle(java.time.YearMonth.now().plusMonths(1))})",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = repeatPlanNextMonth, onCheckedChange = { repeatPlanNextMonth = it })
                        Text(
                            "Переносить этот план на следующий месяц (можно скорректировать в любой момент)",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = billsAlreadyPaid, onCheckedChange = { billsAlreadyPaid = it })
                        Text(
                            "Обязательные платежи в этом месяце уже оплачены",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Sheet.glass(),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            names.forEach { cat ->
                                val curVal = values[cat].orEmpty()
                                MoneyField(curVal, { values[cat] = it }, cat)
                                QuickChips(listOf(5_000L, 10_000L, 20_000L)) { d ->
                                    values[cat] = addDelta(values[cat].orEmpty(), d)
                                }
                            }
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (step > 0) {
                    OutlinedButton(onClick = { step -= 1 }, modifier = Modifier.weight(1f)) {
                        Text("Назад")
                    }
                }
                Button(
                    onClick = {
                        if (step < LAST_STEP) {
                            step += 1
                        } else {
                            val plan = names.mapNotNull { n ->
                                val c = Fmt.parseCents(values[n].orEmpty()) ?: 0L
                                if (c > 0L) n to c else null
                            }.toMap()
                            vm.completeOnboarding(
                                OnboardingData(
                                    name = name,
                                    partner = partner,
                                    currency = currency,
                                    cardCents = 0L,
                                    cashCents = 0L,
                                    incomeCents = incomeCents,
                                    recordIncome = false,
                                    plan = plan,
                                    billsAlreadyPaid = billsAlreadyPaid,
                                    savingsPercent = savingsPercent,
                                    initialDeposits = deposits.toList(),
                                    forNextMonth = forNextMonth
                                )
                            )
                            val allowanceCents = Fmt.parseCents(allowance) ?: 0L
                            if (allowanceCents > 0L) {
                                vm.saveSalaryAndBonus(
                                    monthlyIncomeCents = incomeCents,
                                    fixedAllowanceCents = allowanceCents,
                                    expectedBonusCents = settings.expectedBonus,
                                    bonusBaseCents = settings.bonusBase,
                                    bonusPercent = settings.bonusPercent,
                                    bonusDeductNdfl = settings.bonusDeductNdfl
                                )
                            }
                            if (salary1Days.isNotBlank() || salary2Days.isNotBlank() || benefitsDay.isNotBlank() || bonusDay.isNotBlank()) {
                                vm.setIncomeDates(salary1Days, salary2Days, benefitsDay, bonusDay)
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (step < LAST_STEP) "Дальше →" else "Готово! 🚀")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickChips(deltas: List<Long>, onAdd: (Long) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        deltas.forEach { d ->
            val label = "+${d / 1000}к"
            Surface(
                shape = RoundedCornerShape(50),
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, Sheet.glassBorderBrush()),
                modifier = Modifier.clickable { onAdd(d) }
            ) {
                Text(
                    label,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
