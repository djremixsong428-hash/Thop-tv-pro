package com.example.data.remote

import com.example.data.model.StalkerEndpointConfig
import com.example.data.model.StalkerVodItem
import com.example.data.model.StalkerVodResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Stalker Portal (Ministra / MAG) VOD API repository.
 * Performs standard handshake authentication using the user's authorized MAC address.
 * Never bypasses portal authentication or hardcodes credentials.
 */
class StalkerVodRepository(
    private val okHttpClient: OkHttpClient
) {
    suspend fun fetchVodPage(
        rawEndpointUrl: String,
        rawMacAddress: String,
        existingToken: String = "",
        pageOverride: Int? = null
    ): StalkerVodResult = withContext(Dispatchers.IO) {
        val config = parseEndpointUrl(rawEndpointUrl)
            ?: return@withContext StalkerVodResult.NetworkError(
                "Enter a valid http:// or https:// Stalker Portal URL."
            )

        val mac = normalizeMac(rawMacAddress)
            ?: return@withContext StalkerVodResult.AuthError(
                "Enter a valid registered MAC address (example: 00:1A:79:XX:XX:XX)."
            )

        val targetPage = (pageOverride ?: config.page).coerceAtLeast(1)
        val cookieHeader = buildCookieHeader(mac)
        val refererHeader = "${config.portalBaseUrl}/c/"

        // Step 1: Obtain or reuse handshake token
        var token = existingToken.trim()
        if (token.isEmpty()) {
            val handshakeResult = performHandshake(config, cookieHeader, refererHeader)
            when (handshakeResult) {
                is HandshakeResult.Ok -> token = handshakeResult.token
                is HandshakeResult.AuthRejected -> return@withContext StalkerVodResult.AuthError(handshakeResult.message)
                is HandshakeResult.Failed -> return@withContext StalkerVodResult.NetworkError(handshakeResult.message)
            }
        }

        // Step 2: Request ordered VOD list using the exact query parameters
        val listResult = executeVodListRequest(
            config = config,
            page = targetPage,
            token = token,
            cookieHeader = cookieHeader,
            refererHeader = refererHeader
        )

        // If a cached token expired, retry handshake once cleanly
        if (listResult is StalkerVodResult.AuthError && existingToken.isNotBlank()) {
            val retryHandshake = performHandshake(config, cookieHeader, refererHeader)
            return@withContext when (retryHandshake) {
                is HandshakeResult.Ok -> executeVodListRequest(
                    config = config,
                    page = targetPage,
                    token = retryHandshake.token,
                    cookieHeader = cookieHeader,
                    refererHeader = refererHeader
                )
                is HandshakeResult.AuthRejected -> StalkerVodResult.AuthError(retryHandshake.message)
                is HandshakeResult.Failed -> StalkerVodResult.NetworkError(retryHandshake.message)
            }
        }

        listResult
    }

    suspend fun resolveStreamUrl(
        rawEndpointUrl: String,
        rawMacAddress: String,
        token: String,
        cmd: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmedCmd = cmd.trim()
        if (trimmedCmd.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("This item has no stream command."))
        }
        val directCandidate = stripCmdPrefix(trimmedCmd)
        if (isDirectHttpStream(directCandidate) && !trimmedCmd.contains("/media/", ignoreCase = true)) {
            return@withContext Result.success(directCandidate)
        }

        val config = parseEndpointUrl(rawEndpointUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid Stalker Portal URL."))
        val mac = normalizeMac(rawMacAddress)
            ?: return@withContext Result.failure(IllegalArgumentException("Valid MAC address required."))
        if (token.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Portal session expired. Reconnect first."))
        }

        val url = config.apiUrl.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("type", "vod")
            ?.addQueryParameter("action", "create_link")
            ?.addQueryParameter("cmd", trimmedCmd)
            ?.addQueryParameter("series", "")
            ?.addQueryParameter("forced_storage", "0")
            ?.addQueryParameter("disable_ad", "0")
            ?.addQueryParameter("download", "0")
            ?.addQueryParameter("JsHttpRequest", "1-xml")
            ?.build()
            ?: return@withContext Result.failure(IllegalArgumentException("Could not build create_link URL."))

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", DEFAULT_USER_AGENT)
            .header("X-User-Agent", DEFAULT_X_USER_AGENT)
            .header("Cookie", buildCookieHeader(mac))
            .header("Referer", "${config.portalBaseUrl}/c/")
            .header("Authorization", "Bearer $token")
            .get()
            .build()

        runCatching {
            okHttpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("Server returned HTTP ${response.code}.")
                }
                val authError = extractAuthorizationError(body)
                if (authError != null) {
                    throw IllegalStateException(authError)
                }
                parseCreateLinkResponse(body)
                    ?: throw IOException("Portal did not return a playable stream URL.")
            }
        }
    }

    private sealed class HandshakeResult {
        data class Ok(val token: String) : HandshakeResult()
        data class AuthRejected(val message: String) : HandshakeResult()
        data class Failed(val message: String) : HandshakeResult()
    }

    private fun performHandshake(
        config: StalkerEndpointConfig,
        cookieHeader: String,
        refererHeader: String
    ): HandshakeResult {
        val url = config.apiUrl.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("type", "stb")
            ?.addQueryParameter("action", "handshake")
            ?.addQueryParameter("token", "")
            ?.addQueryParameter("JsHttpRequest", "1-xml")
            ?.build()
            ?: return HandshakeResult.Failed("Could not build handshake URL.")

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", DEFAULT_USER_AGENT)
            .header("X-User-Agent", DEFAULT_X_USER_AGENT)
            .header("Cookie", cookieHeader)
            .header("Referer", refererHeader)
            .get()
            .build()

        return try {
            okHttpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.code == 401 || response.code == 403) {
                    return HandshakeResult.AuthRejected(
                        "Authorization failed (HTTP ${response.code}). Check that your MAC address is registered on this portal."
                    )
                }
                if (!response.isSuccessful) {
                    return HandshakeResult.Failed("Portal returned HTTP ${response.code}.")
                }
                val authError = extractAuthorizationError(body)
                if (authError != null) {
                    return HandshakeResult.AuthRejected(authError)
                }
                val token = parseHandshakeToken(body)
                if (token.isNullOrBlank()) {
                    HandshakeResult.AuthRejected(
                        "Authorization failed. Server did not issue a session token for this MAC address."
                    )
                } else {
                    HandshakeResult.Ok(token)
                }
            }
        } catch (e: IOException) {
            HandshakeResult.Failed("Unable to reach portal: ${e.message ?: "network error"}")
        }
    }

    private fun executeVodListRequest(
        config: StalkerEndpointConfig,
        page: Int,
        token: String,
        cookieHeader: String,
        refererHeader: String
    ): StalkerVodResult {
        val urlBuilder = config.apiUrl.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("type", "vod")
            ?.addQueryParameter("action", "get_ordered_list")
            ?.addQueryParameter("category", config.category.ifBlank { "*" })
            ?.addQueryParameter("p", page.toString())
            ?.addQueryParameter("sortby", config.sortBy.ifBlank { "added" })
            ?.addQueryParameter("JsHttpRequest", "1-xml")
            ?: return StalkerVodResult.NetworkError("Invalid Stalker API URL.")

        if (config.movieId.isNotBlank()) {
            urlBuilder.addQueryParameter("movie_id", config.movieId)
        }
        if (config.seasonId.isNotBlank()) {
            urlBuilder.addQueryParameter("season_id", config.seasonId)
        }

        val request = Request.Builder()
            .url(urlBuilder.build())
            .header("User-Agent", DEFAULT_USER_AGENT)
            .header("X-User-Agent", DEFAULT_X_USER_AGENT)
            .header("Cookie", cookieHeader)
            .header("Referer", refererHeader)
            .header("Authorization", "Bearer $token")
            .get()
            .build()

        return try {
            okHttpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.code == 401 || response.code == 403) {
                    return StalkerVodResult.AuthError(
                        "Authorization failed (HTTP ${response.code}). Your MAC address may be unregistered or expired."
                    )
                }
                if (!response.isSuccessful) {
                    return StalkerVodResult.NetworkError("Portal returned HTTP ${response.code}.")
                }
                val authError = extractAuthorizationError(body)
                if (authError != null) {
                    return StalkerVodResult.AuthError(authError)
                }
                val parsed = parseVodListResponse(body, config.portalBaseUrl, page)
                StalkerVodResult.Success(
                    items = parsed.items,
                    totalItems = parsed.totalItems,
                    page = page,
                    maxPageItems = parsed.maxPageItems,
                    token = token
                )
            }
        } catch (e: IOException) {
            StalkerVodResult.NetworkError("Connection failed: ${e.message ?: "network error"}")
        }
    }

    data class ParsedVodPage(
        val items: List<StalkerVodItem>,
        val totalItems: Int,
        val maxPageItems: Int
    )

    companion object {
        const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (QtEmbedded; U; Linux; C) AppleWebKit/533.3 (KHTML, like Gecko) MAG200 stbapp ver: 2 rev: 250 Safari/533.3"
        const val DEFAULT_X_USER_AGENT = "Model: MAG250; Link: WiFi"

        fun buildCookieHeader(normalizedMac: String): String {
            val encodedMac = URLEncoder.encode(normalizedMac, StandardCharsets.UTF_8.name())
            return "mac=$encodedMac; stb_lang=en; timezone=UTC"
        }

        fun normalizeMac(raw: String): String? {
            val cleaned = raw.trim().replace(":", "").replace("-", "").replace(" ", "").uppercase()
            if (cleaned.length != 12) return null
            if (!cleaned.all { it in '0'..'9' || it in 'A'..'F' }) return null
            return cleaned.chunked(2).joinToString(":")
        }

        fun parseEndpointUrl(rawUrl: String): StalkerEndpointConfig? {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return null
            val httpUrl = trimmed.toHttpUrlOrNull() ?: return null
            if (httpUrl.scheme != "http" && httpUrl.scheme != "https") return null
            if (httpUrl.host.isBlank()) return null

            val encodedPath = httpUrl.encodedPath
            val origin = buildString {
                append(httpUrl.scheme).append("://").append(httpUrl.host)
                val defaultPort = if (httpUrl.scheme == "https") 443 else 80
                if (httpUrl.port != defaultPort) {
                    append(':').append(httpUrl.port)
                }
            }

            val lowerPath = encodedPath.lowercase()
            val (portalBaseUrl, apiUrl) = when {
                lowerPath.contains("/server/load.php") -> {
                    val basePath = encodedPath.substringBefore("/server/load.php").trimEnd('/')
                    "$origin$basePath" to "$origin$basePath/server/load.php"
                }
                lowerPath.contains("/portal.php") -> {
                    val basePath = encodedPath.substringBefore("/portal.php").trimEnd('/')
                    "$origin$basePath" to "$origin$basePath/portal.php"
                }
                lowerPath.endsWith("/c") || lowerPath.endsWith("/c/") -> {
                    val basePath = encodedPath.substringBeforeLast("/c").trimEnd('/')
                    "$origin$basePath" to "$origin$basePath/server/load.php"
                }
                else -> {
                    val basePath = encodedPath.trimEnd('/')
                    "$origin$basePath" to "$origin$basePath/server/load.php"
                }
            }

            val category = httpUrl.queryParameter("category").orEmpty().ifBlank { "*" }
            val movieId = httpUrl.queryParameter("movie_id").orEmpty()
            val seasonId = httpUrl.queryParameter("season_id").orEmpty()
            val page = httpUrl.queryParameter("p")?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            val sortBy = httpUrl.queryParameter("sortby").orEmpty().ifBlank { "added" }

            return StalkerEndpointConfig(
                rawUrl = trimmed,
                apiUrl = apiUrl,
                portalBaseUrl = portalBaseUrl,
                category = category,
                movieId = movieId,
                seasonId = seasonId,
                page = page,
                sortBy = sortBy
            )
        }

        fun extractAuthorizationError(body: String): String? {
            val trimmed = body.trim()
            if (trimmed.isEmpty()) return null

            if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
                val json = runCatching { JSONObject(trimmed) }.getOrNull()
                if (json != null) {
                    val jsObj = json.optJSONObject("js")
                    val candidates = listOf(
                        json.optString("error"),
                        json.optString("msg"),
                        json.optString("message"),
                        jsObj?.optString("error").orEmpty(),
                        jsObj?.optString("msg").orEmpty(),
                        jsObj?.optString("message").orEmpty()
                    ).filter { it.isNotBlank() }
                    for (candidate in candidates) {
                        val lower = candidate.lowercase()
                        if (lower.contains("authorization failed") ||
                            lower.contains("access denied") ||
                            lower.contains("invalid mac") ||
                            lower.contains("not registered") ||
                            lower.contains("blocked") ||
                            lower.contains("expired")
                        ) {
                            return candidate
                        }
                    }
                    // Stalker sometimes returns {"js":{"status":0,"msg":"..."}}
                    if (jsObj != null && jsObj.has("status") && jsObj.optInt("status", 1) == 0) {
                        val msg = jsObj.optString("msg").ifBlank { "Authorization failed." }
                        return msg
                    }
                    return null
                }
            }

            val lower = trimmed.lowercase()
            return when {
                lower.contains("authorization failed") -> "Authorization failed. Check that your MAC address is registered on this portal."
                lower.contains("access denied") -> "Access denied by portal. Verify your MAC address and subscription status."
                lower.contains("invalid mac") -> "Invalid MAC address reported by portal."
                lower.contains("device is blocked") -> "This MAC address is blocked by the portal."
                else -> null
            }
        }

        fun parseHandshakeToken(body: String): String? {
            val json = runCatching { JSONObject(body.trim()) }.getOrNull() ?: return null
            val js = json.optJSONObject("js") ?: return null
            val token = js.optString("token").trim()
            return token.takeIf { it.isNotEmpty() }
        }

        fun parseVodListResponse(
            body: String,
            portalBaseUrl: String,
            fallbackPage: Int
        ): ParsedVodPage {
            val json = runCatching { JSONObject(body.trim()) }.getOrNull()
                ?: return ParsedVodPage(emptyList(), 0, 14)

            val dataArray: JSONArray?
            val totalItems: Int
            val maxPageItems: Int

            val jsObj = json.optJSONObject("js")
            if (jsObj != null) {
                dataArray = jsObj.optJSONArray("data")
                totalItems = jsObj.optInt("total_items", dataArray?.length() ?: 0)
                maxPageItems = jsObj.optInt("max_page_items", 14).coerceAtLeast(1)
            } else {
                dataArray = json.optJSONArray("js")
                totalItems = dataArray?.length() ?: 0
                maxPageItems = 14
            }

            if (dataArray == null) return ParsedVodPage(emptyList(), totalItems, maxPageItems)

            val items = ArrayList<StalkerVodItem>(dataArray.length())
            for (i in 0 until dataArray.length()) {
                val obj = dataArray.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { "${fallbackPage}_$i" }
                val title = obj.optString("name")
                    .ifBlank { obj.optString("o_name") }
                    .ifBlank { "Untitled #$id" }
                val rawPoster = obj.optString("screenshot_uri")
                    .ifBlank { obj.optString("pic") }
                    .ifBlank { obj.optString("logo") }
                val posterUrl = when {
                    rawPoster.isBlank() -> null
                    rawPoster.startsWith("http://", ignoreCase = true) ||
                        rawPoster.startsWith("https://", ignoreCase = true) -> rawPoster
                    rawPoster.startsWith("/") -> "$portalBaseUrl$rawPoster"
                    else -> "$portalBaseUrl/$rawPoster"
                }
                val isSeries = obj.optInt("is_series", 0) == 1 ||
                    obj.optString("is_series") == "1" ||
                    obj.optString("is_season") == "1"

                items.add(
                    StalkerVodItem(
                        id = id,
                        title = title,
                        posterUrl = posterUrl,
                        year = obj.optString("year"),
                        rating = obj.optString("rating_imdb").ifBlank { obj.optString("rating_kinopoisk") },
                        description = obj.optString("description"),
                        cmd = obj.optString("cmd"),
                        isSeries = isSeries,
                        movieId = obj.optString("movie_id").ifBlank { id },
                        seasonId = obj.optString("season_id")
                    )
                )
            }
            return ParsedVodPage(items = items, totalItems = totalItems, maxPageItems = maxPageItems)
        }

        fun parseCreateLinkResponse(body: String): String? {
            val json = runCatching { JSONObject(body.trim()) }.getOrNull() ?: return null
            val rawCmd = json.optJSONObject("js")?.optString("cmd").orEmpty().trim()
            val cleaned = stripCmdPrefix(rawCmd)
            return cleaned.takeIf { isDirectHttpStream(it) }
        }

        fun stripCmdPrefix(cmd: String): String {
            var value = cmd.trim()
            val prefixes = listOf("ffmpeg ", "ffrt ", "ffrt2 ", "ffrt3 ", "auto ")
            for (prefix in prefixes) {
                if (value.startsWith(prefix, ignoreCase = true)) {
                    value = value.substring(prefix.length).trim()
                }
            }
            return value
        }

        private fun isDirectHttpStream(value: String): Boolean =
            value.startsWith("http://", ignoreCase = true) ||
                value.startsWith("https://", ignoreCase = true)
    }
}
