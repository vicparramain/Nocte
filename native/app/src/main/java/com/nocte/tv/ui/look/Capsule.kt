package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * A piece beside the clock (Brisa's .cp, board 15 «Junto al reloj», the household's choice, 29 December 2026): ¿Qué vemos?,
 * the song playing, the time that opens Panel rápido; each a piece of its own, [CAPSULE_GAP] from the next. 64 high, its
 * corners 18, the surface with its E1; its icon first (26, in the second tone; the accent with the focus) [CAPSULE_ICON_GAP]
 * before its words (23/680). Focused, the kit's piece focus: the raised fill, the ring 4 wide and 4 away, E2 and the glow,
 * a little larger. [modifier] carries the caller's own focus wiring, before the press; OK [onClick]. [content] reads the
 * focus as it draws ([CapsuleScope.lit]).
 */
@Composable
fun Capsule(onClick: () -> Unit, modifier: Modifier = Modifier, onFocused: (Boolean) -> Unit = {},
            start: Int = CAPSULE_START, end: Int = CAPSULE_END,
            arrangement: Arrangement.Horizontal = Arrangement.spacedBy(CAPSULE_ICON_GAP.dp),
            content: @Composable RowScope.(lit: () -> Float) -> Unit) {
    val lift = rememberFocusGlide()
    Row(modifier
        .height(CAPSULE_H.dp)
        .pressed(onClick, null) {
            lift.focus(it)
            onFocused(it)
        }
        .capsuleFace { lift.value }
        .padding(start = start.dp, end = end.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = arrangement) { content { lift.value } }
}

/** A capsule of an [icon] and its [words] (Buscar and Mi lista over the desktop's clock). */
@Composable
fun CapsuleButton(icon: ImageVector, words: String, onClick: () -> Unit, modifier: Modifier = Modifier) = Capsule(onClick, modifier) { lit ->
    Icon(icon, { capsuleInk(lit()) }, CAPSULE_ICON.dp)
    BasicText(words, style = Type.capsule, maxLines = 1)
}

/** The pause beside the song: a square of 64, its icon alone, as [Capsule]. */
@Composable
fun CapsuleSquare(onClick: () -> Unit, modifier: Modifier = Modifier, onFocused: (Boolean) -> Unit = {},
                  content: @Composable BoxScope.(lit: () -> Float) -> Unit) {
    val lift = rememberFocusGlide()
    Box(modifier
        .size(CAPSULE_H.dp)
        .pressed(onClick, null) {
            lift.focus(it)
            onFocused(it)
        }
        .capsuleFace { lift.value }, contentAlignment = Alignment.Center) { content { lift.value } }
}

/** A capsule's face at the focus [lift]: its surface and E1, the kit's piece focus over it. */
fun Modifier.capsuleFace(lift: () -> Float): Modifier = this
    .graphicsLayer { focusRise(lift(), Grow.PIECE) }
    .drawBehind {
        val r = CAPSULE_RADIUS.dp.toPx()
        surface(Brisa.look.surface, r, Lift.E1)
        cinemaGlass(r, lift())
    }

/** A capsule's icon's tone at the focus [lit]: the second tone, the accent with the focus. */
fun capsuleInk(lit: Float): Color = lerp(Brisa.look.body, Brisa.accent, lit)

/** A capsule: its height and corners, its sides (its icon first, its words last), between its icon and words, and between two. */
const val CAPSULE_H = 64
const val CAPSULE_RADIUS = 18
private const val CAPSULE_START = 22
private const val CAPSULE_END = 26
const val CAPSULE_ICON_GAP = 13
const val CAPSULE_GAP = 14
const val CAPSULE_ICON = 26
/** A song's name beside the clock ends in an ellipsis past this. */
const val CAPSULE_WORDS_MAX = 320
