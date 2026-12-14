package com.watchdog.app.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IntentEngineTest {
    private val apps = listOf(
        Candidate("sms", "Messages", setOf(Tag.SMS, Tag.CHAT), recentOpens = 5),
        Candidate("wa", "WhatsApp", setOf(Tag.CHAT), recentOpens = 40),
        Candidate("dialer", "Phone", setOf(Tag.CALL), recentOpens = 3),
        Candidate("maps", "Maps", setOf(Tag.MAPS), recentOpens = 2),
        Candidate("yt", "YouTube", setOf(Tag.VIDEO), recentOpens = 9),
        Candidate("gmail", "Gmail", setOf(Tag.EMAIL), recentOpens = 7),
    )

    private fun best(text: String) = IntentEngine.match(text, apps).firstOrNull()?.packageName

    @Test fun `messaging intention picks the most used chat app`() = assertEquals("wa", best("reply to Ana"))
    @Test fun `naming the app wins over usage`() = assertEquals("sms", best("text Ana on messages"))
    @Test fun `part of a name is not enough`() = assertTrue(IntentEngine.match("youtu", apps).none { it.packageName == "yt" })
    @Test fun `a whole name matches and is marked named`() = assertTrue(IntentEngine.match("youtube", apps).first().named)

    @Test fun `naming an app is not a purpose`() {
        assertFalse(IntentEngine.hasPurpose("instagram", "Instagram"))
        assertFalse(IntentEngine.hasPurpose("open Instagram", "Instagram"))
        assertFalse(IntentEngine.hasPurpose("abrir o instagram", "Instagram"))
        assertFalse(IntentEngine.hasPurpose("just check instagram", "Instagram"))
    }

    @Test fun `saying what for is a purpose`() {
        assertTrue(IntentEngine.hasPurpose("instagram reply to Ana", "Instagram"))
        assertTrue(IntentEngine.hasPurpose("youtube guitar lesson", "YouTube"))
        assertTrue(IntentEngine.hasPurpose("google maps caminho para casa", "Google Maps"))
    }
    @Test fun `calls`() = assertEquals("dialer", best("call mum"))
    @Test fun `portuguese`() = assertEquals("maps", best("caminho para casa"))
    @Test fun `email`() = assertEquals("gmail", best("check email"))
    @Test fun `nothing matches gibberish`() = assertTrue(IntentEngine.match("qwerty", apps).isEmpty())
    @Test fun `empty text`() = assertTrue(IntentEngine.match("  ", apps).isEmpty())
}
