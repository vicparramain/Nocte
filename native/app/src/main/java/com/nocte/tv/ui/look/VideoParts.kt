package com.nocte.tv.ui.look

import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlinx.coroutines.android.awaitFrame
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.AnimatedVisibilityScope
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/*
 * What stands over a video (Brisa's boards 22 and 23; native/docs/look.md), the same over a film, a channel, a trailer, a
 * podcast's episode or a game: the shade that keeps its words readable, the words, always white as they lie on the picture,
 * the timeline, and the one panel every list opens in.
 *
 * The Streamer cannot blur playing video, so nothing here is glass: a panel is Brisa's solid surface floating over the
 * picture, and a shade a line of pixels baked once and stretched (a full-screen gradient drawn live cost its GPU 30 ms a
 * frame). What moves with the film (the bar, its times) is read where it is drawn: nothing composes while it plays.
 */

/** Where things stand over a video, in board pixels (board 23's and 22's own, on the whole 1920 x 1080). */
object VideoGrid {
    /** The words, the bar and the controls: this far from the screen's sides, and the bar's length between them. */
    const val SIDE = PageGrid.RIGHT
    /** The tag at the top left, and the clock at the top right. */
    const val TAG_TOP = 44
    const val CLOCK_TOP = 40
    /** The foot's block, from the bottom up: the controls, the times, the bar, the facts and the title. */
    const val FOOT = 40
    const val GROUP_GAP = 22
    const val TIMES_GAP = 8
    const val BAR_GAP = 22
    const val FACTS_GAP = 10
    /** A button at the right, level with the title («Saltar intro»): its foot this far from the screen's. */
    const val OFFER_FOOT = 278

    /** A panel: how far it floats from the screen's edges, its width and its corners. */
    const val PANEL_OUT = 36
    const val PANEL_W = 600
    const val PANEL_R = 24
    /** Its room over its title and round its rows, and how much further in its words start (a row's own padding). */
    const val PANEL_TOP = 28
    const val PANEL_PAD = Space.S16
    const val PANEL_INSET = Space.S24
    /** Where a panel's words start and end, from its edges: its rows' own. */
    const val PANEL_WORDS = PANEL_PAD + PANEL_INSET
    /** What a panel takes of the screen from its side: what plays under it keeps clear of this. */
    const val PANEL_SPAN = PANEL_OUT + PANEL_W
    /** A picture at a row's start: a still, a channel's face (16:9), someone's photo (round). */
    const val STILL_W = 112
    const val STILL_H = 63
    const val FACE = 64

    /** A notice at the foot's right (what comes next): as far from the edges as a panel, its room and its picture's. */
    const val NOTICE_W = 848
    const val NOTICE_PAD = 22
    const val NOTICE_PIC_W = 288
    const val NOTICE_PIC_H = 162
    /** What a notice takes of the screen from its right: the subtitles keep clear of this. */
    const val NOTICE_SPAN = PANEL_OUT + NOTICE_W
}

// ----- the shades ----------------------------------------------------------------------------------------------------

/** The shades' pictures, one per gradient and length: a few, each a single line of pixels. */
internal object Shades {
    private data class Key(val length: Int, val vertical: Boolean, val stops: List<Pair<Float, Color>>)

    private val made = HashMap<Key, ImageBitmap>()

    /** [stops] (where, 0 to 1, and the colour there) along [length] pixels, down ([vertical]) or across. */
    @Synchronized
    fun line(length: Int, vertical: Boolean, stops: List<Pair<Float, Color>>): ImageBitmap =
        made.getOrPut(Key(length, vertical, stops)) {
            val bitmap = if (vertical) Bitmap.createBitmap(1, length, Bitmap.Config.ARGB_8888)
                else Bitmap.createBitmap(length, 1, Bitmap.Config.ARGB_8888)
            val end = length.toFloat()
            val paint = Paint(Paint.DITHER_FLAG).apply {
                shader = LinearGradient(0f, 0f, if (vertical) 0f else end, if (vertical) end else 0f,
                    stops.map { it.second.toArgb() }.toIntArray(), stops.map { it.first }.toFloatArray(), Shader.TileMode.CLAMP)
            }
            Canvas(bitmap).drawRect(0f, 0f, if (vertical) 1f else end, if (vertical) end else 1f, paint)
            bitmap.prepareToDraw()
            bitmap.asImageBitmap()
        }

