package io.github.khaledbahaaeldin.emberbyte.apps

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.unit.LayoutDirection
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppSort
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.AppRowUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h3000dp")
class AppsContentTest {
    @get:Rule val rule = createComposeRule()

    @org.junit.Before fun settleEntrance() { AppsEntranceGate.played = true }

    private val state = AppsUiState(
        apps = listOf(AppRowUi("com.video", "Video", 600_000_000, 400_000_000), AppRowUi("com.chat", "Chat", 100_000_000, 0)),
        totalBytes = 1_100_000_000,
        loaded = true,
    )

    private fun show(
        state: AppsUiState = this.state,
        onEvent: (AppsEvent) -> Unit = {},
        onOpenApp: (String) -> Unit = {},
        onPrompt: (String) -> Unit = {},
    ) = rule.setContent {
        EmberbyteTheme(EmberbyteThemeSpec.Default) { AppsContent(state, onEvent, onOpenApp, onPrompt) }
    }

    @Test fun shows_the_rows_and_the_total() {
        show()
        rule.onNodeWithText("Video").assertIsDisplayed()
        rule.onNodeWithText("Chat").assertIsDisplayed()
        rule.onNodeWithText("Apps used today (apps only)").assertIsDisplayed()
        rule.onNodeWithTag("apps_summary_total", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun tapping_a_row_opens_that_app() {
        var opened: String? = null
        show(onOpenApp = { opened = it })
        rule.onNodeWithText("Chat").performClick()
        assertEquals("com.chat", opened)
    }

    @Test fun period_buttons_set_the_range_and_the_sheet_sends_network_filters() {
        val events = mutableListOf<AppsEvent>()
        show(onEvent = { events += it })
        rule.onNodeWithText("7 days").performClick()
        assertEquals(listOf<AppsEvent>(AppsEvent.SetRange(AppsRange.LAST_7_DAYS)), events)
        rule.onNodeWithTag("apps_filters_button").performClick()
        rule.onNodeWithText("Wi-Fi").performClick()
        rule.onNodeWithText("Apply").performScrollTo().performClick()
        assertEquals(AppsEvent.ApplyFilters(AppsNetwork.WIFI, AppSort.BYTES_DESC, false), events.last())
    }

    @Test fun typing_in_the_search_field_sends_the_query() {
        val events = mutableListOf<AppsEvent>()
        show(onEvent = { events += it })
        rule.onNode(hasSetTextAction()).performTextInput("vid")
        assertEquals(AppsEvent.SetQuery("vid"), events.last())
    }

    @Test fun missing_usage_access_shows_a_prompt_that_reports_its_action() {
        var picked: String? = null
        show(state.copy(needsUsageAccess = true), onPrompt = { picked = it })
        rule.onNodeWithText("Open settings").performClick()
        assertEquals("usage_access", picked)
    }

    @Test fun an_empty_loaded_list_explains_itself() {
        show(AppsUiState(loaded = true))
        rule.onNodeWithText("No app data yet", substring = true).assertIsDisplayed()
    }

    @Test fun selecting_a_sort_option_sends_the_sort_event() {
        val events = mutableListOf<AppsEvent>()
        show(onEvent = { events += it })
        rule.onNodeWithTag("apps_filters_button").performClick()
        rule.onNodeWithText("Name").performClick()
        rule.onNodeWithText("Apply").performScrollTo().performClick()
        assertEquals(listOf<AppsEvent>(AppsEvent.ApplyFilters(AppsNetwork.ALL, AppSort.NAME, false)), events)
    }

    @Test fun a_search_without_matches_says_so() {
        show(AppsUiState(query = "zzz", apps = emptyList(), loaded = true))
        rule.onNodeWithText("No apps match \"zzz\".").assertIsDisplayed()
    }

    @Test fun range_chip_renders_its_label_in_one_node_matching_text_under_rtl() {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EmberbyteTheme(EmberbyteThemeSpec.Default) {
                    AppsContent(state.copy(range = AppsRange.LAST_7_DAYS), onEvent = {}, onOpenApp = {}, onPromptAction = {})
                }
            }
        }
        rule.onNodeWithText("7 days").assertIsDisplayed()
    }

    @Test fun an_app_over_its_budget_offers_to_restrict_it() {
        val over = state.apps.first().packageName
        var restricted: String? = null
        var opened: String? = null
        rule.setContent {
            EmberbyteTheme(EmberbyteThemeSpec.Default) {
                AppsContent(state.copy(overBudget = setOf(over)), {}, { opened = it }, {}, onRestrict = { restricted = it })
            }
        }
        rule.onNodeWithTag("apps_restrict_$over").performClick()
        assertEquals(over, restricted)
        assertEquals(null, opened)
    }

    @Test fun the_most_used_app_offers_it_too_and_says_where_to_tap_when_only_app_info_opens() {
        val featured = "com.top"
        rule.setContent {
            EmberbyteTheme(EmberbyteThemeSpec.Default) {
                AppsContent(state.copy(featured = AppRowUi(featured, "Top", 900_000_000, 0), overBudget = setOf(featured)), {}, {}, {}, restrictNeedsHint = true)
            }
        }
        rule.onNodeWithText("Tap Mobile data and Wi-Fi").assertIsDisplayed()
    }

    @Test fun apps_within_budget_have_no_restrict_action() {
        show()
        rule.onAllNodesWithText("Restrict in Android settings").assertCountEquals(0)
    }
}
