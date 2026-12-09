package org.hilalcalendar.app.notifications

import java.time.LocalDate
import java.util.Locale

/** Parsers only explicit dates found in the approved annual source text. */
object AnnualEventDateParser {
    private val ordinals = mapOf(
        "الاول" to 1, "اول" to 1,
        "الثاني" to 2,
        "الثالث" to 3,
        "الرابع" to 4,
        "الخامس" to 5,
        "السادس" to 6,
        "السابع" to 7,
        "الثامن" to 8,
        "التاسع" to 9,
        "العاشر" to 10,
        "الحادي عشر" to 11,
        "الثاني عشر" to 12,
        "الثالث عشر" to 13,
        "الرابع عشر" to 14,
        "الخامس عشر" to 15,
        "السادس عشر" to 16,
        "السابع عشر" to 17,
        "الثامن عشر" to 18,
        "التاسع عشر" to 19,
        "العشرون" to 20,
        "العشرين" to 20,
        "الحادي والعشرون" to 21,
        "الحادي والعشرين" to 21,
        "الثاني والعشرون" to 22,
        "الثاني والعشرين" to 22,
        "الثالث والعشرون" to 23,
        "الثالث والعشرين" to 23,
        "الرابع والعشرون" to 24,
        "الرابع والعشرين" to 24,
        "الخامس والعشرون" to 25,
        "الخامس والعشرين" to 25,
        "السادس والعشرون" to 26,
        "السادس والعشرين" to 26,
        "السابع والعشرون" to 27,
        "السابع والعشرين" to 27,
        "الثامن والعشرون" to 28,
        "الثامن والعشرين" to 28,
        "التاسع والعشرون" to 29,
        "التاسع والعشرين" to 29,
        "الثلاثون" to 30,
        "اخر الشهر" to 30,
    )

    private val monthNames = listOf(
        listOf("كانون الثاني", "يناير", "جانفي") to 1,
        listOf("شباط", "فبراير", "فيفري") to 2,
        listOf("آذار", "اذار", "مارس") to 3,
        listOf("نيسان", "ابريل", "أبريل") to 4,
        listOf("أيار", "ايار", "مايو") to 5,
        listOf("حزيران", "يونيو") to 6,
        listOf("تموز", "يوليو") to 7,
        listOf("آب", "اب", "أغسطس", "اغسطس") to 8,
        listOf("أيلول", "ايلول", "سبتمبر") to 9,
        listOf("تشرين الأول", "تشرين الاول", "أكتوبر", "اكتوبر") to 10,
        listOf("تشرين الثاني", "تشرين الثاني", "نوفمبر") to 11,
        listOf("كانون الأول", "كانون الاول", "ديسمبر") to 12,
    )

    fun splitEntries(text: String): List<String> = text.lineSequence()
        .map { it.trim().removePrefix("•").removePrefix("").removePrefix("").trim() }
        .filter(String::isNotBlank)
        .toList()

    /** Returns a Hijri day number only when the text begins with an unambiguous ordinal. */
    fun parseHijriDay(text: String): Int? {
        val beforeDescription = normalize(normalizeDigits(text)).trim()
            .removePrefix("اليوم ").removePrefix("يوم ").trim()
            .removePrefix("ليلة ").trim()
        Regex("^([0-9]{1,2})(?:\\s|$)").find(beforeDescription)?.groupValues?.get(1)?.toIntOrNull()
            ?.takeIf { it in 1..30 }?.let { return it }
        return ordinals.entries
            .sortedByDescending { it.key.length }
            .firstOrNull { (word, _) -> beforeDescription == word || beforeDescription.startsWith("$word ") }
            ?.value
    }

    /** Parses explicit day/month/year formats from source lines, e.g. 4/تموز/2025. */
    fun parseGregorianDate(text: String): LocalDate? {
        val normalized = normalizeDigits(text)
        val match = Regex("([0-9]{1,2})\\s*(?:/|\\s+)\\s*([\\p{IsAlphabetic}]+(?:\\s+[\\p{IsAlphabetic}]+)?)\\s*(?:/|\\s+)\\s*([0-9]{4})")
            .find(normalized) ?: return null
        val day = match.groupValues[1].toIntOrNull() ?: return null
        val monthToken = normalize(match.groupValues[2]).replace(" ", "")
        val month = monthNames.firstOrNull { (names, _) ->
            names.any { normalize(it).replace(" ", "") == monthToken }
        }?.second ?: return null
        val year = match.groupValues[3].toIntOrNull() ?: return null
        return runCatching { LocalDate.of(year, month, day) }.getOrNull()
    }

    private fun normalizeDigits(value: String): String = buildString(value.length) {
        value.forEach { char ->
            val digit = when (char) {
                in '٠'..'٩' -> char.code - '٠'.code
                in '۰'..'۹' -> char.code - '۰'.code
                else -> -1
            }
            append(if (digit >= 0) ('0'.code + digit).toChar() else char)
        }
    }

    private fun normalize(value: String): String = value.lowercase(Locale.ROOT)
        .replace(Regex("[\\u064B-\\u065F\\u0670\\u0640]"), "")
        .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ى', 'ي')
        .replace(Regex("[^\\p{IsAlphabetic}0-9]+"), " ")
        .trim().replace(Regex("\\s+"), " ")
}
