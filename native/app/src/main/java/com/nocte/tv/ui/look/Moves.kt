package com.nocte.tv.ui.look

import android.view.Choreographer
import android.view.KeyEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * What the app's moves share (look.md, 16). There is one kind of move, a short fade with hardly any way to go: a page, a panel
 * ([Settles]), the desktop to its rows ([DeskPass]), what is carried ([Carries]). None is longer than about a third of a
 * second but an app's, which covers the time Android takes to bring it ([Opens]), and none makes the household wait: any key ends whatever runs, at once and in its last state, and then acts as ever
 * ([key], [endedByKeys]).
 */
object Moves {
    private val running = ArrayList<() -> Unit>()
    /** Those on their way across the screen. */
    private val flying = ArrayList<() -> Unit>()
    private val air = MutableStateFlow(false)
    /** Those that give the focus back as they end. */
    private val giving = ArrayList<() -> Unit>()

    /** A key went down: what runs is over. True where the focus is only now on its way back to the screen ([HeldKeys]). */
    fun key(): Boolean {
        if (running.isEmpty()) return false
        val all = running.toList()
        val gives = all.any { it in giving }
        running.clear()
        giving.clear()
        flying.clear()
        air.value = false
        all.forEach { it() }
        return gives
    }

    /** [end] puts a move in its last state; [givesBack], the focus goes back to the screen as it does (a dialog's going). */
    internal fun begin(end: () -> Unit, givesBack: Boolean = false) {
        running += end
        if (givesBack) giving += end
    }

    /** [end]'s move is on its way, or [on] false, over: nothing else comes to the screen meanwhile ([calm]). */
    internal fun aloft(end: () -> Unit, on: Boolean = true) {
        if (on && end in running && end !in flying) flying += end
        if (!on) flying -= end
        air.value = flying.isNotEmpty()
    }

    /** Something is on its way across the screen: what lives or glides under it keeps still. */
    val flies: Boolean get() = air.value

    /**
     * Until nothing is on its way: what a page heard, and a picture just decoded, wait here before they come to the screen.
     * Either composed or loaded in the middle of a move took two frames of it at once (a title's page, the TV, 30 December
     * 2026: 28 ms of the page's words at 450 ms, 22 ms of the GPU's memory twice), and the household saw it: «tiene tirones».
     */
    suspend fun calm() {
        if (air.value) withTimeoutOrNull(CALM_MOST_MS) { air.first { !it } }
    }

    /** The pictures' decoding, between the moves ([calm]). */
    val decoding: CoroutineDispatcher = object : CoroutineDispatcher() {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            if (!air.value) return Dispatchers.IO.dispatch(context, block)
            scope.launch {
                calm()
                block.run()
            }
        }
    }

    /**
     * [value] to [end] in [ms], by the frames there were ([play]): a page that takes a long frame as it starts goes on from where
     * it was, where a clock's own animation leapt to its middle (Ajustes, the household, 30 December 2026: «salta raro»).
     */
    internal suspend fun steady(value: Animatable<Float, AnimationVector1D>, end: Float, ms: Int, easing: Easing) {
        val from = value.value
        var now = 0f
        var last = withFrameNanos { it }
        while (now < ms / 1000f) {
            withFrameNanos {
                now += ((it - last) / 1e9f).coerceAtMost(LEAP)
                last = it
            }
            value.snapTo(between(from, end, easing.transform((now * 1000f / ms).coerceIn(0f, 1f))))
        }
        value.snapTo(end)
    }

    /** [move], a page's fade: what the page hears, and its pictures, wait for its end ([calm]). */
    suspend fun quietly(move: suspend () -> Unit) {
        val end = {}
        begin(end)
        aloft(end)
        try {
            move()
        } finally {
            over(end)
        }
    }

    /** Longer than any move: nothing waits for one that was lost. */
    private const val CALM_MOST_MS = 1200L

    internal fun over(end: () -> Unit) {
        running -= end
        giving -= end
        aloft(end, false)
    }

    /**
     * [seconds] of a move, frame by frame. A screen that is composed as a move starts takes some frames' time at once: the
     * move waits for it, where it would have leapt to its middle. Over before its time once it is no longer [going].
     */
    internal suspend fun play(seconds: Float, going: () -> Boolean = { true }, frame: (Float) -> Unit) {
        var now = 0f
        var last = withFrameNanos { it }
        frame(0f)
        while (now < seconds && going()) withFrameNanos {
            now += ((it - last) / 1e9f).coerceAtMost(LEAP)
            last = it
            frame(now)
        }
    }

    /** The most of a move one frame takes. */
    private const val LEAP = .034f
}

