package com.nocte.tv.player

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.media3.common.C
import com.nocte.tv.Edition
import com.nocte.tv.quick.SLEEP_MINUTES
import com.nocte.tv.R
import com.nocte.tv.ai.AiSubsWhy
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.ui.look.ChoiceValue
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.RowChevron
import com.nocte.tv.ui.look.RowValue
import com.nocte.tv.ui.look.VideoPanelList
import com.nocte.tv.ui.look.VideoPanelRow
import com.nocte.tv.ui.look.VideoPanelSection
import com.nocte.tv.ui.look.VideoPanelTitle
import com.nocte.tv.ui.look.VideoRowMark
import java.text.DecimalFormatSymbols
import kotlinx.coroutines.android.awaitFrame

/**
 * Audio y subtítulos (board 22, its own example): the panel at the right over the paused video, the audio tracks and then
 * the subtitles with Desactivados, each part under its name; a pick plays at once and the panel stays, so both can change
 * before Back. It opens on the audio track playing. The pages of its last rows (Buscar subtítulos, Sincronización, the
 * Temporizador) take the list's place in the same panel, and Back goes back to the row left.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun AnimatedVisibilityScope.TracksPanel(controls: Controls, playback: Playback) {
    var page by remember { mutableStateOf(TracksPage.LIST) }
    // The page the list came back from: the focus goes to its row, not to the audio playing
    var left by remember { mutableStateOf<TracksPage?>(null) }
    val first = remember { FocusRequester() }
    val searchRow = remember { FocusRequester() }
    val syncRow = remember { FocusRequester() }
    val timerRow = remember { FocusRequester() }
    fun back() {
        left = page
        page = TracksPage.LIST
    }
    // Sincronización with the video playing meanwhile; back in the list it waits again
    val syncing = page == TracksPage.SYNC
    val held = remember { controls.pausedByPanel }
    val playedForSync = remember { booleanArrayOf(false) }
    LaunchedEffect(syncing) {
        if (syncing && playback.paused) {
            controls.play()
            playedForSync[0] = true
        } else if (!syncing && playedForSync[0]) {
            playedForSync[0] = false
            if (!playback.paused) controls.pause()
        }
    }
    DisposableEffect(Unit) {
        val taken = {
            if (page == TracksPage.LIST) false else {
                back()
                true
            }
        }
        controls.panelBack = taken
        onDispose { if (controls.panelBack === taken) controls.panelBack = null }
    }
    SidePanel(playback, held, clear = syncing) {
        when (page) {
            TracksPage.TIMER -> SleepChoices(playback, onPicked = { back() })
            TracksPage.SYNC -> SyncChoices(playback)
            TracksPage.SEARCH -> SubtitleSearchPage(playback)
            TracksPage.LIST -> {
                VideoPanelTitle(stringResource(R.string.player_audio_subtitles))
                VideoPanelList {
                    TrackGroups(playback, first, onSearch = { page = TracksPage.SEARCH }, searchRow = searchRow)
                    // Más: Sincronización and the Temporizador, with what each is set to
                    val locale = LocalConfiguration.current.locales[0]
                    val decimal = remember(locale) { DecimalFormatSymbols.getInstance(locale).decimalSeparator }
                    val delays = Delays.spoken(playback.audioDelayMs, decimal) + " · " + Delays.spoken(playback.subtitleDelayMs, decimal)
                    val timer = sleepValue(playback.sleep, controls)
                    VideoPanelSection(stringResource(R.string.player_more))
                    VideoPanelRow(stringResource(R.string.player_sync), { page = TracksPage.SYNC }, Modifier.focusRequester(syncRow),
                        icon = Icons.sliders) { p ->
                        RowValue(delays, p)
                        RowChevron(p)
                    }
                    VideoPanelRow(stringResource(R.string.sleep_title), { page = TracksPage.TIMER }, Modifier.focusRequester(timerRow),
                        icon = Icons.moon) { p ->
                        RowValue(timer, p)
                        RowChevron(p)
                    }
                }
                // As the list shows: on the audio playing, or back on the row of the page left
                LaunchedEffect(Unit) {
                    awaitFrame()
                    runCatching {
                        when (left) {
                            TracksPage.SEARCH -> searchRow
                            TracksPage.TIMER -> timerRow
                            TracksPage.SYNC -> syncRow
                            else -> first
                        }.requestFocus()
                    }
                }
            }
        }
    }
}

/** What Audio y subtítulos' panel shows: its list, or the page of one of its last rows. */
private enum class TracksPage { LIST, SEARCH, SYNC, TIMER }

/**
 * Audio y subtítulos' sounds and subtitles, each part under its name: the audio tracks, then the subtitles with
 * Desactivados and the translation. [first] is the row the panel opens on: the audio playing, or, with no sound to
 * choose, the subtitles on (Desactivados while none). Over a channel ([live], En directo's panel) there is no
 * translation and the list ends at Desactivados; a channel with one sound opens on its subtitles.
 */
