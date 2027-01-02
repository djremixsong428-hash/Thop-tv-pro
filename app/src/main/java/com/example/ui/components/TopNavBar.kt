package com.example.ui.components

import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.TopNavTab
import com.example.ui.theme.TvCyanAccent
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvOrangeAccent
import com.example.ui.theme.TvSurfaceElevated
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class NextGenTabItem(
    val tab: TopNavTab,
    val label: String
)

private val NextGenNavTabs = listOf(
    NextGenTabItem(TopNavTab.FOR_YOU, "Home"),
    NextGenTabItem(TopNavTab.DIGITAL_TV, "DISH TV"),
    NextGenTabItem(TopNavTab.MUSIC, "Music"),
    NextGenTabItem(TopNavTab.MOVIES, "Movies"),
    NextGenTabItem(TopNavTab.SHOWS, "Serials"),
    NextGenTabItem(TopNavTab.ANIME, "Anime"),
    NextGenTabItem(TopNavTab.FAVORITES, "Favourites")
)

private val SourceOptions = listOf(
    "DISH TV" to TopNavTab.DIGITAL_TV,
    "Portal VOD" to TopNavTab.STALKER_VOD,
    "Movies" to TopNavTab.MOVIES,
    "Serials" to TopNavTab.SHOWS
)

private val TopNavOverlayBrush = Brush.verticalGradient(
    0.0f to TvObsidian.copy(alpha = 0.88f),
    0.72f to TvObsidian.copy(alpha = 0.42f),
    1.0f to Color.Transparent
)

private val GlassCapsuleShape = RoundedCornerShape(50)
private val GlassCapsuleBg = Color(0x661C2026)
private val GlassCapsuleBorder = Color.White.copy(alpha = 0.22f)

/**
 * NextGen TV Top Bar (48.dp horizontal safe margin on TV):
 * - Left: italic bold "NextGen TV" brand wordmark (white + cyan/orange TV accent)
 * - Center: translucent glassmorphic pill bar with Search icon + category tabs
 * - Right: Live clock, "Classic TV" mode pill, "DISH TV ▼" source dropdown, circular Settings icon
 */
