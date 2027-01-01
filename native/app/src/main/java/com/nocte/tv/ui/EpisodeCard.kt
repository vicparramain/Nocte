package com.nocte.tv.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.jellyfin.Episode
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.ui.look.CardBar
import com.nocte.tv.ui.look.MadeCover
import com.nocte.tv.ui.look.SEPARATOR
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.StillCard
import com.nocte.tv.ui.look.Type

/**
 * An episode's card's width (Brisa's board 18: 347, its still 195 high), on a series' page and in the player's Episodios
 * alike; [com.nocte.tv.ui.look.CardShape.LAND]'s gap parts two of them.
 */
internal const val EPISODE_W = 347

/**
 * An episode as a card, the one piece for a series' page (its Episodios' row, Ficha) and the player's (Episodios over the
 * video, player/Panels.kt): Brisa's landscape card ([StillCard], [EPISODE_W] wide), its still whole (without one, the
 * episode's own tone: the kit's made cover), its bar along the foot while begun and its mark at the top right once
 * watched; under it «4 · Los archivos del puerto», and «51 min · quedan 31 min». No synopsis: the household, 28 December
 * 2026, of the list it replaced («ocupa mucho espacio, no es estético y hace muy largo llegar al reparto y a similares»).
 *
 * Its tick and bar as this device last set them ([Marked]: a card's menu, whose mark cleared the resume point, «quedan»
 * with it). [playing], the one that plays (the player's): «Reproduciendo» over its picture's foot, in the white of what
 * lies on a picture ([Type.onArt]), above its bar, where playback is ([at]) in place of what Jellyfin last heard. [tag]:
 * Relleno or Resumen (the anime's marks), the kit's tag on art at its picture's top left. OK plays it ([onClick]), OK held
 * opens its menu ([onLongClick]); [modifier] goes on the picture, which takes the focus. A row of them that slides past the
 * gutter fades each before the rail ([leavingFade], the row's, in [modifier]).
 */
@Composable
internal fun EpisodeCard(episode: Episode, onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null,
                         playing: Boolean = false, at: PlayingAt? = null, tag: String? = null) {
    val marked = if (playing) null else Marked.played(episode.id)
    val played = marked ?: episode.played
    val progress = at?.progress ?: episode.progress.takeIf { marked == null }
    val leftMinutes = at?.minutesLeft ?: episode.remainingMinutes.takeIf { marked == null }
    val name = listOfNotNull(episode.number?.toString(), episode.name.takeIf { it.isNotEmpty() }).joinToString(SEPARATOR)
    // Its length, and what is left of it
    val line = listOfNotNull(episode.minutes?.let(::spokenMinutes),
        leftMinutes?.let { stringResource(R.string.left, spokenMinutes(it)) }).joinToString(SEPARATOR)
    // The one that plays draws its own bar, so its word lies over the bar's shade and not under it
    StillCard(name, line.takeIf { it.isNotEmpty() }, onClick = onClick, modifier = modifier, width = EPISODE_W,
        progress = if (playing) 0f else progress ?: 0f, seen = played && progress == null && !playing, onLongClick = onLongClick) {
        Picture(episode.still, Server.LANDSCAPE_W, Server.LANDSCAPE_H, Modifier.matchParentSize(),
            remember(episode.id) { MadeCover(null, null, episode.id.toString()) })
        if (tag != null) ArtChip(tag, Modifier.align(Alignment.TopStart).padding(CARD_MARK_IN.dp))
        if (playing) {
            CardBar(progress ?: 0f)
            BasicText(stringResource(R.string.player_playing), Modifier
                .align(Alignment.BottomStart)
                .padding(start = Space.S20.dp, end = Space.S20.dp, bottom = OVER_BAR.dp),
                style = Type.onArt, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Where the episode that plays is, as the player knows it: how far (0 to 1) and how many minutes are left of it. */
@Immutable
internal class PlayingAt(val progress: Float, val minutesLeft: Int)

/** Where a word at a card's foot stands over its bar (Brisa's still's label: 34 from the foot). */
private const val OVER_BAR = 34
