package com.watchdog.app.launcher

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.watchdog.app.WatchdogApp
import com.watchdog.app.data.Launch
import com.watchdog.app.gate.Timeboxes
import com.watchdog.app.gate.Timebox
import com.watchdog.app.metrics.Today
import com.watchdog.app.monitor.UsageAccess
import com.watchdog.app.rules.AppMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TodayLine(val pickups: Int, val screenOnMs: Long)

class LauncherViewModel(app: Application) : AndroidViewModel(app) {

    private val watchdog = app as WatchdogApp
    private val db = watchdog.database

    var intention by mutableStateOf("")
        private set
    var matches by mutableStateOf<List<Match>>(emptyList())
        private set
    var selected by mutableIntStateOf(0)
    var timebox by mutableIntStateOf(TIMEBOX_OPTIONS.first())
    var direct by mutableStateOf<List<Candidate>>(emptyList())
        private set
    var today by mutableStateOf<TodayLine?>(null)
        private set
    /** null until known. */
    var setupDone by mutableStateOf<Boolean?>(null)
        private set

    private var candidates: List<Candidate> = emptyList()

    /** Runs when the launcher is shown: reload apps, rules and today's line. */
    fun refresh() {
        viewModelScope.launch {
            val profile = db.rulesDao().profileNow()
            val done = profile?.setupDoneAt != null
            setupDone = done
            if (!done) return@launch
            withContext(Dispatchers.Default) {
                val since = System.currentTimeMillis() - 14L * 24 * 60 * 60 * 1000
                val opens = db.rulesDao().resumeCounts(since).associate { it.packageName to it.opens }
                candidates = LaunchCatalog(getApplication()).candidates(opens)
            }
            val modes = db.rulesDao().appRulesNow().associate { it.packageName to it.mode }
            direct = candidates.filter { modes[it.packageName] == AppMode.DIRECT.name }
            updateMatches()
            val ctx = getApplication<Application>()
            today = if (UsageAccess.isGranted(ctx)) {
                watchdog.ingestor.ingest()
                Today.compute(ctx, db.usageEventDao()).let { TodayLine(it.pickups, it.screenOnMs) }
            } else null
        }
    }

    fun onIntention(text: String) {
        intention = text
        updateMatches()
    }

    private fun updateMatches() {
        matches = IntentEngine.match(intention, candidates)
        selected = 0
    }

    /** "Your time for X ended": shown once, after a closed app was tapped in Recents. */
    var endedLabel by mutableStateOf<String?>(null)

    /** Bumped on every reset so the screen can drop focus and close the keyboard. */
    var resets by mutableIntStateOf(0)
        private set

    fun reset() {
        resets++
        intention = ""
        matches = emptyList()
        timebox = TIMEBOX_OPTIONS.first()
    }

    /** @return the package to start, after logging the launch and storing the time box. */
    fun openSelected(): String? {
        val m = matches.getOrNull(selected) ?: return null
        val now = System.currentTimeMillis()
        val launch = Launch(
            timestamp = now, kind = "INTENTION", intention = intention.trim(),
            suggestedPackage = matches.first().packageName, packageName = m.packageName, timeboxMinutes = timebox,
        )
        viewModelScope.launch { db.launchDao().insert(launch) }
        Timeboxes.put(getApplication(), Timebox(m.packageName, intention.trim(), timebox, now + timebox * 60_000L))
        return m.packageName
    }

    fun openDirect(pkg: String) {
        viewModelScope.launch { db.launchDao().insert(Launch(timestamp = System.currentTimeMillis(), kind = "DIRECT", packageName = pkg)) }
    }

    fun emptyCheck() {
        viewModelScope.launch {
            db.launchDao().insert(Launch(timestamp = System.currentTimeMillis(), kind = "EMPTY_CHECK", intention = intention.trim()))
        }
        reset()
    }

    companion object {
        val TIMEBOX_OPTIONS = listOf(3, 5, 10)
    }
}