    /** Where [stops] have any colour, 0 to 1: a shade is drawn there alone, so its clear middle costs the GPU nothing. */
    fun spans(stops: List<Pair<Float, Color>>): List<Pair<Float, Float>> {
        val spans = ArrayList<Pair<Float, Float>>()
        for (i in 0 until stops.size - 1) {
            val (from, first) = stops[i]
            val (to, last) = stops[i + 1]
            if (to <= from || (first.alpha <= 0f && last.alpha <= 0f)) continue
            val before = spans.lastOrNull()
            if (before != null && before.second == from) spans[spans.lastIndex] = before.first to to else spans += from to to
        }
        return spans
    }
}

/**
 * This piece's shade: [stops] down it ([vertical]) or across it, baked at the piece's own pixels ([Shades]) and drawn
 * stretched where it has any colour, at [alpha] read where it draws.
 */
internal fun Modifier.bakedShade(vertical: Boolean, stops: List<Pair<Float, Color>>, alpha: () -> Float = ALL): Modifier =
    drawWithCache {
        val w = size.width.roundToInt().coerceAtLeast(1)
        val h = size.height.roundToInt().coerceAtLeast(1)
        val length = if (vertical) h else w
        val picture = Shades.line(length, vertical, stops)
        val parts = Shades.spans(stops).map { (from, to) ->
            val start = floor(from * length).toInt()
            start to (ceil(to * length).toInt().coerceAtMost(length) - start)
        }
        onDrawBehind {
            val a = alpha().coerceAtMost(1f)
            if (a <= .01f) return@onDrawBehind
            for ((start, long) in parts) {
                val at = if (vertical) IntOffset(0, start) else IntOffset(start, 0)
                drawImage(picture, srcOffset = at, srcSize = if (vertical) IntSize(1, long) else IntSize(long, 1),
                    dstOffset = at, dstSize = if (vertical) IntSize(w, long) else IntSize(long, h), alpha = a,
                    filterQuality = FilterQuality.Low)
            }
        }
    }

private val ALL = { 1f }

/** The black a video plays on, and what waits for one stands on. */
fun Modifier.videoGround(): Modifier = background(Look.Player.night)

/** The shade under the words over a video, top and foot (board 23): .35 to clear at 22 %, clear to 46 %, .86 at its foot. */
fun Modifier.videoShade(alpha: () -> Float = ALL): Modifier = bakedShade(true, VIDEO_SHADE, alpha)

/** The shade under a panel over a video (board 22): clear to 30 % of the way to it, .4 at the edge it floats by. */
fun Modifier.panelShade(side: PanelSide = PanelSide.RIGHT, alpha: () -> Float = ALL): Modifier =
    bakedShade(side == PanelSide.FOOT, if (side == PanelSide.LEFT) PANEL_SHADE_LEFT else PANEL_SHADE, alpha)

/** The shade under what plays' name alone, at the top beside a panel: the video's own shade's top ([videoShade]). */
fun Modifier.topShade(alpha: () -> Float = ALL): Modifier = bakedShade(true, TOP_SHADE, alpha)

/**
 * The shade under the words on a picture that fills the screen (board 05: the player's end): the video's own at its top and
 * foot, and a second one from the left, where the words stand.
 */
fun Modifier.pictureShade(alpha: () -> Float = ALL): Modifier = videoShade(alpha).bakedShade(false, PICTURE_SHADE, alpha)

/**
 * The shade over a video left paused, under the pause's words (the user, 31 December 2026: «me gustaría dejar el vídeo pero
 * un poco dimmed para que se lea bien»): the whole frame a third darker, deeper at its foot and a little at the left, where
 * the words stand, so a bright scene reads too and still tells where it was left. The even dim is in the shade down the
 * frame: nothing the size of the screen is drawn for it alone.
 */
fun Modifier.pausedShade(alpha: () -> Float = ALL): Modifier =
    bakedShade(true, PAUSED_SHADE, alpha).bakedShade(false, PAUSED_LEFT, alpha)

private val VIDEO_SHADE = listOf(0f to Color.Black.copy(alpha = .35f), .22f to Color.Transparent, .46f to Color.Transparent,
    1f to Color.Black.copy(alpha = .86f))
private val PAUSED_SHADE = listOf(0f to Color.Black.copy(alpha = .56f), .22f to Color.Black.copy(alpha = .34f),
    .46f to Color.Black.copy(alpha = .34f), 1f to Color.Black.copy(alpha = .9f))
private val PAUSED_LEFT = listOf(0f to Color.Black.copy(alpha = .46f), .36f to Color.Black.copy(alpha = .3f),
    .74f to Color.Transparent, 1f to Color.Transparent)
