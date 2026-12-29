package com.nocte.tv.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.NocteApp
import com.nocte.tv.apps.AppCatalog
import com.nocte.tv.daily.ComingDay
import com.nocte.tv.daily.DailyKeeper
import com.nocte.tv.daily.Upcoming
import com.nocte.tv.jellyfin.Coming
import com.nocte.tv.jellyfin.ElsewhereMark
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.MyList
import com.nocte.tv.jellyfin.PlotText
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.jellyfin.elsewhereId
import com.nocte.tv.jellyfin.sameTitle
import com.nocte.tv.music.Artist
import com.nocte.tv.music.MusicHub
import com.nocte.tv.music.MusicItem
import com.nocte.tv.music.MusicSaved
import com.nocte.tv.music.MusicSavedKept
import com.nocte.tv.music.MyMusicKind
import com.nocte.tv.music.Podcast
import com.nocte.tv.music.PodcastEpisode
import com.nocte.tv.music.PodcastStore
import com.nocte.tv.music.Song
import com.nocte.tv.music.Station
import com.nocte.tv.services.CareerKeeper
import com.nocte.tv.services.Elsewhere
import com.nocte.tv.services.MyListDates
import com.nocte.tv.services.ProviderLogos
import com.nocte.tv.services.SavedTitle
import com.nocte.tv.services.SavedTitles
import com.nocte.tv.services.Service
import com.nocte.tv.services.Services
import com.nocte.tv.services.Whereabouts
import com.nocte.tv.tmdb.Tmdb
import com.nocte.tv.ui.look.ArtUnder
import com.nocte.tv.ui.look.CARD_WORDS_GAP
import com.nocte.tv.ui.look.CardBar
import com.nocte.tv.ui.look.CardShape
import com.nocte.tv.ui.look.CardWords
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.LiftCard
import com.nocte.tv.ui.look.LightRow
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageEmpty
import com.nocte.tv.ui.look.PageEyebrow
import com.nocte.tv.ui.look.PageFailed
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.PageLoading
import com.nocte.tv.ui.look.PlayingBars
import com.nocte.tv.ui.look.PosterCard
import com.nocte.tv.ui.look.RowHeading
import com.nocte.tv.ui.look.RowPivot
import com.nocte.tv.ui.look.ScreenLayer
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.TAG_ICON
import com.nocte.tv.ui.look.TagFace
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.homeShadeOpen
import com.nocte.tv.ui.look.shelfCardHeight
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Mi lista's places, in board pixels: a page of the kit's (look.md 14), its posters at Inicio's size (CardShape: the
// board's 200x300 were «pequeñas de ver», the user, 9 December 2026)
/** The head's line: the focused title's plot, two lines at most. */
private const val HEAD_LINES = 2
/**
 * The head's foot (Mi lista, the focused title's name and its plot's two lines, [HEAD_LINES]): the rows going up go
 * under it, fading away.
 */
private val LIST_CLIP = PageGrid.headBottom(first = true, line = true) + (HEAD_LINES - 1) * PageGrid.LINE_H
/**
 * The first row's heading, a shelf's gap under the head, as under a hero (it tells the focused title: the plot is not
 * the row's); the focused row's heading settles here.
 */
private val LIST_TOP = LIST_CLIP + PageGrid.SHELF_GAP
/** From a row's heading to its posters, room for a focused one's zoom and ring (Inicio's poster rows). */
private val LIST_TITLE_TO_CARDS = CardShape.POSTER.titleToCards
/** From a row's heading to the next one's: its posters with their words (ShelfCard's), and the room under a row. */
private val LIST_ROW = LIST_TITLE_TO_CARDS + shelfCardHeight(CardShape.POSTER) + Space.S40
/** The gap between a row's posters. */
private val LIST_GAP = CardShape.POSTER.gap
/** A row of music: Música's cards, each with its name and its line under it (CardWords), and Inicio's room under a row. */
private val LIST_MUSIC_ROW = MUSIC_TITLE_TO_CARDS + shelfCardHeight(CardShape.MUSIC) + Space.S40

/**
 * What the page's head says of the focused card: its [name] and its [line] (a title's plot, a card of music's line), and a
 * title's [logo] in its name's place where it has one.
 */
private class ListHead(val key: String, val name: String, val line: String?, val logo: String? = null)

