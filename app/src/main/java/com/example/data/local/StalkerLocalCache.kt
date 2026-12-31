package com.example.data.local

import android.content.Context
import androidx.compose.ui.graphics.Color
import com.example.data.StalkerChannel
import com.example.data.StalkerGenre
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class StalkerCacheSnapshot(
    val portalUrl: String,
    val macAddress: String,
    val savedAtMs: Long,
    val genres: List<StalkerGenre>,
    val channels: List<StalkerChannel>
)

/**
 * Lightweight, atomic JSON snapshot cache for instant cold-start Stalker Portal UI.
 * Keeps launch latency at near-zero by serving the last known genres & channels immediately
 * before refreshing silently in the background.
 */
interface StalkerCacheStore {
    suspend fun loadSnapshot(): StalkerCacheSnapshot?
    suspend fun saveSnapshot(
        portalUrl: String,
        macAddress: String,
        genres: List<StalkerGenre>,
        channels: List<StalkerChannel>
    )
    suspend fun clear()
}

class StalkerLocalCache(
    private val cacheFile: File
) : StalkerCacheStore {

    constructor(context: Context) : this(
        File(context.applicationContext.filesDir, CACHE_FILE_NAME)
    )

    override suspend fun loadSnapshot(): StalkerCacheSnapshot? = withContext(Dispatchers.IO) {
        if (!cacheFile.exists() || cacheFile.length() == 0L) return@withContext null
        runCatching {
            val raw = cacheFile.readText(Charsets.UTF_8)
            val root = JSONObject(raw)
            val genresJson = root.optJSONArray("genres") ?: JSONArray()
            val genres = ArrayList<StalkerGenre>(genresJson.length())
            for (i in 0 until genresJson.length()) {
                val obj = genresJson.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val title = obj.optString("title")
                if (id.isNotBlank() && title.isNotBlank()) {
                    genres.add(
                        StalkerGenre(
                            id = id,
                            title = title,
                            alias = obj.optString("alias")
                        )
                    )
                }
            }

            val channelsJson = root.optJSONArray("channels") ?: JSONArray()
            val channels = ArrayList<StalkerChannel>(channelsJson.length())
            for (i in 0 until channelsJson.length()) {
                val obj = channelsJson.optJSONObject(i) ?: continue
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

            StalkerCacheSnapshot(
                portalUrl = root.optString("portalUrl"),
                macAddress = root.optString("macAddress"),
                savedAtMs = root.optLong("savedAtMs", 0L),
                genres = genres,
                channels = channels
            )
        }.getOrNull()
    }

    override suspend fun saveSnapshot(
        portalUrl: String,
        macAddress: String,
        genres: List<StalkerGenre>,
        channels: List<StalkerChannel>
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject().apply {
                put("portalUrl", portalUrl)
                put("macAddress", macAddress)
                put("savedAtMs", System.currentTimeMillis())

                val genresArr = JSONArray()
                genres.forEach { genre ->
                    genresArr.put(
                        JSONObject().apply {
                            put("id", genre.id)
                            put("title", genre.title)
                            put("alias", genre.alias)
                        }
                    )
                }
                put("genres", genresArr)

                val channelsArr = JSONArray()
                channels.forEach { ch ->
                    channelsArr.put(
                        JSONObject().apply {
                            put("id", ch.id)
                            put("number", ch.number)
                            put("name", ch.name)
                            put("shortLogo", ch.shortLogo)
                            put("genreId", ch.genreId)
                            put("genreTitle", ch.genreTitle)
                            put("cmd", ch.cmd)
                            put("logoUrl", ch.logoUrl.orEmpty())
                            val colorsArr = JSONArray()
                            ch.badgeColors.forEach { c -> colorsArr.put(c.value.toLong()) }
                            put("badgeColors", colorsArr)
                        }
                    )
                }
                put("channels", channelsArr)
            }

            cacheFile.parentFile?.mkdirs()
            val tempFile = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
            tempFile.writeText(root.toString(), Charsets.UTF_8)
            if (cacheFile.exists()) {
                cacheFile.delete()
            }
            tempFile.renameTo(cacheFile)
        }
        Unit
    }

    override suspend fun clear() = withContext(Dispatchers.IO) {
        runCatching {
            if (cacheFile.exists()) cacheFile.delete()
        }
        Unit
    }

    companion object {
        const val CACHE_FILE_NAME = "stalker_portal_snapshot.json"
        private val DefaultBadgeColors = listOf(
            listOf(Color(0xFFFF8C00), Color(0xFFE52D27)),
            listOf(Color(0xFF4A00E0), Color(0xFF8E2DE2)),
            listOf(Color(0xFFD31027), Color(0xFFEA384D)),
            listOf(Color(0xFF11998E), Color(0xFF38EF7D))
        )
    }
}
