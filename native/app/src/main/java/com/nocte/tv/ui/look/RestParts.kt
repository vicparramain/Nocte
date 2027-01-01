package com.nocte.tv.ui.look

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/*
 * The screen at rest: the screensaver's two scenes, the desktop at rest (its landscape alone and a small hour, once its pieces
 * have lifted off: Stones.kt; 30 December 2026) and Galería (a pick of Inicio over the whole screen, dimmed).
 * Galería at rest is the night's in Noche and in Día alike, and a photo the phone sent lies on the night's ground too.
 */

/**
 * A scene at rest in Noche, the household's accent kept: the kit's palette and its words with it ([Brisa.use]), and the
 * look that was there back as the scene goes (the preview inside Nocte, over a screen in Día).
 */
@Composable
fun RestNight(content: @Composable () -> Unit) {
    val look = LocalLook.current
    val night = remember(look) { if (look.light) Look(Variant.NOCHE, look.accentChoice) else look }
    Brisa.use(night)
    DisposableEffect(look) { onDispose { Brisa.use(look) } }
    CompositionLocalProvider(LocalLook provides night) {
        BrisaGround()
        content()
    }
}

/** The ground round a picture that does not fill the screen: the night's deepest. */
fun Modifier.pictureGround(): Modifier = background(Look.Night.deep)

/** Where a scene at rest stands, in board pixels (board 30). */
object RestGrid {
    /** The clock's foot over the screen's. */
    const val FOOT = 120
    /** The time's size (Galería's, the desktop's). */
    const val TIME_OVER = 176
    /** The song's line, and the credit's at the other side. */
    const val WORDS_W = 600
    const val CREDIT_W = 720
    /** The desktop at rest: its hour's foot over the screen's. */
    const val HOUR_FOOT = 84
    /** Buenos días' top (docs/brisa: buenos-dias). */
    const val MORNING_TOP = 300
}

/** One line of Buenos días: its [icon], what it tells and, quieter, a few [words] more. */
class MorningLine(val icon: ImageVector, val name: String, val words: String?)

/**
 * Buenos días over the landscape: the greeting large, the [day] and the hour, then its [lines]; each comes a little after the one
 * over it as [shows] goes from 0 to 1, read where it draws.
 */
