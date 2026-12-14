package com.watchdog.app.launcher

import android.content.Context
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
        showEnded(intent)
        setContent {
            WatchdogTheme {
                BackHandler { vm.reset() } // a home screen has nothing behind it
                // Setup must be finished before the launcher can do anything.
                LaunchedEffect(vm.setupDone, vm.checks) {
                    if (vm.setupDone == false) startActivity(Intent(this@LauncherActivity, MainActivity::class.java))
                }
                LauncherScreen(vm, onOpen = ::open, onReopen = { startActivity(ReopenActivity.intent(this, it)) }, onStats = { openWatchdog(MainActivity.OPEN_STATS) }, onSettings = { openWatchdog(MainActivity.OPEN_SETTINGS) })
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
        showEnded(intent)
    }

    private fun showEnded(intent: Intent) {
        val pkg = intent.getStringExtra(EXTRA_ENDED) ?: return
        vm.endedLabel = runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
    }

    override fun onStop() {
        super.onStop()
        vm.reset()
        vm.endedLabel = null
    }

    private fun openWatchdog(where: String) =
        startActivity(Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, where))

    private fun open(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg) ?: return
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    companion object {
        private const val EXTRA_ENDED = "ended"

        /** The launcher, saying the time for [pkg] ended. */
        fun endedIntent(context: Context, pkg: String): Intent =
            Intent(context, LauncherActivity::class.java).putExtra(EXTRA_ENDED, pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
