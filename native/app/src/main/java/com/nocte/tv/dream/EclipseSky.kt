package com.nocte.tv.dream

import com.nocte.tv.weather.SkyKind
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Eclipse, the screensaver's second scene: its pure parts, to the number of its sketch (native/docs/brand/eclipse.html,
 * the user's choice of 28 December 2026). The brand's eclipse over hills, pines and a lake, following the real hour and
 * season: [look] the light of the moment, [arc] where the eclipse stands, [lit] how much of it is light; the seasons'
 * table, the sun's times by NOAA's formula, and the scene's fixed sets (stars, glints, flakes...) drawn from the sketch's
 * own seeded randomness, so every frame is the sketch's.
 */
internal object EclipseSky {
    const val W = 1920
    const val H = 1080
    const val SHORE = 792
    /** The eclipse's radius; the brand's mark is drawn at 76 and scaled to it. */
    const val R = 84f
    const val TAU = (PI * 2).toFloat()
    val LIGHT = Rgb(241f, 223f, 191f)

    /** The seasons by Spain's clock: sunrise, sunset, the eclipse's height at noon, the hills from far to near. */
    val SEASONS = listOf(
        EclipseSeason(8.5f, 18.1f, 330f, listOf(Rgb(92f, 108f, 132f), Rgb(58f, 70f, 94f), Rgb(30f, 38f, 54f), Rgb(12f, 16f, 25f))),
        EclipseSeason(7.5f, 20.7f, 230f, listOf(Rgb(96f, 122f, 124f), Rgb(56f, 84f, 84f), Rgb(28f, 50f, 48f), Rgb(11f, 22f, 21f))),
        EclipseSeason(7.0f, 21.7f, 170f, listOf(Rgb(118f, 130f, 118f), Rgb(70f, 88f, 70f), Rgb(36f, 50f, 38f), Rgb(14f, 22f, 16f))),
        EclipseSeason(8.2f, 19.6f, 260f, listOf(Rgb(150f, 108f, 84f), Rgb(104f, 66f, 52f), Rgb(54f, 34f, 30f), Rgb(20f, 13f, 14f))),
    )
    const val WINTER = 0
    const val SPRING = 1
    const val SUMMER = 2
    const val AUTUMN = 3

    private val NIGHT = listOf(Rgb(5f, 7f, 14f), Rgb(10f, 14f, 28f), Rgb(19f, 25f, 43f))
    private val DAY = listOf(Rgb(40f, 68f, 112f), Rgb(96f, 128f, 166f), Rgb(186f, 198f, 210f))
    private val GOLD = listOf(Rgb(30f, 36f, 70f), Rgb(104f, 86f, 118f), Rgb(238f, 172f, 128f))
    private val BLUE = listOf(Rgb(12f, 18f, 40f), Rgb(36f, 44f, 82f), Rgb(78f, 78f, 116f))

    /** The light of the moment: how much day, golden hour, blue hour and night, and the sky's three colours. */
    fun look(h: Float, s: EclipseSeason, w: EclipseWeather): SkyLight {
        val day = smooth(s.rise - .7f, s.rise + 1.4f, h) * (1 - smooth(s.set - 1.4f, s.set + .7f, h))
        val golden = max(bump(h, s.rise + .25f, .75f), bump(h, s.set - .25f, .75f))
        val blue = max(bump(h, s.rise - .75f, .45f), bump(h, s.set + .75f, .45f))
        val n = 1 - smooth(s.rise - 1.4f, s.rise + .2f, h) * (1 - smooth(s.set - .2f, s.set + 1.4f, h))
        val over = w.over
        val sky = (0..2).map { i ->
            val c = NIGHT[i].mix(DAY[i], day).mix(GOLD[i], golden * .85f).mix(BLUE[i], blue * .6f)
            val l = c.r * .3f + c.g * .55f + c.b * .15f
            c.mix(Rgb(l * .92f, l * .95f, l * 1.02f), over * .7f)
        }
        return SkyLight(day, golden, blue, n, over, sky[0], sky[1], sky[2])
    }

