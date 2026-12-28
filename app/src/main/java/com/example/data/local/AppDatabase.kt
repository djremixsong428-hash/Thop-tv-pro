package com.example.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FavoriteEntity::class,
        WatchHistoryEntity::class,
        ImportedSerialEntity::class,
        ImportedEpisodeEntity::class,
        CachedCategoryEntity::class,
        CachedLiveChannelEntity::class,
        CachedMovieEntity::class,
        CachedSeriesEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun importedSerialDao(): ImportedSerialDao
    abstract fun catalogCacheDao(): CatalogCacheDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `imported_serials` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `posterUrl` TEXT,
                        `channel` TEXT NOT NULL,
                        `language` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `sourceLabel` TEXT NOT NULL,
                        `importedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `imported_episodes` (
                        `id` TEXT NOT NULL,
                        `serialId` TEXT NOT NULL,
                        `seasonNumber` INTEGER NOT NULL,
                        `episodeNumber` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `airDate` TEXT NOT NULL,
                        `duration` TEXT NOT NULL,
                        `thumbnailUrl` TEXT,
                        `streamUrl` TEXT,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`serialId`) REFERENCES `imported_serials`(`id`) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_imported_episodes_serialId` ON `imported_episodes` (`serialId`)"
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_categories` (
                        `compositeKey` TEXT NOT NULL,
                        `id` TEXT NOT NULL,
                        `section` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        PRIMARY KEY(`compositeKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_categories_section` ON `cached_categories` (`section`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_live_channels` (
                        `streamId` TEXT NOT NULL,
                        `num` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `iconUrl` TEXT,
                        `categoryId` TEXT NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `epgChannelId` TEXT,
                        `tvArchive` INTEGER NOT NULL,
                        `tvArchiveDurationDays` INTEGER NOT NULL,
                        `directSource` TEXT,
                        PRIMARY KEY(`streamId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_live_channels_categoryId` ON `cached_live_channels` (`categoryId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_movies` (
                        `streamId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `posterUrl` TEXT,
                        `backdropUrl` TEXT,
                        `categoryId` TEXT NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `rating` TEXT,
                        `containerExtension` TEXT NOT NULL,
                        `year` TEXT,
                        `added` INTEGER NOT NULL,
                        `directSource` TEXT,
                        PRIMARY KEY(`streamId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_movies_categoryId` ON `cached_movies` (`categoryId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_series` (
                        `seriesId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `coverUrl` TEXT,
                        `backdropUrl` TEXT,
                        `categoryId` TEXT NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `plot` TEXT NOT NULL,
                        `genre` TEXT NOT NULL,
                        `releaseDate` TEXT NOT NULL,
                        `rating` TEXT NOT NULL,
                        `lastModified` INTEGER NOT NULL,
                        PRIMARY KEY(`seriesId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_series_categoryId` ON `cached_series` (`categoryId`)"
                )
            }
        }
    }
}
