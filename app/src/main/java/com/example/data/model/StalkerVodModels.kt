package com.example.data.model

import androidx.compose.runtime.Immutable

/**
 * Models for Stalker Portal (Ministra/MAG) VOD endpoint access.
 * Authorization requires a valid, registered MAC address supplied by the user.
 */
object StalkerVodDefaults {
    const val DEFAULT_ENDPOINT_URL =
        "http://new.dittotvv.cc/stalker_portal/server/load.php?type=vod&action=get_ordered_list&category=%2A&movie_id=8831&season_id=899&p=351&sortby=added"
}

@Immutable
data class StalkerEndpointConfig(
    val rawUrl: String,
    val apiUrl: String,
    val portalBaseUrl: String,
    val category: String = "*",
    val movieId: String = "",
    val seasonId: String = "",
    val page: Int = 1,
    val sortBy: String = "added"
) {
    fun summaryBadge(): String = buildList {
        if (movieId.isNotBlank()) add("movie_id=$movieId")
        if (seasonId.isNotBlank()) add("season_id=$seasonId")
        add("page=$page")
        if (sortBy.isNotBlank()) add("sort=$sortBy")
    }.joinToString(" • ")
}

@Immutable
data class StalkerVodItem(
    val id: String,
    val title: String,
    val posterUrl: String?,
    val year: String,
    val rating: String,
    val description: String,
    val cmd: String,
    val isSeries: Boolean,
    val movieId: String,
    val seasonId: String
)

sealed class StalkerVodResult {
    data class Success(
        val items: List<StalkerVodItem>,
        val totalItems: Int,
        val page: Int,
        val maxPageItems: Int,
        val token: String
    ) : StalkerVodResult()

    data class AuthError(val message: String) : StalkerVodResult()
    data class NetworkError(val message: String) : StalkerVodResult()
}

@Immutable
data class StalkerVodUiState(
    val endpointUrl: String = StalkerVodDefaults.DEFAULT_ENDPOINT_URL,
    val macAddress: String = "",
    val token: String = "",
    val isConnected: Boolean = false,
    val isLoading: Boolean = false,
    val isResolvingPlayback: Boolean = false,
    val items: List<StalkerVodItem> = emptyList(),
    val totalItems: Int = 0,
    val currentPage: Int = 351,
    val maxPageItems: Int = 14,
    val errorMessage: String? = null,
    val isAuthError: Boolean = false,
    val statusMessage: String? = null
)
