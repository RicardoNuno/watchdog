package com.watchdog.app.gate

import android.content.Context
import androidx.core.content.edit

/** The time box running now, kept in memory and in prefs so a process restart keeps it. */
object ActiveTimebox {
    private const val PREFS = "timebox"
    @Volatile private var cached: Timebox? = null
    @Volatile private var loaded = false

    fun get(context: Context): Timebox? {
        if (!loaded) {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            cached = p.getString("pkg", null)?.let {
                Timebox(it, p.getString("intention", "").orEmpty(), p.getInt("minutes", 0), p.getLong("endsAt", 0))
            }
            loaded = true
        }
        return cached
    }

    fun start(context: Context, t: Timebox) {
        cached = t; loaded = true
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putString("pkg", t.packageName); putString("intention", t.intention)
            putInt("minutes", t.minutes); putLong("endsAt", t.endsAt)
        }
    }

    fun clear(context: Context) {
        cached = null; loaded = true
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { clear() }
    }
}
