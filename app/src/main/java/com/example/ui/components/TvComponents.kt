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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.local.DevicePerformanceProfile
import com.example.data.model.ContentType
import com.example.ui.theme.TvAccentBlue
import com.example.ui.theme.TvAccentBlueBright
import com.example.ui.theme.TvAccentCyan
import com.example.ui.theme.TvBadgeRed
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvCardBorderHighlight
import com.example.ui.theme.TvCrimson
import com.example.ui.theme.TvCrimsonDark
import com.example.ui.theme.TvFocusRing
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvSurfaceElevated
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

// Hoisted brushes & shapes — zero per-frame allocations while scrolling grids/rows
private val PosterBottomScrimBrush = Brush.verticalGradient(
    0.0f to Color.Transparent,
    0.45f to Color.Black.copy(alpha = 0.45f),
    1.0f to Color.Black.copy(alpha = 0.92f)
)
private val SharedBackdropScrimBrush = Brush.verticalGradient(
    0.0f to TvObsidian.copy(alpha = 0.34f),
    0.5f to TvObsidian.copy(alpha = 0.56f),
    0.85f to TvObsidian.copy(alpha = 0.94f),
    1.0f to TvObsidian
)
private val CardShape14 = RoundedCornerShape(14.dp)
private val CardShape12 = RoundedCornerShape(12.dp)
private val CardShape10 = RoundedCornerShape(10.dp)
private val CardShape8 = RoundedCornerShape(8.dp)
private val BadgeShape6 = RoundedCornerShape(6.dp)
private val PillShape = RoundedCornerShape(50)
private val FastFocusAnimSpec = tween<Float>(durationMillis = 70)

private val BadgeBorderColor = Color.White.copy(alpha = 0.28f)
private val BadgeDarkBg = Color(0xCC0A0A0F)
private val FavBadgeBg = Color(0xB808080C)
private val BtnDarkBg = Color(0x9E0D1729)
private val BtnPrimaryBrush = Brush.verticalGradient(
    listOf(Color(0xFF4F9CFF), TvAccentBlue, Color(0xFF1D4ED8))
)
private val BtnPrimaryFocusBrush = Brush.verticalGradient(
    listOf(Color(0xFF70B2FF), TvAccentBlueBright, TvAccentBlue)
)
private val CardGlassBorderBrush = Brush.verticalGradient(
    listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.20f))
)
private val CardFocusBorderBrush = Brush.verticalGradient(
    listOf(Color.White.copy(alpha = 0.90f), TvFocusRing, TvAccentBlueBright)
)
private val BtnFocusedText = Color(0xFF060609)

@Composable
fun TvFocusableCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    focusScale: Float = 1.045f,
    backgroundColor: Color = TvSurfaceElevated,
    content: @Composable (isFocused: Boolean) -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scaleState = if (DevicePerformanceProfile.isConstrainedDevice) {
        null
    } else {
        animateFloatAsState(
            targetValue = if (isFocused) focusScale else 1f,
            animationSpec = FastFocusAnimSpec,
            label = "tvCardScale"
        )
    }
    val shape = when (cornerRadius) {
        14.dp -> CardShape14
        12.dp -> CardShape12
        10.dp -> CardShape10
        8.dp -> CardShape8
        else -> remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    }

    // Lightweight Box instead of M3 Surface — drops tonal/shadow overhead and defers scale reads to draw phase
    Box(
        modifier = modifier
            .graphicsLayer {
                val s = scaleState?.value ?: if (isFocused) 1.03f else 1f
                scaleX = s
                scaleY = s
            }
            .onFocusChanged { isFocused = it.isFocused }
            .clip(shape)
            .background(backgroundColor)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                brush = if (isFocused) CardFocusBorderBrush else CardGlassBorderBrush,
                shape = shape
            )
            .clickable(onClick = onClick)
    ) {
        content(isFocused)
    }
}

