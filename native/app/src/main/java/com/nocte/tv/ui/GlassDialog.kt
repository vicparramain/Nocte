package com.nocte.tv.ui

import com.nocte.tv.ui.look.Settles
import com.nocte.tv.ui.look.Settling
import com.nocte.tv.ui.look.floats
import com.nocte.tv.ui.look.reachPast
import com.nocte.tv.ui.look.fadingEdges
import com.nocte.tv.ui.look.Brisa
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.SmallNote
import com.nocte.tv.ui.look.HintText
import com.nocte.tv.ui.look.ListRow
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.StillMoment
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.PANEL_RADIUS
import com.nocte.tv.ui.look.glass
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.rememberFocusGlide
import com.nocte.tv.ui.look.rememberSettling
import kotlinx.coroutines.android.awaitFrame
import androidx.compose.ui.graphics.vector.ImageVector

/** The most choices shown at once: more scroll. */
private const val CHOICES_SHOWN = 7
/** An action's icon before its words, as an action pill's (look.md 5). */
private const val CHOICE_ICON = 28

/** The widest a choice's quiet word at its right runs (a city's region and country): its name keeps the rest. */
private const val HINT_MAX = 280
/** The panel's widths (a dialog that says more is [DIALOG_WIDE]) and its words' room in from its edges. */
private const val DIALOG_W = 700
private const val DIALOG_WIDE = 820
private const val DIALOG_SIDE = Space.S40
private const val DIALOG_FOOT = 28
/** The head's: what it decides under its title, and the room under the head; a body's under it; the note over its foot. */
private const val SUB_GAP = Space.S12
private const val HEAD_ROOM = 26
private const val BODY_ROOM = Space.S28
private const val NOTE_GAP = Space.S24
/** A long list of choices (Añadir app) at most this high, the focused one scrolled into view. */
private const val LIST_MAX_H = 720
/** The room at a long list's sides for the focused row's growth and halo, inside its fade's layer. */
private const val LIST_SIDE = Space.S16

/**
 * A choice of [GlassDialog]: its words, checked while it is the one in use, and a quiet word at its right; [danger], what
 * cannot be undone, in red (GlassMenu's DANGER: Cancelar then comes first and takes the focus, look.md 8). An action
 * (a card's menu, Valorar) says what it does with an [icon] before its words, as the page's buttons do (look.md 5).
 */
internal class DialogChoice(val label: String, val checked: Boolean = false, val hint: String? = null, val danger: Boolean = false,
                            val icon: ImageVector? = null)

/**
 * Nocte's dialog, a still moment: the page dimmed evenly behind it, a panel of the kit's one glass in the middle of the
 * screen ([dialogCard]),
 * 680 wide (820 when it says more: [sub], [body]), its title, a quieter line under it saying what a card's menu is about
 * ([eyebrow], as a page's facts sit under its name: never a line in capitals over it), what it decides ([sub]), the
 * choices ([focusAt] focused as it opens) and a line of help ([note]). More than [CHOICES_SHOWN] choices scroll. OK picks
 * ([onPick]) and closes; Back closes. It comes and goes as every panel ([Settles]): it fades in over the screen, which
 * dims under it, and fades out.
 * Ajustes' choices ([ChoiceDialog]) and a card's menu ([CardMenuHost]) are this one. [body] goes between what it decides
 * and its choices (Conectar Trakt's code), and [closing] closes it as Back does, from outside (Trakt connected).
 *
 * OK held on a card opens its menu: the key's repeats and its release come here after it, and a choice took
 * a repeat for a press of its own and clicked as the key was let go. So OK counts only from a press that
 * starts while the dialog shows ([fresh]).
 */
