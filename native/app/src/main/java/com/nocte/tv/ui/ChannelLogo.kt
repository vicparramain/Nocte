package com.nocte.tv.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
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
import com.nocte.tv.live.LogoGround
import com.nocte.tv.live.LogoMeasure
import com.nocte.tv.live.LogoPlate
import com.nocte.tv.ui.look.Look
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sqrt

/**
 * A channel's own logo on its mark (docs/live-tv.md §7; the household, 29 December 2026: «Apenas ningún canal lleva logo»),
 * as the daily pass measured it ([plate]): every channel's of one family on the dark, whatever each source gives.
 * - **Its ground**: the night's ([Look.Live.logoGround]) for a white or bright logo, most of them; a light tile for one the
 *   night would swallow (a black or navy disc: [LogoGround.PAPER]); the colour of its own border for a logo that comes as
 *   an opaque picture, drawn whole from edge to edge ([LogoGround.FILL]: Samsung's squares).
 * - **Its size** ([LogoFit]): the margins each picture comes with cut away ([LogoTrim]), every logo covers the same share
 *   of the mark whatever its shape, so a wide word and a disc weigh alike, and none comes near the mark's edges.
 * - **An app's channel** ([badge], its app's icon): the icon small in the mark's bottom right corner, ringed by the ground,
 *   since OK opens that app; the logo rises above it where they would meet.
 * - **Never from the network** as a screen opens: the pass fetched the logo into Coil's disk cache, and the mark reads it
 *   there alone. One that is not there (the cache emptied since) draws [missing], the channel's monogram or its app's
 *   icon, until the next pass fetches it again.
 * [side] is the mark's, in dp; the caller clips its shape. [name], what a reader says of it.
 */
@Composable
internal fun ChannelLogo(logo: String, plate: LogoPlate, side: Int, modifier: Modifier = Modifier, name: String? = null,
                         badge: ImageBitmap? = null, missing: @Composable () -> Unit) {
    var failed by remember(logo) { mutableStateOf(false) }
    Box(modifier.size(side.dp)) {
        if (failed) missing() else LogoOnGround(logo, plate, side, name, badge) { failed = true }
    }
}

/** The logo on its plate's ground at its place, the app's icon in the corner; [onMissing] where Coil's cache lacks it. */
@Composable
private fun LogoOnGround(logo: String, plate: LogoPlate, side: Int, name: String?, badge: ImageBitmap?, onMissing: () -> Unit) {
    val ground = logoGround(plate)
    val place = remember(plate, badge != null) { LogoFit.place(plate, badge != null) }
    val density = LocalDensity.current.density
    val context = LocalPlatformContext.current
    val request = remember(logo, plate, place, side, density) {
        val (width, height) = LogoFit.request(plate, place, side * density)
        // Its pixels cut to the ink as they are decoded, from the disk cache alone (the pass fetched it there)
        ImageRequest.Builder(context).data(logo).size(width, height).scale(Scale.FIT).precision(Precision.INEXACT)
            .allowHardware(false).networkCachePolicy(CachePolicy.DISABLED).transformations(LogoTrim(plate)).build()
    }
    Spacer(Modifier.fillMaxSize().drawBehind { drawRect(ground) })
    AsyncImage(model = request, contentDescription = name, contentScale = ContentScale.Fit,
        modifier = Modifier.offset((place.x * side).dp, (place.y * side).dp).size((place.width * side).dp, (place.height * side).dp),
        onError = { onMissing() })
    if (badge != null) LogoBadge(badge, side, ground)
}

/** The ground a logo's plate gives its mark. */
internal fun logoGround(plate: LogoPlate): Color = when (plate.ground) {
    LogoGround.NIGHT -> Look.Live.logoGround
    // The light tile the measure weighed each outline against (LogoMeasure.PAPER): drawn as measured
    LogoGround.PAPER -> Look.Live.logoPaper
    LogoGround.FILL -> Color(plate.fill)
}

