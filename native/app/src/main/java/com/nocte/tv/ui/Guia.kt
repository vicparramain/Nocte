package com.nocte.tv.ui

import com.nocte.tv.ui.look.Brisa
import com.nocte.tv.ui.look.STATES_TOP
import com.nocte.tv.ui.look.NothingState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.live.Channel
import com.nocte.tv.live.ChannelArrangement
import com.nocte.tv.live.ChannelSet
import com.nocte.tv.live.Dial
import com.nocte.tv.live.Favourites
import com.nocte.tv.live.Guide
import com.nocte.tv.live.GuideGrid
import com.nocte.tv.live.GuideSize
import com.nocte.tv.live.LiveArrangement
import com.nocte.tv.live.LiveChannels
import com.nocte.tv.live.LiveFavourites
import com.nocte.tv.live.LiveKeeper
import com.nocte.tv.live.Origin
import com.nocte.tv.live.Programme
import com.nocte.tv.live.Reminders
import com.nocte.tv.live.Schedule
import com.nocte.tv.live.programmeId
import com.nocte.tv.ui.look.ActionRow
import com.nocte.tv.ui.look.GroupButton
import com.nocte.tv.ui.look.BUTTON_H
import com.nocte.tv.ui.look.BrisaGround
import com.nocte.tv.ui.look.ChannelGroup
import com.nocte.tv.ui.look.ChannelGroups
import com.nocte.tv.ui.look.GuideAxis
import com.nocte.tv.ui.look.GuideCell
import com.nocte.tv.ui.look.GuideChannel
import com.nocte.tv.ui.look.GuideHour
import com.nocte.tv.ui.look.CellNow
import com.nocte.tv.ui.look.GuideNowLine
import com.nocte.tv.ui.look.GuideRuler
import com.nocte.tv.ui.look.GuideShape
import com.nocte.tv.ui.look.HINT_H
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.KeyHint
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.SEPARATOR
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.corners
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

// The guide's places, in board pixels: Brisa's board 24 on the page's ground, its channels at the gutter, its programmes to the
// screen's right edge, under the head of what the focus is on and its actions
/** Where the programmes start and how much of them the screen shows: near six half hours. */
private const val GRID_X = GUTTER + GuideShape.CELLS_X
private const val GRID_W = PageGrid.W - GRID_X
/** A programme going on past the screen's edge is drawn this far past it, so its corners are not seen there. */
private const val PAST_EDGE = Space.S40
/** What the keys do, at the page's foot; the line of now ends a little over it. */
private const val HINT_TOP = PageGrid.H - PageGrid.BOTTOM - HINT_H
private const val LINE_FOOT = HINT_TOP - 6
/** Room kept over the first row for a focused programme's growth, where the rows going up are cut. */
private const val ROWS_OVER = Space.S12
/** After a channel's plate: the app it opens in, and a favourite's heart. */
private const val APP_MARK = Space.S28
private const val APP_CORNER = Space.S8
private const val HEART = Space.S20

/**
 * The guide at one of its sizes ([GuideSize], the household's: 5, 8 or 12 channels at once, as TiviMate's), every place on
 * the page following from it. Five, board 24 number by number under the whole head (the channel, what is on, when, its
 * plot); eight, the head without its plot; twelve, without its eyebrow either (its line begins with the channel). Every size
 * keeps the board's words at their size, its hours, its line and its keys at the foot.
 */
private class GuideLayout(rows: Int) {
    val shape = GuideShape.of(rows)
    val rows = shape.rows
    /** The head's lines: the eyebrow (the channel and its source) but at twelve, the plot at five alone. */
    val eyebrow = rows < 12
    val plot = rows <= 5
    val actionsTop = PageGrid.TOP + (if (eyebrow) PageGrid.EYEBROW_H + PageGrid.FIRST_GAP else 0) + PageGrid.TITLE_H +
        (if (plot) 2 else 1) * (PageGrid.LINE_GAP + PageGrid.LINE_H) + PageGrid.HEAD_GAP
    /** The ruler's top, under the actions, and the first row's. */
    val top = actionsTop + BUTTON_H + Space.S20
    val rowsTop = top + GuideShape.TOP
}

/** The foot pill that says something (a reminder set or taken back) comes in the hint's place, their middles on one line. */
private const val NOTE_BOTTOM = PageGrid.H - (HINT_TOP + HINT_H / 2 + Space.S28)

