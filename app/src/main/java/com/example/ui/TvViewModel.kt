package com.example.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.StalkerChannel
import com.example.data.StalkerClient
import com.example.data.StalkerGenre
import com.example.data.local.StalkerCacheStore
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
data class TvUiState(
    val portalUrl: String = StalkerClient.DEFAULT_BASE_URL,
    val macAddress: String = StalkerClient.DEFAULT_MAC_ADDRESS,
    val selectedCategory: String = "Home",
    val activeSourceLabel: String = "DISH TV",
    val categories: List<StalkerGenre> = emptyList(),
    val channels: List<StalkerChannel> = emptyList(),
    val focusedChannel: StalkerChannel? = null,
    val favorites: Set<String> = emptySet(),
    val recentChannelIds: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isResolvingStream: Boolean = false,
    val errorMessage: String? = null,
    val clockText: String = formatClockTime(),
    val activePlayerChannel: StalkerChannel? = null,
    val activeStreamUrl: String? = null,
    val playerError: String? = null
) {
    val genres: List<StalkerGenre> get() = categories

    val activePlaylistChannels: List<StalkerChannel>
        get() = when (selectedCategory) {
            "Favourites" -> channels.filter { it.id in favorites }
            "Music" -> channels.filter {
                it.genreTitle.contains("music", ignoreCase = true) ||
                    it.name.contains("music", ignoreCase = true) ||
                    it.name.contains("mtv", ignoreCase = true) ||
                    it.name.contains("9xm", ignoreCase = true)
            }
            "Anime" -> channels.filter {
                it.genreTitle.contains("anime", ignoreCase = true) ||
                    it.genreTitle.contains("kids", ignoreCase = true) ||
                    it.genreTitle.contains("cartoon", ignoreCase = true) ||
                    it.name.contains("anime", ignoreCase = true)
            }
            else -> channels
        }
}

