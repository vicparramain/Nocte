package com.nocte.tv.ui.look

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.os.SystemClock
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.nocte.tv.Out
import com.nocte.tv.Quiet
import com.nocte.tv.R
import com.nocte.tv.Tuning
import com.nocte.tv.weather.Sky
import com.nocte.tv.weather.SkyKind
import com.nocte.tv.weather.Weather
import com.nocte.tv.weather.WeatherKeeper
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Random
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/*
 * The desktop's ground, alive (the household, 30 December 2026: «con movimiento, que vaya cambiando a lo largo del
 * día/noche»), one of three of their choice (Ajustes › Pantalla y aspecto): «Cordillera» and «Mar abierto», whose pictures
 * and pieces native/tools/landscapes.py draws, and «Luz», which the app paints in the accent (LandFolds.kt).
 *
 * With the hour: the sky between two hours' pictures and the sun or the moon where it stands, painted off the main thread
 * into one opaque picture every few minutes, with one short fade to it. At rest one picture alone is drawn.
 *
 * Always, slowly: the glints on the water, a sail, the mist, a few stars, the clouds, what falls; the light along Luz's folds.
 * Small pieces, each a layer of its own, so a step of one draws again the little it covers. See [LandscapeLife].
 */

// ----- what it decides, pure (LandscapeTest) ------------------------------------------------------------------------------

/** The desktop's grounds, the household's to choose; [horizon], how high on the board the sun rises and sets. */
enum class DeskGround(internal val horizon: Float) { CORDILLERA(560f), MAR(600f), LUZ(500f) }

/** The hours the landscape is painted at. */
internal enum class DayPart { DAWN, DAY, DUSK, NIGHT }

/** The skies the landscape is painted under. */
internal enum class DeskSky { CLEAR, CLOUD, RAIN, SNOW }

/** The landscape's sky for the weather's; clear where it is not known. */
internal fun deskSky(kind: SkyKind?): DeskSky = when (kind) {
    null, SkyKind.CLEAR -> DeskSky.CLEAR
    SkyKind.PARTLY_CLOUDY, SkyKind.CLOUDY, SkyKind.FOG -> DeskSky.CLOUD
    SkyKind.DRIZZLE, SkyKind.RAIN, SkyKind.HEAVY_RAIN, SkyKind.THUNDERSTORM -> DeskSky.RAIN
    SkyKind.SNOW -> DeskSky.SNOW
}

/** [ground]'s picture of [part] under [sky], in Día's own [light] or Noche's (native/tools/landscapes.py drew them all; Luz has none). */
@DrawableRes
internal fun landscapeOf(ground: DeskGround, light: Boolean, part: DayPart, sky: DeskSky): Int =
    (if (ground == DeskGround.MAR) SEA_WALLS else MOUNTAIN_WALLS)[(if (light) 16 else 0) + part.ordinal * 4 + sky.ordinal]

private val MOUNTAIN_WALLS = intArrayOf(
    R.drawable.landscape_cordillera_noche_amanecer_claro, R.drawable.landscape_cordillera_noche_amanecer_nubes, R.drawable.landscape_cordillera_noche_amanecer_lluvia, R.drawable.landscape_cordillera_noche_amanecer_nieve,
    R.drawable.landscape_cordillera_noche_dia_claro, R.drawable.landscape_cordillera_noche_dia_nubes, R.drawable.landscape_cordillera_noche_dia_lluvia, R.drawable.landscape_cordillera_noche_dia_nieve,
    R.drawable.landscape_cordillera_noche_atardecer_claro, R.drawable.landscape_cordillera_noche_atardecer_nubes, R.drawable.landscape_cordillera_noche_atardecer_lluvia, R.drawable.landscape_cordillera_noche_atardecer_nieve,
    R.drawable.landscape_cordillera_noche_noche_claro, R.drawable.landscape_cordillera_noche_noche_nubes, R.drawable.landscape_cordillera_noche_noche_lluvia, R.drawable.landscape_cordillera_noche_noche_nieve,
    R.drawable.landscape_cordillera_dia_amanecer_claro, R.drawable.landscape_cordillera_dia_amanecer_nubes, R.drawable.landscape_cordillera_dia_amanecer_lluvia, R.drawable.landscape_cordillera_dia_amanecer_nieve,
    R.drawable.landscape_cordillera_dia_dia_claro, R.drawable.landscape_cordillera_dia_dia_nubes, R.drawable.landscape_cordillera_dia_dia_lluvia, R.drawable.landscape_cordillera_dia_dia_nieve,
    R.drawable.landscape_cordillera_dia_atardecer_claro, R.drawable.landscape_cordillera_dia_atardecer_nubes, R.drawable.landscape_cordillera_dia_atardecer_lluvia, R.drawable.landscape_cordillera_dia_atardecer_nieve,
    R.drawable.landscape_cordillera_dia_noche_claro, R.drawable.landscape_cordillera_dia_noche_nubes, R.drawable.landscape_cordillera_dia_noche_lluvia, R.drawable.landscape_cordillera_dia_noche_nieve)
