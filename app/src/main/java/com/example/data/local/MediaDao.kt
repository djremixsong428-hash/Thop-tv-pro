package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {
    @Query("SELECT * FROM favorites ORDER BY createdAt DESC")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(item: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE compositeKey = :compositeKey")
    suspend fun deleteFavorite(compositeKey: String)

    @Query("DELETE FROM favorites")
    suspend fun clearFavorites()

    @Query("SELECT * FROM watch_history ORDER BY updatedAt DESC LIMIT 30")
    fun observeRecentHistory(): Flow<List<WatchHistoryEntity>>

    @Query(
        "SELECT * FROM watch_history " +
            "WHERE contentType IN ('movie', 'episode') AND positionMs > 10000 " +
            "AND (durationMs = 0 OR (positionMs * 100 / durationMs) < 94) " +
            "ORDER BY updatedAt DESC LIMIT 20"
    )
    fun observeContinueWatching(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE compositeKey = :compositeKey LIMIT 1")
    suspend fun getHistoryItem(compositeKey: String): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(item: WatchHistoryEntity)

    @Query("DELETE FROM watch_history")
    suspend fun clearHistory()
}
