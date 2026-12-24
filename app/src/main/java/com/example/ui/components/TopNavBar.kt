package com.example.ui.components

import android.view.KeyEvent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DevicePerformanceProfile
import com.example.data.model.TopNavTab
import com.example.ui.theme.TvCardBorderHighlight
import com.example.ui.theme.TvCrimson
import com.example.ui.theme.TvFocusRing
import com.example.ui.theme.TvNavPillActiveBg
import com.example.ui.theme.TvNavPillActiveText
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvSurfaceGlass
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

private val PrimaryNavTabs = listOf(
    TopNavTab.FOR_YOU to R.string.nav_for_you,
    TopNavTab.DIGITAL_TV to R.string.nav_digital_tv,
    TopNavTab.CATCH_UP to R.string.nav_catch_up,
    TopNavTab.MOVIES to R.string.nav_movies,
    TopNavTab.SHOWS to R.string.nav_shows,
    TopNavTab.KIDS to R.string.nav_kids,
    TopNavTab.MUSIC to R.string.nav_music,
    TopNavTab.SPORTS to R.string.nav_sports
)

private val TopNavGradientBrush = Brush.verticalGradient(
    0.0f to TvObsidian,
    0.82f to TvObsidian.copy(alpha = 0.96f),
    1.0f to TvObsidian.copy(alpha = 0.0f)
)
private val NavPillShape = RoundedCornerShape(50)
private val LogoShape = RoundedCornerShape(8.dp)
private val NavIconScaleAnim = tween<Float>(durationMillis = 65)
private val NavUnfocusedBorder = Color.White.copy(alpha = 0.16f)
private val NavFocusedGlassBg = Color.White.copy(alpha = 0.22f)
private val NavAccentBorder = Color.White.copy(alpha = 0.45f)

/**
 * Floating 4K OLED glass top navigation bar with zero-lag instant D-pad switching.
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
    Row(
        modifier = modifier
            .fillMaxWidth()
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
            .background(TopNavGradientBrush)
            .statusBarsPadding()
            .windowInsetsPadding(
                WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Horizontal)
            )
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Brand icon only (no text label) — excluded from D-pad so focus stays on visible nav controls
        Image(
            painter = painterResource(R.drawable.ic_launcher_logo),
            contentDescription = stringResource(R.string.cd_app_logo),
            modifier = Modifier
                .size(38.dp)
                .clip(LogoShape)
                .border(0.75.dp, TvCardBorderHighlight, LogoShape)
                .focusProperties { canFocus = false }
                .clickable { onSelectTab(TopNavTab.FOR_YOU) }
        )

        Spacer(modifier = Modifier.width(12.dp))

        // Crisp frosted OLED glass tab capsule right beside the logo so For You sits next to it
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(NavPillShape)
                .background(TvSurfaceGlass)
                .border(1.dp, NavUnfocusedBorder, NavPillShape)
                .horizontalScroll(scrollState)
                .padding(horizontal = 4.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            PrimaryNavTabs.forEach { (tab, labelRes) ->
                val isSelected = selectedTab == tab
                NavPillTab(
                    label = stringResource(labelRes),
                    selected = isSelected,
                    testTag = "top_nav_${tab.route}",
                    modifier = if (isSelected && activeTabFocusRequester != null) {
                        Modifier.focusRequester(activeTabFocusRequester)
                    } else {
                        Modifier
                    },
                    downFocusRequester = downFocusRequester,
                    onClick = { onSelectTab(tab) }
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        // 1-click Live TV circular crimson shortcut
        NavIconCircle(
            icon = Icons.Filled.LiveTv,
            contentDescription = stringResource(R.string.cd_live_tv_shortcut),
            selected = selectedTab == TopNavTab.DIGITAL_TV,
            isAccent = true,
            testTag = "top_nav_live_shortcut",
            onClick = { onSelectTab(TopNavTab.DIGITAL_TV) }
        )

        Spacer(modifier = Modifier.width(6.dp))

        // Search icon shortcut
        NavIconCircle(
            icon = Icons.Filled.Search,
            contentDescription = stringResource(R.string.cd_search),
            selected = selectedTab == TopNavTab.SEARCH,
            testTag = "top_nav_search",
            onClick = { onSelectTab(TopNavTab.SEARCH) }
        )

        Spacer(modifier = Modifier.width(6.dp))

        // Favorites icon button
        NavIconCircle(
            icon = if (selectedTab == TopNavTab.FAVORITES) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = stringResource(R.string.cd_favorites),
            selected = selectedTab == TopNavTab.FAVORITES,
            testTag = "top_nav_favorites",
            onClick = { onSelectTab(TopNavTab.FAVORITES) }
        )

        Spacer(modifier = Modifier.width(6.dp))

        // Settings gear icon button
        NavIconCircle(
            icon = if (selectedTab == TopNavTab.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
            contentDescription = stringResource(R.string.cd_settings),
            selected = selectedTab == TopNavTab.SETTINGS,
            testTag = "top_nav_settings",
            onClick = { onSelectTab(TopNavTab.SETTINGS) }
        )
    }
}

@Composable
private fun NavPillTab(
    label: String,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    downFocusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    // Instant zero-lag color state — eliminates 16 simultaneous color animations on D-pad bursts
    val bgColor = when {
        selected -> TvNavPillActiveBg
        isFocused -> NavFocusedGlassBg
        else -> Color.Transparent
    }
    val textColor = when {
        selected -> TvNavPillActiveText
        isFocused -> TvTextPrimary
        else -> TvTextSecondary
    }

    Box(
        modifier = modifier
            .height(48.dp)
            .focusProperties {
                if (downFocusRequester != null) {
                    down = downFocusRequester
                }
            }
            .onFocusChanged { isFocused = it.isFocused }
            .clip(NavPillShape)
            .background(bgColor)
            .border(
                width = if (isFocused && !selected) 1.5.dp else 0.dp,
                color = if (isFocused && !selected) TvFocusRing else Color.Transparent,
                shape = NavPillShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun NavIconCircle(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    isAccent: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scaleState = if (DevicePerformanceProfile.isConstrainedDevice) {
        null
    } else {
        animateFloatAsState(
            targetValue = if (isFocused) 1.07f else 1f,
            animationSpec = NavIconScaleAnim,
            label = "navIconScale"
        )
    }
    val circleColor = when {
        isAccent -> TvCrimson
        selected -> TvNavPillActiveBg
        isFocused -> NavFocusedGlassBg
        else -> TvSurfaceGlass
    }
    val iconColor = when {
        isAccent -> Color.White
        selected -> TvNavPillActiveText
        else -> TvTextPrimary
    }

    // Reserve full 48.dp touch target around the visual circular icon badge
    Box(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                val s = scaleState?.value ?: if (isFocused) 1.04f else 1f
                scaleX = s
                scaleY = s
            }
            .onFocusChanged { isFocused = it.isFocused }
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(circleColor)
                .border(
                    width = if (isFocused) 2.dp else 1.dp,
                    color = if (isFocused) TvFocusRing else if (isAccent) NavAccentBorder else NavUnfocusedBorder,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconColor,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}
