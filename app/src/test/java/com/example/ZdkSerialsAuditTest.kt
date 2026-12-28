package com.example

import com.example.data.local.AppPreferences
import com.example.data.local.DevicePerformanceProfile
import com.example.data.model.ZdkCatalogLoadState
import com.example.data.remote.ZdkSerialsRepository
import com.example.ui.screens.SerialStreamHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ZdkSerialsAuditTest {

    private fun fakeClient(code: Int, contentType: String, body: String): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("Test")
                    .header("Content-Type", contentType)
                    .body(body.toResponseBody(contentType.toMediaType()))
                    .build()
            }
            .build()
    }

    @Test
    fun appPreferencesPersistsAuthorizedZdkApiUrl() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val prefs = AppPreferences(context)
        val expected = "https://api.authorized-partner.example/v1/serials.json"
        prefs.setZdkApiUrl(expected)
        assertEquals(expected, prefs.zdkApiUrl.first())
    }

    @Test
    fun rejectsOversizedResponseOverTwoMegabytesForLowRamTvSafety() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val hugePayload = "{" + "\"x\":\"" + "a".repeat(2 * 1024 * 1024 + 128) + "\"}"
        val repo = ZdkSerialsRepository(
            context = context,
            okHttpClient = fakeClient(200, "application/json", hugePayload)
        )
        repo.clearCache()
        val result = repo.fetchSerials("https://api.example.com/huge.json", forceRefresh = true)
        assertTrue(result is ZdkCatalogLoadState.Error)
        assertEquals("Response Too Large", (result as ZdkCatalogLoadState.Error).title)
    }

    @Test
    fun recoversGracefullyFromCorruptDiskCacheFile() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val cacheFile = File(context.cacheDir, "zdk_serials_cache.json")
        cacheFile.writeText("{{{corrupted-cache", Charsets.UTF_8)

        val validJson = """{"shows":[{"series_id":"k1","title":"Recovered Show","episodes":[]}]}"""
        val repo = ZdkSerialsRepository(
            context = context,
            okHttpClient = fakeClient(200, "application/json", validJson)
        )
        val result = repo.fetchSerials("https://api.example.com/shows.json", forceRefresh = false)
        assertTrue(result is ZdkCatalogLoadState.Loaded)
        val loaded = result as ZdkCatalogLoadState.Loaded
        assertFalse(loaded.fromCache)
        assertEquals("Recovered Show", loaded.serials.single().title)
    }

    @Test
    fun parsesTopLevelArrayAndDataWrapperFixtures() {
        val topLevelArray = """
            [
              {
                "id": "a1",
                "title": "Array Show",
                "category": "Historical",
                "poster": "https://cdn.example.com/a1.jpg"
              }
            ]
        """.trimIndent()
        val parsedArray = ZdkSerialsRepository.parseAuthorizedCatalog(topLevelArray)
        assertEquals(1, parsedArray.serials.size)
        assertEquals(listOf("Historical"), parsedArray.categories)

        val dataWrapper = """
            {
              "data": [
                {
                  "id": "d1",
                  "name": "Data Wrapper Show",
                  "categories": ["Mythology", "Drama"],
                  "episodes": [
                    {
                      "number": 1,
                      "title": "Pilot",
                      "url": "https://cdn.example.com/pilot.mp4"
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        val parsedData = ZdkSerialsRepository.parseAuthorizedCatalog(dataWrapper)
        assertEquals(1, parsedData.serials.size)
        assertEquals("Mythology", parsedData.serials[0].category)
        assertEquals("https://cdn.example.com/pilot.mp4", parsedData.serials[0].episodes[0].streamUrl)
    }

    @Test
    fun returnsEmptyResultErrorWhenFeedHasNoValidSerials() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repo = ZdkSerialsRepository(
            context = context,
            okHttpClient = fakeClient(200, "application/json", """{"serials":[]}""")
        )
        repo.clearCache()
        val result = repo.fetchSerials("https://api.example.com/empty.json", forceRefresh = true)
        assertTrue(result is ZdkCatalogLoadState.Error)
        assertEquals("No Serials Returned", (result as ZdkCatalogLoadState.Error).title)
    }

    @Test
    fun serialStreamHelperValidatesAuthorizedStreamsAndExtensions() {
        assertEquals(
            "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
            SerialStreamHelper.normalizeStreamUrl("https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8")
        )
        assertNull(SerialStreamHelper.normalizeStreamUrl("javascript:alert(1)"))
        assertNull(SerialStreamHelper.normalizeStreamUrl("file:///sdcard/video.mp4"))
        assertEquals("m3u8", SerialStreamHelper.containerExtensionFor("https://cdn.example.com/ep1.m3u8"))
        assertEquals("mp4", SerialStreamHelper.containerExtensionFor("https://cdn.example.com/ep1.mp4"))
        assertEquals("ts", SerialStreamHelper.containerExtensionFor("https://cdn.example.com/live.ts"))
        assertTrue(SerialStreamHelper.isLikelyVodStream("https://cdn.example.com/ep1.mp4"))
        assertFalse(SerialStreamHelper.isLikelyVodStream("https://cdn.example.com/ep1.m3u8"))
    }

    @Test
    fun devicePerformanceProfileEnforcesReasonableMemoryCaps() {
        val context = RuntimeEnvironment.getApplication()
        DevicePerformanceProfile.init(context)
        assertTrue(DevicePerformanceProfile.playerTargetBufferBytes in 16 * 1024 * 1024..32 * 1024 * 1024)
        assertTrue(DevicePerformanceProfile.imageDiskCacheBytes <= 64L * 1024L * 1024L)
        assertTrue(DevicePerformanceProfile.landscapePosterWidthPx <= 400)
        assertTrue(DevicePerformanceProfile.landscapePosterHeightPx <= 225)
    }
}
