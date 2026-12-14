package com.watchdog.app.gate

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watchdog.app.WatchdogApp
import com.watchdog.app.ui.components.Body
import com.watchdog.app.ui.components.FieldLabel
import com.watchdog.app.ui.components.H1
import com.watchdog.app.ui.components.Note
import com.watchdog.app.ui.components.PrimaryButton
import com.watchdog.app.ui.components.SecondaryButton
import com.watchdog.app.ui.components.Small
import com.watchdog.app.ui.components.Stack
import com.watchdog.app.ui.components.WdField
import com.watchdog.app.ui.components.WdScreen
import com.watchdog.app.ui.theme.Wd
import com.watchdog.app.ui.theme.WatchdogTheme

/** Bypass prompt: an app was opened without the launcher. A new code each time. */
class BypassActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val pkg = intent.getStringExtra(EXTRA_PKG) ?: return finish()
        val flagged = intent.getBooleanExtra(EXTRA_FLAGGED, false)
        val code = savedInstanceState?.getString(STATE_CODE) ?: Gate.newCode(flagged)
        this.code = code
        val label = runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)

        setContent {
            WatchdogTheme {
                BackHandler { backToLauncher(pkg) }
                var goal by remember { mutableStateOf("") }
                LaunchedEffect(Unit) {
                    goal = (application as WatchdogApp).database.rulesDao().profileNow()?.goal.orEmpty()
                }
                CodeScreen(
                    title = "$label opened without the launcher",
                    body = "You didn’t choose this. Type the code to continue.",
                    hint = if (flagged) "A new code every time. Flagged apps get a longer one." else "A new code every time.",
                    continueLabel = "Continue to $label",
                    flagged = flagged, code = code, goal = goal,
                    onContinue = {
                        WatchdogAccessibilityService.instance?.grant(pkg)
                        finish()
                    },
                    onBack = { backToLauncher(pkg) },
                )
            }
        }
    }

    private var code: String = ""

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_CODE, code)
    }

    private fun backToLauncher(pkg: String) {
        WatchdogAccessibilityService.instance?.log("BYPASS_BACK", pkg, "")
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    companion object {
        private const val EXTRA_PKG = "pkg"
        private const val EXTRA_FLAGGED = "flagged"
        private const val STATE_CODE = "code"

        fun intent(context: Context, pkg: String, flagged: Boolean): Intent =
            Intent(context, BypassActivity::class.java)
                .putExtra(EXTRA_PKG, pkg).putExtra(EXTRA_FLAGGED, flagged)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}

/** A code to copy before continuing: the bypass prompt and the reopen screen. */
@Composable
fun CodeScreen(
    title: String,
    body: String,
    hint: String,
    continueLabel: String,
    flagged: Boolean,
    code: String,
    goal: String,
    onContinue: () -> Unit,
    onBack: () -> Unit,
    extra: @Composable () -> Unit = {},
) {
    var typed by remember { mutableStateOf("") }
    val ok = Gate.matches(code, typed)
    WdScreen(
        bottom = {
            SecondaryButton(continueLabel, onClick = onContinue, enabled = ok)
            PrimaryButton("Back to the launcher", onClick = onBack)
        },
    ) {
        Stack {
            if (flagged) {
                Text(
                    "Flagged app",
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Wd.flag,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Wd.flagTint).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            H1(title)
            Body(body)
            extra()
        }
        // Shown as plain text, not selectable, so it has to be typed.
        Text(
            code,
            fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold,
            fontSize = codeSize(code.length), letterSpacing = codeSize(code.length) * 0.18f,
            textAlign = TextAlign.Center, color = Wd.ink,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Wd.surface)
                .drawBehind {
                    drawRoundRect(
                        Color(0xFFB9B9B3), cornerRadius = CornerRadius(14.dp.toPx()),
                        style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
                    )
                }
                .padding(vertical = 18.dp)
                .semantics { contentDescription = "Code: " + code.toList().joinToString(" ") },
        )
        Stack(gap = 8.dp) {
            FieldLabel("Code")
            WdField(
                value = typed,
                onValueChange = { typed = it.uppercase() },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    keyboardType = KeyboardType.Password, // no suggestions, no autofill
                    autoCorrectEnabled = false,
                ),
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 20.sp, letterSpacing = 3.6.sp, color = Wd.ink),
            )
            Small(hint)
        }
        if (goal.isNotBlank()) Note("Your goal: “$goal”")
    }
}

/** Long codes get smaller so they still fit on one or two lines. */
private fun codeSize(length: Int) = when {
    length <= 8 -> 34.sp
    length <= 12 -> 26.sp
    else -> 22.sp
}
