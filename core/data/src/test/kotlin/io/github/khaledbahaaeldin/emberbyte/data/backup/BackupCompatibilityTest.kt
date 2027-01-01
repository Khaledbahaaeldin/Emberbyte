package io.github.khaledbahaaeldin.emberbyte.data.backup

import io.github.khaledbahaaeldin.emberbyte.data.plan.ValidationCode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.khaledbahaaeldin.emberbyte.data.budget.RoomBudgetStore
import io.github.khaledbahaaeldin.emberbyte.data.db.EmberbyteDatabase
import io.github.khaledbahaaeldin.emberbyte.data.export.StreamingExportService
import io.github.khaledbahaaeldin.emberbyte.data.plan.RoomPlanStore
import io.github.khaledbahaaeldin.emberbyte.data.store.RoomUsageStore
import io.github.khaledbahaaeldin.emberbyte.engine.model.EmberbyteError
import io.github.khaledbahaaeldin.emberbyte.engine.model.FirstCycle
import io.github.khaledbahaaeldin.emberbyte.engine.model.Outcome
import io.github.khaledbahaaeldin.emberbyte.engine.usage.AppMeta
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupCompatibilityTest {
    private val clock = Clock.fixed(Instant.parse("2026-10-18T12:00:00Z"), ZoneOffset.UTC)
    private val fast = BackupCodec.Params(memoryKiB = 64, iterations = 1, parallelism = 1)
    private lateinit var db: EmberbyteDatabase

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, EmberbyteDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun tearDown() {
        db.close()
    }

    private fun service(): DefaultBackupService {
        val usage = RoomUsageStore(db)
        val plans = RoomPlanStore(db)
        val budgets = RoomBudgetStore(db)
        val export = StreamingExportService(usage, plans, budgets, clock)
        val restore = RoomRestoreStore(db)
        val resolver = object : PackageResolver {
            override fun resolve(packageName: String): AppMeta =
                AppMeta(uid = 10001, packageName = packageName, label = packageName)
        }
        return DefaultBackupService(export, restore, resolver, fast)
    }

    private fun gzip(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(data) }
        return out.toByteArray()
    }

    @Test
    fun v1_fixture_restores_all_plans_as_phone_and_unpinned() = runBlocking {
        val stream: InputStream = javaClass.classLoader?.getResourceAsStream("backup_v1_with_plans.emberbyte")
            ?: File("core/data/src/test/resources/backup_v1_with_plans.emberbyte").inputStream()
        val result = service().restoreBackup(stream, "test-passphrase".toCharArray())
        assertTrue("Restore of v1 fixture must succeed: $result", result is Outcome.Success)

        val restoredPlans = RoomPlanStore(db).observePlans().first()
        assertTrue("Restored plans must not be empty", restoredPlans.isNotEmpty())
        for (plan in restoredPlans) {
            assertEquals("V1 plan must have PhoneRecord", FirstCycle.PhoneRecord, plan.firstCycle)
            assertFalse("V1 plan must be unpinned", plan.pinned)
        }
    }

    private fun plainPlanJson(id: Int, name: String) = """
        {"id": $id, "name": "$name", "subscriptionId": null, "capBytes": 1000,
         "cycle": {"type": "monthlyOnDay", "dayOfMonth": 1, "time": "00:00", "zone": "UTC"},
         "rollover": {"type": "none"}, "archived": false, "pinned": false}
    """.trimIndent()

    @Test
    fun a_1_0_3_shaped_backup_without_the_new_fields_restores_every_plan_as_ALL_with_no_hours() = runBlocking {
        val payload = """{"contractVersion": 2, "exportedAt": "2026-10-18T12:00:00Z",
            "plans": [${plainPlanJson(1, "A")}, ${plainPlanJson(2, "B")}], "appBudgets": [], "usageHourly": []}"""
        val sealed = BackupCodec.seal(gzip(payload.toByteArray()), "passphrase123".toCharArray(), fast)
        val result = service().restoreBackup(ByteArrayInputStream(sealed), "passphrase123".toCharArray())
        assertTrue("$result", result is Outcome.Success)
        val plans = RoomPlanStore(db).observePlans().first()
        assertEquals(2, plans.size)
        plans.forEach {
            assertEquals(io.github.khaledbahaaeldin.emberbyte.engine.model.AppScope(), it.scope)
            assertEquals(null, it.countedHours)
        }
    }

    @Test
    fun the_v1_fixture_also_restores_as_ALL_with_no_hours() = runBlocking {
        val stream: InputStream = javaClass.classLoader?.getResourceAsStream("backup_v1_with_plans.emberbyte")
            ?: File("core/data/src/test/resources/backup_v1_with_plans.emberbyte").inputStream()
        assertTrue(service().restoreBackup(stream, "test-passphrase".toCharArray()) is Outcome.Success)
        RoomPlanStore(db).observePlans().first().forEach {
            assertEquals(io.github.khaledbahaaeldin.emberbyte.engine.model.AppScope(), it.scope)
            assertEquals(null, it.countedHours)
        }
    }

    @Test
    fun a_backup_with_scoped_plans_still_reads_in_the_1_0_3_parser_without_a_crash() = runBlocking {
        val cycle = io.github.khaledbahaaeldin.emberbyte.engine.model.Cycle.MonthlyOnDay(1, java.time.LocalTime.MIDNIGHT, ZoneOffset.UTC)
        val scoped = io.github.khaledbahaaeldin.emberbyte.engine.model.Plan(
            1, "Video", null, 5_000_000_000L, cycle, io.github.khaledbahaaeldin.emberbyte.engine.model.Rollover.None,
            scope = io.github.khaledbahaaeldin.emberbyte.engine.model.AppScope(io.github.khaledbahaaeldin.emberbyte.engine.model.AppScopeMode.ONLY, setOf("com.video")),
            countedHours = io.github.khaledbahaaeldin.emberbyte.engine.model.CountedHours(setOf(java.time.DayOfWeek.MONDAY), java.time.LocalTime.of(5, 0), java.time.LocalTime.of(0, 0)),
        )
        RoomPlanStore(db).savePlanWithChildren(scoped, emptyList(), emptyList(), emptySet())
        val out = ByteArrayOutputStream()
        assertTrue(service().createBackup(out, "passphrase123".toCharArray()) is Outcome.Success)
        val json = java.util.zip.GZIPInputStream(ByteArrayInputStream(BackupCodec.open(out.toByteArray(), "passphrase123".toCharArray()))).readBytes()
        assertTrue("the new keys are really in the file", String(json).contains("\"scope\""))

        val parsed = Legacy103BackupParser.parse(ByteArrayInputStream(json))
        assertEquals(2, parsed.contractVersion)
        assertEquals(listOf("Video"), parsed.plans.map { it.plan.name })
        assertEquals(5_000_000_000L, parsed.plans.single().plan.capBytes)
        parsed.usage.toList()   // the rest of the stream must read as well
        Unit
    }

    private fun restoreWithExtraPlanKeys(extra: String): Outcome<*> {
        val plan = plainPlanJson(1, "A").trimEnd().removeSuffix("}") + ", $extra}"
        val payload = """{"contractVersion": 2, "exportedAt": "2026-10-18T12:00:00Z", "plans": [$plan], "appBudgets": [], "usageHourly": []}"""
        val sealed = BackupCodec.seal(gzip(payload.toByteArray()), "passphrase123".toCharArray(), fast)
        return runBlocking { service().restoreBackup(ByteArrayInputStream(sealed), "passphrase123".toCharArray()) }
    }

    private fun assertDamaged(extra: String) {
        val result = restoreWithExtraPlanKeys(extra)
        assertTrue("expected a failure for $extra, got $result", result is Outcome.Failure)
        assertEquals("file", ((result as Outcome.Failure).error as EmberbyteError.Invalid).field)
        assertTrue("nothing may be restored for $extra", runBlocking { RoomPlanStore(db).observePlans().first() }.isEmpty())
    }

    @Test
    fun a_scope_or_counted_hours_key_that_is_not_an_object_is_a_damaged_file_not_an_ALL_plan() {
        listOf("\"scope\"", "\"countedHours\"").forEach { key ->
            listOf("\"text\"", "[]", "null", "5", "true").forEach { shape -> assertDamaged("$key: $shape") }
        }
    }

    @Test
    fun scope_packages_must_be_strings() {
        assertDamaged("\"scope\": {\"mode\": \"ONLY\", \"packages\": [\"com.a\", 5]}")
        assertDamaged("\"scope\": {\"mode\": \"ONLY\", \"packages\": [\"com.a\", null]}")
        assertDamaged("\"scope\": {\"mode\": \"ONLY\", \"packages\": [[\"com.a\"]]}")
    }

    @Test
    fun a_well_formed_scope_still_restores_after_the_stricter_checks() {
        val result = restoreWithExtraPlanKeys("\"scope\": {\"mode\": \"ONLY\", \"packages\": [\"com.a\"]}")
        assertTrue("$result", result is Outcome.Success)
    }

    @Test
    fun version_3_is_rejected_with_invalid_file_and_an_update_message() = runBlocking {
        val payload = """
        {
          "contractVersion": 3,
          "exportedAt": "2026-10-18T12:00:00Z",
          "plans": [],
          "appBudgets": [],
          "usageHourly": []
        }
        """.trimIndent()

        val sealed = BackupCodec.seal(gzip(payload.toByteArray()), "passphrase123".toCharArray(), fast)
        val result = service().restoreBackup(ByteArrayInputStream(sealed), "passphrase123".toCharArray())

        assertTrue(result is Outcome.Failure)
        val error = (result as Outcome.Failure).error as EmberbyteError.Invalid
        assertEquals("file", error.field)
        assertEquals(ValidationCode.BACKUP_NEWER, error.reason)
    }

    @Test
    fun writer_writes_contract_version_2() = runBlocking {
        val out = ByteArrayOutputStream()
        val result = service().createBackup(out, "passphrase123".toCharArray())
        assertTrue(result is Outcome.Success)

        val unsealed = BackupCodec.open(out.toByteArray(), "passphrase123".toCharArray())
        val gzipStream = java.util.zip.GZIPInputStream(ByteArrayInputStream(unsealed))
        val json = JSONObject(gzipStream.bufferedReader().readText())
        assertEquals(2, json.getInt("contractVersion"))
    }

    @Test
    fun corrupt_first_cycle_object_does_not_crash_and_is_reported_invalid() = runBlocking {
        fun testCorruptPayload(planFirstCycleJson: String) {
            val payload = """
            {
              "contractVersion": 2,
              "exportedAt": "2026-10-18T12:00:00Z",
              "plans": [
                {
                  "id": 1,
                  "name": "Corrupt",
                  "subscriptionId": null,
                  "capBytes": 1000,
                  "cycle": {
                    "type": "monthlyOnDay",
                    "dayOfMonth": 1,
                    "time": "00:00",
                    "zone": "UTC"
                  },
                  "rollover": { "type": "none" },
                  "archived": false,
                  "firstCycle": $planFirstCycleJson,
                  "pinned": false
                }
              ],
              "appBudgets": [],
              "usageHourly": []
            }
            """.trimIndent()

            val sealed = BackupCodec.seal(gzip(payload.toByteArray()), "passphrase123".toCharArray(), fast)
            val result = runBlocking { service().restoreBackup(ByteArrayInputStream(sealed), "passphrase123".toCharArray()) }
            assertTrue("Expected failure for firstCycle=$planFirstCycleJson, got $result", result is Outcome.Failure)
            val error = (result as Outcome.Failure).error as EmberbyteError.Invalid
            assertEquals("file", error.field)
        }

        // 1. missing mode
        testCorruptPayload("""{}""")
        // 2. negative usedBytes
        testCorruptPayload("""{"mode": "entered", "usedBytes": -100, "enteredAt": 1000, "cycleStart": 500}""")
        // 3. later without startsAt
        testCorruptPayload("""{"mode": "later"}""")
    }
}
