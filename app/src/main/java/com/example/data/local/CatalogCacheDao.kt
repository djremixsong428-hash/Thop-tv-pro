package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogCacheDao {
    @Query("SELECT * FROM cached_categories ORDER BY section ASC, sortOrder ASC")
    fun observeAllCategories(): Flow<List<CachedCategoryEntity>>

    @Query("SELECT * FROM cached_categories ORDER BY section ASC, sortOrder ASC")
    suspend fun getAllCategories(): List<CachedCategoryEntity>

    @Query("SELECT * FROM cached_live_channels ORDER BY num ASC")
    suspend fun getAllLiveChannels(): List<CachedLiveChannelEntity>

    @Query("SELECT * FROM cached_movies ORDER BY added DESC")
    suspend fun getAllMovies(): List<CachedMovieEntity>

    @Query("SELECT * FROM cached_series ORDER BY lastModified DESC")
    suspend fun getAllSeries(): List<CachedSeriesEntity>

    @Query("DELETE FROM cached_categories WHERE section = :section")
    suspend fun deleteCategoriesBySection(section: String)

    @Query("DELETE FROM cached_categories")
    suspend fun deleteAllCategories()

    @Query("DELETE FROM cached_live_channels")
    suspend fun deleteAllLiveChannels()

    @Query("DELETE FROM cached_movies")
    suspend fun deleteAllMovies()

    @Query("DELETE FROM cached_series")
    suspend fun deleteAllSeries()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(items: List<CachedCategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLiveChannels(items: List<CachedLiveChannelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovies(items: List<CachedMovieEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSeries(items: List<CachedSeriesEntity>)

    @Transaction
    suspend fun replaceLive(
        categories: List<CachedCategoryEntity>,
        channels: List<CachedLiveChannelEntity>
    ) {
        deleteCategoriesBySection("LIVE")
        deleteAllLiveChannels()
        if (categories.isNotEmpty()) insertCategories(categories)
        if (channels.isNotEmpty()) insertLiveChannels(channels)
    }

    @Transaction
    suspend fun replaceMovies(
        categories: List<CachedCategoryEntity>,
        movies: List<CachedMovieEntity>
    ) {
        deleteCategoriesBySection("MOVIES")
        deleteAllMovies()
        if (categories.isNotEmpty()) insertCategories(categories)
        if (movies.isNotEmpty()) insertMovies(movies)
    }

    @Transaction
    suspend fun replaceSeries(
        categories: List<CachedCategoryEntity>,
        series: List<CachedSeriesEntity>
    ) {
        deleteCategoriesBySection("SERIES")
        deleteAllSeries()
        if (categories.isNotEmpty()) insertCategories(categories)
        if (series.isNotEmpty()) insertSeries(series)
    }

    @Transaction
    suspend fun replaceAll(
        categories: List<CachedCategoryEntity>,
        liveChannels: List<CachedLiveChannelEntity>,
        movies: List<CachedMovieEntity>,
        series: List<CachedSeriesEntity>
    ) {
        deleteAllCategories()
        deleteAllLiveChannels()
        deleteAllMovies()
        deleteAllSeries()
        if (categories.isNotEmpty()) insertCategories(categories)
        if (liveChannels.isNotEmpty()) insertLiveChannels(liveChannels)
        if (movies.isNotEmpty()) insertMovies(movies)
        if (series.isNotEmpty()) insertSeries(series)
    }

    @Transaction
    suspend fun clearAll() {
        deleteAllCategories()
        deleteAllLiveChannels()
        deleteAllMovies()
        deleteAllSeries()
    }
}
