package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Category
import com.example.data.model.ContentType
import com.example.data.model.LiveChannel
import com.example.data.model.SeriesItem
import com.example.data.remote.HindiMarathiFilter
import com.example.data.repository.XtreamRepository
import com.example.ui.components.ChannelLogoTile
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.TvCategoryChip
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvSurfaceElevated
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

private val CountPillShape = RoundedCornerShape(50)

@Composable
fun SeriesScreen(
    categories: List<Category>,
    seriesList: List<SeriesItem>,
    liveChannels: List<LiveChannel>,
    selectedCategoryId: String?,
    selectedChannelId: String?,
    favoriteKeys: Set<String>,
    onSelectCategory: (String?) -> Unit,
    onSelectChannel: (String?) -> Unit,
    onOpenSeries: (SeriesItem) -> Unit,
    onToggleFavorite: (SeriesItem) -> Unit,
    precomputedChannelGroups: List<SerialChannelGroup>? = null,
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null
) {
    // Return smoothly from inside a channel box back to the Popular Channels box grid
    BackHandler(enabled = selectedChannelId != null) {
        onSelectChannel(null)
    }

    val allGroups = precomputedChannelGroups ?: remember(seriesList, liveChannels) {
        SerialChannelCatalog.buildChannelGroups(seriesList, liveChannels)
    }

    val channelGroups = remember(allGroups, selectedCategoryId) {
        when (selectedCategoryId) {
            HindiMarathiFilter.FILTER_HINDI -> allGroups.filter { !it.brand.isMarathi }
            HindiMarathiFilter.FILTER_MARATHI -> allGroups.filter { it.brand.isMarathi }
            else -> allGroups
        }
    }

    val filteredSeriesCount = remember(channelGroups) {
        channelGroups.sumOf { it.series.size }
    }

    val activeChannelGroup = remember(channelGroups, selectedChannelId) {
        if (selectedChannelId == null) null else channelGroups.firstOrNull { it.brand.id == selectedChannelId }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
            .navigationBarsPadding()
            .padding(top = 86.dp)
    ) {
        if (activeChannelGroup != null) {
            // Inside selected channel box — show all serials belonging to that channel
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onSelectChannel(null) },
                    modifier = Modifier
                        .then(if (firstContentFocusRequester != null) Modifier.focusRequester(firstContentFocusRequester) else Modifier)
                        .focusProperties {
                            if (topNavFocusRequester != null) up = topNavFocusRequester
                        }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = TvTextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                if (!activeChannelGroup.logoUrl.isNullOrBlank()) {
                    ChannelLogoTile(
                        imageUrl = activeChannelGroup.logoUrl,
                        channelName = activeChannelGroup.brand.displayName,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeChannelGroup.brand.displayName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = TvTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeChannelGroup.brand.tagline,
                        style = MaterialTheme.typography.labelMedium,
                        color = activeChannelGroup.brand.accent
                    )
                }
                Text(
                    text = "${activeChannelGroup.series.size} shows",
                    style = MaterialTheme.typography.labelMedium,
                    color = TvTextSecondary,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .clip(CountPillShape)
                        .background(TvSurfaceElevated)
                        .border(0.75.dp, TvCardBorder, CountPillShape)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 152.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(activeChannelGroup.series, key = { it.seriesId }, contentType = { "series_poster_card" }) { series ->
                    val isFav = XtreamRepository.compositeKey(ContentType.SERIES, series.seriesId) in favoriteKeys
                    MediaPosterCard(
                        title = series.name,
                        subtitle = series.genre.ifBlank { series.categoryName },
                        imageUrl = series.coverUrl ?: series.backdropUrl,
                        badgeText = series.rating.takeIf { it.isNotBlank() }?.let { "★ $it" },
                        aspectRatio = 2f / 3f,
                        cardWidth = 160.dp,
                        fallbackIcon = Icons.Filled.Tv,
                        isFavorite = isFav,
                        onFavoriteClick = { onToggleFavorite(series) },
                        testTag = "series_card_${series.seriesId}",
                        onClick = { onOpenSeries(series) }
                    )
                }
            }
        } else {
            // Popular Channels Box Grid (JioHotstar-style pure Hindi & Marathi channel boxes)
            val screenTitle = when (selectedCategoryId) {
                HindiMarathiFilter.FILTER_HINDI -> "Hindi Channels"
                HindiMarathiFilter.FILTER_MARATHI -> "Marathi Channels"
                else -> stringResource(R.string.section_popular_channels)
            }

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
                    text = "${channelGroups.size} channels • $filteredSeriesCount shows",
                    style = MaterialTheme.typography.labelMedium,
                    color = TvTextSecondary,
                    modifier = Modifier
                        .clip(CountPillShape)
                        .background(TvSurfaceElevated)
                        .border(0.75.dp, TvCardBorder, CountPillShape)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "series_cat_all") {
                    TvCategoryChip(
                        label = stringResource(R.string.action_all),
                        selected = selectedCategoryId == null,
                        onClick = { onSelectCategory(null) },
                        modifier = Modifier
                            .then(if (firstContentFocusRequester != null) Modifier.focusRequester(firstContentFocusRequester) else Modifier)
                            .focusProperties {
                                if (topNavFocusRequester != null) up = topNavFocusRequester
                            },
                        testTag = "series_category_all"
                    )
                }
                item(key = "series_cat_hindi") {
                    TvCategoryChip(
                        label = stringResource(R.string.lang_hindi),
                        selected = selectedCategoryId == HindiMarathiFilter.FILTER_HINDI,
                        onClick = { onSelectCategory(HindiMarathiFilter.FILTER_HINDI) },
                        testTag = "series_category_hindi"
                    )
                }
                item(key = "series_cat_marathi") {
                    TvCategoryChip(
                        label = stringResource(R.string.lang_marathi),
                        selected = selectedCategoryId == HindiMarathiFilter.FILTER_MARATHI,
                        onClick = { onSelectCategory(HindiMarathiFilter.FILTER_MARATHI) },
                        testTag = "series_category_marathi"
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (channelGroups.isEmpty()) {
                EmptyStatePanel(
                    icon = Icons.Filled.Tv,
                    title = stringResource(R.string.empty_category_title),
                    subtitle = stringResource(R.string.empty_category_body)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 200.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(channelGroups, key = { it.brand.id }, contentType = { "channel_box" }) { group ->
                        SerialChannelBoxCard(
                            group = group,
                            onClick = { onSelectChannel(group.brand.id) }
                        )
                    }
                }
            }
        }
    }
}
