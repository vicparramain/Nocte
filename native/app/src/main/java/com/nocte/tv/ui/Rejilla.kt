package com.nocte.tv.ui

import android.content.Context
import android.os.SystemClock
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.NocteApp
import com.nocte.tv.daily.FreeKeeper
import com.nocte.tv.jellyfin.ElsewhereMark
import com.nocte.tv.jellyfin.Libraries
import com.nocte.tv.jellyfin.LibraryPrefs
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.Shelf
import com.nocte.tv.jellyfin.ShelfData
import com.nocte.tv.jellyfin.ShelfTitle
import com.nocte.tv.jellyfin.ShelfView
import com.nocte.tv.jellyfin.Shelves
import com.nocte.tv.jellyfin.Show
import com.nocte.tv.jellyfin.Sort
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.ui.look.STATES_TOP
import com.nocte.tv.ui.look.seenMark
import com.nocte.tv.ui.look.BrisaGround
import com.nocte.tv.ui.look.FailedState
import com.nocte.tv.ui.look.LetterIndex
import com.nocte.tv.ui.look.LettersColumn
import com.nocte.tv.ui.look.NoJellyfinState
import com.nocte.tv.ui.look.NothingState
import com.nocte.tv.ui.look.ROW_HEADING_H
import com.nocte.tv.ui.look.StateAction
import com.nocte.tv.ui.look.shelfGap
import com.nocte.tv.ui.look.FollowedBy
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.PillsRow
import com.nocte.tv.ui.look.CardBar
import com.nocte.tv.ui.look.CardShape
import com.nocte.tv.ui.look.Counter
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LiftCard
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.PageLoading
import com.nocte.tv.ui.look.RowHeading
import com.nocte.tv.ui.look.SelectChip
import com.nocte.tv.ui.look.nudge
import com.nocte.tv.ui.look.rememberLazyFollow
import com.nocte.tv.ui.look.Moves
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID
import androidx.compose.ui.graphics.vector.ImageVector

// The grid's page, in board pixels, on the plain ground: the place's name, how many it holds and in what order beside it
// (make.py's .place and .count); its chips under it (board 11); its posters (board 17), at the size every poster of the app
// has, five to a row from the gutter, the kit's one gap between cards
/** The chips' line, under the place's name (PageHead): the page's grid's. */
private const val PILLS_TOP = PageGrid.PILLS_TOP
/**
 * Where the first row stands and every focused row lands: under the chips, a focused poster's growth, its ring and a
 * focused chip's between them with room to spare. A page with nothing in it says so here, and its loading mark comes here.
 */
private const val FIRST_ROW = STATES_TOP
/** Where a row going up ends as it fades: right under the chips' own ring. */
private const val WINDOW_TOP = PILLS_TOP + PageGrid.PILLS_H + Space.S12
private const val LAND = FIRST_ROW - WINDOW_TOP
/** Six across, filling the page to the clock's edge ([CardShape.GRID]), and between two of them, across and down. */
private const val COLUMNS = 6
private val CARD = CardShape.GRID
private val GAP = CARD.gap
/** A row's posters and their gaps. */
private val ROW_W = COLUMNS * CARD.w + (COLUMNS - 1) * GAP
/** From a row's top to the next one's. */
private val PITCH = CARD.h + GAP
/** The free block's heading, over its first row as every shelf's over its cards: its line, and from it to them. */
private val FREE_HEAD = ROW_HEADING_H + shelfGap(CARD)
/** The heading stands this much lower than the grid's gap leaves it, clear of a focused poster's ring over it. */
private const val FREE_LOWER = Space.S16
/** How far a row going up travels from the landing line while it fades away. */
private const val FADE_SPAN = 160

private enum class Panel { SORT, GENRE }

/**
 * Each shelf as last heard this session, with the library switches it was heard under: opened again, a grid draws at
 * once while it asks again (not after a library was switched off or on).
 */
private object ShelfCache {
    val shelves = HashMap<Shelf, Pair<Int, ShelfData>>()
    /** Each shelf's free block as last worked out, drawn at once as the grid opens again. */
    val free = HashMap<Shelf, Pair<Int, List<ShelfTitle>>>()
}

/** The place a grid stands for: its own, or Inicio's for a library's or a genre's, opened from Inicio's tiles. */
internal fun Shelf.place(): Place = when (this) {
    Shelf.MOVIES -> Place.MOVIES
    Shelf.SERIES -> Place.SERIES
    Shelf.ANIME -> Place.ANIME
    Shelf.DOCUMENTARIES -> Place.DOCUMENTARIES
    is Shelf.Library, is Shelf.Genre -> Place.HOME
}

/** The shelf a place shows, if it is one of the grids. */
fun Place.shelf(): Shelf? = when (this) {
    Place.MOVIES -> Shelf.MOVIES
    Place.SERIES -> Shelf.SERIES
    Place.ANIME -> Shelf.ANIME
    Place.DOCUMENTARIES -> Shelf.DOCUMENTARIES
    else -> null
}

/**
 * One of the places' grids (Películas, Series, Anime, Documentales, a library's, a genre's): the place's name and count,
 * its pills (Anime's and Documentales' kinds, the order, Sin ver, 4K, Género, Solo en Nocte, Quitar filtros), its titles
 * five to a row, and with Título's order the letters down the right. Jellyfin sends the shelf once; every order and
 * filter is the device's ([Shelves]). The order is kept per shelf; the filters last while it is open. After Jellyfin's
 * titles, those free on the household's services (Gratis en tus servicios: FreeKeeper's catalogue, made in the
 * background, never asked for as the grid opens), sorted and filtered the same way; OK on one opens its service's app.
 */
