package com.example.s24.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.s24.status.Battery
import com.example.s24.status.Headphones
import kotlin.math.roundToInt
import android.graphics.Path as OutlinePath

private val ChipHeight = 20.dp
private val ChipIcon = 13.dp
private val PillIcon = 22.dp

/** The sliders' margin to their card, and the gap between the two. */
private val SliderMargin = 14.dp
private val SliderGap = 12.dp

private enum class Glyph { Battery, Bolt, Headphones, Sun, Speaker }

/**
 * Small glass chips for the phone's battery and, once a headset is connected, the headphones'.
 * Until Bluetooth is allowed, a headphones-only chip asks for it when tapped.
 */
@Composable
fun BatteryChips(
    battery: Battery?,
    headphones: Headphones?,
    bluetoothAllowed: Boolean,
    onAllowBluetooth: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Chip(if (battery?.charging == true) Glyph.Bolt else Glyph.Battery, battery?.let { "${it.percent}%" } ?: "- -")
        when {
            !bluetoothAllowed -> Chip(Glyph.Headphones, null, onAllowBluetooth)
            headphones != null -> Chip(Glyph.Headphones, headphones.percent?.let { "$it%" } ?: "- -")
        }
    }
}

/**
 * Brightness and media volume as two tall rounded rectangles side by side, without a card,
 * filling from the bottom like iOS Control Center, each with its icon at the foot. They sit where
 * they would inside a card like the ride card beside them, with corners to match.
 */
@Composable
fun VerticalSliders(
    brightness: Float,
    onBrightness: (Float) -> Unit,
    volume: Float,
    onVolume: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    // No card around them; they keep the place and corners they'd have inside one.
    Box(modifier) {
        Row(
            Modifier.fillMaxSize().padding(SliderMargin),
            horizontalArrangement = Arrangement.spacedBy(SliderGap),
        ) {
            GlassSlider(brightness, onBrightness, Glyph.Sun, "Brightness", Modifier.weight(1f).fillMaxHeight())
            GlassSlider(volume, onVolume, Glyph.Speaker, "Volume", Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/** A small glass pill holding an icon and, if given, a value. */
@Composable
private fun Chip(glyph: Glyph, text: String?, onClick: (() -> Unit)? = null) {
    // No pill around it: just the icon and value, small, so the notification icons get the room.
    Row(
        Modifier
            .height(ChipHeight)
            .then(if (onClick != null) Modifier.clickable(interactionSource = null, indication = null, onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(ChipIcon)) { glassShape(glyphOutline(glyph, 0f, 0f, size.minDimension)) }
        if (text != null) {
            Spacer(Modifier.width(4.dp))
            GlassText(text, 12.sp)
        }
    }
}

/**
 * A tall glass pill, filled from the bottom as far as [value] (0 to 1), with its icon inside at
 * the foot: light on the empty glass, dark where the fill covers it. Drag or tap anywhere up and
 * down it; a light tick every tenth of the way.
 */
@Composable
private fun GlassSlider(value: Float, onChange: (Float) -> Unit, glyph: Glyph, label: String, modifier: Modifier) {
    val view = LocalView.current
    val change by rememberUpdatedState(onChange)
    var lastStep by remember { mutableFloatStateOf(-1f) }
    fun set(y: Float, height: Float) {
        val v = (1f - y / height).coerceIn(0f, 1f)
        val step = (v * 10).roundToInt().toFloat()
        if (step != lastStep) {
            lastStep = step
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
        change(v)
    }
    Canvas(
        modifier
            .semantics { contentDescription = "$label ${(value * 100).roundToInt()}%" }
            .pointerInput(Unit) { detectTapGestures { set(it.y, size.height.toFloat()) } }
            .pointerInput(Unit) { detectVerticalDragGestures { c, _ -> set(c.position.y, size.height.toFloat()) } }
    ) {
        val w = size.width
        val h = size.height
        // Corners that follow the card's around them: its radius less the margin between.
        val corner = (CardRadius - SliderMargin).toPx().coerceAtMost(w / 2)
        val pill = androidx.compose.ui.graphics.Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, CornerRadius(corner)))
        }
        // The empty glass, with a lit edge.
        drawPath(pill, Color.White.copy(alpha = 0.07f))
        drawPath(
            pill,
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.06f))),
            style = Stroke(0.8.dp.toPx()),
        )
        // The fill, cut to the pill so its top is a straight edge, as in iOS.
        val top = h * (1f - value)
        clipPath(pill) {
            val fillSize = Size(w, h - top)
            if (Look.glass) drawRect(
                Brush.horizontalGradient(
                    0f to Color.White.copy(alpha = 0.80f),
                    0.6f to Color.White.copy(alpha = 0.64f),
                    1f to Color.White.copy(alpha = 0.74f),
                ),
                topLeft = Offset(0f, top),
                size = fillSize,
            ) else drawRect(FlatInk.copy(alpha = 0.72f), topLeft = Offset(0f, top), size = fillSize)
        }
        // The icon at the foot: glass above the fill, dark where the fill is behind it.
        val side = PillIcon.toPx()
        val outline = glyphOutline(glyph, (w - side) / 2, h - side - (w - side) / 2.6f, side)
        clipRect(bottom = top) { glassShape(outline) }
        clipRect(top = top) { drawPath(outline.asComposePath(), Color.Black.copy(alpha = 0.55f)) }
    }
}

