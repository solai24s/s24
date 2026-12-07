package com.example.s24.tracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RideTextTest {
    @Test
    fun onlyPauseAndContinueMayBePressed() {
        listOf("Pause", "Go", "Resume", "Continue", " pause ", "GO").forEach { assertTrue(it, isSafeToPress(it)) }
        listOf("Stop", "Start", "Record", "Marker", "Stop recording", "Pause and stop", "", null)
            .forEach { assertFalse("$it", isSafeToPress(it)) }
    }

    @Test
    fun onlyPauseAndResumeInGeoTrackersOwnLayout() {
        assertTrue(isSafeLayoutButton("notification_button_pause"))
        assertTrue(isSafeLayoutButton("notification_button_resume"))
        listOf("notification_button_stop", "notification_button_add_marker", "notification_buttons", "", null)
            .forEach { assertFalse("$it", isSafeLayoutButton(it)) }
    }

    @Test
    fun readsGeoTrackersRideTime() {
        assertEquals(130_000L, durationMs("2:10"))
        assertEquals(3_730_000L, durationMs("1:02:10"))
        assertEquals(null, durationMs("--:--"))
        assertEquals(null, durationMs("12"))
        assertEquals(null, durationMs(null))
    }

    @Test
    fun averageSpeed() {
        val halfHour = 30 * 60_000L
        assertEquals("25 km/h", averageSpeed("12.4 km", halfHour))
        assertEquals("25 km/h", averageSpeed("12,4 km", halfHour))
        assertEquals("2 km/h", averageSpeed("850 m", halfHour))
        assertEquals("6 mph", averageSpeed("3.1 mi", halfHour))
        assertEquals("0 km/h", averageSpeed("0 m", halfHour))
        // Under a minute, or nothing readable: no average yet.
        assertEquals(null, averageSpeed("200 m", 30_000))
        assertEquals(null, averageSpeed("- -", halfHour))
        assertEquals(null, averageSpeed(null, halfHour))
    }

    @Test
    fun readsGeoTrackersStatusLine() {
        val parts = statusParts("S: 0/6 | A: 16 ft | V: 25±1 mph | E: 33±2 ft")
        assertEquals("0/6", parts["S"])
        assertEquals("16 ft", parts["A"])
        assertEquals("33±2 ft", parts["E"])
        assertEquals(emptyMap<String, String>(), statusParts(null))
    }

    @Test
    fun dropsTheMarginOfErrorButKeepsTheUnit() {
        assertEquals("33 ft", withoutMargin("33±2 ft"))
        assertEquals("1,204 m", withoutMargin("1,204 ± 12 m"))
        assertEquals("410 m", withoutMargin("410 m"))
    }

    @Test
    fun copiesUnitsExactly() {
        assertEquals("12.4 km", withUnit("12.4", "km"))
        assertEquals("0 ft", withUnit("0", "ft"))
        assertEquals("7", withUnit("7", null))
    }

    @Test
    fun rideTime() {
        assertEquals("0:00", rideClock(0))
        assertEquals("4:07", rideClock(247_000))
        assertEquals("1:04:07", rideClock(3_847_000))
        assertEquals(5_000, RideTimer.Running(zero = 10_000).elapsedMs(15_000, 0))
        assertEquals(90_000, RideTimer.Held(90_000).elapsedMs(999_999, 999_999))
    }
}
