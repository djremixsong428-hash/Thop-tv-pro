package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.model.ZdkCatalogLoadState
import com.example.data.model.ZdkEpisode
import com.example.data.model.ZdkSerial
import com.example.data.model.ZdkSerialsUiState
import com.example.data.remote.ImportedSerialsRepository
import com.example.ui.screens.ZdkSerialsScreen
import com.example.ui.theme.MyAndroidTvTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1280dp-h720dp-land-mdpi")
class TvSerialManagerVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleMultiSeasonSerial = ZdkSerial(
        id = "verified_show",
        title = "Verified Drama",
        posterUrl = "https://cdn.example.com/verified.jpg",
        channel = "Demo TV",
        language = "Hindi",
        category = "Drama",
        description = "Authorized multi-season test show.",
        isImported = true,
        episodes = listOf(
            ZdkEpisode(
                id = "ep_s1_1",
                number = 1,
                seasonNumber = 1,
                title = "Season One Pilot",
                duration = "22m",
                streamUrl = "https://cdn.example.com/s1e1.m3u8"
            ),
            ZdkEpisode(
                id = "ep_s2_1",
                number = 1,
                seasonNumber = 2,
                title = "Season Two Premiere",
                duration = "24m",
                streamUrl = "https://cdn.example.com/s2e1.mp4"
            )
        )
    )

    @Test
    fun tvSerialsScreen_showsImportButton_inErrorState() {
        composeRule.setContent {
            MyAndroidTvTheme {
                ZdkSerialsScreen(
                    uiState = ZdkSerialsUiState(
                        loadState = ZdkCatalogLoadState.Error(
                            title = "No Authorized API Found",
                            message = "HTML scraping is disabled.",
                            sourceUrl = ZdkSerialsUiState.DEFAULT_ZDK_SITE_URL,
                            isAccessBlocked = true
                        )
                    ),
                    onRetry = {},
                    onSaveApiUrl = {},
                    onSelectCategory = {},
                    onSearchQueryChange = {},
                    onEpisodeSearchQueryChange = {},
                    onOpenSerial = {},
                    onCloseSerial = {},
                    onPlayEpisode = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithTag("zdk_import_serials_button").assertIsDisplayed()
        composeRule.onNodeWithTag("zdk_error_import_button").assertIsDisplayed()
    }

    @Test
    fun tvSerialsScreen_seasonSelectionFiltersEpisodesAndTriggersPlayback() {
        var playedEpisode: ZdkEpisode? = null
        composeRule.setContent {
            MyAndroidTvTheme {
                ZdkSerialsScreen(
                    uiState = ZdkSerialsUiState(
                        importedSerials = listOf(sampleMultiSeasonSerial),
                        selectedSerial = sampleMultiSeasonSerial
                    ),
                    onRetry = {},
                    onSaveApiUrl = {},
                    onSelectCategory = {},
                    onSearchQueryChange = {},
                    onEpisodeSearchQueryChange = {},
                    onOpenSerial = {},
                    onCloseSerial = {},
                    onPlayEpisode = { _, ep -> playedEpisode = ep }
                )
            }
        }

        // Both seasons visible under All Seasons
        composeRule.onNodeWithTag("zdk_season_chip_all").assertIsDisplayed()
        composeRule.onNodeWithTag("zdk_season_chip_1").assertIsDisplayed()
        composeRule.onNodeWithTag("zdk_season_chip_2").assertIsDisplayed()
        composeRule.onNodeWithTag("zdk_episode_row_ep_s1_1").assertIsDisplayed()
        composeRule.onNodeWithTag("zdk_episode_row_ep_s2_1").assertIsDisplayed()

        // Filter to Season 2 only
        composeRule.onNodeWithTag("zdk_season_chip_2").performClick()
        composeRule.onNodeWithTag("zdk_episode_row_ep_s2_1").assertIsDisplayed()
        composeRule.onNodeWithTag("zdk_episode_row_ep_s1_1").assertDoesNotExist()

        // Trigger playback of authorized HTTPS episode
        composeRule.onNodeWithTag("zdk_episode_row_ep_s2_1").performClick()
        assertEquals("ep_s2_1", playedEpisode?.id)
        assertEquals("https://cdn.example.com/s2e1.mp4", playedEpisode?.streamUrl)
        assertEquals(2, playedEpisode?.seasonNumber)
    }

    @Test
    fun jsonFileImportExportAndRoomPersistenceAcrossRestart() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "verify_restart_test.db"
        context.deleteDatabase(dbName)
        val inputFile = File(context.cacheDir, "serials_import_test.json")
        val exportFile = File(context.cacheDir, "serials_export_test.json")

        val jsonPayload = """
            {
              "serials": [
                {
                  "id": "file_show",
                  "title": "File Imported Show",
                  "language": "Marathi",
                  "category": "Family",
                  "channel": "Demo Marathi",
                  "episodes": [
                    {
                      "id": "fs_s1_e1",
                      "season": 1,
                      "number": 1,
                      "title": "Opening Episode",
                      "streamUrl": "https://cdn.example.com/marathi_s1e1.m3u8"
                    },
                    {
                      "id": "fs_s2_e1",
                      "season": 2,
                      "number": 1,
                      "title": "Second Season",
                      "streamUrl": "https://cdn.example.com/marathi_s2e1.mp4"
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        inputFile.writeText(jsonPayload, Charsets.UTF_8)

        // Session 1: import from JSON file URI into file-backed Room DB
        val dbSession1 = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        val repo1 = ImportedSerialsRepository(dbSession1.importedSerialDao())
        val importRes = repo1.importFromUri(context, Uri.fromFile(inputFile))
        assertTrue(importRes is ImportedSerialsRepository.ImportResult.Success)
        assertEquals(1, (importRes as ImportedSerialsRepository.ImportResult.Success).serialCount)
        assertEquals(2, importRes.episodeCount)

        val exportedRes = repo1.exportToUri(context, Uri.fromFile(exportFile), repo1.getAllSerialsOnce())
        assertTrue(exportedRes is ImportedSerialsRepository.ExportResult.Success)
        assertTrue(exportFile.readText(Charsets.UTF_8).contains("File Imported Show"))
        dbSession1.close()

        // Session 2 (simulating full app restart): reopen same Room database file
        val dbSession2 = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        val repo2 = ImportedSerialsRepository(dbSession2.importedSerialDao())
        val persisted = repo2.getAllSerialsOnce()
        assertEquals(1, persisted.size)
        assertEquals("File Imported Show", persisted[0].title)
        assertEquals("Marathi", persisted[0].language)
        assertEquals(2, persisted[0].episodes.size)
        assertEquals(1, persisted[0].episodes[0].seasonNumber)
        assertEquals(2, persisted[0].episodes[1].seasonNumber)
        assertEquals("https://cdn.example.com/marathi_s2e1.mp4", persisted[0].episodes[1].streamUrl)

        dbSession2.close()
        context.deleteDatabase(dbName)
        inputFile.delete()
        exportFile.delete()
    }

    @Test
    fun migration1To2_preservesExistingFavoritesAndWatchHistory() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "verify_migration_1_2.db"
        context.deleteDatabase(dbName)
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Create legacy v1 schema manually and insert existing user data
        val legacy = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        legacy.execSQL(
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
        legacy.execSQL(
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
        legacy.execSQL(
            "INSERT INTO `favorites` VALUES ('live_1','1','live','Test Channel','HD',NULL,'m3u8','cat1',1000)"
        )
        legacy.execSQL(
            "INSERT INTO `watch_history` VALUES ('movie_1','1','movie','Test Movie','Drama',NULL,'mp4','cat2',50000,120000,NULL,0,0,2000)"
        )
        legacy.version = 1
        legacy.close()

        // Open through Room v3 with MIGRATION_1_2 and MIGRATION_2_3
        val migrated = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        val favs = migrated.mediaDao().observeFavorites().first()
        val history = migrated.mediaDao().getHistoryItem("movie_1")
        assertEquals(50000L, history?.positionMs)
        assertEquals("Test Movie", history?.title)

        // New table is usable immediately after migration
        val importedRepo = ImportedSerialsRepository(migrated.importedSerialDao())
        val res = importedRepo.importFromJson(
            """{"serials":[{"id":"m1","title":"Post Migration Show","episodes":[]}]}"""
        )
        assertTrue(res is ImportedSerialsRepository.ImportResult.Success)
        assertFalse(importedRepo.getAllSerialsOnce().isEmpty())

        migrated.close()
        context.deleteDatabase(dbName)
        assertEquals(1, favs.size)
        assertEquals("Test Channel", favs[0].title)
    }
}
