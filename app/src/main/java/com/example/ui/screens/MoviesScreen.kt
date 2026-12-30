package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AuthorizedMovieItem
import com.example.data.model.AuthorizedMoviesFeedState
import com.example.data.model.AuthorizedMoviesUiState
import com.example.data.model.Category
import com.example.data.model.ContentType
import com.example.data.model.MovieItem
import com.example.data.repository.XtreamRepository
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.itemsIndexed
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvAtmosphericBackdrop
import com.example.ui.components.TvCategoryChip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.example.ui.theme.TvGlassBarBg
import com.example.ui.theme.TvGlassBorder
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

private const val FILTER_AUTHORIZED_FEED = "__authorized_movies_feed__"

@Composable
fun MoviesScreen(
    categories: List<Category>,
    movies: List<MovieItem>,
    selectedCategoryId: String?,
    favoriteKeys: Set<String>,
    onSelectCategory: (String?) -> Unit,
    onOpenMovie: (MovieItem) -> Unit,
    onToggleFavorite: (MovieItem) -> Unit,
    authorizedMoviesUiState: AuthorizedMoviesUiState? = null,
    onOpenAuthorizedMovie: (AuthorizedMovieItem) -> Unit = {},
    onRetryAuthorizedMovies: (Boolean) -> Unit = {},
    onSaveAuthorizedMoviesFeedUrl: (String) -> Unit = {},
    onClearAuthorizedMoviesFeedUrl: () -> Unit = {},
    onSelectAuthorizedMovieCategory: (String?) -> Unit = {},
    onAuthorizedMovieSearchChange: (String) -> Unit = {},
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onRetrySection: (() -> Unit)? = null,
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null
) {
    var showFeedConfigDialog by remember { mutableStateOf(false) }

    val (hindiMovies, marathiMovies) = remember(movies) {
        val hindi = ArrayList<MovieItem>()
        val marathi = ArrayList<MovieItem>()
        for (movie in movies) {
            if (com.example.data.remote.HindiMarathiFilter.isHindi(movie.name, movie.categoryName)) hindi.add(movie)
            if (com.example.data.remote.HindiMarathiFilter.isMarathi(movie.name, movie.categoryName)) marathi.add(movie)
        }
        hindi to marathi
    }

    val showingAuthorizedFeed = authorizedMoviesUiState != null &&
        selectedCategoryId == FILTER_AUTHORIZED_FEED ||
        (authorizedMoviesUiState != null && movies.isEmpty() && !isLoading && errorMessage == null)

    val filteredMovies = when (selectedCategoryId) {
        com.example.data.remote.HindiMarathiFilter.FILTER_HINDI -> hindiMovies
        com.example.data.remote.HindiMarathiFilter.FILTER_MARATHI -> marathiMovies
        else -> movies
    }

    val screenTitle = when {
        showingAuthorizedFeed -> stringResource(R.string.nav_movies)
        selectedCategoryId == com.example.data.remote.HindiMarathiFilter.FILTER_HINDI -> "Hindi Movies"
        selectedCategoryId == com.example.data.remote.HindiMarathiFilter.FILTER_MARATHI -> "Marathi Movies"
        else -> "Hindi & Marathi Movies"
    }

    val recentlyAddedLabel = stringResource(R.string.badge_recently_added)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
    ) {
        TvAtmosphericBackdrop(
            height = 290.dp,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 66.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = screenTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TvTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!showingAuthorizedFeed) {
                        Text(
                            text = "${filteredMovies.size} titles",
                            style = MaterialTheme.typography.labelMedium,
                            color = TvTextSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(TvGlassBarBg)
                                .border(0.75.dp, TvGlassBorder, RoundedCornerShape(50))
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    if (onRetrySection != null) {
                        TvActionButton(
                            label = stringResource(R.string.action_retry),
                            icon = Icons.Filled.Refresh,
                            isPrimary = false,
                            onClick = onRetrySection,
                            modifier = Modifier.focusProperties {
                                if (topNavFocusRequester != null) up = topNavFocusRequester
                            },
                            testTag = "movies_retry_section_button"
                        )
                    }
                    if (authorizedMoviesUiState != null) {
                        TvActionButton(
                            label = stringResource(R.string.movies_feed_button),
                            icon = Icons.Filled.Settings,
                            isPrimary = false,
                            onClick = { showFeedConfigDialog = true },
                            modifier = Modifier.focusProperties {
                                if (topNavFocusRequester != null) up = topNavFocusRequester
                            },
                            testTag = "movies_header_feed_config_button"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (movies.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "movie_cat_all") {
                        TvCategoryChip(
                            label = stringResource(R.string.action_all),
                            selected = selectedCategoryId == null,
                            onClick = { onSelectCategory(null) },
                            modifier = Modifier
                                .then(if (firstContentFocusRequester != null) Modifier.focusRequester(firstContentFocusRequester) else Modifier)
                                .focusProperties {
                                    if (topNavFocusRequester != null) up = topNavFocusRequester
                                },
                            testTag = "movie_category_all"
                        )
                    }
                    item(key = "movie_cat_hindi") {
                        TvCategoryChip(
                            label = stringResource(R.string.lang_hindi),
                            selected = selectedCategoryId == com.example.data.remote.HindiMarathiFilter.FILTER_HINDI,
                            onClick = { onSelectCategory(com.example.data.remote.HindiMarathiFilter.FILTER_HINDI) },
                            testTag = "movie_category_hindi"
                        )
                    }
                    item(key = "movie_cat_marathi") {
                        TvCategoryChip(
                            label = stringResource(R.string.lang_marathi),
                            selected = selectedCategoryId == com.example.data.remote.HindiMarathiFilter.FILTER_MARATHI,
                            onClick = { onSelectCategory(com.example.data.remote.HindiMarathiFilter.FILTER_MARATHI) },
                            testTag = "movie_category_marathi"
                        )
                    }
                    if (authorizedMoviesUiState != null) {
                        item(key = "movie_cat_authorized_feed") {
                            val feedCount = (authorizedMoviesUiState.loadState as? AuthorizedMoviesFeedState.Loaded)?.movies?.size
                            TvCategoryChip(
                                label = if (feedCount != null) "${stringResource(R.string.movies_feed_chip)} ($feedCount)"
                                else stringResource(R.string.movies_feed_chip),
                                selected = selectedCategoryId == FILTER_AUTHORIZED_FEED,
                                onClick = { onSelectCategory(FILTER_AUTHORIZED_FEED) },
                                testTag = "movie_category_authorized_feed"
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            if (isLoading && movies.isEmpty() && selectedCategoryId != FILTER_AUTHORIZED_FEED) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = com.example.ui.theme.TvBadgeRed,
                            strokeWidth = 3.dp
                        )
                        Text(
                            text = stringResource(R.string.loading_movies),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvTextSecondary
                        )
                    }
                }
            } else if (showingAuthorizedFeed && authorizedMoviesUiState != null) {
                AuthorizedMoviesFeedContent(
                    uiState = authorizedMoviesUiState,
                    onRetry = onRetryAuthorizedMovies,
                    onOpenConfig = { showFeedConfigDialog = true },
                    onSelectCategory = onSelectAuthorizedMovieCategory,
                    onSearchQueryChange = onAuthorizedMovieSearchChange,
                    onOpenMovie = onOpenAuthorizedMovie,
                    topNavFocusRequester = topNavFocusRequester,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (filteredMovies.isEmpty()) {
                EmptyStatePanel(
                    icon = Icons.Filled.Movie,
                    title = if (errorMessage != null) "Movies Unavailable" else stringResource(R.string.empty_category_title),
                    subtitle = errorMessage ?: stringResource(R.string.empty_category_body),
                    actionLabel = if (onRetrySection != null && (errorMessage != null || movies.isEmpty())) {
                        stringResource(R.string.action_retry_provider)
                    } else null,
                    onAction = if (errorMessage != null || movies.isEmpty()) onRetrySection else null,
                    actionFocusRequester = firstContentFocusRequester,
                    upFocusRequester = topNavFocusRequester
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 198.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(
                        items = filteredMovies,
                        key = { idx, m -> "${m.streamId}_$idx" },
                        contentType = { _, _ -> "movie_widescreen_card" }
                    ) { index, movie ->
                        val isFav = XtreamRepository.compositeKey(ContentType.MOVIE, movie.streamId) in favoriteKeys
                        MediaPosterCard(
                            title = movie.name,
                            subtitle = null,
                            imageUrl = movie.backdropUrl ?: movie.posterUrl,
                            bottomCenterBadge = if (index < 6) recentlyAddedLabel else null,
                            aspectRatio = 16f / 9f,
                            cardWidth = null,
                            fallbackIcon = Icons.Filled.Movie,
                            isFavorite = isFav,
                            showSubtitleBelow = false,
                            onFavoriteClick = { onToggleFavorite(movie) },
                            testTag = "movie_card_${movie.streamId}",
                            onClick = { onOpenMovie(movie) }
                        )
                    }
                }
            }
        }
    }

    if (showFeedConfigDialog && authorizedMoviesUiState != null) {
        AuthorizedMoviesFeedConfigDialog(
            initialUrl = authorizedMoviesUiState.feedUrl,
            onSave = { url ->
                showFeedConfigDialog = false
                onSaveAuthorizedMoviesFeedUrl(url)
            },
            onClear = {
                showFeedConfigDialog = false
                onClearAuthorizedMoviesFeedUrl()
            },
            onDismiss = { showFeedConfigDialog = false }
        )
    }
}

