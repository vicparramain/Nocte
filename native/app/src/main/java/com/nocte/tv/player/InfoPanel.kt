package com.nocte.tv.player

import androidx.compose.foundation.layout.Box
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import com.nocte.tv.R
import com.nocte.tv.jellyfin.Copies
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.ui.look.Brisa
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.RowChevron
import com.nocte.tv.ui.look.RowValue
import com.nocte.tv.ui.look.SEPARATOR
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Tag
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.VideoGrid
import com.nocte.tv.ui.look.VideoPanelList
import com.nocte.tv.ui.look.VideoPanelReading
import com.nocte.tv.ui.look.MoreLink
import com.nocte.tv.ui.look.VideoPanelRow
import com.nocte.tv.ui.look.VideoPanelSection
import com.nocte.tv.ui.look.VideoPanelTitle
import com.nocte.tv.ui.look.VideoPanelWords
import com.nocte.tv.ui.look.WordLine
import java.util.UUID
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay

/**
 * Información (board 22's panel), which leaves the video playing: what plays by its name, in words, as a clear logo is
 * white and Día's panel too; its facts and its plot, which stay as the rows under them move; and how it plays: the picture,
 * the audio and whether it goes to the soundbar as it is, the subtitles, a film's version where the library has several,
 * when it ends, the technical details, and who directed it. Audio and Subtítulos open their panel; Versión and Detalles
 * técnicos take the panel's place, and Back goes back to their row.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun AnimatedVisibilityScope.InfoPanel(controls: Controls, playback: Playback, onTracks: () -> Unit, onCopy: (UUID) -> Unit) {
    var page by remember { mutableStateOf(InfoPage.LIST) }
    // The page the list came back from: the focus goes to its row
    var left by remember { mutableStateOf<InfoPage?>(null) }
    val first = remember { FocusRequester() }
    val versionRow = remember { FocusRequester() }
    val detailsRow = remember { FocusRequester() }
    val plotRow = remember { FocusRequester() }
    DisposableEffect(Unit) {
        val back = {
            if (page == InfoPage.LIST) false else {
                left = page
                page = InfoPage.LIST
                true
            }
        }
        controls.panelBack = back
        onDispose { if (controls.panelBack === back) controls.panelBack = null }
    }
    SidePanel(playback) {
        when (page) {
            InfoPage.VERSIONS -> VersionChoices(playback, onCopy)
            InfoPage.DETAILS -> TechDetailsList(playback)
            InfoPage.PLOT -> WholePlot(playback)
            InfoPage.LIST -> {
                InfoHead(playback, plotRow) { page = InfoPage.PLOT }
                InfoRows(controls, playback, first, versionRow, detailsRow, onTracks, onPage = { page = it })
                LaunchedEffect(Unit) {
                    awaitFrame()
                    runCatching {
                        when (left) {
                            InfoPage.VERSIONS -> versionRow
                            InfoPage.DETAILS -> detailsRow
                            InfoPage.PLOT -> plotRow
                            else -> first
                        }.requestFocus()
                    }
                }
            }
        }
    }
}

/** What Información shows: its list, or the page of one of its rows. */
private enum class InfoPage { LIST, VERSIONS, DETAILS, PLOT }

/** What plays: its name whole, the episode, its facts and its plot; cut, «Leer más» ([more]) opens the whole of it. */
@Composable
private fun InfoHead(playback: Playback, more: FocusRequester, onMore: () -> Unit) {
    val now = playback.nowPlaying ?: return
    VideoPanelTitle(now.title.name, note = episodeLine(now), lines = 2)
    InfoFacts(now.title, if (episodeLine(now) != null) Space.S4 else Space.S12)
    now.title.overview?.let {
        var cut by remember(it) { mutableStateOf(false) }
        VideoPanelWords(it, Modifier.padding(start = VideoGrid.PANEL_PAD.dp, top = Space.S12.dp, end = VideoGrid.PANEL_PAD.dp), lines = PLOT_LINES,
            onCut = { now -> cut = now })
        if (cut) Box(Modifier.padding(start = PANEL_WORDS.dp, top = Space.S16.dp, bottom = Space.S8.dp)) {
            MoreLink(stringResource(R.string.plot_more), onClick = onMore, modifier = Modifier.focusRequester(more))
        }
    }
}

