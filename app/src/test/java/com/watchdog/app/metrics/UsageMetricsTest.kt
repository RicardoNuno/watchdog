package com.watchdog.app.metrics

import com.watchdog.app.metrics.EventType.APP_PAUSED
import com.watchdog.app.metrics.EventType.APP_RESUMED
import com.watchdog.app.metrics.EventType.SCREEN_OFF
import com.watchdog.app.metrics.EventType.SCREEN_ON
import com.watchdog.app.metrics.EventType.UNLOCK
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageMetricsTest {
    private val home = "launcher"
    private val excluded = setOf(home)

    private fun on(t: Long) = Event(t, SCREEN_ON)
    private fun off(t: Long) = Event(t, SCREEN_OFF)
    private fun unlock(t: Long) = Event(t, UNLOCK)
    private fun resume(t: Long, p: String, c: String = "Main") = Event(t, APP_RESUMED, p, c)
    private fun pause(t: Long, p: String, c: String = "Main") = Event(t, APP_PAUSED, p, c)

    @Test
    fun `counts pick-ups, unlocks, opens and time`() {
        val m = UsageMetrics.compute(
            listOf(
                on(0), unlock(1_000),
                resume(2_000, home), pause(3_000, home),
                resume(3_000, "chat"), pause(63_000, "chat"),
                resume(63_000, home), pause(64_000, home),
                resume(64_000, "feed"), pause(124_000, "feed"),
                off(124_000),
            ),
            from = 0, end = 200_000, excluded = excluded,
        )
        assertEquals(1, m.pickups)
        assertEquals(1, m.unlocks)
        assertEquals(2, m.appOpens)
        assertEquals(124_000, m.screenOnMs)
        assertEquals(120_000, m.appTimeMs)
        assertEquals(1, m.sessionsWithApps)
        assertEquals(1.0, m.avgSwitchesPerSession, 1e-9)
    }

    @Test
    fun `activities inside one app are a single open`() {
        val m = UsageMetrics.compute(
            listOf(
                on(0),
                resume(0, "chat", "List"), pause(10_000, "chat", "List"),
                resume(10_000, "chat", "Thread"), pause(20_000, "chat", "Thread"),
                off(20_000),
            ),
            from = 0, end = 30_000, excluded = excluded,
        )
        assertEquals(1, m.appOpens)
        assertEquals(20_000, m.apps.single().timeMs)
        assertEquals(0.0, m.avgSwitchesPerSession, 1e-9)
    }

    @Test
    fun `returning to an app after another one is a new open`() {
        val m = UsageMetrics.compute(
            listOf(
                on(0),
                resume(0, "chat"), pause(1, "chat"),
                resume(1, "feed"), pause(2, "feed"),
                resume(2, "chat"), pause(3, "chat"),
                off(3),
            ),
            from = 0, end = 10, excluded = excluded,
        )
        assertEquals(3, m.appOpens)
        assertEquals(2.0, m.avgSwitchesPerSession, 1e-9)
    }

    @Test
    fun `screen off ends the app interval and a new session reopens it`() {
        val m = UsageMetrics.compute(
            listOf(
                on(0), resume(0, "chat"), off(5_000),
                on(10_000), resume(10_000, "chat"), off(12_000),
            ),
            from = 0, end = 20_000, excluded = excluded,
        )
        assertEquals(2, m.pickups)
        assertEquals(2, m.appOpens)
        assertEquals(7_000, m.appTimeMs)
        assertEquals(2, m.sessionsWithApps)
    }

    @Test
    fun `intervals are clipped to the window and earlier counts are ignored`() {
        val m = UsageMetrics.compute(
            listOf(on(-5_000), resume(-5_000, "chat"), pause(5_000, "chat"), off(5_000)),
            from = 0, end = 10_000, excluded = excluded,
        )
        assertEquals(0, m.pickups)
        assertEquals(0, m.appOpens)
        assertEquals(5_000, m.appTimeMs)
        assertEquals(5_000, m.screenOnMs)
        assertEquals(0, m.sessionsWithApps)
    }

    @Test
    fun `open interval is closed at end`() {
        val m = UsageMetrics.compute(
            listOf(on(0), resume(1_000, "chat")),
            from = 0, end = 4_000, excluded = excluded,
        )
        assertEquals(3_000, m.appTimeMs)
        assertEquals(4_000, m.screenOnMs)
    }

    @Test
    fun `a session left open by a shutdown without screen off ends at its last event`() {
        val m = UsageMetrics.compute(
            listOf(
                on(0), resume(1_000, "chat"), pause(2_000, "chat"),
                // phone died here; nothing until it starts again
                Event(100_000, EventType.DEVICE_STARTUP), on(100_000), off(101_000),
            ),
            from = 0, end = 200_000, excluded = excluded,
        )
        assertEquals(3_000, m.screenOnMs)
        assertEquals(1_000, m.appTimeMs)
        assertEquals(2, m.pickups)
    }

    @Test
    fun `a second screen on without screen off closes the first session at its last event`() {
        val m = UsageMetrics.compute(
            listOf(on(0), resume(1_000, "chat"), pause(2_000, "chat"), on(50_000), off(51_000)),
            from = 0, end = 60_000, excluded = excluded,
        )
        assertEquals(3_000, m.screenOnMs)
    }
}
