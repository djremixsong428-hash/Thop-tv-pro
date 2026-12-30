package com.example

import com.example.data.remote.StalkerPortalRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StalkerPortalParserTest {

    @Test
    fun normalizesPortalUrlsAndValidatesMacAddresses() {
        assertEquals(
            "https://portal.example.com/stalker_portal",
            StalkerPortalRepository.normalizePortalUrl("https://portal.example.com/stalker_portal/c/")
        )
        assertEquals(
            "http://portal.example.com:8080",
            StalkerPortalRepository.normalizePortalUrl("http://portal.example.com:8080/server/load.php")
        )
        assertNull(StalkerPortalRepository.normalizePortalUrl("ftp://portal.example.com/"))

        assertEquals(
            "AA:BB:CC:DD:EE:FF",
            StalkerPortalRepository.normalizeMacAddress("aa-bb-cc-dd-ee-ff")
        )
        assertNull(StalkerPortalRepository.normalizeMacAddress("not-a-mac"))
    }

    @Test
    fun parsesHandshakeGenresChannelsAndCreateLink() {
        val token = StalkerPortalRepository.parseHandshakeToken(
            """{"js":{"token":"abc123token"}}"""
        )
        assertEquals("abc123token", token)

        val genres = StalkerPortalRepository.parseGenres(
            """{"js":[{"id":"*","title":"All"},{"id":"10","title":"News"},{"id":"20","title":"Movies"}]}"""
        )
        assertEquals(2, genres.size)
        assertEquals("News", genres["10"]?.name)

        val catalog = StalkerPortalRepository.parseAllChannels(
            """
            {
              "js": {
                "data": [
                  {
                    "id": "101",
                    "name": "Example News HD",
                    "number": "1",
                    "cmd": "ffmpeg http://stream.example.com/ch/101",
                    "logo": "https://img.example.com/101.png",
                    "tv_genre_id": "10",
                    "xmltv_id": "news.ex",
                    "enable_tv_archive": "1",
                    "tv_archive_duration": 3
                  }
                ]
              }
            }
            """.trimIndent(),
            genres
        )
        assertEquals(1, catalog.channels.size)
        assertEquals(1, catalog.categories.size)
        val ch = catalog.channels.first()
        assertTrue(StalkerPortalRepository.isStalkerChannel(ch.streamId))
        assertFalse(StalkerPortalRepository.isStalkerChannel("m3u_12345"))
        assertEquals("News", ch.categoryName)
        assertTrue(ch.tvArchive)
        assertEquals(3, ch.tvArchiveDurationDays)
        assertEquals("https://img.example.com/101.png", ch.iconUrl)

        val resolved = StalkerPortalRepository.parseCreateLinkUrl(
            """{"js":{"cmd":"ffmpeg https://stream.example.com/live/101.m3u8?token=xyz"}}"""
        )
        assertEquals("https://stream.example.com/live/101.m3u8?token=xyz", resolved)
        assertNull(
            StalkerPortalRepository.parseCreateLinkUrl(
                """{"js":{"cmd":"javascript:alert(1)"}}"""
            )
        )
    }
}
