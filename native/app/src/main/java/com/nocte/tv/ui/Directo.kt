package com.nocte.tv.ui

import com.nocte.tv.ui.look.EMPTY_H
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.NocteApp
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.live.Channel
import com.nocte.tv.live.Favourites
import com.nocte.tv.live.Group
import com.nocte.tv.live.Guide
import com.nocte.tv.live.LiveChannels
import com.nocte.tv.live.LiveFavourites
import com.nocte.tv.live.LiveKeeper
import com.nocte.tv.live.Origin
import com.nocte.tv.live.Schedule
import com.nocte.tv.ui.look.ActionPill
import com.nocte.tv.ui.look.ArtUnder
import com.nocte.tv.ui.look.CardBar
import com.nocte.tv.ui.look.CardShape
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageEmpty
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.PageLoading
import com.nocte.tv.ui.look.PillsRow
import com.nocte.tv.ui.look.RowPivot
import com.nocte.tv.ui.look.SelectChip
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.ScreenLayer
import com.nocte.tv.ui.look.Shelf
import com.nocte.tv.ui.look.ShelfCard
import com.nocte.tv.ui.look.nudge
import com.nocte.tv.ui.look.rememberPageShade
import com.nocte.tv.ui.look.shelfHeight
import com.nocte.tv.ui.look.shelvesScrim
import com.nocte.tv.youtube.YouTube
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

// En directo's places, in board pixels: the scaffold's page (Page, PageGrid), its head what is on the focused channel
// (LiveHead), its actions under it, then the groups' chips and the rows
/** The groups' chips, under the actions: the page's content. */
private const val CHIPS_Y = LIVE_CONTENT_TOP
/** The first row's heading, under the chips; the focused row's heading lands here. */
private const val ROWS_TOP = CHIPS_Y + PageGrid.PILLS_H + PageGrid.CONTENT_GAP
/** A row going up goes under this line, fading away: the chips' foot, and a line's gap. */
private const val ROWS_CLIP = CHIPS_Y + PageGrid.PILLS_H + PageGrid.LINE_GAP
/** A channel's card: the card set's landscape one (Directo's channels). */
private val CHANNEL = CardShape.LAND
/** A row from its heading to the next one's: a shelf of channels and the shelves' gap. */
private val ROW_H = shelfHeight(CHANNEL) + PageGrid.SHELF_GAP
/** The rows composed round the focused one: the one above (fading out as the focus leaves it) and two below. */
private const val ROWS_ABOVE = 1
private const val ROWS_BELOW = 2

/** Where Directo's focus is: the top menu, the spotlight's actions, the groups' tabs or a row of channels. */
private enum class Zone { TOP, ACTIONS, CHIPS, ROWS }

/**
 * En directo as one of Inicio's places, in Nocte's look: the channels by group, the household's favourites
 * first (Los que marcaste, primero), under the spotlight that tells what is on the focused channel once the focus rests on
 * it. OK plays a channel in Nocte ([onWatch]), or opens its broadcaster's app; Guía opens the guide on it ([onGuide]). It
 * shows what LiveKeeper keeps: the first lineup is made as Directo first opens, the guide in the background.
 */
