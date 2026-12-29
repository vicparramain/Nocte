package com.nocte.tv.ui

import com.nocte.tv.ui.look.RowPivot
import com.nocte.tv.ui.look.rememberRowPivot
import com.nocte.tv.ui.look.shelfCardHeight
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Scale
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.NocteApp
import com.nocte.tv.daily.DailyKeeper
import com.nocte.tv.jellyfin.Coming
import com.nocte.tv.jellyfin.Episode
import com.nocte.tv.jellyfin.Ficha
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.Person
import com.nocte.tv.jellyfin.Roles
import com.nocte.tv.jellyfin.Saga
import com.nocte.tv.jellyfin.Season
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.jellyfin.spokenRating
import com.nocte.tv.live.Reminders
import com.nocte.tv.live.episodeId
import com.nocte.tv.marathon.PlanReads
import com.nocte.tv.marathon.ServerPlanReads
import com.nocte.tv.player.CatchUpScreen
import com.nocte.tv.services.Ratings
import com.nocte.tv.trailer.LocalTrailers
import com.nocte.tv.trailer.TrailerAsk
import com.nocte.tv.trailer.TrailerKeeper
import com.nocte.tv.trailer.TrailerRef
import com.nocte.tv.trailer.pageTrailers
import com.nocte.tv.ui.look.ActionPill
import com.nocte.tv.ui.look.Appear
import com.nocte.tv.ui.look.BUMP_ROOM
import com.nocte.tv.ui.look.Badge
import com.nocte.tv.ui.look.BegunBar
import com.nocte.tv.ui.look.ButtonGroup
import com.nocte.tv.ui.look.CAPTION_ROOM
import com.nocte.tv.ui.look.CAST_FACE_H
import com.nocte.tv.ui.look.Caps
import com.nocte.tv.ui.look.CardPage
import com.nocte.tv.ui.look.CardShape
import com.nocte.tv.ui.look.CastFace
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.CreditPill
import com.nocte.tv.ui.look.DetailsPage
import com.nocte.tv.ui.look.DockCaption
import com.nocte.tv.ui.look.EmptyState
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.GroupButton
import com.nocte.tv.ui.look.Hairline
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LightRow
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.NotedActionPill
import com.nocte.tv.ui.look.PEEK_LEAST
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageEyebrow
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PagePart
import com.nocte.tv.ui.look.PosterCard
import com.nocte.tv.ui.look.ROW_HEADING_H
import com.nocte.tv.ui.look.RatingStar
import com.nocte.tv.ui.look.RowHeading
import com.nocte.tv.ui.look.SELECT_H
import com.nocte.tv.ui.look.SelectChip
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.WideTile
import com.nocte.tv.ui.look.appendRating
import com.nocte.tv.ui.look.fadingEdges
import com.nocte.tv.ui.look.glideTo
import com.nocte.tv.ui.look.peekUnder
import com.nocte.tv.ui.look.reachPast
import com.nocte.tv.ui.look.rememberKeepRoom
import com.nocte.tv.ui.look.rememberPageShade
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

// A title's page the whole screen (DetailsPage; Vesper Home's details card until 13 December 2026), in board pixels
/** The plot's lines: Inicio's spotlight's words' width (Home.TEXT_W), read in one sweep from the sofa, within the shade. */
private const val INFO_W = DetailsPage.WORDS_END - DetailsPage.PAD_X
/** Under the actions' strip: a focused action's note (Seguir con's episode, Ponme al día's promise, PillNote). */
private const val NOTE_ROOM = Space.S48
/**
 * The divider's margin over it, under the actions: clear of an action's note, which shows under it with the focus
 * (ActionStrip: Ponme al día's reach, the next episode's), so Reparto follows the actions at once whatever the plot's
 * length (the household, 13 December 2026: «mucho espacio muerto hasta que sale el reparto», when the rows sat at the
 * screen's foot).
 */
private const val DIVIDER_TOP = NOTE_ROOM + Space.S4
/** From the divider to the part under it (Episodios' chips, Reparto's heading). */
private const val DIVIDER_UNDER = Space.S16
/** The loading mark's room under the divider while Jellyfin has not answered: about a row's, so little moves as it comes. */
private const val UNDER_WAIT = 232
/** How far into the page's top margin the page may move with nothing of the head going: a part cut that little at the foot. */
private const val MARGIN_MOVE = DetailsPage.PAD_TOP - Space.S16
/** A row's cards run between the gutters, the same on both sides: the loading mark centres in that width. */
internal const val ROW_SPAN = PageGrid.W - 2 * GUTTER
/**
 * A row of wide tiles on the page: its focused tile's frame where the page's words begin, the tiles before it cut by the
 * screen's edge, never in the air short of it (look.md, rule 4).
 */
private const val ROW_START = DetailsPage.PAD_X
/**
 * How far under the head (its foot's margin included) its first part begins (CardPage), about as far from Reparto's
 * last line as Más como esta from the part before it; and the gap before Más como esta after it, past the page's top
 * margin, so the part before it is gone whole above the screen's edge when Más como esta lands at the page's top.
 */
private const val UNDER_TOP = Space.S12
private const val PART_GAP = DetailsPage.PAD_TOP + Space.S4
/** The title's logo at most: between the spotlight's at rest and compact (Home.LOGO_W, LOGO_H), the page's words under it. */
private const val LOGO_W = 800
private const val LOGO_H = 150

/**
 * A title's page, over Inicio: the whole screen over the title's artwork (Vesper Home's details card until 13 December
 * 2026). The artwork changes from the screen's under it at once; the page comes in once Jellyfin has answered (or after
 * [OPEN_WAIT_MS] with what the card that opened it knew: artwork, logo, facts, plot, the first button), the rest coming as
 * Jellyfin answers: the director, under the pills a series' seasons and episodes or a film's Reparto, and under the page's
 * first view a series' Reparto or a film's saga, then Más como esta. [refresh] loads it again (after the player).
 */
@Composable
fun FichaScreen(start: Title, refresh: Int, onPlay: (UUID, Int) -> Unit, onOpen: (Title) -> Unit,
                onPerson: (Person, Title) -> Unit, onPlace: (Place) -> Boolean, onHome: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    var ficha by remember(start.id) { mutableStateOf<Ficha?>(null) }
    // Jellyfin is asked for the page: until its first answer the loading mark shows where the rest will come
    var asking by remember(start.id) { mutableStateOf(false) }
    // Jellyfin did not answer for a title of its own: a sentence where the rows would be, never a blank
    var failed by remember(start.id) { mutableStateOf(false) }
    val marks = rememberPageMarks(start.id, start.kind == Kind.SERIES, ficha, elsewhere = start.elsewhere != null)
    // Read again after the player, after a series' or a season's watched mark (PageMarks.changed), and once a card's
    // menu marked one of its titles (an episode, a film of its saga: Marked.landed)
    val landed = Marked.landed
    LaunchedEffect(start.id, refresh, marks.changed, landed) {
        val server = NocteApp.of(context).server() ?: return@LaunchedEffect
        val started = SystemClock.uptimeMillis()
        asking = true
        runCatching { withContext(Dispatchers.IO) { server.ficha(start.id) } }
            .onSuccess {
                ficha = it
                failed = false
                Out.i("ficha: ${it.title.kind}, ${it.cast.size} people, ${it.similar.size} like it, " +
                    "${it.saga?.titles?.size ?: 0} in its saga, ${it.seasons.size} seasons in ${SystemClock.uptimeMillis() - started} ms")
            }
            .onFailure {
                if (it is CancellationException) return@onFailure
                Out.failure("ficha: Jellyfin failed", it)
                // A service's title has no item in Jellyfin: its page ends at its pills
                failed = start.elsewhere == null
            }
        // A newer read took over when this one was cancelled: it says when it is done
        if (isActive) asking = false
    }
    // Plan de maratón's reads: Jellyfin's episodes, and what comes next from Próximamente's list or TMDb
    val planReads = remember { ServerPlanReads(context) }
    FichaContent(start, ficha, marks, onPlay, onOpen, onPerson, onPlace, onHome, onBack, loading = asking && ficha == null,
        failed = failed && ficha == null, planReads = planReads)
}

/** Where on the page the focus is: the page's head (its pills, plot, director), one of its rows, or what lies under it. */
private enum class Part { HEAD, CAST, SIMILAR, SEASONS, EPISODES, SAGA }

/**
 * The page's own actions ([ActionStrip]), told apart as the focus goes back to one, and the keys of the group's buttons
 * (each keeps its focus and its light as others come round it).
 */
