package com.watchdog.app.notify

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object Batching {
    /**
     * The next batch delivery strictly after [now]. [times] are minutes after midnight.
     * Null when there are no times (then nothing is held).
     */
    fun nextRelease(now: Long, times: List<Int>, zone: ZoneId): Long? {
        if (times.isEmpty()) return null
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return sequenceOf(today, today.plusDays(1))
            .flatMap { day -> times.sorted().asSequence().map { at(day, it, zone) } }
            .first { it > now }
    }

    private fun at(day: LocalDate, minutes: Int, zone: ZoneId): Long =
        day.atStartOfDay(zone).plusMinutes(minutes.toLong()).toInstant().toEpochMilli()

    /** A re-post this close to (or after) its release time is the batch delivery, not an update. */
    const val RELEASE_SLACK_MS = 2 * 60 * 1000L
}
