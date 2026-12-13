package com.watchdog.app.metrics

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.watchdog.app.data.UsageEventDao
import java.time.LocalDate
import java.time.ZoneId

/** Today's metrics from stored events. Cheap enough to run on every screen show. */
object Today {
    private const val LEAD_IN_MS = 6 * 60 * 60 * 1000L

    suspend fun compute(context: Context, dao: UsageEventDao): DayMetrics {
        val zone = ZoneId.systemDefault()
        val from = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()
        // Read a little before midnight to know what was on screen at the start of the day.
        val events = dao.between(from - LEAD_IN_MS, now).map { Event(it.timestamp, it.type, it.packageName, it.className) }
        return UsageMetrics.compute(events, from, now, excludedPackages(context))
    }

    /** Home screens and system UI are where you go between apps, not app use. */
    fun excludedPackages(context: Context): Set<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return context.packageManager.queryIntentActivities(home, PackageManager.MATCH_DEFAULT_ONLY)
            .map { it.activityInfo.packageName }.toSet() + "com.android.systemui"
    }
}
