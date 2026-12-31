package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.ui.theme.TvBadgeOrangeStart
import com.example.ui.theme.TvBadgeRedEnd
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvCyanAccent
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvOrangeAccent
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvSurfaceElevated
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

@Immutable
private data class ChannelCardUi(
    val key: String,
    val number: String,
    val badgeText: String,
    val title: String,
    val logoUrl: String?,
    val badgeStart: Color,
    val badgeEnd: Color,
    val onClick: () -> Unit
)

@Immutable
private data class SwimlaneUi(
    val key: String,
    val title: String,
    val cards: List<ChannelCardUi>
)

private val BadgePalettes = listOf(
    TvBadgeOrangeStart to TvBadgeRedEnd,
    Color(0xFF0EA5E9) to Color(0xFF1D4ED8),
    Color(0xFF10B981) to Color(0xFF047857),
    Color(0xFFF59E0B) to Color(0xFFB45309),
    Color(0xFF8B5CF6) to Color(0xFF6D28D9),
    Color(0xFFEC4899) to Color(0xFFBE185D)
)

/**
 * NextGen TV visual architecture:
 * 1. Full-bleed 16:9 scenic/live background wallpaper with smooth horizontal dark scrim (left 90% black-slate -> right transparent)
 * 2. Left-aligned Hero Channel section: circular gradient channel badge, "▶ Watch Live" pill (1.08x focus scale + white/cyan border), circular "☆" favorite toggle
 * 3. LazyColumn of horizontal LazyRow swimlanes with 16:10 rounded channel cards, centered badge, top-right channel number, bottom-left title
 */
