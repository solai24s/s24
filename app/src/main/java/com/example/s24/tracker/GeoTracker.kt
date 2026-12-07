package com.example.s24.tracker

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import kotlin.math.abs
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.os.BundleCompat
import java.text.NumberFormat

const val GEO_TRACKER = "com.ilyabogdanovich.geotracker"
private const val TAG = "GeoTracker"

/** The ride Geo Tracker is recording. Values and units are exactly as Geo Tracker shows them. */
data class Ride(
    val paused: Boolean,
    val timer: RideTimer?,
    val distance: String?,
    val elevation: String?,
)

/** Follows Geo Tracker's recording notification, read by the same notification access as Maps. */
object GeoTracker {
    var ride by mutableStateOf<Ride?>(null)
        private set

    private var shownKey: String? = null
    /** The one button the card may press right now: Pause, or Go / Resume / Continue. */
    private var toggle: PendingIntent? = null

    /** Where the buttons are only in Geo Tracker's own layout: presses the allowed one there. */
    private var pressInLayout: (() -> Unit)? = null

    fun read(sbn: StatusBarNotification, context: Context, debug: Boolean) {
        if (sbn.packageName != GEO_TRACKER) return
        val notification = sbn.notification
        val extras = notification.extras
        val actions = notification.actions.orEmpty()
        val titles = actions.map { it.title?.toString() }
        if (debug) Log.d(TAG, "title=${extras.getCharSequence(Notification.EXTRA_TITLE)} actions=$titles")

        val pause = actions.firstOrNull { isPause(it.title?.toString()) }
        val resume = actions.firstOrNull { isContinue(it.title?.toString()) }
        // No buttons: either Geo Tracker draws its own layout (as on the OnePlus phone), or this is
        // a brief in-between update ("Track recording"), where what's shown is kept.
        if (pause == null && resume == null) {
            readLayout(sbn, context)
            return
        }
        val paused = pause == null

        val metrics = metricsOf(extras)
        val status = statusParts(
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        )
        val timer = metrics["T"]?.let(::timerOf) ?: chronometerOf(notification, paused)
        val distance = metrics["D"]?.let(::textOf)
        val elevation = status["E"]?.let(::withoutMargin)

        shownKey = sbn.key
        toggle = (pause ?: resume)?.actionIntent
        pressInLayout = null
        // While paused, a timer without its own held time keeps the last one shown.
        val held = if (paused && timer !is RideTimer.Held) ride?.timer?.let(::freeze) else null
        ride = Ride(paused, held ?: timer, distance, elevation)
    }

    fun removed(sbn: StatusBarNotification) {
        if (sbn.key == shownKey) clear()
    }

    fun clear() {
        shownKey = null
        toggle = null
        pressInLayout = null
        ride = null
    }

    /**
     * Reads Geo Tracker's own notification layout: ride time, distance and altitude by their view
     * names, and whether it's paused from which of its pause / resume buttons is showing.
     */
    private fun readLayout(sbn: StatusBarNotification, context: Context) {
        @Suppress("DEPRECATION")
        val remote = sbn.notification.bigContentView ?: sbn.notification.contentView ?: return
        val views = inflate(remote, context) ?: return
        val duration = durationMs((views["notification_duration"] as? TextView)?.text?.toString()) ?: return
        val showsPause = views[LAYOUT_PAUSE]?.visibility == View.VISIBLE
        val showsResume = views[LAYOUT_RESUME]?.visibility == View.VISIBLE
        if (!showsPause && !showsResume) return
        val paused = !showsPause

        val now = SystemClock.elapsedRealtime()
        val timer = if (paused) {
            RideTimer.Held(duration)
        } else {
            // Geo Tracker updates every few seconds; keep ticking smoothly unless it's really off.
            val previous = ride?.timer
            if (previous is RideTimer.Running && abs(previous.elapsedMs(now, 0) - duration) < 1_500) previous
            else RideTimer.Running(now - duration)
        }
        val distance = (views["notification_distance"] as? TextView)?.text?.toString()?.trim()
        val elevation = (views["notification_altitude"] as? TextView)?.text?.toString()?.let(::withoutMargin)

        shownKey = sbn.key
        toggle = null
        val button = if (paused) LAYOUT_RESUME else LAYOUT_PAUSE
        pressInLayout = { press(remote, context, button) }
        ride = Ride(paused, timer, distance, elevation)
    }