private enum class Action { PLAY, CATCH_UP, MY_LIST, RESTART, SEEN, RATE, VERSIONS, MARATHON, REMIND, TRAILER }

/** The page's first action, playing (Reproducir, Reanudar, Seguir con): its words, its [note] under it, what OK does. */
private class PlayAction(val label: String, val note: String?, val onClick: () -> Unit)

/** A series' seasons and episodes: the row under its pills. */
private val EPISODE_PARTS = setOf(Part.SEASONS, Part.EPISODES)

/**
 * How long a page waits for Jellyfin's answer before it shows with what its card knew: its words and rows come in one move
 * rather than piece by piece (the household, 13 December 2026: the page's things came in «raros y erráticos»), the screen
 * dimming at once under it. Someone's page waits as long.
 */
internal const val OPEN_WAIT_MS = 450L

/**
 * Where the page's focus was, to give it back as the page shows again (the player closed, a page over it went back): its
 * first button, the director's pill, a row's card, the season chips or the season's episodes.
 */
@Stable
private class PageFocus {
    /** The page's first action, playing: the page's first focus. */
    val button = FocusRequester()
    var part by mutableStateOf(Part.HEAD)
    /** The season chips and the shown season's episodes, set as the series' part composes them. */
    var tabs: RowFocus? = null
    var episodes: RowFocus? = null
    val cast = RowFocus()
    val saga = RowFocus()
    val similar = RowFocus()
    /** The strip's other actions' buttons, each its own, for the focus to go back to one as what it opened closes. */
    private val actions = HashMap<Action, FocusRequester>()
    /** [action]'s button on the strip: playing's is the page's first ([button]). */
    fun on(action: Action): FocusRequester = if (action == Action.PLAY) button else actions.getOrPut(action) { FocusRequester() }
    /** Whether the focus goes back to Ver tráiler as the trailer over the page closes. */
    var trailerBack = false
    /** The director's pill, and whether the focus goes back to it as their page closes. */
    val credit = FocusRequester()
    var creditBack = false
    /** The plot, when it is cut and takes the focus (Leer más): its text over the page gives the focus back to it. */
    val plot = FocusRequester()
}

