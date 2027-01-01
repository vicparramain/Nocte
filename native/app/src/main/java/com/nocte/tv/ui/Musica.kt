package com.nocte.tv.ui

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.music.AccountName
import com.nocte.tv.music.AccountWords
import com.nocte.tv.music.Artist
import com.nocte.tv.music.ArtistPage
import com.nocte.tv.music.Collection
import com.nocte.tv.music.CollectionKind
import com.nocte.tv.music.CollectionPage
import com.nocte.tv.music.MusicException
import com.nocte.tv.music.MusicHub
import com.nocte.tv.music.MusicItem
import com.nocte.tv.music.MusicLikes
import com.nocte.tv.music.MusicParse
import com.nocte.tv.music.MusicRecent
import com.nocte.tv.music.MusicSaved
import com.nocte.tv.music.MusicSearch
import com.nocte.tv.music.MusicSignIn
import com.nocte.tv.music.MusicStore
import com.nocte.tv.music.Podcast
import com.nocte.tv.music.PodcastEpisode
import com.nocte.tv.music.PodcastStore
import com.nocte.tv.music.Podcasts
import com.nocte.tv.music.RadioStations
import com.nocte.tv.music.Separators
import com.nocte.tv.music.Shelf
import com.nocte.tv.music.Song
import com.nocte.tv.music.Start
import com.nocte.tv.music.Station
import com.nocte.tv.music.TubePodcasts
import com.nocte.tv.ui.look.EdgeBump
import com.nocte.tv.ui.look.heldWaits
import com.nocte.tv.ui.look.ActionRow
import com.nocte.tv.ui.look.CoverActions
import com.nocte.tv.ui.look.GroupButton
import com.nocte.tv.ui.look.ArtBlend
import com.nocte.tv.ui.look.BrisaGround
import com.nocte.tv.ui.look.CARD_WORDS_GAP
import com.nocte.tv.ui.look.CardShape
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.KeyCaps
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LightRow
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.Looks
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.MusicGrid
import com.nocte.tv.ui.look.NightCover
import com.nocte.tv.ui.look.NothingState
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.PageLoading
import com.nocte.tv.ui.look.PillsRow
import com.nocte.tv.ui.look.ROW_HEADING_H
import com.nocte.tv.ui.look.RowPivot
import com.nocte.tv.ui.look.SearchPad
import com.nocte.tv.ui.look.SelectChip
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.SpotWords
import com.nocte.tv.ui.look.Spotlight
import com.nocte.tv.ui.look.nudge
import com.nocte.tv.ui.look.shelfCardHeight
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Música's places, in board pixels: the scaffold's page (PageGrid), its name at its head, its tabs the page's pills, its
// rows the kit's shelves under them
/** How long Para ti and the library are kept before Música asks again as it opens. */
private const val KEEP_MS = 20 * 60_000L
/** Where the focused row's heading lands, every time: the page's content under its pills. */
private const val ROWS_TOP = PageGrid.GRID_TOP
/** The rows going up pass under the tabs' foot, a line's gap under them, fading. */
private const val ROWS_CLIP = PageGrid.PILLS_TOP + PageGrid.PILLS_H + PageGrid.LINE_GAP

/** What Música shows: its tabs; over them an album's or a playlist's page, an artist's, a podcast's, Sonando ahora, the sign-in. */
internal sealed interface MusicView {
    data object Tabs : MusicView
    data class Page(val collection: Collection) : MusicView
    data class ArtistOpen(val artist: Artist) : MusicView
    data class PodcastOpen(val podcast: Podcast) : MusicView
    data object Playing : MusicView
    data object SignIn : MusicView
}

/** Música's tabs: Para ti, Biblioteca, Pódcasts (YouTube's, the household's where signed in) and Buscar. */
internal enum class MusicTab(val label: Int, val icon: ImageVector) {
    HOME(R.string.music_home, Icons.star), LIBRARY(R.string.music_library, Icons.notes),
    PODCASTS(R.string.podcast_row, Icons.mic), SEARCH(R.string.music_search, Icons.search)
}

/**
 * Para ti and the library as last heard, for the place's next opening (drawn at once while it asks again), the pages
 * opened lately (the newest 20 of each, so Back and a page opened again show at once) and the searches by their words.
 */
internal object MusicCache {
    @Volatile var home: Pair<Long, List<Shelf>>? = null
    @Volatile var library: Pair<Long, List<Shelf>>? = null
    @Volatile var podcasts: Pair<Long, List<Shelf>>? = null
    private fun <T> kept() = object : LinkedHashMap<String, T>(16, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, T>?) = size > 20
    }
    val pages = kept<CollectionPage>()
    val artists = kept<ArtistPage>()
    val searches = kept<MusicSearch>()

    fun forget() {
        home = null
        library = null
        podcasts = null
        synchronized(this) {
            pages.clear()
            artists.clear()
            searches.clear()
        }
    }

    /** The shots' music: no request at all. */
    fun preset(shelves: List<Shelf>, collections: List<CollectionPage>, artistPages: List<ArtistPage>) {
        home = System.currentTimeMillis() to shelves
        synchronized(this) {
            collections.forEach { pages[it.id] = it }
            artistPages.forEach { artists[it.id] = it }
        }
    }
}

/**
 * Where each of Música's views keeps its focus, so Back from a page finds the card it was opened from; [tab] is the tab
 * on show, which only OK on a tab changes.
 */
@Stable
internal class MusicFocus {
    var tab by mutableStateOf(MusicTab.HOME)
    val rows = HashMap<String, RowFocus>()
    /** Each row's scroll, kept while the row is out of the composition (only the rows round the focus are composed). */
    val rowStates = HashMap<String, LazyListState>()
    var focusedRow by mutableIntStateOf(-1)
    val tabRequesters = MusicTab.entries.associateWith { FocusRequester() }
    /** Radio en directo's row is among Para ti's (it stays once in, so the rows never move under the focus). */
    var radioIn by mutableStateOf(false)
    /** Pódcasts' row is among them too (as the radio's), and the podcasts followed as Música opened, first in it: one
     * followed meanwhile comes first at the next opening, so the row never changes under a card Back comes back to. */
    var podcastsIn by mutableStateOf(false)
    var followedAtOpen by mutableStateOf<List<Podcast>?>(null)
    /** Buscar's rows of results the same way, by their search and kind, and the one the focus was in (its place). */
    val searchRows = HashMap<String, RowFocus>()
    val searchStates = HashMap<String, LazyListState>()
    var searchRow by mutableIntStateOf(-1)
    var searchKey: String? = null

    /** The focus on the tab on show. */
    fun tabs(): Boolean = runCatching { tabRequesters.getValue(tab).requestFocus() }.getOrDefault(false)

    /** The focus back on the result it was on in Buscar; false where there is none. */
    fun restoreSearch(): Boolean = searchKey?.let { searchRows[it]?.restore() } == true
}

/**
 * Música (the household's YouTube Music inside Nocte, 8 December 2026): Inicio's page with a cover's light for its
 * artwork. Its tabs in a dock at the top: Para ti (YouTube Music's own home, the household's mixes and suggestions once
 * signed in), Biblioteca (their lists, albums, artists and the songs they liked), Pódcasts and Buscar (keys, as Buscar's).
 * An album, a playlist, an artist or a podcast opens over them, and Sonando ahora with the cover, the queue, the controls
 * and the lyrics. [nowPlaying] opens it on Sonando ahora; [alone] on it alone (the top's music mark, over any place:
 * Back goes back there), or on [opening] alone (a page of Mi lista's music, over Mi lista: Back goes back to its card).
 * [onView], its caller's pages: what it opens is one of them, as a title's is, the cover pressed becoming it ([Becomes]).
 */
