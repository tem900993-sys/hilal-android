package org.hilalcalendar.app.data

import androidx.room.withTransaction
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import org.hilalcalendar.core.HilalRecord
import org.hilalcalendar.core.ImportParser
import org.hilalcalendar.core.MergePolicy
import org.hilalcalendar.core.applyMerge
import org.hilalcalendar.app.source.AnnualEventsCodec
import org.hilalcalendar.app.source.OfficialAnnualEvents

class HilalRepository(private val database: HilalDatabase) {
    private val dao = database.hilalDao()

    val records: Flow<List<HilalRecordEntity>> = dao.observeRecords()
    val archives: Flow<List<SourceArchiveEntity>> = dao.observeArchives()
    val events: Flow<List<UserEventEntity>> = dao.observeEvents()
    val reminders: Flow<List<ReminderEntity>> = dao.observeReminders()
    val pendingImports: Flow<List<PendingImportSummary>> = dao.observePendingImports()
    val officialEventSets: Flow<List<OfficialEventSetEntity>> = dao.observeOfficialEventSets()
    val pendingOfficialEventSets: Flow<List<PendingOfficialEventSetEntity>> = dao.observePendingOfficialEventSets()

    suspend fun allRecords(): List<HilalRecord> = dao.allRecords().map(HilalRecordEntity::toDomain)

    suspend fun initialize(
        records: List<HilalRecord>,
        archives: List<SourceArchiveEntity>,
        officialSeeds: List<OfficialAnnualEvents>,
    ) {
        database.withTransaction {
            if (dao.allRecords().isEmpty()) dao.upsertRecords(records.map(HilalRecord::toEntity))
            archives.forEach { seed ->
                val existing = dao.archive(seed.hijriYear)
                dao.upsertArchive(seed.copy(
                    referenceLocked = existing?.referenceLocked ?: seed.referenceLocked,
                    importedAtEpochMillis = existing?.importedAtEpochMillis ?: seed.importedAtEpochMillis,
                ))
            }
            val existingYears = dao.allOfficialEventSets().map { it.sourceYear }.toSet()
            officialSeeds.filterNot { it.hijriYear in existingYears }.forEach { officialSeed ->
                dao.upsertOfficialEventSet(officialSeed.toEntity())
            }
        }
    }

    suspend fun latestOfficialYear(): Int? = dao.allOfficialEventSets().maxOfOrNull { it.sourceYear }

    suspend fun enabledReminders(): List<ReminderEntity> = dao.enabledReminders()

    suspend fun allReminders(): List<ReminderEntity> = dao.allReminders()

    suspend fun saveReminder(reminder: ReminderEntity) = dao.upsertReminder(reminder)

    suspend fun deleteReminder(key: String) = dao.deleteReminder(key)

    suspend fun stageOfficialUpdate(payloadJson: String) {
        val payload = AnnualEventsCodec.decode(payloadJson)
        require(payload.sourcePageUrl.startsWith("https://www.sistani.org/arabic/archive/")) { "رابط أرشيف غير موثوق" }
        require(payload.sourcePdfUrl.startsWith("https://www.sistani.org/downloads/")) { "رابط PDF غير موثوق" }
        val latest = latestOfficialYear() ?: 0
        if (payload.hijriYear <= latest) return
        dao.upsertPendingOfficialEventSet(
            PendingOfficialEventSetEntity(
                sourceYear = payload.hijriYear,
                sourcePageUrl = payload.sourcePageUrl,
                sourcePdfUrl = payload.sourcePdfUrl,
                sha256 = payload.pdfSha256,
                payloadJson = payloadJson,
                status = "PENDING_REVIEW",
            ),
        )
    }

    suspend fun stageOfficialFailure(year: Int, pageUrl: String, pdfUrl: String, message: String) {
        if (year !in 1300..1600) return
        val existing = dao.pendingOfficialEventSet(year)
        if (existing?.status == "PENDING_REVIEW" && existing.payloadJson.isNotBlank()) return
        dao.upsertPendingOfficialEventSet(
            PendingOfficialEventSetEntity(
                sourceYear = year,
                sourcePageUrl = pageUrl,
                sourcePdfUrl = pdfUrl,
                status = "EXTRACTION_FAILED",
                errorMessage = message.take(800),
            ),
        )
    }

