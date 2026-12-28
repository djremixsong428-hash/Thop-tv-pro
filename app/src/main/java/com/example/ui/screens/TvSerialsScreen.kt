package com.example.ui.screens

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusRequester
import com.example.data.model.ZdkEpisode
import com.example.data.model.ZdkSerial
import com.example.data.model.ZdkSerialsUiState

/**
 * Dedicated top-level TV Serials destination accessible directly from the Home screen
 * and top navigation bar alongside Live TV and Movies.
 * Connects directly to [ZdkSerialsScreen] while preserving all D-pad focus routing.
 */
@Composable
fun TvSerialsScreen(
    uiState: ZdkSerialsUiState,
    onRetry: (forceRefresh: Boolean) -> Unit,
    onSaveApiUrl: (String) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onSelectLanguage: (String?) -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onEpisodeSearchQueryChange: (String) -> Unit,
    onOpenSerial: (ZdkSerial) -> Unit,
    onCloseSerial: () -> Unit,
    onPlayEpisode: (ZdkSerial, ZdkEpisode) -> Unit,
    onImportJson: (String) -> Unit = {},
    onImportJsonUri: (Uri) -> Unit = {},
    onExportJsonUri: (Uri, List<ZdkSerial>) -> Unit = { _, _ -> },
    onDeleteImportedSerial: (String) -> Unit = {},
    onClearImportedSerials: () -> Unit = {},
    onClearImportFeedback: () -> Unit = {},
    onOpenSerials: (() -> Unit)? = null,
    firstContentFocusRequester: FocusRequester? = null,
    topNavFocusRequester: FocusRequester? = null
) {
    ZdkSerialsScreen(
        uiState = uiState,
        onRetry = onRetry,
        onSaveApiUrl = onSaveApiUrl,
        onSelectCategory = onSelectCategory,
        onSelectLanguage = onSelectLanguage,
        onSearchQueryChange = onSearchQueryChange,
        onEpisodeSearchQueryChange = onEpisodeSearchQueryChange,
        onOpenSerial = onOpenSerial,
        onCloseSerial = onCloseSerial,
        onPlayEpisode = onPlayEpisode,
        onImportJson = onImportJson,
        onImportJsonUri = onImportJsonUri,
        onExportJsonUri = onExportJsonUri,
        onDeleteImportedSerial = onDeleteImportedSerial,
        onClearImportedSerials = onClearImportedSerials,
        onClearImportFeedback = onClearImportFeedback,
        onOpenSerials = onOpenSerials,
        firstContentFocusRequester = firstContentFocusRequester,
        topNavFocusRequester = topNavFocusRequester
    )
}
