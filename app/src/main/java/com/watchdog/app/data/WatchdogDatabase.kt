package com.watchdog.app.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [UsageEventEntity::class, AppRule::class, Profile::class, RuleChange::class, Launch::class],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class WatchdogDatabase : RoomDatabase() {
    abstract fun usageEventDao(): UsageEventDao
    abstract fun rulesDao(): RulesDao
    abstract fun launchDao(): LaunchDao

    companion object {
        fun create(context: Context): WatchdogDatabase =
            Room.databaseBuilder(context, WatchdogDatabase::class.java, "watchdog.db").build()
    }
}
