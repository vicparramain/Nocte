package com.nocte.tv.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.GLASS_RADIUS
import com.nocte.tv.ui.look.Grow
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.SEPARATOR
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.cinemaGlass
import com.nocte.tv.ui.look.focusRise
import com.nocte.tv.ui.look.bumps

/** A name under what plays: its words, and the page OK on them opens (null: plain words, a name with no page of its own). */
internal class LinePart(val words: String, val open: (() -> Unit)? = null)

/**
 * The line under what plays as names to open (the household, 10 December 2026: "poder entrar al artista durante la
 * reproducción"): Sonando ahora's artists and album, an episode's podcast. The kit's separator between them, as every
 * line writes it ([SEPARATOR]), each name with a page of its own a link ([MusicLink]), the rest plain words; in [lines]
 * lines of [room] at most, as the plain line was, the name that reaches past the last cut short and those after it left
 * out ([LinkLines]). [first] goes to the first link and [onFirst] says whether one is there, so the bar under the line
 * names it for Up.
 */
@Composable
internal fun LinkLine(parts: List<LinePart>, style: TextStyle, room: Int, first: FocusRequester, onFirst: (Boolean) -> Unit,
                      modifier: Modifier = Modifier, lines: Int = 2) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val words = parts.map { it.words }
    val plan = remember(words, style, density, room, lines) {
        fun width(text: String) = with(density) { measurer.measure(text, style, maxLines = 1).size.width.toDp().value }
        LinkLines.plan(words.map(::width), 2 * LINK_GAP + width(MARK), room.toFloat(), lines)
    }
    val firstLink = plan.flatten().firstOrNull { parts[it.index].open != null }?.index
    Column(modifier, verticalArrangement = Arrangement.spacedBy(LINE_GAP.dp)) {
        plan.forEach { line ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                line.forEachIndexed { at, placed ->
                    if (at > 0) BasicText(MARK, Modifier.padding(horizontal = LINK_GAP.dp), style = style, maxLines = 1)
                    val part = parts[placed.index]
                    val cut = placed.cut?.let { Modifier.width(it.dp) } ?: Modifier
                    val open = part.open
                    when {
                        open == null -> BasicText(part.words, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = cut)
                        placed.index == firstLink -> {
                            DisposableEffect(Unit) {
                                onFirst(true)
                                onDispose { onFirst(false) }
                            }
                            MusicLink(part.words, style, open, cut.focusRequester(first))
                        }
                        else -> MusicLink(part.words, style, open, cut)
                    }
                }
            }
        }
    }
}

/**
 * A name under what plays that opens its page: its words as the line around it draws them; focused, Nocte's focus on a
 * small rounded rectangle of glass reaching a little past the words (it lifts, the light glowing beneath it) and the
 * words in full white.
 */
@Composable
internal fun MusicLink(words: String, style: TextStyle, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val p = cinemaFocus(focused)
    // Its words lit as they draw: the focus's glide composes nothing again
    BasicText(words, style = style, color = { lerp(style.color, Cinema.text, p.value) }, maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .bumps()
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .graphicsLayer { focusRise(p.value, Grow.PIECE) }
            .drawBehind {
                val x = LINK_PAD_X.dp.toPx()
                val y = LINK_PAD_Y.dp.toPx()
                inset(-x, -y, -x, -y) { cinemaGlass(GLASS_RADIUS.dp.toPx(), p.value) }
            })
}

/**
 * Where the names of a [LinkLine] go: in order along [lines] lines of [room] (board pixels), [between] from one name to
 * the next on a line (the separator and the room round it), a name that does not fit going to the next line, cut to the
 * line where it is wider than one. On the last line, the name that reaches past it is cut to the room left
 * ([Placed.cut]) where at least [LEAST] is left, and those after it are left out.
 */
internal object LinkLines {
    /** The least a cut name keeps: a few letters and the ellipsis. */
    const val LEAST = 72f

    /** A name of the line, by its place among the parts, and the width it is cut to (null: whole). */
    data class Placed(val index: Int, val cut: Float? = null)

    fun plan(widths: List<Float>, between: Float, room: Float, lines: Int): List<List<Placed>> {
        if (lines <= 0) return emptyList()
        val out = mutableListOf<MutableList<Placed>>()
        var x = 0f
        for ((index, width) in widths.withIndex()) {
            val line = out.lastOrNull()
            if (line != null && x + between + width <= room) {
                line += Placed(index)
                x += between + width
                continue
            }
            if (out.size < lines) {
                out += mutableListOf(Placed(index, room.takeIf { width > it }))
                x = minOf(width, room)
                continue
            }
            // The last line full: this name cut to what is left, where enough is, and none after it
            val left = room - x - between
            if (line != null && left >= LEAST) line += Placed(index, left)
            break
        }
        return out
    }
}

/**
 * The kit's separator's mark between two names ([SEPARATOR]), and the room on each side of it: a focused link's glass
 * reaches [LINK_PAD_X] past its words.
 */
private val MARK = SEPARATOR.trim()
private const val LINK_GAP = Space.S16
/** Between the line's two lines: a focused link's glass reaches [LINK_PAD_Y] over and under its words. */
private const val LINE_GAP = PageGrid.LINE_GAP
private const val LINK_PAD_X = Space.S12
private const val LINK_PAD_Y = Space.S8
