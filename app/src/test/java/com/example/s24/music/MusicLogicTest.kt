package com.example.s24.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicLogicTest {
    private val red = 0xFFD02020.toInt()
    private val blue = 0xFF2030C0.toInt()
    private val grey = 0xFF808080.toInt()

    @Test
    fun picksDistinctMainColoursVividFirst() {
        val pixels = IntArray(50) { grey } + IntArray(30) { red } + IntArray(20) { blue }
        assertEquals(listOf(red, blue, grey), dominantColors(pixels).toList())
    }

    @Test
    fun brightColoursAreDimmed() {
        assertEquals(0xFFAAAAAA.toInt(), dimForText(0xFFFFFFFF.toInt()))
        assertEquals(blue, dimForText(blue, brightest = 200))
    }

    @Test
    fun likeIsNeverTheDislikeButton() {
        val dislike = PlayerAction("DISLIKE", "Dislike")
        val like = PlayerAction("LIKE", "Like")
        assertEquals(like, likeAction(listOf(dislike, like)))
        assertNull(likeAction(listOf(dislike, PlayerAction("thumbs_down", "Thumbs down"))))
    }

    @Test
    fun iconNamesCountToo() {
        val down = PlayerAction("a", "Rate", "yt_outline_thumbs_down_24")
        val up = PlayerAction("b", "Rate", "yt_outline_thumbs_up_24")
        assertEquals(up, likeAction(listOf(down, up)))
        assertFalse(offersUnlike(up))
        assertTrue(offersUnlike(PlayerAction("b", "Rate", "yt_fill_thumbs_up_24")))
        assertTrue(shuffleIsOn(PlayerAction("s", "Shuffle", "ic_shuffle_on")))
    }

    @Test
    fun readsWhetherItIsAlreadyOn() {
        assertTrue(offersUnlike(PlayerAction("x", "Remove from Liked Songs")))
        assertFalse(offersUnlike(PlayerAction("x", "Add to Liked Songs")))
        assertTrue(shuffleIsOn(PlayerAction("x", "Turn shuffle off")))
        assertFalse(shuffleIsOn(PlayerAction("x", "Turn shuffle on")))
        assertFalse(shuffleIsOn(PlayerAction("x", "Shuffle")))
        assertEquals("s", shuffleAction(listOf(PlayerAction("s", "Turn shuffle on")))?.id)
    }

    /** Exactly what YouTube Music 9.47 published. */
    @Test
    fun youTubeMusic() {
        val like = PlayerAction("thumbs_up_action", "Like", "yt_outline_experimental_thumb_up_vd_theme_24")
        val liked = PlayerAction("thumbs_up_action", "Undo like", "yt_fill_experimental_thumb_up_vd_theme_24")
        val off = PlayerAction("shuffle_action", "Shuffle off", "shuffle_padded_delhi_off")
        val on = PlayerAction("shuffle_action", "Shuffle on", "shuffle_padded_delhi_indicator")
        val repeat = PlayerAction("loop_mode_action", "Repeat off", "repeat_padded_delhi_off")
        val dislike = PlayerAction("thumbs_down_action", "Dislike", "yt_outline_experimental_thumb_down_vd_theme_24")
        val all = listOf(like, off, repeat, dislike)

        assertEquals(like, likeAction(all))
        assertEquals(off, shuffleAction(all))
        assertFalse(offersUnlike(like))
        assertTrue(offersUnlike(liked))
        assertFalse(shuffleIsOn(off))
        assertTrue(shuffleIsOn(on))
    }
}
