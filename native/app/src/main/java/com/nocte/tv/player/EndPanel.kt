package com.nocte.tv.player

import com.nocte.tv.ui.look.appear
import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.size.Scale
import com.nocte.tv.NocteApp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.ai.SubtitleText
import com.nocte.tv.jellyfin.NowPlaying
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.services.MyListDates
import com.nocte.tv.services.Ratings
import com.nocte.tv.ui.PageMarks
import com.nocte.tv.ui.Picture
import com.nocte.tv.ui.RatingIcons
import com.nocte.tv.ui.RowFocus
import com.nocte.tv.ui.Seen
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.HINT_H
import com.nocte.tv.ui.look.KeyHint
import com.nocte.tv.ui.look.LightRow
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.RowPivot
import com.nocte.tv.ui.look.SelectChip
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.VideoCaps
import com.nocte.tv.ui.look.VideoCard
import com.nocte.tv.ui.look.VideoGrid
import com.nocte.tv.ui.look.VideoLine
import com.nocte.tv.ui.look.VideoWords
import com.nocte.tv.ui.look.pictureShade
import com.nocte.tv.ui.plainCoverOf
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The ratings in the panel's order (ReproductorFinal: No me gusta, Me gusta, Me encanta). */
private val RATINGS = listOf(Ratings.DOWN, Ratings.UP, Ratings.LOVE)
/** The end's two blocks stand on one line over the keys' hint, as far from it as the controls' parts are. */
private const val BLOCKS_FOOT = VideoGrid.FOOT + HINT_H + VideoGrid.GROUP_GAP + Space.S8
/** What ended and its ratings: how wide, and its logo at its largest; at its right, where Más como esta's cards start. */
private const val BLOCK_W = 640
private const val LOGO_W = 460
private const val LOGO_H = 96
private const val ROW_X = VideoGrid.SIDE + BLOCK_W + Space.S64
/** Room left of the cards for the focused one's lift: the card before it is out of sight past it. */
private const val CARDS_ROOM = 24
/** The cards whose pictures load ahead: those in sight as it opens, and the next. */
private const val CARDS_AHEAD = 4
/** How long the line that says a rating was not saved stays. */
private const val NOTE_HOLD_MS = 3_200L
/** A read that failed (the server away) is tried again this much later, a few times at most. */
private const val READ_AGAIN_MS = 60_000L
private const val READ_TRIES = 3

/**
 * Where the panel's focus is kept while it hides (the controls over it, Back) and as it comes back: a rating,
 * or the card Más como esta was left on, its row where it was scrolled.
 */
@Stable
internal class EndFocus {
    val ratings = List(RATINGS.size) { FocusRequester() }
    val row = RowFocus()
    val list = LazyListState()
    /** The rating last focused; null before the panel first took the focus. */
    var rating: Int? = null
    var onCards = false

    /** The focus back where it was left; the first time on the rating on show ([shown]), else on Me encanta. */
    fun restore(shown: String): Boolean {
        if (onCards && row.restore()) return true
        val index = rating ?: RATINGS.indexOf(shown).takeIf { it >= 0 } ?: RATINGS.lastIndex
        return runCatching { ratings[index].requestFocus() }.getOrDefault(false)
    }
}

/**
 * The end panel's state for the title playing (spec: When a film ends, kept from Kodyfin's skipping.Session and
 * filmend): for a film, and for an episode its series' look-up found none after (the series' last on the server),
 * unless Ajustes' Al acabar una película says No mostrar. What it shows is read ahead, never at the credits: half
 * way through, the title's marks (a series' for its last episode) and, for a film, Más como esta; the cards'
 * pictures load a minute and a half before it opens. Where the credits start ([EndCredits.ending]): a sure credits mark
 * of the skips' plan (SkipPlans), or the file's credits chapter, else the dialogue (a probable mark of the segment
 * databases near its last line), read 45 s into playback with the same fetch as ¿Qué me he perdido? (one request,
 * the server's first reading of a file is slow), else the length; where the dialogue can be read it waits for it,
 * so a title resumed near its end is not covered by the length's guess. It is [due] while playback is in one of its
 * windows (it steps aside for a scene after the credits); Back hides it until a seek before them.
 */
