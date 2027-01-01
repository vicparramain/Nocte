package com.nocte.tv.ui

import com.nocte.tv.ui.look.DOCK_RADIUS
import androidx.compose.ui.platform.LocalContext
import com.nocte.tv.apps.AppCatalog
import com.nocte.tv.ui.look.CAPSULE_RADIUS
import com.nocte.tv.ui.look.stone
import com.nocte.tv.ui.look.Stones
import androidx.compose.runtime.key
import com.nocte.tv.ui.look.DeskPiece
import com.nocte.tv.ui.look.cellsOn
import com.nocte.tv.ui.look.dockScale
import com.nocte.tv.ui.look.givesWay
import com.nocte.tv.dream.DeskRest
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.apps.AppTile
import com.nocte.tv.dream.skyWords
import com.nocte.tv.jellyfin.AppCard
import com.nocte.tv.jellyfin.InicioRows
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.LiveMark
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.ShelfMark
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.live.Channel
import com.nocte.tv.live.Programme
import com.nocte.tv.live.Schedule
import com.nocte.tv.ui.look.CAPSULE_GAP
import com.nocte.tv.ui.look.CapsuleButton
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.ClockCut
import com.nocte.tv.ui.look.DeskDock
import com.nocte.tv.ui.look.DeskGrid
import com.nocte.tv.ui.look.DeskPass
import com.nocte.tv.ui.look.Landscape
import com.nocte.tv.ui.look.LocalInSight
import com.nocte.tv.ui.look.DockCell
import com.nocte.tv.ui.look.DockGap
import com.nocte.tv.ui.look.DownHint
import com.nocte.tv.ui.look.EdgeBump
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LightRow
import com.nocte.tv.ui.look.LineWays
import com.nocte.tv.ui.look.PLATE_ART_RADIUS
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.RestClock
import com.nocte.tv.ui.look.RestGrid
import com.nocte.tv.ui.look.ResumeGrid
import com.nocte.tv.ui.look.ResumePlate
import com.nocte.tv.ui.look.RowHeading
import com.nocte.tv.ui.look.RowPivot
import com.nocte.tv.ui.look.SEPARATOR
import com.nocte.tv.ui.look.WidgetGrid
import com.nocte.tv.ui.look.appear
import com.nocte.tv.ui.look.nudge
import com.nocte.tv.weather.Weather
import com.nocte.tv.weather.WeatherKeeper
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/*
 * Inicio as a desktop (docs/brisa/escritorio.py, the household's sketches approved on 30 December 2026): a landscape over the
 * whole screen that goes with the hour and the sky, the big clock, the household's widgets, «Sigue donde estabas» and the dock. Its
 * rows are one Down below it (Inicio.kt).
 */

// ----- what the desktop decides, pure (EscritorioTest) --------------------------------------------------------------------

/**
 * «Sigue donde estabas», in one row: the film or episode left last, then the music, the channel and the game left last, each
 * its one, and after them the rest of Seguir viendo in its own order. So what each part of Nocte left shows without a step,
 * and nothing of Seguir viendo is lost. What a widget [there] tells already has no plate ([Once]).
 */
internal fun deskPlates(watching: List<Title>, music: Title?, live: Title?, game: Title?, there: Set<WidgetKind> = emptySet()): List<Title> =
    listOfNotNull(watching.firstOrNull(), music.takeIf { WidgetKind.MUSIC !in there }, live.takeIf { WidgetKind.LIVE !in there },
        game.takeIf { WidgetKind.GAME !in there }) + watching.drop(1)

/** Nothing twice on the desktop: what each part of it says of its own, by the widgets [there]. */
internal class Once(private val there: Set<WidgetKind>) {
    /** The degrees and the sky, on the clock's line. */
    val sky: Boolean get() = WidgetKind.WEATHER !in there
    /** The song and its pause, in the status corner. */
    val song: Boolean get() = WidgetKind.MUSIC !in there
    /** ¿Qué vemos?, over the clock beside Mi lista. */
    val ask: Boolean get() = WidgetKind.ASK !in there
}

/** The dock's cells, the gaps between its groups among them. */
internal sealed interface DockItem {
    data class Go(val place: Place) : DockItem
    data class App(val app: AppTile) : DockItem

