package com.example.s24.ui

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import android.graphics.Path as OutlinePath

private val EdgeWidth = 1.4.dp
private val ShadowDrop = 1.dp
private val ShadowBlur = 4.dp

private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x3D000000 }

/**
 * Fills [outline] (in pixels) as a piece of liquid glass, like the speed digits: a soft shadow
 * outside it, a body bright at the top, clearer in the middle and lit again at the bottom, and a
 * bevelled edge catching the light top-left and bottom-right. [solidity] makes the middle less
 * see-through (0 to 1).
 */
internal fun DrawScope.glassShape(
    outline: OutlinePath,
    body: Color = Color.White,
    edge: Color = body,
    solidity: Float = 0f,
) {
    val bounds = RectF().also { outline.computeBounds(it, true) }
    if (bounds.isEmpty) return
    val shape = outline.asComposePath()
    if (!Look.glass) {
        drawPath(shape, if (body == Color.White) FlatInk else body)
        return
    }

    // Soft shadow, only outside the shape so it doesn't muddy the see-through fill.
    shadowPaint.maskFilter = BlurMaskFilter(ShadowBlur.toPx(), BlurMaskFilter.Blur.NORMAL)
    clipPath(shape, ClipOp.Difference) {
        drawIntoCanvas {
            it.nativeCanvas.save()
            it.nativeCanvas.translate(0f, ShadowDrop.toPx())
            it.nativeCanvas.drawPath(outline, shadowPaint)
            it.nativeCanvas.restore()
        }
    }
    drawPath(
        shape,
        Brush.verticalGradient(
            0f to body.copy(alpha = 0.96f),
            0.58f to body.copy(alpha = 0.66f + 0.24f * solidity),
            1f to body.copy(alpha = 0.86f),
            startY = bounds.top, endY = bounds.bottom,
        ),
    )
    // Clipped to the shape, so only the inner half of the stroke shows, like a bevel.
    clipPath(shape) {
        drawPath(
            shape,
            Brush.linearGradient(
                0f to edge,
                0.5f to edge.copy(alpha = 0.2f),
                1f to edge,
                start = Offset(bounds.left, bounds.top),
                end = Offset(bounds.right, bounds.bottom),
            ),
            style = Stroke(EdgeWidth.toPx() * 2),
        )
    }
}

/** The solid outline of lines drawn [width] pixels thick with round ends, plus any filled [solids]. */
internal fun strokeOutline(lines: OutlinePath, width: Float, solids: OutlinePath? = null): OutlinePath {
    val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val out = OutlinePath()
    pen.getFillPath(lines, out)
    if (solids != null) out.op(solids, OutlinePath.Op.UNION)
    // One clean outline, so overlaps don't show as stray lines.
    return OutlinePath().apply { op(out, OutlinePath(), OutlinePath.Op.UNION) }
}

private fun white(alpha: Float) = Color.White.copy(alpha = alpha)

private val discShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x59000000 }

/**
 * A round piece of coloured liquid glass, built in layers like the cards: a soft shadow under it,
 * a [tint] body that deepens towards the edge, light gathering at the bottom, a sheen across the
 * top-left, a glow just inside the rim and a lit rim.
 */
internal fun DrawScope.glassDisc(tint: Color, center: Offset, radius: Float) {
    if (!Look.glass) {
        drawCircle(tint.copy(alpha = 0.9f), radius, center)
        return
    }
    discShadow.maskFilter = BlurMaskFilter(radius * 0.18f, BlurMaskFilter.Blur.NORMAL)
    drawIntoCanvas { it.nativeCanvas.drawCircle(center.x, center.y + radius * 0.06f, radius, discShadow) }

    // Body: clearer near the middle, deeper colour at the edge, as thick glass looks.
    drawCircle(
        Brush.radialGradient(
            0f to tint.copy(alpha = 0.62f),
            0.7f to tint.copy(alpha = 0.78f),
            1f to tint.copy(alpha = 0.92f),
            center = center + Offset(0f, -radius * 0.2f),
            radius = radius * 1.15f,
        ),
        radius, center,
    )
    // Light bouncing up through the glass gathers at the bottom; a little brightness at the top.
    drawCircle(
        Brush.verticalGradient(
            0f to white(0.20f),
            0.4f to Color.Transparent,
            0.78f to Color.Transparent,
            1f to white(0.26f),
            startY = center.y - radius, endY = center.y + radius,
        ),
        radius, center,
    )
    // Sheen: a soft oval of light across the top-left.
    clipPath(androidx.compose.ui.graphics.Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(center, radius))
    }) {
        val sheenCenter = center + Offset(-radius * 0.32f, -radius * 0.52f)
        drawOval(
            Brush.radialGradient(
                listOf(white(0.42f), white(0.10f), Color.Transparent),
                center = sheenCenter, radius = radius * 0.7f,
            ),
            topLeft = sheenCenter - Offset(radius * 0.8f, radius * 0.45f),
            size = androidx.compose.ui.geometry.Size(radius * 1.6f, radius * 0.9f),
        )
    }
    // Light catches the top-left and bottom-right of the rim, like the cards.
    val rim = Brush.linearGradient(
        0f to white(0.80f),
        0.35f to white(0.14f),
        0.65f to white(0.08f),
        1f to white(0.55f),
        start = center - Offset(radius, radius),
        end = center + Offset(radius, radius),
    )
    for (width in listOf(0.24f, 0.15f, 0.07f)) {
        val w = radius * width
        drawCircle(rim, radius - w / 2, center, alpha = 0.10f, style = Stroke(w))
    }
    val rimWidth = 1.2.dp.toPx()
    drawCircle(rim, radius - rimWidth / 2, center, style = Stroke(rimWidth))
}
