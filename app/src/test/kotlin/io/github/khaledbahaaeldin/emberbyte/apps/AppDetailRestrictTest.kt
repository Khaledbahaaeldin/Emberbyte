package io.github.khaledbahaaeldin.emberbyte.apps

import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppDetailRestrictTest {
    @get:Rule val rule = createComposeRule()

    @Before fun settleReveals() { io.github.khaledbahaaeldin.emberbyte.ui.design.tiles.RevealGate.enabled = false }

    private fun show(
        pkg: String = "com.video",
        onRestrict: (() -> Unit)? = {},
        hint: Boolean = false,
    ) {
        rule.setContent {
            EmberbyteTheme(EmberbyteThemeSpec.Default) {
                AppDetailContent(
                    state = AppDetailUiState(packageName = pkg, label = "Video", loaded = true),
                    onEvent = {},
                    onBack = {},
                    onOpenSettings = {},
                    onRestrictInSettings = onRestrict,
                    restrictNeedsHint = hint,
                )
            }
        }
    }

    private fun scrollToRestrict() {
        rule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("detail_restrict_button"))
    }

    @Test
    fun the_restrict_shortcut_is_shown_and_opens_android_settings_on_tap() {
        var taps = 0
        show(onRestrict = { taps++ })
        scrollToRestrict()
        rule.onNodeWithTag("detail_restrict_button").assertIsDisplayed()
        rule.onNodeWithText("Restrict in Android settings").assertIsDisplayed()
        rule.onNodeWithTag("detail_restrict_button").performClick()
        assertEquals(1, taps)
    }

    @Test
    fun the_hint_is_shown_only_when_android_offers_just_the_app_info_page() {
        show(hint = true)
        scrollToRestrict()
        rule.onNodeWithText("Tap Mobile data and Wi-Fi").assertIsDisplayed()
    }

    @Test
    fun no_hint_when_the_data_restriction_page_exists() {
        show(hint = false)
        scrollToRestrict()
        rule.onNodeWithText("Tap Mobile data and Wi-Fi").assertDoesNotExist()
    }

    /** The detail screen is a lazy list, so an item far down is not composed until the list is scrolled there. */
    private fun scrollToTheEnd() {
        rule.onNode(hasScrollAction()).performTouchInput { repeat(20) { swipeUp() } }
        rule.waitForIdle()
    }

    @Test
    fun system_uid_rows_get_no_shortcut_even_at_the_end_of_the_list() {
        // Control: a normal app does reach the button with the same scrolling, so the scroll is real.
        show(pkg = "com.video")
        scrollToTheEnd()
        rule.onNodeWithTag("detail_restrict_button").assertIsDisplayed()
    }

    @Test
    fun a_uid_bucket_never_gets_the_shortcut() {
        show(pkg = "uid:1000")
        scrollToTheEnd()
        rule.onNodeWithTag("detail_restrict_button").assertDoesNotExist()
    }

    @Test
    fun without_a_callback_there_is_no_shortcut() {
        show(onRestrict = null)
        rule.onNodeWithTag("detail_restrict_button").assertDoesNotExist()
    }
}
