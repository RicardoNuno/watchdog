package com.watchdog.app.today

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.watchdog.app.WatchdogApp
import com.watchdog.app.metrics.AppUsage
import com.watchdog.app.metrics.DayMetrics
import com.watchdog.app.metrics.Today
import com.watchdog.app.monitor.UsageAccess
import com.watchdog.app.rules.AppMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

data class TodayApp(val usage: AppUsage, val label: String, val flagged: Boolean)

data class TodayState(
    val hasUsageAccess: Boolean = true,
    val metrics: DayMetrics? = null,
    val emptyChecks: Int = 0,
    val bypassShown: Int = 0,
    val bypassContinued: Int = 0,
    val apps: List<TodayApp> = emptyList(),
)

class TodayViewModel(app: Application) : AndroidViewModel(app) {

    private val watchdog = app as WatchdogApp
    private val db = watchdog.database
    private val _state = MutableStateFlow(TodayState())
    val state: StateFlow<TodayState> = _state
    private var job: Job? = null

    /** Called when the screen is shown: sync once, then compute today. Nothing runs while it is hidden. */
    fun refresh() {
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            val ctx = getApplication<Application>()
            if (!UsageAccess.isGranted(ctx)) {
                _state.value = TodayState(hasUsageAccess = false)
                return@launch
            }
            watchdog.ingestor.ingest()
            _state.value = withContext(Dispatchers.Default) { compute() }
        }
    }

    private suspend fun compute(): TodayState {
        val ctx = getApplication<Application>()
        val zone = ZoneId.systemDefault()
        val midnight = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val metrics = Today.compute(ctx, db.usageEventDao())
        val flagged = db.rulesDao().appRulesNow().filter { it.mode == AppMode.FLAGGED.name }.map { it.packageName }.toSet()
        val pm = ctx.packageManager
        // Only apps the user can open; system components (sign-in screens, services) mean nothing here.
        val apps = metrics.apps.filter { (it.timeMs >= 60_000 || it.opens > 0) && pm.getLaunchIntentForPackage(it.packageName) != null }.map { u ->
            val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(u.packageName, 0)).toString() }.getOrDefault(u.packageName)
            TodayApp(u, label, u.packageName in flagged)
        }
        return TodayState(
            hasUsageAccess = true,
            metrics = metrics,
            emptyChecks = db.launchDao().emptyChecksSince(midnight),
            bypassShown = db.interventionDao().countSince("BYPASS_SHOWN", midnight),
            bypassContinued = db.interventionDao().countSince("BYPASS_CONTINUED", midnight),
            apps = apps,
        )
    }
}
