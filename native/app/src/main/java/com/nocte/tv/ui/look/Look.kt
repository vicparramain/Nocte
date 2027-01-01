package com.nocte.tv.ui.look

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * Brisa's two variants (the household's choice, 29 December 2026): Noche, for watching in the dark, and Día, for a room
 * in daylight. Both are solid grounds and surfaces; only the window, the screensaver and the player show artwork whole.
 */
enum class Variant { NOCHE, DIA }

/** What the household chose in Ajustes › Pantalla y aspecto: one variant, or Según la hora ([Looks.variantAt]). */
enum class VariantChoice { NOCHE, DIA, HORA }

/**
 * Brisa's accents: the colour of the focus's ring, a chosen tick, a bar's progress and the one eyebrow over a title. Each
 * has its tone over Noche ([night]), a deeper one over Día ([day]) and the ink that reads on it over Noche ([inkNight]).
 * [title] is a name, the same in both languages. [IMAGEN] is «Sigue a la imagen»: the artwork's colour ([Brisa.accent]),
 * Cielo's until a picture tells one. Cielo is the household's default (29 December 2026).
 */
enum class Accent(val title: String, val night: Long, val day: Long, val inkNight: Long) {
    CIELO("Cielo", 0xFF45B5F2, 0xFF1570C2, 0xFF04121C),
    AURORA("Aurora", 0xFF36D4B7, 0xFF0A8270, 0xFF03140F),
    AMBAR("Ámbar", 0xFFF6B140, 0xFFA65E00, 0xFF1A0F00),
    CORAL("Coral", 0xFFFF6F80, 0xFFC43049, 0xFF22050A),
    LAVANDA("Lavanda", 0xFFAC97FF, 0xFF6445D4, 0xFF100826),
    GRAFITO("Grafito", 0xFFC8CFD7, 0xFF38414B, 0xFF0B0D10),
    IMAGEN("", 0xFF45B5F2, 0xFF1570C2, 0xFF04121C);

    companion object {
        /** The six that are colours of their own, for a chooser: every one but [IMAGEN]. */
        val fixed: List<Accent> get() = entries.filter { it != IMAGEN }

        /** The fixed accent nearest [colour], measured in OkLab (an old theme's light, as the household's setting moves). */
        fun nearest(colour: Color): Accent = fixed.minBy { okDistance(Color(it.night), colour) }
    }
}

/**
 * One look: every colour a screen draws comes from here, never a literal (Kodyfin's rule, kept). Brisa's tokens
 * (native/docs/look.md): the ground ([ground]), the floating surfaces (a sheet, a panel, a menu: [panel]), the pieces on
 * them (a button, a chip, a card's ground: [surface]) and a focused piece's ([raised]); the words' four tones ([text],
 * [body], [meta], [quiet]); the primary button's fill and its ink ([fill], [onFill]); the accent and the ink on it.
 * [choice] is what the household chose, [variant] what it is now.
 */