@Composable
fun RejillaScreen(shelf: Shelf, refresh: Int, onOpen: (Title) -> Unit, onPlay: (UUID, Int) -> Unit, onPlace: (Place) -> Boolean,
                  onBack: () -> Unit) {
    val context = LocalContext.current
    // A library switched off or on, or taken out of this place or put back (Ajustes › Inicio): the shelf is heard again,
    // none of what it held drawn meanwhile
    val libraries = LibraryPrefs.gridVersion
    var data by remember(shelf, libraries) { mutableStateOf(ShelfCache.shelves[shelf]?.takeIf { it.first == libraries }?.second) }
    // Jellyfin asked for the shelf: until its first titles the loading mark shows where the grid comes
    var asking by remember(shelf) { mutableStateOf(false) }
    // Jellyfin not set up, or silent with nothing on show ([failed]): the kit's state where the grid comes, and what to do;
    // Reintentar asks again ([asked])
    var noJellyfin by remember(shelf) { mutableStateOf(false) }
    var failed by remember(shelf) { mutableStateOf(false) }
    var asked by remember(shelf) { mutableIntStateOf(0) }
    LaunchedEffect(shelf) {
        val server = NocteApp.of(context).server() ?: return@LaunchedEffect
        launch { Seen.refresh(server) }
        if (shelf != Shelf.MOVIES) Freshness.refresh(server)
    }
    LaunchedEffect(shelf, refresh, libraries, asked) {
        val server = NocteApp.of(context).server()
        if (server == null) {
            noJellyfin = true
            return@LaunchedEffect
        }
        val started = SystemClock.uptimeMillis()
        var first = true
        asking = true
        runCatching {
            withContext(Dispatchers.IO) {
                server.shelf(shelf) { update ->
                    // The shelf read again just as it was (the grid opened again, nothing new in Jellyfin) leaves the grid as
                    // it is: an equal one in its place composed every card in sight again (compared here, off the main thread)
                    val same = update.done && update == data
                    Moves.calm()
                    withContext(Dispatchers.Main) {
                        // A shelf heard before stays on show until the new one is whole
                        if (!same && (update.done || ShelfCache.shelves[shelf]?.first != libraries)) data = update
                        if (update.done) ShelfCache.shelves[shelf] = libraries to update
                    }
                    if (first) {
                        first = false
                        Out.i("rejilla: $shelf, first ${update.titles.size} in ${SystemClock.uptimeMillis() - started} ms")
                    }
                }
            }
        }
            .onSuccess {
                noJellyfin = false
                failed = false
                Out.i("rejilla: $shelf, ${data?.titles?.size} titles in ${SystemClock.uptimeMillis() - started} ms")
            }
            .onFailure {
                if (it !is CancellationException) {
                    Out.failure("rejilla: Jellyfin failed", it)
                    // What was on show stays; only an empty grid says so, in the household's words (the log keeps why)
                    if (data == null) failed = true
                }
            }
        // A newer read took over when this one was cancelled: it says when it is done
        if (isActive) asking = false
    }
    // The free titles after Jellyfin's, once its shelf is whole: one entry a title, Jellyfin's first
    var free by remember(shelf, libraries) { mutableStateOf(ShelfCache.free[shelf]?.takeIf { it.first == libraries }?.second.orEmpty()) }
    val whole = data?.takeIf { it.done }
    LaunchedEffect(shelf, libraries, whole?.titles?.size) {
        val titles = whole?.titles ?: return@LaunchedEffect
        val started = SystemClock.uptimeMillis()
        val block = runCatching { withContext(Dispatchers.IO) { FreeKeeper.block(context, shelf, titles) } }
            .onFailure { if (it !is CancellationException) Out.failure("rejilla: the free titles", it) }.getOrNull() ?: return@LaunchedEffect
        free = block
        ShelfCache.free[shelf] = libraries to block
        if (block.isNotEmpty()) Out.i("rejilla: $shelf, ${block.size} free titles in ${SystemClock.uptimeMillis() - started} ms")
    }
    val scope = rememberCoroutineScope()
    RejillaContent(shelf, data, onOpen, onPlace, onBack, onPlay, loading = asking && data == null, free = free,
        onOutside = { mark, name -> openOnService(context, scope, mark, name) }, noJellyfin = noJellyfin, failed = failed,
        onRetry = {
            failed = false
            asking = true
            asked++
        })
}

