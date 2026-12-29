package io.github.khaledbahaaeldin.emberbyte.home

import io.github.khaledbahaaeldin.emberbyte.ui.design.format.localDigits
import androidx.compose.runtime.Composable
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.common.EnglishForecastWords
import io.github.khaledbahaaeldin.emberbyte.engine.model.Confidence
import io.github.khaledbahaaeldin.emberbyte.engine.model.Forecast
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.ForecastKind
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.ForecastUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.asString
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

/** How a run-out line is worded: plain, with an open end, one day of doubt, or several. */
internal sealed interface RunsOutVariant {
    data object Plain : RunsOutVariant
    data object CouldBeLater : RunsOutVariant
    data object OneDay : RunsOutVariant
    data class Spread(val days: Int) : RunsOutVariant
}

/** The words of a forecast; one table gives UiText for the screens, another plain English for the widgets. */
internal interface ForecastWords<T> {
    fun raw(value: String): T
    fun confidence(confidence: Confidence): T
    fun safeHeadline(): T
    fun safeDetail(): T
    fun safeSentence(lowerFirst: Boolean): T
    fun outHeadline(): T
    fun outDetail(): T
    fun outSentence(lowerFirst: Boolean): T
    fun todayHeadline(): T
    fun probablySafeHeadline(): T
    fun earlyDetail(day: String): T
    fun earlySentence(day: String, lowerFirst: Boolean): T
    fun runsOutDetail(variant: RunsOutVariant): T
    fun runsOutSentence(headline: T, variant: RunsOutVariant): T
}

internal class ForecastBuilt<T>(
    val headline: T,
    val detail: T,
    val confidence: T,
    val kind: ForecastKind,
    /** The one-sentence form, capital first: "Won't run out this cycle", "runs out Thu (±1 day)". */
    val sentence: T,
    /** The same sentence with a lower-case first letter, to follow "3.80 GB left · ". */
    val subtitleSentence: T,
)

/** A forecast for the screens: every line is a [UiText] so it follows the language. */
data class ForecastText(
    val headline: UiText,
    val detail: UiText,
    val confidence: UiText,
    val kind: ForecastKind = ForecastKind.RunsOut,
    val sentence: UiText = detail,
    val subtitleSentence: UiText = sentence,
)

/** A forecast whose lines are already final text (tests and previews). */
fun ForecastText(headline: String, detail: String, confidence: String, kind: ForecastKind = ForecastKind.RunsOut): ForecastText =
    ForecastText(UiText.raw(headline), UiText.raw(detail), UiText.raw(confidence), kind)

/** The design tile takes plain Strings; this resolves a [ForecastText] where it is drawn. */
@Composable
internal fun ForecastText.toUi(): ForecastUi = ForecastUi(headline.asString(), detail.asString(), confidence.asString(), kind)

internal object UiForecastWords : ForecastWords<UiText> {
    override fun raw(value: String) = UiText.raw(value)
    override fun confidence(confidence: Confidence) = UiText.res(
        when (confidence) {
            Confidence.LOW -> R.string.home_confidence_low
            Confidence.MEDIUM -> R.string.home_confidence_medium
            Confidence.HIGH -> R.string.home_confidence_high
        },
    )
    override fun safeHeadline() = UiText.res(R.string.home_forecast_safe)
    override fun safeDetail() = UiText.res(R.string.home_forecast_safe_detail)
    override fun safeSentence(lowerFirst: Boolean) = UiText.res(if (lowerFirst) R.string.home_forecast_safe_sentence_lower else R.string.home_forecast_safe_detail)
    override fun outHeadline() = UiText.res(R.string.home_forecast_out)
    override fun outDetail() = UiText.res(R.string.home_forecast_out_detail)
    override fun outSentence(lowerFirst: Boolean) = UiText.res(if (lowerFirst) R.string.home_forecast_out_sentence_lower else R.string.home_forecast_out_detail)
    override fun todayHeadline() = UiText.res(R.string.home_forecast_today)
    override fun probablySafeHeadline() = UiText.res(R.string.home_forecast_probably_safe)
    override fun earlyDetail(day: String) = UiText.res(R.string.home_forecast_early, day)
    override fun earlySentence(day: String, lowerFirst: Boolean) =
        UiText.res(if (lowerFirst) R.string.home_forecast_early_lower else R.string.home_forecast_early, day)
    override fun runsOutDetail(variant: RunsOutVariant) = when (variant) {
        RunsOutVariant.Plain -> UiText.res(R.string.home_forecast_runs_out)
        RunsOutVariant.CouldBeLater -> UiText.res(R.string.home_forecast_runs_out_later)
        RunsOutVariant.OneDay -> UiText.res(R.string.home_forecast_runs_out_one_day)
        is RunsOutVariant.Spread -> UiText.plural(R.plurals.home_forecast_runs_out_days, variant.days, variant.days)
    }
    override fun runsOutSentence(headline: UiText, variant: RunsOutVariant) = when (variant) {
        RunsOutVariant.Plain -> UiText.res(R.string.home_forecast_sentence_runs_out, headline)
        RunsOutVariant.CouldBeLater -> UiText.res(R.string.home_forecast_sentence_runs_out_later, headline)
        RunsOutVariant.OneDay -> UiText.res(R.string.home_forecast_sentence_runs_out_one_day, headline)
        is RunsOutVariant.Spread -> UiText.plural(R.plurals.home_forecast_sentence_runs_out_days, variant.days, headline, variant.days)
    }
}

