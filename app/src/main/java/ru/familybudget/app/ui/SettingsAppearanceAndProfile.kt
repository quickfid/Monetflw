package ru.familybudget.app.ui

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.logic.Fmt


@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppearancePage(vm: BudgetViewModel) {
    val settings by vm.settings.collectAsState()
    val currencies = remember { listOf("₽", "$", "€", "₸", "₴", "Br") }
    val styles = remember { listOf("modern" to "Thermal Atelier", "classic" to "С графиком по дням") }
    val accents = remember {
        listOf(
            Triple("vermilion", "Вермильон", Color(0xFFE63B2E)),
            Triple("emerald", "Изумруд", Color(0xFF1E7A4D)),
            Triple("cobalt", "Кобальт", Color(0xFF1D56B8)),
            Triple("terracotta", "Терракота", Color(0xFFB85324)),
            Triple("graphite", "Графит", Color(0xFF1E1E1C))
        )
    }
    val activeAccentKey = when (settings.accentTheme) {
        "emerald" -> "emerald"
        "cobalt", "ocean" -> "cobalt"
        "terracotta", "amber" -> "terracotta"
        "graphite", "calm_glass" -> "graphite"
        else -> "vermilion"
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Section("Валюта") {
            Text(
                "Символ валюты отображается рядом со всеми суммами без пересчёта курса.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                currencies.forEach { cur ->
                    val selected = settings.currency == cur
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.onSurface else Sheet.glass(),
                        contentColor = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.onSurface else Sheet.border()),
                        modifier = Modifier.clickable { vm.setCurrency(cur) }
                    ) {
                        Text(
                            if (selected) "$cur ✓" else cur,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        Section("Макет главной") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                styles.forEach { (key, label) ->
                    val selected = settings.uiStyle == key
                    Surface(
                        modifier = Modifier.weight(1f).clickable { vm.setUiStyle(key) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.onSurface else Sheet.glass(),
                        contentColor = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.onSurface else Sheet.border())
                    ) {
                        Text(
                            if (selected) "✓ $label" else label,
                            modifier = Modifier.padding(vertical = 11.dp, horizontal = 10.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        Section("Печатный акцент") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                accents.forEach { (key, label, swatch) ->
                    val selected = activeAccentKey == key
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) swatch.copy(alpha = 0.14f) else Sheet.glass(),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(if (selected) 1.6.dp else 1.dp, if (selected) swatch else Sheet.border()),
                        modifier = Modifier.clickable { vm.setAccentTheme(key) }
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = swatch,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.85f)),
                                modifier = Modifier.size(17.dp)
                            ) {
                                if (selected) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("✓", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
            }
        }

        Section("Фон и обои") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Обои телефона как фон", style = MaterialTheme.typography.bodyLarge)
                    Text("В обычном режиме используется матовая бумага Thermal Atelier", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = settings.wallpaperBackground, onCheckedChange = { vm.setWallpaperBackground(it) })
            }
            if (settings.wallpaperBackground) {
                Text("Плотность карточек поверх обоев: ${(settings.glassOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = settings.glassOpacity,
                    onValueChange = { vm.setGlassOpacity(it) },
                    valueRange = 0.25f..0.85f
                )
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    Text("Размытие обоев: ${settings.blurRadius} px", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = settings.blurRadius.toFloat(),
                        onValueChange = { vm.setBlurRadius(it.toInt()) },
                        valueRange = 0f..120f
                    )
                }
            }
            OutlinedButton(
                onClick = {
                    vm.setWallpaperBackground(false)
                    vm.setGlassOpacity(0.45f)
                    vm.setBlurRadius(48)
                    vm.setAccentTheme("vermilion")
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Сбросить оформление к Thermal Atelier") }
        }
    }
}


// ---------------------------------------------------------------- профиль
@Composable
internal fun ProfilePage(vm: BudgetViewModel) {
    val settings by vm.settings.collectAsState()
    val cur = settings.currency
    var name by remember(settings.userName) { mutableStateOf(settings.userName) }
    var income by remember(settings.monthlyIncome) {
        mutableStateOf(if (settings.monthlyIncome > 0) Fmt.plain(settings.monthlyIncome) else "")
    }
    var budget by remember(settings.monthlyBudget) {
        mutableStateOf(if (settings.monthlyBudget > 0) Fmt.plain(settings.monthlyBudget) else "")
    }
    var savingsPct by remember(settings.savingsPercent) { mutableStateOf(settings.savingsPercent) }
    val incomeCents = Fmt.parseCents(income) ?: 0L
    val budgetCents = Fmt.parseCents(budget) ?: 0L

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextField2(name, { name = it }, "Ваше имя")
        MoneyField(income, { income = it }, "Доход в месяц, $cur")
        ChipPicker(
            label = "Откладывать на подушку" +
                if (incomeCents > 0) " (${Fmt.money(incomeCents * savingsPct / 100L, cur, false)}/мес)" else "",
            value = "$savingsPct%",
            options = listOf("5%", "10%", "15%", "20%"),
            onSelect = {
                savingsPct = it.removeSuffix("%").toIntOrNull() ?: 10
                vm.setSavingsPercent(savingsPct)
            }
        )
        MoneyField(budget, { budget = it }, "План трат на месяц, $cur")
        if (incomeCents > 0 && budgetCents > 0) {
            val saving = incomeCents - budgetCents
            HelpText(
                if (saving >= 0) "Откладывать каждый месяц: " + Fmt.money(saving, cur, false) + " (" + Fmt.percent(saving.toFloat() / incomeCents) + " дохода)"
                else "План трат больше дохода на " + Fmt.money(-saving, cur, false) + ". Так деньги будут заканчиваться."
            )
        }
        HelpText("Бюджет и доход нужны для прогнозов и подсказок на главном экране.")
        Button(
            onClick = { vm.saveProfile(name, incomeCents, budgetCents) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Сохранить") }

        var sal1 by remember(settings.salary1Days) { mutableStateOf(settings.salary1Days) }
        var sal2 by remember(settings.salary2Days) { mutableStateOf(settings.salary2Days) }
        var benef by remember(settings.benefitsDay) { mutableStateOf(settings.benefitsDay) }
        var bonus by remember(settings.bonusDay) { mutableStateOf(settings.bonusDay) }
        Section("Даты поступлений", icon = AppIcons.Calendar) {
            Text(
                "Укажите числа месяца (через запятую, если аванс и зарплата, например: 10, 25)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextField2(sal1, { sal1 = it }, "Зарплата 1-го участника (напр. 10, 25)")
            TextField2(sal2, { sal2 = it }, "Зарплата 2-го участника (напр. 5, 20)")
            TextField2(benef, { benef = it }, "Пособия (число месяца, напр. 3)")
            TextField2(bonus, { bonus = it }, "Ежемесячные премии (число, напр. 15)")
            OutlinedButton(
                onClick = { vm.setIncomeDates(sal1, sal2, benef, bonus) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Сохранить даты поступлений") }
        }
        if (vm.message.isNotEmpty()) Text(vm.message, color = MaterialTheme.colorScheme.primary)
    }
}


@Composable
internal fun BonusCalculatorPage(vm: BudgetViewModel) {
    val settings by vm.settings.collectAsState()
    val cur = settings.currency

    var salaryText by remember(settings.monthlyIncome) {
        mutableStateOf(if (settings.monthlyIncome > 0L) (settings.monthlyIncome / 100L).toString() else "")
    }
    var allowanceText by remember(settings.fixedAllowance) {
        mutableStateOf(if (settings.fixedAllowance > 0L) (settings.fixedAllowance / 100L).toString() else "")
    }
    var expectedText by remember(settings.expectedBonus) {
        mutableStateOf(if (settings.expectedBonus > 0L) (settings.expectedBonus / 100L).toString() else "")
    }
    var turnoverText by remember(settings.bonusBase) {
        mutableStateOf(if (settings.bonusBase > 0L) (settings.bonusBase / 100L).toString() else "")
    }
    var wasOnVacation by remember { mutableStateOf(false) }
    var companyPlanDone by remember(settings.bonusDeductNdfl) { mutableStateOf(settings.bonusDeductNdfl) }

    val turnoverCents = Fmt.parseCents(turnoverText) ?: 0L
    val turnoverRub = turnoverCents.toDouble() / 100.0

    val rawPersonalCoeff = when {
        turnoverRub < 2_000_000.0 -> 0.5
        turnoverRub < 3_000_000.0 -> 0.8
        turnoverRub < 5_000_000.0 -> 1.0
        turnoverRub < 6_000_000.0 -> 1.3
        turnoverRub < 7_000_000.0 -> 1.4
        turnoverRub < 8_000_000.0 -> 1.5
        turnoverRub < 9_000_000.0 -> 1.6
        turnoverRub < 10_000_000.0 -> 1.7
        else -> 2.0
    }
    val personalCoeff = if (wasOnVacation && rawPersonalCoeff < 1.0) 1.0 else rawPersonalCoeff
    val companyCoeff = if (companyPlanDone) 1.1 else 1.0
    val calcBonusCents = if (turnoverCents > 0L) {
        (turnoverCents.toDouble() * 0.005 * personalCoeff * companyCoeff).toLong()
    } else {
        0L
    }

    fun saveAll(overrideExpected: Long? = null) {
        val sal = Fmt.parseCents(salaryText) ?: 0L
        val allw = Fmt.parseCents(allowanceText) ?: 0L
        val exp = overrideExpected ?: (Fmt.parseCents(expectedText) ?: 0L)
        vm.saveSalaryAndBonus(sal, allw, exp, turnoverCents, personalCoeff.toFloat(), companyPlanDone)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Section("Фиксированный доход") {
            Text(
                "Укажите постоянную зарплату (без премии) и пособие — они автоматически учитываются в строке «Пришло» на главном экране.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            MoneyField(salaryText, { salaryText = it }, "Зарплата (фикс, без премии), $cur")
            MoneyField(allowanceText, { allowanceText = it }, "Пособие (ежемесячно), $cur")
            Button(
                onClick = { saveAll() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Сохранить зарплату и пособие")
            }
        }

        Section("Калькулятор премии (KPI)", icon = AppIcons.Gift) {
            Text(
                "Личный оборот × 0,5% × коэфф. личн. продаж × коэфф. плана компании.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            MoneyField(turnoverText, { turnoverText = it }, "Личный оборот за месяц, $cur")
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("План компании выполнен", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (companyPlanDone) "Коэффициент 1,1" else "Коэффициент 1,0",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = companyPlanDone, onCheckedChange = { companyPlanDone = it })
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Был в отпуске", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Коэффициенты 0,5 и 0,8 не действуют (мин. 1,0)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = wasOnVacation, onCheckedChange = { wasOnVacation = it })
            }

            if (calcBonusCents > 0L) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Коэфф. продаж: $personalCoeff · План компании: $companyCoeff",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            Fmt.money(calcBonusCents, cur, false),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Button(
                    onClick = {
                        expectedText = (calcBonusCents / 100L).toString()
                        saveAll(overrideExpected = calcBonusCents)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(AppIcons.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Сохранить в ожидаемую премию")
                    }
                }
            }
        }

        Section("Ожидаемая премия (15-е число)") {
            MoneyField(expectedText, { expectedText = it }, "Ожидаемая премия вручную, $cur")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { saveAll() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Сохранить")
                }
                Button(
                    onClick = {
                        val cents = Fmt.parseCents(expectedText) ?: settings.expectedBonus
                        if (cents > 0L) {
                            vm.confirmExpectedBonus(cents)
                            expectedText = ""
                        }
                    },
                    enabled = (Fmt.parseCents(expectedText) ?: settings.expectedBonus) > 0L,
                    modifier = Modifier.weight(1.2f)
                ) {
                    Text("✓ В доход (15-е)")
                }
            }
            if (vm.message.isNotEmpty()) {
                Text(vm.message, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
