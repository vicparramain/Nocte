package com.nocte.tv.ui

import com.nocte.tv.ui.look.WIDGET_RADIUS
import com.nocte.tv.ui.look.stone
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.music.MusicHub
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.ui.look.EdgeBump
import com.nocte.tv.ui.look.WidgetCard
import com.nocte.tv.ui.look.WidgetCellMark
import com.nocte.tv.ui.look.WidgetGrid
import java.time.LocalDateTime

/*
 * The widgets on the desktop, at the clock's right (the household's sketch of 30 December 2026): six columns of four cells, each
 * widget one thing to focus, as wide and as high as they make it. OK opens its mini app (MiniApp.kt), OK held its menu: Cambiar,
 * Mover, Tamaño, Añadir widget and Quitar, where it stands, no page apart. The music's has its controls too, which the arrows go on to
 * (SongKeys.kt). What each shows is WidgetFaces.kt's, where they stand WidgetLayout.kt's.
 */

/** A widget in the hand: carried (Mover), or [stretching] (Tamaño). The desktop as it was taken up, and as it stands now. */
internal class Carrying(val kind: WidgetKind, val base: List<WidgetSpot>, val now: List<WidgetSpot>, val stretching: Boolean = false) {
    /** One step [way]; null where it goes no further. */
    fun step(way: Way): Carrying? = now.firstOrNull { it.kind == kind }
        ?.let { if (stretching) WidgetLayout.stretch(base, it, way) else WidgetLayout.carry(base, it, way) }?.let { Carrying(kind, base, it, stretching) }
}

/**
 * The desktop's [spots], each drawn from [data]. A press goes from one to the next by the grid ([WidgetLayout.next]), never by
 * the pieces' places on the screen; over the upper row [onUp], under the lower one [onDown], and at the sides a bump. While one
 * is in the hand ([DeskFocus.carrying]) the arrows carry it or stretch it, OK leaves it so ([onKeep]) and Back puts it back; the free
 * cells show their outlines. OK on one of the music's controls presses it ([onKey]).
 */
@Composable
internal fun DeskWidgets(spots: List<WidgetSpot>, data: WidgetData, focus: DeskFocus, there: () -> Boolean, at: LocalDateTime?,
                         onFocused: () -> Unit, onOpen: (WidgetKind) -> Unit, onKey: (SongKey) -> Unit, onMenu: (WidgetSpot) -> Unit, onKeep: (List<WidgetSpot>) -> Unit,
                         onUp: () -> Unit, onDown: () -> Unit, modifier: Modifier = Modifier) {
    val carrying = focus.carrying
    val standing = carrying?.now ?: spots
    Box(modifier.size(WidgetGrid.width(WidgetLayout.COLUMNS).dp, WidgetGrid.height(WidgetLayout.ROWS).dp)
        .onPreviewKeyEvent { event -> if (focus.carrying != null || focus.settled) focus.carry(event, onKeep) else focus.walk(event, standing, { songKeys(it, data) }, onUp, onDown) }) {
        if (carrying != null) WidgetLayout.free(standing).forEach { cell -> key(cell) { WidgetCellMark(cell.x, cell.y) } }
        standing.forEachIndexed { index, spot ->
            key(spot.kind) {
                var held by remember { mutableStateOf(false) }
                // El tiempo's sky is there as its card opens
                if (held && spot.kind == WidgetKind.WEATHER) {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    LaunchedEffect(Unit) { if (at == null) paintSkyAhead(context) }
                }
                WidgetCard(spot.x, spot.y, spot.w, spot.h, stringResource(spot.kind.words), {
                    SongKey.on(songKeys(spot, data), focus.key)?.let(onKey) ?: onOpen(spot.kind)
                }, Modifier
                    .stone(turn = 1 + index % 3, back = 2 + index, radius = WIDGET_RADIUS)
                    .then(focus.widgets.card(index, standing.size))
                    .focusProperties { canFocus = there() }
                    .deskFocused(focus, focus.widgets) {
                        focus.line(spot)
                        onFocused()
                    }, lifted = carrying?.kind == spot.kind && !carrying.stretching, stretching = carrying?.kind == spot.kind && carrying.stretching, opens = MiniFeed.cell(spot.kind), onLongClick = {
                        focus.key = null
                        onMenu(spot)
                    }, onFocused = { held = it }) { WidgetFace(spot.kind, spot.size, data, at, focus.key.takeIf { held }) }
            }
        }
    }
}

