package com.boba.pet

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process

enum class AppKind { HOME, SOCIAL, MESSAGING, OTHER }

/** Reads only the package name of the app in front, and only with Usage Access. Nothing is stored or sent. */
class ScreenContext(private val context: Context) {
    private val usage = context.getSystemService(UsageStatsManager::class.java)
    var front: String? = null
        private set
    private var queried = 0L
    private val social = setOf("com.instagram.android", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill",
        "com.google.android.youtube", "com.facebook.katana", "com.twitter.android", "com.instagram.barcelona", "com.reddit.frontpage", "com.snapchat.android")
    private val messaging = setOf("com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger",
        "com.facebook.orca", "org.thoughtcrime.securesms", "com.google.android.apps.messaging", "jp.naver.line.android")

    fun allowed() = hasAccess(context)

    private var home: String? = null
    private var homeChecked = 0L

    fun current(): AppKind {
        if (!allowed()) { front = null; queried = 0L; return AppKind.OTHER }
        runCatching { readEvents() }
        return classify()
    }

    private fun readEvents() {
        val now = System.currentTimeMillis()
        val events = usage.queryEvents(if (queried == 0L) now - 3_600_000 else queried - 2000, now)
        queried = now
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            // 1 = activity moved to the foreground
            if (event.eventType == 1 && event.packageName != context.packageName) front = event.packageName
        }
    }

    private fun classify(): AppKind {
        // The launcher rarely changes, so look it up once a minute, not every 3 seconds
        val now = System.currentTimeMillis()
        if (now - homeChecked > 60_000) {
            homeChecked = now
            home = context.packageManager.resolveActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        }
        return when (front) {
            null -> AppKind.OTHER
            home -> AppKind.HOME
            in social -> AppKind.SOCIAL
            in messaging -> AppKind.MESSAGING
            else -> AppKind.OTHER
        }
    }

    companion object {
        @Suppress("DEPRECATION")
        fun hasAccess(c: Context): Boolean {
            val ops = c.getSystemService(AppOpsManager::class.java)
            val op = AppOpsManager.OPSTR_GET_USAGE_STATS
            val mode = if (Build.VERSION.SDK_INT >= 29) ops.unsafeCheckOpNoThrow(op, Process.myUid(), c.packageName)
                else ops.checkOpNoThrow(op, Process.myUid(), c.packageName)
            return mode == AppOpsManager.MODE_ALLOWED
        }
    }
}
