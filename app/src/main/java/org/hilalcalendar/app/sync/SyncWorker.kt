package org.hilalcalendar.app.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import org.hilalcalendar.app.HilalApplication
import org.hilalcalendar.core.ImportParser

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val endpoint = inputData.getString(KEY_URL)?.trim() ?: return Result.failure()
        val uri = runCatching { URL(endpoint) }.getOrNull() ?: return Result.failure()
        if (uri.protocol != "https" || uri.host.isBlank()) return Result.failure()
        return try {
            val connection = (uri.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                requestMethod = "GET"
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "HilalCalendar/1.0")
            }
            connection.useConnection {
                if (responseCode != HttpURLConnection.HTTP_OK) return Result.retry()
                val type = contentType.orEmpty().lowercase()
                if (type.isNotBlank() && !type.contains("json") && !type.contains("text/plain")) return Result.failure()
                val body = inputStream.bufferedReader(Charsets.UTF_8).use { it.readTextLimited(ImportParser.MAX_CHARACTERS) }
                val records = ImportParser.parse(body, "json")
                val application = applicationContext as HilalApplication
                application.repository.stageRemote(endpoint, body, records)
                // Deliberately stage for review; never merge/apply a background update automatically.
                Result.success()
            }
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private inline fun <T> HttpURLConnection.useConnection(block: HttpURLConnection.() -> T): T = try { block() } finally { disconnect() }

    private fun java.io.Reader.readTextLimited(max: Int): String {
        val out = StringBuilder()
        val buffer = CharArray(8192)
        while (true) {
            val count = read(buffer)
            if (count < 0) break
            if (out.length + count > max) throw IllegalArgumentException("Feed is too large")
            out.append(buffer, 0, count)
        }
        return out.toString()
    }

    companion object {
        const val KEY_URL = "feed_url"
    }
}

object SyncScheduler {
    fun schedule(context: Context, url: String) {
        if (!url.startsWith("https://", ignoreCase = true)) return
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val request = PeriodicWorkRequestBuilder<SyncWorker>(1, TimeUnit.DAYS)
            .setConstraints(constraints)
            .setInputData(androidx.work.workDataOf(SyncWorker.KEY_URL to url))
            .addTag("hilal-feed-sync")
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "hilal-feed-sync", ExistingPeriodicWorkPolicy.UPDATE, request,
        )
    }

    fun cancel(context: Context) = WorkManager.getInstance(context).cancelUniqueWork("hilal-feed-sync")
}
