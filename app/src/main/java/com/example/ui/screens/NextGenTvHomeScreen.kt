package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ContentType
import com.example.data.model.LibraryItem
import com.example.data.model.LiveChannel
import com.example.data.model.MovieItem
import com.example.data.model.SeriesItem
import com.example.data.model.StalkerVodItem
import com.example.data.model.TopNavTab
import com.example.data.repository.XtreamRepository
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
data class TvChannel(
    val number: Int,
    val name: String,
    val shortLogo: String,
    val badgeColors: List<Color>,
    val category: String,
    val logoUrl: String? = null,
    val liveChannel: LiveChannel? = null,
    val onOpen: (() -> Unit)? = null
)

@Immutable
private data class TvChannelSwimlane(
    val key: String,
    val title: String,
    val channels: List<TvChannel>
)

private val NextGenCategories = listOf(
    "Home" to TopNavTab.FOR_YOU,
    "DISH TV" to TopNavTab.DIGITAL_TV,
    "Music" to TopNavTab.MUSIC,
    "Movies" to TopNavTab.MOVIES,
    "Serials" to TopNavTab.SHOWS,
    "Anime" to TopNavTab.ANIME,
    "Favourites" to TopNavTab.FAVORITES
)

private val NextGenSourceMenuOptions = listOf(
    "DISH TV" to TopNavTab.DIGITAL_TV,
    "Portal VOD" to TopNavTab.STALKER_VOD,
    "Movies" to TopNavTab.MOVIES,
    "Serials" to TopNavTab.SHOWS
)

private val DefaultBadgeGradients = listOf(
    listOf(Color(0xFFFF8C00), Color(0xFFE52D27)),
    listOf(Color(0xFF4A00E0), Color(0xFF8E2DE2)),
    listOf(Color(0xFFD31027), Color(0xFFEA384D)),
    listOf(Color(0xFF11998E), Color(0xFF38EF7D)),
    listOf(Color(0xFF2193B0), Color(0xFF6DD5ED)),
    listOf(Color(0xFFCC2B5E), Color(0xFF753A88)),
    listOf(Color(0xFF0052D4), Color(0xFF4364F7))
)

