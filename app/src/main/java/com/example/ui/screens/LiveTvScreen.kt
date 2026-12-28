package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Category
import com.example.data.model.ContentType
import com.example.data.model.LiveChannel
import com.example.data.repository.XtreamRepository
import com.example.ui.components.ChannelLogoTile
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.TvAtmosphericBackdrop
import com.example.ui.components.TvCategoryChip
import com.example.ui.components.TvFocusableCard
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvCrimson
import com.example.ui.theme.TvGlassBarBg
import com.example.ui.theme.TvGlassBorder
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvSurfaceElevated
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

@Composable
fun LiveTvScreen(
    categories: List<Category>,
    channels: List<LiveChannel>,
    selectedCategoryId: String?,
    favoriteKeys: Set<String>,
    onSelectCategory: (String?) -> Unit,
    onPlayChannel: (LiveChannel, List<LiveChannel>) -> Unit,
    onToggleFavorite: (LiveChannel) -> Unit,
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null
) {
    val (hindiChannels, marathiChannels) = remember(channels) {
        val hindi = ArrayList<LiveChannel>()
        val marathi = ArrayList<LiveChannel>()
        for (ch in channels) {
            if (com.example.data.remote.HindiMarathiFilter.isHindi(ch.name, ch.categoryName)) hindi.add(ch)
            if (com.example.data.remote.HindiMarathiFilter.isMarathi(ch.name, ch.categoryName)) marathi.add(ch)
        }
        hindi to marathi
    }
    val filteredChannels = when (selectedCategoryId) {
        com.example.data.remote.HindiMarathiFilter.FILTER_HINDI -> hindiChannels
        com.example.data.remote.HindiMarathiFilter.FILTER_MARATHI -> marathiChannels
        else -> channels
    }
    val hindiCount = hindiChannels.size
    val marathiCount = marathiChannels.size
    val screenTitle = when (selectedCategoryId) {
        com.example.data.remote.HindiMarathiFilter.FILTER_HINDI -> "Hindi Live TV"
        com.example.data.remote.HindiMarathiFilter.FILTER_MARATHI -> "Marathi Live TV"
        else -> "Hindi & Marathi Live TV"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
    ) {
        TvAtmosphericBackdrop(
            height = 280.dp,
            modifier = Modifier.align(Alignment.TopCenter)
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 66.dp, start = 20.dp, end = 20.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Clean frosted glass Hindi & Marathi rail for fast TV D-pad surfing
            Column(
                modifier = Modifier
                    .width(220.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(TvGlassBarBg)
                    .border(1.dp, TvGlassBorder, RoundedCornerShape(16.dp))
                    .padding(12.dp)
            ) {
            Text(
                text = "Languages",
                style = MaterialTheme.typography.titleMedium,
                color = TvTextPrimary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                item(key = "cat_all") {
                    TvCategoryChip(
                        label = "${stringResource(R.string.action_all)} (${channels.size})",
                        selected = selectedCategoryId == null,
                        onClick = { onSelectCategory(null) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (firstContentFocusRequester != null) Modifier.focusRequester(firstContentFocusRequester) else Modifier)
                            .focusProperties {
                                if (topNavFocusRequester != null) up = topNavFocusRequester
                            },
                        testTag = "live_category_all"
                    )
                }
                item(key = "cat_hindi") {
                    TvCategoryChip(
                        label = "${stringResource(R.string.lang_hindi)} ($hindiCount)",
                        selected = selectedCategoryId == com.example.data.remote.HindiMarathiFilter.FILTER_HINDI,
                        onClick = { onSelectCategory(com.example.data.remote.HindiMarathiFilter.FILTER_HINDI) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "live_category_hindi"
                    )
                }
                item(key = "cat_marathi") {
                    TvCategoryChip(
                        label = "${stringResource(R.string.lang_marathi)} ($marathiCount)",
                        selected = selectedCategoryId == com.example.data.remote.HindiMarathiFilter.FILTER_MARATHI,
                        onClick = { onSelectCategory(com.example.data.remote.HindiMarathiFilter.FILTER_MARATHI) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "live_category_marathi"
                    )
                }
            }
        }

        // Right channel grid
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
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
                    text = "${filteredChannels.size} channels",
                    style = MaterialTheme.typography.labelMedium,
                    color = TvTextSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(TvSurfaceElevated)
                        .border(0.75.dp, TvCardBorder, RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            if (filteredChannels.isEmpty()) {
                EmptyStatePanel(
                    icon = Icons.Filled.LiveTv,
                    title = stringResource(R.string.empty_category_title),
                    subtitle = stringResource(R.string.empty_category_body)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredChannels, key = { it.streamId }, contentType = { "live_channel_card" }) { channel ->
                        val isFav = XtreamRepository.compositeKey(ContentType.LIVE, channel.streamId) in favoriteKeys
                        LiveChannelRowCard(
                            channel = channel,
                            isFavorite = isFav,
                            onClick = { onPlayChannel(channel, filteredChannels) },
                            onFavoriteClick = { onToggleFavorite(channel) }
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun LiveChannelRowCard(
    channel: LiveChannel,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit
) {
    TvFocusableCard(
        onClick = onClick,
        cornerRadius = 14.dp,
        focusScale = 1.03f,
        modifier = Modifier
            .fillMaxWidth()
            .height(82.dp)
            .testTag("live_channel_card_${channel.streamId}")
    ) { isFocused ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChannelLogoTile(
                imageUrl = channel.iconUrl,
                channelName = channel.name,
                modifier = Modifier.size(58.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "#${channel.num}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TvTextMuted,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (channel.tvArchive) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(TvCrimson.copy(alpha = 0.25f))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "CATCH UP",
                                style = MaterialTheme.typography.labelMedium,
                                color = TvCrimson,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TvTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = channel.categoryName,
                    style = MaterialTheme.typography.labelMedium,
                    color = TvTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isFocused) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            IconButton(
                onClick = onFavoriteClick,
                modifier = Modifier.testTag("live_fav_${channel.streamId}")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                    tint = if (isFavorite) TvCrimson else TvTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
