package com.example.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class AuthorizedMovieItem(
    val id: String,
    val title: String,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val category: String = "",
    val language: String = "",
    val year: String = "",
    val duration: String = "",
    val description: String = "",
    val streamUrl: String? = null
)

sealed interface AuthorizedMoviesFeedState {
    data object NotConfigured : AuthorizedMoviesFeedState
    data object Loading : AuthorizedMoviesFeedState
    data class Loaded(
        val movies: List<AuthorizedMovieItem>,
        val categories: List<String> = emptyList(),
        val fromCache: Boolean,
        val isStaleCache: Boolean = false,
        val sourceUrl: String,
        val lastUpdatedMs: Long
    ) : AuthorizedMoviesFeedState

    data class Error(
        val title: String,
        val message: String,
        val sourceUrl: String,
        val httpCode: Int? = null,
        val isAccessBlocked: Boolean = false
    ) : AuthorizedMoviesFeedState
}

@Immutable
data class AuthorizedMoviesUiState(
    val feedUrl: String = "",
    val loadState: AuthorizedMoviesFeedState = AuthorizedMoviesFeedState.NotConfigured,
    val selectedCategory: String? = null,
    val searchQuery: String = "",
    val selectedMovie: AuthorizedMovieItem? = null,
    val isRefreshing: Boolean = false
)
