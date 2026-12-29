package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * One of a [ButtonGroup]'s buttons: its icon, the word it shows with the focus, and what OK does; [modifier] its caller's
 * own focus wiring, before its press (the player's: the button a panel was opened from takes the focus back as it closes).
 * [on] where what it marks is set (Vista, a rating given, Mi lista, a plan running, Avísame): lighter at rest, its icon
 * full, as the pills' set state was. [note] what it says under it while focused (Ponme al día's reach). [key] tells it
 * from the others as buttons come and go round it (its place, where none is given): its focus and its light stay its own.
 */
class GroupButton(val icon: ImageVector, val label: String, val modifier: Modifier = Modifier, val on: Boolean = false,
                  val note: String? = null, val key: Any? = null, val onClick: () -> Unit = {})

/**
 * Material 3 Expressive's connected button group at Nocte's restraint (the roadmap's, 28 December 2026, for the player's
 * controls and a title's page): its buttons' icons alone on one strip of the kit's glass, the focused one widening to show
 * its word as its light comes inside the strip, concentric with it ([insideGlass]): it never grows past the strip nor
 * rounds away from it (the household, 29 December 2026: «el marco de enfoque queda descuadrado»), and the strip never
 * moves; never a tonal fill, never a bounce. A set one ([GroupButton.on]) lighter at rest on the same rectangle, so the
 * focus coming to it changes its light, never its shape; the focused one's note under it ([GroupButton.note]). Left and
 * Right move along it; [onFocused] hears which button has the focus.
 */
@Composable
fun ButtonGroup(buttons: List<GroupButton>, modifier: Modifier = Modifier, onFocused: (Int, Boolean) -> Unit = { _, _ -> }) {
    // Where each button with a note stands along the strip (the focused one wider by its word moves those after it), and
    // which has the focus: its note under it
    val places = remember { mutableStateMapOf<Any, Int>() }
    var noted by remember { mutableStateOf<Any?>(null) }
    Box(modifier) {
        GroupStrip(Modifier) {
            buttons.forEachIndexed { index, button ->
                val id = button.key ?: index
                key(id) {
                    var focused by remember { mutableStateOf(false) }
                    val p = cinemaFocus(focused)
                    val placed = if (button.note == null) button.modifier
                        else button.modifier.onPlaced { places[id] = it.positionInParent().x.roundToInt() }
                    GroupButtonFace(button, { p.value }, placed.pressed(button.onClick, null) {
                        focused = it
                        if (it) noted = id else if (noted == id) noted = null
                        onFocused(index, it)
                    })
                }
            }
        }
        // A focused button's note under it, as a pill's ([PillNote]): it takes no room, under the strip nor beside it
        buttons.forEachIndexed { index, button ->
            val note = button.note ?: return@forEachIndexed
            val id = button.key ?: index
            key(id) {
                val p = cinemaFocus(noted == id)
                Box(Modifier.offset { IntOffset(places[id] ?: 0, 0) }) { PillNote(note) { p.value } }
            }
        }
    }
}

/** [ButtonGroup] at still focuses (the kit's board): [p], each button's. */
@Composable
internal fun ButtonGroupFace(buttons: List<GroupButton>, p: List<Float>, modifier: Modifier = Modifier) {
    GroupStrip(modifier) {
        buttons.forEachIndexed { index, button -> GroupButtonFace(button, { p.getOrElse(index) { 0f } }) }
    }
}

/** The strip: one piece of glass a button high, its buttons side by side. */
@Composable
private fun GroupStrip(modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.height(BUTTON_H.dp).glass(BUTTON_RADIUS.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start, content = content)
}

/**
 * A button of the group: a square round its icon at rest; with the focus [p], wider by its word and the gap before it,
 * the word coming in with the light, all of it drawn and laid out as the focus moves, never composed again. It neither
 * grows nor morphs: its light lies inside the strip ([insideLight]), [ON_INSET] in from its own box.
 */
@Composable
private fun GroupButtonFace(button: GroupButton, p: () -> Float, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val word = remember(button.label) { measurer.measure(button.label, GROUP_WORDS, maxLines = 1) }
    val painter = rememberVectorPainter(button.icon)
    Spacer(modifier
        .layout { measurable, _ ->
            val side = BUTTON_H.dp.roundToPx()
            val open = word.size.width + GROUP_WORD_GAP.dp.roundToPx()
            val w = side + (open * p()).roundToInt()
            val placeable = measurable.measure(Constraints.fixed(w, side))
            layout(w, side) { placeable.place(0, 0) }
        }
        .drawBehind {
            val focus = p()
            // The focus's light and a set mark's on one rectangle inside the strip, concentric with it
            val light = insideLight(0f, size.width, size.height, ON_INSET.dp.toPx(), BUTTON_RADIUS.dp.toPx())
            if (button.on && focus < .99f) {
                drawRoundRect(ON_FILL, Offset(light.left, light.top), Size(light.width, light.height),
                    light.topLeftCornerRadius, alpha = 1f - focus)
            }
            insideGlass(light, focus)
            val icon = GROUP_ICON.dp.toPx()
            val inset = (size.height - icon) / 2f
            val ink = lerp(if (button.on) Look.Dark.text else Look.Dark.body, Look.Dark.text, focus)
            translate(inset, inset) { with(painter) { draw(Size(icon, icon), colorFilter = ColorFilter.tint(ink)) } }
            if (focus > .01f) clipRect {
                drawText(word, color = Look.Dark.text, alpha = focus,
                    topLeft = Offset(inset + icon + GROUP_WORD_GAP.dp.toPx(), (size.height - word.size.height) / 2f))
            }
        })
}

/**
 * A set button's light at rest, inside the strip by [ON_INSET] (two set side by side stay two): white 10 % over the
 * strip's glass, as much lighter as the pills' set state was than their rest (white 19 % against 9 %).
 */
private val ON_FILL = Color(0x1AFFFFFF)
internal const val ON_INSET = Space.S4

/** A group button's icon, the gap between it and its word, and its words (an action's, [ActionPill]'s). */
private const val GROUP_ICON = 26
private const val GROUP_WORD_GAP = 12
private val GROUP_WORDS = inter(24, 700, Look.Dark.text, tracking = -.01f)
