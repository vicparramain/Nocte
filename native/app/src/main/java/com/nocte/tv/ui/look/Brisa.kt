package com.nocte.tv.ui.look

import androidx.compose.ui.Alignment
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.Crossfade
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.layout.Spacer
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/*
 * Brisa, Nocte's own language (the household's choice, 29 December 2026: their reinterpretation of Breeze and Plasma
 * Bigscreen, «enmarcada», Cielo): solid grounds and surfaces in two variants, Noche and Día, an accent for the focus, and
 * the artwork placed in a window rather than under everything. native/docs/look.md holds its rules; this file its palette
 * for what draws without a composition at hand, its surfaces, its focus, its ground and its window.
 */

/** The look on the screen for what draws without a composition at hand: the kit's focus, its words' styles. */
object Brisa {
    /**
     * Set by [Board] as the look changes, the one look on the screen; a state, so what reads it as it draws (a piece's
     * surface, the focus's ring) draws again when it changes.
     */
    var look by mutableStateOf(Look())
        private set

    /**
     * The artwork's colour on show (a [Frost]'s, as its picture comes), for Sigue a la imagen: read where the focus draws,
     * so a new picture's colour redraws the ring and composes nothing.
     */
    var art by mutableStateOf<Color?>(null)

    /** The accent now: the look's, or under Sigue a la imagen the artwork's ([Look.accentOn]). */
    val accent: Color
        get() {
            val shown = look
            return if (shown.accentChoice == Accent.IMAGEN) shown.accentOn(art) else shown.accent
        }

    /** [look] on the screen from now on, its words' styles with it ([Type.paint]). */
    fun use(look: Look) {
        if (look == this.look) return
        this.look = look
        Type.paint(look)
    }
}

/**
 * Brisa's depth, in three levels (look.md): [E1] a piece at rest (a button, a chip, a card), [E2] a focused thing, [E3] a
 * floating surface (a sheet, a panel, a menu, the window). Each is CSS's layered box-shadow: [down] and [blur] in board
 * pixels, its strength over Noche and over Día, in the look's [Look.shade].
 */
enum class Lift(private val layers: Array<Shadow>) {
    E1(arrayOf(Shadow(1f, 2f, .42f, .07f), Shadow(4f, 12f, .26f, .07f, 3f, 10f))),
    E2(arrayOf(Shadow(2f, 4f, .36f, .07f), Shadow(12f, 26f, .42f, .13f, 12f, 28f), Shadow(30f, 64f, .46f, .17f, 30f, 66f))),
    E3(arrayOf(Shadow(2f, 6f, .36f, .07f), Shadow(22f, 48f, .5f, .16f, 22f, 50f), Shadow(64f, 130f, .62f, .24f, 64f, 140f)));

    private companion object {
        /** The blur from which a shadow is wide. */
        const val WIDE = 40f
    }

    /** One layer: how far down, its blur and its strength in Noche, then in Día. */
    private class Shadow(val down: Float, val blur: Float, val night: Float, val day: Float, val dayDown: Float = down,
                         val dayBlur: Float = blur)

    /**
     * Its shadows under [piece] ([radius] its corners) at [alpha], in [look]'s shade; the wide ones by [wide] where given (the
     * window's: [WindowGlow]).
     */
    internal fun draw(scope: DrawScope, piece: Rect, radius: Float, alpha: Float, look: Look,
                      wide: ((Rect, sigma: Float, Color, alpha: Float) -> Unit)? = null) = with(scope) {
        if (alpha <= .01f || piece.width <= 0f || piece.height <= 0f) return@with
        for (layer in layers) {
            val down = if (look.light) layer.dayDown else layer.down
            val blur = if (look.light) layer.dayBlur else layer.blur
            val at = piece.translate(0f, down.dp.toPx())
            val strength = (if (look.light) layer.day else layer.night) * alpha
            if (wide != null && blur >= WIDE) wide(at, (blur / 2f).dp.toPx(), look.shade, strength)
            else softRect(at, (blur / 2f).dp.toPx(), look.shade, strength, radius)
        }
    }
}