/** An app's icon in its channel's mark ([ChannelLogo]): small in the bottom right corner, in a ring of the mark's ground. */
@Composable
private fun LogoBadge(icon: ImageBitmap, side: Int, ground: Color) {
    val ring = (LogoFit.BADGE + 2 * LogoFit.RING) * side
    val at = LogoFit.CLEAR * side
    val inner = LogoFit.BADGE * side
    val ringShape = remember(ring) { RoundedCornerShape((ring * LogoFit.ROUND).dp) }
    val shape = remember(inner) { RoundedCornerShape((inner * LogoFit.ROUND).dp) }
    Box(Modifier.offset(at.dp, at.dp).size(ring.dp).clip(ringShape).drawBehind { drawRect(ground) },
        contentAlignment = Alignment.Center) {
        Image(icon, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(inner.dp).clip(shape))
    }
}

/**
 * Where a channel's logo sits on its mark, and what [ChannelLogo] asks of Coil for it, in parts of the mark's side. Pure,
 * so the computer's tests run it.
 */
internal object LogoFit {
    /** The margin round the logo's room. */
    const val INSET = 0.12f
    /** The share of its room a logo's ink covers, whatever its shape: a disc and a wide word weigh alike. */
    const val AREA = 0.5f
    /** The most of its room's height a logo takes. */
    const val TALL = 0.8f
    /** An app's icon in the corner: its side, how far in from the mark's edges, and the ring of ground round it. */
    const val BADGE = 0.32f
    const val BADGE_INSET = 0.05f
    const val RING = 0.03f
    /** The icon's corners, and its ring's, a part of their side: an app's rounded square. */
    const val ROUND = 0.28f
    /** Where the icon begins, across and down; its ring begins [RING] before, which a logo stays clear of. */
    const val BADGE_AT = 1f - BADGE_INSET - BADGE
    const val CLEAR = BADGE_AT - RING

    /** Ink shapes beyond these are taken as these: a hair's width, a line's height. */
    private const val NARROWEST = 0.1f
    private const val WIDEST = 10f
    /** A picture is asked for at most this many times its ink's size, its margins included. */
    private const val MOST = 8f
    /** The least of the picture its ink is taken to cover, across and down. */
    private const val LEAST_INK = 0.02f

    /** A logo's place on its mark: its top left corner and its size. */
    data class Place(val x: Float, val y: Float, val width: Float, val height: Float)

    /**
     * Where [plate]'s logo goes, with an app's icon in the corner or not ([badge]). Its own picture ([LogoGround.FILL]):
     * whole, from edge to edge. Else its ink, of the same area whatever its shape, in the middle of the room the margins
     * leave, never wider than it nor taller than [TALL] of it; with the icon, where they would meet, the logo rises above
     * the icon's ring, across the middle still, and is made smaller where the room above it is short.
     */
    fun place(plate: LogoPlate, badge: Boolean): Place {
        if (plate.ground == LogoGround.FILL) {
            val aspect = plate.aspect
            return if (aspect >= 1f) Place(0f, (1f - 1f / aspect) / 2f, 1f, 1f / aspect)
            else Place((1f - aspect) / 2f, 0f, aspect, 1f)
        }
        val room = 1f - 2 * INSET
        val aspect = plate.inkAspect.coerceIn(NARROWEST, WIDEST)
        var width = room * sqrt(AREA * aspect)
        var height = width / aspect
        if (width > room) {
            width = room
            height = room / aspect
        }
        if (height > room * TALL) {
            height = room * TALL
            width = height * aspect
        }
        var x = (1f - width) / 2f
        var y = (1f - height) / 2f
        if (badge && x + width > CLEAR && y + height > CLEAR) {
            y = CLEAR - height
            if (y < INSET) {
                height = CLEAR - INSET
                width = height * aspect
                x = (1f - width) / 2f
                y = INSET
            }
        }
        return Place(x, y, width, height)
    }

    /**
     * The size to ask the whole picture at, in pixels, for its ink to come at [place]'s size or more on a mark [side]
     * pixels across: the margins the picture has round its ink added back, at most [MOST] times the ink's size.
     */
    fun request(plate: LogoPlate, place: Place, side: Float): Pair<Int, Int> {
        val width = place.width * side
        val height = place.height * side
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
