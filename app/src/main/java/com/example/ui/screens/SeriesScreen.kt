package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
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
import com.example.ui.components.SectionHeader
import com.example.ui.components.TvAtmosphericBackdrop
import com.example.ui.components.TvCategoryChip
import com.example.ui.theme.TvBadgeRed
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
    customStreamName: String = "",
    customStreamUrl: String = "",
    onSaveCustomStream: (name: String, normalizedUrl: String) -> Unit = { _, _ -> },
    onPlayCustomStream: (name: String, url: String) -> Unit = { _, _ -> },
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onRetrySection: (() -> Unit)? = null,
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null
) {
    var showAddStreamDialog by remember { mutableStateOf(false) }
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
                columns = GridCells.Adaptive(minSize = 198.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(
                    items = activeChannelGroup.series,
                    key = { idx, s -> "${s.seriesId}_$idx" },
                    contentType = { _, _ -> "series_widescreen_card" }
                ) { index, series ->
                    val isFav = XtreamRepository.compositeKey(ContentType.SERIES, series.seriesId) in favoriteKeys
                    MediaPosterCard(
                        title = series.name,
                        subtitle = null,
                        imageUrl = series.backdropUrl ?: series.coverUrl,
                        bottomCenterBadge = if (index < 4) recentlyAddedLabel else null,
                        aspectRatio = 16f / 9f,
                        cardWidth = null,
                        fallbackIcon = Icons.Filled.Tv,
                        isFavorite = isFav,
                        showSubtitleBelow = false,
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

            if (isLoading && seriesList.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = TvBadgeRed,
                            strokeWidth = 3.dp
                        )
                        Text(
                            text = stringResource(R.string.loading_series),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvTextSecondary
                        )
                    }
                }
            } else if (channelGroups.isEmpty()) {
                EmptyStatePanel(
                    icon = Icons.Filled.Tv,
                    title = if (errorMessage != null) "TV Serials Unavailable" else stringResource(R.string.empty_category_title),
                    subtitle = errorMessage ?: stringResource(R.string.empty_category_body),
                    actionLabel = if (onRetrySection != null && (errorMessage != null || seriesList.isEmpty())) {
                        stringResource(R.string.action_retry_provider)
                    } else null,
                    onAction = if (errorMessage != null || seriesList.isEmpty()) onRetrySection else null,
                    actionFocusRequester = firstContentFocusRequester,
                    upFocusRequester = topNavFocusRequester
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
                    item(key = "series_direct_stream_row", span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionHeader(
                                title = stringResource(R.string.section_serial_websites),
                                trailingText = "In-App Player"
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (customStreamUrl.isNotBlank()) {
                                    item(key = "auth_stream_saved", contentType = "serial_stream_card") {
                                        CustomSerialStreamCard(
                                            stream = SerialStreamItem(
                                                id = "auth_custom_saved",
                                                name = customStreamName.ifBlank { "My Serial Stream" },
                                                subtitle = customStreamUrl.substringAfter("://").substringBefore('/'),
                                                tag = "DIRECT STREAM",
                                                streamUrl = customStreamUrl,
                                                bgStart = Color(0xFF331B2E),
                                                bgEnd = Color(0xFF1A0D18),
                                                accent = TvBadgeRed
                                            ),
                                            onEditClick = { showAddStreamDialog = true },
                                            onClick = {
                                                onPlayCustomStream(
                                                    customStreamName.ifBlank { "My Serial Stream" },
                                                    customStreamUrl
                                                )
                                            }
                                        )
                                    }
                                }
                                item(key = "auth_stream_add", contentType = "serial_stream_add") {
                                    AddSerialStreamCard(onClick = { showAddStreamDialog = true })
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showAddStreamDialog) {
        CustomSerialStreamDialog(
            initialName = customStreamName,
            initialUrl = customStreamUrl,
            onSaveAndPlay = { name, normalizedUrl ->
                showAddStreamDialog = false
                onSaveCustomStream(name, normalizedUrl)
            },
            onDismiss = { showAddStreamDialog = false }
        )
    }
}
