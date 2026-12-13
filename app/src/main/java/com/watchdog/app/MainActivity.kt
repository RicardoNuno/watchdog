package com.watchdog.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.watchdog.app.monitor.UsageAccess
import com.watchdog.app.ui.MonitorScreen
import com.watchdog.app.ui.MonitorViewModel
import com.watchdog.app.ui.theme.WatchdogTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MonitorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WatchdogTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                // Sync on every return to the screen, e.g. after granting usage access.
                LifecycleResumeEffect(Unit) {
                    viewModel.refresh()
                    onPauseOrDispose {}
                }
                Scaffold { padding ->
                    MonitorScreen(
                        state = state,
                        onGrantAccess = { startActivity(UsageAccess.settingsIntent()) },
                        modifier = Modifier.padding(padding),
                    )
                }
            }
        }
    }
}
