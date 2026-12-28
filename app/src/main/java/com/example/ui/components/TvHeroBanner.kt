package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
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
import com.example.data.model.HeroBannerItem
import com.example.ui.theme.TvAccentBlue
import com.example.ui.theme.TvAccentBlueBright
import com.example.ui.theme.TvAccentCyan
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import kotlinx.coroutines.delay

// Tight left feather so vibrant blue/golden sunset peaks shine clearly in high contrast
private val HeroLeftScrimBrush = Brush.horizontalGradient(
    0.0f to TvObsidian.copy(alpha = 0.78f),
    0.24f to TvObsidian.copy(alpha = 0.44f),
    0.48f to Color.Transparent
)

private val HeroBottomScrimBrush = Brush.verticalGradient(
    0.0f to TvObsidian.copy(alpha = 0.36f),
    0.18f to Color.Transparent,
    0.70f to TvObsidian.copy(alpha = 0.16f),
    0.92f to TvObsidian.copy(alpha = 0.86f),
    1.0f to TvObsidian
)

private val HeroBadgeBrush = Brush.horizontalGradient(
    listOf(Color(0xD90284C7), Color(0xD92563EB))
)
private val HeroBadgeShape = RoundedCornerShape(50)
private val HeroTitleShadow = Shadow(
    color = Color.Black.copy(alpha = 0.78f),
    offset = Offset(0f, 3f),
    blurRadius = 12f
)
private val HeroMetaShadow = Shadow(
    color = Color.Black.copy(alpha = 0.72f),
    offset = Offset(0f, 2f),
    blurRadius = 8f
)

