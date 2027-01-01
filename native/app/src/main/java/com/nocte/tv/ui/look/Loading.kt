package com.nocte.tv.ui.look

import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.roundToInt

/** The loading mark's sizes, in board pixels: inline (in a button, a row's line), a page's area, the player. */
enum class MarkSize(val px: Int) { SMALL(32), MEDIUM(56), LARGE(88) }

/**
 * When the loading mark shows (pure: LoadingMarkTest). Only once a wait has lasted [DELAY_MS], so a quick load never
 * flashes it; then it comes in over [IN_MS] and goes over [OUT_MS] once the wait ends, opacity alone.
 */
internal object MarkTiming {
    const val DELAY_MS = 400L
    const val IN_MS = 200L
    const val OUT_MS = 160L

    /** The mark's opacity [waitedMs] into a wait that began with nothing on show. */
    fun opacity(waitedMs: Long): Float = if (waitedMs < DELAY_MS) 0f else coming(waitedMs - DELAY_MS, 0f)

    /** Coming in, [sinceMs] after it began to, from [from] (what showed then). */
    fun coming(sinceMs: Long, from: Float): Float = (from + sinceMs.coerceAtLeast(0L).toFloat() / IN_MS).coerceIn(0f, 1f)

    /** Going, [sinceMs] after the wait ended with the mark at [from]: as fast as a whole mark goes in [OUT_MS]. */
    fun going(sinceMs: Long, from: Float): Float = (from - sinceMs.coerceAtLeast(0L).toFloat() / OUT_MS).coerceIn(0f, 1f)
}

/**
 * The mark's moon (Brisa's board 16; its measures pure: LoadingMarkTest): a disc, and the part of it that is lit, what a
 * circle as large as the disc leaves uncovered as it crosses it from its right to its left. So it wanes from full to a
 * crescent at its left, is new, and waxes from a crescent at its right to full again. It holds each of its [PHASES]
 * [HOLD_MS], then eases to the next over [MORPH_MS]; the cycle's end is its start, so it never jumps.
 */
internal object MarkMoon {
    /** From a full moon to the next: full, gibbous, a crescent, new, a crescent, gibbous. */
    const val PHASES = 6
    const val HOLD_MS = 260L
    const val MORPH_MS = 640L
    const val STEP_MS = HOLD_MS + MORPH_MS
    const val CYCLE_MS = STEP_MS * PHASES
    /** Between the disc and its square's edge, in board pixels, at every size. */
    const val MARGIN = 2f

    /** The phase [ms] into the wait: 0 full, .5 new, on to 1, full again. */
    fun phase(ms: Long): Float {
        val at = Math.floorMod(ms, CYCLE_MS)
        val step = at / STEP_MS
        val into = at - step * STEP_MS
        val t = if (into <= HOLD_MS) 0f else ease((into - HOLD_MS).toFloat() / MORPH_MS)
        return (step + t) / PHASES
    }

    /** Smoothstep: still at both ends, so a phase held and the move to the next meet without a jump. */
    private fun ease(x: Float): Float = x * x * (3f - 2f * x)

    /** How far right of the disc's middle the crossing circle's is, in a mark [size] across: outside the disc at a full moon. */
    fun shift(phase: Float, size: Float): Float = (1f - 2f * phase) * size

    /** The disc's radius, and the crossing circle's, in a mark [size] across, [margin] its own pixels of [MARGIN]. */
    fun radius(size: Float, margin: Float = MARGIN): Float = size / 2f - margin

    /**
     * Where the two circles meet, their middles [apart] and [radius] each: the angle from the line between them, in degrees.
     * 0 where they no longer do (a full moon), 90 where one covers the other (a new one).
     */
    fun meet(apart: Float, radius: Float): Float =
        Math.toDegrees(acos((apart / (2f * radius)).coerceIn(0f, 1f)).toDouble()).toFloat()