private val SEA_WALLS = intArrayOf(
    R.drawable.landscape_mar_noche_amanecer_claro, R.drawable.landscape_mar_noche_amanecer_nubes, R.drawable.landscape_mar_noche_amanecer_lluvia, R.drawable.landscape_mar_noche_amanecer_nieve,
    R.drawable.landscape_mar_noche_dia_claro, R.drawable.landscape_mar_noche_dia_nubes, R.drawable.landscape_mar_noche_dia_lluvia, R.drawable.landscape_mar_noche_dia_nieve,
    R.drawable.landscape_mar_noche_atardecer_claro, R.drawable.landscape_mar_noche_atardecer_nubes, R.drawable.landscape_mar_noche_atardecer_lluvia, R.drawable.landscape_mar_noche_atardecer_nieve,
    R.drawable.landscape_mar_noche_noche_claro, R.drawable.landscape_mar_noche_noche_nubes, R.drawable.landscape_mar_noche_noche_lluvia, R.drawable.landscape_mar_noche_noche_nieve,
    R.drawable.landscape_mar_dia_amanecer_claro, R.drawable.landscape_mar_dia_amanecer_nubes, R.drawable.landscape_mar_dia_amanecer_lluvia, R.drawable.landscape_mar_dia_amanecer_nieve,
    R.drawable.landscape_mar_dia_dia_claro, R.drawable.landscape_mar_dia_dia_nubes, R.drawable.landscape_mar_dia_dia_lluvia, R.drawable.landscape_mar_dia_dia_nieve,
    R.drawable.landscape_mar_dia_atardecer_claro, R.drawable.landscape_mar_dia_atardecer_nubes, R.drawable.landscape_mar_dia_atardecer_lluvia, R.drawable.landscape_mar_dia_atardecer_nieve,
    R.drawable.landscape_mar_dia_noche_claro, R.drawable.landscape_mar_dia_noche_nubes, R.drawable.landscape_mar_dia_noche_lluvia, R.drawable.landscape_mar_dia_noche_nieve)

/** When the sun rises and sets on the day in hand, epoch seconds. */
internal data class SunTimes(val rise: Long, val set: Long)

/** The day of [now] at [zone], its sun by [sky]'s place where the weather is known, else by the hour alone. */
internal fun sunTimes(now: Long, zone: ZoneId, sky: Sky?): SunTimes {
    val day = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
    fun on(time: LocalTime) = day.atTime(time).atZone(zone).toEpochSecond()
    fun hour(at: Long) = Instant.ofEpochSecond(at).atZone(zone).toLocalTime()
    // The hours of the forecast's day, which may be yesterday's by now
    val known = sky?.let { SunTimes(on(hour(it.sunrise)), on(hour(it.sunset))) }
    return known?.takeIf { it.set - it.rise > 2 * TURN_BY_DAY_S } ?: SunTimes(on(SUNRISE), on(SUNSET))
}

private val SUNRISE = LocalTime.of(8, 0)
private val SUNSET = LocalTime.of(20, 30)

/** The two hours the sky lies between, and how far it is into the second. */
internal data class LandHour(val from: DayPart, val to: DayPart, val much: Float) {
    /** How much of [part] is in it. */
    fun of(part: DayPart): Float = (if (from == part) 1f - much else 0f) + (if (to == part) much else 0f)
}

/**
 * The sky at [now]: dawn's as the sun rises and dusk's as it sets, by day [TURN_BY_DAY_S] on from the one and before the
 * other, by night [TURN_BY_NIGHT_S] before and after.
 */
internal fun landHour(now: Long, sun: SunTimes): LandHour {
    fun between(from: DayPart, to: DayPart, start: Long, end: Long) = LandHour(from, to, (now - start).toFloat() / (end - start))
    val morning = sun.rise + TURN_BY_DAY_S
    val evening = sun.set - TURN_BY_DAY_S
    return when {
        now < sun.rise - TURN_BY_NIGHT_S -> LandHour(DayPart.NIGHT, DayPart.NIGHT, 0f)
        now < sun.rise -> between(DayPart.NIGHT, DayPart.DAWN, sun.rise - TURN_BY_NIGHT_S, sun.rise)
        now < morning -> between(DayPart.DAWN, DayPart.DAY, sun.rise, morning)
        now < evening -> LandHour(DayPart.DAY, DayPart.DAY, 0f)
        now < sun.set -> between(DayPart.DAY, DayPart.DUSK, evening, sun.set)
        now < sun.set + TURN_BY_NIGHT_S -> between(DayPart.DUSK, DayPart.NIGHT, sun.set, sun.set + TURN_BY_NIGHT_S)
        else -> LandHour(DayPart.NIGHT, DayPart.NIGHT, 0f)
    }
}

