package com.example.s24.ui

import android.content.Context
import android.graphics.drawable.Drawable
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.example.s24.nav.AlertApp
import com.example.s24.weather.Sky
import com.example.s24.weather.Weather
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.graphics.Path as OutlinePath

private val ClockSize = 70.sp
private val TemperatureSize = 20.sp
private val AppIconSize = 26.dp
private val AppIconGap = 8.dp
private const val MAX_APPS = 4

/** How tall a font's digits are, as a share of its size (as in the ride card). */
private const val DIGIT_PER_EM = 0.71f
private const val LINE = 1.05f

/** The bottom strip's left half, without a card: the time in the lock-screen style. */
@Composable
fun ClockPanel(tint: Color, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(start = 14.dp, end = 6.dp), contentAlignment = Alignment.CenterStart) {
        Clock(tint)
    }
}

/**
 * The bottom strip's right half, without a card: the weather from OnePlus Weather, the battery
 * chips ([batteries]), and the icons of apps with notifications waiting.
 */
@Composable
fun StatusPanel(
    weather: Weather?,
    weatherAvailable: Boolean,
    weatherNeedsPermission: Boolean,
    apps: List<AlertApp>,
    tint: Color,
    onWeatherClick: () -> Unit,
    batteries: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().padding(start = 14.dp, end = 6.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        if (weatherAvailable) {
            val tap = Modifier.clickable(interactionSource = null, indication = null, onClick = onWeatherClick)
            if (weatherNeedsPermission) {
                GlassText("Tap to show weather", 14.sp, tap, strength = 0.75f)
            } else {
                WeatherRow(weather, tint, tap)
            }
        }
        batteries()
        AppIcons(apps)
    }
}

/** The time, following the phone's 12 / 24-hour setting, without AM / PM. */
@Composable
private fun Clock(tint: Color) {
    val context = LocalContext.current
    val time by produceState(timeText(context)) {
        while (true) {
            value = timeText(context)
            // Wake just after the next minute begins.
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
        }
    }
    LockLine(time, ClockSize, tint, icon = null)
}

private fun timeText(context: Context): String {
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date())
}

@Composable
private fun WeatherRow(weather: Weather?, tint: Color, modifier: Modifier) {
    val sky = weather?.sky ?: weather?.condition?.let(::skyOfWords)
    LockLine(weather?.temperature ?: "--°", TemperatureSize, tint, sky, modifier)
}

/**
 * A line in the lock screen's clock style, tinted with the wallpaper's colour, with an optional
 * glass weather icon in front.
 */
@Composable
private fun LockLine(
    text: String,
    textSize: androidx.compose.ui.unit.TextUnit,
    tint: Color,
    icon: Sky?,
    modifier: Modifier = Modifier,
) {
    val glass = remember { LockDigits() }
    val rowHeight = with(LocalDensity.current) { (textSize * LINE).toDp() }
    Canvas(
        modifier
            .fillMaxWidth()
            .height(rowHeight)
            .semantics { contentDescription = text }
    ) {
        val digits = textSize.toPx() * DIGIT_PER_EM
        var shift = 0f
        if (icon != null) {
            val side = digits * 1.45f
            glassShape(skyOutline(icon, 0f, center.y - side / 2, side))
            shift = side + 8.dp.toPx()
        }
        translate(left = shift) {
            glass.run { draw(text, tint, digitHeight = digits, maxWidth = size.width - shift) }
        }
    }
}

