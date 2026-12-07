package com.example.s24.nav

enum class Turn { Straight, Left, Right, SlightLeft, SlightRight, SharpLeft, SharpRight, UTurn, Exit, ExitLeft, ExitRight, Roundabout }

private fun pattern(regex: String) = Regex(regex, RegexOption.IGNORE_CASE)

private val UTurnWords = pattern("""\bu[- ]?turn\b""")
private val RoundaboutWords = pattern("""\b(roundabout|rotary)\b""")
private val ExitWords = pattern("""\btake (the )?(exit|ramp|\S+ ramp)\b|\bexit \d+""")
private val SharpWords = pattern("""\bsharp(ly)? (left|right)\b""")
private val SlightWords = pattern("""\b(slight(ly)?|keep|bear|stay|merge)( to the| on the)? (left|right)\b""")
private val TurnWords = pattern("""\bturn (left|right)\b""")
private val StraightWords = pattern("""\b(straight|continue|head (north|south|east|west))""")
private val Side = pattern("""\b(left|right)\b""")

/**
 * The manoeuvre an instruction describes, or null if it doesn't say (a bare road name, say).
 * A road called "Right Street" must not count, so a side is only read next to a turning word.
 */
fun turnFrom(instruction: String): Turn? {
    fun Regex.sideIn(): Boolean? =
        find(instruction)?.let { match -> Side.find(match.value)!!.value.equals("left", ignoreCase = true) }

    if (UTurnWords.containsMatchIn(instruction)) return Turn.UTurn
    if (RoundaboutWords.containsMatchIn(instruction)) return Turn.Roundabout
    if (ExitWords.containsMatchIn(instruction)) {
        return when {
            pattern("""\bon the left\b""").containsMatchIn(instruction) -> Turn.ExitLeft
            pattern("""\bon the right\b""").containsMatchIn(instruction) -> Turn.ExitRight
            else -> Turn.Exit
        }
    }
    SharpWords.sideIn()?.let { return if (it) Turn.SharpLeft else Turn.SharpRight }
    SlightWords.sideIn()?.let { return if (it) Turn.SlightLeft else Turn.SlightRight }
    TurnWords.sideIn()?.let { return if (it) Turn.Left else Turn.Right }
    return if (StraightWords.containsMatchIn(instruction)) Turn.Straight else null
}
