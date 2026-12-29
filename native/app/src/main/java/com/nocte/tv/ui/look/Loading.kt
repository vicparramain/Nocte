package com.nocte.tv.ui.look

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The loading mark's sizes, in board pixels: inline (in a button, a row's line), a page's area, the player. */
enum class MarkSize(val px: Int) { SMALL(32), MEDIUM(56), LARGE(88) }

/**
 * When and how the loading mark shows (pure: LoadingMarkTest). Only once a wait has lasted [DELAY_MS], so a quick load
 * never flashes it; then it comes in over [IN_MS] and goes over [OUT_MS] once the wait ends, opacity alone. The whole
 * turns steadily, once round every [TURN_MS], while its outline breathes from form to form ([MarkForm]).
 */
internal object MarkTiming {
    const val DELAY_MS = 400L
    const val IN_MS = 200L
    const val OUT_MS = 160L
    const val TURN_MS = 2400L

    /** The mark's opacity [waitedMs] into a wait that began with nothing on show. */
    fun opacity(waitedMs: Long): Float = if (waitedMs < DELAY_MS) 0f else coming(waitedMs - DELAY_MS, 0f)

    /** Coming in, [sinceMs] after it began to, from [from] (what showed then). */
    fun coming(sinceMs: Long, from: Float): Float = (from + sinceMs.coerceAtLeast(0L).toFloat() / IN_MS).coerceIn(0f, 1f)

    /** Going, [sinceMs] after the wait ended with the mark at [from]: as fast as a whole mark goes in [OUT_MS]. */
    fun going(sinceMs: Long, from: Float): Float = (from - sinceMs.coerceAtLeast(0L).toFloat() / OUT_MS).coerceIn(0f, 1f)

    /** Where the mark has turned [ms] after it began, in degrees clockwise: a whole turn each [TURN_MS], steady. */
    fun angle(ms: Long): Float = (Math.floorMod(ms, TURN_MS) * 360f / TURN_MS)
}

/**
 * The mark's outline (pure: LoadingMarkTest): soft forms of glass it breathes through, one to the next, as Material 3
 * Expressive's loading indicator morphs (the roadmap's idea, in Nocte's restraint): a circle, a cushion of four, a
 * cookie of six, a soft triangle, a scalloped sun of eight, a flower of five. Each holds [HOLD_MS], then the outline
 * eases to the next over [MORPH_MS], with no jump at either end (springs without bounce).
 */
internal object MarkForm {
    /** Each form: its lobes, and how deep the outline dips between two, as a part of its radius (a circle has none). */
    val FORMS: List<Pair<Int, Float>> = listOf(0 to 0f, 4 to .11f, 6 to .10f, 3 to .14f, 8 to .07f, 5 to .12f)
    const val HOLD_MS = 260L
    const val MORPH_MS = 640L
    const val STEP_MS = HOLD_MS + MORPH_MS
    /** The rim's stroke, as a part of the mark's size, and the outline's points round a turn. */
    const val STROKE = .05f
    const val POINTS = 72

    /** The rim's stroke for a mark [size] across, at least a pixel and a half so the smallest stays crisp. */
    fun stroke(size: Float): Float = (size * STROKE).coerceAtLeast(1.5f)

    /** The outline's radius at a lobe's tip: the rim kept inside the mark's square. */
    fun outer(size: Float): Float = (size - stroke(size)) / 2f

    /** The outline's radius at [theta] (radians) [ms] into the wait, as a part of [outer]'s: 1 at a lobe's tip. */
    fun radius(theta: Float, ms: Long): Float {
        val step = Math.floorMod(ms, STEP_MS * FORMS.size)
        val index = (step / STEP_MS).toInt()
        val into = step - index * STEP_MS
        val t = if (into <= HOLD_MS) 0f else ease((into - HOLD_MS).toFloat() / MORPH_MS)
        val from = form(FORMS[index], theta)
        val to = form(FORMS[(index + 1) % FORMS.size], theta)
        return from + (to - from) * t
    }

    /** [form]'s radius at [theta]: its tips at 1, its dips the form's depth in. */
    private fun form(form: Pair<Int, Float>, theta: Float): Float = 1f - form.second * (1f - cos(form.first * theta)) / 2f

