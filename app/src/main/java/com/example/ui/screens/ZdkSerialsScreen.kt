package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DevicePerformanceProfile
import com.example.data.model.ZdkCatalogLoadState
import com.example.data.model.ZdkEpisode
import com.example.data.model.ZdkSerial
import com.example.data.model.ZdkSerialsUiState
import com.example.data.remote.ZdkSerialsRepository
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.PosterArtwork
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvAtmosphericBackdrop
import com.example.ui.components.TvCategoryChip
import com.example.ui.components.TvFocusableCard
import com.example.ui.theme.TvBadgeRed
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvCrimsonDark
import com.example.ui.theme.TvFocusRing
import com.example.ui.theme.TvGlassBarBg
import com.example.ui.theme.TvGlassBorder
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvSurfaceElevated
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import kotlinx.coroutines.delay

private val ZdkPillShape = RoundedCornerShape(50)

/**
 * Dedicated ZDK Serials section matching the Thop TV frosted-glass Android TV theme.
 * Displays ONLY officially accessible authorized HTTPS JSON API data — never scrapes HTML,
 * never bypasses blocks, and never renders fake serials, categories, or episode links.
 */
@Composable
fun ZdkSerialsScreen(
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
    var showApiConfigDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    val selectedSerial = uiState.selectedSerial

    val mergedSerials = remember(uiState.loadState, uiState.importedSerials) {
        val map = LinkedHashMap<String, ZdkSerial>()
        uiState.importedSerials.forEach { map[it.id] = it }
        (uiState.loadState as? ZdkCatalogLoadState.Loaded)?.serials?.forEach { remote ->
            if (!map.containsKey(remote.id)) map[remote.id] = remote
        }
        map.values.toList()
    }

    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportJsonUri(uri)
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            onExportJsonUri(uri, mergedSerials)
        }
    }

    BackHandler(enabled = selectedSerial != null) {
        onCloseSerial()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
    ) {
        TvAtmosphericBackdrop(
            height = 300.dp,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        if (selectedSerial != null) {
            ZdkSerialDetailContent(
                serial = selectedSerial,
                episodeSearchQuery = uiState.episodeSearchQuery,
                onEpisodeSearchChange = onEpisodeSearchQueryChange,
                onBack = onCloseSerial,
                onPlayEpisode = { ep -> onPlayEpisode(selectedSerial, ep) },
                onRemoveImported = if (selectedSerial.isImported) {
                    { onDeleteImportedSerial(selectedSerial.id) }
                } else null
            )
        } else {
            ZdkSerialsCatalogContent(
                uiState = uiState,
                mergedSerials = mergedSerials,
                onRetry = onRetry,
                onOpenApiConfig = { showApiConfigDialog = true },
                onOpenImportDialog = {
                    onClearImportFeedback()
                    showImportDialog = true
                },
                onExportQuick = { exportJsonLauncher.launch("thoptv_serials_export.json") },
                onOpenSerials = onOpenSerials,
                onSelectCategory = onSelectCategory,
                onSelectLanguage = onSelectLanguage,
                onSearchQueryChange = onSearchQueryChange,
                onOpenSerial = onOpenSerial,
                firstContentFocusRequester = firstContentFocusRequester,
                topNavFocusRequester = topNavFocusRequester
            )
        }
    }

    if (showApiConfigDialog) {
        ZdkApiConfigDialog(
            initialUrl = uiState.apiUrl,
            onSave = { url ->
                showApiConfigDialog = false
                onSaveApiUrl(url)
            },
            onResetDefault = {
                showApiConfigDialog = false
                onSaveApiUrl(ZdkSerialsUiState.DEFAULT_ZDK_SITE_URL)
            },
            onDismiss = { showApiConfigDialog = false }
        )
    }

    if (showImportDialog) {
        ZdkImportSerialsDialog(
            savedCount = uiState.importedSerials.size,
            canExport = mergedSerials.isNotEmpty(),
            isBusy = uiState.isImporting,
            statusMessage = uiState.importStatusMessage,
            errorMessage = uiState.importErrorMessage,
            onPickJsonFile = {
                openJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onExportJsonFile = {
                exportJsonLauncher.launch("thoptv_serials_export.json")
            },
            onImportPastedJson = onImportJson,
            onClearSavedLibrary = onClearImportedSerials,
            onDismiss = {
                showImportDialog = false
                onClearImportFeedback()
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ZdkSerialsCatalogContent(
    uiState: ZdkSerialsUiState,
    mergedSerials: List<ZdkSerial>,
    onRetry: (forceRefresh: Boolean) -> Unit,
    onOpenApiConfig: () -> Unit,
    onOpenImportDialog: () -> Unit,
    onExportQuick: () -> Unit,
    onOpenSerials: (() -> Unit)?,
    onSelectCategory: (String?) -> Unit,
    onSelectLanguage: (String?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenSerial: (ZdkSerial) -> Unit,
    firstContentFocusRequester: FocusRequester?,
    topNavFocusRequester: FocusRequester?
) {
    var debouncedQuery by remember { mutableStateOf(uiState.searchQuery) }
    LaunchedEffect(uiState.searchQuery) {
        if (uiState.searchQuery.isBlank()) {
            debouncedQuery = ""
        } else {
            delay(180L)
            debouncedQuery = uiState.searchQuery.trim()
        }
    }

    val errorRetryFocusRequester = remember { FocusRequester() }
    val showMergedGrid = mergedSerials.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .windowInsetsPadding(
                WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Horizontal)
            )
            .padding(top = 66.dp, start = 24.dp, end = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.nav_tv_serials),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TvTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${stringResource(R.string.nav_zdk_serials)} • ${uiState.apiUrl}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TvTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (uiState.isRefreshing || uiState.isImporting) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = TvBadgeRed,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                TvActionButton(
                    label = stringResource(R.string.zdk_import_serials_button),
                    icon = Icons.Filled.UploadFile,
                    isPrimary = false,
                    onClick = onOpenImportDialog,
                    modifier = Modifier
                        .then(if (firstContentFocusRequester != null) Modifier.focusRequester(firstContentFocusRequester) else Modifier)
                        .focusProperties {
                            if (topNavFocusRequester != null) up = topNavFocusRequester
                            if (!showMergedGrid && uiState.loadState is ZdkCatalogLoadState.Error) {
                                down = errorRetryFocusRequester
                            }
                        },
                    testTag = "zdk_import_serials_button"
                )
                TvActionButton(
                    label = stringResource(R.string.action_retry),
                    icon = Icons.Filled.Refresh,
                    isPrimary = false,
                    onClick = { onRetry(true) },
                    modifier = Modifier.focusProperties {
                        if (topNavFocusRequester != null) up = topNavFocusRequester
                        if (!showMergedGrid && uiState.loadState is ZdkCatalogLoadState.Error) {
                            down = errorRetryFocusRequester
                        }
                    },
                    testTag = "zdk_refresh_button"
                )
                TvActionButton(
                    label = stringResource(R.string.zdk_api_url_button),
                    icon = Icons.Filled.Settings,
                    isPrimary = false,
                    onClick = onOpenApiConfig,
                    modifier = Modifier.focusProperties {
                        if (topNavFocusRequester != null) up = topNavFocusRequester
                        if (!showMergedGrid && uiState.loadState is ZdkCatalogLoadState.Error) {
                            down = errorRetryFocusRequester
                        }
                    },
                    testTag = "zdk_api_config_button"
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when {
            showMergedGrid -> {
                val loadedState = uiState.loadState as? ZdkCatalogLoadState.Loaded
                val errorState = uiState.loadState as? ZdkCatalogLoadState.Error

                if (errorState != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(TvGlassBarBg)
                            .border(1.dp, TvGlassBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Block,
                            contentDescription = errorState.title,
                            tint = TvBadgeRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${stringResource(R.string.zdk_remote_notice_prefix)} ${errorState.title}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TvTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TvActionButton(
                            label = stringResource(R.string.zdk_export_json),
                            icon = Icons.Filled.Download,
                            isPrimary = false,
                            onClick = onExportQuick,
                            testTag = "zdk_quick_export_button"
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                val availableCategories = remember(loadedState?.categories, mergedSerials) {
                    val set = LinkedHashSet<String>()
                    loadedState?.categories?.forEach { if (it.isNotBlank()) set.add(it.trim()) }
                    mergedSerials.forEach { s ->
                        if (s.category.isNotBlank()) set.add(s.category.trim())
                        if (s.channel.isNotBlank()) set.add(s.channel.trim())
                    }
                    set.toList()
                }

                val availableLanguages = remember(mergedSerials) {
                    mergedSerials.map { it.language.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                }

                val filtered = remember(
                    mergedSerials,
                    uiState.selectedCategory,
                    uiState.selectedLanguage,
                    debouncedQuery
                ) {
                    mergedSerials.filter { serial ->
                        val cat = uiState.selectedCategory
                        val lang = uiState.selectedLanguage
                        val matchesCategory = cat.isNullOrBlank() ||
                            serial.category.equals(cat, ignoreCase = true) ||
                            serial.channel.equals(cat, ignoreCase = true) ||
                            serial.language.equals(cat, ignoreCase = true)
                        val matchesLanguage = lang.isNullOrBlank() ||
                            serial.language.equals(lang, ignoreCase = true)
                        val matchesQuery = debouncedQuery.isEmpty() ||
                            serial.title.contains(debouncedQuery, ignoreCase = true) ||
                            serial.category.contains(debouncedQuery, ignoreCase = true) ||
                            serial.channel.contains(debouncedQuery, ignoreCase = true) ||
                            serial.language.contains(debouncedQuery, ignoreCase = true)
                        matchesCategory && matchesLanguage && matchesQuery
                    }
                }

                if (availableCategories.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("zdk_category_row")
                    ) {
                        item(key = "zdk_cat_all") {
                            TvCategoryChip(
                                label = stringResource(R.string.action_all),
                                selected = uiState.selectedCategory.isNullOrBlank(),
                                onClick = { onSelectCategory(null) },
                                testTag = "zdk_category_chip_all"
                            )
                        }
                        items(
                            items = availableCategories,
                            key = { "zdk_cat_$it" }
                        ) { category ->
                            TvCategoryChip(
                                label = category,
                                selected = uiState.selectedCategory.equals(category, ignoreCase = true),
                                onClick = { onSelectCategory(category) },
                                testTag = "zdk_category_chip_${category.lowercase().replace(' ', '_')}"
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (availableLanguages.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("zdk_language_row")
                    ) {
                        item(key = "zdk_lang_all") {
                            TvCategoryChip(
                                label = stringResource(R.string.zdk_language_all),
                                selected = uiState.selectedLanguage.isNullOrBlank(),
                                onClick = { onSelectLanguage(null) },
                                testTag = "zdk_language_chip_all"
                            )
                        }
                        items(
                            items = availableLanguages,
                            key = { "zdk_lang_$it" }
                        ) { language ->
                            TvCategoryChip(
                                label = language,
                                selected = uiState.selectedLanguage.equals(language, ignoreCase = true),
                                onClick = { onSelectLanguage(language) },
                                testTag = "zdk_language_chip_${language.lowercase().replace(' ', '_')}"
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.zdk_search_placeholder), color = TvTextMuted) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TvTextSecondary) },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.testTag("zdk_search_clear")
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.zdk_clear_search),
                                        tint = TvTextSecondary
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TvFocusRing,
                            unfocusedBorderColor = TvCardBorder,
                            focusedTextColor = TvTextPrimary,
                            unfocusedTextColor = TvTextPrimary,
                            focusedContainerColor = TvSurfaceElevated,
                            unfocusedContainerColor = TvSurfaceElevated
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("zdk_search_input")
                    )
                    val badgeLabel = when {
                        loadedState?.isStaleCache == true -> stringResource(R.string.zdk_badge_offline_cache, filtered.size)
                        loadedState?.fromCache == true -> stringResource(R.string.zdk_badge_cached, filtered.size)
                        uiState.importedSerials.isNotEmpty() && loadedState == null ->
                            stringResource(R.string.zdk_badge_room_saved, filtered.size)
                        else -> stringResource(R.string.zdk_badge_serials, filtered.size)
                    }
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (loadedState?.isStaleCache == true) TvBadgeRed else TvTextSecondary,
                        modifier = Modifier
                            .clip(ZdkPillShape)
                            .background(TvSurfaceElevated)
                            .border(0.75.dp, TvCardBorder, ZdkPillShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.zdk_no_matching_serials),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TvTextSecondary
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 196.dp),
                        contentPadding = PaddingValues(bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            count = filtered.size,
                            key = { idx -> "${filtered[idx].id}_$idx" },
                            contentType = { "zdk_serial_card" }
                        ) { idx ->
                            val serial = filtered[idx]
                            val subtitle = listOf(serial.category, serial.channel, serial.language)
                                .filter { it.isNotBlank() }
                                .distinct()
                                .joinToString(" • ")
                                .ifBlank { null }
                            val badge = when {
                                serial.episodes.isNotEmpty() -> "${serial.episodes.size} EP"
                                serial.isImported -> stringResource(R.string.zdk_badge_imported)
                                else -> null
                            }
                            MediaPosterCard(
                                title = serial.title,
                                subtitle = subtitle,
                                imageUrl = serial.posterUrl,
                                badgeText = badge,
                                aspectRatio = 16f / 9f,
                                cardWidth = null,
                                fallbackIcon = Icons.Filled.Tv,
                                showSubtitleBelow = subtitle != null,
                                testTag = "zdk_serial_card_${serial.id}",
                                onClick = { onOpenSerial(serial) }
                            )
                        }
                    }
                }
            }

            uiState.loadState is ZdkCatalogLoadState.Idle || uiState.loadState is ZdkCatalogLoadState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(color = TvBadgeRed, strokeWidth = 3.dp)
                        Text(
                            text = stringResource(R.string.zdk_checking_api, uiState.apiUrl),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvTextSecondary
                        )
                    }
                }
            }

            uiState.loadState is ZdkCatalogLoadState.Error -> {
                val state = uiState.loadState
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(TvGlassBarBg)
                            .border(
                                1.dp,
                                if (state.isAccessBlocked) TvBadgeRed.copy(alpha = 0.65f) else TvGlassBorder,
                                RoundedCornerShape(16.dp)
                            )
                            .padding(horizontal = 24.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(TvCrimsonDark.copy(alpha = 0.55f))
                                .border(1.dp, TvBadgeRed.copy(alpha = 0.7f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (state.isAccessBlocked) Icons.Filled.Block else Icons.Filled.Tv,
                                contentDescription = state.title,
                                tint = TvBadgeRed,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TvTextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvTextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 640.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (onOpenSerials != null) {
                                TvActionButton(
                                    label = stringResource(R.string.zdk_open_serials_button),
                                    icon = Icons.Filled.Tv,
                                    isPrimary = true,
                                    onClick = onOpenSerials,
                                    modifier = Modifier
                                        .focusRequester(errorRetryFocusRequester)
                                        .focusProperties {
                                            if (topNavFocusRequester != null) up = topNavFocusRequester
                                        },
                                    testTag = "zdk_error_open_serials_button"
                                )
                            }
                            TvActionButton(
                                label = stringResource(R.string.action_retry),
                                icon = Icons.Filled.Refresh,
                                isPrimary = onOpenSerials == null,
                                onClick = { onRetry(true) },
                                modifier = Modifier
                                    .then(
                                        if (onOpenSerials == null) {
                                            Modifier.focusRequester(errorRetryFocusRequester)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .focusProperties {
                                        if (topNavFocusRequester != null) up = topNavFocusRequester
                                    },
                                testTag = "zdk_error_retry_button"
                            )
                            TvActionButton(
                                label = stringResource(R.string.zdk_import_serials_button),
                                icon = Icons.Filled.UploadFile,
                                isPrimary = false,
                                onClick = onOpenImportDialog,
                                modifier = Modifier.focusProperties {
                                    if (topNavFocusRequester != null) up = topNavFocusRequester
                                },
                                testTag = "zdk_error_import_button"
                            )
                            TvActionButton(
                                label = stringResource(R.string.zdk_configure_api_button),
                                icon = Icons.Filled.Settings,
                                isPrimary = false,
                                onClick = onOpenApiConfig,
                                modifier = Modifier.focusProperties {
                                    if (topNavFocusRequester != null) up = topNavFocusRequester
                                },
                                testTag = "zdk_error_config_button"
                            )
                        }
                    }
                }
            }

            else -> Unit
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ZdkSerialDetailContent(
    serial: ZdkSerial,
    episodeSearchQuery: String,
    onEpisodeSearchChange: (String) -> Unit,
    onBack: () -> Unit,
    onPlayEpisode: (ZdkEpisode) -> Unit,
    onRemoveImported: (() -> Unit)? = null
) {
    val backRequester = remember { FocusRequester() }
    LaunchedEffect(serial.id) {
        delay(50L)
        runCatching { backRequester.requestFocus() }
    }

    val availableSeasons = remember(serial.episodes) {
        serial.episodes.map { it.seasonNumber.coerceAtLeast(1) }.distinct().sorted()
    }
    var selectedSeason by remember(serial.id) { mutableStateOf<Int?>(null) }

    val firstPlayableEpisode = remember(serial.episodes, selectedSeason) {
        val pool = if (selectedSeason == null) serial.episodes else serial.episodes.filter { it.seasonNumber.coerceAtLeast(1) == selectedSeason }
        pool.firstOrNull { !it.streamUrl.isNullOrBlank() }
    }

    val filteredEpisodes = remember(serial.episodes, selectedSeason, episodeSearchQuery) {
        val q = episodeSearchQuery.trim()
        serial.episodes.filter { ep ->
            val matchesSeason = selectedSeason == null || ep.seasonNumber.coerceAtLeast(1) == selectedSeason
            val matchesQuery = q.isEmpty() ||
                ep.title.contains(q, ignoreCase = true) ||
                ep.number.toString() == q ||
                ep.airDate.contains(q, ignoreCase = true)
            matchesSeason && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 66.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "zdk_detail_header") {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .focusRequester(backRequester)
                        .testTag("zdk_detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = TvTextPrimary
                    )
                }

                if (!serial.posterUrl.isNullOrBlank()) {
                    PosterArtwork(
                        imageUrl = serial.posterUrl,
                        title = serial.title,
                        fallbackIcon = Icons.Filled.Tv,
                        decodeWidthPx = DevicePerformanceProfile.landscapePosterWidthPx,
                        decodeHeightPx = DevicePerformanceProfile.landscapePosterHeightPx,
                        modifier = Modifier
                            .width(160.dp)
                            .height(90.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, TvCardBorder, RoundedCornerShape(10.dp))
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = serial.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = TvTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (serial.category.isNotBlank()) ZdkMetaPill(serial.category)
                        if (serial.channel.isNotBlank()) ZdkMetaPill(serial.channel)
                        if (serial.language.isNotBlank()) ZdkMetaPill(serial.language)
                        ZdkMetaPill(stringResource(R.string.zdk_badge_episodes_count, serial.episodes.size))
                    }
                    if (serial.description.isNotBlank()) {
                        Text(
                            text = serial.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvTextSecondary,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (firstPlayableEpisode != null) {
                            TvActionButton(
                                label = stringResource(R.string.zdk_action_play_episode, firstPlayableEpisode.number),
                                icon = Icons.Filled.PlayArrow,
                                isPrimary = true,
                                onClick = { onPlayEpisode(firstPlayableEpisode) },
                                testTag = "zdk_detail_play_first_button"
                            )
                        }
                        if (onRemoveImported != null) {
                            TvActionButton(
                                label = stringResource(R.string.zdk_remove_serial),
                                icon = Icons.Filled.Delete,
                                isPrimary = false,
                                onClick = onRemoveImported,
                                testTag = "zdk_detail_remove_button"
                            )
                        }
                    }
                }
            }
        }

        if (availableSeasons.size > 1) {
            item(key = "zdk_season_selector") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("zdk_season_row")
                ) {
                    item(key = "zdk_season_all") {
                        TvCategoryChip(
                            label = stringResource(R.string.zdk_season_all),
                            selected = selectedSeason == null,
                            onClick = { selectedSeason = null },
                            testTag = "zdk_season_chip_all"
                        )
                    }
                    items(
                        items = availableSeasons,
                        key = { "zdk_season_$it" }
                    ) { seasonNum ->
                        TvCategoryChip(
                            label = stringResource(R.string.zdk_season_label, seasonNum),
                            selected = selectedSeason == seasonNum,
                            onClick = { selectedSeason = seasonNum },
                            testTag = "zdk_season_chip_$seasonNum"
                        )
                    }
                }
            }
        }

        if (serial.episodes.isNotEmpty()) {
            item(key = "zdk_episode_search") {
                OutlinedTextField(
                    value = episodeSearchQuery,
                    onValueChange = onEpisodeSearchChange,
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.zdk_episode_search_placeholder), color = TvTextMuted) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TvTextSecondary) },
                    trailingIcon = {
                        if (episodeSearchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onEpisodeSearchChange("") },
                                modifier = Modifier.testTag("zdk_episode_search_clear")
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.zdk_clear_search),
                                    tint = TvTextSecondary
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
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
                        .testTag("zdk_episode_search_input")
                )
            }
        }

        if (filteredEpisodes.isEmpty()) {
            item(key = "zdk_no_episodes") {
                Text(
                    text = stringResource(R.string.zdk_no_episodes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvTextSecondary,
                    modifier = Modifier.padding(vertical = 18.dp)
                )
            }
        } else {
            items(
                count = filteredEpisodes.size,
                key = { idx -> "${filteredEpisodes[idx].id}_$idx" },
                contentType = { "zdk_episode_row" }
            ) { idx ->
                val ep = filteredEpisodes[idx]
                val canPlay = !ep.streamUrl.isNullOrBlank()
                TvFocusableCard(
                    onClick = { onPlayEpisode(ep) },
                    backgroundColor = TvSurface,
                    cornerRadius = 12.dp,
                    focusScale = 1.02f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 84.dp)
                        .testTag("zdk_episode_row_${ep.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PosterArtwork(
                            imageUrl = ep.thumbnailUrl ?: serial.posterUrl,
                            title = ep.title,
                            fallbackIcon = if (canPlay) Icons.Filled.PlayArrow else Icons.Filled.Block,
                            decodeWidthPx = DevicePerformanceProfile.landscapePosterWidthPx,
                            decodeHeightPx = DevicePerformanceProfile.landscapePosterHeightPx,
                            modifier = Modifier
                                .width(120.dp)
                                .height(68.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "S${ep.seasonNumber.coerceAtLeast(1)} E${ep.number} • ${ep.title}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TvTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = listOf(ep.airDate, ep.duration).filter { it.isNotBlank() }.joinToString(" • ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TvTextSecondary,
                                    maxLines = 1
                                )
                            }
                            if (!canPlay) {
                                Text(
                                    text = stringResource(R.string.zdk_no_playback_url),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TvTextMuted
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Icon(
                            imageVector = if (canPlay) Icons.Filled.PlayArrow else Icons.Filled.Block,
                            contentDescription = stringResource(
                                if (canPlay) R.string.action_play else R.string.zdk_unavailable
                            ),
                            tint = if (canPlay) TvBadgeRed else TvTextMuted,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZdkMetaPill(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .border(1.dp, TvCardBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = TvTextPrimary
        )
    }
}

@Composable
private fun ZdkApiConfigDialog(
    initialUrl: String,
    onSave: (String) -> Unit,
    onResetDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    var draftUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val invalidUrlMsg = stringResource(R.string.zdk_api_dialog_error)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TvSurface,
        titleContentColor = TvTextPrimary,
        textContentColor = TvTextSecondary,
        title = {
            Text(
                text = stringResource(R.string.zdk_api_dialog_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.zdk_api_dialog_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = TvTextSecondary
                )
                OutlinedTextField(
                    value = draftUrl,
                    onValueChange = {
                        draftUrl = it
                        errorText = null
                    },
                    singleLine = true,
                    isError = errorText != null,
                    label = { Text(stringResource(R.string.zdk_api_dialog_label)) },
                    placeholder = { Text(ZdkSerialsUiState.DEFAULT_ZDK_SITE_URL, color = TvTextMuted) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TvFocusRing,
                        unfocusedBorderColor = TvCardBorder,
                        focusedTextColor = TvTextPrimary,
                        unfocusedTextColor = TvTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("zdk_api_url_input")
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
                    val normalized = ZdkSerialsRepository.normalizeAuthorizedHttpsUrl(draftUrl)
                    if (normalized == null) {
                        errorText = invalidUrlMsg
                    } else {
                        onSave(normalized)
                    }
                },
                modifier = Modifier.testTag("zdk_api_save_button")
            ) {
                Text(stringResource(R.string.zdk_api_dialog_save), color = TvBadgeRed, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = onResetDefault,
                    modifier = Modifier.testTag("zdk_api_reset_button")
                ) {
                    Text(stringResource(R.string.zdk_api_dialog_reset), color = TvTextSecondary)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("zdk_api_cancel_button")
                ) {
                    Text(stringResource(R.string.action_cancel), color = TvTextSecondary)
                }
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}

