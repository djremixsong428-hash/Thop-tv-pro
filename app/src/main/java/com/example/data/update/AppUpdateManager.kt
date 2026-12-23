package com.example.data.update

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

@Immutable
data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val publishedAt: String,
    val downloadUrl: String,
    val sha256Hex: String,
    val isMandatory: Boolean
) {
    val isDirectApk: Boolean
        get() = downloadUrl.substringBefore('?').substringBefore('#').endsWith(".apk", ignoreCase = true)
}

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object NotConfigured : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpToDate(val currentVersionName: String) : UpdateCheckState
    data class Available(val info: AppUpdateInfo) : UpdateCheckState
    data class Downloading(val info: AppUpdateInfo, val progressPercent: Int) : UpdateCheckState
    data class ReadyToInstall(val info: AppUpdateInfo, val apkFile: File) : UpdateCheckState
    data class Error(val message: String, val info: AppUpdateInfo? = null) : UpdateCheckState
}

/**
 * Cloud-based HTTPS version checker & safe in-place APK updater.
 * Enforces HTTPS-only endpoints, optional SHA-256 checksum verification,
 * least-privilege FileProvider URI grants, and Android 8+ install permission checks.
 * Preserves all Room data, DataStore preferences, and Keystore credentials on upgrade.
 */
