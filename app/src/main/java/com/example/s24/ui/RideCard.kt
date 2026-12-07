package com.example.s24.ui

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.s24.tracker.GeoTracker
import com.example.s24.tracker.Ride
import com.example.s24.tracker.averageSpeed
import com.example.s24.tracker.rideClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.graphics.Path as OutlinePath

/** The same orange as the speedometer's marker. */
private val RideOrange = Color(0xFFFF9500)

// Starting sizes, before anything is shrunk to fit. Time > distance > average speed, always.
private val TimeSize = 38.sp
private val DistanceSize = 34.sp
private val AverageSize = 28.sp

/** Each step down the size order is at most this share of the one above. */
private const val STEP = 0.8f

/** Distance may come a little closer to the time, but stays smaller. */
private const val DISTANCE_STEP = 0.9f

/** How much of the font size a digit fills; must match [GlassNumber]. */
private const val DIGIT_PER_EM = 0.71f

private val IconGap = 7.dp

private enum class Icon { Clock, Route, Gauge }

// Positions from the user's sketch, as shares of the card's width (X) and height (Y).
/** The line the three icons are centred on. */
private const val ICON_X = 0.18f
/** The middle of the time and distance rows; the average follows at the same spacing. */
private val ROW_Y = floatArrayOf(0.205f, 0.42f)
/** The orange disc's diameter as seen, and how far it sits in from the card's right and bottom. */
private val ButtonDisc = 75.dp
private val ButtonMargin = 10.dp

/** The disc fills this share of the button; the rest is room for its shadow and glow. */
private const val DISC_SHARE = 0.9f

/** The ride time's digits sit this much closer together (in ems); no squashing or stretching. */
private const val TIME_SPACING = -0.06f

/** "km/h" after the average is this share of the number's height. */
private const val UNIT = 0.5f

/** Icons are a touch taller than the digits beside them. */
private const val ICON = 1.1f

/**
 * Geo Tracker's ride: time, distance and average speed down the left, each after its icon, and the
 * orange glass pause / continue button bottom right. Only Pause and Go are ever pressed, never Stop.
 */
