package ru.familybudget.app

import android.app.Application
import android.content.Context
import ru.familybudget.app.data.SettingsStore
import ru.familybudget.app.logic.ReminderScheduler

/**
 * Единый класс Application:
 * - хранит общий экземпляр SettingsStore для ViewModel, BankNotificationListener, ReminderReceiver и BootReceiver;
 * - переназначает напоминания при старте процесса.
 */
class FamilyBudgetApp : Application() {
    val settingsStore: SettingsStore by lazy { SettingsStore(this) }

    override fun onCreate() {
        super.onCreate()
        ReminderScheduler.rescheduleAll(this, settingsStore.flow.value)
    }

    companion object {
        fun settingsStore(context: Context): SettingsStore {
            val app = context.applicationContext as? FamilyBudgetApp
            return app?.settingsStore ?: SettingsStore(context.applicationContext)
        }
    }
}
