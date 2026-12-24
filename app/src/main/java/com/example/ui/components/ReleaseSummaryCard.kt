package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.update.AppUpdateInfo
import com.example.data.update.UpdateCheckState
import com.example.data.update.formatFileSize
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvCrimson
import com.example.ui.theme.TvCrimsonDark
import com.example.ui.theme.TvLiveGreen
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvSurfaceElevated
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

fun UpdateCheckState.verifiedReleaseInfo(): AppUpdateInfo? = when (this) {
    is UpdateCheckState.Available -> info
    is UpdateCheckState.UpToDate -> latestRelease
    is UpdateCheckState.Downloading -> info
    is UpdateCheckState.ReadyToInstall -> info
    is UpdateCheckState.Error -> info
    else -> null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReleaseSummaryCard(
    updateState: UpdateCheckState,
    connectedGitHubRepo: String,
    isConfigured: Boolean,
    onDownloadApk: () -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenGitHubSettings: (() -> Unit)? = null,
    onCopyDownloadLink: (String) -> Unit = {},
    onOpenDownloadLink: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    testTagPrefix: String = "release"
) {
    val release = updateState.verifiedReleaseInfo()
    val isDownloading = updateState is UpdateCheckState.Downloading
    val isChecking = updateState is UpdateCheckState.Checking
    val isReady = updateState is UpdateCheckState.ReadyToInstall

    val (badgeText, badgeColor) = when (updateState) {
        is UpdateCheckState.Available -> "UPDATE AVAILABLE" to TvCrimson
        is UpdateCheckState.ReadyToInstall -> "READY TO INSTALL" to TvLiveGreen
        is UpdateCheckState.Downloading -> "DOWNLOADING ${updateState.progressPercent}%" to TvLiveGreen
        is UpdateCheckState.UpToDate -> "UP TO DATE" to TvLiveGreen
        is UpdateCheckState.Checking -> "CHECKING…" to Color(0xFF38BDF8)
        is UpdateCheckState.Error -> "ATTENTION" to Color(0xFFF59E0B)
        is UpdateCheckState.NotConfigured -> "NOT CONNECTED" to TvTextMuted
        is UpdateCheckState.Idle -> if (isConfigured) "READY" to TvTextSecondary else "NOT CONNECTED" to TvTextMuted
    }

    Surface(
        color = TvSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.dp,
            color = when {
                updateState is UpdateCheckState.Available -> TvCrimson.copy(alpha = 0.6f)
                isReady || isDownloading -> TvLiveGreen.copy(alpha = 0.55f)
                else -> TvCardBorder
            }
        ),
        modifier = modifier
            .widthIn(max = 760.dp)
            .fillMaxWidth()
            .testTag("${testTagPrefix}_card")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(badgeColor.copy(alpha = 0.18f))
                            .border(1.dp, badgeColor.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isChecking) {
                            CircularProgressIndicator(
                                color = badgeColor,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = when {
                                    isReady -> Icons.Filled.InstallMobile
                                    updateState is UpdateCheckState.UpToDate -> Icons.Filled.CheckCircle
                                    else -> Icons.Filled.NewReleases
                                },
                                contentDescription = stringResource(R.string.release_section_title),
                                tint = badgeColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.release_section_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = TvTextPrimary
                        )
                        Text(
                            text = if (connectedGitHubRepo.isNotBlank()) {
                                "GitHub • $connectedGitHubRepo"
                            } else {
                                "Installed v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(badgeColor.copy(alpha = 0.2f))
                        .border(1.dp, badgeColor.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (badgeColor == TvTextMuted) TvTextSecondary else badgeColor
                    )
                }
            }

            if (release != null) {
                // Metadata chips: Version, File Size, Release Date, SHA-256
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReleaseMetaBadge(
                        icon = Icons.Filled.NewReleases,
                        label = stringResource(R.string.release_version_label),
                        value = "v${release.versionName}" +
                            if (release.versionCode > 0) " (#${release.versionCode})" else "",
                        accent = TvLiveGreen
                    )
                    ReleaseMetaBadge(
                        icon = Icons.Filled.Storage,
                        label = stringResource(R.string.release_file_size_label),
                        value = release.formattedFileSize.ifBlank { "Size N/A" },
                        accent = Color(0xFF38BDF8)
                    )
                    ReleaseMetaBadge(
                        icon = Icons.Filled.CalendarToday,
                        label = stringResource(R.string.release_date_label),
                        value = release.publishedAt.ifBlank { "—" },
                        accent = Color(0xFFF59E0B)
                    )
                    if (release.sha256Hex.isNotBlank()) {
                        ReleaseMetaBadge(
                            icon = Icons.Filled.VerifiedUser,
                            label = "Integrity",
                            value = stringResource(R.string.release_sha_verified),
                            accent = TvLiveGreen
                        )
                    }
                }

                if (release.releaseNotes.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(TvSurfaceElevated)
                            .border(1.dp, TvCardBorder, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.update_message_label),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = TvTextPrimary
                            )
                            Text(
                                text = release.releaseNotes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TvTextSecondary,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Real verified HTTPS download link box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(TvSurfaceElevated)
                        .border(1.dp, TvCardBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Link,
                            contentDescription = stringResource(R.string.release_link_label),
                            tint = TvLiveGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.release_link_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = TvTextMuted
                            )
                            Text(
                                text = release.downloadUrl,
                                style = MaterialTheme.typography.bodySmall,
                                color = TvTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else if (!isConfigured || updateState is UpdateCheckState.NotConfigured) {
                Text(
                    text = stringResource(R.string.release_not_connected_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvTextSecondary
                )
            } else if (updateState is UpdateCheckState.Error) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(TvCrimsonDark.copy(alpha = 0.35f))
                        .border(1.dp, TvCrimson.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = updateState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvTextPrimary
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.release_no_asset_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvTextSecondary
                )
            }

            // Live download progress bar
            if (updateState is UpdateCheckState.Downloading) {
                val downloadedText = formatFileSize(updateState.downloadedBytes)
                val totalText = formatFileSize(updateState.totalBytes)
                val bytesLabel = when {
                    downloadedText.isNotBlank() && totalText.isNotBlank() -> "$downloadedText / $totalText"
                    downloadedText.isNotBlank() -> downloadedText
                    else -> "Preparing download…"
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (updateState.totalBytes > 0L) {
                        LinearProgressIndicator(
                            progress = { (updateState.progressPercent / 100f).coerceIn(0f, 1f) },
                            color = TvCrimson,
                            trackColor = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    } else {
                        LinearProgressIndicator(
                            color = TvCrimson,
                            trackColor = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = bytesLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = TvTextSecondary
                        )
                        Text(
                            text = if (updateState.totalBytes > 0L) "${updateState.progressPercent}%" else "Downloading…",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = TvLiveGreen
                        )
                    }
                }
            } else if (updateState is UpdateCheckState.Error && release != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(TvCrimsonDark.copy(alpha = 0.35f))
                        .border(1.dp, TvCrimson.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = updateState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvTextPrimary
                    )
                }
            }

            // Responsive action buttons (touch & D-pad friendly)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    release != null -> {
                        TvActionButton(
                            label = when {
                                isReady -> stringResource(R.string.update_install_now)
                                isDownloading -> "Downloading…"
                                else -> "${stringResource(R.string.update_download_apk_button)} v${release.versionName}"
                            },
                            icon = if (isReady) Icons.Filled.InstallMobile else Icons.Filled.Download,
                            isPrimary = true,
                            onClick = { if (!isDownloading) onDownloadApk() },
                            testTag = "${testTagPrefix}_download_apk_button"
                        )
                        TvActionButton(
                            label = stringResource(R.string.release_copy_link_button),
                            icon = Icons.Filled.ContentCopy,
                            isPrimary = false,
                            onClick = { onCopyDownloadLink(release.downloadUrl) },
                            testTag = "${testTagPrefix}_copy_link_button"
                        )
                        TvActionButton(
                            label = stringResource(R.string.release_open_browser_button),
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            isPrimary = false,
                            onClick = { onOpenDownloadLink(release.downloadUrl) },
                            testTag = "${testTagPrefix}_open_link_button"
                        )
                    }
                    isConfigured -> {
                        TvActionButton(
                            label = if (isChecking) "Checking…" else stringResource(R.string.update_check_button),
                            icon = Icons.Filled.Refresh,
                            isPrimary = true,
                            onClick = { if (!isChecking) onCheckUpdates() },
                            testTag = "${testTagPrefix}_check_updates_button"
                        )
                    }
                    onOpenGitHubSettings != null -> {
                        TvActionButton(
                            label = stringResource(R.string.update_configure_github_button),
                            icon = Icons.Filled.Settings,
                            isPrimary = true,
                            onClick = onOpenGitHubSettings,
                            testTag = "${testTagPrefix}_connect_github_button"
                        )
                    }
                }
                if (release != null) {
                    TvActionButton(
                        label = if (isChecking) "Checking…" else stringResource(R.string.update_check_button),
                        icon = Icons.Filled.Refresh,
                        isPrimary = false,
                        onClick = { if (!isChecking) onCheckUpdates() },
                        testTag = "${testTagPrefix}_refresh_release_button"
                    )
                }
            }

            if (release != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = TvLiveGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Direct HTTPS download from verified release • Android phones, Android TV & Fire TV Stick",
                        style = MaterialTheme.typography.labelSmall,
                        color = TvTextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun ReleaseMetaBadge(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(TvSurfaceElevated)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(16.dp)
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TvTextMuted
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = TvTextPrimary
            )
        }
    }
}
