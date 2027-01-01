package com.nocte.tv.ui.look

import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * The status corner's pieces (ui/StatusCorner.kt; the household, 29 December 2026): one low strip, a solid piece
 * ([glass], the kit's rounded square, [BUTTON_RADIUS]) [Corner.H] high in the free band at the top (the household: «en
 * horizontal para ocupar hueco libre arriba ... y así que haya aire»), its pieces side by side on it, each taking the
 * focus inside it, concentric with it ([CornerPiece]). Its words are the kit's ink on the glass, whose test keeps them
 * legible over a white page in every theme (GlassTest): the time and the words primary, the weather's line secondary.
 */
object Corner {
    /** The strip's height: one line, the weather beside the time, and its room. */
    const val H = 64
    /** A piece's sides inside the strip (the board's .cp: 22 before its icon, 26 after its words), its bars' height. */
    const val START = 22
    const val END = 26
    const val BARS = 30

    /** The time (34, bold, figures tabular), the weather (23, semibold, the body's tone) and its glyph, a piece's words. */
    val TIME get() = Type.cornerLine
    val WEATHER get() = Type.cornerWeather.copy(shadow = null)
    val WEATHER_INK get() = Ink.high
}

/**
 * How far the page on top has risen (px): the status corner belongs to the page's top, so it rises with a head that glides
 * to its rows (the ficha) and never stands over what scrolls; where the head stays (Inicio), nothing. A page gives its own
 * reading while it is on top ([follow]), read where the corner draws.
 */
object CornerRise {
    private var rise by mutableStateOf<() -> Float>({ 0f })

    /** How far now: read where the corner is placed, so the page's scroll moves it frame by frame and composes nothing. */
    fun now(): Float = rise()

    /** The corner rises with [reading] while the page that gives it is on top; [DisposableEffect] keeps it its own. */
    @Composable
    fun follow(on: Boolean, reading: () -> Float) {
        DisposableEffect(on, reading) {
            if (on) rise = reading
            onDispose { if (rise === reading) rise = { 0f } }
        }
    }

    /** Over the first this many board pixels of the page's rise the corner fades out whole: never a sliver cut by the edge. */
    const val FADE = 48
}

/** The status corner's layer rising with the page on top ([CornerRise]), fading as it goes, gone before the screen's edge cuts it. */
fun Modifier.cornerRise(): Modifier = graphicsLayer {
    val rise = CornerRise.now()
    translationY = -rise
    alpha = (1f - rise / CornerRise.FADE.dp.toPx()).coerceIn(0f, 1f)
    compositingStrategy = pageFade
}

/**
 * The pieces beside the clock (Brisa's .cp, board 15 «Junto al reloj»): each a piece of its own ([CornerPiece]),
 * [CAPSULE_GAP] apart, their right end still where it stands ([modifier] places it). Nothing clips them: a focused piece's
 * ring and glow reach past its edge (a size animation's clip cut them).
 */
@Composable
fun CornerStrip(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier
        .height(CAPSULE_H.dp), horizontalArrangement = Arrangement.spacedBy(CAPSULE_GAP.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically, content = content)
}

/** The focus of the piece a face stands in, read where the face draws (its icon's tone). */
private val LocalPieceLit = staticCompositionLocalOf<() -> Float> { { 0f } }

/**
 * One piece beside the clock: Brisa's .cp ([capsuleFace]: 64 high, corners 18, the surface and E1; focused, the kit's piece
 * focus), its [content] 22 from its left and 26 from its right; its focus [p] read where it is drawn.
 */
@Composable
fun CornerPiece(p: () -> Float, modifier: Modifier = Modifier, start: Int = Corner.START, end: Int = Corner.END,
                content: @Composable RowScope.() -> Unit) {
    CompositionLocalProvider(LocalPieceLit provides p) {
        Row(modifier
            .fillMaxHeight()
            .capsuleFace(p)
            .padding(start = start.dp, end = end.dp), verticalAlignment = Alignment.CenterVertically,
            content = content)
    }
}

/**
 * The music's face: its bars (24, in the accent and moving while it plays; paused, still and in the third tone) and the
 * song's name alone, in one line ending in an ellipsis at [CAPSULE_WORDS_MAX].
 */
@Composable
fun RowScope.CornerMusicFace(name: String, playing: Boolean) {
    PlayingBars(Corner.BARS.dp, if (playing) Brisa.accent else Brisa.look.meta, moving = playing)
    Spacer(Modifier.width(CAPSULE_ICON_GAP.dp))
    BasicText(name, style = Type.capsule, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = CAPSULE_WORDS_MAX.dp))
}

/**
 * A notice's face, one more piece at the corner's left end (docs/brisa: aviso-esquina, kit-avisos): its [icon] in a box of the
 * accent (the danger's red where it warns, [alert]), its [name] and a few quiet [words]. The name ends in an ellipsis past
 * [CAPSULE_WORDS_MAX], sooner where a song shares the corner ([tight]), so the page's own line keeps its place.
 */
@Composable
fun RowScope.CornerNoticeFace(icon: ImageVector, name: String, words: String, alert: Boolean = false, tight: Boolean = false) {
    val look = Brisa.look
    Box(Modifier.size(NoticeSpot.BOX.dp).background(if (alert) look.danger else Brisa.accent, RoundedCornerShape(NoticeSpot.RADIUS.dp)),
        contentAlignment = Alignment.Center) { Icon(icon, if (alert) Color.White else look.onAccent, CAPSULE_ICON.dp) }
    Spacer(Modifier.width(NoticeSpot.GAP.dp))
    BasicText(name, style = Type.capsule, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = (if (tight) NoticeSpot.NAME_TIGHT else CAPSULE_WORDS_MAX).dp))
    Spacer(Modifier.width(NoticeSpot.GAP.dp))
    BasicText(words, style = Type.capsuleQuiet, maxLines = 1)
}

/** A notice's numbers: its sides (its box first), the box, between its parts. */
object NoticeSpot {
    const val START = 10
    const val END = 24
    const val BOX = 44
    const val RADIUS = 12
    const val GAP = 14
    const val NAME_TIGHT = 200
}

/**
 * The weather ([sky]'s glyph and its [degrees], where a forecast is known), quieter, then the time, on one line, 20 apart
 * (the household, 29 December 2026): the time stays where it is whether a forecast shows or not.
 */
@Composable
fun RowScope.CornerClockFace(time: String, sky: ImageVector?, degrees: String?) {
    if (sky != null && degrees != null) {
        val lit = LocalPieceLit.current
        Icon(sky, { lerp(Corner.WEATHER_INK, Brisa.accent, lit()) }, CAPSULE_ICON.dp)
        Spacer(Modifier.width(WEATHER_GAP.dp))
        BasicText(degrees, style = Corner.WEATHER, maxLines = 1)
        Spacer(Modifier.width(Space.S20.dp))
    }
    BasicText(time, style = Corner.TIME, maxLines = 1)
}

/** Between the sky and its degrees. */
private const val WEATHER_GAP = 10

/** The strip at still focuses (the kit's shots): [pieces] each with its focus. */
@Composable
internal fun CornerStripFace(pieces: List<Pair<Float, @Composable RowScope.() -> Unit>>, modifier: Modifier = Modifier) {
    CornerStrip(modifier) {
        for ((p, face) in pieces) CornerPiece({ p }, content = face)
    }
}