@Composable
fun TvTopNavBar(
    selectedTab: TopNavTab,
    onSelectTab: (TopNavTab) -> Unit,
    modifier: Modifier = Modifier,
    activeSourceLabel: String = "DISH TV",
    onSelectSource: (String, TopNavTab) -> Unit = { _, tab -> onSelectTab(tab) },
    onClassicTvClick: () -> Unit = { onSelectTab(TopNavTab.DIGITAL_TV) },
    activeTabFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    onNavigateDown: (() -> Boolean)? = null
) {
    val scrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current
    var clockText by remember { mutableStateOf(formatCurrentTime()) }
    var showSourceMenu by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            clockText = formatCurrentTime()
            delay(30_000L)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(50f)
            .background(TopNavOverlayBrush)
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
    ) {
        val isWideTv = maxWidth >= 900.dp
        val horizontalMargin = if (isWideTv) 48.dp else 20.dp
        val showModePills = maxWidth >= 980.dp
        val showClock = maxWidth >= 680.dp
        val pillRowFocus = remember { FocusRequester() }
        val settingsFocus = remember { FocusRequester() }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(50f)
                .focusGroup()
                .padding(horizontal = horizontalMargin, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left: "NextGen TV" italic bold logo (white + cyan/orange TV accent)
            val wordmark = remember {
                buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontStyle = FontStyle.Italic
                        )
                    ) {
                        append("NextGen ")
                    }
                    withStyle(
                        SpanStyle(
                            brush = Brush.linearGradient(listOf(TvCyanAccent, TvOrangeAccent)),
                            fontWeight = FontWeight.Black,
                            fontStyle = FontStyle.Italic
                        )
                    ) {
                        append("TV")
                    }
                }
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .focusProperties { canFocus = false }
                    .clickable { onSelectTab(TopNavTab.FOR_YOU) }
                    .padding(horizontal = 4.dp)
                    .testTag("top_nav_brand"),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = wordmark,
                    fontSize = if (isWideTv) 22.sp else 18.sp,
                    letterSpacing = (-0.5).sp,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.weight(0.5f, fill = true))

            // Center: Translucent glassmorphic pill bar with Search icon + tabs
            Row(
                modifier = Modifier
                    .weight(6f, fill = false)
                    .focusRequester(pillRowFocus)
                    .clip(GlassCapsuleShape)
                    .background(GlassCapsuleBg)
                    .border(1.dp, GlassCapsuleBorder, GlassCapsuleShape)
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                TopNavIconPill(
                    icon = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.cd_search),
                    selected = selectedTab == TopNavTab.SEARCH,
                    testTag = "top_nav_search",
                    downFocusRequester = downFocusRequester,
                    onClick = { onSelectTab(TopNavTab.SEARCH) }
                )

                NextGenNavTabs.forEachIndexed { index, item ->
                    val isSelected = selectedTab == item.tab ||
                        (item.tab == TopNavTab.SHOWS && selectedTab == TopNavTab.ZDK_SERIALS)
                    val isLastItem = index == NextGenNavTabs.lastIndex
                    NextGenNavPillTab(
                        label = item.label,
                        selected = isSelected,
                        testTag = "top_nav_${item.tab.route}",
                        modifier = Modifier
                            .then(
                                if (isSelected && activeTabFocusRequester != null) {
                                    Modifier.focusRequester(activeTabFocusRequester)
                                } else {
                                    Modifier
                                }
                            )
                            .then(
                                if (isLastItem && !showModePills) {
                                    Modifier.focusProperties { right = settingsFocus }
                                } else {
                                    Modifier
                                }
                            ),
                        downFocusRequester = downFocusRequester,
                        onClick = { onSelectTab(item.tab) }
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.5f, fill = true))

            // Right: Live clock, Classic TV mode pill, DISH TV ▼ source dropdown, circular Settings icon
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showClock) {
                    Text(
                        text = clockText,
                        color = TvTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.padding(end = 2.dp)
                    )
                }

                if (showModePills) {
                    UtilityGlassPill(
                        label = "Classic TV",
                        showDropdown = false,
                        testTag = "top_nav_classic_tv",
                        downFocusRequester = downFocusRequester,
                        onClick = onClassicTvClick
                    )

                    Box {
                        UtilityGlassPill(
                            label = activeSourceLabel,
                            showDropdown = true,
                            testTag = "top_nav_source_dropdown",
                            downFocusRequester = downFocusRequester,
                            onClick = { showSourceMenu = true }
                        )
                        DropdownMenu(
                            expanded = showSourceMenu,
                            onDismissRequest = { showSourceMenu = false },
                            containerColor = TvSurfaceElevated,
                            border = BorderStroke(1.dp, TvCyanAccent.copy(alpha = 0.45f))
                        ) {
                            SourceOptions.forEach { (label, targetTab) ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = label,
                                            color = if (label == activeSourceLabel) TvCyanAccent else TvTextPrimary,
                                            fontWeight = if (label == activeSourceLabel) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    onClick = {
                                        showSourceMenu = false
                                        onSelectSource(label, targetTab)
                                    }
                                )
                            }
                        }
                    }
                }

                CircularSettingsButton(
                    selected = selectedTab == TopNavTab.SETTINGS,
                    testTag = "top_nav_settings",
                    focusRequester = settingsFocus,
                    leftFocusRequester = if (!showModePills) pillRowFocus else null,
                    downFocusRequester = downFocusRequester,
                    onClick = { onSelectTab(TopNavTab.SETTINGS) }
                )
            }
        }
    }
}

