package com.nocte.tv.ui

import com.nocte.tv.ui.look.givesWay
import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.NocteApp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.apps.AppCatalog
import com.nocte.tv.daily.DailyKeeper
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
import com.nocte.tv.music.PodcastStore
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
import com.nocte.tv.ui.look.ArtPiece
import com.nocte.tv.ui.look.BrisaGround
import com.nocte.tv.ui.look.CardBar
import com.nocte.tv.ui.look.CardShape
import com.nocte.tv.ui.look.FailedState
import com.nocte.tv.ui.look.Home
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LiftCard
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.NoJellyfinState
import com.nocte.tv.ui.look.NothingState
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageLoading
import com.nocte.tv.ui.look.STATES_TOP
import com.nocte.tv.ui.look.Shelf
import com.nocte.tv.ui.look.SpotlightWindow
import com.nocte.tv.ui.look.StateAction
import com.nocte.tv.ui.look.nudge
import com.nocte.tv.ui.look.rememberRowPivot
import com.nocte.tv.ui.look.seenMark
import com.nocte.tv.ui.look.shelfHeight
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Mi lista is Inicio's page (Brisa's make.py, inicio()): the focused title in the kit's spotlight at the size Inicio gives it over
// a row of posters, and the kit's shelves under it, in board pixels
/** The focused row's heading: right under the compact window, where Inicio's open shelves stand. */
private const val LIST_TOP = Home.HERO_COMPACT_TOP + Home.HERO_COMPACT_H + Home.HERO_COMPACT_GAP
/** From a row's heading to the next one's: its cards with their words, and the shelves' gap. */
private val LIST_ROW = shelfHeight(CardShape.POSTER, words = false) + PageGrid.SHELF_GAP
private val LIST_MUSIC_ROW = shelfHeight(CardShape.MUSIC) + PageGrid.SHELF_GAP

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
    // Jellyfin silent with nothing on show: the state's Reintentar asks again
    var asked by remember { mutableIntStateOf(0) }
    val load by produceState(MyListCache.last?.let { ListLoad.Ready(it) } ?: ListLoad.Loading, refresh, asked) {
        if (value is ListLoad.Failed) value = ListLoad.Loading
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
    MiListaContent(load, onOpen, onPlace, onBack, onPlay, onMusic, onRetry = { asked++ })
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

    /** How many titles Mi lista held as the row last read them, those past [SHOWN] too; null until then. */
    @Volatile var saved: Int? = null
        private set

    suspend fun titles(context: Context, server: Server): List<Title> {
        val dates = MyListDates.read(context)
        val list = withElsewhere(context, server, server.myList(dates), dates)
        saved = list.movies.size + list.series.size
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

/**
 * Mi lista as drawn from [load]: Inicio's page. The focused card in the kit's spotlight, its window and its words at the size
 * Inicio gives them over a row of posters ([ListWindow], [ListWords]), and its rows under it, the focused one at the shelves'
 * top and those above it gone. With nothing to tell, the place's name alone, as every place has it, over the kit's state
 * (Brisa's board 28) or its loader, where the content would begin; [onRetry] asks Jellyfin again.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MiListaContent(load: ListLoad, onOpen: (Title) -> Unit, onPlace: (Place) -> Boolean, onBack: () -> Unit,
                            onPlay: (UUID, Int) -> Unit = { _, _ -> }, onMusic: (MusicItem) -> Unit = {}, onRetry: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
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
    /** Whether the page has nothing at all to list, and says so. */
    val nothing = rows.isEmpty() && !waiting
    // Each row's top under the first row's: a row of music is lower than one of posters
    val tops = remember(rows) { rows.runningFold(0) { top, row -> top + row.height } }
    val rowFocus = remember { HashMap<String, RowFocus>() }
    val root = remember { FocusRequester() }
    // What a page with nothing in it offers to do: its state's button
    val doing = remember { FocusRequester() }
    // The focused row by its key, so a row that leaves above it (Series emptied) keeps the focus where it is; one that leaves
    // with the focus in it (its last card taken out) gives it to the row now in its place, else to the last
    var focusedKey by remember { mutableStateOf<String?>(null) }
    var focusedAt by remember { mutableIntStateOf(0) }
    fun focusedIndex(): Int =
        rows.indexOfFirst { it.key == focusedKey }.takeIf { it >= 0 } ?: focusedAt.coerceIn(0, maxOf(rows.lastIndex, 0))
    val focusedRow = focusedIndex()
    // A title or a card of music, and the one the spotlight tells ([told])
    val focusedCard = remember { mutableStateOf<Any?>(null) }
    val restedCard = remember { mutableStateOf<Any?>(null) }
    var holding by remember { mutableStateOf(false) }
    var onRoot by remember { mutableStateOf(false) }

    /** The focus back on the card its row was left on, or on a state's button; on the page itself while it has neither. */
    fun focusBack() {
        val row = rows.getOrNull(focusedIndex())
        if (row != null && rowFocus[row.key]?.restore() == true) return
        if (row == null && runCatching { doing.requestFocus() }.getOrDefault(false)) return
        runCatching { root.requestFocus() }
    }

    // The focus is always somewhere here while the page is on top: on the first card as soon as it is composed (a list
    // heard before shows it on the first frame) or on a state's button, the page itself holding the keys only while it has
    // neither, never in between; back where it was as a page over it closes, or when a reload took its card. Not while a card's menu has
    // it: the menu gives it back as it closes
    val menuShown = menus.shown != null
    // Not while the status corner holds it: it gives it back to the piece it came from
    val away = focusAway()
    LaunchedEffect(holding, onRoot, covered, rows, nothing, menuShown, away) {
        if (covered || menuShown || away || (holding && !(onRoot && (rows.isNotEmpty() || nothing)))) return@LaunchedEffect
        repeat(if (rows.isEmpty() && !nothing) 1 else 3) {
            awaitFrame()
            if (nothing && runCatching { doing.requestFocus() }.getOrDefault(false)) return@LaunchedEffect
            val row = rows.getOrNull(focusedIndex())
            if (row != null && rowFocus[row.key]?.restore() == true) return@LaunchedEffect
        }
        if (!onRoot) runCatching { root.requestFocus() }
    }
    // The hero tells the first card at once, then a card only once the focus rests on it (Inicio's rule). The focused card
    // is read in a snapshot, never in the page's body: read here, each press along a row composed the whole page again,
    // its head and its artwork with it (29 December 2026)
    LaunchedEffect(Unit) {
        snapshotFlow { focusedCard.value }.collectLatest { card ->
            if (restedCard.value != null) heroRest()
            restedCard.value = card
            (card as? Title)?.let { FichaAhead.rest(context, it) }
        }
    }
    // Read where the spotlight composes, never here
    val told = remember { { restedCard.value ?: focusedCard.value } }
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
    val pivotSpec = rememberRowPivot(PageGrid.GUTTER.dp)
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

    // The kit's scaffold on the plain ground, the artwork in its framed window (Brisa)
    Page(Modifier
        .drawWithContent { if (!covered) drawContent() }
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
        .focusable(), canvas = { BrisaGround() }, shade = false) {
        if (rows.isNotEmpty()) {
            ListWindow(told)
            ListWords(told, coming)
        } else PlaceTitle(stringResource(Place.MY_LIST.label))

        // Jellyfin's word only where nothing else shows: the music kept on the device shows without it
        if (nothing) {
            val place = Modifier.offset(PageGrid.GUTTER.dp, STATES_TOP.dp)
            val button = Modifier.focusRequester(doing).nudge(first = true, last = true)
            when (load) {
                is ListLoad.NotConfigured -> NoJellyfinState({ onPlace(Place.SETTINGS) }, place, button)
                is ListLoad.Failed -> FailedState(stringResource(R.string.shelf_failed), {
                    runCatching { root.requestFocus() }
                    onRetry()
                }, place, button)
                else -> NothingState(Place.MY_LIST.icon, stringResource(R.string.mylist_empty), place,
                    stringResource(R.string.mylist_empty_note),
                    StateAction(stringResource(R.string.state_movies), Icons.film) { onPlace(Place.MOVIES) }, button)
            }
        }
        // Jellyfin's first answer (a list heard before shows at once): the page's wait
        PageLoading(waiting)

        // The rows, under the spotlight: the focused one at the shelves' top, those above it gone as it comes up (Inicio's)
        Box(Modifier
            .fillMaxWidth()
            .offset(y = LIST_TOP.dp)
            .landsOn(landing) { tops.getOrElse(focusedRow) { 0 } }) {
            rows.forEachIndexed { index, row ->
                key(row.key) {
                    val focus = rowFocus.getOrPut(row.key) { RowFocus() }
                    Box(Modifier.offset(y = tops[index].dp)) {
                        Faded(shown = focusedRow <= index) {
                            when (row) {
                                is TitleRow -> TitlesShelf(row, pivotSpec, focus, focusedRow == index,
                                    onFocused = { title ->
                                        land(index)
                                        focusedKey = row.key
                                        focusedAt = index
                                        focusedCard.value = title
                                    },
                                    onClick = { title ->
                                        if (title.elsewhere?.let { Services.of(it.service) } == null) onOpen(title) else openOutside(title)
                                    },
                                    // OK held: the card's menu, its focus back on the card as it closes
                                    onLongClick = { title ->
                                        menus.title(context, title, MenuAt.MY_LIST, actions, focusBack = { focusBack() })
                                    })
                                is MusicListRow -> MusicShelf(row, pivotSpec, focus, focusedRow == index,
                                    onFocused = { item ->
                                        land(index)
                                        focusedKey = row.key
                                        focusedAt = index
                                        focusedCard.value = item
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

/**
 * The spotlight's window for the card [told], at the size Inicio gives it over a row of posters: a title's artwork; a card of
 * music's cover, whole and in its own shape, over its own light. A fade from one to the next.
 */
@Composable
private fun ListWindow(told: () -> Any?) {
    val subject = told()
    val title = subject as? Title
    SpotlightWindow {
        HeroBackdrop(title?.backdrop, standIn = title?.art)
        FadeSwap(subject as? MusicItem) { MusicPicture(it) }
    }
}

/** A card of music in the window: its cover whole, a card, and round it its own light (Música's). */
@Composable
private fun MusicPicture(item: MusicItem) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Ambient(item.cover, Modifier.fillMaxSize(), outside = item.outside)
        val whole = Modifier.fillMaxSize()
        ArtPiece(item.key, 1f) {
            if (item is Station) StationCover(item, COVER_IN_HEAD, whole, 0.dp)
            else MusicCover(item.cover, COVER_IN_HEAD, whole, fallback = when (item) {
                is Artist -> Icons.user
                is Podcast -> Icons.mic
                else -> MusicIcons.note
            }, outside = item.outside, seed = item.key)
        }
    }
}

/**
 * The spotlight's words for the card [told], Inicio's for a focused card ([cardSpot]), under the place's name: a title's,
 * with what comes of a series the household follows ([coming], by the series' ids); a card of music's name and its line.
 */
@Composable
private fun ListWords(told: () -> Any?, coming: Map<UUID, Coming>) {
    val place = stringResource(Place.MY_LIST.label)
    val spot = when (val subject = told()) {
        is Title -> {
            val now = remember(subject) { System.currentTimeMillis() / 1000 }
            val spot = cardSpot(nextOf(subject, coming)?.let { subject.copy(coming = it) } ?: subject, rank = null, live = null, now = now)
            spot.copy(eyebrow = spot.eyebrow ?: place)
        }
        is MusicItem -> SpotText(subject.key, subject.title, eyebrow = place, line = subject.shownLine().takeIf { it.isNotEmpty() })
        else -> null
    }
    InicioSpotlight(spot, compact = true)
}

/** What comes of [title], its own or as the day's list has it for a series of Jellyfin's the household follows ([coming]). */
private fun nextOf(title: Title, coming: Map<UUID, Coming>): Coming? =
    title.coming ?: coming[title.id]?.takeIf { title.elsewhere == null && title.kind == Kind.SERIES }

/**
 * A row of Mi lista's titles, the kit's shelf ([Shelf]): its name and how many, where the focus stands in it while it holds
 * it ([focused]), and its posters.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TitlesShelf(row: TitleRow, pivot: BringIntoViewSpec, focus: RowFocus, focused: Boolean,
                        onFocused: (Title) -> Unit, onClick: (Title) -> Unit, onLongClick: (Title) -> Unit) {
    val state = rememberLazyListState()
    val count = row.titles.size
    CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
        Shelf(stringResource(row.label), CardShape.POSTER, state = state, row = focus.row(list = state), note = count.toString(),
            at = { focus.current.takeIf { focused } }, of = count) {
            itemsIndexed(row.titles, key = { _, title -> title.id }, contentType = { _, _ -> "title" }) { index, title ->
                ListPoster(title, inPlace(state, index, CardShape.POSTER),
                    focus.card(index, count).nudge(first = index == 0, last = index == count - 1),
                    { onFocused(title) }, { onClick(title) }, { onLongClick(title) })
            }
        }
    }
}

/**
 * A row of Mi lista's music, the kit's shelf of Música's own cards ([MusicCard]: a station's logo whole, an artist round, a
 * podcast's artwork), the newest first. Taken out of the list, a card takes the focus no more while it fades away.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MusicShelf(row: MusicListRow, pivot: BringIntoViewSpec, focus: RowFocus, focused: Boolean,
                       onFocused: (MusicItem) -> Unit, onClick: (MusicItem) -> Unit, onLongClick: (MusicItem) -> Unit) {
    val state = rememberLazyListState()
    val count = row.items.size
    CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
        Shelf(stringResource(row.label), CardShape.MUSIC, state = state, row = focus.row(list = state), note = count.toString(),
            at = { focus.current.takeIf { focused } }, of = count) {
            itemsIndexed(row.items, key = { _, item -> item.key }, contentType = { _, _ -> "music" }) { index, item ->
                val kept = MusicSaved.has(item)
                MusicCard(item, focus.card(index, count).nudge(first = index == 0, last = index == count - 1)
                    .focusProperties { canFocus = kept }, inPlace(state, index, CardShape.MUSIC),
                    onFocused = { onFocused(item) }, onClick = { onClick(item) }, onLongClick = { onLongClick(item) })
            }
        }
    }
}

/**
 * Where a card stands in its row: taken out it fades there, the rest closing up along a glide; before the focused one it fades
 * as it slides past the row's edge (Inicio's shelves').
 */
private fun LazyItemScope.inPlace(state: LazyListState, index: Int, shape: CardShape): Modifier = givesWay()
    .leavingFade(state, index, shape.gap.dp)

/**
 * A poster of Mi lista, Inicio's: in its corner a service's logo on a title from elsewhere, else the tick of a title
 * watched; the bar of a film begun (every card's). What is new in a series is the spotlight's to say. Taken out of the
 * list (its menu, its page's heart), it takes the focus no more while it fades away, so the focus given back goes to
 * the card now in its place.
 */
@Composable
private fun ListPoster(title: Title, modifier: Modifier, card: Modifier, onFocused: () -> Unit,
                       onClick: () -> Unit, onLongClick: () -> Unit) {
    // Watched as its page says it ([Seen]); a watched mark set here (a card's menu) cleared the resume point in Jellyfin,
    // and a film watched shows its tick, not a bar (as the grids')
    val seen = Seen.of(title)
    val progress = title.progress.takeIf { Marked.played(title.id) == null && !seen }
    val listed = stillListed(title)
    LiftCard(CardShape.POSTER, onClick, modifier.then(card).focusProperties { canFocus = listed }, onFocused, onLongClick,
        art = { Picture(title.art, Server.POSTER_W, Server.POSTER_H, it, coverOf(title)) }, overlay = {
        val elsewhere = title.elsewhere
        if (seen && elsewhere == null) {
            Spacer(Modifier.matchParentSize().drawBehind { seenMark() })
        }
        if (progress != null) CardBar(progress)
        // A title from elsewhere carries its service's logo at its top right
        elsewhere?.let { CardServiceMark(it.logo, it.serviceName) }
    })
}
