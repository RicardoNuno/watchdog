package com.watchdog.app.notify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class BatchingTest {
    private val zone = ZoneId.of("Europe/Lisbon")
    private fun t(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()
    private val times = listOf(21 * 60, 12 * 60, 18 * 60)

    @Test fun `next time today`() = assertEquals(t("2026-12-13T18:00"), Batching.nextRelease(t("2026-12-13T12:30"), times, zone))
    @Test fun `exactly at a time goes to the next one`() = assertEquals(t("2026-12-13T18:00"), Batching.nextRelease(t("2026-12-13T12:00"), times, zone))
    @Test fun `after the last time goes to tomorrow`() = assertEquals(t("2026-12-14T12:00"), Batching.nextRelease(t("2026-12-13T22:15"), times, zone))
    @Test fun `early morning`() = assertEquals(t("2026-12-13T12:00"), Batching.nextRelease(t("2026-12-13T06:00"), times, zone))
    @Test fun `no times means nothing is held`() = assertNull(Batching.nextRelease(t("2026-12-13T06:00"), emptyList(), zone))
}
