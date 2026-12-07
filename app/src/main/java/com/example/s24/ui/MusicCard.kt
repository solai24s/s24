package com.example.s24.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.example.s24.music.Music
import com.example.s24.music.Track
import com.example.s24.music.YT_MUSIC
import com.example.s24.music.dimForText
import com.example.s24.music.dominantColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val ArtShape = RoundedCornerShape(18.dp)
private val TimeSize = 14.sp

/** The height the times row takes up in the layout, whatever their size. */
private val TimeRow = 14.sp

/**
 * What fills the music card's glass, as a blend of two looks: 0 is only the gradient of the album
 * art's main colours (the first design), 1 is only the zoomed, blurred art, and anything between
 * lays the gradient over the art.
 */
private const val ART_SHARE = 0.5f

/** How far into the artwork to zoom. */
private const val ART_ZOOM = 1.35f

// Small, and twice as wide as tall like the card: it's all blurred anyway.
private const val PICTURE_W = 96
private const val PICTURE_H = 48

@Composable
fun rememberCardPicture(art: Bitmap?): ImageBitmap? = remember(art) {
    if (art == null) return@remember null
    // Hardware bitmaps can't be drawn or read here.
    val readable = if (art.config == Bitmap.Config.HARDWARE) art.copy(Bitmap.Config.ARGB_8888, false) else art
    val picture = blurredArt(readable)
    colourGradient(readable)?.let { gradient ->
        android.graphics.Canvas(picture).drawBitmap(
            gradient,
            null,
            Rect(0, 0, PICTURE_W, PICTURE_H),
            Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = ((1f - ART_SHARE) * 255).toInt() },
        )
    }
    picture.asImageBitmap()
}

/** The middle of the album art, zoomed in, blurred and dimmed a little so text stays readable. */
private fun blurredArt(art: Bitmap): Bitmap {
    // Crop to the card's shape first, so nothing gets stretched.
    val cropWidth = minOf(art.width / ART_ZOOM, art.height * 2 / ART_ZOOM)
    val cropHeight = cropWidth / 2
    val left = ((art.width - cropWidth) / 2).toInt()
    val top = ((art.height - cropHeight) / 2).toInt()
    val small = createBitmap(PICTURE_W, PICTURE_H)
    val canvas = android.graphics.Canvas(small)
    canvas.drawBitmap(
        art,
        Rect(left, top, left + cropWidth.toInt(), top + cropHeight.toInt()),
        Rect(0, 0, PICTURE_W, PICTURE_H),
        Paint(Paint.FILTER_BITMAP_FLAG),
    )
    canvas.drawColor(0x40000000)
    val pixels = IntArray(PICTURE_W * PICTURE_H)
    small.getPixels(pixels, 0, PICTURE_W, 0, 0, PICTURE_W, PICTURE_H)
    small.setPixels(boxBlur(pixels, PICTURE_W, PICTURE_H, radius = 4), 0, PICTURE_W, 0, 0, PICTURE_W, PICTURE_H)
    return small
}

/** A soft blurred gradient made from the main colours of the album art. */
private fun colourGradient(art: Bitmap): Bitmap? {
    val small = art.scale(32, 32)
    val pixels = IntArray(32 * 32)
    small.getPixels(pixels, 0, 32, 0, 0, 32, 32)
    val found = dominantColors(pixels).map { dimForText(it) }
    if (found.isEmpty()) return null
    val first = found[0]
    val second = found.getOrElse(1) { first }
    val third = found.getOrElse(2) { second }

    // First colour flowing into the second, with a patch of the third, then blurred together.
    val side = 64f
    val bitmap = createBitmap(64, 64)
    val canvas = android.graphics.Canvas(bitmap)
    canvas.drawPaint(Paint().apply {
        shader = LinearGradient(0f, 0f, side, side, first, second, Shader.TileMode.CLAMP)
    })
    canvas.drawPaint(Paint().apply {
        shader = RadialGradient(side * 0.78f, side * 0.25f, side * 0.6f, third, third and 0x00FFFFFF, Shader.TileMode.CLAMP)
    })
    val mixed = IntArray(64 * 64)
    bitmap.getPixels(mixed, 0, 64, 0, 0, 64, 64)
    return Bitmap.createBitmap(boxBlur(mixed, 64, 64, radius = 6), 64, 64, Bitmap.Config.ARGB_8888)
}