    /**
     * The lit part at [phase] into [path], round [x], [y], in a mark [size] across: along the disc's edge from where the
     * circles meet round the lit side, and back along the crossing circle's. The path is kept and rewound, and the arcs
     * given by their sides: nothing is made as it draws. Nothing lit at a new moon.
     */
    fun trace(path: Path, x: Float, y: Float, size: Float, phase: Float, margin: Float = MARGIN) {
        val lit = path.asAndroidPath()
        lit.rewind()
        val r = radius(size, margin)
        val shift = shift(phase, size)
        val apart = abs(shift)
        if (apart < NEW || r <= 0f) return
        if (apart >= 2f * r) {
            lit.addCircle(x, y, r, android.graphics.Path.Direction.CW)
            return
        }
        val meet = meet(apart, r)
        // The crossing circle's side of the disc, and from there round the other one: the disc's arc, then its own
        val side = if (shift > 0f) 0f else 180f
        lit.arcTo(x - r, y - r, x + r, y + r, side + meet, 360f - 2f * meet, true)
        lit.arcTo(x + shift - r, y - r, x + shift + r, y + r, side + 180f + meet, -2f * meet, false)
        lit.close()
    }

    /** Nearer than this, in pixels, the circles are one: a new moon. */
    private const val NEW = .01f
}

/**
 * How much of the loading mark shows, 0 to 1, while [loading] says a wait is under way: nothing for its first
 * [MarkTiming.DELAY_MS], then in over 200 ms; out over 160 ms once it ends. What shows with the mark (the player's
 * cover) follows the same, so the two come and go together.
 */
@Composable
fun rememberLoadingShown(loading: Boolean): State<Float> {
    val shown = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(loading) {
        val from = shown.floatValue
        if (!loading && from == 0f) return@LaunchedEffect
        // While the wait is still short nothing asks for frames
        if (loading && from == 0f) delay(MarkTiming.DELAY_MS)
        val begun = withFrameMillis { it }
        while (true) {
            val since = withFrameMillis { it } - begun
            val now = if (loading) MarkTiming.coming(since, from) else MarkTiming.going(since, from)
            shown.floatValue = now
            if (now == (if (loading) 1f else 0f)) break
        }
    }
    return shown
}

/**
 * Nocte's wait (Brisa's board 16): a moon that goes through its phases, held a moment at each ([MarkMoon]), its disc the
 * look's track and its lit part the accent (the household, 30 December 2026; the words' tone before). It shows only after [loading] has
 * held 400 ms, comes in over 200 ms and goes over 160 ([rememberLoadingShown]). It is drawn centred in whatever room
 * [modifier] gives it (its own [size] at least), so a screen places it where its content will come. A [halo] says it lies on
 * video or artwork: a soft dark glow under it, baked once ([Glows]); there, and on a ground dark in both variants
 * ([night]), it is the accent's own light, its disc a white track. Only its drawing runs
 * each frame (a path of two arcs), never its composition; it moves with Menos animaciones too (Motion's one exception: a
 * mark that waits moves).
 */
@Composable
fun LoadingMark(loading: Boolean, modifier: Modifier = Modifier, size: MarkSize = MarkSize.MEDIUM,
                night: Boolean = false, halo: Color? = null) {
    val shown = rememberLoadingShown(loading)
    val visible by remember { derivedStateOf { shown.value > 0f } }
    // The moon moves only while the mark shows: frames are asked for then alone
    val clock = remember { mutableLongStateOf(0L) }
    if (visible) {
        LaunchedEffect(Unit) {
            val begun = withFrameMillis { it }
            while (true) clock.longValue = withFrameMillis { it } - begun
        }
    }
    val lit = remember { Path() }
    val look = LocalLook.current
    val words = stringResource(R.string.loading)
    Box(modifier
        .defaultMinSize(size.px.dp, size.px.dp)
        .then(if (visible) Modifier.semantics { contentDescription = words } else Modifier)
        .drawWithCache {
            val side = size.px.dp.toPx()
            val dark = night || halo != null
            val glow = halo?.let { Glows.of(side.roundToInt(), it) }
            onDrawBehind {
                val opacity = shown.value
                if (opacity <= 0f) return@onDrawBehind
                if (glow != null) drawImage(glow, Offset(center.x - glow.width / 2f, center.y - glow.height / 2f), alpha = opacity)
                moon(lit, side, MarkMoon.phase(clock.longValue), moonTone(dark), moonDisc(dark, look), opacity)
            }
        })
}