class Look(val variant: Variant = Variant.NOCHE, val accentChoice: Accent = Accent.CIELO,
           val choice: VariantChoice = if (variant == Variant.DIA) VariantChoice.DIA else VariantChoice.NOCHE) {
    private val day = variant == Variant.DIA

    /** Whether it is Día: what was drawn white for the night is drawn in [text] here (a logo on the ground). */
    val light = day
    /** A name for what is baked once a look (a page's shades, the ground). */
    val key: String = "${variant.name}-${accentChoice.name}"

    val ground = Color(if (day) 0xFFE9EDF2 else 0xFF05070A)
    /** A floating surface: a sheet, a panel, a menu, a dialog, the dock. */
    val panel = Color(if (day) 0xFFF7F9FB else 0xFF11151A)
    /** A piece: a button, a chip, a field, a key, a card's ground. */
    val surface = Color(if (day) 0xFFFFFFFF else 0xFF191E25)
    /** A focused piece's fill. */
    val raised = Color(if (day) 0xFFFFFFFF else 0xFF262D36)
    /** A row's ground set into a panel (Ajustes' cards). */
    val inset = Color(if (day) 0xFFF1F4F7 else 0xFF1B2128)
    /** A switch's or a slider's track, its line, and a switch's knob when off. */
    val track = Color(if (day) 0xFFE4E9EE else 0xFF2A313A)
    val trackLine = Color(if (day) 0xFF8E98A3 else 0xFF4A535E)
    val knob = Color(if (day) 0xFF66707B else 0xFFA7B0BA)
    val text = if (day) Color(0xFF0E1318) else Night.text
    val body = if (day) Color(0xFF36404B) else Night.body
    val meta = Color(if (day) 0xFF56606B else 0xFF99A2AD)
    val quiet = Color(if (day) 0xFF717B86 else 0xFF78818C)
    /** The primary button's fill (white over Noche, ink over Día: the accent belongs to the focus), and its words. */
    val fill = Color(if (day) 0xFF0E1318 else 0xFFF4F6F8)
    val onFill = Color(if (day) 0xFFFFFFFF else 0xFF0A0D11)
    val danger = Color(if (day) 0xFFCF3339 else 0xFFFF6B6B)
    val live = Color(if (day) 0xFFE0263C else 0xFFF0384D)
    /** A surface's rim, all round, and its light along the top. */
    val edge = Color(if (day) 0x16101828 else 0x0FFFFFFF)
    val hi = Color(if (day) 0xFFFFFFFF else 0x16FFFFFF)
    /** The chosen one's quiet frame (1.5 px) and its fill: never the accent, which is the focus's. */
    val chosenLine = Color(if (day) 0x66101828 else 0x5CFFFFFF)
    val chosenFill = text.copy(alpha = .07f)
    /** A card's rim over its picture (Brisa's .card::after: white .085 over Noche, .1 over Día). */
    val rim = Color(if (day) 0x1AFFFFFF else 0x16FFFFFF)
    /** A divider between parts of a surface. */
    val line = Color(if (day) 0x24101828 else 0x1AFFFFFF)
    val hair = edge
    val on = chosenFill
    /** The shadows' colour: black over Noche, a cool slate over Día. */
    val shade = Color(if (day) 0xFF101828 else 0xFF000000)
    /** How strong the accent's halo round a focused thing is. */
    val glow = if (day) .34f else .5f

    /** The accent now, without the artwork's ([Brisa.accent] reads that), and the ink that reads on it. */
    val accent = accentOn(null)
    val onAccent = if (day) Color.White else Color(accentChoice.inkNight)

    /** The accent over [art] (Sigue a la imagen: the artwork's colour, lit for Noche, deepened 42 % for Día). */
    fun accentOn(art: Color?): Color {
        val night = if (accentChoice == Accent.IMAGEN && art != null) artAccent(art) else Color(accentChoice.night)
        return when {
            !day -> night
            accentChoice == Accent.IMAGEN && art != null -> lerp(night, Color.Black, .42f)
            else -> Color(accentChoice.day)
        }
    }

    /** What reads on the primary button and on a light fill. */
    val ink = onFill
    /** The old glass's names: the floating surface, a row's ground and the rim. */
    val glass = panel

    /** A streak's flame (Tu resumen's Racha): amber whatever the look. */
    val flame = Color(0xFFFFC15C)

    /**
     * The accent's own two values, whatever the variant: its Noche light and its Día value (Nocte's mark: its light, and
     * where the light ends in Día). Sigue a la imagen's are Cielo's, the mark's colour of its own.
     */
    val accentNight: Color get() = Color(accentChoice.night)
    val accentDay: Color get() = Color(accentChoice.day)

    override fun equals(other: Any?): Boolean =
        other is Look && other.variant == variant && other.accentChoice == accentChoice && other.choice == choice

    override fun hashCode(): Int = (variant.ordinal * 31 + accentChoice.ordinal) * 31 + choice.ordinal

    override fun toString(): String = "Look($key, $choice)"

    /**
     * Nocte's night, the canvas where nothing has a picture yet (the first-run wizard, Inicio with the apps alone, the
     * screensaver before Inicio first listed, the phone's page): the brand's (A · Eclipse, native/docs/brand), a slate
     * glow high at the right into the night's black, CSS's radial-gradient(120% 95% at 72% 26%, glow, middle 58%, deep).
     * No horizon and no star: Nocte's evening is gone (the household, 28 December 2026).
     */
    object Night {
        val glow = Color(0xFF1A2232)
        val middle = Color(0xFF0C0F15)
        val deep = Color(0xFF07080B)
        /** The ground under the splash and Nocte's cover at its start (res/values/colors.xml's brand_night). */
        val cover = middle
        /** Nocte's mark's night, the disc that covers its light (native/docs/brand/marca.html), and its fine rim. */
        val mark = Color(0xFF090C11)
        val markRim = Color(0x1AFFFFFF)
        /** The ground of Buenas noches (docs/brisa: buenas-noches), the darkest there is: the TV is about to go off. */
        val last = Color(0xFF020305)
        /** Noche's words, on the night whatever the variant (the cover at the start, as Android's splash is the night). */
        val text = Color(0xFFF4F6F8)
        val body = Color(0xFFC2C9D2)
    }

    /**
     * The library's mark on its titles, La V en lo tuyo (docs/redesign: .vm): dark glass (rgba(12,13,18,.58)) under a
     * sheen (.22 to .04), its light top edge (.32) and rim (.12), its shadow (.4) and the white V. The same in every
     * mode, as it lies on artwork; its star white ([Look.accentOnArt]).
     */
    object Mark {
        val ground = Color(0x940C0D12)
        val sheenTop = Color(0x38FFFFFF)
        val sheenBottom = Color(0x0AFFFFFF)
        val topLine = Color(0x52FFFFFF)
        val rim = Color(0x1FFFFFFF)
        val shadow = Color(0x66000000)
        val letter = Color(0xFFFFFFFF)
        /** A watched title's mark (Brisa's .seen): a white disc, its tick in ink, its shadow (black .4). */
        val seen = Color(0xFFFFFFFF)
        val seenTick = Color(0xFF0A0D11)
        val seenShade = Color(0x66000000)
    }

    /**
     * What lies on a picture whatever the variant: the shade under a caption, and the waiting moon's disc over artwork and video.
     */
    object Dark {
        val shade = Color(0xC706070A)
        val track = Color(0x47FFFFFF)
    }

    /**
     * The player's layers over the video, the same in every mode (docs/redesign: Reproductor's .osdt and .osdb, .seek;
     * ReproductorPausa's dim).
     */
    object Player {
        val knobShadow = Color(0x80000000)
        /** The Temporizador's end: the picture fades to this black before playback stops. */
        val night = Color(0xFF000000)
    }

    /**
     * En directo's tones, the same in every mode, as they lie on art.
     */
    object Live {
        /**
         * The tones of what has no picture (a channel's card and mark, a title's made cover): the light, the middle and
         * the dark stop. Nocte's night (the household's sketches, 28 December 2026: their invented posters' slate, sage,
         * ochre and rust, the brand's night blue), deep and desaturated, so a row of them reads as one night and never
         * louder than the pictures beside it: slate, sage, ochre, rust, wine, sea, dusk and the night's own blue.
         */
        val tones: List<List<Color>> = listOf(
            listOf(Color(0xFF4E6176), Color(0xFF1C2533), Color(0xFF0A0E14)),
            listOf(Color(0xFF4A5E55), Color(0xFF1E2924), Color(0xFF0B110F)),
            listOf(Color(0xFF8E7B58), Color(0xFF362F23), Color(0xFF13110E)),
            listOf(Color(0xFF7A4D3C), Color(0xFF33201A), Color(0xFF120C09)),
            listOf(Color(0xFF6A3E50), Color(0xFF2B1820), Color(0xFF10090C)),
            listOf(Color(0xFF3E636C), Color(0xFF17282D), Color(0xFF081012)),
            listOf(Color(0xFF5B5479), Color(0xFF242136), Color(0xFF0C0B13)),
            listOf(Color(0xFF34425C), Color(0xFF151C2A), Color(0xFF07080B)),
        )

        fun tone(index: Int): List<Color> = tones[Math.floorMod(index, tones.size)]
    }

    /**
     * The subtitles (Ajustes › Reproducción › Aspecto de los subtítulos), the same in every mode as they lie on the video:
     * their two colours, the outline and the light shadow under it (Kodyfin's: Kodi's 40 %), Sombra's darker shadow, which
     * holds the letters alone, and Fondo's band.
     */
    object Subtitles {
        val white = Color(0xFFFFFFFF)
        val yellow = Color(0xFFFFE14D)
        val edge = Color(0xFF000000)
        val shadow = Color(0x66000000)
        val shadowDark = Color(0xD9000000)
        val band = Color(0xB3000000)
    }

    /** Aspecto de los subtítulos' still frame: a bright sky down to a low sun, and its glint on a dark sea. */
    object SubtitleScene {
        val skyTop = Color(0xFF6F98BF)
        val skyLow = Color(0xFFF1D2A0)
        val sun = Color(0xFFFFF7E3)
        val glow = Color(0x99FFD8A0)
        val clear = Color(0x00FFD8A0)
        val glint = Color(0x8CF7D9A8)
        val seaTop = Color(0xFF29475F)
        val seaLow = Color(0xFF0B1520)
    }
}

