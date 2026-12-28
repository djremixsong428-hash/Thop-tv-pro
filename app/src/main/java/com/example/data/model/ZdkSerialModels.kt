package com.example.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class ZdkEpisode(
    val id: String,
    val number: Int,
    val title: String,
    val seasonNumber: Int = 1,
    val airDate: String = "",
    val duration: String = "",
    val thumbnailUrl: String? = null,
    val streamUrl: String? = null
)

@Immutable
data class ZdkSerial(
    val id: String,
    val title: String,
    val posterUrl: String? = null,
    val channel: String = "",
    val language: String = "",
    val category: String = "",
    val description: String = "",
    val episodes: List<ZdkEpisode> = emptyList(),
    val isImported: Boolean = false
)

sealed interface ZdkCatalogLoadState {
    data object Idle : ZdkCatalogLoadState
    data object Loading : ZdkCatalogLoadState
    data class Loaded(
        val serials: List<ZdkSerial>,
        val categories: List<String> = emptyList(),
        val fromCache: Boolean,
        val isStaleCache: Boolean = false,
        val sourceUrl: String,
        val lastUpdatedMs: Long
    ) : ZdkCatalogLoadState

    data class Error(
        val title: String,
        val message: String,
        val sourceUrl: String,
        val httpCode: Int? = null,
        val isAccessBlocked: Boolean = false
    ) : ZdkCatalogLoadState
}

@Immutable
data class ZdkSerialsUiState(
    val apiUrl: String = DEFAULT_ZDK_SITE_URL,
    val loadState: ZdkCatalogLoadState = ZdkCatalogLoadState.Idle,
    val importedSerials: List<ZdkSerial> = emptyList(),
    val selectedCategory: String? = null,
    val selectedLanguage: String? = null,
    val searchQuery: String = "",
    val selectedSerial: ZdkSerial? = null,
    val episodeSearchQuery: String = "",
    val isRefreshing: Boolean = false,
    val isImporting: Boolean = false,
    val importStatusMessage: String? = null,
    val importErrorMessage: String? = null
) {
    companion object {
        const val DEFAULT_ZDK_SITE_URL: String = "https://zdkserials.site/"
    }
}
