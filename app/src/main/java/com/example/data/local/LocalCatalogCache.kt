package com.example.data.local

import android.content.Context
import android.util.JsonReader
import android.util.JsonToken
import android.util.JsonWriter
import com.example.data.model.Category
import com.example.data.model.ContentType
import com.example.data.model.LiveChannel
import com.example.data.model.MovieItem
import com.example.data.model.SeriesItem
import com.example.data.repository.CatalogSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter

/**
 * Low-memory streaming local snapshot cache using JsonReader/JsonWriter for
 * instant cold-start Home screen rendering on 1 GB RAM Fire TV Stick Lite devices.
 * Stores no user credentials (only filtered Hindi/Marathi metadata) and is cleared on logout.
 */
class LocalCatalogCache(context: Context) {

    private val cacheFile: File = File(context.cacheDir, "thop_tv_catalog_cache.json")

    suspend fun load(): CatalogSnapshot? = withContext(Dispatchers.IO) {
        if (!cacheFile.exists()) return@withContext null
        try {
            if (cacheFile.length() > DevicePerformanceProfile.catalogCacheMaxBytes) {
                cacheFile.delete()
                return@withContext null
            }
            var filterVersion = 0
            var liveCategories: List<Category> = emptyList()
            var liveChannels: List<LiveChannel> = emptyList()
            var movieCategories: List<Category> = emptyList()
            var movies: List<MovieItem> = emptyList()
            var seriesCategories: List<Category> = emptyList()
            var series: List<SeriesItem> = emptyList()

            JsonReader(InputStreamReader(BufferedInputStream(cacheFile.inputStream(), 16 * 1024), Charsets.UTF_8)).use { reader ->
                if (reader.peek() != JsonToken.BEGIN_OBJECT) return@withContext null
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "filterVersion" -> filterVersion = reader.nextIntSafe()
                        "liveCategories" -> liveCategories = reader.readCategories(ContentType.LIVE)
                        "liveChannels" -> liveChannels = reader.readLiveChannels()
                        "movieCategories" -> movieCategories = reader.readCategories(ContentType.MOVIE)
                        "movies" -> movies = reader.readMovies()
                        "seriesCategories" -> seriesCategories = reader.readCategories(ContentType.SERIES)
                        "series" -> series = reader.readSeries()
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
            }

            if (filterVersion < FILTER_VERSION) {
                runCatching { cacheFile.delete() }
                return@withContext null
            }
            CatalogSnapshot(
                liveCategories = liveCategories,
                liveChannels = liveChannels,
                movieCategories = movieCategories,
                movies = movies,
                seriesCategories = seriesCategories,
                series = series
            )
        } catch (_: Throwable) {
            runCatching { cacheFile.delete() }
            null
        }
    }

    suspend fun save(snapshot: CatalogSnapshot) = withContext(Dispatchers.IO) {
        val tempFile = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
        try {
            JsonWriter(OutputStreamWriter(BufferedOutputStream(tempFile.outputStream(), 16 * 1024), Charsets.UTF_8)).use { writer ->
                writer.beginObject()
                writer.name("filterVersion").value(FILTER_VERSION)
                writer.name("liveCategories").writeCategories(snapshot.liveCategories)
                writer.name("liveChannels").writeLiveChannels(snapshot.liveChannels)
                writer.name("movieCategories").writeCategories(snapshot.movieCategories)
                writer.name("movies").writeMovies(snapshot.movies)
                writer.name("seriesCategories").writeCategories(snapshot.seriesCategories)
                writer.name("series").writeSeries(snapshot.series)
                writer.endObject()
            }
            if (tempFile.length() <= DevicePerformanceProfile.catalogCacheMaxBytes) {
                if (cacheFile.exists()) cacheFile.delete()
                tempFile.renameTo(cacheFile)
            } else {
                tempFile.delete()
            }
        } catch (_: Throwable) {
            runCatching { tempFile.delete() }
        }
    }

    fun cacheAgeMs(): Long? {
        if (!cacheFile.exists() || cacheFile.length() <= 0L) return null
        val age = System.currentTimeMillis() - cacheFile.lastModified()
        return if (age >= 0L) age else null
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        runCatching { if (cacheFile.exists()) cacheFile.delete() }
    }

    private fun JsonWriter.writeCategories(items: List<Category>) {
        beginArray()
        for (c in items) {
            beginObject()
            name("id").value(c.id)
            name("name").value(c.name)
            endObject()
        }
        endArray()
    }

    private fun JsonWriter.writeLiveChannels(items: List<LiveChannel>) {
        beginArray()
        for (ch in items) {
            beginObject()
            name("streamId").value(ch.streamId)
            name("num").value(ch.num)
            name("name").value(ch.name)
            ch.iconUrl?.takeIf { it.isNotEmpty() }?.let { name("iconUrl").value(it) }
            name("categoryId").value(ch.categoryId)
            name("categoryName").value(ch.categoryName)
            ch.epgChannelId?.takeIf { it.isNotEmpty() }?.let { name("epgChannelId").value(it) }
            if (ch.tvArchive) name("tvArchive").value(true)
            if (ch.tvArchiveDurationDays != 0) name("tvArchiveDurationDays").value(ch.tvArchiveDurationDays)
            ch.directSource?.takeIf { it.isNotEmpty() }?.let { name("directSource").value(it) }
            endObject()
        }
        endArray()
    }

