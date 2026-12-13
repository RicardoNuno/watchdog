package com.watchdog.app.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [UsageEventEntity::class, AppRule::class, Profile::class, RuleChange::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class WatchdogDatabase : RoomDatabase() {
    abstract fun usageEventDao(): UsageEventDao
    abstract fun rulesDao(): RulesDao

    companion object {
        fun create(context: Context): WatchdogDatabase =
            Room.databaseBuilder(context, WatchdogDatabase::class.java, "watchdog.db").build()
    }
}