    /** Whose cell it is, however its picture is read again. */
    val id: Any get() = when (this) {
        is Go -> place
        is App -> app.packageName
        else -> this
    }

    data object AllApps : DockItem
    data object Gap : DockItem
}

/**
 * The dock: Buscar while there is something to [search], first of all, where Home leaves the focus (the household, 31 December
 * 2026: over the clock it was «lejísimos»), apart from the rest by the same line as the apps; the [places] but Inicio, as the household has them; its first apps, as many as it chose ([most]); Todas las apps ([allApps]). Ajustes opens from Panel rápido (the household, 30 December 2026: «la idea es que el dock no sea tan gigante»);
 * here only where the dock would hold nothing at all.
 */
internal fun dockItems(places: List<Place>, apps: List<AppTile>, allApps: Boolean, most: Int = InicioPrefs.APPS, search: Boolean = false): List<DockItem> {
    val groups = listOf(
        listOfNotNull(DockItem.Go(Place.SEARCH).takeIf { search }),
        places.filter { it.group == 1 && it != Place.HOME }.map { DockItem.Go(it) },
        apps.take(most).map { DockItem.App(it) },
        listOfNotNull(DockItem.AllApps.takeIf { allApps })).filter { it.isNotEmpty() }
    return groups.reduceOrNull { all, group -> all + DockItem.Gap + group } ?: listOf(DockItem.Go(Place.SETTINGS))
}

/** What may stand over the clock, at its left edge. */
internal enum class DeskTool(val label: Int, val icon: ImageVector) {
    MY_LIST(Place.MY_LIST.label, Place.MY_LIST.icon), ASK(R.string.ask_pill, Icons.spark)
}

/**
 * What stands over the clock: Mi lista and, while someone can answer ([asks]), ¿Qué vemos? beside it (the household, 31 December
 * 2026), each unless a widget [there] is it already ([Once]).
 */
internal fun deskTools(there: Set<WidgetKind> = emptySet(), asks: Boolean = false): List<DeskTool> =
    listOfNotNull(DeskTool.MY_LIST.takeIf { WidgetKind.MY_LIST !in there }, DeskTool.ASK.takeIf { asks && Once(there).ask })

/** A cell of the dock being carried by hand (Mover), as a widget is: [now], the dock with it here. Among its own kind alone. */
internal class CarryingCell(val item: DockItem, val now: List<DockItem>) {
    /** One step to the left (-1) or the right (1); null where its group ends. */
    fun step(by: Int): CarryingCell? {
        val at = now.indexOf(item)
        val other = now.getOrNull(at + by)?.takeIf { it != SEARCH && it::class == item::class } ?: return null
        return CarryingCell(item, now.toMutableList().apply {
            this[at] = other
            this[at + by] = item
        })
    }

    companion object {
        /** Whether [item] has another of its own kind beside it to change places with. */
        fun moves(item: DockItem, items: List<DockItem>): Boolean =
            item != DockItem.Gap && item != SEARCH && items.count { it != SEARCH && it::class == item::class } > 1

        /** Buscar's cell: always the first. */
        private val SEARCH = DockItem.Go(Place.SEARCH)
    }
}

/** [all], with those of [moved] in its order in the places they had: a dock shows a part of what the household ordered. */
internal fun <T> reordered(all: List<T>, moved: List<T>): List<T> {
    val next = moved.filter { it in all }.iterator()
    return all.map { if (it in moved) next.next() else it }
}

// ----- the desktop's state ------------------------------------------------------------------------------------------------

/** Where the desktop's focus is and was: the dock, the plates over it, the widgets over them, Mi lista and ¿Qué vemos?. */
@Stable
internal class DeskFocus {
    val dock = RowFocus()
    val plates = RowFocus()
    val widgets = RowFocus()
    val tools = RowFocus()
    /** The part that had the focus last. */
    var last = dock
        private set