@Composable
internal fun MusicaScreen(nowPlaying: Boolean, onBack: () -> Unit, opening: MusicView? = null,
                          alone: Boolean = false, startTab: MusicTab = MusicTab.HOME, onView: ((MusicView) -> Unit)? = null) {
    var stack by remember {
        mutableStateOf<List<MusicView>>(if (alone) listOf(opening ?: MusicView.Playing)
            else listOfNotNull(MusicView.Tabs, MusicView.Playing.takeIf { nowPlaying }, opening))
    }
    val focus = remember { MusicFocus().apply { tab = startTab } }
    var signedIn by remember { mutableStateOf<Boolean?>(null) }
    val context = LocalContext.current
    LaunchedEffect(Unit) { signedIn = withContext(Dispatchers.IO) { MusicStore.load(context) != null } }
    // Signed in, the account's own name, which Música's lines leave out (AccountWords): kept, else asked once
    LaunchedEffect(signedIn) { if (signedIn == true) AccountName.learn(context) }
    fun push(view: MusicView) {
        if (onView != null && view != MusicView.SignIn) onView(view) else stack = stack + view
    }
    fun pop() {
        if (stack.size <= 1) onBack() else stack = stack.dropLast(1)
    }
    val top = stack.last()
    // The top's music mark opens Sonando ahora here, over the tabs or a page, as their own buttons do
    CompositionLocalProvider(LocalNowPlaying provides { if (stack.last() != MusicView.Playing) push(MusicView.Playing) }) {
    key(top) {
        when (top) {
            MusicView.Tabs -> MusicTabs(focus, signedIn, onOpen = { item -> openItem(context, item, ::push) },
                onSignIn = { push(MusicView.SignIn) },
                onSignOut = {
                    MusicStore.clear(context)
                    MusicCache.forget()
                    AccountName.forget()
                    MusicLikes.forget()
                    signedIn = false
                },
                onBack = onBack)
            is MusicView.Page -> CollectionView(top.collection, onPlaying = { push(MusicView.Playing) },
                onArtist = { push(MusicView.ArtistOpen(it)) }, onBack = ::pop)
            is MusicView.ArtistOpen -> ArtistView(top.artist, onOpen = { item -> openItem(context, item, ::push) },
                onPlaying = { push(MusicView.Playing) }, onBack = ::pop)
            is MusicView.PodcastOpen -> PodcastView(top.podcast, onPlaying = { push(MusicView.Playing) }, onBack = ::pop)
            MusicView.Playing -> SonandoScreen(onBack = ::pop, onOpen = { view ->
                if (onView != null) {
                    onView(view)
                    return@SonandoScreen
                }
                val back = stack.size >= 2 && samePage(stack[stack.size - 2], view)
                Out.i("sonando: ${pageWord(view)} page from what plays${if (back) ", the one under it" else ""}")
                stack = openedFromPlaying(stack, view)
            })
            MusicView.SignIn -> MusicSignIn { done ->
                if (done) {
                    MusicCache.forget()
                    MusicLikes.forget()
                    signedIn = true
                }
                pop()
            }
        }
    }
    }
}

/**
 * OK on a card: an album's or a playlist's page, an artist's, a podcast's, a song with its radio after it, a live station
 * or a pódcast's episode from where it was left (Sonando ahora for the last three).
 */
internal fun openItem(context: Context, item: MusicItem, push: (MusicView) -> Unit) {
    when (item) {
        is Collection, is Artist, is Podcast -> musicView(item)?.let(push)
        is PodcastEpisode -> {
            // The one that plays already: Sonando ahora, as it is
            if (!item.plays() || MusicHub.episodeFailed) MusicHub.playEpisode(context, item.podcast, item.episode)
            push(MusicView.Playing)
        }
        is Song -> {
            MusicHub.radio(context, item)
            push(MusicView.Playing)
        }
        is com.nocte.tv.music.Station -> {
            // The one that plays already: Sonando ahora, as it is
            if (MusicHub.station?.id != item.id || MusicHub.stationFailed) MusicHub.playStation(context, item)
            push(MusicView.Playing)
        }
    }
}

/** The page OK on [item] opens: an album's or a playlist's, an artist's, a podcast's; none for a song or a station. */
internal fun musicView(item: MusicItem): MusicView? = when (item) {
    is Collection -> MusicView.Page(item)
    is Artist -> MusicView.ArtistOpen(item)
    is Podcast -> MusicView.PodcastOpen(item)
    is Song, is com.nocte.tv.music.Station, is PodcastEpisode -> null
}

/**
 * A name in Sonando ahora (on top of [stack]) opens [view]: over Sonando ahora, or back to it where it lies just under
 * (opened from Sonando ahora, then Sonando ahora again from it), so the two never pile up.
 */
internal fun openedFromPlaying(stack: List<MusicView>, view: MusicView): List<MusicView> =
    if (stack.size >= 2 && stack.last() == MusicView.Playing && samePage(stack[stack.size - 2], view)) stack.dropLast(1)
    else stack + view

/** One page, however its card or name drew it: by its id. */
internal fun samePage(a: MusicView, b: MusicView): Boolean = when {
    a is MusicView.ArtistOpen && b is MusicView.ArtistOpen -> a.artist.id == b.artist.id
    a is MusicView.Page && b is MusicView.Page -> a.collection.id == b.collection.id
    a is MusicView.PodcastOpen && b is MusicView.PodcastOpen -> a.podcast.id == b.podcast.id
    else -> false
}

/** What a page of Música is, for the log alone. */
private fun pageWord(view: MusicView): String = when (view) {
    is MusicView.ArtistOpen -> "the artist's"
    is MusicView.Page -> "the album's"
    is MusicView.PodcastOpen -> "the podcast's"
    else -> "a"
}

/** Where Radio en directo's row goes among Para ti's rows: second, under YouTube Music's first; Pódcasts' right under it. */
private const val RADIO_AT = 1

/**
 * Para ti's rows with Radio en directo's among them ([RADIO_AT], or first where YouTube Music has none) and Pódcasts'
 * right under it.
 */
private fun withOwnRows(rows: List<Shelf>, radio: Shelf?, podcasts: Shelf?): List<Shelf> {
    if (radio == null && podcasts == null) return rows
    val all = rows.toMutableList()
    var at = minOf(RADIO_AT, all.size)
    if (radio != null) all.add(at++, radio)
    if (podcasts != null) all.add(at, podcasts)
    return all
}

/** A page's state: loading, failed (why, in a word), or ready. */
private sealed interface MusicLoad<out T> {
    data object Loading : MusicLoad<Nothing>
    data class Failed(val signedOut: Boolean) : MusicLoad<Nothing>
    data class Ready<T>(val value: T) : MusicLoad<T>
}

private suspend fun <T> musicLoad(block: suspend () -> T): MusicLoad<T> = try {
    MusicLoad.Ready(block().also { com.nocte.tv.ui.look.Moves.calm() })
} catch (e: CancellationException) {
    throw e
} catch (e: MusicException) {
    MusicLoad.Failed(e.signedOut)
} catch (e: Exception) {
    Out.failure("music: a page failed", e)
    MusicLoad.Failed(false)
}

// ----- the tabs ---------------------------------------------------------------------------------------------

