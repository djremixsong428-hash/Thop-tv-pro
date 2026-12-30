package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.data.model.Category
import com.example.data.model.ContentType
import com.example.data.model.LiveChannel
import com.example.data.model.StalkerCatalogResult
import com.example.data.model.StalkerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Standard client for user-configured Stalker Portal (Ministra) IPTV middleware servers.
 * Performs standard handshake -> get_genres -> get_all_channels -> create_link calls
 * using the user's own Portal URL and MAC address. Does not hardcode credentials,
 * bypass access controls, or send spoofed hardware serials/device signatures.
 */
/** Raised when a Stalker/Ministra portal explicitly rejects MAC or account authorization. */
class StalkerAuthException(message: String) : IOException(message)

class StalkerPortalRepository(
    context: Context,
    baseOkHttpClient: OkHttpClient
) {
    private val cacheFile = File(context.cacheDir, CACHE_FILE_NAME)
    private val requestMutex = Mutex()
    private val httpClient: OkHttpClient = baseOkHttpClient.newBuilder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    @Volatile
    private var activeToken: String? = null

    @Volatile
    private var activeEndpoint: String? = null

    @Volatile
    private var activeConfig: StalkerConfig? = null

    @Volatile
    private var memoryCache: CachedCatalog? = null

    private data class CachedCatalog(
        val portalUrl: String,
        val fetchedAtMs: Long,
        val result: StalkerCatalogResult
    )

    suspend fun loadCached(config: StalkerConfig): StalkerCatalogResult? = withContext(Dispatchers.IO) {
        val normalizedUrl = normalizePortalUrl(config.portalUrl) ?: return@withContext null
        memoryCache?.takeIf { it.portalUrl == normalizedUrl }?.let { return@withContext it.result }
        val loaded = readCacheFile() ?: return@withContext null
        if (loaded.portalUrl != normalizedUrl) return@withContext null
        memoryCache = loaded
        loaded.result
    }

    suspend fun connectAndLoadCatalog(
        config: StalkerConfig,
        forceRefresh: Boolean = true
    ): Result<StalkerCatalogResult> = withContext(Dispatchers.IO) {
        val normalizedUrl = validatePortalUrl(config.portalUrl)
            .getOrElse { return@withContext Result.failure(it) }
        val normalizedMac = validateMacAddress(config.macAddress)
            .getOrElse { return@withContext Result.failure(it) }
        val normalizedConfig = StalkerConfig(portalUrl = normalizedUrl, macAddress = normalizedMac)

        requestMutex.withLock {
            if (!forceRefresh) {
                val cached = memoryCache?.takeIf { it.portalUrl == normalizedUrl }
                    ?: readCacheFile()?.takeIf { it.portalUrl == normalizedUrl }
                if (cached != null && (System.currentTimeMillis() - cached.fetchedAtMs) in 0L..FRESH_CACHE_MS) {
                    memoryCache = cached
                    activeConfig = normalizedConfig
                    return@withLock Result.success(cached.result)
                }
            }

            runCatching {
                val (endpoint, handshakeToken) = performHandshake(normalizedConfig)
                activeEndpoint = endpoint
                activeToken = handshakeToken
                activeConfig = normalizedConfig

                // Standard Ministra session activation step (no spoofed serials or device signatures).
                // Inspect authorization failures instead of silently swallowing them.
                val token = performGetProfile(
                    endpoint = endpoint,
                    mac = normalizedMac,
                    token = handshakeToken,
                    portalBaseUrl = normalizedUrl
                )
                activeToken = token

                val genresBody = executePortalGet(
                    endpoint = endpoint,
                    mac = normalizedMac,
                    token = token,
                    portalBaseUrl = normalizedUrl,
                    query = "type=itv&action=get_genres&JsHttpRequest=1-xml"
                )
                extractAuthorizationError(genresBody)?.let { throw StalkerAuthException(it) }
                val categoriesById = parseGenres(genresBody)

                val channelsBody = executePortalGet(
                    endpoint = endpoint,
                    mac = normalizedMac,
                    token = token,
                    portalBaseUrl = normalizedUrl,
                    query = "type=itv&action=get_all_channels&force_ch_link_check=&JsHttpRequest=1-xml"
                )
                extractAuthorizationError(channelsBody)?.let { throw StalkerAuthException(it) }
                var catalog = parseAllChannels(channelsBody, categoriesById, normalizedUrl)

                // Many Ministra servers disable get_all_channels or return empty data unless get_ordered_list is queried.
                if (catalog.channels.isEmpty()) {
                    catalog = fetchOrderedListFallback(
                        endpoint = endpoint,
                        mac = normalizedMac,
                        token = token,
                        portalBaseUrl = normalizedUrl,
                        categoriesById = categoriesById
                    )
                }

                if (catalog.channels.isEmpty()) {
                    throw IOException(
                        "Connected to portal, but no Live TV channels were returned. Check that your MAC address is active and authorized on this portal."
                    )
                }

                val entry = CachedCatalog(
                    portalUrl = normalizedUrl,
                    fetchedAtMs = System.currentTimeMillis(),
                    result = catalog
                )
                memoryCache = entry
                writeCacheFile(entry)
                Log.i(
                    TAG,
                    "Loaded Stalker catalog from ${M3uPlaylistParser.redactUrlForLog(normalizedUrl)}: ${catalog.channels.size} channels"
                )
                catalog
            }.onFailure { err ->
                Log.w(
                    TAG,
                    "Failed loading Stalker portal ${M3uPlaylistParser.redactUrlForLog(normalizedUrl)}: ${err.message}"
                )
            }
        }
    }

    suspend fun resolveStreamUrl(
        config: StalkerConfig,
        channel: LiveChannel
    ): Result<String> = withContext(Dispatchers.IO) {
        val rawSource = channel.directSource?.trim().orEmpty()
        if (rawSource.isEmpty()) {
            return@withContext Result.failure(IOException("Channel has no stream command."))
        }
        // If direct HTTP(S) URL is already stored (no create_link needed), use it directly.
        if (rawSource.startsWith("http://", ignoreCase = true) ||
            rawSource.startsWith("https://", ignoreCase = true)
        ) {
            return@withContext Result.success(rawSource)
        }
        val cmd = if (rawSource.startsWith(CMD_PREFIX)) {
            rawSource.removePrefix(CMD_PREFIX)
        } else {
            rawSource
        }

        val normalizedUrl = normalizePortalUrl(config.portalUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid Stalker Portal URL."))
        val normalizedMac = normalizeMacAddress(config.macAddress)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid MAC address."))
        val normalizedConfig = StalkerConfig(portalUrl = normalizedUrl, macAddress = normalizedMac)

        requestMutex.withLock {
            runCatching {
                var endpoint = activeEndpoint
                var token = activeToken
                if (endpoint.isNullOrBlank() || token.isNullOrBlank() || activeConfig != normalizedConfig) {
                    val pair = performHandshake(normalizedConfig)
                    endpoint = pair.first
                    token = pair.second
                    activeEndpoint = endpoint
                    activeToken = token
                    activeConfig = normalizedConfig
                    token = performGetProfile(
                        endpoint = endpoint,
                        mac = normalizedMac,
                        token = token,
                        portalBaseUrl = normalizedUrl
                    )
                    activeToken = token
                }

                val encodedCmd = URLEncoder.encode(cmd, "UTF-8")
                var responseBody = executePortalGet(
                    endpoint = endpoint,
                    mac = normalizedMac,
                    token = token,
                    portalBaseUrl = normalizedUrl,
                    query = "type=itv&action=create_link&cmd=$encodedCmd&series=&forced_storage=0&disable_ad=0&download=0&JsHttpRequest=1-xml"
                )
                var authError = extractAuthorizationError(responseBody)
                var resolved = if (authError != null) null else parseCreateLinkUrl(responseBody)

                // Token may have expired — refresh handshake + profile once and retry create_link
                if (resolved == null) {
                    val pair = performHandshake(normalizedConfig)
                    endpoint = pair.first
                    token = pair.second
                    activeEndpoint = endpoint
                    activeToken = token
                    token = performGetProfile(
                        endpoint = endpoint,
                        mac = normalizedMac,
                        token = token,
                        portalBaseUrl = normalizedUrl
                    )
                    activeToken = token
                    responseBody = executePortalGet(
                        endpoint = endpoint,
                        mac = normalizedMac,
                        token = token,
                        portalBaseUrl = normalizedUrl,
                        query = "type=itv&action=create_link&cmd=$encodedCmd&series=&forced_storage=0&disable_ad=0&download=0&JsHttpRequest=1-xml"
                    )
                    authError = extractAuthorizationError(responseBody)
                    if (authError != null) {
                        throw StalkerAuthException(authError)
                    }
                    resolved = parseCreateLinkUrl(responseBody)
                }

                resolved ?: throw IOException("Portal did not return a playable stream URL for this channel.")
            }
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        activeToken = null
        activeEndpoint = null
        activeConfig = null
        memoryCache = null
        runCatching { if (cacheFile.exists()) cacheFile.delete() }
    }

    fun trimMemoryCache() {
        memoryCache = null
    }

    private fun performHandshake(config: StalkerConfig): Pair<String, String> {
        val candidates = candidateEndpoints(config.portalUrl)
        var lastError: Throwable? = null
        var authError: StalkerAuthException? = null
        for (endpoint in candidates) {
            try {
                val body = executePortalGet(
                    endpoint = endpoint,
                    mac = config.macAddress,
                    token = null,
                    portalBaseUrl = config.portalUrl,
                    query = "type=stb&action=handshake&token=&prehash=0&JsHttpRequest=1-xml"
                )
                extractAuthorizationError(body)?.let { msg ->
                    throw StalkerAuthException(msg)
                }
                val token = parseHandshakeToken(body)
                if (!token.isNullOrBlank()) {
                    return endpoint to token
                }
                lastError = IOException("Portal handshake did not return an auth token. Verify that this is a valid Stalker/Ministra Portal URL.")
            } catch (e: StalkerAuthException) {
                authError = e
                lastError = e
            } catch (e: IOException) {
                lastError = e
            }
        }
        throw authError ?: lastError ?: IOException("Unable to reach Stalker Portal endpoint. Check the URL and your network connection.")
    }

    private fun performGetProfile(
        endpoint: String,
        mac: String,
        token: String,
        portalBaseUrl: String
    ): String {
        val body = try {
            executePortalGet(
                endpoint = endpoint,
                mac = mac,
                token = token,
                portalBaseUrl = portalBaseUrl,
                query = "type=stb&action=get_profile&hd=1&num_banks=2&stb_type=MAG250&client_type=STB&JsHttpRequest=1-xml"
            )
        } catch (e: StalkerAuthException) {
            throw e
        } catch (_: IOException) {
            // Some lightweight Ministra servers omit or reject optional get_profile requests without failing catalog calls.
            return token
        }

        extractAuthorizationError(body)?.let { msg ->
            throw StalkerAuthException(msg)
        }
        return parseHandshakeToken(body) ?: token
    }

    private fun fetchOrderedListFallback(
        endpoint: String,
        mac: String,
        token: String,
        portalBaseUrl: String,
        categoriesById: Map<String, Category>
    ): StalkerCatalogResult {
        val combinedChannels = ArrayList<LiveChannel>(256)
        val combinedCategories = LinkedHashMap<String, Category>()
        val seenIds = HashSet<String>(256)

        for (page in 1..MAX_ORDERED_LIST_PAGES) {
            val body = try {
                executePortalGet(
                    endpoint = endpoint,
                    mac = mac,
                    token = token,
                    portalBaseUrl = portalBaseUrl,
                    query = "type=itv&action=get_ordered_list&genre=*&force_ch_link_check=&fav=0&sortby=number&hd=0&p=$page&JsHttpRequest=1-xml"
                )
            } catch (e: StalkerAuthException) {
                throw e
            } catch (_: IOException) {
                break
            }

            extractAuthorizationError(body)?.let { msg ->
                throw StalkerAuthException(msg)
            }

            val pageResult = parseAllChannels(body, categoriesById, portalBaseUrl)
            if (pageResult.channels.isEmpty()) break

            var addedAny = false
            for (ch in pageResult.channels) {
                if (combinedChannels.size >= MAX_CHANNELS) break
                if (seenIds.add(ch.streamId)) {
                    combinedChannels.add(ch)
                    addedAny = true
                }
            }
            for (cat in pageResult.categories) {
                combinedCategories.putIfAbsent(cat.id, cat)
            }
            if (!addedAny || combinedChannels.size >= MAX_CHANNELS) break

            val totalItems = parseTotalItems(body)
            if (totalItems != null && combinedChannels.size >= totalItems) break
        }

        return StalkerCatalogResult(
            channels = combinedChannels,
            categories = combinedCategories.values.toList()
        )
    }

    private fun executePortalGet(
        endpoint: String,
        mac: String,
        token: String?,
        portalBaseUrl: String,
        query: String
    ): String {
        val separator = if (endpoint.contains('?')) '&' else '?'
        val url = "$endpoint$separator$query"
        // mac is strictly validated to AA:BB:CC:DD:EE:FF before calling executePortalGet.
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", PORTAL_USER_AGENT)
            .header("Referer", "$portalBaseUrl/c/")
            .header("Cookie", "mac=$mac; stb_lang=en; timezone=UTC")
            .header("Accept", "application/json, text/plain, */*")
        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        }

        httpClient.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                when (response.code) {
                    401, 403 -> throw StalkerAuthException(
                        "Portal rejected authorization (HTTP ${response.code}). Verify that your MAC address is registered and active."
                    )
                    404 -> throw IOException(
                        "Stalker Portal API endpoint not found (HTTP 404). Verify the Portal URL."
                    )
                    in 500..599 -> throw IOException(
                        "Stalker Portal server error (HTTP ${response.code}). Please try again later."
                    )
                    else -> throw IOException("Portal returned HTTP ${response.code}.")
                }
            }
            val body = response.body ?: throw IOException("Portal returned an empty response.")
            val text = readBoundedUtf8(body.byteStream(), MAX_RESPONSE_BYTES)
            val trimmed = text.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
            if (M3uPlaylistParser.looksLikeHtml(trimmed)) {
                throw IOException("Portal URL returned an HTML webpage instead of Stalker API JSON.")
            }
            return trimmed
        }
    }

    private fun readBoundedUtf8(input: java.io.InputStream, maxBytes: Int): String {
        val output = ByteArrayOutputStream(minOf(65_536, maxBytes))
        val buffer = ByteArray(8_192)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IOException("Portal response exceeded maximum size (${maxBytes / (1024 * 1024)} MB).")
            }
            output.write(buffer, 0, read)
        }
        return String(output.toByteArray(), StandardCharsets.UTF_8)
    }

    private fun writeCacheFile(entry: CachedCatalog) {
        runCatching {
            val root = JSONObject().apply {
                put("portalUrl", entry.portalUrl)
                put("fetchedAtMs", entry.fetchedAtMs)
                val cats = JSONArray()
                for (cat in entry.result.categories) {
                    cats.put(JSONObject().put("id", cat.id).put("name", cat.name))
                }
                put("categories", cats)
                val chs = JSONArray()
                for (ch in entry.result.channels) {
                    chs.put(
                        JSONObject()
                            .put("streamId", ch.streamId)
                            .put("num", ch.num)
                            .put("name", ch.name)
                            .put("iconUrl", ch.iconUrl ?: JSONObject.NULL)
                            .put("categoryId", ch.categoryId)
                            .put("categoryName", ch.categoryName)
                            .put("epgChannelId", ch.epgChannelId ?: JSONObject.NULL)
                            .put("tvArchive", ch.tvArchive)
                            .put("tvArchiveDurationDays", ch.tvArchiveDurationDays)
                            .put("directSource", ch.directSource ?: JSONObject.NULL)
                    )
                }
                put("channels", chs)
            }
            val tmp = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
            tmp.writeText(root.toString(), StandardCharsets.UTF_8)
            if (!tmp.renameTo(cacheFile)) {
                cacheFile.writeText(root.toString(), StandardCharsets.UTF_8)
                tmp.delete()
            }
        }
    }

    private fun readCacheFile(): CachedCatalog? = runCatching {
        if (!cacheFile.exists() || cacheFile.length() == 0L || cacheFile.length() > MAX_CACHE_BYTES) {
            return@runCatching null
        }
        val root = JSONObject(cacheFile.readText(StandardCharsets.UTF_8))
        val portalUrl = root.optString("portalUrl").takeIf { it.isNotBlank() } ?: return@runCatching null
        val fetchedAtMs = root.optLong("fetchedAtMs", 0L)
        val catsJson = root.optJSONArray("categories") ?: JSONArray()
        val categories = ArrayList<Category>(catsJson.length())
        for (i in 0 until catsJson.length()) {
            val obj = catsJson.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val name = obj.optString("name")
            if (id.isNotBlank() && name.isNotBlank()) {
                categories.add(Category(id = id, name = name, contentType = ContentType.LIVE))
            }
        }
        val chsJson = root.optJSONArray("channels") ?: JSONArray()
        val channels = ArrayList<LiveChannel>(chsJson.length())
        for (i in 0 until chsJson.length()) {
            val obj = chsJson.optJSONObject(i) ?: continue
            val streamId = obj.optString("streamId")
            val directSource = obj.optString("directSource").takeIf { it.isNotBlank() && it != "null" }
            if (streamId.isBlank() || directSource == null) continue
            channels.add(
                LiveChannel(
                    streamId = streamId,
                    num = obj.optInt("num", i + 1),
                    name = obj.optString("name", "Channel ${i + 1}"),
                    iconUrl = obj.optString("iconUrl").takeIf { it.isNotBlank() && it != "null" },
                    categoryId = obj.optString("categoryId", "${CATEGORY_PREFIX}general"),
                    categoryName = obj.optString("categoryName", "Live TV"),
                    epgChannelId = obj.optString("epgChannelId").takeIf { it.isNotBlank() && it != "null" },
                    tvArchive = obj.optBoolean("tvArchive", false),
                    tvArchiveDurationDays = obj.optInt("tvArchiveDurationDays", 0),
                    directSource = directSource
                )
            )
        }
        if (channels.isEmpty()) return@runCatching null
        CachedCatalog(portalUrl, fetchedAtMs, StalkerCatalogResult(channels, categories))
    }.getOrNull()

    companion object {
        private const val TAG = "StalkerPortalRepo"
        private const val CACHE_FILE_NAME = "stalker_catalog_cache.json"
        private const val MAX_RESPONSE_BYTES = 15 * 1024 * 1024
        private const val MAX_CACHE_BYTES = 20 * 1024 * 1024
        private const val MAX_CHANNELS = 15_000
        private const val MAX_ORDERED_LIST_PAGES = 50
        private const val FRESH_CACHE_MS = 30L * 60L * 1000L
        private const val PORTAL_USER_AGENT = "ThopTV-AndroidTV/1.1 (Stalker-Client)"

        const val ID_PREFIX = "stalker_"
        const val CATEGORY_PREFIX = "stalker_cat_"
        const val CMD_PREFIX = "stalker_cmd://"

        private val MAC_REGEX = Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$")
        private const val ZERO_MAC = "00:00:00:00:00:00"
        private const val BROADCAST_MAC = "FF:FF:FF:FF:FF:FF"

        fun isStalkerChannel(streamId: String): Boolean = streamId.startsWith(ID_PREFIX)

        fun validatePortalUrl(rawInput: String): Result<String> {
            val raw = rawInput.trim()
            if (raw.isEmpty()) {
                return Result.failure(IllegalArgumentException("Enter a Stalker Portal URL."))
            }
            val cleaned = raw
                .substringBefore('#')
                .substringBefore('?')
                .trimEnd('/')
                .removeSuffix("/server/load.php")
                .removeSuffix("/portal.php")
                .removeSuffix("/c/index.html")
                .removeSuffix("/c")
                .trimEnd('/')
            if (cleaned.isEmpty()) {
                return Result.failure(IllegalArgumentException("Enter a valid http:// or https:// Stalker Portal URL."))
            }
            val parsed = runCatching { URI(cleaned) }.getOrNull()
                ?: return Result.failure(IllegalArgumentException("Portal URL format is invalid. Check for spaces or invalid characters."))
            val scheme = parsed.scheme?.lowercase(Locale.US)
            if (scheme != "http" && scheme != "https") {
                return Result.failure(IllegalArgumentException("Portal URL must start with http:// or https://."))
            }
            val host = parsed.host?.trim().orEmpty()
            if (host.isEmpty() || host.contains(' ')) {
                return Result.failure(IllegalArgumentException("Portal URL must include a valid server hostname or IP address."))
            }
            return Result.success(cleaned)
        }

        fun validateMacAddress(rawInput: String): Result<String> {
            val raw = rawInput.trim()
            if (raw.isEmpty()) {
                return Result.failure(IllegalArgumentException("Enter your registered MAC address (AA:BB:CC:DD:EE:FF)."))
            }
            val cleaned = raw.replace('-', ':').uppercase(Locale.US)
            if (!MAC_REGEX.matches(cleaned)) {
                return Result.failure(
                    IllegalArgumentException("Invalid MAC address format. Use AA:BB:CC:DD:EE:FF (hex digits 0-9, A-F).")
                )
            }
            if (cleaned == ZERO_MAC || cleaned == BROADCAST_MAC) {
                return Result.failure(
                    IllegalArgumentException("Enter a valid registered device MAC address (not $cleaned).")
                )
            }
            return Result.success(cleaned)
        }

        fun normalizePortalUrl(rawInput: String): String? = validatePortalUrl(rawInput).getOrNull()

        fun normalizeMacAddress(rawInput: String): String? = validateMacAddress(rawInput).getOrNull()

        internal fun candidateEndpoints(normalizedBaseUrl: String): List<String> = listOf(
            "$normalizedBaseUrl/server/load.php",
            "$normalizedBaseUrl/portal.php"
        )

        internal fun parseHandshakeToken(jsonBody: String): String? = runCatching {
            val root = JSONObject(jsonBody)
            root.optJSONObject("js")?.optString("token")?.takeIf { it.isNotBlank() && it != "null" }
        }.getOrNull()

        internal fun isAuthorizationFailure(body: String): Boolean =
            extractAuthorizationError(body) != null

        internal fun extractAuthorizationError(body: String): String? {
            val trimmed = body.trim()
            if (trimmed.isEmpty()) return null

            if (trimmed.startsWith("{")) {
                val root = runCatching { JSONObject(trimmed) }.getOrNull() ?: return null
                val topError = root.optString("error").trim()
                if (topError.isNotEmpty() && topError != "null") {
                    return "Portal authorization error: $topError"
                }
                val js = root.optJSONObject("js") ?: return null
                val blockedRaw = js.opt("blocked")?.toString()?.trim().orEmpty()
                val isBlocked = blockedRaw == "1" || blockedRaw.equals("true", ignoreCase = true)
                val statusCode = js.opt("status")?.toString()?.trim()?.toIntOrNull()
                val blockMsg = js.optString("block_msg").trim().takeIf { it.isNotEmpty() && it != "null" }
                val msg = js.optString("msg").trim().takeIf { it.isNotEmpty() && it != "null" }
                    ?: js.optString("error").trim().takeIf { it.isNotEmpty() && it != "null" }

                if (isBlocked) {
                    val detail = blockMsg ?: msg
                    return if (detail != null) {
                        "Portal account is blocked: $detail"
                    } else {
                        "Portal reported that this MAC address is blocked or inactive."
                    }
                }
                if (statusCode != null && statusCode > 0 && msg != null) {
                    return "Portal rejected authorization: $msg"
                }
                if (msg != null && (
                        msg.contains("authorization", ignoreCase = true) ||
                            msg.contains("access denied", ignoreCase = true) ||
                            msg.contains("expired", ignoreCase = true) ||
                            msg.contains("blocked", ignoreCase = true) ||
                            msg.contains("disabled", ignoreCase = true) ||
                            msg.contains("mac", ignoreCase = true)
                        )
                ) {
                    return "Portal rejected authorization: $msg"
                }
                return null
            }

            if (trimmed.startsWith("Authorization failed", ignoreCase = true)) {
                return "MAC address was rejected by the portal (Authorization failed). Verify that your MAC is registered and active on this portal."
            }
            if (trimmed.equals("Forbidden", ignoreCase = true) ||
                trimmed.startsWith("Access denied", ignoreCase = true)
            ) {
                return "Portal denied access for this MAC address. Verify your account status with your provider."
            }
            if (trimmed.contains("wrong mac", ignoreCase = true) ||
                trimmed.contains("invalid mac", ignoreCase = true) ||
                trimmed.contains("unregistered mac", ignoreCase = true)
            ) {
                return "Portal reported an invalid or unregistered MAC address. Check the MAC address in your account."
            }
            return null
        }

        internal fun parseTotalItems(jsonBody: String): Int? = runCatching {
            val js = JSONObject(jsonBody).optJSONObject("js") ?: return@runCatching null
            val raw = js.opt("total_items")?.toString()?.trim()?.toIntOrNull()
            raw?.takeIf { it > 0 }
        }.getOrNull()

        internal fun parseGenres(jsonBody: String): Map<String, Category> {
            val result = LinkedHashMap<String, Category>()
            runCatching {
                val root = JSONObject(jsonBody)
                val js = root.opt("js")
                val jsArray = when (js) {
                    is JSONArray -> js
                    is JSONObject -> js.optJSONArray("data")
                    else -> null
                } ?: return@runCatching
                for (i in 0 until jsArray.length()) {
                    val obj = jsArray.optJSONObject(i) ?: continue
                    val rawId = obj.opt("id")?.toString()?.trim().orEmpty()
                    val title = obj.optString("title").trim()
                    if (rawId.isEmpty() || rawId == "null" || title.isEmpty() || rawId == "*") continue
                    result[rawId] = Category(
                        id = "$CATEGORY_PREFIX${rawId}",
                        name = title,
                        contentType = ContentType.LIVE
                    )
                }
            }
            return result
        }

        internal fun parseAllChannels(
            jsonBody: String,
            categoriesById: Map<String, Category>,
            portalBaseUrl: String? = null
        ): StalkerCatalogResult {
            val channels = ArrayList<LiveChannel>(256)
            val usedCategories = LinkedHashMap<String, Category>()
            val seenIds = HashSet<String>(256)

            runCatching {
                val root = JSONObject(jsonBody)
                val js = root.opt("js")
                val dataArray = when (js) {
                    is JSONObject -> js.optJSONArray("data")
                    is JSONArray -> js
                    else -> null
                } ?: return@runCatching

                for (i in 0 until dataArray.length()) {
                    if (channels.size >= MAX_CHANNELS) break
                    val obj = dataArray.optJSONObject(i) ?: continue
                    val rawId = obj.opt("id")?.toString()?.trim()
                        ?.takeIf { it.isNotEmpty() && it != "null" }
                        ?: obj.opt("ch_id")?.toString()?.trim()
                            ?.takeIf { it.isNotEmpty() && it != "null" }
                        ?: continue
                    val name = obj.optString("name").trim()
                    val cmd = extractChannelCmd(obj) ?: continue
                    if (name.isEmpty()) continue

                    val streamId = "$ID_PREFIX$rawId"
                    if (!seenIds.add(streamId)) continue

                    val genreId = obj.opt("tv_genre_id")?.toString()?.trim().orEmpty()
                    val category = categoriesById[genreId] ?: Category(
                        id = "${CATEGORY_PREFIX}general",
                        name = "Live TV",
                        contentType = ContentType.LIVE
                    )
                    usedCategories.putIfAbsent(category.id, category)

                    val num = obj.opt("number")?.toString()?.trim()?.toIntOrNull()?.takeIf { it > 0 } ?: (i + 1)
                    val rawLogo = obj.optString("logo").trim()
                    val logo = resolveLogoUrl(rawLogo, portalBaseUrl)
                    val epgId = obj.optString("xmltv_id").trim().takeIf { it.isNotEmpty() && it != "null" }
                    val archive = obj.opt("enable_tv_archive")?.toString()?.let { it == "1" || it.equals("true", true) } ?: false
                    val archiveDays = obj.opt("tv_archive_duration")?.toString()?.toIntOrNull()?.coerceAtLeast(0) ?: 0

                    val storedSource = "$CMD_PREFIX$cmd"
                    channels.add(
                        LiveChannel(
                            streamId = streamId,
                            num = num,
                            name = name,
                            iconUrl = logo,
                            categoryId = category.id,
                            categoryName = category.name,
                            epgChannelId = epgId,
                            tvArchive = archive,
                            tvArchiveDurationDays = archiveDays,
                            directSource = storedSource
                        )
                    )
                }
            }
            return StalkerCatalogResult(
                channels = channels,
                categories = usedCategories.values.toList()
            )
        }

        private fun extractChannelCmd(obj: JSONObject): String? {
            val directCmd = obj.optString("cmd").trim()
            if (directCmd.isNotEmpty() && directCmd != "null") return directCmd
            val cmds = obj.optJSONArray("cmds") ?: return null
            for (j in 0 until cmds.length()) {
                val entry = cmds.optJSONObject(j) ?: continue
                val url = entry.optString("url").trim()
                if (url.isNotEmpty() && url != "null") return url
            }
            return null
        }

        private fun resolveLogoUrl(rawLogo: String, portalBaseUrl: String?): String? {
            if (rawLogo.isEmpty() || rawLogo == "null") return null
            XtreamUrlBuilder.sanitizeArtworkUrl(rawLogo)?.let { return it }
            if (rawLogo.startsWith("/") && !portalBaseUrl.isNullOrBlank()) {
                val origin = runCatching {
                    val uri = URI(portalBaseUrl)
                    val portPart = if (uri.port != -1) ":${uri.port}" else ""
                    "${uri.scheme}://${uri.host}$portPart"
                }.getOrNull() ?: return null
                return XtreamUrlBuilder.sanitizeArtworkUrl("$origin$rawLogo")
            }
            return null
        }

        internal fun parseCreateLinkUrl(jsonBody: String): String? = runCatching {
            val root = JSONObject(jsonBody)
            val rawCmd = root.optJSONObject("js")?.optString("cmd").orEmpty().trim()
            if (rawCmd.isEmpty()) return@runCatching null
            val cleaned = rawCmd
                .removePrefix("ffmpeg ")
                .removePrefix("ffrt3 ")
                .removePrefix("ffrt2 ")
                .removePrefix("ffrt ")
                .removePrefix("auto ")
                .trim()
                .substringBefore(' ')
            val parsed = URI(cleaned)
            val scheme = parsed.scheme?.lowercase(Locale.US)
            if ((scheme == "http" || scheme == "https") && !parsed.host.isNullOrBlank()) {
                cleaned
            } else {
                null
            }
        }.getOrNull()
    }
}