class AppUpdateManager(
    private val context: Context,
    private val okHttpClient: OkHttpClient
) {

    fun defaultFeedUrlFromSecrets(): String {
        val raw = BuildConfig.APP_UPDATE_JSON_URL.trim()
        return if (raw.isEmpty() || raw == "MY_APP_UPDATE_JSON_URL" || !isValidHttpsUrl(raw)) "" else raw
    }

    fun isValidHttpsUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) return false
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
        return uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
    }

    suspend fun checkForUpdate(feedUrl: String): UpdateCheckState = withContext(Dispatchers.IO) {
        val cleanUrl = feedUrl.trim()
        if (cleanUrl.isEmpty()) return@withContext UpdateCheckState.NotConfigured
        if (!isValidHttpsUrl(cleanUrl)) {
            return@withContext UpdateCheckState.Error("Update feed URL must use a valid HTTPS address.")
        }

        try {
            val request = Request.Builder()
                .url(cleanUrl)
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckState.Error("Update server returned HTTP ${response.code}.")
                }
                val body = response.body ?: return@withContext UpdateCheckState.Error("Empty response from update server.")
                if (body.contentLength() > MAX_JSON_BYTES) {
                    return@withContext UpdateCheckState.Error("Update manifest is too large.")
                }
                val rawJson = body.string()
                if (rawJson.length > MAX_JSON_BYTES) {
                    return@withContext UpdateCheckState.Error("Update manifest is too large.")
                }
                val parsed = parseUpdateJson(rawJson)
                    ?: return@withContext UpdateCheckState.Error("Invalid update JSON format or non-HTTPS download URL.")

                if (parsed.versionCode > BuildConfig.VERSION_CODE) {
                    UpdateCheckState.Available(parsed)
                } else {
                    UpdateCheckState.UpToDate(BuildConfig.VERSION_NAME)
                }
            }
        } catch (e: IOException) {
            UpdateCheckState.Error("Could not reach update server. Check your internet connection.")
        } catch (_: Throwable) {
            UpdateCheckState.Error("Unable to check for updates right now.")
        }
    }

    suspend fun downloadAndVerifyApk(
        info: AppUpdateInfo,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!isValidHttpsUrl(info.downloadUrl)) {
            return@withContext Result.failure(IllegalArgumentException("Only HTTPS APK downloads are allowed."))
        }
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean stale APKs from previous checks to free Fire TV Stick Lite storage
        updatesDir.listFiles()?.forEach { file ->
            if (!file.name.endsWith("-v${info.versionCode}.apk")) {
                runCatching { file.delete() }
            }
        }
        val usableBytes = runCatching { updatesDir.usableSpace }.getOrDefault(Long.MAX_VALUE)
        if (usableBytes in 1L until MIN_FREE_STORAGE_BYTES) {
            return@withContext Result.failure(
                IOException("Not enough free storage on this device to download the update. Free up at least 80 MB and try again.")
            )
        }
        val targetFile = File(updatesDir, "thop-tv-update-v${info.versionCode}.apk")
        val tempFile = File(updatesDir, "thop-tv-update-v${info.versionCode}.apk.part")

        runCatching {
            val request = Request.Builder()
                .url(info.downloadUrl)
                .header("Accept", "application/vnd.android.package-archive,application/octet-stream,*/*")
                .build()

            val digest = MessageDigest.getInstance("SHA-256")
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Download failed (HTTP ${response.code}).")
                }
                val body = response.body ?: throw IOException("Empty APK download response.")
                val totalBytes = body.contentLength()
                if (totalBytes > MAX_APK_BYTES) {
                    throw IOException("Update file exceeds maximum allowed size.")
                }

                var downloadedBytes = 0L
                var lastReportedPercent = -1
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            downloadedBytes += read
                            if (downloadedBytes > MAX_APK_BYTES) {
                                throw IOException("Update file exceeded maximum allowed size.")
                            }
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            if (totalBytes > 0L) {
                                val pct = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastReportedPercent) {
                                    lastReportedPercent = pct
                                    onProgress(pct)
                                }
                            }
                        }
                    }
                }
            }

            if (info.sha256Hex.isNotBlank()) {
                val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
                val expectedHash = info.sha256Hex.replace(":", "").trim().lowercase()
                if (actualHash != expectedHash) {
                    tempFile.delete()
                    throw SecurityException("Security check failed: downloaded APK checksum does not match.")
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            // Validate downloaded file is a real APK archive (not an HTML redirect/error page)
            validateApkFile(targetFile)?.let { validationError ->
                runCatching { targetFile.delete() }
                throw IOException(validationError)
            }

            onProgress(100)
            targetFile
        }.onFailure {
            runCatching { tempFile.delete() }
        }
    }

    private fun validateApkFile(apkFile: File): String? {
        if (!apkFile.exists() || apkFile.length() < 4096L) {
            return "Downloaded file is incomplete or empty. Check your HTTPS APK link."
        }
        // Check ZIP/APK magic header (PK\x03\x04)
        val header = ByteArray(4)
        val read = runCatching {
            apkFile.inputStream().use { it.read(header) }
        }.getOrDefault(0)
        val isZip = read == 4 &&
            header[0] == 0x50.toByte() &&
            header[1] == 0x4B.toByte() &&
            header[2] == 0x03.toByte() &&
            header[3] == 0x04.toByte()
        if (!isZip) {
            return "Downloaded file is not a valid APK. Make sure downloadUrl points directly to the .apk file (not a web page)."
        }

        val archiveInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
            }
        }.getOrNull() ?: return "APK file could not be parsed. Re-upload a valid signed APK and try again."

        if (archiveInfo.packageName != context.packageName) {
            return "This APK belongs to a different app (${archiveInfo.packageName}) and cannot update Thop TV."
        }
        return null
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(true)
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(hostContext: Context = context): Boolean {
        val launcher = hostContext
        val addNewTask = launcher !is Activity
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                add(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    )
                )
                add(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES))
            }
            add(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}")
                )
            )
            add(Intent(Settings.ACTION_SECURITY_SETTINGS))
            add(Intent(Settings.ACTION_SETTINGS))
        }
        for (intent in candidates) {
            if (addNewTask) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val opened = runCatching {
                launcher.startActivity(intent)
                true
            }.getOrDefault(false)
            if (opened) return true
        }
        return false
    }

    fun launchApkInstaller(apkFile: File, hostContext: Context = context): Boolean {
        if (!apkFile.exists()) return false
        val launcher = hostContext
        val addNewTask = launcher !is Activity
        val uri = runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
        }.getOrNull() ?: return false

        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME_TYPE)
            clipData = ClipData.newRawUri("Thop TV Update", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (addNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        // Explicitly grant temporary read permission to every resolved installer (crucial for Fire OS / Fire Stick Lite)
        grantUriToHandlers(viewIntent, uri)
        if (runCatching { launcher.startActivity(viewIntent); true }.getOrDefault(false)) {
            return true
        }

        // Fallback: ACTION_INSTALL_PACKAGE works reliably on Fire OS 6/7/8 when ACTION_VIEW fails
        @Suppress("DEPRECATION")
        val installIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
            data = uri
            clipData = ClipData.newRawUri("Thop TV Update", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (addNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        grantUriToHandlers(installIntent, uri)
        if (runCatching { launcher.startActivity(installIntent); true }.getOrDefault(false)) {
            return true
        }

        // Final fallback: system chooser
        val chooser = Intent.createChooser(viewIntent, "Install Thop TV Update").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (addNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { launcher.startActivity(chooser); true }.getOrDefault(false)
    }

    private fun grantUriToHandlers(intent: Intent, uri: Uri) {
        runCatching {
            val matches = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            for (info in matches) {
                val pkg = info.activityInfo?.packageName ?: continue
                context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    fun openExternalUpdateUrl(url: String, hostContext: Context = context): Boolean {
        if (!isValidHttpsUrl(url)) return false
        val launcher = hostContext
        val addNewTask = launcher !is Activity
        val parsed = Uri.parse(url)
        val viewIntent = Intent(Intent.ACTION_VIEW, parsed).apply {
            if (addNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { launcher.startActivity(viewIntent); true }.getOrDefault(false)) {
            return true
        }
        // Fallback for Amazon Fire TV Stick Lite (Silk Browser)
        val silkIntent = Intent(Intent.ACTION_VIEW, parsed).apply {
            setPackage("com.amazon.cloud9")
            if (addNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { launcher.startActivity(silkIntent); true }.getOrDefault(false)
    }

    fun postUpdateNotification(info: AppUpdateInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureNotificationChannel()

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            UPDATE_NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_thop)
            .setContentTitle("${context.getString(R.string.app_name)} v${info.versionName} Available")
            .setContentText(info.releaseNotes.ifBlank { "Tap to view update details and install safely." })
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(info.releaseNotes.ifBlank { "A newer version of Thop TV is ready to install." })
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(UPDATE_NOTIFICATION_ID, notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                UPDATE_CHANNEL_ID,
                context.getString(R.string.update_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.update_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun parseUpdateJson(rawJson: String): AppUpdateInfo? = runCatching {
        val obj = JSONObject(rawJson)
        val versionCode = obj.optInt("versionCode", obj.optInt("version_code", 0))
        val versionName = obj.optString("versionName", "")
            .ifBlank { obj.optString("version_name", "") }
            .ifBlank { obj.optString("latestVersion", "") }
            .trim()
        val downloadUrl = obj.optString("apkUrl", "")
            .ifBlank { obj.optString("downloadUrl", "") }
            .ifBlank { obj.optString("storeUrl", "") }
            .trim()

        if (versionCode <= 0 || versionName.isEmpty() || !isValidHttpsUrl(downloadUrl)) {
            return null
        }

        AppUpdateInfo(
            versionCode = versionCode,
            versionName = versionName,
            title = obj.optString("title", "Thop TV v$versionName").trim(),
            releaseNotes = obj.optString("releaseNotes", "")
                .ifBlank { obj.optString("release_notes", "") }
                .ifBlank { obj.optString("updateMessage", "") }
                .trim(),
            publishedAt = obj.optString("publishedAt", obj.optString("published_at", "")).trim(),
            downloadUrl = downloadUrl,
            sha256Hex = obj.optString("sha256", obj.optString("sha256Hex", "")).trim(),
            isMandatory = obj.optBoolean("forceUpdate", obj.optBoolean("mandatory", false))
        )
    }.getOrNull()

    private companion object {
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        const val UPDATE_CHANNEL_ID = "thop_tv_updates"
        const val UPDATE_NOTIFICATION_ID = 4041
        const val MAX_JSON_BYTES = 128 * 1024L
        const val MAX_APK_BYTES = 150L * 1024L * 1024L
        const val MIN_FREE_STORAGE_BYTES = 80L * 1024L * 1024L
    }
}
