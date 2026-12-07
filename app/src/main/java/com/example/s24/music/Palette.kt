package com.example.s24.music

/**
 * The main colours of a picture, most important first. Pixels are grouped into rough shades;
 * common and vivid shades rank highest, and each colour picked must look different from the last.
 */
fun dominantColors(pixels: IntArray, count: Int = 3): IntArray {
    class Shade(var n: Int = 0, var r: Int = 0, var g: Int = 0, var b: Int = 0)

    val shades = HashMap<Int, Shade>()
    for (p in pixels) {
        val r = p shr 16 and 0xFF
        val g = p shr 8 and 0xFF
        val b = p and 0xFF
        shades.getOrPut((r shr 5 shl 6) or (g shr 5 shl 3) or (b shr 5)) { Shade() }.apply {
            n++
            this.r += r
            this.g += g
            this.b += b
        }
    }

    val ranked = shades.values
        .map { intArrayOf(it.r / it.n, it.g / it.n, it.b / it.n) to it.n }
        .sortedByDescending { (c, n) ->
            val max = maxOf(c[0], c[1], c[2])
            val vividness = if (max == 0) 0f else (max - minOf(c[0], c[1], c[2])) / 255f
            n * (0.15f + vividness)
        }
        .map { it.first }

    val picked = mutableListOf<IntArray>()
    for (c in ranked) {
        if (picked.none { kotlin.math.abs(it[0] - c[0]) + kotlin.math.abs(it[1] - c[1]) + kotlin.math.abs(it[2] - c[2]) < 90 }) {
            picked += c
        }
        if (picked.size == count) break
    }
    return IntArray(picked.size) { i ->
        val c = picked[i]
        (0xFF shl 24) or (c[0] shl 16) or (c[1] shl 8) or c[2]
    }
}

/** Dims a colour that is too bright for white text to sit on. */
fun dimForText(color: Int, brightest: Int = 170): Int {
    val r = color shr 16 and 0xFF
    val g = color shr 8 and 0xFF
    val b = color and 0xFF
    val max = maxOf(r, g, b)
    if (max <= brightest) return color
    return (0xFF shl 24) or (r * brightest / max shl 16) or (g * brightest / max shl 8) or (b * brightest / max)
}
