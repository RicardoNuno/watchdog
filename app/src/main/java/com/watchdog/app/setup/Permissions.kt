package com.watchdog.app.setup

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import com.watchdog.app.monitor.UsageAccess

/** What Watchdog needs from Android, how to check it and where the user grants it. */
object Permissions {

    /** Checked by what Android resolves Home to, which also works where RoleManager is unreliable (MIUI). */
    fun isDefaultHome(context: Context): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName == context.packageName
    }

    /** The system "set default home" dialog. Some phones never show it. */
    fun homeRoleRequest(context: Context): Intent? =
        context.getSystemService(RoleManager::class.java)
            ?.takeIf { it.isRoleAvailable(RoleManager.ROLE_HOME) }
            ?.createRequestRoleIntent(RoleManager.ROLE_HOME)

    /** Fallback when the dialog doesn't appear: the settings page where the home app is chosen. */
    fun openHomeSettings(context: Context) = startFirst(
        context,
        Intent(Settings.ACTION_HOME_SETTINGS),
        Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    fun hasUsageAccess(context: Context) = UsageAccess.isGranted(context)

    /** Opens Watchdog's own entry where the system supports it, else the list. */
    fun openUsageAccess(context: Context) = startFirst(
        context,
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${context.packageName}")),
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
    )

    fun hasAccessibility(context: Context) =
        com.watchdog.app.gate.WatchdogAccessibilityService.isEnabled(context)

    /** Android has no direct link to one service; this opens the list, where Watchdog is under downloaded apps. */
    fun openAccessibility(context: Context) = startFirst(
        context,
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
    )

    fun hasNotificationAccess(context: Context) = com.watchdog.app.notify.NotificationGate.isEnabled(context)

    /** Watchdog's own page where the system has one (Android 11+), else the list. */
    fun openNotificationAccess(context: Context) = startFirst(
        context,
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
            Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
            com.watchdog.app.notify.NotificationGate.component(context).flattenToString(),
        ),
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
    )

    private fun startFirst(context: Context, vararg intents: Intent) {
        for (i in intents) {
            try {
                context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
    }
}
