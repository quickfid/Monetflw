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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.logic.Fmt


@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppearancePage(vm: BudgetViewModel) {
    val settings by vm.settings.collectAsState()
    val currencies = remember { listOf("₽", "$", "€", "₸", "₴", "Br") }
    val styles = remember { listOf("modern" to "Карточка бюджета", "classic" to "С графиком по дням") }
    data class ThemeOption(
        val key: String,
        val title: String,
        val subtitle: String,
        val bgSwatch: Color,
        val primarySwatch: Color,
        val accentSwatch: Color
    )
    val themes = remember {
        listOf(
            ThemeOption(
                key = "scandi",
                title = "Титановый графит",
                subtitle = "Светлый фарфор, глубокий графит и небесный акцент",
                bgSwatch = Color(0xFFF4F5F7),
                primarySwatch = Color(0xFF1C2029),
                accentSwatch = Color(0xFF75B3FF)
            ),
            ThemeOption(
                key = "sapphire",
                title = "Фарфор и сапфир",
                subtitle = "Прохладный фарфор и банковский сапфировый",
                bgSwatch = Color(0xFFF2F4F8),
                primarySwatch = Color(0xFF2457D6),
                accentSwatch = Color(0xFF7CC4FF)
            ),
            ThemeOption(
                key = "minimal",
                title = "Тёплый минимализм",
                subtitle = "Молочный фон, тёплый графит и золотистый янтарь",
                bgSwatch = Color(0xFFF7F5F2),
                primarySwatch = Color(0xFF2B2724),
                accentSwatch = Color(0xFFEBB76C)
            )
        )
    }
    val activeThemeKey = resolveThemeKey(settings.accentTheme)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Section("Цветовая тема") {
            Text(
                "Светлая и тёмная версии каждой темы переключаются автоматически вслед за системой.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                themes.forEach { t ->
                    val selected = activeThemeKey == t.key
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) t.primarySwatch.copy(alpha = 0.08f) else Sheet.inset(),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = if (selected) BorderStroke(1.6.dp, t.primarySwatch) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { vm.setAccentTheme(t.key) }
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Мини-палитра темы: фон + акцент + доход
                            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                                Surface(
                                    shape = CircleShape,
                                    color = t.bgSwatch,
                                    border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.10f)),
                                    modifier = Modifier.size(22.dp)
                                ) {}
                                Surface(
                                    shape = CircleShape,
                                    color = t.primarySwatch,
                                    border = BorderStroke(1.5.dp, Color.White),
                                    modifier = Modifier.size(22.dp)
                                ) {}
                                Surface(
                                    shape = CircleShape,
                                    color = t.accentSwatch,
                                    border = BorderStroke(1.5.dp, Color.White),
                                    modifier = Modifier.size(22.dp)
                                ) {}
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    t.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    t.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Surface(
                                    shape = CircleShape,
                                    color = t.primarySwatch,
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("✓", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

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
                        shape = RoundedCornerShape(50),
                        color = if (selected) MaterialTheme.colorScheme.primary else Sheet.inset(),
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable { vm.setCurrency(cur) }
                    ) {
                        Text(
                            cur,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        Section("Макет главной") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                styles.forEach { (key, label) ->
                    val selected = settings.uiStyle == key
                    Surface(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(50)).clickable { vm.setUiStyle(key) },
                        shape = RoundedCornerShape(50),
                        color = if (selected) MaterialTheme.colorScheme.primary else Sheet.inset(),
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    ) {
                        Text(
                            label,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 10.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    vm.setWallpaperBackground(false)
                    vm.setGlassOpacity(1f)
                    vm.setBlurRadius(0)
                    vm.setAccentTheme("scandi")
                    vm.setUiStyle("modern")
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Сбросить оформление по умолчанию") }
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

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
    val kpi = ru.familybudget.app.logic.Plans.calculateKpiBonus(turnoverCents, companyPlanDone, wasOnVacation)
    val personalCoeff = kpi.personalCoeff
    val companyCoeff = kpi.companyCoeff
    val calcBonusCents = kpi.bonusCents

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
            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 96.dp),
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