    /** The eclipse's path: a day arc and a night arc, each from left to right, hidden behind the hills at both ends. */
    fun arc(h: Float, s: EclipseSeason): EclipseAt {
        val a = s.rise - .6f
        val b = s.set + .6f
        val len = b - a
        val isDay = h in a..b
        val f = if (isDay) (h - a) / len else ((h - b + 24) % 24) / (24 - len)
        val peak = if (isDay) s.noon else 230f
        val e = sqrt(max(0f, 1 - (2 * f - 1).pow(2)))
        val y = 770 - e * (770 - peak)
        val theta = if (isDay) (PI / 2).toFloat() + (.5f - f) * 1.2f else 1.107f + (.5f - f) * .8f
        return EclipseAt(W * (.1f + .8f * f), y, theta, smooth(770f, 610f, y))
    }

    /** How much of it is light: whole by day, the brand's crescent at sunrise and sunset, a thin ring deep in the night. */
    fun lit(h: Float, s: EclipseSeason): Float {
        val k = listOf(s.rise - 2.4f to .04f, s.rise + .6f to .22f, s.rise + 3f to 1f, s.set - 3f to 1f, s.set - .6f to .22f,
            s.set + 2.4f to .04f)
        if (h <= k[0].first || h >= k[5].first) return .04f
        for (i in 0 until 5) if (h <= k[i + 1].first) return lerp(k[i].second, k[i + 1].second, smooth(k[i].first, k[i + 1].first, h))
        return .04f
    }

    /** The wind, which stirs the clouds, the mist, the water and the rain: a slow breath round 1. */
    fun wind(t: Float): Float = 1 + .3f * sin(t / 23f) + .15f * sin(t / 7.3f)

    /**
     * How far the wind has carried things by [t]: its sum over time, so what it drives (the clouds, the mist, the snow,
     * the petals) goes at the wind's pace. The sketch's t times the wind of the moment is the same over its board's first
     * minute, but swings ever wider after it: an hour on, the clouds would rush to and fro.
     */
    fun windClock(t: Float): Float = t + 6.9f * (1 - cos(t / 23f)) + 1.095f * (1 - cos(t / 7.3f))

    /** The slow sway of the view (±34 px over four minutes, and a smaller one), which also keeps the screen from burning. */
    fun drift(t: Float): Float = 34 * sin(t * TAU / 240f) + 10 * sin(t * TAU / 97f)

    /** The season of a month (1 to 12), as the sketch counts them; south of the equator, half a year on. */
    fun seasonOf(month: Int, south: Boolean = false): Int {
        val north = intArrayOf(0, 0, 1, 1, 1, 2, 2, 2, 3, 3, 3, 0)[(month - 1).coerceIn(0, 11)]
        return if (south) (north + 2) % 4 else north
    }

    /**
     * The season [index], its sunrise and sunset the place's where they are known ([sun]: local hours), else the table's;
     * the table's too where the place's day is too short or too long for the eclipse's arc (far north or south).
     */
    fun season(index: Int, sun: Pair<Float, Float>?): EclipseSeason {
        val table = SEASONS[index.coerceIn(0, 3)]
        if (sun == null || sun.second - sun.first !in SHORTEST_DAY..LONGEST_DAY) return table
        return table.copy(rise = sun.first, set = sun.second)
    }
    private const val SHORTEST_DAY = 6.5f
    private const val LONGEST_DAY = 20.5f

    /** The scene's weather from the forecast's kind (weather/); a clear sky where none is known. */
    fun weatherOf(kind: SkyKind?): EclipseWeather = when (kind) {
        null, SkyKind.CLEAR -> EclipseWeather.CLEAR
        SkyKind.PARTLY_CLOUDY, SkyKind.CLOUDY -> EclipseWeather.CLOUDS
        SkyKind.FOG -> EclipseWeather.FOG
        SkyKind.SNOW -> EclipseWeather.SNOW
        SkyKind.DRIZZLE, SkyKind.RAIN, SkyKind.HEAVY_RAIN, SkyKind.THUNDERSTORM -> EclipseWeather.RAIN
    }

