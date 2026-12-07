package com.example.s24.ui

import android.content.Context
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.roundToInt

/** The dock's apps, left to right: Phone, Beeper, Google Pay, Camera. */
private val DOCK_APPS = listOf(
    "com.google.android.dialer",
    "com.beeper.android",
    "com.google.android.apps.nbu.paisa.user",
    "com.oplus.camera",
)

private val DockIconSize = 64.dp

/** A symbol made from an ordinary icon is drawn at this share of the icon, like themed symbols. */
private const val FALLBACK_SCALE = 0.8f

/**
 * Apple's icon shape: a superellipse, |x|^n + |y|^n = 1, flatter-sided than a rounded square and
 * with no visible point where the corner starts.
 */
private const val SQUIRCLE_POWER = 5.0

val SquircleShape = GenericShape { size, _ ->
    val steps = 96
    val rx = size.width / 2
    val ry = size.height / 2
    for (i in 0..steps) {
        val t = 2 * Math.PI * i / steps
        val c = Math.cos(t)
        val s = Math.sin(t)
        val x = rx + rx * Math.signum(c) * Math.pow(Math.abs(c), 2 / SQUIRCLE_POWER)
        val y = ry + ry * Math.signum(s) * Math.pow(Math.abs(s), 2 / SQUIRCLE_POWER)
        if (i == 0) moveTo(x.toFloat(), y.toFloat()) else lineTo(x.toFloat(), y.toFloat())
    }
    close()
}

/** The plain look's lines: the ring around each icon and the symbol's outline. */
private val RingWidth = 1.2.dp
private val OutlineWidth = 1.6.dp

/** The glass look's lit edge around each pane of the symbol. */
private val PaneEdgeWidth = 1.dp

/** The smoky disc behind each symbol in the glass look. */
private val DiscColor = Color(0xFF1A1A1A).copy(alpha = 0.7f)

/**
 * An app's symbol as a white mask, the same symbol as just its outline (plain look), and as a
 * thinner edge that lights the glass panes.
 */
private class DockSymbol(val solid: ImageBitmap, val outline: ImageBitmap, val edge: ImageBitmap)

/**
 * App shortcuts in a row, spaced evenly like Apple's dock. In the glass look each is a flat smoky
 * disc with the app's symbol laid on it as frosted panes of glass, like Apple's clear icons; in
 * the plain look, a thin ring with the symbol as
 * an outline. A tap gives a tick, the icon dips under the finger and springs back, and the app
 * opens. Apps that aren't installed are left out.
 */
@Composable
fun DockApps(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val sizePx = with(density) { DockIconSize.roundToPx() }
    val outlinePx = with(density) { OutlineWidth.toPx() }.roundToInt().coerceAtLeast(1)
    val edgePx = with(density) { PaneEdgeWidth.toPx() }.roundToInt().coerceAtLeast(1)
    val apps = remember {
        DOCK_APPS.mapNotNull { pkg -> symbolOf(context, pkg, sizePx, outlinePx, edgePx)?.let { pkg to it } }
    }
    Row(
        modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        apps.forEach { (pkg, symbol) -> DockIcon(pkg, symbol) }
    }
}

@Composable
private fun DockIcon(packageName: String, symbol: DockSymbol) {
    val context = LocalContext.current
    val view = LocalView.current
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.86f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "dockPress",
    )
    val label = remember(packageName) {
        context.packageManager.runCatching {
            getApplicationLabel(getApplicationInfo(packageName, 0)).toString()
        }.getOrDefault(packageName)
    }
    Box(
        Modifier
            .size(DockIconSize)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .semantics { contentDescription = label }
            .clickable(interactionSource = press, indication = null) {
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                context.packageManager.getLaunchIntentForPackage(packageName)?.let(context::startActivity)
            },
    ) {
        val glass = Look.glass
        // The disc or ring, and the symbol's soft shadow.
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2
            if (glass) {
                // A flat smoky pane, a touch lighter at the top, with a thin edge catching the
                // light top-left and bottom-right. No ball shading.
                drawCircle(DiscColor, r, center)
                drawCircle(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.09f), Color.White.copy(alpha = 0.02f))),
                    r, center,
                )
                val w = 1.dp.toPx()
                drawCircle(
                    Brush.linearGradient(
                        0f to Color.White.copy(alpha = 0.45f),
                        0.45f to Color.White.copy(alpha = 0.06f),
                        1f to Color.White.copy(alpha = 0.22f),
                        start = Offset.Zero, end = Offset(size.width, size.height),
                    ),
                    r - w / 2, center, style = Stroke(w),
                )
                drawImage(
                    symbol.solid, topLeft = Offset(0f, 1.5.dp.toPx()),
                    colorFilter = ColorFilter.tint(Color.Black.copy(alpha = 0.30f)),
                )
            } else {
                val w = RingWidth.toPx()
                drawCircle(FlatInk.copy(alpha = 0.35f), r - w / 2, center, style = Stroke(w))
            }
        }
        // The symbol: clear glass shading, or a plain outline.
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            if (glass) {
                // The pane: see-through frosted white, clearer towards the bottom.
                drawImage(symbol.solid)
                drawRect(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.62f),
                        1f to Color.White.copy(alpha = 0.34f),
                    ),
                    blendMode = BlendMode.SrcIn,
                )
            } else {
                drawImage(symbol.outline, colorFilter = ColorFilter.tint(FlatInk))
            }
        }
        // The panes' lit edges: bright top-left, fading, then catching light again bottom-right.
        if (glass) {
            Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
                drawImage(symbol.edge)
                drawRect(
                    Brush.linearGradient(
                        0f to Color.White.copy(alpha = 0.95f),
                        0.5f to Color.White.copy(alpha = 0.35f),
                        1f to Color.White.copy(alpha = 0.70f),
                        start = Offset.Zero, end = Offset(size.width, size.height),
                    ),
                    blendMode = BlendMode.SrcIn,
                )
            }
        }
    }
}