/**
 * Música's tabs: a place on the plain ground (boards 11 and 20), its name, its tabs as the page's chips and its rows of
 * covers under them, their names under each; after the name, while the focus is in the rows, what OK does. Each focused
 * row's heading lands on one line in one glide ([Landing]), and along a row the focused card at the page's edge. The rail at
 * the left marks Música. Up from the first row goes to the tab on show; Back from anywhere on the page too, every row back
 * at its first card (a page of rows' Back, look.md rule 8: the page starts at its tabs); Down from a tab to the page; Back
 * from a tab leaves Música.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MusicTabs(focus: MusicFocus, signedIn: Boolean?, onOpen: (MusicItem) -> Unit, onSignIn: () -> Unit,
                      onSignOut: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val covered = LocalCovered.current
    val menus = LocalCardMenus.current
    val scope = rememberCoroutineScope()
    var focusedItem by remember { mutableStateOf<MusicItem?>(null) }
    var restedItem by remember { mutableStateOf<MusicItem?>(null) }
    var askSignOut by remember { mutableStateOf(false) }
    /** The focus on the tabs (Back from them leaves Música; from the page it comes back to them). */
    var onTabs by remember { mutableStateOf(false) }
    val firstKey = remember { FocusRequester() }
    val signInPill = remember { FocusRequester() }
    // Asked again where YouTube Music did not answer (Reintentar), the focus on it as Down comes from the tabs
    var attempt by remember { mutableIntStateOf(0) }
    val retry = remember { FocusRequester() }
    val tab = focus.tab

    val home by produceState<MusicLoad<List<Shelf>>>(MusicCache.home?.let { MusicLoad.Ready(it.second) } ?: MusicLoad.Loading,
        signedIn, attempt) {
        if (signedIn == null) return@produceState
        if (value is MusicLoad.Failed) value = MusicLoad.Loading
        val kept = MusicCache.home
        if (kept != null && System.currentTimeMillis() - kept.first < KEEP_MS) return@produceState
        val loaded = musicLoad {
            val tube = MusicHub.tube(context)
            var page = MusicParse.home(tube.home())
            MusicRecent.noteHome(page)
            val shelves = page.shelves.toMutableList()
            value = MusicLoad.Ready(shelves.toList())
            // Two more pages of rows after the first show
            repeat(2) {
                val token = page.more ?: return@repeat
                page = MusicParse.home(tube.more(token))
                shelves += page.shelves
            }
            shelves.toList()
        }
        if (loaded is MusicLoad.Ready) MusicCache.home = System.currentTimeMillis() to loaded.value
        if (loaded !is MusicLoad.Failed || value !is MusicLoad.Ready) value = loaded
        Out.i("music: para ti, ${(loaded as? MusicLoad.Ready)?.value?.size ?: 0} rows")
    }
    val library by produceState<MusicLoad<List<Shelf>>>(MusicCache.library?.let { MusicLoad.Ready(it.second) } ?: MusicLoad.Loading,
        signedIn, tab, attempt) {
        if (signedIn != true || tab != MusicTab.LIBRARY) return@produceState
        if (value is MusicLoad.Failed) value = MusicLoad.Loading
        val kept = MusicCache.library
        if (kept != null && System.currentTimeMillis() - kept.first < KEEP_MS) return@produceState
        val loaded = musicLoad { libraryShelves(context) }
        if (loaded is MusicLoad.Ready) MusicCache.library = System.currentTimeMillis() to loaded.value
        value = loaded
    }
    // Pódcasts (YouTube's, as YouTube Music lists them): the household's shows and new episodes, then YouTube's own rows;
    // asked as the tab first shows, kept as Para ti is
    val yoursTitle = stringResource(R.string.podcast_yours)
    val newestTitle = stringResource(R.string.podcast_new_episodes)
    val podcastsTab by produceState<MusicLoad<List<Shelf>>>(MusicCache.podcasts?.let { MusicLoad.Ready(it.second) } ?: MusicLoad.Loading,
        signedIn, tab, attempt) {
        if (signedIn == null || tab != MusicTab.PODCASTS) return@produceState
        if (value is MusicLoad.Failed) value = MusicLoad.Loading
        val kept = MusicCache.podcasts
        if (kept != null && System.currentTimeMillis() - kept.first < KEEP_MS) return@produceState
        val loaded = musicLoad {
            PodcastStore.load(context)
            TubePodcasts.tab(context, PodcastStore.followed.map { it.first }, TubePodcasts.Titles(yoursTitle, newestTitle))
        }
        if (loaded is MusicLoad.Ready) MusicCache.podcasts = System.currentTimeMillis() to loaded.value
        if (loaded !is MusicLoad.Failed || value !is MusicLoad.Ready) value = loaded
    }
    // Radio en directo (TDTChannels' stations): kept on the device, asked again as Música opens once a day at most
    val stations by produceState(RadioStations.cached) {
        value = RadioStations.kept(context)
        RadioStations.refresh(context)?.let { value = it }
    }
    val radioTitle = stringResource(R.string.radio_row)
    val radioShelf = remember(stations, radioTitle) { stations.takeIf { it.isNotEmpty() }?.let { Shelf(radioTitle, it) } }
    // Its row comes in once Para ti has its first rows (or could not have them), and only while the focus is above its
    // place, so it never moves the rows under the focus; once in, it stays
    val radioShown = radioShelf != null &&
        (focus.radioIn || (home !is MusicLoad.Loading && focus.focusedRow < RADIO_AT))
    SideEffect { if (radioShown) focus.radioIn = true }
    // Pódcasts (Apple's chart for Spain): the ones in Mi lista (followed) first, then the chart's; kept on the device,
    // asked again as Música opens once a day at most, as the radio's list is
    val chart by produceState(Podcasts.top) {
        PodcastStore.load(context)
        if (focus.followedAtOpen == null) focus.followedAtOpen = PodcastStore.followed.map { it.first }
        value = Podcasts.kept(context)
        Podcasts.refresh(context)?.let { value = it }
    }
    val podcastsTitle = stringResource(R.string.podcast_row)
    val followedAtOpen = focus.followedAtOpen
    val podcastsShelf = remember(chart, followedAtOpen, podcastsTitle) {
        if (followedAtOpen == null) null
        else (followedAtOpen + chart).distinctBy { it.id }.takeIf { it.isNotEmpty() }?.let { Shelf(podcastsTitle, it) }
    }
    // Under the radio's row, by the radio's rule: in only while the focus is above its place, and in it stays
    val homeRows = (home as? MusicLoad.Ready)?.value.orEmpty()
    val podcastsAt = minOf(RADIO_AT, homeRows.size) + if (radioShown) 1 else 0
    val podcastsShown = podcastsShelf != null &&
        (focus.podcastsIn || (home !is MusicLoad.Loading && focus.focusedRow < podcastsAt))
    SideEffect { if (podcastsShown) focus.podcastsIn = true }
    // One list while its rows stay the same: made again at every composing (with Radio en directo's and Pódcasts' rows
    // among Para ti's), it made every row's menu new, and every row on show composed again with its cards
    val radioRow = radioShelf.takeIf { radioShown }
    val podcastsRow = podcastsShelf.takeIf { podcastsShown }
    val libraryRows = (library as? MusicLoad.Ready)?.value
    val podcastRows = (podcastsTab as? MusicLoad.Ready)?.value
    val shelves: List<Shelf> = remember(tab, homeRows, radioRow, podcastsRow, libraryRows, podcastRows) {
        when (tab) {
            MusicTab.HOME -> withOwnRows(homeRows, radioRow, podcastsRow)
            MusicTab.LIBRARY -> libraryRows.orEmpty()
            MusicTab.PODCASTS -> podcastRows.orEmpty()
            MusicTab.SEARCH -> emptyList()
        }
    }
    // The focus's card is read through a derived state and in an effect, never in the page's body (Inicio's way, 13
    // December 2026): read here, every press along a row composed the whole page again, every row and card on show with
    // it, and again as the card rested (the household: «más fluidez en Música», December 2026). The spotlight tells the
    // card that rests, and before any has the focus the tab's first one: the band under the tabs was left empty while
    // they had the focus (the TV, 9 December 2026)
    val shelvesNow by rememberUpdatedState(shelves)
    val subject = remember { derivedStateOf { restedItem ?: focusedItem ?: shelvesNow.firstOrNull()?.items?.firstOrNull() } }
    LaunchedEffect(Unit) {
        snapshotFlow { focusedItem }.collectLatest { item ->
            if (restedItem != null) heroRest()
            restedItem = item
        }
    }
    // The rows move only here: the focused one's heading to the first row's place, in one decelerating glide ([Landing]);
    // with Menos animaciones at once, the rows coming up in a short fade. A new tab starts at its first row
    val landing = rememberLanding(tab)
    /** The focus goes to the row at [index]: it glides from where it is now to the first row's place. */
    fun land(index: Int) {
        val from = focus.focusedRow.coerceAtLeast(0)
        if (index == from) return
        landing.land(((index - from) * MUSIC_ROW_H).toFloat() + landing.shift)
    }
    val pivot = rememberRowPivot()
    // Every row's first covers into Coil's memory once the rows have come, so a row's cards show theirs as they come
    LaunchedEffect(shelves) {
        if (shelves.isEmpty()) return@LaunchedEffect
        delay(PRELOAD_AFTER_MS)
        preloadCovers(context, shelves)
    }
    /** The focus back where it was: the card its row was left on, Buscar's result, else the tab on show. */
    fun focusBack() {
        if (tab == MusicTab.SEARCH) {
            if (!focus.restoreSearch()) focus.tabs()
            return
        }
        val row = shelves.getOrNull(focus.focusedRow)
        if (row != null && focus.rows[rowKey(tab, focus.focusedRow, row)]?.restore() == true) return
        focus.tabs()
    }
    /**
     * Back from the page: every row back at its first card (the one walked along gliding there, the others at once, out of
     * sight), Buscar's rows too, and the focus on the tab on show (the rows gliding back to their first as it comes, Buscar's
     * column to its first row), the spotlight on the tab's first card again: the page as it opened.
     */
    fun toTabs(): Boolean {
        val walked = shelves.getOrNull(focus.focusedRow)?.let { rowKey(tab, focus.focusedRow, it) }
        focus.rows.values.forEach { it.moved(0) }
        focus.searchRows.values.forEach { it.moved(0) }
        for ((id, state) in focus.rowStates + focus.searchStates) {
            if (state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset == 0) continue
            if ((id == walked || id == focus.searchKey) && !Motion.less) scope.launch { state.animateScrollToItem(0) }
            else state.requestScrollToItem(0)
        }
        focusedItem = null
        restedItem = null
        return focus.tabs()
    }
    /** Down from the tabs: the page's top (its first row's card where it was left, Biblioteca's Iniciar sesión, Buscar's keys). */
    fun toPage(): Boolean = when {
        tab == MusicTab.SEARCH -> runCatching { firstKey.requestFocus() }.getOrDefault(false)
        tab == MusicTab.LIBRARY && signedIn == false -> runCatching { signInPill.requestFocus() }.getOrDefault(false)
        else -> shelves.firstOrNull()?.let { focus.rows[rowKey(tab, 0, it)]?.restore() } == true ||
            runCatching { retry.requestFocus() }.getOrDefault(false)
    }
    /** Up ([way] -1) or Down (1) from the row with the focus to the one beside it ([RowFocus.goTo]); false where there is none. */
    fun step(way: Int): Boolean {
        val at = focus.focusedRow
        val next = shelves.getOrNull(at + way) ?: return false
        val to = focus.rows[rowKey(tab, at + way, next)] ?: return true
        val from = shelves.getOrNull(at)?.let { focus.rows[rowKey(tab, at, it)] }
        if (from != null) from.goTo(to) else to.home()
        return true
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        focusBack()
    }
    var wasCovered by remember { mutableStateOf(false) }
    LaunchedEffect(covered) {
        if (covered) { wasCovered = true; return@LaunchedEffect }
        if (!wasCovered) return@LaunchedEffect
        wasCovered = false
        awaitFrame()
        focusBack()
    }
    // The top's music mark (CornerWay): Down from it comes back where the focus was
    val back = rememberUpdatedState { focusBack() }
    DisposableEffect(covered) {
        val down: () -> Boolean = {
            back.value()
            true
        }
        if (!covered) CornerWay.down = down
        onDispose { if (CornerWay.down === down) CornerWay.down = null }
    }

    Page(Modifier
        .drawWithContent { if (!covered) drawContent() }
        // Before the page's own handling of the keys, which goes from row to row
        .heldWaits { landing.shift }
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown || askSignOut) return@onPreviewKeyEvent false
            val inRows = focus.focusedRow >= 0 && tab != MusicTab.SEARCH
            when {
                // Back from the page (the rows, Buscar's keys and results, Iniciar sesión) to the tab on show, every row back
                // at its first card; Back from the tabs leaves Música. Up from the first row to the tabs too. Back while
                // Nocte listens (Buscar's Voz) ends the listening alone
                event.key == Key.Back && VoiceInput.cancelNow() -> true
                event.key == Key.DirectionUp && inRows && focus.focusedRow == 0 -> {
                    focus.tabs()
                    true
                }
                event.key == Key.DirectionUp && inRows -> step(-1)
                event.key == Key.DirectionDown && inRows -> step(1)
                event.key == Key.Back -> {
                    backOnRows(atStart = onTabs, toStart = ::toTabs, out = onBack)
                    true
                }
                else -> false
            }
        },
        canvas = { MusicTabsGround(subject) }, shade = false) {
        // The page's name at its head, and after it what OK does on the focused card while the focus is in the rows
        PageHead(stringResource(R.string.place_music)) { MusicTabsNote(subject, focus) }

        when (tab) {
            MusicTab.SEARCH -> MusicSearchView(focus, firstKey, onTabs, onOpen = onOpen, onUp = { focus.tabs() },
                onFocused = { item -> focusedItem = item })
            else -> {
                val load = when (tab) {
                    MusicTab.HOME -> home
                    MusicTab.LIBRARY -> library
                    else -> podcastsTab
                }
                // The page's wait, until the rows come
                PageLoading(load is MusicLoad.Loading && !(tab == MusicTab.LIBRARY && signedIn != true))
                when {
                    tab == MusicTab.LIBRARY && signedIn == false -> WayOut(stringResource(R.string.music_library_signed_out_title),
                        stringResource(R.string.music_library_signed_out), Icons.user, stringResource(R.string.music_sign_in), Icons.user,
                        onAction = onSignIn, modifier = Modifier.offset(GUTTER.dp, ROWS_TOP.dp), button = Modifier
                            .focusRequester(signInPill)
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp) focus.tabs() else false
                            })
                    load is MusicLoad.Ready && shelves.isEmpty() ->
                        NothingState(MusicIcons.note, stringResource(R.string.music_empty), Modifier.offset(GUTTER.dp, ROWS_TOP.dp))
                }
                // The rows, under the tabs: one going up goes under their foot, fading away (Inicio's shelves).
                // Only the rows round the focus are composed, each in its place (Juegos' way): Para ti brings a dozen rows
                // and more, and all of them composed asked for every row's covers at once as it opened and drew them all
                // again on every move along a row (the TV, 9 December 2026)
                val near = focus.focusedRow.coerceAtLeast(0)
                Box(Modifier
                    .fillMaxWidth()
                    .offset(y = ROWS_CLIP.dp)
                    .height((PageGrid.H - ROWS_CLIP).dp)
                    .clipToBounds()) {
                    Box(Modifier
                        .fillMaxWidth()
                        .offset(y = (ROWS_TOP - ROWS_CLIP).dp)
                        .landsOn(landing) { focus.focusedRow.coerceAtLeast(0) * MUSIC_ROW_H }) {
                        shelves.forEachIndexed { index, shelf ->
                            if (index < near - ROWS_ABOVE || index > near + ROWS_BELOW) return@forEachIndexed
                            val rowId = rowKey(tab, index, shelf)
                            key(rowId) {
                                Box(Modifier.offset(y = (index * MUSIC_ROW_H).dp)) {
                                    Faded(shown = focus.focusedRow <= index) {
                                        MusicRowView(shelf, pivot, focus.rows.getOrPut(rowId) { RowFocus() },
                                            focused = focus.focusedRow == index,
                                            onFocused = { _, item ->
                                                land(index)
                                                focus.focusedRow = index
                                                focusedItem = item
                                            },
                                            onClick = { _, item -> onOpen(item) },
                                            rowState = focus.rowStates.getOrPut(rowId) { LazyListState() },
                                            // OK held: the card's menu (Mi lista), what OK does once it has gone, else back on the card
                                            onLongClick = { _, item ->
                                                menus.music(context, item, open = { onOpen(item) }, focusBack = { focusBack() })
                                            })
                                    }
                                }
                            }
                        }
                        // Under the rows that came (Radio en directo's, alone), the word that YouTube Music did not answer, and
                        // the way out of it: the list's last row, which the page glides to as to any other
                        if (load is MusicLoad.Failed) {
                            val at = shelves.size
                            val wordsAt = Modifier.offset(GUTTER.dp, (at * MUSIC_ROW_H).dp)
                            val button = Modifier.focusRequester(retry).onFocusChanged {
                                if (!it.isFocused) return@onFocusChanged
                                land(at)
                                focus.focusedRow = at
                            }
                            if (load.signedOut) WayOut(stringResource(R.string.music_signed_out), stringResource(R.string.music_signed_out_line),
                                Icons.user, stringResource(R.string.music_sign_in), Icons.user, onSignIn, wordsAt, button)
                            else MusicFailed(stringResource(if (tab == MusicTab.PODCASTS) R.string.podcast_tab_failed_title
                                else R.string.music_failed_title), onRetry = {
                                    // The button goes with its sentence: the focus back on the tab, the page at its top
                                    focus.tabs()
                                    attempt++
                                }, wordsAt, button)
                        }
                    }
                }
            }
        }

        MusicTabsBar(focus, signedIn, Modifier.padding(horizontal = GUTTER.dp).offset(y = PageGrid.PILLS_TOP.dp),
            onFocused = { into ->
                onTabs = into
                if (into) {
                    land(0)
                    focus.focusedRow = -1
                }
            },
            onTab = { each ->
                if (each != tab) {
                    focus.tab = each
                    focus.focusedRow = -1
                    focusedItem = null
                    restedItem = null
                }
            },
            onDown = ::toPage, onSignIn = onSignIn, onSignOut = { askSignOut = true })
        if (askSignOut) {
            GlassDialog(stringResource(R.string.music_sign_out_title),
                // Cancelar first and focused, the sign-out in red (look.md 8)
                listOf(DialogChoice(stringResource(R.string.music_sign_out_no)),
                    DialogChoice(stringResource(R.string.music_sign_out_yes), danger = true)),
                focusAt = 0, onPick = { index -> if (index == 1) onSignOut() },
                onClose = {
                    askSignOut = false
                    scope.launch {
                        awaitFrame()
                        focus.tabs()
                    }
                },
                eyebrow = stringResource(R.string.music_eyebrow))
        }
    }
}