private val TOP_SHADE = listOf(0f to Color.Black.copy(alpha = .35f), .22f to Color.Transparent, 1f to Color.Transparent)
private val PANEL_SHADE = listOf(0f to Color.Transparent, .3f to Color.Transparent, 1f to Color.Black.copy(alpha = .4f))
private val PICTURE_SHADE = listOf(0f to Color.Black.copy(alpha = .66f), .36f to Color.Black.copy(alpha = .46f),
    .74f to Color.Transparent, 1f to Color.Transparent)
private val PANEL_SHADE_LEFT = listOf(0f to Color.Black.copy(alpha = .4f), .7f to Color.Transparent, 1f to Color.Transparent)

// ----- the words -----------------------------------------------------------------------------------------------------

/**
 * The words over a video (board 23), white in both variants as they lie on the picture, over the video's shade
 * ([videoShade]) and with a picture's words' own soft shadow ([Type.onArt]), so they read over snow too.
 */
object VideoWords {
    private val WHITE = Color.White
    private val shade = Type.onArt.shadow

    /** What plays, where it has no logo: 56/800. Its facts under it: 26/540, .78. */
    val title = inter(56, 800, WHITE, line = 56, tracking = -.03f).copy(shadow = shade)
    val facts = inter(26, 540, WHITE.copy(alpha = .78f), line = 34).copy(shadow = shade)
    /** The clock (32/760), and the line under it («Acaba a las 22:44»: 20/600, .75), any small line over a video too. */
    val clock = inter(32, 760, WHITE, tabular = true).copy(shadow = shade)
    val line = inter(20, 600, WHITE.copy(alpha = .75f), line = 26, tabular = true).copy(shadow = shade)
    /** The times under the bar: where it is (21/620), and what is left (.7). */
    val time = inter(21, 620, WHITE, tabular = true).copy(shadow = shade)
    val left = inter(21, 620, WHITE.copy(alpha = .7f), tabular = true).copy(shadow = shade)
    /** A name over a part of the bar («Intro», «Créditos en 1:12»: board 16's 18/600). */
    val label = inter(18, 600, WHITE.copy(alpha = .75f), line = 22, tabular = true).copy(shadow = shade)
    /** On a picture that fills the screen: what it is, in capitals (the eyebrow's 20/780), and the plot (the body's 24/500). */
    val eyebrow = inter(20, 780, WHITE.copy(alpha = .75f), line = 24, tracking = .15f).copy(shadow = shade)
    val plot = inter(24, 500, WHITE.copy(alpha = .82f), line = 34).copy(shadow = shade)
    /** A question on it (the end's «¿Qué te ha parecido?»: a section's 30/740), and a card's words there ([VideoCard]). */
    val question = inter(30, 740, WHITE, line = 36, tracking = -.01f).copy(shadow = shade)
    val cardName = inter(22, 680, WHITE, line = 28).copy(shadow = shade)
    val cardLine = inter(21, 540, WHITE.copy(alpha = .78f), line = 26).copy(shadow = shade)
}

/** What a picture's words are, over them («ESTÁS VIENDO»): the eyebrow, white as it lies on a picture. */
@Composable
fun VideoCaps(text: String, modifier: Modifier = Modifier) = BasicText(text.uppercase(java.util.Locale.ROOT), modifier,
    style = VideoWords.eyebrow, maxLines = 1, overflow = TextOverflow.Ellipsis)

/** What plays, by its name (board 23): one line, ending on a word where it does not fit. */
@Composable
fun VideoTitle(name: String, modifier: Modifier = Modifier) = WordLine(name, VideoWords.title, modifier) { VideoWords.title.color }

/** The facts under it: «T1 · E2 · Las luciérnagas», a film's year, a programme's hours. */
@Composable
fun VideoFacts(facts: String, modifier: Modifier = Modifier) = WordLine(facts, VideoWords.facts, modifier) { VideoWords.facts.color }

/** A small line over a video: how long the intro still is, what waits. [icon] before it where it has one. */
@Composable
fun VideoLine(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, VideoWords.line.color, VIDEO_LINE_ICON.dp)
            Spacer(Modifier.width(Space.S8.dp))
        }
        BasicText(text, style = VideoWords.line, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private const val VIDEO_LINE_ICON = 22

/**
 * The time at the top right over a video and, under it, when what plays ends ([line]: «Acaba a las 22:44»). [sleep], the
 * minutes the Temporizador has left, before the time with its moon.
 */
@Composable
fun BoxScope.VideoClock(time: String, line: String?, modifier: Modifier = Modifier, sleep: String? = null) {
    Column(modifier.align(Alignment.TopEnd).padding(top = VideoGrid.CLOCK_TOP.dp, end = VideoGrid.SIDE.dp),
        horizontalAlignment = Alignment.End) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (sleep != null) VideoLine(sleep, Modifier.padding(end = Space.S20.dp), Icons.moon)
            BasicText(time, style = VideoWords.clock, maxLines = 1)
        }
        if (line != null) VideoLine(line)
    }
}

