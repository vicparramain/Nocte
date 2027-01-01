package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.nocte.tv.R
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Nocte's lockup as its brand sets it (native/docs/brand/marca.html, Brisa's «Eclipse, de nuevo», the household's choice
 * of 29 December 2026): the mark ([NocteMark]) in the household's accent, and the wordmark, the name in lowercase
 * («nocte») in Plus Jakarta Sans 800 tracked at -0.035 em, in the page's text colour, in a line box of line-height 1
 * ([size] the wordmark's). As the board's lockup: the mark's box 1.29 of the word's size, 0.8 from the word's ink, its
 * middle on the x-height's. It reads as the name ([R.string.brand_name]). Where it shows: Ajustes › Acerca de; never on
 * Inicio (the household, 28 December 2026: «no aporta nada»).
 */
@Composable
fun Wordmark(size: Int, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val name = stringResource(R.string.brand_name)
    val style = remember(size, look.text) {
        TextStyle(fontFamily = Fonts.family(BrandMark.WORD_WEIGHT, size), fontWeight = FontWeight(BrandMark.WORD_WEIGHT),
            fontSize = size.sp, lineHeight = size.sp, letterSpacing = BrandMark.TRACKING.em, color = look.text,
            // CSS puts a line's leading half above and half below the text
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
            textMotion = MOVING)
    }
    Row(modifier.clearAndSetSemantics { contentDescription = name },
        verticalAlignment = Alignment.CenterVertically) {
        NocteMark((size * BrandMark.LOCKUP_MARK).dp, Modifier.offset(y = (size * BrandMark.DROP).dp))
        Spacer(Modifier.width((size * (BrandMark.LOCKUP_GAP - BrandMark.N_BEARING)).dp))
        BasicText(name.lowercase(Locale.ROOT), style = style, maxLines = 1)
    }
}

/**
 * Nocte's mark (native/docs/brand/marca.html): a disc of [accent]'s light that the night covers, leaving its crescent at
 * the top right, in a soft halo. [size] is its box, the square that holds both discs; the halo reaches past it, drawn
 * beyond the layout. [accent] is the light, the accent's Noche value in both variants, and [dia] its Día value, where the
 * light ends: the kit's own for each accent ([Look.accentDay]); a colour of its own takes Brisa's rule ([BrandMark.dia]).
 * [day] draws it for Día, its light a step deeper and its halo the kit's softer glow, so the crescent reads on a light
 * page. [closing] (0, as the brand draws it, to 1) takes the night over the whole of the light, the halo going with it, and
 * [night] is the disc's own colour where it lies on another ground: Buenas noches'. The app's pictures (the icon, the banner, the splash) are native/tools/brand.py's, in Cielo.
 */
@Composable
fun NocteMark(size: Dp, modifier: Modifier = Modifier, accent: Color = LocalLook.current.accentNight,
              dia: Color = LocalLook.current.accentDay, day: Boolean = LocalLook.current.light, night: Color = BrandMark.NIGHT,
              closing: () -> Float = OPEN) {
    Spacer(modifier.size(size).drawWithCache {
        val k = this.size.width / BrandMark.BOX
        fun at(x: Float, y: Float) = Offset((x - BrandMark.BOX_X) * k, (y - BrandMark.BOX_Y) * k)
        val light = at(BrandMark.LIGHT_X, BrandMark.LIGHT_Y)
        val cover = at(BrandMark.NIGHT_X, BrandMark.NIGHT_Y)
        val halo = Brush.radialGradient(*BrandMark.haloStops(accent, day), center = light, radius = BrandMark.REACH * k)
        val glow = Brush.radialGradient(*BrandMark.lightStops(accent, dia, day), center = at(BrandMark.GRADIENT_X, BrandMark.GRADIENT_Y),
            radius = BrandMark.GRADIENT_R * k)
        val rim = Stroke(BrandMark.RIM * k)
        onDrawBehind {
            // The night's way over the light: from the brand's place, then onto its middle, a hair past its edge
            val c = closing().coerceIn(0f, 1f)
            val over = lerp(cover, light, c)
            val r = (BrandMark.NIGHT_R + (BrandMark.LIGHT_R + BrandMark.RIM - BrandMark.NIGHT_R) * c) * k
            drawCircle(halo, BrandMark.REACH * k, light, alpha = 1f - c * c)
            drawCircle(glow, BrandMark.LIGHT_R * k, light)
            drawCircle(night, r, over)
            if (c < 1f) drawCircle(BrandMark.RIM_COLOUR, r, over, alpha = 1f - c, style = rim)
        }
    })
}

private val OPEN: () -> Float = { 0f }

/**
 * The board's mark and lockup (its JSON block «brand», which BrandTest reads to check these): the symbol's 200 units,
 * the light's gradient for any accent and the halo, the light's disc blurred, as a radial gradient (the blur of a disc is
 * round, so its gradient is the blur itself).
 */
internal object BrandMark {
    const val LIGHT_X = 105.4f
    const val LIGHT_Y = 94.6f
    const val LIGHT_R = 50f
    const val NIGHT_X = 92.6f
    const val NIGHT_Y = 107.4f
    const val NIGHT_R = 48f
    const val GRADIENT_X = 119.4f
    const val GRADIENT_Y = 74.6f
    const val GRADIENT_R = 80f
    val NIGHT get() = Look.Night.mark
    const val RIM = 1f
    val RIM_COLOUR get() = Look.Night.markRim
    /** The halo: the light's disc blurred by a Gaussian of [SIGMA], at [HALO_NOCHE] (Día's [HALO_DIA]). */
    const val SIGMA = 10f
    const val HALO_NOCHE = .55f
    const val HALO_DIA = .34f
    /** Brisa's Día value for a colour of its own (the image's): mixed with black by this much. */
    const val FREE = .42f

    /** The box: the square that holds both discs. */
    const val BOX_X = NIGHT_X - NIGHT_R
    const val BOX_Y = LIGHT_Y - LIGHT_R
    const val BOX = LIGHT_X + LIGHT_R - BOX_X

    /** How far the halo reaches from the light's centre: four of its blur's deviations past the light's edge. */
    const val REACH = LIGHT_R + 4 * SIGMA

    /** The lockup: the mark's box and the gap to the word's ink, in the word's size; the word's weight and tracking. */
    const val LOCKUP_MARK = 1.29f
    const val LOCKUP_GAP = .8f
    const val WORD_WEIGHT = 800
    const val TRACKING = -.035f
    /** The «n»'s ink from its pen (Plus Jakarta Sans 800: 55 of 1000), so the gap is the board's, ink to ink. */
    const val N_BEARING = .055f
    /**
     * How far below the line box's middle the x-height's lies, where the mark's middle goes: the font's ascent and
     * descent (1.038 and 0.222 em) centred in the line of 1, its x-height's middle 0.273 em over the baseline.
     */
    const val DROP = (1.038f - .222f) / 2 - .273f

    /** A stop of the light: its offset, and the accent mixed towards white or towards its Día value by [t]. */
    private class Stop(val offset: Float, val white: Boolean, val t: Float)

    private val NOCHE = listOf(Stop(0f, true, .89f), Stop(.32f, true, .38f), Stop(.62f, true, 0f), Stop(1f, false, 1f))
    private val DIA = listOf(Stop(0f, true, .4f), Stop(.32f, true, 0f), Stop(.62f, false, .5f), Stop(1f, false, 1f))

    /** Brisa's Día value for a colour of its own: [accent] mixed with black. */
    fun dia(accent: Color) = Color(mix(accent.red, 0f, FREE), mix(accent.green, 0f, FREE), mix(accent.blue, 0f, FREE))

    /** The light's gradient for [accent] and its Día value [dia], mixed in sRGB as the board mixes it. */
    fun lightStops(accent: Color, dia: Color, day: Boolean): Array<Pair<Float, Color>> {
        return (if (day) DIA else NOCHE).map { stop ->
            val to = if (stop.white) Color.White else dia
            stop.offset to Color(mix(accent.red, to.red, stop.t), mix(accent.green, to.green, stop.t),
                mix(accent.blue, to.blue, stop.t))
        }.toTypedArray()
    }

    /** The halo's gradient for [accent]: the accent at its profile's depth, out to [REACH]. */
    fun haloStops(accent: Color, day: Boolean): Array<Pair<Float, Color>> {
        val alpha = if (day) HALO_DIA else HALO_NOCHE
        return profile.map { (rho, depth) -> rho / REACH to accent.copy(alpha = alpha * depth) }.toTypedArray()
    }

    /** Where the halo's profile is kept: dense across the light's edge, where it bends. */
    private val RHO = floatArrayOf(0f, 20f, 28f, 34f, 38f, 42f, 45f, 48f, 51f, 54f, 57f, 60f, 64f, 68f, 73f, 79f, REACH)

    /** The halo's profile: (distance from the light's centre, the blurred disc's coverage there). */
    val profile: List<Pair<Float, Float>> by lazy { RHO.map { it to coverage(it.toDouble()).toFloat() } }

    /**
     * The light's disc blurred, at [rho] from its centre: row by row of the disc, the blur across the row's chord
     * (the error function), weighed by the blur's reach to the row.
     */
    fun coverage(rho: Double): Double {
        val r = LIGHT_R.toDouble()
        val s = SIGMA.toDouble()
        val rows = 400
        var sum = 0.0
        for (i in 0..rows) {
            val y = -r + 2 * r * i / rows
            val chord = sqrt((r * r - y * y).coerceAtLeast(0.0))
            val across = (erf((chord - rho) / (s * SQRT2)) - erf((-chord - rho) / (s * SQRT2))) / 2
            val weight = exp(-y * y / (2 * s * s)) / (s * sqrt(2 * Math.PI))
            sum += (if (i == 0 || i == rows) .5 else 1.0) * weight * across
        }
        return sum * 2 * r / rows
    }

    private const val SQRT2 = 1.4142135623730951

    /** The error function (Abramowitz and Stegun 7.1.26: within 1.5e-7). */
    private fun erf(x: Double): Double {
        val t = 1 / (1 + .3275911 * abs(x))
        val y = 1 - ((((1.061405429 * t - 1.453152027) * t + 1.421413741) * t - .284496736) * t + .254829592) * t * exp(-x * x)
        return if (x >= 0) y else -y
    }

    private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
}
