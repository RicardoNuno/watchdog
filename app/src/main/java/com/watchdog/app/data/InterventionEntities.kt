package com.watchdog.app.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * One intervention and how the user answered it.
 * kind: BYPASS_SHOWN, BYPASS_CONTINUED, BYPASS_BACK, TIMEBOX_ENDED, LOCKED, NEW_INTENTION, SCREEN_OFF_HOME,
 * CLOSED (time ended while minimised), ENDED_REOPENED (a closed app tapped in Recents),
 * REOPEN_SHOWN, REOPEN_CONTINUED, REOPEN_BACK (the same app opened again within 30 min).
 */
@Entity(tableName = "intervention")
data class Intervention(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val kind: String,
    val packageName: String = "",
    val detail: String = "",
)

@Dao
interface InterventionDao {
    @Insert
    suspend fun insert(i: Intervention)

    @Query("SELECT COUNT(*) FROM intervention WHERE kind = :kind AND timestamp >= :since")
    suspend fun countSince(kind: String, since: Long): Int
}
