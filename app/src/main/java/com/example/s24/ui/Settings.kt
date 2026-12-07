package com.example.s24.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.delay

/** The sheet's colour: a dark pane, just lifted off black. */
private val SheetColor = Color(0xFF121212)
private val Orange = Color(0xFFFF8A00)

/** Where a swipe up must start to open settings: the middle of the screen, as shares of it. */
private const val START_X = 0.2f
private const val START_Y = 0.3f

/** A released sheet opens past this share of the way, or when flicked faster than [FLING]. */
/** The sheet's height, as a share of the screen. */
private const val SHEET_SHARE = 0.3f

private const val OPEN_AT = 0.35f
private const val FLING = 900f

/** How open the settings sheet is: 0 closed, 1 fully open. */
class SettingsState(internal val scope: CoroutineScope) {
    internal val progress = Animatable(0f)
    val isOpen get() = progress.value > 0f

    internal fun settle(open: Boolean) {
        scope.launch { progress.animateTo(if (open) 1f else 0f, spring(dampingRatio = 0.85f, stiffness = 500f)) }
    }

    internal fun follow(value: Float) {
        scope.launch { progress.snapTo(value.coerceIn(0f, 1f)) }
    }
}

@Composable
fun rememberSettingsState(): SettingsState {
    val scope = rememberCoroutineScope()
    return androidx.compose.runtime.remember { SettingsState(scope) }
}

/**
 * Opens settings on a swipe up that starts in the middle of the screen; the sheet follows the
 * finger. Swipes that a slider or other control takes for itself are left alone, and a tap on a
 * card still works as before.
 */
fun Modifier.swipeUpForSettings(state: SettingsState) = pointerInput(state) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val w = size.width
        val h = size.height
        val inMiddle = down.position.x in w * START_X..w * (1 - START_X) &&
            down.position.y in h * START_Y..h * (1 - START_Y)
        if (!inMiddle || state.isOpen) return@awaitEachGesture
        val travel = h * SHEET_SHARE
        val slop = viewConfiguration.touchSlop
        val tracker = VelocityTracker()
        var dragging = false
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            val dx = change.position.x - down.position.x
            val dy = change.position.y - down.position.y
            if (!dragging) {
                // A slider already moving under the finger keeps it.
                if (change.isConsumed) return@awaitEachGesture
                if (-dy > slop && abs(dy) > abs(dx)) dragging = true
                else if (abs(dx) > slop || dy > slop) return@awaitEachGesture
            }
            if (dragging) {
                tracker.addPosition(change.uptimeMillis, change.position)
                // Taken, so the card under the finger doesn't also count it as a tap.
                change.consume()
                state.follow(-dy / travel)
            }
        }
        if (dragging) {
            val flick = tracker.calculateVelocity().y
            state.settle(flick < -FLING || (flick < FLING && state.progress.value > OPEN_AT))
        }
    }
}

/**
 * The settings sheet: a dark pane that rises from the bottom over a dimmed dashboard. Swipe it
 * down, tap above it, or go back to close it.
 */
@Composable
fun BoxScope.SettingsSheet(state: SettingsState) {
    val context = LocalContext.current
    val progress = state.progress.value
    if (progress <= 0f) return
    BackHandler { state.settle(false) }

    // The dashboard dims behind; a tap there closes the sheet.
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = progress }
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(interactionSource = null, indication = null) { state.settle(false) },
    )
    val shape = RoundedCornerShape(topStart = CardRadius, topEnd = CardRadius)
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .fillMaxHeight(SHEET_SHARE)
            .graphicsLayer { translationY = (1f - progress) * size.height }
            .clip(shape)
            .background(SheetColor)
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            // Swallows taps so they don't fall through to the dimmed area.
            .clickable(interactionSource = null, indication = null) {}
            .pointerInput(state) {
                val travel = size.height.toFloat()
                val tracker = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = { tracker.resetTracking() },
                    onDragEnd = {
                        val flick = tracker.calculateVelocity().y
                        state.settle(!(flick > FLING || (flick > -FLING && state.progress.value < 1f - OPEN_AT)))
                    },
                    onDragCancel = { state.settle(true) },
                ) { change, dy ->
                    tracker.addPosition(change.uptimeMillis, change.position)
                    change.consume()
                    state.follow(state.progress.value - dy / travel)
                }
            }
            .padding(horizontal = 28.dp),
    ) {
        // The grab handle.
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 12.dp)
                .size(40.dp, 4.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.25f)),
        )
        Spacer(Modifier.height(22.dp))
        GlassText("Settings", 26.sp)
        Spacer(Modifier.height(22.dp))
        GlassToggleRow()
        Spacer(Modifier.weight(1f))
        val version = remember {
            runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
        }
        GlassText(
            "S24" + (version?.let { " $it" } ?: ""), 12.sp,
            Modifier.align(Alignment.CenterHorizontally).padding(bottom = 18.dp),
            strength = 0.4f,
        )
    }
}