    private fun JsonWriter.writeMovies(items: List<MovieItem>) {
        beginArray()
        for (m in items) {
            beginObject()
            name("streamId").value(m.streamId)
            name("name").value(m.name)
            m.posterUrl?.takeIf { it.isNotEmpty() }?.let { name("posterUrl").value(it) }
            m.backdropUrl?.takeIf { it.isNotEmpty() }?.let { name("backdropUrl").value(it) }
            name("categoryId").value(m.categoryId)
            name("categoryName").value(m.categoryName)
            m.rating?.takeIf { it.isNotEmpty() }?.let { name("rating").value(it) }
            if (m.containerExtension != "mp4") name("containerExtension").value(m.containerExtension)
            m.year?.takeIf { it.isNotEmpty() }?.let { name("year").value(it) }
            if (m.added != 0L) name("added").value(m.added)
            m.directSource?.takeIf { it.isNotEmpty() }?.let { name("directSource").value(it) }
            endObject()
        }
        endArray()
    }

    private fun JsonWriter.writeSeries(items: List<SeriesItem>) {
        beginArray()
        for (s in items) {
            beginObject()
            name("seriesId").value(s.seriesId)
            name("name").value(s.name)
            s.coverUrl?.takeIf { it.isNotEmpty() }?.let { name("coverUrl").value(it) }
            s.backdropUrl?.takeIf { it.isNotEmpty() }?.let { name("backdropUrl").value(it) }
            name("categoryId").value(s.categoryId)
            name("categoryName").value(s.categoryName)
            if (s.plot.isNotEmpty()) name("plot").value(s.plot)
            if (s.genre.isNotEmpty()) name("genre").value(s.genre)
            if (s.releaseDate.isNotEmpty()) name("releaseDate").value(s.releaseDate)
            if (s.rating.isNotEmpty()) name("rating").value(s.rating)
            if (s.lastModified != 0L) name("lastModified").value(s.lastModified)
            endObject()
        }
        endArray()
    }

    private fun JsonReader.readCategories(type: ContentType): List<Category> {
        if (peek() != JsonToken.BEGIN_ARRAY) {
            skipValue()
            return emptyList()
        }
        val list = ArrayList<Category>()
        beginArray()
        while (hasNext()) {
            var id = ""
            var name = ""
            beginObject()
            while (hasNext()) {
                when (nextName()) {
                    "id" -> id = nextStringSafe()
                    "name" -> name = nextStringSafe()
                    else -> skipValue()
                }
            }
            endObject()
            if (id.isNotEmpty()) list.add(Category(id, name, type))
        }
        endArray()
        return list
    }

    private fun JsonReader.readLiveChannels(): List<LiveChannel> {
        if (peek() != JsonToken.BEGIN_ARRAY) {
            skipValue()
            return emptyList()
        }
        val list = ArrayList<LiveChannel>()
        beginArray()
        while (hasNext()) {
            var streamId = ""
            var num = 0
            var name = ""
            var iconUrl: String? = null
            var categoryId = ""
            var categoryName = ""
            var epgChannelId: String? = null
            var tvArchive = false
            var tvArchiveDurationDays = 0
            var directSource: String? = null
            beginObject()
            while (hasNext()) {
                when (nextName()) {
                    "streamId" -> streamId = nextStringSafe()
                    "num" -> num = nextIntSafe()
                    "name" -> name = nextStringSafe()
                    "iconUrl" -> iconUrl = nextStringSafe().ifBlank { null }
                    "categoryId" -> categoryId = nextStringSafe()
                    "categoryName" -> categoryName = nextStringSafe()
                    "epgChannelId" -> epgChannelId = nextStringSafe().ifBlank { null }
                    "tvArchive" -> tvArchive = nextBooleanSafe()
                    "tvArchiveDurationDays" -> tvArchiveDurationDays = nextIntSafe()
                    "directSource" -> directSource = nextStringSafe().ifBlank { null }
                    else -> skipValue()
                }
            }
            endObject()
            if (streamId.isNotEmpty()) {
                list.add(
                    LiveChannel(
                        streamId = streamId,
                        num = num,
                        name = name,
                        iconUrl = iconUrl,
                        categoryId = categoryId,
                        categoryName = categoryName,
                        epgChannelId = epgChannelId,
                        tvArchive = tvArchive,
                        tvArchiveDurationDays = tvArchiveDurationDays,
                        directSource = directSource
                    )
                )
            }
        }
        endArray()
        return list
    }

