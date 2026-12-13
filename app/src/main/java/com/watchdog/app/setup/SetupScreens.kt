package com.watchdog.app.setup

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.watchdog.app.rules.AppMode
import com.watchdog.app.rules.Strictness
import com.watchdog.app.ui.components.Body
import com.watchdog.app.ui.components.Chips
import com.watchdog.app.ui.components.FieldLabel
import com.watchdog.app.ui.components.H1
import com.watchdog.app.ui.components.ItemName
import com.watchdog.app.ui.components.LinkButton
import com.watchdog.app.ui.components.ListCard
import com.watchdog.app.ui.components.Note
import com.watchdog.app.ui.components.PrimaryButton
import com.watchdog.app.ui.components.SegOption
import com.watchdog.app.ui.components.Segmented
import com.watchdog.app.ui.components.Small
import com.watchdog.app.ui.components.Stack
import com.watchdog.app.ui.components.StepProgress
import com.watchdog.app.ui.components.Tile
import com.watchdog.app.ui.components.WdChip
import com.watchdog.app.ui.components.WdField
import com.watchdog.app.ui.components.WdScreen
import com.watchdog.app.ui.components.WdSwitch
import com.watchdog.app.ui.theme.Wd

/** Setup 1 · Goal */
@Composable
fun GoalScreen(vm: RulesViewModel) {
    WdScreen(
        bottom = {
            Note("What you choose now is protected. Tightening a rule later applies at once. Loosening one waits 72 hours, then asks you again.")
            Column(Modifier.padding(top = 12.dp)) {
                PrimaryButton("Continue", onClick = vm::next, enabled = vm.goal.isNotBlank())
            }
        },
    ) {
        StepProgress(1, of = 4)
        Stack {
            H1("Why are you installing Watchdog?")
            Body("Watchdog shows you this goal when you are about to break your own rules.")
        }
        Stack(gap = 8.dp) {
            FieldLabel("Your goal")
            WdField(vm.goal, { vm.goal = it }, multiline = true)
        }
        Stack {
            Small("Or start from one of these")
            Chips {
                RulesViewModel.GOAL_SUGGESTIONS.forEach { s ->
                    WdChip(s, selected = vm.goal == s, onClick = { vm.goal = s })
                }
            }
        }
    }
}

private val modeOptions = listOf(
    SegOption("Direct", Wd.accentTint, Wd.accent),
    SegOption("Normal", Wd.tint, Wd.ink),
    SegOption("Flagged", Wd.flagTint, Wd.flag),
)

