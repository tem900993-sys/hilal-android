package org.hilalcalendar.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "hilal_settings")

data class AppSettings(
    val calendarMethod: String = "CIVIL_TABULAR",
    val remindersEnabled: Boolean = false,
    val leadMinutes: Int = 1440,
    val autoSyncEnabled: Boolean = false,
    val feedUrl: String = "",
    val theme: String = "SYSTEM",
    /** All Iraqi governorates share Iraq's Baghdad time zone. */
    val timeZoneId: String = "Asia/Baghdad",
    val regionCode: String = "",
    val onboardingCompleted: Boolean = false,
    val calendarViewYear: Int? = null,
    val calendarViewMonth: Int? = null,
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val method = stringPreferencesKey("calendar_method")
        val reminders = booleanPreferencesKey("reminders_enabled")
        val lead = intPreferencesKey("reminder_lead_minutes")
        val autoSync = booleanPreferencesKey("auto_sync_enabled")
        val feedUrl = stringPreferencesKey("feed_url")
        val theme = stringPreferencesKey("theme")
        val regionCode = stringPreferencesKey("selected_iraq_region_code")
        val onboardingCompleted = booleanPreferencesKey("onboarding_completed")
        val calendarViewYear = intPreferencesKey("calendar_view_year")
        val calendarViewMonth = intPreferencesKey("calendar_view_month")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { preferences ->
        AppSettings(
            calendarMethod = preferences[Keys.method] ?: "CIVIL_TABULAR",
            remindersEnabled = preferences[Keys.reminders] ?: false,
            leadMinutes = preferences[Keys.lead] ?: 1440,
            autoSyncEnabled = preferences[Keys.autoSync] ?: false,
            feedUrl = preferences[Keys.feedUrl] ?: "",
            theme = preferences[Keys.theme] ?: "SYSTEM",
            timeZoneId = "Asia/Baghdad",
            regionCode = preferences[Keys.regionCode] ?: "",
            onboardingCompleted = preferences[Keys.onboardingCompleted] ?: false,
            calendarViewYear = preferences[Keys.calendarViewYear],
            calendarViewMonth = preferences[Keys.calendarViewMonth],
        )
    }

    suspend fun setMethod(value: String) = context.settingsDataStore.edit { it[Keys.method] = value }
    suspend fun setReminders(enabled: Boolean, leadMinutes: Int) = context.settingsDataStore.edit {
        it[Keys.reminders] = enabled
        it[Keys.lead] = leadMinutes.coerceIn(0, 60 * 24 * 30)
    }
    suspend fun setSync(enabled: Boolean, url: String) = context.settingsDataStore.edit {
        it[Keys.autoSync] = enabled
        it[Keys.feedUrl] = url.trim()
    }
    suspend fun setTheme(value: String) = context.settingsDataStore.edit { it[Keys.theme] = value }
    suspend fun setCalendarView(year: Int, month: Int) {
        require(year in 1300..1600 && month in 1..12)
        context.settingsDataStore.edit {
            it[Keys.calendarViewYear] = year
            it[Keys.calendarViewMonth] = month
        }
    }
    suspend fun clearCalendarView() = context.settingsDataStore.edit {
        it.remove(Keys.calendarViewYear)
        it.remove(Keys.calendarViewMonth)
    }
    suspend fun setRegionCode(value: String) = context.settingsDataStore.edit {
        if (value.isBlank()) it.remove(Keys.regionCode) else it[Keys.regionCode] = value
    }

    suspend fun restoreBackup(settings: LocalBackupSettings) = context.settingsDataStore.edit {
        it[Keys.method] = settings.calendarMethod
        it[Keys.reminders] = settings.remindersEnabled
        it[Keys.lead] = settings.leadMinutes.coerceIn(0, 60 * 24 * 30)
        it[Keys.theme] = settings.theme
        if (settings.regionCode.isBlank()) it.remove(Keys.regionCode) else it[Keys.regionCode] = settings.regionCode
        it[Keys.onboardingCompleted] = settings.onboardingCompleted
    }

    suspend fun completeOnboarding(theme: String, regionCode: String, remindersEnabled: Boolean, leadMinutes: Int) =
        context.settingsDataStore.edit {
            it[Keys.theme] = theme
            if (regionCode.isBlank()) it.remove(Keys.regionCode) else it[Keys.regionCode] = regionCode
            it[Keys.reminders] = remindersEnabled
            it[Keys.lead] = leadMinutes.coerceIn(0, 60 * 24 * 30)
            it[Keys.onboardingCompleted] = true
        }
}
