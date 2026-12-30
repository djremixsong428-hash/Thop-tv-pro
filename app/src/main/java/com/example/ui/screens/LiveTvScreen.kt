package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LiveTv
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
import com.example.data.model.Category
import com.example.data.model.ContentType
import com.example.data.model.LiveChannel
import com.example.data.remote.HindiMarathiFilter
import com.example.data.repository.XtreamRepository
import com.example.ui.components.EmptyStatePanel
import com.example.ui.theme.TvAccentBlue
import com.example.ui.theme.TvAccentBlueBright
import com.example.ui.theme.TvAccentCyan
import com.example.ui.theme.TvCrimson
import com.example.ui.theme.TvFocusRing
import com.example.ui.theme.TvGlassBorder
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvScrimDeep
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvSurfaceElevated
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

internal data class LiveCategorySection(
    val key: String,
    val title: String,
    val channels: List<LiveChannel>
)

// Hoisted shapes & brushes to avoid per-frame allocations while scrolling TV rows
private val LiveCardShape = RoundedCornerShape(11.dp)
private val LiveNumberBadgeShape = RoundedCornerShape(5.dp)
private val LiveFallbackFrameShape = RoundedCornerShape(7.dp)
private val LivePillShape = RoundedCornerShape(50)
private val LiveFocusAnimSpec = tween<Float>(durationMillis = 75)

private val LiveBackdropLeftScrim = Brush.horizontalGradient(
    0.0f to TvScrimDeep.copy(alpha = 0.88f),
    0.22f to TvScrimDeep.copy(alpha = 0.62f),
    0.65f to TvObsidian.copy(alpha = 0.36f),
    1.0f to TvObsidian.copy(alpha = 0.44f)
)
private val LiveBackdropVerticalScrim = Brush.verticalGradient(
    0.0f to TvScrimDeep.copy(alpha = 0.72f),
    0.18f to TvObsidian.copy(alpha = 0.40f),
    0.72f to TvObsidian.copy(alpha = 0.50f),
    1.0f to TvScrimDeep.copy(alpha = 0.88f)
)
private val LiveCardBgBrush = Brush.verticalGradient(
    listOf(
        TvSurfaceElevated.copy(alpha = 0.90f),
        TvSurface.copy(alpha = 0.93f)
    )
)
private val LiveCardFocusedBgBrush = Brush.verticalGradient(
    listOf(
        TvSurfaceElevated.copy(alpha = 0.98f),
        TvSurface.copy(alpha = 0.98f)
    )
)
private val LiveCardIdleBorder = Color.White.copy(alpha = 0.09f)
private val LiveCardFocusBorderBrush = Brush.verticalGradient(
    listOf(Color.White.copy(alpha = 0.92f), TvFocusRing, TvAccentBlueBright)
)
private val LiveNumberBadgeBg = Color.White.copy(alpha = 0.16f)
private val LiveFavBadgeBg = TvScrimDeep.copy(alpha = 0.78f)
private val LiveFallbackStrokeColor = TvTextMuted.copy(alpha = 0.62f)
private val LiveFilterIdleBg = TvSurfaceElevated.copy(alpha = 0.62f)
private val LiveFilterSelectedBrush = Brush.horizontalGradient(
    listOf(TvAccentBlue, TvAccentBlueBright)
)

