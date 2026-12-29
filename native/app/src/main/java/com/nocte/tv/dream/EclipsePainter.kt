package com.nocte.tv.dream

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import com.nocte.tv.dream.EclipseSky.CLOUDS
import com.nocte.tv.dream.EclipseSky.DRIFT
import com.nocte.tv.dream.EclipseSky.DROPS
import com.nocte.tv.dream.EclipseSky.FLAKES
import com.nocte.tv.dream.EclipseSky.FLIES
import com.nocte.tv.dream.EclipseSky.GLINTS
import com.nocte.tv.dream.EclipseSky.H
import com.nocte.tv.dream.EclipseSky.R
import com.nocte.tv.dream.EclipseSky.RINGS
import com.nocte.tv.dream.EclipseSky.SHORE
import com.nocte.tv.dream.EclipseSky.STARS
import com.nocte.tv.dream.EclipseSky.STREAMERS
import com.nocte.tv.dream.EclipseSky.W
import com.nocte.tv.dream.EclipseSky.wrap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Eclipse's frame, as its sketch renders it (native/docs/brand/eclipse.html), from a [EclipseBake]'s pictures: the sky; the
 * stars, a shooting star now and then; the eclipse with its halo and, deep in the night, its corona; the clouds, tinted
 * and lit round the eclipse; the ridges from far to near, swaying, with the mist between them; the lake, everything above
 * the shore upside down and stirred, under its veil; the eclipse's glitter on the water; the shore's mist; the weather's
 * effects (snow, rain and its rings, petals, leaves, fireflies, motes) where they are on; fog; a quiet vignette. Drawn in
 * the sketch's own units (1920 by 1080), stretched to the screen.
 *
 * The reflection is the upper part drawn again upside down, each pair of rows moved by the ripple: on a live screen
 * from Android 13 an AGSL shader over the upper part's display list (one pass); below it, strips of the same display list
 * clipped and moved; on a still (the PC's shots, any canvas not on the GPU) the sketch's own pairs of rows, from a picture
 * of the upper part.
 */
internal class EclipsePainter(private val still: EclipseStill) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sparkle = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
    private val pictures = Paint(Paint.FILTER_BITMAP_FLAG)
    private val brighten = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val mist = Paint(Paint.FILTER_BITMAP_FLAG)
    private val mistShader = BitmapShader(still.mist, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP).also { mist.shader = it }
    private val rain = Path()
    private val box = RectF()
    private val rows = Rect()
    private val move = Matrix()

    /** The bake the clouds' and the mist's paints are for: made again only as a new bake comes. */
    private var made: EclipseBake? = null
    private val cloudShaders = ArrayList<BitmapShader>(3)
    private val cloudPaints = ArrayList<Paint>(3)

    /** The upper part, on the GPU: one display list drawn as itself and again as its reflection. */
    private var upper: RenderNode? = null
    private var water: Water? = null
    /** The upper part as a picture, for a still. */
    private var band: Bitmap? = null

    /**
     * The frame at [t] seconds of the scene's time, [width] by [height] px: [effects] the weather's particles, [less]
     * (Menos animaciones) no sway; [live] on the TV, where the canvas is the GPU's.
     */
    fun draw(canvas: Canvas, width: Float, height: Float, bake: EclipseBake, t: Float, effects: Boolean, less: Boolean, live: Boolean) {
        prepare(bake)
        val sx = width / W
        val sy = height / H
        val now = Moment(t, if (less) 0f else EclipseSky.drift(t), EclipseSky.wind(t), EclipseSky.windClock(t))
        if (live && canvas.isHardwareAccelerated) {
            val node = upper ?: RenderNode("eclipse").also { upper = it }
            node.setPosition(0, 0, ceil(width).toInt(), ceil(SHORE * sy).toInt())
            val recording = node.beginRecording()
            recording.scale(sx, sy)
            drawUpper(recording, bake, now)
            node.endRecording()
            canvas.drawRenderNode(node)
            canvas.save()
            canvas.scale(sx, sy)
            fill.color = bake.water.argb()
            canvas.drawRect(0f, SHORE.toFloat(), W.toFloat(), H.toFloat(), fill)
            canvas.restore()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                (water ?: Water().also { water = it }).draw(canvas, node, now, sx, sy)
            } else {
                strips(canvas, node, now, sx, sy)
            }
            canvas.save()
            canvas.scale(sx, sy)
        } else {
            canvas.save()
            canvas.scale(sx, sy)
            val picture = band ?: Bitmap.createBitmap(W, SHORE, Bitmap.Config.ARGB_8888).also { band = it }
            picture.eraseColor(0)
            drawUpper(Canvas(picture), bake, now)
            canvas.drawBitmap(picture, 0f, 0f, pictures)
            fill.color = bake.water.argb()
            canvas.drawRect(0f, SHORE.toFloat(), W.toFloat(), H.toFloat(), fill)
            mirrorRows(canvas, picture, now)
        }
        lower(canvas, bake, now, effects)
        canvas.restore()
    }

    /** The scene's time and what it drives: the sway, the wind and how far the wind has carried things. */
    private class Moment(val t: Float, val drift: Float, val wind: Float, val carried: Float)

    private fun prepare(bake: EclipseBake) {
        if (made === bake) return
        made = bake
        cloudShaders.clear()
        cloudPaints.clear()
        for (cloud in bake.clouds) {
            val shader = BitmapShader(cloud, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP)
            cloudShaders += shader
            cloudPaints += Paint(Paint.FILTER_BITMAP_FLAG).apply {
                // The lining over the cloud alone: the sketch's source-atop
                this.shader = bake.lining?.let { ComposeShader(shader, it, PorterDuff.Mode.SRC_ATOP) } ?: shader
            }
        }
        mist.colorFilter = PorterDuffColorFilter(bake.mistInk.argb(), PorterDuff.Mode.SRC_IN)
    }

    /** Everything above the shore, which the lake mirrors. */
    private fun drawUpper(c: Canvas, b: EclipseBake, m: Moment) {
        box.set(0f, 0f, W.toFloat(), SHORE.toFloat())
        c.drawBitmap(b.sky, null, box, pictures)
        stars(c, b, m)
        eclipse(c, b, m.t)
        clouds(c, b, m)
        for (i in b.ridges.indices) {
            val off = m.drift * (.12f + .88f * i / 3f)
            c.drawBitmap(b.ridges[i], off - SWAY, b.ridgeTops[i], pictures)
            // The mist between the ridges
            if (i == 1) drawMist(c, b, 652f, 5f, m.carried, b.mistAlpha * .6f)
            if (i == 2) drawMist(c, b, 730f, 8f, m.carried + 400, b.mistAlpha)
        }
    }

    private fun stars(c: Canvas, b: EclipseBake, m: Moment) {
        val sv = b.stars
        if (sv <= .01f) return
        for (s in STARS) {
            val a = sv * (.12f + .5f * (.5f + .5f * sin(m.t * s[4] + s[3])).pow(2))
            val x = wrap(s[0] + m.drift * .08f + m.t * .5f, W.toFloat())
            fill.color = STAR.argb(a)
            val r = s[2] / 2
            if (s[2] > 1.3f) c.drawCircle(x, s[1], r, fill) else c.drawRect(x - r, s[1] - r, x + r, s[1] + r, fill)
        }
        val shot = EclipseSky.shootingStar(m.t) ?: return
        if (sv < .05f) return
        val hx = shot.x0 + cos(shot.ang) * shot.len * shot.p
        val hy = shot.y0 + sin(shot.ang) * shot.len * shot.p
        val tail = 90 + 110 * shot.p
        val tx = hx - cos(shot.ang) * tail
        val ty = hy - sin(shot.ang) * tail
        val a = sv * sin(PI.toFloat() * shot.p)
        stroke.shader = LinearGradient(hx, hy, tx, ty, METEOR.argb(.9f * a), METEOR.argb(0f), Shader.TileMode.CLAMP)
        stroke.strokeWidth = 1.8f
        stroke.strokeCap = Paint.Cap.ROUND
        c.drawLine(hx, hy, tx, ty, stroke)
        stroke.shader = null
        stroke.strokeCap = Paint.Cap.BUTT
    }

    /** The halo breathing a little, the corona deep in the night, the dark disc, and its light with the light's glow. */
    private fun eclipse(c: Canvas, b: EclipseBake, t: Float) {
        val e = b.at
        if (e.vis < .01f) return
        val alpha = e.vis * b.veil
        b.halo?.let { halo ->
            val r = b.haloRadius * (1 + .035f * sin(t * .55f))
            box.set(e.x - r, e.y - r, e.x + r, e.y + r)
            brighten.alpha = opacity(alpha)
            c.drawBitmap(halo, null, box, brighten)
        }
        val streamer = b.streamer
        if (streamer != null && b.coronaK >= .02f) {
            brighten.alpha = opacity(alpha * b.coronaK)
            val r = R * 1.5f
            for (s in STREAMERS) {
                c.save()
                c.translate(e.x, e.y)
                c.rotate(Math.toDegrees((s[0] + t * .006f + .06f * sin(t * .07f + s[3])).toDouble()).toFloat())
                c.scale(s[1], s[2])
                box.set(-r, -r, r, r)
                c.drawBitmap(streamer, null, box, brighten)
                c.restore()
            }
        }
        pictures.alpha = opacity(alpha)
        c.drawBitmap(b.disc, e.x - b.disc.width / 2f, e.y - b.disc.height / 2f, pictures)
        val half = b.glow.width / 2f
        brighten.alpha = opacity(alpha * .9f)
        c.drawBitmap(b.glowBlur, e.x - half, e.y - half, brighten)
        c.drawBitmap(b.glow, e.x - half, e.y - half, pictures)
        pictures.alpha = 255
        brighten.alpha = 255
    }

    /** The three layers of cloud, each wrapping round as the wind carries it, clearer on a clear day. */
    private fun clouds(c: Canvas, b: EclipseBake, m: Moment) {
        val over = b.light.over
        for ((i, layer) in CLOUDS.withIndex()) {
            val pos = wrap(m.carried * layer.speed, W * 2f)
            move.setScale(HALF.toFloat(), HALF.toFloat())
            move.postTranslate(pos, layer.y)
            cloudShaders[i].setLocalMatrix(move)
            val paint = cloudPaints[i]
            paint.alpha = opacity(EclipseSky.lerp(layer.clear, 1f, min(1f, over * 1.6f)))
            c.drawRect(0f, layer.y, W.toFloat(), min(SHORE.toFloat(), layer.y + layer.bank.height), paint)
        }
    }

    /** A band of mist 150 high round [y], drifting at [speed], tinted the light's way. */
    private fun drawMist(c: Canvas, b: EclipseBake, y: Float, speed: Float, carried: Float, alpha: Float) {
        if (alpha < .01f) return
        val top = y - MIST_H / 2
        move.setScale(HALF.toFloat(), HALF.toFloat())
        move.postTranslate(wrap(carried * speed, W * 2f), top)
        mistShader.setLocalMatrix(move)
        mist.alpha = opacity(min(1f, alpha))
        c.drawRect(0f, top, W.toFloat(), top + MIST_H, mist)
    }

    /** The sketch's reflection, a pair of rows at a time, from the upper part's picture: for a still. */
    private fun mirrorRows(c: Canvas, picture: Bitmap, m: Moment) {
        var y = SHORE
        while (y < H) {
            val dx = ripple(y, m)
            rows.set(0, 2 * SHORE - y - 2, W, 2 * SHORE - y)
            box.set(dx - EDGE, y.toFloat(), dx - EDGE + W + 2 * EDGE, y + 2f)
            c.drawBitmap(picture, rows, box, pictures)
            y += 2
        }
    }

    /** The reflection in strips of the upper part's display list, each moved by the ripple at its middle: below Android 13. */
    private fun strips(c: Canvas, node: RenderNode, m: Moment, sx: Float, sy: Float) {
        var y = SHORE
        while (y < H) {
            val end = min(H, y + STRIP)
            c.save()
            c.clipRect(0f, y * sy, W * sx, end * sy)
            c.translate((ripple(y + STRIP / 2, m) - EDGE) * sx, (2 * SHORE - 2) * sy)
            c.scale((W + 2f * EDGE) / W, -1f)
            c.drawRenderNode(node)
            c.restore()
            y = end
        }
    }

    /** How far the ripple moves the row [y] (the sketch's: deeper rows wider, slower ones over quicker). */
    private fun ripple(y: Int, m: Moment): Float {
        val depth = (y - SHORE) / (H - SHORE).toFloat()
        val amp = (1 + depth * 9) * m.wind
        return sin(y * .09f + m.t * 1.25f) * amp + sin(y * .021f - m.t * .55f) * amp * .7f
    }

    /** Under the shore: the lake's veil, the glitter, the shore, its mist, the effects, the fog and the vignette. */
    private fun lower(c: Canvas, b: EclipseBake, m: Moment, effects: Boolean) {
        box.set(0f, SHORE.toFloat(), W.toFloat(), H.toFloat())
        c.drawBitmap(b.lake, null, box, pictures)
        glitter(c, b, m.t)
        fill.color = b.shore.argb()
        c.drawRect(0f, SHORE - 1f, W.toFloat(), SHORE + 1f, fill)
        drawMist(c, b, SHORE + 8f, -6f, m.carried + 900, b.mistAlpha * .8f)
        if (effects) particles(c, b, m)
        b.fog?.let {
            box.set(0f, 0f, W.toFloat(), H.toFloat())
            c.drawBitmap(it, null, box, pictures)
        }
        box.set(0f, 0f, W.toFloat(), H.toFloat())
        c.drawBitmap(still.vignette, null, box, pictures)
    }

    /** The eclipse's light on the water: a soft column from the shore down, and its glints flashing. */
    private fun glitter(c: Canvas, b: EclipseBake, t: Float) {
        val k = b.glitter
        if (k < .02f) return
        val e = b.at
        b.glitterGlow?.let {
            box.set(e.x - 220, SHORE.toFloat(), e.x + 220, SHORE + 220 * 2.6f)
            c.drawBitmap(it, null, box, brighten)
        }
        for (g in GLINTS) {
            val v = g[0]
            val u = g[1]
            val a = k * (.5f + .5f * sin(t * g[4] + g[3])).pow(5) * (1 - abs(u) * .6f) * (1.1f - v * .5f)
            if (a < .012f) continue
            val y = SHORE + 4 + v * (H - SHORE - 6)
            val x = e.x + u * (26 + v * 240) + sin(t * .5f + g[3]) * 5
            val l = g[2] * (.5f + v * .9f)
            sparkle.color = b.glitterInk.argb(min(1f, a))
            c.drawRect(x - l / 2, y, x + l / 2, y + 1.2f + v * 1.8f, sparkle)
        }
    }

    /** The weather's effects, which Efectos del tiempo turns off: snow, rain and its rings, petals, leaves, fireflies, motes. */
    private fun particles(c: Canvas, b: EclipseBake, m: Moment) {
        val t = m.t
        when (b.state.weather) {
            EclipseWeather.SNOW -> for (f in FLAKES) {
                val z = f[2]
                val y = (f[1] + t * (16 + z * 44)) % (H + 20) - 10
                val x = wrap(f[0] + (8 + z * 22) * (m.carried - .6f * t) + sin(t * .6f + f[3]) * (6 + z * 16), W.toFloat())
                fill.color = SNOW.argb(.22f + z * .5f)
                c.drawCircle(x, y, .7f + z * z * 3.2f, fill)
            }
            EclipseWeather.RAIN -> {
                rain.reset()
                for (d in DROPS) {
                    val z = d[2]
                    val len = 14 + z * 34
                    val y = (d[1] + t * (1100 + z * 900)) % (H + 60) - 40
                    if (y > SHORE + (H - SHORE) * z) continue
                    val x = wrap(d[0] + y * .12f * m.wind, W.toFloat())
                    rain.moveTo(x, y)
                    rain.lineTo(x - len * .12f * m.wind, y - len)
                }
                stroke.strokeWidth = 1f
                stroke.color = RAIN.argb(.22f)
                c.drawPath(rain, stroke)
                // Its rings on the water
                for (r in RINGS) {
                    val p = (t + r[2]) % r[3] / r[3]
                    val depth = (r[1] - SHORE) / (H - SHORE)
                    val rr = (4 + 30 * depth) * p
                    val ry = rr * (.18f + depth * .12f)
                    stroke.color = RING.argb((1 - p) * .28f)
                    box.set(r[0] - rr, r[1] - ry, r[0] + rr, r[1] + ry)
                    c.drawOval(box, stroke)
                }
            }
            EclipseWeather.FOG -> Unit
            else -> when (b.state.seasonIndex) {
                EclipseSky.SPRING, EclipseSky.AUTUMN -> petals(c, b.state.seasonIndex == EclipseSky.SPRING, m)
                EclipseSky.SUMMER -> if (b.light.n > .25f) flies(c, b, t) else motes(c, b, m)
                else -> Unit
            }
        }
    }

    /** Spring's petals or autumn's leaves, turning as they fall. */
    private fun petals(c: Canvas, spring: Boolean, m: Moment) {
        val t = m.t
        for (d in DRIFT.subList(0, if (spring) 26 else 22)) {
            val z = d[2]
            val y = (d[1] + t * (14 + z * 22)) % (H + 40) - 20
            val x = wrap(d[0] + (10 + z * 26) * m.carried + sin(t * .5f + d[3]) * 34, W.toFloat())
            val s = 2.2f + z * 3.4f
            val spin = t * (.8f + z) + d[3]
            c.save()
            c.translate(x, y)
            c.rotate(Math.toDegrees(spin * .7).toFloat())
            c.scale(cos(spin), 1f)
            fill.color = if (spring) PETAL.argb(.45f + z * .4f) else LEAVES[min(2, floor(d[4] * 3).toInt())].argb(.55f + z * .35f)
            box.set(-s * 1.5f, -s * .8f, s * 1.5f, s * .8f)
            c.drawOval(box, fill)
            c.restore()
        }
    }

    /** A summer night's fireflies, each lighting now and then. */
    private fun flies(c: Canvas, b: EclipseBake, t: Float) {
        for (f in FLIES) {
            val on = (.5f + .5f * sin(t * 1.3f + f[2] * 5)).pow(6) * b.light.n
            if (on < .02f) continue
            val x = f[0] + sin(t * .23f + f[2]) * 40 + sin(t * .61f + f[2] * 2) * 14
            val y = f[1] + sin(t * .31f + f[2] * 3) * 22
            val r = 10 * f[3] + 4
            box.set(x - r, y - r, x + r, y + r)
            pictures.alpha = opacity(on)
            c.drawBitmap(still.fly, null, box, pictures)
        }
        pictures.alpha = 255
    }

    /** A summer day's motes of light, drifting low over the hills. */
    private fun motes(c: Canvas, b: EclipseBake, m: Moment) {
        val t = m.t
        for (d in DRIFT) {
            val a = .25f * b.light.day * (.5f + .5f * sin(t * 1.7f + d[3] * 3)).pow(3)
            if (a < .004f) continue
            val x = wrap(d[0] + 6 * m.carried + sin(t * .3f + d[3]) * 20, W.toFloat())
            val y = 380 + d[1] % 400 + sin(t * .4f + d[3]) * 16
            fill.color = MOTE.argb(a)
            c.drawCircle(x, y, .8f + d[2] * 1.2f, fill)
        }
    }

    /**
     * The reflection through an AGSL shader (Android 13 on): a display list of its own whose content is the upper part's
     * rows above the shore, and whose effect reads each pair of rows upside down where the ripple moves it.
     */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private class Water {
        private val shader = RuntimeShader(MIRROR)
        private val node = RenderNode("eclipse-water")

        fun draw(c: Canvas, upper: RenderNode, m: Moment, sx: Float, sy: Float) {
            shader.setFloatUniform("t", m.t)
            shader.setFloatUniform("wind", m.wind)
            shader.setFloatUniform("stretch", sx, sy)
            node.setPosition(0, 0, ceil(W * sx).toInt(), ceil((H - SHORE) * sy).toInt())
            node.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"))
            val recording = node.beginRecording()
            recording.translate(0f, -(2 * SHORE - H) * sy)
            recording.drawRenderNode(upper)
            node.endRecording()
            c.save()
            c.translate(0f, SHORE * sy)
            c.drawRenderNode(node)
            c.restore()
        }
    }
}

