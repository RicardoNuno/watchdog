package com.watchdog.app.notify

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.watchdog.app.WatchdogApp
import com.watchdog.app.data.HeldNotification
import com.watchdog.app.rules.Strictness
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.ZoneId

/**
 * Holds notifications from apps that are not real time until the next batch time.
 *
 * Battery: it is called by Android only when a notification is posted. Holding uses the system's own
 * snooze, which re-posts the notification at the batch time; Watchdog sets no alarms of its own.
 * Privacy: it reads only the package, key, flags and category, never the text.
 */
class NotificationGate : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var app: WatchdogApp

    @Volatile private var realtime: Set<String> = emptySet()
    @Volatile private var batchTimes: List<Int> = emptyList()
    @Volatile private var setupDone = false
    /** Open holds by key → release time. Kept in memory so decisions need no database read. */
    private val held = HashMap<String, Long>()

    override fun onListenerConnected() {
        app = application as WatchdogApp
        scope.launch {
            app.database.heldDao().open().forEach { held[it.notificationKey] = it.releaseAt }
        }
        scope.launch { app.rules.appRules.collect { r -> realtime = r.filter { it.realtime }.map { it.packageName }.toSet() } }
        scope.launch {
            app.rules.profile.collect { p ->
                setupDone = p?.setupDoneAt != null
                batchTimes = p?.let { Strictness.decodeTimes(it.batchTimes) }.orEmpty()
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!setupDone || !holdable(sbn)) return
        val now = System.currentTimeMillis()
        val key = sbn.key
        val pending = held[key]
        if (pending != null && now >= pending - Batching.RELEASE_SLACK_MS) {
            // The batch delivery itself: let it through.
            held.remove(key)
            scope.launch(Dispatchers.IO) { app.database.heldDao().release(key, now) }
            return
        }
        // New, or an update to one already held: hold until the same (or next) batch.
        val releaseAt = pending ?: Batching.nextRelease(now, batchTimes, ZoneId.systemDefault()) ?: return
        snoozeNotification(key, releaseAt - now)
        if (pending == null) {
            held[key] = releaseAt
            val h = HeldNotification(notificationKey = key, packageName = sbn.packageName, heldAt = now, releaseAt = releaseAt)
            scope.launch(Dispatchers.IO) { app.database.heldDao().insert(h) }
        }
    }

    /** Only ordinary, dismissible notifications from apps that are not real time. */
    private fun holdable(sbn: StatusBarNotification): Boolean {
        val n = sbn.notification
        if (sbn.packageName == packageName || sbn.packageName in realtime) return false
        if (sbn.packageName == "android" || sbn.packageName == "com.android.systemui") return false
        if (sbn.isOngoing || !sbn.isClearable) return false
        if (n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0) return false
        if (n.category in NEVER_HELD) return false
        return true
    }

    override fun onListenerDisconnected() {
        scope.cancel()
    }

    companion object {
        private val NEVER_HELD = setOf(
            Notification.CATEGORY_CALL, Notification.CATEGORY_ALARM, Notification.CATEGORY_NAVIGATION,
            Notification.CATEGORY_TRANSPORT, Notification.CATEGORY_STOPWATCH, Notification.CATEGORY_PROGRESS,
            Notification.CATEGORY_SYSTEM,
        )

        fun isEnabled(context: Context): Boolean =
            context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

        fun component(context: Context) = ComponentName(context, NotificationGate::class.java)
    }
}
