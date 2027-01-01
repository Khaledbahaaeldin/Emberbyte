package io.github.khaledbahaaeldin.emberbyte.engine.plan

import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScope
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScopeMode
import io.github.khaledbahaaeldin.emberbyte.engine.model.CountedHours
import io.github.khaledbahaaeldin.emberbyte.engine.model.Cycle
import io.github.khaledbahaaeldin.emberbyte.engine.model.FreeRule
import io.github.khaledbahaaeldin.emberbyte.engine.model.Plan
import io.github.khaledbahaaeldin.emberbyte.engine.model.PlanState
import io.github.khaledbahaaeldin.emberbyte.engine.model.Rollover
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanScopeTest {
    private val utc = ZoneOffset.UTC
    private val allDays = DayOfWeek.entries.toSet()
    private val at = Instant.parse("2026-10-15T12:00:00Z") // window 2026-10-01 .. 2026-11-01 (UTC)
    private val youtube = "com.google.android.youtube"
    private val chat = "com.chat"

    private fun plan(
        scope: AppScope = AppScope(),
        hours: CountedHours? = null,
        zone: ZoneId = utc,
    ) = Plan(
        id = 1L, name = "P", subscriptionId = null, capBytes = 100_000L,
        cycle = Cycle.MonthlyOnDay(1, LocalTime.MIDNIGHT, zone), rollover = Rollover.None,
        scope = scope, countedHours = hours,
    )

    private fun hourly(startUtc: String, hours: Int, totalPerHour: Long, perApp: Map<String, Long> = emptyMap()): List<UsageSlice> {
        val first = Instant.parse(startUtc)
        return (0 until hours).flatMap { h ->
            val from = first.plus(h.toLong(), ChronoUnit.HOURS)
            val to = from.plus(1, ChronoUnit.HOURS)
            listOf(UsageSlice(from, to, null, totalPerHour)) +
                perApp.map { (pkg, bytes) -> UsageSlice(from, to, pkg, bytes) }
        }
    }

    private fun state(
        p: Plan,
        usage: List<UsageSlice>,
        rules: List<FreeRule> = emptyList(),
        now: Instant = at,
        approximate: Boolean = false,
    ): PlanState = PlanCalculator.state(p, now, usage, emptyList(), rules, 0L, approximate)

    private fun free(days: Set<DayOfWeek>, start: String, end: String, pkg: String? = null, id: Long = 1L) =
        FreeRule(id, 1L, "free$id", days, LocalTime.parse(start), LocalTime.parse(end), pkg)

    // 10 Oct 2026: every hour carries 1000 bytes of mobile traffic, of which YouTube 400, Chat 100 and 500 is system/other.
    private val day = hourly("2026-10-10T00:00:00Z", 24, 1000, mapOf(youtube to 400L, chat to 100L))

    @Test fun the_three_plans_from_issue_17_count_their_own_share_of_one_day() {
        val exceptYoutube = AppScope(AppScopeMode.EXCEPT, setOf(youtube))
        val dayData = plan(exceptYoutube, CountedHours(allDays, LocalTime.of(5, 0), LocalTime.MIDNIGHT))
        val nightData = plan(exceptYoutube, CountedHours(allDays, LocalTime.MIDNIGHT, LocalTime.of(5, 0)))
        val youtubeData = plan(AppScope(AppScopeMode.ONLY, setOf(youtube)))

        // 19 hours of (1000 - 400), 5 hours of (1000 - 400) and all 24 hours of 400.
        assertEquals(19 * 600L, state(dayData, day).usedBytes)
        assertEquals(5 * 600L, state(nightData, day).usedBytes)
        assertEquals(24 * 400L, state(youtubeData, day).usedBytes)
        // Nothing is counted twice: the three plans together cover everything the phone used.
        assertEquals(24 * 1000L, state(dayData, day).usedBytes + state(nightData, day).usedBytes + state(youtubeData, day).usedBytes)
    }

    @Test fun all_without_hours_matches_the_plain_total_exactly() {
        val plain = state(plan(), day)
        assertEquals(24 * 1000L, plain.usedBytes)
        // An unused package list under ALL changes nothing.
        val withIgnoredPackages = state(plan(AppScope(AppScopeMode.ALL, setOf(youtube))), day)
        assertEquals(plain, withIgnoredPackages.copy(plan = plain.plan))
        assertFalse(plain.isApproximate)
    }

    @Test fun all_with_hours_counts_the_totals_inside_the_hours() {
        val p = plan(hours = CountedHours(allDays, LocalTime.of(8, 0), LocalTime.of(20, 0)))
        assertEquals(12 * 1000L, state(p, day).usedBytes)
    }

    @Test fun only_with_no_packages_counts_nothing() {
        assertEquals(0L, state(plan(AppScope(AppScopeMode.ONLY, emptySet())), day).usedBytes)
    }

    @Test fun except_keeps_system_traffic_and_is_floored_at_zero() {
        // 500 of every 1000 is not owned by YouTube or Chat, so excluding both still counts it.
        val system = state(plan(AppScope(AppScopeMode.EXCEPT, setOf(youtube, chat))), day)
        assertEquals(24 * 500L, system.usedBytes)
        // Per-app slices that add up to more than the total never make the plan negative.
        val skewed = hourly("2026-10-10T00:00:00Z", 1, 100, mapOf(youtube to 150L))
        assertEquals(0L, state(plan(AppScope(AppScopeMode.EXCEPT, setOf(youtube))), skewed).usedBytes)
    }

    @Test fun hours_that_cross_midnight_count_both_sides() {
        val twoDays = hourly("2026-10-10T00:00:00Z", 48, 1000)
        val p = plan(hours = CountedHours(allDays, LocalTime.of(22, 0), LocalTime.of(2, 0)))
        // Per day: 00-02 (tail of the night before) and 22-24.
        assertEquals(8 * 1000L, state(p, twoDays).usedBytes)
    }

    @Test fun hours_only_count_on_the_chosen_days() {
        // 10 Oct 2026 is a Saturday.
        val saturday = plan(hours = CountedHours(setOf(DayOfWeek.SATURDAY), LocalTime.of(8, 0), LocalTime.of(10, 0)))
        val monday = plan(hours = CountedHours(setOf(DayOfWeek.MONDAY), LocalTime.of(8, 0), LocalTime.of(10, 0)))
        assertEquals(2 * 1000L, state(saturday, day).usedBytes)
        assertEquals(0L, state(monday, day).usedBytes)
    }

    @Test fun counted_hours_follow_the_clock_on_a_spring_forward_day() {
        val ny = ZoneId.of("America/New_York")
        // 8 Mar 2026: 02:00 -> 03:00 does not exist, so the day has 23 hours (05:00Z to 04:00Z next day).
        val springDay = hourly("2026-03-08T05:00:00Z", 23, 1000)
        val p = plan(hours = CountedHours(allDays, LocalTime.of(1, 0), LocalTime.of(4, 0)), zone = ny)
        // 01:00 EST = 06:00Z, 04:00 EDT = 08:00Z: only two real hours.
        assertEquals(2 * 1000L, state(p, springDay, now = Instant.parse("2026-03-15T12:00:00Z")).usedBytes)
    }

    @Test fun counted_hours_follow_the_clock_on_a_fall_back_day() {
        val ny = ZoneId.of("America/New_York")
        // 1 Nov 2026: 01:00-02:00 happens twice, so the day has 25 hours (04:00Z to 05:00Z next day).
        val fallDay = hourly("2026-11-01T04:00:00Z", 25, 1000)
        val p = plan(hours = CountedHours(allDays, LocalTime.of(1, 0), LocalTime.of(3, 0)), zone = ny)
        // 01:00 EDT = 05:00Z, 03:00 EST = 08:00Z: three real hours.
        assertEquals(3 * 1000L, state(p, fallDay, now = Instant.parse("2026-11-15T12:00:00Z")).usedBytes)
    }

    @Test fun a_free_window_is_only_taken_from_what_the_plan_counted() {
        val p = plan(hours = CountedHours(allDays, LocalTime.of(8, 0), LocalTime.of(20, 0)))
        // Free 10-12 (inside the hours) and 18-23 (only 18-20 is inside the hours).
        val rules = listOf(free(allDays, "10:00", "12:00", id = 1), free(allDays, "18:00", "23:00", id = 2))
        val s = state(p, day, rules)
        assertEquals(4 * 1000L, s.freeBytes)
        assertEquals(8 * 1000L, s.usedBytes)
    }

    @Test fun overlapping_free_windows_are_not_subtracted_twice() {
        val p = plan(hours = CountedHours(allDays, LocalTime.of(8, 0), LocalTime.of(20, 0)))
        val rules = listOf(free(allDays, "10:00", "14:00", id = 1), free(allDays, "12:00", "16:00", id = 2))
        val s = state(p, day, rules)
        assertEquals(6 * 1000L, s.freeBytes)
        assertEquals(6 * 1000L, s.usedBytes)
    }

    @Test fun free_windows_follow_the_app_scope() {
        val p = plan(AppScope(AppScopeMode.ONLY, setOf(youtube)), CountedHours(allDays, LocalTime.of(8, 0), LocalTime.of(20, 0)))
        val rules = listOf(
            free(allDays, "10:00", "12:00", id = 1),                    // everyone: takes YouTube's 2 hours
            free(allDays, "14:00", "15:00", pkg = youtube, id = 2),     // YouTube is in scope: 1 hour
            free(allDays, "16:00", "17:00", pkg = chat, id = 3),        // Chat is not counted by this plan: ignored
        )
        val s = state(p, day, rules)
        assertEquals(3 * 400L, s.freeBytes)
        assertEquals(12 * 400L - 3 * 400L, s.usedBytes)
    }

    @Test fun an_app_free_window_inside_an_except_plan_removes_that_apps_bytes() {
        val p = plan(AppScope(AppScopeMode.EXCEPT, setOf(youtube)))
        val s = state(p, day, listOf(free(allDays, "10:00", "12:00", pkg = chat)))
        assertEquals(24 * 600L - 2 * 100L, s.usedBytes)
        // An app free window for the excluded app has nothing to remove.
        val ignored = state(p, day, listOf(free(allDays, "10:00", "12:00", pkg = youtube)))
        assertEquals(24 * 600L, ignored.usedBytes)
    }

    @Test fun the_free_bytes_helper_agrees_with_the_state() {
        val p = plan(hours = CountedHours(allDays, LocalTime.of(8, 0), LocalTime.of(20, 0)))
        val rules = listOf(free(allDays, "10:00", "12:00"))
        val s = state(p, day, rules)
        assertEquals(s.freeBytes, PlanCalculator.freeBytes(p, day, rules, s.window))
    }

    @Test fun scoped_plans_with_hours_are_approximate_but_the_others_are_not() {
        val hours = CountedHours(allDays, LocalTime.of(8, 0), LocalTime.of(20, 0))
        assertTrue(state(plan(AppScope(AppScopeMode.ONLY, setOf(youtube)), hours), day).isApproximate)
        assertTrue(state(plan(AppScope(AppScopeMode.EXCEPT, setOf(youtube)), hours), day).isApproximate)
        assertFalse(state(plan(AppScope(AppScopeMode.ONLY, setOf(youtube))), day).isApproximate)
        assertFalse(state(plan(hours = hours), day).isApproximate)
        assertTrue(state(plan(), day, approximate = true).isApproximate)
    }

    @Test fun used_bytes_of_a_day_window_is_what_the_plan_counts_there_and_isScoped_says_when_it_restricts() {
        val exceptYoutube = plan(AppScope(AppScopeMode.EXCEPT, setOf(youtube)), CountedHours(allDays, LocalTime.of(5, 0), LocalTime.MIDNIGHT))
        val window = io.github.khaledbahaaeldin.emberbyte.engine.model.CycleWindow(Instant.parse("2026-10-10T00:00:00Z"), Instant.parse("2026-10-11T00:00:00Z"))
        assertEquals(19 * 600L, PlanCalculator.usedBytes(exceptYoutube, day, emptyList(), window))
        assertEquals(24 * 1000L, PlanCalculator.usedBytes(plan(), day, emptyList(), window))
        assertTrue(PlanCalculator.isScoped(exceptYoutube))
        assertFalse(PlanCalculator.isScoped(plan()))
    }
}
