package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * A line of a [Menu]: what it does ([label]) with its [icon], what it is now at its right ([value]: the rating given), and a
 * quiet word that says more of it ([hint]: «vuelve si la sigues»). [danger]: it takes something away (Eliminar de la tele,
 * Quitar de Seguir viendo), its icon and its words in the danger's red, as a dialog's.
 */
@Immutable
class MenuLine(val label: String, val icon: ImageVector, val value: String? = null, val hint: String? = null,
               val danger: Boolean = false)

/**
 * The kit's menu (Brisa's board 22, «menú de una tarjeta»): a floating panel 470 wide, its corners 24, 12 round its rows,
 * each the kit's row lit from within with the focus, its icon in the body's tone and in the accent's while it has it. Over
 * them what it is the menu of, in a dialog's type: its [name] and the [line] under it; under them, a line of help ([note])
 * where there is one. It grows a little as it comes ([come]). OK on a line is [onPick]; [row] carries each line's focus wiring.
 *
 * Its hints stand at the right of their words where every one of them has the room; where one does not, all of them go under
 * their words, the board's row of two lines: in one menu they always read alike. A [MenuLine.value] is always at the right.
 */
@Composable
fun Menu(name: String, line: String?, lines: List<MenuLine>, onPick: (Int) -> Unit, modifier: Modifier = Modifier,
         note: String? = null, settling: Settling? = null, row: (Int) -> Modifier = { Modifier }) {
    val beside = hintsBeside(lines)
    Column(modifier
        .width(MENU_W.dp)
        .floats(settling, MENU_RADIUS.dp)
        .padding(MENU_PAD.dp)) {
        Column(Modifier.padding(start = MENU_IN.dp, top = MENU_HEAD_TOP.dp, end = MENU_IN.dp, bottom = MENU_HEAD_FOOT.dp)) {
            BasicText(name, style = Type.sheetTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!line.isNullOrEmpty()) {
                BasicText(line, Modifier.padding(top = Space.S8.dp), style = Type.emptyLine, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        // More lines than the screen holds (a film in many copies) scroll under the focus
        val rows = if (lines.size <= MENU_MOST) Modifier
            else Modifier.heightIn(max = (MENU_MOST * ROW_H).dp).verticalScroll(rememberScrollState())
        Column(rows) {
            lines.forEachIndexed { index, it -> MenuRow(it, beside, { onPick(index) }, row(index)) }
        }
        if (note != null) {
            SmallNote(note, Modifier.padding(start = MENU_IN.dp, top = Space.S12.dp, end = MENU_IN.dp, bottom = MENU_HEAD_TOP.dp),
                lines = 3)
        }
    }
}

/** One line of a [Menu], its hint [beside] its words or under them. */
@Composable
private fun MenuRow(line: MenuLine, beside: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val lit = rememberFocusGlide()
    val quiet = line.hint?.takeIf { beside }
    val trailing: (@Composable RowScope.(() -> Float) -> Unit)? = when {
        line.value != null -> { p -> RowValue(line.value, p) }
        quiet != null -> { _ -> HintText(quiet, Modifier.padding(start = MENU_GAP.dp)) }
        else -> null
    }
    ListRow(line.label, onClick, modifier, line = line.hint?.takeIf { !beside }, onFocused = { lit.focus(it) }, glass = false,
        danger = line.danger, leading = {
            Icon(line.icon, { if (line.danger) Brisa.look.danger else lerp(Brisa.look.body, Brisa.accent, lit.value) }, MENU_ICON.dp)
        }, trailing = trailing)
}

/** Whether every hint of [lines] fits at the right of its line's words. */
@Composable
private fun hintsBeside(lines: List<MenuLine>): Boolean {
    if (lines.none { it.hint != null }) return true
    val measurer = rememberTextMeasurer()
    val room = with(LocalDensity.current) { MENU_WORDS.dp.toPx() }
    val gap = with(LocalDensity.current) { MENU_GAP.dp.toPx() }
    // What a hint's keys take over their plain words, in their caps
    val caps = with(LocalDensity.current) { Space.S48.dp.toPx() }
    return remember(lines, room) {
        lines.all { line ->
            val hint = line.hint ?: return@all true
            measurer.measure(line.label, ROW_WORDS, maxLines = 1).size.width + gap +
                measurer.measure(hint, Type.rowNote, maxLines = 1).size.width + (if (namesKeys(hint)) caps else 0f) <= room
        }
    }
}

/** The menu's width, its corners and its room round its rows. */
const val MENU_W = 470
private const val MENU_RADIUS = 24
private const val MENU_PAD = 12
/** Its head's and its note's words, in line with its rows' own; over the name, and from the head to the rows. */
private const val MENU_IN = Space.S28
private const val MENU_HEAD_TOP = Space.S16
private const val MENU_HEAD_FOOT = Space.S20
/** A row's icon, the gap between its parts, and what is left of it for its words. */
private const val MENU_ICON = 28
private const val MENU_GAP = Space.S20
private const val MENU_WORDS = MENU_W - 2 * MENU_PAD - 2 * MENU_IN - MENU_ICON - MENU_GAP
/** The most lines shown at once. */
private const val MENU_MOST = 9
