package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.StalkerVodItem
import com.example.data.model.StalkerVodUiState
import com.example.data.remote.StalkerVodRepository
import com.example.ui.components.TvActionButton
import com.example.ui.theme.TvAccentBlueBright
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvCrimson
import com.example.ui.theme.TvLiveGreen
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvSurfaceElevated
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StalkerVodScreen(
    uiState: StalkerVodUiState,
    onEndpointUrlChange: (String) -> Unit,
    onMacAddressChange: (String) -> Unit,
    onConnect: () -> Unit,
    onRetry: () -> Unit,
    onClear: () -> Unit,
    onLoadPage: (Int) -> Unit,
    onPlayItem: (StalkerVodItem) -> Unit,
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null
) {
    val parsedConfig = remember(uiState.endpointUrl) {
        StalkerVodRepository.parseEndpointUrl(uiState.endpointUrl)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = TvCrimson,
        unfocusedBorderColor = TvCardBorder,
        focusedLabelColor = TvTextPrimary,
        unfocusedLabelColor = TvTextMuted,
        focusedTextColor = TvTextPrimary,
        unfocusedTextColor = TvTextPrimary,
        cursorColor = TvCrimson
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("stalker_vod_screen"),
        contentPadding = PaddingValues(top = 86.dp, start = 24.dp, end = 24.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .widthIn(max = 820.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.stalker_vod_title),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = TvTextPrimary
                )

                Surface(
                    color = TvSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.dp,
                        when {
                            uiState.isConnected -> TvLiveGreen.copy(alpha = 0.5f)
                            uiState.isAuthError -> TvCrimson.copy(alpha = 0.6f)
                            else -> TvCardBorder
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.stalker_vod_card_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = TvTextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (uiState.isConnected) {
                                Surface(
                                    color = TvLiveGreen.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, TvLiveGreen.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = stringResource(R.string.stalker_vod_connected_badge),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TvLiveGreen,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = stringResource(R.string.stalker_vod_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvTextSecondary
                        )

                        OutlinedTextField(
                            value = uiState.endpointUrl,
                            onValueChange = onEndpointUrlChange,
                            label = { Text(stringResource(R.string.stalker_vod_url_label)) },
                            singleLine = false,
                            maxLines = 3,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .let { m -> if (firstContentFocusRequester != null) m.focusRequester(firstContentFocusRequester) else m }
                                .let { m ->
                                    if (topNavFocusRequester != null) {
                                        m.focusProperties { up = topNavFocusRequester }
                                    } else m
                                }
                                .testTag("stalker_vod_url_input")
                        )

                        if (parsedConfig != null) {
                            Surface(
                                color = TvSurfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, TvAccentBlueBright.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = "${parsedConfig.apiUrl}  •  ${parsedConfig.summaryBadge()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TvAccentBlueBright,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = uiState.macAddress,
                            onValueChange = onMacAddressChange,
                            label = { Text(stringResource(R.string.stalker_vod_mac_label)) },
                            placeholder = { Text("00:1A:79:XX:XX:XX") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("stalker_vod_mac_input")
                        )

                        if (!uiState.errorMessage.isNullOrBlank()) {
                            Surface(
                                color = TvCrimson.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, TvCrimson.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ErrorOutline,
                                        contentDescription = null,
                                        tint = TvCrimson
                                    )
                                    Text(
                                        text = uiState.errorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TvTextPrimary
                                    )
                                }
                            }
                        }

                        if (!uiState.statusMessage.isNullOrBlank() && uiState.errorMessage.isNullOrBlank()) {
                            Text(
                                text = uiState.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = TvLiveGreen
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TvActionButton(
                                label = if (uiState.isLoading) {
                                    stringResource(R.string.stalker_vod_connecting)
                                } else {
                                    stringResource(R.string.stalker_vod_connect_button)
                                },
                                icon = Icons.Filled.PlayArrow,
                                isPrimary = true,
                                onClick = onConnect,
                                testTag = "stalker_vod_connect_button"
                            )
                            if (!uiState.errorMessage.isNullOrBlank()) {
                                TvActionButton(
                                    label = stringResource(R.string.stalker_vod_retry_button),
                                    icon = Icons.Filled.Refresh,
                                    onClick = onRetry,
                                    testTag = "stalker_vod_retry_button"
                                )
                            }
                            TvActionButton(
                                label = stringResource(R.string.stalker_vod_clear_button),
                                icon = Icons.Filled.DeleteOutline,
                                onClick = onClear,
                                testTag = "stalker_vod_clear_button"
                            )
                        }

                        if (uiState.isLoading || uiState.isResolvingPlayback) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = TvCrimson,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (uiState.isResolvingPlayback) {
                                        "Resolving stream link…"
                                    } else {
                                        "Authenticating & loading VOD list…"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TvTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.items.isNotEmpty() || uiState.isConnected) {
            item {
                Row(
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (uiState.totalItems > 0) {
                            "Results (${uiState.totalItems} total • Page ${uiState.currentPage})"
                        } else {
                            "Results (Page ${uiState.currentPage})"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = TvTextPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TvActionButton(
                            label = "Prev",
                            icon = Icons.AutoMirrored.Filled.NavigateBefore,
                            onClick = { if (uiState.currentPage > 1) onLoadPage(uiState.currentPage - 1) },
                            testTag = "stalker_vod_prev_page"
                        )
                        TvActionButton(
                            label = "Next",
                            icon = Icons.AutoMirrored.Filled.NavigateNext,
                            onClick = { onLoadPage(uiState.currentPage + 1) },
                            testTag = "stalker_vod_next_page"
                        )
                    }
                }
            }
        }

        if (uiState.isConnected && uiState.items.isEmpty() && !uiState.isLoading) {
            item {
                Surface(
                    color = TvSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, TvCardBorder),
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = "No VOD items were returned for page ${uiState.currentPage}. Try changing the page or query parameters.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvTextSecondary,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        }

        items(uiState.items, key = { it.id }) { item ->
            StalkerVodItemCard(
                item = item,
                onPlay = { onPlayItem(item) }
            )
        }
    }
}

@Composable
private fun StalkerVodItemCard(
    item: StalkerVodItem,
    onPlay: () -> Unit
) {
    Surface(
        color = TvSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, TvCardBorder),
        modifier = Modifier
            .widthIn(max = 820.dp)
            .fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .height(100.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TvSurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                if (!item.posterUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.posterUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Movie,
                        contentDescription = item.title,
                        tint = TvTextMuted,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TvTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOfNotNull(
                    item.year.takeIf { it.isNotBlank() && it != "0" },
                    item.rating.takeIf { it.isNotBlank() && it != "0" }?.let { "★ $it" },
                    if (item.isSeries) "Series" else "VOD"
                ).joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelMedium,
                        color = TvAccentBlueBright
                    )
                }
                if (item.description.isNotBlank()) {
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = TvTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                TvActionButton(
                    label = stringResource(R.string.action_play),
                    icon = Icons.Filled.PlayArrow,
                    isPrimary = true,
                    onClick = onPlay,
                    testTag = "stalker_vod_play_${item.id}"
                )
            }
        }
    }
}