    /**
     * The moment [now] at a place ([latitude] and [longitude], none where unknown) in [zone]'s clock: the hour, the season
     * (half a year on south of the equator), its sunrise and sunset by NOAA's formula, and the weather of [kind].
     */
    fun stateAt(now: LocalDateTime, latitude: Double?, longitude: Double?, zone: ZoneId, kind: SkyKind?): EclipseState {
        val hour = now.hour + now.minute / 60f + now.second / 3600f
        val index = seasonOf(now.monthValue, south = latitude != null && latitude < 0)
        val sun = if (latitude != null && longitude != null) sunTimes(now.toLocalDate(), latitude, longitude, zone) else null
        return EclipseState(hour, index, season(index, sun), weatherOf(kind))
    }

    /**
     * Sunrise and sunset on [date] at a place, in hours of [zone]'s clock, by NOAA's formula (the general solar position
     * calculations: the sun 0.833° under the horizon, for its radius and the air's bending); none where the sun neither
     * rises nor sets that day (a pole's summer or winter).
     */
    fun sunTimes(date: LocalDate, latitude: Double, longitude: Double, zone: ZoneId): Pair<Float, Float>? {
        val days = if (date.isLeapYear) 366.0 else 365.0
        val gamma = 2 * PI / days * (date.dayOfYear - 1)
        val equation = 229.18 * (.000075 + .001868 * cos(gamma) - .032077 * sin(gamma) - .014615 * cos(2 * gamma) -
            .040849 * sin(2 * gamma))
        val declination = .006918 - .399912 * cos(gamma) + .070257 * sin(gamma) - .006758 * cos(2 * gamma) +
            .000907 * sin(2 * gamma) - .002697 * cos(3 * gamma) + .00148 * sin(3 * gamma)
        val phi = Math.toRadians(latitude)
        val cosAngle = cos(Math.toRadians(90.833)) / (cos(phi) * cos(declination)) - tan(phi) * tan(declination)
        if (cosAngle < -1 || cosAngle > 1) return null
        val angle = Math.toDegrees(acos(cosAngle))
        val offset = zone.rules.getOffset(date.atTime(12, 0).atZone(zone).toInstant()).totalSeconds / 60.0
        fun hours(utcMinutes: Double): Float = ((((utcMinutes + offset) / 60) % 24 + 24) % 24).toFloat()
        return hours(720 - 4 * (longitude + angle) - equation) to hours(720 - 4 * (longitude - angle) - equation)
    }

    /** The far ridges' lines (base, height, octaves, roughness, seed), from far to near. */
    val RIDGES = listOf(
        Ridge(566f, 66f, NoiseLine(3, 6, 566f, 66f, .5f)), Ridge(626f, 48f, NoiseLine(11, 5, 626f, 48f, .5f)),
        Ridge(686f, 34f, NoiseLine(17, 5, 686f, 34f, .46f)), Ridge(748f, 20f, NoiseLine(23, 4, 748f, 20f, .42f)),
    )

    /** The pines on the two nearest ridges: where each stands and how tall, denser in places. */
    val PINES: List<List<Pair<Float, Float>>> = listOf(2, 3).map { i ->
        val r = Rnd(500L + i)
        val list = mutableListOf<Pair<Float, Float>>()
        var x = -180f
        while (x < W + 180) {
            val dense = .5f + .5f * sin(x * .0035f + i * 2.1f)
            x += 5 + (1 - dense) * 34 * r.next() + if (i == 2) 8 else 0
            if (r.next() < .2f + .7f * dense) list += x to (if (i == 3) 16f else 9f) + r.next() * (if (i == 3) 30f else 16f) * (.5f + dense * .7f)
        }
        list
    }

