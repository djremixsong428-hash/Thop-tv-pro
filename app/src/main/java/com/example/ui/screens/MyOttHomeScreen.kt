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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AuthorizedMovieItem
import com.example.data.model.ContentType
import com.example.data.model.HeroBannerItem
import com.example.data.model.LibraryItem
import com.example.data.model.LiveChannel
import com.example.data.model.MovieItem
import com.example.data.model.SeriesItem
import com.example.data.model.StalkerVodItem
import com.example.data.model.TopNavTab
import com.example.data.model.ZdkSerial
import com.example.ui.theme.TvBadgeRed
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvGoldTitle
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvObsidianDeep
import com.example.ui.theme.TvPurpleBackdropGlow
import com.example.ui.theme.TvPurpleBright
import com.example.ui.theme.TvPurplePrimary
import com.example.ui.theme.TvPurpleSoft
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvSurfaceElevated
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import kotlinx.coroutines.delay

@Immutable
private data class HeroSlide(
    val key: String,
    val title: String,
    val subtitle: String,
    val primaryBadge: String,
    val secondaryBadge: String,
    val imageUrl: String?,
    val onWatchNow: () -> Unit,
    val onMoreInfo: () -> Unit
)

@Immutable
private data class TvCardEntry(
    val key: String,
    val title: String,
    val badge: String = "HD",
    val subtitle: String = "",
    val imageUrl: String?,
    val progress: Float? = null,
    val icon: ImageVector = Icons.Filled.Movie,
    val onClick: () -> Unit
)

/**
 * Exact My OTT Smart TV Home screen matching the uploaded reference image:
 * - Dark purple & black cinematic background
 * - Large rounded hero banner with golden title, badges, Watch Now & More Info buttons, and carousel dots
 * - Continue Watching horizontal 16:9 carousel with play overlay & bottom progress bar
 * - Popular Movies horizontal 16:9 carousel with HD badges
 * - Popular TV Serials horizontal 16:9 carousel below with Season -> Episode navigation
 */
