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

/**
 * A4 on the composables the app really draws: the Plans screen front card, tiles and upcoming cards, and the
 * editor preview. The design-module PlanCard and PlanTile are not used by those screens.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h6000dp")
class PlansScopeLineTest {
    @get:Rule val rule = createComposeRule()

    private fun card(
        id: Long = 1L,
        name: String = "Home SIM",
        scoped: Boolean = true,
        approximate: Boolean = false,
        noData: Boolean = false,
        dormant: Boolean = false,
    ) = PlanCardUi(
        id = id, name = name, simLabel = null, fraction = 0f, ringState = BudgetStateUi.Ok, percentText = "0%",
        usedText = UiText.Raw("0 B of 30 GB"), remainingText = UiText.Raw("30 GB left"), daysLeftText = UiText.Raw("7 days left"),
        forecastText = null, isEstimated = false, chips = emptyList(),
        isDormant = dormant, startsAtText = if (dormant) UiText.Raw("Starts 1 Nov") else null,
        statusKind = if (dormant) PlanStatusKind.Upcoming else PlanStatusKind.OnTrack,
        capText = "30 GB",
        scopeChips = if (scoped) listOf(UiText.Raw("All except Photos"), UiText.Raw("05:00 to 00:00")) else emptyList(),
        scopeApproximate = scoped && approximate,
        scopeNoData = scoped && noData,
    )

    private fun screen(state: PlansUiState) = rule.setContent {
        EmberbyteTheme(EmberbyteThemeSpec.Default) {
            PlansContent(state = state, onEvent = {}, onOpenPlan = {}, onNewPlan = {})
        }
    }

    private fun front(model: PlanCardUi) = rule.setContent {
        EmberbyteTheme(EmberbyteThemeSpec.Default) {
            FrontPlanCard(model, false, 0, null, {}, {}, {}, {}, {})
        }
    }

    @Test fun the_front_card_shows_what_the_plan_counts() {
        front(card())
        rule.onNodeWithText("All except Photos").assertIsDisplayed()
        rule.onNodeWithText("05:00 to 00:00").assertIsDisplayed()
    }

    @Test fun the_front_card_says_approximately() {
        front(card(approximate = true))
        rule.onNodeWithText("approximately").assertIsDisplayed()
    }

    @Test fun the_front_card_hides_the_zero_used_line_when_there_is_no_data() {
        front(card(approximate = true, noData = true))
        rule.onNodeWithText("No data for these apps yet").assertIsDisplayed()
        rule.onNodeWithText("0 B of 30 GB").assertDoesNotExist()
    }

    @Test fun an_unscoped_front_card_is_unchanged() {
        front(card(scoped = false))
        rule.onNodeWithText("0 B of 30 GB").assertIsDisplayed()
        rule.onNodeWithText("approximately").assertDoesNotExist()
        rule.onNodeWithText("All except Photos").assertDoesNotExist()
    }

    @Test fun the_plans_screen_shows_the_scope_on_the_front_card() {
        screen(PlansUiState(front = card(approximate = true), loaded = true))
        rule.onNodeWithText("All except Photos").assertIsDisplayed()
        rule.onNodeWithText("05:00 to 00:00").assertIsDisplayed()
        rule.onNodeWithText("approximately").assertIsDisplayed()
    }

    @Test fun the_plans_screen_shows_no_data_instead_of_zero() {
        screen(PlansUiState(front = card(approximate = true, noData = true), loaded = true))
        rule.onNodeWithText("No data for these apps yet").assertIsDisplayed()
        rule.onNodeWithText("0 B of 30 GB").assertDoesNotExist()
    }

    @Test fun the_plans_screen_shows_the_scope_on_a_tile() {
        screen(PlansUiState(front = card(id = 1, name = "Front", scoped = false), tiles = listOf(card(id = 2, name = "Travel", approximate = true)), loaded = true))
        rule.onNodeWithText("All except Photos").assertIsDisplayed()
        rule.onNodeWithText("approximately").assertIsDisplayed()
    }

    @Test fun the_plans_screen_shows_the_scope_on_an_upcoming_card() {
        screen(PlansUiState(front = card(id = 1, name = "Front", scoped = false), upcoming = listOf(card(id = 3, name = "Later", dormant = true)), loaded = true))
        rule.onNodeWithText("All except Photos").assertIsDisplayed()
    }

    @Test fun the_editor_preview_shows_the_scope() {
        rule.setContent { EmberbyteTheme(EmberbyteThemeSpec.Default) { EditorPreviewCard(preview = card(approximate = true, noData = true)) } }
        rule.onNodeWithText("All except Photos").assertIsDisplayed()
        rule.onNodeWithText("No data for these apps yet").assertIsDisplayed()
    }
}
