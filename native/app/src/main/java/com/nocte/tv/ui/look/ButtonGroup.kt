package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * One of a [ButtonGroup]'s buttons: its icon, the word it shows with the focus, and what OK does; [modifier] its caller's
 * own focus wiring, before its press (the player's: the button a panel was opened from takes the focus back as it closes).
 * [on] where what it marks is set (Vista, a rating given, Mi lista, a plan running, Avísame): its cell a little filled at
 * rest, its icon in the words' full tone. [note] what it says under it while focused (Ponme al día's reach). [danger],
 * what cannot be undone, in red. [key] tells it from the others as buttons come and go round it (its place, where none is
 * given): its focus and its light stay its own.
 */
class GroupButton(val icon: ImageVector, val label: String, val modifier: Modifier = Modifier, val on: Boolean = false,
                  val note: String? = null, val danger: Boolean = false, val key: Any? = null, val onClick: () -> Unit = {}) {
    /** The same button, its focus wired [more] by the piece that lays it out. */
    internal fun with(more: Modifier) = GroupButton(icon, label, more.then(modifier), on, note, danger, key, onClick)
}

/**
 * Actions that belong together on one strip, one piece (Brisa's .group, board 10: the player's controls): a surface as
 * high as a button, its cells their icons alone ([GroupGrid]). The focused one is lit, widening for its word as its light
 * comes, its icon in the accent; and the strip itself wears the focus, the ring, the lift and the halo round the whole of
 * it whichever button has it, so along the strip the ring holds still and only the light moves. The strip never grows nor
 * moves. Its tones are the look's alone, so it reads in Noche, in Día and over the player's picture. A set one
 * ([GroupButton.on]) is a little filled at rest; the focused one's note shows under it ([GroupButton.note]). Left and Right
 * move along it; [onFocused] hears which button has the focus.
 *
 * It is how every screen's controls stand (the household, 31 December 2026: «me gustaría que el de los controles juntos fuera
 * la norma»), and it has one form alone, the same wherever it is («igual, coherente y consistente en toda la interfaz como
 * componente»): as wide as its cells, never as its column, beginning where the words over it do. A page's are laid out by
 * [ActionRow], a cover's by [CoverActions] and [CoverStrip]. A button alone has its word read at rest.
 */
@Composable
fun ButtonGroup(buttons: List<GroupButton>, modifier: Modifier = Modifier, onFocused: (Int, Boolean) -> Unit = { _, _ -> }) {
    val said = buttons.size == 1
    // The strip's own focus, some button of it having the focus: from one to the next it is lost and found within a frame,
    // which the glide waits out, so the ring never blinks along the strip
    val strip = rememberFocusGlide()
    val lights = buttons.mapIndexed { index, button -> key(button.key ?: index) { rememberFocusGlide() } }
    // Where each button with a note stands along the strip: the focused one, wider by its word, moves those after it
    val places = remember { mutableStateMapOf<Any, Int>() }
    Box(modifier) {
        GroupStrip({ strip.value }, Modifier.onFocusChanged { strip.focus(it.hasFocus) }) {
            buttons.forEachIndexed { index, button ->
                val id = button.key ?: index
                key(id) {
                    val light = lights[index]
                    val placed = if (button.note == null) button.modifier
                        else button.modifier.onPlaced { places[id] = it.positionInParent().x.roundToInt() }
                    GroupCell(button, { light.value }, { if (said) 1f else opened(light) },
                        placed.pressed(button.onClick, null) {
                            light.focus(it)
                            onFocused(index, it)
                        }, said = said)
                }
            }
        }
        // A focused button's note under it, as a pill's ([PillNote]): it takes no room, under the strip nor beside it
        buttons.forEachIndexed { index, button ->
            val note = button.note ?: return@forEachIndexed
            val id = button.key ?: index
            key(id) {
                val light = lights[index]
                Box(Modifier.offset { IntOffset(places[id] ?: 0, 0) }) { PillNote(note) { light.value } }
            }
        }
    }
}

/** [ButtonGroup] at still focuses (the kit's board): [p], each button's; [strip], its own, which a step along it holds. */
@Composable
internal fun ButtonGroupFace(buttons: List<GroupButton>, p: List<Float>, modifier: Modifier = Modifier,
                             strip: Float = p.maxOrNull() ?: 0f) {
    GroupStrip({ strip }, modifier) {
        buttons.forEachIndexed { index, button ->
            val light = { p.getOrElse(index) { 0f } }
            GroupCell(button, light, light)
        }
    }
}

/**
 * A group inside a card that has the focus itself (a widget's controls): smaller ([GroupGrid.CARD]), sunk in the card, the one
 * the arrows are on ([lit]; -1: on none) open for its word as in any group, the ring the card's.
 */
@Composable
fun CardGroup(buttons: List<GroupButton>, lit: Int, modifier: Modifier = Modifier) {
    val at = GroupGrid.CARD
    Row(modifier
        .drawBehind { drawRoundRect(Brisa.look.track, cornerRadius = CornerRadius(at.strip.dp.toPx())) }
        .padding(at.pad.dp),
        horizontalArrangement = Arrangement.spacedBy(at.between.dp), verticalAlignment = Alignment.CenterVertically) {
        buttons.forEachIndexed { index, button ->
            key(button.key ?: index) {
                val light = rememberFocusGlide()
                LaunchedEffect(index == lit) { light.focus(index == lit) }
                GroupCell(button, { light.value }, { opened(light) }, at = at)
            }
        }
    }
}

