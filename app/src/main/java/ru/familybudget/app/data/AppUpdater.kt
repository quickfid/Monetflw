package ru.familybudget.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import ru.familybudget.app.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val version: String,
    val title: String,
    val notes: String,
    val apkUrl: String
)

object AppUpdater {
    private const val RELEASES_API = "https://api.github.com/repos/quickfid/Monetflw/releases/latest"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun currentVersion(context: Context): String {
        return try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: BuildConfig.VERSION_NAME
        } catch (_: Exception) {
            BuildConfig.VERSION_NAME
        }
    }

    /** Удаляет устаревший кеш update.apk из cacheDir. */
    fun cleanupCachedUpdate(context: Context) {
        val dir = File(context.cacheDir, "updates")
        if (!dir.exists()) return
        File(dir, "update.apk").delete()
        File(dir, "update.apk.part").delete()
    }

    fun checkLatest(context: Context): UpdateInfo? {
        cleanupCachedUpdate(context)
        val req = Request.Builder()
            .url(RELEASES_API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "FamilyBudget-Android")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return null

            val json = JSONObject(body)
            val tag = json.optString("tag_name").trim().removePrefix("v").removePrefix("V")
            if (tag.isBlank()) return null

            val installed = currentVersion(context).trim().removePrefix("v").removePrefix("V")
            if (!isNewer(tag, installed)) return null

            val assets = json.optJSONArray("assets") ?: return null
            var apkUrl = ""
            for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                val name = a.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = a.optString("browser_download_url")
                    break
                }
            }
            if (apkUrl.isBlank()) return null
            if (!isTrustedApkUrl(apkUrl)) return null

            val title = json.optString("name").ifBlank { "Версия $tag" }
            val notes = json.optString("body").trim().take(400)
            return UpdateInfo(version = tag, title = title, notes = notes, apkUrl = apkUrl)
        }
    }

    /**
     * Скачивает APK и запускает установщик.
     * Возвращает true, если установщик открыт; false, если нужно выдать разрешение на установку (открыты настройки).
     */
    fun downloadAndInstall(context: Context, apkUrl: String, onProgress: (Int) -> Unit): Boolean {
        require(isTrustedApkUrl(apkUrl)) { "Недоверенный адрес обновления" }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(permIntent) }
            return false
        }

        val req = Request.Builder()
            .url(apkUrl)
            .header("User-Agent", "FamilyBudget-Android")
            .build()

        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val partFile = File(dir, "update.apk.part")
        val outFile = File(dir, "update.apk")

        try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Ошибка загрузки: HTTP ${resp.code}")
                val body = resp.body ?: error("Пустой ответ сервера")
                val total = body.contentLength()
                var readTotal = 0L
                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buf = ByteArray(16 * 1024)
                        var lastPct = -1
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                            readTotal += n
                            if (total > 0) {
                                val pct = ((readTotal * 100) / total).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                    }
                }
                if (readTotal <= 0L || (total > 0L && readTotal != total)) {
                    error("Загрузка прервалась: скачано не полностью")
                }
                onProgress(100)
            }
            if (outFile.exists()) outFile.delete()
            if (!partFile.renameTo(outFile)) error("Не удалось сохранить файл обновления")
        } catch (e: Exception) {
            partFile.delete()
            throw e
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching { context.startActivity(intent) }.isSuccess
        if (!launched) error("Не удалось открыть установщик пакетов")
        return true
    }

    /** Качаем APK только по https с GitHub: обновление не должно уметь вести на сторонний хост. */
    internal fun isTrustedApkUrl(url: String): Boolean {
        val u = url.toHttpUrlOrNull() ?: return false
        return u.isHttps && (u.host == "github.com" || u.host.endsWith(".githubusercontent.com"))
    }

    internal fun isNewer(remote: String, local: String): Boolean {
        val rClean = remote.trim().removePrefix("v").removePrefix("V")
        val lClean = local.trim().removePrefix("v").removePrefix("V")
        val rDash = rClean.indexOf('-')
        val lDash = lClean.indexOf('-')
        val rCore = if (rDash >= 0) rClean.substring(0, rDash) else rClean
        val lCore = if (lDash >= 0) lClean.substring(0, lDash) else lClean
        val rPre = if (rDash >= 0) rClean.substring(rDash + 1) else ""
        val lPre = if (lDash >= 0) lClean.substring(lDash + 1) else ""

        val rNums = rCore.split(".", "_").mapNotNull { it.toIntOrNull() }
        val lNums = lCore.split(".", "_").mapNotNull { it.toIntOrNull() }
        val max = maxOf(rNums.size, lNums.size)
        for (i in 0 until max) {
            val rv = rNums.getOrElse(i) { 0 }
            val lv = lNums.getOrElse(i) { 0 }
            if (rv != lv) return rv > lv
        }
        // Релизная версия (без суффикса) всегда новее пререлизной (-beta, -rc) с тем же номером
        if (rPre.isEmpty() && lPre.isNotEmpty()) return true
        if (rPre.isNotEmpty() && lPre.isEmpty()) return false
        if (rPre == lPre) return false
        val rParts = rPre.split(".", "-", "_")
        val lParts = lPre.split(".", "-", "_")
        val preMax = maxOf(rParts.size, lParts.size)
        for (i in 0 until preMax) {
            val rp = rParts.getOrNull(i) ?: ""
            val lp = lParts.getOrNull(i) ?: ""
            if (rp == lp) continue
            val rn = rp.toIntOrNull()
            val ln = lp.toIntOrNull()
            if (rn != null && ln != null) return rn > ln
            return rp > lp
        }
        return false
    }
}
