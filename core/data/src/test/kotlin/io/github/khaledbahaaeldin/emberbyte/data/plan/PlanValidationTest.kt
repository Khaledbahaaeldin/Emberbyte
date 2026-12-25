package io.github.khaledbahaaeldin.emberbyte.data.plan

import io.github.khaledbahaaeldin.emberbyte.engine.model.AddOn
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScope
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScopeMode
import io.github.khaledbahaaeldin.emberbyte.engine.model.CountedHours
import io.github.khaledbahaaeldin.emberbyte.engine.model.Cycle
import io.github.khaledbahaaeldin.emberbyte.engine.model.EmberbyteError
import io.github.khaledbahaaeldin.emberbyte.engine.model.FreeRule
import io.github.khaledbahaaeldin.emberbyte.engine.model.Plan
import io.github.khaledbahaaeldin.emberbyte.engine.model.Rollover
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlanValidationTest {
    private val ok = Plan(0, "Main", null, 10_000_000_000L, Cycle.MonthlyOnDay(12, LocalTime.MIDNIGHT, ZoneOffset.UTC), Rollover.None)
    private fun field(p: Plan) = PlanValidation.plan(p)?.field

    @Test fun a_good_plan_passes() = assertNull(PlanValidation.plan(ok))

    // Rule chosen: ONLY and EXCEPT both need at least one app (an EXCEPT with no apps would be ALL in disguise).
    @Test fun only_and_except_need_at_least_one_app() {
        assertEquals("scope.packages", field(ok.copy(scope = AppScope(AppScopeMode.ONLY, emptySet()))))
        assertEquals("scope.packages", field(ok.copy(scope = AppScope(AppScopeMode.EXCEPT, emptySet()))))
        assertNull(PlanValidation.plan(ok.copy(scope = AppScope(AppScopeMode.ONLY, setOf("com.video")))))
        assertNull(PlanValidation.plan(ok.copy(scope = AppScope(AppScopeMode.EXCEPT, setOf("com.video")))))
        assertNull(PlanValidation.plan(ok.copy(scope = AppScope(AppScopeMode.ALL, emptySet()))))
    }

    @Test fun counted_hours_need_a_day_and_different_start_and_end() {
        val day = setOf(DayOfWeek.MONDAY)
        assertEquals("countedHours.days", field(ok.copy(countedHours = CountedHours(emptySet(), LocalTime.of(5, 0), LocalTime.of(0, 0)))))
        assertEquals("countedHours.time", field(ok.copy(countedHours = CountedHours(day, LocalTime.of(5, 0), LocalTime.of(5, 0)))))
        assertNull(PlanValidation.plan(ok.copy(countedHours = CountedHours(day, LocalTime.of(5, 0), LocalTime.of(0, 0)))))   // 05:00 to midnight
        assertNull(PlanValidation.plan(ok.copy(countedHours = CountedHours(day, LocalTime.of(0, 0), LocalTime.of(5, 0)))))
        assertNull(PlanValidation.plan(ok.copy(countedHours = CountedHours(day, LocalTime.of(22, 0), LocalTime.of(6, 0)))))   // crosses midnight
    }

    @Test fun each_bad_field_is_named() {
        assertEquals("name", field(ok.copy(name = "  ")))
        assertEquals("name", field(ok.copy(name = "x".repeat(41))))
        assertEquals("capBytes", field(ok.copy(capBytes = 0)))
        assertEquals("capBytes", field(ok.copy(capBytes = 2_000_000_000_000_000L)))
        assertEquals("cycle.dayOfMonth", field(ok.copy(cycle = Cycle.MonthlyOnDay(0, LocalTime.MIDNIGHT, ZoneOffset.UTC))))
        assertEquals("cycle.dayOfMonth", field(ok.copy(cycle = Cycle.MonthlyOnDay(32, LocalTime.MIDNIGHT, ZoneOffset.UTC))))
        assertEquals("cycle.days", field(ok.copy(cycle = Cycle.EveryNDays(0, LocalDate.of(2026, 1, 1), LocalTime.MIDNIGHT, ZoneOffset.UTC))))
        assertEquals("cycle.days", field(ok.copy(cycle = Cycle.EveryNDays(367, LocalDate.of(2026, 1, 1), LocalTime.MIDNIGHT, ZoneOffset.UTC))))
        assertEquals("rollover.maxBytes", field(ok.copy(rollover = Rollover.Capped(0))))
        assertEquals("subscriptionId", field(ok.copy(subscriptionId = -5)))
    }

    @Test fun boundaries_are_accepted() {
        assertNull(PlanValidation.plan(ok.copy(name = "x".repeat(40), capBytes = 1)))
        assertNull(PlanValidation.plan(ok.copy(cycle = Cycle.MonthlyOnDay(31, LocalTime.MIDNIGHT, ZoneOffset.UTC))))
        assertNull(PlanValidation.plan(ok.copy(cycle = Cycle.EveryNDays(366, LocalDate.of(2026, 1, 1), LocalTime.MIDNIGHT, ZoneOffset.UTC))))
    }

    @Test fun add_ons_and_free_rules_are_checked() {
        val from = Instant.parse("2026-10-05T00:00:00Z")
        val addOn = AddOn(0, 1, "Boost", 1, from, from.plusSeconds(60))
        assertNull(PlanValidation.addOn(addOn))
        assertEquals("bytes", PlanValidation.addOn(addOn.copy(bytes = 0))?.field)
        assertEquals("validUntil", PlanValidation.addOn(addOn.copy(validUntil = from))?.field)
        assertEquals("label", PlanValidation.addOn(addOn.copy(label = " "))?.field)
        val rule = FreeRule(0, 1, "Night", setOf(DayOfWeek.MONDAY), LocalTime.of(0, 0), LocalTime.of(6, 0), null)
        assertNull(PlanValidation.freeRule(rule))
        assertEquals("days", PlanValidation.freeRule(rule.copy(days = emptySet()))?.field)
        assertEquals("time", PlanValidation.freeRule(rule.copy(end = LocalTime.of(0, 0)))?.field)
        assertEquals("label", PlanValidation.freeRule(rule.copy(label = ""))?.field)
    }

    @Test fun plan_all_returns_every_plan_level_problem_while_plan_returns_first() {
        val badPlan = Plan(
            id = 0,
            name = "",
            subscriptionId = -1,
            capBytes = 0L,
            cycle = Cycle.MonthlyOnDay(0, LocalTime.MIDNIGHT, ZoneOffset.UTC),
            rollover = Rollover.Capped(0L),
        )
        val all = PlanValidation.planAll(badPlan)
        assertEquals(
            setOf("name", "capBytes", "cycle.dayOfMonth", "rollover.maxBytes", "subscriptionId"),
            all.keys,
        )
        val first = PlanValidation.plan(badPlan)
        assertEquals("name", first?.field)
    }

    @Test fun reasons_are_stable_codes_the_app_can_map_to_resources() {
        val all = PlanValidation.planAll(
            Plan(
                id = 0, name = "", subscriptionId = -1, capBytes = 0L,
                cycle = Cycle.MonthlyOnDay(0, LocalTime.MIDNIGHT, ZoneOffset.UTC),
                rollover = Rollover.Capped(0L),
            ),
        )
        assertEquals(ValidationCode.NAME_LENGTH, all["name"])
        assertEquals(ValidationCode.CAP_POSITIVE, all["capBytes"])
        assertEquals(ValidationCode.DAY_OF_MONTH_RANGE, all["cycle.dayOfMonth"])
        assertEquals(ValidationCode.AMOUNT_POSITIVE, all["rollover.maxBytes"])
        assertEquals(ValidationCode.CHOOSE_SIM, all["subscriptionId"])
        val from = Instant.parse("2026-10-05T00:00:00Z")
        val addOn = AddOn(0, 1, "Boost", 1, from, from.plusSeconds(60))
        val rule = FreeRule(0, 1, "Night", setOf(DayOfWeek.MONDAY), LocalTime.of(0, 0), LocalTime.of(6, 0), null)
        val scoped = PlanValidation.planAll(ok.copy(scope = AppScope(AppScopeMode.ONLY, emptySet())))
        assertEquals(ValidationCode.CHOOSE_APP, scoped["scope.packages"])
        assertEquals(ValidationCode.LABEL_REQUIRED, PlanValidation.freeRule(rule.copy(label = ""))?.reason)
        assertEquals(ValidationCode.CHOOSE_DAY, PlanValidation.freeRule(rule.copy(days = emptySet()))?.reason)
        assertEquals(ValidationCode.START_END_DIFFER, PlanValidation.freeRule(rule.copy(end = LocalTime.of(0, 0)))?.reason)
        assertEquals(ValidationCode.AFTER_START, PlanValidation.addOn(addOn.copy(validUntil = from))?.reason)
    }
}
