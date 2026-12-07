package com.example.s24.ui

import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import android.graphics.Path as OutlinePath

/** The phone's own lock-screen clock font (OnePlus); plain sans-serif on other phones. */
private val LockFont: Typeface =
    Typeface.create(Typeface.create("osans-solid-digits", Typeface.NORMAL), 600, false)

/** How tall the digits are, as a share of the font size. */
private const val DIGIT_PER_EM = 0.71f

/** Neighbouring digits overlap a touch, as on the lock screen, and show through each other. */
private const val SPACING_EM = -0.04f

/**
 * Numbers in the style of the OnePlus lock-screen clock: heavy solid digits of pale, slightly
 * see-through glass tinted with the wallpaper's colour, lit softly from inside, each digit its
 * own piece so where two overlap they look more solid. Characters the font lacks (°, C) come
 * from the phone's usual font, in the same glass.
 */
class LockDigits {
    private val font = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = LockFont
        letterSpacing = SPACING_EM
        fontFeatureSettings = "tnum"
    }

    /**
     * Draws [text] with its digits [digitHeight] pixels tall, starting at the left (or centred),
     * shrinking only if it would be wider than [maxWidth]. [tint] is the wallpaper's colour.
     */
    fun DrawScope.draw(text: String, tint: Color, digitHeight: Float, maxWidth: Float, fromLeft: Boolean = true) {
        font.textSize = digitHeight / DIGIT_PER_EM
        val wanted = font.measureText(text)
        if (wanted > maxWidth) font.textSize *= maxWidth / wanted
        val height = font.textSize * DIGIT_PER_EM
        val width = font.measureText(text)
        val left = if (fromLeft) 0f else center.x - width / 2f
        val baseline = center.y + height / 2f

        // A pale version of the wallpaper colour, as the lock screen uses.
        val pale = lerp(tint, Color.White, 0.72f)
        val deep = lerp(tint, Color.White, 0.35f)
        var i = 0
        while (i < text.length) {
            val next = text.offsetByCodePoints(i, 1)
            val x = left + font.measureText(text, 0, i)
            val glyph = OutlinePath()
            font.getTextPath(text, i, next, x, baseline, glyph)
            if (!glyph.isEmpty) piece(glyph, pale, deep)
            i = next
        }
    }

    /** One digit: a see-through body, a lit top-left inner edge, and a deeper bottom-right one. */
    private fun DrawScope.piece(outline: OutlinePath, pale: Color, deep: Color) {
        val bounds = RectF().also { outline.computeBounds(it, true) }
        val shape = outline.asComposePath()
        if (!Look.glass) {
            drawPath(shape, pale)
            return
        }
        // A very faint shadow, only outside the digit.
        clipPath(shape, ClipOp.Difference) {
            translate(top = 1.dp.toPx()) { drawPath(shape, Color.Black.copy(alpha = 0.10f)) }
        }
        drawPath(
            shape,
            Brush.verticalGradient(
                0f to pale.copy(alpha = 0.92f),
                0.6f to pale.copy(alpha = 0.78f),
                1f to pale.copy(alpha = 0.86f),
                startY = bounds.top, endY = bounds.bottom,
            ),
        )
        // Light inside the edge: bright top-left, the deeper tint bottom-right, like a thick
        // piece of coloured glass.
        clipPath(shape) {
            drawPath(
                shape,
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.75f),
                    0.45f to Color.White.copy(alpha = 0f),
                    0.6f to deep.copy(alpha = 0f),
                    1f to deep.copy(alpha = 0.55f),
                    start = Offset(bounds.left, bounds.top),
                    end = Offset(bounds.right, bounds.bottom),
                ),
                style = Stroke(bounds.width().coerceAtMost(bounds.height()) * 0.12f),
            )
        }
    }
}

