package com.example.data.remote

import android.content.Context
import android.net.Uri
import com.example.data.model.AuthorizedMovieItem
import com.example.data.model.AuthorizedMoviesFeedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.LinkedHashSet
import java.util.Locale

/**
 * Fetches Movies metadata ONLY from an officially authorized HTTPS JSON feed.
 * Never loads CloudStream plugins or dynamic code, never scrapes HTML, never bypasses
 * HTTP 401/403/429 access checks, and never invents fake movie or playback links.
 */
class AuthorizedMoviesFeedRepository(
    context: Context,
    private val okHttpClient: OkHttpClient
) {
    private val cacheFile = File(context.cacheDir, CACHE_FILE_NAME)

    @Volatile
    private var memoryCache: CachedPayload? = null

    private data class CachedPayload(
        val sourceUrl: String,
        val savedAtMs: Long,
        val movies: List<AuthorizedMovieItem>,
        val categories: List<String>
    )

    data class ParsedMoviesCatalog(
        val movies: List<AuthorizedMovieItem>,
        val categories: List<String>
    )

    suspend fun fetchMovies(
        configuredUrl: String,
        forceRefresh: Boolean = false
    ): AuthorizedMoviesFeedState = withContext(Dispatchers.IO) {
        val trimmed = configuredUrl.trim()
        if (trimmed.isEmpty()) {
            return@withContext AuthorizedMoviesFeedState.NotConfigured
        }

        val cleanUrl = normalizeAuthorizedHttpsUrl(trimmed)
            ?: return@withContext AuthorizedMoviesFeedState.Error(
                title = "Invalid Feed URL",
                message = "Only a valid authorized HTTPS URL (starting with https://) is allowed.",
                sourceUrl = trimmed
            )

        if (!forceRefresh) {
            readValidCache(cleanUrl)?.let { cached ->
                return@withContext AuthorizedMoviesFeedState.Loaded(
                    movies = cached.movies,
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
                    return@withContext AuthorizedMoviesFeedState.Error(
                        title = "Access Blocked (HTTP $code)",
                        message = "The server denied automated access (HTTP $code). Verify your authorized Movies HTTPS JSON feed URL.",
                        sourceUrl = cleanUrl,
                        httpCode = code,
                        isAccessBlocked = true
                    )
                }
                if (code == 429) {
                    return@withContext AuthorizedMoviesFeedState.Error(
                        title = "Rate Limited (HTTP 429)",
                        message = "Too many requests were rejected by the server (HTTP 429). Please retry later.",
                        sourceUrl = cleanUrl,
                        httpCode = code,
                        isAccessBlocked = true
                    )
                }
                if (!response.isSuccessful) {
                    return@withContext AuthorizedMoviesFeedState.Error(
                        title = "Unavailable (HTTP $code)",
                        message = "Could not load movies from this endpoint (HTTP $code).",
                        sourceUrl = cleanUrl,
                        httpCode = code
                    )
                }

                val contentType = response.header("Content-Type").orEmpty().lowercase(Locale.ROOT)
                val isJsonHeader = contentType.contains("application/json") || contentType.contains("+json")
                val body = response.body
                    ?: return@withContext AuthorizedMoviesFeedState.Error(
                        title = "Empty Response",
                        message = "The server returned an empty response body.",
                        sourceUrl = cleanUrl,
                        httpCode = code
                    )

                val rawText = readBoundedUtf8(body.byteStream(), MAX_RESPONSE_BYTES)
                    ?: return@withContext AuthorizedMoviesFeedState.Error(
                        title = "Response Too Large",
                        message = "The feed response exceeded the safe memory limit (${MAX_RESPONSE_BYTES / (1024 * 1024)} MB) for low-memory TV devices.",
                        sourceUrl = cleanUrl,
                        httpCode = code
                    )

                val trimmedBody = rawText.trimStart()
                val looksLikeHtml = trimmedBody.startsWith("<!doctype", ignoreCase = true) ||
                    trimmedBody.startsWith("<html", ignoreCase = true) ||
                    trimmedBody.startsWith("<")

                if (looksLikeHtml || (!isJsonHeader && !trimmedBody.startsWith("{") && !trimmedBody.startsWith("["))) {
                    return@withContext AuthorizedMoviesFeedState.Error(
                        title = "No Authorized JSON Feed",
                        message = "This URL returned HTML instead of an authorized JSON feed. HTML scraping is disabled.",
                        sourceUrl = cleanUrl,
                        httpCode = code,
                        isAccessBlocked = true
                    )
                }

                val parsed = parseAuthorizedMoviesCatalog(rawText)
                if (parsed.movies.isEmpty()) {
                    return@withContext AuthorizedMoviesFeedState.Error(
                        title = "No Movies Returned",
                        message = "The JSON response did not contain valid movie entries (expected a \"movies\" array with id/title fields).",
                        sourceUrl = cleanUrl,
                        httpCode = code
                    )
                }

                val now = System.currentTimeMillis()
                writeCache(cleanUrl, now, rawText, parsed)
                AuthorizedMoviesFeedState.Loaded(
                    movies = parsed.movies,
                    categories = parsed.categories,
                    fromCache = false,
                    isStaleCache = false,
                    sourceUrl = cleanUrl,
                    lastUpdatedMs = now
                )
            }
        } catch (e: JSONException) {
            AuthorizedMoviesFeedState.Error(
                title = "Invalid JSON Feed",
                message = "The server response is not valid JSON (${e.message ?: "parse error"}).",
                sourceUrl = cleanUrl
            )
        } catch (e: IOException) {
            readStaleCache(cleanUrl)?.let { stale ->
                return@withContext AuthorizedMoviesFeedState.Loaded(
                    movies = stale.movies,
                    categories = stale.categories,
                    fromCache = true,
                    isStaleCache = true,
                    sourceUrl = cleanUrl,
                    lastUpdatedMs = stale.savedAtMs
                )
            }
            AuthorizedMoviesFeedState.Error(
                title = "Connection Failed",
                message = "Could not connect to $cleanUrl (${e.message ?: "network error"}).",
                sourceUrl = cleanUrl
            )
        } catch (e: Exception) {
            AuthorizedMoviesFeedState.Error(
                title = "Unable to Load Movies",
                message = e.message ?: "Unexpected response while reading the authorized Movies JSON feed.",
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
            val parsed = parseAuthorizedMoviesCatalog(payloadText)
            if (parsed.movies.isEmpty()) return null
            CachedPayload(savedUrl, savedAt, parsed.movies, parsed.categories)
        }.onFailure {
            runCatching { if (cacheFile.exists()) cacheFile.delete() }
        }.getOrNull()
    }

    private fun writeCache(
        sourceUrl: String,
        savedAtMs: Long,
        rawPayload: String,
        parsed: ParsedMoviesCatalog
    ) {
        memoryCache = CachedPayload(sourceUrl, savedAtMs, parsed.movies, parsed.categories)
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
        private const val CACHE_FILE_NAME = "authorized_movies_cache.json"
        private const val CACHE_TTL_MS = 6L * 60L * 60L * 1000L
        private const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024

        fun normalizeAuthorizedHttpsUrl(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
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

        private fun readBoundedUtf8(input: InputStream, maxBytes: Int): String? {
            val buffer = ByteArray(8192)
            val out = ByteArrayOutputStream()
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

        internal fun parseAuthorizedMoviesCatalog(rawJson: String): ParsedMoviesCatalog {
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
                    root.optJSONArray("movies")
                        ?: root.optJSONArray("items")
                        ?: root.optJSONArray("data")
                        ?: return ParsedMoviesCatalog(emptyList(), emptyList())
                }
                else -> return ParsedMoviesCatalog(emptyList(), emptyList())
            }

            val results = ArrayList<AuthorizedMovieItem>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                    .ifBlank { obj.optString("stream_id").trim() }
                val title = obj.optString("title").trim()
                    .ifBlank { obj.optString("name").trim() }
                if (id.isEmpty() || title.isEmpty()) continue

                val poster = sanitizeHttpsUrl(
                    obj.optString("posterUrl")
                        .ifBlank { obj.optString("poster_url") }
                        .ifBlank { obj.optString("poster") }
                        .ifBlank { obj.optString("cover") }
                )
                val backdrop = sanitizeHttpsUrl(
                    obj.optString("backdropUrl")
                        .ifBlank { obj.optString("backdrop_url") }
                        .ifBlank { obj.optString("backdrop") }
                )
                val category = obj.optString("category").trim()
                    .ifBlank { obj.optString("genre").trim() }
                    .ifBlank {
                        obj.optJSONArray("categories")?.optString(0)?.trim().orEmpty()
                    }
                if (category.isNotEmpty()) categorySet.add(category)

                val language = obj.optString("language").trim()
                val year = obj.optString("year").trim()
                    .ifBlank { obj.optString("releaseDate").trim() }
                    .ifBlank { obj.optString("release_date").trim() }
                val duration = obj.optString("duration").trim()
                val description = obj.optString("description").trim()
                    .ifBlank { obj.optString("plot").trim() }
                val streamUrl = sanitizeHttpsUrl(
                    obj.optString("streamUrl")
                        .ifBlank { obj.optString("stream_url") }
                        .ifBlank { obj.optString("playbackUrl") }
                        .ifBlank { obj.optString("playback_url") }
                        .ifBlank { obj.optString("url") }
                )

                results.add(
                    AuthorizedMovieItem(
                        id = id,
                        title = title,
                        posterUrl = poster,
                        backdropUrl = backdrop,
                        category = category,
                        language = language,
                        year = year,
                        duration = duration,
                        description = description,
                        streamUrl = streamUrl
                    )
                )
            }

            return ParsedMoviesCatalog(
                movies = results,
                categories = categorySet.toList()
            )
        }
    }
}
