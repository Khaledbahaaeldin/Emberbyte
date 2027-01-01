package io.github.khaledbahaaeldin.emberbyte.data.db

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import io.github.khaledbahaaeldin.emberbyte.data.plan.RoomPlanStore
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 4 -> 5 adds the app scope and counted hours to `plan`. Every stored plan must come out unchanged, counting everything in every hour. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Migration4Test {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val cycle = """{"type":"monthlyOnDay","dayOfMonth":1,"time":"00:00","zone":"UTC"}"""
    private val monthly = """{"type":"monthlyOnDay","dayOfMonth":12,"time":"06:30","zone":"Africa/Cairo"}"""

    /** A real version-4 database, built from the exported 4.json schema, holding several differently-shaped plans. */
    private fun createVersion4(name: String) {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(object : SupportSQLiteOpenHelper.Callback(4) {
                override fun onCreate(db: SupportSQLiteDatabase) { SchemaFile.statements(4).forEach(db::execSQL) }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build(),
        )
        helper.writableDatabase.use { db ->
            db.execSQL("INSERT INTO plan (id, name, subscriptionId, capBytes, cycleJson, rolloverJson, archived, firstCycleMode, firstCycleBytes, firstCycleAt, firstCycleStart, pinned) VALUES (1, 'Main', NULL, 10000000000, '$cycle', '{\"type\":\"none\"}', 0, 'phone', NULL, NULL, NULL, 1)")
            db.execSQL("INSERT INTO plan (id, name, subscriptionId, capBytes, cycleJson, rolloverJson, archived, firstCycleMode, firstCycleBytes, firstCycleAt, firstCycleStart, pinned) VALUES (2, 'Old SIM', 3, 5000000000, '$monthly', '{\"type\":\"capped\",\"maxBytes\":1000000000}', 1, 'phone', NULL, NULL, NULL, 0)")
            db.execSQL("INSERT INTO plan (id, name, subscriptionId, capBytes, cycleJson, rolloverJson, archived, firstCycleMode, firstCycleBytes, firstCycleAt, firstCycleStart, pinned) VALUES (3, 'Entered', 2, 20000000000, '$cycle', '{\"type\":\"full\"}', 0, 'entered', 500000000, 1760000000000, 1759276800000, 0)")
            db.execSQL("INSERT INTO plan (id, name, subscriptionId, capBytes, cycleJson, rolloverJson, archived, firstCycleMode, firstCycleBytes, firstCycleAt, firstCycleStart, pinned) VALUES (4, 'Later', NULL, 15000000000, '$cycle', '{\"type\":\"none\"}', 0, 'later', NULL, NULL, 1767225600000, 1)")
            db.execSQL("INSERT INTO add_on (id, planId, label, bytes, validFrom, validUntil) VALUES (1, 1, 'Boost', 2000000000, 1760000000000, 1762000000000)")
            db.execSQL("INSERT INTO free_rule (id, planId, label, daysMask, startMinute, endMinute, packageName) VALUES (1, 1, 'Night', 127, 0, 360, NULL)")
            db.execSQL("INSERT INTO free_rule (id, planId, label, daysMask, startMinute, endMinute, packageName) VALUES (2, 1, 'Video', 31, 1260, 1380, 'com.video')")
            db.execSQL("INSERT INTO alert_rule (id, planId, thresholdPercent, enabled) VALUES (1, 1, 80, 1)")
        }
        helper.close()
    }

    @Test fun migrating_from_4_to_5_makes_every_plan_ALL_with_no_hours_and_changes_nothing_else(): Unit = runBlocking {
        val name = "migration4-test.db"
        context.deleteDatabase(name)
        createVersion4(name)
        val room = Room.databaseBuilder(context, EmberbyteDatabase::class.java, name)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build()
        val dao = room.planDao()
        val plans = dao.observePlans().first().associateBy { it.id }
        assertEquals(setOf(1L, 2L, 3L, 4L), plans.keys)
        plans.values.forEach {
            assertEquals("plan ${it.id}", "ALL", it.scopeMode)
            assertNull("plan ${it.id}", it.scopePackages)
            assertNull("plan ${it.id}", it.hoursJson)
        }
        // every pre-existing column of every row is exactly what was stored
        assertEquals(PlanEntity(1, "Main", null, 10_000_000_000L, cycle, """{"type":"none"}""", false, "phone", null, null, null, true), plans[1])
        assertEquals(PlanEntity(2, "Old SIM", 3, 5_000_000_000L, monthly, """{"type":"capped","maxBytes":1000000000}""", true, "phone", null, null, null, false), plans[2])
        assertEquals(PlanEntity(3, "Entered", 2, 20_000_000_000L, cycle, """{"type":"full"}""", false, "entered", 500_000_000L, 1_760_000_000_000L, 1_759_276_800_000L, false), plans[3])
        assertEquals(PlanEntity(4, "Later", null, 15_000_000_000L, cycle, """{"type":"none"}""", false, "later", null, null, 1_767_225_600_000L, true), plans[4])
        // children survive untouched
        assertEquals(listOf("Boost"), dao.addOns(1).map { it.label })
        assertEquals(listOf("Night", "Video"), dao.freeRules(1).map { it.label })
        assertEquals(listOf(80), dao.alertRules(1).map { it.thresholdPercent })
        // and the domain objects read as plain "count everything" plans
        RoomPlanStore(room).observePlans().first().forEach {
            assertEquals(AppScope(), it.scope)
            assertNull(it.countedHours)
        }
        room.close()
        context.deleteDatabase(name)
    }

    @Test fun a_migrated_database_accepts_scoped_plans(): Unit = runBlocking {
        val name = "migration4-write-test.db"
        context.deleteDatabase(name)
        createVersion4(name)
        val room = Room.databaseBuilder(context, EmberbyteDatabase::class.java, name)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build()
        val id = room.planDao().putPlan(PlanEntity(name = "Scoped", subscriptionId = null, capBytes = 1, cycleJson = cycle, rolloverJson = """{"type":"none"}""", archived = false, scopeMode = "ONLY", scopePackages = """["com.video"]""", hoursJson = null))
        assertEquals("ONLY", room.planDao().plan(id)!!.scopeMode)
        assertEquals("""["com.video"]""", room.planDao().plan(id)!!.scopePackages)
        room.close()
        context.deleteDatabase(name)
    }
}