@Composable
fun RideContent(ride: Ride?, hasAccess: Boolean) {
    if (ride == null) {
        Column(
            Modifier.fillMaxSize().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (hasAccess) {
                GlassText("Not recording", 15.sp, align = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                GlassText("Tap to open Geo Tracker", 11.sp, align = TextAlign.Center, strength = 0.65f)
            } else {
                GlassText("Tap to allow\nnotification access", 15.sp, align = TextAlign.Center, maxLines = 2)
            }
        }
        return
    }

    // The time ticks once a second, just as the shown second changes, and holds while paused.
    val now by produceState(clockNow(), ride) {
        while (true) {
            value = clockNow()
            if (ride.paused) break
            val elapsed = ride.timer?.elapsedMs(value.first, value.second) ?: 0L
            delay(1_000L - elapsed.mod(1_000L) + 15L)
        }
    }
    val time = ride.timer?.let { rideClock(it.elapsedMs(now.first, now.second)) } ?: "-:--"
    val distance = ride.distance ?: "- -"
    val elapsed = ride.timer?.elapsedMs(now.first, now.second)
    val average = elapsed?.let { averageSpeed(ride.distance, it) } ?: "- -"

    // Laid out from the user's sketch, as shares of the card: three rows spread down the card,
    // icons centred on one line near the left, each value straight after its icon, and the
    // button bottom right with the third row beside its top.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val w = with(density) { maxWidth.toPx() }
        val h = with(density) { maxHeight.toPx() }
        val button = ButtonDisc / DISC_SHARE
        val buttonPx = with(density) { button.toPx() }
        // The disc's own edge, not the shadow room around it, sits the margin in from the card.
        val shadowRoom = (buttonPx - with(density) { ButtonDisc.toPx() }) / 2
        val buttonLeft = w - with(density) { ButtonMargin.toPx() } - buttonPx + shadowRoom
        val buttonTop = h - with(density) { ButtonMargin.toPx() } - buttonPx + shadowRoom
        val glass = remember { GlassNumber() }
        val gap = with(density) { IconGap.toPx() }
        val pxPerSp = with(density) { 1.sp.toPx() }
        val edge = with(density) { 10.dp.toPx() }

        // Each value as large as its size allows, shrunk only to fit its room.
        fun fit(text: String, start: TextUnit, room: Float, unit: String? = null): Float {
            val digits = start.value * pxPerSp * DIGIT_PER_EM
            val wide = glass.width(text, digits) + (unit?.let { gap * 0.5f + glass.width(it, digits * UNIT) } ?: 0f)
            return start.value * (room / wide).coerceIn(0f, 1f)
        }
        fun textLeft(size: Float) = w * ICON_X + size * pxPerSp * DIGIT_PER_EM * ICON / 2 + gap

        // Just the number; no "km/h" after it.
        val avgNumber = splitUnit(average).first
        val timeSize = fit(time, TimeSize, w - textLeft(TimeSize.value) - edge)
        val distanceSize = minOf(fit(distance, DistanceSize, w - textLeft(DistanceSize.value) - edge), timeSize * DISTANCE_STEP)
        val averageSize = minOf(
            fit(avgNumber, AverageSize, buttonLeft - gap - textLeft(AverageSize.value)),
            distanceSize * STEP,
        )

        Canvas(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = "Ride time $time, distance $distance, average $average" }
        ) {
            // The average sits the same gap below distance as distance sits below the time,
            // measured between the digits themselves.
            fun half(sp: Float) = sp * pxPerSp * DIGIT_PER_EM / 2
            val timeY = size.height * ROW_Y[0]
            val distanceY = size.height * ROW_Y[1]
            val gapBetween = (distanceY - half(distanceSize)) - (timeY + half(timeSize))
            val averageY = distanceY + half(distanceSize) + gapBetween + half(averageSize)
            row(glass, time, null, timeSize, Icon.Clock, timeY, if (ride.paused) 0.5f else 1f, tight = true)
            row(glass, distance, null, distanceSize, Icon.Route, distanceY)
            row(glass, avgNumber, null, averageSize, Icon.Gauge, averageY)
        }
        RideButton(
            ride.paused, button,
            Modifier.offset(
                x = with(density) { buttonLeft.toDp() },
                y = with(density) { buttonTop.toDp() },
            ),
            GeoTracker::pauseOrContinue,
        )
    }
}

/** One row: its icon centred on the icon line, then the value, then any small unit. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.row(
    glass: GlassNumber,
    text: String,
    unit: String?,
    sizeSp: Float,
    icon: Icon,
    centerY: Float,
    alpha: Float = 1f,
    tight: Boolean = false,
) {
    val digits = sizeSp * 1.sp.toPx() * DIGIT_PER_EM
    val side = digits * ICON
    val iconCenter = size.width * ICON_X
    val gap = IconGap.toPx()
    val left = iconCenter + side / 2 + gap
    // Dimmed as a whole while paused.
    drawContext.canvas.saveLayer(
        androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height),
        androidx.compose.ui.graphics.Paint().apply { this.alpha = alpha },
    )
    glassShape(iconOutline(icon, iconCenter - side / 2, centerY - side / 2, side))
    translate(left = left, top = centerY - center.y) {
        if (tight) {
            // Plain digits at their normal size, only set closer together.
            glass.run { draw(text, digitHeight = digits, maxWidth = size.width, fromLeft = true, spacing = TIME_SPACING) }
        } else {
            glass.run { draw(text, digitHeight = digits, maxWidth = size.width, fromLeft = true) }
        }
    }
    if (unit != null) {
        val unitDigits = digits * UNIT
        val unitLeft = left + glass.width(text, digits) + gap * 0.5f
        // Sits on the number's baseline.
        translate(left = unitLeft, top = centerY - center.y + (digits - unitDigits) / 2) {
            glass.run { draw(unit, digitHeight = unitDigits, maxWidth = size.width, fromLeft = true) }
        }
    }
    drawContext.canvas.restore()
}

/** "25 km/h" as "25" and "km/h"; anything else as it is. */
private fun splitUnit(value: String): Pair<String, String?> {
    val space = value.lastIndexOf(' ')
    if (space <= 0 || value.substring(0, space).any { !it.isDigit() && it != '.' && it != ',' }) return value to null
    return value.substring(0, space) to value.substring(space + 1)
}