private fun Forecast.neverRunsOut(): Boolean = runOutEarliest == null && runOutExpected == null && runOutLatest == null

private fun daysBetween(a: Instant, b: Instant): Long = abs(a.epochSecond - b.epochSecond) / 86_400

private fun dayLabel(at: Instant, now: Instant, zone: ZoneId, locale: Locale): String =
    // Spec section 8: weekday, plus the date once the run-out is more than 6 days away.
    if (Duration.between(now, at) > Duration.ofDays(6)) {
        localDigits(DateTimeFormatter.ofPattern("EEE d MMM", locale).format(at.atZone(zone)))
    } else {
        at.atZone(zone).dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
    }

/** The forecast logic written once; [words] decides whether the result is UiText or plain English. */
internal fun <T> buildForecast(
    forecast: Forecast,
    now: Instant,
    zone: ZoneId,
    locale: Locale,
    remainingBytes: Long?,
    words: ForecastWords<T>,
): ForecastBuilt<T> {
    val confidence = words.confidence(forecast.confidence)
    if (forecast.neverRunsOut()) {
        return ForecastBuilt(words.safeHeadline(), words.safeDetail(), confidence, ForecastKind.Safe, words.safeSentence(false), words.safeSentence(true))
    }
    val expected = forecast.runOutExpected
    if (expected != null && expected <= now) {
        return if (remainingBytes == null || remainingBytes <= 0L) {
            ForecastBuilt(words.outHeadline(), words.outDetail(), confidence, ForecastKind.Out, words.outSentence(false), words.outSentence(true))
        } else {
            val sentence = words.runsOutSentence(words.todayHeadline(), RunsOutVariant.Plain)
            ForecastBuilt(words.todayHeadline(), words.runsOutDetail(RunsOutVariant.Plain), confidence, ForecastKind.RunsOut, sentence, sentence)
        }
    }
    if (expected == null && forecast.runOutEarliest != null) {
        val day = dayLabel(forecast.runOutEarliest!!, now, zone, locale)
        return ForecastBuilt(
            words.probablySafeHeadline(), words.earlyDetail(day), confidence, ForecastKind.ProbablySafe,
            words.earlySentence(day, false), words.earlySentence(day, true),
        )
    }
    val at = expected ?: forecast.runOutEarliest ?: forecast.runOutLatest!!
    val headline = dayLabel(at, now, zone, locale)
    val spread = max(
        forecast.runOutEarliest?.let { daysBetween(at, it) } ?: 0L,
        forecast.runOutLatest?.let { daysBetween(at, it) } ?: 0L,
    )
    val variant = when {
        forecast.runOutLatest == null && forecast.runOutEarliest != null -> RunsOutVariant.CouldBeLater
        spread == 0L -> RunsOutVariant.Plain
        spread == 1L -> RunsOutVariant.OneDay
        else -> RunsOutVariant.Spread(spread.toInt())
    }
    val sentence = words.runsOutSentence(words.raw(headline), variant)
    return ForecastBuilt(words.raw(headline), words.runsOutDetail(variant), confidence, ForecastKind.RunsOut, sentence, sentence)
}

internal fun forecastToText(forecast: Forecast, now: Instant, zone: ZoneId, locale: Locale, remainingBytes: Long? = null): ForecastText =
    buildForecast(forecast, now, zone, locale, remainingBytes, UiForecastWords).let {
        ForecastText(it.headline, it.detail, it.confidence, it.kind, it.sentence, it.subtitleSentence)
    }

@JvmName("forecastToTextOrNull")
internal fun forecastToText(forecast: Forecast?, now: Instant, zone: ZoneId, locale: Locale, remainingBytes: Long? = null): ForecastText? =
    forecast?.let { forecastToText(it, now, zone, locale, remainingBytes) }

/** The plain-English [ForecastUi]; kept for the widgets, which call it with String signatures. */
internal fun forecastToUi(forecast: Forecast, now: Instant, zone: ZoneId, locale: Locale, remainingBytes: Long? = null): ForecastUi =
    buildForecast(forecast, now, zone, locale, remainingBytes, EnglishForecastWords).let {
        ForecastUi(it.headline, it.detail, it.confidence, it.kind)
    }

@JvmName("forecastToUiOrNull")
internal fun forecastToUi(forecast: Forecast?, now: Instant, zone: ZoneId, locale: Locale, remainingBytes: Long? = null): ForecastUi? =
    forecast?.let { forecastToUi(it, now, zone, locale, remainingBytes) }
