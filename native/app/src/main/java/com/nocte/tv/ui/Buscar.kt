package com.nocte.tv.ui

import com.nocte.tv.ui.look.pageFade
import com.nocte.tv.ui.look.heldWaits
import com.nocte.tv.ui.look.LocalRowEdge
import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.NocteApp
import com.nocte.tv.Source
import com.nocte.tv.Sources
import com.nocte.tv.apps.AppRow
import com.nocte.tv.apps.AppRowStore
import com.nocte.tv.games.Game
import com.nocte.tv.games.GameStart
import com.nocte.tv.games.Launch
import com.nocte.tv.games.Play
import com.nocte.tv.games.PlayFailure
import com.nocte.tv.games.StartFrom
import com.nocte.tv.games.Systems
import com.nocte.tv.live.Channel
import com.nocte.tv.live.LiveKeeper
import com.nocte.tv.live.Origin
import com.nocte.tv.music.MusicItem
import com.nocte.tv.music.MusicSaved
import com.nocte.tv.search.Find
import com.nocte.tv.ai.Ask
import com.nocte.tv.ai.AskRow
import com.nocte.tv.ai.BuscarAsk
import com.nocte.tv.apps.AppCatalog
import com.nocte.tv.daily.DailyKeeper
import com.nocte.tv.dream.DreamStore
import com.nocte.tv.jellyfin.ElsewhereMark
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.Person
import com.nocte.tv.jellyfin.SearchResults
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.jellyfin.elsewhereId
import com.nocte.tv.services.OnServiceTitle
import com.nocte.tv.services.OutsideResults
import com.nocte.tv.services.OutsideSearch
import com.nocte.tv.services.Services
import com.nocte.tv.tmdb.Tmdb
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.seenMark
import com.nocte.tv.ui.look.Brisa
import com.nocte.tv.ui.look.BrisaGround
import com.nocte.tv.ui.look.picture
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.CARD_LINE_H
import com.nocte.tv.ui.look.CARD_NAME_H
import com.nocte.tv.ui.look.CARD_WORDS_GAP
import com.nocte.tv.ui.look.CardShape
import com.nocte.tv.ui.look.CardWords
import com.nocte.tv.ui.look.CastFace
import com.nocte.tv.ui.look.FailedState
import com.nocte.tv.ui.look.FieldVoice
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LiftCard
import com.nocte.tv.ui.look.ListRow
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.NothingState
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageLoading
import com.nocte.tv.ui.look.PosterCard
import com.nocte.tv.ui.look.ROW_H
import com.nocte.tv.ui.look.ROW_HEADING_H
import com.nocte.tv.ui.look.RowHeading
import com.nocte.tv.ui.look.SearchPad
import com.nocte.tv.ui.look.Shelf
import com.nocte.tv.ui.look.StateAction
import com.nocte.tv.ui.look.StateTile
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.appear
import com.nocte.tv.ui.look.footDrop
import com.nocte.tv.ui.look.onTopWhileFocused
import com.nocte.tv.ui.look.rememberFocusGlide
import com.nocte.tv.ui.look.rememberLoadingShown
import com.nocte.tv.ui.look.rememberRowPivot
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

// Buscar, in board pixels: the whole screen, made for the sofa, the field and its keys at its left ([SearchPad], Música's
// too) and the results at its right (the household's keys since Kodyfin: Netflix's)
/** The field on the page's first line ([PageGrid.TOP]: the clock clear at the top right), its keys under it. */
private const val FIELD_TOP = PageGrid.TOP
/** Sugerencias 40 under the keys: its heading, then a row for each, as far apart as the keys over them. */
private const val SUGGESTIONS_TOP = FIELD_TOP + SearchPad.HEIGHT + Space.S40
private const val SUGGESTIONS_GAP = SearchPad.KEY_GAP
/** As many as stand whole over the page's foot, the last one someone's name. */
private const val SUGGESTIONS =
    (PageGrid.H - PageGrid.BOTTOM - SUGGESTIONS_TOP - ROW_HEADING_H) / (ROW_H + SUGGESTIONS_GAP)
/** A suggestion's icon (board 13's). */
private const val SUGGESTION_ICON = 28
/**
 * The results' cards, as far from the keys as the kit keeps them ([SearchPad.RESULTS_GAP]), from the field's top to the
 * screen's foot. Their rows are the kit's shelves ([Shelf]), whose first card stands a gutter in: their column starts that much
 * before the cards ([COLUMN_X]).
 */
private const val RESULTS_X = GUTTER + SearchPad.WIDTH + SearchPad.RESULTS_GAP
private const val COLUMN_X = RESULTS_X - PageGrid.GUTTER
/** The results' first heading stands at the field's top (the board buscar-todo). */
private const val RESULTS_TOP = FIELD_TOP
/** What shows of the results before their cards' start: the focused one's ring and light, never up to the keys. */
private const val RESULTS_LIGHT = 40
private const val RESULTS_H = PageGrid.H - RESULTS_TOP
/** A pause in the typing before Jellyfin is asked. */
private const val TYPING_PAUSE = 300L
/** And a pause more, once Jellyfin's titles show, before TMDb is asked for the services' (as the typing rests). */
private const val OUTSIDE_PAUSE = 600L
/** How long what Nocte holds itself waits for Jellyfin's first titles, which go over it, so nothing jumps down as they come. */
private const val TITLES_WAIT = 1_200L
/** How long a request waits for Jellyfin's titles for its words (a title of the library is no request). */
private const val LIBRARY_WAIT = 3_000L
/** The key the focus starts on: the first letter. */
private const val FIRST_KEY = "key:0.0"

// The results' rows, read from the sofa (the user on the TV, 9 December 2026: «Los resultados de la búsqueda son muy
// pequeños y cuesta verlos»): the kit's shelves and cards as on every page (a poster of 288 x 432 with its name and its line,
// someone's round face), three whole posters beside the keys and the fourth cut at the screen's edge
/**
 * Its rows stand closer than a page's, so three kinds show at once (the board buscar-todo): the posters as near their heading
 * as a focused one's ring leaves its words clear, and a row under another.
 */
private const val CARDS_GAP = Space.S8
private const val ROWS_GAP = Space.S24
/** From a row's top to its cards. */
private const val CARDS_TOP = ROW_HEADING_H + CARDS_GAP
private val CARD_GAP = CardShape.POSTER.gap
/** Para lo que pides' cards: their name under them as every card's, and Gemini's reason in three lines at most. */
private const val AI_REASON_LINES = 3
/** The letters' own height past their lines', the first's and the last's: short of it, the last line would not come. */
private const val AI_LINES_ROOM = 12
private val AI_CARD_H = CardShape.POSTER.h + CARD_WORDS_GAP + CARD_NAME_H + AI_REASON_LINES * CARD_LINE_H + AI_LINES_ROOM
/**
 * The picks' places while Gemini answers: those whole between the row's start and the gutter's mirror, the mark over them, and
 * one more cut at the edge as a row's last card.
 */
private val AI_PLACES_WHOLE = (PageGrid.W - GUTTER - RESULTS_X + CARD_GAP) / (CardShape.POSTER.w + CARD_GAP)
private val AI_PLACES = AI_PLACES_WHOLE + 1

/**
 * Buscar con IA's row for [words] (docs/redesign: BuscarIA): until it is known whether it shows, then its places
 * while Gemini answers ([asking]), then its [row].
 */
