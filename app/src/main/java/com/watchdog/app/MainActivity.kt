package com.watchdog.app

import android.content.Intent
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
import com.watchdog.app.setup.SettingsScreen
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
        route(intent)
        setContent {
            WatchdogTheme {
                Box(Modifier.fillMaxSize().background(Wd.ground)) { Content() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        route(intent)
    }

    private fun route(intent: Intent) {
        when (intent.getStringExtra(EXTRA_OPEN)) {
            OPEN_SETTINGS -> rules.show(Screen.Settings)
            OPEN_STATS -> rules.show(Screen.Home)
        }
    }

    @Composable
    private fun Content() {
        val screen = rules.screen
        // Back walks up to Settings or stats, then leaves for the launcher.
        BackHandler { if (!rules.back()) finish() }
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
            Screen.EditPermissions -> PermissionsScreen(rules, editing = true)
            Screen.Settings -> {
                val pending by rules.pending.collectAsStateWithLifecycle()
                val profile by rules.profile.collectAsStateWithLifecycle()
                SettingsScreen(rules, pending, profile)
            }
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
        LifecycleResumeEffect(Unit) {
            monitor.refresh()
            onPauseOrDispose {}
        }
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            MonitorScreen(
                state = state,
                onGrantAccess = { startActivity(UsageAccess.settingsIntent()) },
                modifier = Modifier.weight(1f),
            )
        }
    }

    companion object {
        const val EXTRA_OPEN = "open"
        const val OPEN_STATS = "stats"
        const val OPEN_SETTINGS = "settings"
    }
}
