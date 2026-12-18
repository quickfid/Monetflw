package ru.familybudget.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.BudgetViewModel
import ru.familybudget.app.data.AppUpdater
import ru.familybudget.app.logic.Fmt
import java.time.LocalDate

private enum class Page { MENU, PROFILE, BONUS_CALC, CATEGORIES, MANDATORY, ACCOUNTS, PEOPLE, NOTIFICATIONS, APPEARANCE, SYNC, REPORTS }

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
                        Page.ACCOUNTS -> "Счета и карты"
                        Page.PEOPLE -> "Участники семьи"
                        Page.NOTIFICATIONS -> "Уведомления и банки"
                        Page.APPEARANCE -> "Оформление и валюта"
                        Page.REPORTS -> "Отчёты и графики"
                        else -> "Google Таблица"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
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
    val game by vm.gameState.collectAsState()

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
                            Checkbox(checked = clearCloud, onCheckedChange = { clearCloud = it })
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
    val incomeColor = AppColors.income()
    val expenseColor = AppColors.expense()
    val warnColor = AppColors.warning()
    val savingsColor = AppColors.savings()
    val inkColor = MaterialTheme.colorScheme.onSurface

    val isCloudConnected = settings.apiUrl.isNotBlank() && settings.token.isNotBlank()
    val syncBadgeText: String? = when {
        !isCloudConnected -> null
        unsynced > 0 -> "Ожидает: $unsynced"
        else -> "Готово"
    }
    val syncBadgeColor = when {
        !isCloudConnected -> MaterialTheme.colorScheme.onSurfaceVariant
        unsynced > 0 -> warnColor
        else -> incomeColor
    }
    val syncSub = when {
        !isCloudConnected -> "Подключите облачную синхронизацию"
        unsynced > 0 -> "Не отправлено операций: $unsynced"
        else -> "Все данные синхронизированы"
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "Ещё",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        )

        if (vm.message.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    vm.message,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Верхняя карточка профиля и уровня
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Sheet.glass(),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = Sheet.cardBorder(),
            shadowElevation = Sheet.cardElevation(),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).clickable { open(Page.PROFILE) }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(levelDrawable(game.level)),
                    contentDescription = "Уровень ${game.level}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(46.dp)
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        settings.userName.ifBlank { "Профиль и бюджет" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        buildString {
                            append("Ур. ${game.level} · ${game.title}")
                            if (settings.monthlyIncome > 0L) {
                                append(" · ${Fmt.money(settings.monthlyIncome, settings.currency, false)}/мес")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = AppIcons.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // 1. Бюджет и справочники
        MenuGroup("БЮДЖЕТ И СПРАВОЧНИКИ") {
            AtelierMenuItem(
                "Настроить месяц",
                "Доход, премия и план трат на ${Fmt.monthTitle(vm.month)}",
                AppIcons.Calendar,
                MaterialTheme.colorScheme.primary
            ) { vm.openMonthSetup(vm.month) }
            MenuDivider()
            val bonusSub = buildString {
                if (settings.monthlyIncome > 0L) append("ЗП ${Fmt.money(settings.monthlyIncome, settings.currency, false)}")
                if (settings.expectedBonus > 0L) {
                    if (isNotEmpty()) append(" · ")
                    append("Премия ${Fmt.money(settings.expectedBonus, settings.currency, false)}")
                }
                if (isEmpty()) append("Настройка оклада, пособий и премий")
            }
            AtelierMenuItem("Зарплата и премия", bonusSub, AppIcons.Wallet, incomeColor) { open(Page.BONUS_CALC) }
            MenuDivider()
            AtelierMenuItem("Счета и карты", "${accounts.size} шт. · баланс и переводы", AppIcons.Card, savingsColor) { open(Page.ACCOUNTS) }
            MenuDivider()
            AtelierMenuItem(
                "Участники семьи",
                settings.persons.joinToString(", ").ifBlank { "Добавить участников" },
                AppIcons.Home,
                warnColor
            ) { open(Page.PEOPLE) }
            MenuDivider()
            AtelierMenuItem("Категории и лимиты", "${categories.size} категорий · иконки и лимиты", AppIcons.More, inkColor) { open(Page.CATEGORIES) }
            MenuDivider()
            AtelierMenuItem(
                "Обязательные платежи",
                "${mandatory.size} в месяц · включая сплиты и рассрочки",
                AppIcons.Mandatory,
                expenseColor
            ) { open(Page.MANDATORY) }
        }

        // 2. Аналитика и синхронизация
        MenuGroup("АНАЛИТИКА И ОБЛАКО") {
            AtelierMenuItem("Отчёты и графики", "Динамика доходов, расходов и трендов", AppIcons.ChartBar, savingsColor) { open(Page.REPORTS) }
            MenuDivider()
            AtelierMenuItem("Поделиться сводкой", "Выгрузить красивый отчёт за месяц", AppIcons.Share, incomeColor) { vm.exportReport(vm.month) }
            MenuDivider()
            AtelierMenuItem(
                title = "Google Таблица",
                subtitle = syncSub,
                icon = AppIcons.Cloud,
                accentColor = if (isCloudConnected) savingsColor else MaterialTheme.colorScheme.onSurfaceVariant,
                badgeText = syncBadgeText,
                badgeColor = syncBadgeColor
            ) { open(Page.SYNC) }
        }

        // 3. Приложение
        MenuGroup("ПРИЛОЖЕНИЕ") {
            val themeLabel = when (resolveThemeKey(settings.accentTheme)) {
                "sapphire" -> "Фарфор и сапфир"
                "minimal" -> "Тёплый минимализм"
                else -> "Скандинавский финтех"
            }
            AtelierMenuItem(
                "Оформление и валюта",
                "$themeLabel · Валюта ${settings.currency}",
                AppIcons.Sun,
                warnColor
            ) { open(Page.APPEARANCE) }
            MenuDivider()
            AtelierMenuItem("Уведомления и банки", "Напоминания о платежах и авто-учёт СМС/пушей", AppIcons.Bell, expenseColor) { open(Page.NOTIFICATIONS) }
        }

        // 4. Резервные копии и экспорт
        MenuGroup("РЕЗЕРВНЫЕ КОПИИ И ЭКСПОРТ") {
            AtelierMenuItem("Сохранить копию (JSON)", "Полный бэкап всех данных на устройство", AppIcons.Save, inkColor) {
                backupLauncher.launch("family_budget_backup_${LocalDate.now()}.json")
            }
            MenuDivider()
            AtelierMenuItem("Восстановить из копии", "Загрузить сохранённый JSON-файл", AppIcons.Sync, savingsColor) {
                confirmRestore = true
            }
            MenuDivider()
            AtelierMenuItem("Экспорт операций (CSV)", "Таблица операций для Excel и Google Sheets", AppIcons.Copy, incomeColor) {
                exportLauncher.launch("budget_${LocalDate.now()}.csv")
            }
        }

        // 5. О приложении
        MenuGroup("О ПРИЛОЖЕНИИ") {
            AtelierMenuItem(
                "Проверить обновления",
                if (vm.checkingUpdate) "Проверяем новую версию…" else "Monetflw v$appVer · Данные хранятся локально",
                AppIcons.Sparkle,
                warnColor
            ) { vm.checkForUpdate(silent = false) }
        }

        // 6. Опасная зона
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AtelierMonoCaption(
                "Опасная зона",
                color = expenseColor,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Sheet.glass(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, expenseColor.copy(alpha = 0.42f)),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { confirmReset = true }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(36.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = expenseColor.copy(alpha = 0.12f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(AppIcons.Trash, contentDescription = null, tint = expenseColor, modifier = Modifier.size(18.dp))
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            "Сбросить все данные",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = expenseColor
                        )
                        Text(
                            "Удалит операции, счета, планы и вклады",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = AppIcons.ChevronRight,
                        contentDescription = null,
                        tint = expenseColor.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AtelierMonoCaption(
            title,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Sheet.glass(),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = Sheet.cardBorder(),
            shadowElevation = Sheet.cardElevation()
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun MenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 62.dp, end = 14.dp),
        color = Sheet.border().copy(alpha = 0.55f)
    )
}

@Composable
private fun AtelierMenuItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    badgeText: String? = null,
    badgeColor: Color = accentColor,
    onClick: () -> Unit
) {
    val dark = LocalAdaptiveDark.current
    val chipBg = if (dark) Color(0xFF22211E) else Color(0xFFF4F2EC)
    val chipBorder = if (dark) Color(0xFF34322C) else Color(0xFFE0DDD5)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier.size(36.dp),
            shape = RoundedCornerShape(10.dp),
            color = chipBg,
            border = BorderStroke(1.dp, chipBorder)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (badgeText != null) {
            Surface(
                shape = RoundedCornerShape(50),
                color = badgeColor.copy(alpha = 0.14f)
            ) {
                Text(
                    badgeText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = badgeColor,
                    maxLines = 1
                )
            }
        }
        Icon(
            imageVector = AppIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(16.dp)
        )
    }
}