/** [LoadingMark] still at a [phase], [px] across (the kit's board); on video or artwork with its [halo]. */
@Composable
internal fun LoadingMarkFace(phase: Float, px: Int = MarkSize.MEDIUM.px, modifier: Modifier = Modifier, halo: Color? = null) {
    val lit = remember { Path() }
    Spacer(modifier.size(px.dp).drawBehind {
        val look = Brisa.look
        halo?.let {
            val glow = Glows.of(size.width.roundToInt(), it)
            drawImage(glow, Offset(center.x - glow.width / 2f, center.y - glow.height / 2f))
        }
        moon(lit, size.width, phase, moonTone(halo != null), moonDisc(halo != null, look), 1f)
    })
}

/** The moon in the middle of this draw, [side] pixels across at [phase]: its [disc], and over it its [lit] part in [tone]. */
private fun DrawScope.moon(lit: Path, side: Float, phase: Float, tone: Color, disc: Color, alpha: Float) {
    val margin = MarkMoon.MARGIN.dp.toPx()
    drawCircle(disc, MarkMoon.radius(side, margin), alpha = alpha)
    MarkMoon.trace(lit, center.x, center.y, side, phase, margin)
    drawPath(lit, tone, alpha = alpha)
}

/** The moon's lit part: the accent, its own light on what is [dark] in both variants. */
private fun moonTone(dark: Boolean): Color = if (dark) Brisa.look.accentNight else Brisa.accent

/** The moon's disc under it: the look's track, a white one on what is [dark]. */
private fun moonDisc(dark: Boolean, look: Look): Color = if (dark) Look.Dark.track else look.track

/**
 * The glow under a mark over video: this many times the mark's size across, and how much of its colour shows from its
 * middle out ([GLOW_STOPS], parts of its radius): a soft shadow that fades smoothly, darkest under the moon.
 */
private const val GLOW = 2.2f
private val GLOW_STOPS = floatArrayOf(0f, .3f, .45f, .7f, 1f)
private val GLOW_SHARES = floatArrayOf(.45f, .7f, .7f, .25f, 0f)

/**
 * The soft dark glow under a mark over video, made once a size and colour on the CPU and then only copied (a gradient
 * drawn every frame costs the Streamer; native/docs/spike.md).
 */
private object Glows {
    private val made = HashMap<Pair<Int, Int>, ImageBitmap>()

    @Synchronized
    fun of(diameter: Int, color: Color): ImageBitmap = made.getOrPut(diameter to color.toArgb()) {
        val side = (diameter * GLOW).roundToInt().coerceAtLeast(2)
        val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val half = side / 2f
        val colors = GLOW_SHARES.map { share -> color.copy(alpha = color.alpha * share).toArgb() }.toIntArray()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = RadialGradient(half, half, half, colors, GLOW_STOPS, Shader.TileMode.CLAMP)
        }
        android.graphics.Canvas(bitmap).drawCircle(half, half, half, paint)
        bitmap.prepareToDraw()
        bitmap.asImageBitmap()
    }
}

/**
 * A wait where what it brings will stand (board 16): the kit's wait beside what is being waited for, in a card; inside a
 * panel ([bare]) the two alone, the panel's own surface round them. It comes once the wait has lasted
 * ([rememberLoadingShown]).
 */
@Composable
fun WaitCard(words: String, modifier: Modifier = Modifier, waiting: Boolean = true, bare: Boolean = false) {
    val shown = rememberLoadingShown(waiting)
    Row(modifier
        .graphicsLayer {
            alpha = shown.value
            compositingStrategy = pageFade
        }
        .then(if (bare) Modifier else Modifier
            .drawBehind { surface(Brisa.look.surface, WAIT_CORNER.dp.toPx()) }
            .padding(horizontal = WAIT_SIDE.dp, vertical = Space.S28.dp)),
        Arrangement.spacedBy(WAIT_GAP.dp), Alignment.CenterVertically) {
        LoadingMark(waiting, size = MarkSize.MEDIUM)
        BasicText(words, style = Type.cardName, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

private const val WAIT_CORNER = 18
private const val WAIT_SIDE = 36
private const val WAIT_GAP = 22