/**
 * The page; [loading] while Jellyfin's first answer for it has not come (the loading mark where the rest will), [failed]
 * once it did not come (a sentence there); a series' Plan de maratón with [planReads] (MarathonPage); Ponme al día as
 * [recaps] says (the shots'), else with a Gemini key.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FichaContent(start: Title, ficha: Ficha?, marks: PageMarks, onPlay: (UUID, Int) -> Unit, onOpen: (Title) -> Unit,
                         onPerson: (Person, Title) -> Unit, onPlace: (Place) -> Boolean, onHome: () -> Unit,
                         onBack: () -> Unit, episodes: Map<UUID, List<Episode>> = emptyMap(), loading: Boolean = false,
                         failed: Boolean = false, planReads: PlanReads? = null, recaps: Boolean? = null) {
    val look = LocalLook.current
    val density = LocalDensity.current
    val covered = LocalCovered.current
    val context = LocalContext.current
    val title = ficha?.title ?: start
    val series = title.kind == Kind.SERIES
    val focus = remember { PageFocus() }
    val scroll = rememberScrollState()

    /** The focus back on [action]'s button of the strip; false where the strip has it no more. */
    fun focusAction(action: Action): Boolean = runCatching { focus.on(action).requestFocus() }.getOrDefault(false)

    /** The focus back on [action]'s button, the page's first failing that. */
    fun backTo(action: Action) {
        if (!focusAction(action)) runCatching { focus.button.requestFocus() }
    }
    // The artwork on the screen as the page opens (the page's frost's, from under it): the title's fades in over it, never
    // over the bare ground, so the picture never goes dark between the two (the same picture, as from Inicio, stays)
    val frost = LocalFrost.current
    val startArt = remember(start.id) { frost?.art }
    // The page's shade, baked once a theme: the page draws nothing until it is there, never its artwork without it
    val shade = rememberPageShade(look)
    // The page shows once Jellyfin has answered for it, or after a moment with what its card knew ([OPEN_WAIT_MS]), or
    // once Jellyfin has failed
    var waited by remember(start.id) { mutableStateOf(false) }
    LaunchedEffect(start.id) {
        delay(OPEN_WAIT_MS)
        waited = true
    }
    val ready = ficha != null || waited || failed
    // The words have shown (DetailsPageFrame): what comes after them fades in where it stands ([PagePart])
    var wordsShown by remember(start.id) { mutableStateOf(false) }
    LaunchedEffect(ready) { if (ready) wordsShown = true }
    // Ponme al día over the page (PonmeAlDia), with a Gemini key: the page fades under it, its button keeps the focus to
    // come back to
    val recapsOn = recaps ?: remember { NocteApp.of(context).recaps.key() != null }
    var catchingUp by remember(start.id) { mutableStateOf(false) }
    val catchUpFirst = remember { FocusRequester() }
    // Leer más: the whole plot over the page (FullText), the plot keeping the focus to come back to
    var reading by remember(start.id) { mutableStateOf(false) }
    val readFirst = remember { FocusRequester() }
    var readBack by remember { mutableStateOf(false) }
    LaunchedEffect(readBack) {
        if (!readBack) return@LaunchedEffect
        awaitFrame()
        runCatching { focus.plot.requestFocus() }
        readBack = false
    }
    fun closeReading() {
        reading = false
        readBack = true
    }
    val recapShown by animateFloatAsState(if (catchingUp) 1f else 0f, Motion.fade(), label = "recap")
    var catchUpBack by remember { mutableStateOf(false) }
    LaunchedEffect(catchUpBack) {
        if (!catchUpBack) return@LaunchedEffect
        awaitFrame()
        backTo(Action.CATCH_UP)
        catchUpBack = false
    }
    fun closeCatchUp() {
        catchingUp = false
        catchUpBack = true
    }
    // Próximamente's line (Kodyfin's): a series the household follows says when its next episode comes, as the day's list holds it
    val coming by produceState<Coming?>(null, title.id, series) {
        value = if (!series) null else withContext(Dispatchers.IO) {
            DailyKeeper.upcoming(context)?.series?.firstOrNull { it.first == title.id }?.second
        }
    }
    // Plan de maratón (a series): its round calendar among the pills, its dialogs over the page
    val marathon = rememberMarathonPage(title, ficha, planReads)
    val resumable = title.progress != null && title.resumeSeconds > 0
    val onCatchUp: (() -> Unit)? = if (!recapsOn) null else if (series) {
        if (ficha?.seasons.orEmpty().any { it.watched > 0 } || ficha?.next?.progress != null) ({ catchingUp = true }) else null
    } else if (resumable) ({ catchingUp = true }) else null
    val menus = LocalCardMenus.current
    val menuScope = rememberCoroutineScope()
    /** What the cards' menus do here: a title's page over this one, the player, a service's app. */
    val actions = remember(onOpen, onPlay) {
        CardActions(open = onOpen, play = onPlay, outside = { mark, name -> openOnService(context, menuScope, mark, name) })
    }

    // Reparto is the actors (Jellyfin lists the director last: the pill by the kind names them), Más como esta, the saga
    val cast = ficha?.cast.orEmpty().filter { !it.director }
    val director = ficha?.cast?.firstOrNull { it.director }
    val saga = ficha?.saga
    val similar = ficha?.similar.orEmpty()
    // A series' seasons: the one on show starts at the episode to go on with's, and the focus on a chip picks it
    val seasons = ficha?.seasons.orEmpty()
    val next = ficha?.next
    val firstSeason = remember(ficha?.title?.id, seasons.size) { seasons.indexOfFirst { it.number == next?.season }.coerceAtLeast(0) }
    var season by remember(ficha?.title?.id, seasons.size) { mutableIntStateOf(firstSeason) }
    val shownSeason = seasons.getOrNull(season)
    // Under the pills, the whole width: a series' seasons and episodes (the household, 13 December 2026: «primero temporadas y
    // episodios antes que el reparto, es lo lógico»), a film's Reparto; with neither, Más como esta. Under the page's first
    // view: a series' Reparto or a film's saga, then Más como esta a row of its own (13 December: side by side, Más como esta
    // was reached only past the whole of Reparto)
    val episodesFirst = series && seasons.isNotEmpty()
    val similarAtFoot = !episodesFirst && cast.isEmpty() && similar.isNotEmpty()
    val similarUnder = similar.isNotEmpty() && !similarAtFoot
    val firstUnder = if (episodesFirst) cast.isNotEmpty() else !series && saga != null
    val under = firstUnder || similarUnder
    /** The parts of the row under the pills, and those of what lies first under the page's first view. */
    val headParts = if (episodesFirst) EPISODE_PARTS else setOf(Part.CAST)
    val firstParts = if (episodesFirst) setOf(Part.CAST) else setOf(Part.SAGA)

    // Ver tráiler: the title's trailers, found once the page has read it and rested (TrailerKeeper), the pill at the row's
    // end so nothing before it moves as it comes
    var trailers by remember(start.id) { mutableStateOf<List<TrailerRef>?>(null) }
    val trailerAsk = ficha?.let { TrailerAsk.of(it.title, it.trailers, trailers) }
    LaunchedEffect(ficha?.title?.id) {
        val page = ficha ?: return@LaunchedEffect
        trailers = runCatching { pageTrailers(context, TrailerAsk.of(page.title, page.trailers)) }
            .onFailure { if (it is CancellationException) throw it }.getOrNull()
    }
    // Elegir versión (a film in several copies, Copies): its versions over the page as a card's menu shows them, a pick
    // played as the page's own buttons play, from where any copy was left (Reanudar) or from the start
    val onVersions: (() -> Unit)? = ficha?.copies?.takeIf { !series && it.size > 1 }?.let { copies ->
        {
            menus.versions(context, title, copies, resumable, onPlay,
                focusBack = { backTo(Action.VERSIONS) })
        }
    }

    // What Más held, now round pills in the row itself (the household, 13 December 2026: «no entiendo ese botón de más
    // cuando hay espacio de sobra para el resto de iconos»): each opens its own step, which gives the focus back to it

    /** Valorar's three: the one given said, pressed again taken back. */
    fun openRating() {
        val choices = marks.rateChoices()
        menus.show(CardMenu(eyebrowOf(context, title), context.getString(R.string.mark_rate),
            choices.map { choice ->
                MenuItem(Choice.PAGE, choice.label, if (choice.on) context.getString(R.string.rate_yours) else null, icon = choice.icon) {
                    choice.pick()
                }
            },
            focusBack = { backTo(Action.RATE) },
            focusAt = choices.indexOfFirst { it.on }.takeIf { it >= 0 } ?: 1))
    }

    /** A series' watched marks: the series', and the season on show's. */
    fun openSeen() {
        val choices = marks.seenChoices(shownSeason)
        menus.show(CardMenu(eyebrowOf(context, title), headingOf(context, title),
            choices.map { choice -> MenuItem(Choice.MARK_WATCHED, choice.label, icon = choice.icon) { choice.pick() } },
            focusBack = { backTo(Action.SEEN) }))
    }

    /**
     * Avísame on what comes next of a followed series: set or taken back where it stands. Its alarm and notice are Directo's
     * (live/Reminders.kt)
     */
    val comingId = coming?.let { episodeId(title.id.toString(), it.season, it.episode) }
    LaunchedEffect(comingId) { if (comingId != null) Reminders.load(context.applicationContext) }
    val reminded = comingId != null && Reminders.has(comingId)

    // The page's actions in the strip's order (ActionStrip): playing, then the others, each with its own requester for
    // the focus to go back to it, a mark set lighter, and what it says under it while focused
    val openTrailer = LocalTrailers.current
    var trailerFocused by remember { mutableStateOf(false) }
    val trailerShown = trailerAsk?.takeIf { !trailers.isNullOrEmpty() }
    WarmTrailer(trailerShown, trailerFocused)
    // Reproducir, Reanudar or a series' Seguir con, its episode and what is left of it under it
    val play = if (series) {
        val begun = seasons.any { it.watched > 0 } || next?.progress != null
        val label = next?.let { episode ->
            val which = if (episode.season != null && episode.episode != null)
                stringResource(R.string.season_episode, episode.season, episode.episode) else null
            which?.let { stringResource(if (begun) R.string.continue_with else R.string.start_with, it) }
        } ?: stringResource(R.string.play)
        val left = next?.takeIf { it.progress != null }?.remainingMinutes?.let { stringResource(R.string.left, spokenMinutes(it)) }
        val note = listOfNotNull(next?.episodeName?.takeIf { it.isNotBlank() }, left).joinToString(" · ").ifEmpty { null }
        PlayAction(label, note) { if (next != null) onPlay(next.id, next.resumeSeconds) }
    } else {
        PlayAction(stringResource(if (resumable) R.string.resume else R.string.play), null) {
            onPlay(title.id, if (resumable) title.resumeSeconds else 0)
        }
    }
    /** One of the actions after playing, keyed by [action] and the focus's way back to it ([PageFocus.on]). */
    fun action(action: Action, icon: ImageVector, label: String, on: Boolean = false, note: String? = null,
               onClick: () -> Unit) =
        GroupButton(icon, label, Modifier.focusRequester(focus.on(action)), on = on, note = note, key = action, onClick = onClick)
    val pageActions = buildList {
        // Ponme al día, how far it tells under it
        onCatchUp?.let { catchUp ->
            add(action(Action.CATCH_UP, Icons.spark, stringResource(R.string.catch_up),
                note = if (!series) stringResource(R.string.catch_up_hint, title.resumeSeconds / 60) else null, onClick = catchUp))
        }
        // Mi lista's bookmark (never a heart, Valorar's), lighter while the title is kept
        if (marks.known) {
            add(action(Action.MY_LIST, Icons.bookmark, stringResource(R.string.mark_my_list), on = marks.favourite,
                onClick = marks::toggleFavourite))
        }
        // The rest with Mi lista as the page's marks come (a service's title has none), so none moves once shown: Desde el
        // principio, the watched mark, Valorar, Elegir versión, Plan de maratón, Avísame
        if (marks.known || (ficha != null && start.elsewhere != null)) {
            if (!series && resumable) add(action(Action.RESTART, Icons.restart, stringResource(R.string.restart)) { onPlay(title.id, 0) })
            if (marks.known) {
                add(if (series) {
                    action(Action.SEEN, Icons.check, stringResource(R.string.mark_watched), on = marks.played) { openSeen() }
                } else {
                    action(Action.SEEN, Icons.check, stringResource(if (marks.played) R.string.menu_mark_unwatched else R.string.mark_watched),
                        on = marks.played) { marks.togglePlayed() }
                })
                val given = marks.rating.takeIf { it != Ratings.NONE }
                add(action(Action.RATE, RatingIcons.of(marks.rating),
                    given?.let { stringResource(RatingIcons.label(it)) } ?: stringResource(R.string.mark_rate), on = given != null) {
                    openRating()
                })
            }
            onVersions?.let { add(action(Action.VERSIONS, Icons.layers, stringResource(R.string.version_choose), onClick = it)) }
            // Plan de maratón's dialogs give the focus back to it
            marathon?.takeIf { it.shows(ficha) }?.let { page ->
                add(action(Action.MARATHON, Icons.calendar,
                    stringResource(if (page.plan != null) R.string.marathon_running else R.string.marathon_title), on = page.plan != null) {
                    page.open(context, menuScope)
                })
            }
            coming?.let { upcoming ->
                add(action(Action.REMIND, Icons.bell, stringResource(if (reminded) R.string.live_unremind else R.string.live_remind),
                    on = reminded) {
                    if (Reminders.toggleEpisode(context, title.copy(coming = upcoming))) {
                        menus.say(context.getString(R.string.reminder_episode_set))
                    }
                })
            }
        }
        // Ver tráiler (the clapperboard): the trailer over the screen, the focus back on it as it closes
        trailerShown?.let { ask ->
            add(action(Action.TRAILER, Icons.clap, stringResource(R.string.watch_trailer)) {
                focus.trailerBack = true
                openTrailer(ask)
            })
        }
    }

    /** The focus back where it was, the first button failing all else. */
    fun focusBack() {
        if (focus.trailerBack) {
            focus.trailerBack = false
            if (focusAction(Action.TRAILER)) return
        }
        if (focus.creditBack) {
            focus.creditBack = false
            if (runCatching { focus.credit.requestFocus() }.getOrDefault(false)) return
        }
        val restored = when (focus.part) {
            Part.CAST -> focus.cast.restore()
            Part.SIMILAR -> focus.similar.restore()
            Part.SEASONS -> focus.tabs?.restore() == true
            Part.EPISODES -> focus.episodes?.restore() == true
            Part.SAGA -> focus.saga.restore()
            Part.HEAD -> false
        }
        if (restored) return
        runCatching { focus.button.requestFocus() }
    }
    var wasCovered by remember { mutableStateOf(false) }
    LaunchedEffect(covered) {
        if (covered) { wasCovered = true; return@LaunchedEffect }
        if (!wasCovered) return@LaunchedEffect
        wasCovered = false
        awaitFrame()
        focusBack()
    }

    // The page's column moves only here: its first view (the head, the row under its pills) while the focus is in it or in
    // a part it shows whole; with the focus on a part the screen cuts, up until that part shows whole: by the page's top
    // margin alone where that is enough; else with the part before it whole above it if they fit, its line at most at the
    // page's very top (the row's divider: never its names cut there without their pictures); else the part's own top at
    // the page's top, as a row lands on Inicio
    var headHeight by remember { mutableIntStateOf(0) }
    var rowsHeight by remember { mutableIntStateOf(0) }
    var partHeight by remember { mutableIntStateOf(0) }
    var similarHeight by remember { mutableIntStateOf(0) }
    val inUnder = focus.part in firstParts || focus.part == Part.SIMILAR && similarUnder
    // Where the column goes for the focus, worked out as the page composes: what shows at the screen's foot follows it
    val target = with(density) {
        val top = DetailsPage.PAD_TOP.dp.toPx()
        val bottom = DetailsPage.PAD_BOTTOM.dp.toPx()
        val card = DetailsPage.H.dp.toPx()
        val under = headHeight + UNDER_TOP.dp.toPx()
        val divider = if (rowsHeight > 0) headHeight - bottom - rowsHeight + DIVIDER_TOP.dp.toPx() else headHeight.toFloat()
        /** A part from [from] to [to] shown whole, [anchor] (the part before it) whole above it if it can be. */
        fun whole(from: Float, to: Float, anchor: Float): Float {
            val need = to + bottom - card
            return when {
                need <= 0f -> 0f
                need <= MARGIN_MOVE.dp.toPx() -> need
                need <= anchor -> maxOf(need, anchor - top)
                else -> from - top
            }
        }
        when {
            focus.part in headParts || focus.part == Part.SIMILAR && !similarUnder ->
                if (rowsHeight == 0) 0f else whole(divider, headHeight - bottom, divider)
            focus.part in firstParts -> if (partHeight == 0) 0f else whole(under, under + partHeight, divider)
            focus.part != Part.SIMILAR || similarHeight == 0 -> 0f
            partHeight == 0 -> whole(under, under + similarHeight, divider)
            else -> (under + partHeight + PART_GAP.dp.toPx()).let { at -> whole(at, at + similarHeight, under) }
        }.roundToInt().coerceAtLeast(0)
    }
    // What lies under the head follows Reparto at the section's gap (CardPage); where only a sliver of it would show at the
    // screen's foot, the page where the focus puts it, it hides there while the focus is above it, and comes as the page
    // moves down to it
    val peeks = headHeight > 0 && with(density) {
        peekUnder(headHeight - target, UNDER_TOP.dp.roundToPx(), DetailsPage.H.dp.roundToPx()) >= PEEK_LEAST.dp.roundToPx()
    }
    val underShown by animateFloatAsState(if (peeks || inUnder) 1f else 0f, Motion.fade(), label = "under")
    // As Inicio's shelves glide: a key pressed again takes the move on from where it is
    LaunchedEffect(target) { scroll.glideTo(target) }

    Box(Modifier
        .fillMaxSize()
        // Covered (by the player or another page), nothing of it draws, its ground included; nor before its shade is baked
        .drawWithContent { if (!covered && shade != null) drawContent() }
        .background(look.ground)
        .onPreviewKeyEvent { event ->
            // Plan de maratón's dialog takes the keys while it shows, Back included
            if (marathon?.dialog != null) return@onPreviewKeyEvent false
            // Before the page shows, OK picks nothing on it: a second OK from the card would play the title unseen
            if (!ready && (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter)) {
                return@onPreviewKeyEvent true
            }
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            // Ponme al día takes the keys while it shows: Back closes it, back on its button
            if (catchingUp) {
                if (event.key == Key.Back) closeCatchUp()
                return@onPreviewKeyEvent event.key == Key.Back
            }
            // Leer más's text too: Back closes it, back on the plot; Up and Down go on to it, which moves a long text
            if (reading) {
                if (event.key == Key.Back) closeReading()
                return@onPreviewKeyEvent event.key == Key.Back
            }
            if (event.key == Key.Back) {
                onBack()
                true
            } else false
        }
    ) {
        // The title's artwork full screen and its page over it on the kit's scaffold (Page), the whole screen (the household,
        // 13 December 2026: the card in the middle «se come espacio útil»): Inicio's shade, the ground deeper as the page
        // moves down to its rows; the page fades away under Ponme al día, its artwork staying
        HeroBackdrop(title.backdrop, standIn = title.art, start = startArt)
        Page(Modifier.graphicsLayer {
            alpha = 1f - recapShown
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }, moved = { scroll.value }, ready = ready) {
            // The focus on the page's first pill once its words are there (the page composes them with its shade)
            LaunchedEffect(Unit) {
                awaitFrame()
                runCatching { focus.button.requestFocus() }
            }
            // The column scrolls only where the page moves it, never to bring a piece into view itself
            CompositionLocalProvider(LocalBringIntoViewSpec provides NoScroll) {
                CardPage(scroll, UNDER_TOP.dp, underAlpha = { underShown }, head = {
                    Column(Modifier
                        .fillMaxWidth()
                        .onSizeChanged { headHeight = it.height }
                        .padding(start = DetailsPage.PAD_X.dp, end = DetailsPage.PAD_X.dp, top = DetailsPage.PAD_TOP.dp,
                            bottom = DetailsPage.PAD_BOTTOM.dp)) {
                        // Over what lies under it, for the pills' notes
                        Box(Modifier.fillMaxWidth().zIndex(1f).onFocusChanged { if (it.hasFocus) focus.part = Part.HEAD }) {
                            Column(Modifier.fillMaxWidth()) {
                                Eyebrow(if (series) stringResource(R.string.kind_series) else stringResource(R.string.eyebrow_movie),
                                    director?.let { person ->
                                        {
                                            focus.creditBack = true
                                            onPerson(person, ficha?.title ?: start)
                                        }
                                    }, director?.name, focus.credit, wordsShown)
                                TitleMark(title, Modifier.padding(top = PageGrid.FIRST_GAP.dp))
                                Facts(title, played = marks.known && marks.played, Modifier.padding(top = PageGrid.LINE_GAP.dp))
                                coming?.let {
                                    PagePart(wordsShown) { ComingLine(it, reminded, Modifier.padding(top = PageGrid.LINE_GAP.dp), numbers = true) }
                                }
                                // Cut, it ends in "… Leer más" and takes the focus, Up from the pills (PlotPanel)
                                title.overview?.takeIf { it.isNotBlank() }?.let {
                                    PagePlot(it, Type.plot, maxLines = 3, width = INFO_W.dp, onRead = { reading = true },
                                        requester = focus.plot, down = focus.button, modifier = Modifier.padding(top = PageGrid.HEAD_GAP.dp))
                                }
                                if (!series && resumable) title.progress?.let { progress ->
                                    Begun(progress, title.remainingMinutes, ficha?.lastPlayed, Modifier.padding(top = PageGrid.HEAD_GAP.dp))
                                }
                                // The page's actions in view, none behind a Más (look.md): playing first, a pill with its
                                // word and its light; the others on one strip of glass after it (the kit's connected group,
                                // ButtonGroup, Material 3 Expressive's: the roadmap's), their icons, the focused one showing
                                // its word, a mark set lighter. Ponme al día, Mi lista, the marks, and Ver tráiler at the
                                // end once found, so nothing before it moves as it comes
                                ActionStrip(play, pageActions, focus, Modifier.padding(top = PageGrid.HEAD_GAP.dp)) { action, on ->
                                    // Plan de maratón's reads asked for as the focus comes, the trailer's streams as it rests
                                    if (on && action == Action.MARATHON) marathon?.ahead(menuScope)
                                    if (action == Action.TRAILER) trailerFocused = on
                                }
                            }
                        }
                        // Under the pills, the whole width: a series' seasons and episodes, a film's Reparto, else Más como
                        // esta; the loading mark there until they come. Its row runs to the screen's edges, its first card
                        // where the words begin; coming after the page, it fades in where it stands
                        if (episodesFirst || cast.isNotEmpty() || similarAtFoot) {
                            PagePart(wordsShown) {
                                Column(Modifier.onSizeChanged { rowsHeight = it.height }) {
                                    Hairline(Modifier.padding(top = DIVIDER_TOP.dp, bottom = DIVIDER_UNDER.dp))
                                    if (episodesFirst) {
                                        Column(Modifier.bleed(DetailsPage.PAD_X.dp)) {
                                            SeasonsPart(title, ficha, seasons, season, shownSeason, focus, episodes, loading, onPlay,
                                                onPick = { season = it },
                                                onEpisodeMenu = { episode ->
                                                    menus.title(context, episodeTitle(title, episode), MenuAt.SERIES_PAGE, actions,
                                                        focusBack = { focusBack() })
                                                })
                                        }
                                    } else if (cast.isNotEmpty()) {
                                        Column(Modifier.onFocusChanged { if (it.hasFocus) focus.part = Part.CAST }) {
                                            PageRowHeading(stringResource(R.string.row_cast), focus.cast, cast.size, focus.part == Part.CAST)
                                            CastRow(cast, focus.cast,
                                                Modifier.padding(top = (CardShape.PERSON.titleToCards - ROW_HEADING_H).dp).bleed(DetailsPage.PAD_X.dp),
                                                edge = DetailsPage.PAD_X.dp, onClick = { person -> onPerson(person, ficha?.title ?: start) })
                                        }
                                    } else {
                                        Column(Modifier.onFocusChanged { if (it.hasFocus) focus.part = Part.SIMILAR }) {
                                            PageRowHeading(stringResource(R.string.row_similar), focus.similar, similar.size,
                                                focus.part == Part.SIMILAR)
                                            SimilarRow(similar, focus.similar,
                                                Modifier.padding(top = (CardShape.POSTER.titleToCards - ROW_HEADING_H).dp).bleed(DetailsPage.PAD_X.dp),
                                                edge = DetailsPage.PAD_X.dp, onOpen = onOpen,
                                                onMenu = { like -> menus.title(context, like, MenuAt.ROW, actions, focusBack = { focusBack() }) })
                                        }
                                    }
                                }
                            }
                        } else {
                            LaunchedEffect(Unit) { rowsHeight = 0 }
                            // Room for the mark only while Jellyfin has not answered: a title with no rows ends at its pills;
                            // Jellyfin silent, a sentence there says so
                            if (loading) {
                                LoadingMark(!catchingUp && !reading, Modifier.padding(top = DIVIDER_TOP.dp).fillMaxWidth().height(UNDER_WAIT.dp))
                            } else if (failed) {
                                PagePart(wordsShown) {
                                    EmptyState(stringResource(R.string.shelf_failed), Modifier.padding(top = DIVIDER_TOP.dp),
                                        line = stringResource(R.string.page_failed_note))
                                }
                            }
                        }
                    }
                }, under = {
                    // Under the page's first view: a series' Reparto or a film's saga, then Más como esta
                    if (under) {
                        Column(Modifier.fillMaxWidth()) {
                            if (firstUnder) {
                                Column(Modifier.fillMaxWidth().onSizeChanged { partHeight = it.height }) {
                                    if (episodesFirst) {
                                        Column(Modifier.onFocusChanged { if (it.hasFocus) focus.part = Part.CAST }) {
                                            PageRowHeading(stringResource(R.string.row_cast), focus.cast, cast.size, focus.part == Part.CAST,
                                                Modifier.padding(horizontal = DetailsPage.PAD_X.dp))
                                            CastRow(cast, focus.cast, Modifier.padding(top = (CardShape.PERSON.titleToCards - ROW_HEADING_H).dp),
                                                edge = DetailsPage.PAD_X.dp, onClick = { person -> onPerson(person, ficha?.title ?: start) })
                                        }
                                    } else if (saga != null) {
                                        SagaPart(saga, focus, focused = focus.part == Part.SAGA,
                                            // OK on the page's own film goes back to its pills
                                            onHere = { runCatching { focus.button.requestFocus() } }, onOpen = onOpen,
                                            onMenu = { film -> menus.title(context, film, MenuAt.ROW, actions, focusBack = { focusBack() }) })
                                    }
                                }
                            } else {
                                LaunchedEffect(Unit) { partHeight = 0 }
                            }
                            if (similarUnder) {
                                Column(Modifier.fillMaxWidth().padding(top = if (firstUnder) PART_GAP.dp else 0.dp)
                                    .onSizeChanged { similarHeight = it.height }
                                    .onFocusChanged { if (it.hasFocus) focus.part = Part.SIMILAR }) {
                                    PageRowHeading(stringResource(R.string.row_similar), focus.similar, similar.size,
                                        focus.part == Part.SIMILAR, Modifier.padding(horizontal = DetailsPage.PAD_X.dp))
                                    SimilarRow(similar, focus.similar, Modifier.padding(top = (CardShape.POSTER.titleToCards - ROW_HEADING_H).dp),
                                        edge = DetailsPage.PAD_X.dp, onOpen = onOpen,
                                        onMenu = { like -> menus.title(context, like, MenuAt.ROW, actions, focusBack = { focusBack() }) })
                                }
                            } else {
                                LaunchedEffect(Unit) { similarHeight = 0 }
                            }
                        }
                    } else {
                        LaunchedEffect(Unit) {
                            partHeight = 0
                            similarHeight = 0
                        }
                    }
                })
            }
            // What lies under the page's first view, said at its foot while the focus is above it (Vesper Home's dock caption),
            // where none of it shows there (its top in view, it says itself) and the foot has room for the caption
            if (under) {
                val room = with(density) {
                    headHeight > 0 && !peeks && headHeight - target - DetailsPage.PAD_BOTTOM.dp.roundToPx() +
                        CAPTION_ROOM.dp.roundToPx() <= DetailsPage.H.dp.roundToPx()
                }
                val shown by animateFloatAsState(if (inUnder || reading || !room) 0f else 1f, Motion.fade(), label = "below")
                val what = when {
                    firstUnder && episodesFirst -> stringResource(R.string.row_cast)
                    firstUnder -> saga?.let { stringResource(R.string.row_saga, it.name) }
                    else -> stringResource(R.string.row_similar)
                }
                what?.let {
                    MoreBelow(it, Modifier
                        .align(Alignment.BottomCenter)
                        .graphicsLayer { alpha = shown })
                }
            }
            AnimatedVisibility(reading, enter = fadeIn(Motion.fade()), exit = fadeOut(Motion.fade())) {
                FullText(title.name, title.overview.orEmpty(), first = readFirst, onClose = { closeReading() })
            }
        }
        MarkNote(marks)
        marathon?.let { MarathonDialogs(it, onBack = { backTo(Action.MARATHON) }) }
        AnimatedVisibility(catchingUp, enter = fadeIn(Motion.fade()), exit = fadeOut(Motion.fade())) {
            // A film goes on from the copy it was left in (Copies): Ponme al día reads that one
            CatchUpScreen(if (series) title else ficha?.resumedFrom?.let { title.copy(id = it) } ?: title, film = !series,
                first = catchUpFirst,
                onResume = {
                    catchingUp = false
                    if (series) ficha?.next?.let { onPlay(it.id, it.resumeSeconds) }
                    else onPlay(title.id, title.resumeSeconds)
                },
                onClose = { closeCatchUp() })
        }
    }
}

