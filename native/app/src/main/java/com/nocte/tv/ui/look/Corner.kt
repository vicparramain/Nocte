package com.nocte.tv.ui.look

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * The status corner's pieces (ui/StatusCorner.kt; the household, 29 December 2026): one strip of the app's one glass
 * ([glass], the kit's rounded square, [BUTTON_RADIUS]) [Corner.H] high, its pieces side by side on it, each taking the
 * focus inside it, concentric with it ([CornerPiece]). Its words are the kit's ink on the glass, whose test keeps them
 * legible over a white page in every theme (GlassTest): the time and the words primary, the weather's line secondary.
 */
object Corner {
    /** The strip's height: the time over the weather, and their room. */
    const val H = 104
    /** A piece's sides inside the strip. */
    const val SIDE = 24
    /** The song's name ends in an ellipsis at this width. */
    const val SONG_W = 300
    /** An icon before a piece's words, and the gap after it. */
    const val ICON = 26
    const val ICON_GAP = 12

    /** The time (42, bold, figures tabular), the weather's line (22, semibold, white 80 %) and its glyph, and a piece's words. */
    val TIME = Type.cornerTime.copy(shadow = null)
    val WEATHER = Type.cornerWeather.copy(shadow = null)
    val WEATHER_INK = Ink.high
    val WORDS = inter(24, 700, Look.Dark.text, tracking = -.01f)
}

/**
 * The strip, its right end still where it stands ([modifier] places it): it grows leftwards and shrinks back as its
 * pieces come and go, along Motion's glide (at once with Menos animaciones).
 */
@Composable
fun CornerStrip(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier
        .glass(BUTTON_RADIUS.dp)
        .animateContentSize(Motion.glide())
        .height(Corner.H.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically,
        content = content)
}

/**
 * One of the strip's pieces: its [content] between its sides, its focus [p] (read where it is drawn) inside the strip,
 * [ON_INSET] in from its own box and the strip's radius less it ([insideGlass]): no growth, no glow cast past the strip.
 */
@Composable
fun CornerPiece(p: () -> Float, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier
        .fillMaxHeight()
        .drawBehind { insideGlass(insideLight(0f, size.width, size.height, ON_INSET.dp.toPx(), BUTTON_RADIUS.dp.toPx()), p()) }
        .padding(horizontal = Corner.SIDE.dp), verticalAlignment = Alignment.CenterVertically, content = content)
}

/** ¿Qué vemos?'s face: the spark and its words. */
@Composable
fun RowScope.CornerAskFace(words: String) {
    BarGlyph(Icons.spark, Corner.ICON.dp, Look.Dark.text)
    Spacer(Modifier.width(Corner.ICON_GAP.dp))
    BasicText(words, style = Corner.WORDS, maxLines = 1)
}

/** The music's face: its bars, moving while it plays (quiet while it waits paused), and the song's name in one line. */
@Composable
fun RowScope.CornerMusicFace(name: String, playing: Boolean) {
    PlayingBars(Corner.ICON.dp, if (playing) Look.Dark.text else Look.Dark.meta, moving = playing)
    Spacer(Modifier.width(Corner.ICON_GAP.dp))
    BasicText(name, style = Corner.WORDS, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = Corner.SONG_W.dp))
}

/** The time over the weather ([sky]'s glyph and its [degrees], where a forecast is known), at the strip's right end. */
@Composable
fun CornerClockFace(time: String, sky: ImageVector?, degrees: String?) {
    Column(horizontalAlignment = Alignment.End) {
        BasicText(time, style = Corner.TIME, maxLines = 1)
        if (sky != null && degrees != null) Row(Modifier.padding(top = Space.S4.dp), verticalAlignment = Alignment.CenterVertically) {
            BarGlyph(sky, Corner.ICON.dp, Corner.WEATHER_INK)
            Spacer(Modifier.width(Space.S8.dp))
            BasicText(degrees, style = Corner.WEATHER, maxLines = 1)
        }
    }
}

/** The strip at still focuses (the kit's shots): [pieces] each with its focus. */
@Composable
internal fun CornerStripFace(pieces: List<Pair<Float, @Composable RowScope.() -> Unit>>, modifier: Modifier = Modifier) {
    CornerStrip(modifier) {
        for ((p, face) in pieces) CornerPiece({ p }, content = face)
    }
}
