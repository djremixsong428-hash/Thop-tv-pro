package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.local.DevicePerformanceProfile
import com.example.data.model.ContentType
import com.example.data.model.HeroBannerItem
import com.example.data.model.LibraryItem
import com.example.data.model.LiveChannel
import com.example.data.model.MovieItem
import com.example.data.model.SeriesItem
import com.example.data.repository.CatalogSnapshot
import com.example.data.repository.XtreamRepository
import com.example.data.update.UpdateCheckState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.ReleaseSummaryCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TvActionButton
import com.example.ui.components.contentTypeIcon
import com.example.ui.theme.TvCrimson
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import kotlinx.coroutines.delay

private val HeroFallbackBrush = Brush.linearGradient(
    listOf(Color(0xFF1D0A14), Color(0xFF0A0A10), Color(0xFF220B17))
)
private val HeroBottomScrimBrush = Brush.verticalGradient(
    0.0f to Color.Transparent,
    0.55f to TvObsidian.copy(alpha = 0.82f),
    1.0f to TvObsidian
)
private val HeroBadgeShape = RoundedCornerShape(6.dp)
private val HeroBadgeBorder = Color.White.copy(alpha = 0.28f)
private val HeroBadgeGlassBg = Color(0xAA0C0C12)

@Composable
fun HomeScreen(
    snapshot: CatalogSnapshot,
    heroItems: List<HeroBannerItem>,
    continueWatching: List<LibraryItem>,
    recentHistory: List<LibraryItem>,
    favorites: List<LibraryItem>,
    favoriteKeys: Set<String>,
    onPlayHero: (HeroBannerItem) -> Unit,
    onHeroInfo: (HeroBannerItem) -> Unit,
    onOpenMovie: (MovieItem) -> Unit,
    onOpenSeries: (SeriesItem) -> Unit,
    onPlayLive: (LiveChannel, List<LiveChannel>) -> Unit,
    onOpenLibraryItem: (LibraryItem) -> Unit,
    onToggleFavorite: (id: String, type: ContentType, title: String, subtitle: String, imageUrl: String?, ext: String, catId: String) -> Unit,
    onOpenSeriesChannel: ((String) -> Unit)? = null,
    precomputedChannelGroups: List<SerialChannelGroup>? = null,
    precomputedTmkocSeries: List<SeriesItem>? = null,
    precomputedSabLiveChannels: List<LiveChannel>? = null,
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null,
    isScreenActive: Boolean = true,
    updateState: UpdateCheckState = UpdateCheckState.NotConfigured,
    connectedGitHubRepo: String = "",
    isUpdateConfigured: Boolean = false,
    onDownloadApk: () -> Unit = {},
    onCheckUpdates: () -> Unit = {},
    onOpenGitHubSettings: () -> Unit = {},
    onCopyDownloadLink: (String) -> Unit = {},
    onOpenDownloadLink: (String) -> Unit = {}
) {
    val listState = rememberLazyListState()

    val tmkocSeries = precomputedTmkocSeries ?: remember(snapshot.series) {
        snapshot.series.filter {
            com.example.data.remote.HindiMarathiFilter.isTmkoc(it.name, it.categoryName, it.genre)
        }
    }
    val sabLiveChannels = precomputedSabLiveChannels ?: remember(snapshot.liveChannels) {
        snapshot.liveChannels.filter {
            com.example.data.remote.HindiMarathiFilter.isTmkoc(it.name, it.categoryName)
        }
    }
    val serialChannelGroups = precomputedChannelGroups ?: remember(snapshot.series, snapshot.liveChannels) {
        SerialChannelCatalog.buildChannelGroups(snapshot.series, snapshot.liveChannels)
    }
    val rowLimit = DevicePerformanceProfile.homeRowItemLimit
    val latestSerials = remember(snapshot.series, rowLimit) { snapshot.series.take(rowLimit) }
    val latestMovies = remember(snapshot.movies, rowLimit) { snapshot.movies.take(rowLimit) }
    val topLive = remember(snapshot.liveChannels, rowLimit) { snapshot.liveChannels.take(rowLimit) }
    val topSeries = remember(snapshot.series, rowLimit) { snapshot.series.take(rowLimit) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
    ) {
        val isCompactHeight = maxHeight < 460.dp
        val responsiveHeroHeight = if (isCompactHeight) {
            (maxHeight * 0.54f).coerceIn(198.dp, 236.dp)
        } else {
            (maxHeight * 0.58f).coerceIn(248.dp, 340.dp)
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 36.dp)
        ) {
            // Featured Hero Banner isolated in its own composable so slide changes never recompose the rows below
            if (heroItems.isNotEmpty()) {
                item(key = "hero_banner", contentType = "hero") {
                    HeroBannerCarousel(
                        heroItems = heroItems,
                        listState = listState,
                        isScreenActive = isScreenActive,
                        heroHeight = responsiveHeroHeight,
                        isCompactHeight = isCompactHeight,
                        onPlayHero = onPlayHero,
                        onHeroInfo = onHeroInfo,
                        playFocusRequester = firstContentFocusRequester,
                        upFocusRequester = topNavFocusRequester,
                        showDownloadApkButton = updateState is UpdateCheckState.Available || updateState is UpdateCheckState.ReadyToInstall,
                        onDownloadApkClick = onDownloadApk
                    )
                }
            } else {
                item(key = "hero_spacer", contentType = "spacer") {
                    Spacer(modifier = Modifier.height(74.dp))
                }
            }

        // Continue Watching row
        if (continueWatching.isNotEmpty()) {
            item(key = "continue_watching_row", contentType = "row") {
                Spacer(modifier = Modifier.height(14.dp))
                SectionHeader(
                    title = stringResource(R.string.section_continue_watching),
                    trailingText = "${continueWatching.size} in progress",
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(continueWatching, key = { "cw_${it.contentType.key}_${it.id}" }, contentType = { "cw_card" }) { item ->
                        MediaPosterCard(
                            title = item.title,
                            subtitle = item.subtitle,
                            imageUrl = item.imageUrl,
                            badgeText = if (item.contentType == ContentType.EPISODE) "S${item.seasonNumber}E${item.episodeNumber}" else "RESUME",
                            progressFraction = item.progressFraction,
                            cardWidth = 212.dp,
                            fallbackIcon = contentTypeIcon(item.contentType),
                            testTag = "continue_watching_card",
                            onClick = { onOpenLibraryItem(item) }
                        )
                    }
                }
            }
        }

        // Dedicated Taarak Mehta Ka Ooltah Chashmah & Sony SAB spotlight row (real provider items only)
        if (tmkocSeries.isNotEmpty() || sabLiveChannels.isNotEmpty()) {
            item(key = "tmkoc_spotlight_row", contentType = "row") {
                Spacer(modifier = Modifier.height(18.dp))
                SectionHeader(
                    title = stringResource(R.string.section_tmkoc),
                    trailingText = "TMKOC • SAB",
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(tmkocSeries, key = { "tmkoc_s_${it.seriesId}" }, contentType = { "landscape_card" }) { series ->
                        val favKey = XtreamRepository.compositeKey(ContentType.SERIES, series.seriesId)
                        MediaPosterCard(
                            title = series.name,
                            subtitle = series.genre.ifBlank { series.categoryName },
                            imageUrl = series.backdropUrl ?: series.coverUrl,
                            badgeText = "TMKOC",
                            cardWidth = 224.dp,
                            aspectRatio = 16f / 9f,
                            fallbackIcon = Icons.Filled.Tv,
                            isFavorite = favKey in favoriteKeys,
                            onFavoriteClick = {
                                onToggleFavorite(
                                    series.seriesId, ContentType.SERIES, series.name,
                                    series.categoryName, series.coverUrl, "mp4", series.categoryId
                                )
                            },
                            testTag = "home_tmkoc_series_card",
                            onClick = { onOpenSeries(series) }
                        )
                    }
                    items(sabLiveChannels, key = { "tmkoc_l_${it.streamId}" }, contentType = { "landscape_card" }) { channel ->
                        val favKey = XtreamRepository.compositeKey(ContentType.LIVE, channel.streamId)
                        MediaPosterCard(
                            title = channel.name,
                            subtitle = channel.categoryName,
                            imageUrl = channel.iconUrl,
                            badgeText = "LIVE",
                            isLive = true,
                            cardWidth = 204.dp,
                            aspectRatio = 16f / 9f,
                            fallbackIcon = Icons.Filled.LiveTv,
                            isFavorite = favKey in favoriteKeys,
                            onFavoriteClick = {
                                onToggleFavorite(
                                    channel.streamId, ContentType.LIVE, channel.name,
                                    channel.categoryName, channel.iconUrl, "m3u8", channel.categoryId
                                )
                            },
                            testTag = "home_tmkoc_live_card",
                            onClick = { onPlayLive(channel, snapshot.liveChannels) }
                        )
                    }
                }
            }
        }

        // Popular Channels (Hindi & Marathi serial network boxes — open Shows inside that channel)
        if (serialChannelGroups.isNotEmpty() && onOpenSeriesChannel != null) {
            item(key = "popular_channels_row", contentType = "row") {
                Spacer(modifier = Modifier.height(18.dp))
                SectionHeader(
                    title = stringResource(R.string.section_popular_channels),
                    trailingText = "${serialChannelGroups.size} Channels",
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(serialChannelGroups, key = { "ch_box_${it.brand.id}" }, contentType = { "channel_box" }) { group ->
                        SerialChannelBoxCard(
                            group = group,
                            cardWidth = 196.dp,
                            testTag = "home_channel_box_${group.brand.id}",
                            onClick = { onOpenSeriesChannel(group.brand.id) }
                        )
                    }
                }
            }
        }

        // Latest Serials row — pre-sorted on background thread for instant zero-jank display
        if (latestSerials.isNotEmpty()) {
            item(key = "latest_serials_row", contentType = "row") {
                Spacer(modifier = Modifier.height(18.dp))
                SectionHeader(
                    title = stringResource(R.string.section_latest_serials),
                    trailingText = "${snapshot.series.size} Serials",
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(latestSerials, key = { "ls_${it.seriesId}" }, contentType = { "landscape_card" }) { series ->
                        val favKey = XtreamRepository.compositeKey(ContentType.SERIES, series.seriesId)
                        MediaPosterCard(
                            title = series.name,
                            subtitle = series.genre.ifBlank { series.categoryName },
                            imageUrl = series.backdropUrl ?: series.coverUrl,
                            badgeText = series.rating.takeIf { it.isNotBlank() }?.let { "★ $it" } ?: "NEW",
                            cardWidth = 212.dp,
                            aspectRatio = 16f / 9f,
                            fallbackIcon = Icons.Filled.Tv,
                            isFavorite = favKey in favoriteKeys,
                            onFavoriteClick = {
                                onToggleFavorite(
                                    series.seriesId, ContentType.SERIES, series.name,
                                    series.categoryName, series.coverUrl, "mp4", series.categoryId
                                )
                            },
                            testTag = "home_latest_serial_card",
                            onClick = { onOpenSeries(series) }
                        )
                    }
                }
            }
        }

        // What's New (Latest Movies) — pre-sorted on background thread
        if (latestMovies.isNotEmpty()) {
            item(key = "movies_row", contentType = "row") {
                Spacer(modifier = Modifier.height(22.dp))
                SectionHeader(
                    title = stringResource(R.string.section_whats_new),
                    trailingText = "${snapshot.movies.size} Movies",
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(latestMovies, key = { "m_${it.streamId}" }, contentType = { "landscape_card" }) { movie ->
                        val favKey = XtreamRepository.compositeKey(ContentType.MOVIE, movie.streamId)
                        MediaPosterCard(
                            title = movie.name,
                            subtitle = movie.categoryName,
                            imageUrl = movie.backdropUrl ?: movie.posterUrl,
                            badgeText = movie.rating?.let { "★ $it" },
                            cardWidth = 210.dp,
                            aspectRatio = 16f / 9f,
                            fallbackIcon = Icons.Filled.Movie,
                            isFavorite = favKey in favoriteKeys,
                            onFavoriteClick = {
                                onToggleFavorite(
                                    movie.streamId, ContentType.MOVIE, movie.name,
                                    movie.categoryName, movie.posterUrl, movie.containerExtension, movie.categoryId
                                )
                            },
                            testTag = "home_movie_card",
                            onClick = { onOpenMovie(movie) }
                        )
                    }
                }
            }
        }

        // Live TV Channels row
        if (topLive.isNotEmpty()) {
            item(key = "live_row", contentType = "row") {
                Spacer(modifier = Modifier.height(22.dp))
                SectionHeader(
                    title = stringResource(R.string.section_live_channels),
                    trailingText = "${snapshot.liveChannels.size} Channels",
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(topLive, key = { "l_${it.streamId}" }, contentType = { "landscape_card" }) { channel ->
                        val favKey = XtreamRepository.compositeKey(ContentType.LIVE, channel.streamId)
                        MediaPosterCard(
                            title = channel.name,
                            subtitle = channel.categoryName,
                            imageUrl = channel.iconUrl,
                            badgeText = "LIVE",
                            isLive = true,
                            cardWidth = 196.dp,
                            aspectRatio = 16f / 9f,
                            fallbackIcon = Icons.Filled.LiveTv,
                            isFavorite = favKey in favoriteKeys,
                            onFavoriteClick = {
                                onToggleFavorite(
                                    channel.streamId, ContentType.LIVE, channel.name,
                                    channel.categoryName, channel.iconUrl, "m3u8", channel.categoryId
                                )
                            },
                            testTag = "home_live_card",
                            onClick = { onPlayLive(channel, snapshot.liveChannels) }
                        )
                    }
                }
            }
        }

        // Popular Shows & Series row (vertical poster showcase)
        if (topSeries.isNotEmpty()) {
            item(key = "series_row", contentType = "row") {
                Spacer(modifier = Modifier.height(22.dp))
                SectionHeader(
                    title = stringResource(R.string.section_popular_series),
                    trailingText = "${snapshot.series.size} Series",
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(topSeries, key = { "s_${it.seriesId}" }, contentType = { "portrait_card" }) { series ->
                        val favKey = XtreamRepository.compositeKey(ContentType.SERIES, series.seriesId)
                        MediaPosterCard(
                            title = series.name,
                            subtitle = series.genre.ifBlank { series.categoryName },
                            imageUrl = series.coverUrl ?: series.backdropUrl,
                            badgeText = series.rating.takeIf { it.isNotBlank() }?.let { "★ $it" },
                            cardWidth = 160.dp,
                            aspectRatio = 2f / 3f,
                            fallbackIcon = Icons.Filled.Tv,
                            isFavorite = favKey in favoriteKeys,
                            onFavoriteClick = {
                                onToggleFavorite(
                                    series.seriesId, ContentType.SERIES, series.name,
                                    series.categoryName, series.coverUrl, "mp4", series.categoryId
                                )
                            },
                            testTag = "home_series_card",
                            onClick = { onOpenSeries(series) }
                        )
                    }
                }
            }
        }

        // Favorites quick row
        if (favorites.isNotEmpty()) {
            item(key = "favorites_row", contentType = "row") {
                Spacer(modifier = Modifier.height(22.dp))
                SectionHeader(
                    title = stringResource(R.string.section_favorites),
                    trailingText = "${favorites.size} saved",
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(favorites.take(minOf(18, rowLimit)), key = { "fav_${it.contentType.key}_${it.id}" }, contentType = { "landscape_card" }) { item ->
                        MediaPosterCard(
                            title = item.title,
                            subtitle = item.subtitle,
                            imageUrl = item.imageUrl,
                            badgeText = item.contentType.name.replace('_', ' '),
                            isLive = item.contentType == ContentType.LIVE,
                            cardWidth = 196.dp,
                            fallbackIcon = contentTypeIcon(item.contentType),
                            testTag = "home_favorite_card",
                            onClick = { onOpenLibraryItem(item) }
                        )
                    }
                }
            }
        }

        // Recently Watched row
        if (recentHistory.isNotEmpty()) {
            item(key = "recent_row", contentType = "row") {
                Spacer(modifier = Modifier.height(22.dp))
                SectionHeader(
                    title = stringResource(R.string.section_recently_watched),
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(recentHistory.take(minOf(15, rowLimit)), key = { "rec_${it.contentType.key}_${it.id}" }, contentType = { "landscape_card" }) { item ->
                        MediaPosterCard(
                            title = item.title,
                            subtitle = item.subtitle,
                            imageUrl = item.imageUrl,
                            progressFraction = if (item.progressFraction > 0f) item.progressFraction else null,
                            cardWidth = 196.dp,
                            fallbackIcon = contentTypeIcon(item.contentType),
                            testTag = "home_recent_card",
                            onClick = { onOpenLibraryItem(item) }
                        )
                    }
                }
            }
        }

        if (snapshot.liveChannels.isEmpty() && snapshot.movies.isEmpty() && snapshot.series.isEmpty()) {
            item(key = "empty_catalog") {
                EmptyStatePanel(
                    title = stringResource(R.string.empty_category_title),
                    subtitle = stringResource(R.string.empty_category_body)
                )
            }
        }

        item(key = "home_release_section", contentType = "release") {
            Spacer(modifier = Modifier.height(24.dp))
            Box(modifier = Modifier.padding(horizontal = 24.dp)) {
                ReleaseSummaryCard(
                    updateState = updateState,
                    connectedGitHubRepo = connectedGitHubRepo,
                    isConfigured = isUpdateConfigured,
                    onDownloadApk = onDownloadApk,
                    onCheckUpdates = onCheckUpdates,
                    onOpenGitHubSettings = onOpenGitHubSettings,
                    onCopyDownloadLink = onCopyDownloadLink,
                    onOpenDownloadLink = onOpenDownloadLink,
                    testTagPrefix = "home_release"
                )
            }
        }
        }
    }
}

