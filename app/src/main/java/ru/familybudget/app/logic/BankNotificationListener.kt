package ru.familybudget.app.logic

import android.app.Notification
import android.content.Context
import android.content.SharedPreferences
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import ru.familybudget.app.data.BudgetDb
import ru.familybudget.app.data.Category
import ru.familybudget.app.data.OpType
import ru.familybudget.app.data.Operation
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Фоновый слушатель Push-уведомлений банков.
 * Максимально оптимизирован под постоянную работу в фоне (минимальный расход CPU, RAM и батареи):
 * - хранит флаг включения в volatile-переменной с подпиской на SharedPreferences;
 * - отсеивает чужие приложения за O(1) по HashSet до чтения Notification.extras;
 * - дедуплицирует по (sbn.key, postTime) и кросс-приложенчески по (сумма, мерчант) с откатом при сбое записи.
 */
class BankNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var prefs: SharedPreferences? = null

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

        private val recentKeys = ConcurrentHashMap<String, Long>()
        private val recentPayments = ConcurrentHashMap<String, Long>()
        private val notifIdCounter = AtomicInteger(2100)
        private const val KEY_DEDUP_WINDOW_MS = 5 * 60_000L
        private const val CROSS_APP_DEDUP_WINDOW_MS = 30_000L
        private const val MAX_CACHE_SIZE = 64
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

        val now = System.currentTimeMillis()
        val eventKey = "${sbn.key}|${sbn.postTime}|${parsed.amountCents}"
        val paymentKey = "${parsed.amountCents}|${parsed.merchant.trim().lowercase()}"

        if (recentKeys.size > MAX_CACHE_SIZE) {
            recentKeys.entries.removeIf { now - it.value >= KEY_DEDUP_WINDOW_MS }
        }
        if (recentPayments.size > MAX_CACHE_SIZE) {
            recentPayments.entries.removeIf { now - it.value >= CROSS_APP_DEDUP_WINDOW_MS }
        }

        if (!claimDedupSlot(recentKeys, eventKey, now, KEY_DEDUP_WINDOW_MS)) return
        if (!claimDedupSlot(recentPayments, paymentKey, now, CROSS_APP_DEDUP_WINDOW_MS)) {
            recentKeys.remove(eventKey, now)
            return
        }

        val postMs = sbn.postTime.takeIf { it > 0L } ?: now
        val opEpochDay = runCatching {
            Instant.ofEpochMilli(postMs).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        }.getOrElse { LocalDate.now().toEpochDay() }

        val appCtx = applicationContext
        scope.launch {
            try {
                val settings = ru.familybudget.app.FamilyBudgetApp.settingsStore(appCtx).flow.value
                val dao = BudgetDb.get(appCtx).dao()
                val primaryAccount = dao.accountsOnce().firstOrNull()?.name.orEmpty()
                val primaryPerson = settings.persons.firstOrNull().orEmpty()
                if (parsed.category.isNotBlank()) {
                    val hasCat = dao.categoriesOnce().any { !it.isIncome && it.name.equals(parsed.category, ignoreCase = true) }
                    if (!hasCat) dao.insertCategory(Category(name = parsed.category, isIncome = false))
                }
                dao.insertOperation(
                    Operation(
                        date = opEpochDay,
                        amountCents = parsed.amountCents,
                        type = OpType.EXPENSE,
                        category = parsed.category,
                        comment = "${parsed.merchant} (авто)",
                        person = primaryPerson,
                        account = primaryAccount
                    )
                )
                val notifId = 2100 + (notifIdCounter.getAndIncrement() and 0x1FF)
                ReminderScheduler.show(
                    appCtx,
                    notifId,
                    "💳 Оплата записана автоматически",
                    "−${Fmt.money(parsed.amountCents, settings.currency, false)} · ${parsed.category} (${parsed.merchant})",
                    channelId = ReminderScheduler.BANK_AUTO_CHANNEL_ID
                )
            } catch (e: CancellationException) {
                recentKeys.remove(eventKey, now)
                recentPayments.remove(paymentKey, now)
                throw e
            } catch (_: Exception) {
                recentKeys.remove(eventKey, now)
                recentPayments.remove(paymentKey, now)
            }
        }
    }

    private fun claimDedupSlot(map: ConcurrentHashMap<String, Long>, key: String, now: Long, windowMs: Long): Boolean {
        var claimed = false
        map.compute(key) { _, prev ->
            if (prev != null && now - prev < windowMs) {
                claimed = false
                prev
            } else {
                claimed = true
                now
            }
        }
        return claimed
    }

    private fun extractNotificationText(extras: android.os.Bundle): String {
        val big = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        if (!big.isNullOrBlank()) return big
        val regular = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        if (!regular.isNullOrBlank()) return regular
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
        if (!lines.isNullOrEmpty()) {
            return lines.lastOrNull { !it.isNullOrBlank() }?.toString().orEmpty()
        }
        return ""
    }
}