/** Mi lista as last heard: drawn at once as the place opens again, while it asks once more. */
private object MyListCache {
    @Volatile
    var last: MyList? = null
}

internal sealed interface ListLoad {
    data object Loading : ListLoad
    data object NotConfigured : ListLoad
    data object Failed : ListLoad
    data class Ready(val list: MyList) : ListLoad
}

/** A row of Mi lista: Jellyfin's titles (Películas, Series), or a kind of the music kept on the device. */
private sealed interface ListRow {
    val key: String
    @get:StringRes val label: Int
    /** From its title to the next row's. */
    val height: Int
}

private class TitleRow(override val key: String, @StringRes override val label: Int, val titles: List<Title>) : ListRow {
    override val height get() = LIST_ROW
}

/** A row of music (Emisoras, Álbumes, Listas, Artistas, Pódcasts): Música's cards, a row of Música's height. */
private class MusicListRow(kind: MyMusicKind, val items: List<MusicItem>) : ListRow {
    override val key = "music-${kind.name.lowercase()}"
    override val label = when (kind) {
        MyMusicKind.STATIONS -> R.string.radio_stations
        MyMusicKind.ALBUMS -> R.string.music_albums
        MyMusicKind.PLAYLISTS -> R.string.mylist_playlists
        MyMusicKind.ARTISTS -> R.string.music_artists
        MyMusicKind.PODCASTS -> R.string.podcast_row
    }
    override val height get() = LIST_MUSIC_ROW
}

/**
 * Mi lista (docs/redesign: MiLista): the household's favourites, Películas and then Series, the last saved
 * first by the dates Nocte keeps ([MyListDates]: Kodyfin's, brought over, then the heart's), under a hero
 * that tells the focused title once it rests, as Inicio's; after them, its titles from elsewhere that
 * Nocte or a service of theirs has (Mi lista para todo). Down to Series brings it up to Películas'
 * place, Películas fading away. Then the music kept on the device (music/MusicSaved.kt), a row for each
 * kind: OK on a station puts it on, on the rest opens its page of Música over Mi lista ([onMusic]).
 */
@Composable
fun MiListaScreen(refresh: Int, onOpen: (Title) -> Unit, onPlay: (UUID, Int) -> Unit, onPlace: (Place) -> Boolean,
                  onBack: () -> Unit, onMusic: (MusicItem) -> Unit = {}) {
    val context = LocalContext.current
    val load by produceState(MyListCache.last?.let { ListLoad.Ready(it) } ?: ListLoad.Loading, refresh) {
        val server = NocteApp.of(context).server()
        if (server == null) {
            value = ListLoad.NotConfigured
            return@produceState
        }
        val started = System.nanoTime()
        val heard = withContext(Dispatchers.IO) {
            runCatching {
                val list = server.myList(MyListDates.read(context))
                // A listing that saw every favourite: the record learns which ones there are (Kodyfin's synced)
                val dates = if (list.whole) MyListDates.synced(context, list.ids) else MyListDates.read(context)
                withElsewhere(context, server, list, dates)
            }
        }
        heard.onSuccess { list ->
            val elsewhere = (list.movies + list.series).count { it.elsewhere != null }
            Out.i("milista: ${list.movies.size} films, ${list.series.size} series ($elsewhere on services) in " +
                "${(System.nanoTime() - started) / 1_000_000} ms")
            MyListCache.last = list
            value = ListLoad.Ready(list)
        }.onFailure {
            if (it is CancellationException) throw it
            Out.failure("milista: Jellyfin failed", it)
            // What was on show stays; only an empty page says so, in the household's words (the log keeps why)
            if (value !is ListLoad.Ready) value = ListLoad.Failed
        }
    }
    LaunchedEffect(Unit) {
        val server = NocteApp.of(context).server() ?: return@LaunchedEffect
        launch { Seen.refresh(server) }
        Freshness.refresh(server)
    }
    MiListaContent(load, onOpen, onPlace, onBack, onPlay, onMusic)
}

/**
 * Mi lista's titles from elsewhere (Mi lista para todo) mixed in as Kodyfin's mylist.mixed did, Jellyfin's
 * first: one the library has since joins the favourites as its own card, at the date it was saved where no
 * date of the favourites' record ([dates]) says otherwise, the last saved first; after the library's, one a
 * service of theirs has (the daily look, [Elsewhere]) as that service's, TMDb's poster with its logo, the
 * last saved first; the others unseen until one has them. One entry a title.
 */