@Stable
internal class EndState(private val app: NocteApp, private val playback: Playback, private val scope: CoroutineScope) {
    /** What it is for; null where it never shows (or while an episode's look-up has not answered). */
    var endFor by mutableStateOf<EndFor?>(null)
        private set
    /** Playback is in one of its windows, what it shows is read and Back has not hidden it. */
    var due by mutableStateOf(false)
        private set
    /** Its rating: the film's marks, or its series', once Jellyfin said them. */
    var marks by mutableStateOf<PageMarks?>(null)
        private set
    /** Más como esta, a film's (none for a series). */
    var cards by mutableStateOf<List<Title>>(emptyList())
        private set
    /** A series' last episode: whether the series has ended (Último capítulo, else Último disponible). */
    var seriesEnded by mutableStateOf(false)
        private set
    var focus by mutableStateOf(EndFocus())
        private set

    private var title: UUID? = null
    private var on = true
    /** Where playback began: the dialogue is read once 45 s have played from there. */
    private var startedAt = -1L
    private var lengthMs = 0L
    private var windows: List<Span> = emptyList()
    /** The speech lines, once read; null while unknown. */
    private var found: List<Span>? = null
    private var stale = true
    /** The skips' plan the windows were last worked out from: a new one works them out again. */
    private var planRead: SkipPlan? = null
    /** The title has a text track to read its dialogue from. */
    private var readable = false
    private var dialogueAsked = false
    /** Where the credits start is as sure as it gets: a chapter says it, or the dialogue was read or cannot be. */
    private var settled = false
    private var reading = false
    private var read = false
    private var tries = 0
    private var readAgainAt = 0L
    private var preloaded = false
    private var away = false
    private val jobs = mutableListOf<Job>()

    /** Where playback is (the controls' loop, four times a second): reads ahead, works out the windows, and whether it is due. */
    fun follow(positionMs: Long, durationMs: Long) {
        val now = playback.nowPlaying ?: return
        if (now.title.id != title) start(now)
        if (startedAt < 0) startedAt = positionMs
        if (endFor == null) endFor = EndRules.endFor(now.title.kind, playback.nextKnown, playback.next != null, on)
        val kind = endFor ?: return
        if (durationMs <= 0) return
        // The skips' plan: the file's chapters at once, the segment databases' marks as they answer (SkipPlans)
        val plan = playback.plan
        if (plan !== planRead) {
            planRead = plan
            stale = true
        }
        val credits = SkipPlans.credits(plan, durationMs)
        val scene = plan.scene.takeIf { credits != null }
        if (!settled && (EndCredits.settles(credits, durationMs) || !readable)) settled = true
        if (!settled && !dialogueAsked && EndRules.dialogueNow(startedAt, positionMs)) {
            dialogueAsked = true
            readDialogue(now)
        }
        if (stale || durationMs != lengthMs) {
            stale = false
            lengthMs = durationMs
            EndCredits.ending(durationMs, credits, scene, found, film = kind == EndFor.FILM)?.let { ending ->
                windows = EndCredits.windows(ending, durationMs)
                Out.i("end: ${kind.name.lowercase()}, credits by ${ending.source.name.lowercase()} at ${ending.startMs / 1000} s " +
                    "of ${durationMs / 1000} s, ${ending.scenes.size} scenes after them, ${windows.size} windows")
            }
        }
        if (!read && !reading && tries < READ_TRIES && EndRules.readNow(positionMs, durationMs) &&
            SystemClock.elapsedRealtime() >= readAgainAt) {
            readAhead(now, kind)
        }
        val first = windows.firstOrNull()
        if (read && !preloaded && first != null && positionMs >= first.fromMs - EndRules.PRELOAD_MS) {
            preloaded = true
            preload(now)
        }
        if (away && EndRules.hiddenEnds(windows, positionMs)) away = false
        val was = due
        due = read && settled && !away && EndRules.due(windows, positionMs)
        if (due && !was) Out.i("end: shown at ${positionMs / 1000} s")
    }

