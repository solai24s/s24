package com.example.s24.speed

import kotlin.math.roundToInt

/** End of the gauge. */
const val MAX_KMH = 100f

/** The ticks start turning red above this speed. */
const val WARN_FROM_KMH = 75f

/** Staying above this for [OVERSPEED_AFTER_MS] starts turning the number red. */
const val OVERSPEED_KMH = 65
const val OVERSPEED_AFTER_MS = 20_000L

/** Judged on the rounded speed, so it agrees with the number on screen. */
fun isOverspeed(kmh: Float?): Boolean = kmh != null && kmh.roundToInt() > OVERSPEED_KMH

/** GPS wanders by a little while standing still; anything slower than this reads as 0. */
private const val STANDSTILL_KMH = 2f

fun toKmh(metresPerSecond: Float): Float {
    val kmh = metresPerSecond * 3.6f
    return if (kmh < STANDSTILL_KMH) 0f else kmh
}

/** How far along the gauge a speed sits: 0 = start, 1 = end. */
fun gaugeFraction(kmh: Float): Float = (kmh / MAX_KMH).coerceIn(0f, 1f)

/** How red a tick is: 0 up to [WARN_FROM_KMH], rising to 1 at [fullAt]. */
fun warningFraction(kmh: Float, fullAt: Float = MAX_KMH): Float =
    ((kmh - WARN_FROM_KMH) / (fullAt - WARN_FROM_KMH)).coerceIn(0f, 1f)
