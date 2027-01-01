package com.nocte.tv.ui.look

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/*
 * A step of the first run (Brisa's board 26, drawn whole in native/docs/brisa/make.py's asistente()): a page on the ground,
 * with no rail and no clock. At its top the steps' bar ([StepBar]); at its left the words' column with what the step needs
 * and its buttons ([StepPage]); at its right what a phone's camera reads, in its card ([QrCard]); at its foot the keys, each
 * a cap, and what the focused piece is for ([StepFoot]).
 *
 * And the pieces of a code to type elsewhere, for every screen that shows one (board 14, and the household's change of 29
 * December 2026: its tiles were «fuera de lugar y poco estéticos»): its characters alone, large, over the bar of its life
 * ([StepCode]), and the phone's picture on its white square ([QrPicture]). Board pixels: a dp is a pixel of 1920x1080.
 */

/** A step's page's measures (asistente()'s). */
object StepGrid {
    /** The page's sides: the bar, the words and the keys at the left, the card and the note at the right. */
    const val SIDE = 128
    const val BAR_TOP = 104
    /** The words' first line, and the card's top beside it. */
    const val TOP = 268
    /** The words' column; beside a wide choice at its right ([CHOICE_W]) a narrower one; a body's lines keep to [BODY_W]. */
    const val WORDS_W = 760
    const val WORDS_BESIDE = 688
    const val BODY_W = 620
    /** Where nothing stands at its right a title runs on to here before it takes a second line. */
    const val WORDS_ALONE = 1196
    /** The column of a choice at the right (Bienvenida's look, Fuentes' switches): three of [VariantMini] in their card. */
    const val CHOICE_W = 3 * VARIANT_MINI_W + 2 * VARIANT_MINI_GAP + 2 * Space.S28
    /** From the body to what the step needs, and from there to its buttons; [tight] where the step holds a list. */
    const val NEEDS_GAP = 44
    const val BUTTONS_GAP = 52
    const val NEEDS_TIGHT = 30
    const val BUTTONS_TIGHT = 36
    const val BUTTON_GAP = 18
    /** The keys' line's foot. */
    const val FOOT = 56
    /** [StepCode]'s whole height with its bar and its words: what stands in its place while it comes is as high. */
    const val CODE_H = CODE_LINE + 2 * CODE_GAP + LIFE_H + CODE_NOTE_LINE
    /** The card at the right, and the phone's picture in it. */
    const val CARD_W = 420
    const val QR = 300
    /** Between two lines of a list a step tells ([StepLine]). */
    const val LINES_GAP = 16
}

/**
 * How many steps there are and which one is on: a pill a step, those behind in the accent, the current one long in the
 * words' first tone, the rest in the track's, and the count said after them ([words]). [steps]: whether each runs (with
 * Jellyfin off three are passed by); [at] the one on. As the step changes the long one slides on, and a step that no longer
 * runs closes up: laid out and drawn, never composed again.
 */
@Composable
fun StepBar(steps: List<Boolean>, at: Int, words: String, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val here: List<State<Float>> = steps.mapIndexed { index, runs ->
        key(index) { animateFloatAsState(if (runs) 1f else 0f, Motion.glide(Motion.PAGE_IN_MS), label = "step") }
    }
    val rank = steps.take(at).count { it }.toFloat()
    val place = remember { Animatable(rank) }
    LaunchedEffect(rank) { place.animateTo(rank, Motion.follow()) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier
            .layout { measurable, _ ->
                var wide = 0f
                stepsLaid(here, place.value) { _, width, share, _ -> wide += (width + STEP_GAP) * share }
                val placed = measurable.measure(Constraints.fixed(wide.dp.roundToPx(), STEP_H.dp.roundToPx()))
                layout(placed.width, placed.height) { placed.place(0, 0) }
            }
            .drawBehind {
                val accent = Brisa.accent
                val round = CornerRadius(size.height / 2)
                stepsLaid(here, place.value) { x, width, share, behind ->
                    val colour = if (behind > 0f) lerp(look.text, accent, behind.coerceAtMost(1f))
                        else lerp(look.text, look.track, (-behind).coerceAtMost(1f))
                    drawRoundRect(colour, topLeft = Offset(x.dp.toPx(), 0f), size = Size((width * share).dp.toPx(), size.height),
                        cornerRadius = round, alpha = share)
                }
            })
        BasicText(words, Modifier.padding(start = STEP_WORDS_GAP.dp), style = Type.note, maxLines = 1)
    }
}

