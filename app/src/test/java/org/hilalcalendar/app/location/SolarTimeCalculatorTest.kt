package org.hilalcalendar.app.location

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SolarTimeCalculatorTest {
    @Test
    fun everyIraqiGovernorateHasUsableCoordinatesAndBaghdadTimeZone() {
        assertEquals(19, IraqRegionCatalog.all.size)
        IraqRegionCatalog.all.forEach { region ->
            assertTrue("invalid latitude for ${region.code}", region.latitude in 29.0..38.0)
            assertTrue("invalid longitude for ${region.code}", region.longitude in 38.0..49.0)
            assertEquals("Asia/Baghdad", region.timeZoneId)
            assertNotNull("no sunset for ${region.code}", SolarTimeCalculator.sunset(LocalDate.of(2026, 6, 21), region))
        }
    }

    @Test
    fun sunsetAndForecastReminderAreLocationSpecific() {
        val date = LocalDate.of(2026, 6, 21)
        val baghdad = IraqRegionCatalog.resolve("IQ-BG")
        val basra = IraqRegionCatalog.resolve("IQ-BS")
        val baghdadSunset = SolarTimeCalculator.sunset(date, baghdad)!!
        val basraSunset = SolarTimeCalculator.sunset(date, basra)!!
        assertNotEquals(baghdadSunset.toInstant(), basraSunset.toInstant())
        assertNotEquals(
            RegionalReminderTimes.forecastAt(date, 1440, baghdad),
            RegionalReminderTimes.forecastAt(date, 1440, basra),
        )
        assertTrue(baghdadSunset.toLocalTime().isAfter(LocalTime.of(17, 0)))
        assertTrue(baghdadSunset.toLocalTime().isBefore(LocalTime.of(21, 0)))
    }

    @Test
    fun eventRemindersUseTheSelectedRegionZoneAndSupportedLeadDays() {
        val eventDate = LocalDate.of(2026, 12, 10)
        val region = IraqRegionCatalog.resolve("IQ-AR")
        val reminder = RegionalReminderTimes.eventAt(eventDate, 2, region)!!
        assertEquals(LocalDate.of(2026, 12, 8), reminder.atZone(ZoneId.of(region.timeZoneId)).toLocalDate())
        assertEquals(LocalTime.of(9, 0), reminder.atZone(ZoneId.of(region.timeZoneId)).toLocalTime())
        assertNull(RegionalReminderTimes.eventAt(eventDate, 3, region))
    }

    @Test
    fun invalidCoordinatesDoNotProduceSunset() {
        assertNull(SolarTimeCalculator.sunset(LocalDate.of(2026, 6, 21), 91.0, 44.0, ZoneId.of("Asia/Baghdad")))
    }
}
