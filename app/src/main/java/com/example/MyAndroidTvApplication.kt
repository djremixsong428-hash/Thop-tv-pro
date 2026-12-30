package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import androidx.room.Room
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.data.local.DevicePerformanceProfile
import com.example.data.local.LocalCatalogCache
import com.example.data.remote.XtreamApiService
import com.example.data.remote.AuthorizedMoviesFeedRepository
import com.example.data.remote.ZdkSerialsRepository
import com.example.data.repository.XtreamRepository
import com.example.data.security.CredentialStore
import com.example.data.update.AppUpdateManager
import okhttp3.ConnectionPool
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Dispatcher
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import retrofit2.Retrofit
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * In-memory cookie jar for IPTV load-balancer redirects that require session cookies on HLS/VOD chunks.
 */
private class InMemoryCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, List<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isNotEmpty()) {
            store[url.host] = cookies
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        return store[url.host].orEmpty().filter { it.expiresAt >= now }
    }
}

/**
 * Requests compact WebP thumbnails when the server/CDN supports content negotiation.
 */
private class WebpAcceptInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val req = chain.request()
        return if (req.header("Accept") == null) {
            chain.proceed(req.newBuilder().header("Accept", "image/webp,image/png,image/jpeg,*/*").build())
        } else {
            chain.proceed(req)
        }
    }
}

class AppContainer(application: Application) {
    private val appContext = application.applicationContext
    private val lowRam = DevicePerformanceProfile.isLowRamDevice

    @Volatile
    private var networkInitialized = false

    val sharedConnectionPool: ConnectionPool by lazy {
        ConnectionPool(
            if (lowRam) 4 else 8,
            if (lowRam) 2 else 3,
            TimeUnit.MINUTES
        )
    }

    private val apiDispatcher: Dispatcher by lazy {
        Dispatcher().apply {
            maxRequests = if (lowRam) 4 else 8
            maxRequestsPerHost = if (lowRam) 2 else 4
        }
    }

    // Shared fast OkHttp client for API requests (lazy; NO credential logging).
    val okHttpClient: OkHttpClient by lazy {
        networkInitialized = true
        OkHttpClient.Builder()
            .dispatcher(apiDispatcher)
            .connectionPool(sharedConnectionPool)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val imageDispatcher: Dispatcher by lazy {
        Dispatcher().apply {
            maxRequests = DevicePerformanceProfile.maxConcurrentImageRequests
            maxRequestsPerHost = DevicePerformanceProfile.maxConcurrentImagePerHost
        }
    }

    // Dedicated lightweight image client with its own dispatcher so poster scrolling never blocks API calls.
    val imageOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dispatcher(imageDispatcher)
            .connectionPool(ConnectionPool(if (lowRam) 4 else 6, 2, TimeUnit.MINUTES))
            .addNetworkInterceptor(WebpAcceptInterceptor())
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    // Dedicated streaming client for Media3 ExoPlayer (lazy so cold start avoids a second pool until playback starts).
    val playerOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(InMemoryCookieJar())
            .connectionPool(ConnectionPool(if (lowRam) 2 else 4, 2, TimeUnit.MINUTES))
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl("https://placeholder.invalid/")
            .client(okHttpClient)
            .build()
    }

    private val apiService: XtreamApiService by lazy { retrofit.create(XtreamApiService::class.java) }
    val credentialStore: CredentialStore by lazy { CredentialStore(appContext) }
    val preferences: AppPreferences by lazy { AppPreferences(appContext) }
    val appUpdateManager: AppUpdateManager by lazy { AppUpdateManager(appContext, okHttpClient) }

    @Volatile
    private var zdkRepoInitialized = false
    val zdkSerialsRepository: ZdkSerialsRepository by lazy {
        zdkRepoInitialized = true
        ZdkSerialsRepository(appContext, okHttpClient)
    }

    @Volatile
    private var moviesFeedRepoInitialized = false
    val authorizedMoviesFeedRepository: AuthorizedMoviesFeedRepository by lazy {
        moviesFeedRepoInitialized = true
        AuthorizedMoviesFeedRepository(appContext, okHttpClient)
    }

    @Volatile
    private var m3uRepoInitialized = false
    val m3uPlaylistRepository: com.example.data.remote.M3uPlaylistRepository by lazy {
        m3uRepoInitialized = true
        com.example.data.remote.M3uPlaylistRepository(appContext, okHttpClient)
    }

    @Volatile
    private var stalkerRepoInitialized = false
    val stalkerPortalRepository: com.example.data.remote.StalkerPortalRepository by lazy {
        stalkerRepoInitialized = true
        com.example.data.remote.StalkerPortalRepository(appContext, okHttpClient)
    }

    private val catalogCache: LocalCatalogCache by lazy { LocalCatalogCache(appContext) }
    private val database: AppDatabase by lazy {
        Room.databaseBuilder(
            appContext,
            AppDatabase::class.java,
            "my_android_tv.db"
        )
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }

    val importedSerialsRepository: com.example.data.remote.ImportedSerialsRepository by lazy {
        com.example.data.remote.ImportedSerialsRepository(database.importedSerialDao())
    }

    val repository: XtreamRepository by lazy {
        XtreamRepository(
            apiService = apiService,
            credentialStore = credentialStore,
            mediaDao = database.mediaDao(),
            preferences = preferences,
            catalogCache = catalogCache,
            catalogCacheDao = database.catalogCacheDao()
        )
    }

    private val isEvictingPool = AtomicBoolean(false)

    fun trimIdleResources() {
        if (zdkRepoInitialized) {
            runCatching { zdkSerialsRepository.trimMemoryCache() }
        }
        if (moviesFeedRepoInitialized) {
            runCatching { authorizedMoviesFeedRepository.trimMemoryCache() }
        }
        if (m3uRepoInitialized) {
            runCatching { m3uPlaylistRepository.trimMemoryCache() }
        }
        if (stalkerRepoInitialized) {
            runCatching { stalkerPortalRepository.trimMemoryCache() }
        }
        if (!networkInitialized) return
        // evictAll() closes SSL sockets synchronously; must run off the main thread to avoid NetworkOnMainThreadException.
        if (!isEvictingPool.compareAndSet(false, true)) return
        runCatching {
            apiDispatcher.executorService.execute {
                try {
                    runCatching { sharedConnectionPool.evictAll() }
                } finally {
                    isEvictingPool.set(false)
                }
            }
        }.onFailure {
            isEvictingPool.set(false)
        }
    }
}

class MyAndroidTvApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        DevicePerformanceProfile.init(this)
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(container.imageOkHttpClient)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(DevicePerformanceProfile.imageMemoryCachePercent)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(DevicePerformanceProfile.imageDiskCacheBytes)
                    .build()
            }
            .respectCacheHeaders(false)
            .bitmapFactoryMaxParallelism(DevicePerformanceProfile.bitmapDecodeParallelism)
            .allowHardware(true)
            .allowRgb565(DevicePerformanceProfile.isLowRamDevice)
            .crossfade(false)
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Do NOT wipe memory cache on TRIM_MEMORY_UI_HIDDEN (20) — keeps returning to Thop TV instant.
        val isSeverePressure = level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE ||
            (DevicePerformanceProfile.isLowRamDevice && level == ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        if (isSeverePressure) {
            runCatching { Coil.imageLoader(this).memoryCache?.clear() }
            if (::container.isInitialized) {
                container.trimIdleResources()
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        runCatching { Coil.imageLoader(this).memoryCache?.clear() }
        if (::container.isInitialized) {
            container.trimIdleResources()
        }
    }
}
