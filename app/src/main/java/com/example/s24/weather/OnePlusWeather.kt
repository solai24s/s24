package com.example.s24.weather

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RemoteViews
import android.graphics.drawable.Drawable
import android.widget.TextView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

private const val TAG = "Weather"
private const val HOST_ID = 0x5724
private const val PREFS = "weather"
private const val KEY_ID = "widgetId"

/** OnePlus Weather's own "today" home-screen widget, which S24 hosts unseen to read from. */
val WEATHER_WIDGET = ComponentName("net.oneplus.weather", "com.oplus.weather.appWidget.TodayWeatherWidgetProvider")

/**
 * The current weather as OnePlus Weather shows it: temperature text like "25°C", its words if the
 * widget has any, and what its weather picture shows.
 */
data class Weather(val temperature: String, val condition: String?, val sky: Sky?)

/**
 * Reads the weather from OnePlus Weather. Its data isn't open to other apps, but its home-screen
 * widget is: S24 hosts that widget off screen (Android asks once to allow it), and picks the
 * temperature and condition out of the text the widget is given. Nothing is ever drawn from it.
 */
object OnePlusWeather {
    var weather by mutableStateOf<Weather?>(null)
        private set

    /** True when Android still has to be asked to let S24 hold the widget. */
    var needsPermission by mutableStateOf(false)
        private set

    private var host: AppWidgetHost? = null
    private var view: AppWidgetHostView? = null
    private var debug = false

    fun isInstalled(context: Context) = AppWidgetManager.getInstance(context).installedProviders
        .any { it.provider == WEATHER_WIDGET }

    /** Starts listening to the widget, binding it first when Android already allows that. */
    fun start(context: Context, debug: Boolean) {
        this.debug = debug
        val app = context.applicationContext
        val manager = AppWidgetManager.getInstance(app)
        val info = manager.installedProviders.firstOrNull { it.provider == WEATHER_WIDGET } ?: return
        val host = host ?: ReadingHost(app).also { host = it }

        var id = prefs(app).getInt(KEY_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (manager.getAppWidgetInfo(id)?.provider != WEATHER_WIDGET) {
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) host.deleteAppWidgetId(id)
            id = host.allocateAppWidgetId()
            prefs(app).edit { putInt(KEY_ID, id) }
            if (!manager.bindAppWidgetIdIfAllowed(id, WEATHER_WIDGET, sizeOptions())) {
                needsPermission = true
                return
            }
        }
        needsPermission = false
        attach(app, id, info)
        // Only after the view exists: listening hands over the widget's latest text, which is
        // otherwise only sent when the weather changes.
        host.startListening()
    }

    fun stop() {
        host?.stopListening()
    }

    /** Asks Android to let S24 hold the widget. The answer comes back to [onBindResult]. */
    fun bindIntent(context: Context): Intent =
        Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, prefs(context).getInt(KEY_ID, 0))
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, WEATHER_WIDGET)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, sizeOptions())

    fun onBindResult(activity: Activity) = start(activity, debug)

    private fun attach(app: Context, id: Int, info: AppWidgetProviderInfo) {
        if (view?.appWidgetId == id) return
        view = host?.createView(app, id, info)
        // Ask for a fresh update, as a launcher would after placing the widget.
        AppWidgetManager.getInstance(app).updateAppWidgetOptions(id, sizeOptions())
    }

    private fun read(root: View) {
        val texts = mutableListOf<Pair<String, String>>()
        var picture: Drawable? = null
        collect(root, texts) { picture = it }
        if (debug) Log.i(TAG, "widget texts: $texts")
        val read = parse(texts) ?: return
        val sky = picture?.let { WeatherIcons.skyOf(root.context, it) }
        weather = read.copy(sky = sky)
    }

    private fun collect(view: View, into: MutableList<Pair<String, String>>, onPicture: (Drawable) -> Unit) {
        if (view is TextView && view.visibility == View.VISIBLE) {
            val text = view.text?.toString()?.trim().orEmpty()
            if (text.isNotEmpty()) {
                into += nameOf(view) to text
            }
        }
        // The weather picture beside the temperature.
        if (view is ImageView && nameOf(view) == "iv_weather_icon") view.drawable?.let(onPicture)
        if (view is ViewGroup) for (i in 0 until view.childCount) collect(view.getChildAt(i), into, onPicture)
    }

    private fun nameOf(view: View) =
        runCatching { view.resources.getResourceEntryName(view.id) }.getOrDefault("?")

    /** A medium widget size, so OnePlus Weather picks its usual layout. */
    private fun sizeOptions() = Bundle().apply {
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 340)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 400)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 240)
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Reads the text out of every update the widget gets, without showing it anywhere. */
    private class ReadingHost(context: Context) : AppWidgetHost(context, HOST_ID) {
        override fun onCreateView(context: Context, id: Int, info: AppWidgetProviderInfo?): AppWidgetHostView =
            object : AppWidgetHostView(context) {
                override fun updateAppWidget(remoteViews: RemoteViews?) {
                    super.updateAppWidget(remoteViews)
                    runCatching { read(this) }.onFailure { Log.w(TAG, "couldn't read the widget", it) }
                }
            }
    }
}
