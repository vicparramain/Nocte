package com.nocte.tv.ui.look

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.clipRect
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/*
 * Brisa's states (the household's sketches, 29 December 2026), the same on every screen, and never two alike:
 *
 * - Focused, a thing (a button, a chip, a card, a key, a field): a ring of the accent [RING] px wide, [RING_GAP] out from
 *   its edge ([CARD_RING_GAP] for a card), the piece grown ([focusRise]) and lifted ([Lift.E2]) in the accent's halo
 *   ([focusGlow], [focusEdge]).
 * - Focused, a row inside a surface (a menu's, a panel's, the open rail's, the guide's): lit from within, its fill the
 *   focused piece's ([Look.raised]) inside a ring of the accent [ROW_RING] px on its own edge, a soft halo under it
 *   ([focusGlow] and [focusEdge] with inside).
 * - Current (where one is: the rail's place, Ajustes' category, a menu's or a list's entry on show): a fine frame of the
 *   accent and nothing else, neither fill nor halo, in the rail and in a list alike ([entry]; the household, 30 December
 *   2026: «solo quiero el borde en color de acento y no la barrita, en todas las listas, incluso en el riel»).
 * - Chosen (one among choices): its tick, drawn by the piece; a chip or an option's card, a quiet frame too ([chosenFrame]).
 *
 * A focused current or chosen piece shows its focus; its own state fades as the focus comes, and comes back as it goes.
 */

/** The accent for what draws without a composition at hand (the kit's focus, [cinemaGlass]): [Brisa.accent]. */
object FocusLight {
    val color: Color get() = Brisa.accent
}

/** Which edge a piece's fine line runs along: its top, the light from above (Brisa's surfaces' [rim]). */
enum class Edge { BOTTOM, LEFT, TOP }

/** A piece of [size] and [radius] less itself moved in by [width] from [edge]: the shape of a fine line along that edge. */
internal fun edgePath(size: Size, radius: Float, edge: Edge, width: Float): Path {
    val corner = CornerRadius(radius)
    val shape = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, corner)) }
    val moved = Path().apply {
        when (edge) {
            Edge.BOTTOM -> addRoundRect(RoundRect(0f, -width, size.width, size.height - width, corner))
            Edge.TOP -> addRoundRect(RoundRect(0f, width, size.width, size.height + width, corner))
            Edge.LEFT -> addRoundRect(RoundRect(width, 0f, size.width + width, size.height, corner))
        }
    }
    return Path().apply { op(shape, moved, PathOperation.Difference) }
}

/**
 * How a focused piece grows, the kit's one rule for every card, button, pill, chip, key and row (the household, 28
 * December 2026: «revisa botones superpuestos, especialmente aquellos que crecen»): a fixed number of board pixels each
 * side, whatever its size, so a wide card grows as much as a poster at its sides, and how far it rises. Its neighbours
 * stand [Gaps] apart: twice the growth and [ROOM], so no piece ever reaches another. The rail's items do not grow: their
 * frame alone says the focus. [round] and [weight] are the next pass's (native/docs/roadmap.md, step 1: Material 3
 * Expressive's shape morph and weight, in Nocte's restraint): how many pixels its corners round further and how much
 * heavier its words grow at full focus ([focusRadius], [focusWeight]); none yet.
 */
enum class Grow(val side: Int, val rise: Int, val round: Float = 0f, val weight: Int = 0) {
    /** Cards and tiles: [GROW_CARD] a side (less where a shape's gap is tighter, CardShape.side), raised [RISE_CARD]. */
    CARD(GROW_CARD, RISE_CARD),
    /** Buttons, pills and chips: [GROW_PIECE] a side, never raised. */
    PIECE(GROW_PIECE, 0),
    /** Buscar's keys, 12 apart: [GROW_KEY] a side. */
    KEY(GROW_KEY, 0),
    /** A list's rows: [GROW_ROW] a side, never raised. */
    ROW(GROW_ROW, 0);

