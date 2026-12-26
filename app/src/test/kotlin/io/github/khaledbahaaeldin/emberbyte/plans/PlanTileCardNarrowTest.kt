package io.github.khaledbahaaeldin.emberbyte.plans

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.BudgetStateUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanCardUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanStatusKind
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A plan tile squeezed to 160 dp at 150% text: scope chips and the note wrap or end in an ellipsis, nothing spills out. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h6000dp")
class PlanTileCardNarrowTest {
    @get:Rule val rule = createComposeRule()

    private val model = PlanCardUi(
        id = 1L, name = "Home SIM", simLabel = null, fraction = 0.4f, ringState = BudgetStateUi.Ok, percentText = "40%",
        usedText = UiText.Raw("12 GB of 30 GB"), remainingText = UiText.Raw("18 GB left"), daysLeftText = UiText.Raw("7 days left"),
        forecastText = null, isEstimated = false, chips = emptyList(), statusKind = PlanStatusKind.OnTrack, capText = "30 GB",
        scopeChips = listOf(UiText.Raw("All except a very long application name"), UiText.Raw("05:00 to 00:00")),
        scopeApproximate = true,
    )

    @Test fun nothing_is_cut_off_beyond_an_ellipsis_and_the_card_still_shows_name_and_ring() {
        val density = androidx.compose.ui.unit.Density(1f, fontScale = 1.5f)
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides density) {
                EmberbyteTheme(EmberbyteThemeSpec.Default) {
                    Box(Modifier.width(160.dp).testTag("host")) {
                        PlanTileCard(model, index = 0, onPinToFront = {}, onEdit = {}, onDelete = {})
                    }
                }
            }
        }
        rule.onNodeWithText("Home SIM").assertIsDisplayed()
        rule.onNodeWithText("40%").assertIsDisplayed()
        rule.onNodeWithText("05:00 to 00:00").assertIsDisplayed()
        rule.onNodeWithText("approximately").assertIsDisplayed()
        val host = rule.onNodeWithTag("host").getBoundsInRoot()
        listOf("Home SIM", "40%", "05:00 to 00:00", "approximately").forEach { text ->
            val b = rule.onNodeWithText(text).getBoundsInRoot()
            assertTrue("$text spills out of the tile: $b in $host", b.left >= host.left && b.right <= host.right)
        }
    }
}
