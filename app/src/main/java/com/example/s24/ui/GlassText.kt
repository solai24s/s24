package com.example.s24.ui

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/**
 * Text with the liquid glass shading of the speed number: bright at the top of each line, clearer
 * through the middle, light gathering at the bottom, over a soft shadow. It's ordinary text
 * underneath, so any language and emoji still work.
 */
@Composable
fun GlassText(
    text: String,
    size: TextUnit,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = 1,
    strength: Float = 1f,
    weight: FontWeight = FontWeight.Medium,
    scrolling: Boolean = false,
) {
    val linePx = with(LocalDensity.current) { (size * LINE).toPx() }
    val style = TextStyle(
        fontSize = size,
        lineHeight = size * LINE,
        fontWeight = weight,
        textAlign = align,
        fontFeatureSettings = "tnum",
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
    // The same gradient again on every line.
    val glass = Brush.verticalGradient(
        0f to Color.White,
        0.55f to Color.White.copy(alpha = 0.95f),
        0.72f to Color.White.copy(alpha = 0.72f),
        1f to Color.White,
        startY = 0f, endY = linePx, tileMode = TileMode.Repeated,
    )
    // A line that doesn't fit waits a moment, then slides along to show the rest, and repeats.
    val slide = if (!scrolling) Modifier else Modifier.basicMarquee(
        iterations = Int.MAX_VALUE,
        initialDelayMillis = 2_000,
        repeatDelayMillis = 2_000,
        velocity = 35.dp,
    )
    Box(modifier.alpha(strength).then(slide)) {
        if (!Look.glass) {
            Text(text, style = style.copy(color = FlatInk), maxLines = maxLines, overflow = TextOverflow.Ellipsis)
            return@Box
        }
        Text(
            text,
            style = style.copy(
                color = Color.Black.copy(alpha = 0.10f),
                shadow = Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 1f), blurRadius = 10f),
            ),
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            // The shadow copy must not be read out twice.
            modifier = Modifier.clearAndSetSemantics {},
        )
        Text(text, style = style.copy(brush = glass), maxLines = maxLines, overflow = TextOverflow.Ellipsis)
    }
}

private const val LINE = 1.28f
