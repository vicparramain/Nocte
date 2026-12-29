package com.nocte.tv.ui.look

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isUnspecified
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Scale
import coil3.toBitmap
import com.nocte.tv.Tuning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * What lies under the screens, MainActivity's ([LocalFrost], its name kept from the days it was a blur): the screen's
 * artwork ([art], for what lies over it whole and for a page opening over it) and the artwork's colour ([tone], the
 * glass's breath of it while El color sigue a la imagen is on). Nothing is blurred since cristal honesto (the household,
 * 29 December 2026): the glass is the theme's tint over what really lies behind it ([Modifier.glass]), and the
 * Streamer's CPU no longer blurs each artwork that comes.
 *
 * Inicio has one, and each page over it its own ([over]): a page's artwork changes only its own, so Back finds the screen
 * under it as it was left. As the artwork crossfades, its colour goes with it, frame for frame ([follow]).
 */
@Stable
class Frost {
    /** The artwork's colour now, and the one before it while [mix] (how much of [now] shows) goes from 0 to 1. */
    internal var now by mutableStateOf<Color?>(null)
    internal var before by mutableStateOf<Color?>(null)
    private val own = Animatable(1f)

    /** The canvas's own crossfade while the colour follows it ([follow]), else the colour's own ([show]). */
    private var lead by mutableStateOf<(() -> Float)?>(null)

    /** How much of [now] shows over [before], 0 to 1: read where the glass draws, so it changes in the canvas's frame. */
    internal val mix: Float get() = lead?.invoke() ?: own.value

    /** The artwork itself, for what lies over it whole ([ArtUnder]) and the pages opening over it; null over the bare ground. */
    var art by mutableStateOf<ImageBitmap?>(null)
        private set

    /** Shows [next]'s colour (null: no artwork), crossfading from the last over [FADE_MS]; [picture] the artwork. */
    suspend fun show(next: Color?, picture: ImageBitmap?) {
        settle()
        art = picture
        if (next == now) return
        own.snapTo(0f)
        before = now
        now = next
        own.animateTo(1f, tween(FADE_MS))
        before = null
    }

    /**
     * Shows [next]'s colour in step with the canvas's own crossfade, [fade] (its new picture's alpha, 0 to 1); [settle] at
     * its end. Call it in the step that starts the canvas's fade, with the colour read.
     */
    fun follow(next: Color?, picture: ImageBitmap?, fade: () -> Float) {
        settle()
        art = picture
        if (next == now) return
        before = now
        now = next
        lead = fade
    }

    /** The crossfade is over (or cut short): [now] alone. */
    fun settle() {
        if (lead == null && before == null) return
        lead = null
        before = null
    }

    /** A page's own, starting from this one's: the page shows what lay under it until its own artwork comes. */
    fun over(): Frost = Frost().also {
        it.now = now
        it.art = art
    }

    /** [tone] and [picture] at once, without the crossfade (the PC's shots). */
    fun preset(tone: Color?, picture: ImageBitmap?) {
        now = tone
        art = picture
    }

    /** The colour the glass takes from the artwork (El color sigue a la imagen): [now]'s and [before]'s, as they mix. */
    internal fun tone(): Color? {
        val a = before
        val b = now ?: return a
        return if (a == null) b else lerp(a, b, mix.coerceIn(0f, 1f))
    }

