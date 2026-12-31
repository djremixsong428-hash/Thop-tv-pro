package com.example

import androidx.compose.ui.graphics.Color
import com.example.data.FastPortalRepository
import com.example.data.StalkerChannel
import com.example.data.StalkerClient
import com.example.data.StalkerGenre
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FastPortalRepositoryTest {

    @Test
    fun fastOkHttpClient_usesShortTimeouts() {
        val client = FastPortalRepository.fastOkHttpClient()
        assertEquals(5_000, client.connectTimeoutMillis)
        assertEquals(8_000, client.readTimeoutMillis)
        assertEquals(5_000, client.writeTimeoutMillis)
    }

    @Test
    fun snapshot_persistsGenresChannelsFavoritesAndRecentlyWatched() = runBlocking {
        val file = File.createTempFile("nextgen_fast_repo_test", ".json")
        file.deleteOnExit()
        val repo = FastPortalRepository(snapshotFile = file)

        val genres = listOf(StalkerGenre(id = "5", title = "Education", alias = "edu"))
        val channels = listOf(
            StalkerChannel(
                id = "1",
                number = 1,
                name = "Zee TV SD",
                shortLogo = "ZEETV",
                genreId = "5",
                genreTitle = "Education",
                cmd = "ffmpeg http://example.com/live/1",
                logoUrl = null,
                badgeColors = listOf(Color(0xFFFFC107), Color(0xFFFF3D00))
            )
        )
        repo.saveUserState(
            genres = genres,
            channels = channels,
            favorites = setOf("1"),
            recentlyWatchedIds = listOf("1")
        )

        val loaded = repo.loadSnapshot()
        assertNotNull(loaded)
        assertEquals(1, loaded!!.genres.size)
        assertEquals("Education", loaded.genres[0].title)
        assertEquals(1, loaded.channels.size)
        assertEquals("Zee TV SD", loaded.channels[0].name)
        assertTrue("1" in loaded.favorites)
        assertEquals(listOf("1"), loaded.recentlyWatchedIds)
        assertEquals(StalkerClient.DEFAULT_BASE_URL, loaded.portalUrl)
    }
}