    private fun JsonReader.readMovies(): List<MovieItem> {
        if (peek() != JsonToken.BEGIN_ARRAY) {
            skipValue()
            return emptyList()
        }
        val list = ArrayList<MovieItem>()
        beginArray()
        while (hasNext()) {
            var streamId = ""
            var name = ""
            var posterUrl: String? = null
            var backdropUrl: String? = null
            var categoryId = ""
            var categoryName = ""
            var rating: String? = null
            var containerExtension = "mp4"
            var year: String? = null
            var added = 0L
            var directSource: String? = null
            beginObject()
            while (hasNext()) {
                when (nextName()) {
                    "streamId" -> streamId = nextStringSafe()
                    "name" -> name = nextStringSafe()
                    "posterUrl" -> posterUrl = nextStringSafe().ifBlank { null }
                    "backdropUrl" -> backdropUrl = nextStringSafe().ifBlank { null }
                    "categoryId" -> categoryId = nextStringSafe()
                    "categoryName" -> categoryName = nextStringSafe()
                    "rating" -> rating = nextStringSafe().ifBlank { null }
                    "containerExtension" -> containerExtension = nextStringSafe().ifBlank { "mp4" }
                    "year" -> year = nextStringSafe().ifBlank { null }
                    "added" -> added = nextLongSafe()
                    "directSource" -> directSource = nextStringSafe().ifBlank { null }
                    else -> skipValue()
                }
            }
            endObject()
            if (streamId.isNotEmpty()) {
                list.add(
                    MovieItem(
                        streamId = streamId,
                        name = name,
                        posterUrl = posterUrl,
                        backdropUrl = backdropUrl,
                        categoryId = categoryId,
                        categoryName = categoryName,
                        rating = rating,
                        containerExtension = containerExtension,
                        year = year,
                        added = added,
                        directSource = directSource
                    )
                )
            }
        }
        endArray()
        return list
    }

    private fun JsonReader.readSeries(): List<SeriesItem> {
        if (peek() != JsonToken.BEGIN_ARRAY) {
            skipValue()
            return emptyList()
        }
        val list = ArrayList<SeriesItem>()
        beginArray()
        while (hasNext()) {
            var seriesId = ""
            var name = ""
            var coverUrl: String? = null
            var backdropUrl: String? = null
            var categoryId = ""
            var categoryName = ""
            var plot = ""
            var genre = ""
            var releaseDate = ""
            var rating = ""
            var lastModified = 0L
            beginObject()
            while (hasNext()) {
                when (nextName()) {
                    "seriesId" -> seriesId = nextStringSafe()
                    "name" -> name = nextStringSafe()
                    "coverUrl" -> coverUrl = nextStringSafe().ifBlank { null }
                    "backdropUrl" -> backdropUrl = nextStringSafe().ifBlank { null }
                    "categoryId" -> categoryId = nextStringSafe()
                    "categoryName" -> categoryName = nextStringSafe()
                    "plot" -> plot = nextStringSafe()
                    "genre" -> genre = nextStringSafe()
                    "releaseDate" -> releaseDate = nextStringSafe()
                    "rating" -> rating = nextStringSafe()
                    "lastModified" -> lastModified = nextLongSafe()
                    else -> skipValue()
                }
            }
            endObject()
            if (seriesId.isNotEmpty()) {
                list.add(
                    SeriesItem(
                        seriesId = seriesId,
                        name = name,
                        coverUrl = coverUrl,
                        backdropUrl = backdropUrl,
                        categoryId = categoryId,
                        categoryName = categoryName,
                        plot = plot,
                        genre = genre,
                        releaseDate = releaseDate,
                        rating = rating,
                        lastModified = lastModified
                    )
                )
            }
        }
        endArray()
        return list
    }

    private fun JsonReader.nextStringSafe(): String = when (peek()) {
        JsonToken.NULL -> {
            nextNull()
            ""
        }
        JsonToken.STRING, JsonToken.NUMBER -> nextString()
        JsonToken.BOOLEAN -> nextBoolean().toString()
        else -> {
            skipValue()
            ""
        }
    }

    private fun JsonReader.nextIntSafe(): Int = when (peek()) {
        JsonToken.NULL -> {
            nextNull()
            0
        }
        JsonToken.NUMBER -> runCatching { nextInt() }.getOrElse { 0 }
        JsonToken.STRING -> nextString().toIntOrNull() ?: 0
        else -> {
            skipValue()
            0
        }
    }

    private fun JsonReader.nextLongSafe(): Long = when (peek()) {
        JsonToken.NULL -> {
            nextNull()
            0L
        }
        JsonToken.NUMBER -> runCatching { nextLong() }.getOrElse { 0L }
        JsonToken.STRING -> nextString().toLongOrNull() ?: 0L
        else -> {
            skipValue()
            0L
        }
    }

    private fun JsonReader.nextBooleanSafe(): Boolean = when (peek()) {
        JsonToken.NULL -> {
            nextNull()
            false
        }
        JsonToken.BOOLEAN -> nextBoolean()
        JsonToken.STRING -> nextString().equals("true", ignoreCase = true)
        JsonToken.NUMBER -> nextInt() != 0
        else -> {
            skipValue()
            false
        }
    }

    private companion object {
        const val FILTER_VERSION = 5
    }
}
