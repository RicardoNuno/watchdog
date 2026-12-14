package com.watchdog.app.launcher

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watchdog.app.ui.components.Card
import com.watchdog.app.ui.components.Chips
import com.watchdog.app.ui.components.H1
import com.watchdog.app.ui.components.LinkButton
import com.watchdog.app.ui.components.Note
import com.watchdog.app.ui.components.PrimaryButton
import com.watchdog.app.ui.components.Small
import com.watchdog.app.ui.components.Stack
import com.watchdog.app.ui.components.AppIcon
import com.watchdog.app.ui.components.WdChip
import com.watchdog.app.ui.components.WdField
import com.watchdog.app.ui.theme.Wd
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Launcher · "What do you want to do?" */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LauncherScreen(vm: LauncherViewModel, onOpen: (String) -> Unit, onReopen: (Reopen) -> Unit, onStats: () -> Unit, onSettings: () -> Unit) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val typing = WindowInsets.isImeVisible
    // Home, Back or leaving the launcher: start clean, keyboard closed.
    LaunchedEffect(vm.resets) {
        focus.clearFocus(force = true)
        keyboard?.hide()
    }

    Column(
        Modifier.fillMaxSize().background(Wd.ground).systemBarsPadding().imePadding()
            .padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        if (!typing) Clock()
        Stack {
            vm.endedLabel?.let { Note("Your time for $it ended.") }
            vm.today?.let { t ->
                if (t.pickups > 0) Text("This is your ${ordinal(t.pickups)} pick-up today", style = Wd.body)
                if (t.pickups >= LauncherViewModel.GOAL_AFTER_PICKUPS && vm.goal.isNotBlank()) Note("Your goal: “${vm.goal}”")
            }
            H1("What do you want to do?")
            Small("Say it in a few words")
            WdField(
                value = vm.intention,
                onValueChange = vm::onIntention,
                keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { focus.clearFocus(); vm.openSelected(onOpen, onReopen) }),
            )
        }
        val match = vm.matches.getOrNull(vm.selected)
        if (match != null) {
            Card {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppIcon(match.packageName, match.label, fallbackBackground = Wd.accentTint, fallbackForeground = Wd.accent)
                    Column(Modifier.weight(1f)) {
                        Text(match.label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Wd.ink)
                        if (!vm.needsPurpose) Text(vm.intention.trim().replaceFirstChar { it.uppercase() }, fontSize = 14.sp, color = Wd.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (vm.matches.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Small("Or")
                        vm.matches.forEachIndexed { i, m ->
                            if (i != vm.selected) LinkButton(m.label, onClick = { vm.select(i) })
                        }
                    }
                }
                if (vm.needsPurpose) {
                    // Naming the app is not enough: say what for.
                    Stack(gap = 8.dp) {
                        Text("${match.label}, to do what?", style = Wd.label)
                        if (vm.pastIntentions.isNotEmpty()) {
                            Small("Like before")
                            Chips { vm.pastIntentions.forEach { p -> WdChip(p, selected = false, onClick = { vm.onIntention(p) }) } }
                        } else {
                            Small("Add what for after the name.")
                        }
                    }
                } else {
                    Stack(gap = 8.dp) {
                        Small("Time box")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LauncherViewModel.TIMEBOX_OPTIONS.forEach { m ->
                                WdChip("$m min", selected = vm.timebox == m, onClick = { vm.timebox = m }, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    PrimaryButton("Open for ${vm.timebox} min", minHeight = 48.dp, onClick = {
                        focus.clearFocus(); vm.openSelected(onOpen, onReopen)
                    })
                }
            }
        } else if (vm.intention.isNotBlank()) {
            Small("No app matches yet. Try naming the app.")
        }
        LinkButton("Nothing, just checking", onClick = { focus.clearFocus(); vm.emptyCheck() }, modifier = Modifier.align(Alignment.CenterHorizontally))

        if (!typing) {
            Spacer(Modifier.weight(1f))
            if (vm.direct.isNotEmpty()) {
                Stack {
                    Small("Open directly")
                    vm.direct.chunked(4).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { app ->
                                Column(
                                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                        .clickable(role = Role.Button) { vm.openDirect(app.packageName); onOpen(app.packageName) },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    AppIcon(app.packageName, app.label, size = 52.dp)
                                    Text(app.label, fontSize = 12.sp, color = Wd.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            // The way out to stats and settings.
            Column {
                Box(Modifier.fillMaxWidth().height(1.dp).background(Wd.line))
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp)) // balances the settings button so the text stays centred
                    Box(
                        Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button, onClickLabel = "Open today's stats", onClick = onStats),
                        contentAlignment = Alignment.Center,
                    ) {
                        val t = vm.today
                        Text(
                            if (t == null) "Today’s stats" else "Today: ${t.pickups} pick-up${if (t.pickups == 1) "" else "s"} · ${formatDuration(t.screenOnMs)}",
                            style = Wd.small, textAlign = TextAlign.Center,
                        )
                    }
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(22.dp))
                            .clickable(role = Role.Button, onClick = onSettings)
                            .semantics { contentDescription = "Watchdog settings" },
                        contentAlignment = Alignment.Center,
                    ) { SettingsGlyph() }
                }
            }
        }
    }
}

/** Three sliders, drawn in the muted text colour. */
@Composable
private fun SettingsGlyph() {
    Canvas(Modifier.size(20.dp)) {
        val stroke = 1.8.dp.toPx()
        val knob = 3.dp.toPx()
        listOf(0.2f to 0.65f, 0.5f to 0.3f, 0.8f to 0.55f).forEach { (y, x) ->
            val cy = size.height * y
            drawLine(Wd.muted, Offset(0f, cy), Offset(size.width, cy), stroke, StrokeCap.Round)
            drawCircle(Wd.ground, knob + stroke, Offset(size.width * x, cy))
            drawCircle(Wd.muted, knob, Offset(size.width * x, cy), style = Stroke(stroke))
        }
    }
}

@Composable
private fun Clock() {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { // ticks only while visible, aligned to the minute
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000)
            now = System.currentTimeMillis()
        }
    }
    val t = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
    Stack(gap = 4.dp) {
        Text(t.format(DateTimeFormatter.ofPattern("HH:mm")), fontSize = 56.sp, lineHeight = 56.sp, fontWeight = FontWeight.SemiBold, color = Wd.ink, letterSpacing = (-1).sp)
        Text(t.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), fontSize = 15.sp, color = Wd.muted)
    }
}

private fun formatDuration(ms: Long): String {
    val min = ms / 60_000
    return if (min < 60) "$min min" else "${min / 60} h ${min % 60} min"
}