/** Setup 2 · How each app opens (also the edit screen when [editing]). */
@Composable
fun AppsScreen(vm: RulesViewModel, editing: Boolean) {
    WdScreen(
        bottom = { PrimaryButton(if (editing) "Save" else "Continue", onClick = if (editing) vm::save else vm::next) },
    ) {
        if (editing) Small("App rules") else StepProgress(2, of = 4)
        Stack {
            H1("How should each app open?")
            Body("Keep Direct for essentials only. Everything else goes through “What do you want to do?”.")
        }
        ListCard(vm.visibleApps(), key = { it.packageName }) { app ->
            Tile(app.label)
            ItemName(app.label, Modifier.weight(1f))
            Segmented(
                options = modeOptions,
                selected = (vm.modes[app.packageName] ?: AppMode.NORMAL).ordinal,
                onSelect = { vm.modes[app.packageName] = AppMode.entries[it] },
                description = "How ${app.label} opens",
            )
        }
        if (!vm.showAllApps && vm.apps.size > RulesViewModel.INITIAL_APPS) {
            LinkButton("Show all apps", onClick = { vm.showAllApps = true }, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

/** Setup 3 · Notifications (also the edit screen when [editing]). */
@Composable
fun NotificationsScreen(vm: RulesViewModel, editing: Boolean) {
    val context = LocalContext.current
    WdScreen(
        bottom = { PrimaryButton(if (editing) "Save" else "Continue", onClick = if (editing) vm::save else vm::next) },
    ) {
        if (editing) Small("Notifications") else StepProgress(3, of = 4)
        Stack {
            H1("Which apps can interrupt you?")
            Body("The others wait and arrive together at the times below.")
        }
        ListCard(vm.visibleApps(), key = { it.packageName }) { app ->
            Tile(app.label)
            ItemName(app.label, Modifier.weight(1f))
            WdSwitch(
                checked = vm.realtime[app.packageName] ?: false,
                onChange = { vm.realtime[app.packageName] = it },
                description = "${app.label} in real time",
            )
        }
        if (!vm.showAllApps && vm.apps.size > RulesViewModel.INITIAL_APPS) {
            LinkButton("Show all apps", onClick = { vm.showAllApps = true }, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        Stack {
            FieldLabel("Deliver batches at")
            Chips {
                (RulesViewModel.DEFAULT_BATCH_TIMES + vm.batchTimes).distinct().sorted().forEach { t ->
                    WdChip(Strictness.formatTime(t), selected = t in vm.batchTimes, onClick = { vm.toggleBatchTime(t) })
                }
                WdChip("+ Add time", selected = false, onClick = {
                    TimePickerDialog(context, { _, h, m -> if (h * 60 + m !in vm.batchTimes) vm.toggleBatchTime(h * 60 + m) }, 9, 0, true).show()
                })
            }
        }
    }
}

/** Home until the launcher and Today screens exist: entry points to the rules. */
@Composable
fun RulesLinks(vm: RulesViewModel, pending: List<com.watchdog.app.data.RuleChange>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LinkButton("App rules", onClick = { vm.edit(Screen.EditApps) })
            LinkButton("Notifications", onClick = { vm.edit(Screen.EditNotifications) })
        }
        val context = LocalContext.current
        if (!Permissions.isDefaultHome(context)) {
            LinkButton("Make Watchdog your home screen", onClick = { Permissions.openHomeSettings(context) })
        }
        if (pending.isNotEmpty()) {
            LinkButton(
                "${pending.size} change${if (pending.size > 1) "s" else ""} pending",
                onClick = { vm.ensureAppsLoaded(); vm.openPending(pending.map { it.id }) },
            )
        }
    }
}

/** Setup 4 · Permissions. Each row turns into a check once Android reports it granted. */
@Composable
fun PermissionsScreen(vm: RulesViewModel) {
    val context = LocalContext.current
    var home by remember { mutableStateOf(Permissions.isDefaultHome(context)) }
    var usage by remember { mutableStateOf(Permissions.hasUsageAccess(context)) }
    // Re-check whenever the user comes back from Android settings.
    LifecycleResumeEffect(Unit) {
        home = Permissions.isDefaultHome(context)
        usage = Permissions.hasUsageAccess(context)
        onPauseOrDispose {}
    }
    val homeRequest = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        home = Permissions.isDefaultHome(context)
        if (!home) Permissions.openHomeSettings(context) // the dialog was skipped or refused
    }

    WdScreen(
        bottom = {
            if (!(home && usage)) Small("Finish setup is available once both are on.", Modifier.align(Alignment.CenterHorizontally))
            PrimaryButton("Finish setup", onClick = vm::next, enabled = home && usage)
        },
    ) {
        StepProgress(4, of = 4)
        Stack {
            H1("Let Watchdog do its job")
            Body("Android asks you to switch these on yourself. Nothing leaves this phone.")
        }
        val rows = listOf(
            PermissionRow(
                "Home screen", "Unlocking lands on “What do you want to do?”.", home,
            ) {
                val request = Permissions.homeRoleRequest(context)
                if (request != null) homeRequest.launch(request) else Permissions.openHomeSettings(context)
            },
            PermissionRow(
                "Usage access", "Counts pick-ups, app opens and screen time.", usage,
            ) { Permissions.openUsageAccess(context) },
        )
        ListCard(rows, key = { it.title }) { row ->
            Column(Modifier.weight(1f).padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(row.title, style = Wd.itemName)
                Text(row.why, style = Wd.small)
            }
            if (row.granted) {
                Text("On", color = Wd.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 14.dp))
            } else {
                WdChip("Turn on", selected = false, onClick = row.onAllow)
            }
        }
    }
}

private class PermissionRow(val title: String, val why: String, val granted: Boolean, val onAllow: () -> Unit)
