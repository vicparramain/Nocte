package com.nocte.tv.dream

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import com.nocte.tv.dream.EclipseSky.H
import com.nocte.tv.dream.EclipseSky.LIGHT
import com.nocte.tv.dream.EclipseSky.R
import com.nocte.tv.dream.EclipseSky.SHORE
import com.nocte.tv.dream.EclipseSky.W
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Eclipse's pictures, baked so that no frame draws a gradient live (CLAUDE.md: one across the screen cost the Streamer's GPU
 * about 30 ms a frame). [EclipseStill]: what never changes, made once: the banks of cloud and mist as soft white masks and
 * the vignette. [EclipseBake]: what the light decides, made again as the light changes (every 90 s) or the weather does:
 * the sky with its glow, each ridge wider than the screen by the sway's room, the clouds tinted, the eclipse's halo, disc,
 * light and corona, the glitter's glow, the lake's veil and the fog. Soft things are baked at half or a quarter of their
 * size and drawn stretched: a soft gradient stretched is the same gradient.
 */
internal class EclipseStill(val clouds: List<Bitmap>, val mist: Bitmap, val vignette: Bitmap, val fly: Bitmap) {
    companion object {
        fun make(): EclipseStill = EclipseStill(EclipseSky.CLOUDS.map { mask(it.bank) }, mask(EclipseSky.MIST), vignette(), fly())

        /** A bank's soft white puffs, at half size. */
        private fun mask(bank: Bank): Bitmap {
            val bitmap = Bitmap.createBitmap(W * 2 / HALF, bank.height / HALF, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.scale(1f / HALF, 1f / HALF)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            for (puff in EclipseSky.puffs(bank)) {
                canvas.save()
                canvas.translate(puff.x, puff.y)
                canvas.scale(1f, puff.squash)
                paint.shader = RadialGradient(0f, 0f, puff.radius, intArrayOf(white(puff.alpha), white(puff.alpha * .42f), white(0f)),
                    floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP)
                canvas.drawCircle(0f, 0f, puff.radius, paint)
                canvas.restore()
            }
            return bitmap
        }

        /** A quiet vignette, darker toward the corners (the sketch's 520 to 1300 round the screen's upper middle). */
        private fun vignette(): Bitmap = baked(W, H, QUARTER) { canvas ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
            paint.shader = RadialGradient(W / 2f, H * .45f, 1300f, intArrayOf(0, 0, black(.34f)), floatArrayOf(0f, 520f / 1300f, 1f),
                Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)
        }

        /** A firefly's light: warm in the middle, fading, drawn at each one's size and brightness. */
        private fun fly(): Bitmap {
            val side = 64
            val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = RadialGradient(side / 2f, side / 2f, side / 2f,
                intArrayOf(Rgb(250f, 232f, 168f).argb(), Rgb(246f, 222f, 150f).argb(.4f), Rgb(246f, 222f, 150f).argb(0f)),
                floatArrayOf(0f, .25f, 1f), Shader.TileMode.CLAMP)
            Canvas(bitmap).drawRect(0f, 0f, side.toFloat(), side.toFloat(), paint)
            return bitmap
        }
    }
}

internal class EclipseBake(
    val state: EclipseState,
    val light: SkyLight,
    val at: EclipseAt,
    val amount: Float,
    val sky: Bitmap,
    /** Each ridge from [SWAY] px left of the screen to as far right of it, its top at [ridgeTops]. */
    val ridges: List<Bitmap>,
    val ridgeTops: List<Float>,
    val clouds: List<Bitmap>,
    /** The clouds' lining round the eclipse, drawn over them alone; none where it would not show. */
    val lining: Shader?,
    val halo: Bitmap?,
    val haloRadius: Float,
    val streamer: Bitmap?,
    val disc: Bitmap,
    val glow: Bitmap,
    val glowBlur: Bitmap,
    val glitterGlow: Bitmap?,
    val glitter: Float,
    val glitterInk: Rgb,
    /** The lake's own colour, under its reflection, and the veil over it ([lake]). */
    val water: Rgb,
    val lake: Bitmap,
    val fog: Bitmap?,
    val shore: Rgb,
    val mistInk: Rgb,
    val mistAlpha: Float,
    val stars: Float,
    val veil: Float,
    val coronaK: Float,
) {
    companion object {
        fun make(state: EclipseState, still: EclipseStill): EclipseBake {
            val s = state.season
            val h = state.hour
            val w = state.weather
            val l = EclipseSky.look(h, s, w)
            val e = EclipseSky.arc(h, s)
            val amount = EclipseSky.lit(h, s)
            val tops = EclipseSky.RIDGES.mapIndexed { i, rd -> rd.base - rd.amp * 2.2f - (if (i >= 2) PINE_ROOM else 0f) - 12f }
            val glowInk = LIGHT.mix(Rgb(255f, 214f, 176f), l.golden).mix(Rgb(214f, 224f, 246f), l.n * (1 - l.golden))
            val lining = e.vis * (.35f + .65f * max(max(amount * l.day, l.golden), .3f * l.n)) * (1 - l.over * .5f)
            val glitter = e.vis * ((.18f + .62f * max(amount * l.day, l.golden * .8f)) * (1 - l.over * .6f) + .14f * l.n)
            val glitterInk = LIGHT.mix(Rgb(255f, 250f, 240f), l.day * (1 - l.golden)).mix(Rgb(210f, 222f, 244f), l.n * (1 - l.golden))
            val coronaK = if (amount < .3f) (1 - amount / .3f) * l.n else 0f
            val haloRadius = R * (2.3f + 4.2f * amount)
            val mistAlpha = .14f + .42f * EclipseSky.bump(h, s.rise + .8f, 1.3f) + .08f * l.n +
                (if (w == EclipseWeather.FOG) .5f else 0f) + (if (w == EclipseWeather.RAIN) .15f else 0f)
            return EclipseBake(
                state = state, light = l, at = e, amount = amount,
                sky = sky(l, h),
                ridges = EclipseSky.RIDGES.indices.map { ridge(it, tops[it], l, s, e, amount, state.seasonIndex) },
                ridgeTops = tops,
                clouds = still.clouds.mapIndexed { i, mask -> tint(mask, EclipseSky.CLOUDS[i].bank.height, l) },
                lining = if (lining > .01f) RadialGradient(e.x, e.y, LINING,
                    intArrayOf(Rgb(248f, 238f, 220f).argb(.9f * lining), LIGHT.argb(.3f * lining), LIGHT.argb(0f)),
                    floatArrayOf(0f, .35f, 1f), Shader.TileMode.CLAMP) else null,
                halo = if (e.vis >= .01f) halo(glowInk, amount, haloRadius) else null,
                haloRadius = haloRadius,
                streamer = if (coronaK >= .02f) streamer(glowInk) else null,
                disc = disc(e),
                glow = glow(e, amount, blurred = false),
                glowBlur = glow(e, amount, blurred = true),
                glitterGlow = if (glitter >= .02f) glitterGlow(glitterInk, glitter) else null,
                glitter = glitter, glitterInk = glitterInk,
                water = l.hor.mix(Rgb(0f, 0f, 0f), .55f),
                lake = lake(l),
                fog = if (w == EclipseWeather.FOG) fog(l) else null,
                shore = Rgb(4f, 5f, 9f).mix(s.hills[3], l.day).mix(Rgb(0f, 0f, 0f), .35f),
                mistInk = l.hor.mix(Rgb(236f, 240f, 246f), .35f * l.day + .1f),
                mistAlpha = mistAlpha,
                stars = l.n * w.stars,
                veil = 1 - l.over * .55f,
                coronaK = coronaK,
            ).also { upload(it) }
        }

        /** Its pictures sent to the GPU ahead of their first frame, on the thread that baked them. */
        private fun upload(bake: EclipseBake) {
            (listOf(bake.sky, bake.disc, bake.glow, bake.glowBlur, bake.lake) + bake.ridges + bake.clouds +
                listOfNotNull(bake.halo, bake.streamer, bake.glitterGlow, bake.fog)).forEach(Bitmap::prepareToDraw)
        }

        /** The sky's three colours top to bottom, and the glow where the light rises or sets. Half its size, dithered. */
        private fun sky(l: SkyLight, h: Float): Bitmap = baked(W, SHORE, HALF) { canvas ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
            paint.shader = LinearGradient(0f, 0f, 0f, SHORE.toFloat(), intArrayOf(l.top.argb(), l.mid.argb(), l.hor.argb()),
                floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, W.toFloat(), SHORE.toFloat(), paint)
            val gk = l.golden * (1 - l.over * .6f)
            if (gk > .01f) {
                canvas.save()
                canvas.translate(if (h < 12.5f) W * .12f else W * .88f, 640f)
                canvas.scale(1.6f, .62f)
                paint.shader = RadialGradient(0f, 0f, 760f,
                    intArrayOf(Rgb(255f, 206f, 160f).argb(.42f * gk), Rgb(236f, 160f, 130f).argb(.14f * gk), Rgb(236f, 160f, 130f).argb(0f)),
                    floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
                canvas.drawRect(-760f, -760f, 760f, 760f, paint)
                canvas.restore()
            }
        }

        /**
         * A ridge, far (0) to near (3): its line filled from crest to foot, hazier the farther, its pines on the two
         * nearest, snow on the far crests in winter, its crest catching the eclipse's light, and the haze rising behind the
         * next. Baked at the sway's rest, [SWAY] px each side wider than the screen; the frame moves it.
         */
        private fun ridge(i: Int, top: Float, l: SkyLight, s: EclipseSeason, e: EclipseAt, amount: Float, season: Int): Bitmap {
            val rd = EclipseSky.RIDGES[i]
            val k = i / 3f
            val bottom = SHORE + 4f
            val bitmap = Bitmap.createBitmap(W + 2 * SWAY, (bottom - top).roundToInt(), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.translate(SWAY.toFloat(), -top)
            val left = -10f - SWAY
            val right = W + 10f + SWAY
            var c = Rgb(16f, 20f, 34f).mix(Rgb(4f, 5f, 9f), k).mix(s.hills[i], l.day * (1 - .3f * l.over))
            c = c.mix(Rgb(214f, 150f, 116f), l.golden * .12f * (1 - k))
            val hazeInk = l.hor.mix(l.mid, .55f * l.golden)
            val haze = floatArrayOf(.46f, .3f, .16f, .06f)[i] * (.55f + .45f * l.day) * (1 + l.over * .8f)
            val crest = c.mix(hazeInk, min(.85f, haze + .1f))
            val foot = c.mix(hazeInk, haze * .5f)
            val crestTop = rd.base - rd.amp * 1.6f
            val path = Path()
            path.moveTo(left, SHORE + 2f)
            var x = left
            while (x <= right) {
                path.lineTo(x, rd.line.at(x))
                x += 4
            }
            path.lineTo(right, SHORE + 2f)
            path.close()
            if (i >= 2) for ((px, ph) in EclipseSky.PINES[i - 2]) pine(path, px, rd.line.at(px) + 3, ph)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
            paint.shader = LinearGradient(0f, crestTop, 0f, SHORE.toFloat(), crest.argb(), foot.argb(), Shader.TileMode.CLAMP)
            canvas.drawPath(path, paint)
            if (season == EclipseSky.WINTER && i < 2) {
                // Snow on the far crests
                canvas.save()
                canvas.clipPath(path)
                val snow = Rgb(150f, 160f, 180f).mix(Rgb(232f, 238f, 246f), l.day)
                paint.shader = LinearGradient(0f, crestTop, 0f, rd.base + 30, snow.argb(.42f), snow.argb(0f), Shader.TileMode.CLAMP)
                canvas.drawRect(left, crestTop - 10, right, rd.base + 40, paint)
                canvas.restore()
            }
            val glowK = e.vis * (.22f + .5f * l.golden + .18f * amount * l.day + .22f * l.n) * (1 - l.over * .5f)
            if (glowK > .01f) {
                // The crest catches the eclipse's light
                val rim = Paint(Paint.ANTI_ALIAS_FLAG)
                rim.style = Paint.Style.STROKE
                rim.strokeWidth = 1.5f
                rim.shader = RadialGradient(e.x, e.y, 1000f, LIGHT.argb(glowK * (1 - k * .75f)), LIGHT.argb(0f), Shader.TileMode.CLAMP)
                val line = Path()
                x = left
                line.moveTo(x, rd.line.at(x))
                while (x <= right) {
                    line.lineTo(x, rd.line.at(x))
                    x += 4
                }
                canvas.drawPath(line, rim)
            }
            // The haze rising behind the next ridge
            paint.shader = LinearGradient(0f, rd.base - 20, 0f, rd.base + 90, l.hor.argb(0f), l.hor.argb((.12f - i * .025f) * (1 + l.over)),
                Shader.TileMode.CLAMP)
            canvas.drawRect(left, rd.base - 20, right, min(rd.base + 90, bottom), paint)
            return bitmap
        }

        private fun pine(p: Path, x: Float, y: Float, h: Float) {
            val w = h * .34f
            p.moveTo(x, y - h)
            p.lineTo(x + w * .45f, y - h * .58f); p.lineTo(x + w * .22f, y - h * .58f)
            p.lineTo(x + w * .72f, y - h * .24f); p.lineTo(x + w * .38f, y - h * .24f)
            p.lineTo(x + w, y + 4); p.lineTo(x - w, y + 4)
            p.lineTo(x - w * .38f, y - h * .24f); p.lineTo(x - w * .72f, y - h * .24f)
            p.lineTo(x - w * .22f, y - h * .58f); p.lineTo(x - w * .45f, y - h * .58f)
            p.close()
        }

        /** A cloud layer's bank tinted top to bottom in the light's colours (the sketch's source-in), at half size. */
        private fun tint(mask: Bitmap, height: Int, l: SkyLight): Bitmap {
            val dim = .25f + .75f * l.day
            var top = Rgb(30f, 36f, 54f).mix(Rgb(238f, 240f, 244f), l.day).mix(Rgb(252f, 210f, 176f), l.golden * .8f)
                .mix(Rgb(110f, 110f, 146f), l.blue * .5f)
            var base = Rgb(14f, 18f, 30f).mix(Rgb(170f, 180f, 198f), l.day).mix(Rgb(104f, 86f, 118f), l.golden * .8f)
                .mix(Rgb(46f, 50f, 80f), l.blue * .5f)
            top = top.mix(Rgb(140 * dim, 146 * dim, 158 * dim), l.over * .75f)
            base = base.mix(Rgb(92 * dim, 98 * dim, 112 * dim), l.over * .75f)
            val bitmap = mask.copy(Bitmap.Config.ARGB_8888, true)
            val paint = Paint()
            paint.shader = LinearGradient(0f, 0f, 0f, height.toFloat() / HALF, top.argb(), base.argb(), Shader.TileMode.CLAMP)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            Canvas(bitmap).drawRect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(), paint)
            return bitmap
        }

        /** The halo, from just inside the disc out to [radius], in the eclipse's light. Half size; it breathes as it is drawn. */
        private fun halo(ink: Rgb, amount: Float, radius: Float): Bitmap = spot(radius) { paint ->
            val inner = R * .7f
            val r = radius / HALF
            RadialGradient(r, r, r,
                intArrayOf(ink.argb(.26f + .2f * amount), ink.argb(.26f + .2f * amount), ink.argb(.07f + .08f * amount), ink.argb(0f)),
                floatArrayOf(0f, inner / radius, (inner + .3f * (radius - inner)) / radius, 1f), Shader.TileMode.CLAMP)
                .also { paint.shader = it }
        }

        /** One of the corona's streamers, round: the frame stretches and turns each. */
        private fun streamer(ink: Rgb): Bitmap {
            val side = (R * 3).roundToInt()
            val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = RadialGradient(side / 2f, side / 2f, R * 1.5f, intArrayOf(ink.argb(.10f), ink.argb(.10f), ink.argb(0f)),
                floatArrayOf(0f, 1f / 3f, 1f), Shader.TileMode.CLAMP)
            Canvas(bitmap).drawCircle(side / 2f, side / 2f, R * 1.5f, paint)
            return bitmap
        }

        /** The dark disc, lit a little toward its light. */
        private fun disc(e: EclipseAt): Bitmap {
            val side = (R * 2).roundToInt() + 4
            val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            val c = side / 2f
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = RadialGradient(c - cos(e.theta) * R * .35f, c - sin(e.theta) * R * .35f, R,
                Rgb(31f, 38f, 53f).argb(), Rgb(11f, 15f, 22f).argb(), Shader.TileMode.CLAMP)
            Canvas(bitmap).drawCircle(c, c, R * 72 / 76, paint)
            return bitmap
        }

        /**
         * The eclipse's light, the brand's mask: the disc less the same disc moved toward its light by [amount] (a thin ring
         * deep in the night, the crescent at sunrise and sunset, the whole disc by day); [blurred], its glow (the sketch's
         * blur(12px)). Drawn at the eclipse's size, with room round it for the blur.
         */
        private fun glow(e: EclipseAt, amount: Float, blurred: Boolean): Bitmap {
            val k = R / 76
            val side = (256 * k).roundToInt() + 2 * BLUR_ROOM
            val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.translate(side / 2f, side / 2f)
            canvas.scale(k, k)
            val ux = cos(e.theta)
            val uy = sin(e.theta)
            val d = amount * 2.1f * 76
            val shape = Path().apply { addCircle(0f, 0f, 76f, Path.Direction.CW) }
            val cut = Path().apply { addCircle(ux * d, uy * d, 72f, Path.Direction.CW) }
            shape.op(cut, Path.Op.DIFFERENCE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = LinearGradient(ux * 76, uy * 76, -ux * 76, -uy * 76,
                intArrayOf(LIGHT.argb(.45f + .55f * amount), LIGHT.argb(), Rgb(255f, 247f, 234f).argb()), floatArrayOf(0f, .55f, 1f),
                Shader.TileMode.CLAMP)
            // The blur's 12 px are a standard deviation; Android's radius is about 1.73 of them, in the mask's own units
            if (blurred) paint.maskFilter = BlurMaskFilter(20f / k, BlurMaskFilter.Blur.NORMAL)
            canvas.drawPath(shape, paint)
            return bitmap
        }

        /** The eclipse's light on the water under it, a tall soft oval from the shore down. Half size. */
        private fun glitterGlow(ink: Rgb, k: Float): Bitmap {
            val bitmap = Bitmap.createBitmap(440 / HALF, (220 * 2.6f / HALF).roundToInt(), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.scale(1f / HALF, 1f / HALF)
            canvas.translate(220f, 0f)
            canvas.scale(1f, 2.6f)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = RadialGradient(0f, 0f, 220f, ink.argb(.16f * k), ink.argb(0f), Shader.TileMode.CLAMP)
            canvas.drawRect(-220f, 0f, 220f, 220f, paint)
            return bitmap
        }

        /**
         * The lake's veil over its reflection, a column drawn across: the water's own colour (the sketch's ground under the
         * reflection, which shows through more with depth: 0.86 to 0.52 of the reflection) and the darkening to the foot.
         */
        private fun lake(l: SkyLight): Bitmap {
            val height = H - SHORE
            val bitmap = Bitmap.createBitmap(4, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val water = l.hor.mix(Rgb(0f, 0f, 0f), .55f)
            val paint = Paint(Paint.DITHER_FLAG)
            paint.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), water.argb(.14f), water.argb(.48f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, 4f, height.toFloat(), paint)
            paint.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), l.hor.mix(Rgb(0f, 0f, 0f), .5f).argb(.1f),
                Rgb(4f, 6f, 11f).argb(.5f + .2f * l.n), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, 4f, height.toFloat(), paint)
            return bitmap
        }

        /** Fog over everything, thicker low down. A quarter of its size. */
        private fun fog(l: SkyLight): Bitmap = baked(W, H, QUARTER) { canvas ->
            val paint = Paint(Paint.DITHER_FLAG)
            paint.shader = LinearGradient(0f, 0f, 0f, H.toFloat(),
                intArrayOf(l.hor.argb(0f), l.hor.mix(Rgb(230f, 234f, 240f), .2f).argb(.42f), l.hor.argb(.25f)), floatArrayOf(0f, .7f, 1f),
                Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)
        }

        /** A round soft spot [radius] wide each way from its middle, at half size, painted by [shade]. */
        private fun spot(radius: Float, shade: (Paint) -> Unit): Bitmap {
            val side = max(2, (radius * 2 / HALF).roundToInt())
            val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            shade(paint)
            Canvas(bitmap).drawRect(0f, 0f, side.toFloat(), side.toFloat(), paint)
            return bitmap
        }
    }
}

/** How much smaller a soft picture is baked than it is drawn: half, or a quarter for the softest. */
internal const val HALF = 2
private const val QUARTER = 4
/** The sway's room each side of a ridge (the sway reaches 44 px). */
internal const val SWAY = 48
/** The tallest pine over its ridge, and the lining's reach round the eclipse. */
private const val PINE_ROOM = 54f
private const val LINING = 560f
/** Room round the eclipse's light for its glow. */
internal const val BLUR_ROOM = 40

/** A picture [w] by [h] baked [by] times smaller than it is drawn, drawn by [draw] in the scene's own units. */
private fun baked(w: Int, h: Int, by: Int, draw: (Canvas) -> Unit): Bitmap {
    val bitmap = Bitmap.createBitmap(w / by, h / by, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.scale(1f / by, 1f / by)
    draw(canvas)
    return bitmap
}

private fun white(alpha: Float): Int = Rgb(255f, 255f, 255f).argb(alpha)
private fun black(alpha: Float): Int = Rgb(0f, 0f, 0f).argb(alpha)
