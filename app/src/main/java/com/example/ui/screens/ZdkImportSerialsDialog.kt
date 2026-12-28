package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.TvActionButton
import com.example.ui.theme.TvBadgeRed
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvFocusRing
import com.example.ui.theme.TvGlassBorder
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvSurfaceElevated
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

/**
 * TV-friendly frosted-glass dialog for importing authorized JSON serial catalogs into Room
 * and exporting saved serial metadata as JSON using zero-permission SAF document pickers.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZdkImportSerialsDialog(
    savedCount: Int,
    canExport: Boolean,
    isBusy: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    onPickJsonFile: () -> Unit,
    onExportJsonFile: () -> Unit,
    onImportPastedJson: (String) -> Unit,
    onClearSavedLibrary: () -> Unit,
    onDismiss: () -> Unit
) {
    var pastedJson by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TvSurface,
        titleContentColor = TvTextPrimary,
        textContentColor = TvTextSecondary,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = stringResource(R.string.zdk_import_dialog_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.zdk_import_dialog_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = TvTextSecondary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TvActionButton(
                        label = stringResource(R.string.zdk_import_pick_file),
                        icon = Icons.Filled.UploadFile,
                        isPrimary = true,
                        onClick = { if (!isBusy) onPickJsonFile() },
                        testTag = "zdk_import_pick_file_button"
                    )
                    if (canExport) {
                        TvActionButton(
                            label = stringResource(R.string.zdk_export_json),
                            icon = Icons.Filled.Download,
                            isPrimary = false,
                            onClick = { if (!isBusy) onExportJsonFile() },
                            testTag = "zdk_export_json_button"
                        )
                    }
                    if (savedCount > 0) {
                        TvActionButton(
                            label = stringResource(R.string.zdk_import_clear_button),
                            icon = Icons.Filled.Delete,
                            isPrimary = false,
                            onClick = { if (!isBusy) onClearSavedLibrary() },
                            testTag = "zdk_import_clear_button"
                        )
                    }
                }

                if (isBusy) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = TvBadgeRed,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Processing JSON…",
                            style = MaterialTheme.typography.labelMedium,
                            color = TvTextSecondary
                        )
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = TvTextPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(TvSurfaceElevated)
                            .border(1.dp, TvGlassBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = TvBadgeRed,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(TvSurfaceElevated)
                            .border(1.dp, TvBadgeRed.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                OutlinedTextField(
                    value = pastedJson,
                    onValueChange = { pastedJson = it },
                    label = { Text(stringResource(R.string.zdk_import_paste_label)) },
                    placeholder = {
                        Text(
                            stringResource(R.string.zdk_import_paste_placeholder),
                            color = TvTextMuted
                        )
                    },
                    minLines = 3,
                    maxLines = 6,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TvFocusRing,
                        unfocusedBorderColor = TvCardBorder,
                        focusedTextColor = TvTextPrimary,
                        unfocusedTextColor = TvTextPrimary,
                        focusedContainerColor = TvSurfaceElevated,
                        unfocusedContainerColor = TvSurfaceElevated
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("zdk_import_paste_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isBusy && pastedJson.isNotBlank(),
                onClick = { onImportPastedJson(pastedJson) },
                modifier = Modifier.testTag("zdk_import_paste_save_button")
            ) {
                Text(
                    text = stringResource(R.string.zdk_import_paste_button),
                    color = if (!isBusy && pastedJson.isNotBlank()) TvBadgeRed else TvTextMuted,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("zdk_import_close_button")
            ) {
                Text(stringResource(R.string.action_close), color = TvTextSecondary)
            }
        }
    )
}