private const val TURN_BY_DAY_S = 90 * 60L
private const val TURN_BY_NIGHT_S = 60 * 60L

/** The sun or the moon: its middle on the board, how high it stands (0 on the horizon, 1 at its highest), how much shows. */
internal data class Orb(val x: Float, val y: Float, val high: Float, val shows: Float)

/**
 * The sun at [now], over [ground]'s horizon, in the sky between the clock and the widgets, or all across it where it is [open]
 * (no widgets); none once it is under it. */
internal fun sunAt(now: Long, sun: SunTimes, ground: DeskGround, open: Boolean = false): Orb? = arc((now - sun.rise).toFloat() / (sun.set - sun.rise), ground, open, 1f)

/** The moon at [now]: from the sunset to the sunrise it goes the sun's way, and shows as much as it is night. */
internal fun moonAt(now: Long, sun: SunTimes, ground: DeskGround, open: Boolean = false): Orb? {
    val set = if (now < sun.rise) sun.set - DAY_S else sun.set
    val rise = if (now < sun.rise) sun.rise else sun.rise + DAY_S
    val night = landHour(now, sun).of(DayPart.NIGHT)
    return if (night <= 0f) null else arc((now - set).toFloat() / (rise - set), ground, open, night)
}

private fun arc(at: Float, ground: DeskGround, open: Boolean, shows: Float): Orb? {
    if (at !in -UNDER..1f + UNDER) return null
    val high = sin(PI * at).toFloat()
    val from = if (open) OPEN_RISES_X else RISES_X
    return Orb(from + ((if (open) OPEN_SETS_X else SETS_X) - from) * at, ground.horizon - (ground.horizon - HIGHEST_Y) * high, high.coerceAtLeast(0f), shows)
}

private const val DAY_S = 24 * 3600L
/** How far past its rise and its set the sun is still seen going under, of its whole way. */
private const val UNDER = .08f
private const val RISES_X = 660f
private const val SETS_X = 780f
private const val OPEN_RISES_X = 960f
private const val OPEN_SETS_X = 1600f
private const val HIGHEST_Y = 200f

/**
 * The landscape as it is to be seen: its ground, its variant, its sky, its hour, and where the sun and the moon stand; of Luz,
 * which has neither them nor weather, the [accent] it is painted in and how far its folds have turned ([slide]).
 */
internal data class LandScene(val ground: DeskGround, val light: Boolean, val sky: DeskSky, val hour: LandHour, val sun: Orb?, val moon: Orb?,
                              val accent: Int = 0, val slide: Float = 0f)

/** [ground] at [now], under the weather's [kind], its sky [open] or with widgets over it. */
internal fun landScene(ground: DeskGround, light: Boolean, kind: SkyKind?, now: Long, sun: SunTimes, accent: Int, open: Boolean = false): LandScene {
    val hour = landHour(now, sun)
    return if (ground == DeskGround.LUZ) LandScene(ground, light, DeskSky.CLEAR, hour, null, null, accent, LandFolds.slideAt(now))
    else LandScene(ground, light, deskSky(kind), hour, sunAt(now, sun, ground, open), moonAt(now, sun, ground, open))
}

private const val W = 1920
private const val H = 1080

// ----- the picture --------------------------------------------------------------------------------------------------------

/** [LandScene] painted, off the main thread; the last one kept, as large as the screen. */
private object LandPicture {
    @Volatile
    var last: Pair<LandScene, ImageBitmap>? = null
        private set

    /** [soft]: kept in the app's own memory (the shots, whose screen no GPU draws). */
    suspend fun of(context: Context, scene: LandScene, soft: Boolean): ImageBitmap? =
        last?.takeIf { it.first == scene }?.second ?: withContext(Dispatchers.Default) {
            runCatching { paint(context, scene) }.onFailure { Out.i("landscape: not painted (${it.javaClass.simpleName})") }.getOrNull()?.let { made ->
                // To the GPU here and now, never in the frame that first draws it
                val kept = (if (soft) null else runCatching { made.copy(Bitmap.Config.HARDWARE, false) }.getOrNull())?.also { made.recycle() } ?: made
                kept.asImageBitmap().also { last = scene to it }
            }
        }

