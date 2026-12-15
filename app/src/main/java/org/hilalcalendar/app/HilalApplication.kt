package org.hilalcalendar.app

import android.app.Application
import androidx.work.WorkManager
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.hilalcalendar.app.data.DatabaseFactory
import org.hilalcalendar.app.data.HilalRepository
import org.hilalcalendar.app.data.SettingsStore
import org.hilalcalendar.app.data.SourceArchiveEntity
import org.hilalcalendar.app.notifications.ReminderScheduler
import org.hilalcalendar.app.source.Official1447Seed
import org.hilalcalendar.app.source.Official1448Seed
import org.hilalcalendar.app.sync.OfficialPdfSyncScheduler
import org.hilalcalendar.app.sync.SyncScheduler
import org.hilalcalendar.core.ImportParser

class HilalApplication : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val database by lazy { DatabaseFactory.get(this) }
    val repository by lazy { HilalRepository(database) }
    val settings by lazy { SettingsStore(this) }

    override fun onCreate() {
        super.onCreate()
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val log = "Thread: ${thread.name}\n${error.stackTraceToString()}"
                File(filesDir, "crash.txt").writeText(log)
            }
            previousHandler?.uncaughtException(thread, error)
        }
        ReminderScheduler.createChannel(this)
        appScope.launch {
            val json = resources.openRawResource(R.raw.official_hilal_forecasts).bufferedReader().use { it.readText() }
            val records = ImportParser.parse(json, "json")
            repository.initialize(
                records,
                listOf(
                    SourceArchiveEntity(1447, "توقعات الأهلة لعام 1447 هـ — أفق النجف", "https://www.sistani.org/arabic/archive/26930/", "https://www.sistani.org/downloads/ahelleh1447hj.pdf", "e1a8f71b4c13e2e512f9b2e13975c7a8d6a3508d03ad148cf248e23608fd1735"),
                    SourceArchiveEntity(1448, "توقعات الأهلة لعام 1448 هـ — أفق النجف", "https://www.sistani.org/arabic/archive/26961/", "https://www.sistani.org/downloads/ahelleh1448hj.pdf", "220fae960d4453a7f50e491cdca7443e2a24f4bf041365bf772071d36ad62b08"),
                ),
                listOf(Official1447Seed.data(), Official1448Seed.data()),
            )
            OfficialPdfSyncScheduler.schedule(this@HilalApplication)
            val currentSettings = settings.settings.first()
            SyncScheduler.cancel(this@HilalApplication)
            if (currentSettings.autoSyncEnabled || currentSettings.feedUrl.isNotBlank()) {
                settings.setSync(false, "")
            }
            if (currentSettings.remindersEnabled) {
                ReminderScheduler.scheduleForecasts(this@HilalApplication, repository.allRecords(), currentSettings.leadMinutes, currentSettings.regionCode)
            }
            ReminderScheduler.scheduleSavedReminders(this@HilalApplication, repository.enabledReminders())
        }
    }
}
