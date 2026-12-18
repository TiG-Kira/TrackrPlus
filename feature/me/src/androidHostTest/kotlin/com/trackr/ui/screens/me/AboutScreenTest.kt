package com.trackr.ui.screens.me

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.trackr.core.designsystem.theme.TrackrTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h1600dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AboutScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun showsGithubLink_opensExpectedUrl_andHidesTelegramAndLiveUpdateNote() {
        val opened = mutableListOf<String>()
        val uriHandler = object : UriHandler {
            override fun openUri(uri: String) {
                opened += uri
            }
        }

        composeTestRule.setContent {
            CompositionLocalProvider(LocalUriHandler provides uriHandler) {
                TrackrTheme {
                    AboutScreen(
                        state = AboutUiState(versionName = "0.0.3", canCheckUpdates = true),
                        onEvent = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("GitHub").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText("Telegram 群组").assertDoesNotExist()
        composeTestRule.onNodeWithText("Telegram 频道").assertDoesNotExist()
        composeTestRule.onNodeWithText("@w5151561").assertDoesNotExist()
        composeTestRule.onNodeWithText("实时活动通知").assertDoesNotExist()

        assertEquals(
            listOf(PROJECT_URL),
            opened
        )
    }
}
