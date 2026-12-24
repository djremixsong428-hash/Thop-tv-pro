package com.example.data.update

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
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
    val isMandatory: Boolean,
    val fileSizeBytes: Long = 0L,
    val tagName: String = "",
    val htmlUrl: String = "",
    val repoFullName: String = ""
) {
    val isDirectApk: Boolean
        get() = downloadUrl.substringBefore('?').substringBefore('#').endsWith(".apk", ignoreCase = true)

    val formattedFileSize: String
        get() = formatFileSize(fileSizeBytes)

    val displayVersion: String
        get() = when {
            versionName.startsWith("debug-apk-build-", ignoreCase = true) -> {
                val build = versionName.removePrefix("debug-apk-build-").substringBefore('-')
                "Build #$build"
            }
            versionName.startsWith("v", ignoreCase = true) -> versionName
            else -> "v$versionName"
        }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(java.util.Locale.US, "%.2f GB", bytes / gb)
        bytes >= mb -> String.format(java.util.Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(java.util.Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object NotConfigured : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpToDate(
        val currentVersionName: String,
        val latestRelease: AppUpdateInfo? = null
    ) : UpdateCheckState
    data class Available(val info: AppUpdateInfo) : UpdateCheckState
    data class Downloading(
        val info: AppUpdateInfo,
        val progressPercent: Int,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = 0L
    ) : UpdateCheckState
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
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
        if (host.isBlank()) return false
        if (isDisallowedHost(host)) return false
        return true
    }

    private fun isDisallowedHost(host: String): Boolean {
        if (host == "localhost" || host == "127.0.0.1" || host == "::1" || host == "0.0.0.0") return true
        if (host.endsWith(".local") || host.endsWith(".internal")) return true
        if (host.startsWith("169.254.") || host.startsWith("10.") || host.startsWith("192.168.")) return true
        val ipv4Match = IPV4_REGEX.matchEntire(host)
        if (ipv4Match != null) {
            val first = ipv4Match.groupValues[1].toIntOrNull() ?: return true
            val second = ipv4Match.groupValues[2].toIntOrNull() ?: return true
            if (first == 127 || first == 0 || first == 10) return true
            if (first == 172 && second in 16..31) return true
            if (first == 192 && second == 168) return true
            if (first == 169 && second == 254) return true
        }
        return false
    }

    fun extractGitHubRepoFullName(raw: String): String? {
        val trimmed = raw.trim().trimEnd('/')
        if (!isValidHttpsUrl(trimmed)) return null
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
        val host = uri.host?.lowercase().orEmpty()
        val segments = uri.pathSegments.filter { it.isNotBlank() }
        val (owner, repo) = when {
            (host == "github.com" || host == "www.github.com") && segments.size >= 2 -> {
                segments[0] to segments[1].removeSuffix(".git")
            }
            host == "api.github.com" && segments.size >= 3 && segments[0] == "repos" -> {
                segments[1] to segments[2].removeSuffix(".git")
            }
            else -> return null
        }
        return if (GITHUB_OWNER_REGEX.matches(owner) && GITHUB_REPO_REGEX.matches(repo)) {
            "$owner/$repo"
        } else {
            null
        }
    }

    fun buildGitHubRepoWebUrl(feedUrl: String): String? {
        val fullName = extractGitHubRepoFullName(feedUrl) ?: return null
        return "https://github.com/$fullName"
    }

    /**
     * Cleans user-typed GitHub inputs from phones/TV keyboards while keeping
     * non-GitHub custom update manifest URLs strictly HTTPS-only.
     */
    fun normalizeUserRepoInput(raw: String): String {
        val cleaned = raw
            .replace("\u200B", "")
            .replace("\u00A0", " ")
            .trim()
            .trim('"', '\'')
            .trimEnd('/')
        if (cleaned.isEmpty()) return ""
        if (SHORT_GITHUB_REPO_REGEX.matches(cleaned)) {
            val parts = cleaned.split('/')
            val owner = parts[0]
            val repo = parts[1].removeSuffix(".git")
            if (GITHUB_OWNER_REGEX.matches(owner) && GITHUB_REPO_REGEX.matches(repo)) {
                return "https://github.com/$owner/$repo"
            }
        }
        if (cleaned.startsWith("github.com/", ignoreCase = true) ||
            cleaned.startsWith("www.github.com/", ignoreCase = true)
        ) {
            return "https://$cleaned"
        }
        if (cleaned.startsWith("http://github.com/", ignoreCase = true) ||
            cleaned.startsWith("http://www.github.com/", ignoreCase = true)
        ) {
            return "https://" + cleaned.removePrefix("http://").removePrefix("HTTP://")
        }
        return cleaned
    }

    fun normalizeFeedUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty() || !isValidHttpsUrl(trimmed)) return ""
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return trimmed
        val host = uri.host?.lowercase().orEmpty()
        if (host == "github.com" || host == "www.github.com") {
            val segments = uri.pathSegments.filter { it.isNotBlank() }
            if (segments.size >= 2) {
                val owner = segments[0]
                val repo = segments[1].removeSuffix(".git")
                // Keep direct /releases/latest/download/*.json asset URLs untouched
                val isDownloadAsset = segments.contains("download") && trimmed.endsWith(".json", ignoreCase = true)
                if (!isDownloadAsset) {
                    if (!GITHUB_OWNER_REGEX.matches(owner) || !GITHUB_REPO_REGEX.matches(repo)) {
                        return ""
                    }
                    return "https://api.github.com/repos/$owner/$repo/releases/latest"
                }
            } else {
                return ""
            }
        }
        return trimmed
    }

    fun buildDirectApkDownloadUrl(feedUrl: String): String? {
        val fullName = extractGitHubRepoFullName(feedUrl) ?: return null
        return "https://github.com/$fullName/releases/latest/download/$DEFAULT_RELEASE_APK_ASSET"
    }

    suspend fun checkForUpdate(feedUrl: String): UpdateCheckState = withContext(Dispatchers.IO) {
        val cleanUrl = normalizeFeedUrl(feedUrl)
        if (feedUrl.trim().isEmpty()) return@withContext UpdateCheckState.NotConfigured
        if (cleanUrl.isEmpty() || !isValidHttpsUrl(cleanUrl)) {
            return@withContext UpdateCheckState.Error("Update URL must be a valid HTTPS GitHub repo link (https://github.com/OWNER/REPO) or version.json URL.")
        }

        val repoFullName = extractGitHubRepoFullName(cleanUrl).orEmpty()
        try {
            val isGitHubApi = cleanUrl.startsWith("https://api.github.com/", ignoreCase = true)
            val request = Request.Builder()
                .url(cleanUrl)
                .header(
                    "Accept",
                    if (isGitHubApi) "application/vnd.github+json" else "application/json"
                )
                .header("User-Agent", "ThopTV-Android-Updater/${BuildConfig.VERSION_NAME}")
                .header("Cache-Control", "no-cache")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    if (response.code == 404 && isGitHubApi && repoFullName.isNotBlank()) {
                        val fallbackRelease = fetchNewestReleaseFromList(repoFullName)
                        if (fallbackRelease != null) {
                            return@withContext if (isNewerUpdate(fallbackRelease)) {
                                UpdateCheckState.Available(fallbackRelease)
                            } else {
                                UpdateCheckState.UpToDate(BuildConfig.VERSION_NAME, latestRelease = fallbackRelease)
                            }
                        }
                    }
                    val hint = when (response.code) {
                        404 -> if (isGitHubApi) {
                            verifyGitHubRepoExistsMessage(repoFullName)
                        } else {
                            "Update file not found (HTTP 404)."
                        }
                        403 -> if (isGitHubApi) "GitHub API rate limit reached or repository is private. Try again later or make the repository public." else "Access denied (HTTP 403)."
                        else -> "Update server returned HTTP ${response.code}."
                    }
                    return@withContext UpdateCheckState.Error(hint)
                }
                val body = response.body ?: return@withContext UpdateCheckState.Error("Empty response from update server.")
                if (body.contentLength() > MAX_JSON_BYTES) {
                    return@withContext UpdateCheckState.Error("Update manifest is too large.")
                }
                val rawJson = body.string()
                if (rawJson.length > MAX_JSON_BYTES) {
                    return@withContext UpdateCheckState.Error("Update manifest is too large.")
                }
                val parsed = parseUpdateJson(rawJson, repoFullName)
                    ?: return@withContext UpdateCheckState.Error(
                        if (isGitHubApi) "Latest GitHub Release has no HTTPS .apk file attached yet."
                        else "Invalid update JSON format or non-HTTPS download URL."
                    )

                if (isNewerUpdate(parsed)) {
                    UpdateCheckState.Available(parsed)
                } else {
                    UpdateCheckState.UpToDate(BuildConfig.VERSION_NAME, latestRelease = parsed)
                }
            }
        } catch (_: IOException) {
            UpdateCheckState.Error("Could not reach GitHub/update server. Check your internet connection.")
        } catch (_: Throwable) {
            UpdateCheckState.Error("Unable to check for updates right now.")
        }
    }

    private fun fetchNewestReleaseFromList(repoFullName: String): AppUpdateInfo? {
        return runCatching {
            val req = Request.Builder()
                .url("https://api.github.com/repos/$repoFullName/releases?per_page=10")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "ThopTV-Android-Updater/${BuildConfig.VERSION_NAME}")
                .header("Cache-Control", "no-cache")
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                if (body.length > MAX_JSON_BYTES * 2) return null
                parseGitHubReleaseListJson(body, repoFullName)
            }
        }.getOrNull()
    }

    internal fun parseGitHubReleaseListJson(rawJson: String, repoFullName: String = ""): AppUpdateInfo? = runCatching {
        val array = org.json.JSONArray(rawJson)
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (obj.optBoolean("draft", false)) continue
            val parsed = parseGitHubReleaseJson(obj, repoFullName)
            if (parsed != null) return@runCatching parsed
        }
        null
    }.getOrNull()

    private fun verifyGitHubRepoExistsMessage(repoFullName: String): String {
        if (repoFullName.isBlank()) {
            return "No published GitHub Release found yet. Publish a Release APK first."
        }
        return runCatching {
            val req = Request.Builder()
                .url("https://api.github.com/repos/$repoFullName")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "ThopTV-Android-Updater/${BuildConfig.VERSION_NAME}")
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    "Connected to $repoFullName, but no Release APK is published yet. Push to main so GitHub Actions builds it."
                } else if (resp.code == 404) {
                    "GitHub repository '$repoFullName' was not found or is private. Make sure the repository is Public and check the spelling."
                } else {
                    "No published GitHub Release found for $repoFullName yet (HTTP ${resp.code})."
                }
            }
        }.getOrDefault("No published GitHub Release found yet. Publish a Release APK first.")
    }

    internal fun isNewerUpdate(info: AppUpdateInfo): Boolean {
        if (info.versionCode > 0) {
            return info.versionCode > BuildConfig.VERSION_CODE
        }
        return compareVersionNames(info.versionName, BuildConfig.VERSION_NAME) > 0
    }

    suspend fun downloadAndVerifyApk(
        info: AppUpdateInfo,
        onProgress: (progressPercent: Int, downloadedBytes: Long, totalBytes: Long) -> Unit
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
        val safeVersionKey = info.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "latest" }
        val targetFile = File(updatesDir, "thop-tv-update-${safeVersionKey}-c${info.versionCode}.apk")
        val tempFile = File(updatesDir, "${targetFile.name}.part")

        runCatching {
            val request = Request.Builder()
                .url(info.downloadUrl)
                .header("Accept", "application/vnd.android.package-archive,application/octet-stream,*/*")
                .header("User-Agent", "ThopTV-Android-Updater/${BuildConfig.VERSION_NAME}")
                .build()

            val digest = MessageDigest.getInstance("SHA-256")
            var finalTotalBytes = info.fileSizeBytes
            var downloadedBytes = 0L
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val hint = when (response.code) {
                        404 -> "APK file is not available yet (HTTP 404). Publish a Release APK on GitHub first."
                        403 -> "Download blocked (HTTP 403). Make sure the GitHub Release is public."
                        else -> "Download failed (HTTP ${response.code})."
                    }
                    throw IOException(hint)
                }
                val body = response.body ?: throw IOException("Empty APK download response.")
                val contentLength = body.contentLength()
                val totalBytes = if (contentLength > 0L) contentLength else info.fileSizeBytes
                finalTotalBytes = totalBytes
                if (totalBytes > MAX_APK_BYTES) {
                    throw IOException("Update file exceeds maximum allowed size.")
                }

                var lastReportedPercent = -1
                var lastReportedTimeMs = 0L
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
                            val nowMs = System.currentTimeMillis()
                            if (totalBytes > 0L) {
                                val pct = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastReportedPercent && (nowMs - lastReportedTimeMs >= 100L || pct == 100)) {
                                    lastReportedPercent = pct
                                    lastReportedTimeMs = nowMs
                                    onProgress(pct, downloadedBytes, totalBytes)
                                }
                            } else if (nowMs - lastReportedTimeMs >= 250L) {
                                lastReportedTimeMs = nowMs
                                onProgress(0, downloadedBytes, 0L)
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

            onProgress(100, downloadedBytes, maxOf(finalTotalBytes, downloadedBytes))
            targetFile
        }.onFailure {
            runCatching { tempFile.delete() }
        }
    }

    internal fun validateApkFile(apkFile: File): String? {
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

        val archiveInfo = queryArchiveInfoWithSigning(apkFile)
            ?: return "APK file could not be parsed. Re-upload a valid signed APK and try again."

        if (archiveInfo.packageName != context.packageName) {
            return "This APK belongs to a different app (${archiveInfo.packageName}) and cannot update Thop TV."
        }

        val candidateVersionCode = packageVersionCode(archiveInfo)
        val installedVersionCode = BuildConfig.VERSION_CODE.toLong()
        if (isVersionDowngrade(installedVersionCode, candidateVersionCode)) {
            return "Cannot downgrade from versionCode $installedVersionCode to $candidateVersionCode. Build a newer version on GitHub first."
        }

        val installedDigests = getInstalledSigningCertDigests()
        val candidateDigests = getArchiveSigningCertDigests(apkFile, archiveInfo)
        if (!hasMatchingSigningCertificate(installedDigests, candidateDigests)) {
            return "Signing key mismatch: this APK was signed with a different key than your installed Thop TV app, so Android cannot update it in-place. Add DEBUG_KEYSTORE_BASE64 in GitHub Repo Secrets for future in-place updates, or uninstall the old Thop TV once to install this build."
        }
        return null
    }

    private fun packageVersionCode(info: android.content.pm.PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }

    internal fun isVersionDowngrade(installedVersionCode: Long, candidateVersionCode: Long): Boolean {
        return installedVersionCode > 0L && candidateVersionCode > 0L && candidateVersionCode < installedVersionCode
    }

    private fun queryArchiveInfoWithSigning(apkFile: File): android.content.pm.PackageInfo? {
        val primaryFlag = signingQueryFlags()
        val primary = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(primaryFlag.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, primaryFlag)
            }
        }.getOrNull()
        if (primary != null) return primary
        @Suppress("DEPRECATION")
        return runCatching {
            context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNATURES)
        }.getOrNull()
    }

    private fun signingQueryFlags(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
    }

    private fun getInstalledSigningCertDigests(): Set<String> {
        val primaryInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(signingQueryFlags().toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, signingQueryFlags())
            }
        }.getOrNull()
        val fromPrimary = primaryInfo?.let(::extractSigningCertDigests).orEmpty()
        if (fromPrimary.isNotEmpty()) return fromPrimary

        // Fallback for OEM Android builds where GET_SIGNING_CERTIFICATES returns empty
        @Suppress("DEPRECATION")
        val legacyInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNATURES.toLong())
                )
            } else {
                context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull()
        return legacyInfo?.let(::extractLegacySigningCertDigests).orEmpty()
    }

    private fun getArchiveSigningCertDigests(
        apkFile: File,
        archiveInfo: android.content.pm.PackageInfo
    ): Set<String> {
        val fromPrimary = extractSigningCertDigests(archiveInfo)
        if (fromPrimary.isNotEmpty()) return fromPrimary

        // Fallback for OEM Android builds where getPackageArchiveInfo omits signingInfo
        @Suppress("DEPRECATION")
        val legacyInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNATURES.toLong())
                )
            } else {
                context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull()
        return legacyInfo?.let(::extractLegacySigningCertDigests).orEmpty()
    }

    private fun extractSigningCertDigests(packageInfo: android.content.pm.PackageInfo): Set<String> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = packageInfo.signingInfo
            if (signingInfo != null) {
                val raw = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory?.takeIf { it.isNotEmpty() }
                        ?: signingInfo.apkContentsSigners
                }
                val hashed = hashSignatures(raw)
                if (hashed.isNotEmpty()) return hashed
            }
        }
        return extractLegacySigningCertDigests(packageInfo)
    }

    private fun extractLegacySigningCertDigests(packageInfo: android.content.pm.PackageInfo): Set<String> {
        @Suppress("DEPRECATION")
        return hashSignatures(packageInfo.signatures)
    }

    private fun hashSignatures(rawSignatures: Array<android.content.pm.Signature>?): Set<String> {
        if (rawSignatures.isNullOrEmpty()) return emptySet()
        return rawSignatures.mapNotNull { signature ->
            runCatching {
                MessageDigest.getInstance("SHA-256")
                    .digest(signature.toByteArray())
                    .joinToString("") { "%02x".format(it) }
            }.getOrNull()
        }.toSet()
    }

    internal fun hasMatchingSigningCertificate(
        installedDigests: Set<String>,
        candidateDigests: Set<String>
    ): Boolean {
        if (installedDigests.isEmpty() || candidateDigests.isEmpty()) return true
        return installedDigests.any { it in candidateDigests }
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

    fun copyUrlToClipboard(url: String, label: String = "APK Download Link"): Boolean {
        if (!isValidHttpsUrl(url)) return false
        return runCatching {
            val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return false
            clipboard.setPrimaryClip(ClipData.newPlainText(label, url))
            true
        }.getOrDefault(false)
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
            putExtra(EXTRA_OPEN_UPDATE_DIALOG, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            UPDATE_NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val metaParts = buildList {
            if (info.formattedFileSize.isNotBlank()) add(info.formattedFileSize)
            if (info.publishedAt.isNotBlank()) add(info.publishedAt)
        }
        val summaryPrefix = if (metaParts.isNotEmpty()) "${metaParts.joinToString(" • ")} — " else ""
        val contentText = summaryPrefix + info.releaseNotes.ifBlank { "Tap to view details and download APK." }

        val notification = NotificationCompat.Builder(context, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_thop)
            .setContentTitle("${context.getString(R.string.app_name)} v${info.versionName} Available")
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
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

    internal fun parseUpdateJson(rawJson: String, repoFullName: String = ""): AppUpdateInfo? = runCatching {
        val obj = JSONObject(rawJson)
        // Native GitHub Releases API payload detection (no custom manifest required)
        if (obj.has("tag_name") && obj.has("assets")) {
            return@runCatching parseGitHubReleaseJson(obj, repoFullName)
        }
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

        val sizeBytes = obj.optLong("fileSizeBytes", obj.optLong("sizeBytes", obj.optLong("fileSize", 0L)))
            .coerceAtLeast(0L)
        val rawHtmlUrl = obj.optString("releasePageUrl", obj.optString("htmlUrl", "")).trim()
        val safeHtmlUrl = if (isValidHttpsUrl(rawHtmlUrl)) rawHtmlUrl else ""

        AppUpdateInfo(
            versionCode = versionCode,
            versionName = versionName,
            title = obj.optString("title", "Thop TV v$versionName").trim(),
            releaseNotes = obj.optString("releaseNotes", "")
                .ifBlank { obj.optString("release_notes", "") }
                .ifBlank { obj.optString("updateMessage", "") }
                .trim(),
            publishedAt = obj.optString("publishedAt", obj.optString("published_at", "")).take(10).trim(),
            downloadUrl = downloadUrl,
            sha256Hex = obj.optString("sha256", obj.optString("sha256Hex", "")).trim(),
            isMandatory = obj.optBoolean("forceUpdate", obj.optBoolean("mandatory", false)),
            fileSizeBytes = sizeBytes,
            tagName = obj.optString("tagName", "v$versionName").trim(),
            htmlUrl = safeHtmlUrl,
            repoFullName = repoFullName.ifBlank { extractGitHubRepoFullName(downloadUrl).orEmpty() }
        )
    }.getOrNull()

    private fun parseGitHubReleaseJson(obj: JSONObject, repoFullName: String): AppUpdateInfo? {
        val rawTag = obj.optString("tag_name", "").trim()
        val versionName = rawTag.removePrefix("v").removePrefix("V").trim()
        if (versionName.isEmpty()) return null

        val assets = obj.optJSONArray("assets") ?: return null
        var bestApkUrl = ""
        var bestSha256 = ""
        var bestSizeBytes = 0L
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name", "")
            val url = asset.optString("browser_download_url", "").trim()
            if (!name.endsWith(".apk", ignoreCase = true) || !isValidHttpsUrl(url)) continue
            val rawDigest = asset.optString("digest", "").trim()
            val sha = if (rawDigest.startsWith("sha256:", ignoreCase = true)) {
                rawDigest.substringAfter(':').trim()
            } else ""
            val sizeBytes = asset.optLong("size", 0L).coerceAtLeast(0L)
            if (name.equals(DEFAULT_RELEASE_APK_ASSET, ignoreCase = true)) {
                bestApkUrl = url
                bestSha256 = sha
                bestSizeBytes = sizeBytes
                break
            }
            if (bestApkUrl.isEmpty() || name.contains("release", ignoreCase = true)) {
                bestApkUrl = url
                bestSha256 = sha
                bestSizeBytes = sizeBytes
            }
        }
        if (bestApkUrl.isEmpty()) return null

        val body = obj.optString("body", "").trim()
        val codeFromBody = VERSION_CODE_REGEX.find(body)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        val publishedDate = obj.optString("published_at", "").take(10)
        val rawHtmlUrl = obj.optString("html_url", "").trim()
        val safeHtmlUrl = if (isValidHttpsUrl(rawHtmlUrl)) rawHtmlUrl else ""

        return AppUpdateInfo(
            versionCode = codeFromBody,
            versionName = versionName,
            title = obj.optString("name", "Thop TV v$versionName").ifBlank { "Thop TV v$versionName" }.trim(),
            releaseNotes = body.take(MAX_RELEASE_NOTES_CHARS),
            publishedAt = publishedDate,
            downloadUrl = bestApkUrl,
            sha256Hex = bestSha256,
            isMandatory = false,
            fileSizeBytes = bestSizeBytes,
            tagName = rawTag,
            htmlUrl = safeHtmlUrl,
            repoFullName = repoFullName.ifBlank { extractGitHubRepoFullName(bestApkUrl).orEmpty() }
        )
    }

    internal fun compareVersionNames(candidate: String, current: String): Int {
        val left = candidate.removePrefix("v").removePrefix("V")
            .substringBefore('-')
            .split('.')
            .map { it.toIntOrNull() ?: 0 }
        val right = current.removePrefix("v").removePrefix("V")
            .substringBefore('-')
            .split('.')
            .map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(left.size, right.size)
        for (i in 0 until maxLen) {
            val l = left.getOrElse(i) { 0 }
            val r = right.getOrElse(i) { 0 }
            if (l != r) return l.compareTo(r)
        }
        return 0
    }

    companion object {
        const val EXTRA_OPEN_UPDATE_DIALOG = "extra_open_update_dialog"
        const val DEFAULT_GITHUB_RELEASES_API_URL = "https://api.github.com/repos/djremixsong428-hash/Thop-tv-pro/releases/latest"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        private const val DEFAULT_RELEASE_APK_ASSET = "thop-tv-release.apk"
        private const val UPDATE_CHANNEL_ID = "thop_tv_updates"
        private const val UPDATE_NOTIFICATION_ID = 4041
        private const val MAX_JSON_BYTES = 128 * 1024L
        private const val MAX_APK_BYTES = 150L * 1024L * 1024L
        private const val MIN_FREE_STORAGE_BYTES = 80L * 1024L * 1024L
        private const val MAX_RELEASE_NOTES_CHARS = 1200
        private val VERSION_CODE_REGEX = Regex("versionCode[`\\s:=]+(\\d+)", RegexOption.IGNORE_CASE)
        private val GITHUB_OWNER_REGEX = Regex("^[A-Za-z0-9](?:[A-Za-z0-9-]{0,38})$")
        private val GITHUB_REPO_REGEX = Regex("^[A-Za-z0-9._-]{1,100}$")
        private val SHORT_GITHUB_REPO_REGEX = Regex("^[A-Za-z0-9-]+/[A-Za-z0-9._-]+(?:\\.git)?$")
        private val IPV4_REGEX = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")
    }
}
