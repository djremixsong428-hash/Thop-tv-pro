package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.FastPortalRepository
import com.example.ui.NextGenTvScreen
import com.example.ui.NextGenViewModel
import com.example.ui.PlayerScreen
import com.example.ui.normalizeTopBarCategory
import com.example.ui.theme.MyAndroidTvTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp-land-xhdpi")
class NextGenLaunchSmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun nextGenTvScreen_rendersAllKeyControlsOnTv() {
        val tempFile = File.createTempFile("nextgen_smoke", ".json").apply { deleteOnExit() }
        val repo = FastPortalRepository(snapshotFile = tempFile)
        val vm = NextGenViewModel(repository = repo)

        composeRule.setContent {
            MyAndroidTvTheme {
                NextGenTvScreen(
                    uiState = vm.uiState.value,
                    onSelectCategory = vm::selectCategory,
                    onOpenSearch = {},
                    onOpenSettings = {},
                    onSelectSource = vm::setActiveSourceLabel,
                    onChannelFocused = vm::onChannelFocused,
                    onPlayChannel = vm::resolveStreamUrl,
                    onToggleFavorite = vm::toggleFavorite,
                    onRetry = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nextgen_top_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_watch_live_button").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_favorite_button").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_card_preview_1").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    fun nextGenTvScreen_rendersCardsOnCompactLandscape() {
        val tempFile = File.createTempFile("nextgen_smoke_compact", ".json").apply { deleteOnExit() }
        val repo = FastPortalRepository(snapshotFile = tempFile)
        val vm = NextGenViewModel(repository = repo)

        composeRule.setContent {
            MyAndroidTvTheme {
                NextGenTvScreen(
                    uiState = vm.uiState.value,
                    onSelectCategory = vm::selectCategory,
                    onOpenSearch = {},
                    onOpenSettings = {},
                    onSelectSource = vm::setActiveSourceLabel,
                    onChannelFocused = vm::onChannelFocused,
                    onPlayChannel = vm::resolveStreamUrl,
                    onToggleFavorite = vm::toggleFavorite,
                    onRetry = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hero_watch_live_button").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_card_preview_1").assertIsDisplayed()
    }

    @Test
    fun playerScreen_opensWithoutCrash() {
        val ch = NextGenViewModel.PlaceholderHeroPreview.first()
        composeRule.setContent {
            MyAndroidTvTheme {
                PlayerScreen(
                    channel = ch,
                    streamUrl = null,
                    isResolvingStream = false,
                    errorMessage = "No live stream",
                    headers = emptyMap(),
                    onChannelStep = {},
                    onRetry = {},
                    onClose = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nextgen_player_screen").assertIsDisplayed()
    }

    @Test
    fun mainActivity_launchesWithoutCrash() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        composeRule.waitForIdle()
        controller.pause().stop().destroy()
    }

    @Test
    fun moviesSerialsAndSettings_areVisibleEnabledAndClickable() {
        val tempFile = File.createTempFile("nextgen_tabs", ".json").apply { deleteOnExit() }
        val repo = FastPortalRepository(snapshotFile = tempFile)
        val vm = NextGenViewModel(repository = repo)
        val clickedTabs = mutableListOf<String>()
        var settingsClicks = 0

        composeRule.setContent {
            MyAndroidTvTheme {
                NextGenTvScreen(
                    uiState = vm.uiState.value,
                    onSelectCategory = { clickedTabs.add(normalizeTopBarCategory(it)) },
                    onOpenSearch = {},
                    onOpenSettings = { settingsClicks++ },
                    onSelectSource = vm::setActiveSourceLabel,
                    onChannelFocused = vm::onChannelFocused,
                    onPlayChannel = vm::resolveStreamUrl,
                    onToggleFavorite = vm::toggleFavorite,
                    onRetry = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_nav_movies").assertIsDisplayed().assertIsEnabled().performClick()
        composeRule.onNodeWithTag("top_nav_serials").assertIsDisplayed().assertIsEnabled().performClick()
        composeRule.onNodeWithTag("top_nav_settings").assertIsDisplayed().assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("Movies", "Serials"), clickedTabs)
        assertEquals(1, settingsClicks)
    }
}
