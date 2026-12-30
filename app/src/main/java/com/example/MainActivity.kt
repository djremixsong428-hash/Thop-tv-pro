package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.ContentType
import com.example.data.model.TopNavTab
import com.example.data.repository.XtreamRepository
import com.example.ui.AuthUiState
import com.example.ui.CatalogUiState
import com.example.ui.MainViewModel
import com.example.data.update.UpdateCheckState
import com.example.ui.components.CenteredLoadingState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.TvTopNavBar
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.player.VideoPlayerOverlay
import com.example.ui.screens.CatchUpTvScreen
import com.example.ui.screens.CuratedSectionScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.GuestHomeScreen
import com.example.ui.screens.GuestSerialsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LiveTvScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MovieDetailsOverlay
import com.example.ui.screens.MoviesScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SeriesDetailsOverlay
import com.example.ui.screens.SeriesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.AuthorizedMovieDetailOverlay
import com.example.ui.screens.TvSerialsScreen
import com.example.ui.theme.MyAndroidTvTheme
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvCrimson
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvSurfaceElevated
import com.example.ui.theme.TvTextPrimary
import okhttp3.OkHttpClient

class MainActivity : ComponentActivity() {
    private var openUpdateDialogRequested by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openUpdateDialogRequested = intent?.getBooleanExtra(
            com.example.data.update.AppUpdateManager.EXTRA_OPEN_UPDATE_DIALOG,
            false
        ) == true

        val appContainer = (application as MyAndroidTvApplication).container

        setContent {
            MyAndroidTvTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = TvObsidian) {
                    val vm: MainViewModel = viewModel(
                        factory = MainViewModel.Factory(
                            repository = appContainer.repository,
                            appUpdateManager = appContainer.appUpdateManager,
                            appPreferences = appContainer.preferences,
                            zdkSerialsRepository = appContainer.zdkSerialsRepository,
                            authorizedMoviesFeedRepository = appContainer.authorizedMoviesFeedRepository,
                            importedSerialsRepository = appContainer.importedSerialsRepository,
                            m3uPlaylistRepository = appContainer.m3uPlaylistRepository,
                            stalkerPortalRepository = appContainer.stalkerPortalRepository,
                            credentialStore = appContainer.credentialStore
                        )
                    )
                    LaunchedEffect(openUpdateDialogRequested) {
                        if (openUpdateDialogRequested) {
                            vm.openUpdateDialog()
                            openUpdateDialogRequested = false
                        }
                    }
                    MyAndroidTvApp(
                        viewModel = vm,
                        playerOkHttpClientProvider = { appContainer.playerOkHttpClient }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(
                com.example.data.update.AppUpdateManager.EXTRA_OPEN_UPDATE_DIALOG,
                false
            )
        ) {
            openUpdateDialogRequested = true
        }
    }
}

