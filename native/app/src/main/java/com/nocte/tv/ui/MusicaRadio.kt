package com.nocte.tv.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.music.MusicHub
import com.nocte.tv.music.MusicItem
import com.nocte.tv.music.PodcastEpisode
import com.nocte.tv.music.RadioStations
import com.nocte.tv.music.Station
import com.nocte.tv.music.StationKind
import com.nocte.tv.ui.look.CARD_RADIUS
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.IconAction
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.MarkSize
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.RowHeading
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.PlayingBars
import com.nocte.tv.ui.look.bumps
import com.nocte.tv.ui.look.rememberListPivot

/** The line under a station's name: its kind, or the autonomous community of a regional one. */
@Composable
internal fun stationLine(station: Station): String = when (station.kind) {
    StationKind.NATIONAL -> stringResource(R.string.radio_national)
    StationKind.TALK -> stringResource(R.string.radio_talk)
    StationKind.MUSIC -> stringResource(R.string.radio_music)
    StationKind.SPORTS -> stringResource(R.string.radio_sports)
    StationKind.KIDS -> stringResource(R.string.radio_kids)
    StationKind.REGIONAL -> station.region ?: stringResource(R.string.radio_regional)
}

/**
 * The line under an item's name as a card and the hero draw it: a station's from its kind, an episode's with its day and
 * length, the rest as [line] has it.
 */
@Composable
internal fun MusicItem.shownLine(): String = when (this) {
    is Station -> stationLine(this)
    is PodcastEpisode -> episodeLine(this)
    else -> line()
}

/**
 * Sonando ahora for a live station (Radio en directo), as a song's ([SonandoCanvas]): the station's logo whole on its own
 * light, En directo with its red dot, its name, what its stream says plays now (its ICY title, else its kind or region),
 * Pausa, Detener and Mi lista's heart; at the right the stations on a glass panel, OK puts one on. No bar, no times, no
 * Anterior or Siguiente: a station is live. The channel keys and the media keys go to the next and the previous station.
 * Back goes back; the station goes on.
 */
