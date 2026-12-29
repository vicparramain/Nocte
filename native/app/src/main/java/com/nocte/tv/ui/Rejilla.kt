package com.nocte.tv.ui

import android.content.Context
import android.os.SystemClock
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.text.style.TextAlign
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
import com.nocte.tv.ui.look.FollowedBy
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.ArtUnder
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.PillsRow
import com.nocte.tv.ui.look.Grow
import com.nocte.tv.ui.look.focusRise
import com.nocte.tv.ui.look.CARD_BAR
import com.nocte.tv.ui.look.CardBar
import com.nocte.tv.ui.look.CardShape
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.GLASS_RADIUS
import com.nocte.tv.ui.look.Home
import com.nocte.tv.ui.look.Counter
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.LiftCard
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageEmpty
import com.nocte.tv.ui.look.PageFailed
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.PageLoading
import com.nocte.tv.ui.look.RowHeading
import com.nocte.tv.ui.look.ScreenLayer
import com.nocte.tv.ui.look.SelectChip
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.cinemaGlass
import com.nocte.tv.ui.look.homeShadeOpen
import com.nocte.tv.ui.look.nudge
import com.nocte.tv.ui.look.rememberLazyFollow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID
import androidx.compose.ui.graphics.vector.ImageVector
import com.nocte.tv.ui.look.bumps

// The grid's page, in board pixels (docs/look.md): the place's name and how many it holds, its pills, then its posters,
// five to a row across the page's whole width (2:3, CardShape.POSTER's proportions), under the focused title's artwork
/** The pills' line, under the place's name (PageHead): the page's grid's. */
private const val PILLS_TOP = PageGrid.PILLS_TOP
/**
 * The grid's window: from under the pills (the page's grid's content top under its pills) to the screen's foot; a row
 * going up passes under its top, fading away. Every focused row lands [LAND] under it (on the screen where it always did,
 * at 306), the room over it taking a focused poster's rise, its growth and its light (the kit's: 12, half of its 10 % and
 * the bloom's top), so the window's edge never cuts them.
 */
private const val GRID_TOP = PageGrid.GRID_TOP
/** Under the pills, inside their row's window: their glass's depth (24 down, softened over 60), so nothing cuts it. */
private const val PILLS_DEPTH = Space.S64
private const val LAND = Space.S40
private const val ROW_GAP = Space.S40
/** Five across (look.md: the household found six of 240x360 small). */
private const val COLUMNS = 5
private const val LETTERS_W = 52
/** The letters down the right with Título's order, ending at the clock's right edge. */
private const val LETTERS_X = PageGrid.W - PageGrid.RIGHT - LETTERS_W
/** Between the grid and the letters down its right (Título's order). */
private const val LETTERS_ROOM = Space.S48
/**
 * The grid's width: the page's own, from the gutter to the clock's right edge (the household, 29 December 2026: five
 * posters of 288 beside the rail left «un espacio derecho horrible y muy asimétrico»); beside the letters (Título's order),
 * to their room. Its posters take their width from it, 2:3, the kit's gap between two (about 317 x 475 without the
 * letters, 297 x 445 beside them).
 */
private const val GRID_W = PageGrid.W - PageGrid.RIGHT - GUTTER
private const val GRID_W_LETTERS = LETTERS_X - LETTERS_ROOM - GUTTER
private const val GAP = Gaps.CARDS

/** A poster's height in a grid [width] wide: five across with [GAP] between two, at a poster's proportions. */
private fun posterH(width: Int): Float =
    (width - (COLUMNS - 1) * GAP) / COLUMNS.toFloat() * CardShape.POSTER.h / CardShape.POSTER.w
