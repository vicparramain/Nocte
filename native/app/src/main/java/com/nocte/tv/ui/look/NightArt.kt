package com.nocte.tv.ui.look

import android.graphics.LinearGradient
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import kotlin.math.roundToInt

/**
 * The night's six tones (Brisa's boards 20 and 21), each a light into its dark: what a picture Nocte draws itself is made
 * of. The same in Noche and Día, as a picture is.
 */
enum class NightTone(internal val light: Color, internal val dark: Color) {
    TINTA(Color(0xFF1E2A44), Color(0xFF0C111C)),
    VINO(Color(0xFF43202C), Color(0xFF170A10)),
    MUSGO(Color(0xFF1F3A30), Color(0xFF0A1611)),
    OCRE(Color(0xFF4A3518), Color(0xFF1A1108)),
    PIZARRA(Color(0xFF2A3340), Color(0xFF0E1217)),
    CIRUELA(Color(0xFF35234A), Color(0xFF130C1C));

    companion object {
        /** The tone [seed] keeps wherever it shows (a song's key, a game's file), so a row of them is not one colour. */
        fun of(seed: String): NightTone = entries[Math.floorMod(seed.hashCode(), entries.size)]
    }
}

/**
 * A cover of Nocte's own where something has no picture (Brisa's board 20, «Juego y álbum»): one of the night's tones
 * ([NightTone], by [seed]) lit from its top right, the crescent of light Nocte's mark is made of over it, never the mark
 * itself, and what it is by its [sign] at the top left. As wide and high as [modifier] says; a small one (a row's) is its
 * tone and its crescent alone, as board 25's music bar has it. Its frame is its caller's (a card, [CoverFrame]).
 */
