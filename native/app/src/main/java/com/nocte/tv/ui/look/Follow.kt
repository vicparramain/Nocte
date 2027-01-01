package com.nocte.tv.ui.look

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FloatAnimationSpec
import androidx.compose.animation.core.FloatSpringSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView as askOn
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlin.math.abs

/**
 * How every scrolling container of the app follows the focus (look.md, rule 9's follow; the household, 29 December 2026,
 * of Inicio's rows, the grids and Ajustes: «da saltitos», «va por trozos»): one rule of where the focused piece settles
 * for each kind, rows ([RowPivot]), lists ([ListPivot]) and the grids (Rejilla's landing line); a row of chips keeps
 * [KeepRoom]; and one motion for all of them, [Motion.follow] ([FollowSpring]): a spring without bounce that a press
 * while it moves takes on from where it is, at its speed. A lazy list, row or grid moves by [LazyFollow] ([FollowedBy]),
 * a column or row that scrolls whole by Compose's own bring-into-view, which takes the pivot's motion.
 *
 * Measured on the PC's bench (shots.py --cost --trace, PaneCost's trace), a key every 128 ms: every lazy list, row and
 * grid moved on Compose's own stiff spring whatever its pivot asked (Compose 1.13's lazy layouts keep their own), set off
 * at its fastest at each press and all but stopped before the next (from 14 px a frame to 117 in two frames along Top 10,
 * then 23), and stopped dead at a row's end (73 px a frame, then nothing); Inicio's column and the pages' (Landing), a
 * glide started again at each press, set off at its fastest each time.
 */
class FollowSpring(private val rate: Float) : FloatAnimationSpec {
    private val spring = FloatSpringSpec(dampingRatio = 1f, stiffness = rate * rate, visibilityThreshold = THERE_PX)

    /**
     * The speed it sets off at: the one it had ([velocity]) where it goes towards the new place, never faster than [rate]
     * times the way there (a critically damped spring faster than that overshoots; one bound for a list's end ran into it
     * and stopped dead); from rest where it turns back.
     */
    private fun start(initial: Float, target: Float, velocity: Float): Float {
        val way = target - initial
        if (way * velocity <= 0f) return 0f
        val most = rate * abs(way)
        return velocity.coerceIn(-most, most)
    }

    override fun getValueFromNanos(playTimeNanos: Long, initialValue: Float, targetValue: Float, initialVelocity: Float): Float {
        val value = spring.getValueFromNanos(playTimeNanos, initialValue, targetValue, start(initialValue, targetValue, initialVelocity))
        // Within half a pixel it is there: its last frames, a hundredth of a pixel each, go
        return if (abs(value - targetValue) < THERE_PX) targetValue else value
    }

    override fun getVelocityFromNanos(playTimeNanos: Long, initialValue: Float, targetValue: Float, initialVelocity: Float): Float {
        val setOff = start(initialValue, targetValue, initialVelocity)
        val value = spring.getValueFromNanos(playTimeNanos, initialValue, targetValue, setOff)
        if (abs(value - targetValue) < THERE_PX) return 0f
        return spring.getVelocityFromNanos(playTimeNanos, initialValue, targetValue, setOff)
    }

    override fun getDurationNanos(initialValue: Float, targetValue: Float, initialVelocity: Float): Long =
        spring.getDurationNanos(initialValue, targetValue, start(initialValue, targetValue, initialVelocity))

    /** The same follow [by] times as quick (a list hurrying its focused piece back into sight: [LazyFollow]), or itself. */
    fun quicker(by: Float): FollowSpring = if (by <= 1f) this else FollowSpring(rate * by)

    private companion object {
        /** How near the place a follow is there, in pixels. */
        const val THERE_PX = .5f
    }
}

/**
 * Where a row's focused card settles (Inicio's rows, a title's, someone's, Buscar's, Música's, Juegos', the player's):
 * its start on the row's leading line, [leadPx] in from the row's start (the gutter, the shelves' edge), the cards before
 * it gliding out; near the row's end it rests there and the focus goes on, never pulled past its last card ([ends], the
 * row's: the kit's row, LightRow, gives them).
 */
