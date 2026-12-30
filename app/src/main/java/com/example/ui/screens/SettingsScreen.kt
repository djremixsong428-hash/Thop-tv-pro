package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.example.BuildConfig
import com.example.R
import com.example.data.model.AccountInfo
import com.example.data.model.LiveStreamFormat
import com.example.data.update.UpdateCheckState
import com.example.ui.components.AboutSystemCoreSection
import com.example.ui.components.ReleaseSummaryCard
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvCategoryChip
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
fun SettingsScreen(
    account: AccountInfo?,
    providerLabel: String,
    isStarshareConfigured: Boolean,
    hasSavedCredentials: Boolean = false,
    autoLoginEnabled: Boolean = true,
    liveStreamFormat: LiveStreamFormat,
    autoPlayNextEpisode: Boolean,
    autoSyncIntervalHours: Int = com.example.data.local.AppPreferences.DEFAULT_SYNC_INTERVAL_HOURS,
    statusMessage: String?,
    onSelectLiveFormat: (LiveStreamFormat) -> Unit,
    onToggleAutoPlayNext: (Boolean) -> Unit,
    onToggleAutoLogin: (Boolean) -> Unit = {},
    onAutoLoginNow: () -> Unit = {},
    onSelectAutoSyncIntervalHours: (Int) -> Unit = {},
    onRefreshCatalog: () -> Unit,
    onClearHistory: () -> Unit,
    onClearFavorites: () -> Unit,
    onConnectStarshare: () -> Unit,
    onConnectAccount: () -> Unit,
    onLogout: () -> Unit,
    updateState: UpdateCheckState = UpdateCheckState.Idle,
    updateFeedUrl: String = "",
    connectedGitHubRepo: String = "",
    onSaveUpdateFeedUrl: (String) -> Unit = {},
    onDisconnectGitHub: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {},
    onDownloadApk: () -> Unit = {},
    onCopyDownloadLink: (String) -> Unit = {},
    onOpenExternalUrl: (String) -> Unit = {},
    m3uPlaylistUrl: String = "",
    m3uChannelCount: Int = 0,
    m3uEpgUrl: String? = null,
    isLoadingM3u: Boolean = false,
    m3uErrorMessage: String? = null,
    onSaveM3uUrl: (String) -> Unit = {},
    onRefreshM3u: () -> Unit = {},
    onClearM3u: () -> Unit = {},
    preferredPlayerId: String = "internal",
    onSelectPreferredPlayer: (String) -> Unit = {},
    onCopyM3uUrlForDesktop: (String) -> Unit = {},
    stalkerPortalUrl: String = "",
    stalkerMacAddress: String = "",
    stalkerChannelCount: Int = 0,
    isLoadingStalker: Boolean = false,
    stalkerErrorMessage: String? = null,
    onConnectStalker: (portalUrl: String, macAddress: String) -> Unit = { _, _ -> },
    onRefreshStalker: () -> Unit = {},
    onClearStalker: () -> Unit = {}
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    val friendlyRepoUrl = remember(connectedGitHubRepo, updateFeedUrl) {
        if (connectedGitHubRepo.isNotBlank()) "https://github.com/$connectedGitHubRepo" else updateFeedUrl
    }
    var draftUpdateUrl by remember(friendlyRepoUrl) { mutableStateOf(friendlyRepoUrl) }
    var draftM3uUrl by remember(m3uPlaylistUrl) { mutableStateOf(m3uPlaylistUrl) }
    var draftStalkerUrl by remember(stalkerPortalUrl) { mutableStateOf(stalkerPortalUrl) }
    var draftStalkerMac by remember(stalkerMacAddress) { mutableStateOf(stalkerMacAddress) }
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val githubInputFocusRequester = remember { FocusRequester() }
    var githubSectionScrollY by remember { mutableStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
            .statusBarsPadding()
            .padding(top = 78.dp)
            .navigationBarsPadding()
            .windowInsetsPadding(
                WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Horizontal)
            )
            .verticalScroll(scrollState)
            .padding(top = 8.dp, start = 24.dp, end = 24.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineLarge,
            color = TvTextPrimary
        )

        if (!statusMessage.isNullOrBlank()) {
            Surface(
                color = TvSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, TvLiveGreen.copy(alpha = 0.55f)),
                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
            ) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvTextPrimary,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        // Account & Provider Card
        Surface(
            color = TvSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, TvCardBorder),
            modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_account_section),
                    style = MaterialTheme.typography.titleLarge,
                    color = TvTextPrimary
                )
                if (account != null) {
                    SettingsInfoRow("Provider", providerLabel)
                    SettingsInfoRow(stringResource(R.string.settings_server_label), account.serverUrl)
                    SettingsInfoRow(stringResource(R.string.settings_user_label), account.username)
                    SettingsInfoRow(stringResource(R.string.settings_status_label), account.status, valueColor = TvLiveGreen)
                    SettingsInfoRow(stringResource(R.string.settings_expiry_label), account.expDateFormatted)
                    SettingsInfoRow(
                        stringResource(R.string.settings_connections_label),
                        "${account.activeConnections} / ${account.maxConnections}"
                    )
                    val isHttps = account.serverUrl.startsWith("https://", ignoreCase = true)
                    val securityLabel = if (isHttps) {
                        "HTTPS Encrypted • Keystore Protected"
                    } else {
                        "HTTP (Unencrypted Transit) • Keystore Protected"
                    }
                    val securityColor = if (isHttps) TvLiveGreen else Color(0xFFF59E0B)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = securityColor)
                        Text(
                            text = securityLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = securityColor
                        )
                    }
                } else {
                    Text(
                        text = if (isStarshareConfigured) {
                            "No login required for built-in Live TV. Starshare is ready in build secrets for automatic login."
                        } else if (hasSavedCredentials) {
                            "Saved provider credentials found. Enable Auto-Login or tap Auto-Login Now to load your full catalog."
                        } else {
                            "Using Thop TV without login. Built-in Live TV, Search, Favorites, and Settings work right away. Enter provider details once to enable automatic login on every launch."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = TvTextSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isStarshareConfigured) {
                            TvActionButton(
                                label = "Connect Starshare",
                                icon = Icons.Filled.Shield,
                                isPrimary = true,
                                onClick = onConnectStarshare,
                                testTag = "settings_starshare_button"
                            )
                        } else if (hasSavedCredentials) {
                            TvActionButton(
                                label = stringResource(R.string.login_auto_login_button),
                                icon = Icons.Filled.Refresh,
                                isPrimary = true,
                                onClick = onAutoLoginNow,
                                testTag = "settings_auto_login_now_button"
                            )
                        }
                        TvActionButton(
                            label = "Provider Login Setup",
                            icon = Icons.Filled.Refresh,
                            isPrimary = !isStarshareConfigured && !hasSavedCredentials,
                            onClick = onConnectAccount,
                            testTag = "settings_connect_button"
                        )
                    }
                }

                // Auto-Login on Startup toggle
                val autoLoginSubtitle = when {
                    !autoLoginEnabled -> stringResource(R.string.settings_auto_login_status_off)
                    account != null -> stringResource(R.string.settings_auto_login_status_active)
                    isStarshareConfigured -> stringResource(R.string.settings_auto_login_status_secrets)
                    hasSavedCredentials -> stringResource(R.string.settings_auto_login_status_saved)
                    else -> stringResource(R.string.settings_auto_login_status_missing)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.login_auto_login_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = TvTextPrimary
                        )
                        Text(
                            text = autoLoginSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TvTextMuted
                        )
                    }
                    Switch(
                        checked = autoLoginEnabled,
                        onCheckedChange = onToggleAutoLogin,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = TvCrimson
                        ),
                        modifier = Modifier.testTag("settings_auto_login_switch")
                    )
                }
            }
        }

        // Playback Preferences Card
        Surface(
            color = TvSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, TvCardBorder),
            modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_playback_section),
                    style = MaterialTheme.typography.titleLarge,
                    color = TvTextPrimary
                )

                SettingsInfoRow("Content Language", "Hindi & Marathi Only", valueColor = TvLiveGreen)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.settings_preferred_player_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = TvTextSecondary
                    )
                    Text(
                        text = stringResource(R.string.settings_preferred_player_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = TvTextMuted
                    )
                    val playerCtx = androidx.compose.ui.platform.LocalContext.current
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.example.ui.player.ExternalPlayerApp.entries.forEach { app ->
                            val isInstalled = app.packageName == null ||
                                com.example.ui.player.ExternalPlayerLauncher.isInstalled(playerCtx, app)
                            val shortName = when (app) {
                                com.example.ui.player.ExternalPlayerApp.INTERNAL -> "Built-in"
                                com.example.ui.player.ExternalPlayerApp.CHOOSER -> "Choose App"
                                else -> if (isInstalled) "${app.displayName} ✓" else app.displayName
                            }
                            TvCategoryChip(
                                label = shortName,
                                selected = preferredPlayerId == app.id,
                                onClick = { onSelectPreferredPlayer(app.id) },
                                testTag = "settings_player_${app.id}"
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.settings_stream_format),
                        style = MaterialTheme.typography.titleMedium,
                        color = TvTextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LiveStreamFormat.entries.forEach { format ->
                            TvCategoryChip(
                                label = format.label,
                                selected = liveStreamFormat == format,
                                onClick = { onSelectLiveFormat(format) },
                                testTag = "settings_format_${format.extension}"
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_auto_next),
                            style = MaterialTheme.typography.titleMedium,
                            color = TvTextPrimary
                        )
                        Text(
                            text = "Automatically start the next episode when playback finishes.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvTextMuted
                        )
                    }
                    Switch(
                        checked = autoPlayNextEpisode,
                        onCheckedChange = onToggleAutoPlayNext,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = TvCrimson
                        ),
                        modifier = Modifier.testTag("settings_autoplay_switch")
                    )
                }
            }
        }

        // Library & Actions Card
        Surface(
            color = TvSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, TvCardBorder),
            modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_data_section),
                    style = MaterialTheme.typography.titleLarge,
                    color = TvTextPrimary
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.settings_auto_sync_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = TvTextSecondary
                    )
                    Text(
                        text = stringResource(R.string.settings_auto_sync_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = TvTextMuted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TvCategoryChip(
                            label = stringResource(R.string.settings_sync_twice_daily),
                            selected = autoSyncIntervalHours <= com.example.data.local.AppPreferences.SYNC_INTERVAL_TWICE_DAILY_HOURS,
                            onClick = {
                                onSelectAutoSyncIntervalHours(com.example.data.local.AppPreferences.SYNC_INTERVAL_TWICE_DAILY_HOURS)
                            },
                            testTag = "settings_sync_12h"
                        )
                        TvCategoryChip(
                            label = stringResource(R.string.settings_sync_once_daily),
                            selected = autoSyncIntervalHours >= com.example.data.local.AppPreferences.SYNC_INTERVAL_ONCE_DAILY_HOURS,
                            onClick = {
                                onSelectAutoSyncIntervalHours(com.example.data.local.AppPreferences.SYNC_INTERVAL_ONCE_DAILY_HOURS)
                            },
                            testTag = "settings_sync_24h"
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvActionButton(
                        label = stringResource(R.string.action_refresh),
                        icon = Icons.Filled.Refresh,
                        onClick = onRefreshCatalog,
                        testTag = "settings_refresh_catalog"
                    )
                    TvActionButton(
                        label = stringResource(R.string.action_clear_history),
                        icon = Icons.Filled.DeleteOutline,
                        onClick = onClearHistory,
                        testTag = "settings_clear_history"
                    )
                    TvActionButton(
                        label = stringResource(R.string.action_clear_favorites),
                        icon = Icons.Filled.DeleteOutline,
                        onClick = onClearFavorites,
                        testTag = "settings_clear_favorites"
                    )
                }
                if (account != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    TvActionButton(
                        label = stringResource(R.string.action_logout),
                        icon = Icons.AutoMirrored.Filled.Logout,
                        isPrimary = true,
                        onClick = { showLogoutDialog = true },
                        testTag = "settings_logout_button"
                    )
                }
            }
        }

        // M3U / M3U8 Live TV Playlist Card
        Surface(
            color = TvSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                1.dp,
                if (m3uChannelCount > 0) TvLiveGreen.copy(alpha = 0.45f) else TvCardBorder
            ),
            modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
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
                        text = stringResource(R.string.m3u_settings_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = TvTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (isLoadingM3u) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CircularProgressIndicator(
                                color = TvCrimson,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.m3u_loading),
                                style = MaterialTheme.typography.labelMedium,
                                color = TvTextSecondary
                            )
                        }
                    } else if (m3uChannelCount > 0) {
                        Surface(
                            color = TvLiveGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, TvLiveGreen.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = stringResource(R.string.m3u_channels_count, m3uChannelCount),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = TvLiveGreen,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.m3u_settings_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvTextSecondary
                )
                OutlinedTextField(
                    value = draftM3uUrl,
                    onValueChange = { draftM3uUrl = it },
                    label = { Text(stringResource(R.string.m3u_url_label)) },
                    placeholder = { Text(stringResource(R.string.m3u_url_placeholder)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TvCrimson,
                        unfocusedBorderColor = TvCardBorder,
                        focusedLabelColor = TvTextPrimary,
                        unfocusedLabelColor = TvTextMuted,
                        focusedTextColor = TvTextPrimary,
                        unfocusedTextColor = TvTextPrimary,
                        cursorColor = TvCrimson
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_m3u_url_input")
                )
                if (!m3uEpgUrl.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.m3u_epg_detected, m3uEpgUrl),
                        style = MaterialTheme.typography.bodySmall,
                        color = TvLiveGreen
                    )
                }
                if (!m3uErrorMessage.isNullOrBlank()) {
                    Text(
                        text = m3uErrorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = TvCrimson
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TvActionButton(
                        label = stringResource(R.string.m3u_save_load),
                        icon = Icons.Filled.Refresh,
                        isPrimary = true,
                        onClick = { onSaveM3uUrl(draftM3uUrl) },
                        testTag = "settings_m3u_save_button"
                    )
                    if (m3uPlaylistUrl.isNotBlank()) {
                        TvActionButton(
                            label = stringResource(R.string.m3u_reload),
                            icon = Icons.Filled.Refresh,
                            onClick = onRefreshM3u,
                            testTag = "settings_m3u_reload_button"
                        )
                        TvActionButton(
                            label = stringResource(R.string.m3u_copy_for_desktop),
                            icon = Icons.Filled.Code,
                            onClick = { onCopyM3uUrlForDesktop(m3uPlaylistUrl) },
                            testTag = "settings_m3u_copy_desktop_button"
                        )
                        TvActionButton(
                            label = stringResource(R.string.m3u_clear),
                            icon = Icons.Filled.DeleteOutline,
                            onClick = {
                                draftM3uUrl = ""
                                onClearM3u()
                            },
                            testTag = "settings_m3u_clear_button"
                        )
                    }
                }
            }
        }

        // Stalker Portal (Ministra / MAG) Card — user enters their own authorized Portal URL & MAC
        Surface(
            color = TvSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                1.dp,
                if (stalkerChannelCount > 0) TvLiveGreen.copy(alpha = 0.45f) else TvCardBorder
            ),
            modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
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
                        text = stringResource(R.string.stalker_settings_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = TvTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (isLoadingStalker) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CircularProgressIndicator(
                                color = TvCrimson,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.stalker_connecting),
                                style = MaterialTheme.typography.labelMedium,
                                color = TvTextSecondary
                            )
                        }
                    } else if (stalkerChannelCount > 0) {
                        Surface(
                            color = TvLiveGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, TvLiveGreen.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = stringResource(R.string.m3u_channels_count, stalkerChannelCount),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = TvLiveGreen,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.stalker_settings_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvTextSecondary
                )
                val isStalkerUrlError = stalkerErrorMessage?.contains("URL", ignoreCase = true) == true
                val isStalkerMacError = stalkerErrorMessage?.contains("MAC", ignoreCase = true) == true
                OutlinedTextField(
                    value = draftStalkerUrl,
                    onValueChange = { draftStalkerUrl = it },
                    label = { Text(stringResource(R.string.stalker_url_label)) },
                    placeholder = { Text(stringResource(R.string.stalker_url_placeholder)) },
                    isError = isStalkerUrlError,
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TvCrimson,
                        unfocusedBorderColor = TvCardBorder,
                        errorBorderColor = TvCrimson,
                        errorLabelColor = TvCrimson,
                        focusedLabelColor = TvTextPrimary,
                        unfocusedLabelColor = TvTextMuted,
                        focusedTextColor = TvTextPrimary,
                        unfocusedTextColor = TvTextPrimary,
                        cursorColor = TvCrimson
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_stalker_url_input")
                )
                OutlinedTextField(
                    value = draftStalkerMac,
                    onValueChange = { draftStalkerMac = it },
                    label = { Text(stringResource(R.string.stalker_mac_label)) },
                    placeholder = { Text(stringResource(R.string.stalker_mac_placeholder)) },
                    isError = isStalkerMacError,
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TvCrimson,
                        unfocusedBorderColor = TvCardBorder,
                        errorBorderColor = TvCrimson,
                        errorLabelColor = TvCrimson,
                        focusedLabelColor = TvTextPrimary,
                        unfocusedLabelColor = TvTextMuted,
                        focusedTextColor = TvTextPrimary,
                        unfocusedTextColor = TvTextPrimary,
                        cursorColor = TvCrimson
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_stalker_mac_input")
                )
                if (!stalkerErrorMessage.isNullOrBlank()) {
                    Text(
                        text = stalkerErrorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = TvCrimson
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TvActionButton(
                        label = stringResource(R.string.stalker_connect_load),
                        icon = Icons.Filled.Shield,
                        isPrimary = true,
                        onClick = { onConnectStalker(draftStalkerUrl, draftStalkerMac) },
                        testTag = "settings_stalker_connect_button"
                    )
                    if (!stalkerErrorMessage.isNullOrBlank() && !isLoadingStalker) {
                        TvActionButton(
                            label = stringResource(R.string.stalker_retry_connection),
                            icon = Icons.Filled.Refresh,
                            onClick = { onConnectStalker(draftStalkerUrl, draftStalkerMac) },
                            testTag = "settings_stalker_retry_button"
                        )
                    } else if (stalkerPortalUrl.isNotBlank()) {
                        TvActionButton(
                            label = stringResource(R.string.m3u_reload),
                            icon = Icons.Filled.Refresh,
                            onClick = onRefreshStalker,
                            testTag = "settings_stalker_reload_button"
                        )
                    }
                    if (stalkerPortalUrl.isNotBlank()) {
                        TvActionButton(
                            label = stringResource(R.string.stalker_disconnect),
                            icon = Icons.Filled.DeleteOutline,
                            onClick = {
                                draftStalkerUrl = ""
                                draftStalkerMac = ""
                                onClearStalker()
                            },
                            testTag = "settings_stalker_clear_button"
                        )
                    }
                }
            }
        }

        // GitHub Integration & Source-Code Sync Card
        val isRepoConnected = connectedGitHubRepo.isNotBlank() || updateFeedUrl.isNotBlank()
        Surface(
            color = TvSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, if (isRepoConnected) TvLiveGreen.copy(alpha = 0.45f) else TvCardBorder),
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    githubSectionScrollY = (coords.positionInParent().y.toInt() - 120).coerceAtLeast(0)
                }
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Code, contentDescription = null, tint = TvCrimson)
                        Text(
                            text = stringResource(R.string.settings_updates_section),
                            style = MaterialTheme.typography.titleLarge,
                            color = TvTextPrimary
                        )
                    }
                    val statusBadgeColor = if (isRepoConnected) TvLiveGreen else TvTextMuted
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(statusBadgeColor.copy(alpha = 0.18f))
                            .border(1.dp, statusBadgeColor.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (isRepoConnected) R.string.github_connected_badge else R.string.github_not_connected_badge
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isRepoConnected) TvLiveGreen else TvTextSecondary
                        )
                    }
                }

                SettingsInfoRow(
                    label = "Installed Version",
                    value = "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})"
                )
                if (connectedGitHubRepo.isNotBlank()) {
                    SettingsInfoRow(
                        label = "Repository",
                        value = connectedGitHubRepo,
                        valueColor = TvLiveGreen
                    )
                }
                SettingsInfoRow(
                    label = stringResource(R.string.update_auto_check_label),
                    value = stringResource(R.string.update_auto_check_value),
                    valueColor = TvTextSecondary
                )

                OutlinedTextField(
                    value = draftUpdateUrl,
                    onValueChange = { draftUpdateUrl = it },
                    label = { Text(stringResource(R.string.update_url_label)) },
                    placeholder = { Text(stringResource(R.string.update_url_hint), color = TvTextMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onSaveUpdateFeedUrl(draftUpdateUrl) }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = TvCardBorder,
                        focusedTextColor = TvTextPrimary,
                        unfocusedTextColor = TvTextPrimary,
                        focusedLabelColor = Color.White,
                        unfocusedLabelColor = TvTextSecondary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(githubInputFocusRequester)
                        .testTag("settings_update_url_input")
                )

                val inlineStatus: Pair<String, Color>? = when (updateState) {
                    is UpdateCheckState.Checking -> "Checking GitHub releases…" to Color(0xFF38BDF8)
                    is UpdateCheckState.Error -> updateState.message to Color(0xFFF59E0B)
                    is UpdateCheckState.Available -> "Update available: ${updateState.info.displayVersion}" to TvLiveGreen
                    is UpdateCheckState.UpToDate -> {
                        val rel = updateState.latestRelease
                        if (rel != null) {
                            "Connected • Latest release ${rel.displayVersion}" to TvLiveGreen
                        } else {
                            "Up to date (v${updateState.currentVersionName})" to TvLiveGreen
                        }
                    }
                    else -> null
                }
                if (inlineStatus != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(inlineStatus.second.copy(alpha = 0.14f))
                            .border(1.dp, inlineStatus.second.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = inlineStatus.first,
                            style = MaterialTheme.typography.bodySmall,
                            color = TvTextPrimary
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TvActionButton(
                        label = stringResource(R.string.github_connect_repo_button),
                        icon = Icons.Filled.Shield,
                        isPrimary = true,
                        onClick = { onSaveUpdateFeedUrl(draftUpdateUrl) },
                        testTag = "settings_save_update_url"
                    )
                    TvActionButton(
                        label = stringResource(R.string.update_check_button),
                        icon = Icons.Filled.Refresh,
                        isPrimary = false,
                        onClick = onCheckForUpdates,
                        testTag = "settings_check_updates"
                    )
                    if (connectedGitHubRepo.isNotBlank()) {
                        TvActionButton(
                            label = stringResource(R.string.github_open_repo_button),
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            isPrimary = false,
                            onClick = { onOpenExternalUrl("https://github.com/$connectedGitHubRepo") },
                            testTag = "settings_open_github_repo"
                        )
                    }
                    if (isRepoConnected) {
                        TvActionButton(
                            label = stringResource(R.string.github_disconnect_button),
                            icon = Icons.Filled.LinkOff,
                            isPrimary = false,
                            onClick = {
                                draftUpdateUrl = ""
                                onDisconnectGitHub()
                            },
                            testTag = "settings_disconnect_github"
                        )
                    }
                }

                // Secure source-code sync note (never embeds GitHub tokens in the APK)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(TvSurfaceElevated)
                        .border(1.dp, TvCardBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Sync,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = stringResource(R.string.github_sync_info_title),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = TvTextPrimary
                            )
                            Text(
                                text = stringResource(R.string.github_sync_info_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = TvTextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Latest Release & Verified APK Download Card
        ReleaseSummaryCard(
            updateState = updateState,
            connectedGitHubRepo = connectedGitHubRepo,
            isConfigured = isRepoConnected,
            onDownloadApk = {
                if (updateState is UpdateCheckState.ReadyToInstall) {
                    onOpenUpdateDialog()
                } else {
                    onDownloadApk()
                }
            },
            onCheckUpdates = onCheckForUpdates,
            onOpenGitHubSettings = {
                coroutineScope.launch {
                    scrollState.animateScrollTo(githubSectionScrollY)
                    runCatching { githubInputFocusRequester.requestFocus() }
                }
            },
            onCopyDownloadLink = onCopyDownloadLink,
            onOpenDownloadLink = onOpenExternalUrl,
            testTagPrefix = "settings_release"
        )

        // About App: Security Core, Stream Protocol & Core Architects
        AboutSystemCoreSection()
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = TvSurfaceElevated,
            title = {
                Text(
                    text = stringResource(R.string.settings_logout_confirm_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TvTextPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_logout_confirm_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TvTextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    modifier = Modifier.testTag("settings_logout_confirm")
                ) {
                    Text(stringResource(R.string.action_logout), color = TvCrimson, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = TvTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingsInfoRow(
    label: String,
    value: String,
    valueColor: Color = TvTextPrimary
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = TvTextMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = valueColor
        )
    }
}