// ----- the timeline --------------------------------------------------------------------------------------------------

/** A part of what plays on its bar (the intro, the recap, the credits), from 0 to 1. */
data class VideoPart(val from: Float, val to: Float)

/**
 * How far a video is (boards 23 and 16): a pill 8 high, the accent as far as it has [played] over what is [loaded], over a
 * white track, its [parts] marked on it and its chapters cut into it ([marks]), and a white knob of 26 where it stands. The
 * same in Noche and Día, as it lies on a picture. Every number is read where it draws, so the film moves it and nothing
 * composes; the bar's own [focus] lights its knob as the slider's ([Slider]). [knob] false for a bar that only tells (a
 * channel's programme). It is [TIMELINE_H] high, its pill [TIMELINE_TOP] down, its knob's room.
 */
@Composable
fun VideoTimeline(played: () -> Float, modifier: Modifier = Modifier, loaded: () -> Float = NONE, focus: () -> Float = NONE,
                  parts: List<VideoPart> = emptyList(), marks: List<Float> = emptyList(), knob: Boolean = true) {
    Spacer(modifier.fillMaxWidth().height(TIMELINE_H.dp).drawBehind {
        val top = TIMELINE_TOP.dp.toPx()
        val bar = TIMELINE_BAR.dp.toPx()
        val corner = CornerRadius(bar / 2f)
        fun span(from: Float, to: Float, color: Color) {
            val x = size.width * from.coerceIn(0f, 1f)
            val long = size.width * to.coerceIn(0f, 1f) - x
            if (long > 0f) drawRoundRect(color, Offset(x, top), Size(maxOf(long, bar), bar), corner)
        }
        span(0f, 1f, TIMELINE_TRACK)
        span(0f, loaded(), TIMELINE_LOADED)
        for (part in parts) span(part.from, part.to, TIMELINE_PART)
        val now = played().coerceIn(0f, 1f)
        span(0f, now, FocusLight.color)
        val cut = TIMELINE_CUT.dp.toPx()
        for (mark in marks) if (mark > 0f && mark < 1f) {
            drawRect(TIMELINE_CUT_INK, Offset(size.width * mark - cut / 2f, top), Size(cut, bar))
        }
        if (knob) barKnob(Offset(size.width * now, size.height / 2f), TIMELINE_KNOB.dp.toPx() / 2f, focus(), TIMELINE_SHADE)
    })
}

/** The timeline's box, and in it its pill, its knob and the cut a chapter leaves. */
const val TIMELINE_H = 30
const val TIMELINE_TOP = 11
const val TIMELINE_BAR = 8
private const val TIMELINE_KNOB = 26
private const val TIMELINE_CUT = 3
private const val TIMELINE_SHADE = .4f
private val TIMELINE_TRACK = Color.White.copy(alpha = .28f)
private val TIMELINE_LOADED = Color.White.copy(alpha = .5f)
private val TIMELINE_PART = Color.White.copy(alpha = .34f)
private val TIMELINE_CUT_INK = Color.Black.copy(alpha = .6f)
private val NONE = { 0f }

/**
 * The times under the bar: where it is at its left, [beside] it what the bar says there (the chapter under the knob), and
 * what is left at its right. They compose only when the words change (once a second), whatever [at] and [left] read.
 */
@Composable
fun VideoTimes(at: () -> String, left: () -> String, modifier: Modifier = Modifier,
               beside: (@Composable RowScope.() -> Unit)? = null) {
    val where by rememberUpdatedState(at)
    val rest by rememberUpdatedState(left)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        VideoTime(remember { { where() } }, VideoWords.time)
        Row(Modifier.weight(1f).padding(horizontal = Space.S12.dp), verticalAlignment = Alignment.CenterVertically) {
            beside?.invoke(this)
        }
        VideoTime(remember { { rest() } }, VideoWords.left)
    }
}

@Composable
private fun VideoTime(words: () -> String, style: TextStyle) {
    val shown by remember(words) { derivedStateOf(words) }
    BasicText(shown, style = style, maxLines = 1)
}

/** A name over a part of the bar («Intro»), [TIMELINE_LABEL_GAP] over it. */
@Composable
fun VideoLabel(text: String, modifier: Modifier = Modifier) = BasicText(text, modifier, style = VideoWords.label, maxLines = 1)

/**
 * The name of a [part] of the bar, in the timeline's own box and over its pill (board 16): from where the part starts
 * («Intro»), or with [end] as far as it ends («Créditos en 1:12»), always inside the bar.
 */
