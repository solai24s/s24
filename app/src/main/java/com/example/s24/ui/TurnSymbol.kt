package com.example.s24.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.s24.nav.Turn
import java.util.Locale
import kotlin.math.sqrt

// Arrows are drawn in a 1 x 1 box.
private const val SHAFT = 0.13f
private const val HEAD_LENGTH = 0.28f
private const val HEAD_HALF_WIDTH = 0.21f
private val Faint = Color.White.copy(alpha = 0.35f)

/** Countries that ride on the left, where U-turns, exits and roundabouts are mirrored. */
private val LeftHandTraffic = setOf(
    "IN", "GB", "IE", "AU", "NZ", "JP", "ZA", "SG", "MY", "TH", "ID", "LK", "BD", "PK", "NP", "HK", "KE",
)

/** Our own arrow for [turn]. Draw it through the same glass shading as Maps' arrows. */
@Composable
fun TurnSymbol(turn: Turn, modifier: Modifier = Modifier) {
    val leftHand = remember { Locale.getDefault().country in LeftHandTraffic }
    // Each shape is drawn once and flipped for the other side.
    val mirrored = when (turn) {
        Turn.Right, Turn.SlightRight, Turn.SharpRight, Turn.ExitRight -> true
        Turn.Exit -> !leftHand
        // Drawn turning back to the left, as when riding on the right.
        Turn.UTurn, Turn.Roundabout -> leftHand
        else -> false
    }
    Canvas(modifier.semantics { contentDescription = turn.name }) {
        scale(size.minDimension, size.minDimension, pivot = Offset.Zero) {
            scale(if (mirrored) -1f else 1f, 1f, pivot = Offset(0.5f, 0.5f)) { draw(turn) }
        }
    }
}

private fun DrawScope.draw(turn: Turn) {
    when (turn) {
        Turn.Straight -> arrow(Offset(0.5f, 0.04f), Offset(0f, -1f)) {
            moveTo(0.5f, 0.94f); lineTo(0.5f, 0.28f)
        }
        Turn.Left, Turn.Right -> arrow(Offset(0.08f, 0.32f), Offset(-1f, 0f)) {
            moveTo(0.72f, 0.94f); lineTo(0.72f, 0.48f)
            quadraticTo(0.72f, 0.32f, 0.56f, 0.32f); lineTo(0.32f, 0.32f)
        }
        Turn.SlightLeft, Turn.SlightRight -> arrow(Offset(0.18f, 0.1f), Offset(-1f, -1f)) {
            moveTo(0.66f, 0.94f); lineTo(0.66f, 0.58f); lineTo(0.36f, 0.28f)
        }
        Turn.SharpLeft, Turn.SharpRight -> arrow(Offset(0.14f, 0.76f), Offset(-1f, 1f)) {
            moveTo(0.7f, 0.94f); lineTo(0.7f, 0.2f); lineTo(0.32f, 0.58f)
        }
        Turn.UTurn -> arrow(Offset(0.3f, 0.9f), Offset(0f, 1f)) {
            moveTo(0.74f, 0.94f); lineTo(0.74f, 0.34f)
            arcTo(Rect(0.3f, 0.12f, 0.74f, 0.56f), 0f, -180f, false)
            lineTo(0.3f, 0.66f)
        }
        Turn.Exit, Turn.ExitLeft, Turn.ExitRight -> {
            // The road carrying on, faintly, with the way off it.
            drawLine(Faint, Offset(0.68f, 0.68f), Offset(0.68f, 0.06f), SHAFT, StrokeCap.Butt)
            arrow(Offset(0.18f, 0.12f), Offset(-1f, -1f)) {
                moveTo(0.68f, 0.94f); lineTo(0.68f, 0.66f); lineTo(0.36f, 0.32f)
            }
        }
        Turn.Roundabout -> {
            drawCircle(Faint, 0.2f, Offset(0.5f, 0.52f), style = Stroke(SHAFT))
            arrow(Offset(0.5f, 0.02f), Offset(0f, -1f)) {
                moveTo(0.5f, 0.96f); lineTo(0.5f, 0.72f)
                arcTo(Rect(0.3f, 0.32f, 0.7f, 0.72f), 90f, 180f, false)
                lineTo(0.5f, 0.26f)
            }
        }
    }
}

/** A shaft along [shaft] and a solid head with its point at [tip], facing [direction]. */
private fun DrawScope.arrow(tip: Offset, direction: Offset, shaft: Path.() -> Unit) {
    drawPath(Path().apply(shaft), Color.White, style = Stroke(SHAFT, join = StrokeJoin.Round))
    val unit = direction / sqrt(direction.x * direction.x + direction.y * direction.y)
    val base = tip - unit * HEAD_LENGTH
    val side = Offset(-unit.y, unit.x) * HEAD_HALF_WIDTH
    val head = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(base.x + side.x, base.y + side.y)
        lineTo(base.x - side.x, base.y - side.y)
        close()
    }
    drawPath(head, Color.White)
}
