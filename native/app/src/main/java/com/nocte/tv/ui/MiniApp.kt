package com.nocte.tv.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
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
import androidx.compose.ui.unit.dp
import coil3.compose.LocalPlatformContext
import com.nocte.tv.jellyfin.Coming
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.live.Channel
import com.nocte.tv.live.Programme
import com.nocte.tv.ui.look.ActionRow
import com.nocte.tv.ui.look.ButtonGroup
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.EdgeBump
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.GroupButton
import com.nocte.tv.ui.look.LineWays
import com.nocte.tv.ui.look.CardWay
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.DeskGrid
import com.nocte.tv.ui.look.MiniCard
import com.nocte.tv.ui.look.MiniGrid
import com.nocte.tv.ui.look.MiniStage
import com.nocte.tv.ui.look.MiniStageFoot
import com.nocte.tv.ui.look.NothingState
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.PageLoading
import com.nocte.tv.ui.look.ResumeGrid
import com.nocte.tv.ui.look.ResumePlate
import com.nocte.tv.ui.look.SelectChip
import com.nocte.tv.ui.look.SpotlightChange
import com.nocte.tv.ui.look.StateAction
import com.nocte.tv.ui.look.WidgetGrid
import com.nocte.tv.ui.look.fadingEdges
import com.nocte.tv.ui.look.rememberListPivot
import java.util.UUID
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.flow.collectLatest

/*
 * A widget's mini app (the household, 31 December 2026: «elevarlos a mini apps»): what OK on it stretches into, a card over the
 * desktop (MiniCard). This is the one all of them are but El tiempo, whose own is MiniTiempo.kt: its name, its tabs, its things at the
 * right and the one the focus is on, whole, at the left. What each holds is MiniContents.kt's.
 */

/**
 * What the mini apps read of the desktop's, live, and what they ask of it: the same data its widgets are drawn from
 * ([WidgetData]), the rest of the rows' that a widget has no room for, and what a press does there.
 */
@Stable
internal class MiniFeed {
    var read by mutableStateOf({ WidgetData(ready = false) })
    val data: WidgetData get() = read()
    /** The guide's time. */
    var now by mutableLongStateOf(0L)
    /** The rows' titles, and what is known to come of each: Esta noche's days are made of them as it opens ([agenda]). */
    var cards by mutableStateOf({ emptyList<Title>() })
    var coming by mutableStateOf<Map<UUID, Coming>>(emptyMap())
    /** Seguir jugando's and Seguir escuchando's, all of them. */
    var games by mutableStateOf({ emptyList<Title>() })
    var listening by mutableStateOf({ emptyList<Title>() })
    /** The widgets on the desktop now, where a mini app comes out of and goes back into ([at]). */
    var spots by mutableStateOf(emptyList<WidgetSpot>())
    var acts by mutableStateOf(MiniActs())

    /** How the widget [kind]'s card goes out of it and back into it. */
    fun way(kind: WidgetKind) = CardWay(cell = cell(kind)) { at(kind) }

    /** Where the widget [kind] stands on the desktop, in board pixels; null where it is not there. */
    fun at(kind: WidgetKind): Rect? = spots.firstOrNull { it.kind == kind }?.let { spot ->
        val left = (DeskGrid.WIDGETS_LEFT + WidgetGrid.left(spot.x)).toFloat()
        val top = (DeskGrid.WIDGETS_TOP + WidgetGrid.top(spot.y)).toFloat()
        Rect(left, top, left + WidgetGrid.width(spot.w), top + WidgetGrid.height(spot.h))
    }

    companion object {
        /** The widget [kind]'s name among what something opens out of ([com.nocte.tv.ui.look.CardWay]). */
        fun cell(kind: WidgetKind) = "widget/" + kind.name
    }
}

/**
 * What a press asks of Nocte: what a card of Inicio's does with OK ([open]) and with OK held ([menu], of its row), one of the places, the
 * guide on a channel (by its key), being told when a programme starts or no longer, ¿Qué vemos? by voice or with words already said, one of
 * the music's controls ([song]) and Sonando ahora whole ([playing]).
 */
internal class MiniActs(
    val open: (Title) -> Unit = {}, val menu: (Title, row: String, focusBack: () -> Unit) -> Unit = { _, _, _ -> }, val place: (Place) -> Unit = {},
    val guide: (String?) -> Unit = {}, val remind: (Channel, Programme) -> Unit = { _, _ -> }, val voice: () -> Unit = {}, val ask: (String) -> Unit = {},
    val song: (SongKey) -> Unit = {}, val playing: () -> Unit = {},
)