internal data class AiRow(val words: String, val row: AskRow? = null, val asking: Boolean = false) {
    val shows: Boolean get() = asking || row != null
}

/**
 * Buscar with nothing typed (just opened, or after Borrar todo): this week's Top 10, Kodyfin's rule (its spec,
 * Borrar todo), Jellyfin's [titles] in their order.
 */
internal data class SearchTop(val titles: List<Title>) {
    companion object {
        /** None without a title of Jellyfin's. */
        fun of(titles: List<Title>): SearchTop? = titles.filter { it.elsewhere == null }.takeIf { it.isNotEmpty() }?.let(::SearchTop)
    }
}

/**
 * Buscar en todo (docs/brisa: buscar-todo): the words typed with the keys on the left, the remote's digits or a
 * keyboard, or said (Voz, the TV's own recogniser); on the right Jellyfin's films, series and people with those words, then
 * what else Nocte has by that name (BuscarFound.kt): what the channels have on, the stations, YouTube Music's answer, the games,
 * the apps and Ajustes' settings, each doing its thing with OK ([onWatch], [onMusic], [onGame]); a few suggestions under the
 * keys. A setting's or an app's row goes over the titles only when its name begins so (Find.order). Without Jellyfin it asks
 * no server and finds the rest. OK on a title opens its page; on someone, theirs; OK held on a title,
 * its menu ([onPlay] for its Reproducir; without it, its page).
 * Words that read as a request ("una serie como … pero más adulta") also ask Gemini once the keys rest
 * (Buscar con IA, docs/redesign: BuscarIA, ai/Ask.kt): its picks show over the results, Para lo que pides,
 * each with its reason, and Más ideas asks again without them. Jellyfin's titles never wait for it. With nothing
 * typed, this week's Top 10 stands where the results come ([SearchTop]). Opened from Inicio's ¿Qué vemos? ([listen]), it
 * listens at once: what is heard is the request, and nothing said takes it away again. Opened by a phone's Escribir
 * ([initial]), it starts with those words typed.
 */
