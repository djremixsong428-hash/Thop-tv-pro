package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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

@Composable
fun UpdateAvailableDialog(
    updateState: UpdateCheckState,
    installPermissionHint: Boolean,
    onUpdateNow: (AppUpdateInfo) -> Unit,
    onInstallReady: (UpdateCheckState.ReadyToInstall) -> Unit,
    onCopyDownloadLink: (String) -> Unit = {},
    onOpenDownloadLink: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val info = when (updateState) {
        is UpdateCheckState.Available -> updateState.info
        is UpdateCheckState.Downloading -> updateState.info
        is UpdateCheckState.ReadyToInstall -> updateState.info
        is UpdateCheckState.Error -> updateState.info
        else -> null
    } ?: return

    val isDownloading = updateState is UpdateCheckState.Downloading
    val isReady = updateState is UpdateCheckState.ReadyToInstall
    val primaryFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isReady, isDownloading) {
        if (!isDownloading) {
            runCatching { primaryFocusRequester.requestFocus() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = TvSurfaceElevated,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, TvCardBorder),
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .testTag("update_available_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(TvCrimsonDark.copy(alpha = 0.35f))
                            .border(1.dp, TvCrimson.copy(alpha = 0.65f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isReady) Icons.Filled.InstallMobile else Icons.Filled.SystemUpdate,
                            contentDescription = null,
                            tint = TvCrimson,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.update_available_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = TvTextPrimary
                        )
                        val metaText = buildList {
                            add("v${BuildConfig.VERSION_NAME} → v${info.versionName}")
                            if (info.formattedFileSize.isNotBlank()) add(info.formattedFileSize)
                            if (info.publishedAt.isNotBlank()) add(info.publishedAt)
                        }.joinToString(" • ")
                        Text(
                            text = metaText,
                            style = MaterialTheme.typography.labelLarge,
                            color = TvLiveGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (info.releaseNotes.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(TvSurface)
                            .border(1.dp, TvCardBorder, RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "What's New",
                                style = MaterialTheme.typography.labelLarge,
                                color = TvTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = info.releaseNotes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TvTextSecondary
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = TvLiveGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.update_data_safe_note),
                        style = MaterialTheme.typography.labelMedium,
                        color = TvTextMuted
                    )
                }

                if (updateState is UpdateCheckState.Downloading) {
                    val downloadedText = formatFileSize(updateState.downloadedBytes)
                    val totalText = formatFileSize(updateState.totalBytes)
                    val progressText = when {
                        downloadedText.isNotBlank() && totalText.isNotBlank() ->
                            "Downloading… $downloadedText / $totalText (${updateState.progressPercent}%)"
                        downloadedText.isNotBlank() ->
                            "Downloading… $downloadedText"
                        else -> "Downloading update… ${updateState.progressPercent}%"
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
                        Text(
                            text = progressText,
                            style = MaterialTheme.typography.labelLarge,
                            color = TvTextSecondary
                        )
                    }
                }

                if (updateState is UpdateCheckState.Error) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(TvCrimsonDark.copy(alpha = 0.4f))
                            .border(1.dp, TvCrimson.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = updateState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvTextPrimary
                        )
                    }
                }

                if (installPermissionHint) {
                    Text(
                        text = stringResource(R.string.update_permission_needed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvLiveGreen
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                if (!isDownloading && info.downloadUrl.startsWith("https://", ignoreCase = true)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TvActionButton(
                            label = stringResource(R.string.release_copy_link_button),
                            icon = Icons.Filled.ContentCopy,
                            isPrimary = false,
                            onClick = { onCopyDownloadLink(info.downloadUrl) },
                            testTag = "update_copy_link_button"
                        )
                        TvActionButton(
                            label = stringResource(R.string.release_open_browser_button),
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            isPrimary = false,
                            onClick = { onOpenDownloadLink(info.downloadUrl) },
                            testTag = "update_open_link_button"
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
                ) {
                    if (!info.isMandatory && !isDownloading) {
                        TvActionButton(
                            label = stringResource(R.string.update_later),
                            icon = null,
                            isPrimary = false,
                            onClick = onDismiss,
                            testTag = "update_later_button"
                        )
                    }
                    when {
                        isReady -> TvActionButton(
                            label = stringResource(R.string.update_install_now),
                            icon = Icons.Filled.InstallMobile,
                            isPrimary = true,
                            onClick = { onInstallReady(updateState) },
                            modifier = Modifier.focusRequester(primaryFocusRequester),
                            testTag = "update_install_button"
                        )
                        isDownloading -> TvActionButton(
                            label = "Downloading…",
                            icon = Icons.Filled.Download,
                            isPrimary = true,
                            onClick = {},
                            testTag = "update_downloading_button"
                        )
                        else -> TvActionButton(
                            label = stringResource(R.string.update_now),
                            icon = Icons.Filled.Download,
                            isPrimary = true,
                            onClick = { onUpdateNow(info) },
                            modifier = Modifier.focusRequester(primaryFocusRequester),
                            testTag = "update_now_button"
                        )
                    }
                }
            }
        }
    }
}
