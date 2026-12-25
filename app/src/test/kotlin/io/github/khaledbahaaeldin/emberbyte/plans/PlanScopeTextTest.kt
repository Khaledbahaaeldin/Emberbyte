package io.github.khaledbahaaeldin.emberbyte.plans

import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScope
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScopeMode
import io.github.khaledbahaaeldin.emberbyte.engine.model.CountedHours
import io.github.khaledbahaaeldin.emberbyte.engine.model.Cycle
import io.github.khaledbahaaeldin.emberbyte.engine.model.CycleWindow
import io.github.khaledbahaaeldin.emberbyte.engine.model.Plan
import io.github.khaledbahaaeldin.emberbyte.engine.model.PlanState
import io.github.khaledbahaaeldin.emberbyte.engine.model.Rollover
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** A4: how a scoped plan describes itself, when two plans overlap, and what an uninstalled app shows. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlanScopeTextTest {
    private val now = Instant.parse("2026-10-10T12:00:00Z")
    private fun UiText.en() = resolve(RuntimeEnvironment.getApplication().resources)
    private val labels = mapOf("com.video" to "YouTube", "com.web" to "Chrome", "com.music" to "Spotify")
    private fun label(pkg: String) = labels[pkg] ?: pkg

    private fun plan(scope: AppScope = AppScope(), hours: CountedHours? = null, id: Long = 1) =
        Plan(id, "P$id", null, 10_000_000_000L, Cycle.MonthlyOnDay(1, LocalTime.MIDNIGHT, ZoneOffset.UTC), Rollover.None, scope = scope, countedHours = hours)

    private fun state(plan: Plan, used: Long = 0, approx: Boolean = false) = PlanState(
        plan, CycleWindow(now.minusSeconds(86_400 * 9), now.plusSeconds(86_400 * 9)), 10_000_000_000L, used, 10_000_000_000L - used,
        0, 0, 0, 9, used / 10_000_000_000f, approx,
    )

    private fun card(plan: Plan, used: Long = 0, approx: Boolean = false) =
        planCardUi(state(plan, used, approx), null, emptyList(), null, ByteUnits.DECIMAL, now, ZoneOffset.UTC, Locale.ENGLISH, labelOf = ::label)

    private fun chips(plan: Plan) = card(plan).scopeChips.map { it.en() }

    @Test fun an_unscoped_plan_has_no_chips_and_no_flags() {
        val c = card(plan())
        assertTrue(c.scopeChips.isEmpty()); assertFalse(c.scopeApproximate); assertFalse(c.scopeNoData)
    }

    @Test fun one_app_reads_as_that_app_only() =
        assertEquals(listOf("YouTube only"), chips(plan(AppScope(AppScopeMode.ONLY, setOf("com.video")))))

    @Test fun all_except_names_the_left_out_app() =
        assertEquals(listOf("All except YouTube"), chips(plan(AppScope(AppScopeMode.EXCEPT, setOf("com.video")))))

    @Test fun two_apps_are_listed_and_more_are_counted() {
        assertEquals(listOf("Chrome, YouTube only"), chips(plan(AppScope(AppScopeMode.ONLY, setOf("com.video", "com.web")))))
        assertEquals(listOf("Chrome, Spotify and 1 other only"), chips(plan(AppScope(AppScopeMode.ONLY, setOf("com.video", "com.web", "com.music")))))
    }

    @Test fun counted_hours_get_their_own_chip() {
        val hours = CountedHours(DayOfWeek.entries.toSet(), LocalTime.of(5, 0), LocalTime.MIDNIGHT)
        assertEquals(listOf("YouTube only", "05:00 to 00:00"), chips(plan(AppScope(AppScopeMode.ONLY, setOf("com.video")), hours)))
        assertEquals(listOf("05:00 to 00:00"), chips(plan(hours = hours)))
    }

    @Test fun an_app_that_is_no_longer_installed_shows_its_package_name() =
        assertEquals(listOf("com.gone.app only"), chips(plan(AppScope(AppScopeMode.ONLY, setOf("com.gone.app")))))

    @Test fun an_approximate_scoped_plan_is_flagged_and_an_approximate_plain_one_is_not() {
        assertTrue(card(plan(AppScope(AppScopeMode.ONLY, setOf("com.video"))), used = 1_000_000_000L, approx = true).scopeApproximate)
        assertFalse(card(plan(AppScope(AppScopeMode.ONLY, setOf("com.video"))), used = 1_000_000_000L, approx = false).scopeApproximate)
        assertFalse(card(plan(), used = 1_000_000_000L, approx = true).scopeApproximate)
    }

    @Test fun a_scoped_plan_with_zero_used_and_a_guessed_figure_has_no_data_yet() {
        assertTrue(card(plan(AppScope(AppScopeMode.ONLY, setOf("com.video"))), used = 0, approx = true).scopeNoData)
        assertFalse(card(plan(AppScope(AppScopeMode.ONLY, setOf("com.video"))), used = 0, approx = false).scopeNoData)
        assertFalse(card(plan(), used = 0, approx = true).scopeNoData)
    }

    private fun overlap(a: Plan, b: Plan) = scopesOverlap(a, b)

    @Test fun plans_that_count_everything_overlap_anything() {
        assertTrue(overlap(plan(), plan(AppScope(AppScopeMode.ONLY, setOf("com.video")), id = 2)))
        assertTrue(overlap(plan(), plan(id = 2)))
    }

    @Test fun only_plans_overlap_when_they_share_an_app() {
        val video = plan(AppScope(AppScopeMode.ONLY, setOf("com.video")))
        assertFalse(overlap(video, plan(AppScope(AppScopeMode.ONLY, setOf("com.web")), id = 2)))
        assertTrue(overlap(video, plan(AppScope(AppScopeMode.ONLY, setOf("com.video", "com.web")), id = 2)))
    }

    @Test fun an_only_plan_and_an_except_plan_overlap_unless_the_except_list_covers_it() {
        val video = plan(AppScope(AppScopeMode.ONLY, setOf("com.video")))
        assertFalse(overlap(video, plan(AppScope(AppScopeMode.EXCEPT, setOf("com.video")), id = 2)))
        assertTrue(overlap(video, plan(AppScope(AppScopeMode.EXCEPT, setOf("com.web")), id = 2)))
    }

    @Test fun two_except_plans_overlap() =
        assertTrue(overlap(plan(AppScope(AppScopeMode.EXCEPT, setOf("com.video"))), plan(AppScope(AppScopeMode.EXCEPT, setOf("com.web")), id = 2)))

    @Test fun plans_whose_counted_hours_never_meet_do_not_overlap() {
        val night = CountedHours(DayOfWeek.entries.toSet(), LocalTime.of(0, 0), LocalTime.of(6, 0))
        val day = CountedHours(DayOfWeek.entries.toSet(), LocalTime.of(6, 0), LocalTime.of(23, 0))
        assertFalse(overlap(plan(hours = night), plan(hours = day, id = 2)))
        assertTrue(overlap(plan(hours = night), plan(hours = night.copy(start = LocalTime.of(5, 0)), id = 2)))
        // Midnight-crossing window against its own daytime complement.
        assertFalse(overlap(plan(hours = CountedHours(DayOfWeek.entries.toSet(), LocalTime.of(23, 0), LocalTime.of(6, 0))), plan(hours = day.copy(end = LocalTime.of(23, 0)), id = 2)))
        assertFalse(overlap(plan(hours = CountedHours(setOf(DayOfWeek.MONDAY), LocalTime.of(1, 0), LocalTime.of(2, 0))), plan(hours = CountedHours(setOf(DayOfWeek.TUESDAY), LocalTime.of(1, 0), LocalTime.of(2, 0)), id = 2)))
    }

    @Test fun the_summary_flags_overlapping_active_plans() {
        val s = summarize(listOf(state(plan()), state(plan(AppScope(AppScopeMode.ONLY, setOf("com.video")), id = 2))), now, ZoneOffset.UTC)!!
        assertTrue(s.overlapping)
        val separate = summarize(listOf(state(plan(AppScope(AppScopeMode.ONLY, setOf("com.web")))), state(plan(AppScope(AppScopeMode.ONLY, setOf("com.video")), id = 2))), now, ZoneOffset.UTC)!!
        assertFalse(separate.overlapping)
    }

    @Test fun the_three_plans_from_issue_17_read_correctly() {
        val everyDay = DayOfWeek.entries.toSet()
        val except = AppScope(AppScopeMode.EXCEPT, setOf("com.video"))
        val day = plan(except, CountedHours(everyDay, LocalTime.of(5, 0), LocalTime.MIDNIGHT), id = 1)
        val night = plan(except, CountedHours(everyDay, LocalTime.MIDNIGHT, LocalTime.of(5, 0)), id = 2)
        val video = plan(AppScope(AppScopeMode.ONLY, setOf("com.video")), id = 3)
        assertEquals(listOf("All except YouTube", "05:00 to 00:00"), chips(day))
        assertEquals(listOf("All except YouTube", "00:00 to 05:00"), chips(night))
        assertEquals(listOf("YouTube only"), chips(video))
        // Day and night never meet, so they do not overlap each other; YouTube-only overlaps neither.
        assertFalse(scopesOverlap(day, night))
        assertFalse(scopesOverlap(day, video))
        assertFalse(scopesOverlap(night, video))
    }
}