/**
 * A shelf's grid on the plain ground, no artwork behind it: the place's name, its count and its chips; then its posters, each
 * focused row landing on the first one's line in one decelerating glide, the row above fading as it goes up; beside them, with
 * Título's order, the index of letters. [loading] while Jellyfin's first titles for it have not come (the loading mark where
 * they will); [noJellyfin], none set up; [failed], Jellyfin silent with nothing on show, [onRetry] asking it again. [free]:
 * the titles free on the household's services, after Jellyfin's under their own heading; OK on one goes to [onOutside].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RejillaContent(shelf: Shelf, data: ShelfData?, onOpen: (Title) -> Unit, onPlace: (Place) -> Boolean,
                           onBack: () -> Unit, onPlay: (UUID, Int) -> Unit = { _, _ -> }, loading: Boolean = false,
                           free: List<ShelfTitle> = emptyList(), onOutside: (ElsewhereMark, String) -> Unit = { _, _ -> },
                           noJellyfin: Boolean = false, failed: Boolean = false, onRetry: () -> Unit = {}) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val covered = LocalCovered.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("shelves", Context.MODE_PRIVATE) }
    var view by remember(shelf) {
        val kept = prefs.getString("sort.${shelf.key}", null)?.let { name -> Sort.entries.firstOrNull { it.name == name } }
        mutableStateOf(ShelfView(sort = kept ?: Sort.ADDED))
    }
    fun change(next: ShelfView) {
        if (next.sort != view.sort) prefs.edit().putString("sort.${shelf.key}", next.sort.name).apply()
        view = next
    }
    // A film watched in another library's copy is watched here too, Sin ver included (Seen); a mark set from a card's
    // menu shows on its card at once and moves it once the shelf is read again
    val watched = Seen.copies
    val all = remember(data, watched) {
        val titles = data?.titles.orEmpty()
        if (watched.isEmpty()) titles else titles.map { if (!it.played && it.title.id in watched) it.copy(played = true) else it }
    }
    val shown = remember(all, view) { Shelves.apply(all, view) }
    // The free block, sorted and filtered as Jellyfin's; none with Solo en Nocte
    val freeShown = remember(free, view) { if (view.onlyNocte) emptyList() else Shelves.apply(free, view) }
    val total = shown.size + freeShown.size
    /** A card by its place: Jellyfin's first, then the free block's. */
    fun cardAt(index: Int): ShelfTitle? = if (index < 0) null else shown.getOrNull(index) ?: freeShown.getOrNull(index - shown.size)
    val withLetters = view.sort == Sort.TITLE
    val letters = remember(shown, withLetters) { if (withLetters) Shelves.letters(shown) else emptyMap() }
    // Half a screen of posters composed ahead and kept behind, so a held key finds the next rows made
    val gridState = rememberLazyGridState(remember { LazyLayoutCacheWindow(ahead = (PageGrid.H / 2).dp, behind = (PageGrid.H / 2).dp) })
    // The grid is laid out a row's pitch beyond its window each way (out of sight): the row the focus goes to is there
    // whole however far the glide still has to go, so Up and Down find the card in their column (Compose's search beyond a
    // lazy grid's edge takes the nearest card: the last of the row above, the first of the row below)
    val passing = remember(density) {
        with(density) { Passing((LAND + PITCH).dp.toPx(), PITCH.dp.toPx(), FADE_SPAN.dp.toPx()) }
    }
    val pivot = remember(density) { GridPivot(passing.land, with(density) { FREE_HEAD.dp.toPx() }) }
    val gridFollow = rememberLazyFollow(gridState)
    val followed = remember(pivot, gridFollow) { FollowedBy(pivot, gridFollow) }
    val overLandPx = with(density) { LAND.dp.toPx() }
    val pitchPx = with(density) { PITCH.dp.toPx() }
    val root = remember { FocusRequester() }
    // What a page with nothing to show offers to do: its state's button
    val doing = remember { FocusRequester() }
    val pillFocus = remember { RowFocus() }
    val cards = remember { HashMap<Int, FocusRequester>() }
    val letterFocus = remember { HashMap<Char, FocusRequester>() }
    // Where the focus is: -1 the pills (or the top bar), a card's index, or the letters
    var focusedCard by remember { mutableIntStateOf(-1) }
    // The card the grid was last left on, for Down from the pills
    var lastCard by remember { mutableIntStateOf(0) }
    var inLetters by remember { mutableStateOf(false) }
    var jumped by remember { mutableStateOf<Char?>(null) }
    var panel by remember { mutableStateOf<Panel?>(null) }
    // The page itself holds the focus while it has nothing to focus (Jellyfin's first answer, an empty place); [holding],
    // the focus anywhere on the page (its pills, the top bar)
    var onRoot by remember { mutableStateOf(false) }
    var holding by remember { mutableStateOf(false) }
    // The grid's glide to a letter's first title, or back to its top: the next one takes over from where it is
    val glide = remember { arrayOfNulls<Job>(1) }
    // A place with nothing in it, or Jellyfin silent with nothing on show: no pills, nothing to sort or filter
    val nothing = all.isEmpty() && free.isEmpty() && !loading && (data?.done == true || noJellyfin || failed)

    val menus = LocalCardMenus.current
    /** What the cards' menus do here: a title's page over the grid, the player, a free title's service's app. */
    val actions = remember(onOpen, onPlay, onOutside) { CardActions(open = onOpen, play = onPlay, outside = onOutside) }

    fun focusCard(index: Int): Boolean = runCatching { cards[index]?.requestFocus() == true }.getOrDefault(false)
    /** The first card the window shows: the grid's first in sight, not the row it keeps out of sight above. */
    fun firstInWindow(): Int = gridState.layoutInfo.visibleItemsInfo
        .firstOrNull { it.offset.y + it.size.height > -overLandPx }?.index ?: gridState.firstVisibleItemIndex
    /** The button of the state on show, where the page has nothing else ([doing]). */
    fun focusDoing(): Boolean = runCatching { doing.requestFocus() }.getOrDefault(false)
    /** The focus back where it was: a card, the pills or a state's button; false where none can take it. */
    fun standBack(): Boolean = focusedCard >= 0 && focusCard(focusedCard.coerceAtMost(total - 1)) || pillFocus.restore() ||
        focusCard(0) || focusDoing()
    /** The same; the page itself while it loads. */
    fun focusBack() {
        if (!standBack()) runCatching { root.requestFocus() }
    }
    /** Down from the pills: the card the grid was left on, else its first one in view, else the state's button. */
    fun intoGrid(): Boolean = focusCard(lastCard.coerceIn(0, maxOf(total - 1, 0))) ||
        focusCard(firstInWindow().coerceAtMost(maxOf(shown.size - 1, 0))) || total == 0 && focusDoing()
    /** The card a focused one is: where the grid lands it (the free block's first row with its heading), and the hero's. */
    fun focused(index: Int) {
        pivot.headed = freeShown.isNotEmpty() && index >= shown.size && index - shown.size < COLUMNS
        focusedCard = index
        lastCard = index
        inLetters = false
    }
    /** Ajustes › Tu Jellyfin, at this place's libraries. */
    fun toLibraries() {
        AjustesOpening.onLibraries(shelf)
        if (!onPlace(Place.SETTINGS)) AjustesOpening.takeLibraries()
    }
    /** The grid glided to [index]'s row, its row on the landing line; [then] once it is there. */
    fun glideGrid(index: Int, then: () -> Unit = {}) {
        glide[0]?.cancel()
        glide[0] = scope.launch {
            gridState.glideTo(index, pitchPx)
            then()
        }
    }
    /**
     * Back's first step: the focus to the grid's first title, the grid back at its top (the pivot glides it there with
     * the focus; from far down the grid glides back first); false with nothing in it.
     */
    fun toFirst(): Boolean {
        if (total == 0) return false
        lastCard = 0
        if (focusCard(0)) return true
        glideGrid(0) {
            if (!focusCard(0)) scope.launch {
                awaitFrame()
                focusCard(0)
            }
        }
        return true
    }
    // The focus is always somewhere here while the page is on top (Mi lista's rule): straight to its first title as soon as
    // it shows (a shelf heard before shows it on the first frame), or to what an empty place offers to do, the page itself
    // holding the keys only while it has neither. The first titles take the focus from the page or from that button's
    // Reintentar, never from the pills. Back where it was as a page over it closes, or when its card is made anew: as the
    // whole library comes in, a better copy of a title takes the place of the one shown, and its card with the focus went,
    // the ring with it and the arrows dead (the TV, 31 December 2026). Not while the status corner, a card's menu or a
    // panel holds it: each gives it back
    var placed by remember { mutableStateOf(false) }
    val away = focusAway()
    val menuShown = menus.shown != null
    LaunchedEffect(holding, onRoot, covered, total > 0, nothing, panel, menuShown, away) {
        val stands = total > 0 || nothing
        if (covered || menuShown || panel != null || away || holding && !(onRoot && stands)) return@LaunchedEffect
        repeat(if (stands) 5 else 1) {
            awaitFrame()
            if (total > 0 && (if (placed) standBack() else focusCard(0))) {
                placed = true
                return@LaunchedEffect
            }
            if (nothing && focusDoing()) return@LaunchedEffect
        }
        if (!onRoot) runCatching { root.requestFocus() }
    }
    // A new order or filter starts the grid at its top, the focus staying on its pill
    LaunchedEffect(view) {
        if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) gridState.scrollToItem(0)
        focusedCard = -1
        lastCard = 0
        pivot.headed = false
    }
    // The focused card is read in a derived state, never in the page's body: read here, each press along the grid composed the
    // whole page again (29 December 2026). It reads the cards as they are now, a sort or a filter's: a reference to cardAt
    // kept in a state is equal to the next one, so the state kept the first, with its cards (the letters' column took the
    // old order's letter)
    val shownNow by rememberUpdatedState(shown)
    val freeNow by rememberUpdatedState(freeShown)
    fun cardNow(index: Int): ShelfTitle? =
        if (index < 0) null else shownNow.getOrNull(index) ?: freeNow.getOrNull(index - shownNow.size)
    // The focused title's page, read before OK asks for it
    LaunchedEffect(Unit) { snapshotFlow { cardNow(focusedCard)?.title }.collectLatest { if (it != null) FichaAhead.rest(context, it) } }
    // The letter of the focused title, for the letters' column: it changes as the focus crosses into another letter
    val focusedLetter by remember { derivedStateOf { cardNow(focusedCard)?.letter } }

    // The kit's scaffold on the plain ground (Brisa: a grid, a list, a search or a guide shows no artwork behind it)
    Page(Modifier
        .drawWithContent { if (!covered) drawContent() }
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown || panel != null) return@onPreviewKeyEvent false
            when (event.key) {
                // Back as on every page of rows: from anywhere to the grid's first title, the grid back at its top; from
                // there (or with nothing in it), out
                Key.Back -> {
                    backOnRows(atStart = total == 0 || (focusedCard == 0 && !inLetters && !onRoot && holding),
                        toStart = { toFirst() }, out = onBack)
                    true
                }
                Key.DirectionLeft -> {
                    if (!inLetters) return@onPreviewKeyEvent false
                    // From the letters, back into the grid at the letter's first title (once there, if it is still gliding)
                    val start = jumped?.let { letters[it] } ?: focusedCard.coerceAtLeast(0)
                    if (!focusCard(start)) glideGrid(start) { if (!focusCard(start)) focusCard(firstInWindow()) }
                    true
                }
                else -> false
            }
        }
        .onFocusChanged {
            onRoot = it.isFocused
            holding = it.hasFocus
        }
        .focusRequester(root)
        .focusable(), canvas = { BrisaGround() }, shade = false) {
        // The place's name, how many it holds and in what order
        PageHead(shelfName(shelf)) {
            if (data?.done == true && !nothing) {
                Count(shelf, view, shown.size, all.size, freeShown.size, Modifier.alignByBaseline().padding(start = Space.S28.dp))
            }
        }
        if (!nothing) {
            Pills(shelf, view, pillFocus, Modifier.offset(y = PILLS_TOP.dp), withFree = free.isNotEmpty(),
                onFocus = { focusedCard = -1 },
                onChange = { next ->
                    change(next)
                    scope.launch {
                        awaitFrame()
                        pillFocus.restore()
                    }
                },
                onPanel = { panel = it },
                onDown = { intoGrid() },
                // Películas, Series, Anime and Documentales: which libraries they draw on, Ajustes › Tu Jellyfin's
                onLibraries = if (!Libraries.chosenPerPlace(shelf)) null else { -> toLibraries() })
        }

        // Nothing to show (Brisa's board 28): what is so where the grid's first row comes, and the way on under the focus
        if (total == 0 && !loading) {
            val place = Modifier.offset(GUTTER.dp, FIRST_ROW.dp)
            val button = Modifier.focusRequester(doing).nudge(first = true, last = true)
            when {
                nothing && noJellyfin -> NoJellyfinState({ onPlace(Place.SETTINGS) }, place, button)
                nothing && failed -> FailedState(stringResource(R.string.shelf_failed), {
                    runCatching { root.requestFocus() }
                    onRetry()
                }, place, button)
                nothing -> NothingState(shelf.icon(), stringResource(R.string.shelf_none), place, stringResource(R.string.shelf_none_note),
                    if (Libraries.chosenPerPlace(shelf)) StateAction(stringResource(R.string.state_libraries), Icons.sliders) { toLibraries() }
                    else StateAction(stringResource(R.string.state_home), Icons.home) { onPlace(Place.HOME) }, button)
                data?.done == true && view.filtered -> NothingState(shelf.icon(), stringResource(R.string.shelf_empty), place,
                    stringResource(R.string.shelf_empty_note), StateAction(stringResource(R.string.clear_filters), Icons.close) {
                        // The button goes with the state: the focus to the pills before it does
                        pillFocus.restore()
                        change(ShelfView(sort = view.sort))
                    }, button)
            }
        }
        // Until Jellyfin's first titles (a shelf heard before shows at once): the page's wait
        PageLoading(loading)

        // The posters' window, under the chips: a row going up ends at its top, fading as it goes (Passing); nothing else is
        // cut by it, a focused poster's light whole over it
        Box(Modifier
            .fillMaxWidth()
            .offset(y = WINDOW_TOP.dp)
            .height((PageGrid.H - WINDOW_TOP).dp)) {
            CompositionLocalProvider(LocalBringIntoViewSpec provides followed) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(COLUMNS),
                    state = gridState,
                    // A row beyond the window over it and under it, out of sight
                    modifier = Modifier.fillMaxWidth().requiredHeight((PageGrid.H - WINDOW_TOP + 2 * PITCH).dp),
                    // Room under the last row for it to land on the same line as every other
                    contentPadding = PaddingValues(start = GUTTER.dp, end = (PageGrid.W - GUTTER - ROW_W).dp, top = (LAND + PITCH).dp,
                        bottom = (PageGrid.H - FIRST_ROW - CARD.h + PITCH).dp),
                    horizontalArrangement = Arrangement.spacedBy(GAP.dp),
                    verticalArrangement = Arrangement.spacedBy(GAP.dp),
                ) {
                    itemsIndexed(shown, key = { _, each -> each.title.id }, contentType = { _, _ -> "poster" }) { index, each ->
                        val requester = remember(index) { FocusRequester() }
                        cards[index] = requester
                        val column = index % COLUMNS
                        GridPoster(each,
                            Modifier
                                .passing(passing)
                                .focusRequester(requester)
                                .nudge(first = column == 0,
                                    last = !withLetters && (column == COLUMNS - 1 || index == shown.lastIndex)),
                            onFocused = { focused(index) },
                            onClick = { onOpen(each.title) },
                            // OK held: the card's menu, its focus back on the card as it closes
                            onLongClick = { menus.title(context, each.title, MenuAt.ROW, actions, focusBack = { focusBack() }) })
                    }
                    if (freeShown.isNotEmpty()) {
                        item(key = "free", contentType = "head", span = { GridItemSpan(COLUMNS) }) { FreeHead(freeShown.size, Modifier.passing(passing)) }
                        itemsIndexed(freeShown, key = { _, each -> each.title.id }, contentType = { _, _ -> "free" }) { at, each ->
                            val index = shown.size + at
                            val requester = remember(index) { FocusRequester() }
                            cards[index] = requester
                            val column = at % COLUMNS
                            FreePoster(each,
                                Modifier
                                    .passing(passing)
                                    .focusRequester(requester)
                                    .nudge(first = column == 0,
                                        last = !withLetters && (column == COLUMNS - 1 || at == freeShown.lastIndex)),
                                onFocused = { focused(index) },
                                onClick = { each.title.elsewhere?.let { onOutside(it, each.title.name) } },
                                onLongClick = { menus.title(context, each.title, MenuAt.ROW, actions, focusBack = { focusBack() }) })
                        }
                    }
                }
            }
        }

        if (withLetters && letters.isNotEmpty()) {
            // In the right margin, at one side of the grid. Each letter glides its first title's row to the grid's first line,
            // at once with Menos animaciones; entered from the grid, the focused title's letter, not the one nearest the key
            LetterIndex(Shelves.LETTERS, has = { it in letters }, current = { if (inLetters) jumped else focusedLetter },
                modifier = Modifier
                    .offset(LettersColumn.X.dp, LettersColumn.top(Shelves.LETTERS.length).dp)
                    .onFocusChanged { inLetters = it.hasFocus }
                    .focusProperties {
                        onEnter = { focusedLetter?.let { letter -> letterFocus[letter]?.let { r -> runCatching { r.requestFocus() } } } }
                    },
                letter = { Modifier.focusRequester(letterFocus.getOrPut(it) { FocusRequester() }) },
                onFocused = { letter ->
                    jumped = letter
                    letters[letter]?.let { start -> glideGrid(start) }
                })
        }

        when (panel) {
            Panel.SORT -> GlassDialog(stringResource(R.string.sort_panel),
                Sort.entries.map { DialogChoice(stringResource(sortName(it)), checked = it == view.sort) },
                focusAt = Sort.entries.indexOf(view.sort),
                onPick = { change(view.copy(sort = Sort.entries[it])) },
                onClose = {
                    panel = null
                    scope.launch {
                        awaitFrame()
                        pillFocus.restore()
                    }
                })
            Panel.GENRE -> GenreDialog(shelf, view, if (view.onlyNocte) all else all + free,
                onPick = { change(it) },
                onClose = {
                    panel = null
                    scope.launch {
                        awaitFrame()
                        pillFocus.restore()
                    }
                })
            null -> Unit
        }
    }
}