@Composable
internal fun GlassDialog(title: String, choices: List<DialogChoice>, focusAt: Int, onPick: (Int) -> Unit, onClose: () -> Unit,
                         eyebrow: String? = null, sub: String? = null, note: String? = null, closing: Boolean = false,
                         body: (@Composable () -> Unit)? = null) {
    val first = remember { FocusRequester() }
    val show = rememberSettling()
    var armed by remember { mutableStateOf(false) }
    fun leave() = show.leave(onClose)
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { first.requestFocus() }
    }
    LaunchedEffect(closing) { if (closing) leave() }
    Box(Modifier
        .fillMaxSize()
        .onPreviewKeyEvent { event ->
            if (!armed && isOk(event)) {
                if (fresh(event)) armed = true else return@onPreviewKeyEvent true
            }
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent show.leaving
            when {
                show.leaving -> true
                event.key == Key.Back -> {
                    leave()
                    true
                }
                event.key == Key.DirectionLeft || event.key == Key.DirectionRight -> true
                else -> false
            }
        }
        .focusGroup()) {
        StillMoment { Column(Modifier
            .align(Alignment.Center)
            .dialogCard(show, wide = body != null)) {
            DialogHead(title, eyebrow, sub)
            body?.let {
                // With no choices under it (Otra fecha's day, its own row in the body) the panel ends where it does
                Box(Modifier.padding(bottom = if (choices.isEmpty()) 0.dp else BODY_ROOM.dp)) { it() }
            }
            val focused = focusAt.coerceIn(0, (choices.size - 1).coerceAtLeast(0))
            // Añadir app may list many: the focused choice scrolls into view, the list [LIST_MAX_H] high at most, room over
            // and under it for the focused row's growth
            val scrolls = choices.size > CHOICES_SHOWN
            val scroll = rememberScrollState()
            if (choices.isNotEmpty()) Column(if (scrolls) {
                    // Past an end the rows fade, as in every list
                    Modifier.heightIn(max = LIST_MAX_H.dp).reachPast(LIST_SIDE.dp, 0.dp).fadingEdges(scroll).verticalScroll(scroll)
                        .padding(horizontal = LIST_SIDE.dp, vertical = Space.S4.dp)
                } else Modifier) {
                choices.forEachIndexed { index, choice ->
                    ChoiceRow(choice,
                        modifier = (if (index == focused) Modifier.focusRequester(first) else Modifier).focusProperties {
                            if (index == 0) up = FocusRequester.Cancel
                            if (index == choices.lastIndex) down = FocusRequester.Cancel
                        }) {
                        if (!show.leaving) {
                            onPick(index)
                            leave()
                        }
                    }
                }
            }
            note?.let { SmallNote(it, Modifier.padding(top = NOTE_GAP.dp), lines = Int.MAX_VALUE) }
        } }
    }
}

/** A dialog's panel: [wide] when it says more, settling over the screen as [show] has it ([Settles]). */
internal fun Modifier.dialogCard(show: Settling, wide: Boolean): Modifier = width((if (wide) DIALOG_WIDE else DIALOG_W).dp)
    .floats(show, PANEL_RADIUS.dp)
    // Stage 1's board 14: 40 over and at the sides, 28 under
    .padding(start = DIALOG_SIDE.dp, top = DIALOG_SIDE.dp, end = DIALOG_SIDE.dp, bottom = DIALOG_FOOT.dp)

/**
 * A dialog's head: its title, what it is about under it in the quiet tone, in sentence case ([eyebrow]: "Película · 2024 ·
 * 1 h 58 min", as a page's facts follow its name), and what it decides ([sub]), then the room before what follows; in the
 * dialog's column.
 */
@Composable
internal fun DialogHead(title: String, eyebrow: String? = null, sub: String? = null) {
    BasicText(title, style = Type.dialogTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
    // What it is about on the title's line's gap (a page's head's)
    eyebrow?.let { BasicText(it, Modifier.padding(top = PageGrid.LINE_GAP.dp), style = ABOUT, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    if (sub != null) BasicText(sub, Modifier.padding(top = SUB_GAP.dp, bottom = HEAD_ROOM.dp), style = Type.dialogLine)
    else Spacer(Modifier.height(HEAD_ROOM.dp))
}

/** What a dialog is about, under its title: a card's line (Type.cardLine), quiet, a size under a page's facts. */
private val ABOUT get() = Type.cardLine

/** OK, as the remote and a keyboard send it. */
private fun isOk(event: KeyEvent) = event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter

/** A press that began now: not a held key's repeat, nor a release. */
private fun fresh(event: KeyEvent) = event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0

/**
 * A choice of the dialog: the kit's row ([ListRow]) on the panel's own surface (board 22), its icon before its words, the
 * accent's with the focus; the one in use in the row's own chosen state; a quiet word at its right says more («← → en la
 * fila»: [HintText]). A [DialogChoice.danger] one says so in the danger's tone.
 */
@Composable
internal fun ChoiceRow(choice: DialogChoice, modifier: Modifier, onClick: () -> Unit) {
    val lit = rememberFocusGlide()
    ListRow(choice.label, onClick, modifier, onFocused = { lit.focus(it) }, glass = false, chosen = choice.checked, danger = choice.danger,
        leading = choice.icon?.let { icon ->
            { Icon(icon, { if (choice.danger) Ink.danger else lerp(Brisa.look.body, Brisa.accent, lit.value) }, CHOICE_ICON.dp) }
        },
        trailing = choice.hint?.let { hint ->
            { HintText(hint, Modifier.padding(start = Space.S16.dp).widthIn(max = HINT_MAX.dp)) }
        })
}
