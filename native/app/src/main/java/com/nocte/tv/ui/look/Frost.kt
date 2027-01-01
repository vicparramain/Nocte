package com.nocte.tv.ui.look

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.modifier.ModifierLocalMap
import androidx.compose.ui.modifier.ModifierLocalModifierNode
import androidx.compose.ui.modifier.modifierLocalMapOf
import androidx.compose.ui.modifier.modifierLocalOf
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

    /** The artwork itself, for the page opening over it ([artOf]); null over the bare ground. */
    private var art by mutableStateOf<ImageBitmap?>(null)
    /** The address of the picture [art] is. */
    private var address: String? = null

    /**
     * The artwork under a page as it opens, where it is the page's own ([url]): it stands there whole from the first
     * frame. Another title's is never shown as this one's (the TV, 31 December 2026: a film opened from Películas came with the
     * artwork Inicio had told last, half a second before its own).
     */
    fun artOf(url: String?): ImageBitmap? = art.takeIf { url != null && url == address }

    /** Shows [next]'s colour (null: no artwork), crossfading from the last over [FADE_MS]; [picture] the artwork. */
    suspend fun show(next: Color?, picture: ImageBitmap?) {
        settle()
        art = picture
        address = null
        if (next != null) Brisa.art = next
        if (next == now) return
        own.snapTo(0f)
        before = now
        now = next
        own.animateTo(1f, tween(FADE_MS))
        before = null
    }

    /**
     * Shows [next]'s colour in step with the canvas's own crossfade, [fade] (its new picture's alpha, 0 to 1); [settle] at
     * its end. Call it in the step that starts the canvas's fade, with the colour read. [url]: whose the picture is.
     */
    fun follow(next: Color?, picture: ImageBitmap?, url: String? = null, fade: () -> Float) {
        settle()
        art = picture
        address = url
        if (next != null) Brisa.art = next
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
        it.address = address
    }

    /** [tone] and [picture] at once, without the crossfade (the PC's shots). */
    fun preset(tone: Color?, picture: ImageBitmap?) {
        now = tone
        art = picture
        if (tone != null) Brisa.art = tone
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
 * A Brisa surface under what the piece holds (its name, [glass], kept from the one glass it replaced on 29 December 2026):
 * solid, never a tint of what lies behind it. A piece (a button, a chip, a field, a key, a card's ground, a hint) is
 * [Look.surface] resting on its contact ([Lift.E1]); a floating surface (a sheet, a panel, a dialog, a menu, a note, the
 * open rail: corners of [FLOAT_RADIUS] or more, or none) is [Look.panel] over the floating level's shadow ([Lift.E3]).
 * Both take Brisa's light along the top and a rim all round ([rim]). [radius] its corners, Nocte's 12 if not said;
 * [shown] fades it, read where it draws; [morph] is kept for the callers (Brisa's corners never change with the focus).
 *
 * Inside another surface (any glass above it in the layout: a panel's button, a dialog's field), a piece to be seen at
 * rest ([seen]: an action, a tile, a field) is the same piece on it; any other ([seen] false: a list's row, a hint, a
 * sentence) lies flat on the surface, its words alone. Either way its focus is the kit's ([cinemaGlass], [cinemaSurface]).
 */
fun Modifier.glass(radius: Dp = Dp.Unspecified, shown: () -> Float = WHOLE, morph: () -> Float = STILL,
                   seen: Boolean = true, lifted: Boolean = true): Modifier = this then GlassElement(radius, shown, morph, seen, lifted)

/** Whether a piece lies inside a surface: every surface tells what lies inside it ([Modifier.glass]). */
private val OnGlass = modifierLocalOf { false }

private data class GlassElement(val radius: Dp, val shown: () -> Float, val morph: () -> Float, val seen: Boolean,
                                val lifted: Boolean) :
    ModifierNodeElement<GlassNode>() {
    override fun create() = GlassNode(radius, shown, morph, seen, lifted)

    override fun update(node: GlassNode) {
        node.radius = radius
        node.shown = shown
        node.morph = morph
        node.seen = seen
        node.lifted = lifted
        node.invalidateDraw()
    }
}

/**
 * The surface's drawing ([Modifier.glass]) under what the piece holds. The look and the fade are read where it draws: a
 * change draws it again and composes nothing.
 */
private class GlassNode(var radius: Dp, var shown: () -> Float, var morph: () -> Float, var seen: Boolean,
                        var lifted: Boolean) : Modifier.Node(),
    DrawModifierNode, ModifierLocalModifierNode {
    override val providedValues: ModifierLocalMap = modifierLocalMapOf(OnGlass to true)

    /** Another surface lies above it in the layout: read once, as it comes. */
    private var inside = false

    override fun onAttach() {
        inside = OnGlass.current
    }

    override fun ContentDrawScope.draw() {
        val alpha = shown()
        if (alpha > .01f && (seen || !inside)) {
            val look = Brisa.look
            val floating = !radius.isUnspecified && (radius.value == 0f || radius.value >= FLOAT_RADIUS)
            val corner = if (radius.isUnspecified) GLASS_RADIUS.dp.toPx() else radius.toPx()
            if (floating) surface(look.panel, corner, Lift.E3.takeIf { lifted }, alpha)
            else surface(look.surface, corner, Lift.E1, alpha)
        }
        drawContent()
    }
}

/** The corners from which a surface floats ([Modifier.glass]): a sheet's, a panel's, a dialog's. */
const val FLOAT_RADIUS = 18f

private val WHOLE = { 1f }
private val STILL = { 0f }

/** Nocte's corners: a button's, a panel's row, the menu's; the large panels take more. */
const val GLASS_RADIUS = 12

/**
 * A still moment (whatever opens over a screen and waits there: a card's menu, a dialog, a confirmation, Ordenar's and
 * Género's lists, En directo's groups, Panel rápido): the screen behind dimmed evenly, as [shown] has it,
 * under the moment's glass (Panel rápido's, the household's choice, 29 December 2026). The same over the video.
 */
fun Modifier.stillDim(shown: () -> Float = WHOLE): Modifier = drawBehind {
    val a = shown()
    if (a > .01f) drawRect(STILL_DIM, alpha = a)
}

/**
 * How a still moment dims the screen behind it: evenly, Brisa's scrim (a near black at 60 % over Noche, a slate at 36 %
 * over Día); the moment's surface is solid, so its words never depend on it.
 */
val STILL_DIM: Color get() = if (Brisa.look.light) Color(0x5C141A22) else Color(0x99030406)

/** What a still moment holds ([stillDim]): its glass the theme's tint alone, the artwork's breath left to the screen under it. */
@Composable
fun StillMoment(content: @Composable () -> Unit) = CompositionLocalProvider(LocalFrost provides null, content = content)
