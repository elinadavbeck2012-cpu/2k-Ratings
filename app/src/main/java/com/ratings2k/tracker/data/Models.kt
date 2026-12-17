package com.ratings2k.tracker.data

import kotlinx.serialization.Serializable

enum class Era(val key: String, val label: String) {
    CURRENT("current", "נוכחי"),
    CLASSIC("classic", "קלאסי"),
    ALLTIME("alltime", "כל הזמנים");

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key } ?: CURRENT
    }
}

@Serializable
data class AttributeDef(val key: String, val name: String, val category: String)

data class Player(
    val era: Era,
    val id: String,
    val name: String,
    val team: String,
    val positions: List<String>,
    val ovr: Int,
    val ovrDiff: Int?,
    val attrs: List<Int?>,
    val deltas: List<Int>?,
    val potential: String?,
    val rookieGame: String?,
    val rookieRating: Int?,
    val rookieStatus: String?,
) {
    val positionText: String get() = positions.joinToString("/")
}

data class ScheduleEntry(
    val index: Int,
    val label: String,
    val date: String?,
    val isPast: Boolean,
    val official: Boolean,
)

data class HistoryPoint(val updateId: String, val ovr: Int)

enum class SyncState { IDLE, SYNCING, OK, OFFLINE, NOT_CONFIGURED, ERROR }
