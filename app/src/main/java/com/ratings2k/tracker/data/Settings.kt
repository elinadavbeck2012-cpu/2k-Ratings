package com.ratings2k.tracker.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

class Settings(private val context: Context) {
    private val notifKey = booleanPreferencesKey("notifications")

    val notificationsEnabled: Flow<Boolean> = context.dataStore.data.map { it[notifKey] ?: true }

    suspend fun setNotifications(enabled: Boolean) {
        context.dataStore.edit { it[notifKey] = enabled }
        applyTopic(enabled)
    }

    /** Make the FCM topic subscription match the saved preference (called at startup too). */
    suspend fun applySaved() = applyTopic(notificationsEnabled.first())

    private fun applyTopic(enabled: Boolean) {
        if (FirebaseApp.getApps(context).isEmpty()) return
        val fm = FirebaseMessaging.getInstance()
        if (enabled) fm.subscribeToTopic(TOPIC) else fm.unsubscribeFromTopic(TOPIC)
    }

    companion object { const val TOPIC = "rating-updates" }
}