/**
 * The tabs' ground, the plain one: a place's grid takes no colour of its covers. The accent does, under Sigue a la imagen:
 * the colour of the card the page tells, else of what plays ([rememberCoverTone]). A scope of its own, so a card coming to
 * rest composes it and [MusicTabsNote] alone, never the page ([MusicTabs]).
 */
@Composable
private fun MusicTabsGround(subject: State<MusicItem?>) {
    BrisaGround()
    val item = subject.value
    if (Looks.follows) rememberCoverTone(item?.cover ?: MusicHub.current?.cover,
        outside = item?.outside ?: (MusicHub.episode?.podcast?.onYouTube == false))
}

/**
 * After the page's name, what OK does on the card that rests (Ponerla, y su radio después; Abrir), only while the focus is
 * in the rows: the page's hint on its title's line, in a scope of its own as [MusicTabsLight], so a card coming to rest
 * in the rows: the page's hint on its title's line, in a scope of its own as [MusicTabsGround], so a card coming to rest
 */
@Composable
private fun RowScope.MusicTabsNote(subject: State<MusicItem?>, focus: MusicFocus) {
    val inRows by remember(focus) { derivedStateOf { focus.focusedRow >= 0 } }
    val note = subject.value?.takeIf { inRows }?.let { musicSpotText(it).note }
    if (note != null) {
        KeyCaps(note, Modifier.align(Alignment.CenterVertically).padding(start = Gaps.CARDS.dp))
    }
}

