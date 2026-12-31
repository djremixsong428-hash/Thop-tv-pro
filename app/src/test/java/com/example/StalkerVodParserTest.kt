package com.example

import com.example.data.model.StalkerVodDefaults
import com.example.data.remote.StalkerVodRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StalkerVodParserTest {

    @Test
    fun `parses user provided dittotvv stalker vod endpoint url`() {
        val config = StalkerVodRepository.parseEndpointUrl(StalkerVodDefaults.DEFAULT_ENDPOINT_URL)
        assertNotNull(config)
        assertEquals("http://new.dittotvv.cc/stalker_portal/server/load.php", config!!.apiUrl)
        assertEquals("http://new.dittotvv.cc/stalker_portal", config.portalBaseUrl)
        assertEquals("*", config.category)
        assertEquals("8831", config.movieId)
        assertEquals("899", config.seasonId)
        assertEquals(351, config.page)
        assertEquals("added", config.sortBy)
    }

    @Test
    fun `rejects invalid scheme and normalizes valid portal base url`() {
        assertNull(StalkerVodRepository.parseEndpointUrl("ftp://example.com/stalker_portal"))
        assertNull(StalkerVodRepository.parseEndpointUrl("not-a-url"))

        val baseConfig = StalkerVodRepository.parseEndpointUrl("http://example.com/stalker_portal/c/")
        assertNotNull(baseConfig)
        assertEquals("http://example.com/stalker_portal/server/load.php", baseConfig!!.apiUrl)
        assertEquals("http://example.com/stalker_portal", baseConfig.portalBaseUrl)
    }

    @Test
    fun `normalizes valid mac addresses and rejects invalid ones`() {
        assertEquals("00:1A:79:AA:BB:CC", StalkerVodRepository.normalizeMac("001a79aabbcc"))
        assertEquals("00:1A:79:AA:BB:CC", StalkerVodRepository.normalizeMac("00-1a-79-aa-bb-cc"))
        assertNull(StalkerVodRepository.normalizeMac(""))
        assertNull(StalkerVodRepository.normalizeMac("00:1A:79:ZZ:00:11"))
        assertNull(StalkerVodRepository.normalizeMac("00:1A:79"))
    }

    @Test
    fun `extracts authorization errors without false positives on valid vod json`() {
        val authFailPlain = "Authorization failed."
        assertNotNull(StalkerVodRepository.extractAuthorizationError(authFailPlain))

        val authFailJson = """{"js":{"status":0,"msg":"Access denied"}}"""
        assertEquals("Access denied", StalkerVodRepository.extractAuthorizationError(authFailJson))

        val validVodJson = """{"js":{"total_items":1,"data":[{"id":"1","name":"Authorization Failed Documentary","cmd":"ffmpeg http://cdn.example.com/v.mp4"}]}}"""
        assertNull(StalkerVodRepository.extractAuthorizationError(validVodJson))
    }

    @Test
    fun `parses handshake token vod list and create link response`() {
        val token = StalkerVodRepository.parseHandshakeToken("""{"js":{"token":"ABC123TOKEN"}}""")
        assertEquals("ABC123TOKEN", token)

        val vodJson = """
            {
              "js": {
                "total_items": 250,
                "max_page_items": 14,
                "data": [
                  {
                    "id": "8831",
                    "name": "Sample Episode",
                    "year": "2024",
                    "rating_imdb": "8.1",
                    "screenshot_uri": "/stalker_portal/screenshots/8831.jpg",
                    "cmd": "ffmpeg http://cdn.example.com/vod/8831.mp4",
                    "is_series": "1"
                  }
                ]
              }
            }
        """.trimIndent()
        val parsed = StalkerVodRepository.parseVodListResponse(vodJson, "http://new.dittotvv.cc", 351)
        assertEquals(250, parsed.totalItems)
        assertEquals(1, parsed.items.size)
        val item = parsed.items.first()
        assertEquals("8831", item.id)
        assertEquals("Sample Episode", item.title)
        assertEquals("http://new.dittotvv.cc/stalker_portal/screenshots/8831.jpg", item.posterUrl)
        assertTrue(item.isSeries)

        val resolved = StalkerVodRepository.parseCreateLinkResponse(
            """{"js":{"cmd":"ffmpeg http://stream.example.com/movie.m3u8?token=xyz"}}"""
        )
        assertEquals("http://stream.example.com/movie.m3u8?token=xyz", resolved)
    }
}
