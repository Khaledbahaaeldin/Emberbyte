package io.github.khaledbahaaeldin.emberbyte.ui.design.plan

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.khaledbahaaeldin.emberbyte.ui.design.R
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.BudgetStateUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanCardUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A4: a scoped plan says what it counts, says "approximately" when it is a guess, and never shows a confident zero. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlanScopeLineTest {
    @get:Rule val rule = createComposeRule()

    private val plain = PlanCardUi(
        id = 1L, name = "Video", simLabel = null, fraction = 0f, ringState = BudgetStateUi.Ok, percentText = "0%",
        usedText = "0 B of 10 GB", remainingText = "10 GB left", daysLeftText = "7 days left", forecastText = null,
        isEstimated = false, chips = emptyList(),
    )

    private fun scoped(approximate: Boolean = false, noData: Boolean = false) = plain.copy(
        scopeChips = listOf(UiText.Raw("YouTube only"), UiText.Raw("05:00 to 00:00")),
        scopeApproximate = approximate,
        scopeNoData = noData,
    )

    private fun showCard(model: PlanCardUi) = rule.setContent { EmberbyteTheme(EmberbyteThemeSpec.Default) { PlanCard(model = model, onClick = {}) } }
    private fun showTile(model: PlanCardUi) = rule.setContent { EmberbyteTheme(EmberbyteThemeSpec.Default) { PlanTile(model = model, onClick = {}) } }

    @Test fun card_shows_the_scope_chips() {
        showCard(scoped())
        rule.onNodeWithText("YouTube only").assertIsDisplayed()
        rule.onNodeWithText("05:00 to 00:00").assertIsDisplayed()
    }

    @Test fun tile_shows_the_scope_chips() {
        showTile(scoped())
        rule.onNodeWithText("YouTube only").assertIsDisplayed()
    }

    @Test fun an_unscoped_plan_has_no_scope_line() {
        showCard(plain)
        rule.onNodeWithText("approximately").assertDoesNotExist()
        rule.onNodeWithText("YouTube only").assertDoesNotExist()
    }

    @Test fun an_approximate_scoped_plan_says_approximately() {
        showCard(scoped(approximate = true))
        rule.onNodeWithText("approximately").assertIsDisplayed()
    }

    @Test fun a_tile_says_approximately_too() {
        showTile(scoped(approximate = true))
        rule.onNodeWithText("approximately").assertIsDisplayed()
    }

    @Test fun a_scoped_plan_without_app_data_says_so_instead_of_showing_a_confident_zero() {
        showCard(scoped(approximate = true, noData = true))
        rule.onNodeWithText("No data for these apps yet").assertIsDisplayed()
        rule.onNodeWithText("0 B of 10 GB").assertDoesNotExist()
    }
}
