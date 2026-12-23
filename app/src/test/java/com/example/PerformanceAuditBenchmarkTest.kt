package com.example

import com.example.data.model.LiveChannel
import com.example.data.model.SeriesItem
import com.example.data.remote.XtreamJsonParser
import com.example.ui.screens.SerialChannelCatalog
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Host JVM micro-benchmark used strictly for before/after CPU regression checks
 * on pure Kotlin hot paths. Numbers reflect the build host JVM, NOT a physical
 * Amazon Fire TV Stick Lite device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PerformanceAuditBenchmarkTest {

    private fun buildSyntheticSeries(count: Int): List<SeriesItem> {
        val networks = listOf(
            "Star Plus", "Colors TV", "Sony SAB", "Zee TV", "Sony SET",
            "Star Bharat", "&TV", "Dangal TV", "Shemaroo TV",
            "Star Pravah", "Zee Marathi", "Colors Marathi", "Sony Marathi",
            "Sun Marathi", "Fakt Marathi", "Hindi Drama", "Marathi Natak"
        )
        return List(count) { i ->
            val net = networks[i % networks.size]
            SeriesItem(
                seriesId = "${1000 + i}",
                name = "$net Show Episode Set $i",
                coverUrl = "https://example.com/poster_$i.jpg",
                backdropUrl = null,
                categoryId = "${i % 20}",
                categoryName = "$net Serials",
                plot = "Daily entertainment show $i",
                genre = if (net.contains("Marathi") || net.contains("Pravah")) "Marathi Drama" else "Hindi Drama",
                releaseDate = "2026-12-01",
                rating = "8.2",
                lastModified = 1766000000L + i
            )
        }
    }

    private fun buildSyntheticLiveChannels(count: Int): List<LiveChannel> {
        val prefixes = listOf(
            "IN | Star Plus HD", "IN | Star Plus 4K UHD", "IN | Star Gold HD",
            "IN | Colors HD", "IN | Colors Cineplex HD", "IN | Colors Marathi HD",
            "IN | Sony SAB HD", "IN | Sony SAB 4K HEVC", "IN | Sony MAX HD",
            "IN | Zee TV HD", "IN | Zee Cinema HD", "IN | Zee Marathi HD",
            "IN | Sony SET HD", "IN | Star Bharat HD", "IN | &TV HD",
            "IN | Dangal TV", "IN | Shemaroo TV", "IN | Star Pravah HD",
            "IN | Sony Marathi HD", "IN | Sun Marathi HD", "IN | Fakt Marathi",
            "IN | Random Regional Channel", "IN | Music Beats HD", "IN | News 24x7"
        )
        return List(count) { i ->
            val base = prefixes[i % prefixes.size]
            LiveChannel(
                streamId = "${5000 + i}",
                num = i + 1,
                name = "$base #$i - Live",
                iconUrl = "https://example.com/logo_$i.png",
                categoryId = "${i % 30}",
                categoryName = "IN | ENTERTAINMENT",
                epgChannelId = null,
                tvArchive = i % 5 == 0,
                tvArchiveDurationDays = if (i % 5 == 0) 3 else 0
            )
        }
    }

    private fun medianMs(warmup: Int = 3, iterations: Int = 11, block: () -> Unit): Double {
        repeat(warmup) { block() }
        val samples = DoubleArray(iterations)
        for (i in 0 until iterations) {
            val t0 = System.nanoTime()
            block()
            samples[i] = (System.nanoTime() - t0) / 1_000_000.0
        }
        samples.sort()
        return samples[iterations / 2]
    }

    @Test
    fun `measure buildChannelGroups and parseSeriesDetails host jvm timings`() {
        val series = buildSyntheticSeries(600)
        val live = buildSyntheticLiveChannels(1500)

        var groupCount = 0
        var logoHits = 0
        val groupMedianMs = medianMs(warmup = 3, iterations = 11) {
            val groups = SerialChannelCatalog.buildChannelGroups(series, live)
            groupCount = groups.size
            logoHits = groups.count { it.logoUrl != null }
        }

        val sb = StringBuilder(120_000)
        sb.append("""{"info":{"name":"TMKOC"},"episodes":{"1":[""")
        for (i in 1..1000) {
            if (i > 1) sb.append(',')
            val ts = 1700000000L + i * 3600L
            val dateStr = if (i % 2 == 0) """"added":"$ts"""" else """"added":"","info":{"releasedate":"2026-12-20 20:30:00"}"""
            sb.append("""{"id":"${10000 + i}","episode_num":$i,"title":"Episode $i","container_extension":"mp4",$dateStr}""")
        }
        sb.append("]}}")
        val payload = sb.toString()
        val fallback = series.first()

        var epCount = 0
        val parseMedianMs = medianMs(warmup = 2, iterations = 9) {
            val parsed = XtreamJsonParser.parseSeriesDetails(payload, fallback)
            epCount = parsed.seasons.single().episodes.size
        }

        println(
            "HOST_JVM_BENCH groups=$groupCount logoHits=$logoHits " +
                "buildChannelGroups_median_ms=${"%.3f".format(groupMedianMs)} " +
                "episodes=$epCount parseSeriesDetails1000_median_ms=${"%.3f".format(parseMedianMs)}"
        )

        assertTrue(groupCount >= 15)
        assertTrue(logoHits >= 12)
        assertTrue(epCount == 1000)
    }
}
