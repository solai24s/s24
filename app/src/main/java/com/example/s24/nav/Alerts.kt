package com.example.s24.nav

import android.app.Notification
import android.graphics.drawable.Icon
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.s24.tracker.GEO_TRACKER

/** Apps that already have a card of their own, or aren't really apps. */
private val SKIPPED = setOf(
    MAPS,
    "com.google.android.apps.youtube.music",
    GEO_TRACKER,
    "android",
    "com.android.systemui",
    "com.example.s24",
)

/** An app with notifications waiting, and the small icon of its newest one as a fallback. */
data class AlertApp(val packageName: String, val smallIcon: Icon?)

/**
 * Which apps have notifications waiting, newest first, one entry per app. Apps that have a card
 * of their own (Maps, YouTube Music, Geo Tracker) and the system are left out, as are ongoing
 * notifications such as "running in the background", which aren't anything to read.
 */
object Alerts {
    var apps by mutableStateOf<List<AlertApp>>(emptyList())
        private set

    fun update(active: Array<StatusBarNotification>?) {
        apps = active.orEmpty()
            .filter(::counts)
            .sortedByDescending { it.postTime }
            .distinctBy { it.packageName }
            .map { AlertApp(it.packageName, it.notification.smallIcon) }
    }

    fun clear() {
        apps = emptyList()
    }

    // One entry per app, so a group's summary and its children count once anyway.
    private fun counts(sbn: StatusBarNotification): Boolean =
        sbn.packageName !in SKIPPED && !sbn.isOngoing &&
            sbn.notification.flags and Notification.FLAG_FOREGROUND_SERVICE == 0
}