/**
 * The app's symbol as a white shape: its one-colour layer if it ships one; for the rest, the
 * parts of its picture that stand out from its background. Also makes the shape's outline,
 * [outlinePx] thick.
 */
private fun symbolOf(context: Context, packageName: String, sizePx: Int, outlinePx: Int, edgePx: Int): DockSymbol? {
    val icon = runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull() ?: return null
    // Adaptive icon layers are 108 units with the middle 72 shown, so they're drawn larger.
    val bleed = sizePx / 4
    fun Drawable.fill(canvas: Canvas) {
        setBounds(-bleed, -bleed, sizePx + bleed, sizePx + bleed)
        draw(canvas)
    }
    val adaptive = icon as? AdaptiveIconDrawable
    val mono = if (Build.VERSION.SDK_INT >= 33) adaptive?.monochrome else null
    val out = createBitmap(sizePx, sizePx)
    val canvas = Canvas(out)
    if (mono != null) {
        mono.mutate().setTint(android.graphics.Color.WHITE)
        mono.fill(canvas)
    } else {
        // No one-colour layer: draw the icon as it is, then keep only what differs from its
        // background colour (taken from near the top).
        val picture = createBitmap(sizePx, sizePx)
        val pc = Canvas(picture)
        if (adaptive != null) {
            adaptive.background?.fill(pc)
            adaptive.foreground?.fill(pc)
        } else {
            icon.setBounds(0, 0, sizePx, sizePx)
            icon.draw(pc)
        }
        val pixels = IntArray(sizePx * sizePx)
        picture.getPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        val backdrop = luminance(pixels[(sizePx / 8) * sizePx + sizePx / 2])
        for (i in pixels.indices) {
            val p = pixels[i]
            val alpha = (p ushr 24) / 255f
            var stand = (kotlin.math.abs(luminance(p) - backdrop) * 1.6f).coerceIn(0f, 1f) * alpha
            // Faint shading and shadows around the picture aren't part of the symbol.
            if (stand < 0.35f) stand = 0f
            pixels[i] = ((stand * 255).toInt() shl 24) or 0xFFFFFF
        }
        picture.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        // Its picture fills the whole icon, while themed symbols keep to the middle; shrink it to match.
        val inset = sizePx * (1 - FALLBACK_SCALE) / 2
        canvas.drawBitmap(
            picture, null,
            android.graphics.RectF(inset, inset, sizePx - inset, sizePx - inset),
            android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG),
        )
        picture.recycle()
    }
    return DockSymbol(
        out.asImageBitmap(),
        outlineOf(out, outlinePx).asImageBitmap(),
        outlineOf(out, edgePx).asImageBitmap(),
    )
}

/** Just the edge of [shape], [width] pixels thick: the shape less a copy shrunk by [width]. */
internal fun outlineOf(shape: Bitmap, width: Int): Bitmap {
    val w = shape.width
    val h = shape.height
    val pixels = IntArray(w * h)
    shape.getPixels(pixels, 0, w, 0, 0, w, h)
    val alpha = IntArray(w * h) { pixels[it] ushr 24 }
    // Shrink: each pixel takes the faintest alpha within [width], across then down.
    val across = IntArray(w * h)
    for (y in 0 until h) for (x in 0 until w) {
        var m = 255
        for (d in -width..width) {
            val xx = x + d
            m = minOf(m, if (xx in 0 until w) alpha[y * w + xx] else 0)
        }
        across[y * w + x] = m
    }
    val out = IntArray(w * h)
    for (y in 0 until h) for (x in 0 until w) {
        var m = 255
        for (d in -width..width) {
            val yy = y + d
            m = minOf(m, if (yy in 0 until h) across[yy * w + x] else 0)
        }
        val edge = minOf(alpha[y * w + x], 255 - m)
        out[y * w + x] = (edge shl 24) or 0xFFFFFF
    }
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
}

private fun luminance(argb: Int): Float {
    val r = (argb shr 16 and 0xFF) / 255f
    val g = (argb shr 8 and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    return 0.2126f * r + 0.7152f * g + 0.0722f * b
}
