package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ContentType
import com.example.data.model.LibraryItem
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.contentTypeIcon
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

@Composable
fun FavoritesScreen(
    favorites: List<LibraryItem>,
    onOpenItem: (LibraryItem) -> Unit,
    onRemoveFavorite: (LibraryItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
            .navigationBarsPadding()
            .padding(top = 90.dp, start = 24.dp, end = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.section_favorites),
                style = MaterialTheme.typography.headlineLarge,
                color = TvTextPrimary
            )
            Text(
                text = "${favorites.size} saved",
                style = MaterialTheme.typography.labelLarge,
                color = TvTextSecondary
            )
        }
        Spacer(modifier = Modifier.height(16.dp))

        if (favorites.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.Favorite,
                title = "No Favorites Saved",
                subtitle = stringResource(R.string.empty_favorites_body)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 188.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 32.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(favorites, key = { "${it.contentType.key}_${it.id}" }, contentType = { "favorite_card" }) { item ->
                    MediaPosterCard(
                        title = item.title,
                        subtitle = item.subtitle,
                        imageUrl = item.imageUrl,
                        badgeText = item.contentType.name.replace('_', ' '),
                        isLive = item.contentType == ContentType.LIVE,
                        cardWidth = 200.dp,
                        fallbackIcon = contentTypeIcon(item.contentType),
                        isFavorite = true,
                        onFavoriteClick = { onRemoveFavorite(item) },
                        testTag = "favorite_grid_card_${item.id}",
                        onClick = { onOpenItem(item) }
                    )
                }
            }
        }
    }
}
