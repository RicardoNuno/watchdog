package com.watchdog.app

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import com.watchdog.app.data.WatchdogDatabase
import com.watchdog.app.monitor.IngestWorker
import com.watchdog.app.monitor.UsageIngestor
import com.watchdog.app.rules.RulesRepository

class WatchdogApp : Application() {
    val database by lazy { WatchdogDatabase.create(this) }
    val ingestor by lazy { UsageIngestor(this, database.usageEventDao()) }
    val rules by lazy { RulesRepository(database) }

    /** For short writes that must finish after the screen that started them closes. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        IngestWorker.schedule(this)
    }
}
