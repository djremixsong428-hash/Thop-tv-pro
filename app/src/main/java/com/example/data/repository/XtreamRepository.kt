package com.example.data.repository

import android.util.LruCache
import com.example.data.local.AppPreferences
import com.example.data.local.DevicePerformanceProfile
import com.example.data.local.FavoriteEntity
import com.example.data.local.LocalCatalogCache
import com.example.data.local.MediaDao
import com.example.data.local.WatchHistoryEntity
import com.example.data.model.AccountInfo
import com.example.data.model.Category
import com.example.data.model.ContentType
import com.example.data.model.EpgProgram
import com.example.data.model.EpisodeItem
import com.example.data.model.LibraryItem
import com.example.data.model.LiveChannel
import com.example.data.model.LiveStreamFormat
import com.example.data.model.MovieDetails
import com.example.data.model.MovieItem
import com.example.data.model.PlayableMedia
import com.example.data.model.SeriesDetails
import com.example.data.model.SeriesItem
import com.example.data.model.XtreamCredentials
import com.example.data.remote.XtreamApiService
import com.example.data.remote.XtreamJsonParser
import com.example.data.remote.XtreamUrlBuilder
import com.example.data.security.CredentialStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import java.io.IOException
import java.io.InputStream

data class CatalogSnapshot(
    val liveCategories: List<Category> = emptyList(),
    val liveChannels: List<LiveChannel> = emptyList(),
    val movieCategories: List<Category> = emptyList(),
    val movies: List<MovieItem> = emptyList(),
    val seriesCategories: List<Category> = emptyList(),
    val series: List<SeriesItem> = emptyList()
)

