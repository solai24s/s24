package com.example.s24.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.s24.nav.NavStep
import com.example.s24.nav.turnFrom

/** Green glass, after the Google Maps turn banner. */
val NavGreen = Color(0xFF0F8A4B).copy(alpha = 0.55f)

/** The same liquid glass shading as the speed number. */
private val GlassBrush = Brush.verticalGradient(
    0f to Color.White.copy(alpha = 0.97f),
    0.58f to Color.White.copy(alpha = 0.72f),
    1f to Color.White.copy(alpha = 0.90f),
)

/** The next turn: how far and where on the left, Maps' arrow on the right. */
@Composable
fun NavContent(step: NavStep?, hasAccess: Boolean) {
    if (step == null) {
        Column(
            Modifier.fillMaxSize().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Note(if (hasAccess) "No navigation" else "Tap to allow\nnotification access", 15)
            if (hasAccess) {
                Spacer(Modifier.height(4.dp))
                Note("Start a route in Google Maps", 11, faint = true)
            }
        }
        return
    }
    Row(
        Modifier.fillMaxSize().padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            step.text.distance?.let {
                GlassText("In", 16.sp)
                GlassDistance(it)
            }
            GlassText(step.text.instruction, 16.sp, maxLines = 3)
        }
        // Maps' own picture knows the real turn; our arrows stand in when it can't be read.
        val arrow = step.arrow
        val turn = if (arrow == null) turnFrom(step.text.instruction) else null
        if (arrow != null) {
            Spacer(Modifier.width(6.dp))
            TurnArrow(arrow, Modifier.size(64.dp))
        } else if (turn != null) {
            Spacer(Modifier.width(6.dp))
            TurnSymbol(turn, Modifier.size(64.dp).glassShaded())
        }
    }
}

/** The distance in the same glass digits as the speed. */
@Composable
private fun GlassDistance(distance: String) {
    val glass = remember { GlassNumber() }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(30.dp)
            .semantics { contentDescription = distance }
    ) {
        glass.run { draw(distance, digitHeight = 24.dp.toPx(), maxWidth = size.width, fromLeft = true) }
    }
}

@Composable
private fun Note(text: String, size: Int, faint: Boolean = false) {
    GlassText(
        text, size.sp,
        align = TextAlign.Center, maxLines = 2, strength = if (faint) 0.65f else 1f,
    )
}

/** Maps' arrow is a flat shape on a clear background, so it can be filled with the glass shading. */
@Composable
private fun TurnArrow(arrow: Bitmap, modifier: Modifier) {
    val image = remember(arrow) { arrow.asImageBitmap() }
    // A picture with a solid background would turn into a white square; leave that one as it is.
    val isShape = remember(arrow) { arrow.hasAlpha() && android.graphics.Color.alpha(arrow.getPixel(0, 0)) == 0 }
    Image(
        image,
        contentDescription = "Next turn",
        modifier = if (isShape) modifier.glassShaded() else modifier,
    )
}

/** Fills whatever is drawn with the liquid glass shading. */
internal fun Modifier.glassShaded() = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        if (Look.glass) drawRect(GlassBrush, blendMode = BlendMode.SrcIn)
        else drawRect(FlatInk, blendMode = BlendMode.SrcIn)
    }
