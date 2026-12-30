package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.DevicePerformanceProfile
import com.example.data.local.BuiltInChannels
import com.example.data.model.AuthorizedMovieItem
import com.example.data.model.ContentType
import com.example.data.model.HeroBannerItem
import com.example.data.model.LibraryItem
import com.example.data.model.LiveChannel
import com.example.data.model.TopNavTab
import com.example.data.model.ZdkSerial
import com.example.data.repository.XtreamRepository
import com.example.data.update.UpdateCheckState
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.ReleaseSummaryCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvFocusableCard
import com.example.ui.components.TvSpotlightBackdrop
import com.example.ui.components.TvSpotlightHero
import com.example.ui.components.verifiedReleaseInfo
import com.example.ui.theme.TvAccentBlue
import com.example.ui.theme.TvAccentBlueBright
import com.example.ui.theme.TvAccentCyan
import com.example.ui.theme.TvBadgeRed
import com.example.ui.theme.TvCrimsonDark
import com.example.ui.theme.TvGlassBarBg
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

private data class QuickSectionTile(
    val tab: TopNavTab,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
)

private data class MovieHubCardData(
    val key: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val backdropRes: Int,
    val gradientStart: Color,
    val gradientEnd: Color,
    val accent: Color,
    val action: () -> Unit
)