    /** Back: the credits run on without it; a seek back before them brings it again. */
    fun hide() {
        away = true
        due = false
        Out.i("end: hidden")
    }

    /** A new title in this player: nothing of the last one's. */
    private fun start(now: NowPlaying) {
        jobs.forEach { it.cancel() }
        jobs.clear()
        title = now.title.id
        on = playback.settings.filmEnd
        endFor = null
        due = false
        marks = null
        cards = emptyList()
        seriesEnded = false
        focus = EndFocus()
        startedAt = -1L
        lengthMs = 0L
        windows = emptyList()
        found = null
        stale = true
        planRead = null
        readable = now.sourceId != null && SubtitleText.ranked(now.texts).isNotEmpty()
        dialogueAsked = false
        settled = false
        reading = false
        read = false
        tries = 0
        readAgainAt = 0L
        preloaded = false
        away = false
    }

    /** The dialogue's lines, from its best full text track, kept or fetched (the recaps' own fetch). */
    private fun readDialogue(now: NowPlaying) {
        val server = app.server()
        val source = now.sourceId
        if (server == null || source == null) {
            settled = true
            return
        }
        val id = now.title.id
        jobs += scope.launch {
            val started = SystemClock.elapsedRealtime()
            val cues = try {
                app.recaps.dialogue(server, id, source, now.texts, now.runtimeSeconds / 60.0)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Out.failure("end: dialogue not read", e)
                null
            }
            if (title != id) return@launch
            // Without a full track the length decides
            if (cues != null) {
                val lines = withContext(Dispatchers.Default) { EndCredits.lines(cues, listOf(now.title.name)) }
                found = lines
                Out.i("end: ${lines.size} lines of ${cues.size} cues in ${SystemClock.elapsedRealtime() - started} ms")
            }
            stale = true
            settled = true
        }
    }

