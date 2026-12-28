package com.example.ui.components

import android.view.KeyEvent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.DevicePerformanceProfile
import com.example.data.model.TopNavTab
import com.example.ui.theme.TvAccentBlue
import com.example.ui.theme.TvAccentBlueBright
import com.example.ui.theme.TvAccentCyan
import com.example.ui.theme.TvBadgeRed
import com.example.ui.theme.TvFocusRing
import com.example.ui.theme.TvGlassBarBg
import com.example.ui.theme.TvGlassBorder
import com.example.ui.theme.TvGlassChipBg
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class PrimaryNavItem(
    val tab: TopNavTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val PrimaryNavItems = listOf(
    PrimaryNavItem(TopNavTab.FOR_YOU, R.string.nav_home_short, Icons.Filled.Home, Icons.Outlined.Home),
    PrimaryNavItem(TopNavTab.DIGITAL_TV, R.string.nav_live_short, Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
    PrimaryNavItem(TopNavTab.MOVIES, R.string.nav_movies, Icons.Filled.Movie, Icons.Outlined.Movie),
    PrimaryNavItem(TopNavTab.ZDK_SERIALS, R.string.nav_tv_serials, Icons.Filled.Tv, Icons.Outlined.Tv),
    PrimaryNavItem(TopNavTab.FAVORITES, R.string.nav_favorites, Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder)
)

private val TopNavOverlayBrush = Brush.verticalGradient(
    0.0f to TvObsidian.copy(alpha = 0.72f),
    0.65f to TvObsidian.copy(alpha = 0.24f),
    1.0f to Color.Transparent
)
private val GlassBarFillBrush = Brush.verticalGradient(
    listOf(Color(0xC2132038), Color(0x9E0A1120))
)
private val GlassBarBorderBrush = Brush.verticalGradient(
    listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.22f))
)
private val ActiveTabPillBrush = Brush.verticalGradient(
    listOf(Color(0xFF4F9CFF), TvAccentBlue, Color(0xFF1D4ED8))
)
private val ActiveTabGlowBrush = Brush.horizontalGradient(
    listOf(TvAccentCyan.copy(alpha = 0.42f), TvAccentBlueBright.copy(alpha = 0.50f), TvAccentCyan.copy(alpha = 0.42f))
)
private val BrandPlayBadgeBrush = Brush.linearGradient(
    listOf(TvAccentCyan, TvAccentBlue, TvBadgeRed)
)
private val NavPillShape = RoundedCornerShape(50)
private val NavIconScaleAnim = tween<Float>(durationMillis = 70)
private val NavFocusedGlassBg = Color.White.copy(alpha = 0.18f)

