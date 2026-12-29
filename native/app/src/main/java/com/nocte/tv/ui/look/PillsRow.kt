package com.nocte.tv.ui.look

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A row of pills (look.md, rule 5: an icon and a word each), laid out where it stands as a plain row, that scrolls with the
 * focus when the pills do not fit and fades at its edges ([fadingEdges]). Its window reaches [bleed] past each side (the
 * screen's margin, so it runs to the screen's edges), [PILL_OVER] over it and [PILL_UNDER] under it, so a pill's zoom,
 * ring, bump ([bumps]) and lift ([Depth]) are never cut by the fade's layer; [under] more under it for what a focused pill
 * shows there (its note, [PillNote]). The focused pill keeps the margin and a little more on its sides.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PillsRow(bleed: Dp, gap: Dp, modifier: Modifier = Modifier, under: Dp = 0.dp, content: @Composable RowScope.() -> Unit) {
    val scroll = rememberScrollState()
    CompositionLocalProvider(LocalBringIntoViewSpec provides rememberKeepRoom(bleed + KEEP_BEFORE.dp, bleed + KEEP_AFTER.dp,
        scroll = scroll)) {
        Row(modifier
            .reachPast(bleed, PILL_OVER.dp, PILL_UNDER.dp + under)
            .fadingEdges(scroll, across = true)
            .horizontalScroll(scroll)
            .padding(start = bleed, end = bleed, top = PILL_OVER.dp, bottom = PILL_UNDER.dp + under),
            horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

/**
 * Over the pills, inside the fade's layer, a pill's zoom (4 % of 68), its bump (6 dp) and its glow; under them, its bump
 * and its lift's reach ([Depth.PILL_LIFT_REACH]).
 */
private const val PILL_OVER = 14
private const val PILL_UNDER = 6 + Depth.PILL_LIFT_REACH + 4
/** Past the margin, the room the focused pill keeps: before it, and after it, where the next one shows it goes on. */
private const val KEEP_BEFORE = 24
private const val KEEP_AFTER = 160
