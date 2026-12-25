package io.github.khaledbahaaeldin.emberbyte.widget

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppUsage
import io.github.khaledbahaaeldin.emberbyte.engine.model.Cycle
import io.github.khaledbahaaeldin.emberbyte.engine.model.CycleWindow
import io.github.khaledbahaaeldin.emberbyte.engine.model.Plan
import io.github.khaledbahaaeldin.emberbyte.engine.model.PlanState
import io.github.khaledbahaaeldin.emberbyte.engine.model.Rollover
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.palette.ThemePresets
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AllWidgetsBudgetTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val palette = ThemePresets.first { it.id == "dusk" }.dark

    private fun samplePlanState(): PlanState {
        val now = Instant.parse("2026-10-10T12:00:00Z")
        val cycle = Cycle.MonthlyOnDay(1, LocalTime.MIDNIGHT, ZoneOffset.UTC)
        val plan = Plan(id = 1L, name = "Primary SIM", subscriptionId = null, capBytes = 10_000_000_000L, cycle = cycle, rollover = Rollover.None)
        return PlanState(
            plan = plan,
            window = CycleWindow(now.minusSeconds(86400), now.plusSeconds(86400 * 18)),
            effectiveCapBytes = 10_000_000_000L,
            usedBytes = 6_200_000_000L,
            remainingBytes = 3_800_000_000L,
            rolledOverBytes = 0L,
            addOnBytes = 0L,
            freeBytes = 0L,
            daysLeft = 18,
            fractionUsed = 0.62f,
            isApproximate = false,
            isDormant = false,
            startsAt = null,
        )
    }

    private fun fullData(): WidgetData = WidgetData(
        todayBytes = 1_240_000_000L,
        plan = samplePlanState(),
        topApps = listOf(
            AppUsage("com.example.browser", "Browser", 10001, 500_000_000L, 100_000_000L, null),
            AppUsage("com.example.video", "Video Player", 10002, 300_000_000L, 50_000_000L, null),
            AppUsage("com.example.music", "Music App", 10003, 200_000_000L, 50_000_000L, null),
        ),
        mobileBytes = 1_000_000_000L,
        wifiBytes = 240_000_000L,
        dailyBytes = listOf(100L, 200L, 300L, 400L, 500L, 600L, 700L),
        permissionGranted = true,
        estimated = false,
    )

    @Test
    fun each_widget_at_its_largest_size_stays_under_1_5_MiB_of_bitmaps() {
        val data = fullData()
        val maxBudget = 1_572_864 // 1.5 MiB

        // 1. TodayWidget at 4x2
        val todayBudget = ImageBudget(maxBytes = maxBudget)
        renderGlanceTree(context, DpSize(280.dp, 150.dp)) {
            TodayWidget().TodayContent(data, palette, todayBudget, DpSize(280.dp, 150.dp))
        }
        assertTrue("TodayWidget must stay <= 1.5 MiB (was ${todayBudget.used})", todayBudget.used <= maxBudget)

        // 2. HeroWidget at 4x2
        val heroBudget = ImageBudget(maxBytes = maxBudget)
        renderGlanceTree(context, DpSize(280.dp, 150.dp)) {
            HeroWidget().HeroContent(data, palette, heroBudget, DpSize(280.dp, 150.dp))
        }
        assertTrue("HeroWidget must stay <= 1.5 MiB (was ${heroBudget.used})", heroBudget.used <= maxBudget)

        // 3. PlanWidget at 4x2
        val planBudget = ImageBudget(maxBytes = maxBudget)
        renderGlanceTree(context, DpSize(280.dp, 150.dp)) {
            PlanWidget().PlanContent(data, palette, planBudget, DpSize(280.dp, 150.dp))
        }
        assertTrue("PlanWidget must stay <= 1.5 MiB (was ${planBudget.used})", planBudget.used <= maxBudget)

        // 4. BentoWidget at 4x2
        val bentoBudget = ImageBudget(maxBytes = maxBudget)
        renderGlanceTree(context, DpSize(300.dp, 150.dp)) {
            BentoWidget().BentoContent(data, palette, bentoBudget, DpSize(300.dp, 150.dp))
        }
        assertTrue("BentoWidget must stay <= 1.5 MiB (was ${bentoBudget.used})", bentoBudget.used <= maxBudget)

        // 5. DashboardWidget at 4x4
        val dashBudget = ImageBudget(maxBytes = maxBudget)
        renderGlanceTree(context, DpSize(300.dp, 300.dp)) {
            DashboardWidget().DashboardContent(data, palette, dashBudget, DpSize(300.dp, 300.dp))
        }
        assertTrue("DashboardWidget must stay <= 1.5 MiB (was ${dashBudget.used})", dashBudget.used <= maxBudget)
    }

    /**
     * Shape layer budget (spec 8.3): for every widget and every shape it may offer, all of the widget's
     * responsive sizes together, at 3x density (the worst case), stay under 1.5 MiB. Widgets whose
     * shape is not allowed at a size draw the fallback there, exactly as the widget does.
     */
    @Test
    fun every_allowed_widget_and_shape_pair_stays_under_1_5_MiB_across_all_responsive_sizes() {
        val maxBudget = 1_572_864
        val fill = androidx.glance.unit.ColorProvider(palette.surface)
        var pairs = 0
        for (kind in WidgetKind.values()) {
            val offered = kind.sizes.flatMap { allowedShapes(kind, it) }.toSet()
            for (shape in offered) {
                pairs++
                val budget = ImageBudget(maxBytes = maxBudget)
                for (size in kind.sizes) {
                    val before = budget.used
                    renderGlanceTree(context, size) {
                        ShapedBackground(kind, shape, size, fill, budget)
                    }
                    // ImageBudget refuses what does not fit, so prove the scalloped bitmap was really accepted.
                    if (effectiveShape(kind, size, shape) == WidgetShape.SCALLOPED) {
                        assertTrue("$kind/$shape scalloped bitmap was rejected at $size", budget.used > before)
                    }
                    if (kind == WidgetKind.PLAN || kind == WidgetKind.ALLOWANCE) {
                        val outline = WidgetShapes.outlineProgress(context, effectiveShape(kind, size, shape), size, 0.62f, 0xFF333333.toInt(), 0xFFFF8800.toInt())
                        assertTrue("$kind/$shape outline over budget", budget.add(outline))
                    }
                }
                assertTrue("$kind with $shape used ${budget.used} bytes", budget.used <= maxBudget)
            }
        }
        assertTrue("expected every widget/shape pair to be covered, got $pairs", pairs >= 30)
    }

    /**
     * The real thing: every widget's full content, for every shape it offers, over all of its responsive
     * sizes with ONE shared budget that never refuses, so the sum is honest. Bitmaps of the
     * icons, plan outline and chart are included.
     */
    @Test
    fun every_widget_in_every_shape_over_all_sizes_allocates_under_1_5_MiB_in_total() {
        val max = 1_572_864
        val apps = (1..4).map { AppUsage("com.example.app$it", "App $it", 10000 + it, (5 - it) * 100_000_000L, 0, null) }
        val plan = samplePlanState()
        val data = W.data(plan = plan, allPlans = listOf(plan, W.planState(id = 2L, name = "Second", used = 9_000_000_000L)), apps = apps, allowance = 200_000_000L)
        var combos = 0
        for (kind in WidgetKind.values()) {
            val shapes = kind.sizes.flatMap { allowedShapes(kind, it) }.toSet()
            for (shape in shapes) {
                combos++
                val budget = ImageBudget(maxBytes = Int.MAX_VALUE)
                val config = WidgetConfig(shape = shape)
                for (size in kind.sizes) {
                    renderGlanceTree(context, size) {
                        when (kind) {
                            WidgetKind.TODAY -> TodayWidget().TodayContent(data, palette, budget, size, config = config)
                            WidgetKind.PLAN -> PlanWidget().PlanContent(data, palette, budget, size, config = config)
                            WidgetKind.OVERVIEW -> BentoWidget().BentoContent(data, palette, budget, size, config = config)
                            WidgetKind.DASHBOARD -> DashboardWidget().DashboardContent(data, palette, budget, size, config = config)
                            WidgetKind.ALLOWANCE -> AllowanceWidget().AllowanceContent(data, palette, budget, size, config = config)
                            WidgetKind.DATA_BAR -> DataBarWidget().DataBarContent(data, palette, budget, size, config = config)
                            WidgetKind.WEEK -> WeekWidget().WeekContent(data, palette, budget, size, config = config)
                            WidgetKind.TOP_APPS -> TopAppsWidget().TopAppsContent(data, palette, budget, size, config = config)
                            WidgetKind.ALL_PLANS -> PlansWidget().PlansContent(data, palette, budget, size, config = config)
                        }
                    }
                }
                assertTrue("$kind with $shape allocated ${budget.used} bytes over ${kind.sizes.size} sizes", budget.used <= max)
            }
        }
        assertTrue("covered $combos widget/shape pairs", combos >= 40)
    }
}
