package com.nocte.tv.ui.look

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * The kit's row, every list's one (look.md, rule 4): Ajustes' settings, the player's panels, a series' episodes, Directo's
 * channels, Mis servicios. On a row's glass at rest ([rowGlass]; [glass] false where it stands on a panel's own), its
 * [title], and under it its [line], quieter, where it has one (an [AnnotatedString] where a part of it says more, as
 * an episode's «quedan 31 min»); [leading] before them (an icon, a picture, a [Monogram])
 * and [trailing] after them (a value, a switch, a chevron), both drawn with the row's focus. Focused, a row's frame of light
 * ([cinemaSurface]) and a row's growth ([Grow.ROW]). [modifier] carries the caller's own focus wiring and help, before the
 * row's press; OK [onClick], held [onLongClick].
 */
@Composable
fun ListRow(title: String, onClick: () -> Unit, modifier: Modifier = Modifier, line: CharSequence? = null,
            onLongClick: (() -> Unit)? = null, onFocused: (Boolean) -> Unit = {}, glass: Boolean = true,
            leading: (@Composable RowScope.() -> Unit)? = null, trailing: (@Composable RowScope.(Float) -> Unit)? = null) {
    var focused by remember { mutableStateOf(false) }
    val p = cinemaFocus(focused)
    ListRowFace(title, { p.value }, modifier.pressed(onClick, onLongClick) { focused = it; onFocused(it) }, line, glass, leading,
        trailing)
}

/** [ListRow] at a still focus [p] (the kit's board), or under a press of the caller's own. */
@Composable
internal fun ListRowFace(title: String, p: Float, modifier: Modifier = Modifier, line: CharSequence? = null, glass: Boolean = true,
                         leading: (@Composable RowScope.() -> Unit)? = null,
                         trailing: (@Composable RowScope.(Float) -> Unit)? = null) =
    ListRowFace(title, { p }, modifier, line, glass, leading, trailing)

/**
 * A list row's face, its focus [p] read where it draws, and where it composes by [trailing] alone ([FocusPart]): a focus
 * coming or going composes the row's words and its [leading] no more.
 */
@Composable
internal fun ListRowFace(title: String, p: () -> Float, modifier: Modifier = Modifier, line: CharSequence? = null,
                         glass: Boolean = true, leading: (@Composable RowScope.() -> Unit)? = null,
                         trailing: (@Composable RowScope.(Float) -> Unit)? = null) {
    val look = LocalLook.current
    Row(modifier
        .graphicsLayer { focusRise(p(), Grow.ROW) }
        .fillMaxWidth()
        .height((if (line != null) ROW_TALL_H else ROW_H).dp)
        .drawBehind {
            val focus = p()
            val r = morphed(GLASS_RADIUS, focus)
            if (glass) rowGlass(look, r)
            cinemaSurface(r, focus)
        }
        .padding(horizontal = Space.S28.dp), verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(Space.S20.dp))
        }
        Column(Modifier.weight(1f)) {
            BasicText(title, style = ROW_WORDS, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (line != null) {
                BasicText(line as? AnnotatedString ?: AnnotatedString(line.toString()), Modifier.padding(top = Space.S4.dp),
                    style = Type.note, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (trailing != null) FocusPart(p, trailing)
    }
}

/** What of a row composes with its focus ([trailing]'s value and chevron): the one part a focus's glide composes again. */
@Composable
private fun RowScope.FocusPart(p: () -> Float, part: @Composable RowScope.(Float) -> Unit) = part(p())

/** A row with two lines: its title's and its line's, and the room round them a one-line row has. */
const val ROW_TALL_H = 100