/**
 * Floating translucent glass top navigation bar inspired by modern NextGen 16:9 Android TV launchers.
 * Displays brand emblem, centered glass pill (Home, Live TV, Movies, TV Serials, Favourites),
 * live clock, Wi-Fi status, Search, and Settings.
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

    BoxWithConstraints(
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
            .background(TopNavOverlayBrush)
            .statusBarsPadding()
            .windowInsetsPadding(
                WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Horizontal)
            )
            .padding(horizontal = 24.dp, vertical = 4.dp)
    ) {
        val showClock = maxWidth >= 680.dp
        val showWifi = maxWidth >= 780.dp

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left brand emblem + wordmark
            val wordmark = remember {
                buildAnnotatedString {
                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) {
                        append("Thop ")
                    }
                    withStyle(SpanStyle(color = TvAccentCyan, fontWeight = FontWeight.ExtraBold)) {
                        append("TV")
                    }
                }
            }
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .focusProperties { canFocus = false }
                    .clickable { onSelectTab(TopNavTab.FOR_YOU) }
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(BrandPlayBadgeBrush),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.cd_app_logo),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = wordmark,
                    fontSize = 18.sp,
                    letterSpacing = (-0.3).sp,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.weight(1f, fill = true))

            // Center translucent dark glass pill with specular top rim
            Row(
                modifier = Modifier
                    .weight(6f, fill = false)
                    .clip(NavPillShape)
                    .background(GlassBarFillBrush)
                    .border(1.dp, GlassBarBorderBrush, NavPillShape)
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PrimaryNavItems.forEach { item ->
                    val isSelected = selectedTab == item.tab
                    NavPillTab(
                        label = stringResource(item.labelRes),
                        icon = if (isSelected) item.selectedIcon else item.unselectedIcon,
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

            Spacer(modifier = Modifier.weight(1f, fill = true))

            // Right utility cluster: Clock, Wi-Fi indicator, Search, Settings
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (showClock) {
                    Text(
                        text = clockText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = TvTextSecondary,
                        maxLines = 1,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
                if (showWifi) {
                    Icon(
                        imageVector = Icons.Filled.Wifi,
                        contentDescription = stringResource(R.string.cd_wifi_status),
                        tint = TvTextSecondary,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(18.dp)
                    )
                }
                NavIconCircle(
                    icon = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.cd_search),
                    selected = selectedTab == TopNavTab.SEARCH,
                    testTag = "top_nav_search",
                    downFocusRequester = downFocusRequester,
                    onClick = { onSelectTab(TopNavTab.SEARCH) }
                )
                NavIconCircle(
                    icon = if (selectedTab == TopNavTab.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    selected = selectedTab == TopNavTab.SETTINGS,
                    testTag = "top_nav_settings",
                    downFocusRequester = downFocusRequester,
                    onClick = { onSelectTab(TopNavTab.SETTINGS) }
                )
            }
        }
    }
}

private fun formatCurrentTime(): String {
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
}

@Composable
private fun NavPillTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    downFocusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scaleState = if (DevicePerformanceProfile.isConstrainedDevice) {
        null
    } else {
        animateFloatAsState(
            targetValue = if (isFocused) 1.04f else 1f,
            animationSpec = NavIconScaleAnim,
            label = "navTabScale"
        )
    }
    val textColor = if (selected || isFocused) TvTextPrimary else TvTextSecondary

    Box(
        modifier = modifier
            .height(48.dp)
            .graphicsLayer {
                val s = scaleState?.value ?: 1f
                scaleX = s
                scaleY = s
            }
            .focusProperties {
                if (downFocusRequester != null) down = downFocusRequester
            }
            .onFocusChanged { isFocused = it.isFocused }
            .clip(NavPillShape)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        val pillBgModifier = when {
            selected -> Modifier.background(ActiveTabPillBrush)
            isFocused -> Modifier.background(NavFocusedGlassBg)
            else -> Modifier
        }
        val pillBorderWidth = when {
            isFocused -> 1.5.dp
            selected -> 1.dp
            else -> 0.dp
        }
        val pillBorderColor = when {
            isFocused -> TvFocusRing
            selected -> Color.White.copy(alpha = 0.48f)
            else -> Color.Transparent
        }
        Box(contentAlignment = Alignment.Center) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(horizontal = 2.dp)
                        .clip(NavPillShape)
                        .background(ActiveTabGlowBrush)
                )
            }
            Row(
                modifier = Modifier
                    .height(36.dp)
                    .clip(NavPillShape)
                    .then(pillBgModifier)
                    .border(
                        width = pillBorderWidth,
                        color = pillBorderColor,
                        shape = NavPillShape
                    )
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = textColor,
                maxLines = 1
            )
            }
        }
    }
}

@Composable
private fun NavIconCircle(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    testTag: String,
    downFocusRequester: FocusRequester? = null,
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
        selected -> TvAccentBlue
        isFocused -> NavFocusedGlassBg
        else -> Color.Transparent
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                val s = scaleState?.value ?: if (isFocused) 1.03f else 1f
                scaleX = s
                scaleY = s
            }
            .focusProperties {
                if (downFocusRequester != null) down = downFocusRequester
            }
            .onFocusChanged { isFocused = it.isFocused }
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(circleColor)
                .border(
                    width = if (isFocused) 1.5.dp else 0.dp,
                    color = if (isFocused) TvFocusRing else Color.Transparent,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = TvTextPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
