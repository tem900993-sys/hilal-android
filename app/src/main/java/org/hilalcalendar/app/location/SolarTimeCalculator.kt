package org.hilalcalendar.app.location

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.tan

/** Approximate apparent sunset at a governorate center; this is not a crescent-visibility calculation. */
object SolarTimeCalculator {
    private const val OFFICIAL_ZENITH_DEGREES = 90.833

    fun sunset(date: LocalDate, region: IraqRegionOption): ZonedDateTime? =
        sunset(date, region.latitude, region.longitude, ZoneId.of(region.timeZoneId))

    fun sunset(date: LocalDate, latitude: Double, longitude: Double, zone: ZoneId): ZonedDateTime? {
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        val gamma = 2.0 * PI / date.lengthOfYear() * (date.dayOfYear - 1 + (18.0 - 12.0) / 24.0)
        val equationOfTimeMinutes = 229.18 * (
            0.000075 + 0.001868 * cos(gamma) - 0.032077 * sin(gamma) -
                0.014615 * cos(2 * gamma) - 0.040849 * sin(2 * gamma)
            )
        val declination =
            0.006918 - 0.399912 * cos(gamma) + 0.070257 * sin(gamma) -
                0.006758 * cos(2 * gamma) + 0.000907 * sin(2 * gamma) -
                0.002697 * cos(3 * gamma) + 0.00148 * sin(3 * gamma)
        val latitudeRadians = Math.toRadians(latitude)
        val cosHourAngle = (
            cos(Math.toRadians(OFFICIAL_ZENITH_DEGREES)) /
                (cos(latitudeRadians) * cos(declination)) - tan(latitudeRadians) * tan(declination)
            )
        if (cosHourAngle !in -1.0..1.0) return null
        val hourAngleDegrees = Math.toDegrees(acos(cosHourAngle))
        val solarNoonUtcMinutes = 720.0 - 4.0 * longitude - equationOfTimeMinutes
        val sunsetUtcMinutes = solarNoonUtcMinutes + 4.0 * hourAngleDegrees
        val secondsFromUtcMidnight = (sunsetUtcMinutes * 60.0).toLong()
        return Instant.ofEpochSecond(date.atStartOfDay(ZoneOffset.UTC).toEpochSecond() + secondsFromUtcMidnight)
            .atZone(zone)
    }
}