    private fun decode(context: Context, @DrawableRes id: Int, base: Boolean = false, sample: Int = 1): Bitmap =
        BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply {
            inScaled = false
            inMutable = base
            inSampleSize = sample
        })

    /** [ground] small, at dusk under a clear sky, for its choice in Ajustes ([GroundMini]). */
    fun small(context: Context, ground: DeskGround, light: Boolean, accent: Int): Bitmap = (if (ground == DeskGround.LUZ)
        LandFolds.paint(LandScene(ground, light, DeskSky.CLEAR, LandHour(DayPart.DUSK, DayPart.DUSK, 0f), null, null, accent), 1f / SMALL)
    else decode(context, landscapeOf(ground, light, DayPart.DUSK, DeskSky.CLEAR), base = true, sample = SMALL)).also { LandVeil.finish(it, light) }

    /** The pictures are kept without loss and without their shade, which each scene wears last ([LandVeil.finish]). */
    private fun paint(context: Context, scene: LandScene): Bitmap =
        (if (scene.ground == DeskGround.LUZ) LandFolds.paint(scene) else drawn(context, scene)).also { LandVeil.finish(it, scene.light) }

    private fun drawn(context: Context, scene: LandScene): Bitmap {
        val out = decode(context, landscapeOf(scene.ground, scene.light, scene.hour.from, scene.sky), base = true)
        val canvas = android.graphics.Canvas(out)
        if (scene.hour.much > 0f && scene.hour.to != scene.hour.from) {
            val to = decode(context, landscapeOf(scene.ground, scene.light, scene.hour.to, scene.sky))
            canvas.drawBitmap(to, 0f, 0f, Paint().apply { alpha = (scene.hour.much * 255).roundToInt() })
            to.recycle()
        }
        val through = THROUGH[scene.sky.ordinal]
        if (through <= 0f || scene.sun == null && scene.moon == null) return out
        // The sun and the moon only where the sky shows
        val sky = RectF(0f, 0f, W.toFloat(), SKY_H)
        canvas.saveLayer(sky, null)
        scene.sun?.let { sun ->
            // Large and warm on the horizon, small and white up in the sky
            val up = (sun.high / .5f).coerceAtMost(1f)
            val disc = LOW_DISC + (HIGH_DISC - LOW_DISC) * up
            orb(context, canvas, if (scene.light) R.drawable.landscape_sol_bajo_dia else R.drawable.landscape_sol_bajo_noche, sun, disc / LOW_DISC, through)
            orb(context, canvas, if (scene.light) R.drawable.landscape_sol_alto_dia else R.drawable.landscape_sol_alto_noche, sun, disc / HIGH_DISC, through * up)
        }
        scene.moon?.let { orb(context, canvas, if (scene.light) R.drawable.landscape_luna_dia else R.drawable.landscape_luna_noche, it, 1f, through * it.shows) }
        val cut = decode(context, if (scene.ground == DeskGround.MAR) R.drawable.landscape_cielo_mar else R.drawable.landscape_cielo_cordillera)
        canvas.drawBitmap(cut, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
        cut.recycle()
        canvas.restore()
        return out
    }

    private fun orb(context: Context, canvas: android.graphics.Canvas, @DrawableRes id: Int, at: Orb, scale: Float, alpha: Float) {
        if (alpha <= 0f) return
        val picture = decode(context, id)
        val half = picture.width / 2f * scale
        canvas.drawBitmap(picture, null, RectF(at.x - half, at.y - half, at.x + half, at.y + half),
            Paint(Paint.FILTER_BITMAP_FLAG).apply { this.alpha = (alpha * 255).roundToInt() })
        picture.recycle()
    }

    /** How much of the sun or the moon comes through each sky. */
    private val THROUGH = floatArrayOf(1f, .5f, 0f, .15f)
    private const val SKY_H = 720f
    /** The discs' radii in their pictures (landscapes.py's light). */
    private const val LOW_DISC = 64f
    private const val HIGH_DISC = 44f
    /** How many times smaller the choice's pictures are than the screen. */
    private const val SMALL = 4
}

/** [ground] as its choice shows it, a small picture of it at dusk in the look's variant and accent; null until read. */
@Composable
internal fun rememberGround(ground: DeskGround): ImageBitmap? {
    val context = LocalContext.current
    val look = LocalLook.current
    val picture by produceState<ImageBitmap?>(null, ground, look.light, look.accent) {
        value = withContext(Dispatchers.IO) { runCatching { LandPicture.small(context, ground, look.light, look.accent.toArgb()).asImageBitmap() }.getOrNull() }
    }
    return picture
}

/** The picture on show and the one coming in over it: two only while one fades into the other. */
@Stable
internal class WallTurn<S>(first: Pair<S, ImageBitmap>?) {
    var scene by mutableStateOf(first?.first)
        private set
    var under by mutableStateOf(first?.second)
        private set
    var over by mutableStateOf<ImageBitmap?>(null)
        private set
    val veil = Animatable(0f)
    val turning: Boolean get() = over != null

    /** To [next]: its [picture] fades in in [fade] ms, or is there at once. */
    suspend fun to(next: S, picture: ImageBitmap, fade: Int?) {
        if (fade != null) {
            veil.snapTo(0f)
            over = picture
            scene = next
            try {
                veil.animateTo(1f, tween(fade, easing = LinearEasing))
            } finally {
                under = picture
                over = null
            }
        } else {
            under = picture
            scene = next
        }
    }
}

