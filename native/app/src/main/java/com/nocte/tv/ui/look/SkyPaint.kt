package com.nocte.tv.ui.look

import com.nocte.tv.weather.SkyKind
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * El tiempo's sky (the household, 31 December 2026: «le daría fondos por condiciones del tiempo reales para que se vea más widget»): what the
 * weather looks like at an hour, a clear sky, clouds over it, a whole ceiling of them, fog, rain, snow or a storm, by the light of that
 * hour. Its clouds are noise seen in perspective, going away towards the horizon, lit from where the sun or the moon stands. Pure
 * (SkyPaintTest): colours a pixel, worked out small and off the main thread, and laid down larger, as soft as clouds are.
 * Dark enough everywhere the words lie for them to be white, in Noche and in Día alike.
 */
internal data class SkyScene(val kind: SkyKind, val hour: LandHour, val sun: Orb?, val moon: Orb?) {
    /** How much of the sun or the moon comes through. */
    val through: Float get() = when (kind) {
        SkyKind.CLEAR, SkyKind.PARTLY_CLOUDY -> 1f
        SkyKind.CLOUDY -> .55f
        SkyKind.FOG -> .5f
        SkyKind.SNOW -> .4f
        SkyKind.DRIZZLE -> .25f
        SkyKind.RAIN -> .1f
        SkyKind.HEAVY_RAIN, SkyKind.THUNDERSTORM -> 0f
    }
    /** The sun's or the moon's own disc: only where nothing is before it. */
    val disc: Boolean get() = kind == SkyKind.CLEAR || kind == SkyKind.PARTLY_CLOUDY
}

/** The sky of [kind] at [now], on a day whose sun is [sun]. */
internal fun skyScene(kind: SkyKind, now: Long, sun: SunTimes): SkyScene =
    SkyScene(kind, landHour(now, sun), sunAt(now, sun, DeskGround.LUZ)?.aside(), moonAt(now, sun, DeskGround.LUZ)?.aside())

/** In one place across: behind the plates while low, in the gap at the right of the hour's words once up. */
private fun Orb.aside() = copy(x = CLEAR_X)

private const val CLEAR_X = 762f

/** [SkyScene]'s colours, each three floats from 0 to 1. */
internal class SkyPaint(private val scene: SkyScene) {
    private val top = tone(TOPS)
    private val middle = tone(MIDDLES)
    private val foot = tone(FEET)
    private val lit = tone(LIT)
    private val shade = tone(SHADES)
    private val greyTop = tone(GREY_TOPS)
    private val greyFoot = tone(GREY_FEET)
    private val glow = tone(GLOWS)
    private val glowMuch = part(GLOW_MUCH)
    private val glowWide = part(GLOW_WIDE)
    private val look = LOOKS.getValue(scene.kind)
    /** Where the light is, of the card. */
    private val lightX: Float
    private val lightY: Float
    private val base = FloatArray(3)
    private val c = FloatArray(3)

    init {
        val orb = scene.sun ?: scene.moon
        lightX = ((orb?.x ?: 720f) - CardWay.PLACE.left) / CardWay.PLACE.width
        lightY = ((orb?.y ?: 240f) - CardWay.PLACE.top) / CardWay.PLACE.height
    }

    /** The colour at ([x], [y]) of the card, from 0 to 1 each, into [out] from [at]. */
    fun at(x: Float, y: Float, out: FloatArray, at: Int) {
        for (i in 0..2) c[i] = if (y < .55f) between(top[i], middle[i], y / .55f) else between(middle[i], foot[i], (y - .55f) / .45f)
        val far = hypot((x - lightX) * WIDE, y - lightY)
        val shines = (1f - far / glowWide).coerceAtLeast(0f).let { it * it } * glowMuch
        for (i in 0..2) c[i] += (glow[i] - c[i]) * shines * scene.through
        when (scene.kind) {
            SkyKind.CLEAR -> wisps(x, y)
            SkyKind.FOG -> fog(x, y)
            else -> clouds(x, y, shines)
        }
        if (scene.kind == SkyKind.THUNDERSTORM) {
            val heart = (1f - hypot((x - .36f) * WIDE * 1.1f, (y - .3f) * 1.5f) / .5f).coerceAtLeast(0f).let { it * it } * .42f
            for (i in 0..2) c[i] += (STORM[i] - c[i]) * heart
        }
        // Where the white words are: round the degrees, and along the foot
        val words = .36f * (1f - hypot((x - .13f) / .42f, (y - .24f) / .42f)).coerceAtLeast(0f) + .3f * ((y - .8f) / .2f).coerceIn(0f, 1f)
        val dark = 1f - words * (1f - .5f * scene.hour.of(DayPart.NIGHT))
        for (i in 0..2) out[at + i] = (c[i] * dark).coerceIn(0f, 1f)
    }

