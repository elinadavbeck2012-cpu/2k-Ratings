package com.ratings2k.tracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ratings2k.tracker.App
import com.ratings2k.tracker.data.AttributeDef
import com.ratings2k.tracker.data.Player
import com.ratings2k.tracker.data.ScheduleEntry
import com.ratings2k.tracker.data.SyncState
import com.ratings2k.tracker.update.AppRelease
import com.ratings2k.tracker.update.AppUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(private val app: App) : ViewModel() {
    val repo = app.repository
    val settings = app.settings

    val players: StateFlow<List<Player>> = repo.players.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val catalog: StateFlow<List<AttributeDef>> = repo.catalog.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val schedule: StateFlow<List<ScheduleEntry>> = repo.schedule.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val meta: StateFlow<Map<String, String>> = repo.meta.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val syncState: StateFlow<SyncState> = repo.syncState
    val notificationsEnabled = settings.notificationsEnabled.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val loadedUpdates = repo.loadedUpdates.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** A newer app version, when one is published. */
    val appUpdate = MutableStateFlow<AppRelease?>(null)
    /** null = not downloading; 0..1 = progress. */
    val updateProgress = MutableStateFlow<Float?>(null)
    /** Result of a manual check, shown in Settings. */
    val updateMessage = MutableStateFlow<String?>(null)
    private var dismissed = false

    init {
        refresh()
        checkAppUpdate(manual = false)
    }

    fun checkAppUpdate(manual: Boolean) {
        viewModelScope.launch {
            if (manual) updateMessage.value = "בודק..."
            val r = AppUpdater.newer()
            if (r != null && (manual || !dismissed)) appUpdate.value = r
            if (manual) updateMessage.value = if (r == null) "יש לכם את הגרסה האחרונה" else null
        }
    }

    fun dismissUpdate() { dismissed = true; appUpdate.value = null }

    fun installUpdate() {
        val r = appUpdate.value ?: return
        if (updateProgress.value != null) return
        viewModelScope.launch {
            updateProgress.value = 0f
            try {
                val apk = AppUpdater.download(app, r) { updateProgress.value = it }
                updateProgress.value = null
                if (!AppUpdater.install(app, apk)) {
                    updateMessage.value = "אשרו \"התרת התקנה ממקור זה\", חזרו לאפליקציה ולחצו שוב על עדכון"
                } else appUpdate.value = null
            } catch (e: Exception) {
                updateProgress.value = null
                updateMessage.value = "ההורדה נכשלה. בדקו את החיבור לאינטרנט ונסו שוב."
            }
        }
    }

    fun refresh(force: Boolean = false) {
        viewModelScope.launch { repo.sync(force) }
    }

    fun setNotifications(enabled: Boolean) {
        viewModelScope.launch { runCatching { settings.setNotifications(enabled) } }
    }

    class Factory(private val app: App) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(app) as T
    }
}