@Composable
fun VideoPartLabel(text: String, part: VideoPart, end: Boolean = false) = VideoLabel(text, Modifier.layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    val wide = constraints.maxWidth
    layout(wide, 0) {
        val x = if (end) wide * part.to - placeable.width else wide * part.from
        placeable.place(x.roundToInt().coerceIn(0, maxOf(0, wide - placeable.width)),
            (TIMELINE_TOP - TIMELINE_LABEL_GAP).dp.roundToPx() - placeable.height)
    }
})

const val TIMELINE_LABEL_GAP = 6

// ----- the panel -----------------------------------------------------------------------------------------------------

/** Where a panel floats over a video: at its right, at its left (a channel list), or along its foot (a row of episodes). */
enum class PanelSide { RIGHT, LEFT, FOOT }

/**
 * The panel over a video (board 22): Brisa's floating surface, solid, 600 wide and [VideoGrid.PANEL_OUT] from the screen's
 * edges, corners 24, in its deep shadow. One piece for everything that opens over what plays: audio and subtitles, the
 * episodes, the chapters, the versions, the cast, the facts, the recap, the timer, the offsets, Panel rápido, a channel list.
 * At its top its head ([VideoPanelTitle]), under it its list ([VideoPanelList], [VideoPanelLazyList]) of [VideoPanelSection]s
 * and [VideoPanelRow]s. [side]: along the foot it is as tall as what it holds, else from the top to the foot. No arrow takes
 * the focus out of it: at its edges a row bumps ([bumps]), and Back closes it. [modifier] is its place's (its alignment, its
 * coming and going: [panelComes]), or [settling] its own where it settles over the whole screen; [width], the control centre's own (Panel rápido's tiles).
 */
@Composable
fun VideoPanel(modifier: Modifier = Modifier, side: PanelSide = PanelSide.RIGHT, width: Int = VideoGrid.PANEL_W, settling: Settling? = null, dims: Boolean = true,
               content: @Composable ColumnScope.() -> Unit) {
    Column(modifier
        .focusProperties { onExit = { if (requestedFocusDirection in ARROWS) cancelFocusChange() } }
        .focusGroup()
        .then(if (settling != null) Modifier.settles(settling, VideoGrid.PANEL_R.dp, VideoGrid.PANEL_OUT.dp, dims) else Modifier)
        .padding(VideoGrid.PANEL_OUT.dp)
        .then(if (side == PanelSide.FOOT) Modifier.fillMaxWidth() else Modifier.width(width.dp).fillMaxHeight())
        .glass(VideoGrid.PANEL_R.dp, shown = PANEL_BODY, lifted = settling == null)
        .padding(top = VideoGrid.PANEL_TOP.dp), content = content)
}

/** The panel's body: 97 % of itself, so a breath of the picture stays in it (board 22). */
private val PANEL_BODY = { .97f }

/** The moves of the remote's arrows. */
private val ARROWS = setOf(FocusDirection.Left, FocusDirection.Right, FocusDirection.Up, FocusDirection.Down)

/**
 * A panel coming and going over what plays, in its [AnimatedVisibilityScope]'s time: it fades, sliding a little from its edge
 * (Menos animaciones: only the fade). The fade is on its own draws, so its shadow, which lies past its edges, comes and goes
 * with it: in a layer of its own it was cut at them, and sprang in as the panel settled (the household, 30 December 2026: «los
 * diálogos modales aparecen y desaparecen con sombra errática»).
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun AnimatedVisibilityScope.panelComes(side: PanelSide = PanelSide.RIGHT): Modifier {
    val shown = transition.animateFloat({ Motion.fade(if (targetState == EnterExitState.Visible) Motion.FADE_MS else Motion.PAGE_OUT_MS) },
        label = "panel") { if (it == EnterExitState.Visible) 1f else 0f }
    return Modifier.graphicsLayer {
        alpha = shown.value
        compositingStrategy = pageFade
        val out = (1f - shown.value) * PANEL_SLIDE.dp.toPx() * Motion.moves
        when (side) {
            PanelSide.RIGHT -> translationX = out
            PanelSide.LEFT -> translationX = -out
            PanelSide.FOOT -> translationY = out
        }
    }
}

/** How far a panel slides as it comes. */
private const val PANEL_SLIDE = 48

/**
 * A panel's head: its [title] (32/770) and, where it has one, its [note] under it; [aside] at its end, on the title's line.
 * What follows keeps its own room: a section [SECTION_FIRST] under the title, rows alone [HEAD_ROWS]. [lines]: how many its
 * title may take (what plays, by its whole name).
 */