@Composable
fun NightCover(seed: String, modifier: Modifier = Modifier, sign: ImageVector? = null) {
    val scale = LocalDensity.current.density
    BoxWithConstraints(modifier) {
        val w = maxWidth.value.roundToInt().coerceAtLeast(1)
        val h = maxHeight.value.roundToInt().coerceAtLeast(1)
        val tone = remember(seed) { NightTone.of(seed) }
        val picture = remember(tone, w, h, scale) { NightArt.of(tone, w, h, scale) }
        Image(picture, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
        val side = minOf(w, h)
        if (sign != null && side >= SIGN_FROM) {
            val s = side / SIGN_ON
            Icon(sign, SIGN_INK, (SIGN * s).dp, Modifier.align(Alignment.TopStart).padding((SIGN_IN * s).dp))
        }
    }
}

/** The sign's side and its place on a cover of 240 (board 20), and the smallest cover that has one. */
private const val SIGN = 40f
private const val SIGN_IN = 22f
private const val SIGN_ON = 240f
private const val SIGN_FROM = 100
private val SIGN_INK = Color(0xD9FFFFFF)

/**
 * A genre's own picture (Explorar por género's tile and the window over it): one of the night's tones, the genre's own
 * ([GENRES]), its crescent, and the genre's sign large in the middle (a [tile]'s at its top right, its name
 * on its foot) with its echo running off the foot. Until 30 December
 * 2026 a genre borrowed a title's still, which said nothing of it (the household: «algo temático»).
 */
@Composable
fun GenreArt(genre: String, modifier: Modifier = Modifier, tile: Boolean = false) {
    val (tone, sign) = GENRES[genre] ?: (NightTone.of(genre) to Icons.film)
    NightSign(tone, sign, modifier, tile)
}

/** The same picture for anything told by a [sign] of its own ([GenreArt], ¿Qué vemos?'s voice). */
@Composable
fun NightSign(tone: NightTone, sign: ImageVector, modifier: Modifier = Modifier, tile: Boolean = false) {
    val scale = LocalDensity.current.density
    BoxWithConstraints(modifier.clipToBounds()) {
        val w = maxWidth.value.roundToInt().coerceAtLeast(1)
        val h = maxHeight.value.roundToInt().coerceAtLeast(1)
        val picture = remember(tone, w, h, scale) { NightArt.of(tone, w, h, scale) }
        Image(picture, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
        Icon(sign, ECHO_INK, (h * ECHO).dp, Modifier.align(Alignment.BottomStart).wrapContentSize(unbounded = true)
            .offset((w * ECHO_X).dp, (h * ECHO_Y).dp))
        if (tile) Icon(sign, SIGN_INK, (h * TILE_EMBLEM).dp, Modifier.align(Alignment.TopEnd).padding((h * TILE_IN).dp))
        else Icon(sign, SIGN_INK, (h * EMBLEM).dp, Modifier.align(Alignment.Center))
    }
}

/** The genre's sign in its picture and its faint echo: their sides and the echo's place, by the picture's sides. */
private const val EMBLEM = .4f
private const val TILE_EMBLEM = .36f
private const val TILE_IN = .12f
private const val ECHO = 1.3f
private const val ECHO_X = -.04f
private const val ECHO_Y = .42f
private val ECHO_INK = Color(0x0FFFFFFF)

/** Each genre's tone and sign, by the names Nocte gives them (ai/Genres). */
private val GENRES: Map<String, Pair<NightTone, ImageVector>> = mapOf(
    "Acción" to (NightTone.OCRE to Icons.bolt),
    "Aventura" to (NightTone.MUSGO to Icons.compass),
    "Animación" to (NightTone.CIRUELA to Icons.brush),
    "Anime" to (NightTone.VINO to Icons.anime),
    "Bélica" to (NightTone.MUSGO to Icons.medal),
    "Ciencia ficción" to (NightTone.TINTA to Icons.saucer),
    "Comedia" to (NightTone.OCRE to Icons.maskHappy),
    "Concurso" to (NightTone.OCRE to Icons.trophy),
    "Crimen" to (NightTone.PIZARRA to Icons.fingerprint),
    "Documental" to (NightTone.MUSGO to Icons.binoculars),
    "Drama" to (NightTone.TINTA to Icons.maskSad),
    "Entrevistas" to (NightTone.PIZARRA to Icons.chats),
    "Familia" to (NightTone.MUSGO to Icons.family),
    "Fantasía" to (NightTone.CIRUELA to Icons.wand),
    "Historia" to (NightTone.OCRE to Icons.castle),
    "Misterio" to (NightTone.TINTA to Icons.detective),
    "Música" to (NightTone.CIRUELA to Icons.notes),
    "Noticias" to (NightTone.PIZARRA to Icons.newspaper),
    "Reality" to (NightTone.PIZARRA to Icons.camera),
    "Romance" to (NightTone.VINO to Icons.heart),
    "Suspense" to (NightTone.PIZARRA to Icons.eyes),
    "Telenovela" to (NightTone.VINO to Icons.heartBreak),
    "Terror" to (NightTone.VINO to Icons.ghost),
    "Western" to (NightTone.OCRE to Icons.hat),
)

/**
 * A picture's own colour ([tone]) as one of the night's tones, a light of it into its dark: what stands round a picture in a
 * frame of another shape, never black nor white.
 */
internal fun nightOf(tone: Color): Pair<Color, Color> {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(tone.toArgb(), hsl)
    hsl[1] = hsl[1].coerceAtMost(ROUND_VIVID)
    hsl[2] = ROUND_LIGHT
    val light = Color(ColorUtils.HSLToColor(hsl))
    hsl[2] = ROUND_DARK
    return light to Color(ColorUtils.HSLToColor(hsl))
}

private const val ROUND_VIVID = .5f
private const val ROUND_LIGHT = .34f
private const val ROUND_DARK = .16f

/** The covers Nocte draws, baked once a tone and size: a gradient drawn live costs the Streamer's GPU dearly. */
internal object NightArt {
    /** A crescent's numbers on a cover of 300 (board 20's .8 at 240, board 25's 1.4 at 420), and at the smallest covers. */
    private const val CRESCENT_ON = 300f
    private const val CRESCENT_LEAST = .3f
    /** A made poster's width, where its crescent is whole (board 21). */
    private const val TITLE_ON = 288f
    /** The crescent's disc and how far past the cover's top right it hangs; its light's step across it; its glow's blur. */
    private const val DISC = 230f
    private const val PAST_X = 46f
    private const val PAST_Y = 40f
    private const val STEP_X = -20f
    private const val STEP_Y = 16f
    private const val GLOW = 70f
    private val LIGHT = Color(0x33FFFFFF)

    private val made = LruCache<String, ImageBitmap>(24)

    /** [tone]'s cover, [w] x [h] board pixels at [scale] (the screen's density). */
    @Synchronized
    fun of(tone: NightTone, w: Int, h: Int, scale: Float): ImageBitmap {
        val key = "${tone.name}-$w-$h-$scale"
        made.get(key)?.let { return it }
        return paint(tone.light, tone.dark, w, h, scale, moon = true).also { made.put(key, it) }
    }

    /** The ground of [tone]'s own light round a picture ([nightOf]), [w] x [h] board pixels at [scale]. */
    @Synchronized
    fun round(tone: Color, w: Int, h: Int, scale: Float): ImageBitmap {
        val key = "round-${tone.toArgb()}-$w-$h-$scale"
        made.get(key)?.let { return it }
        val (light, dark) = nightOf(tone)
        return paint(light, dark, w, h, scale, moon = false).also { made.put(key, it) }
    }

    /** A title's made cover's ground (brisa.py's made_art): [tone]'s light from higher up, the crescent, and the foot's shade its words are read on. */
    @Synchronized
    fun made(tone: NightTone, w: Int, h: Int, scale: Float): ImageBitmap {
        val key = "made-${tone.name}-$w-$h-$scale"
        made.get(key)?.let { return it }
        return paint(tone.light, tone.dark, w, h, scale, moon = true, title = true).also { made.put(key, it) }
    }

    private fun paint(light: Color, dark: Color, w: Int, h: Int, scale: Float, moon: Boolean, title: Boolean = false): ImageBitmap {
        val bitmap = Bitmap.createBitmap((w * scale).roundToInt().coerceAtLeast(1), (h * scale).roundToInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        if (title) titleGround(canvas, light, dark, w.toFloat(), h.toFloat()) else ground(canvas, light, dark, w.toFloat(), h.toFloat())
        if (moon) crescent(canvas, w.toFloat(), maxOf(minOf(w, h) / (if (title) TITLE_ON else CRESCENT_ON), CRESCENT_LEAST))
        if (title) canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint(Paint.DITHER_FLAG).apply {
            shader = LinearGradient(0f, h * .4f, 0f, h.toFloat(), Color.Transparent.toArgb(), Color.Black.copy(alpha = .45f).toArgb(),
                Shader.TileMode.CLAMP)
        })
        bitmap.prepareToDraw()
        return bitmap.asImageBitmap()
    }

    /** CSS's radial-gradient(120% 80% at 80% 0%, light, dark 72%). */
    private fun titleGround(canvas: Canvas, light: Color, dark: Color, w: Float, h: Float) {
        val gradient = RadialGradient(w * .8f, 0f, w * 1.2f, intArrayOf(light.toArgb(), dark.toArgb()), floatArrayOf(0f, .72f), Shader.TileMode.CLAMP)
        gradient.setLocalMatrix(Matrix().apply { setScale(1f, h * .8f / (w * 1.2f), w * .8f, 0f) })
        canvas.drawRect(0f, 0f, w, h, Paint(Paint.DITHER_FLAG).apply { shader = gradient })
    }

    /** CSS's radial-gradient(120% 90% at 70% 10%, light, dark). */
    fun ground(canvas: Canvas, light: Color, dark: Color, w: Float, h: Float) {
        val cx = w * .7f
        val cy = h * .1f
        val rx = w * 1.2f
        val ry = h * .9f
        val gradient = RadialGradient(cx, cy, rx, light.toArgb(), dark.toArgb(), Shader.TileMode.CLAMP)
        gradient.setLocalMatrix(Matrix().apply { setScale(1f, ry / rx, cx, cy) })
        canvas.drawRect(0f, 0f, w, h, Paint(Paint.DITHER_FLAG).apply { shader = gradient })
    }

    /**
     * brisa.py's crescent([s]): a disc hanging past the top right, white .2 where it does not meet itself moved down and
     * left (CSS's inset shadow with no blur), and round it, outside it alone, a breath of white (0 0 70px at .06).
     */
    private fun crescent(canvas: Canvas, w: Float, s: Float) {
        val r = DISC / 2 * s
        val x = w + PAST_X * s - r
        val y = r - PAST_Y * s
        val disc = Path().apply { addCircle(x, y, r, Path.Direction.CW) }
        val sigma = GLOW / 2 * s
        val far = r + GLOW_REACH.last() * sigma
        // A blurred edge's light falls from half of its own at the disc's edge to nothing (the normal curve's tail)
        val stops = floatArrayOf(0f) + GLOW_REACH.map { (r + it * sigma) / far }
        val lights = intArrayOf(glow(GLOW_LIGHT.first())) + GLOW_LIGHT.map(::glow)
        canvas.save()
        canvas.clipOutPath(disc)
        canvas.drawCircle(x, y, far, Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = RadialGradient(x, y, far, lights, stops, Shader.TileMode.CLAMP)
        })
        canvas.restore()
        val moved = Path().apply { addCircle(x + STEP_X * s, y + STEP_Y * s, r, Path.Direction.CW) }
        canvas.drawPath(Path().apply { op(disc, moved, Path.Op.DIFFERENCE) },
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LIGHT.toArgb() })
    }

    /** The glow's light at steps of its blur's sigma out from the disc's edge, as shares of its .06. */
    private val GLOW_REACH = listOf(0f, .5f, 1f, 1.5f, 2f, 2.5f)
    private val GLOW_LIGHT = listOf(.5f, .309f, .159f, .067f, .023f, 0f)
    private fun glow(share: Float): Int = Color.White.copy(alpha = .06f * share).toArgb()
}
