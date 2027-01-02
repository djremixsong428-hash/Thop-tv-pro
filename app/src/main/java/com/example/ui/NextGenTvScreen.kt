package com.example.ui

import android.os.SystemClock
import android.util.Log
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.example.R
import com.example.data.StalkerChannel

@Immutable
private data class ChannelSwimlane(
    val key: String,
    val title: String,
    val channels: List<StalkerChannel>
)

private val TopCategoryTabs = listOf(
    "Home",
    "DISH TV",
    "Music",
    "Movies",
    "Serials",
    "Anime",
    "Favourites"
)

private val SourceDropdownOptions = listOf(
    "DISH TV",
    "Xtream Codes",
    "Portal VOD",
    "Movies",
    "Serials"
)

/**
 * NextGen TV visual screen matched to the reference screenshot:
 * - Full-bleed scenic backdrop with smooth left-to-right dark gradient scrim.
 * - Sleek glassmorphic top bar (NextGenTV wordmark, Search + category pill capsule,
 *   live clock, Classic TV pill, DISH TV ▼ dropdown, circular Settings icon).
 * - Minimalist left-aligned hero channel badge (circle + overhanging "TV" typography),
 *   frosted "▶ Watch Live" pill button, and circular "☆" Favorite toggle.
 * - Horizontal channel swimlanes ("Recently Watched Channels", "Education • 5 channels", etc.)
 *   using explicit `key` + `contentType`, 180ms debounced D-pad focus, and zero ExoPlayer inside LazyRow.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun NextGenTvScreen(
    uiState: NextGenUiState,
    onSelectCategory: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectSource: (String) -> Unit,
    onChannelFocused: (StalkerChannel) -> Unit,
    onPlayChannel: (StalkerChannel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val swimlanes = remember(
        uiState.channels,
        uiState.recentlyWatchedIds,
        uiState.favorites,
        uiState.selectedCategory
    ) {
        buildNextGenSwimlanes(uiState)
    }

    val heroChannel = uiState.focusedChannel ?: uiState.channels.firstOrNull()
    val isHeroFav = heroChannel != null && heroChannel.id in uiState.favorites
    val watchFocusRequester = remember { FocusRequester() }
    val settingsFocusRequester = remember { FocusRequester() }
    var didInitialFocus by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!didInitialFocus) {
            didInitialFocus = true
            runCatching { watchFocusRequester.requestFocus() }
        }
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_nextgen_hero_backdrop_1798451318424)
    } else null

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D12))
            .testTag("nextgen_tv_screen")
    ) {
        val isWideTv = maxWidth >= 900.dp
        val horizontalMargin = if (isWideTv) 48.dp else 20.dp
        val showRightModePills = maxWidth >= 940.dp

        // 1. Full-bleed scenic backdrop
        AsyncImage(
            model = R.drawable.img_nextgen_hero_backdrop_1798451318424,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle warm sunset glow + strong left dark slate scrim matching screenshot contrast
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xEC07090D),
                        0.32f to Color(0xCF090C12),
                        0.62f to Color(0x660B0F17),
                        1.0f to Color(0x20090C12)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x4D07090D),
                        0.28f to Color.Transparent,
                        0.72f to Color(0x4407090D),
                        1.0f to Color(0xEE07090D)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = horizontalMargin, vertical = 22.dp)
        ) {
            // 2. Glassmorphic Top Bar
            NextGenGlassTopBar(
                selectedCategory = uiState.selectedCategory,
                clockText = uiState.clockText,
                activeSourceLabel = uiState.activeSourceLabel,
                showRightModePills = showRightModePills,
                onSelectCategory = onSelectCategory,
                onOpenSearch = onOpenSearch,
                onOpenSettings = onOpenSettings,
                settingsFocusRequester = settingsFocusRequester,
                onClassicTvClick = {
                    onSelectSource("DISH TV")
                    onSelectCategory("DISH TV")
                },
                onSelectSource = onSelectSource
            )

            Spacer(modifier = Modifier.height(if (isWideTv) 12.dp else 8.dp))

            // 3 & 4. Hero Badge + Horizontal Channel Swimlanes inside one smooth scrollable LazyColumn
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(if (isWideTv) 26.dp else 18.dp),
                contentPadding = PaddingValues(top = if (isWideTv) 26.dp else 12.dp, bottom = 20.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "hero_section", contentType = "hero") {
                    HeroBadgeAndActions(
                        channel = heroChannel,
                        isFavorite = isHeroFav,
                        watchFocusRequester = watchFocusRequester,
                        onWatchLive = { heroChannel?.let(onPlayChannel) },
                        onToggleFavorite = { heroChannel?.let { onToggleFavorite(it.id) } }
                    )
                }

                when {
                    uiState.isInitialLoading && swimlanes.isEmpty() -> {
                        item(key = "loading_state", contentType = "status") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(top = 16.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = Color(0xFF60A5FA),
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = "Loading channels…",
                                    color = Color(0xFFD0D5DD),
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }

                    swimlanes.isEmpty() -> {
                        item(key = "empty_state", contentType = "status") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(top = 16.dp)
                            ) {
                                Text(
                                    text = if (uiState.selectedCategory == "Favourites") {
                                        "No favourite channels yet"
                                    } else {
                                        "No channels loaded"
                                    },
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Surface(
                                    onClick = onRetry,
                                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                                    colors = ClickableSurfaceDefaults.colors(
                                        containerColor = Color(0x5C3A404B),
                                        focusedContainerColor = Color.White,
                                        contentColor = Color.White,
                                        focusedContentColor = Color.Black
                                    ),
                                    border = ClickableSurfaceDefaults.border(
                                        focusedBorder = Border(
                                            border = BorderStroke(2.dp, Color(0xFF60A5FA)),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                    )
                                ) {
                                    Text(
                                        text = "Retry Sync",
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        items(
                            items = swimlanes,
                            key = { lane -> lane.key },
                            contentType = { "channel_swimlane" }
                        ) { lane ->
                            NextGenSwimlaneRow(
                                title = lane.title,
                                channels = lane.channels,
                                favoriteIds = uiState.favorites,
                                onChannelFocused = onChannelFocused,
                                onChannelClicked = onPlayChannel
                            )
                        }
                    }
                }
            }
        }

        // Subtle non-blocking background sync badge (only shown when syncing over cached UI)
        AnimatedVisibility(
            visible = uiState.isSilentSyncing && uiState.hasCache,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = horizontalMargin, bottom = 18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0x99141922))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                CircularProgressIndicator(
                    color = Color(0xFF60A5FA),
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "Syncing portal…",
                    color = Color(0xFFD0D5DD),
                    fontSize = 11.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun NextGenGlassTopBar(
    selectedCategory: String,
    clockText: String,
    activeSourceLabel: String,
    showRightModePills: Boolean,
    onSelectCategory: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    settingsFocusRequester: FocusRequester,
    onClassicTvClick: () -> Unit,
    onSelectSource: (String) -> Unit
) {
    var showSourceMenu by remember { mutableStateOf(false) }
    val pillRowFocus = remember { FocusRequester() }
    val classicTvFocus = remember { FocusRequester() }
    val sourceFocus = remember { FocusRequester() }
    val glassBg = Color(0x881D222B)
    val glassBorder = Color.White.copy(alpha = 0.14f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(50f)
            .focusGroup()
            .testTag("nextgen_top_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Brand logo: NextGenTV
        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic
                    )
                ) {
                    append("NextGen")
                }
                withStyle(
                    SpanStyle(
                        color = Color(0xFFFF5722),
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic
                    )
                ) {
                    append("TV")
                }
            },
            fontSize = 21.sp,
            maxLines = 1,
            modifier = Modifier.focusProperties { canFocus = false }
        )

        // Center frosted pill bar (LazyRow inside weighted Box so right controls never clip)
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center
        ) {
            LazyRow(
                modifier = Modifier
                    .focusRequester(pillRowFocus)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x661C2026))
                    .border(1.dp, glassBorder, RoundedCornerShape(50)),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "search_icon") {
                    TopPillIcon(
                        onClick = onOpenSearch,
                        testTag = "top_nav_search",
                        contentDescription = "Search",
                        icon = Icons.Default.Search,
                        background = Color.Transparent,
                        borderColor = Color.Transparent
                    )
                }

                itemsIndexed(
                    items = TopCategoryTabs,
                    key = { _, item -> item }
                ) { index, category ->
                    val isSelected = category == selectedCategory
                    val isLastItem = index == TopCategoryTabs.lastIndex
                    var isFocused by remember { mutableStateOf(false) }
                    var lastClickMs by remember { mutableLongStateOf(-1L) }
                    val interactionSource = remember { MutableInteractionSource() }
                    val triggerSelect = {
                        val now = SystemClock.uptimeMillis()
                        if (lastClickMs < 0L || now - lastClickMs > 300L) {
                            lastClickMs = now
                            Log.d("NextGenTV", "Tab clicked: $category")
                            onSelectCategory(category)
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(40.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                when {
                                    isFocused -> Color.White
                                    isSelected -> Color(0xFF4A515A)
                                    else -> Color.Transparent
                                }
                            )
                            .border(
                                width = if (isFocused) 2.dp else 0.dp,
                                color = if (isFocused) Color(0xFF60A5FA) else Color.Transparent,
                                shape = RoundedCornerShape(50)
                            )
                            .onFocusChanged { isFocused = it.isFocused }
                            .focusProperties {
                                if (isLastItem) {
                                    right = if (showRightModePills) {
                                        classicTvFocus
                                    } else {
                                        settingsFocusRequester
                                    }
                                }
                            }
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
                            .testTag("top_nav_${category.lowercase().replace(' ', '_')}")
                    ) {
                        Text(
                            text = category,
                            color = when {
                                isFocused -> Color.Black
                                isSelected -> Color.White
                                else -> Color(0xFFD0D5DD)
                            },
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Right controls: clock + Classic TV + DISH TV ▾ + Settings
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = clockText,
                color = Color(0xFFD5DAE2),
                fontSize = 13.sp,
                letterSpacing = 0.4.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier.focusProperties { canFocus = false }
            )

            if (showRightModePills) {
                RightGlassPill(
                    text = "Classic TV",
                    background = glassBg,
                    borderColor = glassBorder,
                    testTag = "top_nav_classic_tv",
                    modifier = Modifier
                        .focusRequester(classicTvFocus)
                        .focusProperties {
                            left = pillRowFocus
                            right = sourceFocus
                        },
                    onClick = onClassicTvClick
                )
                Box {
                    RightGlassPill(
                        text = "$activeSourceLabel ▾",
                        background = glassBg,
                        borderColor = glassBorder,
                        testTag = "top_nav_source_dropdown",
                        modifier = Modifier
                            .focusRequester(sourceFocus)
                            .focusProperties {
                                left = classicTvFocus
                                right = settingsFocusRequester
                            },
                        onClick = { showSourceMenu = true }
                    )
                    DropdownMenu(
                        expanded = showSourceMenu,
                        onDismissRequest = { showSourceMenu = false },
                        containerColor = Color(0xFF151A24)
                    ) {
                        SourceDropdownOptions.forEach { source ->
                            DropdownMenuItem(
                                text = {
                                    androidx.compose.material3.Text(
                                        text = source,
                                        color = if (source == activeSourceLabel) Color(0xFF60A5FA) else Color.White,
                                        fontWeight = if (source == activeSourceLabel) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    showSourceMenu = false
                                    onSelectSource(source)
                                }
                            )
                        }
                    }
                }
            }

            SettingsActionButton(
                focusRequester = settingsFocusRequester,
                leftFocusRequester = if (showRightModePills) sourceFocus else pillRowFocus,
                onOpenSettings = onOpenSettings
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TopPillIcon(
    onClick: () -> Unit,
    testTag: String,
    contentDescription: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    background: Color,
    borderColor: Color
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .testTag(testTag)
            .border(1.dp, borderColor, CircleShape),
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = background,
            focusedContainerColor = Color.White,
            contentColor = Color.White,
            focusedContentColor = Color.Black
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(2.dp, Color(0xFF60A5FA)),
                shape = CircleShape
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f)
    ) {
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SettingsActionButton(
    focusRequester: FocusRequester,
    leftFocusRequester: FocusRequester,
    onOpenSettings: () -> Unit
) {
    val settingsInteraction = remember { MutableInteractionSource() }
    var lastTriggerMs by remember { mutableLongStateOf(-1L) }
    val triggerSettings = {
        val now = SystemClock.uptimeMillis()
        if (lastTriggerMs < 0L || now - lastTriggerMs > 300L) {
            lastTriggerMs = now
            Log.d("NextGenTV", "Settings clicked")
            onOpenSettings()
        }
    }

    Surface(
        onClick = triggerSettings,
        interactionSource = settingsInteraction,
        modifier = Modifier
            .size(48.dp)
            .focusRequester(focusRequester)
            .focusProperties {
                left = leftFocusRequester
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
            .clickable(
                interactionSource = settingsInteraction,
                indication = null,
                role = Role.Button,
                onClick = triggerSettings
            )
            .testTag("top_nav_settings"),
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color(0xB31E2430),
            focusedContainerColor = Color.White,
            contentColor = Color.White,
            focusedContentColor = Color.Black
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.12f),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(2.5.dp, Color(0xFF38BDF8)),
                shape = CircleShape
            )
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Settings",
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun RightGlassPill(
    text: String,
    background: Color,
    borderColor: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .testTag(testTag)
            .border(1.dp, borderColor, CircleShape),
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = background,
            focusedContainerColor = Color.White,
            contentColor = Color(0xFFE8ECF2),
            focusedContentColor = Color.Black
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(2.dp, Color(0xFF60A5FA)),
                shape = CircleShape
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun HeroBadgeAndActions(
    channel: StalkerChannel?,
    isFavorite: Boolean,
    watchFocusRequester: FocusRequester,
    onWatchLive: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        AnimatedContent(
            targetState = channel,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "heroLogoTransition"
        ) { active ->
            ChannelBrandBadge(
                channel = active,
                circleSize = 80.dp,
                fontSize = 24.sp
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                onClick = onWatchLive,
                enabled = channel != null,
                modifier = Modifier
                    .focusRequester(watchFocusRequester)
                    .testTag("hero_watch_live_button")
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp)),
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = Color(0x66414650),
                    focusedContainerColor = Color.White,
                    contentColor = Color.White,
                    focusedContentColor = Color.Black
                ),
                border = ClickableSurfaceDefaults.border(
                    focusedBorder = Border(
                        border = BorderStroke(2.dp, Color(0xFF60A5FA)),
                        shape = RoundedCornerShape(10.dp)
                    )
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.07f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Watch Live",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            Surface(
                onClick = onToggleFavorite,
                enabled = channel != null,
                modifier = Modifier
                    .testTag("hero_favorite_button")
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                shape = ClickableSurfaceDefaults.shape(CircleShape),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = Color(0x523E444F),
                    focusedContainerColor = Color.White,
                    contentColor = if (isFavorite) Color(0xFFFFB020) else Color.White,
                    focusedContentColor = Color.Black
                ),
                border = ClickableSurfaceDefaults.border(
                    focusedBorder = Border(
                        border = BorderStroke(2.dp, Color.White),
                        shape = CircleShape
                    )
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f)
            ) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Favourite",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Renders the signature circular gradient channel mark from the screenshot:
 * e.g., "ZEE" centered inside the warm orange gradient circle with "TV" extending cleanly to the right.
 */
