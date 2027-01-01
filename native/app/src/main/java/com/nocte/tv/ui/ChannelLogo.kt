package com.nocte.tv.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.transformations
import coil3.size.Precision
import coil3.size.Scale
import coil3.size.Size
import coil3.transform.Transformation
import com.nocte.tv.Tuning
import com.nocte.tv.live.Channel
import com.nocte.tv.live.LogoGround
import com.nocte.tv.live.LogoMeasure
import com.nocte.tv.live.LogoPlate
import com.nocte.tv.live.Origin
import com.nocte.tv.ui.look.ChannelPlate
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.PlateGround
import com.nocte.tv.ui.look.PlateTone
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * A channel on the kit's plate ([ChannelPlate], Brisa's boards 19 and 24), [width] x [height] with [radius] corners, the
 * one thing a channel is wherever it shows: beside its row in the guide, in a list, on its card and in the page's window.
 * - **Its logo**, once the daily pass has measured it (docs/live-tv.md §7), large in the middle of the plate ([FaceFit]) on
 *   the ground it reads on: the night's slate for a white or bright one, most of them; paper for one the night would
 *   swallow (a black or navy disc); the colour of its own border for one that comes as an opaque picture, drawn whole. The
 *   same in Noche and Día.
 * - **Its name** on a tone of its own where it has no logo, or where the logo cannot be had. Nocte's own channels (Tu
 *   biblioteca) say their name.
 * - **Never from the network** as a screen opens: the pass fetched the logo into Coil's disk cache, and the plate reads it
 *   there alone; one that is not there (the cache emptied since) waits for the next pass to fetch it again.
 *
 * [room], the height the logo stands in from the plate's top, where the plate's foot is taken; [badge], its app's icon in
 * the top right corner, which the logo keeps clear of; [number], the channel's, at the plate's top left (its card's). [bare]: with
 * no plate, straight on a head's art ([headTone]), its ink turned where it was made for the other variant's ground ([LogoInk]).
 */
@Composable
internal fun ChannelOnPlate(channel: Channel, width: Int, height: Int, modifier: Modifier = Modifier, radius: Int = 0,
                            room: Int = height, badge: Boolean = false, number: Int? = null, bare: Boolean = false) {
    val logo = logoOf(channel)
    val plate = channel.plate
    var missing by remember(logo) { mutableStateOf(false) }
    val drawn: (@Composable BoxScope.() -> Unit)? = if (logo == null || plate == null || missing) null else ({
        PlateLogo(logo, plate, width, height, room, badge, channel.name, bare) { missing = true }
    })
    ChannelPlate(shortName(channel), channel.short, channel.tone, width, height, modifier, radius, groundOf(plate), ownOf(plate),
        number, bare, drawn)
}

/** The tone a channel's plate is in: what the page round it takes its light from. */
internal fun plateTone(channel: Channel): PlateTone =
    PlateTone.of(channel.tone, groundOf(channel.plate), ownOf(channel.plate), named = logoOf(channel) == null || channel.plate == null)

/**
 * The tone of a head's art that a channel's sign stands on with no plate round it: its name's own, a picture's own colour where
 * it is a dark one, else the night's slate; never paper, a white sheet in the middle of the night (the household, 30 December
 * 2026: «se ve enmarcado y horrible»). In Día ([day]) the other way round: a light one, else paper; never a dark cloud.
 */
internal fun headTone(channel: Channel, day: Boolean): PlateTone =
    plateTone(channel).let { if (it.bright == day) it else if (day) PlateTone.PAPER else PlateTone.SLATE }

/** A channel's own logo, where it has one to draw. */
private fun logoOf(channel: Channel): String? = channel.logo?.takeIf { channel.origin != Origin.LIBRARY && Tuning.on("pictures") }

/** What a measured logo stands on in its plate; the night's slate for a channel with none. */
internal fun groundOf(plate: LogoPlate?): PlateGround = when (plate?.ground) {
    LogoGround.PAPER -> PlateGround.PAPER
    LogoGround.FILL -> PlateGround.OWN
    else -> PlateGround.NIGHT
}

/** The colour of its own a logo comes in, where it comes as a picture. */
private fun ownOf(plate: LogoPlate?): Color = if (plate?.ground == LogoGround.FILL) Color(plate.fill) else Color.Unspecified

/** A plate's logo at its place ([FaceFit]), its margins cut away ([LogoTrim]); [onMissing] where Coil's cache lacks it. */
@Composable
private fun BoxScope.PlateLogo(logo: String, plate: LogoPlate, width: Int, height: Int, room: Int, badge: Boolean, name: String,
                               bare: Boolean, onMissing: () -> Unit) {
    val place = remember(plate, width, height, room, badge) {
        FaceFit.place(plate, width.toFloat(), height.toFloat(), room.toFloat(), badge)
    }
    val density = LocalDensity.current.density
    val context = LocalPlatformContext.current
    val day = LocalLook.current.light
    val request = remember(logo, plate, place, density, bare, day) {
        val (w, h) = LogoFit.request(plate, place, density)
        // Its pixels cut to the ink as they are decoded, from the disk cache alone (the pass fetched it there)
        ImageRequest.Builder(context).data(logo).size(w, h).scale(Scale.FIT).precision(Precision.INEXACT)
            .allowHardware(false).networkCachePolicy(CachePolicy.DISABLED)
            .transformations(listOfNotNull(LogoTrim(plate), if (bare) LogoInk.of(plate, day) else null)).build()
    }
    AsyncImage(model = request, contentDescription = name, contentScale = ContentScale.Fit,
        modifier = Modifier.align(Alignment.TopStart).offset(place.x.dp, place.y.dp).size(place.width.dp, place.height.dp),
        onError = { onMissing() })
}

/**
 * Where a channel's logo sits on its plate ([ChannelOnPlate]), in the plate's own pixels: its subject, large and clear (the
 * household, 29 December 2026: «se ven muy pequeños»), in the middle of its room. Pure, so the computer's tests run it.
 *
 * - **A row's plate** (up to [ROW] high: the guide's at its three sizes, a list's, a mark): the logo fills what the plate
 *   gives, [ROW_TALL] of its height or [ROW_WIDE] of its width, whichever comes first; its own picture ([LogoGround.FILL]),
 *   whose margins are its own, as high as the plate, which goes on in its colour.
 * - **A card's and the window's**: every logo of the same area whatever its shape (a square one [SUBJECT] of the plate's
 *   height), never wider than [WIDE] of the plate nor taller than [TALL] of its room; on one lower than a picture (the page's
 *   window) larger with it. Its own picture whole, [WHOLE] of the room's height, the plate in its colour, from edge to edge
 *   where it is the plate's own shape. An app channel's icon ([badge]) in the top right corner: a logo beside it keeps
 *   [CLEAR] of the plate's height from it, as wide as that leaves it each side.
 */
internal object FaceFit {
    /** A row's plate at most this high, and how much of its height and width its logo fills. */
    const val ROW = 90f
    const val ROW_TALL = 0.78f
    const val ROW_WIDE = 0.82f
    const val SUBJECT = 0.58f
    const val TALL = 0.66f
    const val WIDE = 0.76f
    /** Its own picture's height, a part of the room's, and its width at most, of the plate's; so near the plate's shape, all of it. */
    const val WHOLE = 0.84f
    const val WHOLE_WIDE = 0.9f
    const val ALIKE = 0.12f
    /** An app channel's icon: its side and how far in from the card's top and right edges, parts of the card's height. */
    const val BADGE = 0.22f
    const val BADGE_INSET = 0.07f
    /** Between a logo and the app's icon, at least: a part of the card's height. */
    const val CLEAR = 0.08f

    /** Ink shapes beyond these are taken as these: a hair's width, a line's height. */
    private const val NARROWEST = 0.1f
    private const val WIDEST = 10f

    /** A picture's shape, how much lower than it a plate is before its logo grows, and how far it goes with it. */
    private const val PICTURE = 16f / 9f
    private const val LOW = 1.02f
    private const val LOWER = .75f

    /** [plate]'s logo on a plate [width] x [height], in the middle of the [room] from its top, an app's icon beside it or not. */
    fun place(plate: LogoPlate, width: Float, height: Float, room: Float = height, badge: Boolean = false): LogoFit.Place {
        if (height <= ROW) return inRow(plate, width, height)
        // Beside an app's icon, the logo keeps clear of it each side, so it stays in the middle
        val widest = if (badge) min(width * WIDE, width - 2 * height * (BADGE_INSET + BADGE + CLEAR)) else width * WIDE
        if (plate.ground == LogoGround.FILL) {
            val aspect = plate.aspect.coerceIn(NARROWEST, WIDEST)
            if (!badge && room == height && abs(aspect * height / width - 1f) < ALIKE) return LogoFit.Place(0f, 0f, width, height)
            var h = room * WHOLE
            var w = h * aspect
            val most = if (badge) min(width * WHOLE_WIDE, widest) else width * WHOLE_WIDE
            if (w > most) {
                w = most
                h = w / aspect
            }
            return LogoFit.Place((width - w) / 2f, (room - h) / 2f, w, h)
        }
        val aspect = plate.inkAspect.coerceIn(NARROWEST, WIDEST)
        val low = width / height / PICTURE
        val side = height * SUBJECT * if (low > LOW) low.pow(LOWER) else 1f
        var w = side * sqrt(aspect)
        var h = side / sqrt(aspect)
        if (h > room * TALL) {
            h = room * TALL
            w = h * aspect
        }
        if (w > widest) {
            w = widest
            h = w / aspect
        }
        return LogoFit.Place((width - w) / 2f, (room - h) / 2f, w, h)
    }

    /** [plate]'s logo on a row's plate [width] x [height]. */
    private fun inRow(plate: LogoPlate, width: Float, height: Float): LogoFit.Place {
        val whole = plate.ground == LogoGround.FILL
        val aspect = (if (whole) plate.aspect else plate.inkAspect).coerceIn(NARROWEST, WIDEST)
        if (whole && abs(aspect * height / width - 1f) < ALIKE) return LogoFit.Place(0f, 0f, width, height)
        val most = width * if (whole) 1f else ROW_WIDE
        val h = minOf(height * if (whole) 1f else ROW_TALL, most / aspect)
        val w = h * aspect
        return LogoFit.Place((width - w) / 2f, (height - h) / 2f, w, h)
    }

    /** An app channel's icon on a card [width] x [height]: in its top right corner. */
    fun badge(width: Float, height: Float): LogoFit.Place {
        val side = height * BADGE
        val inset = height * BADGE_INSET
        return LogoFit.Place(width - inset - side, inset, side, side)
    }
}

/** What a plate asks of Coil for its logo, and what of the picture it keeps. Pure, so the computer's tests run it. */
internal object LogoFit {
    /** An app's icon's corners, a part of its side: an app's rounded square. */
    const val ROUND = 0.28f

    /** A picture is asked for at most this many times its ink's size, its margins included. */
    private const val MOST = 8f
    /** The least of the picture its ink is taken to cover, across and down. */
    private const val LEAST_INK = 0.02f

    /** A logo's place on its plate: its top left corner and its size. */
    data class Place(val x: Float, val y: Float, val width: Float, val height: Float)

    /**
     * The size to ask the whole picture at, in pixels, for its ink to come at [place]'s size or more, [scale] pixels to each
     * of the place's own: the margins the picture has round its ink added back, at most [MOST] times the ink's size.
     */
    fun request(plate: LogoPlate, place: Place, scale: Float): Pair<Int, Int> {
        val width = place.width * scale
        val height = place.height * scale
        val inkWidth = (plate.right - plate.left).coerceAtLeast(LEAST_INK)
        val inkHeight = (plate.bottom - plate.top).coerceAtLeast(LEAST_INK)
        return ceil(min(width / inkWidth, width * MOST)).toInt().coerceAtLeast(1) to
            ceil(min(height / inkHeight, height * MOST)).toInt().coerceAtLeast(1)
    }

    /**
     * The pixels of a [width] x [height] picture that [plate]'s ink takes: x, y, width, height. A measured pixel more each
     * way (the measure saw the picture [LogoMeasure.SIZE] across, a soft edge may reach past its box), within the picture,
     * and one pixel at the least.
     */
    fun crop(plate: LogoPlate, width: Int, height: Int): IntArray {
        if (plate.ground == LogoGround.FILL) return intArrayOf(0, 0, width, height)
        val pad = 1f / LogoMeasure.SIZE
        val left = floor((plate.left - pad) * width).toInt().coerceIn(0, width - 1)
        val top = floor((plate.top - pad) * height).toInt().coerceIn(0, height - 1)
        val right = ceil((plate.right + pad) * width).toInt().coerceIn(left + 1, width)
        val bottom = ceil((plate.bottom + pad) * height).toInt().coerceIn(top + 1, height)
        return intArrayOf(left, top, right - left, bottom - top)
    }
}

/**
 * Coil's step that cuts a logo to its ink ([LogoFit.crop]) as it is decoded, the margins its picture comes with left out
 * (Rakuten's white logos in the middle of a 1920 x 1080 picture); kept in Coil's memory as any picture, by its box.
 */
internal class LogoTrim(private val plate: LogoPlate) : Transformation() {
    override val cacheKey: String = "nocte.logo.${plate.ground}.${plate.left},${plate.top},${plate.right},${plate.bottom}"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val (x, y, width, height) = LogoFit.crop(plate, input.width, input.height)
        if (x == 0 && y == 0 && width == input.width && height == input.height) return input
        return Bitmap.createBitmap(input, x, y, width, height)
    }

    override fun equals(other: Any?): Boolean = other is LogoTrim && other.cacheKey == cacheKey

    override fun hashCode(): Int = cacheKey.hashCode()
}

