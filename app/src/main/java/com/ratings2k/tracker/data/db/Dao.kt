package com.ratings2k.tracker.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface RatingsDao {
    @Query("SELECT * FROM players")
    fun players(): Flow<List<PlayerEntity>>

    @Query("SELECT * FROM players WHERE era = :era AND id = :id LIMIT 1")
    fun player(era: String, id: String): Flow<PlayerEntity?>

    @Query("SELECT * FROM schedule ORDER BY idx")
    fun schedule(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM movers WHERE updateId = :updateId")
    fun movers(updateId: String): Flow<List<MoverEntity>>

    @Query("SELECT * FROM loaded_updates")
    fun loadedUpdates(): Flow<List<LoadedUpdateEntity>>

    @Query("SELECT id FROM loaded_updates")
    suspend fun loadedUpdateIds(): List<String>

    @Query("SELECT * FROM history WHERE playerId = :playerId ORDER BY idx")
    fun history(playerId: String): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM meta")
    fun meta(): Flow<List<MetaEntity>>

    @Query("SELECT value FROM meta WHERE `key` = :key")
    suspend fun metaValue(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putMeta(items: List<MetaEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putPlayers(items: List<PlayerEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSchedule(items: List<ScheduleEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putMovers(items: List<MoverEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putLoaded(item: LoadedUpdateEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putHistory(items: List<HistoryEntity>)

    @Query("DELETE FROM players WHERE era = :era") suspend fun clearEra(era: String)
    @Query("DELETE FROM schedule") suspend fun clearSchedule()
    @Query("DELETE FROM history") suspend fun clearHistory()
    @Query("DELETE FROM movers WHERE updateId = :id") suspend fun clearMovers(id: String)

    @Transaction
    suspend fun replaceEra(era: String, items: List<PlayerEntity>) { clearEra(era); putPlayers(items) }

    @Transaction
    suspend fun replaceSchedule(items: List<ScheduleEntity>) { clearSchedule(); putSchedule(items) }

    @Transaction
    suspend fun replaceHistory(items: List<HistoryEntity>) { clearHistory(); putHistory(items) }

    @Transaction
    suspend fun replaceMovers(id: String, label: String, items: List<MoverEntity>) {
        clearMovers(id); putMovers(items); putLoaded(LoadedUpdateEntity(id, label, items.size))
    }
}
