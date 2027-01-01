package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.lerp

/**
 * The kit's row, every list's one (look.md, rule 4): Ajustes' settings, the player's panels, a series' episodes, Directo's
 * channels, Mis servicios. On the one glass at rest ([glass] false where it stands on a panel's own: its words alone), its
 * [title], and under it its [line], quieter, where it has one (an [AnnotatedString] where a part of it says more, as
 * an episode's «quedan 31 min»); [leading] before them (an icon, a picture, a [Monogram])
 * and [trailing] after them (a value, a switch, a chevron), both drawn with the row's focus. Focused, a row's frame of light
 * ([cinemaSurface]) and a row's growth ([Grow.ROW]). [modifier] carries the caller's own focus wiring and help, before the
 * row's press; OK [onClick], held [onLongClick]. [chosen]: the one in use; [current]: where one is; [danger]: what cannot be
 * undone, in its tone; [inset]: Ajustes' row, a card set into the sheet (the board «ajustes»: [insetCard]'s ground, corners 18),
 * its [line] whole on two lines where it needs them.
 */
@Composable
fun ListRow(title: String, onClick: () -> Unit, modifier: Modifier = Modifier, line: CharSequence? = null,
            onLongClick: (() -> Unit)? = null, onFocused: (Boolean) -> Unit = {}, glass: Boolean = true,
            leading: (@Composable RowScope.() -> Unit)? = null, chosen: Boolean = false, current: Boolean = false,
            danger: Boolean = false, inset: Boolean = false, trailing: (@Composable RowScope.(() -> Float) -> Unit)? = null) {
    val p = rememberFocusGlide()
    ListRowFace(title, { p.value }, modifier.pressed(onClick, onLongClick) { p.focus(it); onFocused(it) }, line, glass, leading,
        trailing, chosen, current, danger, inset)
}

/** [ListRow] at a still focus [p] (the kit's board), or under a press of the caller's own. */
@Composable
internal fun ListRowFace(title: String, p: Float, modifier: Modifier = Modifier, line: CharSequence? = null, glass: Boolean = true,
                         leading: (@Composable RowScope.() -> Unit)? = null, inset: Boolean = false,
                         trailing: (@Composable RowScope.(() -> Float) -> Unit)? = null) =
    ListRowFace(title, { p }, modifier, line, glass, leading, trailing, inset = inset)

/**
 * A list row's face, its focus [p] read where it draws, its [trailing] part's too (as they draw: [RowValue], [RowChevron],
 * [ChoiceValue]): a focus coming or going composes nothing of the row again. Until 29 December 2026 the trailing part was
 * handed the focus as a number, and composed again at every frame of its glide: each press in Ajustes composed a score
 * of values, chevrons and icons.
 */
@Composable
internal fun ListRowFace(title: String, p: () -> Float, modifier: Modifier = Modifier, line: CharSequence? = null,
                         glass: Boolean = true, leading: (@Composable RowScope.() -> Unit)? = null,
                         trailing: (@Composable RowScope.(() -> Float) -> Unit)? = null, chosen: Boolean = false,
                         current: Boolean = false, danger: Boolean = false, inset: Boolean = false) {
    Row(modifier
        .graphicsLayer { focusRise(p(), Grow.ROW) }
        .fillMaxWidth()
        .then(if (inset) Modifier.heightIn(min = (if (line != null) ROW_TALL_H else ROW_H).dp)
              else Modifier.height((if (line != null) ROW_TALL_H else ROW_H).dp))
        // At rest the one glass, inside another its words alone ([Modifier.glass]); focused, a row's frame of light
        .then(if (glass && !inset && !chosen && !current) Modifier.glass(GLASS_RADIUS.dp, morph = p, seen = false) else Modifier)
        .drawBehind {
            val focus = p()
            val r = morphed(if (inset) INSET_RADIUS else GLASS_RADIUS, focus)
            if (inset) insetFinish(r)
            // The current one in the accent's fine frame, the chosen one with its tick
            if (current) entry(r, focus) else cinemaSurface(r, focus)
        }
        .padding(horizontal = (if (inset) Space.S28 else Space.S24).dp, vertical = if (inset && line != null) Space.S20.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(Space.S20.dp))
        }
        Column(Modifier.weight(1f)) {
            BasicText(title, style = ROW_WORDS, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = { if (danger) Ink.danger else Brisa.look.text })
            if (line != null) {
                BasicText(line as? AnnotatedString ?: AnnotatedString(line.toString()), Modifier.padding(top = 2.dp),
                    style = Type.note, maxLines = if (inset) INSET_LINES else 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (trailing != null) trailing(p)
        // The chosen one's tick (26): the second tone at rest, the accent with the focus
        if (chosen) Icon(Icons.tick, { lerp(Brisa.look.body, Brisa.accent, p()) }, 26.dp, Modifier.padding(start = Space.S20.dp))
    }
}

/** The lines a settings row's words under its name may take. */
private const val INSET_LINES = 2

/** A row with two lines: its title's and its line's, and the room round them a one-line row has. */
const val ROW_TALL_H = 100