/**
 * Each step's pill with the current one at [place]: where it starts, how wide it is, how much of it there is ([here]: a step
 * that does not run is none) and how far behind the current one it lies (1 and more is done, 0 is the current one).
 */
private inline fun stepsLaid(here: List<State<Float>>, place: Float, each: (x: Float, width: Float, share: Float, behind: Float) -> Unit) {
    var x = 0f
    var rank = 0f
    for (state in here) {
        val share = state.value
        val width = stepWidth(rank - place)
        if (share > .001f) each(x, width, share, place - rank)
        x += (width + STEP_GAP) * share
        rank += share
    }
}

/** A step's pill [ahead] steps from the current one: the current one long, growing as the place comes to it. */
internal fun stepWidth(ahead: Float): Float = STEP_W + (STEP_ON_W - STEP_W) * (1f - abs(ahead)).coerceIn(0f, 1f)

private const val STEP_W = 56
private const val STEP_ON_W = 120
private const val STEP_H = 8
private const val STEP_GAP = 10
/** The count after the last pill's own gap. */
private const val STEP_WORDS_GAP = 14

/** A step's page coming in: it settles into its place, as every panel ([falls]); a fade alone with Menos animaciones. */
@Composable
fun StepArrival(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize().appear()) { content() }

/**
 * A step's page: its [eyebrow] in the accent, or the [sign] of what went wrong in its place (board 28's); its [title], what
 * to do ([body]), what the step needs ([needs]: a code, a field, a list) and its [buttons]. [aside] stands at the right, level
 * with the words' first line: the phone's card, a choice. [words] how wide the words may run beside it; [tight] the closer gaps
 * of a step that holds a list.
 */