/** [level]'s shadows under this draw's whole size ([radius] its corners), at [alpha]. */
fun DrawScope.lift(level: Lift, radius: Float, alpha: Float = 1f, inset: Float = 0f) {
    if (alpha <= .01f || size.width <= 2 * inset || size.height <= 2 * inset) return
    val round = (radius - inset).coerceAtLeast(0f)
    // At rest, what most of a page is: its picture, baked once ([Patches])
    if (level == Lift.E1 && Patches.shadow(this, round, alpha, inset)) return
    level.draw(this, Rect(inset, inset, size.width - inset, size.height - inset), round, alpha, Brisa.look)
}

/**
 * A Brisa surface over this draw's size: its [lift]'s shadows, its [fill], its light along the top and its rim all round
 * (CSS's inset 0 1px 0 var(--hi), inset 0 0 0 1px var(--edge)), at [alpha].
 */
fun DrawScope.surface(fill: Color, radius: Float, lift: Lift? = Lift.E1, alpha: Float = 1f) {
    if (alpha <= .01f || size.width <= 0f || size.height <= 0f) return
    lift?.let { lift(it, radius, alpha) }
    drawRoundRect(fill, cornerRadius = CornerRadius(radius), alpha = alpha)
    rim(radius, alpha)
}

/** A surface's light along its top and its rim all round, over what fills it ([surface]). */
fun DrawScope.rim(radius: Float, alpha: Float = 1f) {
    if (alpha <= .01f || size.width <= 0f || size.height <= 0f) return
    if (Patches.rim(this, radius, alpha)) return
    val look = Brisa.look
    val hair = 1.dp.toPx()
    drawPath(GlassLight.topLine(size, radius, hair), look.hi, alpha = alpha)
    drawRoundRect(look.edge, topLeft = Offset(hair / 2, hair / 2), size = Size(size.width - hair, size.height - hair),
        cornerRadius = CornerRadius((radius - hair / 2).coerceAtLeast(0f)), style = Stroke(hair), alpha = alpha)
}

/** [insetCard]'s finish where a piece draws itself (a card of Acerca de taking the focus): the inset's fill and its rim. */
fun DrawScope.insetFinish(radius: Float = INSET_RADIUS.dp.toPx(), alpha: Float = 1f) {
    if (alpha <= .01f || size.width <= 0f || size.height <= 0f) return
    drawRoundRect(Brisa.look.inset, cornerRadius = CornerRadius(radius), alpha = alpha)
    rim(radius, alpha)
}

/** A card set into a sheet (Ajustes' option cards, [OptionCard]): [Look.inset] and its rim, corners [INSET_RADIUS], whole width. */
fun Modifier.insetCard(): Modifier = this.fillMaxWidth().drawBehind {
    val r = INSET_RADIUS.dp.toPx()
    drawRoundRect(Brisa.look.inset, cornerRadius = CornerRadius(r))
    rim(r)
}

const val INSET_RADIUS = 18

/** Brisa's focus ring round a thing: [RING] px wide, [RING_GAP] px out from its edge ([CARD_RING_GAP] for a card). */
const val RING = 4
const val RING_GAP = 4
const val CARD_RING_GAP = 6
/** A row's ring, inside its own edge (rows lit from within). */
const val ROW_RING = 3

/**
 * The breath of noise a soft light is baked with, one value a pixel, between -1 and 1 (two draws summed, so most are faint):
 * without it a light this faint falls in steps, each a line across the TV (the household, 30 December 2026: «líneas sucias de
 * degradado»). It holds only drawn pixel for pixel, or near it: stretched, it was streaks itself.
 */
internal object Breath {
    const val SIDE = 64
    private val values = FloatArray(3 * SIDE * SIDE).also { all ->
        val random = java.util.Random(30_12_2026L)
        for (i in all.indices) all[i] = random.nextFloat() + random.nextFloat() - 1f
    }

    /** The noise at ([x], [y]); a colour's three channels ([channel]) each its own. */
    fun at(x: Int, y: Int, channel: Int = 0): Float = values[3 * ((y and SIDE - 1) * SIDE + (x and SIDE - 1)) + channel]
}

/**
 * Brisa's ground, the canvas of every screen but the screensaver and the player (look.md): the variant's [Look.ground]
 * with a faint light from the top, baked once a variant at the screen's own height, a strip repeated across (a gradient
 * drawn live costs the Streamer's GPU dearly), with [Breath]'s noise, so it never bands. Under Inicio's spotlight and a
 * title's page, the window's colour spills on it ([ArtSpill]).
 */
object Ground {
    private val made = HashMap<Pair<Variant, Int>, ShaderBrush>()

