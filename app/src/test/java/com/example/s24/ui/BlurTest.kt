package com.example.s24.ui

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlurTest {
    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()

    @Test
    fun flatColourStaysTheSame() {
        val flat = IntArray(30) { 0xFF336699.toInt() }
        assertArrayEquals(flat, boxBlur(flat, width = 6, height = 5, radius = 2))
    }

    @Test
    fun aBrightDotSpreadsToItsNeighbours() {
        val pixels = IntArray(25) { black }.also { it[12] = white }
        val out = boxBlur(pixels, width = 5, height = 5, radius = 1, passes = 1)
        assertTrue((out[12] and 0xFF) < 255)
        assertTrue((out[6] and 0xFF) > 0)
        assertTrue(out[0] == black)
    }
}
