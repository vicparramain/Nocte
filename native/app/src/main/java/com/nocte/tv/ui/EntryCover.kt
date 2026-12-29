package com.nocte.tv.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.Startup
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.MarkSize
import com.nocte.tv.ui.look.Type
import kotlinx.coroutines.delay

/** The line's middle under the loader's, which is the screen's: half the mark (56), a gap of 32, half the line (34). */
private const val WORDS_BELOW = 28 + 32 + 17

/** How long the line takes to come in (Movimiento's limits). */
private const val WORDS_IN_MS = 240

/**
 * Nocte's cover at its start: the night's ground alone (res/values/colors.xml's brand_night, the kit's Look.Night), which
 * Android's splash draws too (themes.xml: Nocte's mark rising on it where Android draws a splash's icon, which Google TV
 * doesn't), so the splash fades into it unseen (Startup), and which a start as the TV's home, given no splash by
 * Android, opens on. It holds over Inicio's first listing
 * (InicioWait): the kit's loader comes in its middle once the wait has lasted, and after [InicioWait.WORDS_MS] a line
 * under it of what it waits for, the network or Jellyfin; it fades into Inicio in [Startup.FADE_MS] as the listing
 * comes, or into the apps alone once the grace is over.
 */
@Composable
internal fun EntryCover(waiting: Boolean, online: Boolean) {
    val alpha by animateFloatAsState(if (waiting) 1f else 0f, tween(Startup.FADE_MS.toInt(), easing = FastOutSlowInEasing),
        label = "cover")
    if (alpha <= 0f) return
    var told by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(InicioWait.WORDS_MS)
        told = true
    }
    val words by animateFloatAsState(if (told && waiting) 1f else 0f, tween(WORDS_IN_MS, easing = FastOutSlowInEasing),
        label = "words")
    Box(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }.background(colorResource(R.color.brand_night)),
        contentAlignment = Alignment.Center) {
        LoadingMark(waiting, size = MarkSize.MEDIUM)
        BasicText(stringResource(if (online) R.string.cover_jellyfin else R.string.cover_network),
            style = Type.emptyLine.copy(textAlign = TextAlign.Center),
            modifier = Modifier.offset(y = WORDS_BELOW.dp).graphicsLayer { this.alpha = words })
    }
}
