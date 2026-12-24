package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DevicePerformanceProfile
import com.example.data.model.ContentType
import com.example.data.model.LiveChannel
import com.example.data.model.MovieItem
import com.example.data.model.SeriesItem
import com.example.data.repository.CatalogSnapshot
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TvCategoryChip
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvCrimson
import com.example.ui.theme.TvFocusRing
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvSurfaceElevated
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

@Composable
fun SearchScreen(
    snapshot: CatalogSnapshot,
    query: String,
    activeFilter: ContentType?,
    onQueryChange: (String) -> Unit,
    onFilterChange: (ContentType?) -> Unit,
    onPlayLive: (LiveChannel, List<LiveChannel>) -> Unit,
    onOpenMovie: (MovieItem) -> Unit,
    onOpenSeries: (SeriesItem) -> Unit,
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null
) {
    val cleanQuery = query.trim()
    val maxResults = if (DevicePerformanceProfile.isConstrainedDevice) 24 else 40

    var searchResults by remember {
        mutableStateOf(Triple(emptyList<LiveChannel>(), emptyList<MovieItem>(), emptyList<SeriesItem>()))
    }
    LaunchedEffect(snapshot, cleanQuery, activeFilter, maxResults) {
        if (cleanQuery.isEmpty()) {
            searchResults = Triple(emptyList(), emptyList(), emptyList())
            return@LaunchedEffect
        }
        // Debounce keystrokes so Fire TV remote / on-screen keyboard typing stays completely smooth
        delay(180L)
        searchResults = withContext(Dispatchers.Default) {
            val live = if (activeFilter != null && activeFilter != ContentType.LIVE) {
                emptyList()
            } else {
                snapshot.liveChannels.asSequence()
                    .filter { it.name.contains(cleanQuery, ignoreCase = true) || it.categoryName.contains(cleanQuery, ignoreCase = true) }
                    .take(maxResults)
                    .toList()
            }
            val movies = if (activeFilter != null && activeFilter != ContentType.MOVIE) {
                emptyList()
            } else {
                snapshot.movies.asSequence()
                    .filter { it.name.contains(cleanQuery, ignoreCase = true) || it.categoryName.contains(cleanQuery, ignoreCase = true) }
                    .take(maxResults)
                    .toList()
            }
            val series = if (activeFilter != null && activeFilter != ContentType.SERIES) {
                emptyList()
            } else {
                snapshot.series.asSequence()
                    .filter { it.name.contains(cleanQuery, ignoreCase = true) || it.categoryName.contains(cleanQuery, ignoreCase = true) }
                    .take(maxResults)
                    .toList()
            }
            Triple(live, movies, series)
        }
    }
    val (matchingLive, matchingMovies, matchingSeries) = searchResults

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
            .navigationBarsPadding()
            .padding(top = 90.dp, start = 24.dp, end = 24.dp)
    ) {
        Text(
            text = stringResource(R.string.nav_search),
            style = MaterialTheme.typography.headlineLarge,
            color = TvTextPrimary
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(stringResource(R.string.search_placeholder), color = TvTextMuted) },
            singleLine = true,
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = null, tint = TvTextSecondary)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }, modifier = Modifier.testTag("search_clear_button")) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = TvTextSecondary)
                    }
                }
            },
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = TvFocusRing,
                unfocusedBorderColor = TvCardBorder,
                focusedTextColor = TvTextPrimary,
                unfocusedTextColor = TvTextPrimary,
                focusedContainerColor = TvSurfaceElevated,
                unfocusedContainerColor = TvSurfaceElevated,
                cursorColor = TvCrimson
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (firstContentFocusRequester != null) Modifier.focusRequester(firstContentFocusRequester) else Modifier)
                .focusProperties {
                    if (topNavFocusRequester != null) up = topNavFocusRequester
                }
                .testTag("search_query_input")
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvCategoryChip(
                label = stringResource(R.string.action_all),
                selected = activeFilter == null,
                onClick = { onFilterChange(null) },
                testTag = "search_filter_all"
            )
            TvCategoryChip(
                label = stringResource(R.string.nav_digital_tv),
                selected = activeFilter == ContentType.LIVE,
                onClick = { onFilterChange(ContentType.LIVE) },
                testTag = "search_filter_live"
            )
            TvCategoryChip(
                label = stringResource(R.string.nav_movies),
                selected = activeFilter == ContentType.MOVIE,
                onClick = { onFilterChange(ContentType.MOVIE) },
                testTag = "search_filter_movies"
            )
            TvCategoryChip(
                label = stringResource(R.string.nav_shows),
                selected = activeFilter == ContentType.SERIES,
                onClick = { onFilterChange(ContentType.SERIES) },
                testTag = "search_filter_series"
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        if (cleanQuery.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.Search,
                title = stringResource(R.string.search_empty_title),
                subtitle = stringResource(R.string.search_empty_subtitle)
            )
        } else if (matchingLive.isEmpty() && matchingMovies.isEmpty() && matchingSeries.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.Search,
                title = stringResource(R.string.search_no_results),
                subtitle = "Try a different keyword or filter."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                if (matchingLive.isNotEmpty()) {
                    item(key = "s_live", contentType = "search_row") {
                        SectionHeader("Live TV Results", "${matchingLive.size}")
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            items(matchingLive, key = { it.streamId }, contentType = { "landscape_card" }) { ch ->
                                MediaPosterCard(
                                    title = ch.name,
                                    subtitle = ch.categoryName,
                                    imageUrl = ch.iconUrl,
                                    badgeText = "LIVE",
                                    isLive = true,
                                    cardWidth = 196.dp,
                                    fallbackIcon = Icons.Filled.LiveTv,
                                    onClick = { onPlayLive(ch, matchingLive) }
                                )
                            }
                        }
                    }
                }
                if (matchingMovies.isNotEmpty()) {
                    item(key = "s_movies", contentType = "search_row") {
                        SectionHeader("Movie Results", "${matchingMovies.size}")
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            items(matchingMovies, key = { it.streamId }, contentType = { "portrait_card" }) { movie ->
                                MediaPosterCard(
                                    title = movie.name,
                                    subtitle = movie.year ?: movie.categoryName,
                                    imageUrl = movie.posterUrl ?: movie.backdropUrl,
                                    aspectRatio = 2f / 3f,
                                    cardWidth = 156.dp,
                                    fallbackIcon = Icons.Filled.Movie,
                                    onClick = { onOpenMovie(movie) }
                                )
                            }
                        }
                    }
                }
                if (matchingSeries.isNotEmpty()) {
                    item(key = "s_series", contentType = "search_row") {
                        SectionHeader("Series Results", "${matchingSeries.size}")
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            items(matchingSeries, key = { it.seriesId }, contentType = { "portrait_card" }) { series ->
                                MediaPosterCard(
                                    title = series.name,
                                    subtitle = series.categoryName,
                                    imageUrl = series.coverUrl ?: series.backdropUrl,
                                    aspectRatio = 2f / 3f,
                                    cardWidth = 156.dp,
                                    fallbackIcon = Icons.Filled.Tv,
                                    onClick = { onOpenSeries(series) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
