package io.github.khaledbahaaeldin.emberbyte.common

import io.github.khaledbahaaeldin.emberbyte.engine.model.Confidence
import io.github.khaledbahaaeldin.emberbyte.home.ForecastWords
import io.github.khaledbahaaeldin.emberbyte.home.RunsOutVariant
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.ForecastKind
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.ForecastUi

/**
 * The English wording as plain Strings, for code that cannot resolve resources yet: the widget package calls
 * [remainingText] and [forecastSentence] and builds a [ForecastUi] this way. The app screens use the UiText
 * versions ([remainingLabel], the home ForecastText) and a parity test keeps both in step, so this file is the
 * only place a sentence is written twice. It is listed in the hard-coded text guard on purpose and goes away
 * when the widgets move to UiText.
 */
internal fun remainingText(bytes: Long, units: ByteUnits): String =
    if (bytes <= 0L) "No data left" else "${plainBytes(bytes, units)} left"

/** One sentence for a forecast, used by Home, the plan card and the widgets. */
internal fun forecastSentence(ui: ForecastUi): String = when (ui.kind) {
    ForecastKind.Safe, ForecastKind.Out, ForecastKind.ProbablySafe -> ui.detail
    ForecastKind.RunsOut -> ui.detail.replace("runs out", "runs out ${ui.headline}")
}

/** The forecast wording in English, so [io.github.khaledbahaaeldin.emberbyte.home.forecastToUi] can share its logic with the UiText version. */
internal object EnglishForecastWords : ForecastWords<String> {
    override fun raw(value: String) = value
    override fun confidence(confidence: Confidence) = when (confidence) {
        Confidence.LOW -> "Low confidence"
        Confidence.MEDIUM -> "Medium confidence"
        Confidence.HIGH -> "High confidence"
    }
    override fun safeHeadline() = "Safe"
    override fun safeDetail() = "Won't run out this cycle"
    override fun safeSentence(lowerFirst: Boolean) = if (lowerFirst) "won't run out this cycle" else "Won't run out this cycle"
    override fun outHeadline() = "Out"
    override fun outDetail() = "Data used up"
    override fun outSentence(lowerFirst: Boolean) = if (lowerFirst) "data used up" else "Data used up"
    override fun todayHeadline() = "today"
    override fun probablySafeHeadline() = "Probably safe"
    override fun earlyDetail(day: String) = "Could run out as early as $day"
    override fun earlySentence(day: String, lowerFirst: Boolean) =
        if (lowerFirst) "could run out as early as $day" else "Could run out as early as $day"
    override fun runsOutDetail(variant: RunsOutVariant) = when (variant) {
        RunsOutVariant.Plain -> "runs out"
        RunsOutVariant.CouldBeLater -> "runs out (could be later)"
        RunsOutVariant.OneDay -> "runs out (±1 day)"
        is RunsOutVariant.Spread -> "runs out (±${variant.days} days)"
    }
    override fun runsOutSentence(headline: String, variant: RunsOutVariant) = when (variant) {
        RunsOutVariant.Plain -> "runs out $headline"
        RunsOutVariant.CouldBeLater -> "runs out $headline (could be later)"
        RunsOutVariant.OneDay -> "runs out $headline (±1 day)"
        is RunsOutVariant.Spread -> "runs out $headline (±${variant.days} days)"
    }
}