/** An arrow, Left to Right by the grid; none for another key. */
private fun wayOf(key: Key): Way? = when (key) {
    Key.DirectionLeft -> Way.LEFT
    Key.DirectionRight -> Way.RIGHT
    Key.DirectionUp -> Way.UP
    Key.DirectionDown -> Way.DOWN
    else -> null
}

private fun bump(way: Way) = EdgeBump.bump(when (way) {
    Way.LEFT -> FocusDirection.Left
    Way.RIGHT -> FocusDirection.Right
    Way.UP -> FocusDirection.Up
    Way.DOWN -> FocusDirection.Down
})

/** A key on the widgets: an arrow goes on along the music's controls ([keysOf]), else to the next one that way, or out over them or under them. */
private fun DeskFocus.walk(event: KeyEvent, spots: List<WidgetSpot>, keysOf: (WidgetSpot) -> List<SongKey>, onUp: () -> Unit, onDown: () -> Unit): Boolean {
    val way = wayOf(event.key)?.takeIf { event.type == KeyEventType.KeyDown } ?: return false
    val from = widgets.current.takeIf { it in spots.indices } ?: return false
    val keys = keysOf(spots[from])
    SongKey.step(spots[from].size, keys, SongKey.on(keys, key), way)?.let { step ->
        key = step.key
        return true
    }
    val to = WidgetLayout.next(spots, from, way, column, row)
    when {
        to != null -> {
            key = SongKey.entry(spots[to].size, keysOf(spots[to]), way)
            widgets.moved(to)
            widgets.restore()
        }
        way == Way.UP -> onUp()
        way == Way.DOWN -> onDown()
        else -> bump(way)
    }
    return true
}

/** A key while a widget is in the hand, every one of [MOVE_KEYS] its own, the last one's coming up too. */
private fun DeskFocus.carry(event: KeyEvent, onKeep: (List<WidgetSpot>) -> Unit): Boolean {
    if (event.key !in MOVE_KEYS) return false
    val held = carrying
    if (event.type != KeyEventType.KeyDown) {
        if (held == null) settled = false
        return true
    }
    if (held == null) return true
    val way = wayOf(event.key)
    if (way != null) {
        val next = held.step(way)
        if (next == null) bump(way) else carrying = next
        return true
    }
    if (event.nativeKeyEvent.repeatCount > 0) return true
    settled = true
    carrying = null
    if (event.key != Key.Back && event.key != Key.Escape) onKeep(held.now)
    return true
}

/** The same for a cell of the dock ([DeskFocus.cell]): Left and Right carry it among its own, OK leaves it ([onKeep]), Back puts it back. */
internal fun DeskFocus.carryCell(event: KeyEvent, onKeep: (List<DockItem>) -> Unit): Boolean {
    if (event.key !in MOVE_KEYS) return false
    val held = cell
    if (event.type != KeyEventType.KeyDown) {
        if (held == null) settled = false
        return true
    }
    if (held == null) return true
    val way = wayOf(event.key)
    if (way != null) {
        val next = held.step(way.dx).takeIf { way.dx != 0 }
        if (next == null) bump(way) else {
            cell = next
            dock.moved(next.now.filter { it != DockItem.Gap }.indexOf(next.item))
        }
        return true
    }
    if (event.nativeKeyEvent.repeatCount > 0) return true
    settled = true
    if (event.key != Key.Back && event.key != Key.Escape) onKeep(held.now)
    cell = null
    return true
}

