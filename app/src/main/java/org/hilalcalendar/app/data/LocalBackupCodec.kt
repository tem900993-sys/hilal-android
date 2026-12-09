package org.hilalcalendar.app.data

import java.time.LocalDate
import org.hilalcalendar.app.location.IraqRegionCatalog
import org.hilalcalendar.app.source.AnnualEventsCodec
import org.json.JSONArray
import org.json.JSONObject

/** A portable local snapshot; it deliberately excludes unapproved/staged network imports. */
data class LocalBackupSettings(
    val calendarMethod: String,
    val remindersEnabled: Boolean,
    val leadMinutes: Int,
    val theme: String,
    val regionCode: String,
    val onboardingCompleted: Boolean,
)

data class LocalBackupSummary(
    val recordCount: Int,
    val archiveCount: Int,
    val personalEventCount: Int,
    val reminderCount: Int,
    val officialYearCount: Int,
    val regionCode: String,
    val calendarMethod: String,
)

data class LocalBackupSnapshot(
    val records: List<HilalRecordEntity>,
    val archives: List<SourceArchiveEntity>,
    val events: List<UserEventEntity>,
    val reminders: List<ReminderEntity>,
    val officialEventSets: List<OfficialEventSetEntity>,
    val settings: LocalBackupSettings,
) {
    val summary: LocalBackupSummary get() = LocalBackupSummary(
        recordCount = records.size,
        archiveCount = archives.size,
        personalEventCount = events.size,
        reminderCount = reminders.count { it.enabled },
        officialYearCount = officialEventSets.size,
        regionCode = settings.regionCode,
        calendarMethod = settings.calendarMethod,
    )
}

object LocalBackupCodec {
    const val MAX_BACKUP_CHARACTERS = 15_000_000

    fun encode(snapshot: LocalBackupSnapshot): String {
        val records = JSONArray().apply {
            snapshot.records.forEach { row ->
                put(JSONObject()
                    .put("recordKey", row.recordKey)
                    .put("hijriYear", row.hijriYear)
                    .put("monthNumber", row.monthNumber)
                    .put("predictedCrescentDate", row.predictedCrescentDate)
                    .put("estimatedMonthStartDate", row.estimatedMonthStartDate)
                    .put("city", row.city)
                    .put("sourceName", row.sourceName)
                    .put("sourceUrl", row.sourceUrl)
                    .put("note", row.note)
                    .put("importedAtEpochMillis", row.importedAtEpochMillis))
            }
        }
        val archives = JSONArray().apply {
            snapshot.archives.forEach { row ->
                put(JSONObject()
                    .put("hijriYear", row.hijriYear)
                    .put("title", row.title)
                    .put("pageUrl", row.pageUrl)
                    .put("pdfUrl", row.pdfUrl)
                    .put("sha256", row.sha256)
                    .put("referenceLocked", row.referenceLocked)
                    .put("importedAtEpochMillis", row.importedAtEpochMillis))
            }
        }
        val events = JSONArray().apply {
            snapshot.events.forEach { row ->
                put(JSONObject()
                    .put("id", row.id)
                    .put("title", row.title)
                    .put("description", row.description)
                    .put("eventDate", row.eventDate)
                    .put("isSeasonal", row.isSeasonal))
            }
        }
        val reminders = JSONArray().apply {
            snapshot.reminders.forEach { row ->
                put(JSONObject()
                    .put("reminderKey", row.reminderKey)
                    .put("eventKey", row.eventKey)
                    .put("eventTitle", row.eventTitle)
                    .put("triggerAtEpochMillis", row.triggerAtEpochMillis)
                    .put("leadMinutes", row.leadMinutes)
                    .put("eventDate", row.eventDate)
                    .put("enabled", row.enabled))
            }
        }
        val official = JSONArray().apply {
            snapshot.officialEventSets.forEach { row ->
                put(JSONObject()
                    .put("sourceYear", row.sourceYear)
                    .put("sourcePageUrl", row.sourcePageUrl)
                    .put("sourcePdfUrl", row.sourcePdfUrl)
                    .put("sha256", row.sha256)
                    .put("payloadJson", row.payloadJson)
                    .put("acceptedAtEpochMillis", row.acceptedAtEpochMillis))
            }
        }
        val settings = snapshot.settings
        return JSONObject()
            .put("schemaVersion", 2)
            .put("exportedAt", java.time.Instant.now().toString())
            .put("records", records)
            .put("archives", archives)
            .put("events", events)
            .put("reminders", reminders)
            .put("officialEventSets", official)
            .put("settings", JSONObject()
                .put("calendarMethod", settings.calendarMethod)
                .put("remindersEnabled", settings.remindersEnabled)
                .put("leadMinutes", settings.leadMinutes)
                .put("theme", settings.theme)
                .put("regionCode", settings.regionCode)
                .put("onboardingCompleted", settings.onboardingCompleted))
            .toString(2)
    }