/** How much a page's own artwork dims round its sheet, so the sheet's glass stands out (Vesper Home's). */
internal const val SHEET_DIM = .45f

// ----- the head ---------------------------------------------------------------------------------------

/**
 * The kind in the accent and, by it, the director's pill (DetailsSheet's credit pill: "NAME  ›"), whose OK opens their
 * page ([onCredit]); come after the page's words ([shown]), it fades in where it stands. It leaves room at its right for
 * the score.
 */
@Composable
private fun Eyebrow(kind: String, onCredit: (() -> Unit)?, name: String?, credit: FocusRequester, shown: Boolean) {
    Row(Modifier.widthIn(max = PageGrid.HEAD_W.dp).height(PageGrid.FIRST_H.dp), verticalAlignment = Alignment.CenterVertically) {
        PageEyebrow(kind)
        if (onCredit != null && name != null) {
            PagePart(shown) {
                CreditPill(name, onClick = onCredit, modifier = Modifier.padding(start = Gaps.PIECES.dp).focusRequester(credit))
            }
        }
    }
}

/** The title's logo, kept whole within [LOGO_W] by [LOGO_H] from the left; its name where it has none. */
@Composable
private fun TitleMark(title: Title, modifier: Modifier) {
    val logo = title.logo
    if (logo != null) {
        val context = LocalPlatformContext.current
        val request = remember(logo) {
            ImageRequest.Builder(context).data(logo).size(Server.LOGO_W, Server.LOGO_H).scale(Scale.FIT).build()
        }
        AsyncImage(model = request, contentDescription = title.name, contentScale = ContentScale.Fit,
            alignment = Alignment.CenterStart, colorFilter = logoFilter(LocalLook.current),
            modifier = modifier.width(LOGO_W.dp).height(LOGO_H.dp))
    } else {
        // As large as a logo stands, as on Inicio's spotlight (Type.hero): two lines at most
        BasicText(title.name, modifier.widthIn(max = PageGrid.HEAD_W.dp), style = Type.hero(title.name).copy(shadow = Cinema.shadow),
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * The facts in a line (DetailsSheet's meta), as Inicio's spotlight says them: the year, the age rating after it, the
 * length or the seasons, the genres, the rating («★ 7,2», the spotlight's star: no box of its own, which stood under the
 * corner's clock); the picture's quality (4K, Dolby Vision) at its end and Vista once [played], framed as the age rating
 * is. The genres give way first: cut short, never past the words' width.
 */
@Composable
private fun Facts(title: Title, played: Boolean, modifier: Modifier) {
    val style = Type.facts
    val length = if (title.kind == Kind.SERIES) title.seasons?.let { pluralStringResource(R.plurals.seasons, it, it) }
        else title.minutes?.let { spokenMinutes(it) }
    val parts = buildList<@Composable () -> Unit> {
        title.year?.let { add { BasicText(it.toString(), style = style, maxLines = 1) } }
        title.ageRating?.let { add { Badge(it) } }
        length?.let { add { BasicText(it, style = style, maxLines = 1) } }
    }
    Row(modifier.widthIn(max = PageGrid.HEAD_W.dp), verticalAlignment = Alignment.CenterVertically) {
        parts.forEachIndexed { index, part ->
            if (index > 0) BasicText("  ·  ", style = style, maxLines = 1)
            part()
        }
        if (title.genres.isNotEmpty()) {
            if (parts.isNotEmpty()) BasicText("  ·  ", style = style, maxLines = 1)
            BasicText(title.genres.take(3).joinToString(", "), Modifier.weight(1f, fill = false), style = style, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
        title.rating?.let { rating ->
            if (parts.isNotEmpty() || title.genres.isNotEmpty()) BasicText("  ·  ", style = style, maxLines = 1)
            BasicText(buildAnnotatedString { appendRating(spokenRating(rating)) }, style = style, maxLines = 1,
                inlineContent = RatingStar)
        }
        // The page's one watched mark among them, quiet
        (title.badges + listOfNotNull(stringResource(R.string.saga_seen).takeIf { played })).forEach {
            Box(Modifier.padding(start = Gaps.PIECES.dp)) { Badge(it) }
        }
    }
}

/**
 * A film begun: how much is watched ([BegunBar], the spotlight's), what is left and when it was started ("quedan 1 h 5 min
 * · Lo empezaste el sábado").
 */
@Composable
private fun Begun(progress: Float, remaining: Int?, last: LocalDate?, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.S16.dp)) {
        BegunBar(progress)
        val left = remaining?.let { stringResource(R.string.left, spokenMinutes(it)) }
        val text = listOfNotNull(left, last?.let { startedText(it) }).joinToString(" · ")
        if (text.isNotEmpty()) BasicText(text, style = Type.note, maxLines = 1)
    }
}

/** "Lo empezaste el sábado": today, yesterday, a weekday within the week, else the date. */
@Composable
private fun startedText(date: LocalDate): String {
    val context = LocalContext.current
    val locale = context.resources.configuration.locales[0]
    val today = LocalDate.now()
    return when {
        date == today -> stringResource(R.string.started_today)
        date == today.minusDays(1) -> stringResource(R.string.started_yesterday)
        date.isAfter(today.minusDays(7)) ->
            stringResource(R.string.started_on, date.dayOfWeek.getDisplayName(TextStyle.FULL, locale))
        else -> stringResource(R.string.started_on,
            date.format(DateTimeFormatter.ofPattern(stringResource(R.string.day_month_pattern), locale)))
    }
}

/**
 * The page's actions: playing first, a pill with its word and its light ([NotedActionPill]: Seguir con's episode under it
 * while focused), the page's first focus ([PageFocus.button]); the others after it on the kit's connected group
 * ([ButtonGroup]), each with its own requester for the focus to go back to ([PageFocus.on]). [onFocused] hears an action's
 * focus come and go.
 */
@Composable
private fun ActionStrip(play: PlayAction, actions: List<GroupButton>, focus: PageFocus, modifier: Modifier,
                        onFocused: (Action, Boolean) -> Unit) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp), verticalAlignment = Alignment.CenterVertically) {
        NotedActionPill(play.label, Icons.play, play.note, play.onClick, Modifier.focusRequester(focus.button), primary = true)
        if (actions.isNotEmpty()) {
            ButtonGroup(actions) { index, on -> (actions.getOrNull(index)?.key as? Action)?.let { onFocused(it, on) } }
        }
    }
}

/**
 * Ver tráiler as one of the page's pills (the clapperboard): opens [ask]'s trailer over the screen, [onOpen] first for the
 * page to note where its focus goes back. Once the focus rests on it, the trailer's streams are asked for ahead, so OK
 * starts it at once; never before (trailer/TrailerButton.kt's rule).
 */
@Composable
internal fun TrailerPill(ask: TrailerAsk, modifier: Modifier, onOpen: () -> Unit) {
    val open = LocalTrailers.current
    var focused by remember { mutableStateOf(false) }
    WarmTrailer(ask, focused)
    ActionPill(stringResource(R.string.watch_trailer), Icons.clap, onClick = {
        onOpen()
        open(ask)
    }, modifier = modifier, onFocused = { focused = it })
}

/** Once the focus rests on Ver tráiler ([focused]), [ask]'s streams asked for ahead; never before (TrailerButton.kt's rule). */
@Composable
private fun WarmTrailer(ask: TrailerAsk?, focused: Boolean) {
    val context = LocalContext.current
    LaunchedEffect(focused, ask?.key) {
        if (!focused || ask == null) return@LaunchedEffect
        delay(TRAILER_REST_MS)
        TrailerKeeper.warm(context, ask)
    }
}

/** How long the focus rests on Ver tráiler before its streams are asked for. */
private const val TRAILER_REST_MS = 450L

// ----- the page's rows -------------------------------------------------------------------------------

/**
 * A row's heading on a title's page and someone's: the kit's ([RowHeading], Inicio's), its [note], and while the row holds
 * the focus ([focused]) where the focus stands in its [count] ("3 de 12"), read here alone, so a move along the row
 * composes nothing else again.
 */
@Composable
internal fun PageRowHeading(title: String, focus: RowFocus, count: Int, focused: Boolean, modifier: Modifier = Modifier,
                            note: String? = null) {
    RowHeading(title, modifier, note, at = if (focused) focus.current else null, of = count)
}

/**
 * A row's heading beside its chips (Episodios' seasons, Para ver's filters): [RowHeading]'s words, centred on the chips'
 * (RowHeading sets its words at its top, for the cards under it).
 */
@Composable
internal fun ChipsHeading(title: String) {
    Caps(title, 24, Look.Dark.text, tracking = .1f)
}

/**
 * Reparto (DetailsSheet's Top Cast): the actors' faces in their circles at the size of someone in a row
 * (CardShape.PERSON, Buscar's people), with their names and parts; the face framed, their monogram where there is no
 * photo (the kit's CastFace and PersonPhoto). Its focused face settles at the page's edge, as every row's ([RowPivot]).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CastRow(cast: List<Person>, focus: RowFocus, modifier: Modifier, edge: Dp, onClick: (Person) -> Unit) {
    val state = rememberLazyListState()
    CompositionLocalProvider(LocalBringIntoViewSpec provides rememberRowPivot(edge)) {
        LightRow(state = state, modifier = focus.row(modifier.fillMaxWidth(), state), contentPadding = PaddingValues(horizontal = edge),
            horizontalArrangement = Arrangement.spacedBy(CardShape.PERSON.gap.dp)) {
            itemsIndexed(cast, key = { _, person -> person.id }) { index, person ->
                // The character, never a role's raw English ("Self - Activist" says nothing: no line)
                val part = Roles.characterName(person.role).ifEmpty { null }
                CastFace(person.name, part, person.photo, Server.PHOTO, onClick = { onClick(person) },
                    modifier = Modifier.height(CAST_FACE_H.dp), card = focus.card(index, cast.size))
            }
        }
    }
}

/**
 * Más como esta (DetailsSheet's More Like This) in the standard poster card (look.md: Inicio's posters, each one's name
 * and its year and rating under it), a tick on those watched ([Seen]); OK opens its page, OK held its menu. Its focused
 * poster settles at the page's edge, as every row's ([RowPivot]).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SimilarRow(similar: List<Title>, focus: RowFocus, modifier: Modifier, edge: Dp, onOpen: (Title) -> Unit,
                       onMenu: (Title) -> Unit) {
    val state = rememberLazyListState()
    CompositionLocalProvider(LocalBringIntoViewSpec provides rememberRowPivot(edge)) {
        LightRow(state = state, modifier = focus.row(modifier.fillMaxWidth(), state), contentPadding = PaddingValues(horizontal = edge),
            horizontalArrangement = Arrangement.spacedBy(CardShape.POSTER.gap.dp)) {
            itemsIndexed(similar, key = { _, title -> title.id }) { index, like ->
                PosterCard(like.name, posterLine(like.year, like.rating), onClick = { onOpen(like) },
                    card = focus.card(index, similar.size), onLongClick = { onMenu(like) }) {
                    Picture(like.art, Server.POSTER_W, Server.POSTER_H, Modifier.matchParentSize(), coverOf(like))
                    if (Seen.of(like)) SeenCorner(26)
                }
            }
        }
    }
}

/** A poster's line under it on a title's page and someone's: "2022 · ★ 7,8", what of it is known. */
internal fun posterLine(year: Int?, rating: Float?): String? =
    listOfNotNull(year?.toString(), rating?.let { "★ " + spokenRating(it) }).joinToString(" · ").ifEmpty { null }

/** A row run past its column's padding by [x] on both sides, out to the screen's edges, which cut it. */
private fun Modifier.bleed(x: Dp): Modifier = layout { measurable, constraints ->
    val extra = (x * 2).roundToPx()
    val placeable = measurable.measure(constraints.copy(minWidth = constraints.minWidth + extra,
        maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + extra else constraints.maxWidth))
    layout((placeable.width - extra).coerceAtLeast(0), placeable.height) { placeable.place(-x.roundToPx(), 0) }
}

/** A watched title's tick, discreet, at its picture's top right. */
@Composable
internal fun BoxScope.SeenCorner(size: Int) {
    Spacer(Modifier.align(Alignment.TopEnd).padding(CARD_MARK_IN.dp).size(size.dp).drawBehind { seenMark(Offset.Zero, size.dp) })
}

// ----- under the page's first view -------------------------------------------------------------------

/**
 * A series' seasons and episodes: Episodios with the seasons as chips (the focus on one shows it), what the season holds
 * and what of it is watched, then its episodes as one row of the kit's landscape cards ([EpisodeCard]), the one to go on
 * with first. The season's episodes are read as it shows (the loading mark in their place until they come; a sentence
 * there if Jellyfin does not answer), in a card row's room either way.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SeasonsPart(title: Title, ficha: Ficha?, seasons: List<Season>, shown: Int, shownSeason: Season?, focus: PageFocus,
                        known: Map<UUID, List<Episode>>, loading: Boolean, onPlay: (UUID, Int) -> Unit, onPick: (Int) -> Unit,
                        onEpisodeMenu: (Episode) -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val next = ficha?.next
    val tabsFocus = remember(ficha?.title?.id, seasons.size) { RowFocus(shown) }
    focus.tabs = tabsFocus
    val episodeFocus = remember(title.id) { HashMap<UUID, RowFocus>() }
    val episodes = remember(title.id) { mutableStateMapOf<UUID, List<Episode>>().apply { putAll(known) } }
    /** The page each season's episodes were read for: a page read again after the player reads them again. */
    val readFor = remember(title.id) { HashMap<UUID, Ficha>() }
    var askingEpisodes by remember(title.id) { mutableStateOf(false) }
    /** The season whose episodes Jellyfin did not give: asked again as it shows again. */
    var failedSeason by remember(title.id) { mutableStateOf<UUID?>(null) }
    LaunchedEffect(shownSeason?.id, ficha) {
        val wanted = shownSeason ?: return@LaunchedEffect
        val page = ficha ?: return@LaunchedEffect
        if (episodes.containsKey(wanted.id) && readFor[wanted.id] === page) return@LaunchedEffect
        val server = NocteApp.of(context).server() ?: return@LaunchedEffect
        askingEpisodes = true
        runCatching { withContext(Dispatchers.IO) { server.episodes(title.id, wanted.id) } }
            .onSuccess {
                episodes[wanted.id] = it
                readFor[wanted.id] = page
                if (failedSeason == wanted.id) failedSeason = null
            }
            .onFailure {
                if (it is CancellationException) return@onFailure
                Out.failure("ficha: episodes failed", it)
                failedSeason = wanted.id
            }
        if (isActive) askingEpisodes = false
    }
    // Episodios as every row's heading, then the season's chips (the kit's choices) and what the season holds, short of the
    // time's corner: the page moves the line to its top while the focus is on the episodes
    Row(Modifier.padding(start = DetailsPage.PAD_X.dp).widthIn(max = PageGrid.HEAD_W.dp).height(SEASONS_H.dp),
        verticalAlignment = Alignment.CenterVertically) {
        ChipsHeading(stringResource(R.string.row_episodes))
        // Entered at the season on show: the focus picks the season, and Up from an episode passed over another. However
        // many seasons there are, they stay on the page: the chips move with the focus, what the season holds at their right
        // The row's window reaches past it (the household, 14 December 2026: the bump at its ends was cut by the row), and
        // its keep-room, its fade and its padding grow as much, so the chips and the fade stay where they were
        val chips = rememberLazyListState(initialFirstVisibleItemIndex = (shown - 1).coerceAtLeast(0))
        CompositionLocalProvider(LocalBringIntoViewSpec provides rememberKeepRoom((Space.S24 + BUMP_ROOM).dp, (PageGrid.GUTTER + BUMP_ROOM).dp,
            list = chips)) {
            LazyRow(state = chips, modifier = tabsFocus.row(Modifier.weight(1f, fill = false).padding(start = Gaps.PIECES.dp)
                .reachPast(BUMP_ROOM.dp, BUMP_ROOM.dp).fadingEdges(chips, (Space.S64 + BUMP_ROOM).dp, across = true)
                .onFocusChanged { if (it.hasFocus) focus.part = Part.SEASONS }, chips),
                // Room round the chips for the focus's zoom and the edge's bump, inside the row's faded layer
                contentPadding = PaddingValues(horizontal = (6 + BUMP_ROOM).dp, vertical = (2 + BUMP_ROOM).dp),
                horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp),
                verticalAlignment = Alignment.CenterVertically) {
                itemsIndexed(seasons, key = { _, season -> season.id }) { index, season ->
                    val name = when (season.number) {
                        null -> season.name
                        0 -> stringResource(R.string.season_specials)
                        else -> stringResource(R.string.season_number, season.number)
                    }
                    SelectChip(name, on = index == shown, onClick = { onPick(index) },
                        modifier = tabsFocus.card(index, seasons.size), onFocused = { if (it) onPick(index) })
                }
            }
        }
        shownSeason?.let { season ->
            val text = pluralStringResource(R.plurals.episodes, season.episodes, season.episodes) +
                if (season.watched > 0) "  ·  " + pluralStringResource(R.plurals.watched, season.watched, season.watched) else ""
            BasicText(text, Modifier.padding(start = Gaps.PIECES.dp), style = Type.rowNote, maxLines = 1)
        }
    }
    val list = shownSeason?.let { episodes[it.id] }
    Box(Modifier.padding(top = EPISODES_GAP.dp).fillMaxWidth().heightIn(min = EPISODES_H.dp)) {
        // While the page or the season's episodes come: the loading mark where the first card will be, under them as they come
        LoadingMark(loading || (askingEpisodes && shownSeason != null && list == null),
            Modifier.padding(start = ROW_START.dp).size(CardShape.LAND.w.dp, CardShape.LAND.h.dp))
        if (shownSeason != null && list == null && !loading && !askingEpisodes && failedSeason == shownSeason.id) {
            Appear(Modifier.padding(start = DetailsPage.PAD_X.dp)) { EmptyState(stringResource(R.string.shelf_failed)) }
        }
        if (shownSeason != null && list != null) {
            val rowFocus = episodeFocus.getOrPut(shownSeason.id) {
                RowFocus(list.indexOfFirst { it.id == next?.id }.coerceAtLeast(0))
            }
            focus.episodes = rowFocus
            key(shownSeason.id) {
                // The season's episodes as one row of the kit's landscape cards (the household, 28 December 2026: the list
                // took too much room and put Reparto and Más como esta far away), from the screen's edge to the other as the
                // page's rows (look.md, rule 4), the focused card settling where the words begin. It starts at the episode
                // to go on with; Down goes on to Reparto at once
                val state = rememberLazyListState(initialFirstVisibleItemIndex = rowFocus.current.coerceIn(0, maxOf(list.size - 1, 0)))
                val pivot = remember(density) { RowPivot(with(density) { ROW_START.dp.toPx() }) }
                CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
                    LightRow(state = state,
                        modifier = rowFocus.row(Modifier.fillMaxWidth().onFocusChanged { if (it.hasFocus) focus.part = Part.EPISODES },
                            state),
                        contentPadding = PaddingValues(horizontal = ROW_START.dp),
                        horizontalArrangement = Arrangement.spacedBy(CardShape.LAND.gap.dp)) {
                        itemsIndexed(list, key = { _, episode -> episode.id }) { index, episode ->
                            EpisodeCard(episode, onClick = {
                                // A watched mark set here (a card's menu) cleared its resume point in Jellyfin
                                val resumable = episode.progress != null && Marked.played(episode.id) == null
                                onPlay(episode.id, if (resumable) episode.resumeSeconds else 0)
                            }, modifier = rowFocus.card(index, list.size), onLongClick = { onEpisodeMenu(episode) })
                        }
                    }
                }
            }
        }
    }
}