@Composable
fun NextGenHomeScreen(
    liveChannels: List<LiveChannel>,
    movies: List<MovieItem>,
    series: List<SeriesItem>,
    recentHistory: List<LibraryItem>,
    favoriteKeys: Set<String>,
    stalkerVodItems: List<StalkerVodItem>,
    onSelectTab: (TopNavTab) -> Unit,
    onPlayLive: (LiveChannel, List<LiveChannel>) -> Unit,
    onToggleFavoriteLive: (LiveChannel) -> Unit,
    onOpenMovie: (MovieItem) -> Unit,
    onOpenSeries: (SeriesItem) -> Unit,
    onOpenLibraryItem: (LibraryItem) -> Unit,
    onPlayStalkerVod: (StalkerVodItem) -> Unit,
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null
) {
    val featuredChannel = remember(liveChannels) { liveChannels.firstOrNull() }
    val isFeaturedFav = featuredChannel != null &&
        XtreamRepository.compositeKey(ContentType.LIVE, featuredChannel.streamId) in favoriteKeys
    var fallbackFav by remember { mutableStateOf(false) }

    val heroBadgeText = remember(featuredChannel) {
        if (featuredChannel != null) shortBadgeText(featuredChannel.name) else "ZEE\nTV"
    }
    val heroTitle = remember(featuredChannel, stalkerVodItems) {
        when {
            featuredChannel != null -> featuredChannel.name
            stalkerVodItems.isNotEmpty() -> stalkerVodItems.first().title
            else -> "NextGen Live TV"
        }
    }
    val heroMeta = remember(featuredChannel, stalkerVodItems) {
        when {
            featuredChannel != null -> "${featuredChannel.categoryName.ifBlank { "Live TV" }} • HD"
            stalkerVodItems.isNotEmpty() -> "Portal VOD • Ready to Stream"
            else -> "DISH TV • HD Streaming • Connect Portal or Playlist"
        }
    }

    // Build real horizontal swimlanes (Recently Watched Channels + Category rows + Movies/Serials)
    val swimlanes = remember(liveChannels, recentHistory, movies, series, stalkerVodItems) {
        buildList {
            // Row 1: Recently Watched Channels
            val recentCards = recentHistory
                .distinctBy { "${it.contentType.key}_${it.id}" }
                .take(10)
                .mapIndexed { idx, item ->
                    val palette = BadgePalettes[idx % BadgePalettes.size]
                    ChannelCardUi(
                        key = "recent_${item.contentType.key}_${item.id}",
                        number = "${idx + 1}",
                        badgeText = shortBadgeText(item.title),
                        title = item.title,
                        logoUrl = item.imageUrl,
                        badgeStart = palette.first,
                        badgeEnd = palette.second,
                        onClick = { onOpenLibraryItem(item) }
                    )
                }

            val row1Cards = when {
                recentCards.isNotEmpty() -> recentCards
                liveChannels.isNotEmpty() -> liveChannels.take(12).mapIndexed { idx, ch ->
                    val palette = BadgePalettes[idx % BadgePalettes.size]
                    ChannelCardUi(
                        key = "live_rec_${ch.streamId}",
                        number = if (ch.num > 0) ch.num.toString() else "${idx + 1}",
                        badgeText = shortBadgeText(ch.name),
                        title = ch.name,
                        logoUrl = ch.iconUrl,
                        badgeStart = palette.first,
                        badgeEnd = palette.second,
                        onClick = { onPlayLive(ch, liveChannels) }
                    )
                }
                else -> listOf(
                    ChannelCardUi("hub_dish", "1", "DISH\nTV", "DISH TV Guide", null, TvBadgeOrangeStart, TvBadgeRedEnd) {
                        onSelectTab(TopNavTab.DIGITAL_TV)
                    },
                    ChannelCardUi("hub_vod", "2", "VOD", "Portal VOD", null, Color(0xFF0EA5E9), Color(0xFF1D4ED8)) {
                        onSelectTab(TopNavTab.STALKER_VOD)
                    },
                    ChannelCardUi("hub_movies", "3", "HD\nFILM", "Movies Library", null, Color(0xFFF59E0B), Color(0xFFB45309)) {
                        onSelectTab(TopNavTab.MOVIES)
                    },
                    ChannelCardUi("hub_serials", "4", "SHOW", "TV Serials", null, Color(0xFF8B5CF6), Color(0xFF6D28D9)) {
                        onSelectTab(TopNavTab.SHOWS)
                    },
                    ChannelCardUi("hub_fav", "5", "FAV", "Favourites", null, Color(0xFFEC4899), Color(0xFFBE185D)) {
                        onSelectTab(TopNavTab.FAVORITES)
                    }
                )
            }
            add(SwimlaneUi(key = "recently_watched", title = "Recently Watched Channels", cards = row1Cards))

            // Row 2+: Live channel category swimlanes ("Education • 5 channels", etc.)
            if (liveChannels.isNotEmpty()) {
                val grouped = liveChannels.groupBy { it.categoryName.ifBlank { "General" } }
                    .entries
                    .sortedByDescending { it.value.size }
                    .take(8)
                grouped.forEachIndexed { gIdx, (catName, chList) ->
                    val cards = chList.take(16).mapIndexed { cIdx, ch ->
                        val palette = BadgePalettes[(gIdx + cIdx) % BadgePalettes.size]
                        ChannelCardUi(
                            key = "cat_${catName}_${ch.streamId}",
                            number = if (ch.num > 0) ch.num.toString() else "${cIdx + 1}",
                            badgeText = shortBadgeText(ch.name),
                            title = ch.name,
                            logoUrl = ch.iconUrl,
                            badgeStart = palette.first,
                            badgeEnd = palette.second,
                            onClick = { onPlayLive(ch, chList) }
                        )
                    }
                    val countLabel = if (chList.size == 1) "1 channel" else "${chList.size} channels"
                    add(SwimlaneUi(key = "cat_$catName", title = "$catName • $countLabel", cards = cards))
                }
            } else {
                // Real navigable category swimlane when no live playlist/provider is connected yet
                add(
                    SwimlaneUi(
                        key = "categories_hub",
                        title = "Categories • 5 sections",
                        cards = listOf(
                            ChannelCardUi("c_edu", "1", "EDU", "Education & Info", null, Color(0xFF10B981), Color(0xFF047857)) {
                                onSelectTab(TopNavTab.DIGITAL_TV)
                            },
                            ChannelCardUi("c_mus", "2", "MUSIC", "Music Channels", null, Color(0xFFEC4899), Color(0xFFBE185D)) {
                                onSelectTab(TopNavTab.MUSIC)
                            },
                            ChannelCardUi("c_mov", "3", "MOVIE", "Movies Hub", null, TvBadgeOrangeStart, TvBadgeRedEnd) {
                                onSelectTab(TopNavTab.MOVIES)
                            },
                            ChannelCardUi("c_ser", "4", "TV", "TV Serials", null, Color(0xFF8B5CF6), Color(0xFF6D28D9)) {
                                onSelectTab(TopNavTab.SHOWS)
                            },
                            ChannelCardUi("c_ani", "5", "ANIME", "Anime Zone", null, Color(0xFF0EA5E9), Color(0xFF1D4ED8)) {
                                onSelectTab(TopNavTab.ANIME)
                            }
                        )
                    )
                )
            }

            // Optional real Movies swimlane
            if (movies.isNotEmpty()) {
                add(
                    SwimlaneUi(
                        key = "movies_lane",
                        title = "Movies • ${movies.size} titles",
                        cards = movies.take(15).mapIndexed { idx, m ->
                            val palette = BadgePalettes[idx % BadgePalettes.size]
                            ChannelCardUi(
                                key = "m_${m.streamId}",
                                number = "${idx + 1}",
                                badgeText = shortBadgeText(m.name),
                                title = m.name,
                                logoUrl = m.backdropUrl ?: m.posterUrl,
                                badgeStart = palette.first,
                                badgeEnd = palette.second,
                                onClick = { onOpenMovie(m) }
                            )
                        }
                    )
                )
            }

            // Optional real Serials swimlane
            if (series.isNotEmpty()) {
                add(
                    SwimlaneUi(
                        key = "series_lane",
                        title = "Serials • ${series.size} shows",
                        cards = series.take(15).mapIndexed { idx, s ->
                            val palette = BadgePalettes[idx % BadgePalettes.size]
                            ChannelCardUi(
                                key = "s_${s.seriesId}",
                                number = "${idx + 1}",
                                badgeText = shortBadgeText(s.name),
                                title = s.name,
                                logoUrl = s.backdropUrl ?: s.coverUrl,
                                badgeStart = palette.first,
                                badgeEnd = palette.second,
                                onClick = { onOpenSeries(s) }
                            )
                        }
                    )
                )
            }

            // Optional real Stalker Portal VOD swimlane
            if (stalkerVodItems.isNotEmpty()) {
                add(
                    SwimlaneUi(
                        key = "stalker_vod_lane",
                        title = "Portal VOD • ${stalkerVodItems.size} items",
                        cards = stalkerVodItems.take(15).mapIndexed { idx, v ->
                            val palette = BadgePalettes[idx % BadgePalettes.size]
                            ChannelCardUi(
                                key = "sv_${v.id}",
                                number = "${idx + 1}",
                                badgeText = shortBadgeText(v.title),
                                title = v.title,
                                logoUrl = v.posterUrl,
                                badgeStart = palette.first,
                                badgeEnd = palette.second,
                                onClick = { onPlayStalkerVod(v) }
                            )
                        }
                    )
                )
            }
        }
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_nextgen_hero_backdrop_1798451318424)
    } else null

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
            .testTag("nextgen_home_screen")
    ) {
        val horizontalMargin = if (maxWidth >= 900.dp) 48.dp else 20.dp
        val cardWidth = if (maxWidth >= 1000.dp) 216.dp else 184.dp

        // 1. Full-bleed 16:9 scenic/live background wallpaper
        AsyncImage(
            model = R.drawable.img_nextgen_hero_backdrop_1798451318424,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Smooth horizontal dark gradient scrim: left 90% opaque black-slate -> right transparent
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xE6050911),
                        0.42f to Color(0xB8060B15),
                        0.72f to Color(0x40070D19),
                        1.0f to Color.Transparent
                    )
                )
        )
        // Bottom scrim so horizontal channel swimlanes remain crisp & readable
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.48f to Color(0x44050911),
                        0.78f to Color(0xCC050911),
                        1.0f to Color(0xF5050911)
                    )
                )
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(top = 86.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // 2. Hero Channel Section (Left-aligned)
            item(key = "hero_channel_section") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalMargin),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Circular orange-red gradient channel badge
                    Box(
                        modifier = Modifier
                            .size(82.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(TvBadgeOrangeStart, TvBadgeRedEnd)
                                )
                            )
                            .border(2.dp, Color.White.copy(alpha = 0.72f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = heroBadgeText,
                            color = Color.White,
                            fontSize = 18.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = heroTitle,
                            color = TvTextPrimary,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = heroMeta,
                            color = TvTextSecondary.copy(alpha = 0.88f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Primary "▶ Watch Live" pill button (1.08x focus scale + crisp white/cyan border) + Circular "☆" favorite button
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        WatchLiveHeroButton(
                            label = "Watch Live",
                            modifier = Modifier
                                .let { m -> if (firstContentFocusRequester != null) m.focusRequester(firstContentFocusRequester) else m }
                                .let { m ->
                                    if (topNavFocusRequester != null) {
                                        m.focusProperties { up = topNavFocusRequester }
                                    } else m
                                },
                            onClick = {
                                when {
                                    featuredChannel != null -> onPlayLive(featuredChannel, liveChannels)
                                    stalkerVodItems.isNotEmpty() -> onPlayStalkerVod(stalkerVodItems.first())
                                    else -> onSelectTab(TopNavTab.STALKER_VOD)
                                }
                            }
                        )
                        FavoriteHeroCircleButton(
                            isFavorite = if (featuredChannel != null) isFeaturedFav else fallbackFav,
                            onClick = {
                                if (featuredChannel != null) {
                                    onToggleFavoriteLive(featuredChannel)
                                } else {
                                    fallbackFav = !fallbackFav
                                }
                            }
                        )
                    }
                }
            }

            // 3. Horizontal Channel Swimlanes (LazyColumn of LazyRows)
            itemsIndexed(swimlanes, key = { _, lane -> lane.key }) { _, lane ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = lane.title,
                        color = TvTextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = horizontalMargin)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = horizontalMargin),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(lane.cards, key = { _, c -> c.key }) { _, card ->
                            ChannelSwimlaneCard(
                                card = card,
                                width = cardWidth
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchLiveHeroButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.08f else 1.0f,
        animationSpec = spring(stiffness = 460f),
        label = "watchLiveScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (focused) Color.White else TvCyanAccent,
        animationSpec = tween(140),
        label = "watchLiveBg"
    )
    val borderColor = if (focused) Color.White else TvCyanAccent.copy(alpha = 0.7f)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(50.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(
                width = if (focused) 3.dp else 1.5.dp,
                color = if (focused) TvCyanAccent else borderColor,
                shape = RoundedCornerShape(50)
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 26.dp)
            .testTag("hero_watch_live_button")
    ) {
        Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = null,
            tint = TvObsidian,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            color = TvObsidian,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

@Composable
private fun FavoriteHeroCircleButton(
    isFavorite: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.08f else 1.0f,
        animationSpec = spring(stiffness = 460f),
        label = "favHeroScale"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(50.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(
                when {
                    focused -> Color.White.copy(alpha = 0.25f)
                    isFavorite -> TvOrangeAccent.copy(alpha = 0.24f)
                    else -> Color.Black.copy(alpha = 0.45f)
                }
            )
            .border(
                width = if (focused) 2.5.dp else 1.5.dp,
                color = when {
                    focused -> TvCyanAccent
                    isFavorite -> TvOrangeAccent
                    else -> Color.White.copy(alpha = 0.55f)
                },
                shape = CircleShape
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .testTag("hero_favorite_button")
    ) {
        Icon(
            imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
            contentDescription = "Favorite channel",
            tint = if (isFavorite) TvOrangeAccent else Color.White,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun ChannelSwimlaneCard(
    card: ChannelCardUi,
    width: Dp
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.06f else 1.0f,
        animationSpec = spring(stiffness = 440f),
        label = "channelCardScale"
    )
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = Modifier
            .width(width)
            .aspectRatio(16f / 10f) // exact 16:10 aspect ratio per spec
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(TvSurfaceElevated)
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) TvCyanAccent else TvCardBorder,
                shape = shape
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = card.onClick)
            .testTag("channel_card_${card.key}")
    ) {
        // Dark ambient surface or artwork backdrop
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(
                            card.badgeStart.copy(alpha = 0.16f),
                            TvSurface,
                            Color(0xFF090F1B)
                        )
                    )
                )
        )

        // Centered channel badge / logo
        if (!card.logoUrl.isNullOrBlank()) {
            AsyncImage(
                model = card.logoUrl,
                contentDescription = card.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.5f to Color.Black.copy(alpha = 0.18f),
                            1.0f to Color.Black.copy(alpha = 0.88f)
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 12.dp)
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(card.badgeStart, card.badgeEnd)))
                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = card.badgeText,
                    color = Color.White,
                    fontSize = 11.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
            }
        }

        // Top-right channel number badge ("1", "2", ...)
        Surface(
            color = Color.Black.copy(alpha = 0.70f),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.32f)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
        ) {
            Text(
                text = card.number,
                color = TvTextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }

        // Bottom-left channel title ("Zee TV SD", etc.)
        Text(
            text = card.title,
            color = TvTextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

private fun shortBadgeText(raw: String): String {
    val words = raw.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "TV"
        words.size == 1 -> words.first().take(5).uppercase()
        else -> (words[0].take(4) + "\n" + words[1].take(4)).uppercase()
    }
}
