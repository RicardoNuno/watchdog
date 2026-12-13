package com.watchdog.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface UsageEventDao {
    /** One transaction for the whole batch; overlapping re-reads are ignored by the unique index. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(events: List<UsageEventEntity>)

    @Query("SELECT * FROM usage_event WHERE timestamp >= :from AND timestamp < :to ORDER BY timestamp, id")
    suspend fun between(from: Long, to: Long): List<UsageEventEntity>
}
