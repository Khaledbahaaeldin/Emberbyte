package io.github.khaledbahaaeldin.emberbyte.data

import io.github.khaledbahaaeldin.emberbyte.engine.model.EmberbyteError
import io.github.khaledbahaaeldin.emberbyte.engine.model.Outcome
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageStatsTest {
    @Test
    fun storage_snapshot_reports_a_failure_when_the_counts_cannot_be_read() = runBlocking {
        val tempFile = File.createTempFile("emberbyte_db", ".db")
        try {
            tempFile.writeBytes(ByteArray(4096))
            val stats = StorageStats(
                dbFileProvider = { tempFile },
                countsProvider = { error("DB unavailable") },
            )
            val result = stats.snapshot()
            assertTrue(result is Outcome.Failure)
            assertTrue((result as Outcome.Failure).error is EmberbyteError.Storage)
        } finally {
            tempFile.delete()
        }
    }
}
