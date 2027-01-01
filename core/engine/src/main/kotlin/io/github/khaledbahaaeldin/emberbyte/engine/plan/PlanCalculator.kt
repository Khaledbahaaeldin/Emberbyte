package io.github.khaledbahaaeldin.emberbyte.engine.plan

import io.github.khaledbahaaeldin.emberbyte.engine.model.AddOn
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScopeMode
import io.github.khaledbahaaeldin.emberbyte.engine.model.Cycle
import io.github.khaledbahaaeldin.emberbyte.engine.model.CycleWindow
import io.github.khaledbahaaeldin.emberbyte.engine.model.FirstCycle
import io.github.khaledbahaaeldin.emberbyte.engine.model.FreeRule
import io.github.khaledbahaaeldin.emberbyte.engine.model.Plan
import io.github.khaledbahaaeldin.emberbyte.engine.model.PlanState
import io.github.khaledbahaaeldin.emberbyte.engine.model.Rollover
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

object PlanCalculator {
    fun state(
        plan: Plan,
        at: Instant,
        usage: List<UsageSlice>,
        addOns: List<AddOn>,
        freeRules: List<FreeRule>,
        previousCycleUnusedBytes: Long,
        isApproximate: Boolean,
    ): PlanState {
        val window = CycleCalculator.windowAt(plan.cycle, at)
        val rolledOver = when (val rollover = plan.rollover) {
            Rollover.None -> 0L
            Rollover.Full -> previousCycleUnusedBytes
            is Rollover.Capped -> minOf(previousCycleUnusedBytes, rollover.maxBytes)
        }.coerceAtLeast(0L)
        val addOnBytes = addOns.filter { it.validFrom < window.end && it.validUntil > window.start }.sumOf { it.bytes }
        val effective = plan.capBytes + rolledOver + addOnBytes
        val secondsLeft = Duration.between(at, window.end).seconds
        val daysLeft = if (secondsLeft <= 0L) 0 else ((secondsLeft + 86_399L) / 86_400L).toInt()

        // Per-app slices are hourly, so a scoped plan with counted hours is an estimate however exact the SIM data is.
        val approximate = isApproximate || (plan.scope.mode != AppScopeMode.ALL && plan.countedHours != null)
        val firstCycle = plan.firstCycle
        if (firstCycle is FirstCycle.StartsNextCycle && at < firstCycle.startsAt) {
            return PlanState(
                plan = plan,
                window = window,
                effectiveCapBytes = effective,
                usedBytes = 0L,
                remainingBytes = effective,
                rolledOverBytes = rolledOver,
                addOnBytes = addOnBytes,
                freeBytes = 0L,
                daysLeft = daysLeft,
                fractionUsed = 0f,
                isApproximate = approximate,
                isDormant = true,
                startsAt = firstCycle.startsAt,
                enteredBytes = null,
            )
        }

        if (firstCycle is FirstCycle.Entered && firstCycle.cycleStart == window.start) {
            val measureStart = if (firstCycle.enteredAt > window.start) firstCycle.enteredAt else window.start
            val measure = measure(plan, usage, freeRules, CycleWindow(measureStart, window.end))
            val freeBytes = measure.free
            val netMeasured = measure.used
            val used = firstCycle.usedBytes + netMeasured
            return PlanState(
                plan = plan,
                window = window,
                effectiveCapBytes = effective,
                usedBytes = used,
                remainingBytes = maxOf(0L, effective - used),
                rolledOverBytes = rolledOver,
                addOnBytes = addOnBytes,
                freeBytes = freeBytes,
                daysLeft = daysLeft,
                fractionUsed = if (effective > 0L) used.toFloat() / effective else 0f,
                isApproximate = approximate,
                isDormant = false,
                startsAt = null,
                enteredBytes = firstCycle.usedBytes,
            )
        }

        val measure = measure(plan, usage, freeRules, window)
        val freeBytes = measure.free
        val used = measure.used
        val startsAt = if (firstCycle is FirstCycle.StartsNextCycle) firstCycle.startsAt else null

        return PlanState(
            plan = plan,
            window = window,
            effectiveCapBytes = effective,
            usedBytes = used,
            remainingBytes = maxOf(0L, effective - used),
            rolledOverBytes = rolledOver,
            addOnBytes = addOnBytes,
            freeBytes = freeBytes,
            daysLeft = daysLeft,
            fractionUsed = if (effective > 0L) used.toFloat() / effective else 0f,
            isApproximate = approximate,
            isDormant = false,
            startsAt = startsAt,
            enteredBytes = null,
        )
    }

    fun freeBytes(plan: Plan, usage: List<UsageSlice>, freeRules: List<FreeRule>, window: CycleWindow): Long =
        measure(plan, usage, freeRules, window).free

    /** What the plan counts inside [window] after its app scope, counted hours and free windows (never negative). */
    fun usedBytes(plan: Plan, usage: List<UsageSlice>, freeRules: List<FreeRule>, window: CycleWindow): Long =
        measure(plan, usage, freeRules, window).used

    /** True when the plan counts something other than all mobile traffic in every hour. */
    fun isScoped(plan: Plan): Boolean = PlanScope.isScoped(plan)

    /** A plan that counts everything in every hour keeps the original arithmetic; anything else goes through [PlanScope]. */
    private fun measure(plan: Plan, usage: List<UsageSlice>, freeRules: List<FreeRule>, window: CycleWindow): ScopedMeasure {
        if (PlanScope.isScoped(plan)) return PlanScope.measure(plan, usage, freeRules, window)
        val totals = usage.filter { it.packageName == null }
        val perApp = usage.filter { it.packageName != null }
        return ScopedMeasure(
            counted = totals.sumOf { Slices.clippedBytes(it, window.start, window.end) },
            free = FreeWindows.freeBytes(totals, perApp, freeRules, window, zoneOf(plan.cycle)),
        )
    }

    fun zoneOf(cycle: Cycle): ZoneId = when (cycle) {
        is Cycle.MonthlyOnDay -> cycle.zone
        is Cycle.EveryNDays -> cycle.zone
    }
}

fun PlanState.percentUsed(): Int =
    if (effectiveCapBytes <= 0L) 0 else (usedBytes * 100 / effectiveCapBytes).coerceAtMost(9_999L).toInt()