/**
 * Where the grid lands its focused row: on the window's first line ([landPx], the row the grid keeps out of sight above
 * its window counted), on the app's follow (FollowedBy, as every list and row), each press taking it on from where it is,
 * at its speed; the free block's first row ([headed]) lands its heading there instead. With Menos animaciones the row is
 * there at once.
 */
@OptIn(ExperimentalFoundationApi::class)
private class GridPivot(private val landPx: Float, private val headPx: Float) : BringIntoViewSpec {
    var headed = false

    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        offset - landPx - if (headed) headPx else 0f

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override val scrollAnimationSpec: AnimationSpec<Float>
        get() = Motion.follow()
}

/**
 * The grid to [index]'s row, on the landing line, in one glide ([Motion.glide]): from where it shows, or from a row's
 * [pitchPx] away on the side it comes from when it is far, so a letter far down never sweeps the whole grid past. At once
 * with Menos animaciones.
 */
private suspend fun LazyGridState.glideTo(index: Int, pitchPx: Float) {
    if (Motion.less) {
        scrollToItem(index)
        return
    }
    val seen = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    if (seen != null) {
        animateScrollBy(seen.offset.y.toFloat(), Motion.glide())
        return
    }
    // Far: the row put a step short of the line, below it going down and above it going up, then glided there
    val down = index > (layoutInfo.visibleItemsInfo.firstOrNull()?.index ?: firstVisibleItemIndex)
    scrollToItem(index)
    scrollBy(if (down) -pitchPx else pitchPx)
    animateScrollBy(if (down) pitchPx else -pitchPx, Motion.glide())
}