/** Up to four app icons, newest first, then how many more there are. */
@Composable
private fun AppIcons(apps: List<AlertApp>) {
    Row(
        Modifier.fillMaxWidth().height(AppIconSize),
        horizontalArrangement = Arrangement.spacedBy(AppIconGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        apps.take(MAX_APPS).forEach { app -> AppIcon(app) }
        if (apps.size > MAX_APPS) GlassText("+${apps.size - MAX_APPS}", 15.sp, strength = 0.85f)
    }
}

@Composable
private fun AppIcon(app: AlertApp) {
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { AppIconSize.roundToPx() }
    val picture = remember(app) { iconOf(context, app, sizePx) } ?: return
    // Round, like the sketch; adaptive icons are full squares otherwise.
    Image(picture, contentDescription = app.packageName, Modifier.size(AppIconSize).clip(CircleShape).alpha(0.92f))
}

/** The app's own launcher icon; failing that, the notification's small icon. */
private fun iconOf(context: Context, app: AlertApp, sizePx: Int): ImageBitmap? {
    val drawable: Drawable = runCatching { context.packageManager.getApplicationIcon(app.packageName) }.getOrNull()
        ?: app.smallIcon?.loadDrawable(context)?.mutate()?.apply { setTint(android.graphics.Color.WHITE) }
        ?: return null
    return drawable.toBitmap(sizePx, sizePx).asImageBitmap()
}

/** Matches weather words to an icon, for when there's no picture to go by. */
internal fun skyOfWords(condition: String): Sky {
    val c = condition.lowercase()
    return when {
        "thunder" in c || "storm" in c -> Sky.Storm
        "snow" in c || "sleet" in c || "hail" in c || "ice" in c -> Sky.Snow
        "rain" in c || "shower" in c || "drizzle" in c -> Sky.Rain
        "fog" in c || "mist" in c || "haze" in c || "smog" in c || "dust" in c || "sand" in c -> Sky.Fog
        "partly" in c || "mostly sunny" in c || "mostly clear" in c || "intervals" in c -> Sky.PartlyCloudy
        "cloud" in c || "overcast" in c -> Sky.Cloud
        else -> Sky.Sun
    }
}

/** A weather icon's solid outline in pixels, filling a [side] square at [left], [top]. */
private fun skyOutline(sky: Sky, left: Float, top: Float, side: Float): OutlinePath {
    fun x(v: Float) = left + v * side
    fun y(v: Float) = top + v * side
    val lines = OutlinePath()
    val solids = OutlinePath()
    val dir = OutlinePath.Direction.CW

    /** A puffy cloud, [scale] of the square, its base [baseY] down and centred on [cx]. */
    fun cloud(cx: Float, baseY: Float, scale: Float) {
        val s = side * scale
        val bx = x(cx)
        val by = y(baseY)
        solids.addRoundRect(bx - 0.46f * s, by - 0.3f * s, bx + 0.46f * s, by, 0.15f * s, 0.15f * s, dir)
        solids.addCircle(bx - 0.18f * s, by - 0.3f * s, 0.2f * s, dir)
        solids.addCircle(bx + 0.1f * s, by - 0.38f * s, 0.28f * s, dir)
    }

    fun sun(cx: Float, cy: Float, r: Float, rays: Boolean) {
        solids.addCircle(x(cx), y(cy), r * side, dir)
        if (!rays) return
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0)
            val cos = Math.cos(a).toFloat()
            val sin = Math.sin(a).toFloat()
            lines.moveTo(x(cx) + cos * r * 1.55f * side, y(cy) + sin * r * 1.55f * side)
            lines.lineTo(x(cx) + cos * r * 2.05f * side, y(cy) + sin * r * 2.05f * side)
        }
    }

    /** A crescent: a disc with a bite taken out of its upper right. */
    fun moon(cx: Float, cy: Float, r: Float) {
        val disc = OutlinePath().apply { addCircle(x(cx), y(cy), r * side, dir) }
        val bite = OutlinePath().apply { addCircle(x(cx + r * 0.55f), y(cy - r * 0.45f), r * 0.85f * side, dir) }
        disc.op(bite, OutlinePath.Op.DIFFERENCE)
        solids.addPath(disc)
    }

    when (sky) {
        Sky.Sun -> sun(0.5f, 0.5f, 0.2f, rays = true)
        Sky.Moon -> moon(0.5f, 0.5f, 0.36f)
        Sky.CloudyNight -> {
            moon(0.62f, 0.34f, 0.22f)
            cloud(0.44f, 0.84f, 0.8f)
        }
        Sky.PartlyCloudy -> {
            sun(0.64f, 0.34f, 0.17f, rays = false)
            cloud(0.44f, 0.84f, 0.8f)
        }
        Sky.Cloud -> cloud(0.5f, 0.78f, 0.95f)
        Sky.Rain -> {
            cloud(0.5f, 0.6f, 0.9f)
            for (cx in listOf(0.3f, 0.5f, 0.7f)) {
                lines.moveTo(x(cx + 0.04f), y(0.72f)); lines.lineTo(x(cx - 0.04f), y(0.92f))
            }
        }
        Sky.Storm -> {
            cloud(0.5f, 0.6f, 0.9f)
            solids.moveTo(x(0.54f), y(0.6f)); solids.lineTo(x(0.38f), y(0.8f)); solids.lineTo(x(0.5f), y(0.8f))
            solids.lineTo(x(0.42f), y(0.98f)); solids.lineTo(x(0.64f), y(0.74f)); solids.lineTo(x(0.52f), y(0.74f))
            solids.lineTo(x(0.6f), y(0.6f)); solids.close()
        }
        Sky.Snow -> {
            cloud(0.5f, 0.6f, 0.9f)
            for ((cx, cy) in listOf(0.3f to 0.76f, 0.5f to 0.86f, 0.7f to 0.76f)) {
                solids.addCircle(x(cx), y(cy), 0.05f * side, dir)
            }
        }
        Sky.Fog -> {
            for ((cy, w) in listOf(0.3f to 0.6f, 0.5f to 0.76f, 0.7f to 0.6f)) {
                lines.moveTo(x(0.5f - w / 2), y(cy)); lines.lineTo(x(0.5f + w / 2), y(cy))
            }
        }
    }
    return strokeOutline(lines, 0.08f * side, solids)
}
