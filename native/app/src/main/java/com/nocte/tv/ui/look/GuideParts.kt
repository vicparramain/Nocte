package com.nocte.tv.ui.look

import androidx.compose.runtime.setValue
import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.android.awaitFrame

/*
 * En directo's own pieces, as stage 1's boards draw them (native/docs/brisa: boards 12, 15, 19 and 24, a px for a dp at
 * 1920 x 1080), the same on Directo, on its guide, in Editar canales, over the channel and wherever a channel shows:
 *
 * - the guide, on the ground with no sheet under it: its ruler and the badge of now ([GuideRuler]), the line of now
 *   ([GuideNowLine]), a channel's place at the left of its row ([GuideChannel]) and a programme's cell ([GuideCell]), at
 *   one of three sizes ([GuideShape]);
 * - a channel's plate ([ChannelPlate]), its logo or its name in it, its number on it or before it ([ChannelNumber]);
 * - the groups' menu ([ChannelGroups]), over a page or over the button that opens it;
 * - the number typed on the remote ([NumberBox]), and the tag of what is on the air ([LiveTag]), before a head's eyebrow
 *   ([LiveLead]).
 *
 * Where a moment stands, and the time itself, are read where they place and draw ([GuideAxis]): the ruler glides and the
 * clock goes on without composing a cell again.
 */

/**
 * The guide's measures with [rows] channels at once, down from its ruler's top. Board 24 draws five: cells 84 high every
 * 96, their plates 63. Eight and twelve (Ajustes › Directo's, and the guide's own button's) keep its drawing with its rows
 * lower and its words as large, so they still read from the sofa: a programme says its name alone, and the plate stays as
 * wide, a little less tall.
 */
@Immutable
class GuideShape private constructor(val rows: Int, val cell: Int, val step: Int, val plate: Int, val corner: Int, val times: Boolean) {
    /** The last row's foot. */
    val foot: Int get() = TOP + (rows - 1) * step + cell

    companion object {
        /** The ruler's height, down to the first row, and where the line of now starts, under its badge. */
        const val TOP = 70
        const val LINE_TOP = 52
        /** A channel's place at the left, and where its programmes start: the ruler's first moment. */
        const val CHANNEL_W = 300
        const val CELLS_X = 320
        /** Half an hour on the ruler, and the gap a programme leaves before the next. */
        const val HALF_HOUR = 250
        const val GAP = 8
        const val PLATE_W = 112

        private val FIVE = GuideShape(5, 84, 96, 63, 12, times = true)
        private val EIGHT = GuideShape(8, 56, 66, 44, 10, times = false)
        private val TWELVE = GuideShape(12, 42, 48, 34, 8, times = false)

        fun of(rows: Int): GuideShape = if (rows <= 5) FIVE else if (rows <= 8) EIGHT else TWELVE
    }
}

/**
 * Where a moment stands on the guide's ruler: [from], a moment near its start (seconds since the epoch), and [shift], how
 * many seconds past it the ruler starts now, read where it is asked, so a glide of the ruler places and draws again and
 * composes nothing.
 */
@Stable
class GuideAxis(private val from: Long, private val shift: () -> Float) {
    /** [epoch]'s place, in board pixels from the cells' left edge. */
    fun at(epoch: Long): Float = ((epoch - from).toFloat() - shift()) * SECOND

    /** How much of the line of now shows at [epoch]: it fades as it goes past the cells' left. */
    fun lit(epoch: Long): Float = (at(epoch) / RULER_FADE).coerceIn(0f, 1f)

    companion object {
        /** A second's width, in board pixels. */
        const val SECOND = GuideShape.HALF_HOUR / 1800f
    }
}

/** An hour written on the guide's ruler: the moment, and its words («21:30»). */
@Immutable
data class GuideHour(val at: Long, val words: String)

