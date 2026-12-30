package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.LiveStreamFormat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "tv_settings")

class AppPreferences(private val context: Context) {

    val liveStreamFormat: Flow<LiveStreamFormat> = context.settingsDataStore.data.map { prefs ->
        LiveStreamFormat.fromExtension(prefs[KEY_LIVE_FORMAT])
    }

    val autoPlayNextEpisode: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_AUTO_PLAY_NEXT] ?: true
    }

    val autoLoginEnabled: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_AUTO_LOGIN_ENABLED] ?: true
    }

    val lastSavedServerUrl: Flow<String> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_LAST_SERVER_URL].orEmpty()
    }

    val lastSavedUsername: Flow<String> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_LAST_USERNAME].orEmpty()
    }

    val updateFeedUrl: Flow<String> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_UPDATE_FEED_URL].orEmpty()
    }

    val customSerialWebsiteName: Flow<String> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_CUSTOM_SERIAL_WEB_NAME].orEmpty()
    }

    val customSerialWebsiteUrl: Flow<String> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_CUSTOM_SERIAL_WEB_URL].orEmpty()
    }

    val zdkApiUrl: Flow<String> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_ZDK_API_URL].orEmpty()
    }

    val authorizedMoviesFeedUrl: Flow<String> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_AUTHORIZED_MOVIES_FEED_URL].orEmpty()
    }

    val m3uPlaylistUrl: Flow<String> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_M3U_PLAYLIST_URL] ?: DEFAULT_M3U_PLAYLIST_URL
    }

    val preferredPlayerId: Flow<String> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_PREFERRED_PLAYER_ID] ?: "internal"
    }

    val dismissedUpdateVersionCode: Flow<Int> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_DISMISSED_UPDATE_CODE] ?: 0
    }

    val lastCatalogSyncMs: Flow<Long> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_LAST_CATALOG_SYNC_MS] ?: 0L
    }

    val lastUpdateCheckMs: Flow<Long> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_LAST_UPDATE_CHECK_MS] ?: 0L
    }

    /**
     * Allowed values: 12 (twice a day, default) or 24 (once a day).
     */
    val autoSyncIntervalHours: Flow<Int> = context.settingsDataStore.data.map { prefs ->
        normalizeSyncIntervalHours(prefs[KEY_AUTO_SYNC_INTERVAL_HOURS] ?: DEFAULT_SYNC_INTERVAL_HOURS)
    }

    suspend fun setLiveStreamFormat(format: LiveStreamFormat) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_LIVE_FORMAT] = format.extension
        }
    }

    suspend fun setAutoPlayNextEpisode(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_AUTO_PLAY_NEXT] = enabled
        }
    }

    suspend fun setAutoLoginEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_AUTO_LOGIN_ENABLED] = enabled
        }
    }

    suspend fun setLastSavedLoginHints(serverUrl: String, username: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_LAST_SERVER_URL] = serverUrl.trim()
            prefs[KEY_LAST_USERNAME] = username.trim()
        }
    }

    suspend fun setUpdateFeedUrl(url: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_UPDATE_FEED_URL] = url.trim()
        }
    }

    suspend fun setCustomSerialWebsite(name: String, url: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_CUSTOM_SERIAL_WEB_NAME] = name.trim()
            prefs[KEY_CUSTOM_SERIAL_WEB_URL] = url.trim()
        }
    }

    suspend fun setZdkApiUrl(url: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_ZDK_API_URL] = url.trim()
        }
    }

    suspend fun setAuthorizedMoviesFeedUrl(url: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_AUTHORIZED_MOVIES_FEED_URL] = url.trim()
        }
    }

    suspend fun setM3uPlaylistUrl(url: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_M3U_PLAYLIST_URL] = url.trim()
        }
    }

    suspend fun setPreferredPlayerId(playerId: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_PREFERRED_PLAYER_ID] = playerId.trim().ifEmpty { "internal" }
        }
    }

    suspend fun setDismissedUpdateVersionCode(versionCode: Int) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_DISMISSED_UPDATE_CODE] = versionCode
        }
    }

    suspend fun setLastCatalogSyncMs(timestampMs: Long) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_LAST_CATALOG_SYNC_MS] = timestampMs.coerceAtLeast(0L)
        }
    }

    suspend fun setLastUpdateCheckMs(timestampMs: Long) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_LAST_UPDATE_CHECK_MS] = timestampMs.coerceAtLeast(0L)
        }
    }

    suspend fun setAutoSyncIntervalHours(hours: Int) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_AUTO_SYNC_INTERVAL_HOURS] = normalizeSyncIntervalHours(hours)
        }
    }

    suspend fun clear() {
        context.settingsDataStore.edit { it.clear() }
    }

    companion object {
        const val SYNC_INTERVAL_TWICE_DAILY_HOURS = 12
        const val SYNC_INTERVAL_ONCE_DAILY_HOURS = 24
        const val DEFAULT_SYNC_INTERVAL_HOURS = SYNC_INTERVAL_TWICE_DAILY_HOURS
        const val DEFAULT_M3U_PLAYLIST_URL = "https://nexagentv.online/qpnndvkg.m3u"

        fun normalizeSyncIntervalHours(hours: Int): Int {
            return if (hours >= SYNC_INTERVAL_ONCE_DAILY_HOURS) {
                SYNC_INTERVAL_ONCE_DAILY_HOURS
            } else {
                SYNC_INTERVAL_TWICE_DAILY_HOURS
            }
        }

        fun shouldRunAutoSync(
            nowMs: Long,
            lastSyncMs: Long,
            intervalHours: Int
        ): Boolean {
            if (lastSyncMs <= 0L) return true
            val elapsedMs = nowMs - lastSyncMs
            if (elapsedMs < 0L) return true // device clock rolled back
            val requiredMs = normalizeSyncIntervalHours(intervalHours).toLong() * 60L * 60L * 1000L
            return elapsedMs >= requiredMs
        }

        private val KEY_LIVE_FORMAT = stringPreferencesKey("live_stream_format")
        private val KEY_AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next_episode")
        private val KEY_AUTO_LOGIN_ENABLED = booleanPreferencesKey("auto_login_enabled")
        private val KEY_LAST_SERVER_URL = stringPreferencesKey("last_saved_server_url")
        private val KEY_LAST_USERNAME = stringPreferencesKey("last_saved_username")
        private val KEY_UPDATE_FEED_URL = stringPreferencesKey("update_feed_url")
        private val KEY_CUSTOM_SERIAL_WEB_NAME = stringPreferencesKey("custom_serial_web_name")
        private val KEY_CUSTOM_SERIAL_WEB_URL = stringPreferencesKey("custom_serial_web_url")
        private val KEY_ZDK_API_URL = stringPreferencesKey("zdk_authorized_api_url")
        private val KEY_AUTHORIZED_MOVIES_FEED_URL = stringPreferencesKey("authorized_movies_feed_url")
        private val KEY_M3U_PLAYLIST_URL = stringPreferencesKey("m3u_playlist_url")
        private val KEY_PREFERRED_PLAYER_ID = stringPreferencesKey("preferred_player_id")
        private val KEY_DISMISSED_UPDATE_CODE = intPreferencesKey("dismissed_update_version_code")
        private val KEY_LAST_CATALOG_SYNC_MS = longPreferencesKey("last_catalog_sync_ms")
        private val KEY_LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
        private val KEY_AUTO_SYNC_INTERVAL_HOURS = intPreferencesKey("auto_sync_interval_hours")
    }
}
