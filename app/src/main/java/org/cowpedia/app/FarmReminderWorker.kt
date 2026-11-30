package org.cowpedia.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.cowpedia.app.data.settings.AppSettings
import java.util.Locale

class FarmReminderWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val id = inputData.getLong("eventId", 0L)
        val dao = (applicationContext as CowPedia).dependencies.farmDatabase.observations()
        val event = dao.reminder(id) ?: return Result.success()
        if (event.done || event.notified) return Result.success()
        if (event.at > System.currentTimeMillis()) return Result.retry()
        val profile = dao.cattle(event.cattleId)?.takeUnless { it.archived } ?: return Result.success()
        val app = applicationContext
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return Result.success()
        }
        val notifications = NotificationManagerCompat.from(app)
        if (!notifications.areNotificationsEnabled()) return Result.success()
        val language = AppSettings(app).language
        val copy = android.content.res.Configuration(app.resources.configuration)
        if (language != null) copy.setLocale(Locale.forLanguageTag(language))
        val localized = app.createConfigurationContext(copy)
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = app.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(
                channel, localized.getString(R.string.farm_reminders), NotificationManager.IMPORTANCE_DEFAULT
            ))
            if (manager.getNotificationChannel(channel)?.importance == NotificationManager.IMPORTANCE_NONE) {
                return Result.success()
            }
        }
        val click = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(app, channel)
            .setSmallIcon(R.drawable.journal)
            .setContentTitle(profile.name.ifBlank { profile.tag })
            .setContentText(event.note)
            .setStyle(NotificationCompat.BigTextStyle().bigText(event.note))
            .setContentIntent(click)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .build()
        try {
            notifications.notify("farm-reminder-$id", 0, notification)
            dao.markNotified(id, event.at)
        } catch (_: SecurityException) {
            return Result.success()
        }
        return Result.success()
    }

    companion object { private const val channel = "farm-reminders" }
}

internal class FarmReminderScheduler(private val context: Context, private val database: FarmDatabase) {
    suspend fun refresh(replace: Boolean = false) {
        val manager = WorkManager.getInstance(context)
        if (replace) {
            try {
                withContext(Dispatchers.IO) { manager.cancelAllWorkByTag(workTag).result.get() }
            } catch (_: ExecutionException) {
                android.util.Log.w("CowPediaReminders", "Could not remove previous reminder work")
            }
            val notifications = context.getSystemService(NotificationManager::class.java)
            notifications.activeNotifications.filter { it.tag?.startsWith("farm-reminder-") == true }
                .forEach { notifications.cancel(it.tag, it.id) }
        }
        val policy = if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
        val dao = database.observations()
        val active = dao.allCattle().filterNot { it.archived }.map { it.id }.toHashSet()
        dao.pendingNotifications().filter { it.cattleId in active }.forEach { event ->
            val request = OneTimeWorkRequestBuilder<FarmReminderWorker>()
                .addTag(workTag)
                .setInputData(androidx.work.workDataOf("eventId" to event.id))
                .setInitialDelay((event.at - System.currentTimeMillis()).coerceAtLeast(0), TimeUnit.MILLISECONDS)
                .build()
            manager.enqueueUniqueWork("farm-reminder-${event.id}", policy, request)
        }
    }

    fun cancel(id: Long) {
        val tag = "farm-reminder-$id"
        WorkManager.getInstance(context).cancelUniqueWork(tag)
        NotificationManagerCompat.from(context).cancel(tag, 0)
    }

    suspend fun pauseProfile(cattleId: Long) {
        database.observations().unfinishedReminderIds(cattleId).forEach(::cancel)
    }

    private companion object { const val workTag = "cowpedia-farm-reminders" }
}