/** The fade from one picture to the next, a few minutes on. */
private const val TURN_MS = 1200
/** How often the picture is painted again. */
private const val STEP_MS = 3 * 60_000L

/**
 * The landscape, the size of the screen: [seen] while the desktop shows (nothing is painted nor moved while it does not),
 * [calm] while something is over it (a menu), [open] with no widgets over its sky. [at]: a still clock (the shots). [covers] hears what says whether it covers the
 * whole screen now.
 */
@Composable
internal fun Landscape(seen: Boolean, calm: Boolean, at: LocalDateTime?, open: Boolean = false, covers: (() -> Boolean) -> Unit) {
    val context = LocalContext.current
    val look = LocalLook.current
    val light = look.light
    val ground = Looks.ground
    val step by produceState(System.currentTimeMillis() / STEP_MS) {
        while (true) {
            delay(STEP_MS - System.currentTimeMillis() % STEP_MS + 50L)
            value = System.currentTimeMillis() / STEP_MS
        }
    }
    val zone = ZoneId.systemDefault()
    val moment = at?.atZone(zone)?.toEpochSecond() ?: (step * STEP_MS / 1000)
    // The weather at this moment, not the step's start: a sky heard since then is not one of the future
    val sky = Weather.shown(WeatherKeeper.sky, WeatherKeeper.spot, maxOf(step * STEP_MS, System.currentTimeMillis()) / 1000)
    // A still clock has a still sun: by the hour alone
    val sun = sunTimes(moment, zone, sky.takeIf { at == null })
    val scene = landScene(ground, light, sky?.let { Weather.kindOf(it.code) }, moment, sun, look.accent.toArgb(), open)
    val turn = remember { WallTurn(LandPicture.last) }
    LaunchedEffect(scene, seen) {
        if (turn.scene == scene || !seen && turn.scene?.let { it.light == light && it.ground == ground } == true) return@LaunchedEffect
        val picture = LandPicture.of(context, scene, soft = at != null) ?: return@LaunchedEffect
        val fade = seen && (at == null || LandClock.runs) && turn.under != null && turn.scene?.light == light && !Motion.less
        while (fade && SystemClock.uptimeMillis() - Quiet.lastKeyAt < AFTER_KEY_MS) delay(BEAT_MS)
        turn.to(scene, picture, TURN_MS.takeIf { fade })
    }
    val whole = remember { { turn.under != null } }
    LaunchedEffect(Unit) { covers(whole) }
    DeskWall({ turn.under }, { turn.over }, { turn.veil.value })
    turn.scene?.let { LandscapeLife(it, seen && !calm && (at == null || LandClock.runs), turn) }
}

// ----- what moves ---------------------------------------------------------------------------------------------------------

/** The pieces' time, seconds of moving, as each reads it: often for what falls, seldom for the rest. */
@Stable
internal class LandClock {
    var time = 0f
    var often by mutableFloatStateOf(0f)
    var clouds by mutableFloatStateOf(0f)
    var seldom by mutableFloatStateOf(0f)

    companion object {
        /** The shots of its movement (LandscapeShots): it moves under their still clock too. */
        var runs by mutableStateOf(false)
    }
}

/** The time between two steps, 20 a second; the clouds' every second one, the glints' and the stars' every fourth. */
private const val BEAT_MS = 50L
/** After a key, this long still: the focus has the frames to itself. */
private const val AFTER_KEY_MS = 700L

/**
 * What lives in [scene]: the glints, the sail, the mist, the stars, the clouds, the rain or the snow; Luz's own light. Still while it does not [run], for a
 * moment after a key, while the picture turns, with Menos animaciones or Android's animations off, and with Tuning's
 * "landscape" off; then each piece rests where it was. Time counts only while it moves, so nothing jumps as it goes on.
 */
@Composable
private fun LandscapeLife(scene: LandScene, run: Boolean, turn: WallTurn<LandScene>) {
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val clock = remember { LandClock() }
    val moves = run && lifecycle.isAtLeast(Lifecycle.State.RESUMED) && !Motion.less && Tuning.on("landscape") &&
        remember(run) { Atmosphere.systemAnimations(context) }
    val falls = remember(scene.sky) {
        when (scene.sky) {
            DeskSky.RAIN -> AtmosphereEffect.RAIN
            DeskSky.SNOW -> AtmosphereEffect.SNOW
            else -> null
        }?.let { effect -> Motes().apply { seed(effect, FALL_W, FALL_H, FALL_SEED, SystemClock.uptimeMillis(), unit = 1f) } }
    }
    LaunchedEffect(moves, falls) {
        var last = SystemClock.uptimeMillis()
        var beat = 0
        while (moves) {
            delay(BEAT_MS)
            val now = SystemClock.uptimeMillis()
            val passed = min(now - last, 3 * BEAT_MS) / 1000f
            last = now
            if (turn.turning || Moves.flies || now - Quiet.lastKeyAt < AFTER_KEY_MS) continue
            clock.time += passed
            falls?.step(passed * 30f, spare = false, now)
            clock.often = clock.time
            if (beat % 2 == 0) clock.clouds = clock.time
            if (beat % 4 == 1) clock.seldom = clock.time
            beat++
        }
    }
    Box(Modifier.fillMaxSize()) {
        if (scene.ground == DeskGround.LUZ) {
            LandHalo(scene, clock)
            LandRuns(scene, clock)
        } else {
            LandStars(scene, clock)
            LandClouds(scene, clock)
            LandGlints(scene, clock)
            if (scene.ground == DeskGround.MAR) LandSail(scene, clock)
        }
        if (falls != null) Spacer(Modifier.offset(FALL_X.dp).size(FALL_W.dp, FALL_H.dp).graphicsLayer().drawBehind {
            clock.often
            falls.draw(this, 1f, falls.seededAt, day = scene.light, lit = false)
        })
    }
}

