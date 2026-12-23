package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.AccountInfo
import com.example.data.model.LiveStreamFormat
import com.example.data.update.UpdateCheckState
import com.example.ui.components.AboutSystemCoreSection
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

@Composable
fun SettingsScreen(
    account: AccountInfo?,
    providerLabel: String,
    isStarshareConfigured: Boolean,
    liveStreamFormat: LiveStreamFormat,
    autoPlayNextEpisode: Boolean,
    statusMessage: String?,
    onSelectLiveFormat: (LiveStreamFormat) -> Unit,
    onToggleAutoPlayNext: (Boolean) -> Unit,
    onRefreshCatalog: () -> Unit,
    onClearHistory: () -> Unit,
    onClearFavorites: () -> Unit,
    onConnectStarshare: () -> Unit,
    onConnectAccount: () -> Unit,
    onLogout: () -> Unit,
    updateState: UpdateCheckState = UpdateCheckState.Idle,
    updateFeedUrl: String = "",
    onSaveUpdateFeedUrl: (String) -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {}
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    var draftUpdateUrl by remember(updateFeedUrl) { mutableStateOf(updateFeedUrl) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(top = 90.dp, start = 28.dp, end = 28.dp, bottom = 36.dp),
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
                            "Starshare credentials are ready in Secrets. Tap below to connect without entering a password."
                        } else {
                            "Browsing without login. Add Starshare or another Xtream Codes provider to load Live TV, Catch Up EPG, Movies, and Series."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = TvTextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvActionButton(
                            label = if (isStarshareConfigured) "Connect Starshare" else "Add Starshare",
                            icon = Icons.Filled.Shield,
                            isPrimary = true,
                            onClick = onConnectStarshare,
                            testTag = "settings_starshare_button"
                        )
                        TvActionButton(
                            label = "Other Xtream",
                            icon = Icons.Filled.Refresh,
                            onClick = onConnectAccount,
                            testTag = "settings_connect_button"
                        )
                    }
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

        // App Updates Card
        Surface(
            color = TvSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, TvCardBorder),
            modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = TvCrimson)
                    Text(
                        text = stringResource(R.string.settings_updates_section),
                        style = MaterialTheme.typography.titleLarge,
                        color = TvTextPrimary
                    )
                }

                SettingsInfoRow(
                    label = "Installed Version",
                    value = "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})"
                )

                val (statusLabel, statusColor) = when (updateState) {
                    is UpdateCheckState.Checking -> "Checking for updates…" to TvTextSecondary
                    is UpdateCheckState.UpToDate -> "Up to date (v${updateState.currentVersionName})" to TvLiveGreen
                    is UpdateCheckState.Available -> "Update available: v${updateState.info.versionName}" to TvCrimson
                    is UpdateCheckState.Downloading -> "Downloading v${updateState.info.versionName} (${updateState.progressPercent}%)" to TvLiveGreen
                    is UpdateCheckState.ReadyToInstall -> "Ready to install v${updateState.info.versionName}" to TvLiveGreen
                    is UpdateCheckState.Error -> updateState.message to TvCrimson
                    is UpdateCheckState.NotConfigured -> "No update URL configured yet" to TvTextMuted
                    is UpdateCheckState.Idle -> "Ready to check" to TvTextSecondary
                }
                SettingsInfoRow("Update Status", statusLabel, valueColor = statusColor)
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
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = TvCardBorder,
                        focusedTextColor = TvTextPrimary,
                        unfocusedTextColor = TvTextPrimary,
                        focusedLabelColor = Color.White,
                        unfocusedLabelColor = TvTextSecondary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("settings_update_url_input")
                )

                Text(
                    text = "Host a version.json file on HTTPS with versionCode, versionName, releaseNotes, apkUrl (or storeUrl), and optional sha256.",
                    style = MaterialTheme.typography.labelMedium,
                    color = TvTextMuted
                )

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvActionButton(
                        label = stringResource(R.string.update_save_url_button),
                        icon = Icons.Filled.Shield,
                        isPrimary = false,
                        onClick = { onSaveUpdateFeedUrl(draftUpdateUrl) },
                        testTag = "settings_save_update_url"
                    )
                    TvActionButton(
                        label = stringResource(R.string.update_check_button),
                        icon = Icons.Filled.Refresh,
                        isPrimary = updateState !is UpdateCheckState.Available,
                        onClick = onCheckForUpdates,
                        testTag = "settings_check_updates"
                    )
                    if (updateState is UpdateCheckState.Available || updateState is UpdateCheckState.ReadyToInstall) {
                        TvActionButton(
                            label = stringResource(R.string.update_now),
                            icon = Icons.Filled.SystemUpdate,
                            isPrimary = true,
                            onClick = onOpenUpdateDialog,
                            testTag = "settings_update_now_button"
                        )
                    }
                }
            }
        }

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
