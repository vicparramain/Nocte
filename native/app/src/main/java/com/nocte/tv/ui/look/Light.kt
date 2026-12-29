package com.nocte.tv.ui.look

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
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/*
 * Nocte's light (the household's sketches, 28 December 2026): what the focus and the selection look like on every screen.
 *
 * - The focus, a frame of light (the premium sketch, the household's choice that afternoon: «que parezca un OS de
 *   televisión»; its light on the floor dropped the same day, «como de escaparate»): the piece lifts and grows
 *   ([focusRise]), its edge lit in the light with a sheen across its top left ([focusEdge]), a tight glow of the light
 *   hugging its outline on every side and a soft, even shadow ([focusGlow]). Every glow and shadow is baked once and drawn
 *   stretched; the focus moves only alpha, scale and offset.
 * - The selection (the place in the menu, a chosen season, Ajustes' section): a full edge line, 3 px in the theme's light,
 *   following the piece's own shape, along its foot or down its left side ([edgeLine]). Never a short floating bar.
 * - The glass's grain: the premium sketch's, a breath of noise over every glass piece and app tile ([Grain]).
 */

/**
 * The theme's light for what draws without a composition at hand (the kit's focus, [cinemaGlass]): set by [Board] as the
 * look changes, the one theme on the screen.
 */
object FocusLight {
    @Volatile
    var color: Color = Color(Theme.PENUMBRA.accent)
}

/**
 * Where a selection's line runs: along the piece's foot (tabs, the menu's places) or down its left side (a list's rows);
 * along its top, the glass's fine line of light from above.
 */
enum class Edge { BOTTOM, LEFT, TOP }

/** The selection's line's width, in board pixels. */
const val EDGE_LINE = 3

/**
 * The selection's line, [EDGE_LINE] px in [color] at [alpha], along [edge] of a rounded piece of [radius]: the piece's
 * shape less itself moved in by the line's width, so the line runs round the corners and thins as they turn, as CSS's
 * inset box-shadow draws it.
 */
fun DrawScope.edgeLine(radius: Float, edge: Edge, color: Color, alpha: Float = 1f, width: Float = EDGE_LINE.dp.toPx()) {
    if (alpha <= .01f || size.width <= 0f || size.height <= 0f) return
    drawPath(edgePath(size, radius, edge, width), color, alpha = alpha)
}

/** [edgeLine]'s shape: a piece of [size] and [radius] less itself moved in by [width] from [edge]. */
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
const val RISE_CARD = 4
const val GROW_PIECE = 4
const val GROW_KEY = 2
const val GROW_ROW = 3
/** What a focused piece leaves clear between it and its neighbour at full growth, in board pixels. */
const val ROOM = 8

/** The gaps between neighbours that grow: twice their growth and [ROOM] (look.md 6). */
object Gaps {
    /** Two cards of a row or a grid. */
    const val CARDS = 2 * GROW_CARD + ROOM
    /** Two buttons, pills or chips. */
    const val PIECES = 2 * GROW_PIECE + ROOM
    /** Two of Buscar's keys. */
    const val KEYS = 2 * GROW_KEY + ROOM
}

/** A focused piece's corner radius at [p] (0 to 1): its own [radius], rounded further by [grow]'s [Grow.round]. */
fun focusRadius(radius: Float, p: Float, grow: Grow): Float = radius + grow.round * p * Motion.moves