    /** The ground of a screen [height] pixels high. */
    @Synchronized
    fun of(look: Look, height: Int): ShaderBrush = made.getOrPut(look.variant to height) {
        ShaderBrush(ImageShader(paint(look, height).asImageBitmap(), TileMode.Repeated, TileMode.Clamp))
    }

    /**
     * The ground [t] of the way down the screen, its red, green and blue in levels of 255 with their fractions: worked out in
     * floats, never as a [Color], which keeps eight bits a channel. Rounded there first, the light fell in whole levels
     * under a noise that had nothing left to spread: bands 80 pixels high across every screen (seen in the TV's own
     * picture, 30 December 2026; the household: «sigue dibujando manchas y no es smooth»).
     */
    internal fun levels(look: Look, t: Float): FloatArray {
        val top = if (look.light) .5f else .028f
        val reach = if (look.light) .6f else .55f
        val light = if (t >= reach) 0f else top * (1f - t / reach)
        val ground = look.ground
        return floatArrayOf(ground.red, ground.green, ground.blue).also { all ->
            for (i in all.indices) all[i] = (all[i] + (1f - all[i]) * light) * 255f
        }
    }

    /** The pixel ([x], [y]) of a ground whose [levels] are these: each channel rounded with its own breath of noise. */
    internal fun pixel(levels: FloatArray, x: Int, y: Int): Int {
        fun level(channel: Int) = (levels[channel] + Breath.at(x, y, channel)).roundToInt().coerceIn(0, 255)
        return (level(0) shl 16) or (level(1) shl 8) or level(2)
    }

    /** The ground and its light from the top: white .028 down to none at 55 % over Noche, .5 to none at 60 % over Día. */
    private fun paint(look: Look, height: Int): Bitmap {
        val w = Breath.SIDE
        val pixels = IntArray(w * height)
        for (y in 0 until height) {
            val row = levels(look, (y + .5f) / height)
            for (x in 0 until w) pixels[y * w + x] = pixel(row, x, y) or (0xFF shl 24)
        }
        return Bitmap.createBitmap(w, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, height)
            prepareToDraw()
        }
    }
}

/** Brisa's ground over the whole screen ([Ground]). */
@Composable
fun BrisaGround(modifier: Modifier = Modifier) {
    val look = Brisa.look
    Spacer(modifier.fillMaxSize().drawWithCache {
        val ground = Ground.of(look, size.height.roundToInt().coerceAtLeast(1))
        onDrawBehind { drawRect(ground) }
    })
}

/**
 * Where a head's picture stands (the household, 30 December 2026: «utiliza la fundida tipo Netflix», in the framed window's
 * place): against the screen's top right corner, whole at 16:9, one size on every page and over every row, dissolving into
 * the ground towards the words at its left and the rows under it. In board pixels.
 */
object ArtBlend {
    const val W = 1152
    const val H = 648
    const val X = PageGrid.W - W
    /** How far in from its left it is whole, and where down it begins to go and has gone, as shares of its sides. */
    private const val LEFT = .62f
    private const val DOWN_FROM = .34f
    private const val DOWN_TO = .96f
    /** A page gliding to its rows takes it out within this. */
    const val RISE = 280f
    /**
     * How far inside its left and its foot the picture itself ends, where what lies over it is already solid ground: were they
     * to end on the same line, a page coming a touch nearer (its scale takes the line between two pixels) let a thread of the
     * picture out, white on a bright one (the household, 31 December 2026).
     */
    const val INSIDE = 4
    /** Its edges at half its size: a smooth ramp needs no more, stretched. */
    private const val STEP = 2
    private val made = HashMap<Variant, ImageBitmap>()

    /**
     * What lies over the picture: the ground itself ([Ground]'s colours, row by row), clear where the picture is whole and
     * solid at its edges, so nothing is cut out live: a mask over so much of the screen costs the Streamer's GPU dearly.
     */
    @Synchronized
    fun edges(look: Look): ImageBitmap = made.getOrPut(look.variant) {
        val w = W / STEP
        val h = H / STEP
        val pixels = IntArray(w * h)
        for (j in 0 until h) {
            val y = (j + .5f) / h
            val ground = Ground.levels(look, y * H / PageGrid.H)
            val down = 1f - smooth((y - DOWN_FROM) / (DOWN_TO - DOWN_FROM))
            for (i in 0 until w) {
                val clear = smooth((i + .5f) / w / LEFT) * down
                val a = (1f - clear) * 255f + if (clear > 0f && clear < 1f) Breath.at(i, j) else 0f
                pixels[j * w + i] = (a.roundToInt().coerceIn(0, 255) shl 24) or Ground.pixel(ground, i, j)
            }
        }
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
            prepareToDraw()
        }.asImageBitmap()
    }

    /** A step from 0 to 1 with no corner at either end, nor in its slope. */
    private fun smooth(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * x * (x * (x * 6f - 15f) + 10f)
    }
}