@Composable
fun MyOttHomeScreen(
    movies: List<MovieItem>,
    series: List<SeriesItem>,
    liveChannels: List<LiveChannel>,
    heroItems: List<HeroBannerItem>,
    continueWatching: List<LibraryItem>,
    recentHistory: List<LibraryItem>,
    authorizedMovies: List<AuthorizedMovieItem>,
    importedSerials: List<ZdkSerial>,
    stalkerVodItems: List<StalkerVodItem>,
    isScreenActive: Boolean,
    onSelectTab: (TopNavTab) -> Unit,
    onPlayHero: (HeroBannerItem) -> Unit,
    onOpenHeroInfo: (HeroBannerItem) -> Unit,
    onOpenMovie: (MovieItem) -> Unit,
    onOpenSeries: (SeriesItem) -> Unit,
    onPlayLive: (LiveChannel, List<LiveChannel>) -> Unit,
    onOpenLibraryItem: (LibraryItem) -> Unit,
    onOpenAuthorizedMovie: (AuthorizedMovieItem) -> Unit,
    onOpenImportedSerial: (ZdkSerial) -> Unit,
    onPlayStalkerVod: (StalkerVodItem) -> Unit,
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null
) {
    // Build real hero slides from connected catalog/VOD data, or default atmospheric welcome slide
    val heroSlides = remember(heroItems, stalkerVodItems, movies, series, importedSerials, authorizedMovies) {
        buildList {
            heroItems.take(4).forEach { h ->
                val typeLabel = when (h.contentType) {
                    ContentType.SERIES, ContentType.EPISODE -> "TV Serial"
                    ContentType.LIVE, ContentType.CATCH_UP -> "Live TV"
                    else -> "Movie"
                }
                add(
                    HeroSlide(
                        key = "hero_${h.contentType.key}_${h.id}",
                        title = h.title,
                        subtitle = h.subtitle.ifBlank { h.metadataLine },
                        primaryBadge = typeLabel,
                        secondaryBadge = if (h.contentType == ContentType.SERIES) "New Episode" else "Featured",
                        imageUrl = h.imageUrl,
                        onWatchNow = { onPlayHero(h) },
                        onMoreInfo = { onOpenHeroInfo(h) }
                    )
                )
            }
            if (isEmpty()) {
                stalkerVodItems.take(3).forEach { vod ->
                    add(
                        HeroSlide(
                            key = "hero_vod_${vod.id}",
                            title = vod.title,
                            subtitle = vod.description.ifBlank {
                                listOfNotNull(vod.year.takeIf { it.isNotBlank() && it != "0" }, "Portal VOD")
                                    .joinToString(" • ")
                            },
                            primaryBadge = if (vod.isSeries) "TV Serial" else "VOD Movie",
                            secondaryBadge = if (vod.isSeries) "New Episode" else "Featured",
                            imageUrl = vod.posterUrl,
                            onWatchNow = { onPlayStalkerVod(vod) },
                            onMoreInfo = { onSelectTab(TopNavTab.STALKER_VOD) }
                        )
                    )
                }
            }
            if (isEmpty()) {
                importedSerials.take(2).forEach { serial ->
                    add(
                        HeroSlide(
                            key = "hero_zdk_${serial.id}",
                            title = serial.title,
                            subtitle = serial.description.ifBlank { "Stream full seasons and episodes on My OTT." },
                            primaryBadge = "TV Serial",
                            secondaryBadge = "New Episode",
                            imageUrl = serial.posterUrl,
                            onWatchNow = { onOpenImportedSerial(serial) },
                            onMoreInfo = { onOpenImportedSerial(serial) }
                        )
                    )
                }
            }
            if (isEmpty()) {
                add(
                    HeroSlide(
                        key = "hero_welcome",
                        title = "My OTT",
                        subtitle = "Stream Live TV, HD Movies, TV Serials & Stalker Portal VOD on your Smart TV.",
                        primaryBadge = "TV Serial",
                        secondaryBadge = "New Episode",
                        imageUrl = null,
                        onWatchNow = { onSelectTab(TopNavTab.STALKER_VOD) },
                        onMoreInfo = { onSelectTab(TopNavTab.SHOWS) }
                    )
                )
            }
        }
    }

    var activeSlideIndex by remember(heroSlides.size) { mutableIntStateOf(0) }
    val safeIndex = activeSlideIndex.coerceIn(0, (heroSlides.size - 1).coerceAtLeast(0))
    val activeSlide = heroSlides[safeIndex]

    LaunchedEffect(heroSlides.size, isScreenActive) {
        if (isScreenActive && heroSlides.size > 1) {
            while (true) {
                delay(7_000L)
                activeSlideIndex = (activeSlideIndex + 1) % heroSlides.size
            }
        }
    }

    // Build Continue Watching cards from real user history / live channels / quick TV shortcuts
    val continueCards = remember(continueWatching, recentHistory, stalkerVodItems, movies, series, liveChannels) {
        val real = (continueWatching + recentHistory)
            .distinctBy { "${it.contentType.key}_${it.id}" }
            .take(8)
            .map { item ->
                val pct = if (item.durationMs > 0L) {
                    (item.positionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0.08f, 0.96f)
                } else 0.42f
                TvCardEntry(
                    key = "cw_${item.contentType.key}_${item.id}",
                    title = item.title,
                    subtitle = item.subtitle,
                    imageUrl = item.imageUrl,
                    progress = pct,
                    onClick = { onOpenLibraryItem(item) }
                )
            }
        if (real.isNotEmpty()) {
            real
        } else {
            val fromCatalog = buildList {
                stalkerVodItems.take(4).forEachIndexed { idx, v ->
                    add(
                        TvCardEntry(
                            key = "cw_vod_${v.id}",
                            title = v.title,
                            imageUrl = v.posterUrl,
                            progress = 0.25f + (idx * 0.14f).coerceAtMost(0.55f),
                            onClick = { onPlayStalkerVod(v) }
                        )
                    )
                }
                if (size < 4) {
                    liveChannels.take(4 - size).forEach { ch ->
                        add(
                            TvCardEntry(
                                key = "cw_live_${ch.streamId}",
                                title = ch.name,
                                badge = "LIVE",
                                imageUrl = ch.iconUrl,
                                progress = 0.68f,
                                icon = Icons.Filled.LiveTv,
                                onClick = { onPlayLive(ch, liveChannels) }
                            )
                        )
                    }
                }
            }
            if (fromCatalog.isNotEmpty()) {
                fromCatalog
            } else {
                listOf(
                    TvCardEntry(
                        key = "shortcut_vod",
                        title = "Portal VOD",
                        badge = "STALKER",
                        subtitle = "Connect with MAC",
                        imageUrl = null,
                        progress = 0.45f,
                        icon = Icons.Filled.GridView,
                        onClick = { onSelectTab(TopNavTab.STALKER_VOD) }
                    ),
                    TvCardEntry(
                        key = "shortcut_live",
                        title = "Live TV",
                        badge = "LIVE",
                        subtitle = "Channels & Guide",
                        imageUrl = null,
                        progress = 0.65f,
                        icon = Icons.Filled.LiveTv,
                        onClick = { onSelectTab(TopNavTab.DIGITAL_TV) }
                    ),
                    TvCardEntry(
                        key = "shortcut_movies",
                        title = "Movies",
                        badge = "HD",
                        subtitle = "Browse Cinema",
                        imageUrl = null,
                        progress = 0.30f,
                        icon = Icons.Filled.Movie,
                        onClick = { onSelectTab(TopNavTab.MOVIES) }
                    ),
                    TvCardEntry(
                        key = "shortcut_serials",
                        title = "TV Serials",
                        badge = "SERIES",
                        subtitle = "Seasons & Episodes",
                        imageUrl = null,
                        progress = 0.55f,
                        icon = Icons.Filled.Tv,
                        onClick = { onSelectTab(TopNavTab.SHOWS) }
                    )
                )
            }
        }
    }

    // Popular Movies carousel (real movies + authorized movies + Stalker VOD movies)
    val movieCards = remember(movies, authorizedMovies, stalkerVodItems) {
        buildList {
            movies.take(15).forEach { m ->
                add(
                    TvCardEntry(
                        key = "mv_${m.streamId}",
                        title = m.name,
                        badge = "HD",
                        imageUrl = m.backdropUrl ?: m.posterUrl,
                        icon = Icons.Filled.Movie,
                        onClick = { onOpenMovie(m) }
                    )
                )
            }
            authorizedMovies.take(10).forEach { m ->
                add(
                    TvCardEntry(
                        key = "amv_${m.id}",
                        title = m.title,
                        badge = "HD",
                        imageUrl = m.backdropUrl ?: m.posterUrl,
                        icon = Icons.Filled.Movie,
                        onClick = { onOpenAuthorizedMovie(m) }
                    )
                )
            }
            stalkerVodItems.filter { !it.isSeries }.take(15).forEach { v ->
                add(
                    TvCardEntry(
                        key = "svmv_${v.id}",
                        title = v.title,
                        badge = "HD",
                        imageUrl = v.posterUrl,
                        icon = Icons.Filled.Movie,
                        onClick = { onPlayStalkerVod(v) }
                    )
                )
            }
        }
    }

    // Popular TV Serials carousel (real series + imported serials + Stalker VOD series)
    val serialCards = remember(series, importedSerials, stalkerVodItems) {
        buildList {
            series.take(15).forEach { s ->
                add(
                    TvCardEntry(
                        key = "sr_${s.seriesId}",
                        title = s.name,
                        badge = "HD",
                        imageUrl = s.backdropUrl ?: s.coverUrl,
                        icon = Icons.Filled.Tv,
                        onClick = { onOpenSeries(s) }
                    )
                )
            }
            importedSerials.take(12).forEach { s ->
                add(
                    TvCardEntry(
                        key = "zsr_${s.id}",
                        title = s.title,
                        badge = "SERIAL",
                        imageUrl = s.posterUrl,
                        icon = Icons.Filled.Tv,
                        onClick = { onOpenImportedSerial(s) }
                    )
                )
            }
            stalkerVodItems.filter { it.isSeries }.take(15).forEach { v ->
                add(
                    TvCardEntry(
                        key = "svsr_${v.id}",
                        title = v.title,
                        badge = "SERIAL",
                        imageUrl = v.posterUrl,
                        icon = Icons.Filled.Tv,
                        onClick = { onPlayStalkerVod(v) }
                    )
                )
            }
        }
    }

    val ambientBackground = remember {
        Brush.radialGradient(
            colors = listOf(TvPurpleBackdropGlow.copy(alpha = 0.72f), TvObsidian, TvObsidianDeep),
            center = Offset(1100f, 180f),
            radius = 1250f
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ambientBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("my_ott_home_screen")
    ) {
        val availableWidth = maxWidth
        val heroHeight = (availableWidth * 0.30f).coerceIn(200.dp, 310.dp)
        val continueCardWidth = ((availableWidth - 52.dp) / 3.9f).coerceIn(190.dp, 260.dp)
        val posterCardWidth = ((availableWidth - 62.dp) / 4.9f).coerceIn(150.dp, 215.dp)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 60.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Large rounded hero banner
            item(key = "hero_banner") {
                MyOttHeroBanner(
                    slide = activeSlide,
                    slideCount = heroSlides.size,
                    activeIndex = safeIndex,
                    height = heroHeight,
                    onSelectSlide = { activeSlideIndex = it },
                    firstContentFocusRequester = firstContentFocusRequester,
                    topNavFocusRequester = topNavFocusRequester,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 16.dp)
                )
            }

            // 2. Continue Watching horizontal carousel
            item(key = "continue_watching_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Continue Watching",
                            color = TvTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(start = 10.dp, end = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(continueCards, key = { _, it -> it.key }) { idx, card ->
                            ContinueWatchingCard(
                                entry = card,
                                width = continueCardWidth,
                                highlightDefault = idx == 0
                            )
                        }
                    }
                }
            }

            // 3. Popular Movies horizontal carousel
            item(key = "popular_movies_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Popular Movies",
                            color = TvTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "See All",
                            color = TvPurpleSoft,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectTab(TopNavTab.MOVIES) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (movieCards.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(start = 10.dp, end = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(movieCards, key = { _, it -> it.key }) { _, card ->
                                WidePosterCard(entry = card, width = posterCardWidth)
                            }
                        }
                    } else {
                        SectionActionPlaceholder(
                            icon = Icons.Filled.Movie,
                            title = "Connect Portal VOD or Movies Feed",
                            subtitle = "Add your Stalker MAC in Portal VOD or open Movies to stream HD cinema.",
                            actionLabel = "Open Portal VOD",
                            onClick = { onSelectTab(TopNavTab.STALKER_VOD) },
                            modifier = Modifier.padding(start = 10.dp, end = 16.dp)
                        )
                    }
                }
            }

            // 4. Popular TV Serials horizontal carousel (Season -> Episode navigation)
            item(key = "popular_serials_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Popular TV Serials",
                            color = TvTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "See All",
                            color = TvPurpleSoft,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectTab(TopNavTab.SHOWS) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (serialCards.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(start = 10.dp, end = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(serialCards, key = { _, it -> it.key }) { _, card ->
                                WidePosterCard(entry = card, width = posterCardWidth)
                            }
                        }
                    } else {
                        SectionActionPlaceholder(
                            icon = Icons.Filled.Tv,
                            title = "Browse TV Serials, Seasons & Episodes",
                            subtitle = "Open TV Serial to browse connected shows or import your authorized serial list.",
                            actionLabel = "Open TV Serial",
                            onClick = { onSelectTab(TopNavTab.SHOWS) },
                            modifier = Modifier.padding(start = 10.dp, end = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MyOttHeroBanner(
    slide: HeroSlide,
    slideCount: Int,
    activeIndex: Int,
    height: Dp,
    onSelectSlide: (Int) -> Unit,
    firstContentFocusRequester: FocusRequester?,
    topNavFocusRequester: FocusRequester?,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_my_ott_hero_bg_1798701715933)
    } else null

    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(TvSurface)
            .border(1.dp, TvCardBorder, shape)
            .testTag("my_ott_hero_banner")
    ) {
        AsyncImage(
            model = slide.imageUrl?.takeIf { it.isNotBlank() } ?: R.drawable.img_my_ott_hero_bg_1798701715933,
            contentDescription = slide.title,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Cinematic dark purple left fade for crisp typography
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to TvObsidian.copy(alpha = 0.94f),
                        0.38f to TvObsidian.copy(alpha = 0.78f),
                        0.68f to TvPurpleBackdropGlow.copy(alpha = 0.25f),
                        1.0f to Color.Transparent
                    )
                )
        )
        // Subtle bottom dark vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.65f to TvObsidian.copy(alpha = 0.18f),
                        1.0f to TvObsidian.copy(alpha = 0.88f)
                    )
                )
        )

        // Left content stack matching reference screenshot
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(0.58f)
                .padding(start = 24.dp, top = 14.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = slide.title,
                style = TextStyle(
                    color = TvGoldTitle,
                    fontSize = 36.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.75f),
                        offset = Offset(0f, 3f),
                        blurRadius = 12f
                    )
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Badges row: Red [TV Serial] | White [New Episode] | Outlined [HD]
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = TvBadgeRed,
                    shape = RoundedCornerShape(5.dp)
                ) {
                    Text(
                        text = slide.primaryBadge,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(5.dp)
                ) {
                    Text(
                        text = slide.secondaryBadge,
                        color = TvObsidian,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    color = Color.Black.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(5.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "HD",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = slide.subtitle,
                color = TvTextSecondary,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Watch Now (solid purple) + More Info (outlined dark pill)
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                HeroPillButton(
                    label = "Watch Now",
                    icon = Icons.Filled.PlayArrow,
                    isPrimary = true,
                    testTag = "hero_watch_now_button",
                    modifier = Modifier
                        .let { m -> if (firstContentFocusRequester != null) m.focusRequester(firstContentFocusRequester) else m }
                        .let { m ->
                            if (topNavFocusRequester != null) {
                                m.focusProperties { up = topNavFocusRequester }
                            } else m
                        },
                    onClick = slide.onWatchNow
                )
                HeroPillButton(
                    label = "More Info",
                    icon = Icons.Filled.Info,
                    isPrimary = false,
                    testTag = "hero_more_info_button",
                    onClick = slide.onMoreInfo
                )
            }
        }

        // Bottom-center carousel dots
        val dotCount = slideCount.coerceAtLeast(1)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (i in 0 until dotCount) {
                val active = i == activeIndex
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(6.dp)
                        .width(if (active) 22.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (active) TvPurpleBright else Color.White.copy(alpha = 0.4f))
                        .clickable { onSelectSlide(i) }
                )
            }
        }
    }
}

