package org.hilalcalendar.app.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IraqRegionCatalogTest {
    @Test
    fun listsOnlyIraqiGovernorates() {
        assertEquals(19, IraqRegionCatalog.all.size)
        assertTrue(IraqRegionCatalog.all.all { it.code.startsWith("IQ-") })
        assertEquals(IraqRegionCatalog.all.size, IraqRegionCatalog.all.map { it.code }.distinct().size)
    }

    @Test
    fun searchesGovernorateAndItsCitiesInArabic() {
        assertEquals("IQ-NA", IraqRegionCatalog.search("النجف").single().code)
        assertEquals("IQ-NA", IraqRegionCatalog.search("الكوفة").single().code)
        assertEquals("IQ-NI", IraqRegionCatalog.search("الموصل").single().code)
        assertEquals("IQ-AN", IraqRegionCatalog.search("الانبار").single().code)
        assertTrue(IraqRegionCatalog.search("مقاطعة خارج العراق").isEmpty())
    }
}