/**
 * No key is lost to a move: one that finds a dialog on its way out ends it, and waits the few frames the focus takes to be
 * back on the screen under it, with whatever comes after it; then [act] has them, in their order.
 */
class HeldKeys(private val act: (KeyEvent) -> Unit) {
    private val waiting = ArrayDeque<KeyEvent>()
    private var acting = false

    /** Every key of the window comes here first: true where it waits. */
    fun takes(event: KeyEvent): Boolean {
        if (acting) return false
        // A key held (OK, whose menu comes while it is) is no new one
        val gives = event.action == KeyEvent.ACTION_DOWN && (event.repeatCount == 0 || event.keyCode !in OK) && Moves.key()
        if (!gives && waiting.isEmpty()) return false
        waiting += event
        if (gives) after(FOCUS_FRAMES)
        return true
    }

    private fun after(frames: Int) {
        Choreographer.getInstance().postFrameCallback { if (frames > 1) after(frames - 1) else release() }
    }

    private fun release() {
        acting = true
        try {
            while (waiting.isNotEmpty()) act(waiting.removeFirst())
        } finally {
            acting = false
        }
    }

    private companion object {
        val OK = setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER)
        /** The screen composed without the dialog, its focus asked for, and given. */
        const val FOCUS_FRAMES = 4
    }
}

/** The screens' root: the key that comes while a move runs ends it, and goes on ([Moves.key]). */
fun Modifier.endedByKeys(): Modifier = onPreviewKeyEvent {
    if (it.type == KeyEventType.KeyDown) Moves.key()
    false
}

/**
 * A piece kept as one picture on the GPU, with [room] round it for its shadow, its light and what it says past its edges: a move
 * of it ([layer]'s) moves the picture, and a change in it paints again what changed and no more. The desktop drew all its pieces
 * in every frame of whatever moved over it or in it, 350 draws and 18 ms (the TV, 30 December 2026): twice a frame's time.
 */
internal fun Modifier.keptAs(room: Dp, layer: GraphicsLayerScope.() -> Unit): Modifier = this
    .layout { measurable, constraints ->
        val more = room.roundToPx()
        val placed = measurable.measure(constraints.offset(2 * more, 2 * more))
        layout(placed.width - 2 * more, placed.height - 2 * more) { placed.place(-more, -more) }
    }
    .graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
        layer()
    }
    .padding(room)

/** Where a piece stands on the screen, its layers' moves with it, whole even past the screen's edge. */
internal fun LayoutCoordinates.onScreen(): Rect = findRootCoordinates().localBoundingBoxOf(this, clipBounds = false)

internal fun between(a: Float, b: Float, u: Float): Float = a + (b - a) * u

internal fun between(a: Rect, b: Rect, u: Float): Rect =
    Rect(between(a.left, b.left, u), between(a.top, b.top, u), between(a.right, b.right, u), between(a.bottom, b.bottom, u))

/** [this] as large as [times], about its middle. */
internal fun Rect.sized(times: Float): Rect = Rect(center.x - width * times / 2, center.y - height * times / 2, center.x + width * times / 2,
    center.y + height * times / 2)
