package com.ratings2k.tracker.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.ratings2k.tracker.data.db.AppDatabase
import com.ratings2k.tracker.data.db.HistoryEntity
import com.ratings2k.tracker.data.db.MetaEntity
import com.ratings2k.tracker.data.db.MoverEntity
import com.ratings2k.tracker.data.db.PlayerEntity
import com.ratings2k.tracker.data.db.ScheduleEntity
import com.ratings2k.tracker.domain.Mover
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Single source of truth: the UI reads Room only; sync() refreshes Room from Firestore. */
class Repository(private val context: Context, db: AppDatabase) {
    private val dao = db.dao()
    private val json = Json { ignoreUnknownKeys = true }
    private val intList = ListSerializer(Int.serializer().nullable)
    private val catalogSer = ListSerializer(AttributeDef.serializer())
    private val stringList = ListSerializer(String.serializer())
    private val mutex = Mutex()

    private val _syncState = MutableStateFlow(SyncState.IDLE)
    val syncState: StateFlow<SyncState> = _syncState

    val players: Flow<List<Player>> = dao.players().map { list -> list.map { it.toModel() } }
    val schedule: Flow<List<ScheduleEntry>> = dao.schedule().map { list ->
        list.map { ScheduleEntry(it.idx, it.label, it.date, it.status == "past", it.official) }
    }
    val meta: Flow<Map<String, String>> = dao.meta().map { l -> l.associate { it.key to it.value } }
    val catalog: Flow<List<AttributeDef>> = meta.map { m ->
        m["catalog"]?.let { runCatching { json.decodeFromString(catalogSer, it) }.getOrNull() } ?: emptyList()
    }
    val loadedUpdates = dao.loadedUpdates()

    fun player(era: Era, id: String): Flow<Player?> = dao.player(era.key, id).map { it?.toModel() }
    fun history(id: String): Flow<List<HistoryPoint>> =
        dao.history(id).map { l -> l.map { HistoryPoint(it.updateId, it.ovr) } }
    fun movers(updateId: String): Flow<List<Mover>> = dao.movers(updateId).map { l ->
        l.map { Mover(it.playerId, it.name, it.team, it.positions.split('/').filter(String::isNotEmpty),
            it.oldRating, it.newRating) }
    }

    val isConfigured: Boolean get() = FirebaseApp.getApps(context).isNotEmpty()

    suspend fun sync(force: Boolean = false): SyncState = mutex.withLock {
        if (!isConfigured) return SyncState.NOT_CONFIGURED.also { _syncState.value = it }
        _syncState.value = SyncState.SYNCING
        val result = try {
            withTimeout(60_000) { withContext(Dispatchers.IO) { doSync(force) } }
            SyncState.OK
        } catch (e: Exception) {
            if (e is java.io.IOException || e.javaClass.simpleName.contains("Firestore")) SyncState.OFFLINE
            else SyncState.ERROR
        }
        _syncState.value = result
        result
    }