@Composable
internal fun BuscarScreen(onOpen: (Title) -> Unit, onPerson: (Person) -> Unit, onPlace: (Place) -> Boolean, onBack: () -> Unit,
                 listen: Boolean = false, initial: String = "", onPlay: ((UUID, Int) -> Unit)? = null, onWatch: (Channel) -> Unit = {},
                 onMusic: (MusicView) -> Unit = {}, onGame: (Launch) -> Unit = {}) {
    val context = LocalContext.current
    val menus = LocalCardMenus.current
    // Whether there is a Jellyfin to ask: without one what Nocte holds itself waits for nothing
    val library = remember { NocteApp.of(context).server() != null }
    var query by remember { mutableStateOf(initial) }
    // Said with Voz, not typed: Gemini is asked almost at once, and the field shows the mic
    var spoken by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<SearchResults?>(null) }
    // Jellyfin asked for the words: before its first results the loading mark shows where they come
    var searching by remember { mutableStateOf(false) }
    // Jellyfin silent for the words typed: the kit's state where the results come, whose Reintentar asks again ([asked])
    var failed by remember { mutableStateOf(false) }
    var asked by remember { mutableIntStateOf(0) }
    // The films watched in another copy, for the results' ticks (Seen), unless heard a moment ago
    LaunchedEffect(Unit) { NocteApp.of(context).server()?.let { Seen.refresh(it) } }
    // Nothing typed: this week's Top 10 as Inicio last listed it (DreamStore), asked for only when Inicio kept none, or
    // kept it before its posters were (no card of it has one)
    // Whether it is known yet if there is a Top 10: none (a fresh install) leaves the kit's state where it would stand
    var topHeard by remember { mutableStateOf(false) }
    val top by produceState<SearchTop?>(null) {
        value = withContext(Dispatchers.IO) {
            DreamStore.top10(context).takeIf { kept -> kept.any { it.art != null } }?.let(SearchTop::of) ?: try {
                NocteApp.of(context).server()?.let { SearchTop.of(it.topTitles(DailyKeeper.top10(context))) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failed: Exception) {
                Out.failure("buscar: the Top 10 did not come", failed)
                null
            }
        }
        topHeard = true
    }
    LaunchedEffect(query.trim(), asked) {
        val words = query.trim()
        if (words.isEmpty()) {
            results = null
            searching = false
            failed = false
            return@LaunchedEffect
        }
        delay(TYPING_PAUSE)
        val server = NocteApp.of(context).server() ?: return@LaunchedEffect
        val started = SystemClock.uptimeMillis()
        searching = true
        runCatching { withContext(Dispatchers.IO) { server.search(words) } }
            .onSuccess {
                results = it
                failed = false
                Out.i("buscar: ${it.movies.size} films, ${it.series.size} series, ${it.people.size} people in " +
                    "${SystemClock.uptimeMillis() - started} ms")
            }
            .onFailure {
                if (it !is CancellationException) {
                    Out.failure("buscar: Jellyfin failed", it)
                    // What an older ask found says nothing of these words
                    results = null
                    failed = true
                }
            }
        // Newer words took over when this ask was cancelled: they say when they are done
        if (isActive) searching = false
    }
    // The household's services' titles for the same words, once Jellyfin's show and the typing rests a moment
    // more (OutsideSearch: TMDb's search and where its first few are, kept a while)
    var outside by remember { mutableStateOf<OutsideResults?>(null) }
    LaunchedEffect(results) {
        val found = results
        if (found == null || outside?.query != found.query) outside = null
        if (found == null) return@LaunchedEffect
        delay(OUTSIDE_PAUSE)
        val app = NocteApp.of(context)
        val key = app.server()?.config?.tmdbKey ?: return@LaunchedEffect
        val started = SystemClock.uptimeMillis()
        runCatching {
            withContext(Dispatchers.IO) {
                val index = DailyKeeper.index(context)
                OutsideSearch.find(context, Tmdb(app.http, key), found.query, { ref -> index?.find(ref) }, found.movies + found.series)
            }
        }.onSuccess { heard ->
            if (heard == null) return@onSuccess
            outside = heard
            if (heard.titles.isNotEmpty()) {
                Out.i("buscar: ${heard.titles.size} on the household's services in ${SystemClock.uptimeMillis() - started} ms")
            }
        }.onFailure { if (it !is CancellationException) Out.failure("buscar: TMDb failed", it) }
    }
    // What Nocte holds itself, read once as Buscar opens (again as a source is switched), answers each letter at once
    val shelf by produceState<FoundShelf?>(null, Sources.version) { value = FoundShelf.read(context) }
    var here by remember { mutableStateOf<FoundHere?>(null) }
    LaunchedEffect(query.trim(), shelf) {
        val words = query.trim()
        val held = shelf ?: return@LaunchedEffect
        here = withContext(Dispatchers.IO) {
            val found = held.find(words, LiveKeeper.guide, System.currentTimeMillis() / 1000)
            if (found.games.isEmpty()) found else found.copy(games = FoundShelf.pictured(context, found.games))
        }
    }
    // YouTube Music's answer, one request once the typing rests as long as for the services' titles; never for a request
    // to Gemini. What it found for the words before stays until the next come
    var music by remember { mutableStateOf<List<MusicItem>>(emptyList()) }
    var musicAsking by remember { mutableStateOf(false) }
    LaunchedEffect(query.trim()) {
        val words = query.trim()
        val known = FoundMusic.known(words)
        if (known != null || !Sources.on(Source.MUSIC) || words.length < Find.LETTERS || Ask.wantsAi(words)) {
            music = known.orEmpty()
            musicAsking = false
            return@LaunchedEffect
        }
        musicAsking = true
        delay(TYPING_PAUSE + OUTSIDE_PAUSE)
        val found = FoundMusic.ask(context, words).orEmpty()
        if (!isActive) return@LaunchedEffect
        music = found
        musicAsking = false
    }
    // The first letters: the rows under Jellyfin's titles come with them, or once it has had its time
    var settled by remember { mutableStateOf(!library) }
    LaunchedEffect(query.isBlank()) {
        if (!library) return@LaunchedEffect
        settled = false
        if (query.isBlank()) return@LaunchedEffect
        withTimeoutOrNull(TITLES_WAIT) { snapshotFlow { results != null || failed }.first { it } }
        settled = true
    }
    // Buscar con IA (ai/BuscarAsk.kt): only with a Gemini key, and only for words that read as a request. A query
    // goes once no key at all came for a second (arrows and OK count: a word typed on the remote takes a press
    // every third of a second or so), with the focus off the results, so nothing moves under it as the row comes;
    // words said, almost at once. A newer query cancels the request under way.
    val keyAt = remember { longArrayOf(0L) }
    var resultsFocused by remember { mutableStateOf(false) }
    var ai by remember { mutableStateOf<AiRow?>(null) }
    var moreFor by remember { mutableStateOf<AskRow?>(null) }
    val aiOn = remember { BuscarAsk.available(context) }
    LaunchedEffect(query.trim()) {
        val words = query.trim()
        moreFor = null
        val asked = aiOn && Ask.wantsAi(words)
        ai = if (asked) AiRow(words) else null
        if (!asked) return@LaunchedEffect
        val settle = if (spoken) Ask.SPOKEN_MS else Ask.SETTLE_MS
        while (true) {
            snapshotFlow { resultsFocused }.first { !it }
            val wait = keyAt[0] + settle - SystemClock.uptimeMillis()
            if (wait <= 0 && !resultsFocused) break
            if (wait > 0) delay(wait)
        }
        // Jellyfin's titles for the same words first: one of the library's titles or people is no request
        val library = withTimeoutOrNull(LIBRARY_WAIT) { snapshotFlow { results }.first { it?.query == words } }
        val row = BuscarAsk.first(context, words, library) { ai = AiRow(words, asking = true) }
        ai = row?.let { AiRow(words, it) }
    }
    // Más ideas: the same request again without the titles on show; with no answer it goes, the row stays
    LaunchedEffect(moreFor) {
        val row = moreFor ?: return@LaunchedEffect
        val next = BuscarAsk.more(context, row)
        if (ai?.row === row) ai = AiRow(row.query, next ?: row.copy(more = false, fresh = null))
        moreFor = null
    }
    val scope = rememberCoroutineScope()
    var starting by remember { mutableStateOf(false) }

    /** A game, from where it was left or from its beginning; the note at the foot says why one cannot start. */
    fun start(game: Game, from: StartFrom) {
        if (starting) return
        starting = true
        scope.launch {
            try {
                onGame(Play.prepare(context, GameStart(game, from)))
            } catch (failed: PlayFailure) {
                menus.say(problemWords(context, failed.problem, game), Icons.game)
            } finally {
                starting = false
            }
        }
    }

    /** OK on what is no title nor person does its thing. */
    fun open(found: Found) {
        when (found) {
            is Found.OnAir -> if (found.channel.origin != Origin.APP) onWatch(found.channel)
                else if (!openApp(context, found.channel)) {
                    menus.say(context.getString(R.string.live_app_missing, found.channel.app?.let { found.apps.labels[it] } ?: found.channel.name))
                }
            is Found.Heard -> openItem(context, found.item, onMusic)
            is Found.Playable -> start(found.game, if (found.left != null) StartFrom.Left else StartFrom.Beginning)
            is Found.App -> AppCatalog.openOut(context, found.app.packageName)
            is Found.Setting -> if (found.page != null) runCatching { SystemPages.open(context, found.page) }
                .onFailure { Out.i("buscar: Android's page did not open") }
                else {
                    AjustesOpening.onEntry(found.entry)
                    onPlace(Place.SETTINGS)
                }
        }
    }

    /** OK held on one: the menu its card has elsewhere; none where it has none. */
    fun held(found: Found, focusBack: () -> Unit) {
        when (found) {
            is Found.Heard -> scope.launch {
                // Mi lista's music read first, so the menu says Añadir or Quitar rightly
                MusicSaved.load(context)
                menus.music(context, found.item, open = { open(found) }, focusBack = focusBack)
            }
            is Found.Playable -> if (found.left != null) menus.show(CardMenu(Systems.BY_KEY[found.game.system]?.name.orEmpty(), found.name, listOf(
                MenuItem(Choice.GAME_CONTINUE, context.getString(R.string.games_continue)) { start(found.game, StartFrom.Left) },
                MenuItem(Choice.GAME_RESTART, context.getString(R.string.games_from_start)) { start(found.game, StartFrom.Beginning) }),
                focusBack = focusBack))
            is Found.App -> {
                val order = AppRowStore.current(context).order
                val at = order.indexOf(found.app.packageName)
                if (at >= 0) menus.app(context, found.app, at, order.size,
                    onRemove = { AppRowStore.change(context) { AppRow.remove(it, found.app.packageName) } }, onSort = {
                        AjustesOpening.onApps()
                        onPlace(Place.SETTINGS)
                    }, focusBack = focusBack)
            }
            is Found.OnAir, is Found.Setting -> Unit
        }
    }
    BuscarContent(query, {
        query = it
        spoken = false
    }, {
        query = it
        spoken = true
    }, spoken, results, outside, ai?.takeIf { it.shows && it.words == query.trim() }, aiNote = aiOn,
        aiPending = ai?.takeIf { !it.shows }?.words, moreAsking = moreFor != null, searching = searching, failed = failed,
        onRetry = {
            failed = false
            searching = true
            asked++
        }, onOpen, onPerson, onPlace, onBack, onOutside = { on ->
            // Its app on the TV, on the title's search where it has one (as someone's page does)
            scope.launch {
                if (!AppCatalog.openService(context, on.service, on.found.name)) Out.i("buscar: ${on.service.key}'s app did not open")
            }
        }, onElsewhere = { title ->
            // A title of the household's services: its app, on the title's search where it has one (as Inicio's cards)
            title.elsewhere?.let { Services.of(it.service) }?.let { service ->
                scope.launch {
                    if (!AppCatalog.openService(context, service, title.name)) Out.i("buscar: ${service.key}'s app did not open")
                }
            }
        }, onMore = { row -> if (moreFor == null && ai?.row === row) moreFor = row },
        onKey = { keyAt[0] = SystemClock.uptimeMillis() }, onResultsFocus = { resultsFocused = it }, top = top, listen = listen,
        topHeard = topHeard, onPlay = onPlay, here = here, music = music, musicAsking = musicAsking, settled = settled,
        library = library, onFound = ::open, onFoundHeld = ::held)
}