/**
 * The orange round button: a disc of orange glass with the play / pause symbol as a second layer
 * of clear glass on top. The symbol flows between pause and play as the ride pauses and resumes,
 * the button sinks under the finger, and the phone gives a short tick.
 */
@Composable
private fun RideButton(paused: Boolean, side: Dp, modifier: Modifier, onClick: () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val press by animateFloatAsState(
        if (pressed) 0.84f else 1f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    val bars by animateFloatAsState(
        if (paused) 0f else 1f,
        spring(dampingRatio = 0.7f, stiffness = 380f),
        label = "playPause",
    )
    val kick = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val label = if (paused) "Continue ride" else "Pause ride"

    Box(
        modifier
            .size(side)
            .clickable(interactionSource = touch, indication = null, onClickLabel = label) {
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                scope.launch {
                    kick.animateTo(1f, tween(90))
                    kick.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMediumLow))
                }
                onClick()
            }
            .semantics { contentDescription = label },
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scale = press * (1f + 0.08f * kick.value)
                    scaleX = scale
                    scaleY = scale
                }
        ) {
            // Room around the disc for its shadow.
            val radius = size.minDimension / 2 * DISC_SHARE
            glassDisc(RideOrange, center, radius)
            val icon = radius * 0.92f
            glassShape(playPauseOutline(bars, center.x - icon / 2, center.y - icon / 2, icon))
        }
    }
}

private fun clockNow() = SystemClock.elapsedRealtime() to System.currentTimeMillis()

/** An icon's solid outline in pixels, filling a [side] square at [left], [top]. */
private fun iconOutline(icon: Icon, left: Float, top: Float, side: Float): OutlinePath {
    fun x(v: Float) = left + v * side
    fun y(v: Float) = top + v * side
    val lines = OutlinePath()
    val solids = OutlinePath()
    when (icon) {
        Icon.Clock -> {
            lines.addCircle(x(0.5f), y(0.5f), 0.4f * side, OutlinePath.Direction.CW)
            lines.moveTo(x(0.5f), y(0.26f)); lines.lineTo(x(0.5f), y(0.5f)); lines.lineTo(x(0.68f), y(0.6f))
        }
        // A winding road between two points.
        Icon.Route -> {
            lines.moveTo(x(0.2f), y(0.86f))
            lines.cubicTo(x(0.98f), y(0.86f), x(0.98f), y(0.5f), x(0.5f), y(0.5f))
            lines.cubicTo(x(0.02f), y(0.5f), x(0.02f), y(0.14f), x(0.8f), y(0.14f))
            solids.addCircle(x(0.14f), y(0.86f), 0.11f * side, OutlinePath.Direction.CW)
            solids.addCircle(x(0.86f), y(0.14f), 0.11f * side, OutlinePath.Direction.CW)
        }
        // A speedometer: an arc open at the bottom, and a needle from the middle.
        Icon.Gauge -> {
            lines.addArc(x(0.08f), y(0.12f), x(0.92f), y(0.96f), 140f, 260f)
            lines.moveTo(x(0.5f), y(0.54f)); lines.lineTo(x(0.72f), y(0.32f))
            solids.addCircle(x(0.5f), y(0.54f), 0.09f * side, OutlinePath.Direction.CW)
        }
    }
    return strokeOutline(lines, 0.12f * side, solids)
}