/**
 * The guide, Brisa's board 24 on the page's ground: at the top what the focus is on, its actions under it; then the
 * channels down the left on their plates by their numbers, the household's order (Editar canales), each programme a cell as
 * long as it lasts under a ruler that starts a half hour before now: what has gone at half strength, what is on now tinted
 * up to the accent's line of the hour. Five, eight or twelve channels at once ([GuideSize]: Ajustes › Directo, or the button
 * among the guide's actions). Up and Down change channel, Left and Right the time; Left at the start opens the groups; OK
 * puts the channel on (or opens its app), or on a programme still to come asks to be told as it starts (Avísame). It reads
 * only what LiveKeeper keeps. Opened on [start], a channel's key.
 */
@Composable
fun GuiaScreen(start: String?, onWatch: (Channel) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val menus = LocalCardMenus.current
    var apps by remember { mutableStateOf(LiveApps.last ?: LiveApps.NONE) }
    // While the guide is open, what it lacks (what is on, the logos) waits for no quiet moment
    DisposableEffect(Unit) {
        val release = LiveKeeper.attend()
        onDispose { release() }
    }
    LaunchedEffect(Unit) {
        val app = context.applicationContext
        if (LiveApps.last == null) apps = withContext(Dispatchers.IO) { LiveApps.read(app) }
        withContext(Dispatchers.IO) {
            Reminders.load(app)
            LiveArrangement.load(app)
            GuideSize.load(app)
        }
        LiveKeeper.load(app)
        // What of the lineup is missing made now, as Directo does (the guide may open first, from the player's list)
        LiveKeeper.ensure(app)
    }
    val lineup = LiveKeeper.lineup
    // The household's dial: their order, by number, the hidden left out (marking a favourite moves no row)
    val arrangement = LiveArrangement.current
    val dial = remember(lineup, apps, arrangement) { LiveArrangement.dial(LiveChannels.offered(lineup, apps.labels), arrangement) }
    val kept = Reminders.current
    val reminders = remember(kept) { kept.map { it.id }.toSet() }
    GuiaContent(dial, LiveKeeper.guide, LiveFavourites.current, rememberLiveClock(), start, apps, GuideSize.current,
        onWatch = { channel ->
            if (channel.origin != Origin.APP) onWatch(channel)
            // A broadcaster's app that did not open: the pill at the foot says so (look.md 8)
            else if (!openApp(context, channel)) {
                menus.say(context.getString(R.string.live_app_missing, channel.app?.let { apps.labels[it] } ?: channel.name))
            }
        },
        onFavourite = { LiveFavourites.toggle(context, it.key) },
        onSize = { GuideSize.save(context, it) },
        onBack = onBack,
        reminders = reminders,
        onRemind = { channel, programme ->
            val on = Reminders.toggleProgramme(context, channel, programme)
            menus.say(if (on) context.getString(R.string.live_reminder_set, clockOf(programme.start))
                else context.getString(R.string.live_reminder_off))
        },
        arrangement = arrangement)
}

/** Where the guide's focus is: its programmes, the actions over them, or the groups' menu at their left. */
private enum class GuidePart { GRID, ACTIONS, GROUPS }

/**
 * The guide as GuiaScreen draws it from what it is given (the shots draw it so). [reminders]: the ids of the programmes the
 * household asked to be told of (live/Reminders.kt); OK on a programme still to come asks or stops asking ([onRemind]).
 * [arrangement]: the household's own groups, beside the catalog's in the groups' menu. The grid is one focus: the programme
 * it is on is drawn focused.
 *
 * It is the page with most on it, so nothing here reads where the focus is, where the ruler starts or what time it is as it
 * composes: each part reads what it needs in itself ([GuideHead], [GuideRow]), so a key composes the cell it leaves, the
 * one it reaches and the head's words, and the clock's half minute only the words that say it.
 */