/** Song on top, progress in the middle; like, rewind, play, forward and shuffle along the bottom. */
@Composable
fun MusicContent(track: Track?, hasAccess: Boolean) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = null, indication = null,
                    enabled = hasAccess, onClickLabel = "Open player",
                ) { openPlayer(context, track) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Art(track?.art, 76.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                val title = when {
                    !hasAccess -> "Tap to allow notification access"
                    track == null -> "Nothing playing"
                    else -> track.title
                }
                val artist = when {
                    !hasAccess -> "Needed to see what's playing"
                    track == null -> "Tap to open YouTube Music"
                    else -> track.artist
                }
                GlassText(title, 19.sp, scrolling = true)
                GlassText(artist, 14.sp, strength = 0.8f, scrolling = true)
            }
        }
        Spacer(Modifier.weight(1f))
        Progress(track)
        Spacer(Modifier.weight(0.5f))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val liked = track?.liked == true
            val shuffling = track?.shuffleOn == true
            Button(if (liked) "Unlike" else "Like", 26.dp, track?.canLike == true, Motion.Pop, Music::like) {
                thumb(liked)
            }
            Button("Previous", 36.dp, track != null, Motion.NudgeLeft, Music::previous) { seek(forward = false) }
            PlayPauseButton(playing = track?.isPlaying == true, enabled = hasAccess) { Music.playPause(context) }
            Button("Next", 36.dp, track != null, Motion.NudgeRight, Music::next) { seek(forward = true) }
            Button("Shuffle", 28.dp, track?.canShuffle == true, Motion.Pop, Music::shuffle) { shuffle(shuffling) }
        }
    }
}

@Composable
private fun Art(art: Bitmap?, side: Dp) {
    val edge = Modifier.size(side).clip(ArtShape).border(1.dp, Color.White.copy(alpha = 0.3f), ArtShape)
    if (art != null) {
        val image = remember(art) { art.asImageBitmap() }
        Image(image, contentDescription = "Album art", modifier = edge, contentScale = ContentScale.Crop)
    } else {
        Box(edge.background(Color.White.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(side * 0.4f).glassShaded()) { note() }
        }
    }
}

/** Times above a thin line, as in the reference. */
@Composable
private fun Progress(track: Track?) {
    // Move along once a second while playing, as the shown second changes.
    val position by produceState(track?.positionAt() ?: 0L, track) {
        while (track != null) {
            value = track.positionAt()
            if (!track.isPlaying) break
            delay(1_000L - value.mod(1_000L) + 15L)
        }
    }
    val duration = track?.durationMs ?: 0L
    val glow = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xC0FFFFFF.toInt() } }
    val known = duration > 0
    Column {
        // The row keeps a fixed height and the times grow upwards out of it, into the free space,
        // so their size can change without moving the bar or anything else.
        val rowHeight = with(LocalDensity.current) { TimeRow.toDp() }
        Row(
            Modifier.fillMaxWidth().height(rowHeight).wrapContentHeight(Alignment.Bottom, unbounded = true),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            GlassText(if (known) clock(position) else "-:--", TimeSize, strength = 0.95f)
            GlassText(if (known) clock(duration) else "-:--", TimeSize, align = TextAlign.End, strength = 0.95f)
        }
        Spacer(Modifier.height(7.dp))
        Canvas(Modifier.fillMaxWidth().height(6.dp)) {
            val round = CornerRadius(size.height / 2)
            drawRoundRect(Color.White.copy(alpha = 0.3f), cornerRadius = round)
            if (known) {
                val done = size.width * (position.toFloat() / duration).coerceIn(0f, 1f)
                glowingBar(done, glow)
            }
        }
    }
}

