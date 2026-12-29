package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * The kit's pressable capsule (the top's ¿Qué vemos?, the music playing, the time that opens Panel rápido): [content] in
 * a row a bar high ([Home.BAR_H]), loose words on the artwork at rest; the top's glass and the frame of light come with the
 * focus, and a piece's growth ([capsuleGlass]). Its corners are Nocte's, never a pill's. [modifier] carries the caller's
 * own focus wiring (its requester, where the page's search finds it), before the capsule's press; OK [onClick].
 * [start] and [end] its sides, [arrangement] its parts'.
 */
@Composable
fun Capsule(onClick: () -> Unit, modifier: Modifier = Modifier, onFocused: (Boolean) -> Unit = {},
            start: Int = CAPSULE_START, end: Int = CAPSULE_END,
            arrangement: Arrangement.Horizontal = Arrangement.spacedBy(Space.S12.dp), content: @Composable RowScope.() -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val lift = cinemaFocus(focused)
    Row(modifier
        .height(Home.BAR_H.dp)
        .pressed(onClick, null) {
            focused = it
            onFocused(it)
        }
        .capsuleGlass { lift.value }
        .padding(start = start.dp, end = end.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = arrangement, content = content)
}

/** A [Capsule]'s skin at the focus [lift], for a piece that lays itself out (the music's pause, a square). */
fun Modifier.capsuleGlass(lift: () -> Float): Modifier = this
    .graphicsLayer { focusRise(lift(), Grow.PIECE) }
    .topGlass(GLASS_RADIUS.dp, lift)
    .drawBehind { cinemaGlass(GLASS_RADIUS.dp.toPx(), lift()) }

/** A capsule's sides with its icon first, and its words' last. */
private const val CAPSULE_START = 22
private const val CAPSULE_END = 26
