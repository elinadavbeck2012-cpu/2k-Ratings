package com.ratings2k.tracker.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [PlayerEntity::class, ScheduleEntity::class, MoverEntity::class,
        LoadedUpdateEntity::class, HistoryEntity::class, MetaEntity::class],
    version = 1, exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): RatingsDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "ratings.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
