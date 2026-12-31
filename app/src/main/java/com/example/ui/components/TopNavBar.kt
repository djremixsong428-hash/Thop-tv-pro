package com.example.ui.components

import android.view.KeyEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.TopNavTab
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvPurpleBright
import com.example.ui.theme.TvPurplePrimary
import com.example.ui.theme.TvScrimDeep
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class TopBarTabItem(
    val tab: TopNavTab,
    val label: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector
)

private val TopBarTabs = listOf(
    TopBarTabItem(TopNavTab.FOR_YOU, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    TopBarTabItem(TopNavTab.DIGITAL_TV, "Live TV", Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
    TopBarTabItem(TopNavTab.MOVIES, "Movies", Icons.Filled.Movie, Icons.Outlined.Movie),
    TopBarTabItem(TopNavTab.SHOWS, "TV Serial", Icons.Filled.Tv, Icons.Outlined.Tv)
)

private val TopNavGradient = Brush.verticalGradient(
    0.0f to TvScrimDeep.copy(alpha = 0.96f),
    0.75f to TvObsidian.copy(alpha = 0.90f),
    1.0f to TvObsidian.copy(alpha = 0.0f)
)

private val NavPillShape = RoundedCornerShape(10.dp)

/**
 * Exact My OTT Smart TV top navigation bar matching the reference design:
 * [Purple Play Logo + My OTT]   [Home pill] [Live TV] [Movies] [TV Serial]   [Search] [Settings] [12:30 PM]
 */
@Composable
fun TvTopNavBar(
    selectedTab: TopNavTab,
    onSelectTab: (TopNavTab) -> Unit,
    modifier: Modifier = Modifier,
    activeTabFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    onNavigateDown: (() -> Boolean)? = null
) {
    val scrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current
    var clockText by remember { mutableStateOf(formatCurrentTime()) }

    LaunchedEffect(Unit) {
        while (true) {
            clockText = formatCurrentTime()
            delay(30_000L)
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(TopNavGradient)
            .statusBarsPadding()
            .windowInsetsPadding(
                WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Horizontal)
            )
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown &&
                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                ) {
                    val handled = onNavigateDown?.invoke() == true ||
                        (downFocusRequester != null && runCatching {
                            downFocusRequester.requestFocus()
                        }.isSuccess) ||
                        focusManager.moveFocus(FocusDirection.Down)
                    if (handled) return@onPreviewKeyEvent true
                }
                false
            }
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Left: Purple rounded-square Play logo + "My OTT"
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .focusProperties { canFocus = false }
                .clickable { onSelectTab(TopNavTab.FOR_YOU) }
                .padding(end = 8.dp)
                .testTag("top_nav_brand")
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(TvPurpleBright, TvPurplePrimary)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "My OTT",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = "My OTT",
                color = TvTextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
                maxLines = 1
            )
        }

        // Center-left: Horizontal nav tabs with icons (Home, Live TV, Movies, TV Serial)
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(scrollState),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TopBarTabs.forEach { item ->
                val isSelected = selectedTab == item.tab ||
                    (item.tab == TopNavTab.SHOWS && selectedTab == TopNavTab.ZDK_SERIALS)
                TopBarTabPill(
                    label = item.label,
                    icon = if (isSelected) item.activeIcon else item.inactiveIcon,
                    selected = isSelected,
                    testTag = "top_nav_${item.tab.route}",
                    modifier = if (isSelected && activeTabFocusRequester != null) {
                        Modifier.focusRequester(activeTabFocusRequester)
                    } else {
                        Modifier
                    },
                    downFocusRequester = downFocusRequester,
                    onClick = { onSelectTab(item.tab) }
                )
            }
        }

        // Right cluster: Search icon + Settings gear icon + Clock
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TopBarIconAction(
                icon = Icons.Filled.Search,
                contentDescription = stringResource(R.string.cd_search),
                selected = selectedTab == TopNavTab.SEARCH,
                testTag = "top_nav_search",
                downFocusRequester = downFocusRequester,
                onClick = { onSelectTab(TopNavTab.SEARCH) }
            )
            TopBarIconAction(
                icon = if (selectedTab == TopNavTab.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.nav_settings),
                selected = selectedTab == TopNavTab.SETTINGS,
                testTag = "top_nav_settings",
                downFocusRequester = downFocusRequester,
                onClick = { onSelectTab(TopNavTab.SETTINGS) }
            )
            Text(
                text = clockText,
                color = TvTextPrimary.copy(alpha = 0.92f),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.padding(start = 6.dp, end = 4.dp)
            )
        }
    }
}

@Composable
private fun TopBarTabPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    downFocusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1.0f,
        animationSpec = spring(stiffness = 500f),
        label = "topTabScale"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> TvPurplePrimary
            focused -> Color.White.copy(alpha = 0.16f)
            else -> Color.Transparent
        },
        animationSpec = tween(140),
        label = "topTabBg"
    )
    val borderColor = when {
        focused -> Color.White
        selected -> TvPurpleBright.copy(alpha = 0.65f)
        else -> Color.Transparent
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .padding(vertical = 5.dp)
            .clip(NavPillShape)
            .background(bgColor)
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = borderColor,
                shape = NavPillShape
            )
            .onFocusChanged { focused = it.isFocused }
            .then(
                if (downFocusRequester != null) {
                    Modifier.focusProperties { down = downFocusRequester }
                } else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected || focused) Color.White else TvTextSecondary.copy(alpha = 0.85f),
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            color = if (selected || focused) Color.White else TvTextSecondary,
            fontSize = 14.sp,
            fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun TopBarIconAction(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    testTag: String,
    downFocusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.1f else 1.0f,
        animationSpec = spring(stiffness = 500f),
        label = "topIconScale"
    )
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
                if (downFocusRequester != null) {
                    Modifier.focusProperties { down = downFocusRequester }
                } else Modifier
            )
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(
                    when {
                        selected -> TvPurplePrimary
                        focused -> Color.White.copy(alpha = 0.2f)
                        else -> Color.Transparent
                    }
                )
                .border(
                    width = if (focused) 1.5.dp else 0.dp,
                    color = if (focused) Color.White else Color.Transparent,
                    shape = CircleShape
                )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun formatCurrentTime(): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
