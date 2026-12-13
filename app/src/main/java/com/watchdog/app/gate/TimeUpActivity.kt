package com.watchdog.app.gate

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watchdog.app.ui.components.Body
import com.watchdog.app.ui.components.Card
import com.watchdog.app.ui.components.H1
import com.watchdog.app.ui.components.PrimaryButton
import com.watchdog.app.ui.components.SecondaryButton
import com.watchdog.app.ui.components.Small
import com.watchdog.app.ui.theme.Wd
import com.watchdog.app.ui.theme.WatchdogTheme
import kotlinx.coroutines.delay

/** Time box ends: a short countdown, then the phone locks. */
class TimeUpActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val pkg = intent.getStringExtra(EXTRA_PKG).orEmpty()
        val intention = intent.getStringExtra(EXTRA_INTENTION).orEmpty()
        val minutes = intent.getIntExtra(EXTRA_MINUTES, 0)
        val label = runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)

        setContent {
            WatchdogTheme {
                BackHandler { } // the only ways out are the two buttons or the countdown
                TimeUpScreen(
                    minutes, label, intention,
                    onLock = { lock(pkg) },
                    onNewIntention = {
                        WatchdogAccessibilityService.instance?.log("NEW_INTENTION", pkg, intention)
                        Timeboxes.remove(this, pkg)
                        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        finish()
                    },
                )
            }
        }
    }

    private fun lock(pkg: String) {
        val service = WatchdogAccessibilityService.instance
        service?.log("LOCKED", pkg, "")
        finish()
        service?.lockNow()
    }

    companion object {
        private const val EXTRA_PKG = "pkg"
        private const val EXTRA_INTENTION = "intention"
        private const val EXTRA_MINUTES = "minutes"

        fun intent(context: Context, t: Timebox): Intent =
            Intent(context, TimeUpActivity::class.java)
                .putExtra(EXTRA_PKG, t.packageName).putExtra(EXTRA_INTENTION, t.intention).putExtra(EXTRA_MINUTES, t.minutes)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}

@Composable
private fun TimeUpScreen(minutes: Int, label: String, intention: String, onLock: () -> Unit, onNewIntention: () -> Unit) {
    var left by remember { mutableIntStateOf(10) }
    LaunchedEffect(Unit) {
        while (left > 0) { delay(1_000); left-- }
        onLock()
    }
    Column(
        Modifier.fillMaxSize().background(Wd.ground).systemBarsPadding().padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
    ) {
        Column(Modifier.align(Alignment.CenterHorizontally), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            TimerGlyph()
            Text("Your $minutes minute${if (minutes == 1) "" else "s"} are up", style = Wd.h1, textAlign = TextAlign.Center)
            if (intention.isNotBlank()) Body("You opened $label to “$intention”.")
        }
        Card(horizontalAlignment = Alignment.CenterHorizontally, gap = 4.dp) {
            Small("The phone locks in")
            Text("$left s", fontSize = 44.sp, fontWeight = FontWeight.SemiBold, color = Wd.ink)
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton("Lock now", onClick = onLock)
            SecondaryButton("State a new intention", onClick = onNewIntention)
        }
    }
}

@Composable
private fun TimerGlyph() {
    Canvas(Modifier.size(56.dp)) {
        val s = size.width / 24f
        val stroke = Stroke(1.6f * s, cap = StrokeCap.Round)
        drawCircle(Wd.accent, 8 * s, Offset(12 * s, 13 * s), style = stroke)
        drawLine(Wd.accent, Offset(12 * s, 9 * s), Offset(12 * s, 13 * s), 1.6f * s, StrokeCap.Round)
        drawLine(Wd.accent, Offset(12 * s, 13 * s), Offset(14.5f * s, 15.5f * s), 1.6f * s, StrokeCap.Round)
        drawLine(Wd.accent, Offset(9 * s, 2 * s), Offset(15 * s, 2 * s), 1.6f * s, StrokeCap.Round)
    }
}
