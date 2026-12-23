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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Category
import com.example.data.model.ContentType
import com.example.data.model.MovieItem
import com.example.data.repository.XtreamRepository
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.TvCategoryChip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvSurfaceElevated
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

@Composable
fun MoviesScreen(
    categories: List<Category>,
    movies: List<MovieItem>,
    selectedCategoryId: String?,
    favoriteKeys: Set<String>,
    onSelectCategory: (String?) -> Unit,
    onOpenMovie: (MovieItem) -> Unit,
    onToggleFavorite: (MovieItem) -> Unit,
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null
) {
    val (hindiMovies, marathiMovies) = remember(movies) {
        val hindi = ArrayList<MovieItem>()
        val marathi = ArrayList<MovieItem>()
        for (movie in movies) {
            if (com.example.data.remote.HindiMarathiFilter.isHindi(movie.name, movie.categoryName)) hindi.add(movie)
            if (com.example.data.remote.HindiMarathiFilter.isMarathi(movie.name, movie.categoryName)) marathi.add(movie)
        }
        hindi to marathi
    }
    val filteredMovies = when (selectedCategoryId) {
        com.example.data.remote.HindiMarathiFilter.FILTER_HINDI -> hindiMovies
        com.example.data.remote.HindiMarathiFilter.FILTER_MARATHI -> marathiMovies
        else -> movies
    }

    val screenTitle = when (selectedCategoryId) {
        com.example.data.remote.HindiMarathiFilter.FILTER_HINDI -> "Hindi Movies"
        com.example.data.remote.HindiMarathiFilter.FILTER_MARATHI -> "Marathi Movies"
        else -> "Hindi & Marathi Movies"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
            .navigationBarsPadding()
            .padding(top = 86.dp)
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
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${filteredMovies.size} titles",
                style = MaterialTheme.typography.labelMedium,
                color = TvTextSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(TvSurfaceElevated)
                    .border(0.75.dp, TvCardBorder, RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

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
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (filteredMovies.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.Movie,
                title = stringResource(R.string.empty_category_title),
                subtitle = stringResource(R.string.empty_category_body)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 152.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredMovies, key = { it.streamId }, contentType = { "movie_poster_card" }) { movie ->
                    val isFav = XtreamRepository.compositeKey(ContentType.MOVIE, movie.streamId) in favoriteKeys
                    MediaPosterCard(
                        title = movie.name,
                        subtitle = movie.year ?: movie.categoryName,
                        imageUrl = movie.posterUrl ?: movie.backdropUrl,
                        badgeText = movie.rating?.let { "★ $it" },
                        aspectRatio = 2f / 3f,
                        cardWidth = 160.dp,
                        fallbackIcon = Icons.Filled.Movie,
                        isFavorite = isFav,
                        onFavoriteClick = { onToggleFavorite(movie) },
                        testTag = "movie_card_${movie.streamId}",
                        onClick = { onOpenMovie(movie) }
                    )
                }
            }
        }
    }
}
