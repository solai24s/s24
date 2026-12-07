package com.example.s24.speed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedMathTest {
    @Test
    fun convertsMetresPerSecondToKmh() = assertEquals(72f, toKmh(20f), 0.01f)

    @Test
    fun standstillJitterReadsZero() = assertEquals(0f, toKmh(0.4f), 0f)

    @Test
    fun warningFadesInFrom75To100() {
        assertEquals(0f, warningFraction(75f), 0f)
        assertEquals(0.5f, warningFraction(87.5f), 0.001f)
        assertEquals(1f, warningFraction(130f), 0f)
    }

    @Test
    fun overspeedMeansShowingMoreThan65() {
        assertFalse(isOverspeed(null))
        assertFalse(isOverspeed(65.4f))
        assertTrue(isOverspeed(65.6f))
    }

    @Test
    fun gaugeStopsAtItsEnds() {
        assertEquals(0f, gaugeFraction(-5f), 0f)
        assertEquals(0.5f, gaugeFraction(MAX_KMH / 2), 0.001f)
        assertEquals(1f, gaugeFraction(MAX_KMH + 40), 0f)
    }
}
