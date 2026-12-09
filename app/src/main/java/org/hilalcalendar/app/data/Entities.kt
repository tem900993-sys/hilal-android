package org.hilalcalendar.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo

@Entity(tableName = "hilal_records", indices = [Index(value = ["hijriYear", "monthNumber"], unique = true), Index("estimatedMonthStartDate")])
data class HilalRecordEntity(
    @PrimaryKey val recordKey: String,
    val hijriYear: Int,
    val monthNumber: Int,
    val predictedCrescentDate: String,
    val estimatedMonthStartDate: String,
    val city: String,
    val sourceName: String,
    val sourceUrl: String,
    val note: String,
    val importedAtEpochMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "source_archives")
data class SourceArchiveEntity(
    @PrimaryKey val hijriYear: Int,
    val title: String,
    val pageUrl: String,
    val pdfUrl: String,
    val sha256: String,
    val referenceLocked: Boolean = false,
    val importedAtEpochMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "user_events", indices = [Index("eventDate")])
data class UserEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val eventDate: String,
    val isSeasonal: Boolean = false,
)

@Entity(tableName = "reminders", indices = [Index("eventKey")])
data class ReminderEntity(
    @PrimaryKey val reminderKey: String,
    val eventKey: String,
    val eventTitle: String,
    val triggerAtEpochMillis: Long,
    val leadMinutes: Int,
    @ColumnInfo(defaultValue = "''") val eventDate: String = "",
    val enabled: Boolean = true,
)

@Entity(tableName = "pending_imports")
data class PendingImportEntity(
    @PrimaryKey val id: String,
    val createdAtEpochMillis: Long,
    val sourceUrl: String,
    val payloadJson: String,
    val recordCount: Int,
    val state: String = "PENDING_REVIEW",
)

data class PendingImportSummary(
    val id: String,
    val createdAtEpochMillis: Long,
    val sourceUrl: String,
    val recordCount: Int,
)

@Entity(tableName = "official_event_sets")
data class OfficialEventSetEntity(
    @PrimaryKey val sourceYear: Int,
    val sourcePageUrl: String,
    val sourcePdfUrl: String,
    val sha256: String,
    val payloadJson: String,
    val acceptedAtEpochMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "pending_official_event_sets")
data class PendingOfficialEventSetEntity(
    @PrimaryKey val sourceYear: Int,
    val sourcePageUrl: String,
    val sourcePdfUrl: String,
    val sha256: String = "",
    val payloadJson: String = "",
    val status: String = "PENDING_REVIEW",
    val errorMessage: String = "",
    val discoveredAtEpochMillis: Long = System.currentTimeMillis(),
)
