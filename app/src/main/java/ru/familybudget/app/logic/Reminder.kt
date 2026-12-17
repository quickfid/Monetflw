package ru.familybudget.app.logic

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import ru.familybudget.app.MainActivity
import ru.familybudget.app.R
import ru.familybudget.app.data.AppSettings
import ru.familybudget.app.data.BudgetDb
import ru.familybudget.app.data.OpType
import java.time.LocalDate
import java.time.YearMonth
import java.util.Calendar

private const val CHANNEL_ID = "family_budget_smart_alerts"
private const val EXTRA_TYPE = "notif_type"
private const val LIMIT_PREFS_NAME = "limit_alert_dedup"

object NotifType {
    const val MORNING = "morning"
    const val EVENING = "evening"
    const val BILLS = "bills"
    const val LIMIT = "limit"
    const val WEEKLY = "weekly"
    const val CUSHION = "cushion"

    fun requestCode(type: String): Int = when (type) {
        MORNING -> 2001
        EVENING -> 2002
        BILLS -> 2003
        LIMIT -> 2004
        WEEKLY -> 2005
        CUSHION -> 2006
        else -> 2000
    }
}

/** Умный приёмник локальных уведомлений (все 6 типов + привязка к окну дат обязательных платежей). */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val type = intent?.getStringExtra(EXTRA_TYPE) ?: NotifType.EVENING
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeout(8_000L) {
                    val appCtx = context.applicationContext
                    val settings = ru.familybudget.app.FamilyBudgetApp.settingsStore(appCtx).flow.value
                    val dao = BudgetDb.get(appCtx).dao()
                    val today = LocalDate.now()
                    val ym = YearMonth.from(today)
                    val cur = settings.currency

                    when (type) {
                        NotifType.MORNING -> if (settings.notifMorningEnabled) {
                            val activeMandatory = dao.mandatoryOnce().filter { settings.isMandatoryActive(it.name, ym) }
                            val monthOps = Stats.opsInMonth(dao.operationsOnce(), ym)
                            val paidIds = Stats.paidIds(monthOps, activeMandatory)
                            val dueToday = activeMandatory.filter { m ->
                                m.id !in paidIds && ReminderLogic.isDayInWindow(today.dayOfMonth, m.day, m.endDay, ym.lengthOfMonth())
                            }
                            val text = if (dueToday.isNotEmpty()) {
                                val names = dueToday.joinToString(", ") { "${it.name} (${Fmt.money(it.amountCents, cur, false)})" }
                                "Сегодня окно оплаты: $names"
                            } else {
                                "Доброе утро! Проверьте свободный лимит на сегодня и держите бюджет под контролем."
                            }
                            ReminderScheduler.show(appCtx, NotifType.requestCode(type), "🌅 Утренний брифинг", text)
                        }

                        NotifType.EVENING -> if (settings.notifEveningEnabled || settings.dailyReminder) {
                            val todayEpoch = today.toEpochDay()
                            val hasToday = dao.operationsOnce().any { it.date == todayEpoch }
                            val markedNoSpend = today.toString() in settings.noSpendDays
                            if (!hasToday && !markedNoSpend) {
                                ReminderScheduler.show(
                                    appCtx,
                                    NotifType.requestCode(type),
                                    "🌙 Запишите траты за сегодня",
                                    "Вы ещё не внесли операции за сегодня — сохраните серию 🔥 (+10 XP)"
                                )
                            }
                        }

                        NotifType.BILLS -> if (settings.notifBillsEnabled) {
                            val allOps = dao.operationsOnce()
                            val allMand = dao.mandatoryOnce()
                            val lead = settings.notifBillsDaysBefore.coerceIn(0, 7)
                            val lines = ReminderLogic.buildUpcomingBillsLines(allOps, allMand, settings, today, lead, cur)
                            if (lines.isNotEmpty()) {
                                ReminderScheduler.show(
                                    appCtx,
                                    NotifType.requestCode(type),
                                    "Обязательные платежи",
                                    lines.joinToString("; ")
                                )
                            }
                        }

                        NotifType.LIMIT -> if (settings.notifLimitEnabled) {
                            // Учитываем как лимиты из месячного плана (PlanItem), так и лимиты категорий по умолчанию
                            val limits = Plans.limitsFor(dao.plansOnce(), dao.categoriesOnce(), ym)
                            val monthExpenses = Stats.opsInMonth(dao.operationsOnce(), ym).filter { it.type == OpType.EXPENSE }
                            val spentByCat = monthExpenses
                                .groupBy { it.category.trim().lowercase() }
                                .mapValues { e -> e.value.sumOf { it.amountCents } }
                            val dedupPrefs = appCtx.getSharedPreferences(LIMIT_PREFS_NAME, Context.MODE_PRIVATE)
                            val ymKey = ym.toString()
                            val warned = ArrayList<String>()
                            var hasExceeded = false
                            val newlyNotified = ArrayList<Pair<String, Int>>()
                            for ((catName, limitCents) in limits) {
                                if (limitCents <= 0L) continue
                                val spent = spentByCat[catName.trim().lowercase()] ?: 0L
                                val pct = (spent * 100L / limitCents).toInt()
                                val tier = when {
                                    pct >= 100 -> 100
                                    pct >= 85 -> 85
                                    else -> 0
                                }
                                if (tier > 0) {
                                    val prefKey = "$ymKey|${catName.trim().lowercase()}"
                                    val prevTier = dedupPrefs.getInt(prefKey, 0)
                                    if (tier > prevTier) {
                                        if (tier >= 100) hasExceeded = true
                                        warned.add("$catName: $pct%")
                                        newlyNotified.add(prefKey to tier)
                                    }
                                }
                            }
                            if (warned.isNotEmpty()) {
                                val editor = dedupPrefs.edit()
                                newlyNotified.forEach { (k, t) -> editor.putInt(k, t) }
                                editor.apply()
                                ReminderScheduler.show(
                                    appCtx,
                                    NotifType.requestCode(type),
                                    if (hasExceeded) "🚨 Лимит превышен" else "⚠️ Приближение к лимиту",
                                    warned.joinToString(" · ")
                                )
                            }
                        }

                        NotifType.WEEKLY -> if (settings.notifWeeklyEnabled && today.dayOfWeek.value == settings.notifWeeklyDay) {
                            val todayEpoch = today.toEpochDay()
                            val weekAgo = today.minusDays(6).toEpochDay()
                            val ops = dao.operationsOnce().filter { it.type == OpType.EXPENSE && it.date in weekAgo..todayEpoch }
                            val total = ops.sumOf { it.amountCents }
                            val topCat = ops
                                .groupBy { it.category.trim().ifBlank { "Прочие расходы" } }
                                .maxByOrNull { e -> e.value.sumOf { it.amountCents } }
                                ?.key
                            val body = if (topCat != null) {
                                "За 7 дней потрачено ${Fmt.money(total, cur, false)}. Топ-категория: $topCat"
                            } else {
                                "За последние 7 дней расходов не было — отличная экономия!"
                            }
                            ReminderScheduler.show(appCtx, NotifType.requestCode(type), "📊 Итоги недели", body)
                        }

                        NotifType.CUSHION -> if (settings.notifCushionEnabled) {
                            val targetDay = settings.notifCushionDay.coerceIn(1, ym.lengthOfMonth())
                            if (today.dayOfMonth == targetDay) {
                                ReminderScheduler.show(
                                    appCtx,
                                    NotifType.requestCode(type),
                                    "🛡️ Финансовая подушка",
                                    "Пора пополнить финансовую подушку (сейчас ${Fmt.money(settings.cushionCents, cur, false)}) или перенести свободный остаток!"
                                )
                            }
                        }
                    }

                    // Перепланируем ТОЛЬКО сработавший тип на завтра, не сдвигая соседние алармы того же часа
                    ReminderScheduler.rescheduleOne(appCtx, settings, type, forceTomorrow = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Не допускаем падения фонового BroadcastReceiver
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/** Чистая тестируемая логика окон оплаты и напоминаний по счетам (включая стык месяцев и короткие месяцы). */
object ReminderLogic {
    fun isDayInWindow(dayOfMonth: Int, startDay: Int, endDay: Int, monthLength: Int): Boolean {
        val maxDay = monthLength.coerceAtLeast(1)
        val clampedStart = startDay.coerceIn(1, maxDay)
        val clampedEnd = if (endDay > startDay) endDay.coerceIn(clampedStart, maxDay) else clampedStart
        return dayOfMonth in clampedStart..clampedEnd
    }

    fun buildUpcomingBillsLines(
        allOps: List<ru.familybudget.app.data.Operation>,
        allMand: List<ru.familybudget.app.data.Mandatory>,
        settings: AppSettings,
        today: LocalDate,
        leadDays: Int,
        cur: String
    ): List<String> {
        val currentYm = YearMonth.from(today)
        val lead = leadDays.coerceIn(0, 7)
        val checkMonths = if (YearMonth.from(today.plusDays(lead.toLong())) != currentYm) {
            listOf(currentYm, currentYm.plusMonths(1))
        } else {
            listOf(currentYm)
        }
        val lines = ArrayList<String>()
        for (targetYm in checkMonths) {
            val active = allMand.filter { settings.isMandatoryActive(it.name, targetYm) }
            val monthOps = Stats.opsInMonth(allOps, targetYm)
            val paidIds = Stats.paidIds(monthOps, active)
            val len = targetYm.lengthOfMonth()
            for (m in active) {
                if (m.id in paidIds) continue
                val clampedStart = m.day.coerceIn(1, len)
                val clampedEnd = if (m.endDay > m.day) m.endDay.coerceIn(clampedStart, len) else clampedStart
                val startDate = targetYm.atDay(clampedStart)
                val endDate = targetYm.atDay(clampedEnd)
                val isOverdue = targetYm == currentYm && today.isAfter(endDate)
                val inWindow = !today.isBefore(startDate) && !today.isAfter(endDate)
                val diff = java.time.temporal.ChronoUnit.DAYS.between(today, startDate)
                if (isOverdue || inWindow || diff in 0L..lead.toLong()) {
                    val windowStr = when {
                        isOverdue -> "просрочено, срок ${clampedEnd}-го"
                        clampedEnd > clampedStart -> "с ${clampedStart} по ${clampedEnd}"
                        else -> "до ${clampedStart}-го"
                    }
                    lines.add("${m.name} — ${Fmt.money(m.amountCents, cur, false)} ($windowStr)")
                }
            }
        }
        return lines
    }
}

/** Восстанавливает все включённые уведомления после перезагрузки, обновления или смены часового пояса. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED
        ) {
            val appCtx = context.applicationContext
            val settings = ru.familybudget.app.FamilyBudgetApp.settingsStore(appCtx).flow.value
            ReminderScheduler.rescheduleAll(appCtx, settings)
        }
    }
}

object ReminderScheduler {
    const val BANK_AUTO_CHANNEL_ID = "family_budget_bank_auto"

    fun rescheduleAll(context: Context, s: AppSettings) {
        rescheduleOne(context, s, NotifType.MORNING, forceTomorrow = false)
        rescheduleOne(context, s, NotifType.EVENING, forceTomorrow = false)
        rescheduleOne(context, s, NotifType.BILLS, forceTomorrow = false)
        rescheduleOne(context, s, NotifType.LIMIT, forceTomorrow = false)
        rescheduleOne(context, s, NotifType.WEEKLY, forceTomorrow = false)
        rescheduleOne(context, s, NotifType.CUSHION, forceTomorrow = false)
    }

    fun rescheduleOne(context: Context, s: AppSettings, type: String, forceTomorrow: Boolean = false) {
        when (type) {
            NotifType.MORNING -> scheduleOrCancel(context, type, s.notifMorningEnabled, s.notifMorningHour, forceTomorrow)
            NotifType.EVENING -> scheduleOrCancel(context, type, s.notifEveningEnabled || s.dailyReminder, s.notifEveningHour, forceTomorrow)
            NotifType.BILLS -> scheduleOrCancel(context, type, s.notifBillsEnabled, s.notifBillsHour, forceTomorrow)
            NotifType.LIMIT -> scheduleOrCancel(context, type, s.notifLimitEnabled, s.notifLimitHour, forceTomorrow)
            NotifType.WEEKLY -> scheduleOrCancel(context, type, s.notifWeeklyEnabled, s.notifWeeklyHour, forceTomorrow)
            NotifType.CUSHION -> scheduleOrCancel(context, type, s.notifCushionEnabled, s.notifCushionHour, forceTomorrow)
        }
    }

    fun scheduleDaily20(context: Context) {
        scheduleOrCancel(context, NotifType.EVENING, true, 20, forceTomorrow = false)
    }

    fun cancel(context: Context) {
        scheduleOrCancel(context, NotifType.EVENING, false, 20, forceTomorrow = false)
    }

    fun sendTest(context: Context) {
        show(
            context,
            2099,
            "🔔 Уведомления настроены!",
            "Умные напоминания «Семейного бюджета» работают корректно."
        )
    }

    private fun scheduleOrCancel(context: Context, type: String, enabled: Boolean, hour: Int, forceTomorrow: Boolean) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(context, type)
        if (!enabled) {
            am.cancel(pi)
            return
        }
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (forceTomorrow || timeInMillis <= System.currentTimeMillis() + 60_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        // setAndAllowWhileIdle гарантирует срабатывание 1 раз в сутки даже в режиме Doze (HyperOS / Android 12+)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
    }

    internal fun show(
        context: Context,
        notifId: Int,
        title: String,
        text: String,
        channelId: String = CHANNEL_ID
    ) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = if (channelId == BANK_AUTO_CHANNEL_ID) {
                NotificationChannel(
                    BANK_AUTO_CHANNEL_ID,
                    "Авто-учёт оплат из банков",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Подтверждения автоматически распознанных покупок из банковских push-уведомлений"
                }
            } else {
                NotificationChannel(
                    CHANNEL_ID,
                    "Умные уведомления бюджета",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Утренний брифинг, обязательные платежи, лимиты, итоги недели и подушка"
                }
            }
            nm.createNotificationChannel(channel)
        }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }
        val notification = builder
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(notifId, notification) }
    }

    private fun pendingIntent(context: Context, type: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_TYPE, type)
        return PendingIntent.getBroadcast(
            context,
            NotifType.requestCode(type),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
