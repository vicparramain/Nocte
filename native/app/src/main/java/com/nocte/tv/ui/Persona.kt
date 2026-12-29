package com.nocte.tv.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.NocteApp
import com.nocte.tv.apps.AppCatalog
import com.nocte.tv.daily.DailyKeeper
import com.nocte.tv.jellyfin.Credit
import com.nocte.tv.jellyfin.ElsewhereMark
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.Part
import com.nocte.tv.jellyfin.Person
import com.nocte.tv.jellyfin.PersonPage
import com.nocte.tv.jellyfin.PlotText
import com.nocte.tv.jellyfin.Roles
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.jellyfin.elsewhereId
import com.nocte.tv.jellyfin.sameTitle
import com.nocte.tv.services.CareerKeeper
import com.nocte.tv.services.OnService
import com.nocte.tv.services.ProviderLogos
import com.nocte.tv.services.PutAside
import com.nocte.tv.services.Services
import com.nocte.tv.tmdb.CareerCredit
import com.nocte.tv.tmdb.Tmdb
import com.nocte.tv.tmdb.TmdbRef
import com.nocte.tv.ui.look.RowPivot
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.ArtUnder
import com.nocte.tv.ui.look.BackPill
import com.nocte.tv.ui.look.Icons
import androidx.compose.ui.graphics.vector.ImageVector
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.CAPTION_ROOM
import com.nocte.tv.ui.look.CardPage
import com.nocte.tv.ui.look.CardShape
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.DetailsPage
import com.nocte.tv.ui.look.EmptyState
import com.nocte.tv.ui.look.Hairline
import com.nocte.tv.ui.look.LightRow
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.glass
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.PEEK_LEAST
import com.nocte.tv.ui.look.POSTER_CARD_H
import com.nocte.tv.ui.look.PagePart
import com.nocte.tv.ui.look.PersonPhoto
import com.nocte.tv.ui.look.PosterCard
import com.nocte.tv.ui.look.ROW_HEADING_H
import com.nocte.tv.ui.look.SELECT_H
import com.nocte.tv.ui.look.SelectChip
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.glideTo
import com.nocte.tv.ui.look.peekUnder
import com.nocte.tv.ui.look.rememberLoadingShown
import com.nocte.tv.ui.look.rememberPageShade
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * Someone's page in Nocte's language (the household's sketches, 28 December 2026): the whole screen over the artwork of
 * the title it came from (the household, 13 December 2026: a card in the middle «se come espacio útil»), their round
 * photo, their name with Volver at its right, what they do and where they come from under it as a title's facts sit
 * under its name, two lines of their bio, then their rows from edge to edge.
 */
/** The round photo: someone in a row's (CardShape.PERSON, 180), on their own page too. */
private const val PHOTO = 180
// Its rows' posters are the standard poster card (look.md: 288x432, their names and lines under them), and the page's
// first view holds the head and Para ver whole: Volver on its own line, the name's line, the facts' line under it; the
// bio in two lines (Leer más for the rest); Para ver right under the head (the household, 13 December 2026: «mucho
// espacio muerto»)
/** The page's top, Volver's line over the photo and the name: the page's grid's first line ([PageGrid.TOP]). */
private const val PAGE_TOP = PageGrid.TOP
/** From the photo to the name, the facts and the bio. */
private const val INFO_GAP = Space.S32
/** The bio's lines, beside the photo: they end where a title's plot does, within the page's shade (pageShade). */
private const val BIO_W = DetailsPage.WORDS_END - DetailsPage.PAD_X - PHOTO - INFO_GAP
/**
 * From Volver, on its own line at the page's top, to the photo and the name: a section's gap (the household, 29 December
 * 2026), so the photo's round light has its room under the pill and is never cut.
 */
private const val BACK_GAP = PageGrid.SHELF_GAP
/** The facts' own line ([Type.facts]'s). */
private const val FACTS_LINE = 34
/** The facts' line under the name, its gap over it included: kept while the page is unknown, so the bio never moves. */
private const val FACTS_H = PageGrid.LINE_GAP + FACTS_LINE
/** The bio's lines in the page's first view: one under a name in two. */
private const val BIO_LINES = 2
/** The head's divider: its margin over it and under it. */
private const val DIVIDER_TOP = Space.S16
private const val DIVIDER_BOTTOM = Space.S16
/**
 * Para ver's posters under its heading's top: as a row's under its name (CardShape.POSTER's titleToCards, the kit's lift
 * in it), lower beside the filters' chips by as far as the chips reach under a heading's title line, so a focused poster
 * rising never covers them.
 */
private val POSTERS_TOP = CardShape.POSTER.titleToCards
private val POSTERS_TOP_FILTERED = CardShape.POSTER.titleToCards - CardShape.TITLE_LINE + (ROW_HEADING_H + SELECT_H) / 2
/** How far under Para ver (its foot's margin included) the rest of the career begins (CardPage), as far as a title's parts. */
private const val UNDER_TOP = Space.S20

private enum class Filter { ALL, MOVIES, SERIES }

private fun Filter.keeps(kind: Kind) = this == Filter.ALL || (this == Filter.MOVIES) == (kind == Kind.MOVIE)

/**
 * What TMDb adds to someone's page (CareerKeeper): the library's titles Jellyfin's credits leave out, those
 * on the household's services, what else they did, the services' logos and the day it was asked.
 */
internal class PersonCareer(val library: List<Credit>, val onServices: List<OnService>, val elsewhere: List<CareerCredit>,
                           val logos: Map<Int, String>, val today: String)

/** A poster of Para ver: a title of the library's ([credit]), or one on a service of the household's ([outside]). */
private class ToWatch(val key: String, val kind: Kind, val name: String, val year: Int?, val role: String?,
                      val credit: Credit? = null, val outside: OnService? = null) {
    companion object {
        fun of(credit: Credit) = ToWatch("v:${credit.title.id}", credit.title.kind, credit.title.name, credit.title.year,
            credit.role, credit = credit)

        fun of(on: OnService) = ToWatch("s:${on.credit.ref.kind}:${on.credit.ref.id}", on.credit.ref.kind, on.credit.name,
            on.credit.date.take(4).toIntOrNull(), on.credit.role, outside = on)
    }
}

/**
 * Someone's page, over the title's page it was opened from, the whole screen. Their photo, their name and "← Volver a"
 * the title at its right, what they do, when and where they were born under it, and two lines of their bio (Leer más);
 * then Para ver:
 * their films and series in the library, the newest first, then those on the household's services with the service's
 * logo (OK opens its app); and under the page's first view También en su carrera, what else they did, the newest first.
 * Todo, Películas and Series apart when they have both. TMDb's part comes a moment after the library's, kept six hours.
 */
@Composable
fun PersonaScreen(person: Person, from: Title?, refresh: Int, onOpen: (Title) -> Unit, onPlay: (UUID, Int) -> Unit,
                  onPlace: (Place) -> Boolean, onHome: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    var page by remember(person.id) { mutableStateOf<PersonPage?>(null) }
    // Jellyfin, then TMDb, asked: the loading mark shows where what they bring will come, until they answer
    var asking by remember(person.id) { mutableStateOf(false) }
    var askingCareer by remember(person.id) { mutableStateOf(false) }
    // Jellyfin did not answer: a sentence where Para ver would be, never a blank
    var failed by remember(person.id) { mutableStateOf(false) }
    LaunchedEffect(person.id, refresh) {
        val server = NocteApp.of(context).server() ?: return@LaunchedEffect
        val started = SystemClock.uptimeMillis()
        asking = true
        runCatching { withContext(Dispatchers.IO) { server.persona(person.id) } }
            .onSuccess {
                page = it
                failed = false
                Out.i("persona: ${it.credits.size} titles in ${SystemClock.uptimeMillis() - started} ms")
            }
            .onFailure {
                if (it is CancellationException) return@onFailure
                Out.failure("persona: Jellyfin failed", it)
                failed = true
            }
        // A newer read took over when this one was cancelled: it says when it is done
        if (isActive) asking = false
    }
    var career by remember(person.id) { mutableStateOf<PersonCareer?>(null) }
    LaunchedEffect(page?.tmdb, refresh) {
        val loaded = page ?: return@LaunchedEffect
        val tmdbId = loaded.tmdb ?: return@LaunchedEffect
        val app = NocteApp.of(context)
        val server = app.server() ?: return@LaunchedEffect
        val key = server.config.tmdbKey ?: return@LaunchedEffect
        val started = SystemClock.uptimeMillis()
        askingCareer = true
        runCatching {
            withContext(Dispatchers.IO) {
                val index = DailyKeeper.index(context) ?: return@withContext null
                val tmdb = Tmdb(app.http, key)
                val found = CareerKeeper.career(context, tmdb, tmdbId, loaded.part, index,
                    loaded.credits.map { it.title.id }.toSet()) ?: return@withContext null
                val roles = found.library.associate { it.first to it.second.role }
                val more = server.titles(found.library.map { it.first }).map { Credit(it, roles[it.id]) }
                PersonCareer(more, found.onServices, found.elsewhere, ProviderLogos.fresh(context, tmdb),
                    LocalDate.now(ZoneId.systemDefault()).toString())
            }
        }.onSuccess { found ->
            career = found
            if (found != null) {
                Out.i("persona: ${found.library.size} more of the library, ${found.onServices.size} on services, " +
                    "${found.elsewhere.size} elsewhere in ${SystemClock.uptimeMillis() - started} ms")
            }
        }.onFailure { if (it !is CancellationException) Out.failure("persona: TMDb failed", it) }
        if (isActive) askingCareer = false
    }
    PersonaContent(person, from, page, career, onOpen, onPlace, onHome, onBack, onPlay,
        loading = asking && page == null, careerLoading = askingCareer && career == null, failed = failed && page == null)
}

/**
 * Someone's page; [loading] while Jellyfin's first answer for it has not come, [careerLoading] while TMDb's part of
 * their career has not (the loading mark where each will come), [failed] once Jellyfin's did not (a sentence there).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PersonaContent(person: Person, from: Title?, page: PersonPage?, career: PersonCareer?, onOpen: (Title) -> Unit,
                           onPlace: (Place) -> Boolean, onHome: () -> Unit, onBack: () -> Unit,
                           onPlay: (UUID, Int) -> Unit = { _, _ -> }, loading: Boolean = false, careerLoading: Boolean = false,
                           failed: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val look = LocalLook.current
    val density = LocalDensity.current
    val covered = LocalCovered.current
    val root = remember { FocusRequester() }
    val back = remember { FocusRequester() }
    val bio = remember { FocusRequester() }
    val scroll = rememberScrollState()
    // The artwork on the screen as the page opens (the title's page's, from under it): the page's own fades in over it,
    // never over the bare ground
    val frost = LocalFrost.current
    val startArt = remember(person.id) { frost?.art }
    // The page's shade, baked once a theme: the page draws nothing until it is there, never its artwork without it
    val shade = rememberPageShade(look)
    // Its words show once Jellyfin has answered for them, or after a moment with what the face that opened it knew (a
    // title's page's wait), or once Jellyfin has failed: never a name over a blank, its facts and bio popping in
    var waited by remember(person.id) { mutableStateOf(false) }
    LaunchedEffect(person.id) {
        delay(OPEN_WAIT_MS)
        waited = true
    }
    val ready = page != null || waited || failed
    // The words have shown (DetailsPageFrame): what comes after them fades in where it stands ([PagePart])
    var wordsShown by remember(person.id) { mutableStateOf(false) }
    LaunchedEffect(ready) { if (ready) wordsShown = true }
    var filter by remember { mutableStateOf(Filter.ALL) }
    val menus = LocalCardMenus.current
    // What No me interesa put aside leaves Para ver at once (PutAside); what the household has seen (Ya la he visto, Trakt's
    // history) stays, with its tick: someone's page is their work, not a suggestion (the household, 13 December 2026:
    // «marco pelis como vistas, me desaparecen en vez de quedar con la marca de visto»)
    val putAsideVersion = PutAside.version
    val notForMe = remember(putAsideVersion) { PutAside.notForMe(context) }
    val seenAside = remember(putAsideVersion) { PutAside.refs(context) - notForMe }
    // Jellyfin first: the library's titles, then the services' (one entry a title), then what else they did
    val credits = (page?.credits.orEmpty() + career?.library.orEmpty()).distinctBy { it.title.sameTitle() }
    val toWatch = remember(credits, career, notForMe) {
        credits.map { ToWatch.of(it) } + career?.onServices.orEmpty().filter { it.credit.ref !in notForMe }.map { ToWatch.of(it) }
    }
    val elsewhere = career?.elsewhere.orEmpty()
    val movies = toWatch.count { it.kind == Kind.MOVIE } + elsewhere.count { it.ref.kind == Kind.MOVIE }
    val series = toWatch.count { it.kind == Kind.SERIES } + elsewhere.count { it.ref.kind == Kind.SERIES }
    val filters = if (movies > 0 && series > 0) Filter.entries.toList() else emptyList()
    val shown = toWatch.filter { filter.keeps(it.kind) }
    val shownCareer = elsewhere.filter { filter.keeps(it.ref.kind) }
    val logos = career?.logos.orEmpty()
    // The filters' row starts at the one chosen
    val filterFocus = remember(filter, filters.size) { RowFocus(filters.indexOf(filter).coerceAtLeast(0)) }
    // A filter's titles start at their first, as a row entered anew
    val postersFocus = remember(filter) { RowFocus() }
    val careerFocus = remember(filter) { RowFocus() }
    var inFilters by remember { mutableStateOf(false) }
    var inPosters by remember { mutableStateOf(false) }
    var inCareer by remember { mutableStateOf(false) }
    var inBio by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf<ToWatch?>(null) }
    var sheet by remember { mutableStateOf<CareerCredit?>(null) }
    // The sheet gone, the focus back on the title it was opened from, once the sheet has left the page (its focus kept in it)
    var sheetBack by remember { mutableStateOf(false) }
    val name = page?.name?.takeIf { it.isNotEmpty() } ?: person.name
    val overview = page?.overview?.takeIf { it.isNotBlank() }
    // Leer más: the whole bio over the page (FullText), the bio keeping the focus to come back to
    var reading by remember(person.id) { mutableStateOf(false) }
    val readFirst = remember { FocusRequester() }
    var readBack by remember { mutableStateOf(false) }
    LaunchedEffect(readBack) {
        if (!readBack) return@LaunchedEffect
        awaitFrame()
        runCatching { bio.requestFocus() }
        readBack = false
    }
    fun closeReading() {
        reading = false
        readBack = true
    }
    // The page's last row: Para ver's titles, or with none (under a filter too) the rest of their career in its place;
    // under it, the rest of their career when Para ver is there
    val careerFirst = shown.isEmpty() && shownCareer.isNotEmpty()
    val under = shown.isNotEmpty() && shownCareer.isNotEmpty()

    /** The focus back where it was: the filters or a row of titles, Volver while they load. */
    fun focusBack() {
        if (inFilters && filterFocus.restore()) return
        if (inCareer && careerFocus.restore()) return
        if (postersFocus.restore() || careerFocus.restore()) return
        if (runCatching { back.requestFocus() }.getOrDefault(false)) return
        runCatching { root.requestFocus() }
    }
    LaunchedEffect(sheetBack) {
        if (!sheetBack) return@LaunchedEffect
        awaitFrame()
        if (!careerFocus.restore()) focusBack()
        sheetBack = false
    }

    /** OK on a service's title: its app on the TV, on the title's search where it has one (Kodyfin's elsewhere). */
    fun openOutside(on: OnService) {
        scope.launch {
            if (!AppCatalog.openService(context, on.service, on.credit.name)) Out.i("persona: ${on.service.key}'s app did not open")
        }
    }
    /** What the cards' menus do here: a title's page over this one, the player, a service's app. */
    val actions = remember(onOpen, onPlay, career) {
        CardActions(open = onOpen, play = onPlay, outside = { mark, _ ->
            career?.onServices?.firstOrNull { it.credit.ref == mark.ref }?.let(::openOutside)
        })
    }
    // The page takes the focus as it opens, on Volver, so no key reaches the page under it. As its words
    // show, its first title takes it where Para ver is there with them; what comes later never moves it (it used to jump
    // from Volver to the first poster as the page filled)
    LaunchedEffect(Unit) {
        awaitFrame()
        if (!runCatching { back.requestFocus() }.getOrDefault(false)) runCatching { root.requestFocus() }
    }
    // The page itself holding the focus (its words not there yet)
    var onRoot by remember { mutableStateOf(false) }
    var placed by remember(person.id) { mutableStateOf(false) }
    val rail = LocalRail.current
    LaunchedEffect(ready) {
        if (!ready || placed) return@LaunchedEffect
        placed = true
        if (shown.isEmpty() && shownCareer.isEmpty()) return@LaunchedEffect
        repeat(3) {
            awaitFrame()
            // Not once the household has moved on from Volver themselves, to the bio, the filters or the rail
            if (reading || inBio || inFilters || rail?.holds == true) return@LaunchedEffect
            if (postersFocus.restore() || careerFocus.restore()) return@LaunchedEffect
        }
    }
    var wasCovered by remember { mutableStateOf(false) }
    LaunchedEffect(covered) {
        if (covered) {
            wasCovered = true
            return@LaunchedEffect
        }
        if (!wasCovered) return@LaunchedEffect
        wasCovered = false
        // A sheet over the page (a trailer opened from it) gives its own focus back
        if (sheet != null) return@LaunchedEffect
        awaitFrame()
        focusBack()
    }

    // The page's column moves only here: its first view while the focus is in it (Para ver whole in it, by the page's top
    // margin where a name in two lines needs it); with the focus under it, up until the rest of the career shows whole,
    // Para ver's divider then at the page's top if they fit, else its own heading there, as a row lands on Inicio
    var headHeight by remember { mutableIntStateOf(0) }
    var rowsHeight by remember { mutableIntStateOf(0) }
    var underHeight by remember { mutableIntStateOf(0) }
    // A title's sheet opened from the rest of the career keeps the page where it was under it
    val inUnder = under && (inCareer || sheet != null)
    val inRows = inPosters || inFilters || inCareer && !under
    // Where the column goes for the focus, worked out as the page composes: what shows at the screen's foot follows it
    val underAt = with(density) { headHeight + UNDER_TOP.dp.roundToPx() }
    val target = with(density) {
        val top = DetailsPage.PAD_TOP.dp.toPx()
        val bottom = DetailsPage.PAD_BOTTOM.dp.toPx()
        val card = DetailsPage.H.dp.toPx()
        val divider = if (rowsHeight > 0) headHeight - bottom - rowsHeight + DIVIDER_TOP.dp.toPx() else headHeight.toFloat()
        when {
            inUnder && underHeight > 0 -> {
                val need = underAt + underHeight + bottom - card
                if (need <= divider) maxOf(need, divider - top) else underAt - top
            }
            inRows -> headHeight - card
            else -> 0f
        }.roundToInt().coerceAtLeast(0)
    }
    // The rest of the career follows Para ver at the section's gap (CardPage); where only a sliver of it would show at the
    // screen's foot, the page where the focus puts it, it hides there while the focus is above it, and comes as the page
    // moves down to it
    val peeks = headHeight > 0 && with(density) {
        peekUnder(headHeight - target, UNDER_TOP.dp.roundToPx(), DetailsPage.H.dp.roundToPx()) >= PEEK_LEAST.dp.roundToPx()
    }
    val underShown by animateFloatAsState(if (peeks || inUnder) 1f else 0f, Motion.fade(), label = "under")
    // Moved down to the rest of the career with the whole head above the page's top, the head fades away: what was left
    // of it there (Para ver's names) would show behind the bar
    val headAway = headHeight > 0 && with(density) { headHeight - target <= DetailsPage.PAD_TOP.dp.toPx() }
    val headShown by animateFloatAsState(if (headAway) 0f else 1f, Motion.fade(), label = "head")
    // As Inicio's shelves glide: a key pressed again takes the move on from where it is
    LaunchedEffect(target) { scroll.glideTo(target) }

    Box(Modifier
        .fillMaxSize()
        // Covered, nothing of it draws, its ground included; nor before its shade is baked
        .drawWithContent { if (!covered && shade != null) drawContent() }
        .background(look.ground)
        .onPreviewKeyEvent { event ->
            // Before the page shows, OK picks nothing on it: a second OK from the face would close it unseen
            if (!ready && (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter)) {
                return@onPreviewKeyEvent true
            }
            // The sheet over the page takes its own keys
            if (event.type != KeyEventType.KeyDown || sheet != null) return@onPreviewKeyEvent false
            // Leer más's text: Back closes it, back on the bio; Up and Down go on to it, which moves a long text
            if (reading) {
                if (event.key == Key.Back) closeReading()
                return@onPreviewKeyEvent event.key == Key.Back
            }
            if (event.key == Key.Back) {
                onBack()
                true
            } else false
        }
        .onFocusChanged { onRoot = it.isFocused }
        .focusRequester(root)
        .focusable()
    ) {
        // The artwork of the title it came from full screen (else what lay under it), the page over it the whole screen on
        // the kit's scaffold (the household, 13 December 2026): Inicio's shade, the ground deeper as the page moves down to
        // the career
        Page(canvas = { if (from != null) HeroBackdrop(from.backdrop, standIn = from.art, start = startArt) else ArtUnder(0f) },
            moved = { scroll.value }, ready = ready) {
            // Composed late (its shade baked after it opened), its words take the focus from the page itself, on Volver
            LaunchedEffect(Unit) {
                awaitFrame()
                if (onRoot) runCatching { back.requestFocus() }
            }
            // The column scrolls only where the page moves it, never to bring a piece into view itself
            CompositionLocalProvider(LocalBringIntoViewSpec provides NoScroll) {
                CardPage(scroll, UNDER_TOP.dp, underAlpha = { underShown }, head = {
                    Column(Modifier
                        .fillMaxWidth()
                        .onSizeChanged { headHeight = it.height }
                        .graphicsLayer {
                            alpha = headShown
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }
                        .padding(top = PAGE_TOP.dp, bottom = DetailsPage.PAD_BOTTOM.dp)) {
                        // Volver on the page's own line at its top, at the gutter with the page's words: clear of the time
                        // at the top right, Left from it the rail's
                        val label = from?.let { stringResource(R.string.back_to, backTo(it.name, it.year, name)) }
                            ?: stringResource(R.string.sheet_close)
                        BackPill(label, onClick = onBack,
                            modifier = Modifier.padding(start = DetailsPage.PAD_X.dp, bottom = BACK_GAP.dp).focusRequester(back))
                        Row(Modifier.padding(horizontal = DetailsPage.PAD_X.dp)) {
                            Photo(person.photoLarge ?: page?.photo, name)
                            Column(Modifier.weight(1f).padding(start = INFO_GAP.dp)) {
                                // As a title's name on its page, two lines at most
                                var nameLines by remember(name) { mutableIntStateOf(1) }
                                BasicText(name, style = Type.placeTitle.copy(shadow = Cinema.shadow), maxLines = 2,
                                    overflow = TextOverflow.Ellipsis, onTextLayout = { nameLines = it.lineCount })
                                // What they do, when and where they were born, under the name as a title's facts are: their
                                // line kept while the page is unknown, gone only once it says there is nothing to tell
                                val facts = factsOf(page)
                                if (facts != null || page == null) {
                                    Box(Modifier.height(FACTS_H.dp), contentAlignment = Alignment.BottomStart) {
                                        if (facts != null) PagePart(wordsShown) {
                                            BasicText(facts, style = Type.facts.copy(shadow = Cinema.shadow), maxLines = 1,
                                                overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                                // Cut, it ends in "… Leer más" and takes the focus (PlotPanel); its lines run on as one paragraph
                                overview?.let { text ->
                                    PagePart(wordsShown) {
                                        PagePlot(text.lines().filter { it.isNotBlank() }.joinToString(" ") { it.trim() }, Type.plot,
                                            maxLines = if (nameLines > 1) 1 else BIO_LINES, width = BIO_W.dp,
                                            onRead = { reading = true }, requester = bio,
                                            modifier = Modifier.padding(top = PageGrid.HEAD_GAP.dp).onFocusChanged { inBio = it.isFocused })
                                    }
                                }
                            }
                        }
                        // Para ver right under the head (as a title's rows), the loading mark in its place until it comes
                        if (loading || careerLoading || shown.isNotEmpty() || shownCareer.isNotEmpty()) {
                            Column(Modifier.fillMaxWidth().onSizeChanged { rowsHeight = it.height }) {
                                Hairline(Modifier.padding(start = DetailsPage.PAD_X.dp, end = DetailsPage.PAD_X.dp, top = DIVIDER_TOP.dp,
                                    bottom = DIVIDER_BOTTOM.dp))
                                // The row's heading as every row's, its filters by it; else its count and, while the row
                                // has the focus, where the focus stands in it
                                val rowFocus = if (careerFirst) careerFocus else postersFocus
                                val rowCount = if (careerFirst) shownCareer.size else shown.size
                                val rowFocused = if (careerFirst) inCareer else inPosters
                                Row(Modifier.fillMaxWidth().padding(horizontal = DetailsPage.PAD_X.dp).height(ROW_HEADING_H.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    val heading = stringResource(if (careerFirst) R.string.also_career else R.string.to_watch)
                                    if (filters.isNotEmpty()) {
                                        ChipsHeading(heading)
                                        // The focus on a filter applies it
                                        Row(filterFocus.row(Modifier.padding(start = Gaps.PIECES.dp).onFocusChanged { inFilters = it.hasFocus }),
                                            horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp), verticalAlignment = Alignment.CenterVertically) {
                                            filters.forEachIndexed { index, each ->
                                                val label = when (each) {
                                                    Filter.ALL -> stringResource(R.string.filter_all, movies + series)
                                                    Filter.MOVIES -> stringResource(R.string.filter_movies, movies)
                                                    Filter.SERIES -> stringResource(R.string.filter_series, series)
                                                }
                                                SelectChip(label, on = each == filter, onClick = { filter = each },
                                                    modifier = filterFocus.card(index, filters.size), icon = filterIcon(each),
                                                    onFocused = { if (it) filter = each })
                                            }
                                        }
                                    } else {
                                        PageRowHeading(heading, rowFocus, rowCount, rowFocused,
                                            note = if (careerFirst) stringResource(R.string.also_career_note) else countNote(shown))
                                    }
                                }
                                // The posters as a row's under its name (Buscar's, Inicio's), room over them for the focus's zoom;
                                // until they come, glass in their places with the loading mark over them
                                val postersTop = if (filters.isNotEmpty()) POSTERS_TOP_FILTERED else POSTERS_TOP
                                Box(Modifier.fillMaxWidth().padding(top = (postersTop - ROW_HEADING_H).dp)
                                    .heightIn(min = POSTER_CARD_H.dp)) {
                                    val waiting = loading || (careerLoading && shown.isEmpty() && shownCareer.isEmpty())
                                    PosterPlaces(waiting)
                                    LoadingMark(waiting, Modifier.fillMaxWidth().height(CardShape.POSTER.h.dp))
                                    // Come after the page's words (Jellyfin slow, TMDb's part, a filter), they fade in where
                                    // they stand
                                    key(filter) {
                                        if (shown.isNotEmpty()) PagePart(wordsShown) {
                                            ToWatchRow(shown, logos, seenAside, postersFocus,
                                                Modifier.onFocusChanged { inPosters = it.hasFocus },
                                                onFocused = { focused = it },
                                                onOpen = { item ->
                                                    item.credit?.let { onOpen(it.title) } ?: item.outside?.let(::openOutside)
                                                },
                                                // OK held: the card's menu, its focus back on the card as it closes
                                                onMenu = { item ->
                                                    val title = item.credit?.title ?: item.outside?.let { serviceTitle(it, logos) }
                                                    title?.let { menus.title(context, it, MenuAt.ROW, actions, focusBack = { focusBack() }) }
                                                })
                                        } else if (shownCareer.isNotEmpty()) PagePart(wordsShown) {
                                            CareerRow(shownCareer, career?.today.orEmpty(), careerFocus,
                                                Modifier.onFocusChanged { inCareer = it.hasFocus }, onOpen = { sheet = it })
                                        }
                                    }
                                }
                            }
                        } else {
                            LaunchedEffect(Unit) { rowsHeight = 0 }
                            // Jellyfin silent: under the head's divider, a sentence where Para ver would be
                            if (failed) {
                                PagePart(wordsShown) {
                                    Column(Modifier.fillMaxWidth()) {
                                        Hairline(Modifier.padding(start = DetailsPage.PAD_X.dp, end = DetailsPage.PAD_X.dp,
                                            top = DIVIDER_TOP.dp, bottom = DIVIDER_BOTTOM.dp))
                                        EmptyState(stringResource(R.string.shelf_failed), Modifier.padding(start = DetailsPage.PAD_X.dp),
                                            line = stringResource(R.string.person_failed_note))
                                    }
                                }
                            }
                        }
                    }
                }, under = {
                    // Under the page's first view: the rest of their career, from the newest
                    if (under) PagePart(wordsShown) {
                        Column(Modifier.fillMaxWidth().onSizeChanged { underHeight = it.height }) {
                            PageRowHeading(stringResource(R.string.also_career), careerFocus, shownCareer.size, inCareer,
                                Modifier.padding(horizontal = DetailsPage.PAD_X.dp), note = stringResource(R.string.also_career_note))
                            key(filter) {
                                CareerRow(shownCareer, career?.today.orEmpty(), careerFocus,
                                    Modifier.padding(top = (CardShape.POSTER.titleToCards - ROW_HEADING_H).dp)
                                        .onFocusChanged { inCareer = it.hasFocus }, onOpen = { sheet = it })
                            }
                        }
                    } else {
                        LaunchedEffect(Unit) { underHeight = 0 }
                    }
                })
            }
            // What lies under the page's first view, said at its foot while the focus is above it (the dock's caption),
            // where none of it shows there and the page's first view has room for it under Para ver
            if (under) {
                val room = with(density) {
                    headHeight > 0 && !peeks && headHeight - target - DetailsPage.PAD_BOTTOM.dp.roundToPx() +
                        CAPTION_ROOM.dp.roundToPx() <= DetailsPage.H.dp.roundToPx()
                }
                val below by animateFloatAsState(if (inUnder || reading || !room) 0f else 1f, Motion.fade(), label = "below")
                MoreBelow(stringResource(R.string.also_career), Modifier
                    .align(Alignment.BottomCenter)
                    .graphicsLayer { alpha = below })
            }
            AnimatedVisibility(reading, enter = fadeIn(Motion.fade()), exit = fadeOut(Motion.fade())) {
                FullText(name, overview.orEmpty(), first = readFirst, onClose = { closeReading() })
            }
        }
        sheet?.let { open ->
            key(open.ref) {
                CareerSheet(open, name, page?.part, career?.today.orEmpty(),
                    onClose = {
                        sheet = null
                        sheetBack = true
                    })
            }
        }
    }
}

/**
 * The title the page came from as its "← Volver a" names it: whole up to [BACK_LONGEST] letters, else cut after its last
 * word that fits (within the word where the first half holds none) and an ellipsis; with its year where it bears the name
 * of the person on show, so the button never reads as the page itself.
 */
internal fun backTo(prev: String, year: Int?, now: String?): String {
    val title = prev.trim()
    val shown = if (title.length <= BACK_LONGEST) title else {
        val room = title.take(BACK_LONGEST - 1)
        val end = room.lastIndexOf(' ').takeIf { it >= BACK_LONGEST / 2 } ?: room.length
        room.take(end).trimEnd() + "…"
    }
    val same = now != null && title.equals(now.trim(), ignoreCase = true)
    return if (same && year != null) "$shown ($year)" else shown
}

/** The longest a title runs whole in Volver's words. */
private const val BACK_LONGEST = 20

/**
 * The round photo: the face framed in its circle, as Buscar's people are, no ring round it; where there is no photo, their
 * monogram on the night's disc (the kit's PersonPhoto), as everywhere someone shows. The name stands beside it.
 */
@Composable
private fun Photo(photo: String?, name: String) {
    PersonPhoto(photo, name, Server.PERSON_PHOTO, Server.PERSON_PHOTO, Modifier.size(PHOTO.dp).clip(CircleShape))
}

/** "Interpretación · Nació en 1984 · Bilbao, España": what they do most, when and where they were born, their facts. */
@Composable
private fun factsOf(page: PersonPage?): String? {
    page ?: return null
    val part = when (page.part) {
        Part.ACTING -> stringResource(R.string.part_acting)
        Part.DIRECTING -> stringResource(R.string.part_directing)
        Part.WRITING -> stringResource(R.string.part_writing)
        Part.PRODUCTION -> stringResource(R.string.part_production)
        Part.MUSIC -> stringResource(R.string.part_music)
        Part.OTHER, null -> null
    }
    val life = when {
        page.born != null && page.died != null -> "${page.born} – ${page.died}"
        page.born != null -> stringResource(R.string.person_born, page.born)
        else -> null
    }
    return listOfNotNull(part, life, page.place?.takeIf { it.isNotBlank() }).joinToString("  ·  ").ifEmpty { null }
}

/** "5 en Nocte · 2 en tus servicios": where Para ver's titles are, when no filters say how many. */
@Composable
private fun countNote(shown: List<ToWatch>): String? {
    val mine = shown.count { it.credit != null }
    val theirs = shown.size - mine
    return when {
        shown.isEmpty() -> null
        theirs == 0 -> stringResource(R.string.in_nocte, mine)
        mine == 0 -> stringResource(R.string.in_services, theirs)
        else -> stringResource(R.string.in_nocte_and_services, mine, theirs)
    }
}

/**
 * What [item] is to them, and a service's where it is ("en Filmin, según JustWatch · como Ana Ferrán", whose data it is
 * first): its card's line while it has the focus, under it.
 */
@Composable
private fun focusedLine(item: ToWatch): String? {
    // "como Woody", never "como Self": appearing as themselves says no part
    val role = Roles.characterName(item.role).ifEmpty { null }?.let { stringResource(R.string.as_role, it) }
    val where = item.outside?.let { stringResource(R.string.on_service_source, it.service.name) }
    return listOfNotNull(where, role).joinToString(" · ").ifEmpty { null }
}

/** The posters' places in the screen's width: those whole after the page's words begin, and the one its edge cuts. */
private val PLACES = (DetailsPage.W - DetailsPage.PAD_X + CardShape.POSTER.gap) / (CardShape.POSTER.w + CardShape.POSTER.gap) + 1

/**
 * The posters' places while they come, glass of a card's size as Inicio's Todas tile is (Buscar's Para lo que pides too),
 * the last cut at the screen's edge as a row's last poster; it comes and goes with the loading mark over it
 * ([rememberLoadingShown]), so a quick answer shows neither. No rim.
 */
@Composable
private fun PosterPlaces(waiting: Boolean) {
    val shown = rememberLoadingShown(waiting)
    val visible by remember { derivedStateOf { shown.value > 0f } }
    if (!visible) return
    Row(Modifier.wrapContentWidth(Alignment.Start, unbounded = true).padding(start = DetailsPage.PAD_X.dp)
        .graphicsLayer { alpha = shown.value }, horizontalArrangement = Arrangement.spacedBy(CardShape.POSTER.gap.dp)) {
        repeat(PLACES) {
            Spacer(Modifier.size(CardShape.POSTER.w.dp, CardShape.POSTER.h.dp).glass(CardShape.POSTER.radius.dp))
        }
    }
}

/**
 * A row of the standard poster cards from the screen's edge to the other, which cut it (look.md, rule 4); its focused
 * poster kept where the page's words begin, those before it gone past the screen's edge.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun <T> PosterRow(items: List<T>, keyOf: (T) -> String, focus: RowFocus, modifier: Modifier,
                          item: @Composable (index: Int, T, Modifier) -> Unit) {
    val density = LocalDensity.current
    val pivot = remember(density) { RowPivot(with(density) { DetailsPage.PAD_X.dp.toPx() }) }
    val state = rememberLazyListState()
    CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
        LightRow(state = state, modifier = focus.row(modifier.fillMaxWidth(), state),
            contentPadding = PaddingValues(horizontal = DetailsPage.PAD_X.dp),
            horizontalArrangement = Arrangement.spacedBy(CardShape.POSTER.gap.dp)) {
            itemsIndexed(items, key = { _, each -> keyOf(each) }) { index, each -> item(index, each, focus.card(index, items.size)) }
        }
    }
}

/**
 * Para ver: the library's titles, then the services' with the service's logo on them; under each its year and rating
 * ("2022 · ★ 7,8"), a tick on those watched ([Seen]; a service's title by Ya la he visto or Trakt's history, [seen]). OK
 * opens its page or its service's app, OK held its menu.
 */
@Composable
private fun ToWatchRow(shown: List<ToWatch>, logos: Map<Int, String>, seen: Set<TmdbRef>, focus: RowFocus, modifier: Modifier,
                       onFocused: (ToWatch) -> Unit, onOpen: (ToWatch) -> Unit, onMenu: (ToWatch) -> Unit) {
    var lit by remember { mutableIntStateOf(-1) }
    PosterRow(shown, { it.key }, focus, modifier) { index, item, card ->
        val credit = item.credit
        val outside = item.outside
        val line = posterLine(item.year, credit?.title?.rating)
        PosterCard(item.name, if (lit == index) focusedLine(item) ?: line else line, onClick = { onOpen(item) }, card = card,
            onLongClick = { onMenu(item) },
            onFocused = {
                if (it) {
                    lit = index
                    focus.moved(index)
                    onFocused(item)
                } else if (lit == index) lit = -1
            }) {
            if (credit != null) {
                Picture(credit.title.art, Server.POSTER_W, Server.POSTER_H, Modifier.matchParentSize(), coverOf(credit.title))
                // Its tick as its page says it: as this device last set it (a card's menu, a page's button), else in any copy
                if (Seen.of(credit.title)) SeenCorner(26)
            } else if (outside != null) {
                Picture(outside.credit.poster?.let { Tmdb.picture(it, 342) }, Server.POSTER_W, Server.POSTER_H, Modifier.matchParentSize(),
                    coverOf(outside.credit.name, outside.credit.ref.kind, outside.credit.date.take(4).toIntOrNull(),
                        "tmdb:${outside.credit.ref.kind}:${outside.credit.ref.id}"))
                ServiceMark(Services.logoOf(outside.service, logos), outside.service.name,
                    Modifier.padding(start = CARD_MARK_IN.dp, top = CARD_MARK_IN.dp))
                if (outside.credit.ref in seen) SeenCorner(26)
            }
        }
    }
}

/**
 * A title on a service of the household's as a card's menu takes it: TMDb's poster and facts, and where it is, so Mi
 * lista keeps it as Mi lista para todo does.
 */
private fun serviceTitle(on: OnService, logos: Map<Int, String>) = Title(
    id = elsewhereId(on.credit.ref), kind = on.credit.ref.kind, name = on.credit.name,
    year = on.credit.date.take(4).toIntOrNull(), overview = PlotText.shown(on.credit.overview),
    art = on.credit.poster?.let { Tmdb.picture(it, 342) },
    elsewhere = ElsewhereMark(on.credit.ref, on.service.key, on.service.name, Services.logoOf(on.service, logos)))

/**
 * También en su carrera: what else they did that neither the library nor the household's services have, the newest first,
 * quieter than Para ver (the pictures dimmed but the focused one's), each with its year under it; one still to come with
 * Próximamente on it and its date. OK opens its sheet (PersonaFicha).
 */
@Composable
private fun CareerRow(titles: List<CareerCredit>, today: String, focus: RowFocus, modifier: Modifier, onOpen: (CareerCredit) -> Unit) {
    val locale = LocalContext.current.resources.configuration.locales[0]
    val pattern = stringResource(R.string.short_date_pattern)
    val format = remember(pattern, locale) { DateTimeFormatter.ofPattern(pattern, locale) }
    val upcomingWord = stringResource(R.string.chip_upcoming)
    var lit by remember { mutableIntStateOf(-1) }
    PosterRow(titles, { "${it.ref.kind}:${it.ref.id}" }, focus, modifier) { index, credit, card ->
        val upcoming = credit.date > today
        val sub = if (upcoming) runCatching { LocalDate.parse(credit.date).format(format).replace(".", "") }.getOrNull()
            else credit.date.take(4).ifEmpty { null }
        // Lit with the focus as the focus comes (its timing and easing)
        val p = cinemaFocus(lit == index)
        PosterCard(credit.name, sub, onClick = { onOpen(credit) }, card = card,
            onFocused = {
                if (it) {
                    lit = index
                    focus.moved(index)
                } else if (lit == index) lit = -1
            }) {
            Box(Modifier.matchParentSize().graphicsLayer { alpha = CAREER_DIM + (1f - CAREER_DIM) * p.value }) {
                Picture(credit.poster?.let { Tmdb.picture(it, 342) }, Server.POSTER_W, Server.POSTER_H, Modifier.matchParentSize(),
                    coverOf(credit.name, credit.ref.kind, credit.date.take(4).toIntOrNull(), "tmdb:${credit.ref.kind}:${credit.ref.id}"))
            }
            if (upcoming) ArtChip(upcomingWord, Modifier.align(Alignment.BottomCenter).padding(bottom = CARD_MARK_IN.dp))
        }
    }
}

/** The rest of the career's pictures but the focused one's: quieter than Para ver's. */
private const val CAREER_DIM = .62f

/** A filter's icon, as a grid's chips have theirs: every chip an icon and a word (the household, 14 December 2026). */
private fun filterIcon(filter: Filter): ImageVector = when (filter) {
    Filter.ALL -> Icons.list
    Filter.MOVIES -> Icons.film
    Filter.SERIES -> Icons.tv
}
