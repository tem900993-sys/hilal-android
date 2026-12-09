package org.hilalcalendar.app.calendar

import android.icu.util.Calendar
import android.icu.util.TimeZone
import android.icu.util.ULocale
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.hilalcalendar.core.CalendarMethod
import org.hilalcalendar.core.HijriMonthInfo
import org.hilalcalendar.core.HijriDateValue

object UmmAlQuraCalendar {
    fun fromGregorian(date: LocalDate, zoneId: String): HijriDateValue {
        val zone = TimeZone.getTimeZone(zoneId)
        val locale = ULocale.forLanguageTag("ar-SA-u-ca-islamic-umalqura")
        val calendar = Calendar.getInstance(zone, locale)
        calendar.timeInMillis = date.atStartOfDay(java.time.ZoneId.of(zoneId)).toInstant().toEpochMilli()
        return HijriDateValue(
            year = calendar.get(Calendar.YEAR),
            month = calendar.get(Calendar.MONTH) + 1,
            day = calendar.get(Calendar.DAY_OF_MONTH),
            method = CalendarMethod.UMM_AL_QURA,
            isEstimate = false,
            source = "Android ICU / أم القرى",
        )
    }

    fun toGregorian(year: Int, month: Int, day: Int, zoneId: String): LocalDate? = runCatching {
        require(year > 0 && month in 1..12 && day in 1..30)
        val zone = ZoneId.of(zoneId)
        val calendar = Calendar.getInstance(TimeZone.getTimeZone(zoneId), ULocale.forLanguageTag("ar-SA-u-ca-islamic-umalqura"))
        calendar.clear()
        calendar.set(Calendar.ERA, 0)
        calendar.set(Calendar.YEAR, year)
        calendar.set(Calendar.MONTH, month - 1)
        calendar.set(Calendar.DAY_OF_MONTH, day)
        val result = Instant.ofEpochMilli(calendar.timeInMillis).atZone(zone).toLocalDate()
        fromGregorian(result, zoneId).let { require(it.year == year && it.month == month && it.day == day) }
        result
    }.getOrNull()

    fun monthInfo(date: LocalDate, zoneId: String): HijriMonthInfo {
        val zone = ZoneId.of(zoneId)
        val calendar = Calendar.getInstance(TimeZone.getTimeZone(zoneId), ULocale.forLanguageTag("ar-SA-u-ca-islamic-umalqura"))
        calendar.timeInMillis = date.atStartOfDay(zone).toInstant().toEpochMilli()
        calendar.set(Calendar.DAY_OF_MONTH, 1)
        val startDate = Instant.ofEpochMilli(calendar.timeInMillis).atZone(zone).toLocalDate()
        return HijriMonthInfo(startDate, calendar.getActualMaximum(Calendar.DAY_OF_MONTH))
    }
}
