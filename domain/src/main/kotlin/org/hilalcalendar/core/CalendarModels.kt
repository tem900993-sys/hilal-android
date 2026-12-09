package org.hilalcalendar.core

import java.time.LocalDate

val HIJRI_MONTHS_AR = listOf(
    "المحرّم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
    "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة",
)

data class HilalRecord(
    val hijriYear: Int,
    val monthNumber: Int,
    val predictedCrescentDate: LocalDate,
    val estimatedMonthStartDate: LocalDate = predictedCrescentDate.plusDays(1),
    val city: String = "النجف الأشرف",
    val sourceName: String = "",
    val sourceUrl: String = "",
    val note: String = "توقع فلكي؛ لا يثبت بداية الشهر شرعاً",
) {
    val monthName: String get() = HIJRI_MONTHS_AR.getOrElse(monthNumber - 1) { "شهر $monthNumber" }
    val key: String get() = "$hijriYear-$monthNumber"
}

enum class CalendarMethod(val label: String) {
    VERIFIED_FILE("ملف مرجعي"),
    UMM_AL_QURA("أم القرى"),
    ASTRONOMICAL_ESTIMATE("مؤشر فلكي تقريبي"),
    CIVIL_TABULAR("الحساب المدني"),
}

data class HijriDateValue(
    val year: Int,
    val month: Int,
    val day: Int,
    val method: CalendarMethod,
    val isEstimate: Boolean,
    val source: String? = null,
) {
    val monthName: String get() = HIJRI_MONTHS_AR.getOrElse(month - 1) { "شهر $month" }
}

data class ImportPreview(
    val records: List<HilalRecord>,
    val errors: List<String>,
    val added: Int,
    val changed: Int,
    val removed: Int,
)

enum class MergePolicy { REPLACE, SMART_MERGE, REJECT }

data class AppliedImport(
    val records: List<HilalRecord>,
    val rejectedReason: String? = null,
)