    private fun wisps(x: Float, y: Float) {
        val much = ((fbm(x * 3.2f + y * 1.5f, y * 11f, 5, OCTAVES) - .52f) / .3f).coerceIn(0f, 1f).let { it * sqrt(it) } * .32f
        for (i in 0..2) c[i] += (lit[i] - c[i]) * much
    }

    private fun fog(x: Float, y: Float) {
        val bend = fbm(x * 2f + 3f, y * 2f, 91, 3) - .5f
        val bank = (fbm(x * 1.6f, y * 5f + bend * .4f, 33, 4) - .42f).coerceIn(0f, 1f) * .62f
        val down = (.25f + y * .9f).coerceIn(0f, 1f)
        for (i in 0..2) {
            val grey = between(greyTop[i], greyFoot[i], down)
            c[i] = between(grey, lit[i], bank)
        }
    }

    private fun clouds(x: Float, y: Float, shines: Float) {
        val broken = scene.kind == SkyKind.PARTLY_CLOUDY
        val depth = 1f / ((if (broken) 1.75f else 1.62f) - y)
        val scale = if (broken) 2.6f else 2.2f
        val u = (x - .5f) * WIDE * depth * scale * 1.1f + if (broken) BROKEN_FROM else 0f
        val v = depth * scale * 1.7f
        val bendX = (fbm(u * .8f + 3f, v * .8f, 91, 3) - .5f) * 1.1f
        val bendY = (fbm(u * .8f, v * .8f + 7f, 57, 3) - .5f) * 1.1f
        val day = scene.hour.of(DayPart.DAY)
        val n = fbm(u * 1.25f + bendX, v * 1.6f + bendY, 13, OCTAVES)
        val towards = fbm((u + between((lightX - .5f) * .35f, -.06f, day)) * 1.25f + bendX, (v - .16f) * 1.6f + bendY, 13, OCTAVES)
        val relief = (.46f - (towards - n) * 3.2f).coerceIn(0f, 1f)
        if (broken) {
            val there = soft((n - BROKEN_AT) / .08f) * .93f
            val far = ((y - .72f) / .28f).coerceIn(0f, 1f) * .55f
            val bright = (relief * 1.15f + .1f).coerceIn(0f, 1f)
            for (i in 0..2) {
                val body = between(shade[i], lit[i], bright).let { between(it, c[i], far) }
                c[i] += (body - c[i]) * there
            }
            return
        }
        // A whole ceiling: its own grey, lighter where it is thin and where it turns to the light
        val down = y.pow(1.3f)
        val turned = ((relief - .5f) * 1.5f + .5f - (n.coerceIn(0f, 1f) - .5f) * .9f).coerceIn(0f, 1f)
        val tint = if (look.tint == null) 0f else part(TINT_MUCH)
        val dim = part(TINT_DIM)
        // Falling, it is all one towards the foot
        val veil = if (look.falls) ((y - .55f) / .45f).coerceIn(0f, 1f) * .6f else 0f
        for (i in 0..2) {
            base[i] = between(greyTop[i], greyFoot[i], down)
            if (look.tint != null) base[i] += (look.tint[i] * dim - base[i]) * tint
            val high = between(base[i], lit[i], look.contrast)
            val low = base[i] * (1f - look.contrast * 1.05f)
            val body = between(low, high, turned) * look.light
            c[i] = between(body, base[i] * look.light, veil)
            c[i] += (glow[i] - c[i]) * shines * .5f * scene.through
        }
    }

    private fun soft(u: Float): Float = u.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

    /** What the hour's parts have of [of], by how much of each there is. */
    private fun part(of: FloatArray): Float = DayPart.entries.fold(0f) { sum, each -> sum + of[each.ordinal] * scene.hour.of(each) }

    private fun tone(of: IntArray): FloatArray = FloatArray(3) { i -> part(FloatArray(4) { (of[it] shr (16 - 8 * i) and 255) / 255f }) }

    /** A ceiling of clouds: how far its light and its shade lie apart, how light it is, the tint of what falls from it. */
    private class Ceiling(val contrast: Float, val light: Float, tint: Int? = null, val falls: Boolean = false) {
        val tint: FloatArray? = tint?.let { t -> FloatArray(3) { (t shr (16 - 8 * it) and 255) / 255f } }
    }