@Composable
fun VideoPanelTitle(title: String, modifier: Modifier = Modifier, note: String? = null, lines: Int = 1,
                    aside: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(start = PANEL_SIDE.dp, end = PANEL_SIDE.dp, bottom = (if (note != null) HEAD_ROWS else 0).dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val style = inter(32, 770, Ink.full, line = 36, tracking = -.018f)
            if (lines == 1) WordLine(title, style, Modifier.weight(1f)) { Ink.full }
            else BasicText(title, Modifier.weight(1f), style = style, maxLines = lines, overflow = TextOverflow.Ellipsis)
            aside?.invoke()
        }
        if (note != null) BasicText(note, Modifier.padding(top = Space.S4.dp), style = Type.note, maxLines = 2,
            overflow = TextOverflow.Ellipsis)
    }
}

/** A part of a panel's list, by its name in capitals (AUDIO, SUBTÍTULOS), in the quiet tone; [first] right under the head. */
@Composable
fun VideoPanelSection(name: String, modifier: Modifier = Modifier, first: Boolean = false) =
    Eyebrow(name, modifier.padding(start = VideoGrid.PANEL_INSET.dp, end = VideoGrid.PANEL_INSET.dp,
        top = (if (first) SECTION_FIRST else SECTION_NEXT).dp, bottom = HEAD_ROWS.dp))

/** Over a panel's first section (its list's own [HEAD_ROWS] besides), over the next ones, and between a head (a section's, the panel's) and its rows. */
private const val SECTION_FIRST = 14
private const val SECTION_NEXT = 16
private const val HEAD_ROWS = 6

private const val PANEL_SIDE = VideoGrid.PANEL_WORDS

/**
 * A panel's list under its head: as wide as the panel, so a focused row's growth and its halo are never cut, fading where
 * more of it lies past, its focused row settling a third of the way down ([rememberListPivot]). It takes the panel's rest,
 * so its last row's shadow is whole; not [fill], it is as high as its rows and what follows it stands under them.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ColumnScope.VideoPanelList(modifier: Modifier = Modifier, state: ScrollState = rememberScrollState(),
                               fill: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    CompositionLocalProvider(LocalBringIntoViewSpec provides rememberListPivot(PANEL_KEEP.dp, scroll = state)) {
        Column(modifier
            .weight(1f, fill)
            .fillMaxWidth()
            .fadingEdges(state)
            .verticalScroll(state)
            .padding(start = VideoGrid.PANEL_PAD.dp, top = HEAD_ROWS.dp, end = VideoGrid.PANEL_PAD.dp, bottom = VideoGrid.PANEL_PAD.dp), content = content)
    }
}

/** [VideoPanelList] for a long list (the chapters, the channels): only what shows is composed. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ColumnScope.VideoPanelLazyList(modifier: Modifier = Modifier, state: LazyListState = rememberLazyListState(),
                                   content: LazyListScope.() -> Unit) {
    CompositionLocalProvider(LocalBringIntoViewSpec provides rememberListPivot(PANEL_KEEP.dp, list = state)) {
        LazyColumn(modifier.weight(1f, fill = false).fillMaxWidth().fadingEdges(state), state,
            contentPadding = PaddingValues(start = VideoGrid.PANEL_PAD.dp, top = HEAD_ROWS.dp, end = VideoGrid.PANEL_PAD.dp,
                bottom = VideoGrid.PANEL_PAD.dp), content = content)
    }
}

/** The room a focused row keeps from its list's ends: their fade and a breath. */
private const val PANEL_KEEP = EDGE_FADE + 6

/**
 * A panel's row (boards 13 and 22): its [icon], or what [leading] draws (a still, someone's photo), its [title] and its
 * [line] under it, and at its end what [trailing] draws (a value, a switch, a chevron). Focused, it is lit from within: the
 * raised fill in the accent's ring, its icon the accent's. [chosen], the one in use among choices (the audio, the
 * subtitles, a version): its tick; [current], where one is (the chapter that plays, the channel on): the accent's fine
 * frame. [lines]: how many its [line] may
 * take. [danger], what cannot be undone, in red. OK [onClick], held [onLongClick].
 */
@Composable
fun VideoPanelRow(title: String, onClick: () -> Unit, modifier: Modifier = Modifier, line: CharSequence? = null,
                  icon: ImageVector? = null, chosen: Boolean = false, current: Boolean = false, lines: Int = 1,
                  danger: Boolean = false, onLongClick: (() -> Unit)? = null, onFocused: (Boolean) -> Unit = {},
                  leading: (@Composable () -> Unit)? = null, trailing: (@Composable RowScope.(() -> Float) -> Unit)? = null) {
    val p = rememberFocusGlide()
    VideoPanelRowFace(title, { p.value }, modifier.onTopWhileFocused(p).pressed(onClick, onLongClick) { p.focus(it); onFocused(it) },
        line, icon, chosen, current, lines, danger, leading, trailing)
}

