package org.hilalcalendar.app.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import org.hilalcalendar.app.HilalApplication
import org.hilalcalendar.app.source.AnnualEventsCodec
import org.hilalcalendar.app.source.AnnualPdfExtractor
import org.hilalcalendar.app.source.OfficialAnnualEvents

private const val OFFICIAL_HOST = "www.sistani.org"
private const val HOME_URL = "https://www.sistani.org/arabic/"
private const val MAX_HTML_BYTES = 1_500_000L
private const val MAX_PDF_BYTES = 35_000_000L

/** Only accepts official HTTPS archive and PDF links. */
object OfficialSourceLocator {
    data class Archive(val year: Int, val pageUrl: String)

    fun latestArchive(homeHtml: String): Archive? {
        val anchors = Regex("<a\\b([^>]*)>(.*?)</a>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        return anchors.findAll(homeHtml).mapNotNull { match ->
            val attrs = match.groupValues[1]
            val label = stripTags(match.groupValues[2])
            val year = extractYear(label) ?: return@mapNotNull null
            if (!label.contains("مواقيت") && !label.contains("الأهلة") && !label.contains("الاهلة")) return@mapNotNull null
            val href = Regex("href\\s*=\\s*(['\"])(.*?)\\1", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(attrs)?.groupValues?.get(2)?.replace("&amp;", "&") ?: return@mapNotNull null
            val resolved = runCatching { URL(URL(HOME_URL), href) }.getOrNull() ?: return@mapNotNull null
            if (!isOfficialArchiveUrl(resolved)) return@mapNotNull null
            Archive(year, resolved.toExternalForm())
        }.maxByOrNull { it.year }
    }

    fun pdfUrl(year: Int, pageUrl: String, archiveHtml: String): String? {
        val page = runCatching { URL(pageUrl) }.getOrNull() ?: return null
        if (!isOfficialArchiveUrl(page)) return null
        val anchors = Regex("<a\\b([^>]*)>(.*?)</a>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        return anchors.findAll(archiveHtml).mapNotNull { match ->
            val attrs = match.groupValues[1]
            val href = Regex("href\\s*=\\s*(['\"])(.*?)\\1", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(attrs)?.groupValues?.get(2)?.replace("&amp;", "&") ?: return@mapNotNull null
            val resolved = runCatching { URL(page, href) }.getOrNull() ?: return@mapNotNull null
            val filename = resolved.path.substringAfterLast('/').lowercase()
            if (!isOfficialPdfUrl(resolved, year) || !filename.startsWith("ahelleh$year") || !filename.endsWith(".pdf")) return@mapNotNull null
            resolved.toExternalForm()
        }.firstOrNull()
    }

    fun isOfficialArchiveUrl(url: URL): Boolean =
        url.protocol == "https" && url.host.equals(OFFICIAL_HOST, ignoreCase = true) && url.path.startsWith("/arabic/archive/")

    fun isOfficialPdfUrl(url: URL, year: Int? = null): Boolean {
        if (url.protocol != "https" || !url.host.equals(OFFICIAL_HOST, ignoreCase = true) || !url.path.startsWith("/downloads/")) return false
        val file = url.path.substringAfterLast('/').lowercase()
        val yearFromName = Regex("^ahelleh(1[34-5]\\d{2})h?j\\.pdf$").matchEntire(file)?.groupValues?.get(1)?.toIntOrNull()
        return yearFromName != null && (year == null || yearFromName == year)
    }

    private fun extractYear(input: String): Int? {
        val digits = input.map { c ->
            when (c) {
                in '٠'..'٩' -> ('0'.code + c.code - '٠'.code).toChar()
                in '۰'..'۹' -> ('0'.code + c.code - '۰'.code).toChar()
                else -> c
            }
        }.joinToString("")
        return Regex("(?<!\\d)(1[34-5]\\d{2})(?!\\d)").find(digits)?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun stripTags(value: String): String = value
        .replace(Regex("<[^>]*>"), " ")
        .replace("&nbsp;", " ", ignoreCase = true)
        .replace("&amp;", "&")
        .replace("&#160;", " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}

class OfficialPdfSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as HilalApplication
        return try {
            val homeHtml = HttpText.get(HOME_URL, MAX_HTML_BYTES)
            val archive = OfficialSourceLocator.latestArchive(homeHtml) ?: return Result.retry()
            val latestAccepted = app.repository.latestOfficialYear() ?: 1447
            if (archive.year <= latestAccepted) return Result.success()
            if (archive.year > latestAccepted + 5) {
                app.repository.stageOfficialFailure(archive.year, archive.pageUrl, "", "سنة المصدر المكتشفة بعيدة عن الإصدار المعتمد؛ أُوقف التنزيل للتحقق.")
                return Result.success()
            }
            val archiveHtml = HttpText.get(archive.pageUrl, MAX_HTML_BYTES)
            val pdfUrl = OfficialSourceLocator.pdfUrl(archive.year, archive.pageUrl, archiveHtml)
            if (pdfUrl == null) {
                app.repository.stageOfficialFailure(archive.year, archive.pageUrl, "", "لم يُعثر على PDF مطابق للسنة ضمن أرشيف الموقع الرسمي.")
                return Result.success()
            }
            val pdfFile = File(applicationContext.cacheDir, "official-hilal-${archive.year}.pdf")
            try {
                OfficialPdfDownload.download(pdfUrl, archive.year, pdfFile)
                val digest = sha256(pdfFile)
                val payload: OfficialAnnualEvents = AnnualPdfExtractor.extract(
                    applicationContext, pdfFile, archive.year, archive.pageUrl, pdfUrl, digest,
                )
                app.repository.stageOfficialUpdate(AnnualEventsCodec.encode(payload))
            } catch (error: Exception) {
                app.repository.stageOfficialFailure(
                    archive.year,
                    archive.pageUrl,
                    pdfUrl,
                    "تعذر التحقق أو استخراج الأقسام العربية: ${error.message ?: error.javaClass.simpleName}. لم تُستبدل البيانات المعتمدة.",
                )
            } finally {
                pdfFile.delete()
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

private object HttpText {
    fun get(url: String, maxBytes: Long): String {
        val bytes = HttpTransfer.read(url, maxBytes, "text/html,application/xhtml+xml")
        return bytes.toString(Charset.forName("UTF-8"))
    }
}

private object OfficialPdfDownload {
    fun download(url: String, year: Int, target: File) {
        val parsed = URL(url)
        require(OfficialSourceLocator.isOfficialPdfUrl(parsed, year)) { "رابط PDF غير مسموح" }
        HttpTransfer.writePdf(url, year, target)
    }
}

private object HttpTransfer {
    fun read(url: String, maxBytes: Long, accept: String): ByteArray {
        val current = openOfficial(url, accept)
        return current.useConnection { connection ->
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IllegalStateException("HTTP ${connection.responseCode}")
            require(connection.contentLengthLong <= maxBytes || connection.contentLengthLong < 0) { "استجابة الموقع أكبر من الحد المسموح" }
            connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= maxBytes) { "استجابة الموقع أكبر من الحد المسموح" }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
        }
    }

    fun writePdf(url: String, year: Int, target: File) {
        val connection = openOfficial(url, "application/pdf")
        connection.useConnection {
            if (it.responseCode != HttpURLConnection.HTTP_OK) throw IllegalStateException("HTTP ${it.responseCode}")
            require(it.contentLengthLong <= MAX_PDF_BYTES || it.contentLengthLong < 0) { "ملف PDF أكبر من الحد المسموح" }
            val type = it.contentType.orEmpty().lowercase()
            require(type.isBlank() || type.contains("pdf") || type.contains("octet-stream")) { "نوع الملف ليس PDF" }
            BufferedInputStream(it.inputStream).use { input ->
                FileOutputStream(target).use { output ->
                    val first = ByteArray(5)
                    var firstCount = 0
                    var total = 0L
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (firstCount < first.size) {
                            val copy = minOf(count, first.size - firstCount)
                            System.arraycopy(buffer, 0, first, firstCount, copy)
                            firstCount += copy
                        }
                        total += count
                        require(total <= MAX_PDF_BYTES) { "ملف PDF أكبر من الحد المسموح" }
                        output.write(buffer, 0, count)
                    }
                    require(firstCount == 5 && String(first, Charsets.US_ASCII) == "%PDF-") { "الملف الذي أعاده الموقع ليس PDF صالحاً" }
                }
            }
        }
    }

    private fun openOfficial(initialUrl: String, accept: String): HttpURLConnection {
        var url = URL(initialUrl)
        repeat(3) { attempt ->
            require(url.protocol == "https" && url.host.equals(OFFICIAL_HOST, ignoreCase = true)) { "رابط خارج النطاق الرسمي" }
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                requestMethod = "GET"
                instanceFollowRedirects = false
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", "HilalCalendar-Android/1.1")
            }
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location") ?: run { connection.disconnect(); throw IllegalStateException("إعادة توجيه بلا وجهة") }
                val next = URL(url, location)
                connection.disconnect()
                require(attempt < 2) { "تجاوز الموقع عدد إعادات التوجيه المسموح" }
                url = next
            } else {
                return connection
            }
        }
        error("تعذر فتح المصدر")
    }

    private inline fun <T> HttpURLConnection.useConnection(block: (HttpURLConnection) -> T): T =
        try { block(this) } finally { disconnect() }
}

object OfficialPdfSyncScheduler {
    fun schedule(context: Context) {
        val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val periodic = PeriodicWorkRequestBuilder<OfficialPdfSyncWorker>(7, TimeUnit.DAYS)
            .setConstraints(network)
            .addTag("official-hilal-source")
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "official-hilal-source-weekly", ExistingPeriodicWorkPolicy.KEEP, periodic,
        )
        val immediate = OneTimeWorkRequestBuilder<OfficialPdfSyncWorker>()
            .setConstraints(network)
            .addTag("official-hilal-source")
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "official-hilal-source-check-now", ExistingWorkPolicy.KEEP, immediate,
        )
    }

    fun checkNow(context: Context) {
        val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val request = OneTimeWorkRequestBuilder<OfficialPdfSyncWorker>()
            .setConstraints(network)
            .addTag("official-hilal-source")
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "official-hilal-source-manual", ExistingWorkPolicy.REPLACE, request,
        )
    }
}
