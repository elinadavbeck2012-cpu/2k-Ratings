package com.ratings2k.tracker

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.ratings2k.tracker.data.Repository
import com.ratings2k.tracker.data.Settings
import com.ratings2k.tracker.data.db.AppDatabase
import com.ratings2k.tracker.work.UpdateCheckWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class App : Application() {
    lateinit var repository: Repository
    lateinit var settings: Settings
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        repository = Repository(this, AppDatabase.build(this))
        settings = Settings(this)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "עדכוני רייטינג", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "התראה על כל עדכון רייטינג חדש ב-NBA 2K27"
            }
        )
        runCatching { UpdateCheckWorker.schedule(this) } // not available in UI tests
    }

    companion object { const val CHANNEL_ID = "rating_updates" }
}