/** The played part of the bar: a soft halo, a glass body like the digits, and a bright edge. */
private fun DrawScope.glowingBar(width: Float, glow: Paint) {
    if (width <= 0f) return
    val radius = size.height / 2
    if (!Look.glass) {
        drawRoundRect(FlatInk, size = Size(width, size.height), cornerRadius = CornerRadius(radius))
        return
    }
    glow.maskFilter = BlurMaskFilter(7.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
    drawIntoCanvas { it.nativeCanvas.drawRoundRect(0f, 0f, width, size.height, radius, radius, glow) }
    val bar = Size(width, size.height)
    drawRoundRect(
        Brush.verticalGradient(listOf(Color.White, Color.White.copy(alpha = 0.75f), Color.White)),
        size = bar, cornerRadius = CornerRadius(radius),
    )
    drawRoundRect(Color.White, size = bar, cornerRadius = CornerRadius(radius), style = Stroke(1.dp.toPx()))
}

/** How a symbol reacts to a tap. */
private enum class Motion { NudgeLeft, NudgeRight, Pop, Settle }

/**
 * A large touch target around a glass symbol. There's no highlight behind it: the symbol itself
 * sinks under the finger, springs as [motion] says, and the phone gives a short tick.
 */
@Composable
private fun Button(
    label: String,
    icon: Dp,
    enabled: Boolean,
    motion: Motion,
    onClick: () -> Unit,
    target: Dp = 54.dp,
    draw: DrawScope.() -> Unit,
) {
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val press by animateFloatAsState(
        if (pressed) 0.78f else 1f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    // Shoots to 1 on a tap and wobbles back to 0.
    val kick = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val view = LocalView.current

    Box(
        Modifier
            .size(target)
            .clickable(interactionSource = touch, indication = null, enabled = enabled, onClickLabel = label) {
                view.performHapticFeedback(
                    if (motion == Motion.Pop) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK
                )
                scope.launch {
                    kick.animateTo(1f, tween(90))
                    kick.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMediumLow))
                }
                onClick()
            }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        // A button that can't be used just fades.
        Canvas(
            Modifier
                .size(icon)
                .graphicsLayer {
                    var scale = press
                    when (motion) {
                        Motion.NudgeLeft -> translationX = -kick.value * size.width * 0.34f
                        Motion.NudgeRight -> translationX = kick.value * size.width * 0.34f
                        Motion.Pop -> scale *= 1f + 0.38f * kick.value
                        Motion.Settle -> scale *= 1f + 0.12f * kick.value
                    }
                    scaleX = scale
                    scaleY = scale
                    alpha = if (enabled) 1f else 0.35f
                }
                .glassShaded()
        ) {
            // Symbols are drawn in a 1 x 1 box.
            scale(size.minDimension, size.minDimension, pivot = Offset.Zero) { draw() }
        }
    }
}

/** Play and pause are one shape that flows from the triangle into the two bars and back. */
@Composable
private fun PlayPauseButton(
    playing: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val bars by animateFloatAsState(
        if (playing) 1f else 0f,
        spring(dampingRatio = 0.7f, stiffness = 380f),
        label = "playPause",
    )
    val label = if (playing) "Pause" else "Play"
    Button(label, 38.dp, enabled, Motion.Settle, onClick) { playPause(bars) }
}

// The triangle cut down the middle into two four-cornered pieces, and the two pause bars, corner
// for corner, so each corner can travel from one to the other.
private val PlayPieces = listOf(
    listOf(Offset(0.18f, 0.08f), Offset(0.55f, 0.29f), Offset(0.55f, 0.71f), Offset(0.18f, 0.92f)),
    listOf(Offset(0.55f, 0.29f), Offset(0.92f, 0.50f), Offset(0.92f, 0.50f), Offset(0.55f, 0.71f)),
)
private val PausePieces = listOf(
    listOf(Offset(0.19f, 0.10f), Offset(0.38f, 0.10f), Offset(0.38f, 0.90f), Offset(0.19f, 0.90f)),
    listOf(Offset(0.62f, 0.10f), Offset(0.81f, 0.10f), Offset(0.81f, 0.90f), Offset(0.62f, 0.90f)),
)

/**
 * The same shape as an outline in pixels, filling a [side] square at [left], [top], for drawing as
 * glass. [bars] runs from 0 (play) to 1 (pause).
 */
internal fun playPauseOutline(bars: Float, left: Float, top: Float, side: Float): android.graphics.Path {
    val out = android.graphics.Path()
    for ((from, to) in PlayPieces.zip(PausePieces)) {
        from.zip(to).forEachIndexed { i, (a, b) ->
            val corner = a + (b - a) * bars
            val x = left + corner.x * side
            val y = top + corner.y * side
            if (i == 0) out.moveTo(x, y) else out.lineTo(x, y)
        }
        out.close()
    }
    // The triangle's two halves become one piece, with no seam down the middle.
    return android.graphics.Path().apply { op(out, android.graphics.Path(), android.graphics.Path.Op.UNION) }
}

