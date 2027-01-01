package com.nocte.tv.ui.look

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * «Luz», the third of the desktop's grounds (docs/brisa/paisajes.py's luz(), number by number): folds of light under an
 * eclipse, the brand's own, in the household's accent. Painted here and not by the tools, as its colour is theirs to choose:
 * off the main thread, whole, into the one opaque picture the desktop draws. The hour changes its sky; no weather shows in it.
 */
internal object LandFolds {
    /** By hour, Noche's then Día's: the middle of its sky, the sky lower down, and its light (paisajes.py's PAL, 2, 3 and light). */
    private val HUES = arrayOf(
        intArrayOf(0x6B4774, 0xB7717C, 0xFFDDB0), intArrayOf(0x22608C, 0x4A86A6, 0xFFF1CF), intArrayOf(0x4B2A62, 0x9A4664, 0xFFC98A), intArrayOf(0x0E1A38, 0x16294C, 0xE8EEFF),
        intArrayOf(0xE9D3DF, 0xF8DDCF, 0xFFF8E4), intArrayOf(0xC3E0F4, 0xDDEDF6, 0xFFFDF0), intArrayOf(0xEBC6D3, 0xF7D3C0, 0xFFF6DE), intArrayOf(0xBCCAE7, 0xD0DAEE, 0xFFFFFF))

    /** Where the eclipse stands at each hour, always over the folds (paisajes.py's ECLIPSE). */
    private val STANDS = arrayOf(690f to 390f, 738f to 214f, 756f to 372f, 742f to 214f)

    /** The folds, back to front: how many, where the first and the last lie, how high they swell. */
    const val FOLDS = 7
    private const val FOLD_TOP = 470f
    private const val FOLD_WAY = 430f
    private const val FOLD_HIGH = 92f

    /** [a] and [much] of [b], channel by channel, as the boards mix them (art.py's _toward). */
    fun mix(a: Int, b: Int, much: Float): Int {
        fun channel(shift: Int): Int {
            val from = a shr shift and 0xFF
            return (from + ((b shr shift and 0xFF) - from) * much).roundToInt().coerceIn(0, 255) shl shift
        }
        return channel(16) or channel(8) or channel(0)
    }

    private fun Int.at(alpha: Float): Int = (alpha.coerceIn(0f, 1f) * 255).roundToInt() shl 24 or (this and 0xFFFFFF)

    /** One of [HUES]' three at [hour], in [light]'s variant. */
    private fun hue(light: Boolean, hour: LandHour, which: Int): Int {
        val first = if (light) 4 else 0
        return mix(HUES[first + hour.from.ordinal][which], HUES[first + hour.to.ordinal][which], hour.much)
    }

    /** The light of the eclipse and of what runs along the folds. */
    fun face(light: Boolean, hour: LandHour): Int = if (light) 0xFFFFFF else hue(light, hour, 2)

    /** The eclipse's middle at [hour]: from one hour's place to the next's. */
    fun stands(hour: LandHour): Pair<Float, Float> {
        val (x0, y0) = STANDS[hour.from.ordinal]
        val (x1, y1) = STANDS[hour.to.ordinal]
        return x0 + (x1 - x0) * hour.much to y0 + (y1 - y0) * hour.much
    }

    /** The edge of fold [k] at [x], [slide] on: they sway with the hours, too slowly to be seen moving. */
    fun edge(k: Int, x: Float, slide: Float): Float {
        val t = k / (FOLDS - 1f)
        return FOLD_TOP + t * FOLD_WAY + (FOLD_HIGH - t * 26f) * sin(x / (430f - t * 90f) + 1.1f + k * .55f + slide) +
            34f * sin(x / 210f + k * 1.3f) - (x - 960f) * .07f
    }

    /** How far the folds have swayed at [now] (epoch seconds): to one side and the other, and back, in six hours. */
    fun slideAt(now: Long): Float = SWAY * sin((now % SWAY_S) / SWAY_S.toFloat() * 2f * PI.toFloat())

