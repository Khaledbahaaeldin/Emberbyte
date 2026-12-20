package io.github.khaledbahaaeldin.emberbyte.common

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.khaledbahaaeldin.emberbyte.apps.AppsContent
import io.github.khaledbahaaeldin.emberbyte.apps.AppsNetwork
import io.github.khaledbahaaeldin.emberbyte.apps.AppsUiState
import io.github.khaledbahaaeldin.emberbyte.onboarding.OnboardingContent
import io.github.khaledbahaaeldin.emberbyte.onboarding.OnboardingUiState
import io.github.khaledbahaaeldin.emberbyte.plans.PlansContent
import io.github.khaledbahaaeldin.emberbyte.plans.PlansUiState
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.BudgetStateUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanCardUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalReduceMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Font scale 2.0 on a 360 dp phone, and landscape on an 800x360 dp screen (issue R4). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h900dp")
class LargeTextAndLandscapeTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun big(content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                EmberbyteTheme(EmberbyteThemeSpec.Default) { content() }
            }
        }
    }

    @Test
    fun apps_search_field_grows_with_its_text_at_font_scale_2() {
        io.github.khaledbahaaeldin.emberbyte.apps.AppsEntranceGate.played = true
        big { AppsContent(state = AppsUiState(loaded = true), onEvent = {}, onOpenApp = {}, onPromptAction = {}) }
        val field = rule.onNodeWithTag("apps_search_field").getUnclippedBoundsInRoot()
        val hint = rule.onNodeWithText("Search apps", useUnmergedTree = true).getUnclippedBoundsInRoot()
        // A fixed 56 dp field cannot hold a 2x line plus the text field's own padding, so it must be allowed to grow.
        assertTrue("field $field is a fixed height that squeezes its hint $hint", (field.bottom - field.top) > 56.dp)
    }

    @Test
    fun apps_search_field_stays_56dp_at_normal_text_size() {
        io.github.khaledbahaaeldin.emberbyte.apps.AppsEntranceGate.played = true
        rule.setContent {
            EmberbyteTheme(EmberbyteThemeSpec.Default) {
                AppsContent(state = AppsUiState(loaded = true), onEvent = {}, onOpenApp = {}, onPromptAction = {})
            }
        }
        val field = rule.onNodeWithTag("apps_search_field").getUnclippedBoundsInRoot()
        assertEquals(56f, (field.bottom - field.top).value, 0.5f)
    }

    @Test
    fun apps_filter_chips_show_their_whole_label_at_font_scale_2() {
        io.github.khaledbahaaeldin.emberbyte.apps.AppsEntranceGate.played = true
        big {
            AppsContent(
                state = AppsUiState(loaded = true, network = AppsNetwork.WIFI),
                onEvent = {},
                onOpenApp = {},
                onPromptAction = {},
            )
        }
        val chip = rule.onNodeWithTag("apps_chip_network").getUnclippedBoundsInRoot()
        val label = rule.onNodeWithText("Network: Wi-Fi", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("chip $chip clips its label $label", label.bottom <= chip.bottom && label.top >= chip.top)
        assertTrue("chip leaves the screen: $chip", chip.right.value <= 360f + 1f)
    }

    @Test
    fun plan_title_is_not_cut_off_at_font_scale_2() {
        val card = PlanCardUi(
            id = 1L, name = "Unlimited Plus Family Plan Pro Max International", simLabel = null, fraction = 0.5f, ringState = BudgetStateUi.Ok,
            percentText = "50%", usedText = "5.0 GB of 10.0 GB", remainingText = "5.0 GB left",
            daysLeftText = "15 days left", forecastText = null, isEstimated = false, chips = emptyList(),
            renewsText = "Renews 28 Nov", capText = "10.0 GB",
        )
        big { PlansContent(state = PlansUiState(loaded = true, front = card), onEvent = {}, onOpenPlan = {}, onNewPlan = {}) }
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText("Unlimited Plus Family Plan Pro Max International", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        // Robolectric's stand-in font is far narrower than a real one, so an overflow cannot be produced here. What
        // can be pinned is that the title is allowed to wrap instead of being limited to one ellipsized line.
        val maxLines = layouts.first().layoutInput.maxLines
        assertTrue("the plan title is limited to $maxLines line, so a long name is cut with an ellipsis", maxLines >= 2)
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp")
    fun landscape_onboarding_keeps_every_headline_and_card_reachable() {
        rule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                EmberbyteTheme(EmberbyteThemeSpec.Default) {
                    OnboardingContent(
                        state = OnboardingUiState(),
                        onOpenUsageAccess = {},
                        onRequestNotifications = {},
                        onSetUpPlan = {},
                        onFinish = {},
                    )
                }
            }
        }
        rule.onNodeWithTag("onboarding_primary_button").assertIsDisplayed()
        rule.onNodeWithTag("onboarding_primary_button").performClick()
        rule.waitForIdle()
        for (tag in listOf("permission_row_usage", "permission_row_notifications", "permission_row_phone", "permission_row_battery")) {
            rule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        }
    }
}
