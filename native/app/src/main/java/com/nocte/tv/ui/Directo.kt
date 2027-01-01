package com.nocte.tv.ui

import com.nocte.tv.ui.look.heldWaits
import com.nocte.tv.ui.look.STATES_TOP
import com.nocte.tv.ui.look.NothingState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.nocte.tv.NocteApp
import com.nocte.tv.R
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.live.Channel
import com.nocte.tv.live.ChannelArrangement
import com.nocte.tv.live.ChannelSet
import com.nocte.tv.live.Dial
import com.nocte.tv.live.Favourites
import com.nocte.tv.live.Group
import com.nocte.tv.live.Guide
import com.nocte.tv.live.LiveArrangement
import com.nocte.tv.live.LiveChannels
import com.nocte.tv.live.LiveFavourites
import com.nocte.tv.live.LiveKeeper
import com.nocte.tv.live.Origin
import com.nocte.tv.live.Schedule
import com.nocte.tv.ui.look.ActionRow
import com.nocte.tv.ui.look.GroupButton
import com.nocte.tv.ui.look.BUTTON_H
import com.nocte.tv.ui.look.BrisaGround
import com.nocte.tv.ui.look.ChannelGroup
import com.nocte.tv.ui.look.ChannelGroups
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LightRow
import com.nocte.tv.ui.look.LiveLead
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.PageLoading
import com.nocte.tv.ui.look.RowHeading
import com.nocte.tv.ui.look.RowPivot
import com.nocte.tv.ui.look.SEPARATOR
import com.nocte.tv.ui.look.SpotGrid
import com.nocte.tv.ui.look.SpotWords
import com.nocte.tv.ui.look.SpotlightChange
import com.nocte.tv.ui.look.SpotlightWindow
import com.nocte.tv.ui.look.SpotlightWords
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.nudge
import com.nocte.tv.youtube.YouTube
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// En directo's places, in board pixels: Inicio's page (native/docs/brisa, board 1) with a channel in its window: the head's
// words and its actions at the grid's places (SpotGrid.HERO), then the rows of channels under the whole window
/** The first row's heading, under the actions; the focused row's heading lands here. */
private const val ROWS_TOP = 723
/** A row going up goes under this line, fading away: the actions' foot, and room for their light. */
private const val ROWS_CLIP = 700
/** A row from its heading to the next one's, which stays under the screen's foot: its heading, its cards, and air. */
private const val ROW_H = 358
/** The rows composed round the focused one: the one above (fading out as the focus leaves it) and the next below. */
private const val ROWS_ABOVE = 1
private const val ROWS_BELOW = 1
/** The actions, in their order. */
private const val WATCH = 0
private const val GUIDE = 1
private const val GROUPS = 2
private const val HEART = 3
private const val EDIT = 4
/** The actions' foot, where the groups' menu stands over their button; and the menu's height at the most. */
private val ACTIONS_FOOT = SpotGrid.HERO.actions + BUTTON_H
private val GROUPS_MOST = ACTIONS_FOOT - SpotGrid.HERO.y

/** Where Directo's focus is: the top menu, the spotlight's actions, their menu of groups or a row of channels. */
private enum class Zone { ACTIONS, GROUPS, ROWS }

/**
 * En directo as one of Inicio's places, in Nocte's look: the channels by group, the household's favourites
 * first (Los que marcaste, primero), then their own groups (Editar canales), under the spotlight that tells what is on the
 * focused channel once the focus rests on it, each channel with its number. OK plays a channel in Nocte ([onWatch]), or
 * opens its broadcaster's app; Guía opens the guide on it ([onGuide]); Editar canales, the household's order, groups and
 * hidden channels ([onEdit]). It shows what LiveKeeper keeps: what of the lineup is missing is made as Directo opens, each
 * source's channels showing as they come, and while it is open the guide and the logos come at once
 * ([LiveKeeper.attend]), never waiting for a quiet moment.
 */
