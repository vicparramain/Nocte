package com.nocte.tv.ui.look

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.Choreographer
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.nocte.tv.Out
import com.nocte.tv.Quiet
import com.nocte.tv.Tuning
import com.nocte.tv.weather.Weather
import com.nocte.tv.weather.WeatherKeeper
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.Random
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Nocte's Ambiente on the screen (28 December 2026). Each mood is a light and what it catches: a faint glow somewhere over
 * the artwork (a cold lamp in the rain, the moon over snow, a fire's glow at the foot, a shaft of light for the dust), and
 * specks that show brightest where that light falls on them and fade into the dark elsewhere, as rain shows under a street
 * lamp at night. Calm and slow, matte as the glass: soft dots and fine streaks, nothing crisp or busy.
 */

/**
 * The Ambiente over the artwork ([Atmosphere]: the household's choice and what it draws now). It goes right after the
 * artwork and its shade, under every word and every piece of glass: on Inicio under the spotlight and the rows.
 *
 * Light on the Streamer: one baked picture for the light, at most [Motes.MOST] plain shapes for the specks, no blur and no
 * layer of pixels; 20 frames a second (rain's 30), 12 while the screen moves (a key's rows, [stir]'s new title), fewer
 * specks when frames come late ([Cadence]). It fades out while [hidden] (a card's menu) or with Nocte not in front (Panel
 * rápido over it), never frozen mid-air, and stops at once under a page or the player ([LocalCovered]) or in the
 * background.
 */
@Composable
fun AtmosphereLayer(hidden: Boolean = false, stir: Any? = null) {
    if (!Tuning.on("atmosphere")) return
    val context = LocalContext.current
    val covered = LocalCovered.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    // The night, the sky and a special day, read again each minute
    val minute by produceState(System.currentTimeMillis() / MINUTE_MS) {
        while (true) {
            delay(MINUTE_MS - System.currentTimeMillis() % MINUTE_MS + 50L)
            value = System.currentTimeMillis() / MINUTE_MS
        }
    }
    // Android's animations, read again each time the screen shows
    val system = remember(covered) { Atmosphere.systemAnimations(context) }
    val mode = Atmosphere.mode(context)
    val standIn = Atmosphere.standIn
    val effect = when {
        standIn != null -> standIn
        Motion.less || !system -> AtmosphereEffect.NONE
        else -> {
            val now = minute * MINUTE_MS / 1000
            // The sky the clock shows, for the place in use (never logged)
            Atmosphere.effect(mode, Weather.shown(WeatherKeeper.sky, WeatherKeeper.spot, now), now, LocalDate.now())
        }
    }
    SideEffect { Atmosphere.drawn = effect }
    LaunchedEffect(effect) {
        if (standIn == null) Out.i("atmosphere: ${effect.name.lowercase()} (${mode.name.lowercase()})")
    }
    val running = !covered && lifecycle.isAtLeast(Lifecycle.State.STARTED)
    val shown = !hidden && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    // Its own layer: each frame records its own shapes again, nothing else of the screen
    Spacer(Modifier.fillMaxSize().graphicsLayer().then(
        NightElement(effect, running, shown, stir, if (standIn != null) Atmosphere.standInSeed else null)))
}

/**
 * A glass piece under snow: a faint frost down from its top edge while the Ambiente snows ([Atmosphere.drawn]); [radius]
 * its corners.
 */
fun Modifier.snowRim(radius: Dp): Modifier = drawWithCache {
    val depth = min(FROST_DEPTH.dp.toPx(), size.height)
    val frost = Brush.verticalGradient(0f to Color(0x2EF2F6FF), .5f to Color(0x0FF2F6FF), 1f to Color.Transparent,
        startY = 0f, endY = depth)
    val corner = CornerRadius(radius.toPx())
    onDrawWithContent {
        drawContent()
        if (Atmosphere.drawn == AtmosphereEffect.SNOW) drawRoundRect(frost, size = Size(size.width, depth), cornerRadius = corner)
    }
}

private const val FROST_DEPTH = 30
private const val MINUTE_MS = 60_000L
/** After a key, this long at the busy pace: the rows glide, the menu moves. */
private const val KEY_BUSY_MS = 500L
/** After the spotlight's new title, or the screen showing again: its picture's fade and its words'. */
private const val STIR_BUSY_MS = 900L
/** In as the screen shows, out under a menu. */
private const val FADE_IN_MS = 900f
private const val FADE_OUT_MS = 320f
/** A late frame moves the fade no further than this: the first after a stall jumps nowhere. */
private const val FADE_STEP_MOST_MS = 100f

private class Unset

/** [AtmosphereLayer]'s node; [still] the shots' seed (a still frame), null on the TV. */
private data class NightElement(val effect: AtmosphereEffect, val running: Boolean, val shown: Boolean, val stir: Any?,
                                val still: Long?) : ModifierNodeElement<NightNode>() {
    override fun create() = NightNode().also { it.set(effect, running, shown, stir, still) }

    override fun update(node: NightNode) = node.set(effect, running, shown, stir, still)
}

/**
 * The Ambiente drawing: Choreographer's refreshes while anything shows, [Cadence] saying which to draw at; each drawn one
 * moves the specks by the time really passed and draws its own layer again ([invalidateDraw]). Nothing is made a frame. A
 * new mood comes in once the last has faded out.
 */
private class NightNode : Modifier.Node(), DrawModifierNode, LayoutAwareModifierNode, CompositionLocalConsumerModifierNode {
    private val motes = Motes()
    private val cadence = Cadence()
    private var wanted = AtmosphereEffect.NONE
    private var running = false
    private var shown = false
    private var still: Long? = null
    private var stir: Any? = Unset()
    /** How much shows, 0 to 1, drawn eased. */
    private var veil = 0f
    private var looping = false
    private var lastDrawnNs = 0L
    private var busyUntilMs = 0L
    private var width = 0
    private var height = 0
    private val frame = Choreographer.FrameCallback { now -> onFrame(now) }

    override val shouldAutoInvalidate: Boolean get() = false

    fun set(effect: AtmosphereEffect, running: Boolean, shown: Boolean, stir: Any?, still: Long?) {
        if (stir != this.stir) {
            this.stir = stir
            busy(STIR_BUSY_MS)
        }
        if (running && !this.running) busy(STIR_BUSY_MS)
        wanted = effect
        this.running = running
        this.shown = shown
        this.still = still
        if (isAttached) refresh()
    }

    override fun onAttach() = refresh()

    override fun onDetach() = stop()

    override fun onRemeasured(size: IntSize) {
        if (size.width == width && size.height == height) return
        width = size.width
        height = size.height
        // The same mood again over the new size
        if (motes.effect != AtmosphereEffect.NONE) motes.seed(motes.effect, width, height, still ?: System.nanoTime(), SystemClock.uptimeMillis())
        refresh()
    }

    /** Nothing out of sight; the shots' still frame; else the loop while anything is to show. */
    private fun refresh() {
        if (!running) {
            stop()
            if (veil > 0f) {
                veil = 0f
                invalidateDraw()
            }
            return
        }
        if (width == 0) return
        val seed = still
        if (seed != null) {
            stop()
            if (motes.effect != wanted || motes.seedUsed != seed) motes.seed(wanted, width, height, seed, SystemClock.uptimeMillis())
            veil = if (shown && wanted != AtmosphereEffect.NONE) 1f else 0f
            invalidateDraw()
            return
        }
        if (veil <= 0f && motes.effect != wanted) fresh()
        if (target() > 0f || veil > 0f) start() else stop()
    }

    private fun fresh() {
        motes.seed(wanted, width, height, System.nanoTime(), SystemClock.uptimeMillis())
        cadence.restart()
    }

    private fun target(): Float = if (shown && wanted != AtmosphereEffect.NONE && motes.effect == wanted) 1f else 0f

    private fun busy(ms: Long) {
        busyUntilMs = maxOf(busyUntilMs, SystemClock.uptimeMillis() + ms)
    }

    private fun start() {
        if (looping) return
        looping = true
        lastDrawnNs = 0L
        // The TV may have changed its rate (to a film's and back) since the last time
        val hz = runCatching { currentValueOf(LocalView).display?.refreshRate ?: 0f }.getOrDefault(0f)
        if (hz > 10f) cadence.refreshNs = (1_000_000_000.0 / hz).toLong()
        cadence.restart()
        Choreographer.getInstance().postFrameCallback(frame)
    }

    private fun stop() {
        if (!looping) return
        looping = false
        Choreographer.getInstance().removeFrameCallback(frame)
    }

    private fun onFrame(now: Long) {
        if (!looping) return
        Choreographer.getInstance().postFrameCallback(frame)
        val uptime = SystemClock.uptimeMillis()
        val busy = uptime < busyUntilMs || uptime - Quiet.lastKeyAt < KEY_BUSY_MS
        val spare = cadence.spare
        cadence.refresh(now, busy)
        if (cadence.spare && !spare) Out.i("atmosphere: frames came late, half the specks from now")
        if (!Cadence.due(now, lastDrawnNs, motes.frameNs, busy, cadence.spare, cadence.refreshNs)) return
        if (lastDrawnNs != 0L) {
            val passed = now - lastDrawnNs
            // A long stall moves three ticks at most, so nothing jumps
            val ticks = min(3f, passed / Motes.TICK_NS)
            val ms = min(passed / 1_000_000f, FADE_STEP_MOST_MS)
            val target = target()
            veil = if (target > veil) min(target, veil + ms / FADE_IN_MS) else maxOf(target, veil - ms / FADE_OUT_MS)
            if (veil <= 0f && motes.effect != wanted) fresh()
            motes.step(ticks, cadence.spare, uptime)
            invalidateDraw()
        }
        lastDrawnNs = now
        if (veil <= 0f && target() <= 0f) stop()
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (veil > 0f) motes.draw(this, veil * veil * (3f - 2f * veil), if (still != null) motes.seededAt else SystemClock.uptimeMillis())
    }
}

/** What a speck looks like. */
internal enum class Speck { STREAK, FLAKE, EMBER, MOTE, LEAF, SPARK, PETAL }

/**
 * A mood's light: an ellipse's centre ([x], [y], fractions of the screen's width and height), its half-width and
 * half-height ([w], [h], fractions of its width), turned by [turn] degrees, in [color] at [strength].
 */
internal class Lamp(val x: Float, val y: Float, val w: Float, val h: Float, val turn: Float, val color: Color, val strength: Float)

/**
 * A mood: [count] specks of [speck]; its [lamp]; how much of a speck shows away from the light ([dark], 0 to 1); and
 * how often it draws ([frameMs]: rain's quick fall at 30 a second, the slow ones at 20).
 */
internal class Mood(val count: Int, val speck: Speck, val lamp: Lamp, val dark: Float, val frameMs: Int)

internal val MOODS: Map<AtmosphereEffect, Mood> = mapOf(
    AtmosphereEffect.RAIN to Mood(46, Speck.STREAK, Lamp(.76f, .12f, .40f, .36f, 0f, Color(0xFFCFDDF5), .10f), .40f, 33),
    AtmosphereEffect.STORM to Mood(64, Speck.STREAK, Lamp(.62f, -.04f, .58f, .24f, 0f, Color(0xFFC4D4F2), .06f), .45f, 33),
    AtmosphereEffect.SNOW to Mood(48, Speck.FLAKE, Lamp(.72f, .08f, .44f, .40f, 0f, Color(0xFFE4ECFA), .09f), .50f, 50),
    AtmosphereEffect.COSY to Mood(28, Speck.EMBER, Lamp(.78f, 1.06f, .50f, .34f, 0f, Color(0xFFFF9F55), .12f), .55f, 50),
    AtmosphereEffect.CINEMA to Mood(36, Speck.MOTE, Lamp(.60f, .30f, .66f, .09f, 21f, Color(0xFFFFEFD6), .07f), .06f, 50),
    AtmosphereEffect.AUTUMN to Mood(20, Speck.LEAF, Lamp(.78f, .06f, .36f, .38f, 0f, Color(0xFFFFC07A), .10f), .45f, 50),
    AtmosphereEffect.NEW_YEAR to Mood(32, Speck.SPARK, Lamp(.70f, .14f, .32f, .28f, 0f, Color(0xFFFFD999), .06f), .50f, 50),
    AtmosphereEffect.SAKURA to Mood(26, Speck.PETAL, Lamp(.72f, .10f, .38f, .34f, 0f, Color(0xFFFFE3EC), .08f), .50f, 50),
)

/**
 * The specks: their places, speeds, sizes, glows, phases, depths and tones in the screen's pixels, sized for a 1920-wide
 * screen ([u] its pixel), speeds per [TICK_NS]; and the light's moments (the storm's flashes, New Year's far blooms).
 * Pure but for [draw]: the unit tests move them.
 */
internal class Motes {
    val x = FloatArray(MOST)
    val y = FloatArray(MOST)
    val vx = FloatArray(MOST)
    val vy = FloatArray(MOST)
    val sizes = FloatArray(MOST)
    val glow = FloatArray(MOST)
    val phase = FloatArray(MOST)
    val tone = IntArray(MOST)
    var effect = AtmosphereEffect.NONE
        private set
    var mood: Mood? = null
        private set
    var count = 0
        private set
    /** The specks moved and drawn: half of them while frames come late. */
    var shown = 0
        private set
    var seedUsed = 0L
        private set
    /** When it was seeded (uptime ms): the shots' still frame's moment. */
    var seededAt = 0L
        private set
    var width = 1920f
        private set
    var height = 1080f
        private set
    var u = 1f
        private set
    private val rng = Random()
    /** The storm's last flash and New Year's last bloom (uptime ms), and when the next comes. */
    private var flashAt = 0L
    private var nextFlash = 0L
    private var bloomAt = 0L
    private var nextBloom = 0L
    private var bloomX = 0f
    private var bloomY = 0f
    private var bloomR = 0f
    private var bloomTone = 0

    /** How long a frame of this mood is, in ns. */
    val frameNs: Long get() = (mood?.frameMs ?: 50) * 1_000_000L

    /** [effect]'s specks over a screen [w] by [h] pixels, from [seed], at [nowMs] (uptime). */
    fun seed(effect: AtmosphereEffect, w: Int, h: Int, seed: Long, nowMs: Long) {
        this.effect = effect
        mood = MOODS[effect]
        seedUsed = seed
        seededAt = nowMs
        rng.setSeed(seed)
        width = w.toFloat()
        height = h.toFloat()
        u = width / UNITS
        count = min(mood?.count ?: 0, MOST)
        shown = count
        flashAt = 0L
        nextFlash = nowMs + 4000 + rng.nextInt(5000)
        // New Year's first bloom at its height as the mood comes in (and in the shots' still frame)
        bloomAt = 0L
        nextBloom = nowMs - BLOOM_PEAK_MS
        for (i in 0 until count) {
            x[i] = rng.nextFloat() * width
            y[i] = rng.nextFloat() * height
            phase[i] = rng.nextFloat() * PHASE_WRAP
            place(i)
        }
        if (effect == AtmosphereEffect.NEW_YEAR) bloom(nowMs)
    }

    /** Speck [i]'s speed, size, glow and tone for this mood. */
    private fun place(i: Int) {
        fun r() = rng.nextFloat()
        when (effect) {
            AtmosphereEffect.RAIN -> streak(i, fall = 11f + 5f * r(), slant = -1.8f, width = 1.3f + .6f * r(), glow = .18f + .22f * r(), 0xDCE8FF)
            AtmosphereEffect.STORM -> streak(i, fall = 15f + 6f * r(), slant = -3.4f, width = 1.4f + .7f * r(), glow = .20f + .24f * r(), 0xD0DEFF)
            AtmosphereEffect.SNOW -> {
                // Three depths: far flakes small, faint and slow, near ones larger and quicker
                val depth = i % 3
                val k = .85f + .3f * r()
                sizes[i] = SNOW_SIZE[depth] * k * u
                vy[i] = SNOW_FALL[depth] * k * u
                vx[i] = (r() - .5f) * .3f * u
                glow[i] = SNOW_GLOW[depth] * (.8f + .4f * r())
                tone[i] = 0xF2F6FF
            }
            AtmosphereEffect.COSY -> {
                // Rising from round the fire, under the light
                x[i] = fire()
                vy[i] = -(.5f + .8f * r()) * u
                vx[i] = (r() - .5f) * .25f * u
                sizes[i] = (1.4f + 1.8f * r()) * u
                glow[i] = .34f + .40f * r()
                tone[i] = if (r() < .5f) 0xFFB061 else 0xFF8A3D
            }
            AtmosphereEffect.CINEMA -> {
                vx[i] = (r() - .5f) * .30f * u
                vy[i] = (r() - .5f) * .20f * u
                sizes[i] = (1.0f + 1.5f * r()) * u
                glow[i] = .50f + .45f * r()
                tone[i] = 0xFFF3DE
            }
            AtmosphereEffect.AUTUMN -> {
                vy[i] = (.9f + .9f * r()) * u
                vx[i] = (.5f + .7f * r()) * u
                sizes[i] = (5f + 3f * r()) * u
                glow[i] = .42f + .25f * r()
                tone[i] = LEAVES[rng.nextInt(LEAVES.size)]
            }
            AtmosphereEffect.NEW_YEAR -> {
                vy[i] = -(.4f + .8f * r()) * u
                vx[i] = (r() - .5f) * .3f * u
                sizes[i] = (1.2f + 1.4f * r()) * u
                glow[i] = .42f + .45f * r()
                tone[i] = if (r() < .5f) 0xFFE3A0 else 0xFFC870
            }
            AtmosphereEffect.SAKURA -> {
                vy[i] = (.6f + .7f * r()) * u
                vx[i] = (.35f + .6f * r()) * u
                sizes[i] = (3.2f + 1.8f * r()) * u
                glow[i] = .40f + .25f * r()
                tone[i] = if (r() < .5f) 0xFFCFDF else 0xFFE6EE
            }
            AtmosphereEffect.NONE -> Unit
        }
    }

    /** Somewhere along the fire, most often near its middle. */
    private fun fire(): Float =
        ((mood!!.lamp.x + (rng.nextFloat() + rng.nextFloat() - 1f) * .34f) * width).coerceIn(0f, width)

    private fun streak(i: Int, fall: Float, slant: Float, width: Float, glow: Float, rgb: Int) {
        vy[i] = fall * u
        vx[i] = slant * u
        sizes[i] = width * u
        this.glow[i] = glow
        tone[i] = rgb
    }

    /**
     * Everything moved by [ticks] (of [TICK_NS]), half the specks while [spare], at [nowMs] (uptime). A speck gone past an
     * edge comes back in at the other, somewhere along it; an ember, cooled, comes back at the fire.
     */
    fun step(ticks: Float, spare: Boolean, nowMs: Long) {
        shown = if (spare) (count + 1) / 2 else count
        if (effect == AtmosphereEffect.STORM && nowMs >= nextFlash) {
            flashAt = nowMs
            nextFlash = nowMs + 6000 + rng.nextInt(8000)
        }
        if (effect == AtmosphereEffect.NEW_YEAR && nowMs >= nextBloom) bloom(nowMs)
        val sway = when (effect) {
            AtmosphereEffect.SNOW -> .5f
            AtmosphereEffect.AUTUMN, AtmosphereEffect.SAKURA -> .7f
            AtmosphereEffect.COSY, AtmosphereEffect.NEW_YEAR, AtmosphereEffect.CINEMA -> .25f
            else -> 0f
        } * u
        val margin = MARGIN * u
        for (i in 0 until shown) {
            // Whole turns of everything drawn from it (the sway, a leaf's turn and flip, a spark's twinkle), so nothing
            // jumps as it wraps
            phase[i] = (phase[i] + .05f * ticks) % PHASE_WRAP
            x[i] += (vx[i] + sin(phase[i]) * sway) * ticks
            y[i] += vy[i] * ticks
            when {
                effect == AtmosphereEffect.COSY && y[i] < height * COOLED -> {
                    y[i] = height + margin * .5f
                    x[i] = fire()
                }
                y[i] > height + margin -> {
                    y[i] = -margin * .5f
                    x[i] = rng.nextFloat() * width
                }
                y[i] < -margin -> {
                    y[i] = height + margin * .5f
                    x[i] = rng.nextFloat() * width
                }
            }
            if (x[i] < -margin) x[i] = width + margin * .5f
            else if (x[i] > width + margin) x[i] = -margin * .5f
        }
    }

    /** A far firework's bloom from [nowMs], somewhere in the sky, and when the next comes. */
    private fun bloom(nowMs: Long) {
        bloomAt = nextBloom.coerceAtMost(nowMs)
        nextBloom = nowMs + 3500 + rng.nextInt(3500)
        bloomX = (.46f + .44f * rng.nextFloat()) * width
        bloomY = (.06f + .30f * rng.nextFloat()) * height
        bloomR = (150f + 110f * rng.nextFloat()) * u
        bloomTone = if (rng.nextBoolean()) 0xFFD27A else 0xFFC2B0
    }

    /** How much the light falls on a point: 1 at the lamp's heart, 0 past its ellipse, as its picture shows it. */
    fun light(px: Float, py: Float): Float {
        val lamp = mood?.lamp ?: return 0f
        var dx = px - lamp.x * width
        var dy = py - lamp.y * height
        if (lamp.turn != 0f) {
            val a = Math.toRadians(lamp.turn.toDouble())
            val c = cos(a).toFloat()
            val s = sin(a).toFloat()
            val along = dx * c + dy * s
            dy = -dx * s + dy * c
            dx = along
        }
        val nx = dx / (lamp.w * width)
        val ny = dy / (lamp.h * width)
        val f = (1f - (nx * nx + ny * ny)).coerceAtLeast(0f)
        return f * f
    }

    /** The light's strength now: the storm's flashes and the fire's breath on top of the lamp's own. */
    private fun strength(lamp: Lamp, nowMs: Long): Float = when (effect) {
        AtmosphereEffect.STORM -> lamp.strength + flash(nowMs)
        AtmosphereEffect.COSY -> {
            val t = nowMs / 1000f
            lamp.strength * (1f + .16f * sin(t * 2.03f) + .09f * sin(t * 5.56f + 1.3f) + .05f * sin(t * 13.4f + .4f))
        }
        else -> lamp.strength
    }

    /** The storm's lightning behind the clouds: a quick bright flash and a second, fainter one after it. */
    private fun flash(nowMs: Long): Float {
        if (flashAt == 0L) return 0f
        val t = nowMs - flashAt
        return when {
            t < 0 -> 0f
            t < 70 -> .30f * t / 70f
            t < 220 -> .30f * (1f - (t - 70) / 150f)
            t < 300 -> .16f * (t - 220) / 80f
            t < 700 -> .16f * (1f - (t - 300) / 400f)
            else -> 0f
        }
    }

    /** The specks and their light at [veil] (0 to 1) of their strength, at [nowMs] (uptime). */
    fun draw(scope: DrawScope, veil: Float, nowMs: Long) = with(scope) {
        val mood = mood ?: return@with
        val lamp = mood.lamp
        val strength = strength(lamp, nowMs)
        drawLamp(lamp.x * width, lamp.y * height, lamp.w * width, lamp.h * width, lamp.turn, lamp.color, strength * veil)
        if (effect == AtmosphereEffect.NEW_YEAR) {
            val t = (nowMs - bloomAt).toFloat()
            if (t in 0f..BLOOM_MS) {
                val rise = (t / BLOOM_PEAK_MS).coerceAtMost(1f)
                val fall = 1f - ((t - BLOOM_PEAK_MS) / (BLOOM_MS - BLOOM_PEAK_MS)).coerceIn(0f, 1f)
                val r = bloomR * (.6f + .4f * rise)
                drawLamp(bloomX, bloomY, r, r, 0f, Color(argb(255, bloomTone)), .22f * rise * fall * fall * veil)
            }
        }
        // The lightning lights the rain too
        val lit = if (effect == AtmosphereEffect.STORM) 1f + 2.4f * flash(nowMs) else 1f
        for (i in 0 until shown) {
            val light = light(x[i], y[i])
            var a = glow[i] * (mood.dark + (1f - mood.dark) * light) * lit
            when (mood.speck) {
                Speck.EMBER -> a *= ((y[i] / height - COOLED) / (1f - COOLED)).coerceIn(0f, 1f)
                Speck.SPARK, Speck.MOTE -> a *= .62f + .38f * sin(phase[i] * 2.4f)
                else -> Unit
            }
            a = (a * veil).coerceIn(0f, 1f)
            if (a < .01f) continue
            val color = Color(argb((a * 255f).roundToInt(), tone[i]))
            val at = Offset(x[i], y[i])
            val r = sizes[i]
            when (mood.speck) {
                Speck.STREAK -> drawLine(color, at, Offset(x[i] + vx[i] * 1.7f, y[i] + vy[i] * 1.7f), r, StrokeCap.Round)
                Speck.FLAKE, Speck.MOTE -> {
                    if (r > 2f * u) drawCircle(color.copy(alpha = a * .18f), r * 2.4f, at)
                    drawCircle(color, r, at)
                }
                Speck.EMBER, Speck.SPARK -> {
                    drawCircle(color.copy(alpha = a * .2f), r * 2.8f, at)
                    drawCircle(color, r, at)
                }
                Speck.LEAF, Speck.PETAL -> {
                    // Tumbling: turned by its phase, and flattened as it flips over
                    val flip = abs(cos(phase[i] * if (mood.speck == Speck.LEAF) 1.4f else 1.7f))
                    val flat = if (mood.speck == Speck.LEAF) .18f + .34f * flip else .24f + .40f * flip
                    rotate(Math.toDegrees(phase[i] * .8).toFloat(), at) {
                        drawOval(color, Offset(x[i] - r, y[i] - r * flat), Size(2f * r, 2f * r * flat))
                    }
                }
            }
        }
    }

    /** The baked light, [w] by [h] half-axes round ([cx], [cy]), turned [turn] degrees, in [color] at [alpha]. */
    private fun DrawScope.drawLamp(cx: Float, cy: Float, w: Float, h: Float, turn: Float, color: Color, alpha: Float) {
        if (alpha <= .005f) return
        val at = IntOffset((cx - w).roundToInt(), (cy - h).roundToInt())
        val sized = IntSize((2f * w).roundToInt().coerceAtLeast(1), (2f * h).roundToInt().coerceAtLeast(1))
        val picture = LampPicture.picture
        val tint = LampPicture.tint(color)
        if (turn == 0f) {
            drawImage(picture, dstOffset = at, dstSize = sized, alpha = alpha.coerceAtMost(1f), colorFilter = tint, filterQuality = FilterQuality.Low)
        } else {
            rotate(turn, Offset(cx, cy)) {
                drawImage(picture, dstOffset = at, dstSize = sized, alpha = alpha.coerceAtMost(1f), colorFilter = tint, filterQuality = FilterQuality.Low)
            }
        }
    }

    companion object {
        /** The most specks a mood has (the storm's 64). */
        const val MOST = 64
        /** Sizes and speeds are a 1920-wide screen's pixels. */
        const val UNITS = 1920f
        /** Speeds are per 1/30 s; each drawn frame moves them by the real time passed in those. */
        const val TICK_NS = 1_000_000_000f / 30f
        /** 40π: whole turns of the sway, a leaf's turn (0.8 times it) and flip (1.4, 1.7) and the twinkle (2.4). */
        const val PHASE_WRAP = (40 * Math.PI).toFloat()
        /** How far past an edge a speck goes before it comes back at the other, in board pixels. */
        const val MARGIN = 24f
        /** An ember has cooled out of sight this high up the screen (a fraction of its height). */
        const val COOLED = .25f
        private const val BLOOM_MS = 1800f
        private const val BLOOM_PEAK_MS = 260L
        private val SNOW_SIZE = floatArrayOf(1.6f, 2.6f, 4.0f)
        private val SNOW_FALL = floatArrayOf(.45f, .8f, 1.35f)
        private val SNOW_GLOW = floatArrayOf(.24f, .34f, .46f)
        private val LEAVES = intArrayOf(0xD9822F, 0xB5532A, 0xE0B04A)

        private fun argb(alpha: Int, rgb: Int): Int = (alpha.coerceIn(0, 255) shl 24) or (rgb and 0xFFFFFF)
    }
}

/**
 * Whether the screen keeps up: over each [WINDOW_NS], when 30 % or more of the refreshes came late (the main thread missed
 * the display's refresh), the Ambiente draws half its specks, a little less often, until it starts again. A stall of
 * several refreshes (a row being built) and the refreshes while the screen moves are not counted: that is the screen's
 * work, not the specks'. Pure: the unit tests feed it refreshes.
 */
internal class Cadence {
    /** The display's time between refreshes. */
    var refreshNs = 16_666_667L
    var spare = false
        private set
    private var lastNs = 0L
    private var windowNs = 0L
    private var refreshes = 0
    private var late = 0

    fun restart() {
        spare = false
        lastNs = 0L
        windowNs = 0L
        refreshes = 0
        late = 0
    }

    /** A refresh at [now], while the screen moves ([busy]) or not. */
    fun refresh(now: Long, busy: Boolean = false) {
        if (lastNs != 0L && !busy) {
            val gap = now - lastNs
            if (gap > 0 && gap <= refreshNs * 4) {
                refreshes++
                if (gap * 2 > refreshNs * 3) late++
            }
        }
        lastNs = now
        if (windowNs == 0L) {
            windowNs = now
        } else if (now - windowNs >= WINDOW_NS) {
            if (refreshes >= 30 && late * 10 >= refreshes * 3) spare = true
            refreshes = 0
            late = 0
            windowNs = now
        }
    }

    companion object {
        const val WINDOW_NS = 3_000_000_000L
        /** While the screen moves, about 12 frames a second, so the move gets the time. */
        const val BUSY_NS = 1_000_000_000L / 12

        /**
         * Whether to draw at the refresh [now], the last drawn at [lastDrawnNs] (0: none yet): a mood's [frameNs], half
         * again as long while [spare], at least [BUSY_NS] while [busy]; half a refresh early counts as on time.
         */
        fun due(now: Long, lastDrawnNs: Long, frameNs: Long, busy: Boolean, spare: Boolean, refreshNs: Long = 16_666_667L): Boolean {
            if (lastDrawnNs == 0L) return true
            var gap = if (spare) frameNs * 3 / 2 else frameNs
            if (busy) gap = maxOf(gap, BUSY_NS)
            return now - lastDrawnNs >= gap - refreshNs / 2
        }
    }
}

/**
 * The light's one picture, baked: a white glow brightest at its heart and gone at its edge, as [Motes.light] reckons it,
 * with a faint dither so its fall stays smooth as it is drawn large; tinted as it draws.
 */
internal object LampPicture {
    private const val SIDE = 128
    private val tints = HashMap<Color, ColorFilter>()

    val picture: ImageBitmap by lazy {
        val pixels = IntArray(SIDE * SIDE)
        val random = Random(28_12L)
        for (row in 0 until SIDE) for (col in 0 until SIDE) {
            val dx = (col + .5f) / SIDE * 2f - 1f
            val dy = (row + .5f) / SIDE * 2f - 1f
            val f = (1f - (dx * dx + dy * dy)).coerceAtLeast(0f)
            val a = if (f <= 0f) 0 else (f * f * 255f + random.nextFloat() - .5f).roundToInt().coerceIn(0, 255)
            pixels[row * SIDE + col] = android.graphics.Color.argb(a, 255, 255, 255)
        }
        Bitmap.createBitmap(pixels, SIDE, SIDE, Bitmap.Config.ARGB_8888).also { it.prepareToDraw() }.asImageBitmap()
    }

    fun tint(light: Color): ColorFilter = synchronized(tints) {
        tints.getOrPut(light) { ColorFilter.tint(light.copy(alpha = 1f), BlendMode.Modulate) }
    }
}