    /** Taps [button] in a fresh copy of Geo Tracker's layout, as a tap in the shade would. */
    private fun press(remote: RemoteViews, context: Context, button: String) {
        // The hard rule: never anything but pause or resume.
        if (!isSafeLayoutButton(button)) return
        val view = inflate(remote, context)?.get(button) ?: return
        if (view.visibility == View.VISIBLE) view.performClick()
    }

    /** Builds a notification layout off screen, and indexes its views by name. */
    private fun inflate(remote: RemoteViews, context: Context): Map<String, View>? = try {
        val root = remote.apply(context, FrameLayout(context))
        buildMap {
            fun walk(v: View) {
                runCatching { v.resources.getResourceEntryName(v.id) }.getOrNull()?.let { put(it, v) }
                if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
            }
            walk(root)
        }
    } catch (e: Exception) {
        Log.w(TAG, "Couldn't read Geo Tracker's layout", e)
        null
    }

    /** Presses Geo Tracker's own Pause or Go button, as a tap in the notification shade would. */
    fun pauseOrContinue() {
        val intent = toggle ?: run {
            pressInLayout?.invoke()
            return
        }
        val options = if (Build.VERSION.SDK_INT >= 34) {
            // Geo Tracker may bring itself forward (it asks before pausing); let it, while we're on screen.
            ActivityOptions.makeBasic().apply {
                @Suppress("DEPRECATION")
                setPendingIntentBackgroundActivityStartMode(
                    if (Build.VERSION.SDK_INT >= 36) ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
                    else ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                )
            }.toBundle()
        } else null
        try {
            intent.send(null, 0, null, null, null, null, options)
        } catch (e: PendingIntent.CanceledException) {
            Log.w(TAG, "Geo Tracker's button is no longer valid", e)
        }
    }

    fun open(context: Context) {
        val intent = context.packageManager.getLaunchIntentForPackage(GEO_TRACKER) ?: return
        context.startActivity(intent)
    }

    fun isDebug(context: Context) = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    /** Stops a running timer where it is now. */
    private fun freeze(timer: RideTimer): RideTimer = RideTimer.Held(
        timer.elapsedMs(android.os.SystemClock.elapsedRealtime(), System.currentTimeMillis())
    )

    /** Android 17's metric list: label to value bundle. Older Android versions don't send it. */
    private fun metricsOf(extras: Bundle): Map<String, Bundle> {
        val list = BundleCompat.getParcelableArrayList(extras, "android.metrics", Bundle::class.java)
            ?: return emptyMap()
        return list.mapNotNull { metric ->
            val label = metric?.getString("label") ?: return@mapNotNull null
            val value = metric.getBundle("value") ?: return@mapNotNull null
            label to value
        }.toMap()
    }

    private fun timerOf(value: Bundle): RideTimer? = when {
        value.containsKey("pausedDuration") -> RideTimer.Held(value.getLong("pausedDuration"))
        value.containsKey("zeroElapsedRealtime") -> RideTimer.Running(value.getLong("zeroElapsedRealtime"))
        value.containsKey("zeroTime") -> RideTimer.RunningSince(value.getLong("zeroTime"))
        else -> null
    }

    /** A text, whole number or decimal metric, with its unit. */
    private fun textOf(value: Bundle): String? {
        val unit = value.getString("unit")
        @Suppress("DEPRECATION")
        val shown = when (val raw = value.get("value")) {
            is CharSequence -> raw.toString()
            is Int, is Long -> raw.toString()
            is Float -> NumberFormat.getNumberInstance().apply {
                minimumFractionDigits = value.getInt("minDigits", 0)
                maximumFractionDigits = value.getInt("maxDigits", 2)
            }.format(raw)
            else -> return null
        }
        return withUnit(shown, unit)
    }

    /** Older Android: the notification's own chronometer, if it shows one. */
    private fun chronometerOf(notification: Notification, paused: Boolean): RideTimer? {
        if (paused || !notification.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)) return null
        return RideTimer.RunningSince(notification.`when`)
    }
}