@Composable
internal fun RadioSonando(onBack: () -> Unit) {
    val context = LocalContext.current
    val station = MusicHub.station ?: return
    val stations by produceState(RadioStations.cached) { value = RadioStations.kept(context) }
    val playButton = remember { FocusRequester() }
    val playingRow = remember { FocusRequester() }
    var rowThere by remember { mutableStateOf(false) }
    var listFocused by remember { mutableStateOf(false) }

    /** The station [step] places along the list from the one that plays, round its ends. */
    fun zap(step: Int) {
        if (stations.isEmpty()) return
        val at = stations.indexOfFirst { it.id == station.id }
        val next = if (at < 0) 0 else Math.floorMod(at + step, stations.size)
        MusicHub.playStation(context, stations[next])
    }

    SonandoCanvas(station.cover, outside = false, first = playButton, keys = { event ->
        when (event.key) {
            Key.Back -> {
                onBack()
                true
            }
            Key.MediaPlayPause -> { MusicHub.toggle(); true }
            Key.MediaNext, Key.ChannelUp -> { zap(1); true }
            Key.MediaPrevious, Key.ChannelDown -> { zap(-1); true }
            else -> false
        }
    }) {
        // En directo, the live channels' red dot before it, as the head's first line; the station, and what is on the air
        MusicPageHead(stringResource(R.string.radio_live), station.title,
            if (MusicHub.stationFailed) stringResource(R.string.radio_failed) else MusicHub.onAir ?: stationLine(station), live = true)
        Column(Modifier.offset(GUTTER.dp, MUSIC_PAGE_TOP.dp).width(SONANDO_SIDE.dp)) {
            Box(Modifier.size(SONANDO_SIDE.dp)) {
                // The logo whole (not cut to the square), on the page's surface where it is not square; none, its monogram
                StationCover(station, PAGE_COVER_ASK, Modifier.size(SONANDO_SIDE.dp).clip(RoundedCornerShape(MUSIC_COVER_RADIUS.dp)),
                    MUSIC_COVER_RADIUS.dp)
                // Tuning in (the stream's first bytes), and a stream that failed giving way to the next: the mark over the logo
                LoadingMark(MusicHub.loading && MusicHub.wantsPlay, Modifier.size(SONANDO_SIDE.dp), MarkSize.LARGE, Cinema.text,
                    halo = Look.Player.knobShadow)
            }
            Spacer(Modifier.height(SONANDO_BAR_GAP.dp))
            // On while it plays or tunes in; Reproducir after a pause or a station that could not be heard
            val on = MusicHub.wantsPlay && !MusicHub.stationFailed
            // Sonando ahora's buttons, spread under the logo from end to end as a song's (the household, 28 December 2026):
            // Pausa (one button for Pausa and Reproducir, so nothing moves as it pauses), Detener and Mi lista's heart
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconAction(stringResource(if (on) R.string.music_pause else R.string.music_play), if (on) Icons.pause else Icons.play,
                    onClick = { MusicHub.toggle() },
                    modifier = Modifier.focusRequester(playButton).focusProperties { left = FocusRequester.Cancel }, first = true)
                IconAction(stringResource(R.string.music_stop), MusicIcons.stop, onClick = {
                    MusicHub.stop()
                    onBack()
                })
                // Mi lista's heart last, so nothing before it moved; Right from it, on to the station in Emisoras
                MyListIcon(station, modifier = Modifier.focusProperties { if (rowThere) right = playingRow })
            }
        }

        // At the right: the stations, the one that plays marked; OK puts one on
        PagePanel({ RowHeading(stringResource(R.string.radio_stations), note = stations.size.takeIf { it > 0 }?.toString()) }) {
            val at = stations.indexOfFirst { it.id == station.id }
            val list = rememberLazyListState(initialFirstVisibleItemIndex = (at - 3).coerceAtLeast(0))
            // A station put on by the channel keys comes into view, unless the list is being walked (at once with Menos
            // animaciones)
            LaunchedEffect(station.id, stations) {
                if (at < 0 || listFocused) return@LaunchedEffect
                val first = (at - 3).coerceAtLeast(0)
                if (Motion.less) list.scrollToItem(first) else list.animateScrollToItem(first)
            }
            CompositionLocalProvider(LocalBringIntoViewSpec provides rememberListPivot(96.dp, list = list)) {
                LazyColumn(state = list, modifier = Modifier.fillMaxSize().panelFade(list).onFocusChanged { listFocused = it.hasFocus },
                    contentPadding = PaddingValues(horizontal = MUSIC_LIST_PAD.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp)) {
                    itemsIndexed(stations, key = { index, each -> "${each.id}#$index" }) { _, each ->
                        val isOn = each.id == station.id
                        if (isOn) {
                            DisposableEffect(Unit) {
                                rowThere = true
                                onDispose { rowThere = false }
                            }
                        }
                        StationLine(each, isOn, if (isOn) Modifier.focusRequester(playingRow) else Modifier,
                            onClick = { if (!isOn || MusicHub.stationFailed) MusicHub.playStation(context, each) })
                    }
                }
            }
        }
    }
}

/**
 * A station of Sonando ahora's list: its logo whole, its name and its line a list's line's words; focused, a list's line's
 * lit frame ([musicLine]); the one that plays in the chosen frame, its bars beside it.
 */
@Composable
private fun StationLine(station: Station, playing: Boolean, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val p = cinemaFocus(focused)
    Row(modifier
        .fillMaxWidth()
        .height(LIST_LINE_H.dp)
        .bumps()
        .onFocusChanged { focused = it.isFocused }
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
        .musicLine(p, playing)
        .padding(horizontal = LIST_LINE_PAD.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(LIST_COVER_ROOM.dp), contentAlignment = Alignment.CenterStart) {
            StationCover(station, LIST_COVER_ASK, Modifier.size(LIST_COVER.dp).clip(RoundedCornerShape(CARD_RADIUS.dp)), CARD_RADIUS.dp)
        }
        Column(Modifier.weight(1f)) {
            BasicText(station.title, style = LINE_NAME, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(stationLine(station), style = LINE_WORDS, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (playing) {
            Spacer(Modifier.width(LIST_LINE_GAP.dp))
            PlayingBars(LIST_BARS.dp, Ink.full, moving = MusicHub.playing)
        }
    }
}
