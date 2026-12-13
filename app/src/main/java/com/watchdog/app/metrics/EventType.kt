package com.watchdog.app.metrics

/** Watchdog's own stable event codes, independent of the Android constants. */
object EventType {
    const val APP_RESUMED = 1
    const val APP_PAUSED = 2
    const val APP_STOPPED = 3
    const val SCREEN_ON = 10
    const val SCREEN_OFF = 11
    const val UNLOCK = 12
    const val LOCK = 13
    const val DEVICE_SHUTDOWN = 20
    const val DEVICE_STARTUP = 21
}
