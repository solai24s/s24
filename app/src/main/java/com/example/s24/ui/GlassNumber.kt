package com.example.s24.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import android.graphics.Path as OutlinePath

/** Height of the digits, as a share of the card's shorter side. */
private const val DIGIT_HEIGHT = 0.28f

/** How much of the font size a digit fills from the baseline up, in Roboto. */
private const val DIGIT_PER_EM = 0.71f

/** Widest the number may be, as a share of the card, so it stays clear of the ticks. */
private const val MAX_NUMBER_WIDTH = 0.58f

private const val WEIGHT = 500
private val OverspeedRed = Color(0xFFFF2A1F)

/**
 * A number as digits of liquid glass. The digit outlines are drawn as shapes, because Roboto's
 * digits are built from overlapping pieces that would show as stray lines if stroked as text.
 */
class GlassNumber {
    private val font = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, WEIGHT, false)
        // Every digit the same width, so the number doesn't jiggle as it changes.
        fontFeatureSettings = "tnum"
    }

    /**
     * How wide [text] is drawn with digits [digitHeight] pixels tall, before any shrinking.
     * [spacing] is extra room between characters in ems (negative is tighter); [stretch] widens
     * each character without making it taller.
     */
    fun width(text: String, digitHeight: Float, spacing: Float = 0f, stretch: Float = 1f): Float {
        setSize(digitHeight, spacing, stretch)
        return font.measureText(text)
    }

    private fun setSize(digitHeight: Float, spacing: Float, stretch: Float) {
        font.textSize = digitHeight / DIGIT_PER_EM
        font.letterSpacing = spacing
        font.textScaleX = stretch
    }

    /**
     * Draws [text] centred on the height of its digits, and centred across unless [fromLeft].
     * Shrinks only if it would be too wide.
     * [redness] tints the glass from white (0) to red (1). [digitHeight] and [maxWidth] are in
     * pixels; the defaults suit a square card.
     */
    fun DrawScope.draw(
        text: String,
        redness: Float = 0f,
        digitHeight: Float = size.minDimension * DIGIT_HEIGHT,
        maxWidth: Float = size.width * MAX_NUMBER_WIDTH,
        fromLeft: Boolean = false,
        spacing: Float = 0f,
        stretch: Float = 1f,
    ) {
        val body = lerp(Color.White, OverspeedRed, redness)
        // The edge stays a little lighter, so it still looks like glass when red.
        val edge = lerp(Color.White, OverspeedRed, redness * 0.6f)
        setSize(digitHeight, spacing, stretch)
        val wanted = font.measureText(text)
        if (wanted > maxWidth) font.textSize *= maxWidth / wanted

        val height = font.textSize * DIGIT_PER_EM
        val width = font.measureText(text)
        val left = if (fromLeft) 0f else center.x - width / 2f
        val bottom = center.y + height / 2f

        val pieces = OutlinePath()
        font.getTextPath(text, 0, text.length, left, bottom, pieces)
        // Merge the overlapping pieces into one clean outline.
        val outline = OutlinePath().apply { op(pieces, OutlinePath(), OutlinePath.Op.UNION) }
        glassShape(outline, body, edge, solidity = redness)
    }
}