    /** Stars: where, how big, their phase and the pace of their twinkle. */
    val STARS: List<FloatArray> = Rnd(5).let { r ->
        List(190) { floatArrayOf(r.next() * W, r.next().pow(1.3f) * SHORE * .72f, .6f + r.next().pow(3) * 1.8f, r.next() * TAU, .4f + r.next() * 1.4f) }
    }
    /** The corona's streamers: their angle, length, width and phase. */
    val STREAMERS: List<FloatArray> = Rnd(77).let { r -> List(8) { floatArrayOf(r.next() * TAU, 1.5f + r.next() * 1.5f, .2f + r.next() * .22f, r.next() * TAU) } }
    /** The glints on the water under the eclipse: how far down, how far aside, how long, their phase and pace. */
    val GLINTS: List<FloatArray> = Rnd(123).let { r ->
        List(460) { floatArrayOf(r.next().pow(1.5f), (r.next() + r.next() + r.next() - 1.5f) / 1.5f, 6 + r.next() * 26, r.next() * TAU, .7f + r.next() * 2.4f) }
    }
    val FLAKES: List<FloatArray> = Rnd(41).let { r -> List(300) { floatArrayOf(r.next() * W, r.next() * H, r.next(), r.next() * TAU) } }
    val DROPS: List<FloatArray> = Rnd(43).let { r -> List(240) { floatArrayOf(r.next() * W, r.next() * H, r.next()) } }
    val RINGS: List<FloatArray> = Rnd(47).let { r ->
        List(36) { floatArrayOf(r.next() * W, SHORE + 12 + r.next().pow(.8f) * (H - SHORE - 20), r.next() * 3, 1.2f + r.next() * 1.4f) }
    }
    val DRIFT: List<FloatArray> = Rnd(53).let { r -> List(40) { floatArrayOf(r.next() * W, r.next() * H, r.next(), r.next() * TAU, r.next()) } }
    val FLIES: List<FloatArray> = Rnd(59).let { r -> List(44) { floatArrayOf(r.next() * W, 600 + r.next() * 260, r.next() * TAU, .3f + r.next() * .7f) } }

    /** The three cloud layers (their bank, where they stand, how fast they go, how clear they are on a clear day) and the mist. */
    val CLOUDS = listOf(
        CloudLayer(Bank(201, 12, 220, 300f, 22f, .30f), 40f, 5f, .55f),
        CloudLayer(Bank(307, 14, 260, 220f, 46f, .40f), 170f, 10f, .35f),
        CloudLayer(Bank(409, 16, 220, 260f, 34f, .36f), 360f, 16f, .3f),
    )
    val MIST = Bank(612, 22, 150, 320f, 20f, .55f)

    /**
     * A soft bank of cloud or mist, long streaks twice the screen wide so it wraps: its puffs, each a round soft spot
     * squashed to a streak ([Puff.squash]), as the sketch lays them out.
     */
    fun puffs(bank: Bank): List<Puff> {
        val r = Rnd(bank.seed.toLong())
        val out = mutableListOf<Puff>()
        repeat(bank.count) {
            val cx = r.next() * W * 2
            val cy = bank.height * (.25f + r.next() * .5f)
            val w = bank.sx * (.6f + r.next() * .9f)
            val ht = bank.sy * (.6f + r.next() * .8f)
            val count = 5 + floor(r.next() * 8).toInt()
            repeat(count) {
                val px = cx + (r.next() - .5f) * w * 2.2f
                val py = cy + (r.next() - .5f) * ht * 1.2f
                val pr = w * (.3f + r.next() * .4f)
                val a = bank.alpha * (.5f + r.next() * .5f)
                for (dx in floatArrayOf(-W * 2f, 0f, W * 2f)) {
                    if (px + dx + pr < 0 || px + dx - pr > W * 2) continue
                    out += Puff(px + dx, py, pr, a, ht / w)
                }
            }
        }
        return out
    }

    /** A shooting star now and then in the night: one slot in two of 17 s has one, which crosses in under 1.4 s. */
    fun shootingStar(t: Float): Shooting? {
        val slot = floor(t / 17).toLong()
        val r = Rnd(slot * 7919 + 101)
        r.next()
        if (r.next() > .5f) return null
        val start = slot * 17 + r.next() * 13
        val dur = .8f + r.next() * .6f
        val p = (t - start) / dur
        if (p < 0 || p > 1) return null
        val x0 = 240 + r.next() * (W - 480)
        val y0 = 50 + r.next() * 240
        val ang = (if (r.next() < .5f) .42f else PI.toFloat() - .42f) + (r.next() - .5f) * .3f
        return Shooting(p, x0, y0, ang, 280 + r.next() * 220)
    }

    /** The board's midnight: the first moment from 40 s on when a shooting star is halfway across. */
    fun boardStar(): Float {
        var t = 40f
        while (t < 3000) {
            val s = shootingStar(t)
            if (s != null && s.p > .45f && s.p < .6f) return t
            t += .05f
        }
        return 40f
    }

