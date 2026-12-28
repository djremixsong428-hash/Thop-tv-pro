package com.example

import com.example.data.local.AppPreferences
import com.example.data.model.AuthorizedMoviesFeedState
import com.example.data.remote.AuthorizedMoviesFeedRepository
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
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AuthorizedMoviesFeedRepositoryTest {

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
    fun rejectsNonHttpsAndPersistsAuthorizedMoviesFeedUrl() = runBlocking {
        assertNull(AuthorizedMoviesFeedRepository.normalizeAuthorizedHttpsUrl("http://example.com/movies.json"))
        assertNull(AuthorizedMoviesFeedRepository.normalizeAuthorizedHttpsUrl("javascript:alert(1)"))
        assertEquals(
            "https://cdn.example.com/movies.json",
            AuthorizedMoviesFeedRepository.normalizeAuthorizedHttpsUrl("https://cdn.example.com/movies.json")
        )

        val prefs = AppPreferences(RuntimeEnvironment.getApplication())
        val expected = "https://cdn.example.com/movies.json"
        prefs.setAuthorizedMoviesFeedUrl(expected)
        assertEquals(expected, prefs.authorizedMoviesFeedUrl.first())
    }

    @Test
    fun returnsNotConfiguredWhenUrlIsBlank() = runBlocking {
        val repo = AuthorizedMoviesFeedRepository(
            context = RuntimeEnvironment.getApplication(),
            okHttpClient = fakeClient(200, "application/json", "{}")
        )
        assertTrue(repo.fetchMovies("   ") is AuthorizedMoviesFeedState.NotConfigured)
    }

    @Test
    fun parsesMoviesJsonWithCategoriesSnakeCaseAndStripsHttpUrls() {
        val json = """
            {
              "categories": ["Drama", "Action"],
              "movies": [
                {
                  "stream_id": "m1",
                  "name": "Authorized Film",
                  "poster_url": "https://cdn.example.com/m1.jpg",
                  "backdrop_url": "http://insecure.example.com/bg.jpg",
                  "genre": "Classic",
                  "language": "Hindi",
                  "release_date": "2025",
                  "duration": "2h 10m",
                  "plot": "Sample synopsis",
                  "playback_url": "https://cdn.example.com/m1.m3u8"
                },
                {
                  "id": "m2",
                  "title": "Insecure Link Film",
                  "stream_url": "http://insecure.example.com/m2.mp4"
                }
              ]
            }
        """.trimIndent()

        val parsed = AuthorizedMoviesFeedRepository.parseAuthorizedMoviesCatalog(json)
        assertEquals(listOf("Drama", "Action", "Classic"), parsed.categories)
        assertEquals(2, parsed.movies.size)
        assertEquals("https://cdn.example.com/m1.jpg", parsed.movies[0].posterUrl)
        assertNull(parsed.movies[0].backdropUrl)
        assertEquals("https://cdn.example.com/m1.m3u8", parsed.movies[0].streamUrl)
        assertEquals("2025", parsed.movies[0].year)
        assertNull(parsed.movies[1].streamUrl)
    }

    @Test
    fun rejectsHtmlAndMalformedJsonAndSupportsOfflineStaleCache() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val htmlRepo = AuthorizedMoviesFeedRepository(
            context = context,
            okHttpClient = fakeClient(200, "text/html", "<html><body>Webpage</body></html>")
        )
        htmlRepo.clearCache()
        val htmlResult = htmlRepo.fetchMovies("https://example.com/movies", forceRefresh = true)
        assertTrue(htmlResult is AuthorizedMoviesFeedState.Error)
        assertEquals("No Authorized JSON Feed", (htmlResult as AuthorizedMoviesFeedState.Error).title)

        val badJsonRepo = AuthorizedMoviesFeedRepository(
            context = context,
            okHttpClient = fakeClient(200, "application/json", "{invalid")
        )
        badJsonRepo.clearCache()
        val badResult = badJsonRepo.fetchMovies("https://example.com/bad.json", forceRefresh = true)
        assertTrue(badResult is AuthorizedMoviesFeedState.Error)
        assertEquals("Invalid JSON Feed", (badResult as AuthorizedMoviesFeedState.Error).title)

        val validJson = """[{"id":"m9","title":"Offline Movie","category":"Drama","streamUrl":"https://cdn.example.com/m9.mp4"}]"""
        val onlineRepo = AuthorizedMoviesFeedRepository(
            context = context,
            okHttpClient = fakeClient(200, "application/json", validJson)
        )
        onlineRepo.clearCache()
        val fresh = onlineRepo.fetchMovies("https://example.com/movies.json", forceRefresh = true)
        assertTrue(fresh is AuthorizedMoviesFeedState.Loaded)
        assertFalse((fresh as AuthorizedMoviesFeedState.Loaded).fromCache)
        onlineRepo.trimMemoryCache()

        val offlineClient = OkHttpClient.Builder()
            .addInterceptor { throw IOException("No network") }
            .build()
        val offlineRepo = AuthorizedMoviesFeedRepository(context = context, okHttpClient = offlineClient)
        val fallback = offlineRepo.fetchMovies("https://example.com/movies.json", forceRefresh = true)
        assertTrue(fallback is AuthorizedMoviesFeedState.Loaded)
        val stale = fallback as AuthorizedMoviesFeedState.Loaded
        assertTrue(stale.fromCache)
        assertTrue(stale.isStaleCache)
        assertEquals("Offline Movie", stale.movies.single().title)
    }
}