/**
 * Coil's step that turns a logo made for paper into its night's own, where it stands with no plate round it: its lightness the
 * other way round, each colour's hue kept (a black disc with a white letter, white with a dark one; a red stays red). One that
 * comes as a picture on a light colour of its own ([fill]) loses that colour first. In Día ([day]) the same for one made for the
 * dark, where enough of it is white ([pale]): one in colours of its own reads on paper as it is.
 */
internal class LogoInk(private val fill: Int?, private val day: Boolean = false) : Transformation() {
    override val cacheKey: String = "nocte.ink.${fill ?: "paper"}${if (day) ".day" else ""}"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val pixels = IntArray(input.width * input.height)
        input.getPixels(pixels, 0, input.width, 0, 0, input.width, input.height)
        if (fill != null) for (i in pixels.indices) pixels[i] = lifted(pixels[i], fill)
        if (!day || pale(pixels)) for (i in pixels.indices) pixels[i] = turned(pixels[i])
        return Bitmap.createBitmap(pixels, input.width, input.height, Bitmap.Config.ARGB_8888)
    }

    override fun equals(other: Any?): Boolean = other is LogoInk && other.cacheKey == cacheKey

    override fun hashCode(): Int = cacheKey.hashCode()

    companion object {
        /** A pixel this light and with this little colour is white, and a logo with this part of its ink white is [pale]. */
        private const val WHITE = 190
        private const val GREY = 40
        private const val PALE = .25f

        /** The step [plate]'s logo needs; none where the head's ground is its own already, or its own colour goes on round it. */
        fun of(plate: LogoPlate, day: Boolean = false): LogoInk? = when (plate.ground) {
            LogoGround.PAPER -> if (day) null else LogoInk(null)
            LogoGround.FILL -> if (PlateTone(Color(plate.fill), Color(plate.fill)).bright == day) null else LogoInk(plate.fill, day)
            else -> if (day) LogoInk(null, day) else null
        }

        /** Enough of a logo's ink is white for paper to lose it. */
        fun pale(pixels: IntArray): Boolean {
            var ink = 0L
            var white = 0L
            for (argb in pixels) {
                val alpha = argb ushr 24
                if (alpha == 0) continue
                ink += alpha
                val rgb = channels(argb)
                if (rgb.min() >= WHITE && rgb.max() - rgb.min() <= GREY) white += alpha
            }
            return white > ink * PALE
        }

        private fun channels(argb: Int) = intArrayOf(argb shr 16 and 255, argb shr 8 and 255, argb and 255)

        /** [argb] as light as it was dark, its hue and its colour's strength the same. */
        fun turned(argb: Int): Int {
            val rgb = channels(argb)
            val by = 255 - rgb.max() - rgb.min()
            return (argb and 0xFF000000.toInt()) or (rgb[0] + by shl 16) or (rgb[1] + by shl 8) or (rgb[2] + by)
        }

        /** [argb] as it was before it was laid on [fill]: as much of it as differs from it. */
        fun lifted(argb: Int, fill: Int): Int {
            val rgb = channels(argb)
            val under = channels(fill)
            var much = 0f
            for (i in 0..2) {
                val d = rgb[i] - under[i]
                if (d != 0) much = maxOf(much, if (d > 0) d / (255f - under[i]) else -d / under[i].toFloat())
            }
            if (much < .02f) return 0
            fun of(i: Int) = ((rgb[i] - under[i]) / much + under[i]).roundToInt().coerceIn(0, 255)
            val alpha = ((argb ushr 24) * much).roundToInt().coerceIn(0, 255)
            return (alpha shl 24) or (of(0) shl 16) or (of(1) shl 8) or of(2)
        }
    }
}
