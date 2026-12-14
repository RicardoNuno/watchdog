package com.watchdog.app.gate

/**
 * Time given to an app. Every app opened through the launcher or the bypass prompt has one, and
 * keeps it while minimised. [closed]: its time ended and it was dealt with (time-up shown, or the
 * app was closed in the background).
 */
data class Timebox(
    val packageName: String,
    val intention: String,
    val minutes: Int,
    val endsAt: Long,
    val closed: Boolean = false,
)

sealed interface Decision {
    data object Allow : Decision
    /** Has time left: open, no prompt. */
    data class AllowUntil(val endsAt: Long) : Decision
    /** Its time ended while it was minimised: back to the launcher, no code. */
    data class Ended(val packageName: String) : Decision
    /** Opened without the launcher: show the bypass prompt. */
    data class Prompt(val packageName: String, val flagged: Boolean) : Decision
}

/**
 * Decides what happens when an app comes to the front. Pure, so the rules are testable:
 * Direct apps open; an app with time left opens (also from Recents); an app whose time ended goes
 * back to the launcher; anything else gets the bypass prompt.
 */
class Gate {
    var direct: Set<String> = emptySet()
    var flagged: Set<String> = emptySet()

    fun onApp(pkg: String, box: Timebox?, now: Long): Decision = when {
        pkg in direct -> Decision.Allow
        box != null && now < box.endsAt -> Decision.AllowUntil(box.endsAt)
        box != null -> Decision.Ended(pkg)
        else -> Decision.Prompt(pkg, pkg in flagged)
    }

    companion object {
        /** Time given by the bypass prompt, the same as the launcher's shortest time box. */
        const val BYPASS_MINUTES = 3

        /** No 0/O, 1/I/L: easy to read, hard to mistype. */
        private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

        fun codeLength(flagged: Boolean) = if (flagged) 10 else 6

        fun newCode(flagged: Boolean, random: kotlin.random.Random = kotlin.random.Random.Default): String =
            newCode(codeLength(flagged), random)

        fun newCode(length: Int, random: kotlin.random.Random = kotlin.random.Random.Default): String =
            (1..length).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")

        /** Opening an app again within this time after the last opening asks for a code. */
        const val REOPEN_WINDOW_MS = 30 * 60_000L
        private const val REOPEN_MIN = 4
        private const val REOPEN_MAX = 20

        /**
         * Reopen code length: one character more for each time the app was opened today, flagged
         * apps four more, at most [REOPEN_MAX].
         */
        fun reopenCodeLength(opensToday: Int, flagged: Boolean): Int =
            (REOPEN_MIN + opensToday + if (flagged) 4 else 0).coerceAtMost(REOPEN_MAX)

        /** Openings of one app within the window before [now], if any: the code is needed. */
        fun recentOpens(opens: List<Long>, now: Long): List<Long> = opens.filter { now - it in 0 until REOPEN_WINDOW_MS }

        /** Case and spaces don't matter. */
        fun matches(code: String, typed: String) = typed.filterNot { it.isWhitespace() }.equals(code, ignoreCase = true)

        /** Boxes whose time ended at [now] and still need handling, and when the next one ends. */
        fun due(boxes: Collection<Timebox>, now: Long): Pair<List<Timebox>, Long?> {
            val open = boxes.filter { !it.closed }
            return open.filter { it.endsAt <= now } to open.filter { it.endsAt > now }.minOfOrNull { it.endsAt }
        }
    }
}
