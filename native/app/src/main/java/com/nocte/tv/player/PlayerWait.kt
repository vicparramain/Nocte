package com.nocte.tv.player

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nocte.tv.jellyfin.NowPlaying
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.VideoGrid
import com.nocte.tv.ui.look.VideoWait
import com.nocte.tv.ui.look.VideoWords
import com.nocte.tv.ui.look.rememberLoadingShown
import com.nocte.tv.ui.look.videoGround

/** The names over the moon end this far over the screen's middle, clear of it. */
private const val WAIT_FOOT = PageGrid.H / 2 - Space.S64 - Space.S48
private const val WAIT_LOGO_W = 560
private const val WAIT_LOGO_H = 120
private const val WAIT_LINE_W = 1100

/**
 * What waits in the player and over a trailer: the player's own black, what is
 * coming named in the middle ([content]) and under it the moon ([LoadingMark], board 16), white over a soft dark glow as it
 * lies on a video too. [shown], how much of the black there is: none for a wait mid-play, where the moon
 * stands on the video.
 */
@Composable
internal fun WaitScreen(waiting: Boolean, shown: () -> Float, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val covers by remember { derivedStateOf { shown() > 0f } }
    Box(modifier.fillMaxSize()) {
        if (covers) Box(Modifier.fillMaxSize().graphicsLayer {
            alpha = shown()
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }.videoGround()) {
            Column(Modifier.fillMaxWidth().height(WAIT_FOOT.dp), verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.CenterHorizontally) { content() }
        }
        VideoWait(waiting, Modifier.fillMaxSize())
    }
}

/** The name in a wait's middle: the title's logo, whole, or its name; and under it what [line] says. */
@Composable
internal fun WaitName(logo: String?, name: String, line: String?) {
    PlayerLogo(logo, name, WAIT_LOGO_W, WAIT_LOGO_H, centered = true)
    line?.let {
        BasicText(it, Modifier.padding(top = VideoGrid.FACTS_GAP.dp).widthIn(max = WAIT_LINE_W.dp),
            style = VideoWords.facts.copy(textAlign = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * What the player shows while it waits: from its opening until the first frame, and again while the next episode loads, the
 * black with what is coming and the moon ([WaitScreen]); mid-play, while Media3 waits for data (a seek, a track switch, a
 * slow network), the moon alone over the video. Never while paused, as a paused player is not loading. PlayerScreen draws
 * it over the video and under the controls; the moon shows only once a wait has lasted 400 ms.
 */
@Composable
internal fun PlayerWait(playback: Playback) {
    val opening = opening(playback)
    val waiting = playback.finished == null && !playback.paused && (opening || playback.buffering)
    val cover = rememberLoadingShown(waiting && opening)
    // The first wait is there from the first frame: the player fades in over the page with it (Modifier.comesOver)
    var begun by remember { mutableStateOf(playback.started) }
    if (playback.started && !begun) SideEffect { begun = true }
    WaitScreen(waiting, { if (!begun && opening(playback)) 1f else cover.value }) { playback.nowPlaying?.let { WaitName(it) } }
}

private fun opening(playback: Playback): Boolean = !playback.started && playback.finished == null

@Composable
private fun WaitName(now: NowPlaying) = WaitName(now.title.logo, now.title.name, episodeLine(now))
