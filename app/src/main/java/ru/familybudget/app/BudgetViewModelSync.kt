package ru.familybudget.app

import android.app.Application
import android.net.Uri
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.familybudget.app.data.Account
import ru.familybudget.app.data.AppUpdater
import ru.familybudget.app.data.BackupManager
import ru.familybudget.app.data.Category
import ru.familybudget.app.data.SheetsSync
import java.time.LocalDate
import java.time.YearMonth

/**
 * Расширения BudgetViewModel для облачной синхронизации (Google Таблица),
 * резервного копирования (JSON/CSV), экспорта отчётов и обновлений APK.
 */
internal fun BudgetViewModel.doCheckForUpdate(silent: Boolean = true) {
    if (checkingUpdate || updateProgress != null) return
    viewModelScope.launch {
        checkingUpdate = true
        try {
            val info = withContext(Dispatchers.IO) { AppUpdater.checkLatest(getApplication<Application>()) }
            updateInfo = info
            if (info == null && !silent) {
                message = "У вас установлена последняя версия (${AppUpdater.currentVersion(getApplication<Application>())})"
            }
        } catch (_: Exception) {
            if (!silent) message = "Не удалось проверить обновления"
        } finally {
            checkingUpdate = false
        }
    }
}

internal fun BudgetViewModel.doStartAppUpdate() {
    val info = updateInfo ?: return
    if (updateProgress != null) return
    viewModelScope.launch {
        updateProgress = 0
        try {
            withContext(Dispatchers.IO) {
                AppUpdater.downloadAndInstall(getApplication<Application>(), info.apkUrl) { pct ->
                    viewModelScope.launch(Dispatchers.Main) { updateProgress = pct }
                }
            }
            updateInfo = null
        } catch (e: Exception) {
            message = "Ошибка обновления: ${e.message ?: "не удалось скачать"}"
        } finally {
            updateProgress = null
        }
    }
}

internal fun BudgetViewModel.doDismissUpdate() {
    if (updateProgress == null) updateInfo = null
}

/** Полный сброс локальных данных и возврат к экрану первоначальной настройки. */
internal fun BudgetViewModel.doResetAllData(alsoClearCloud: Boolean = false) {
    viewModelScope.launch {
        var cloudNote = ""
        if (alsoClearCloud) {
            cloudNote = " " + SheetsSync.clearRemote(settings.value)
        }
        db.withTransaction {
            dao.clearOperations()
            dao.clearMandatory()
            dao.clearCategories()
            dao.clearAccounts()
            dao.clearAllPlans()
            dao.clearDeposits()
            dao.clearAllInterest()
            dao.insertAccount(Account(name = "Карта"))
            dao.insertAccount(Account(name = "Наличные"))
            listOf("Продукты", "Аренда квартиры", "Коммунальные платежи", "Транспорт", "Связь и интернет", "Кредит", "Развлечения")
                .forEach { dao.insertCategory(Category(name = it, isIncome = false)) }
            dao.insertCategory(Category(name = "Зарплата", isIncome = true))
        }
        store.update { st ->
            st.copy(
                onboarded = false,
                monthlyIncome = 0L,
                monthlyBudget = 0L,
                fixedAllowance = 0L,
                expectedBonus = 0L,
                bonusBase = 0L,
                bonusPercent = 0f,
                cushionCents = 0L,
                fixedPromptYm = "",
                bonusPromptYm = "",
                goals = emptyList(),
                installments = emptyList(),
                mandatoryEndMonths = emptyMap(),
                noSpendDays = emptySet(),
                seenBadges = emptySet(),
                activeStrategy = ""
            )
        }
        editing = null
        planEditing = null
        message = "Данные сброшены" + cloudNote
    }
}

// ---------- синхронизация с Google-таблицей
internal fun BudgetViewModel.doSync() {
    if (syncing) return
    viewModelScope.launch {
        syncing = true
        message = SheetsSync.push(db, dao, settings.value)
        syncing = false
    }
}

internal fun BudgetViewModel.doPullFromSheets() {
    if (syncing) return
    viewModelScope.launch {
        syncing = true
        message = SheetsSync.pull(db, dao, settings.value, lastPullServerMs) { lastPullServerMs = it }
        syncing = false
    }
}

internal fun BudgetViewModel.doSyncAll() {
    if (syncing) return
    viewModelScope.launch {
        syncing = true
        manualRefreshing = true
        try {
            // При ручном обновлении делаем полный pull (sinceMs = 0), чтобы 100% подтянуть всё из таблицы
            message = SheetsSync.syncBoth(db, dao, settings.value, 0L) { lastPullServerMs = it }
        } finally {
            syncing = false
            manualRefreshing = false
        }
    }
}