@Composable
internal fun GuiaContent(dial: Dial, guide: Guide, favourites: Favourites, now: () -> Long, start: String?,
                         apps: LiveApps, rows: Int, onWatch: (Channel) -> Unit, onFavourite: (Channel) -> Unit,
                         onSize: (Int) -> Unit, onBack: () -> Unit, reminders: Set<String> = emptySet(),
                         onRemind: (Channel, Programme) -> Unit = { _, _ -> },
                         arrangement: ChannelArrangement = ChannelArrangement.NONE) {
    val covered = LocalCovered.current
    val menus = LocalCardMenus.current
    val layout = remember(rows) { GuideLayout(GuideSize.of(rows)) }
    val shown = layout.rows
    DisposableEffect(menus) {
        menus.noteBottom = NOTE_BOTTOM
        onDispose { menus.noteBottom = null }
    }
    // The groups to choose among (Left at the start), and the one listed, by its id: none, every channel. A channel's heart
    // taken off while its group is listed moves no row: the group is as it was opened until another is chosen
    val sets = remember(dial, favourites, arrangement) { ChannelSet.of(dial, favourites, arrangement) }
    var listed by remember { mutableStateOf<String?>(null) }
    val group = remember(listed, dial) { sets.firstOrNull { it.id == listed } }
    val channels = group?.channels ?: dial.channels
    val offset by remember(now) {
        derivedStateOf { ZoneId.systemDefault().rules.getOffset(Instant.ofEpochSecond(now() / 3600 * 3600)).totalSeconds.toLong() }
    }
    // The ruler starts no earlier than the half hour before the one now is in, so what has just ended shows, quiet
    val earliest by remember(now) { derivedStateOf { GuideGrid.halfHour(now(), offset) - GuideGrid.STEP } }
    val base = remember { earliest }
    var focusKey by remember { mutableStateOf(start ?: channels.firstOrNull()?.key) }
    val row by remember(channels) { derivedStateOf { channels.indexOfFirst { it.key == focusKey }.coerceAtLeast(0) } }
    var first by remember { mutableIntStateOf((row - 2).coerceIn(0, maxOf(channels.size - shown, 0))) }
    var focusTime by remember { mutableLongStateOf(now()) }
    var window by remember { mutableLongStateOf(earliest) }
    var part by remember { mutableStateOf(GuidePart.GRID) }
    var button by remember { mutableIntStateOf(0) }
    var groupAt by remember { mutableIntStateOf(0) }
    val grid = remember { FocusRequester() }
    /** Ver ahora, Canal favorito, the guide's size and Avísame (on a programme still to come). */
    val buttons = remember { List(4) { FocusRequester() } }
    // The ruler never starts earlier: as time goes on, it moves on with it
    LaunchedEffect(Unit) { snapshotFlow { earliest }.collect { if (window < it) window = it } }
    // The ruler and the rows glide where they go, Motion's one decelerating move a key (Inicio's rows' own), taken on from
    // where they are by the next; with Menos animaciones they are there at once
    val shift = remember { Animatable((window - base).toFloat()) }
    LaunchedEffect(Unit) { snapshotFlow { window }.collectLatest { shift.animateTo((it - base).toFloat(), Motion.glide()) } }
    val axis = remember(base) { GuideAxis(base) { shift.value } }
    val scrolled = remember { Animatable(first.toFloat()) }
    LaunchedEffect(Unit) { snapshotFlow { first }.collectLatest { scrolled.animateTo(it.toFloat(), Motion.glide()) } }
    // Another size, or another group: the focused channel kept in view, the actions gliding to their new place and the rows
    // coming anew
    val actionsY by animateFloatAsState(layout.actionsTop.toFloat(), Motion.glide(), label = "actions")
    val anew = remember { Animatable(1f) }
    val drawnFor = remember { arrayOf<Any?>(shown to listed) }
    LaunchedEffect(shown, listed) {
        if (drawnFor[0] == shown to listed) return@LaunchedEffect
        drawnFor[0] = shown to listed
        first = first.coerceIn(maxOf(row - shown + 1, 0), maxOf(minOf(row, channels.size - shown), 0))
        scrolled.snapTo(first.toFloat())
        anew.snapTo(0f)
        anew.animateTo(1f, Motion.fade())
    }

    val any = channels.isNotEmpty()
    /** A channel's programmes the focus can take: from the one on now on. */
    fun ahead(of: Channel?) = of?.let { c -> guide[c.key].filter { it.stop > now() } }.orEmpty()
    val channel by remember(channels) { derivedStateOf { channels.getOrNull(row) } }
    val programmes by remember(channels, guide, now) { derivedStateOf { ahead(channel) } }
    val index by remember(channels, guide, now) { derivedStateOf { GuideGrid.indexAt(programmes, maxOf(focusTime, now())) } }
    val focused by remember(channels, guide, now) { derivedStateOf { programmes.getOrNull(index) } }
    /** A programme still to come has the focus: OK, and Avísame, ask to be told as it starts. */
    val toCome by remember(channels, guide, now) { derivedStateOf { (focused?.start ?: 0L) > now() } }
    val reminded by remember(channels, guide, now, reminders) {
        derivedStateOf { channel?.let { c -> focused?.let { programmeId(c.key, it.start) in reminders } } == true }
    }

    val inGroups by remember { derivedStateOf { part == GuidePart.GROUPS } }

    fun moveTo(next: Int) {
        val target = channels.getOrNull(next) ?: return
        focusKey = target.key
        if (next < first) first = next
        if (next > first + shown - 1) first = next - shown + 1
        // The time stays; the ruler moves on only for a programme past it
        val there = ahead(target).let { it.getOrNull(GuideGrid.indexAt(it, maxOf(focusTime, now()))) }
        if (there != null && there.start > window) window = GuideGrid.follow(window, there.start, earliest, offset)
    }

    /** To the programme [by] places along the row; on what is on now the ruler is at its start again. */
    fun step(by: Int): Boolean {
        val next = programmes.getOrNull(index + by) ?: return false
        focusTime = maxOf(next.start, now())
        window = if (next.start <= now()) earliest else GuideGrid.follow(window, next.start, earliest, offset)
        return true
    }

    fun focusActions(which: Int) {
        runCatching { buttons[if (which == 3 && !toCome) 0 else which].requestFocus() }
    }

    fun focusGrid() {
        runCatching { grid.requestFocus() }
    }

    /**
     * Where the guide opened (on [start], else its first channel; a group's first) at the programme on now, the ruler at
     * now: Back goes there from anywhere, the rows as they opened, and from there out ([backOnRows]).
     */
    val homeRow = channels.indexOfFirst { it.key == start }.coerceAtLeast(0)
    fun atStart() = part == GuidePart.GRID && row == homeRow && focusTime <= now() && window == earliest

    fun toStart(): Boolean {
        val home = channels.getOrNull(homeRow) ?: return false
        focusKey = home.key
        first = (homeRow - 2).coerceIn(0, maxOf(channels.size - shown, 0))
        focusTime = now()
        window = earliest
        focusGrid()
        return true
    }

    /** [set]'s channels listed (none: every channel), on the channel the focus was on where it is among them, else the first. */
    fun list(set: ChannelSet?) {
        val next = set?.channels ?: dial.channels
        val at = next.indexOfFirst { it.key == focusKey }.coerceAtLeast(0)
        focusKey = next.getOrNull(at)?.key
        first = (at - 2).coerceIn(0, maxOf(next.size - shown, 0))
        focusTime = now()
        window = earliest
        listed = set?.id
        focusGrid()
    }

    // Back over the guide (the player closed): the focus where it was
    LaunchedEffect(covered) {
        if (covered) return@LaunchedEffect
        awaitFrame()
        if (part == GuidePart.ACTIONS && any) focusActions(button) else focusGrid()
    }

    Page(Modifier
        .drawWithContent { if (!covered) drawContent() }
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            if (part == GuidePart.GROUPS) return@onPreviewKeyEvent when (event.key) {
                // Back, and Right to the programmes, close them; nothing lies before them
                Key.Back, Key.DirectionRight -> {
                    focusGrid()
                    true
                }
                Key.DirectionLeft -> true
                Key.DirectionUp -> groupAt == 0
                Key.DirectionDown -> groupAt == sets.size
                else -> false
            }
            if (event.key == Key.Back) {
                // A group's channels first go back to all of them
                if (atStart() && group != null) list(null) else backOnRows(atStart(), ::toStart, onBack)
                return@onPreviewKeyEvent true
            }
            if (part == GuidePart.ACTIONS) return@onPreviewKeyEvent when (event.key) {
                // The top: the music's mark while a song is queued
                Key.DirectionUp -> {
                    CornerWay.reach()
                    true
                }
                Key.DirectionDown -> {
                    focusGrid()
                    true
                }
                else -> false
            }
            when (event.key) {
                Key.DirectionUp -> {
                    if (row > 0) moveTo(row - 1) else if (channel != null) focusActions(0)
                    true
                }
                Key.DirectionDown -> {
                    moveTo(row + 1)
                    true
                }
                // Nothing before the programme on now: the groups are there
                Key.DirectionLeft -> {
                    if (!step(-1) && channel != null) {
                        groupAt = sets.indexOfFirst { it.id == listed } + 1
                        part = GuidePart.GROUPS
                    }
                    true
                }
                Key.DirectionRight -> {
                    step(1)
                    true
                }
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                    val at = channel
                    val programme = focused
                    if (at != null && programme != null && toCome) onRemind(at, programme) else at?.let(onWatch)
                    true
                }
                else -> false
            }
        },
        canvas = { BrisaGround() }, shade = false) {
        if (!any) {
            // No channels yet: the page's name, and the kit's message where its content comes, as En directo's
            PageHead(stringResource(R.string.live_guide))
            NothingState(Icons.live, stringResource(R.string.live_none), Modifier.offset(GUTTER.dp, STATES_TOP.dp), stringResource(R.string.try_again))
        } else {
            GuideHead({ channel }, { focused }, { reminded }, dial, now, apps, layout)
        }

        // The rows and what stands over them come anew with another size or another group
        val sheet = Modifier.graphicsLayer {
            alpha = anew.value
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }
        // Where the ruler is, to the half of what it shows: what is composed round it stays while it glides within that
        val round = remember(base) { derivedStateOf { base + Math.floorDiv(window - base, ROUND) * ROUND } }
        if (any) {
            GuideDay({ window }, now, group, sheet.offset(GUTTER.dp, (layout.top + DAY_TOP).dp).width(GuideShape.CHANNEL_W.dp))
            GuideHours(axis, { round.value }, now, sheet.offset(GRID_X.dp, layout.top.dp).width(GRID_W.dp))
            // The line of now, behind the rows, whose cells draw it on over them (CellNow): over all but the focused one
            GuideNowLine(axis, now, LINE_FOOT - layout.top - GuideShape.LINE_TOP,
                sheet.offset(GRID_X.dp, (layout.top + GuideShape.LINE_TOP).dp).width(GRID_W.dp))
        }

        // The rows: those on show whole, those coming in and going out fading. The grid is the page's one focus below the
        // actions, there with no channel too, so Back always reaches the page
        Box(sheet
            .offset(y = (layout.rowsTop - ROWS_OVER).dp)
            .fillMaxWidth()
            .height((PageGrid.H - layout.rowsTop + ROWS_OVER).dp)
            .clipToBounds()
            .focusRequester(grid)
            .onFocusChanged { if (it.isFocused) part = GuidePart.GRID }
            .focusable()) {
            GuideRows(channels, { first }, shown) { r ->
                val rowChannel = channels[r]
                /** The programme of this row the focus is on, by its start; null while it is on another. */
                val focusOn = remember(channels, guide, r) {
                    derivedStateOf { if (part == GuidePart.GRID && row == r) focused?.start ?: NO_GUIDE else null }
                }
                GuideRow(rowChannel, dial.number(rowChannel.key), guide[rowChannel.key], { round.value }, { window }, axis, now,
                    focusedStart = { focusOn.value }, favourite = rowChannel.key in favourites, apps = apps, shape = layout.shape,
                    reminders = reminders,
                    modifier = Modifier
                        .offset(y = ROWS_OVER.dp)
                        // The focused row's cell over the next row's: its halo falls on them
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            layout(placeable.width, placeable.height) { placeable.place(0, 0, zIndex = if (row == r) 1f else 0f) }
                        }
                        .graphicsLayer {
                            val place = r - scrolled.value
                            translationY = (place * layout.shape.step).dp.toPx()
                            alpha = (1f - maxOf(-place, place - (shown - 1), 0f)).coerceIn(0f, 1f)
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        })
            }
        }

        if (any) {
            GuideKeys({ part }, { toCome }, { reminded })

            // The actions: Ver ahora, the heart, the guide's size (OK: the next, 5, 8, 12), and Avísame (or Quitar aviso) on a
            // programme to come, last, so nothing before it moves as it comes and goes
            GuideActions(buttons, { channel }, favourites, shown, { toCome }, { reminded },
                onHeld = {
                    part = GuidePart.ACTIONS
                    button = it
                },
                onWatch = onWatch, onFavourite = onFavourite, onSize = { onSize(GuideSize.next(shown)) },
                onRemind = { focused?.let { programme -> channel?.let { onRemind(it, programme) } } },
                modifier = Modifier.offset { IntOffset(GUTTER.dp.roundToPx(), actionsY.dp.roundToPx()) })

            // The groups, at the left of the programmes over their channels, on the one listed: Todos, Favoritos, the
            // household's own and the catalog's
            val all = stringResource(R.string.live_all)
            val names = sets.map { setLabel(it) }
            ChannelGroups(open = inGroups,
                groups = remember(sets, names, all) {
                    listOf(ChannelGroup(all, dial.channels.size)) + sets.mapIndexed { i, set -> ChannelGroup(names[i], set.channels.size) }
                },
                current = sets.indexOfFirst { it.id == listed } + 1,
                most = PageGrid.H - PageGrid.BOTTOM - layout.top,
                onPick = { list(sets.getOrNull(it - 1)) }, onFocused = { groupAt = it },
                modifier = Modifier.offset((GUTTER - GROUPS_OUT).dp, layout.top.dp))
        }

    }
}

