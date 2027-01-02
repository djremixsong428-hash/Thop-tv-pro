package com.example.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.FastPortalRepository
import com.example.data.StalkerChannel
import com.example.data.StalkerGenre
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
data class NextGenUiState(
    val selectedCategory: String = "Home",
    val activeSourceLabel: String = "DISH TV",
    val genres: List<StalkerGenre> = emptyList(),
    val channels: List<StalkerChannel> = emptyList(),
    val focusedChannel: StalkerChannel? = null,
    val favorites: Set<String> = emptySet(),
    val recentlyWatchedIds: List<String> = emptyList(),
    val hasCache: Boolean = false,
    val isInitialLoading: Boolean = false,
    val isSilentSyncing: Boolean = false,
    val isResolvingStream: Boolean = false,
    val errorMessage: String? = null,
    val clockText: String = formatNextGenClock(),
    val activePlayerChannel: StalkerChannel? = null,
    val activeStreamUrl: String? = null,
    val playerError: String? = null
) {
    val filteredChannels: List<StalkerChannel>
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

fun normalizeTopBarCategory(rawTitle: String): String =
    when (rawTitle.trim().lowercase(java.util.Locale.ROOT)) {
        "home" -> "Home"
        "dish tv" -> "DISH TV"
        "music" -> "Music"
        "movies", "movie" -> "Movies"
        "serials", "tv serial", "tv serials" -> "Serials"
        "anime" -> "Anime"
        "favourites", "favorites" -> "Favourites"
        else -> rawTitle.trim()
    }

/**
 * ViewModel for NextGen TV backed by FastPortalRepository:
 * - Frame 1: paints cached genres, channels, favorites, and recently watched immediately.
 * - Background sync: runs Stalker handshake -> get_profile -> get_genres -> get_all_channels
 *   silently without a full-screen spinner if cached content already exists.
 * - Hero focus: 180ms debounced focusedChannel StateFlow for smooth 60fps D-pad scrolling.
 * - Click-only playback: resolveStreamUrl(channel) invokes create_link only on explicit click.
 */
@OptIn(FlowPreview::class)
class NextGenViewModel(
    private val repository: FastPortalRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        NextGenUiState(
            channels = PlaceholderHeroPreview,
            genres = PlaceholderGenres,
            focusedChannel = PlaceholderHeroPreview.first(),
            recentlyWatchedIds = listOf(PlaceholderHeroPreview.first().id)
        )
    )
    val uiState: StateFlow<NextGenUiState> = _uiState.asStateFlow()

    private val focusInput = MutableStateFlow<StalkerChannel?>(null)
    private var syncJob: Job? = null
    private var playbackJob: Job? = null

    init {
        startClockTicker()
        observeDebouncedFocus()
        onAppStart()
    }

    fun onAppStart() {
        viewModelScope.launch {
            // 1. Instant UI from local snapshot (genres, channels, favorites, recently watched)
            val snapshot = repository.loadSnapshot()
            if (snapshot != null && snapshot.channels.isNotEmpty()) {
                val initialFocus = snapshot.recentlyWatchedIds
                    .firstOrNull()
                    ?.let { id -> snapshot.channels.firstOrNull { it.id == id } }
                    ?: snapshot.channels.firstOrNull()

                _uiState.update { state ->
                    state.copy(
                        genres = snapshot.genres,
                        channels = snapshot.channels,
                        focusedChannel = initialFocus,
                        favorites = snapshot.favorites,
                        recentlyWatchedIds = snapshot.recentlyWatchedIds,
                        hasCache = true,
                        isInitialLoading = false,
                        errorMessage = null
                    )
                }
            }
            // 2. Refresh Stalker portal silently in background without blocking frame 1
            refreshPortalSilently(forceHandshake = false)
        }
    }

    fun refreshPortalSilently(forceHandshake: Boolean = false) {
        if (syncJob?.isActive == true && !forceHandshake) return
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            val showingCache = _uiState.value.hasCache
            _uiState.update {
                it.copy(
                    isInitialLoading = !showingCache && it.channels.isEmpty(),
                    isSilentSyncing = true,
                    errorMessage = if (showingCache) null else it.errorMessage
                )
            }

            val result = repository.syncCatalog(
                currentFavorites = _uiState.value.favorites,
                currentRecentIds = _uiState.value.recentlyWatchedIds,
                forceHandshake = forceHandshake
            )

            result.onSuccess { catalog ->
                if (catalog.channels.isNotEmpty()) {
                    _uiState.update { state ->
                        val keepFocus = state.focusedChannel
                            ?.takeIf { prev -> catalog.channels.any { it.id == prev.id } }
                            ?: state.recentlyWatchedIds.firstOrNull()
                                ?.let { id -> catalog.channels.firstOrNull { it.id == id } }
                            ?: catalog.channels.firstOrNull()
                        state.copy(
                            genres = catalog.genres,
                            channels = catalog.channels,
                            focusedChannel = keepFocus,
                            hasCache = true,
                            isInitialLoading = false,
                            isSilentSyncing = false,
                            errorMessage = null
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isInitialLoading = false,
                            isSilentSyncing = false
                        )
                    }
                }
            }.onFailure { error ->
                _uiState.update { state ->
                    state.copy(
                        isInitialLoading = false,
                        isSilentSyncing = false,
                        // Never block cached content with a full-screen error
                        errorMessage = if (state.hasCache) null else error.message
                    )
                }
            }
        }
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (isActive) {
                _uiState.update { it.copy(clockText = formatNextGenClock()) }
                delay(30_000L)
            }
        }
    }

    private fun observeDebouncedFocus() {
        viewModelScope.launch {
            focusInput
                .debounce(FOCUS_DEBOUNCE_MS)
                .filterNotNull()
                .distinctUntilChanged { a, b -> a.id == b.id && a.cmd == b.cmd }
                .collectLatest { channel ->
                    _uiState.update { it.copy(focusedChannel = channel) }
                }
        }
    }

    fun onChannelFocused(channel: StalkerChannel) {
        focusInput.value = channel
    }

    fun selectCategory(category: String) {
        val normalized = normalizeTopBarCategory(category)
        _uiState.update { it.copy(selectedCategory = normalized) }
    }

    fun setActiveSourceLabel(label: String) {
        _uiState.update { it.copy(activeSourceLabel = label) }
    }

    fun toggleFavorite(channelId: String) {
        val current = _uiState.value
        val updatedFavs = if (channelId in current.favorites) {
            current.favorites - channelId
        } else {
            current.favorites + channelId
        }
        _uiState.update { it.copy(favorites = updatedFavs) }
        if (current.hasCache) {
            viewModelScope.launch {
                repository.saveUserState(
                    genres = current.genres,
                    channels = current.channels,
                    favorites = updatedFavs,
                    recentlyWatchedIds = current.recentlyWatchedIds
                )
            }
        }
    }

    /**
     * Resolves stream URL via create_link ONLY when user explicitly clicks Watch Live or a channel card.
     */
    fun resolveStreamUrl(channel: StalkerChannel) {
        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            val current = _uiState.value
            val updatedRecent = (listOf(channel.id) + current.recentlyWatchedIds)
                .distinct()
                .take(16)

            _uiState.update {
                it.copy(
                    focusedChannel = channel,
                    recentlyWatchedIds = updatedRecent,
                    activePlayerChannel = channel,
                    activeStreamUrl = null,
                    isResolvingStream = true,
                    playerError = null
                )
            }

            if (current.hasCache) {
                repository.saveUserState(
                    genres = current.genres,
                    channels = current.channels,
                    favorites = current.favorites,
                    recentlyWatchedIds = updatedRecent
                )
            }

            if (channel.cmd.isBlank()) {
                _uiState.update {
                    it.copy(
                        isResolvingStream = false,
                        playerError = "No live stream is configured for ${channel.name} yet. Retry portal sync to load live channels."
                    )
                }
                return@launch
            }

            repository.resolveStreamUrl(channel)
                .onSuccess { url ->
                    _uiState.update { state ->
                        if (state.activePlayerChannel?.id != channel.id) state
                        else state.copy(
                            activeStreamUrl = url,
                            isResolvingStream = false,
                            playerError = null
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { state ->
                        if (state.activePlayerChannel?.id != channel.id) state
                        else state.copy(
                            activeStreamUrl = null,
                            isResolvingStream = false,
                            playerError = error.message ?: "Unable to open stream link."
                        )
                    }
                }
        }
    }

    fun switchChannelByOffset(delta: Int) {
        val state = _uiState.value
        val list = state.channels
        if (list.isEmpty()) return
        val currentId = state.activePlayerChannel?.id ?: state.focusedChannel?.id
        val index = list.indexOfFirst { it.id == currentId }.takeIf { it >= 0 } ?: 0
        val next = list[(index + delta + list.size) % list.size]
        resolveStreamUrl(next)
    }

    fun retryActiveStream() {
        _uiState.value.activePlayerChannel?.let(::resolveStreamUrl)
    }

    fun closePlayer() {
        playbackJob?.cancel()
        _uiState.update {
            it.copy(
                activePlayerChannel = null,
                activeStreamUrl = null,
                isResolvingStream = false,
                playerError = null
            )
        }
    }

    fun playerHeaders(): Map<String, String> = repository.playerHeaders()

    class Factory(
        private val repository: FastPortalRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NextGenViewModel(repository) as T
        }
    }

    companion object {
        const val FOCUS_DEBOUNCE_MS = 180L

        private val PlaceholderGenres = listOf(
            StalkerGenre(id = "edu", title = "Education", alias = "education")
        )

        // Lightweight visual shell displayed only on frame 1 before first successful Stalker sync.
        // Contains no fake stream URLs; replaced automatically when portal channels arrive.
        val PlaceholderHeroPreview = listOf(
            StalkerChannel(
                id = "preview_1",
                number = 1,
                name = "Zee TV SD",
                shortLogo = "ZEETV",
                genreId = "ent",
                genreTitle = "Recently Watched",
                cmd = "",
                logoUrl = null,
                badgeColors = listOf(Color(0xFFFFC107), Color(0xFFFF3D00))
            ),
            StalkerChannel(
                id = "preview_101",
                number = 101,
                name = "Gyan Darshan",
                shortLogo = "GYAN",
                genreId = "edu",
                genreTitle = "Education",
                cmd = "",
                logoUrl = null,
                badgeColors = listOf(Color(0xFF2193B0), Color(0xFF6DD5ED))
            ),
            StalkerChannel(
                id = "preview_102",
                number = 102,
                name = "Swayam Prabha",
                shortLogo = "EDU",
                genreId = "edu",
                genreTitle = "Education",
                cmd = "",
                logoUrl = null,
                badgeColors = listOf(Color(0xFFCC2B5E), Color(0xFF753A88))
            ),
            StalkerChannel(
                id = "preview_103",
                number = 103,
                name = "Discovery Science",
                shortLogo = "SCI",
                genreId = "edu",
                genreTitle = "Education",
                cmd = "",
                logoUrl = null,
                badgeColors = listOf(Color(0xFF0052D4), Color(0xFF4364F7))
            ),
            StalkerChannel(
                id = "preview_104",
                number = 104,
                name = "Nat Geo Wild",
                shortLogo = "WILD",
                genreId = "edu",
                genreTitle = "Education",
                cmd = "",
                logoUrl = null,
                badgeColors = listOf(Color(0xFF11998E), Color(0xFF38EF7D))
            ),
            StalkerChannel(
                id = "preview_105",
                number = 105,
                name = "History TV18",
                shortLogo = "HIST",
                genreId = "edu",
                genreTitle = "Education",
                cmd = "",
                logoUrl = null,
                badgeColors = listOf(Color(0xFFD31027), Color(0xFFEA384D))
            )
        )
    }
}

private fun formatNextGenClock(): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