/**
 * A page's rows as they go up: where a focused one lands ([land]), where one going up ends ([end], over the landing line) and
 * how far it travels while it fades ([span]), all in pixels from their list's top.
 */
internal class Passing(val land: Float, val end: Float, val span: Float)

/**
 * A row fading as it goes up past the landing line and ending where the page's head does ([Passing]), by where it is placed:
 * nothing composes again as the list glides. At its line or under it, it is drawn as it is, nothing of it cut: a focused
 * card's light is whole.
 */
internal fun Modifier.passing(at: Passing): Modifier = this then PassingElement(at)

/** [passing]'s own node: a card of a grid held down comes with nothing composed or remembered for it. */
private data class PassingElement(private val at: Passing) : ModifierNodeElement<PassingNode>() {
    override fun create() = PassingNode(at)

    override fun update(node: PassingNode) {
        node.at = at
    }
}

private class PassingNode(var at: Passing) : Modifier.Node(), LayoutModifierNode, LayoutAwareModifierNode, DrawModifierNode {
    private val top = mutableFloatStateOf(at.land)
    private val fade: GraphicsLayerScope.() -> Unit = {
        alpha = (1f - (at.land - top.floatValue) / at.span).coerceIn(0f, 1f)
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.placeWithLayer(0, 0, layerBlock = fade) }
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        top.floatValue = coordinates.positionInParent().y
    }

    override fun ContentDrawScope.draw() {
        val y = top.floatValue
        if (y >= at.land - 1f) drawContent()
        else clipRect(-size.width, at.end - y, 2f * size.width, 2f * size.height) { this@draw.drawContent() }
    }
}

