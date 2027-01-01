package com.nocte.tv.apps

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * An app's icon made the dock's (the household's choice, 30 December 2026: «Su color, nuestra luz»): its mark, white, on its
 * own colour under one light, all at one size, so that no brand's square looks stuck on. Three ways, by what an icon is:
 * - its drawing apart (an adaptive icon's front): that is the mark;
 * - one picture on a plain ground, or on one that shades evenly: the ground is told by its edges and taken away ([lift]);
 * - a photograph, or a drawing to its edges: it fills the cell whole, under the same light.
 *
 * A mark of several colours keeps them, on a dark ground of its own tone. Pure: ui/look's dockArt paints it.
 */
object DockMark {
    /** What an icon is made of: its [mark]'s pixels (null: the picture whole), and the [ground] under them. */
    class Made(val mark: IntArray?, val ground: Int, val side: Int)

    /** From an icon's pixels, [side] by [side]: [whole] as it shows, and its [front] alone where it has one. */
    fun of(whole: IntArray, front: IntArray?, side: Int): Made {
        val apart = front?.takeIf { covers(it) in MARK_COVERS }
        val lifted = if (apart == null) lift(whole, side) else null
        val mark = apart ?: lifted?.first
        if (mark == null) return Made(null, ground(mean(whole)), side)
        val under = lifted?.second ?: behind(whole, apart!!)
        val own = mean(mark)
        // Its ground's colour; a white, a black or a grey one says nothing, so then the mark's
        val tone = under.takeIf { colourful(it) } ?: own.takeIf { colourful(it) }
        if (!oneColour(mark, own)) return Made(mark, dark(tone ?: SLATE), side)
        return Made(IntArray(mark.size) { 0xFFFFFF or (mark[it] and ALPHA) }, ground(tone ?: SLATE), side)
    }

    /**
     * The drawing of [px] without its ground, and the ground's colour: each row's two outermost pixels say the ground along it,
     * so a plain one and one that shades evenly are both told. Null where the top and the foot are not what the sides say (a
     * photograph), or where what is left is no mark (nearly all of it, or nothing).
     */
    internal fun lift(px: IntArray, side: Int): Pair<IntArray, Int>? {
        val left = IntArray(side)
        val right = IntArray(side)
        val from = IntArray(side) { -1 }
        val to = IntArray(side) { -1 }
        // A little inside the shape, past its softened edge
        val inside = max(1, side / 40)
        for (y in 0 until side) {
            var a = 0
            while (a < side && px[y * side + a] ushr 24 < SOLID) a++
            var b = side - 1
            while (b > a && px[y * side + b] ushr 24 < SOLID) b--
            if (b - a < side / 6) continue
            from[y] = a
            to[y] = b
            left[y] = px[y * side + a + inside]
            right[y] = px[y * side + b - inside]
        }
        fun ground(x: Int, y: Int) = mix(left[y], right[y], (x - from[y]).toFloat() / max(1, to[y] - from[y]))
        // The top and the foot, read down each column: what the sides foretell, or no plain ground
        var asked = 0
        var kept = 0
        for (x in 0 until side) for (down in listOf(true, false)) {
            var y = if (down) 0 else side - 1
            while (y in 0 until side && (from[y] < 0 || px[y * side + x] ushr 24 < SOLID)) y += if (down) 1 else -1
            y += if (down) inside else -inside
            if (y !in 0 until side || from[y] < 0 || x !in from[y]..to[y]) continue
            asked++
            if (far(px[y * side + x], ground(x, y)) < SAME) kept++
        }
        if (asked == 0 || kept < asked * EVEN) return null
        val out = IntArray(px.size)
        var r = 0L; var g = 0L; var b = 0L; var n = 0L
        for (y in 0 until side) {
            if (from[y] < 0) continue
            for (x in from[y]..to[y]) {
                val p = px[y * side + x]
                val under = ground(x, y)
                val much = ((far(p, under) - SAME / 2) / (APART - SAME / 2)).coerceIn(0f, 1f)
                val near = min(x - from[y], to[y] - x)
                if (near <= inside) continue
                out[y * side + x] = (p and 0xFFFFFF) or (((p ushr 24) * much).roundToInt() shl 24)
                r += under shr 16 and 255; g += under shr 8 and 255; b += under and 255; n++
            }
        }
        if (covers(out) !in MARK_COVERS || n == 0L) return null
        return out to rgb((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
    }

    /** How much of an icon [px] covers, 0 to 1. */
    internal fun covers(px: IntArray): Float = px.sumOf { (it ushr 24).toLong() } / 255f / px.size

    /** The mean colour of what [whole] shows where [front] does not: an adaptive icon's back. */
    private fun behind(whole: IntArray, front: IntArray): Int =
        mean(IntArray(whole.size) { if (front[it] ushr 24 < 8) whole[it] else 0 })

    /** The mean of [px] by how solid each is, the colourful ones three times over. */
    internal fun mean(px: IntArray): Int {
        var r = 0L; var g = 0L; var b = 0L; var n = 0L
        for (p in px) {
            val w = (p ushr 24).toLong() * if (colourful(p)) 3 else 1
            r += (p shr 16 and 255) * w; g += (p shr 8 and 255) * w; b += (p and 255) * w; n += w
        }
        return if (n == 0L) SLATE else rgb((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
    }

    /** Whether a mark is of one colour, its shades and its whites aside: then it goes white. */
    internal fun oneColour(mark: IntArray, own: Int): Boolean {
        val hue = hue(own)
        var all = 0L
        var other = 0L
        for (p in mark) {
            if (p ushr 24 < SOLID) continue
            all++
            if (colourful(p) && colourful(own) && turn(hue(p), hue) > HUES) other++
        }
        return other <= all * STRAY
    }

    internal fun colourful(p: Int): Boolean {
        val hi = max(p shr 16 and 255, max(p shr 8 and 255, p and 255))
        val lo = min(p shr 16 and 255, min(p shr 8 and 255, p and 255))
        return hi > 50 && hi - lo > hi * .28f
    }

    /** A colour as the cell's ground: deep enough for white to read on it, never as dark as the dock. */
    internal fun ground(colour: Int): Int {
        var c = colour or OPAQUE
        var steps = 0
        while (light(c) > LIGHTEST && steps++ < 40) c = mix(c, NIGHT, .06f)
        steps = 0
        while (light(c) < DARKEST && steps++ < 40) c = mix(c, WHITE, .05f)
        return c
    }

    /** The ground under a mark of several colours: near the night, with a breath of the mark's [colour]. */
    private fun dark(colour: Int): Int = mix(SLATE, colour, .16f)

    /** WCAG's relative luminance. */
    internal fun light(c: Int): Float {
        fun part(v: Int): Double { val x = v / 255.0; return if (x <= .04045) x / 12.92 else Math.pow((x + .055) / 1.055, 2.4) }
        return (.2126 * part(c shr 16 and 255) + .7152 * part(c shr 8 and 255) + .0722 * part(c and 255)).toFloat()
    }

    /** What of the square [mark] takes: left, top, right, bottom. */
    internal fun box(mark: IntArray, side: Int): IntArray {
        var l = side; var t = side; var r = 0; var b = 0
        for (y in 0 until side) for (x in 0 until side) if (mark[y * side + x] ushr 24 > 60) {
            l = min(l, x); t = min(t, y); r = max(r, x + 1); b = max(b, y + 1)
        }
        return if (r > l && b > t) intArrayOf(l, t, r, b) else intArrayOf(0, 0, side, side)
    }

    private fun far(a: Int, b: Int): Float {
        val r = (a shr 16 and 255) - (b shr 16 and 255)
        val g = (a shr 8 and 255) - (b shr 8 and 255)
        val c = (a and 255) - (b and 255)
        return sqrt((r * r + g * g + c * c).toFloat())
    }

    private fun hue(p: Int): Float {
        val r = p shr 16 and 255; val g = p shr 8 and 255; val b = p and 255
        val hi = max(r, max(g, b)); val lo = min(r, min(g, b))
        if (hi == lo) return 0f
        val d = (hi - lo).toFloat()
        return 60f * when (hi) { r -> ((g - b) / d + 6) % 6; g -> (b - r) / d + 2; else -> (r - g) / d + 4 }
    }

    private fun turn(a: Float, b: Float): Float = Math.abs(a - b).let { min(it, 360 - it) }

    private fun rgb(r: Int, g: Int, b: Int): Int = OPAQUE or (r shl 16) or (g shl 8) or b

    internal fun mix(a: Int, b: Int, t: Float): Int {
        fun part(at: Int) = ((a shr at and 255) + ((b shr at and 255) - (a shr at and 255)) * t).roundToInt()
        return rgb(part(16), part(8), part(0))
    }

    private const val OPAQUE = 0xFF shl 24
    private const val ALPHA = 0xFF shl 24
    internal const val WHITE = 0xFFFFFF or OPAQUE
    internal const val NIGHT = 0x05070A or OPAQUE
    private const val SLATE = 0x3A4554 or OPAQUE
    private const val SOLID = 200
    /** Two colours are the same ground under [SAME], and [APART] is wholly the mark's. */
    private const val SAME = 34f
    private const val APART = 92f
    /** How much of its top and foot a plain ground foretells. */
    private const val EVEN = .86f
    /** A mark covers at least this of its icon and at most that. */
    private val MARK_COVERS = .015f..0.62f
    private const val HUES = 32f
    private const val STRAY = .12f
    private const val LIGHTEST = .2f
    private const val DARKEST = .035f
}
