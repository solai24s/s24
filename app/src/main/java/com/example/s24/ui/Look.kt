package com.example.s24.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * Whether the dashboard is drawn as liquid glass, or as plain dark panes on black to save battery:
 * no wallpaper, no frosted blur, flat text and symbols. Everything that draws glass reads [glass],
 * so switching it redraws the whole dashboard at once. Off (plain) unless turned on; remembered.
 */
object Look {
    var glass by mutableStateOf(false)
        private set

    fun load(context: Context) {
        glass = prefs(context).getBoolean(KEY_GLASS, false)
    }

    fun setGlass(context: Context, on: Boolean) {
        glass = on
        prefs(context).edit().putBoolean(KEY_GLASS, on).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences("look", Context.MODE_PRIVATE)

    private const val KEY_GLASS = "glass"
}

/** Text and symbols in the plain look: soft white, never pure, so it's gentle on the eyes. */
internal val FlatInk = Color(0xFFE8E8E8)
