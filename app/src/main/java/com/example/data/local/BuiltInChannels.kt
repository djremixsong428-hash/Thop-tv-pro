package com.example.data.local

import com.example.BuildConfig
import com.example.data.model.LiveChannel
import com.example.data.repository.CatalogSnapshot

/**
 * Built-in direct 24×7 Live TV channels available in both Guest and Authenticated modes.
 * Kept separate from LocalCatalogCache so stream metadata updates take effect immediately on upgrade.
 */
object BuiltInChannels {
    const val TMKOC_24X7_ID = "builtin_tmkoc_24x7"
    const val TMKOC_24X7_NAME = "Taarak Mehta Ka Ooltah Chashmah 24×7"
    const val TMKOC_24X7_CATEGORY_ID = "builtin_ent_comedy"
    const val TMKOC_24X7_CATEGORY_NAME = "Entertainment / Comedy"
    const val TMKOC_24X7_STREAM_URL =
        "http://23.237.132.10/CF5A68754DSTZZZZc833e8f3322f4cf893389d62b0ed593f4acaf9c28b088e895b7f4da32cb71083b186d622eb/index.m3u8?token=2f334b393025a3b1fdc5d2d1fc5a6547"

    private val TMKOC_24X7_ICON_URI: String =
        "android.resource://${BuildConfig.APPLICATION_ID}/drawable/img_tmkoc_24x7_logo"

    val liveChannels: List<LiveChannel> = listOf(
        LiveChannel(
            streamId = TMKOC_24X7_ID,
            num = 1,
            name = TMKOC_24X7_NAME,
            iconUrl = TMKOC_24X7_ICON_URI,
            categoryId = TMKOC_24X7_CATEGORY_ID,
            categoryName = TMKOC_24X7_CATEGORY_NAME,
            epgChannelId = null,
            tvArchive = false,
            tvArchiveDurationDays = 0,
            directSource = TMKOC_24X7_STREAM_URL
        )
    )

    private val byId: Map<String, LiveChannel> = liveChannels.associateBy { it.streamId }

    fun isBuiltIn(streamId: String): Boolean = streamId in byId

    fun findById(streamId: String): LiveChannel? = byId[streamId]

    fun mergeWith(channels: List<LiveChannel>): List<LiveChannel> {
        if (channels.isEmpty()) return liveChannels
        val builtInIds = byId.keys
        val merged = ArrayList<LiveChannel>(liveChannels.size + channels.size)
        merged.addAll(liveChannels)
        for (ch in channels) {
            if (ch.streamId !in builtInIds) merged.add(ch)
        }
        return merged
    }

    fun mergeIntoSnapshot(snapshot: CatalogSnapshot): CatalogSnapshot {
        val mergedLive = mergeWith(snapshot.liveChannels)
        return if (mergedLive.size == snapshot.liveChannels.size &&
            snapshot.liveChannels.firstOrNull()?.streamId == TMKOC_24X7_ID
        ) {
            snapshot
        } else {
            snapshot.copy(liveChannels = mergedLive)
        }
    }
}
