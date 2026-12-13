package com.watchdog.app.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey

/**
 * One intervention and how the user answered it.
 * kind: BYPASS_SHOWN, BYPASS_CONTINUED, BYPASS_BACK, TIMEBOX_ENDED, LOCKED, NEW_INTENTION, SCREEN_OFF_HOME.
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
}
