package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val compositeKey: String,
    val itemId: String,
    val contentType: String,
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
    val containerExtension: String,
    val categoryId: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val compositeKey: String,
    val itemId: String,
    val contentType: String,
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
    val containerExtension: String,
    val categoryId: String,
    val positionMs: Long,
    val durationMs: Long,
    val parentSeriesId: String?,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val updatedAt: Long = System.currentTimeMillis()
)
