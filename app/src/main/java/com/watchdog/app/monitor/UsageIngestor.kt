package com.watchdog.app.monitor

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import androidx.core.content.edit
import com.watchdog.app.data.UsageEventDao
import com.watchdog.app.data.UsageEventEntity
import com.watchdog.app.metrics.EventType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Copies new events from UsageStatsManager into Room. Runs on demand (app opened, periodic job):
 * no service and no listener stays alive, so the battery cost is one short read per run.
 */
class UsageIngestor(private val context: Context, private val dao: UsageEventDao) {

    private val mutex = Mutex()
    private val prefs = context.getSharedPreferences("ingest", Context.MODE_PRIVATE)

    val lastSync: Long get() = prefs.getLong(KEY_LAST, 0L)

    /** @return number of events read, or -1 without usage access. */
    suspend fun ingest(): Int = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!UsageAccess.isGranted(context)) return@withContext -1
            val usm = context.getSystemService(UsageStatsManager::class.java)
            val now = System.currentTimeMillis()
            val last = prefs.getLong(KEY_LAST, 0L)
            // First run: take everything the system still has. Later: re-read a short overlap,
            // since events can be flushed slightly late; duplicates are ignored on insert.
            val from = if (last == 0L) now - FIRST_RUN_LOOKBACK_MS else last - OVERLAP_MS

            val batch = ArrayList<UsageEventEntity>(256)
            val events = usm.queryEvents(from, now)
            val e = UsageEvents.Event() // reused: no allocation per event
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                val type = map(e.eventType) ?: continue
                val isApp = type <= EventType.APP_STOPPED
                batch += UsageEventEntity(
                    timestamp = e.timeStamp,
                    type = type,
                    packageName = if (isApp) e.packageName.orEmpty() else "",
                    className = if (isApp) e.className.orEmpty() else "",
                )
            }
            if (batch.isNotEmpty()) dao.insertAll(batch)
            prefs.edit { putLong(KEY_LAST, now) }
            batch.size
        }
    }

    private fun map(androidType: Int): Int? = when (androidType) {
        UsageEvents.Event.ACTIVITY_RESUMED -> EventType.APP_RESUMED
        UsageEvents.Event.ACTIVITY_PAUSED -> EventType.APP_PAUSED
        UsageEvents.Event.ACTIVITY_STOPPED -> EventType.APP_STOPPED
        UsageEvents.Event.SCREEN_INTERACTIVE -> EventType.SCREEN_ON
        UsageEvents.Event.SCREEN_NON_INTERACTIVE -> EventType.SCREEN_OFF
        UsageEvents.Event.KEYGUARD_HIDDEN -> EventType.UNLOCK
        UsageEvents.Event.KEYGUARD_SHOWN -> EventType.LOCK
        UsageEvents.Event.DEVICE_SHUTDOWN -> EventType.DEVICE_SHUTDOWN
        UsageEvents.Event.DEVICE_STARTUP -> EventType.DEVICE_STARTUP
        else -> null
    }

    private companion object {
        const val KEY_LAST = "last_sync"
        const val OVERLAP_MS = 10 * 60 * 1000L
        const val FIRST_RUN_LOOKBACK_MS = 14 * 24 * 60 * 60 * 1000L
    }
}
