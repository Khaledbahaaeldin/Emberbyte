package io.github.khaledbahaaeldin.emberbyte.data

import androidx.room.Room
import io.github.khaledbahaaeldin.emberbyte.data.db.EmberbyteDatabase
import io.github.khaledbahaaeldin.emberbyte.engine.model.Outcome
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Runs the real storage queries against a real (in-memory) Room database, not a fake. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StorageStatsRoomTest {
    private lateinit var db: EmberbyteDatabase
    private val hourStart = Instant.parse("2026-12-01T10:00:00Z").toEpochMilli()

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), EmberbyteDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun seedOneRowPerTable() {
        val s = db.openHelper.writableDatabase
        s.execSQL("INSERT INTO usage_hourly (hourStart, uid, network, subscriptionId, rxBytes, txBytes) VALUES ($hourStart, 1, 0, -1, 10, 5)")
        s.execSQL("INSERT INTO total_minute (minuteStart, network, subscriptionId, rxBytes, txBytes) VALUES ($hourStart, 0, -1, 10, 5)")
        s.execSQL("INSERT INTO plan (name, subscriptionId, capBytes, cycleJson, rolloverJson, archived) VALUES ('p', 1, 100, '{}', '{}', 0)")
        s.execSQL("INSERT INTO add_on (planId, label, bytes, validFrom, validUntil) VALUES (1, 'a', 1, 0, 1)")
        s.execSQL("INSERT INTO free_rule (planId, label, daysMask, startMinute, endMinute, packageName) VALUES (1, 'f', 127, 0, 60, NULL)")
        s.execSQL("INSERT INTO alert_rule (planId, thresholdPercent, enabled) VALUES (1, 80, 1)")
        s.execSQL("INSERT INTO app_meta (uid, packageName, label, updatedAt) VALUES (1, 'x.y', 'X', 0)")
        s.execSQL("INSERT INTO app_budget (packageName, limitBytes, period, planId, warnAtPercent, enabled) VALUES ('x.y', 1, 'DAY', NULL, 80, 1)")
        s.execSQL("INSERT INTO coverage_gap (fromAt, toAt, reason) VALUES (0, 1, 'r')")
        s.execSQL("INSERT INTO spike_event (packageName, windowStart, detectedAt, windowMinutes, bytes, baselineBytes, multiple, dismissed) VALUES ('x.y', 0, 0, 5, 1, 1, 2.0, 0)")
    }

    private fun stats() = StorageStats.create(RuntimeEnvironment.getApplication(), db)

    @Test
    fun countsEveryTableFromRealDatabase() = runBlocking {
        seedOneRowPerTable()
        val result = stats().snapshot()
        assertTrue("expected Success but was $result", result is Outcome.Success<*>)
        val snap = (result as Outcome.Success<StorageSnapshot>).value
        assertEquals(1L, snap.hourlyRows)
        assertEquals(1L, snap.dailyRows)
        assertEquals(4L, snap.planRows)
        assertEquals(4L, snap.otherRows)
        assertEquals(Instant.ofEpochMilli(hourStart), snap.oldestAt)
    }
}
