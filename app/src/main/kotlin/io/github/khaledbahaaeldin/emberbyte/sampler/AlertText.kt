package io.github.khaledbahaaeldin.emberbyte.sampler

import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.common.plainBytes
import io.github.khaledbahaaeldin.emberbyte.common.spokenBytes
import io.github.khaledbahaaeldin.emberbyte.data.alert.AlertNotice
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

data class AlertText(val title: UiText, val text: UiText, val contentDescription: UiText = UiText.raw(""))

/** An alert whose words are already final text (tests and previews). */
fun AlertText(title: String, text: String, contentDescription: String = ""): AlertText =
    AlertText(UiText.raw(title), UiText.raw(text), UiText.raw(contentDescription))

fun alertText(notice: AlertNotice, units: ByteUnits, zone: ZoneId, locale: Locale): AlertText {
    val used = plainBytes(notice.usedBytes, units)
    val cap = plainBytes(notice.effectiveCapBytes, units)
    val spokenUsed = spokenBytes(notice.usedBytes, units)
    val spokenCap = spokenBytes(notice.effectiveCapBytes, units)
    if (notice.thresholdPercent >= 100) {
        val title = UiText.res(R.string.alert_title_exhausted, notice.planName)
        val text = UiText.res(R.string.alert_used_of, used, cap)
        val spoken = UiText.res(R.string.sampler_title_then_details, title, UiText.res(R.string.alert_used_of, spokenUsed, spokenCap))
        return AlertText(title, text, spoken)
    }
    val parts = mutableListOf(UiText.res(R.string.alert_used_of, used, cap), UiText.res(R.string.alert_left, plainBytes(notice.remainingBytes, units)))
    val spokenParts = mutableListOf(
        UiText.res(R.string.alert_used_of, spokenUsed, spokenCap),
        UiText.res(R.string.alert_left, spokenBytes(notice.remainingBytes, units)),
    )
    notice.runOutExpected?.let {
        val shortDay = it.atZone(zone).dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
        val fullDay = it.atZone(zone).dayOfWeek.getDisplayName(TextStyle.FULL, locale)
        parts += UiText.res(R.string.home_forecast_sentence_runs_out, shortDay)
        spokenParts += UiText.res(R.string.home_forecast_sentence_runs_out, fullDay)
    }
    val title = UiText.res(R.string.alert_title_threshold, notice.planName, notice.thresholdPercent)
    val text = joinDot(parts)
    val spoken = UiText.res(R.string.sampler_title_then_details, title, joinComma(spokenParts))
    return AlertText(title, text, spoken)
}

/** Two or three short facts separated by a middle dot. */
internal fun joinDot(parts: List<UiText>): UiText = when (parts.size) {
    1 -> parts[0]
    2 -> UiText.res(R.string.sampler_dot_2, parts[0], parts[1])
    else -> UiText.res(R.string.sampler_dot_3, parts[0], parts[1], parts[2])
}

/** Two or three short facts separated by commas. */
internal fun joinComma(parts: List<UiText>): UiText = when (parts.size) {
    1 -> parts[0]
    2 -> UiText.res(R.string.sampler_comma_2, parts[0], parts[1])
    else -> UiText.res(R.string.sampler_comma_3, parts[0], parts[1], parts[2])
}

/** One to three sentences, each ending with a full stop. */
internal fun joinSentences(parts: List<UiText>): UiText = when (parts.size) {
    1 -> UiText.res(R.string.sampler_sentences_1, parts[0])
    2 -> UiText.res(R.string.sampler_sentences_2, parts[0], parts[1])
    else -> UiText.res(R.string.sampler_sentences_3, parts[0], parts[1], parts[2])
}
