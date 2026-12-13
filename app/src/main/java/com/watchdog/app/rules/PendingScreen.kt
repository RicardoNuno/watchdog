package com.watchdog.app.rules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watchdog.app.data.RuleChange
import com.watchdog.app.ui.components.Body
import com.watchdog.app.ui.components.Card
import com.watchdog.app.ui.components.H1
import com.watchdog.app.ui.components.Note
import com.watchdog.app.ui.components.PrimaryButton
import com.watchdog.app.ui.components.SecondaryButton
import com.watchdog.app.ui.components.Small
import com.watchdog.app.ui.components.Stack
import com.watchdog.app.ui.components.WdScreen
import com.watchdog.app.ui.theme.Wd
import kotlinx.coroutines.delay

/** Loosening a rule · 72 h wait. Becomes the confirmation screen once the wait is over. */
@Composable
fun PendingScreen(
    changes: List<RuleChange>,
    goal: String,
    labelOf: (String) -> String,
    onCancel: () -> Unit,
    onKeep: () -> Unit,
    onApply: () -> Unit,
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { // only while visible; one tick a minute
        while (true) { delay(60_000); now = System.currentTimeMillis() }
    }
    if (changes.isEmpty()) return
    val effectiveAt = changes.maxOf { it.effectiveAt }
    val ready = now >= effectiveAt
    val many = changes.size > 1

    WdScreen(
        bottom = {
            PrimaryButton(if (many) "Cancel the changes" else "Cancel the change", onClick = onCancel)
            if (ready) SecondaryButton(if (many) "Apply the changes" else "Apply the change", onClick = onApply)
            else SecondaryButton("Keep it pending", onClick = onKeep)
        },
    ) {
        Stack {
            Small(if (ready) "Waiting period over" else "Change requested")
            H1(if (many) "${changes.size} changes requested" else describe(changes[0], labelOf))
            Body(
                when {
                    ready -> "You asked for this 72 hours ago. Apply it only if you still want it."
                    many -> "These loosen rules you set at install. They take effect after 72 hours, and you will be asked to confirm them again then."
                    else -> "This loosens a rule you set at install. It takes effect after 72 hours, and you will be asked to confirm it again then."
                },
            )
        }
        if (many) {
            Card(gap = 6.dp) { changes.forEach { Text(describe(it, labelOf), fontSize = 15.sp, color = Wd.ink) } }
        }
        if (!ready) {
            Card(horizontalAlignment = Alignment.CenterHorizontally, gap = 6.dp) {
                Small("Takes effect in")
                Text(formatRemaining(effectiveAt - now), fontSize = 40.sp, fontWeight = FontWeight.SemiBold, color = Wd.ink)
                Small("Tightening a rule applies immediately.")
            }
        }
        Stack {
            Small("Your goal")
            Note("“$goal”", fontSize = 15)
        }
    }
}

private fun describe(c: RuleChange, labelOf: (String) -> String): String = when (ChangeKind.valueOf(c.kind)) {
    ChangeKind.APP_MODE -> "${labelOf(c.packageName)}: ${modeName(c.oldValue)} → ${modeName(c.newValue)}"
    ChangeKind.REALTIME -> "${labelOf(c.packageName)}: batched → real time"
    ChangeKind.BATCH_TIMES -> "Batches: ${times(c.oldValue)} → ${times(c.newValue)}"
    ChangeKind.GOAL -> "Goal changed"
}

private fun modeName(v: String) = AppMode.valueOf(v).name.lowercase().replaceFirstChar { it.uppercase() }
private fun times(v: String) = Strictness.decodeTimes(v).joinToString(", ") { Strictness.formatTime(it) }.ifEmpty { "none" }

private fun formatRemaining(ms: Long): String {
    val min = (ms.coerceAtLeast(0) + 59_999) / 60_000
    return "${min / 60} h ${min % 60} min"
}