@Composable
private fun HeroBannerCarousel(
    heroItems: List<HeroBannerItem>,
    listState: LazyListState,
    isScreenActive: Boolean,
    heroHeight: Dp,
    isCompactHeight: Boolean,
    onPlayHero: (HeroBannerItem) -> Unit,
    onHeroInfo: (HeroBannerItem) -> Unit,
    playFocusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
    showDownloadApkButton: Boolean = false,
    onDownloadApkClick: () -> Unit = {}
) {
    var activeHeroIndex by remember(heroItems) { mutableIntStateOf(0) }

    LaunchedEffect(heroItems.size, isScreenActive, listState) {
        // Skip auto-rotation on constrained phones/TV sticks and pause while scrolling
        if (isScreenActive && heroItems.size > 1 && !DevicePerformanceProfile.isConstrainedDevice) {
            while (true) {
                delay(7500L)
                if (!listState.isScrollInProgress) {
                    activeHeroIndex = (activeHeroIndex + 1) % heroItems.size
                }
            }
        }
    }

    val safeIndex = activeHeroIndex.coerceIn(0, heroItems.lastIndex)
    val hero = heroItems[safeIndex]
    HeroBannerSection(
        hero = hero,
        heroHeight = heroHeight,
        isCompactHeight = isCompactHeight,
        totalDots = heroItems.size,
        activeDotIndex = safeIndex,
        onDotClick = { activeHeroIndex = it },
        onPlayClick = { onPlayHero(hero) },
        onInfoClick = { onHeroInfo(hero) },
        playFocusRequester = playFocusRequester,
        upFocusRequester = upFocusRequester,
        showDownloadApkButton = showDownloadApkButton,
        onDownloadApkClick = onDownloadApkClick
    )
}

