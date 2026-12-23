package com.example.data.local

import android.app.ActivityManager
import android.content.Context

/**
 * Runtime hardware profile used to protect low-RAM streaming sticks (e.g., Amazon Fire TV Stick Lite,
 * 1 GB RAM, Fire OS 7) from excessive CPU, GPU, RAM, disk, and heat load without changing any features.
 */
object DevicePerformanceProfile {
    @Volatile
    var isLowRamDevice: Boolean = false
        private set

    fun init(context: Context) {
        val am = context.getSystemService(ActivityManager::class.java)
        val memInfo = ActivityManager.MemoryInfo()
        val lowTotalMem = runCatching {
            am?.getMemoryInfo(memInfo)
            // Fire TV Stick Lite reports ~1 GB; treat <= 2.2 GB devices as memory-constrained
            memInfo.totalMem in 1L..2_300_000_000L
        }.getOrDefault(false)
        isLowRamDevice = (am?.isLowRamDevice == true) || lowTotalMem
    }

    val maxConcurrentCategoryFetches: Int
        get() = if (isLowRamDevice) 2 else 4

    val catalogCacheMaxBytes: Long
        get() = if (isLowRamDevice) 4L * 1024L * 1024L else 8L * 1024L * 1024L

    val imageMemoryCachePercent: Double
        get() = if (isLowRamDevice) 0.12 else 0.18

    val imageDiskCacheBytes: Long
        get() = if (isLowRamDevice) 24L * 1024L * 1024L else 64L * 1024L * 1024L

    val homeRowItemLimit: Int
        get() = if (isLowRamDevice) 14 else 24

    val landscapePosterWidthPx: Int
        get() = if (isLowRamDevice) 288 else 400

    val landscapePosterHeightPx: Int
        get() = if (isLowRamDevice) 162 else 225

    val portraitPosterWidthPx: Int
        get() = if (isLowRamDevice) 216 else 300

    val portraitPosterHeightPx: Int
        get() = if (isLowRamDevice) 324 else 450

    val channelLogoWidthPx: Int
        get() = if (isLowRamDevice) 280 else 420

    val channelLogoHeightPx: Int
        get() = if (isLowRamDevice) 158 else 236

    val heroBannerWidthPx: Int
        get() = if (isLowRamDevice) 854 else 1280

    val heroBannerHeightPx: Int
        get() = if (isLowRamDevice) 480 else 720

    val playerMaxBufferMs: Int
        get() = if (isLowRamDevice) 15_000 else 28_000

    val playerMinBufferMs: Int
        get() = if (isLowRamDevice) 6_000 else 10_000

    val playerTargetBufferBytes: Int
        get() = if (isLowRamDevice) 16 * 1024 * 1024 else 32 * 1024 * 1024
}
