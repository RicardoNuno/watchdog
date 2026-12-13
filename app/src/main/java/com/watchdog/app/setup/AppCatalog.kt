package com.watchdog.app.setup

import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.telecom.TelecomManager

data class AppInfo(val packageName: String, val label: String)

/** Launchable apps on the phone. Read on demand, never cached in the background. */
class AppCatalog(private val context: Context) {

    fun launchable(): List<AppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != context.packageName }
            .distinctBy { it.first }
            .map { AppInfo(it.first, it.second) }
            .sortedBy { it.label.lowercase() }
    }

    /** Calls and SMS are the essentials every user needs to reach directly. */
    fun defaultDirect(): Set<String> = setOfNotNull(
        context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage,
        Telephony.Sms.getDefaultSmsPackage(context),
    )
}
