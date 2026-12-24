package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.example.ui.theme.TvCrimson
import com.example.ui.theme.TvCrimsonDark
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

private data class QuickSectionTile(
    val tab: TopNavTab,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
)

private val GuestHeroRadialBrush = Brush.radialGradient(
    colors = listOf(
        TvCrimsonDark.copy(alpha = 0.58f),
        Color(0xFF140B14),
        TvObsidian
    ),
    radius = 1200f
)
private val GuestHeroBottomBrush = Brush.verticalGradient(
    listOf(Color.Transparent, TvObsidian.copy(alpha = 0.9f), TvObsidian)
)

/**
 * JioTV+-inspired Home screen displayed immediately without requiring login.
 * Provides full D-pad navigation across all sections and an optional one-tap Xtream connection.
 */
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
    onDownloadApk: () -> Unit = {},
    onCheckUpdates: () -> Unit = {},
    onOpenGitHubSettings: () -> Unit = {},
    onCopyDownloadLink: (String) -> Unit = {},
    onOpenDownloadLink: (String) -> Unit = {},
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null
) {
    val sectionTiles = listOf(
        QuickSectionTile(TopNavTab.DIGITAL_TV, stringResource(R.string.nav_digital_tv), "Live channels & zapping", Icons.Filled.LiveTv, TvCrimson),
        QuickSectionTile(TopNavTab.CATCH_UP, stringResource(R.string.nav_catch_up), "EPG & replay schedule", Icons.Filled.History, Color(0xFF38BDF8)),
        QuickSectionTile(TopNavTab.MOVIES, stringResource(R.string.nav_movies), "HD cinema & details", Icons.Filled.Movie, Color(0xFFF59E0B)),
        QuickSectionTile(TopNavTab.SHOWS, stringResource(R.string.nav_shows), "Seasons & episodes", Icons.Filled.Tv, Color(0xFFA78BFA)),
        QuickSectionTile(TopNavTab.KIDS, stringResource(R.string.nav_kids), "Family & animation", Icons.Filled.ChildCare, Color(0xFF34D399)),
        QuickSectionTile(TopNavTab.MUSIC, stringResource(R.string.nav_music), "Live concerts & hits", Icons.Filled.MusicNote, Color(0xFFFB7185)),
        QuickSectionTile(TopNavTab.SPORTS, stringResource(R.string.nav_sports), "Matches & highlights", Icons.Filled.SportsSoccer, Color(0xFF60A5FA)),
        QuickSectionTile(TopNavTab.SEARCH, stringResource(R.string.nav_search), "Find anything fast", Icons.Filled.Search, Color(0xFFC084FC)),
        QuickSectionTile(TopNavTab.FAVORITES, stringResource(R.string.nav_favorites), "Saved channels & VOD", Icons.Filled.Favorite, TvCrimson),
        QuickSectionTile(TopNavTab.SETTINGS, stringResource(R.string.nav_settings), "Player & server setup", Icons.Filled.Settings, Color(0xFF94A3B8))
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
            .navigationBarsPadding(),
        contentPadding = PaddingValues(bottom = 36.dp)
    ) {
        item(key = "guest_hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .background(GuestHeroRadialBrush)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .align(Alignment.BottomCenter)
                        .background(GuestHeroBottomBrush)
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 28.dp, end = 28.dp, bottom = 28.dp)
                        .widthIn(max = 580.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(TvCrimson)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "ANDROID TV • NO LOGIN REQUIRED",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall,
                        color = TvTextPrimary
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Explore Live Digital TV, Catch Up TV, Movies, Series, Kids, Music, and Sports in a D-pad-ready TV interface. Connect your Xtream Codes provider anytime to stream your catalog.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TvTextSecondary
                    )

                    if (isConnecting) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                color = TvCrimson,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.login_auto_logging_in),
                                style = MaterialTheme.typography.titleSmall,
                                color = TvTextPrimary
                            )
                        }
                    } else if (!errorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(TvCrimsonDark.copy(alpha = 0.45f))
                                .border(1.dp, TvCrimson.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TvTextPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    val heroRelease = updateState.verifiedReleaseInfo()
                    val heroApkLabel = when (updateState) {
                        is UpdateCheckState.ReadyToInstall -> stringResource(R.string.update_install_now)
                        is UpdateCheckState.Downloading -> "${updateState.progressPercent}%"
                        is UpdateCheckState.Available -> "Download APK ${updateState.info.displayVersion}"
                        else -> stringResource(R.string.update_download_apk_button)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvActionButton(
                            label = stringResource(R.string.nav_digital_tv),
                            icon = Icons.Filled.LiveTv,
                            isPrimary = true,
                            onClick = { onSelectTab(TopNavTab.DIGITAL_TV) },
                            modifier = Modifier
                                .widthIn(min = 152.dp)
                                .then(if (firstContentFocusRequester != null) Modifier.focusRequester(firstContentFocusRequester) else Modifier)
                                .focusProperties {
                                    if (topNavFocusRequester != null) up = topNavFocusRequester
                                },
                            testTag = "guest_open_live_tv_button"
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
                    }
                }
            }
        }

        if (BuiltInChannels.liveChannels.isNotEmpty()) {
            item(key = "guest_builtin_live") {
                Spacer(modifier = Modifier.height(6.dp))
                SectionHeader(
                    title = "Live TV • Ready Without Login",
                    trailingText = "${BuiltInChannels.liveChannels.size} channel",
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(
                        items = BuiltInChannels.liveChannels,
                        key = { it.streamId },
                        contentType = { "guest_live_card" }
                    ) { channel ->
                        MediaPosterCard(
                            title = channel.name,
                            subtitle = channel.categoryName,
                            imageUrl = channel.iconUrl,
                            badgeText = "LIVE",
                            isLive = true,
                            aspectRatio = 16f / 9f,
                            cardWidth = 230.dp,
                            fallbackIcon = Icons.Filled.LiveTv,
                            testTag = "guest_live_channel_${channel.streamId}",
                            onClick = { onPlayLive(channel, BuiltInChannels.liveChannels) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }

        item(key = "guest_sections") {
            Spacer(modifier = Modifier.height(10.dp))
            SectionHeader(
                title = "Browse TV Sections",
                trailingText = "10 sections",
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(sectionTiles, key = { it.tab.route }, contentType = { "guest_tile" }) { tile ->
                    TvFocusableCard(
                        onClick = { onSelectTab(tile.tab) },
                        backgroundColor = TvSurface,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .width(200.dp)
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
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(tile.accent.copy(alpha = 0.2f))
                                    .border(1.dp, tile.accent.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = tile.icon,
                                    contentDescription = tile.title,
                                    tint = tile.accent,
                                    modifier = Modifier.size(19.dp)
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
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TvTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "guest_release_section") {
            Spacer(modifier = Modifier.height(22.dp))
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
