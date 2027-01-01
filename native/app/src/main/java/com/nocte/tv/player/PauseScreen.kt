package com.nocte.tv.player

import com.nocte.tv.ui.look.pageFade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.nocte.tv.R
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.NowPlaying
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.jellyfin.spokenRating
import com.nocte.tv.ui.look.BUTTON_H
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.KeyHint
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.VideoCaps
import com.nocte.tv.ui.look.VideoFacts
import com.nocte.tv.ui.look.VideoGrid
import com.nocte.tv.ui.look.VideoTimeline
import com.nocte.tv.ui.look.VideoTimes
import com.nocte.tv.ui.look.VideoWords
import com.nocte.tv.ui.look.pausedShade

/**
 * The pause, left alone (board 23, over the video itself since 31 December 2026: the title's picture had taken its place):
 * the frame it was left at, dimmed, and on it, each in the place the controls give it, what plays, its facts and its plot,
 * the bar where it waits with its times, and at the top right the time and when it would end if it went on now. The keys'
 * hint stands where the controls do: any key takes back to them.
 */
@Composable
internal fun PauseScreen(controls: Controls, playback: Playback, xray: Boolean = false, scenes: Boolean = false) {
    val now = playback.nowPlaying ?: return
    val title = now.title
    Box(Modifier.fillMaxSize().pausedShade()) {
        VideoTop(controls, playback, ends = R.string.player_if_now)
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()
            .padding(start = VideoGrid.SIDE.dp, end = VideoGrid.SIDE.dp, bottom = VideoGrid.FOOT.dp)) {
            VideoCaps(stringResource(R.string.player_watching))
            PlayingLogo(now, PAUSE_LOGO_W, PAUSE_LOGO_H, Modifier.padding(top = Space.S16.dp))
            episodeLine(now)?.let { VideoFacts(it, Modifier.padding(top = VideoGrid.FACTS_GAP.dp)) }
            pauseFacts(now)?.let { VideoFacts(it, Modifier.padding(top = VideoGrid.FACTS_GAP.dp)) }
            title.overview?.let { plot ->
                BasicText(plot, Modifier.padding(top = Space.S16.dp).widthIn(max = PAUSE_PLOT_W.dp), style = VideoWords.plot,
                    maxLines = PAUSE_PLOT_LINES, overflow = TextOverflow.Ellipsis)
            }
            VideoTimeline({ controls.share(controls.at) }, Modifier.padding(top = VideoGrid.BAR_GAP.dp))
            VideoTimes({ PlayerTime.of(controls.at) }, { PlayerTime.left(controls.at, controls.duration) },
                Modifier.padding(top = VideoGrid.TIMES_GAP.dp))
            // As high as the controls are: the bar stays where they had it
            Row(Modifier.padding(top = VideoGrid.GROUP_GAP.dp).height(BUTTON_H.dp),
                Arrangement.spacedBy(Space.S16.dp), Alignment.Bottom) {
                KeyHint(stringResource(when (title.kind) {
                    Kind.EPISODE -> R.string.player_paused_episode
                    Kind.MOVIE -> R.string.player_paused_film
                    else -> R.string.player_paused_video
                }), icon = Icons.pause)
                // What a paused video offers, one key away
                val offered = when {
                    xray && scenes -> R.string.player_paused_both
                    xray -> R.string.player_paused_xray
                    scenes -> R.string.player_paused_scenes
                    else -> null
                }
                if (offered != null) KeyHint(stringResource(offered))
            }
        }
    }
}

/** The pause's logo at its largest, and its plot: how wide and how many lines. */
private const val PAUSE_LOGO_W = 560
private const val PAUSE_LOGO_H = 130
private const val PAUSE_PLOT_W = 900
private const val PAUSE_PLOT_LINES = 4

/** The pause's facts in one line: the rating with its star, the year, how long, the genres. */
@Composable
private fun pauseFacts(now: NowPlaying): String? {
    val title = now.title
    return listOfNotNull(title.rating?.let { ratingWords(it) }, title.year?.toString(), title.minutes?.let { spokenMinutes(it) },
        title.genres.joinToString(" · ").ifEmpty { null }).joinToString(" · ").ifEmpty { null }
}

/** A rating in a line of facts, «★ 7,8»: the kit's lines draw its star (WordLine). */
internal fun ratingWords(rating: Float): String = "\u2605 " + spokenRating(rating)

/**
 * The title's picture filling the screen (board 05: in the player, its end alone), fading in over the video as it comes; the
 * video stays where the title has none.
 */
@Composable
internal fun TitlePicture(url: String?, modifier: Modifier = Modifier) {
    if (url == null) return
    val context = LocalPlatformContext.current
    var ready by remember(url) { mutableStateOf(false) }
    val shown = animateFloatAsState(if (ready) 1f else 0f, Motion.fade(), label = "picture")
    AsyncImage(model = remember(url) { ImageRequest.Builder(context).data(url).size(PageGrid.W, PageGrid.H).build() },
        contentDescription = null, onSuccess = { ready = true }, contentScale = ContentScale.Crop,
        modifier = modifier.fillMaxSize().graphicsLayer {
            alpha = shown.value
            compositingStrategy = pageFade
        })
}
