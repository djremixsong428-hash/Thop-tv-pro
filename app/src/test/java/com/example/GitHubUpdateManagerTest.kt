package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.update.AppUpdateManager
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GitHubUpdateManagerTest {

    private fun createManager(): AppUpdateManager {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return AppUpdateManager(context, OkHttpClient())
    }

    @Test
    fun `normalizes github repo url and builds direct apk download link`() {
        val manager = createManager()

        assertEquals(
            "https://api.github.com/repos/example-user/thop-tv/releases/latest",
            manager.normalizeFeedUrl("https://github.com/example-user/thop-tv")
        )
        assertEquals(
            "https://api.github.com/repos/example-user/thop-tv/releases/latest",
            manager.normalizeFeedUrl("https://github.com/example-user/thop-tv.git/")
        )
        assertEquals(
            "https://github.com/example-user/thop-tv/releases/latest/download/version.json",
            manager.normalizeFeedUrl("https://github.com/example-user/thop-tv/releases/latest/download/version.json")
        )
        assertEquals(
            "https://github.com/example-user/thop-tv/releases/latest/download/thop-tv-release.apk",
            manager.buildDirectApkDownloadUrl("https://github.com/example-user/thop-tv")
        )
        assertEquals(
            "https://github.com/example-user/thop-tv/releases/latest/download/thop-tv-release.apk",
            manager.buildDirectApkDownloadUrl("https://api.github.com/repos/example-user/thop-tv/releases/latest")
        )
        assertEquals("", manager.normalizeFeedUrl("http://github.com/example-user/thop-tv"))
    }

    @Test
    fun `parses github releases api json and prefers stable release apk`() {
        val manager = createManager()
        val payload = """
            {
              "tag_name": "v1.2.0",
              "name": "Thop TV v1.2.0 (Build 3)",
              "html_url": "https://github.com/example-user/thop-tv/releases/tag/v1.2.0",
              "body": "Smoother Fire TV Stick scrolling.\nversionCode: 3",
              "published_at": "2026-12-23T08:00:00Z",
              "assets": [
                {
                  "name": "thop-tv-v1.2.0-release.apk",
                  "size": 15000000,
                  "browser_download_url": "https://github.com/example-user/thop-tv/releases/download/v1.2.0/thop-tv-v1.2.0-release.apk",
                  "digest": "sha256:aaaa"
                },
                {
                  "name": "thop-tv-release.apk",
                  "size": 19293798,
                  "browser_download_url": "https://github.com/example-user/thop-tv/releases/download/v1.2.0/thop-tv-release.apk",
                  "digest": "sha256:deadbeef"
                }
              ]
            }
        """.trimIndent()

        val parsed = manager.parseUpdateJson(payload)
        assertNotNull(parsed)
        assertEquals(3, parsed!!.versionCode)
        assertEquals("1.2.0", parsed.versionName)
        assertEquals("v1.2.0", parsed.tagName)
        assertEquals("example-user/thop-tv", parsed.repoFullName)
        assertEquals("https://github.com/example-user/thop-tv/releases/tag/v1.2.0", parsed.htmlUrl)
        assertEquals(19293798L, parsed.fileSizeBytes)
        assertEquals("18.4 MB", parsed.formattedFileSize)
        assertEquals("2026-12-23", parsed.publishedAt)
        assertEquals("deadbeef", parsed.sha256Hex)
        assertTrue(parsed.releaseNotes.contains("Smoother Fire TV Stick scrolling"))
        assertTrue(parsed.downloadUrl.endsWith("/thop-tv-release.apk"))
        assertTrue(manager.isNewerUpdate(parsed))
    }

    @Test
    fun `rejects non-https release asset urls private hosts and compares semantic versions`() {
        val manager = createManager()
        val insecure = """
            {
              "tag_name": "v2.0",
              "assets": [
                {
                  "name": "thop-tv-release.apk",
                  "browser_download_url": "http://example.com/thop-tv-release.apk"
                }
              ]
            }
        """.trimIndent()
        assertNull(manager.parseUpdateJson(insecure))

        assertFalse(manager.isValidHttpsUrl("https://localhost/version.json"))
        assertFalse(manager.isValidHttpsUrl("https://127.0.0.1/version.json"))
        assertFalse(manager.isValidHttpsUrl("https://192.168.1.5/version.json"))
        assertFalse(manager.isValidHttpsUrl("https://169.254.169.254/latest/meta-data"))
        assertTrue(manager.isValidHttpsUrl("https://github.com/example-user/thop-tv"))
        assertEquals("example-user/thop-tv", manager.extractGitHubRepoFullName("https://github.com/example-user/thop-tv"))
        assertEquals("example-user/thop-tv", manager.extractGitHubRepoFullName("https://api.github.com/repos/example-user/thop-tv/releases/latest"))
        assertNull(manager.extractGitHubRepoFullName("https://github.com/only-owner"))
        assertEquals("", manager.normalizeFeedUrl("https://github.com/only-owner"))

        assertEquals("https://github.com/example-user/thop-tv", manager.normalizeUserRepoInput("example-user/thop-tv"))
        assertEquals("https://github.com/example-user/thop-tv", manager.normalizeUserRepoInput("github.com/example-user/thop-tv"))
        assertEquals("https://github.com/example-user/thop-tv", manager.normalizeUserRepoInput("http://github.com/example-user/thop-tv"))
        assertEquals("http://example.com/version.json", manager.normalizeUserRepoInput("http://example.com/version.json"))
        assertFalse(manager.isValidHttpsUrl(manager.normalizeUserRepoInput("http://example.com/version.json")))

        val releaseListJson = """
            [
              {
                "draft": true,
                "tag_name": "v9.9.9",
                "assets": [
                  { "name": "draft.apk", "browser_download_url": "https://github.com/example-user/thop-tv/releases/download/v9.9.9/draft.apk" }
                ]
              },
              {
                "draft": false,
                "prerelease": true,
                "tag_name": "v1.3.0-beta",
                "published_at": "2026-12-23T12:00:00Z",
                "assets": [
                  { "name": "thop-tv-debug-build-4.apk", "size": 20971520, "browser_download_url": "https://github.com/example-user/thop-tv/releases/download/v1.3.0-beta/thop-tv-debug-build-4.apk" }
                ]
              }
            ]
        """.trimIndent()
        val listParsed = manager.parseGitHubReleaseListJson(releaseListJson, "example-user/thop-tv")
        assertNotNull(listParsed)
        assertEquals("1.3.0-beta", listParsed!!.versionName)
        assertEquals("20.0 MB", listParsed.formattedFileSize)

        assertEquals("0 KB".takeIf { false } ?: "", com.example.data.update.formatFileSize(0L))
        assertEquals("512 KB", com.example.data.update.formatFileSize(512L * 1024L))
        assertEquals("12.5 MB", com.example.data.update.formatFileSize((12.5 * 1024 * 1024).toLong()))

        assertTrue(manager.compareVersionNames("1.1", "1.0") > 0)
        assertTrue(manager.compareVersionNames("v2.0.0", "1.9.9") > 0)
        assertEquals(0, manager.compareVersionNames("v1.0", "1.0.0"))
        assertFalse(manager.compareVersionNames("0.9", "1.0") > 0)
    }

    @Test
    fun `detects signing certificate mismatch and allows rotation or unavailable certs`() {
        val manager = createManager()

        assertTrue(manager.hasMatchingSigningCertificate(setOf("abc123"), setOf("abc123")))
        assertTrue(manager.hasMatchingSigningCertificate(setOf("oldkey"), setOf("oldkey", "newkey")))
        assertFalse(manager.hasMatchingSigningCertificate(setOf("abc123"), setOf("def456")))
        assertTrue(manager.hasMatchingSigningCertificate(emptySet(), setOf("def456")))
        assertTrue(manager.hasMatchingSigningCertificate(setOf("abc123"), emptySet()))
    }

    @Test
    fun `throttles auto sync to once or twice daily`() {
        val hourMs = 60L * 60L * 1000L
        val base = 1_700_000_000_000L

        assertEquals(12, com.example.data.local.AppPreferences.normalizeSyncIntervalHours(1))
        assertEquals(12, com.example.data.local.AppPreferences.normalizeSyncIntervalHours(12))
        assertEquals(24, com.example.data.local.AppPreferences.normalizeSyncIntervalHours(24))
        assertEquals(24, com.example.data.local.AppPreferences.normalizeSyncIntervalHours(48))

        // First run (never synced)
        assertTrue(com.example.data.local.AppPreferences.shouldRunAutoSync(base, 0L, 12))
        // Within 12 hours -> skip
        assertFalse(com.example.data.local.AppPreferences.shouldRunAutoSync(base + 11 * hourMs, base, 12))
        // At 12 hours -> run (twice daily)
        assertTrue(com.example.data.local.AppPreferences.shouldRunAutoSync(base + 12 * hourMs, base, 12))
        // Once daily (24h): skip at 12h and 23h, run at 24h
        assertFalse(com.example.data.local.AppPreferences.shouldRunAutoSync(base + 12 * hourMs, base, 24))
        assertFalse(com.example.data.local.AppPreferences.shouldRunAutoSync(base + 23 * hourMs, base, 24))
        assertTrue(com.example.data.local.AppPreferences.shouldRunAutoSync(base + 24 * hourMs, base, 24))
        // Clock rolled backwards -> allow sync
        assertTrue(com.example.data.local.AppPreferences.shouldRunAutoSync(base - hourMs, base, 12))
    }

    @Test
    fun `blocks version code downgrades and allows equal or newer builds`() {
        val manager = createManager()

        assertTrue(manager.isVersionDowngrade(installedVersionCode = 2L, candidateVersionCode = 1L))
        assertFalse(manager.isVersionDowngrade(installedVersionCode = 2L, candidateVersionCode = 2L))
        assertFalse(manager.isVersionDowngrade(installedVersionCode = 2L, candidateVersionCode = 3L))
        assertFalse(manager.isVersionDowngrade(installedVersionCode = 0L, candidateVersionCode = 1L))
    }
}
