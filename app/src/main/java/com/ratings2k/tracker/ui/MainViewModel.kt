package com.ratings2k.tracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ratings2k.tracker.App
import com.ratings2k.tracker.data.AttributeDef
import com.ratings2k.tracker.data.Player
import com.ratings2k.tracker.data.ScheduleEntry
import com.ratings2k.tracker.data.SyncState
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

    init { refresh() }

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
