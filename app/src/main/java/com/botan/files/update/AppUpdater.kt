package com.botan.files.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.botan.files.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String?,
    val releaseNotes: String
)

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult
    data class Available(val info: UpdateInfo) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

sealed interface DownloadResult {
    data class Success(val apkFile: File) : DownloadResult
    data class Error(val message: String) : DownloadResult
}

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class Available(val info: UpdateInfo) : UpdateUiState
    data class Downloading(
        val info: UpdateInfo,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateUiState {
        val progress: Float?
            get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
    }
    data class NeedsInstallPermission(val info: UpdateInfo, val apkFile: File) : UpdateUiState
    data class UpToDate(val versionName: String) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

/**
 * Pure JSON/version parsing and comparison logic for unit tests (no Android dependency).
 */
object UpdateParser {

    fun parseUpdateJson(json: String): UpdateInfo? {
        return try {
            val obj = JSONObject(json)
            val versionCode = obj.optInt("versionCode", 0)
            val versionName = obj.optString("versionName", "").trim()
            val apkUrl = obj.optString("apkUrl", "").trim()
            val sha256 = obj.optString("sha256", "").trim().ifBlank { null }
            val releaseNotes = obj.optString("releaseNotes", "").trim()
            if (versionName.isBlank() || apkUrl.isBlank()) return null
            UpdateInfo(
                versionCode = versionCode,
                versionName = versionName,
                apkUrl = apkUrl,
                sha256 = sha256,
                releaseNotes = releaseNotes
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun parseGithubReleaseJson(json: String): UpdateInfo? {
        return try {
            val obj = JSONObject(json)
            val tag = obj.optString("tag_name", "").trim()
            val versionName = tag.removePrefix("v").removePrefix("V").trim()
            val body = obj.optString("body", "").trim()
            val assets = obj.optJSONArray("assets") ?: return null
            var apkUrl = ""
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val url = asset.optString("browser_download_url", "")
                if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                    apkUrl = url
                    break
                }
            }
            if (versionName.isBlank() || apkUrl.isBlank()) return null
            val vcMatch = Regex("""versionCode\s*[:=]\s*(\d+)""", RegexOption.IGNORE_CASE).find(body)
            val versionCode = vcMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            val shaMatch = Regex("""sha256\s*[:=]\s*([0-9a-fA-F]{64})""", RegexOption.IGNORE_CASE).find(body)
            val sha256 = shaMatch?.groupValues?.getOrNull(1)?.lowercase()
            UpdateInfo(
                versionCode = versionCode,
                versionName = versionName,
                apkUrl = apkUrl,
                sha256 = sha256,
                releaseNotes = body
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun isUpdateAvailable(
        remote: UpdateInfo,
        currentVersionCode: Int,
        currentVersionName: String
    ): Boolean {
        if (remote.versionCode > 0 && currentVersionCode > 0) {
            return remote.versionCode > currentVersionCode
        }
        return compareSemver(remote.versionName, currentVersionName) > 0
    }

    fun compareSemver(a: String, b: String): Int {
        val pa = a.removePrefix("v").removePrefix("V").split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val pb = b.removePrefix("v").removePrefix("V").split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val len = maxOf(pa.size, pb.size)
        for (i in 0 until len) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}

object AppUpdater {
    const val PRIMARY_UPDATE_URL = "https://raw.githubusercontent.com/StartStatic1/botan-files/main/update.json"
    const val FALLBACK_RELEASE_URL = "https://api.github.com/repos/StartStatic1/botan-files/releases/latest"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val PROVIDER_AUTHORITY = "com.botan.files.provider"

    suspend fun checkForUpdate(
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val primaryBody = runCatching { fetchText(PRIMARY_UPDATE_URL) }.getOrNull()
        val parsedPrimary = primaryBody?.let { UpdateParser.parseUpdateJson(it) }
        val info = parsedPrimary ?: run {
            val fallbackBody = runCatching { fetchText(FALLBACK_RELEASE_URL) }.getOrNull()
            fallbackBody?.let { UpdateParser.parseGithubReleaseJson(it) }
        }

        if (info == null) {
            return@withContext UpdateCheckResult.Error(
                "Não foi possível verificar atualizações. Confira sua conexão com a internet."
            )
        }

        if (UpdateParser.isUpdateAvailable(info, currentVersionCode, currentVersionName)) {
            UpdateCheckResult.Available(info)
        } else {
            UpdateCheckResult.UpToDate
        }
    }

    suspend fun downloadApk(
        context: Context,
        info: UpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): DownloadResult = withContext(Dispatchers.IO) {
        try {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Clean previous APK files
            updatesDir.listFiles()?.forEach { runCatching { it.delete() } }

            val safeName = "BotanFiles-v${info.versionName.replace(Regex("[^0-9A-Za-z._-]"), "_")}.apk"
            val tmpFile = File(updatesDir, "$safeName.tmp")
            val finalFile = File(updatesDir, safeName)

            val conn = openConnectionFollowingRedirects(info.apkUrl)
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    return@withContext DownloadResult.Error("Erro ao baixar atualização (HTTP $code).")
                }
                val totalBytes = conn.contentLengthLong
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                var lastReportTime = 0L

                BufferedInputStream(conn.inputStream).use { input ->
                    FileOutputStream(tmpFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportTime >= 100L || (totalBytes > 0 && downloaded >= totalBytes)) {
                                lastReportTime = now
                                onProgress(downloaded, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }

                onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded)

                if (!info.sha256.isNullOrBlank()) {
                    val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!actualSha.equals(info.sha256.trim(), ignoreCase = true)) {
                        runCatching { tmpFile.delete() }
                        return@withContext DownloadResult.Error(
                            "Arquivo baixado não passou na verificação de segurança (SHA-256)."
                        )
                    }
                }

                if (finalFile.exists()) finalFile.delete()
                if (!tmpFile.renameTo(finalFile)) {
                    tmpFile.copyTo(finalFile, overwrite = true)
                    runCatching { tmpFile.delete() }
                }
                DownloadResult.Success(finalFile)
            } finally {
                conn.disconnect()
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (t: Throwable) {
            DownloadResult.Error(t.message ?: "Falha ao baixar o arquivo de atualização.")
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openUnknownAppSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(context, PROVIDER_AUTHORITY, apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun fetchText(url: String): String {
        val conn = openConnectionFollowingRedirects(url)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun openConnectionFollowingRedirects(startUrl: String, maxRedirects: Int = 5): HttpURLConnection {
        var currentUrl = startUrl
        repeat(maxRedirects) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "BotanFiles/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "application/json, */*")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Redirect sem Location")
                currentUrl = URL(URL(currentUrl), loc).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Muitos redirecionamentos")
    }
}