private fun rowKey(tab: MusicTab, index: Int, shelf: Shelf) = "${tab.name}:$index:${shelf.title}"

/** The rows composed round the focused one: the one above (fading away) and two under it. */
private const val ROWS_ABOVE = 1
private const val ROWS_BELOW = 2
/** The covers ahead: after the first rows' own, this many of each row, one at a time. */
private const val PRELOAD_AFTER_MS = 600L
private const val PRELOAD_CARDS = 10

/**
 * Each row's first covers into Coil's memory, one at a time, a column across the rows before the next (Inicio's preload):
 * the requests are the cards' own (MusicCover at 260), so a card finds its cover by its key.
 */
private suspend fun preloadCovers(context: Context, shelves: List<Shelf>) {
    val loader = SingletonImageLoader.get(context)
    val order = (0 until PRELOAD_CARDS).flatMap { column -> shelves.mapNotNull { it.items.getOrNull(column) } }
    for (item in order) {
        if (item is PodcastEpisode) {
            // An episode's picture whole, as its card asks it
            loader.execute(wideRequest(context, item.cover ?: continue, EPISODE_PICTURE))
        } else {
            val url = MusicParse.sized(item.cover, 260) ?: continue
            loader.execute(coverRequest(context, url, 260, item.outside, plate = item is Station))
        }
        delay(20)
    }
}

/** The library's rows (signed in): Tus listas, Álbumes, Artistas and Canciones que te gustan, asked at once. */
private suspend fun libraryShelves(context: Context): List<Shelf> = coroutineScope {
    val tube = MusicHub.tube(context)
    val asks = listOf(
        R.string.music_lists to "FEmusic_liked_playlists",
        R.string.music_albums to "FEmusic_liked_albums",
        R.string.music_artists to "FEmusic_library_corpus_track_artists",
        R.string.music_liked to "VLLM",
    ).map { (label, id) ->
        async {
            runCatching {
                val answer = tube.browse(id)
                val items = if (id == "VLLM") MusicParse.collection(id, answer)?.songs.orEmpty().take(60)
                    else MusicParse.library(answer).first
                Shelf(context.getString(label), items)
            }.onFailure { if (it is CancellationException) throw it }.getOrNull()
        }
    }
    asks.awaitAll().filterNotNull().filter { it.items.isNotEmpty() }
}

/**
 * Música's tabs, the page's pills at the gutter ([PillsRow]), the kit's choices ([SelectChip]): Para ti, Biblioteca,
 * Pódcasts and Buscar, the one on show chosen; then, a card's gap further, what sounds while something is queued (Sonando
 * ahora: the status corner tells the song on the desktop alone), and the account, its icon and its word (Iniciar
 * sesión, or Cerrar sesión). Walking them keeps the page on show (the TV, 9 December 2026: passing over them switched the
 * whole page, three times along the bar); OK shows a tab ([onTab]), the focus staying on it. Down goes to the page
 * ([onDown]); Left from the first opens the rail, and the row's other end bumps.
 */
@Composable
private fun MusicTabsBar(focus: MusicFocus, signedIn: Boolean?, modifier: Modifier, onFocused: (Boolean) -> Unit,
                         onTab: (MusicTab) -> Unit, onDown: () -> Boolean, onSignIn: () -> Unit, onSignOut: () -> Unit) {
    val sounding = MusicHub.active
    val nowPlaying = LocalNowPlaying.current
    val parts = MusicTab.entries.size + (if (sounding) 1 else 0) + if (signedIn != null) 1 else 0
    fun keys(index: Int) = Modifier
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                Key.DirectionDown -> {
                    onDown()
                    true
                }
                // Up goes on to the status corner, as on every page (StatusCorner)
                else -> false
            }
        }
        .nudge(first = index == 0, last = index == parts - 1)
    PillsRow(bleed = GUTTER.dp, gap = Gaps.PIECES.dp, modifier = modifier.onFocusChanged { onFocused(it.hasFocus) }) {
        MusicTab.entries.forEachIndexed { index, each ->
            SelectChip(stringResource(each.label), on = each == focus.tab, tab = true, onClick = { onTab(each) },
                modifier = Modifier.focusRequester(focus.tabRequesters.getValue(each)).then(keys(index)), icon = each.icon)
        }
        if (sounding || signedIn != null) Spacer(Modifier.width(Gaps.CARDS.dp))
        if (sounding) SelectChip(stringResource(R.string.music_now_playing), on = false, onClick = nowPlaying,
            modifier = keys(MusicTab.entries.size), icon = MusicIcons.note)
        if (signedIn != null) {
            SelectChip(stringResource(if (signedIn) R.string.music_sign_out else R.string.music_sign_in), on = false,
                onClick = if (signedIn) onSignOut else onSignIn, modifier = keys(parts - 1),
                icon = if (signedIn) Icons.exit else Icons.user)
        }
    }
}

// ----- search -----------------------------------------------------------------------------------------------

// Buscar's field and keys (SearchPad, ui/Buscar.kt's), the page's content under its tabs
private const val FIELD_TOP = PageGrid.GRID_TOP
/** The results right of the keys, as Buscar's: the rows' headings from the field's top, their covers board 20's. */
private const val RESULTS_X = GUTTER + SearchPad.WIDTH + SearchPad.RESULTS_GAP
/** The room the results keep at their left for the first card's growth. */
private const val SEARCH_GAP = Space.S24
/** From a row's top to its covers: its heading (RowHeading) and the room for the focused cover's zoom. */
private const val SEARCH_TO_CARDS = ROW_HEADING_H + CARD_WORDS_GAP
/** A row of results from its heading to the next one's: the heading, the covers with their words (ShelfCard), a shelves' gap. */
private val SEARCH_ROW_H = SEARCH_TO_CARDS + shelfCardHeight(CardShape.MUSIC) + PageGrid.SHELF_GAP
private const val SEARCH_PAUSE = 500L

/**
 * Buscar of Música, as Buscar's: the field and the keys at the left ([SearchPad]: Voz Nocte's own listening, 123 the signs,
 * Borrar todo a key), and the songs, albums, artists, lists, pódcasts and episodes found at the right, each kind its own
 * row (the searches at once, YouTube Music's filters), kept by their words. The rows land as Inicio's ([Landing]), the
 * focused card's light the page's ([onFocused]). Up from the keys goes to the tabs ([onUp]); with the focus on them
 * ([onTabs]), the column glides back to its first row.
 */
