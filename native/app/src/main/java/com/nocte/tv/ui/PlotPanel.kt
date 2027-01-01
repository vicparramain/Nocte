package com.nocte.tv.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.KeyCaps
import com.nocte.tv.ui.look.fadingEdges
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.glideTo

/*
 * Leer más (Kodyfin's, and the design's own rule in Movimiento: "una sinopsis que no cabe termina en puntos suspensivos y
 * la ficha ofrece Leer más"): a page's plot or bio that runs past its lines offers it; OK shows the whole text over the
 * page (FullText) and Back comes back to it.
 */

/**
 * Whether [text] runs past [maxLines] of [style] in [width]: a page that offers Leer más beside its plot (the ficha's line
 * under it, Brisa's sketch) shows the plot cut to its lines and the link only then.
 */
@Composable
internal fun rememberPlotCut(text: String, style: TextStyle, maxLines: Int, width: Dp): Boolean {
    val measurer = rememberTextMeasurer()
    val widthPx = with(LocalDensity.current) { width.roundToPx() }
    return remember(text, style, maxLines, widthPx) {
        text.isNotBlank() && widthPx > 0 && measurer.measure(text, style, overflow = TextOverflow.Clip, maxLines = maxLines,
            constraints = Constraints(maxWidth = widthPx)).didOverflowHeight
    }
}

/** A line of the whole text (the body's, [Type.emptyLine]), how many of them show at most, and how many a press moves. */
private const val FULL_LINE = 34
private const val FULL_LINES = 16
private const val FULL_STEP = 4

/**
 * The whole text over the page (Leer más): the kit's dialog ([GlassDialog]), wide, its title the [heading], the text in it at
 * the body's size, and «Volver», which has the focus. A text taller than its [FULL_LINES] glides with Up and Down, a few lines
 * a press, on from where it is as the page's column does ([glideTo]), fading at the end that has more, its keys said under
 * it; past its ends the press bumps the row. Volver or Back closes it ([onClose]). [first] is the focus's way into it.
 */
@Composable
internal fun FullText(heading: String, text: String, first: FocusRequester, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val step = with(LocalDensity.current) { (FULL_LINE * FULL_STEP).dp.roundToPx() }
    val scroll = rememberScrollState()
    val long by remember { derivedStateOf { scroll.maxValue in 1..<Int.MAX_VALUE } }
    // Where the text is going: each press moves it on from there, the glide following
    var goal by remember { mutableIntStateOf(0) }
    LaunchedEffect(goal) { scroll.glideTo(goal) }
    Box(modifier
        .fillMaxSize()
        .focusRequester(first)
        .focusGroup()
        // Before the dialog's own keys: its one row keeps the focus while the text moves under it
        .onPreviewKeyEvent { event ->
            val to = when {
                event.type != KeyEventType.KeyDown || !long -> goal
                event.key == Key.DirectionUp -> goal - step
                event.key == Key.DirectionDown -> goal + step
                else -> goal
            }.coerceIn(0, scroll.maxValue)
            val moves = to != goal
            goal = to
            moves
        }) {
        GlassDialog(heading, listOf(DialogChoice(stringResource(R.string.full_text_back), icon = Icons.arrowLeft)), focusAt = 0,
            onPick = {}, onClose = onClose) {
            Column {
                Box(Modifier
                    .fillMaxWidth()
                    .heightIn(max = (FULL_LINES * FULL_LINE).dp)
                    .fadingEdges(scroll)
                    .verticalScroll(scroll, enabled = false)) {
                    BasicText(text, style = Type.emptyLine)
                }
                if (long) KeyCaps(stringResource(R.string.plot_scroll_note), Modifier.padding(top = Space.S16.dp))
            }
        }
    }
}
