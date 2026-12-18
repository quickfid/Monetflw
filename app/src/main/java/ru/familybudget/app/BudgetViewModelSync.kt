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
import ru.familybudget.app.data.SheetsSync
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.YearMonth

private const val MAX_BACKUP_BYTES = 20 * 1024 * 1024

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
            val startedInstall = withContext(Dispatchers.IO) {
                AppUpdater.downloadAndInstall(getApplication<Application>(), info.apkUrl) { pct ->
                    viewModelScope.launch(Dispatchers.Main) {
                        if (updateProgress != null) updateProgress = pct
                    }
                }
            }
            if (startedInstall) {
                updateInfo = null
            } else {
                message = "Разрешите установку из этого источника и нажмите «Обновить» снова"
            }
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
    if (syncing) return
    viewModelScope.launch {
        syncing = true
        try {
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
                dao.insertCategories(defaultBudgetCategories())
            }
            lastPullServerMs = 0L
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
                    monthSetupDoneYm = "",
                    goals = emptyList(),
                    installments = emptyList(),
                    mandatoryEndMonths = emptyMap(),
                    noSpendDays = emptySet(),
                    seenBadges = emptySet(),
                    activeStrategy = "",
                    lastPullServerMs = 0L
                )
            }
            editing = null
            planEditing = null
            monthSetupYm = null
            operationsCategoryFilter = null
            exportState = 0
            message = "Данные сброшены" + cloudNote
        } finally {
            syncing = false
        }
    }
}

// ---------- синхронизация с Google-таблицей
internal fun BudgetViewModel.doSync() {
    if (syncing) return
    viewModelScope.launch {
        syncing = true
        try {
            message = SheetsSync.push(db, dao, settings.value)
        } finally {
            syncing = false
        }
    }
}

internal fun BudgetViewModel.doPullFromSheets() {
    if (syncing) return
    viewModelScope.launch {
        syncing = true
        try {
            message = SheetsSync.pull(
                db = db,
                dao = dao,
                settings = settings.value,
                sinceMs = lastPullServerMs,
                onServerTime = { recordPullServerMs(it) },
                onRemoteDeleted = { syncLinkedStateForOperation(it, removed = true) }
            )
        } finally {
            syncing = false
        }
    }
}

internal fun BudgetViewModel.doSyncAll() {
    if (syncing) return
    viewModelScope.launch {
        syncing = true
        manualRefreshing = true
        try {
            // При ручном обновлении делаем полный pull (sinceMs = 0), чтобы 100% подтянуть всё из таблицы
            message = SheetsSync.syncBoth(
                db = db,
                dao = dao,
                settings = settings.value,
                sinceMs = 0L,
                onServerTime = { recordPullServerMs(it) },
                onRemoteDeleted = { syncLinkedStateForOperation(it, removed = true) }
            )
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
            message = SheetsSync.syncBoth(
                db = db,
                dao = dao,
                settings = settings.value,
                sinceMs = 0L,
                onServerTime = { recordPullServerMs(it) },
                onRemoteDeleted = { syncLinkedStateForOperation(it, removed = true) }
            )
        } finally {
            syncing = false
        }
    }
}


/** Тихая синхронизация при открытии приложения: обновляет текущую дату, подтягивает операции и отправляет локальные. */
internal fun BudgetViewModel.doSyncOnForeground() {
    val currentDate = LocalDate.now()
    if (_today.value != currentDate) {
        val prevDate = _today.value
        val prevYm = YearMonth.from(prevDate)
        val newYm = YearMonth.from(currentDate)
        _today.value = currentDate
        if (currentDate.year != prevDate.year && year == prevDate.year) {
            year = currentDate.year
        }
        if (newYm != prevYm) {
            if (month == prevYm) {
                month = newYm
                _month.value = newYm
            }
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
            SheetsSync.syncBoth(
                db = db,
                dao = dao,
                settings = st,
                sinceMs = lastPullServerMs,
                onServerTime = { recordPullServerMs(it) },
                onRemoteDeleted = { syncLinkedStateForOperation(it, removed = true) }
            )
        } finally {
            syncing = false
        }
    }
}

/** Тихая синхронизация при сворачивании: не будит радиомодуль впустую, если нет неотправленных операций. */
internal fun BudgetViewModel.doSyncOnBackground() {
    val st = settings.value
    if (syncing || st.apiUrl.isBlank() || st.token.isBlank()) return
    viewModelScope.launch {
        if (dao.unsynced().isEmpty()) return@launch
        if (syncing) return@launch
        syncing = true
        try {
            SheetsSync.syncBoth(
                db = db,
                dao = dao,
                settings = st,
                sinceMs = lastPullServerMs,
                onServerTime = { recordPullServerMs(it) },
                onRemoteDeleted = { syncLinkedStateForOperation(it, removed = true) }
            )
        } finally {
            syncing = false
        }
    }
}

internal fun BudgetViewModel.doTestConnection() {
    if (syncing) return
    viewModelScope.launch {
        syncing = true
        try {
            message = SheetsSync.test(settings.value)
        } finally {
            syncing = false
        }
    }
}

private fun BudgetViewModel.openTruncatingOutputStream(uri: Uri) =
    runCatching { getApplication<Application>().contentResolver.openOutputStream(uri, "wt") }.getOrNull()
        ?: getApplication<Application>().contentResolver.openOutputStream(uri)

// ---------- экспорт CSV
internal fun BudgetViewModel.doExportCsv(uri: Uri) {
    viewModelScope.launch {
        message = withContext(Dispatchers.IO) {
            try {
                val ops = dao.operationsOnce()
                val text = BackupManager.buildCsv(ops)
                val stream = openTruncatingOutputStream(uri)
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
                val stream = openTruncatingOutputStream(uri)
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
        val resultMsg = withContext(Dispatchers.IO) {
            try {
                val input = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?: return@withContext "Не удалось открыть файл."
                val text = input.use { stream ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(16 * 1024)
                    var total = 0
                    while (true) {
                        val n = stream.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > MAX_BACKUP_BYTES) {
                            return@withContext "Файл слишком большой (более 20 МБ)."
                        }
                        out.write(buf, 0, n)
                    }
                    out.toString(Charsets.UTF_8.name())
                }
                val restoredMsg = BackupManager.restoreBackup(text, db, dao, store)
                ensureInterest()
                restoredMsg
            } catch (e: Exception) {
                "Не удалось прочитать копию: ${e.localizedMessage ?: "неверный файл"}"
            }
        }
        lastPullServerMs = 0L
        editing = null
        planEditing = null
        operationsCategoryFilter = null
        message = resultMsg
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
            BackupManager.buildReportJson(ym, st, dao, dao.depositsOnce(), dao.interestOnce())
        }
        val result = SheetsSync.exportReport(st, payload)
        exportUrl = result.url
        exportMessage = result.message
        exportState = if (result.url.isNotEmpty()) 2 else 3
    }
}

internal fun BudgetViewModel.doCloseExport() { exportState = 0 }