/** A panel's row's face, its focus [p] read where it draws (the kit's board draws it still). */
@Composable
internal fun VideoPanelRowFace(title: String, p: () -> Float, modifier: Modifier = Modifier, line: CharSequence? = null,
                               icon: ImageVector? = null, chosen: Boolean = false, current: Boolean = false, lines: Int = 1,
                               danger: Boolean = false, leading: (@Composable () -> Unit)? = null,
                               trailing: (@Composable RowScope.(() -> Float) -> Unit)? = null) {
    val red = LocalLook.current.danger
    Row(modifier
        .fillMaxWidth()
        .heightIn(min = (if (line != null) ROW_TALL_H else ROW_H).dp)
        .drawBehind {
            val focus = p()
            val r = GLASS_RADIUS.dp.toPx()
            if (current) entry(r, focus) else cinemaSurface(r, focus)
        }
        .padding(horizontal = VideoGrid.PANEL_INSET.dp, vertical = if (lines > 1) Space.S16.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, { if (danger) red else lerp(Ink.high, FocusLight.color, p()) }, ROW_ICON.dp)
            Spacer(Modifier.width(Space.S20.dp))
        }
        if (leading != null) {
            leading()
            Spacer(Modifier.width(Space.S20.dp))
        }
        Column(Modifier.weight(1f)) {
            WordLine(title, inter(24, 640, Ink.full, line = 30), Modifier.fillMaxWidth()) { if (danger) red else Ink.full }
            if (line != null) BasicText(line as? AnnotatedString ?: AnnotatedString(line.toString()),
                Modifier.padding(top = ROW_LINE_GAP.dp), style = Type.note, maxLines = lines, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke(this, p)
        if (chosen) {
            Spacer(Modifier.width(Space.S20.dp))
            Icon(Icons.tick, { lerp(Ink.high, FocusLight.color, p()) }, ROW_TICK.dp)
        }
    }
}

/** A panel's row's line's gap under its title, and its tick. */
private const val ROW_LINE_GAP = 2
private const val ROW_TICK = 26

/** A still at a row's start (an episode's, a chapter's, a channel's face), 16:9 whole: [content] fills it. */
@Composable
fun RowPicture(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) =
    Box(modifier.size(VideoGrid.STILL_W.dp, VideoGrid.STILL_H.dp).picture(GLASS_RADIUS.dp), contentAlignment = Alignment.Center,
        content = content)

/** Someone at a row's start (the cast, who a scene names): their photo, round as a person is; [px], the size it is asked at. */
@Composable
fun RowFace(photo: String?, name: String, px: Int, modifier: Modifier = Modifier) =
    PersonPhoto(photo, name, px, px, modifier.size(VideoGrid.FACE.dp).clip(CircleShape))

/** A mark at a row's end, the accent's with the focus as its icon is: what the row is made with (the AI's spark). */
@Composable
fun VideoRowMark(icon: ImageVector, p: () -> Float) {
    Spacer(Modifier.width(Space.S16.dp))
    Icon(icon, { lerp(Ink.high, FocusLight.color, p()) }, ROW_TICK.dp)
}

/** The moon that turns while a video is waited for ([waiting]): large, white over it in both variants, on its own shade. */
@Composable
fun VideoWait(waiting: Boolean, modifier: Modifier = Modifier) =
    LoadingMark(waiting, modifier, MarkSize.LARGE, halo = Look.Player.knobShadow)

/** A panel's own words (a recap, what waits, why nothing came): the body's, in the panel's tones, at its rows' inset. */
@Composable
fun VideoPanelWords(text: String, modifier: Modifier = Modifier, style: TextStyle = Type.emptyLine, lines: Int = Int.MAX_VALUE,
                    onCut: (Boolean) -> Unit = {}) =
    BasicText(text, modifier.padding(horizontal = VideoGrid.PANEL_INSET.dp), style = style, maxLines = lines,
        overflow = TextOverflow.Ellipsis, onTextLayout = { onCut(it.hasVisualOverflow) })

/** A panel's long words on their own, taking the focus as they come: Up and Down read on in the app's glide. */
@Composable
fun ColumnScope.VideoPanelReading(text: String) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val first = remember { FocusRequester() }
    Box(Modifier
        .weight(1f)
        .fillMaxWidth()
        .onKeyEvent { event ->
            val by = when (event.key) {
                Key.DirectionDown -> READ_STEP
                Key.DirectionUp -> -READ_STEP
                else -> return@onKeyEvent false
            }
            if (event.type == KeyEventType.KeyDown) scope.launch { scroll.animateScrollTo(scroll.value + by, Motion.glide()) }
            true
        }
        .focusRequester(first)
        .focusable()
        .fadingEdges(scroll)
        .verticalScroll(scroll, enabled = false)) {
        VideoPanelWords(text, Modifier.padding(horizontal = VideoGrid.PANEL_PAD.dp, vertical = Space.S20.dp))
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { first.requestFocus() }
    }
}