@Composable
fun MediaPosterCard(
    title: String,
    subtitle: String?,
    imageUrl: String?,
    badgeText: String? = null,
    bottomCenterBadge: String? = null,
    isLive: Boolean = false,
    progressFraction: Float? = null,
    aspectRatio: Float = 16f / 9f,
    cardWidth: Dp? = 200.dp,
    fallbackIcon: ImageVector = Icons.Filled.Movie,
    isFavorite: Boolean = false,
    onFavoriteClick: (() -> Unit)? = null,
    showSubtitleBelow: Boolean = true,
    showTitleOverlay: Boolean = true,
    showFavoriteOnlyWhenFocused: Boolean = false,
    cornerRadius: Dp = 10.dp,
    testTag: String = "media_poster_card",
    onClick: () -> Unit
) {
    Column(modifier = if (cardWidth != null) Modifier.width(cardWidth) else Modifier.fillMaxWidth()) {
        TvFocusableCard(
            onClick = onClick,
            cornerRadius = cornerRadius,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .testTag(testTag)
        ) { isFocused ->
            Box(modifier = Modifier.fillMaxSize()) {
                PosterArtwork(
                    imageUrl = imageUrl,
                    title = title,
                    fallbackIcon = fallbackIcon,
                    // Device-tier exact 2:3 or 16:9 thumbnail dimensions to keep Fire TV Stick Lite RAM ultra-low
                    decodeWidthPx = if (aspectRatio < 1f) DevicePerformanceProfile.portraitPosterWidthPx else DevicePerformanceProfile.landscapePosterWidthPx,
                    decodeHeightPx = if (aspectRatio < 1f) DevicePerformanceProfile.portraitPosterHeightPx else DevicePerformanceProfile.landscapePosterHeightPx,
                    modifier = Modifier.fillMaxSize()
                )

                // Soft bottom scrim when showing title or centered red pill
                if (showTitleOverlay || !bottomCenterBadge.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (showTitleOverlay) 56.dp else 38.dp)
                            .align(Alignment.BottomCenter)
                            .background(PosterBottomScrimBrush)
                    )
                }

                if (!badgeText.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .clip(BadgeShape6)
                            .background(if (isLive) TvBadgeRed else BadgeDarkBg)
                            .border(0.75.dp, BadgeBorderColor, BadgeShape6)
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isLive) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelMedium,
                            color = TvTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (onFavoriteClick != null && (!showFavoriteOnlyWhenFocused || isFocused || isFavorite)) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(48.dp)
                            .clickable(onClick = onFavoriteClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(FavBadgeBg)
                                .border(0.75.dp, BadgeBorderColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = if (isFavorite) "Remove favorite" else "Save favorite",
                                tint = if (isFavorite) TvCrimson else TvTextPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                if (showTitleOverlay && bottomCenterBadge.isNullOrBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = TvTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(
                                start = 10.dp,
                                end = 10.dp,
                                bottom = if (progressFraction != null) 12.dp else 8.dp
                            )
                    )
                }

                if (!bottomCenterBadge.isNullOrBlank()) {
                    if (showTitleOverlay) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TvTextPrimary.copy(alpha = 0.94f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 10.dp, end = 10.dp, bottom = 26.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = if (progressFraction != null) 7.dp else 0.dp)
                            .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                            .background(TvBadgeRed)
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = bottomCenterBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }

                if (isFocused) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .align(Alignment.TopCenter)
                            .background(TvAccentCyan.copy(alpha = 0.85f))
                    )
                }

                if (progressFraction != null && progressFraction > 0f) {
                    LinearProgressIndicator(
                        progress = { progressFraction.coerceIn(0f, 1f) },
                        color = TvAccentBlueBright,
                        trackColor = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .align(Alignment.BottomCenter)
                    )
                }
            }
        }
        if (showSubtitleBelow && !subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = TvTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}