    /** The rating's marks and the record's word on them, and a film's cards, without its No me gusta titles. */
    private fun readAhead(now: NowPlaying, kind: EndFor) {
        val server = app.server() ?: return
        val id = (if (kind == EndFor.SERIES) now.seriesId else now.title.id) ?: return
        reading = true
        tries++
        jobs += scope.launch {
            val started = SystemClock.elapsedRealtime()
            try {
                val record = withContext(Dispatchers.IO) { runCatching { Ratings.read(app) }.getOrDefault(emptyMap()) }
                val known = withContext(Dispatchers.IO) { server.endMarks(id) }
                val similar = if (kind != EndFor.FILM) emptyList() else try {
                    withContext(Dispatchers.IO) { server.similarCards(id) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Out.failure("end: similar titles not read", e)
                    emptyList()
                }
                if (title != now.title.id) return@launch
                marks = PageMarks(app, id, kind == EndFor.SERIES).apply {
                    take(known.marks, known.copies)
                    takeEntry(record[MyListDates.key(id.toString())])
                }
                cards = EndRules.picks(similar, now.title, record.filterValues { it.rating == Ratings.DOWN }.keys) { Seen.of(it) }
                seriesEnded = known.ended
                read = true
                Out.i("end: read in ${SystemClock.elapsedRealtime() - started} ms, ${cards.size} cards")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Out.failure("end: marks not read", e)
                readAgainAt = SystemClock.elapsedRealtime() + READ_AGAIN_MS
            } finally {
                // A read cancelled for the next title leaves that title's alone
                if (title == now.title.id) reading = false
            }
        }
    }

    /** The logo's and the first cards' pictures into memory, as the panel asks for them, so they show as it opens. */
    private fun preload(now: NowPlaying) {
        val loader = SingletonImageLoader.get(app)
        val requests = buildList {
            now.title.logo?.let { add(ImageRequest.Builder(app).data(it).size(Server.LOGO_W, Server.LOGO_H).scale(Scale.FIT).build()) }
            for (card in cards.take(CARDS_AHEAD)) {
                card.art?.let {
                    add(ImageRequest.Builder(app).data(it).size(Server.LANDSCAPE_W, Server.LANDSCAPE_H).scale(Scale.FILL).build())
                }
                card.cardLogo?.let {
                    add(ImageRequest.Builder(app).data(it).size(Server.CARD_LOGO_W, Server.CARD_LOGO_H).scale(Scale.FIT).build())
                }
            }
        }
        jobs += scope.launch { for (request in requests) loader.execute(request) }
    }
}

@Composable
internal fun rememberEndState(playback: Playback, scope: CoroutineScope): EndState {
    val app = NocteApp.of(LocalContext.current)
    return remember(playback) { EndState(app, playback, scope) }
}

/**
 * The end panel (board 05: «la pausa y el final son de la imagen»; Kodyfin's, spec: When a film ends): the title's picture
 * fills the screen as the credits roll under it, and on it what ended (Has terminado and the logo; a series' last episode by
 * its numbers), ¿Qué te ha parecido? with No me gusta, Me gusta and Me encanta (written as the page's Valorar writes them,
 * [PageMarks]), and for a film Más como esta, whose OK opens the title's page in place of the player ([onOpen]). Left and
 * Right go along the ratings and the cards; Back and Up and Down are the controls' ([PlayerControls]). Its words settle on
 * the picture as it fades in ([falls]).
 */
@Composable
internal fun EndPanel(end: EndState, playback: Playback, onOpen: ((Title) -> Unit)?) {
    val now = playback.nowPlaying ?: return
    val marks = end.marks ?: return
    val kind = end.endFor ?: return
    val cards = end.cards
    Box(Modifier.fillMaxSize()) {
        TitlePicture(now.title.backdrop)
        Box(Modifier.fillMaxSize().pictureShade()) {
            Box(Modifier.fillMaxSize().appear()) {
                RatingBlock(end, now, marks, kind, cards.isNotEmpty(),
                    Modifier.align(Alignment.BottomStart).padding(start = VideoGrid.SIDE.dp, bottom = BLOCKS_FOOT.dp))
                if (cards.isNotEmpty()) SimilarRow(end.focus, cards, onOpen,
                    Modifier.align(Alignment.BottomStart).padding(bottom = BLOCKS_FOOT.dp))
                KeyHint(stringResource(R.string.end_hint),
                    Modifier.align(Alignment.BottomStart).padding(start = VideoGrid.SIDE.dp, bottom = VideoGrid.FOOT.dp))
            }
        }
    }
}

/** What ended and its ratings: the eyebrow, its logo, the question, the three ratings and the line under them. */
@Composable
private fun RatingBlock(end: EndState, now: NowPlaying, marks: PageMarks, kind: EndFor, hasCards: Boolean, modifier: Modifier) {
    val focus = end.focus
    val shown = marks.rating
    var focused by remember { mutableStateOf<String?>(null) }
    Column(modifier.width(BLOCK_W.dp)) {
        VideoCaps(when (kind) {
            EndFor.FILM -> stringResource(R.string.end_finished)
            // "T3 · E6 · Último capítulo"
            EndFor.SERIES -> {
                val season = now.title.season
                val number = now.title.episode
                val numbers = if (season != null && number != null) stringResource(R.string.season_episode, season, number)
                    else now.title.episodeName
                listOfNotNull(numbers, stringResource(if (end.seriesEnded) R.string.end_last_episode else R.string.end_last_available))
                    .joinToString(" · ")
            }
        })
        PlayerLogo(now.title.logo, now.title.name, LOGO_W, LOGO_H, Modifier.padding(top = Space.S16.dp), nameWidth = BLOCK_W)
        // On two lines where a series' takes them: Más como esta is a film's, so nothing stands at its right
        BasicText(stringResource(when {
            kind == EndFor.FILM -> R.string.end_question
            end.seriesEnded -> R.string.end_question_series
            else -> R.string.end_question_current
        }), Modifier.padding(top = Space.S32.dp), style = VideoWords.question, maxLines = 2, overflow = TextOverflow.Ellipsis)
        // The three at their whole width, past the block's if they must (Me encanta's words never cut)
        Row(Modifier.padding(top = Space.S20.dp).wrapContentWidth(Alignment.Start, unbounded = true),
            horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp)) {
            RATINGS.forEachIndexed { index, rating ->
                val last = index == RATINGS.lastIndex
                SelectChip(stringResource(RatingIcons.label(rating)), rating == shown, { marks.rate(rating) },
                    Modifier
                        .focusProperties {
                            up = FocusRequester.Cancel
                            down = FocusRequester.Cancel
                            if (index == 0) left = FocusRequester.Cancel
                            if (last && !hasCards) right = FocusRequester.Cancel
                        }
                        // Right from Me encanta: the card Más como esta was left on
                        .then(if (last && hasCards) Modifier.onPreviewKeyEvent { event ->
                            event.key == Key.DirectionRight && event.type == KeyEventType.KeyDown && focus.row.restore()
                        } else Modifier)
                        .focusRequester(focus.ratings[index]),
                    icon = RatingIcons.of(rating), onFocused = { has ->
                        if (has) {
                            focused = rating
                            focus.rating = index
                            focus.onCards = false
                        } else if (focused == rating) focused = null
                    })
            }
        }
        // A refusal for a while; on the rating on show, that OK takes it back; else what a rating does
        val refusal = marks.note
        LaunchedEffect(refusal) {
            if (refusal == null) return@LaunchedEffect
            delay(NOTE_HOLD_MS)
            marks.note = null
        }
        val line = refusal ?: if (focused != null && focused == shown && shown != Ratings.NONE) stringResource(R.string.end_yours)
            else stringResource(R.string.end_note)
        Crossfade(line, Modifier.padding(top = Space.S16.dp), animationSpec = Motion.fade(), label = "note") { VideoLine(it) }
    }
}