    /** How far it grows each side between neighbours [gap] apart: its own [side], less where the gap leaves less than [ROOM]. */
    fun within(gap: Int): Float = minOf(side.toFloat(), (gap - ROOM) / 2f).coerceAtLeast(0f)
}

const val GROW_CARD = 10
/** A focused card does not rise (Brisa's .f: it grows, lifts in its shadow and halo, and stays where it is). */
const val RISE_CARD = 0
/**
 * What is pressed and what is read keeps its size: grown by a scale, a wide button's height came to a fraction of a pixel, so
 * its ring stood a hair nearer its top than its foot, and its words were drawn soft (the household, 30 December 2026: «el
 * anillo de foco parece tener huecos asimétricos»). Its ring, its lift and its light say the focus.
 */
const val GROW_PIECE = 0
const val GROW_KEY = 0
const val GROW_ROW = 0
/** What a focused piece leaves clear between it and its neighbour at full growth, in board pixels. */
const val ROOM = 8

/** The gaps between neighbours: twice their growth or their ring's reach, and [ROOM] at most (look.md 6). */
object Gaps {
    /**
     * Two cards of a row or a grid: Brisa's 32, every row of cards alike (its boards' continue_row and resumen-top5; the
     * ranked posters too), more than twice [GROW_CARD] and [ROOM].
     */
    const val CARDS = 32
    /** Two buttons, pills or chips. */
    const val PIECES = 16
    /** Two of Buscar's keys. */
    const val KEYS = 12
}

/**
 * A focused piece's growth as [p] (0 to 1) goes: [grow]'s pixels each side ([side] where a card's shape says less), and
 * its rise; neither with Menos animaciones, whose focus is its light alone.
 */
fun GraphicsLayerScope.focusRise(p: Float, grow: Grow = Grow.PIECE, side: Float = grow.side.toFloat()) {
    val s = if (size.width > 0f) 1f + Motion.zoom(2f * side.dp.toPx() / size.width) * p else 1f
    scaleX = s
    scaleY = s
    translationY = -grow.rise.dp.toPx() * p * Motion.moves
}

/**
 * What a focused piece casts round it, at [p] (0 to 1): a thing ([strength] 1) lifts ([Lift.E2]) in the accent's halo
 * (CSS's 0 0 42px -2px, the accent at [Look.glow]); a row inside a surface ([strength] under 1: [ROW_GLOW]) a soft halo under
 * it alone (0 12px 32px -12px). Kept off the piece itself (its shape, [radius]'s corners, [inset] in from this draw's edge
 * where it sits in a pad, is clipped out), so it never tints its surface or its picture. [focusEdge] draws its ring.
 */
fun DrawScope.focusGlow(light: Color, p: Float, strength: Float = 1f, inset: Float = 0f, radius: Float = 0f) {
    val alpha = p.coerceIn(0f, 1f)
    if (alpha <= .01f || size.width <= 2 * inset || size.height <= 2 * inset) return
    val look = Brisa.look
    val piece = Rect(inset, inset, size.width - inset, size.height - inset)
    val r = (radius - inset).coerceAtLeast(0f)
    val shape = Path().apply { addRoundRect(RoundRect(piece, CornerRadius(r))) }
    clipPath(shape, ClipOp.Difference) {
        if (strength >= 1f) {
            // The halo under the lift's shadows, as CSS stacks them (its first layer on top)
            softRect(piece.deflate(2.dp.toPx()), 21.dp.toPx(), light, look.glow * alpha, r)
            Lift.E2.draw(this, piece, r, alpha, look)
        } else {
            val down = 12.dp.toPx()
            softRect(piece.deflate(down).translate(0f, down), 16.dp.toPx(), light, look.glow * alpha, r)
        }
    }
}

/**
 * A focused piece's ring, at [p] (0 to 1), in [light]: a thing's [RING] px of it [gap] out from its edge ([inset] in from
 * this draw's edge where the piece sits in a pad), its corners rounder by as much; a row's ([inside]) [ROW_RING] px on its
 * own edge, inside it. [radius] the piece's corners.
 */