    companion object {
        private const val FADE_MS = 300
        /** The few pixels a picture's colour is read from. */
        private const val TONE_W = 32
        private const val TONE_H = 18

        /** The colours read last, by picture: the carousel coming round again finds them read. */
        private val read = LruCache<String, Color>(32)

        /** [url]'s colour, from a few of its pixels in Coil's cache, or found read; null if there is no picture. */
        suspend fun of(context: PlatformContext, url: String): Color? {
            read.get(url)?.let { return it }
            val request = ImageRequest.Builder(context).data(url).size(TONE_W, TONE_H).scale(Scale.FILL)
                .allowHardware(false).build()
            val bitmap = (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap() ?: return null
            return withContext(Dispatchers.Default) { toneOf(bitmap)?.also { read.put(url, it) } }
        }

        /** A software picture's colour (a baked wash's, a cover's light); null for a hardware one. */
        suspend fun of(source: ImageBitmap): Color? = withContext(Dispatchers.Default) { toneOf(source.asAndroidBitmap()) }

        /** [source]'s mean colour, read from a few of its pixels; null for a hardware bitmap, whose pixels the CPU cannot read. */
        fun toneOf(source: Bitmap): Color? {
            if (source.config == Bitmap.Config.HARDWARE) return null
            val small = if (source.width <= 2 * TONE_W && source.height <= 2 * TONE_H) source
                else Bitmap.createScaledBitmap(source, TONE_W, TONE_H, true)
            val pixels = IntArray(small.width * small.height)
            small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
            var r = 0L
            var g = 0L
            var b = 0L
            for (c in pixels) {
                r += (c shr 16) and 255
                g += (c shr 8) and 255
                b += c and 255
            }
            val n = pixels.size * 255f
            return Color(r / n, g / n, b / n)
        }
    }
}

/** The screen's artwork and its colour (MainActivity, the PC's shots); none, and the glass is the theme's tint alone. */
val LocalFrost = staticCompositionLocalOf<Frost?> { null }

/**
 * Nocte's one glass (cristal honesto, the household, 29 December 2026: «que toda use el mismo tipo de cristal», Panel
 * rápido's, «precioso con el contenido de fondo tal cual»): the theme's translucent tint ([Look.glass]) over what really
 * lies behind the piece, its light from above, its fine lines and its grain ([glassFinish]); while El color sigue a la
 * imagen is on, a breath of the artwork's hue, never its light ([followedTint]). No blur, so never a picture of what isn't
 * there: the same over the artwork, over rows passing and over playing video. Every panel, sheet, pill, menu and the open
 * rail is this one, and a still moment dims the screen behind it evenly as well ([stillDim]). Its words read over a white
 * page (GlassTest). [radius] its corners, Nocte's 12 if not said; [pane] the rail's, which draws its own finish ([Pane.RAIL]);
 * [shown] fades it, read where it draws; [morph], the piece's focus, rounds its corners a little more as it comes
 * ([morphed]).
 */
fun Modifier.glass(radius: Dp = Dp.Unspecified, pane: Pane = Pane.SHEET, shown: () -> Float = WHOLE,
                   morph: () -> Float = STILL): Modifier =
    composed {
        val look = LocalLook.current
        val frost = LocalFrost.current
        drawBehind {
            val alpha = shown()
            if (alpha <= .01f) return@drawBehind
            val base = if (radius.isUnspecified) GLASS_RADIUS.dp.toPx() else radius.toPx()
            val p = morph()
            val corner = if (p <= 0f) base else (base + FOCUS_MORPH.dp.toPx() * p).roundToInt().toFloat()
            drawRoundRect(followed(look.glass, frost), cornerRadius = CornerRadius(corner), alpha = alpha)
            glassFinish(corner, pane, alpha)
        }
    }

private val WHOLE = { 1f }
private val STILL = { 0f }

/** Nocte's corners: a button's, a panel's row, the menu's; the large panels take more. */
const val GLASS_RADIUS = 12

/** The glass's tint with the artwork's breath while El color sigue a la imagen is on ([followedTint]). */
private fun followed(tint: Color, frost: Frost?): Color = if (Looks.follows) followedTint(tint, frost?.tone()) else tint

/**
 * [tint] with a breath of [tone]'s hue at the glass's own light, never the picture's: [tone] taken to [FOLLOW_LIGHT] at
 * its brightest channel, then [FOLLOW] of the way, so the glass stays as dark over a pale sky as over the night and its
 * words read over a white page (GlassTest).
 */
internal fun followedTint(tint: Color, tone: Color?): Color {
    tone ?: return tint
    val most = maxOf(tone.red, tone.green, tone.blue)
    if (most <= 1e-3f) return tint
    val k = FOLLOW_LIGHT / most
    return lerp(tint, Color(tone.red * k, tone.green * k, tone.blue * k, tint.alpha), FOLLOW)
}

/** How much of the artwork's hue the glass takes, and the light that hue is taken to. */
private const val FOLLOW = .3f
private const val FOLLOW_LIGHT = .14f

/**
 * A still moment (whatever opens over a screen and waits there: a card's menu, a dialog, a confirmation, Ordenar's and
 * Género's lists, the open rail, En directo's groups, Panel rápido): the screen behind dimmed evenly, as [shown] has it,
 * under the moment's glass (Panel rápido's, the household's choice, 29 December 2026). The same over the video.
 */
fun Modifier.stillDim(shown: () -> Float = WHOLE): Modifier = drawBehind {
    val a = shown()
    if (a > .01f) drawRect(STILL_DIM, alpha = a)
}

/** How a still moment dims the screen behind it: evenly, as Panel rápido does (its words read over a white page: GlassTest). */
val STILL_DIM = Color(0x8C000000)

/** What a still moment holds ([stillDim]): its glass the theme's tint alone, the artwork's breath left to the screen under it. */
@Composable
fun StillMoment(content: @Composable () -> Unit) = CompositionLocalProvider(LocalFrost provides null, content = content)

/**
 * The last artwork full screen, dimmed by [dim], under what lies over it whole (a grid, Mi lista, a person without a
 * title); nothing over the bare ground (a fresh install, before any picture). The dim is the picture's own colour filter,
 * one full-screen layer where a black one over it was two; the bench's "dimfilter" off draws the two, to measure.
 */
@Composable
fun ArtUnder(dim: Float = .45f) {
    val art = LocalFrost.current?.art ?: return
    if (!Tuning.on("dimfilter")) {
        Image(art, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Spacer(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
        return
    }
    val darker = remember(dim) {
        val keep = (1f - dim).coerceIn(0f, 1f)
        if (keep >= 1f) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(keep, keep, keep, 1f) })
    }
    Image(art, contentDescription = null, contentScale = ContentScale.Crop, colorFilter = darker, modifier = Modifier.fillMaxSize())
}
