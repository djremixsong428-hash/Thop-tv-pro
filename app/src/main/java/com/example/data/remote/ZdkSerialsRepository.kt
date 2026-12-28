package com.example.data.remote

import android.content.Context
import android.net.Uri
import com.example.data.model.ZdkCatalogLoadState
import com.example.data.model.ZdkEpisode
import com.example.data.model.ZdkSerial
import com.example.data.model.ZdkSerialsUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.LinkedHashSet
import java.util.Locale

/**
 * Fetches ZDK Serials metadata ONLY from an officially accessible, authorized HTTPS JSON API.
 * Never scrapes HTML, never bypasses HTTP 401/403/429 or bot/Cloudflare checks, and never returns fake data.
 */
class ZdkSerialsRepository(
    context: Context,
    private val okHttpClient: OkHttpClient
) {
    private val cacheFile = File(context.cacheDir, CACHE_FILE_NAME)

    @Volatile
    private var memoryCache: CachedPayload? = null

    private data class CachedPayload(
        val sourceUrl: String,
        val savedAtMs: Long,
        val serials: List<ZdkSerial>,
        val categories: List<String>
    )

    data class ParsedCatalog(
        val serials: List<ZdkSerial>,
        val categories: List<String>
    )

    suspend fun fetchSerials(
        configuredUrl: String,
        forceRefresh: Boolean = false
    ): ZdkCatalogLoadState = withContext(Dispatchers.IO) {
        val cleanUrl = normalizeAuthorizedHttpsUrl(configuredUrl)
            ?: return@withContext ZdkCatalogLoadState.Error(
                title = "Invalid API URL",
                message = "Only a valid authorized HTTPS URL (starting with https://) is allowed.",
                sourceUrl = configuredUrl
            )

        if (!forceRefresh) {
            readValidCache(cleanUrl)?.let { cached ->
                return@withContext ZdkCatalogLoadState.Loaded(
                    serials = cached.serials,
                    categories = cached.categories,
                    fromCache = true,
                    isStaleCache = false,
                    sourceUrl = cleanUrl,
                    lastUpdatedMs = cached.savedAtMs
                )
            }
        }

        val request = Request.Builder()
            .url(cleanUrl)
            .get()
            .header("Accept", "application/json")
            .build()

        try {
            okHttpClient.newCall(request).execute().use { response ->
                val code = response.code
                if (code == 401 || code == 403) {
                    return@withContext ZdkCatalogLoadState.Error(
                        title = "Access Blocked (HTTP $code)",
                        message = "The server denied automated access (HTTP $code). This app does not bypass access restrictions or security checks. Connect an authorized HTTPS JSON API URL instead.",
                        sourceUrl = cleanUrl,
                        httpCode = code,
                        isAccessBlocked = true
                    )
                }
                if (code == 429) {
                    return@withContext ZdkCatalogLoadState.Error(
                        title = "Rate Limited (HTTP 429)",
                        message = "Too many requests were rejected by the server (HTTP 429). Please wait and retry later.",
                        sourceUrl = cleanUrl,
                        httpCode = code,
                        isAccessBlocked = true
                    )
                }
                if (!response.isSuccessful) {
                    return@withContext ZdkCatalogLoadState.Error(
                        title = "Unavailable (HTTP $code)",
                        message = "Could not load serials from this endpoint (HTTP $code). Verify that an authorized JSON API is reachable.",
                        sourceUrl = cleanUrl,
                        httpCode = code
                    )
                }

                val contentType = response.header("Content-Type").orEmpty().lowercase(Locale.ROOT)
                val isJsonHeader = contentType.contains("application/json") || contentType.contains("+json")
                val body = response.body
                if (body == null) {
                    return@withContext ZdkCatalogLoadState.Error(
                        title = "Empty Response",
                        message = "The server returned an empty response body.",
                        sourceUrl = cleanUrl,
                        httpCode = code
                    )
                }

                val rawText = readBoundedUtf8(body.byteStream(), MAX_RESPONSE_BYTES)
                    ?: return@withContext ZdkCatalogLoadState.Error(
                        title = "Response Too Large",
                        message = "The API response exceeded the safe memory limit (${MAX_RESPONSE_BYTES / (1024 * 1024)} MB) for low-memory TV devices.",
                        sourceUrl = cleanUrl,
                        httpCode = code
                    )

                val trimmed = rawText.trimStart()
                val looksLikeHtml = trimmed.startsWith("<!doctype", ignoreCase = true) ||
                    trimmed.startsWith("<html", ignoreCase = true) ||
                    trimmed.startsWith("<")

                if (looksLikeHtml || (!isJsonHeader && !trimmed.startsWith("{") && !trimmed.startsWith("["))) {
                    return@withContext ZdkCatalogLoadState.Error(
                        title = "No Authorized API Found",
                        message = "This URL returned a webpage (HTML) instead of an authorized JSON API feed. HTML scraping and bypassing restrictions are disabled. Configure an authorized HTTPS JSON API URL or use your Xtream provider in Serials.",
                        sourceUrl = cleanUrl,
                        httpCode = code,
                        isAccessBlocked = true
                    )
                }

                val parsed = parseAuthorizedCatalog(rawText)
                if (parsed.serials.isEmpty()) {
                    return@withContext ZdkCatalogLoadState.Error(
                        title = "No Serials Returned",
                        message = "The JSON response did not contain any valid serial entries (expected a \"serials\" array with id/title fields).",
                        sourceUrl = cleanUrl,
                        httpCode = code
                    )
                }

                val now = System.currentTimeMillis()
                writeCache(cleanUrl, now, rawText, parsed)
                ZdkCatalogLoadState.Loaded(
                    serials = parsed.serials,
                    categories = parsed.categories,
                    fromCache = false,
                    isStaleCache = false,
                    sourceUrl = cleanUrl,
                    lastUpdatedMs = now
                )
            }
        } catch (e: JSONException) {
            ZdkCatalogLoadState.Error(
                title = "Invalid JSON Feed",
                message = "The server response is not valid JSON (${e.message ?: "parse error"}). Verify that the URL returns an authorized JSON feed.",
                sourceUrl = cleanUrl
            )
        } catch (e: IOException) {
            // Fall back to stale disk cache only when network is offline and same URL was previously authorized
            readStaleCache(cleanUrl)?.let { stale ->
                return@withContext ZdkCatalogLoadState.Loaded(
                    serials = stale.serials,
                    categories = stale.categories,
                    fromCache = true,
                    isStaleCache = true,
                    sourceUrl = cleanUrl,
                    lastUpdatedMs = stale.savedAtMs
                )
            }
            ZdkCatalogLoadState.Error(
                title = "Connection Failed",
                message = "Could not connect to $cleanUrl (${e.message ?: "network error"}). Check your internet connection or verify the authorized API URL.",
                sourceUrl = cleanUrl
            )
        } catch (e: Exception) {
            ZdkCatalogLoadState.Error(
                title = "Unable to Load Serials",
                message = e.message ?: "Unexpected response while reading the authorized JSON API.",
                sourceUrl = cleanUrl
            )
        }
    }

    /** Clears only RAM cache under low-memory pressure (Fire TV Stick Lite), keeping disk cache intact. */
    fun trimMemoryCache() {
        memoryCache = null
    }

    fun clearCache() {
        memoryCache = null
        runCatching { if (cacheFile.exists()) cacheFile.delete() }
    }

    private fun readValidCache(sourceUrl: String): CachedPayload? {
        val now = System.currentTimeMillis()
        val mem = memoryCache
        if (mem != null && mem.sourceUrl == sourceUrl && (now - mem.savedAtMs) in 0L..CACHE_TTL_MS) {
            return mem
        }
        val disk = readDiskCache(sourceUrl) ?: return null
        return if ((now - disk.savedAtMs) in 0L..CACHE_TTL_MS) {
            memoryCache = disk
            disk
        } else null
    }

    private fun readStaleCache(sourceUrl: String): CachedPayload? {
        val mem = memoryCache
        if (mem != null && mem.sourceUrl == sourceUrl) return mem
        return readDiskCache(sourceUrl)?.also { memoryCache = it }
    }

    private fun readDiskCache(sourceUrl: String): CachedPayload? {
        return runCatching {
            if (!cacheFile.exists()) return null
            val wrapper = JSONObject(cacheFile.readText(Charsets.UTF_8))
            val savedUrl = wrapper.optString("sourceUrl")
            if (savedUrl != sourceUrl) return null
            val savedAt = wrapper.optLong("savedAtMs", 0L)
            val payloadText = wrapper.optString("payload")
            if (savedAt <= 0L || payloadText.isBlank()) return null
            val parsed = parseAuthorizedCatalog(payloadText)
            if (parsed.serials.isEmpty()) return null
            CachedPayload(savedUrl, savedAt, parsed.serials, parsed.categories)
        }.onFailure {
            runCatching { if (cacheFile.exists()) cacheFile.delete() }
        }.getOrNull()
    }

    private fun writeCache(sourceUrl: String, savedAtMs: Long, rawPayload: String, parsed: ParsedCatalog) {
        memoryCache = CachedPayload(sourceUrl, savedAtMs, parsed.serials, parsed.categories)
        runCatching {
            val wrapper = JSONObject()
                .put("sourceUrl", sourceUrl)
                .put("savedAtMs", savedAtMs)
                .put("payload", rawPayload)
            val tmp = File(cacheFile.parentFile, "$CACHE_FILE_NAME.tmp")
            tmp.writeText(wrapper.toString(), Charsets.UTF_8)
            if (cacheFile.exists()) cacheFile.delete()
            tmp.renameTo(cacheFile)
        }
    }

    companion object {
        private const val CACHE_FILE_NAME = "zdk_serials_cache.json"
        private const val CACHE_TTL_MS = 6L * 60L * 60L * 1000L
        private const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024 // 2 MB cap for Fire TV Stick Lite RAM safety

        fun normalizeAuthorizedHttpsUrl(raw: String): String? {
            val trimmed = raw.trim().ifBlank { ZdkSerialsUiState.DEFAULT_ZDK_SITE_URL }
            val candidate = if (trimmed.contains("://")) trimmed else "https://$trimmed"
            val parsed = runCatching { Uri.parse(candidate) }.getOrNull() ?: return null
            if (!parsed.scheme.equals("https", ignoreCase = true)) return null
            if (!parsed.userInfo.isNullOrEmpty()) return null
            val host = parsed.host?.trim().orEmpty()
            if (host.isEmpty() || !host.contains('.')) return null
            return candidate
        }

        private fun sanitizeHttpsUrl(raw: String?): String? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            val parsed = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
            if (!parsed.scheme.equals("https", ignoreCase = true)) return null
            val host = parsed.host?.trim().orEmpty()
            if (host.isEmpty() || !host.contains('.')) return null
            return trimmed
        }

        private fun readBoundedUtf8(input: java.io.InputStream, maxBytes: Int): String? {
            val buffer = ByteArray(8192)
            val out = java.io.ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) return null
                out.write(buffer, 0, read)
            }
            return out.toString(Charsets.UTF_8.name())
        }

        /**
         * Parses an authorized JSON catalog (either `{ "serials": [...], "categories": [...] }` or `[...]`).
         */
        internal fun parseAuthorizedCatalogJson(rawJson: String): List<ZdkSerial> =
            parseAuthorizedCatalog(rawJson).serials

        internal fun parseAuthorizedCatalog(rawJson: String): ParsedCatalog {
            val trimmed = rawJson.trim()
            val categorySet = LinkedHashSet<String>()
            val array: JSONArray = when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> {
                    val root = JSONObject(trimmed)
                    root.optJSONArray("categories")?.let { cats ->
                        for (c in 0 until cats.length()) {
                            val label = when (val item = cats.opt(c)) {
                                is String -> item.trim()
                                is JSONObject -> item.optString("name").trim()
                                    .ifBlank { item.optString("title").trim() }
                                else -> ""
                            }
                            if (label.isNotEmpty()) categorySet.add(label)
                        }
                    }
                    root.optJSONArray("serials")
                        ?: root.optJSONArray("shows")
                        ?: root.optJSONArray("data")
                        ?: return ParsedCatalog(emptyList(), emptyList())
                }
                else -> return ParsedCatalog(emptyList(), emptyList())
            }

            val results = ArrayList<ZdkSerial>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                    .ifBlank { obj.optString("series_id").trim() }
                val title = obj.optString("title").trim()
                    .ifBlank { obj.optString("name").trim() }
                if (id.isEmpty() || title.isEmpty()) continue

                val poster = sanitizeHttpsUrl(
                    obj.optString("posterUrl")
                        .ifBlank { obj.optString("poster_url") }
                        .ifBlank { obj.optString("poster") }
                        .ifBlank { obj.optString("cover") }
                )
                val channel = obj.optString("channel").trim()
                val language = obj.optString("language").trim()
                val category = obj.optString("category").trim()
                    .ifBlank { obj.optString("genre").trim() }
                    .ifBlank {
                        obj.optJSONArray("categories")?.optString(0)?.trim().orEmpty()
                    }
                if (category.isNotEmpty()) categorySet.add(category)

                val description = obj.optString("description").trim()
                    .ifBlank { obj.optString("plot").trim() }

                val episodes = ArrayList<ZdkEpisode>()
                fun parseEpisodeArray(arr: JSONArray, defaultSeason: Int) {
                    for (j in 0 until arr.length()) {
                        val epObj = arr.optJSONObject(j) ?: continue
                        val epTitle = epObj.optString("title").trim()
                            .ifBlank { epObj.optString("name").trim() }
                        if (epTitle.isEmpty()) continue
                        val epSeason = epObj.optInt(
                            "seasonNumber",
                            epObj.optInt("season_number", epObj.optInt("season", defaultSeason))
                        ).coerceAtLeast(1)
                        val epNum = epObj.optInt("number", epObj.optInt("episode_num", j + 1)).coerceAtLeast(1)
                        val epId = epObj.optString("id").trim()
                            .ifBlank { "${id}_s${epSeason}_ep_${epNum}_${j + 1}" }
                        val epThumb = sanitizeHttpsUrl(
                            epObj.optString("thumbnailUrl")
                                .ifBlank { epObj.optString("thumbnail_url") }
                                .ifBlank { epObj.optString("thumbnail") }
                        )
                        val epStream = sanitizeHttpsUrl(
                            epObj.optString("streamUrl")
                                .ifBlank { epObj.optString("stream_url") }
                                .ifBlank { epObj.optString("playbackUrl") }
                                .ifBlank { epObj.optString("playback_url") }
                                .ifBlank { epObj.optString("url") }
                        )
                        episodes.add(
                            ZdkEpisode(
                                id = epId,
                                number = epNum,
                                title = epTitle,
                                seasonNumber = epSeason,
                                airDate = epObj.optString("airDate")
                                    .ifBlank { epObj.optString("air_date") }
                                    .trim(),
                                duration = epObj.optString("duration").trim(),
                                thumbnailUrl = epThumb,
                                streamUrl = epStream
                            )
                        )
                    }
                }

                val episodesArr = obj.optJSONArray("episodes")
                if (episodesArr != null) {
                    parseEpisodeArray(episodesArr, defaultSeason = 1)
                } else {
                    val seasonsArr = obj.optJSONArray("seasons")
                    if (seasonsArr != null) {
                        for (s in 0 until seasonsArr.length()) {
                            val seasonObj = seasonsArr.optJSONObject(s) ?: continue
                            val seasonNum = seasonObj.optInt(
                                "number",
                                seasonObj.optInt("season_number", seasonObj.optInt("season", s + 1))
                            ).coerceAtLeast(1)
                            val seasonEps = seasonObj.optJSONArray("episodes") ?: continue
                            parseEpisodeArray(seasonEps, defaultSeason = seasonNum)
                        }
                    }
                }

                results.add(
                    ZdkSerial(
                        id = id,
                        title = title,
                        posterUrl = poster,
                        channel = channel,
                        language = language,
                        category = category,
                        description = description,
                        episodes = episodes
                    )
                )
            }
            return ParsedCatalog(
                serials = results,
                categories = categorySet.toList()
            )
        }
    }
}