@OptIn(ExperimentalFoundationApi::class)
class RowPivot(private val leadPx: Float, private val ends: ScrollEnds? = null) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val distance = offset - leadPx
        val ends = ends ?: return distance
        return distance.coerceIn(-ends.fromStart, ends.toEnd)
    }

    /** The same pivot resting at [ends]. */
    fun endingAt(ends: ScrollEnds): RowPivot = RowPivot(leadPx, ends)

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override val scrollAnimationSpec: AnimationSpec<Float>
        get() = Motion.follow()
}

/** [RowPivot] with its leading line [lead] in from the row's start. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberRowPivot(lead: Dp): BringIntoViewSpec {
    val density = LocalDensity.current
    val px = with(density) { lead.toPx() }
    return remember(px) { RowPivot(px) }
}

/**
 * Where a list's focused row settles (Ajustes' sections and options, the player's panels, Panel rápido, the channels,
 * Música's lists, Todas las apps): the focus goes down to the list's pivot, [PIVOT] of the way down, and from there the
 * list glides under it, a row a press, its headings riding along; near either end the list rests at that end and the focus
 * goes on, so nothing is left empty past the last row nor before the first ([ends], the list's: a lazy list's are known
 * once its first or last row is in sight). A row the pivot would cut shows whole with [before] over it and [after] under
 * it, its top first where it is taller than the list. While it is [still] (a page on its way in, which comes with its list
 * already standing at its row) the place is taken at once, never glided to.
 */
@OptIn(ExperimentalFoundationApi::class)
class ListPivot(private val before: Float, private val after: Float = before, private val ends: ScrollEnds? = null,
                private val still: () -> Boolean = { false }) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        var distance = offset - containerSize * PIVOT
        // Whole, with its room: its foot first, then its top, which wins where the row is taller than the list
        distance = maxOf(distance, offset + size + after - containerSize)
        distance = minOf(distance, offset - before)
        val ends = ends ?: return distance
        return distance.coerceIn(-ends.fromStart, ends.toEnd)
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override val scrollAnimationSpec: AnimationSpec<Float>
        get() = if (still()) snap() else Motion.follow()

    companion object {
        /** How far down a list its focused row settles: a third, Compose's own TV pivot's (.3). */
        const val PIVOT = 1f / 3f
    }
}

/** [ListPivot] with [before] and [after] in the board's pixels, resting at [ends]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberListPivot(before: Dp, after: Dp = before, ends: ScrollEnds? = null): BringIntoViewSpec {
    val density = LocalDensity.current
    val over = with(density) { before.toPx() }
    val under = with(density) { after.toPx() }
    return remember(over, under, ends) { ListPivot(over, under, ends) }
}

/** [rememberListPivot] resting at [scroll]'s ends, taking its place at once while it is [still]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberListPivot(before: Dp, after: Dp = before, scroll: ScrollState, still: () -> Boolean = { false }): BringIntoViewSpec {
    val density = LocalDensity.current
    val over = with(density) { before.toPx() }
    val under = with(density) { after.toPx() }
    return remember(over, under, scroll) { ListPivot(over, under, scroll.ends(), still) }
}

/** [rememberListPivot] resting at [list]'s ends, the lazy list moving on the follow ([FollowedBy]). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberListPivot(before: Dp, after: Dp = before, list: LazyListState): BringIntoViewSpec {
    val pivot = rememberListPivot(before, after, remember(list) { list.ends() })
    val follow = rememberLazyFollow(list)
    return remember(pivot, follow) { FollowedBy(pivot, follow) }
}

/**
 * How a lazy list, row or grid follows the focus: Compose's lazy layouts take a pivot's place for the focused item but
 * never its motion (Compose 1.13 wraps their BringIntoViewSpec for sticky headers, and the wrap keeps Compose's own stiff
 * spring: «animation spec customization is no longer supported»). So the pivot asks Compose for no scroll ([FollowedBy])
 * and hands its distance here, which glides the list there on the app's follow ([Motion.follow]) from where it is, at its
 * speed; a press while it moves retargets it, the speed kept. At an end it stops, the pivots resting there before it.
 *
 * The focused piece is never left wholly out of sight: a key held towards a row's start (its leading line only the
 * gutter in from the screen's edge) would leave the focus off the screen behind the glide, so once all of it would be
 * out of sight the follow hurries, as much quicker as the piece is further, and eases back as it comes in, never jumping
 * (the bench's walks: at 16 and 20 keys a second a row's card left out of sight a frame at a press, not for good; at 8,
 * the pace of quick presses, it never comes to it, so no press sets off as a kick).
 */
