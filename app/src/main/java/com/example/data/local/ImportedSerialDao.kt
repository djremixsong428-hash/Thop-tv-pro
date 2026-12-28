package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ImportedSerialDao {
    @Transaction
    @Query("SELECT * FROM imported_serials ORDER BY importedAtMs DESC, title ASC")
    fun observeAllWithEpisodes(): Flow<List<ImportedSerialWithEpisodes>>

    @Transaction
    @Query("SELECT * FROM imported_serials ORDER BY importedAtMs DESC, title ASC")
    suspend fun getAllWithEpisodesOnce(): List<ImportedSerialWithEpisodes>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSerials(serials: List<ImportedSerialEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEpisodes(episodes: List<ImportedEpisodeEntity>)

    @Query("DELETE FROM imported_episodes WHERE serialId IN (:serialIds)")
    suspend fun deleteEpisodesForSerials(serialIds: List<String>)

    @Query("DELETE FROM imported_serials WHERE id = :serialId")
    suspend fun deleteSerialById(serialId: String)

    @Query("DELETE FROM imported_serials")
    suspend fun clearAll()

    @Transaction
    suspend fun upsertCatalog(
        serials: List<ImportedSerialEntity>,
        episodes: List<ImportedEpisodeEntity>
    ) {
        if (serials.isEmpty()) return
        val ids = serials.map { it.id }
        upsertSerials(serials)
        deleteEpisodesForSerials(ids)
        if (episodes.isNotEmpty()) {
            upsertEpisodes(episodes)
        }
    }
}