/** How far each side the reflection's rows are stretched, as the sketch's (W + 28). */
private const val EDGE = 14
/** The strips of the reflection below Android 13. */
private const val STRIP = 8
private const val MIST_H = 150f

private val STAR = Rgb(226f, 232f, 246f)
private val METEOR = Rgb(244f, 247f, 255f)
private val SNOW = Rgb(236f, 241f, 250f)
private val RAIN = Rgb(196f, 208f, 226f)
private val RING = Rgb(206f, 216f, 232f)
private val PETAL = Rgb(242f, 214f, 220f)
private val LEAVES = listOf(Rgb(206f, 132f, 66f), Rgb(174f, 86f, 54f), Rgb(218f, 172f, 92f))
private val MOTE = Rgb(255f, 248f, 230f)

/** A 0 to 1 opacity as a paint's alpha. */
private fun opacity(k: Float): Int = (EclipseSky.clamp(k) * 255 + .5f).toInt()

/**
 * The lake's ripple (AGSL): for a pixel [p] of the lake, its row pair, the ripple's move there, and the place in the upper
 * part's last 288 rows (the content, from row 504) it mirrors; the same numbers as the sketch's lake().
 */
private const val MIRROR = """
uniform shader content;
uniform float t;
uniform float wind;
uniform float2 stretch;

half4 main(float2 p) {
    float y = p.y / stretch.y;
    float pair = floor(y / 2.0) * 2.0;
    float row = 792.0 + pair;
    float depth = pair / 288.0;
    float amp = (1.0 + depth * 9.0) * wind;
    float dx = sin(row * 0.09 + t * 1.25) * amp + sin(row * 0.021 - t * 0.55) * amp * 0.7;
    float x = (p.x / stretch.x - dx + 14.0) * 1920.0 / 1948.0;
    float mirrored = 286.0 - pair + (y - pair);
    return content.eval(float2(clamp(x, 0.5, 1919.5) * stretch.x, clamp(mirrored, 0.5, 287.5) * stretch.y));
}
"""
