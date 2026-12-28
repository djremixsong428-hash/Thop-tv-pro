package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.TvFocusableCard
import com.example.ui.theme.TvBadgeRed
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvFocusRing
import com.example.ui.theme.TvGlassBorder
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvSurfaceElevated
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

@Immutable
data class SerialStreamItem(
    val id: String,
    val name: String,
    val subtitle: String,
    val tag: String,
    val streamUrl: String,
    val bgStart: Color,
    val bgEnd: Color,
    val accent: Color
) {
    val brush: Brush = Brush.linearGradient(listOf(bgStart, bgEnd))
}

object SerialStreamHelper {
    /**
     * Strictly validates an in-app direct stream URL (http/https with valid host).
     * Never opens an external browser — only played inside ExoPlayer.
     */
    fun normalizeStreamUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val candidate = if (trimmed.contains("://")) trimmed else "https://$trimmed"
        val parsed = runCatching { Uri.parse(candidate) }.getOrNull() ?: return null
        val scheme = parsed.scheme?.lowercase().orEmpty()
        if (scheme != "https" && scheme != "http") return null
        val host = parsed.host?.trim().orEmpty()
        if (host.isEmpty() || !host.contains('.')) return null
        return candidate
    }

    fun isLikelyVodStream(url: String): Boolean {
        val path = runCatching { Uri.parse(url).path?.lowercase().orEmpty() }.getOrDefault("")
        return path.endsWith(".mp4") || path.endsWith(".mkv") || path.endsWith(".webm")
    }

    fun containerExtensionFor(url: String): String {
        val path = runCatching { Uri.parse(url).path?.lowercase().orEmpty() }.getOrDefault("")
        return when {
            path.endsWith(".mp4") -> "mp4"
            path.endsWith(".mkv") -> "mkv"
            path.endsWith(".webm") -> "webm"
            path.endsWith(".ts") -> "ts"
            else -> "m3u8"
        }
    }
}

private val PlayBadgeShape = RoundedCornerShape(50)
private val PlayBadgeBg = Color(0x9908080D)

@Composable
fun CustomSerialStreamCard(
    stream: SerialStreamItem,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 212.dp,
    onEditClick: (() -> Unit)? = null,
    testTag: String = "serial_stream_card_${stream.id}",
    onClick: () -> Unit
) {
    TvFocusableCard(
        onClick = onClick,
        cornerRadius = 14.dp,
        focusScale = 1.04f,
        backgroundColor = stream.bgEnd,
        modifier = modifier
            .width(cardWidth)
            .aspectRatio(16f / 9f)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(stream.brush)
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.align(Alignment.TopStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Tv,
                    contentDescription = null,
                    tint = stream.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stream.tag,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }

            if (onEditClick != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                        .clickable(onClick = onEditClick)
                        .testTag("serial_stream_edit_button"),
                    contentAlignment = Alignment.TopEnd
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(PlayBadgeBg)
                            .border(0.75.dp, TvGlassBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit stream URL",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stream.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stream.subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.76f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .clip(PlayBadgeShape)
                    .background(TvBadgeRed)
                    .border(0.75.dp, Color.White.copy(alpha = 0.4f), PlayBadgeShape)
                    .padding(horizontal = 9.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = stream.name,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = stringResource(R.string.badge_open_web),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun AddSerialStreamCard(
    modifier: Modifier = Modifier,
    cardWidth: Dp = 200.dp,
    onClick: () -> Unit
) {
    TvFocusableCard(
        onClick = onClick,
        cornerRadius = 14.dp,
        focusScale = 1.04f,
        backgroundColor = TvSurfaceElevated,
        modifier = modifier
            .width(cardWidth)
            .aspectRatio(16f / 9f)
            .testTag("serial_stream_add_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.action_add_website),
                tint = TvBadgeRed,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.action_add_website),
                style = MaterialTheme.typography.labelLarge,
                color = TvTextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                text = "In-App Player",
                style = MaterialTheme.typography.labelSmall,
                color = TvTextSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
fun CustomSerialStreamDialog(
    initialName: String,
    initialUrl: String,
    onSaveAndPlay: (name: String, normalizedUrl: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val urlErrorMsg = stringResource(R.string.custom_website_url_error)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TvSurface,
        titleContentColor = TvTextPrimary,
        textContentColor = TvTextSecondary,
        title = {
            Text(
                text = stringResource(R.string.custom_website_dialog_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.custom_website_name_label)) },
                    placeholder = { Text(stringResource(R.string.custom_website_name_hint), color = TvTextMuted) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TvFocusRing,
                        unfocusedBorderColor = TvCardBorder,
                        focusedTextColor = TvTextPrimary,
                        unfocusedTextColor = TvTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_stream_name_input")
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        errorText = null
                    },
                    singleLine = true,
                    isError = errorText != null,
                    label = { Text(stringResource(R.string.custom_website_url_label)) },
                    placeholder = { Text(stringResource(R.string.custom_website_url_hint), color = TvTextMuted) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TvFocusRing,
                        unfocusedBorderColor = TvCardBorder,
                        focusedTextColor = TvTextPrimary,
                        unfocusedTextColor = TvTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_stream_url_input")
                )
                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = TvBadgeRed
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val normalized = SerialStreamHelper.normalizeStreamUrl(url)
                    if (normalized == null) {
                        errorText = urlErrorMsg
                    } else {
                        val finalName = name.trim().ifBlank { "My Serial Stream" }
                        onSaveAndPlay(finalName, normalized)
                    }
                },
                modifier = Modifier.testTag("custom_stream_play_button")
            ) {
                Text(stringResource(R.string.action_play), color = TvBadgeRed, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("custom_stream_cancel_button")
            ) {
                Text(stringResource(R.string.action_cancel), color = TvTextSecondary)
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}
