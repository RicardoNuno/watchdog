package com.watchdog.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RulesDao {
    @Query("SELECT * FROM profile WHERE id = 1")
    fun profile(): Flow<Profile?>

    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun profileNow(): Profile?

    @Upsert
    suspend fun upsertProfile(profile: Profile)

    @Query("SELECT * FROM app_rule")
    fun appRules(): Flow<List<AppRule>>

    @Query("SELECT * FROM app_rule")
    suspend fun appRulesNow(): List<AppRule>

    @Upsert
    suspend fun upsertAppRules(rules: List<AppRule>)

    @Insert
    suspend fun insertChanges(changes: List<RuleChange>): List<Long>

    @Query("SELECT * FROM rule_change WHERE status = 'PENDING' ORDER BY requestedAt")
    fun pending(): Flow<List<RuleChange>>

    @Query("SELECT * FROM rule_change WHERE status = 'PENDING' AND kind = :kind AND packageName = :pkg")
    suspend fun pendingFor(kind: String, pkg: String): List<RuleChange>

    @Query("SELECT * FROM rule_change WHERE id = :id")
    suspend fun change(id: Long): RuleChange?

    @Query("UPDATE rule_change SET status = :status, resolvedAt = :at WHERE id IN (:ids)")
    suspend fun resolve(ids: List<Long>, status: String, at: Long)

    @Query("SELECT packageName, COUNT(*) AS opens FROM usage_event WHERE type = 1 AND timestamp >= :since GROUP BY packageName")
    suspend fun resumeCounts(since: Long): List<PackageCount>
}

data class PackageCount(val packageName: String, val opens: Int)
