package com.nocte.tv.player

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.nocte.tv.R
import com.nocte.tv.ai.CatchUpView
import com.nocte.tv.anime.Filler
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.ui.look.ActionPill
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Tag
import com.nocte.tv.ui.look.VideoGrid
import com.nocte.tv.ui.look.VideoNotice

/*
 * What a moment of the video offers by itself (boards 23 and 22), always the kit's: a part's skip, the way back to one
 * skipped alone, Ponme al día, and the next episode with ¿Sigues ahí?
 */

/**
 * The line of what a moment offers with no controls up: at the foot's right (or its left), level with what plays, where
 * the controls have it too, so it stays as they come. It rises [rise] pixels as it fades in.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun AnimatedVisibilityScope.OfferLine(rise: Int, side: Alignment = Alignment.BottomEnd, content: @Composable RowScope.() -> Unit) {
    Box(Modifier.fillMaxSize().padding(start = VideoGrid.SIDE.dp, end = VideoGrid.SIDE.dp, bottom = VideoGrid.OFFER_FOOT.dp)) {
        Row(Modifier.align(side).animateEnterExit(enter = slideInVertically(Motion.glide()) { rise }, exit = ExitTransition.None),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp),
            content = content)
    }
}

/** An offer alone on the screen: it takes the focus as it comes, and keeps it. */
internal fun Modifier.offered(focus: FocusRequester): Modifier = focusRequester(focus).focusProperties {
    left = FocusRequester.Cancel
    right = FocusRequester.Cancel
    up = FocusRequester.Cancel
    down = FocusRequester.Cancel
}

/**
 * Saltar intro (board 23), the kit's button; [alone], with no controls up to tell it on the bar, how long the part still
 * is on a tag before it, which reads on any picture.
 */
@Composable
internal fun SkipOffer(segment: Segment, controls: Controls, alone: Boolean, modifier: Modifier = Modifier, onSkip: () -> Unit) {
    val intro = segment.kind == SegmentKind.INTRO
    if (alone) {
        val left by remember(segment, controls) { derivedStateOf { PlayerTime.of((segment.endMs - controls.position).coerceAtLeast(0L)) } }
        Tag(stringResource(if (intro) R.string.player_intro_ends else R.string.player_recap_ends, left), onArt = true)
    }
    ActionPill(stringResource(if (intro) R.string.player_skip_intro else R.string.player_skip_recap), Icons.skip, onSkip, modifier)
}

/** After a part skipped by itself (Kodyfin's): "Intro saltada" and Ver la intro, in Saltar intro's place. */
@Composable
internal fun TakeBackOffer(part: Segment, modifier: Modifier = Modifier, onTakeBack: () -> Unit) {
    val intro = part.kind == SegmentKind.INTRO
    Tag(stringResource(if (intro) R.string.player_intro_skipped else R.string.player_recap_skipped), onArt = true)
    ActionPill(stringResource(if (intro) R.string.player_watch_intro else R.string.player_watch_recap), Icons.restart, onTakeBack, modifier)
}

/** Ponme al día's offer at playback (Kodyfin's): Ponme al día and "Lo dejaste hace 12 días". */
@Composable
internal fun CatchUpOffer(view: CatchUpView, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    ActionPill(stringResource(R.string.catch_up), Icons.spark, onOpen, modifier)
    leftAgo(view.lastPlayed)?.let { ago -> Tag(ago.replaceFirstChar { it.uppercaseChar() }, onArt = true) }
}

