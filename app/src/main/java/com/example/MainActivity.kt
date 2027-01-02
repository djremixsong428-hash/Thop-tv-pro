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
import com.example.ui.components.TvLeftSidebar
import com.example.ui.components.TvSidebarWidth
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
import com.example.ui.screens.MovieDetailsOverlay
import com.example.ui.screens.MoviesScreen
import com.example.ui.screens.MyOttHomeScreen
import com.example.data.FastPortalRepository
import com.example.ui.NextGenTvScreen
import com.example.ui.NextGenViewModel
import com.example.ui.PlayerScreen
import com.example.ui.screens.NextGenHomeScreen
import com.example.ui.screens.NextGenTvHomeScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SeriesDetailsOverlay
import com.example.ui.screens.SeriesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StalkerVodScreen
import com.example.ui.screens.XtreamLoginOverlay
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
                            credentialStore = appContainer.credentialStore,
                            stalkerVodRepository = appContainer.stalkerVodRepository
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
    val stalkerVodUiState by viewModel.stalkerVodUiState.collectAsStateWithLifecycle()
    val appCtx = LocalContext.current.applicationContext
    val fastPortalRepo = remember(appCtx) { FastPortalRepository(appCtx) }
    val tvVm: NextGenViewModel = viewModel(factory = NextGenViewModel.Factory(fastPortalRepo))
    val tvState by tvVm.uiState.collectAsStateWithLifecycle()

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
            tvState.activePlayerChannel == null &&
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
    var activeSourceLabel by remember { mutableStateOf("DISH TV") }
    val hostContext = LocalContext.current

    Box(modifier = Modifier.fillMaxSize().background(TvObsidian)) {
        if (authState is AuthUiState.Checking) {
            CenteredLoadingState(message = "Starting NextGen TV…")
        } else {
            val catalogState = uiState.catalogState

            // Full-bleed edge-to-edge 16:9 NextGen TV content container
            Box(modifier = Modifier.fillMaxSize()) {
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
                        }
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

                uiState.selectedTab == TopNavTab.STALKER_VOD -> {
                    StalkerVodScreen(
                        uiState = stalkerVodUiState,
                        onEndpointUrlChange = viewModel::updateStalkerVodUrl,
                        onMacAddressChange = viewModel::updateStalkerVodMac,
                        onConnect = viewModel::connectStalkerVod,
                        onRetry = viewModel::connectStalkerVod,
                        onClear = viewModel::clearStalkerVodConfig,
                        onLoadPage = { page -> viewModel.loadStalkerVodPage(page) },
                        onPlayItem = viewModel::playStalkerVodItem,
                        firstContentFocusRequester = contentFocusRequester,
                        topNavFocusRequester = topNavFocusRequester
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

                // Guest mode: full My OTT TV interface with Live TV, Movies, TV Serials, and Stalker Portal VOD
                !isAuthenticated -> {
                    val loadedAuthMovies = (authorizedMoviesUiState.loadState as? com.example.data.model.AuthorizedMoviesFeedState.Loaded)
                        ?.movies
                        .orEmpty()
                    val guestChannels = remember(uiState.m3uChannels) {
                        com.example.data.local.BuiltInChannels.mergeWith(uiState.m3uChannels)
                    }
                    when (uiState.selectedTab) {
                        TopNavTab.FOR_YOU -> NextGenTvScreen(
                            uiState = tvState,
                            onSelectCategory = { rawTitle ->
                                val section = com.example.ui.normalizeTopBarCategory(rawTitle)
                                tvVm.selectCategory(section)
                                when (section) {
                                    "Home" -> viewModel.selectTab(TopNavTab.FOR_YOU)
                                    "DISH TV" -> viewModel.selectTab(TopNavTab.DIGITAL_TV)
                                    "Music" -> viewModel.selectTab(TopNavTab.MUSIC)
                                    "Movies" -> viewModel.selectTab(TopNavTab.MOVIES)
                                    "Serials" -> viewModel.selectTab(TopNavTab.SHOWS)
                                    "Anime" -> viewModel.selectTab(TopNavTab.ANIME)
                                    "Favourites" -> viewModel.selectTab(TopNavTab.FAVORITES)
                                    else -> viewModel.selectTab(TopNavTab.FOR_YOU)
                                }
                            },
                            onOpenSearch = { viewModel.selectTab(TopNavTab.SEARCH) },
                            onOpenSettings = { viewModel.selectTab(TopNavTab.SETTINGS) },
                            onSelectSource = { label ->
                                val normalized = com.example.ui.normalizeTopBarCategory(label)
                                activeSourceLabel = label
                                tvVm.setActiveSourceLabel(label)
                                when (normalized) {
                                    "Xtream Codes" -> viewModel.openConnectOverlay()
                                    "Portal VOD" -> viewModel.selectTab(TopNavTab.STALKER_VOD)
                                    "Movies" -> viewModel.selectTab(TopNavTab.MOVIES)
                                    "Serials" -> viewModel.selectTab(TopNavTab.SHOWS)
                                    else -> Unit
                                }
                            },
                            onChannelFocused = tvVm::onChannelFocused,
                            onPlayChannel = tvVm::resolveStreamUrl,
                            onToggleFavorite = tvVm::toggleFavorite,
                            onRetry = { tvVm.refreshPortalSilently(forceHandshake = true) }
                        )
                        TopNavTab.DIGITAL_TV -> LiveTvScreen(
                            categories = uiState.m3uCategories,
                            channels = guestChannels,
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
                        TopNavTab.SHOWS -> {
                            val serialCtx = LocalContext.current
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
                                onImportJsonUri = { uri -> viewModel.importZdkSerialsFromUri(serialCtx, uri) },
                                onExportJsonUri = { uri, list -> viewModel.exportZdkSerialsToUri(serialCtx, uri, list) },
                                onDeleteImportedSerial = viewModel::deleteImportedZdkSerial,
                                onClearImportedSerials = viewModel::clearImportedZdkSerials,
                                onClearImportFeedback = viewModel::clearZdkImportFeedback,
                                onOpenSerials = { viewModel.selectTab(TopNavTab.STALKER_VOD) },
                                firstContentFocusRequester = contentFocusRequester,
                                topNavFocusRequester = topNavFocusRequester
                            )
                        }
                        TopNavTab.SEARCH -> {
                            val guestSnapshot = remember(guestChannels, uiState.m3uCategories) {
                                com.example.data.repository.CatalogSnapshot(
                                    liveCategories = uiState.m3uCategories,
                                    liveChannels = guestChannels,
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
                        TopNavTab.MUSIC -> {
                            val musicChannels = remember(guestChannels) {
                                guestChannels.filter {
                                    it.name.contains("music", ignoreCase = true) ||
                                        it.categoryName.contains("music", ignoreCase = true) ||
                                        it.name.contains("mtv", ignoreCase = true) ||
                                        it.name.contains("9xm", ignoreCase = true)
                                }
                            }
                            if (musicChannels.isNotEmpty()) {
                                CuratedSectionScreen(
                                    title = "Music",
                                    subtitle = "Live music channels and hits.",
                                    icon = Icons.Filled.MusicNote,
                                    liveChannels = musicChannels,
                                    movies = emptyList(),
                                    series = emptyList(),
                                    onPlayLive = viewModel::playLiveChannel,
                                    onOpenMovie = viewModel::openMovieDetails,
                                    onOpenSeries = viewModel::openSeriesDetails
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxSize().padding(top = 100.dp)) {
                                    EmptyStatePanel(
                                        icon = Icons.Filled.MusicNote,
                                        title = "Music Channels",
                                        subtitle = "Connect your DISH TV playlist or Portal VOD to browse live music channels.",
                                        actionLabel = "Open Portal VOD",
                                        onAction = { viewModel.selectTab(TopNavTab.STALKER_VOD) },
                                        actionFocusRequester = contentFocusRequester,
                                        upFocusRequester = topNavFocusRequester
                                    )
                                }
                            }
                        }
                        TopNavTab.ANIME -> Box(modifier = Modifier.fillMaxSize().padding(top = 100.dp)) {
                            EmptyStatePanel(
                                icon = Icons.Filled.LiveTv,
                                title = "Anime",
                                subtitle = "Connect your Portal VOD endpoint or provider catalog to browse anime titles.",
                                actionLabel = "Open Portal VOD",
                                onAction = { viewModel.selectTab(TopNavTab.STALKER_VOD) },
                                actionFocusRequester = contentFocusRequester,
                                upFocusRequester = topNavFocusRequester
                            )
                        }
                        else -> Box(modifier = Modifier.fillMaxSize().padding(top = 100.dp)) {
                            EmptyStatePanel(
                                icon = Icons.Filled.LiveTv,
                                title = uiState.selectedTab.route.replace('_', ' ')
                                    .replaceFirstChar { it.uppercase() },
                                subtitle = "Open Portal VOD, DISH TV, Movies, or Serials to start streaming on NextGen TV.",
                                actionLabel = "Open Portal VOD",
                                onAction = { viewModel.selectTab(TopNavTab.STALKER_VOD) },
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
                    val snapshot = remember(baseSnapshot, uiState.m3uChannels, uiState.m3uCategories) {
                        if (uiState.m3uChannels.isEmpty()) baseSnapshot
                        else {
                            val existingIds = baseSnapshot.liveChannels.mapTo(HashSet()) { it.streamId }
                            val extraChannels = uiState.m3uChannels.filter { it.streamId !in existingIds }
                            val existingCatIds = baseSnapshot.liveCategories.mapTo(HashSet()) { it.id }
                            val extraCategories = uiState.m3uCategories.filter { it.id !in existingCatIds }
                            baseSnapshot.copy(
                                liveChannels = baseSnapshot.liveChannels + extraChannels,
                                liveCategories = baseSnapshot.liveCategories + extraCategories
                            )
                        }
                    }
                    val loadedAuthMovies = (authorizedMoviesUiState.loadState as? com.example.data.model.AuthorizedMoviesFeedState.Loaded)
                        ?.movies
                        .orEmpty()
                    when (uiState.selectedTab) {
                        TopNavTab.FOR_YOU -> NextGenTvScreen(
                            uiState = tvState,
                            onSelectCategory = { rawTitle ->
                                val section = com.example.ui.normalizeTopBarCategory(rawTitle)
                                tvVm.selectCategory(section)
                                when (section) {
                                    "Home" -> viewModel.selectTab(TopNavTab.FOR_YOU)
                                    "DISH TV" -> viewModel.selectTab(TopNavTab.DIGITAL_TV)
                                    "Music" -> viewModel.selectTab(TopNavTab.MUSIC)
                                    "Movies" -> viewModel.selectTab(TopNavTab.MOVIES)
                                    "Serials" -> viewModel.selectTab(TopNavTab.SHOWS)
                                    "Anime" -> viewModel.selectTab(TopNavTab.ANIME)
                                    "Favourites" -> viewModel.selectTab(TopNavTab.FAVORITES)
                                    else -> viewModel.selectTab(TopNavTab.FOR_YOU)
                                }
                            },
                            onOpenSearch = { viewModel.selectTab(TopNavTab.SEARCH) },
                            onOpenSettings = { viewModel.selectTab(TopNavTab.SETTINGS) },
                            onSelectSource = { label ->
                                val normalized = com.example.ui.normalizeTopBarCategory(label)
                                activeSourceLabel = label
                                tvVm.setActiveSourceLabel(label)
                                when (normalized) {
                                    "Xtream Codes" -> viewModel.openConnectOverlay()
                                    "Portal VOD" -> viewModel.selectTab(TopNavTab.STALKER_VOD)
                                    "Movies" -> viewModel.selectTab(TopNavTab.MOVIES)
                                    "Serials" -> viewModel.selectTab(TopNavTab.SHOWS)
                                    else -> Unit
                                }
                            },
                            onChannelFocused = tvVm::onChannelFocused,
                            onPlayChannel = tvVm::resolveStreamUrl,
                            onToggleFavorite = tvVm::toggleFavorite,
                            onRetry = { tvVm.refreshPortalSilently(forceHandshake = true) }
                        )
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
                                        snapshot, listOf("music", "mtv", "concert", "song", "audio", "vh1", "hits", "9xm")
                                    )
                                }
                            }
                            val (live, movies, series) = musicData
                            CuratedSectionScreen(
                                title = "Music",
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
                        TopNavTab.ANIME -> {
                            val animeData by produceState(
                                initialValue = Triple(
                                    emptyList<com.example.data.model.LiveChannel>(),
                                    emptyList<com.example.data.model.MovieItem>(),
                                    emptyList<com.example.data.model.SeriesItem>()
                                ),
                                key1 = snapshot
                            ) {
                                value = withContext(Dispatchers.Default) {
                                    viewModel.filterByKeywords(
                                        snapshot, listOf("anime", "anim", "naruto", "dragon ball", "cartoon", "manga")
                                    )
                                }
                            }
                            val (live, movies, series) = animeData
                            CuratedSectionScreen(
                                title = "Anime",
                                subtitle = "Anime channels, movies, and series.",
                                icon = Icons.Filled.LiveTv,
                                liveChannels = live,
                                movies = movies,
                                series = series,
                                onPlayLive = viewModel::playLiveChannel,
                                onOpenMovie = viewModel::openMovieDetails,
                                onOpenSeries = viewModel::openSeriesDetails
                            )
                        }
                        TopNavTab.FAVORITES, TopNavTab.SETTINGS, TopNavTab.ZDK_SERIALS, TopNavTab.STALKER_VOD -> Unit
                        else -> Unit
                    }
                }
            }
            } // end full-bleed content container

            // Hide shared top bar on Home since NextGenTvHomeScreen renders its built-in Compose for TV bar
            val showSharedTopBar = !(uiState.selectedTab == TopNavTab.FOR_YOU &&
                (!isAuthenticated || catalogState is CatalogUiState.Ready))
            if (showSharedTopBar) {
                TvTopNavBar(
                    selectedTab = uiState.selectedTab,
                    onSelectTab = viewModel::selectTab,
                    activeSourceLabel = activeSourceLabel,
                    onSelectSource = { label, tab ->
                        activeSourceLabel = label
                        viewModel.selectTab(tab)
                    },
                    onClassicTvClick = {
                        activeSourceLabel = "DISH TV"
                        viewModel.selectTab(TopNavTab.DIGITAL_TV)
                    },
                    activeTabFocusRequester = topNavFocusRequester,
                    downFocusRequester = contentFocusRequester
                )
            }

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
                    visible = updateBadgeInfo != null &&
                        !uiState.showUpdateDialog &&
                        uiState.activePlayback == null &&
                        tvState.activePlayerChannel == null,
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

            // Full-screen Media3 PlayerScreen for Stalker Portal live channels (outside any LazyRow)
            val activeTvChannel = tvState.activePlayerChannel
            if (activeTvChannel != null && uiState.activePlayback == null) {
                PlayerScreen(
                    channel = activeTvChannel,
                    streamUrl = tvState.activeStreamUrl,
                    isResolvingStream = tvState.isResolvingStream,
                    errorMessage = tvState.playerError,
                    headers = tvVm.playerHeaders(),
                    onChannelStep = tvVm::switchChannelByOffset,
                    onRetry = tvVm::retryActiveStream,
                    onClose = tvVm::closePlayer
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

            // Xtream Codes Login Overlay (credentials entered securely by user, stored encrypted on-device)
            if (uiState.showConnectOverlay) {
                XtreamLoginOverlay(
                    authState = uiState.authState,
                    initialServerUrl = uiState.savedServerUrlHint,
                    initialUsername = uiState.savedUsernameHint,
                    onConnect = { serverUrl, username, password ->
                        viewModel.connect(
                            serverUrl = serverUrl,
                            username = username,
                            password = password,
                            openFromOverlay = true,
                            providerLabel = "Xtream Codes",
                            autoLoginOnStartup = true
                        )
                    },
                    onDismiss = viewModel::closeConnectOverlay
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