/** Where a widget's OK and its mini app lead over Inicio, MainActivity's: the mini app of a kind ([show]), Buscar listening ([voice]) or with words already said ([ask]), the guide. */
internal class MiniWays(val show: (WidgetKind, MiniFeed) -> Unit = { _, _ -> }, val voice: () -> Unit = {}, val ask: (String) -> Unit = {}, val guide: (String?) -> Unit = {})

/**
 * One thing of a mini app: as its plate says it (what it is, by its icon and its word: [label]; its [name], a [line], how far along it is)
 * and as the stage does ([spot], its [logo] asked for ahead), its picture drawn by [art] at whatever size, a cover where it is [square].
 * [open] is OK, [menu] OK held.
 */
internal class MiniItem(
    val key: Any, val name: String, val open: () -> Unit, val label: @Composable () -> Pair<ImageVector, String>, val line: @Composable () -> LineWays?,
    val spot: @Composable () -> SpotText, val logo: String? = null, val progress: Float = 0f, val square: Boolean = false,
    val menu: ((focusBack: () -> Unit) -> Unit)? = null, val seen: Boolean = false, val art: @Composable BoxScope.(w: Int, h: Int) -> Unit,
) {
    /** The same by another [key]: a series with an episode on two days. */
    fun keyed(key: Any) = MiniItem(key, name, open, label, line, spot, logo, progress, square, menu, seen, art)
}

/** Some of a mini app's things, by a name. */
internal class MiniTab(val label: String, val items: List<MiniItem>)

/**
 * What else may be done there, after its tabs: another part of Nocte whole ([act]), or one of the things on show, whichever ([picks]). [id]
 * tells it from the others as they come and go.
 */
internal class MiniAction(val label: String, val icon: ImageVector, val picks: Boolean = false, val id: Any = label, val act: () -> Unit = {})

/**
 * What a mini app is about before anything the focus is on: Música's player (the household, 31 December 2026: «dentro, también quiero
 * controles»). [item] stands at the left whatever the focus is on, its [keys] in it, at its foot, where the focus is as the mini app opens,
 * on [first] (its id); [line], over them. One key alone (Reproducir, with nothing sounding) is what the deck is for: white, with its word,
 * as on any page ([ActionRow]); more are one strip ([ButtonGroup]).
 */
internal class MiniDeck(val item: MiniItem, val keys: List<MiniAction>, val first: Any, val line: (@Composable () -> Unit)? = null)

/** A mini app with nothing to show: a sentence, a quieter one, and what puts it right. */
internal class MiniNothing(val icon: ImageVector, val title: String, val line: String, val action: StateAction? = null)

