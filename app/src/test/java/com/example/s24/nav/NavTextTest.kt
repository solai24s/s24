package com.example.s24.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NavTextTest {
    @Test
    fun distanceAndRoadOnSeparateLines() = assertEquals(
        NavText("0.1 mi", "S Hope St"),
        readNavText(listOf("0.1 mi", "S Hope St", "12 min · 4.5 km · 10:45 ETA")),
    )

    @Test
    fun distanceAndRoadOnOneLine() = assertEquals(
        NavText("200 m", "Anna Salai"),
        readNavText(listOf("200 m - Anna Salai")),
    )

    @Test
    fun tripSummaryIsNotTheTurn() = assertEquals(
        NavText("1,5 km", "toward Beach Rd"),
        readNavText(listOf("12 min (4 km)", "1,5 km", "toward Beach Rd")),
    )

    @Test
    fun messageWithoutADistance() =
        assertEquals(NavText(null, "Rerouting..."), readNavText(listOf("Rerouting...")))

    @Test
    fun nothingToRead() {
        assertNull(readNavText(listOf("", "  ")))
        assertNull(readNavText(listOf("5 min · 2 km")))
    }
}
