package com.watchdog.app.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watchdog.app.ui.components.Body
import com.watchdog.app.ui.components.H1
import com.watchdog.app.ui.components.PrimaryButton
import com.watchdog.app.ui.components.Small
import com.watchdog.app.ui.components.Stack
import com.watchdog.app.ui.components.WdScreen
import com.watchdog.app.ui.theme.Wd
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Today · usage */
@Composable
fun TodayScreen(state: TodayState, onGrantAccess: () -> Unit) {
    val m = state.metrics
    WdScreen(gap = 18.dp) {
        Stack(gap = 4.dp) {
            Small(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")))
            H1("Today")
        }
        when {
            !state.hasUsageAccess -> Stack(gap = 16.dp) {
                Body("Watchdog needs Usage access to count pick-ups, app opens and screen time. Nothing leaves this phone.")
                PrimaryButton("Open Usage access settings", onClick = onGrantAccess)
            }
            m == null -> Unit
            else -> {
                val tiles = listOf(
                    m.pickups.toString() to "Pick-ups",
                    hoursMinutes(m.screenOnMs) to "Screen time",
                    m.appOpens.toString() to "App opens",
                    state.emptyChecks.toString() to "Empty checks",
                    String.format(Locale.getDefault(), "%.1f", m.avgSwitchesPerSession) to "Switches / session",
                    "${state.bypassShown} · ${state.bypassContinued}" to "Bypass prompts · continued",
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    tiles.chunked(2).forEach { row ->
                        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { (value, label) -> StatTile(value, label, Modifier.weight(1f).fillMaxHeight()) }
                        }
                    }
                }
                if (state.apps.isNotEmpty()) AppList(state.apps)
                Text("Stored on this phone only.", style = Wd.small, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(Wd.surface)
            .border(1.dp, Wd.line, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Wd.ink)
        Text(label, style = Wd.small)
    }
}

@Composable
private fun AppList(apps: List<TodayApp>) {
    val max = apps.maxOf { it.usage.timeMs }.coerceAtLeast(1)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Wd.surface)
            .border(1.dp, Wd.line, RoundedCornerShape(16.dp)),
    ) {
        apps.forEachIndexed { i, a ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Wd.line))
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(a.label, fontSize = 15.sp, color = Wd.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (a.flagged) FlaggedBadge()
                    }
                    Text("${minutes(a.usage.timeMs)} · ${a.usage.opens}×", fontSize = 15.sp, color = Wd.muted, textAlign = TextAlign.End)
                }
                Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Wd.tint)) {
                    Box(
                        Modifier.fillMaxWidth(a.usage.timeMs.toFloat() / max).height(6.dp).clip(RoundedCornerShape(3.dp))
                            .background(if (a.flagged) Wd.flag else Wd.accent),
                    )
                }
            }
        }
    }
}

@Composable
private fun FlaggedBadge() = Text(
    "Flagged", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Wd.flag,
    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Wd.flagTint).padding(horizontal = 8.dp, vertical = 3.dp),
)

/** "47 min" or "2 h 05", as in the wireframe. */
private fun hoursMinutes(ms: Long): String {
    val min = ms / 60_000
    return if (min < 60) "$min min" else "${min / 60} h %02d".format(min % 60)
}

private fun minutes(ms: Long) = "${ms / 60_000} min"