/**
 * The next episode as the credits begin (board 22's notice, with board 23's buttons): its still, how long until it plays by
 * itself, its name and its facts, past a run of filler what is skipped, Ver ahora and Ver créditos, and the count's bar,
 * which runs a second at a time (a pause holds it). The third episode in a row with no key, or an hour and a half with
 * none, asks ¿Sigues ahí? instead ([StillThere]): no count, Seguir viendo and Salir. At the top left, whose credits these are.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun AnimatedVisibilityScope.NextNotice(controls: Controls, playback: Playback, asking: Boolean, first: FocusRequester,
                                                rise: Int, onNow: () -> Unit, onCredits: () -> Unit, onLeave: () -> Unit) {
    val episode = playback.next ?: return
    val counts = !asking && controls.counting
    Box(Modifier.fillMaxSize()) {
        playback.nowPlaying?.let { playing ->
            val numbers = playing.title.season?.let { season ->
                playing.title.episode?.let { number -> stringResource(R.string.season_episode, season, number) }
            }
            (numbers ?: playing.title.episodeName)?.let { credits ->
                Tag(stringResource(R.string.player_credits_of, credits),
                    Modifier.padding(start = VideoGrid.SIDE.dp, top = VideoGrid.TAG_TOP.dp), onArt = true)
            }
        }
        val total = controls.countdownTotal.coerceAtLeast(1)
        val done = animateFloatAsState(if (counts) (total - controls.countdown).toFloat() / total else 0f, Motion.fade(), label = "count")
        VideoNotice(
            eyebrow = when {
                asking -> stringResource(R.string.player_still_there)
                // Sin cuenta atrás, or credits that may have a scene after them: the notice only says what comes
                !counts -> stringResource(R.string.player_next_episode)
                else -> stringResource(R.string.player_next_in, controls.countdown)
            },
            name = listOfNotNull(episode.number?.toString(), episode.name).joinToString(" · "),
            modifier = Modifier.align(Alignment.BottomEnd).padding(VideoGrid.PANEL_OUT.dp)
                .animateEnterExit(enter = slideInVertically(Motion.glide()) { rise }, exit = ExitTransition.None),
            lines = nextLines(playback),
            bar = if (counts) ({ done.value }) else null,
            picture = { EpisodeStill(episode.still) }) {
            ActionPill(stringResource(if (asking) R.string.player_keep_watching else R.string.player_watch_now), Icons.play, onNow,
                Modifier.focusRequester(first).focusProperties {
                    left = FocusRequester.Cancel
                    up = FocusRequester.Cancel
                    down = FocusRequester.Cancel
                }, primary = true)
            ActionPill(stringResource(if (asking) R.string.player_leave else R.string.player_watch_credits),
                if (asking) Icons.exit else Icons.film, if (asking) onLeave else onCredits, Modifier.focusProperties {
                    right = FocusRequester.Cancel
                    up = FocusRequester.Cancel
                    down = FocusRequester.Cancel
                })
        }
    }
}

/** The next episode's facts, and past a run of filler (Saltar episodios de relleno) the episodes it leaves out. */
@Composable
private fun nextLines(playback: Playback): List<String> {
    val episode = playback.next ?: return emptyList()
    val numbers = if (episode.season != null && episode.number != null) {
        stringResource(R.string.season_episode, episode.season, episode.number)
    } else null
    val facts = listOfNotNull(numbers, episode.minutes?.let { spokenMinutes(it) }).joinToString(" · ").ifEmpty { null }
    val skipped = playback.nextSkips?.let { run ->
        val words = LocalContext.current
        val span = Filler.span(run, { words.getString(R.string.filler_episode, it) },
            { season, number -> words.getString(R.string.filler_episode_ref, season, number) })
        stringResource(if (run.recap) R.string.recap_skipped else R.string.filler_skipped, span)
    }
    return listOfNotNull(facts, skipped)
}

/** An episode's still filling its place, whole at 16:9; nothing where it has none (the place keeps its tone). */
@Composable
internal fun EpisodeStill(url: String?, modifier: Modifier = Modifier) {
    val context = LocalPlatformContext.current
    val request = remember(url) {
        url?.let { ImageRequest.Builder(context).data(it).size(Server.LANDSCAPE_W, Server.LANDSCAPE_H).build() }
    } ?: return
    AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier.fillMaxSize())
}