@Composable
private fun MyAndroidTvApp(
    viewModel: MainViewModel,
    playerOkHttpClientProvider: () -> OkHttpClient
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val favoriteKeys by viewModel.favoriteKeys.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val recentHistory by viewModel.recentHistory.collectAsStateWithLifecycle()
    val liveStreamFormat by viewModel.liveStreamFormat.collectAsStateWithLifecycle()
    val autoPlayNextEpisode by viewModel.autoPlayNextEpisode.collectAsStateWithLifecycle()
    val autoSyncIntervalHours by viewModel.autoSyncIntervalHours.collectAsStateWithLifecycle()
    val customSerialWebsiteName by viewModel.customSerialWebsiteName.collectAsStateWithLifecycle()
    val customSerialWebsiteUrl by viewModel.customSerialWebsiteUrl.collectAsStateWithLifecycle()
    val preferredPlayerId by viewModel.preferredPlayerId.collectAsStateWithLifecycle()
    val zdkUiState by viewModel.zdkUiState.collectAsStateWithLifecycle()
    val authorizedMoviesUiState by viewModel.authorizedMoviesUiState.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    var isAppInForeground by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    isAppInForeground = true
                    viewModel.onAppStarted()
                }
                Lifecycle.Event.ON_STOP -> {
                    isAppInForeground = false
                    viewModel.onAppStopped()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.postPendingUpdateNotification()
        }
    }

    LaunchedEffect(uiState.updateState) {
        if (uiState.updateState is UpdateCheckState.Available && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }

    val authState = uiState.authState
    val isAuthenticated = authState is AuthUiState.Authenticated
    val authenticatedAccount = (authState as? AuthUiState.Authenticated)?.account

    // Return to For You tab when pressing Back on any secondary tab
    BackHandler(
        enabled = !uiState.showConnectOverlay &&
            uiState.activePlayback == null &&
            uiState.selectedMovie == null &&
            uiState.selectedSeries == null &&
            zdkUiState.selectedSerial == null &&
            authorizedMoviesUiState.selectedMovie == null &&
            uiState.selectedTab != TopNavTab.FOR_YOU
    ) {
        viewModel.selectTab(TopNavTab.FOR_YOU)
    }

    val topNavFocusRequester = remember { FocusRequester() }
    val contentFocusRequester = remember { FocusRequester() }

    Box(modifier = Modifier.fillMaxSize().background(TvObsidian)) {
        if (authState is AuthUiState.Checking) {
            CenteredLoadingState(message = "Starting Thop TV…")
        } else {
            val catalogState = uiState.catalogState

            when {
                uiState.selectedTab == TopNavTab.SETTINGS -> {
                    val settingsHostContext = LocalContext.current
                    SettingsScreen(
                        account = authenticatedAccount,
                        providerLabel = uiState.activeProviderLabel,
                        isStarshareConfigured = uiState.isStarshareConfigured,
                        hasSavedCredentials = uiState.hasSavedCredentials,
                        autoLoginEnabled = uiState.autoLoginEnabled,
                        liveStreamFormat = liveStreamFormat,
                        autoPlayNextEpisode = autoPlayNextEpisode,
                        autoSyncIntervalHours = autoSyncIntervalHours,
                        statusMessage = uiState.statusBannerMessage,
                        onSelectLiveFormat = viewModel::setLiveStreamFormat,
                        onToggleAutoPlayNext = viewModel::setAutoPlayNextEpisode,
                        onToggleAutoLogin = viewModel::setAutoLoginEnabled,
                        onAutoLoginNow = viewModel::autoLoginNow,
                        onSelectAutoSyncIntervalHours = viewModel::setAutoSyncIntervalHours,
                        onRefreshCatalog = {
                            if (isAuthenticated) {
                                viewModel.refreshCatalog(force = true)
                                viewModel.selectTab(TopNavTab.FOR_YOU)
                            } else {
                                viewModel.checkForAppUpdates(manual = true)
                            }
                        },
                        onClearHistory = viewModel::clearWatchHistory,
                        onClearFavorites = viewModel::clearFavorites,
                        onConnectStarshare = viewModel::connectStarshare,
                        onConnectAccount = viewModel::openConnectOverlay,
                        onLogout = viewModel::logout,
                        updateState = uiState.updateState,
                        updateFeedUrl = uiState.updateFeedUrl,
                        connectedGitHubRepo = uiState.connectedGitHubRepo,
                        onSaveUpdateFeedUrl = viewModel::saveUpdateFeedUrlAndCheck,
                        onDisconnectGitHub = viewModel::disconnectGitHubRepo,
                        onCheckForUpdates = { viewModel.checkForAppUpdates(manual = true) },
                        onOpenUpdateDialog = viewModel::openUpdateDialog,
                        onDownloadApk = { viewModel.downloadLatestApk(settingsHostContext) },
                        onCopyDownloadLink = viewModel::copyApkDownloadLink,
                        onOpenExternalUrl = { url -> viewModel.openReleaseExternalUrl(url, settingsHostContext) },
                        m3uPlaylistUrl = uiState.m3uPlaylistUrl,
                        m3uChannelCount = uiState.m3uChannels.size,
                        m3uEpgUrl = uiState.m3uEpgUrl,
                        isLoadingM3u = uiState.isLoadingM3u,
                        m3uErrorMessage = uiState.m3uErrorMessage,
                        onSaveM3uUrl = viewModel::saveM3uPlaylistUrl,
                        onRefreshM3u = { viewModel.refreshM3uPlaylist(forceRefresh = true) },
                        onClearM3u = viewModel::clearM3uPlaylist,
                        preferredPlayerId = preferredPlayerId,
                        onSelectPreferredPlayer = viewModel::setPreferredPlayerId,
                        onCopyM3uUrlForDesktop = { url ->
                            val copied = com.example.ui.player.ExternalPlayerLauncher.copyUrlToClipboard(
                                settingsHostContext,
                                "M3U Playlist",
                                url
                            )
                            android.widget.Toast.makeText(
                                settingsHostContext,
                                if (copied) "Playlist URL copied for AuthoIPTV (PC/Mac)" else "No valid playlist URL to copy",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        },
                        stalkerPortalUrl = uiState.stalkerPortalUrl,
                        stalkerMacAddress = uiState.stalkerMacAddress,
                        stalkerChannelCount = uiState.stalkerChannels.size,
                        isLoadingStalker = uiState.isLoadingStalker,
                        stalkerErrorMessage = uiState.stalkerErrorMessage,
                        onConnectStalker = viewModel::connectStalkerPortal,
                        onRefreshStalker = viewModel::refreshStalkerPortal,
                        onClearStalker = viewModel::clearStalkerPortal
                    )
                }

                uiState.selectedTab == TopNavTab.FAVORITES -> {
                    FavoritesScreen(
                        favorites = favorites,
                        onOpenItem = viewModel::openLibraryItem,
                        onRemoveFavorite = { item ->
                            viewModel.toggleFavorite(
                                id = item.id,
                                type = item.contentType,
                                title = item.title,
                                subtitle = item.subtitle,
                                imageUrl = item.imageUrl,
                                containerExtension = item.containerExtension,
                                categoryId = item.categoryId
                            )
                        }
                    )
                }

                uiState.selectedTab == TopNavTab.ZDK_SERIALS -> {
                    val tvSerialsContext = LocalContext.current
                    TvSerialsScreen(
                        uiState = zdkUiState,
                        onRetry = viewModel::loadZdkSerials,
                        onSaveApiUrl = viewModel::saveZdkApiUrlAndLoad,
                        onSelectCategory = viewModel::selectZdkCategory,
                        onSelectLanguage = viewModel::selectZdkLanguage,
                        onSearchQueryChange = viewModel::updateZdkSearchQuery,
                        onEpisodeSearchQueryChange = viewModel::updateZdkEpisodeSearchQuery,
                        onOpenSerial = viewModel::openZdkSerial,
                        onCloseSerial = viewModel::closeZdkSerial,
                        onPlayEpisode = viewModel::playZdkEpisode,
                        onImportJson = viewModel::importZdkSerialsJson,
                        onImportJsonUri = { uri -> viewModel.importZdkSerialsFromUri(tvSerialsContext, uri) },
                        onExportJsonUri = { uri, list -> viewModel.exportZdkSerialsToUri(tvSerialsContext, uri, list) },
                        onDeleteImportedSerial = viewModel::deleteImportedZdkSerial,
                        onClearImportedSerials = viewModel::clearImportedZdkSerials,
                        onClearImportFeedback = viewModel::clearZdkImportFeedback,
                        onOpenSerials = { viewModel.selectTab(TopNavTab.SHOWS) },
                        firstContentFocusRequester = contentFocusRequester,
                        topNavFocusRequester = topNavFocusRequester
                    )
                }

                // Guest mode: open straight into full login-free UI with zero forced login wall
                !isAuthenticated -> {
                    val guestHostContext = LocalContext.current
                    when (uiState.selectedTab) {
                        TopNavTab.FOR_YOU -> {
                            val loadedAuthMovies = (authorizedMoviesUiState.loadState as? com.example.data.model.AuthorizedMoviesFeedState.Loaded)
                                ?.movies
                                .orEmpty()
                            GuestHomeScreen(
                                isStarshareConfigured = uiState.isStarshareConfigured,
                                hasSavedCredentials = uiState.hasSavedCredentials,
                                isConnecting = authState is AuthUiState.Connecting,
                                errorMessage = (authState as? AuthUiState.Guest)?.errorMessage,
                                updateState = uiState.updateState,
                                connectedGitHubRepo = uiState.connectedGitHubRepo,
                                isUpdateConfigured = uiState.updateFeedUrl.isNotBlank(),
                                authorizedMovies = loadedAuthMovies,
                                importedSerials = zdkUiState.importedSerials,
                                onOpenAuthorizedMovie = viewModel::openAuthorizedMovie,
                                onOpenImportedSerial = { serial ->
                                    viewModel.selectTab(TopNavTab.ZDK_SERIALS)
                                    viewModel.openZdkSerial(serial)
                                },
                                onSelectTab = viewModel::selectTab,
                                onPlayLive = viewModel::playLiveChannel,
                                onConnectStarshare = viewModel::connectStarshare,
                                onAutoLoginNow = viewModel::autoLoginNow,
                                onOpenConnect = viewModel::openConnectOverlay,
                                customWebsiteName = customSerialWebsiteName,
                                customWebsiteUrl = customSerialWebsiteUrl,
                                onSaveCustomWebsite = viewModel::saveCustomSerialWebsite,
                                onPlayCustomStream = viewModel::playCustomSerialStream,
                                onDownloadApk = { viewModel.downloadLatestApk(guestHostContext) },
                                onCheckUpdates = { viewModel.checkForAppUpdates(manual = true) },
                                onOpenGitHubSettings = viewModel::openGitHubSettings,
                                onCopyDownloadLink = viewModel::copyApkDownloadLink,
                                onOpenDownloadLink = { url -> viewModel.openReleaseExternalUrl(url, guestHostContext) },
                                recentHistory = recentHistory,
                                favoriteKeys = favoriteKeys,
                                extraLiveChannels = remember(uiState.m3uChannels, uiState.stalkerChannels) {
                                    uiState.m3uChannels + uiState.stalkerChannels
                                },
                                onToggleFavorite = { ch ->
                                    viewModel.toggleFavorite(
                                        id = ch.streamId,
                                        type = ContentType.LIVE,
                                        title = ch.name,
                                        subtitle = ch.categoryName,
                                        imageUrl = ch.iconUrl,
                                        containerExtension = "m3u8",
                                        categoryId = ch.categoryId
                                    )
                                },
                                firstContentFocusRequester = contentFocusRequester,
                                topNavFocusRequester = topNavFocusRequester
                            )
                        }
                        TopNavTab.DIGITAL_TV -> {
                            val mergedGuestChannels = remember(uiState.m3uChannels, uiState.stalkerChannels) {
                                com.example.data.local.BuiltInChannels.mergeWith(
                                    uiState.m3uChannels + uiState.stalkerChannels
                                )
                            }
                            val mergedGuestCategories = remember(uiState.m3uCategories, uiState.stalkerCategories) {
                                uiState.m3uCategories + uiState.stalkerCategories
                            }
                            LiveTvScreen(
                                categories = mergedGuestCategories,
                                channels = mergedGuestChannels,
                                selectedCategoryId = uiState.selectedLiveCategoryId,
                                favoriteKeys = favoriteKeys,
                                onSelectCategory = viewModel::selectLiveCategory,
                                onPlayChannel = viewModel::playLiveChannel,
                                onToggleFavorite = { ch ->
                                    viewModel.toggleFavorite(
                                        id = ch.streamId,
                                        type = ContentType.LIVE,
                                        title = ch.name,
                                        subtitle = ch.categoryName,
                                        imageUrl = ch.iconUrl,
                                        containerExtension = "m3u8",
                                        categoryId = ch.categoryId
                                    )
                                },
                                firstContentFocusRequester = contentFocusRequester,
                                topNavFocusRequester = topNavFocusRequester
                            )
                        }
                        TopNavTab.MOVIES -> MoviesScreen(
                            categories = emptyList(),
                            movies = emptyList(),
                            selectedCategoryId = uiState.selectedMovieCategoryId,
                            favoriteKeys = favoriteKeys,
                            onSelectCategory = viewModel::selectMovieCategory,
                            onOpenMovie = viewModel::openMovieDetails,
                            onToggleFavorite = {},
                            authorizedMoviesUiState = authorizedMoviesUiState,
                            onOpenAuthorizedMovie = viewModel::openAuthorizedMovie,
                            onRetryAuthorizedMovies = viewModel::loadAuthorizedMovies,
                            onSaveAuthorizedMoviesFeedUrl = viewModel::saveAuthorizedMoviesFeedUrlAndLoad,
                            onClearAuthorizedMoviesFeedUrl = viewModel::clearAuthorizedMoviesFeedUrl,
                            onSelectAuthorizedMovieCategory = viewModel::selectAuthorizedMovieCategory,
                            onAuthorizedMovieSearchChange = viewModel::updateAuthorizedMovieSearchQuery,
                            firstContentFocusRequester = contentFocusRequester,
                            topNavFocusRequester = topNavFocusRequester
                        )
                        TopNavTab.SHOWS -> GuestSerialsScreen(
                            selectedCategoryId = uiState.selectedSeriesCategoryId,
                            isStarshareConfigured = uiState.isStarshareConfigured,
                            hasSavedCredentials = uiState.hasSavedCredentials,
                            isConnecting = authState is AuthUiState.Connecting,
                            customWebsiteName = customSerialWebsiteName,
                            customWebsiteUrl = customSerialWebsiteUrl,
                            onSaveCustomWebsite = viewModel::saveCustomSerialWebsite,
                            onPlayCustomStream = viewModel::playCustomSerialStream,
                            onSelectCategory = viewModel::selectSeriesCategory,
                            onPlayLive = viewModel::playLiveChannel,
                            onConnectStarshare = viewModel::connectStarshare,
                            onAutoLoginNow = viewModel::autoLoginNow,
                            onOpenConnect = viewModel::openConnectOverlay,
                            firstContentFocusRequester = contentFocusRequester,
                            topNavFocusRequester = topNavFocusRequester
                        )
                        TopNavTab.SEARCH -> {
                            val guestSnapshot = remember(
                                uiState.m3uChannels,
                                uiState.m3uCategories,
                                uiState.stalkerChannels,
                                uiState.stalkerCategories
                            ) {
                                com.example.data.repository.CatalogSnapshot(
                                    liveCategories = uiState.m3uCategories + uiState.stalkerCategories,
                                    liveChannels = com.example.data.local.BuiltInChannels.mergeWith(
                                        uiState.m3uChannels + uiState.stalkerChannels
                                    ),
                                    movieCategories = emptyList(),
                                    movies = emptyList(),
                                    seriesCategories = emptyList(),
                                    series = emptyList()
                                )
                            }
                            SearchScreen(
                                snapshot = guestSnapshot,
                                query = uiState.searchQuery,
                                activeFilter = uiState.searchFilter,
                                onQueryChange = viewModel::updateSearchQuery,
                                onFilterChange = viewModel::updateSearchFilter,
                                onPlayLive = viewModel::playLiveChannel,
                                onOpenMovie = viewModel::openMovieDetails,
                                onOpenSeries = viewModel::openSeriesDetails,
                                firstContentFocusRequester = contentFocusRequester,
                                topNavFocusRequester = topNavFocusRequester
                            )
                        }
                        else -> Box(modifier = Modifier.fillMaxSize().padding(top = 100.dp)) {
                            EmptyStatePanel(
                                icon = Icons.Filled.LiveTv,
                                title = uiState.selectedTab.route.replace('_', ' ')
                                    .replaceFirstChar { it.uppercase() },
                                subtitle = "No login is required to use Thop TV. Built-in Live TV is available now in Digital TV; connect an optional Xtream Codes provider anytime to load additional channels, movies, and shows.",
                                actionLabel = "Open Digital TV",
                                onAction = { viewModel.selectTab(TopNavTab.DIGITAL_TV) },
                                actionFocusRequester = contentFocusRequester,
                                upFocusRequester = topNavFocusRequester
                            )
                        }
                    }
                }

                catalogState is CatalogUiState.Loading || catalogState is CatalogUiState.Idle -> {
                    CenteredLoadingState(message = "Syncing channels, movies & series…")
                }

                catalogState is CatalogUiState.Error -> {
                    EmptyStatePanel(
                        title = "Catalog Unavailable",
                        subtitle = catalogState.message,
                        actionLabel = stringResource(R.string.action_retry),
                        onAction = viewModel::refreshCatalog,
                        actionFocusRequester = contentFocusRequester,
                        upFocusRequester = topNavFocusRequester
                    )
                }

                catalogState is CatalogUiState.Ready -> {
                    val baseSnapshot = catalogState.snapshot
                    val snapshot = remember(
                        baseSnapshot,
                        uiState.m3uChannels,
                        uiState.m3uCategories,
                        uiState.stalkerChannels,
                        uiState.stalkerCategories
                    ) {
                        val combinedExtraChannels = uiState.m3uChannels + uiState.stalkerChannels
                        val combinedExtraCategories = uiState.m3uCategories + uiState.stalkerCategories
                        if (combinedExtraChannels.isEmpty()) {
                            baseSnapshot
                        } else {
                            val existingIds = baseSnapshot.liveChannels.mapTo(HashSet()) { it.streamId }
                            val extraChannels = combinedExtraChannels.filter { it.streamId !in existingIds }
                            val existingCatIds = baseSnapshot.liveCategories.mapTo(HashSet()) { it.id }
                            val extraCategories = combinedExtraCategories.filter { it.id !in existingCatIds }
                            baseSnapshot.copy(
                                liveChannels = baseSnapshot.liveChannels + extraChannels,
                                liveCategories = baseSnapshot.liveCategories + extraCategories
                            )
                        }
                    }
                    when (uiState.selectedTab) {
                        TopNavTab.FOR_YOU -> {
                            val homeHostContext = LocalContext.current
                            HomeScreen(
                                snapshot = snapshot,
                                heroItems = uiState.heroItems,
                                continueWatching = continueWatching,
                                recentHistory = recentHistory,
                                favorites = favorites,
                                favoriteKeys = favoriteKeys,
                                onPlayHero = viewModel::playHeroDirectly,
                                onHeroInfo = viewModel::openHeroItem,
                                onOpenMovie = viewModel::openMovieDetails,
                                onOpenSeries = viewModel::openSeriesDetails,
                                onPlayLive = viewModel::playLiveChannel,
                                onOpenLibraryItem = viewModel::openLibraryItem,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onOpenSeriesChannel = viewModel::openSeriesChannel,
                                onSelectTab = viewModel::selectTab,
                                precomputedChannelGroups = uiState.serialChannelGroups,
                                precomputedTmkocSeries = uiState.tmkocSeries,
                                precomputedSabLiveChannels = uiState.sabLiveChannels,
                                firstContentFocusRequester = contentFocusRequester,
                                topNavFocusRequester = topNavFocusRequester,
                                isScreenActive = isAppInForeground &&
                                    uiState.activePlayback == null &&
                                    uiState.selectedMovie == null &&
                                    uiState.selectedSeries == null &&
                                    !uiState.showConnectOverlay &&
                                    !uiState.showUpdateDialog,
                                updateState = uiState.updateState,
                                connectedGitHubRepo = uiState.connectedGitHubRepo,
                                isUpdateConfigured = uiState.updateFeedUrl.isNotBlank(),
                                onDownloadApk = { viewModel.downloadLatestApk(homeHostContext) },
                                onCheckUpdates = { viewModel.checkForAppUpdates(manual = true) },
                                onOpenGitHubSettings = viewModel::openGitHubSettings,
                                onCopyDownloadLink = viewModel::copyApkDownloadLink,
                                onOpenDownloadLink = { url -> viewModel.openReleaseExternalUrl(url, homeHostContext) }
                            )
                        }

                        TopNavTab.DIGITAL_TV -> LiveTvScreen(
                            categories = snapshot.liveCategories,
                            channels = snapshot.liveChannels,
                            selectedCategoryId = uiState.selectedLiveCategoryId,
                            favoriteKeys = favoriteKeys,
                            onSelectCategory = viewModel::selectLiveCategory,
                            onPlayChannel = viewModel::playLiveChannel,
                            onToggleFavorite = { ch ->
                                viewModel.toggleFavorite(
                                    id = ch.streamId,
                                    type = ContentType.LIVE,
                                    title = ch.name,
                                    subtitle = ch.categoryName,
                                    imageUrl = ch.iconUrl,
                                    containerExtension = "m3u8",
                                    categoryId = ch.categoryId
                                )
                            },
                            firstContentFocusRequester = contentFocusRequester,
                            topNavFocusRequester = topNavFocusRequester
                        )

                        TopNavTab.CATCH_UP -> CatchUpTvScreen(
                            channels = snapshot.liveChannels,
                            selectedChannel = uiState.selectedCatchUpChannel,
                            epgState = uiState.epgState,
                            onSelectChannel = viewModel::loadEpgForChannel,
                            onPlayLive = viewModel::playLiveChannel,
                            onPlayCatchUp = viewModel::playCatchUpProgram
                        )

                        TopNavTab.MOVIES -> MoviesScreen(
                            categories = snapshot.movieCategories,
                            movies = snapshot.movies,
                            selectedCategoryId = uiState.selectedMovieCategoryId,
                            favoriteKeys = favoriteKeys,
                            onSelectCategory = viewModel::selectMovieCategory,
                            onOpenMovie = viewModel::openMovieDetails,
                            onToggleFavorite = { m ->
                                viewModel.toggleFavorite(
                                    id = m.streamId,
                                    type = ContentType.MOVIE,
                                    title = m.name,
                                    subtitle = m.categoryName,
                                    imageUrl = m.posterUrl,
                                    containerExtension = m.containerExtension,
                                    categoryId = m.categoryId
                                )
                            },
                            isLoading = uiState.isLoadingMovies,
                            errorMessage = uiState.sectionErrorMovies,
                            onRetrySection = {
                                viewModel.ensureSectionLoaded(
                                    com.example.data.repository.CatalogSection.MOVIES,
                                    forceRefresh = true
                                )
                            },
                            firstContentFocusRequester = contentFocusRequester,
                            topNavFocusRequester = topNavFocusRequester,
                            authorizedMoviesUiState = authorizedMoviesUiState,
                            onOpenAuthorizedMovie = viewModel::openAuthorizedMovie,
                            onRetryAuthorizedMovies = viewModel::loadAuthorizedMovies,
                            onSaveAuthorizedMoviesFeedUrl = viewModel::saveAuthorizedMoviesFeedUrlAndLoad,
                            onClearAuthorizedMoviesFeedUrl = viewModel::clearAuthorizedMoviesFeedUrl,
                            onSelectAuthorizedMovieCategory = viewModel::selectAuthorizedMovieCategory,
                            onAuthorizedMovieSearchChange = viewModel::updateAuthorizedMovieSearchQuery
                        )

                        TopNavTab.SHOWS -> SeriesScreen(
                            categories = snapshot.seriesCategories,
                            seriesList = snapshot.series,
                            liveChannels = snapshot.liveChannels,
                            selectedCategoryId = uiState.selectedSeriesCategoryId,
                            selectedChannelId = uiState.selectedSerialChannelId,
                            favoriteKeys = favoriteKeys,
                            onSelectCategory = viewModel::selectSeriesCategory,
                            onSelectChannel = viewModel::selectSerialChannel,
                            onOpenSeries = viewModel::openSeriesDetails,
                            onToggleFavorite = { s ->
                                viewModel.toggleFavorite(
                                    id = s.seriesId,
                                    type = ContentType.SERIES,
                                    title = s.name,
                                    subtitle = s.categoryName,
                                    imageUrl = s.coverUrl,
                                    containerExtension = "mp4",
                                    categoryId = s.categoryId
                                )
                            },
                            precomputedChannelGroups = uiState.serialChannelGroups,
                            customStreamName = customSerialWebsiteName,
                            customStreamUrl = customSerialWebsiteUrl,
                            onSaveCustomStream = viewModel::saveCustomSerialWebsite,
                            onPlayCustomStream = viewModel::playCustomSerialStream,
                            isLoading = uiState.isLoadingSeries,
                            errorMessage = uiState.sectionErrorSeries,
                            onRetrySection = {
                                viewModel.ensureSectionLoaded(
                                    com.example.data.repository.CatalogSection.SERIES,
                                    forceRefresh = true
                                )
                            },
                            firstContentFocusRequester = contentFocusRequester,
                            topNavFocusRequester = topNavFocusRequester
                        )

                        TopNavTab.KIDS -> {
                            val kidsData by produceState(
                                initialValue = Triple(
                                    emptyList<com.example.data.model.LiveChannel>(),
                                    emptyList<com.example.data.model.MovieItem>(),
                                    emptyList<com.example.data.model.SeriesItem>()
                                ),
                                key1 = snapshot
                            ) {
                                value = withContext(Dispatchers.Default) {
                                    viewModel.filterByKeywords(
                                        snapshot, listOf("kid", "cartoon", "anim", "disney", "nick", "family", "junior")
                                    )
                                }
                            }
                            val (live, movies, series) = kidsData
                            CuratedSectionScreen(
                                title = stringResource(R.string.nav_kids),
                                subtitle = "Family channels, animated movies, and kid-friendly series.",
                                icon = Icons.Filled.ChildCare,
                                liveChannels = live,
                                movies = movies,
                                series = series,
                                onPlayLive = viewModel::playLiveChannel,
                                onOpenMovie = viewModel::openMovieDetails,
                                onOpenSeries = viewModel::openSeriesDetails
                            )
                        }

                        TopNavTab.MUSIC -> {
                            val musicData by produceState(
                                initialValue = Triple(
                                    emptyList<com.example.data.model.LiveChannel>(),
                                    emptyList<com.example.data.model.MovieItem>(),
                                    emptyList<com.example.data.model.SeriesItem>()
                                ),
                                key1 = snapshot
                            ) {
                                value = withContext(Dispatchers.Default) {
                                    viewModel.filterByKeywords(
                                        snapshot, listOf("music", "mtv", "concert", "song", "audio", "vh1", "hits")
                                    )
                                }
                            }
                            val (live, movies, series) = musicData
                            CuratedSectionScreen(
                                title = stringResource(R.string.nav_music),
                                subtitle = "Live music channels, concerts, and soundtrack favorites.",
                                icon = Icons.Filled.MusicNote,
                                liveChannels = live,
                                movies = movies,
                                series = series,
                                onPlayLive = viewModel::playLiveChannel,
                                onOpenMovie = viewModel::openMovieDetails,
                                onOpenSeries = viewModel::openSeriesDetails
                            )
                        }

                        TopNavTab.SPORTS -> {
                            val sportsData by produceState(
                                initialValue = Triple(
                                    emptyList<com.example.data.model.LiveChannel>(),
                                    emptyList<com.example.data.model.MovieItem>(),
                                    emptyList<com.example.data.model.SeriesItem>()
                                ),
                                key1 = snapshot
                            ) {
                                value = withContext(Dispatchers.Default) {
                                    viewModel.filterByKeywords(
                                        snapshot, listOf("sport", "cricket", "football", "soccer", "espn", "nba", "f1", "ufc", "tennis")
                                    )
                                }
                            }
                            val (live, movies, series) = sportsData
                            CuratedSectionScreen(
                                title = stringResource(R.string.nav_sports),
                                subtitle = "Live matches, tournaments, and sports entertainment.",
                                icon = Icons.Filled.SportsSoccer,
                                liveChannels = live,
                                movies = movies,
                                series = series,
                                onPlayLive = viewModel::playLiveChannel,
                                onOpenMovie = viewModel::openMovieDetails,
                                onOpenSeries = viewModel::openSeriesDetails
                            )
                        }

                        TopNavTab.SEARCH -> SearchScreen(
                            snapshot = snapshot,
                            query = uiState.searchQuery,
                            activeFilter = uiState.searchFilter,
                            onQueryChange = viewModel::updateSearchQuery,
                            onFilterChange = viewModel::updateSearchFilter,
                            onPlayLive = viewModel::playLiveChannel,
                            onOpenMovie = viewModel::openMovieDetails,
                            onOpenSeries = viewModel::openSeriesDetails,
                            firstContentFocusRequester = contentFocusRequester,
                            topNavFocusRequester = topNavFocusRequester
                        )

                        TopNavTab.FAVORITES, TopNavTab.SETTINGS, TopNavTab.ZDK_SERIALS -> Unit
                    }
                }
            }

            // Floating JioTV+-style Top Navigation Bar with guaranteed D-pad Down jump into content
            TvTopNavBar(
                selectedTab = uiState.selectedTab,
                onSelectTab = viewModel::selectTab,
                activeTabFocusRequester = topNavFocusRequester,
                downFocusRequester = contentFocusRequester
            )

            // Top-end status badges: persistent Update Available pill & background catalog sync indicator
            val updateBadgeInfo = when (val s = uiState.updateState) {
                is UpdateCheckState.Available -> stringResource(R.string.update_pill_available, s.info.versionName)
                is UpdateCheckState.ReadyToInstall -> stringResource(R.string.update_pill_ready, s.info.versionName)
                else -> null
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 72.dp, end = 36.dp)
            ) {
                AnimatedVisibility(
                    visible = updateBadgeInfo != null && !uiState.showUpdateDialog && uiState.activePlayback == null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    if (updateBadgeInfo != null) {
                        Surface(
                            onClick = viewModel::openUpdateDialog,
                            color = TvCrimson,
                            contentColor = Color.White,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("update_available_pill")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SystemUpdate,
                                    contentDescription = stringResource(R.string.update_available_title),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = updateBadgeInfo,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = isAuthenticated && uiState.isSyncingInBackground && uiState.activePlayback == null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .background(TvSurfaceElevated.copy(alpha = 0.88f), RoundedCornerShape(999.dp))
                            .border(1.dp, TvCardBorder, RoundedCornerShape(999.dp))
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        CircularProgressIndicator(
                            color = TvCrimson,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.status_syncing_latest),
                            style = MaterialTheme.typography.labelMedium,
                            color = TvTextPrimary
                        )
                    }
                }
            }

            // Optional Xtream Connect Overlay (user-opened only, never forced on launch)
            AnimatedVisibility(
                visible = uiState.showConnectOverlay,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                LoginScreen(
                    authState = authState,
                    providerLabel = uiState.activeProviderLabel,
                    isStarshareConfigured = uiState.isStarshareConfigured,
                    autoLoginDefault = uiState.autoLoginEnabled,
                    initialServerUrl = uiState.savedServerUrlHint,
                    initialUsername = uiState.savedUsernameHint,
                    onConnectStarshare = viewModel::connectStarshare,
                    onConnect = { url, user, pass, autoLogin ->
                        viewModel.connect(
                            serverUrl = url,
                            username = user,
                            password = pass,
                            providerLabel = uiState.activeProviderLabel,
                            autoLoginOnStartup = autoLogin
                        )
                    },
                    onDismiss = viewModel::closeConnectOverlay
                )
            }

            // Movie Details Overlay
            val selectedMovie = uiState.selectedMovie
            AnimatedVisibility(
                visible = selectedMovie != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                if (selectedMovie != null) {
                    val isFav = XtreamRepository.compositeKey(ContentType.MOVIE, selectedMovie.streamId) in favoriteKeys
                    MovieDetailsOverlay(
                        movie = selectedMovie,
                        detailsState = uiState.movieDetailsState,
                        isFavorite = isFav,
                        onPlay = { details ->
                            viewModel.playMovieQuick(
                                streamId = selectedMovie.streamId,
                                title = details?.name ?: selectedMovie.name,
                                subtitle = details?.genre ?: selectedMovie.categoryName,
                                artworkUrl = details?.backdropUrl ?: selectedMovie.posterUrl,
                                containerExtension = details?.containerExtension ?: selectedMovie.containerExtension
                            )
                        },
                        onToggleFavorite = {
                            viewModel.toggleFavorite(
                                id = selectedMovie.streamId,
                                type = ContentType.MOVIE,
                                title = selectedMovie.name,
                                subtitle = selectedMovie.categoryName,
                                imageUrl = selectedMovie.posterUrl,
                                containerExtension = selectedMovie.containerExtension,
                                categoryId = selectedMovie.categoryId
                            )
                        },
                        onRetry = viewModel::retryMovieDetails,
                        onClose = viewModel::closeMovieDetails
                    )
                }
            }

            // Series Details Overlay
            val selectedSeries = uiState.selectedSeries
            AnimatedVisibility(
                visible = selectedSeries != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                if (selectedSeries != null) {
                    val isFav = XtreamRepository.compositeKey(ContentType.SERIES, selectedSeries.seriesId) in favoriteKeys
                    SeriesDetailsOverlay(
                        series = selectedSeries,
                        detailsState = uiState.seriesDetailsState,
                        isFavorite = isFav,
                        onPlayEpisode = viewModel::playEpisode,
                        onToggleFavorite = {
                            viewModel.toggleFavorite(
                                id = selectedSeries.seriesId,
                                type = ContentType.SERIES,
                                title = selectedSeries.name,
                                subtitle = selectedSeries.categoryName,
                                imageUrl = selectedSeries.coverUrl,
                                containerExtension = "mp4",
                                categoryId = selectedSeries.categoryId
                            )
                        },
                        onRetry = viewModel::retrySeriesDetails,
                        onClose = viewModel::closeSeriesDetails
                    )
                }
            }

            val selectedFeedMovie = authorizedMoviesUiState.selectedMovie
            if (selectedFeedMovie != null && uiState.activePlayback == null) {
                AuthorizedMovieDetailOverlay(
                    movie = selectedFeedMovie,
                    onPlay = viewModel::playAuthorizedMovie,
                    onClose = viewModel::closeAuthorizedMovie
                )
            }

            // Full-screen ExoPlayer Overlay
            val activePlayback = uiState.activePlayback
            if (activePlayback != null) {
                val hasNextEp = activePlayback.contentType == ContentType.EPISODE &&
                    uiState.activeEpisodeQueue.indexOfFirst { it.id == activePlayback.id } in 0 until (uiState.activeEpisodeQueue.size - 1)
                VideoPlayerOverlay(
                    playable = activePlayback,
                    okHttpClient = remember { playerOkHttpClientProvider() },
                    autoPlayNextEpisode = autoPlayNextEpisode,
                    hasPreviousChannel = uiState.activeChannelQueue.size > 1,
                    hasNextChannel = uiState.activeChannelQueue.size > 1,
                    hasNextEpisode = hasNextEp,
                    onSwitchChannel = viewModel::switchLiveChannel,
                    onPlayNextEpisode = { viewModel.playNextEpisodeIfAvailable() },
                    onSaveProgress = viewModel::savePlaybackProgress,
                    onClose = viewModel::closePlayer,
                    channelList = uiState.activeChannelQueue,
                    onSelectChannel = viewModel::selectLiveChannelFromPlayer,
                    preferredPlayer = com.example.ui.player.ExternalPlayerApp.fromId(preferredPlayerId)
                )
            }

            // Automatic App Update Available dialog (works across phones & Fire TV / Android TV remotes)
            if (uiState.showUpdateDialog && activePlayback == null) {
                val hostContext = LocalContext.current
                UpdateAvailableDialog(
                    updateState = uiState.updateState,
                    installPermissionHint = uiState.installPermissionHint,
                    onUpdateNow = { info -> viewModel.startUpdateNow(info, hostContext) },
                    onInstallReady = { ready -> viewModel.installReadyUpdate(ready, hostContext) },
                    onCopyDownloadLink = viewModel::copyApkDownloadLink,
                    onOpenDownloadLink = { url -> viewModel.openReleaseExternalUrl(url, hostContext) },
                    onDismiss = viewModel::dismissUpdateDialog
                )
            }
        }
    }
}
