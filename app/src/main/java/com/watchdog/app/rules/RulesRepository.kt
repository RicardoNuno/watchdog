package com.watchdog.app.rules

import androidx.room.withTransaction
import com.watchdog.app.data.AppRule
import com.watchdog.app.data.Profile
import com.watchdog.app.data.RuleChange
import com.watchdog.app.data.WatchdogDatabase

/** A wished-for value for one setting. */
data class Edit(val kind: ChangeKind, val packageName: String = "", val newValue: String)

/**
 * Applies rule edits. Before setup is finished everything applies at once. After that, tightening
 * applies at once and loosening becomes a pending change that can be confirmed after 72 h.
 * Every change is logged in rule_change.
 */
class RulesRepository(private val db: WatchdogDatabase, private val clock: () -> Long = System::currentTimeMillis) {

    private val dao = db.rulesDao()

    val profile = dao.profile()
    val appRules = dao.appRules()
    val pending = dao.pending()

    /** Saves setup choices in one go and marks setup done. */
    suspend fun completeSetup(goal: String, rules: List<AppRule>, batchTimes: BatchTimes) = db.withTransaction {
        val now = clock()
        dao.upsertProfile(Profile(goal = goal, batchTimes = Strictness.encodeTimes(batchTimes), setupDoneAt = now))
        dao.upsertAppRules(rules)
        dao.insertChanges(
            listOf(RuleChange(requestedAt = now, kind = "SETUP", oldValue = "", newValue = "${rules.size} apps", status = ChangeStatus.APPLIED.name, effectiveAt = now, resolvedAt = now)),
        )
    }

    /** @return ids of the changes that became pending (loosening). */
    suspend fun request(edits: List<Edit>): List<Long> = db.withTransaction {
        val now = clock()
        val profile = dao.profileNow() ?: error("setup not done")
        val rules = dao.appRulesNow().associateBy { it.packageName }
        val applied = mutableListOf<RuleChange>()
        val pending = mutableListOf<RuleChange>()
        var newProfile = profile
        val newRules = mutableMapOf<String, AppRule>()

        for (e in edits) {
            val rule = rules[e.packageName] ?: AppRule(e.packageName, AppMode.NORMAL.name, realtime = false)
            val old = when (e.kind) {
                ChangeKind.APP_MODE -> rule.mode
                ChangeKind.REALTIME -> rule.realtime.toString()
                ChangeKind.BATCH_TIMES -> profile.batchTimes
                ChangeKind.GOAL -> profile.goal
            }
            if (old == e.newValue) continue
            // A new request replaces any earlier pending one for the same setting.
            val superseded = dao.pendingFor(e.kind.name, e.packageName).map { it.id }
            if (superseded.isNotEmpty()) dao.resolve(superseded, ChangeStatus.CANCELLED.name, now)

            if (Strictness.isLoosening(e.kind, old, e.newValue)) {
                pending += RuleChange(
                    requestedAt = now, kind = e.kind.name, packageName = e.packageName,
                    oldValue = old, newValue = e.newValue, status = ChangeStatus.PENDING.name,
                    effectiveAt = now + Strictness.WAIT_MS,
                )
            } else {
                applied += RuleChange(
                    requestedAt = now, kind = e.kind.name, packageName = e.packageName,
                    oldValue = old, newValue = e.newValue, status = ChangeStatus.APPLIED.name,
                    effectiveAt = now, resolvedAt = now,
                )
                when (e.kind) {
                    ChangeKind.APP_MODE -> newRules[e.packageName] = (newRules[e.packageName] ?: rule).copy(mode = e.newValue)
                    ChangeKind.REALTIME -> newRules[e.packageName] = (newRules[e.packageName] ?: rule).copy(realtime = e.newValue.toBoolean())
                    ChangeKind.BATCH_TIMES -> newProfile = newProfile.copy(batchTimes = e.newValue)
                    ChangeKind.GOAL -> newProfile = newProfile.copy(goal = e.newValue)
                }
            }
        }
        if (newProfile != profile) dao.upsertProfile(newProfile)
        if (newRules.isNotEmpty()) dao.upsertAppRules(newRules.values.toList())
        if (applied.isNotEmpty()) dao.insertChanges(applied)
        if (pending.isEmpty()) emptyList() else dao.insertChanges(pending)
    }

    /** Applies a pending change once its wait is over. @return false if it is not ready. */
    suspend fun confirm(id: Long): Boolean = db.withTransaction {
        val now = clock()
        val c = dao.change(id) ?: return@withTransaction false
        if (c.status != ChangeStatus.PENDING.name || now < c.effectiveAt) return@withTransaction false
        val kind = ChangeKind.valueOf(c.kind)
        when (kind) {
            ChangeKind.APP_MODE, ChangeKind.REALTIME -> {
                val rule = dao.appRulesNow().firstOrNull { it.packageName == c.packageName }
                    ?: AppRule(c.packageName, AppMode.NORMAL.name, realtime = false)
                dao.upsertAppRules(
                    listOf(if (kind == ChangeKind.APP_MODE) rule.copy(mode = c.newValue) else rule.copy(realtime = c.newValue.toBoolean())),
                )
            }
            ChangeKind.BATCH_TIMES -> dao.upsertProfile(dao.profileNow()!!.copy(batchTimes = c.newValue))
            ChangeKind.GOAL -> dao.upsertProfile(dao.profileNow()!!.copy(goal = c.newValue))
        }
        dao.resolve(listOf(id), ChangeStatus.APPLIED.name, now)
        true
    }

    suspend fun cancel(ids: List<Long>) = dao.resolve(ids, ChangeStatus.CANCELLED.name, clock())
}
