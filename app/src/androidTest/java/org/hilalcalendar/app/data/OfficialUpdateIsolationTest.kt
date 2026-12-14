package org.hilalcalendar.app.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.hilalcalendar.app.source.AnnualEventsCodec
import org.hilalcalendar.app.source.Official1447Seed
import org.hilalcalendar.app.source.Official1448Seed
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfficialUpdateIsolationTest {
    private lateinit var database: HilalDatabase
    private lateinit var repository: HilalRepository

    @Before
    fun createDatabase() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, HilalDatabase::class.java).build()
        repository = HilalRepository(database)
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun acceptingANewAnnualSourceSetPreservesPersonalEvents() = runBlocking {
        repository.initialize(emptyList(), emptyList(), listOf(Official1447Seed.data()))
        val personalId = database.hilalDao().upsertEvent(
            UserEventEntity(
                title = "موعد شخصي",
                description = "يبقى كما هو",
                eventDate = "2025-09-12",
                isSeasonal = true,
            ),
        )

        val acceptedSeed = Official1447Seed.data()
        val candidate = acceptedSeed.copy(
            hijriYear = 1448,
            sourcePageUrl = "https://www.sistani.org/arabic/archive/26961/",
            sourcePdfUrl = "https://www.sistani.org/downloads/ahelleh1448hj.pdf",
            pdfSha256 = "c".repeat(64),
        )
        repository.stageOfficialUpdate(AnnualEventsCodec.encode(candidate))

        assertNull(repository.approveOfficialUpdate(1448))
        val personalEvents = database.hilalDao().observeEvents().first()
        assertEquals(1, personalEvents.size)
        assertEquals(personalId, personalEvents.single().id)
        assertEquals("موعد شخصي", personalEvents.single().title)
        assertEquals("2025-09-12", personalEvents.single().eventDate)
        assertEquals(true, personalEvents.single().isSeasonal)
    }

    @Test
    fun initializationIncludesEveryBundledAnnualSourceSet() = runBlocking {
        repository.initialize(
            emptyList(),
            emptyList(),
            listOf(Official1447Seed.data(), Official1448Seed.data()),
        )

        assertEquals(listOf(1448, 1447), repository.officialEventSets.first().map { it.sourceYear })
    }
}
