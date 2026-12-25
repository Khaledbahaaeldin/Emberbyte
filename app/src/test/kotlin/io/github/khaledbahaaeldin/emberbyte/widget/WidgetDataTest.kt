package io.github.khaledbahaaeldin.emberbyte.widget

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import io.github.khaledbahaaeldin.emberbyte.AppGraph
import io.github.khaledbahaaeldin.emberbyte.data.fake.InMemoryPlanStore
import io.github.khaledbahaaeldin.emberbyte.data.fake.InMemoryUsageStore
import io.github.khaledbahaaeldin.emberbyte.data.fake.FakeSettingsRepository
import io.github.khaledbahaaeldin.emberbyte.data.PermissionState
import io.github.khaledbahaaeldin.emberbyte.data.PermissionRepository
import io.github.khaledbahaaeldin.emberbyte.data.UnitSystem
import io.github.khaledbahaaeldin.emberbyte.data.UsageRepository
import io.github.khaledbahaaeldin.emberbyte.data.plan.RoomPlanRepository
import io.github.khaledbahaaeldin.emberbyte.engine.model.*
import io.github.khaledbahaaeldin.emberbyte.engine.usage.MinuteTotal
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetDataTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val clock = Clock.fixed(Instant.parse("2026-10-10T12:00:00Z"), ZoneOffset.UTC)

    @After fun cleanupPlans() = runBlocking {
        val graph = AppGraph(app, clock)
        graph.plans.observePlans().first().forEach { graph.plans.deletePlan(it.id) }
    }

    private class FakeUsageRepo(
        private val today: DayUsage = DayUsage(LocalDate.of(2026, 10, 10), 100, 0),
        private val apps: List<AppUsage> = emptyList(),
        private val speed: LiveSpeed? = null,
        private val speedFlow: Flow<LiveSpeed> = speed?.let { flowOf(it) } ?: emptyFlow()
    ) : UsageRepository {
        override fun observeLiveSpeed(): Flow<LiveSpeed> = speedFlow
        override fun observeToday(filter: UsageFilter): Flow<DayUsage> = flowOf(today)
        override fun observeSeries(range: DateRange, granularity: Granularity, filter: UsageFilter): Flow<List<UsagePoint>> = emptyFlow()
        override fun observeApps(range: DateRange, filter: UsageFilter, sort: AppSort): Flow<List<AppUsage>> = flowOf(apps)
        override fun observeAppSeries(packageName: String, range: DateRange, granularity: Granularity): Flow<List<UsagePoint>> = emptyFlow()
        override fun observeCoverage(): Flow<CoverageStatus> = emptyFlow()
        override suspend fun refreshNow(): Outcome<Unit> = Outcome.Success(Unit)
    }

    @Test fun load_without_plan() = runBlocking {
        val usage = FakeUsageRepo()
        val plans = RoomPlanRepository(InMemoryPlanStore(), InMemoryUsageStore(), clock, ticks = flowOf(clock.instant()))
        val settings = FakeSettingsRepository()
        val snapshot = WidgetData.load(usage, plans, settings, clock)
        assertNull(snapshot.plan)
        assertNull(snapshot.forecast)
    }

    @Test fun load_speed_timeout() = runBlocking {
        val usage = FakeUsageRepo(speedFlow = emptyFlow())
        val plans = RoomPlanRepository(InMemoryPlanStore(), InMemoryUsageStore(), clock, ticks = flowOf(clock.instant()))
        val settings = FakeSettingsRepository()
        val snapshot = WidgetData.load(usage, plans, settings, clock, speedTimeoutMillis = 50L)
        assertNull(snapshot.speed)
    }

    @Test fun load_top_apps_sorted_and_capped() = runBlocking {
        val apps = listOf(
            AppUsage("a", "App A", 1, 100L, 0, null),
            AppUsage("b", "App B", 2, 300L, 0, null),
            AppUsage("c", "App C", 3, 200L, 0, null),
        )
        val usage = FakeUsageRepo(apps = apps)
        val plans = RoomPlanRepository(InMemoryPlanStore(), InMemoryUsageStore(), clock, ticks = flowOf(clock.instant()))
        val settings = FakeSettingsRepository()
        val snapshot = WidgetData.load(usage, plans, settings, clock)
        assertEquals(2, snapshot.topApps.size)
        assertEquals("App B", snapshot.topApps[0].label)
        assertEquals("App C", snapshot.topApps[1].label)
    }

    @Test fun load_units_from_settings() = runBlocking {
        val usage = FakeUsageRepo()
        val plans = RoomPlanRepository(InMemoryPlanStore(), InMemoryUsageStore(), clock, ticks = flowOf(clock.instant()))
        val settings = FakeSettingsRepository()
        settings.update { it.copy(unitSystem = UnitSystem.BINARY) }
        val snapshot = WidgetData.load(usage, plans, settings, clock)
        assertEquals(UnitSystem.BINARY, snapshot.units)
    }

    @Test fun data_uses_the_front_plan_by_urgency() = runBlocking {
        val now = Instant.parse("2026-10-10T12:00:00Z")
        val graph = AppGraph(app, Clock.fixed(now, ZoneOffset.UTC))

        // Create 2 active plans: plan 1 safe, plan 2 near cap (higher urgency)
        val cycle = Cycle.MonthlyOnDay(1, LocalTime.MIDNIGHT, ZoneOffset.UTC)
        val p1 = Plan(id = 1L, name = "Safe Plan", subscriptionId = null, capBytes = 10_000_000_000L, cycle = cycle, rollover = Rollover.None)
        val p2 = Plan(id = 2L, name = "Urgent Plan", subscriptionId = null, capBytes = 5_000_000_000L, cycle = cycle, rollover = Rollover.None)
        graph.planStore.upsertPlan(p1)
        graph.planStore.upsertPlan(p2)

        // Seed minute usage for plan 2: 4.8 GB used -> 96% fraction used
        graph.usage.refreshNow() // ensure db ready
        val usageStore = io.github.khaledbahaaeldin.emberbyte.data.store.UsageStores.create(app)
        usageStore.addMinute(MinuteTotal(now.minusSeconds(60), NetworkKind.MOBILE, -1, 4_800_000_000L, 0))

        val data: WidgetData = loadWidgetData(graph, now, app)
        assertNotNull(data.plan)
        assertEquals(2L, data.plan?.plan?.id)
        assertEquals("Urgent Plan", data.plan?.plan?.name)
    }

    @Test fun dormant_front_candidate_is_skipped_and_text_is_shown_for_a_dormant_only_set() = runBlocking {
        val now = Instant.parse("2026-10-10T12:00:00Z")
        val graph = AppGraph(app, Clock.fixed(now, ZoneOffset.UTC))

        // Remove any existing plans to ensure only the dormant plan is active
        val existingPlans = graph.plans.observePlans().first()
        for (p in existingPlans) {
            graph.plans.deletePlan(p.id)
        }

        val cycle = Cycle.MonthlyOnDay(1, LocalTime.MIDNIGHT, ZoneOffset.UTC)
        val startsAt = Instant.parse("2026-11-01T00:00:00Z")
        val dormantPlan = Plan(
            id = 10L,
            name = "Travel eSIM",
            subscriptionId = null,
            capBytes = 10_000_000_000L,
            cycle = cycle,
            rollover = Rollover.None,
            firstCycle = FirstCycle.StartsNextCycle(startsAt)
        )
        graph.planStore.upsertPlan(dormantPlan)

        val data: WidgetData = loadWidgetData(graph, now, app)
        // Dormant front candidate is skipped: front is null, so data.plan is null
        assertNull(data.plan)

        // For a dormant-only set, dormantText resolves to "Starts 1 Nov"
        val dormantText = resolveDormantText(graph, now, app)
        assertEquals("Starts 1 Nov", dormantText)
        // The words come from the string resources, so a translation reaches them.
        assertEquals(app.getString(io.github.khaledbahaaeldin.emberbyte.R.string.w_starts_on, "1 Nov"), dormantText)
    }

    @Test fun permission_missing_gives_the_permission_block_and_no_figures() = runBlocking {
        val now = Instant.parse("2026-10-10T12:00:00Z")
        val graph = AppGraph(app, Clock.fixed(now, ZoneOffset.UTC))

        val data: WidgetData = loadWidgetData(graph, now, app, permissionOverride = false)
        assertFalse(data.permissionGranted)
    }

    @Test fun estimated_data_sets_the_flag() = runBlocking {
        val now = Instant.parse("2026-10-10T12:00:00Z")
        val graph = AppGraph(app, Clock.fixed(now, ZoneOffset.UTC))

        // Create a SIM-bound plan with unknown SIM traffic or coverage gap -> approximate
        val cycle = Cycle.MonthlyOnDay(1, LocalTime.MIDNIGHT, ZoneOffset.UTC)
        val plan = Plan(id = 5L, name = "Bound Plan", subscriptionId = 1, capBytes = 10_000_000_000L, cycle = cycle, rollover = Rollover.None)
        graph.planStore.upsertPlan(plan)

        val usageStore = io.github.khaledbahaaeldin.emberbyte.data.store.UsageStores.create(app)
        // Add minute row with unknown subscription -1 -> triggers isApproximate = true
        usageStore.addMinute(MinuteTotal(now.minusSeconds(120), NetworkKind.MOBILE, -1, 500_000_000L, 0))

        val data: WidgetData = loadWidgetData(graph, now, app)
        assertTrue(data.estimated)
    }

    @Test fun week_has_exactly_seven_dated_days_zero_filled_with_today_last() {
        val zone = ZoneOffset.UTC
        val today = LocalDate.of(2026, 10, 10)
        val points = listOf(
            UsagePoint(today.minusDays(6).atStartOfDay(zone).toInstant(), 100L, 50L),
            UsagePoint(today.minusDays(3).atStartOfDay(zone).toInstant(), 7L, 0L),
            UsagePoint(today.atStartOfDay(zone).toInstant(), 1L, 2L),
        )
        val week = weekDays(points, today, zone)
        assertEquals(7, week.size)
        assertEquals(today, week.last().date)
        assertEquals(today.minusDays(6), week.first().date)
        assertEquals(listOf(150L, 0L, 0L, 7L, 0L, 0L, 3L), week.map { it.bytes })
    }

    @Test fun week_with_no_points_is_seven_zero_days() {
        val week = weekDays(emptyList(), LocalDate.of(2026, 10, 10), ZoneOffset.UTC)
        assertEquals(7, week.size)
        assertTrue(week.all { it.bytes == 0L })
    }

    @Test fun week_ignores_points_outside_the_seven_days() {
        val zone = ZoneOffset.UTC
        val today = LocalDate.of(2026, 10, 10)
        val old = UsagePoint(today.minusDays(9).atStartOfDay(zone).toInstant(), 999L, 0L)
        assertTrue(weekDays(listOf(old), today, zone).all { it.bytes == 0L })
    }

    @Test fun data_carries_all_plans_by_urgency_the_front_plans_allowance_and_a_full_week() = runBlocking {
        val now = Instant.parse("2026-10-10T12:00:00Z")
        val graph = AppGraph(app, Clock.fixed(now, ZoneOffset.UTC))
        val cycle = Cycle.MonthlyOnDay(1, LocalTime.MIDNIGHT, ZoneOffset.UTC)
        graph.planStore.upsertPlan(Plan(id = 21L, name = "Safe", subscriptionId = null, capBytes = 10_000_000_000L, cycle = cycle, rollover = Rollover.None))
        graph.planStore.upsertPlan(Plan(id = 22L, name = "Urgent", subscriptionId = null, capBytes = 5_000_000_000L, cycle = cycle, rollover = Rollover.None))
        graph.usage.refreshNow()
        val usageStore = io.github.khaledbahaaeldin.emberbyte.data.store.UsageStores.create(app)
        usageStore.addMinute(MinuteTotal(now.minusSeconds(60), NetworkKind.MOBILE, -1, 4_800_000_000L, 0))

        val data = loadWidgetData(graph, now, app)

        assertEquals(listOf(22L, 21L), data.allPlans.map { it.plan.id })
        val front = data.plan!!
        assertEquals(22L, front.plan.id)
        // The very function the Plans screen uses, and a real figure (200 MB left over the days left).
        assertEquals(io.github.khaledbahaaeldin.emberbyte.plans.dailyAllowance(front.remainingBytes, front.daysLeft), data.dailyAllowanceBytes)
        assertTrue("daysLeft=${front.daysLeft}", front.daysLeft > 0 && front.remainingBytes > 0L)
        assertEquals(front.remainingBytes / front.daysLeft, data.dailyAllowanceBytes)
        assertEquals(7, data.week.size)
        assertEquals(LocalDate.of(2026, 10, 10), data.week.last().date)
        // The forecast, when there is enough history for one, belongs to the front plan.
        data.forecast?.let { assertEquals(22L, it.planId) }
        Unit
    }

    @Test fun no_active_plan_means_no_allowance_no_forecast_and_no_plans() = runBlocking {
        val now = Instant.parse("2026-10-10T12:00:00Z")
        val graph = AppGraph(app, Clock.fixed(now, ZoneOffset.UTC))
        graph.plans.observePlans().first().forEach { graph.plans.deletePlan(it.id) }
        val data = loadWidgetData(graph, now, app)
        assertTrue(data.allPlans.isEmpty())
        assertNull(data.dailyAllowanceBytes)
        assertNull(data.forecast)
        assertEquals(7, data.week.size)
    }

    @Test fun permission_missing_still_gives_a_zeroed_week_so_charts_never_crash() = runBlocking {
        val now = Instant.parse("2026-10-10T12:00:00Z")
        val graph = AppGraph(app, Clock.fixed(now, ZoneOffset.UTC))
        val data = loadWidgetData(graph, now, app, permissionOverride = false)
        assertEquals(7, data.week.size)
        assertTrue(data.allPlans.isEmpty())
    }

    @Test fun the_allowance_is_never_a_figure_on_the_last_day_or_with_nothing_left() {
        val dailyAllowance = { r: Long, d: Int -> io.github.khaledbahaaeldin.emberbyte.plans.dailyAllowance(r, d) }
        assertNull(dailyAllowance(5_000_000_000L, 0))
        assertNull(dailyAllowance(5_000_000_000L, -1))
        assertNull(dailyAllowance(0L, 10))
        assertNull(dailyAllowance(-1L, 10))
        assertEquals(500_000_000L, dailyAllowance(5_000_000_000L, 10))
    }
}
