package com.nocte.tv.ui.look

import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** An app's face at any size: its [mark], and the dock's one light on its own colour under it ([ground], a small picture made to be stretched). */
class AppFace(val ground: ImageBitmap, val mark: ImageBitmap)

/**
 * One of Android's apps opens out of its icon and goes back into it (the household, 31 December 2026: «salían del dock y volvían al dock,
 * sí me gustaba y sí encajaba en Nocte, recupéralo», and then «es precioso pero necesita smoothness»): its icon grows into the whole
 * screen in the app's colour, with its mark, along the curve of a widget's card ([Motion.Grow]), while the screen under it dims, one
 * picture ([setBack]). Back in Nocte the app dissolves into its colour, and that draws in to its icon, in one stroke.
 *
 * Whatever shows an app's own icon opens it so ([opensFrom]: a cell of the dock, a card of Todas las apps, a plate of Buscar). The app
 * is asked of Android as OK is pressed, off the main thread, and loads while its card grows; it shows once the card is whole (app_follows'
 * wait: it used to come over it, black, halfway). On the way back it goes to the cell it came from, or to the app's own in the dock
 * ([Cells]); with neither on the screen, nothing is drawn. Android keeps no picture of the app for Nocte: what draws in is its colour and
 * its mark. Any key ends it, and the app opens all the same.
 */
object Opens {
    internal var move by mutableStateOf<OpenMove?>(null)
        private set

    /** An app is out of its icon: the screen under it is one picture. */
    internal val on: Boolean get() = move != null

    /** Asks Android, off the main thread. */
    internal val asking = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Opens [app] out of its icon: [start] asks Android for it, out of an icon or not, [face] paints it, off the main thread. */
    fun open(app: String, face: () -> AppFace?, start: (out: Boolean) -> Boolean): Boolean {
        move?.drop()
        val cell = Cells.shown(app)
        if (Motion.less || cell == null) return start(false)
        val next = OpenMove(app, cell, face)
        move = next
        Moves.begin(next.end)
        Moves.aloft(next.end)
        asking.launch { if (!start(true)) Handler(Looper.getMainLooper()).post(next.end) }
        return true
    }

    /** Nocte's window is out of sight: the app has it. */
    fun covered() {
        move?.covered()
    }

    /** Nocte is in front again: the app that opened over it goes back to its cell. */
    fun back() {
        move?.back()
    }

    /** Nocte comes back to something else (a search, a reminder, a long night away): none of it. */
    fun rest() {
        move?.drop()
    }

    internal fun over(done: OpenMove) {
        Moves.over(done.end)
        if (move === done) move = null
    }
}

/** Its way, pure (OpenWayTest). */
internal object OpenWay {
    const val GROW_S = Motion.GROW_MS / 1000f
    /** Coming back: Android fades the app out over its own colour, whole, before that draws in. */
    const val STAY_S = .2f
    const val FALL_S = Motion.GROW_MS / 1000f
    /** An app that has not come by now is not coming. */
    const val PATIENCE_S = 5f
    /** How round it is on its way, however small its icon or large the screen. */
    const val RADIUS = 40f
    private const val ROUND_BY = .25f
    private const val SQUARE_FROM = .8f

    /** From the cell (0) to the screen (1). */
    fun grown(s: Float): Float = Motion.Grow.transform((s / GROW_S).coerceIn(0f, 1f))

    /** And back: 1, whole, until the app has faded. */
    fun left(s: Float): Float = 1f - Motion.Grow.transform(((s - STAY_S) / FALL_S).coerceIn(0f, 1f))

    /** Its corners [much] of the way out of a cell whose own are [cell]: the screen's are square. */
    fun radius(much: Float, cell: Float, full: Float): Float =
        between(cell, full, (much / ROUND_BY).coerceIn(0f, 1f)) * (1f - ((much - SQUARE_FROM) / (1f - SQUARE_FROM)).coerceIn(0f, 1f))

    /** The mark's side in a card [least] high: with its card, then slower. */
    fun mark(least: Float): Float = least * (1f - .55f * ((least / 2f - 43f) / 500f).coerceIn(0f, 1f))

    fun soft(u: Float): Float = u.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
}

internal class OpenMove(private val app: String, private val from: CellNode, private val face: () -> AppFace?) : Over {
    enum class Part { GROWING, AWAY, BACK }

    var part by mutableStateOf(Part.GROWING)
        private set
    private var clock by mutableFloatStateOf(0f)
    /** Its cell's picture is taken: it is drawn here and no longer there. */
    private var taken by mutableStateOf(false)
    private var painted by mutableStateOf<Painted?>(null)
    /** When its face came, on its way out: late, it comes in by itself, never at once. */
    private var faced = 0f
    private val left = from.place() ?: Rect.Zero
    private val small = from.round(left)
    /** Where it goes back to. */
    private var home: CellNode? = null
    private var done = false
    val end: () -> Unit = ::finish

    fun drop() = finish()

    suspend fun paint() {
        val made = withContext(Dispatchers.IO) { runCatching { face()?.let(::Painted) }.getOrNull() }
        faced = clock
        painted = made
    }

    suspend fun run() {
        when (part) {
            Part.GROWING -> grow()
            Part.BACK -> fall()
            else -> Unit
        }
    }

