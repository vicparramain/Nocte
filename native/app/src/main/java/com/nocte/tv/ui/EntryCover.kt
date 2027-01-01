package com.nocte.tv.ui

import com.nocte.tv.ui.look.pageFade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import com.nocte.tv.R
import com.nocte.tv.Startup
import com.nocte.tv.ui.look.BrisaGround
import com.nocte.tv.ui.look.Opening
import com.nocte.tv.ui.look.WaitCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Nocte's cover at its start: the ground of the look in use, so an entry never flashes the other variant, which a start as the
 * TV's home, given no splash by Android, opens on (elsewhere Android's splash, the brand's night, fades into it: Startup). It
 * lies under Nocte's opening ([Opening]), which leaves it to be seen where the start takes long. It
 * holds over Inicio's first listing (InicioWait): the kit's wait ([WaitCard], board 16) comes in its middle once the wait has
 * lasted, with what it waits for, the network or Jellyfin (without one, the desktop itself); it fades into Inicio in [Startup.FADE_MS] as the listing comes, or
 * into the apps alone once the grace is over.
 */
@Composable
internal fun EntryCover(waiting: Boolean, online: Boolean, jellyfin: Boolean = true) {
    // The opening goes once the desktop is drawn under it, its landscape too, or where the start takes long, to show what it waits for
    LaunchedEffect(waiting, online) {
        if (waiting) delay(Opening.patience(online)) else withTimeoutOrNull(DESK_MS) { while (!DeskCover.whole()) withFrameNanos {} }
        Opening.leave()
    }
    val alpha by animateFloatAsState(if (waiting) 1f else 0f, if (Opening.covers) snap() else
        tween(Startup.FADE_MS.toInt(), easing = FastOutSlowInEasing), label = "cover")
    if (alpha <= 0f) return
    Box(Modifier.fillMaxSize().graphicsLayer {
        this.alpha = alpha
        compositingStrategy = pageFade
    }, contentAlignment = Alignment.Center) {
        BrisaGround()
        // Once the opening is off it: never its card over the mark
        if (!Opening.covers) WaitCard(stringResource(if (!jellyfin) R.string.cover_desk else if (online) R.string.cover_jellyfin else R.string.cover_network))
    }
}

/** How long the opening waits for the desktop its listing makes. */
private const val DESK_MS = 2_500L
