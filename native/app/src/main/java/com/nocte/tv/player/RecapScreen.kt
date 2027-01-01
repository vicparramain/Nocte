package com.nocte.tv.player

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.nocte.tv.NocteApp
import com.nocte.tv.R
import com.nocte.tv.ai.CatchUpView
import com.nocte.tv.ai.Last
import com.nocte.tv.ai.NoText
import com.nocte.tv.ai.Recap
import com.nocte.tv.ai.RecapState
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.NowPlaying
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.ui.look.ActionPill
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.VideoGrid
import com.nocte.tv.ui.look.VideoPanel
import com.nocte.tv.ui.look.VideoPanelList
import com.nocte.tv.ui.look.VideoPanelTitle
import com.nocte.tv.ui.look.VideoPanelWords
import com.nocte.tv.ui.look.stillDim
import java.time.Instant
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch

/*
 * Ponme al día and ¿Qué me he perdido? (board 22's panel): what Gemini tells of what was seen, in the same floating panel as
 * everything that opens over what plays, over the video it waits for and over a title's page alike. The words may be longer
 * than the panel: Up and Down move them while the buttons keep the focus.
 */

/** How many lines a recap may take: past the panel's own it is read on with Down. */
private const val RECAP_LINES = 36
/** One press of Down reads on by this many lines. */
private const val RECAP_STEP = 5

/** Whether paragraphs fit a recap's words, measured at the panel's width as they will draw (Recap.fitted cuts them to it). */
@Composable
internal fun rememberRecapFits(): (List<String>) -> Boolean {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = Type.emptyLine
    return remember(measurer, density, style) {
        { paragraphs: List<String> ->
            val width = with(density) { (VideoGrid.PANEL_W - 2 * PANEL_WORDS).dp.roundToPx() }
            paragraphs.sumOf { measurer.measure(it, style, constraints = Constraints(maxWidth = width)).lineCount } <= RECAP_LINES
        }
    }
}

/**
 * What a recap's panel holds: its [heading] and where it stops ([line]), its words (or Gemini at work, or why there are
 * none), what they are made from ([note]), and under them Seguir viendo, which keeps the focus all along, and over a page
 * Cerrar ([onClose]).
 */
@Composable
private fun ColumnScope.RecapBody(heading: String, line: String?, state: RecapState, working: String, empty: String, note: String,
                                  first: FocusRequester, onResume: () -> Unit, onClose: (() -> Unit)?) {
    val scroll = rememberScrollState()
    VideoPanelTitle(heading, note = line)
    when (state) {
        is RecapState.Ready -> VideoPanelList(state = scroll, fill = false) {
            state.paragraphs.forEach { VideoPanelWords(it, Modifier.padding(top = Space.S16.dp)) }
            PanelNote(note)
        }
        is RecapState.Working -> PanelWait(if (state.reading) stringResource(R.string.recap_reading) else working)
        is RecapState.Empty -> when (state.why) {
            NoText.NO_SUBTITLES -> PanelEmpty(empty, icon = Icons.subs)
            NoText.NOTHING_SEEN, NoText.QUIET, NoText.QUOTA, NoText.KEY, NoText.NO_KEY -> PanelEmpty(empty, icon = Icons.spark)
            else -> PanelEmpty(empty, icon = Icons.cloud)
        }
    }
    Row(Modifier.padding(start = PANEL_WORDS.dp, top = Space.S24.dp, end = PANEL_WORDS.dp, bottom = Space.S32.dp).reads(scroll),
        horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp)) {
        ActionPill(stringResource(R.string.player_keep_watching), Icons.play, onResume, Modifier.focusRequester(first).focusProperties {
            left = FocusRequester.Cancel
            if (onClose == null) right = FocusRequester.Cancel
        }, primary = true)
        if (onClose != null) ActionPill(stringResource(R.string.recap_close), Icons.close, onClose,
            Modifier.focusProperties { right = FocusRequester.Cancel })
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { first.requestFocus() }
    }
}

/** The buttons under a long text: Down reads on in it and Up back, at the pace every list follows, the focus where it is. */
@Composable
private fun Modifier.reads(text: ScrollState): Modifier {
    val scope = rememberCoroutineScope()
    val step = with(LocalDensity.current) { Type.emptyLine.lineHeight.toPx() * RECAP_STEP }
    return onPreviewKeyEvent { event ->
        val by = when (event.key) {
            Key.DirectionDown -> step
            Key.DirectionUp -> -step
            else -> return@onPreviewKeyEvent false
        }
        if (event.type == KeyEventType.KeyDown) scope.launch { text.animateScrollBy(by, Motion.follow()) }
        true
    }
}

/** Why a recap has no text, in words. [minutes]: ¿Qué me he perdido?'s window. */
@Composable
private fun emptyText(why: NoText?, minutes: Int = 10): String = when (why) {
    NoText.NO_KEY -> stringResource(R.string.recap_no_key)
    NoText.NOTHING_SEEN -> stringResource(R.string.recap_nothing_seen)
    NoText.NO_SUBTITLES -> stringResource(R.string.recap_no_subtitles)
    NoText.QUIET -> pluralStringResource(R.plurals.missed_quiet, minutes, minutes)
    NoText.QUOTA -> stringResource(R.string.recap_quota)
    NoText.KEY -> stringResource(R.string.recap_key)
    // ¿Quién es este?'s and Buscar una escena's alone
    NoText.FAILED, NoText.NOBODY, NoText.NOT_FOUND, NoText.NOT_HEARD, NoText.NO_VOICE, null -> stringResource(R.string.recap_failed)
}