    /** The column and the row one walks the widgets along, kept through those of several cells ([WidgetLayout.next]). */
    var column = 0
        private set
    var row = 0
        private set
    /** The music widget's control the arrows are on; none: the widget itself. */
    var key by mutableStateOf<SongKey?>(null)
    /** The widget in the hand, carried (Mover) or stretched (Tamaño); none. */
    var carrying by mutableStateOf<Carrying?>(null)
    /** The dock's cell being carried, the same way. */
    var cell by mutableStateOf<CarryingCell?>(null)
    /** Something is in the hand. */
    val holding: Boolean get() = carrying != null || cell != null
    /** The key that left it, or put it back, has still to come up. */
    var settled = false

    /** The focus is on the widget [spot]: the line one walks goes through it. */
    fun line(spot: WidgetSpot) {
        column = column.coerceIn(spot.x, spot.x + spot.w - 1)
        row = row.coerceIn(spot.y, spot.y + spot.h - 1)
    }

    /** To the widget at [index] of [spots], from outside them, or straight to one of its keys ([entry]); false where there is none. */
    fun toWidget(spots: List<WidgetSpot>, index: Int?, entry: (WidgetSpot) -> SongKey? = { null }): Boolean {
        val spot = spots.getOrNull(index ?: return false) ?: return false
        key = entry(spot)
        column = spot.x
        row = spot.y + spot.h - 1
        widgets.moved(index)
        return widgets.restore()
    }

    /** The focus is on [part] now: the plates it came from go back to their start, as any row; the dock and the widgets never. */
    fun on(part: RowFocus) {
        if (part !== last) leave()
        if (part !== widgets) key = null
        last = part
    }

    /** A key took the focus out of where it was. */
    fun leave() {
        if (last !== dock && last !== widgets) last.backToStart()
    }

    /** Back to where it was: on the dock where that is gone. */
    fun restore(): Boolean = last.restore() || dock.restore()

    /** To the dock, where it was left. */
    fun toDock(): Boolean {
        on(dock)
        return dock.restore()
    }

    /** Home: the dock's first piece from now on, wherever the focus was; a widget being carried goes back where it was. */
    fun atStart() {
        key = null
        carrying = null
        cell = null
        settled = false
        last = dock
        listOf(dock, plates, widgets, tools).forEach { it.moved(0) }
    }
}

/** Whether the desktop's landscape covers the whole screen now, so nothing under it need draw (Inicio's ground). */
internal object DeskCover {
    var whole by mutableStateOf<() -> Boolean>({ false })
}

// ----- the desktop --------------------------------------------------------------------------------------------------------

/**
 * The desktop over Inicio's rows: [tools] (Mi lista, ¿Qué vemos?) on the status corner's line, the widgets ([spots], of [data]),
 * [plates] and the dock ([items]) on their landscape. It gives way to the rows
 * in one short move ([DeskPass]), as [gone] goes from 0 to 1, read where it is drawn. [there]: its pieces
 * may take the focus. [ready]: its parts have been read, so they come in together. [why]: what this Inicio is where it has
 * nothing to go on with (a Jellyfin away, no channels yet). [at]: a still clock (the shots). [seen]: the landscape shows;
 * [calm]: something is over it, or the rows come up, so nothing in it moves.
 */