@Composable
private fun HeroBannerSection(
    hero: HeroBannerItem,
    heroHeight: Dp,
    isCompactHeight: Boolean,
    totalDots: Int,
    activeDotIndex: Int,
    onDotClick: (Int) -> Unit,
    onPlayClick: () -> Unit,
    onInfoClick: () -> Unit,
    playFocusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
    showDownloadApkButton: Boolean = false,
    onDownloadApkClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val heroFilterQuality = if (DevicePerformanceProfile.isConstrainedDevice) FilterQuality.Low else FilterQuality.Medium
    val heroRequest = remember(context, hero.imageUrl) {
        hero.imageUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(DevicePerformanceProfile.heroBannerWidthPx, DevicePerformanceProfile.heroBannerHeightPx)
                .precision(Precision.INEXACT)
                .allowHardware(true)
                .allowRgb565(true)
                .crossfade(false)
                .build()
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(TvObsidian)
            .statusBarsPadding()
    ) {
        // Reserve exact clearance for the top nav bar so neither the hero title nor thumbnail is ever covered
        Spacer(modifier = Modifier.height(54.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heroHeight)
                .background(HeroFallbackBrush)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Left side: crisp hero metadata & CTA buttons on clean obsidian gradient
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 500.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(HeroBadgeShape)
                                .background(if (hero.isLive) TvCrimson else HeroBadgeGlassBg)
                                .border(0.75.dp, HeroBadgeBorder, HeroBadgeShape)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (hero.isLive) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                            Text(
                                text = hero.ratingBadge,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = TvTextPrimary
                            )
                        }
                        Text(
                            text = hero.metadataLine,
                            style = if (isCompactHeight) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
                            color = TvTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 6.dp else 10.dp))

                    Text(
                        text = hero.title,
                        style = if (isCompactHeight) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = TvTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 4.dp else 8.dp))

                    Text(
                        text = hero.subtitle,
                        style = if (isCompactHeight) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                        color = TvTextSecondary,
                        maxLines = if (isCompactHeight) 1 else 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 10.dp else 16.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TvActionButton(
                            label = if (hero.isLive) stringResource(R.string.action_watch_live) else stringResource(R.string.action_play),
                            icon = Icons.Filled.PlayArrow,
                            isPrimary = true,
                            onClick = onPlayClick,
                            modifier = Modifier
                                .widthIn(min = 136.dp)
                                .then(if (playFocusRequester != null) Modifier.focusRequester(playFocusRequester) else Modifier)
                                .focusProperties {
                                    if (upFocusRequester != null) up = upFocusRequester
                                },
                            testTag = "hero_play_button"
                        )
                        if (!hero.isLive) {
                            TvActionButton(
                                label = stringResource(R.string.action_more_info),
                                icon = Icons.Filled.Info,
                                isPrimary = false,
                                onClick = onInfoClick,
                                modifier = Modifier.focusProperties {
                                    if (upFocusRequester != null) up = upFocusRequester
                                },
                                testTag = "hero_info_button"
                            )
                        }
                        if (showDownloadApkButton) {
                            TvActionButton(
                                label = stringResource(R.string.update_download_apk_button),
                                icon = Icons.Filled.Download,
                                isPrimary = false,
                                onClick = onDownloadApkClick,
                                modifier = Modifier.focusProperties {
                                    if (upFocusRequester != null) up = upFocusRequester
                                },
                                testTag = "home_hero_download_apk_button"
                            )
                        }
                    }

                    if (totalDots > 1) {
                        Spacer(modifier = Modifier.height(if (isCompactHeight) 8.dp else 12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(totalDots) { idx ->
                                val active = idx == activeDotIndex
                                Box(
                                    modifier = Modifier
                                        .size(if (active) 9.dp else 6.dp)
                                        .clip(CircleShape)
                                        .background(if (active) Color.White else TvTextMuted.copy(alpha = 0.6f))
                                        .focusProperties { canFocus = false }
                                        .clickable { onDotClick(idx) }
                                )
                            }
                        }
                    }
                }

                // Right side: ENTIRE serial/movie/channel thumbnail visible without cropping or overlap
                if (heroRequest != null) {
                    Box(
                        modifier = Modifier
                            .weight(if (isCompactHeight) 0.92f else 1.05f)
                            .height(heroHeight - 16.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        AsyncImage(
                            model = heroRequest,
                            contentDescription = hero.title,
                            contentScale = ContentScale.Fit,
                            filterQuality = heroFilterQuality,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                }
            }

            // Subtle bottom blend edge into the Popular Channels row
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .align(Alignment.BottomCenter)
                    .background(HeroBottomScrimBrush)
            )
        }
    }
}