/** A few of the stars, brighter and fainter by themselves, each at its own pace. */
@Composable
private fun LandStars(scene: LandScene, clock: LandClock) {
    val night = scene.hour.of(DayPart.NIGHT) + .4f * (scene.hour.of(DayPart.DUSK) + if (scene.light) 0f else scene.hour.of(DayPart.DAWN))
    val strength = night * when (scene.sky) {
        DeskSky.CLEAR -> 1f
        DeskSky.CLOUD -> .25f
        else -> 0f
    }
    if (strength <= .02f) return
    Spacer(Modifier.offset(STARS_X.dp, STARS_Y.dp).size(STARS_W.dp, STARS_H.dp).graphicsLayer().drawBehind {
        val time = clock.seldom
        val random = Random(STARS_SEED)
        repeat(STARS) {
            val x = random.nextFloat() * STARS_W
            val y = random.nextFloat() * STARS_H
            val r = 1.1f + 1.1f * random.nextFloat()
            val glow = .5f + .5f * sin(time * (.5f + .7f * random.nextFloat()) + 2f * PI.toFloat() * random.nextFloat())
            drawCircle(Color.White, r, Offset(x, y), alpha = strength * (.12f + .78f * glow * glow) * (1f - LandVeil.at(STARS_X + x, STARS_Y + y, scene.light)))
        }
    })
}

/** The clouds that drift to the right, and the mist low over the lake, in the hour's own tone, coming in and going out faint. */
@Composable
private fun LandClouds(scene: LandScene, clock: LandClock) {
    val strength = when (scene.sky) {
        DeskSky.CLEAR -> .16f * scene.hour.of(DayPart.DAY)
        DeskSky.CLOUD -> .5f
        DeskSky.RAIN -> .42f
        DeskSky.SNOW -> .34f
    }
    val mist = if (scene.ground != DeskGround.CORDILLERA) 0f else when (scene.sky) {
        DeskSky.CLEAR -> .14f + .2f * scene.hour.of(DayPart.DAWN)
        DeskSky.CLOUD -> .3f
        DeskSky.RAIN -> .4f
        DeskSky.SNOW -> .3f
    }
    val tone = DayPart.entries.fold(Color.Black) { sum, part ->
        val c = CLOUD_TONES[(if (scene.light) 4 else 0) + part.ordinal]
        val much = scene.hour.of(part)
        Color(sum.red + c.red * much, sum.green + c.green * much, sum.blue + c.blue * much)
    }.let { if (scene.sky == DeskSky.RAIN || scene.sky == DeskSky.SNOW) lerp(it, if (scene.light) Color(0xFF9AA5B2) else Color(0xFF3A434F), .6f) else it }
    val tint = remember(tone) { ColorFilter.tint(tone, BlendMode.SrcIn) }
    for (cloud in DRIFTS) {
        val much = when {
            cloud.mist -> mist
            scene.sky == DeskSky.CLEAR && !cloud.clear -> 0f
            else -> strength
        }
        if (much <= .02f) continue
        val picture = rememberPiece(cloud.picture) ?: continue
        Spacer(Modifier.offset(y = cloud.y.dp).size(CLOUD_W.dp, CLOUD_H.dp).graphicsLayer {
            val way = ((clock.clouds * cloud.speed / CLOUD_WAY) + cloud.from) % 1f
            translationX = (CLOUD_X + way * CLOUD_WAY).dp.toPx()
            alpha = much * min(1f, min(way, 1f - way) * 5f)
            scaleX = cloud.wide
            scaleY = cloud.tall
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }.drawBehind { drawImage(picture, dstSize = IntSize(size.width.toInt(), size.height.toInt()), colorFilter = tint, filterQuality = FilterQuality.Low) })
    }
}

private class Drift(@param:DrawableRes val picture: Int, val y: Int, val speed: Float, val from: Float, val wide: Float, val tall: Float = wide,
                    val mist: Boolean = false, val clear: Boolean = false)

