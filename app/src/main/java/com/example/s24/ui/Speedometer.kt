package com.example.s24.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.s24.speed.MAX_KMH
import com.example.s24.speed.OVERSPEED_AFTER_MS
import com.example.s24.speed.gaugeFraction
import com.example.s24.speed.isOverspeed
import com.example.s24.speed.warningFraction
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val TickDim = Color(0x33FFFFFF)
private val TickLit = Color(0xFFE6E3DF)
private val Needle = Color(0xFFFF9500)

/** Ticks above 75 km/h deepen towards this up to the top of the gauge, at any speed. */
private val TickRed = Color(0xFFD00000)

/** How long the number takes to go fully red, and to clear again. */
private const val REDDEN_MS = 10_000
private const val CLEAR_MS = 800

/** Even the first tick of the red zone is tinted enough to notice. */
private const val FIRST_TINT = 0.2f

// Angles are degrees clockwise from 12 o'clock. The sweep runs from bottom-left, over the top,
// to bottom-right, leaving the bottom side open.
private const val START_DEG = 228f
private const val SWEEP_DEG = 264f
private const val TICK_STEP_DEG = 12f

// Every tick runs between two invisible rounded rectangles, so all the outer ends line up and
// all the inner ends line up.

/** From the card's edge to the outer outline. */
private val TickInset = 8.dp

/** Gap between the two outlines, as a share of the card's shorter side. */
private const val TICK_DEPTH = 0.12f

/** Corner radius of the inner outline. */
private val InnerRadius = 14.dp

private val TickWidth = 4.5.dp

/** The orange marker is thicker than a tick, and reaches a little further in. */
private val NeedleWidth = 6.5.dp
private val NeedleExtra = 3.dp

/**
 * Ticks following the left, top and right edges of the card, all pointing at the centre, with the
 * speed in the middle. Give it the whole card, so the ticks can follow the rounded corners.
 * Ticks light up as far as the current speed, where an orange tick marks it.
 * [kmh] is null when there is no reading.
 */
@Composable
fun Speedometer(kmh: Float?, modifier: Modifier = Modifier) {
    // Glide between the GPS readings.
    val shown by animateFloatAsState(kmh ?: 0f, tween(600, easing = LinearEasing), label = "speed")
    val text = if (kmh == null) "– –" else shown.roundToInt().toString()
    val number = remember { GlassNumber() }

    // The number reddens only after a stretch of overspeed; dropping back restarts the wait.
    val overspeed = isOverspeed(kmh)
    val redness = remember { Animatable(0f) }
    LaunchedEffect(overspeed) {
        if (overspeed) {
            delay(OVERSPEED_AFTER_MS)
            redness.animateTo(1f, tween(REDDEN_MS, easing = LinearEasing))
        } else {
            redness.animateTo(0f, tween(CLEAR_MS))
        }
    }

    Canvas(
        modifier.semantics {
            contentDescription = if (kmh == null) "No speed reading" else "$text kilometres per hour"
        }
    ) {
        val minDim = size.minDimension
        val depth = minDim * TICK_DEPTH
        val needleDeg = if (kmh == null) null else START_DEG + SWEEP_DEG * gaugeFraction(shown)

        val ticks = (SWEEP_DEG / TICK_STEP_DEG).roundToInt()
        // The marker covers the very last tick at top speed, so full red is the one before it.
        val fullRedKmh = MAX_KMH * (ticks - 1) / ticks
        for (i in 0..ticks) {
            val deg = START_DEG + i * TICK_STEP_DEG
            val lit = needleDeg != null && deg <= needleDeg
            // The speed this tick stands for decides how red it is.
            val tickKmh = MAX_KMH * i / ticks
            val red = warningFraction(tickKmh, fullRedKmh)
            edgeTick(
                deg,
                color = when {
                    red > 0f -> lerp(TickLit, TickRed, FIRST_TINT + (1f - FIRST_TINT) * red)
                    lit -> TickLit
                    else -> TickDim
                },
                depth = depth,
                width = TickWidth.toPx(),
            )
        }
        if (needleDeg != null) {
            edgeTick(needleDeg, Needle, depth + NeedleExtra.toPx(), width = NeedleWidth.toPx())
        }

        number.run { draw(text, redness.value) }
    }
}

/** A line between the outer and inner outlines, pointing at the centre, at angle [degrees]. */
private fun DrawScope.edgeTick(degrees: Float, color: Color, depth: Float, width: Float) {
    val inset = TickInset.toPx()
    val rad = Math.toRadians(degrees - 90.0)
    val dir = Offset(cos(rad).toFloat(), sin(rad).toFloat())
    val halfW = size.width / 2f - inset
    val halfH = size.height / 2f - inset
    val outer = distanceToRoundedEdge(dir.x, dir.y, halfW, halfH, CardRadius.toPx() - inset)
    val inner = distanceToRoundedEdge(dir.x, dir.y, halfW - depth, halfH - depth, InnerRadius.toPx())
    // `width` is the stroke width here, not the box width.
    drawLine(color, center + dir * inner, center + dir * outer, width, StrokeCap.Round)
}