/** What an empty grid shows of itself (its state's icon): its place's own on the dock; a library's or a genre's, a film. */
private fun Shelf.icon(): ImageVector = place().takeIf { it != Place.HOME }?.icon ?: Icons.film

/** A grid's name: its place's, a library's own (its prefix gone), a genre's. */
@Composable
private fun shelfName(shelf: Shelf): String = when (shelf) {
    is Shelf.Library -> shelf.name
    is Shelf.Genre -> shelf.name
    else -> stringResource(shelf.place().label)
}

/**
 * "5.214 películas · recién añadidas primero", "86 de 5.214 · sin ver, por título"; with the free block,
 * "5.214 películas · 1.230 gratis en tus servicios · recién añadidas primero". The kit's count ([Counter]) after the
 * place's name.
 */
@Composable
private fun Count(shelf: Shelf, view: ShelfView, shown: Int, total: Int, free: Int, modifier: Modifier) {
    val number = { n: Int -> String.format(Locale.getDefault(), "%,d", n) }
    val count = number(shown)
    val head = when {
        view.copy(onlyNocte = false).filtered -> stringResource(R.string.shelf_of, count, number(total))
        shelf == Shelf.MOVIES || (shelf is Shelf.Library && !shelf.series) -> stringResource(R.string.shelf_movies, count)
        shelf == Shelf.SERIES || (shelf is Shelf.Library && shelf.series) -> stringResource(R.string.shelf_series, count)
        else -> count
    }
    // The free block's count beside Jellyfin's, the view's notes after them
    val freeCount = if (free > 0) stringResource(R.string.shelf_free_count, number(free)) else null
    val notes = buildList {
        if (view.onlyNocte) add(stringResource(R.string.only_nocte_note))
        if (shelf.mixed) when (view.show) {
            Show.ALL -> if (!view.copy(onlyNocte = false).filtered) add(stringResource(R.string.shelf_mixed))
            Show.MOVIES -> add(stringResource(R.string.kind_movies_note))
            Show.SERIES -> add(stringResource(R.string.kind_series_note))
        }
        if (view.unwatched) add(stringResource(R.string.unwatched_note))
        if (view.only4k) add(stringResource(R.string.only_4k_note))
        view.genre?.let { add(it.lowercase(Locale.getDefault())) }
        add(stringResource(sortNote(view.sort)))
    }
    val text = buildString {
        append(head)
        freeCount?.let {
            append(" · ")
            append(it)
        }
        append(" · ")
        append(notes.joinToString(", "))
    }
    Counter(text, modifier)
}

