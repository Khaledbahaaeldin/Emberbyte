package io.github.khaledbahaaeldin.emberbyte.data.store

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.khaledbahaaeldin.emberbyte.data.db.EmberbyteDatabase
import io.github.khaledbahaaeldin.emberbyte.engine.model.NetworkKind
import io.github.khaledbahaaeldin.emberbyte.engine.usage.AppMeta
import io.github.khaledbahaaeldin.emberbyte.engine.usage.HourlyUsage
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RetireHistoryTest {
    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<android.content.Context>(),
        EmberbyteDatabase::class.java,
    ).allowMainThreadQueries().build()
    private val store = RoomUsageStore(db)
    private val old = Instant.parse("2026-10-01T08:00:00Z")
    private val takeover = Instant.parse("2026-10-05T08:00:00Z")

    @After fun tearDown() = db.close()

    private fun row(at: Instant, uid: Int) = HourlyUsage(at, uid, NetworkKind.WIFI, -1, 1, 0)

    @Test fun only_older_rows_of_that_uid_move_and_each_takeover_gets_its_own_id() = runBlocking {
        store.upsertHourly(listOf(row(old, 10001), row(takeover, 10001), row(old, 10002), row(old, -5)))
        store.retireHistory(10001, takeover, AppMeta(10001, "a", "A"))
        store.retireHistory(10002, takeover, AppMeta(10002, "b", "B"))

        val uids = store.hourlyRows(old, takeover.plusSeconds(1)).map { it.hourStart to it.uid }.toSet()
        assertEquals(setOf(old to -1001, takeover to 10001, old to -1002, old to -5), uids)
        assertEquals(setOf(AppMeta(-1001, "a", "A"), AppMeta(-1002, "b", "B")), store.appMeta().toSet())
    }

    @Test fun nothing_is_recorded_when_there_is_no_older_history() = runBlocking {
        store.upsertHourly(listOf(row(takeover, 10001)))
        store.retireHistory(10001, takeover, AppMeta(10001, "a", "A"))
        assertEquals(emptyList<AppMeta>(), store.appMeta())
    }
}