@Composable
fun DirectoScreen(onWatch: (Channel) -> Unit, onGuide: (Channel?) -> Unit, onBack: () -> Unit,
                  onEdit: () -> Unit = {}) {
    val context = LocalContext.current
    val menus = LocalCardMenus.current
    var apps by remember { mutableStateOf(LiveApps.last) }
    var settled by remember { mutableStateOf(LiveApps.last != null && LiveKeeper.lineup != null) }
    // While Directo is open, what it lacks (a source's channels, what is on, the logos) waits for no quiet moment
    DisposableEffect(Unit) {
        val release = LiveKeeper.attend()
        onDispose { release() }
    }
    LaunchedEffect(Unit) {
        val app = context.applicationContext
        val read = withContext(Dispatchers.IO) {
            LiveFavourites.load(app)
            LiveArrangement.load(app)
            LiveApps.read(app)
        }
        LiveKeeper.load(app)
        apps = read
        settled = true
        LiveKeeper.ensure(app)
    }
    val shown = apps ?: LiveApps.NONE
    val lineup = LiveKeeper.lineup
    val arrangement = LiveArrangement.current
    // The household's dial: their order, the hidden left out, each channel's number
    val dial = remember(lineup, shown, arrangement) { LiveArrangement.dial(LiveChannels.offered(lineup, shown.labels), arrangement) }
    DirectoContent(dial, arrangement, LiveKeeper.guide, LiveFavourites.current, rememberLiveClock(), settled, LiveKeeper.preparing, shown,
        onWatch = { channel ->
            if (channel.origin != Origin.APP) onWatch(channel)
            // A broadcaster's app that did not open: the pill at the foot says so (look.md 8)
            else if (!openApp(context, channel)) {
                menus.say(context.getString(R.string.live_app_missing, channel.app?.let { shown.labels[it] } ?: channel.name))
            }
        },
        onGuide = onGuide,
        onFavourite = { LiveFavourites.toggle(context, it.key) },
        onEdit = onEdit,
        onBack = onBack,
        onRest = { channel ->
            // A broadcaster on YouTube live (La Séptima): its live found as the focus rests on it, ready for OK (kept 20 min)
            val link = channel.link?.takeIf { channel.origin == Origin.YOUTUBE } ?: return@DirectoContent
            runCatching { YouTube.live(NocteApp.of(context).http, link) }.onFailure { if (it is CancellationException) throw it }
        })
}

/**
 * Directo as drawn from what it is given (the shots draw it so): Inicio's page with a channel at its head. The window holds
 * what is on the channel the focus rests on, or the channel's own plate ([LiveWindow]); the words beside it on the ground
 * tell it ([DirectoHead]); under them Ver ahora, Guía, Grupos (the groups' menu over its button: OK on one takes the focus to
 * its row), Canal favorito and Editar canales; then the rows of channels, the kit's landscape cards ([LiveCard]). Up and
 * Down go between them by hand, as Compose's search would skip the rows faded away above the focus; each row's heading
 * lands on one line in one glide ([Landing]); Left and Right stop at a row's ends with a nudge. Back goes to the first
 * channel of the first row, the rows back at their top, and from there out ([backOnRows]). [now], the time, is read where
 * it is said: the half minute never composes the page.
 */
