package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.toCacheEntity
import com.example.data.local.toDomain
import com.example.data.model.Category
import com.example.data.model.ContentType
import com.example.data.model.LiveChannel
import com.example.data.model.MovieItem
import com.example.data.model.SeriesItem
import com.example.ui.AuthUiState
import com.example.ui.TvAppUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupOptimizationTest {

    @Test
    fun defaultUiState_showsHomeImmediatelyWithoutBlockingAuthCheck() {
        val state = TvAppUiState()
        assertTrue(
            "Startup authState must default to Guest so Home renders immediately without blocking splash",
            state.authState is AuthUiState.Guest
        )
    }

    @Test
    fun catalogCacheDao_supportsIsolatedSectionCachingAndClearAll() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.catalogCacheDao()

        val liveCat = Category(id = "l1", name = "News", contentType = ContentType.LIVE)
        val movieCat = Category(id = "m1", name = "Action", contentType = ContentType.MOVIE)
        val seriesCat = Category(id = "s1", name = "Drama", contentType = ContentType.SERIES)

        val channel = LiveChannel(
            streamId = "ch1",
            num = 1,
            name = "Live News HD",
            iconUrl = "https://cdn.example.com/news.png",
            categoryId = "l1",
            categoryName = "News",
            epgChannelId = "epg1",
            tvArchive = true,
            tvArchiveDurationDays = 7,
            directSource = null
        )
        val movie = MovieItem(
            streamId = "mv1",
            name = "Sample Movie",
            posterUrl = "https://cdn.example.com/mv.jpg",
            backdropUrl = null,
            categoryId = "m1",
            categoryName = "Action",
            rating = "8.1",
            containerExtension = "mp4",
            year = "2024",
            added = 1000L,
            directSource = null
        )
        val series = SeriesItem(
            seriesId = "sr1",
            name = "Sample Series",
            coverUrl = "https://cdn.example.com/sr.jpg",
            backdropUrl = null,
            categoryId = "s1",
            categoryName = "Drama",
            plot = "Plot",
            genre = "Drama",
            releaseDate = "2024-01-01",
            rating = "8.5",
            lastModified = 2000L
        )

        dao.replaceLive(listOf(liveCat.toCacheEntity("LIVE", 0)), listOf(channel.toCacheEntity()))
        dao.replaceMovies(listOf(movieCat.toCacheEntity("MOVIES", 0)), listOf(movie.toCacheEntity()))
        dao.replaceSeries(listOf(seriesCat.toCacheEntity("SERIES", 0)), listOf(series.toCacheEntity()))

        assertEquals(3, dao.getAllCategories().size)
        assertEquals(1, dao.getAllLiveChannels().size)
        assertEquals(1, dao.getAllMovies().size)
        assertEquals(1, dao.getAllSeries().size)

        // Updating movies only must preserve cached live channels & series
        val movie2 = movie.copy(streamId = "mv2", name = "Second Movie", added = 2000L)
        dao.replaceMovies(listOf(movieCat.toCacheEntity("MOVIES", 0)), listOf(movie2.toCacheEntity()))
        assertEquals(1, dao.getAllLiveChannels().size)
        assertEquals(1, dao.getAllSeries().size)
        assertEquals("mv2", dao.getAllMovies().first().toDomain().streamId)

        // Clear all resets every cached catalog table
        dao.clearAll()
        assertTrue(dao.getAllCategories().isEmpty())
        assertTrue(dao.getAllLiveChannels().isEmpty())
        assertTrue(dao.getAllMovies().isEmpty())
        assertTrue(dao.getAllSeries().isEmpty())
        db.close()
    }

    @Test
    fun migration2To3_preservesExistingUserDataAndCreatesCacheTables() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "verify_migration_2_3.db"
        context.deleteDatabase(dbName)
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        val v2 = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        v2.execSQL(
            """
            CREATE TABLE `favorites` (
                `compositeKey` TEXT NOT NULL PRIMARY KEY,
                `itemId` TEXT NOT NULL,
                `contentType` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `subtitle` TEXT NOT NULL,
                `imageUrl` TEXT,
                `containerExtension` TEXT NOT NULL,
                `categoryId` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        v2.execSQL(
            """
            CREATE TABLE `watch_history` (
                `compositeKey` TEXT NOT NULL PRIMARY KEY,
                `itemId` TEXT NOT NULL,
                `contentType` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `subtitle` TEXT NOT NULL,
                `imageUrl` TEXT,
                `containerExtension` TEXT NOT NULL,
                `categoryId` TEXT NOT NULL,
                `positionMs` INTEGER NOT NULL,
                `durationMs` INTEGER NOT NULL,
                `parentSeriesId` TEXT,
                `seasonNumber` INTEGER NOT NULL,
                `episodeNumber` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        v2.execSQL(
            """
            CREATE TABLE `imported_serials` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `title` TEXT NOT NULL,
                `posterUrl` TEXT,
                `channel` TEXT NOT NULL,
                `language` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `sourceLabel` TEXT NOT NULL,
                `importedAtMs` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        v2.execSQL(
            """
            CREATE TABLE `imported_episodes` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `serialId` TEXT NOT NULL,
                `seasonNumber` INTEGER NOT NULL,
                `episodeNumber` INTEGER NOT NULL,
                `title` TEXT NOT NULL,
                `airDate` TEXT NOT NULL,
                `duration` TEXT NOT NULL,
                `thumbnailUrl` TEXT,
                `streamUrl` TEXT,
                FOREIGN KEY(`serialId`) REFERENCES `imported_serials`(`id`) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        v2.execSQL("CREATE INDEX `index_imported_episodes_serialId` ON `imported_episodes` (`serialId`)")
        v2.execSQL("INSERT INTO `favorites` VALUES ('live_9','9','live','Saved Channel','HD',NULL,'m3u8','c1',1000)")
        v2.execSQL("INSERT INTO `imported_serials` VALUES ('ser_1','Saved Serial',NULL,'Star','Hindi','Drama','Desc','JSON',5000)")
        v2.version = 2
        v2.close()

        val migrated = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        assertEquals(1, migrated.mediaDao().observeFavorites().first().size)
        assertEquals("Saved Serial", migrated.importedSerialDao().observeAllWithEpisodes().first().first().serial.title)

        val liveCat = Category(id = "c9", name = "Entertainment", contentType = ContentType.LIVE)
        migrated.catalogCacheDao().replaceLive(listOf(liveCat.toCacheEntity("LIVE", 0)), emptyList())
        assertEquals(1, migrated.catalogCacheDao().getAllCategories().size)

        migrated.close()
        context.deleteDatabase(dbName)
    }
}
