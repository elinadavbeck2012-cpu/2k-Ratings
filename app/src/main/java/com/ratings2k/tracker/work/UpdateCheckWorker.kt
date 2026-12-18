package com.ratings2k.tracker.work

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ratings2k.tracker.App
import com.ratings2k.tracker.MainActivity
import com.ratings2k.tracker.R
import com.ratings2k.tracker.data.SyncState
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/** Runs in the background every 30 minutes: refreshes the data and, when a new rating
 *  update appeared since the last check, shows the notification (tap opens its movers). */
class UpdateCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as App
        val before = app.repository.localLatestUpdate()
        val state = app.repository.sync()
        if (state == SyncState.OFFLINE) return Result.retry()
        val after = app.repository.localLatestUpdate()
        if (before != null && after != null && after != before && app.settings.notificationsEnabled.first()) {
            notify(applicationContext, after)
        }
        checkAppVersion()
        return Result.success()
    }

    /** Once per new app version: a notification that opens the app (which shows the update prompt). */
    private suspend fun checkAppVersion() {
        val prefs = applicationContext.getSharedPreferences("app_update", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - prefs.getLong("checkedAt", 0) < 12 * 3600_000L) return
        prefs.edit().putLong("checkedAt", now).apply()
        val r = com.ratings2k.tracker.update.AppUpdater.newer() ?: return
        if (prefs.getInt("notified", 0) >= r.versionCode) return
        prefs.edit().putInt("notified", r.versionCode).apply()
        val pi = PendingIntent.getActivity(applicationContext, 7,
            Intent(applicationContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(applicationContext, App.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle("גרסה חדשה של האפליקציה זמינה")
            .setContentText("הקישו כדי לעדכן מתוך האפליקציה")
            .setAutoCancel(true).setContentIntent(pi).build()
        runCatching { NotificationManagerCompat.from(applicationContext).notify(7, n) }
    }

    companion object {
        private const val NAME = "rating-update-check"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(30, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        fun notify(context: Context, updateId: String) {
            val intent = Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_UPDATE_ID, updateId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(context, updateId.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = NotificationCompat.Builder(context, App.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_notify)
                .setColor(context.getColor(R.color.accent))
                .setContentTitle("עדכון רייטינג חדש ב-2K זמין!")
                .setContentText("הקישו לצפייה בטבלת השינויים")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(updateId.hashCode(), n) }
        }
    }
}
