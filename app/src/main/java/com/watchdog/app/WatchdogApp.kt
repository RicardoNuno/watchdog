package com.watchdog.app

import android.app.Application
import com.watchdog.app.data.WatchdogDatabase
import com.watchdog.app.monitor.IngestWorker
import com.watchdog.app.monitor.UsageIngestor
import com.watchdog.app.rules.RulesRepository

class WatchdogApp : Application() {
    val database by lazy { WatchdogDatabase.create(this) }
    val ingestor by lazy { UsageIngestor(this, database.usageEventDao()) }
    val rules by lazy { RulesRepository(database) }

    override fun onCreate() {
        super.onCreate()
        IngestWorker.schedule(this)
    }
}
