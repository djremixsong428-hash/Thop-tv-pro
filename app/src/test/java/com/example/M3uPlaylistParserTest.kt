package com.example

import com.example.data.model.ContentType
import com.example.data.remote.M3uPlaylistParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uPlaylistParserTest {

    @Test
    fun parsesStandardExtM3uWithMetadataAndEpgUrl() {
        val sample = """
            #EXTM3U url-tvg="https://epg.example.com/guide.xml"
            #EXTINF:-1 tvg-id="zee.in" tvg-name="Zee TV" tvg-logo="https://img.example.com/zee.png" group-title="Entertainment" tvg-chno="12" catchup-days="7",Zee TV HD
            https://stream.example.com/zee/index.m3u8
            #EXTINF:-1 tvg-id="sony.in" tvg-logo="https://img.example.com/sony.png" group-title="Entertainment, Drama",Sony TV, Live
            http://stream.example.com/sony.ts
            #EXTGRP:Sports
            #EXTINF:-1,Star Sports 1
            https://stream.example.com/sports/index.m3u8
        """.trimIndent()

        val result = M3uPlaylistParser.parse(sample)

        assertEquals("https://epg.example.com/guide.xml", result.epgUrl)
        assertEquals(3, result.channels.size)
        assertEquals(3, result.categories.size)
        assertTrue(result.categories.all { it.contentType == ContentType.LIVE })

        val zee = result.channels[0]
        assertTrue(M3uPlaylistParser.isM3uChannel(zee.streamId))
        assertEquals("Zee TV HD", zee.name)
        assertEquals(12, zee.num)
        assertEquals("Entertainment", zee.categoryName)
        assertEquals("zee.in", zee.epgChannelId)
        assertEquals("https://img.example.com/zee.png", zee.iconUrl)
        assertTrue(zee.tvArchive)
        assertEquals(7, zee.tvArchiveDurationDays)
        assertEquals("https://stream.example.com/zee/index.m3u8", zee.directSource)

        val sony = result.channels[1]
        assertEquals("Sony TV, Live", sony.name)
        assertEquals("Entertainment, Drama", sony.categoryName)
        assertFalse(sony.tvArchive)

        val sports = result.channels[2]
        assertEquals("Sports", sports.categoryName)
        assertEquals("Star Sports 1", sports.name)
    }

    @Test
    fun generatesDeterministicIdsAndDeduplicatesExactEntries() {
        val sample = """
            #EXTM3U
            #EXTINF:-1 group-title="News",Aaj Tak
            https://stream.example.com/aajtak.m3u8
            #EXTINF:-1 group-title="News",Aaj Tak
            https://stream.example.com/aajtak.m3u8
            #EXTINF:-1 group-title="News",NDTV
            https://stream.example.com/ndtv.m3u8
        """.trimIndent()

        val first = M3uPlaylistParser.parse(sample)
        val second = M3uPlaylistParser.parse(sample)

        assertEquals(2, first.channels.size)
        assertEquals(first.channels[0].streamId, second.channels[0].streamId)
        assertNotEquals(first.channels[0].streamId, first.channels[1].streamId)
    }

    @Test
    fun rejectsUnsafeSchemesAndHtmlPayloads() {
        val mixed = """
            #EXTM3U
            #EXTINF:-1,Bad JS
            javascript:alert(1)
            #EXTINF:-1,Bad File
            file:///etc/passwd
            #EXTINF:-1,Good Channel
            https://stream.example.com/live.m3u8
        """.trimIndent()

        val result = M3uPlaylistParser.parse(mixed)
        assertEquals(1, result.channels.size)
        assertEquals("Good Channel", result.channels[0].name)

        assertNull(M3uPlaylistParser.normalizePlaylistUrl("ftp://example.com/list.m3u"))
        assertEquals(
            "https://example.com/...",
            M3uPlaylistParser.redactUrlForLog("https://example.com/secret_token_path.m3u?key=123")
        )

        var threwForHtml = false
        try {
            M3uPlaylistParser.parse("<!DOCTYPE html><html><body>Login</body></html>")
        } catch (_: IllegalArgumentException) {
            threwForHtml = true
        }
        assertTrue(threwForHtml)
    }

    @Test
    fun parsesExtVlcOptAndPipeStreamHeaders() {
        val sample = """
            #EXTM3U
            #EXTINF:-1 group-title="Live",Header Channel 1
            #EXTVLCOPT:http-user-agent=TiviMate/4.7.0
            #EXTVLCOPT:http-referrer=https://origin.example.com/
            https://stream.example.com/ch1/index.m3u8
            #EXTINF:-1 group-title="Live",Header Channel 2
            https://stream.example.com/ch2/index.m3u8|User-Agent=OTT%20Navigator&Referer=https%3A%2F%2Fref.example.com%2F
        """.trimIndent()

        val result = M3uPlaylistParser.parse(sample)
        assertEquals(2, result.channels.size)

        val ch1 = result.channels[0]
        assertEquals("https://stream.example.com/ch1/index.m3u8", ch1.directSource)
        assertEquals("TiviMate/4.7.0", ch1.httpUserAgent)
        assertEquals("https://origin.example.com/", ch1.httpReferer)

        val ch2 = result.channels[1]
        assertEquals("https://stream.example.com/ch2/index.m3u8", ch2.directSource)
        assertEquals("OTT Navigator", ch2.httpUserAgent)
        assertEquals("https://ref.example.com/", ch2.httpReferer)
    }
}
