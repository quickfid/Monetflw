package ru.familybudget.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.core.content.ContextCompat
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.data.Account
import ru.familybudget.app.data.AppUpdater
import ru.familybudget.app.data.Category
import ru.familybudget.app.data.Mandatory
import ru.familybudget.app.logic.Fmt
import java.time.LocalDate

private enum class Page { MENU, PROFILE, BONUS_CALC, CATEGORIES, MANDATORY, ACCOUNTS, PEOPLE, NOTIFICATIONS, APPEARANCE, SYNC, REPORTS }

private data class Quad(val title: String, val sub: String, val iconKey: String, val page: Page)

@Composable
fun SettingsScreen(vm: BudgetViewModel, padding: PaddingValues) {
    var page by rememberSaveable { mutableStateOf(Page.MENU) }
    BackHandler(enabled = page != Page.MENU) { page = Page.MENU }

    Column(Modifier.fillMaxSize().padding(padding)) {
        if (page != Page.MENU) {
            Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { page = Page.MENU }) {
                    Icon(AppIcons.Back, contentDescription = "Назад")
                }
                Text(
                    when (page) {
                        Page.PROFILE -> "Профиль и бюджет"
                        Page.BONUS_CALC -> "Зарплата и премия"
                        Page.CATEGORIES -> "Категории и лимиты"
                        Page.MANDATORY -> "Обязательные платежи"
                        Page.ACCOUNTS -> "Счета"
                        Page.PEOPLE -> "Люди"
                        Page.NOTIFICATIONS -> "Уведомления"
                        Page.APPEARANCE -> "Внешний вид"
                        Page.REPORTS -> "Отчёты"
                        else -> "Google Таблица"
                    },
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }
        when (page) {
            Page.MENU -> MenuPage(vm) { page = it }
            Page.PROFILE -> ProfilePage(vm)
            Page.BONUS_CALC -> BonusCalculatorPage(vm)
            Page.CATEGORIES -> CategoriesPage(vm)
            Page.MANDATORY -> MandatoryPage(vm)
            Page.ACCOUNTS -> AccountsPage(vm)
            Page.PEOPLE -> PeoplePage(vm)
            Page.NOTIFICATIONS -> NotificationsPage(vm)
            Page.APPEARANCE -> AppearancePage(vm)
            Page.SYNC -> SyncPage(vm)
            Page.REPORTS -> ReportsHost(vm, PaddingValues(0.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MenuPage(vm: BudgetViewModel, open: (Page) -> Unit) {
    val settings by vm.settings.collectAsState()
    val unsynced by vm.unsyncedCount.collectAsState()
    val accounts by vm.accounts.collectAsState()
    val categories by vm.categories.collectAsState()
    val mandatory by vm.mandatory.collectAsState()

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) vm.exportCsv(uri)
    }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportBackup(uri)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importBackup(uri)
    }

    var confirmRestore by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var resetWord by remember { mutableStateOf("") }

    if (confirmReset) {
        var clearCloud by remember { mutableStateOf(settings.apiUrl.isNotBlank() && settings.token.isNotBlank()) }
        AlertDialog(
            onDismissRequest = { confirmReset = false; resetWord = "" },
            title = { Text("Сбросить все данные?", color = MaterialTheme.colorScheme.error) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Все операции, счета, планы и вклады на этом телефоне будут удалены. Рекомендуем сначала сделать резервную копию.")
                    if (settings.apiUrl.isNotBlank() && settings.token.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Checkbox(checked = clearCloud, onCheckedChange = { clearCloud = it })
                            Text(
                                "Также очистить Google Таблицу и сбросить лимиты/траты ботов",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    OutlinedTextField(
                        value = resetWord,
                        onValueChange = { resetWord = it },
                        label = { Text("Введите УДАЛИТЬ для подтверждения") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = resetWord.trim().equals("УДАЛИТЬ", ignoreCase = true),
                    onClick = { confirmReset = false; resetWord = ""; vm.resetAllData(alsoClearCloud = clearCloud) }
                ) {
                    Text("Сбросить", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false; resetWord = "" }) { Text("Отмена") }
            }
        )
    }
    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            title = { Text("Восстановить из копии?") },
            text = { Text("Текущие данные в приложении будут полностью заменены данными из выбранного файла.") },
            confirmButton = {
                TextButton(onClick = { confirmRestore = false; restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }) {
                    Text("Выбрать файл")
                }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = false }) { Text("Отмена") } }
        )
    }

    val ctx = LocalContext.current
    val appVer = remember(ctx) { AppUpdater.currentVersion(ctx) }
    val profileSub = buildString {
        if (settings.userName.isNotBlank()) append(settings.userName) else append("Имя и даты")
        if (settings.monthlyIncome > 0L) append(" · ${Fmt.money(settings.monthlyIncome, settings.currency, false)}")
    }
    val syncSub = when {
        settings.apiUrl.isBlank() || settings.token.isBlank() -> "Не подключена"
        unsynced > 0 -> "Не отправлено: $unsynced"
        else -> "🟢 Синхронизировано"
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Ещё", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))

        if (vm.message.isNotEmpty()) {
            Text(vm.message, modifier = Modifier.padding(horizontal = 6.dp), color = MaterialTheme.colorScheme.primary)
        }

        // 1. Профиль и данные
        MenuGroup("ПРОФИЛЬ И ДАННЫЕ") {
            MenuItem("Профиль", profileSub, "family") { open(Page.PROFILE) }
            HorizontalDivider(color = Sheet.border().copy(alpha = 0.35f))
            val bonusSub = buildString {
                if (settings.monthlyIncome > 0L) append("ЗП ${Fmt.money(settings.monthlyIncome, settings.currency, false)}")
                if (settings.expectedBonus > 0L) {
                    if (isNotEmpty()) append(" · ")
                    append("Премия ${Fmt.money(settings.expectedBonus, settings.currency, false)}")
                }
                if (isEmpty()) append("Зарплата, пособие и расчёт премии")
            }
            MenuItem("Зарплата и премия", bonusSub, "savings") { open(Page.BONUS_CALC) }
            HorizontalDivider(color = Sheet.border().copy(alpha = 0.35f))
            MenuItem("Счета", "${accounts.size} шт.", "income") { open(Page.ACCOUNTS) }
            HorizontalDivider(color = Sheet.border().copy(alpha = 0.35f))
            MenuItem("Люди", settings.persons.joinToString(", ").ifBlank { "Добавить участников" }, "cafe") { open(Page.PEOPLE) }
            HorizontalDivider(color = Sheet.border().copy(alpha = 0.35f))
            MenuItem("Категории", "${categories.size} категорий", "shopping") { open(Page.CATEGORIES) }
            HorizontalDivider(color = Sheet.border().copy(alpha = 0.35f))
            MenuItem("Платежи", "${mandatory.size} в месяц", "utilities") { open(Page.MANDATORY) }
        }

        // 2. Аналитика и облако
        MenuGroup("АНАЛИТИКА И ОБЛАКО") {
            MenuItem("Отчёты", "Динамика доходов и расходов", "savings") { open(Page.REPORTS) }
            HorizontalDivider(color = Sheet.border().copy(alpha = 0.35f))
            MenuItem("Поделиться отчётом", "Отправить сводку за месяц в таблицу", "transfer") { vm.exportReport(vm.month) }
            HorizontalDivider(color = Sheet.border().copy(alpha = 0.35f))
            MenuItem("Google Таблица", syncSub, "education") { open(Page.SYNC) }
        }

        // 3. Настройки и оформление
        MenuGroup("НАСТРОЙКИ") {
            MenuItem("Уведомления", "Напоминания и авто-учёт банков", "phone") { open(Page.NOTIFICATIONS) }
            HorizontalDivider(color = Sheet.border().copy(alpha = 0.35f))
            MenuItem(
                "Внешний вид",
                "${if (settings.uiStyle == "classic") "Классика" else "Матовое стекло"} · Валюта ${settings.currency}",
                "entertainment"
            ) { open(Page.APPEARANCE) }
        }

        // 4. Данные и резервные копии
        MenuGroup("ДАННЫЕ И РЕЗЕРВНЫЕ КОПИИ") {
            MenuItem("Резервная копия", "Сохранить все данные в JSON-файл", "credit") {
                backupLauncher.launch("family_budget_backup_${LocalDate.now()}.json")
            }
            HorizontalDivider(color = Sheet.border().copy(alpha = 0.35f))
            MenuItem("Восстановить", "Заменить текущие данные из копии", "home") { confirmRestore = true }
            HorizontalDivider(color = Sheet.border().copy(alpha = 0.35f))
            MenuItem("Экспорт CSV", "Выгрузить операции для Excel", "transport") {
                exportLauncher.launch("budget_${LocalDate.now()}.csv")
            }
        }

        // 5. О приложении
        MenuGroup("О ПРИЛОЖЕНИИ") {
            MenuItem(
                "Проверить обновления",
                if (vm.checkingUpdate) "Проверяем…" else "Версия v$appVer · 🔒 Данные только на вашем телефоне",
                "gifts"
            ) { vm.checkForUpdate(silent = false) }
        }

        // 6. Опасная зона (отдельно внизу)
        Text(
            "ОПАСНАЯ ЗОНА",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Sheet.tone(Tone.EXPENSE),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f))
        ) {
            ListItem(
                headlineContent = { Text("Сбросить все данные", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold) },
                supportingContent = { Text("Удалит все операции, счета, планы и вклады") },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable { confirmReset = true }
            )
        }
    }
}

