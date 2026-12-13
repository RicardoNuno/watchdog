package com.watchdog.app.gate

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import com.watchdog.app.WatchdogApp
import com.watchdog.app.data.Intervention
import com.watchdog.app.metrics.Today
import com.watchdog.app.rules.AppMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Notices which app comes to the front and applies the [Gate].
 *
 * Battery and privacy: it listens only to window-state changes (an app or screen coming up), never
 * reads window content, and does nothing between events. The only timer is the running time box,
 * and only while its app is in front.
 */
class WatchdogAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private val gate = Gate()
    private lateinit var app: WatchdogApp

    private var front: String? = null
    private var ignored: Set<String> = emptySet()
    private val launchable = HashMap<String, Boolean>()
    private val timeUp = Runnable { onTimeUp() }
    private var lastPromptPkg: String? = null
    private var lastPromptAt = 0L

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = onScreenOff()
    }

    override fun onServiceConnected() {
        app = application as WatchdogApp
        instance = this
        refreshIgnored()
        scope.launch {
            app.rules.appRules.collect { rules ->
                gate.direct = rules.filter { it.mode == AppMode.DIRECT.name }.map { it.packageName }.toSet()
                gate.flagged = rules.filter { it.mode == AppMode.FLAGGED.name }.map { it.packageName }.toSet()
            }
        }
        // SCREEN_OFF can only be received by a receiver registered at runtime; this service is already alive.
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == front) return
        if (pkg in homes) { front = pkg; leaveFront(); gate.onHome(); return }
        // Watchdog's own screens (bypass prompt, time up, settings): coming back to the app decides again.
        if (pkg == packageName) { front = pkg; leaveFront(); return }
        // Keyboards, system UI, system dialogs and in-call screens don't count as opening an app.
        if (pkg in ignored || !isLaunchable(pkg)) return
        front = pkg
        leaveFront()
        when (val d = gate.onApp(pkg, ActiveTimebox.get(this), System.currentTimeMillis())) {
            Decision.Allow -> Unit
            is Decision.AllowUntil -> handler.postDelayed(timeUp, (d.endsAt - System.currentTimeMillis()).coerceAtLeast(0))
            is Decision.Prompt -> {
                // Some apps re-open themselves over the prompt while starting (sign-in redirects):
                // one prompt per app per few seconds.
                val now = System.currentTimeMillis()
                if (pkg == lastPromptPkg && now - lastPromptAt < PROMPT_DEBOUNCE_MS) return
                lastPromptPkg = pkg; lastPromptAt = now
                log("BYPASS_SHOWN", pkg, if (d.flagged) "flagged" else "")
                startActivity(BypassActivity.intent(this, pkg, d.flagged))
            }
        }
    }

    /** The app in front changed: its time box timer no longer applies. */
    private fun leaveFront() = handler.removeCallbacks(timeUp)

    private fun onTimeUp() {
        val t = ActiveTimebox.get(this) ?: return
        if (front != t.packageName) return
        log("TIMEBOX_ENDED", t.packageName, t.intention)
        startActivity(TimeUpActivity.intent(this, t))
    }

    /** Each unlock should start at the launcher. Not during a call (the screen turns off at the ear). */
    private fun onScreenOff() {
        leaveFront()
        ActiveTimebox.clear(this)
        gate.onHome()
        val audio = getSystemService(AudioManager::class.java)
        if (audio.mode == AudioManager.MODE_IN_CALL || audio.mode == AudioManager.MODE_IN_COMMUNICATION) return
        if (front != null && front !in homes) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            log("SCREEN_OFF_HOME", front.orEmpty(), "")
        }
    }

    fun grant(pkg: String) {
        gate.grant(pkg)
        log("BYPASS_CONTINUED", pkg, "")
    }

    /** Back to the launcher, then the lock screen, so the next unlock starts at the launcher. */
    fun lockNow() {
        ActiveTimebox.clear(this)
        gate.onHome()
        performGlobalAction(GLOBAL_ACTION_HOME)
        performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
    }

    fun log(kind: String, pkg: String, detail: String) {
        val i = Intervention(timestamp = System.currentTimeMillis(), kind = kind, packageName = pkg, detail = detail)
        scope.launch(Dispatchers.IO) { app.database.interventionDao().insert(i) }
    }

    private fun isLaunchable(pkg: String): Boolean =
        launchable.getOrPut(pkg) { packageManager.getLaunchIntentForPackage(pkg) != null }

    private var homes: Set<String> = emptySet()

    private fun refreshIgnored() {
        homes = Today.excludedPackages(this) - "com.android.systemui"
        val imes = getSystemService(InputMethodManager::class.java).enabledInputMethodList.map { it.packageName }
        ignored = homes + imes + setOf(packageName, "com.android.systemui", "android", "com.android.settings")
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        instance = null
        handler.removeCallbacks(timeUp)
        runCatching { unregisterReceiver(screenOff) }
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val PROMPT_DEBOUNCE_MS = 3_000L

        /** Set while Android has the service running. */
        @Volatile var instance: WatchdogAccessibilityService? = null
            private set

        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            val me = "${context.packageName}/${WatchdogAccessibilityService::class.java.name}"
            return enabled.split(':').any { it.equals(me, ignoreCase = true) || it.equals("${context.packageName}/.gate.WatchdogAccessibilityService", ignoreCase = true) }
        }
    }
}
