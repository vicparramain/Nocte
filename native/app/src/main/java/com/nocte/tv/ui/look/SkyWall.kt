package com.nocte.tv.ui.look

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.nocte.tv.Out
import com.nocte.tv.Quiet
import com.nocte.tv.R
import com.nocte.tv.weather.SkyKind
import java.util.Random
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** [SkyScene] painted, off the main thread; the last one kept, so a card that opens again has its sky at once. */
internal object SkyPicture {
    @Volatile
    var last: Pair<SkyScene, ImageBitmap>? = null
        private set

    /** [soft]: kept in the app's own memory (the shots, whose screen no GPU draws). */
    suspend fun of(context: Context, scene: SkyScene, soft: Boolean = false): ImageBitmap? =
        last?.takeIf { it.first == scene }?.second ?: withContext(Dispatchers.Default) {
            runCatching { paint(context, scene) }.onFailure { Out.i("sky: not painted (${it.javaClass.simpleName})") }.getOrNull()?.let { made ->
                val kept = (if (soft) null else runCatching { made.copy(Bitmap.Config.HARDWARE, false) }.getOrNull())?.also { made.recycle() } ?: made
                kept.asImageBitmap().also { last = scene to it }
            }
        }

    private fun paint(context: Context, scene: SkyScene): Bitmap {
        val paint = SkyPaint(scene)
        val small = FloatArray(SMALL_W * SMALL_H * 3)
        for (y in 0 until SMALL_H) for (x in 0 until SMALL_W)
            paint.at((x / (SMALL_W - 1f) * (W + 2 * DRIFT) - DRIFT) / W, y / (SMALL_H - 1f), small, (y * SMALL_W + x) * 3)
        // Larger, between its pixels, with a breath of noise: no steps in its long gradients
        val out = Bitmap.createBitmap(WIDE, HIGH, Bitmap.Config.ARGB_8888)
        val row = IntArray(WIDE)
        val random = Random(SEED)
        for (y in 0 until HIGH) {
            val fy = y * (SMALL_H - 1f) / (HIGH - 1f)
            val iy = fy.toInt().coerceAtMost(SMALL_H - 2)
            val dy = fy - iy
            for (x in 0 until WIDE) {
                val fx = x * (SMALL_W - 1f) / (WIDE - 1f)
                val ix = fx.toInt().coerceAtMost(SMALL_W - 2)
                val dx = fx - ix
                val a = (iy * SMALL_W + ix) * 3
                val b = a + SMALL_W * 3
                val grain = (random.nextInt(256) + random.nextInt(256)) / 256f - 1f
                var pixel = 0xFF
                for (i in 0..2) {
                    val up = small[a + i] + (small[a + 3 + i] - small[a + i]) * dx
                    val down = small[b + i] + (small[b + 3 + i] - small[b + i]) * dx
                    pixel = pixel shl 8 or ((up + (down - up) * dy) * 255f + .5f + grain).toInt().coerceIn(0, 255)
                }
                row[x] = pixel
            }
            out.setPixels(row, 0, WIDE, 0, y, WIDE, 1)
        }
        if (scene.disc) discs(context, Canvas(out), scene)
        return out
    }

    /** The stars, and the sun or the moon, as the desktop's landscape has them. */
    private fun discs(context: Context, canvas: Canvas, scene: SkyScene) {
        canvas.scale(1f / FINER, 1f / FINER)
        canvas.translate(DRIFT - CardWay.PLACE.left, -CardWay.PLACE.top)
        scene.sun?.let { sun ->
            val up = (sun.high / .5f).coerceAtMost(1f)
            orb(context, canvas, R.drawable.landscape_sol_bajo_noche, sun, 1f - .31f * up, 1f)
            orb(context, canvas, R.drawable.landscape_sol_alto_noche, sun, 1.45f - .45f * up, up)
        }
        scene.moon?.let { orb(context, canvas, R.drawable.landscape_luna_noche, it, 1f, it.shows) }
    }

    private fun orb(context: Context, canvas: Canvas, @DrawableRes id: Int, at: Orb, scale: Float, alpha: Float) {
        if (alpha <= .01f) return
        val picture = BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply { inScaled = false })
        val half = picture.width / 2f * scale
        canvas.drawBitmap(picture, null, RectF(at.x - half, at.y - half, at.x + half, at.y + half),
            Paint(Paint.FILTER_BITMAP_FLAG).apply { this.alpha = (alpha * 255).roundToInt() })
        picture.recycle()
    }

    /** The card's, and how much wider than it the sky is at each side: it drifts. */
    private val W = CardWay.PLACE.width
    private val H = CardWay.PLACE.height
    const val DRIFT = 44f
    /** Its pixels are the screen's two by two, and its clouds are worked out four times coarser still. */
    private const val FINER = 2f
    private val WIDE = ((W + 2 * DRIFT) / FINER).toInt()
    private val HIGH = (H / FINER).toInt()
    private const val SMALL_W = 474
    private const val SMALL_H = 250
    private const val SEED = 31L
}

/**
 * The sky of an hour over the whole of El tiempo's card ([MiniCard]'s ground): [scene]'s, painted as the arrows come to rest on it and faded
 * into; its clouds drift, its stars come and go, its rain, its snow or its storm fall. [still]: under something, or gone from the
 * screen. [soft]: the shots.
 */
