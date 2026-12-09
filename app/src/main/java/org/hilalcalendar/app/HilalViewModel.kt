package org.hilalcalendar.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.hilalcalendar.app.data.UserEventEntity
import org.hilalcalendar.app.data.ReminderEntity
import org.hilalcalendar.app.data.LocalBackupCodec
import org.hilalcalendar.app.data.LocalBackupSnapshot
import org.hilalcalendar.app.data.toDomain
import org.hilalcalendar.app.location.IraqRegionCatalog
import org.hilalcalendar.core.HilalRecord
import org.hilalcalendar.core.ImportPreview
import org.hilalcalendar.core.MergePolicy

class HilalViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as HilalApplication
    val records = app.repository.records
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val archives = app.repository.archives
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val events = app.repository.events
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val reminders = app.repository.reminders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val pendingImports = app.repository.pendingImports
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val officialEventSets = app.repository.officialEventSets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val pendingOfficialEventSets = app.repository.pendingOfficialEventSets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val settings = app.settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), org.hilalcalendar.app.data.AppSettings())

    fun calculateReference(date: LocalDate): org.hilalcalendar.core.HijriDateValue? =
        org.hilalcalendar.core.CalendarEngine.fromReference(date, records.value.map { it.toDomain() })

    fun setCalendarMethod(value: String) = viewModelScope.launch { app.settings.setMethod(value) }
    fun setCalendarView(year: Int, month: Int) = viewModelScope.launch { app.settings.setCalendarView(year, month) }
    fun clearCalendarView() = viewModelScope.launch { app.settings.clearCalendarView() }
    fun setTheme(value: String) = viewModelScope.launch { app.settings.setTheme(value) }
    fun setRegionCode(value: String) = viewModelScope.launch {
        app.settings.setRegionCode(value)
        refreshReminders()
    }

    fun completeOnboarding(theme: String, regionCode: String, remindersEnabled: Boolean, leadMinutes: Int) = viewModelScope.launch {
        app.settings.completeOnboarding(theme, regionCode, remindersEnabled, leadMinutes)
        refreshReminders()
    }

    fun setReminders(enabled: Boolean, leadMinutes: Int) = viewModelScope.launch {
        app.settings.setReminders(enabled, leadMinutes)
        val currentRecords = app.repository.allRecords()
        val currentSettings = app.settings.settings.first()
        val savedReminders = app.repository.enabledReminders()
        withContext(Dispatchers.IO) {
            if (enabled) org.hilalcalendar.app.notifications.ReminderScheduler.scheduleForecasts(getApplication(), currentRecords, leadMinutes, currentSettings.regionCode)
            else org.hilalcalendar.app.notifications.ReminderScheduler.cancelForecasts(getApplication(), currentRecords)
            org.hilalcalendar.app.notifications.ReminderScheduler.scheduleSavedReminders(getApplication(), savedReminders)
        }
    }

    fun setSync(enabled: Boolean, url: String) = viewModelScope.launch {
        app.settings.setSync(enabled, url)
        if (enabled && url.startsWith("https://", ignoreCase = true)) {
            org.hilalcalendar.app.sync.SyncScheduler.schedule(getApplication(), url)
        } else org.hilalcalendar.app.sync.SyncScheduler.cancel(getApplication())
    }

    suspend fun previewImport(input: List<HilalRecord>): ImportPreview = app.repository.compareIncoming(input)
    suspend fun applyImport(input: List<HilalRecord>, policy: MergePolicy): String? {
        val error = app.repository.applyIncoming(input, policy)
        if (error == null) refreshReminders()
        return error
    }

    suspend fun reviewPending(id: String, policy: MergePolicy): String? {
        val error = app.repository.commitPending(id, policy)
        if (error == null) refreshReminders()
        return error
    }

    private suspend fun refreshReminders() {
        val currentSettings = app.settings.settings.first()
        val currentRecords = app.repository.allRecords()
        val savedReminders = app.repository.enabledReminders()
        withContext(Dispatchers.IO) {
            if (currentSettings.remindersEnabled) {
                org.hilalcalendar.app.notifications.ReminderScheduler.scheduleForecasts(getApplication(), currentRecords, currentSettings.leadMinutes, currentSettings.regionCode)
            } else {
                org.hilalcalendar.app.notifications.ReminderScheduler.cancelForecasts(getApplication(), currentRecords)
            }
            org.hilalcalendar.app.notifications.ReminderScheduler.scheduleSavedReminders(getApplication(), savedReminders)
        }
    }
    suspend fun deletePending(id: String) = app.repository.deletePending(id)

    suspend fun approveOfficialUpdate(year: Int): String? = app.repository.approveOfficialUpdate(year)
    suspend fun rejectOfficialUpdate(year: Int) = app.repository.rejectOfficialUpdate(year)

    fun toggleReference(year: Int, locked: Boolean) = viewModelScope.launch { app.repository.setReference(year, locked) }
    fun addEvent(title: String, description: String, date: LocalDate, seasonal: Boolean) = viewModelScope.launch {
        app.database.hilalDao().upsertEvent(UserEventEntity(title = title, description = description, eventDate = date.toString(), isSeasonal = seasonal))
    }

    fun setEventReminder(key: String, title: String, eventDate: LocalDate?, triggerAtEpochMillis: Long?) = viewModelScope.launch {
        val context = getApplication<android.app.Application>()
        if (triggerAtEpochMillis == null) {
            withContext(Dispatchers.IO) { org.hilalcalendar.app.notifications.ReminderScheduler.cancelSavedReminder(context, key) }
            app.repository.deleteReminder(key)
            return@launch
        }
        val currentSettings = app.settings.settings.first()
        val region = IraqRegionCatalog.resolve(currentSettings.regionCode)
        val zone = ZoneId.of(region.timeZoneId)
        val reminderDate = runCatching { Instant.ofEpochMilli(triggerAtEpochMillis).atZone(zone).toLocalDate() }.getOrNull()
            ?: return@launch
        if ((eventDate != null && (eventDate.isBefore(LocalDate.now(zone)) || reminderDate.isAfter(eventDate))) || triggerAtEpochMillis <= System.currentTimeMillis()) return@launch
        val leadDays = eventDate?.let { ChronoUnit.DAYS.between(reminderDate, it) }
            ?.coerceAtLeast(0)
            ?.coerceAtMost(Int.MAX_VALUE.toLong() / (24 * 60))
            ?.toInt() ?: 0
        val reminder = ReminderEntity(
            reminderKey = key,
            eventKey = key,
            eventTitle = title,
            triggerAtEpochMillis = triggerAtEpochMillis,
            leadMinutes = leadDays * 24 * 60,
            eventDate = eventDate?.toString().orEmpty(),
            enabled = true,
        )
        app.repository.saveReminder(reminder)
        withContext(Dispatchers.IO) { org.hilalcalendar.app.notifications.ReminderScheduler.scheduleSavedReminder(context, reminder) }
    }

    suspend fun exportBackup(): String = app.repository.exportBackupJson(app.settings.settings.first())

    fun previewBackup(json: String): LocalBackupSnapshot = LocalBackupCodec.decode(json)

    suspend fun restoreBackup(snapshot: LocalBackupSnapshot) {
        val context = getApplication<android.app.Application>()
        val oldRecords = app.repository.allRecords()
        val oldReminders = app.repository.allReminders()
        withContext(Dispatchers.IO) {
            org.hilalcalendar.app.notifications.ReminderScheduler.cancelForecasts(context, oldRecords)
            oldReminders.forEach { org.hilalcalendar.app.notifications.ReminderScheduler.cancelSavedReminder(context, it.reminderKey) }
        }
        app.repository.restoreBackup(snapshot)
        app.settings.restoreBackup(snapshot.settings)
        refreshReminders()
    }
}