/** The liquid glass switch, with what turning it off does. */
@Composable
private fun GlassToggleRow() {
    val context = LocalContext.current
    val view = LocalView.current
    val on = Look.glass
    Row(
        Modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Switch
                contentDescription = "Liquid glass"
                stateDescription = if (on) "On" else "Off"
            }
            .clickable(interactionSource = null, indication = null) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                Look.setGlass(context, !on)
            }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            GlassText("Liquid glass", 19.sp)
            Spacer(Modifier.height(2.dp))
            GlassText(
                "Off: plain dark panes on black, to save battery",
                13.sp, maxLines = 2, strength = 0.6f,
            )
        }
        Spacer(Modifier.width(16.dp))
        Bulb(on)
    }
}

/** A light bulb standing in for the switch: lit when glass is on, flickering as it comes on. */
@Composable
private fun Bulb(on: Boolean) {
    val light = remember { Animatable(if (on) 1f else 0f) }
    LaunchedEffect(on) {
        if (on) {
            // Flick, flick, on: like an old bulb catching.
            light.snapTo(0.9f); delay(60)
            light.snapTo(0.15f); delay(70)
            light.snapTo(0.7f); delay(50)
            light.snapTo(0.25f); delay(90)
            light.animateTo(1f, tween(220))
        } else {
            light.animateTo(0f, tween(260))
        }
    }
    Canvas(Modifier.size(48.dp, 64.dp)) {
        val l = light.value
        val w = size.width
        val r = w * 0.36f
        val cx = w / 2
        val cy = r + 6.dp.toPx()
        val neckTop = cy + r * 0.55f
        val neckBottom = cy + r * 1.45f
        val neckHalf = r * 0.42f

        // The glow around a lit bulb.
        if (l > 0f) {
            drawCircle(
                Brush.radialGradient(
                    listOf(WarmLight.copy(alpha = 0.55f * l), WarmLight.copy(alpha = 0.18f * l), Color.Transparent),
                    center = Offset(cx, cy), radius = r * 2.3f,
                ),
                r * 2.3f, Offset(cx, cy),
            )
        }

        // The glass: a round top narrowing into the neck.
        val glass = android.graphics.Path().apply {
            addCircle(cx, cy, r, android.graphics.Path.Direction.CW)
            val neck = android.graphics.Path().apply {
                moveTo(cx - r * 0.82f, neckTop - r * 0.35f)
                lineTo(cx + r * 0.82f, neckTop - r * 0.35f)
                lineTo(cx + neckHalf, neckBottom)
                lineTo(cx - neckHalf, neckBottom)
                close()
            }
            op(neck, android.graphics.Path.Op.UNION)
        }.asComposePath()
        drawPath(glass, lerp(Color.White.copy(alpha = 0.06f), WarmLight.copy(alpha = 0.95f), l))
        drawPath(glass, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f + 0.25f * l), Color.Transparent), startY = cy - r, endY = neckBottom))
        drawPath(glass, lerp(Color.White.copy(alpha = 0.40f), Color(0xFFFFF3C4), l), style = Stroke(1.4.dp.toPx()))

        // The filament: a little zigzag between two wires.
        val filament = Path().apply {
            moveTo(cx - neckHalf * 0.6f, neckBottom)
            lineTo(cx - r * 0.3f, cy + r * 0.05f)
            val steps = 5
            for (i in 0..steps) {
                val x = cx - r * 0.3f + r * 0.6f * i / steps
                lineTo(x, cy + if (i % 2 == 0) r * 0.05f else -r * 0.18f)
            }
            lineTo(cx + neckHalf * 0.6f, neckBottom)
        }
        drawPath(
            filament,
            lerp(Color.White.copy(alpha = 0.35f), Color.White, l),
            style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // The screw base: three rings, then the tip.
        val ring = 3.2.dp.toPx()
        val baseColor = Color(0xFF9A9A9A)
        for (i in 0 until 3) {
            val top = neckBottom + 1.dp.toPx() + i * (ring + 1.dp.toPx())
            drawRoundRect(
                baseColor.copy(alpha = 0.9f - i * 0.12f),
                topLeft = Offset(cx - neckHalf, top),
                size = Size(neckHalf * 2, ring),
                cornerRadius = CornerRadius(ring / 2),
            )
        }
        val tipTop = neckBottom + 1.dp.toPx() + 3 * (ring + 1.dp.toPx())
        drawRoundRect(
            baseColor.copy(alpha = 0.6f),
            topLeft = Offset(cx - neckHalf * 0.5f, tipTop),
            size = Size(neckHalf, ring * 0.9f),
            cornerRadius = CornerRadius(ring / 2),
        )
    }
}

private val WarmLight = Color(0xFFFFC94D)