fun DrawScope.focusEdge(p: Float, radius: Float = 0f, inset: Float = 0f, light: Color = FocusLight.color, strength: Float = 1f,
                        gap: Float = RING_GAP.dp.toPx(), inside: Boolean = false) {
    val alpha = (p * strength).coerceIn(0f, 1f)
    if (alpha <= .01f || size.width <= 2 * inset || size.height <= 2 * inset) return
    val piece = Rect(inset, inset, size.width - inset, size.height - inset)
    val r = (radius - inset).coerceAtLeast(0f)
    if (inside) {
        val line = ROW_RING.dp.toPx()
        drawRoundRect(light, topLeft = Offset(piece.left + line / 2, piece.top + line / 2),
            size = Size(piece.width - line, piece.height - line), cornerRadius = CornerRadius((r - line / 2).coerceAtLeast(0f)),
            style = Stroke(line), alpha = alpha)
        return
    }
    val line = RING.dp.toPx()
    val out = gap + line / 2
    drawRoundRect(light, topLeft = Offset(piece.left - out, piece.top - out),
        size = Size(piece.width + 2 * out, piece.height + 2 * out), cornerRadius = CornerRadius(r + out),
        style = Stroke(line), alpha = alpha)
}

/**
 * The chosen one among choices, at rest (a chip's choice, an option's, a variant's): a quiet frame, 1.5 px in
 * [Look.chosenLine], over [Look.chosenFill], never the accent; the piece draws the accent's tick beside its words. [alpha]
 * fades it as the focus comes to the same piece.
 */
fun DrawScope.chosenFrame(radius: Float, alpha: Float = 1f) {
    if (alpha <= .01f || size.width <= 0f || size.height <= 0f) return
    val look = Brisa.look
    val w = 1.5.dp.toPx()
    drawRoundRect(look.chosenFill, cornerRadius = CornerRadius(radius), alpha = alpha)
    drawRoundRect(look.chosenLine, topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius((radius - w / 2).coerceAtLeast(0f)), style = Stroke(w), alpha = alpha)
}

/**
 * Where one is in a list (Ajustes' category, a menu's or a panel's entry on show, the guide's channel), under its words: a fine frame of the accent on its own edge ([ENTRY_LINE]); focused ([p]), lit from within as any row ([cinemaSurface]), whose ring takes the
 * frame's place.
 */
fun DrawScope.entry(radius: Float, p: Float) {
    cinemaSurface(radius, p)
    val line = ENTRY_LINE.dp.toPx()
    drawRoundRect(Brisa.accent, Offset(line / 2, line / 2), Size(size.width - line, size.height - line),
        CornerRadius((radius - line / 2).coerceAtLeast(0f)), Stroke(line), alpha = (1f - p).coerceIn(0f, 1f))
}

/** The current entry's frame: finer than the focus's ring ([ROW_RING]), which has its light and its fill too. */
const val ENTRY_LINE = 2

/**
 * A soft rectangle, as CSS's box-shadow draws one: [rect], its corners [radius], blurred by [sigma] (half CSS's blur), in
 * [color] at [alpha]. A baked picture of a blurred rounded square ([Soft], one a corner) drawn in nine parts, its corners
 * scaled to the blur and its sides and middle stretched, so a wide panel's shadow keeps its soft edge as a small key's
 * does, and a glow follows a round corner. A corner rounder than the finest pictures hold (someone's round photo under
 * the focus's tight glow: the household, 29 December 2026, «no es circular y queda rarísimo») takes a picture baked
 * coarser, its blur and margin a whole fraction of theirs, so a round piece's glow and shadow are round too.
 */
