package com.watchdog.app.launcher

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.watchdog.app.WatchdogApp
import com.watchdog.app.data.Intervention
import com.watchdog.app.gate.CodeScreen
import com.watchdog.app.gate.Gate
import com.watchdog.app.ui.components.Note
import com.watchdog.app.ui.theme.WatchdogTheme
import kotlinx.coroutines.launch

/**
 * The same app opened again through the launcher within 30 minutes: say how often, show the
 * purpose, and ask for a code that gets longer with each opening of that app today.
 */
class ReopenActivity : ComponentActivity() {
    private var code = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val pkg = intent.getStringExtra(EXTRA_PKG) ?: return finish()
        val opening = Opening(
            pkg, intent.getStringExtra(EXTRA_INTENTION).orEmpty(), intent.getStringExtra(EXTRA_SUGGESTED).orEmpty(),
            intent.getIntExtra(EXTRA_MINUTES, LauncherViewModel.TIMEBOX_OPTIONS.first()),
        )
        val label = intent.getStringExtra(EXTRA_LABEL) ?: pkg
        val flagged = intent.getBooleanExtra(EXTRA_FLAGGED, false)
        val times = intent.getIntExtra(EXTRA_TIMES, 2)
        val minutes = intent.getIntExtra(EXTRA_WITHIN, 1)
        code = savedInstanceState?.getString(STATE_CODE) ?: Gate.newCode(intent.getIntExtra(EXTRA_LENGTH, 4))
        val app = application as WatchdogApp
        log(app, "REOPEN_SHOWN", pkg, "$times in $minutes min, ${code.length} chars")

        setContent {
            WatchdogTheme {
                BackHandler { log(app, "REOPEN_BACK", pkg, ""); finish() }
                var goal by remember { mutableStateOf("") }
                LaunchedEffect(Unit) { goal = app.database.rulesDao().profileNow()?.goal.orEmpty() }
                CodeScreen(
                    title = "$label: ${ordinal(times)} time in $minutes min",
                    body = "Type the code to open it again.",
                    hint = "The code gets longer each time you open $label today.",
                    continueLabel = "Open $label for ${opening.minutes} min",
                    flagged = flagged, code = code, goal = goal,
                    onContinue = {
                        log(app, "REOPEN_CONTINUED", pkg, "")
                        LauncherViewModel.start(app, opening)
                        packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        finish()
                    },
                    onBack = { log(app, "REOPEN_BACK", pkg, ""); finish() },
                    extra = { if (opening.intention.isNotBlank()) Note("You said: “${opening.intention}”") },
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_CODE, code)
    }

    private fun log(app: WatchdogApp, kind: String, pkg: String, detail: String) {
        val i = Intervention(timestamp = System.currentTimeMillis(), kind = kind, packageName = pkg, detail = detail)
        app.scope.launch { app.database.interventionDao().insert(i) }
    }

    companion object {
        private const val EXTRA_PKG = "pkg"
        private const val EXTRA_INTENTION = "intention"
        private const val EXTRA_SUGGESTED = "suggested"
        private const val EXTRA_MINUTES = "minutes"
        private const val EXTRA_LABEL = "label"
        private const val EXTRA_FLAGGED = "flagged"
        private const val EXTRA_TIMES = "times"
        private const val EXTRA_WITHIN = "within"
        private const val EXTRA_LENGTH = "length"
        private const val STATE_CODE = "code"

        fun intent(context: Context, r: Reopen): Intent =
            Intent(context, ReopenActivity::class.java)
                .putExtra(EXTRA_PKG, r.opening.packageName).putExtra(EXTRA_INTENTION, r.opening.intention)
                .putExtra(EXTRA_SUGGESTED, r.opening.suggested).putExtra(EXTRA_MINUTES, r.opening.minutes)
                .putExtra(EXTRA_LABEL, r.label).putExtra(EXTRA_FLAGGED, r.flagged)
                .putExtra(EXTRA_TIMES, r.timesInWindow).putExtra(EXTRA_WITHIN, r.minutes).putExtra(EXTRA_LENGTH, r.codeLength)
    }
}

internal fun ordinal(n: Int): String = n.toString() + when {
    n % 100 in 11..13 -> "th"
    n % 10 == 1 -> "st"
    n % 10 == 2 -> "nd"
    n % 10 == 3 -> "rd"
    else -> "th"
}
