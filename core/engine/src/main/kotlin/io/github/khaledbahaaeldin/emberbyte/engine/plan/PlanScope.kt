package io.github.khaledbahaaeldin.emberbyte.engine.plan

import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScopeMode
import io.github.khaledbahaaeldin.emberbyte.engine.model.CycleWindow
import io.github.khaledbahaaeldin.emberbyte.engine.model.FreeRule
import io.github.khaledbahaaeldin.emberbyte.engine.model.Plan

/** What a plan counts inside one window: [counted] bytes after scope and hours, of which [free] are excluded by free rules. */
internal data class ScopedMeasure(val counted: Long, val free: Long) {
    val used: Long get() = maxOf(0L, counted - free)
}

internal object PlanScope {
    /** True when the plan counts something other than all mobile traffic in every hour. */
    fun isScoped(plan: Plan): Boolean = plan.scope.mode != AppScopeMode.ALL || plan.countedHours != null

    /**
     * Order: mobile traffic (already filtered to the plan's SIM by the caller), app scope, counted hours, free windows.
     * ALL uses the totals, ONLY sums the chosen apps, EXCEPT is the totals minus the excluded apps (floored at 0),
     * so system traffic that no app owns still counts.
     */
    fun measure(plan: Plan, usage: List<UsageSlice>, rules: List<FreeRule>, window: CycleWindow): ScopedMeasure {
        val zone = PlanCalculator.zoneOf(plan.cycle)
        val totals = usage.filter { it.packageName == null }
        val perApp = usage.filter { it.packageName != null }
        val scopePackages = plan.scope.packages
        val chosen = perApp.filter { it.packageName in scopePackages }

        // null means "every moment of the window".
        val counted: List<Interval>? = plan.countedHours?.let {
            FreeWindows.merge(FreeWindows.weekdayIntervals(it.days, it.start, it.end, window, zone))
        }

        fun sum(slices: List<UsageSlice>, over: List<Interval>?): Long = slices.sumOf { slice ->
            if (over == null) Slices.clippedBytes(slice, window.start, window.end) else FreeWindows.share(slice, window, over)
        }

        fun scoped(over: List<Interval>?): Long = when (plan.scope.mode) {
            AppScopeMode.ALL -> sum(totals, over)
            AppScopeMode.ONLY -> sum(chosen, over)
            AppScopeMode.EXCEPT -> maxOf(0L, sum(totals, over) - sum(chosen, over))
        }

        fun withinCountedHours(intervals: List<Interval>): List<Interval> =
            if (counted == null) intervals else FreeWindows.intersect(intervals, counted)

        fun inScope(pkg: String): Boolean = when (plan.scope.mode) {
            AppScopeMode.ALL -> true
            AppScopeMode.ONLY -> pkg in scopePackages
            AppScopeMode.EXCEPT -> pkg !in scopePackages
        }

        // Free windows only remove what the plan actually counted: the part inside the scope and the counted hours.
        val everyone = FreeWindows.merge(FreeWindows.intervals(rules.filter { it.packageName == null }, window, zone))
        var free = if (everyone.isEmpty()) 0L else scoped(withinCountedHours(everyone))
        for ((pkg, pkgRules) in rules.filter { it.packageName != null }.groupBy { it.packageName!! }) {
            if (!inScope(pkg)) continue
            val own = FreeWindows.subtract(FreeWindows.merge(FreeWindows.intervals(pkgRules, window, zone)), everyone)
            free += sum(perApp.filter { it.packageName == pkg }, withinCountedHours(own))
        }
        return ScopedMeasure(counted = scoped(counted), free = free)
    }
}