@Composable
fun DirectoScreen(onWatch: (Channel) -> Unit, onGuide: (Channel?) -> Unit, onPlace: (Place) -> Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val menus = LocalCardMenus.current
    var apps by remember { mutableStateOf(LiveApps.last) }
    var settled by remember { mutableStateOf(LiveApps.last != null && LiveKeeper.lineup != null) }
    LaunchedEffect(Unit) {
        val app = context.applicationContext
        val read = withContext(Dispatchers.IO) {
            LiveFavourites.load(app)
            LiveApps.read(app)
        }
        LiveKeeper.load(app)
        apps = read
        settled = true
        LiveKeeper.ensure(app)
    }
    val shown = apps ?: LiveApps.NONE
    val lineup = LiveKeeper.lineup
    val channels = remember(lineup, shown) { LiveChannels.offered(lineup, shown.labels) }
    DirectoContent(channels, LiveKeeper.guide, LiveFavourites.current, rememberLiveNow(), settled, LiveKeeper.preparing, shown,
        onWatch = { channel ->
            if (channel.origin != Origin.APP) onWatch(channel)
            // A broadcaster's app that did not open: the pill at the foot says so (look.md 8)
            else if (!openApp(context, channel)) {
                menus.say(context.getString(R.string.live_app_missing, channel.app?.let { shown.labels[it] } ?: channel.name))
            }
        },
        onGuide = onGuide,
        onFavourite = { LiveFavourites.toggle(context, it.key) },
        onPlace = onPlace, onBack = onBack,
        onRest = { channel ->
            // A broadcaster on YouTube live (La Séptima): its live found as the focus rests on it, ready for OK (kept 20 min)
            val link = channel.link?.takeIf { channel.origin == Origin.YOUTUBE } ?: return@DirectoContent
            runCatching { YouTube.live(NocteApp.of(context).http, link) }.onFailure { if (it is CancellationException) throw it }
        })
}