@Composable
private fun MusicSearchView(focus: MusicFocus, firstKey: FocusRequester, onTabs: Boolean, onOpen: (MusicItem) -> Unit,
                            onUp: () -> Unit, onFocused: (MusicItem) -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val menus = LocalCardMenus.current
    var query by remember { mutableStateOf(MusicSearchState.query) }
    // A search under way (the loading mark where its rows come), and the words of one YouTube Music did not answer
    var asking by remember { mutableStateOf(false) }
    var failedFor by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    val results by produceState<MusicSearch?>(MusicSearchState.results, query, attempt) {
        MusicSearchState.query = query
        val words = query.trim()
        if (words.length < 2) {
            value = null
            return@produceState
        }
        synchronized(MusicCache) { MusicCache.searches[words] }?.let { value = it; return@produceState }
        delay(SEARCH_PAUSE)
        // Another query's rows go as this one is asked
        if (value?.query != words) value = null
        asking = true
        try {
            val found = runCatching { searchAll(context, words) }.onFailure { if (it is CancellationException) throw it }.getOrNull()
            if (found != null) {
                synchronized(MusicCache) { MusicCache.searches[words] = found }
                MusicSearchState.results = found
                value = found
            } else failedFor = words
        } finally {
            asking = false
        }
    }
    // Nocte's own listening, as Buscar's (VoiceInput.kt): the words in the field as they come
    val ear = rememberEar(onHeard = { query = it }, language = "es-ES")
    val voice = remember(ear) { ear.fieldVoice() }
    fun hear() {
        if (!ear.listen()) Out.i("music: no voice")
    }
    /** A key typed while Nocte listens: the typing wins, and the listening ends without a word. */
    fun quiet() {
        if (ear.on) ear.cancel(tell = false)
    }
    /** Up from the keys' first row: the tabs. */
    val upFromKeys = Modifier.onPreviewKeyEvent { event ->
        if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp) {
            onUp()
            true
        } else false
    }

    // The field and Buscar's keys (SearchPad): Up from their first row to the tabs, the focus coming down onto the first letter
    SearchPad(query, stringResource(R.string.music_search_hint), voice, onType = { typed ->
        quiet()
        query = (query + typed).take(60)
    }, onErase = {
        quiet()
        query = query.dropLast(1)
    }, onClear = {
        quiet()
        query = ""
    }, onVoice = { if (ear.on) ear.stop() else hear() }, modifier = Modifier.offset(GUTTER.dp, FIELD_TOP.dp), key = { name ->
        when {
            name == "key:0.0" -> Modifier.focusRequester(firstKey).then(upFromKeys)
            name.startsWith("key:0.") -> upFromKeys
            else -> Modifier
        }
    })

    // The results, each kind a row: the focused row's heading lands at the field's height, in one glide ([Landing])
    val found = results
    val shown = found?.let { search ->
        listOf(R.string.music_songs to search.songs, R.string.music_albums to search.albums,
            R.string.music_artists to search.artists, R.string.music_lists to search.playlists,
            R.string.podcast_row to search.podcasts, R.string.podcast_episodes_row to search.episodes)
            .filter { it.second.isNotEmpty() }
    }.orEmpty()
    // A new search starts at its first row
    LaunchedEffect(found?.query) {
        val keyed = focus.searchKey
        if (found == null || keyed == null || !keyed.startsWith("${found.query}:")) focus.searchRow = -1
    }
    val landing = rememberLanding(found?.query)
    fun land(index: Int) {
        val from = focus.searchRow.coerceAtLeast(0)
        if (index == from) return
        landing.land(((index - from) * SEARCH_ROW_H).toFloat() + landing.shift)
    }
    // The focus on the tabs (Back from the page, Up from the keys): the column back at its first row, no row's place told
    LaunchedEffect(onTabs) {
        if (!onTabs || focus.searchRow < 0) return@LaunchedEffect
        land(0)
        focus.searchRow = -1
    }
    val pivot = remember(density) { RowPivot(with(density) { SEARCH_GAP.dp.toPx() }) }
    val blank = query.trim().length < 2
    // Where there are no results, a sentence where they come (look.md, rule 11): the page's states, at the results' side
    val sentence = Modifier.widthIn(max = (PageGrid.W - RESULTS_X - GUTTER).dp)
    when {
        blank -> NothingState(Icons.search, stringResource(R.string.music_search_start_title), sentence.offset(RESULTS_X.dp, FIELD_TOP.dp),
            line = stringResource(R.string.music_search_start))
        found != null && found.empty -> NothingState(Icons.search, stringResource(R.string.music_search_none, found.query),
            sentence.offset(RESULTS_X.dp, FIELD_TOP.dp), line = stringResource(R.string.search_none_line))
        found == null && !asking && failedFor == query.trim() ->
            MusicFailed(stringResource(R.string.music_failed_title), onRetry = {
                // The button goes with its sentence: the focus back on the keys
                runCatching { firstKey.requestFocus() }
                failedFor = null
                attempt++
            }, sentence.offset(RESULTS_X.dp, FIELD_TOP.dp))
    }
    PageLoading(asking && found == null && !blank)
    if (!blank && found != null) {
        // Up and Down go from row to row by their order, from the first up to the tabs, as on the other tabs, and past the last
        // nowhere: they went to the keys
        fun step(way: Int): Boolean {
            val at = focus.searchRow
            if (at + way < 0) {
                onUp()
                return true
            }
            fun rowAt(index: Int) = shown.getOrNull(index)?.let { focus.searchRows["${found.query}:${it.first}"] }
            val to = rowAt(at + way)
            if (at + way >= shown.size) EdgeBump.bump(FocusDirection.Down)
            else if (to != null) rowAt(at)?.goTo(to) ?: to.home()
            return true
        }
        // A row going up passes out of the column at the field's height, fading (Inicio's shelves under the spotlight)
        Box(Modifier
            .heldWaits { landing.shift }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionUp -> step(-1)
                    Key.DirectionDown -> step(1)
                    else -> false
                }
            }
            .offset(y = (FIELD_TOP - SEARCH_GAP).dp)
            .fillMaxWidth()
            .height((PageGrid.H - FIELD_TOP + SEARCH_GAP).dp)
            .clipToBounds()) {
            Box(Modifier
                .offset(x = (RESULTS_X - SEARCH_GAP).dp, y = SEARCH_GAP.dp)
                .width((PageGrid.W - RESULTS_X + SEARCH_GAP).dp)
                .landsOn(landing) { focus.searchRow.coerceAtLeast(0) * SEARCH_ROW_H }) {
                shown.forEachIndexed { index, (label, items) ->
                    val id = "${found.query}:$label"
                    key(id) {
                        Box(Modifier.offset(y = (index * SEARCH_ROW_H).dp)) {
                            Faded(shown = focus.searchRow <= index) {
                                val rowFocus = focus.searchRows.getOrPut(id) { RowFocus() }
                                SearchRow(stringResource(label), items, rowFocus, focus.searchStates.getOrPut(id) { LazyListState() },
                                    focused = focus.searchRow == index, pivot = pivot,
                                    onFocused = { item ->
                                        land(index)
                                        focus.searchRow = index
                                        focus.searchKey = id
                                        onFocused(item)
                                    },
                                    onOpen = onOpen,
                                    onHeld = { item ->
                                        menus.music(context, item, open = { onOpen(item) }, focusBack = { rowFocus.restore() })
                                    })
                            }
                        }
                    }
                }
            }
        }
    }
}

/** What Buscar of Música had last, so it opens again as it was left (the shots set it). */
internal object MusicSearchState {
    @Volatile var query = ""
    @Volatile var results: MusicSearch? = null
}

