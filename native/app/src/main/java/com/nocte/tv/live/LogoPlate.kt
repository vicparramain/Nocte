package com.nocte.tv.live

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.pow
import kotlin.math.roundToInt

/** Where a channel's logo sits on its mark (docs/live-tv.md §7): every channel's of one family on the dark. */
enum class LogoGround {
    /** On the night, the marks' dark ground: a white logo, or one whose colours hold on the dark (most). */
    NIGHT,

    /** On a light tile: a logo whose outline the dark would swallow (a black or navy disc, a dark word). */
    PAPER,

    /** Its own picture edge to edge, on its border's colour: a logo that comes as an opaque square or box. */
    FILL,
}

/**
 * A channel's logo as measured once from its own pixels ([LogoMeasure]) and kept with the lineup (live/Lineup.kt): where it
 * sits ([ground]); for [LogoGround.FILL], the colour its border has, which fills the mark round it ([fill], ARGB); the part
 * of the picture its ink takes ([left], [top], [right], [bottom], 0 to 1: the margins a logo comes with are left out, as
 * Rakuten's white logos in the middle of a 1920 x 1080 picture); and the picture's width over its height ([aspect]).
 */
data class LogoPlate(
    val ground: LogoGround,
    val fill: Int,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val aspect: Float,
) {
    /** The ink's own width over its height: what sizes the logo on its mark (ui/ChannelLogo.kt's LogoFit). */
    val inkAspect: Float get() = aspect * (right - left) / (bottom - top)

    fun write(): JSONObject = JSONObject().put("ground", ground.name).put("fill", fill)
        .put("box", JSONArray().put(round(left)).put(round(top)).put(round(right)).put(round(bottom)))
        .put("aspect", round(aspect))

    companion object {
        /** As [write] wrote it; null for anything else (a box out of the picture, no width). */
        fun read(json: JSONObject?): LogoPlate? {
            if (json == null) return null
            val ground = LogoGround.entries.firstOrNull { it.name == json.optString("ground") } ?: return null
            val box = json.optJSONArray("box")?.takeIf { it.length() == 4 } ?: return null
            val (left, top, right, bottom) = (0 until 4).map { box.optDouble(it, Double.NaN).toFloat() }
            val aspect = json.optDouble("aspect", Double.NaN).toFloat()
            if (listOf(left, top, right, bottom).any { it.isNaN() || it < 0f || it > 1f }) return null
            if (right <= left || bottom <= top || aspect.isNaN() || aspect <= 0f) return null
            return LogoPlate(ground, json.optInt("fill", 0), left, top, right, bottom, aspect)
        }

        private fun round(value: Float): Double = (value * 10_000).roundToInt() / 10_000.0
    }
}

/**
 * A logo's [LogoPlate] from its pixels (Android's ARGB, not premultiplied; the daily pass decodes it about [LogoMeasure.SIZE]
 * across). Pure, so the computer's tests run it.
 * - **Its own picture**: a border opaque nearly all round is a square of the channel's colours or a photograph (Samsung's):
 *   drawn whole, edge to edge, on its border's mean colour ([LogoGround.FILL]).
 * - **A logo on transparency** (dobleM's picons, Pluto's, Rakuten's): its ink's box, the pixels at least faintly drawn; and
 *   its outline, the drawn pixels that meet the transparency, which is what meets the mark's ground. Where half the outline
 *   or more falls under 3:1 against the night (WCAG's contrast for graphics), and more of it than would against a light
 *   tile, the logo goes on paper ([LogoGround.PAPER]: À Punt's and Energy's black discs); else on the night, white and
 *   bright logos alike. The outline, not the whole ink: a white "5" inside Telecinco's blue disc meets the disc, not the ground.
 * - Nothing drawn, or only a shadow: none (the channel keeps its monogram).
 */
object LogoMeasure {
    /** About how many pixels across the daily pass decodes a logo to measure it. */
    const val SIZE = 192

    /** The marks' night (Look.Live.logoGround) and their light tile: what the contrast is measured against. */
    const val NIGHT = 0xFF16181D.toInt()
    const val PAPER = 0xFFE9EBEF.toInt()

