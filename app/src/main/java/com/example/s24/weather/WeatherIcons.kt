package com.example.s24.weather

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.Drawable
import androidx.core.graphics.createBitmap

/** The kinds of sky the dashboard's glass weather icon can show. */
enum class Sky { Sun, Moon, PartlyCloudy, CloudyNight, Cloud, Rain, Storm, Snow, Fog }

private const val SIDE = 24

/** The weather words in OnePlus Weather's icon names. Each family also has _card, _dark... versions. */
private val NAMES = listOf(
    "sunny_day", "sunny_night", "cloudy_day", "cloudy_night", "overcast", "fog", "haze",
    "floating_dust", "sand_dust", "sand_storm", "rain_showers", "rain_moderate", "rain_heavy",
    "rain_storm", "freez_rain", "thundershower", "thundershowers_with_hail", "thunderstorm",
    "hail", "sleet", "snow_light", "snow_heavy", "snow_storm", "wind", "tornado", "typhoon",
)
private val VARIANTS = listOf("", "_card", "_dark", "_dark_card", "_dark_card_oos", "_dark_theme")
private val CARDS = listOf(
    "sunny", "sunny_night", "cloudy", "cloudy_night", "overcast", "fog", "smog", "sand_dust",
    "blowing_dust", "light_rain", "middle_rain", "heavy_rain", "freezing_rain", "thunder_shower",
    "thunder_storm", "thunder_hald", "storm", "hail", "hail_freez", "sleet", "light_snow",
    "middle_snow", "heavy_snow", "heavy_moderate_snow", "wind", "tornado",
)

/**
 * Works out which weather OnePlus Weather's widget icon shows. The widget gives no words for it,
 * so its picture is compared, by shape, with each of OnePlus Weather's own weather icons, and the
 * name of the closest one says what the weather is.
 */
object WeatherIcons {
    private var candidates: List<Pair<String, IntArray>>? = null
    private var lastPicture: IntArray? = null
    private var lastSky: Sky? = null

    fun skyOf(context: Context, picture: Drawable): Sky? {
        val wanted = shapeOf(picture) ?: return null
        if (lastPicture?.contentEquals(wanted) == true) return lastSky
        val all = candidates ?: load(context).also { candidates = it }
        val best = all.minByOrNull { (_, shape) -> difference(shape, wanted) }
        val sky = best?.takeIf { difference(it.second, wanted) < SIDE * SIDE * 40 }?.first?.let(::skyOfName)
        lastPicture = wanted
        lastSky = sky
        return sky
    }

    @SuppressLint("DiscouragedApi")
    private fun load(context: Context): List<Pair<String, IntArray>> {
        val weatherApp = runCatching { context.createPackageContext(WEATHER_WIDGET.packageName, 0) }.getOrNull()
            ?: return emptyList()
        val res = weatherApp.resources
        val names = NAMES.flatMap { name -> VARIANTS.map { "ic_hour_$name$it" } } + CARDS.map { "card_$it" }
        return names.mapNotNull { name ->
            val id = res.getIdentifier(name, "drawable", WEATHER_WIDGET.packageName)
            if (id == 0) return@mapNotNull null
            val drawable = runCatching { res.getDrawable(id, weatherApp.theme) }.getOrNull() ?: return@mapNotNull null
            shapeOf(drawable)?.let { name to it }
        }
    }

    /** The picture's outline: how solid each pixel is, at a small size. Colour is ignored. */
    private fun shapeOf(drawable: Drawable): IntArray? {
        val bitmap = runCatching {
            createBitmap(SIDE, SIDE).also { b ->
                val copy = drawable.constantState?.newDrawable()?.mutate() ?: drawable
                copy.setBounds(0, 0, SIDE, SIDE)
                copy.draw(android.graphics.Canvas(b))
            }
        }.getOrNull() ?: return null
        val pixels = IntArray(SIDE * SIDE)
        bitmap.getPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE)
        bitmap.recycle()
        val alpha = IntArray(pixels.size) { pixels[it] ushr 24 }
        return alpha.takeIf { a -> a.any { it > 0 } }
    }

    private fun difference(a: IntArray, b: IntArray): Int {
        var sum = 0
        for (i in a.indices) sum += kotlin.math.abs(a[i] - b[i])
        return sum
    }
}

/** What an icon's name says the sky is doing. */
internal fun skyOfName(name: String): Sky = when {
    "thunder" in name || "tornado" in name || "typhoon" in name -> Sky.Storm
    "snow" in name || "sleet" in name || "hail" in name || "freez" in name -> Sky.Snow
    "rain" in name || "storm" in name && "sand" !in name -> Sky.Rain
    "fog" in name || "haze" in name || "dust" in name || "sand" in name || "smog" in name -> Sky.Fog
    "overcast" in name || "wind" in name -> Sky.Cloud
    "cloudy_night" in name -> Sky.CloudyNight
    "cloudy" in name -> Sky.PartlyCloudy
    "night" in name -> Sky.Moon
    else -> Sky.Sun
}
