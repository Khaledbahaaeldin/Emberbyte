package io.github.khaledbahaaeldin.emberbyte.plans

import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import io.github.khaledbahaaeldin.emberbyte.i18n.uiErrors
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScope
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScopeMode
import io.github.khaledbahaaeldin.emberbyte.engine.model.CountedHours
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteTheme
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import java.time.DayOfWeek
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A3: the Advanced section of the plan editor, all taps, no typing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h6000dp")
class ScopeSectionTest {
    @get:Rule val rule = createComposeRule()

    private val apps = listOf(AppChoiceUi("com.video", "YouTube"), AppChoiceUi("com.web", "Chrome"))
    private val events = mutableListOf<PlanEditorEvent>()

    private fun show(
        scope: AppScope = AppScope(),
        hours: CountedHours? = null,
        errors: Map<String, UiText> = emptyMap(),
        expanded: Boolean = true,
    ) = rule.setContent {
        EmberbyteTheme(EmberbyteThemeSpec.Default) {
            ScopeSection(
                scope = scope, countedHours = hours, availableApps = apps, errors = errors, initiallyExpanded = expanded,
                onEvent = { events += it },
            )
        }
    }

    @Test fun the_section_starts_collapsed_and_opens_with_one_tap() {
        show(expanded = false)
        rule.onNodeWithText("Apps counted").assertDoesNotExist()
        rule.onNodeWithTag("scope_advanced_toggle").performClick()
        rule.onNodeWithText("Apps counted").assertIsDisplayed()
    }

    @Test fun choosing_only_these_apps_sends_the_mode() {
        show()
        rule.onNodeWithText("Only these apps").performClick()
        assertEquals(listOf<PlanEditorEvent>(PlanEditorEvent.SetScopeMode(AppScopeMode.ONLY)), events)
    }

    @Test fun all_apps_shows_no_app_list() {
        show()
        rule.onNodeWithText("YouTube").assertDoesNotExist()
    }

    @Test fun an_only_plan_lists_the_apps_and_tapping_one_toggles_it() {
        show(scope = AppScope(AppScopeMode.ONLY, setOf("com.video")))
        rule.onNodeWithText("YouTube").assertIsDisplayed()
        rule.onNodeWithText("Chrome").assertDoesNotExist()   // not chosen yet, so it is only in the add menu
        rule.onNodeWithText("Add an app").performClick()
        rule.onNodeWithText("Chrome").performClick()
        assertEquals(listOf<PlanEditorEvent>(PlanEditorEvent.ToggleScopePackage("com.web")), events)
    }

    @Test fun tapping_a_chosen_app_removes_it() {
        show(scope = AppScope(AppScopeMode.ONLY, setOf("com.video")))
        rule.onNodeWithText("YouTube").performClick()
        assertEquals(listOf<PlanEditorEvent>(PlanEditorEvent.ToggleScopePackage("com.video")), events)
    }

    @Test fun a_saved_app_that_is_not_installed_is_still_listed_by_its_package_name() {
        show(scope = AppScope(AppScopeMode.EXCEPT, setOf("com.gone.app")))
        rule.onNodeWithText("com.gone.app").assertIsDisplayed()
        rule.onNodeWithText("com.gone.app").performClick()
        assertEquals(listOf<PlanEditorEvent>(PlanEditorEvent.ToggleScopePackage("com.gone.app")), events)
    }

    @Test fun counted_hours_are_off_until_the_switch_is_tapped() {
        show()
        rule.onNodeWithText("Mon").assertDoesNotExist()
        rule.onNodeWithTag("counted_hours_switch").performClick()
        assertEquals(listOf<PlanEditorEvent>(PlanEditorEvent.SetCountedHoursEnabled(true)), events)
    }

    @Test fun counted_hours_show_day_chips_and_both_times() {
        show(hours = CountedHours(setOf(DayOfWeek.MONDAY), LocalTime.of(5, 0), LocalTime.MIDNIGHT))
        rule.onNodeWithText("Mon").performClick()
        assertEquals(listOf<PlanEditorEvent>(PlanEditorEvent.ToggleCountedDay(DayOfWeek.MONDAY)), events)
        rule.onNodeWithText("From", substring = true).assertIsDisplayed()
        rule.onNodeWithText("To", substring = true).assertIsDisplayed()
    }

    @Test fun field_errors_are_shown_next_to_their_controls() {
        show(
            scope = AppScope(AppScopeMode.ONLY),
            hours = CountedHours(emptySet(), LocalTime.of(5, 0), LocalTime.of(5, 0)),
            errors = uiErrors("scope.packages" to "Choose at least one app", "countedHours.days" to "Choose at least one day", "countedHours.time" to "Start and end must differ"),
        )
        rule.onNodeWithText("Choose at least one app").assertIsDisplayed()
        rule.onNodeWithText("Choose at least one day").assertIsDisplayed()
        rule.onNodeWithText("Start and end must differ").assertIsDisplayed()
    }
}
