package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.DevicePerformanceProfile
import com.example.data.model.ContentType
import com.example.data.model.HeroBannerItem
import com.example.data.model.LibraryItem
import com.example.data.model.LiveChannel
import com.example.data.model.MovieItem
import com.example.data.model.SeriesItem
import com.example.data.model.TopNavTab
import com.example.data.repository.CatalogSnapshot
import com.example.data.repository.XtreamRepository
import com.example.data.update.UpdateCheckState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.ReleaseSummaryCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TvSpotlightBackdrop
import com.example.ui.components.TvSpotlightHero
import com.example.ui.components.contentTypeIcon
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvTextPrimary

private sealed interface RecentShowcaseItem {
    val stableKey: String
    data class MovieEntry(val movie: MovieItem) : RecentShowcaseItem {
        override val stableKey: String = "rec_m_${movie.streamId}"
    }
    data class SeriesEntry(val series: SeriesItem) : RecentShowcaseItem {
        override val stableKey: String = "rec_s_${series.seriesId}"
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
    onSelectTab: ((TopNavTab) -> Unit)? = null,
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
    val rowLimit = DevicePerformanceProfile.homeRowItemLimit
    val recentlyAddedLabel = stringResource(R.string.badge_recently_added)

    val trendingSeries = remember(snapshot.series, rowLimit) {
        snapshot.series.take(rowLimit)
    }
    val recentlyAddedMix = remember(snapshot.movies, snapshot.series, rowLimit) {
        buildList {
            val maxEach = minOf(rowLimit, maxOf(snapshot.movies.size, snapshot.series.size))
            for (i in 0 until maxEach) {
                if (i < snapshot.movies.size) add(RecentShowcaseItem.MovieEntry(snapshot.movies[i]))
                if (i < snapshot.series.size) add(RecentShowcaseItem.SeriesEntry(snapshot.series[i]))
                if (size >= rowLimit) break
            }
        }
    }
    val comedyOrFeaturedMovies = remember(snapshot.movies, rowLimit) {
        val comedy = snapshot.movies.filter {
            it.categoryName.contains("comedy", ignoreCase = true) ||
                it.name.contains("comedy", ignoreCase = true) ||
                it.name.contains("dhamaal", ignoreCase = true) ||
                it.name.contains("golmaal", ignoreCase = true) ||
                it.name.contains("housefull", ignoreCase = true) ||
                it.name.contains("hera pheri", ignoreCase = true)
        }
        val useComedy = comedy.size >= 3
        useComedy to (if (useComedy) comedy.take(rowLimit) else snapshot.movies.drop(4).ifEmpty { snapshot.movies }.take(rowLimit))
    }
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
    val topLive = remember(snapshot.liveChannels, rowLimit) { snapshot.liveChannels.take(rowLimit) }

    val recentlyWatchedChannels = remember(recentHistory, snapshot.liveChannels) {
        val byId = snapshot.liveChannels.associateBy { it.streamId }
        val fromHistory = recentHistory
            .filter { it.contentType == ContentType.LIVE }
            .mapNotNull { byId[it.id] }
            .distinctBy { it.streamId }
            .take(minOf(10, rowLimit))
        if (fromHistory.isNotEmpty()) fromHistory else snapshot.liveChannels.take(1)
    }
    val liveCategorySections = remember(snapshot.liveChannels, snapshot.liveCategories) {
        buildLiveCategorySections(snapshot.liveChannels, snapshot.liveCategories)
    }
    val featuredChannel = recentlyWatchedChannels.firstOrNull() ?: snapshot.liveChannels.firstOrNull()
    val featuredHero = heroItems.firstOrNull()
    val useLiveHero = featuredChannel != null
    val heroTitle = featuredChannel?.name ?: featuredHero?.title ?: stringResource(R.string.app_name)
    val heroLogoUrl = if (useLiveHero) featuredChannel?.iconUrl else featuredHero?.imageUrl
    val heroFavKey = if (useLiveHero && featuredChannel != null) {
        XtreamRepository.compositeKey(ContentType.LIVE, featuredChannel.streamId)
    } else if (featuredHero != null) {
        XtreamRepository.compositeKey(featuredHero.contentType, featuredHero.id)
    } else {
        ""
    }
    val isHeroFav = heroFavKey.isNotEmpty() && heroFavKey in favoriteKeys

