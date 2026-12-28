package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DevicePerformanceProfile
import com.example.data.model.LiveChannel
import com.example.data.model.MovieItem
import com.example.data.model.SeriesItem
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Alignment
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TvAtmosphericBackdrop
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

/**
 * Curated category view for Kids, Music, and Sports tabs backed directly by the
 * connected Xtream catalog (matching category names and titles).
 */
@Composable
fun CuratedSectionScreen(
    title: String,
    subtitle: String,
    icon: ImageVector,
    liveChannels: List<LiveChannel>,
    movies: List<MovieItem>,
    series: List<SeriesItem>,
    onPlayLive: (LiveChannel, List<LiveChannel>) -> Unit,
    onOpenMovie: (MovieItem) -> Unit,
    onOpenSeries: (SeriesItem) -> Unit
) {
    val rowCap = DevicePerformanceProfile.homeRowItemLimit * 2
    val visibleLive = remember(liveChannels, rowCap) { liveChannels.take(rowCap) }
    val visibleMovies = remember(movies, rowCap) { movies.take(rowCap) }
    val visibleSeries = remember(series, rowCap) { series.take(rowCap) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
    ) {
        TvAtmosphericBackdrop(
            height = 300.dp,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(top = 68.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "header") {
                Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = TvTextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TvTextSecondary
                    )
                }
            }

            if (liveChannels.isNotEmpty()) {
                item(key = "curated_live", contentType = "curated_row") {
                    SectionHeader(
                        title = "Live $title Channels",
                        trailingText = "${liveChannels.size} channels",
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(visibleLive, key = { "cl_${it.streamId}" }, contentType = { "landscape_card" }) { ch ->
                            MediaPosterCard(
                                title = ch.name,
                                subtitle = null,
                                imageUrl = ch.iconUrl,
                                badgeText = "LIVE",
                                isLive = true,
                                cardWidth = 204.dp,
                                showSubtitleBelow = false,
                                fallbackIcon = Icons.Filled.LiveTv,
                                onClick = { onPlayLive(ch, liveChannels) }
                            )
                        }
                    }
                }
            }

            if (movies.isNotEmpty()) {
                item(key = "curated_movies", contentType = "curated_row") {
                    SectionHeader(
                        title = "$title Movies",
                        trailingText = "${movies.size} movies",
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(visibleMovies, key = { "cm_${it.streamId}" }, contentType = { "widescreen_card" }) { movie ->
                            MediaPosterCard(
                                title = movie.name,
                                subtitle = null,
                                imageUrl = movie.backdropUrl ?: movie.posterUrl,
                                aspectRatio = 16f / 9f,
                                cardWidth = 208.dp,
                                showSubtitleBelow = false,
                                fallbackIcon = Icons.Filled.Movie,
                                onClick = { onOpenMovie(movie) }
                            )
                        }
                    }
                }
            }

            if (series.isNotEmpty()) {
                item(key = "curated_series", contentType = "curated_row") {
                    SectionHeader(
                        title = "$title Shows",
                        trailingText = "${series.size} shows",
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(visibleSeries, key = { "cs_${it.seriesId}" }, contentType = { "widescreen_card" }) { item ->
                            MediaPosterCard(
                                title = item.name,
                                subtitle = null,
                                imageUrl = item.backdropUrl ?: item.coverUrl,
                                aspectRatio = 16f / 9f,
                                cardWidth = 208.dp,
                                showSubtitleBelow = false,
                                fallbackIcon = Icons.Filled.Tv,
                                onClick = { onOpenSeries(item) }
                            )
                        }
                    }
                }
            }

            if (liveChannels.isEmpty() && movies.isEmpty() && series.isEmpty()) {
                item(key = "curated_empty") {
                    EmptyStatePanel(
                        icon = icon,
                        title = "No $title Titles Found",
                        subtitle = stringResource(R.string.empty_category_body)
                    )
                }
            }
        }
    }
}