/** The plot's lines in the panel: the rest is on its page (Leer más). */
private const val PLOT_LINES = 6

/** The whole plot in the panel's place: Up and Down read on where it is longer than the panel; Back goes back to Leer más. */
@Composable
private fun ColumnScope.WholePlot(playback: Playback) {
    val title = playback.nowPlaying?.title ?: return
    VideoPanelTitle(title.name, note = playback.nowPlaying?.let { episodeLine(it) }, lines = 2)
    VideoPanelReading(title.overview.orEmpty())
}

/** Its facts in one line, the age rating's tag before them, [top] under the head: the rating with its star, the year, how long, the first genre. */
@Composable
private fun InfoFacts(title: Title, top: Int) {
    val facts = listOfNotNull(title.rating?.let { ratingWords(it) }, title.year?.toString(), title.minutes?.let { spokenMinutes(it) },
        title.genres.firstOrNull()).joinToString(SEPARATOR)
    if (facts.isEmpty() && title.ageRating == null) return
    Row(Modifier.padding(start = PANEL_WORDS.dp, top = top.dp, end = PANEL_WORDS.dp), verticalAlignment = Alignment.CenterVertically) {
        title.ageRating?.let {
            Tag(it)
            Spacer(Modifier.width(Space.S12.dp))
        }
        WordLine(facts, Type.rowNote, Modifier.weight(1f)) { Brisa.look.body }
    }
}

/** How it plays, a row each; the rows that open something end in the kit's chevron. */
@Composable
private fun ColumnScope.InfoRows(controls: Controls, playback: Playback, first: FocusRequester, versionRow: FocusRequester,
                                 detailsRow: FocusRequester, onTracks: () -> Unit, onPage: (InfoPage) -> Unit) {
    val now = playback.nowPlaying ?: return
    val changes = playback.trackChanges
    val locale = LocalConfiguration.current.locales[0]
    val words = trackWords()
    val audio = remember(changes) { playback.trackChoices(C.TRACK_TYPE_AUDIO).firstOrNull { it.selected } }
    val texts = remember(changes) { playback.trackChoices(C.TRACK_TYPE_TEXT) }
    val subtitlesOn = remember(changes) { playback.subtitlesOn() }
    VideoPanelList {
        VideoPanelSection(stringResource(R.string.player_playback), first = true)
        VideoPanelRow(stringResource(R.string.player_direct), {}, Modifier.focusRequester(first), line = now.video, icon = Icons.check)
        val sound = audio?.let { choice ->
            val name = TrackRules.audioName(choice.info, locale, words).name
            if (playback.passthrough) "$name · ${stringResource(R.string.player_passthrough)}" else name
        }
        VideoPanelRow(stringResource(R.string.player_audio), onTracks, line = sound, icon = Icons.audio, lines = 2) { RowChevron(it) }
        val subtitle = texts.firstOrNull { it.selected }.takeIf { subtitlesOn }?.let { choice ->
            TrackRules.subtitleName(choice.info, texts.map { it.info }, locale, words).name
        } ?: stringResource(R.string.player_subtitles_off)
        VideoPanelRow(stringResource(R.string.player_subtitles), onTracks, line = subtitle, icon = Icons.subs) { RowChevron(it) }
        // Versión: the copy playing and what else there is, «4K HDR · hay otra en HD»
        val copies = playback.copies
        val playing = copies.firstOrNull { it.id == now.title.id }
        if (copies.size > 1 && playing != null) {
            val others = copies.filter { it.id != playing.id }
            val more = if (others.size == 1) stringResource(R.string.player_version_other, Copies.plain(others[0]))
                else stringResource(R.string.player_version_others, others.size)
            VideoPanelRow(stringResource(R.string.player_version), { onPage(InfoPage.VERSIONS) }, Modifier.focusRequester(versionRow),
                line = "${Copies.label(playing)} · $more", icon = Icons.layers) { RowChevron(it) }
        }
        EndsRow(controls)
        VideoPanelRow(stringResource(R.string.player_tech), { onPage(InfoPage.DETAILS) }, Modifier.focusRequester(detailsRow),
            icon = Icons.sliders) { RowChevron(it) }
        if (now.directors.isNotEmpty()) {
            VideoPanelSection(stringResource(R.string.part_directing))
            VideoPanelWords(now.directors.joinToString(", "), lines = 2)
        }
    }
}