    private suspend fun doSync(force: Boolean) {
        val fs = FirebaseFirestore.getInstance()
        val meta = fs.document("meta/state").get().await().data ?: return
        val version = meta.num("version")
        if (!force && dao.metaValue("version")?.toIntOrNull() == version) {
            putMeta("lastSync" to System.currentTimeMillis().toString()); return
        }
        val catalog = (meta["catalog"] as? List<*>).orEmpty().mapNotNull { c ->
            (c as? Map<*, *>)?.let { AttributeDef(it["key"].str(), it["name"].str(), it["category"].str()) }
        }
        val updates = (meta["updates"] as? List<*>).orEmpty().map { it.str() }

        val currentVersion = meta.num("currentVersion")
        if (force || dao.metaValue("currentVersion")?.toIntOrNull() != currentVersion) {
            val cur = fs.document("current/latest").get().await().data
            val players = (cur?.get("players") as? List<*>).orEmpty().mapNotNull { (it as? Map<*, *>)?.toEntity(Era.CURRENT) }
            if (players.isNotEmpty()) dao.replaceEra(Era.CURRENT.key, players)
            val hist = fs.document("history/current").get().await().data
            val hUpdates = (hist?.get("updates") as? List<*>).orEmpty().map { it.str() }
            val rows = mutableListOf<HistoryEntity>()
            (hist?.get("players") as? Map<*, *>)?.forEach { (pid, vals) ->
                (vals as? List<*>)?.forEachIndexed { i, v ->
                    val o = (v as? Number)?.toInt()
                    if (o != null && i < hUpdates.size) rows += HistoryEntity(pid.str(), i, hUpdates[i], o)
                }
            }
            if (rows.isNotEmpty()) dao.replaceHistory(rows)
        }

        // movers: fetch updates we have not stored yet, and always refresh the latest one
        val latest = meta["latestUpdate"].str()
        val have = dao.loadedUpdateIds().toSet()
        for (id in updates) {
            if (id in have && id != latest && !force) continue
            val doc = fs.document("updates/$id").get().await().data ?: continue
            val movers = (doc["movers"] as? List<*>).orEmpty().mapNotNull { m ->
                (m as? Map<*, *>)?.let {
                    val old = (it["old"] as? Number)?.toInt() ?: return@let null
                    val new = (it["new"] as? Number)?.toInt() ?: return@let null
                    MoverEntity(id, it["id"].str(), it["n"].str(), it["t"].str(), it["p"].strList().joinToString("/"), old, new)
                }
            }
            dao.replaceMovers(id, doc["label"].str(), movers)
        }

        val erasVersion = meta.num("erasVersion")
        if (force || dao.metaValue("erasVersion")?.toIntOrNull() != erasVersion) {
            for (era in listOf(Era.CLASSIC, Era.ALLTIME)) {
                val d = fs.document("eras/${era.key}").get().await().data ?: continue
                val list = (d["players"] as? List<*>).orEmpty().mapNotNull { (it as? Map<*, *>)?.toEntity(era) }
                if (list.isNotEmpty()) dao.replaceEra(era.key, list)
            }
        }

        val schedule = (meta["schedule"] as? List<*>).orEmpty().mapIndexedNotNull { i, e ->
            (e as? Map<*, *>)?.let {
                ScheduleEntity(i, it["label"].str(), it["date"] as? String, it["status"].str(), it["official"] == true)
            }
        }
        if (schedule.isNotEmpty()) dao.replaceSchedule(schedule)

        putMeta(
            "version" to version.toString(),
            "currentVersion" to currentVersion.toString(),
            "erasVersion" to erasVersion.toString(),
            "catalog" to json.encodeToString(catalogSer, catalog),
            "updates" to json.encodeToString(stringList, updates),
            "latestUpdate" to latest,
            "generatedAt" to meta["generatedAt"].str(),
            "lastSync" to System.currentTimeMillis().toString(),
        )
    }

    private suspend fun putMeta(vararg pairs: Pair<String, String>) =
        dao.putMeta(pairs.map { MetaEntity(it.first, it.second) })

    private fun Map<*, *>.toEntity(era: Era): PlayerEntity? {
        val id = this["id"] as? String ?: return null
        val ovr = (this["o"] as? Number)?.toInt() ?: return null
        val attrs = (this["a"] as? List<*>)?.map { (it as? Number)?.toInt() }
        val deltas = (this["ad"] as? List<*>)?.map { (it as? Number)?.toInt() ?: 0 }
        return PlayerEntity(
            era = era.key, id = id, name = this["n"].str(), team = this["t"].str(),
            positions = this["p"].strList().joinToString("/"), ovr = ovr,
            ovrDiff = (this["d"] as? Number)?.toInt(),
            attrs = attrs?.let { json.encodeToString(intList, it) },
            deltas = deltas?.let { json.encodeToString(intList, it) },
            potential = this["pot"] as? String,
            rookieGame = this["rg"] as? String, rookieRating = (this["rr"] as? Number)?.toInt(),
            rookieStatus = this["rs"] as? String,
        )
    }

    private fun PlayerEntity.toModel() = Player(
        era = Era.of(era), id = id, name = name, team = team,
        positions = positions.split('/').filter(String::isNotEmpty), ovr = ovr, ovrDiff = ovrDiff,
        attrs = attrs?.let { runCatching { json.decodeFromString(intList, it) }.getOrNull() } ?: emptyList(),
        deltas = deltas?.let { runCatching { json.decodeFromString(intList, it).map { d -> d ?: 0 } }.getOrNull() },
        potential = potential, rookieGame = rookieGame, rookieRating = rookieRating, rookieStatus = rookieStatus,
    )

    private fun Map<String, Any?>.num(key: String) = (this[key] as? Number)?.toInt() ?: 0
    private fun Any?.str() = this?.toString() ?: ""
    private fun Any?.strList() = (this as? List<*>).orEmpty().map { it.toString() }
}