    /** Smoothstep: still at both ends, so a form held and the next one's start meet without a jump. */
    private fun ease(x: Float): Float = x * x * (3f - 2f * x)

    /** [path] traced round [center] at [ms]: the outline [outer] across at its tips, turned as [MarkTiming] turns it. */
    fun trace(path: Path, center: Offset, outer: Float, ms: Long) {
        path.rewind()
        val turn = MarkTiming.angle(ms) * (PI / 180.0).toFloat()
        for (i in 0 until POINTS) {
            val theta = i * (2f * PI.toFloat() / POINTS)
            val r = outer * radius(theta, ms)
            val x = center.x + r * cos(theta + turn)
            val y = center.y + r * sin(theta + turn)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }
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
 * Nocte's loader: a small form of glass, the kit's tint with its sheen from the top under a bright rim, white (never the
 * light, which is the focus's and the main action's alone), whose outline breathes from one soft form to the next as it
 * turns slowly ([MarkForm]: Material 3 Expressive's morphing indicator, in Nocte's restraint). It shows only after
 * [loading] has held 400 ms, comes in over 200 ms and goes over 160 ([rememberLoadingShown]). It is drawn centred in
 * whatever room [modifier] gives it (its own [size] at least), so a screen places it where its content will come. A
 * [halo] says it lies on video or artwork: a soft dark glow under it, baked once ([Glows]), and its glass a little
 * stronger. [color] is kept for its callers: Nocte's themes are all dark, the mark white in each. Only its drawing runs
 * each frame (the outline's points and two fills), never its composition (Motion's one exception: a mark that waits moves).
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun LoadingMark(loading: Boolean, modifier: Modifier = Modifier, size: MarkSize = MarkSize.MEDIUM,
                color: Color = LocalLook.current.text, halo: Color? = null) {
    val shown = rememberLoadingShown(loading)
    val visible by remember { derivedStateOf { shown.value > 0f } }
    // The outline moves only while the mark shows: frames are asked for then alone
    val clock = remember { mutableLongStateOf(0L) }
    if (visible) {
        LaunchedEffect(Unit) {
            val begun = withFrameMillis { it }
            while (true) clock.longValue = withFrameMillis { it } - begun
        }
    }
    val outline = remember { Path() }
    val strong = halo != null
    val words = stringResource(R.string.loading)
    Box(modifier
        .defaultMinSize(size.px.dp, size.px.dp)
        .then(if (visible) Modifier.semantics { contentDescription = words } else Modifier)
        .drawWithCache {
            val side = size.px.dp.toPx()
            val outer = MarkForm.outer(side)
            val rim = Stroke(MarkForm.stroke(side), join = StrokeJoin.Round)
            // The glass's tint, lighter at its top: the kit's sheen, the light from above wherever the form has turned
            val middle = this.size.height / 2f
            val glass = Brush.verticalGradient(listOf(Color.White.copy(alpha = if (strong) GLASS_TOP_ON_ART else GLASS_TOP),
                Color.White.copy(alpha = if (strong) GLASS_FOOT_ON_ART else GLASS_FOOT)),
                startY = middle - outer, endY = middle + outer)
            val glow = halo?.let { Glows.of(side.roundToInt(), it) }
            onDrawBehind {
                val opacity = shown.value
                if (opacity <= 0f) return@onDrawBehind
                if (glow != null) drawImage(glow, Offset(center.x - glow.width / 2f, center.y - glow.height / 2f), alpha = opacity)
                MarkForm.trace(outline, center, outer, clock.longValue)
                drawPath(outline, glass, alpha = opacity)
                drawPath(outline, RIM, alpha = opacity, style = rim)
            }
        })
}

/** The glass's tint at its top and foot, on a page and over a picture; its rim, bright. */
private const val GLASS_TOP = .24f
private const val GLASS_FOOT = .06f
private const val GLASS_TOP_ON_ART = .30f
private const val GLASS_FOOT_ON_ART = .12f
private val RIM = Color.White.copy(alpha = .86f)

/**
 * The glow under a mark over video: this many times the mark's size across, and how much of its colour shows from its
 * middle out ([GLOW_STOPS], parts of its radius): a soft shadow that fades smoothly, darkest under the form.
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