/** Acaba a las, followed as playback goes on (Información does not pause): the row composes once a minute, as it changes. */
@Composable
private fun EndsRow(controls: Controls) {
    val ends by remember(controls) {
        derivedStateOf { if (controls.duration > 0) PlayerTime.endsAt(controls.clock, controls.position, controls.duration) else null }
    }
    VideoPanelRow(stringResource(R.string.player_ends_label), {}, icon = Icons.clock) { p -> ends?.let { RowValue(it, p) } }
}

/**
 * Versión's choices (Kodyfin's Elegir versión, from the player's Información): the film's copies, the best first, the one
 * playing chosen and focused. A pick goes on in that copy from where the video is ([onPick]).
 */
@Composable
private fun ColumnScope.VersionChoices(playback: Playback, onPick: (UUID) -> Unit) {
    val now = playback.nowPlaying ?: return
    val copies = remember(playback.copies) { Copies.ordered(playback.copies) }
    val names = remember(copies) { Copies.names(copies) }
    val at = copies.indexOfFirst { it.id == now.title.id }.coerceAtLeast(0)
    val first = remember { FocusRequester() }
    VideoPanelTitle(stringResource(R.string.player_version), note = stringResource(R.string.player_version_note))
    VideoPanelList {
        copies.forEachIndexed { index, copy ->
            VideoPanelRow(names[index], { onPick(copy.id) }, if (index == at) Modifier.focusRequester(first) else Modifier,
                chosen = copy.id == now.title.id)
        }
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { first.requestFocus() }
    }
}

/**
 * Detalles técnicos (Kodyfin's): the picture (its size and rate, codec and decoder, range), the screen's mode, the sound and
 * its way out, the buffer ahead and the frames dropped, a name and its value each, read again every second. Back goes back
 * to its row.
 */
@Composable
private fun ColumnScope.TechDetailsList(playback: Playback) {
    val display = LocalView.current.display
    val locale = LocalConfiguration.current.locales[0]
    val mono = stringResource(R.string.track_mono)
    val stereo = stringResource(R.string.track_stereo)
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            tick++
        }
    }
    val details = remember(tick) { playback.details(display, locale, mono, stereo) }
    val first = remember { FocusRequester() }
    VideoPanelTitle(stringResource(R.string.player_tech), note = stringResource(R.string.player_tech_note))
    VideoPanelList {
        VideoPanelSection(stringResource(R.string.player_tech_picture), first = true)
        TechRow(stringResource(R.string.player_tech_size), details.size, Modifier.focusRequester(first))
        val decoder = details.hardware?.let { stringResource(if (it) R.string.player_tech_hardware else R.string.player_tech_software) }
        TechRow(stringResource(R.string.player_tech_codec), listOfNotNull(details.videoCodec, decoder).joinToString(" · ").ifEmpty { null })
        TechRow(stringResource(R.string.player_tech_range), when (details.range) {
            TechDetails.Range.DOLBY_VISION -> details.visionProfile?.let { stringResource(R.string.player_tech_vision_profile, it) }
                ?: stringResource(R.string.player_tech_vision)
            TechDetails.Range.HDR10 -> "HDR10"
            TechDetails.Range.HLG -> "HLG"
            TechDetails.Range.SDR -> "SDR"
        })
        TechRow(stringResource(R.string.player_tech_screen), details.screen)
        VideoPanelSection(stringResource(R.string.player_tech_sound))
        TechRow(stringResource(R.string.player_tech_codec), details.audio)
        TechRow(stringResource(R.string.player_tech_output),
            stringResource(if (details.passthrough) R.string.player_tech_passthrough else R.string.player_tech_decoded))
        VideoPanelSection(stringResource(R.string.player_playback))
        TechRow(stringResource(R.string.player_tech_buffer), stringResource(R.string.player_tech_seconds, details.bufferSeconds))
        TechRow(stringResource(R.string.player_tech_dropped), details.dropped.toString())
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { first.requestFocus() }
    }
}

/** A technical detail: its name, and at the row's end what it is; the focus goes along them only to read. */
@Composable
private fun TechRow(name: String, value: String?, modifier: Modifier = Modifier) {
    VideoPanelRow(name, {}, modifier) { p -> value?.let { RowValue(it, p) } }
}