    /** The ground at [scene], without its shade, [scale] of the screen's size. */
    fun paint(scene: LandScene, scale: Float = 1f): Bitmap {
        val out = Bitmap.createBitmap((W * scale).roundToInt(), (H * scale).roundToInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out).apply { scale(scale, scale) }
        val dark = !scene.light
        val low = hue(scene.light, scene.hour, 1)
        val ground = if (dark) 0x070912 else 0xE9EEF6
        val lit = if (dark) mix(0x10122A, low, .28f) else mix(0xF7F6FB, hue(scene.light, scene.hour, 0), .35f)
        val face = face(scene.light, scene.hour)
        val accent = scene.accent and 0xFFFFFF
        val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        fill.shader = LinearGradient(0f, 0f, W * .5f, H.toFloat(), intArrayOf(ground.at(1f), lit.at(1f), ground.at(1f)), floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), fill)
        // The eclipse: its glow, its light, and the night that covers it
        val (x, y) = stands(scene.hour)
        fill.shader = RadialGradient(x, y, GLOW, intArrayOf(face.at(.55f), accent.at(.2f), accent.at(0f)), floatArrayOf(0f, .4f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(x, y, GLOW, fill)
        fill.shader = null
        fill.color = face.at(1f)
        canvas.drawCircle(x, y, DISC, fill)
        fill.color = mix(lit, ground, .4f).at(1f)
        canvas.drawCircle(x - 19f, y + 17f, DISC - 3f, fill)
        val line = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f
        }
        for (k in 0 until FOLDS) {
            val t = k / (FOLDS - 1f)
            val top = FOLD_TOP + t * FOLD_WAY
            val edge = Path()
            var at = -20f
            edge.moveTo(at, edge(k, at, scene.slide))
            while (at <= W + 20f) {
                at += 8f
                edge.lineTo(at, edge(k, at, scene.slide))
            }
            val under = Path(edge).apply {
                lineTo(at, H.toFloat())
                lineTo(-20f, H.toFloat())
                close()
            }
            val tone = if (dark) mix(accent, low, .25f + .4f * t) else mix(accent, 0xFFFFFF, .45f + .3f * (1 - t))
            fill.shader = LinearGradient(0f, top - 120f, 0f, top + 260f, intArrayOf(tone.at(1f), mix(tone, ground, if (dark) .72f else .55f).at(1f), ground.at(1f)),
                floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
            fill.alpha = if (dark) 158 else 178
            canvas.drawPath(under, fill)
            line.shader = LinearGradient(0f, 0f, W.toFloat(), 0f, intArrayOf(face.at(0f), face.at(.75f - t * .45f), face.at(0f)), floatArrayOf(0f, .38f + .04f * k, 1f), Shader.TileMode.CLAMP)
            canvas.drawPath(edge, line)
        }
        return out
    }

    private const val W = 1920
    private const val H = 1080
    private const val DISC = 78f
    private const val GLOW = 400f
    private const val SWAY = .3f
    private const val SWAY_S = 6 * 3600L
}

/** The shade under the clock and the dock (docs/brisa/paisajes.py's DOWN and CLOCK), which every ground wears. */
internal object LandVeil {
    /** At, how much: down the screen. */
    private val DOWN = floatArrayOf(0f, .22f, .4f, .04f, .7f, .22f, 1f, .8f)
    /** Round the clock: its middle, its half width and height, how strong there. */
    private val CLOCK = floatArrayOf(260f, 258f, 760f, 360f, .42f)

    /** How strong it is in Día's light, and in Noche's. */
    private fun strength(light: Boolean) = if (light) .7f else 1f
    /** The grounds it is of, as the look's. */
    fun ground(light: Boolean): Int = if (light) 0xE9EDF2 else 0x05070A

    /** How much of it lies at ([x], [y]) of the board, 0 to 1. */
    fun at(x: Float, y: Float, light: Boolean): Float {
        val strong = strength(light)
        val round = (1f - kotlin.math.hypot((x - CLOCK[0]) / CLOCK[2], (y - CLOCK[1]) / CLOCK[3])).coerceIn(0f, 1f)
        return 1f - (1f - along(y / 1080f) * strong) * (1f - CLOCK[4] * strong * round)
    }

    private fun along(at: Float): Float {
        for (i in 2 until DOWN.size step 2) if (at <= DOWN[i]) {
            val t = ((at - DOWN[i - 2]) / (DOWN[i] - DOWN[i - 2])).coerceIn(0f, 1f)
            return DOWN[i - 1] + (DOWN[i + 1] - DOWN[i - 1]) * t
        }
        return DOWN.last()
    }

    /**
     * [picture], a whole ground of any size, under the shade and with a breath of noise, worked out in finer steps than a picture
     * holds: so a night's long gradients have no bands, nor the squares of a picture kept small (the household, 30 December
     * 2026: «no se ven en alta calidad»). Off the main thread: every pixel of it.
     */
    fun finish(picture: Bitmap, light: Boolean) {
        val strong = strength(light)
        val ground = ground(light)
        val (red, green, blue) = Triple((ground shr 16 and 255).toFloat(), (ground shr 8 and 255).toFloat(), (ground and 255).toFloat())
        val wide = picture.width
        val step = 1920f / wide
        val row = IntArray(wide)
        var seed = 30
        for (y in 0 until picture.height) {
            val at = (y + .5f) * step
            val down = 1f - along(at / 1080f) * strong
            val dy = (at - CLOCK[1]) / CLOCK[3]
            val high = dy * dy
            picture.getPixels(row, 0, wide, 0, y, wide, 1)
            for (x in 0 until wide) {
                var keep = down
                if (high < 1f) {
                    val dx = ((x + .5f) * step - CLOCK[0]) / CLOCK[2]
                    val far = dx * dx + high
                    if (far < 1f) keep *= 1f - CLOCK[4] * strong * (1f - sqrt(far))
                }
                seed = seed xor (seed shl 13)
                seed = seed xor (seed ushr 17)
                seed = seed xor (seed shl 5)
                val rest = 1f - keep
                val noise = (((seed and 0xFFFF) + (seed ushr 16)) / 65536f - 1f) * NOISE + .5f
                val was = row[x]
                val r = ((was shr 16 and 255) * keep + red * rest + noise).toInt().coerceIn(0, 255)
                val g = ((was shr 8 and 255) * keep + green * rest + noise).toInt().coerceIn(0, 255)
                val b = ((was and 255) * keep + blue * rest + noise).toInt().coerceIn(0, 255)
                row[x] = 255 shl 24 or (r shl 16) or (g shl 8) or b
            }
            picture.setPixels(row, 0, wide, 0, y, wide, 1)
        }
    }

    /** The noise, in levels of 255 (landscapes.py's). */
    private const val NOISE = 1.6f
}