@Composable
private fun HeroPillButton(
    label: String,
    icon: ImageVector,
    isPrimary: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.06f else 1.0f,
        animationSpec = spring(stiffness = 500f),
        label = "heroBtnScale"
    )
    val shape = RoundedCornerShape(8.dp)
    val bgColor by animateColorAsState(
        targetValue = when {
            isPrimary && focused -> TvPurpleBright
            isPrimary -> TvPurplePrimary
            focused -> Color.White.copy(alpha = 0.24f)
            else -> Color.Black.copy(alpha = 0.48f)
        },
        animationSpec = tween(140),
        label = "heroBtnBg"
    )
    val borderColor = when {
        focused -> Color.White
        isPrimary -> TvPurpleSoft.copy(alpha = 0.65f)
        else -> Color.White.copy(alpha = 0.42f)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .padding(vertical = 4.dp)
            .clip(shape)
            .background(bgColor)
            .border(if (focused) 2.dp else 1.dp, borderColor, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun ContinueWatchingCard(
    entry: TvCardEntry,
    width: Dp,
    highlightDefault: Boolean
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1.0f,
        animationSpec = spring(stiffness = 450f),
        label = "cwScale"
    )
    val shape = RoundedCornerShape(10.dp)
    val showBrightBorder = focused || highlightDefault

    Box(
        modifier = Modifier
            .width(width)
            .aspectRatio(16f / 9f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(TvSurfaceElevated)
            .border(
                width = if (focused) 2.dp else if (showBrightBorder) 1.5.dp else 1.dp,
                color = if (showBrightBorder) Color.White.copy(alpha = if (focused) 1f else 0.72f) else TvCardBorder,
                shape = shape
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = entry.onClick)
            .testTag("cw_card_${entry.key}")
    ) {
        if (!entry.imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = entry.imageUrl,
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF2B1654), Color(0xFF120B24))
                        )
                    )
            ) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = TvPurpleSoft.copy(alpha = 0.35f),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 14.dp)
                        .size(56.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.55f to Color.Black.copy(alpha = 0.25f),
                        1.0f to Color.Black.copy(alpha = 0.85f)
                    )
                )
        )

        // Centered translucent Play circle overlay matching reference screenshot
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = if (focused) 0.72f else 0.50f))
                .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "Play ${entry.title}",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }

        // Bottom title + progress bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
        ) {
            Text(
                text = entry.title,
                color = TvTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
            val progress = (entry.progress ?: 0.35f).coerceIn(0.05f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color.White.copy(alpha = 0.25f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(3.dp)
                        .background(TvPurpleBright)
                )
            }
        }
    }
}

