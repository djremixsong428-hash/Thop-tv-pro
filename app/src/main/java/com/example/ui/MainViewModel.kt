package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.model.AccountInfo
import com.example.data.model.Category
import com.example.data.model.ContentType
import com.example.data.model.EpgProgram
import com.example.data.model.EpisodeItem
import com.example.data.model.HeroBannerItem
import com.example.data.model.LibraryItem
import com.example.data.model.LiveChannel
import com.example.data.model.LiveStreamFormat
import com.example.data.model.MovieDetails
import com.example.data.model.MovieItem
import com.example.data.model.PlayableMedia
import com.example.data.model.SeriesDetails
import com.example.data.model.SeriesItem
import com.example.data.model.TopNavTab
import com.example.data.model.XtreamCredentials
import com.example.data.model.AuthorizedMovieItem
import com.example.data.model.AuthorizedMoviesFeedState
import com.example.data.model.AuthorizedMoviesUiState
import com.example.data.model.ZdkCatalogLoadState
import com.example.data.model.ZdkEpisode
import com.example.data.model.ZdkSerial
import com.example.data.model.ZdkSerialsUiState
import com.example.data.local.AppPreferences
import com.example.data.model.StalkerConfig
import com.example.data.remote.AuthorizedMoviesFeedRepository
import com.example.data.remote.ImportedSerialsRepository
import com.example.data.remote.M3uPlaylistParser
import com.example.data.remote.M3uPlaylistRepository
import com.example.data.remote.StalkerPortalRepository
import com.example.data.remote.ZdkSerialsRepository
import com.example.data.security.CredentialStore
import com.example.data.repository.CatalogSection
import com.example.data.repository.CatalogSnapshot
import com.example.data.repository.XtreamRepository
import com.example.data.update.AppUpdateInfo
import com.example.data.update.AppUpdateManager
import com.example.data.update.UpdateCheckState
import com.example.ui.screens.SerialChannelCatalog
import com.example.ui.screens.SerialChannelGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AuthUiState {
    data object Checking : AuthUiState
    data class Guest(val errorMessage: String? = null) : AuthUiState
    data object Connecting : AuthUiState
    data class Authenticated(val account: AccountInfo) : AuthUiState
}

sealed interface CatalogUiState {
    data object Idle : CatalogUiState
    data object Loading : CatalogUiState
    data class Ready(val snapshot: CatalogSnapshot) : CatalogUiState
    data class Error(val message: String) : CatalogUiState
}

sealed interface DetailUiState<out T> {
    data object Idle : DetailUiState<Nothing>
    data object Loading : DetailUiState<Nothing>
    data class Loaded<T>(val data: T) : DetailUiState<T>
    data class Error(val message: String) : DetailUiState<Nothing>
}

data class TvAppUiState(
    val authState: AuthUiState = AuthUiState.Guest(),
    val catalogState: CatalogUiState = CatalogUiState.Idle,
    val selectedTab: TopNavTab = TopNavTab.FOR_YOU,
    val selectedLiveCategoryId: String? = null,
    val selectedMovieCategoryId: String? = null,
    val selectedSeriesCategoryId: String? = null,
    val selectedSerialChannelId: String? = null,
    val searchQuery: String = "",
    val searchFilter: ContentType? = null,
    val heroItems: List<HeroBannerItem> = emptyList(),
    val serialChannelGroups: List<SerialChannelGroup> = emptyList(),
    val tmkocSeries: List<SeriesItem> = emptyList(),
    val sabLiveChannels: List<LiveChannel> = emptyList(),
    val selectedMovie: MovieItem? = null,
    val movieDetailsState: DetailUiState<MovieDetails> = DetailUiState.Idle,
    val selectedSeries: SeriesItem? = null,
    val seriesDetailsState: DetailUiState<SeriesDetails> = DetailUiState.Idle,
    val selectedCatchUpChannel: LiveChannel? = null,
    val epgState: DetailUiState<List<EpgProgram>> = DetailUiState.Idle,
    val activePlayback: PlayableMedia? = null,
    val activeChannelQueue: List<LiveChannel> = emptyList(),
    val activeEpisodeQueue: List<EpisodeItem> = emptyList(),
    val activeSeriesName: String = "",
    val activeSeriesId: String = "",
    val activeProviderLabel: String = "Xtream Codes",
    val isStarshareConfigured: Boolean = false,
    val hasSavedCredentials: Boolean = false,
    val autoLoginEnabled: Boolean = true,
    val savedServerUrlHint: String = "",
    val savedUsernameHint: String = "",
    val isSyncingInBackground: Boolean = false,
    val isLoadingMovies: Boolean = false,
    val isLoadingSeries: Boolean = false,
    val sectionErrorMovies: String? = null,
    val sectionErrorSeries: String? = null,
    val showConnectOverlay: Boolean = false,
    val statusBannerMessage: String? = null,
    val updateState: UpdateCheckState = UpdateCheckState.Idle,
    val showUpdateDialog: Boolean = false,
    val installPermissionHint: Boolean = false,
    val updateFeedUrl: String = "",
    val connectedGitHubRepo: String = "",
    val m3uPlaylistUrl: String = AppPreferences.DEFAULT_M3U_PLAYLIST_URL,
    val m3uChannels: List<LiveChannel> = emptyList(),
    val m3uCategories: List<Category> = emptyList(),
    val m3uEpgUrl: String? = null,
    val isLoadingM3u: Boolean = false,
    val m3uErrorMessage: String? = null,
    val stalkerPortalUrl: String = "",
    val stalkerMacAddress: String = "",
    val stalkerChannels: List<LiveChannel> = emptyList(),
    val stalkerCategories: List<Category> = emptyList(),
    val isLoadingStalker: Boolean = false,
    val stalkerErrorMessage: String? = null
)