private const val LETTER_STEP = 28
/** The free block's heading inside the grid: room above its line, then the line (Inicio's heading). */
private const val FREE_HEAD_H = Space.S16 + Home.HEADING_H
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
    // Jellyfin not set up: a sentence where the grid comes, and what to do; silent with nothing on show ([failed]): the
    // kit's failure, where the grid comes
    var problem by remember(shelf) { mutableStateOf<String?>(null) }
    var problemNote by remember(shelf) { mutableStateOf<String?>(null) }
    var failed by remember(shelf) { mutableStateOf(false) }
    LaunchedEffect(shelf) {
        val server = NocteApp.of(context).server() ?: return@LaunchedEffect
        launch { Seen.refresh(server) }
        if (shelf != Shelf.MOVIES) Freshness.refresh(server)
    }
    LaunchedEffect(shelf, refresh, libraries) {
        val server = NocteApp.of(context).server()
        if (server == null) {
            problem = context.getString(R.string.no_jellyfin)
            problemNote = context.getString(R.string.no_jellyfin_line)
            return@LaunchedEffect
        }
        val started = SystemClock.uptimeMillis()
        var first = true
        asking = true
        runCatching {
            withContext(Dispatchers.IO) {
                server.shelf(shelf) { update ->
                    withContext(Dispatchers.Main) {
                        // A shelf heard before stays on show until the new one is whole
                        if (update.done || ShelfCache.shelves[shelf]?.first != libraries) data = update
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
                problem = null
                problemNote = null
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
        onOutside = { mark, name -> openOnService(context, scope, mark, name) }, problem = problem, problemNote = problemNote,
        failed = failed)
}

/**
 * A shelf's grid as Inicio's page: the focused title's artwork full screen once the focus rests on it, under Inicio's
 * shade; the top bar (the clock's capsule, the menu with the place marked); the place's name, its count and its chips;
 * then its posters, each focused row landing on the window's first line in one decelerating glide, the row above fading
 * as it goes up. [loading] while Jellyfin's first titles for it have not come (the loading mark where they will);
 * [problem], Jellyfin not set up, [problemNote] under it; [failed], Jellyfin silent with nothing on show. [free]: the titles free on the household's services,
 * after Jellyfin's under their own heading; OK on one goes to [onOutside].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RejillaContent(shelf: Shelf, data: ShelfData?, onOpen: (Title) -> Unit, onPlace: (Place) -> Boolean,
                           onBack: () -> Unit, onPlay: (UUID, Int) -> Unit = { _, _ -> }, loading: Boolean = false,
                           free: List<ShelfTitle> = emptyList(), onOutside: (ElsewhereMark, String) -> Unit = { _, _ -> },
                           problem: String? = null, problemNote: String? = null, failed: Boolean = false) {
    val look = LocalLook.current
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
    val gridW = if (withLetters) GRID_W_LETTERS else GRID_W
    val posterH = posterH(gridW)
    // A row's pitch, which the grid is laid out beyond its window each way (out of sight): the row the focus goes to is
    // there whole however far the glide still has to go, so Up and Down find the card in their column (Compose's search
    // beyond a lazy grid's edge takes the nearest card: the last of the row above, the first of the row below)
    val beyond = posterH + ROW_GAP
    val gridState = rememberLazyGridState()
    val pivot = remember(density, beyond) {
        GridPivot(with(density) { (LAND + beyond).dp.toPx() }, with(density) { (FREE_HEAD_H + ROW_GAP).dp.toPx() })
    }
    val gridFollow = rememberLazyFollow(gridState)
    val followed = remember(pivot, gridFollow) { FollowedBy(pivot, gridFollow) }
    val landPx = with(density) { (LAND + beyond).dp.toPx() }
    val overLandPx = with(density) { LAND.dp.toPx() }
    val fadePx = with(density) { FADE_SPAN.dp.toPx() }
    val pitchPx = with(density) { (posterH + ROW_GAP).dp.toPx() }
    val root = remember { FocusRequester() }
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
    val nothing = all.isEmpty() && free.isEmpty() && (data?.done == true || problem != null || failed)

    val menus = LocalCardMenus.current
    /** What the cards' menus do here: a title's page over the grid, the player, a free title's service's app. */
    val actions = remember(onOpen, onPlay, onOutside) { CardActions(open = onOpen, play = onPlay, outside = onOutside) }

    fun focusCard(index: Int): Boolean = runCatching { cards[index]?.requestFocus() == true }.getOrDefault(false)
    /** The first card the window shows: the grid's first in sight, not the row it keeps out of sight above. */
    fun firstInWindow(): Int = gridState.layoutInfo.visibleItemsInfo
        .firstOrNull { it.offset.y + it.size.height > -overLandPx }?.index ?: gridState.firstVisibleItemIndex
    /** The focus back where it was: a card, the letters or the pills; the page itself while it loads. */
    fun focusBack() {
        if (focusedCard >= 0 && focusCard(focusedCard.coerceAtMost(total - 1))) return
        if (pillFocus.restore()) return
        if (focusCard(0)) return
        runCatching { root.requestFocus() }
    }
    /** Down from the pills or the top bar: the card the grid was left on, else its first one in view. */
    fun intoGrid(): Boolean = focusCard(lastCard.coerceIn(0, maxOf(total - 1, 0))) ||
        focusCard(firstInWindow().coerceAtMost(maxOf(shown.size - 1, 0)))
    /** The card a focused one is: where the grid lands it (the free block's first row with its heading), and the hero's. */
    fun focused(index: Int) {
        pivot.headed = freeShown.isNotEmpty() && index >= shown.size && index - shown.size < COLUMNS
        focusedCard = index
        lastCard = index
        inLetters = false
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
    // The focus comes to the page as it opens, straight to its first title as soon as it shows (a shelf heard before shows
    // it on the first frame); until then, Jellyfin's first answer or an empty place, the page itself holds the keys, Up
    // still reaching the top bar. The first titles then take the focus from the page, never from the pills or the top bar.
    // Never while the rail holds the focus (Left at the page's edge): it comes to the first title once the rail closes, at
    // once where OK on a place folded it
    var placed by remember { mutableStateOf(false) }
    val railHolds = LocalRail.current?.holds == true
    LaunchedEffect(total > 0, railHolds) {
        if (placed || railHolds) return@LaunchedEffect
        if (total > 0 && (onRoot || !holding)) {
            repeat(5) {
                awaitFrame()
                if (focusCard(0)) {
                    placed = true
                    return@LaunchedEffect
                }
            }
        }
        awaitFrame()
        if (!holding) runCatching { root.requestFocus() }
    }
    // A new order or filter starts the grid at its top, the focus staying on its pill
    LaunchedEffect(view) {
        if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) gridState.scrollToItem(0)
        focusedCard = -1
        lastCard = 0
        pivot.headed = false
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
    // The canvas tells the first title at once, then a title only once the focus rests on it (Inicio's rule); on the pills
    // the last stays
    val focusedTitle = cardAt(focusedCard)?.title
    var rested by remember { mutableStateOf<Title?>(null) }
    LaunchedEffect(focusedTitle?.id) {
        if (focusedTitle == null) return@LaunchedEffect
        if (rested != null) delay(HERO_REST_MS)
        rested = focusedTitle
    }

    // Inicio's page, on the kit's scaffold: the focused title's artwork full screen, under Vesper Home's fade in the theme's
    // ground and the shelves' darker scrim, baked as one picture and read at once, there from the first frame. With nothing
    // to tell yet (Jellyfin's first answer, an empty grid), what lay under it, dimmed; it fades away as the first title's
    // artwork comes
    Page(Modifier
        .drawWithContent { if (!covered) drawContent() }
        .background(look.ground)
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
        .focusable(), canvas = {
        val bare by animateFloatAsState(if (rested == null) 1f else 0f, Motion.fade(), label = "under")
        if (bare > 0f) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                alpha = bare
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }) { ArtUnder(SHEET_DIM) }
        }
        HeroBackdrop(rested?.backdrop, standIn = rested?.art)
        ScreenLayer(remember(look) { homeShadeOpen(look) })
    }, shade = false) {
        // The place's name, how many it holds and in what order
        PageHead(shelfName(shelf)) {
            if (data?.done == true && !nothing) {
                Count(shelf, view, shown.size, all.size, freeShown.size, Modifier.alignByBaseline().padding(start = Gaps.CARDS.dp))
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
                onLibraries = if (!Libraries.chosenPerPlace(shelf)) null else { ->
                    AjustesOpening.onLibraries(shelf)
                    if (!onPlace(Place.SETTINGS)) AjustesOpening.takeLibraries()
                })
        }

        // Jellyfin not set up or silent, or nothing with these filters: the kit's sentence where the grid's first row comes;
        // where there are no pills, in their place
        val stateTop = if (nothing) PageGrid.CONTENT_TOP else GRID_TOP + LAND
        if (!loading && total == 0) when {
            failed -> PageFailed(stringResource(R.string.shelf_failed), top = stateTop)
            problem != null -> PageEmpty(problem, line = problemNote, icon = Icons.film, top = stateTop)
            data?.done == true && view.filtered -> PageEmpty(stringResource(R.string.shelf_empty),
                line = stringResource(R.string.shelf_empty_note), icon = Icons.film, top = stateTop)
            data?.done == true -> PageEmpty(stringResource(R.string.shelf_none), line = stringResource(R.string.shelf_none_note),
                icon = Icons.film, top = stateTop)
        }
        // Until Jellyfin's first titles (a shelf heard before shows at once): the kit's loader where the grid's first two
        // rows come, under them as they do
        PageLoading(loading, Modifier.size(gridW.dp, (2 * posterH + ROW_GAP).dp), top = GRID_TOP + LAND)

        // The posters' window, under the pills: a row going up passes under its top, fading as it goes
        Box(Modifier
            .fillMaxWidth()
            .offset(y = GRID_TOP.dp)
            .height((PageGrid.H - GRID_TOP).dp)
            .clipToBounds()) {
            CompositionLocalProvider(LocalBringIntoViewSpec provides followed) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(COLUMNS),
                    state = gridState,
                    // A row beyond the window over it and under it, out of sight (beyond, above)
                    modifier = Modifier.fillMaxWidth().requiredHeight((PageGrid.H - GRID_TOP + 2 * beyond).dp),
                    // Room under the last row for it to land on the same line as every other
                    contentPadding = PaddingValues(start = GUTTER.dp, end = (PageGrid.W - GUTTER - gridW).dp,
                        top = (LAND + beyond).dp, bottom = (PageGrid.H - GRID_TOP - LAND - posterH + beyond).dp),
                    horizontalArrangement = Arrangement.spacedBy(GAP.dp),
                    verticalArrangement = Arrangement.spacedBy(ROW_GAP.dp),
                ) {
                    itemsIndexed(shown, key = { _, each -> each.title.id }) { index, each ->
                        val requester = remember(index) { FocusRequester() }
                        cards[index] = requester
                        val column = index % COLUMNS
                        GridPoster(each,
                            Modifier
                                .passing(landPx, fadePx)
                                .focusRequester(requester)
                                .nudge(first = column == 0,
                                    last = !withLetters && (column == COLUMNS - 1 || index == shown.lastIndex)),
                            onFocused = { focused(index) },
                            onClick = { onOpen(each.title) },
                            // OK held: the card's menu, its focus back on the card as it closes
                            onLongClick = { menus.title(context, each.title, MenuAt.ROW, actions, focusBack = { focusBack() }) })
                    }
                    if (freeShown.isNotEmpty()) {
                        item(key = "free", span = { GridItemSpan(COLUMNS) }) { FreeHead(freeShown.size, Modifier.passing(landPx, fadePx)) }
                        itemsIndexed(freeShown, key = { _, each -> each.title.id }) { at, each ->
                            val index = shown.size + at
                            val requester = remember(index) { FocusRequester() }
                            cards[index] = requester
                            val column = at % COLUMNS
                            FreePoster(each,
                                Modifier
                                    .passing(landPx, fadePx)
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
            val current = if (inLetters) jumped else cardAt(focusedCard)?.letter
            Letters(letters, current, letterFocus, Modifier.offset(LETTERS_X.dp, (GRID_TOP + LAND).dp),
                onEntered = { letter ->
                    inLetters = true
                    jumped = letter
                },
                // Each letter glides its first title's row to the grid's first line, at once with Menos animaciones
                onFocusLetter = { letter ->
                    jumped = letter
                    letters[letter]?.let { start -> glideGrid(start) }
                },
                onLeave = { inLetters = false })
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
 * A row of the grid fading as it goes up past the landing line ([landPx]), gone [spanPx] above it, by where it is
 * placed: nothing composes again as the grid glides.
 */
private fun Modifier.passing(landPx: Float, spanPx: Float): Modifier = composed {
    val top = remember { mutableFloatStateOf(landPx) }
    onPlaced { top.floatValue = it.positionInParent().y }
        .graphicsLayer {
            alpha = ((top.floatValue - (landPx - spanPx)) / spanPx).coerceIn(0f, 1f)
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }
}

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
 * where they do not fit. Up stays (the rail is a Left or a Back away), Down goes to the grid ([onDown]).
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
    // The kit's row of pills: it scrolls with the focus where they do not fit, fading at the screen's edges, and its window
    // keeps room under them for their glass's depth, which a plain scrolling row cut in a straight line
    // (as wide as the pills: a row held to the screen's width laid them out in its middle)
    PillsRow(bleed = GUTTER.dp, gap = Gaps.PIECES.dp, under = PILLS_DEPTH.dp, modifier = focus.row(modifier
        .padding(horizontal = GUTTER.dp)
        .onFocusChanged { if (it.hasFocus) onFocus() }
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                // Nothing above them: the rail is a Left or a Back away
                Key.DirectionUp -> true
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
 * whose data it is and OK's way.
 */
@Composable
private fun FreeHead(count: Int, modifier: Modifier) {
    val number = String.format(Locale.getDefault(), "%,d", count)
    Box(modifier.fillMaxWidth().height(FREE_HEAD_H.dp).padding(top = (FREE_HEAD_H - Home.HEADING_H).dp)) {
        RowHeading(stringResource(R.string.free_block), Modifier.headingLine(), note = stringResource(R.string.free_block_note, number))
    }
}

/**
 * A poster of Jellyfin's in the grid, as wide as its column (lifted with the focus, the light beneath it): the watched
 * tick at its top left, 4K at its top right, what is new in a series at its foot, and the bar of a film begun.
 */
@Composable
private fun GridPoster(each: ShelfTitle, modifier: Modifier, onFocused: () -> Unit, onClick: () -> Unit, onLongClick: () -> Unit) {
    LiftCard(CardShape.POSTER, onClick = onClick, modifier = modifier, onFocused = onFocused, onLongClick = onLongClick,
        fill = true, art = { Picture(each.title.art, Server.POSTER_W, Server.POSTER_H, it, coverOf(each.title)) },
        overlay = { Marks(each) })
}

/** A free title's poster: its service's official logo where the library's tick goes. */
@Composable
private fun FreePoster(each: ShelfTitle, modifier: Modifier, onFocused: () -> Unit, onClick: () -> Unit, onLongClick: () -> Unit) {
    LiftCard(CardShape.POSTER, onClick = onClick, modifier = modifier, onFocused = onFocused, onLongClick = onLongClick,
        fill = true, art = { Picture(each.title.art, Server.POSTER_W, Server.POSTER_H, it, coverOf(each.title)) },
        overlay = {
            each.title.elsewhere?.let { ServiceMark(it.logo, it.serviceName, Modifier.padding(start = CARD_MARK_IN.dp, top = CARD_MARK_IN.dp)) }
        })
}

/**
 * What lies on a poster: the watched tick at its top left, 4K at its top right (ArtChip), what is new at its foot, and the
 * bar of a film begun, every card's (CardBar), what is new over it.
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
        if (each.is4k) ArtChip("4K", Modifier.align(Alignment.TopEnd).padding(top = CARD_MARK_IN.dp, end = CARD_MARK_IN.dp))
        Freshness.series[each.title.id]?.let {
            // Over a film's bar where it has one
            FreshChip(it, Modifier.align(Alignment.BottomStart).padding(start = CARD_MARK_IN.dp,
                bottom = (CARD_MARK_IN + if (progress != null) CARD_BAR + CARD_MARK_IN else 0).dp))
        }
    }
}

/**
 * The letters down the right with Título's order: the focused title's in the accent, those with no title dimmed and
 * passed over. Up and Down along them bring each letter's first title to the grid's first line; Left goes into the grid
 * there. The focused letter takes the focus glass, the light beneath it.
 */
@Composable
private fun Letters(letters: Map<Char, Int>, current: Char?, requesters: HashMap<Char, FocusRequester>, modifier: Modifier,
                    onEntered: (Char) -> Unit, onFocusLetter: (Char) -> Unit, onLeave: () -> Unit) {
    Column(modifier
        .width(LETTERS_W.dp)
        .onFocusChanged {
            if (it.hasFocus) current?.let(onEntered) else onLeave()
        }
        .focusProperties {
            // Entered from the grid: the focused title's letter, not the one nearest the key
            onEnter = { current?.let { letter -> requesters[letter]?.let { r -> runCatching { r.requestFocus() } } } }
        }
        .focusGroup(), horizontalAlignment = Alignment.CenterHorizontally) {
        for (letter in Shelves.LETTERS) {
            val has = letter in letters
            val requester = requesters.getOrPut(letter) { FocusRequester() }
            var isFocused by remember { mutableStateOf(false) }
            val lift = cinemaFocus(isFocused)
            val marked = letter == current
            Box(Modifier
                .height(LETTER_STEP.dp)
                .width(LETTERS_W.dp)
                .focusRequester(requester)
                .focusProperties { canFocus = has }
                .bumps()
                .onFocusChanged {
                    isFocused = it.isFocused
                    if (it.isFocused) onFocusLetter(letter)
                }
                .focusable()
                .graphicsLayer {
                    focusRise(lift.value, Grow.KEY)
                    alpha = if (has) 1f else .32f
                }
                .drawBehind {
                    // The focus glass a little taller than the step, over its neighbours' room
                    val grow = Space.S4.dp.toPx()
                    if (lift.value > .01f) inset(0f, -grow, 0f, -grow) { cinemaGlass(GLASS_RADIUS.dp.toPx(), lift.value) }
                }, contentAlignment = Alignment.Center) {
                // A count's figures (the kit's Counter): the focused letter and the focused title's white, the rest its grey
                BasicText(letter.toString(), style = Type.count.copy(color = if (marked || isFocused) Ink.full else Type.count.color,
                    textAlign = TextAlign.Center, shadow = Cinema.shadow), maxLines = 1)
            }
        }
    }
}
