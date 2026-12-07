package com.example.s24.tracker

import kotlin.math.roundToLong

/**
 * Plain logic for Geo Tracker's recording notification, kept apart from Android so it can be
 * tested. See `geotracker-card-spec.md`.
 */

/**
 * The only notification buttons this app may ever press. "Stop", "Start", "Record", "Marker" and
 * anything else are never pressed: a ride must never be stopped from the dashboard.
 */
private val PAUSE = setOf("pause")
private val CONTINUE = setOf("go", "resume", "continue")

fun isPause(title: String?) = title?.trim()?.lowercase() in PAUSE
fun isContinue(title: String?) = title?.trim()?.lowercase() in CONTINUE

/** True for a button the dashboard is allowed to press. */
fun isSafeToPress(title: String?) = isPause(title) || isContinue(title)

/**
 * Where Geo Tracker draws its own notification layout (as on the OnePlus phone), its buttons have
 * no titles, only view names. Only these two may ever be pressed; `notification_button_stop` and
 * `notification_button_add_marker` never are.
 */
const val LAYOUT_PAUSE = "notification_button_pause"
const val LAYOUT_RESUME = "notification_button_resume"

fun isSafeLayoutButton(name: String?) = name == LAYOUT_PAUSE || name == LAYOUT_RESUME

/** Geo Tracker's ride time, "2:10" or "1:02:10", in milliseconds. */
fun durationMs(text: String?): Long? {
    val parts = text?.trim()?.split(':')?.map { it.toLongOrNull() ?: return null } ?: return null
    if (parts.size !in 2..3) return null
    return parts.fold(0L) { total, part -> total * 60 + part } * 1000
}

/** How long the ride has run. */
sealed interface RideTimer {
    /** Running: ride time is now minus [zero], on the elapsed-realtime clock. */
    data class Running(val zero: Long) : RideTimer
    /** Running, given as a wall-clock start in epoch milliseconds. */
    data class RunningSince(val zeroEpochMs: Long) : RideTimer
    /** Paused at [durationMs]. */
    data class Held(val durationMs: Long) : RideTimer

    fun elapsedMs(elapsedRealtime: Long, epochMs: Long): Long = when (this) {
        is Running -> elapsedRealtime - zero
        is RunningSince -> epochMs - zeroEpochMs
        is Held -> durationMs
    }.coerceAtLeast(0)
}

/**
 * The status line, "S: 0/6 | A: 16 ft | V: 25±1 mph | E: 33±2 ft", as a map from letter to value.
 */
fun statusParts(line: String?): Map<String, String> {
    if (line.isNullOrBlank()) return emptyMap()
    return line.split('|').mapNotNull { part ->
        val colon = part.indexOf(':')
        if (colon <= 0) return@mapNotNull null
        val key = part.substring(0, colon).trim()
        val value = part.substring(colon + 1).trim()
        if (key.isEmpty() || value.isEmpty()) null else key to value
    }.toMap()
}

/** Drops the margin of error, so "33±2 ft" becomes "33 ft". The unit is kept exactly as given. */
fun withoutMargin(value: String): String =
    value.replace(Regex("""\s*±\s*[\d.,]+"""), "").replace(Regex("""\s+"""), " ").trim()

/** A value and its unit, exactly as Geo Tracker gives them: "12.4" and "km" make "12.4 km". */
fun withUnit(value: String, unit: String?): String =
    if (unit.isNullOrBlank()) value.trim() else "${value.trim()} ${unit.trim()}"

/** "4:07" under an hour, "1:04:07" after. */
fun rideClock(ms: Long): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    val h = seconds / 3600
    val m = seconds / 60 % 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/**
 * Average speed over the whole ride so far: [distance] as Geo Tracker shows it ("850 m",
 * "12.4 km", "3.1 mi", "900 ft") divided by the ride time. km/h for metric, mph for imperial;
 * null until there's a minute of riding or if the distance can't be read.
 */
fun averageSpeed(distance: String?, elapsedMs: Long): String? {
    if (elapsedMs < 60_000) return null
    val match = Regex("""^\s*([\d.,]+)\s*([a-zA-Z]+)\s*$""").find(distance ?: return null) ?: return null
    val number = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
    val (amount, unit) = when (match.groupValues[2].lowercase()) {
        "m" -> number / 1000 to "km/h"
        "km" -> number to "km/h"
        "ft" -> number / 5280 to "mph"
        "mi" -> number to "mph"
        else -> return null
    }
    val hours = elapsedMs / 3_600_000.0
    return "${(amount / hours).roundToLong()} $unit"
}