fun DrawScope.softRect(rect: Rect, sigma: Float, color: Color, alpha: Float, radius: Float = 0f) {
    if (alpha <= .01f || rect.width <= 0f || rect.height <= 0f) return
    val coarse = Soft.coarseness(radius * Soft.SIGMA / sigma)
    val k = sigma * coarse / Soft.SIGMA
    val round = (radius / k).roundToInt().coerceIn(0, Soft.MOST_ROUND)
    val picture = Soft.picture(round, coarse)
    val corner = Soft.corner(round, coarse)
    val side = picture.width
    val outer = rect.inflate(Soft.margin(coarse) * k)
    // Each corner's part, less where the piece is too small for two
    val cw = minOf(corner * k, outer.width / 2f)
    val ch = minOf(corner * k, outer.height / 2f)
    val filter = Soft.tint(color)
    val xs = floatArrayOf(outer.left, outer.left + cw, outer.right - cw, outer.right)
    val ys = floatArrayOf(outer.top, outer.top + ch, outer.bottom - ch, outer.bottom)
    // Where the piece is thinner than its blur reaches, what fits of the picture at its true scale, as CSS crops it: a whole
    // corner squeezed into half a button made its halo twice as strong
    val cutX = (cw / k).roundToInt().coerceIn(1, corner)
    val cutY = (ch / k).roundToInt().coerceIn(1, corner)
    val sx = intArrayOf(0, cutX, side - cutX, side)
    val sy = intArrayOf(0, cutY, side - cutY, side)
    for (i in 0..2) for (j in 0..2) {
        // From edge to edge as each is rounded, so two parts never share a line of pixels (a seam in a bright glow)
        val dw = xs[i + 1].roundToInt() - xs[i].roundToInt()
        val dh = ys[j + 1].roundToInt() - ys[j].roundToInt()
        if (dw <= 0 || dh <= 0) continue
        drawImage(picture, srcOffset = IntOffset(sx[i], sy[j]), srcSize = IntSize(sx[i + 1] - sx[i], sy[j + 1] - sy[j]),
            dstOffset = IntOffset(xs[i].roundToInt(), ys[j].roundToInt()), dstSize = IntSize(dw, dh), alpha = alpha,
            colorFilter = filter)
    }
}

/** [softRect]'s pictures: a white rounded square blurred, one a corner's roundness, its middle whole, tinted as it draws. */
internal object Soft {
    /** The blur they are baked at, and their margin past the square (three of it). */
    const val SIGMA = 16f
    const val MARGIN = 48
    /** The roundest corner baked, in the pictures' pixels; rounder pieces take a coarser picture ([coarseness]). */
    const val MOST_ROUND = 160
    /**
     * The coarsest picture: its blur a sixteenth of the finest's, so a round piece stays round under its sharpest shadow
     * (a face of 180 under [Lift.E1]'s first layer, a blur of 1: a corner 90 times its blur), and under the focus's glow.
     */
    private const val MOST_COARSE = 16

    private val pictures = HashMap<Int, ImageBitmap>()
    /** A picture's key: its roundness, then its coarseness under it. */
    private const val PICTURE_KEY = 64
    private val tints = HashMap<Color, ColorFilter>()

    /** How much coarser the picture for a corner of [round] (in the finest pictures' pixels) is baked: 1 where they hold it. */
    fun coarseness(round: Float): Int = kotlin.math.ceil(round / MOST_ROUND).toInt().coerceIn(1, MOST_COARSE)

    /** The margin past the square of a picture baked [coarse] times coarser: three of its blur. */
    fun margin(coarse: Int = 1): Int = MARGIN / coarse

    /** A corner's part of the picture for corners of [round]: the margin, and the blur's falloff inside or the round. */
    fun corner(round: Int, coarse: Int = 1): Int = margin(coarse) + maxOf(round, margin(coarse))