/**
 * The artwork's colour as an accent over Noche (Sigue a la imagen): its hue at a ring's strength and light, so a muddy
 * picture still gives a clear ring; a picture with hardly any colour gives Grafito's.
 */
internal fun artAccent(art: Color): Color {
    val max = maxOf(art.red, art.green, art.blue)
    val min = minOf(art.red, art.green, art.blue)
    if (max - min < .05f) return Color(Accent.GRAFITO.night)
    val d = max - min
    val hue = when (max) {
        art.red -> ((art.green - art.blue) / d).mod(6f)
        art.green -> (art.blue - art.red) / d + 2f
        else -> (art.red - art.green) / d + 4f
    } * 60f
    return Color.hsl(hue, ART_SATURATION, ART_LIGHT)
}

private const val ART_SATURATION = .78f
private const val ART_LIGHT = .64f

/** Two colours' distance in OkLab, a perceptual one. */
internal fun okDistance(a: Color, b: Color): Float {
    val x = okLab(a)
    val y = okLab(b)
    return kotlin.math.sqrt((x[0] - y[0]).let { it * it } + (x[1] - y[1]).let { it * it } + (x[2] - y[2]).let { it * it })
}

private fun okLab(c: Color): FloatArray {
    fun lin(v: Float) = if (v <= .04045f) v / 12.92f else Math.pow(((v + .055f) / 1.055f).toDouble(), 2.4).toFloat()
    val r = lin(c.red)
    val g = lin(c.green)
    val b = lin(c.blue)
    val l = Math.cbrt((.4122214708f * r + .5363325363f * g + .0514459929f * b).toDouble()).toFloat()
    val m = Math.cbrt((.2119034982f * r + .6806995451f * g + .1073969566f * b).toDouble()).toFloat()
    val s = Math.cbrt((.0883024619f * r + .2817188376f * g + .6299787005f * b).toDouble()).toFloat()
    return floatArrayOf(.2104542553f * l + .7936177850f * m - .0040720468f * s,
        1.9779984951f * l - 2.4285922050f * m + .4505937099f * s,
        .0259040371f * l + .7827717662f * m - .8086757660f * s)
}