/**
 * Más como esta: its name, and the kit's landscape cards on the picture ([VideoCard]) with their words. The focused card
 * settles where the first one starts, as Inicio's rows, the ones before it gliding out past the row's left edge.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SimilarRow(focus: EndFocus, cards: List<Title>, onOpen: ((Title) -> Unit)?, modifier: Modifier) {
    val density = LocalDensity.current
    val pivot = remember(density) { RowPivot(with(density) { CARDS_ROOM.dp.toPx() }) }
    Column(modifier.padding(start = (ROW_X - CARDS_ROOM).dp).fillMaxWidth()) {
        BasicText(stringResource(R.string.row_similar), Modifier.padding(start = CARDS_ROOM.dp, bottom = Space.S20.dp),
            style = VideoWords.question, maxLines = 1)
        CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
            LightRow(focus.row.row(Modifier.fillMaxWidth(), focus.list), focus.list,
                contentPadding = PaddingValues(start = CARDS_ROOM.dp, end = VideoGrid.SIDE.dp),
                horizontalArrangement = Arrangement.spacedBy(Gaps.CARDS.dp)) {
                itemsIndexed(cards, key = { _, title -> title.id }) { index, title ->
                    VideoCard(title.name, caption(title), { onOpen?.invoke(title) }, focus.row.card(index, cards.size).focusProperties {
                        up = FocusRequester.Cancel
                        down = FocusRequester.Cancel
                        if (index == 0) left = focus.ratings.last()
                        if (index == cards.lastIndex) right = FocusRequester.Cancel
                    }, seen = Seen.of(title), onFocused = { focus.onCards = true }) {
                        Picture(title.art, Server.LANDSCAPE_W, Server.LANDSCAPE_H, Modifier.matchParentSize(), plainCoverOf(title))
                    }
                }
            }
        }
    }
}

/** A card's line: its year, its length and whether it was watched (as its tick, ui/Seen.kt). */
@Composable
private fun caption(title: Title): String {
    val seen = stringResource(R.string.saga_seen)
    return listOfNotNull(title.year?.toString(), title.minutes?.let { spokenMinutes(it) }, seen.takeIf { Seen.of(title) })
        .joinToString(" · ")
}
