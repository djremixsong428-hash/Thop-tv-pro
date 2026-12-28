package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.BuiltInChannels
import com.example.data.model.LiveChannel
import com.example.data.model.TopNavTab
import com.example.data.update.UpdateCheckState
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.ReleaseSummaryCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvFocusableCard
import com.example.ui.components.verifiedReleaseInfo
import com.example.ui.theme.TvBadgeRed
import com.example.ui.theme.TvCrimsonDark
import com.example.ui.theme.TvGlassBarBg
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

private data class QuickSectionTile(
    val tab: TopNavTab,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
)

private val GuestBackdropScrimBrush = Brush.verticalGradient(
    0.0f to TvObsidian.copy(alpha = 0.25f),
    0.45f to TvObsidian.copy(alpha = 0.45f),
    0.84f to TvObsidian.copy(alpha = 0.94f),
    1.0f to TvObsidian
)

/**
 * Clean widescreen TV launcher home displayed without requiring login,
 * sharing the same atmospheric twilight backdrop and frosted card rows as the main Home screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuestHomeScreen(
    isStarshareConfigured: Boolean,
    hasSavedCredentials: Boolean = false,
    isConnecting: Boolean = false,
    errorMessage: String? = null,
    updateState: UpdateCheckState = UpdateCheckState.NotConfigured,
    connectedGitHubRepo: String = "",
    isUpdateConfigured: Boolean = false,
    onSelectTab: (TopNavTab) -> Unit,
    onPlayLive: (LiveChannel, List<LiveChannel>) -> Unit = { _, _ -> },
    onConnectStarshare: () -> Unit,
    onAutoLoginNow: () -> Unit = {},
    onOpenConnect: () -> Unit,
    customWebsiteName: String = "",
    customWebsiteUrl: String = "",
    onSaveCustomWebsite: (name: String, normalizedUrl: String) -> Unit = { _, _ -> },
    onPlayCustomStream: (name: String, url: String) -> Unit = { _, _ -> },
    onDownloadApk: () -> Unit = {},
    onCheckUpdates: () -> Unit = {},
    onOpenGitHubSettings: () -> Unit = {},
    onCopyDownloadLink: (String) -> Unit = {},
    onOpenDownloadLink: (String) -> Unit = {},
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null
) {
    var showAddStreamDialog by remember { mutableStateOf(false) }
    val sectionTiles = listOf(
        QuickSectionTile(TopNavTab.DIGITAL_TV, stringResource(R.string.nav_live_short), "Live channels & zapping", Icons.Filled.LiveTv, TvBadgeRed),
        QuickSectionTile(TopNavTab.MOVIES, stringResource(R.string.nav_movies), "HD cinema & details", Icons.Filled.Movie, Color(0xFFF59E0B)),
        QuickSectionTile(TopNavTab.ZDK_SERIALS, stringResource(R.string.nav_tv_serials), "ZDK Serials & episodes", Icons.Filled.Tv, TvBadgeRed),
        QuickSectionTile(TopNavTab.SHOWS, stringResource(R.string.nav_serials_short), "Channels & streams", Icons.Filled.Tv, Color(0xFFA78BFA)),
        QuickSectionTile(TopNavTab.MUSIC, stringResource(R.string.nav_music), "Live concerts & hits", Icons.Filled.MusicNote, Color(0xFFFB7185)),
        QuickSectionTile(TopNavTab.KIDS, stringResource(R.string.nav_kids), "Family & animation", Icons.Filled.ChildCare, Color(0xFF34D399)),
        QuickSectionTile(TopNavTab.SPORTS, stringResource(R.string.nav_sports), "Matches & highlights", Icons.Filled.SportsSoccer, Color(0xFF60A5FA)),
        QuickSectionTile(TopNavTab.CATCH_UP, stringResource(R.string.nav_catch_up_short), "EPG & replay schedule", Icons.Filled.History, Color(0xFF38BDF8)),
        QuickSectionTile(TopNavTab.SEARCH, stringResource(R.string.nav_search), "Find anything fast", Icons.Filled.Search, Color(0xFFC084FC)),
        QuickSectionTile(TopNavTab.FAVORITES, stringResource(R.string.nav_favorites), "Saved channels & VOD", Icons.Filled.Favorite, TvBadgeRed),
        QuickSectionTile(TopNavTab.SETTINGS, stringResource(R.string.nav_settings), "Player & server setup", Icons.Filled.Settings, Color(0xFF94A3B8))
    )

    val previewBackdrop = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_tv_home_backdrop_1798161991534)
    } else {
        null
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
    ) {
        val backdropHeight = (maxHeight * 0.62f).coerceIn(240.dp, 400.dp)
        val cardWidth = if (maxWidth >= 900.dp) 216.dp else 198.dp

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(backdropHeight)
                .align(Alignment.TopCenter)
        ) {
            AsyncImage(
                model = R.drawable.img_tv_home_backdrop_1798161991534,
                contentDescription = null,
                placeholder = previewBackdrop,
                error = previewBackdrop,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(GuestBackdropScrimBrush)
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(top = 66.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Compact Quick Actions Row (no giant blocking hero box)
            item(key = "guest_quick_actions") {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val heroRelease = updateState.verifiedReleaseInfo()
                    val heroApkLabel = when (updateState) {
                        is UpdateCheckState.ReadyToInstall -> stringResource(R.string.update_install_now)
                        is UpdateCheckState.Downloading -> "${updateState.progressPercent}%"
                        is UpdateCheckState.Available -> "Download APK ${updateState.info.displayVersion}"
                        else -> stringResource(R.string.update_download_apk_button)
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TvActionButton(
                            label = stringResource(R.string.nav_live_short),
                            icon = Icons.Filled.LiveTv,
                            isPrimary = true,
                            onClick = { onSelectTab(TopNavTab.DIGITAL_TV) },
                            modifier = Modifier
                                .then(if (firstContentFocusRequester != null) Modifier.focusRequester(firstContentFocusRequester) else Modifier)
                                .focusProperties {
                                    if (topNavFocusRequester != null) up = topNavFocusRequester
                                },
                            testTag = "guest_open_live_tv_button"
                        )
                        TvActionButton(
                            label = stringResource(R.string.nav_tv_serials),
                            icon = Icons.Filled.Tv,
                            isPrimary = false,
                            onClick = { onSelectTab(TopNavTab.ZDK_SERIALS) },
                            modifier = Modifier.focusProperties {
                                if (topNavFocusRequester != null) up = topNavFocusRequester
                            },
                            testTag = "guest_open_tv_serials_button"
                        )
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
                                modifier = Modifier.focusProperties {
                                    if (topNavFocusRequester != null) up = topNavFocusRequester
                                },
                                testTag = "guest_auto_login_button"
                            )
                        }
                        TvActionButton(
                            label = "Connect Provider",
                            icon = Icons.Filled.Settings,
                            isPrimary = false,
                            onClick = onOpenConnect,
                            modifier = Modifier.focusProperties {
                                if (topNavFocusRequester != null) up = topNavFocusRequester
                            },
                            testTag = "guest_connect_button"
                        )
                        TvActionButton(
                            label = heroApkLabel,
                            icon = if (updateState is UpdateCheckState.ReadyToInstall) {
                                Icons.Filled.InstallMobile
                            } else {
                                Icons.Filled.Download
                            },
                            isPrimary = false,
                            onClick = {
                                if (heroRelease != null || updateState is UpdateCheckState.ReadyToInstall || isUpdateConfigured) {
                                    onDownloadApk()
                                } else {
                                    onOpenGitHubSettings()
                                }
                            },
                            modifier = Modifier.focusProperties {
                                if (topNavFocusRequester != null) up = topNavFocusRequester
                            },
                            testTag = "home_download_apk_button"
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
                                style = MaterialTheme.typography.bodyMedium,
                                color = TvTextPrimary
                            )
                        }
                    } else if (!errorMessage.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(TvCrimsonDark.copy(alpha = 0.55f))
                                .border(1.dp, TvBadgeRed.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = TvTextPrimary
                            )
                        }
                    }
                }
            }

            // Row 1: Browse TV Sections (16:9 frosted cards immediately visible over the dusk mountain backdrop)
            item(key = "guest_sections") {
                SectionHeader(
                    title = "Browse TV Sections",
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(sectionTiles, key = { it.tab.route }, contentType = { "guest_tile" }) { tile ->
                        TvFocusableCard(
                            onClick = { onSelectTab(tile.tab) },
                            backgroundColor = TvGlassBarBg,
                            cornerRadius = 12.dp,
                            modifier = Modifier
                                .width(cardWidth)
                                .height(112.dp)
                                .testTag("guest_tile_${tile.tab.route}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(tile.accent.copy(alpha = 0.22f))
                                        .border(1.dp, tile.accent.copy(alpha = 0.5f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = tile.icon,
                                        contentDescription = tile.title,
                                        tint = tile.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = tile.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TvTextPrimary
                                    )
                                    Text(
                                        text = tile.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TvTextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Row 2: TV Serials (playable TMKOC 24x7 + Hindi & Marathi serial channel boxes)
            item(key = "guest_tv_serials_row") {
                val serialBrands = SerialChannelCatalog.brands
                val live24x7Badge = stringResource(R.string.badge_live_24x7)
                val connectBadge = stringResource(R.string.badge_connect_provider)
                val builtInSerial = BuiltInChannels.liveChannels.firstOrNull()
                SectionHeader(
                    title = stringResource(R.string.section_tv_serials),
                    trailingText = "${serialBrands.size} channels",
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (builtInSerial != null) {
                        item(key = "guest_home_tmkoc_serial", contentType = "guest_live_card") {
                            MediaPosterCard(
                                title = builtInSerial.name,
                                subtitle = null,
                                imageUrl = builtInSerial.iconUrl,
                                badgeText = "TMKOC",
                                bottomCenterBadge = live24x7Badge,
                                isLive = true,
                                aspectRatio = 16f / 9f,
                                cardWidth = cardWidth,
                                fallbackIcon = Icons.Filled.Tv,
                                showSubtitleBelow = false,
                                testTag = "guest_home_tmkoc_serial_card",
                                onClick = { onPlayLive(builtInSerial, BuiltInChannels.liveChannels) }
                            )
                        }
                    }
                    items(
                        items = serialBrands,
                        key = { "guest_serial_${it.id}" },
                        contentType = { "guest_serial_box" }
                    ) { brand ->
                        val isSabLive = brand.id == "sony_sab" && builtInSerial != null
                        val group = SerialChannelGroup(brand = brand, logoUrl = null, series = emptyList())
                        SerialChannelBoxCard(
                            group = group,
                            cardWidth = 192.dp,
                            badgeTextOverride = if (isSabLive) live24x7Badge else connectBadge,
                            highlightBadge = isSabLive,
                            testTag = "guest_home_serial_box_${brand.id}",
                            onClick = {
                                if (isSabLive) {
                                    onPlayLive(builtInSerial!!, BuiltInChannels.liveChannels)
                                } else {
                                    onSelectTab(TopNavTab.SHOWS)
                                }
                            }
                        )
                    }
                }
            }

            // Row 3: Play any direct .m3u8/.mp4/.ts serial stream inside ExoPlayer (no browser)
            item(key = "guest_saved_stream_row") {
                SectionHeader(
                    title = stringResource(R.string.section_serial_websites),
                    trailingText = "In-App Player",
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (customWebsiteUrl.isNotBlank()) {
                        item(key = "guest_home_stream_saved", contentType = "serial_stream_card") {
                            CustomSerialStreamCard(
                                stream = SerialStreamItem(
                                    id = "guest_home_custom_saved",
                                    name = customWebsiteName.ifBlank { "My Serial Stream" },
                                    subtitle = customWebsiteUrl.substringAfter("://").substringBefore('/'),
                                    tag = "DIRECT STREAM",
                                    streamUrl = customWebsiteUrl,
                                    bgStart = Color(0xFF331B2E),
                                    bgEnd = Color(0xFF1A0D18),
                                    accent = TvBadgeRed
                                ),
                                cardWidth = cardWidth,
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
                    item(key = "guest_home_stream_add", contentType = "serial_stream_add") {
                        AddSerialStreamCard(
                            cardWidth = cardWidth,
                            onClick = { showAddStreamDialog = true }
                        )
                    }
                }
            }

            // Row 4: Live TV • Ready Without Login
            if (BuiltInChannels.liveChannels.isNotEmpty()) {
                item(key = "guest_builtin_live") {
                    SectionHeader(
                        title = "Live TV",
                        trailingText = "${BuiltInChannels.liveChannels.size} channel",
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = BuiltInChannels.liveChannels,
                            key = { it.streamId },
                            contentType = { "guest_live_card" }
                        ) { channel ->
                            MediaPosterCard(
                                title = channel.name,
                                subtitle = null,
                                imageUrl = channel.iconUrl,
                                badgeText = "LIVE",
                                isLive = true,
                                aspectRatio = 16f / 9f,
                                cardWidth = cardWidth,
                                fallbackIcon = Icons.Filled.LiveTv,
                                showSubtitleBelow = false,
                                testTag = "guest_live_channel_${channel.streamId}",
                                onClick = { onPlayLive(channel, BuiltInChannels.liveChannels) }
                            )
                        }
                    }
                }
            }

            item(key = "guest_release_section") {
                Box(modifier = Modifier.padding(horizontal = 24.dp)) {
                    ReleaseSummaryCard(
                        updateState = updateState,
                        connectedGitHubRepo = connectedGitHubRepo,
                        isConfigured = isUpdateConfigured,
                        onDownloadApk = onDownloadApk,
                        onCheckUpdates = onCheckUpdates,
                        onOpenGitHubSettings = onOpenGitHubSettings,
                        onCopyDownloadLink = onCopyDownloadLink,
                        onOpenDownloadLink = onOpenDownloadLink,
                        testTagPrefix = "guest_release"
                    )
                }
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
