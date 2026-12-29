package com.nocte.tv.ui.look

import androidx.compose.runtime.staticCompositionLocalOf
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

    /** Inter's optical size for text of [size] px (the subtitles' face): the size itself, within the font's 14 to 32. */
    fun opsz(size: Int): Int = size.coerceIn(14, 32)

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

/** The boards' text styles (docs/redesign's stylesheet), in a [Look]'s colours. */
class Styles(look: Look) {
    /** A row's title (.rt) and its quiet note (.rt small). */
    val rowTitle = inter(30, 640, look.text, line = 36, tracking = -0.012f)
    val rowNote = inter(20, 500, look.quiet, line = 36)
    /** The hero's plot (.body). */
    val body = inter(24, 420, look.body, line = 34)
    /** The hero's line of facts (.meta) and its strong parts (.meta b, .star). */
    val meta = inter(21, 520, look.meta, line = 28, tabular = true)
    val metaStrong = inter(21, 600, look.text, line = 28, tabular = true)
    /**
     * A card's name where it is written under it (CardShape), nothing under the sofa's 20 px (look.md 2; the user,
     * 9 December 2026: names and lines read from the sofa as Buscar's).
     */
    val cardName = inter(20, 600, look.text, line = 24)
    /** Why a title is in the hero ("Porque te gustó…"). */
    val reason = inter(22, 600, look.text, line = 30)
    /** The title when it has no logo (.h-l). */
    val title = inter(60, 720, look.text, line = 66, tracking = -0.025f)
    /** A section's heading (.h-m: Tipografia's Sección, 40/48), Ajustes' panel names. */
    val section = inter(40, 680, look.text, line = 48, tracking = -0.015f)
    /** The clock at 36, Kodyfin's size: the boards' 28 read too small across the room (the user, 8 December 2026). */
    val clock = inter(36, 600, look.text, line = 48, tabular = true)
    val button = inter(24, 620, look.text)
    val pill = inter(20, 600, look.text)
    /** A tag's words ([Badge]): the premium sketch's 17, bold, white at 90 %. */
    val badge = inter(17, 700, TAG_INK)
    val notice = inter(22, 600, look.text, line = 30)

    /** A page's kind over its logo ("Película", "Serie · 2 temporadas"): the premium sketch's eyebrow, 21 in the light. */
    val eyebrow = inter(21, 600, EYEBROW_INK, line = 28)
    /** A page's credits line (Pelicula: 20 px .meta). */
    val credits = inter(20, 520, look.meta, line = 28)
    /** Under an episode's still: its number and name, at a card's name's size. */
    val episodeTitle = inter(20, 640, look.text, line = 26)
    /** A choice dialog's title and what it decides (AjustesDetalle: 700 34/42, 500 20/28). */
    val dialogTitle = inter(34, 700, look.text, line = 42)
    val dialogSub = inter(20, 500, look.meta, line = 28)
    /** A row of Mis servicios (.svc b). */
    val serviceName = inter(22, 620, look.text, line = 26)

    /** On artwork with its dark shade, the same in every mode: a chip's word, a service's letter, at 20 px. */
    val chip = inter(20, 650, Look.Dark.text, tracking = 0.06f)
    val cardTitle = inter(26, 720, Look.Dark.text, line = 30, tracking = -0.01f)
}

/**
 * The player's text, the same in every mode as it lies on the video (docs/redesign: Reproductor, ReproductorPausa,
 * ReproductorAudio), at the sofa's sizes (native/docs/look.md §2: nothing under 20 px; a card's rows at Vesper Home's
 * settings rows' 24, their lines at 20 and their values at 21, a card's title at 32).
 */