/** Whether a place of Buscar is among the results on the right (a title, someone, the AI row's cards, a state's button). */
private fun inResults(place: String): Boolean =
    place.startsWith("title:") || place.startsWith("out:") || place.startsWith("person:") || place.startsWith("ai:") ||
        place.startsWith("top:") || place.startsWith("state:") || place.startsWith("found:")

/** Nocte's own listening as a search's field shows it ([SearchPad]), read through as it changes. */
internal fun Ear.fieldVoice(): FieldVoice {
    val ear = this
    return object : FieldVoice {
        override val on: Boolean get() = ear.on
        override val words: String get() = ear.words
        override val prompt: String? get() = ear.prompt
        override val level: Float get() = ear.level
        override val still: Boolean get() = VoiceInput.standIn != null
    }
}

/**
 * Buscar's screen, made for the sofa: the whole screen on the plain ground, no artwork behind it (Brisa); at its left the
 * field and its keys ([SearchPad]) and Sugerencias as the kit's rows; at its right the results' rows, the kit's shelves, each
 * starting at its first title and going back to it as the focus leaves it (RowFocus). [searching] while Jellyfin is asked for
 * the words (the loading mark until the first results), [failed] once it did not answer, [onRetry] asking it again; [top]
 * where the results come while nothing is typed, [topHeard] once it is known whether there is one (the kit's state stands
 * there when there is none); [listen]: Voz at once, asking ¿Qué te apetece ver?, and [onBack] when nothing was said
 * (¿Qué vemos?). Back from the results goes to the keys, the rows back at their first titles; from the keys, out.
 *
 * What else Nocte has by that name stands in plates: [here], what it holds itself, and [music], YouTube Music's answer
 * ([musicAsking] until it comes). The rows under the titles come once [settled]; without a [library] there are no titles to
 * wait for. OK on one, [onFound]; OK held, [onFoundHeld].
 */