@Composable
private fun ChannelBrandBadge(
    channel: StalkerChannel?,
    circleSize: Dp,
    fontSize: TextUnit
) {
    val logoUrl = channel?.logoUrl
    val rawShort = channel?.shortLogo?.uppercase().orEmpty().ifBlank { "TV" }
    val splitTv = rawShort.endsWith("TV") && rawShort.length >= 4

    if (!logoUrl.isNullOrBlank()) {
        Box(
            modifier = Modifier
                .size(circleSize)
                .clip(CircleShape)
                .background(Color(0xFF1A202C)),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = logoUrl,
                contentDescription = channel.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
    } else if (splitTv) {
        val prefix = rawShort.removeSuffix("TV").trim()
        Box(contentAlignment = Alignment.CenterStart) {
            Box(
                modifier = Modifier
                    .size(circleSize)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            channel?.badgeColors ?: listOf(Color(0xFFFFC107), Color(0xFFFF3D00))
                        )
                    )
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.offset(x = circleSize * 0.24f)
            ) {
                Text(
                    text = prefix,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = fontSize,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.width(circleSize * 0.08f))
                Text(
                    text = "TV",
                    color = Color(0xFFE8ECF2),
                    fontWeight = FontWeight.Medium,
                    fontSize = fontSize,
                    letterSpacing = 0.5.sp
                )
            }
        }
    } else {
        Box(
            modifier = Modifier
                .size(circleSize)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        channel?.badgeColors ?: listOf(Color(0xFFFFC107), Color(0xFFFF3D00))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = rawShort,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = fontSize * 0.62f,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun NextGenSwimlaneRow(
    title: String,
    channels: List<StalkerChannel>,
    favoriteIds: Set<String>,
    onChannelFocused: (StalkerChannel) -> Unit,
    onChannelClicked: (StalkerChannel) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            items(
                items = channels,
                key = { ch -> "${title}_${ch.id}" },
                contentType = { "channel_card" }
            ) { channel ->
                val isFav = channel.id in favoriteIds
                Surface(
                    onClick = { onChannelClicked(channel) },
                    modifier = Modifier
                        .onFocusChanged { focusState ->
                            if (focusState.isFocused) {
                                onChannelFocused(channel)
                            }
                        }
                        .testTag("channel_card_${channel.id}")
                        .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(12.dp)),
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = Color(0xE0131822),
                        focusedContainerColor = Color(0xFF1D2432)
                    ),
                    border = ClickableSurfaceDefaults.border(
                        focusedBorder = Border(
                            border = BorderStroke(2.dp, Color.White),
                            shape = RoundedCornerShape(12.dp)
                        )
                    ),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f)
                ) {
                    Box(
                        modifier = Modifier
                            .width(236.dp)
                            .height(138.dp)
                            .padding(14.dp)
                    ) {
                        if (isFav) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "Favourite",
                                tint = Color(0xFFFFB020),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .size(16.dp)
                            )
                        }

                        // Top-right channel number badge
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF28313F))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = channel.number.toString(),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        // Center channel logo mark
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(bottom = 8.dp)
                        ) {
                            ChannelBrandBadge(
                                channel = channel,
                                circleSize = 54.dp,
                                fontSize = 16.sp
                            )
                        }

                        // Bottom-left channel name
                        Text(
                            text = channel.name,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.BottomStart)
                        )
                    }
                }
            }
        }
    }
}

private fun buildNextGenSwimlanes(state: NextGenUiState): List<ChannelSwimlane> {
    val active = state.filteredChannels
    if (active.isEmpty()) return emptyList()

    return buildList {
        val recent = state.recentlyWatchedIds
            .mapNotNull { id -> active.firstOrNull { it.id == id } }
        val row1 = if (recent.isNotEmpty()) recent else active.take(12)
        if (row1.isNotEmpty()) {
            add(
                ChannelSwimlane(
                    key = "recently_watched",
                    title = "Recently Watched Channels",
                    channels = row1
                )
            )
        }

        val grouped = active
            .filterNot { state.hasCache.not() && it.genreTitle == "Recently Watched" }
            .groupBy { it.genreTitle.ifBlank { "Live TV" } }
            .entries
            .sortedByDescending { it.value.size }
            .take(10)

        grouped.forEach { (genreTitle, list) ->
            val countLabel = if (list.size == 1) "1 channel" else "${list.size} channels"
            add(
                ChannelSwimlane(
                    key = "genre_$genreTitle",
                    title = "$genreTitle • $countLabel",
                    channels = list.take(24)
                )
            )
        }
    }
}
