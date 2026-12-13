package com.watchdog.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.watchdog.app.metrics.DayMetrics
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MonitorScreen(state: MonitorState, onGrantAccess: () -> Unit, modifier: Modifier = Modifier) {
    when {
        !state.hasUsageAccess -> UsageAccessPrompt(onGrantAccess, modifier)
        state.today == null -> Column(modifier.fillMaxSize().padding(24.dp)) { CircularProgressIndicator() }
        else -> TodayList(state, state.today, modifier)
    }
}

@Composable
private fun UsageAccessPrompt(onGrantAccess: () -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Usage access needed", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Watchdog reads which apps you open and when the screen turns on, to log pick-ups, " +
                "app opens and screen time. Nothing leaves this phone.",
        )
        Button(onClick = onGrantAccess) { Text("Open Usage access settings") }
    }
}

@Composable
private fun TodayList(state: MonitorState, m: DayMetrics, modifier: Modifier) {
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        item {
            Text("Today", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp))
            Stat("Pick-ups (screen on)", m.pickups.toString())
            Stat("Unlocks", m.unlocks.toString())
            Stat("App opens", m.appOpens.toString())
            Stat("Screen time", formatDuration(m.screenOnMs))
            Stat("Time in apps", formatDuration(m.appTimeMs))
            Stat("Sessions with apps", m.sessionsWithApps.toString())
            Stat("App switches / session", String.format(Locale.getDefault(), "%.1f", m.avgSwitchesPerSession))
            Text(
                "Last sync: " + if (state.lastSync == 0L) "never"
                else DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(state.lastSync)),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            HorizontalDivider()
            Text("Apps", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 8.dp))
        }
        items(m.apps, key = { it.packageName }) { app ->
            Stat(
                label = state.labels[app.packageName] ?: app.packageName,
                value = "${formatDuration(app.timeMs)} · ${app.opens}×",
            )
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun formatDuration(ms: Long): String {
    val min = ms / 60_000
    return if (min < 60) "$min min" else "${min / 60} h ${min % 60} min"
}