@Composable
private fun NextGenNavPillTab(
    label: String,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    downFocusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    var lastClickMs by remember { mutableLongStateOf(-1L) }
    val interactionSource = remember { MutableInteractionSource() }
    val triggerSelect = {
        val now = SystemClock.uptimeMillis()
        if (lastClickMs < 0L || now - lastClickMs > 300L) {
            lastClickMs = now
            Log.d("NextGenTV", "Tab clicked: $label")
            onClick()
        }
    }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.06f else 1.0f,
        animationSpec = spring(stiffness = 500f),
        label = "ngTabScale"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> Color(0xFF4A515A)
            focused -> Color.White.copy(alpha = 0.92f)
            else -> Color.Transparent
        },
        animationSpec = tween(130),
        label = "ngTabBg"
    )
    val borderColor = when {
        focused -> TvCyanAccent
        else -> Color.Transparent
    }
    val textColor = when {
        selected -> Color.White
        focused -> Color.Black
        else -> Color(0xFFD0D5DD)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(GlassCapsuleShape)
            .background(bgColor)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = borderColor,
                shape = GlassCapsuleShape
            )
            .onFocusChanged { focused = it.isFocused }
            .then(
                if (downFocusRequester != null) {
                    Modifier.focusProperties { down = downFocusRequester }
                } else Modifier
            )
            .onPreviewKeyEvent { event ->
                val isSelectKey = event.key == Key.DirectionCenter ||
                    event.key == Key.Enter ||
                    event.key == Key.NumPadEnter
                if (isSelectKey && event.type == KeyEventType.KeyUp) {
                    triggerSelect()
                    true
                } else {
                    false
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                role = Role.Tab,
                onClick = triggerSelect
            )
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun TopNavIconPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    selected: Boolean,
    testTag: String,
    downFocusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.08f else 1.0f,
        animationSpec = spring(stiffness = 500f),
        label = "ngIconPillScale"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(42.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(
                when {
                    selected -> Color.White.copy(alpha = 0.94f)
                    focused -> TvCyanAccent.copy(alpha = 0.28f)
                    else -> Color.Transparent
                }
            )
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) TvCyanAccent else Color.Transparent,
                shape = CircleShape
            )
            .onFocusChanged { focused = it.isFocused }
            .then(
                if (downFocusRequester != null) {
                    Modifier.focusProperties { down = downFocusRequester }
                } else Modifier
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) TvObsidian else Color.White,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun UtilityGlassPill(
    label: String,
    showDropdown: Boolean,
    testTag: String,
    downFocusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.06f else 1.0f,
        animationSpec = spring(stiffness = 500f),
        label = "ngUtilScale"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(GlassCapsuleShape)
            .background(if (focused) TvCyanAccent.copy(alpha = 0.24f) else GlassCapsuleBg)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) TvCyanAccent else GlassCapsuleBorder,
                shape = GlassCapsuleShape
            )
            .onFocusChanged { focused = it.isFocused }
            .then(
                if (downFocusRequester != null) {
                    Modifier.focusProperties { down = downFocusRequester }
                } else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            color = TvTextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        if (showDropdown) {
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint = TvCyanAccent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun CircularSettingsButton(
    selected: Boolean,
    testTag: String,
    focusRequester: FocusRequester,
    leftFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    var lastTriggerMs by remember { mutableLongStateOf(-1L) }
    val triggerSettings = {
        val now = SystemClock.uptimeMillis()
        if (lastTriggerMs < 0L || now - lastTriggerMs > 300L) {
            lastTriggerMs = now
            Log.d("NextGenTV", "Settings clicked")
            onClick()
        }
    }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.12f else 1.0f,
        animationSpec = spring(stiffness = 500f),
        label = "ngSettingsScale"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .focusRequester(focusRequester)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .focusProperties {
                if (leftFocusRequester != null) left = leftFocusRequester
                if (downFocusRequester != null) down = downFocusRequester
            }
            .onPreviewKeyEvent { event ->
                val isSelectKey = event.key == Key.DirectionCenter ||
                    event.key == Key.Enter ||
                    event.key == Key.NumPadEnter
                if (isSelectKey && event.type == KeyEventType.KeyUp) {
                    triggerSettings()
                    true
                } else {
                    false
                }
            }
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = triggerSettings)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    when {
                        selected -> TvCyanAccent
                        focused -> TvCyanAccent.copy(alpha = 0.28f)
                        else -> GlassCapsuleBg
                    }
                )
                .border(
                    width = if (focused) 2.dp else 1.dp,
                    color = if (focused) Color.White else GlassCapsuleBorder,
                    shape = CircleShape
                )
        ) {
            Icon(
                imageVector = if (selected) Icons.Filled.Settings else Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.nav_settings),
                tint = if (selected) TvObsidian else Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun formatCurrentTime(): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