@Composable
internal fun Desktop(plates: List<Title>, spots: List<WidgetSpot>, data: WidgetData, items: List<DockItem>, focus: DeskFocus, start: FocusRequester,
                     live: LiveNow?, now: Long, home: Int, why: Alone?, below: Boolean, ready: Boolean, gone: () -> Float,
                     there: () -> Boolean, seen: Boolean, calm: Boolean, at: LocalDateTime?, tools: List<DeskTool>, onTool: (DeskTool) -> Unit,
                     onFocused: () -> Unit, onPlate: (Title) -> Unit,
                     onPlateMenu: (Title) -> Unit, onWidget: (WidgetKind) -> Unit, onKey: (SongKey) -> Unit, onWidgetMenu: (WidgetSpot) -> Unit,
                     onWidgets: (List<WidgetSpot>) -> Unit, onDock: (DockItem) -> Unit,
                     onDockMenu: (DockItem) -> Unit, onDockKeep: (List<DockItem>) -> Unit, onDown: () -> Boolean) {
    val density = LocalDensity.current
    val standing = focus.cell?.now ?: items
    val cells = standing.filter { it != DockItem.Gap }
    // Its cells are composed in one order while they are the same ones, and stand where the household has them: one carried
    // keeps the focus, which a cell composed again in another place would lose
    val slots = remember(standing.map { it.id }.toSet()) { standing }
    // Something came over the desktop, or another app in front, with a widget in the hand: it goes back where it was
    DisposableEffect(seen) {
        onDispose {
            focus.carrying = null
            focus.cell = null
            focus.settled = false
        }
    }
    /** To the first of [parts] that is there; the dock always is. */
    fun to(vararg parts: Pair<RowFocus, Boolean>): Boolean {
        for ((part, shown) in parts) if (shown && part.home()) {
            focus.on(part)
            return true
        }
        return focus.toDock()
    }
    val once = remember(spots) { Once(spots.mapTo(HashSet()) { it.kind }) }
    /** To the widgets from under them: the nearest over the piece the focus is on, of [from]. */
    fun over(from: RowFocus): Boolean {
        val scale = density.density
        val middle = (from.middle() ?: 0f) / scale - DeskGrid.WIDGETS_LEFT - WidgetGrid.W / 2f
        return ready && focus.toWidget(spots, WidgetLayout.above(spots, middle / (WidgetGrid.W + WidgetGrid.GAP))) { SongKey.entry(it.size, songKeys(it, data), Way.UP) }
    }
    val resuming = focus.plates to (ready && plates.isNotEmpty())
    val finding = focus.tools to tools.isNotEmpty()
    // The top line is one: from its last piece at the left, Right goes on to the corner's first, and Left from there comes back;
    // Down from either goes to what stands under them
    val down by rememberUpdatedState({ ready && focus.toWidget(spots, WidgetLayout.corner(spots)) || to(resuming) })
    DisposableEffect(seen) {
        val under = { down() }
        val before = { focus.tools.restore().also { if (it) focus.on(focus.tools) } }
        if (seen) {
            CornerWay.down = under
            StatusCorner.before = before
        }
        onDispose {
            if (CornerWay.down === under) CornerWay.down = null
            if (StatusCorner.before === before) StatusCorner.before = null
        }
    }
    // At rest its pieces lift off and leave the landscape (dream/DeskRest.kt); each says so ([stone])
    SideEffect { DeskRest.open = spots.isEmpty() }
    if (at == null) DeskRest.Watch(ready && seen && !calm && !focus.holding, data.tonight)
    Box(Modifier.fillMaxSize()
        .drawWithContent { if (gone() < 1f) drawContent() }) {
        /** A piece in its place, at [left] and [top] of the screen, as it leaves. */
        fun Modifier.leaves(part: DeskPiece, left: Int = 0, top: Int = 0) = padding(start = left.dp, top = top.dp).let { with(DeskPass) { it.leaves(gone, part) } }
        Box(with(DeskPass) { Modifier.fillMaxSize().dissolves(gone) }) {
            Landscape(seen, calm || Stones.moving, at, open = spots.isEmpty()) { whole -> DeskCover.whole = { gone() == 0f && whole() } }
        }
        DisposableEffect(Unit) { onDispose { DeskCover.whole = { false } } }
        Box(with(DeskPass) { Modifier.fillMaxSize().recedes(gone) }) {
            if (ready) {
                Box(Modifier.leaves(DeskPiece.CLOCK, Cinema.EDGE, DeskGrid.CLOCK_TOP).appear()) { DeskClock(at, once.sky) }
                Row(Modifier.leaves(DeskPiece.CLOCK, Cinema.EDGE, PageGrid.CLOCK_TOP).appear()
                    .deskKeys({
                        EdgeBump.bump(FocusDirection.Up)
                        true
                    }) { plates.isEmpty() && over(focus.tools) || to(resuming) }, Arrangement.spacedBy(CAPSULE_GAP.dp)) {
                    tools.forEachIndexed { index, tool ->
                        CapsuleButton(tool.icon, stringResource(tool.label), { onTool(tool) }, Modifier.stone(turn = 5, back = 1 + index, radius = CAPSULE_RADIUS)
                            .then(focus.tools.card(index, tools.size))
                            .focusProperties { canFocus = there() }
                            .then(if (index == tools.lastIndex) Modifier.rightTo { StatusCorner.focusFromLeft() } else Modifier)
                            .nudge(first = index == 0, last = index == tools.lastIndex)
                            .deskFocused(focus, focus.tools, onFocused))
                    }
                }
                if (spots.isNotEmpty()) DeskWidgets(spots, data, focus, there, at, onFocused, onWidget, onKey, onWidgetMenu, onWidgets,
                    onUp = { if (!StatusCorner.focus() && !focus.tools.restore()) EdgeBump.bump(FocusDirection.Up) }, onDown = { to(resuming) },
                    Modifier.leaves(DeskPiece.WIDGETS, DeskGrid.WIDGETS_LEFT, DeskGrid.WIDGETS_TOP).appear())
                if (why != null) AloneWelcome(why, Modifier.leaves(DeskPiece.PLATES, top = if (plates.isEmpty()) DeskGrid.HEADING_TOP else DeskGrid.WORDS_TOP).stone(turn = 4, back = 4, solid = false).appear(), if (plates.isEmpty()) ALONE_W else DeskGrid.WORDS_W)
                if (plates.isNotEmpty()) DeskPlates(plates, focus, live, now, home, there, onFocused, onPlate, onPlateMenu,
                    Modifier.leaves(DeskPiece.PLATES, top = DeskGrid.HEADING_TOP).appear().deskKeys({ over(focus.plates) || to(finding) }) { focus.toDock() })
            }
            val scale = dockScale(cells.size, standing.size - cells.size)
            DeskDock(Modifier.align(Alignment.BottomCenter).padding(bottom = DeskGrid.DOCK_FOOT.dp).leaves(DeskPiece.DOCK).stone(turn = 6, back = 0, radius = DOCK_RADIUS)
                .onPreviewKeyEvent { event -> (focus.cell != null || focus.settled) && focus.carryCell(event, onDockKeep) }
                .deskKeys({ plates.isEmpty() && over(focus.dock) || to(resuming, finding) }) {
                    if (!onDown()) EdgeBump.bump(FocusDirection.Down)
                    true
                }, scale) {
                slots.forEachIndexed { slot, was ->
                    // The key round all of it: inside the branch, a cell whose neighbour is taken away would be composed again
                    key(was.id) { if (was == DockItem.Gap) DockGap() else {
                        val at = standing.indexOfFirst { it.id == was.id }
                        val item = standing[at]
                        val index = cells.indexOf(item)
                        DeskCell(item, { onDock(item) }, if (item == DockItem.AllApps) null else { { onDockMenu(item) } }, focus.cell?.item == item, Modifier.cellsOn(at - slot)
                            .then(focus.dock.card(index, cells.size))
                            .then(if (index == 0) Modifier.focusRequester(start) else Modifier)
                            .focusProperties { canFocus = there() }
                            .nudge(first = index == 0, last = index == cells.lastIndex)
                            .deskFocused(focus, focus.dock, onFocused))
                    } }
                }
            }
            if (focus.holding) DownHint(stringResource(if (focus.carrying?.stretching == true) R.string.desk_stretch_hint else R.string.desk_move_hint), Modifier.align(Alignment.BottomCenter).padding(bottom = DeskGrid.HINT_FOOT.dp), arrow = false)
            // Under a widget's card its foot would cut the words in two
            else if (below && !LocalInSight.current) DownHint(stringResource(R.string.desk_below), Modifier.align(Alignment.BottomCenter).padding(bottom = DeskGrid.HINT_FOOT.dp).leaves(DeskPiece.HINT).stone(turn = 6, back = 1, solid = false))
        }
    }
}

