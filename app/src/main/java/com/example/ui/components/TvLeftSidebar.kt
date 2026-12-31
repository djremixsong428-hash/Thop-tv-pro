package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.TopNavTab
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvPurpleBright
import com.example.ui.theme.TvPurplePrimary
import com.example.ui.theme.TvTextSecondary

private data class SidebarItem(
    val tab: TopNavTab,
    val contentDescription: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector
)

private val SidebarItems = listOf(
    SidebarItem(TopNavTab.FOR_YOU, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    SidebarItem(TopNavTab.DIGITAL_TV, "Live TV", Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
    SidebarItem(TopNavTab.MOVIES, "Movies", Icons.Filled.Movie, Icons.Outlined.Movie),
    SidebarItem(TopNavTab.SHOWS, "TV Serial", Icons.Filled.Tv, Icons.Outlined.Tv),
    SidebarItem(TopNavTab.FAVORITES, "Favorites", Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder),
    SidebarItem(TopNavTab.STALKER_VOD, "Portal VOD", Icons.Filled.GridView, Icons.Outlined.GridView)
)

val TvSidebarWidth = 60.dp

/**
 * Compact left vertical icon rail matching the exact My OTT Smart TV reference screenshot.
 */
@Composable
fun TvLeftSidebar(
    selectedTab: TopNavTab,
    onSelectTab: (TopNavTab) -> Unit,
    rightFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(TvSidebarWidth)
            .fillMaxHeight()
            .background(TvObsidian.copy(alpha = 0.94f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(top = 74.dp, bottom = 16.dp)
            .testTag("tv_left_sidebar"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SidebarItems.forEach { item ->
            val isSelected = selectedTab == item.tab ||
                (item.tab == TopNavTab.SHOWS && selectedTab == TopNavTab.ZDK_SERIALS)
            SidebarIconButton(
                icon = if (isSelected) item.activeIcon else item.inactiveIcon,
                contentDescription = item.contentDescription,
                selected = isSelected,
                testTag = "sidebar_${item.tab.route}",
                rightFocusRequester = rightFocusRequester,
                onClick = { onSelectTab(item.tab) }
            )
        }
        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SidebarIconButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    testTag: String,
    rightFocusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.08f else 1.0f,
        animationSpec = spring(stiffness = 500f),
        label = "sidebarIconScale"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> TvPurplePrimary
            focused -> Color.White.copy(alpha = 0.16f)
            else -> Color.Transparent
        },
        animationSpec = tween(140),
        label = "sidebarIconBg"
    )
    val borderColor = when {
        focused -> Color.White
        selected -> TvPurpleBright.copy(alpha = 0.7f)
        else -> Color.Transparent
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .then(
                if (rightFocusRequester != null) {
                    Modifier.focusProperties { right = rightFocusRequester }
                } else Modifier
            )
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bgColor)
                .border(
                    width = if (focused) 1.5.dp else 1.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(12.dp)
                )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (selected || focused) Color.White else TvTextSecondary.copy(alpha = 0.75f),
                modifier = Modifier.size(21.dp)
            )
        }
    }
}
