package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.Category
import com.example.data.model.ContentType
import com.example.data.model.LiveChannel
import com.example.data.model.MovieItem
import com.example.data.model.SeriesItem

@Entity(
    tableName = "cached_categories",
    indices = [Index(value = ["section"])]
)
data class CachedCategoryEntity(
    @PrimaryKey val compositeKey: String,
    val id: String,
    val section: String,
    val name: String,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "cached_live_channels",
    indices = [Index(value = ["categoryId"])]
)
data class CachedLiveChannelEntity(
    @PrimaryKey val streamId: String,
    val num: Int,
    val name: String,
    val iconUrl: String?,
    val categoryId: String,
    val categoryName: String,
    val epgChannelId: String?,
    val tvArchive: Boolean,
    val tvArchiveDurationDays: Int,
    val directSource: String?
)

@Entity(
    tableName = "cached_movies",
    indices = [Index(value = ["categoryId"])]
)
data class CachedMovieEntity(
    @PrimaryKey val streamId: String,
    val name: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val categoryId: String,
    val categoryName: String,
    val rating: String?,
    val containerExtension: String,
    val year: String?,
    val added: Long,
    val directSource: String?
)

@Entity(
    tableName = "cached_series",
    indices = [Index(value = ["categoryId"])]
)
data class CachedSeriesEntity(
    @PrimaryKey val seriesId: String,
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

fun Category.toCacheEntity(section: String, sortOrder: Int): CachedCategoryEntity = CachedCategoryEntity(
    compositeKey = "$section:$id",
    id = id,
    section = section,
    name = name,
    sortOrder = sortOrder
)

fun CachedCategoryEntity.toDomain(): Category = Category(
    id = id,
    name = name,
    contentType = when (section) {
        "LIVE" -> ContentType.LIVE
        "MOVIES" -> ContentType.MOVIE
        else -> ContentType.SERIES
    }
)

fun LiveChannel.toCacheEntity(): CachedLiveChannelEntity = CachedLiveChannelEntity(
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

fun CachedLiveChannelEntity.toDomain(): LiveChannel = LiveChannel(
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

fun MovieItem.toCacheEntity(): CachedMovieEntity = CachedMovieEntity(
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

fun CachedMovieEntity.toDomain(): MovieItem = MovieItem(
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

fun SeriesItem.toCacheEntity(): CachedSeriesEntity = CachedSeriesEntity(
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

fun CachedSeriesEntity.toDomain(): SeriesItem = SeriesItem(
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