private suspend fun withElsewhere(context: Context, server: Server, list: MyList, dates: Map<String, Long>): MyList {
    val saved = SavedTitles.all(context)
    if (saved.isEmpty()) return list
    val index = DailyKeeper.index(context)
    val where = Elsewhere.read(context)
    val chosen = CareerKeeper.mine(context).first
    val logos = ProviderLogos.kept(context)
    val ids = saved.mapNotNull { title -> index?.find(title.ref)?.let { title.ref to it } }.toMap()
    val library = runCatching { server.titles(ids.values.distinct()) }.getOrDefault(emptyList()).associateBy { it.id }
    val since = saved.mapNotNull { title -> ids[title.ref]?.let { library[it] }?.let { it to title.savedAt / 1000 } }
    val known = HashMap(dates)
    for ((title, at) in since) {
        val id = MyListDates.key(title.id.toString())
        if ((known[id] ?: 0L) == 0L) known[id] = at
    }
    fun libraryRow(kind: Kind, favourites: List<Title>) =
        MyListDates.ordered(favourites + since.map { it.first }.filter { it.kind == kind }, known) { it.id.toString() }
            .distinctBy { it.sameTitle() }
    val movies = libraryRow(Kind.MOVIE, list.movies)
    val series = libraryRow(Kind.SERIES, list.series)
    val seen = (movies + series).mapTo(HashSet()) { it.sameTitle() }
    val more = saved.filter { title -> ids[title.ref]?.let { library[it] } == null }.mapNotNull { title ->
        val at = where[title.ref] ?: return@mapNotNull null
        val service = chosen.firstOrNull { it.key == at.where } ?: return@mapNotNull null
        elsewhereTitle(title, at, service, logos)
    }.filter { seen.add(it.sameTitle()) }
    return list.copy(movies = movies + more.filter { it.kind == Kind.MOVIE }, series = series + more.filter { it.kind == Kind.SERIES })
}

/**
 * Mi lista on Inicio (the household, 28 December 2026): the page's titles in one row, by the page's rules (a library
 * switched off leaves; from elsewhere only what a service of theirs has, so only what the household can watch), Jellyfin's
 * first, the last saved first, then the services'. Asked as Inicio lists its rows, a request for the films and one for the
 * series, as the page asks.
 */
internal object MyListRow {
    /** The cards the row shows at most; the rest wait in Mi lista. */
    const val SHOWN = 20

    suspend fun titles(context: Context, server: Server): List<Title> {
        val dates = MyListDates.read(context)
        val list = withElsewhere(context, server, server.myList(dates), dates)
        return of(list.movies + list.series, dates)
    }

    /** [titles] as the row shows them: Jellyfin's by the date each was saved ([dates]), then the services'. */
    fun of(titles: List<Title>, dates: Map<String, Long>): List<Title> {
        val mine = MyListDates.ordered(titles.filter { it.elsewhere == null }, dates) { it.id.toString() }
        return (mine + titles.filter { it.elsewhere != null }).take(SHOWN)
    }
}

/** A title from elsewhere as Mi lista draws it: TMDb's poster, backdrop and facts, and where it is. */
private fun elsewhereTitle(saved: SavedTitle, at: Whereabouts, service: Service, logos: Map<Int, String>) = Title(
    id = elsewhereId(saved.ref),
    kind = saved.ref.kind, name = saved.name, year = saved.date.take(4).toIntOrNull(), minutes = at.minutes,
    rating = at.rating, genres = at.genres.take(2), overview = PlotText.shown(at.overview),
    backdrop = at.backdrop?.let { Tmdb.picture(it, 1280) }, art = saved.poster?.let { Tmdb.picture(it, 342) },
    elsewhere = ElsewhereMark(saved.ref, service.key, service.name, Services.logoOf(service, logos)))

/**
 * Whether Mi lista still holds [title] as this device last set it ([Marked]): a favourite taken out, or a title from
 * elsewhere taken from the device's list, leaves at once; the next listing is Jellyfin's.
 */
