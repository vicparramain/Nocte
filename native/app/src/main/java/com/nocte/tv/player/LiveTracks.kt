package com.nocte.tv.player

import com.nocte.tv.ui.look.panelComes
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.live.Channel
import com.nocte.tv.live.Guide
import com.nocte.tv.live.Schedule
import com.nocte.tv.ui.fullTitle
import com.nocte.tv.ui.look.VideoFacts
import com.nocte.tv.ui.look.VideoGrid
import com.nocte.tv.ui.look.VideoPanel
import com.nocte.tv.ui.look.VideoPanelList
import com.nocte.tv.ui.look.VideoPanelTitle
import com.nocte.tv.ui.look.VideoTitle
import com.nocte.tv.ui.look.panelShade
import kotlinx.coroutines.android.awaitFrame

/**
 * Audio y subtítulos over a channel (the user's review on the TV: En directo had no way to put subtitles on or off): the
 * panel over the video ([VideoPanel], board 22) with the video player's own groups ([TrackGroups]) over the channel, which
 * goes on playing as it opens, as live TV cannot wait: no «En pausa» under what is on, no Más (Sincronización and the
 * Temporizador are a title's), no translation. It lists the stream's own tracks: a library channel's file as the video
 * player lists them, a broadcaster's HLS stream as Media3 finds them (its sounds, its subtitles, its closed captions). A
 * pick plays at once and is kept for the channel, which takes it again the next time it is put on (Playback's
 * channel_tracks.json), while Ajustes keeps a series' picks (Recordar audio y subtítulos por serie).
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun AnimatedVisibilityScope.LiveTracksPanel(playback: Playback, channel: Channel?, guide: Guide, now: () -> Long) {
    val first = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().panelShade()) {
        // What is on, top left, clear of the panel
        channel?.let {
            val on by remember(channel, guide, now) { derivedStateOf { Schedule.now(guide[channel.key], now()) } }
            Column(Modifier.padding(start = VideoGrid.SIDE.dp, top = VideoGrid.TAG_TOP.dp).width(WORDS_W.dp)) {
                VideoTitle(on?.let { fullTitle(it) } ?: channel.name)
                if (on != null) VideoFacts(channel.name, Modifier.padding(top = VideoGrid.FACTS_GAP.dp))
            }
        }
        VideoPanel(Modifier
            .align(Alignment.TopEnd)
            .then(panelComes())
            .focusProperties {
                left = FocusRequester.Cancel
                right = FocusRequester.Cancel
            }) {
            VideoPanelTitle(stringResource(R.string.player_audio_subtitles))
            VideoPanelList { TrackGroups(playback, first, live = true) }
        }
        // As the list shows: on the sound playing, or on the subtitles where the channel has one sound
        LaunchedEffect(Unit) {
            awaitFrame()
            runCatching { first.requestFocus() }
        }
    }
}

/** What is on beside the panel: from the screen's side to a side's room before the panel. */
private const val WORDS_W = 1920 - VideoGrid.PANEL_SPAN - 2 * VideoGrid.SIDE
