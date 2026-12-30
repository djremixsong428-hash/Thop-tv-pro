package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.local.DevicePerformanceProfile
import com.example.ui.theme.TvAmber
import com.example.ui.theme.TvFocusRing
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvScrimDeep
import com.example.ui.theme.TvTextPrimary

private val SpotlightLeftScrim = Brush.horizontalGradient(
    0.0f to TvScrimDeep.copy(alpha = 0.86f),
    0.26f to TvScrimDeep.copy(alpha = 0.44f),
    0.58f to Color.Transparent
)
private val SpotlightVerticalScrim = Brush.verticalGradient(
    0.0f to TvScrimDeep.copy(alpha = 0.45f),
    0.20f to Color.Transparent,
    0.66f to TvObsidian.copy(alpha = 0.28f),
    1.0f to TvScrimDeep.copy(alpha = 0.86f)
)
private val SpotlightTitleShadow = Shadow(
    color = Color.Black.copy(alpha = 0.78f),
    offset = Offset(0f, 3f),
    blurRadius = 12f
)
private val WatchLiveShape = RoundedCornerShape(10.dp)
private val WatchLiveGlassBg = Color.White.copy(alpha = 0.24f)
private val WatchLiveGlassFocusBg = Color.White.copy(alpha = 0.36f)
private val WatchLiveBorderIdle = Color.White.copy(alpha = 0.14f)
private val StarGlassBg = Color.White.copy(alpha = 0.16f)
private val StarGlassFocusBg = Color.White.copy(alpha = 0.30f)
private val SpotlightAnimSpec = tween<Float>(durationMillis = 75)

/**
 * Full-screen scenic mountain backdrop with lightweight left/vertical scrims so both the
 * minimalist spotlight hero and rounded dark channel cards stay crisp and high-contrast.
 */
@Composable
fun TvSpotlightBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TvObsidian)
    ) {
        Image(
            painter = painterResource(R.drawable.img_nextgen_hero_backdrop_1798451318424),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SpotlightLeftScrim)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SpotlightVerticalScrim)
        )
    }
}

/**
 * Minimalist left-aligned hero spotlight matching the reference screenshot:
 * crisp channel logo (or bold display title) + frosted "Watch Live" button + circular star favorite button.
 */
@Composable
fun TvSpotlightHero(
    title: String,
    logoUrl: String?,
    buttonLabel: String,
    isFavorite: Boolean,
    onWatchClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 320.dp,
    startPadding: Dp = 42.dp,
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null
) {
    val context = LocalContext.current
    var logoLoaded by remember(logoUrl) { mutableStateOf(false) }
    val logoWidthPx = if (DevicePerformanceProfile.isConstrainedDevice) 320 else 520
    val logoHeightPx = if (DevicePerformanceProfile.isConstrainedDevice) 160 else 240
    val logoRequest = remember(context, logoUrl, logoWidthPx, logoHeightPx) {
        logoUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(logoWidthPx, logoHeightPx)
                .precision(Precision.INEXACT)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .allowHardware(true)
                .allowRgb565(false)
                .crossfade(false)
                .build()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .testTag("tv_hero_banner")
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = startPadding, end = 32.dp, bottom = 36.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .height(92.dp)
                    .widthIn(min = 120.dp, max = 380.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                if (!logoLoaded) {
                    Text(
                        text = title,
                        style = TextStyle(
                            fontSize = 36.sp,
                            lineHeight = 40.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = TvTextPrimary,
                            letterSpacing = (-0.5).sp,
                            shadow = SpotlightTitleShadow
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (logoRequest != null) {
                    AsyncImage(
                        model = logoRequest,
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.BottomStart,
                        filterQuality = if (DevicePerformanceProfile.isLowRamDevice) FilterQuality.Medium else FilterQuality.High,
                        onSuccess = { if (!logoLoaded) logoLoaded = true },
                        onError = { if (logoLoaded) logoLoaded = false },
                        modifier = Modifier
                            .height(88.dp)
                            .widthIn(max = 260.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SpotlightWatchLiveButton(
                    label = buttonLabel,
                    onClick = onWatchClick,
                    modifier = Modifier
                        .then(
                            if (firstContentFocusRequester != null) {
                                Modifier.focusRequester(firstContentFocusRequester)
                            } else Modifier
                        )
                        .focusProperties {
                            if (topNavFocusRequester != null) up = topNavFocusRequester
                            if (downFocusRequester != null) down = downFocusRequester
                        }
                )
                SpotlightFavoriteCircle(
                    isFavorite = isFavorite,
                    onClick = onFavoriteClick,
                    modifier = Modifier.focusProperties {
                        if (topNavFocusRequester != null) up = topNavFocusRequester
                        if (downFocusRequester != null) down = downFocusRequester
                    }
                )
            }
        }
    }
}

@Composable
private fun SpotlightWatchLiveButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scaleState = if (DevicePerformanceProfile.isConstrainedDevice) {
        null
    } else {
        animateFloatAsState(
            targetValue = if (isFocused) 1.045f else 1f,
            animationSpec = SpotlightAnimSpec,
            label = "watchLiveScale"
        )
    }

    Row(
        modifier = modifier
            .height(48.dp)
            .graphicsLayer {
                val s = scaleState?.value ?: if (isFocused) 1.03f else 1f
                scaleX = s
                scaleY = s
            }
            .onFocusChanged { isFocused = it.isFocused }
            .clip(WatchLiveShape)
            .background(if (isFocused) WatchLiveGlassFocusBg else WatchLiveGlassBg)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) TvFocusRing else WatchLiveBorderIdle,
                shape = WatchLiveShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp)
            .testTag("hero_watch_now_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = TvTextPrimary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = TvTextPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun SpotlightFavoriteCircle(
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scaleState = if (DevicePerformanceProfile.isConstrainedDevice) {
        null
    } else {
        animateFloatAsState(
            targetValue = if (isFocused) 1.06f else 1f,
            animationSpec = SpotlightAnimSpec,
            label = "heroStarScale"
        )
    }

    Box(
        modifier = modifier
            .size(48.dp)
            .graphicsLayer {
                val s = scaleState?.value ?: if (isFocused) 1.03f else 1f
                scaleX = s
                scaleY = s
            }
            .onFocusChanged { isFocused = it.isFocused }
            .clip(CircleShape)
            .background(if (isFocused) StarGlassFocusBg else StarGlassBg)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) TvFocusRing else WatchLiveBorderIdle,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .testTag("hero_favorite_button"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
            contentDescription = stringResource(if (isFavorite) R.string.action_favorited else R.string.action_favorite),
            tint = if (isFavorite) TvAmber else TvTextPrimary,
            modifier = Modifier.size(22.dp)
        )
    }
}