private fun stillListed(title: Title): Boolean {
    val mark = title.elsewhere ?: return Marked.favourite(title.id) != false
    return Marked.saved(mark.ref) != false
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MiListaContent(load: ListLoad, onOpen: (Title) -> Unit, onPlace: (Place) -> Boolean, onBack: () -> Unit,
                            onPlay: (UUID, Int) -> Unit = { _, _ -> }, onMusic: (MusicItem) -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val look = LocalLook.current
    val density = LocalDensity.current
    val covered = LocalCovered.current
    val menus = LocalCardMenus.current
    val nowPlaying = LocalNowPlaying.current
    val list = (load as? ListLoad.Ready)?.list
    LaunchedEffect(Unit) { MusicSaved.load(context) }
    // Jellyfin's rows, then the music kept on the device, a row for each kind. The music comes once Jellyfin has answered
    // (or could not, or is not set up), so Jellyfin's rows never come in over it; a title or an item taken out with its
    // card's menu, or its page's heart, leaves its row at once ([Marked], MusicSaved)
    val waiting = load is ListLoad.Loading
    val rows by remember(list, waiting) {
        derivedStateOf {
            val titles = if (list == null) emptyList() else listOfNotNull(
                TitleRow("movies", R.string.place_movies, list.movies.filter(::stillListed)).takeIf { it.titles.isNotEmpty() },
                TitleRow("series", R.string.place_series, list.series.filter(::stillListed)).takeIf { it.titles.isNotEmpty() },
            )
            val music = if (waiting) emptyList()
                else MusicSavedKept.byKind(MusicSaved.items.map { it.first }, PodcastStore.followed.map { it.first })
                    .map { (kind, items) -> MusicListRow(kind, items) }
            titles + music
        }
    }
    // Each row's top under the first row's: a row of music is lower than one of posters
    val tops = remember(rows) { rows.runningFold(0) { top, row -> top + row.height } }
    val rowFocus = remember { HashMap<String, RowFocus>() }
    val root = remember { FocusRequester() }
    // The focused row by its key, so a row that leaves above it (Series emptied) keeps the focus where it is; one that leaves
    // with the focus in it (its last card taken out) gives it to the row now in its place, else to the last
    var focusedKey by remember { mutableStateOf<String?>(null) }
    var focusedAt by remember { mutableIntStateOf(0) }
    fun focusedIndex(): Int =
        rows.indexOfFirst { it.key == focusedKey }.takeIf { it >= 0 } ?: focusedAt.coerceIn(0, maxOf(rows.lastIndex, 0))
    val focusedRow = focusedIndex()
    // A title or a card of music
    var focusedCard by remember { mutableStateOf<Any?>(null) }
    var restedCard by remember { mutableStateOf<Any?>(null) }
    var holding by remember { mutableStateOf(false) }
    var onRoot by remember { mutableStateOf(false) }

    /** The focus back on the card its row was left on; on the page itself while it has no cards. */
    fun focusBack() {
        val row = rows.getOrNull(focusedIndex())
        if (row == null || rowFocus[row.key]?.restore() != true) runCatching { root.requestFocus() }
    }

    // The focus is always somewhere here while the page is on top: on the first card as soon as it is composed (a list
    // heard before shows it on the first frame), the page itself holding the keys only while it has no cards, never in
    // between; back where it was as a page over it closes, or when a reload took its card. Not while a card's menu has
    // it: the menu gives it back as it closes
    val menuShown = menus.shown != null
    // Not while the rail holds the focus (Left at the page's edge): Right gives it back to the piece it came from
    val railHolds = LocalRail.current?.holds == true
    LaunchedEffect(holding, onRoot, covered, rows, menuShown, railHolds) {
        if (covered || menuShown || railHolds || (holding && !(onRoot && rows.isNotEmpty()))) return@LaunchedEffect
        repeat(if (rows.isEmpty()) 1 else 3) {
            awaitFrame()
            val row = rows.getOrNull(focusedIndex())
            if (row != null && rowFocus[row.key]?.restore() == true) return@LaunchedEffect
        }
        if (!onRoot) runCatching { root.requestFocus() }
    }
    // The hero tells the first card at once, then a card only once the focus rests on it (Inicio's rule)
    LaunchedEffect(focusedCard) {
        if (restedCard != null) delay(HERO_REST_MS)
        restedCard = focusedCard
    }
    val subject = restedCard ?: focusedCard
    val title = subject as? Title
    val music = subject as? MusicItem
    // Próximamente's line on a followed series' hero (Kodyfin's), as the day's list holds it
    val coming by produceState(emptyMap<UUID, Coming>()) {
        value = withContext(Dispatchers.IO) { DailyKeeper.upcoming(context)?.series?.toMap().orEmpty() }
    }
    // The rows move only here: the focused one's heading to the first row's place, in one decelerating glide ([Landing]);
    // with Menos animaciones at once, the rows coming up in a short fade. They are drawn from the focused row's place, so a
    // row that leaves above it never moves it
    val landing = rememberLanding()
    /** The focus goes to the row at [index]: it glides from where it is now to the first row's place. */
    fun land(index: Int) {
        val from = focusedIndex()
        if (index == from) return
        landing.land(tops.getOrElse(index) { 0 } - (tops.getOrElse(from) { 0 } - landing.shift))
    }
    val pivotSpec = remember(density) { RowPivot(with(density) { GUTTER.dp.toPx() }) }
    /** OK on a title from elsewhere opens its service's app (Kodyfin's elsewhere); a card's menu does the same. */
    fun openOutside(title: Title) {
        val service = title.elsewhere?.let { Services.of(it.service) } ?: return
        scope.launch {
            if (!AppCatalog.openService(context, service, title.name)) Out.i("milista: ${service.key}'s app did not open")
        }
    }
    val actions = remember(onOpen, onPlay) {
        CardActions(open = onOpen, play = onPlay, outside = { mark, name -> openOutside(Title(elsewhereId(mark.ref),
            mark.ref.kind, name, elsewhere = mark)) })
    }
    /** OK on a card of music: a station on air (Sonando ahora over Mi lista), else its page of Música over Mi lista. */
    fun openMusic(item: MusicItem) {
        if (item is Station) {
            // The one that plays already: Sonando ahora, as it is
            if (MusicHub.station?.id != item.id || MusicHub.stationFailed) MusicHub.playStation(context, item)
            nowPlaying()
        } else onMusic(item)
    }

    // A page of rows on the kit's scaffold (look.md 14): the focused title's artwork full screen, or a card of music's own
    // light (Música's), each fading over the other, under the theme's ground and the shelves' darker scrim; each card says
    // its name and its line under it. With nothing to tell (an empty list, Jellyfin's first answer), what lay under it,
    // dimmed as under Buscar; it fades away as the first card's picture comes
    Page(Modifier
        .drawWithContent { if (!covered) drawContent() }
        .background(look.ground)
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                // Back as on every page of rows: from anywhere (another row, a card along) to the first row's
                // first title, the rows back at their top; from there (or with nothing in it), out
                Key.Back -> {
                    val first = rows.firstOrNull()
                    backOnRows(atStart = first == null || (focusedIndex() == 0 && rowFocus[first.key]?.atHome != false &&
                        holding && !onRoot),
                        toStart = { first != null && rowFocus.getOrPut(first.key) { RowFocus() }.home() }, out = onBack)
                    true
                }
                else -> false
            }
        }
        .onFocusChanged {
            holding = it.hasFocus
            onRoot = it.isFocused
        }
        .focusRequester(root)
        .focusable(), canvas = {
        val bare by animateFloatAsState(if (subject == null) 1f else 0f, Motion.fade(), label = "under")
        if (bare > 0f) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                alpha = bare
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }) { ArtUnder(SHEET_DIM) }
        }
        HeroBackdrop(title?.backdrop, standIn = title?.art)
        Ambient(music?.cover, Modifier.fillMaxSize(), outside = music?.outside == true)
        ScreenLayer(remember(look) { homeShadeOpen(look) })
    }, shade = false) {
        // The page's head tells the title the focus rests on, as Juegos' does, fading from one to the next (the household's
        // rule, 13 December 2026: the plot stays in view): «Mi lista» over its name and its plot, two lines at most; a card
        // of music, its name and its line. With nothing to tell (Jellyfin's first answer, an empty list, no Jellyfin), the
        // place's name alone, as every place has it, the kit's sentence or its loader where its content comes, under it
        // (look.md 11: never a blank)
        val place = stringResource(Place.MY_LIST.label)
        val told = title?.let { ListHead(it.id.toString(), it.name, plotOf(it), it.logo) }
            ?: music?.let { ListHead(it.key.toString(), it.title, it.shownLine()) }
        val heads = remember { HashMap<String, ListHead>() }
        if (told != null) heads[told.key] = told
        FadeSwap(told?.key ?: "") { shown ->
            val head = heads[shown]
            if (head == null) PageHead(place)
            else PageHead(head.name, first = { PageEyebrow(place) }, line = head.line, lines = HEAD_LINES, logo = head.logo)
        }

        // Jellyfin's word only where nothing else shows: the music kept on the device shows without it
        if (rows.isEmpty()) when (load) {
            is ListLoad.NotConfigured -> PageEmpty(stringResource(R.string.no_jellyfin),
                line = stringResource(R.string.no_jellyfin_line), icon = Icons.heart)
            is ListLoad.Failed -> PageFailed(stringResource(R.string.shelf_failed))
            is ListLoad.Ready -> PageEmpty(stringResource(R.string.mylist_empty),
                line = stringResource(R.string.mylist_empty_note), icon = Icons.heart)
            else -> Unit
        }
        // Jellyfin's first answer (a list heard before shows at once): the kit's loader where the first row comes
        PageLoading(waiting, Modifier.size(ROW_SPAN.dp, LIST_ROW.dp))

        // The rows, under the page's head: one going up goes under it, fading away
        Box(Modifier
            .fillMaxWidth()
            .offset(y = LIST_CLIP.dp)
            .height((PageGrid.H - LIST_CLIP).dp)
            .clipToBounds()) {
        Box(Modifier
            .fillMaxWidth()
            .offset(y = (LIST_TOP - LIST_CLIP).dp)
            .graphicsLayer {
                translationY = -(tops.getOrElse(focusedRow) { 0 } - landing.shift).dp.toPx()
                alpha = landing.fade.value
            }) {
            rows.forEachIndexed { index, row ->
                key(row.key) {
                    val focus = rowFocus.getOrPut(row.key) { RowFocus() }
                    Box(Modifier.offset(y = tops[index].dp)) {
                        Faded(shown = focusedRow <= index) {
                            when (row) {
                                is TitleRow -> ListRowView(row, coming, pivotSpec, focus, focusedRow == index,
                                    onFocused = { card, title ->
                                        land(index)
                                        focusedKey = row.key
                                        focusedAt = index
                                        focusedCard = title
                                    },
                                    onClick = { title ->
                                        if (title.elsewhere?.let { Services.of(it.service) } == null) onOpen(title) else openOutside(title)
                                    },
                                    // OK held: the card's menu, its focus back on the card as it closes
                                    onLongClick = { title ->
                                        menus.title(context, title, MenuAt.MY_LIST, actions, focusBack = { focusBack() })
                                    })
                                is MusicListRow -> ListMusicRowView(row, pivotSpec, focus, focusedRow == index,
                                    onFocused = { card, item ->
                                        land(index)
                                        focusedKey = row.key
                                        focusedAt = index
                                        focusedCard = item
                                    },
                                    onClick = ::openMusic,
                                    // OK held: Abrir or Escuchar, and Quitar de Mi lista (the focus to the card now in its place)
                                    onLongClick = { item ->
                                        menus.music(context, item, open = { openMusic(item) }, focusBack = { focusBack() })
                                    })
                            }
                        }
                    }
                }
            }
        }
        }

    }
}

