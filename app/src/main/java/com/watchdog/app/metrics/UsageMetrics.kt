package com.watchdog.app.metrics

data class Event(val timestamp: Long, val type: Int, val packageName: String = "", val className: String = "")

data class AppUsage(val packageName: String, val opens: Int, val timeMs: Long)

data class DayMetrics(
    /** Screen turned on. */
    val pickups: Int,
    /** Keyguard dismissed. */
    val unlocks: Int,
    val appOpens: Int,
    val screenOnMs: Long,
    val appTimeMs: Long,
    /** Screen-on sessions in which at least one app was opened. */
    val sessionsWithApps: Int,
    /** Average number of switches between apps in those sessions. */
    val avgSwitchesPerSession: Double,
    /** Sorted by time, most used first. */
    val apps: List<AppUsage>,
)

/**
 * Derives the logged measures from raw events. Pure and allocation-light, so it can run on read
 * instead of keeping derived tables up to date in the background.
 */
object UsageMetrics {

    /**
     * @param events sorted by timestamp. May start before [from] so the state at [from] is known.
     * @param end where open intervals are closed (usually min(to, now)).
     * @param excluded packages that never count as an app open or app time (launchers, system UI).
     */
    fun compute(events: List<Event>, from: Long, end: Long, excluded: Set<String>): DayMetrics {
        var pickups = 0
        var unlocks = 0
        var screenOnMs = 0L
        var screenOnSince: Long? = null

        val opens = HashMap<String, Int>()
        val time = HashMap<String, Long>()

        var fgPkg: String? = null
        var fgCls: String? = null
        var fgStart = 0L
        // Last package in front in this screen session; returning to it from another app is a new open.
        var lastPkg: String? = null

        // Last event seen. A session left open by a crash or a dead battery ends here, not at the next event.
        var lastT = Long.MIN_VALUE

        var sessionStart: Long? = null
        var sessionOpens = 0
        var sessions = 0
        var switches = 0

        fun overlap(a: Long, b: Long): Long = maxOf(0L, minOf(b, end) - maxOf(a, from))

        fun closeForeground(t: Long) {
            val p = fgPkg ?: return
            if (p !in excluded) time.merge(p, overlap(fgStart, t), Long::plus)
            fgPkg = null
            fgCls = null
        }

        fun endSession(t: Long) {
            closeForeground(t)
            screenOnSince?.let { screenOnMs += overlap(it, t) }
            screenOnSince = null
            val s = sessionStart
            if (s != null && s >= from && sessionOpens > 0) {
                sessions++
                switches += sessionOpens - 1
            }
            sessionStart = null
            sessionOpens = 0
            lastPkg = null
        }

        for (e in events) {
            val t = e.timestamp
            if (t >= end) break
            val inWindow = t >= from
            when (e.type) {
                EventType.SCREEN_ON -> {
                    if (screenOnSince != null) endSession(lastT)
                    if (inWindow) pickups++
                    screenOnSince = t
                    sessionStart = t
                }
                EventType.SCREEN_OFF, EventType.DEVICE_SHUTDOWN -> endSession(t)
                EventType.DEVICE_STARTUP -> if (screenOnSince != null || fgPkg != null) endSession(lastT)
                EventType.UNLOCK -> if (inWindow) unlocks++
                EventType.APP_RESUMED -> {
                    if (fgPkg != null && (fgPkg != e.packageName || fgCls != e.className)) closeForeground(t)
                    if (screenOnSince == null) { // screen was already on when the data starts
                        screenOnSince = t
                        sessionStart = t
                    }
                    fgPkg = e.packageName
                    fgCls = e.className
                    fgStart = t
                    if (e.packageName !in excluded && e.packageName != lastPkg) {
                        if (inWindow) opens.merge(e.packageName, 1, Int::plus)
                        sessionOpens++
                    }
                    lastPkg = e.packageName
                }
                EventType.APP_PAUSED, EventType.APP_STOPPED ->
                    if (fgPkg == e.packageName && fgCls == e.className) closeForeground(t)
            }
            lastT = t
        }
        closeForeground(end)
        screenOnSince?.let { screenOnMs += overlap(it, end) }

        val apps = (opens.keys + time.keys)
            .map { AppUsage(it, opens[it] ?: 0, time[it] ?: 0L) }
            .filter { it.opens > 0 || it.timeMs > 0 }
            .sortedWith(compareByDescending<AppUsage> { it.timeMs }.thenByDescending { it.opens })

        return DayMetrics(
            pickups = pickups,
            unlocks = unlocks,
            appOpens = opens.values.sum(),
            screenOnMs = screenOnMs,
            appTimeMs = time.values.sum(),
            sessionsWithApps = sessions,
            avgSwitchesPerSession = if (sessions == 0) 0.0 else switches.toDouble() / sessions,
            apps = apps,
        )
    }
}
