package com.ratings2k.tracker.data.db

import androidx.room.Entity
import androidx.room.Index

@Entity(tableName = "players", primaryKeys = ["era", "id"], indices = [Index("name")])
data class PlayerEntity(
    val era: String,               // current | classic | alltime
    val id: String,
    val name: String,
    val team: String,
    val positions: String,         // "PG/SG"
    val ovr: Int,
    val ovrDiff: Int?,
    val attrs: String?,            // JSON array aligned with the attribute catalog
    val deltas: String?,           // JSON array: change in the latest update per attribute
    val potential: String?,
    val rookieGame: String?,
    val rookieRating: Int?,
    val rookieStatus: String?,     // ok | none | na
)

@Entity(tableName = "schedule", primaryKeys = ["idx"])
data class ScheduleEntity(
    val idx: Int,
    val label: String,
    val date: String?,             // ISO yyyy-MM-dd
    val status: String,            // past | expected
    val official: Boolean,
)

@Entity(tableName = "movers", primaryKeys = ["updateId", "playerId"])
data class MoverEntity(
    val updateId: String,
    val playerId: String,
    val name: String,
    val team: String,
    val positions: String,
    val oldRating: Int,
    val newRating: Int,
)

@Entity(tableName = "loaded_updates", primaryKeys = ["id"])
data class LoadedUpdateEntity(val id: String, val label: String, val moverCount: Int)

@Entity(tableName = "history", primaryKeys = ["playerId", "idx"])
data class HistoryEntity(val playerId: String, val idx: Int, val updateId: String, val ovr: Int)

@Entity(tableName = "meta", primaryKeys = ["key"])
data class MetaEntity(val key: String, val value: String)
