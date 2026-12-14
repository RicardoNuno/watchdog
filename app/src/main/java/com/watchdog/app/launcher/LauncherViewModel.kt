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
import com.watchdog.app.gate.Gate
import com.watchdog.app.gate.WatchdogAccessibilityService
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
    /** Bumped each time setup is checked, so the screen re-acts on every show, not only on change. */
    var checks by mutableIntStateOf(0)
        private set

    /** null until known. */
    var setupDone by mutableStateOf<Boolean?>(null)
        private set

    private var candidates: List<Candidate> = emptyList()

    /** Runs when the launcher is shown: reload apps, rules and today's line. */
    fun refresh() {
        viewModelScope.launch {
            val profile = db.rulesDao().profileNow()
            goal = profile?.goal.orEmpty()
            val done = profile?.setupDoneAt != null
            setupDone = done
            checks++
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
        loadPastIntentions()
    }

    /** The app is named but nothing says what for: it won't open until the purpose is added. */
    val needsPurpose: Boolean
        get() = matches.getOrNull(selected)?.let { it.named && !IntentEngine.hasPurpose(intention, it.label) } ?: false

    /** Earlier purposes for the app, offered as one-tap choices when the purpose is missing. */
    var pastIntentions by mutableStateOf<List<String>>(emptyList())
        private set
    private var pastFor: String? = null

    fun select(i: Int) {
        selected = i
        loadPastIntentions()
    }

    private fun loadPastIntentions() {
        val m = matches.getOrNull(selected)
        if (m?.packageName == pastFor) return
        pastFor = m?.packageName
        pastIntentions = emptyList()
        if (m == null || !m.named) return
        viewModelScope.launch {
            pastIntentions = db.launchDao().recentIntentions(m.packageName, 6)
                .filter { IntentEngine.hasPurpose(it, m.label) }.take(3)
        }
    }

    var goal by mutableStateOf("")
        private set

    /** "Your time for X ended": shown once, after a closed app was tapped in Recents. */
    var endedLabel by mutableStateOf<String?>(null)

    /** Bumped on every reset so the screen can drop focus and close the keyboard. */
    var resets by mutableIntStateOf(0)
        private set

    fun reset() {
        resets++
        intention = ""
        matches = emptyList()
        pastFor = null
        pastIntentions = emptyList()
        timebox = TIMEBOX_OPTIONS.first()
    }

    /**
     * Opens the chosen app, or, if it was opened through the launcher in the last 30 minutes,
     * hands a [Reopen] to [onReopen] so a code is asked first.
     */
    fun openSelected(onOpen: (String) -> Unit, onReopen: (Reopen) -> Unit) {
        val m = matches.getOrNull(selected) ?: return
        if (needsPurpose) return
        val open = Opening(m.packageName, intention.trim(), matches.first().packageName, timebox)
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val today = db.launchDao().opensSince(m.packageName, startOfDay(now))
            val recent = Gate.recentOpens(today, now)
            if (recent.isEmpty()) {
                start(getApplication(), open)
                onOpen(m.packageName)
            } else {
                val flagged = db.rulesDao().appRulesNow().any { it.packageName == m.packageName && it.mode == AppMode.FLAGGED.name }
                onReopen(
                    Reopen(
                        open, m.label, flagged,
                        timesInWindow = recent.size + 1,
                        minutes = ((now - recent.min()) / 60_000L).toInt().coerceAtLeast(1),
                        codeLength = Gate.reopenCodeLength(today.size, flagged),
                    ),
                )
            }
        }
    }

    fun openDirect(pkg: String) {
        viewModelScope.launch { db.launchDao().insert(Launch(timestamp = System.currentTimeMillis(), kind = "DIRECT", packageName = pkg)) }
    }

    /** Nothing to do: log it and lock the phone, so an empty check ends at once. */
    fun emptyCheck() {
        val launch = Launch(timestamp = System.currentTimeMillis(), kind = "EMPTY_CHECK", intention = intention.trim())
        viewModelScope.launch { db.launchDao().insert(launch) }
        reset()
        WatchdogAccessibilityService.instance?.lockNow()
    }

    companion object {
        val TIMEBOX_OPTIONS = listOf(3, 5, 10)

        /** Logs the launch and gives the app its time box. Used directly and after a reopen code. */
        fun start(app: Application, o: Opening) {
            val now = System.currentTimeMillis()
            val launch = Launch(
                timestamp = now, kind = "INTENTION", intention = o.intention,
                suggestedPackage = o.suggested, packageName = o.packageName, timeboxMinutes = o.minutes,
            )
            (app as WatchdogApp).scope.launch { app.database.launchDao().insert(launch) }
            Timeboxes.put(app, Timebox(o.packageName, o.intention, o.minutes, now + o.minutes * 60_000L))
        }

        private fun startOfDay(now: Long): Long =
            java.util.Calendar.getInstance().apply {
                timeInMillis = now
                set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis

        /** From this pick-up of the day on, the launcher also shows the goal. */
        const val GOAL_AFTER_PICKUPS = 20
    }
}

/** An app about to be opened with an intention and a time box. */
data class Opening(val packageName: String, val intention: String, val suggested: String, val minutes: Int)

/** The same app opened again soon: what the reopen screen needs. */
data class Reopen(val opening: Opening, val label: String, val flagged: Boolean, val timesInWindow: Int, val minutes: Int, val codeLength: Int)
