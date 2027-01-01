package com.nocte.tv.ui.look

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/** One CSS box-shadow: its offset down, blur, spread and colour, in board pixels. */
data class Shadow(val dy: Float, val blur: Float, val spread: Float, val color: Color)

/**
 * What the boards draw with gradients, blurs and shadows, drawn once on the CPU into pictures at the
 * screen's own pixels and then only copied: on the Streamer a full-screen gradient shader costs about
 * 30 ms a frame (native/docs/spike.md), a picture almost nothing. Each picture is kept by its key.
 */
object Baked {
    private val cache = HashMap<String, ImageBitmap>()

    @Synchronized
    private fun cached(key: String, make: () -> Bitmap): ImageBitmap =
        cache.getOrPut(key) { make().also { it.prepareToDraw() }.asImageBitmap() }

    /** Pixels for [px] board pixels at [scale] (device pixels per board pixel). */
    private fun size(px: Float, scale: Float) = (px * scale).toInt().coerceAtLeast(1)

    /**
     * A channel's tone where no picture of what is on is drawn (docs/redesign: Directo's .neutral): CSS's
     * radial-gradient(120% 140% at 85% 10%, light 0%, middle 42%, dark 100%) over [w] x [h] board pixels, square-cornered
     * (a card clips it to its own corners). Directo's hero draws it 1920 x 720 under its scrims.
     */
    fun liveTone(tone: Int, w: Int, h: Int, scale: Float): ImageBitmap = cached("livetone-$tone-$w-$h-$scale") {
        val width = size(w.toFloat(), scale)
        val height = size(h.toFloat(), scale)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        paintTone(Canvas(bitmap), tone, width, height)
        bitmap
    }