    fun picture(round: Int, coarse: Int = 1): ImageBitmap = synchronized(pictures) {
        pictures.getOrPut(round * PICTURE_KEY + coarse) {
            val side = 2 * corner(round, coarse) + 2
            Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888).also { bitmap ->
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
                    color = android.graphics.Color.WHITE
                    maskFilter = BlurMaskFilter(blurRadius(SIGMA / coarse), BlurMaskFilter.Blur.NORMAL)
                }
                val edge = margin(coarse).toFloat()
                Canvas(bitmap).drawRoundRect(RectF(edge, edge, side - edge, side - edge), round.toFloat(), round.toFloat(), paint)
                bitmap.prepareToDraw()
            }.asImageBitmap()
        }
    }

    /** Its colour filter in [color], made once a colour. */
    fun tint(color: Color): ColorFilter = synchronized(tints) {
        tints.getOrPut(color) { ColorFilter.tint(color.copy(alpha = 1f), BlendMode.Modulate) }
    }
}

/** Android's blur radius for a Gaussian of [sigma] (Skia's: sigma = 0.57735 radius + 0.5). */
private fun blurRadius(sigma: Float): Float = ((sigma - .5f) / .57735f).coerceAtLeast(1f)

/** A rounded rectangle of [size] at [at], with a corner [radius]: the shape of every Nocte piece. */
internal fun roundRect(at: Offset, size: Size, radius: Float) =
    RoundRect(at.x, at.y, at.x + size.width, at.y + size.height, CornerRadius(radius))

/**
 * What scrolls left fades out before what stands at its left, where the page's own part starts at [edge] ([LocalRowEdge]: Buscar's
 * keys): gone [EDGE_GONE] before it and whole from [EDGE_WHOLE] past it; while a focused card stands at the gutter ([atGutter]
 * 1), its ring and halo kept whole: gone at [GUTTER_GONE], whole from [GUTTER_WHOLE]; between, eased with the row's glide
 * (both read in draw, never in composition). Only while [scrolled]: then that strip alone is drawn in a layer and masked; at
 * rest on its first card, no layer at all. No [edge]: the row goes whole to the screen's own.
 */
fun Modifier.fadesBefore(edge: Int?, scrolled: () -> Boolean, atGutter: (left: Float) -> Float): Modifier {
    if (edge == null) return this
    val at = floatArrayOf(0f)
    return this
        .onPlaced { at[0] = it.positionInRoot().x }
        .drawWithContent {
            val g = if (scrolled()) atGutter(at[0]).coerceIn(0f, 1f) else 0f
            val gone = lerp(-EDGE_GONE, -GUTTER_GONE, g).plus(edge).dp.toPx() - at[0]
            val whole = lerp(EDGE_WHOLE, -GUTTER_WHOLE, g).plus(edge).dp.toPx() - at[0]
            if (!scrolled() || whole <= 0f) {
                drawContent()
                return@drawWithContent
            }
            // The strip that fades alone in a layer, a few dozen pixels wide; the rest straight to the screen. The whole row
            // in a layer cost the render thread a screen's width of pixels a row, again at every frame of its glide
            val from = floor(gone.coerceAtLeast(0f))
            val to = ceil(whole)
            clipRect(left = to, top = -REACH, right = size.width + REACH, bottom = size.height + REACH) { this@drawWithContent.drawContent() }
            val strip = Rect(from, 0f, to, size.height)
            drawContext.canvas.saveLayer(strip, STRIP)
            clipRect(strip.left, strip.top, strip.right, strip.bottom) { this@drawWithContent.drawContent() }
            drawRect(Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Black, startX = gone, endX = whole),
                topLeft = strip.topLeft, size = strip.size, blendMode = BlendMode.DstIn)
            drawContext.canvas.restore()
        }
}

private val STRIP = androidx.compose.ui.graphics.Paint()
/** Past a row's own bounds nothing of it is cut here (its list clips it). */
private const val REACH = 4_000f

/** Where a page's rows start, right of something of the page (Buscar's keys): they fade before it. None: they go to the screen's edge. */
val LocalRowEdge = staticCompositionLocalOf<Int?> { null }

/** Where what scrolls left is gone and where it is whole, from its [LocalRowEdge]; and so with a focused card at the gutter. */
private const val EDGE_GONE = 16f
private const val EDGE_WHOLE = 24f
private const val GUTTER_GONE = 32f
private const val GUTTER_WHOLE = 24f
