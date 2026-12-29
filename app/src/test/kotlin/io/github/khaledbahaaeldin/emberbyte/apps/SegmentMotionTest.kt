package io.github.khaledbahaaeldin.emberbyte.apps

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.width
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalReduceMotion
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h800dp")
class SegmentMotionTest {
    @get:Rule val rule = createComposeRule()

    private var selected by mutableStateOf(AppsRange.TODAY)

    private fun widthOfSevenDays() = rule.onNodeWithTag("period_last_7_days").getUnclippedBoundsInRoot().width.value

    @Test fun the_chosen_period_grows_instead_of_jumping() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            EmberbyteTheme(EmberbyteThemeSpec.Default) {
                CompositionLocalProvider(LocalReduceMotion provides false) { PeriodButtons(selected, {}) }
            }
        }
        rule.mainClock.advanceTimeBy(1_000)
        val before = widthOfSevenDays()
        rule.runOnUiThread {
            selected = AppsRange.LAST_7_DAYS
            Snapshot.sendApplyNotifications()
        }
        rule.mainClock.advanceTimeBy(64)
        val during = widthOfSevenDays()
        rule.mainClock.advanceTimeBy(3_000)
        val after = widthOfSevenDays()
        assertTrue("before=$before during=$during after=$after", during > before && during < after)
    }
}