    val recentRowFocusRequester = remember { FocusRequester() }
    val moviesRowFocusRequester = remember { FocusRequester() }
    val seeAllLabel = stringResource(R.string.action_see_all)
    val watchLiveLabel = stringResource(R.string.action_watch_live)
    val watchNowLabel = stringResource(R.string.action_watch_now)
    val moviesFeatured = remember(snapshot.movies, rowLimit) {
        snapshot.movies.take(rowLimit)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
    ) {
        // Full-screen mountain & lake atmospheric backdrop spanning hero and channel rows
        TvSpotlightBackdrop()

        val startPadding = 42.dp
        val cardSpacing = 12.dp
        val heroHeight = (maxHeight * 0.49f).coerceIn(220.dp, 354.dp)
        val liveCardWidth = ((maxWidth - startPadding - cardSpacing * 4) / 4.35f).coerceIn(190.dp, 260.dp)
        val cardWidth = ((maxWidth - 48.dp - 50.dp) / 5.65f).coerceIn(136.dp, 212.dp)

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Minimalist left-aligned hero spotlight matching the exact reference screenshot
            if (useLiveHero || featuredHero != null) {
                item(key = "home_hero_banner", contentType = "hero") {
                    TvSpotlightHero(
                        title = heroTitle,
                        logoUrl = heroLogoUrl,
                        buttonLabel = if (useLiveHero || featuredHero?.isLive == true) watchLiveLabel else watchNowLabel,
                        isFavorite = isHeroFav,
                        onWatchClick = {
                            if (featuredChannel != null) {
                                onPlayLive(featuredChannel, snapshot.liveChannels)
                            } else if (featuredHero != null) {
                                onPlayHero(featuredHero)
                            }
                        },
                        onFavoriteClick = {
                            if (featuredChannel != null) {
                                onToggleFavorite(
                                    featuredChannel.streamId,
                                    ContentType.LIVE,
                                    featuredChannel.name,
                                    featuredChannel.categoryName,
                                    featuredChannel.iconUrl,
                                    "m3u8",
                                    featuredChannel.categoryId
                                )
                            } else if (featuredHero != null) {
                                onToggleFavorite(
                                    featuredHero.id,
                                    featuredHero.contentType,
                                    featuredHero.title,
                                    featuredHero.metadataLine,
                                    featuredHero.imageUrl,
                                    "mp4",
                                    featuredHero.categoryId
                                )
                            }
                        },
                        height = heroHeight,
                        startPadding = startPadding,
                        firstContentFocusRequester = firstContentFocusRequester,
                        topNavFocusRequester = topNavFocusRequester,
                        downFocusRequester = if (recentlyWatchedChannels.isNotEmpty()) {
                            recentRowFocusRequester
                        } else {
                            moviesRowFocusRequester
                        }
                    )
                }
            } else {
                item(key = "home_hero_spacer") {
                    Spacer(
                        modifier = Modifier
                            .statusBarsPadding()
                            .height(68.dp)
                    )
                }
            }

            // Row 1: Recently Watched Channels (matches reference screenshot placement & card style)
            if (recentlyWatchedChannels.isNotEmpty()) {
                item(key = "home_recent_channels_row", contentType = "live_category_row") {
                    androidx.compose.foundation.layout.Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.section_recently_watched_channels),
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
                                items = recentlyWatchedChannels,
                                key = { _, ch -> "rwc_${ch.streamId}" },
                                contentType = { _, _ -> "live_channel_card" }
                            ) { index, channel ->
                                val isFav = XtreamRepository.compositeKey(ContentType.LIVE, channel.streamId) in favoriteKeys
                                Box(
                                    modifier = if (index == 0) Modifier.focusRequester(recentRowFocusRequester) else Modifier
                                ) {
                                    LiveCategoryChannelCard(
                                        channel = channel,
                                        cardWidth = liveCardWidth,
                                        isFavorite = isFav,
                                        onClick = { onPlayLive(channel, snapshot.liveChannels) },
                                        onFavoriteClick = {
                                            onToggleFavorite(
                                                channel.streamId,
                                                ContentType.LIVE,
                                                channel.name,
                                                channel.categoryName,
                                                channel.iconUrl,
                                                "m3u8",
                                                channel.categoryId
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Live TV Category rows right below (top row peeks cleanly at the bottom edge of 720p)
            if (liveCategorySections.isNotEmpty()) {
                items(
                    items = liveCategorySections.take(3),
                    key = { "home_${it.key}" },
                    contentType = { "live_category_row" }
                ) { section ->
                    LiveCategoryRow(
                        section = section,
                        cardWidth = liveCardWidth,
                        startPadding = startPadding,
                        cardSpacing = cardSpacing,
                        allFilteredChannels = snapshot.liveChannels,
                        favoriteKeys = favoriteKeys,
                        onPlayChannel = onPlayLive,
                        onToggleFavorite = { channel ->
                            onToggleFavorite(
                                channel.streamId,
                                ContentType.LIVE,
                                channel.name,
                                channel.categoryName,
                                channel.iconUrl,
                                "m3u8",
                                channel.categoryId
                            )
                        }
                    )
                }
            }

            // Movies row (preserved below the channel rows)
            if (moviesFeatured.isNotEmpty()) {
                item(key = "home_movies_primary_row", contentType = "row") {
                    SectionHeader(
                        title = stringResource(R.string.nav_movies),
                        icon = Icons.Filled.Movie,
                        trailingText = seeAllLabel,
                        onSeeAllClick = if (onSelectTab != null) {
                            { onSelectTab(TopNavTab.MOVIES) }
                        } else null,
                        seeAllTestTag = "home_movies_see_all",
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(
                            items = moviesFeatured,
                            key = { _, m -> "hm_${m.streamId}" },
                            contentType = { _, _ -> "widescreen_card" }
                        ) { index, movie ->
                            val favKey = XtreamRepository.compositeKey(ContentType.MOVIE, movie.streamId)
                            val focusMod = if (index == 0) {
                                Modifier
                                    .focusRequester(moviesRowFocusRequester)
                                    .then(
                                        if (heroItems.isEmpty() && firstContentFocusRequester != null) {
                                            Modifier.focusRequester(firstContentFocusRequester)
                                        } else Modifier
                                    )
                            } else Modifier
                            Box(modifier = focusMod) {
                                MediaPosterCard(
                                    title = movie.name,
                                    subtitle = null,
                                    imageUrl = movie.backdropUrl ?: movie.posterUrl,
                                    cardWidth = cardWidth,
                                    aspectRatio = 16f / 9f,
                                    fallbackIcon = Icons.Filled.Movie,
                                    isFavorite = favKey in favoriteKeys,
                                    showSubtitleBelow = false,
                                    showFavoriteOnlyWhenFocused = true,
                                    cornerRadius = 10.dp,
                                    onFavoriteClick = {
                                        onToggleFavorite(
                                            movie.streamId, ContentType.MOVIE, movie.name,
                                            movie.categoryName, movie.posterUrl, movie.containerExtension, movie.categoryId
                                        )
                                    },
                                    testTag = "home_primary_movie_card",
                                    onClick = { onOpenMovie(movie) }
                                )
                            }
                        }
                    }
                }
            }

            // Row 2: TV Serials (visible right below Movies)
            if (trendingSeries.isNotEmpty()) {
                item(key = "trending_series_row", contentType = "row") {
                    SectionHeader(
                        title = stringResource(R.string.nav_tv_serials),
                        icon = Icons.Filled.Tv,
                        trailingText = seeAllLabel,
                        onSeeAllClick = if (onSelectTab != null) {
                            { onSelectTab(TopNavTab.SHOWS) }
                        } else null,
                        seeAllTestTag = "home_serials_see_all",
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(
                            items = trendingSeries,
                            key = { _, s -> "ts_${s.seriesId}" },
                            contentType = { _, _ -> "widescreen_card" }
                        ) { index, series ->
                            val favKey = XtreamRepository.compositeKey(ContentType.SERIES, series.seriesId)
                            val focusMod = if (index == 0 && onSelectTab == null) {
                                Modifier
                                    .then(
                                        if (firstContentFocusRequester != null) {
                                            Modifier.focusRequester(firstContentFocusRequester)
                                        } else Modifier
                                    )
                                    .focusProperties {
                                        if (topNavFocusRequester != null) up = topNavFocusRequester
                                    }
                            } else {
                                Modifier.focusProperties {
                                    if (topNavFocusRequester != null) up = topNavFocusRequester
                                }
                            }
                            Box(modifier = focusMod) {
                                MediaPosterCard(
                                    title = series.name,
                                    subtitle = null,
                                    imageUrl = series.backdropUrl ?: series.coverUrl,
                                    cardWidth = cardWidth,
                                    aspectRatio = 16f / 9f,
                                    fallbackIcon = Icons.Filled.Tv,
                                    isFavorite = favKey in favoriteKeys,
                                    showSubtitleBelow = false,
                                    showFavoriteOnlyWhenFocused = true,
                                    cornerRadius = 10.dp,
                                    onFavoriteClick = {
                                        onToggleFavorite(
                                            series.seriesId, ContentType.SERIES, series.name,
                                            series.categoryName, series.coverUrl, "mp4", series.categoryId
                                        )
                                    },
                                    testTag = "home_trending_series_card",
                                    onClick = { onOpenSeries(series) }
                                )
                            }
                        }
                    }
                }
            }

            // Row 2: Recently Added (clean mixed Movies + Series showcase)
            if (recentlyAddedMix.isNotEmpty()) {
                item(key = "recently_added_row", contentType = "row") {
                    SectionHeader(
                        title = stringResource(R.string.section_recently_added),
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = recentlyAddedMix,
                            key = { it.stableKey },
                            contentType = { "widescreen_card" }
                        ) { entry ->
                            when (entry) {
                                is RecentShowcaseItem.MovieEntry -> {
                                    val movie = entry.movie
                                    val favKey = XtreamRepository.compositeKey(ContentType.MOVIE, movie.streamId)
                                    MediaPosterCard(
                                        title = movie.name,
                                        subtitle = null,
                                        imageUrl = movie.backdropUrl ?: movie.posterUrl,
                                        cardWidth = cardWidth,
                                        aspectRatio = 16f / 9f,
                                        fallbackIcon = Icons.Filled.Movie,
                                        isFavorite = favKey in favoriteKeys,
                                        showSubtitleBelow = false,
                                        onFavoriteClick = {
                                            onToggleFavorite(
                                                movie.streamId, ContentType.MOVIE, movie.name,
                                                movie.categoryName, movie.posterUrl, movie.containerExtension, movie.categoryId
                                            )
                                        },
                                        testTag = "home_recent_movie_card",
                                        onClick = { onOpenMovie(movie) }
                                    )
                                }
                                is RecentShowcaseItem.SeriesEntry -> {
                                    val series = entry.series
                                    val favKey = XtreamRepository.compositeKey(ContentType.SERIES, series.seriesId)
                                    MediaPosterCard(
                                        title = series.name,
                                        subtitle = null,
                                        imageUrl = series.backdropUrl ?: series.coverUrl,
                                        cardWidth = cardWidth,
                                        aspectRatio = 16f / 9f,
                                        fallbackIcon = Icons.Filled.Tv,
                                        isFavorite = favKey in favoriteKeys,
                                        showSubtitleBelow = false,
                                        onFavoriteClick = {
                                            onToggleFavorite(
                                                series.seriesId, ContentType.SERIES, series.name,
                                                series.categoryName, series.coverUrl, "mp4", series.categoryId
                                            )
                                        },
                                        testTag = "home_recent_series_card",
                                        onClick = { onOpenSeries(series) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Row 3: Comedy Movies / Featured Movies with centered red "Recently added" bottom pill
            val (isComedyRow, thirdRowMovies) = comedyOrFeaturedMovies
            if (thirdRowMovies.isNotEmpty()) {
                item(key = "comedy_movies_row", contentType = "row") {
                    SectionHeader(
                        title = stringResource(
                            if (isComedyRow) R.string.section_comedy_movies else R.string.section_popular_movies
                        ),
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(
                            items = thirdRowMovies,
                            key = { _, m -> "cm_${m.streamId}" },
                            contentType = { _, _ -> "widescreen_badge_card" }
                        ) { idx, movie ->
                            val favKey = XtreamRepository.compositeKey(ContentType.MOVIE, movie.streamId)
                            MediaPosterCard(
                                title = movie.name,
                                subtitle = null,
                                imageUrl = movie.backdropUrl ?: movie.posterUrl,
                                bottomCenterBadge = if (idx % 2 == 0) recentlyAddedLabel else null,
                                cardWidth = cardWidth,
                                aspectRatio = 16f / 9f,
                                fallbackIcon = Icons.Filled.Movie,
                                isFavorite = favKey in favoriteKeys,
                                showSubtitleBelow = false,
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

            // Continue Watching row (shown only when user has in-progress playback)
            if (continueWatching.isNotEmpty()) {
                item(key = "continue_watching_row", contentType = "row") {
                    SectionHeader(
                        title = stringResource(R.string.section_continue_watching),
                        trailingText = "${continueWatching.size} in progress",
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = continueWatching,
                            key = { "cw_${it.contentType.key}_${it.id}" },
                            contentType = { "cw_card" }
                        ) { item ->
                            MediaPosterCard(
                                title = item.title,
                                subtitle = null,
                                imageUrl = item.imageUrl,
                                badgeText = if (item.contentType == ContentType.EPISODE) "S${item.seasonNumber}E${item.episodeNumber}" else "RESUME",
                                progressFraction = item.progressFraction,
                                cardWidth = cardWidth,
                                fallbackIcon = contentTypeIcon(item.contentType),
                                showSubtitleBelow = false,
                                testTag = "continue_watching_card",
                                onClick = { onOpenLibraryItem(item) }
                            )
                        }
                    }
                }
            }

            // Live TV Channels row
            if (topLive.isNotEmpty()) {
                item(key = "live_row", contentType = "row") {
                    SectionHeader(
                        title = stringResource(R.string.section_live_channels),
                        icon = Icons.Filled.LiveTv,
                        trailingText = seeAllLabel,
                        onSeeAllClick = if (onSelectTab != null) {
                            { onSelectTab(TopNavTab.DIGITAL_TV) }
                        } else null,
                        seeAllTestTag = "home_live_see_all",
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = topLive,
                            key = { "l_${it.streamId}" },
                            contentType = { "live_card" }
                        ) { channel ->
                            val favKey = XtreamRepository.compositeKey(ContentType.LIVE, channel.streamId)
                            MediaPosterCard(
                                title = channel.name,
                                subtitle = null,
                                imageUrl = channel.iconUrl,
                                badgeText = "LIVE",
                                isLive = true,
                                cardWidth = cardWidth,
                                aspectRatio = 16f / 9f,
                                fallbackIcon = Icons.Filled.LiveTv,
                                isFavorite = favKey in favoriteKeys,
                                showSubtitleBelow = false,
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

            // Popular Channels (Hindi & Marathi serial networks)
            if (serialChannelGroups.isNotEmpty() && onOpenSeriesChannel != null) {
                item(key = "popular_channels_row", contentType = "row") {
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
                        items(
                            items = serialChannelGroups,
                            key = { "ch_box_${it.brand.id}" },
                            contentType = { "channel_box" }
                        ) { group ->
                            SerialChannelBoxCard(
                                group = group,
                                cardWidth = 192.dp,
                                testTag = "home_channel_box_${group.brand.id}",
                                onClick = { onOpenSeriesChannel(group.brand.id) }
                            )
                        }
                    }
                }
            }

            // TMKOC & Sony SAB spotlight row
            if (tmkocSeries.isNotEmpty() || sabLiveChannels.isNotEmpty()) {
                item(key = "tmkoc_spotlight_row", contentType = "row") {
                    SectionHeader(
                        title = stringResource(R.string.section_tmkoc),
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = tmkocSeries,
                            key = { "tmkoc_s_${it.seriesId}" },
                            contentType = { "widescreen_card" }
                        ) { series ->
                            val favKey = XtreamRepository.compositeKey(ContentType.SERIES, series.seriesId)
                            MediaPosterCard(
                                title = series.name,
                                subtitle = null,
                                imageUrl = series.backdropUrl ?: series.coverUrl,
                                badgeText = "TMKOC",
                                cardWidth = cardWidth,
                                aspectRatio = 16f / 9f,
                                fallbackIcon = Icons.Filled.Tv,
                                isFavorite = favKey in favoriteKeys,
                                showSubtitleBelow = false,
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
                        items(
                            items = sabLiveChannels,
                            key = { "tmkoc_l_${it.streamId}" },
                            contentType = { "live_card" }
                        ) { channel ->
                            val favKey = XtreamRepository.compositeKey(ContentType.LIVE, channel.streamId)
                            MediaPosterCard(
                                title = channel.name,
                                subtitle = null,
                                imageUrl = channel.iconUrl,
                                badgeText = "LIVE",
                                isLive = true,
                                cardWidth = cardWidth,
                                aspectRatio = 16f / 9f,
                                fallbackIcon = Icons.Filled.LiveTv,
                                isFavorite = favKey in favoriteKeys,
                                showSubtitleBelow = false,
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

            // Favorites quick row
            if (favorites.isNotEmpty()) {
                item(key = "favorites_row", contentType = "row") {
                    SectionHeader(
                        title = stringResource(R.string.section_favorites),
                        trailingText = "${favorites.size} saved",
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = favorites.take(minOf(18, rowLimit)),
                            key = { "fav_${it.contentType.key}_${it.id}" },
                            contentType = { "widescreen_card" }
                        ) { item ->
                            MediaPosterCard(
                                title = item.title,
                                subtitle = null,
                                imageUrl = item.imageUrl,
                                isLive = item.contentType == ContentType.LIVE,
                                badgeText = if (item.contentType == ContentType.LIVE) "LIVE" else null,
                                cardWidth = cardWidth,
                                fallbackIcon = contentTypeIcon(item.contentType),
                                showSubtitleBelow = false,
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
                    SectionHeader(
                        title = stringResource(R.string.section_recently_watched),
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = recentHistory.take(minOf(15, rowLimit)),
                            key = { "rec_${it.contentType.key}_${it.id}" },
                            contentType = { "widescreen_card" }
                        ) { item ->
                            MediaPosterCard(
                                title = item.title,
                                subtitle = null,
                                imageUrl = item.imageUrl,
                                progressFraction = if (item.progressFraction > 0f) item.progressFraction else null,
                                cardWidth = cardWidth,
                                fallbackIcon = contentTypeIcon(item.contentType),
                                showSubtitleBelow = false,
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
                Box(modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)) {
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