@Composable
internal fun BuscarContent(query: String, onQuery: (String) -> Unit, onSpoken: (String) -> Unit = onQuery,
                           spoken: Boolean = false, results: SearchResults?, outside: OutsideResults?, ai: AiRow? = null,
                           aiNote: Boolean = false, aiPending: String? = null, moreAsking: Boolean = false, searching: Boolean = false,
                           failed: Boolean = false, onRetry: () -> Unit = {},
                           onOpen: (Title) -> Unit, onPerson: (Person) -> Unit, @Suppress("UNUSED_PARAMETER") onPlace: (Place) -> Boolean,
                           onBack: () -> Unit, onOutside: (OnServiceTitle) -> Unit, onElsewhere: (Title) -> Unit = {},
                           onMore: (AskRow) -> Unit = {}, onKey: () -> Unit = {}, onResultsFocus: (Boolean) -> Unit = {},
                           top: SearchTop? = null, listen: Boolean = false, topHeard: Boolean = true,
                           onPlay: ((UUID, Int) -> Unit)? = null, here: FoundHere? = null, music: List<MusicItem> = emptyList(),
                           musicAsking: Boolean = false, settled: Boolean = true, library: Boolean = true, onFound: (Found) -> Unit = {},
                           onFoundHeld: (Found, () -> Unit) -> Unit = { _, _ -> }) {
    val covered = LocalCovered.current
    val context = LocalContext.current
    val menus = LocalCardMenus.current
    val scope = rememberCoroutineScope()
    // Every place the focus can be, by a name of its own, so it comes back there over a closed page
    val requesters = remember { HashMap<String, FocusRequester>() }
    var last by remember { mutableStateOf(FIRST_KEY) }
    // The key (or suggestion) the focus left for the results: Back from them goes there
    var lastKey by remember { mutableStateOf(FIRST_KEY) }
    fun requester(name: String) = requesters.getOrPut(name) { FocusRequester() }
    fun place(name: String): Modifier = Modifier
        .focusRequester(requester(name))
        .onFocusChanged {
            if (!it.isFocused) return@onFocusChanged
            last = name
            if (!inResults(name)) lastKey = name
        }
    fun focusOn(name: String): Boolean = runCatching { requesters[name]?.requestFocus() == true }.getOrDefault(false)
    // Where the AI row's focus goes after Más ideas: the first title it added, else its last card
    fun aiAfterMore(row: AskRow): String? =
        (row.fresh?.takeIf { row.rounds > 0 } ?: row.cards.lastOrNull()?.title?.id)?.let { "ai:$it" }
    fun focusBack() {
        if (focusOn(last)) return
        // A place gone with its row (Más ideas once it has no more to ask): the AI row's card it leads to
        if (last.startsWith("ai:")) {
            val card = ai?.row?.let(::aiAfterMore)
            if (card != null && focusOn(card)) return
        }
        if (!focusOn(lastKey)) focusOn(FIRST_KEY)
    }
    // Read in a snapshot, never in the body: [last] changes with every press, and read here each composed all of Buscar again
    val resultsFocus by rememberUpdatedState(onResultsFocus)
    LaunchedEffect(Unit) { snapshotFlow { last }.collect { resultsFocus(inResults(it)) } }
    // After Más ideas brought titles, the focus goes from it to the first of them
    LaunchedEffect(ai?.row) {
        val row = ai?.row ?: return@LaunchedEffect
        if (last != "ai:more" || row.rounds == 0 || row.fresh == null) return@LaunchedEffect
        awaitFrame()
        aiAfterMore(row)?.let(::focusOn)
    }
    // ¿Qué vemos?'s listening: nothing said (cancelled, or silence) takes Buscar away again, the focus back on Inicio's pill
    var asking by remember { mutableStateOf(false) }
    // Nocte's own listening (VoiceInput.kt): the words in the field as they come; Google's window only where it cannot
    val ear = rememberEar(onHeard = { heard ->
        asking = false
        onSpoken(heard)
    }, onNothing = {
        val fromAsk = asking
        asking = false
        if (fromAsk) onBack()
    })
    val voice = remember(ear) { ear.fieldVoice() }

    /** Voz: Nocte listening, asking [prompt] where one is asked; false when the TV has no recogniser. */
    fun hear(prompt: String? = null): Boolean = ear.listen(prompt)

    /** A key typed while Nocte listens: the typing wins, and the listening ends without a word. */
    fun quiet() {
        if (!ear.on) return
        asking = false
        ear.cancel(tell = false)
    }

    // Opened from ¿Qué vemos?: listening once Buscar is drawn; with no recogniser the keys stay, for the request typed
    LaunchedEffect(Unit) {
        if (!listen) return@LaunchedEffect
        awaitFrame()
        asking = hear(context.getString(R.string.ask_prompt))
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        focusBack()
    }
    var wasCovered by remember { mutableStateOf(false) }
    LaunchedEffect(covered) {
        if (covered) {
            wasCovered = true
            return@LaunchedEffect
        }
        if (!wasCovered) return@LaunchedEffect
        wasCovered = false
        awaitFrame()
        focusBack()
    }
    // A suggestion taken goes away with what it was: the focus it had comes back to the keys. A card's menu holds the
    // focus while it shows, and gives it back to its card itself
    val menuShown = menus.shown != null
    var holding by remember { mutableStateOf(false) }
    // Not while the status corner holds it: it gives it back to the piece it came from
    val away = focusAway()
    LaunchedEffect(holding, covered, menuShown, away) {
        if (holding || covered || menuShown || away) return@LaunchedEffect
        awaitFrame()
        if (!holding && menus.shown == null) focusBack()
    }
    // What is typed so far, the letters of this same frame too: a keyboard sends several before the page composes again
    val letters = remember { arrayOf(query) }
    SideEffect { letters[0] = query }
    fun write(text: String) {
        quiet()
        letters[0] = text.take(60)
        onQuery(letters[0])
    }
    fun type(text: String) = write(letters[0] + text)
    fun erase() = write(letters[0].dropLast(1))
    fun clear() = write("")

    /** OK held on a title's card: its menu, as on Inicio; the focus back on the card as it closes. */
    fun menuOf(title: Title) {
        val actions = CardActions(open = onOpen, play = onPlay ?: { _, _ -> onOpen(title) },
            outside = { mark, name -> onElsewhere(Title(elsewhereId(mark.ref), mark.ref.kind, name, elsewhere = mark)) })
        menus.title(context, title, MenuAt.ROW, actions, focusBack = { focusBack() })
    }

    // Each row of results keeps its focus and its list by its name across the words typed, so a result already shown stays
    // where it is as the next letter's come, and the new ones fade in where they stand
    val rows = remember { HashMap<String, RowFocus>() }
    val lists = remember { HashMap<String, LazyListState>() }
    fun rowOf(name: String) = rows.getOrPut(name) { RowFocus() }
    fun listFor(name: String) = lists.getOrPut(name) { LazyListState() }

    // What Gemini picked for a request (Para lo que pides), then what Jellyfin has and what the household's services have
    // ("1 en tus servicios"), then the rest a row each, in Find.order's order; with nothing typed, this week's Top 10. The
    // column moves only as the focus goes to another row: that row's heading to the column's top, in one glide ([Landing]);
    // a row that comes or goes above the focused one never moves it ([ResultsColumn]). New words start at the column's top;
    // what comes late for the same words never takes it there
    val blank = query.isBlank()
    val typed = query.trim()
    val resultsKey: String? = if (blank) null else typed
    val landing = rememberLanding(resultsKey)
    val places = remember(resultsKey) { ColumnPlaces() }
    fun land(block: String) {
        if (places.anchor == block) return
        val at = places.tops[block] ?: return
        val from = at - places.offset
        places.anchor = block
        landing.land(from.toFloat())
    }

    /** Back from the results: every row to its first title, the column to its first row, the focus to the keys. */
    fun toKeys(): Boolean {
        rows.forEach { (name, row) ->
            row.moved(0)
            lists[name]?.let { state -> scope.launch { if (Motion.less) state.scrollToItem(0) else state.animateScrollToItem(0) } }
        }
        places.first?.let(::land)
        return focusOn(lastKey) || focusOn(FIRST_KEY)
    }

    val extra = outside?.takeIf { results != null && it.query == results.query }
    // Jellyfin's films and series in one row, those that answer best first, then the services'
    val titles = remember(results) { results?.let { found -> Find.blend(found.movies, found.series, found.query) { it.name } }.orEmpty() }
    val others = remember(extra) {
        extra?.let { heard ->
            val (films, series) = heard.titles.partition { it.found.ref.kind == Kind.MOVIE }
            Find.blend(films, series, heard.query) { it.found.name }
        }.orEmpty()
    }
    val listened = remember(music, here) { FoundMusic.row(music, here?.games.orEmpty()) }
    val order = Find.order(settings = here?.settingsFirst == true, apps = here?.appsFirst == true)
    /** Whether [row] shows yet: those under the titles wait for Jellyfin's first ones. */
    fun shows(row: Find.Row) = settled || order.indexOf(row) < order.indexOf(Find.Row.TITLES)
    fun found(row: Find.Row): List<Found> = when (row) {
        Find.Row.LIVE -> here?.live
        Find.Row.MUSIC -> listened
        Find.Row.APPS -> here?.apps
        Find.Row.SETTINGS -> here?.settings
        else -> null
    }.orEmpty().takeIf { shows(row) }.orEmpty()
    // What a column with no results says (Brisa's board 28), where they come; the focus stays on the keys, a Right from its
    // button
    val stands = Modifier.padding(start = PageGrid.GUTTER.dp)
    val blocks = buildList {
        if (blank) {
            when {
                top != null -> add(ResultBlock("top") { TopBlock(top, rowOf("top"), listFor("top"), ::place, onOpen, ::menuOf) })
                topHeard -> add(ResultBlock("start") {
                    NothingState(Icons.search, stringResource(R.string.search_start_title), stands,
                        stringResource(if (aiNote) R.string.search_start_ai else R.string.search_start))
                })
            }
        } else {
            ai?.let { shown ->
                add(ResultBlock("ai") {
                    AiBlock(shown, moreAsking, aiNote, rowOf("ai"), listFor("ai"), ::place, onOpen, onElsewhere, onMore, ::menuOf)
                })
            }
            for (row in order) when (row) {
                Find.Row.ASK -> Unit
                Find.Row.TITLES -> if (titles.isNotEmpty() || others.isNotEmpty()) add(ResultBlock("titles") {
                    TitlesBlock(stringResource(R.string.find_titles), when {
                        others.isEmpty() -> stringResource(R.string.in_nocte, titles.size)
                        titles.isEmpty() -> stringResource(R.string.in_services, others.size)
                        else -> stringResource(R.string.in_nocte_and_services, titles.size, others.size)
                    }, titles, others, extra?.logos.orEmpty(), rowOf("titles"), listFor("titles"), ::place, onOpen, onOutside, ::menuOf)
                })
                Find.Row.PEOPLE -> results?.people?.takeIf { it.isNotEmpty() && shows(row) }?.let { people ->
                    add(ResultBlock("people") { PeopleBlock(people, rowOf("people"), listFor("people"), ::place, onPerson) })
                }
                else -> found(row).takeIf { it.isNotEmpty() }?.let { plates ->
                    add(ResultBlock(row.name) {
                        FoundBlock(row, plates, rowOf(row.name), listFor(row.name), ::place, onFound) { onFoundHeld(it, ::focusBack) }
                    })
                }
            }
            if (failed && results == null && ai == null) add(ResultBlock("failed") {
                FailedState(stringResource(R.string.shelf_failed), onRetry, stands, place("state:retry"))
            })
            // Everything asked has answered, and nothing has it
            val answered = (!library || results?.query == typed) && !musicAsking && (here == null || here.typed == typed)
            if (isEmpty() && answered && aiPending != typed && (library || typed.length >= Find.LETTERS)) add(ResultBlock("none") {
                NothingState(Icons.search, stringResource(R.string.search_none, typed), stands, stringResource(R.string.search_none_line),
                    StateAction(stringResource(R.string.search_clear), Icons.erase) { clear() }, place("state:clear"))
            })
        }
    }
    places.first = blocks.firstOrNull()?.key
    val anchorAt = blocks.indexOfFirst { it.key == places.anchor }

    // Buscar the whole screen (the household, 13 December 2026: a sheet in the middle «se come espacio útil»), on the
    // kit's scaffold and the plain ground (Brisa: a grid, a list, a search or a guide shows no artwork behind it)
    Page(Modifier
        .drawWithContent { if (!covered) drawContent() }
        .onPreviewKeyEvent { event ->
            // Any key holds Buscar con IA's request back a while: the hand is still on the remote
            if (event.type == KeyEventType.KeyDown) onKey()
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val native = event.nativeKeyEvent
            when {
                // Back while Nocte listens ends the listening (¿Qué vemos?'s, Buscar with it); from the results it goes
                // back to the keys, and from the keys out of Buscar (a page of rows' Back, look.md rule 8)
                event.key == Key.Back -> {
                    if (ear.on) ear.cancel() else backOnRows(atStart = !inResults(last), toStart = ::toKeys, out = onBack)
                    true
                }
                // A keyboard's or the remote's keys type too
                event.key == Key.Backspace -> {
                    erase()
                    true
                }
                native.unicodeChar != 0 && !Character.isISOControl(native.unicodeChar) &&
                    event.key != Key.DirectionCenter && event.key != Key.Enter -> {
                    type(String(Character.toChars(native.unicodeChar)).lowercase(Locale.getDefault()))
                    true
                }
                else -> false
            }
        }
        .onFocusChanged { holding = it.hasFocus }
        .focusable(), canvas = { BrisaGround() }, shade = false) {

        // The field and its keys; a long request shows its end (the keys never move under the focus as it grows)
        SearchPad(query, stringResource(R.string.search_hint), voice, onType = ::type, onErase = ::erase, onClear = ::clear,
            onVoice = { if (ear.on) ear.stop() else hear() }, modifier = Modifier.offset(GUTTER.dp, FIELD_TOP.dp), spoken = spoken,
            key = ::place)

        // Sugerencias: what the rows found, to take whole, each with its kind's icon; one of each kind before a second. A new
        // one fades in where it stands, those already there stay
        val groups = if (blank) emptyList() else order.map { row ->
            when (row) {
                Find.Row.TITLES -> (titles.map { it.name } + others.map { it.found.name }).map { Find.Suggested(it, Icons.search) }
                Find.Row.PEOPLE -> results?.people.orEmpty().take(1).filter { shows(row) }.map { Find.Suggested(it.name, Icons.users) }
                else -> found(row).map { Find.Suggested(it.name, it.icon) }
            }
        }
        val inKeys = remember { Steady<Find.Suggested<ImageVector>>() }
        val suggestions = inKeys.of(Find.suggestions(groups, typed, SUGGESTIONS)) { it.text }.take(SUGGESTIONS)
        if (suggestions.isNotEmpty()) {
            Column(Modifier.offset(GUTTER.dp, SUGGESTIONS_TOP.dp).width(SearchPad.WIDTH.dp).onFocusChanged { inKeys.held = it.hasFocus }) {
                RowHeading(stringResource(R.string.search_suggestions), Modifier.appear())
                Column(verticalArrangement = Arrangement.spacedBy(SUGGESTIONS_GAP.dp)) {
                    suggestions.forEachIndexed { index, (text, icon) ->
                        key(text) {
                            Suggestion(text, icon, place("sug:$index").appear()) { onQuery(text) }
                        }
                    }
                }
            }
        }

        // Before the first results: the page's wait (Para lo que pides has its own)
        PageLoading((searching && results == null || musicAsking) && ai == null && blocks.isEmpty())
        // Up and Down go from row to row of the results, never to the rows at their left: with posters of 288 x 432,
        // Sugerencias lay nearer to a card's foot than the next row's heading. Down at the last row stays
        // Its rows fade before the keys
        CompositionLocalProvider(LocalRowEdge provides RESULTS_X) { ResultsColumn(places, landing, Modifier
            .offset(COLUMN_X.dp, RESULTS_TOP.dp)
            .size((PageGrid.W - COLUMN_X).dp, RESULTS_H.dp)
            .heldWaits { landing.shift }
            .graphicsLayer {
                alpha = landing.fade.value
                compositingStrategy = pageFade
            }
            .focusProperties { onExit = { if (requestedFocusDirection == FocusDirection.Down) cancelFocusChange() } }
            .focusGroup()) {
            blocks.forEachIndexed { index, block ->
                key(block.key) { Block(block.key, above = index < anchorAt, ::land, block.body) }
            }
        } }
    }
}

