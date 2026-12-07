package com.example.s24.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.sqrt

class RoundedEdgeTest {
    @Test
    fun straightSidesAreAtHalfTheSize() {
        assertEquals(50f, distanceToRoundedEdge(1f, 0f, 50f, 60f, 10f), 0.001f)
        assertEquals(60f, distanceToRoundedEdge(0f, -1f, 50f, 60f, 10f), 0.001f)
    }

    @Test
    fun diagonalStopsAtTheCurveNotTheSquareCorner() {
        val d = sqrt(0.5f)
        // Corner circle centre is (40, 40), so its far side is 40·√2 + 10 away.
        assertEquals(40f * sqrt(2f) + 10f, distanceToRoundedEdge(-d, d, 50f, 50f, 10f), 0.001f)
    }
}