/** A control icon's solid outline in pixels, filling a [side] square at [left], [top]. */
private fun glyphOutline(glyph: Glyph, left: Float, top: Float, side: Float): OutlinePath {
    fun x(v: Float) = left + v * side
    fun y(v: Float) = top + v * side
    val lines = OutlinePath()
    val solids = OutlinePath()
    val dir = OutlinePath.Direction.CW
    when (glyph) {
        Glyph.Battery, Glyph.Bolt -> {
            // An upright battery with its nub on top.
            lines.addRoundRect(x(0.26f), y(0.16f), x(0.74f), y(0.94f), 0.08f * side, 0.08f * side, dir)
            solids.addRect(x(0.4f), y(0.04f), x(0.6f), y(0.14f), dir)
            if (glyph == Glyph.Bolt) {
                solids.moveTo(x(0.56f), y(0.28f)); solids.lineTo(x(0.38f), y(0.58f)); solids.lineTo(x(0.5f), y(0.58f))
                solids.lineTo(x(0.44f), y(0.84f)); solids.lineTo(x(0.62f), y(0.5f)); solids.lineTo(x(0.5f), y(0.5f))
                solids.close()
            } else {
                solids.addRect(x(0.36f), y(0.5f), x(0.64f), y(0.84f), dir)
            }
        }
        Glyph.Headphones -> {
            lines.addArc(x(0.12f), y(0.1f), x(0.88f), y(0.86f), 180f, 180f)
            lines.moveTo(x(0.12f), y(0.48f)); lines.lineTo(x(0.12f), y(0.62f))
            lines.moveTo(x(0.88f), y(0.48f)); lines.lineTo(x(0.88f), y(0.62f))
            solids.addRoundRect(x(0.06f), y(0.56f), x(0.32f), y(0.94f), 0.08f * side, 0.08f * side, dir)
            solids.addRoundRect(x(0.68f), y(0.56f), x(0.94f), y(0.94f), 0.08f * side, 0.08f * side, dir)
        }
        Glyph.Sun -> {
            solids.addCircle(x(0.5f), y(0.5f), 0.2f * side, dir)
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0)
                val c = Math.cos(a).toFloat()
                val s = Math.sin(a).toFloat()
                lines.moveTo(x(0.5f + c * 0.32f), y(0.5f + s * 0.32f))
                lines.lineTo(x(0.5f + c * 0.44f), y(0.5f + s * 0.44f))
            }
        }
        Glyph.Speaker -> {
            solids.moveTo(x(0.06f), y(0.36f)); solids.lineTo(x(0.24f), y(0.36f)); solids.lineTo(x(0.46f), y(0.14f))
            solids.lineTo(x(0.46f), y(0.86f)); solids.lineTo(x(0.24f), y(0.64f)); solids.lineTo(x(0.06f), y(0.64f))
            solids.close()
            lines.addArc(x(0.42f), y(0.3f), x(0.72f), y(0.7f), -50f, 100f)
            lines.addArc(x(0.42f), y(0.14f), x(0.94f), y(0.86f), -50f, 100f)
        }
    }
    return strokeOutline(lines, 0.09f * side, solids)
}