/** Up and Down from one of the desktop's parts: each goes to the next by hand, never by where the pieces stand. */
private fun Modifier.deskKeys(onUp: () -> Boolean, onDown: () -> Boolean): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    when (event.key) {
        Key.DirectionUp -> onUp()
        Key.DirectionDown -> onDown()
        else -> false
    }
}

/** Right from the last piece of the desktop's top line: on to the status corner, which stands at its other end. */
private fun Modifier.rightTo(there: () -> Boolean): Modifier = onPreviewKeyEvent { event ->
    event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight && there()
}

/** A piece of [part] that says so to the desktop as the focus comes to it. */
internal fun Modifier.deskFocused(focus: DeskFocus, part: RowFocus, onFocused: () -> Unit): Modifier = onFocusChanged {
    if (!it.hasFocus) return@onFocusChanged
    focus.on(part)
    onFocused()
}

/** The big clock and the day, with the sky on their line ([tellsSky]) unless a widget tells it: the minute's turn composes it alone. */
@Composable
private fun DeskClock(at: LocalDateTime?, tellsSky: Boolean) {
    val turn = minuteNow()
    val now = at ?: LocalDate.now().atTime(turn)
    val day = dayWords(now)
    val epoch = System.currentTimeMillis() / 1000
    val sky = if (tellsSky) Weather.shown(WeatherKeeper.sky, WeatherKeeper.spot, epoch) else null
    val weather = sky?.let { Weather.degrees(it.temperature) + SEPARATOR + stringResource(skyWords(Weather.kindOf(it.code))) }
    RestClock("%02d:%02d".format(now.hour, now.minute), day, sky?.let { skyIcon(it, at?.atZone(ZoneId.systemDefault())?.toEpochSecond() ?: epoch) }, weather.orEmpty(),
        Modifier.stone(turn = 6, back = 0, solid = false), size = RestGrid.TIME_OVER, cut = ClockCut.DESK)
}