/**
 * A row's heading, every row's ([RowHeading]): its name, and after it how many it holds, or, while it
 * has the focus, which of them is focused ("3 de 7"); a row of one keeps saying how many.
 */
@Composable
private fun ListRowTitle(label: String, count: Int, at: Int?) {
    RowHeading(label, Modifier.padding(start = GUTTER.dp).headingLine(), note = count.toString().takeIf { at == null || count < 2 },
        at = at, of = count)
}

/** A row of Mi lista: its name and how many, then its posters (docs/redesign: MiLista's .rt; the posters Inicio's 288x432). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListRowView(row: TitleRow, coming: Map<UUID, Coming>, pivot: BringIntoViewSpec, focus: RowFocus, focused: Boolean,
                        onFocused: (Int, Title) -> Unit, onClick: (Title) -> Unit, onLongClick: (Title) -> Unit) {
    Box(Modifier.fillMaxWidth().height(LIST_ROW.dp)) {
        ListRowTitle(stringResource(row.label), row.titles.size, focus.current.takeIf { focused })
        val rowState = rememberLazyListState()
        CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
            LightRow(state = rowState,
                modifier = Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true)
                    .offset(y = (LIST_TITLE_TO_CARDS - LIFT_ROOM_TOP).dp).then(focus.row(list = rowState)),
                contentPadding = PaddingValues(start = GUTTER.dp, end = GUTTER.dp, top = LIFT_ROOM_TOP.dp, bottom = LIFT_ROOM_BOTTOM.dp),
                horizontalArrangement = Arrangement.spacedBy(LIST_GAP.dp),
            ) {
                itemsIndexed(row.titles, key = { _, title -> title.id }) { index, title ->
                    ListPoster(title, coming, Modifier.animateItem(fadeInSpec = null, placementSpec = Motion.glide(), fadeOutSpec = Motion.fade())
                        .leavingFade(rowState, index, LIST_GAP.dp), focus.card(index, row.titles.size),
                        { onFocused(index, title) }, { onClick(title) }, { onLongClick(title) })
                }
            }
        }
    }
}

/**
 * A row of Mi lista's music: its name and how many, then Música's cards (a station's logo whole, an artist round, a
 * podcast's artwork), the newest first, at Música's size and gaps.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListMusicRowView(row: MusicListRow, pivot: BringIntoViewSpec, focus: RowFocus, focused: Boolean,
                             onFocused: (Int, MusicItem) -> Unit, onClick: (MusicItem) -> Unit, onLongClick: (MusicItem) -> Unit) {
    Box(Modifier.fillMaxWidth().height(LIST_MUSIC_ROW.dp)) {
        ListRowTitle(stringResource(row.label), row.items.size, focus.current.takeIf { focused })
        val rowState = rememberLazyListState()
        CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
            LightRow(state = rowState,
                modifier = Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true)
                    .offset(y = (MUSIC_TITLE_TO_CARDS - LIFT_ROOM_TOP).dp).then(focus.row(list = rowState)),
                contentPadding = PaddingValues(start = GUTTER.dp, end = GUTTER.dp, top = LIFT_ROOM_TOP.dp, bottom = LIFT_ROOM_BOTTOM.dp),
                horizontalArrangement = Arrangement.spacedBy(MUSIC_GAP.dp),
            ) {
                itemsIndexed(row.items, key = { _, item -> item.key }) { index, item ->
                    ListMusicCard(item, focus.card(index, row.items.size),
                        Modifier.animateItem(fadeInSpec = null, placementSpec = Motion.glide(), fadeOutSpec = Motion.fade())
                            .liftedItem().leavingFade(rowState, index, MUSIC_GAP.dp),
                        onFocused = { onFocused(index, item) }, onClick = { onClick(item) }, onLongClick = { onLongClick(item) })
                }
            }
        }
    }
}

/**
 * A poster of Mi lista, Inicio's: in its corner a service's logo on a title from elsewhere, else the tick of a title
 * watched; the bar of a film begun (every card's). What is new in a series is the spotlight's to say. Taken out of the
 * list (its menu, its page's heart), it takes the focus no more while it fades away, so the focus given back goes to
 * the card now in its place.
 */
