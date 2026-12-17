package ru.familybudget.app.data

import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.TimeUnit

/**
 * Синхронизация операций с Google-таблицей через Apps Script (scripts/Code.gs).
 * Поддерживает пакетную отправку (addOperations), мягкие удаления (deleteOperation / tombstones)
 * и инкрементальную загрузку (getOperations с параметром since).
 */
object SheetsSync {
    private const val BATCH_SIZE = 100
    private val whitespaceRegex = Regex("[\\s\\u00A0\\u202F\\u2009]+")

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val longClient = client.newBuilder()
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private class Result(val ok: Boolean, val error: String = "", val unknownAction: Boolean = false)

    data class PushOutcome(val ok: Boolean, val message: String)

    class ReportResult(val url: String, val message: String)

    /** Отправляет данные месяца; скрипт строит в таблице красивый отчёт с графиками и возвращает ссылку. */
    suspend fun exportReport(settings: AppSettings, payload: String): ReportResult = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(settings.apiUrl)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            longClient.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@withContext ReportResult("", "Ошибка HTTP ${resp.code}.")
                val json = try { JSONObject(body) } catch (e: Exception) {
                    return@withContext ReportResult("", "Ответ не похож на API. Обновите скрипт в таблице до новой версии (scripts/Code.gs) и сделайте новое развёртывание.")
                }
                if (json.optBoolean("ok")) {
                    ReportResult(json.optString("url"), "Готово")
                } else if (json.optString("error") == "unknown_action") {
                    ReportResult("", "Скрипт в таблице старый. Вставьте новый Code.gs и обновите развёртывание.")
                } else {
                    ReportResult("", describeError(json))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ReportResult("", "Нет связи: ${e.localizedMessage ?: "ошибка сети"}")
        }
    }

    suspend fun pushWithStatus(db: BudgetDb, dao: BudgetDao, settings: AppSettings): PushOutcome = withContext(Dispatchers.IO) {
        if (settings.apiUrl.isBlank() || settings.token.isBlank()) {
            return@withContext PushOutcome(false, "Синхронизация не настроена: укажите URL и токен.")
        }
        val pending = dao.unsynced()
        if (pending.isEmpty()) return@withContext PushOutcome(true, "Все операции уже отправлены.")

        val toDelete = pending.filter { it.deleted }
        val toUpsert = pending.filter { !it.deleted }
        var deletedSent = 0
        var upsertedSent = 0

        // 1. Пакетная отправка tombstone'ов (мягких удалений) пачками по BATCH_SIZE с fallback на одиночный deleteOperation
        var useDeleteBatch = true
        for (chunk in toDelete.chunked(BATCH_SIZE)) {
            if (useDeleteBatch) {
                val batchRes = try {
                    postDeleteBatch(chunk, settings)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    return@withContext PushOutcome(false, "Удалено $deletedSent из ${toDelete.size}. Нет связи при удалении: ${e.localizedMessage ?: "ошибка сети"}")
                }
                if (batchRes.ok) {
                    db.withTransaction {
                        for (op in chunk) dao.hardDeleteIfUnchanged(op.id, op.updatedAt)
                    }
                    deletedSent += chunk.size
                    continue
                } else if (batchRes.unknownAction) {
                    useDeleteBatch = false
                } else {
                    return@withContext PushOutcome(false, "Ошибка удаления: ${batchRes.error}")
                }
            }
            for (op in chunk) {
                val res = try {
                    postDelete(op, settings)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    return@withContext PushOutcome(false, "Удалено $deletedSent из ${toDelete.size}. Нет связи: ${e.localizedMessage ?: "ошибка сети"}")
                }
                if (res.unknownAction) {
                    return@withContext PushOutcome(false, "Скрипт в таблице не поддерживает удаление операций. Обновите Code.gs.")
                } else if (res.ok || res.error.contains("invalid_request_id", ignoreCase = true)) {
                    dao.hardDeleteIfUnchanged(op.id, op.updatedAt)
                    deletedSent++
                } else {
                    return@withContext PushOutcome(false, "Ошибка удаления: ${res.error}")
                }
            }
        }

        // 2. Пакетная отправка новых/изменённых операций (до 100 шт за запрос) с fallback на одиночный addOperation
        var useBatch = true
        for (chunk in toUpsert.chunked(BATCH_SIZE)) {
            if (useBatch) {
                val batchRes = try {
                    postBatch(chunk, settings)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    return@withContext PushOutcome(false, "Отправлено $upsertedSent из ${toUpsert.size}. Нет связи: ${e.localizedMessage ?: "ошибка сети"}")
                }
                if (batchRes.ok) {
                    db.withTransaction {
                        for (op in chunk) dao.markSyncedIfUnchanged(op.id, op.updatedAt)
                    }
                    upsertedSent += chunk.size
                    continue
                } else if (batchRes.unknownAction) {
                    useBatch = false
                } else {
                    return@withContext PushOutcome(false, "Отправлено $upsertedSent из ${toUpsert.size}. ${batchRes.error}")
                }
            }
            // Fallback на одиночные запросы для старой версии Code.gs
            val syncedOps = mutableListOf<Operation>()
            for (op in chunk) {
                val res = try {
                    postSingle(op, settings)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (syncedOps.isNotEmpty()) {
                        db.withTransaction { for (sOp in syncedOps) dao.markSyncedIfUnchanged(sOp.id, sOp.updatedAt) }
                    }
                    return@withContext PushOutcome(false, "Отправлено $upsertedSent из ${toUpsert.size}. Нет связи: ${e.localizedMessage ?: "ошибка сети"}")
                }
                if (res.ok) {
                    syncedOps.add(op)
                    upsertedSent++
                } else {
                    if (syncedOps.isNotEmpty()) {
                        db.withTransaction { for (sOp in syncedOps) dao.markSyncedIfUnchanged(sOp.id, sOp.updatedAt) }
                    }
                    return@withContext PushOutcome(false, "Отправлено $upsertedSent из ${toUpsert.size}. ${res.error}")
                }
            }
            if (syncedOps.isNotEmpty()) {
                db.withTransaction { for (sOp in syncedOps) dao.markSyncedIfUnchanged(sOp.id, sOp.updatedAt) }
            }
        }

        val summary = buildString {
            append("Готово: отправлено $upsertedSent")
            if (deletedSent > 0) append(", удалено $deletedSent")
            append(".")
        }
        PushOutcome(true, summary)
    }

    suspend fun push(db: BudgetDb, dao: BudgetDao, settings: AppSettings): String =
        pushWithStatus(db, dao, settings).message

    /** Инкрементально загружает операции и tombstone'ы из Google Таблицы в одной транзакции. */
    suspend fun pull(
        db: BudgetDb,
        dao: BudgetDao,
        settings: AppSettings,
        sinceMs: Long = 0L,
        onServerTime: (Long) -> Unit = {},
        onRemoteDeleted: suspend (Operation) -> Unit = {}
    ): String = withContext(Dispatchers.IO) {
        if (settings.apiUrl.isBlank() || settings.token.isBlank()) {
            return@withContext "Синхронизация не настроена: укажите URL и токен."
        }
        try {
            val nowYm = YearMonth.now()
            val mandatoryTotal = dao.mandatoryOnce()
                .filter { settings.isMandatoryActive(it.name, nowYm) }
                .sumOf { it.amountCents }
            val totalIncomeCents = (settings.monthlyIncome + settings.fixedAllowance).coerceAtLeast(0L)
            val freeBudgetRub = if (totalIncomeCents > 0L) {
                (totalIncomeCents - mandatoryTotal).coerceAtLeast(0L) / 100L
            } else 0L
            val payload = JSONObject().apply {
                put("token", settings.token)
                put("action", "getOperations")
                // Запас 2 минуты, чтобы операции из ВК-бота, записанные в момент предыдущего синка, никогда не пропускались
                if (sinceMs > 120_000L) put("since", sinceMs - 120_000L)
                if (totalIncomeCents > 0L) put("monthlyIncomeRub", totalIncomeCents / 100L)
                put("mandatoryTotalRub", mandatoryTotal / 100L)
                if (freeBudgetRub > 0L) put("monthlyBudgetRub", freeBudgetRub)
            }
            val request = Request.Builder().url(settings.apiUrl)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@withContext "Ошибка HTTP ${resp.code}."
                val json = try { JSONObject(body) } catch (e: Exception) {
                    return@withContext "Ответ не похож на API. Обновите Code.gs и сделайте новое развёртывание."
                }
                if (!json.optBoolean("ok")) {
                    return@withContext if (json.optString("error") == "unknown_action") {
                        "Скрипт в таблице не поддерживает загрузку. Обновите Code.gs."
                    } else {
                        describeError(json)
                    }
                }
                val serverTime = json.optLong("serverTime", System.currentTimeMillis())
                val arr = json.optJSONArray("operations") ?: return@withContext "В таблице пока нет операций."

                // Дедуплицируем ответ по uid (на случай дублей в таблице): побеждает запись с большим updatedAt или последняя по порядку
                val dedupedByUid = LinkedHashMap<String, JSONObject>()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val uid = optStr(item, "uid")
                    if (uid.isEmpty()) continue
                    val prev = dedupedByUid[uid]
                    if (prev == null || item.optLong("updatedAt", 0L) >= prev.optLong("updatedAt", 0L)) {
                        dedupedByUid[uid] = item
                    }
                }

                var updated = 0
                var added = 0
                var removed = 0
                val remotelyDeletedActive = ArrayList<Operation>()

                db.withTransaction {
                    // Читаем из базы только те операции, что пришли в ответе (SQLite ограничивает число параметров).
                    val remoteUids = dedupedByUid.keys.toList()
                    val existingByUid = remoteUids.chunked(500)
                        .flatMap { dao.operationsByUids(it) }
                        .associateBy { it.uid }
                        .toMutableMap()

                    for ((uid, item) in dedupedByUid) {
                        val remoteUpdatedAt = item.optLong("updatedAt", 0L)
                        val remoteDeleted = item.optBoolean("deleted", false)
                        val existing = existingByUid[uid]

                        // Не затираем локальную несинхронизированную или более свежую правку
                        if (existing != null && (!existing.synced || (remoteUpdatedAt > 0L && existing.updatedAt > remoteUpdatedAt))) {
                            continue
                        }

                        if (remoteDeleted) {
                            if (existing != null) {
                                dao.deleteOperation(existing)
                                existingByUid.remove(uid)
                                if (!existing.deleted) remotelyDeletedActive.add(existing)
                                removed++
                            }
                            continue
                        }

                        val dateStr = optStr(item, "date")
                        val type = optStr(item, "type")
                        val amountCents = parseRemoteCents(item.opt("amount"))
                        if (dateStr.isEmpty() || type !in OpType.all || amountCents <= 0L) continue
                        val epochDay = try { LocalDate.parse(dateStr).toEpochDay() } catch (e: Exception) { continue }
                        val transfer = type == OpType.TRANSFER
                        val rawCategory = optStr(item, "category")
                        val category = if (transfer && (rawCategory.isEmpty() || rawCategory.equals("Перевод", ignoreCase = true)) &&
                            existing != null && existing.category.isNotBlank() && !existing.category.equals("Перевод", ignoreCase = true)
                        ) {
                            existing.category
                        } else {
                            rawCategory
                        }
                        val comment = optStr(item, "comment")
                        val person = optStr(item, "person")
                        val account = if (transfer) optStr(item, "sourceAccount") else optStr(item, "paymentMethod")
                        val destAccount = if (transfer) optStr(item, "destinationAccount") else ""
                        val effectiveUpd = if (remoteUpdatedAt > 0L) remoteUpdatedAt else serverTime

                        if (existing != null) {
                            if (existing.deleted && !existing.synced) continue
                            val next = existing.copy(
                                date = epochDay,
                                amountCents = amountCents,
                                type = type,
                                category = category,
                                comment = comment,
                                account = account,
                                destAccount = destAccount,
                                person = person,
                                synced = true,
                                deleted = false,
                                updatedAt = effectiveUpd
                            )
                            if (next != existing) {
                                dao.updateOperation(next)
                                existingByUid[uid] = next
                                updated++
                            }
                        } else {
                            val insertedOp = Operation(
                                uid = uid,
                                date = epochDay,
                                amountCents = amountCents,
                                type = type,
                                category = category,
                                comment = comment,
                                account = account,
                                destAccount = destAccount,
                                person = person,
                                synced = true,
                                createdAt = effectiveUpd,
                                updatedAt = effectiveUpd,
                                deleted = false
                            )
                            val newId = dao.insertOperation(insertedOp)
                            existingByUid[uid] = insertedOp.copy(id = newId)
                            added++
                        }
                    }
                }
                for (deletedOp in remotelyDeletedActive) {
                    onRemoteDeleted(deletedOp)
                }
                onServerTime(serverTime)
                buildString {
                    append("Загружено из таблицы: новых $added, обновлено $updated")
                    if (removed > 0) append(", удалено $removed")
                    append(".")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "Нет связи: ${e.localizedMessage ?: "ошибка сети"}"
        }
    }

    /** Двусторонняя синхронизация: если push завершился ошибкой, pull не выполняется. */
    suspend fun syncBoth(
        db: BudgetDb,
        dao: BudgetDao,
        settings: AppSettings,
        sinceMs: Long = 0L,
        onServerTime: (Long) -> Unit = {},
        onRemoteDeleted: suspend (Operation) -> Unit = {}
    ): String {
        if (settings.apiUrl.isBlank() || settings.token.isBlank()) {
            return "Синхронизация не настроена: укажите URL и токен."
        }
        val pushOutcome = pushWithStatus(db, dao, settings)
        if (!pushOutcome.ok) return pushOutcome.message
        val pullMsg = pull(db, dao, settings, sinceMs, onServerTime, onRemoteDeleted)
        return "${pushOutcome.message} $pullMsg"
    }

    suspend fun test(settings: AppSettings): String = withContext(Dispatchers.IO) {
        if (settings.apiUrl.isBlank() || settings.token.isBlank()) {
            return@withContext "Укажите URL и токен."
        }
        try {
            // Токен передаём в теле POST, а не в URL: адреса попадают в логи и историю.
            val payload = JSONObject().put("token", settings.token).put("action", "getSummary")
            val request = Request.Builder().url(settings.apiUrl)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@withContext "Ошибка HTTP ${resp.code}."
                val json = try { JSONObject(body) } catch (e: Exception) {
                    return@withContext "Ответ не похож на API. Проверьте, что в развёртывании доступ «Все»."
                }
                if (json.optBoolean("ok")) "Подключение работает." else describeError(json)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "Нет связи: ${e.localizedMessage ?: "ошибка сети"}"
        }
    }

    private fun optStr(obj: JSONObject, key: String): String =
        if (obj.isNull(key)) "" else obj.optString(key, "").trim()

    internal fun parseRemoteCents(raw: Any?): Long {
        if (raw == null || raw == JSONObject.NULL) return 0L
        val str = raw.toString().replace(whitespaceRegex, "").replace(',', '.')
        if (str.isEmpty()) return 0L
        return try {
            BigDecimal(str).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
        } catch (_: Exception) {
            0L
        }
    }

    private fun opToJson(op: Operation, settings: AppSettings): JSONObject {
        val transfer = op.type == OpType.TRANSFER
        val fallbackPerson = settings.persons.firstOrNull().orEmpty().trim().ifBlank { "Я" }
        val safeCategory = op.category.trim().ifBlank {
            if (transfer) "Перевод" else "Прочие расходы"
        }
        return JSONObject().apply {
            put("requestId", op.uid)
            put("date", LocalDate.ofEpochDay(op.date).toString())
            put("amount", BigDecimal.valueOf(op.amountCents, 2).toPlainString())
            put("type", op.type)
            put("category", safeCategory)
            put("comment", op.comment)
            put("person", op.person.trim().ifBlank { fallbackPerson })
            put("paymentMethod", if (transfer) "" else op.account.trim())
            put("sourceAccount", if (transfer) op.account.trim() else "")
            put("destinationAccount", if (transfer) op.destAccount.trim() else "")
        }
    }

    private fun postBatch(ops: List<Operation>, settings: AppSettings): Result {
        val arr = JSONArray()
        ops.forEach { arr.put(opToJson(it, settings)) }
        val payload = JSONObject().apply {
            put("token", settings.token)
            put("action", "addOperations")
            put("operations", arr)
        }
        return executePost(payload, settings)
    }

    private fun postSingle(op: Operation, settings: AppSettings): Result {
        val payload = opToJson(op, settings).apply {
            put("token", settings.token)
            put("action", "addOperation")
        }
        return executePost(payload, settings)
    }

    private fun postDelete(op: Operation, settings: AppSettings): Result {
        val payload = JSONObject().apply {
            put("token", settings.token)
            put("action", "deleteOperation")
            put("requestId", op.uid)
            put("uid", op.uid)
            put("date", LocalDate.ofEpochDay(op.date).toString())
            put("amount", BigDecimal.valueOf(op.amountCents, 2).toPlainString())
            put("category", op.category)
        }
        return executePost(payload, settings)
    }

    private fun postDeleteBatch(ops: List<Operation>, settings: AppSettings): Result {
        val arr = JSONArray()
        for (op in ops) {
            arr.put(JSONObject().apply {
                put("requestId", op.uid)
                put("uid", op.uid)
                put("date", LocalDate.ofEpochDay(op.date).toString())
                put("amount", BigDecimal.valueOf(op.amountCents, 2).toPlainString())
                put("category", op.category)
            })
        }
        val payload = JSONObject().apply {
            put("token", settings.token)
            put("action", "deleteOperationsBatch")
            put("items", arr)
        }
        return executePost(payload, settings)
    }

    /** Очищает все строки операций в Google Таблице (оставляя шапку). */
    suspend fun clearRemote(settings: AppSettings): String {
        if (settings.apiUrl.isBlank() || settings.token.isBlank()) return "Облако не настроено."
        return try {
            withContext(Dispatchers.IO) {
                val payload = JSONObject()
                    .put("action", "clearAll")
                    .put("token", settings.token)
                val res = executePost(payload, settings)
                if (res.ok) "Google Таблица очищена." else res.error
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "Не удалось очистить таблицу: ${e.message ?: "нет сети"}"
        }
    }

    private fun executePost(payload: JSONObject, settings: AppSettings): Result {
        val request = Request.Builder().url(settings.apiUrl)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        client.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) return Result(false, "Ошибка HTTP ${resp.code}. Проверьте развёртывание Apps Script.")
            val json = try { JSONObject(body) } catch (e: Exception) {
                return Result(false, "Ответ не похож на API. Проверьте, что в развёртывании доступ «Все».")
            }
            if (json.optBoolean("ok")) return Result(true)
            val err = json.optString("error")
            return Result(false, describeError(json), unknownAction = err == "unknown_action")
        }
    }

    private fun describeError(json: JSONObject): String = when (json.optString("error")) {
        "unauthorized" -> "Ошибка доступа: токен в приложении и в Apps Script должен совпадать."
        "transfer_accounts_invalid" -> "Для перевода нужны два разных счёта."
        else -> "Таблица отклонила операцию: ${json.optString("message", json.optString("error"))}"
    }
}