    private suspend fun grow() {
        if (!from.taken() || done) return finish()
        taken = true
        from.shown(false)
        Moves.play(OpenWay.GROW_S, { !done && part == Part.GROWING }) { clock = it }
        if (done || part != Part.GROWING) return
        // Nothing to draw while the app comes: its colour stands
        delay((OpenWay.PATIENCE_S * 1000).toLong())
        if (part == Part.GROWING) back()
    }

    fun covered() {
        if (part != Part.GROWING) return
        part = Part.AWAY
        Moves.aloft(end, false)
    }

    fun back() {
        if (done || part == Part.BACK) return
        clock = 0f
        part = Part.BACK
        Moves.aloft(end)
    }

    private suspend fun fall() {
        // The screen under it is there again from its first frame, the dock with it
        withFrameNanos { }
        val cell = from.takeIf { it.key == app && it.onView() } ?: Cells.shown(app) ?: return finish()
        if (cell !== from) from.shown(true)
        home = cell
        cell.shown(false)
        Moves.play(OpenWay.STAY_S + OpenWay.FALL_S, { !done && cell.isAttached }) { clock = it }
        finish()
    }

    private fun finish() {
        if (done) return
        done = true
        listOfNotNull(from, home).forEach { it.shown(true) }
        from.drop()
        Opens.over(this)
    }

    /** How far it is out of its cell: 0 in it, 1 the whole screen. */
    private fun much(): Float = when (part) {
        Part.GROWING -> OpenWay.grown(clock)
        Part.AWAY -> 1f
        Part.BACK -> OpenWay.left(clock)
    }

    override fun dim(): Float = much()

    override fun covers(scope: DrawScope): Pair<Rect, Float>? = if (!taken) null else with(scope) { box(much()) to radius(much()) }

    private fun DrawScope.box(much: Float): Rect = between((if (part == Part.BACK) home?.place() else left) ?: whole, whole, much)

    private fun DrawScope.radius(much: Float): Float =
        OpenWay.radius(much, (if (part == Part.BACK) home?.let { it.place()?.let(it::round) } else null) ?: small, OpenWay.RADIUS * density)

    /** The app as a card: its own cell's picture at first, then its colour and its mark. */
    fun DrawScope.draw() {
        if (!taken) return
        val much = much()
        val box = box(much)
        val radius = radius(much)
        if (much < 1f) castShadow(box, OpenWay.RADIUS * density, OpenWay.soft(much / LIFTED_BY))
        val look = painted
        if (look != null) {
            look.ground(this, box, radius)
            val side = OpenWay.mark(min(box.width, box.height) / density) * density
            val mark = look.face.mark
            val fit = min(side * DOCK_MARK_W / mark.width, side * DOCK_MARK_H / mark.height)
            val w = mark.width * fit
            val h = mark.height * fit
            drawImage(mark, dstOffset = IntOffset((box.center.x - w / 2).roundToInt(), (box.center.y - h / 2).roundToInt()),
                dstSize = IntSize(w.roundToInt(), h.roundToInt()), filterQuality = FilterQuality.Low)
        }
        val late = if (part == Part.GROWING) 1f - OpenWay.soft((clock - faced) / LATE_S) else 0f
        val own = if (look != null) max(1f - OpenWay.soft(much / OWN_UNTIL), late) else 1f
        if (own <= .01f) return
        path.rewind()
        path.addRoundRect(RoundRect(box, CornerRadius(radius)))
        clipPath(path) { from.picture?.let { cover(it, from.whole, box, own) } }
    }

    private val path = Path()

    /** The app's colour, laid under any box in one stroke, its corners with it. */
    private class Painted(val face: AppFace) {
        private val picture = face.ground.asAndroidBitmap()
        private val shader = BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        private val way = Matrix()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        fun ground(scope: DrawScope, box: Rect, radius: Float) = scope.drawIntoCanvas { canvas ->
            way.setScale(box.width / picture.width, box.height / picture.height)
            way.postTranslate(box.left, box.top)
            shader.setLocalMatrix(way)
            paint.shader = shader
            canvas.nativeCanvas.drawRoundRect(box.left, box.top, box.right, box.bottom, radius, radius, paint)
        }
    }

    private companion object {
        /** By here its own picture has given way to its colour and its mark. */
        const val OWN_UNTIL = .25f
        /** The same for a face that came once it was larger, s. */
        const val LATE_S = .09f
        /** And by here its shadow is whole. */
        const val LIFTED_BY = .2f
    }
}

/** An app on its way out of its icon or back into it, over everything: MainActivity's root and the shots' stage draw it once. */
@Composable
fun OpensSky() {
    val move = Opens.move ?: return
    LaunchedEffect(move) { move.paint() }
    LaunchedEffect(move, move.part == OpenMove.Part.BACK) { move.run() }
    Spacer(Modifier.fillMaxSize().drawBehind { with(move) { draw() } })
}

/** [picture], [own] large, filling [box] whole, what does not fit left out. */
private fun DrawScope.cover(picture: GraphicsLayer, own: Size, box: Rect, alpha: Float) {
    val s = max(box.width / own.width, box.height / own.height)
    picture.alpha = alpha
    picture.pivotOffset = Offset.Zero
    picture.scaleX = s
    picture.scaleY = s
    picture.translationX = box.center.x - own.width * s / 2
    picture.translationY = box.center.y - own.height * s / 2
    drawLayer(picture)
}
