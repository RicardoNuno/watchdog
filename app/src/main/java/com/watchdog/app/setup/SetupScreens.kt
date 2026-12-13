package com.watchdog.app.setup

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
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
        StepProgress(1)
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
        if (editing) Small("App rules") else StepProgress(2)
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
        bottom = { PrimaryButton(if (editing) "Save" else "Finish setup", onClick = if (editing) vm::save else vm::next) },
    ) {
        if (editing) Small("Notifications") else StepProgress(3)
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
        val roles = context.getSystemService(android.app.role.RoleManager::class.java)
        if (roles != null && !roles.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)) {
            LinkButton("Make Watchdog your home screen", onClick = {
                context.startActivity(roles.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME))
            })
        }
        if (pending.isNotEmpty()) {
            LinkButton(
                "${pending.size} change${if (pending.size > 1) "s" else ""} pending",
                onClick = { vm.ensureAppsLoaded(); vm.openPending(pending.map { it.id }) },
            )
        }
    }
}
