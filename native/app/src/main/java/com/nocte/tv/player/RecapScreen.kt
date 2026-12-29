package com.nocte.tv.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.NocteApp
import com.nocte.tv.ai.CatchUpView
import com.nocte.tv.ai.Last
import com.nocte.tv.ai.NoText
import com.nocte.tv.ai.Recap
import com.nocte.tv.ai.RecapState
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.ui.GUTTER
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.PageEmpty
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageLoading
import com.nocte.tv.ui.look.PlayerStyles
import kotlinx.coroutines.android.awaitFrame
import java.time.Instant

/** The paragraphs' column (PonmeAlDia: 980 wide, lines 38 apart, 20 between paragraphs). */
private const val RECAP_WIDTH = 980
private const val RECAP_LINE = 38
private const val RECAP_GAP = 20
/**
 * The paragraphs' room: from 324 (the eyebrow, the logo and the line above them) to 828, which leaves the
 * buttons (44 + 68) clear of the note at the foot (at 964).
 */
private const val RECAP_ROOM = 504

/** Whether paragraphs fit Ponme al día's column, measured as they will draw (Recap.fitted cuts them to it). */
@Composable
internal fun rememberRecapFits(): (List<String>) -> Boolean {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(measurer, density) {
        { paragraphs: List<String> ->
            val width = with(density) { RECAP_WIDTH.dp.roundToPx() }
            val lines = paragraphs.sumOf {
                measurer.measure(it, PlayerStyles.recapText, constraints = Constraints(maxWidth = width)).lineCount
            }
            lines * RECAP_LINE + (paragraphs.size - 1).coerceAtLeast(0) * RECAP_GAP <= RECAP_ROOM
        }
    }
}

/** Ponme al día's dim from the left (.94, .90, .72), baked ([bakedShade]). */
private val RECAP_DIM = Look.Player.recapDim.let { listOf(0f to it[0], .5f to it[1], 1f to it[2]) }

/**
 * Ponme al día's screen (docs/redesign: PonmeAlDia), and ¿Qué me he perdido?'s: over the paused video or
 * the title's backdrop, the dim, the eyebrow with its spark, the logo, where the text stops, the text (or
 * Gemini at work, or why there is none), the buttons and the note at the foot. Dark in every mode. The
 * text fades in and the buttons glide down with it; the first button keeps the focus all along. [inset]: where the
 * column starts, the margin over the video ([EDGE]), the page's gutter over a page. The label is Nocte's (sentence case,
 * the spark in the theme's light, [VideoEyebrow]), the buttons its own ([PlayerButton]): Seguir viendo the primary.
 */
@Composable
internal fun RecapScreen(
    eyebrow: String,
    title: Title,
    line: String?,
    state: RecapState,
    working: String,
    empty: String,
    note: String,
    first: FocusRequester,
    onResume: () -> Unit,
    onClose: (() -> Unit)?,
    inset: Int = EDGE,
) {
    Box(Modifier.fillMaxSize().bakedShade(vertical = false, RECAP_DIM)) {
        Column(Modifier.offset(inset.dp, PageGrid.TOP.dp).width(RECAP_WIDTH.dp)) {
            VideoEyebrow(eyebrow, Modifier.height(TOP_LINE.dp), icon = Icons.spark)
            Spacer(Modifier.height(PlayerGrid.PART.dp))
            PlayerLogo(title.logo, title.name, 420, 78, nameWidth = RECAP_WIDTH)
            Spacer(Modifier.height(PlayerGrid.WORDS.dp))
            BasicText(line.orEmpty(), style = PlayerStyles.recapLine, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height(RECAP_LINE_H.dp))
            Spacer(Modifier.height(PlayerGrid.SECTION.dp))
            AnimatedContent(state, label = "recap",
                transitionSpec = {
                    fadeIn(tween(FADE_IN_MS, delayMillis = 60, easing = SOFT)) togetherWith fadeOut(tween(FADE_OUT_MS)) using
                        SizeTransform(clip = false) { _, _ -> tween(PANEL_MS, easing = SOFT) }
                }) { shown ->
                when (shown) {
                    is RecapState.Ready -> Column(verticalArrangement = Arrangement.spacedBy(RECAP_GAP.dp)) {
                        // Recap.fitted cut them to the room; one sentence still too long ends in an ellipsis
                        for (paragraph in shown.paragraphs) {
                            BasicText(paragraph, style = PlayerStyles.recapText, maxLines = RECAP_ROOM / RECAP_LINE,
                                overflow = TextOverflow.Ellipsis)
                        }
                    }
                    // The kit's states, a page's, where the summary will be: its loader beside what it does, or what it found
                    is RecapState.Working -> PageLoading(true, top = 0, left = 0,
                        line = if (shown.reading) stringResource(R.string.recap_reading) else working)
                    is RecapState.Empty -> PageEmpty(empty, top = 0, left = 0)
                }
            }
            Spacer(Modifier.height((PlayerGrid.SECTION + PlayerGrid.TIGHT).dp))
            Row(horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp)) {
                PlayerButton(stringResource(R.string.player_keep_watching), Icons.play, onClick = onResume, primary = true,
                    modifier = Modifier.focusRequester(first).focusProperties {
                        left = FocusRequester.Cancel
                        up = FocusRequester.Cancel
                        down = FocusRequester.Cancel
                        if (onClose == null) right = FocusRequester.Cancel
                    })
                if (onClose != null) {
                    PlayerButton(stringResource(R.string.recap_close), null, onClick = onClose,
                        modifier = Modifier.focusProperties {
                            right = FocusRequester.Cancel
                            up = FocusRequester.Cancel
                            down = FocusRequester.Cancel
                        })
                }
            }
        }
        BasicText(note, style = PlayerStyles.recapNote, maxLines = 2,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = inset.dp, bottom = PlayerGrid.FOOT.dp).width(PlayerGrid.WORDS_W.dp))
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { first.requestFocus() }
    }
}

