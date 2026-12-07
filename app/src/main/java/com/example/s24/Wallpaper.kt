package com.example.s24

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Environment
import android.util.Log
import androidx.core.graphics.drawable.toBitmap

/** Android only lets an app read the wallpaper if it has "All files access". */
fun canReadWallpaper(): Boolean = Environment.isExternalStorageManager()

/**
 * The home screen wallpaper, or null if it can't be read. For a live wallpaper Android hands
 * back a still picture, not the animation.
 */
@SuppressLint("MissingPermission")
fun loadWallpaper(context: Context): Bitmap? {
    if (!canReadWallpaper()) return null
    return try {
        WallpaperManager.getInstance(context).drawable?.toBitmap()
    } catch (e: SecurityException) {
        Log.w("Wallpaper", "Not allowed to read the wallpaper", e)
        null
    }
}