/** The clouds, one of them in a clear sky too, and the mist: the same clouds, long and low. */
private val DRIFTS = listOf(
    Drift(R.drawable.landscape_nube_1, y = 10, speed = 7f, from = .42f, wide = 1f, clear = true),
    Drift(R.drawable.landscape_nube_2, y = -40, speed = 5f, from = .78f, wide = .8f),
    Drift(R.drawable.landscape_nube_2, y = 40, speed = 9f, from = .1f, wide = .7f),
    Drift(R.drawable.landscape_nube_1, y = 462, speed = 6f, from = .7f, wide = 1.7f, tall = .3f, mist = true),
    Drift(R.drawable.landscape_nube_2, y = 484, speed = 4f, from = .2f, wide = 1.4f, tall = .26f, mist = true))

/** The light broken on the water under the sun or the moon, each streak by itself. */
@Composable
private fun LandGlints(scene: LandScene, clock: LandClock) {
    val orb = scene.moon?.takeIf { it.shows > .5f } ?: scene.sun ?: scene.moon ?: return
    val strength = when (scene.sky) {
        DeskSky.CLEAR -> 1f
        DeskSky.CLOUD -> .5f
        else -> 0f
    } * orb.shows * (1f - .4f * orb.high)
    if (strength <= .02f) return
    val tone = DayPart.entries.maxBy { scene.hour.of(it) }.let { GLINT_TONES[(if (scene.light) 4 else 0) + it.ordinal] }
    val sea = scene.ground == DeskGround.MAR
    val top = if (sea) SEA_GLINTS_Y else LAKE_GLINTS_Y
    val count = if (sea) SEA_GLINTS else LAKE_GLINTS
    Spacer(Modifier.offset((orb.x - GLINTS_W / 2).dp, top.dp).size(GLINTS_W.dp, (count * GLINT_STEP).dp).graphicsLayer().drawBehind {
        val time = clock.seldom
        val left = orb.x - GLINTS_W / 2
        for (i in 0 until count) {
            val y = i * GLINT_STEP + 6f
            val swell = sin(time * (.7f + .11f * (i % 5)) + i * 1.9f)
            val wide = (if (sea) 65f + i * 11f else 75f + i * 9f) * (1f + .16f * swell)
            val from = GLINTS_W / 2 - wide / 2 + (i % 3 - 1) * 14f + 5f * sin(time * .4f + i)
            val alpha = (if (sea) .55f - i * .021f else .42f - i * .022f) * strength * (.72f + .28f * swell) * (1f - LandVeil.at(left + from, top + y, scene.light))
            drawRoundRect(tone, Offset(from, y), Size(wide, 3f), CornerRadius(1.5f), alpha = alpha.coerceIn(0f, 1f))
        }
    })
}

/** A small boat under sail far out on Mar abierto's sea, crossing it to the right for minutes, the swell under it. */
@Composable
private fun LandSail(scene: LandScene, clock: LandClock) {
    val dusk = scene.hour
    val tone = remember(scene.light, dusk) {
        val near = LandFolds.mix(NEAR[(if (scene.light) 4 else 0) + dusk.from.ordinal], NEAR[(if (scene.light) 4 else 0) + dusk.to.ordinal], dusk.much)
        val lit = LandFolds.mix(near, 0xFFFFFF, if (scene.light) .75f else .08f)
        Color(0xFF000000.toInt() or LandFolds.mix(lit, LandVeil.ground(scene.light), LandVeil.at(960f, SAIL_Y.toFloat(), scene.light)))
    }
    val boat = remember {
        Path().apply {
            moveTo(1f, 58f); lineTo(51f, 58f); lineTo(42f, 67f); lineTo(8f, 67f); close()
            moveTo(25f, 55f); lineTo(25f, 0f); lineTo(50f, 52f); close()
            moveTo(21f, 52f); lineTo(21f, 12f); lineTo(4f, 52f); close()
        }
    }
    Spacer(Modifier.offset(y = (SAIL_Y - 58).dp).size(52.dp, 68.dp).graphicsLayer {
        translationX = (((clock.clouds * SAIL_SPEED + SAIL_FROM) % (W + 160)) - 80f).dp.toPx()
        rotationZ = 1.6f * sin(clock.clouds * .9f)
        transformOrigin = TransformOrigin(.5f, .85f)
    }.drawBehind { drawPath(boat, tone) })
}

/** The eclipse's glow over Luz, coming and going like a breath. */
@Composable
private fun LandHalo(scene: LandScene, clock: LandClock) {
    val (x, y) = LandFolds.stands(scene.hour)
    val face = Color(0xFF000000.toInt() or LandFolds.face(scene.light, scene.hour))
    val accent = Color(scene.accent)
    Spacer(Modifier.offset((x - HALO).dp, (y - HALO).dp).size((HALO * 2).dp).graphicsLayer {
        alpha = .5f + .5f * sin(clock.clouds * 2f * PI.toFloat() / HALO_S)
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }.drawWithCache {
        val glow = Brush.radialGradient(0f to Color.Transparent, .33f to Color.Transparent, .36f to face.copy(alpha = .2f), .6f to accent.copy(alpha = .09f), 1f to accent.copy(alpha = 0f))
        onDrawBehind { drawCircle(glow) }
    })
}

