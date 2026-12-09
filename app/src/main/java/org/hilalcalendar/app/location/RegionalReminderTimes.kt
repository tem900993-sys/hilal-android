package org.hilalcalendar.app.location

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

object RegionalReminderTimes {
    fun forecastAt(date: LocalDate, leadMinutes: Int, region: IraqRegionOption): Instant? =
        SolarTimeCalculator.sunset(date, region)?.toInstant()
            ?.minusSeconds(leadMinutes.coerceAtLeast(0) * 60L)

    fun eventAt(eventDate: LocalDate, leadDays: Int, region: IraqRegionOption): Instant? {
        if (leadDays !in 1..2) return null
        return eventDate.minusDays(leadDays.toLong())
            .atTime(LocalTime.of(9, 0))
            .atZone(ZoneId.of(region.timeZoneId))
            .toInstant()
    }
}
