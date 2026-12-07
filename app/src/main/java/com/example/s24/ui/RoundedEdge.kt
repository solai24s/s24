package com.example.s24.ui

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Distance from the centre of a rounded rectangle to its outline, going in the direction of the
 * unit vector ([dx], [dy]). The rectangle is 2·[halfW] by 2·[halfH] with corner [radius].
 */
fun distanceToRoundedEdge(dx: Float, dy: Float, halfW: Float, halfH: Float, radius: Float): Float {
    // By symmetry only one quadrant matters.
    val x = abs(dx)
    val y = abs(dy)
    val flat = minOf(
        if (x != 0f) halfW / x else Float.MAX_VALUE,
        if (y != 0f) halfH / y else Float.MAX_VALUE,
    )
    // Centre of the corner's circle.
    val cx = halfW - radius
    val cy = halfH - radius
    if (flat * x <= cx || flat * y <= cy) return flat
    // In a corner: where the ray leaves that circle.
    val along = x * cx + y * cy
    return along + sqrt(along * along - (cx * cx + cy * cy - radius * radius))
}
