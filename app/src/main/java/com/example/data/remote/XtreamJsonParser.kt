package com.example.data.remote

import android.util.Base64
import android.util.JsonReader
import android.util.JsonToken
import com.example.data.model.AccountInfo
import com.example.data.model.Category
import com.example.data.model.ContentType
import com.example.data.model.EpgProgram
import com.example.data.model.EpisodeItem
import com.example.data.model.LiveChannel
import com.example.data.model.MovieDetails
import com.example.data.model.MovieItem
import com.example.data.model.SeasonGroup
import com.example.data.model.SeriesDetails
import com.example.data.model.SeriesItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Resilient JSON parser for Xtream Codes API responses.
 * Real-world providers frequently mix string/number types, empty arrays, and Base64 EPG values.
 */
object XtreamJsonParser {

    private val YEAR_REGEX = Regex("\\b(19|20)\\d{2}\\b")
    private const val STREAM_BUFFER_BYTES = 16 * 1024

    // Reusable thread-local date formatters avoid allocating thousands of SimpleDateFormat objects
    // when opening long-running serials (e.g., 4,000+ TMKOC episodes) on Fire TV Stick Lite.
    private val authDateFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    }
    private val epgTimeFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("HH:mm", Locale.getDefault())
    }
    private val epDateTimeFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.getDefault())
    }
    private val epDateOnlyFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    }
    private val parsePatterns = arrayOf(
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd HH:mm",
        "dd-MM-yyyy HH:mm:ss",
        "dd-MM-yyyy HH:mm",
        "yyyy-MM-dd",
        "dd-MM-yyyy",
        "dd/MM/yyyy"
    )
    private val parseDateFormatters = object : ThreadLocal<Array<SimpleDateFormat>>() {
        override fun initialValue() = Array(parsePatterns.size) { idx ->
            SimpleDateFormat(parsePatterns[idx], Locale.US).apply { isLenient = false }
        }
    }

    /**
     * Low-memory streaming parser for Live Channels. Reads directly from OkHttp InputStream
     * and drops non-Hindi/Marathi items immediately without allocating JSONObject trees.
     */
    fun parseLiveChannelsStream(
        inputStream: InputStream,
        categoryNames: Map<String, String>,
        allowedCategoryIds: Set<String>
    ): List<LiveChannel> {
        val result = ArrayList<LiveChannel>()
        runCatching {
            JsonReader(InputStreamReader(BufferedInputStream(inputStream, STREAM_BUFFER_BYTES), StandardCharsets.UTF_8)).use { reader ->
                reader.isLenient = true
                if (reader.peek() != JsonToken.BEGIN_ARRAY) return result
                reader.beginArray()
                var index = 0
                while (reader.hasNext()) {
                    if (reader.peek() != JsonToken.BEGIN_OBJECT) {
                        reader.skipValue()
                        continue
                    }
                    index++
                    var streamId = ""
                    var num = index
                    var name = ""
                    var icon = ""
                    var categoryId = ""
                    var epgId = ""
                    var tvArchive = 0
                    var tvArchiveDur = 0
                    var directSource = ""

                    reader.beginObject()
                    while (reader.hasNext()) {
                        when (reader.nextName()) {
                            "stream_id" -> streamId = reader.nextStringSafe()
                            "num" -> num = reader.nextStringSafe().toIntOrNull() ?: index
                            "name" -> name = reader.nextStringSafe()
                            "stream_icon" -> icon = reader.nextStringSafe()
                            "category_id" -> categoryId = reader.nextStringSafe()
                            "epg_channel_id" -> epgId = reader.nextStringSafe()
                            "tv_archive" -> tvArchive = reader.nextStringSafe().toIntOrNull() ?: 0
                            "tv_archive_duration" -> tvArchiveDur = reader.nextStringSafe().toIntOrNull() ?: 0
                            "direct_source" -> directSource = reader.nextStringSafe()
                            else -> reader.skipValue()
                        }
                    }
                    reader.endObject()

                    if (streamId.isEmpty() || name.isEmpty()) continue
                    val catName = categoryNames[categoryId].orEmpty()
                    val catAllowed = categoryId in allowedCategoryIds
                    val isTmkoc = if (catAllowed) null else HindiMarathiFilter.isTmkoc(name, catName)
                    if (!catAllowed && isTmkoc != true) continue
                    if (!HindiMarathiFilter.matches(name, catName, knownTmkoc = isTmkoc, categoryAlreadyAllowed = catAllowed)) continue

                    result.add(
                        LiveChannel(
                            streamId = streamId,
                            num = num,
                            name = name,
                            iconUrl = XtreamUrlBuilder.sanitizeArtworkUrl(icon),
                            categoryId = categoryId,
                            categoryName = catName.ifBlank { "Live TV" },
                            epgChannelId = epgId.takeIf { it.isNotBlank() && it != "null" },
                            tvArchive = tvArchive == 1,
                            tvArchiveDurationDays = tvArchiveDur,
                            directSource = XtreamUrlBuilder.sanitizeArtworkUrl(directSource)
                        )
                    )
                }
                reader.endArray()
            }
        }
        return result
    }

    /**
     * Low-memory streaming parser for Movies. Reads directly from OkHttp InputStream
     * and skips non-Hindi/Marathi movies immediately (critical for 1 GB RAM Fire TV Stick Lite).
     */
    fun parseMoviesStream(
        inputStream: InputStream,
        categoryNames: Map<String, String>,
        allowedCategoryIds: Set<String>
    ): List<MovieItem> {
        val result = ArrayList<MovieItem>()
        runCatching {
            JsonReader(InputStreamReader(BufferedInputStream(inputStream, STREAM_BUFFER_BYTES), StandardCharsets.UTF_8)).use { reader ->
                reader.isLenient = true
                if (reader.peek() != JsonToken.BEGIN_ARRAY) return result
                reader.beginArray()
                while (reader.hasNext()) {
                    if (reader.peek() != JsonToken.BEGIN_OBJECT) {
                        reader.skipValue()
                        continue
                    }
                    var streamId = ""
                    var name = ""
                    var icon = ""
                    var backdrop = ""
                    var categoryId = ""
                    var rating = ""
                    var containerExt = ""
                    var added = 0L
                    var directSource = ""

                    reader.beginObject()
                    while (reader.hasNext()) {
                        when (reader.nextName()) {
                            "stream_id" -> streamId = reader.nextStringSafe()
                            "name" -> name = reader.nextStringSafe()
                            "stream_icon" -> icon = reader.nextStringSafe()
                            "backdrop_path" -> backdrop = reader.nextFirstBackdropSafe()
                            "category_id" -> categoryId = reader.nextStringSafe()
                            "rating" -> rating = reader.nextStringSafe()
                            "container_extension" -> containerExt = reader.nextStringSafe()
                            "added" -> added = reader.nextStringSafe().toLongOrNull() ?: 0L
                            "direct_source" -> directSource = reader.nextStringSafe()
                            else -> reader.skipValue()
                        }
                    }
                    reader.endObject()

                    if (streamId.isEmpty() || name.isEmpty()) continue
                    val catName = categoryNames[categoryId].orEmpty()
                    val catAllowed = categoryId in allowedCategoryIds
                    val isTmkoc = if (catAllowed) null else HindiMarathiFilter.isTmkoc(name, catName)
                    if (!catAllowed && isTmkoc != true) continue
                    if (!HindiMarathiFilter.matches(name, catName, knownTmkoc = isTmkoc, categoryAlreadyAllowed = catAllowed)) continue

                    result.add(
                        MovieItem(
                            streamId = streamId,
                            name = name,
                            posterUrl = XtreamUrlBuilder.sanitizeArtworkUrl(icon),
                            backdropUrl = XtreamUrlBuilder.sanitizeArtworkUrl(backdrop),
                            categoryId = categoryId,
                            categoryName = catName.ifBlank { "Movies" },
                            rating = rating.takeIf { it.isNotBlank() && it != "0" && !it.equals("null", ignoreCase = true) },
                            containerExtension = XtreamUrlBuilder.normalizeExtension(containerExt, "mp4"),
                            year = YEAR_REGEX.find(name)?.value,
                            added = added,
                            directSource = XtreamUrlBuilder.sanitizeArtworkUrl(directSource)
                        )
                    )
                }
                reader.endArray()
            }
        }
        return result
    }

    /**
     * Low-memory streaming parser for Series. Reads directly from OkHttp InputStream
     * and skips non-Hindi/Marathi series immediately.
     */
    fun parseSeriesListStream(
        inputStream: InputStream,
        categoryNames: Map<String, String>,
        allowedCategoryIds: Set<String>
    ): List<SeriesItem> {
        val result = ArrayList<SeriesItem>()
        runCatching {
            JsonReader(InputStreamReader(BufferedInputStream(inputStream, STREAM_BUFFER_BYTES), StandardCharsets.UTF_8)).use { reader ->
                reader.isLenient = true
                if (reader.peek() != JsonToken.BEGIN_ARRAY) return result
                reader.beginArray()
                while (reader.hasNext()) {
                    if (reader.peek() != JsonToken.BEGIN_OBJECT) {
                        reader.skipValue()
                        continue
                    }
                    var seriesId = ""
                    var name = ""
                    var cover = ""
                    var backdrop = ""
                    var categoryId = ""
                    var plot = ""
                    var genre = ""
                    var releaseDate = ""
                    var rating = ""
                    var lastModified = 0L

                    reader.beginObject()
                    while (reader.hasNext()) {
                        when (reader.nextName()) {
                            "series_id" -> seriesId = reader.nextStringSafe()
                            "name" -> name = reader.nextStringSafe()
                            "cover" -> cover = reader.nextStringSafe()
                            "backdrop_path" -> backdrop = reader.nextFirstBackdropSafe()
                            "category_id" -> categoryId = reader.nextStringSafe()
                            "plot" -> plot = reader.nextStringSafe()
                            "genre" -> genre = reader.nextStringSafe()
                            "releaseDate" -> releaseDate = reader.nextStringSafe()
                            "rating" -> rating = reader.nextStringSafe()
                            "last_modified" -> lastModified = reader.nextStringSafe().toLongOrNull() ?: 0L
                            else -> reader.skipValue()
                        }
                    }
                    reader.endObject()

                    if (seriesId.isEmpty() || name.isEmpty()) continue
                    val catName = categoryNames[categoryId].orEmpty()
                    val catAllowed = categoryId in allowedCategoryIds
                    val isTmkoc = if (catAllowed) null else HindiMarathiFilter.isTmkoc(name, catName, genre)
                    if (!catAllowed && isTmkoc != true) continue
                    if (!HindiMarathiFilter.matches(name, catName, genre, knownTmkoc = isTmkoc, categoryAlreadyAllowed = catAllowed)) continue

                    result.add(
                        SeriesItem(
                            seriesId = seriesId,
                            name = name,
                            coverUrl = XtreamUrlBuilder.sanitizeArtworkUrl(cover),
                            backdropUrl = XtreamUrlBuilder.sanitizeArtworkUrl(backdrop),
                            categoryId = categoryId,
                            categoryName = catName.ifBlank { "Series" },
                            plot = plot,
                            genre = genre,
                            releaseDate = releaseDate,
                            rating = rating.takeIf { it.isNotBlank() && it != "0" && !it.equals("null", ignoreCase = true) }.orEmpty(),
                            lastModified = lastModified
                        )
                    )
                }
                reader.endArray()
            }
        }
        return result
    }

    private fun JsonReader.nextStringSafe(): String {
        return when (peek()) {
            JsonToken.NULL -> {
                nextNull()
                ""
            }
            JsonToken.STRING -> nextString().trim()
            JsonToken.NUMBER -> nextString().trim()
            JsonToken.BOOLEAN -> nextBoolean().toString()
            else -> {
                skipValue()
                ""
            }
        }
    }

    private fun JsonReader.nextFirstBackdropSafe(): String {
        return when (peek()) {
            JsonToken.STRING -> nextString().trim()
            JsonToken.BEGIN_ARRAY -> {
                var first = ""
                beginArray()
                while (hasNext()) {
                    if (first.isEmpty() && peek() == JsonToken.STRING) {
                        first = nextString().trim()
                    } else {
                        skipValue()
                    }
                }
                endArray()
                first
            }
            else -> {
                skipValue()
                ""
            }
        }
    }

    fun parseAuth(rawJson: String, serverUrl: String): Result<AccountInfo> = runCatching {
        val root = JSONObject(rawJson)
        val userInfo = root.optJSONObject("user_info")
            ?: throw IllegalStateException("Invalid Xtream response: missing account details.")
        val rawAuth = userInfo.opt("auth")
        val isAuthenticated = when (rawAuth) {
            is Boolean -> rawAuth
            is Number -> rawAuth.toInt() == 1
            is String -> rawAuth.trim() == "1" || rawAuth.trim().equals("true", ignoreCase = true)
            else -> false
        }
        if (!isAuthenticated) {
            val message = userInfo.optString("message").takeIf { it.isNotBlank() }
                ?: "Authentication failed. Check your username and password."
            throw IllegalStateException(message)
        }

        val status = userInfo.optString("status", "Active")
        if (!status.equals("Active", ignoreCase = true) && status.isNotBlank()) {
            throw IllegalStateException("Account status: $status")
        }

        val expTimestamp = userInfo.optString("exp_date").toLongOrNull()
        val expFormatted = when {
            expTimestamp == null || expTimestamp <= 0L -> "Unlimited"
            else -> authDateFmt.get()!!.format(Date(expTimestamp * 1000L))
        }

        val formats = mutableListOf<String>()
        val formatsArray = userInfo.optJSONArray("allowed_output_formats")
        if (formatsArray != null) {
            for (i in 0 until formatsArray.length()) {
                formatsArray.optString(i).takeIf { it.isNotBlank() }?.let(formats::add)
            }
        }

        val serverInfo = root.optJSONObject("server_info")
        AccountInfo(
            username = userInfo.optString("username", ""),
            status = status.ifBlank { "Active" },
            expDateFormatted = expFormatted,
            activeConnections = userInfo.optString("active_cons", "0").ifBlank { "0" },
            maxConnections = userInfo.optString("max_connections", "1").ifBlank { "1" },
            isTrial = userInfo.optString("is_trial", "0") == "1",
            serverUrl = serverUrl,
            timezone = serverInfo?.optString("timezone").orEmpty(),
            allowedFormats = formats
        )
    }

    fun parseCategories(rawJson: String, type: ContentType): List<Category> {
        val array = safeJsonArray(rawJson) ?: return emptyList()
        val result = ArrayList<Category>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("category_id").trim()
            val name = obj.optString("category_name").trim()
            if (id.isNotEmpty() && name.isNotEmpty()) {
                result.add(Category(id = id, name = name, contentType = type))
            }
        }
        return result
    }

    fun parseLiveChannels(
        rawJson: String,
        categoryNames: Map<String, String>
    ): List<LiveChannel> {
        val array = safeJsonArray(rawJson) ?: return emptyList()
        val result = ArrayList<LiveChannel>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val streamId = obj.optString("stream_id").trim()
            val name = obj.optString("name").trim()
            if (streamId.isEmpty() || name.isEmpty()) continue
            val categoryId = obj.optString("category_id").trim()
            result.add(
                LiveChannel(
                    streamId = streamId,
                    num = obj.optInt("num", i + 1),
                    name = name,
                    iconUrl = XtreamUrlBuilder.sanitizeArtworkUrl(obj.optString("stream_icon")),
                    categoryId = categoryId,
                    categoryName = categoryNames[categoryId].orEmpty().ifBlank { "Live TV" },
                    epgChannelId = obj.optString("epg_channel_id").takeIf { it.isNotBlank() && it != "null" },
                    tvArchive = obj.optInt("tv_archive", 0) == 1,
                    tvArchiveDurationDays = obj.optInt("tv_archive_duration", 0),
                    directSource = XtreamUrlBuilder.sanitizeArtworkUrl(obj.optCleanString("direct_source"))
                )
            )
        }
        return result
    }

    fun parseMovies(
        rawJson: String,
        categoryNames: Map<String, String>
    ): List<MovieItem> {
        val array = safeJsonArray(rawJson) ?: return emptyList()
        val result = ArrayList<MovieItem>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val streamId = obj.optString("stream_id").trim()
            val name = obj.optString("name").trim()
            if (streamId.isEmpty() || name.isEmpty()) continue
            val categoryId = obj.optString("category_id").trim()
            val rawYear = YEAR_REGEX.find(name)?.value
            result.add(
                MovieItem(
                    streamId = streamId,
                    name = name,
                    posterUrl = XtreamUrlBuilder.sanitizeArtworkUrl(obj.optString("stream_icon")),
                    backdropUrl = extractFirstBackdrop(obj),
                    categoryId = categoryId,
                    categoryName = categoryNames[categoryId].orEmpty().ifBlank { "Movies" },
                    rating = obj.optCleanString("rating").takeIf { it.isNotBlank() && it != "0" },
                    containerExtension = XtreamUrlBuilder.normalizeExtension(
                        obj.optCleanString("container_extension"),
                        "mp4"
                    ),
                    year = rawYear,
                    added = obj.optString("added").toLongOrNull() ?: 0L,
                    directSource = XtreamUrlBuilder.sanitizeArtworkUrl(obj.optCleanString("direct_source"))
                )
            )
        }
        return result
    }

    fun parseMovieDetails(rawJson: String, fallback: MovieItem): MovieDetails {
        val root = runCatching { JSONObject(rawJson) }.getOrNull()
        val info = root?.optJSONObject("info")
        val movieData = root?.optJSONObject("movie_data")
        val poster = XtreamUrlBuilder.sanitizeArtworkUrl(
            info?.optString("movie_image").takeUnless { it.isNullOrBlank() } ?: fallback.posterUrl
        )
        val backdrop = extractFirstBackdrop(info) ?: fallback.backdropUrl ?: poster
        return MovieDetails(
            streamId = fallback.streamId,
            name = movieData?.optString("name").takeUnless { it.isNullOrBlank() } ?: fallback.name,
            plot = info?.optString("plot").orEmpty()
                .ifBlank { info?.optString("description").orEmpty() }
                .ifBlank { "No description available from provider." },
            cast = info?.optString("cast").orEmpty(),
            director = info?.optString("director").orEmpty(),
            genre = info?.optString("genre").orEmpty().ifBlank { fallback.categoryName },
            releaseDate = info?.optString("releasedate").orEmpty().ifBlank { fallback.year.orEmpty() },
            duration = info?.optString("duration").orEmpty(),
            rating = info?.optString("rating").orEmpty().ifBlank { fallback.rating.orEmpty() },
            posterUrl = poster,
            backdropUrl = backdrop,
            containerExtension = XtreamUrlBuilder.normalizeExtension(
                movieData?.optCleanString("container_extension")?.ifBlank { fallback.containerExtension }
                    ?: fallback.containerExtension,
                "mp4"
            )
        )
    }

    fun parseSeriesList(
        rawJson: String,
        categoryNames: Map<String, String>
    ): List<SeriesItem> {
        val array = safeJsonArray(rawJson) ?: return emptyList()
        val result = ArrayList<SeriesItem>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val seriesId = obj.optString("series_id").trim()
            val name = obj.optString("name").trim()
            if (seriesId.isEmpty() || name.isEmpty()) continue
            val categoryId = obj.optString("category_id").trim()
            result.add(
                SeriesItem(
                    seriesId = seriesId,
                    name = name,
                    coverUrl = XtreamUrlBuilder.sanitizeArtworkUrl(obj.optString("cover")),
                    backdropUrl = extractFirstBackdrop(obj),
                    categoryId = categoryId,
                    categoryName = categoryNames[categoryId].orEmpty().ifBlank { "Series" },
                    plot = obj.optString("plot").orEmpty(),
                    genre = obj.optString("genre").orEmpty(),
                    releaseDate = obj.optString("releaseDate").orEmpty(),
                    rating = obj.optString("rating").takeIf { it.isNotBlank() && it != "0" && it != "null" }.orEmpty(),
                    lastModified = obj.optString("last_modified").toLongOrNull() ?: 0L
                )
            )
        }
        return result
    }

    fun parseSeriesDetails(rawJson: String, fallback: SeriesItem): SeriesDetails {
        val root = runCatching { JSONObject(rawJson) }.getOrNull()
        val info = root?.optJSONObject("info")
        val seasonsMeta = mutableMapOf<Int, String>()
        val seasonsArray = root?.optJSONArray("seasons")
        if (seasonsArray != null) {
            for (i in 0 until seasonsArray.length()) {
                val s = seasonsArray.optJSONObject(i) ?: continue
                val num = s.optInt("season_number", i + 1)
                val name = s.optString("name").takeIf { it.isNotBlank() } ?: "Season $num"
                seasonsMeta[num] = name
            }
        }

        val seasonGroups = mutableListOf<SeasonGroup>()
        val episodesObj = root?.optJSONObject("episodes")
        if (episodesObj != null) {
            val seasonKeys = episodesObj.keys().asSequence()
                .mapIndexedNotNull { idx, key ->
                    val seasonNum = key.toIntOrNull()
                        ?: Regex("\\d+").find(key)?.value?.toIntOrNull()
                        ?: (idx + 1)
                    if (episodesObj.optJSONArray(key) != null) seasonNum to key else null
                }
                .sortedByDescending { it.first }
                .toList()
            for ((seasonNum, key) in seasonKeys) {
                val epArray = episodesObj.optJSONArray(key) ?: continue
                val episodes = parseEpisodeArray(epArray, seasonNum, fallback.coverUrl)
                if (episodes.isNotEmpty()) {
                    seasonGroups.add(
                        SeasonGroup(
                            seasonNumber = seasonNum,
                            title = seasonsMeta[seasonNum] ?: "Season $seasonNum",
                            episodes = episodes
                        )
                    )
                }
            }
        } else {
            val episodesArr = root?.optJSONArray("episodes")
            if (episodesArr != null) {
                for (sIdx in 0 until episodesArr.length()) {
                    val inner = episodesArr.optJSONArray(sIdx) ?: continue
                    val seasonNum = sIdx + 1
                    val episodes = parseEpisodeArray(inner, seasonNum, fallback.coverUrl)
                    if (episodes.isNotEmpty()) {
                        seasonGroups.add(
                            SeasonGroup(
                                seasonNumber = seasonNum,
                                title = seasonsMeta[seasonNum] ?: "Season $seasonNum",
                                episodes = episodes
                            )
                        )
                    }
                }
                seasonGroups.sortByDescending { it.seasonNumber }
            }
        }

        val cover = XtreamUrlBuilder.sanitizeArtworkUrl(
            info?.optString("cover").takeUnless { it.isNullOrBlank() } ?: fallback.coverUrl
        )
        val backdrop = extractFirstBackdrop(info) ?: fallback.backdropUrl ?: cover

        return SeriesDetails(
            seriesId = fallback.seriesId,
            name = info?.optString("name").takeUnless { it.isNullOrBlank() } ?: fallback.name,
            plot = info?.optString("plot").orEmpty()
                .ifBlank { fallback.plot }
                .ifBlank { "No description available from provider." },
            cast = info?.optString("cast").orEmpty(),
            director = info?.optString("director").orEmpty(),
            genre = info?.optString("genre").orEmpty().ifBlank { fallback.genre.ifBlank { fallback.categoryName } },
            releaseDate = info?.optString("releaseDate").orEmpty().ifBlank { fallback.releaseDate },
            rating = info?.optString("rating").orEmpty().ifBlank { fallback.rating },
            coverUrl = cover,
            backdropUrl = backdrop,
            seasons = seasonGroups
        )
    }

    fun parseShortEpg(rawJson: String): List<EpgProgram> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val listings = root.optJSONArray("epg_listings") ?: return emptyList()
        val timeFormatter = epgTimeFmt.get()!!
        val result = ArrayList<EpgProgram>(listings.length())
        for (i in 0 until listings.length()) {
            val obj = listings.optJSONObject(i) ?: continue
            val startTs = obj.optString("start_timestamp").toLongOrNull() ?: 0L
            val endTs = obj.optString("stop_timestamp").toLongOrNull() ?: 0L
            val durationMin = if (endTs > startTs) ((endTs - startTs) / 60L).toInt() else 60
            val title = decodeMaybeBase64(obj.optString("title"))
            val desc = decodeMaybeBase64(obj.optString("description"))
            if (title.isBlank()) continue
            result.add(
                EpgProgram(
                    id = obj.optString("id", "$startTs-$i"),
                    title = title,
                    description = desc,
                    startFormatted = if (startTs > 0) timeFormatter.format(Date(startTs * 1000L)) else "",
                    endFormatted = if (endTs > 0) timeFormatter.format(Date(endTs * 1000L)) else "",
                    startTimestamp = startTs,
                    endTimestamp = endTs,
                    hasArchive = obj.optInt("has_archive", 0) == 1,
                    archiveDurationMinutes = durationMin.coerceAtLeast(1)
                )
            )
        }
        return result
    }

    private fun safeJsonArray(raw: String): JSONArray? = runCatching {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("[")) null else JSONArray(trimmed)
    }.getOrNull()

    private fun extractFirstBackdrop(obj: JSONObject?): String? {
        if (obj == null) return null
        val arr = obj.optJSONArray("backdrop_path")
        if (arr != null && arr.length() > 0) {
            for (i in 0 until arr.length()) {
                val candidate = XtreamUrlBuilder.sanitizeArtworkUrl(arr.optString(i))
                if (candidate != null) return candidate
            }
        }
        val single = obj.optString("backdrop_path")
        return XtreamUrlBuilder.sanitizeArtworkUrl(single)
    }

    private fun parseEpisodeArray(
        epArray: JSONArray,
        seasonNum: Int,
        fallbackCoverUrl: String?
    ): List<EpisodeItem> {
        val len = epArray.length()
        val episodes = ArrayList<Pair<EpisodeItem, Long>>(len)
        val seenIds = HashSet<String>(len)
        for (i in 0 until len) {
            val ep = epArray.optJSONObject(i) ?: continue
            val epId = ep.optCleanString("id")
            if (epId.isEmpty() || !seenIds.add(epId)) continue
            val epInfo = ep.optJSONObject("info")
            val epNum = ep.optInt("episode_num", i + 1)
            val epTitle = ep.optCleanString("title").ifBlank { "Episode $epNum" }
            val rawExt = ep.optCleanString("container_extension")
                .ifBlank { epInfo?.optCleanString("container_extension").orEmpty() }

            val rawAdded = ep.optCleanString("added")
                .ifBlank { epInfo?.optCleanString("added").orEmpty() }
            val rawReleaseDate = epInfo?.optCleanString("releasedate").orEmpty()
                .ifBlank { epInfo?.optCleanString("release_date").orEmpty() }
                .ifBlank { epInfo?.optCleanString("air_date").orEmpty() }
                .ifBlank { ep.optCleanString("releasedate") }
                .ifBlank { ep.optCleanString("release_date") }
                .ifBlank { ep.optCleanString("air_date") }

            val rawAddedEpochSec = parseEpochSeconds(rawAdded)
            val addedEpochSec = if (rawAddedEpochSec > 0L) {
                rawAddedEpochSec
            } else {
                parseDateStringToEpochSeconds(rawAdded).takeIf { it > 0L }
                    ?: parseDateStringToEpochSeconds(rawReleaseDate)
            }

            val airDateLabel = formatEpisodeDateTime(
                rawAddedEpochSec = rawAddedEpochSec,
                addedEpochSec = addedEpochSec,
                rawReleaseDate = rawReleaseDate,
                rawAdded = rawAdded
            )

            episodes.add(
                EpisodeItem(
                    id = epId,
                    episodeNum = epNum,
                    seasonNumber = seasonNum,
                    title = epTitle,
                    plot = epInfo?.optCleanString("plot").orEmpty(),
                    duration = epInfo?.optCleanString("duration").orEmpty(),
                    coverUrl = XtreamUrlBuilder.sanitizeArtworkUrl(
                        epInfo?.optCleanString("movie_image")
                    ) ?: fallbackCoverUrl,
                    containerExtension = XtreamUrlBuilder.normalizeExtension(rawExt, "mp4"),
                    directSource = XtreamUrlBuilder.sanitizeArtworkUrl(ep.optCleanString("direct_source")),
                    addedTimestamp = addedEpochSec,
                    airDateLabel = airDateLabel
                ) to (epId.toLongOrNull() ?: 0L)
            )
        }
        episodes.sortWith(
            compareByDescending<Pair<EpisodeItem, Long>> { it.first.episodeNum }
                .thenByDescending { it.first.addedTimestamp }
                .thenByDescending { it.second }
        )
        return ArrayList<EpisodeItem>(episodes.size).apply {
            for (pair in episodes) add(pair.first)
        }
    }

    private fun parseEpochSeconds(raw: String): Long {
        if (raw.isEmpty()) return 0L
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return 0L
        // Fast reject non-numeric strings without throwing NumberFormatException
        for (c in trimmed) {
            if (c !in '0'..'9') return 0L
        }
        val numeric = trimmed.toLongOrNull() ?: return 0L
        if (numeric <= 0L) return 0L
        // Normalize millisecond timestamps (13+ digits) to seconds
        return if (numeric > 10_000_000_000L) numeric / 1000L else numeric
    }

    private fun parseDateStringToEpochSeconds(raw: String): Long {
        val trimmed = raw.trim()
        val len = trimmed.length
        if (len < 10) return 0L
        val formatters = parseDateFormatters.get()!!
        // Match only compatible length/separator patterns to avoid wasted SimpleDateFormat.parse calls
        val candidateIndices = when {
            len >= 19 && trimmed[4] == '-' && trimmed[10] == 'T' -> intArrayOf(1)
            len >= 19 && trimmed[4] == '-' -> intArrayOf(0)
            len >= 19 && trimmed[2] == '-' -> intArrayOf(3)
            len == 16 && trimmed[4] == '-' -> intArrayOf(2)
            len == 16 && trimmed[2] == '-' -> intArrayOf(4)
            len == 10 && trimmed[4] == '-' -> intArrayOf(5)
            len == 10 && trimmed[2] == '-' -> intArrayOf(6)
            len == 10 && trimmed[2] == '/' -> intArrayOf(7)
            else -> intArrayOf(0, 1, 2, 3, 4, 5, 6, 7)
        }
        for (idx in candidateIndices) {
            val parsed = runCatching { formatters[idx].parse(trimmed) }.getOrNull()
            if (parsed != null) return parsed.time / 1000L
        }
        return 0L
    }

    private fun formatEpisodeDateTime(
        rawAddedEpochSec: Long,
        addedEpochSec: Long,
        rawReleaseDate: String,
        rawAdded: String
    ): String {
        // Prefer added timestamp when present because it carries both date and upload/air time
        if (rawAddedEpochSec > 0L) {
            return epDateTimeFmt.get()!!.format(Date(rawAddedEpochSec * 1000L))
        }
        if (addedEpochSec > 0L) {
            val hasTime = rawAdded.contains(':') || rawReleaseDate.contains(':')
            return if (hasTime) {
                epDateTimeFmt.get()!!.format(Date(addedEpochSec * 1000L))
            } else {
                epDateOnlyFmt.get()!!.format(Date(addedEpochSec * 1000L))
            }
        }
        return rawReleaseDate.ifBlank { rawAdded }.trim()
    }

    private fun JSONObject.optCleanString(key: String): String {
        if (isNull(key)) return ""
        val value = optString(key, "").trim()
        return if (value.equals("null", ignoreCase = true)) "" else value
    }

    private fun decodeMaybeBase64(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return runCatching {
            val decoded = String(Base64.decode(trimmed, Base64.DEFAULT), StandardCharsets.UTF_8)
            val printable = decoded.count { it.code in 32..126 || it.isLetterOrDigit() || it.isWhitespace() }
            if (decoded.isNotBlank() && printable >= decoded.length * 0.85) decoded.trim() else trimmed
        }.getOrDefault(trimmed)
    }
}
