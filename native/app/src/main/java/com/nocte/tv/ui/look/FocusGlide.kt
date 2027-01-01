package com.nocte.tv.ui.look

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * A piece's focus as it comes and goes, 0 to 1: [cinemaFocus]'s spring, from the same frame, told by the piece's focus
 * events ([focus]) and read only where the piece is drawn or placed ([value], [focused], [onTopWhileFocused]). A press
 * along a row then composes neither the card it leaves nor the one it reaches (until 29 December 2026 each did, twice a
 * press, and their pictures' and words' parts with them: the household's rows «a trompicones» on the Streamer).
 */
@Stable
class FocusGlide internal constructor(private val scope: CoroutineScope, internal var ms: Int) : State<Float> {
    private val glide = Animatable(0f, visibilityThreshold = VISIBLE)

    /** The piece holds the focus: read where it is placed or drawn, never where it is composed. */
    var focused by mutableStateOf(false)
        private set

    override val value: Float get() = glide.value

    /** The piece's focus came or went (its onFocusChanged). */
    fun focus(on: Boolean) {
        if (on == focused) return
        focused = on
        val target = if (on) 1f else 0f
        scope.launch {
            // animateFloatAsState's moment: the frame that would have composed the change, then the spring from the next,
            // taking on the one under way at its speed
            withFrameNanos {}
            if (focused != on || glide.targetValue == target) return@launch
            // Under something on its way it is there at once: gliding, it had the whole screen under a card drawn again in every frame
            if (Moves.flies) {
                glide.snapTo(target)
                return@launch
            }
            val settle = Motion.settle<Float>(ms)
            glide.animateTo(target, spring(settle.dampingRatio, settle.stiffness, VISIBLE))
        }
    }

    private companion object {
        /** animateFloatAsState's: the spring settles within a hundredth. */
        const val VISIBLE = .01f
    }
}

/** A [FocusGlide] for a piece settling in about [ms] ([Cinema.FOCUS_MS], Vesper Home's 160). */
@Composable
fun rememberFocusGlide(ms: Int = Cinema.FOCUS_MS): FocusGlide {
    val scope = rememberCoroutineScope()
    return remember(scope) { FocusGlide(scope, ms) }.also { it.ms = ms }
}

/**
 * Modifier.zIndex(1) while [glide] holds the focus, read where the piece is placed: the focused card over its neighbours
 * (its zoom and glow), its focus coming or going composing nothing.
 */
fun Modifier.onTopWhileFocused(glide: FocusGlide): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) { placeable.place(0, 0, zIndex = if (glide.focused) 1f else 0f) }
}