/** The focus on a channel with no guide: its one cell, which starts before any other and never ends. */
private const val NO_GUIDE = 0L
private const val NO_END = Long.MAX_VALUE / 4
/** What the ruler moves on by before what is composed round it does. */
private const val ROUND = GuideGrid.SPAN / 2
/** The hours composed for the ruler's glides: how many, and how many of them before [ROUND]'s start. */
private const val HOURS = 21
private const val HOURS_BEFORE = 6
/** The day's line, on the hours' own. */
private const val DAY_TOP = 18
/** The groups' menu stands a row's side out of the gutter, so its names line up with the page's words. */
private const val GROUPS_OUT = Space.S40

/** The rows round those on show ([first] and [shown] of them, one more each side), each by its channel. */
@Composable
private fun GuideRows(channels: List<Channel>, first: () -> Int, shown: Int, row: @Composable (Int) -> Unit) {
    val at = first()
    for (r in (at - 1).coerceAtLeast(0)..minOf(at + shown, channels.lastIndex)) key(channels[r].key) { row(r) }
}

/** The ruler's hours round where it is, and the badge of now ([GuideRuler]). */
@Composable
private fun GuideHours(axis: GuideAxis, round: () -> Long, now: () -> Long, modifier: Modifier) {
    val from = round()
    val hours = remember(from) { List(HOURS) { i -> (from + (i - HOURS_BEFORE) * GuideGrid.STEP).let { GuideHour(it, clockOf(it)) } } }
    GuideRuler(axis, hours, now, { clockOf(now()) }, modifier)
}

