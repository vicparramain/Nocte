package com.nocte.tv.ui.look

import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * What comes after its screen has shown (a row once Jellyfin answers, a pill, a line, a picture's words) fades in where
 * it stands over [Motion.FADE_MS], never popping in nor moving what is already there (look.md, rule 9). It starts at
 * nothing as it is first composed, so a part that comes late fades in whatever its screen does. Not for what scrolls into
 * view (a lazy list's cards are composed as they come): that is already there.
 */
fun Modifier.appear(): Modifier = composed {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { Moves.steady(shown, 1f, Motion.FADE_MS, Motion.Decelerate) }
    graphicsLayer {
        alpha = shown.value
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

/**
 * What comes and goes over a screen and is no larger than itself (a note, a video's offers): fading on its own draws, so its
 * shadow and its focus's ring, past its edges, fade with it (Compose's own fade cuts them there).
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun Fades(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    AnimatedVisibility(visible, modifier, enter = EnterTransition.None, exit = ExitTransition.None) {
        val shown = transition.animateFloat({ Motion.fade() }, label = "fades") { if (it == EnterExitState.Visible) 1f else 0f }
        Box(Modifier.graphicsLayer {
            alpha = shown.value
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }) { content() }
    }

/** [content] fading in where it stands as it first comes ([appear]). */
@Composable
fun Appear(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.appear()) { content() }
}

/**
 * A screen's coming and going (look.md, 16: the one move of what opens). It fades in over what showed a touch nearer the room than
 * it stands ([Motion.NEAR]), and lands; closed, it lifts off again as it fades. Menos animaciones: it only fades.
 */
@Stable
class Arrival {
    /** How much of it shows, 0 to 1. */
    val shown = Animatable(0f)
    /** How near the room it is: 1 as it starts to come, 0 in its place. */
    val near = Animatable(1f)

    /** It comes: [whole] once nothing shows through it, a moment before it has landed. */
    suspend fun come(whole: () -> Unit = {}) = coroutineScope {
        launch { Moves.steady(near, 0f, Motion.LAND_MS, Motion.Glide) }
        Moves.steady(shown, 1f, Motion.PAGE_IN_MS, Motion.Decelerate)
        whole()
    }

    suspend fun go() = coroutineScope {
        launch { Moves.steady(near, 1f, Motion.PAGE_OUT_MS, Motion.Decelerate) }
        Moves.steady(shown, 0f, Motion.PAGE_OUT_MS, Motion.Decelerate)
    }
}

/** A whole screen as [arrival] has it. */
fun Modifier.fadesWhole(arrival: Arrival): Modifier = fadesWhole({ arrival.near.value }) { arrival.shown.value }

/**
 * A whole screen as it comes and goes ([shown], 0 to 1, and how [near] the room it is, else as much as it does not show): one
 * picture of it, drawn once and laid over what showed, so nothing of it lets through what it covers. Faded piece by piece ([pageFade]) the ground that melts a head's artwork into the page thinned out
 * with the page, and the artwork stood there cut out until it was whole (the household, 31 December 2026: «mientras abre o cierra
 * el arte pierde el fundido y se ve la imagen recortada»). Larger as it comes, never smaller: no edge of it is ever seen on the
 * screen. Whole and landed, it has no layer.
 */
fun Modifier.fadesWhole(near: (() -> Float)? = null, shown: () -> Float): Modifier = graphicsLayer {
    val now = shown()
    val size = 1f + Motion.zoom(Motion.NEAR) * (near?.invoke() ?: (1f - now))
    alpha = now
    scaleX = size
    scaleY = size
    compositingStrategy = if (now < 1f || size > 1f) CompositingStrategy.Offscreen else pageFade
}

/**
 * What takes the whole screen (the player, a trailer, a game): it fades in over what showed, which draws until this is whole
 * ([onWhole]). [comes] false as it is first composed, it is there at once: it takes the place of another that had the screen.
 */
fun Modifier.comesOver(comes: Boolean, onWhole: () -> Unit): Modifier = composed {
    val shown = remember { Animatable(if (comes) 0f else 1f) }
    LaunchedEffect(Unit) {
        try {
            if (shown.value < 1f) Moves.steady(shown, 1f, Motion.PAGE_IN_MS, Motion.Decelerate)
        } finally {
            onWhole()
        }
    }
    graphicsLayer {
        alpha = shown.value
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

/** Once what had the whole screen has gone ([over] no more), its black fades from the screen under it. */
@Composable
fun BlackLeaves(over: Boolean) {
    val left = remember { Animatable(0f) }
    LaunchedEffect(over) { if (over) left.snapTo(1f) else Moves.steady(left, 0f, Motion.PAGE_IN_MS, Motion.Decelerate) }
    if (!over) Spacer(Modifier.fillMaxSize().drawBehind { if (left.value > 0f) drawRect(Color.Black, alpha = left.value) })
}