/** A row of wide tiles' frames under its heading's top (the saga's): the landscape cards' ([CardShape.LAND]). */
private val WIDE_TOP = CardShape.LAND.titleToCards

/** Episodios' line: its heading beside the season's chips, with room over and under them for the focus's zoom. */
private const val SEASONS_H = SELECT_H + Space.S4

/**
 * The episodes' row under Episodios' line: the gap over it (clear of a focused card's growth and a chip's), and its room,
 * one row of cards with their words, kept while they come and where they fail.
 */
private const val EPISODES_GAP = Space.S16
private val EPISODES_H = shelfCardHeight(CardShape.LAND)

/**
 * La saga «Crónicas de Altamar»: the library's films of the collection in release order as wide tiles, a tick on those
 * watched and Estás aquí on the page's own, each with its year, length and Vista (the page's own with its 4K and HDR)
 * under it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SagaPart(saga: Saga, focus: PageFocus, focused: Boolean, onHere: () -> Unit, onOpen: (Title) -> Unit,
                     onMenu: (Title) -> Unit) {
    val density = LocalDensity.current
    val here = stringResource(R.string.saga_here)
    val seenWord = stringResource(R.string.saga_seen)
    val count = pluralStringResource(R.plurals.saga_films, saga.titles.size, saga.titles.size)
    PageRowHeading(stringResource(R.string.row_saga, saga.name), focus.saga, saga.titles.size, focused,
        Modifier.padding(horizontal = DetailsPage.PAD_X.dp), note = count)
    // From the screen's edge to the other, as the episodes' row
    val pivot = remember(density) { RowPivot(with(density) { ROW_START.dp.toPx() }) }
    val state = rememberLazyListState()
    CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
        LightRow(state = state,
            modifier = focus.saga.row(Modifier.padding(top = (WIDE_TOP - ROW_HEADING_H).dp).fillMaxWidth()
                .onFocusChanged { if (it.hasFocus) focus.part = Part.SAGA }, state),
            contentPadding = PaddingValues(horizontal = ROW_START.dp),
            horizontalArrangement = Arrangement.spacedBy(CardShape.LAND.gap.dp)) {
            itemsIndexed(saga.titles, key = { _, title -> title.id }) { index, film ->
                val own = film.id == saga.here
                // Watched as its page says it: as this device last set it (a card's menu: [Marked]), else in any copy
                // ([Seen]: a saga's films are the daily index's first copies)
                val seen = Seen.of(film)
                val sub = buildAnnotatedString {
                    append(listOfNotNull(film.year?.toString(), film.minutes?.let { spokenMinutes(it) }).joinToString(" · "))
                    when {
                        own && film.badges.isNotEmpty() -> {
                            if (length > 0) append(" · ")
                            append(film.badges.joinToString(" "))
                        }
                        !own && seen -> {
                            if (length > 0) append(" · ")
                            withStyle(STRONG_WORDS) { append(seenWord) }
                        }
                    }
                }
                // The page's own film has no menu: its pills are on the card above
                WideTile(film.name, sub.takeIf { it.isNotEmpty() }, onClick = { if (own) onHere() else onOpen(film) },
                    modifier = focus.saga.card(index, saga.titles.size), onLongClick = if (own) null else ({ onMenu(film) })) {
                    Picture(film.art, Server.LANDSCAPE_W, Server.LANDSCAPE_H, Modifier.matchParentSize(), coverOf(film))
                    if (own) ArtChip(here, Modifier.align(Alignment.BottomStart).padding(start = CARD_MARK_IN.dp, bottom = CARD_MARK_IN.dp))
                    else if (seen) SeenCorner(28)
                }
            }
        }
    }
}

/** An episode of the series' page as its card's menu takes it: its own name under the series', and where the household is. */
internal fun episodeTitle(series: Title, episode: Episode) = Title(
    id = episode.id, kind = Kind.EPISODE, name = series.name, episodeName = episode.name, season = episode.season,
    episode = episode.number, minutes = episode.minutes, art = episode.still, progress = episode.progress,
    remainingMinutes = episode.remainingMinutes, resumeSeconds = episode.resumeSeconds, played = episode.played,
    seriesId = series.id, backdrop = series.backdrop, logo = series.logo, blurred = series.blurred)

