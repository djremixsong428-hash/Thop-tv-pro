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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.DevicePerformanceProfile
import com.example.data.model.TopNavTab
import com.example.ui.theme.TvBrandOrange
import com.example.ui.theme.TvFocusRing
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvScrimDeep
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class PrimaryNavItem(
    val tab: TopNavTab,
    val labelRes: Int
)

private val PrimaryNavItems = listOf(
    PrimaryNavItem(TopNavTab.FOR_YOU, R.string.nav_home_short),
    PrimaryNavItem(TopNavTab.DIGITAL_TV, R.string.nav_live_short),
    PrimaryNavItem(TopNavTab.MOVIES, R.string.nav_movies),
    PrimaryNavItem(TopNavTab.SHOWS, R.string.nav_serials_short),
    PrimaryNavItem(TopNavTab.FAVORITES, R.string.nav_favorites)
)

private val TopNavOverlayBrush = Brush.verticalGradient(
    0.0f to TvScrimDeep.copy(alpha = 0.62f),
    0.72f to TvObsidian.copy(alpha = 0.22f),
    1.0f to Color.Transparent
)
private val NavGlassCapsuleBg = Color.Black.copy(alpha = 0.44f)
private val NavGlassCapsuleBorder = Color.White.copy(alpha = 0.14f)
private val ActiveTabGlassFill = Color.White.copy(alpha = 0.24f)
private val FocusedTabGlassFill = Color.White.copy(alpha = 0.16f)
private val NavPillShape = RoundedCornerShape(50)
private val NavIconScaleAnim = tween<Float>(durationMillis = 70)

/**
 * Dark transparent glass floating top navigation bar matching the reference 16:9 TV design.
 * Keeps every existing app section (Search, Home, Live TV, Movies, Serials, Favourites,
 * Catch Up, Shows/Channels, Settings) wired with crisp D-pad focus navigation.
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
            .padding(horizontal = 36.dp, vertical = 10.dp)
    ) {
        val showClock = maxWidth >= 700.dp
        val showUtilityPills = maxWidth >= 960.dp

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left slanted two-tone brand wordmark (keeps official app name "Thop TV")
            val wordmark = remember {
                buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontStyle = FontStyle.Italic
                        )
                    ) {
                        append("Thop")
                    }
                    withStyle(
                        SpanStyle(
                            color = TvBrandOrange,
                            fontWeight = FontWeight.ExtraBold,
                            fontStyle = FontStyle.Italic
                        )
                    ) {
                        append("TV")
                    }
                }
            }
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .focusProperties { canFocus = false }
                    .clickable { onSelectTab(TopNavTab.FOR_YOU) }
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = wordmark,
                    fontSize = 22.sp,
                    letterSpacing = (-0.6).sp,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.weight(1f, fill = true))

            // Center frosted dark glass capsule with Search + clean text tabs
            Row(
                modifier = Modifier
                    .weight(8f, fill = false)
                    .clip(NavPillShape)
                    .background(NavGlassCapsuleBg)
                    .border(1.dp, NavGlassCapsuleBorder, NavPillShape)
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                NavCapsuleIconButton(
                    icon = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.cd_search),
                    selected = selectedTab == TopNavTab.SEARCH,
                    testTag = "top_nav_search",
                    downFocusRequester = downFocusRequester,
                    onClick = { onSelectTab(TopNavTab.SEARCH) }
                )

                PrimaryNavItems.forEach { item ->
                    val isSelected = selectedTab == item.tab
                    NavPillTab(
                        label = stringResource(item.labelRes),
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

            // Right utility cluster: Clock + frosted quick section pills + circular Settings icon
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showClock) {
                    Text(
                        text = clockText,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.2.sp
                        ),
                        color = TvTextSecondary.copy(alpha = 0.85f),
                        maxLines = 1,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }
                if (showUtilityPills) {
                    NavGlassActionPill(
                        label = stringResource(R.string.nav_catch_up_short),
                        selected = selectedTab == TopNavTab.CATCH_UP,
                        testTag = "top_nav_${TopNavTab.CATCH_UP.route}",
                        downFocusRequester = downFocusRequester,
                        onClick = { onSelectTab(TopNavTab.CATCH_UP) }
                    )
                }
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
private fun NavCapsuleIconButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    testTag: String,
    downFocusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .size(48.dp)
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
                .background(
                    when {
                        selected -> ActiveTabGlassFill
                        isFocused -> FocusedTabGlassFill
                        else -> Color.Transparent
                    }
                )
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
                tint = if (selected || isFocused) TvTextPrimary else TvTextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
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
    val scaleState = if (DevicePerformanceProfile.isConstrainedDevice) {
        null
    } else {
        animateFloatAsState(
            targetValue = if (isFocused) 1.03f else 1f,
            animationSpec = NavIconScaleAnim,
            label = "navTabScale"
        )
    }
    val textColor = if (selected || isFocused) TvTextPrimary else TvTextSecondary.copy(alpha = 0.88f)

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
        Box(
            modifier = Modifier
                .height(36.dp)
                .clip(NavPillShape)
                .background(
                    when {
                        selected -> ActiveTabGlassFill
                        isFocused -> FocusedTabGlassFill
                        else -> Color.Transparent
                    }
                )
                .border(
                    width = if (isFocused) 1.5.dp else 0.dp,
                    color = if (isFocused) TvFocusRing else Color.Transparent,
                    shape = NavPillShape
                )
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = textColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun NavGlassActionPill(
    label: String,
    selected: Boolean,
    testTag: String,
    downFocusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .height(48.dp)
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
        Box(
            modifier = Modifier
                .height(36.dp)
                .clip(NavPillShape)
                .background(
                    when {
                        selected -> ActiveTabGlassFill
                        isFocused -> FocusedTabGlassFill
                        else -> NavGlassCapsuleBg
                    }
                )
                .border(
                    width = if (isFocused) 1.5.dp else 1.dp,
                    color = if (isFocused) TvFocusRing else NavGlassCapsuleBorder,
                    shape = NavPillShape
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected || isFocused) TvTextPrimary else TvTextSecondary,
                maxLines = 1
            )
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
            targetValue = if (isFocused) 1.06f else 1f,
            animationSpec = NavIconScaleAnim,
            label = "navIconScale"
        )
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
                .size(36.dp)
                .clip(CircleShape)
                .background(
                    when {
                        selected -> ActiveTabGlassFill
                        isFocused -> FocusedTabGlassFill
                        else -> NavGlassCapsuleBg
                    }
                )
                .border(
                    width = if (isFocused) 1.5.dp else 1.dp,
                    color = if (isFocused) TvFocusRing else NavGlassCapsuleBorder,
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
