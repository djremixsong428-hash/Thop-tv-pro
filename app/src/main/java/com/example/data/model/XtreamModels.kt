package com.example.data.model

import androidx.compose.runtime.Immutable

enum class ContentType(val key: String) {
    LIVE("live"),
    MOVIE("movie"),
    SERIES("series"),
    EPISODE("episode"),
    CATCH_UP("catch_up");

    companion object {
        fun fromKey(key: String): ContentType = entries.firstOrNull { it.key == key } ?: MOVIE
    }
}

enum class LiveStreamFormat(val extension: String, val label: String) {
    HLS("m3u8", "HLS (.m3u8)"),
    TS("ts", "MPEG-TS (.ts)");

    companion object {
        fun fromExtension(ext: String?): LiveStreamFormat =
            entries.firstOrNull { it.extension.equals(ext, ignoreCase = true) } ?: HLS
    }
}

enum class TopNavTab(val route: String) {
    FOR_YOU("for_you"),
    DIGITAL_TV("digital_tv"),
    CATCH_UP("catch_up"),
    MOVIES("movies"),
    SHOWS("shows"),
    ZDK_SERIALS("zdk_serials"),
    KIDS("kids"),
    MUSIC("music"),
    SPORTS("sports"),
    ANIME("anime"),
    SEARCH("search"),
    FAVORITES("favorites"),
    STALKER_VOD("stalker_vod"),
    SETTINGS("settings")
}

@Immutable
data class XtreamCredentials(
    val serverUrl: String,
    val username: String,
    val password: String
)

@Immutable
data class AccountInfo(
    val username: String,
    val status: String,
    val expDateFormatted: String,
    val activeConnections: String,
    val maxConnections: String,
    val isTrial: Boolean,
    val serverUrl: String,
    val timezone: String,
    val allowedFormats: List<String>
)

@Immutable
data class Category(
    val id: String,
    val name: String,
    val contentType: ContentType
)

@Immutable
data class LiveChannel(
    val streamId: String,
    val num: Int,
    val name: String,
    val iconUrl: String?,
    val categoryId: String,
    val categoryName: String,
    val epgChannelId: String?,
    val tvArchive: Boolean,
    val tvArchiveDurationDays: Int,
    val directSource: String? = null,
    val httpUserAgent: String? = null,
    val httpReferer: String? = null
)

@Immutable
data class EpgProgram(
    val id: String,
    val title: String,
    val description: String,
    val startFormatted: String,
    val endFormatted: String,
    val startTimestamp: Long,
    val endTimestamp: Long,
    val hasArchive: Boolean,
    val archiveDurationMinutes: Int
)

@Immutable
data class MovieItem(
    val streamId: String,
    val name: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val categoryId: String,
    val categoryName: String,
    val rating: String?,
    val containerExtension: String,
    val year: String?,
    val added: Long,
    val directSource: String? = null
)

@Immutable
data class MovieDetails(
    val streamId: String,
    val name: String,
    val plot: String,
    val cast: String,
    val director: String,
    val genre: String,
    val releaseDate: String,
    val duration: String,
    val rating: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val containerExtension: String
)

@Immutable
data class SeriesItem(
    val seriesId: String,
    val name: String,
    val coverUrl: String?,
    val backdropUrl: String?,
    val categoryId: String,
    val categoryName: String,
    val plot: String,
    val genre: String,
    val releaseDate: String,
    val rating: String,
    val lastModified: Long
)

@Immutable
data class EpisodeItem(
    val id: String,
    val episodeNum: Int,
    val seasonNumber: Int,
    val title: String,
    val plot: String,
    val duration: String,
    val coverUrl: String?,
    val containerExtension: String,
    val directSource: String? = null,
    val addedTimestamp: Long = 0L,
    val airDateLabel: String = ""
)

@Immutable
data class SeasonGroup(
    val seasonNumber: Int,
    val title: String,
    val episodes: List<EpisodeItem>
)

@Immutable
data class SeriesDetails(
    val seriesId: String,
    val name: String,
    val plot: String,
    val cast: String,
    val director: String,
    val genre: String,
    val releaseDate: String,
    val rating: String,
    val coverUrl: String?,
    val backdropUrl: String?,
    val seasons: List<SeasonGroup>
)

@Immutable
data class HeroBannerItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val metadataLine: String,
    val ratingBadge: String,
    val imageUrl: String?,
    val contentType: ContentType,
    val containerExtension: String = "mp4",
    val categoryId: String = "",
    val isLive: Boolean = false
)

@Immutable
data class PlayableMedia(
    val id: String,
    val title: String,
    val subtitle: String,
    val streamUrl: String,
    val artworkUrl: String?,
    val contentType: ContentType,
    val isLive: Boolean,
    val startPositionMs: Long = 0L,
    val channelIndex: Int = -1,
    val parentSeriesId: String? = null,
    val seasonNumber: Int = 0,
    val episodeNumber: Int = 0,
    val containerExtension: String = "m3u8",
    val directSource: String? = null,
    val httpUserAgent: String? = null,
    val httpReferer: String? = null
)

@Immutable
data class LibraryItem(
    val id: String,
    val contentType: ContentType,
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
    val containerExtension: String,
    val categoryId: String,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val parentSeriesId: String? = null,
    val seasonNumber: Int = 0,
    val episodeNumber: Int = 0,
    val timestamp: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f
}
