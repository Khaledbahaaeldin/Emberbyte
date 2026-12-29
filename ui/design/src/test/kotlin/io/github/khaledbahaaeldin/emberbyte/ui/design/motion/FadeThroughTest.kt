package io.github.khaledbahaaeldin.emberbyte.ui.design.motion

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FadeThroughTest {
    @get:Rule val rule = createComposeRule()

    @Test fun the_old_words_stay_while_the_new_ones_arrive() {
        var value by mutableStateOf("1 MB")
        rule.mainClock.autoAdvance = false
        rule.setContent { EmberbyteTheme(EmberbyteThemeSpec.Default) { FadeThrough(value) { Text(it) } } }
        rule.mainClock.advanceTimeBy(500)
        rule.runOnUiThread {
            value = "2 MB"
            Snapshot.sendApplyNotifications()
        }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithText("1 MB").assertExists()
        rule.onNodeWithText("2 MB").assertExists()
        rule.mainClock.advanceTimeBy(3_000)
        rule.onNodeWithText("1 MB").assertDoesNotExist()
    }
}
