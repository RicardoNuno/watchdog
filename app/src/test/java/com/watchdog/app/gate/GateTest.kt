package com.watchdog.app.gate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GateTest {
    private val gate = Gate().apply { direct = setOf("phone"); flagged = setOf("insta") }
    private val chat = Timebox("chat", "reply to Ana", 3, endsAt = 1_000)

    @Test fun `direct apps open`() = assertEquals(Decision.Allow, gate.onApp("phone", null, 0))

    @Test fun `an app with time left opens, also from Recents`() =
        assertEquals(Decision.AllowUntil(1_000), gate.onApp("chat", chat, 500))

    @Test fun `an app whose time ended goes back to the launcher without a code`() {
        assertEquals(Decision.Ended("chat"), gate.onApp("chat", chat, 1_000))
        assertEquals(Decision.Ended("chat"), gate.onApp("chat", chat.copy(closed = true), 5_000))
    }

    @Test fun `apps without time get the prompt, flagged ones marked`() {
        assertEquals(Decision.Prompt("feed", false), gate.onApp("feed", null, 0))
        assertEquals(Decision.Prompt("insta", true), gate.onApp("insta", null, 0))
    }

    @Test fun `due lists ended boxes once and the next end`() {
        val maps = Timebox("maps", "", 10, endsAt = 3_000)
        val (ended, next) = Gate.due(listOf(chat, maps, chat.copy(packageName = "old", closed = true)), now = 1_500)
        assertEquals(listOf("chat"), ended.map { it.packageName })
        assertEquals(3_000L, next)
        assertNull(Gate.due(listOf(chat.copy(closed = true)), 0).second)
    }

    @Test fun `codes are longer for flagged apps and compare loosely`() {
        val c = Gate.newCode(flagged = false, random = Random(1))
        assertEquals(6, c.length)
        assertEquals(10, Gate.newCode(flagged = true).length)
        assertTrue(Gate.matches(c, c.lowercase().chunked(2).joinToString(" ")))
        assertFalse(Gate.matches(c, c.dropLast(1)))
        assertTrue(Gate.newCode(false).none { it in "01OIL" })
    }
}
