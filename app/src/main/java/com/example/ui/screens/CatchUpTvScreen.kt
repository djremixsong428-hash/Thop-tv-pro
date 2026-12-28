package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.EpgProgram
import com.example.data.model.LiveChannel
import com.example.ui.DetailUiState
import com.example.ui.components.ChannelLogoTile
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvAtmosphericBackdrop
import com.example.ui.components.TvFocusableCard
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvCrimson
import com.example.ui.theme.TvGlassBarBg
import com.example.ui.theme.TvGlassBorder
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

@Composable
fun CatchUpTvScreen(
    channels: List<LiveChannel>,
    selectedChannel: LiveChannel?,
    epgState: DetailUiState<List<EpgProgram>>,
    onSelectChannel: (LiveChannel) -> Unit,
    onPlayLive: (LiveChannel, List<LiveChannel>) -> Unit,
    onPlayCatchUp: (LiveChannel, EpgProgram) -> Unit
) {
    val archiveChannels = remember(channels) {
        val withArchive = channels.filter { it.tvArchive }
        if (withArchive.isNotEmpty()) withArchive else channels.take(60)
    }

    if (archiveChannels.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TvObsidian)
                .padding(top = 88.dp)
        ) {
            EmptyStatePanel(
                icon = Icons.Filled.History,
                title = stringResource(R.string.nav_catch_up),
                subtitle = stringResource(R.string.empty_catchup_body)
            )
        }
        return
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
            // Left frosted glass channels list
            Column(
                modifier = Modifier
                    .width(290.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(TvGlassBarBg)
                    .border(1.dp, TvGlassBorder, RoundedCornerShape(16.dp))
                    .padding(12.dp)
            ) {
            Text(
                text = if (channels.any { it.tvArchive }) "Archive Channels" else "EPG Channels",
                style = MaterialTheme.typography.titleMedium,
                color = TvTextPrimary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(archiveChannels, key = { it.streamId }, contentType = { "catchup_channel" }) { ch ->
                    val isSelected = selectedChannel?.streamId == ch.streamId
                    TvFocusableCard(
                        onClick = { onSelectChannel(ch) },
                        backgroundColor = if (isSelected) TvCrimson.copy(alpha = 0.24f) else TvObsidian,
                        cornerRadius = 12.dp,
                        focusScale = 1.02f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .testTag("catchup_channel_${ch.streamId}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChannelLogoTile(
                                imageUrl = ch.iconUrl,
                                channelName = ch.name,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ch.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TvTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (ch.tvArchive) "${ch.tvArchiveDurationDays}d Archive" else ch.categoryName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (ch.tvArchive) TvCrimson else TvTextMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        // Right frosted glass EPG schedule & playback panel
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(16.dp))
                .background(TvGlassBarBg)
                .border(1.dp, TvGlassBorder, RoundedCornerShape(16.dp))
                .padding(20.dp)
        ) {
            if (selectedChannel != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        ChannelLogoTile(
                            imageUrl = selectedChannel.iconUrl,
                            channelName = selectedChannel.name,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = selectedChannel.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = TvTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.section_catch_up_programs),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TvTextSecondary
                            )
                        }
                    }
                    TvActionButton(
                        label = stringResource(R.string.action_watch_live),
                        icon = Icons.Filled.PlayArrow,
                        isPrimary = true,
                        onClick = { onPlayLive(selectedChannel, archiveChannels) },
                        testTag = "catchup_watch_live_button"
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            when (epgState) {
                is DetailUiState.Idle, is DetailUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = TvCrimson, modifier = Modifier.size(36.dp))
                    }
                }
                is DetailUiState.Error -> {
                    EmptyStatePanel(
                        icon = Icons.Filled.History,
                        title = "Guide Unavailable",
                        subtitle = epgState.message
                    )
                }
                is DetailUiState.Loaded -> {
                    val programs = epgState.data
                    if (programs.isEmpty()) {
                        EmptyStatePanel(
                            icon = Icons.Filled.History,
                            title = "No EPG Entries",
                            subtitle = "Your provider did not return upcoming or archive programs for this channel."
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            items(programs, key = { it.id }, contentType = { "epg_program" }) { program ->
                                TvFocusableCard(
                                    onClick = {
                                        if (selectedChannel != null) {
                                            if (program.hasArchive || selectedChannel.tvArchive) {
                                                onPlayCatchUp(selectedChannel, program)
                                            } else {
                                                onPlayLive(selectedChannel, archiveChannels)
                                            }
                                        }
                                    },
                                    backgroundColor = TvObsidian,
                                    cornerRadius = 12.dp,
                                    focusScale = 1.02f,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.width(105.dp)) {
                                            Text(
                                                text = program.startFormatted.ifBlank { "Now" },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = TvCrimson
                                            )
                                            Text(
                                                text = program.endFormatted,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = TvTextMuted
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = program.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TvTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (program.description.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = program.description,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = TvTextSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .border(1.dp, TvCardBorder, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = if (program.hasArchive) "Replay" else "Live",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = TvTextPrimary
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
        }
    }
}
