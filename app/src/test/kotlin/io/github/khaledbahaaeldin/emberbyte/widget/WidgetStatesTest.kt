package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.khaledbahaaeldin.emberbyte.data.UnitSystem
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppUsage
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.BudgetStateUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.ThemePresets
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The six states of spec 8.4 on the four redesigned widgets, units, shapes and the budget. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetStatesTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val palette = ThemePresets.first { it.id == "dusk" }.dark
    private val s2x2 = DpSize(110.dp, 110.dp)
    private val s4x2 = DpSize(250.dp, 110.dp)
    private val s4x4 = DpSize(260.dp, 260.dp)

    private fun today(d: WidgetData, size: DpSize = s2x2, config: WidgetConfig = WidgetConfig(), budget: ImageBudget = ImageBudget()) =
        renderGlanceTree(context, size) { TodayWidget().TodayContent(d, palette, budget, size, config = config) }

    private fun plan(d: WidgetData, config: WidgetConfig = WidgetConfig(), budget: ImageBudget = ImageBudget()) =
        renderGlanceTree(context, s2x2) { PlanWidget().PlanContent(d, palette, budget, s2x2, config = config) }

    private fun overview(d: WidgetData, size: DpSize = DpSize(260.dp, 140.dp), config: WidgetConfig = WidgetConfig(), budget: ImageBudget = ImageBudget()) =
        renderGlanceTree(context, size) { BentoWidget().BentoContent(d, palette, budget, size, config = config) }

    private fun dashboard(d: WidgetData, budget: ImageBudget = ImageBudget()) =
        renderGlanceTree(context, s4x4) { DashboardWidget().DashboardContent(d, palette, budget, s4x4) }

    // ---- pure state rules

    @Test fun every_state_is_picked_from_the_data() {
        assertEquals(WidgetState.NO_ACCESS, stateOf(W.data(permission = false)))
        assertEquals(WidgetState.NO_PLAN, stateOf(W.data(plan = null, allPlans = emptyList())))
        assertEquals(WidgetState.STARTS_LATER, stateOf(W.data(plan = null, dormantText = "Starts 1 Nov")))
        assertEquals(WidgetState.STARTS_LATER, stateOf(W.data(plan = W.planState(dormant = true))))
        assertEquals(WidgetState.OK, stateOf(W.data(plan = W.planState(used = 1_000_000_000L))))
        assertEquals(WidgetState.NEARLY_OUT, stateOf(W.data(plan = W.planState(used = 8_500_000_000L))))
        assertEquals(WidgetState.OVER_CAP, stateOf(W.data(plan = W.planState(used = 10_500_000_000L))))
    }

    @Test fun nearly_out_starts_at_80_percent_and_over_the_cap_at_remaining_zero() {
        assertEquals(BudgetStateUi.Ok, budgetStateOf(W.planState(used = 7_900_000_000L)))
        assertEquals(BudgetStateUi.Warning, budgetStateOf(W.planState(used = 8_000_000_000L)))
        assertEquals(BudgetStateUi.Exceeded, budgetStateOf(W.planState(used = 10_000_000_000L)))
    }

    @Test fun data_is_old_after_30_minutes_and_unknown_is_not_old() {
        assertFalse(isStale(W.data(lastSampleAt = null)))
        assertFalse(isStale(W.data(lastSampleAt = W.NOW.minusSeconds(29 * 60))))
        assertFalse(isStale(W.data(lastSampleAt = W.NOW.minusSeconds(30 * 60))))
        assertTrue(isStale(W.data(lastSampleAt = W.NOW.minusSeconds(31 * 60))))
    }

    @Test fun tones_follow_the_states() {
        assertEquals(Tone.WARN, toneOf(WidgetState.NEARLY_OUT))
        assertEquals(Tone.DANGER, toneOf(WidgetState.OVER_CAP))
        assertEquals(Tone.DASHED, toneOf(WidgetState.STARTS_LATER))
        assertEquals(Tone.NORMAL, toneOf(WidgetState.OK))
        assertEquals(Tone.NORMAL, toneOf(WidgetState.NO_PLAN))
    }

    @Test fun nearly_out_ink_is_the_dark_on_warning_colour_and_over_the_cap_the_on_danger_colour() {
        assertEquals(palette.onWarn, Tone.WARN.text(palette))
        assertEquals(palette.warn, Tone.WARN.fill(palette))
        assertEquals(palette.danger, Tone.DANGER.fill(palette))
        assertEquals(palette.onDanger, Tone.DANGER.text(palette))
    }

    // ---- Today

    @Test fun today_without_usage_access_says_cant_read_with_allow() {
        val texts = W.texts(today(W.data(permission = false)))
        assertTrue(texts.toString(), "Can't read usage" in texts && "Allow" in texts)
    }

    @Test fun today_with_no_plan_still_shows_usage_and_says_no_plan_yet() {
        val texts = W.texts(today(W.data(plan = null, allPlans = emptyList())))
        assertTrue(texts.toString(), "1.24" in texts && "No plan yet" in texts)
    }

    @Test fun today_nearly_out_shows_the_run_out_date() {
        val d = W.data(plan = W.planState(used = 8_600_000_000L), forecast = W.forecast(Instant.parse("2026-10-14T08:00:00Z")))
        val texts = W.texts(today(d))
        assertTrue(texts.toString(), "Runs out 14 Oct" in texts)
    }

    @Test fun today_over_the_cap_says_over_the_cap() {
        val texts = W.texts(today(W.data(plan = W.planState(used = 10_400_000_000L))))
        assertTrue(texts.toString(), "Over the cap" in texts)
    }

    @Test fun today_for_a_plan_that_starts_later_shows_the_start_date_and_no_plan_figure() {
        val d = W.data(plan = null, dormantText = "Starts 1 Nov", allPlans = listOf(W.planState(dormant = true, startsAt = Instant.parse("2026-11-01T00:00:00Z"))))
        val texts = W.texts(today(d))
        assertTrue(texts.toString(), "Starts 1 Nov" in texts)
        assertFalse(texts.toString(), texts.any { it.contains("left") })
    }

    @Test fun today_with_old_data_says_updated_and_still_shows_the_number() {
        val d = W.data(lastSampleAt = W.NOW.minusSeconds(45 * 60))
        val texts = W.texts(today(d))
        assertTrue(texts.toString(), texts.any { it.startsWith("Updated ") })
        assertTrue("1.24" in texts)
    }

    @Test fun fresh_data_does_not_say_updated() {
        val texts = W.texts(today(W.data(lastSampleAt = W.NOW.minusSeconds(60))))
        assertFalse(texts.any { it.startsWith("Updated ") })
    }

    @Test fun the_unit_setting_is_honoured_decimal_and_binary() {
        val bytes = 1_073_741_824L
        val dec = W.texts(today(W.data(today = bytes, units = UnitSystem.DECIMAL)))
        val bin = W.texts(today(W.data(today = bytes, units = UnitSystem.BINARY)))
        assertTrue(dec.toString(), "GB" in dec && "1.07" in dec)
        assertTrue(bin.toString(), "GiB" in bin && "1.00" in bin)
    }

    @Test fun the_4x2_layout_shows_the_daily_allowance() {
        val texts = W.texts(today(W.data(allowance = 211_000_000L), s4x2))
        assertTrue(texts.toString(), texts.any { it.endsWith(" a day") })
    }

    @Test fun today_taps_open_home() {
        assertTrue(W.intents(today(W.data())).contains("emberbyte://home"))
    }

    // ---- shapes on a widget

    @Test fun a_shape_the_size_does_not_allow_falls_back_to_rounded_without_any_bitmap() {
        val budget = ImageBudget()
        today(W.data(), s4x2, WidgetConfig(shape = WidgetShape.COOKIE), budget)
        assertEquals(0, budget.used)
    }

    @Test fun scalloped_on_4x2_is_a_counted_bitmap() {
        val budget = ImageBudget()
        today(W.data(), s4x2, WidgetConfig(shape = WidgetShape.SCALLOPED), budget)
        assertTrue(budget.used > 0)
    }

    // ---- Plan

    @Test fun plan_hides_its_name_on_an_expressive_shape_and_shows_it_on_rounded() {
        assertTrue("Primary SIM" in W.texts(plan(W.data())))
        assertFalse("Primary SIM" in W.texts(plan(W.data(), WidgetConfig(shape = WidgetShape.COOKIE))))
    }

    @Test fun plan_states() {
        assertTrue("Can't read usage" in W.texts(plan(W.data(permission = false))))
        assertTrue("Over the cap" in W.texts(plan(W.data(plan = W.planState(used = 10_900_000_000L)))))
        val nearly = W.texts(plan(W.data(plan = W.planState(used = 9_000_000_000L), forecast = W.forecast(Instant.parse("2026-10-12T08:00:00Z")))))
        assertTrue(nearly.toString(), "90%" in nearly && "Runs out 12 Oct" in nearly)
    }

    @Test fun plan_tap_opens_that_plan() {
        assertTrue(W.intents(plan(W.data(plan = W.planState(id = 7L)))).contains("emberbyte://plans/7"))
    }

    @Test fun plan_outline_is_counted_and_under_360px() {
        val budget = ImageBudget()
        plan(W.data(), budget = budget)
        assertTrue(budget.used > 0)
        assertTrue("outline used ${budget.used}", budget.used <= 360 * 360 * 4)
    }

    // ---- Overview

    @Test fun overview_tiles_and_taps() {
        val d = W.data(plan = W.planState(id = 3L))
        val root = overview(d)
        val texts = W.texts(root)
        assertTrue(texts.toString(), "Today" in texts && "Mobile" in texts && "Wi-Fi" in texts)
        val intents = W.intents(root)
        assertTrue("Home: $intents", "emberbyte://home" in intents)
        assertTrue("Plan tile opens the plan: $intents", "emberbyte://plans/3" in intents)
    }

    @Test fun overview_states() {
        assertTrue("Can't read usage" in W.texts(overview(W.data(permission = false))))
        assertTrue("Over the cap" in W.texts(overview(W.data(plan = W.planState(used = 11_000_000_000L)))))
        val none = W.texts(overview(W.data(plan = null, allPlans = emptyList())))
        assertTrue(none.toString(), "No plan yet" in none && "Set up" in none)
    }

    @Test fun overview_honours_the_unit_setting() {
        val bin = W.texts(overview(W.data(today = 1_073_741_824L, units = UnitSystem.BINARY)))
        assertTrue(bin.toString(), "GiB" in bin)
    }

    @Test fun overview_scalloped_costs_a_counted_bitmap_rounded_costs_none() {
        val rounded = ImageBudget(); overview(W.data(), budget = rounded)
        val scalloped = ImageBudget(); overview(W.data(), config = WidgetConfig(shape = WidgetShape.SCALLOPED), budget = scalloped)
        assertEquals(0, rounded.used)
        assertTrue(scalloped.used > 0)
    }

    // ---- Dashboard

    @Test fun dashboard_blocks_open_their_screens() {
        val apps = listOf(AppUsage("com.example.browser", "Browser", 1, 500_000_000L, 0, null))
        val intents = W.intents(dashboard(W.data(plan = W.planState(id = 4L), apps = apps)))
        assertTrue(intents.toString(), "emberbyte://home" in intents)
        assertTrue(intents.toString(), "emberbyte://plans/4" in intents)
        assertTrue(intents.toString(), "emberbyte://history" in intents)
        assertTrue(intents.toString(), "emberbyte://apps/com.example.browser" in intents)
    }

    @Test fun dashboard_without_access_and_with_old_data() {
        assertTrue("Can't read usage" in W.texts(dashboard(W.data(permission = false))))
        assertTrue(W.texts(dashboard(W.data(lastSampleAt = W.NOW.minusSeconds(3600)))).any { it.startsWith("Updated ") })
    }

    @Test fun dashboard_has_a_week_chart_with_a_label_and_a_description() {
        val budget = ImageBudget()
        val root = dashboard(W.data(), budget)
        assertTrue("Last 7 days" in W.texts(root))
        assertTrue("Last 7 days of data use" in W.descriptions(root))
        assertTrue(budget.used > 0)
    }

    // ---- a plan with no cap

    @Test fun a_plan_with_no_cap_that_has_used_data_is_over_the_cap_and_says_100_percent() {
        val noCap = W.planState(cap = 0L, used = 1_000_000_000L)
        assertEquals(BudgetStateUi.Exceeded, budgetStateOf(noCap))
        assertEquals(100, percentOf(noCap))
        for (texts in listOf(W.texts(plan(W.data(plan = noCap))), W.texts(overview(W.data(plan = noCap))))) {
            assertTrue(texts.toString(), "100%" in texts && "Over the cap" in texts)
            assertFalse(texts.toString(), "0%" in texts)
        }
        assertTrue(W.texts(dashboard(W.data(plan = noCap))).toString(), "100%" in W.texts(dashboard(W.data(plan = noCap))))
    }

    @Test fun the_percentage_never_disagrees_with_the_state() {
        assertEquals(0, percentOf(W.planState(cap = 0L, used = 0L)))
        assertEquals(62, percentOf(W.planState(used = 6_200_000_000L)))
        assertEquals(100, percentOf(W.planState(used = 10_000_000_000L)))
        assertEquals(105, percentOf(W.planState(used = 10_500_000_000L)))
        for (used in listOf(0L, 5_000_000_000L, 8_000_000_000L, 10_000_000_000L, 12_000_000_000L)) {
            val p = W.planState(used = used)
            if (budgetStateOf(p) == BudgetStateUi.Exceeded) assertTrue("$used", percentOf(p) >= 100)
        }
    }
}