@Composable
fun StepPage(title: String, modifier: Modifier = Modifier, eyebrow: String? = null, sign: ImageVector? = null, body: String? = null,
             words: Int = StepGrid.WORDS_W, tight: Boolean = false, aside: (@Composable () -> Unit)? = null,
             buttons: (@Composable RowScope.() -> Unit)? = null, needs: (@Composable ColumnScope.() -> Unit)? = null) {
    Box(modifier.fillMaxSize()) {
        Column(Modifier.padding(start = StepGrid.SIDE.dp, top = StepGrid.TOP.dp, end = StepGrid.SIDE.dp)) {
            if (sign != null) {
                StateTile(sign)
                Spacer(Modifier.height(SIGN_GAP.dp))
            } else if (eyebrow != null) {
                Eyebrow(eyebrow, Modifier.lineBox(Type.titleEyebrow), title = true)
                Spacer(Modifier.height(WORDS_GAP.dp))
            }
            BasicText(title, Modifier.widthIn(max = (if (aside == null) StepGrid.WORDS_ALONE else words).dp).lineBox(Type.placeTitle),
                style = Type.placeTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (body != null) {
                BasicText(body, Modifier.padding(top = WORDS_GAP.dp).widthIn(max = StepGrid.BODY_W.dp), style = Type.emptyLine)
            }
            if (needs != null) {
                Column(Modifier.padding(top = (if (tight) StepGrid.NEEDS_TIGHT else StepGrid.NEEDS_GAP).dp).width(words.dp), content = needs)
            }
            if (buttons != null) {
                Row(Modifier.padding(top = (if (tight) StepGrid.BUTTONS_TIGHT else StepGrid.BUTTONS_GAP).dp).focusGroup(),
                    horizontalArrangement = Arrangement.spacedBy(StepGrid.BUTTON_GAP.dp), content = buttons)
            }
        }
        if (aside != null) {
            Box(Modifier.align(Alignment.TopEnd).padding(top = StepGrid.TOP.dp, end = StepGrid.SIDE.dp)) { aside() }
        }
    }
}

/**
 * A text's box as the board's CSS has it, for a [style] whose line is set shorter than the font's own height (a title's 48/52,
 * a figure's 220/198) or whose letters are set wide or close (an eyebrow, a code): as tall as its lines are, where Compose
 * gives the first line's top and the last one's foot the rest of that height back, so whatever stood under them came lower
 * than drawn (a page's body by 9, its code by 16); and beginning at its first letter, where Android puts half the tracking
 * before it (until 15, which trims a line's ends itself), so an eyebrow began 2 px after its title.
 */
internal fun Modifier.lineBox(style: TextStyle): Modifier = layout { measurable, constraints ->
    val placed = measurable.measure(constraints)
    val over = placed.height % ceil(style.lineHeight.toPx()).toInt()
    val before = if (Build.VERSION.SDK_INT >= 35 || !style.letterSpacing.isEm) 0
        else (style.letterSpacing.value * style.fontSize.toPx() / 2).roundToInt()
    layout(placed.width, placed.height - over) { placed.place(-before, -(over + 1) / 2) }
}

/** Between a page's eyebrow and its title, and its title and its body; between a sign and the title under it (board 28). */
private const val WORDS_GAP = 14
private const val SIGN_GAP = 26

/** The foot of a step's page: the kit's ([KeysFoot]) at the wizard's places. */
@Composable
fun StepFoot(keys: String, modifier: Modifier = Modifier, standing: String? = null) = KeysFoot(keys,
    modifier.padding(start = StepGrid.SIDE.dp, end = StepGrid.SIDE.dp, bottom = StepGrid.FOOT.dp - ((SettingsSheet.HELP - HINT_H) / 2).dp),
    standing)

/** A step's card at the page's right (asistente()'s): a surface, corners 24, what it holds in its middle or from its [start]. */
@Composable
fun StepCard(modifier: Modifier = Modifier, start: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier
        .width(StepGrid.CARD_W.dp)
        .drawBehind { surface(Brisa.look.surface, CARD_CORNER.dp.toPx()) }
        .padding(start = Space.S32.dp, top = Space.S40.dp, end = Space.S32.dp, bottom = CARD_FOOT.dp),
        horizontalAlignment = if (start) Alignment.Start else Alignment.CenterHorizontally, content = content)
}

private const val CARD_CORNER = 24
private const val CARD_FOOT = 34

/**
 * A line of a step that only tells (a key and whether it came, what the phone does, how each step went), in a row's words
 * (board 13) and with no row of its own, as nothing presses it: its [icon], its [name], what it is for or how it went ([line]),
 * and at its right how it stands ([state]). [done]: its icon in the accent, its state told in full with a tick.
 */
@Composable
fun StepLine(icon: ImageVector, name: String, line: String, modifier: Modifier = Modifier, state: String? = null, done: Boolean = false) {
    val look = LocalLook.current
    val style = remember(look) { inter(24, 640, look.text, line = 30) }
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(Space.S20.dp), Alignment.CenterVertically) {
        Icon(icon, { if (done) Brisa.accent else Brisa.look.meta }, 28.dp)
        Column(Modifier.weight(1f)) {
            BasicText(name, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(line, Modifier.padding(top = LINE_GAP.dp), style = Type.note, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (state != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.S8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (done) Icon(Icons.tick, { Brisa.accent }, 24.dp)
                BasicText(state, style = Type.rowNote, color = { if (done) Brisa.look.text else Brisa.look.meta }, maxLines = 1)
            }
        }
    }
}

private const val LINE_GAP = 2