/** What the keys do where the focus is: on a programme still to come OK asks to be told, or stops asking. It makes way
 * while the pill at the foot says something (a reminder set or taken back), which comes in its place. */
@Composable
private fun GuideKeys(part: () -> GuidePart, toCome: () -> Boolean, reminded: () -> Boolean) {
    val menus = LocalCardMenus.current
    val hint by remember {
        derivedStateOf {
            when {
                part() == GuidePart.ACTIONS -> R.string.live_guide_hint_actions
                part() == GuidePart.GROUPS -> R.string.live_guide_hint_groups
                !toCome() -> R.string.live_guide_hint
                reminded() -> R.string.live_guide_hint_unremind
                else -> R.string.live_guide_hint_remind
            }
        }
    }
    val shown = animateFloatAsState(if (menus.note == null) 1f else 0f, Motion.fade(), label = "guide hint")
    KeyHint(stringResource(hint), Modifier.offset(GUTTER.dp, HINT_TOP.dp).graphicsLayer {
        alpha = shown.value
        compositingStrategy = CompositingStrategy.ModulateAlpha
    })
}

/** The guide's buttons, on the channel the focus is on ([channel]). */
@Composable
private fun GuideActions(buttons: List<FocusRequester>, channel: () -> Channel?, favourites: Favourites, shown: Int, toCome: () -> Boolean,
                         reminded: () -> Boolean, onHeld: (Int) -> Unit, onWatch: (Channel) -> Unit, onFavourite: (Channel) -> Unit,
                         onSize: () -> Unit, onRemind: () -> Unit, modifier: Modifier) {
    val marked = channel()?.let { it.key in favourites } == true
    val ahead = toCome()
    ActionRow(GroupButton(Icons.play, stringResource(R.string.live_watch), Modifier.focusRequester(buttons[0]), key = 0) { channel()?.let(onWatch) },
        listOfNotNull(
            GroupButton(if (marked) Icons.heartFull else Icons.heart, stringResource(R.string.live_favourite), Modifier.focusRequester(buttons[1]),
                on = marked, key = 1) { channel()?.let(onFavourite) },
            GroupButton(Icons.rows, stringResource(R.string.live_guide_rows, shown), Modifier.focusRequester(buttons[2]), key = 2, onClick = onSize),
            if (ahead) GroupButton(Icons.bell, stringResource(if (reminded()) R.string.live_unremind else R.string.live_remind),
                Modifier.focusRequester(buttons[3]), on = reminded(), key = 3, onClick = onRemind) else null,
        ), modifier, onFocused = { which, on -> if (on) onHeld(which as Int) })
}