@Composable
internal fun ColumnScope.TrackGroups(playback: Playback, first: FocusRequester, live: Boolean = false,
                                     onSearch: (() -> Unit)? = null, searchRow: FocusRequester? = null) {
    val changes = playback.trackChanges
    val audios = remember(changes) { playback.trackChoices(C.TRACK_TYPE_AUDIO) }
    val texts = remember(changes) { playback.trackChoices(C.TRACK_TYPE_TEXT) }
    val subtitlesOn = remember(changes) { playback.subtitlesOn() }
    val locale = LocalConfiguration.current.locales[0]
    val words = trackWords()
    val onSubtitles = audios.isEmpty() || live && audios.size < 2
    val startAudio = audios.indexOfFirst { it.selected }.takeIf { it >= 0 } ?: 0
    if (audios.isNotEmpty()) {
        VideoPanelSection(stringResource(R.string.player_audio), first = true)
        audios.forEachIndexed { index, choice ->
            val name = TrackRules.audioName(choice.info, locale, words)
            VideoPanelRow(name.name, { playback.choose(choice) },
                if (!onSubtitles && index == startAudio) Modifier.focusRequester(first) else Modifier,
                line = name.note, chosen = choice.selected)
        }
        // Barra de sonido (sonos/): Modo noche and Mejora de diálogos while a Sonos soundbar answers; the household's alone
        // (Edition.SOUNDBAR)
        if (Edition.SOUNDBAR) SoundbarGroup()
    }
    VideoPanelSection(stringResource(R.string.player_subtitles), first = audios.isEmpty())
    val infos = texts.map { it.info }
    // The translation on screen is the subtitles: no other row is chosen then
    val ai = playback.aiSubs.row
    val aiOn = !live && ai.on
    val startText = if (onSubtitles && !aiOn) texts.indexOfFirst { it.selected } else -1
    texts.forEachIndexed { index, choice ->
        val name = TrackRules.subtitleName(choice.info, infos, locale, words)
        VideoPanelRow(name.name, { playback.choose(choice) }, if (index == startText) Modifier.focusRequester(first) else Modifier,
            line = name.note, chosen = choice.selected && !aiOn)
    }
    VideoPanelRow(stringResource(R.string.player_subtitles_off), { playback.subtitlesOff() },
        if (onSubtitles && startText < 0) Modifier.focusRequester(first) else Modifier, chosen = !subtitlesOn && !aiOn)
    // Español · traducidos con IA, with what the translation is doing under it; its spark at the row's end, so the names
    // keep one column
    if (!live && ai.offered) {
        VideoPanelRow(stringResource(R.string.ai_subs_row), { playback.aiSubtitlesOn() }, line = aiSubsNote(ai, locale),
            chosen = ai.on) { p -> VideoRowMark(Icons.spark, p) }
    }
    // Buscar subtítulos (subs/): OpenSubtitles' files for what plays, with the household's key alone
    if (!live && onSearch != null && playback.openSubs.offered) {
        VideoPanelRow(stringResource(R.string.opensubs_row), onSearch, searchRow?.let { Modifier.focusRequester(it) } ?: Modifier,
            line = stringResource(R.string.opensubs_row_note)) { p ->
            VideoRowMark(Icons.search, p)
            RowChevron(p)
        }
    }
}

/**
 * The Temporizador's choices (Kodyfin's): off, at the end of what plays, or in some minutes (Panel rápido's own); the
 * one set is chosen. A pick sets it and goes back to the tracks.
 */
@Composable
private fun ColumnScope.SleepChoices(playback: Playback, onPicked: () -> Unit) {
    val now = playback.nowPlaying ?: return
    val sleep = playback.sleep
    // The focus starts on the choice set (Desactivado while off)
    val first = remember { FocusRequester() }
    fun pick(timer: Sleep?) {
        playback.setSleepTimer(timer)
        onPicked()
    }
    VideoPanelTitle(stringResource(R.string.sleep_title), note = stringResource(R.string.sleep_note))
    VideoPanelList {
        VideoPanelRow(stringResource(R.string.sleep_off), { pick(null) },
            if (sleep == null) Modifier.focusRequester(first) else Modifier, chosen = sleep == null)
        val atEnd = sleep is Sleep.AtEnd
        VideoPanelRow(stringResource(if (now.title.kind == Kind.EPISODE) R.string.sleep_end_episode else R.string.sleep_end_film),
            { pick(Sleep.AtEnd(now.title.id)) }, if (atEnd) Modifier.focusRequester(first) else Modifier, chosen = atEnd)
        for (minutes in SLEEP_MINUTES) {
            val set = (sleep as? Sleep.At)?.minutes == minutes
            VideoPanelRow(pluralStringResource(R.plurals.sleep_minutes, minutes, minutes),
                { pick(Sleep.At(SystemClock.elapsedRealtime() + minutes * 60_000L, minutes)) },
                if (set) Modifier.focusRequester(first) else Modifier, chosen = set)
        }
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { first.requestFocus() }
    }
}

