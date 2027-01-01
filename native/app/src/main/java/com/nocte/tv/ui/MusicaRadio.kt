package com.nocte.tv.ui

import com.nocte.tv.ui.look.LiveTag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.music.MusicHub
import com.nocte.tv.music.MusicItem
import com.nocte.tv.music.PodcastEpisode
import com.nocte.tv.music.RadioStations
import com.nocte.tv.music.Station
import com.nocte.tv.music.StationKind
import com.nocte.tv.ui.look.COVER_SMALL_RADIUS
import com.nocte.tv.ui.look.GroupButton
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.MusicGrid
import com.nocte.tv.ui.look.MusicRow
import com.nocte.tv.ui.look.SoundingBars
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.WordLine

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
 * Sonando ahora for a live station (Radio en directo), as a song's ([SonandoCanvas], [SonandoColumn]): the station's logo
 * whole on its own light, its name with the bars of what plays, what its stream says is on the air (its ICY title, else its
 * kind or region), and in the bar's place, which a live station has not, En directo with its red dot; Detener, Pausa and Mi
 * lista's heart. Beside it the stations, the one that plays the list's current row, OK puts one on. No Anterior nor
 * Siguiente: a station is live. The channel keys and the media keys go to the next and the previous station. Back goes
 * back; the station goes on.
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

    // On while it plays or tunes in; Reproducir after a pause or a station that could not be heard
    val on = MusicHub.wantsPlay && !MusicHub.stationFailed
    SonandoCanvas(station.cover, outside = false, seed = station.key, first = playButton, keys = { event ->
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
        // Tuning in (the stream's first bytes), and a stream that failed giving way to the next: the loader over the logo
        SonandoColumn(station.title, MusicHub.loading && MusicHub.wantsPlay, picture = {
            // The logo whole (not cut to the square), on the cover's own surface where it is not square; none, its monogram
            StationCover(station, PAGE_COVER_ASK, Modifier.matchParentSize(), MusicGrid.COVER_RADIUS.dp)
        }, line = {
            WordLine(if (MusicHub.stationFailed) stringResource(R.string.radio_failed) else MusicHub.onAir ?: stationLine(station),
                Type.cardLine, Modifier.fillMaxWidth()) { Ink.mid }
        }, bar = {
            LiveTag(stringResource(R.string.live_no_guide))
        }, right = playingRow.takeIf { rowThere }, buttons = listOf(
            // Detener, Pausa in the middle and Mi lista; Right from it, on to the station in Emisoras
            GroupButton(MusicIcons.stop, stringResource(R.string.music_stop)) {
                MusicHub.stop()
                onBack()
            },
            pauseButton(on, playButton),
            myListButton(station),
        ))

        // Beside it, the stations, the one that plays marked; OK puts one on
        Beside({ ListHeading(stringResource(R.string.radio_stations), stations.size) }) {
            val at = stations.indexOfFirst { it.id == station.id }
            val list = rememberLazyListState(initialFirstVisibleItemIndex = (at - STATIONS_OVER).coerceAtLeast(0))
            // A station put on by the channel keys comes into view, unless the list is being walked (at once with Menos
            // animaciones)
            LaunchedEffect(station.id, stations) {
                if (at < 0 || listFocused) return@LaunchedEffect
                val first = (at - STATIONS_OVER).coerceAtLeast(0)
                if (Motion.less) list.scrollToItem(first) else list.animateScrollToItem(first)
            }
            BesideList(list, Modifier.padding(top = MUSIC_LIST_TOP.dp).onFocusChanged { listFocused = it.hasFocus }) {
                itemsIndexed(stations, key = { index, each -> "${each.id}#$index" }) { _, each ->
                    val isOn = each.id == station.id
                    if (isOn) {
                        DisposableEffect(Unit) {
                            rowThere = true
                            onDispose { rowThere = false }
                        }
                    }
                    StationRow(each, isOn, if (isOn) Modifier.focusRequester(playingRow) else Modifier,
                        onClick = { if (!isOn || MusicHub.stationFailed) MusicHub.playStation(context, each) })
                }
            }
        }
    }
}

/** The stations over the one that plays as its list opens or follows the channel keys. */
private const val STATIONS_OVER = 3

/** A station of Sonando ahora's list, the kit's row ([MusicRow]): its logo whole, its name and its line, its bars while it plays. */
@Composable
private fun StationRow(station: Station, playing: Boolean, modifier: Modifier, onClick: () -> Unit) =
    MusicRow(station.title, onClick, modifier, stationLine(station), current = playing,
        leading = { RowCover { StationCover(station, LIST_COVER_ASK, Modifier.matchParentSize(), COVER_SMALL_RADIUS.dp) } },
        trailing = if (playing) ({ RowEnd { SoundingBars(MusicHub.playing) } }) else null)