/** «Sigue donde estabas» and its plates, a row as every other: its first at the gutter, the rest gliding after the focus. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DeskPlates(plates: List<Title>, focus: DeskFocus, live: LiveNow?, now: Long, home: Int, there: () -> Boolean,
                       onFocused: () -> Unit, onPlate: (Title) -> Unit, onPlateMenu: (Title) -> Unit, modifier: Modifier) {
    Box(modifier.fillMaxWidth()) {
        RowHeading(stringResource(R.string.desk_resume), Modifier.padding(horizontal = Cinema.EDGE.dp).stone(turn = 4, back = 4, solid = false))
        val state = rememberLazyListState()
        HomeReset(home, state)
        val lead = Cinema.EDGE - Cinema.PAD
        val density = LocalDensity.current
        val pivot = remember(density) { RowPivot(with(density) { lead.dp.toPx() }) }
        CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
            LightRow(Modifier.padding(top = (DeskGrid.PLATES_TOP - DeskGrid.HEADING_TOP - Cinema.PAD).dp).fillMaxWidth().height((ResumeGrid.H + 2 * Cinema.PAD).dp)
                .then(focus.plates.row(list = state)), state,
                PaddingValues(start = lead.dp, end = lead.dp), horizontalArrangement = Arrangement.spacedBy((ResumeGrid.GAP - 2 * Cinema.PAD).dp)) {
                itemsIndexed(plates, key = { _, title -> title.id }) { index, title ->
                    DeskPlate(title, live, now, { onPlate(title) }, { onPlateMenu(title) }, Modifier
                        .stone(turn = 4 - minOf(index, 3), back = 4 + minOf(index, 3))
                        .then(givesWay())
                        .then(focus.plates.card(index, plates.size))
                        .focusProperties { canFocus = there() }
                        .nudge(first = index == 0, last = index == plates.lastIndex)) {
                        focus.on(focus.plates)
                        onFocused()
                    }
                }
            }
        }
    }
}

/** What a plate is, by its icon and its word: a series, a film, a service's (its name), music, a channel, a game. */
@Composable
internal fun plateKind(title: Title): Pair<ImageVector, String> {
    val special = title.special
    return when {
        special is LiveMark -> Icons.live to stringResource(R.string.place_live)
        special is ShelfMark && special.row == InicioRows.LISTENING -> MusicIcons.note to stringResource(R.string.place_music)
        special is ShelfMark -> Icons.game to stringResource(R.string.desk_game)
        special is AppCard -> (if (title.kind == Kind.MOVIE) Icons.film else Icons.tv) to special.serviceName
        title.kind == Kind.MOVIE -> Icons.film to stringResource(R.string.genre_film)
        else -> Icons.tv to stringResource(R.string.genre_series)
    }
}