/** The kit's fades: in as everything comes, out as a page leaves. */
private const val FADE_IN_MS = Motion.FADE_MS
private const val FADE_OUT_MS = Motion.PAGE_OUT_MS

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

/**
 * Ponme al día over a title's page (Pelicula, Serie): made once for the point where it was left, kept,
 * and shown as it comes. [onResume] goes on with it (Reanudar, Seguir con); [onClose] back to the page.
 */
@Composable
internal fun CatchUpScreen(title: Title, film: Boolean, first: FocusRequester, onResume: () -> Unit, onClose: () -> Unit) {
    val app = NocteApp.of(LocalContext.current)
    val fits = rememberRecapFits()
    var view by remember(title.id) { mutableStateOf(CatchUpView()) }
    LaunchedEffect(title.id) {
        app.recaps.catchUp(title.id, film, fits) { view = it }
    }
    RecapScreen(stringResource(R.string.catch_up), title, catchUpLine(view.last, view.lastPlayed), view.state,
        working = stringResource(R.string.recap_working), empty = emptyText((view.state as? RecapState.Empty)?.why),
        note = stringResource(if (film) R.string.recap_note_film else R.string.recap_note_series),
        first = first, onResume = onResume, onClose = onClose, inset = GUTTER)
}

/**
 * Ponme al día from its offer at playback (Kodyfin's): the recap the offer made for where the title was left, never
 * asked again, over the video the offer paused; [onResume] closes it and the video plays again.
 */
@Composable
internal fun OfferedCatchUp(title: Title, film: Boolean, view: CatchUpView, onResume: () -> Unit) {
    val first = remember { FocusRequester() }
    RecapScreen(stringResource(R.string.catch_up), title, catchUpLine(view.last, view.lastPlayed), view.state,
        working = stringResource(R.string.recap_working), empty = emptyText((view.state as? RecapState.Empty)?.why),
        note = stringResource(if (film) R.string.recap_note_film else R.string.recap_note_series),
        first = first, onResume = onResume, onClose = null)
}

/**
 * ¿Qué me he perdido? over the paused video: the last ten minutes up to the moment playing, from its
 * dialogue (read ahead while it played). [onResume] closes it, and the video plays again.
 */
@Composable
internal fun MissedScreen(playback: Playback, positionMs: Long, onResume: () -> Unit) {
    val now = playback.nowPlaying ?: return
    val app = NocteApp.of(LocalContext.current)
    val fits = rememberRecapFits()
    val first = remember { FocusRequester() }
    var state by remember(now.title.id, positionMs) { mutableStateOf<RecapState>(RecapState.Working()) }
    LaunchedEffect(now.title.id, positionMs) {
        app.recaps.missed(now.title.id, now.sourceId, now.texts, now.runtimeSeconds / 60.0, positionMs / 1000.0, fits) { state = it }
    }
    val minutes = ((positionMs / 1000.0).coerceAtMost(Recap.WINDOW) / 60.0).let { kotlin.math.ceil(it).toInt() }.coerceAtLeast(1)
    RecapScreen(stringResource(R.string.player_missed), now.title,
        pluralStringResource(R.plurals.missed_last_minutes, minutes, minutes), state,
        working = stringResource(R.string.missed_working), empty = emptyText((state as? RecapState.Empty)?.why, minutes),
        note = stringResource(R.string.missed_note), first = first, onResume = onResume, onClose = null)
}

/** The recap's title's line. */
private const val RECAP_LINE_H = 28
