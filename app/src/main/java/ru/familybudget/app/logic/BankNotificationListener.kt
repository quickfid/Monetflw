package ru.familybudget.app.logic

import android.app.Notification
import android.content.Context
import android.content.SharedPreferences
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import ru.familybudget.app.data.BudgetDb
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.Operation
import ru.familybudget.app.data.SettingsStore
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/**
 * Фоновый слушатель Push-уведомлений банков.
 * Максимально оптимизирован под постоянную работу в фоне (минимальный расход CPU, RAM и батареи):
 * - хранит флаг включения в volatile-переменной с подпиской на SharedPreferences:
 *   когда авто-учёт выключен, onNotificationPosted завершается за 1 чтение boolean (0 аллокаций);
 * - отсеивает чужие приложения за O(1) по HashSet до чтения Notification.extras;
 * - отсеивает постоянные сервисные и групповые summary-уведомления;
 * - атомарная дедупликация с ограниченным размером кеша предотвращает дубли при повторной отправке;
 * - переиспользует SettingsStore и корректно освобождает ресурсы и CoroutineScope в onDestroy().
 */
class BankNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var prefs: SharedPreferences? = null
    private var settingsStore: SettingsStore? = null

    @Volatile
    private var autoTrackEnabled: Boolean = false

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
        if (key == KEY_AUTO_TRACK || key == null) {
            autoTrackEnabled = sp.getBoolean(KEY_AUTO_TRACK, false)
        }
    }

    companion object {
        @Volatile
        var isConnected: Boolean = false
            private set

        private val recentAmounts = ConcurrentHashMap<Long, Long>()
        private const val DEDUP_WINDOW_MS = 60_000L
        private const val MAX_CACHE_SIZE = 32
        private const val PREFS_NAME = "settings"
        private const val KEY_AUTO_TRACK = "bankAutoTrackEnabled"
        private const val IGNORED_FLAGS = Notification.FLAG_ONGOING_EVENT or Notification.FLAG_GROUP_SUMMARY
    }

    override fun onCreate() {
        super.onCreate()
        val sp = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp
        autoTrackEnabled = sp.getBoolean(KEY_AUTO_TRACK, false)
        sp.registerOnSharedPreferenceChangeListener(prefListener)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        isConnected = true
    }

    override fun onListenerDisconnected() {
        isConnected = false
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        isConnected = false
        prefs?.unregisterOnSharedPreferenceChangeListener(prefListener)
        prefs = null
        settingsStore = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        // 1. Мгновенный выход без аллокаций, если авто-учёт выключен или уведомление постоянное (ongoing)
        if (!autoTrackEnabled || sbn == null || sbn.isOngoing) return

        // 2. O(1) проверка пакета банка ДО чтения Notification и extras
        val pkg = sbn.packageName ?: return
        if (!BankPushParser.isSupportedBank(pkg)) return

        // 3. Отсеиваем постоянные сервисные и групповые summary-уведомления
        val notif = sbn.notification ?: return
        if ((notif.flags and IGNORED_FLAGS) != 0) return

        val extras = notif.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extractNotificationText(extras)
        if (title.isBlank() && text.isBlank()) return

        // 4. Предкомпилированный парсер (без запуска IO-корутины, если это не оплата)
        val parsed = BankPushParser.parsePayment(title, text) ?: return

        // 5. Кросс-приложенческая атомарная защита от дублей по сумме (например, Mir Pay + банк за одну покупку)
        val now = System.currentTimeMillis()
        if (recentAmounts.size > MAX_CACHE_SIZE) {
            recentAmounts.entries.removeIf { now - it.value >= DEDUP_WINDOW_MS }
        }
        var isDuplicate = false
        recentAmounts.compute(parsed.amountCents) { _, prev ->
            if (prev != null && now - prev < DEDUP_WINDOW_MS) {
                isDuplicate = true
                prev
            } else {
                now
            }
        }
        if (isDuplicate) return

        val appCtx = applicationContext
        scope.launch {
            try {
                val store = settingsStore ?: ru.familybudget.app.FamilyBudgetApp.settingsStore(appCtx).also { settingsStore = it }
                val settings = store.flow.value
                val dao = BudgetDb.get(appCtx).dao()
                val primaryAccount = dao.accountsOnce().firstOrNull()?.name.orEmpty()
                val primaryPerson = settings.persons.firstOrNull().orEmpty()
                dao.insertOperation(
                    Operation(
                        date = LocalDate.now().toEpochDay(),
                        amountCents = parsed.amountCents,
                        type = OpType.EXPENSE,
                        category = parsed.category,
                        comment = "${parsed.merchant} (авто)",
                        person = primaryPerson,
                        account = primaryAccount
                    )
                )
                ReminderScheduler.show(
                    appCtx,
                    2100 + (now % 500).toInt(),
                    "💳 Оплата записана автоматически",
                    "−${Fmt.money(parsed.amountCents, settings.currency, false)} · ${parsed.category} (${parsed.merchant})"
                )
            } catch (_: Exception) {
                // Игнорируем единичные ошибки фоновой записи, чтобы не уронить системный сервис
            }
        }
    }

    private fun extractNotificationText(extras: android.os.Bundle): String {
        val big = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        if (!big.isNullOrBlank()) return big
        val regular = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        if (!regular.isNullOrBlank()) return regular
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
        if (!lines.isNullOrEmpty()) return lines.last().toString()
        return ""
    }
}
