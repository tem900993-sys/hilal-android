package org.hilalcalendar.app.notifications

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.hilalcalendar.app.source.Official1447Seed

class AnnualEventDateParserTest {
    @Test
    fun parsesHijriOrdinalsFromHistoricalEntries() {
        assertEquals(10, AnnualEventDateParser.parseHijriDay("• العاشر من واقعة الطف واستشهاد الإمام"))
        assertEquals(23, AnnualEventDateParser.parseHijriDay("• الثالث والعشرون من الاعتداء الأثيم"))
        assertEquals(2, AnnualEventDateParser.parseHijriDay("• الثاني: ورود الإمام إلى كربلاء"))
        assertEquals(23, AnnualEventDateParser.parseHijriDay("• ليلة الثالث والعشرين: ليلة القدر"))
        assertEquals(17, AnnualEventDateParser.parseHijriDay("السابع عشر من ولادة النبي"))
        assertEquals(30, AnnualEventDateParser.parseHijriDay("• آخر الشهر: شهادة الإمام"))
        assertNull(AnnualEventDateParser.parseHijriDay("حدث بلا يوم محدد"))
    }

    @Test
    fun parsesExplicitGregorianDatesFromAstronomicalEntries() {
        assertEquals(LocalDate.of(2025, 7, 4), AnnualEventDateParser.parseGregorianDate("يدخل القمر يوم الجمعة (4/تموز/2025م) الساعة"))
        assertEquals(LocalDate.of(2025, 7, 4), AnnualEventDateParser.parseGregorianDate("يدخل القمر يوم الجمعة 4 تموز 2025، الساعة"))
        assertEquals(LocalDate.of(2026, 3, 7), AnnualEventDateParser.parseGregorianDate("يدخل القمر يوم السبت (7/آذار/2026م)"))
        assertNull(AnnualEventDateParser.parseGregorianDate("حدث فلكي بلا تاريخ"))
    }

    @Test
    fun parsesEveryAstronomicalDateInOfficial1447Seed() {
        val entries = Official1447Seed.data().months
            .flatMap { AnnualEventDateParser.splitEntries(it.astronomicalText) }
            .filter { it.startsWith("يدخل القمر") || it.startsWith("يخرج القمر") }
        assertEquals(26, entries.size)
        entries.forEach { entry ->
            assertNotNull("لم يُستخرج تاريخ من: $entry", AnnualEventDateParser.parseGregorianDate(entry))
        }
    }
}