private fun sortName(sort: Sort) = when (sort) {
    Sort.ADDED -> R.string.sort_added
    Sort.TITLE -> R.string.sort_title
    Sort.YEAR -> R.string.sort_year
    Sort.RATING -> R.string.sort_rating
}

private fun sortNote(sort: Sort) = when (sort) {
    Sort.ADDED -> R.string.sort_added_note
    Sort.TITLE -> R.string.sort_title_note
    Sort.YEAR -> R.string.sort_year_note
    Sort.RATING -> R.string.sort_rating_note
}

/**
 * The grid's pills, as the big streaming apps offer their sorts and filters: Anime's and Documentales' Todo, Películas
 * and Series, then Ordenar, Sin ver, 4K, Género, Solo en Nocte while the grid has free titles ([withFree]), with a
 * filter on Quitar filtros, and in the menu's places Bibliotecas ([onLibraries]: Ajustes › Tu Jellyfin, at the place's).
 * OK switches a filter; Ordenar and Género open their menu. They run to the screen's edge, sliding along with the focus
 * where they do not fit. Up stays, Down goes to the grid ([onDown]).
 */
@Composable
private fun Pills(shelf: Shelf, view: ShelfView, focus: RowFocus, modifier: Modifier, withFree: Boolean, onFocus: () -> Unit,
                  onChange: (ShelfView) -> Unit, onPanel: (Panel) -> Unit, onDown: () -> Boolean,
                  onLibraries: (() -> Unit)? = null) {
    class Pill(val label: String, val on: Boolean, val icon: ImageVector? = null, val opens: Boolean = false, val click: () -> Unit)
    val pills = buildList {
        if (shelf.mixed) {
            add(Pill(stringResource(R.string.show_all), view.show == Show.ALL, Icons.list) { onChange(view.copy(show = Show.ALL)) })
            add(Pill(stringResource(R.string.place_movies), view.show == Show.MOVIES, Icons.film) {
                onChange(view.copy(show = Show.MOVIES))
            })
            add(Pill(stringResource(R.string.place_series), view.show == Show.SERIES, Icons.tv) {
                onChange(view.copy(show = Show.SERIES))
            })
        }
        add(Pill(stringResource(R.string.sort_label, stringResource(sortName(view.sort))), false, Icons.sort, opens = true) {
            onPanel(Panel.SORT)
        })
        add(Pill(stringResource(R.string.unwatched), view.unwatched, Icons.eye) { onChange(view.copy(unwatched = !view.unwatched)) })
        add(Pill(stringResource(R.string.only_4k), view.only4k, Icons.hd) { onChange(view.copy(only4k = !view.only4k)) })
        add(Pill(view.genre?.let { stringResource(R.string.genre_is, it) } ?: stringResource(R.string.genre), view.genre != null,
            Icons.filter, opens = true) {
            onPanel(Panel.GENRE)
        })
        if (withFree || view.onlyNocte) {
            add(Pill(stringResource(R.string.only_nocte), view.onlyNocte, Icons.play) {
                onChange(view.copy(onlyNocte = !view.onlyNocte))
            })
        }
        if (view.filtered) add(Pill(stringResource(R.string.clear_filters), false, Icons.close) { onChange(ShelfView(sort = view.sort)) })
        // The household, 28 December 2026: they never found where to take a library out of Películas
        if (onLibraries != null) add(Pill(stringResource(R.string.grid_libraries), false, Icons.sliders, opens = true) { onLibraries() })
    }
    // The kit's row of chips: it scrolls with the focus where they do not fit, fading at the screen's
    // edges (as wide as the chips: a row held to the screen's width laid them out in its middle)
    PillsRow(bleed = GUTTER.dp, gap = Gaps.PIECES.dp, modifier = focus.row(modifier
        .padding(horizontal = GUTTER.dp)
        .onFocusChanged { if (it.hasFocus) onFocus() }
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                // Up goes on to the status corner, as on every page (StatusCorner)
                Key.DirectionDown -> onDown()
                else -> false
            }
        })) {
        // The kit's choice chips (SelectChip), each an icon and a word: a filter switched on in the chosen frame, the focus lit
        pills.forEachIndexed { index, pill ->
            key(index) {
                SelectChip(pill.label, pill.on, pill.click,
                    focus.card(index, pills.size).nudge(first = index == 0, last = index == pills.lastIndex), pill.icon, pill.opens)
            }
        }
    }
}