    /** WCAG's least contrast for graphics: an outline under it is lost on its ground. */
    private const val CONTRAST = 3.0
    /** A border this opaque all round (alpha 200 and more) is a picture of its own. */
    private const val OWN_PICTURE = 0.9
    private const val OPAQUE = 200
    /** Drawn: what the outline is made of; faintly drawn: what the ink's box takes in (a soft edge, a glow). */
    private const val INK = 128
    private const val FAINT = 24
    /** The share of the outline lost on the night that sends a logo to paper. */
    private const val LOST = 0.5

    /** sRGB's 256 values made linear, for [luminance] (before the thresholds below, which it makes). */
    private val LINEAR = DoubleArray(256) { value ->
        val c = value / 255.0
        if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    /** Luminance under which an outline is lost on the night, and over which it would be on paper. */
    private val DARK_BELOW = CONTRAST * (luminance(NIGHT) + 0.05) - 0.05
    private val LIGHT_ABOVE = (luminance(PAPER) + 0.05) / CONTRAST - 0.05

    fun plate(pixels: IntArray, width: Int, height: Int): LogoPlate? {
        if (width < 2 || height < 2 || pixels.size < width * height) return null
        val aspect = width.toFloat() / height
        own(pixels, width, height)?.let { fill -> return LogoPlate(LogoGround.FILL, fill, 0f, 0f, 1f, 1f, aspect) }
        var left = width
        var top = height
        var right = -1
        var bottom = -1
        var edges = 0
        var dark = 0
        var light = 0
        for (y in 0 until height) for (x in 0 until width) {
            val at = y * width + x
            val alpha = alpha(pixels[at])
            if (alpha < FAINT) continue
            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            if (y > bottom) bottom = y
            if (alpha < INK) continue
            val edge = x == 0 || y == 0 || x == width - 1 || y == height - 1 || alpha(pixels[at - 1]) < INK ||
                alpha(pixels[at + 1]) < INK || alpha(pixels[at - width]) < INK || alpha(pixels[at + width]) < INK
            if (!edge) continue
            edges++
            val shade = luminance(pixels[at])
            if (shade < DARK_BELOW) dark++
            if (shade > LIGHT_ABOVE) light++
        }
        if (edges == 0) return null
        val ground = if (dark >= LOST * edges && dark > light) LogoGround.PAPER else LogoGround.NIGHT
        return LogoPlate(ground, 0, left.toFloat() / width, top.toFloat() / height, (right + 1).toFloat() / width,
            (bottom + 1).toFloat() / height, aspect)
    }

    /** A picture of its own: its border's mean colour, opaque; null where the border is mostly transparent. */
    private fun own(pixels: IntArray, width: Int, height: Int): Int? {
        var ring = 0
        var opaque = 0
        var red = 0L
        var green = 0L
        var blue = 0L
        fun look(at: Int) {
            ring++
            val pixel = pixels[at]
            if (alpha(pixel) < OPAQUE) return
            opaque++
            red += (pixel shr 16) and 0xFF
            green += (pixel shr 8) and 0xFF
            blue += pixel and 0xFF
        }
        for (x in 0 until width) {
            look(x)
            look((height - 1) * width + x)
        }
        for (y in 1 until height - 1) {
            look(y * width)
            look(y * width + width - 1)
        }
        if (opaque < OWN_PICTURE * ring) return null
        return (0xFF shl 24) or ((red / opaque).toInt() shl 16) or ((green / opaque).toInt() shl 8) or (blue / opaque).toInt()
    }

    private fun alpha(pixel: Int): Int = (pixel ushr 24) and 0xFF

    /** sRGB's relative luminance, 0 (black) to 1 (white). */
    fun luminance(pixel: Int): Double =
        0.2126 * LINEAR[(pixel shr 16) and 0xFF] + 0.7152 * LINEAR[(pixel shr 8) and 0xFF] + 0.0722 * LINEAR[pixel and 0xFF]
}
