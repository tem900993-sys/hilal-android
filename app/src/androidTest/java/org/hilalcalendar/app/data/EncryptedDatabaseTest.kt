package org.hilalcalendar.app.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EncryptedDatabaseTest {
    @Test fun daoCanStoreAndReadRecordFromEncryptedDatabase() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = DatabaseFactory.get(context)
        val date = "2027-06-05"
        val entity = HilalRecordEntity(
            recordKey = "1449-1", hijriYear = 1449, monthNumber = 1,
            predictedCrescentDate = date, estimatedMonthStartDate = "2027-06-06",
            city = "النجف الأشرف", sourceName = "test", sourceUrl = "https://example.org", note = "توقع",
        )
        database.hilalDao().upsertRecords(listOf(entity))
        assertEquals(date, database.hilalDao().allRecords().first { it.recordKey == entity.recordKey }.predictedCrescentDate)
        val file = File(context.getDatabasePath("hilal-v2.db").absolutePath)
        if (file.exists() && file.length() >= 16) {
            val header = ByteArray(16)
            file.inputStream().use { it.read(header) }
            assertFalse(String(header, Charsets.US_ASCII).startsWith("SQLite format 3"))
        }
    }
}
