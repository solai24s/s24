package com.example.s24.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TurnTest {
    @Test
    fun plainTurns() {
        assertEquals(Turn.Left, turnFrom("Turn left onto Anna Salai"))
        assertEquals(Turn.Right, turnFrom("turn right"))
        assertEquals(Turn.SlightLeft, turnFrom("Keep left to stay on GST Road"))
        assertEquals(Turn.SharpRight, turnFrom("Sharp right onto 2nd St"))
        assertEquals(Turn.Straight, turnFrom("Continue straight"))
    }

    @Test
    fun specialManoeuvres() {
        assertEquals(Turn.UTurn, turnFrom("Make a U-turn"))
        assertEquals(Turn.Exit, turnFrom("Take exit 12 toward Airport"))
        assertEquals(Turn.ExitLeft, turnFrom("Take the exit on the left"))
        assertEquals(Turn.Roundabout, turnFrom("At the roundabout, take the 2nd exit"))
    }

    @Test
    fun roadNamesAloneGiveNoArrow() {
        assertNull(turnFrom("S Hope St"))
        assertNull(turnFrom("Right Mills Road"))
        assertNull(turnFrom("toward Left Bank"))
    }
}
