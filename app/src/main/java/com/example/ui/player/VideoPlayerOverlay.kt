package com.example.ui.player

import android.app.Activity
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.local.BuiltInChannels
import com.example.data.local.DevicePerformanceProfile
import com.example.data.model.ContentType
import com.example.data.model.PlayableMedia
import com.example.data.remote.XtreamUrlBuilder
import com.example.ui.components.TvActionButton
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvCrimson
import com.example.ui.theme.TvFocusRing
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.util.Locale

private val PlayerUserAgents = listOf(
    "IPTVSmartersPlayer",
    "VLC/3.0.20 LibVLC/3.0.20",
    "Dalvik/2.1.0 (Linux; U; Android 13; Android TV Build/TQ3A)"
)

private val PlayerControlsScrimBrush = Brush.verticalGradient(
    0.0f to Color.Black.copy(alpha = 0.78f),
    0.35f to Color.Transparent,
    0.65f to Color.Transparent,
    1.0f to Color.Black.copy(alpha = 0.88f)
)

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerOverlay(
    playable: PlayableMedia,
    okHttpClient: OkHttpClient,
    autoPlayNextEpisode: Boolean,
    hasPreviousChannel: Boolean,
    hasNextChannel: Boolean,
    hasNextEpisode: Boolean,
    onSwitchChannel: (Int) -> Unit,
    onPlayNextEpisode: () -> Unit,
    onSaveProgress: (PlayableMedia, Long, Long) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var controlsVisible by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var interactionTick by remember { mutableLongStateOf(0L) }
    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    val retryFocusRequester = remember { FocusRequester() }

    // Ordered stream URL candidates (primary -> direct_source -> extension & legacy Xtream fallbacks)
    val candidateUrls = remember(playable.streamUrl, playable.isLive, playable.directSource) {
        XtreamUrlBuilder.buildFallbackStreamUrls(
            primaryUrl = playable.streamUrl,
            isLive = playable.isLive,
            directSource = playable.directSource
        )
    }

    // Track URL fallback index & User-Agent rotation index for stubborn HTTP 403/404 panels
    var activeUrlIndex by remember(playable.streamUrl, playable.id) { mutableIntStateOf(0) }
    var activeUaIndex by remember(playable.streamUrl, playable.id) { mutableIntStateOf(0) }
    var retryCycle by remember(playable.streamUrl, playable.id) { mutableIntStateOf(0) }

    val activeUserAgent = PlayerUserAgents[activeUaIndex.coerceIn(0, PlayerUserAgents.lastIndex)]
    val dataSourceFactory = remember(okHttpClient, activeUserAgent) {
        OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent(activeUserAgent)
            .setDefaultRequestProperties(mapOf("Accept" to "*/*"))
    }
    val extractorsFactory = remember {
        DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
    }
    val currentPlayable by rememberUpdatedState(playable)
    val currentOnSaveProgress by rememberUpdatedState(onSaveProgress)

    val loadControl = remember {
        androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                DevicePerformanceProfile.playerMinBufferMs,
                DevicePerformanceProfile.playerMaxBufferMs,
                900,    // bufferForPlaybackMs — fast start!
                1_800   // bufferForPlaybackAfterRebufferMs
            )
            // Drop past segments immediately on low-RAM Fire TV Stick Lite to prevent OOM on long HLS sessions
            .setBackBuffer(if (DevicePerformanceProfile.isLowRamDevice) 0 else 5_000, false)
            .setTargetBufferBytes(DevicePerformanceProfile.playerTargetBufferBytes)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()
    }
    val trackSelector = remember(context) {
        DefaultTrackSelector(context).apply {
            if (DevicePerformanceProfile.isLowRamDevice) {
                setParameters(
                    buildUponParameters()
                        .setMaxVideoSize(1280, 720)
                        .setMaxVideoBitrate(3_500_000)
                        .setForceHighestSupportedBitrate(false)
                )
            }
        }
    }
    val mediaSourceFactory = remember(dataSourceFactory, extractorsFactory) {
        DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
    }
    val exoPlayer = remember(context) {
        val renderersFactory = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
            .setEnableDecoderFallback(true)
        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .setUsage(C.USAGE_MEDIA)
            .build()
        ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    // Pause video decoding when app moves to background to save RAM, battery, and prevent overheating
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                val active = currentPlayable
                if (!active.isLive) {
                    currentOnSaveProgress(active, exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
                }
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Keep screen on during playback & clean up player thoroughly on exit
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            val active = currentPlayable
            currentOnSaveProgress(active, exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.release()
        }
    }

    // Load or retry active candidate URL with explicit MediaSource + rotated User-Agent
    LaunchedEffect(playable.id, activeUrlIndex, activeUaIndex, retryCycle) {
        val url = candidateUrls.getOrNull(activeUrlIndex) ?: playable.streamUrl
        errorMessage = null
        isBuffering = true
        controlsVisible = true
        interactionTick++

        val mediaItemBuilder = MediaItem.Builder().setUri(url)
        inferMimeType(url)?.let { mediaItemBuilder.setMimeType(it) }
        val mediaSource = mediaSourceFactory.createMediaSource(mediaItemBuilder.build())

        // Reset position directly without redundant synchronous stop() flash during channel zapping
        exoPlayer.setMediaSource(mediaSource, true)
        if (!playable.isLive && playable.startPositionMs > 0L) {
            exoPlayer.seekTo(playable.startPositionMs)
        }
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
        runCatching { rootFocusRequester.requestFocus() }
    }

    // Player listener for buffering, play/pause, completion, automatic fallback retries, and HTTP error details
    DisposableEffect(exoPlayer, playable.id, autoPlayNextEpisode, candidateUrls, activeUrlIndex, activeUaIndex) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    errorMessage = null
                } else if (playbackState == Player.STATE_ENDED) {
                    onSaveProgress(playable, exoPlayer.duration.coerceAtLeast(0L), exoPlayer.duration.coerceAtLeast(0L))
                    if (autoPlayNextEpisode && playable.contentType == ContentType.EPISODE && hasNextEpisode) {
                        onPlayNextEpisode()
                    } else {
                        controlsVisible = true
                    }
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing && !playable.isLive) {
                    onSaveProgress(playable, exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val httpCode = findHttpStatusCode(error)
                val isAuthBlock = httpCode == 401 || httpCode == 403 || httpCode == 406

                // On HTTP 403/401/406, first rotate User-Agent (many Starshare/Xtream servers whitelist specific players)
                if (isAuthBlock && activeUaIndex < PlayerUserAgents.lastIndex) {
                    activeUaIndex += 1
                    isBuffering = true
                    errorMessage = null
                    return
                }

                // Automatically try fallback stream URLs (.m3u8/.ts/legacy or .mp4/.mkv/.m3u8/.ts/movie)
                val retriable = error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ||
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED

                if (retriable && activeUrlIndex < candidateUrls.lastIndex) {
                    activeUaIndex = 0
                    activeUrlIndex += 1
                    isBuffering = true
                    errorMessage = null
                    return
                }

                isBuffering = false
                controlsVisible = true
                errorMessage = buildFriendlyPlaybackError(playable, error, httpCode)
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    // Position ticker (stops completely when hidden & paused or on hidden live TV to save CPU)
    LaunchedEffect(exoPlayer, playable.id, controlsVisible, isPlaying) {
        if (!controlsVisible && (playable.isLive || !isPlaying)) return@LaunchedEffect
        var tickCount = 0
        while (true) {
            val currentPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val currentDur = exoPlayer.duration.coerceAtLeast(0L)
            if (controlsVisible) {
                positionMs = currentPos
                durationMs = currentDur
            }
            tickCount++
            if (!playable.isLive && isPlaying && tickCount % 8 == 0 && currentPos > 0L) {
                onSaveProgress(playable, currentPos, currentDur)
            }
            delay(if (controlsVisible) 1000L else 2000L)
        }
    }

    // Keep Fire TV Stick / Android TV remote focus on the active interactive layer
    LaunchedEffect(controlsVisible, errorMessage) {
        delay(60L)
        when {
            errorMessage != null -> runCatching { retryFocusRequester.requestFocus() }
            controlsVisible -> runCatching { playPauseFocusRequester.requestFocus() }
            else -> runCatching { rootFocusRequester.requestFocus() }
        }
    }

    // Auto-hide controls after inactivity while actively playing
    LaunchedEffect(controlsVisible, isPlaying, interactionTick, errorMessage) {
        if (controlsVisible && isPlaying && errorMessage == null) {
            delay(4200L)
            controlsVisible = false
        }
    }

    BackHandler {
        if (controlsVisible && errorMessage == null) {
            controlsVisible = false
        } else {
            onClose()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                interactionTick++
                val keyCode = keyEvent.nativeKeyEvent.keyCode

                // Dedicated Fire TV / TV remote media & channel keys work anytime when no error is open
                if (errorMessage == null) {
                    when (keyCode) {
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                            controlsVisible = true
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_MEDIA_PLAY -> {
                            exoPlayer.play()
                            controlsVisible = true
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                            exoPlayer.pause()
                            controlsVisible = true
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_MEDIA_REWIND -> {
                            controlsVisible = true
                            if (!playable.isLive) {
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            }
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                            controlsVisible = true
                            if (!playable.isLive) {
                                val target = (exoPlayer.currentPosition + 10_000L).let { pos ->
                                    if (durationMs > 0L) pos.coerceAtMost(durationMs) else pos
                                }
                                exoPlayer.seekTo(target)
                            }
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_CHANNEL_UP -> {
                            if (playable.isLive && hasNextChannel) {
                                controlsVisible = true
                                onSwitchChannel(1)
                                return@onPreviewKeyEvent true
                            }
                        }
                        KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                            if (playable.isLive && hasPreviousChannel) {
                                controlsVisible = true
                                onSwitchChannel(-1)
                                return@onPreviewKeyEvent true
                            }
                        }
                    }
                }

                // When controls or error overlay are visible, let D-pad navigate & click buttons naturally
                if (controlsVisible || errorMessage != null) return@onPreviewKeyEvent false

                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER -> {
                        controlsVisible = true
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        controlsVisible = true
                        if (playable.isLive && hasPreviousChannel) {
                            onSwitchChannel(-1)
                        } else if (!playable.isLive) {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                        }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        controlsVisible = true
                        if (playable.isLive && hasNextChannel) {
                            onSwitchChannel(1)
                        } else if (!playable.isLive) {
                            val target = (exoPlayer.currentPosition + 10_000L).let { pos ->
                                if (durationMs > 0L) pos.coerceAtMost(durationMs) else pos
                            }
                            exoPlayer.seekTo(target)
                        }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        controlsVisible = true
                        if (playable.isLive && hasNextChannel) onSwitchChannel(1)
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        controlsVisible = true
                        if (playable.isLive && hasPreviousChannel) onSwitchChannel(-1)
                        true
                    }
                    else -> false
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                controlsVisible = !controlsVisible
                interactionTick++
            }
            .testTag("video_player_root")
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Buffering indicator with active retry format hint
        if (isBuffering && errorMessage == null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.Center)
            ) {
                CircularProgressIndicator(
                    color = TvCrimson,
                    strokeWidth = 3.5.dp,
                    modifier = Modifier.size(52.dp)
                )
                if (activeUrlIndex > 0 || activeUaIndex > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Trying alternate stream source (${activeUrlIndex + 1}/${candidateUrls.size})…",
                        style = MaterialTheme.typography.labelLarge,
                        color = TvTextSecondary
                    )
                }
            }
        }

        // Error overlay with Retry
        if (errorMessage != null) {
            Surface(
                color = Color(0xE8121218),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, TvCardBorder),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp)
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.error_playback_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TvTextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = TvTextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvActionButton(
                            label = stringResource(R.string.action_retry),
                            icon = Icons.Filled.Refresh,
                            isPrimary = true,
                            onClick = {
                                errorMessage = null
                                isBuffering = true
                                activeUrlIndex = 0
                                activeUaIndex = 0
                                retryCycle += 1
                            },
                            modifier = Modifier.focusRequester(retryFocusRequester),
                            testTag = "player_retry_button"
                        )
                        TvActionButton(
                            label = stringResource(R.string.action_close),
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            onClick = onClose,
                            testTag = "player_error_close_button"
                        )
                    }
                }
            }
        }

        // Custom TV Controls Overlay
        AnimatedVisibility(
            visible = controlsVisible && errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PlayerControlsScrimBrush)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 28.dp, vertical = 18.dp)
            ) {
                // Top bar
                Row(
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopStart),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("player_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playable.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = playable.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (playable.isLive) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(TvCrimson)
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "● LIVE",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                // Bottom controls
                Column(
                    modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!playable.isLive && durationMs > 0L) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = formatDuration(positionMs),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                            Slider(
                                value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                                onValueChange = { newPos ->
                                    positionMs = newPos.toLong()
                                    exoPlayer.seekTo(positionMs)
                                    interactionTick++
                                },
                                valueRange = 0f..durationMs.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = TvCrimson,
                                    activeTrackColor = TvCrimson,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = formatDuration(durationMs),
                                style = MaterialTheme.typography.labelLarge,
                                color = TvTextSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (playable.isLive && hasPreviousChannel) {
                            PlayerControlCircle(
                                icon = Icons.Filled.SkipPrevious,
                                contentDescription = stringResource(R.string.cd_previous_channel),
                                onClick = {
                                    interactionTick++
                                    onSwitchChannel(-1)
                                },
                                testTag = "player_prev_channel"
                            )
                            Spacer(modifier = Modifier.width(18.dp))
                        } else if (!playable.isLive) {
                            PlayerControlCircle(
                                icon = Icons.Filled.Replay10,
                                contentDescription = stringResource(R.string.cd_rewind),
                                onClick = {
                                    interactionTick++
                                    exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                },
                                testTag = "player_rewind"
                            )
                            Spacer(modifier = Modifier.width(18.dp))
                        }

                        PlayerControlCircle(
                            icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            isPrimary = true,
                            onClick = {
                                interactionTick++
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            },
                            modifier = Modifier.focusRequester(playPauseFocusRequester),
                            testTag = "player_play_pause"
                        )

                        if (playable.isLive && hasNextChannel) {
                            Spacer(modifier = Modifier.width(18.dp))
                            PlayerControlCircle(
                                icon = Icons.Filled.SkipNext,
                                contentDescription = stringResource(R.string.cd_next_channel),
                                onClick = {
                                    interactionTick++
                                    onSwitchChannel(1)
                                },
                                testTag = "player_next_channel"
                            )
                        } else if (!playable.isLive) {
                            Spacer(modifier = Modifier.width(18.dp))
                            PlayerControlCircle(
                                icon = Icons.Filled.Forward10,
                                contentDescription = stringResource(R.string.cd_forward),
                                onClick = {
                                    interactionTick++
                                    val target = (exoPlayer.currentPosition + 10_000L).let {
                                        if (durationMs > 0L) it.coerceAtMost(durationMs) else it
                                    }
                                    exoPlayer.seekTo(target)
                                },
                                testTag = "player_forward"
                            )
                        }

                        if (hasNextEpisode && playable.contentType == ContentType.EPISODE) {
                            Spacer(modifier = Modifier.width(24.dp))
                            TvActionButton(
                                label = stringResource(R.string.action_next_episode),
                                icon = Icons.Filled.SkipNext,
                                onClick = onPlayNextEpisode,
                                testTag = "player_next_episode"
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun inferMimeType(url: String): String? {
    val path = url.substringBefore('?').lowercase(Locale.US)
    return when {
        path.endsWith(".m3u8") -> MimeTypes.APPLICATION_M3U8
        path.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
        path.endsWith(".ts") -> MimeTypes.VIDEO_MP2T
        path.endsWith(".mp4") -> MimeTypes.VIDEO_MP4
        path.endsWith(".mkv") -> MimeTypes.VIDEO_MATROSKA
        else -> null
    }
}

private fun findHttpStatusCode(error: Throwable): Int? {
    var cursor: Throwable? = error
    var depth = 0
    while (cursor != null && depth < 6) {
        if (cursor is HttpDataSource.InvalidResponseCodeException) {
            return cursor.responseCode
        }
        cursor = cursor.cause
        depth++
    }
    return null
}

private fun buildFriendlyPlaybackError(
    playable: PlayableMedia,
    error: PlaybackException,
    httpCode: Int?
): String {
    val statusDetail = if (httpCode != null) "HTTP $httpCode" else error.errorCodeName
    return when {
        (httpCode == 401 || httpCode == 403 || httpCode == 458) && BuiltInChannels.isBuiltIn(playable.id) ->
            "This built-in 24×7 stream link was rejected by the server ($statusDetail — expired or IP-locked token). Provide a fresh M3U8 link or play TMKOC from your connected Xtream provider."
        httpCode == 401 || httpCode == 403 || httpCode == 458 ->
            "Provider blocked this stream ($statusDetail). Make sure your account is active and not already playing on another device."
        httpCode == 404 ->
            if (playable.contentType == ContentType.EPISODE) {
                "Episode stream not found ($statusDetail) across all formats. This episode may be offline on your provider."
            } else {
                "Stream not found ($statusDetail) across all formats. Try another channel or refresh your catalog."
            }
        httpCode == 456 ->
            "Provider connection limit reached ($statusDetail). Close playback on other devices and retry."
        playable.isLive ->
            "Unable to play live stream ($statusDetail). Try another channel or switch Live format in Settings."
        else ->
            "Unable to play stream ($statusDetail). Check your connection or try another episode."
    }
}

@Composable
private fun PlayerControlCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    isPrimary: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    var isFocused by remember { mutableStateOf(false) }
    val scaleState = if (DevicePerformanceProfile.isConstrainedDevice) {
        null
    } else {
        animateFloatAsState(
            targetValue = if (isFocused) 1.12f else 1f,
            animationSpec = tween(durationMillis = 100),
            label = "playerControlScale"
        )
    }
    val size = if (isPrimary) 62.dp else 50.dp
    Box(
        modifier = modifier
            .graphicsLayer {
                val s = scaleState?.value ?: if (isFocused) 1.06f else 1f
                scaleX = s
                scaleY = s
            }
            .size(size)
            .clip(CircleShape)
            .background(if (isPrimary) TvCrimson else Color.White.copy(alpha = if (isFocused) 0.30f else 0.16f))
            .border(
                width = if (isFocused) 3.dp else 1.5.dp,
                color = if (isFocused) TvFocusRing else Color.White.copy(alpha = 0.4f),
                shape = CircleShape
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(if (isPrimary) 32.dp else 26.dp)
        )
    }
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
