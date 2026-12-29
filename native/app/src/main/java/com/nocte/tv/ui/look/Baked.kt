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
     * The hero's three scrims over its backdrop (docs/redesign: .scrim-l, .scrim-b, .scrim-t), the
     * backdrop 1920x800 at the top: from the left, from the bottom into the page's ground, and a light
     * one under the clock.
     */
    fun heroScrims(look: Look, scale: Float): ImageBitmap = scrims(look, scale, 800, 380)

    /**
     * A title's page's scrims (docs/redesign: Pelicula, its backdrop 900 high and the bottom scrim from
     * 470; Serie, 860 and from 300, as its episodes sit lower over the picture).
     */
    fun pageScrims(look: Look, scale: Float, series: Boolean): ImageBitmap =
        if (series) scrims(look, scale, 860, 300) else scrims(look, scale, 900, 470)

    /** En directo's scrims (docs/redesign: Directo, its backdrop 720 high and the bottom scrim from 200). */
    fun liveScrims(look: Look, scale: Float): ImageBitmap = scrims(look, scale, 720, 200)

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

    /**
     * A title's made cover's ground ([MadeCoverArt]): its night tone, [liveTone]'s, and over its lower part the shade its
     * words are read on ([Look.Cover.shade], deepening to the foot), one picture: no gradient drawn live on a card.
     */
    fun madeCover(tone: Int, w: Int, h: Int, scale: Float): ImageBitmap = cached("madecover-$tone-$w-$h-$scale") {
        val width = size(w.toFloat(), scale)
        val height = size(h.toFloat(), scale)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        paintTone(canvas, tone, width, height)
        val shade = Look.Cover.shade
        val stops = intArrayOf(Color.Transparent.toArgb(), Color.Transparent.toArgb(),
            shade.copy(alpha = shade.alpha * .7f).toArgb(), shade.toArgb())
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint(Paint.DITHER_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, height.toFloat(), stops, floatArrayOf(0f, .36f, .72f, 1f), Shader.TileMode.CLAMP)
        })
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

    /**
     * A channel's mark where it has no logo (docs/redesign: Guia's and DirectoReproductor's .lg): its tone's light and
     * middle stops at 140 degrees, [side] board pixels square with [radius] corners.
     */
    fun liveMark(tone: Int, side: Int, radius: Int, scale: Float): ImageBitmap = cached("livemark-$tone-$side-$radius-$scale") {
        val px = size(side.toFloat(), scale)
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val stops = Look.Live.tone(tone)
        // CSS's 140 degrees: towards the bottom right, a little more down than across
        val rad = Math.toRadians(140.0)
        val dx = sin(rad).toFloat()
        val dy = -cos(rad).toFloat()
        val length = kotlin.math.abs(px * dx) + kotlin.math.abs(px * dy)
        val c = px / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        paint.shader = LinearGradient(c - dx * length / 2, c - dy * length / 2, c + dx * length / 2, c + dy * length / 2,
            stops[0].toArgb(), stops[1].toArgb(), Shader.TileMode.CLAMP)
        val r = radius * scale
        Canvas(bitmap).drawRoundRect(RectF(0f, 0f, px.toFloat(), px.toFloat()), r, r, paint)
        bitmap
    }

    /** How far the live dot's picture reaches past the dot on each side, in board pixels: its glow. */
    const val LIVE_DOT_PAD = 8

    /** The live chip's red dot, 8 px, with its glow (docs/redesign: .live i, box-shadow 0 0 8px), [LIVE_DOT_PAD] round it. */
    fun liveDot(scale: Float): ImageBitmap = cached("livedot-$scale") {
        val side = size(8f + 2 * LIVE_DOT_PAD, scale)
        val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val c = side / 2f
        val glow = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        glow.color = Look.Live.dot.toArgb()
        // CSS blur 8 is a sigma of 4 (Baked.shadow's conversion)
        val sigma = 4f * scale
        if (sigma > .5f) glow.maskFilter = BlurMaskFilter((sigma - .5f) / .57735f, BlurMaskFilter.Blur.NORMAL)
        canvas.drawCircle(c, c, 4f * scale, glow)
        canvas.drawCircle(c, c, 4f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Look.Live.dot.toArgb() })
        bitmap
    }

    /** The left scrim over [backdrop] board pixels, the bottom one from [bottomFrom] to 4 px past it. */
    private fun scrims(look: Look, scale: Float, backdrop: Int, bottomFrom: Int): ImageBitmap =
        cached("scrims-${look.theme}-$scale-$backdrop-$bottomFrom") {
            val width = size(1920f, scale)
            val height = size(backdrop + 4f, scale)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val g = look.ground
            val paint = Paint(Paint.DITHER_FLAG)
            fun c(alpha: Float) = g.copy(alpha = alpha).toArgb()
            paint.shader = LinearGradient(0f, 0f, 1320f * scale, 0f, intArrayOf(c(.92f), c(.90f), c(.78f), c(0f)),
                floatArrayOf(0f, 640f / 1320f, 900f / 1320f, 1f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, width.toFloat(), backdrop * scale, paint)
            paint.shader = LinearGradient(0f, (backdrop + 4f) * scale, 0f, bottomFrom * scale, intArrayOf(c(1f), c(.86f), c(0f)),
                floatArrayOf(0f, .30f, 1f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, bottomFrom * scale, width.toFloat(), height.toFloat(), paint)
            paint.shader = LinearGradient(0f, 0f, 0f, 170f * scale, c(.55f), c(0f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, width.toFloat(), 170f * scale, paint)
            bitmap
        }

    /**
     * A page's top once its rows have the focus (docs/redesign: PeliculaFilas): the risen backdrop
     * darkening into the ground over 520 px, from .2 at the top to .6 at 55 % and whole at the bottom.
     * One column of pixels, stretched across.
     */
    fun pageTopShade(look: Look, scale: Float): ImageBitmap = cached("pagetop-${look.theme}-$scale") {
        val height = size(520f, scale)
        val bitmap = Bitmap.createBitmap(1, height, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.DITHER_FLAG)
        val g = look.ground
        paint.shader = LinearGradient(0f, 0f, 0f, height.toFloat(),
            intArrayOf(g.copy(alpha = .2f).toArgb(), g.copy(alpha = .6f).toArgb(), g.toArgb()),
            floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP)
        Canvas(bitmap).drawRect(0f, 0f, 1f, height.toFloat(), paint)
        bitmap
    }

    /**
     * The folded rail's shade, under its icons alone (the household, 29 December 2026: no glass until it opens): near
     * black from the screen's left, 50 % at the edge, 36 % past the icons, 12 % at the rail's width and gone before the
     * screens' gutter, so it never darkens their pieces. One row of pixels, stretched down.
     */
    fun railShade(scale: Float): ImageBitmap = cached("railshade-$scale") {
        val width = size(RAIL_SHADE_W, scale)
        val bitmap = Bitmap.createBitmap(width, 1, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.DITHER_FLAG)
        fun ink(alpha: Float) = Color(0xFF06070A).copy(alpha = alpha).toArgb()
        paint.shader = LinearGradient(0f, 0f, width.toFloat(), 0f, intArrayOf(ink(.5f), ink(.36f), ink(.12f), ink(0f)),
            floatArrayOf(0f, 76f / RAIL_SHADE_W, 112f / RAIL_SHADE_W, 1f), Shader.TileMode.CLAMP)
        Canvas(bitmap).drawRect(0f, 0f, width.toFloat(), 1f, paint)
        bitmap
    }

    /**
     * The rail's shadow beside its right edge, a panel's over the artwork at the ambient depth's level ([Depth]): 22 % at
     * the edge, 6 % 30 px out, gone by 64. One row of pixels, stretched down.
     */
    fun railShadow(scale: Float): ImageBitmap = cached("railshadow-$scale") {
        val width = size(RAIL_SHADOW_W, scale)
        val bitmap = Bitmap.createBitmap(width, 1, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.DITHER_FLAG)
        fun ink(alpha: Float) = Color.Black.copy(alpha = alpha).toArgb()
        paint.shader = LinearGradient(0f, 0f, width.toFloat(), 0f, intArrayOf(ink(.22f), ink(.065f), ink(.015f), ink(0f)),
            floatArrayOf(0f, 30f / 64f, 48f / 64f, 1f), Shader.TileMode.CLAMP)
        Canvas(bitmap).drawRect(0f, 0f, width.toFloat(), 1f, paint)
        bitmap
    }

    /** How wide the rail's shadow and its folded shade reach, in board pixels. */
    private const val RAIL_SHADOW_W = 64f
    private const val RAIL_SHADE_W = 156f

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

    /**
     * The light on a focused card: a sheen from its top left corner (118 degrees, 34 % to nothing at
     * 40 %), a brighter top edge and a faint rim (docs/redesign: .card.f::after).
     */
    fun sheen(w: Int, h: Int, radius: Int, scale: Float, angle: Float = 118f, strength: Float = .34f): ImageBitmap =
        cached("sheen-$w-$h-$radius-$angle-$strength-$scale") {
            val width = size(w.toFloat(), scale)
            val height = size(h.toFloat(), scale)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val r = radius * scale
            val outline = Path().apply { addRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), r, r, Path.Direction.CW) }
            canvas.clipPath(outline)
            // CSS's gradient line for an angle: through the centre, as long as the box's projection on it
            val rad = Math.toRadians(angle.toDouble())
            val dx = sin(rad).toFloat()
            val dy = -cos(rad).toFloat()
            val length = kotlin.math.abs(width * dx) + kotlin.math.abs(height * dy)
            val cx = width / 2f
            val cy = height / 2f
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
            val white = Color.White
            paint.shader = LinearGradient(cx - dx * length / 2, cy - dy * length / 2, cx + dx * length / 2, cy + dy * length / 2,
                intArrayOf(white.copy(alpha = strength).toArgb(), white.copy(alpha = strength * .29f).toArgb(), white.copy(alpha = 0f).toArgb()),
                floatArrayOf(0f, .22f, .40f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            // The top edge's light: the outline less itself moved a pixel down
            val lower = Path().apply { addRoundRect(RectF(0f, scale, width.toFloat(), height + scale), r, r, Path.Direction.CW) }
            val edge = Path(outline).apply { op(lower, Path.Op.DIFFERENCE) }
            canvas.drawPath(edge, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = white.copy(alpha = .55f).toArgb() })
            val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = scale
                color = white.copy(alpha = .10f).toArgb()
            }
            canvas.drawRoundRect(RectF(scale / 2, scale / 2, width - scale / 2, height - scale / 2), r, r, rim)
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

    /**
     * Glass.Panel's sheen down a pane ([glassFinish]): light at its top, gone by its middle, a little again at
     * its foot, as strong as [strength] (the pane's finish), a column of pixels stretched over the pane as it draws
     * ([StretchBrush]), dithered. Live, its five stops were a gradient shader over every pixel of glass each frame: Ajustes'
     * sheet, most of the screen, and Inicio's dock and its tiles (the TV, 14 December 2026).
     */
    fun glassSheen(strength: Float): ImageBitmap = cached("glass-sheen-$strength") {
        fun white(alpha: Float) = Color.White.copy(alpha = (alpha * strength).coerceIn(0f, 1f)).toArgb()
        val bitmap = Bitmap.createBitmap(1, SHEEN_H, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.DITHER_FLAG)
        paint.shader = LinearGradient(0f, 0f, 0f, SHEEN_H.toFloat(),
            intArrayOf(white(.17f), white(.04f), 0x00FFFFFF, white(.02f), white(.07f)),
            floatArrayOf(0f, .22f, .48f, .84f, 1f), Shader.TileMode.CLAMP)
        Canvas(bitmap).drawRect(0f, 0f, 1f, SHEEN_H.toFloat(), paint)
        bitmap
    }

    /** The baked sheen's pixels down a pane: enough for a sheet's whole height to read as smooth. */
    private const val SHEEN_H = 256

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