/** A focused piece's words' weight at [p] (0 to 1): its own [weight], heavier by [grow]'s [Grow.weight]. */
fun focusWeight(weight: Int, p: Float, grow: Grow): Int = weight + (grow.weight * p).roundToInt()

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
 * The frame of light round a focused piece, at [p] (0 to 1; [strength] less for a list's rows, which stand close): a
 * faint, tight glow of the theme's [light] hugging its whole outline, even on every side (about 10 out, 5 blur, 26 %: the
 * rim does the work, [focusEdge]), a fine white ring just outside its edge (1 px, 18 %), and its lift under it, one soft,
 * short shadow as large as the piece ([liftDepth], Nocte's one level for a focus: [Depth]). Never a light thrown under it: its light on the floor read «como de escaparate», and
 * light anywhere but the focus and the one main action takes the premium away («no uses luz de manera excesiva», the
 * household, 28 December 2026). All baked
 * and drawn stretched, round as the piece is, and kept off the piece itself (its shape, [radius]'s corners, [inset] in
 * from this draw's edge where it sits in a pad, is clipped out): they never tint its glass or its picture. [focusEdge]
 * lights its edge, over it.
 */
fun DrawScope.focusGlow(light: Color, p: Float, strength: Float = 1f, inset: Float = 0f, radius: Float = 0f) {
    val alpha = (p * strength).coerceIn(0f, 1f)
    if (alpha <= .01f || size.width <= 2 * inset || size.height <= 2 * inset) return
    val piece = Rect(inset, inset, size.width - inset, size.height - inset)
    val r = (radius - inset).coerceAtLeast(0f)
    val shape = Path().apply { addRoundRect(RoundRect(piece, CornerRadius(r))) }
    clipPath(shape, ClipOp.Difference) {
        liftDepth(piece, r, alpha)
        val out = 1.dp.toPx()
        softRect(piece.inflate(out), 5.dp.toPx(), light, .26f * alpha, r + out)
        val hair = 1.dp.toPx()
        drawRoundRect(Color.White, topLeft = Offset(piece.left - hair / 2, piece.top - hair / 2),
            size = Size(piece.width + hair, piece.height + hair), cornerRadius = CornerRadius(r + hair / 2),
            style = Stroke(hair), alpha = .18f * alpha)
    }
}

/**
 * A focused piece's lit edge and its sheen, drawn over it (its picture, its glass and words): a line 2 px inside its edge
 * in the theme's [light] at 92 %, and a subtle sheen of white across its top left at 118° (20 %, 6 % at 22 %, gone at 40 %), both
 * coming in with [p]. [radius] its corners, [inset] in from this draw's edge where the piece sits in a pad. [focusGlow]
 * casts the rest round it.
 */
fun DrawScope.focusEdge(p: Float, radius: Float = 0f, inset: Float = 0f, light: Color = FocusLight.color, strength: Float = 1f) {
    val alpha = (p * strength).coerceIn(0f, 1f)
    if (alpha <= .01f || size.width <= 2 * inset || size.height <= 2 * inset) return
    val piece = Rect(inset, inset, size.width - inset, size.height - inset)
    val r = (radius - inset).coerceAtLeast(0f)
    // CSS's 118°: the line from the top left down to the right, as long as the box needs
    val reach = .883f * piece.width + .469f * piece.height
    val from = Offset(piece.center.x - .4415f * reach, piece.center.y - .2345f * reach)
    val to = Offset(piece.center.x + .4415f * reach, piece.center.y + .2345f * reach)
    drawRoundRect(Brush.linearGradient(*SHEEN, start = from, end = to), topLeft = piece.topLeft, size = piece.size,
        cornerRadius = CornerRadius(r), alpha = alpha)
    val line = 2.dp.toPx()
    drawRoundRect(light, topLeft = Offset(piece.left + line / 2, piece.top + line / 2),
        size = Size(piece.width - line, piece.height - line), cornerRadius = CornerRadius((r - line / 2).coerceAtLeast(0f)),
        style = Stroke(line), alpha = .92f * alpha)
}

private val SHEEN = arrayOf(0f to Color.White.copy(alpha = .20f), .22f to Color.White.copy(alpha = .06f), .40f to Color.Transparent)

/**
 * The chosen one among choices, at rest (the rail's place, a chip's choice, an option's): a quiet rounded border, 1.5 px of
 * white at 30 %, over a white fill of 5 %, and no light, so it never reads as a second focus beside the lit frame (the
 * household, 28 December 2026: «me gustaba más lo del bordecito con los bordes redondeados»). [alpha] fades it as the
 * focus comes to the same piece.
 */
fun DrawScope.chosenFrame(radius: Float, alpha: Float = 1f) {
    if (alpha <= .01f || size.width <= 0f || size.height <= 0f) return
    val w = 1.5.dp.toPx()
    drawRoundRect(CHOSEN_FILL, cornerRadius = CornerRadius(radius), alpha = alpha)
    drawRoundRect(CHOSEN_LINE, topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius((radius - w / 2).coerceAtLeast(0f)), style = Stroke(w), alpha = alpha)
}

private val CHOSEN_FILL = Color(0x0DFFFFFF)
private val CHOSEN_LINE = Color(0x4DFFFFFF)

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
    val sx = intArrayOf(0, corner, side - corner, side)
    for (i in 0..2) for (j in 0..2) {
        val dw = (xs[i + 1] - xs[i]).roundToInt()
        val dh = (ys[j + 1] - ys[j]).roundToInt()
        if (dw <= 0 || dh <= 0) continue
        drawImage(picture, srcOffset = IntOffset(sx[i], sx[j]), srcSize = IntSize(sx[i + 1] - sx[i], sx[j + 1] - sx[j]),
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
    /** The coarsest picture: its blur a quarter of the finest's, round enough for a round piece of 400 under the focus's glow. */
    private const val MOST_COARSE = 4

    private val pictures = HashMap<Int, ImageBitmap>()
    private val tints = HashMap<Color, ColorFilter>()

    /** How much coarser the picture for a corner of [round] (in the finest pictures' pixels) is baked: 1 where they hold it. */
    fun coarseness(round: Float): Int = kotlin.math.ceil(round / MOST_ROUND).toInt().coerceIn(1, MOST_COARSE)

    /** The margin past the square of a picture baked [coarse] times coarser: three of its blur. */
    fun margin(coarse: Int = 1): Int = MARGIN / coarse

    /** A corner's part of the picture for corners of [round]: the margin, and the blur's falloff inside or the round. */
    fun corner(round: Int, coarse: Int = 1): Int = margin(coarse) + maxOf(round, margin(coarse))

    fun picture(round: Int, coarse: Int = 1): ImageBitmap = synchronized(pictures) {
        pictures.getOrPut(round * (MOST_COARSE + 1) + coarse) {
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

/**
 * The glass's film grain, the premium sketch's (its noise blended in soft light at 14 % over the smoked glass): fine noise
 * over every glass piece and app tile, about one level of 255 either way, so it is felt and never seen as texture, nor as
 * blocks at the TV's 2x. The TV's first grain, five times as strong over a lighter glass, read «extremadamente rara e
 * intrusiva» (the household, 28 December 2026). Baked once; its brush is one for the whole app.
 */
object Grain {
    private const val SIDE = 128
    /**
     * How strong its specks are at most, the light ones and the dark: soft light moves a dark glass less down than up,
     * and a dark speck darkens it less than a light one lightens it.
     */
    private const val LIGHT = .016f
    private const val DARK = .04f

    val brush: ShaderBrush by lazy {
        val bitmap = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(SIDE * SIDE)
        // A fixed seed: the same grain on every run, nothing moves
        val random = java.util.Random(28_12_2026L)
        for (i in pixels.indices) {
            // Two draws summed: a softer grain than white noise, most specks faint
            val v = (random.nextFloat() + random.nextFloat()) - 1f
            val a = (kotlin.math.abs(v) * (if (v >= 0f) LIGHT else DARK) * 255f).roundToInt().coerceIn(0, 255)
            pixels[i] = if (v >= 0f) android.graphics.Color.argb(a, 255, 255, 255) else android.graphics.Color.argb(a, 0, 0, 0)
        }
        bitmap.setPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE)
        bitmap.prepareToDraw()
        ShaderBrush(ImageShader(bitmap.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
    }
}

/** The grain over a rounded piece of this draw's size, at [alpha]. */
fun DrawScope.grain(radius: Float, alpha: Float = 1f) {
    if (alpha <= .01f) return
    drawRoundRect(Grain.brush, cornerRadius = CornerRadius(radius), alpha = alpha)
}

/** A rounded rectangle of [size] at [at], with a corner [radius]: the shape of every Nocte piece. */
internal fun roundRect(at: Offset, size: Size, radius: Float) =
    RoundRect(at.x, at.y, at.x + size.width, at.y + size.height, CornerRadius(radius))