/** Принудительная полная перевыгрузка всех локальных операций в Google Таблицу (без дублей по uid). */
internal fun BudgetViewModel.doForcePushAllToSheets() {
    if (syncing) return
    viewModelScope.launch {
        syncing = true
        try {
            dao.markAllUnsynced()
            message = SheetsSync.syncBoth(db, dao, settings.value, 0L) { lastPullServerMs = it }
        } finally {
            syncing = false
        }
    }
}


/** Тихая синхронизация при открытии приложения: обновляет текущую дату, подтягивает операции и отправляет локальные. */
internal fun BudgetViewModel.doSyncOnForeground() {
    val currentDate = LocalDate.now()
    if (_today.value != currentDate) {
        val prevYm = YearMonth.from(_today.value)
        val newYm = YearMonth.from(currentDate)
        _today.value = currentDate
        if (newYm != prevYm) {
            if (month == prevYm) month = newYm
            viewModelScope.launch(Dispatchers.IO) { ensureInterest() }
        }
    }
    val st = settings.value
    if (syncing || st.apiUrl.isBlank() || st.token.isBlank()) return
    val now = System.currentTimeMillis()
    // Пауза 45 сек между автосинхронизациями при возврате в приложение (бережет радиомодуль и АКБ)
    if (now - lastForegroundSyncMs < 45_000L) return
    lastForegroundSyncMs = now
    viewModelScope.launch {
        syncing = true
        try {
            SheetsSync.syncBoth(db, dao, st, lastPullServerMs) { lastPullServerMs = it }
        } finally {
            syncing = false
        }
    }
}

/** Тихая синхронизация при сворачивании: не будит радиомодуль впустую, если нет неотправленных операций. */
internal fun BudgetViewModel.doSyncOnBackground() {
    val st = settings.value
    if (syncing || st.apiUrl.isBlank() || st.token.isBlank()) return
    if (unsyncedCount.value == 0) return
    viewModelScope.launch {
        syncing = true
        try {
            SheetsSync.syncBoth(db, dao, st, lastPullServerMs) { lastPullServerMs = it }
        } finally {
            syncing = false
        }
    }
}

internal fun BudgetViewModel.doTestConnection() {
    if (syncing) return
    viewModelScope.launch {
        syncing = true
        message = SheetsSync.test(settings.value)
        syncing = false
    }
}

// ---------- экспорт CSV
internal fun BudgetViewModel.doExportCsv(uri: Uri) {
    viewModelScope.launch {
        message = withContext(Dispatchers.IO) {
            try {
                val ops = dao.operationsOnce()
                val text = BackupManager.buildCsv(ops)
                val stream = getApplication<Application>().contentResolver.openOutputStream(uri)
                    ?: return@withContext "Не удалось открыть файл для записи."
                stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                "Файл сохранён (${ops.size} операций)."
            } catch (e: Exception) {
                "Не удалось сохранить файл: ${e.localizedMessage ?: "ошибка"}"
            }
        }
    }
}

// ---------- резервная копия (JSON)
internal fun BudgetViewModel.doExportBackup(uri: Uri) {
    viewModelScope.launch {
        message = withContext(Dispatchers.IO) {
            try {
                val text = BackupManager.buildBackup(db, dao, settings.value)
                val stream = getApplication<Application>().contentResolver.openOutputStream(uri)
                    ?: return@withContext "Не удалось открыть файл для записи."
                stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                "Резервная копия сохранена."
            } catch (e: Exception) {
                "Не удалось сохранить копию: ${e.localizedMessage ?: "ошибка"}"
            }
        }
    }
}

internal fun BudgetViewModel.doImportBackup(uri: Uri) {
    viewModelScope.launch {
        message = withContext(Dispatchers.IO) {
            try {
                val text = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?.use { it.readBytes().toString(Charsets.UTF_8) }
                    ?: return@withContext "Не удалось открыть файл."
                BackupManager.restoreBackup(text, db, dao, store)
            } catch (e: Exception) {
                "Не удалось прочитать копию: ${e.localizedMessage ?: "неверный файл"}"
            }
        }
    }
}

// ---------- красивый отчёт в Google Таблицу
internal fun BudgetViewModel.doExportReport(ym: YearMonth) {
    if (exportState == 1) return
    val st = settings.value
    if (st.apiUrl.isBlank() || st.token.isBlank()) {
        exportState = 3
        exportMessage = "Сначала подключите таблицу: Ещё → Google Таблица."
        return
    }
    exportState = 1
    exportUrl = ""
    viewModelScope.launch {
        val payload = withContext(Dispatchers.IO) {
            BackupManager.buildReportJson(ym, st, dao, deposits.value, interest.value)
        }
        val result = SheetsSync.exportReport(st, payload)
        exportUrl = result.url
        exportMessage = result.message
        exportState = if (result.url.isNotEmpty()) 2 else 3
    }
}

internal fun BudgetViewModel.doCloseExport() { exportState = 0 }