/**
 * What stands whole over a head's picture ([ArtPiece]), clear of its fade: a cover, a poster, a channel's plate, a game's
 * screen, a genre's sign. One place for all: a card as high as [H] in the middle of [W], its right the status corner's.
 */
private object PieceGrid {
    const val W = 626
    const val H = 352
    const val X = PageGrid.W - PageGrid.RIGHT - W - ArtBlend.X
    const val Y = 148
}

private class HeadPiece(val key: Any, val ratio: Float, val card: Boolean, val content: @Composable BoxScope.() -> Unit)

private class HeadPieces {
    var shown by mutableStateOf<HeadPiece?>(null)
}

private val LocalHeadPieces = staticCompositionLocalOf<HeadPieces?> { null }

/**
 * A picture that is not the head's own backdrop, whole and in its own shape ([ratio], width by height) as a card over what
 * [ArtBlended] fades: said from inside its content, one at a time, each fading into the next as [key] changes. [card]
 * false: a sign that needs no frame (a channel's logo), standing on what the head fades, straight on it.
 */
@Composable
fun ArtPiece(key: Any, ratio: Float, card: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    val head = LocalHeadPieces.current ?: return
    val latest by rememberUpdatedState(content)
    val piece = remember(key, ratio, card) { HeadPiece(key, ratio, card) { latest() } }
    DisposableEffect(head, piece) {
        head.shown = piece
        onDispose { if (head.shown === piece) head.shown = null }
    }
}

/**
 * A head's picture at the screen's top right, dissolving into the ground ([ArtBlend]): [content] fills it. [rise], how far
 * the page has glided to its rows, takes it out where it stands; [glow], its colour, tints the whole ground faintly under
 * Tinte de la imagen. Each read where it draws.
 */
@Composable
fun ArtBlended(glow: () -> Color?, modifier: Modifier = Modifier, rise: () -> Float = { 0f }, content: @Composable BoxScope.() -> Unit) {
    val look = Brisa.look
    val pieces = remember { HeadPieces() }
    val risen = Modifier.graphicsLayer {
        alpha = (1f - rise() / ArtBlend.RISE.dp.toPx()).coerceIn(0f, 1f)
        compositingStrategy = pageFade
    }
    Box(modifier.offset(ArtBlend.X.dp, 0.dp).size(ArtBlend.W.dp, ArtBlend.H.dp).clipToBounds()) {
        CompositionLocalProvider(LocalHeadPieces provides pieces) {
            Box(Modifier.fillMaxSize().then(risen).drawWithContent {
                val inside = ArtBlend.INSIDE.dp.toPx()
                clipRect(left = inside, bottom = size.height - inside) { this@drawWithContent.drawContent() }
            }, content = content)
        }
        val edges = remember(look.variant) { ArtBlend.edges(look) }
        Spacer(Modifier.fillMaxSize().drawBehind {
            drawImage(edges, srcOffset = IntOffset.Zero, srcSize = IntSize(edges.width, edges.height), dstOffset = IntOffset.Zero,
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Low)
        })
        Crossfade(pieces.shown, Modifier.offset(PieceGrid.X.dp, PieceGrid.Y.dp).size(PieceGrid.W.dp, PieceGrid.H.dp).then(risen),
            Motion.fade(), label = "piece") { piece ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (piece == null) return@Box
                if (piece.card) StandingCard(piece.ratio, piece.content)
                else Box(Modifier.fillMaxHeight().aspectRatio(piece.ratio), content = piece.content)
            }
        }
    }
    // Over the picture too, so no edge shows where it ends
    Spacer(Modifier.fillMaxSize().drawBehind {
        if (Looks.follows) glow()?.let { drawRect(it, alpha = if (look.light) .05f else .035f) }
    })
}