/**
 * Clean NextGen 16:9 Android TV launcher home displayed immediately without requiring login.
 * First viewport mirrors the exact hero + 6-across Movies row + 6-across TV Serials row layout
 * using real built-in, imported, and authorized catalog items only.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuestHomeScreen(
    isStarshareConfigured: Boolean,
    hasSavedCredentials: Boolean = false,
    isConnecting: Boolean = false,
    errorMessage: String? = null,
    updateState: UpdateCheckState = UpdateCheckState.NotConfigured,
    connectedGitHubRepo: String = "",
    isUpdateConfigured: Boolean = false,
    authorizedMovies: List<AuthorizedMovieItem> = emptyList(),
    importedSerials: List<ZdkSerial> = emptyList(),
    onOpenAuthorizedMovie: (AuthorizedMovieItem) -> Unit = {},
    onOpenImportedSerial: (ZdkSerial) -> Unit = {},
    onSelectTab: (TopNavTab) -> Unit,
    onPlayLive: (LiveChannel, List<LiveChannel>) -> Unit = { _, _ -> },
    onConnectStarshare: () -> Unit,
    onAutoLoginNow: () -> Unit = {},
    onOpenConnect: () -> Unit,
    customWebsiteName: String = "",
    customWebsiteUrl: String = "",
    onSaveCustomWebsite: (name: String, normalizedUrl: String) -> Unit = { _, _ -> },
    onPlayCustomStream: (name: String, url: String) -> Unit = { _, _ -> },
    onDownloadApk: () -> Unit = {},
    onCheckUpdates: () -> Unit = {},
    onOpenGitHubSettings: () -> Unit = {},
    onCopyDownloadLink: (String) -> Unit = {},
    onOpenDownloadLink: (String) -> Unit = {},
    recentHistory: List<LibraryItem> = emptyList(),
    favoriteKeys: Set<String> = emptySet(),
    extraLiveChannels: List<LiveChannel> = emptyList(),
    onToggleFavorite: ((LiveChannel) -> Unit)? = null,
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null
) {
    var showAddStreamDialog by remember { mutableStateOf(false) }

    val sectionTiles = listOf(
        QuickSectionTile(TopNavTab.DIGITAL_TV, stringResource(R.string.nav_live_short), "Live channels & zapping", Icons.Filled.LiveTv, TvAccentBlueBright),
        QuickSectionTile(TopNavTab.MOVIES, stringResource(R.string.nav_movies), "HD cinema & feeds", Icons.Filled.Movie, TvAccentCyan),
        QuickSectionTile(TopNavTab.SHOWS, stringResource(R.string.nav_tv_serials), "Xtream channels & shows", Icons.Filled.Tv, Color(0xFF818CF8)),
        QuickSectionTile(TopNavTab.FAVORITES, stringResource(R.string.nav_favorites), "Saved channels & VOD", Icons.Filled.Favorite, TvBadgeRed),
        QuickSectionTile(TopNavTab.CATCH_UP, stringResource(R.string.nav_catch_up_short), "EPG & replay schedule", Icons.Filled.History, TvAccentCyan),
        QuickSectionTile(TopNavTab.MUSIC, stringResource(R.string.nav_music), "Live concerts & hits", Icons.Filled.MusicNote, Color(0xFFFB7185)),
        QuickSectionTile(TopNavTab.KIDS, stringResource(R.string.nav_kids), "Family & animation", Icons.Filled.ChildCare, Color(0xFF34D399)),
        QuickSectionTile(TopNavTab.SPORTS, stringResource(R.string.nav_sports), "Matches & highlights", Icons.Filled.SportsSoccer, Color(0xFF60A5FA)),
        QuickSectionTile(TopNavTab.SEARCH, stringResource(R.string.nav_search), "Find anything fast", Icons.Filled.Search, Color(0xFFC084FC)),
        QuickSectionTile(TopNavTab.SETTINGS, stringResource(R.string.nav_settings), "Player & server setup", Icons.Filled.Settings, Color(0xFF94A3B8))
    )

    val builtInHeroChannel = BuiltInChannels.liveChannels.firstOrNull()
    val guestHeroTitle = stringResource(R.string.hero_guest_title)
    val guestHeroMeta = stringResource(R.string.hero_guest_meta)
    val guestHeroDesc = stringResource(R.string.hero_guest_desc)
    val seeAllLabel = stringResource(R.string.action_see_all)

    val guestHeroItems = remember(
        builtInHeroChannel,
        authorizedMovies,
        importedSerials,
        guestHeroTitle,
        guestHeroMeta,
        guestHeroDesc
    ) {
        buildList {
            authorizedMovies.firstOrNull()?.let { movie ->
                add(
                    HeroBannerItem(
                        id = "auth_movie_${movie.id}",
                        title = movie.title,
                        subtitle = movie.description.ifBlank { guestHeroDesc },
                        metadataLine = listOfNotNull(
                            movie.category.takeIf { it.isNotBlank() },
                            movie.language.takeIf { it.isNotBlank() },
                            movie.year.takeIf { it.isNotBlank() }
                        ).joinToString(" • ").ifBlank { guestHeroMeta },
                        ratingBadge = "Trending Now",
                        imageUrl = movie.backdropUrl ?: movie.posterUrl,
                        contentType = ContentType.MOVIE,
                        isLive = false
                    )
                )
            }
            importedSerials.firstOrNull()?.let { serial ->
                add(
                    HeroBannerItem(
                        id = "imp_serial_${serial.id}",
                        title = serial.title,
                        subtitle = serial.description.ifBlank { guestHeroDesc },
                        metadataLine = listOfNotNull(
                            serial.channel.takeIf { it.isNotBlank() },
                            serial.language.takeIf { it.isNotBlank() },
                            "${serial.episodes.size} Episodes".takeIf { serial.episodes.isNotEmpty() }
                        ).joinToString(" • ").ifBlank { guestHeroMeta },
                        ratingBadge = "Trending Now",
                        imageUrl = serial.posterUrl,
                        contentType = ContentType.SERIES,
                        isLive = false
                    )
                )
            }
            if (builtInHeroChannel != null) {
                add(
                    HeroBannerItem(
                        id = builtInHeroChannel.streamId,
                        title = builtInHeroChannel.name,
                        subtitle = guestHeroDesc,
                        metadataLine = "${builtInHeroChannel.categoryName} • 24×7 Live • Android TV",
                        ratingBadge = "Trending Now",
                        imageUrl = null,
                        contentType = ContentType.LIVE,
                        categoryId = builtInHeroChannel.categoryId,
                        isLive = true
                    )
                )
            }
            add(
                HeroBannerItem(
                    id = "guest_featured_overview",
                    title = guestHeroTitle,
                    subtitle = guestHeroDesc,
                    metadataLine = guestHeroMeta,
                    ratingBadge = "Trending Now",
                    imageUrl = null,
                    contentType = ContentType.SERIES,
                    isLive = false
                )
            )
        }
    }

    val movieHubCards = remember(onSelectTab, onOpenConnect) {
        listOf(
            MovieHubCardData("hub_movies_feed", "Movies Feed", "Add JSON URL", Icons.Filled.Movie, R.drawable.img_nextgen_hero_backdrop_1798451318424, Color(0x801E3A8A), Color(0xE6050D22), TvAccentCyan) {
                onSelectTab(TopNavTab.MOVIES)
            },
            MovieHubCardData("hub_connect", "Connect Provider", "Xtream & Live", Icons.Filled.CloudQueue, R.drawable.img_tv_home_backdrop_1798161991534, Color(0x80312E81), Color(0xE6090B21), Color(0xFF93C5FD)) {
                onOpenConnect()
            },
            MovieHubCardData("hub_live", "Live TV", "24×7 Channels", Icons.Filled.LiveTv, R.drawable.img_nextgen_hero_backdrop_1798451318424, Color(0x88991B1B), Color(0xE618060B), Color(0xFFFCA5A5)) {
                onSelectTab(TopNavTab.DIGITAL_TV)
            },
            MovieHubCardData("hub_serials", "TV Serials", "Import Episodes", Icons.Filled.Tv, R.drawable.img_tv_home_backdrop_1798161991534, Color(0x800E7490), Color(0xE6041720), Color(0xFF67E8F9)) {
                onSelectTab(TopNavTab.ZDK_SERIALS)
            },
            MovieHubCardData("hub_favourites", "Favourites", "Saved Library", Icons.Filled.Favorite, R.drawable.img_nextgen_hero_backdrop_1798451318424, Color(0x886B21A8), Color(0xE6140724), Color(0xFFD8B4FE)) {
                onSelectTab(TopNavTab.FAVORITES)
            },
            MovieHubCardData("hub_settings", "Settings", "Player & Updates", Icons.Filled.Settings, R.drawable.img_tv_home_backdrop_1798161991534, Color(0x88B45309), Color(0xE6120B05), Color(0xFFFCD34D)) {
                onSelectTab(TopNavTab.SETTINGS)
            }
        )
    }

    val builtInChannels = remember(extraLiveChannels) {
        BuiltInChannels.mergeWith(extraLiveChannels)
    }
    val guestRecentChannels = remember(recentHistory, builtInChannels) {
        val byId = builtInChannels.associateBy { it.streamId }
        val fromHistory = recentHistory
            .filter { it.contentType == ContentType.LIVE }
            .mapNotNull { byId[it.id] }
            .distinctBy { it.streamId }
        if (fromHistory.isNotEmpty()) fromHistory else builtInChannels.take(1)
    }
    val guestCategorySections = remember(builtInChannels) {
        buildLiveCategorySections(builtInChannels, emptyList())
    }
    val spotlightChannel = guestRecentChannels.firstOrNull() ?: builtInHeroChannel
    val spotlightFavKey = spotlightChannel?.let { XtreamRepository.compositeKey(ContentType.LIVE, it.streamId) }.orEmpty()
    val isSpotlightFav = spotlightFavKey.isNotEmpty() && spotlightFavKey in favoriteKeys
    val watchLiveLabel = stringResource(R.string.action_watch_live)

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
        val firstRowFocusRequester = remember { FocusRequester() }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Minimalist left-aligned spotlight hero matching the exact reference screenshot
            item(key = "guest_hero_banner") {
                TvSpotlightHero(
                    title = spotlightChannel?.name ?: guestHeroTitle,
                    logoUrl = spotlightChannel?.iconUrl,
                    buttonLabel = watchLiveLabel,
                    isFavorite = isSpotlightFav,
                    onWatchClick = {
                        if (spotlightChannel != null) {
                            onPlayLive(spotlightChannel, builtInChannels)
                        } else {
                            onSelectTab(TopNavTab.DIGITAL_TV)
                        }
                    },
                    onFavoriteClick = {
                        if (spotlightChannel != null && onToggleFavorite != null) {
                            onToggleFavorite(spotlightChannel)
                        } else {
                            onOpenConnect()
                        }
                    },
                    height = heroHeight,
                    startPadding = startPadding,
                    firstContentFocusRequester = firstContentFocusRequester,
                    topNavFocusRequester = topNavFocusRequester,
                    downFocusRequester = firstRowFocusRequester
                )
            }

            // Row 1: Recently Watched Channels (matches exact screenshot placement & rounded cards)
            if (guestRecentChannels.isNotEmpty()) {
                item(key = "guest_recent_channels_row", contentType = "live_category_row") {
                    Column(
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
                                items = guestRecentChannels,
                                key = { _, ch -> "guest_rwc_${ch.streamId}" },
                                contentType = { _, _ -> "live_channel_card" }
                            ) { idx, channel ->
                                val isFav = XtreamRepository.compositeKey(ContentType.LIVE, channel.streamId) in favoriteKeys
                                Box(
                                    modifier = if (idx == 0) Modifier.focusRequester(firstRowFocusRequester) else Modifier
                                ) {
                                    LiveCategoryChannelCard(
                                        channel = channel,
                                        cardWidth = liveCardWidth,
                                        isFavorite = isFav,
                                        onClick = { onPlayLive(channel, builtInChannels) },
                                        onFavoriteClick = { onToggleFavorite?.invoke(channel) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Category row peek right at the bottom edge of 720p (matches reference screenshot)
            if (guestCategorySections.isNotEmpty()) {
                items(
                    items = guestCategorySections,
                    key = { "guest_home_${it.key}" },
                    contentType = { "live_category_row" }
                ) { section ->
                    LiveCategoryRow(
                        section = section,
                        cardWidth = liveCardWidth,
                        startPadding = startPadding,
                        cardSpacing = cardSpacing,
                        allFilteredChannels = builtInChannels,
                        favoriteKeys = favoriteKeys,
                        onPlayChannel = onPlayLive,
                        onToggleFavorite = { ch -> onToggleFavorite?.invoke(ch) }
                    )
                }
            }

            // Below the fold: Movies row (preserved)
            item(key = "guest_movies_row") {
                SectionHeader(
                    title = stringResource(R.string.nav_movies),
                    icon = Icons.Filled.Movie,
                    trailingText = seeAllLabel,
                    onSeeAllClick = { onSelectTab(TopNavTab.MOVIES) },
                    seeAllTestTag = "guest_movies_see_all",
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (authorizedMovies.isNotEmpty()) {
                        itemsIndexed(
                            items = authorizedMovies.take(18),
                            key = { _, m -> "guest_am_${m.id}" },
                            contentType = { _, _ -> "guest_movie_card" }
                        ) { idx, movie ->
                            Box(
                                modifier = if (idx == 0) Modifier.focusRequester(firstRowFocusRequester) else Modifier
                            ) {
                                MediaPosterCard(
                                    title = movie.title,
                                    subtitle = null,
                                    imageUrl = movie.backdropUrl ?: movie.posterUrl,
                                    aspectRatio = 16f / 9f,
                                    cardWidth = cardWidth,
                                    fallbackIcon = Icons.Filled.Movie,
                                    showSubtitleBelow = false,
                                    showFavoriteOnlyWhenFocused = true,
                                    cornerRadius = 10.dp,
                                    testTag = "guest_auth_movie_${movie.id}",
                                    onClick = { onOpenAuthorizedMovie(movie) }
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = movieHubCards,
                            key = { _, c -> c.key },
                            contentType = { _, _ -> "guest_movie_hub" }
                        ) { idx, card ->
                            MovieHubPosterCard(
                                data = card,
                                cardWidth = cardWidth,
                                modifier = if (idx == 0) Modifier.focusRequester(firstRowFocusRequester) else Modifier
                            )
                        }
                    }
                }
            }

            // Row 2: TV Serials (6 tight 16:9 cards across — imported serials + built-in TMKOC + serial network tiles)
            item(key = "guest_tv_serials_row") {
                val serialBrands = SerialChannelCatalog.brands
                val live24x7Badge = stringResource(R.string.badge_live_24x7)
                val connectBadge = stringResource(R.string.badge_connect_provider)
                val builtInSerial = BuiltInChannels.liveChannels.firstOrNull()
                SectionHeader(
                    title = stringResource(R.string.section_tv_serials),
                    icon = Icons.Filled.Tv,
                    trailingText = seeAllLabel,
                    onSeeAllClick = { onSelectTab(TopNavTab.SHOWS) },
                    seeAllTestTag = "guest_serials_see_all",
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = importedSerials.take(12),
                        key = { "guest_imp_${it.id}" },
                        contentType = { "guest_serial_card" }
                    ) { serial ->
                        MediaPosterCard(
                            title = serial.title,
                            subtitle = null,
                            imageUrl = serial.posterUrl,
                            aspectRatio = 16f / 9f,
                            cardWidth = cardWidth,
                            fallbackIcon = Icons.Filled.Tv,
                            showSubtitleBelow = false,
                            showFavoriteOnlyWhenFocused = true,
                            cornerRadius = 10.dp,
                            testTag = "guest_imported_serial_${serial.id}",
                            onClick = { onOpenImportedSerial(serial) }
                        )
                    }
                    if (builtInSerial != null) {
                        item(key = "guest_home_tmkoc_serial", contentType = "guest_live_card") {
                            MediaPosterCard(
                                title = builtInSerial.name,
                                subtitle = null,
                                imageUrl = builtInSerial.iconUrl,
                                badgeText = "TMKOC",
                                bottomCenterBadge = live24x7Badge,
                                isLive = true,
                                aspectRatio = 16f / 9f,
                                cardWidth = cardWidth,
                                fallbackIcon = Icons.Filled.Tv,
                                showSubtitleBelow = false,
                                cornerRadius = 10.dp,
                                testTag = "guest_home_tmkoc_serial_card",
                                onClick = { onPlayLive(builtInSerial, BuiltInChannels.liveChannels) }
                            )
                        }
                    }
                    items(
                        items = serialBrands,
                        key = { "guest_serial_${it.id}" },
                        contentType = { "guest_serial_box" }
                    ) { brand ->
                        val isSabLive = brand.id == "sony_sab" && builtInSerial != null
                        val group = SerialChannelGroup(brand = brand, logoUrl = null, series = emptyList())
                        SerialChannelBoxCard(
                            group = group,
                            cardWidth = cardWidth,
                            cornerRadius = 10.dp,
                            badgeTextOverride = if (isSabLive) live24x7Badge else connectBadge,
                            highlightBadge = isSabLive,
                            testTag = "guest_home_serial_box_${brand.id}",
                            onClick = {
                                if (isSabLive) {
                                    onPlayLive(builtInSerial!!, BuiltInChannels.liveChannels)
                                } else {
                                    onSelectTab(TopNavTab.SHOWS)
                                }
                            }
                        )
                    }
                }
            }

            // Below the fold: Quick Action Pills (provider / auto-login / APK update)
            item(key = "guest_quick_actions") {
                Column(
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val heroRelease = updateState.verifiedReleaseInfo()
                    val heroApkLabel = when (updateState) {
                        is UpdateCheckState.ReadyToInstall -> stringResource(R.string.update_install_now)
                        is UpdateCheckState.Downloading -> "${updateState.progressPercent}%"
                        is UpdateCheckState.Available -> "Download APK ${updateState.info.displayVersion}"
                        else -> stringResource(R.string.update_download_apk_button)
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TvActionButton(
                            label = stringResource(R.string.nav_tv_serials),
                            icon = Icons.Filled.Tv,
                            isPrimary = false,
                            onClick = { onSelectTab(TopNavTab.SHOWS) },
                            testTag = "guest_open_tv_serials_button"
                        )
                        TvActionButton(
                            label = stringResource(R.string.nav_live_short),
                            icon = Icons.Filled.LiveTv,
                            isPrimary = false,
                            onClick = { onSelectTab(TopNavTab.DIGITAL_TV) },
                            testTag = "guest_open_live_tv_button"
                        )
                        if (isStarshareConfigured || hasSavedCredentials) {
                            TvActionButton(
                                label = if (isConnecting) {
                                    stringResource(R.string.login_auto_logging_in)
                                } else {
                                    stringResource(R.string.login_auto_login_button)
                                },
                                icon = Icons.Filled.PlayArrow,
                                isPrimary = false,
                                onClick = {
                                    if (!isConnecting) {
                                        if (hasSavedCredentials) onAutoLoginNow() else onConnectStarshare()
                                    }
                                },
                                modifier = Modifier.focusProperties {
                                    if (topNavFocusRequester != null) up = topNavFocusRequester
                                },
                                testTag = "guest_auto_login_button"
                            )
                        }
                        TvActionButton(
                            label = "Connect Provider",
                            icon = Icons.Filled.Settings,
                            isPrimary = false,
                            onClick = onOpenConnect,
                            modifier = Modifier.focusProperties {
                                if (topNavFocusRequester != null) up = topNavFocusRequester
                            },
                            testTag = "guest_connect_button"
                        )
                        TvActionButton(
                            label = heroApkLabel,
                            icon = if (updateState is UpdateCheckState.ReadyToInstall) {
                                Icons.Filled.InstallMobile
                            } else {
                                Icons.Filled.Download
                            },
                            isPrimary = false,
                            onClick = {
                                if (heroRelease != null || updateState is UpdateCheckState.ReadyToInstall || isUpdateConfigured) {
                                    onDownloadApk()
                                } else {
                                    onOpenGitHubSettings()
                                }
                            },
                            modifier = Modifier.focusProperties {
                                if (topNavFocusRequester != null) up = topNavFocusRequester
                            },
                            testTag = "home_download_apk_button"
                        )
                    }

                    if (isConnecting) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                color = TvBadgeRed,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.login_auto_logging_in),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TvTextPrimary
                            )
                        }
                    } else if (!errorMessage.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(TvCrimsonDark.copy(alpha = 0.55f))
                                .border(1.dp, TvBadgeRed.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = TvTextPrimary
                            )
                        }
                    }
                }
            }

            // Below the fold: Browse TV Sections
            item(key = "guest_sections") {
                Spacer(modifier = Modifier.height(10.dp))
                SectionHeader(
                    title = "Browse TV Sections",
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(sectionTiles, key = { it.tab.route }, contentType = { "guest_tile" }) { tile ->
                        TvFocusableCard(
                            onClick = { onSelectTab(tile.tab) },
                            backgroundColor = TvGlassBarBg,
                            cornerRadius = 10.dp,
                            modifier = Modifier
                                .width(cardWidth)
                                .aspectRatio(16f / 9f)
                                .testTag("guest_tile_${tile.tab.route}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(tile.accent.copy(alpha = 0.22f))
                                        .border(1.dp, tile.accent.copy(alpha = 0.5f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = tile.icon,
                                        contentDescription = tile.title,
                                        tint = tile.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = tile.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TvTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = tile.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TvTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Below the fold: Play any direct .m3u8/.mp4/.ts serial stream inside ExoPlayer
            item(key = "guest_saved_stream_row") {
                Spacer(modifier = Modifier.height(10.dp))
                SectionHeader(
                    title = stringResource(R.string.section_serial_websites),
                    trailingText = "In-App Player",
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (customWebsiteUrl.isNotBlank()) {
                        item(key = "guest_home_stream_saved", contentType = "serial_stream_card") {
                            CustomSerialStreamCard(
                                stream = SerialStreamItem(
                                    id = "guest_home_custom_saved",
                                    name = customWebsiteName.ifBlank { "My Serial Stream" },
                                    subtitle = customWebsiteUrl.substringAfter("://").substringBefore('/'),
                                    tag = "DIRECT STREAM",
                                    streamUrl = customWebsiteUrl,
                                    bgStart = Color(0xFF331B2E),
                                    bgEnd = Color(0xFF1A0D18),
                                    accent = TvBadgeRed
                                ),
                                cardWidth = cardWidth,
                                onEditClick = { showAddStreamDialog = true },
                                onClick = {
                                    onPlayCustomStream(
                                        customWebsiteName.ifBlank { "My Serial Stream" },
                                        customWebsiteUrl
                                    )
                                }
                            )
                        }
                    }
                    item(key = "guest_home_stream_add", contentType = "serial_stream_add") {
                        AddSerialStreamCard(
                            cardWidth = cardWidth,
                            onClick = { showAddStreamDialog = true }
                        )
                    }
                }
            }

            // Below the fold: Live TV • Ready Without Login
            if (builtInChannels.isNotEmpty()) {
                item(key = "guest_builtin_live") {
                    Spacer(modifier = Modifier.height(10.dp))
                    SectionHeader(
                        title = stringResource(R.string.nav_live_short),
                        icon = Icons.Filled.LiveTv,
                        trailingText = seeAllLabel,
                        onSeeAllClick = { onSelectTab(TopNavTab.DIGITAL_TV) },
                        seeAllTestTag = "guest_live_see_all",
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = builtInChannels.take(24),
                            key = { it.streamId },
                            contentType = { "guest_live_card" }
                        ) { channel ->
                            MediaPosterCard(
                                title = channel.name,
                                subtitle = null,
                                imageUrl = channel.iconUrl,
                                badgeText = "LIVE",
                                isLive = true,
                                aspectRatio = 16f / 9f,
                                cardWidth = cardWidth,
                                fallbackIcon = Icons.Filled.LiveTv,
                                showSubtitleBelow = false,
                                cornerRadius = 10.dp,
                                testTag = "guest_live_channel_${channel.streamId}",
                                onClick = { onPlayLive(channel, builtInChannels) }
                            )
                        }
                    }
                }
            }

            item(key = "guest_release_section") {
                Box(modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp)) {
                    ReleaseSummaryCard(
                        updateState = updateState,
                        connectedGitHubRepo = connectedGitHubRepo,
                        isConfigured = isUpdateConfigured,
                        onDownloadApk = onDownloadApk,
                        onCheckUpdates = onCheckUpdates,
                        onOpenGitHubSettings = onOpenGitHubSettings,
                        onCopyDownloadLink = onCopyDownloadLink,
                        onOpenDownloadLink = onOpenDownloadLink,
                        testTagPrefix = "guest_release"
                    )
                }
            }
        }
    }

    if (showAddStreamDialog) {
        CustomSerialStreamDialog(
            initialName = customWebsiteName,
            initialUrl = customWebsiteUrl,
            onSaveAndPlay = { name, normalizedUrl ->
                showAddStreamDialog = false
                onSaveCustomWebsite(name, normalizedUrl)
            },
            onDismiss = { showAddStreamDialog = false }
        )
    }
}

@Composable
private fun MovieHubPosterCard(
    data: MovieHubCardData,
    cardWidth: Dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val request = remember(context, data.backdropRes) {
        ImageRequest.Builder(context)
            .data(data.backdropRes)
            .size(480, 270)
            .allowHardware(true)
            .allowRgb565(DevicePerformanceProfile.isLowRamDevice)
            .crossfade(false)
            .build()
    }
    val tintBrush = remember(data.gradientStart, data.gradientEnd) {
        Brush.verticalGradient(
            0.0f to data.gradientStart.copy(alpha = 0.55f),
            0.52f to data.gradientStart.copy(alpha = 0.28f),
            1.0f to data.gradientEnd
        )
    }
    val sheenBrush = remember(data.accent) {
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.16f), Color.Transparent, data.accent.copy(alpha = 0.14f))
        )
    }
    val titleShadow = remember {
        Shadow(color = Color.Black.copy(alpha = 0.85f), offset = Offset(0f, 2f), blurRadius = 8f)
    }
    TvFocusableCard(
        onClick = data.action,
        cornerRadius = 10.dp,
        backgroundColor = data.gradientEnd,
        modifier = modifier
            .width(cardWidth)
            .aspectRatio(16f / 9f)
            .testTag(data.key)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = request,
                contentDescription = data.title,
                contentScale = ContentScale.Crop,
                filterQuality = if (DevicePerformanceProfile.isLowRamDevice) FilterQuality.Medium else FilterQuality.High,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tintBrush)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(sheenBrush)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .border(1.dp, data.accent.copy(alpha = 0.65f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = data.icon,
                    contentDescription = null,
                    tint = data.accent,
                    modifier = Modifier.size(15.dp)
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = data.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        shadow = titleShadow
                    ),
                    color = TvTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = data.subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        shadow = titleShadow
                    ),
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