@Composable
fun MorningWords(greeting: String, day: String, lines: List<MorningLine>, shows: () -> Float, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val styles = remember(look) {
        listOf(inter(GREETING, 800, look.text, line = GREETING, tracking = -.04f), inter(32, 620, look.body, line = 40),
            inter(27, 620, look.text, line = 34), inter(27, 520, look.body, line = 34))
    }
    fun Modifier.comes(turn: Int) = graphicsLayer {
        val p = (shows() * (1f + COMES_STEP * (lines.size + 1)) - COMES_STEP * turn).coerceIn(0f, 1f)
        alpha = p
        translationY = COMES_FROM.dp.toPx() * Motion.moves * (1f - p) * (1f - p)
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
    Column(modifier) {
        BasicText(greeting, Modifier.asTallAs(GREETING.dp).comes(0).graphicsLayer { translationX = -GREETING_BEARING.dp.toPx() }, style = styles[0], maxLines = 1, softWrap = false)
        BasicText(day, Modifier.padding(top = 18.dp).comes(1), style = styles[1], maxLines = 1, softWrap = false)
        Column(Modifier.padding(top = 52.dp), Arrangement.spacedBy(Space.S20.dp)) {
            lines.forEachIndexed { index, line ->
                Row(Modifier.comes(index + 2), Arrangement.spacedBy(Space.S16.dp), Alignment.CenterVertically) {
                    BarGlyph(line.icon, 32.dp, Brisa.accent)
                    BasicText(line.name, Modifier.widthIn(max = MORNING_NAME_W.dp), style = styles[2], maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    if (line.words != null) BasicText(line.words, style = styles[3], maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/**
 * As tall as its line and no more, its ink centred in it, as the boards' type stands: Compose leaves room over and under the
 * letters of a line set tighter than they are.
 */
private fun Modifier.asTallAs(line: Dp) = layout { measurable, constraints ->
    val piece = measurable.measure(constraints)
    val height = line.roundToPx()
    layout(piece.width, height) { piece.place(0, (height - piece.height) / 2) }
}

private const val GREETING = 150
private const val GREETING_BEARING = 7
private const val COMES_STEP = .16f
private const val COMES_FROM = 26
private const val MORNING_NAME_W = 760

/**
 * How the big clock is cut, on the screen at rest ([REST], board 30) and on the desktop ([DESK], docs/brisa/escritorio.py): the
 * time's tracking and its first figure's bearing, and the line under it: how far, its size, its height, its weight, its glyph.
 */
enum class ClockCut(internal val tracking: Float, internal val bearing: Float, internal val under: Int, internal val line: Int,
                    internal val lineHeight: Int, internal val weight: Int, internal val glyph: Int) {
    REST(-.03f, .025f, Space.S40, 30, 40, 600, 32),
    DESK(-.035f, .03f, 26, 28, 36, 620, 30),
}

/**
 * The clock of a screen at rest and of the desktop ([cut]): the time, [size] high in the brand's weight, and under it one line, the day, the sky's
 * glyph, the degrees and what the sky is like; under that the song that plays, its bars in the accent.
 */
@Composable
fun RestClock(time: String, day: String, sky: ImageVector?, weather: String, modifier: Modifier = Modifier, size: Int = RestGrid.TIME_OVER,
              song: String? = null, playing: Boolean = false, cut: ClockCut = ClockCut.REST) {
    val look = LocalLook.current
    val (large, line) = remember(size, look, cut) {
        inter(size, 800, look.text, line = (size * TIME_LINE).roundToInt(), tracking = cut.tracking, tabular = true) to
            inter(cut.line, cut.weight, look.body, line = cut.lineHeight)
    }
    Column(modifier) {
        // The first figure's ink at the margin, as the line's under it
        BasicText(time, Modifier.onItsBaseline().graphicsLayer { translationX = -(size * cut.bearing).dp.toPx() }, style = large, maxLines = 1, softWrap = false)
        Row(Modifier.padding(top = (cut.under + size * TIME_FOOT).dp), Arrangement.spacedBy(LINE_GAP.dp), Alignment.CenterVertically) {
            if (day.isNotEmpty()) RestWords(day, line)
            if (sky != null) {
                if (day.isNotEmpty()) Spacer(Modifier.size(LINE_DOT.dp).drawBehind { drawCircle(look.body, alpha = .5f) })
                BarGlyph(sky, cut.glyph.dp, look.body)
                RestWords(weather, line)
            }
        }
        if (song != null) Row(Modifier.padding(top = Space.S20.dp), Arrangement.spacedBy(Space.S16.dp), Alignment.CenterVertically) {
            PlayingBars(26.dp, if (playing) look.accentNight else look.body, moving = playing)
            RestWords(song, line, Modifier.widthIn(max = RestGrid.WORDS_W.dp))
        }
    }
}

@Composable
private fun RestWords(words: String, style: TextStyle, modifier: Modifier = Modifier) =
    BasicText(words, modifier, style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)

/** As high as from its top to its baseline: a figure has nothing under it, so the line below is measured from its foot. */
private fun Modifier.onItsBaseline() = layout { measurable, constraints ->
    val placed = measurable.measure(constraints)
    layout(placed.width, placed[FirstBaseline]) { placed.place(0, 0) }
}

private const val TIME_LINE = .86f
/** The board's line box under the baseline: half of .86 less the middle of the font's ascent and descent (1.038, .222). */
private const val TIME_FOOT = .022f
private const val LINE_GAP = 14
private const val LINE_DOT = 6

/**
 * Galería's picture: [picture] over the whole screen under a picture's own shade ([pictureShade]), the night coming
 * over the whole of it as [rest] goes from 0 to 1, read where it draws: a plain colour, cheap over the whole screen.
 */
@Composable
fun RestPicture(rest: () -> Float, picture: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), content = picture)
    Spacer(Modifier.fillMaxSize().pictureShade().drawBehind { drawRect(Look.Night.deep, alpha = DIM * rest()) })
}

private const val DIM = .30f

/** What the picture at rest is (its name and year), quiet, in one line clear of the clock. */
@Composable
fun RestCredit(words: String, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    RestWords(words, remember(look) { inter(ClockCut.REST.line, ClockCut.REST.weight, look.body, line = ClockCut.REST.lineHeight) }, modifier.widthIn(max = RestGrid.CREDIT_W.dp))
}

/**
 * The desktop at rest (Escritorio): the hour, small, at the foot's left over the landscape, and beside it the [sky]'s glyph and the
 * [degrees], while they are known; coming and going by [shows].
 */
@Composable
fun RestHour(time: String, shows: () -> Float, modifier: Modifier = Modifier, sky: ImageVector? = null, degrees: String = "") {
    val look = LocalLook.current
    // Over the landscape as the desktop's clock is: the look's own tone, with a soft shadow under Noche's white
    val (large, small) = remember(look) {
        listOf(inter(HOUR, 780, look.text, line = HOUR, tracking = -.03f, tabular = true), inter(HOUR_SKY, 680, look.text, line = HOUR_SKY, tabular = true))
            .map { if (look.light) it else it.copy(shadow = Shadow(Color(0x73000000), Offset(0f, 2f), 18f)) }
    }
    Row(modifier.graphicsLayer {
        alpha = HOUR_INK * shows()
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }, verticalAlignment = Alignment.CenterVertically) {
        BasicText(time, style = large, maxLines = 1, softWrap = false)
        if (sky != null) {
            BarGlyph(sky, HOUR_GLYPH.dp, look.text, Modifier.padding(start = HOUR_GAP.dp, end = Space.S12.dp))
            BasicText(degrees, style = small, maxLines = 1, softWrap = false)
        }
    }
}

private const val HOUR = 84
private const val HOUR_SKY = 44
private const val HOUR_GLYPH = 48
private const val HOUR_GAP = 32
private const val HOUR_INK = .92f

/**
 * Buenas noches (docs/brisa: buenas-noches): on the darkest night, the brand's mark, its light covered little by little as
 * [closing] goes from 0 to 1 (read where it draws), what is said, how long there is ([line]) and the key that takes it back
 * ([keys]). It stands in [RestNight]: the night's words in both variants.
 */
@Composable
fun GoodNightFace(title: String, line: String, keys: String, closing: () -> Float) {
    Box(Modifier.fillMaxSize().background(Look.Night.last), contentAlignment = Alignment.TopCenter) {
        // The light's own middle on the screen's, as the board's: the mark's box holds the night at its left too
        val k = GOOD_NIGHT_LIGHT / (2 * BrandMark.LIGHT_R)
        NocteMark((BrandMark.BOX * k).dp, Modifier.padding(top = GOOD_NIGHT_TOP.dp)
            .offset(x = (((BrandMark.BOX_X + BrandMark.BOX / 2) - BrandMark.LIGHT_X) * k).dp), night = Look.Night.last, closing = closing)
        Column(Modifier.padding(top = GOOD_NIGHT_WORDS.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(title, Modifier.asTallAs(GOOD_NIGHT_TITLE.dp), style = Type.placeTitle, maxLines = 1)
            BasicText(line, Modifier.padding(top = Space.S12.dp), style = Type.facts, maxLines = 1)
            KeyCaps(keys, Modifier.padding(top = GOOD_NIGHT_KEYS.dp), centred = true)
        }
    }
}

private const val GOOD_NIGHT_LIGHT = 200
private const val GOOD_NIGHT_TOP = 400
private const val GOOD_NIGHT_WORDS = 670
/** Type.placeTitle's own line. */
private const val GOOD_NIGHT_TITLE = 52
private const val GOOD_NIGHT_KEYS = 44
