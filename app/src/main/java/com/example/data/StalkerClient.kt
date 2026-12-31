package com.example.data

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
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
import java.util.concurrent.TimeUnit

@Immutable
data class StalkerGenre(
    val id: String,
    val title: String,
    val alias: String = ""
)

@Immutable
data class StalkerChannel(
    val id: String,
    val number: Int,
    val name: String,
    val shortLogo: String,
    val genreId: String,
    val genreTitle: String,
    val cmd: String,
    val logoUrl: String?,
    val badgeColors: List<Color>
)

data class StalkerCatalog(
    val token: String,
    val genres: List<StalkerGenre>,
    val channels: List<StalkerChannel>
)

/**
 * Stalker Portal (Ministra / MAG) Live TV client.
 *
 * Authentication flow:
 * 1. handshake() -> Bearer token
 * 2. getProfile(token) -> validates device/profile on portal
 * 3. getGenres(token) -> channel categories
 * 4. getAllChannels(token) -> channel list (no create_link calls during browse)
 * 5. createLink(cmd, token) -> called ONLY when the user explicitly clicks a channel / Watch Live
 */
class StalkerClient(
    val rawBaseUrl: String = DEFAULT_BASE_URL,
    val macAddress: String = DEFAULT_MAC_ADDRESS,
    private val okHttpClient: OkHttpClient = defaultOkHttpClient()
) {
    val baseUrl: String = normalizeStalkerUrl(rawBaseUrl)
    val portalOriginBase: String = derivePortalOriginBase(baseUrl)
    val normalizedMac: String = normalizeMacAddress(macAddress)
    val cookieHeader: String = buildCookieHeader(normalizedMac)
    val refererHeader: String = "$portalOriginBase/c/"

    @Volatile
    private var cachedToken: String = ""

    /**
     * Full catalog bootstrap: handshake -> get_profile -> get_genres -> get_all_channels.
     * Deliberately never invokes create_link.
     */
    suspend fun fetchCatalog(forceHandshake: Boolean = false): Result<StalkerCatalog> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = if (!forceHandshake && cachedToken.isNotBlank()) {
                    cachedToken
                } else {
                    handshake().getOrThrow().also { cachedToken = it }
                }

                // Best-effort profile check (some portals require get_profile before get_all_channels)
                val profileRes = getProfile(token)
                val activeToken = if (profileRes.isFailure && !forceHandshake) {
                    handshake().getOrThrow().also { cachedToken = it }.also { refreshed ->
                        getProfile(refreshed)
                    }
                } else {
                    token
                }

                val genres = getGenres(activeToken).getOrDefault(emptyList())
                val genresById = genres.associate { it.id to it.title }
                val channels = getAllChannels(activeToken, genresById).getOrThrow()

                StalkerCatalog(
                    token = activeToken,
                    genres = genres,
                    channels = channels
                )
            }
        }

    /** Step 1: type=stb&action=handshake */
    suspend fun handshake(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val url = baseUrl.toHttpUrlOrNull()?.newBuilder()
                ?.addQueryParameter("type", "stb")
                ?.addQueryParameter("action", "handshake")
                ?.addQueryParameter("token", "")
                ?.addQueryParameter("JsHttpRequest", "1-xml")
                ?.build()
                ?: throw IllegalArgumentException("Invalid Stalker Portal URL: $baseUrl")

            val request = baseRequestBuilder(url.toString(), token = null).build()
            okHttpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                checkHttpResponse(response.code, body)
                extractAuthError(body)?.let { throw IllegalStateException(it) }
                parseHandshakeToken(body)
                    ?: throw IllegalStateException("Portal did not return a handshake token for MAC $normalizedMac.")
            }.also { cachedToken = it }
        }
    }

    /** Step 2: type=stb&action=get_profile */
    suspend fun getProfile(token: String): Result<JSONObject> = withContext(Dispatchers.IO) {
        runCatching {
            val url = baseUrl.toHttpUrlOrNull()?.newBuilder()
                ?.addQueryParameter("type", "stb")
                ?.addQueryParameter("action", "get_profile")
                ?.addQueryParameter("hd", "1")
                ?.addQueryParameter("auth_second_step", "1")
                ?.addQueryParameter("JsHttpRequest", "1-xml")
                ?.build()
                ?: throw IllegalArgumentException("Invalid Stalker Portal URL: $baseUrl")

            val request = baseRequestBuilder(url.toString(), token = token).build()
            okHttpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                checkHttpResponse(response.code, body)
                extractAuthError(body)?.let { throw IllegalStateException(it) }
                JSONObject(body.trim()).optJSONObject("js") ?: JSONObject()
            }
        }
    }

    /** Step 3: type=itv&action=get_genres */
    suspend fun getGenres(token: String): Result<List<StalkerGenre>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = baseUrl.toHttpUrlOrNull()?.newBuilder()
                ?.addQueryParameter("type", "itv")
                ?.addQueryParameter("action", "get_genres")
                ?.addQueryParameter("JsHttpRequest", "1-xml")
                ?.build()
                ?: throw IllegalArgumentException("Invalid Stalker Portal URL: $baseUrl")

            val request = baseRequestBuilder(url.toString(), token = token).build()
            okHttpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                checkHttpResponse(response.code, body)
                extractAuthError(body)?.let { throw IllegalStateException(it) }
                parseGenresResponse(body)
            }
        }
    }

    /** Step 4: type=itv&action=get_all_channels */
    suspend fun getAllChannels(
        token: String,
        genresById: Map<String, String> = emptyMap()
    ): Result<List<StalkerChannel>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = baseUrl.toHttpUrlOrNull()?.newBuilder()
                ?.addQueryParameter("type", "itv")
                ?.addQueryParameter("action", "get_all_channels")
                ?.addQueryParameter("force_ch_link_check", "")
                ?.addQueryParameter("JsHttpRequest", "1-xml")
                ?.build()
                ?: throw IllegalArgumentException("Invalid Stalker Portal URL: $baseUrl")

            val request = baseRequestBuilder(url.toString(), token = token).build()
            okHttpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                checkHttpResponse(response.code, body)
                extractAuthError(body)?.let { throw IllegalStateException(it) }
                parseChannelsResponse(body, portalOriginBase, genresById)
            }
        }
    }

    /**
     * Step 5: type=itv&action=create_link
     * ONLY call this when the user explicitly clicks a channel or Watch Live.
     */
    suspend fun createLink(
        cmd: String,
        token: String = cachedToken
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmedCmd = cmd.trim()
        if (trimmedCmd.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Channel stream command is empty."))
        }

        // If cmd is already a direct non-tokenized http(s) URL without localhost/stalker placeholder
        val strippedDirect = stripCmdPrefix(trimmedCmd)
        if (isDirectPlayableUrl(strippedDirect) && !strippedDirect.contains("localhost", ignoreCase = true)) {
            return@withContext Result.success(strippedDirect)
        }

        val activeToken = token.ifBlank { cachedToken }
        val firstAttempt = executeCreateLink(trimmedCmd, activeToken)
        if (firstAttempt.isSuccess) return@withContext firstAttempt

        // Retry once with a fresh handshake token if the cached session expired
        val refreshed = handshake().getOrElse { return@withContext firstAttempt }
        executeCreateLink(trimmedCmd, refreshed)
    }

    private fun executeCreateLink(cmd: String, token: String): Result<String> = runCatching {
        if (token.isBlank()) {
            throw IllegalStateException("Session token missing. Refresh portal connection first.")
        }
        val url = baseUrl.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("type", "itv")
            ?.addQueryParameter("action", "create_link")
            ?.addQueryParameter("cmd", cmd)
            ?.addQueryParameter("series", "")
            ?.addQueryParameter("forced_storage", "0")
            ?.addQueryParameter("disable_ad", "0")
            ?.addQueryParameter("download", "0")
            ?.addQueryParameter("JsHttpRequest", "1-xml")
            ?.build()
            ?: throw IllegalArgumentException("Could not build create_link URL.")

        val request = baseRequestBuilder(url.toString(), token = token).build()
        okHttpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            checkHttpResponse(response.code, body)
            extractAuthError(body)?.let { throw IllegalStateException(it) }
            parseCreateLinkUrl(body)
                ?: throw IOException("Portal did not return a playable stream URL.")
        }
    }

    fun playerHeaders(): Map<String, String> = buildMap {
        put("User-Agent", DEFAULT_USER_AGENT)
        put("X-User-Agent", DEFAULT_X_USER_AGENT)
        put("Cookie", cookieHeader)
        put("Referer", refererHeader)
        if (cachedToken.isNotBlank()) {
            put("Authorization", "Bearer $cachedToken")
        }
    }

    private fun baseRequestBuilder(url: String, token: String?): Request.Builder {
        return Request.Builder()
            .url(url)
            .header("User-Agent", DEFAULT_USER_AGENT)
            .header("X-User-Agent", DEFAULT_X_USER_AGENT)
            .header("Cookie", cookieHeader)
            .header("Referer", refererHeader)
            .apply {
                if (!token.isNullOrBlank()) {
                    header("Authorization", "Bearer $token")
                }
            }
            .get()
    }

    private fun checkHttpResponse(code: Int, body: String) {
        if (code == 401 || code == 403) {
            throw IllegalStateException(
                "Authorization failed (HTTP $code). Verify MAC $normalizedMac is registered on the portal."
            )
        }
        if (code !in 200..299) {
            throw IOException("Portal returned HTTP $code.")
        }
        if (body.isBlank()) {
            throw IOException("Portal returned an empty response.")
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "http://new.dittotvv.cc/stalker_portal/server/load.php"
        const val DEFAULT_MAC_ADDRESS = "00:1A:79:00:2F:AE"
        const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (QtEmbedded; U; Linux; C) AppleWebKit/533.3 (KHTML, like Gecko) MAG200 stbapp ver: 2 rev: 250 Safari/533.3"
        const val DEFAULT_X_USER_AGENT = "Model: MAG250; Link: WiFi"

        private val BadgePalettes = listOf(
            listOf(Color(0xFFFF8C00), Color(0xFFE52D27)),
            listOf(Color(0xFF4A00E0), Color(0xFF8E2DE2)),
            listOf(Color(0xFFD31027), Color(0xFFEA384D)),
            listOf(Color(0xFF11998E), Color(0xFF38EF7D)),
            listOf(Color(0xFF2193B0), Color(0xFF6DD5ED)),
            listOf(Color(0xFFCC2B5E), Color(0xFF753A88)),
            listOf(Color(0xFF0052D4), Color(0xFF4364F7))
        )

        /**
         * Normalizes any Stalker Portal URL so "/c/" (or "/c") converts cleanly to "/server/load.php".
         */
        fun normalizeStalkerUrl(rawUrl: String): String {
            val trimmed = rawUrl.trim().substringBefore("?")
            if (trimmed.isEmpty()) return DEFAULT_BASE_URL

            val withScheme = if (
                trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "http://$trimmed"
            }

            val withoutTrailingSlash = withScheme.trimEnd('/')
            return when {
                withoutTrailingSlash.endsWith("/server/load.php", ignoreCase = true) ->
                    withoutTrailingSlash
                withoutTrailingSlash.contains("/server/load.php", ignoreCase = true) ->
                    withoutTrailingSlash.substringBefore("/server/load.php") + "/server/load.php"
                withoutTrailingSlash.endsWith("/c", ignoreCase = true) ->
                    withoutTrailingSlash.dropLast(2).trimEnd('/') + "/server/load.php"
                withoutTrailingSlash.contains("/c/", ignoreCase = true) ->
                    withoutTrailingSlash.substringBefore("/c/") + "/server/load.php"
                withoutTrailingSlash.endsWith("/portal.php", ignoreCase = true) ->
                    withoutTrailingSlash
                else -> "$withoutTrailingSlash/server/load.php"
            }
        }

        fun derivePortalOriginBase(normalizedLoadPhpUrl: String): String {
            return when {
                normalizedLoadPhpUrl.contains("/server/load.php", ignoreCase = true) ->
                    normalizedLoadPhpUrl.substringBefore("/server/load.php").trimEnd('/')
                normalizedLoadPhpUrl.contains("/portal.php", ignoreCase = true) ->
                    normalizedLoadPhpUrl.substringBefore("/portal.php").trimEnd('/')
                else -> normalizedLoadPhpUrl.trimEnd('/')
            }
        }

        fun normalizeMacAddress(raw: String): String {
            val hex = raw.trim().replace(":", "").replace("-", "").replace(" ", "").uppercase()
            return if (hex.length == 12 && hex.all { it in '0'..'9' || it in 'A'..'F' }) {
                hex.chunked(2).joinToString(":")
            } else {
                raw.trim().uppercase()
            }
        }

        fun buildCookieHeader(normalizedMac: String): String {
            val encodedMac = URLEncoder.encode(normalizedMac, StandardCharsets.UTF_8.name())
            return "mac=$encodedMac; stb_lang=en; timezone=UTC"
        }

        fun parseHandshakeToken(body: String): String? {
            val json = runCatching { JSONObject(body.trim()) }.getOrNull() ?: return null
            val token = json.optJSONObject("js")?.optString("token")?.trim().orEmpty()
            return token.takeIf { it.isNotEmpty() }
        }

        fun parseGenresResponse(body: String): List<StalkerGenre> {
            val json = runCatching { JSONObject(body.trim()) }.getOrNull() ?: return emptyList()
            val array = json.optJSONArray("js") ?: return emptyList()
            val genres = ArrayList<StalkerGenre>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val title = obj.optString("title").trim()
                if (id.isBlank() || title.isBlank() || id == "*") continue
                genres.add(
                    StalkerGenre(
                        id = id,
                        title = title,
                        alias = obj.optString("alias").trim()
                    )
                )
            }
            return genres
        }

        fun parseChannelsResponse(
            body: String,
            portalOriginBase: String,
            genresById: Map<String, String> = emptyMap()
        ): List<StalkerChannel> {
            val json = runCatching { JSONObject(body.trim()) }.getOrNull() ?: return emptyList()
            val jsObj = json.optJSONObject("js")
            val array: JSONArray = jsObj?.optJSONArray("data")
                ?: json.optJSONArray("js")
                ?: return emptyList()

            val channels = ArrayList<StalkerChannel>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { "${i + 1}" }
                val number = obj.optString("number").toIntOrNull()
                    ?: obj.optInt("number", i + 1).takeIf { it > 0 }
                    ?: (i + 1)
                val name = obj.optString("name").trim().ifBlank { "Channel $number" }
                val genreId = obj.optString("tv_genre_id").trim()
                val genreTitle = genresById[genreId].orEmpty()
                    .ifBlank { obj.optString("genre_title").trim() }
                    .ifBlank { "Live TV" }
                val cmd = obj.optString("cmd").trim()
                val rawLogo = obj.optString("logo").trim()
                val logoUrl = when {
                    rawLogo.isBlank() -> null
                    rawLogo.startsWith("http://", ignoreCase = true) ||
                        rawLogo.startsWith("https://", ignoreCase = true) -> rawLogo
                    rawLogo.startsWith("/") -> "$portalOriginBase$rawLogo"
                    else -> "$portalOriginBase/stalker_portal/misc/logos/320/$rawLogo"
                }
                channels.add(
                    StalkerChannel(
                        id = id,
                        number = number,
                        name = name,
                        shortLogo = buildShortLogo(name),
                        genreId = genreId,
                        genreTitle = genreTitle,
                        cmd = cmd,
                        logoUrl = logoUrl,
                        badgeColors = BadgePalettes[i % BadgePalettes.size]
                    )
                )
            }
            return channels.sortedBy { it.number }
        }

        fun parseCreateLinkUrl(body: String): String? {
            val json = runCatching { JSONObject(body.trim()) }.getOrNull() ?: return null
            val rawCmd = json.optJSONObject("js")?.optString("cmd").orEmpty().trim()
            val cleaned = stripCmdPrefix(rawCmd)
            return cleaned.takeIf { isDirectPlayableUrl(it) }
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

        fun extractAuthError(body: String): String? {
            val trimmed = body.trim()
            if (trimmed.startsWith("{")) {
                val json = runCatching { JSONObject(trimmed) }.getOrNull()
                val jsObj = json?.optJSONObject("js")
                val candidates = listOfNotNull(
                    json?.optString("error"),
                    json?.optString("msg"),
                    jsObj?.optString("error"),
                    jsObj?.optString("msg")
                ).filter { it.isNotBlank() }
                for (c in candidates) {
                    val lower = c.lowercase()
                    if (lower.contains("authorization failed") ||
                        lower.contains("access denied") ||
                        lower.contains("invalid mac") ||
                        lower.contains("not registered") ||
                        lower.contains("blocked") ||
                        lower.contains("expired")
                    ) {
                        return c
                    }
                }
            }
            val lower = trimmed.lowercase()
            return when {
                lower.contains("authorization failed") -> "Authorization failed. Verify your MAC address is registered."
                lower.contains("access denied") -> "Access denied by portal."
                else -> null
            }
        }

        private fun isDirectPlayableUrl(value: String): Boolean =
            value.startsWith("http://", ignoreCase = true) ||
                value.startsWith("https://", ignoreCase = true)

        private fun buildShortLogo(name: String): String {
            val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            return when {
                words.isEmpty() -> "TV"
                words.size == 1 -> words.first().take(6).uppercase()
                else -> words.take(2).joinToString("") { it.take(3) }.take(6).uppercase()
            }
        }

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}
