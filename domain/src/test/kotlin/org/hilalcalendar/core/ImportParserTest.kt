package org.hilalcalendar.core

import org.junit.Assert.*
import org.junit.Test

class ImportParserTest {
    @Test fun parsesJsonAndAppliesDefaults() {
        val records = ImportParser.parse("""{"records":[{"hijriYear":1448,"monthNumber":6,"predictedCrescentDate":"2026-11-11"}]}""", "json")
        assertEquals(1, records.size)
        assertEquals("النجف الأشرف", records.single().city)
    }

    @Test fun parsesQuotedCsvCell() {
        val csv = "hijriYear,monthNumber,predictedCrescentDate,city\n1448,6,2026-11-11,\"النجف، الأشرف\"\n"
        assertEquals("النجف، الأشرف", ImportParser.parse(csv, "csv").single().city)
    }

    @Test fun parsesXmlAndBlocksDoctype() {
        val xml = """<calendar><event hijriYear="1448" monthNumber="6" predictedCrescentDate="2026-11-11"/></calendar>"""
        assertEquals(1448, ImportParser.parse(xml, "xml").single().hijriYear)
        val malicious = """<!DOCTYPE x [<!ENTITY ext SYSTEM "file:///etc/passwd">]><calendar><event hijriYear="1448" monthNumber="6" predictedCrescentDate="2026-11-11"/></calendar>"""
        assertThrows(IllegalArgumentException::class.java) { ImportParser.parse(malicious, "xml") }
    }

    @Test fun rejectsDuplicateYearMonth() {
        val json = """{"records":[{"hijriYear":1448,"monthNumber":6,"predictedCrescentDate":"2026-11-11"},{"hijriYear":1448,"monthNumber":6,"predictedCrescentDate":"2026-11-12"}]}"""
        assertThrows(IllegalArgumentException::class.java) { ImportParser.parse(json, "json") }
    }

    @Test fun rejectsNonHttpsSourceLinks() {
        val json = """{"events":[{"hijriYear":1448,"monthNumber":6,"predictedCrescentDate":"2026-11-11","sourceUrl":"http://example.com/data.json"}]}"""
        assertThrows(IllegalArgumentException::class.java) { ImportParser.parse(json, "json") }
    }
}
