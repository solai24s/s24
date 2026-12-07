package com.example.s24.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.random.Random

private const val MAX_SHIFT_X_DP = 2
private const val MAX_SHIFT_UP_DP = 2
private const val MAX_SHIFT_DOWN_DP = 8
private const val SHIFT_EVERY_MS = 60_000L

/** The protection only starts after this long without a touch. */
private const val UNTOUCHED_MS = 35_000L

/**
 * How far [BurnInShift] has moved the cards' contents right now, in whole pixels. Read it only
 * inside a layout or draw block, so the drift doesn't recompose anything.
 */
val LocalBurnInShift = staticCompositionLocalOf<Density.() -> IntOffset> { { IntOffset.Zero } }

/**
 * OLED burn-in protection: once the screen has gone untouched for 35 seconds, glides what's inside
 * the cards to a random offset, then to a new one every minute, up to 2dp sideways, 2dp up and 8dp
 * down. A touch puts everything back in place and starts the wait again.
 * The cards themselves never move, so they keep exactly 3dp to each bezel and 6dp between them
 * ([DashCard] applies the offset to its contents through [LocalBurnInShift]).
 */
@Composable
fun BurnInShift(content: @Composable BoxScope.() -> Unit) {
    var touches by remember { mutableIntStateOf(0) }
    val target by produceState(0 to 0, touches) {
        value = 0 to 0
        delay(UNTOUCHED_MS)
        while (true) {
            value = Random.nextInt(-MAX_SHIFT_X_DP, MAX_SHIFT_X_DP + 1) to
                Random.nextInt(-MAX_SHIFT_UP_DP, MAX_SHIFT_DOWN_DP + 1)
            delay(SHIFT_EVERY_MS)
        }
    }
    // Slow when drifting away, quick when coming back under a finger.
    val glide = tween<Dp>(if (target == 0 to 0) 300 else 3_000)
    val x by animateDpAsState(target.first.dp, glide, label = "shiftX")
    val y by animateDpAsState(target.second.dp, glide, label = "shiftY")
    Box(
        Modifier
            .fillMaxSize()
            // Watches for touches on the way in, without taking them from the cards.
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    touches++
                }
            }
    ) {
        // Whole pixels only, so nothing smears across two pixels.
        val shift: Density.() -> IntOffset = { IntOffset(x.roundToPx(), y.roundToPx()) }
        CompositionLocalProvider(LocalBurnInShift provides shift) {
            content()
        }
    }
}