@Composable
fun PosterArtwork(
    imageUrl: String?,
    title: String,
    fallbackIcon: ImageVector,
    modifier: Modifier = Modifier,
    decodeWidthPx: Int = 400,
    decodeHeightPx: Int = 225
) {
    val context = LocalContext.current
    var isLoaded by remember(imageUrl) { mutableStateOf(false) }
    val request = remember(context, imageUrl, decodeWidthPx, decodeHeightPx) {
        imageUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(decodeWidthPx, decodeHeightPx)
                .precision(Precision.INEXACT)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .allowHardware(true)
                .allowRgb565(DevicePerformanceProfile.isLowRamDevice)
                .crossfade(false)
                .build()
        }
    }
    Box(
        modifier = if (isLoaded) modifier else modifier.background(TvSurface),
        contentAlignment = Alignment.Center
    ) {
        if (!isLoaded) {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.size(38.dp)
            )
        }
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                filterQuality = if (DevicePerformanceProfile.isLowRamDevice) FilterQuality.Medium else FilterQuality.High,
                onSuccess = { if (!isLoaded) isLoaded = true },
                onError = { if (isLoaded) isLoaded = false },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun ChannelLogoTile(
    imageUrl: String?,
    channelName: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isLoaded by remember(imageUrl) { mutableStateOf(false) }
    val logoSizePx = if (DevicePerformanceProfile.isConstrainedDevice) 96 else 144
    val request = remember(context, imageUrl, logoSizePx) {
        imageUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(logoSizePx, logoSizePx)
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
            .clip(CardShape10)
            .background(Color(0xFF161620))
            .border(1.dp, TvCardBorderHighlight, CardShape10),
        contentAlignment = Alignment.Center
    ) {
        if (!isLoaded) {
            Icon(
                imageVector = Icons.Filled.LiveTv,
                contentDescription = null,
                tint = TvCrimson.copy(alpha = 0.65f),
                modifier = Modifier.size(24.dp)
            )
        }
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = channelName,
                contentScale = ContentScale.Fit,
                filterQuality = if (DevicePerformanceProfile.isLowRamDevice) FilterQuality.Medium else FilterQuality.High,
                onSuccess = { if (!isLoaded) isLoaded = true },
                onError = { if (isLoaded) isLoaded = false },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
            )
        }
    }
}