/**
 * Directo as drawn from what it is given (the shots draw it so): Inicio's page with its shelves open. The focused
 * channel's programme full screen under the page's shade, the rail (TV marked) at the left; the
 * spotlight with Ver ahora, Guía and Canal favorito under it; the groups as tabs, the one on show with the light's line
 * along its foot, OK on one taking the focus to its row;
 * then the rows, Inicio's own shelves of channels (Ahora en directo's cards: what is on with the channel's mark, its
 * progress). Up and Down go between them by hand, as Compose's search would skip the rows faded away above the focus; each
 * row's heading lands on one line in one glide ([Landing]); Left and Right stop at a row's ends with a nudge.
 * Back goes to the first channel of the first row, the rows back at their top, and from there out ([backOnRows]).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DirectoContent(channels: List<Channel>, guide: Guide, favourites: Favourites, now: Long, settled: Boolean,
                            preparing: Boolean, apps: LiveApps, onWatch: (Channel) -> Unit, onGuide: (Channel?) -> Unit,
                            onFavourite: (Channel) -> Unit, onPlace: (Place) -> Boolean, onBack: () -> Unit,
                            onRest: suspend (Channel) -> Unit = {}) {
    val look = LocalLook.current
    val covered = LocalCovered.current
    val scope = rememberCoroutineScope()
    val rows = remember(channels, favourites) { LiveChannels.rows(channels, favourites) }
    // Ahora en directo's own reading of the channels: the cards and the spotlight find what is on through it
    val live = remember(channels, guide, apps) { LiveNow(channels, guide, apps) }
    val rowFocus = remember { HashMap<Group, RowFocus>() }
    val chips = remember { HashMap<Group, FocusRequester>() }
    val chipSight = remember { HashMap<Group, BringIntoViewRequester>() }
    val actions = remember { List(3) { FocusRequester() } }
    val tops = remember { List(3) { FocusRequester() } }
    val root = remember { FocusRequester() }
    // A row composed again finds its cards where it left them (its LazyRow's state is saved while it is away)
    val saved = rememberSaveableStateHolder()
    var zone by remember { mutableStateOf(Zone.ROWS) }
    var action by remember { mutableIntStateOf(0) }
    var topButton by remember { mutableIntStateOf(0) }
    var focusedGroup by remember { mutableStateOf<Group?>(null) }
    var chipGroup by remember { mutableStateOf<Group?>(null) }
    var focusedChannel by remember { mutableStateOf<Channel?>(null) }
    var restedChannel by remember { mutableStateOf<Channel?>(null) }
    var holding by remember { mutableStateOf(false) }
    var onRoot by remember { mutableStateOf(false) }
    val focusedRow = rows.indexOfFirst { it.first == focusedGroup }.coerceAtLeast(0)
    // The rows move only here: the focused one's heading to the first row's place, in one decelerating glide; with Menos
    // animaciones at once, the rows coming up in a short fade
    val landing = rememberLanding()

    /** The column glides from the focused row to the one at [index]: a step glides, a chip's jump is there at once. */
    fun land(index: Int) {
        val from = focusedRow
        if (index == from) return
        landing.land(if (abs(index - from) == 1) (index - from) * ROW_H + landing.shift else 0f)
    }

    fun focusRow(index: Int) {
        val group = rows.getOrNull(index)?.first ?: return
        land(index)
        focusedGroup = group
        // A row far from the focus is composed only from the next frame on
        if (rowFocus[group]?.restore() != true) scope.launch {
            awaitFrame()
            rowFocus[group]?.restore()
        }
    }

    fun focusChip(group: Group?) {
        val target = group?.takeIf { wanted -> rows.any { it.first == wanted } } ?: rows.firstOrNull()?.first ?: return
        runCatching { chips[target]?.requestFocus() }
    }

    fun focusAction(which: Int) {
        runCatching { actions[which].requestFocus() }
    }

    fun focusTop(which: Int) {
        runCatching { tops[which].requestFocus() }
    }

    /** The focus back where it was: a page or the player over Directo closed, or the rows came. */
    fun focusBack() {
        when {
            rows.isEmpty() -> runCatching { root.requestFocus() }
            zone == Zone.TOP -> focusTop(topButton)
            zone == Zone.ACTIONS -> focusAction(action)
            zone == Zone.CHIPS -> focusChip(chipGroup)
            else -> focusRow(focusedRow)
        }
    }

    fun goUp() {
        when (zone) {
            Zone.ROWS -> if (focusedRow > 0) focusRow(focusedRow - 1) else {
                // The actions act on the channel the focus left at once, rested or not
                restedChannel = focusedChannel ?: restedChannel
                focusChip(rows.getOrNull(focusedRow)?.first)
            }
            Zone.CHIPS -> focusAction(action)
            // The top: the music's mark while a song is queued, else the menu
            Zone.ACTIONS -> if (!CapsuleKeys.reach()) focusTop(0)
            Zone.TOP -> Unit
        }
    }

    fun goDown() {
        when (zone) {
            Zone.TOP -> focusAction(action)
            Zone.ACTIONS -> focusChip(rows.getOrNull(focusedRow)?.first)
            Zone.CHIPS -> focusRow(rows.indexOfFirst { it.first == chipGroup }.coerceAtLeast(0))
            Zone.ROWS -> if (focusedRow < rows.lastIndex) focusRow(focusedRow + 1)
        }
    }

    /** Whether the focus is on the first channel of the first row: Back from there leaves. */
    fun atStart(): Boolean = zone == Zone.ROWS && focusedRow == 0 && rows.firstOrNull()?.let { rowFocus[it.first]?.atHome } != false

    /** Back: the focus to the first row's first channel, the rows back at their top; false with no rows. */
    fun toStart(): Boolean {
        val first = rows.firstOrNull()?.first ?: return false
        // The first row is composed while the focus is at most a row under it; further, only from the next frame on
        val near = focusedRow <= ROWS_ABOVE
        land(0)
        zone = Zone.ROWS
        focusedGroup = first
        if (!near || rowFocus[first]?.home() != true) scope.launch {
            awaitFrame()
            rowFocus[first]?.home()
        }
        return true
    }

    // The focus is always somewhere here while Directo is on top: on the page until it has channels, then on the first
    // card; back where it was as the guide or the player over it closes
    // Not while the rail holds the focus (Left at the page's edge): Right gives it back to the piece it came from
    val railHolds = LocalRail.current?.holds == true
    // Whether the page's content has come: Page composes it once its shade is made (a few frames late at a cold start)
    var there by remember { mutableStateOf(false) }
    LaunchedEffect(holding, onRoot, covered, rows, railHolds, there) {
        if (!there || covered || railHolds || (holding && !(onRoot && rows.isNotEmpty()))) return@LaunchedEffect
        awaitFrame()
        focusBack()
    }
    // Favoritos coming or going while the focus is above the rows: they start again from the first (a channel just
    // marked shows at once in Favoritos); a row gone gives its place to the first
    LaunchedEffect(rows) {
        if (zone != Zone.ROWS || rows.none { it.first == focusedGroup }) focusedGroup = rows.firstOrNull()?.first
    }
    // The spotlight tells the first channel at once, then a channel only once the focus rests on it (Inicio's rule)
    LaunchedEffect(focusedChannel) {
        if (restedChannel != null) delay(HERO_REST_MS)
        restedChannel = focusedChannel
    }
    LaunchedEffect(restedChannel?.key) { restedChannel?.let { onRest(it) } }
    val rested = restedChannel ?: focusedChannel
    val subject = rested?.let { wanted -> channels.firstOrNull { it.key == wanted.key } } ?: rows.firstOrNull()?.second?.firstOrNull()
    val subjectOn = subject?.let { Schedule.now(guide[it.key], now) }
    // The page's shade (the scaffold's, Page): the page draws once it is there, never a frame without it (a first frame
    // brighter than the rest)
    val shade = rememberPageShade(look)
    // A page never opens over the bare ground: the first channel's picture fades in over the one on the screen
    val frost = LocalFrost.current
    val startArt = remember { if (subject != null) frost?.art else null }

    Page(Modifier
        .drawWithContent { if (!covered && shade != null) drawContent() }
        .background(look.ground)
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                Key.Back -> {
                    backOnRows(atStart(), ::toStart, onBack)
                    true
                }
                Key.DirectionUp -> {
                    if (rows.isNotEmpty()) goUp()
                    true
                }
                Key.DirectionDown -> {
                    if (rows.isNotEmpty()) goDown()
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
        .focusable(),
        // The canvas: what is on the channel the focus rests on, full screen, else its tone; with no channel yet, what lay
        // under the page, dimmed as under Mi lista, fading away as the first channel comes; under the page's shade and the
        // open shelves' darker scrim
        canvas = {
            val bare by animateFloatAsState(if (subject == null) 1f else 0f, Motion.fade(), label = "under")
            if (bare > 0f) {
                Box(Modifier.fillMaxSize().graphicsLayer {
                    alpha = bare
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }) { ArtUnder(SHEET_DIM) }
            }
            if (subject != null) LiveBackdrop(subjectOn?.art, subject.tone, 1080, start = startArt)
            ScreenLayer(remember { shelvesScrim() })
        }) {
        // The page's content has come (Page composes it once its shade is made): the first focus can land
        LaunchedEffect(Unit) { there = true }
        // The head: what is on the channel the focus rests on (else the first), each change fading over the last
        if (subject != null) FadeSwap(subject.key to subjectOn?.start) { DirectoHead(subject, guide, now, apps) }

        if (subject != null) {
            // The head's actions, Nocte's buttons in the ficha's order: Ver ahora, Guía, then the heart
            Row(Modifier.offset(GUTTER.dp, LIVE_ACTIONS_TOP.dp), horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp)) {
                ActionPill(stringResource(R.string.live_watch), Icons.play, onClick = { onWatch(subject) }, primary = true,
                    modifier = Modifier.focusRequester(actions[0]).nudge(first = true, last = false),
                    onFocused = { if (it) { zone = Zone.ACTIONS; action = 0 } })
                ActionPill(stringResource(R.string.live_guide), Icons.guide, onClick = { onGuide(subject) },
                    modifier = Modifier.focusRequester(actions[1]),
                    onFocused = { if (it) { zone = Zone.ACTIONS; action = 1 } })
                ActionPill(stringResource(R.string.live_favourite), if (subject.key in favourites) Icons.heartFull else Icons.heart,
                    onClick = { onFavourite(subject) }, modifier = Modifier.focusRequester(actions[2]).nudge(first = false, last = true),
                    onFocused = { if (it) { zone = Zone.ACTIONS; action = 2 } })
            }
        }

        if (rows.isNotEmpty()) {
            // The groups, as tabs: the one whose row is on show marked by the light's line, and kept in sight a gutter from
            // the screen's edges as the rows change under it, as the focused one is; OK takes the focus to its row
            val shownGroup = rows.getOrNull(focusedRow)?.first
            LaunchedEffect(shownGroup) { shownGroup?.let { chipSight[it] }?.bringIntoView() }
            // The kit's row of pills (PillsRow): from the gutter, scrolling with the focus, its pieces' light and lift whole
            PillsRow(bleed = GUTTER.dp, gap = Gaps.PIECES.dp, modifier = Modifier.padding(horizontal = GUTTER.dp).offset(y = CHIPS_Y.dp)) {
                rows.forEachIndexed { index, (group, _) ->
                    SelectChip(stringResource(group.label), on = group == shownGroup, onClick = { focusRow(index) },
                        modifier = Modifier
                            .focusRequester(chips.getOrPut(group) { FocusRequester() })
                            .bringIntoViewRequester(chipSight.getOrPut(group) { BringIntoViewRequester() })
                            .nudge(first = index == 0, last = index == rows.lastIndex),
                        onFocused = { if (it) { zone = Zone.CHIPS; chipGroup = group } })
                }
            }
        }

        if (rows.isEmpty()) {
            // No channels, or the first lineup on its way: the page's name, and the kit's states where its content comes:
            // its message, or the loader while they are being made (under the message that says so)
            PageHead(stringResource(R.string.place_live))
            when {
                settled && !preparing -> PageEmpty(stringResource(R.string.live_none), line = stringResource(R.string.try_again),
                    icon = Icons.live)
                preparing -> {
                    PageEmpty(stringResource(R.string.live_preparing), icon = Icons.live)
                    PageLoading(true, top = PageGrid.contentTop() + EMPTY_H + PageGrid.CONTENT_GAP)
                }
                else -> PageLoading(true)
            }
        }

        // The rows, under the chips: one going up goes under them, fading away. Only the rows round the focus are composed
        // (a dozen groups' pictures would all load at once), each in its place, drawn from the focused row's
        Box(Modifier
            .fillMaxWidth()
            .offset(y = ROWS_CLIP.dp)
            .height((1080 - ROWS_CLIP).dp)
            .clipToBounds()) {
            Box(Modifier
                .fillMaxWidth()
                .offset(y = (ROWS_TOP - ROWS_CLIP).dp)
                .graphicsLayer {
                    translationY = -(focusedRow * ROW_H - landing.shift).dp.toPx()
                    alpha = landing.fade.value
                }) {
                rows.forEachIndexed { index, (group, list) ->
                    if (index >= focusedRow - ROWS_ABOVE && index <= focusedRow + ROWS_BELOW) key(group) {
                        val focus = rowFocus.getOrPut(group) { RowFocus() }
                        Box(Modifier.offset(y = (index * ROW_H).dp)) {
                            Faded(shown = index >= focusedRow) {
                                saved.SaveableStateProvider(group.name) {
                                    LiveShelf(group, list, focus, live, now,
                                        at = { focus.current.takeIf { zone == Zone.ROWS && focusedGroup == group } },
                                        onFocused = { channel ->
                                            if (group != focusedGroup) land(index)
                                            zone = Zone.ROWS
                                            focusedGroup = group
                                            focusedChannel = channel
                                        },
                                        onClick = onWatch)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Where Directo is, for the rail drawn at the root (the corner's clock with it): TV marked
        TopButtons(Modifier, tops, canFocus = { true },
            onPlace = { onPlace(it) },
            onFocused = {
                zone = Zone.TOP
                topButton = it
            },
            onLeft = { CapsuleKeys.reach() },
            onDown = {
                focusAction(action)
                true
            }, current = Place.LIVE)
    }
}

/**
 * A group's row, the scaffold's ([Shelf]): its heading the group's name with its note (Favoritos': los que marcaste,
 * primero; Tu biblioteca's: hechos con lo que ya has visto) and, while it has the focus, where it stands («2 de 9»); its
 * channels the one card with its words under it ([ShelfCard]: what is on, and the channel), each picture what is on (else
 * the channel's mark or monogram) with how far along, the focused one settling at the gutter as Inicio's rows do.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LiveShelf(group: Group, channels: List<Channel>, focus: RowFocus, live: LiveNow, now: Long, at: () -> Int?,
                      onFocused: (Channel) -> Unit, onClick: (Channel) -> Unit) {
    val label = stringResource(group.label)
    val note = when (group) {
        Group.FAVOURITES -> stringResource(R.string.live_favourites_note)
        Group.LIBRARY -> stringResource(R.string.live_library_note)
        else -> null
    }
    val state = rememberLazyListState()
    val density = LocalDensity.current
    val pivot = remember(density) { RowPivot(with(density) { GUTTER.dp.toPx() }) }
    val row = focus.row(list = state)
    CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
        Shelf(label, CHANNEL, state = state, row = row, note = note, at = at, of = channels.size) {
            itemsIndexed(channels, key = { _, channel -> channel.key }) { index, channel ->
                val on = Schedule.now(live.guide[channel.key], now)
                ShelfCard(CHANNEL, on?.let { fullTitle(it) } ?: channel.name, if (on != null) channel.name else sourceOf(channel, live.apps),
                    onClick = { onClick(channel) },
                    // Before the focused one, a card fades as it slides past the gutter
                    modifier = Modifier.leavingFade(state, index, CHANNEL.gap.dp),
                    card = focus.card(index, channels.size).nudge(first = index == 0, last = index == channels.lastIndex),
                    onFocused = { if (it) onFocused(channel) }) {
                    ChannelArt(channel, on, CHANNEL.w, CHANNEL.h, Modifier.matchParentSize(), CHANNEL.radius.dp, live.apps)
                    on?.let { CardBar(Schedule.progress(it, now)) }
                }
            }
        }
    }
}

/**
 * The head of a channel ([LiveHead]), as Inicio's spotlight told a card of Ahora en directo, with what comes after: the
 * live dot, the channel and where it comes from (its group, its service, or its app); what is on and its episode; when and
 * what kind after how far along; how long is left and what comes next. A channel with no guide: its name, and where it opens.
 */
@Composable
private fun DirectoHead(channel: Channel, guide: Guide, now: Long, apps: LiveApps) {
    val programmes = guide[channel.key]
    val on = Schedule.now(programmes, now)
    val next = Schedule.after(programmes, now)
    val source = sourceOf(channel, apps)
    val line = when {
        on != null -> listOfNotNull(timesOf(on), on.genre?.let { stringResource(it.label) }).joinToString("  ·  ")
        channel.origin == Origin.APP -> inAppLine(channel, apps)
        else -> null
    }
    val left = on?.let { stringResource(R.string.left, spokenMinutes(Schedule.minutesLeft(it, now))) }
    val after = next?.takeIf { on != null }?.let { stringResource(R.string.live_after, it.title) }
    LiveHead(if (on != null && source != channel.name) "${channel.name} · $source" else source, live = on != null,
        title = on?.let { fullTitle(it) } ?: channel.name, line = line, progress = on?.let { Schedule.progress(it, now) },
        told = false, more = listOfNotNull(left, after).joinToString("  ·  ").ifEmpty { null }?.replaceFirstChar { it.uppercase() })
}