/** [bars] runs from 0 (play) to 1 (pause). */
private fun DrawScope.playPause(bars: Float) {
    for ((from, to) in PlayPieces.zip(PausePieces)) {
        shape {
            from.zip(to).forEachIndexed { i, (a, b) ->
                val corner = a + (b - a) * bars
                if (i == 0) moveTo(corner.x, corner.y) else lineTo(corner.x, corner.y)
            }
            close()
        }
    }
}

private fun outline(width: Float) = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.shape(fill: Boolean = true, build: Path.() -> Unit) {
    val path = Path().apply(build)
    if (fill) drawPath(path, Color.White, style = Fill)
    // A thin round-joined edge takes the sharpness off the corners.
    drawPath(path, Color.White, style = outline(if (fill) 0.07f else 0.085f))
}

private fun DrawScope.triangle(fromX: Float, toX: Float, top: Float, bottom: Float) = shape {
    moveTo(fromX, top)
    lineTo(toX, (top + bottom) / 2)
    lineTo(fromX, bottom)
    close()
}

/** Two triangles, the rewind and fast-forward symbol. */
private fun DrawScope.seek(forward: Boolean) {
    scale(if (forward) 1f else -1f, 1f, pivot = Offset(0.5f, 0.5f)) {
        triangle(0.04f, 0.48f, 0.22f, 0.78f)
        triangle(0.52f, 0.96f, 0.22f, 0.78f)
    }
}

/** Thumbs up: an outline, filled once the song is liked. */
private fun DrawScope.thumb(liked: Boolean) {
    shape(fill = liked) {
        moveTo(0.06f, 0.44f); lineTo(0.22f, 0.44f); lineTo(0.22f, 0.92f); lineTo(0.06f, 0.92f); close()
    }
    shape(fill = liked) {
        moveTo(0.36f, 0.46f)
        lineTo(0.52f, 0.12f)
        quadraticTo(0.68f, 0.06f, 0.66f, 0.24f)
        lineTo(0.61f, 0.40f)
        lineTo(0.86f, 0.40f)
        quadraticTo(0.98f, 0.44f, 0.93f, 0.56f)
        lineTo(0.82f, 0.85f)
        quadraticTo(0.79f, 0.92f, 0.70f, 0.92f)
        lineTo(0.36f, 0.92f)
        close()
    }
}

/** Two paths crossing over, with a dot underneath while shuffle is on. */
private fun DrawScope.shuffle(on: Boolean) {
    for ((from, to) in listOf(0.26f to 0.74f, 0.74f to 0.26f)) {
        drawPath(
            Path().apply {
                moveTo(0.06f, from)
                lineTo(0.24f, from)
                cubicTo(0.48f, from, 0.48f, to, 0.72f, to)
                lineTo(0.84f, to)
            },
            Color.White, style = outline(0.085f),
        )
        drawPath(
            Path().apply { moveTo(0.80f, to - 0.13f); lineTo(0.95f, to); lineTo(0.80f, to + 0.13f) },
            Color.White, style = outline(0.085f),
        )
    }
    if (on) drawCircle(Color.White, 0.055f, Offset(0.5f, 0.93f))
}

/** A plain music note, for when there's no album art. */
private fun DrawScope.note() {
    val s = size.minDimension
    drawOval(Color.White, Offset(s * 0.12f, s * 0.66f), Size(s * 0.38f, s * 0.28f))
    drawRect(Color.White, Offset(s * 0.41f, s * 0.08f), Size(s * 0.09f, s * 0.72f))
    drawRect(Color.White, Offset(s * 0.41f, s * 0.08f), Size(s * 0.40f, s * 0.16f))
}

private fun clock(ms: Long): String {
    val seconds = ms / 1000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

private fun openPlayer(context: Context, track: Track?) {
    // Whatever is playing, or YouTube Music when nothing is.
    val intent = context.packageManager.getLaunchIntentForPackage(track?.packageName ?: YT_MUSIC) ?: return
    context.startActivity(intent)
}
