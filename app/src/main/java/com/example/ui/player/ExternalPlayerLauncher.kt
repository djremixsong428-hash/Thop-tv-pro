package com.example.ui.player

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.data.model.PlayableMedia
import com.example.data.remote.M3uPlaylistParser
import java.util.Locale

enum class ExternalPlayerApp(
    val id: String,
    val displayName: String,
    val packageName: String?,
    val subtitle: String
) {
    INTERNAL(
        id = "internal",
        displayName = "Built-in Player (ExoPlayer)",
        packageName = null,
        subtitle = "Fast in-app playback with channel switcher"
    ),
    TIVIMATE(
        id = "tivimate",
        displayName = "TiviMate",
        packageName = "ar.tvplayer.tv",
        subtitle = "Android TV IPTV player"
    ),
    OTT_NAVIGATOR(
        id = "ott_navigator",
        displayName = "OTT Navigator",
        packageName = "studio.scillarium.ottnavigator",
        subtitle = "Android TV IPTV player"
    ),
    SPARKLE_TV(
        id = "sparkle_tv",
        displayName = "Sparkle TV",
        packageName = "se.hedekonsult.sparkle",
        subtitle = "Android TV IPTV player"
    ),
    CHOOSER(
        id = "chooser",
        displayName = "Other Installed Player",
        packageName = null,
        subtitle = "Choose VLC, MX Player, Kodi, etc."
    );

    companion object {
        fun fromId(id: String?): ExternalPlayerApp =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: INTERNAL
    }
}

sealed interface ExternalLaunchResult {
    data class Launched(val playerName: String) : ExternalLaunchResult
    data class NotInstalled(val playerName: String) : ExternalLaunchResult
    data class Failed(val message: String) : ExternalLaunchResult
}

/**
 * Safely launches live/VOD streams in external Android TV IPTV players
 * (TiviMate, OTT Navigator, Sparkle TV, or any installed video player)
 * via standard ACTION_VIEW intents without embedding or copying third-party code.
 */
object ExternalPlayerLauncher {

    fun isInstalled(context: Context, player: ExternalPlayerApp): Boolean {
        val pkg = player.packageName ?: return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(pkg, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun launchStream(
        context: Context,
        playable: PlayableMedia,
        target: ExternalPlayerApp
    ): ExternalLaunchResult {
        val cleanUrl = playable.streamUrl.trim()
        val parsedUri = runCatching { Uri.parse(cleanUrl) }.getOrNull()
        val scheme = parsedUri?.scheme?.lowercase(Locale.US)
        if (parsedUri == null || (scheme != "http" && scheme != "https")) {
            return ExternalLaunchResult.Failed("Invalid stream URL.")
        }

        if (target.packageName != null && !isInstalled(context, target)) {
            return ExternalLaunchResult.NotInstalled(target.displayName)
        }

        val mimeType = inferIntentMimeType(cleanUrl, playable.isLive)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(parsedUri, mimeType)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra("title", playable.title)
            putExtra("name", playable.title)

            val headers = buildHeaderPairs(playable)
            if (headers.isNotEmpty()) {
                putExtra("headers", headers)
            }
            playable.httpUserAgent?.takeIf { it.isNotBlank() }?.let { ua ->
                putExtra("user-agent", ua)
            }
            if (target.packageName != null) {
                setPackage(target.packageName)
            }
        }

        return runCatching {
            val intentToStart = if (target == ExternalPlayerApp.CHOOSER) {
                Intent.createChooser(viewIntent, "Play with…").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                viewIntent
            }
            context.startActivity(intentToStart)
            ExternalLaunchResult.Launched(
                if (target == ExternalPlayerApp.CHOOSER) "external player" else target.displayName
            )
        }.getOrElse {
            // Some IPTV players reject strict MIME types — retry with generic URI only
            val fallbackIntent = Intent(Intent.ACTION_VIEW, parsedUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra("title", playable.title)
                if (target.packageName != null) setPackage(target.packageName)
            }
            runCatching {
                val intentToStart = if (target == ExternalPlayerApp.CHOOSER) {
                    Intent.createChooser(fallbackIntent, "Play with…").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                } else {
                    fallbackIntent
                }
                context.startActivity(intentToStart)
                ExternalLaunchResult.Launched(
                    if (target == ExternalPlayerApp.CHOOSER) "external player" else target.displayName
                )
            }.getOrElse { err ->
                ExternalLaunchResult.Failed(
                    if (target == ExternalPlayerApp.CHOOSER) {
                        "No external video player found on this device."
                    } else {
                        "Unable to open ${target.displayName}: ${err.message ?: "unsupported link"}"
                    }
                )
            }
        }
    }

    fun copyUrlToClipboard(context: Context, label: String, url: String): Boolean {
        val valid = M3uPlaylistParser.normalizePlaylistUrl(url) ?: return false
        return runCatching {
            val cm = context.getSystemService(ClipboardManager::class.java) ?: return false
            cm.setPrimaryClip(ClipData.newPlainText(label, valid))
            true
        }.getOrDefault(false)
    }

    private fun inferIntentMimeType(url: String, isLive: Boolean): String {
        val path = url.substringBefore('?').lowercase(Locale.US)
        return when {
            path.endsWith(".m3u8") -> "application/x-mpegURL"
            path.endsWith(".mpd") -> "application/dash+xml"
            path.endsWith(".ts") -> "video/mp2t"
            path.endsWith(".mkv") -> "video/x-matroska"
            path.endsWith(".mp4") -> "video/mp4"
            isLive -> "application/x-mpegURL"
            else -> "video/*"
        }
    }

    private fun buildHeaderPairs(playable: PlayableMedia): Array<String> {
        val list = ArrayList<String>(4)
        playable.httpUserAgent?.takeIf { it.isNotBlank() }?.let {
            list.add("User-Agent")
            list.add(it)
        }
        playable.httpReferer?.takeIf { it.isNotBlank() }?.let {
            list.add("Referer")
            list.add(it)
        }
        return list.toTypedArray()
    }
}