@Composable
internal fun DirectoContent(dial: Dial, arrangement: ChannelArrangement, guide: Guide, favourites: Favourites, now: () -> Long, settled: Boolean,
                            preparing: Boolean, apps: LiveApps, onWatch: (Channel) -> Unit, onGuide: (Channel?) -> Unit,
                            onFavourite: (Channel) -> Unit, onBack: () -> Unit,
                            onEdit: () -> Unit = {}, onRest: suspend (Channel) -> Unit = {}) {
    val covered = LocalCovered.current
    val scope = rememberCoroutineScope()
    val channels = dial.channels
    val rows = remember(dial, favourites, arrangement) { ChannelSet.of(dial, favourites, arrangement).map { it.id to it } }
    val rowFocus = remember { HashMap<String, RowFocus>() }
    val actions = remember { List(EDIT + 1) { FocusRequester() } }
    val root = remember { FocusRequester() }
    // A row composed again finds its cards where it left them (its LazyRow's state is saved while it is away)
    val saved = rememberSaveableStateHolder()
    var zone by remember { mutableStateOf(Zone.ROWS) }
    var action by remember { mutableIntStateOf(0) }
    var focusedGroup by remember { mutableStateOf<String?>(null) }
    /** The groups' menu: the row its focus is on, and where its button stands among the actions, in pixels. */
    var menuAt by remember { mutableIntStateOf(0) }
    var menuX by remember { mutableIntStateOf(0) }
    var focusedChannel by remember { mutableStateOf<Channel?>(null) }
    var restedChannel by remember { mutableStateOf<Channel?>(null) }
    var holding by remember { mutableStateOf(false) }
    var onRoot by remember { mutableStateOf(false) }
    /** A key has been pressed here: from then on the focus keeps its channel, whatever comes before it. */
    val touched = remember { booleanArrayOf(false) }
    val focusedRow = rows.indexOfFirst { it.first == focusedGroup }.coerceAtLeast(0)
    // The rows move only here: the focused one's heading to the first row's place, in one decelerating glide; with Menos
    // animaciones at once, the rows coming up in a short fade
    val landing = rememberLanding()

    /** The column glides from the focused row to the one at [index]: a step glides, a group's jump is there at once. */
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

    fun focusAction(which: Int) {
        runCatching { actions[which].requestFocus() }
    }

    /** The focus back where it was: a page or the player over Directo closed, or the rows came. */
    fun focusBack() {
        when {
            rows.isEmpty() -> runCatching { root.requestFocus() }
            zone == Zone.ACTIONS || zone == Zone.GROUPS -> focusAction(action)
            else -> focusRow(focusedRow)
        }
    }

    fun goUp() {
        when (zone) {
            Zone.ROWS -> if (focusedRow > 0) focusRow(focusedRow - 1) else {
                // The actions act on the channel the focus left at once, rested or not
                restedChannel = focusedChannel ?: restedChannel
                focusAction(action)
            }
            Zone.ACTIONS -> CornerWay.reach()
            Zone.GROUPS -> Unit
        }
    }

    fun goDown() {
        when (zone) {
            Zone.ACTIONS -> focusRow(focusedRow)
            Zone.ROWS -> if (focusedRow < rows.lastIndex) focusRow(focusedRow + 1)
            Zone.GROUPS -> Unit
        }
    }

    /** A key with the groups' menu open: Back, Left and Right close it, the focus back on its button; Up and Down stay in it. */
    fun inMenu(key: Key): Boolean = when (key) {
        Key.Back, Key.DirectionLeft, Key.DirectionRight -> {
            focusAction(GROUPS)
            true
        }
        Key.DirectionUp -> menuAt == 0
        Key.DirectionDown -> menuAt == rows.lastIndex
        else -> false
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
    // Not while the status corner holds it: it gives it back to the piece it came from
    val away = focusAway()
    LaunchedEffect(holding, onRoot, covered, rows, away) {
        if (covered || away || (holding && !(onRoot && rows.isNotEmpty()))) return@LaunchedEffect
        awaitFrame()
        focusBack()
    }
    // Favoritos coming or going while the focus is above the rows: they start again from the first (a channel just
    // marked shows at once in Favoritos); a row gone gives its place to the first
    LaunchedEffect(rows) {
        if (zone != Zone.ROWS || rows.none { it.first == focusedGroup }) focusedGroup = rows.firstOrNull()?.first
        // The first lineup comes a source at a time, a broadcaster's channels before the apps' already there: with nothing
        // pressed yet the focus goes with its first channel, not with the one that was
        if (!touched[0] && holding && !covered && !atStart()) toStart()
    }
    // The head tells the first channel at once, then a channel only once the focus rests on it (Inicio's rule); the
    // focused channel read in a snapshot, never in the page's body, which each press composed again whole
    LaunchedEffect(Unit) {
        snapshotFlow { focusedChannel }.collectLatest { channel ->
            if (restedChannel != null) heroRest()
            restedChannel = channel
        }
    }
    LaunchedEffect(restedChannel?.key) { restedChannel?.let { onRest(it) } }
    val first = rows.firstOrNull()?.second?.channels?.firstOrNull()
    val subject = restedChannel?.let { wanted -> channels.firstOrNull { it.key == wanted.key } } ?: first

    Page(Modifier
        .drawWithContent { if (!covered) drawContent() }
        // Before the page's own handling of the keys, which goes from row to row
        .heldWaits { landing.shift }
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            touched[0] = true
            if (zone == Zone.GROUPS) return@onPreviewKeyEvent inMenu(event.key)
            when (event.key) {
                Key.Back -> {
                    backOnRows(atStart(), ::toStart, onBack)
                    true
                }
                // With no channels Up goes on to the status corner, as on every page
                Key.DirectionUp -> rows.isNotEmpty().also { if (it) goUp() }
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
        canvas = { BrisaGround() }, shade = false) {
        if (subject != null) {
            DirectoHead(subject, dial.number(subject.key), guide, now, apps)
            fun button(which: Int, icon: ImageVector, words: String, more: Modifier = Modifier, on: Boolean = false, act: () -> Unit) =
                GroupButton(icon, words, more.focusRequester(actions[which]), on = on, key = which, onClick = act)
            // The row's own place, which the groups' menu is measured from
            val line = remember { arrayOfNulls<LayoutCoordinates>(1) }
            ActionRow(button(WATCH, Icons.play, stringResource(R.string.live_watch)) { onWatch(subject) }, listOf(
                button(GUIDE, Icons.guide, stringResource(R.string.live_guide)) { onGuide(subject) },
                button(GROUPS, Icons.layers, stringResource(R.string.live_groups), Modifier.onPlaced { cell ->
                    line[0]?.takeIf { it.isAttached }?.let { menuX = it.localPositionOf(cell).x.roundToInt() }
                }) {
                    menuAt = focusedRow
                    zone = Zone.GROUPS
                },
                button(HEART, if (subject.key in favourites) Icons.heartFull else Icons.heart, stringResource(R.string.live_favourite),
                    on = subject.key in favourites) { onFavourite(subject) },
                // The household's channels: their order (the numbers), the hidden ones, their own groups
                button(EDIT, Icons.edit, stringResource(R.string.live_edit)) { onEdit() },
            ), Modifier.offset(SpotGrid.HERO.x.dp, SpotGrid.HERO.actions.dp).onPlaced { line[0] = it }, onFocused = { which, on ->
                if (on) {
                    zone = Zone.ACTIONS
                    action = which as Int
                }
            })
        }

        if (rows.isEmpty()) {
            // No channels, or the first lineup on its way: the page's name, and the kit's states where its content comes:
            // its message, or the loader while they are being made (under the message that says so)
            PageHead(stringResource(R.string.place_live))
            when {
                settled && !preparing -> NothingState(Icons.live, stringResource(R.string.live_none),
                    Modifier.offset(GUTTER.dp, STATES_TOP.dp), stringResource(R.string.try_again))
                preparing -> PageLoading(true, line = stringResource(R.string.live_preparing))
                else -> PageLoading(true)
            }
        }

        // The rows, under the actions: one going up goes under them, fading away. Only the rows round the focus are composed
        // (a dozen groups' pictures would all load at once), each in its place, drawn from the focused row's
        Box(Modifier
            .fillMaxWidth()
            .offset(y = ROWS_CLIP.dp)
            .height((PageGrid.H - ROWS_CLIP).dp)
            .clipToBounds()) {
            Box(Modifier
                .fillMaxWidth()
                .offset(y = (ROWS_TOP - ROWS_CLIP).dp)
                .landsOn(landing) { focusedRow * ROW_H }) {
                rows.forEachIndexed { index, (group, set) ->
                    if (index >= focusedRow - ROWS_ABOVE && index <= focusedRow + ROWS_BELOW) key(group) {
                        val focus = rowFocus.getOrPut(group) { RowFocus() }
                        Box(Modifier.offset(y = (index * ROW_H).dp)) {
                            Faded(shown = index >= focusedRow) {
                                saved.SaveableStateProvider(group) {
                                    LiveShelf(set, dial, focus, guide, apps, now,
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

        if (rows.isNotEmpty()) {
            // The groups, over their button, on the one whose row is on show
            val names = rows.map { setLabel(it.second) }
            Box(Modifier.offset { IntOffset(SpotGrid.HERO.x.dp.roundToPx() + menuX, 0) }.height(ACTIONS_FOOT.dp),
                contentAlignment = Alignment.BottomStart) {
                ChannelGroups(open = zone == Zone.GROUPS,
                    groups = remember(rows, names) { rows.mapIndexed { i, row -> ChannelGroup(names[i], row.second.channels.size) } },
                    current = focusedRow, most = GROUPS_MOST, onPick = { focusRow(it) }, onFocused = { menuAt = it })
            }
        }

    }
}

/**
 * A group's row, as Inicio's: its heading ([RowHeading]) the group's name with its note (Favoritos': los que marcaste,
 * primero; Tu biblioteca's: hechos con lo que ya has visto; a group of the household's: theirs) and, while it has the
 * focus, where it stands («2 de 9»); its channels the kit's landscape cards ([LiveCard]), the focused one settling at the
 * page's edge, those before it fading as they slide past it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LiveShelf(set: ChannelSet, dial: Dial, focus: RowFocus, guide: Guide, apps: LiveApps, now: () -> Long, at: () -> Int?,
                      onFocused: (Channel) -> Unit, onClick: (Channel) -> Unit) {
    val channels = set.channels
    val note = when {
        set.own != null -> stringResource(R.string.live_own_note)
        set.group == Group.FAVOURITES -> stringResource(R.string.live_favourites_note)
        set.group == Group.LIBRARY -> stringResource(R.string.live_library_note)
        else -> null
    }
    val state = rememberLazyListState()
    val density = LocalDensity.current
    // The cards' frames hold a little room round their picture: the pictures start at the page's edge
    val lead = Cinema.EDGE - Cinema.PAD
    val pivot = remember(density) { RowPivot(with(density) { lead.dp.toPx() }) }
    Column {
        RowHeading(setLabel(set), Modifier.padding(horizontal = Cinema.EDGE.dp), note = note, at = at, of = channels.size)
        CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
            LightRow(state = state, modifier = focus.row(Modifier.fillMaxWidth(), state), contentPadding = PaddingValues(horizontal = lead.dp),
                horizontalArrangement = Arrangement.spacedBy(Cinema.ROW_GAP)) {
                itemsIndexed(channels, key = { _, channel -> channel.key }) { index, channel ->
                    LiveCard(channel, dial.number(channel.key), guide[channel.key], apps, now, onClick = { onClick(channel) },
                        modifier = Modifier
                            .leavingFade(state, index, Cinema.ROW_GAP)
                            .then(focus.card(index, channels.size))
                            .nudge(first = index == 0, last = index == channels.lastIndex),
                        onFocused = { if (it) onFocused(channel) })
                }
            }
        }
    }
}

/**
 * Directo's head, Inicio's ([SpotlightWindow], [SpotlightWords]) on a channel: the window holds what is on, or the channel's
 * plate; the words, after the tag of what is on the air: the channel by its number; what is on and
 * its episode; when, how long is left, what kind and where it comes from; what it is about; and what comes after it. A channel with no guide: its
 * name, and where it opens. Each change fades as Inicio's ([SpotlightChange]).
 */
@Composable
private fun DirectoHead(channel: Channel, number: Int?, guide: Guide, now: () -> Long, apps: LiveApps) {
    val programmes = guide[channel.key]
    val on by remember(programmes, now) { derivedStateOf { Schedule.now(programmes, now()) } }
    SpotlightWindow { LiveWindow(channel, on, apps) }

    val source = sourceOf(channel, apps)
    val showing = on
    // The channel by its number, on one line beside the tag; where it comes from ends the facts, which drop it where they are long
    val kind = showing?.genre?.let { stringResource(it.label) }
    val named = listOfNotNull(number?.toString(), if (showing != null) channel.name else source).joinToString(SEPARATOR)
    val words = SpotWords(showing?.let { fullTitle(it) } ?: channel.name, key = channel.key to showing?.start, eyebrow = named,
        facts = if (showing == null) listOfNotNull(if (channel.origin == Origin.APP) inAppLine(channel, apps) else null)
            else listOfNotNull(timesOf(showing), stringResource(R.string.left, spokenMinutes(Schedule.minutesLeft(showing, now()))),
                kind, source.takeIf { it != channel.name && it != kind }),
        plot = showing?.plot)
    val next = showing?.let { programme -> Schedule.after(programmes, programme.start) }
        ?.let { stringResource(R.string.live_next_line, clockOf(it.start), it.title) }
    SpotlightChange(Told(words, showing != null, next), key = { it.words.key }, logo = { null }) { told ->
        SpotlightWords(told.words, grid = SpotGrid.HERO,
            lead = if (told.live) { { LiveLead(stringResource(R.string.live_no_guide)) } } else null,
            more = told.next?.let { line ->
                { BasicText(line, Modifier.padding(top = SpotGrid.HERO.plotGap.dp), style = Type.pageLine, maxLines = 1,
                    overflow = TextOverflow.Ellipsis) }
            })
    }
}

/** What [DirectoHead] says of a channel: its [words], whether it is on the air, and what comes [next]. */
private data class Told(val words: SpotWords, val live: Boolean, val next: String?)