@Composable
private fun WidePosterCard(
    entry: TvCardEntry,
    width: Dp
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.06f else 1.0f,
        animationSpec = spring(stiffness = 450f),
        label = "posterScale"
    )
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier = Modifier
            .width(width)
            .aspectRatio(16f / 9f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(TvSurfaceElevated)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else TvCardBorder,
                shape = shape
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = entry.onClick)
            .testTag("poster_card_${entry.key}")
    ) {
        if (!entry.imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = entry.imageUrl,
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF28124D), Color(0xFF120B24))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = TvPurpleSoft.copy(alpha = 0.55f),
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.5f to Color.Black.copy(alpha = 0.12f),
                        1.0f to Color.Black.copy(alpha = 0.88f)
                    )
                )
        )

        // Top-right HD badge matching reference screenshot
        Surface(
            color = Color.Black.copy(alpha = 0.65f),
            shape = RoundedCornerShape(4.dp),
            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.35f)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
        ) {
            Text(
                text = entry.badge,
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }

        Text(
            text = entry.title,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 8.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun SectionActionPlaceholder(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Surface(
        color = TvSurface,
        shape = shape,
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = if (focused) Color.White else TvCardBorder
        ),
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TvPurplePrimary.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = TvPurpleSoft,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = TvTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    color = TvTextSecondary.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = TvPurplePrimary,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = actionLabel,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}
