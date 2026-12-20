package io.github.khaledbahaaeldin.emberbyte.data.plan

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.khaledbahaaeldin.emberbyte.data.db.EmberbyteDatabase
import io.github.khaledbahaaeldin.emberbyte.data.db.PlanEntity
import io.github.khaledbahaaeldin.emberbyte.engine.model.Cycle
import io.github.khaledbahaaeldin.emberbyte.engine.model.Plan
import io.github.khaledbahaaeldin.emberbyte.engine.model.Rollover
import java.time.LocalTime
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import io.github.khaledbahaaeldin.emberbyte.engine.model.AddOn
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScope
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScopeMode
import io.github.khaledbahaaeldin.emberbyte.engine.model.CountedHours
import io.github.khaledbahaaeldin.emberbyte.engine.model.FreeRule
import java.time.DayOfWeek
import java.time.Instant
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomPlanStoreTest : PlanStoreContractTest() {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private fun db() = Room.inMemoryDatabaseBuilder(context, EmberbyteDatabase::class.java).allowMainThreadQueries().build()
    override fun createStore(): PlanStore = RoomPlanStore(db())

    private val cycle = Cycle.MonthlyOnDay(1, LocalTime.MIDNIGHT, ZoneOffset.UTC)

    @Test fun scope_and_counted_hours_survive_a_save_and_a_read() = runBlocking {
        val store = RoomPlanStore(db())
        val hours = CountedHours(setOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY), LocalTime.of(22, 0), LocalTime.of(6, 0))
        val scope = AppScope(AppScopeMode.EXCEPT, setOf("com.video", "com.chat"))
        val id = store.upsertPlan(Plan(0, "Day", null, 7_500_000_000L, cycle, Rollover.None, scope = scope, countedHours = hours))
        val read = store.plan(id)!!
        assertEquals(scope, read.scope)
        assertEquals(hours, read.countedHours)
        assertEquals(read, store.observePlans().first().single())
    }

    @Test fun a_plain_plan_stays_ALL_with_no_hours_after_a_round_trip() = runBlocking {
        val store = RoomPlanStore(db())
        val id = store.upsertPlan(Plan(0, "Plain", null, 1, cycle, Rollover.None))
        assertEquals(AppScope(), store.plan(id)!!.scope)
        assertEquals(null, store.plan(id)!!.countedHours)
    }

    @Test fun a_row_with_an_unreadable_scope_is_skipped_but_stays_in_the_database() = runBlocking {
        val db = db()
        val store = RoomPlanStore(db)
        store.upsertPlan(Plan(0, "Good", null, 1, cycle, Rollover.None))
        db.planDao().putPlan(
            PlanEntity(name = "Odd", subscriptionId = null, capBytes = 1, cycleJson = PlanJson.cycleToJson(cycle), rolloverJson = PlanJson.rolloverToJson(Rollover.None), archived = false, scopeMode = "SOMETHING_NEW"),
        )
        assertEquals(listOf("Good"), store.observePlans().first().map { it.name })
        assertEquals(2, db.planDao().observePlans().first().size)
    }

    private fun warnings() = org.robolectric.shadows.ShadowLog.getLogs().filter { it.type == android.util.Log.WARN }.map { it.msg }

    @Test fun an_unreadable_scope_is_logged_with_the_plan_id_and_column_and_the_row_stays() = runBlocking {
        val db = db()
        val store = RoomPlanStore(db)
        val id = db.planDao().putPlan(
            PlanEntity(name = "Odd", subscriptionId = null, capBytes = 1, cycleJson = PlanJson.cycleToJson(cycle), rolloverJson = PlanJson.rolloverToJson(Rollover.None), archived = false, scopeMode = "SOMETHING_NEW"),
        )
        assertEquals(emptyList<String>(), store.observePlans().first().map { it.name })
        assertEquals(1, db.planDao().observePlans().first().size)
        assertTrue(warnings().toString(), warnings().any { "$id" in it && "scopeMode" in it })
    }

    @Test fun unreadable_counted_hours_are_logged_with_the_plan_id_and_column_and_the_row_stays() = runBlocking {
        val db = db()
        val store = RoomPlanStore(db)
        val id = db.planDao().putPlan(
            PlanEntity(name = "Odd hours", subscriptionId = null, capBytes = 1, cycleJson = PlanJson.cycleToJson(cycle), rolloverJson = PlanJson.rolloverToJson(Rollover.None), archived = false, hoursJson = "not json"),
        )
        assertEquals(emptyList<String>(), store.observePlans().first().map { it.name })
        assertEquals(1, db.planDao().observePlans().first().size)
        assertTrue(warnings().toString(), warnings().any { "$id" in it && "hoursJson" in it })
    }

    @Test fun a_plan_row_with_unreadable_json_is_skipped_instead_of_breaking_the_flow() = runBlocking {
        val db = db()
        val store = RoomPlanStore(db)
        store.upsertPlan(Plan(0, "Good", null, 1, Cycle.MonthlyOnDay(1, LocalTime.MIDNIGHT, ZoneOffset.UTC), Rollover.None))
        db.planDao().putPlan(PlanEntity(name = "Broken", subscriptionId = null, capBytes = 1, cycleJson = "not json", rolloverJson = "{}", archived = false))
        assertEquals(listOf("Good"), store.observePlans().first().map { it.name })
    }

    @Test fun a_failure_inside_the_transaction_rolls_everything_back() = runBlocking {
        val db = db()
        val store = RoomPlanStore(db)
        store.beforeCommit = { throw IllegalStateException("boom") }
        val addOn = AddOn(0, 0, "Boost", 2_000_000_000L, Instant.parse("2026-10-05T00:00:00Z"), Instant.parse("2026-10-20T00:00:00Z"))
        val rule = FreeRule(0, 0, "Night", setOf(DayOfWeek.FRIDAY), LocalTime.of(22, 0), LocalTime.of(6, 0), null)
        val draft = Plan(0, "Draft", null, 10_000_000_000L, Cycle.MonthlyOnDay(1, LocalTime.MIDNIGHT, ZoneOffset.UTC), Rollover.None)

        val result = runCatching {
            store.savePlanWithChildren(draft, listOf(addOn), listOf(rule), setOf(80))
        }
        assertTrue(result.isFailure)
        assertTrue(store.observePlans().first().isEmpty())
        assertTrue(db.planDao().alertRules(1).isEmpty())

        // Now test rollback of an update
        store.beforeCommit = null
        val id = store.savePlanWithChildren(draft, listOf(addOn), listOf(rule), setOf(80))
        val existingAddOn = store.observeAddOns(id).first().single()
        val existingRule = store.observeFreeRules(id).first().single()

        store.beforeCommit = { throw IllegalStateException("boom on update") }
        val updateResult = runCatching {
            store.savePlanWithChildren(draft.copy(id = id, name = "Changed"), emptyList(), emptyList(), setOf(50))
        }
        assertTrue(updateResult.isFailure)
        assertEquals("Draft", store.plan(id)!!.name)
        assertEquals(listOf(existingAddOn), store.observeAddOns(id).first())
        assertEquals(listOf(existingRule), store.observeFreeRules(id).first())
        assertEquals(listOf(80), store.alertRules(id).map { it.thresholdPercent })
    }
}
