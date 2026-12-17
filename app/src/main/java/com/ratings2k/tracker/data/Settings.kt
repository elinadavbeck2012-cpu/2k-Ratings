package com.ratings2k.tracker.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

/** The background check keeps running either way (it keeps the data fresh); this switch
 *  only decides whether it shows a notification. */
class Settings(private val context: Context) {
    private val notifKey = booleanPreferencesKey("notifications")

    val notificationsEnabled: Flow<Boolean> = context.dataStore.data.map { it[notifKey] ?: true }

    suspend fun setNotifications(enabled: Boolean) {
        context.dataStore.edit { it[notifKey] = enabled }
    }
}