@Composable
private fun ListPoster(title: Title, coming: Map<UUID, Coming>, modifier: Modifier, card: Modifier, onFocused: () -> Unit,
                       onClick: () -> Unit, onLongClick: () -> Unit) {
    // Watched as its page says it ([Seen]); a watched mark set here (a card's menu) cleared the resume point in Jellyfin,
    // and a film watched shows its tick, not a bar (as the grids')
    val seen = Seen.of(title)
    val progress = title.progress.takeIf { Marked.played(title.id) == null && !seen }
    val listed = stillListed(title)
    // Under it its name, and what comes of a series the household follows (its next episode, by the series' ids), else
    // its year and rating
    val next = title.coming ?: coming[title.id]?.takeIf { title.elsewhere == null && title.kind == Kind.SERIES }
    val line = next?.let { comingCardLine(it) } ?: posterLine(title.year, title.rating)
    PosterCard(title.name, line, onClick, modifier, card = card.focusProperties { canFocus = listed }, onLongClick = onLongClick,
        onFocused = { if (it) onFocused() }) {
        Picture(title.art, Server.POSTER_W, Server.POSTER_H, Modifier.matchParentSize(), coverOf(title))
        val elsewhere = title.elsewhere
        if (seen && elsewhere == null) {
            Spacer(Modifier.matchParentSize().drawBehind { seenMark() })
        }
        if (progress != null) CardBar(progress)
        // A title from elsewhere carries its service's logo at its top left
        elsewhere?.let { ServiceMark(it.logo, it.serviceName, Modifier.padding(start = CARD_MARK_IN.dp, top = CARD_MARK_IN.dp)) }
    }
}

