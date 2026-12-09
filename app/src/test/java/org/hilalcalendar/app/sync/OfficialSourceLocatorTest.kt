package org.hilalcalendar.app.sync

import java.net.URL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfficialSourceLocatorTest {
    @Test
    fun findsNewestOfficialArchiveAndMatchingPdf() {
        val homepage = """
            <a href="/arabic/archive/26930/">مواقيت الأهلة لعام 1447 هـ</a>
            <a href="/arabic/archive/26961/">مواقيت الأهلة لعام ١٤٤٨ هـ</a>
        """.trimIndent()
        val archive = OfficialSourceLocator.latestArchive(homepage)
        assertNotNull(archive)
        assertEquals(1448, archive!!.year)
        assertEquals("https://www.sistani.org/arabic/archive/26961/", archive.pageUrl)

        val pdf = OfficialSourceLocator.pdfUrl(
            1448,
            archive.pageUrl,
            "<a href=\"/downloads/ahelleh1448hj.pdf\">تنزيل PDF</a>",
        )
        assertEquals("https://www.sistani.org/downloads/ahelleh1448hj.pdf", pdf)
    }

    @Test
    fun rejectsLookalikeHostsAndMismatchedYearFiles() {
        assertFalse(OfficialSourceLocator.isOfficialPdfUrl(URL("https://www.sistani.org.evil.test/downloads/ahelleh1448hj.pdf"), 1448))
        assertFalse(OfficialSourceLocator.isOfficialPdfUrl(URL("http://www.sistani.org/downloads/ahelleh1448hj.pdf"), 1448))
        assertFalse(OfficialSourceLocator.isOfficialPdfUrl(URL("https://www.sistani.org/downloads/ahelleh1447hj.pdf"), 1448))
        assertNull(OfficialSourceLocator.pdfUrl(
            1448,
            "https://www.sistani.org/arabic/archive/26961/",
            "<a href=\"https://example.com/ahelleh1448hj.pdf\">PDF</a>",
        ))
        assertTrue(OfficialSourceLocator.isOfficialArchiveUrl(URL("https://www.sistani.org/arabic/archive/26930/")))
    }
}
