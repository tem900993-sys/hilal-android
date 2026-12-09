package org.hilalcalendar.app.source

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.io.FileInputStream
import org.json.JSONArray
import org.json.JSONObject

/** Data extracted from one official annual PDF. This payload is never applied without explicit approval. */
data class OfficialAnnualEvents(
    val hijriYear: Int,
    val sourcePageUrl: String,
    val sourcePdfUrl: String,
    val pdfSha256: String,
    val months: List<OfficialMonthEvents>,
)

data class OfficialMonthEvents(
    val monthNumber: Int,
    val printedPage: Int,
    val historicalText: String,
    val astronomicalText: String,
)

object AnnualEventsCodec {
    fun encode(value: OfficialAnnualEvents): String {
        val months = JSONArray()
        value.months.sortedBy { it.monthNumber }.forEach { month ->
            months.put(JSONObject()
                .put("monthNumber", month.monthNumber)
                .put("printedPage", month.printedPage)
                .put("historicalText", month.historicalText)
                .put("astronomicalText", month.astronomicalText))
        }
        return JSONObject()
            .put("schemaVersion", 1)
            .put("hijriYear", value.hijriYear)
            .put("sourcePageUrl", value.sourcePageUrl)
            .put("sourcePdfUrl", value.sourcePdfUrl)
            .put("pdfSha256", value.pdfSha256)
            .put("months", months)
            .toString()
    }

    fun decode(json: String): OfficialAnnualEvents {
        val root = JSONObject(json)
        require(root.optInt("schemaVersion") == 1) { "نسخة بيانات الأحداث الرسمية غير مدعومة" }
        val monthArray = root.getJSONArray("months")
        val months = buildList {
            for (index in 0 until monthArray.length()) {
                val item = monthArray.getJSONObject(index)
                add(OfficialMonthEvents(
                    monthNumber = item.getInt("monthNumber"),
                    printedPage = item.getInt("printedPage"),
                    historicalText = item.getString("historicalText"),
                    astronomicalText = item.getString("astronomicalText"),
                ))
            }
        }
        val result = OfficialAnnualEvents(
            hijriYear = root.getInt("hijriYear"),
            sourcePageUrl = root.getString("sourcePageUrl"),
            sourcePdfUrl = root.getString("sourcePdfUrl"),
            pdfSha256 = root.getString("pdfSha256"),
            months = months,
        )
        validate(result)
        return result
    }

    fun validate(value: OfficialAnnualEvents) {
        require(value.hijriYear in 1300..1600) { "سنة هجرية غير صالحة" }
        require(value.months.size == 12) { "يجب أن يحتوي الملف على أقسام الأشهر الاثني عشر" }
        require(value.months.map { it.monthNumber }.toSet() == (1..12).toSet()) { "ترقيم الأشهر ناقص أو مكرر" }
        value.months.forEach { month ->
            require(month.printedPage == 5 + month.monthNumber * 2) { "رقم صفحة مطبوعة غير متوقع للشهر ${month.monthNumber}" }
            require(month.historicalText.isNotBlank() && month.astronomicalText.isNotBlank()) { "نص أحد قسمي الشهر ${month.monthNumber} فارغ" }
            require(month.historicalText.count { it == '•' } >= 2) { "نص الوقائع التاريخية للشهر ${month.monthNumber} ناقص" }
            require(month.astronomicalText.count { it == '•' } >= 1) { "نص الحوادث الفلكية للشهر ${month.monthNumber} ناقص" }
        }
    }
}

/** Pure parser for the event pages; separated from PDF I/O so its safety checks can be unit-tested. */
object AnnualPdfTextParser {
    private val bullets = setOf('\uF02A', '\uF07A', '\uF0B7', '•')

    fun parse(hijriYear: Int, pageTexts: Map<Int, String>, pageUrl: String, pdfUrl: String, sha256: String): OfficialAnnualEvents {
        val months = (1..12).map { monthNumber ->
            val page = 5 + monthNumber * 2
            val text = pageTexts[page].orEmpty()
            require(text.isNotBlank()) { "تعذر استخراج نص الصفحة ${page} من PDF" }
            val lines = text.replace("\r", "").lines().map { it.trim().replace(Regex("\\s+"), " ") }
            val historyHeading = lines.indexOfFirst { it.contains("التارخي") || it.contains("التاريخ") }
            val astronomyHeading = lines.indexOfFirst { it.contains("الفلك") }
            require(historyHeading >= 0 && astronomyHeading > historyHeading) {
                "لم يُعثر على قسمي الوقائع التاريخية والحوادث الفلكية في الصفحة ${page}"
            }
            val history = renderBulletSection(lines.subList(historyHeading + 1, astronomyHeading))
            val astronomy = renderBulletSection(lines.drop(astronomyHeading + 1))
            require(history.isNotBlank()) { "قسم الوقائع التاريخية فارغ في الصفحة ${page}" }
            require(astronomy.isNotBlank()) { "قسم الحوادث الفلكية فارغ في الصفحة ${page}" }
            OfficialMonthEvents(monthNumber, page, history, astronomy)
        }
        return OfficialAnnualEvents(hijriYear, pageUrl, pdfUrl, sha256, months).also(AnnualEventsCodec::validate)
    }

    private fun renderBulletSection(lines: List<String>): String {
        val entries = mutableListOf<String>()
        for (raw in lines) {
            val line = raw.trim()
            if (line.isBlank() || line == "الحرام" || line == "احلرام" || line.contains("التارخي") || line.contains("الفلك")) continue
            if (Regex("^[()\\[\\]\\s]*\\d{1,3}[()\\[\\]\\s]*$").matches(line)) continue
            val bulletIndex = line.indexOfFirst { it in bullets }
            if (bulletIndex >= 0) {
                val content = (line.substring(0, bulletIndex) + line.substring(bulletIndex + 1)).trim()
                if (content.isNotBlank()) entries += "• $content"
            } else if (entries.isNotEmpty()) {
                entries[entries.lastIndex] = entries.last() + " " + line
            }
        }
        return entries.joinToString("\n")
    }
}

object AnnualPdfExtractor {
    fun extract(context: Context, file: File, hijriYear: Int, pageUrl: String, pdfUrl: String, sha256: String): OfficialAnnualEvents {
        PDFBoxResourceLoader.init(context.applicationContext)
        FileInputStream(file).use { input ->
            PDDocument.load(input).use { document ->
                require(document.numberOfPages in 29..80) { "عدد صفحات PDF غير متوقع" }
                val stripper = PDFTextStripper().apply { sortByPosition = true }
                val extracted = (1..12).associate { monthNumber ->
                    val page = 5 + monthNumber * 2
                    stripper.startPage = page
                    stripper.endPage = page
                    page to stripper.getText(document)
                }
                return AnnualPdfTextParser.parse(hijriYear, extracted, pageUrl, pdfUrl, sha256)
            }
        }
    }
}
