package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp

/**
 * A page's actions (the household, 31 December 2026; look.md 5): what the page is for ([main]: Reproducir, Ver ahora, Jugar) alone,
 * white and with its word, and beside it every [other][others] joined in one strip, the focused one opening for its word
 * ([ButtonGroup]). Left and Right stop at its ends. [onFocused] hears a button's focus come and go, by its key. [after], what comes
 * after them (a wait).
 */
@Composable
fun ActionRow(main: GroupButton, others: List<GroupButton>, modifier: Modifier = Modifier,
              onFocused: (Any?, Boolean) -> Unit = { _, _ -> }, after: @Composable () -> Unit = {}) =
    Row(modifier, Arrangement.spacedBy(Gaps.PIECES.dp), Alignment.CenterVertically) {
        NotedActionPill(main.label, main.icon, main.note, main.onClick, Modifier.focusProperties {
            left = FocusRequester.Cancel
            if (others.isEmpty()) right = FocusRequester.Cancel
        }.then(main.modifier), primary = true, onFocused = { onFocused(main.key, it) })
        if (others.isNotEmpty()) ButtonGroup(others.mapIndexed { index, other ->
            if (index == others.lastIndex) other.with(Modifier.focusProperties { right = FocusRequester.Cancel }) else other
        }) { index, on -> others.getOrNull(index)?.let { onFocused(it.key, on) } }
        after()
    }

/**
 * The actions under a page's cover (an album's, a playlist's, a pódcast's): [ActionRow]'s own two pieces, the [others]' strip
 * ([CoverStrip]) under the [main] one for want of room beside it, both beginning where the words over them do. Right from the ends
 * goes to [right] (the page's list).
 */
@Composable
fun CoverActions(main: GroupButton, others: List<GroupButton>, right: FocusRequester? = null) {
    val under = remember { FocusRequester() }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Gaps.PIECES.dp)) {
        NotedActionPill(main.label, main.icon, main.note, main.onClick, Modifier.focusProperties {
            left = FocusRequester.Cancel
            if (others.isNotEmpty()) down = under
            if (right != null) this.right = right
        }.then(main.modifier), primary = true)
        if (others.isNotEmpty()) CoverStrip(others.mapIndexed { index, other -> if (index == 0) other.with(Modifier.focusRequester(under)) else other }, right = right)
    }
}

/**
 * The controls under a cover (Sonando ahora's), a [ButtonGroup] as any other, at the cover's left edge as its words are; open for a
 * word it may reach a little past the cover. Up from any of them goes to [up] (the song's bar), Right from the last to [right].
 */
@Composable
fun CoverStrip(buttons: List<GroupButton>, up: FocusRequester? = null, right: FocusRequester? = null) =
    ButtonGroup(buttons.mapIndexed { index, button ->
        button.with(Modifier.focusProperties {
            if (up != null) this.up = up
            if (index == 0) left = FocusRequester.Cancel
            if (index == buttons.lastIndex && right != null) this.right = right
        })
    }, Modifier.wrapContentWidth(Alignment.Start, unbounded = true))
