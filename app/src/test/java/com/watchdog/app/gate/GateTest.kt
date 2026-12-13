package com.watchdog.app.gate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GateTest {
    private fun gate() = Gate().apply { direct = setOf("phone"); flagged = setOf("insta") }
    private val box = Timebox("chat", "reply to Ana", 3, endsAt = 1_000)

    @Test fun `direct apps open`() = assertEquals(Decision.Allow, gate().onApp("phone", null, 0))

    @Test fun `time box app opens until it ends`() {
        val g = gate()
        assertEquals(Decision.AllowUntil(1_000), g.onApp("chat", box, 500))
        assertEquals(Decision.Prompt("chat", false), g.onApp("chat", box, 1_000))
    }

    @Test fun `other apps get the prompt, flagged ones marked`() {
        assertEquals(Decision.Prompt("feed", false), gate().onApp("feed", box, 0))
        assertEquals(Decision.Prompt("insta", true), gate().onApp("insta", null, 0))
    }

    @Test fun `a pass lasts until the user leaves the app`() {
        val g = gate()
        g.grant("insta")
        assertEquals(Decision.Allow, g.onApp("insta", null, 0))
        assertEquals(Decision.Allow, g.onApp("insta", null, 10))
        g.onApp("phone", null, 20)
        assertEquals(Decision.Prompt("insta", true), g.onApp("insta", null, 30))
    }

    @Test fun `going home ends the pass`() {
        val g = gate()
        g.grant("insta")
        g.onHome()
        assertTrue(g.onApp("insta", null, 0) is Decision.Prompt)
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
