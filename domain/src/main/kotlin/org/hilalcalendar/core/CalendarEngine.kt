package org.hilalcalendar.core

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.cos
import kotlin.math.floor

object CalendarEngine {
    private const val SYNODIC_MONTH_DAYS = 29.530588853
    private val knownNewMoon = Instant.parse("2000-01-06T18:14:00Z")

    /** Resolve from a verified user-selected year file first; file values are explicitly forecasts. */
    fun fromReference(date: LocalDate, records: List<HilalRecord>): HijriDateValue? {
        val record = records
            .filter { it.estimatedMonthStartDate <= date }
            .maxByOrNull { it.estimatedMonthStartDate }
            ?: return null
        val day = (date.toEpochDay() - record.estimatedMonthStartDate.toEpochDay() + 1).toInt()
        if (day !in 1..30) return null
        return HijriDateValue(
            year = record.hijriYear,
            month = record.monthNumber,
            day = day,
            method = CalendarMethod.VERIFIED_FILE,
            isEstimate = true,
            source = record.sourceName,
        )
    }

    /** Standard tabular Islamic calendar conversion; not an observation-based calendar. */
    fun fromCivilTabular(gregorian: LocalDate): HijriDateValue {
        val jd = gregorian.toEpochDay() + 2440588L
        val year = floor((30.0 * (jd - 1948440L) + 10646.0) / 10631.0).toInt().coerceAtLeast(1)
        var month = 1
        while (month < 12 && tabularMonthStart(year, month + 1) <= jd) month++
        val day = (jd - tabularMonthStart(year, month) + 1).toInt().coerceIn(1, 30)
        return HijriDateValue(year, month, day, CalendarMethod.CIVIL_TABULAR, isEstimate = true)
    }

    /** Inverse of [fromCivilTabular], for all-day dates; this is not an observation-based calendar. */
    fun toCivilTabular(year: Int, month: Int, day: Int): LocalDate {
        require(year >= 1 && month in 1..12 && day in 1..30)
        val julianDay = tabularMonthStart(year, month) + day - 1L
        val result = LocalDate.ofEpochDay(julianDay - 2440588L)
        require(fromCivilTabular(result).let { it.year == year && it.month == month && it.day == day })
        return result
    }

    /** Start and inclusive length of the arithmetic civil Hijri month containing [date]. */
    fun civilMonthInfo(date: LocalDate): HijriMonthInfo {
        val current = fromCivilTabular(date)
        val firstDay = date.minusDays((current.day - 1).toLong())
        val length = (1..30).first { day ->
            val candidate = fromCivilTabular(firstDay.plusDays((day - 1).toLong()))
            candidate.year != current.year || candidate.month != current.month
        } - 1
        return HijriMonthInfo(firstDay, length)
    }

    private fun tabularMonthStart(year: Int, month: Int): Long {
        val monthsBefore = (month - 1).toLong()
        return 1948440L + 354L * (year - 1) + Math.floorDiv(3L + 11L * year, 30L) +
            29L * monthsBefore + Math.floorDiv(month.toLong(), 2L)
    }

    /** Mean synodic phase only; this is not a crescent-visibility or religious ruling algorithm. */
    fun lunarPhase(date: LocalDate, zoneOffset: ZoneOffset = ZoneOffset.UTC): LunarPhase {
        val instant = date.atTime(12, 0).toInstant(zoneOffset)
        val days = Duration.between(knownNewMoon, instant).toMillis() / 86_400_000.0
        val age = ((days % SYNODIC_MONTH_DAYS) + SYNODIC_MONTH_DAYS) % SYNODIC_MONTH_DAYS
        val illumination = (1.0 - cos(2.0 * Math.PI * age / SYNODIC_MONTH_DAYS)) / 2.0
        return LunarPhase(ageDays = age, illuminatedFraction = illumination)
    }
}

data class HijriMonthInfo(val startDate: LocalDate, val days: Int)

data class LunarPhase(val ageDays: Double, val illuminatedFraction: Double) {
    val phaseName: String
        get() = when {
            ageDays < 1.8 || ageDays > 27.7 -> "محاق تقريبي"
            ageDays < 6.5 -> "هلال متزايد"
            ageDays < 8.8 -> "تربيع أول تقريبي"
            ageDays < 13.5 -> "أحدب متزايد"
            ageDays < 16.2 -> "بدر تقريبي"
            ageDays < 21.5 -> "أحدب متناقص"
            ageDays < 23.8 -> "تربيع أخير تقريبي"
            else -> "هلال متناقص"
        }
}

fun compareRecords(previous: List<HilalRecord>, incoming: List<HilalRecord>): ImportPreview {
    val old = previous.associateBy { it.key }
    val next = incoming.associateBy { it.key }
    return ImportPreview(
        records = incoming,
        errors = emptyList(),
        added = next.keys.count { it !in old },
        changed = next.keys.count { key -> old[key]?.let { it != next[key] } == true },
        removed = old.keys.count { it !in next },
    )
}

fun applyMerge(
    previous: List<HilalRecord>,
    incoming: List<HilalRecord>,
    policy: MergePolicy,
    protectedYears: Set<Int>,
): AppliedImport {
    val touchedProtected = incoming.any { it.hijriYear in protectedYears }
    if (touchedProtected) return AppliedImport(previous, "السنة مرجعية ومحمية من الاستبدال")
    if (policy == MergePolicy.REJECT && previous.isNotEmpty()) {
        return AppliedImport(previous, "سياسة الملف الحالية ترفض الدمج")
    }
    val merged = when (policy) {
        MergePolicy.REPLACE -> incoming.associateBy { it.key }
        MergePolicy.SMART_MERGE -> (previous + incoming).associateBy { it.key }
        MergePolicy.REJECT -> incoming.associateBy { it.key }
    }
    return AppliedImport(merged.values.sortedWith(compareBy(HilalRecord::hijriYear, HilalRecord::monthNumber)))
}