@Composable
fun LiveTvScreen(
    categories: List<Category>,
    channels: List<LiveChannel>,
    selectedCategoryId: String?,
    favoriteKeys: Set<String>,
    onSelectCategory: (String?) -> Unit,
    onPlayChannel: (LiveChannel, List<LiveChannel>) -> Unit,
    onToggleFavorite: (LiveChannel) -> Unit,
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null
) {
    val (hindiChannels, marathiChannels) = remember(channels) {
        val hindi = ArrayList<LiveChannel>()
        val marathi = ArrayList<LiveChannel>()
        for (ch in channels) {
            if (HindiMarathiFilter.isHindi(ch.name, ch.categoryName)) hindi.add(ch)
            if (HindiMarathiFilter.isMarathi(ch.name, ch.categoryName)) marathi.add(ch)
        }
        hindi to marathi
    }
    val filteredChannels = when (selectedCategoryId) {
        HindiMarathiFilter.FILTER_HINDI -> hindiChannels
        HindiMarathiFilter.FILTER_MARATHI -> marathiChannels
        else -> channels
    }

    val categorySections = remember(filteredChannels, categories) {
        buildLiveCategorySections(filteredChannels, categories)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
    ) {
        // Full-screen scenic backdrop matching the modern dark TV channel hub aesthetic
        Image(
            painter = painterResource(R.drawable.img_nextgen_hero_backdrop_1798451318424),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LiveBackdropLeftScrim)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LiveBackdropVerticalScrim)
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Size cards so 4 full landscape tiles fit across 16:9 TV with a sleek peek of the 5th card
            val horizontalStartPadding = 32.dp
            val cardSpacing = 12.dp
            val cardWidth = ((maxWidth - horizontalStartPadding - cardSpacing * 4) / 4.35f)
                .coerceIn(190.dp, 286.dp)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 74.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                // Compact floating language pills — preserves All / Hindi / Marathi filtering without a heavy sidebar
                item(key = "live_language_filters", contentType = "filter_bar") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalStartPadding),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiveFilterPill(
                            label = "${stringResource(R.string.action_all)} · ${channels.size}",
                            selected = selectedCategoryId == null,
                            onClick = { onSelectCategory(null) },
                            modifier = Modifier
                                .then(
                                    if (firstContentFocusRequester != null) {
                                        Modifier.focusRequester(firstContentFocusRequester)
                                    } else {
                                        Modifier
                                    }
                                )
                                .focusProperties {
                                    if (topNavFocusRequester != null) up = topNavFocusRequester
                                },
                            testTag = "live_category_all"
                        )
                        LiveFilterPill(
                            label = "${stringResource(R.string.lang_hindi)} · ${hindiChannels.size}",
                            selected = selectedCategoryId == HindiMarathiFilter.FILTER_HINDI,
                            onClick = { onSelectCategory(HindiMarathiFilter.FILTER_HINDI) },
                            modifier = Modifier.focusProperties {
                                if (topNavFocusRequester != null) up = topNavFocusRequester
                            },
                            testTag = "live_category_hindi"
                        )
                        LiveFilterPill(
                            label = "${stringResource(R.string.lang_marathi)} · ${marathiChannels.size}",
                            selected = selectedCategoryId == HindiMarathiFilter.FILTER_MARATHI,
                            onClick = { onSelectCategory(HindiMarathiFilter.FILTER_MARATHI) },
                            modifier = Modifier.focusProperties {
                                if (topNavFocusRequester != null) up = topNavFocusRequester
                            },
                            testTag = "live_category_marathi"
                        )
                    }
                }

                if (categorySections.isEmpty()) {
                    item(key = "live_empty_state") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = horizontalStartPadding, vertical = 48.dp)
                        ) {
                            EmptyStatePanel(
                                icon = Icons.Filled.LiveTv,
                                title = stringResource(R.string.empty_category_title),
                                subtitle = stringResource(R.string.empty_category_body)
                            )
                        }
                    }
                } else {
                    items(
                        items = categorySections,
                        key = { it.key },
                        contentType = { "live_category_row" }
                    ) { section ->
                        LiveCategoryRow(
                            section = section,
                            cardWidth = cardWidth,
                            startPadding = horizontalStartPadding,
                            cardSpacing = cardSpacing,
                            allFilteredChannels = filteredChannels,
                            favoriteKeys = favoriteKeys,
                            onPlayChannel = onPlayChannel,
                            onToggleFavorite = onToggleFavorite
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun LiveCategoryRow(
    section: LiveCategorySection,
    cardWidth: Dp,
    startPadding: Dp,
    cardSpacing: Dp,
    allFilteredChannels: List<LiveChannel>,
    favoriteKeys: Set<String>,
    onPlayChannel: (LiveChannel, List<LiveChannel>) -> Unit,
    onToggleFavorite: (LiveChannel) -> Unit
) {
    val countLabel = if (section.channels.size == 1) "1 channel" else "${section.channels.size} channels"

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "${section.title} · $countLabel",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp
            ),
            color = TvTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = startPadding)
        )

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = startPadding, end = startPadding),
            horizontalArrangement = Arrangement.spacedBy(cardSpacing)
        ) {
            itemsIndexed(
                items = section.channels,
                key = { _, ch -> ch.streamId },
                contentType = { _, _ -> "live_channel_card" }
            ) { _, channel ->
                val isFav = XtreamRepository.compositeKey(ContentType.LIVE, channel.streamId) in favoriteKeys
                LiveCategoryChannelCard(
                    channel = channel,
                    cardWidth = cardWidth,
                    isFavorite = isFav,
                    onClick = { onPlayChannel(channel, allFilteredChannels) },
                    onFavoriteClick = { onToggleFavorite(channel) }
                )
            }
        }
    }
}