@Composable
internal fun SkyWall(scene: SkyScene, still: Boolean, soft: Boolean = false) {
    val context = LocalContext.current
    val turn = remember { WallTurn(SkyPicture.last) }
    LaunchedEffect(scene) {
        if (turn.scene == scene) return@LaunchedEffect
        // Hours gone by quickly are never painted: only the one it rests on
        if (turn.scene != null && !soft) delay(REST_MS)
        val picture = SkyPicture.of(context, scene, soft) ?: return@LaunchedEffect
        Moves.calm()
        turn.to(scene, picture, FADE_MS.takeIf { turn.under != null && !soft && !Motion.less })
    }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val clock = remember { LandClock() }
    val moves = !still && !soft && !Motion.less && lifecycle.isAtLeast(Lifecycle.State.RESUMED) && remember(still) { Atmosphere.systemAnimations(context) }
    val shown = turn.scene ?: scene
    val falls = remember(shown.kind) {
        when (shown.kind) {
            SkyKind.DRIZZLE, SkyKind.RAIN, SkyKind.HEAVY_RAIN -> AtmosphereEffect.RAIN
            SkyKind.THUNDERSTORM -> AtmosphereEffect.STORM
            SkyKind.SNOW -> AtmosphereEffect.SNOW
            else -> null
        }?.let { effect -> Motes().apply { seed(effect, CardWay.PLACE.width.toInt(), CardWay.PLACE.height.toInt(), FALL_SEED, SystemClock.uptimeMillis(), unit = 1f) } }
    }
    LaunchedEffect(moves, falls) {
        var last = SystemClock.uptimeMillis()
        var beat = 0
        while (moves) {
            delay(BEAT_MS)
            val now = SystemClock.uptimeMillis()
            val passed = min(now - last, 3 * BEAT_MS) / 1000f
            last = now
            if (turn.turning || Moves.flies || now - Quiet.lastKeyAt < AFTER_KEY_MS) continue
            clock.time += passed
            falls?.step(passed * 30f, spare = false, now)
            clock.often = clock.time
            clock.clouds = clock.time
            if (beat++ % 4 == 1) clock.seldom = clock.time
        }
    }
    val place = CardWay.PLACE
    Box(Modifier.fillMaxSize()) {
        Spacer(Modifier.offset((place.left - SkyPicture.DRIFT).dp, place.top.dp).size((place.width + 2 * SkyPicture.DRIFT).dp, place.height.dp).graphicsLayer {
            translationX = (SkyPicture.DRIFT * sin(clock.clouds * 2f * PI.toFloat() / DRIFT_S)).dp.toPx()
        }.drawBehind {
            val whole = IntSize(size.width.roundToInt(), size.height.roundToInt())
            turn.under?.let { drawImage(it, dstSize = whole, filterQuality = FilterQuality.Low) }
            turn.over?.let { drawImage(it, dstSize = whole, alpha = turn.veil.value, filterQuality = FilterQuality.Low) }
        })
        val stars = if (shown.disc) shown.hour.of(DayPart.NIGHT) * if (shown.kind == SkyKind.CLEAR) 1f else .5f else 0f
        if (stars > .02f) Spacer(Modifier.offset(place.left.dp, place.top.dp).size(place.width.dp, STARS_H.dp).graphicsLayer().drawBehind {
            val time = clock.seldom
            val random = Random(STARS_SEED)
            repeat(STARS) {
                val at = Offset(random.nextFloat() * place.width, random.nextFloat() * STARS_H)
                val r = .8f + 1.2f * random.nextFloat() * random.nextFloat()
                val glow = .5f + .5f * sin(time * (.5f + .7f * random.nextFloat()) + 2f * PI.toFloat() * random.nextFloat())
                drawCircle(Color.White, r, at, alpha = stars * (.25f + .6f * glow) * (1f - at.y / STARS_H * .7f))
            }
        })
        if (falls != null) Spacer(Modifier.offset(place.left.dp, place.top.dp).size(place.width.dp, place.height.dp).graphicsLayer().drawBehind {
            clock.often
            falls.draw(this, if (shown.kind == SkyKind.DRIZZLE) .6f else 1f, if (moves) SystemClock.uptimeMillis() else falls.seededAt, lit = false)
        })
    }
}

/** Loose words over a picture: white in both variants, as whatever lies on one ([content] reads them from its look). */
@Composable
internal fun OverPicture(content: @Composable () -> Unit) {
    val look = LocalLook.current
    val night = remember(look) { if (look.light) Look(Variant.NOCHE, look.accentChoice) else look }
    CompositionLocalProvider(LocalLook provides night, content = content)
}

private const val REST_MS = 260L
private const val FADE_MS = 700
private const val BEAT_MS = 50L
/** After a key, this long still: the focus has the frames to itself. */
private const val AFTER_KEY_MS = 700L
private const val FALL_SEED = 7L
/** The clouds' drift, there and back, in seconds. */
private const val DRIFT_S = 80f
private const val STARS = 70
private const val STARS_SEED = 11L
private const val STARS_H = 620f