    suspend fun approveOfficialUpdate(year: Int): String? {
        val pending = dao.pendingOfficialEventSet(year) ?: return "التحديث الرسمي غير موجود في قائمة المراجعة"
        if (pending.status != "PENDING_REVIEW" || pending.payloadJson.isBlank()) return "لا يمكن اعتماد تحديث تعذر استخراجه؛ افتح PDF أو ارفض التنبيه"
        return runCatching {
            val payload = AnnualEventsCodec.decode(pending.payloadJson)
            require(payload.hijriYear == year) { "سنة البيانات لا تطابق سنة المراجعة" }
            require(payload.pdfSha256 == pending.sha256) { "بصمة PDF لا تطابق بيانات المراجعة" }
            database.withTransaction {
                val currentYear = dao.allOfficialEventSets().maxOfOrNull { it.sourceYear } ?: 0
                require(year > currentYear) { "هذا الإصدار ليس أحدث من الإصدار المعتمد" }
                dao.upsertOfficialEventSet(payload.toEntity())
                dao.deletePendingOfficialEventSet(year)
            }
        }.fold(onSuccess = { null }, onFailure = { it.message ?: "تعذر اعتماد بيانات المصدر" })
    }

    suspend fun rejectOfficialUpdate(year: Int) = dao.deletePendingOfficialEventSet(year)

    suspend fun compareIncoming(incoming: List<HilalRecord>) =
        org.hilalcalendar.core.compareRecords(allRecords(), incoming)

    suspend fun applyIncoming(incoming: List<HilalRecord>, policy: MergePolicy): String? {
        val before = allRecords()
        val years = incoming.map(HilalRecord::hijriYear).distinct()
        val locked = dao.lockedYears().toSet()
        val result = applyMerge(before, incoming, policy, locked)
        if (result.rejectedReason != null) return result.rejectedReason
        database.withTransaction {
            if (policy == MergePolicy.REPLACE) {
                for (year in years) dao.deleteYear(year)
            }
            dao.upsertRecords(incoming.map(HilalRecord::toEntity))
        }
        return null
    }

    suspend fun setReference(year: Int, locked: Boolean) {
        if (dao.recordsForYear(year).isEmpty()) return
        val known = allRecords().firstOrNull { it.hijriYear == year }
        val archive = dao.archive(year)
        dao.upsertArchive(
            SourceArchiveEntity(
                hijriYear = year,
                title = archive?.title ?: "مصدر سنة $year هـ — ${known?.sourceName ?: "استيراد محلي"}",
                pageUrl = archive?.pageUrl ?: known?.sourceUrl.orEmpty(),
                pdfUrl = archive?.pdfUrl.orEmpty(),
                sha256 = archive?.sha256.orEmpty(),
                referenceLocked = locked,
                importedAtEpochMillis = archive?.importedAtEpochMillis ?: System.currentTimeMillis(),
            ),
        )
        dao.setYearLocked(year, locked)
    }

    suspend fun stageRemote(sourceUrl: String, jsonPayload: String, records: List<HilalRecord>): String {
        val id = UUID.randomUUID().toString()
        dao.stageImport(
            PendingImportEntity(
                id = id,
                createdAtEpochMillis = System.currentTimeMillis(),
                sourceUrl = sourceUrl,
                payloadJson = jsonPayload,
                recordCount = records.size,
            ),
        )
        return id
    }

    suspend fun commitPending(id: String, policy: MergePolicy): String? {
        val pending = dao.pendingImport(id) ?: return "ملف المراجعة غير موجود"
        val incoming = ImportParser.parse(pending.payloadJson, "json")
        val rejection = applyIncoming(incoming, policy)
        if (rejection == null) dao.deletePendingImport(id)
        return rejection
    }

    suspend fun deletePending(id: String) = dao.deletePendingImport(id)

    suspend fun exportBackupJson(settings: AppSettings): String = database.withTransaction {
        LocalBackupCodec.encode(
            LocalBackupSnapshot(
                records = dao.allRecords(),
                archives = dao.allArchives(),
                events = dao.allEvents(),
                reminders = dao.allReminders(),
                officialEventSets = dao.allOfficialEventSets(),
                settings = LocalBackupSettings(
                    calendarMethod = settings.calendarMethod,
                    remindersEnabled = settings.remindersEnabled,
                    leadMinutes = settings.leadMinutes,
                    theme = settings.theme,
                    regionCode = settings.regionCode,
                    onboardingCompleted = settings.onboardingCompleted,
                ),
            ),
        )
    }

    suspend fun restoreBackup(snapshot: LocalBackupSnapshot) {
        database.withTransaction {
            dao.deleteAllRecords()
            dao.deleteAllArchives()
            dao.deleteAllEvents()
            dao.deleteAllReminders()
            dao.deleteAllOfficialEventSets()
            dao.upsertRecords(snapshot.records)
            dao.upsertArchives(snapshot.archives)
            dao.upsertEvents(snapshot.events)
            dao.upsertReminders(snapshot.reminders)
            dao.upsertOfficialEventSets(snapshot.officialEventSets)
        }
    }

    private fun OfficialAnnualEvents.toEntity() = OfficialEventSetEntity(
        sourceYear = hijriYear,
        sourcePageUrl = sourcePageUrl,
        sourcePdfUrl = sourcePdfUrl,
        sha256 = pdfSha256,
        payloadJson = AnnualEventsCodec.encode(this),
    )
}
