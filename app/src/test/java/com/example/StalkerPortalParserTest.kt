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

    @Test
    fun handlesWrappedGenresCmdsArrayRelativeLogosAndAuthFailure() {
        assertTrue(StalkerPortalRepository.isAuthorizationFailure("Authorization failed."))
        assertTrue(StalkerPortalRepository.isAuthorizationFailure("Forbidden"))
        assertFalse(StalkerPortalRepository.isAuthorizationFailure("""{"js":{"data":[]}}"""))

        val genres = StalkerPortalRepository.parseGenres(
            """{"js":{"data":[{"id":30,"title":"Sports"}]}}"""
        )
        assertEquals("Sports", genres["30"]?.name)

        val catalog = StalkerPortalRepository.parseAllChannels(
            """
            {
              "js": {
                "total_items": 42,
                "data": [
                  {
                    "ch_id": 205,
                    "name": "Example Sports",
                    "number": 7,
                    "cmds": [{"url": "ffrt http://stream.example.com/ch/205"}],
                    "logo": "/stalker_portal/misc/logos/320/205.png",
                    "tv_genre_id": 30
                  }
                ]
              }
            }
            """.trimIndent(),
            genres,
            portalBaseUrl = "https://portal.example.com/stalker_portal"
        )
        assertEquals(1, catalog.channels.size)
        val ch = catalog.channels.first()
        assertEquals("stalker_205", ch.streamId)
        assertEquals(7, ch.num)
        assertEquals("Sports", ch.categoryName)
        assertEquals("https://portal.example.com/stalker_portal/misc/logos/320/205.png", ch.iconUrl)
        assertEquals("stalker_cmd://ffrt http://stream.example.com/ch/205", ch.directSource)

        assertEquals(
            42,
            StalkerPortalRepository.parseTotalItems("""{"js":{"total_items":"42"}}""")
        )
        assertEquals(
            "https://stream.example.com/live/205.m3u8",
            StalkerPortalRepository.parseCreateLinkUrl(
                """{"js":{"cmd":"ffrt3 https://stream.example.com/live/205.m3u8"}}"""
            )
        )
    }

    @Test
    fun validatesPortalInputsAndExtractsStructuredAuthErrors() {
        assertEquals(
            "https://portal.example.com/stalker_portal",
            StalkerPortalRepository.validatePortalUrl("https://portal.example.com/stalker_portal/c/index.html?lang=en")
                .getOrNull()
        )
        assertTrue(StalkerPortalRepository.validatePortalUrl("").isFailure)
        assertTrue(StalkerPortalRepository.validatePortalUrl("ftp://portal.example.com").isFailure)

        assertTrue(StalkerPortalRepository.validateMacAddress("00:00:00:00:00:00").isFailure)
        assertTrue(StalkerPortalRepository.validateMacAddress("FF:FF:FF:FF:FF:FF").isFailure)
        assertTrue(StalkerPortalRepository.validateMacAddress("GG:11:22:33:44:55").isFailure)
        assertEquals(
            "12:34:56:AB:CD:EF",
            StalkerPortalRepository.validateMacAddress("12-34-56-ab-cd-ef").getOrNull()
        )

        assertTrue(
            StalkerPortalRepository.extractAuthorizationError("Access denied")
                ?.contains("denied access", ignoreCase = true) == true
        )
        assertTrue(
            StalkerPortalRepository.extractAuthorizationError("""{"js":{"blocked":"1","block_msg":"Subscription expired"}}""")
                ?.contains("Subscription expired") == true
        )
        assertTrue(
            StalkerPortalRepository.extractAuthorizationError("""{"js":{"status":1,"msg":"Wrong MAC address"}}""")
                ?.contains("Wrong MAC address") == true
        )
        assertTrue(
            StalkerPortalRepository.extractAuthorizationError("""{"error":"Unauthorized device"}""")
                ?.contains("Unauthorized device") == true
        )
        assertNull(
            StalkerPortalRepository.extractAuthorizationError("""{"js":{"token":"validtoken","status":0}}""")
        )
    }
}