/** How far a press reads on in a panel's long words: about five of their lines. */
private const val READ_STEP = 160

// ----- a card on a picture --------------------------------------------------------------------------------------------

/**
 * A landscape card on a picture that fills the screen (the end's Más como esta): the kit's card (board 18's 16:9, [LiftCard])
 * with its words under it white, as they lie on the picture, stepping down with its foot as it grows ([footDrop]). [art]
 * fills it; [seen], its tick. [modifier] goes on the card, which takes the focus.
 */
@Composable
fun VideoCard(name: String, line: String?, onClick: () -> Unit, modifier: Modifier = Modifier, seen: Boolean = false,
              onFocused: () -> Unit = {}, art: @Composable BoxScope.() -> Unit) {
    val p = rememberFocusGlide()
    val shape = CardShape.LAND
    Column(Modifier.onTopWhileFocused(p).width(shape.w.dp)) {
        LiftCard(shape, onClick, modifier.onFocusChanged { p.focus(it.isFocused) }, onFocused, art = { Box(it, content = art) },
            overlay = { if (seen) Spacer(Modifier.matchParentSize().drawBehind { seenMark() }) })
        Column(Modifier.padding(top = CARD_WORDS_GAP.dp).graphicsLayer {
            translationY = footDrop(p.value, shape.w, shape.h, shape.side).dp.toPx()
        }) {
            WordLine(name, VideoWords.cardName, Modifier.fillMaxWidth()) { VideoWords.cardName.color }
            if (line != null) WordLine(line, VideoWords.cardLine, Modifier.fillMaxWidth()) { VideoWords.cardLine.color }
        }
    }
}

// ----- what comes over it --------------------------------------------------------------------------------------------

/**
 * A notice over a video (board 22's «aviso»): the floating surface, corners 24, with a [picture] at its left (16:9) and
 * beside it its [eyebrow] in the accent, its [name] and its [lines], and under them what it offers, the kit's buttons
 * ([actions]). [bar], a count that runs (0 to 1): the accent's pill along its foot. Its place is [modifier]'s.
 */
@Composable
fun VideoNotice(eyebrow: String, name: String, modifier: Modifier = Modifier, lines: List<String> = emptyList(),
                bar: (() -> Float)? = null, picture: @Composable BoxScope.() -> Unit, actions: @Composable RowScope.() -> Unit) {
    Column(modifier.width(VideoGrid.NOTICE_W.dp).glass(VideoGrid.PANEL_R.dp, shown = PANEL_BODY).padding(VideoGrid.NOTICE_PAD.dp)) {
        Row {
            Box(Modifier.size(VideoGrid.NOTICE_PIC_W.dp, VideoGrid.NOTICE_PIC_H.dp).picture(GLASS_RADIUS.dp),
                contentAlignment = Alignment.Center, content = picture)
            Spacer(Modifier.width(Space.S24.dp))
            Column(Modifier.weight(1f)) {
                Eyebrow(eyebrow, title = true)
                WordLine(name, NOTICE_NAME, Modifier.padding(top = NOTICE_NAME_GAP.dp)) { Ink.full }
                lines.forEachIndexed { index, line ->
                    WordLine(line, Type.note, Modifier.padding(top = (if (index == 0) NOTICE_LINE_GAP else ROW_LINE_GAP).dp)) {
                        Brisa.look.meta
                    }
                }
                Row(Modifier.padding(top = NOTICE_ACTIONS_GAP.dp), horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp),
                    content = actions)
            }
        }
        if (bar != null) Spacer(Modifier.padding(top = NOTICE_ACTIONS_GAP.dp).fillMaxWidth().height(CARD_BAR.dp)
            .drawBehind { pillBar(bar(), Brisa.look.track, FocusLight.color) })
    }
}

/** A notice's name (26/680), and the room over each of its parts: the name, its first line, its buttons and its bar. */
private val NOTICE_NAME get() = inter(26, 680, Ink.full, line = 32)
private const val NOTICE_NAME_GAP = 10
private const val NOTICE_LINE_GAP = 6
private const val NOTICE_ACTIONS_GAP = 18