class MainViewModel(
    private val repository: XtreamRepository,
    private val appUpdateManager: AppUpdateManager? = null,
    private val appPreferences: AppPreferences? = null,
    private val zdkSerialsRepository: ZdkSerialsRepository? = null,
    private val authorizedMoviesFeedRepository: AuthorizedMoviesFeedRepository? = null,
    private val importedSerialsRepository: ImportedSerialsRepository? = null,
    private val m3uPlaylistRepository: M3uPlaylistRepository? = null,
    private val stalkerPortalRepository: StalkerPortalRepository? = null,
    private val credentialStore: CredentialStore? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(TvAppUiState())
    val uiState: StateFlow<TvAppUiState> = _uiState.asStateFlow()

    private val _zdkUiState = MutableStateFlow(ZdkSerialsUiState())
    val zdkUiState: StateFlow<ZdkSerialsUiState> = _zdkUiState.asStateFlow()

    private val _authorizedMoviesUiState = MutableStateFlow(AuthorizedMoviesUiState())
    val authorizedMoviesUiState: StateFlow<AuthorizedMoviesUiState> = _authorizedMoviesUiState.asStateFlow()

    val favorites: StateFlow<List<LibraryItem>> = repository.favorites.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val favoriteKeys: StateFlow<Set<String>> = repository.favoriteKeys.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptySet()
    )

    val continueWatching: StateFlow<List<LibraryItem>> = repository.continueWatching.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val recentHistory: StateFlow<List<LibraryItem>> = repository.recentHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val liveStreamFormat: StateFlow<LiveStreamFormat> = repository.liveStreamFormat.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LiveStreamFormat.HLS
    )

    val autoPlayNextEpisode: StateFlow<Boolean> = repository.autoPlayNextEpisode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    val autoSyncIntervalHours: StateFlow<Int> = (
        appPreferences?.autoSyncIntervalHours
            ?: kotlinx.coroutines.flow.flowOf(AppPreferences.DEFAULT_SYNC_INTERVAL_HOURS)
        ).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppPreferences.DEFAULT_SYNC_INTERVAL_HOURS
        )

    val customSerialWebsiteName: StateFlow<String> = (
        appPreferences?.customSerialWebsiteName
            ?: kotlinx.coroutines.flow.flowOf("")
        ).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ""
        )

    val customSerialWebsiteUrl: StateFlow<String> = (
        appPreferences?.customSerialWebsiteUrl
            ?: kotlinx.coroutines.flow.flowOf("")
        ).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ""
        )

    val preferredPlayerId: StateFlow<String> = (
        appPreferences?.preferredPlayerId
            ?: kotlinx.coroutines.flow.flowOf("internal")
        ).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = "internal"
        )

    fun setPreferredPlayerId(playerId: String) {
        viewModelScope.launch {
            appPreferences?.setPreferredPlayerId(playerId)
        }
    }

    private var activeCredentials: XtreamCredentials? = null
    private var activeStalkerConfig: StalkerConfig? = null
    private var authJob: Job? = null
    private var catalogJob: Job? = null
    private var m3uLoadJob: Job? = null
    private var stalkerLoadJob: Job? = null
    private val sectionJobs: MutableMap<CatalogSection, Job> = mutableMapOf()
    private val loadedSections: MutableSet<CatalogSection> = mutableSetOf()
    private var updateLoopJob: Job? = null
    private var lastAutoUpdateCheckMs: Long = 0L
    private var lastCatalogSyncAttemptMs: Long = 0L
    private var isAppInForeground: Boolean = true

    init {
        restoreSession()
        initAutoUpdateCheck()
        observeImportedSerials()
        initM3uPlaylist()
        initStalkerPortal()
    }

    private fun stalkerConfigFromSecrets(): StalkerConfig? {
        val rawUrl = BuildConfig.STALKER_PORTAL_URL.trim()
        val rawMac = BuildConfig.STALKER_MAC_ADDRESS.trim()
        if (rawUrl.isEmpty() || rawMac.isEmpty()) return null
        if (rawUrl == "MY_STALKER_PORTAL_URL" || rawMac == "MY_STALKER_MAC_ADDRESS") {
            return null
        }
        val normalizedUrl = StalkerPortalRepository.normalizePortalUrl(rawUrl) ?: return null
        val normalizedMac = StalkerPortalRepository.normalizeMacAddress(rawMac) ?: return null
        return StalkerConfig(portalUrl = normalizedUrl, macAddress = normalizedMac)
    }

    private fun initStalkerPortal() {
        val repo = stalkerPortalRepository ?: return
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { credentialStore?.getStalkerConfig() }
                ?: stalkerConfigFromSecrets()
                ?: return@launch
            activeStalkerConfig = saved
            _uiState.update {
                it.copy(
                    stalkerPortalUrl = saved.portalUrl,
                    stalkerMacAddress = saved.macAddress
                )
            }
            val cached = repo.loadCached(saved)
            if (cached != null) {
                _uiState.update {
                    it.copy(
                        stalkerChannels = cached.channels,
                        stalkerCategories = cached.categories,
                        stalkerErrorMessage = null
                    )
                }
            }
            delay(800L)
            refreshStalkerInternal(saved, forceRefresh = false, showLoading = cached == null)
        }
    }

    fun connectStalkerPortal(rawPortalUrl: String, rawMacAddress: String) {
        val normalizedUrl = StalkerPortalRepository.validatePortalUrl(rawPortalUrl)
            .getOrElse { err ->
                _uiState.update {
                    it.copy(stalkerErrorMessage = err.message ?: "Enter a valid http:// or https:// Stalker Portal URL.")
                }
                return
            }
        val normalizedMac = StalkerPortalRepository.validateMacAddress(rawMacAddress)
            .getOrElse { err ->
                _uiState.update {
                    it.copy(stalkerErrorMessage = err.message ?: "Enter a valid MAC address (format AA:BB:CC:DD:EE:FF).")
                }
                return
            }
        val config = StalkerConfig(portalUrl = normalizedUrl, macAddress = normalizedMac)
        activeStalkerConfig = config
        _uiState.update {
            it.copy(
                stalkerPortalUrl = normalizedUrl,
                stalkerMacAddress = normalizedMac,
                stalkerErrorMessage = null
            )
        }
        refreshStalkerInternal(config, forceRefresh = true, showLoading = true, persistOnSuccess = true)
    }

    fun refreshStalkerPortal() {
        val config = activeStalkerConfig ?: return
        refreshStalkerInternal(config, forceRefresh = true, showLoading = true, persistOnSuccess = true)
    }

    private fun refreshStalkerInternal(
        config: StalkerConfig,
        forceRefresh: Boolean,
        showLoading: Boolean,
        persistOnSuccess: Boolean = false
    ) {
        val repo = stalkerPortalRepository ?: return
        stalkerLoadJob?.cancel()
        stalkerLoadJob = viewModelScope.launch {
            if (showLoading) {
                _uiState.update { it.copy(isLoadingStalker = true, stalkerErrorMessage = null) }
            }
            repo.connectAndLoadCatalog(config, forceRefresh = forceRefresh)
                .onSuccess { catalog ->
                    if (persistOnSuccess) {
                        withContext(Dispatchers.IO) { credentialStore?.saveStalkerConfig(config) }
                    }
                    _uiState.update {
                        it.copy(
                            stalkerPortalUrl = config.portalUrl,
                            stalkerMacAddress = config.macAddress,
                            stalkerChannels = catalog.channels,
                            stalkerCategories = catalog.categories,
                            isLoadingStalker = false,
                            stalkerErrorMessage = null,
                            statusBannerMessage = if (showLoading) {
                                "Loaded ${catalog.channels.size} live channels from Stalker Portal."
                            } else {
                                it.statusBannerMessage
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingStalker = false,
                            stalkerErrorMessage = err.message ?: "Unable to connect to Stalker Portal."
                        )
                    }
                }
        }
    }

    fun clearStalkerPortal() {
        stalkerLoadJob?.cancel()
        activeStalkerConfig = null
        viewModelScope.launch {
            withContext(Dispatchers.IO) { credentialStore?.clearStalkerConfig() }
            stalkerPortalRepository?.clear()
            _uiState.update {
                it.copy(
                    stalkerPortalUrl = "",
                    stalkerMacAddress = "",
                    stalkerChannels = emptyList(),
                    stalkerCategories = emptyList(),
                    isLoadingStalker = false,
                    stalkerErrorMessage = null,
                    statusBannerMessage = "Stalker Portal disconnected."
                )
            }
        }
    }

    private fun initM3uPlaylist() {
        val m3uRepo = m3uPlaylistRepository ?: return
        viewModelScope.launch {
            val savedUrl = withContext(Dispatchers.IO) {
                appPreferences?.m3uPlaylistUrl?.first() ?: AppPreferences.DEFAULT_M3U_PLAYLIST_URL
            }
            _uiState.update { it.copy(m3uPlaylistUrl = savedUrl) }
            if (savedUrl.isBlank()) return@launch

            val cached = m3uRepo.loadCached(savedUrl)
            if (cached != null) {
                _uiState.update {
                    it.copy(
                        m3uChannels = cached.channels,
                        m3uCategories = cached.categories,
                        m3uEpgUrl = cached.epgUrl,
                        m3uErrorMessage = null
                    )
                }
            }
            // Refresh asynchronously after initial frame so startup remains instant
            delay(600L)
            refreshM3uPlaylistInternal(url = savedUrl, forceRefresh = false, showLoading = cached == null)
        }
    }

    fun saveM3uPlaylistUrl(rawUrl: String) {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            clearM3uPlaylist()
            return
        }
        val normalized = M3uPlaylistParser.normalizePlaylistUrl(trimmed)
        if (normalized == null) {
            _uiState.update {
                it.copy(m3uErrorMessage = "Enter a valid http:// or https:// M3U playlist URL.")
            }
            return
        }
        viewModelScope.launch {
            appPreferences?.setM3uPlaylistUrl(normalized)
            _uiState.update {
                it.copy(
                    m3uPlaylistUrl = normalized,
                    m3uErrorMessage = null
                )
            }
            refreshM3uPlaylistInternal(url = normalized, forceRefresh = true, showLoading = true)
        }
    }

    fun refreshM3uPlaylist(forceRefresh: Boolean = true) {
        val url = _uiState.value.m3uPlaylistUrl.trim()
        if (url.isEmpty()) return
        refreshM3uPlaylistInternal(url = url, forceRefresh = forceRefresh, showLoading = true)
    }

    private fun refreshM3uPlaylistInternal(
        url: String,
        forceRefresh: Boolean,
        showLoading: Boolean
    ) {
        val m3uRepo = m3uPlaylistRepository ?: return
        m3uLoadJob?.cancel()
        m3uLoadJob = viewModelScope.launch {
            if (showLoading) {
                _uiState.update { it.copy(isLoadingM3u = true, m3uErrorMessage = null) }
            }
            val result = m3uRepo.fetchPlaylist(url, forceRefresh = forceRefresh)
            result.onSuccess { playlist ->
                _uiState.update {
                    it.copy(
                        m3uChannels = playlist.channels,
                        m3uCategories = playlist.categories,
                        m3uEpgUrl = playlist.epgUrl,
                        isLoadingM3u = false,
                        m3uErrorMessage = null,
                        statusBannerMessage = if (showLoading) {
                            "Loaded ${playlist.channels.size} live channels from M3U playlist."
                        } else {
                            it.statusBannerMessage
                        }
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoadingM3u = false,
                        m3uErrorMessage = error.message ?: "Unable to load M3U playlist."
                    )
                }
            }
        }
    }

    fun clearM3uPlaylist() {
        m3uLoadJob?.cancel()
        viewModelScope.launch {
            appPreferences?.setM3uPlaylistUrl("")
            m3uPlaylistRepository?.clearCache()
            _uiState.update {
                it.copy(
                    m3uPlaylistUrl = "",
                    m3uChannels = emptyList(),
                    m3uCategories = emptyList(),
                    m3uEpgUrl = null,
                    isLoadingM3u = false,
                    m3uErrorMessage = null,
                    statusBannerMessage = "M3U playlist cleared."
                )
            }
        }
    }

    private fun observeImportedSerials() {
        val repo = importedSerialsRepository ?: return
        viewModelScope.launch {
            repo.observeSerials()
                .flowOn(Dispatchers.IO)
                .collect { imported ->
                    _zdkUiState.update { state ->
                        val updatedSelected = state.selectedSerial?.let { sel ->
                            if (sel.isImported) imported.firstOrNull { it.id == sel.id } else sel
                        }
                        state.copy(
                            importedSerials = imported,
                            selectedSerial = updatedSelected
                        )
                    }
                }
        }
    }

    private fun initAutoUpdateCheck() {
        val manager = appUpdateManager ?: return
        viewModelScope.launch {
            // Defer startup update check so initial render & scrolling stay completely smooth
            delay(STARTUP_UPDATE_CHECK_DELAY_MS)
            if (!isAppInForeground) return@launch
            val savedUrl = appPreferences?.updateFeedUrl?.first().orEmpty()
            val effectiveUrl = savedUrl.ifBlank { manager.defaultFeedUrlFromSecrets() }
            val repoName = manager.extractGitHubRepoFullName(effectiveUrl).orEmpty()
            _uiState.update { it.copy(updateFeedUrl = effectiveUrl, connectedGitHubRepo = repoName) }
            if (effectiveUrl.isNotBlank()) {
                val persistedLastCheck = appPreferences?.lastUpdateCheckMs?.first() ?: 0L
                val intervalHours = appPreferences?.autoSyncIntervalHours?.first()
                    ?: AppPreferences.DEFAULT_SYNC_INTERVAL_HOURS
                lastAutoUpdateCheckMs = maxOf(lastAutoUpdateCheckMs, persistedLastCheck)
                if (!_uiState.value.isSyncingInBackground &&
                    AppPreferences.shouldRunAutoSync(System.currentTimeMillis(), lastAutoUpdateCheckMs, intervalHours)
                ) {
                    checkForAppUpdates(manual = false)
                }
            } else {
                _uiState.update { it.copy(updateState = UpdateCheckState.NotConfigured) }
            }
            if (isAppInForeground) {
                startPeriodicUpdateChecks()
            }
        }
    }

    private fun startPeriodicUpdateChecks() {
        updateLoopJob?.cancel()
        updateLoopJob = viewModelScope.launch {
            while (isActive) {
                delay(AUTO_UPDATE_POLL_INTERVAL_MS)
                checkForAppUpdatesIfDue()
            }
        }
    }

    fun onAppStarted() {
        isAppInForeground = true
        checkForAppUpdatesIfDue()
        if (updateLoopJob?.isActive != true) {
            startPeriodicUpdateChecks()
        }
    }

    fun onAppStopped() {
        isAppInForeground = false
        updateLoopJob?.cancel()
        updateLoopJob = null
    }

    fun checkForAppUpdatesOnResume() {
        onAppStarted()
    }

    private fun checkForAppUpdatesIfDue() {
        val currentState = _uiState.value.updateState
        if (currentState is UpdateCheckState.Checking ||
            currentState is UpdateCheckState.Downloading ||
            currentState is UpdateCheckState.ReadyToInstall ||
            _uiState.value.isSyncingInBackground
        ) return
        val manager = appUpdateManager ?: return
        viewModelScope.launch {
            val persistedLastCheck = appPreferences?.lastUpdateCheckMs?.first() ?: 0L
            val intervalHours = appPreferences?.autoSyncIntervalHours?.first()
                ?: AppPreferences.DEFAULT_SYNC_INTERVAL_HOURS
            val effectiveLastCheck = maxOf(lastAutoUpdateCheckMs, persistedLastCheck)
            lastAutoUpdateCheckMs = effectiveLastCheck
            if (!AppPreferences.shouldRunAutoSync(System.currentTimeMillis(), effectiveLastCheck, intervalHours)) {
                return@launch
            }
            if (_uiState.value.updateFeedUrl.isNotBlank()) {
                checkForAppUpdates(manual = false)
            } else {
                val savedUrl = appPreferences?.updateFeedUrl?.first().orEmpty()
                val effectiveUrl = savedUrl.ifBlank { manager.defaultFeedUrlFromSecrets() }
                if (effectiveUrl.isNotBlank()) {
                    _uiState.update {
                        it.copy(
                            updateFeedUrl = effectiveUrl,
                            connectedGitHubRepo = manager.extractGitHubRepoFullName(effectiveUrl).orEmpty()
                        )
                    }
                    checkForAppUpdates(manual = false)
                }
            }
        }
    }

    fun postPendingUpdateNotification() {
        val available = _uiState.value.updateState as? UpdateCheckState.Available ?: return
        appUpdateManager?.postUpdateNotification(available.info)
    }

    override fun onCleared() {
        updateLoopJob?.cancel()
        authJob?.cancel()
        catalogJob?.cancel()
        sectionJobs.values.forEach { it.cancel() }
        sectionJobs.clear()
        super.onCleared()
    }

    fun saveUpdateFeedUrlAndCheck(url: String) {
        val manager = appUpdateManager ?: return
        val rawClean = manager.normalizeUserRepoInput(url)
        viewModelScope.launch {
            if (rawClean.isNotEmpty() && !manager.isValidHttpsUrl(rawClean)) {
                _uiState.update {
                    it.copy(
                        updateState = UpdateCheckState.Error("Enter OWNER/REPO or a public HTTPS GitHub URL (e.g., https://github.com/OWNER/REPO).")
                    )
                }
                return@launch
            }
            val normalized = if (rawClean.isEmpty()) "" else manager.normalizeFeedUrl(rawClean)
            if (rawClean.isNotEmpty() && normalized.isEmpty()) {
                _uiState.update {
                    it.copy(
                        updateState = UpdateCheckState.Error("Enter a complete GitHub repository URL including owner and repo name (e.g., https://github.com/OWNER/REPO).")
                    )
                }
                return@launch
            }
            appPreferences?.setUpdateFeedUrl(normalized)
            val repoName = manager.extractGitHubRepoFullName(normalized).orEmpty()
            _uiState.update {
                it.copy(
                    updateFeedUrl = normalized,
                    connectedGitHubRepo = repoName
                )
            }
            if (normalized.isBlank()) {
                val fallback = manager.defaultFeedUrlFromSecrets()
                _uiState.update {
                    it.copy(
                        updateFeedUrl = fallback,
                        connectedGitHubRepo = manager.extractGitHubRepoFullName(fallback).orEmpty(),
                        updateState = if (fallback.isBlank()) UpdateCheckState.NotConfigured else UpdateCheckState.Idle,
                        statusBannerMessage = "GitHub repository disconnected."
                    )
                }
                if (fallback.isNotBlank()) checkForAppUpdates(manual = true)
            } else {
                checkForAppUpdates(manual = true)
            }
        }
    }

    fun disconnectGitHubRepo() {
        saveUpdateFeedUrlAndCheck("")
    }

    fun openReleaseExternalUrl(url: String, hostContext: Context? = null) {
        val manager = appUpdateManager ?: return
        val opened = if (hostContext != null) {
            manager.openExternalUpdateUrl(url, hostContext)
        } else {
            manager.openExternalUpdateUrl(url)
        }
        if (!opened) {
            _uiState.update {
                it.copy(statusBannerMessage = "No browser found to open this HTTPS link on this device.")
            }
        }
    }

    fun copyApkDownloadLink(url: String) {
        val manager = appUpdateManager ?: return
        val copied = manager.copyUrlToClipboard(url, "Thop TV APK Download Link")
        _uiState.update {
            it.copy(
                statusBannerMessage = if (copied) {
                    "Verified APK download link copied to clipboard."
                } else {
                    "Could not copy link. Only verified HTTPS links can be copied."
                }
            )
        }
    }

    fun openGitHubSettings() {
        selectTab(TopNavTab.SETTINGS)
    }

    fun downloadLatestApk(hostContext: Context? = null) {
        val manager = appUpdateManager ?: return
        when (val current = _uiState.value.updateState) {
            is UpdateCheckState.ReadyToInstall -> {
                _uiState.update { it.copy(showUpdateDialog = true) }
                installReadyUpdate(current, hostContext)
            }
            is UpdateCheckState.Available -> {
                _uiState.update { it.copy(showUpdateDialog = true) }
                startUpdateNow(current.info, hostContext)
            }
            is UpdateCheckState.UpToDate -> {
                val release = current.latestRelease
                if (release != null && manager.isValidHttpsUrl(release.downloadUrl)) {
                    _uiState.update { it.copy(showUpdateDialog = true) }
                    startUpdateNow(release, hostContext)
                } else {
                    _uiState.update {
                        it.copy(
                            statusBannerMessage = "No verified APK download asset is available from the connected release yet."
                        )
                    }
                }
            }
            is UpdateCheckState.Downloading -> {
                _uiState.update { it.copy(showUpdateDialog = true) }
            }
            else -> {
                viewModelScope.launch {
                    val configuredUrl = _uiState.value.updateFeedUrl.ifBlank {
                        appPreferences?.updateFeedUrl?.first().orEmpty()
                            .ifBlank { manager.defaultFeedUrlFromSecrets() }
                    }
                    if (configuredUrl.isBlank()) {
                        _uiState.update {
                            it.copy(
                                updateState = UpdateCheckState.NotConfigured,
                                statusBannerMessage = "Connect your GitHub repository in Settings → GitHub Integration to download real Release APKs."
                            )
                        }
                        return@launch
                    }
                    _uiState.update {
                        it.copy(
                            updateFeedUrl = configuredUrl,
                            connectedGitHubRepo = manager.extractGitHubRepoFullName(configuredUrl).orEmpty(),
                            updateState = UpdateCheckState.Checking,
                            installPermissionHint = false
                        )
                    }
                    val result = manager.checkForUpdate(configuredUrl)
                    _uiState.update { it.copy(updateState = result) }
                    when (result) {
                        is UpdateCheckState.Available -> {
                            _uiState.update { it.copy(showUpdateDialog = true) }
                            startUpdateNow(result.info, hostContext)
                        }
                        is UpdateCheckState.UpToDate -> {
                            val release = result.latestRelease
                            if (release != null && manager.isValidHttpsUrl(release.downloadUrl)) {
                                _uiState.update { it.copy(showUpdateDialog = true) }
                                startUpdateNow(release, hostContext)
                            } else {
                                _uiState.update {
                                    it.copy(statusBannerMessage = "No verified APK asset was returned by the latest release.")
                                }
                            }
                        }
                        is UpdateCheckState.Error -> {
                            _uiState.update { it.copy(statusBannerMessage = result.message) }
                        }
                        else -> Unit
                    }
                }
            }
        }
    }

    fun checkForAppUpdates(manual: Boolean = true) {
        val manager = appUpdateManager ?: return
        viewModelScope.launch {
            val url = _uiState.value.updateFeedUrl.ifBlank {
                appPreferences?.updateFeedUrl?.first().orEmpty()
                    .ifBlank { manager.defaultFeedUrlFromSecrets() }
            }
            if (url.isBlank()) {
                _uiState.update {
                    it.copy(
                        updateState = UpdateCheckState.NotConfigured,
                        statusBannerMessage = if (manual) "Add an HTTPS update JSON URL in App Updates first." else null
                    )
                }
                return@launch
            }
            if (!manual && _uiState.value.isSyncingInBackground) return@launch
            val now = System.currentTimeMillis()
            lastAutoUpdateCheckMs = now
            appPreferences?.setLastUpdateCheckMs(now)
            _uiState.update { it.copy(updateState = UpdateCheckState.Checking, installPermissionHint = false) }
            val result = manager.checkForUpdate(url)
            val dismissedCode = appPreferences?.dismissedUpdateVersionCode?.first() ?: 0
            val shouldOpenDialog = result is UpdateCheckState.Available &&
                (manual || result.info.isMandatory || result.info.versionCode > dismissedCode)

            _uiState.update {
                it.copy(
                    updateState = result,
                    showUpdateDialog = shouldOpenDialog || it.showUpdateDialog
                )
            }
            if (result is UpdateCheckState.Available) {
                manager.postUpdateNotification(result.info)
            }
        }
    }

    fun openUpdateDialog() {
        _uiState.update { it.copy(showUpdateDialog = true, installPermissionHint = false) }
    }

    fun dismissUpdateDialog() {
        val info = when (val s = _uiState.value.updateState) {
            is UpdateCheckState.Available -> s.info
            is UpdateCheckState.Error -> s.info
            is UpdateCheckState.ReadyToInstall -> s.info
            else -> null
        }
        if (info?.isMandatory == true) return
        viewModelScope.launch {
            if (info != null) {
                appPreferences?.setDismissedUpdateVersionCode(info.versionCode)
            }
            _uiState.update { it.copy(showUpdateDialog = false, installPermissionHint = false) }
        }
    }

    fun startUpdateNow(info: AppUpdateInfo, hostContext: Context? = null) {
        val manager = appUpdateManager ?: return
        if (!info.isDirectApk) {
            val opened = if (hostContext != null) {
                manager.openExternalUpdateUrl(info.downloadUrl, hostContext)
            } else {
                manager.openExternalUpdateUrl(info.downloadUrl)
            }
            if (!opened) {
                _uiState.update {
                    it.copy(
                        updateState = UpdateCheckState.Error(
                            "No browser found to open this link on your TV. Use a direct HTTPS .apk link in your update JSON.",
                            info
                        )
                    )
                }
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    updateState = UpdateCheckState.Downloading(info, 0, 0L, info.fileSizeBytes),
                    installPermissionHint = false
                )
            }
            manager.downloadAndVerifyApk(info) { percent, downloadedBytes, totalBytes ->
                _uiState.update { state ->
                    if (state.updateState is UpdateCheckState.Downloading) {
                        state.copy(
                            updateState = UpdateCheckState.Downloading(
                                info = info,
                                progressPercent = percent,
                                downloadedBytes = downloadedBytes,
                                totalBytes = totalBytes
                            )
                        )
                    } else state
                }
            }.onSuccess { apkFile ->
                val ready = UpdateCheckState.ReadyToInstall(info, apkFile)
                _uiState.update { it.copy(updateState = ready) }
                installReadyUpdate(ready, hostContext)
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        updateState = UpdateCheckState.Error(
                            error.message ?: "Download failed. Please check your connection and try again.",
                            info
                        )
                    )
                }
            }
        }
    }

    fun installReadyUpdate(ready: UpdateCheckState.ReadyToInstall, hostContext: Context? = null) {
        val manager = appUpdateManager ?: return
        manager.validateApkFile(ready.apkFile)?.let { validationError ->
            _uiState.update {
                it.copy(
                    installPermissionHint = false,
                    updateState = UpdateCheckState.Error(validationError, ready.info)
                )
            }
            return
        }
        if (!manager.canRequestPackageInstalls()) {
            _uiState.update { it.copy(installPermissionHint = true) }
            val opened = if (hostContext != null) {
                manager.openInstallPermissionSettings(hostContext)
            } else {
                manager.openInstallPermissionSettings()
            }
            if (!opened) {
                _uiState.update {
                    it.copy(
                        updateState = UpdateCheckState.Error(
                            "Open Settings → My Fire TV → Developer Options → Install unknown apps → turn ON for Thop TV, then tap Install Update.",
                            ready.info
                        )
                    )
                }
            }
            return
        }
        _uiState.update { it.copy(installPermissionHint = false) }
        val launched = if (hostContext != null) {
            manager.launchApkInstaller(ready.apkFile, hostContext)
        } else {
            manager.launchApkInstaller(ready.apkFile)
        }
        if (!launched) {
            _uiState.update {
                it.copy(
                    updateState = UpdateCheckState.Error(
                        "Unable to open the installer on this device. Enable Install unknown apps for Thop TV and try again.",
                        ready.info
                    )
                )
            }
        }
    }

    private fun starshareCredentialsFromSecrets(): XtreamCredentials? {
        val url = BuildConfig.STARSHARE_SERVER_URL.trim()
        val user = BuildConfig.STARSHARE_USERNAME.trim()
        val pass = BuildConfig.STARSHARE_PASSWORD
        if (url.isEmpty() || user.isEmpty() || pass.isEmpty()) return null
        if (url == "MY_STARSHARE_SERVER_URL" || user == "MY_STARSHARE_USERNAME" || pass == "MY_STARSHARE_PASSWORD") {
            return null
        }
        return XtreamCredentials(serverUrl = url, username = user, password = pass)
    }

    private fun restoreSession() {
        authJob?.cancel()
        authJob = viewModelScope.launch {
            val starshareCreds = starshareCredentialsFromSecrets()
            val saved = withContext(Dispatchers.IO) { repository.getSavedCredentials() }
            val autoLogin = appPreferences?.autoLoginEnabled?.first() ?: true
            val serverHint = saved?.serverUrl
                ?: appPreferences?.lastSavedServerUrl?.first().orEmpty().ifBlank {
                    starshareCreds?.serverUrl.orEmpty()
                }
            val userHint = saved?.username
                ?: appPreferences?.lastSavedUsername?.first().orEmpty().ifBlank {
                    starshareCreds?.username.orEmpty()
                }

            _uiState.update {
                it.copy(
                    isStarshareConfigured = starshareCreds != null,
                    hasSavedCredentials = saved != null,
                    autoLoginEnabled = autoLogin,
                    savedServerUrlHint = serverHint,
                    savedUsernameHint = userHint
                )
            }

            val targetCreds = saved ?: starshareCreds
            if (!autoLogin || targetCreds == null) {
                return@launch
            }

            val label = if (starshareCreds != null &&
                targetCreds.serverUrl.equals(starshareCreds.serverUrl.trimEnd('/'), ignoreCase = true)
            ) "Starshare" else "Xtream Codes"

            // Cache-first instant startup: read Room/local cache off the main thread with zero network blocking
            val cached = repository.loadCachedCatalog()
            val hasCachedContent = cached != null && (
                cached.liveChannels.isNotEmpty() ||
                    cached.movies.isNotEmpty() ||
                    cached.series.isNotEmpty()
                )
            activeCredentials = targetCreds

            val placeholderAccount = AccountInfo(
                username = targetCreds.username,
                status = "Active",
                expDateFormatted = "—",
                activeConnections = "—",
                maxConnections = "—",
                isTrial = false,
                serverUrl = targetCreds.serverUrl,
                timezone = "",
                allowedFormats = emptyList()
            )

            if (hasCachedContent && cached != null) {
                if (cached.liveChannels.isNotEmpty()) loadedSections.add(CatalogSection.LIVE)
                if (cached.movies.isNotEmpty()) loadedSections.add(CatalogSection.MOVIES)
                if (cached.series.isNotEmpty()) loadedSections.add(CatalogSection.SERIES)

                val mergedCached = com.example.data.local.BuiltInChannels.mergeIntoSnapshot(cached)
                val derived = withContext(Dispatchers.Default) { buildDerivedCatalogData(mergedCached) }
                val firstCatchUp = mergedCached.liveChannels.firstOrNull { it.tvArchive }
                    ?: mergedCached.liveChannels.firstOrNull()
                _uiState.update {
                    it.copy(
                        authState = AuthUiState.Authenticated(placeholderAccount),
                        catalogState = CatalogUiState.Ready(mergedCached),
                        heroItems = derived.heroItems,
                        serialChannelGroups = derived.serialChannelGroups,
                        tmkocSeries = derived.tmkocSeries,
                        sabLiveChannels = derived.sabLiveChannels,
                        selectedCatchUpChannel = it.selectedCatchUpChannel ?: firstCatchUp,
                        activeProviderLabel = label,
                        showConnectOverlay = false,
                        isSyncingInBackground = false
                    )
                }

                // Silent background session verification after UI settles — NO full catalog dump on startup!
                val now = System.currentTimeMillis()
                val cacheAgeMs = withContext(Dispatchers.IO) { repository.cachedCatalogAgeMs() }
                val cacheModifiedMs = cacheAgeMs?.let { now - it } ?: 0L
                val persistedSyncMs = appPreferences?.lastCatalogSyncMs?.first() ?: 0L
                val intervalHours = appPreferences?.autoSyncIntervalHours?.first()
                    ?: AppPreferences.DEFAULT_SYNC_INTERVAL_HOURS
                val effectiveLastSyncMs = maxOf(persistedSyncMs, cacheModifiedMs)
                if (!AppPreferences.shouldRunAutoSync(now, effectiveLastSyncMs, intervalHours)) {
                    return@launch
                }
                delay(STARTUP_BACKGROUND_SYNC_DELAY_MS)
                if (!isAppInForeground) return@launch
                repository.authenticateAndSave(targetCreds).onSuccess { account ->
                    _uiState.update {
                        it.copy(
                            authState = AuthUiState.Authenticated(account),
                            activeProviderLabel = label,
                            hasSavedCredentials = true,
                            savedServerUrlHint = account.serverUrl,
                            savedUsernameHint = account.username
                        )
                    }
                    appPreferences?.setLastSavedLoginHints(account.serverUrl, account.username)
                }
                return@launch
            }

            // No cache yet: keep Home Screen visible immediately (no blocking splash, no full catalog startup fetch!)
            // Silently authenticate in the background so sections load lazily when opened by the user.
            delay(STARTUP_AUTH_DELAY_MS)
            if (!isAppInForeground) return@launch
            repository.authenticateAndSave(targetCreds).onSuccess { account ->
                val builtInSeed = com.example.data.local.BuiltInChannels.mergeIntoSnapshot(CatalogSnapshot())
                val derived = withContext(Dispatchers.Default) { buildDerivedCatalogData(builtInSeed) }
                _uiState.update {
                    it.copy(
                        authState = AuthUiState.Authenticated(account),
                        catalogState = if (it.catalogState is CatalogUiState.Ready) it.catalogState else CatalogUiState.Ready(builtInSeed),
                        heroItems = if (it.heroItems.isNotEmpty()) it.heroItems else derived.heroItems,
                        serialChannelGroups = if (it.serialChannelGroups.isNotEmpty()) it.serialChannelGroups else derived.serialChannelGroups,
                        tmkocSeries = derived.tmkocSeries,
                        sabLiveChannels = derived.sabLiveChannels,
                        activeProviderLabel = label,
                        hasSavedCredentials = true,
                        savedServerUrlHint = account.serverUrl,
                        savedUsernameHint = account.username,
                        showConnectOverlay = false
                    )
                }
                appPreferences?.setLastSavedLoginHints(account.serverUrl, account.username)
                // If user already switched to a content tab while auth completed, load ONLY that section
                ensureSectionLoadedForTab(_uiState.value.selectedTab)
            }
        }
    }

    fun setAutoLoginEnabled(enabled: Boolean) {
        viewModelScope.launch {
            appPreferences?.setAutoLoginEnabled(enabled)
            _uiState.update { it.copy(autoLoginEnabled = enabled) }
            if (enabled && _uiState.value.authState !is AuthUiState.Authenticated &&
                _uiState.value.authState !is AuthUiState.Connecting
            ) {
                val saved = withContext(Dispatchers.IO) { repository.getSavedCredentials() }
                val starshare = starshareCredentialsFromSecrets()
                val target = saved ?: starshare
                if (target != null) {
                    val label = if (starshare != null &&
                        target.serverUrl.equals(starshare.serverUrl.trimEnd('/'), ignoreCase = true)
                    ) "Starshare" else "Xtream Codes"
                    connect(
                        serverUrl = target.serverUrl,
                        username = target.username,
                        password = target.password,
                        openFromOverlay = false,
                        providerLabel = label,
                        autoLoginOnStartup = true
                    )
                } else {
                    _uiState.update {
                        it.copy(statusBannerMessage = "Auto-Login enabled. Enter provider details once to sign in automatically.")
                    }
                }
            } else {
                _uiState.update {
                    it.copy(
                        statusBannerMessage = if (enabled) {
                            "Auto-Login on startup enabled."
                        } else {
                            "Auto-Login on startup paused."
                        }
                    )
                }
            }
        }
    }

    fun autoLoginNow() {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { repository.getSavedCredentials() }
            val starshare = starshareCredentialsFromSecrets()
            val target = saved ?: starshare
            if (target != null) {
                val label = if (starshare != null &&
                    target.serverUrl.equals(starshare.serverUrl.trimEnd('/'), ignoreCase = true)
                ) "Starshare" else "Xtream Codes"
                connect(
                    serverUrl = target.serverUrl,
                    username = target.username,
                    password = target.password,
                    openFromOverlay = false,
                    providerLabel = label,
                    autoLoginOnStartup = true
                )
            } else {
                openConnectOverlay()
            }
        }
    }

    fun connectStarshare() {
        val creds = starshareCredentialsFromSecrets()
        if (creds != null) {
            connect(
                serverUrl = creds.serverUrl,
                username = creds.username,
                password = creds.password,
                openFromOverlay = false,
                providerLabel = "Starshare",
                autoLoginOnStartup = true
            )
        } else {
            _uiState.update {
                it.copy(
                    activeProviderLabel = "Starshare",
                    showConnectOverlay = true
                )
            }
        }
    }

    fun openConnectOverlay() {
        _uiState.update { it.copy(showConnectOverlay = true) }
    }

    fun closeConnectOverlay() {
        _uiState.update {
            val cleanedAuth = if (it.authState is AuthUiState.Guest) {
                AuthUiState.Guest(errorMessage = null)
            } else it.authState
            it.copy(authState = cleanedAuth, showConnectOverlay = false)
        }
    }

    fun connect(
        serverUrl: String,
        username: String,
        password: String,
        openFromOverlay: Boolean = true,
        providerLabel: String = "Xtream Codes",
        autoLoginOnStartup: Boolean = true
    ) {
        if (serverUrl.isBlank() || username.isBlank() || password.isBlank()) {
            _uiState.update {
                it.copy(
                    authState = AuthUiState.Guest("Server URL, username, and password are required."),
                    showConnectOverlay = openFromOverlay
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(authState = AuthUiState.Connecting, statusBannerMessage = null) }
            val result = repository.authenticateAndSave(
                XtreamCredentials(serverUrl = serverUrl, username = username, password = password)
            )
            result.onSuccess { account ->
                appPreferences?.setAutoLoginEnabled(autoLoginOnStartup)
                appPreferences?.setLastSavedLoginHints(account.serverUrl, account.username)
                activeCredentials = XtreamCredentials(
                    serverUrl = account.serverUrl,
                    username = account.username,
                    password = password
                )
                _uiState.update {
                    it.copy(
                        authState = AuthUiState.Authenticated(account),
                        activeProviderLabel = providerLabel,
                        hasSavedCredentials = true,
                        autoLoginEnabled = autoLoginOnStartup,
                        savedServerUrlHint = account.serverUrl,
                        savedUsernameHint = account.username,
                        showConnectOverlay = false,
                        selectedTab = TopNavTab.FOR_YOU
                    )
                }
                refreshCatalog()
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        authState = AuthUiState.Guest(
                            error.message ?: "Unable to connect. Verify your server URL and credentials."
                        ),
                        showConnectOverlay = openFromOverlay
                    )
                }
            }
        }
    }

    fun refreshCatalog(force: Boolean = false) {
        val creds = activeCredentials ?: return
        if (!force && catalogJob?.isActive == true) return
        catalogJob?.cancel()
        catalogJob = viewModelScope.launch {
            // Instant stale-while-revalidate: show cached Hindi/Marathi catalog in milliseconds if available
            val existingSnapshot = (_uiState.value.catalogState as? CatalogUiState.Ready)?.snapshot
            val seedSnapshot = if (existingSnapshot != null) {
                existingSnapshot
            } else {
                val cached = repository.loadCachedCatalog()
                if (cached != null && (cached.liveChannels.isNotEmpty() || cached.movies.isNotEmpty() || cached.series.isNotEmpty())) {
                    val mergedCached = com.example.data.local.BuiltInChannels.mergeIntoSnapshot(cached)
                    val derived = withContext(Dispatchers.Default) { buildDerivedCatalogData(mergedCached) }
                    val firstCatchUp = mergedCached.liveChannels.firstOrNull { it.tvArchive }
                        ?: mergedCached.liveChannels.firstOrNull()
                    _uiState.update {
                        it.copy(
                            catalogState = CatalogUiState.Ready(mergedCached),
                            heroItems = derived.heroItems,
                            serialChannelGroups = derived.serialChannelGroups,
                            tmkocSeries = derived.tmkocSeries,
                            sabLiveChannels = derived.sabLiveChannels,
                            selectedCatchUpChannel = it.selectedCatchUpChannel ?: firstCatchUp,
                            isSyncingInBackground = true
                        )
                    }
                    mergedCached
                } else {
                    _uiState.update { it.copy(catalogState = CatalogUiState.Loading, isSyncingInBackground = false) }
                    null
                }
            }
            if (existingSnapshot != null) {
                if (!force) {
                    val now = System.currentTimeMillis()
                    val persistedSyncMs = appPreferences?.lastCatalogSyncMs?.first() ?: 0L
                    val intervalHours = appPreferences?.autoSyncIntervalHours?.first()
                        ?: AppPreferences.DEFAULT_SYNC_INTERVAL_HOURS
                    val effectiveLastSyncMs = maxOf(persistedSyncMs, lastCatalogSyncAttemptMs)
                    if (!AppPreferences.shouldRunAutoSync(now, effectiveLastSyncMs, intervalHours)) {
                        return@launch
                    }
                }
                _uiState.update { it.copy(isSyncingInBackground = true) }
            }

            try {
                // Avoid intermediate UI rebuilds when cached content is already on screen so browsing never lags
                val partialCallback: ((CatalogSnapshot) -> Unit)? = if (seedSnapshot == null) {
                    { partial ->
                        val mergedPartial = com.example.data.local.BuiltInChannels.mergeIntoSnapshot(partial)
                        val derived = buildDerivedCatalogData(mergedPartial)
                        val partialCatchUp = mergedPartial.liveChannels.firstOrNull { it.tvArchive }
                            ?: mergedPartial.liveChannels.firstOrNull()
                        _uiState.update { state ->
                            if (state.catalogState is CatalogUiState.Ready && !state.isSyncingInBackground) {
                                state
                            } else {
                                state.copy(
                                    catalogState = CatalogUiState.Ready(mergedPartial),
                                    heroItems = derived.heroItems,
                                    serialChannelGroups = derived.serialChannelGroups,
                                    tmkocSeries = derived.tmkocSeries,
                                    sabLiveChannels = derived.sabLiveChannels,
                                    selectedCatchUpChannel = state.selectedCatchUpChannel ?: partialCatchUp,
                                    isSyncingInBackground = true
                                )
                            }
                        }
                    }
                } else {
                    null
                }

                val result = withTimeoutOrNull(55_000L) {
                    repository.loadFullCatalog(
                        credentials = creds,
                        existingCatalog = seedSnapshot,
                        onPartialUpdate = partialCallback
                    )
                }

                if (result == null) {
                    lastCatalogSyncAttemptMs = System.currentTimeMillis()
                    // Hard sync timeout reached — keep whatever partial/cached content already loaded!
                    _uiState.update { state ->
                        if (state.catalogState is CatalogUiState.Ready) {
                            state.copy(isSyncingInBackground = false)
                        } else {
                            state.copy(
                                catalogState = CatalogUiState.Error("Sync timed out. Tap Retry to try again."),
                                isSyncingInBackground = false
                            )
                        }
                    }
                    return@launch
                }

                result
                    .onSuccess { snapshot ->
                        val finishedAt = System.currentTimeMillis()
                        lastCatalogSyncAttemptMs = finishedAt
                        appPreferences?.setLastCatalogSyncMs(finishedAt)
                        val mergedSnapshot = com.example.data.local.BuiltInChannels.mergeIntoSnapshot(snapshot)
                        if (seedSnapshot != null && !hasCatalogChanged(seedSnapshot, mergedSnapshot)) {
                            // Data unchanged — skip heavy recomputation & full-screen recomposition
                            _uiState.update { it.copy(isSyncingInBackground = false) }
                            return@onSuccess
                        }
                        val derived = withContext(Dispatchers.Default) { buildDerivedCatalogData(mergedSnapshot) }
                        val firstCatchUp = mergedSnapshot.liveChannels.firstOrNull { it.tvArchive }
                            ?: mergedSnapshot.liveChannels.firstOrNull()
                        val allowedLangFilters = setOf(
                            com.example.data.remote.HindiMarathiFilter.FILTER_HINDI,
                            com.example.data.remote.HindiMarathiFilter.FILTER_MARATHI
                        )
                        _uiState.update {
                            it.copy(
                                catalogState = CatalogUiState.Ready(mergedSnapshot),
                                heroItems = derived.heroItems,
                                serialChannelGroups = derived.serialChannelGroups,
                                tmkocSeries = derived.tmkocSeries,
                                sabLiveChannels = derived.sabLiveChannels,
                                selectedLiveCategoryId = it.selectedLiveCategoryId?.takeIf { id -> id in allowedLangFilters },
                                selectedMovieCategoryId = it.selectedMovieCategoryId?.takeIf { id -> id in allowedLangFilters },
                                selectedSeriesCategoryId = it.selectedSeriesCategoryId?.takeIf { id -> id in allowedLangFilters },
                                selectedCatchUpChannel = it.selectedCatchUpChannel ?: firstCatchUp,
                                isSyncingInBackground = false
                            )
                        }
                        if (firstCatchUp != null && _uiState.value.selectedTab == TopNavTab.CATCH_UP) {
                            loadEpgForChannel(firstCatchUp)
                        }
                    }
                    .onFailure { error ->
                        lastCatalogSyncAttemptMs = System.currentTimeMillis()
                        _uiState.update { state ->
                            if (state.catalogState is CatalogUiState.Ready) {
                                state.copy(isSyncingInBackground = false)
                            } else {
                                state.copy(
                                    catalogState = CatalogUiState.Error(
                                        error.message ?: "Unable to load catalog from provider."
                                    ),
                                    isSyncingInBackground = false
                                )
                            }
                        }
                    }
            } finally {
                _uiState.update { it.copy(isSyncingInBackground = false) }
            }
        }
    }

    private fun hasCatalogChanged(old: CatalogSnapshot, updated: CatalogSnapshot): Boolean {
        if (old.liveChannels.size != updated.liveChannels.size ||
            old.movies.size != updated.movies.size ||
            old.series.size != updated.series.size ||
            old.liveCategories.size != updated.liveCategories.size ||
            old.movieCategories.size != updated.movieCategories.size ||
            old.seriesCategories.size != updated.seriesCategories.size
        ) return true
        return old.liveChannels != updated.liveChannels ||
            old.movies != updated.movies ||
            old.series != updated.series
    }

    fun selectTab(tab: TopNavTab) {
        _uiState.update {
            it.copy(
                selectedTab = tab,
                selectedMovie = null,
                movieDetailsState = DetailUiState.Idle,
                selectedSeries = null,
                seriesDetailsState = DetailUiState.Idle
            )
        }
        ensureSectionLoadedForTab(tab)
        if (tab == TopNavTab.CATCH_UP) {
            val channel = _uiState.value.selectedCatchUpChannel
                ?: currentSnapshot()?.liveChannels?.firstOrNull { it.tvArchive }
                ?: currentSnapshot()?.liveChannels?.firstOrNull()
            if (channel != null) {
                loadEpgForChannel(channel)
            }
        }
        if (tab == TopNavTab.ZDK_SERIALS && _zdkUiState.value.loadState is ZdkCatalogLoadState.Idle) {
            loadZdkSerials(forceRefresh = false)
        }
        if (tab == TopNavTab.MOVIES && _authorizedMoviesUiState.value.loadState is AuthorizedMoviesFeedState.NotConfigured) {
            loadAuthorizedMovies(forceRefresh = false)
        }
    }

    private fun ensureSectionLoadedForTab(tab: TopNavTab) {
        val section = when (tab) {
            TopNavTab.DIGITAL_TV, TopNavTab.CATCH_UP -> CatalogSection.LIVE
            TopNavTab.MOVIES -> CatalogSection.MOVIES
            TopNavTab.SHOWS -> CatalogSection.SERIES
            else -> return
        }
        ensureSectionLoaded(section)
    }

    /**
     * Loads a single IPTV section (LIVE, MOVIES, or SERIES) asynchronously on demand,
     * showing cached Room data immediately and avoiding duplicate in-flight requests.
     */
    fun ensureSectionLoaded(section: CatalogSection, forceRefresh: Boolean = false) {
        val creds = activeCredentials ?: return
        if (!forceRefresh && section in loadedSections) return
        if (!forceRefresh && sectionJobs[section]?.isActive == true) return
        sectionJobs[section]?.cancel()
        sectionJobs[section] = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncingInBackground = true,
                    isLoadingMovies = if (section == CatalogSection.MOVIES) true else it.isLoadingMovies,
                    isLoadingSeries = if (section == CatalogSection.SERIES) true else it.isLoadingSeries,
                    sectionErrorMovies = if (section == CatalogSection.MOVIES) null else it.sectionErrorMovies,
                    sectionErrorSeries = if (section == CatalogSection.SERIES) null else it.sectionErrorSeries
                )
            }
            try {
                val existing = currentSnapshot()
                val result = repository.loadSectionCatalogDetailed(
                    credentials = creds,
                    section = section,
                    existingCatalog = existing
                )
                result.onSuccess { outcome ->
                    if (outcome.skippedDuplicate) {
                        return@onSuccess
                    }
                    val updated = outcome.snapshot
                    val existingHasSection = when (section) {
                        CatalogSection.LIVE -> existing?.liveChannels?.isNotEmpty() == true
                        CatalogSection.MOVIES -> existing?.movies?.isNotEmpty() == true
                        CatalogSection.SERIES -> existing?.series?.isNotEmpty() == true
                    }
                    if (outcome.hasItems || existingHasSection) {
                        loadedSections.add(section)
                    }
                    val merged = com.example.data.local.BuiltInChannels.mergeIntoSnapshot(updated)
                    val derived = withContext(Dispatchers.Default) { buildDerivedCatalogData(merged) }
                    val firstCatchUp = merged.liveChannels.firstOrNull { it.tvArchive }
                        ?: merged.liveChannels.firstOrNull()
                    val emptyMessage = if (!outcome.hasItems && !existingHasSection) {
                        when (section) {
                            CatalogSection.MOVIES -> "No Hindi or Marathi movies were returned by your provider. Tap Retry to check again."
                            CatalogSection.SERIES -> "No Hindi or Marathi TV serials were returned by your provider. Tap Retry to check again."
                            CatalogSection.LIVE -> null
                        }
                    } else null
                    _uiState.update {
                        it.copy(
                            catalogState = CatalogUiState.Ready(merged),
                            heroItems = derived.heroItems,
                            serialChannelGroups = derived.serialChannelGroups,
                            tmkocSeries = derived.tmkocSeries,
                            sabLiveChannels = derived.sabLiveChannels,
                            selectedCatchUpChannel = it.selectedCatchUpChannel ?: firstCatchUp,
                            isSyncingInBackground = false,
                            isLoadingMovies = if (section == CatalogSection.MOVIES) false else it.isLoadingMovies,
                            isLoadingSeries = if (section == CatalogSection.SERIES) false else it.isLoadingSeries,
                            sectionErrorMovies = if (section == CatalogSection.MOVIES) emptyMessage else it.sectionErrorMovies,
                            sectionErrorSeries = if (section == CatalogSection.SERIES) emptyMessage else it.sectionErrorSeries
                        )
                    }
                    if (section == CatalogSection.LIVE &&
                        _uiState.value.selectedTab == TopNavTab.CATCH_UP &&
                        firstCatchUp != null
                    ) {
                        loadEpgForChannel(firstCatchUp)
                    }
                }.onFailure { err ->
                    val message = err.message?.takeIf { it.isNotBlank() }
                        ?: "Unable to load content from your provider. Check your connection and retry."
                    _uiState.update {
                        it.copy(
                            isSyncingInBackground = false,
                            isLoadingMovies = if (section == CatalogSection.MOVIES) false else it.isLoadingMovies,
                            isLoadingSeries = if (section == CatalogSection.SERIES) false else it.isLoadingSeries,
                            sectionErrorMovies = if (section == CatalogSection.MOVIES) message else it.sectionErrorMovies,
                            sectionErrorSeries = if (section == CatalogSection.SERIES) message else it.sectionErrorSeries
                        )
                    }
                }
            } finally {
                val stillRunningAny = sectionJobs.values.any { it.isActive && it != coroutineContext[Job] }
                _uiState.update {
                    it.copy(
                        isSyncingInBackground = stillRunningAny,
                        isLoadingMovies = if (section == CatalogSection.MOVIES) false else it.isLoadingMovies,
                        isLoadingSeries = if (section == CatalogSection.SERIES) false else it.isLoadingSeries
                    )
                }
            }
        }
    }

    fun loadAuthorizedMovies(forceRefresh: Boolean = false) {
        val repo = authorizedMoviesFeedRepository ?: return
        viewModelScope.launch {
            val savedUrl = appPreferences?.authorizedMoviesFeedUrl?.first().orEmpty().trim()
            if (savedUrl.isEmpty()) {
                _authorizedMoviesUiState.update {
                    it.copy(
                        feedUrl = "",
                        loadState = AuthorizedMoviesFeedState.NotConfigured,
                        isRefreshing = false,
                        selectedCategory = null,
                        selectedMovie = null
                    )
                }
                return@launch
            }
            val hadLoaded = _authorizedMoviesUiState.value.loadState is AuthorizedMoviesFeedState.Loaded
            _authorizedMoviesUiState.update {
                it.copy(
                    feedUrl = savedUrl,
                    loadState = if (hadLoaded && !forceRefresh) it.loadState else AuthorizedMoviesFeedState.Loading,
                    isRefreshing = hadLoaded
                )
            }
            val result = repo.fetchMovies(savedUrl, forceRefresh = forceRefresh)
            _authorizedMoviesUiState.update { state ->
                val validCategory = if (result is AuthorizedMoviesFeedState.Loaded && state.selectedCategory != null) {
                    val available = if (result.categories.isNotEmpty()) {
                        result.categories
                    } else {
                        result.movies.flatMap { listOf(it.category, it.language) }.filter { it.isNotBlank() }
                    }
                    state.selectedCategory.takeIf { sel -> available.any { it.equals(sel, ignoreCase = true) } }
                } else null
                state.copy(
                    feedUrl = savedUrl,
                    loadState = result,
                    isRefreshing = false,
                    selectedCategory = validCategory,
                    selectedMovie = if (result is AuthorizedMoviesFeedState.Loaded) {
                        state.selectedMovie?.let { sel -> result.movies.firstOrNull { it.id == sel.id } }
                    } else null
                )
            }
        }
    }

    fun saveAuthorizedMoviesFeedUrlAndLoad(rawUrl: String) {
        val normalized = AuthorizedMoviesFeedRepository.normalizeAuthorizedHttpsUrl(rawUrl) ?: run {
            _authorizedMoviesUiState.update {
                it.copy(
                    loadState = AuthorizedMoviesFeedState.Error(
                        title = "Invalid Feed URL",
                        message = "Only a valid authorized HTTPS URL (starting with https://) is allowed.",
                        sourceUrl = rawUrl.trim()
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            appPreferences?.setAuthorizedMoviesFeedUrl(normalized)
            authorizedMoviesFeedRepository?.clearCache()
            _authorizedMoviesUiState.update {
                it.copy(
                    feedUrl = normalized,
                    selectedCategory = null,
                    selectedMovie = null,
                    searchQuery = "",
                    loadState = AuthorizedMoviesFeedState.Loading
                )
            }
            loadAuthorizedMovies(forceRefresh = true)
        }
    }

    fun clearAuthorizedMoviesFeedUrl() {
        viewModelScope.launch {
            appPreferences?.setAuthorizedMoviesFeedUrl("")
            authorizedMoviesFeedRepository?.clearCache()
            _authorizedMoviesUiState.value = AuthorizedMoviesUiState()
        }
    }

    fun selectAuthorizedMovieCategory(category: String?) {
        _authorizedMoviesUiState.update { it.copy(selectedCategory = category) }
    }

    fun updateAuthorizedMovieSearchQuery(query: String) {
        _authorizedMoviesUiState.update { it.copy(searchQuery = query) }
    }

    fun openAuthorizedMovie(movie: AuthorizedMovieItem) {
        _authorizedMoviesUiState.update { it.copy(selectedMovie = movie) }
    }

    fun closeAuthorizedMovie() {
        _authorizedMoviesUiState.update { it.copy(selectedMovie = null) }
    }

    fun playAuthorizedMovie(movie: AuthorizedMovieItem) {
        val url = movie.streamUrl?.takeIf {
            com.example.ui.screens.SerialStreamHelper.normalizeStreamUrl(it) != null &&
                it.startsWith("https://", ignoreCase = true)
        } ?: run {
            _uiState.update {
                it.copy(statusBannerMessage = "No authorized playback URL is available for this movie.")
            }
            return
        }
        val ext = com.example.ui.screens.SerialStreamHelper.containerExtensionFor(url)
        val playable = PlayableMedia(
            id = "auth_movie_${movie.id}",
            title = movie.title,
            subtitle = listOf(movie.category, movie.language, movie.year).filter { it.isNotBlank() }.joinToString(" • "),
            streamUrl = url,
            artworkUrl = movie.backdropUrl ?: movie.posterUrl,
            contentType = ContentType.MOVIE,
            isLive = false,
            containerExtension = ext,
            directSource = url
        )
        viewModelScope.launch {
            repository.recordProgress(playable, 0L, 0L)
            _authorizedMoviesUiState.update { it.copy(selectedMovie = null) }
            _uiState.update {
                it.copy(
                    activePlayback = playable,
                    activeChannelQueue = emptyList(),
                    activeEpisodeQueue = emptyList()
                )
            }
        }
    }

    fun loadZdkSerials(forceRefresh: Boolean = false) {
        val repo = zdkSerialsRepository ?: return
        viewModelScope.launch {
            val savedApi = appPreferences?.zdkApiUrl?.first().orEmpty()
                .ifBlank { ZdkSerialsUiState.DEFAULT_ZDK_SITE_URL }
            val hadLoaded = _zdkUiState.value.loadState is ZdkCatalogLoadState.Loaded
            _zdkUiState.update {
                it.copy(
                    apiUrl = savedApi,
                    loadState = if (hadLoaded && !forceRefresh) it.loadState else ZdkCatalogLoadState.Loading,
                    isRefreshing = hadLoaded
                )
            }
            val result = repo.fetchSerials(savedApi, forceRefresh = forceRefresh)
            _zdkUiState.update { state ->
                val validSelectedCategory = if (result is ZdkCatalogLoadState.Loaded && state.selectedCategory != null) {
                    val available = if (result.categories.isNotEmpty()) {
                        result.categories
                    } else {
                        result.serials.flatMap { listOf(it.category, it.channel, it.language) }
                            .filter { it.isNotBlank() }
                    }
                    state.selectedCategory.takeIf { sel -> available.any { it.equals(sel, ignoreCase = true) } }
                } else {
                    null
                }
                state.copy(
                    apiUrl = savedApi,
                    loadState = result,
                    isRefreshing = false,
                    selectedCategory = validSelectedCategory,
                    selectedSerial = if (result is ZdkCatalogLoadState.Loaded) {
                        state.selectedSerial?.let { sel -> result.serials.firstOrNull { it.id == sel.id } }
                    } else null
                )
            }
        }
    }

    fun saveZdkApiUrlAndLoad(rawUrl: String) {
        val candidate = rawUrl.trim().ifBlank { ZdkSerialsUiState.DEFAULT_ZDK_SITE_URL }
        val normalized = ZdkSerialsRepository.normalizeAuthorizedHttpsUrl(candidate) ?: run {
            _zdkUiState.update {
                it.copy(
                    loadState = ZdkCatalogLoadState.Error(
                        title = "Invalid API URL",
                        message = "Only a valid authorized HTTPS URL (starting with https://) is allowed.",
                        sourceUrl = candidate
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            appPreferences?.setZdkApiUrl(normalized)
            zdkSerialsRepository?.clearCache()
            _zdkUiState.update {
                it.copy(
                    apiUrl = normalized,
                    selectedCategory = null,
                    selectedSerial = null,
                    episodeSearchQuery = "",
                    loadState = ZdkCatalogLoadState.Loading
                )
            }
            loadZdkSerials(forceRefresh = true)
        }
    }

    fun selectZdkCategory(category: String?) {
        _zdkUiState.update { it.copy(selectedCategory = category) }
    }

    fun selectZdkLanguage(language: String?) {
        _zdkUiState.update { it.copy(selectedLanguage = language) }
    }

    fun updateZdkSearchQuery(query: String) {
        _zdkUiState.update { it.copy(searchQuery = query) }
    }

    fun updateZdkEpisodeSearchQuery(query: String) {
        _zdkUiState.update { it.copy(episodeSearchQuery = query) }
    }

    fun openZdkSerial(serial: ZdkSerial) {
        _zdkUiState.update { it.copy(selectedSerial = serial, episodeSearchQuery = "") }
    }

    fun closeZdkSerial() {
        _zdkUiState.update { it.copy(selectedSerial = null, episodeSearchQuery = "") }
    }

    fun clearZdkImportFeedback() {
        _zdkUiState.update { it.copy(importStatusMessage = null, importErrorMessage = null) }
    }

    fun importZdkSerialsJson(rawJson: String) {
        val repo = importedSerialsRepository ?: return
        viewModelScope.launch {
            _zdkUiState.update {
                it.copy(isImporting = true, importStatusMessage = null, importErrorMessage = null)
            }
            when (val res = repo.importFromJson(rawJson, sourceLabel = "pasted-json")) {
                is ImportedSerialsRepository.ImportResult.Success -> {
                    _zdkUiState.update {
                        it.copy(
                            isImporting = false,
                            importStatusMessage = "Imported ${res.serialCount} serial(s) and ${res.episodeCount} episode(s) to local Room database."
                        )
                    }
                }
                is ImportedSerialsRepository.ImportResult.Failure -> {
                    _zdkUiState.update {
                        it.copy(
                            isImporting = false,
                            importErrorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun importZdkSerialsFromUri(context: android.content.Context, uri: android.net.Uri) {
        val repo = importedSerialsRepository ?: return
        viewModelScope.launch {
            _zdkUiState.update {
                it.copy(isImporting = true, importStatusMessage = null, importErrorMessage = null)
            }
            when (val res = repo.importFromUri(context, uri)) {
                is ImportedSerialsRepository.ImportResult.Success -> {
                    _zdkUiState.update {
                        it.copy(
                            isImporting = false,
                            importStatusMessage = "Imported ${res.serialCount} serial(s) and ${res.episodeCount} episode(s) to local Room database."
                        )
                    }
                }
                is ImportedSerialsRepository.ImportResult.Failure -> {
                    _zdkUiState.update {
                        it.copy(
                            isImporting = false,
                            importErrorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun exportZdkSerialsToUri(
        context: android.content.Context,
        uri: android.net.Uri,
        serialsToExport: List<ZdkSerial>
    ) {
        val repo = importedSerialsRepository ?: return
        viewModelScope.launch {
            _zdkUiState.update {
                it.copy(isImporting = true, importStatusMessage = null, importErrorMessage = null)
            }
            when (val res = repo.exportToUri(context, uri, serialsToExport)) {
                is ImportedSerialsRepository.ExportResult.Success -> {
                    _zdkUiState.update {
                        it.copy(
                            isImporting = false,
                            importStatusMessage = "Exported ${res.serialCount} serial(s) as JSON."
                        )
                    }
                }
                is ImportedSerialsRepository.ExportResult.Failure -> {
                    _zdkUiState.update {
                        it.copy(
                            isImporting = false,
                            importErrorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun deleteImportedZdkSerial(serialId: String) {
        val repo = importedSerialsRepository ?: return
        viewModelScope.launch {
            repo.deleteSerial(serialId)
            _zdkUiState.update { state ->
                state.copy(
                    selectedSerial = state.selectedSerial?.takeIf { it.id != serialId },
                    importStatusMessage = "Removed serial from local Room database."
                )
            }
        }
    }

    fun clearImportedZdkSerials() {
        val repo = importedSerialsRepository ?: return
        viewModelScope.launch {
            repo.clearAll()
            _zdkUiState.update { state ->
                state.copy(
                    selectedSerial = state.selectedSerial?.takeIf { !it.isImported },
                    importStatusMessage = "Cleared saved local TV Serials library.",
                    importErrorMessage = null
                )
            }
        }
    }

    fun playZdkEpisode(serial: ZdkSerial, episode: ZdkEpisode) {
        val url = episode.streamUrl?.takeIf {
            com.example.ui.screens.SerialStreamHelper.normalizeStreamUrl(it) != null &&
                it.startsWith("https://", ignoreCase = true)
        } ?: run {
            _uiState.update {
                it.copy(statusBannerMessage = "No authorized playback URL is available for this episode.")
            }
            return
        }
        val episodeQueue = serial.episodes.mapNotNull { ep ->
            val epUrl = ep.streamUrl?.takeIf {
                com.example.ui.screens.SerialStreamHelper.normalizeStreamUrl(it) != null &&
                    it.startsWith("https://", ignoreCase = true)
            } ?: return@mapNotNull null
            val epExt = com.example.ui.screens.SerialStreamHelper.containerExtensionFor(epUrl)
            EpisodeItem(
                id = "zdk_${serial.id}_${ep.id}",
                episodeNum = ep.number,
                seasonNumber = ep.seasonNumber.coerceAtLeast(1),
                title = ep.title,
                plot = "",
                duration = ep.duration,
                coverUrl = ep.thumbnailUrl ?: serial.posterUrl,
                containerExtension = epExt,
                directSource = epUrl,
                airDateLabel = ep.airDate
            )
        }
        val currentExt = com.example.ui.screens.SerialStreamHelper.containerExtensionFor(url)
        val playable = PlayableMedia(
            id = "zdk_${serial.id}_${episode.id}",
            title = "${serial.title} • S${episode.seasonNumber.coerceAtLeast(1)} E${episode.number}",
            subtitle = episode.title,
            streamUrl = url,
            artworkUrl = episode.thumbnailUrl ?: serial.posterUrl,
            contentType = ContentType.EPISODE,
            // Serial episodes (including HLS .m3u8 VOD playlists) are on-demand and must allow seeking/resume
            isLive = false,
            parentSeriesId = serial.id,
            seasonNumber = episode.seasonNumber.coerceAtLeast(1),
            episodeNumber = episode.number,
            containerExtension = currentExt,
            directSource = url
        )
        viewModelScope.launch {
            repository.recordProgress(playable, 0L, 0L)
            _uiState.update {
                it.copy(
                    activePlayback = playable,
                    activeChannelQueue = emptyList(),
                    activeEpisodeQueue = episodeQueue,
                    activeSeriesId = serial.id,
                    activeSeriesName = serial.title
                )
            }
        }
    }

    fun selectLiveCategory(categoryId: String?) {
        _uiState.update { it.copy(selectedLiveCategoryId = categoryId) }
    }

    fun selectMovieCategory(categoryId: String?) {
        _uiState.update { it.copy(selectedMovieCategoryId = categoryId) }
    }

    fun selectSeriesCategory(categoryId: String?) {
        _uiState.update { it.copy(selectedSeriesCategoryId = categoryId, selectedSerialChannelId = null) }
    }

    fun selectSerialChannel(channelId: String?) {
        _uiState.update { it.copy(selectedSerialChannelId = channelId) }
    }

    fun openSeriesChannel(channelId: String) {
        _uiState.update {
            it.copy(
                selectedTab = TopNavTab.SHOWS,
                selectedSeriesCategoryId = null,
                selectedSerialChannelId = channelId,
                selectedMovie = null,
                movieDetailsState = DetailUiState.Idle,
                selectedSeries = null,
                seriesDetailsState = DetailUiState.Idle
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun updateSearchFilter(filter: ContentType?) {
        _uiState.update { it.copy(searchFilter = filter) }
    }

    fun openHeroItem(item: HeroBannerItem) {
        val snapshot = currentSnapshot() ?: return
        when (item.contentType) {
            ContentType.MOVIE -> {
                snapshot.movies.firstOrNull { it.streamId == item.id }?.let(::openMovieDetails)
                    ?: playMovieQuick(item.id, item.title, item.subtitle, item.imageUrl, item.containerExtension)
            }
            ContentType.SERIES -> {
                snapshot.series.firstOrNull { it.seriesId == item.id }?.let(::openSeriesDetails)
            }
            ContentType.LIVE -> {
                val list = snapshot.liveChannels
                val idx = list.indexOfFirst { it.streamId == item.id }
                if (idx >= 0) playLiveChannel(list[idx], list)
            }
            else -> Unit
        }
    }

    fun playHeroDirectly(item: HeroBannerItem) {
        val snapshot = currentSnapshot() ?: return
        when (item.contentType) {
            ContentType.MOVIE -> playMovieQuick(
                item.id, item.title, item.subtitle, item.imageUrl, item.containerExtension
            )
            ContentType.LIVE -> {
                val list = snapshot.liveChannels
                val ch = list.firstOrNull { it.streamId == item.id } ?: return
                playLiveChannel(ch, list)
            }
            ContentType.SERIES -> {
                snapshot.series.firstOrNull { it.seriesId == item.id }?.let(::openSeriesDetails)
            }
            else -> Unit
        }
    }

    fun openMovieDetails(movie: MovieItem) {
        val creds = activeCredentials ?: run {
            _uiState.update {
                it.copy(
                    statusBannerMessage = "Connect your IPTV provider in Settings to open movie details.",
                    showConnectOverlay = true
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                selectedMovie = movie,
                selectedSeries = null,
                movieDetailsState = DetailUiState.Loading
            )
        }
        viewModelScope.launch {
            repository.fetchMovieDetails(creds, movie)
                .onSuccess { details ->
                    _uiState.update { it.copy(movieDetailsState = DetailUiState.Loaded(details)) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(movieDetailsState = DetailUiState.Error(error.message ?: "Failed to load details."))
                    }
                }
        }
    }

    fun retryMovieDetails() {
        _uiState.value.selectedMovie?.let(::openMovieDetails)
    }

    fun closeMovieDetails() {
        _uiState.update { it.copy(selectedMovie = null, movieDetailsState = DetailUiState.Idle) }
    }

    fun openSeriesDetails(series: SeriesItem) {
        val creds = activeCredentials ?: run {
            _uiState.update {
                it.copy(
                    statusBannerMessage = "Connect your IPTV provider in Settings to open TV serial episodes.",
                    showConnectOverlay = true
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                selectedSeries = series,
                selectedMovie = null,
                seriesDetailsState = DetailUiState.Loading
            )
        }
        viewModelScope.launch {
            repository.fetchSeriesDetails(creds, series)
                .onSuccess { details ->
                    _uiState.update { it.copy(seriesDetailsState = DetailUiState.Loaded(details)) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(seriesDetailsState = DetailUiState.Error(error.message ?: "Failed to load series."))
                    }
                }
        }
    }

    fun retrySeriesDetails() {
        _uiState.value.selectedSeries?.let(::openSeriesDetails)
    }

    fun closeSeriesDetails() {
        _uiState.update { it.copy(selectedSeries = null, seriesDetailsState = DetailUiState.Idle) }
    }

    fun loadEpgForChannel(channel: LiveChannel) {
        val creds = activeCredentials ?: return
        _uiState.update {
            it.copy(
                selectedCatchUpChannel = channel,
                epgState = DetailUiState.Loading
            )
        }
        viewModelScope.launch {
            repository.fetchShortEpg(creds, channel.streamId)
                .onSuccess { programs ->
                    _uiState.update { it.copy(epgState = DetailUiState.Loaded(programs)) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(epgState = DetailUiState.Error(error.message ?: "Unable to load program guide."))
                    }
                }
        }
    }

    fun playLiveChannel(channel: LiveChannel, channelQueue: List<LiveChannel>) {
        val index = channelQueue.indexOfFirst { it.streamId == channel.streamId }.coerceAtLeast(0)
        if (StalkerPortalRepository.isStalkerChannel(channel.streamId)) {
            val config = activeStalkerConfig
            val repo = stalkerPortalRepository
            if (config == null || repo == null) {
                _uiState.update { it.copy(statusBannerMessage = "Connect Stalker Portal in Settings first.") }
                return
            }
            viewModelScope.launch {
                repo.resolveStreamUrl(config, channel)
                    .onSuccess { streamUrl ->
                        val resolvedChannel = channel.copy(directSource = streamUrl)
                        val playable = repository.buildDirectLivePlayable(resolvedChannel, index)
                        repository.recordProgress(playable, 0L, 0L)
                        _uiState.update {
                            it.copy(
                                activePlayback = playable,
                                activeChannelQueue = channelQueue,
                                activeEpisodeQueue = emptyList(),
                                statusBannerMessage = null
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(statusBannerMessage = err.message ?: "Unable to resolve Stalker stream link.")
                        }
                    }
            }
            return
        }
        val isDirectPlayable = (
            com.example.data.local.BuiltInChannels.isBuiltIn(channel.streamId) ||
                M3uPlaylistParser.isM3uChannel(channel.streamId)
            ) && !channel.directSource.isNullOrBlank()
        val creds = activeCredentials
        if (!isDirectPlayable && creds == null) return
        viewModelScope.launch {
            val playable = if (isDirectPlayable) {
                repository.buildDirectLivePlayable(channel, index)
            } else {
                repository.buildLivePlayable(creds!!, channel, index, liveStreamFormat.value)
            }
            repository.recordProgress(playable, 0L, 0L)
            _uiState.update {
                it.copy(
                    activePlayback = playable,
                    activeChannelQueue = channelQueue,
                    activeEpisodeQueue = emptyList()
                )
            }
        }
    }

    fun selectLiveChannelFromPlayer(channel: LiveChannel) {
        val queue = _uiState.value.activeChannelQueue.ifEmpty {
            com.example.data.local.BuiltInChannels.mergeWith(
                mergeLiveChannels(_uiState.value.m3uChannels, _uiState.value.stalkerChannels)
            )
        }
        playLiveChannel(channel, queue)
    }

    fun switchLiveChannel(delta: Int) {
        val queue = _uiState.value.activeChannelQueue
        val current = _uiState.value.activePlayback ?: return
        if (queue.isEmpty() || !current.isLive) return
        val nextIndex = (current.channelIndex + delta).mod(queue.size)
        playLiveChannel(queue[nextIndex], queue)
    }

    fun playMovieQuick(
        streamId: String,
        title: String,
        subtitle: String,
        artworkUrl: String?,
        containerExtension: String
    ) {
        val creds = activeCredentials ?: return
        viewModelScope.launch {
            val playable = repository.buildMoviePlayable(
                credentials = creds,
                streamId = streamId,
                title = title,
                subtitle = subtitle,
                artworkUrl = artworkUrl,
                containerExtension = containerExtension
            )
            repository.recordProgress(playable, playable.startPositionMs, 0L)
            _uiState.update {
                it.copy(
                    activePlayback = playable,
                    activeChannelQueue = emptyList(),
                    activeEpisodeQueue = emptyList()
                )
            }
        }
    }

    fun playEpisode(
        seriesId: String,
        seriesName: String,
        episode: EpisodeItem,
        seasonEpisodes: List<EpisodeItem>
    ) {
        val creds = activeCredentials ?: return
        viewModelScope.launch {
            val playable = repository.buildEpisodePlayable(creds, seriesId, seriesName, episode)
            repository.recordProgress(playable, playable.startPositionMs, 0L)
            _uiState.update {
                it.copy(
                    activePlayback = playable,
                    activeChannelQueue = emptyList(),
                    activeEpisodeQueue = seasonEpisodes,
                    activeSeriesId = seriesId,
                    activeSeriesName = seriesName
                )
            }
        }
    }

    fun playNextEpisodeIfAvailable(): Boolean {
        val current = _uiState.value.activePlayback ?: return false
        val queue = _uiState.value.activeEpisodeQueue
        if (current.contentType != ContentType.EPISODE || queue.isEmpty()) return false
        val currentIndex = queue.indexOfFirst { it.id == current.id }
        val next = queue.getOrNull(currentIndex + 1) ?: return false
        if (next.id.startsWith("zdk_") && !next.directSource.isNullOrBlank()) {
            val nextUrl = next.directSource
            val playable = PlayableMedia(
                id = next.id,
                title = "${_uiState.value.activeSeriesName} • E${next.episodeNum}",
                subtitle = next.title,
                streamUrl = nextUrl,
                artworkUrl = next.coverUrl,
                contentType = ContentType.EPISODE,
                isLive = false,
                parentSeriesId = _uiState.value.activeSeriesId,
                seasonNumber = next.seasonNumber,
                episodeNumber = next.episodeNum,
                containerExtension = next.containerExtension,
                directSource = nextUrl
            )
            viewModelScope.launch {
                repository.recordProgress(playable, 0L, 0L)
                _uiState.update { it.copy(activePlayback = playable) }
            }
            return true
        }
        playEpisode(_uiState.value.activeSeriesId, _uiState.value.activeSeriesName, next, queue)
        return true
    }

    fun playCatchUpProgram(channel: LiveChannel, program: EpgProgram) {
        val creds = activeCredentials ?: return
        val playable = repository.buildCatchUpPlayable(creds, channel, program)
        viewModelScope.launch { repository.recordProgress(playable, 0L, 0L) }
        _uiState.update {
            it.copy(
                activePlayback = playable,
                activeChannelQueue = emptyList(),
                activeEpisodeQueue = emptyList()
            )
        }
    }

    fun openLibraryItem(item: LibraryItem) {
        if (item.contentType == ContentType.LIVE && com.example.data.local.BuiltInChannels.isBuiltIn(item.id)) {
            val builtIn = com.example.data.local.BuiltInChannels.findById(item.id) ?: return
            val baseQueue = currentSnapshot()?.liveChannels ?: com.example.data.local.BuiltInChannels.liveChannels
            val queue = mergeLiveChannels(baseQueue, _uiState.value.m3uChannels)
            playLiveChannel(builtIn, queue)
            return
        }
        if (item.contentType == ContentType.LIVE && M3uPlaylistParser.isM3uChannel(item.id)) {
            val m3uList = _uiState.value.m3uChannels
            val match = m3uList.firstOrNull { it.streamId == item.id } ?: return
            val baseQueue = currentSnapshot()?.liveChannels ?: com.example.data.local.BuiltInChannels.liveChannels
            playLiveChannel(match, mergeLiveChannels(baseQueue, m3uList))
            return
        }
        if (item.contentType == ContentType.LIVE && StalkerPortalRepository.isStalkerChannel(item.id)) {
            val stalkerList = _uiState.value.stalkerChannels
            val match = stalkerList.firstOrNull { it.streamId == item.id } ?: return
            val baseQueue = currentSnapshot()?.liveChannels ?: com.example.data.local.BuiltInChannels.liveChannels
            playLiveChannel(match, mergeLiveChannels(baseQueue, stalkerList))
            return
        }
        val snapshot = currentSnapshot() ?: return
        when (item.contentType) {
            ContentType.LIVE -> {
                val list = mergeLiveChannels(snapshot.liveChannels, _uiState.value.m3uChannels)
                val ch = list.firstOrNull { it.streamId == item.id }
                if (ch != null) playLiveChannel(ch, list)
            }
            ContentType.MOVIE -> {
                val movie = snapshot.movies.firstOrNull { it.streamId == item.id }
                if (movie != null) {
                    openMovieDetails(movie)
                } else {
                    playMovieQuick(item.id, item.title, item.subtitle, item.imageUrl, item.containerExtension)
                }
            }
            ContentType.SERIES -> {
                val s = snapshot.series.firstOrNull { it.seriesId == item.id }
                if (s != null) openSeriesDetails(s)
            }
            ContentType.EPISODE -> {
                val creds = activeCredentials ?: return
                val episode = EpisodeItem(
                    id = item.id,
                    episodeNum = item.episodeNumber.coerceAtLeast(1),
                    seasonNumber = item.seasonNumber.coerceAtLeast(1),
                    title = item.subtitle,
                    plot = "",
                    duration = "",
                    coverUrl = item.imageUrl,
                    containerExtension = item.containerExtension
                )
                viewModelScope.launch {
                    val playable = repository.buildEpisodePlayable(
                        credentials = creds,
                        seriesId = item.parentSeriesId.orEmpty(),
                        seriesName = item.title.substringBefore(" •"),
                        episode = episode
                    )
                    _uiState.update { it.copy(activePlayback = playable) }
                }
            }
            ContentType.CATCH_UP -> Unit
        }
    }

    fun savePlaybackProgress(playable: PlayableMedia, positionMs: Long, durationMs: Long) {
        if (playable.isLive) return
        viewModelScope.launch {
            repository.recordProgress(playable, positionMs, durationMs)
        }
    }

    fun closePlayer() {
        _uiState.update {
            it.copy(
                activePlayback = null,
                activeChannelQueue = emptyList(),
                activeEpisodeQueue = emptyList()
            )
        }
    }

    fun toggleFavorite(
        id: String,
        type: ContentType,
        title: String,
        subtitle: String,
        imageUrl: String?,
        containerExtension: String = "mp4",
        categoryId: String = ""
    ) {
        val isFav = favoriteKeys.value.contains(XtreamRepository.compositeKey(type, id))
        viewModelScope.launch {
            repository.toggleFavorite(
                id = id,
                type = type,
                title = title,
                subtitle = subtitle,
                imageUrl = imageUrl,
                containerExtension = containerExtension,
                categoryId = categoryId,
                currentlyFavorite = isFav
            )
        }
    }

    fun isFavorite(type: ContentType, id: String): Boolean {
        return favoriteKeys.value.contains(XtreamRepository.compositeKey(type, id))
    }

    fun setLiveStreamFormat(format: LiveStreamFormat) {
        viewModelScope.launch { repository.setLiveStreamFormat(format) }
    }

    fun setAutoPlayNextEpisode(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoPlayNextEpisode(enabled) }
    }

    fun setAutoSyncIntervalHours(hours: Int) {
        val normalized = AppPreferences.normalizeSyncIntervalHours(hours)
        viewModelScope.launch {
            appPreferences?.setAutoSyncIntervalHours(normalized)
            val label = if (normalized == AppPreferences.SYNC_INTERVAL_ONCE_DAILY_HOURS) {
                "Auto-sync set to once a day (every 24 hours)."
            } else {
                "Auto-sync set to twice a day (every 12 hours)."
            }
            _uiState.update { it.copy(statusBannerMessage = label) }
        }
    }

    fun saveCustomSerialWebsite(name: String, normalizedUrl: String) {
        viewModelScope.launch {
            appPreferences?.setCustomSerialWebsite(name, normalizedUrl)
            playCustomSerialStream(name, normalizedUrl)
        }
    }

    fun playCustomSerialStream(name: String, rawUrl: String) {
        val cleanUrl = com.example.ui.screens.SerialStreamHelper.normalizeStreamUrl(rawUrl) ?: run {
            _uiState.update { it.copy(statusBannerMessage = "Invalid stream URL.") }
            return
        }
        val isVod = com.example.ui.screens.SerialStreamHelper.isLikelyVodStream(cleanUrl)
        val ext = com.example.ui.screens.SerialStreamHelper.containerExtensionFor(cleanUrl)
        val title = name.trim().ifBlank { "My Serial Stream" }
        val playable = PlayableMedia(
            id = "custom_stream_${cleanUrl.hashCode()}",
            title = title,
            subtitle = "In-App Player • Direct Stream",
            streamUrl = cleanUrl,
            artworkUrl = null,
            contentType = if (isVod) ContentType.MOVIE else ContentType.LIVE,
            isLive = !isVod,
            containerExtension = ext,
            directSource = cleanUrl
        )
        viewModelScope.launch {
            repository.recordProgress(playable, 0L, 0L)
            _uiState.update {
                it.copy(
                    activePlayback = playable,
                    activeChannelQueue = emptyList(),
                    activeEpisodeQueue = emptyList()
                )
            }
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            repository.clearWatchHistory()
            _uiState.update { it.copy(statusBannerMessage = "Watch history cleared.") }
        }
    }

    fun clearFavorites() {
        viewModelScope.launch {
            repository.clearFavorites()
            _uiState.update { it.copy(statusBannerMessage = "Favorites cleared.") }
        }
    }

    fun dismissStatusMessage() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun logout() {
        authJob?.cancel()
        catalogJob?.cancel()
        sectionJobs.values.forEach { it.cancel() }
        sectionJobs.clear()
        loadedSections.clear()
        activeCredentials = null
        val prev = _uiState.value
        val prevZdkApiUrl = _zdkUiState.value.apiUrl
        val prevMoviesFeedUrl = _authorizedMoviesUiState.value.feedUrl
        viewModelScope.launch {
            repository.logout()
            // Keep GitHub repo link, authorized HTTPS JSON feed URLs & pause auto-login after explicit logout
            if (prev.updateFeedUrl.isNotBlank()) {
                appPreferences?.setUpdateFeedUrl(prev.updateFeedUrl)
            }
            if (prevZdkApiUrl.isNotBlank() && prevZdkApiUrl != ZdkSerialsUiState.DEFAULT_ZDK_SITE_URL) {
                appPreferences?.setZdkApiUrl(prevZdkApiUrl)
            }
            if (prevMoviesFeedUrl.isNotBlank()) {
                appPreferences?.setAuthorizedMoviesFeedUrl(prevMoviesFeedUrl)
            }
            appPreferences?.setAutoLoginEnabled(false)
            _uiState.value = TvAppUiState(
                authState = AuthUiState.Guest(),
                showConnectOverlay = false,
                isStarshareConfigured = prev.isStarshareConfigured,
                hasSavedCredentials = false,
                autoLoginEnabled = false,
                updateState = prev.updateState,
                showUpdateDialog = prev.showUpdateDialog,
                installPermissionHint = prev.installPermissionHint,
                updateFeedUrl = prev.updateFeedUrl,
                connectedGitHubRepo = prev.connectedGitHubRepo
            )
        }
    }

    fun currentSnapshot(): CatalogSnapshot? =
        (_uiState.value.catalogState as? CatalogUiState.Ready)?.snapshot

    fun filterByKeywords(
        snapshot: CatalogSnapshot,
        keywords: List<String>
    ): Triple<List<LiveChannel>, List<MovieItem>, List<SeriesItem>> {
        fun matches(text: String): Boolean = keywords.any { kw -> text.contains(kw, ignoreCase = true) }
        val live = snapshot.liveChannels.filter { matches(it.categoryName) || matches(it.name) }
        val movies = snapshot.movies.filter { matches(it.categoryName) || matches(it.name) }
        val series = snapshot.series.filter {
            matches(it.categoryName) || matches(it.genre) || matches(it.name)
        }
        return Triple(live, movies, series)
    }

    private data class DerivedCatalogData(
        val heroItems: List<HeroBannerItem>,
        val serialChannelGroups: List<SerialChannelGroup>,
        val tmkocSeries: List<SeriesItem>,
        val sabLiveChannels: List<LiveChannel>
    )

    private fun buildDerivedCatalogData(snapshot: CatalogSnapshot): DerivedCatalogData {
        val tmkoc = snapshot.series.filter {
            com.example.data.remote.HindiMarathiFilter.isTmkoc(it.name, it.categoryName, it.genre)
        }
        val sabLive = snapshot.liveChannels.filter {
            com.example.data.remote.HindiMarathiFilter.isTmkoc(it.name, it.categoryName)
        }
        val groups = SerialChannelCatalog.buildChannelGroups(snapshot.series, snapshot.liveChannels)
        return DerivedCatalogData(
            heroItems = buildHeroItems(snapshot),
            serialChannelGroups = groups,
            tmkocSeries = tmkoc,
            sabLiveChannels = sabLive
        )
    }

    private fun buildHeroItems(snapshot: CatalogSnapshot): List<HeroBannerItem> {
        val result = mutableListOf<HeroBannerItem>()
        // Repository already delivers series & movies pre-sorted newest-first — skip redundant O(n log n) sort!
        snapshot.series
            .asSequence()
            .filter { !it.backdropUrl.isNullOrBlank() || !it.coverUrl.isNullOrBlank() }
            .take(3)
            .forEach { s ->
                val meta = listOfNotNull(
                    s.genre.ifBlank { s.categoryName }.takeIf { it.isNotBlank() },
                    s.releaseDate.take(4).takeIf { it.length == 4 }
                ).joinToString(" | ")
                result.add(
                    HeroBannerItem(
                        id = s.seriesId,
                        title = s.name,
                        subtitle = s.plot.ifBlank { "Latest serial episodes ready to stream on demand." },
                        metadataLine = meta.ifBlank { "Latest Serial" },
                        ratingBadge = s.rating.takeIf { it.isNotBlank() }?.let { "★ $it" } ?: "NEW SERIAL",
                        imageUrl = s.backdropUrl ?: s.coverUrl,
                        contentType = ContentType.SERIES,
                        categoryId = s.categoryId
                    )
                )
            }
        snapshot.movies
            .asSequence()
            .filter { !it.backdropUrl.isNullOrBlank() || !it.posterUrl.isNullOrBlank() }
            .take(2)
            .forEach { movie ->
                val meta = listOfNotNull(
                    movie.categoryName.takeIf { it.isNotBlank() },
                    movie.year
                ).joinToString(" | ")
                result.add(
                    HeroBannerItem(
                        id = movie.streamId,
                        title = movie.name,
                        subtitle = "Stream in full HD directly from your connected provider catalog.",
                        metadataLine = meta.ifBlank { "Movie" },
                        ratingBadge = movie.rating?.let { "★ $it" } ?: "HD",
                        imageUrl = movie.backdropUrl ?: movie.posterUrl,
                        contentType = ContentType.MOVIE,
                        containerExtension = movie.containerExtension,
                        categoryId = movie.categoryId
                    )
                )
            }
        if (result.size < 5) {
            snapshot.liveChannels.take(5 - result.size).forEach { ch ->
                result.add(
                    HeroBannerItem(
                        id = ch.streamId,
                        title = ch.name,
                        subtitle = "Watch live broadcast instantly with quick remote channel switching.",
                        metadataLine = "Digital TV | ${ch.categoryName}",
                        ratingBadge = "LIVE",
                        imageUrl = ch.iconUrl,
                        contentType = ContentType.LIVE,
                        categoryId = ch.categoryId,
                        isLive = true
                    )
                )
            }
        }
        return result
    }

    class Factory(
        private val repository: XtreamRepository,
        private val appUpdateManager: AppUpdateManager? = null,
        private val appPreferences: AppPreferences? = null,
        private val zdkSerialsRepository: ZdkSerialsRepository? = null,
        private val authorizedMoviesFeedRepository: AuthorizedMoviesFeedRepository? = null,
        private val importedSerialsRepository: ImportedSerialsRepository? = null,
        private val m3uPlaylistRepository: M3uPlaylistRepository? = null,
        private val stalkerPortalRepository: StalkerPortalRepository? = null,
        private val credentialStore: CredentialStore? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(
                repository,
                appUpdateManager,
                appPreferences,
                zdkSerialsRepository,
                authorizedMoviesFeedRepository,
                importedSerialsRepository,
                m3uPlaylistRepository,
                stalkerPortalRepository,
                credentialStore
            ) as T
        }
    }

    private fun mergeLiveChannels(
        primary: List<LiveChannel>,
        extra: List<LiveChannel>
    ): List<LiveChannel> {
        if (extra.isEmpty()) return primary
        if (primary.isEmpty()) return extra
        val seen = HashSet<String>(primary.size + extra.size)
        val merged = ArrayList<LiveChannel>(primary.size + extra.size)
        for (ch in primary) if (seen.add(ch.streamId)) merged.add(ch)
        for (ch in extra) if (seen.add(ch.streamId)) merged.add(ch)
        return merged
    }

    private companion object {
        const val STARTUP_AUTH_DELAY_MS = 400L
        const val STARTUP_BACKGROUND_SYNC_DELAY_MS = 4_000L
        const val STARTUP_UPDATE_CHECK_DELAY_MS = 8_000L
        const val AUTO_UPDATE_POLL_INTERVAL_MS = 12L * 60L * 60L * 1000L
    }
}