/**
 * A search's row of results, as readable as Buscar's (the household found smaller ones «muy pequeños», 9 December 2026):
 * its heading (how many, or where the focus stands), square covers of 240 (an artist's round, an episode's wide), the
 * focused one coming to the row's first place. Left from the first goes back to the keys.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchRow(title: String, items: List<MusicItem>, focus: RowFocus, state: LazyListState, focused: Boolean,
                      pivot: BringIntoViewSpec, onFocused: (MusicItem) -> Unit, onOpen: (MusicItem) -> Unit, onHeld: (MusicItem) -> Unit) {
    Box(Modifier.fillMaxWidth().height(SEARCH_ROW_H.dp)) {
        MusicRowHeading(title, items.size.toString().takeIf { !focused }, focus, focused, items.size, start = SEARCH_GAP)
        CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
            LightRow(state = state,
                modifier = Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true)
                    .offset(y = (SEARCH_TO_CARDS - LIFT_ROOM_TOP).dp).then(focus.row(list = state)),
                contentPadding = PaddingValues(start = SEARCH_GAP.dp, end = GUTTER.dp, top = LIFT_ROOM_TOP.dp, bottom = LIFT_ROOM_BOTTOM.dp),
                horizontalArrangement = Arrangement.spacedBy(CardShape.MUSIC.gap.dp)) {
                itemsIndexed(items, key = { index, item -> "${item.key}#$index" }) { index, item ->
                    MusicCard(item, focus.card(index, items.size).nudge(first = false, last = index == items.lastIndex),
                        Modifier.liftedItem().leavingFade(state, index, CardShape.MUSIC.gap.dp),
                        onFocused = { onFocused(item) }, onClick = { onOpen(item) },
                        // OK held on what Mi lista can hold: its menu; on a song it is OK, as before
                        onLongClick = if (MusicSaved.savable(item)) ({ onHeld(item) }) else null)
                }
            }
        }
    }
}

/**
 * The searches at once: songs, albums, artists and featured and community lists (YouTube Music's filters), YouTube's
 * pódcasts and their episodes (its chips for them), and Apple's directory's podcasts (through the outside client), those
 * of a name YouTube has already left out.
 */
private suspend fun searchAll(context: Context, words: String): MusicSearch = coroutineScope {
    val tube = MusicHub.tube(context)
    fun ask(params: String) = async {
        runCatching { MusicParse.search(tube.search(words, params)) }.onFailure { if (it is CancellationException) throw it }
            .getOrDefault(emptyList())
    }
    val songs = ask(SONGS)
    val albums = ask(ALBUMS)
    val artists = ask(ARTISTS)
    val lists = ask(LISTS)
    val podcasts = async {
        runCatching { Podcasts.search(context, words) }.onFailure { if (it is CancellationException) throw it }.getOrDefault(emptyList())
    }
    val tubePodcasts = async {
        runCatching { TubePodcasts.search(context, words) }.onFailure { if (it is CancellationException) throw it }
            .getOrDefault(emptyList<Podcast>() to emptyList())
    }
    val (shows, episodes) = tubePodcasts.await()
    // YouTube's shows first (where the household watches them), then Apple's of another name
    val names = shows.map { it.title.trim().lowercase() }.toSet()
    MusicSearch(words, songs.await().filterIsInstance<Song>(), albums.await().filterIsInstance<Collection>(),
        artists.await().filterIsInstance<Artist>(), lists.await().filterIsInstance<Collection>(),
        shows + podcasts.await().filter { it.title.trim().lowercase() !in names }, episodes)
}

// YouTube Music's search filters (its chips' params, December 2026)
private const val SONGS = "EgWKAQIIAWoSEAUQCRADEAQQEBAKEA4QFRAR"
private const val ALBUMS = "EgWKAQIYAWoSEAUQCRADEAQQEBAKEA4QFRAR"
private const val ARTISTS = "EgWKAQIgAWoSEAUQCRADEAQQEBAKEA4QFRAR"
private const val LISTS = "EgeKAQQoADgBahIQBRAJEAMQBBAQEAoQDhAVEBE%3D"

// ----- an album's or a playlist's page -------------------------------------------------------------------------

/**
 * An album, a playlist or a mix, on its cover's light: its cover whole at the left, its kind, its name and who made it under
 * it, and Reproducir, Aleatorio, the artist's page and Mi lista's heart ([CoverColumn]); beside it its songs (more as the
 * list nears its end). OK on a song plays the list from it and opens Sonando ahora. Back from the songs goes to
 * Reproducir, the list back at its top; from there, out.
 */
@Composable
private fun CollectionView(collection: Collection, onPlaying: () -> Unit, onArtist: (Artist) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val covered = LocalCovered.current
    val play = remember { FocusRequester() }
    val retry = remember { FocusRequester() }
    // Right from the buttons: the first song in view, not the one level with them
    val firstSong = remember { FocusRequester() }
    val list = rememberLazyListState()
    // The focus in the songs: Back brings it to Reproducir first
    var inList by remember { mutableStateOf(false) }
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var more by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    val page by produceState<MusicLoad<CollectionPage>>(
        synchronized(MusicCache) { MusicCache.pages[collection.id] }?.let { MusicLoad.Ready(it) } ?: MusicLoad.Loading,
        collection.id, attempt) {
        val kept = synchronized(MusicCache) { MusicCache.pages[collection.id] }
        if (kept == null) {
            value = MusicLoad.Loading
            value = musicLoad {
                MusicParse.collection(collection.id, MusicHub.tube(context).browse(collection.id)) ?: throw MusicException(404)
            }
        }
        (value as? MusicLoad.Ready)?.value?.let { found ->
            synchronized(MusicCache) { MusicCache.pages[collection.id] = found }
            songs = found.songs
            more = found.more
        }
    }
    val shown = (page as? MusicLoad.Ready)?.value
    val failed = page is MusicLoad.Failed
    // More songs as the list nears its end (a long playlist, the liked songs)
    val nearEnd by remember { derivedStateOf { (list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= songs.size - 8 } }
    LaunchedEffect(nearEnd, more) {
        val token = more ?: return@LaunchedEffect
        if (!nearEnd) return@LaunchedEffect
        val (items, next) = runCatching { MusicParse.continued(MusicHub.tube(context).more(token)) }.getOrNull() ?: return@LaunchedEffect
        songs = songs + items.filterIsInstance<Song>().map { it.copy(cover = it.cover ?: shown?.cover) }
        more = next
    }
    fun start(index: Int, shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        if (shuffle) MusicHub.playAll(context, songs, shuffle = true, playlistId = shown?.playlistId)
        else MusicHub.play(context, songs, index, shown?.playlistId ?: collection.playlistId)
        scope.launch { MusicRecent.played(context, collection.copy(cover = collection.cover ?: shown?.cover)) }
        onPlaying()
    }
    // The focus on Reproducir as its songs come, and again as what covered it closes; on Reintentar where they did not
    LaunchedEffect(shown != null, failed, covered) {
        if (covered || (shown == null && !failed)) return@LaunchedEffect
        awaitFrame()
        runCatching { (if (failed) retry else play).requestFocus() }
    }
    val numbered = collection.kind == CollectionKind.ALBUM || collection.kind == CollectionKind.SINGLE

    /** Back from the songs: the list back at its top, the focus on Reproducir. */
    fun toStart(): Boolean {
        scope.launch { if (Motion.less) list.scrollToItem(0) else list.animateScrollToItem(0) }
        return runCatching { play.requestFocus() }.getOrDefault(false)
    }
    Page(Modifier
        .drawWithContent { if (!covered) drawContent() }
        .onPreviewKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown && event.key == Key.Back) {
                backOnRows(atStart = !inList, toStart = ::toStart, out = onBack)
                true
            } else false
        },
        canvas = { MusicGround(shown?.cover ?: collection.cover, seed = collection.key) }, shade = false) {
        // Who made it, unless it is the account itself (one of the household's own lists)
        val by = AccountWords.line(shown?.by?.name ?: collection.subtitle, AccountName.current)
        CoverColumn(kindWord(collection.kind), shown?.title ?: collection.title,
            listOfNotNull(by.takeIf { it.isNotEmpty() }, shown?.detail?.takeIf { it.isNotEmpty() }).joinToString(" · "), cover = {
                MusicCover(shown?.cover ?: collection.cover, PAGE_COVER_ASK, Modifier.matchParentSize(), seed = collection.key)
            }) {
            // The actions: Reproducir, and under it, in one strip, Aleatorio, its maker's page and Mi
            // lista, last, so nothing before it moves. Right from them, on to the songs
            val author = shown?.by
            val authorId = author?.id?.takeIf { it.startsWith("UC") }
            CoverActions(GroupButton(Icons.play, stringResource(R.string.play), Modifier.focusRequester(play)) { start(0) }, listOfNotNull(
                GroupButton(MusicIcons.shuffle, stringResource(R.string.music_shuffle), key = "shuffle") { start(0, shuffle = true) },
                if (author != null && authorId != null) GroupButton(Icons.user, stringResource(R.string.music_artist), key = "artist") {
                    onArtist(Artist(authorId, author.name, "", null))
                } else null,
                // Mi lista keeps it as its card draws it: the page's name, cover and maker where the card had none (an
                // album opened from Sonando ahora)
                myListButton(collection.copy(title = shown?.title ?: collection.title, cover = collection.cover ?: shown?.cover,
                    subtitle = collection.subtitle.ifEmpty { shown?.by?.name.orEmpty() })),
            ), right = if (songs.isNotEmpty()) firstSong else retry.takeIf { failed })
        }
        Beside({ ListHeading(stringResource(R.string.music_songs), songs.size.takeIf { more == null }) }) {
            val at = Modifier.padding(start = MusicGrid.ROW_IN.dp, top = Space.S24.dp)
            if (failed) MusicFailed(stringResource(R.string.music_failed_title), onRetry = {
                runCatching { play.requestFocus() }
                attempt++
            }, at, Modifier.focusRequester(retry))
            LoadingMark(page is MusicLoad.Loading, Modifier.fillMaxSize())
            BesideList(list, Modifier.padding(top = MUSIC_LIST_TOP.dp).onFocusChanged { inList = it.hasFocus }) {
                itemsIndexed(songs, key = { index, song -> "${song.id}#$index" }) { index, song ->
                    SongRow(song, if (numbered) index + 1 else null,
                        if (index == list.firstVisibleItemIndex) Modifier.focusRequester(firstSong) else Modifier,
                        onClick = { start(index) })
                }
            }
        }
    }
}