@Composable
private fun MenuGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Sheet.glass(),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
        ) {
            Column(content = content)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearancePage(vm: BudgetViewModel) {
    val settings by vm.settings.collectAsState()
    val currencies = remember { listOf("₽", "$", "€", "₸", "₴", "Br") }
    val styles = remember { listOf("modern" to "Матовое стекло", "classic" to "Классика") }
    val accents = remember {
        listOf(
            Triple("teal", "Бирюза", Color(0xFF158055)),
            Triple("calm_glass", "Графит", Color(0xFF293D47)),
            Triple("emerald", "Изумруд", Color(0xFF127A52)),
            Triple("ocean", "Океан", Color(0xFF1D4ED8)),
            Triple("violet", "Фиолет", Color(0xFF6D28D9)),
            Triple("amber", "Янтарь", Color(0xFFB45309))
        )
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
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else Sheet.glass(),
                        contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else Sheet.border()),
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

        Section("Стиль интерфейса") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                styles.forEach { (key, label) ->
                    val selected = settings.uiStyle == key
                    Surface(
                        modifier = Modifier.weight(1f).clickable { vm.setUiStyle(key) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else Sheet.glass(),
                        contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.2.dp, if (selected) MaterialTheme.colorScheme.primary else Sheet.border())
                    ) {
                        Text(
                            if (selected) "✓ $label" else label,
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
                            textAlign = TextAlign.Center,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        Section("Акцентный цвет") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                accents.forEach { (key, label, swatch) ->
                    val selected = settings.accentTheme == key
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (selected) swatch.copy(alpha = 0.28f) else Sheet.glass(),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) swatch else Sheet.border()),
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
                                border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.85f)),
                                modifier = Modifier.size(18.dp)
                            ) {
                                if (selected) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("✓", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                }
            }
        }

        Section("Фон и стекло") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Обои телефона как фон", style = MaterialTheme.typography.bodyLarge)
                    Text("Шрифты автоматически подстроятся под яркость обоев", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = settings.wallpaperBackground, onCheckedChange = { vm.setWallpaperBackground(it) })
            }
            Text("Плотность стекла: ${(settings.glassOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
            Slider(
                value = settings.glassOpacity,
                onValueChange = { vm.setGlassOpacity(it) },
                valueRange = 0.25f..0.85f
            )
            if (settings.wallpaperBackground && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                Text("Размытие обоев: ${settings.blurRadius} px", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = settings.blurRadius.toFloat(),
                    onValueChange = { vm.setBlurRadius(it.toInt()) },
                    valueRange = 0f..120f
                )
            }
            OutlinedButton(
                onClick = {
                    vm.setGlassOpacity(0.45f)
                    vm.setBlurRadius(48)
                    vm.setAccentTheme("teal")
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Сбросить оформление к стандарту") }
        }
    }
}

