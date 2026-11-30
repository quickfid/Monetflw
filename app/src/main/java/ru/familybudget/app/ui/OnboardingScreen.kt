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
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.unit.sp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.OnboardingData
import ru.familybudget.app.OnboardingDeposit
import ru.familybudget.app.logic.Fmt
import java.time.LocalDate
import java.time.YearMonth

private const val LAST_STEP = 2

/** Простая и крупная стартовая настройка в 3 шага: доход → вклады → план на месяц. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(vm: BudgetViewModel) {
    val settings by vm.settings.collectAsState()
    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    val currency = settings.currency.ifBlank { "₽" }
    var income by rememberSaveable { mutableStateOf("") }
    var allowance by rememberSaveable { mutableStateOf("") }
    var totalBudgetText by rememberSaveable { mutableStateOf("") }

    val todayDate = remember { LocalDate.now() }
    val isMonthEnd = todayDate.dayOfMonth >= 28
    var forNextMonth by rememberSaveable { mutableStateOf(isMonthEnd) }
    var repeatPlanNextMonth by rememberSaveable { mutableStateOf(true) }

    // Шаг 2: Вклады и накопительные счета
    val deposits = remember { mutableStateListOf<OnboardingDeposit>() }
    var depName by rememberSaveable { mutableStateOf("") }
    var depAmount by rememberSaveable { mutableStateOf("") }
    var depRate by rememberSaveable { mutableStateOf("18") }

    // Шаг 3: 6 основных обязательных категорий (без дублей и лишнего шума)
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
    val values = remember { mutableStateMapOf<String, String>() }

    val incomeCents = Fmt.parseCents(income) ?: 0L
    val allowanceCents = Fmt.parseCents(allowance) ?: 0L
    val totalIncomeCents = incomeCents + allowanceCents
    val manualBudgetCents = Fmt.parseCents(totalBudgetText) ?: 0L
    val categoriesSum = coreGoals.sumOf { Fmt.parseCents(values[it].orEmpty()) ?: 0L }
    val effectiveBudget = if (manualBudgetCents > 0L) manualBudgetCents else categoriesSum
    val free = totalIncomeCents - effectiveBudget
    val targetYm = if (forNextMonth) YearMonth.now().plusMonths(1) else YearMonth.now()
    val daysInTarget = targetYm.lengthOfMonth().coerceAtLeast(1)
    val previewDaily = effectiveBudget / daysInTarget
    val previewWeekly = previewDaily * 7L

    fun addDelta(current: String, deltaRub: Long): String {
        val curRub = (Fmt.parseCents(current) ?: 0L) / 100L
        return (curRub + deltaRub).coerceAtLeast(0L).toString()
    }

    fun applyPreset(mode: String) {
        val baseRub = (totalIncomeCents / 100L).takeIf { it > 0L } ?: 100_000L
        val mult = when (mode) {
            "eco" -> 0.75
            "comfort" -> 0.95
            else -> 0.85
        }
        val avail = (baseRub * mult).toLong()
        fun roundK(v: Double): String = (((v / 1000.0).toLong()).coerceAtLeast(1L) * 1000L).toString()
        values["Аренда квартиры"] = roundK(avail * 0.30)
        values["Коммунальные платежи"] = roundK(avail * 0.08)
        values["Продукты"] = roundK(avail * 0.30)
        values["Транспорт"] = roundK(avail * 0.10)
        values["Связь и интернет"] = roundK(avail * 0.04)
        values["Ребёнок"] = roundK(avail * 0.18)
    }

    BackHandler(enabled = step > 0) { step -= 1 }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding()
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Прогресс-бар
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Шаг ${step + 1} из ${LAST_STEP + 1}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                LinearProgressIndicator(
                    progress = { (step + 1f) / (LAST_STEP + 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp)
                )
            }

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (step) {
                    0 -> {
                        Text(
                            "💼 Зарплата и доход",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Укажите постоянную зарплату без премий — от неё будем считать план на месяц. Всё можно изменить позже в разделе «Ещё».",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = Sheet.glass(),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                TextField2(name, { name = it }, "Ваше имя")
                                MoneyField(income, { income = it }, "Официальная зарплата без премий ($currency)")
                                QuickChips(listOf(50_000L, 100_000L, 150_000L, 200_000L)) { d -> income = addDelta(income, d) }
                                MoneyField(allowance, { allowance = it }, "Пособие в месяц, если есть ($currency)")
                            }
                        }
                    }

                    1 -> {
                        Text(
                            "🏦 Вклады и накопительные",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Добавьте накопительные счета или вклады. Если пока нет — просто нажмите «Дальше».",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = Sheet.glass(),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                TextField2(depName, { depName = it }, "Название (например, Накопительный)")
                                MoneyField(depAmount, { depAmount = it }, "Сумма ($currency)")
                                QuickChips(listOf(10_000L, 50_000L, 100_000L, 250_000L)) { d -> depAmount = addDelta(depAmount, d) }
                                MoneyField(depRate, { depRate = it }, "Ставка % годовых (например, 18)")
                                OutlinedButton(
                                    onClick = {
                                        val cents = Fmt.parseCents(depAmount) ?: 0L
                                        val rate = depRate.replace(',', '.').toDoubleOrNull() ?: 0.0
                                        if (cents > 0L) {
                                            deposits.add(
                                                OnboardingDeposit(
                                                    name = depName.trim().ifBlank { "Счёт ${deposits.size + 1}" },
                                                    principalCents = cents,
                                                    ratePercent = rate
                                                )
                                            )
                                            depName = ""
                                            depAmount = ""
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("+ Добавить счёт", style = MaterialTheme.typography.titleSmall)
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
                                                Text(d.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    "${Fmt.money(d.principalCents, currency, false)} · ${d.ratePercent}%",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            TextButton(onClick = { deposits.removeAt(idx) }) { Text("Убрать") }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        Text(
                            "🎯 План на месяц",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Укажите общую сумму, которую готовы потратить за месяц — приложение само посчитает лимит на день и неделю.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (isMonthEnd) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(checked = forNextMonth, onCheckedChange = { forNextMonth = it })
                                    Column {
                                        Text(
                                            "📅 Конец месяца (${todayDate.dayOfMonth}-е число)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "Настроить сразу на ${Fmt.monthTitle(YearMonth.now().plusMonths(1))}",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = Sheet.glass(),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(1.4.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                MoneyField(totalBudgetText, { totalBudgetText = it }, "Общий план трат на месяц ($currency)")
                                QuickChips(listOf(20_000L, 50_000L, 80_000L, 100_000L)) { d ->
                                    totalBudgetText = addDelta(totalBudgetText, d)
                                }
                            }
                        }

                        if (effectiveBudget > 0L) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Sheet.tone(if (free >= 0) Tone.INCOME else Tone.EXPENSE),
                                border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "Можно тратить: ${Fmt.money(effectiveBudget, currency, false)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "В день: ~${Fmt.money(previewDaily, currency, false)} · В неделю: ~${Fmt.money(previewWeekly, currency, false)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (totalIncomeCents > 0L) {
                                        Text(
                                            if (free >= 0) "В накопления: ${Fmt.money(free, currency, false)}"
                                            else "План выше дохода на: ${Fmt.money(-free, currency, false)}",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (free >= 0) AppColors.income() else AppColors.expense()
                                        )
                                    }
                                    if (categoriesSum > 0L) {
                                        val freeForLife = effectiveBudget - categoriesSum
                                        Text(
                                            "На обязательные: ${Fmt.money(categoriesSum, currency, false)} · Свободно: ${Fmt.money(freeForLife, currency, false)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = repeatPlanNextMonth, onCheckedChange = { repeatPlanNextMonth = it })
                            Text(
                                "Переносить план на следующий месяц",
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }

                        Text(
                            "Обязательные платежи (необязательно — можно заполнить позже):",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = Sheet.glass(),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                coreGoals.forEach { cat ->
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
            }

            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step -= 1 },
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) {
                        Text("Назад", style = MaterialTheme.typography.titleMedium)
                    }
                }
                Button(
                    onClick = {
                        if (step < LAST_STEP) {
                            step += 1
                        } else {
                            val plan = coreGoals.mapNotNull { n ->
                                val c = Fmt.parseCents(values[n].orEmpty()) ?: 0L
                                if (c > 0L) n to c else null
                            }.toMap()
                            vm.completeOnboarding(
                                OnboardingData(
                                    name = name,
                                    partner = "",
                                    currency = currency,
                                    cardCents = 0L,
                                    cashCents = 0L,
                                    incomeCents = incomeCents,
                                    recordIncome = false,
                                    plan = plan,
                                    billsAlreadyPaid = false,
                                    savingsPercent = 10,
                                    initialDeposits = deposits.toList(),
                                    forNextMonth = forNextMonth,
                                    monthlyBudgetCents = effectiveBudget
                                )
                            )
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
                        }
                    },
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Text(
                        if (step < LAST_STEP) "Дальше →" else "Готово! 🚀",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickChips(deltas: List<Long>, onAdd: (Long) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