class XtreamRepository(
    private val apiService: XtreamApiService,
    private val credentialStore: CredentialStore,
    private val mediaDao: MediaDao,
    private val preferences: AppPreferences,
    private val catalogCache: LocalCatalogCache
) {
    // Small bounded in-memory caches prevent duplicate detail HTTP requests without bloating RAM
    private val movieDetailsCache = LruCache<String, MovieDetails>(DETAIL_CACHE_MAX_ENTRIES)
    private val seriesDetailsCache = LruCache<String, SeriesDetails>(DETAIL_CACHE_MAX_ENTRIES)

    val favorites: Flow<List<LibraryItem>> = mediaDao.observeFavorites().map { entities ->
        entities.map {
            LibraryItem(
                id = it.itemId,
                contentType = ContentType.fromKey(it.contentType),
                title = it.title,
                subtitle = it.subtitle,
                imageUrl = it.imageUrl,
                containerExtension = it.containerExtension,
                categoryId = it.categoryId,
                timestamp = it.createdAt
            )
        }
    }

    val favoriteKeys: Flow<Set<String>> = mediaDao.observeFavorites().map { entities ->
        entities.mapTo(HashSet()) { it.compositeKey }
    }

    val recentHistory: Flow<List<LibraryItem>> = mediaDao.observeRecentHistory().map { entities ->
        entities.map { it.toLibraryItem() }
    }

    val continueWatching: Flow<List<LibraryItem>> = mediaDao.observeContinueWatching().map { entities ->
        entities.map { it.toLibraryItem() }
    }

    val liveStreamFormat: Flow<LiveStreamFormat> = preferences.liveStreamFormat
    val autoPlayNextEpisode: Flow<Boolean> = preferences.autoPlayNextEpisode

    fun getSavedCredentials(): XtreamCredentials? = credentialStore.getCredentials()

    fun cachedCatalogAgeMs(): Long? = catalogCache.cacheAgeMs()

    suspend fun loadCachedCatalog(): CatalogSnapshot? = withContext(Dispatchers.IO) {
        // LocalCatalogCache enforces FILTER_VERSION and only stores already-filtered pure Hindi/Marathi items,
        // avoiding thousands of redundant regex evaluations during cold start on Fire TV Stick Lite.
        catalogCache.load()
    }

    suspend fun authenticateAndSave(credentials: XtreamCredentials): Result<AccountInfo> =
        withContext(Dispatchers.IO) {
            val rawServer = credentials.serverUrl.trim()
            val normalizedUrl = XtreamUrlBuilder.validateAndNormalizeUrl(rawServer)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Please enter a valid server URL (e.g., https://provider.example.com or http://provider.example.com:80).")
                )

            val cleanUser = credentials.username.trim()
            val cleanPass = credentials.password
            if (cleanUser.isEmpty() || cleanPass.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Server URL, username, and password are required.")
                )
            }

            // If user omitted http:// or https://, try HTTPS first then automatically fall back to HTTP
            // since many Xtream Codes / Starshare panels listen only on HTTP.
            val candidateBaseUrls = buildList {
                add(normalizedUrl)
                if (!rawServer.contains("://") && normalizedUrl.startsWith("https://", ignoreCase = true)) {
                    add("http://" + normalizedUrl.removePrefix("https://"))
                }
            }

            var lastError: Throwable? = null
            for (baseUrl in candidateBaseUrls) {
                try {
                    val apiUrl = XtreamUrlBuilder.playerApiUrl(baseUrl)
                    val response = apiService.authenticate(apiUrl, cleanUser, cleanPass)
                    if (!response.isSuccessful) {
                        throw IOException("Server returned HTTP ${response.code()}. Please check the server URL and credentials.")
                    }
                    val raw = response.body()?.string().orEmpty()
                    val account = XtreamJsonParser.parseAuth(raw, baseUrl).getOrThrow()
                    credentialStore.saveCredentials(
                        XtreamCredentials(
                            serverUrl = baseUrl,
                            username = cleanUser,
                            password = cleanPass
                        )
                    )
                    return@withContext Result.success(account)
                } catch (e: Throwable) {
                    lastError = e
                    // Do not fall back to HTTP on explicit auth rejection (wrong username/password/expired)
                    if (e is IllegalStateException) {
                        return@withContext Result.failure(friendlyError(e))
                    }
                }
            }
            Result.failure(friendlyError(lastError ?: IOException("Unable to connect to the server.")))
        }

    suspend fun loadFullCatalog(
        credentials: XtreamCredentials,
        existingCatalog: CatalogSnapshot? = null,
        onPartialUpdate: ((CatalogSnapshot) -> Unit)? = null
    ): Result<CatalogSnapshot> =
        withContext(Dispatchers.IO) {
            runCatching {
                val apiUrl = XtreamUrlBuilder.playerApiUrl(credentials.serverUrl)

                // Step 1: Fetch tiny category lists in parallel (only a few KB each)
                val (liveCategoriesRaw, vodCategoriesRaw, seriesCategoriesRaw) = coroutineScope {
                    val liveCatDef = async { fetchActionText(apiUrl, credentials, "get_live_categories") }
                    val vodCatDef = async { fetchActionText(apiUrl, credentials, "get_vod_categories") }
                    val seriesCatDef = async { fetchActionText(apiUrl, credentials, "get_series_categories") }
                    Triple(
                        XtreamJsonParser.parseCategories(liveCatDef.await(), ContentType.LIVE),
                        XtreamJsonParser.parseCategories(vodCatDef.await(), ContentType.MOVIE),
                        XtreamJsonParser.parseCategories(seriesCatDef.await(), ContentType.SERIES)
                    )
                }

                // Step 2: Keep ONLY pure Hindi & Marathi categories (+ TMKOC / Sony SAB)
                val allowedLiveCats = liveCategoriesRaw.filter {
                    com.example.data.remote.HindiMarathiFilter.isAllowedCategory(it.name)
                }
                val allowedMovieCats = vodCategoriesRaw.filter {
                    com.example.data.remote.HindiMarathiFilter.isAllowedCategory(it.name)
                }
                val allowedSeriesCats = seriesCategoriesRaw.filter {
                    com.example.data.remote.HindiMarathiFilter.isAllowedCategory(it.name)
                }

                val liveCatMap = allowedLiveCats.associate { it.id to it.name }
                val vodCatMap = allowedMovieCats.associate { it.id to it.name }
                val seriesCatMap = allowedSeriesCats.associate { it.id to it.name }
                val liveCatIds = liveCatMap.keys
                val vodCatIds = vodCatMap.keys
                val seriesCatIds = seriesCatMap.keys

                // Start from cached catalog so existing Movies & Series NEVER vanish mid-sync!
                var merged = existingCatalog ?: CatalogSnapshot()
                var hasFreshUpdates = false

                // Step 3: Stream Live TV first (adaptive concurrency, 25s hard cap)
                val liveChannels = withTimeoutOrNull(PER_SECTION_TIMEOUT_MS) {
                    fetchLiveByCategories(apiUrl, credentials, allowedLiveCats, liveCatMap, liveCatIds)
                }.orEmpty()
                if (liveChannels.isNotEmpty()) {
                    val usedLiveCatIds = liveChannels.mapTo(HashSet()) { it.categoryId }
                    merged = merged.copy(
                        liveCategories = allowedLiveCats.filter { it.id in usedLiveCatIds },
                        liveChannels = liveChannels
                    )
                    hasFreshUpdates = true
                    onPartialUpdate?.invoke(merged)
                }

                yield()

                // Step 4: Stream Hindi & Marathi Series (adaptive concurrency, 25s hard cap)
                val series = withTimeoutOrNull(PER_SECTION_TIMEOUT_MS) {
                    fetchSeriesByCategories(apiUrl, credentials, allowedSeriesCats, seriesCatMap, seriesCatIds)
                }.orEmpty()
                    .map { it to (it.seriesId.toLongOrNull() ?: 0L) }
                    .sortedWith(
                        compareByDescending<Pair<SeriesItem, Long>> { it.first.lastModified }
                            .thenByDescending { it.second }
                    )
                    .map { it.first }
                if (series.isNotEmpty()) {
                    val usedSeriesCatIds = series.mapTo(HashSet()) { it.categoryId }
                    merged = merged.copy(
                        seriesCategories = allowedSeriesCats.filter { it.id in usedSeriesCatIds },
                        series = series
                    )
                    hasFreshUpdates = true
                    onPartialUpdate?.invoke(merged)
                }

                yield()

                // Step 5: Stream Hindi & Marathi Movies (adaptive concurrency, 25s hard cap)
                val movies = withTimeoutOrNull(PER_SECTION_TIMEOUT_MS) {
                    fetchMoviesByCategories(apiUrl, credentials, allowedMovieCats, vodCatMap, vodCatIds)
                }.orEmpty()
                    .map { it to (it.streamId.toLongOrNull() ?: 0L) }
                    .sortedWith(
                        compareByDescending<Pair<MovieItem, Long>> { it.first.added }
                            .thenByDescending { it.second }
                    )
                    .map { it.first }
                if (movies.isNotEmpty()) {
                    val usedMovieCatIds = movies.mapTo(HashSet()) { it.categoryId }
                    merged = merged.copy(
                        movieCategories = allowedMovieCats.filter { it.id in usedMovieCatIds },
                        movies = movies
                    )
                    hasFreshUpdates = true
                }

                yield()

                // Write catalog cache ONCE per sync to avoid thrashing Fire TV Stick Lite eMMC flash
                if (hasFreshUpdates) {
                    catalogCache.save(merged)
                }

                merged
            }.recoverCatching { throw friendlyError(it) }
        }

    private suspend fun <T> fetchCategoriesBounded(
        categories: List<Category>,
        fetchOne: suspend (Category) -> List<T>?
    ): Pair<Boolean, List<T>> = coroutineScope {
        val semaphore = Semaphore(DevicePerformanceProfile.maxConcurrentCategoryFetches)
        val results = categories.map { cat ->
            async {
                semaphore.withPermit {
                    withTimeoutOrNull(PER_CATEGORY_TIMEOUT_MS) {
                        fetchOne(cat)
                    }
                }
            }
        }.awaitAll()
        var anySuccess = false
        val collected = ArrayList<T>()
        for (list in results) {
            if (list != null) {
                anySuccess = true
                collected.addAll(list)
            }
        }
        anySuccess to collected
    }

    private suspend fun fetchLiveByCategories(
        apiUrl: String,
        credentials: XtreamCredentials,
        categories: List<Category>,
        catMap: Map<String, String>,
        allowedIds: Set<String>
    ): List<LiveChannel> {
        if (categories.isEmpty()) return emptyList()
        if (categories.size <= MAX_PER_CATEGORY_REQUESTS) {
            val (anySuccess, collected) = fetchCategoriesBounded(categories) { cat ->
                streamActionWithCategory(apiUrl, credentials, "get_live_streams", cat.id) { stream ->
                    XtreamJsonParser.parseLiveChannelsStream(stream, catMap, allowedIds)
                }
            }
            if (anySuccess && collected.isNotEmpty()) return collected.distinctBy { it.streamId }
        }
        return streamAction(apiUrl, credentials, "get_live_streams") { stream ->
            XtreamJsonParser.parseLiveChannelsStream(stream, catMap, allowedIds)
        }.orEmpty()
    }

    private suspend fun fetchMoviesByCategories(
        apiUrl: String,
        credentials: XtreamCredentials,
        categories: List<Category>,
        catMap: Map<String, String>,
        allowedIds: Set<String>
    ): List<MovieItem> {
        if (categories.isEmpty()) return emptyList()
        if (categories.size <= MAX_PER_CATEGORY_REQUESTS) {
            val (anySuccess, collected) = fetchCategoriesBounded(categories) { cat ->
                streamActionWithCategory(apiUrl, credentials, "get_vod_streams", cat.id) { stream ->
                    XtreamJsonParser.parseMoviesStream(stream, catMap, allowedIds)
                }
            }
            if (anySuccess && collected.isNotEmpty()) return collected.distinctBy { it.streamId }
        }
        return streamAction(apiUrl, credentials, "get_vod_streams") { stream ->
            XtreamJsonParser.parseMoviesStream(stream, catMap, allowedIds)
        }.orEmpty()
    }

    private suspend fun fetchSeriesByCategories(
        apiUrl: String,
        credentials: XtreamCredentials,
        categories: List<Category>,
        catMap: Map<String, String>,
        allowedIds: Set<String>
    ): List<SeriesItem> {
        if (categories.isEmpty()) return emptyList()
        if (categories.size <= MAX_PER_CATEGORY_REQUESTS) {
            val (anySuccess, collected) = fetchCategoriesBounded(categories) { cat ->
                streamActionWithCategory(apiUrl, credentials, "get_series", cat.id) { stream ->
                    XtreamJsonParser.parseSeriesListStream(stream, catMap, allowedIds)
                }
            }
            if (anySuccess && collected.isNotEmpty()) return collected.distinctBy { it.seriesId }
        }
        return streamAction(apiUrl, credentials, "get_series") { stream ->
            XtreamJsonParser.parseSeriesListStream(stream, catMap, allowedIds)
        }.orEmpty()
    }

    suspend fun fetchMovieDetails(credentials: XtreamCredentials, movie: MovieItem): Result<MovieDetails> =
        withContext(Dispatchers.IO) {
            movieDetailsCache.get(movie.streamId)?.let { return@withContext Result.success(it) }
            runCatching {
                val apiUrl = XtreamUrlBuilder.playerApiUrl(credentials.serverUrl)
                val response = apiService.getVodInfo(
                    apiUrl = apiUrl,
                    username = credentials.username,
                    password = credentials.password,
                    vodId = movie.streamId
                )
                val body = if (response.isSuccessful) response.body()?.string().orEmpty() else ""
                val details = XtreamJsonParser.parseMovieDetails(body, movie)
                if (details.plot.isNotBlank() || details.cast.isNotBlank() || details.duration.isNotBlank()) {
                    movieDetailsCache.put(movie.streamId, details)
                }
                details
            }.recoverCatching { throw friendlyError(it) }
        }

    suspend fun fetchSeriesDetails(credentials: XtreamCredentials, series: SeriesItem): Result<SeriesDetails> =
        withContext(Dispatchers.IO) {
            seriesDetailsCache.get(series.seriesId)?.let { return@withContext Result.success(it) }
            runCatching {
                val apiUrl = XtreamUrlBuilder.playerApiUrl(credentials.serverUrl)
                val response = apiService.getSeriesInfo(
                    apiUrl = apiUrl,
                    username = credentials.username,
                    password = credentials.password,
                    seriesId = series.seriesId
                )
                val body = if (response.isSuccessful) response.body()?.string().orEmpty() else ""
                val details = XtreamJsonParser.parseSeriesDetails(body, series)
                if (details.seasons.isNotEmpty() || details.plot.isNotBlank()) {
                    seriesDetailsCache.put(series.seriesId, details)
                }
                details
            }.recoverCatching { throw friendlyError(it) }
        }

    suspend fun fetchShortEpg(credentials: XtreamCredentials, streamId: String): Result<List<EpgProgram>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val apiUrl = XtreamUrlBuilder.playerApiUrl(credentials.serverUrl)
                val response = apiService.getShortEpg(
                    apiUrl = apiUrl,
                    username = credentials.username,
                    password = credentials.password,
                    streamId = streamId
                )
                val body = if (response.isSuccessful) response.body()?.string().orEmpty() else ""
                XtreamJsonParser.parseShortEpg(body)
            }.recoverCatching { throw friendlyError(it) }
        }

    fun buildDirectLivePlayable(
        channel: LiveChannel,
        channelIndex: Int
    ): PlayableMedia {
        val url = channel.directSource.orEmpty()
        return PlayableMedia(
            id = channel.streamId,
            title = channel.name,
            subtitle = "LIVE • ${channel.categoryName}",
            streamUrl = url,
            artworkUrl = channel.iconUrl,
            contentType = ContentType.LIVE,
            isLive = true,
            channelIndex = channelIndex,
            containerExtension = "m3u8",
            directSource = url
        )
    }

    suspend fun buildLivePlayable(
        credentials: XtreamCredentials,
        channel: LiveChannel,
        channelIndex: Int,
        format: LiveStreamFormat
    ): PlayableMedia {
        if (com.example.data.local.BuiltInChannels.isBuiltIn(channel.streamId) &&
            !channel.directSource.isNullOrBlank()
        ) {
            return buildDirectLivePlayable(channel, channelIndex)
        }
        return PlayableMedia(
            id = channel.streamId,
            title = channel.name,
            subtitle = "LIVE • ${channel.categoryName}",
            streamUrl = XtreamUrlBuilder.buildLiveStreamUrl(credentials, channel.streamId, format),
            artworkUrl = channel.iconUrl,
            contentType = ContentType.LIVE,
            isLive = true,
            channelIndex = channelIndex,
            containerExtension = format.extension,
            directSource = channel.directSource
        )
    }

    suspend fun buildMoviePlayable(
        credentials: XtreamCredentials,
        streamId: String,
        title: String,
        subtitle: String,
        artworkUrl: String?,
        containerExtension: String
    ): PlayableMedia {
        val savedPos = mediaDao.getHistoryItem(compositeKey(ContentType.MOVIE, streamId))
            ?.takeIf { it.durationMs == 0L || (it.positionMs * 100 / it.durationMs) < 94 }
            ?.positionMs ?: 0L
        return PlayableMedia(
            id = streamId,
            title = title,
            subtitle = subtitle,
            streamUrl = XtreamUrlBuilder.buildMovieStreamUrl(credentials, streamId, containerExtension),
            artworkUrl = artworkUrl,
            contentType = ContentType.MOVIE,
            isLive = false,
            startPositionMs = savedPos,
            containerExtension = containerExtension
        )
    }

    suspend fun buildEpisodePlayable(
        credentials: XtreamCredentials,
        seriesId: String,
        seriesName: String,
        episode: EpisodeItem
    ): PlayableMedia {
        val savedPos = mediaDao.getHistoryItem(compositeKey(ContentType.EPISODE, episode.id))
            ?.takeIf { it.durationMs == 0L || (it.positionMs * 100 / it.durationMs) < 94 }
            ?.positionMs ?: 0L
        return PlayableMedia(
            id = episode.id,
            title = "$seriesName • S${episode.seasonNumber}E${episode.episodeNum}",
            subtitle = episode.title,
            streamUrl = XtreamUrlBuilder.buildEpisodeStreamUrl(
                credentials,
                episode.id,
                episode.containerExtension
            ),
            artworkUrl = episode.coverUrl,
            contentType = ContentType.EPISODE,
            isLive = false,
            startPositionMs = savedPos,
            parentSeriesId = seriesId,
            seasonNumber = episode.seasonNumber,
            episodeNumber = episode.episodeNum,
            containerExtension = episode.containerExtension,
            directSource = episode.directSource
        )
    }

    fun buildCatchUpPlayable(
        credentials: XtreamCredentials,
        channel: LiveChannel,
        program: EpgProgram
    ): PlayableMedia {
        return PlayableMedia(
            id = "${channel.streamId}_${program.startTimestamp}",
            title = program.title,
            subtitle = "Catch Up • ${channel.name} (${program.startFormatted} - ${program.endFormatted})",
            streamUrl = XtreamUrlBuilder.buildCatchUpUrl(
                credentials,
                channel.streamId,
                program.startTimestamp,
                program.archiveDurationMinutes
            ),
            artworkUrl = channel.iconUrl,
            contentType = ContentType.CATCH_UP,
            isLive = false,
            containerExtension = "m3u8"
        )
    }

    suspend fun toggleFavorite(
        id: String,
        type: ContentType,
        title: String,
        subtitle: String,
        imageUrl: String?,
        containerExtension: String = "mp4",
        categoryId: String = "",
        currentlyFavorite: Boolean
    ) {
        val key = compositeKey(type, id)
        if (currentlyFavorite) {
            mediaDao.deleteFavorite(key)
        } else {
            mediaDao.insertFavorite(
                FavoriteEntity(
                    compositeKey = key,
                    itemId = id,
                    contentType = type.key,
                    title = title,
                    subtitle = subtitle,
                    imageUrl = imageUrl,
                    containerExtension = containerExtension,
                    categoryId = categoryId
                )
            )
        }
    }

    suspend fun recordProgress(
        playable: PlayableMedia,
        positionMs: Long,
        durationMs: Long
    ) {
        val key = compositeKey(playable.contentType, playable.id)
        mediaDao.upsertHistory(
            WatchHistoryEntity(
                compositeKey = key,
                itemId = playable.id,
                contentType = playable.contentType.key,
                title = playable.title,
                subtitle = playable.subtitle,
                imageUrl = playable.artworkUrl,
                containerExtension = playable.containerExtension,
                categoryId = "",
                positionMs = if (playable.isLive) 0L else positionMs.coerceAtLeast(0L),
                durationMs = if (playable.isLive) 0L else durationMs.coerceAtLeast(0L),
                parentSeriesId = playable.parentSeriesId,
                seasonNumber = playable.seasonNumber,
                episodeNumber = playable.episodeNumber
            )
        )
    }

    suspend fun setLiveStreamFormat(format: LiveStreamFormat) = preferences.setLiveStreamFormat(format)
    suspend fun setAutoPlayNextEpisode(enabled: Boolean) = preferences.setAutoPlayNextEpisode(enabled)
    suspend fun clearWatchHistory() = mediaDao.clearHistory()
    suspend fun clearFavorites() = mediaDao.clearFavorites()

    suspend fun logout() {
        movieDetailsCache.evictAll()
        seriesDetailsCache.evictAll()
        credentialStore.clear()
        catalogCache.clear()
        mediaDao.clearHistory()
        mediaDao.clearFavorites()
        preferences.clear()
    }

    private suspend fun fetchActionText(
        apiUrl: String,
        credentials: XtreamCredentials,
        action: String
    ): String {
        val response = runCatching {
            apiService.getAction(
                apiUrl = apiUrl,
                username = credentials.username,
                password = credentials.password,
                action = action
            )
        }.getOrNull() ?: return "[]"
        return response.body()?.use { body ->
            if (response.isSuccessful) body.string() else "[]"
        } ?: "[]"
    }

    private suspend fun <T> streamAction(
        apiUrl: String,
        credentials: XtreamCredentials,
        action: String,
        parser: (InputStream) -> T
    ): T? {
        val response = runCatching {
            apiService.getAction(
                apiUrl = apiUrl,
                username = credentials.username,
                password = credentials.password,
                action = action
            )
        }.getOrNull() ?: return null
        if (!response.isSuccessful) {
            response.body()?.close()
            return null
        }
        return response.body()?.use { body ->
            runCatching { parser(body.byteStream()) }.getOrNull()
        }
    }

    private suspend fun <T> streamActionWithCategory(
        apiUrl: String,
        credentials: XtreamCredentials,
        action: String,
        categoryId: String,
        parser: (InputStream) -> T
    ): T? {
        val response = runCatching {
            apiService.getActionWithCategory(
                apiUrl = apiUrl,
                username = credentials.username,
                password = credentials.password,
                action = action,
                categoryId = categoryId
            )
        }.getOrNull() ?: return null
        if (!response.isSuccessful) {
            response.body()?.close()
            return null
        }
        return response.body()?.use { body ->
            runCatching { parser(body.byteStream()) }.getOrNull()
        }
    }

    private fun WatchHistoryEntity.toLibraryItem(): LibraryItem = LibraryItem(
        id = itemId,
        contentType = ContentType.fromKey(contentType),
        title = title,
        subtitle = subtitle,
        imageUrl = imageUrl,
        containerExtension = containerExtension,
        categoryId = categoryId,
        positionMs = positionMs,
        durationMs = durationMs,
        parentSeriesId = parentSeriesId,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        timestamp = updatedAt
    )

    private fun friendlyError(throwable: Throwable): Throwable {
        val msg = throwable.message.orEmpty()
        return when {
            throwable is IllegalArgumentException || throwable is IllegalStateException -> throwable
            throwable is javax.net.ssl.SSLException ->
                IOException("HTTPS handshake failed. Verify SSL support or use your provider's http:// URL.")
            throwable is java.net.UnknownHostException ->
                IOException("Unable to reach the server host. Verify the Server URL and internet connection.")
            throwable is java.net.SocketTimeoutException ->
                IOException("Connection timed out while contacting the provider.")
            msg.isNotBlank() -> IOException(msg)
            else -> IOException("Unable to connect to the server. Please try again.")
        }
    }

    companion object {
        private const val MAX_PER_CATEGORY_REQUESTS = 60
        private const val DETAIL_CACHE_MAX_ENTRIES = 12
        private const val PER_CATEGORY_TIMEOUT_MS = 8_000L
        private const val PER_SECTION_TIMEOUT_MS = 25_000L
        fun compositeKey(type: ContentType, id: String): String = "${type.key}:$id"
    }
}
