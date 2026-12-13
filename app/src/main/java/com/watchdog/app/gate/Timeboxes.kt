package com.watchdog.app.gate

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

/** One time box per app, kept in memory and in prefs so a process restart keeps them. */
object Timeboxes {
    private const val PREFS = "timeboxes"
    private val boxes = LinkedHashMap<String, Timebox>()
    @Volatile private var loaded = false

    @Synchronized fun get(context: Context, pkg: String): Timebox? = load(context)[pkg]

    @Synchronized fun all(context: Context): List<Timebox> = load(context).values.toList()

    @Synchronized fun put(context: Context, t: Timebox) {
        load(context)[t.packageName] = t
        save(context)
        WatchdogAccessibilityService.instance?.reschedule()
    }

    @Synchronized fun remove(context: Context, pkg: String) {
        if (load(context).remove(pkg) != null) save(context)
    }

    @Synchronized fun clear(context: Context) {
        load(context).clear()
        save(context)
    }

    private fun load(context: Context): MutableMap<String, Timebox> {
        if (!loaded) {
            val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("all", null)
            if (raw != null) runCatching {
                val a = JSONArray(raw)
                for (i in 0 until a.length()) {
                    val o = a.getJSONObject(i)
                    val t = Timebox(o.getString("pkg"), o.getString("intention"), o.getInt("minutes"), o.getLong("endsAt"), o.getBoolean("closed"))
                    boxes[t.packageName] = t
                }
            }
            loaded = true
        }
        return boxes
    }

    private fun save(context: Context) {
        val a = JSONArray()
        boxes.values.forEach {
            a.put(JSONObject().put("pkg", it.packageName).put("intention", it.intention).put("minutes", it.minutes).put("endsAt", it.endsAt).put("closed", it.closed))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString("all", a.toString()) }
    }
}
