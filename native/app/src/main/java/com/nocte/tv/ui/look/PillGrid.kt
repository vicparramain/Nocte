package com.nocte.tv.ui.look

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/**
 * The actions under a page's cover (an album's, a playlist's, a pódcast's): a grid of two equal columns as wide as the
 * cover, the household's wish of 28 December 2026 for two rows each as wide as its words («no son simétricos ni tienen
 * armonía»). Each pill fills its cell, its icon and word centred in it ([LocalPillCell]); with an odd count the first, the
 * lit primary, takes the first line alone across the whole width, and the rest go two by two, [Gaps.PIECES] apart both
 * ways, so both edges of the grid stand where the cover's do. [pills] each draw their pill with the modifier the grid
 * gives them: on those at its right edge, Right goes to [right] (the page's list), where there is one.
 */
@Composable
fun PillGrid(pills: List<@Composable (Modifier) -> Unit>, modifier: Modifier = Modifier, right: FocusRequester? = null) {
    val odd = pills.size % 2 == 1
    CompositionLocalProvider(LocalPillCell provides true) {
        Layout(content = {
            pills.forEachIndexed { index, pill ->
                // At the grid's right edge: the lone first of an odd count, and the second of each pair
                val edge = if (odd) index % 2 == 0 else index % 2 == 1
                val onward = right?.takeIf { edge }
                pill(if (onward != null) Modifier.focusProperties { this.right = onward } else Modifier)
            }
        }, modifier = modifier) { measurables, constraints ->
            val whole = constraints.maxWidth
            val gap = Gaps.PIECES.dp.roundToPx()
            val cell = (whole - gap) / 2
            val placeables = measurables.mapIndexed { index, measurable ->
                measurable.measure(Constraints.fixedWidth(if (odd && index == 0) whole else cell))
            }
            // Its lines: the lone first, then the pairs
            val lines = buildList {
                var at = 0
                if (odd && placeables.isNotEmpty()) {
                    add(listOf(placeables[0]))
                    at = 1
                }
                while (at < placeables.size) {
                    add(placeables.subList(at, minOf(at + 2, placeables.size)))
                    at += 2
                }
            }
            val height = lines.sumOf { line -> line.maxOf { it.height } } + gap * (lines.size - 1).coerceAtLeast(0)
            layout(whole, height) {
                var y = 0
                for (line in lines) {
                    line.forEachIndexed { index, placeable -> placeable.place(if (index == 0) 0 else whole - cell, y) }
                    y += line.maxOf { it.height } + gap
                }
            }
        }
    }
}

/**
 * Whether an action pill fills a cell of a grid ([PillGrid]): its icon and its word centred in the cell, with a little
 * less room at its sides ([ActionPillFace]), so the longest word fits the narrower cell.
 */
val LocalPillCell = staticCompositionLocalOf { false }
