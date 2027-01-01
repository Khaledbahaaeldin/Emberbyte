package io.github.khaledbahaaeldin.emberbyte.plans

import io.github.khaledbahaaeldin.emberbyte.ui.design.format.localDigits
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.engine.model.Forecast
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

data class WhatIfUi(
    val amountText: String,
    val unit: CapUnit,
    val currentText: UiText,
    val whatIfText: UiText?,
    val error: UiText?,
)

private fun daysBetween(a: Instant, b: Instant): Long = abs(a.epochSecond - b.epochSecond) / 86_400

/**
 * Formats a forecast sentence for What-if, always using a full date ("EEE d MMM", e.g. "Sat 22 Nov")
 * rather than a bare weekday so near-term dates are never ambiguous (D11).
 */
fun whatIfSentence(
    forecast: Forecast,
    remainingBytes: Long,
    now: Instant,
    zone: ZoneId,
    locale: Locale,
): UiText {
    if (forecast.runOutEarliest == null && forecast.runOutExpected == null && forecast.runOutLatest == null) {
        return UiText.res(R.string.home_forecast_safe_detail)
    }
    val expected = forecast.runOutExpected
    if (expected != null && expected <= now) {
        return if (remainingBytes <= 0L) {
            UiText.res(R.string.home_forecast_out_detail)
        } else {
            UiText.res(R.string.home_forecast_sentence_runs_out, UiText.res(R.string.home_forecast_today))
        }
    }
    val formatter = DateTimeFormatter.ofPattern("EEE d MMM", locale)
    if (expected == null && forecast.runOutEarliest != null) {
        val day = localDigits(formatter.format(forecast.runOutEarliest!!.atZone(zone)))
        return UiText.res(R.string.home_forecast_early, day)
    }
    val at = expected ?: forecast.runOutEarliest ?: forecast.runOutLatest!!
    val fullDate = localDigits(formatter.format(at.atZone(zone)))
    val spread = max(
        forecast.runOutEarliest?.let { daysBetween(at, it) } ?: 0L,
        forecast.runOutLatest?.let { daysBetween(at, it) } ?: 0L,
    )
    return when {
        forecast.runOutLatest == null && forecast.runOutEarliest != null -> UiText.res(R.string.home_forecast_sentence_runs_out_later, fullDate)
        spread == 0L -> UiText.res(R.string.home_forecast_sentence_runs_out, fullDate)
        spread == 1L -> UiText.res(R.string.home_forecast_sentence_runs_out_one_day, fullDate)
        else -> UiText.plural(R.plurals.home_forecast_sentence_runs_out_days, spread.toInt(), fullDate, spread.toInt())
    }
}