    internal companion object {
        /** As wide as it is high. */
        val WIDE = CardWay.PLACE.width / CardWay.PLACE.height
        private const val OCTAVES = 5
        /** Where its clouds are taken from, so that the words and the sun have clear sky; and how thick they are where they start. */
        private const val BROKEN_FROM = 18.7f
        private const val BROKEN_AT = .4886f

        // At dawn, by day, at dusk, at night: a clear sky down the card; a cloud in the light and in the shade; a ceiling down the card
        private val TOPS = intArrayOf(0x26335F, 0x14467F, 0x1C2350, 0x050916)
        private val MIDDLES = intArrayOf(0x7B5A8C, 0x2C6CAE, 0x6F4078, 0x0D1732)
        private val FEET = intArrayOf(0xC97C64, 0x4F88BC, 0xC8644A, 0x1D2C52)
        private val LIT = intArrayOf(0xF0B8A0, 0xE9F0F6, 0xF0966E, 0x46587C)
        private val SHADES = intArrayOf(0x6A5B80, 0x7F93A8, 0x553E68, 0x141D34)
        private val GREY_TOPS = intArrayOf(0x40435A, 0x4A5A6C, 0x33334C, 0x111824)
        private val GREY_FEET = intArrayOf(0x8E7580, 0x7C8D9D, 0x7C5E68, 0x2E3948)
        /** The light's: its colour, how strong, how far it reaches. */
        private val GLOWS = intArrayOf(0xFFC79A, 0xFFF2D2, 0xFFA868, 0xAFC2EE)
        private val GLOW_MUCH = floatArrayOf(.75f, .42f, .8f, .22f)
        private val GLOW_WIDE = floatArrayOf(.8f, .55f, .8f, .45f)
        private val TINT_MUCH = floatArrayOf(.45f, .55f, .45f, .16f)
        private val TINT_DIM = floatArrayOf(.8f, 1f, .8f, .55f)
        private val STORM = floatArrayOf(.725f, .714f, .949f)

        private val LOOKS = SkyKind.entries.associateWith { kind ->
            when (kind) {
                SkyKind.CLEAR, SkyKind.PARTLY_CLOUDY, SkyKind.FOG -> Ceiling(0f, 1f)
                SkyKind.CLOUDY -> Ceiling(.42f, .98f)
                SkyKind.DRIZZLE -> Ceiling(.34f, .86f, 0x5C7084, falls = true)
                SkyKind.RAIN -> Ceiling(.34f, .74f, 0x3E5A76, falls = true)
                SkyKind.HEAVY_RAIN -> Ceiling(.34f, .6f, 0x2F4A66, falls = true)
                SkyKind.SNOW -> Ceiling(.22f, .92f, 0x8494A8, falls = true)
                SkyKind.THUNDERSTORM -> Ceiling(.46f, .58f, 0x3E3A66)
            }
        }

        /** Noise in [octaves], each half as strong and twice as fine as the one before, from 0 to 1. */
        fun fbm(x0: Float, y0: Float, seed: Int, octaves: Int): Float {
            var x = x0
            var y = y0
            var sum = 0f
            var all = 0f
            var much = .5f
            for (i in 0 until octaves) {
                sum += much * noise(x, y, seed + i)
                all += much
                x = x * 2.03f + 17.1f
                y = y * 2.03f + 9.2f
                much *= .5f
            }
            return sum / all
        }

        private fun noise(x: Float, y: Float, seed: Int): Float {
            val left = floor(x)
            val up = floor(y)
            val fx = (x - left).let { it * it * (3f - 2f * it) }
            val fy = (y - up).let { it * it * (3f - 2f * it) }
            val ix = left.toInt()
            val iy = up.toInt()
            val a = lattice(ix, iy, seed)
            val b = lattice(ix + 1, iy, seed)
            val d = lattice(ix, iy + 1, seed)
            return a + (b - a) * fx + (d - a) * fy + (a - b - d + lattice(ix + 1, iy + 1, seed)) * fx * fy
        }

        private fun lattice(x: Int, y: Int, seed: Int): Float {
            var h = x * 374761393 + y * 668265263 + seed * 1274126177
            h = (h xor (h ushr 13)) * 1274126177
            return ((h xor (h ushr 16)) and 0xFFFF) / 65535f
        }
    }
}