    /** [tone]'s gradient over [width] x [height] pixels: the light at the top right, into the dark (Directo's .neutral). */
    private fun paintTone(canvas: Canvas, tone: Int, width: Int, height: Int) {
        val stops = Look.Live.tone(tone)
        val cx = width * .85f
        val cy = height * .10f
        val rx = width * 1.2f
        val ry = height * 1.4f
        val gradient = android.graphics.RadialGradient(cx, cy, rx, stops.map { it.toArgb() }.toIntArray(),
            floatArrayOf(0f, .42f, 1f), Shader.TileMode.CLAMP)
        gradient.setLocalMatrix(android.graphics.Matrix().apply { setScale(1f, ry / rx, cx, cy) })
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint(Paint.DITHER_FLAG).apply { shader = gradient })
    }

    /** How far a shadow picture reaches past its shape on each side, in board pixels. */
    const val SHADOW_PAD = 100

    /** A rounded shape's shadows (CSS box-shadow, several), drawn [SHADOW_PAD] past the shape. */
    fun shadow(w: Int, h: Int, radius: Int, shadows: List<Shadow>, scale: Float): ImageBitmap =
        cached("shadow-$w-$h-$radius-${shadows.hashCode()}-$scale") {
            val pad = SHADOW_PAD
            val bitmap = Bitmap.createBitmap(size((w + 2f * pad), scale), size((h + 2f * pad), scale), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            for (shadow in shadows) {
                // CSS blur is twice the Gaussian's sigma; Skia turns a blur radius r into sigma 0.57735 r + 0.5
                val sigma = shadow.blur / 2f * scale
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
                paint.color = shadow.color.toArgb()
                if (sigma > 0.5f) paint.maskFilter = BlurMaskFilter((sigma - 0.5f) / 0.57735f, BlurMaskFilter.Blur.NORMAL)
                val inset = -shadow.spread
                val rect = RectF((pad + inset) * scale, (pad + inset + shadow.dy) * scale, (pad + w - inset) * scale,
                    (pad + h - inset + shadow.dy) * scale)
                val r = (radius - inset).coerceAtLeast(0f) * scale
                canvas.drawRoundRect(rect, r, r, paint)
            }
            bitmap
        }

    /** How far the library mark's picture reaches past its square on each side, in board pixels: its shadow. */
    const val MARK_PAD = 16

    /**
     * The library's mark on what Jellyfin has: a quiet chip of smoked glass in a card's corner, [side] board pixels square
     * with 10 px corners, and in it a solid white house (Phosphor's, the kit's icons) about [letter] px across: what is
     * yours, at home. No letter and no star: Nocte stamps no brand on what it shows (the household, 28 December 2026). The
     * glass is rgba(12,13,18,.58) under a sheen at 160 degrees (.22 to .04), its top edge lit (inset 0 1px 0, .32) inside
     * a rim (.12), lifted by a shadow outside it (0 3px 10px, .4); [look] and [face] are kept for its callers, nothing of
     * theirs is drawn now. One picture, [MARK_PAD] past the square on each side (place it with
     * [drawLibraryMark]), as a card made of four nodes cost the Streamer frames while a held key ran along a row
     * (8 December 2026). The board's blur of the art behind the glass is not drawn: a picture cannot.
     */
    @Suppress("UNUSED_PARAMETER")
    fun libraryMark(look: Look, scale: Float, face: Typeface, side: Int = 34, letter: Int = 23): ImageBitmap =
        cached("mark-$scale-$side-$letter") {
            val pad = MARK_PAD * scale
            val s = side * scale
            val px = size(side + 2f * MARK_PAD, scale)
            val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.translate(pad, pad)
            val r = 10f * scale
            val whole = RectF(0f, 0f, s, s)
            val outline = Path().apply { addRoundRect(whole, r, r, Path.Direction.CW) }
            // The shadow outside the square only: CSS clips an outer box-shadow to the box's outside
            canvas.save()
            canvas.clipOutPath(outline)
            val shadow = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
            shadow.color = Look.Mark.shadow.toArgb()
            shadowBlur(shadow, 10f, scale)
            canvas.drawRoundRect(RectF(0f, 3f * scale, s, s + 3f * scale), r, r, shadow)
            canvas.restore()
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
            paint.color = Look.Mark.ground.toArgb()
            canvas.drawRoundRect(whole, r, r, paint)
            paint.shader = cssLinear(160f, s, s, Look.Mark.sheenTop, Look.Mark.sheenBottom)
            canvas.drawRoundRect(whole, r, r, paint)
            paint.shader = null
            // The top edge's light: the outline less itself moved a pixel down; then the rim, a pixel inside
            val lower = Path().apply { addRoundRect(RectF(0f, scale, s, s + scale), r, r, Path.Direction.CW) }
            paint.color = Look.Mark.topLine.toArgb()
            canvas.drawPath(Path(outline).apply { op(lower, Path.Op.DIFFERENCE) }, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = scale
            paint.color = Look.Mark.rim.toArgb()
            canvas.drawRoundRect(RectF(scale / 2, scale / 2, s - scale / 2, s - scale / 2), r - scale / 2, r - scale / 2, paint)
            paint.style = Paint.Style.FILL
            // A house, solid and white, [letter] across, in the middle: what is yours, at home (Phosphor's, the kit's set)
            val icon = letter * HOUSE_SHARE * scale
            val house = Path()
            for (data in Glyphs.home.split('|')) house.addPath(androidx.core.graphics.PathParser.createPathFromPathData(data))
            house.transform(android.graphics.Matrix().apply {
                setScale(icon / GLYPH_VIEW, icon / GLYPH_VIEW)
                postTranslate((s - icon) / 2f, (s - icon) / 2f)
            })
            paint.color = Look.Mark.letter.toArgb()
            canvas.drawPath(house, paint)
            bitmap
        }

    /** The house's size against the mark's old letter, and the glyphs' own square (Phosphor's 256). */
    private const val HOUSE_SHARE = .82f
    private const val GLYPH_VIEW = 256f

    /** CSS's blur of a shadow, [length] board pixels: a Gaussian of half that, as Skia takes a blur radius. */
    private fun shadowBlur(paint: Paint, length: Float, scale: Float) {
        val sigma = length / 2f * scale
        if (sigma > .5f) paint.maskFilter = BlurMaskFilter((sigma - .5f) / .57735f, BlurMaskFilter.Blur.NORMAL)
    }

    /** CSS's linear-gradient([angle]deg) over a [w] x [h] box: its line through the middle, as long as the box's projection on it. */
    private fun cssLinear(angle: Float, w: Float, h: Float, from: Color, to: Color): LinearGradient {
        val rad = Math.toRadians(angle.toDouble())
        val dx = sin(rad).toFloat()
        val dy = -cos(rad).toFloat()
        val length = kotlin.math.abs(w * dx) + kotlin.math.abs(h * dy)
        return LinearGradient(w / 2 - dx * length / 2, h / 2 - dy * length / 2, w / 2 + dx * length / 2, h / 2 + dy * length / 2,
            from.toArgb(), to.toArgb(), Shader.TileMode.CLAMP)
    }

    /** The side, in pixels, a wash's picture is asked for at ([wash]): a few dozen are all its blur keeps. */
    const val WASH_SIDE = 64
    /** How many titles' washes are kept: a walk along a row of titles without backdrops comes back to them. */
    private const val WASHES = 24
    private val washes = object : android.util.LruCache<String, ImageBitmap>(WASHES) {}

    /** The wash kept for [key], if made. */
    fun washed(key: String): ImageBitmap? = washes.get(key)

    /**
     * A title's stand-in backdrop where it has none of its own (the hero, a page): its card's picture, [small] (at most
     * [WASH_SIDE] square), blurred three times by a box of two pixels both ways and its colours a quarter of the way to
     * their grey, so it reads as the title's light rather than a picture; drawn stretched over the backdrop's place,
     * smooth as the GPU scales it. Made once on the CPU and kept by [key].
     */
    fun wash(key: String, small: Bitmap): ImageBitmap {
        washed(key)?.let { return it }
        val software = if (small.config == Bitmap.Config.ARGB_8888) small else small.copy(Bitmap.Config.ARGB_8888, false)
        val w = software.width
        val h = software.height
        val pixels = IntArray(w * h)
        software.getPixels(pixels, 0, w, 0, 0, w, h)
        repeat(3) {
            boxBlur(pixels, w, h, horizontal = true)
            boxBlur(pixels, w, h, horizontal = false)
        }
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val grey = (r * 30 + g * 59 + b * 11) / 100
            pixels[i] = (0xFF shl 24) or ((r + (grey - r) / 4) shl 16) or ((g + (grey - g) / 4) shl 8) or (b + (grey - b) / 4)
        }
        val made = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).also { it.prepareToDraw() }.asImageBitmap()
        washes.put(key, made)
        return made
    }

    /** One pass of a box blur two pixels each side, along rows or columns, the edges held. */
    private fun boxBlur(pixels: IntArray, w: Int, h: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val length = if (horizontal) w else h
        val line = IntArray(length)
        for (l in 0 until lines) {
            for (i in 0 until length) line[i] = pixels[if (horizontal) l * w + i else i * w + l]
            for (i in 0 until length) {
                var r = 0
                var g = 0
                var b = 0
                for (d in -WASH_BLUR..WASH_BLUR) {
                    val c = line[(i + d).coerceIn(0, length - 1)]
                    r += (c shr 16) and 0xFF
                    g += (c shr 8) and 0xFF
                    b += c and 0xFF
                }
                val n = 2 * WASH_BLUR + 1
                pixels[if (horizontal) l * w + i else i * w + l] = (0xFF shl 24) or ((r / n) shl 16) or ((g / n) shl 8) or (b / n)
            }
        }
    }

    private const val WASH_BLUR = 2

    /** The dark under a card's logo and bar: its bottom 62 %, from 78 % to nothing (docs/redesign: .shade). */
    fun shade(shape: CardShape, scale: Float): ImageBitmap = cached("shade-${shape.name}-$scale") {
        val height = size(shape.h * .62f, scale)
        val bitmap = Bitmap.createBitmap(1, height, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.DITHER_FLAG)
        paint.shader = LinearGradient(0f, height.toFloat(), 0f, 0f, Look.Dark.shade.toArgb(), 0, Shader.TileMode.CLAMP)
        Canvas(bitmap).drawRect(0f, 0f, 1f, height.toFloat(), paint)
        bitmap
    }
}

