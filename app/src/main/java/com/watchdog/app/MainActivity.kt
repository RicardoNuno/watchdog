package com.watchdog.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.watchdog.app.monitor.UsageAccess
import com.watchdog.app.rules.PendingScreen
import com.watchdog.app.setup.AppsScreen
import com.watchdog.app.setup.GoalScreen
import com.watchdog.app.setup.NotificationsScreen
import com.watchdog.app.setup.PermissionsScreen
import com.watchdog.app.setup.RulesLinks
import com.watchdog.app.setup.RulesViewModel
import com.watchdog.app.setup.Screen
import com.watchdog.app.ui.MonitorScreen
import com.watchdog.app.ui.MonitorViewModel
import com.watchdog.app.ui.theme.Wd
import com.watchdog.app.ui.theme.WatchdogTheme

class MainActivity : ComponentActivity() {
    private val rules: RulesViewModel by viewModels()
    private val monitor: MonitorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WatchdogTheme {
                Box(Modifier.fillMaxSize().background(Wd.ground)) { Content() }
            }
        }
    }

    @Composable
    private fun Content() {
        val screen = rules.screen
        BackHandler(enabled = screen !is Screen.Home && screen !is Screen.Loading && !(screen is Screen.Setup && screen.step == 1)) {
            rules.back()
        }
        when (screen) {
            Screen.Loading -> Unit
            is Screen.Setup -> when (screen.step) {
                1 -> GoalScreen(rules)
                2 -> AppsScreen(rules, editing = false)
                3 -> NotificationsScreen(rules, editing = false)
                else -> PermissionsScreen(rules)
            }
            Screen.EditApps -> AppsScreen(rules, editing = true)
            Screen.EditNotifications -> NotificationsScreen(rules, editing = true)
            is Screen.Pending -> {
                val pending by rules.pending.collectAsStateWithLifecycle()
                val profile by rules.profile.collectAsStateWithLifecycle()
                PendingScreen(
                    changes = pending.filter { it.id in screen.ids },
                    goal = profile?.goal.orEmpty(),
                    labelOf = rules::labelOf,
                    onCancel = { rules.cancelPending(screen.ids) },
                    onKeep = { rules.back() },
                    onApply = { rules.applyPending(screen.ids) },
                )
            }
            Screen.Home -> Home()
        }
    }

    @Composable
    private fun Home() {
        val state by monitor.state.collectAsStateWithLifecycle()
        val pending by rules.pending.collectAsStateWithLifecycle()
        LifecycleResumeEffect(Unit) {
            monitor.refresh()
            onPauseOrDispose {}
        }
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            RulesLinks(rules, pending)
            MonitorScreen(
                state = state,
                onGrantAccess = { startActivity(UsageAccess.settingsIntent()) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