/**
 * The guide's ruler (board 24): its [hours] over the cells' left edges, quiet, and [now]'s badge on them in the accent
 * ([clock], «21:47»). An hour the badge would run into gives way to it, and one going past the cells' left fades before
 * the channels' column; so does the badge, once the ruler has left now behind. It starts at the cells' left edge. As the
 * clock goes on, the badge writes itself again and moves; the hours stay as they are.
 */
@Composable
fun GuideRuler(axis: GuideAxis, hours: List<GuideHour>, now: () -> Long, clock: () -> String, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val quiet = remember(look) { inter(20, 540, look.meta, line = 26, tabular = true) }
    Layout(content = {
        for (hour in hours) key(hour.at) { BasicText(hour.words, style = quiet, maxLines = 1, softWrap = false) }
        NowBadge(clock)
    }, modifier.fillMaxWidth().height(GuideShape.TOP.dp)) { parts, constraints ->
        val words = parts.map { it.measure(Constraints()) }
        val wide = constraints.maxWidth
        layout(wide, constraints.maxHeight) {
            val fade = RULER_FADE.dp.toPx()
            val clear = BADGE_CLEAR.dp.toPx()
            val top = HOUR_TOP.dp.roundToPx()
            val mark = words.last()
            val line = axis.at(now()).dp.toPx() + NOW_W.dp.toPx() / 2f
            val left = line - mark.width / 2f
            val lit = (line / fade).coerceIn(0f, 1f)
            for (i in hours.indices) {
                val hour = words[i]
                val x = axis.at(hours[i].at).dp.toPx()
                if (x <= -fade || x >= wide) continue
                // How far the badge leaves it, on the nearer side: none of it, and the hour is not written
                val room = maxOf(x - left - mark.width, left - x - hour.width) / clear
                val shown = minOf(if (lit > .5f) room else maxOf(room, 1f - lit), 1f + x / fade).coerceIn(0f, 1f)
                if (shown > 0f) hour.placeWithLayer(x.roundToInt(), top) {
                    alpha = shown
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
            }
            if (lit > 0f && left < wide) mark.placeWithLayer(left.roundToInt(), BADGE_TOP.dp.roundToPx()) {
                alpha = lit
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
        }
    }
}

/** The hour it is, on the ruler: in the accent's own ink on the accent. */
@Composable
private fun NowBadge(clock: () -> String) {
    val look = LocalLook.current
    val style = remember(look) { inter(BADGE_WORDS, 800, look.onAccent, tabular = true) }
    BasicText(clock(), Modifier
        .drawBehind { drawRoundRect(Brisa.accent, cornerRadius = CornerRadius(BADGE_RADIUS.dp.toPx())) }
        .height(BADGE_H.dp)
        .padding(horizontal = BADGE_SIDE.dp)
        .wrapContentHeight(), style = style, maxLines = 1, softWrap = false)
}

/**
 * The line of now down the guide (board 24): the accent, 3 wide, from under its badge ([GuideRuler]) past the last row, laid
 * before the rows; each cell on now draws its own stretch of it over its words ([CellNow]), so it runs whole over everything
 * but the focused one (the household, 30 December 2026). It starts at the cells' left edge, [height] tall.
 */
@Composable
fun GuideNowLine(axis: GuideAxis, now: () -> Long, height: Int, modifier: Modifier = Modifier) {
    Spacer(modifier.fillMaxWidth().height(height.dp).drawBehind {
        val x = axis.at(now()).dp.toPx()
        val lit = axis.lit(now())
        if (lit <= 0f || x >= size.width) return@drawBehind
        drawRoundRect(Brisa.accent, topLeft = Offset(x, 0f), size = Size(NOW_W.dp.toPx(), size.height),
            cornerRadius = CornerRadius(NOW_RADIUS.dp.toPx()), alpha = lit)
    })
}

/**
 * The line of now in the cell it crosses: its place from the cell's left edge ([at], in board pixels) and how much of it
 * shows ([lit]), both read as the cell draws; what has gone of the programme is tinted up to it, unless the channel has no
 * guide ([tints]).
 */
@Immutable
class CellNow(val tints: Boolean, val at: () -> Float, val lit: () -> Float)

/** The ruler's words and its badge (board 24): their tops, the badge's room round its words, and what it keeps clear. */
private const val HOUR_TOP = 18
private const val BADGE_TOP = 12
private const val BADGE_H = 32
private const val BADGE_SIDE = 10
private const val BADGE_RADIUS = 8
private const val BADGE_WORDS = 19
private const val BADGE_CLEAR = 10
/** Over how much an hour, the badge and the line fade as they go past the cells' left. */
private const val RULER_FADE = 32
/** The line of now. */
private const val NOW_W = 3
private const val NOW_RADIUS = 2

/**
 * A channel's place at the left of its row in the guide (board 24): its [number] right against 34, its plate 16 after it,
 * and after the plate its quiet [marks] (a favourite's heart, the app it opens in), where it has any.
 */
@Composable
fun GuideChannel(number: Int?, shape: GuideShape, modifier: Modifier = Modifier, marks: @Composable RowScope.() -> Unit = {},
                 plate: @Composable () -> Unit) {
    Row(modifier.size(GuideShape.CHANNEL_W.dp, shape.cell.dp), verticalAlignment = Alignment.CenterVertically) {
        ChannelNumber(number)
        plate()
        Row(Modifier.padding(start = Space.S16.dp), Arrangement.spacedBy(Space.S12.dp), Alignment.CenterVertically, content = marks)
    }
}

/**
 * A channel's number before its plate (the household's order, Editar canales), in figures of one width set at their right,
 * so a column of them reads down; its room kept for a channel with none (one hidden).
 */
@Composable
fun ChannelNumber(number: Int?, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val style = remember(look) { inter(22, 700, look.meta, tabular = true) }
    // Two figures' room, as the board's; a third reaches out to the left, never into the plate
    Box(modifier.padding(end = Space.S16.dp).width(NUMBER_W.dp).wrapContentWidth(Alignment.End, unbounded = true)) {
        BasicText(number?.toString().orEmpty(), style = style, maxLines = 1, softWrap = false)
    }
}

/** Where a channel's number stands before its plate. */
private const val NUMBER_W = 34

/**
 * A programme in the guide (board 24's .row.card): a piece in a row's rim and a card's ([rim], [cardRim]), filled with the
 * surfaces' inset over Noche and, as every button on the ground, with the surface's white over Día; its [title] and under it
 * its [times] («21:30 · 22:30»; where they do not fit, when it starts alone, [start]). One the household asked to be told of
 * has its bell ([told]).
 *
 * - [past]: all of it at half strength;
 * - on now: what has gone of it tinted with the accent, up to the line of now, which goes over it ([now]);
 * - focused ([p], 0 to 1): lit from within, as every row in a surface, the line of now behind it.
 *
 * Its constraints say its size and its words' room: as wide as [Constraints.maxWidth] now, its words written for the
 * [Constraints.minWidth] it comes to rest at (a programme going on past the screen's edge ends its title in it), so a glide
 * of the ruler, which cuts it to its start frame by frame, writes nothing again. Too narrow for a word's first letters it says
 * none, and its line shows whole or not at all: an hour is never cut.
 */
@Composable
fun GuideCell(title: String, times: String?, start: String?, p: () -> Float, modifier: Modifier = Modifier, past: Boolean = false,
              told: Boolean = false, now: CellNow? = null) {
    val look = LocalLook.current
    val name = remember(look) { inter(22, 640, look.text, line = 30) }
    val quiet = remember(look) { inter(20, 520, look.meta, line = 26, tabular = true) }
    Layout(content = {
        BasicText(title, style = name, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (times != null) BasicText(times, style = quiet, maxLines = 1, softWrap = false)
        if (start != null) BasicText(start, style = quiet, maxLines = 1, softWrap = false)
        if (told) Icon(Icons.bell, { lerp(look.body, Brisa.accent, p()) }, CELL_BELL.dp)
    }, modifier
        .graphicsLayer {
            val lit = p()
            if (lit > .01f && size.width > 0f) {
                // Brisa's .fi: 1.02 of it, a long programme no farther than the gap to the next
                val side = minOf(size.width * CELL_ZOOM / 2f, GuideShape.GAP.dp.toPx())
                val scale = 1f + Motion.zoom(2f * side / size.width) * lit
                scaleX = scale
                scaleY = scale
            }
            if (past) {
                alpha = PAST
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
        }
        .drawBehind {
            val lit = p()
            val radius = CELL_RADIUS.dp.toPx()
            if (lit < .99f) {
                val corner = CornerRadius(radius)
                drawRoundRect(Brisa.look.let { if (it.light) it.surface else it.inset }, cornerRadius = corner)
                val done = (now?.takeIf { it.tints }?.at?.invoke() ?: 0f).dp.toPx().coerceAtMost(size.width)
                if (done > 0f) clipRect(right = done) {
                    drawRoundRect(Brisa.accent, cornerRadius = corner, alpha = CELL_GONE * (1f - lit))
                }
                rim(radius)
                cardRim(radius)
            }
            cinemaSurface(radius, lit)
        }
        // Its words end with it while the ruler glides over them
        .drawWithContent {
            clipRect { this@drawWithContent.drawContent() }
            if (now != null) {
                val x = now.at().dp.toPx()
                val shows = now.lit() * (1f - p())
                if (shows > 0f && x >= 0f && x < size.width) {
                    drawRect(Brisa.accent, Offset(x, 0f), Size(NOW_W.dp.toPx(), size.height), alpha = shows)
                }
            }
        }) { parts, constraints ->
        val wide = constraints.maxWidth
        val high = constraints.maxHeight
        val side = CELL_SIDE.dp.roundToPx()
        val room = constraints.minWidth - 2 * side
        if (room < CELL_LEAST.dp.roundToPx() && (room <= 0 || parts[0].maxIntrinsicWidth(high) > room)) {
            return@Layout layout(wide, high) {}
        }
        var next = 1
        val both = if (times != null) parts[next++] else null
        val alone = if (start != null) parts[next++] else null
        val bell = if (told) parts[next].measure(Constraints()) else null
        val lead = if (bell == null) 0 else bell.width + BELL_GAP.dp.roundToPx()
        val rest = (room - lead).coerceAtLeast(0)
        // On one line (a lower row), its bell before its title; on two, the bell before the hours, there with no room for them
        val two = times != null
        val line = listOfNotNull(both, alone).firstOrNull { it.maxIntrinsicWidth(high) <= rest }?.measure(Constraints())
        val words = parts[0].measure(Constraints(maxWidth = if (two) room else rest))
        layout(wide, high) {
            if (!two) {
                bell?.place(side, (high - bell.height) / 2)
                words.place(side + lead, (high - words.height) / 2)
            } else {
                val top = CELL_TOP.dp.roundToPx()
                val under = top + words.height + LINE_UNDER.dp.roundToPx()
                words.place(side, top)
                bell?.place(side, under + (CELL_LINE_H.dp.roundToPx() - bell.height) / 2)
                line?.place(side + lead, under)
            }
        }
    }
}

/** A cell (board 24): its corners and room, its line under its title, how much it grows, what has gone's tint, the past's. */
private const val CELL_RADIUS = 16
private const val CELL_SIDE = 18
private const val CELL_TOP = 14
private const val LINE_UNDER = 2
private const val CELL_LINE_H = 26
private const val CELL_ZOOM = .02f
private const val CELL_GONE = .16f
private const val PAST = .5f
/** The least room a cell's words take (a word's first letters), and the bell before them. */
private const val CELL_LEAST = 60
private const val CELL_BELL = 20
private const val BELL_GAP = 8

/**
 * A channel's plate (boards 19 and 24), the one piece a channel is wherever it shows: beside its row in the guide (112 x
 * 63), at the start of a list's (80 x 45), on its card, large in the page's window. The same in Noche and Día.
 *
 * - A channel with no logo makes its own, its [name] in white on one of the night's six tones ([tone]), as large as board
 *   24's 17 on 63 and board 19's 46 on 176 and never cut: on two lines, a little smaller, and where it would still not read
 *   ([PlateName.FLOOR]) its few [letters].
 * - One with a [logo] has it large in its middle, on the slate of the six, the one tone with no colour of its own to fight
 *   the logo's; on paper where the dark would swallow it ([PlateGround.PAPER]); on its own colour where it comes as a
 *   picture ([own]).
 *
 * [radius], its corners: none where what holds it cuts it already (a card). [number], the channel's on its card (board 19):
 * at the plate's top left, white, quiet; in ink on a light plate. [bare]: what the plate holds without its ground, over a head's
 * art of the same tone ([ArtPiece]), its name in ink in Día.
 */
@Composable
fun ChannelPlate(name: String, letters: String, tone: Int, width: Int, height: Int, modifier: Modifier = Modifier, radius: Int = 0,
                 ground: PlateGround = PlateGround.NIGHT, own: Color = Color.Unspecified, number: Int? = null, bare: Boolean = false,
                 logo: (@Composable BoxScope.() -> Unit)? = null) {
    val shade = PlateTone.of(tone, ground, own, named = logo == null)
    val shaped = if (radius > 0) modifier.size(width.dp, height.dp).clip(RoundedCornerShape(radius.dp)) else modifier.size(width.dp, height.dp)
    Box(if (bare) shaped else shaped.plateGround(shade), contentAlignment = Alignment.Center) {
        if (logo != null) logo() else PlateWords(name, letters, width, height, if (bare) LocalLook.current.text else Color.White)
        if (number != null) PlateNumber(number, shade.bright)
    }
}

/** What a channel's logo stands on in its plate: the night's slate, paper, or the colour it comes in ([ChannelPlate]). */
enum class PlateGround { NIGHT, PAPER, OWN }

/** A plate's light and its dark (brisa.py's TONES). */
@Immutable
data class PlateTone(val light: Color, val dark: Color) {
    /** A light plate (paper, a light colour of its own): what is written on it is in ink. */
    val bright: Boolean get() = dark.luminance() > LIGHT_GROUND

    companion object {
        /** A plate's: its channel's own [tone] under its name ([named]), else what its logo reads on ([ground], [own]). */
        fun of(tone: Int, ground: PlateGround, own: Color, named: Boolean): PlateTone = when {
            named -> of(tone)
            ground == PlateGround.PAPER -> PAPER
            ground == PlateGround.OWN && own != Color.Unspecified -> PlateTone(own, own)
            else -> SLATE
        }

        private val INK = PlateTone(Color(0xFF1E2A44), Color(0xFF0C111C))
        private val WINE = PlateTone(Color(0xFF43202C), Color(0xFF170A10))
        private val MOSS = PlateTone(Color(0xFF1F3A30), Color(0xFF0A1611))
        private val OCHRE = PlateTone(Color(0xFF4A3518), Color(0xFF1A1108))
        val SLATE = PlateTone(Color(0xFF2A3340), Color(0xFF0E1217))
        private val PLUM = PlateTone(Color(0xFF35234A), Color(0xFF130C1C))
        /** Paper, for a logo of the dark's own: the light tile its outline was weighed on, a breath of light over it. */
        val PAPER = PlateTone(Color(0xFFFFFFFF), Color(0xFFDDE2E8))

        /** The boards' six for the eight a channel is numbered with (Look.Live.tones' own order, their nearest here). */
        private val ALL = listOf(SLATE, MOSS, OCHRE, WINE, PLUM, INK, WINE, INK)

        fun of(tone: Int): PlateTone = ALL[Math.floorMod(tone, ALL.size)]
    }
}

/** A plate's ground in [tone] under what the piece holds: its light over its whole size ([PlateLight]); one colour, flat. */
fun Modifier.plateGround(tone: PlateTone): Modifier = drawBehind {
    if (tone.light == tone.dark) drawRect(tone.light)
    else drawImage(PlateLight.of(tone), dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Low)
}

/**
 * The plates' light (the boards' radial-gradient(120% 90% at 70% 10%)), one small picture a tone, made once and drawn
 * stretched: its ellipse goes with its plate's own width and height, so one picture is right at every size, from a list's to
 * the page's window (a gradient that large drawn live costs the TV's GPU dearly).
 */
private object PlateLight {
    private const val W = 160
    private const val H = 90
    private const val X = .7f
    private const val Y = .1f
    private const val ACROSS = 1.2f
    private const val DOWN = .9f
    private val made = HashMap<PlateTone, ImageBitmap>()

    @Synchronized
    fun of(tone: PlateTone): ImageBitmap = made.getOrPut(tone) {
        val pixels = IntArray(W * H)
        for (y in 0 until H) for (x in 0 until W) {
            val dx = ((x + .5f) / W - X) / ACROSS
            val dy = ((y + .5f) / H - Y) / DOWN
            pixels[y * W + x] = lerp(tone.light, tone.dark, sqrt(dx * dx + dy * dy).coerceAtMost(1f)).toArgb()
        }
        Bitmap.createBitmap(pixels, W, H, Bitmap.Config.ARGB_8888).apply { prepareToDraw() }.asImageBitmap()
    }
}

/** A channel's name in its plate, or its few letters where the name would not read ([PlateName]). */
@Composable
private fun PlateWords(name: String, letters: String, width: Int, height: Int, ink: Color) {
    val context = LocalContext.current
    val fitted = remember(name, letters, width, height) {
        val face = Paint().apply {
            typeface = Fonts.sansTypeface(context)
            fontVariationSettings = "'wght' 800"
            textSize = PLATE_EM
        }
        PlateName.fit(name, letters, width, height) { face.measureText(it) / PLATE_EM }
    }
    val style = remember(fitted, ink) {
        inter(fitted.size, 800, ink, line = (fitted.size * PlateName.LINE).roundToInt(), tracking = PlateName.tracking(fitted.size))
            .copy(textAlign = TextAlign.Center)
    }
    BasicText(fitted.lines.joinToString("\n"), style = style, maxLines = fitted.lines.size, softWrap = false)
}

/** What the names are measured at. */
private const val PLATE_EM = 100f

/**
 * How a channel's name fits its plate ([ChannelPlate]). Pure, so the computer's tests run it.
 */
object PlateName {
    /** A name's size: this part of its plate's height (board 24's 17 on 63, board 19's 46 on 176). */
    const val SHARE = .265f
    /** Never smaller in a plate read across the room; under it, the channel's few letters. */
    const val FLOOR = 14
    /** The lines' step, a part of the size, and the room kept at the plate's sides and at its top and foot. */
    const val LINE = 1.12f
    const val SIDE = .06f
    const val ENDS = .06f

    /** What a plate says: [lines] at [size]. */
    data class Fitted(val lines: List<String>, val size: Int)

    /** The boards' tracking: a little apart small (+.02 em at 17), a little together large (-.02 em at 46). */
    fun tracking(size: Int): Float = if (size < 28) .02f else -.02f

    /**
     * [name] in a plate [width] x [height]: at its size on one line, or on two whatever its words' lengths, the largest that
     * fits; else [letters], as large as they may be. [wide], how wide words are at a size of one.
     */
    fun fit(name: String, letters: String, width: Int, height: Int, wide: (String) -> Float): Fitted {
        val most = (height * SHARE).roundToInt().coerceAtLeast(FLOOR.coerceAtMost((height / LINE).toInt()))
        return largest(name.trim(), width, height, most, wide)?.takeIf { it.size >= minOf(FLOOR, most) }
            ?: largest(letters.trim().ifEmpty { name.trim().take(1) }, width, height, most, wide, whole = true)
            ?: Fitted(listOf(letters), FLOOR)
    }

    private fun largest(words: String, width: Int, height: Int, most: Int, wide: (String) -> Float, whole: Boolean = false): Fitted? {
        if (words.isEmpty()) return null
        val room = width * (1f - 2 * SIDE)
        val tall = height * (1f - 2 * ENDS)
        return (listOf(listOf(words)) + if (whole) emptyList() else twoLines(words)).mapNotNull { lines ->
            val span = lines.maxOf { wide(it) + it.length * tracking(most) }
            val size = minOf(most, floor(room / span).toInt(), floor(tall / (lines.size * LINE)).toInt())
            if (size < 1) null else Fitted(lines, size)
        }.maxWithOrNull(compareBy<Fitted> { it.size }.thenBy { -it.lines.size })
    }

    /** [words] cut in two at each of its spaces. */
    private fun twoLines(words: String): List<List<String>> =
        words.indices.filter { words[it] == ' ' }.map { listOf(words.substring(0, it), words.substring(it + 1)) }
}

/** A channel's number on its plate ([ChannelPlate]'s number): white, quiet; in ink on a [light] plate. */
@Composable
private fun BoxScope.PlateNumber(number: Int, light: Boolean) {
    val style = remember(light) { inter(22, 760, if (light) NUMBER_ON_PAPER else NUMBER_ON_NIGHT, tabular = true) }
    BasicText(number.toString(), Modifier.align(Alignment.TopStart).padding(start = Space.S16.dp, top = Space.S12.dp), style = style,
        maxLines = 1, softWrap = false)
}

private const val LIGHT_GROUND = .45f
private val NUMBER_ON_NIGHT = Color(0xBFFFFFFF)
private val NUMBER_ON_PAPER = Color(0xA60E1318)

/**
 * The tag of what is on the air (board 12's .tag.live): «En directo» in white on the red, a white dot before it, the same
 * over a picture, the video and the ground.
 */
@Composable
fun LiveTag(words: String, modifier: Modifier = Modifier) {
    Row(modifier
        .height(TAG_H.dp)
        .drawBehind { drawRoundRect(Brisa.look.live, cornerRadius = CornerRadius(TAG_RADIUS.dp.toPx())) }
        .padding(horizontal = LIVE_SIDE.dp), Arrangement.spacedBy(LIVE_DOT_SIDE.dp), Alignment.CenterVertically) {
        Spacer(Modifier.size(LIVE_DOT_SIDE.dp).drawBehind { drawCircle(Color.White) })
        BasicText(words, style = LIVE_WORDS, maxLines = 1)
    }
}

private const val LIVE_SIDE = 11
private const val LIVE_DOT_SIDE = 9
private val LIVE_WORDS: TextStyle = inter(20, 760, Color.White, tracking = .03f)

/**
 * The tag of what is on the air at the start of a head's first line, before its eyebrow (the spotlight's lead, a page's
 * first line), in the row it is put in. A little taller than the line: it keeps its height over it, so the words under it
 * stand where they stand without it.
 */
@Composable
fun LiveLead(words: String) {
    LiveTag(words, Modifier.height(LEAD_LINE.dp).wrapContentHeight(unbounded = true))
    Spacer(Modifier.width(Space.S16.dp))
}

/** An eyebrow's line ([Type.titleEyebrow]). */
private const val LEAD_LINE = 24

/** A group of channels in their menu ([ChannelGroups]): its name, and how many channels it holds. */
@Immutable
data class ChannelGroup(val name: String, val count: Int)

/**
 * The groups of channels (board 22's menu: [GROUPS_W] wide, its corners 24, its rows 12 in from it), opened with Left at the
 * left of the guide, or over the button of the page that lists them: each group's name and how many it holds, the one
 * listed ([current]) where one is, the focus on it as the menu comes. It fades in and out where it stands ([open]), [most]
 * tall at the most, its rows then going by under its edges. The page takes the keys that close it; [onFocused] tells it
 * which row the focus is on.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChannelGroups(open: Boolean, groups: List<ChannelGroup>, current: Int, most: Int, onPick: (Int) -> Unit, onFocused: (Int) -> Unit,
                  modifier: Modifier = Modifier) {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(open) { shown.animateTo(if (open) 1f else 0f, Motion.fade()) }
    val there by remember { derivedStateOf { shown.value > 0f } }
    if (!open && !there) return
    val focus = remember { FocusRequester() }
    val at = current.coerceIn(0, groups.lastIndex.coerceAtLeast(0))
    val list = rememberLazyListState((at - GROUPS_OVER).coerceAtLeast(0))
    LaunchedEffect(open) {
        if (!open) return@LaunchedEffect
        awaitFrame()
        runCatching { focus.requestFocus() }
    }
    Box(modifier
        .graphicsLayer {
            alpha = shown.value
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }
        .width(GROUPS_W.dp)
        .heightIn(max = most.dp)
        .glass(GROUPS_RADIUS.dp)) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides rememberListPivot(Space.S12.dp, list = list)) {
            LazyColumn(Modifier.fadingEdges(list), list, contentPadding = PaddingValues(Space.S12.dp)) {
                itemsIndexed(groups) { i, group ->
                    VideoPanelRow(group.name, onClick = { onPick(i) }, modifier = if (i == at) Modifier.focusRequester(focus) else Modifier,
                        current = i == at, onFocused = { if (it) onFocused(i) }, trailing = { p -> RowValue(group.count.toString(), p) })
                }
            }
        }
    }
}

/** The groups' menu (board 22): its width and corners, and how many rows show over the one listed as it comes. */
const val GROUPS_W = 470
private const val GROUPS_RADIUS = 24
private const val GROUPS_OVER = 3

/**
 * The number typed on the remote or the phone's pad (board 15), floating at the top right over the channel, which plays on:
 * its [digits] large, the accent's stroke after them while another may follow ([typing]), and beside them the channel they
 * name with [line] under it, or that no channel has it.
 */
@Composable
fun NumberBox(digits: String, typing: Boolean, name: String?, line: String?, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val figures = remember(look) { inter(BOX_FIGURES, 800, look.text, line = BOX_FIGURES, tracking = .02f, tabular = true) }
    Row(modifier.glass(BOX_RADIUS.dp).padding(horizontal = BOX_SIDE.dp, vertical = BOX_GAP.dp), Arrangement.spacedBy(BOX_GAP.dp),
        Alignment.CenterVertically) {
        val accent = Brisa.accent
        BasicText(remember(digits, typing, accent) {
            buildAnnotatedString {
                append(digits)
                if (typing) withStyle(SpanStyle(color = accent)) { append("_") }
            }
        }, style = figures, maxLines = 1, softWrap = false)
        if (name != null || line != null) Column(Modifier.widthIn(max = BOX_WORDS.dp)) {
            if (name != null) BasicText(name, style = Type.cardName, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (line != null) BasicText(line, style = Type.cardLine, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private const val BOX_FIGURES = 64
private const val BOX_RADIUS = 22
private const val BOX_SIDE = 30
private const val BOX_GAP = 22
/** The channel's words beside the number, at most: a longer name ends in an ellipsis. */
private const val BOX_WORDS = 420
