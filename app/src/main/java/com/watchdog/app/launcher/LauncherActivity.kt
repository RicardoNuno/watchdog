package com.watchdog.app.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import com.watchdog.app.MainActivity
import com.watchdog.app.ui.theme.WatchdogTheme

/** The home screen. Everything except Direct apps is opened through a stated intention. */
class LauncherActivity : ComponentActivity() {
    private val vm: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WatchdogTheme {
                BackHandler { vm.reset() } // a home screen has nothing behind it
                // Setup must be finished before the launcher can do anything.
                LaunchedEffect(vm.setupDone) {
                    if (vm.setupDone == false) startActivity(Intent(this@LauncherActivity, MainActivity::class.java))
                }
                LauncherScreen(vm, onOpen = ::open, onStats = { openWatchdog(MainActivity.OPEN_STATS) }, onSettings = { openWatchdog(MainActivity.OPEN_SETTINGS) })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
    }

    /** Home pressed while already home: start over. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        vm.reset()
    }

    override fun onStop() {
        super.onStop()
        vm.reset()
    }

    private fun openWatchdog(where: String) =
        startActivity(Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, where))

    private fun open(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg) ?: return
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
