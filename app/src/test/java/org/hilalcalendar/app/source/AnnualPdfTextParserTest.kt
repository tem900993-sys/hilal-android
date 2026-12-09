package org.hilalcalendar.app.source

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnnualPdfTextParserTest {
    @Test
    fun mapsEachPrintedPageToItsHijriMonthAndSeparatesSections() {
        val pages = (1..12).associate { month ->
            val page = 5 + month * 2
            page to "أهم الوقائع التاريخية شهر $month\n الواقعة الأولى للشهر $month\n الواقعة الثانية للشهر $month\nمن أهم الحوادث الفلكية لهذا الشهر\n يدخل القمر للشهر $month"
        }

        val result = AnnualPdfTextParser.parse(
            hijriYear = 1447,
            pageTexts = pages,
            pageUrl = "https://www.sistani.org/arabic/archive/26930/",
            pdfUrl = "https://www.sistani.org/downloads/ahelleh1447hj.pdf",
            sha256 = "a".repeat(64),
        )

        assertEquals(12, result.months.size)
        result.months.forEachIndexed { index, month ->
            val expectedMonth = index + 1
            assertEquals(expectedMonth, month.monthNumber)
            assertEquals(5 + 2 * expectedMonth, month.printedPage)
            assertTrue(month.historicalText.contains("الواقعة الأولى للشهر $expectedMonth"))
            assertTrue(month.astronomicalText.contains("يدخل القمر للشهر $expectedMonth"))
            assertTrue(!month.historicalText.contains("يدخل القمر"))
        }
    }

    @Test
    fun rejectsMissingMonthlyPageInsteadOfCreatingPartialUpdate() {
        val pages = (1..12).associate { month ->
            val page = 5 + month * 2
            page to if (month == 7) "صفحة بلا عنوان الأقسام" else
                "أهم الوقائع التاريخية\n واقعة أولى\n واقعة ثانية\nمن أهم الحوادث الفلكية\n يدخل القمر"
        }
        var rejected = false
        try {
            AnnualPdfTextParser.parse(1447, pages, "https://www.sistani.org/arabic/archive/26930/", "https://www.sistani.org/downloads/ahelleh1447hj.pdf", "b".repeat(64))
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue("يجب رفض PDF الذي لا يحتوي قسمي أحد الشهور", rejected)
    }

    @Test
    fun parsesAllTwelveRealPdfBoxPagesFromOfficial1447Pdf() {
        val extracted = javaClass.classLoader!!.getResourceAsStream("annual-1447-pdfbox.txt")!!
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val pagePattern = Regex("=== PDF PAGE (\\d+) ===\\n([\\s\\S]*?)(?=\\n=== PDF PAGE |\\z)")
        val pages = pagePattern.findAll(extracted).associate { match ->
            match.groupValues[1].toInt() to match.groupValues[2]
        }

        val parsed = AnnualPdfTextParser.parse(
            1447,
            pages,
            "https://www.sistani.org/arabic/archive/26930/",
            "https://www.sistani.org/downloads/ahelleh1447hj.pdf",
            "e1a8f71b4c13e2e512f9b2e13975c7a8d6a3508d03ad148cf248e23608fd1735",
        )

        assertEquals(12, parsed.months.size)
        assertTrue(parsed.months.all { it.historicalText.count { char -> char == '•' } >= 2 })
        assertTrue(parsed.months.all { it.astronomicalText.contains("القمر") })
        assertTrue(parsed.months.first().astronomicalText.contains("2024"))
    }
}
