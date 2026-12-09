package org.hilalcalendar.app.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.hilalcalendar.app.HilalApplication
import org.hilalcalendar.app.MainActivity
import org.hilalcalendar.app.R
import org.hilalcalendar.app.data.ReminderEntity
import org.hilalcalendar.app.location.IraqRegionCatalog
import org.hilalcalendar.app.location.RegionalReminderTimes
import org.hilalcalendar.core.HilalRecord

object ReminderScheduler {
    const val CHANNEL_ID = "hilal_events"
    private const val EXTRA_TITLE = "event_title"
    private const val EXTRA_KEY = "event_key"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = context.getString(R.string.notification_channel_description) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun scheduleForecasts(context: Context, records: List<HilalRecord>, leadMinutes: Int, regionCode: String = "") {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val now = System.currentTimeMillis()
        val region = IraqRegionCatalog.resolve(regionCode)
        records.forEach { record ->
            val trigger = RegionalReminderTimes.forecastAt(record.predictedCrescentDate, leadMinutes, region)
                ?.toEpochMilli()
            if (trigger == null) {
                cancelAlarm(context, "hilal-${record.hijriYear}-${record.monthNumber}")
                return@forEach
            }
            val key = "hilal-${record.hijriYear}-${record.monthNumber}"
            if (trigger <= now) {
                cancelAlarm(context, key)
                return@forEach
            }
            val intent = Intent(context, ReminderReceiver::class.java)
                .putExtra(EXTRA_TITLE, "${record.monthName} ${record.hijriYear} هـ")
                .putExtra(EXTRA_KEY, key)
            val pending = PendingIntent.getBroadcast(context, key.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
            }
        }
    }

    fun cancelForecasts(context: Context, records: List<HilalRecord>) {
        records.forEach { record ->
            val key = "hilal-${record.hijriYear}-${record.monthNumber}"
            cancelAlarm(context, key)
            cancelAlarm(context, "$key-snooze")
        }
    }

    fun scheduleSavedReminder(context: Context, reminder: ReminderEntity) {
        val key = reminder.reminderKey
        if (!reminder.enabled || reminder.triggerAtEpochMillis <= System.currentTimeMillis()) {
            cancelAlarm(context, key)
            return
        }
        val intent = Intent(context, ReminderReceiver::class.java)
            .putExtra(EXTRA_TITLE, reminder.eventTitle)
            .putExtra(EXTRA_KEY, key)
        val pending = PendingIntent.getBroadcast(
            context,
            key.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarmManager.canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAtEpochMillis, pending)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAtEpochMillis, pending)
        }
    }

    fun scheduleSavedReminders(context: Context, reminders: List<ReminderEntity>) {
        reminders.forEach { scheduleSavedReminder(context, it) }
    }

    fun cancelSavedReminder(context: Context, key: String) {
        cancelAlarm(context, key)
        cancelAlarm(context, "$key-snooze")
        NotificationManagerCompat.from(context).cancel(key.hashCode())
    }

    private fun cancelAlarm(context: Context, key: String) {
        val pending = PendingIntent.getBroadcast(
            context,
            key.hashCode(),
            Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        context.getSystemService(AlarmManager::class.java).cancel(pending)
        pending.cancel()
    }

    internal fun scheduleSnooze(context: Context, key: String, title: String) {
        val intent = Intent(context, ReminderReceiver::class.java)
            .putExtra(EXTRA_KEY, "$key-snooze")
            .putExtra(EXTRA_TITLE, title)
        val pending = PendingIntent.getBroadcast(context, ("$key-snooze").hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val at = System.currentTimeMillis() + 10 * 60_000L
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarmManager.canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    }

    internal fun postNotification(context: Context, key: String, title: String, regionCode: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        createChannel(context)
        val notificationId = key.hashCode()
        val open = PendingIntent.getActivity(
            context, notificationId,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val snooze = PendingIntent.getBroadcast(
            context, notificationId xor 0x55AA,
            Intent(context, SnoozeReceiver::class.java).putExtra(EXTRA_KEY, key).putExtra(EXTRA_TITLE, title),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val isEventReminder = key.startsWith("event-")
        val regionName = IraqRegionCatalog.resolve(regionCode).governorate
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (isEventReminder) "تذكير بحدث" else "تذكير بموعد تحرّي الهلال")
            .setContentText("$title · $regionName")
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                if (isEventReminder) "$title — التذكير حسب التوقيت المحلي لمحافظة $regionName."
                else "$title — موعد غروب تقريبي لمركز محافظة $regionName، وليس إعلاناً شرعياً لبداية الشهر."
            ))
            .setContentIntent(open)
            .addAction(0, "تأجيل 10 دقائق", snooze)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission may be revoked between the check and the notification call.
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("event_title") ?: "موعد تحرّي الهلال"
        val key = intent.getStringExtra("event_key") ?: "hilal"
        val app = context.applicationContext as? HilalApplication ?: return
        val pending = goAsync()
        app.appScope.launch {
            try {
                val regionCode = app.settings.settings.first().regionCode
                ReminderScheduler.postNotification(context, key, title, regionCode)
                if (key.startsWith("event-")) app.repository.deleteReminder(key)
            } finally { pending.finish() }
        }
    }
}

class SnoozeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderScheduler.scheduleSnooze(
            context,
            intent.getStringExtra("event_key") ?: "hilal",
            intent.getStringExtra("event_title") ?: "موعد تحرّي الهلال",
        )
    }
}

class SystemChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> Unit
            else -> return
        }
        val pending = goAsync()
        val app = context.applicationContext as? HilalApplication
        if (app == null) { pending.finish(); return }
        app.appScope.launchCatching(pending) {
            val settings = app.settings.settings.first()
            val rows = app.repository.allRecords()
            if (settings.remindersEnabled) {
                ReminderScheduler.scheduleForecasts(app, rows, settings.leadMinutes, settings.regionCode)
            } else {
                ReminderScheduler.cancelForecasts(app, rows)
            }
            ReminderScheduler.scheduleSavedReminders(app, app.repository.enabledReminders())
        }
    }
}

private fun kotlinx.coroutines.CoroutineScope.launchCatching(
    pending: BroadcastReceiver.PendingResult,
    block: suspend () -> Unit,
) = launch {
    try { block() } finally { pending.finish() }
}
