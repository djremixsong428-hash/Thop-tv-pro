package com.example

import com.example.data.model.SeriesItem
import com.example.data.remote.HindiMarathiFilter
import com.example.data.remote.XtreamJsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class XtreamPerformanceTest {

    @Test
    fun `hindi marathi filter fast path matches strict rules`() {
        val cases = listOf(
            Triple("Star Plus HD", "IN | HINDI ENTERTAINMENT", ""),
            Triple("Taarak Mehta Ka Ooltah Chashmah", "Mixed General", "Comedy"),
            Triple("Colors Marathi HD", "MARATHI CHANNELS", ""),
            Triple("Avengers English Hindi Dual Audio", "HINDI MOVIES", ""),
            Triple("Sun TV Tamil", "HINDI ENTERTAINMENT", ""),
            Triple("Adult Movie 18+", "HINDI MOVIES", ""),
            Triple("Zee Marathi", "MARATHI", ""),
            Triple("Unknown Show", "UNLABELED", "")
        )

        for ((title, cat, extra) in cases) {
            val baseline = HindiMarathiFilter.matches(title, cat, extra)
            val catAllowed = HindiMarathiFilter.isAllowedCategory(cat)
            val tmkoc = if (catAllowed) null else HindiMarathiFilter.isTmkoc(title, cat, extra)
            val fast = if (!catAllowed && tmkoc != true) {
                false
            } else {
                HindiMarathiFilter.matches(title, cat, extra, knownTmkoc = tmkoc, categoryAlreadyAllowed = catAllowed)
            }
            assertEquals("Mismatch for ($title, $cat)", baseline, fast)
        }

        // Even when caller claims categoryAlreadyAllowed=true, block-list must still reject
        assertFalse(HindiMarathiFilter.matches("Adult 18+ Special", "HINDI", categoryAlreadyAllowed = true))
        assertFalse(HindiMarathiFilter.matches("Dual Audio Hollywood Movie", "HINDI", categoryAlreadyAllowed = true))
        assertFalse(HindiMarathiFilter.matches("Zee Tamil HD", "HINDI", categoryAlreadyAllowed = true))
        assertTrue(HindiMarathiFilter.matches("Sony SAB HD", "HINDI ENTERTAINMENT", categoryAlreadyAllowed = true))
    }

    @Test
    fun `streaming parsers drop non hindi marathi and keep tmkoc`() {
        val liveJson = """
            [
              {"stream_id":"1","num":1,"name":"Sony SAB HD","stream_icon":"https://example.com/sab.png","category_id":"10"},
              {"stream_id":"2","num":2,"name":"Sun TV Tamil","stream_icon":"https://example.com/sun.png","category_id":"10"},
              {"stream_id":"3","num":3,"name":"Star Pravah","stream_icon":"https://example.com/sp.png","category_id":"20"},
              {"stream_id":"4","num":4,"name":"English News","stream_icon":"https://example.com/en.png","category_id":"99"},
              {"stream_id":"5","num":5,"name":"TMKOC 24x7","stream_icon":"https://example.com/tmkoc.png","category_id":"99"}
            ]
        """.trimIndent()

        val catMap = mapOf("10" to "HINDI ENTERTAINMENT", "20" to "MARATHI CHANNELS")
        val channels = XtreamJsonParser.parseLiveChannelsStream(
            ByteArrayInputStream(liveJson.toByteArray(StandardCharsets.UTF_8)),
            catMap,
            catMap.keys
        )
        assertEquals(listOf("1", "3", "5"), channels.map { it.streamId })
    }

    @Test
    fun `series episode parsing sorts newest first and handles 1000 episodes quickly`() {
        val sb = StringBuilder()
        sb.append("""{"info":{"name":"TMKOC"},"episodes":{"1":[""")
        for (i in 1..1000) {
            if (i > 1) sb.append(',')
            val ts = 1700000000L + i * 3600L
            val dateStr = if (i % 2 == 0) """"added":"$ts"""" else """"added":"","info":{"releasedate":"2026-12-20 20:30:00"}"""
            sb.append("""{"id":"${10000 + i}","episode_num":$i,"title":"Episode $i","container_extension":"mp4",$dateStr}""")
        }
        sb.append("]}}")

        val fallback = SeriesItem(
            seriesId = "42",
            name = "TMKOC",
            coverUrl = null,
            backdropUrl = null,
            categoryId = "10",
            categoryName = "Hindi",
            plot = "",
            genre = "Comedy",
            releaseDate = "",
            rating = "",
            lastModified = 0L
        )

        val startMs = System.currentTimeMillis()
        val details = XtreamJsonParser.parseSeriesDetails(sb.toString(), fallback)
        val elapsedMs = System.currentTimeMillis() - startMs

        val episodes = details.seasons.single().episodes
        assertEquals(1000, episodes.size)
        assertEquals(1000, episodes.first().episodeNum)
        assertEquals(1, episodes.last().episodeNum)
        assertTrue("Expected formatted date/time label", episodes.first().airDateLabel.contains("•"))
        assertTrue("Expected ISO release date formatted label", episodes[1].airDateLabel.contains("•"))
        assertTrue("Parsing 1000 episodes took too long: ${elapsedMs}ms", elapsedMs < 4000L)
    }

    @Test
    fun `built in tmkoc 24x7 channel merges deduplicated and preserves tokenized m3u8 url`() {
        val channel = com.example.data.local.BuiltInChannels.liveChannels.single()
        assertEquals("Taarak Mehta Ka Ooltah Chashmah 24×7", channel.name)
        assertEquals("Entertainment / Comedy", channel.categoryName)
        assertTrue(HindiMarathiFilter.isHindi(channel.name, channel.categoryName))
        assertTrue(HindiMarathiFilter.isTmkoc(channel.name, channel.categoryName))

        val mergedOnce = com.example.data.local.BuiltInChannels.mergeWith(emptyList())
        val mergedTwice = com.example.data.local.BuiltInChannels.mergeWith(mergedOnce)
        assertEquals(1, mergedTwice.size)
        assertEquals(channel.streamId, mergedTwice.first().streamId)

        val fallbacks = com.example.data.remote.XtreamUrlBuilder.buildFallbackStreamUrls(
            primaryUrl = channel.directSource!!,
            isLive = true,
            directSource = channel.directSource
        )
        assertEquals(listOf(channel.directSource), fallbacks)
    }

    @Test
    fun `series parser handles non numeric season keys and deduplicates episode ids`() {
        val raw = """
            {
              "info": {"name": "Anupama"},
              "episodes": {
                "Season 2": [
                  {"id": "201", "episode_num": 1, "title": "Ep 1", "container_extension": "mp4"},
                  {"id": "201", "episode_num": 1, "title": "Ep 1 Duplicate", "container_extension": "mp4"},
                  {"id": "202", "episode_num": 2, "title": "Ep 2", "container_extension": "mp4"}
                ]
              }
            }
        """.trimIndent()
        val fallback = SeriesItem(
            seriesId = "77",
            name = "Anupama",
            coverUrl = null,
            backdropUrl = null,
            categoryId = "10",
            categoryName = "Hindi Serials",
            plot = "",
            genre = "Drama",
            releaseDate = "",
            rating = "",
            lastModified = 0L
        )
        val details = XtreamJsonParser.parseSeriesDetails(raw, fallback)
        assertEquals(1, details.seasons.size)
        assertEquals(2, details.seasons.first().seasonNumber)
        assertEquals(listOf("202", "201"), details.seasons.first().episodes.map { it.id })
    }
}