object PlayerStyles {
    /** The top line: how it plays, and when it ends beside the clock (.ptime at 520). */
    val status = inter(22, 600, Look.Dark.body, line = 30)
    val clock = inter(22, 520, Look.Dark.body, line = 28, tabular = true)
    /** Under the logo: "T1 · E5 · Espectros de los difuntos". */
    val episode = inter(26, 600, Look.Dark.text, line = 32)
    /** The name where the title has no logo. */
    val name = inter(48, 720, Look.Dark.text, line = 56, tracking = -0.02f)
    /** Under the seek bar (.ptime): where it is, and what is left. */
    val time = inter(22, 600, Look.Dark.text, line = 28, tabular = true)
    val timeLeft = inter(22, 600, Look.Dark.body, line = 28, tabular = true)
    val pill = inter(21, 600, Look.Dark.text)
    // The pause screen
    val meta = inter(21, 520, Look.Dark.meta, line = 28, tabular = true)
    val metaStrong = inter(21, 600, Look.Dark.text, line = 28, tabular = true)
    val plot = inter(25, 420, Look.Dark.body, line = 37)
    val progress = inter(21, 560, Look.Dark.text, tabular = true)
    val ends = inter(21, 520, Look.Dark.meta, line = 28, tabular = true)
    val hint = inter(20, 520, Look.Dark.quiet, line = 26)
    // A card over the video (Vesper Home's settings pane: its title, a row's name, its line and its value)
    val panelTitle = inter(32, 700, Look.Dark.text, line = 40, tracking = -0.015f)
    val row = inter(24, 500, Look.Dark.text)
    /** The choice in use: its tick says it, and its name a little bolder. */
    val rowOn = inter(24, 650, Look.Dark.text)
    val rowNote = inter(20, 500, Look.Dark.meta)
    /** Over a panel, top left: what plays, and that it waits. */
    val playing = inter(24, 600, Look.Dark.text, line = 30)
    val playingNote = inter(20, 520, Look.Dark.body, line = 26)
    /** Saltar intro's note and the bar's part names. */
    val skipNote = inter(21, 520, Look.Dark.body, tabular = true)
    val segmentLabel = inter(20, 650, Look.Dark.body, tracking = 0.1f)
    /** The next episode's card (ReproductorSiguiente). */
    val cardTitle = inter(26, 640, Look.Dark.text, line = 32)
    val cardMeta = inter(20, 520, Look.Dark.meta, line = 26)
    /** Episodios' rows (.erow b and span). */
    val episodeRow = inter(24, 620, Look.Dark.text, line = 30)
    val episodeNote = inter(20, 500, Look.Dark.meta, line = 26, tabular = true)
    /** Info: the plot, a row's value (.rowx .v), who directed it and the age rating. */
    val infoPlot = inter(23, 420, Look.Dark.body, line = 33)
    val rowValue = inter(21, 500, Look.Dark.meta, tabular = true)
    val director = inter(22, 560, Look.Dark.text, line = 30)
    val badge = inter(17, 700, TAG_INK)
    /** A line at a panel's foot (Reparto's: what OK on someone does to the video). */
    val panelNote = inter(21, 500, Look.Dark.meta, line = 28)
    /** ¿Quién es este? (QuienEsEste): the line under its title, and a character's name. */
    val xraySub = inter(20, 500, Look.Dark.meta, line = 26)
    val xrayName = inter(25, 620, Look.Dark.text, line = 30)
    /** Ponme al día (PonmeAlDia): the line under the logo, its paragraphs and the note at its foot. */
    val recapLine = inter(22, 560, Look.Dark.meta, line = 28)
    val recapText = inter(26, 420, Look.Dark.recap, line = 38)
    val recapNote = inter(20, 500, Look.Dark.quiet, line = 26)
    /**
     * The end panel (ReproductorFinal): its question, a rating's name (the focused one's bolder), the line under them and
     * the cards' lines.
     */
    val endQuestion = inter(26, 620, Look.Dark.text, line = 32)
    val endLabel = inter(20, 560, Look.Dark.body, line = 24)
    val endLabelOn = inter(20, 640, Look.Dark.text, line = 24)
    val endNote = inter(20, 500, Look.Dark.quiet, line = 26)
    val endCaption = inter(20, 520, Look.Dark.meta, line = 26, tabular = true)
}

val LocalStyles = staticCompositionLocalOf { Styles(Look(Theme.PENUMBRA)) }

/**
 * The light rule's whites (the household, 28 December 2026: «no uses luz de manera excesiva porque le quita sensación
 * premium, hazlo solo de forma estratégica»): what is neither the focus nor the one primary action is white at one of
 * four strengths, never glowing ([full], [high], [mid], [low]); a rule between parts and a panel's edge are hairlines of
 * it, and a bar's track lies under its white. A screen takes these, never an alpha of white of its own (look_lint).
 */
object Ink {
    val full = Color.White
    val high = Color(0xCCFFFFFF)
    val mid = Color(0x99FFFFFF)
    val low = Color(0x66FFFFFF)
    /** A rule between parts (the rail's over its foot): white at 12 %. */
    val rule = Color(0x1FFFFFFF)
    /** A panel's edge (the rail's right one): white at 10 %. */
    val edge = Color(0x1AFFFFFF)
    /** A bar's track under its white (a card's watched bar, a begun title's): white at 24 %. */
    val track = Color(0x3DFFFFFF)
    /** A choice that cannot be undone (GlassMenu's Eliminar): its red words, and its tint and hairline at rest. */
    val danger = Color(0xFFFF7A72)
    val dangerFill = Color(0x1AFF5A5A)
    val dangerRim = Color(0x59FF6B6B)
}

/** An eyebrow's ink («Nuevo en tu Jellyfin»): white at 60 %, never the theme's light (the household, 28 December 2026). */
val EYEBROW_INK = Ink.mid