/** How far a cell has opened for its word: with its [light], at once with Menos animaciones, which leaves its fade alone. */
private fun opened(light: FocusGlide): Float = if (!Motion.less) light.value else if (light.focused) 1f else 0f

/**
 * The strip: a surface as high as a button, its cells side by side in it. With the focus [p] of any of them its rest's
 * shadow gives way to the lift and the halo, the accent's ring round all of it ([cinemaGlass]).
 */
@Composable
private fun GroupStrip(p: () -> Float, modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier
        .height(BUTTON_H.dp)
        .drawBehind {
            val r = BUTTON_RADIUS.dp.toPx()
            val focus = p()
            lift(Lift.E1, r, 1f - focus)
            surface(Brisa.look.surface, r, lift = null)
            cinemaGlass(r, focus, fill = false)
        }
        .padding(GroupGrid.PAD.dp),
        horizontalArrangement = Arrangement.spacedBy(GroupGrid.GAP.dp), verticalAlignment = Alignment.CenterVertically,
        content = content)
}

/**
 * A button of the group: a square round its icon at rest, as wide as its icon and its word need once [open]; its light [p],
 * the focused piece's fill in its own corners, never past the strip, its icon going to the accent and its word coming in
 * with it. All of it is laid out and drawn as the focus moves, never composed again. Where its word is [said] at rest it is
 * read whether it has the focus or not.
 */
@Composable
private fun GroupCell(button: GroupButton, p: () -> Float, open: () -> Float, modifier: Modifier = Modifier, said: Boolean = false,
                      at: GroupSize = GroupGrid.PAGE) {
    val measurer = rememberTextMeasurer()
    val word = remember(button.label, measurer, at) { measurer.measure(button.label, inter(at.word, 700, Color.Unspecified), maxLines = 1) }
    val painter = rememberVectorPainter(button.icon)
    Spacer(modifier
        .semantics { contentDescription = button.label }
        .layout { measurable, _ ->
            val h = at.cell.dp.roundToPx()
            val w = at.width(word.getLineRight(0).toDp().value, open()).dp.roundToPx()
            val placeable = measurable.measure(Constraints.fixed(w, h))
            layout(w, h) { placeable.place(0, 0) }
        }
        .drawBehind {
            val look = Brisa.look
            val light = p().coerceIn(0f, 1f)
            val corner = CornerRadius(at.radius.dp.toPx())
            if (button.on && light < .99f) drawRoundRect(look.text, cornerRadius = corner, alpha = SET_FILL * (1f - light))
            if (light > .01f) drawRoundRect(look.raised, cornerRadius = corner, alpha = light)
            val icon = at.icon.dp.toPx()
            val x = at.place(open()).dp.toPx()
            val tint = if (button.danger) look.danger else lerp(if (button.on) look.text else look.body, Brisa.accent, light)
            translate(x, (size.height - icon) / 2f) {
                with(painter) { draw(Size(icon, icon), colorFilter = ColorFilter.tint(tint)) }
            }
            val read = if (said) 1f else light
            if (read > .01f) clipRect {
                drawText(word, color = if (button.danger) look.danger else look.text, alpha = read,
                    topLeft = Offset(x + icon + at.gap.dp.toPx(), (size.height - word.size.height) / 2f))
            }
        })
}

/**
 * The group's measures, in board pixels (board 10's .group and .gc), and a cell's as it opens for its word: pure, so a test
 * holds them to the board (ButtonGroupTest).
 */
internal object GroupGrid {
    /** From the strip's edge to its cells, and between two of them. */
    const val PAD = 5
    const val GAP = 4
    /** A cell at rest, a square round its icon: its side, its corners, the icon's side. */
    const val CELL = BUTTON_H - 2 * PAD
    const val RADIUS = 10
    const val ICON = 28
    /** A focused cell's room: before its icon, from it to its word, and after the word. */
    const val START = 17
    const val WORD_GAP = 12
    const val END = 22

    /** A page's group, the board's; and the smaller one inside a card: four controls, the longest of them open, in two cells of a widget. */
    val PAGE = GroupSize(PAD, GAP, BUTTON_RADIUS, CELL, RADIUS, ICON, START, WORD_GAP, END, word = 22)
    val CARD = GroupSize(pad = 4, between = 2, strip = 12, cell = 42, radius = 9, icon = 24, start = 9, gap = 7, end = 12, word = 18)

    /** A cell's width, its word [word] wide, [open] from its square (0) to the whole word (1). */
    fun width(word: Float, open: Float): Float = PAGE.width(word, open)

    /** Where a cell's icon begins in it: in its square's middle at rest, [START] in once [open]. */
    fun icon(open: Float): Float = PAGE.place(open)

    /** The strip round cells [widths] wide. */
    fun strip(widths: List<Float>, at: GroupSize = PAGE): Float = 2 * at.pad + widths.sum() + at.between * (widths.size - 1)
}

/**
 * A group's measures: from the strip's edge to its cells ([pad]), [between] two of them, the [strip]'s corners; a [cell]'s side, its
 * [radius], its [icon]; open, before its icon ([start]), from it to its word ([gap]) and after it ([end]), and the [word]'s size.
 */
internal class GroupSize(val pad: Int, val between: Int, val strip: Int, val cell: Int, val radius: Int, val icon: Int, val start: Int,
                         val gap: Int, val end: Int, val word: Int) {
    fun width(word: Float, open: Float): Float = cell + (start + icon + gap + word + end - cell) * open
    fun place(open: Float): Float = (cell - icon) / 2f + (start - (cell - icon) / 2f) * open
}

/** A set button's fill at rest: the words' tone at 9 %. */
private const val SET_FILL = .09f