/**
 * What comes of a series on its card's line, short enough for a poster's width: what it is and its day («Nuevo episodio ·
 * mañana», «Nueva temporada · 16 dic»), in Inicio's words for it and Próximamente's chip's day.
 */
@Composable
private fun comingCardLine(coming: Coming): String {
    val kind = stringResource(when {
        // A film's release, or a series' first episode
        coming.season <= 0 || (coming.season == 1 && coming.opensSeason) -> R.string.upcoming_premiere
        coming.opensSeason -> R.string.upcoming_season
        else -> R.string.upcoming_episode
    })
    val months = stringArrayResource(R.array.months_short)
    val day = when (val spoken = Upcoming.spoken(coming.day, LocalDate.now().toEpochDay())) {
        ComingDay.Today -> stringResource(R.string.upcoming_today)
        ComingDay.Tomorrow -> stringResource(R.string.upcoming_tomorrow)
        is ComingDay.Weekday -> stringResource(R.string.upcoming_chip_date, spoken.date.dayOfMonth, months[spoken.date.monthValue - 1])
        is ComingDay.Date -> stringResource(R.string.upcoming_chip_date, spoken.date.dayOfMonth, months[spoken.date.monthValue - 1])
        is ComingDay.Year -> spoken.year.toString()
        ComingDay.Unknown -> null
    }
    return listOfNotNull(kind, day).joinToString(" · ")
}

