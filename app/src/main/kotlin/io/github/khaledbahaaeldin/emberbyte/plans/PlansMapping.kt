package io.github.khaledbahaaeldin.emberbyte.plans

import io.github.khaledbahaaeldin.emberbyte.ui.design.format.localDigits
import io.github.khaledbahaaeldin.emberbyte.home.forecastToText
import io.github.khaledbahaaeldin.emberbyte.common.remainingLabel
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.common.plainBytes
import io.github.khaledbahaaeldin.emberbyte.engine.model.AddOn
import io.github.khaledbahaaeldin.emberbyte.engine.model.Forecast
import io.github.khaledbahaaeldin.emberbyte.engine.model.PlanState
import io.github.khaledbahaaeldin.emberbyte.engine.model.Rollover
import io.github.khaledbahaaeldin.emberbyte.engine.plan.percentUsed
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.BudgetStateUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanCardUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanStatusKind
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

internal fun planCardUi(
    state: PlanState,
    forecast: Forecast?,
    addOns: List<AddOn>,
    simLabel: UiText?,
    units: ByteUnits,
    now: Instant,
    zone: ZoneId,
    locale: Locale,
    weekBars: List<Float> = emptyList(),
    labelOf: (String) -> String = { it },
): PlanCardUi {
    val scoped = state.plan.isScoped()
    val percent = state.percentUsed()
    // Calendar days: a cycle that spans a clock change is 29 days 23 hours long but still 30 days.
    val cycleLength = ChronoUnit.DAYS.between(state.window.start.atZone(zone).toLocalDate(), state.window.end.atZone(zone).toLocalDate())
        .toInt().coerceAtLeast(1)
    val dayOfCycle = dayOfCycle(cycleLength, state.daysLeft)
    val timeFraction = (dayOfCycle.toFloat() / cycleLength.toFloat()).coerceIn(0f, 1f)
    val dateFormatter = DateTimeFormatter.ofPattern("d MMM", locale)
    val renewsDateText = localDigits(dateFormatter.format(state.window.end.atZone(zone)))

    val statusKind = when {
        state.isDormant -> PlanStatusKind.Upcoming
        percent >= 100 || state.remainingBytes <= 0L -> PlanStatusKind.OverCap
        forecast?.runOutExpected != null && forecast.runOutExpected!!.isBefore(state.window.end) -> PlanStatusKind.RunsOutEarly
        else -> PlanStatusKind.OnTrack
    }

    val runOutDateText = forecast?.runOutExpected?.let { localDigits(dateFormatter.format(it.atZone(zone))) }
    val earlyDays = forecast?.runOutExpected?.let {
        ChronoUnit.DAYS.between(it.atZone(zone).toLocalDate(), state.window.end.atZone(zone).toLocalDate()).toInt().coerceAtLeast(0)
    } ?: 0
    val earlyDaysText = if (earlyDays >= 1) UiText.plural(R.plurals.plans_days_early, earlyDays, earlyDays) else null
    val allowancePerDay = dailyAllowance(state.remainingBytes, state.daysLeft)?.let {
        UiText.res(R.string.plans_allowance_per_day, plainBytes(it, units))
    }
    val rolloverText = when (val r = state.plan.rollover) {
        Rollover.None -> null
        Rollover.Full -> UiText.res(R.string.plans_rollover_full)
        is Rollover.Capped -> UiText.res(R.string.plans_rollover_capped, plainBytes(r.maxBytes, units))
    }

    return PlanCardUi(
        id = state.plan.id,
        name = state.plan.name,
        simLabel = simLabel,
        fraction = state.fractionUsed,
        ringState = when {
            percent >= 100 -> BudgetStateUi.Exceeded
            percent >= 80 -> BudgetStateUi.Warning
            else -> BudgetStateUi.Ok
        },
        percentText = localDigits("$percent%"),
        usedText = UiText.res(R.string.plans_used_of, plainBytes(state.usedBytes, units), plainBytes(state.effectiveCapBytes, units)),
        remainingText = remainingLabel(state.remainingBytes, units),
        daysLeftText = if (state.daysLeft == 0) {
            UiText.res(R.string.plans_renews_today)
        } else {
            UiText.plural(R.plurals.plans_days_left, state.daysLeft, state.daysLeft)
        },
        forecastText = forecast?.let { forecastToText(it, now, zone, locale, state.remainingBytes).sentence },
        isEstimated = state.isApproximate,
        chips = addOns.filter { it.validFrom < state.window.end && it.validUntil > state.window.start }
            .map { "${it.label} +${plainBytes(it.bytes, units)}" },
        isDormant = state.isDormant,
        startsAtText = state.startsAt?.let {
            UiText.res(R.string.plans_starts_on, localDigits(dateFormatter.format(it.atZone(zone))))
        },
        startsAtDateText = state.startsAt?.let { localDigits(dateFormatter.format(it.atZone(zone))) },
        enteredNote = state.enteredBytes?.let {
            UiText.res(R.string.plans_entered_note, plainBytes(it, units))
        },
        pinned = state.plan.pinned,
        allowancePerDayText = allowancePerDay,
        timeFraction = timeFraction,
        dayOfCycle = dayOfCycle,
        cycleLength = cycleLength,
        weekBars = weekBars,
        statusKind = statusKind,
        runOutDateText = runOutDateText,
        earlyDaysText = earlyDaysText,
        renewsText = UiText.res(R.string.plans_renews_on, renewsDateText),
        capText = plainBytes(state.effectiveCapBytes, units),
        usedAmountText = plainBytes(state.usedBytes, units),
        rolloverText = rolloverText,
        scopeChips = if (scoped) scopeChips(state.plan, labelOf, locale) else emptyList(),
        scopeApproximate = scoped && state.isApproximate,
        // Nothing has been measured per app yet: say so instead of a confident zero.
        scopeNoData = scoped && state.isApproximate && state.usedBytes == 0L,
    )
}