    fun decode(json: String): LocalBackupSnapshot {
        require(json.length <= MAX_BACKUP_CHARACTERS) { "ملف النسخة الاحتياطية أكبر من الحد المسموح" }
        val root = JSONObject(json)
        require(root.optInt("schemaVersion") == 2) { "صيغة النسخة الاحتياطية غير مدعومة" }
        val records = root.getJSONArray("records").readRows(5000) { item ->
            val year = item.getInt("hijriYear")
            val month = item.getInt("monthNumber")
            require(year in 1300..1600 && month in 1..12) { "سنة أو شهر هجري غير صالح في النسخة" }
            val predicted = item.getString("predictedCrescentDate")
            val start = item.getString("estimatedMonthStartDate")
            LocalDate.parse(predicted)
            LocalDate.parse(start)
            HilalRecordEntity(
                recordKey = item.getString("recordKey").bounded("مفتاح السجل", 120),
                hijriYear = year,
                monthNumber = month,
                predictedCrescentDate = predicted,
                estimatedMonthStartDate = start,
                city = item.getString("city").bounded("اسم المدينة", 200),
                sourceName = item.getString("sourceName").bounded("اسم المصدر", 300),
                sourceUrl = item.getString("sourceUrl").bounded("رابط المصدر", 2048),
                note = item.getString("note").bounded("الملاحظة", 2000),
                importedAtEpochMillis = item.optLong("importedAtEpochMillis", 0L),
            )
        }.also { rows -> require(rows.map { it.recordKey }.toSet().size == rows.size) { "مفاتيح سجلات المواقيت مكررة" } }
        val archives = root.getJSONArray("archives").readRows(500) { item ->
            val year = item.getInt("hijriYear")
            require(year in 1300..1600) { "سنة أرشيف غير صالحة" }
            SourceArchiveEntity(
                hijriYear = year,
                title = item.getString("title").bounded("عنوان الأرشيف", 300),
                pageUrl = item.getString("pageUrl").bounded("رابط صفحة المصدر", 2048),
                pdfUrl = item.getString("pdfUrl").bounded("رابط PDF", 2048),
                sha256 = item.getString("sha256").bounded("بصمة المصدر", 128),
                referenceLocked = item.optBoolean("referenceLocked", false),
                importedAtEpochMillis = item.optLong("importedAtEpochMillis", 0L),
            )
        }.also { rows -> require(rows.map { it.hijriYear }.toSet().size == rows.size) { "سنوات الأرشيف مكررة" } }
        val events = root.getJSONArray("events").readRows(2000) { item ->
            val date = item.getString("eventDate")
            LocalDate.parse(date)
            val title = item.getString("title").bounded("عنوان الحدث", 300)
            require(title.isNotBlank()) { "يوجد حدث بلا عنوان" }
            UserEventEntity(
                id = item.getLong("id").also { require(it >= 0) { "معرّف حدث غير صالح" } },
                title = title,
                description = item.optString("description").bounded("وصف الحدث", 4000),
                eventDate = date,
                isSeasonal = item.optBoolean("isSeasonal", false),
            )
        }.also { rows -> require(rows.map { it.id }.toSet().size == rows.size) { "معرّفات الأحداث مكررة" } }
        val reminders = root.getJSONArray("reminders").readRows(5000) { item ->
            val eventDate = item.optString("eventDate")
            if (eventDate.isNotBlank()) LocalDate.parse(eventDate)
            ReminderEntity(
                reminderKey = item.getString("reminderKey").bounded("مفتاح التذكير", 300),
                eventKey = item.getString("eventKey").bounded("مفتاح الحدث", 300),
                eventTitle = item.getString("eventTitle").bounded("عنوان التذكير", 500),
                triggerAtEpochMillis = item.getLong("triggerAtEpochMillis"),
                leadMinutes = item.getInt("leadMinutes").coerceAtLeast(0),
                eventDate = eventDate,
                enabled = item.optBoolean("enabled", true),
            )
        }.also { rows -> require(rows.map { it.reminderKey }.toSet().size == rows.size) { "مفاتيح التذكيرات مكررة" } }
        val official = root.getJSONArray("officialEventSets").readRows(30) { item ->
            val year = item.getInt("sourceYear")
            val digest = item.getString("sha256")
            val payload = item.getString("payloadJson")
            val verified = AnnualEventsCodec.decode(payload)
            require(verified.hijriYear == year && verified.pdfSha256 == digest) { "بيانات PDF الرسمية لا تطابق بصمتها أو سنتها" }
            val pageUrl = item.getString("sourcePageUrl").bounded("رابط الصفحة الرسمية", 2048)
            val pdfUrl = item.getString("sourcePdfUrl").bounded("رابط PDF الرسمي", 2048)
            val page = java.net.URI(pageUrl)
            val pdf = java.net.URI(pdfUrl)
            require(page.scheme == "https" && page.host == "www.sistani.org" && page.path.startsWith("/arabic/archive/")) { "رابط صفحة الإصدار الرسمي غير موثوق" }
            require(pdf.scheme == "https" && pdf.host == "www.sistani.org" && pdf.path.startsWith("/downloads/") &&
                Regex("^ahelleh${year}h?j\\.pdf$", RegexOption.IGNORE_CASE).matches(pdf.path.substringAfterLast('/'))) { "رابط PDF الرسمي لا يطابق السنة" }
            require(verified.sourcePageUrl == pageUrl && verified.sourcePdfUrl == pdfUrl) { "روابط الإصدار لا تطابق محتوى النسخة الرسمية" }
            require(digest.matches(Regex("[0-9a-fA-F]{64}"))) { "بصمة PDF غير صالحة" }
            OfficialEventSetEntity(
                sourceYear = year,
                sourcePageUrl = pageUrl,
                sourcePdfUrl = pdfUrl,
                sha256 = digest.bounded("بصمة PDF", 128),
                payloadJson = payload,
                acceptedAtEpochMillis = item.optLong("acceptedAtEpochMillis", 0L),
            )
        }.also { rows -> require(rows.map { it.sourceYear }.toSet().size == rows.size) { "سنوات إصدارات PDF مكررة" } }
        val settingsObject = root.getJSONObject("settings")
        val method = settingsObject.getString("calendarMethod")
        require(method in setOf("UMM_AL_QURA", "VERIFIED_FILE", "CIVIL_TABULAR")) { "طريقة تقويم غير مدعومة في النسخة" }
        val theme = settingsObject.getString("theme")
        require(theme in setOf("SYSTEM", "LIGHT", "DARK")) { "مظهر غير مدعوم في النسخة" }
        val regionCode = settingsObject.optString("regionCode")
        require(regionCode.isBlank() || IraqRegionCatalog.find(regionCode) != null) { "المحافظة في النسخة ليست ضمن محافظات العراق" }
        val settings = LocalBackupSettings(
            calendarMethod = method,
            remindersEnabled = settingsObject.optBoolean("remindersEnabled", false),
            leadMinutes = settingsObject.optInt("leadMinutes", 1440).coerceIn(0, 60 * 24 * 30),
            theme = theme,
            regionCode = regionCode,
            onboardingCompleted = settingsObject.optBoolean("onboardingCompleted", true),
        )
        return LocalBackupSnapshot(records, archives, events, reminders, official, settings)
    }

    private inline fun <T> JSONArray.readRows(maximum: Int, decode: (JSONObject) -> T): List<T> {
        require(length() <= maximum) { "عدد السجلات في النسخة يتجاوز الحد المسموح" }
        return buildList { for (index in 0 until length()) add(decode(getJSONObject(index))) }
    }

    private fun String.bounded(label: String, maximum: Int): String {
        require(length <= maximum) { "$label أطول من الحد المسموح" }
        return this
    }
}
