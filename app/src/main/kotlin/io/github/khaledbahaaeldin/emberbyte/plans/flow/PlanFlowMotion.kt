package io.github.khaledbahaaeldin.emberbyte.plans.flow

import io.github.khaledbahaaeldin.emberbyte.engine.model.Cycle
import io.github.khaledbahaaeldin.emberbyte.engine.plan.CycleCalculator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** How far a step slides, as a fraction of the content width. */
internal const val STEP_SLIDE_FRACTION = 0.33f

/**
 * +1 when moving forward through the steps, -1 when moving back, 0 when the step does not change.
 * Mirrored in right-to-left layouts, where "forward" is toward the left.
 */
internal fun stepDirection(from: Int, to: Int, rtl: Boolean): Int {
    val direction = when {
        to > from -> 1
        to < from -> -1
        else -> 0
    }
    return if (rtl) -direction else direction
}

internal fun flowPillWidthDp(index: Int, position: Float): Float {
    val dist = abs(position - index).coerceIn(0f, 1f)
    return 8f + (28f - 8f) * (1f - dist)
}

internal fun flowParallaxOffset(d: Float, widthPx: Float, isOutgoing: Boolean): Float =
    if (isOutgoing) d * widthPx * 0.3f else d * widthPx

internal fun flowPageAlpha(d: Float): Float =
    (1f - 1.15f * abs(d)).coerceIn(0f, 1f)

internal fun flowRevealFraction(q: Float, index: Int): Float =
    ((q - 0.22f - 0.07f * index) / 0.45f).coerceIn(0f, 1f)

@androidx.compose.runtime.Composable
internal fun ordinalDay(day: Int): String {
    val mod100 = day % 100
    val id = if (mod100 in 11..13) {
        io.github.khaledbahaaeldin.emberbyte.R.string.ordinal_th
    } else {
        when (day % 10) {
            1 -> io.github.khaledbahaaeldin.emberbyte.R.string.ordinal_st
            2 -> io.github.khaledbahaaeldin.emberbyte.R.string.ordinal_nd
            3 -> io.github.khaledbahaaeldin.emberbyte.R.string.ordinal_rd
            else -> io.github.khaledbahaaeldin.emberbyte.R.string.ordinal_th
        }
    }
    return androidx.compose.ui.res.stringResource(id, day)
}
