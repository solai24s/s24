package com.example.s24.nav

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.toBitmap
import com.example.s24.tracker.GeoTracker

internal const val MAPS = "com.google.android.apps.maps"
private const val TAG = "MapsNav"

/** The next turn. [arrow] is Maps' own turn picture. */
data class NavStep(val text: NavText, val arrow: Bitmap?)

/** The turn Maps is currently showing, or null when it isn't navigating. */
object Navigation {
    var step by mutableStateOf<NavStep?>(null)
        internal set

    fun hasAccess(context: Context): Boolean =
        context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

    fun listener(context: Context) = ComponentName(context, MapsListenerService::class.java)
}

/**
 * Reads Google Maps' navigation notification, and passes Geo Tracker's on to [GeoTracker].
 * Android only connects this once the user has switched on notification access; every other app
 * is ignored.
 */
class MapsListenerService : NotificationListenerService() {
    private var shownKey: String? = null

    override fun onListenerConnected() {
        // Pick up navigation that was already running.
        activeNotifications?.forEach(::read)
        Alerts.update(activeNotifications)
    }

    override fun onListenerDisconnected() {
        clear()
        GeoTracker.clear()
        Alerts.clear()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        read(sbn)
        Alerts.update(activeNotifications)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.key == shownKey) clear()
        GeoTracker.removed(sbn)
        Alerts.update(activeNotifications)
    }

    private fun clear() {
        shownKey = null
        Navigation.step = null
    }

    private fun read(sbn: StatusBarNotification) {
        // Geo Tracker's recording shares this listener.
        GeoTracker.read(sbn, applicationContext, GeoTracker.isDebug(this))
        if (sbn.packageName != MAPS || !sbn.isOngoing) return
        val notification = sbn.notification
        val extras = notification.extras

        var lines = listOfNotNull(
            extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
        )
        var arrow = notification.getLargeIcon()?.loadDrawable(this)?.toBitmap()
        // Maps often draws its own layout instead of filling in the normal fields.
        if (lines.none { it.isNotBlank() } || arrow == null) {
            val custom = readCustomLayout(notification)
            if (lines.none { it.isNotBlank() }) lines = custom.first
            if (arrow == null) arrow = custom.second
        }

        val text = readNavText(lines)
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            Log.d(TAG, "category=${notification.category} lines=$lines arrow=${arrow != null} read=$text")
        }
        // Maps has other ongoing notifications; navigation is marked as such, or gives a distance.
        if (text == null || (notification.category != Notification.CATEGORY_NAVIGATION && text.distance == null)) return
        shownKey = sbn.key
        Navigation.step = NavStep(text, arrow)
    }

    /** Builds the notification's layout off screen and collects its texts and biggest picture. */
    private fun readCustomLayout(notification: Notification): Pair<List<String>, Bitmap?> {
        return try {
            @Suppress("DEPRECATION")
            val own: RemoteViews? = notification.bigContentView ?: notification.contentView
            val remote: RemoteViews = own
                ?: Notification.Builder.recoverBuilder(this, notification).createBigContentView()
                ?: return emptyList<String>() to null
            val root = remote.apply(applicationContext, FrameLayout(applicationContext))
            val lines = mutableListOf<String>()
            val pictures = mutableListOf<Drawable>()
            collect(root, lines, pictures)
            // A rebuilt standard layout only holds app icons, never a turn arrow.
            if (own == null) return lines to null
            val biggest = pictures.maxByOrNull { it.intrinsicWidth * it.intrinsicHeight }
                ?.takeIf { it.intrinsicWidth > 0 && it.intrinsicHeight > 0 }
            lines to biggest?.toBitmap()
        } catch (e: Exception) {
            // A layout from another app can fail in many ways; showing nothing beats crashing.
            Log.w(TAG, "Couldn't read the notification layout", e)
            emptyList<String>() to null
        }
    }

    private fun collect(view: View, lines: MutableList<String>, pictures: MutableList<Drawable>) {
        if (view.visibility != View.VISIBLE) return
        when (view) {
            is TextView -> lines += view.text.toString()
            is ImageView -> view.drawable?.let { pictures += it }
            is ViewGroup -> for (i in 0 until view.childCount) collect(view.getChildAt(i), lines, pictures)
        }
    }
}
