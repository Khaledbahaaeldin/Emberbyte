package io.github.khaledbahaaeldin.emberbyte.plans

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.BudgetStateUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanCardUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanStatusKind
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The slim bar that pins to the editor header must not read "0 B of X" for a plan with no per-app data, and shows the scope. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h800dp")
class SlimPreviewBarTest {
    @get:Rule val rule = createComposeRule()

    private fun card(scoped: Boolean = true, approximate: Boolean = false, noData: Boolean = false) = PlanCardUi(
        id = 1L, name = "Home SIM", simLabel = null, fraction = 0f, ringState = BudgetStateUi.Ok, percentText = "0%",
        usedText = UiText.Raw("0 B of 30 GB"), remainingText = UiText.Raw("30 GB left"), daysLeftText = UiText.Raw("7 days left"),
        forecastText = null, isEstimated = false, chips = emptyList(), statusKind = PlanStatusKind.OnTrack, capText = "30 GB",
        scopeChips = if (scoped) listOf(UiText.Raw("YouTube only"), UiText.Raw("05:00 to 00:00")) else emptyList(),
        scopeApproximate = scoped && approximate, scopeNoData = scoped && noData,
    )

    private fun show(model: PlanCardUi) = rule.setContent { EmberbyteTheme(EmberbyteThemeSpec.Default) { SlimPreviewBar(model) } }

    @Test fun a_no_data_plan_shows_the_note_instead_of_the_zero_line() {
        show(card(approximate = true, noData = true))
        rule.onNodeWithText("No data for these apps yet", substring = true).assertIsDisplayed()
        rule.onNodeWithText("0 B of 30 GB", substring = true).assertDoesNotExist()
    }

    @Test fun a_scoped_plan_shows_a_one_line_scope_hint() {
        show(card(approximate = true))
        rule.onNodeWithText("YouTube only", substring = true).assertIsDisplayed()
        rule.onNodeWithText("approximately", substring = true).assertIsDisplayed()
        rule.onNodeWithText("0 B of 30 GB", substring = true).assertIsDisplayed()
    }

    @Test fun an_unscoped_plan_is_unchanged() {
        show(card(scoped = false))
        rule.onNodeWithText("0 B of 30 GB", substring = true).assertIsDisplayed()
        rule.onNodeWithText("YouTube only", substring = true).assertDoesNotExist()
    }
}
