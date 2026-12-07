package com.example.s24.nav

/** What a navigation notification says. [distance] is null for messages like "Rerouting". */
data class NavText(val distance: String?, val instruction: String)

/** "200 m", "1.2 km", "0,5 mi", "300 ft" at the start of a line. "12 min" doesn't count. */
private val Distance = Regex("""^\s*(\d+(?:[.,]\d+)?)\s?(m|km|mi|ft|yd)(?![\p{L}])""")

/** Arrival lines such as "12 min · 4.5 km · 10:45 ETA", which are not the next turn. */
private val TripSummary = Regex("""\b\d+\s?(min|hr|h)\b|\bETA\b|\barriv""", RegexOption.IGNORE_CASE)

/**
 * Picks the distance and the instruction out of the lines of a notification, in the order they
 * appear. Maps sometimes puts both on one line ("200 m - S Hope St") and sometimes on two.
 */
fun readNavText(lines: List<String>): NavText? {
    val useful = lines.map { it.trim() }.filter { it.isNotEmpty() }
    val at = useful.indexOfFirst { Distance.containsMatchIn(it) }
    if (at < 0) {
        val instruction = useful.firstOrNull { !TripSummary.containsMatchIn(it) } ?: return null
        return NavText(null, instruction)
    }
    val match = Distance.find(useful[at])!!
    val distance = "${match.groupValues[1]} ${match.groupValues[2]}"
    val sameLine = useful[at].substring(match.range.last + 1).trim().trimStart('-', '–', '—', '·', ':', ',').trim()
    val instruction = sameLine.ifEmpty {
        useful.drop(at + 1).firstOrNull { !Distance.containsMatchIn(it) && !TripSummary.containsMatchIn(it) }.orEmpty()
    }
    return NavText(distance, instruction)
}