/**
 * A framed picture's place: a poster on its own ([SpotlightPoster]); a page's head has
 * [ArtBlend] since 30 December 2026. In board pixels. Its right edge is the status corner's, and the corner's low strip
 * leaves it [AIR] clear above (the household, 29 December 2026: «así que haya aire»).
 */
object ArtWindow {
    const val W = 1072
    const val H = 448
    const val X = PageGrid.W - PageGrid.RIGHT - W
    const val Y = 148
    const val RADIUS = 28
    /** Its glow: its own picture's colour, soft behind it, over Noche and over Día. */
    const val GLOW_NIGHT = .5f
    const val GLOW_DAY = .42f
}

/**
 * The window's light on the ground (Tinte de la imagen, [Looks.follows]): the picture's colour spilling round the window,
 * strongest under its middle (.22 over Noche, .26 over Día), and a faint tint of the whole ground (3.5 %, 5 %); the
 * colour [tone] reads where it draws, so a new picture's crossfades frame for frame and composes nothing. A soft picture
 * baked once and drawn stretched and tinted.
 */
@Composable
fun ArtSpill(tone: () -> Color?, x: Int = ArtWindow.X, y: Int = ArtWindow.Y, w: Int = ArtWindow.W, h: Int = ArtWindow.H,
             shown: () -> Float = { 1f }) {
    val look = Brisa.look
    Box(Modifier.fillMaxSize().drawBehind {
        if (!Looks.follows) return@drawBehind
        val colour = tone() ?: return@drawBehind
        val alpha = shown()
        if (alpha <= .01f) return@drawBehind
        drawRect(colour, alpha = (if (look.light) .05f else .035f) * alpha)
        val cx = (x + w / 2f).dp.toPx()
        val cy = (y + h * .62f).dp.toPx()
        val rx = (w * .78f).dp.toPx()
        val ry = (h * 1.05f).dp.toPx()
        drawImage(Spill.picture, srcOffset = IntOffset.Zero, srcSize = IntSize(Spill.W, Spill.H),
            dstOffset = IntOffset((cx - rx).roundToInt(), (cy - ry).roundToInt()),
            dstSize = IntSize((2 * rx).roundToInt(), (2 * ry).roundToInt()),
            alpha = (if (look.light) .26f else .22f) * alpha, colorFilter = Spill.tint(colour),
            filterQuality = FilterQuality.Low)
    })
}

/**
 * [ArtSpill]'s picture: a white disc fading from its middle to nothing at its rim, easing at both (CSS's radial-gradient
 * falls straight and stops dead: its rim showed as a stain's edge on the TV, 30 December 2026), at half the
 * window's spill's size, with [Breath]'s noise.
 */
private object Spill {
    const val W = 836
    const val H = 470
    /** The noise in the picture: drawn at a fifth of its strength in the colour's own levels, about one of the screen's. */
    private const val NOISE = 14f
    val picture: ImageBitmap by lazy {
        soft(W, H, NOISE) { x, y ->
            val t = (1f - kotlin.math.sqrt(x * x + y * y)).coerceAtLeast(0f)
            t * t * (3f - 2f * t)
        }
    }
    private val tints = HashMap<Color, ColorFilter>()

    fun tint(colour: Color): ColorFilter = synchronized(tints) {
        if (tints.size > 64) tints.clear()
        tints.getOrPut(colour) { ColorFilter.tint(colour.copy(alpha = 1f), BlendMode.Modulate) }
    }
}

/**
 * A white picture [w] by [h] whose alpha is [light] of each point (-1 to 1 each way from its middle), with [noise] levels of
 * [Breath], each channel its own, so none of them steps where another does (a green or a purple stripe).
 */
internal fun soft(w: Int, h: Int, noise: Float, light: (Float, Float) -> Float): ImageBitmap {
    val pixels = IntArray(w * h)
    for (j in 0 until h) for (i in 0 until w) {
        val a = light((i + .5f) / w * 2f - 1f, (j + .5f) / h * 2f - 1f) * 255f
        if (a <= 0f) continue
        val some = minOf(noise, a)
        // The alpha holds the brightest its channels may be; each is its share of it
        val most = (a + some).roundToInt().coerceIn(1, 255)
        var pixel = most
        for (channel in 0..2) {
            pixel = (pixel shl 8) or ((a + Breath.at(i, j, channel) * some) * 255f / most).roundToInt().coerceIn(0, 255)
        }
        pixels[j * w + i] = pixel
    }
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, w, 0, 0, w, h)
        prepareToDraw()
    }.asImageBitmap()
}