/**
 * A mini app: its [title] and its quiet [note], its [tabs] (shown where there are more than one) and its [actions], the plates of
 * the tab on show in two columns, and the one the focus is on whole at the left, or its [deck] there. Its focus opens on the first plate, or
 * in the deck; Up from the first row goes to the tabs, Left from the first column to the deck. [ready]: its things have been read;
 * [under]: something of its own is over it and has the focus, which comes back as that goes.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MiniApp(title: String, note: String?, tabs: List<MiniTab>, actions: List<MiniAction>, ready: Boolean, nothing: MiniNothing, onBack: () -> Unit, deck: MiniDeck? = null, under: Boolean = false) {
    val hidden = LocalCovered.current
    val covered = hidden || under
    val menus = LocalCardMenus.current
    val filled = tabs.filter { it.items.isNotEmpty() }
    var tab by remember { mutableStateOf<String?>(null) }
    val shown = filled.firstOrNull { it.label == tab } ?: filled.firstOrNull()
    val chips = remember { RowFocus() }
    val deckKeys = remember { RowFocus() }
    val plates = remember(shown?.label) { RowFocus() }
    val doing = remember { FocusRequester() }
    val root = remember { FocusRequester() }
    /** The focus was last on the tabs and the actions, on the one of this [id][MiniAction.id], or in the deck, on this one; else on the plates. */
    var chip by remember { mutableStateOf<Any?>(null) }
    var held by remember { mutableStateOf(deck?.first) }
    var onRoot by remember { mutableStateOf(false) }
    var inside by remember { mutableStateOf(false) }
    val focused = remember { mutableStateOf<Any?>(null) }
    var told by remember { mutableStateOf<Any?>(null) }
    val withTabs = filled.size > 1
    val chipIds = (if (withTabs) filled.map { it.label } else emptyList()) + actions.map { it.id }
    val deckIds = deck?.keys?.map { it.id }.orEmpty()
    remember { deckKeys.moved(deckIds.indexOf(held).coerceAtLeast(0)) }
    val bare = shown == null && deck == null
    val state = remember(shown?.label) { LazyListState() }
    val context = LocalPlatformContext.current

    /** Which of the first tab's «Elige por mí» picked, until the focus is on it. */
    var picked by remember { mutableIntStateOf(-1) }

    /** «Elige por mí»: any of them all but the one told and what the household has seen; the way to its button crosses the tabs, so none counts. */
    fun pick() {
        val all = filled.firstOrNull() ?: return
        val others = all.items.indices.filter { all.items[it].key != told }.ifEmpty { return }
        tab = all.label
        picked = others.filter { !all.items[it].seen }.ifEmpty { others }.random()
    }
    LaunchedEffect(picked) {
        if (picked < 0) return@LaunchedEffect
        state.scrollToItem(picked / ACROSS)
        repeat(2) { awaitFrame() }
        plates.moved(picked)
        plates.restore()
        picked = -1
    }

    fun back(): Boolean = when {
        bare -> runCatching { doing.requestFocus() }.getOrDefault(false)
        held != null && deck != null -> deckKeys.restore()
        chip != null && chipIds.isNotEmpty() -> chips.restore()
        shown == null -> deckKeys.restore()
        else -> plates.restore()
    }
    // The focus is always on something of its own: on the first plate as they come, back where it was as a page over it closes
    val away = focusAway()
    val menuShown = menus.shown != null
    LaunchedEffect(covered, away, menuShown, bare, ready) {
        if (covered || away || menuShown || inside && !onRoot) return@LaunchedEffect
        repeat(3) {
            awaitFrame()
            if (back()) return@LaunchedEffect
        }
        runCatching { root.requestFocus() }
    }
    // What it holds changed under the focus (a song over, a card taken away): it stays on the same thing, or goes to the nearest there is
    val plateKeys = shown?.items?.map { it.key }.orEmpty()
    LaunchedEffect(chipIds, deckIds, plateKeys) {
        awaitFrame()
        if (covered || away || menuShown || bare) return@LaunchedEffect
        val lost = !inside || onRoot
        if (held != null && deck != null) {
            val at = deckIds.indexOf(held).takeIf { it >= 0 } ?: deckIds.indexOf(deck.first).coerceAtLeast(0)
            if (!lost && at == deckKeys.current) return@LaunchedEffect
            deckKeys.moved(at)
        } else if (chip != null) {
            val at = chipIds.indexOf(chip).coerceAtLeast(0)
            if (!lost && at == chips.current) return@LaunchedEffect
            chips.moved(at)
        } else {
            val at = plateKeys.indexOf(focused.value)
            if (!lost && (at < 0 || at == plates.current)) return@LaunchedEffect
            if (at >= 0) plates.moved(at)
        }
        back()
    }
    LaunchedEffect(Unit) {
        snapshotFlow { focused.value }.collectLatest { key ->
            if (told != null) heroRest()
            told = key
        }
    }
    MiniCard(!hidden, Modifier
        .onFocusChanged {
            onRoot = it.isFocused
            inside = it.hasFocus
        }
        .onPreviewKeyEvent { event ->
            if (event.key != Key.Back || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            onBack()
            true
        }
        .focusRequester(root)
        .focusable()) {
        PageHead(title, Modifier.offset(MiniGrid.STAGE_LEFT.dp, MiniGrid.HEAD_TOP.dp), line = note, placed = false)
        if (bare) {
            PageLoading(!ready)
            if (ready) NothingState(nothing.icon, nothing.title, Modifier.offset(x = MiniGrid.STAGE_LEFT.dp, y = MiniGrid.TOP.dp), line = nothing.line,
                action = nothing.action, button = Modifier.focusRequester(doing))
            return@MiniCard
        }
        val items = shown?.items.orEmpty()
        val stage = deck?.item ?: items.firstOrNull { it.key == told } ?: items.firstOrNull { it.key == focused.value } ?: items.first()
        SpotlightChange(stage, key = { it.key }, logo = { it.logo?.let { logo -> spotLogoRequest(context, logo) } }, Modifier.offset(MiniGrid.STAGE_LEFT.dp, MiniGrid.TOP.dp)) { item ->
            val text = item.spot()
            MiniStage(text.words { spotLogoRequest(context, it) }, progress = item.progress, square = item.square, lead = spotLead(text), more = spotMore(text.copy(progress = null))) {
                item.art(this, MiniGrid.STAGE_W, MiniGrid.STAGE_ART_H)
            }
        }
        if (deck != null) MiniStageFoot {
            deck.line?.invoke()
            val buttons = deck.keys.mapIndexed { index, key -> GroupButton(key.icon, key.label, deckKeys.card(index, deck.keys.size), key = key.id, onClick = key.act) }
            val steps = Modifier.onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> if (deckKeys.current > 0) return@onPreviewKeyEvent false else EdgeBump.bump(FocusDirection.Left)
                    Key.DirectionRight -> if (deckKeys.current < deck.keys.lastIndex) return@onPreviewKeyEvent false else if (!plates.restore()) EdgeBump.bump(FocusDirection.Right)
                    Key.DirectionUp -> if (!chips.restore()) EdgeBump.bump(FocusDirection.Up)
                    Key.DirectionDown -> EdgeBump.bump(FocusDirection.Down)
                    else -> return@onPreviewKeyEvent false
                }
                true
            }
            val landed = { id: Any?, on: Boolean ->
                if (on) {
                    chip = null
                    held = id
                }
            }
            val alone = buttons.singleOrNull()
            if (alone != null) ActionRow(alone, emptyList(), steps, landed)
            else ButtonGroup(buttons, steps) { index, on -> landed(deckIds.getOrNull(index), on) }
        }
        if (chipIds.isNotEmpty()) Row(Modifier.offset(MiniGrid.LEFT.dp, MiniGrid.TABS_TOP.dp)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionDown -> if (!plates.restore()) EdgeBump.bump(FocusDirection.Down)
                    Key.DirectionLeft -> if (deck == null || chips.current > 0 || !deckKeys.restore()) return@onPreviewKeyEvent false
                    Key.DirectionUp -> EdgeBump.bump(FocusDirection.Up)
                    else -> return@onPreviewKeyEvent false
                }
                true
            }, Arrangement.spacedBy(Gaps.PIECES.dp)) {
            if (withTabs) filled.forEachIndexed { index, each ->
                key(each.label) {
                    SelectChip(each.label, on = each === shown, onClick = { tab = each.label }, modifier = chips.card(index, chipIds.size), tab = true, onFocused = {
                        if (it) {
                            held = null
                            chip = each.label
                            tab = each.label
                        }
                    })
                }
            }
            val lead = chipIds.size - actions.size
            actions.forEachIndexed { index, action ->
                key(action.id) {
                    SelectChip(action.label, on = false, onClick = { if (action.picks) pick() else action.act() }, modifier = chips.card(lead + index, chipIds.size), icon = action.icon, onFocused = {
                        if (it) {
                            held = null
                            chip = action.id
                        }
                    })
                }
            }
        }
        val top = if (chipIds.isNotEmpty()) MiniGrid.TOP else MiniGrid.TABS_TOP
        if (shown != null) key(shown.label) {
            CompositionLocalProvider(LocalBringIntoViewSpec provides rememberListPivot((ResumeGrid.H + MiniGrid.GAP).dp, (ResumeGrid.H + MiniGrid.GAP).dp, list = state)) {
                LazyColumn(state = state, modifier = Modifier
                    .offset((MiniGrid.LEFT - Cinema.PAD).dp, (top - LIST_OVER).dp)
                    .size((MiniGrid.W + 2 * Cinema.PAD).dp, (MiniGrid.FOOT - top + LIST_OVER).dp)
                    .fadingEdges(state, LIST_OVER.dp)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        if (event.key == Key.DirectionLeft && deck != null && plates.current % ACROSS == 0) return@onPreviewKeyEvent deckKeys.restore()
                        if (event.key != Key.DirectionUp || plates.current >= ACROSS) return@onPreviewKeyEvent false
                        if (chipIds.isEmpty() || !chips.restore()) EdgeBump.bump(FocusDirection.Up)
                        true
                    },
                    contentPadding = PaddingValues(top = (LIST_OVER - Cinema.PAD).dp, bottom = (MiniGrid.IN - Cinema.PAD).dp),
                    verticalArrangement = Arrangement.spacedBy((MiniGrid.GAP - 2 * Cinema.PAD).dp)) {
                    items((items.size + ACROSS - 1) / ACROSS) { row ->
                        Row(Modifier.height((ResumeGrid.H + 2 * Cinema.PAD).dp), Arrangement.spacedBy((MiniGrid.GAP - 2 * Cinema.PAD).dp)) {
                            for (index in row * ACROSS until minOf(items.size, (row + 1) * ACROSS)) {
                                val item = items[index]
                                val (icon, kind) = item.label()
                                ResumePlate(icon, kind, item.name, item.line(), item.open, plates.card(index, items.size), progress = item.progress,
                                    square = item.square, onLongClick = item.menu?.let { menu -> { menu { plates.restore() } } },
                                    onFocused = {
                                        if (it) {
                                            chip = null
                                            held = null
                                            focused.value = item.key
                                        }
                                    }, w = MiniGrid.PLATE_W) {
                                    item.art(this, if (item.square) ResumeGrid.COVER_W else ResumeGrid.STILL_W, ResumeGrid.ART_H)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val ACROSS = 2
/** How far over its first plates the list reaches, for what fades out under the tabs. */
private const val LIST_OVER = 24
