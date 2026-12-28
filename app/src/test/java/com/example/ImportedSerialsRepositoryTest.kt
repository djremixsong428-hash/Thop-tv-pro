package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.remote.ImportedSerialsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ImportedSerialsRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: ImportedSerialsRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ImportedSerialsRepository(db.importedSerialDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun importAndExport_roundTripsAuthorizedJsonWithSeasonsInRoom() = runTest {
        val inputJson = """
            {
              "categories": ["Drama"],
              "serials": [
                {
                  "id": "show_1",
                  "title": "Sample Drama",
                  "posterUrl": "https://cdn.example.com/poster.jpg",
                  "channel": "Demo TV",
                  "language": "Hindi",
                  "category": "Drama",
                  "description": "Authorized fixture show.",
                  "seasons": [
                    {
                      "season": 1,
                      "episodes": [
                        {
                          "id": "ep_1",
                          "number": 1,
                          "title": "Pilot",
                          "airDate": "2026-01-01",
                          "duration": "22m",
                          "streamUrl": "https://cdn.example.com/s1e1.m3u8"
                        }
                      ]
                    },
                    {
                      "season": 2,
                      "episodes": [
                        {
                          "id": "ep_2",
                          "number": 1,
                          "title": "Return",
                          "streamUrl": "http://insecure.example.com/skip.m3u8"
                        }
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val result = repository.importFromJson(inputJson, sourceLabel = "unit-test")
        assertTrue(result is ImportedSerialsRepository.ImportResult.Success)
        result as ImportedSerialsRepository.ImportResult.Success
        assertEquals(1, result.serialCount)
        assertEquals(2, result.episodeCount)

        val stored = repository.observeSerials().first()
        assertEquals(1, stored.size)
        assertEquals("Sample Drama", stored[0].title)
        assertEquals("Hindi", stored[0].language)
        assertTrue(stored[0].isImported)
        assertEquals(2, stored[0].episodes.size)
        assertEquals(1, stored[0].episodes[0].seasonNumber)
        assertEquals("https://cdn.example.com/s1e1.m3u8", stored[0].episodes[0].streamUrl)
        assertEquals(2, stored[0].episodes[1].seasonNumber)
        // Non-HTTPS URL must be stripped safely
        assertNull(stored[0].episodes[1].streamUrl)

        val exported = ImportedSerialsRepository.exportToJson(stored)
        assertTrue(exported.contains("\"Sample Drama\""))
        assertTrue(exported.contains("\"seasonNumber\": 2"))

        // Re-importing exported JSON must succeed cleanly
        repository.clearAll()
        assertTrue(repository.getAllSerialsOnce().isEmpty())

        val reimport = repository.importFromJson(exported, sourceLabel = "reimport")
        assertTrue(reimport is ImportedSerialsRepository.ImportResult.Success)
        assertEquals(1, repository.getAllSerialsOnce().size)
    }

    @Test
    fun importFromJson_rejectsHtmlAndEmptyAndMalformed() = runTest {
        val html = "<!DOCTYPE html><html><body>zdk_load_more</body></html>"
        val htmlRes = repository.importFromJson(html)
        assertTrue(htmlRes is ImportedSerialsRepository.ImportResult.Failure)

        val emptyRes = repository.importFromJson("   ")
        assertTrue(emptyRes is ImportedSerialsRepository.ImportResult.Failure)

        val badJson = "{broken"
        val badRes = repository.importFromJson(badJson)
        assertTrue(badRes is ImportedSerialsRepository.ImportResult.Failure)

        val noEntries = """{"serials": []}"""
        val noEntriesRes = repository.importFromJson(noEntries)
        assertTrue(noEntriesRes is ImportedSerialsRepository.ImportResult.Failure)
    }

    @Test
    fun deleteSerial_cascadesEpisodes() = runTest {
        val json = """
            {"serials":[{"id":"s1","title":"Show 1","episodes":[{"id":"e1","number":1,"title":"Ep 1"}]}]}
        """.trimIndent()
        repository.importFromJson(json)
        assertEquals(1, repository.getAllSerialsOnce().size)

        repository.deleteSerial("s1")
        assertTrue(repository.getAllSerialsOnce().isEmpty())
    }
}
