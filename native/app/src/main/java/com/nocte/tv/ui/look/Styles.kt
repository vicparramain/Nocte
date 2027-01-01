package com.nocte.tv.ui.look

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.nocte.tv.R

/**
 * Plus Jakarta Sans, Nocte's one face (SIL Open Font License), from its variable font: each weight a style names drawn as
 * it is, 200 to 800 (the household's choice from the specimen, 28 December 2026). [inter] keeps its name for the screens
 * that call it. The subtitles keep their own Inter Medium (player/SubtitleLayer.kt, res/font/inter_variable.ttf).
 */
object Fonts {
    private val families = HashMap<Long, FontFamily>()

    /**
     * Nocte's typeface: Plus Jakarta Sans, the variable font (OFL, assets/licenses/PlusJakartaSans-OFL.txt), its weight
     * set on the axis, 200 to 800 (the household's choice from the specimen, 28 December 2026: Inter felt «muy by
     * default»). The subtitles keep Inter Medium (player/SubtitleLayer). [size] is kept for the callers.
     */
    @Synchronized
    fun family(weight: Int, @Suppress("UNUSED_PARAMETER") size: Int = 14): FontFamily {
        val drawn = weight.coerceIn(200, 800)
        return families.getOrPut(drawn.toLong()) {
            FontFamily(Font(R.font.plus_jakarta_sans, FontWeight(drawn), variationSettings = FontVariation.Settings(FontVariation.weight(drawn))))
        }
    }

    @Volatile
    private var sansFace: android.graphics.Typeface? = null

    /**
     * The typeface for pictures drawn with Android's canvas (the cards' mark): the variable font, its weight set on the
     * paint (Paint.fontVariationSettings).
     */
    fun sansTypeface(context: android.content.Context): android.graphics.Typeface =
        sansFace ?: context.resources.getFont(R.font.plus_jakarta_sans).also { sansFace = it }
}

internal fun inter(size: Int, weight: Int, color: Color, line: Int? = null, tracking: Float = 0f,
                  tabular: Boolean = false) = TextStyle(
    fontFamily = Fonts.family(weight, size),
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = line?.sp ?: TextUnit.Unspecified,
    letterSpacing = tracking.em,
    color = color,
    fontFeatureSettings = if (tabular) "tnum" else null,
    // CSS puts a line's extra height half above and half below the text
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    textMotion = MOVING,
)

/**
 * Every piece grows as it takes the focus (a graphics layer's scale), and text drawn for standing still snaps each glyph to
 * a whole pixel at each step of the zoom, so the letters jumped about one by one (the household, 13 December 2026): drawn
 * for motion (no hinting, glyphs at subpixel places, scaled linearly) they grow together, as one picture.
 */
internal val MOVING = TextMotion.Animated

/**
 * The words' and lines' tones on Brisa's grounds and surfaces, the look's own (read as they draw, so they follow the
 * variant): [full], [high], [mid] and [low] are the words' four ([Look.text], [Look.body], [Look.meta], [Look.quiet]); a
 * bar's track lies under its fill. A screen takes these, never
 * an alpha of white of its own (look_lint). Over artwork and video the words are white: [Look.Dark], the player's words (VideoParts.kt).
 */
object Ink {
    val full: Color get() = Brisa.look.text
    val high: Color get() = Brisa.look.body
    val mid: Color get() = Brisa.look.meta
    val low: Color get() = Brisa.look.quiet
    /** A bar's track under its fill (a card's watched bar, a begun title's). */
    val track: Color get() = Brisa.look.track
    /** A choice that cannot be undone (GlassMenu's Eliminar): its red words, and its tint and hairline at rest. */
    val danger: Color get() = Brisa.look.danger
}