/**
 * A card of Mi lista's music, Música's (MusicCard: a station's logo whole, an artist round, a podcast's artwork, an episode
 * begun with its bar, the mark of what plays), its name and its line under it in every card's words (CardWords). Taken out
 * of the list, it takes the focus no more while it fades away.
 */
@Composable
private fun ListMusicCard(item: MusicItem, focus: Modifier, modifier: Modifier, onFocused: () -> Unit, onClick: () -> Unit,
                          onLongClick: () -> Unit) {
    val look = LocalLook.current
    val shape = when (item) {
        is Artist -> CardShape.MUSIC_ARTIST
        is PodcastEpisode -> CardShape.MUSIC_EPISODE
        else -> CardShape.MUSIC
    }
    val playing = (item is Song && MusicHub.current?.id == item.id) || (item is Station && MusicHub.station?.id == item.id) ||
        (item is Podcast && MusicHub.episode?.podcast?.id == item.id) || (item is PodcastEpisode && item.plays())
    var focused by remember { mutableStateOf(false) }
    val lit by cinemaFocus(focused)
    Column(modifier.width(shape.w.dp).onFocusChanged { focused = it.hasFocus }) {
        val kept = MusicSaved.has(item)
        LiftCard(shape, onClick = onClick, modifier = focus.focusProperties { canFocus = kept }, onFocused = onFocused,
            onLongClick = onLongClick, art = {
            when (item) {
                is Station -> StationCover(item, 260, it, shape.radius.dp)
                is Podcast -> MusicCover(item.cover, 260, it, fallback = Icons.mic, outside = item.outside)
                is PodcastEpisode -> EpisodePicture(item.cover, EPISODE_PICTURE, it)
                // An artist with no photo (one opened from a song's name) shows a person, not a note
                else -> MusicCover(item.cover, 260, it, fallback = if (item is Artist) Icons.user else MusicIcons.note)
            }
        }, overlay = {
            if (item is PodcastEpisode) item.progress()?.let { CardBar(it) }
            if (playing) {
                // What plays: the kit's tag on artwork in the card's corner, the bars at its icon's size
                TagFace(Modifier.align(Alignment.BottomStart).padding(CARD_MARK_IN.dp), onArt = true) {
                    PlayingBars(TAG_ICON.dp, Ink.full, moving = MusicHub.playing)
                }
            }
        })
        Spacer(Modifier.height(CARD_WORDS_GAP.dp))
        CardWords(item.title, item.shownLine(), lit, Modifier.zIndex(2f))
    }
}