/**
 * Sincronización (Kodyfin's): Retraso del audio and Retraso de los subtítulos, Left and Right moving each in
 * Kodi's steps while the video plays, OK putting it back to 0; under each, "OK vuelve a 0" or "Sin retraso".
 * ASS moves too (libass's renderer takes the same delay, NocteRenderers). As it closes, the delays are kept
 * for the series.
 */
@Composable
private fun ColumnScope.SyncChoices(playback: Playback) {
    val locale = LocalConfiguration.current.locales[0]
    val decimal = remember(locale) { DecimalFormatSymbols.getInstance(locale).decimalSeparator }
    val first = remember { FocusRequester() }
    VideoPanelTitle(stringResource(R.string.player_sync), note = stringResource(R.string.sync_note))
    VideoPanelList {
        DelayRow(stringResource(R.string.sync_audio), playback.audioDelayMs, Delays.AUDIO_STEP_MS, decimal,
            Modifier.focusRequester(first)) { playback.setAudioDelay(it) }
        DelayRow(stringResource(R.string.sync_subtitles), playback.subtitleDelayMs, Delays.SUBTITLE_STEP_MS, decimal, Modifier) {
            playback.setSubtitleDelay(it)
        }
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { first.requestFocus() }
    }
    DisposableEffect(Unit) { onDispose { playback.delaysSettled() } }
}

/** A delay's row: its name, what OK does under it, and its value between its arrows; Left and Right step it. */
@Composable
private fun DelayRow(name: String, ms: Int, step: Int, decimal: Char, modifier: Modifier, onChange: (Int) -> Unit) {
    VideoPanelRow(name, { onChange(0) }, modifier.onPreviewKeyEvent { event ->
        val by = when (event.key) {
            Key.DirectionLeft -> -step
            Key.DirectionRight -> step
            else -> return@onPreviewKeyEvent false
        }
        if (event.type == KeyEventType.KeyDown) onChange(Delays.step(ms, by))
        true
    }, line = stringResource(if (ms != 0) R.string.sync_reset else R.string.sync_none)) { p -> ChoiceValue(Delays.spoken(ms, decimal), p) }
}

/**
 * The translation's line under its row (Kodyfin's): where it comes from while idle or done, "Preparando la
 * traducción…", "Se van traduciendo mientras ves", "Ya estaban en español", or why it is paused.
 */
@Composable
private fun aiSubsNote(row: AiSubsRow, locale: java.util.Locale): String = when (row.phase) {
    AiPhase.PREPARING -> stringResource(R.string.ai_subs_preparing)
    AiPhase.TRANSLATING -> stringResource(R.string.ai_subs_going)
    AiPhase.ORIGINAL -> stringResource(R.string.ai_subs_original)
    AiPhase.PAUSED -> stringResource(R.string.ai_subs_paused, stringResource(when (row.why) {
        AiSubsWhy.BUSY -> R.string.ai_subs_why_busy
        AiSubsWhy.NETWORK -> R.string.ai_subs_why_network
        AiSubsWhy.QUOTA -> R.string.ai_subs_why_quota
        AiSubsWhy.DAILY -> R.string.ai_subs_why_daily
        AiSubsWhy.KEY -> R.string.ai_subs_why_key
        AiSubsWhy.REGION -> R.string.ai_subs_why_region
        AiSubsWhy.SOURCE -> R.string.ai_subs_why_source
        AiSubsWhy.THIN -> R.string.ai_subs_why_thin
        AiSubsWhy.REFUSED, null -> R.string.ai_subs_why_refused
    }))
    AiPhase.IDLE, AiPhase.DONE -> row.source?.let { code ->
        java.util.Locale.forLanguageTag(code).getDisplayLanguage(locale).takeIf { it.isNotEmpty() && it != code }
    }?.let { stringResource(R.string.ai_subs_from, it) } ?: stringResource(R.string.ai_subs_from_unknown)
}

/** The Temporizador's minutes to choose from (Kodyfin's). */


/** Minutes left of the Temporizador, rounded up (1 in its last minute), composed again as they change. */
@Composable
private fun sleepMinutes(sleep: Sleep.At, controls: Controls): Int {
    val left by remember(sleep, controls) {
        derivedStateOf {
            controls.clock.let { ((sleep.atMs - SystemClock.elapsedRealtime() + 59_999L) / 60_000L).toInt().coerceAtLeast(1) }
        }
    }
    return left
}

/** What Más says of the Temporizador: Desactivado, Al terminar, Quedan 25 min. */
@Composable
private fun sleepValue(sleep: Sleep?, controls: Controls): String = when (sleep) {
    null -> stringResource(R.string.sleep_off)
    is Sleep.AtEnd -> stringResource(R.string.sleep_at_end)
    is Sleep.At -> stringResource(R.string.sleep_left, sleepMinutes(sleep, controls))
}

/** What the controls say of it beside the time: "25 min", "al terminar". */
@Composable
internal fun sleepLeft(sleep: Sleep, controls: Controls): String = when (sleep) {
    is Sleep.AtEnd -> stringResource(R.string.sleep_osd_end)
    is Sleep.At -> stringResource(R.string.sleep_osd_left, sleepMinutes(sleep, controls))
}
