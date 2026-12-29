package io.github.khaledbahaaeldin.emberbyte.settings

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalReduceMotion
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsAreaHostTest {
    @get:Rule val rule = createComposeRule()

    private var area by mutableStateOf<SettingsArea?>(null)

    private fun show(reduce: Boolean) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            EmberbyteTheme(EmberbyteThemeSpec.Default) {
                CompositionLocalProvider(LocalReduceMotion provides reduce) {
                    SettingsAreaHost(area, onBack = { area = null }, backEnabled = true) { shown ->
                        Text(shown?.name ?: "hub")
                    }
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
    }

    private fun openUnits() {
        rule.runOnUiThread {
            area = SettingsArea.Units
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        }
        rule.mainClock.advanceTimeBy(100)
    }

    @Test fun opening_a_page_keeps_both_on_screen_while_it_moves() {
        show(reduce = false)
        openUnits()
        rule.onNodeWithText("hub").assertExists()
        rule.onNodeWithText("Units").assertExists()
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText("hub").assertDoesNotExist()
        rule.onNodeWithText("Units").assertIsDisplayed()
    }

    @Test fun with_reduced_motion_the_page_is_swapped_at_once() {
        show(reduce = true)
        openUnits()
        rule.onNodeWithText("Units").assertIsDisplayed()
        rule.onNodeWithText("hub").assertDoesNotExist()
    }

    @Test fun the_search_overlay_leaves_with_a_transition() {
        var open by mutableStateOf(true)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            EmberbyteTheme(EmberbyteThemeSpec.Default) { SettingsSearchHost(open) { Text("search") } }
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.runOnUiThread {
            open = false
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithText("search").assertExists()
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText("search").assertDoesNotExist()
    }
}