/**
 * Género's menu (the glass dialog, look.md 8): Todos los géneros, then each genre with how many titles it leaves, the one
 * in force checked; with other filters on, its note says the counts are theirs. OK picks and closes; Back closes.
 */
@Composable
private fun GenreDialog(shelf: Shelf, view: ShelfView, all: List<ShelfTitle>, onPick: (ShelfView) -> Unit, onClose: () -> Unit) {
    val genres = remember(all, view) { Shelves.genres(all, view).filter { it.first != (shelf as? Shelf.Genre)?.name } }
    val choices = listOf(DialogChoice(stringResource(R.string.all_genres), checked = view.genre == null)) +
        genres.map { (genre, count) ->
            DialogChoice(genre, checked = genre == view.genre, hint = String.format(Locale.getDefault(), "%,d", count))
        }
    val filters = buildList {
        if (view.unwatched) add(stringResource(R.string.unwatched))
        if (view.only4k) add(stringResource(R.string.only_4k))
        if (shelf.mixed && view.show == Show.MOVIES) add(stringResource(R.string.place_movies))
        if (shelf.mixed && view.show == Show.SERIES) add(stringResource(R.string.place_series))
    }
    val note = if (filters.isEmpty()) null else {
        val joined = if (filters.size == 1) filters[0]
        else stringResource(R.string.and_list, filters.dropLast(1).joinToString(", "), filters.last())
        stringResource(R.string.panel_hint_filtered, joined)
    }
    GlassDialog(stringResource(R.string.genre), choices,
        focusAt = (genres.indexOfFirst { it.first == view.genre } + 1).coerceAtLeast(0),
        onPick = { index -> onPick(view.copy(genre = genres.getOrNull(index - 1)?.first)) },
        onClose = onClose, note = note)
}

/**
 * The free block's heading, every row's ([RowHeading]): "Gratis en tus servicios", then lighter how many,
 * whose data it is and OK's way. As near its posters as every shelf's ([FREE_HEAD]), so its line reaches into the gap the
 * grid keeps between two rows.
 */
@Composable
private fun FreeHead(count: Int, modifier: Modifier) {
    val number = String.format(Locale.getDefault(), "%,d", count)
    Box(modifier.fillMaxWidth().height((FREE_HEAD + FREE_LOWER - GAP).dp)) {
        RowHeading(stringResource(R.string.free_block), Modifier.padding(top = FREE_LOWER.dp).wrapContentHeight(Alignment.Top, unbounded = true),
            note = stringResource(R.string.free_block_note, number))
    }
}

/** A poster of Jellyfin's in the grid, the size of every poster (board 17), with what lies on it ([Marks]). */
@Composable
private fun GridPoster(each: ShelfTitle, modifier: Modifier, onFocused: () -> Unit, onClick: () -> Unit, onLongClick: () -> Unit) {
    LiftCard(CARD, onClick = onClick, modifier = modifier, onFocused = onFocused, onLongClick = onLongClick,
        art = { Picture(each.title.art, Server.POSTER_W, Server.POSTER_H, it, coverOf(each.title)) },
        overlay = { Marks(each) })
}

/** A free title's poster: its service's official logo where the library's tick goes. */
@Composable
private fun FreePoster(each: ShelfTitle, modifier: Modifier, onFocused: () -> Unit, onClick: () -> Unit, onLongClick: () -> Unit) {
    LiftCard(CARD, onClick = onClick, modifier = modifier, onFocused = onFocused, onLongClick = onLongClick,
        art = { Picture(each.title.art, Server.POSTER_W, Server.POSTER_H, it, coverOf(each.title)) },
        overlay = {
            each.title.elsewhere?.let { CardServiceMark(it.logo, it.serviceName) }
        })
}

/**
 * What lies on a poster (Brisa's board 17): the watched mark at its top right, its tags at its top left (4K, what is new:
 * ArtChip, FreshChip), and the bar of a film begun, every card's (CardBar).
 */
@Composable
private fun Marks(each: ShelfTitle) {
    // Watched as its page says it: as this device last set it (a card's menu, a page's button: [Marked]), else in any
    // copy ([Seen]); a mark set here cleared the resume point in Jellyfin, and a film watched shows its tick, not a bar
    val marked = Marked.played(each.title.id)
    val played = Seen.of(each.title.id, each.played)
    val progress = each.title.progress.takeIf { marked == null && !played }
    Box(Modifier.fillMaxSize()) {
        if (played) Spacer(Modifier.matchParentSize().drawBehind { seenMark() })
        if (progress != null) CardBar(progress)
        val fresh = Freshness.series[each.title.id]
        if (each.is4k || fresh != null) {
            Row(Modifier.align(Alignment.TopStart).padding(CARD_MARK_IN.dp), horizontalArrangement = Arrangement.spacedBy(Space.S8.dp)) {
                if (each.is4k) ArtChip("4K")
                fresh?.let { FreshChip(it) }
            }
        }
    }
}
