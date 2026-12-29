package com.nocte.tv.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import com.nocte.tv.Tuning
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nocte.tv.ui.look.ROOM
import com.nocte.tv.ui.look.BUTTON_H
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.GROW_ROW
import com.nocte.tv.ui.look.StillMoment
import com.nocte.tv.ui.look.pageFade
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.Grow
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.GLASS_RADIUS
import com.nocte.tv.ui.look.PANEL_RADIUS
import com.nocte.tv.ui.look.chosenFrame
import com.nocte.tv.ui.look.cinemaSurface
import com.nocte.tv.ui.look.focusRise
import com.nocte.tv.ui.look.glass
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.HintWords
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.stillDim
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.vector.ImageVector
import com.nocte.tv.ui.look.bumps

/** A choice's height (GlassMenu.optionRow: 12.5 dp words, 10 dp above and below), the gap between, and the most shown. */
private const val CHOICE_H = BUTTON_H
private const val CHOICE_GAP = 2 * GROW_ROW + ROOM
private const val CHOICES_SHOWN = 7
/** An action's icon before its words, as an action pill's (look.md 5). */
private const val CHOICE_ICON = 28

/** The widest a choice's quiet word at its right runs (a city's region and country): its name keeps the rest. */
private const val HINT_MAX = 280
/** A choice's words in from its sides, after its icon, and its quiet word and check after its words; the check's size. */
private const val CHOICE_SIDE = Space.S28
private const val CHOICE_ICON_GAP = Space.S20
private const val CHOICE_PART_GAP = Space.S16
private const val CHECK = 24
/** The panel's widths (a dialog that says more is [DIALOG_WIDE]) and its words' room in from its edges. */
private const val DIALOG_W = 680
private const val DIALOG_WIDE = 820
private const val DIALOG_SIDE = Space.S40
private const val DIALOG_ROOM = Space.S32
/** The head's: what it decides under its title, and the room under the head; a body's under it; the note over its foot. */
private const val SUB_GAP = Space.S12
private const val HEAD_ROOM = Space.S28
private const val BODY_ROOM = Space.S28
private const val NOTE_GAP = Space.S24
/** A long list of choices (Añadir app) at most this high, the focused one scrolled into view. */
private const val LIST_MAX_H = 720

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
 * ([onPick]) and closes; Back closes. It comes and goes as every dialog ([DialogShow]): the darkening and the panel fade
 * in as the panel grows from [Motion.SHEET_FROM], and fade out.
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
    val show = rememberDialogShow()
    var armed by remember { mutableStateOf(false) }
    fun leave() = show.leave(onClose)
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { first.requestFocus() }
    }
    LaunchedEffect(closing) { if (closing) leave() }
    Box(Modifier
        .fillMaxSize()
        .dialogScrim(show)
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
            .dialogCard(show, wide = sub != null || body != null)) {
            DialogHead(title, eyebrow, sub)
            body?.let {
                Box(Modifier.padding(bottom = BODY_ROOM.dp)) { it() }
            }
            val focused = focusAt.coerceIn(0, (choices.size - 1).coerceAtLeast(0))
            // Añadir app may list many: the focused choice scrolls into view, the list [LIST_MAX_H] high at most, room over
            // and under it for the focused row's growth
            val scrolls = choices.size > CHOICES_SHOWN
            Column(verticalArrangement = Arrangement.spacedBy(CHOICE_GAP.dp),
                modifier = if (scrolls) {
                    Modifier.heightIn(max = LIST_MAX_H.dp).verticalScroll(rememberScrollState()).padding(vertical = (2 * GROW_ROW).dp)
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
            note?.let { DialogNote(it, Modifier.padding(top = NOTE_GAP.dp)) }
        } }
    }
}

/**
 * How a dialog comes and goes (look.md 9: a sheet opening): [shown] runs from 0 to 1 as it opens, the darkening and the
 * card fading in as the card grows from [Motion.SHEET_FROM] ([dialogScrim], [dialogCard]; no growth with Menos
 * animaciones), and back to 0 as it closes ([leave]), in Motion's fade. While it goes it takes no key ([leaving]).
 */
@Stable
internal class DialogShow(private val scope: CoroutineScope) {
    val shown = Animatable(0f)
    var leaving by mutableStateOf(false)
        private set

    /** The dialog fades out, then [onGone]: once, however often it is asked. */
    fun leave(onGone: () -> Unit) {
        if (leaving) return
        leaving = true
        scope.launch {
            shown.animateTo(0f, Motion.fade())
            onGone()
        }
    }
}

/** A dialog's [DialogShow], fading in as it is first composed. */
@Composable
internal fun rememberDialogShow(): DialogShow {
    val scope = rememberCoroutineScope()
    val show = remember { DialogShow(scope) }
    LaunchedEffect(show) { show.shown.animateTo(1f, Motion.fade()) }
    return show
}

/**
 * The page under a dialog, dimmed evenly as every still moment's ([stillDim]), the dialog's panel with it, as [show] has
 * it: the fade on their own draws, never a full-screen buffer ([pageFade]).
 */
