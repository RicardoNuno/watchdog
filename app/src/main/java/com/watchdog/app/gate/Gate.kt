package com.watchdog.app.gate

data class Timebox(val packageName: String, val intention: String, val minutes: Int, val endsAt: Long)

sealed interface Decision {
    data object Allow : Decision
    /** Allowed until the time box ends. */
    data class AllowUntil(val endsAt: Long) : Decision
    /** Opened without the launcher: show the bypass prompt. */
    data class Prompt(val packageName: String, val flagged: Boolean) : Decision
}

/**
 * Decides what happens when an app comes to the front. Pure, so the rules are testable:
 * Direct apps open; the app of a running time box opens until it ends; an app the user typed
 * the code for stays open until they leave it; everything else gets the bypass prompt.
 */
class Gate {
    var direct: Set<String> = emptySet()
    var flagged: Set<String> = emptySet()

    /** App the user typed the code for. Valid until another app or the home screen comes up. */
    var pass: String? = null
        private set

    fun onApp(pkg: String, timebox: Timebox?, now: Long): Decision {
        if (pass != pkg) pass = null
        return when {
            pkg in direct -> Decision.Allow
            pass == pkg -> Decision.Allow
            timebox != null && timebox.packageName == pkg && now < timebox.endsAt -> Decision.AllowUntil(timebox.endsAt)
            else -> Decision.Prompt(pkg, pkg in flagged)
        }
    }

    fun onHome() { pass = null }

    fun grant(pkg: String) { pass = pkg }

    companion object {
        /** No 0/O, 1/I/L: easy to read, hard to mistype. */
        private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

        fun codeLength(flagged: Boolean) = if (flagged) 10 else 6

        fun newCode(flagged: Boolean, random: kotlin.random.Random = kotlin.random.Random.Default): String =
            (1..codeLength(flagged)).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")

        /** Case and spaces don't matter. */
        fun matches(code: String, typed: String) = typed.filterNot { it.isWhitespace() }.equals(code, ignoreCase = true)
    }
}
