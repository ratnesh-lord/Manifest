package com.manifest.app.system

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.manifest.app.MainActivity
import com.manifest.app.R
import com.manifest.app.data.ManifestDb
import com.manifest.app.data.NotificationPreference
import com.manifest.app.domain.Rules
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

enum class ReminderType(val title: String, val body: String, val defaultMinutes: Int, val weekday: Int = 0) {
    AFFIRMATION("Morning affirmation", "Take a moment with today's words.", 8 * 60),
    INTENTION("Daily intention", "What matters most today?", 9 * 60),
    METHOD_369("369 practice", "Your afternoon lines are waiting.", 14 * 60),
    SCRIPTING("Evening scripting", "Write a few lines about where you are heading.", 20 * 60),
    GRATITUDE("Gratitude", "Name three good things from today.", 21 * 60),
    WEEKLY("Weekly reflection", "Look back on your week.", 18 * 60, 7),
}

/** One pending job per reminder type, so there is never more than one of each per day. */
object Reminders {
    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        ReminderType.entries.forEach {
            manager.createNotificationChannel(NotificationChannel(it.name, it.title, NotificationManager.IMPORTANCE_DEFAULT))
        }
    }

    fun apply(context: Context, preference: NotificationPreference, policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE) {
        val work = WorkManager.getInstance(context)
        if (!preference.enabled) {
            work.cancelUniqueWork(preference.type)
            return
        }
        val zone = ZoneId.systemDefault()
        val now = LocalDateTime.now()
        val next = Rules.nextTrigger(now, preference.minutes, preference.weekday)
        val delay = Duration.between(now.atZone(zone), next.atZone(zone)).toMillis()
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("type" to preference.type))
            .build()
        work.enqueueUniqueWork(preference.type, policy, request)
    }

    fun cancelAll(context: Context) {
        ReminderType.entries.forEach { WorkManager.getInstance(context).cancelUniqueWork(it.name) }
    }
}

@HiltWorker
class ReminderWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val db: ManifestDb,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val type = ReminderType.entries.firstOrNull { it.name == inputData.getString("type") } ?: return Result.success()
        val preference = db.profile().reminder(type.name) ?: return Result.success()
        if (!preference.enabled) return Result.success()
        val context = applicationContext
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED ||
            android.os.Build.VERSION.SDK_INT < 33
        ) {
            val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            val notification = NotificationCompat.Builder(context, type.name)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(type.title)
                .setContentText(type.body)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            context.getSystemService(NotificationManager::class.java).notify(type.ordinal, notification)
        }
        // Append, so rescheduling does not cancel the job that is running now.
        Reminders.apply(context, preference, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }
}