internal fun Modifier.dialogScrim(show: DialogShow): Modifier = graphicsLayer {
    alpha = show.shown.value
    compositingStrategy = pageFade
}.stillDim()

/** A dialog's panel: [wide] when it says more, growing from [Motion.SHEET_FROM] as [show] comes. */
internal fun Modifier.dialogCard(show: DialogShow, wide: Boolean): Modifier = width((if (wide) DIALOG_WIDE else DIALOG_W).dp)
    .graphicsLayer {
        val grow = 1f - Motion.zoom(1f - Motion.SHEET_FROM) * (1f - show.shown.value)
        scaleX = grow
        scaleY = grow
        // Growing or going, the card is a layer of its own, drawn once at its size and grown as a whole: drawn live, its
        // words were drawn again at each frame's size, as Ajustes' sheet's were (the TV, 14 December 2026)
        if (grow < 1f && Tuning.on("sheetlayer")) compositingStrategy = CompositingStrategy.Offscreen
    }
    .glass(PANEL_RADIUS.dp)
    .padding(horizontal = DIALOG_SIDE.dp, vertical = DIALOG_ROOM.dp)

/**
 * A dialog's head: its title, what it is about under it in the quiet tone, in sentence case ([eyebrow]: "Película · 2024 ·
 * 1 h 58 min", as a page's facts follow its name), and what it decides ([sub]), then the room before what follows; in the
 * dialog's column.
 */
@Composable
internal fun DialogHead(title: String, eyebrow: String? = null, sub: String? = null) {
    BasicText(title, style = Type.sheetTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
    // What it is about on the title's line's gap (a page's head's)
    eyebrow?.let { BasicText(it, Modifier.padding(top = PageGrid.LINE_GAP.dp), style = ABOUT, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    if (sub != null) BasicText(sub, Modifier.padding(top = SUB_GAP.dp, bottom = HEAD_ROOM.dp), style = Type.plot)
    else Spacer(Modifier.height(HEAD_ROOM.dp))
}

/** What a dialog is about, under its title: a card's line (Type.cardLine), quiet, a size under a page's facts. */
private val ABOUT = Type.cardLine

/** A dialog's quiet line of help, or how a search goes. */
@Composable
internal fun DialogNote(text: String, modifier: Modifier = Modifier, lines: Int = Int.MAX_VALUE) {
    HintWords(text, modifier, style = Type.note, maxLines = lines)
}

/** OK, as the remote and a keyboard send it. */
private fun isOk(event: KeyEvent) = event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter

/** A press that began now: not a held key's repeat, nor a release. */
private fun fresh(event: KeyEvent) = event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0

/**
 * A choice of the dialog, one of a panel's rows as Ajustes' are ([SettingRowFace]): its words on the panel's glass, a
 * little dimmed; focused, it lifts a little, lighter, the theme's light glowing beneath it ([cinemaSurface]), the words
 * full. The one in use says so quietly, never as a second lit row: the kit's chosen frame ([chosenFrame]), fading as
 * the focus comes to it, and a white check; a quiet word at its right says more («← → en la fila», the remote's arrows
 * drawn as the kit's icons: [HintWords]). A [DialogChoice.danger] one says so in red words. No ring and no hairline.
 */
@Composable
internal fun ChoiceRow(choice: DialogChoice, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val lift = cinemaFocus(focused)
    Row(modifier
        .fillMaxWidth()
        .height(CHOICE_H.dp)
        .bumps()
        .onFocusChanged { focused = it.isFocused }
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
        .graphicsLayer { focusRise(lift.value, Grow.ROW) }
        .drawBehind {
            val radius = GLASS_RADIUS.dp.toPx()
            val p = lift.value
            cinemaSurface(radius, p)
            if (choice.checked) chosenFrame(radius, 1f - p)
        }
        .padding(horizontal = CHOICE_SIDE.dp), verticalAlignment = Alignment.CenterVertically) {
        val ink = if (choice.danger) DANGER else lerp(Look.Dark.body, Look.Dark.text, lift.value)
        choice.icon?.let { icon ->
            Image(rememberVectorPainter(icon), contentDescription = null, colorFilter = ColorFilter.tint(ink),
                modifier = Modifier.padding(end = CHOICE_ICON_GAP.dp).size(CHOICE_ICON.dp))
        }
        // A choice's words ([Type.chip]), red where it cannot be undone
        BasicText(choice.label, style = Type.chip.copy(color = ink), maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f))
        choice.hint?.let {
            Spacer(Modifier.width(CHOICE_PART_GAP.dp))
            HintWords(it, Modifier.widthIn(max = HINT_MAX.dp), style = Type.cardLine)
        }
        if (choice.checked) {
            Spacer(Modifier.width(CHOICE_PART_GAP.dp))
            Image(rememberVectorPainter(Icons.check), contentDescription = null,
                colorFilter = ColorFilter.tint(Look.Dark.text), modifier = Modifier.size(CHECK.dp))
        }
    }
}

/** The red of a choice that cannot be undone. */
private val DANGER = Ink.danger