/**
 * A window's glow and its deep shadows: a rectangle [w] by [h] blurred by [sigma], as [softRect] draws one, baked at half its
 * size with [Breath]'s noise, as so large a blur stretched from a small picture shows its steps on the TV.
 */
private object WindowGlow {
    private val made = object : LinkedHashMap<Triple<Int, Int, Int>, ImageBitmap>(8, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Triple<Int, Int, Int>, ImageBitmap>?) = size > 6
    }
    private const val NOISE = 3f
    /** How far past the rectangle it reaches, in sigmas. */
    private const val REACH = 3f

    fun draw(scope: DrawScope, rect: Rect, sigma: Float, colour: Color, alpha: Float) = with(scope) {
        val outer = rect.inflate(REACH * sigma)
        val w = (outer.width / 2).roundToInt().coerceAtLeast(1)
        val h = (outer.height / 2).roundToInt().coerceAtLeast(1)
        drawImage(of(w, h, (sigma / 2).roundToInt().coerceAtLeast(1)), srcOffset = IntOffset.Zero, srcSize = IntSize(w, h),
            dstOffset = IntOffset(outer.left.roundToInt(), outer.top.roundToInt()),
            dstSize = IntSize(outer.width.roundToInt(), outer.height.roundToInt()), alpha = alpha, colorFilter = Soft.tint(colour),
            filterQuality = FilterQuality.Low)
    }

    @Synchronized
    private fun of(w: Int, h: Int, sigma: Int): ImageBitmap = made.getOrPut(Triple(w, h, sigma)) {
        // A blurred rectangle is one blurred edge across by one down
        val across = edge(w, sigma)
        val down = edge(h, sigma)
        val pixels = IntArray(w * h)
        for (j in 0 until h) for (i in 0 until w) {
            val a = across[i] * down[j] * 255f
            pixels[j * w + i] = ((a + Breath.at(i, j) * minOf(NOISE, a)).roundToInt().coerceIn(0, 255) shl 24) or 0xFFFFFF
        }
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
            prepareToDraw()
        }.asImageBitmap()
    }

    /** A blurred bar along [length], [REACH] sigmas in from each end. */
    private fun edge(length: Int, sigma: Int): FloatArray {
        val from = REACH * sigma
        return FloatArray(length) { (step((it + .5f - from) / sigma) - step((it + .5f - (length - from)) / sigma)).coerceIn(0f, 1f) }
    }

    /** A blurred step's height [x] sigmas past it: the normal curve's sum (Zelen and Severo's). */
    private fun step(x: Float): Float {
        val a = kotlin.math.abs(x)
        val t = 1f / (1f + .33267f * a)
        val tail = .3989423f * kotlin.math.exp(-a * a / 2f) * t * (.4361836f + t * (-.1201676f + t * .937298f))
        return if (x >= 0f) 1f - tail else tail
    }
}

/**
 * The window (look.md: «enmarcada», the household's choice): the title's artwork placed at the top right ([ArtWindow]),
 * its corners 28, the floating level's shadow under it ([Lift.E3]) and its own colour glowing softly behind it ([glow],
 * the picture's colour, read where it draws). [content] draws the picture, filling the window ([HeroBackdrop] crops it).
 * [scale] shrinks it about its top right corner (Inicio's open shelves), read where it draws.
 */
@Composable
fun ArtWindowFrame(glow: () -> Color?, modifier: Modifier = Modifier, x: Int = ArtWindow.X, y: Int = ArtWindow.Y,
                   w: Int = ArtWindow.W, h: Int = ArtWindow.H, scale: () -> Float = { 1f }, shown: () -> Float = { 1f },
                   content: @Composable BoxScope.() -> Unit) {
    val look = Brisa.look
    Box(modifier
        .offset(x.dp, y.dp)
        .size(w.dp, h.dp)
        .graphicsLayer {
            val s = scale()
            scaleX = s
            scaleY = s
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)
            alpha = shown()
            compositingStrategy = pageFade
        }
        .drawBehind {
            val r = ArtWindow.RADIUS.dp.toPx()
            glow()?.let { colour ->
                // Its own colour behind it, soft and a little larger: CSS's filter blur(70px), a Gaussian of 70, at .5 / .42
                val strength = if (look.light) ArtWindow.GLOW_DAY else ArtWindow.GLOW_NIGHT
                WindowGlow.draw(this, Rect(Offset(0f, 10.dp.toPx()), size).inflate(size.width * .015f), 70.dp.toPx(), colour, strength)
            }
            Lift.E3.draw(this, Rect(Offset.Zero, size), r, 1f, look) { rect, sigma, shade, strength ->
                WindowGlow.draw(this, rect, sigma, shade, strength)
            }
            drawRoundRect(look.panel, cornerRadius = CornerRadius(r))
        }
        .clip(RoundedCornerShape(ArtWindow.RADIUS.dp))) {
        content()
        // Its rim over the picture: a fine light along the top and a hairline all round, as every Brisa surface
        Box(Modifier.fillMaxSize().drawBehind { windowRim(ArtWindow.RADIUS.dp.toPx()) })
    }
}

