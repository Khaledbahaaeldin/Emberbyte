package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.Emittable
import androidx.test.core.app.ApplicationProvider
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

/** A plan that has not started yet (spec 8.4 "starts later"): the date, or "next cycle", and no budget figures. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetDormantTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val palette = ThemePresets.first { it.id == "dusk" }.dark
    private val s2x2 = DpSize(110.dp, 110.dp)
    private val s4x2 = DpSize(250.dp, 110.dp)
    private val sOverview = DpSize(260.dp, 140.dp)

    private val withDate = W.planState(dormant = true, startsAt = Instant.parse("2026-11-01T00:00:00Z"), used = 0L)
    private val withoutDate = W.planState(dormant = true, startsAt = null, used = 0L)

    private fun today(d: WidgetData, size: DpSize = s2x2): Emittable =
        renderGlanceTree(context, size) { TodayWidget().TodayContent(d, palette, ImageBudget(), size) }

    private fun plan(d: WidgetData): Emittable =
        renderGlanceTree(context, s2x2) { PlanWidget().PlanContent(d, palette, ImageBudget(), s2x2) }

    private fun overview(d: WidgetData): Emittable =
        renderGlanceTree(context, sOverview) { BentoWidget().BentoContent(d, palette, ImageBudget(), sOverview) }

    private fun allPlans(d: WidgetData): Emittable =
        renderGlanceTree(context, s4x2) { PlansWidget().PlansContent(d, palette, ImageBudget(), s4x2) }

    private fun allWidgets(d: WidgetData): Map<String, List<String>> = mapOf(
        "today 2x2" to W.texts(today(d)),
        "today 4x2" to W.texts(today(d, s4x2)),
        "plan" to W.texts(plan(d)),
        "overview" to W.texts(overview(d)),
        "all plans" to W.texts(allPlans(d)),
    )

    @Test fun the_state_is_starts_later_for_a_dormant_front_plan_and_for_dormant_text_alone() {
        assertEquals(WidgetState.STARTS_LATER, stateOf(W.data(plan = withDate)))
        assertEquals(WidgetState.STARTS_LATER, stateOf(W.data(plan = null, allPlans = listOf(withDate))))
        assertEquals(WidgetState.STARTS_LATER, stateOf(W.data(plan = null, allPlans = emptyList(), dormantText = "Starts next cycle")))
    }

    @Test fun a_dormant_plan_with_a_date_says_starts_that_date_on_every_widget() {
        for ((name, texts) in allWidgets(W.data(plan = withDate))) {
            assertTrue("$name: $texts", "Starts 1 Nov" in texts)
            assertFalse("$name shows a percentage: $texts", texts.any { it.endsWith("%") && it != "%" })
            assertFalse("$name says over the cap: $texts", "Over the cap" in texts)
        }
    }

    @Test fun a_dormant_plan_without_a_date_says_starts_next_cycle_on_every_widget() {
        for ((name, texts) in allWidgets(W.data(plan = withoutDate))) {
            assertTrue("$name: $texts", "Starts next cycle" in texts)
            assertFalse("$name shows a percentage: $texts", texts.any { it.endsWith("%") && it != "%" })
        }
    }

    @Test fun with_only_dormant_plans_the_earliest_start_is_the_one_shown() {
        val later = W.planState(id = 2L, name = "Later", dormant = true, startsAt = Instant.parse("2026-12-05T00:00:00Z"), used = 0L)
        val data = W.data(plan = null, allPlans = listOf(later, withDate), dormantText = "Starts 1 Nov")
        assertEquals(WidgetState.STARTS_LATER, stateOf(data))
        assertTrue("Starts 1 Nov" in W.texts(today(data)))
        assertTrue("Starts 1 Nov" in W.texts(overview(data)))
    }

    @Test fun with_no_front_plan_and_only_the_loaders_text_that_text_is_shown() {
        val data = W.data(plan = null, allPlans = emptyList(), dormantText = "Starts next cycle")
        assertTrue("Starts next cycle" in W.texts(today(data)))
        assertTrue("Starts next cycle" in W.texts(plan(data)))
        assertTrue("Starts next cycle" in W.texts(overview(data)))
    }

    @Test fun all_plans_puts_a_dormant_plan_last_with_its_date_and_no_bar_figure() {
        val live = W.planState(id = 1L, name = "Live", used = 1_000_000_000L)
        val data = W.data(plan = live, allPlans = listOf(live, withDate.copy(plan = withDate.plan.copy(id = 2L, name = "Later"))))
        val texts = W.texts(allPlans(data))
        assertEquals(listOf("Live", "Later"), texts.filter { it == "Live" || it == "Later" })
        assertTrue(texts.toString(), "Starts 1 Nov" in texts)
    }
}
