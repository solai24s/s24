package com.example.s24.music

import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.Rating
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.s24.nav.Navigation

const val YT_MUSIC = "com.google.android.apps.youtube.music"

/** What the phone is playing, and how far through it is. */
data class Track(
    val packageName: String,
    val title: String,
    val artist: String,
    val art: Bitmap?,
    val isPlaying: Boolean,
    val durationMs: Long,
    private val positionMs: Long,
    private val reportedAt: Long,
    private val speed: Float,
    val canLike: Boolean,
    val liked: Boolean,
    val canShuffle: Boolean,
    val shuffleOn: Boolean,
) {
    /** The app only reports the position now and then, so work out where it is by now. */
    fun positionAt(now: Long = SystemClock.elapsedRealtime()): Long {
        val position = if (isPlaying) positionMs + ((now - reportedAt) * speed).toLong() else positionMs
        return if (durationMs > 0) position.coerceIn(0, durationMs) else position.coerceAtLeast(0)
    }
}

/**
 * Follows whichever media session is playing, or was last. Android allows this with the same
 * notification access the navigation card uses. Same approach as Standbysolai.
 */
object Music {
    var track by mutableStateOf<Track?>(null)
        private set

    private val main = Handler(Looper.getMainLooper())
    private var app: Context? = null
    private var lastLogged = ""
    private var manager: MediaSessionManager? = null
    private var listener: ComponentName? = null
    private var controller: MediaController? = null

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            // If this one paused, another app may have started playing.
            if (state?.state == PlaybackState.STATE_PLAYING) publish() else refresh()
        }
        override fun onSessionDestroyed() = refresh()
    }

    private val sessionsChanged =
        MediaSessionManager.OnActiveSessionsChangedListener { pick(it.orEmpty()) }

    /** Safe to call again and again; does nothing without notification access. */
    fun start(context: Context) {
        app = context.applicationContext
        if (!Navigation.hasAccess(context)) return stop()
        if (manager != null) return refresh()
        val sessions = context.getSystemService(MediaSessionManager::class.java)
        try {
            sessions.addOnActiveSessionsChangedListener(sessionsChanged, Navigation.listener(context), main)
            manager = sessions
            listener = Navigation.listener(context)
            pick(sessions.getActiveSessions(Navigation.listener(context)))
        } catch (e: SecurityException) {
            stop()
        }
    }

    fun stop() {
        manager?.removeOnActiveSessionsChangedListener(sessionsChanged)
        controller?.unregisterCallback(callback)
        manager = null
        controller = null
        track = null
    }

    fun playPause(context: Context) {
        val current = controller
        if (current == null) {
            // Nothing to control: ask Android to resume whatever played last.
            val audio = context.getSystemService(AudioManager::class.java)
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY))
        } else if (current.playbackState?.state == PlaybackState.STATE_PLAYING) {
            current.transportControls.pause()
        } else {
            current.transportControls.play()
        }
    }

    fun like() {
        val current = controller ?: return
        val custom = likeAction(actionsOf(current))
        if (custom != null) return send(current, custom)
        // Otherwise the standard rating, for apps that take it.
        val liked = track?.liked == true
        when (current.ratingType) {
            Rating.RATING_HEART -> current.transportControls.setRating(Rating.newHeartRating(!liked))
            Rating.RATING_THUMB_UP_DOWN -> current.transportControls.setRating(Rating.newThumbRating(!liked))
        }
    }

    fun shuffle() {
        val current = controller ?: return
        shuffleAction(actionsOf(current))?.let { send(current, it) }
    }

    private fun actionsOf(current: MediaController): List<PlayerAction> {
        val custom = current.playbackState?.customActions.orEmpty()
        if (custom.isEmpty()) return emptyList()
        // The app's own name for each button's icon often says more than the button's title.
        val resources = try {
            app?.createPackageContext(current.packageName, 0)?.resources
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
        return custom.map {
            val icon = try {
                resources?.getResourceEntryName(it.icon).orEmpty()
            } catch (e: Resources.NotFoundException) {
                ""
            }
            PlayerAction(it.action, it.name.toString(), icon)
        }
    }

    /** In test builds, records what a player offers, so buttons can be matched to real apps. */
    private fun log(packageName: String, actions: List<PlayerAction>) {
        val context = app ?: return
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        val line = "$packageName offers $actions"
        if (line != lastLogged) Log.d("MusicActions", line)
        lastLogged = line
    }

    private fun send(current: MediaController, action: PlayerAction) {
        val custom = current.playbackState?.customActions?.firstOrNull { it.action == action.id } ?: return
        current.transportControls.sendCustomAction(custom, custom.extras)
    }

    fun next() { controller?.transportControls?.skipToNext() }
    fun previous() { controller?.transportControls?.skipToPrevious() }

    private fun refresh() {
        val sessions = manager ?: return
        val component = listener ?: return
        try {
            pick(sessions.getActiveSessions(component))
        } catch (e: SecurityException) {
            // Access was switched off while running.
            stop()
        }
    }

    private fun pick(sessions: List<MediaController>) {
        val current = controller
        val best = sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            // Nothing is playing: YouTube Music comes first.
            ?: sessions.firstOrNull { it.packageName == YT_MUSIC }
            ?: current?.takeIf { c -> sessions.any { it.sessionToken == c.sessionToken } }
            ?: sessions.firstOrNull()
        if (best?.sessionToken != current?.sessionToken) {
            current?.unregisterCallback(callback)
            controller = best
            best?.registerCallback(callback, main)
        }
        publish()
    }

    private fun publish() {
        val current = controller
        val data = current?.metadata
        if (current == null || data == null) {
            track = null
            return
        }
        val state = current.playbackState
        val actions = actionsOf(current)
        log(current.packageName, actions)
        val like = likeAction(actions)
        val shuffle = shuffleAction(actions)
        val rating = data.getRating(MediaMetadata.METADATA_KEY_USER_RATING)
        val takesRating = (state?.actions ?: 0L) and PlaybackState.ACTION_SET_RATING != 0L &&
            (current.ratingType == Rating.RATING_HEART || current.ratingType == Rating.RATING_THUMB_UP_DOWN)
        track = Track(
            packageName = current.packageName,
            title = data.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: data.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE).orEmpty(),
            artist = data.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: data.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: data.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE).orEmpty(),
            art = data.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: data.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: data.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON),
            isPlaying = state?.state == PlaybackState.STATE_PLAYING,
            durationMs = data.getLong(MediaMetadata.METADATA_KEY_DURATION),
            positionMs = state?.position ?: 0L,
            reportedAt = state?.lastPositionUpdateTime?.takeIf { it > 0 } ?: SystemClock.elapsedRealtime(),
            speed = state?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
            canLike = like != null || takesRating,
            liked = rating?.let { it.hasHeart() || it.isThumbUp } == true || like?.let(::offersUnlike) == true,
            canShuffle = shuffle != null,
            shuffleOn = shuffle?.let(::shuffleIsOn) == true,
        )
    }
}
