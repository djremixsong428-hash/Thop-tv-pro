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
import com.example.ui.theme.TvBadgeRed
import com.example.ui.theme.TvBrandOrange
import com.example.ui.theme.TvFocusRing
import com.example.ui.theme.TvGlassBarBg
import com.example.ui.theme.TvGlassBorder
import com.example.ui.theme.TvGlassChipBg
import com.example.ui.theme.TvGlassTabSelected
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PrimaryNavTabs = listOf(
    TopNavTab.FOR_YOU to R.string.nav_home_short,
    TopNavTab.DIGITAL_TV to R.string.nav_live_short,
    TopNavTab.MOVIES to R.string.nav_movies,
    TopNavTab.ZDK_SERIALS to R.string.nav_tv_serials,
    TopNavTab.SHOWS to R.string.nav_serials_short,
    TopNavTab.MUSIC to R.string.nav_music,
    TopNavTab.KIDS to R.string.nav_kids,
    TopNavTab.SPORTS to R.string.nav_sports,
    TopNavTab.FAVORITES to R.string.nav_favorites
)

private val TopNavOverlayBrush = Brush.verticalGradient(
    0.0f to TvObsidian.copy(alpha = 0.72f),
    0.7f to TvObsidian.copy(alpha = 0.34f),
    1.0f to Color.Transparent
)
private val NavPillShape = RoundedCornerShape(50)
private val NavIconScaleAnim = tween<Float>(durationMillis = 65)
private val NavFocusedGlassBg = Color.White.copy(alpha = 0.22f)

/**
 * Floating translucent glass top launcher bar with wordmark, embedded search,
 * pill tabs, live clock, quick TV shortcut pills, and settings gear.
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
            .padding(horizontal = 20.dp, vertical = 6.dp)
    ) {
        val showClock = maxWidth >= 680.dp
        val showSecondaryPill = maxWidth >= 780.dp

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left stylized italic wordmark matching the sleek TV launcher aesthetic
            val wordmark = remember {
                buildAnnotatedString {
                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.ExtraBold)) {
                        append("Thop")
                    }
                    withStyle(
                        SpanStyle(
                            brush = Brush.linearGradient(listOf(TvBrandOrange, TvBadgeRed)),
                            fontWeight = FontWeight.Black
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
                    fontSize = 19.sp,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = (-0.5).sp,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.weight(0.35f, fill = true))

            // Center frosted smoky glass pill with embedded search icon + nav tabs
            Row(
                modifier = Modifier
                    .weight(4.5f, fill = false)
                    .clip(NavPillShape)
                    .background(TvGlassBarBg)
                    .border(1.dp, TvGlassBorder, NavPillShape)
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                EmbeddedSearchButton(
                    selected = selectedTab == TopNavTab.SEARCH,
                    downFocusRequester = downFocusRequester,
                    onClick = { onSelectTab(TopNavTab.SEARCH) }
                )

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

            Spacer(modifier = Modifier.weight(0.35f, fill = true))

            // Right utility cluster: live clock + quick pill buttons + gear icon
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showClock) {
                    Text(
                        text = clockText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = TvTextSecondary,
                        maxLines = 1
                    )
                }

                NavShortcutPill(
                    label = stringResource(R.string.nav_classic_tv),
                    selected = selectedTab == TopNavTab.DIGITAL_TV,
                    testTag = "top_nav_live_shortcut",
                    downFocusRequester = downFocusRequester,
                    onClick = { onSelectTab(TopNavTab.DIGITAL_TV) }
                )

                if (showSecondaryPill) {
                    NavShortcutPill(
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
private fun EmbeddedSearchButton(
    selected: Boolean,
    downFocusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val bgColor = when {
        selected -> TvGlassTabSelected
        isFocused -> NavFocusedGlassBg
        else -> Color.Transparent
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .focusProperties {
                if (downFocusRequester != null) down = downFocusRequester
            }
            .onFocusChanged { isFocused = it.isFocused }
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("top_nav_search"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(bgColor)
                .border(
                    width = if (isFocused) 1.5.dp else 0.dp,
                    color = if (isFocused) TvFocusRing else Color.Transparent,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = stringResource(R.string.cd_search),
                tint = TvTextPrimary,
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
    val bgColor = when {
        selected -> TvGlassTabSelected
        isFocused -> NavFocusedGlassBg
        else -> Color.Transparent
    }
    val textColor = if (selected || isFocused) TvTextPrimary else TvTextSecondary

    Box(
        modifier = modifier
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
                .background(bgColor)
                .border(
                    width = if (isFocused) 1.5.dp else 0.dp,
                    color = if (isFocused) TvFocusRing else Color.Transparent,
                    shape = NavPillShape
                )
                .padding(horizontal = 13.dp),
            contentAlignment = Alignment.Center
        ) {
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

@Composable
private fun NavShortcutPill(
    label: String,
    selected: Boolean,
    testTag: String,
    downFocusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val bgColor = when {
        selected -> TvGlassTabSelected
        isFocused -> NavFocusedGlassBg
        else -> TvGlassChipBg
    }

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
                .background(bgColor)
                .border(
                    width = if (isFocused) 1.5.dp else 1.dp,
                    color = if (isFocused) TvFocusRing else TvGlassBorder,
                    shape = NavPillShape
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = TvTextPrimary,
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
        selected -> TvGlassTabSelected
        isFocused -> NavFocusedGlassBg
        else -> TvGlassChipBg
    }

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
                .size(36.dp)
                .clip(CircleShape)
                .background(circleColor)
                .border(
                    width = if (isFocused) 2.dp else 1.dp,
                    color = if (isFocused) TvFocusRing else TvGlassBorder,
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
