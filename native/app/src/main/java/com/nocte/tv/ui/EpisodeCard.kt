package com.nocte.tv.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.jellyfin.Episode
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.ui.look.CardBar
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.MadeCover
import com.nocte.tv.ui.look.PlayingBars
import com.nocte.tv.ui.look.TAG_ICON
import com.nocte.tv.ui.look.TagFace
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.WideTile

/**
 * An episode as a card, the one piece for a series' page (its Episodios' row, Ficha) and the player's (Episodios over the
 * video, player/Panels.kt): the kit's landscape card ([WideTile] on [com.nocte.tv.ui.look.CardShape.LAND]), its still
 * filling the picture (without one, the episode's own tone: the kit's made cover), its bar along the foot while begun
 * ([CardBar]) and its tick once watched ([SeenCorner]); under it «4 · Los archivos del puerto», and «51 min · quedan
 * 31 min», what is left in white ([STRONG_WORDS]). No synopsis: the household, 28 December 2026, of the list it replaced
 * («ocupa mucho espacio, no es estético y hace muy largo llegar al reparto y a similares»).
 *
 * Its tick and bar as this device last set them ([Marked]: a card's menu, whose mark cleared the resume point, «quedan»
 * with it). [playing], the one that plays (the player's): chosen among them ([WideTile]'s chosen frame), the kit's tag on
 * its picture with the still bars of what plays and «Reproduciendo», and where playback is ([at]) in place of what
 * Jellyfin last heard. [tag]: Relleno or Resumen (the anime's marks), the kit's tag on art at its picture's top left. OK
 * plays it ([onClick]), OK held opens its menu ([onLongClick]); [modifier] goes on the picture, which takes the focus.
 */
@Composable
internal fun EpisodeCard(episode: Episode, onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null,
                         playing: Boolean = false, at: PlayingAt? = null, tag: String? = null) {
    val marked = if (playing) null else Marked.played(episode.id)
    val played = marked ?: episode.played
    val progress = at?.progress ?: episode.progress.takeIf { marked == null }
    val leftMinutes = at?.minutesLeft ?: episode.remainingMinutes.takeIf { marked == null }
    val name = listOfNotNull(episode.number?.toString(), episode.name.takeIf { it.isNotEmpty() }).joinToString(" · ")
    val left = leftMinutes?.let { stringResource(R.string.left, spokenMinutes(it)) }
    // Its length, and what is left of it in white, at a name's weight
    val line = buildAnnotatedString {
        episode.minutes?.let { append(spokenMinutes(it)) }
        if (left != null) {
            if (length > 0) append(" · ")
            withStyle(STRONG_WORDS) { append(left) }
        }
    }.takeIf { it.isNotEmpty() }
    val playingWord = if (playing) stringResource(R.string.player_playing) else null
    WideTile(name, line, onClick = onClick, modifier = modifier, onLongClick = onLongClick, chosen = playing) {
        Picture(episode.still, Server.LANDSCAPE_W, Server.LANDSCAPE_H, Modifier.matchParentSize(),
            remember(episode.id) { MadeCover(null, null, episode.id.toString()) })
        if (played && progress == null && !playing) SeenCorner(SEEN_SIZE)
        if (progress != null) CardBar(progress)
        if (tag != null) ArtChip(tag, Modifier.align(Alignment.TopStart).padding(CARD_MARK_IN.dp))
        if (playingWord != null) {
            // What plays, as Mi lista's card of what plays says it: the kit's tag on art, its bars still (it waits paused)
            TagFace(Modifier.align(Alignment.BottomStart).padding(CARD_MARK_IN.dp), onArt = true) {
                PlayingBars(TAG_ICON.dp, Ink.full, moving = false)
                BasicText(playingWord, style = Type.tagOnArt, maxLines = 1)
            }
        }
    }
}

/** Where the episode that plays is, as the player knows it: how far (0 to 1) and how many minutes are left of it. */
@Immutable
internal class PlayingAt(val progress: Float, val minutesLeft: Int)

/**
 * The part of a line that says more (an episode's «quedan 31 min», a saga's Vista): in white, a name's weight, drawn at
 * that weight rather than made bolder.
 */
internal val STRONG_WORDS = SpanStyle(color = Type.cardName.color, fontWeight = Type.cardName.fontWeight,
    fontFamily = Type.cardName.fontFamily)

/** A watched episode's tick on its card: a saga's film's. */
private const val SEEN_SIZE = 28
