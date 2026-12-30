package com.example.data.repository

import android.util.LruCache
import com.example.data.local.AppPreferences
import com.example.data.local.CatalogCacheDao
import com.example.data.local.DevicePerformanceProfile
import com.example.data.local.FavoriteEntity
import com.example.data.local.LocalCatalogCache
import com.example.data.local.MediaDao
import com.example.data.local.WatchHistoryEntity
import com.example.data.local.toCacheEntity
import com.example.data.local.toDomain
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import retrofit2.Response
import java.io.IOException
import java.io.InputStream

enum class CatalogSection {
    LIVE,
    MOVIES,
    SERIES
}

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
    private val catalogCache: LocalCatalogCache,
    private val catalogCacheDao: CatalogCacheDao? = null
) {
    // Small bounded in-memory caches prevent duplicate detail HTTP requests without bloating RAM
    private val movieDetailsCache = LruCache<String, MovieDetails>(DETAIL_CACHE_MAX_ENTRIES)
    private val seriesDetailsCache = LruCache<String, SeriesDetails>(DETAIL_CACHE_MAX_ENTRIES)

    // Request deduplication mutexes prevent overlapping duplicate API calls
    private val authMutex = Mutex()
    private val fullCatalogMutex = Mutex()
    private val sectionMutexes = mapOf(
        CatalogSection.LIVE to Mutex(),
        CatalogSection.MOVIES to Mutex(),
        CatalogSection.SERIES to Mutex()
    )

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
        // 1. Prefer Room SQLite cache (indexed queries, fast partial hydration)
        val dao = catalogCacheDao
        if (dao != null) {
            val roomSnapshot = runCatching { loadCatalogFromRoom(dao) }.getOrNull()
            if (roomSnapshot != null && (
                    roomSnapshot.liveChannels.isNotEmpty() ||
                        roomSnapshot.movies.isNotEmpty() ||
                        roomSnapshot.series.isNotEmpty()
                    )
            ) {
                return@withContext roomSnapshot
            }
        }
        // 2. Fallback to LocalCatalogCache streaming JSON file & opportunistically backfill Room
        val legacy = catalogCache.load()
        if (legacy != null && dao != null && (
                legacy.liveChannels.isNotEmpty() ||
                    legacy.movies.isNotEmpty() ||
                    legacy.series.isNotEmpty()
                )
        ) {
            runCatching { saveCatalogToRoom(dao, legacy) }
        }
        legacy
    }

    private suspend fun loadCatalogFromRoom(dao: CatalogCacheDao): CatalogSnapshot {
        val allCats = dao.getAllCategories()
        val liveCats = allCats.filter { it.section == "LIVE" }.map { it.toDomain() }
        val movieCats = allCats.filter { it.section == "MOVIES" }.map { it.toDomain() }
        val seriesCats = allCats.filter { it.section == "SERIES" }.map { it.toDomain() }
        val liveChannels = dao.getAllLiveChannels().map { it.toDomain() }
        val movies = dao.getAllMovies().map { it.toDomain() }
        val series = dao.getAllSeries().map { it.toDomain() }
        return CatalogSnapshot(
            liveCategories = liveCats,
            liveChannels = liveChannels,
            movieCategories = movieCats,
            movies = movies,
            seriesCategories = seriesCats,
            series = series
        )
    }

    private suspend fun saveCatalogToRoom(dao: CatalogCacheDao, snapshot: CatalogSnapshot) {
        val allCats = buildList {
            snapshot.liveCategories.forEachIndexed { i, c -> add(c.toCacheEntity("LIVE", i)) }
            snapshot.movieCategories.forEachIndexed { i, c -> add(c.toCacheEntity("MOVIES", i)) }
            snapshot.seriesCategories.forEachIndexed { i, c -> add(c.toCacheEntity("SERIES", i)) }
        }
        dao.replaceAll(
            categories = allCats,
            liveChannels = snapshot.liveChannels.map { it.toCacheEntity() },
            movies = snapshot.movies.map { it.toCacheEntity() },
            series = snapshot.series.map { it.toCacheEntity() }
        )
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

            if (!authMutex.tryLock()) {
                return@withContext Result.failure(IOException("Authentication already in progress."))
            }
            try {
                var lastError: Throwable? = null
                for (baseUrl in candidateBaseUrls) {
                    try {
                        val apiUrl = XtreamUrlBuilder.playerApiUrl(baseUrl)
                        val response = executeWithRetry {
                            apiService.authenticate(apiUrl, cleanUser, cleanPass)
                        } ?: throw IOException("Unable to reach server. Please check your internet connection.")
                        if (!response.isSuccessful) {
                            throw IOException("Server returned HTTP ${response.code()}. Please check the server URL and credentials.")
                        }
                        val raw = response.body()?.use { it.string() }.orEmpty()
                        val account = XtreamJsonParser.parseAuth(raw, baseUrl).getOrThrow()
                        credentialStore.saveCredentials(
                            XtreamCredentials(
                                serverUrl = baseUrl,
                                username = cleanUser,
                                password = cleanPass
                            )
                        )
                        return@withContext Result.success(account)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Throwable) {
                        lastError = e
                        // Do not fall back to HTTP on explicit auth rejection (wrong username/password/expired)
                        if (e is IllegalStateException) {
                            return@withContext Result.failure(friendlyError(e))
                        }
                    }
                }
                Result.failure(friendlyError(lastError ?: IOException("Unable to connect to the server.")))
            } finally {
                authMutex.unlock()
            }
        }

    data class SectionLoadResult(
        val snapshot: CatalogSnapshot,
        val hasItems: Boolean,
        val skippedDuplicate: Boolean = false
    )

    /**
     * Lazy per-section loader: fetches ONLY Live TV, Movies, or Series on demand
     * and persists the section into Room so opening one tab never downloads the entire IPTV catalog.
     */
    suspend fun loadSectionCatalog(
        credentials: XtreamCredentials,
        section: CatalogSection,
        existingCatalog: CatalogSnapshot? = null
    ): Result<CatalogSnapshot> =
        loadSectionCatalogDetailed(credentials, section, existingCatalog).map { it.snapshot }

    suspend fun loadSectionCatalogDetailed(
        credentials: XtreamCredentials,
        section: CatalogSection,
        existingCatalog: CatalogSnapshot? = null
    ): Result<SectionLoadResult> = withContext(Dispatchers.IO) {
        val mutex = sectionMutexes.getValue(section)
        if (!mutex.tryLock()) {
            // Duplicate request prevented: report skippedDuplicate so caller never locks loadedSections prematurely
            val current = existingCatalog ?: CatalogSnapshot()
            return@withContext Result.success(
                SectionLoadResult(snapshot = current, hasItems = false, skippedDuplicate = true)
            )
        }
        try {
            runCatching {
                val apiUrl = XtreamUrlBuilder.playerApiUrl(credentials.serverUrl)
                var merged = existingCatalog ?: CatalogSnapshot()
                var hasItems = false
                when (section) {
                    CatalogSection.LIVE -> {
                        val cats = XtreamJsonParser.parseCategories(
                            fetchActionTextStrict(apiUrl, credentials, "get_live_categories"),
                            ContentType.LIVE
                        ).filter { com.example.data.remote.HindiMarathiFilter.isAllowedCategory(it.name) }
                        val catMap = cats.associate { it.id to it.name }
                        val channels = if (cats.isEmpty()) {
                            emptyList()
                        } else {
                            withTimeoutOrNull(PER_SECTION_TIMEOUT_MS) {
                                fetchLiveByCategories(apiUrl, credentials, cats, catMap, catMap.keys)
                            } ?: throw java.net.SocketTimeoutException("Timed out loading Live TV channels.")
                        }
                        if (channels.isNotEmpty()) {
                            hasItems = true
                            val usedIds = channels.mapTo(HashSet()) { it.categoryId }
                            val usedCats = cats.filter { it.id in usedIds }
                            merged = merged.copy(liveCategories = usedCats, liveChannels = channels)
                            catalogCacheDao?.replaceLive(
                                categories = usedCats.mapIndexed { i, c -> c.toCacheEntity("LIVE", i) },
                                channels = channels.map { it.toCacheEntity() }
                            )
                            catalogCache.save(merged)
                        }
                    }
                    CatalogSection.MOVIES -> {
                        val cats = XtreamJsonParser.parseCategories(
                            fetchActionTextStrict(apiUrl, credentials, "get_vod_categories"),
                            ContentType.MOVIE
                        ).filter { com.example.data.remote.HindiMarathiFilter.isAllowedCategory(it.name) }
                        val catMap = cats.associate { it.id to it.name }
                        val movies = if (cats.isEmpty()) {
                            emptyList()
                        } else {
                            (withTimeoutOrNull(PER_SECTION_TIMEOUT_MS) {
                                fetchMoviesByCategories(apiUrl, credentials, cats, catMap, catMap.keys)
                            } ?: throw java.net.SocketTimeoutException("Timed out loading movies."))
                                .map { it to (it.streamId.toLongOrNull() ?: 0L) }
                                .sortedWith(
                                    compareByDescending<Pair<MovieItem, Long>> { it.first.added }
                                        .thenByDescending { it.second }
                                )
                                .map { it.first }
                        }
                        if (movies.isNotEmpty()) {
                            hasItems = true
                            val usedIds = movies.mapTo(HashSet()) { it.categoryId }
                            val usedCats = cats.filter { it.id in usedIds }
                            merged = merged.copy(movieCategories = usedCats, movies = movies)
                            catalogCacheDao?.replaceMovies(
                                categories = usedCats.mapIndexed { i, c -> c.toCacheEntity("MOVIES", i) },
                                movies = movies.map { it.toCacheEntity() }
                            )
                            catalogCache.save(merged)
                        }
                    }
                    CatalogSection.SERIES -> {
                        val cats = XtreamJsonParser.parseCategories(
                            fetchActionTextStrict(apiUrl, credentials, "get_series_categories"),
                            ContentType.SERIES
                        ).filter { com.example.data.remote.HindiMarathiFilter.isAllowedCategory(it.name) }
                        val catMap = cats.associate { it.id to it.name }
                        val series = if (cats.isEmpty()) {
                            emptyList()
                        } else {
                            (withTimeoutOrNull(PER_SECTION_TIMEOUT_MS) {
                                fetchSeriesByCategories(apiUrl, credentials, cats, catMap, catMap.keys)
                            } ?: throw java.net.SocketTimeoutException("Timed out loading TV serials."))
                                .map { it to (it.seriesId.toLongOrNull() ?: 0L) }
                                .sortedWith(
                                    compareByDescending<Pair<SeriesItem, Long>> { it.first.lastModified }
                                        .thenByDescending { it.second }
                                )
                                .map { it.first }
                        }
                        if (series.isNotEmpty()) {
                            hasItems = true
                            val usedIds = series.mapTo(HashSet()) { it.categoryId }
                            val usedCats = cats.filter { it.id in usedIds }
                            merged = merged.copy(seriesCategories = usedCats, series = series)
                            catalogCacheDao?.replaceSeries(
                                categories = usedCats.mapIndexed { i, c -> c.toCacheEntity("SERIES", i) },
                                series = series.map { it.toCacheEntity() }
                            )
                            catalogCache.save(merged)
                        }
                    }
                }
                SectionLoadResult(snapshot = merged, hasItems = hasItems, skippedDuplicate = false)
            }.recoverCatching { throw friendlyError(it) }
        } finally {
            mutex.unlock()
        }
    }

    suspend fun loadFullCatalog(
        credentials: XtreamCredentials,
        existingCatalog: CatalogSnapshot? = null,
        onPartialUpdate: ((CatalogSnapshot) -> Unit)? = null
    ): Result<CatalogSnapshot> =
        withContext(Dispatchers.IO) {
            if (!fullCatalogMutex.tryLock()) {
                return@withContext Result.success(existingCatalog ?: CatalogSnapshot())
            }
            try {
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

                // Write Room + JSON catalog cache ONCE per sync to avoid thrashing flash storage
                if (hasFreshUpdates) {
                    catalogCacheDao?.let { dao -> runCatching { saveCatalogToRoom(dao, merged) } }
                    catalogCache.save(merged)
                }

                merged
                }.recoverCatching { throw friendlyError(it) }
            } finally {
                fullCatalogMutex.unlock()
            }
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
                val response = executeWithRetry {
                    apiService.getVodInfo(
                        apiUrl = apiUrl,
                        username = credentials.username,
                        password = credentials.password,
                        vodId = movie.streamId
                    )
                } ?: throw IOException("Unable to reach provider while loading movie details.")
                if (!response.isSuccessful) {
                    response.errorBody()?.close()
                    response.body()?.close()
                    throw IOException("Provider returned HTTP ${response.code()} for movie details.")
                }
                val body = response.body()?.use { it.string() }.orEmpty()
                if (body.isBlank()) throw IOException("Provider returned empty movie details.")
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
                val response = executeWithRetry {
                    apiService.getSeriesInfo(
                        apiUrl = apiUrl,
                        username = credentials.username,
                        password = credentials.password,
                        seriesId = series.seriesId
                    )
                } ?: throw IOException("Unable to reach provider while loading episodes.")
                if (!response.isSuccessful) {
                    response.errorBody()?.close()
                    response.body()?.close()
                    throw IOException("Provider returned HTTP ${response.code()} for series episodes.")
                }
                val body = response.body()?.use { it.string() }.orEmpty()
                if (body.isBlank()) throw IOException("Provider returned empty series details.")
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
            directSource = url,
            httpUserAgent = channel.httpUserAgent,
            httpReferer = channel.httpReferer
        )
    }

    suspend fun buildLivePlayable(
        credentials: XtreamCredentials,
        channel: LiveChannel,
        channelIndex: Int,
        format: LiveStreamFormat
    ): PlayableMedia {
        val isDirectChannel = (
            com.example.data.local.BuiltInChannels.isBuiltIn(channel.streamId) ||
                com.example.data.remote.M3uPlaylistParser.isM3uChannel(channel.streamId)
            ) && !channel.directSource.isNullOrBlank()
        if (isDirectChannel) {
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
            directSource = channel.directSource,
            httpUserAgent = channel.httpUserAgent,
            httpReferer = channel.httpReferer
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
        catalogCacheDao?.let { runCatching { it.clearAll() } }
        mediaDao.clearHistory()
        mediaDao.clearFavorites()
        preferences.clear()
    }

    /**
     * Retries transient network errors, timeouts, and HTTP 5xx responses with bounded exponential backoff.
     * Never retries HTTP 4xx, auth errors, or coroutine cancellations.
     */
    private suspend fun <T> executeWithRetry(
        maxAttempts: Int = MAX_RETRY_ATTEMPTS,
        block: suspend () -> Response<T>
    ): Response<T>? {
        var delayMs = INITIAL_RETRY_DELAY_MS
        repeat(maxAttempts) { attempt ->
            try {
                val response = block()
                if (response.code() in 500..599 && attempt < maxAttempts - 1) {
                    response.errorBody()?.close()
                    response.body()?.let { if (it is java.io.Closeable) runCatching { it.close() } }
                    delay(delayMs)
                    delayMs = (delayMs * 2L).coerceAtMost(MAX_RETRY_DELAY_MS)
                } else {
                    return response
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: IOException) {
                if (attempt >= maxAttempts - 1) return null
                delay(delayMs)
                delayMs = (delayMs * 2L).coerceAtMost(MAX_RETRY_DELAY_MS)
            }
        }
        return null
    }

    private suspend fun fetchActionText(
        apiUrl: String,
        credentials: XtreamCredentials,
        action: String
    ): String {
        val response = executeWithRetry {
            apiService.getAction(
                apiUrl = apiUrl,
                username = credentials.username,
                password = credentials.password,
                action = action
            )
        } ?: return "[]"
        return response.body()?.use { body ->
            if (response.isSuccessful) body.string() else "[]"
        } ?: "[]"
    }

    private suspend fun fetchActionTextStrict(
        apiUrl: String,
        credentials: XtreamCredentials,
        action: String
    ): String {
        val response = executeWithRetry {
            apiService.getAction(
                apiUrl = apiUrl,
                username = credentials.username,
                password = credentials.password,
                action = action
            )
        } ?: throw IOException("Unable to reach provider. Check your connection and retry.")
        if (!response.isSuccessful) {
            response.errorBody()?.close()
            response.body()?.close()
            throw IOException("Provider returned HTTP ${response.code()} while loading catalog.")
        }
        return response.body()?.use { it.string() }
            ?: throw IOException("Provider returned an empty response.")
    }

    private suspend fun <T> streamAction(
        apiUrl: String,
        credentials: XtreamCredentials,
        action: String,
        parser: (InputStream) -> T
    ): T? {
        val response = executeWithRetry {
            apiService.getAction(
                apiUrl = apiUrl,
                username = credentials.username,
                password = credentials.password,
                action = action
            )
        } ?: return null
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
        val response = executeWithRetry {
            apiService.getActionWithCategory(
                apiUrl = apiUrl,
                username = credentials.username,
                password = credentials.password,
                action = action,
                categoryId = categoryId
            )
        } ?: return null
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
        private const val MAX_RETRY_ATTEMPTS = 3
        private const val INITIAL_RETRY_DELAY_MS = 350L
        private const val MAX_RETRY_DELAY_MS = 1_200L
        fun compositeKey(type: ContentType, id: String): String = "${type.key}:$id"
    }
}
