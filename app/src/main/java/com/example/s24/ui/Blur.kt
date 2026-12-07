package com.example.s24.ui

/**
 * Blurs opaque ARGB [pixels] (row by row, [width] x [height]) by averaging each one with its
 * neighbours up to [radius] away. A few passes of this looks like a smooth Gaussian blur.
 */
fun boxBlur(pixels: IntArray, width: Int, height: Int, radius: Int, passes: Int = 3): IntArray {
    var from = pixels.copyOf()
    var to = IntArray(pixels.size)
    repeat(passes) {
        // Across the rows, then down the columns.
        blurLines(from, to, lines = height, length = width, lineStep = width, step = 1, radius)
        blurLines(to, from, lines = width, length = height, lineStep = 1, step = width, radius)
    }
    return from
}

private fun blurLines(
    src: IntArray, dst: IntArray,
    lines: Int, length: Int, lineStep: Int, step: Int, radius: Int,
) {
    val count = radius * 2 + 1
    for (line in 0 until lines) {
        val start = line * lineStep
        // Pixels past either end repeat the edge pixel.
        fun at(i: Int) = src[start + i.coerceIn(0, length - 1) * step]
        var r = 0
        var g = 0
        var b = 0
        for (i in -radius..radius) {
            val p = at(i)
            r += p shr 16 and 0xFF
            g += p shr 8 and 0xFF
            b += p and 0xFF
        }
        for (i in 0 until length) {
            dst[start + i * step] = (0xFF shl 24) or (r / count shl 16) or (g / count shl 8) or (b / count)
            val add = at(i + radius + 1)
            val drop = at(i - radius)
            r += (add shr 16 and 0xFF) - (drop shr 16 and 0xFF)
            g += (add shr 8 and 0xFF) - (drop shr 8 and 0xFF)
            b += (add and 0xFF) - (drop and 0xFF)
        }
    }
}
