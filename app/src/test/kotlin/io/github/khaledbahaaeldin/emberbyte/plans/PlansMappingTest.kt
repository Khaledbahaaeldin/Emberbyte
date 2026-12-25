package io.github.khaledbahaaeldin.emberbyte.plans

import io.github.khaledbahaaeldin.emberbyte.i18n.enOrNull
import io.github.khaledbahaaeldin.emberbyte.i18n.en
import org.robolectric.annotation.Config
import org.robolectric.RobolectricTestRunner
import org.junit.runner.RunWith
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import io.github.khaledbahaaeldin.emberbyte.engine.model.AddOn
import io.github.khaledbahaaeldin.emberbyte.engine.model.Confidence
import io.github.khaledbahaaeldin.emberbyte.engine.model.Cycle
import io.github.khaledbahaaeldin.emberbyte.engine.model.CycleWindow
import io.github.khaledbahaaeldin.emberbyte.engine.model.Forecast
import io.github.khaledbahaaeldin.emberbyte.engine.model.Plan
import io.github.khaledbahaaeldin.emberbyte.engine.model.PlanState
import io.github.khaledbahaaeldin.emberbyte.engine.model.Rollover
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.BudgetStateUi
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlansMappingTest {
    private val now = Instant.parse("2026-10-10T12:00:00Z")
    private val plan = Plan(3, "Main SIM", 5, 10_000_000_000L, Cycle.MonthlyOnDay(1, LocalTime.MIDNIGHT, ZoneOffset.UTC), Rollover.None)
    private fun state(used: Long, cap: Long = 10_000_000_000L, days: Int = 9, approx: Boolean = false) = PlanState(
        plan, CycleWindow(now.minusSeconds(86_400 * 9), now.plusSeconds(86_400 * 9)), cap, used, maxOf(0, cap - used), 0, 0, 0, days,
        used.toFloat() / cap, approx,
    )
    private fun card(s: PlanState, f: Forecast? = null, addOns: List<AddOn> = emptyList(), sim: String? = "SIM 1 · Alpha") =
        planCardUi(s, f, addOns, sim?.let { UiText.raw(it) }, ByteUnits.DECIMAL, now, ZoneOffset.UTC, Locale.ENGLISH)

    @Test fun the_texts_follow_the_state() {
        val c = card(state(6_200_000_000L))
        assertEquals("Main SIM", c.name)
        assertEquals("62%", c.percentText)
        assertEquals("6.20 GB of 10.0 GB", c.usedText.en())
        assertEquals("3.80 GB left", c.remainingText.en())
        assertEquals("9 days left", c.daysLeftText.en())
        assertEquals(0.62f, c.fraction, 1e-6f)
        assertEquals(BudgetStateUi.Ok, c.ringState)
        assertEquals("SIM 1 · Alpha", c.simLabel.enOrNull())
    }

    @Test fun the_ring_state_warns_from_80_percent_and_is_exceeded_at_100() {
        assertEquals(BudgetStateUi.Ok, card(state(7_900_000_000L)).ringState)
        assertEquals(BudgetStateUi.Warning, card(state(8_000_000_000L)).ringState)
        assertEquals(BudgetStateUi.Warning, card(state(9_900_000_000L)).ringState)
        assertEquals(BudgetStateUi.Exceeded, card(state(10_000_000_000L)).ringState)
        assertEquals("112%", card(state(11_200_000_000L)).percentText)
    }

    @Test fun nothing_left_and_day_wording() {
        assertEquals("No data left", card(state(10_500_000_000L)).remainingText.en())
        assertEquals("1 day left", card(state(1, days = 1)).daysLeftText.en())
        assertEquals("Renews today", card(state(1, days = 0)).daysLeftText.en())
    }

    @Test fun the_forecast_becomes_one_sentence_and_may_be_absent() {
        val f = Forecast(3, now.plusSeconds(86_400), now.plusSeconds(2 * 86_400), now.plusSeconds(3 * 86_400), 0, Confidence.MEDIUM, 14)
        assertEquals("runs out Mon (±1 day)", card(state(6_200_000_000L), f).forecastText.enOrNull())     // 12 Oct 2026 is a Monday
        assertNull(card(state(6_200_000_000L), null).forecastText.enOrNull())
    }

    @Test fun add_ons_become_chips_and_estimates_are_flagged() {
        val boost = AddOn(1, 3, "Boost", 2_000_000_000L, now, now.plusSeconds(86_400))
        val c = card(state(1, approx = true), addOns = listOf(boost))
        assertEquals(listOf("Boost +2.00 GB"), c.chips)
        assertTrue(c.isEstimated)
    }

    @Test fun percentage_uses_percent_used_calculation() {
        val c = card(state(4_900_000_000L))
        assertEquals("49%", c.percentText)
        assertEquals("5.10 GB left", c.remainingText.en())
    }

    // December cycle: 1 Dec 00:00 to 1 Jan 00:00 (31 days). daysLeft counts today, as PlanCalculator does.
    private fun dayOfCycleAt(at: String): Pair<Int, Int> {
        val start = Instant.parse("2026-12-01T00:00:00Z")
        val end = Instant.parse("2027-01-01T00:00:00Z")
        val at0 = Instant.parse(at)
        val secondsLeft = java.time.Duration.between(at0, end).seconds
        val daysLeft = ((secondsLeft + 86_399L) / 86_400L).toInt()
        val s = PlanState(
            plan, CycleWindow(start, end), 10_000_000_000L, 1_000_000_000L, 9_000_000_000L, 0, 0, 0, daysLeft, 0.1f, false,
        )
        val c = planCardUi(s, null, emptyList(), null, ByteUnits.DECIMAL, at0, ZoneOffset.UTC, Locale.ENGLISH)
        return c.dayOfCycle to c.cycleLength
    }

    @Test fun day_of_cycle_on_the_20th_is_day_20_of_31() {
        assertEquals(20 to 31, dayOfCycleAt("2026-12-20T12:00:00Z"))
    }

    @Test fun day_of_cycle_on_the_first_day_is_1() {
        assertEquals(1 to 31, dayOfCycleAt("2026-12-01T00:00:01Z"))
    }

    @Test fun day_of_cycle_on_the_last_day_is_the_cycle_length() {
        assertEquals(31 to 31, dayOfCycleAt("2026-12-31T12:00:00Z"))
    }

    // Cairo changes its clock inside a cycle. A cycle is counted in calendar days, not in 24-hour blocks.
    private fun dayOfCycleInCairo(startLocal: String, endLocal: String, atLocal: String): Pair<Int, Int> {
        val zone = java.time.ZoneId.of("Africa/Cairo")
        fun at(s: String) = java.time.LocalDateTime.parse(s).atZone(zone).toInstant()
        val start = at(startLocal)
        val end = at(endLocal)
        val at0 = at(atLocal)
        // daysLeft counts today, as PlanCalculator does: whole local days from today to the end date.
        val daysLeft = java.time.temporal.ChronoUnit.DAYS.between(at0.atZone(zone).toLocalDate(), end.atZone(zone).toLocalDate()).toInt()
        val s = PlanState(
            plan, CycleWindow(start, end), 10_000_000_000L, 1_000_000_000L, 9_000_000_000L, 0, 0, 0, daysLeft, 0.1f, false,
        )
        val c = planCardUi(s, null, emptyList(), null, ByteUnits.DECIMAL, at0, zone, Locale.ENGLISH)
        return c.dayOfCycle to c.cycleLength
    }

    @Test fun spring_forward_cycle_in_cairo_is_30_days_long() {
        // 1 Apr to 1 May 2026: Egypt moves its clocks forward on 24 Apr, so the cycle is 29 days 23 hours long.
        assertEquals(30, dayOfCycleInCairo("2026-04-01T00:00:00", "2026-05-01T00:00:00", "2026-04-20T12:00:00").second)
        assertEquals(1 to 30, dayOfCycleInCairo("2026-04-01T00:00:00", "2026-05-01T00:00:00", "2026-04-01T00:00:01"))
        assertEquals(20 to 30, dayOfCycleInCairo("2026-04-01T00:00:00", "2026-05-01T00:00:00", "2026-04-20T12:00:00").let { it.first to it.second })
        assertEquals(30 to 30, dayOfCycleInCairo("2026-04-01T00:00:00", "2026-05-01T00:00:00", "2026-04-30T12:00:00"))
    }

    @Test fun fall_back_cycle_in_cairo_is_31_days_long() {
        // 1 Oct to 1 Nov 2026: Egypt moves its clocks back on 29 Oct, so the cycle is 31 days 1 hour long.
        assertEquals(1 to 31, dayOfCycleInCairo("2026-10-01T00:00:00", "2026-11-01T00:00:00", "2026-10-01T00:00:01"))
        assertEquals(20 to 31, dayOfCycleInCairo("2026-10-01T00:00:00", "2026-11-01T00:00:00", "2026-10-20T12:00:00"))
        assertEquals(31 to 31, dayOfCycleInCairo("2026-10-01T00:00:00", "2026-11-01T00:00:00", "2026-10-31T12:00:00"))
    }
}