/** Draws [mark] (a [Baked.libraryMark]) with its square's top left at ([x], [y]) board pixels: the picture reaches past it. */
fun DrawScope.drawLibraryMark(mark: ImageBitmap, x: Float = 12f, y: Float = 12f) {
    drawImage(mark, topLeft = Offset((x - Baked.MARK_PAD).dp.toPx(), (y - Baked.MARK_PAD).dp.toPx()))
}

/**
 * Ajustes › Subtítulos' sample's still frame, baked (a picture, never a piece): the sky bright down to the horizon, the
 * low sun and its glint on a dark sea.
 */
fun subtitleStill(width: Int, height: Int): androidx.compose.ui.graphics.ImageBitmap {
    val scene = Look.SubtitleScene
    val bitmap = android.graphics.Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val w = width.toFloat()
    val h = height.toFloat()
    val horizon = h * .56f
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.DITHER_FLAG)
    paint.shader = android.graphics.LinearGradient(0f, 0f, 0f, horizon, scene.skyTop.toArgb(), scene.skyLow.toArgb(), android.graphics.Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, w, horizon, paint)
    paint.shader = android.graphics.LinearGradient(0f, horizon, 0f, h, scene.seaTop.toArgb(), scene.seaLow.toArgb(), android.graphics.Shader.TileMode.CLAMP)
    canvas.drawRect(0f, horizon, w, h, paint)
    // The sun low over the water, a little right of the middle, under the lines' first words
    val sunX = w * .56f
    paint.shader = android.graphics.RadialGradient(sunX, horizon, h * .62f, intArrayOf(scene.sun.toArgb(), scene.glow.toArgb(), scene.clear.toArgb()),
        floatArrayOf(0f, .18f, 1f), android.graphics.Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, w, horizon, paint)
    // Its glint, a band of light on the sea
    paint.shader = android.graphics.LinearGradient(sunX - h * .5f, 0f, sunX + h * .5f, 0f,
        intArrayOf(scene.clear.toArgb(), scene.glint.toArgb(), scene.clear.toArgb()), null, android.graphics.Shader.TileMode.CLAMP)
    canvas.drawRect(sunX - h * .5f, horizon, sunX + h * .5f, h, paint)
    return bitmap.asImageBitmap()
}