@Composable
private fun DeskPlate(title: Title, live: LiveNow?, now: Long, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier,
                      onFocused: () -> Unit) {
    val (icon, kind) = plateKind(title)
    val special = title.special
    val held: (Boolean) -> Unit = { if (it) onFocused() }
    val channel = (special as? LiveMark)?.let { live?.channel(it.channel) }
    if (channel != null && live != null) {
        val on = Schedule.now(live.guide[channel.key], now)
        ResumePlate(icon, kind, on?.title ?: channel.name, on?.let { programme ->
                LineWays(listOf(listOf(channel.name, stringResource(R.string.desk_until, clockOf(programme.stop))), listOf(channel.name, clockOf(programme.stop))))
            }, onClick, modifier,
            progress = on?.let { Schedule.progress(it, now) } ?: 0f, onFocused = held) { PlateChannelArt(channel, on, live.apps) }
        return
    }
    val music = special is ShelfMark && special.row == InicioRows.LISTENING
    val line = if (special is ShelfMark) (special.savedAt?.let { savedWords(it) } ?: special.subtitle)?.let { LineWays(listOf(listOf(it))) }
        else plateLine(title)
    ResumePlate(icon, kind, title.name, line, onClick, modifier, progress = title.progress?.takeIf { Marked.played(title.id) == null } ?: 0f,
        square = music, onLongClick = onLongClick, onFocused = held) {
        ShelfPicture(title.art, if (music) ResumeGrid.COVER_W else Server.LANDSCAPE_W, if (music) ResumeGrid.COVER_W else Server.LANDSCAPE_H,
            Modifier.matchParentSize(), if (special is ShelfMark) plainCoverOf(title) else coverOf(title))
    }
}

/** What is on a channel, its picture alone (the plate's line names the channel); the channel itself where it has none. */
@Composable
private fun BoxScope.PlateChannelArt(channel: Channel, on: Programme?, apps: LiveApps) {
    val art = on?.art
    if (art != null) ShelfPicture(artAt(art, Server.LANDSCAPE_W, Server.LANDSCAPE_H), Server.LANDSCAPE_W, Server.LANDSCAPE_H, Modifier.matchParentSize())
    else ChannelFace(channel, apps, ResumeGrid.STILL_W, ResumeGrid.ART_H, PLATE_ART_RADIUS.dp, Modifier.matchParentSize())
}

/** Where the household is in a title: «T1 · E4 · 23 min», «Siguiente · T3 · E1», «Quedan 48 min». */
@Composable
private fun plateLine(title: Title): LineWays? {
    val season = title.season
    val episode = title.episode
    val minutes = title.remainingMinutes?.takeIf { Marked.played(title.id) == null }?.let { spokenMinutes(it) }
    if (season == null || episode == null || title.nextUp || minutes == null) return continueLine(title)?.let { LineWays(listOf(listOf(it))) }
    return LineWays(listOf(listOf(stringResource(R.string.season_episode, season, episode), minutes)))
}

/** When a game was left: «Guardada ayer», «Guardada el martes»; none long after. */
@Composable
internal fun savedWords(at: Long): String? {
    val day = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate()
    return when (ChronoUnit.DAYS.between(day, LocalDate.now())) {
        0L -> stringResource(R.string.desk_saved_today)
        1L -> stringResource(R.string.desk_saved_yesterday)
        in 2L..6L -> stringResource(R.string.desk_saved_weekday,
            day.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, LocalConfiguration.current.locales[0]))
        else -> null
    }
}

/** A cell of the dock. */
@Composable
private fun DeskCell(item: DockItem, onClick: () -> Unit, onLongClick: (() -> Unit)?, lifted: Boolean, modifier: Modifier) = when (item) {
    is DockItem.Go -> {
        DockCell(stringResource(item.place.label), onClick, modifier, item.place.icon, onLongClick = onLongClick, lifted = lifted)
    }
    is DockItem.App -> {
        val context = LocalContext.current
        DockCell(item.app.label, onClick, modifier, onLongClick = onLongClick, onFocused = { if (it) AppCatalog.near(context, item.app.packageName) },
            lifted = lifted, app = item.app.packageName) { DockAppArt(item.app) }
    }
    DockItem.AllApps -> DockCell(stringResource(R.string.all_apps_title), onClick, modifier, Icons.grid)
    DockItem.Gap -> Unit
}