@Composable
private fun MenuItem(title: String, subtitle: String, iconKey: String = "other", onClick: () -> Unit) {
    ListItem(
        leadingContent = { CategoryBadge(title, mapOf(title to iconKey), size = 34.dp) },
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle, maxLines = 2) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick)
    )
}

// ---------------------------------------------------------------- профиль
@Composable
private fun ProfilePage(vm: BudgetViewModel) {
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
            label = "🛡️ Откладывать на подушку" +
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
        Section("📅 Даты поступлений") {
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

// ---------------------------------------------------------------- категории
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoriesPage(vm: BudgetViewModel) {
    val categories by vm.categories.collectAsState()
    val settings by vm.settings.collectAsState()
    val cur = settings.currency
    var income by rememberSaveable { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<Category?>(null) }
    val list = categories
        .filter { it.isIncome == income }
        .sortedWith(compareByDescending<Category> { it.limitCents > 0L }.thenBy { it.name })

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !income, onClick = { income = false }, label = { Text("Расходы") })
            FilterChip(selected = income, onClick = { income = true }, label = { Text("Доходы") })
        }
        list.forEach { c ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
            ) {
                ListItem(
                    leadingContent = { CategoryBadge(c.name, settings.categoryIcons, size = 36.dp) },
                    headlineContent = { Text(c.name) },
                    supportingContent = {
                        if (!c.isIncome) Text(if (c.limitCents > 0) "Лимит: " + Fmt.money(c.limitCents, cur, false) else "Без лимита")
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { dialog = c }
                )
            }
        }
        OutlinedButton(onClick = { dialog = Category(name = "", isIncome = income) }, modifier = Modifier.fillMaxWidth()) {
            Icon(AppIcons.Add, contentDescription = null)
            Text(if (income) "  Новая категория дохода" else "  Новая категория расхода")
        }
    }

    dialog?.let { c ->
        var name by remember(c) { mutableStateOf(c.name) }
        var limit by remember(c) { mutableStateOf(if (c.limitCents > 0) Fmt.plain(c.limitCents) else "") }
        var chosenIcon by remember(c) {
            mutableStateOf(settings.categoryIcons[c.name] ?: CategoryIcons.autoKey(c.name))
        }
        FormDialog(
            title = if (c.id == 0L) "Новая категория" else "Категория",
            onDismiss = { dialog = null },
            confirmEnabled = name.isNotBlank(),
            onConfirm = {
                val trimmed = name.trim()
                vm.setCategoryIcon(trimmed, chosenIcon)
                vm.saveCategory(c.copy(name = trimmed, limitCents = if (c.isIncome) 0L else (Fmt.parseCents(limit) ?: 0L)), c.name.ifBlank { null })
                dialog = null
            },
            onDelete = if (c.id != 0L) ({ vm.deleteCategory(c); dialog = null }) else null
        ) {
            TextField2(name, {
                name = it
                if (c.id == 0L) chosenIcon = CategoryIcons.autoKey(it)
            }, "Название")
            if (!c.isIncome) MoneyField(limit, { limit = it }, "Месячный лимит, $cur (пусто — без лимита)")
            Text("Иконка категории", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CategoryIcons.all.forEach { spec ->
                    val selected = chosenIcon == spec.key
                    Surface(
                        shape = CircleShape,
                        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier.size(40.dp).clickable { chosenIcon = spec.key }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            CategoryBadge(spec.label, mapOf(spec.label to spec.key), size = 34.dp)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- обязательные платежи
@Composable
private fun MandatoryPage(vm: BudgetViewModel) {
    val items by vm.mandatory.collectAsState()
    val categories by vm.categories.collectAsState()
    val settings by vm.settings.collectAsState()
    val cur = settings.currency
    var dialog by remember { mutableStateOf<Mandatory?>(null) }
    val expenseCategories = categories.filter { !it.isIncome }.map { it.name }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (items.isEmpty()) EmptyHint("Пока пусто. Отмеченный на обзоре платёж сам превращается в расход.")
        items.sortedBy { it.day }.forEach { m ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
            ) {
                ListItem(
                    headlineContent = { Text(m.name) },
                    supportingContent = {
                        val dateStr = if (m.endDay > m.day) "с ${m.day} по ${m.endDay} числа" else "до ${m.day} числа"
                        val endYm = settings.mandatoryEndMonth(m.name)
                        val endStr = if (endYm.isNotBlank()) " · до $endYm" else ""
                        Text("$dateStr$endStr · ${m.category}")
                    },
                    trailingContent = { Text(Fmt.money(m.amountCents, cur)) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { dialog = m }
                )
            }
        }
        OutlinedButton(
            onClick = { dialog = Mandatory(name = "", day = 1, amountCents = 0, category = expenseCategories.firstOrNull().orEmpty()) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(AppIcons.Add, contentDescription = null)
            Text("  Новый платёж")
        }
    }

    dialog?.let { m ->
        var name by remember(m) { mutableStateOf(m.name) }
        var day by remember(m) { mutableStateOf(m.day.toString()) }
        var endDay by remember(m) { mutableStateOf(if (m.endDay > m.day) m.endDay.toString() else "") }
        var amount by remember(m) { mutableStateOf(if (m.amountCents > 0) Fmt.plain(m.amountCents) else "") }
        var category by remember(m) { mutableStateOf(m.category) }
        var endMonth by remember(m) { mutableStateOf(settings.mandatoryEndMonth(m.name)) }
        val cents = Fmt.parseCents(amount)
        val dayNum = day.toIntOrNull()
        val endDayNum = endDay.toIntOrNull() ?: 0
        val validEnd = endDay.isBlank() || (endDayNum in 1..31 && dayNum != null && endDayNum >= dayNum)
        val validEndMonth = endMonth.isBlank() || endMonth.trim().matches(Regex("^\\d{4}-\\d{2}$"))
        FormDialog(
            title = if (m.id == 0L) "Новый платёж" else "Платёж",
            onDismiss = { dialog = null },
            confirmEnabled = name.isNotBlank() && cents != null && cents > 0 && dayNum != null && dayNum in 1..31 && validEnd && validEndMonth,
            onConfirm = {
                val finalEnd = if (endDayNum > (dayNum ?: 1)) endDayNum else 0
                val trimmedName = name.trim()
                vm.saveMandatory(
                    m.copy(
                        name = trimmedName,
                        day = dayNum ?: 1,
                        endDay = finalEnd,
                        amountCents = cents ?: 0L,
                        category = category
                    )
                )
                vm.setMandatoryEndMonth(trimmedName, endMonth.trim())
                dialog = null
            },
            onDelete = if (m.id != 0L) ({ vm.deleteMandatory(m); dialog = null }) else null
        ) {
            TextField2(name, { name = it }, "Название (например, Сплит / Рассрочка)")
            MoneyField(amount, { amount = it }, "Сумма, $cur")
            TextField2(endMonth, { endMonth = it }, "Окончание (ГГГГ-ММ, для Сплита / рассрочки)")
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = endMonth.isBlank(), onClick = { endMonth = "" }, label = { Text("Без срока") })
                listOf(2L, 4L, 6L, 12L).forEach { months ->
                    val target = java.time.YearMonth.now().plusMonths(months).toString()
                    FilterChip(
                        selected = endMonth == target,
                        onClick = { endMonth = target },
                        label = { Text("+${months} мес") }
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = day,
                    onValueChange = { if (it.length <= 2 && it.all { ch -> ch.isDigit() }) day = it },
                    label = { Text("С числа", maxLines = 1) },
                    placeholder = { Text("1–31") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = endDay,
                    onValueChange = { if (it.length <= 2 && it.all { ch -> ch.isDigit() }) endDay = it },
                    label = { Text("По число", maxLines = 1) },
                    placeholder = { Text("опц.") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                "Если указать «По число», уведомления «Обязательные платежи» и «Утренний брифинг» будут напоминать в течение этого окна, пока платёж не оплачен.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Picker("Категория расхода", category, expenseCategories, { category = it })
        }
    }
}

// ---------------------------------------------------------------- счета
@Composable
private fun AccountsPage(vm: BudgetViewModel) {
    val accounts by vm.accounts.collectAsState()
    val ops by vm.operations.collectAsState()
    val cur = vm.settings.collectAsState().value.currency
    var dialog by remember { mutableStateOf<Account?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        accounts.forEach { a ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
            ) {
                ListItem(
                    headlineContent = { Text(a.name) },
                    supportingContent = {
                        Text(
                            if (a.initialCents >= 0L) "Начальный остаток: " + Fmt.money(a.initialCents, cur)
                            else "Баланс скорректирован под стартовые операции"
                        )
                    },
                    trailingContent = { Text(Fmt.money(ru.familybudget.app.logic.Stats.accountBalance(a, ops), cur)) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { dialog = a }
                )
            }
        }
        OutlinedButton(onClick = { dialog = Account(name = "") }, modifier = Modifier.fillMaxWidth()) {
            Icon(AppIcons.Add, contentDescription = null)
            Text("  Новый счёт")
        }
    }

    dialog?.let { a ->
        var name by remember(a) { mutableStateOf(a.name) }
        var initial by remember(a) { mutableStateOf(if (a.initialCents != 0L) Fmt.plain(a.initialCents) else "") }
        FormDialog(
            title = if (a.id == 0L) "Новый счёт" else "Счёт",
            onDismiss = { dialog = null },
            confirmEnabled = name.isNotBlank(),
            onConfirm = {
                vm.saveAccount(a.copy(name = name.trim(), initialCents = Fmt.parseCents(initial) ?: 0L), a.name.ifBlank { null })
                dialog = null
            },
            onDelete = if (a.id != 0L && accounts.size > 1) ({ vm.deleteAccount(a); dialog = null }) else null
        ) {
            TextField2(name, { name = it }, "Название")
            MoneyField(initial, { initial = it }, "Начальный остаток, $cur")
        }
    }
}

// ---------------------------------------------------------------- люди
@Composable
private fun PeoplePage(vm: BudgetViewModel) {
    val settings by vm.settings.collectAsState()
    var newName by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        settings.persons.forEach { p ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
            ) {
                ListItem(
                    headlineContent = { Text(p) },
                    trailingContent = {
                        if (settings.persons.size > 1) TextButton(onClick = { vm.removePerson(p) }) { Text("Удалить") }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("Имя (например, Аня)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { vm.addPerson(newName); newName = "" }, enabled = newName.isNotBlank()) { Text("Добавить") }
        }
    }
}

// ---------------------------------------------------------------- синхронизация
@Composable
private fun SyncPage(vm: BudgetViewModel) {
    val settings by vm.settings.collectAsState()
    val unsynced by vm.unsyncedCount.collectAsState()
    var url by remember(settings.apiUrl) { mutableStateOf(settings.apiUrl) }
    var token by remember(settings.token) { mutableStateOf(settings.token) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Необязательно. Приложение работает без интернета; операции можно отправлять в вашу Google-таблицу. " +
                "Как развернуть скрипт — в файле README_RU.md проекта (scripts/Code.gs).",
            style = MaterialTheme.typography.bodyMedium
        )
        OutlinedTextField(
            value = url, onValueChange = { url = it }, label = { Text("URL веб-приложения Apps Script") },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = token, onValueChange = { token = it }, label = { Text("Секретный токен") },
            singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = { vm.setApi(url, token) }, modifier = Modifier.fillMaxWidth()) { Text("Сохранить") }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Отправлять сразу после добавления", modifier = Modifier.weight(1f))
            Switch(checked = settings.autoSync, onCheckedChange = { vm.setAutoSync(it) })
        }
        HorizontalDivider()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = { vm.setApi(url, token); vm.testConnection() },
                enabled = !vm.syncing, modifier = Modifier.weight(1f)
            ) { Text("Проверить") }
            Button(
                onClick = { vm.setApi(url, token); vm.sync() },
                enabled = !vm.syncing && unsynced > 0, modifier = Modifier.weight(1f)
            ) { Text("Отправить ($unsynced)") }
        }
        OutlinedButton(
            onClick = { vm.setApi(url, token); vm.pullFromSheets() },
            enabled = !vm.syncing,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Загрузить изменения из таблицы") }
        OutlinedButton(
            onClick = { vm.setApi(url, token); vm.forcePushAllToSheets() },
            enabled = !vm.syncing,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Перевыгрузить всё в таблицу") }
        if (vm.syncing) CircularProgressIndicator()
        if (vm.message.isNotEmpty()) Text(vm.message, color = MaterialTheme.colorScheme.onSurface)
        Text(
            "При закрытии приложения данные синхронизируются с таблицей автоматически. " +
                "Токен хранится на устройстве; не публикуйте URL и токен.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ---------------------------------------------------------------- уведомления
@Composable
private fun NotificationsPage(vm: BudgetViewModel) {
    val s by vm.settings.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val needPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    val weekDays = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (needPermission) {
            Section("🔔 Разрешение на уведомления") {
                Text(
                    "На Android 13+ нужно разрешить показ уведомлений, чтобы напоминания приходили вовремя.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Разрешить уведомления") }
            }
        }

        var statusTick by remember { mutableStateOf(0) }
        val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
        androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) statusTick++
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
        val listenerEnabled = remember(s.bankAutoTrackEnabled, statusTick) {
            val flat = android.provider.Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            flat.contains(context.packageName)
        }
        val serviceConnected = remember(statusTick, s.bankAutoTrackEnabled) {
            ru.familybudget.app.logic.BankNotificationListener.isConnected
        }
        Section("🏦 Авто-учёт оплат из банков (Push)") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Записывать оплаты автоматически",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Сбер, Т-Банк, Альфа, ВТБ, Ozon, Яндекс Пэй и др. Учитываются покупки и оплаты по СБП (QR) — переводы и реклама игнорируются.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = s.bankAutoTrackEnabled,
                    onCheckedChange = { vm.setBankAutoTrack(it) }
                )
            }
            Text(
                when {
                    listenerEnabled && serviceConnected -> "✅ Сервис активен в фоне"
                    listenerEnabled -> "⏳ Доступ выдан · сервис подключается"
                    else -> "⚠️ Выдайте доступ к уведомлениям Android"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (listenerEnabled && serviceConnected) AppColors.income() else AppColors.warning()
            )
            if (!listenerEnabled) {
                OutlinedButton(
                    onClick = {
                        context.startActivity(
                            android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Открыть доступ к уведомлениям Android") }
            }
        }

        NotifCard(
            title = "🌅 Утренний брифинг",
            subtitle = "Свободный лимит и обязательные платежи, у которых сегодня окно оплаты",
            enabled = s.notifMorningEnabled,
            onToggle = { on -> vm.updateNotifications { it.copy(notifMorningEnabled = on) } },
            hour = s.notifMorningHour,
            onHourChange = { h -> vm.updateNotifications { it.copy(notifMorningHour = h) } }
        )

        NotifCard(
            title = "🌙 Вечернее напоминание",
            subtitle = "Приходит только если за сегодня ещё не внесено ни одной операции",
            enabled = s.notifEveningEnabled,
            onToggle = { on -> vm.updateNotifications { it.copy(notifEveningEnabled = on, dailyReminder = on) } },
            hour = s.notifEveningHour,
            onHourChange = { h -> vm.updateNotifications { it.copy(notifEveningHour = h) } }
        )

        NotifCard(
            title = "📅 Обязательные платежи",
            subtitle = "Связано с датами и окном оплаты («с … по … число») в разделе «Платежи»",
            enabled = s.notifBillsEnabled,
            onToggle = { on -> vm.updateNotifications { it.copy(notifBillsEnabled = on) } },
            hour = s.notifBillsHour,
            onHourChange = { h -> vm.updateNotifications { it.copy(notifBillsHour = h) } },
            extraLabel = "Напомнить заранее",
            extraValue = if (s.notifBillsDaysBefore == 0) "В день оплаты" else "За ${s.notifBillsDaysBefore} дн.",
            onExtraMinus = { vm.updateNotifications { it.copy(notifBillsDaysBefore = (it.notifBillsDaysBefore - 1).coerceAtLeast(0)) } },
            onExtraPlus = { vm.updateNotifications { it.copy(notifBillsDaysBefore = (it.notifBillsDaysBefore + 1).coerceAtMost(7)) } }
        )

        NotifCard(
            title = "⚠️ Предупреждение о лимите",
            subtitle = "Сообщает, если какая-то категория расходов достигла 85% месячного лимита",
            enabled = s.notifLimitEnabled,
            onToggle = { on -> vm.updateNotifications { it.copy(notifLimitEnabled = on) } },
            hour = s.notifLimitHour,
            onHourChange = { h -> vm.updateNotifications { it.copy(notifLimitHour = h) } }
        )

        NotifCard(
            title = "📊 Итоги недели",
            subtitle = "Сумма трат за последние 7 дней и главная категория расходов",
            enabled = s.notifWeeklyEnabled,
            onToggle = { on -> vm.updateNotifications { it.copy(notifWeeklyEnabled = on) } },
            hour = s.notifWeeklyHour,
            onHourChange = { h -> vm.updateNotifications { it.copy(notifWeeklyHour = h) } },
            extraLabel = "День недели",
            extraValue = weekDays[(s.notifWeeklyDay - 1).coerceIn(0, 6)],
            onExtraMinus = { vm.updateNotifications { it.copy(notifWeeklyDay = if (it.notifWeeklyDay <= 1) 7 else it.notifWeeklyDay - 1) } },
            onExtraPlus = { vm.updateNotifications { it.copy(notifWeeklyDay = if (it.notifWeeklyDay >= 7) 1 else it.notifWeeklyDay + 1) } }
        )

        NotifCard(
            title = "🛡️ Пополнение подушки",
            subtitle = "Напоминает пополнить финансовую подушку или перенести свободный остаток",
            enabled = s.notifCushionEnabled,
            onToggle = { on -> vm.updateNotifications { it.copy(notifCushionEnabled = on) } },
            hour = s.notifCushionHour,
            onHourChange = { h -> vm.updateNotifications { it.copy(notifCushionHour = h) } },
            extraLabel = "Число месяца",
            extraValue = "${s.notifCushionDay}-го",
            onExtraMinus = { vm.updateNotifications { it.copy(notifCushionDay = if (it.notifCushionDay <= 1) 28 else it.notifCushionDay - 1) } },
            onExtraPlus = { vm.updateNotifications { it.copy(notifCushionDay = if (it.notifCushionDay >= 28) 1 else it.notifCushionDay + 1) } }
        )

        OutlinedButton(
            onClick = { vm.sendTestNotification() },
            modifier = Modifier.fillMaxWidth()
        ) { Text("🔔 Отправить тестовое уведомление") }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun NotifCard(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    hour: Int,
    onHourChange: (Int) -> Unit,
    extraLabel: String? = null,
    extraValue: String? = null,
    onExtraMinus: (() -> Unit)? = null,
    onExtraPlus: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Sheet.glass(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.2.dp, Sheet.glassBorderBrush())
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = enabled, onCheckedChange = onToggle)
            }
            if (enabled) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Время", style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { onHourChange(if (hour <= 0) 23 else hour - 1) }) { Text("−") }
                        Text(
                            String.format(java.util.Locale.getDefault(), "%02d:00", hour),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(onClick = { onHourChange(if (hour >= 23) 0 else hour + 1) }) { Text("+") }
                    }
                }
                if (extraLabel != null && extraValue != null && onExtraMinus != null && onExtraPlus != null) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(extraLabel, style = MaterialTheme.typography.labelLarge)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = onExtraMinus) { Text("−") }
                            Text(extraValue, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            TextButton(onClick = onExtraPlus) { Text("+") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BonusCalculatorPage(vm: BudgetViewModel) {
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

        Section("🎁 Калькулятор премии (KPI)") {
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
                    Text("💾 Сохранить в ожидаемую премию")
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
