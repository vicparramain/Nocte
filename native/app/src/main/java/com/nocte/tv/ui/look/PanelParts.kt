package com.nocte.tv.ui.look

import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * The control centre's pieces (Panel rápido; native/docs/brisa/sistema.py): what the TV has as tiles two to a line, a
 * battery, and the panel's own buttons at its foot.
 */
object ControlGrid {
    /** The panel is a little wider than a video's, for two tiles a line. */
    const val PANEL_W = 640
    const val TILE_H = 96
    const val TILE_R = 18
    const val TILE_SIDE = 18
    const val BOX = 52
    const val BOX_R = 14
    const val BOX_ICON = 28
    const val GAP = 14
}

/** A line of the control centre, its pieces as wide as one another ([RowScope.weight] theirs), at the panel's words' inset. */
@Composable
fun ControlRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth().padding(horizontal = VideoGrid.PANEL_INSET.dp, vertical = (ControlGrid.GAP / 2).dp),
        Arrangement.spacedBy(ControlGrid.GAP.dp), content = content)

/**
 * One thing of the TV's: its [icon] in a box, its [name] and how it is ([line]). [on]: it works now, its box in the accent; OK
 * switches it, or opens its own list. The surface, the ring and the lift are every piece's.
 */
@Composable
fun ControlTile(icon: ImageVector, name: String, line: String, onClick: () -> Unit, modifier: Modifier = Modifier, on: Boolean = false,
                onFocused: (Boolean) -> Unit = {}) {
    val p = rememberFocusGlide()
    ControlTileFace(icon, name, line, { p.value }, modifier.onTopWhileFocused(p).pressed(onClick, null) { p.focus(it); onFocused(it) }, on)
}

/** [ControlTile] at a still focus [p] (the kit's board). */
@Composable
internal fun ControlTileFace(icon: ImageVector, name: String, line: String, p: () -> Float, modifier: Modifier = Modifier, on: Boolean = false) {
    val look = Brisa.look
    Row(modifier
        .height(ControlGrid.TILE_H.dp)
        .graphicsLayer { focusRise(p(), Grow.PIECE) }
        .drawWithContent {
            val r = ControlGrid.TILE_R.dp.toPx()
            surface(look.surface, r, Lift.E1)
            cinemaGlass(r, p())
            drawContent()
        }
        .padding(horizontal = ControlGrid.TILE_SIDE.dp),
        Arrangement.spacedBy(Space.S16.dp), Alignment.CenterVertically) {
        Box(Modifier.size(ControlGrid.BOX.dp).drawBehind {
            drawRoundRect(if (on) Brisa.accent else look.text, cornerRadius = CornerRadius(ControlGrid.BOX_R.dp.toPx()), alpha = if (on) 1f else BOX_REST)
        }, Alignment.Center) { Icon(icon, { if (on) look.onAccent else look.body }, ControlGrid.BOX_ICON.dp) }
        Column(Modifier.weight(1f)) {
            BasicText(name, style = Type.cardName, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(line, style = Type.note, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A tile's box at rest: the words' tone at this much. */
private const val BOX_REST = .1f

/** A pad's or some headphones' battery at a row's end, in the danger's red under [LOW]. */
@Composable
fun BatteryMark(percent: Int, words: String) {
    val look = Brisa.look
    val ink = if (percent < LOW) look.danger else look.body
    Row(Modifier, Arrangement.spacedBy(Space.S12.dp), Alignment.CenterVertically) {
        Icon(if (percent < LOW) Icons.batteryLow else if (percent <= HALF) Icons.batteryHalf else Icons.battery, { ink }, ControlGrid.BOX_ICON.dp)
        BasicText(words, style = Type.rowNote, maxLines = 1, color = { ink })
    }
}

private const val LOW = 20
private const val HALF = 60

/** A panel's own buttons under its head: a [ButtonGroup] as any other, where the head's words begin. */
@Composable
fun PanelHeadKeys(first: FocusRequester, keys: List<GroupButton>, onFocused: (Int, Boolean) -> Unit = { _, _ -> }) =
    // Always entered at its [first]: never on what turns the TV off
    Box(Modifier.focusProperties { onEnter = { first.requestFocus() } }.focusGroup()
        .fillMaxWidth().padding(start = VideoGrid.PANEL_WORDS.dp, top = Space.S16.dp, end = VideoGrid.PANEL_WORDS.dp, bottom = Space.S8.dp)) {
        ButtonGroup(keys, onFocused = onFocused)
    }
