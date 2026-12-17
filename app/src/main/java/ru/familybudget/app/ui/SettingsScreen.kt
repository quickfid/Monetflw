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

