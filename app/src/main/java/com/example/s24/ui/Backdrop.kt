package com.example.s24.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** How much black goes over the wallpaper: behind everything, and inside the glass. */
private const val SCREEN_DARKEN = 0.75f
private const val GLASS_DARKEN = 0.55f

/** The picture reaches this far past the screen, so the burn-in shift never shows an edge. */
private val Overscan = 8.dp

private class Pictures(val sharp: ImageBitmap, val frosted: ImageBitmap)

/** What a card needs to show the blurred piece of the background that lies behind it. */
class Backdrop internal constructor(
    private val frosted: ImageBitmap,
    private val area: IntSize,
    private val overscan: Int,
    private val origin: () -> Offset,
) {
    /** Draws the frosted picture so it lines up with the screen, for a card at [cardPosition]. */
    fun DrawScope.drawFrosted(cardPosition: Offset) {
        val inArea = cardPosition - origin()
        drawImage(
            frosted,
            dstOffset = IntOffset(-overscan - inArea.x.roundToInt(), -overscan - inArea.y.roundToInt()),
            dstSize = IntSize(area.width + 2 * overscan, area.height + 2 * overscan),
        )
    }
}

val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * The screen background: the darkened [wallpaper], or a blue glow behind the top-left card when
 * there is no wallpaper to use. Cards inside can show a blurred copy of it, like frosted glass.
 */
@Composable
fun BackdropBox(wallpaper: Bitmap?, content: @Composable BoxScope.() -> Unit) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val overscan = with(LocalDensity.current) { Overscan.roundToPx() }
    val glass = Look.glass
    val pictures by produceState<Pictures?>(null, wallpaper, size, glass) {
        // The plain look shows no wallpaper, so there's nothing to blur; free the pictures.
        if (!glass) {
            value = null
            return@produceState
        }
        if (size == IntSize.Zero) return@produceState
        value = withContext(Dispatchers.Default) {
            makePictures(wallpaper, size.width + 2 * overscan, size.height + 2 * overscan)
        }
    }
    val backdrop = remember(pictures, size) {
        pictures?.let { Backdrop(it.frosted, size, overscan) { origin } }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .onGloballyPositioned { origin = it.positionInRoot() }
            .drawBehind {
                // The plain look keeps the screen black, which costs an OLED nothing.
                if (Look.glass) pictures?.let {
                    drawImage(
                        it.sharp,
                        dstOffset = IntOffset(-overscan, -overscan),
                        dstSize = IntSize(size.width + 2 * overscan, size.height + 2 * overscan),
                    )
                }
            }
    ) {
        CompositionLocalProvider(LocalBackdrop provides backdrop) { content() }
    }
}

private fun makePictures(wallpaper: Bitmap?, width: Int, height: Int): Pictures {
    val base = createBitmap(width, height)
    val canvas = Canvas(base)
    canvas.drawColor(android.graphics.Color.BLACK)
    if (wallpaper != null) {
        // Fill the area, cropping whatever doesn't fit.
        val scale = maxOf(width.toFloat() / wallpaper.width, height.toFloat() / wallpaper.height)
        val cropW = (width / scale).roundToInt()
        val cropH = (height / scale).roundToInt()
        val left = (wallpaper.width - cropW) / 2
        val top = (wallpaper.height - cropH) / 2
        canvas.drawBitmap(
            wallpaper,
            Rect(left, top, left + cropW, top + cropH),
            Rect(0, 0, width, height),
            Paint(Paint.FILTER_BITMAP_FLAG),
        )
    } else {
        canvas.glow(width * 0.10f, height * 0.10f, width * 0.45f, 0xFF2F6BD8.toInt())
        canvas.glow(width * 0.44f, height * 0.24f, width * 0.36f, 0xFF4FB3F0.toInt())
    }

    // Blur a small copy: much faster, and scaling it back up smooths it further.
    val small = base.scale(width / 8, height / 8)
    val pixels = IntArray(small.width * small.height)
    small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
    val frosted = createBitmap(small.width, small.height)
    frosted.setPixels(boxBlur(pixels, small.width, small.height, radius = 4), 0, small.width, 0, 0, small.width, small.height)

    // The glow is already dim enough; only a real wallpaper needs darkening.
    if (wallpaper != null) {
        canvas.darken(SCREEN_DARKEN)
        Canvas(frosted).darken(GLASS_DARKEN)
    }
    return Pictures(base.asImageBitmap(), frosted.asImageBitmap())
}

private fun Canvas.darken(amount: Float) =
    drawColor(android.graphics.Color.argb((amount * 255).roundToInt(), 0, 0, 0))

/** A soft round patch of [color] that fades to nothing. */
private fun Canvas.glow(x: Float, y: Float, radius: Float, color: Int) {
    val paint = Paint().apply {
        shader = RadialGradient(x, y, radius, color, color and 0x00FFFFFF, Shader.TileMode.CLAMP)
    }
    drawCircle(x, y, radius, paint)
}
