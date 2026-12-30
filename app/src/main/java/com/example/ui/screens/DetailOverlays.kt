package com.example.ui.screens

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.local.DevicePerformanceProfile
import com.example.data.model.EpisodeItem
import com.example.data.model.MovieDetails
import com.example.data.model.MovieItem
import com.example.data.model.SeriesDetails
import com.example.data.model.SeriesItem
import com.example.ui.DetailUiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PosterArtwork
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvCategoryChip
import com.example.ui.components.TvFocusableCard
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvCrimson
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val EPISODE_LIST_OFFSET = 2

private val MovieDetailScrimBrush = Brush.horizontalGradient(
    0.0f to TvObsidian.copy(alpha = 0.98f),
    0.55f to TvObsidian.copy(alpha = 0.88f),
    1.0f to TvObsidian.copy(alpha = 0.42f)
)
private val SeriesDetailScrimBrush = Brush.verticalGradient(
    0.0f to TvObsidian.copy(alpha = 0.90f),
    0.45f to TvObsidian.copy(alpha = 0.92f),
    1.0f to TvObsidian
)

@Composable
fun MovieDetailsOverlay(
    movie: MovieItem,
    detailsState: DetailUiState<MovieDetails>,
    isFavorite: Boolean,
    onPlay: (MovieDetails?) -> Unit,
    onToggleFavorite: () -> Unit,
    onRetry: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val loaded = (detailsState as? DetailUiState.Loaded)?.data
    val backdropUrl = loaded?.backdropUrl ?: movie.backdropUrl ?: movie.posterUrl
    val title = loaded?.name ?: movie.name
    val rating = loaded?.rating?.takeIf { it.isNotBlank() } ?: movie.rating
    val yearOrDate = loaded?.releaseDate?.takeIf { it.isNotBlank() } ?: movie.year.orEmpty()
    val genre = loaded?.genre?.takeIf { it.isNotBlank() } ?: movie.categoryName

    val context = LocalContext.current
    val playFocusRequester = remember { FocusRequester() }
    LaunchedEffect(movie.streamId) {
        delay(60L)
        runCatching { playFocusRequester.requestFocus() }
    }
    val backdropRequest = remember(context, backdropUrl) {
        backdropUrl?.takeIf { it.isNotBlank() }?.let { url ->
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
            .focusGroup()
    ) {
        if (backdropRequest != null) {
            AsyncImage(
                model = backdropRequest,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                filterQuality = if (DevicePerformanceProfile.isConstrainedDevice) FilterQuality.Low else FilterQuality.Medium,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MovieDetailScrimBrush)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 20.dp)
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("movie_details_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = TvTextPrimary
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Column(modifier = Modifier.widthIn(max = 640.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.displaySmall,
                    color = TvTextPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!rating.isNullOrBlank()) {
                        MetadataPill("★ $rating")
                    }
                    if (yearOrDate.isNotBlank()) {
                        MetadataPill(yearOrDate)
                    }
                    if (!loaded?.duration.isNullOrBlank()) {
                        MetadataPill(loaded!!.duration)
                    }
                    MetadataPill(genre)
                }

                Spacer(modifier = Modifier.height(18.dp))

                when (detailsState) {
                    is DetailUiState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(color = TvCrimson, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Loading movie details…", style = MaterialTheme.typography.bodyMedium, color = TvTextSecondary)
                        }
                    }
                    is DetailUiState.Loaded -> {
                        Text(
                            text = detailsState.data.plot,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TvTextSecondary
                        )
                        if (detailsState.data.cast.isNotBlank()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Cast: ${detailsState.data.cast}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TvTextMuted
                            )
                        }
                        if (detailsState.data.director.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Director: ${detailsState.data.director}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TvTextMuted
                            )
                        }
                    }
                    is DetailUiState.Error -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = detailsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TvTextSecondary
                            )
                            if (onRetry != null) {
                                TvActionButton(
                                    label = stringResource(R.string.action_retry),
                                    icon = Icons.Filled.Refresh,
                                    isPrimary = false,
                                    onClick = onRetry,
                                    testTag = "movie_details_retry_button"
                                )
                            }
                        }
                    }
                    DetailUiState.Idle -> Unit
                }

                Spacer(modifier = Modifier.height(26.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    TvActionButton(
                        label = stringResource(R.string.action_play),
                        icon = Icons.Filled.PlayArrow,
                        isPrimary = true,
                        onClick = { onPlay(loaded) },
                        modifier = Modifier
                            .widthIn(min = 180.dp)
                            .focusRequester(playFocusRequester),
                        testTag = "movie_details_play_button"
                    )
                    TvActionButton(
                        label = if (isFavorite) stringResource(R.string.action_favorited) else stringResource(R.string.action_favorite),
                        icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        isPrimary = false,
                        onClick = onToggleFavorite,
                        testTag = "movie_details_favorite_button"
                    )
                }
            }
        }
    }
}

