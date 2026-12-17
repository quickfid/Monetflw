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


// ---------------------------------------------------------------- синхронизация
@Composable
internal fun SyncPage(vm: BudgetViewModel) {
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
internal fun NotificationsPage(vm: BudgetViewModel) {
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
            Section("Разрешение на уведомления", icon = AppIcons.Bell) {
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
        Section("Авто-учёт оплат из банков (Push)", icon = AppIcons.Bank) {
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
            val statusColor = if (listenerEnabled && serviceConnected) AppColors.income() else AppColors.warning()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                androidx.compose.material3.Icon(
                    imageVector = when {
                        listenerEnabled && serviceConnected -> AppIcons.CheckBadge
                        listenerEnabled -> AppIcons.Sync
                        else -> AppIcons.Warning
                    },
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    when {
                        listenerEnabled && serviceConnected -> "Сервис активен в фоне"
                        listenerEnabled -> "Доступ выдан · сервис подключается"
                        else -> "Выдайте доступ к уведомлениям Android"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor
                )
            }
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
            title = "Утренний брифинг",
            subtitle = "Свободный лимит и обязательные платежи, у которых сегодня окно оплаты",
            icon = AppIcons.Sun,
            enabled = s.notifMorningEnabled,
            onToggle = { on -> vm.updateNotifications { it.copy(notifMorningEnabled = on) } },
            hour = s.notifMorningHour,
            onHourChange = { h -> vm.updateNotifications { it.copy(notifMorningHour = h) } }
        )

        NotifCard(
            title = "Вечернее напоминание",
            subtitle = "Приходит только если за сегодня ещё не внесено ни одной операции",
            icon = AppIcons.Moon,
            enabled = s.notifEveningEnabled,
            onToggle = { on -> vm.updateNotifications { it.copy(notifEveningEnabled = on, dailyReminder = on) } },
            hour = s.notifEveningHour,
            onHourChange = { h -> vm.updateNotifications { it.copy(notifEveningHour = h) } }
        )

        NotifCard(
            title = "Обязательные платежи",
            subtitle = "Связано с датами и окном оплаты («с … по … число») в разделе «Платежи»",
            icon = AppIcons.Calendar,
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
            title = "Предупреждение о лимите",
            subtitle = "Сообщает, если какая-то категория расходов достигла 85% месячного лимита",
            icon = AppIcons.Warning,
            enabled = s.notifLimitEnabled,
            onToggle = { on -> vm.updateNotifications { it.copy(notifLimitEnabled = on) } },
            hour = s.notifLimitHour,
            onHourChange = { h -> vm.updateNotifications { it.copy(notifLimitHour = h) } }
        )

        NotifCard(
            title = "Итоги недели",
            subtitle = "Сумма трат за последние 7 дней и главная категория расходов",
            icon = AppIcons.ChartBar,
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
            title = "Пополнение подушки",
            subtitle = "Напоминает пополнить финансовую подушку или перенести свободный остаток",
            icon = AppIcons.Shield,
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
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                androidx.compose.material3.Icon(AppIcons.Bell, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Отправить тестовое уведомление")
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun NotifCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.material3.Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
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

