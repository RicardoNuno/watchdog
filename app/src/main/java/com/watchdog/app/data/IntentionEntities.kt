package com.watchdog.app.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query

/** One use of the launcher: an intention with a time box, a Direct app, or an empty check. */
@Entity(tableName = "launch")
data class Launch(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    /** INTENTION, DIRECT or EMPTY_CHECK. */
    val kind: String,
    val intention: String = "",
    /** Best match the engine offered, "" when none. */
    val suggestedPackage: String = "",
    /** App actually opened, "" for an empty check. */
    val packageName: String = "",
    val timeboxMinutes: Int = 0,
)

@Dao
interface LaunchDao {
    @Insert
    suspend fun insert(launch: Launch): Long

    @Query("SELECT COUNT(*) FROM launch WHERE kind = 'EMPTY_CHECK' AND timestamp >= :since")
    suspend fun emptyChecksSince(since: Long): Int
}