@Composable
fun TvActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = Icons.Filled.PlayArrow,
    isPrimary: Boolean = false,
    testTag: String = "tv_action_button"
) {
    var isFocused by remember { mutableStateOf(false) }
    val scaleState = if (DevicePerformanceProfile.isConstrainedDevice) {
        null
    } else {
        animateFloatAsState(
            targetValue = if (isFocused) 1.055f else 1f,
            animationSpec = FastFocusAnimSpec,
            label = "tvBtnScale"
        )
    }
    val bgColor = when {
        isPrimary && isFocused -> TvAccentBlueBright
        isPrimary -> TvAccentBlue
        isFocused -> Color.White.copy(alpha = 0.22f)
        else -> BtnDarkBg
    }
    val contentColor = TvTextPrimary
    val borderColor = when {
        isFocused -> Color.White.copy(alpha = 0.90f)
        isPrimary -> Color.White.copy(alpha = 0.48f)
        else -> Color.White.copy(alpha = 0.34f)
    }

    Box(
        modifier = modifier
            .height(48.dp)
            .graphicsLayer {
                val s = scaleState?.value ?: if (isFocused) 1.03f else 1f
                scaleX = s
                scaleY = s
            }
            .onFocusChanged { isFocused = it.isFocused }
            .clip(PillShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        val pillBgModifier = when {
            isPrimary && isFocused -> Modifier.background(BtnPrimaryFocusBrush)
            isPrimary -> Modifier.background(BtnPrimaryBrush)
            isFocused -> Modifier.background(Color.White.copy(alpha = 0.24f))
            else -> Modifier.background(BtnDarkBg)
        }
        Row(
            modifier = Modifier
                .height(38.dp)
                .clip(PillShape)
                .then(pillBgModifier)
                .border(if (isFocused) 2.dp else 1.dp, borderColor, PillShape)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun TvCategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "category_chip"
) {
    var isFocused by remember { mutableStateOf(false) }
    val bg = when {
        selected -> TvAccentBlue
        isFocused -> TvSurfaceElevated
        else -> TvSurface
    }
    val fg = TvTextPrimary
    val borderColor = when {
        isFocused -> TvFocusRing
        selected -> TvAccentCyan.copy(alpha = 0.55f)
        else -> TvCardBorder
    }

    Box(
        modifier = modifier
            .height(48.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .clip(PillShape)
            .background(bg)
            .border(if (isFocused) 2.dp else 1.dp, borderColor, PillShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    trailingText: String? = null,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    showAccentBar: Boolean = false,
    onSeeAllClick: (() -> Unit)? = null,
    seeAllTestTag: String? = null
) {
    var seeAllFocused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = TvTextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            } else if (showAccentBar) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(TvAccentBlueBright)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TvTextPrimary
            )
        }
        if (onSeeAllClick != null) {
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .onFocusChanged { seeAllFocused = it.isFocused }
                    .clip(PillShape)
                    .clickable(onClick = onSeeAllClick)
                    .then(if (seeAllTestTag != null) Modifier.testTag(seeAllTestTag) else Modifier),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(PillShape)
                        .background(if (seeAllFocused) TvSurfaceElevated else Color.Transparent)
                        .border(
                            width = if (seeAllFocused) 1.5.dp else 0.dp,
                            color = if (seeAllFocused) TvFocusRing else Color.Transparent,
                            shape = PillShape
                        )
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = trailingText ?: "See All →",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (seeAllFocused) TvAccentCyan else TvTextSecondary,
                        maxLines = 1
                    )
                }
            }
        } else if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelMedium,
                color = TvTextMuted,
                maxLines = 1
            )
        }
    }
}

/**
 * Shared atmospheric twilight mountain backdrop fading seamlessly into obsidian black.
 */
@Composable
fun TvAtmosphericBackdrop(
    modifier: Modifier = Modifier,
    height: Dp = 300.dp
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_tv_home_backdrop_1798161991534)
    } else {
        null
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        AsyncImage(
            model = R.drawable.img_tv_home_backdrop_1798161991534,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SharedBackdropScrimBrush)
        )
    }
}

@Composable
fun CenteredLoadingState(message: String = "Loading catalog…") {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_logo),
                contentDescription = "Thop TV",
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, TvCardBorderHighlight, RoundedCornerShape(18.dp))
            )
            Text(
                text = "Thop TV",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = TvTextPrimary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    color = TvCrimson,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.titleSmall,
                    color = TvTextSecondary
                )
            }
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector = Icons.Filled.Tv,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    actionFocusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(TvCrimsonDark.copy(alpha = 0.28f))
                    .border(1.dp, TvCrimson.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = TvCrimson,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TvTextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TvTextSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(18.dp))
                TvActionButton(
                    label = actionLabel,
                    onClick = onAction,
                    icon = null,
                    isPrimary = true,
                    modifier = Modifier
                        .then(if (actionFocusRequester != null) Modifier.focusRequester(actionFocusRequester) else Modifier)
                        .focusProperties {
                            if (upFocusRequester != null) up = upFocusRequester
                        },
                    testTag = "empty_state_action_button"
                )
            }
        }
    }
}

fun contentTypeIcon(type: ContentType): ImageVector = when (type) {
    ContentType.LIVE, ContentType.CATCH_UP -> Icons.Filled.LiveTv
    ContentType.MOVIE -> Icons.Filled.Movie
    ContentType.SERIES, ContentType.EPISODE -> Icons.Filled.Tv
}
