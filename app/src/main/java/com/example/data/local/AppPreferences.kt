package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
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

    val updateFeedUrl: Flow<String> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_UPDATE_FEED_URL].orEmpty()
    }

    val dismissedUpdateVersionCode: Flow<Int> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_DISMISSED_UPDATE_CODE] ?: 0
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

    suspend fun setUpdateFeedUrl(url: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_UPDATE_FEED_URL] = url.trim()
        }
    }

    suspend fun setDismissedUpdateVersionCode(versionCode: Int) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_DISMISSED_UPDATE_CODE] = versionCode
        }
    }

    suspend fun clear() {
        context.settingsDataStore.edit { it.clear() }
    }

    private companion object {
        val KEY_LIVE_FORMAT = stringPreferencesKey("live_stream_format")
        val KEY_AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next_episode")
        val KEY_UPDATE_FEED_URL = stringPreferencesKey("update_feed_url")
        val KEY_DISMISSED_UPDATE_CODE = intPreferencesKey("dismissed_update_version_code")
    }
}
