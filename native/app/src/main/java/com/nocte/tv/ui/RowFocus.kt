package com.nocte.tv.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.Remeasurement
import androidx.compose.ui.layout.RemeasurementModifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.ExperimentalComposeUiApi
import com.nocte.tv.ui.look.EdgeBump
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.asksWhile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Where a row of cards keeps its focus: the household's rule (29 November 2026, again on 13 December): a row starts at
 * its first title, and goes back to it when the focus leaves it by a key (Up or Down to another row, the dock, the
 * hero), scrolling back to its start; only the focus taken from it by what opens over it (a title's page, a card's menu)
 * leaves it where it was, so that Back from that page lands on the exact title ([restore]). Its "first title" is the one
 * it starts at ([home]): a series' next episode, the season shown.
 *
 * The row is a focus group whose entry goes on to that card (the grid's letters do the same, Rejilla); inside the row
 * every card takes the focus.
 *
 * Until 9 December 2026 only that card could take the focus while the row had none (canFocus, read from a flag the row
 * set as the focus came in), and the first Right after coming into a row went nowhere, on Inicio and in Música alike
 * (the TV: Down onto Seguir viendo, Right, and the focus stayed on its first card; the second Right moved). The cards'
 * focus properties had been read while the row had no focus.
 *
 * Compose's focusRestorer told a lazy row's cards apart by their place in the composition: Back from a series' page gave
 * Inicio's focus to Películas nuevas, the row above the one the page was opened from (the TV, 8 December 2026). Each card
 * has a requester of its own: one requester on every card is asked of each of them in turn (FocusRequester.requestFocus
 * goes on after the first that takes it), and as the first made the row's cards focusable, the focus ran along to the
 * last card composed.
 *
 * The cards read [current] only as the focus asks, so a move along the row recomposes no card.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Stable
class RowFocus(private val home: Int = 0) {
    /** The card the focus is on, or the row was left on by what opened over it; else the row's start. */
    var current by mutableIntStateOf(home)
        private set
    private val requesters = HashMap<Int, FocusRequester>()
    /** The row's cards as last composed: a reload with fewer leaves [current] past its end. */
    private var count = 0
    /** The row's list and a scope to move it, as last composed ([row]), and where the list stood as it came. */
    private var list: LazyListState? = null
    private var scope: CoroutineScope? = null
    private var restIndex = 0
    private var restOffset = 0
    private var known = false
    /** Its list laid out at once, as a focus coming in needs it ([land]). */
    private var layout: Remeasurement? = null
    /** Where the row and its cards stand, for the focus's search up and down ([across]). */
    private var place: LayoutCoordinates? = null
    private val places = HashMap<Int, LayoutCoordinates>()
    /** Its glide back to its start, stopped as the focus comes in again. */
    private var returning: Job? = null

    companion object {
        /** How long a row with the focus on its first card may stand elsewhere before it is put there: a few frames. */
        private const val ASTRAY_MS = 80L

        /** Each card the focus lands on, with its row: the PC's walk (shots/FocusWalk.kt); none in the app. */
        internal var watch: ((RowFocus, Int) -> Unit)? = null
    }

    /** The focus is in the row. */
    private var inside by mutableStateOf(false)

    /** The focus is on one of its cards. */
    val holds: Boolean get() = inside

    /** How far the card with the focus stands from [at], in root pixels across; null where it is not placed. */
    fun off(at: Float): Float? = places[current]?.takeIf { it.isAttached }?.let { it.positionInRoot().x - at }

    /** The row is at its end, where its last cards stay in their places and the focus goes to them. */
    val atEnd: Boolean get() = list?.canScrollForward == false

    /** Where the row stands down the screen, and how far its cards are from its start, in pixels: the PC's walk (shots/FocusWalk.kt). */
    internal fun stands(): Pair<Int, Int>? {
        val row = place?.takeIf { it.isAttached } ?: return null
        val state = list ?: return null
        val first = state.layoutInfo.visibleItemsInfo.firstOrNull() ?: return null
        return row.positionInRoot().y.toInt() to if (first.index == restIndex) first.offset + restOffset else -first.index * 1000
    }

    /** The card with the focus put on the row's line at once: it had come to rest elsewhere. */
    suspend fun settle() {
        list?.scrollToItem(current)
    }

    /** Whether the row stands at its start (Back on a page of rows: from there it goes out). */
    val atHome: Boolean get() = current == home

    /**
     * On the row (its LazyRow or Row), with its [list] where it has one: the focus coming in from elsewhere (a key from
     * the row above or below, the hero, the dock) goes on to [current]; where that card is not composed (the row still
     * gliding back to its start), the row is put there first and the focus follows, never on whichever card lay nearest.
     * A key taking the focus out of the row sends it back to its start, and there it stays while the focus is elsewhere,
     * whatever moves it (the household, 30 December 2026: «hace un recorrido extraño con el foco perdido», on many rows):
     * a card come before its first one, which a lazy row keeps out of sight at its left as it holds on to the card it knew;
     * or its page letting go of it halfway back to its start, whose place it then came back with as if it were the start.
     */
    @Composable
    fun row(modifier: Modifier = Modifier, list: LazyListState? = null): Modifier {
        val scope = rememberCoroutineScope()
        // Its start is where the first list it ever had stood: a later one (the row composed again) may come halfway along
        if (!known && list != null) {
            known = true
            restIndex = list.firstVisibleItemIndex
            restOffset = list.firstVisibleItemScrollOffset
        }
        this.list = list
        this.scope = scope
        if (list != null) LaunchedEffect(list) {
            snapshotFlow { (!list.isScrollInProgress && atHome && !resting(list)) to inside }.collectLatest { (astray, held) ->
                if (!astray) return@collectLatest
                // With the focus on its first card a glide back to it is about to begin; where none does, it goes at once
                if (held) delay(ASTRAY_MS)
                list.scrollToItem(restIndex, restOffset)
            }
        }
        return modifier
            .then(if (list != null) LaidOut { layout = it } else Modifier)
            .onPlaced { place = it }
            .onFocusChanged { inside = it.hasFocus }
            .focusProperties {
                onEnter = {
                    returning?.cancel()
                    // A key into the row lands on its start, wherever the row was left
                    if (requestedFocusDirection == FocusDirection.Up || requestedFocusDirection == FocusDirection.Down) current = home
                    // Still gliding back to its start: there at once, or the ring would set off from past the screen's edge
                    if (atHome && this@RowFocus.list?.let { !resting(it) } == true) land() else if (!restore()) land()
                }
                onExit = {
                    val key = requestedFocusDirection
                    if (key == FocusDirection.Up || key == FocusDirection.Down || key == FocusDirection.Left ||
                        key == FocusDirection.Right) backToStart()
                }
            }
            .focusGroup()
    }

    /** On card [index] of [count], before the card's own focus target. */
    fun card(index: Int, count: Int): Modifier {
        this.count = count
        return Modifier
            .focusRequester(requesters.getOrPut(index) { FocusRequester() })
            .onPlaced { places[index] = it }
            .asksWhile { index == current }
            .focusProperties { if (EdgeBump.vertical) across(index)?.let { focusRect = it } }
            .onFocusChanged {
                if (it.isFocused) {
                    current = index
                    watch?.invoke(this, index)
                }
            }
    }

    /**
     * What Up and Down search from and to: card [index] as wide as its whole row, so the next row is always the next one down
     * the page, whichever card the focus is on. By the card's own box, Down from a row's third card went past a row of one or
     * two, with nothing under it, to the row after (the household, 30 December 2026: Mi lista). In the card's own pixels.
     */
    private fun across(index: Int): Rect? {
        val row = place?.takeIf { it.isAttached } ?: return null
        val card = places[index]?.takeIf { it.isAttached } ?: return null
        val left = card.localPositionOf(row).x
        return Rect(minOf(left, 0f), 0f, maxOf(left + row.size.width, card.size.width.toFloat()), card.size.height.toFloat())
    }

    /** The middle of the card the focus is on, across the screen: what stands over it or under it. Null where it is not placed. */
    fun middle(): Float? = places[current]?.takeIf { it.isAttached }?.let { it.positionInRoot().x + it.size.width / 2f }

    /**
     * The card at [index] now holds the one the row was left on: Inicio's apps, a tile moved along the row with the focus
     * on show elsewhere (Mover), give it back to the tile where it went.
     */
    fun moved(index: Int) {
        current = index
    }

    /** The focus back on the card the row was left on; false when that card is not there. */
    fun restore(): Boolean = runCatching {
        requesters[current.coerceIn(0, maxOf(count - 1, 0))]?.requestFocus() == true
    }.getOrDefault(false)

    /**
     * The focus to the row's start (Back on a page of rows, [backOnRows]), the row there at once where it stood elsewhere;
     * false when the row has neither the card nor its list.
     */
    fun home(): Boolean {
        returning?.cancel()
        current = home
        val state = list
        return if (state != null && !resting(state)) land() else restore()
    }

    /**
     * The focus to [current], out of sight or still on its way: the row put there and laid out in this very call, then the
     * focus. Never a frame later: until 30 December 2026 it waited for one, and a key pressed meanwhile (the household:
     * «navegar rápido por las filas de inicio descoloca el foco») set off from the row before, and the focus come late took
     * it back from wherever that key had gone. False without a list.
     */
    private fun land(): Boolean {
        val state = list ?: return false
        if (current == home) state.requestScrollToItem(restIndex, restOffset) else state.requestScrollToItem(current)
        runCatching { layout?.forceRemeasure() }
        return restore()
    }

    /**
     * The row back at its start, its list where it stood as it came: the focus left it by a key (or by a page that takes the
     * key itself and asks the next row for the focus: Inicio's).
     */
    fun backToStart() {
        current = home
        val state = list ?: return
        returning?.cancel()
        returning = scope?.launch { toRest(state) }
    }

    /**
     * Up or Down on a page that knows its rows' order: the focus to [next]'s start, this row back at its own. By their order,
     * never by where they stand: a page whose rows go up under its tabs has the tabs nearer than the row above, gone past
     * its top, and Up went to them from any row (Música's Sonando ahora, over the middle of the row: the household, 31
     * December 2026: «al pulsar arriba, en lugar de navegar por las filas, va a sonando ahora»).
     */
    fun goTo(next: RowFocus): Boolean = next.home().also { if (it) backToStart() }

    private fun resting(state: LazyListState): Boolean =
        state.firstVisibleItemIndex == restIndex && state.firstVisibleItemScrollOffset == restOffset

    private suspend fun toRest(state: LazyListState) {
        if (resting(state)) return
        if (Motion.less) state.scrollToItem(restIndex, restOffset) else state.animateScrollToItem(restIndex, restOffset)
    }
}

/**
 * Back on a page of rows, the same on every one (look.md, rule 8; the household's rule): from anywhere in its rows to
 * the first title of its first row ([toStart], which also brings the page back to its top), and from there ([atStart])
 * out of the page.
 */
inline fun backOnRows(atStart: Boolean, toStart: () -> Boolean, out: () -> Unit) {
    if (atStart || !toStart()) out()
}

/** A lazy row's own layout, handed to [ready] as it is there: what lays it out again within a call (RowFocus.land). */
internal class LaidOut(private val ready: (Remeasurement) -> Unit) : RemeasurementModifier {
    override fun onRemeasurementAvailable(remeasurement: Remeasurement) = ready(remeasurement)
}