@OptIn(FlowPreview::class)
class TvViewModel(
    val stalkerClient: StalkerClient = StalkerClient(),
    private val localCache: StalkerCacheStore? = null,
    private val autoStart: Boolean = true
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TvUiState(
            portalUrl = stalkerClient.baseUrl,
            macAddress = stalkerClient.normalizedMac
        )
    )
    val uiState: StateFlow<TvUiState> = _uiState.asStateFlow()

    private val pendingFocusChannel = MutableStateFlow<StalkerChannel?>(null)
    private var activeToken: String = ""
    private var playJob: Job? = null
    private var loadJob: Job? = null
    private var silentRefreshJob: Job? = null

    init {
        startClockTicker()
        observeDebouncedFocus()
        if (autoStart) {
            onAppStart()
        }
    }

    /**
     * Instant cold-start flow:
     * 1. Populate UI immediately from local snapshot cache (no network wait).
     * 2. Refresh Stalker Portal silently in the background without blocking launch.
     */
    fun onAppStart() {
        viewModelScope.launch {
            val cached = localCache?.loadSnapshot()
            if (cached != null && cached.channels.isNotEmpty()) {
                _uiState.update { state ->
                    val nextFocused = state.focusedChannel
                        ?.takeIf { prev -> cached.channels.any { it.id == prev.id } }
                        ?: cached.channels.firstOrNull()
                    state.copy(
                        categories = cached.genres,
                        channels = cached.channels,
                        focusedChannel = nextFocused,
                        isLoading = false,
                        errorMessage = null
                    )
                }
                refreshPortalSilently()
            } else {
                loadPortalCatalog(forceRefresh = false)
            }
        }
    }

    /**
     * Refreshes genres and channels in the background without flashing a blocking spinner
     * or clearing cached channels if the network is temporarily unavailable.
     */
    fun refreshPortalSilently() {
        if (silentRefreshJob?.isActive == true) return
        silentRefreshJob = viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            val result = stalkerClient.fetchCatalog(forceHandshake = false)
            result.onSuccess { catalog ->
                activeToken = catalog.token
                if (catalog.channels.isNotEmpty()) {
                    localCache?.saveSnapshot(
                        portalUrl = stalkerClient.baseUrl,
                        macAddress = stalkerClient.normalizedMac,
                        genres = catalog.genres,
                        channels = catalog.channels
                    )
                }
                _uiState.update { state ->
                    val nextFocused = state.focusedChannel
                        ?.takeIf { prev -> catalog.channels.any { it.id == prev.id } }
                        ?: catalog.channels.firstOrNull()
                    state.copy(
                        categories = catalog.genres,
                        channels = if (catalog.channels.isNotEmpty()) catalog.channels else state.channels,
                        focusedChannel = nextFocused ?: state.focusedChannel,
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = null
                    )
                }
            }.onFailure {
                _uiState.update { state ->
                    state.copy(
                        isRefreshing = false,
                        isLoading = false
                    )
                }
            }
        }
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (isActive) {
                _uiState.update { it.copy(clockText = formatClockTime()) }
                delay(30_000L)
            }
        }
    }

    private fun observeDebouncedFocus() {
        viewModelScope.launch {
            pendingFocusChannel
                .debounce(FOCUS_DEBOUNCE_MS)
                .filterNotNull()
                .distinctUntilChanged { old, new -> old.id == new.id && old.cmd == new.cmd }
                .collectLatest { channel ->
                    _uiState.update { it.copy(focusedChannel = channel) }
                }
        }
    }

    fun loadPortalCatalog(forceRefresh: Boolean = false) {
        if (loadJob?.isActive == true && !forceRefresh) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val hasExistingChannels = _uiState.value.channels.isNotEmpty()
            _uiState.update {
                it.copy(
                    isLoading = !hasExistingChannels,
                    isRefreshing = hasExistingChannels,
                    errorMessage = null
                )
            }
            val result = stalkerClient.fetchCatalog(forceHandshake = forceRefresh)
            result.onSuccess { catalog ->
                activeToken = catalog.token
                if (catalog.channels.isNotEmpty()) {
                    localCache?.saveSnapshot(
                        portalUrl = stalkerClient.baseUrl,
                        macAddress = stalkerClient.normalizedMac,
                        genres = catalog.genres,
                        channels = catalog.channels
                    )
                }
                _uiState.update { state ->
                    val nextFocused = state.focusedChannel
                        ?.takeIf { prev -> catalog.channels.any { it.id == prev.id } }
                        ?: catalog.channels.firstOrNull()
                    state.copy(
                        categories = catalog.genres,
                        channels = catalog.channels,
                        focusedChannel = nextFocused,
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = if (catalog.channels.isEmpty()) {
                            "Connected to portal, but no live channels were returned."
                        } else null
                    )
                }
            }.onFailure { error ->
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = if (state.channels.isEmpty()) {
                            error.message ?: "Unable to connect to Stalker Portal."
                        } else null
                    )
                }
            }
        }
    }

    fun selectCategory(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun setActiveSourceLabel(label: String) {
        _uiState.update { it.copy(activeSourceLabel = label) }
    }

    /**
     * Emits focus updates through a 180ms debounce so rapid D-pad movement across LazyRows
     * keeps scrolling butter-smooth without flickering the Hero panel.
     */
    fun onChannelFocusChanged(channel: StalkerChannel) {
        pendingFocusChannel.value = channel
    }

    fun toggleFavorite(channelId: String) {
        _uiState.update { state ->
            val updated = if (channelId in state.favorites) {
                state.favorites - channelId
            } else {
                state.favorites + channelId
            }
            state.copy(favorites = updated)
        }
    }

    /**
     * ONLY entry point that calls StalkerClient.createLink().
     * Called exclusively when the user explicitly clicks a channel card or "Watch Live".
     */
    fun playChannel(channel: StalkerChannel) {
        playJob?.cancel()
        playJob = viewModelScope.launch {
            _uiState.update { state ->
                val updatedRecent = (listOf(channel.id) + state.recentChannelIds)
                    .distinct()
                    .take(12)
                state.copy(
                    focusedChannel = channel,
                    recentChannelIds = updatedRecent,
                    activePlayerChannel = channel,
                    activeStreamUrl = null,
                    isResolvingStream = true,
                    playerError = null
                )
            }

            if (channel.cmd.isBlank()) {
                _uiState.update {
                    it.copy(
                        isResolvingStream = false,
                        playerError = "No stream command available for ${channel.name}."
                    )
                }
                return@launch
            }

            val linkResult = stalkerClient.createLink(channel.cmd, activeToken)
            linkResult.onSuccess { streamUrl ->
                _uiState.update { state ->
                    if (state.activePlayerChannel?.id != channel.id) state
                    else state.copy(
                        activeStreamUrl = streamUrl,
                        isResolvingStream = false,
                        playerError = null
                    )
                }
            }.onFailure { error ->
                _uiState.update { state ->
                    if (state.activePlayerChannel?.id != channel.id) state
                    else state.copy(
                        activeStreamUrl = null,
                        isResolvingStream = false,
                        playerError = error.message ?: "Could not resolve stream link."
                    )
                }
            }
        }
    }

    /**
     * Channel Up (+1) / Channel Down (-1) D-pad switching directly from PlayerScreen.
     */
    fun switchChannelByOffset(delta: Int) {
        val state = _uiState.value
        val list = state.channels
        if (list.isEmpty()) return
        val currentId = state.activePlayerChannel?.id ?: state.focusedChannel?.id
        val currentIdx = list.indexOfFirst { it.id == currentId }.takeIf { it >= 0 } ?: 0
        val nextIdx = (currentIdx + delta + list.size) % list.size
        playChannel(list[nextIdx])
    }

    fun retryActiveStream() {
        _uiState.value.activePlayerChannel?.let(::playChannel)
    }

    fun closePlayer() {
        playJob?.cancel()
        _uiState.update {
            it.copy(
                activePlayerChannel = null,
                activeStreamUrl = null,
                isResolvingStream = false,
                playerError = null
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun playerHeaders(): Map<String, String> = stalkerClient.playerHeaders()

    class Factory(
        private val baseUrl: String = StalkerClient.DEFAULT_BASE_URL,
        private val macAddress: String = StalkerClient.DEFAULT_MAC_ADDRESS,
        private val localCache: StalkerCacheStore? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TvViewModel(
                stalkerClient = StalkerClient(
                    rawBaseUrl = baseUrl,
                    macAddress = macAddress
                ),
                localCache = localCache
            ) as T
        }
    }

    companion object {
        const val FOCUS_DEBOUNCE_MS = 180L
    }
}

private fun formatClockTime(): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
