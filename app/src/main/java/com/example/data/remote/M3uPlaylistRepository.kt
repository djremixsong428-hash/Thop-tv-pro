package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.data.model.Category
import com.example.data.model.ContentType
import com.example.data.model.LiveChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

/**
 * Fetches, validates, parses, and caches IPTV M3U / M3U8 playlists asynchronously.
 * Uses bounded response sizes, retry with backoff, request deduplication via Mutex,
 * and local disk cache in cacheDir so startup stays instant without blocking the UI thread.
 */
class M3uPlaylistRepository(
    context: Context,
    baseOkHttpClient: OkHttpClient
) {
    private val cacheFile = File(context.cacheDir, CACHE_FILE_NAME)
    private val fetchMutex = Mutex()
    private val httpClient: OkHttpClient = baseOkHttpClient.newBuilder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    private data class CachedEntry(
        val sourceUrl: String,
        val fetchedAtMs: Long,
        val result: M3uPlaylistResult
    )

    @Volatile
    private var memoryCache: CachedEntry? = null

    suspend fun loadCached(url: String): M3uPlaylistResult? = withContext(Dispatchers.IO) {
        val normalized = M3uPlaylistParser.normalizePlaylistUrl(url) ?: return@withContext null
        memoryCache?.takeIf { it.sourceUrl == normalized }?.let { return@withContext it.result }
        val loaded = readCacheFile() ?: return@withContext null
        if (loaded.sourceUrl != normalized) return@withContext null
        memoryCache = loaded
        loaded.result
    }

    suspend fun fetchPlaylist(
        rawUrl: String,
        forceRefresh: Boolean = false
    ): Result<M3uPlaylistResult> = withContext(Dispatchers.IO) {
        val normalized = M3uPlaylistParser.normalizePlaylistUrl(rawUrl)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Enter a valid http:// or https:// M3U playlist URL.")
            )

        fetchMutex.withLock {
            val now = System.currentTimeMillis()
            if (!forceRefresh) {
                val existing = memoryCache?.takeIf { it.sourceUrl == normalized } ?: readCacheFile()
                    ?.takeIf { it.sourceUrl == normalized }
                if (existing != null && (now - existing.fetchedAtMs) in 0L..FRESH_CACHE_MS) {
                    memoryCache = existing
                    return@withLock Result.success(existing.result)
                }
            }

            runCatching {
                val rawBody = downloadWithRetry(normalized)
                val parsed = M3uPlaylistParser.parse(rawBody)
                if (parsed.channels.isEmpty()) {
                    throw IOException("Playlist loaded but no valid stream channels were found.")
                }
                val entry = CachedEntry(
                    sourceUrl = normalized,
                    fetchedAtMs = System.currentTimeMillis(),
                    result = parsed
                )
                memoryCache = entry
                writeCacheFile(entry)
                Log.i(
                    TAG,
                    "Loaded M3U from ${M3uPlaylistParser.redactUrlForLog(normalized)}: ${parsed.channels.size} channels, ${parsed.categories.size} categories"
                )
                parsed
            }.onFailure { err ->
                Log.w(
                    TAG,
                    "Failed loading M3U from ${M3uPlaylistParser.redactUrlForLog(normalized)}: ${err.message}"
                )
            }
        }
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        memoryCache = null
        runCatching { if (cacheFile.exists()) cacheFile.delete() }
    }

    fun trimMemoryCache() {
        memoryCache = null
    }

    private suspend fun downloadWithRetry(url: String): String {
        var lastError: Throwable? = null
        repeat(MAX_ATTEMPTS) { attempt ->
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", PLAYLIST_USER_AGENT)
                    .header("Accept", "application/x-mpegURL, audio/x-mpegurl, audio/mpegurl, text/plain, */*")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val code = response.code
                        if (code in 500..599 && attempt < MAX_ATTEMPTS - 1) {
                            throw RetryableHttpException("Server returned HTTP $code")
                        }
                        throw IOException("Playlist server returned HTTP $code.")
                    }
                    val contentType = response.header("Content-Type").orEmpty().lowercase()
                    val body = response.body ?: throw IOException("Playlist response was empty.")
                    val text = readBoundedUtf8(body.byteStream(), MAX_PLAYLIST_BYTES)
                    if (contentType.contains("text/html") && M3uPlaylistParser.looksLikeHtml(text)) {
                        throw IOException("Playlist URL returned an HTML webpage instead of an M3U playlist.")
                    }
                    return text
                }
            } catch (e: RetryableHttpException) {
                lastError = e
                delay(RETRY_BACKOFF_MS * (attempt + 1))
            } catch (e: IOException) {
                lastError = e
                if (attempt < MAX_ATTEMPTS - 1) {
                    delay(RETRY_BACKOFF_MS * (attempt + 1))
                }
            }
        }
        throw lastError ?: IOException("Unable to download M3U playlist.")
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
                throw IOException("Playlist exceeds maximum supported size (${maxBytes / (1024 * 1024)} MB).")
            }
            output.write(buffer, 0, read)
        }
        return String(output.toByteArray(), StandardCharsets.UTF_8)
    }

    private fun writeCacheFile(entry: CachedEntry) {
        runCatching {
            val root = JSONObject().apply {
                put("sourceUrl", entry.sourceUrl)
                put("fetchedAtMs", entry.fetchedAtMs)
                if (!entry.result.epgUrl.isNullOrBlank()) {
                    put("epgUrl", entry.result.epgUrl)
                }
                val cats = JSONArray()
                for (cat in entry.result.categories) {
                    cats.put(
                        JSONObject()
                            .put("id", cat.id)
                            .put("name", cat.name)
                    )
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
                            .put("httpUserAgent", ch.httpUserAgent ?: JSONObject.NULL)
                            .put("httpReferer", ch.httpReferer ?: JSONObject.NULL)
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

    private fun readCacheFile(): CachedEntry? = runCatching {
        if (!cacheFile.exists() || cacheFile.length() == 0L || cacheFile.length() > MAX_CACHE_BYTES) {
            return@runCatching null
        }
        val root = JSONObject(cacheFile.readText(StandardCharsets.UTF_8))
        val sourceUrl = root.optString("sourceUrl").takeIf { it.isNotBlank() } ?: return@runCatching null
        val fetchedAtMs = root.optLong("fetchedAtMs", 0L)
        val epgUrl = root.optString("epgUrl").takeIf { it.isNotBlank() && it != "null" }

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
                    categoryId = obj.optString("categoryId", "${M3uPlaylistParser.CATEGORY_PREFIX}general"),
                    categoryName = obj.optString("categoryName", M3uPlaylistParser.DEFAULT_GROUP_NAME),
                    epgChannelId = obj.optString("epgChannelId").takeIf { it.isNotBlank() && it != "null" },
                    tvArchive = obj.optBoolean("tvArchive", false),
                    tvArchiveDurationDays = obj.optInt("tvArchiveDurationDays", 0),
                    directSource = directSource,
                    httpUserAgent = obj.optString("httpUserAgent").takeIf { it.isNotBlank() && it != "null" },
                    httpReferer = obj.optString("httpReferer").takeIf { it.isNotBlank() && it != "null" }
                )
            )
        }

        if (channels.isEmpty()) return@runCatching null
        CachedEntry(
            sourceUrl = sourceUrl,
            fetchedAtMs = fetchedAtMs,
            result = M3uPlaylistResult(channels = channels, categories = categories, epgUrl = epgUrl)
        )
    }.getOrNull()

    private class RetryableHttpException(message: String) : IOException(message)

    companion object {
        private const val TAG = "M3uPlaylistRepo"
        private const val CACHE_FILE_NAME = "m3u_playlist_cache.json"
        private const val MAX_PLAYLIST_BYTES = 12 * 1024 * 1024 // 12 MB
        private const val MAX_CACHE_BYTES = 20 * 1024 * 1024
        private const val MAX_ATTEMPTS = 2
        private const val RETRY_BACKOFF_MS = 800L
        private const val FRESH_CACHE_MS = 30L * 60L * 1000L // 30 minutes
        private const val PLAYLIST_USER_AGENT = "ThopTV-AndroidTV/1.1 (ExoPlayer; M3U)"
    }
}
