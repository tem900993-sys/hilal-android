package org.hilalcalendar.app.location

import java.util.Locale

data class IraqRegionOption(
    val code: String,
    val governorate: String,
    val center: String,
    val aliases: List<String> = emptyList(),
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val timeZoneId: String = "Asia/Baghdad",
) {
    val label: String get() = "$governorate — $center"
    private val searchText: String get() = (listOf(code, governorate, center, "العراق", "محافظة") + aliases).joinToString(" ")
    internal fun matches(query: String): Boolean = normalizeArabic(searchText).contains(normalizeArabic(query))
}

object IraqRegionCatalog {
    // Center-city coordinates are from the SimpleMaps Iraq Cities dataset (MIT license):
    // https://simplemaps.com/data/iq-cities
    val all: List<IraqRegionOption> = listOf(
        IraqRegionOption("IQ-BG", "بغداد", "بغداد", listOf("الرصافة", "الكرخ", "الأعظمية", "الكاظمية", "مدينة الصدر", "أبو غريب", "المدائن", "الطارمية"), 33.3153, 44.3661),
        IraqRegionOption("IQ-BS", "البصرة", "البصرة", listOf("الزبير", "الفاو", "القرنة", "شط العرب", "أم قصر", "سفوان"), 30.5150, 47.8100),
        IraqRegionOption("IQ-NI", "نينوى", "الموصل", listOf("سنجار", "تلعفر", "الحمدانية", "القيارة", "مخمور"), 36.3667, 43.1167),
        IraqRegionOption("IQ-AR", "أربيل", "أربيل", listOf("هەولێر", "شقلاوة", "سوران", "كويسنجق", "رواندوز"), 36.1911, 44.0094),
        IraqRegionOption("IQ-SU", "السليمانية", "السليمانية", listOf("جمجمال", "رانية", "قلعة دزة", "دوكان"), 35.5500, 45.4333),
        IraqRegionOption("IQ-DA", "دهوك", "دهوك", listOf("زاخو", "العمادية", "عقرة"), 36.8500, 42.9833),
        IraqRegionOption("IQ-KI", "كركوك", "كركوك", listOf("الحويجة", "داقوق", "الدبس"), 35.4667, 44.4000),
        IraqRegionOption("IQ-SD", "صلاح الدين", "تكريت", listOf("سامراء", "بيجي", "بلد", "الدور", "الشرقاط"), 34.6000, 43.6833),
        IraqRegionOption("IQ-DI", "ديالى", "بعقوبة", listOf("خانقين", "المقدادية", "بلدروز", "الخالص"), 33.7447, 44.6436),
        IraqRegionOption("IQ-AN", "الأنبار", "الرمادي", listOf("الفلوجة", "هيت", "القائم", "عانة", "الرطبة"), 33.4258, 43.2992),
        IraqRegionOption("IQ-BB", "بابل", "الحلة", listOf("المسيب", "المحاويل", "الإسكندرية", "الهاشمية"), 32.4833, 44.4333),
        IraqRegionOption("IQ-KA", "كربلاء", "كربلاء", listOf("الهندية", "عين التمر"), 32.6167, 44.0333),
        IraqRegionOption("IQ-NA", "النجف", "النجف", listOf("الكوفة", "المناذرة", "المشخاب"), 32.0290, 44.3396),
        IraqRegionOption("IQ-QA", "القادسية", "الديوانية", listOf("الشامية", "عفك", "الحمزة"), 31.9892, 44.9247),
        IraqRegionOption("IQ-MU", "المثنى", "السماوة", listOf("الرميثة", "الخضر"), 31.3320, 45.2944),
        IraqRegionOption("IQ-DQ", "ذي قار", "الناصرية", listOf("الشطرة", "سوق الشيوخ", "الرفاعي", "الجبايش"), 31.0439, 46.2575),
        IraqRegionOption("IQ-MA", "ميسان", "العمارة", listOf("المجر الكبير", "الكحلاء", "علي الغربي"), 31.8333, 47.1500),
        IraqRegionOption("IQ-WA", "واسط", "الكوت", listOf("العزيزية", "النعمانية", "بدرة", "الحي", "الصويرة"), 32.5128, 45.8182),
        IraqRegionOption("IQ-HL", "حلبجة", "حلبجة", emptyList(), 35.1833, 45.9833),
    )

    val defaultRegion: IraqRegionOption get() = find("IQ-BG")!!
    fun resolve(code: String): IraqRegionOption = find(code) ?: defaultRegion
    fun find(code: String): IraqRegionOption? = all.firstOrNull { it.code == code }

    fun search(query: String): List<IraqRegionOption> {
        val normalized = query.trim()
        return if (normalized.isEmpty()) all else all.filter { it.matches(normalized) }
    }
}

private fun normalizeArabic(value: String): String = value.lowercase(Locale.ROOT)
    .replace(Regex("[\\u064B-\\u065F\\u0670\\u0640]"), "")
    .replace('أ', 'ا')
    .replace('إ', 'ا')
    .replace('آ', 'ا')
    .replace('ى', 'ي')
    .replace('ة', 'ه')