class LazyFollow(private val state: ScrollableState, private val scope: CoroutineScope) {
    /** How far the list still has to go, px, by the last measure; and its speed, px a second. */
    private var remaining = 0f
    private var speed = 0f
    /** How far behind its place the focused piece may run, either way, before the follow hurries ([go]). */
    private var back = Float.POSITIVE_INFINITY
    private var on = Float.POSITIVE_INFINITY
    private var job: Job? = null

    /**
     * The list [distance] px on from where it is now (a pivot's, for the focused item), the piece in sight while the list
     * has no more than [back] px to go back or [on] px on.
     */
    fun go(distance: Float, back: Float = Float.POSITIVE_INFINITY, on: Float = Float.POSITIVE_INFINITY) {
        remaining = distance
        this.back = back
        this.on = on
        if (job?.isActive == true || abs(distance) < THERE_PX) return
        job = scope.launch { glide() }
    }

    private suspend fun glide() = Glides.during {
        try {
            state.scroll {
                var last = -1L
                while (abs(remaining) >= THERE_PX) {
                    val now = withFrameNanos { it }
                    // The first frame moves at once, as a frame's worth
                    val time = if (last < 0) FRAME_NS else now - last
                    last = now
                    val from = remaining
                    // Out of sight, quicker by as much as the piece is further (FollowSpring keeps it from overshooting)
                    val sight = if (from < 0f) back else on
                    val spec = (Motion.follow() as? FollowSpring)?.quicker(if (sight > 0f) abs(from) / sight else 1f)
                    val next = spec?.getValueFromNanos(time, from, 0f, speed) ?: 0f
                    speed = spec?.getVelocityFromNanos(time, from, 0f, speed) ?: 0f
                    val step = from - next
                    remaining = next
                    // An end takes less than asked: the list stops there
                    if (abs(scrollBy(step) - step) > THERE_PX) break
                }
            }
        } finally {
            remaining = 0f
            speed = 0f
        }
    }

    private companion object {
        const val THERE_PX = .5f
        const val FRAME_NS = 16_666_667L
    }
}

/**
 * Whether a list, row or grid glides now ([LazyFollow]'s, Inicio's column): a page's hero, which tells the card the
 * focus rests on with its words and its backdrop (a picture the size of the screen, fading in), tells it once the glide
 * has settled, never over a moving row; so a walk of quick presses swaps it at none of them (as Netflix's rows).
 */
object Glides {
    private val running = mutableIntStateOf(0)

    /** [block], a glide: counted while it runs, however it ends. */
    suspend fun <T> during(block: suspend () -> T): T {
        running.intValue++
        try {
            return block()
        } finally {
            running.intValue--
        }
    }

    /** Until no glide runs, [MOST_MS] at most (a glide that never ends never holds the hero for good). */
    suspend fun settled() {
        if (running.intValue == 0) return
        kotlinx.coroutines.withTimeoutOrNull(MOST_MS) { snapshotFlow { running.intValue }.first { it == 0 } }
    }

    private const val MOST_MS = 700L
}

/** A [LazyFollow] for [state], its glides in this composition's scope. */
@Composable
fun rememberLazyFollow(state: ScrollableState): LazyFollow {
    val scope = rememberCoroutineScope()
    return remember(state) { LazyFollow(state, scope) }
}

/**
 * [pivot]'s place for a lazy list's focused item, reached by [follow]: Compose is asked for no scroll of its own. Given to
 * its own list alone: a list inside it would hand its moves to this one.
 */
