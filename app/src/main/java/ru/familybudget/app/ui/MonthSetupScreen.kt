package ru.familybudget.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.MonthSetupData
import ru.familybudget.app.data.OpType
import ru.familybudget.app.logic.Fmt
import ru.familybudget.app.logic.Plans
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.roundToLong

/** Компактный баннер напоминания настроить новый месяц (28–31 или 1–5 числа). */
@Composable
fun MonthSetupBanner(
    targetYm: YearMonth,
    onStart: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Sheet.glass(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.12f),
                    modifier = Modifier.size(36.dp)
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = AppIcons.Calendar,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        "Настроить ${Fmt.monthTitle(targetYm)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Доход, премия и план по тратам на месяц",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = "Отложить",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onStart,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Заполнить", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Sheet.border()),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                ) {
                    Text("Позже")
                }
            }
        }
    }
}

/** Пошаговый мастер настройки месяца (в конце или в начале месяца): Доход → Премия → План трат. */
@Composable
fun MonthSetupScreen(vm: BudgetViewModel, initialYm: YearMonth) {
    val settings by vm.settings.collectAsState()
    val categories by vm.categories.collectAsState()
    val plans by vm.plans.collectAsState()
    val mandatoryAll by vm.mandatory.collectAsState()
    val ops by vm.operations.collectAsState()
    val today by vm.today.collectAsState()
    val cur = settings.currency

    val curYm = remember(today) { YearMonth.from(today) }
    val nextYm = remember(curYm) { curYm.plusMonths(1) }
    var targetYm by remember(initialYm) { mutableStateOf(initialYm) }
    var step by remember { mutableIntStateOf(0) }

    // Шаг 1: Доход
    var incomeText by remember(settings.monthlyIncome) {
        mutableStateOf(if (settings.monthlyIncome > 0L) Fmt.plain(settings.monthlyIncome) else "")
    }
    var allowanceText by remember(settings.fixedAllowance) {
        mutableStateOf(if (settings.fixedAllowance > 0L) Fmt.plain(settings.fixedAllowance) else "")
    }

    // Шаг 2: Премия
    var bonusText by remember(settings.expectedBonus) {
        mutableStateOf(if (settings.expectedBonus > 0L) Fmt.plain(settings.expectedBonus) else "")
    }
    var useBonusCalc by remember(settings.bonusBase, settings.bonusPercent) {
        mutableStateOf(settings.bonusBase > 0L && settings.bonusPercent > 0f && settings.expectedBonus <= 0L)
    }
    var bonusBaseText by remember(settings.bonusBase) {
        mutableStateOf(if (settings.bonusBase > 0L) Fmt.plain(settings.bonusBase) else "")
    }
    var bonusPercentText by remember(settings.bonusPercent) {
        mutableStateOf(
            if (settings.bonusPercent > 0f) {
                val p = settings.bonusPercent
                if (p % 1f == 0f) p.toInt().toString() else p.toString()
            } else ""
        )
    }
    var bonusNdfl by remember(settings.bonusDeductNdfl) { mutableStateOf(settings.bonusDeductNdfl) }
    var recordBonusNow by remember(targetYm, curYm) { mutableStateOf(false) }

    // Активные обязательные платежи и сплиты на выбранный месяц
    val activeMandatory = remember(mandatoryAll, settings.mandatoryEndMonths, targetYm) {
        mandatoryAll.filter { settings.isMandatoryActive(it.name, targetYm) && it.amountCents > 0L }
    }
    val mandatoryTotal = remember(activeMandatory) { activeMandatory.sumOf { it.amountCents } }

    // Гибкие категории (исключаем те, что полностью покрыты обязательными)
    val allExpenseNames = remember(categories) { Plans.orderedExpenseCategories(categories) }
    val flexNames = remember(allExpenseNames, activeMandatory) {
        allExpenseNames.filter { name -> Plans.mandatorySumForCategory(name, activeMandatory) <= 0L }
    }
    val suggestion = remember(plans, categories, targetYm) { Plans.suggest(plans, categories, targetYm) }
    val planValues = remember(targetYm) { mutableStateMapOf<String, String>() }

    LaunchedEffect(targetYm, flexNames, suggestion) {
        flexNames.forEach { n ->
            if (planValues[n].isNullOrBlank()) {
                val v = suggestion[n] ?: 0L
                if (v > 0L) planValues[n] = Fmt.plain(v)
            }
        }
    }

    // Итоги прошлого месяца для контекста на шаге 1
    val prevYm = remember(targetYm) { targetYm.minusMonths(1) }
    val prevOps = remember(ops, prevYm) {
        ops.filter { YearMonth.from(LocalDate.ofEpochDay(it.date)) == prevYm }
    }
    val prevInc = remember(prevOps) { prevOps.filter { it.type == OpType.INCOME }.sumOf { it.amountCents } }
    val prevExp = remember(prevOps) { prevOps.filter { it.type == OpType.EXPENSE }.sumOf { it.amountCents } }
    val prevSaved = prevInc - prevExp

    val incomeCents = Fmt.parseCents(incomeText) ?: 0L
    val allowanceCents = Fmt.parseCents(allowanceText) ?: 0L
    val bonusBaseCents = Fmt.parseCents(bonusBaseText) ?: 0L
    val bonusPctVal = bonusPercentText.replace(',', '.').toFloatOrNull()?.coerceAtLeast(0f) ?: 0f
    val calcBonusCents = if (bonusBaseCents > 0L && bonusPctVal > 0f) {
        val gross = bonusBaseCents.toDouble() * bonusPctVal.toDouble() / 100.0
        (if (bonusNdfl) gross * 0.87 else gross).roundToLong()
    } else 0L
    val bonusCents = if (useBonusCalc && calcBonusCents > 0L) calcBonusCents else (Fmt.parseCents(bonusText) ?: 0L)

    val flexPlanTotal = flexNames.sumOf { Fmt.parseCents(planValues[it].orEmpty()) ?: 0L }
    val combinedPlanTotal = mandatoryTotal + flexPlanTotal
    val totalPlannedIncome = incomeCents + allowanceCents + bonusCents
    val reserve = totalPlannedIncome - combinedPlanTotal

    val incomeColor = AppColors.income()
    val expenseColor = AppColors.expense()
    val warnColor = AppColors.warning()

    BackHandler {
        if (step > 0) step -= 1 else vm.closeMonthSetup()
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
        ) {
            // Шапка
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(onClick = { vm.closeMonthSetup() }) {
                    Icon(AppIcons.Close, contentDescription = "Закрыть")
                }
                Icon(AppIcons.Calendar, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Настройка месяца",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        Fmt.monthTitle(targetYm),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Переключатель целевого месяца (Текущий / Следующий)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val monthOptions = remember(curYm, nextYm, initialYm) {
                    buildList {
                        add(curYm)
                        add(nextYm)
                        if (initialYm != curYm && initialYm != nextYm) add(0, initialYm)
                    }
                }
                monthOptions.forEach { optionYm ->
                    val selected = targetYm == optionYm
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { targetYm = optionYm },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.onSurface else Sheet.glass(),
                        contentColor = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.onSurface else Sheet.border())
                    ) {
                        Text(
                            Fmt.monthTitle(optionYm),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }

            // Индикатор шагов
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("1. Доход", "2. Премия", "3. План трат").forEachIndexed { idx, label ->
                    val active = step == idx
                    val done = idx < step
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { step = idx },
                        shape = RoundedCornerShape(9.dp),
                        color = when {
                            active -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            done -> incomeColor.copy(alpha = 0.10f)
                            else -> Sheet.glass()
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                active -> MaterialTheme.colorScheme.primary
                                done -> incomeColor.copy(alpha = 0.45f)
                                else -> Sheet.border()
                            }
                        )
                    ) {
                        Text(
                            label,
                            modifier = Modifier.padding(vertical = 7.dp, horizontal = 6.dp),
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                active -> MaterialTheme.colorScheme.primary
                                done -> incomeColor
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }

            // Контент шага
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (step) {
                    0 -> {
                        if (prevInc > 0L || prevExp > 0L) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Sheet.glass(),
                                border = BorderStroke(1.dp, Sheet.border()),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(AppIcons.Trophy, contentDescription = null, tint = AppColors.savings(), modifier = Modifier.size(16.dp))
                                        Text(
                                            "Итоги ${Fmt.monthTitle(prevYm)}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        "Доход: ${Fmt.money(prevInc, cur, false)} · Расход: ${Fmt.money(prevExp, cur, false)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        if (prevSaved >= 0L) "В плюсе: +${Fmt.money(prevSaved, cur, false)}"
                                        else "Минус: −${Fmt.money(-prevSaved, cur, false)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (prevSaved >= 0L) incomeColor else expenseColor
                                    )
                                }
                            }
                        }

                        Text(
                            "Ожидаемый доход на ${Fmt.monthTitle(targetYm)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        MoneyField(
                            value = incomeText,
                            onChange = { incomeText = it },
                            label = "Основной доход / зарплата, $cur"
                        )
                        MoneyField(
                            value = allowanceText,
                            onChange = { allowanceText = it },
                            label = "Пособие или фикс. доплата (необязательно), $cur"
                        )
                        if (incomeCents + allowanceCents > 0L) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = incomeColor.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, incomeColor.copy(alpha = 0.30f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Регулярный доход", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        Fmt.money(incomeCents + allowanceCents, cur, false),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = incomeColor
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        Text(
                            "Премия за месяц",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Если в этом месяце премии нет — просто оставьте поле пустым и перейдите к плану трат.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(false to "Суммой", true to "По % от базы").forEach { (calcMode, label) ->
                                val selected = useBonusCalc == calcMode
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { useBonusCalc = calcMode },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Sheet.glass(),
                                    border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else Sheet.border())
                                ) {
                                    Text(
                                        label,
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        }

                        if (!useBonusCalc) {
                            MoneyField(
                                value = bonusText,
                                onChange = { bonusText = it },
                                label = "Сумма премии (на руки), $cur"
                            )
                        } else {
                            MoneyField(
                                value = bonusBaseText,
                                onChange = { bonusBaseText = it },
                                label = "База для расчёта премии, $cur"
                            )
                            OutlinedTextField(
                                value = bonusPercentText,
                                onValueChange = { bonusPercentText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                label = { Text("Процент премии, %") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { bonusNdfl = !bonusNdfl },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = bonusNdfl, onCheckedChange = { bonusNdfl = it })
                                Text("Вычесть НДФЛ 13%", style = MaterialTheme.typography.bodyMedium)
                            }
                            if (calcBonusCents > 0L) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = incomeColor.copy(alpha = 0.08f),
                                    border = BorderStroke(1.dp, incomeColor.copy(alpha = 0.30f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Премия на руки", style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            Fmt.money(calcBonusCents, cur, false),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = incomeColor
                                        )
                                    }
                                }
                            }
                        }

                        if (bonusCents > 0L) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Sheet.glass(),
                                border = BorderStroke(1.dp, Sheet.border()),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { recordBonusNow = !recordBonusNow }
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(checked = recordBonusNow, onCheckedChange = { recordBonusNow = it })
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "Сразу записать премию в доход",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            if (recordBonusNow) "Добавится операция дохода в категорию «Премия»"
                                            else "Сохранится как ожидаемая премия — можно зафиксировать позже",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        if (activeMandatory.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Sheet.glass(),
                                border = BorderStroke(1.dp, Sheet.border()),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(AppIcons.Mandatory, contentDescription = null, tint = warnColor, modifier = Modifier.size(16.dp))
                                            Text(
                                                "Обязательные и сплиты (${activeMandatory.size})",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            Fmt.money(mandatoryTotal, cur, false),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        activeMandatory.take(4).joinToString(" · ") { it.name } +
                                            if (activeMandatory.size > 4) " и ещё ${activeMandatory.size - 4}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Лимиты на жизнь",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (suggestion.isNotEmpty()) {
                                TextButton(
                                    onClick = {
                                        flexNames.forEach { n ->
                                            val v = suggestion[n] ?: 0L
                                            planValues[n] = if (v > 0L) Fmt.plain(v) else ""
                                        }
                                    }
                                ) {
                                    Text("Из прошлого месяца", fontSize = 12.sp)
                                }
                            }
                        }

                        PlanFields(flexNames, planValues, cur, settings.categoryIcons)

                        // Итог
                        Banner(
                            "Итог на ${Fmt.monthTitle(targetYm)}",
                            if (totalPlannedIncome > 0L && reserve < 0L) Tone.EXPENSE else Tone.INCOME
                        ) {
                            if (totalPlannedIncome > 0L) {
                                KeyValueRow("Доход (с премией)", Fmt.money(totalPlannedIncome, cur, false))
                            }
                            if (mandatoryTotal > 0L) {
                                KeyValueRow("Обязательные и сплиты", Fmt.money(mandatoryTotal, cur, false))
                            }
                            KeyValueRow("Лимиты на жизнь", Fmt.money(flexPlanTotal, cur, false))
                            KeyValueRow("Всего план", Fmt.money(combinedPlanTotal, cur, false))
                            if (totalPlannedIncome > 0L) {
                                KeyValueRow(
                                    if (reserve >= 0L) "В резерв по плану" else "Дефицит плана",
                                    (if (reserve >= 0L) "+" else "−") + Fmt.money(abs(reserve), cur, false)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            // Нижняя панель кнопок
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, Sheet.border()),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (step > 0) {
                        OutlinedButton(
                            onClick = { step -= 1 },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, Sheet.border()),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                        ) {
                            Text("Назад")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { vm.dismissMonthSetup(targetYm) },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, Sheet.border()),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                        ) {
                            Text("Позже")
                        }
                    }

                    if (step < 2) {
                        Button(
                            onClick = { step += 1 },
                            modifier = Modifier.weight(1.4f)
                        ) {
                            Text("Далее", fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Button(
                            onClick = {
                                val map = LinkedHashMap<String, Long>()
                                flexNames.forEach { n ->
                                    val c = Fmt.parseCents(planValues[n].orEmpty()) ?: 0L
                                    if (c > 0L) map[n] = c
                                }
                                vm.completeMonthSetup(
                                    MonthSetupData(
                                        ym = targetYm,
                                        monthlyIncomeCents = incomeCents,
                                        fixedAllowanceCents = allowanceCents,
                                        bonusCents = bonusCents,
                                        recordBonusNow = recordBonusNow,
                                        bonusBaseCents = bonusBaseCents,
                                        bonusPercent = bonusPctVal,
                                        bonusDeductNdfl = bonusNdfl,
                                        planItems = map,
                                        switchToMonth = true
                                    )
                                )
                            },
                            modifier = Modifier.weight(1.4f)
                        ) {
                            Text("Сохранить месяц", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
