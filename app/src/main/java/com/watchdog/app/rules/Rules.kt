package com.watchdog.app.rules

/** Ordered from loosest to strictest. */
enum class AppMode { DIRECT, NORMAL, FLAGGED }

enum class ChangeKind { APP_MODE, REALTIME, BATCH_TIMES, GOAL }

enum class ChangeStatus { APPLIED, PENDING, CANCELLED }

/** Minutes after midnight, e.g. 18:00 = 1080. */
typealias BatchTimes = List<Int>

object Strictness {
    const val WAIT_MS = 72L * 60 * 60 * 1000

    /**
     * A change is loosening when it gives the user more access or more interruptions
     * than before. Loosening waits [WAIT_MS]; everything else applies at once.
     */
    fun isLoosening(kind: ChangeKind, old: String, new: String): Boolean = when (kind) {
        ChangeKind.APP_MODE -> AppMode.valueOf(new).ordinal < AppMode.valueOf(old).ordinal
        ChangeKind.REALTIME -> !old.toBoolean() && new.toBoolean()
        // Any delivery time that wasn't there before means more interruptions.
        ChangeKind.BATCH_TIMES -> (decodeTimes(new) - decodeTimes(old).toSet()).isNotEmpty()
        ChangeKind.GOAL -> false
    }

    fun encodeTimes(times: BatchTimes): String = times.sorted().joinToString(",")
    fun decodeTimes(s: String): BatchTimes = s.split(',').mapNotNull { it.trim().toIntOrNull() }

    fun formatTime(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)
}
