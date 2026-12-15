package org.hilalcalendar.core

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class CalendarEngineTest {
    @Test fun officialFileOverridesCalculationAndKeepsForecastLabel() {
        val record = HilalRecord(1448, 6, LocalDate.parse("2026-11-11"), sourceName = "مكتب السيد السيستاني")
        val value = CalendarEngine.fromReference(LocalDate.parse("2026-11-23"), listOf(record))
        assertNotNull(value)
        assertEquals(12, value!!.day)
        assertEquals(6, value.month)
        assertEquals(1448, value.year)
        assertTrue(value.isEstimate)
    }

    @Test fun referenceDoesNotInventDateBeforeFirstEntry() {
        val record = HilalRecord(1448, 6, LocalDate.parse("2026-11-11"))
        assertNull(CalendarEngine.fromReference(LocalDate.parse("2026-11-01"), listOf(record)))
    }

    @Test fun referenceDoesNotExtendPastItsCoveredHijriYear() {
        val lastMonth = HilalRecord(
            hijriYear = 1447,
            monthNumber = 12,
            predictedCrescentDate = LocalDate.parse("2026-05-17"),
            estimatedMonthStartDate = LocalDate.parse("2026-05-18"),
        )
        assertEquals(1447, CalendarEngine.fromReference(LocalDate.parse("2026-05-20"), listOf(lastMonth))?.year)
        assertNull(CalendarEngine.fromReference(LocalDate.parse("2026-11-25"), listOf(lastMonth)))
    }

    @Test fun civilCalendarProducesValidMonthAndDay() {
        val value = CalendarEngine.fromCivilTabular(LocalDate.parse("2026-11-23"))
        assertTrue(value.year in 1447..1449)
        assertTrue(value.month in 1..12)
        assertTrue(value.day in 1..30)
    }

    @Test fun civilHijriDateCanBeConvertedBackToGregorian() {
        val expected = LocalDate.parse("2026-11-23")
        val hijri = CalendarEngine.fromCivilTabular(expected)
        val actual = CalendarEngine.toCivilTabular(hijri.year, hijri.month, hijri.day)
        assertEquals(expected, actual)
    }

    @Test fun civilMonthInfoHasCorrectBoundariesAndLength() {
        val date = LocalDate.parse("2026-11-23")
        val current = CalendarEngine.fromCivilTabular(date)
        val info = CalendarEngine.civilMonthInfo(date)
        assertTrue(info.days in 29..30)
        val first = CalendarEngine.fromCivilTabular(info.startDate)
        val last = CalendarEngine.fromCivilTabular(info.startDate.plusDays((info.days - 1).toLong()))
        val following = CalendarEngine.fromCivilTabular(info.startDate.plusDays(info.days.toLong()))
        assertEquals(1, first.day)
        assertEquals(current.year, first.year)
        assertEquals(current.month, first.month)
        assertEquals(first.year, last.year)
        assertEquals(first.month, last.month)
        assertNotEquals(first.month, following.month)
    }

    @Test fun civilMonthInfoHandlesThirtyDayMonth() {
        val info = CalendarEngine.civilMonthInfo(LocalDate.parse("2026-01-19"))

        assertEquals(LocalDate.parse("2025-12-21"), info.startDate)
        assertEquals(30, info.days)
        assertEquals(1, CalendarEngine.fromCivilTabular(info.startDate.plusDays(30)).day)
    }

    @Test fun phaseIlluminationIsBounded() {
        val phase = CalendarEngine.lunarPhase(LocalDate.parse("2026-11-23"))
        assertTrue(phase.ageDays in 0.0..29.530588853)
        assertTrue(phase.illuminatedFraction in 0.0..1.0)
    }

    @Test fun protectedReferenceCannotBeOverwritten() {
        val original = listOf(HilalRecord(1448, 6, LocalDate.parse("2026-11-11"), sourceName = "official"))
        val incoming = listOf(HilalRecord(1448, 6, LocalDate.parse("2026-11-12"), sourceName = "new"))
        val result = applyMerge(original, incoming, MergePolicy.REPLACE, setOf(1448))
        assertNotNull(result.rejectedReason)
        assertEquals(original, result.records)
    }
}
