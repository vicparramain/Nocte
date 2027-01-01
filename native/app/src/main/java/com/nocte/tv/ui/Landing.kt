package com.nocte.tv.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.heldWaits
import com.nocte.tv.ui.look.pageFade
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * How a column of rows moves as the focus goes from row to row (Buscar's results, Mi lista, Música, Directo): the focused
 * row's heading lands on one line, every time, on the app's follow from where the row was ([Motion.follow], as every list
 * and row); with Menos animaciones it is there at once, and the rows come up in a fade ([fade], Motion's). [shift] is how
 * far below that line the focused row is drawn: 0 once it has landed. The column is drawn from it and from where the
 * focused row lies in the same frame, so a row that comes or goes above the focused one never moves it; a key held down
 * takes the glide on from where the row is, at its speed, never queueing a move after another. Until 29 December 2026 a
 * glide started again at each press, at its fastest each time.
 */
internal class Landing(private val scope: CoroutineScope) {
    var shift by mutableFloatStateOf(0f)
        private set
    val fade = Animatable(1f)
    private var glide: Job? = null
    /** How fast [shift] goes as the next press takes its glide on, per second. */
    private var speed = 0f

    /** The focus went to a row now drawn [from] px below the line: it glides up to it (above it, a negative [from], down). */
    fun land(from: Float) {
        glide?.cancel()
        if (from == 0f) {
            shift = 0f
            speed = 0f
            return
        }
        if (Motion.less) {
            shift = 0f
            speed = 0f
            glide = scope.launch {
                fade.snapTo(.2f)
                fade.animateTo(1f, Motion.fade())
            }
            return
        }
        shift = from
        glide = scope.launch {
            animate(from, 0f, initialVelocity = speed, animationSpec = Motion.follow()) { value, velocity ->
                shift = value
                speed = velocity
            }
            speed = 0f
        }
    }

    fun stop() {
        glide?.cancel()
        speed = 0f
    }
}

/**
 * On the column [landing] moves: drawn so far up that the focused row, [top] down it (the board's pixels), is where the glide has
 * it, in the rows' fade with Menos animaciones; a held key keeps to the glide's pace ([heldWaits]).
 */
internal fun Modifier.landsOn(landing: Landing, top: () -> Int): Modifier = heldWaits { landing.shift }.graphicsLayer {
    translationY = -(top() - landing.shift).dp.toPx()
    alpha = landing.fade.value
    compositingStrategy = pageFade
}

/** A [Landing] for the column, new (at its first line) whenever one of [keys] changes. */
@Composable
internal fun rememberLanding(vararg keys: Any?): Landing {
    val scope = rememberCoroutineScope()
    val landing = remember(*keys) { Landing(scope) }
    DisposableEffect(landing) { onDispose { landing.stop() } }
    return landing
}
