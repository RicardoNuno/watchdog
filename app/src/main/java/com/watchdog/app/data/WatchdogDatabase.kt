package com.watchdog.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [UsageEventEntity::class], version = 1, exportSchema = true)
abstract class WatchdogDatabase : RoomDatabase() {
    abstract fun usageEventDao(): UsageEventDao

    companion object {
        fun create(context: Context): WatchdogDatabase =
            Room.databaseBuilder(context, WatchdogDatabase::class.java, "watchdog.db").build()
    }
}