/** What a row shows, which never moves while it holds the focus ([held]): what comes late goes after what was there. */
private class Steady<T> {
    private var shown = emptyList<T>()
    var held = false
    fun of(next: List<T>, key: (T) -> Any): List<T> = (if (held) Find.steady(shown, next, key) else next).also { shown = it }
}

/** One of the results' rows by its name ([ResultsColumn] keeps the focused one in its place by it), and what it draws. */
private class ResultBlock(val key: String, val body: @Composable () -> Unit)

/** Where the results' column's rows lay in its last layout and how far up it was drawn; the row it keeps in its place. */
private class ColumnPlaces {
    val tops = HashMap<String, Int>()
    var offset = 0
    /** The row the focus is in, or was in last (the column stays as the focus goes back to the keys). */
    var anchor by mutableStateOf<String?>(null)
    /** The column's first row, as last composed: Back from the results brings it back to the top. */
    var first: String? = null
}

/**
 * The results' column: its rows one under another, drawn from where the row the focus is in lies ([ColumnPlaces.anchor])
 * and [landing]'s shift below the column's top, in the same pass as the rows are laid out, so a row that comes or goes
 * above the focused one (Para lo que pides' places, a row of the household's services) never moves it on the screen. It shows
 * from a focused card's light on ([RESULTS_LIGHT]): a card going out before it never reaches the keys.
 */
@Composable
private fun ResultsColumn(places: ColumnPlaces, landing: Landing, modifier: Modifier, content: @Composable () -> Unit) {
    val shown = Modifier.drawWithContent {
        clipRect(left = (PageGrid.GUTTER - RESULTS_LIGHT).dp.toPx()) { this@drawWithContent.drawContent() }
    }
    Layout(content, modifier.then(shown)) { measurables, constraints ->
        val loose = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        val placeables = measurables.map { it.measure(loose) }
        val keys = measurables.map { it.layoutId as? String }
        layout(constraints.maxWidth, constraints.maxHeight) {
            var y = 0
            val tops = IntArray(placeables.size) { i -> y.also { y += placeables[i].height } }
            places.tops.clear()
            keys.forEachIndexed { i, key -> if (key != null) places.tops[key] = tops[i] }
            val at = places.anchor?.let { places.tops[it] }
            val wanted = if (at != null) at - landing.shift.roundToInt() else places.offset
            // The last row may come up to the column's top too
            places.offset = wanted.coerceIn(0, tops.lastOrNull() ?: 0)
            placeables.forEachIndexed { i, placeable -> placeable.place(0, tops[i] - places.offset) }
        }
    }
}

/**
 * One of the results' rows, [ROWS_GAP] over the next: it fades in where it stands as it first comes; [above] the one the
 * focus is in, it fades away as it goes up out of the column (as Inicio's shelves above the focused one).
 */
@Composable
private fun Block(key: String, above: Boolean, onFocused: (String) -> Unit, content: @Composable () -> Unit) {
    val shown by animateFloatAsState(if (above) 0f else 1f, Motion.fade(), label = "row")
    Box(Modifier
        .layoutId(key)
        .fillMaxWidth()
        .appear()
        .graphicsLayer {
            alpha = shown
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }
        .onFocusChanged { if (it.hasFocus) onFocused(key) }
        .padding(bottom = ROWS_GAP.dp)) {
        content()
    }
}