/** "Hasta T1 · E2, minuto 35 · lo dejaste hace 12 días" (PonmeAlDia). */
@Composable
private fun catchUpLine(last: Last?, lastPlayed: String): String? {
    last ?: return null
    val until = when {
        last.ref.isEmpty() -> stringResource(R.string.recap_until_minute, last.until ?: 0)
        last.until != null -> stringResource(R.string.recap_until_episode_minute, last.ref, last.until)
        else -> stringResource(R.string.recap_until_end, last.ref)
    }
    val ago = leftAgo(lastPlayed)
    return if (ago == null) until else "$until · $ago"
}

/** When the title was last played, "lo dejaste hace 12 días": days under two weeks, then weeks, then months. */
@Composable
internal fun leftAgo(lastPlayed: String): String? = Recap.ago(lastPlayed, Instant.now())?.let { (unit, count) ->
    when (unit) {
        Recap.Ago.TODAY -> stringResource(R.string.recap_left_today)
        Recap.Ago.YESTERDAY -> stringResource(R.string.recap_left_yesterday)
        Recap.Ago.DAYS -> pluralStringResource(R.plurals.recap_left_days, count, count)
        Recap.Ago.WEEKS -> pluralStringResource(R.plurals.recap_left_weeks, count, count)
        Recap.Ago.MONTHS -> pluralStringResource(R.plurals.recap_left_months, count, count)
    }
}

/** Ponme al día's own words round its recap, for a [film] or a series. */
@Composable
private fun ColumnScope.CatchUpBody(view: CatchUpView, film: Boolean, first: FocusRequester, onResume: () -> Unit, onClose: (() -> Unit)?) =
    RecapBody(stringResource(R.string.catch_up), catchUpLine(view.last, view.lastPlayed), view.state,
        working = stringResource(R.string.recap_working), empty = emptyText((view.state as? RecapState.Empty)?.why),
        note = stringResource(if (film) R.string.recap_note_film else R.string.recap_note_series),
        first = first, onResume = onResume, onClose = onClose)

/**
 * Ponme al día over a title's page (Pelicula, Serie), the page dimmed under the panel as under a dialog: made once for the
 * point where it was left, kept, and shown as it comes. [onResume] goes on with it (Reanudar, Seguir con); [onClose] back to
 * the page.
 */
@Composable
internal fun CatchUpScreen(title: Title, film: Boolean, first: FocusRequester, onResume: () -> Unit, onClose: () -> Unit) {
    val app = NocteApp.of(LocalContext.current)
    val fits = rememberRecapFits()
    var view by remember(title.id) { mutableStateOf(CatchUpView()) }
    LaunchedEffect(title.id) {
        app.recaps.catchUp(title.id, film, fits) { view = it }
    }
    Box(Modifier.fillMaxSize().stillDim()) {
        VideoPanel(Modifier.align(Alignment.CenterEnd)) { CatchUpBody(view, film, first, onResume, onClose) }
    }
}

/**
 * Ponme al día from its offer at playback (Kodyfin's): the recap the offer made for where the title was left, never
 * asked again, over the video the offer paused; [onResume] closes it and the video plays again.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun AnimatedVisibilityScope.CatchUpPanel(playback: Playback, now: NowPlaying, view: CatchUpView, onResume: () -> Unit) {
    val first = remember { FocusRequester() }
    SidePanel(playback, paused = true) {
        CatchUpBody(view, now.title.kind == Kind.MOVIE, first, onResume, onClose = null)
    }
}

/**
 * ¿Qué me he perdido? over the paused video: the last ten minutes up to the moment playing, from its
 * dialogue (read ahead while it played). [onResume] closes it, and the video plays again.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun AnimatedVisibilityScope.MissedPanel(playback: Playback, positionMs: Long, onResume: () -> Unit) {
    val now = playback.nowPlaying ?: return
    val app = NocteApp.of(LocalContext.current)
    val fits = rememberRecapFits()
    val first = remember { FocusRequester() }
    var state by remember(now.title.id, positionMs) { mutableStateOf<RecapState>(RecapState.Working()) }
    LaunchedEffect(now.title.id, positionMs) {
        app.recaps.missed(now.title.id, now.sourceId, now.texts, now.runtimeSeconds / 60.0, positionMs / 1000.0, fits) { state = it }
    }
    val minutes = ((positionMs / 1000.0).coerceAtMost(Recap.WINDOW) / 60.0).let { kotlin.math.ceil(it).toInt() }.coerceAtLeast(1)
    SidePanel(playback, paused = true) {
        RecapBody(stringResource(R.string.player_missed), pluralStringResource(R.plurals.missed_last_minutes, minutes, minutes), state,
            working = stringResource(R.string.missed_working), empty = emptyText((state as? RecapState.Empty)?.why, minutes),
            note = stringResource(R.string.missed_note), first = first, onResume = onResume, onClose = null)
    }
}