/**
 * Full-bleed NextGen 16:9 Android TV hero banner with true-color high-sharpness rendering,
 * crisp drop-shadow typography, glowing cyan badge, Watch Now + More Info glass pills,
 * and lightweight carousel indicator dots.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TvHeroBanner(
    items: List<HeroBannerItem>,
    onPlay: (HeroBannerItem) -> Unit,
    onMoreInfo: (HeroBannerItem) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 320.dp,
    isScreenActive: Boolean = true,
    primaryButtonLabel: String? = null,
    secondaryButtonLabel: String? = null,
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null
) {
    if (items.isEmpty()) return

    var activeIndex by remember(items.size) { mutableIntStateOf(0) }
    val safeIndex = activeIndex.coerceIn(0, items.lastIndex)
    val active = items[safeIndex]

    // Auto-advance only on capable devices while screen is visible
    LaunchedEffect(items.size, isScreenActive) {
        if (items.size > 1 && isScreenActive && !DevicePerformanceProfile.isConstrainedDevice) {
            while (true) {
                delay(7_500L)
                activeIndex = (activeIndex + 1) % items.size
            }
        }
    }

    val context = LocalContext.current
    val fallbackRes = R.drawable.img_nextgen_hero_backdrop_1798451318424
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(fallbackRes)
    } else {
        null
    }
    val heroTargetW = when {
        DevicePerformanceProfile.isLowRamDevice -> 960
        DevicePerformanceProfile.isConstrainedDevice -> 1280
        else -> 1920
    }
    val heroTargetH = when {
        DevicePerformanceProfile.isLowRamDevice -> 540
        DevicePerformanceProfile.isConstrainedDevice -> 720
        else -> 1080
    }
    val heroRequest = remember(context, active.imageUrl, fallbackRes, heroTargetW, heroTargetH) {
        val modelData: Any = active.imageUrl?.takeIf { it.isNotBlank() } ?: fallbackRes
        ImageRequest.Builder(context)
            .data(modelData)
            .size(heroTargetW, heroTargetH)
            .precision(Precision.INEXACT)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .allowHardware(true)
            .allowRgb565(DevicePerformanceProfile.isLowRamDevice)
            .crossfade(false)
            .build()
    }

    val compactHero = height < 280.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(TvObsidian)
            .testTag("tv_hero_banner")
    ) {
        // Full-bleed atmospheric royal-blue & golden-sunset backdrop decoded razor-sharp
        AsyncImage(
            model = heroRequest,
            contentDescription = active.title,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            filterQuality = if (DevicePerformanceProfile.isLowRamDevice) FilterQuality.Medium else FilterQuality.High,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle left & bottom obsidian gradients preserving full HDR-like contrast
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(HeroLeftScrimBrush)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(HeroBottomScrimBrush)
        )

        // Foreground content block aligned bottom-left over the hero
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 560.dp)
                .statusBarsPadding()
                .padding(
                    start = 24.dp,
                    end = 20.dp,
                    top = if (compactHero) 48.dp else 58.dp,
                    bottom = if (compactHero) 18.dp else 28.dp
                ),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.Start
        ) {
            // Glowing cyan/blue trending pill
            Row(
                modifier = Modifier
                    .clip(HeroBadgeShape)
                    .background(HeroBadgeBrush)
                    .border(1.dp, Color.White.copy(alpha = 0.42f), HeroBadgeShape)
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.LocalFireDepartment,
                    contentDescription = null,
                    tint = Color(0xFFFDE047),
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = active.ratingBadge?.takeIf { it.isNotBlank() && it != "LIVE" }
                        ?: stringResource(R.string.hero_trending_now),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = TvTextPrimary,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(if (compactHero) 5.dp else 8.dp))

            Text(
                text = active.title,
                style = TextStyle(
                    fontSize = if (compactHero) 27.sp else 36.sp,
                    lineHeight = if (compactHero) 31.sp else 40.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TvTextPrimary,
                    letterSpacing = (-0.5).sp,
                    shadow = HeroTitleShadow
                ),
                maxLines = if (compactHero) 1 else 2,
                overflow = TextOverflow.Ellipsis
            )

            if (active.metadataLine.isNotBlank()) {
                Spacer(modifier = Modifier.height(if (compactHero) 2.dp else 4.dp))
                Text(
                    text = active.metadataLine,
                    style = (if (compactHero) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge)
                        .copy(
                            color = Color.White.copy(alpha = 0.92f),
                            fontWeight = FontWeight.SemiBold,
                            shadow = HeroMetaShadow
                        ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (active.subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(if (compactHero) 2.dp else 4.dp))
                Text(
                    text = active.subtitle,
                    style = (if (compactHero) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium)
                        .copy(
                            color = TvTextSecondary.copy(alpha = 0.96f),
                            shadow = HeroMetaShadow
                        ),
                    maxLines = if (compactHero) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 440.dp)
                )
            }

            Spacer(modifier = Modifier.height(if (compactHero) 8.dp else 12.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TvActionButton(
                    label = primaryButtonLabel ?: stringResource(R.string.action_watch_now),
                    icon = Icons.Filled.PlayArrow,
                    isPrimary = true,
                    onClick = { onPlay(active) },
                    modifier = Modifier
                        .then(
                            if (firstContentFocusRequester != null) {
                                Modifier.focusRequester(firstContentFocusRequester)
                            } else Modifier
                        )
                        .focusProperties {
                            if (topNavFocusRequester != null) up = topNavFocusRequester
                            if (downFocusRequester != null) down = downFocusRequester
                        },
                    testTag = "hero_watch_now_button"
                )
                TvActionButton(
                    label = secondaryButtonLabel ?: stringResource(R.string.action_more_info),
                    icon = Icons.Outlined.Info,
                    isPrimary = false,
                    onClick = { onMoreInfo(active) },
                    modifier = Modifier.focusProperties {
                        if (topNavFocusRequester != null) up = topNavFocusRequester
                        if (downFocusRequester != null) down = downFocusRequester
                    },
                    testTag = "hero_more_info_button"
                )
            }
        }

        // Bottom-center luminous carousel dot indicators
        if (items.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                items.forEachIndexed { idx, _ ->
                    val isCurrent = idx == safeIndex
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { activeIndex = idx }
                            .testTag("hero_dot_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(if (isCurrent) 22.dp else 6.dp)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isCurrent) TvAccentCyan else Color.White.copy(alpha = 0.52f)
                                )
                        )
                    }
                }
            }
        }
    }
}