/**
 * NextGen TV Home Screen built with Jetpack Compose for TV (androidx.tv:tv-material:1.1.0).
 * Combines the exact visual hierarchy requested by the user with live clock, source dropdown,
 * Media3 ExoPlayer playback, Stalker Portal VOD, and D-pad focus choreography.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun NextGenTvHomeScreen(
    selectedTab: TopNavTab,
    liveChannels: List<LiveChannel>,
    movies: List<MovieItem>,
    series: List<SeriesItem>,
    recentHistory: List<LibraryItem>,
    favoriteKeys: Set<String>,
    stalkerVodItems: List<StalkerVodItem>,
    activeSourceLabel: String,
    onSelectTab: (TopNavTab) -> Unit,
    onSelectSource: (String, TopNavTab) -> Unit,
    onPlayLive: (LiveChannel, List<LiveChannel>) -> Unit,
    onToggleFavoriteLive: (LiveChannel) -> Unit,
    onOpenMovie: (MovieItem) -> Unit,
    onOpenSeries: (SeriesItem) -> Unit,
    onOpenLibraryItem: (LibraryItem) -> Unit,
    onPlayStalkerVod: (StalkerVodItem) -> Unit,
    onConfigureSource: (TvChannel) -> Unit,
    firstContentFocusRequester: FocusRequester? = null
) {
    val sampleChannels = remember {
        listOf(
            TvChannel(1, "Zee TV SD", "ZEETV", listOf(Color(0xFFFF8C00), Color(0xFFE52D27)), "Recently Watched"),
            TvChannel(2, "Sony Entertainment", "SET", listOf(Color(0xFF4A00E0), Color(0xFF8E2DE2)), "Recently Watched"),
            TvChannel(3, "Star Plus HD", "STAR", listOf(Color(0xFFD31027), Color(0xFFEA384D)), "Recently Watched"),
            TvChannel(4, "Colors TV", "COLORS", listOf(Color(0xFF11998E), Color(0xFF38EF7D)), "Recently Watched")
        )
    }
    val educationChannels = remember {
        listOf(
            TvChannel(101, "Gyan Darshan", "GYAN", listOf(Color(0xFF2193B0), Color(0xFF6DD5ED)), "Education"),
            TvChannel(102, "Swayam Prabha", "EDU", listOf(Color(0xFFCC2B5E), Color(0xFF753A88)), "Education"),
            TvChannel(103, "Discovery Science", "SCI", listOf(Color(0xFF0052D4), Color(0xFF4364F7)), "Education")
        )
    }

    val swimlanes = remember(liveChannels, movies, series, recentHistory, stalkerVodItems) {
        buildList {
            // Row 1: Recently Watched Channels (real history/channels when available, else UI showcase channels)
            val row1 = when {
                recentHistory.isNotEmpty() -> recentHistory
                    .distinctBy { "${it.contentType.key}_${it.id}" }
                    .take(10)
                    .mapIndexed { idx, item ->
                        TvChannel(
                            number = idx + 1,
                            name = item.title,
                            shortLogo = formatShortLogo(item.title),
                            badgeColors = DefaultBadgeGradients[idx % DefaultBadgeGradients.size],
                            category = "Recently Watched",
                            logoUrl = item.imageUrl,
                            onOpen = { onOpenLibraryItem(item) }
                        )
                    }
                liveChannels.isNotEmpty() -> liveChannels.take(12).mapIndexed { idx, ch ->
                    TvChannel(
                        number = if (ch.num > 0) ch.num else idx + 1,
                        name = ch.name,
                        shortLogo = formatShortLogo(ch.name),
                        badgeColors = DefaultBadgeGradients[idx % DefaultBadgeGradients.size],
                        category = ch.categoryName.ifBlank { "Recently Watched" },
                        logoUrl = ch.iconUrl,
                        liveChannel = ch,
                        onOpen = { onPlayLive(ch, liveChannels) }
                    )
                }
                else -> sampleChannels
            }
            add(TvChannelSwimlane("recently_watched", "Recently Watched Channels", row1))

            // Row 2+: Live category rows (or default Education showcase row)
            if (liveChannels.isNotEmpty()) {
                liveChannels
                    .groupBy { it.categoryName.ifBlank { "General" } }
                    .entries
                    .sortedByDescending { it.value.size }
                    .take(8)
                    .forEachIndexed { gIdx, (catName, chList) ->
                        val items = chList.take(16).mapIndexed { cIdx, ch ->
                            TvChannel(
                                number = if (ch.num > 0) ch.num else cIdx + 1,
                                name = ch.name,
                                shortLogo = formatShortLogo(ch.name),
                                badgeColors = DefaultBadgeGradients[(gIdx + cIdx) % DefaultBadgeGradients.size],
                                category = catName,
                                logoUrl = ch.iconUrl,
                                liveChannel = ch,
                                onOpen = { onPlayLive(ch, chList) }
                            )
                        }
                        val label = if (chList.size == 1) "1 channel" else "${chList.size} channels"
                        add(TvChannelSwimlane("cat_$catName", "$catName • $label", items))
                    }
            } else {
                add(TvChannelSwimlane("education", "Education • 5 channels", educationChannels))
            }

            // Real Movies swimlane when loaded
            if (movies.isNotEmpty()) {
                add(
                    TvChannelSwimlane(
                        key = "movies_row",
                        title = "Movies • ${movies.size} titles",
                        channels = movies.take(15).mapIndexed { idx, m ->
                            TvChannel(
                                number = idx + 1,
                                name = m.name,
                                shortLogo = formatShortLogo(m.name),
                                badgeColors = DefaultBadgeGradients[idx % DefaultBadgeGradients.size],
                                category = "Movies",
                                logoUrl = m.backdropUrl ?: m.posterUrl,
                                onOpen = { onOpenMovie(m) }
                            )
                        }
                    )
                )
            }

            // Real TV Serials swimlane when loaded
            if (series.isNotEmpty()) {
                add(
                    TvChannelSwimlane(
                        key = "series_row",
                        title = "Serials • ${series.size} shows",
                        channels = series.take(15).mapIndexed { idx, s ->
                            TvChannel(
                                number = idx + 1,
                                name = s.name,
                                shortLogo = formatShortLogo(s.name),
                                badgeColors = DefaultBadgeGradients[idx % DefaultBadgeGradients.size],
                                category = "Serials",
                                logoUrl = s.backdropUrl ?: s.coverUrl,
                                onOpen = { onOpenSeries(s) }
                            )
                        }
                    )
                )
            }

            // Real Stalker Portal VOD swimlane when loaded
            if (stalkerVodItems.isNotEmpty()) {
                add(
                    TvChannelSwimlane(
                        key = "portal_vod_row",
                        title = "Portal VOD • ${stalkerVodItems.size} items",
                        channels = stalkerVodItems.take(15).mapIndexed { idx, v ->
                            TvChannel(
                                number = idx + 1,
                                name = v.title,
                                shortLogo = formatShortLogo(v.title),
                                badgeColors = DefaultBadgeGradients[idx % DefaultBadgeGradients.size],
                                category = "Portal VOD",
                                logoUrl = v.posterUrl,
                                onOpen = { onPlayStalkerVod(v) }
                            )
                        }
                    )
                )
            }
        }
    }

    val initialHero = swimlanes.firstOrNull()?.channels?.firstOrNull() ?: sampleChannels.first()
    var focusedChannel by remember(initialHero.name, initialHero.number) { mutableStateOf(initialHero) }
    var localFavorites by remember { mutableStateOf(setOf<String>()) }
    val watchButtonFocus = firstContentFocusRequester ?: remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { watchButtonFocus.requestFocus() }
    }

    val isHeroFavorite = remember(focusedChannel, favoriteKeys, localFavorites) {
        val real = focusedChannel.liveChannel
        if (real != null) {
            XtreamRepository.compositeKey(ContentType.LIVE, real.streamId) in favoriteKeys
        } else {
            "${focusedChannel.number}_${focusedChannel.name}" in localFavorites
        }
    }

    val handleChannelClick: (TvChannel) -> Unit = { ch ->
        focusedChannel = ch
        when {
            ch.onOpen != null -> ch.onOpen.invoke()
            ch.liveChannel != null -> onPlayLive(ch.liveChannel, liveChannels)
            else -> onConfigureSource(ch)
        }
    }

    val handleFavoriteClick: (TvChannel) -> Unit = { ch ->
        val real = ch.liveChannel
        if (real != null) {
            onToggleFavoriteLive(real)
        } else {
            val key = "${ch.number}_${ch.name}"
            localFavorites = if (key in localFavorites) localFavorites - key else localFavorites + key
        }
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_nextgen_hero_backdrop_1798451318424)
    } else null

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0E14))
            .testTag("nextgen_tv_home_screen")
    ) {
        val isWideTv = maxWidth >= 900.dp
        val horizontalPadding = if (isWideTv) 48.dp else 20.dp
        val showRightPills = maxWidth >= 960.dp

        // 1. Full-Bleed Scenic Backdrop + Left Dark Gradient Scrim
        AsyncImage(
            model = R.drawable.img_nextgen_hero_backdrop_1798451318424,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xEA080A0F),
                        0.45f to Color(0xB3080A0F),
                        1.0f to Color(0x26080A0F)
                    )
                )
        )
        // Subtle bottom vignette for crisp row legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.60f to Color(0x33080A0F),
                        1.0f to Color(0xE0080A0F)
                    )
                )
        )

        // 2. Main TV Safe-Zone Container
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = horizontalPadding, vertical = 24.dp)
        ) {
            NextGenTopBar(
                selectedTab = selectedTab,
                activeSourceLabel = activeSourceLabel,
                showRightPills = showRightPills,
                onSelectTab = onSelectTab,
                onSelectSource = onSelectSource
            )

            Spacer(modifier = Modifier.height(if (isWideTv) 34.dp else 22.dp))

            // Hero Featured Channel Block
            HeroChannelSection(
                channel = focusedChannel,
                isFavorite = isHeroFavorite,
                watchFocusRequester = watchButtonFocus,
                onWatchClick = { handleChannelClick(focusedChannel) },
                onFavoriteClick = { handleFavoriteClick(focusedChannel) }
            )

            Spacer(modifier = Modifier.height(if (isWideTv) 34.dp else 22.dp))

            // Scrollable Horizontal Channel Rows
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(24.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(swimlanes, key = { it.key }) { lane ->
                    ChannelRowSection(
                        title = lane.title,
                        channels = lane.channels,
                        onChannelFocused = { focusedChannel = it },
                        onChannelSelected = handleChannelClick
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun NextGenTopBar(
    selectedTab: TopNavTab,
    activeSourceLabel: String,
    showRightPills: Boolean,
    onSelectTab: (TopNavTab) -> Unit,
    onSelectSource: (String, TopNavTab) -> Unit
) {
    var clockText by remember { mutableStateOf(formatCurrentTime()) }
    var showSourceMenu by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            clockText = formatCurrentTime()
            delay(30_000L)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("nextgen_top_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Brand Logo: NextGenTV
        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic
                    )
                ) {
                    append("NextGen")
                }
                withStyle(
                    SpanStyle(
                        color = Color(0xFFFF5722),
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic
                    )
                ) {
                    append("TV")
                }
            },
            fontSize = 22.sp,
            maxLines = 1
        )

        Spacer(modifier = Modifier.width(12.dp))

        // Center Glass Pill Navigation
        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                .clip(CircleShape)
                .background(Color(0x661E2430))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = { onSelectTab(TopNavTab.SEARCH) },
                modifier = Modifier.testTag("top_nav_search")
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            NextGenCategories.forEach { (label, tab) ->
                val isSelected = selectedTab == tab
                Surface(
                    onClick = { onSelectTab(tab) },
                    modifier = Modifier.testTag("top_nav_${tab.route}"),
                    shape = ClickableSurfaceDefaults.shape(CircleShape),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = if (isSelected) Color(0x4DFFFFFF) else Color.Transparent,
                        focusedContainerColor = Color.White,
                        contentColor = Color.White,
                        focusedContentColor = Color.Black
                    ),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f)
                ) {
                    Text(
                        text = label,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Right Status & Source Controls
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = clockText,
                color = Color(0xFFD0D5DD),
                fontSize = 13.sp,
                maxLines = 1
            )
            if (showRightPills) {
                PillChip(
                    text = "Classic TV",
                    testTag = "top_nav_classic_tv",
                    onClick = { onSelectSource("DISH TV", TopNavTab.DIGITAL_TV) }
                )
                Box {
                    PillChip(
                        text = "$activeSourceLabel ▾",
                        testTag = "top_nav_source_dropdown",
                        onClick = { showSourceMenu = true }
                    )
                    DropdownMenu(
                        expanded = showSourceMenu,
                        onDismissRequest = { showSourceMenu = false },
                        containerColor = Color(0xFF161B24)
                    ) {
                        NextGenSourceMenuOptions.forEach { (label, targetTab) ->
                            DropdownMenuItem(
                                text = {
                                    androidx.compose.material3.Text(
                                        text = label,
                                        color = if (label == activeSourceLabel) Color(0xFF60A5FA) else Color.White,
                                        fontWeight = if (label == activeSourceLabel) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    showSourceMenu = false
                                    onSelectSource(label, targetTab)
                                }
                            )
                        }
                    }
                }
            }
            IconButton(
                onClick = { onSelectTab(TopNavTab.SETTINGS) },
                modifier = Modifier.testTag("top_nav_settings")
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PillChip(
    text: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.testTag(testTag),
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color(0x661E2430),
            focusedContainerColor = Color.White,
            contentColor = Color.White,
            focusedContentColor = Color.Black
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun HeroChannelSection(
    channel: TvChannel,
    isFavorite: Boolean,
    watchFocusRequester: FocusRequester,
    onWatchClick: () -> Unit,
    onFavoriteClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        // Circular Channel Badge (e.g., ZEETV)
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(channel.badgeColors)),
            contentAlignment = Alignment.Center
        ) {
            if (!channel.logoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = channel.logoUrl,
                    contentDescription = channel.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            } else {
                Text(
                    text = channel.shortLogo,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
            }
        }

        // Action Row: Watch Live + Favorite Star
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                onClick = onWatchClick,
                modifier = Modifier
                    .focusRequester(watchFocusRequester)
                    .testTag("hero_watch_live_button"),
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = Color(0x802A313D),
                    focusedContainerColor = Color.White,
                    contentColor = Color.White,
                    focusedContentColor = Color.Black
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.07f),
                border = ClickableSurfaceDefaults.border(
                    focusedBorder = Border(
                        border = BorderStroke(2.dp, Color(0xFF60A5FA)),
                        shape = RoundedCornerShape(12.dp)
                    )
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Watch Live",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            Surface(
                onClick = onFavoriteClick,
                modifier = Modifier.testTag("hero_favorite_button"),
                shape = ClickableSurfaceDefaults.shape(CircleShape),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = Color(0x802A313D),
                    focusedContainerColor = Color.White,
                    contentColor = if (isFavorite) Color(0xFFFFB020) else Color.White,
                    focusedContentColor = Color.Black
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f)
            ) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Favourite",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ChannelRowSection(
    title: String,
    channels: List<TvChannel>,
    onChannelFocused: (TvChannel) -> Unit,
    onChannelSelected: (TvChannel) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            items(channels, key = { "${title}_${it.number}_${it.name}" }) { channel ->
                Surface(
                    onClick = { onChannelSelected(channel) },
                    modifier = Modifier
                        .onFocusChanged { if (it.isFocused) onChannelFocused(channel) }
                        .testTag("channel_card_${channel.number}"),
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = Color(0xCC161B24),
                        focusedContainerColor = Color(0xFF1F2736)
                    ),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
                    border = ClickableSurfaceDefaults.border(
                        focusedBorder = Border(
                            border = BorderStroke(2.dp, Color.White),
                            shape = RoundedCornerShape(14.dp)
                        )
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .width(235.dp)
                            .height(145.dp)
                            .padding(14.dp)
                    ) {
                        // Top-right channel number badge
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0x33FFFFFF))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = channel.number.toString(),
                                color = Color.White,
                                fontSize = 11.sp
                            )
                        }

                        // Center channel logo circle (or artwork when provided)
                        if (!channel.logoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = channel.logoUrl,
                                contentDescription = channel.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(58.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(channel.badgeColors)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = channel.shortLogo,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2
                                )
                            }
                        }

                        // Bottom-left channel name
                        Text(
                            text = channel.name,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.BottomStart)
                        )
                    }
                }
            }
        }
    }
}

private fun formatShortLogo(raw: String): String {
    val words = raw.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "TV"
        words.size == 1 -> words.first().take(6).uppercase()
        else -> words.take(2).joinToString("") { it.take(3) }.take(6).uppercase()
    }
}

private fun formatCurrentTime(): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
