package com.example.s24.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.random.Random

val CardRadius = 40.dp
private val CardShape = RoundedCornerShape(CardRadius)

/**
 * Space at each side of a card: so 3dp to the side of the screen, and 6dp between two cards.
 * Must exceed the sideways burn-in shift.
 */
val SideGutter = 3.dp

/** From each edge of the screen to the nearest card, the dock included. */
val BezelGap = 6.dp

/** Sets the height of the top row's cards. */
val CardGap = 12.dp

/** Width of the bright line around the glass. */
private val RimWidth = 1.2.dp

/** Widths of the faint layers that build a soft glow inside the rim, so the glass has depth. */
private val GlowWidths = listOf(14.dp, 9.dp, 5.dp)

private fun white(alpha: Float) = Color.White.copy(alpha = alpha)

/** Darkens every card's glass a little. */
private val Smoke = Color.Black.copy(alpha = 0.16f)

/** Fine random speckle that gives the glass its frosted surface. */
private val Frost by lazy {
    val side = 128
    val random = Random(24)
    val pixels = IntArray(side * side) { android.graphics.Color.argb(random.nextInt(14), 255, 255, 255) }
    val bitmap = Bitmap.createBitmap(pixels, side, side, Bitmap.Config.ARGB_8888).asImageBitmap()
    ShaderBrush(ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated))
}

/**
 * The frosted glass card every dashboard item sits in: the blurred piece of [LocalBackdrop]
 * behind it, then a faint fill, a sheen, frost and a lit rim. The glass is kept faint because
 * it never changes, which matters on an OLED.
 */
@Composable
fun DashCard(
    modifier: Modifier = Modifier,
    tint: Color = Color.Transparent,
    picture: ImageBitmap? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val backdrop = LocalBackdrop.current
    var position by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier
            .onGloballyPositioned { position = it.positionInRoot() }
            .clip(CardShape)
            .drawWithCache {
                val corner = Offset(size.width, size.height)
                val fill = Brush.linearGradient(
                    listOf(white(0.08f), white(0.03f), white(0.06f)),
                    start = Offset.Zero, end = corner,
                )
                val sheen = Brush.radialGradient(
                    listOf(white(0.06f), Color.Transparent),
                    center = Offset(size.width * 0.15f, 0f),
                    radius = size.width * 0.9f,
                )
                // Light catches the top-left and bottom-right; the other two corners stay faint.
                val rim = Brush.linearGradient(
                    0f to white(0.55f),
                    0.32f to white(0.10f),
                    0.68f to white(0.08f),
                    1f to white(0.38f),
                    start = Offset.Zero, end = corner,
                )
                val radius = CardRadius.toPx()
                val rimWidth = RimWidth.toPx()
                val flatEdge = 1.dp.toPx()
                onDrawBehind {
                    if (!Look.glass) {
                        // Plain look: a dark tinted pane on black, a hint of the card's colour, a faint edge.
                        drawRect(white(0.07f))
                        drawRect(tint.copy(alpha = tint.alpha * 0.5f))
                        drawRoundRect(
                            white(0.10f),
                            topLeft = Offset(flatEdge / 2, flatEdge / 2),
                            size = Size(size.width - flatEdge, size.height - flatEdge),
                            cornerRadius = CornerRadius(radius - flatEdge / 2),
                            style = Stroke(flatEdge),
                        )
                        return@onDrawBehind
                    }
                    // The blurred background first, then the glass on top of it.
                    backdrop?.run { drawFrosted(position) }
                    // A card's own picture, stretched to fill it, slightly washed down.
                    picture?.let {
                        drawImage(it, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
                        drawRect(Color.Black.copy(alpha = 0.30f))
                    }
                    // A smoky tint, so the glass reads as dark rather than milky.
                    drawRect(Smoke)
                    // Colours the glass, for cards that want it.
                    drawRect(tint)
                    drawRect(fill)
                    drawRect(sheen)
                    drawRect(Frost)
                    // Half of each glow stroke falls outside the card and is clipped away.
                    GlowWidths.forEach { width ->
                        drawRoundRect(
                            rim, cornerRadius = CornerRadius(radius),
                            alpha = 0.09f, style = Stroke(width.toPx()),
                        )
                    }
                    drawRoundRect(
                        rim,
                        topLeft = Offset(rimWidth / 2, rimWidth / 2),
                        size = Size(size.width - rimWidth, size.height - rimWidth),
                        cornerRadius = CornerRadius(radius - rimWidth / 2),
                        style = Stroke(rimWidth),
                    )
                }
            },
    ) {
        // Only the contents drift against burn-in; the card stays put (see BurnInShift).
        val shift = LocalBurnInShift.current
        Box(Modifier.fillMaxSize().offset(shift), content = content)
    }
}