/**
 * A row of the results: the kit's shelf ([Shelf]) of [shape]'s cards, its [note] by its name and where the focus stands among
 * its [count] while it holds it («2 de 5»); the focused card comes to the row's start as on every page ([rememberRowPivot]).
 * New words' [first] result shows first: the list would keep in view the result it had first, now after a better one.
 * [pad]: what the cards' own boxes hold round their pictures ([pictureAlone]).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ResultRow(name: String, shape: CardShape, focus: RowFocus, state: LazyListState, count: Int, first: Any?,
                      note: String? = null, spark: Boolean = false, pad: Int = 0, content: LazyListScope.() -> Unit) {
    var focused by remember { mutableStateOf(false) }
    remember(first) {
        if (focus.atHome) state.requestScrollToItem(0)
        first
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides rememberRowPivot((PageGrid.GUTTER - pad).dp)) {
        Shelf(name, shape, Modifier.onFocusChanged { focused = it.hasFocus }, state, focus.row(list = state), note,
            at = { focus.current.takeIf { focused } }, of = count, spark = spark, gap = CARDS_GAP, content = content)
    }
}

/** A ranked poster's box laid out as its picture alone, its ring's room ([Cinema.PAD]) outside: as far apart as any two cards. */
private fun Modifier.pictureAlone(): Modifier = layout { measurable, _ ->
    val placeable = measurable.measure(Constraints())
    val pad = Cinema.PAD.dp.roundToPx()
    layout(placeable.width - 2 * pad, placeable.height - 2 * pad) { placeable.place(-pad, -pad) }
}

/** A result that comes or goes with the words: in or out in a fade where it stands, those already there gliding aside. */
private fun LazyItemScope.arriving(): Modifier =
    Modifier.animateItem(fadeInSpec = Motion.fade(), placementSpec = Motion.glide(), fadeOutSpec = Motion.fade())

/** A suggestion: the kit's row ([ListRow]), its icon in the accent with the focus, on one line as wide as the keys; [inset], a card of a panel's. */
@Composable
internal fun Suggestion(text: String, icon: ImageVector, modifier: Modifier, inset: Boolean = false, onClick: () -> Unit) {
    val lit = rememberFocusGlide()
    ListRow(text, onClick, modifier, onFocused = { lit.focus(it) }, inset = inset,
        leading = { Icon(icon, { lerp(Brisa.look.body, Brisa.accent, lit.value) }, SUGGESTION_ICON.dp) })
}

/** A poster's corner, as Inicio's: a service's logo on its title, else the tick of a title watched (Seen). */
@Composable
private fun BoxScope.Corner(title: Title) {
    val mark = title.elsewhere
    when {
        mark != null -> CardServiceMark(mark.logo, mark.serviceName)
        Seen.of(title) -> Spacer(Modifier.matchParentSize().drawBehind { seenMark() })
    }
}

/**
 * This week's Top 10 with nothing typed ([SearchTop]): Inicio's row, its heading and note over its posters, each with its
 * place ([RankedTitleCard], Inicio's). A letter typed takes it away for the results.
 */
@Composable
private fun TopBlock(top: SearchTop, focus: RowFocus, state: LazyListState, place: (String) -> Modifier, onOpen: (Title) -> Unit,
                     onHeld: (Title) -> Unit) {
    val count = top.titles.size
    ResultRow(stringResource(R.string.row_top10), CardShape.POSTER, focus, state, count, top.titles.firstOrNull()?.id,
        note = stringResource(R.string.row_top10_note), pad = Cinema.PAD) {
        itemsIndexed(top.titles, key = { _, title -> "top:${title.id}" }) { index, title ->
            RankedTitleCard(index + 1, title, arriving().leavingFade(state, index, CARD_GAP.dp).pictureAlone()
                .then(place("top:${title.id}")).then(focus.card(index, count)), onLongClick = { onHeld(title) }) { onOpen(title) }
        }
    }
}

/**
 * What is no title nor person, a row of a kind: «Sigue donde estabas»'s plates ([FoundPlate]), OK doing what each is for. What
 * comes late never moves the focused one.
 */
@Composable
private fun FoundBlock(row: Find.Row, plates: List<Found>, focus: RowFocus, state: LazyListState, place: (String) -> Modifier,
                       onOpen: (Found) -> Unit, onHeld: (Found) -> Unit) {
    val context = LocalContext.current
    val steady = remember { Steady<Found>() }
    val shown = steady.of(plates) { it.key }
    Box(Modifier.onFocusChanged { steady.held = it.hasFocus }) {
        ResultRow(stringResource(when (row) {
            Find.Row.LIVE -> R.string.find_live
            Find.Row.MUSIC -> R.string.find_music
            Find.Row.APPS -> R.string.find_apps
            else -> R.string.find_settings
        }), CardShape.PLATE, focus, state, shown.size, shown.firstOrNull()?.key,
            note = if (row == Find.Row.SETTINGS) stringResource(R.string.find_settings_note) else null, pad = Cinema.PAD) {
            itemsIndexed(shown, key = { _, found -> found.key }) { index, found ->
                FoundPlate(found, arriving().leavingFade(state, index, CardShape.PLATE.gap.dp).pictureAlone()
                    .then(place(found.key)).then(focus.card(index, shown.size))
                    .onFocusChanged { if (it.hasFocus && found is Found.App) AppCatalog.near(context, found.app.packageName) }, onLongClick = { onHeld(found) }) { onOpen(found) }
            }
        }
    }
}

/**
 * Películas y series: Jellyfin's titles first, the one poster card with its name and its year under it, then the household's
 * services' («2017 · Filmin», TMDb's poster with the service's logo in its corner). OK held on any of them, its menu.
 */
@Composable
private fun TitlesBlock(name: String, note: String, titles: List<Title>, others: List<OnServiceTitle>, logos: Map<Int, String>,
                        focus: RowFocus, state: LazyListState, place: (String) -> Modifier, onOpen: (Title) -> Unit,
                        onOutside: (OnServiceTitle) -> Unit, onHeld: (Title) -> Unit) {
    val count = titles.size + others.size
    ResultRow(name, CardShape.POSTER, focus, state, count, titles.firstOrNull()?.id ?: others.firstOrNull()?.let(::outKey), note) {
        itemsIndexed(titles, key = { _, title -> title.id }) { index, title ->
            PosterCard(title.name, title.seasons?.takeIf { title.kind == Kind.SERIES }?.let { pluralSeasons(it) } ?: title.year?.toString(), onClick = { onOpen(title) },
                modifier = arriving().leavingFade(state, index, CARD_GAP.dp),
                card = place("title:${title.id}").then(focus.card(index, count)), onLongClick = { onHeld(title) }) {
                Picture(title.art, Server.POSTER_W, Server.POSTER_H, Modifier.matchParentSize(), coverOf(title))
                Corner(title)
            }
        }
        itemsIndexed(others, key = { _, on -> outKey(on) }) { at, on ->
            val index = titles.size + at
            PosterCard(on.found.name, listOfNotNull(on.found.year?.toString(), on.service.name).joinToString(" · "),
                onClick = { onOutside(on) }, modifier = arriving().leavingFade(state, index, CARD_GAP.dp),
                card = place(outKey(on)).then(focus.card(index, count)), onLongClick = { onHeld(serviceTitle(on, logos)) }) {
                Picture(on.found.poster?.let { path -> Tmdb.picture(path, 342) }, Server.POSTER_W, Server.POSTER_H,
                    Modifier.matchParentSize(), coverOf(on.found.name, on.found.ref.kind, on.found.year,
                        "tmdb:${on.found.ref.kind}:${on.found.ref.id}"))
                CardServiceMark(Services.logoOf(on.service, logos), on.service.name)
            }
        }
    }
}

