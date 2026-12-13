package com.watchdog.app.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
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
                LauncherScreen(vm, onOpen = ::open)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
    }

    override fun onStart() {
        super.onStart()
        if (!vm.setupDone) startActivity(Intent(this, MainActivity::class.java))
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

    private fun open(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg) ?: return
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
