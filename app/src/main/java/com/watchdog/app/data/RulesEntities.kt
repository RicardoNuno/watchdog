package com.watchdog.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** How one app opens and whether it notifies in real time. Apps without a row are NORMAL, batched. */
@Entity(tableName = "app_rule")
data class AppRule(
    @PrimaryKey val packageName: String,
    /** [com.watchdog.app.rules.AppMode] name. */
    val mode: String,
    val realtime: Boolean,
)

/** Single row (id = 1). */
@Entity(tableName = "profile")
data class Profile(
    @PrimaryKey val id: Int = 1,
    val goal: String,
    /** Encoded with [com.watchdog.app.rules.Strictness.encodeTimes]. */
    val batchTimes: String,
    val setupDoneAt: Long? = null,
)

/** Every rule change, applied or pending. Doubles as the change log. */
@Entity(tableName = "rule_change")
data class RuleChange(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val requestedAt: Long,
    /** [com.watchdog.app.rules.ChangeKind] name. */
    val kind: String,
    val packageName: String = "",
    val oldValue: String,
    val newValue: String,
    /** [com.watchdog.app.rules.ChangeStatus] name. */
    val status: String,
    /** When a pending change may be confirmed; equals [requestedAt] for immediate ones. */
    val effectiveAt: Long,
    val resolvedAt: Long? = null,
)
