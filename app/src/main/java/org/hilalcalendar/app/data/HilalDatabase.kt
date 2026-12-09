package org.hilalcalendar.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface HilalDao {
    @Query("SELECT * FROM hilal_records ORDER BY hijriYear, monthNumber")
    fun observeRecords(): Flow<List<HilalRecordEntity>>

    @Query("SELECT * FROM hilal_records ORDER BY hijriYear, monthNumber")
    suspend fun allRecords(): List<HilalRecordEntity>

    @Query("DELETE FROM hilal_records")
    suspend fun deleteAllRecords()

    @Query("SELECT * FROM hilal_records WHERE hijriYear = :year ORDER BY monthNumber")
    suspend fun recordsForYear(year: Int): List<HilalRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecords(records: List<HilalRecordEntity>)

    @Query("DELETE FROM hilal_records WHERE hijriYear = :year")
    suspend fun deleteYear(year: Int)

    @Query("SELECT * FROM source_archives ORDER BY hijriYear DESC")
    fun observeArchives(): Flow<List<SourceArchiveEntity>>

    @Query("SELECT * FROM source_archives ORDER BY hijriYear DESC")
    suspend fun allArchives(): List<SourceArchiveEntity>

    @Query("DELETE FROM source_archives")
    suspend fun deleteAllArchives()

    @Query("SELECT * FROM source_archives WHERE hijriYear = :year")
    suspend fun archive(year: Int): SourceArchiveEntity?

    @Query("SELECT hijriYear FROM source_archives WHERE referenceLocked = 1")
    suspend fun lockedYears(): List<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArchive(archive: SourceArchiveEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArchives(archives: List<SourceArchiveEntity>)

    @Query("UPDATE source_archives SET referenceLocked = :locked WHERE hijriYear = :year")
    suspend fun setYearLocked(year: Int, locked: Boolean)

    @Query("SELECT * FROM user_events ORDER BY eventDate")
    fun observeEvents(): Flow<List<UserEventEntity>>

    @Query("SELECT * FROM user_events ORDER BY eventDate")
    suspend fun allEvents(): List<UserEventEntity>

    @Query("DELETE FROM user_events")
    suspend fun deleteAllEvents()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvent(event: UserEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvents(events: List<UserEventEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(reminder: ReminderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminders(reminders: List<ReminderEntity>)

    @Query("DELETE FROM reminders")
    suspend fun deleteAllReminders()

    @Query("SELECT * FROM reminders ORDER BY triggerAtEpochMillis")
    fun observeReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders ORDER BY triggerAtEpochMillis")
    suspend fun allReminders(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE enabled = 1 ORDER BY triggerAtEpochMillis")
    suspend fun enabledReminders(): List<ReminderEntity>

    @Query("DELETE FROM reminders WHERE reminderKey = :key")
    suspend fun deleteReminder(key: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun stageImport(item: PendingImportEntity)

    @Query("SELECT id, createdAtEpochMillis, sourceUrl, recordCount FROM pending_imports ORDER BY createdAtEpochMillis DESC")
    fun observePendingImports(): Flow<List<PendingImportSummary>>

    @Query("SELECT * FROM pending_imports WHERE id = :id")
    suspend fun pendingImport(id: String): PendingImportEntity?

    @Query("DELETE FROM pending_imports WHERE id = :id")
    suspend fun deletePendingImport(id: String)

    @Query("SELECT * FROM official_event_sets ORDER BY sourceYear DESC")
    fun observeOfficialEventSets(): Flow<List<OfficialEventSetEntity>>

    @Query("SELECT * FROM official_event_sets ORDER BY sourceYear DESC")
    suspend fun allOfficialEventSets(): List<OfficialEventSetEntity>

    @Query("DELETE FROM official_event_sets")
    suspend fun deleteAllOfficialEventSets()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOfficialEventSets(items: List<OfficialEventSetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOfficialEventSet(item: OfficialEventSetEntity)

    @Query("SELECT * FROM pending_official_event_sets ORDER BY sourceYear DESC")
    fun observePendingOfficialEventSets(): Flow<List<PendingOfficialEventSetEntity>>

    @Query("SELECT * FROM pending_official_event_sets WHERE sourceYear = :year")
    suspend fun pendingOfficialEventSet(year: Int): PendingOfficialEventSetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPendingOfficialEventSet(item: PendingOfficialEventSetEntity)

    @Query("DELETE FROM pending_official_event_sets WHERE sourceYear = :year")
    suspend fun deletePendingOfficialEventSet(year: Int)

    @Transaction
    suspend fun replaceYear(year: Int, records: List<HilalRecordEntity>) {
        deleteYear(year)
        upsertRecords(records)
    }
}

@Database(
    entities = [HilalRecordEntity::class, SourceArchiveEntity::class, UserEventEntity::class, ReminderEntity::class, PendingImportEntity::class, OfficialEventSetEntity::class, PendingOfficialEventSetEntity::class],
    version = 4,
    exportSchema = true,
)
abstract class HilalDatabase : RoomDatabase() {
    abstract fun hilalDao(): HilalDao

    companion object {
        /** Migration from the first internal schema; no user-facing release was made at version 1. */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `source_archives` (`hijriYear` INTEGER NOT NULL, `title` TEXT NOT NULL, `pageUrl` TEXT NOT NULL, `pdfUrl` TEXT NOT NULL, `sha256` TEXT NOT NULL, `referenceLocked` INTEGER NOT NULL, `importedAtEpochMillis` INTEGER NOT NULL, PRIMARY KEY(`hijriYear`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `pending_imports` (`id` TEXT NOT NULL, `createdAtEpochMillis` INTEGER NOT NULL, `sourceUrl` TEXT NOT NULL, `payloadJson` TEXT NOT NULL, `recordCount` INTEGER NOT NULL, `state` TEXT NOT NULL, PRIMARY KEY(`id`))")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `official_event_sets` (`sourceYear` INTEGER NOT NULL, `sourcePageUrl` TEXT NOT NULL, `sourcePdfUrl` TEXT NOT NULL, `sha256` TEXT NOT NULL, `payloadJson` TEXT NOT NULL, `acceptedAtEpochMillis` INTEGER NOT NULL, PRIMARY KEY(`sourceYear`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `pending_official_event_sets` (`sourceYear` INTEGER NOT NULL, `sourcePageUrl` TEXT NOT NULL, `sourcePdfUrl` TEXT NOT NULL, `sha256` TEXT NOT NULL, `payloadJson` TEXT NOT NULL, `status` TEXT NOT NULL, `errorMessage` TEXT NOT NULL, `discoveredAtEpochMillis` INTEGER NOT NULL, PRIMARY KEY(`sourceYear`))")
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `reminders` ADD COLUMN `eventDate` TEXT NOT NULL DEFAULT ''")
            }
        }
    }
}
