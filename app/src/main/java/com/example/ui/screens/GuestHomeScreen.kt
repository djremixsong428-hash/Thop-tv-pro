package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AuthorizedMovieItem
import com.example.data.model.LibraryItem
import com.example.data.model.LiveChannel
import com.example.data.model.TopNavTab
import com.example.data.model.ZdkSerial
import com.example.data.update.UpdateCheckState
import com.example.ui.components.ReleaseSummaryCard
import com.example.ui.components.TvActionButton
import com.example.ui.components.verifiedReleaseInfo
import com.example.ui.theme.TvAccentBlueBright
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

/**
 * Clean minimal Thop TV home screen with all Live TV, Movies, and TV Serials removed.
 * Provides quick access to Favorites, Search, Settings, and GitHub app updates.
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
    authorizedMovies: List<AuthorizedMovieItem> = emptyList(),
    importedSerials: List<ZdkSerial> = emptyList(),
    onOpenAuthorizedMovie: (AuthorizedMovieItem) -> Unit = {},
    onOpenImportedSerial: (ZdkSerial) -> Unit = {},
    onSelectTab: (TopNavTab) -> Unit,
    onPlayLive: (LiveChannel, List<LiveChannel>) -> Unit = { _, _ -> },
    onConnectStarshare: () -> Unit = {},
    onAutoLoginNow: () -> Unit = {},
    onOpenConnect: () -> Unit = {},
    customWebsiteName: String = "",
    customWebsiteUrl: String = "",
    onSaveCustomWebsite: (name: String, normalizedUrl: String) -> Unit = { _, _ -> },
    onPlayCustomStream: (name: String, url: String) -> Unit = { _, _ -> },
    onDownloadApk: () -> Unit = {},
    onCheckUpdates: () -> Unit = {},
    onOpenGitHubSettings: () -> Unit = {},
    onCopyDownloadLink: (String) -> Unit = {},
    onOpenDownloadLink: (String) -> Unit = {},
    recentHistory: List<LibraryItem> = emptyList(),
    favoriteKeys: Set<String> = emptySet(),
    extraLiveChannels: List<LiveChannel> = emptyList(),
    onToggleFavorite: ((LiveChannel) -> Unit)? = null,
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null
) {
    val scrollState = rememberScrollState()
    val releaseInfo = updateState.verifiedReleaseInfo()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(top = 86.dp, start = 24.dp, end = 24.dp, bottom = 32.dp)
            .testTag("clean_home_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Surface(
                color = TvSurface,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, TvCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        color = TvAccentBlueBright.copy(alpha = 0.14f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, TvAccentBlueBright.copy(alpha = 0.35f)),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Tv,
                                contentDescription = stringResource(R.string.app_name),
                                tint = TvAccentBlueBright,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = TvTextPrimary,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Open Portal VOD to connect your Stalker endpoint with a registered MAC address, or use Favorites, Search, and Settings.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TvTextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 480.dp)
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val firstModifier = Modifier
                            .let { m -> if (firstContentFocusRequester != null) m.focusRequester(firstContentFocusRequester) else m }
                            .let { m ->
                                if (topNavFocusRequester != null) {
                                    m.focusProperties { up = topNavFocusRequester }
                                } else m
                            }

                        TvActionButton(
                            label = stringResource(R.string.nav_portal_vod),
                            icon = Icons.Filled.Tv,
                            isPrimary = true,
                            onClick = { onSelectTab(TopNavTab.STALKER_VOD) },
                            modifier = firstModifier,
                            testTag = "home_portal_vod_button"
                        )
                        TvActionButton(
                            label = stringResource(R.string.nav_favorites),
                            icon = Icons.Filled.Favorite,
                            onClick = { onSelectTab(TopNavTab.FAVORITES) },
                            testTag = "home_favorites_button"
                        )
                        TvActionButton(
                            label = stringResource(R.string.nav_search),
                            icon = Icons.Filled.Search,
                            onClick = { onSelectTab(TopNavTab.SEARCH) },
                            testTag = "home_search_button"
                        )
                        TvActionButton(
                            label = stringResource(R.string.nav_settings),
                            icon = Icons.Filled.Settings,
                            onClick = { onSelectTab(TopNavTab.SETTINGS) },
                            testTag = "home_settings_button"
                        )
                        if (isUpdateConfigured || connectedGitHubRepo.isNotBlank()) {
                            TvActionButton(
                                label = stringResource(R.string.update_check_button),
                                icon = Icons.Filled.SystemUpdate,
                                onClick = onCheckUpdates,
                                testTag = "home_check_updates_button"
                            )
                        } else {
                            TvActionButton(
                                label = stringResource(R.string.github_connect_repo_button),
                                icon = Icons.Filled.CloudQueue,
                                onClick = onOpenGitHubSettings,
                                testTag = "home_connect_github_button"
                            )
                        }
                    }
                }
            }

            if (releaseInfo != null) {
                ReleaseSummaryCard(
                    updateState = updateState,
                    connectedGitHubRepo = connectedGitHubRepo,
                    isConfigured = isUpdateConfigured || connectedGitHubRepo.isNotBlank(),
                    onDownloadApk = onDownloadApk,
                    onCheckUpdates = onCheckUpdates,
                    onCopyDownloadLink = onCopyDownloadLink,
                    onOpenDownloadLink = onOpenDownloadLink,
                    onOpenGitHubSettings = onOpenGitHubSettings
                )
            }
        }
    }
}