    fun lerp(a: Float, b: Float, k: Float): Float = a + (b - a) * k
    fun clamp(x: Float): Float = min(1f, max(0f, x))
    fun smooth(e0: Float, e1: Float, x: Float): Float {
        val k = clamp((x - e0) / (e1 - e0))
        return k * k * (3 - 2 * k)
    }
    fun bump(x: Float, c: Float, w: Float): Float = exp(-((x - c) / w).pow(2))
    /** x round a width, never negative (the sketch's ((x % w) + w) % w). */
    fun wrap(x: Float, w: Float): Float = ((x % w) + w) % w
}

/** A colour as the sketch mixes them: 0 to 255 a channel, each mix rounded as the sketch's Math.round. */
internal data class Rgb(val r: Float, val g: Float, val b: Float) {
    fun mix(o: Rgb, k: Float): Rgb = Rgb(round(r + (o.r - r) * k), round(g + (o.g - g) * k), round(b + (o.b - b) * k))
    fun scaled(k: Float): Rgb = Rgb(r * k, g * k, b * k)
    /** The colour as Android's, with [alpha] 0 to 1. */
    fun argb(alpha: Float = 1f): Int {
        fun c(v: Float) = v.toInt().coerceIn(0, 255)
        return ((EclipseSky.clamp(alpha) * 255 + .5f).toInt() shl 24) or (c(r) shl 16) or (c(g) shl 8) or c(b)
    }
    private fun round(v: Float): Float = floor(v + .5f)
}

internal data class EclipseSeason(val rise: Float, val set: Float, val noon: Float, val hills: List<Rgb>)

/** The moment a bake is for: the hour (0 to 24), the season (its index and its sun's times) and the weather. */
internal data class EclipseState(val hour: Float, val seasonIndex: Int, val season: EclipseSeason, val weather: EclipseWeather)

/** The weather the scene draws (weather/'s kinds, five): how overcast it makes the light, and how many stars show. */
internal enum class EclipseWeather(val over: Float, val stars: Float) {
    CLEAR(0f, 1f), CLOUDS(.35f, .6f), RAIN(.75f, .1f), SNOW(.6f, .5f), FOG(.5f, .15f)
}

internal class SkyLight(val day: Float, val golden: Float, val blue: Float, val n: Float, val over: Float, val top: Rgb, val mid: Rgb,
                     val hor: Rgb)

/** Where the eclipse stands: its centre, the side its light comes from ([theta]) and how much of it clears the hills. */
internal class EclipseAt(val x: Float, val y: Float, val theta: Float, val vis: Float)

internal class Ridge(val base: Float, val amp: Float, val line: NoiseLine)

/** A ridge's line: a few sines, each finer and lower than the last. */
internal class NoiseLine(seed: Int, octaves: Int, private val base: Float, amp: Float, rough: Float) {
    private val parts: List<FloatArray> = Rnd(seed.toLong()).let { r ->
        List(octaves) { i -> floatArrayOf((.0011f + r.next() * .0013f) * 2.05f.pow(i), r.next() * EclipseSky.TAU, amp * rough.pow(i)) }
    }
    fun at(x: Float): Float = base + parts.fold(0f) { y, (f, p, a) -> y + a * sin(x * f + p) }
}

internal class Bank(val seed: Int, val count: Int, val height: Int, val sx: Float, val sy: Float, val alpha: Float)
internal class CloudLayer(val bank: Bank, val y: Float, val speed: Float, val clear: Float)
internal class Puff(val x: Float, val y: Float, val radius: Float, val alpha: Float, val squash: Float)
internal class Shooting(val p: Float, val x0: Float, val y0: Float, val ang: Float, val len: Float)

/** The sketch's randomness: the Park and Miller generator, seeded, so the sets are the same on every screen. */
internal class Rnd(seed: Long) {
    private var s = (seed % 2147483647).let { if (it == 0L) 1L else it }
    fun next(): Float {
        s = (s * 16807) % 2147483647
        return (s / 2147483647.0).toFloat()
    }
}