@Composable
internal fun LiveCategoryChannelCard(
    channel: LiveChannel,
    cardWidth: Dp,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scaleState = if (DevicePerformanceProfile.isConstrainedDevice) {
        null
    } else {
        animateFloatAsState(
            targetValue = if (isFocused) 1.04f else 1f,
            animationSpec = LiveFocusAnimSpec,
            label = "liveCardScale"
        )
    }

    Box(
        modifier = Modifier
            .width(cardWidth)
            .aspectRatio(1.74f)
            .graphicsLayer {
                val s = scaleState?.value ?: if (isFocused) 1.03f else 1f
                scaleX = s
                scaleY = s
            }
            .onFocusChanged { isFocused = it.isFocused }
            .clip(LiveCardShape)
            .background(if (isFocused) LiveCardFocusedBgBrush else LiveCardBgBrush)
            .then(
                if (isFocused) {
                    Modifier.border(2.dp, LiveCardFocusBorderBrush, LiveCardShape)
                } else {
                    Modifier.border(1.dp, LiveCardIdleBorder, LiveCardShape)
                }
            )
            .clickable(onClick = onClick)
            .testTag("live_channel_card_${channel.streamId}")
    ) {
        // Subtle cyan accent line at top when focused with D-pad
        if (isFocused) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.TopCenter)
                    .background(TvAccentCyan.copy(alpha = 0.85f))
            )
        }

        // Centered channel logo (with clean outlined play frame fallback when logo is missing)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 36.dp),
            contentAlignment = Alignment.Center
        ) {
            LiveChannelCenterLogo(
                imageUrl = channel.iconUrl,
                channelName = channel.name,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Top-right channel number pill badge
        if (channel.num > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
                    .clip(LiveNumberBadgeShape)
                    .background(LiveNumberBadgeBg)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = channel.num.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    ),
                    color = TvTextPrimary
                )
            }
        }

        // Favorite toggle kept minimal: visible only when focused or already favorited
        if (isFocused || isFavorite) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(48.dp)
                    .clickable(onClick = onFavoriteClick)
                    .testTag("live_fav_${channel.streamId}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(LiveFavBadgeBg)
                        .border(0.75.dp, TvGlassBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                        tint = if (isFavorite) TvCrimson else TvTextPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        // Bottom-left crisp channel name (single line)
        Text(
            text = channel.name,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold
            ),
            color = TvTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, bottom = 12.dp)
        )
    }
}

@Composable
internal fun LiveChannelCenterLogo(
    imageUrl: String?,
    channelName: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isLoaded by remember(imageUrl) { mutableStateOf(false) }
    val widthPx = if (DevicePerformanceProfile.isConstrainedDevice) 192 else 300
    val heightPx = if (DevicePerformanceProfile.isConstrainedDevice) 108 else 160
    val request = remember(context, imageUrl, widthPx, heightPx) {
        imageUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(widthPx, heightPx)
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
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        if (!isLoaded) {
            // Minimal outlined play-box fallback matching clean broadcast tiles
            Box(
                modifier = Modifier
                    .width(54.dp)
                    .height(36.dp)
                    .border(2.5.dp, LiveFallbackStrokeColor, LiveFallbackFrameShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = LiveFallbackStrokeColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = channelName,
                contentScale = ContentScale.Fit,
                filterQuality = if (DevicePerformanceProfile.isLowRamDevice) FilterQuality.Medium else FilterQuality.High,
                onSuccess = { if (!isLoaded) isLoaded = true },
                onError = { if (isLoaded) isLoaded = false },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun LiveFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    var isFocused by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .height(48.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .clip(LivePillShape)
                .then(
                    if (selected) {
                        Modifier.background(LiveFilterSelectedBrush)
                    } else {
                        Modifier.background(
                            if (isFocused) Color.White.copy(alpha = 0.18f) else LiveFilterIdleBg
                        )
                    }
                )
                .border(
                    width = if (isFocused) 1.5.dp else 0.75.dp,
                    color = when {
                        isFocused -> Color.White.copy(alpha = 0.92f)
                        selected -> Color.White.copy(alpha = 0.35f)
                        else -> TvGlassBorder
                    },
                    shape = LivePillShape
                )
                .padding(horizontal = 16.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected || isFocused) TvTextPrimary else TvTextSecondary,
                maxLines = 1
            )
        }
    }
}

internal fun buildLiveCategorySections(
    channels: List<LiveChannel>,
    categories: List<Category>
): List<LiveCategorySection> {
    if (channels.isEmpty()) return emptyList()

    val grouped = LinkedHashMap<String, MutableList<LiveChannel>>()
    val displayTitles = HashMap<String, String>()

    // Seed with provider category order when available
    for (cat in categories) {
        val cleanName = cat.name.trim().ifBlank { "General" }
        val key = cleanName.lowercase()
        displayTitles.putIfAbsent(key, cleanName)
    }

    for (channel in channels) {
        val cleanName = channel.categoryName.trim().ifBlank { "General" }
        val key = cleanName.lowercase()
        displayTitles.putIfAbsent(key, cleanName)
        grouped.getOrPut(key) { ArrayList() }.add(channel)
    }

    val result = ArrayList<LiveCategorySection>(grouped.size)
    // Emit in provider order first, then any extra categories (e.g., built-in channels)
    val orderedKeys = LinkedHashSet<String>()
    for (cat in categories) {
        val key = cat.name.trim().ifBlank { "General" }.lowercase()
        if (grouped.containsKey(key)) orderedKeys.add(key)
    }
    orderedKeys.addAll(grouped.keys)

    for (key in orderedKeys) {
        val items = grouped[key] ?: continue
        val sorted = items.sortedWith(
            compareBy<LiveChannel> { if (it.num > 0) 0 else 1 }
                .thenBy { it.num }
                .thenBy { it.name.lowercase() }
        )
        result.add(
            LiveCategorySection(
                key = "live_cat_$key",
                title = displayTitles[key] ?: "General",
                channels = sorted
            )
        )
    }
    return result
}
