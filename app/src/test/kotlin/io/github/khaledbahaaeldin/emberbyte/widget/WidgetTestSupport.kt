package io.github.khaledbahaaeldin.emberbyte.widget

import androidx.glance.Emittable
import androidx.glance.EmittableImage
import androidx.glance.EmittableWithChildren
import androidx.glance.action.ActionModifier
import androidx.glance.appwidget.action.StartActivityIntentAction
import androidx.glance.semantics.SemanticsModifier
import androidx.glance.semantics.SemanticsProperties
import androidx.glance.text.EmittableText
import io.github.khaledbahaaeldin.emberbyte.data.UnitSystem
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppUsage
import io.github.khaledbahaaeldin.emberbyte.engine.model.Confidence
import io.github.khaledbahaaeldin.emberbyte.engine.model.Cycle
import io.github.khaledbahaaeldin.emberbyte.engine.model.CycleWindow
import io.github.khaledbahaaeldin.emberbyte.engine.model.Forecast
import io.github.khaledbahaaeldin.emberbyte.engine.model.Plan
import io.github.khaledbahaaeldin.emberbyte.engine.model.PlanState
import io.github.khaledbahaaeldin.emberbyte.engine.model.Rollover
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/** Shared fixtures and tree walkers for the widget tests. */
internal object W {
    val NOW: Instant = Instant.parse("2026-10-10T12:00:00Z")

    fun planState(
        id: Long = 1L,
        name: String = "Primary SIM",
        cap: Long = 10_000_000_000L,
        used: Long = 6_200_000_000L,
        dormant: Boolean = false,
        startsAt: Instant? = null,
        daysLeft: Int = 18,
    ): PlanState {
        val cycle = Cycle.MonthlyOnDay(1, LocalTime.MIDNIGHT, ZoneOffset.UTC)
        return PlanState(
            plan = Plan(id = id, name = name, subscriptionId = null, capBytes = cap, cycle = cycle, rollover = Rollover.None),
            window = CycleWindow(NOW.minusSeconds(86400), NOW.plusSeconds(86400L * daysLeft)),
            effectiveCapBytes = cap, usedBytes = used, remainingBytes = (cap - used).coerceAtLeast(0L),
            rolledOverBytes = 0L, addOnBytes = 0L, freeBytes = 0L, daysLeft = daysLeft,
            fractionUsed = used.toFloat() / cap, isApproximate = false, isDormant = dormant, startsAt = startsAt,
        )
    }

    fun data(
        plan: PlanState? = planState(),
        permission: Boolean = true,
        today: Long = 1_240_000_000L,
        units: UnitSystem = UnitSystem.DECIMAL,
        lastSampleAt: Instant? = null,
        forecast: Forecast? = null,
        dormantText: String? = null,
        allPlans: List<PlanState> = listOfNotNull(plan),
        apps: List<AppUsage> = emptyList(),
        allowance: Long? = null,
    ) = WidgetData(
        todayBytes = today, plan = plan, topApps = apps, mobileBytes = 1_000_000_000L, wifiBytes = 240_000_000L,
        dailyBytes = emptyList(), permissionGranted = permission, estimated = false, units = units,
        now = NOW, zone = ZoneOffset.UTC, dormantText = dormantText, allPlans = allPlans,
        dailyAllowanceBytes = allowance, forecast = forecast, lastSampleAt = lastSampleAt,
        week = (6 downTo 0).map { WeekDay(LocalDate.of(2026, 10, 10).minusDays(it.toLong()), (7 - it) * 100_000_000L) },
    )

    fun forecast(runOut: Instant?) = Forecast(
        planId = 1L, runOutEarliest = runOut, runOutExpected = runOut, runOutLatest = runOut,
        projectedCycleEndBytes = 11_000_000_000L, confidence = Confidence.MEDIUM, historyDays = 14,
    )

    private fun walk(root: Emittable, visit: (Emittable) -> Unit) {
        visit(root)
        if (root is EmittableWithChildren) root.children.forEach { walk(it, visit) }
    }

    fun texts(root: Emittable): List<String> = buildList { walk(root) { if (it is EmittableText) add(it.text) } }
    fun images(root: Emittable): List<EmittableImage> = buildList { walk(root) { if (it is EmittableImage) add(it) } }

    fun descriptions(root: Emittable): List<String> = buildList {
        walk(root) { node ->
            node.modifier.foldIn(Unit) { _, e ->
                if (e is SemanticsModifier) e.configuration.getOrNull(SemanticsProperties.ContentDescription)?.let { addAll(it) }
            }
        }
    }

    fun intents(root: Emittable): List<String> = buildList {
        walk(root) { node ->
            node.modifier.foldIn(Unit) { _, e ->
                if (e is ActionModifier && e.action is StartActivityIntentAction) {
                    (e.action as StartActivityIntentAction).intent.dataString?.let { add(it) }
                }
            }
        }
    }
}

/** Intent actions (not data) fired by the click targets of a tree. */
internal fun W.intentActions(root: Emittable): List<String> = buildList {
    fun walk(n: Emittable) {
        n.modifier.foldIn(Unit) { _, e ->
            if (e is ActionModifier && e.action is StartActivityIntentAction) {
                (e.action as StartActivityIntentAction).intent.action?.let { add(it) }
            }
        }
        if (n is EmittableWithChildren) n.children.forEach { walk(it) }
    }
    walk(root)
}
