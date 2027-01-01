package com.nocte.tv.ui.look

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity

/**
 * The kit's row (a LazyRow) whose focus light is never cut. A LazyRow clips what it draws to its bounds, give or take 15
 * across (Compose's clipScrollableContainer), and a focused card's rise, its glow and its shadow reach farther: on the
 * TV the light under a tile ended in a straight line (the household, 28 December 2026). This row is laid
 * out taller by the light's room over and under it, and moved up by the room over it ([lightRoom]), so its clip takes the
 * light in; it takes the same room in its parent as the LazyRow it stands for, and its items keep their places (the room
 * is added to its content's padding). The same arguments as a LazyRow's. A row following the focus ([RowPivot]) glides on
 * the app's follow ([FollowedBy]) and rests at its own two ends: its glide slows into its last card rather than running
 * into it (Top 10's, 73 px a frame, then nothing: the PC's bench, 29 December 2026).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LightRow(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    reverseLayout: Boolean = false,
    horizontalArrangement: Arrangement.Horizontal = if (!reverseLayout) Arrangement.Start else Arrangement.End,
    verticalAlignment: Alignment.Vertical = Alignment.Top,
    flingBehavior: FlingBehavior = ScrollableDefaults.flingBehavior(),
    userScrollEnabled: Boolean = true,
    content: LazyListScope.() -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val density = LocalDensity.current
    val outer = LocalBringIntoViewSpec.current
    val follow = rememberLazyFollow(state)
    val edge = LocalRowEdge.current
    val spec = remember(outer, follow) { (outer as? RowPivot)?.let { FollowedBy(it.endingAt(state.rowEnds()), follow) } ?: outer }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
        LazyRow(
            // What has scrolled left fades out before what stands at its left, where something does ([fadesBefore])
            modifier = modifier.lightRoom().fadesBefore(edge, { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 0 }) { left ->
                state.atGutter(left - with(density) { ((edge ?: Cinema.EDGE) - Cinema.EDGE).dp.toPx() }, density)
            },
            state = state,
            contentPadding = PaddingValues(
                start = contentPadding.calculateStartPadding(direction),
                top = contentPadding.calculateTopPadding() + LIGHT_OVER.dp,
                end = contentPadding.calculateEndPadding(direction),
                bottom = contentPadding.calculateBottomPadding() + LIGHT_UNDER.dp,
            ),
            reverseLayout = reverseLayout,
            horizontalArrangement = horizontalArrangement,
            verticalAlignment = verticalAlignment,
            flingBehavior = flingBehavior,
            userScrollEnabled = userScrollEnabled,
            content = content,
        )
    }
}

/**
 * The focus light's room round a row: over it, a focused piece's rise and growth and its glow (12, 10 % of it, and 14);
 * under it, its growth less its rise, its glow and its lift ([Depth.LIFT_REACH]), with room to spare.
 */
const val LIGHT_OVER = 64
const val LIGHT_UNDER = 80

/**
 * A row's layout taller by [LIGHT_OVER] and [LIGHT_UNDER] than the room it takes, moved up by [LIGHT_OVER]: what it clips
 * to its bounds takes the light in, and its parent lays it out as before.
 */
fun Modifier.lightRoom(): Modifier = layout { measurable, constraints ->
    val over = LIGHT_OVER.dp.roundToPx()
    val extra = over + LIGHT_UNDER.dp.roundToPx()
    val maxHeight = if (constraints.hasBoundedHeight) constraints.maxHeight + extra else Constraints.Infinity
    val placeable = measurable.measure(constraints.copy(minHeight = constraints.minHeight + extra, maxHeight = maxHeight))
    val height = (placeable.height - extra).coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(placeable.width, height) { placeable.place(0, -over) }
}

/**
 * How near a card of this row stands to the gutter now, its row's left at [left] on the screen: 1 with a card's frame at
 * the gutter ([Cinema.EDGE] less its [Cinema.PAD]), 0 from [GUTTER_NEAR] away; read as the row glides, so the fade before
 * its edge ([fadesBefore]) eases with it.
 */
private fun LazyListState.atGutter(left: Float, density: Density): Float {
    val info = layoutInfo
    val gutter = with(density) { (Cinema.EDGE - Cinema.PAD).dp.toPx() }
    val near = with(density) { GUTTER_NEAR.dp.toPx() }
    var best = Float.MAX_VALUE
    for (item in info.visibleItemsInfo) {
        val x = left + item.offset - info.viewportStartOffset
        best = minOf(best, kotlin.math.abs(x - gutter))
    }
    return (1f - best / near).coerceIn(0f, 1f)
}

private const val GUTTER_NEAR = 48

/**
 * A column of rows laid out [px] board pixels past the screen's foot: the row after the focused one is there before Down asks for
 * it, with its first card to take the focus, and is drawn before it comes into sight.
 */
fun Modifier.pastTheFoot(px: Int): Modifier = layout { measurable, constraints ->
    val extra = px.dp.roundToPx()
    val placeable = measurable.measure(constraints.copy(minHeight = constraints.minHeight + extra, maxHeight = constraints.maxHeight + extra))
    layout(placeable.width, placeable.height - extra) { placeable.place(0, 0) }
}
