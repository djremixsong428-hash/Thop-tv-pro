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

    @Volatile
    var isConstrainedDevice: Boolean = false
        private set

    @Volatile
    var cpuCores: Int = 4
        private set

    fun init(context: Context) {
        val am = context.getSystemService(ActivityManager::class.java)
        val memInfo = ActivityManager.MemoryInfo()
        val totalMem = runCatching {
            am?.getMemoryInfo(memInfo)
            memInfo.totalMem
        }.getOrDefault(0L)
        cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        // Fire TV Stick Lite reports ~1 GB; treat <= 2.2 GB devices as strictly low-RAM
        val lowTotalMem = totalMem in 1L..2_300_000_000L
        isLowRamDevice = (am?.isLowRamDevice == true) || lowTotalMem
        // Budget/mid-range Android phones (<= 4.2 GB RAM or <= 4 cores) also benefit from lighter bitmaps & zero focus animation overhead
        isConstrainedDevice = isLowRamDevice || (totalMem in 1L..4_300_000_000L) || cpuCores <= 4
    }

    val maxConcurrentCategoryFetches: Int
        get() = when {
            isLowRamDevice -> 2
            isConstrainedDevice -> 3
            else -> 4
        }

    val maxConcurrentImageRequests: Int
        get() = when {
            isLowRamDevice -> 4
            isConstrainedDevice -> 6
            else -> 12
        }

    val maxConcurrentImagePerHost: Int
        get() = when {
            isLowRamDevice -> 3
            isConstrainedDevice -> 4
            else -> 6
        }

    val bitmapDecodeParallelism: Int
        get() = when {
            isLowRamDevice -> 1
            isConstrainedDevice -> 2
            else -> 3
        }

    val catalogCacheMaxBytes: Long
        get() = if (isLowRamDevice) 4L * 1024L * 1024L else 8L * 1024L * 1024L

    val imageMemoryCachePercent: Double
        get() = when {
            isLowRamDevice -> 0.12
            isConstrainedDevice -> 0.15
            else -> 0.20
        }

    val imageDiskCacheBytes: Long
        get() = if (isLowRamDevice) 24L * 1024L * 1024L else 64L * 1024L * 1024L

    val homeRowItemLimit: Int
        get() = when {
            isLowRamDevice -> 14
            isConstrainedDevice -> 16
            else -> 24
        }

    val landscapePosterWidthPx: Int
        get() = when {
            isLowRamDevice -> 288
            isConstrainedDevice -> 320
            else -> 400
        }

    val landscapePosterHeightPx: Int
        get() = when {
            isLowRamDevice -> 162
            isConstrainedDevice -> 180
            else -> 225
        }

    val portraitPosterWidthPx: Int
        get() = when {
            isLowRamDevice -> 216
            isConstrainedDevice -> 240
            else -> 300
        }

    val portraitPosterHeightPx: Int
        get() = when {
            isLowRamDevice -> 324
            isConstrainedDevice -> 360
            else -> 450
        }

    val channelLogoWidthPx: Int
        get() = if (isConstrainedDevice) 280 else 420

    val channelLogoHeightPx: Int
        get() = if (isConstrainedDevice) 158 else 236

    val heroBannerWidthPx: Int
        get() = when {
            isLowRamDevice -> 854
            isConstrainedDevice -> 960
            else -> 1280
        }

    val heroBannerHeightPx: Int
        get() = when {
            isLowRamDevice -> 480
            isConstrainedDevice -> 540
            else -> 720
        }

    val playerMaxBufferMs: Int
        get() = if (isLowRamDevice) 15_000 else 28_000

    val playerMinBufferMs: Int
        get() = if (isLowRamDevice) 6_000 else 10_000

    val playerTargetBufferBytes: Int
        get() = if (isLowRamDevice) 16 * 1024 * 1024 else 32 * 1024 * 1024
}
