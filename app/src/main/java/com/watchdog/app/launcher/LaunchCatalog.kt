package com.watchdog.app.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.provider.MediaStore
import android.provider.Telephony
import android.telecom.TelecomManager
import com.watchdog.app.setup.AppCatalog

/** Builds intent-engine candidates: launchable apps tagged by what Android says they handle. */
class LaunchCatalog(private val context: Context) {

    fun candidates(recentOpens: Map<String, Int>): List<Candidate> {
        val pm = context.packageManager
        fun handlers(intent: Intent): Set<String> = pm.queryIntentActivities(intent, 0).map { it.activityInfo.packageName }.toSet()

        val tagged = mutableMapOf<String, MutableSet<Tag>>()
        fun tag(pkgs: Collection<String?>, t: Tag) = pkgs.filterNotNull().forEach { tagged.getOrPut(it) { mutableSetOf() } += t }

        tag(listOf(context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage), Tag.CALL)
        tag(listOf(Telephony.Sms.getDefaultSmsPackage(context)), Tag.SMS)
        tag(handlers(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))), Tag.CHAT)
        tag(MESSENGERS, Tag.CHAT)
        tag(handlers(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))), Tag.EMAIL)
        tag(handlers(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0"))), Tag.MAPS)
        tag(handlers(Intent(MediaStore.ACTION_IMAGE_CAPTURE)), Tag.CAMERA)
        tag(handlers(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.org"))), Tag.BROWSER)

        return AppCatalog(context).launchable().map { app ->
            val tags = tagged[app.packageName].orEmpty().toMutableSet()
            val category = runCatching { pm.getApplicationInfo(app.packageName, 0).category }.getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED)
            when (category) {
                ApplicationInfo.CATEGORY_AUDIO -> tags += Tag.MUSIC
                ApplicationInfo.CATEGORY_VIDEO -> tags += Tag.VIDEO
                ApplicationInfo.CATEGORY_IMAGE -> tags += Tag.PHOTOS
                ApplicationInfo.CATEGORY_SOCIAL -> tags += Tag.SOCIAL
                ApplicationInfo.CATEGORY_NEWS -> tags += Tag.NEWS
                ApplicationInfo.CATEGORY_GAME -> tags += Tag.GAME
                ApplicationInfo.CATEGORY_MAPS -> tags += Tag.MAPS
            }
            Candidate(app.packageName, app.label, tags, recentOpens[app.packageName] ?: 0)
        }
    }

    private companion object {
        /** Messengers that don't declare smsto:. */
        val MESSENGERS = listOf(
            "com.whatsapp", "org.telegram.messenger", "org.thoughtcrime.securesms",
            "com.facebook.orca", "com.discord", "com.Slack", "com.google.android.apps.messaging",
        )
    }
}
