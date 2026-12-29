package io.github.khaledbahaaeldin.emberbyte.plans

import io.github.khaledbahaaeldin.emberbyte.ui.design.format.localDigits
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScopeMode
import io.github.khaledbahaaeldin.emberbyte.engine.model.CountedHours
import io.github.khaledbahaaeldin.emberbyte.engine.model.Plan
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import java.time.format.DateTimeFormatter
import java.util.Locale

/** How many app names a chip spells out before it says "and N others". */
private const val NAMES_SHOWN = 2

/**
 * The chips a scoped plan shows: which apps it counts, then which hours. A saved app that is no longer installed
 * is shown by [labelOf], which falls back to its package name.
 */
internal fun scopeChips(plan: Plan, labelOf: (String) -> String, locale: Locale): List<UiText> = buildList {
    val scope = plan.scope
    if (scope.mode != AppScopeMode.ALL && scope.packages.isNotEmpty()) {
        val names = scope.packages.map { labelOf(it).ifBlank { it } }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it })
        val shown = names.take(NAMES_SHOWN).joinToString(listSeparator(locale))
        val list: UiText = if (names.size > NAMES_SHOWN) {
            UiText.plural(R.plurals.plan_scope_and_others, names.size - NAMES_SHOWN, shown, names.size - NAMES_SHOWN)
        } else {
            UiText.raw(shown)
        }
        add(UiText.res(if (scope.mode == AppScopeMode.ONLY) R.string.plan_scope_only else R.string.plan_scope_except, list))
    }
    plan.countedHours?.let { hours ->
        val format = DateTimeFormatter.ofPattern("HH:mm", locale)
        add(UiText.res(R.string.plan_scope_hours, localDigits(format.format(hours.start)), localDigits(format.format(hours.end))))
    }
}

private fun listSeparator(locale: Locale): String = if (locale.language == "ar") "\u060C " else ", "

/** True when both plans can count some of the same data: shared apps and shared hours. */
internal fun scopesOverlap(a: Plan, b: Plan): Boolean = appsOverlap(a, b) && hoursOverlap(a.countedHours, b.countedHours)

private fun appsOverlap(a: Plan, b: Plan): Boolean {
    val x = a.scope
    val y = b.scope
    return when {
        x.mode == AppScopeMode.ALL || y.mode == AppScopeMode.ALL -> true
        x.mode == AppScopeMode.ONLY && y.mode == AppScopeMode.ONLY -> x.packages.any { it in y.packages }
        x.mode == AppScopeMode.ONLY -> x.packages.any { it !in y.packages }
        y.mode == AppScopeMode.ONLY -> y.packages.any { it !in x.packages }
        else -> true // two "all except" lists both count every app outside both lists
    }
}

private const val MINUTES_PER_DAY = 1440
private const val MINUTES_PER_WEEK = 7 * MINUTES_PER_DAY

private fun hoursOverlap(a: CountedHours?, b: CountedHours?): Boolean {
    if (a == null || b == null) return true
    val mine = weekMinutes(a)
    val theirs = weekMinutes(b)
    return mine.indices.any { mine[it] && theirs[it] }
}

/** The minutes of the week a window counts; a window that ends before it starts runs on into the next day. */
private fun weekMinutes(hours: CountedHours): BooleanArray {
    val minutes = BooleanArray(MINUTES_PER_WEEK)
    val start = hours.start.hour * 60 + hours.start.minute
    val end = hours.end.hour * 60 + hours.end.minute
    for (day in hours.days) {
        val base = (day.value - 1) * MINUTES_PER_DAY
        if (start < end) {
            for (m in start until end) minutes[base + m] = true
        } else if (end < start) {
            for (m in start until MINUTES_PER_DAY) minutes[base + m] = true
            for (m in 0 until end) minutes[(base + MINUTES_PER_DAY + m) % MINUTES_PER_WEEK] = true
        }
    }
    return minutes
}

internal fun Plan.isScoped(): Boolean = scope.mode != AppScopeMode.ALL || countedHours != null
