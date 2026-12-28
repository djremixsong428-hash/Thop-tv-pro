package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BuiltInChannels
import com.example.data.model.LiveChannel
import com.example.data.remote.HindiMarathiFilter
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvAtmosphericBackdrop
import com.example.ui.components.TvCategoryChip
import com.example.ui.theme.TvBadgeRed
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvSurfaceElevated
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

private val GuestSerialsPillShape = RoundedCornerShape(50)

/**
 * TV Serials tab rendered without requiring login:
 * plays the built-in 24×7 TMKOC serial immediately and displays all Hindi & Marathi
 * serial network boxes with clear provider-connect prompts (zero fake streams).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuestSerialsScreen(
    selectedCategoryId: String?,
    isStarshareConfigured: Boolean,
    hasSavedCredentials: Boolean,
    isConnecting: Boolean,
    customWebsiteName: String = "",
    customWebsiteUrl: String = "",
    onSaveCustomWebsite: (name: String, normalizedUrl: String) -> Unit = { _, _ -> },
    onPlayCustomStream: (name: String, url: String) -> Unit = { _, _ -> },
    onSelectCategory: (String?) -> Unit,
    onPlayLive: (LiveChannel, List<LiveChannel>) -> Unit,
    onConnectStarshare: () -> Unit,
    onAutoLoginNow: () -> Unit,
    onOpenConnect: () -> Unit,
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null
) {
    var showAddStreamDialog by remember { mutableStateOf(false) }
    val allBrandGroups = remember {
        SerialChannelCatalog.brands.map { brand ->
            SerialChannelGroup(
                brand = brand,
                logoUrl = null,
                logoCandidates = emptyList(),
                series = emptyList()
            )
        }
    }
    val visibleGroups = remember(allBrandGroups, selectedCategoryId) {
        when (selectedCategoryId) {
            HindiMarathiFilter.FILTER_HINDI -> allBrandGroups.filter { !it.brand.isMarathi }
            HindiMarathiFilter.FILTER_MARATHI -> allBrandGroups.filter { it.brand.isMarathi }
            else -> allBrandGroups
        }
    }
    val builtInSerialChannel = BuiltInChannels.liveChannels.firstOrNull()
    val live24x7Badge = stringResource(R.string.badge_live_24x7)
    val connectBadge = stringResource(R.string.badge_connect_provider)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
    ) {
        TvAtmosphericBackdrop(
            height = 300.dp,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 196.dp),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = 24.dp,
                end = 24.dp,
                top = 68.dp,
                bottom = 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "guest_serials_header", span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.section_tv_serials),
                            style = MaterialTheme.typography.headlineMedium,
                            color = TvTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${visibleGroups.size} channels",
                            style = MaterialTheme.typography.labelMedium,
                            color = TvTextSecondary,
                            modifier = Modifier
                                .clip(GuestSerialsPillShape)
                                .background(TvSurfaceElevated)
                                .border(0.75.dp, TvCardBorder, GuestSerialsPillShape)
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    Text(
                        text = stringResource(R.string.guest_serials_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvTextSecondary
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (builtInSerialChannel != null) {
                            TvActionButton(
                                label = "Watch TMKOC 24×7",
                                icon = Icons.Filled.PlayArrow,
                                isPrimary = true,
                                onClick = { onPlayLive(builtInSerialChannel, BuiltInChannels.liveChannels) },
                                modifier = Modifier
                                    .then(
                                        if (firstContentFocusRequester != null) {
                                            Modifier.focusRequester(firstContentFocusRequester)
                                        } else Modifier
                                    )
                                    .focusProperties {
                                        if (topNavFocusRequester != null) up = topNavFocusRequester
                                    },
                                testTag = "guest_serials_play_tmkoc_button"
                            )
                        }
                        if (isStarshareConfigured || hasSavedCredentials) {
                            TvActionButton(
                                label = if (isConnecting) {
                                    stringResource(R.string.login_auto_logging_in)
                                } else {
                                    stringResource(R.string.login_auto_login_button)
                                },
                                icon = Icons.Filled.PlayArrow,
                                isPrimary = false,
                                onClick = {
                                    if (!isConnecting) {
                                        if (hasSavedCredentials) onAutoLoginNow() else onConnectStarshare()
                                    }
                                },
                                testTag = "guest_serials_auto_login_button"
                            )
                        }
                        TvActionButton(
                            label = "Connect Provider",
                            icon = Icons.Filled.Settings,
                            isPrimary = false,
                            onClick = onOpenConnect,
                            testTag = "guest_serials_connect_button"
                        )
                    }

                    if (isConnecting) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                color = TvBadgeRed,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.login_auto_logging_in),
                                style = MaterialTheme.typography.bodySmall,
                                color = TvTextPrimary
                            )
                        }
                    }
                }
            }

            if (builtInSerialChannel != null) {
                item(key = "guest_serials_builtin_row", span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Spacer(modifier = Modifier.height(4.dp))
                        SectionHeader(
                            title = stringResource(R.string.section_playing_now_serial),
                            trailingText = live24x7Badge
                        )
                        MediaPosterCard(
                            title = builtInSerialChannel.name,
                            subtitle = builtInSerialChannel.categoryName,
                            imageUrl = builtInSerialChannel.iconUrl,
                            badgeText = "LIVE",
                            bottomCenterBadge = live24x7Badge,
                            isLive = true,
                            aspectRatio = 16f / 9f,
                            cardWidth = 264.dp,
                            fallbackIcon = Icons.Filled.LiveTv,
                            showSubtitleBelow = false,
                            testTag = "guest_serials_tmkoc_card",
                            onClick = { onPlayLive(builtInSerialChannel, BuiltInChannels.liveChannels) }
                        )
                    }
                }
            }

            item(key = "guest_serial_stream_row", span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Spacer(modifier = Modifier.height(4.dp))
                    SectionHeader(
                        title = stringResource(R.string.section_serial_websites),
                        trailingText = "In-App Player"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (customWebsiteUrl.isNotBlank()) {
                            item(key = "stream_custom_saved", contentType = "serial_stream_card") {
                                CustomSerialStreamCard(
                                    stream = SerialStreamItem(
                                        id = "custom_saved",
                                        name = customWebsiteName.ifBlank { "My Serial Stream" },
                                        subtitle = customWebsiteUrl.substringAfter("://").substringBefore('/'),
                                        tag = "DIRECT STREAM",
                                        streamUrl = customWebsiteUrl,
                                        bgStart = Color(0xFF331B2E),
                                        bgEnd = Color(0xFF1A0D18),
                                        accent = TvBadgeRed
                                    ),
                                    onEditClick = { showAddStreamDialog = true },
                                    onClick = {
                                        onPlayCustomStream(
                                            customWebsiteName.ifBlank { "My Serial Stream" },
                                            customWebsiteUrl
                                        )
                                    }
                                )
                            }
                        }
                        item(key = "stream_add_custom", contentType = "serial_stream_add") {
                            AddSerialStreamCard(onClick = { showAddStreamDialog = true })
                        }
                    }
                }
            }

            item(key = "guest_serials_filters", span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Spacer(modifier = Modifier.height(6.dp))
                    SectionHeader(
                        title = stringResource(R.string.section_serial_networks),
                        trailingText = "${visibleGroups.size}"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        item(key = "guest_series_all") {
                            TvCategoryChip(
                                label = stringResource(R.string.action_all),
                                selected = selectedCategoryId == null,
                                onClick = { onSelectCategory(null) },
                                testTag = "guest_series_category_all"
                            )
                        }
                        item(key = "guest_series_hindi") {
                            TvCategoryChip(
                                label = stringResource(R.string.lang_hindi),
                                selected = selectedCategoryId == HindiMarathiFilter.FILTER_HINDI,
                                onClick = { onSelectCategory(HindiMarathiFilter.FILTER_HINDI) },
                                testTag = "guest_series_category_hindi"
                            )
                        }
                        item(key = "guest_series_marathi") {
                            TvCategoryChip(
                                label = stringResource(R.string.lang_marathi),
                                selected = selectedCategoryId == HindiMarathiFilter.FILTER_MARATHI,
                                onClick = { onSelectCategory(HindiMarathiFilter.FILTER_MARATHI) },
                                testTag = "guest_series_category_marathi"
                            )
                        }
                    }
                }
            }

            items(
                items = visibleGroups,
                key = { it.brand.id },
                contentType = { "guest_serial_brand_box" }
            ) { group ->
                val isSabTmkoc = group.brand.id == "sony_sab" && builtInSerialChannel != null
                SerialChannelBoxCard(
                    group = group,
                    badgeTextOverride = if (isSabTmkoc) live24x7Badge else connectBadge,
                    highlightBadge = isSabTmkoc,
                    testTag = "guest_serial_box_${group.brand.id}",
                    onClick = {
                        when {
                            isSabTmkoc -> onPlayLive(builtInSerialChannel!!, BuiltInChannels.liveChannels)
                            hasSavedCredentials -> onAutoLoginNow()
                            isStarshareConfigured -> onConnectStarshare()
                            else -> onOpenConnect()
                        }
                    }
                )
            }
        }
    }

    if (showAddStreamDialog) {
        CustomSerialStreamDialog(
            initialName = customWebsiteName,
            initialUrl = customWebsiteUrl,
            onSaveAndPlay = { name, normalizedUrl ->
                showAddStreamDialog = false
                onSaveCustomWebsite(name, normalizedUrl)
            },
            onDismiss = { showAddStreamDialog = false }
        )
    }
}
