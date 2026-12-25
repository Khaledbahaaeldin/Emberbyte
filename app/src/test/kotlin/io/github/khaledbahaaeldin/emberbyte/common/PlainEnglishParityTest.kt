package io.github.khaledbahaaeldin.emberbyte.common

import io.github.khaledbahaaeldin.emberbyte.engine.model.Confidence
import io.github.khaledbahaaeldin.emberbyte.engine.model.Forecast
import io.github.khaledbahaaeldin.emberbyte.home.forecastToText
import io.github.khaledbahaaeldin.emberbyte.home.forecastToUi
import io.github.khaledbahaaeldin.emberbyte.i18n.en
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The widgets still call the plain-String [remainingText], [forecastSentence] and [forecastToUi]; the screens use
 * the UiText versions. Both must read the same English for every forecast shape and every amount.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlainEnglishParityTest {
    private val now = Instant.parse("2026-10-05T12:00:00Z")
    private val zone = ZoneOffset.UTC

    private fun forecast(earliest: Long?, expected: Long?, latest: Long?, confidence: Confidence = Confidence.MEDIUM) = Forecast(
        planId = 1,
        runOutEarliest = earliest?.let { now.plusSeconds(it * 86_400) },
        runOutExpected = expected?.let { now.plusSeconds(it * 86_400) },
        runOutLatest = latest?.let { now.plusSeconds(it * 86_400) },
        projectedCycleEndBytes = 0,
        confidence = confidence,
        historyDays = 3,
    )

    @Test fun remaining_text_matches_the_ui_text_version() {
        for (bytes in listOf(-5L, 0L, 1L, 999L, 3_800_000_000L)) {
            for (units in ByteUnits.entries) {
                assertEquals("$bytes $units", remainingText(bytes, units), remainingLabel(bytes, units).en())
            }
        }
    }

    @Test fun every_forecast_shape_reads_the_same_in_both_versions() {
        val cases = listOf(
            forecast(null, null, null),
            forecast(null, 3, null),
            forecast(2, null, 5),
            forecast(3, 3, 3),
            forecast(6, 6, 6),
            forecast(7, 7, 7),
            forecast(2, 4, 5),
            forecast(1, 2, null),
            forecast(3, null, null),
            forecast(0, 0, 1),
            forecast(-1, -1, -1, Confidence.LOW),
            forecast(12, 15, 21, Confidence.HIGH),
        )
        for (remaining in listOf<Long?>(null, 0L, 1_000L)) {
            for (locale in listOf(Locale.ENGLISH, Locale.FRENCH)) {
                for (case in cases) {
                    val plain = forecastToUi(case, now, zone, locale, remaining)
                    val text = forecastToText(case, now, zone, locale, remaining)
                    val label = "$case remaining=$remaining $locale"
                    assertEquals(label, plain.headline, text.headline.en())
                    assertEquals(label, plain.detail, text.detail.en())
                    assertEquals(label, plain.confidence, text.confidence.en())
                    assertEquals(label, plain.kind, text.kind)
                    assertEquals(label, forecastSentence(plain), text.sentence.en())
                    assertEquals(label, forecastSentence(plain).replaceFirstChar { it.lowercase() }, text.subtitleSentence.en())
                }
            }
        }
    }
}