@Composable
fun SeriesDetailsOverlay(
    series: SeriesItem,
    detailsState: DetailUiState<SeriesDetails>,
    isFavorite: Boolean,
    onPlayEpisode: (seriesId: String, seriesName: String, episode: EpisodeItem, seasonEpisodes: List<EpisodeItem>) -> Unit,
    onToggleFavorite: () -> Unit,
    onRetry: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val loaded = (detailsState as? DetailUiState.Loaded)?.data
    val backdropUrl = loaded?.backdropUrl ?: series.backdropUrl ?: series.coverUrl
    var selectedSeasonIndex by remember(loaded?.seriesId) { mutableIntStateOf(0) }
    var newestFirst by remember(loaded?.seriesId) { mutableStateOf(true) }
    val seasonsList = loaded?.seasons.orEmpty()
    val activeSeason = seasonsList.getOrNull(selectedSeasonIndex.coerceIn(0, (seasonsList.size - 1).coerceAtLeast(0)))
    val latestEpisodeId = activeSeason?.episodes?.firstOrNull()?.id
    val displayedEpisodes = remember(activeSeason?.seasonNumber, activeSeason?.episodes, newestFirst) {
        val list = activeSeason?.episodes.orEmpty()
        if (newestFirst) list else list.asReversed()
    }
    val chronologicalEpisodes = remember(activeSeason?.seasonNumber, activeSeason?.episodes) {
        activeSeason?.episodes.orEmpty().asReversed()
    }

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val backFocusRequester = remember { FocusRequester() }
    val sortFocusRequester = remember { FocusRequester() }
    var focusedEpisodeIndex by remember { mutableIntStateOf(-1) }
    var pendingFocusIndex by remember { mutableIntStateOf(-1) }
    var focusArea by remember { mutableIntStateOf(0) } // 0=header, 1=seasons/sort, 2=episodes
    val episodeFocusRequesters = remember(activeSeason?.seasonNumber, newestFirst) {
        HashMap<Int, FocusRequester>()
    }

    // Single coordinator coroutine for programmatic episode focus — eliminates per-row LaunchedEffect churn on D-pad scroll
    LaunchedEffect(pendingFocusIndex, activeSeason?.seasonNumber, newestFirst) {
        val target = pendingFocusIndex
        if (target < 0) return@LaunchedEffect
        var requester = episodeFocusRequesters[target]
        if (requester == null) {
            delay(16L)
            requester = episodeFocusRequesters[target]
        }
        if (requester != null) {
            runCatching { requester.requestFocus() }
        }
        pendingFocusIndex = -1
    }

    // Request initial focus inside the overlay immediately so Fire TV remote never stays on background screen
    LaunchedEffect(Unit) {
        delay(50L)
        runCatching { backFocusRequester.requestFocus() }
    }
    LaunchedEffect(loaded?.seriesId, detailsState is DetailUiState.Loaded) {
        if (detailsState is DetailUiState.Loaded && displayedEpisodes.isNotEmpty()) {
            delay(80L)
            pendingFocusIndex = 0
            focusArea = 2
        }
    }

    fun focusAndScrollToEpisode(targetIndex: Int) {
        val safeIdx = targetIndex.coerceIn(0, (displayedEpisodes.size - 1).coerceAtLeast(0))
        if (displayedEpisodes.isEmpty()) return
        val lazyIdx = EPISODE_LIST_OFFSET + safeIdx
        val visibleInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == lazyIdx }
        val viewportEnd = listState.layoutInfo.viewportEndOffset
        val needsScroll = visibleInfo == null ||
            visibleInfo.offset < listState.layoutInfo.viewportStartOffset ||
            (visibleInfo.offset + visibleInfo.size) > viewportEnd
        scope.launch {
            if (needsScroll) {
                // Keep the focused episode comfortably visible away from the Fire TV bottom overscan edge
                if (safeIdx > focusedEpisodeIndex) {
                    listState.scrollToItem((lazyIdx - 2).coerceAtLeast(0))
                } else {
                    listState.scrollToItem(lazyIdx)
                }
            }
            pendingFocusIndex = safeIdx
        }
    }

    val backdropRequest = remember(context, backdropUrl) {
        backdropUrl?.takeIf { it.isNotBlank() }?.let { url ->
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
            .focusGroup()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = keyEvent.nativeKeyEvent.keyCode
                when (code) {
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        val activeEp = if (pendingFocusIndex >= 0) pendingFocusIndex else focusedEpisodeIndex
                        when {
                            displayedEpisodes.isEmpty() -> {
                                if (listState.canScrollForward) {
                                    scope.launch { listState.scrollBy(220f) }
                                    true
                                } else {
                                    focusManager.moveFocus(FocusDirection.Down)
                                    true
                                }
                            }
                            focusArea == 2 && activeEp >= 0 -> {
                                val next = activeEp + 1
                                if (next < displayedEpisodes.size) {
                                    focusAndScrollToEpisode(next)
                                }
                                // Always consume at bottom so focus NEVER escapes behind the overlay
                                true
                            }
                            focusArea == 1 -> {
                                focusAndScrollToEpisode(0)
                                true
                            }
                            focusArea == 0 && seasonsList.isNotEmpty() -> {
                                scope.launch {
                                    listState.scrollToItem(1)
                                    delay(16L)
                                    runCatching { sortFocusRequester.requestFocus() }
                                }
                                true
                            }
                            else -> {
                                if (!focusManager.moveFocus(FocusDirection.Down) && listState.canScrollForward) {
                                    scope.launch { listState.scrollBy(220f) }
                                }
                                true
                            }
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        val activeEp = if (pendingFocusIndex >= 0) pendingFocusIndex else focusedEpisodeIndex
                        when {
                            focusArea == 2 && activeEp > 0 -> {
                                focusAndScrollToEpisode(activeEp - 1)
                                true
                            }
                            focusArea == 2 && activeEp == 0 -> {
                                scope.launch {
                                    listState.scrollToItem(0)
                                    delay(16L)
                                    runCatching { sortFocusRequester.requestFocus() }
                                }
                                true
                            }
                            focusArea == 1 -> {
                                scope.launch {
                                    listState.scrollToItem(0)
                                    delay(16L)
                                    runCatching { backFocusRequester.requestFocus() }
                                }
                                true
                            }
                            else -> {
                                if (listState.canScrollBackward) {
                                    scope.launch { listState.scrollBy(-220f) }
                                }
                                true
                            }
                        }
                    }
                    else -> false
                }
            }
    ) {
        if (backdropRequest != null) {
            AsyncImage(
                model = backdropRequest,
                contentDescription = series.name,
                contentScale = ContentScale.Crop,
                filterQuality = if (DevicePerformanceProfile.isConstrainedDevice) FilterQuality.Low else FilterQuality.Medium,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SeriesDetailScrimBrush)
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 32.dp, end = 32.dp, top = 18.dp, bottom = 52.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "series_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .focusRequester(backFocusRequester)
                            .onFocusChanged { if (it.isFocused) { focusArea = 0; focusedEpisodeIndex = -1 } }
                            .testTag("series_details_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = TvTextPrimary
                        )
                    }
                    TvActionButton(
                        label = if (isFavorite) stringResource(R.string.action_favorited) else stringResource(R.string.action_favorite),
                        icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        onClick = onToggleFavorite,
                        modifier = Modifier.onFocusChanged {
                            if (it.hasFocus) { focusArea = 0; focusedEpisodeIndex = -1 }
                        },
                        testTag = "series_details_favorite_button"
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Column(modifier = Modifier.widthIn(max = 720.dp)) {
                    Text(
                        text = loaded?.name ?: series.name,
                        style = MaterialTheme.typography.displaySmall,
                        color = TvTextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val rating = loaded?.rating?.takeIf { it.isNotBlank() } ?: series.rating
                        if (rating.isNotBlank()) MetadataPill("★ $rating")
                        val date = loaded?.releaseDate?.takeIf { it.isNotBlank() } ?: series.releaseDate
                        if (date.isNotBlank()) MetadataPill(date)
                        MetadataPill(loaded?.genre?.ifBlank { series.categoryName } ?: series.categoryName)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = loaded?.plot ?: series.plot.ifBlank { "Explore episodes by season below." },
                        style = MaterialTheme.typography.bodyLarge,
                        color = TvTextSecondary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            when (detailsState) {
                is DetailUiState.Idle, is DetailUiState.Loading -> {
                    item(key = "series_loading") {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 20.dp)) {
                            CircularProgressIndicator(color = TvCrimson, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Loading seasons & episodes…", style = MaterialTheme.typography.bodyLarge, color = TvTextSecondary)
                        }
                    }
                }
                is DetailUiState.Error -> {
                    item(key = "series_error") {
                        EmptyStatePanel(
                            icon = Icons.Filled.Tv,
                            title = "Could Not Load Episodes",
                            subtitle = detailsState.message,
                            actionLabel = if (onRetry != null) stringResource(R.string.action_retry) else null,
                            onAction = onRetry
                        )
                    }
                }
                is DetailUiState.Loaded -> {
                    val seasons = detailsState.data.seasons
                    if (seasons.isEmpty()) {
                        item(key = "no_episodes") {
                            EmptyStatePanel(
                                icon = Icons.Filled.Tv,
                                title = "No Episodes Available",
                                subtitle = "Your provider did not list episodes for this series yet."
                            )
                        }
                    } else if (activeSeason != null) {
                        item(key = "season_selector") {
                            Text(
                                text = stringResource(R.string.section_seasons),
                                style = MaterialTheme.typography.titleLarge,
                                color = TvTextPrimary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(seasons.size) { index ->
                                    val season = seasons[index]
                                    TvCategoryChip(
                                        label = "${season.title} (${season.episodes.size})",
                                        selected = index == selectedSeasonIndex,
                                        onClick = {
                                            selectedSeasonIndex = index
                                            focusedEpisodeIndex = -1
                                            pendingFocusIndex = -1
                                            scope.launch { listState.scrollToItem(0) }
                                        },
                                        modifier = Modifier.onFocusChanged {
                                            if (it.hasFocus) { focusArea = 1; focusedEpisodeIndex = -1 }
                                        },
                                        testTag = "season_chip_${season.seasonNumber}"
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.section_episodes),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TvTextPrimary
                                )
                                TvActionButton(
                                    label = stringResource(
                                        if (newestFirst) R.string.sort_newest_first else R.string.sort_oldest_first
                                    ),
                                    icon = Icons.Filled.SwapVert,
                                    isPrimary = false,
                                    onClick = {
                                        newestFirst = !newestFirst
                                        focusedEpisodeIndex = -1
                                        pendingFocusIndex = -1
                                    },
                                    modifier = Modifier
                                        .focusRequester(sortFocusRequester)
                                        .onFocusChanged {
                                            if (it.hasFocus) { focusArea = 1; focusedEpisodeIndex = -1 }
                                        },
                                    testTag = "episode_sort_toggle"
                                )
                            }
                        }

                        itemsIndexed(
                            items = displayedEpisodes,
                            key = { idx, ep -> "${ep.id}_$idx" },
                            contentType = { _, _ -> "episode_card" }
                        ) { epIndex, ep ->
                            val isLatest = ep.id == latestEpisodeId
                            val rowFocusRequester = remember(ep.id) { FocusRequester() }
                            DisposableEffect(ep.id, epIndex, episodeFocusRequesters) {
                                episodeFocusRequesters[epIndex] = rowFocusRequester
                                onDispose {
                                    if (episodeFocusRequesters[epIndex] === rowFocusRequester) {
                                        episodeFocusRequesters.remove(epIndex)
                                    }
                                }
                            }
                            TvFocusableCard(
                                onClick = {
                                    onPlayEpisode(
                                        detailsState.data.seriesId,
                                        detailsState.data.name,
                                        ep,
                                        chronologicalEpisodes
                                    )
                                },
                                backgroundColor = TvSurface,
                                cornerRadius = 14.dp,
                                focusScale = 1.02f,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 96.dp)
                                    .focusRequester(rowFocusRequester)
                                    .onFocusChanged {
                                        if (it.hasFocus) {
                                            focusArea = 2
                                            focusedEpisodeIndex = epIndex
                                        }
                                    }
                                    .testTag("episode_row_${ep.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PosterArtwork(
                                        imageUrl = ep.coverUrl,
                                        title = ep.title,
                                        fallbackIcon = Icons.Filled.PlayArrow,
                                        modifier = Modifier
                                            .width(126.dp)
                                            .height(72.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (isLatest) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(TvCrimson)
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.badge_latest),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "E${ep.episodeNum} • ${ep.title}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TvTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                        }
                                        if (ep.airDateLabel.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Schedule,
                                                    contentDescription = null,
                                                    tint = if (isLatest) TvCrimson else TvTextMuted,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = ep.airDateLabel,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (isLatest) TvTextPrimary else TvTextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (ep.plot.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = ep.plot,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TvTextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (ep.duration.isNotBlank()) {
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = ep.duration,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = TvTextMuted,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = stringResource(R.string.action_play),
                                        tint = TvCrimson,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataPill(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .border(1.dp, TvCardBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = TvTextPrimary
        )
    }
}