/**
 * A watched title's tick on dark glass (docs/redesign: .seen, 32 px; 26 on the player's episodes): Iconos' check at
 * 18 px with a stroke of 3 of its 24, on a disc of .66 inside a rim of .18, [CARD_MARK_IN] from its card's top left
 * unless [at] says otherwise. Drawn, not composed: one node a card.
 */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.seenMark(
    at: Offset = Offset(CARD_MARK_IN.dp.toPx(), CARD_MARK_IN.dp.toPx()), size: androidx.compose.ui.unit.Dp = Space.S32.dp) {
    val side = size.toPx()
    val center = Offset(at.x + side / 2, at.y + side / 2)
    drawCircle(Look.Mark.seen, radius = side / 2, center = center)
    drawCircle(Look.Mark.seenRim, radius = side / 2 - Space.HAIRLINE.dp.toPx() / 2, center = center, style = Stroke(Space.HAIRLINE.dp.toPx()))
    val icon = side * 18f / 32f
    translate(center.x - icon / 2, center.y - icon / 2) {
        scale(icon / 24f, pivot = Offset.Zero) {
            drawPath(SEEN_TICK, Look.Mark.seenTick, style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Iconos' check in its 24 grid, for [seenMark]. */
private val SEEN_TICK = PathParser().parsePathString(Icons.CHECK).toPath()

/** "1:34:10", "48:05": where a title goes on (Elegir versión's Reanudar en). */
internal fun clockTime(seconds: Int): String =
    if (seconds >= 3600) "%d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60)
    else "%d:%02d".format(seconds / 60, seconds % 60)

/**
 * What comes further down a page, at its foot while none of it shows (a title's next row, someone's career): the dock's
 * own caption («↓ La saga …», its arrow the kit's icon: [HintWords]), quiet over the artwork; never an arrow of text.
 */
@Composable
internal fun MoreBelow(text: String, modifier: Modifier) =
    DockCaption(stringResource(R.string.more_below, text), strong = false, modifier.padding(bottom = BELOW_FOOT.dp))

/** How far over the screen's foot [MoreBelow] stands, in the page's clear foot ([PageGrid.BOTTOM]). */
private const val BELOW_FOOT = Space.S8