val LocalLook = staticCompositionLocalOf { Look() }

/**
 * The household's look, kept on the device (Ajustes › Pantalla y aspecto): the variant chosen (Noche, Día or Según la
 * hora), the accent (Cielo until chosen), [ground], the desktop's, and [follows], Tinte de la imagen (the ground takes a little of the window's
 * colour; on until said otherwise). An old theme (Nocte's seven, 28 December 2026) becomes Noche with its light's nearest
 * accent the first time it is read, and its key goes.
 */
object Looks {
    private const val FILE = "look"
    private const val FOLLOWS = "follows"
    private const val VARIANT = "variant"
    private const val ACCENT = "accent"
    private const val THEME = "theme"
    private const val GROUND = "ground"
    /** Día from this hour to [NIGHT_FROM], under Según la hora. */
    const val DAY_FROM = 8
    const val NIGHT_FROM = 20

    /** Tinte de la imagen, read where the ground draws, so a change shows at once. */
    var follows by mutableStateOf(true)
        private set

    /** The desktop's ground (Fondo del escritorio), Cordillera until said otherwise. */
    var ground by mutableStateOf(DeskGround.CORDILLERA)
        private set

    fun load(context: Context): Look {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        follows = prefs.getBoolean(FOLLOWS, true)
        ground = DeskGround.entries.firstOrNull { it.name == prefs.getString(GROUND, null) } ?: DeskGround.CORDILLERA
        val choice = VariantChoice.entries.firstOrNull { it.name == prefs.getString(VARIANT, null) }
        val accent = Accent.entries.firstOrNull { it.name == prefs.getString(ACCENT, null) }
        if (choice != null) return look(choice, accent ?: Accent.CIELO)
        // Never saved since Brisa: an old theme, if one was chosen, becomes Noche and its nearest accent
        val moved = look(VariantChoice.NOCHE, accentOf(prefs.getString(THEME, null)))
        if (prefs.contains(THEME)) save(context, moved)
        return moved
    }

