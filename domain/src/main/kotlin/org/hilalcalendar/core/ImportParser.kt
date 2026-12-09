package org.hilalcalendar.core

import org.json.JSONArray
import org.json.JSONObject
import org.w3c.dom.Element
import java.io.StringReader
import java.time.LocalDate
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.xml.sax.InputSource

object ImportParser {
    const val MAX_CHARACTERS = 2_000_000
    private val requiredCsv = setOf("hijriYear", "monthNumber", "predictedCrescentDate")

    fun parse(text: String, extension: String): List<HilalRecord> {
        require(text.length <= MAX_CHARACTERS) { "الملف أكبر من الحد المسموح" }
        return try {
            when (extension.lowercase().removePrefix(".")) {
                "json" -> parseJson(text)
                "csv" -> parseCsv(text)
                "xml" -> parseXml(text)
                else -> error("الصيغ المدعومة هي CSV وJSON وXML")
            }.also(::validateRecords)
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            throw IllegalArgumentException("تعذر قراءة الملف: ${e.message ?: "صيغة غير صالحة"}", e)
        }
    }

    private fun parseJson(text: String): List<HilalRecord> {
        val root = JSONObject(text)
        val rows = root.optJSONArray("records") ?: root.optJSONArray("events")
            ?: error("يتطلب JSON مصفوفة records أو events")
        return (0 until rows.length()).map { index ->
            val row = rows.getJSONObject(index)
            record(
                year = row.getInt("hijriYear"),
                month = row.getInt("monthNumber"),
                date = row.getString("predictedCrescentDate"),
                city = row.optString("city", "النجف الأشرف"),
                sourceName = row.optString("sourceName", "استيراد محلي"),
                sourceUrl = row.optString("sourceUrl", ""),
                note = row.optString("note", "توقع فلكي؛ لا يثبت بداية الشهر شرعاً"),
            )
        }
    }

    private fun parseCsv(text: String): List<HilalRecord> {
        val rows = parseCsvRows(text).filter { row -> row.any(String::isNotBlank) }
        require(rows.size >= 2) { "CSV يجب أن يحتوي عنواناً وصفاً واحداً على الأقل" }
        val headers = rows.first().map { it.trim().removePrefix("\uFEFF") }
        val missing = requiredCsv - headers.toSet()
        require(missing.isEmpty()) { "أعمدة CSV ناقصة: ${missing.joinToString()}" }
        val index = headers.withIndex().associate { it.value to it.index }
        return rows.drop(1).mapIndexed { rowIndex, row ->
            fun field(name: String, default: String = ""): String = row.getOrNull(index[name] ?: -1)?.trim() ?: default
            try {
                record(
                    field("hijriYear").toInt(), field("monthNumber").toInt(),
                    field("predictedCrescentDate"), field("city", "النجف الأشرف"),
                    field("sourceName", "استيراد محلي"), field("sourceUrl"),
                    field("note", "توقع فلكي؛ لا يثبت بداية الشهر شرعاً"),
                )
            } catch (e: Exception) {
                throw IllegalArgumentException("خطأ في صف CSV ${rowIndex + 2}: ${e.message}", e)
            }
        }
    }

    private fun parseCsvRows(text: String): List<List<String>> {
        val rows = mutableListOf<MutableList<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                c == '"' -> quoted = !quoted
                c == ',' && !quoted -> { row += cell.toString(); cell.setLength(0) }
                (c == '\n' || c == '\r') && !quoted -> {
                    row += cell.toString(); cell.setLength(0)
                    rows += row; row = mutableListOf()
                    if (c == '\r' && text.getOrNull(i + 1) == '\n') i++
                }
                else -> cell.append(c)
            }
            i++
        }
        require(!quoted) { "CSV يحتوي اقتباساً غير مغلق" }
        row += cell.toString()
        rows += row
        return rows
    }

    private fun parseXml(text: String): List<HilalRecord> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
            setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
            isXIncludeAware = false
            isExpandEntityReferences = false
        }
        val document = factory.newDocumentBuilder().parse(InputSource(StringReader(text)))
        val nodes = document.getElementsByTagName("event")
        require(nodes.length > 0) { "XML يجب أن يحتوي عناصر event" }
        return (0 until nodes.length).map { i ->
            val node = nodes.item(i) as Element
            record(
                node.getAttribute("hijriYear").toInt(),
                node.getAttribute("monthNumber").toInt(),
                node.getAttribute("predictedCrescentDate"),
                node.getAttribute("city").ifBlank { "النجف الأشرف" },
                node.getAttribute("sourceName").ifBlank { "استيراد محلي" },
                node.getAttribute("sourceUrl"),
                node.getAttribute("note").ifBlank { "توقع فلكي؛ لا يثبت بداية الشهر شرعاً" },
            )
        }
    }

    private fun record(
        year: Int,
        month: Int,
        date: String,
        city: String,
        sourceName: String,
        sourceUrl: String,
        note: String,
    ) = HilalRecord(
        hijriYear = year,
        monthNumber = month,
        predictedCrescentDate = LocalDate.parse(date),
        city = city,
        sourceName = sourceName,
        sourceUrl = sourceUrl,
        note = note,
    )

    private fun validateRecords(records: List<HilalRecord>) {
        require(records.isNotEmpty()) { "لا توجد سجلات للاستيراد" }
        require(records.size <= 1000) { "الملف يتجاوز 1000 سجل" }
        require(records.all { it.hijriYear in 1300..1600 }) { "السنة الهجرية خارج النطاق المقبول" }
        require(records.all { it.monthNumber in 1..12 }) { "رقم الشهر يجب أن يكون بين 1 و12" }
        require(records.map { it.key }.distinct().size == records.size) { "يوجد أكثر من سجل للسنة والشهر نفسيهما" }
        require(records.all { it.sourceUrl.isBlank() || it.sourceUrl.startsWith("https://", ignoreCase = true) }) {
            "يجب أن تكون روابط المصادر HTTPS"
        }
    }
}
