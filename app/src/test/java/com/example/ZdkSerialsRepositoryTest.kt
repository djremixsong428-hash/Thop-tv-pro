package com.example

import com.example.data.model.ZdkCatalogLoadState
import com.example.data.remote.ZdkSerialsRepository
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ZdkSerialsRepositoryTest {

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
    fun rejectsHttpUrlAndNonHttpsEndpoints() {
        assertNull(ZdkSerialsRepository.normalizeAuthorizedHttpsUrl("http://zdkserials.site/"))
        assertNull(ZdkSerialsRepository.normalizeAuthorizedHttpsUrl("javascript:alert(1)"))
        assertEquals(
            "https://zdkserials.site/",
            ZdkSerialsRepository.normalizeAuthorizedHttpsUrl("https://zdkserials.site/")
        )
    }

    @Test
    fun returnsClearErrorWhenServerReturnsHtmlInsteadOfAuthorizedJson() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repo = ZdkSerialsRepository(
            context = context,
            okHttpClient = fakeClient(200, "text/html", "<!doctype html><html><body>Webpage</body></html>")
        )
        repo.clearCache()
        val result = repo.fetchSerials("https://zdkserials.site/", forceRefresh = true)
        assertTrue(result is ZdkCatalogLoadState.Error)
        val err = result as ZdkCatalogLoadState.Error
        assertTrue(err.isAccessBlocked)
        assertEquals("No Authorized API Found", err.title)
    }

    @Test
    fun returnsClearAccessBlockedErrorOnHttp403() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repo = ZdkSerialsRepository(
            context = context,
            okHttpClient = fakeClient(403, "text/plain", "Forbidden")
        )
        repo.clearCache()
        val result = repo.fetchSerials("https://zdkserials.site/", forceRefresh = true)
        assertTrue(result is ZdkCatalogLoadState.Error)
        val err = result as ZdkCatalogLoadState.Error
        assertTrue(err.isAccessBlocked)
        assertEquals(403, err.httpCode)
    }

    @Test
    fun parsesAuthorizedJsonCatalogAndCachesLocally() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val json = """
            {
              "serials": [
                {
                  "id": "s1",
                  "title": "Sample Authorized Show",
                  "posterUrl": "https://cdn.example.com/poster.jpg",
                  "channel": "Authorized TV",
                  "language": "Hindi",
                  "description": "Test description",
                  "episodes": [
                    {
                      "id": "e1",
                      "number": 1,
                      "title": "Episode 1",
                      "airDate": "2026-12-25",
                      "duration": "22m",
                      "streamUrl": "https://cdn.example.com/ep1.m3u8"
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        val repo = ZdkSerialsRepository(
            context = context,
            okHttpClient = fakeClient(200, "application/json", json)
        )
        repo.clearCache()

        val first = repo.fetchSerials("https://api.example.com/serials.json", forceRefresh = true)
        assertTrue(first is ZdkCatalogLoadState.Loaded)
        val loaded = first as ZdkCatalogLoadState.Loaded
        assertEquals(1, loaded.serials.size)
        assertEquals(false, loaded.fromCache)
        assertEquals("https://cdn.example.com/ep1.m3u8", loaded.serials[0].episodes[0].streamUrl)

        val second = repo.fetchSerials("https://api.example.com/serials.json", forceRefresh = false)
        assertTrue(second is ZdkCatalogLoadState.Loaded)
        assertEquals(true, (second as ZdkCatalogLoadState.Loaded).fromCache)
    }

    @Test
    fun parsesCategoriesAndSnakeCaseFieldsAndStripsNonHttpsUrls() {
        val json = """
            {
              "categories": ["Drama", "Comedy"],
              "serials": [
                {
                  "id": "s2",
                  "name": "Snake Case Show",
                  "poster_url": "http://insecure.example.com/poster.jpg",
                  "channel": "Demo Channel",
                  "language": "Hindi",
                  "genre": "Family",
                  "plot": "Sample plot",
                  "episodes": [
                    {
                      "id": "e1",
                      "episode_num": 3,
                      "name": "Ep Three",
                      "air_date": "2026-12-20",
                      "duration": "24m",
                      "thumbnail_url": "https://cdn.example.com/ep3.jpg",
                      "playbackUrl": "https://cdn.example.com/ep3.m3u8"
                    },
                    {
                      "id": "e2",
                      "episode_num": 4,
                      "name": "Insecure Ep",
                      "stream_url": "http://insecure.example.com/ep4.m3u8"
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val parsed = ZdkSerialsRepository.parseAuthorizedCatalog(json)
        assertEquals(listOf("Drama", "Comedy", "Family"), parsed.categories)
        assertEquals(1, parsed.serials.size)
        val serial = parsed.serials[0]
        assertEquals("Family", serial.category)
        assertNull(serial.posterUrl)
        assertEquals("2026-12-20", serial.episodes[0].airDate)
        assertEquals("https://cdn.example.com/ep3.m3u8", serial.episodes[0].streamUrl)
        assertNull(serial.episodes[1].streamUrl)
    }

    @Test
    fun returnsInvalidJsonFeedErrorOnMalformedJson() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repo = ZdkSerialsRepository(
            context = context,
            okHttpClient = fakeClient(200, "application/json", "{not-valid-json")
        )
        repo.clearCache()
        val result = repo.fetchSerials("https://api.example.com/bad.json", forceRefresh = true)
        assertTrue(result is ZdkCatalogLoadState.Error)
        assertEquals("Invalid JSON Feed", (result as ZdkCatalogLoadState.Error).title)
    }

    @Test
    fun trimMemoryCacheKeepsDiskCacheAvailableForOfflineFallback() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val json = """
            {
              "serials": [
                { "id": "s3", "title": "Cached Show", "category": "Drama" }
              ]
            }
        """.trimIndent()
        val onlineRepo = ZdkSerialsRepository(
            context = context,
            okHttpClient = fakeClient(200, "application/json", json)
        )
        onlineRepo.clearCache()
        val loaded = onlineRepo.fetchSerials("https://api.example.com/offline.json", forceRefresh = true)
        assertTrue(loaded is ZdkCatalogLoadState.Loaded)
        onlineRepo.trimMemoryCache()

        val offlineClient = OkHttpClient.Builder()
            .addInterceptor { throw java.io.IOException("No internet") }
            .build()
        val offlineRepo = ZdkSerialsRepository(context = context, okHttpClient = offlineClient)
        val fallback = offlineRepo.fetchSerials("https://api.example.com/offline.json", forceRefresh = true)
        assertTrue(fallback is ZdkCatalogLoadState.Loaded)
        val offlineLoaded = fallback as ZdkCatalogLoadState.Loaded
        assertTrue(offlineLoaded.fromCache)
        assertTrue(offlineLoaded.isStaleCache)
        assertEquals("Cached Show", offlineLoaded.serials[0].title)
        assertEquals(listOf("Drama"), offlineLoaded.categories)
    }
}
