package com.watchdog.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One raw event copied from UsageStatsManager. Android keeps these only for a few days,
 * so they are stored here as the source of truth; all metrics are derived from them.
 *
 * Empty strings instead of nulls so the unique index also dedupes screen/keyguard events.
 */
@Entity(
    tableName = "usage_event",
    indices = [Index(value = ["timestamp", "type", "packageName", "className"], unique = true)],
)
data class UsageEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    /** One of [com.watchdog.app.metrics.EventType]. */
    val type: Int,
    val packageName: String = "",
    val className: String = "",
)