/** The day the ruler starts on (and the [group] listed), at the left of its hours. */
@Composable
private fun GuideDay(window: () -> Long, now: () -> Long, group: ChannelSet?, modifier: Modifier) {
    val zone = ZoneId.systemDefault()
    val day by remember(window, now) { derivedStateOf { Instant.ofEpochSecond(window()).atZone(zone).toLocalDate() } }
    val today by remember(now) { derivedStateOf { Instant.ofEpochSecond(now()).atZone(zone).toLocalDate() } }
    BasicText(dayOf(day, today, group), modifier, style = Type.note, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** "Hoy · lunes 7", "Mañana · martes 8": the [day] the ruler starts on; with a [group] listed, its name before the day. */
@Composable
private fun dayOf(day: LocalDate, today: LocalDate, group: ChannelSet?): String {
    val locale = LocalConfiguration.current.locales[0]
    val named = remember(day, locale) { day.format(DateTimeFormatter.ofPattern("EEEE d", locale)) }
    return when {
        group != null -> setLabel(group) + SEPARATOR + named
        day == today -> stringResource(R.string.live_today, named)
        day == today.plusDays(1) -> stringResource(R.string.live_tomorrow, named)
        else -> named.replaceFirstChar { it.uppercase() }
    }
}

/**
 * What the focus is on: the channel by its number and where it comes from; what is on and its episode; the tag of what is
 * on the air and how long is left, or when it is to come, what kind, the bell that says the household will be told, or
 * where an app's channel opens; its plot. Each change fades over the last.
 */
@Composable
private fun GuideHead(channel: () -> Channel?, programme: () -> Programme?, reminded: () -> Boolean, dial: Dial, now: () -> Long,
                      apps: LiveApps, layout: GuideLayout) {
    val subject by remember(channel, programme, reminded, layout) {
        derivedStateOf { channel()?.let { GuideSubject(it, programme(), reminded(), layout.eyebrow, layout.plot) } }
    }
    // Another size crossfades the head too, its lines as many as the size shows
    FadeSwap(subject) { (shownChannel, shown, told, eyebrow, plot) ->
        val number = dial.number(shownChannel.key)
        val moment = now()
        val on = shown == null || shown.start <= moment && moment < shown.stop
        val named = listOfNotNull(number?.toString(), shownChannel.name).joinToString(SEPARATOR)
        val parts = buildList {
            if (!eyebrow) add(named)
            shown?.let { p ->
                if (on) {
                    add(stringResource(R.string.left, spokenMinutes(Schedule.minutesLeft(p, moment))).replaceFirstChar { it.uppercase() })
                    add(timesOf(p))
                } else add(whenOf(p, moment))
                p.genre?.let { add(stringResource(it.label)) }
            }
            if (shownChannel.origin == Origin.APP) add(inAppLine(shownChannel, apps))
        }
        LiveHead(if (eyebrow) named + SEPARATOR + sourceOf(shownChannel, apps) else null, live = on,
            title = shown?.let { fullTitle(it) } ?: shownChannel.name, line = parts.joinToString(SEPARATOR).ifEmpty { null },
            told = told, plot = shown?.plot, plotLine = plot)
    }
}

/** What the guide's head tells: the channel and the programme the focus is on, a reminder set, and the lines it has. */
private data class GuideSubject(val channel: Channel, val programme: Programme?, val told: Boolean, val eyebrow: Boolean, val plot: Boolean)

/** A programme to come: "Hoy · 21:30 – 22:30", or "Mañana · 9:00 – 9:30". */
@Composable
private fun whenOf(programme: Programme, now: Long): String {
    val zone = ZoneId.systemDefault()
    val day = Instant.ofEpochSecond(programme.start).atZone(zone).toLocalDate()
    val today: LocalDate = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
    return stringResource(if (day.isAfter(today)) R.string.live_tomorrow else R.string.live_today, timesOf(programme))
}

/**
 * A channel's row: its number and its plate at the left ([GuideChannel]), the app it opens in and a favourite's heart after
 * it, quiet; then its programmes ([GuideCell]), each as wide as it lasts under the ruler, one begun before it cut to its
 * start, one going on past the screen's edge with its words inside the page's margin. A channel with no guide has one cell:
 * "En directo", or where it opens. As high as the guide's size makes its rows.
 */
@Composable
private fun GuideRow(channel: Channel, number: Int?, programmes: List<Programme>, round: () -> Long, window: () -> Long, axis: GuideAxis,
                     now: () -> Long, focusedStart: () -> Long?, favourite: Boolean, apps: LiveApps, shape: GuideShape,
                     reminders: Set<String>, modifier: Modifier) {
    Box(modifier.fillMaxWidth().height(shape.cell.dp)) {
        GuideChannel(number, shape, Modifier.offset(GUTTER.dp), marks = {
            channel.app?.takeIf { channel.origin == Origin.APP }?.let { apps.icons[it] }?.let {
                Image(it, contentDescription = null, Modifier.size(APP_MARK.dp).corners(APP_CORNER.dp), contentScale = ContentScale.Fit)
            }
            if (favourite) Icon(Icons.heartFull, { Brisa.accent }, HEART.dp)
        }) {
            ChannelOnPlate(channel, GuideShape.PLATE_W, shape.plate, radius = shape.corner)
        }
        // What may show as the ruler glides: what it shows before where it is, and as much after what it shows
        val from = round()
        val label = if (channel.origin == Origin.APP) inAppLine(channel, apps) else stringResource(R.string.live_no_guide)
        val cells = remember(programmes, from, label) {
            Schedule.window(programmes, from - GuideGrid.SPAN, from + 5 * ROUND + GuideGrid.STEP)
                .ifEmpty { listOf(Programme(NO_GUIDE, NO_END, label)) }
        }
        Layout(content = {
            for (programme in cells) key(programme.start) {
                GuideProgramme(programme, shape.times, axis, now, focusedStart,
                    asked = programme.start != NO_GUIDE && programmeId(channel.key, programme.start) in reminders)
            }
        }, modifier = Modifier.offset(GRID_X.dp)) { measurables, _ ->
            val edge = GRID_W.dp.toPx()
            val past = edge + PAST_EDGE.dp.toPx()
            val seen = edge - PageGrid.RIGHT.dp.toPx() + CELL_ROOM.dp.toPx()
            val gap = GuideShape.GAP.dp.toPx()
            val second = GuideAxis.SECOND.dp.toPx()
            val height = shape.cell.dp.roundToPx()
            val rest = window()
            val places = IntArray(measurables.size)
            val placed = arrayOfNulls<Placeable>(measurables.size)
            measurables.forEachIndexed { i, measurable ->
                val cell = cells[i]
                val start = axis.at(cell.start).dp.toPx()
                val stop = axis.at(cell.stop).dp.toPx() - gap
                if (stop < 1f || start >= edge) return@forEachIndexed
                // As long as it lasts, one number however the ruler moves; cut at the ruler's start and past the screen
                val long = (cell.stop - cell.start) * second - gap
                val wide = if (start >= 0f && stop <= past) long.roundToInt() else (minOf(stop, past) - maxOf(start, 0f)).roundToInt()
                if (wide < 1) return@forEachIndexed
                // Its words' room is the one it has once the ruler rests, so a glide writes nothing again
                val restStart = (cell.start - rest) * second
                val words = minOf(minOf(restStart + long, past) - maxOf(restStart, 0f), seen - maxOf(restStart, 0f)).roundToInt()
                places[i] = maxOf(start, 0f).roundToInt()
                placed[i] = measurable.measure(Constraints(words.coerceIn(0, wide), wide, height, height))
            }
            layout(edge.roundToInt(), height) {
                // The focused one over its neighbours, a little larger than its place
                val lit = focusedStart()
                placed.forEachIndexed { i, placeable -> placeable?.place(places[i], 0, zIndex = if (cells[i].start == lit) 1f else 0f) }
            }
        }
    }
}

/** A programme's cell ([GuideCell]) in its row: whether it has the focus, is on now or has gone is read here alone. */
@Composable
private fun GuideProgramme(programme: Programme, times: Boolean, axis: GuideAxis, now: () -> Long, focusedStart: () -> Long?, asked: Boolean) {
    val none = programme.start == NO_GUIDE
    val lit by remember(programme, focusedStart) { derivedStateOf { focusedStart() == programme.start } }
    val gone by remember(programme, now) { derivedStateOf { programme.stop <= now() } }
    val begun by remember(programme, now) { derivedStateOf { programme.start <= now() } }
    val p = cinemaFocus(lit)
    GuideCell(remember(programme) { fullTitle(programme) },
        times = if (none || !times) null else remember(programme) { clockOf(programme.start) + SEPARATOR + clockOf(programme.stop) },
        start = if (none || !times) null else remember(programme) { clockOf(programme.start) },
        p = { p.value }, past = gone, told = asked && !begun,
        // From the cell's left edge, where it is cut by the ruler's start, to now
        now = if (!begun || gone) null
        else remember(programme, axis, now) { CellNow(!none, { axis.at(now()) - maxOf(axis.at(programme.start), 0f) }, { axis.lit(now()) }) })
}

/** A cell's own room at its words' sides: the words of one going past the screen's edge end at the page's margin. */
private const val CELL_ROOM = 18
