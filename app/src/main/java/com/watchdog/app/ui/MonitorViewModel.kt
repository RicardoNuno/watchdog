package com.watchdog.app.ui

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.watchdog.app.WatchdogApp
import com.watchdog.app.metrics.DayMetrics
import com.watchdog.app.metrics.Event
import com.watchdog.app.metrics.UsageMetrics
import com.watchdog.app.monitor.UsageAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

data class MonitorState(
    val hasUsageAccess: Boolean = true,
    val loading: Boolean = true,
    val today: DayMetrics? = null,
    val labels: Map<String, String> = emptyMap(),
    val lastSync: Long = 0L,
)

class MonitorViewModel(app: Application) : AndroidViewModel(app) {

    private val watchdog = app as WatchdogApp
    private val dao = watchdog.database.usageEventDao()
    private val _state = MutableStateFlow(MonitorState())
    val state: StateFlow<MonitorState> = _state
    private var job: Job? = null

    /** Called when the screen is shown: sync once, then compute today. */
    fun refresh() {
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            val ctx = getApplication<Application>()
            if (!UsageAccess.isGranted(ctx)) {
                _state.value = MonitorState(hasUsageAccess = false, loading = false)
                return@launch
            }
            _state.value = _state.value.copy(hasUsageAccess = true, loading = true)
            watchdog.ingestor.ingest()
            val (metrics, labels) = withContext(Dispatchers.Default) { computeToday() }
            _state.value = MonitorState(
                hasUsageAccess = true,
                loading = false,
                today = metrics,
                labels = labels,
                lastSync = watchdog.ingestor.lastSync,
            )
        }
    }

    private suspend fun computeToday(): Pair<DayMetrics, Map<String, String>> {
        val ctx = getApplication<Application>()
        val zone = ZoneId.systemDefault()
        val from = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()
        // Read a little before midnight to know what was on screen at the start of the day.
        val events = dao.between(from - LEAD_IN_MS, now)
            .map { Event(it.timestamp, it.type, it.packageName, it.className) }
        val metrics = UsageMetrics.compute(events, from, now, excludedPackages())
        val pm = ctx.packageManager
        val labels = metrics.apps.associate { app ->
            app.packageName to runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(app.packageName, 0)).toString()
            }.getOrDefault(app.packageName)
        }
        return metrics to labels
    }

    /** Home screens and system UI are where you go between apps, not app use. */
    private fun excludedPackages(): Set<String> {
        val pm = getApplication<Application>().packageManager
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launchers = pm.queryIntentActivities(home, PackageManager.MATCH_DEFAULT_ONLY)
            .map { it.activityInfo.packageName }
        return launchers.toSet() + "com.android.systemui"
    }

    private companion object {
        const val LEAD_IN_MS = 6 * 60 * 60 * 1000L
    }
}
