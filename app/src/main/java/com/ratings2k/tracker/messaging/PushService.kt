package com.ratings2k.tracker.messaging

import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.ratings2k.tracker.App
import com.ratings2k.tracker.MainActivity
import com.ratings2k.tracker.R
import kotlinx.coroutines.launch

/** Shows the notification while the app is open (in the background Android shows it itself;
 *  tapping it opens MainActivity with the same "updateId" extra). */
class PushService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val app = application as App
        app.scope.launch { app.repository.sync() }
        val updateId = message.data["updateId"] ?: return
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_UPDATE_ID, updateId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(this, updateId.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(this, App.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle(message.notification?.title ?: "עדכון רייטינג חדש ב-2K זמין!")
            .setContentText(message.notification?.body ?: "הקישו לצפייה בטבלת השינויים")
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching { NotificationManagerCompat.from(this).notify(updateId.hashCode(), n) }
    }

    override fun onNewToken(token: String) {
        val app = application as App
        app.scope.launch { runCatching { app.settings.applySaved() } }
    }
}
