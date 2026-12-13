package com.watchdog.app.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query

/** A notification held for a batch. Also how a re-post at release time is told apart from an update. */
@Entity(tableName = "held_notification")
data class HeldNotification(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val notificationKey: String,
    val packageName: String,
    val heldAt: Long,
    val releaseAt: Long,
    val releasedAt: Long? = null,
)

@Dao
interface HeldDao {
    @Insert
    suspend fun insert(h: HeldNotification)

    @Query("SELECT * FROM held_notification WHERE releasedAt IS NULL")
    suspend fun open(): List<HeldNotification>

    @Query("UPDATE held_notification SET releasedAt = :at WHERE notificationKey = :key AND releasedAt IS NULL")
    suspend fun release(key: String, at: Long)
}