// ----- an artist's page ------------------------------------------------------------------------------------

/** An artist's rows under their head (the ficha's, make.py), and where a focused row's heading lands: the window's top. */
private const val ARTIST_ROWS = 768
private const val ARTIST_LAND = MusicGrid.TOP

/**
 * An artist, a title's page for a person (the kit's [Spotlight]): their picture in the window, their name beside it, and
 * Aleatorio, Mix and Mi lista's heart under it; then their rows, the page gliding up to each. Back from the rows goes to the
 * buttons, every row back at its first card; from them back where the page was opened.
 */
@Composable
private fun ArtistView(artist: Artist, onOpen: (MusicItem) -> Unit, onPlaying: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val covered = LocalCovered.current
    val menus = LocalCardMenus.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val first = remember { FocusRequester() }
    val rows = remember { HashMap<Int, RowFocus>() }
    val rowStates = remember { HashMap<Int, LazyListState>() }
    var focusedRow by remember { mutableIntStateOf(-1) }
    var attempt by remember { mutableIntStateOf(0) }
    val retry = remember { FocusRequester() }
    val page by produceState<MusicLoad<ArtistPage>>(
        synchronized(MusicCache) { MusicCache.artists[artist.id] }?.let { MusicLoad.Ready(it) } ?: MusicLoad.Loading, artist.id, attempt) {
        if (value is MusicLoad.Ready) return@produceState
        value = MusicLoad.Loading
        value = musicLoad { MusicParse.artist(artist.id, MusicHub.tube(context).browse(artist.id)) ?: throw MusicException(404) }
        (value as? MusicLoad.Ready)?.value?.let { found -> synchronized(MusicCache) { MusicCache.artists[artist.id] = found } }
    }
    val shown = (page as? MusicLoad.Ready)?.value
    val failed = page is MusicLoad.Failed
    // How far up the page is with the focus on a row: its heading at the window's top; on the buttons, where it opened
    fun up(index: Int) = if (index < 0) 0 else ARTIST_ROWS + index * MUSIC_ROW_H - ARTIST_LAND
    val landing = rememberLanding()
    fun land(index: Int) {
        if (index == focusedRow) return
        landing.land((up(index) - up(focusedRow)).toFloat() + landing.shift)
    }
    val pivot = rememberRowPivot()

    /** Back from the rows: every row back at its first card (the one walked along gliding there), the focus on the buttons. */
    fun toButtons(): Boolean {
        rows.values.forEach { it.moved(0) }
        for ((index, state) in rowStates) {
            if (state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset == 0) continue
            if (index == focusedRow && !Motion.less) scope.launch { state.animateScrollToItem(0) } else state.requestScrollToItem(0)
        }
        return runCatching { first.requestFocus() }.getOrDefault(false)
    }
    // The focus on the first button as the page comes, back on its card as what covered it closes; on Reintentar where the
    // artist did not come
    LaunchedEffect(shown != null, failed, covered) {
        if (covered || (shown == null && !failed)) return@LaunchedEffect
        awaitFrame()
        if (focusedRow < 0 || rows[focusedRow]?.restore() != true) runCatching { (if (failed) retry else first).requestFocus() }
    }
    fun start(begin: Start?) {
        val videoId = begin?.videoId ?: return
        MusicHub.radioFrom(context, videoId, begin.playlistId, begin.params)
        onPlaying()
    }
    Page(Modifier
        .drawWithContent { if (!covered) drawContent() }
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown || event.key != Key.Back) return@onPreviewKeyEvent false
            backOnRows(atStart = focusedRow < 0, toStart = ::toButtons, out = onBack)
            true
        },
        canvas = { BrisaGround() }, shade = false) {
        val name = shown?.name ?: artist.title
        val line = (shown?.subtitle ?: artist.subtitle).takeIf { it.isNotEmpty() }
        Spotlight(SpotWords(Separators.kit(name), artist.id, stringResource(R.string.music_artist), facts = listOfNotNull(line)),
            picture = { ArtistPicture(artist, shown?.banner, waiting = page is MusicLoad.Loading) }, rise = { with(density) { (up(focusedRow) - landing.shift).dp.toPx() } }, actions = {
                Faded(shown = focusedRow < 0) {
                    ActionRow(GroupButton(MusicIcons.shuffle, stringResource(R.string.music_shuffle), Modifier.focusRequester(first)) { start(shown?.shuffle) },
                        listOfNotNull(
                            shown?.radio?.let { radio -> GroupButton(MusicIcons.radio, stringResource(R.string.music_radio), key = "radio") { start(radio) } },
                            // Mi lista keeps them as their card draws them: the page's name and line where the card had none (an
                            // artist opened from an album's page or Sonando ahora)
                            myListButton(artist.copy(title = name, subtitle = artist.subtitle.ifEmpty { shown?.subtitle.orEmpty() })),
                        ), Modifier.onFocusChanged {
                            if (!it.hasFocus) return@onFocusChanged
                            land(-1)
                            focusedRow = -1
                        })
                }
            })
        if (failed) MusicFailed(stringResource(R.string.music_failed_title), onRetry = {
            runCatching { first.requestFocus() }
            attempt++
        }, Modifier.offset(GUTTER.dp, ARTIST_ROWS.dp), Modifier.focusRequester(retry))
        PageLoading(page is MusicLoad.Loading)
        Box(Modifier
            .fillMaxWidth()
            .offset(y = ARTIST_ROWS.dp)
            .landsOn(landing) { up(focusedRow) }) {
            shown?.shelves.orEmpty().forEachIndexed { index, shelf ->
                Box(Modifier.offset(y = (index * MUSIC_ROW_H).dp)) {
                    Faded(shown = focusedRow <= index) {
                        MusicRowView(shelf, pivot, rows.getOrPut(index) { RowFocus() }, focused = focusedRow == index,
                            onFocused = { _, _ ->
                                land(index)
                                focusedRow = index
                            }, onClick = { _, item -> onOpen(item) },
                            rowState = rowStates.getOrPut(index) { LazyListState() },
                            onLongClick = { _, item ->
                                menus.music(context, item, open = { onOpen(item) }, focusBack = {
                                    if (rows[index]?.restore() != true) runCatching { first.requestFocus() }
                                })
                            })
                    }
                }
            }
        }
    }
}

/**
 * An artist's picture in the window: their banner over it whole; without one, their photo whole in its middle on its own
 * colour, or a person where there is none. Nothing while the page is asked for ([waiting]) and may still have a banner.
 */
@Composable
private fun BoxScope.ArtistPicture(artist: Artist, banner: String?, waiting: Boolean) {
    if (banner != null) {
        HeroBackdrop(MusicParse.sizedWide(banner, ArtBlend.W, ArtBlend.H))
        return
    }
    if (waiting) return
    if (artist.cover == null) {
        rememberCoverTone(null, seed = artist.key)
        NightCover(artist.key, Modifier.matchParentSize(), Icons.user)
        return
    }
    rememberCoverTone(artist.cover, seed = artist.key)
    CoverInWindow(artist.cover, artist.key, Icons.user)
}