/** The light that runs along the edges of Luz's folds, each at its own pace, coming out of nothing and going back to it. */
@Composable
private fun LandRuns(scene: LandScene, clock: LandClock) {
    val face = Color(0xFF000000.toInt() or LandFolds.face(scene.light, scene.hour))
    for ((i, k) in RUN_FOLDS.withIndex()) {
        // Its layer goes with it: a step draws again only what the light covers
        val x = { (clock.often * (34f + 9f * i) + i * 611f) % (W + 2 * RUN_W) - RUN_W }
        Spacer(Modifier.size(RUN_W.dp, RUN_H.dp).graphicsLayer {
            translationX = x().dp.toPx()
            translationY = (LandFolds.edge(k, x() + RUN_W / 2, scene.slide) - RUN_H / 2).dp.toPx()
        }.drawBehind {
            val from = x()
            val middle = LandFolds.edge(k, from + RUN_W / 2, scene.slide) - RUN_H / 2
            var at = 0f
            var y = LandFolds.edge(k, from, scene.slide) - middle
            while (at < RUN_W) {
                val next = LandFolds.edge(k, from + at + RUN_STEP, scene.slide) - middle
                val lit = sin(PI * (at + RUN_STEP / 2) / RUN_W).toFloat()
                drawLine(face, Offset(at, y), Offset(at + RUN_STEP, next), 3.2f, alpha = .85f * lit * lit * (1f - LandVeil.at(from + at, y + middle, scene.light)))
                at += RUN_STEP
                y = next
            }
        })
    }
}

/** One of the landscape's small pictures, read off the main thread once. */
@Composable
private fun rememberPiece(@DrawableRes id: Int): ImageBitmap? {
    val context = LocalContext.current
    val picture by produceState(PIECES[id], id) {
        if (value == null) value = withContext(Dispatchers.IO) {
            BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply { inScaled = false })?.also { it.prepareToDraw() }?.asImageBitmap()
        }?.also { PIECES[id] = it }
    }
    return picture
}

private val PIECES = java.util.concurrent.ConcurrentHashMap<Int, ImageBitmap>()

// The pieces' places, on the board's pixels
private const val SAIL_Y = 624
/** The sail's way, in px a second, and where it is first seen (the board's). */
private const val SAIL_SPEED = 5f
private const val SAIL_FROM = 694f
private const val HALO = 230f
/** The halo's breath, seconds. */
private const val HALO_S = 14f
/** Which folds a light runs along: those the widgets and the plates leave seen. */
private val RUN_FOLDS = intArrayOf(0, 2, 4, 5)
private const val RUN_W = 360f
private const val RUN_H = 170f
private const val RUN_STEP = 12f
private const val STARS = 24
private const val STARS_SEED = 30L
private const val STARS_X = 560
private const val STARS_Y = 10
private const val STARS_W = 1300
private const val STARS_H = 340
private const val CLOUD_W = 760
private const val CLOUD_H = 260
private const val CLOUD_X = 300
private const val CLOUD_WAY = 1620
private const val LAKE_GLINTS = 17
private const val SEA_GLINTS = 24
private const val GLINT_STEP = 13
private const val GLINTS_W = 460
private const val LAKE_GLINTS_Y = 718
private const val SEA_GLINTS_Y = 620
/** What falls, over the sky and the land, never over the words at the left nor the plates. */
private const val FALL_X = 640
private const val FALL_W = 1280
private const val FALL_H = 600
private const val FALL_SEED = 7L

/** By hour, Noche's then Día's: the near clouds' tone, the light's and the near ground's (docs/brisa/paisajes.py's CLOUDS and PAL). */
private val CLOUD_TONES = listOf(Color(0xFFB79AAE), Color(0xFFB9CBD6), Color(0xFF8A5F78), Color(0xFF2B3A60),
    Color(0xFFF6E4E4), Color(0xFFFBFDFE), Color(0xFFF3D3C8), Color(0xFFD3DBEC))
private val GLINT_TONES = listOf(Color(0xFFFFDDB0), Color(0xFFFFF1CF), Color(0xFFFFC98A), Color(0xFFE8EEFF),
    Color(0xFFFFF8E4), Color(0xFFFFFDF0), Color(0xFFFFF6DE), Color(0xFFFFFFFF))
private val NEAR = intArrayOf(0x0F1020, 0x0A1822, 0x0B0D1C, 0x05080F, 0x74718F, 0x5F8799, 0x7D6A8C, 0x5E7198)