/** A service's title's place among the results, by its TMDb id. */
private fun outKey(on: OnServiceTitle) = "out:${on.found.ref.kind}:${on.found.ref.id}"

/**
 * A title on a service of the household's as a card's menu takes it (someone's page's, Mi lista's): TMDb's poster, and
 * where it is, so Mi lista keeps it as Mi lista para todo does.
 */
private fun serviceTitle(on: OnServiceTitle, logos: Map<Int, String>) = Title(
    id = elsewhereId(on.found.ref), kind = on.found.ref.kind, name = on.found.name, year = on.found.year,
    art = on.found.poster?.let { Tmdb.picture(it, 342) },
    elsewhere = ElsewhereMark(on.found.ref, on.service.key, on.service.name, Services.logoOf(on.service, logos)))

/** Personas: the kit's round faces ([CastFace]), each name under its photo in two lines at most. */
@Composable
private fun PeopleBlock(people: List<Person>, focus: RowFocus, state: LazyListState, place: (String) -> Modifier,
                        onPerson: (Person) -> Unit) {
    ResultRow(stringResource(R.string.search_people), CardShape.PERSON, focus, state, people.size, people.firstOrNull()?.id) {
        itemsIndexed(people, key = { _, person -> person.id }) { index, person ->
            CastFace(person.name, null, person.photo, Server.PHOTO, onClick = { onPerson(person) },
                modifier = arriving().leavingFade(state, index, CardShape.PERSON.gap.dp),
                card = place("person:${person.id}").then(focus.card(index, people.size)))
        }
    }
}

/**
 * Para lo que pides: the spark and the row's heading with its count, then Gemini's picks as every poster card, their names
 * under them and Gemini's reason, the library's first and the household's services' after them, and Más ideas last; while
 * Gemini answers, the cards' places, at rest and empty, the loading mark over them, the picks fading in where they stood.
 * Under the row, what goes to Gemini ([note]).
 */
@Composable
private fun AiBlock(ai: AiRow, moreAsking: Boolean, note: Boolean, focus: RowFocus, state: LazyListState, place: (String) -> Modifier,
                    onOpen: (Title) -> Unit, onElsewhere: (Title) -> Unit, onMore: (AskRow) -> Unit, onHeld: (Title) -> Unit) {
    val row = ai.row
    val count = row?.let { it.cards.size + if (it.more) 1 else 0 } ?: 0
    Column {
        Box {
            ResultRow(stringResource(R.string.search_ai_title), CardShape.POSTER, focus, state, count, row?.cards?.firstOrNull()?.title?.id,
                note = row?.let {
                    if (it.services.isEmpty()) stringResource(R.string.in_nocte, it.library.size)
                    else stringResource(R.string.in_nocte_and_services, it.library.size, it.services.size)
                }, spark = true) {
                if (row == null) {
                    items(AI_PLACES, key = { "ai:place:$it" }) {
                        Box(arriving().height(AI_CARD_H.dp)) {
                            Spacer(Modifier.size(CardShape.POSTER.w.dp, CardShape.POSTER.h.dp).picture(CardShape.POSTER.radius.dp))
                        }
                    }
                } else {
                    itemsIndexed(row.cards, key = { _, card -> "ai:${card.title.id}" }) { index, card ->
                        PickCard(card.title.name, null, card.reason, arriving().leavingFade(state, index, CARD_GAP.dp),
                            place("ai:${card.title.id}").then(focus.card(index, count)), onLongClick = { onHeld(card.title) },
                            onClick = { if (card.title.elsewhere != null) onElsewhere(card.title) else onOpen(card.title) }) {
                            Picture(card.title.art, Server.POSTER_W, Server.POSTER_H, Modifier.matchParentSize(), coverOf(card.title))
                            Corner(card.title)
                        }
                    }
                    if (row.more) item(key = "ai:more") {
                        MoreIdeas(row.few, moreAsking, place("ai:more").then(focus.card(row.cards.size, count)),
                            arriving().leavingFade(state, row.cards.size, CARD_GAP.dp)) { onMore(row) }
                    }
                }
            }
            // Gemini takes seconds: the loading mark over the whole places, gone with them as the picks take them
            LoadingMark(row == null, Modifier.offset(y = CARDS_TOP.dp).fillMaxWidth().height(CardShape.POSTER.h.dp))
        }
        if (note) {
            BasicText(stringResource(R.string.search_ai_note), style = Type.note, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = PageGrid.GUTTER.dp, end = PageGrid.RIGHT.dp, top = Space.S8.dp))
        }
    }
}

/**
 * One of Gemini's picks, and Más ideas: every poster card ([ShelfCard]: its [art], its [name] under it, a [line] where it has
 * one), and under its words why it is there ([reason]), in as many lines as are left of [AI_REASON_LINES]. Its words step down
 * with the focused picture's foot as every card's do.
 */
@Composable
private fun PickCard(name: String, line: String?, reason: String, modifier: Modifier, card: Modifier, onLongClick: (() -> Unit)?,
                     onClick: () -> Unit, art: @Composable BoxScope.() -> Unit) {
    val shape = CardShape.POSTER
    val lit = rememberFocusGlide()
    Column(modifier.onTopWhileFocused(lit).onFocusChanged { if (it.hasFocus != lit.focused) lit.focus(it.hasFocus) }
        .size(shape.w.dp, AI_CARD_H.dp)) {
        LiftCard(shape, onClick = onClick, modifier = card, onLongClick = onLongClick, art = {}, overlay = art)
        Column(Modifier.zIndex(2f).graphicsLayer {
            translationY = footDrop(lit.value, shape.w, shape.h, shape.side).dp.toPx()
        }.padding(top = CARD_WORDS_GAP.dp)) {
            CardWords(name, line, { lit.value })
            BasicText(reason, style = Type.cardLine, maxLines = if (line == null) AI_REASON_LINES else AI_REASON_LINES - 1,
                overflow = TextOverflow.Ellipsis, color = { lerp(Brisa.look.meta, Brisa.look.body, lit.value) })
        }
    }
}

/**
 * Más ideas, the row's last card ([PickCard]): the spark on the kit's tile ([StateTile]) where a poster would be, the loading
 * mark in its place while it asks; OK asks the same again without the titles on show, as its words say.
 */
@Composable
private fun MoreIdeas(few: Boolean, asking: Boolean, card: Modifier, modifier: Modifier, onClick: () -> Unit) {
    PickCard(stringResource(R.string.search_ai_more), stringResource(when {
        asking -> R.string.search_ai_more_asking
        few -> R.string.search_ai_more_few
        else -> R.string.search_ai_more_note
    }), stringResource(R.string.search_ai_more_reason), modifier, card, onLongClick = null, onClick = onClick) {
        val waiting = rememberLoadingShown(asking)
        StateTile(Icons.spark, Modifier.align(Alignment.Center).graphicsLayer {
            alpha = 1f - waiting.value
            compositingStrategy = pageFade
        })
        LoadingMark(asking, Modifier.matchParentSize())
    }
}
