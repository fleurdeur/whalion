package com.whalion.deep

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.whalion.deep.data.ProfileRepository
import com.whalion.deep.data.Schedule
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    const val CHANNEL = "whalion_daily"
    private const val WORK = "whalion_daily_reminder"
    private const val HOUR = 9

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL,
                "Daily dive reminder",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "A nudge when a new daily dive is waiting."
                setShowBadge(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun reschedule(context: Context) {
        val repo = ProfileRepository(context)
        val enabled = repo.profile.value.settings.notifications
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK)
            return
        }
        val now = ZonedDateTime.now()
        var next = now.toLocalDate().atTime(HOUR, 0).atZone(now.zone)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next).toMillis().coerceAtLeast(60_000)
        val request = OneTimeWorkRequestBuilder<DailyReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
    }

    fun notifyNow(context: Context) {
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            action = "com.whalion.deep.DAILY"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context, 9001, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle("A new dive is waiting")
            .setContentText("Seven live prompts. Three lives. How deep can the pod go today?")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(9001, notification)
        }
    }
}

class DailyReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val repo = ProfileRepository(applicationContext)
        val profile = repo.profile.value
        if (!profile.settings.notifications) return Result.success()
        val today = Schedule.todayIndex()
        val record = profile.days[today]
        if (record == null || record.answered == 0) {
            ReminderScheduler.notifyNow(applicationContext)
        }
        ReminderScheduler.reschedule(applicationContext)
        return Result.success()
    }
}
