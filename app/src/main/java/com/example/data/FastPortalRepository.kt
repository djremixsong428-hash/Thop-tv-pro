package com.example.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

@Immutable
data class PortalSnapshot(
    val portalUrl: String,
    val macAddress: String,
    val savedAtMs: Long,
    val genres: List<StalkerGenre>,
    val channels: List<StalkerChannel>,
    val favorites: Set<String>,
    val recentlyWatchedIds: List<String>
)

/**
 * High-speed Stalker Portal repository designed for instant frame-1 TV launches:
 * - Persists genres, channels, favorites, and recently watched IDs in a single atomic JSON snapshot.
 * - Uses short OkHttp connect/read timeouts so background sync never stalls the UI.
 * - Syncs handshake -> get_profile -> get_genres -> get_all_channels off the main thread.
 * - Calls create_link exclusively inside resolveStreamUrl(channel) on explicit user click.
 */
class FastPortalRepository(
    private val snapshotFile: File,
    val stalkerClient: StalkerClient = StalkerClient(
        rawBaseUrl = StalkerClient.DEFAULT_BASE_URL,
        macAddress = StalkerClient.DEFAULT_MAC_ADDRESS,
        okHttpClient = fastOkHttpClient()
    )
) {
    constructor(
        context: Context,
        baseUrl: String = StalkerClient.DEFAULT_BASE_URL,
        macAddress: String = StalkerClient.DEFAULT_MAC_ADDRESS
    ) : this(
        snapshotFile = File(context.applicationContext.filesDir, SNAPSHOT_FILE_NAME),
        stalkerClient = StalkerClient(
            rawBaseUrl = baseUrl,
            macAddress = macAddress,
            okHttpClient = fastOkHttpClient()
        )
    )

    @Volatile
    private var lastToken: String = ""

    /** Instant disk read for frame-1 UI paint (genres, channels, favorites, recently watched). */
    suspend fun loadSnapshot(): PortalSnapshot? = withContext(Dispatchers.IO) {
        if (!snapshotFile.exists() || snapshotFile.length() == 0L) return@withContext null
        runCatching {
            val root = JSONObject(snapshotFile.readText(Charsets.UTF_8))

            val genresArr = root.optJSONArray("genres") ?: JSONArray()
            val genres = ArrayList<StalkerGenre>(genresArr.length())
            for (i in 0 until genresArr.length()) {
                val obj = genresArr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val title = obj.optString("title")
                if (id.isNotBlank() && title.isNotBlank()) {
                    genres.add(StalkerGenre(id = id, title = title, alias = obj.optString("alias")))
                }
            }

            val channelsArr = root.optJSONArray("channels") ?: JSONArray()
            val channels = ArrayList<StalkerChannel>(channelsArr.length())
            for (i in 0 until channelsArr.length()) {
                val obj = channelsArr.optJSONObject(i) ?: continue
                val colorsArr = obj.optJSONArray("badgeColors")
                val badgeColors = if (colorsArr != null && colorsArr.length() >= 2) {
                    List(colorsArr.length()) { idx -> Color(colorsArr.optLong(idx).toULong()) }
                } else {
                    DefaultBadgeColors[i % DefaultBadgeColors.size]
                }
                channels.add(
                    StalkerChannel(
                        id = obj.optString("id"),
                        number = obj.optInt("number", i + 1),
                        name = obj.optString("name"),
                        shortLogo = obj.optString("shortLogo"),
                        genreId = obj.optString("genreId"),
                        genreTitle = obj.optString("genreTitle"),
                        cmd = obj.optString("cmd"),
                        logoUrl = obj.optString("logoUrl").takeIf { it.isNotBlank() },
                        badgeColors = badgeColors
                    )
                )
            }

            val favArr = root.optJSONArray("favorites") ?: JSONArray()
            val favorites = LinkedHashSet<String>(favArr.length())
            for (i in 0 until favArr.length()) {
                favArr.optString(i).takeIf { it.isNotBlank() }?.let(favorites::add)
            }

            val recentArr = root.optJSONArray("recentlyWatchedIds") ?: JSONArray()
            val recent = ArrayList<String>(recentArr.length())
            for (i in 0 until recentArr.length()) {
                recentArr.optString(i).takeIf { it.isNotBlank() }?.let(recent::add)
            }

            PortalSnapshot(
                portalUrl = root.optString("portalUrl").ifBlank { stalkerClient.baseUrl },
                macAddress = root.optString("macAddress").ifBlank { stalkerClient.normalizedMac },
                savedAtMs = root.optLong("savedAtMs", 0L),
                genres = genres,
                channels = channels,
                favorites = favorites,
                recentlyWatchedIds = recent
            )
        }.getOrNull()
    }

    /**
     * Background Stalker Portal sync: handshake -> get_profile -> get_genres -> get_all_channels.
     * Preserves existing favorites and recently watched IDs inside the saved snapshot.
     */
    suspend fun syncCatalog(
        currentFavorites: Set<String>,
        currentRecentIds: List<String>,
        forceHandshake: Boolean = false
    ): Result<StalkerCatalog> = withContext(Dispatchers.IO) {
        val result = stalkerClient.fetchCatalog(forceHandshake = forceHandshake)
        result.onSuccess { catalog ->
            lastToken = catalog.token
            if (catalog.channels.isNotEmpty()) {
                writeSnapshot(
                    genres = catalog.genres,
                    channels = catalog.channels,
                    favorites = currentFavorites,
                    recentlyWatchedIds = currentRecentIds
                )
            }
        }
        result
    }

    /** Persist updated favorites and recently watched list without touching the network. */
    suspend fun saveUserState(
        genres: List<StalkerGenre>,
        channels: List<StalkerChannel>,
        favorites: Set<String>,
        recentlyWatchedIds: List<String>
    ) = withContext(Dispatchers.IO) {
        writeSnapshot(
            genres = genres,
            channels = channels,
            favorites = favorites,
            recentlyWatchedIds = recentlyWatchedIds
        )
    }

    /**
     * Resolves a playable stream URL via Stalker create_link.
     * MUST only be called when the user explicitly clicks "Watch Live" or a channel card.
     */
    suspend fun resolveStreamUrl(channel: StalkerChannel): Result<String> =
        stalkerClient.createLink(cmd = channel.cmd, token = lastToken)

    fun playerHeaders(): Map<String, String> = stalkerClient.playerHeaders()

    private fun writeSnapshot(
        genres: List<StalkerGenre>,
        channels: List<StalkerChannel>,
        favorites: Set<String>,
        recentlyWatchedIds: List<String>
    ) {
        runCatching {
            val root = JSONObject().apply {
                put("portalUrl", stalkerClient.baseUrl)
                put("macAddress", stalkerClient.normalizedMac)
                put("savedAtMs", System.currentTimeMillis())

                put("genres", JSONArray().apply {
                    genres.forEach { g ->
                        put(JSONObject().apply {
                            put("id", g.id)
                            put("title", g.title)
                            put("alias", g.alias)
                        })
                    }
                })

                put("channels", JSONArray().apply {
                    channels.forEach { ch ->
                        put(JSONObject().apply {
                            put("id", ch.id)
                            put("number", ch.number)
                            put("name", ch.name)
                            put("shortLogo", ch.shortLogo)
                            put("genreId", ch.genreId)
                            put("genreTitle", ch.genreTitle)
                            put("cmd", ch.cmd)
                            put("logoUrl", ch.logoUrl.orEmpty())
                            put("badgeColors", JSONArray().apply {
                                ch.badgeColors.forEach { c -> put(c.value.toLong()) }
                            })
                        })
                    }
                })

                put("favorites", JSONArray().apply {
                    favorites.forEach { put(it) }
                })

                put("recentlyWatchedIds", JSONArray().apply {
                    recentlyWatchedIds.take(MAX_RECENT_ITEMS).forEach { put(it) }
                })
            }

            snapshotFile.parentFile?.mkdirs()
            val tmp = File(snapshotFile.parentFile, "${snapshotFile.name}.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (snapshotFile.exists()) snapshotFile.delete()
            tmp.renameTo(snapshotFile)
        }
    }

    companion object {
        const val SNAPSHOT_FILE_NAME = "nextgen_fast_portal_snapshot.json"
        private const val MAX_RECENT_ITEMS = 16
        const val CONNECT_TIMEOUT_SECONDS = 5L
        const val READ_TIMEOUT_SECONDS = 8L
        const val WRITE_TIMEOUT_SECONDS = 5L

        private val DefaultBadgeColors = listOf(
            listOf(Color(0xFFFFB300), Color(0xFFFF3D00)),
            listOf(Color(0xFF4A00E0), Color(0xFF8E2DE2)),
            listOf(Color(0xFFD31027), Color(0xFFEA384D)),
            listOf(Color(0xFF11998E), Color(0xFF38EF7D))
        )

        fun fastOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }
}