/** The window's rim over its picture: CSS's inset 0 0 0 1px rgba(255,255,255,.085), inset 0 1px 0 rgba(255,255,255,.12). */
private fun DrawScope.windowRim(radius: Float) {
    val hair = 1.dp.toPx()
    drawPath(GlassLight.topLine(size, radius, hair), WINDOW_TOP)
    drawRoundRect(WINDOW_RIM, topLeft = Offset(hair / 2, hair / 2), size = Size(size.width - hair, size.height - hair),
        cornerRadius = CornerRadius((radius - hair / 2).coerceAtLeast(0f)), style = Stroke(hair))
}

private val WINDOW_TOP = Color(0x1FFFFFFF)
private val WINDOW_RIM = Color(0x16FFFFFF)

/** How [make]'s logo stands on [look]'s ground. */
internal fun LogoMake.stand(look: Look): LogoStand = if (look.light) day else night

/**
 * A title's logo's tint on the ground ([LogoMake]): none where it keeps its own colours; the words' ink at 90 % where they would be lost, white
 * ones in Día and black ones in Noche, and no soft shadow round it: on the ground, not on a picture. In the ink's tones, the darker a part of
 * it is the paler its ink, so its letters stand out of what they are on.
 */
fun logoFilter(look: Look, make: LogoMake): androidx.compose.ui.graphics.ColorFilter? {
    val stand = make.stand(look)
    if (stand == LogoStand.OWN || stand == LogoStand.NAME) return null
    val ink = look.text
    val fall = if (stand == LogoStand.TONES) make.fall else 0f
    return logoInks.getOrPut(Triple(ink, fall, if (fall == 0f) 0f else make.hi)) {
        // The ink's colour for every pixel; its alpha the logo's, steepened: what is faint in it (a soft shadow, a glow
        // baked round its letters for a dark picture) falls away, so it stands on the ground as print (the boards)
        val r = ink.red * 255f
        val g = ink.green * 255f
        val b = ink.blue * 255f
        val down = LOGO_INK * fall
        androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(floatArrayOf(
            0f, 0f, 0f, 0f, r,
            0f, 0f, 0f, 0f, g,
            0f, 0f, 0f, 0f, b,
            .2126f * down, .7152f * down, .0722f * down, LOGO_INK / (1f - LOGO_FLOOR), (-LOGO_INK * LOGO_FLOOR / (1f - LOGO_FLOOR) - down * make.hi) * 255f)))
    }
}

/**
 * The ink's strength over the logo's solid parts, and the alpha under which nothing of it is inked ([LOGO_FLOOR]: a soft
 * shadow's, a glow's), the rest rising evenly to [LOGO_INK].
 */
private const val LOGO_INK = .9f
private const val LOGO_FLOOR = .4f
private val logoInks = object : LinkedHashMap<Triple<Color, Float, Float>, androidx.compose.ui.graphics.ColorFilter>(16, .75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Triple<Color, Float, Float>, androidx.compose.ui.graphics.ColorFilter>?) = size > 32
}

/** [ArtPiece]'s card, [ratio] times as wide as it is high: a card's corners, lift and rim. */
@Composable
private fun StandingCard(ratio: Float, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier
        .fillMaxHeight()
        .aspectRatio(ratio)
        .drawBehind { lift(Lift.E2, CARD_RADIUS.dp.toPx()) }
        .clip(RoundedCornerShape(CARD_RADIUS.dp))) {
        content()
        Spacer(Modifier.fillMaxSize().drawBehind { cardRim(CARD_RADIUS.dp.toPx()) })
    }
}

