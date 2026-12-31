package com.example

import com.example.data.StalkerClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StalkerClientTest {

    @Test
    fun normalizeStalkerUrl_convertsWebPortalPathToLoadPhp() {
        assertEquals(
            "http://new.dittotvv.cc/stalker_portal/server/load.php",
            StalkerClient.normalizeStalkerUrl("http://new.dittotvv.cc/stalker_portal/c/")
        )
        assertEquals(
            "http://new.dittotvv.cc/stalker_portal/server/load.php",
            StalkerClient.normalizeStalkerUrl("http://new.dittotvv.cc/stalker_portal/c")
        )
        assertEquals(
            "http://new.dittotvv.cc/stalker_portal/server/load.php",
            StalkerClient.normalizeStalkerUrl(
                "http://new.dittotvv.cc/stalker_portal/server/load.php?type=stb&action=handshake"
            )
        )
    }

    @Test
    fun defaultConfig_matchesRequiredPortalAndMac() {
        assertEquals(
            "http://new.dittotvv.cc/stalker_portal/server/load.php",
            StalkerClient.DEFAULT_BASE_URL
        )
        assertEquals("00:1A:79:00:2F:AE", StalkerClient.DEFAULT_MAC_ADDRESS)
        assertTrue(
            StalkerClient.buildCookieHeader("00:1A:79:00:2F:AE").contains("mac=00%3A1A%3A79%3A00%3A2F%3AAE")
        )
    }

    @Test
    fun parseHandshakeGenresChannelsAndCreateLink() {
        val token = StalkerClient.parseHandshakeToken("""{"js":{"token":"ABC123TOKEN"}}""")
        assertEquals("ABC123TOKEN", token)

        val genresJson = """{"js":[{"id":"*","title":"All"},{"id":"5","title":"Education","alias":"edu"}]}"""
        val genres = StalkerClient.parseGenresResponse(genresJson)
        assertEquals(1, genres.size)
        assertEquals("Education", genres[0].title)

        val channelsJson = """
            {"js":{"data":[
                {"id":"101","number":"2","name":"Sony TV","tv_genre_id":"5","cmd":"ffmpeg http://example.com/live/2","logo":"sony.png"},
                {"id":"100","number":"1","name":"Zee TV SD","tv_genre_id":"5","cmd":"ffrt http://example.com/live/1","logo":""}
            ]}}
        """.trimIndent()
        val channels = StalkerClient.parseChannelsResponse(
            body = channelsJson,
            portalOriginBase = "http://new.dittotvv.cc",
            genresById = mapOf("5" to "Education")
        )
        assertEquals(2, channels.size)
        assertEquals("Zee TV SD", channels[0].name)
        assertEquals("Education", channels[0].genreTitle)
        assertEquals("http://new.dittotvv.cc/stalker_portal/misc/logos/320/sony.png", channels[1].logoUrl)

        val link = StalkerClient.parseCreateLinkUrl("""{"js":{"cmd":"ffmpeg http://stream.example.com/hls/live.m3u8"}}""")
        assertEquals("http://stream.example.com/hls/live.m3u8", link)
        assertNull(StalkerClient.parseCreateLinkUrl("""{"js":{"cmd":""}}"""))
        assertNotNull(StalkerClient.extractAuthError("""{"js":{"error":"Authorization failed"}}"""))
    }

    @Test
    fun stalkerLocalCache_savesAndLoadsSnapshot() {
        kotlinx.coroutines.runBlocking {
            val tempFile = java.io.File.createTempFile("stalker_cache_test", ".json")
            tempFile.deleteOnExit()
            val cache = com.example.data.local.StalkerLocalCache(tempFile)
            val genres = listOf(com.example.data.StalkerGenre("5", "Education", "edu"))
            val channels = listOf(
                com.example.data.StalkerChannel(
                    id = "100",
                    number = 1,
                    name = "Zee TV SD",
                    shortLogo = "ZEETV",
                    genreId = "5",
                    genreTitle = "Education",
                    cmd = "ffmpeg http://example.com/live/1",
                    logoUrl = null,
                    badgeColors = listOf(
                        androidx.compose.ui.graphics.Color(0xFFFF8C00),
                        androidx.compose.ui.graphics.Color(0xFFE52D27)
                    )
                )
            )
            cache.saveSnapshot(
                portalUrl = StalkerClient.DEFAULT_BASE_URL,
                macAddress = StalkerClient.DEFAULT_MAC_ADDRESS,
                genres = genres,
                channels = channels
            )
            val loaded = cache.loadSnapshot()
            assertNotNull(loaded)
            assertEquals(1, loaded!!.genres.size)
            assertEquals("Education", loaded.genres[0].title)
            assertEquals(1, loaded.channels.size)
            assertEquals("Zee TV SD", loaded.channels[0].name)
            cache.clear()
            assertNull(cache.loadSnapshot())
        }
    }
}
