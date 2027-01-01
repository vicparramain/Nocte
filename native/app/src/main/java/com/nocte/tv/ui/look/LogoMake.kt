package com.nocte.tv.ui.look

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Scale
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * How a title's logo stands on the ground (the household, 31 December 2026: «en el tema claro muchos títulos de pelis se ven mal o
 * directamente no se ven»). Its [NAME] in its place; as it is made, in its [OWN] colours; in [INK], every part of it the words' tone; in the
 * ink's [TONES], its letters dark and what they stand on pale.
 */
enum class LogoStand { NAME, OWN, INK, TONES }

/**
 * What a logo's own pixels say of it, read once ([LogoMakes]): how it stands by [day] and by [night], and for the ink's tones its lightest
 * part ([hi]) and how fast the ink goes under it ([fall]).
 *
 * Nearly all are white letters made for a dark picture, one ink by day. One in six is not (260 of the library's, 31 December 2026): letters
 * in colours, outlined or on a plate, all of which one ink made a blot. Those whose colours read on a light ground keep them; the white ones
 * keep their letters apart by their tones. One with no clear part at all is a picture of a logo, a box on any ground: the name.
 */
class LogoMake(val day: LogoStand, val night: LogoStand, val hi: Float = 1f, val fall: Float = 0f) {
    companion object {
        /** One that could not be read: ink by day. */
        val PLAIN = LogoMake(LogoStand.INK, LogoStand.OWN)

        /** Non-premultiplied ARGB [pixels], [w] across. */
        fun of(pixels: IntArray, w: Int): LogoMake {
            if (w <= 0 || pixels.size < w) return PLAIN
            val h = pixels.size / w
            var clear = 0
            var solid = 0
            var pale = 0
            var colour = 0f
            val tones = IntArray(STEPS)
            /** What each is: nothing there, a solid part (its tone over it), or an edge. */
            val tone = FloatArray(w * h)
            for (i in 0 until w * h) {
                val a = pixels[i] ushr 24
                if (a < CLEAR) clear++
                tone[i] = if (a < EMPTY) NOTHING else EDGE
                if (a <= SOLID) continue
                val r = (pixels[i] shr 16 and 0xFF) / 255f
                val g = (pixels[i] shr 8 and 0xFF) / 255f
                val b = (pixels[i] and 0xFF) / 255f
                val luma = .2126f * r + .7152f * g + .0722f * b
                val most = maxOf(r, g, b)
                val sat = if (most > 0f) (most - minOf(r, g, b)) / most else 0f
                tone[i] = luma
                tones[(luma * (STEPS - 1)).toInt()]++
                colour += sat
                if (luma > PALE && sat < PALE_SAT || luma > WHITE) pale++
                solid++
            }
            val open = clear / (w * h).toFloat()
            if (solid < w * h / 100 || open < BOX) return LogoMake(LogoStand.NAME, LogoStand.NAME)
            fun at(part: Float): Float {
                var left = (part * (solid - 1)).toInt()
                for (step in 0 until STEPS) {
                    left -= tones[step]
                    if (left < 0) return step / (STEPS - 1f)
                }
                return 1f
            }
            val hi = at(.95f)
            val lo = at(.05f)
            val sat = colour / solid
            // Black letters are as lost on the night as white ones by day
            val night = if (hi < BLACK && sat < PALE_SAT) LogoStand.INK else LogoStand.OWN
            if (hi - lo < ONE_TONE) return if (open < PLATE) LogoMake(LogoStand.NAME, LogoStand.NAME) else LogoMake(LogoStand.INK, night)
            // Its light part's edges: against a darker one of its own, or against nothing
            val middle = (hi + lo) / 2f
            var held = 0
            var free = 0
            for (y in 0 until h) for (x in 0 until w) {
                if (tone[y * w + x] < middle) continue
                for (way in 0 until 4) {
                    val nx = x + (if (way == 0) NEAR else if (way == 1) -NEAR else 0)
                    val ny = y + (if (way == 2) NEAR else if (way == 3) -NEAR else 0)
                    if (nx !in 0 until w || ny !in 0 until h) continue
                    val next = tone[ny * w + nx]
                    if (next == NOTHING) free++ else if (next != EDGE && next < middle) held++
                }
            }
            val inside = held / (held + free).coerceAtLeast(1).toFloat()
            val whites = pale / solid.toFloat()
            val day = when {
                inside <= .5f -> LogoStand.INK
                whites < NO_WHITE || whites < SOME_WHITE && sat > COLOURED -> LogoStand.OWN
                inside > HELD -> LogoStand.TONES
                else -> LogoStand.INK
            }
            return LogoMake(day, night, hi, minOf(MOST_FALL, DEEPEST / (hi - lo)))
        }

        private const val STEPS = 64
        private const val NOTHING = -1f
        private const val EDGE = -.5f
        private const val CLEAR = 26
        private const val EMPTY = 64
        private const val SOLID = 127
        /** With less of it clear than this it is a box; in one tone, a plate with nothing on it. */
        private const val BOX = .06f
        private const val PLATE = .1f
        private const val ONE_TONE = .2f
        private const val BLACK = .2f
        /** What is lost on a light ground: a light tone with little colour, and any near white. */
        private const val PALE = .62f
        private const val PALE_SAT = .55f
        private const val WHITE = .8f
        private const val NO_WHITE = .05f
        private const val SOME_WHITE = .465f
        private const val COLOURED = .3f
        /** From this much of its light part's edge on a darker one, its letters stand on something. */
        private const val HELD = .585f
        private const val NEAR = 2
        private const val MOST_FALL = 1.1f
        private const val DEEPEST = .74f
    }
}

/** The logos read, the newest [KEEP]: one seen before shows at once. */
object LogoMakes {
    private const val KEEP = 160
    /** Read this small: enough for its letters' edges. */
    private const val READ_W = 256
    private const val READ_H = 96

    private val known = object : LinkedHashMap<String, LogoMake>(16, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, LogoMake>?) = size > KEEP
    }

    private fun keyOf(model: Any): String = ((model as? ImageRequest)?.data ?: model).toString()

    fun known(model: Any): LogoMake? = synchronized(known) { known[keyOf(model)] }

    /** [model]'s, off the main thread, its picture already fetched for the screen. */
    suspend fun read(context: PlatformContext, model: Any): LogoMake = known(model) ?: withContext(Dispatchers.Default) {
        val data = (model as? ImageRequest)?.data ?: model
        val result = SingletonImageLoader.get(context).execute(ImageRequest.Builder(context).data(data).size(READ_W, READ_H).scale(Scale.FIT)
            .allowHardware(false).build())
        val bitmap = (result as? SuccessResult)?.image?.toBitmap() ?: return@withContext LogoMake.PLAIN
        runCatching {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            LogoMake.of(pixels, bitmap.width)
        }.getOrDefault(LogoMake.PLAIN).also { make -> synchronized(known) { known[keyOf(model)] = make } }
    }
}

/** How [model]'s logo is made, once its picture is [here]; null until it is known. */
@Composable
internal fun rememberLogoMake(model: Any, here: Boolean): LogoMake? {
    val context = LocalPlatformContext.current
    var make by remember(model) { mutableStateOf(LogoMakes.known(model)) }
    LaunchedEffect(model, here) { if (here && make == null) make = LogoMakes.read(context, model) }
    return make
}