/**
 * OK held on the widget [spot] of [spots]: what sounds' controls where the widget is too small for them ([keys], those it draws),
 * Cambiar (another in its place, while there is one left of those [offered]), Mover, Tamaño (how large it is now:
 * the arrows stretch it, as Mover carries it), Añadir widget (the others make room) and Quitar. [onKeep]: the desktop as
 * the pick leaves it, and the widget the focus goes to.
 */
internal fun CardMenus.widget(context: Context, spot: WidgetSpot, spots: List<WidgetSpot>, keys: List<SongKey>, offered: Set<WidgetKind>, focusBack: () -> Unit,
                              onMove: () -> Unit, onStretch: () -> Unit, onRemove: () -> Unit, onKeep: (List<WidgetSpot>, WidgetKind) -> Unit) {
    val left = WidgetLayout.left(spots, offered)
    val name = context.getString(spot.kind.words)
    val again = { widget(context, spot, spots, keys, offered, focusBack, onMove, onStretch, onRemove, onKeep) }
    val moves = spots.size > 1 || spot.size.cells < WidgetLayout.COLUMNS * WidgetLayout.ROWS
    val song = spot.kind == WidgetKind.MUSIC && songSounds() && keys.isEmpty()
    val tracks = MusicHub.station == null && MusicHub.episode == null
    val items = CardChoices.widget(left.isNotEmpty(), moves, song, tracks).map { choice ->
        when (choice) {
            Choice.WIDGET_PAUSE -> MenuItem(choice, context.getString(SongKey.PLAY.words), icon = SongKey.PLAY.icon) { MusicHub.toggle() }
            Choice.WIDGET_PREVIOUS -> MenuItem(choice, context.getString(R.string.music_previous)) { MusicHub.previous() }
            Choice.WIDGET_NEXT -> MenuItem(choice, context.getString(R.string.music_next)) { MusicHub.next() }
            Choice.WIDGET_STOP -> MenuItem(choice, context.getString(R.string.music_stop)) { MusicHub.stop() }
            Choice.WIDGET_CHANGE -> MenuItem(choice, context.getString(R.string.widget_change)) {
                follow {
                    pick(context, name, context.getString(R.string.widget_change), left, focusBack, again) { kind -> onKeep(WidgetLayout.change(spots, spot.kind, kind), kind) }
                }
            }
            Choice.WIDGET_MOVE -> MenuItem(choice, context.getString(R.string.apps_move)) { follow(onMove) }
            Choice.WIDGET_SIZE -> MenuItem(choice, context.getString(R.string.widget_size), value = context.getString(R.string.widget_size_cells, spot.w, spot.h)) { follow(onStretch) }
            Choice.WIDGET_ADD -> MenuItem(choice, context.getString(R.string.widget_add)) {
                follow {
                    pick(context, context.getString(R.string.home_desktop), context.getString(R.string.widget_add), left, focusBack, again) { kind ->
                        WidgetLayout.add(spots, kind)?.let { onKeep(it, kind) }
                    }
                }
            }
            else -> MenuItem(choice, context.getString(R.string.widget_remove), act = onRemove)
        }
    }
    Out.i("menu: a widget, ${items.size} lines")
    show(CardMenu(context.getString(R.string.widget), name, items, focusBack))
}

/** The widgets [kinds], one to pick; Back goes [back] to the menu before. */
internal fun CardMenus.pick(context: Context, eyebrow: String, title: String, kinds: List<WidgetKind>, focusBack: () -> Unit,
                            back: (() -> Unit)?, onPick: (WidgetKind) -> Unit) =
    show(CardMenu(eyebrow, title, kinds.map { kind -> MenuItem(Choice.WIDGET_ADD, context.getString(kind.words), icon = kind.icon) { onPick(kind) } },
        focusBack, back = back))
