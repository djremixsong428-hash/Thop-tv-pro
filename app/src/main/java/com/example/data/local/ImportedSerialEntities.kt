package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/**
 * Permanently stores authorized TV Serial metadata imported via JSON file or authorized JSON feed.
 */
@Entity(tableName = "imported_serials")
data class ImportedSerialEntity(
    @PrimaryKey val id: String,
    val title: String,
    val posterUrl: String?,
    val channel: String,
    val language: String,
    val category: String,
    val description: String,
    val sourceLabel: String,
    val importedAtMs: Long
)

@Entity(
    tableName = "imported_episodes",
    foreignKeys = [
        ForeignKey(
            entity = ImportedSerialEntity::class,
            parentColumns = ["id"],
            childColumns = ["serialId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["serialId"])]
)
data class ImportedEpisodeEntity(
    @PrimaryKey val id: String,
    val serialId: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val airDate: String,
    val duration: String,
    val thumbnailUrl: String?,
    val streamUrl: String?
)

data class ImportedSerialWithEpisodes(
    @Embedded val serial: ImportedSerialEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "serialId"
    )
    val episodes: List<ImportedEpisodeEntity>
)