@OptIn(ExperimentalFoundationApi::class)
class FollowedBy(val pivot: BringIntoViewSpec, private val follow: LazyFollow) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val distance = pivot.calculateScrollDistance(offset, size, containerSize)
        // Where the item rests, and how far either way it may be from there with some of it still in sight
        val place = offset - distance
        follow.go(distance, back = place + size * SIGHT, on = containerSize - place - size * SIGHT)
        return 0f
    }

    private companion object {
        /** How much of the focused item may be out of sight as the list follows it: all but its last pixel. */
        const val SIGHT = 1f
    }
}

/**
 * A row's ends, for [RowPivot]: exact once its first card (its last) is in sight, and before that reckoned from the cards
 * in sight, a row's cards being of one size, so a held key's glide knows the row's end before the end is in sight and
 * slows into it.
 */
fun LazyListState.rowEnds(): ScrollEnds = object : ScrollEnds {
    override val fromStart: Float
        get() {
            val info = layoutInfo
            val first = info.visibleItemsInfo.firstOrNull() ?: return Float.POSITIVE_INFINITY
            return (first.index * pitch(info) - first.offset).coerceAtLeast(0f)
        }
    override val toEnd: Float
        get() {
            val info = layoutInfo
            val last = info.visibleItemsInfo.lastOrNull() ?: return Float.POSITIVE_INFINITY
            val beyond = info.totalItemsCount - 1 - last.index
            // The items' offsets start after the content's padding before them; the viewport ends the layout's size from there
            val end = last.offset + last.size + info.afterContentPadding - info.viewportEndOffset
            return (end + beyond * pitch(info)).coerceAtLeast(0f)
        }
}

/** A card and the gap after it, along a row: the cards in sight's mean. */
private fun pitch(info: LazyListLayoutInfo): Float {
    val items = info.visibleItemsInfo
    if (items.isEmpty()) return 0f
    return items.sumOf { it.size }.toFloat() / items.size + info.mainAxisItemSpacing
}

/**
 * On a page's rows, one under another: a held Up or Down come before the column is nearly where the last one sent it ([behind],
 * how far it still has to go, in the board's pixels) waits, so the rows go by in one even glide with the focus in sight. The
 * remote repeats twenty times a second, faster than any glide: the rows jumped, the focus out of sight under the screen (the
 * household, 31 December 2026: «si bajo y subo dejando los botones pulsados es aún más evidente»). A press of its own never waits.
 */
fun Modifier.heldWaits(behind: () -> Float): Modifier = onPreviewKeyEvent { event ->
    event.type == KeyEventType.KeyDown && (event.key == Key.DirectionUp || event.key == Key.DirectionDown) &&
        event.nativeKeyEvent.repeatCount > 0 && !Motion.less && abs(behind()) > HELD_NEAR
}

/** How near its line the focused row is before a held Up or Down goes on to the next: ten rows a second. */
private const val HELD_NEAR = 160f

/**
 * A row's card asks for its place only while it is the one with the focus ([mine]). Compose's search for a row still out of
 * sight tries the row's last card on its way to the first, and that card's asking, come a frame late, set the row gliding
 * towards it with the focus on the first (the household, 30 and 31 December 2026, of Mi lista above all: «como que las filas
 * se mueven de su inicio»; the PC's walk with the keys held, shots/FocusWalk.kt, up to four cards away).
 */
fun Modifier.asksWhile(mine: () -> Boolean): Modifier = this then AsksWhile(mine)

private data class AsksWhile(private val mine: () -> Boolean) : ModifierNodeElement<AsksWhileNode>() {
    override fun create() = AsksWhileNode(mine)
    override fun update(node: AsksWhileNode) {
        node.mine = mine
    }
}

private class AsksWhileNode(var mine: () -> Boolean) : Modifier.Node(), BringIntoViewModifierNode {
    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) {
        // It asks as the focus comes, before its row is told of it: once this key's work is done, the row knows whose the focus is
        if (!mine()) yield()
        if (!mine()) return
        askOn {
            val here = if (isAttached) requireLayoutCoordinates().takeIf { it.isAttached } else null
            if (here == null || !childCoordinates.isAttached) null
            else boundsProvider()?.let { it.translate(here.localBoundingBoxOf(childCoordinates, false).topLeft) }
        }
    }
}
