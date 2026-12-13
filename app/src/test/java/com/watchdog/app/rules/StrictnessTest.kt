package com.watchdog.app.rules

import com.watchdog.app.rules.ChangeKind.APP_MODE
import com.watchdog.app.rules.ChangeKind.BATCH_TIMES
import com.watchdog.app.rules.ChangeKind.GOAL
import com.watchdog.app.rules.ChangeKind.REALTIME
import com.watchdog.app.rules.Strictness.isLoosening
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StrictnessTest {
    @Test fun `lower friction is loosening`() {
        assertTrue(isLoosening(APP_MODE, "FLAGGED", "NORMAL"))
        assertTrue(isLoosening(APP_MODE, "NORMAL", "DIRECT"))
        assertFalse(isLoosening(APP_MODE, "NORMAL", "FLAGGED"))
        assertFalse(isLoosening(APP_MODE, "DIRECT", "NORMAL"))
    }

    @Test fun `real time notifications are loosening`() {
        assertTrue(isLoosening(REALTIME, "false", "true"))
        assertFalse(isLoosening(REALTIME, "true", "false"))
    }

    @Test fun `new delivery times are loosening, removing them is not`() {
        assertTrue(isLoosening(BATCH_TIMES, "720,1080", "720,900,1080"))
        assertTrue(isLoosening(BATCH_TIMES, "720,1080", "720,1140")) // moved
        assertFalse(isLoosening(BATCH_TIMES, "720,1080,1260", "720,1260"))
        assertFalse(isLoosening(BATCH_TIMES, "720", ""))
    }

    @Test fun `goal edits apply at once`() {
        assertFalse(isLoosening(GOAL, "a", "b"))
    }
}
