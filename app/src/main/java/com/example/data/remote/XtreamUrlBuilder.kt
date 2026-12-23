package com.example.data.remote

import android.net.Uri
import com.example.data.model.LiveStreamFormat
import com.example.data.model.XtreamCredentials
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Validates and builds Xtream Codes API and media playback URLs.
 * Supports both HTTPS (recommended) and HTTP providers while rejecting unsafe schemes.
 */
object XtreamUrlBuilder {

    /**
     * Validates a user-entered Xtream server URL and normalizes it.
     * Supports https:// (preferred default) and http:// (for standard IPTV servers).
     * Rejects disallowed schemes (e.g., javascript:, file:, data:, ftp:).
     */
    fun validateAndNormalizeUrl(rawInput: String): String? {
        val trimmed = rawInput
            .trim()
            .removeSuffix("/player_api.php")
            .removeSuffix("/")
        if (trimmed.isEmpty()) return null

        val withScheme = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> trimmed
            trimmed.contains("://") -> return null
            else -> "https://$trimmed"
        }

        val parsed = runCatching { URI(withScheme) }.getOrNull() ?: return null
        val scheme = parsed.scheme?.lowercase() ?: return null
        if (scheme != "https" && scheme != "http") return null
        val host = parsed.host ?: return null
        if (host.isBlank() || host.contains(" ")) return null

        val isDefaultPort = (scheme == "https" && parsed.port == 443) || (scheme == "http" && parsed.port == 80)
        val portPart = if (parsed.port in 1..65535 && !isDefaultPort) ":${parsed.port}" else ""
        val pathPart = parsed.rawPath
            ?.removeSuffix("/player_api.php")
            ?.trimEnd('/')
            .orEmpty()
        return "$scheme://$host$portPart$pathPart"
    }

    fun normalizeExtension(rawExt: String?, defaultExt: String = "mp4"): String {
        val cleaned = rawExt
            ?.trim()
            ?.removePrefix(".")
            ?.lowercase(Locale.US)
            .orEmpty()
        return if (cleaned.isEmpty() || cleaned == "null") defaultExt else cleaned
    }

    fun normalizeBaseUrl(url: String): String {
        return validateAndNormalizeUrl(url) ?: url.trim().removeSuffix("/")
    }

    fun playerApiUrl(baseUrl: String): String {
        return "${normalizeBaseUrl(baseUrl)}/player_api.php"
    }

    fun sanitizeArtworkUrl(rawUrl: String?): String? {
        if (rawUrl.isNullOrBlank()) return null
        val trimmed = rawUrl.trim()
        if (trimmed.equals("null", ignoreCase = true)) return null
        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return null
        return when (parsed.scheme?.lowercase()) {
            "https", "http" -> trimmed
            else -> null
        }
    }

    fun buildLiveStreamUrl(
        credentials: XtreamCredentials,
        streamId: String,
        format: LiveStreamFormat
    ): String {
        val base = normalizeBaseUrl(credentials.serverUrl)
        val user = Uri.encode(credentials.username)
        val pass = Uri.encode(credentials.password)
        val id = Uri.encode(streamId)
        val ext = Uri.encode(format.extension)
        return "$base/live/$user/$pass/$id.$ext"
    }

    fun buildMovieStreamUrl(
        credentials: XtreamCredentials,
        streamId: String,
        containerExtension: String
    ): String {
        val base = normalizeBaseUrl(credentials.serverUrl)
        val user = Uri.encode(credentials.username)
        val pass = Uri.encode(credentials.password)
        val id = Uri.encode(streamId)
        val ext = Uri.encode(normalizeExtension(containerExtension, "mp4"))
        return "$base/movie/$user/$pass/$id.$ext"
    }

    fun buildEpisodeStreamUrl(
        credentials: XtreamCredentials,
        episodeId: String,
        containerExtension: String
    ): String {
        val base = normalizeBaseUrl(credentials.serverUrl)
        val user = Uri.encode(credentials.username)
        val pass = Uri.encode(credentials.password)
        val id = Uri.encode(episodeId)
        val ext = Uri.encode(normalizeExtension(containerExtension, "mp4"))
        return "$base/series/$user/$pass/$id.$ext"
    }

    /**
     * Generates ordered fallback stream URLs for automatic retry when a provider returns HTTP 404/403/400
     * or uses legacy Xtream URL formats, direct_source URLs, or misreported container extensions.
     */
    fun buildFallbackStreamUrls(
        primaryUrl: String,
        isLive: Boolean,
        directSource: String? = null
    ): List<String> {
        val result = linkedSetOf<String>()
        result.add(primaryUrl)

        sanitizeArtworkUrl(directSource)?.let { result.add(it) }

        // Direct tokenized HLS/M3U8 streams (e.g. built-in 24x7 channels) should not fall back
        // to stripped tokenless Xtream URLs that waste timeout cycles before showing an error.
        if (primaryUrl.contains('?') && primaryUrl == directSource) {
            return result.toList()
        }

        val baseWithoutQuery = primaryUrl.substringBefore('?')
        val lastDot = baseWithoutQuery.lastIndexOf('.')
        val lastSlash = baseWithoutQuery.lastIndexOf('/')
        val prefix = if (lastDot > lastSlash) baseWithoutQuery.substring(0, lastDot) else baseWithoutQuery

        if (isLive) {
            result.add("$prefix.m3u8")
            result.add("$prefix.ts")
            // Legacy Xtream live URLs omit the "/live/" path prefix (e.g. /user/pass/id.ts)
            if (prefix.contains("/live/")) {
                val legacyPrefix = prefix.replaceFirst("/live/", "/")
                result.add("$legacyPrefix.m3u8")
                result.add("$legacyPrefix.ts")
                result.add(legacyPrefix)
            }
        } else {
            listOf("mp4", "mkv", "m3u8", "ts", "avi").forEach { ext ->
                result.add("$prefix.$ext")
            }
            // Some IPTV panels serve serial/VOD streams under /movie/ instead of /series/
            if (prefix.contains("/series/")) {
                val moviePrefix = prefix.replaceFirst("/series/", "/movie/")
                result.add("$moviePrefix.mp4")
                result.add("$moviePrefix.mkv")
                result.add("$moviePrefix.m3u8")
            } else if (prefix.contains("/movie/")) {
                val seriesPrefix = prefix.replaceFirst("/movie/", "/series/")
                result.add("$seriesPrefix.mp4")
                result.add("$seriesPrefix.mkv")
            }
        }

        return result.toList()
    }

    private val catchUpDateFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("yyyy-MM-dd:HH-mm", Locale.US)
    }

    fun buildCatchUpUrl(
        credentials: XtreamCredentials,
        streamId: String,
        startTimestampSec: Long,
        durationMinutes: Int
    ): String {
        val base = normalizeBaseUrl(credentials.serverUrl)
        val user = Uri.encode(credentials.username)
        val pass = Uri.encode(credentials.password)
        val id = Uri.encode(streamId)
        val duration = durationMinutes.coerceAtLeast(1)
        val formattedStart = catchUpDateFmt.get()!!.format(Date(startTimestampSec * 1000L))
        return "$base/timeshift/$user/$pass/$duration/$formattedStart/$id.m3u8"
    }
}