    /** [choice] and [accent] as a look now: Según la hora's variant by the clock ([variantAt]). */
    fun look(choice: VariantChoice, accent: Accent, now: Long = System.currentTimeMillis()): Look =
        Look(variantAt(choice, now), accent, choice)

    /** The same choices at [now]: another variant once Según la hora's hour turns, else [look] itself. */
    fun at(look: Look, now: Long = System.currentTimeMillis()): Look =
        if (look.choice != VariantChoice.HORA) look else look(look.choice, look.accentChoice, now).let { if (it == look) look else it }

    /** The variant [choice] gives at [now]: Según la hora's is Día from [DAY_FROM] to [NIGHT_FROM]. */
    fun variantAt(choice: VariantChoice, now: Long): Variant = when (choice) {
        VariantChoice.NOCHE -> Variant.NOCHE
        VariantChoice.DIA -> Variant.DIA
        VariantChoice.HORA -> {
            val hour = java.util.Calendar.getInstance().apply { timeInMillis = now }.get(java.util.Calendar.HOUR_OF_DAY)
            if (hour in DAY_FROM until NIGHT_FROM) Variant.DIA else Variant.NOCHE
        }
    }

    /** An old theme's accent: its light's nearest; Cielo for none or a name no theme had. */
    fun accentOf(theme: String?): Accent = OLD_THEMES[theme]?.let { Accent.nearest(Color(it)) } ?: Accent.CIELO

    /** Nocte's seven themes' lights (28 December 2026), for the move ([accentOf]). */
    private val OLD_THEMES = mapOf("PENUMBRA" to 0xFFF1DFBF, "LUNA" to 0xFFCDDCF5, "MEDIANOCHE" to 0xFF86A9FF,
        "FAROLA" to 0xFFFFB45E, "NEON" to 0xFFFF6AD5, "BOSQUE" to 0xFF86E0AD, "TERCIOPELO" to 0xFFFF7080)

    fun save(context: Context, look: Look) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(VARIANT, look.choice.name).putString(ACCENT, look.accentChoice.name)
            .remove(THEME).remove("mode").apply()
    }

    /** The desktop on [chosen] from now on. */
    fun stand(context: Context, chosen: DeskGround) {
        ground = chosen
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(GROUND, chosen.name).apply()
    }

    fun follow(context: Context, on: Boolean) {
        follows = on
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(FOLLOWS, on).apply()
    }
}

/**
 * A screen drawn in the boards' pixels: docs/redesign draws every screen at 1920x1080, and inside a
 * Board one dp is one of those pixels, so a measure is copied from a board as it is (1.dp at 1080p
 * is a pixel of the TV's picture, whatever density the device reports). The look's words and the
 * kit's palette follow [look] ([Brisa.use]).
 */
@Composable
fun Board(look: Look = LocalLook.current, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val widthDp = LocalConfiguration.current.screenWidthDp
    val board = remember(density.density, widthDp) { Density(density.density * widthDp / BOARD_WIDTH, fontScale = 1f) }
    Brisa.use(look)
    CompositionLocalProvider(LocalDensity provides board, LocalLook provides look) {
        content()
    }
}

const val BOARD_WIDTH = 1920f
