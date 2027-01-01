package com.nocte.tv.ui.look

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.nocte.tv.R
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Vesper Home's pieces with its own measurements (github.com/KC900/vesper-home: Copyright (c) 2026 Horizon Home Kit
 * contributors and Vesper Home contributors, MIT licence, assets/licenses/VesperHome-MIT.txt). Its sizes are its dp
 * on a 960-wide screen; ours are twice them on the Board's 1920. They come from its V.java (colours, focus, caps, the switch's colour), HomeActivity
 * (the spotlight's button and dots, the shelves' grid and cards, the dock), DetailsSheet (its pills, the credit pill,
 * the filter chips, the score, the poster tiles) and SettingsActivity (rows, switches, option chips, theme swatches,
 * section headings, the key hint).
 *
 * Each piece draws from its focus alone (p: 0 at rest, 1 focused). Its face is internal, so the PC shots' kit board can
 * draw it both ways side by side; its wrapper takes the focus and moves p as Vesper Home does, 160 ms, decelerating.
 * Vesper Home swaps a piece's background at once as it takes the focus; here the two crossfade over those 160 ms.
 */
object Cinema {
    /** The look's words, the ink on the primary fill, a piece's ground and its lines, the focus (Brisa's, as they draw). */
    val text: Color get() = Brisa.look.text
    val ink: Color get() = Brisa.look.onFill
    val line: Color get() = Brisa.look.line
    val edgeLight: Color get() = Brisa.look.chosenLine
    val focus: Color get() = Brisa.accent
    /** Text over artwork keeps a soft shadow (Vesper Home's setShadowLayer: 4 dp, 1 dp down, 70 % black). */
    val shadow = Shadow(Color(0xB3000000), Offset(0f, 2f), 8f)

    const val FOCUS_MS = 160

    /**
     * The screens' gutter, every page's left margin and right: a page's words and its rows' first cards. 56, the clock's and
     * the player's own margin ([PageGrid.RIGHT]), since 30 December 2026 (the household: «parece que existe el hueco del
     * antiguo riel»); the boards' 128 before, which had held the rail. Then the gap between cards; a ring's frame.
     */
    const val EDGE = 56
    const val GAP = Gaps.CARDS
    const val PAD = 6
    /** The width between the margins. */
    const val SHELF = 1920 - 2 * EDGE
    /**
     * A landscape card (tileW, tileH): five whole ones between the margins, 16:9; the next one peeks in the margin.
     * Vesper Home fits seven, which the household found far too small to read from the sofa (13 December 2026).
     */
    const val TILE_W = (SHELF - 4 * GAP) / 5
    const val TILE_H = TILE_W * 9 / 16
    /**
     * Seguir viendo's plates ([ContinueCard]), 32 apart: three whole ones between the margins and the next one peeking. The
     * boards' 520 stills with their words under them were «enormes» on the TV, and still too large at 384: the household
     * asked for the plate back, its words at the picture's right (30 December 2026).
     */
    const val CW_W = 540
    const val CW_H = 128
    const val CW_GAP = Gaps.CARDS

    /**
     * A row of cards whose boxes carry [PAD] each side for their ring ([StillCard], Inicio's posters): the room between two
     * boxes, so their pictures stand [Gaps.CARDS] apart, every row of cards alike (Brisa's boards).
     */
    val ROW_GAP get() = (Gaps.CARDS - 2 * PAD).dp

    /** Where such a row's first box starts, so its picture stands at [start] (the gutter), and as far from the other end. */
    fun rowPadding(start: Int = EDGE) = androidx.compose.foundation.layout.PaddingValues(horizontal = (start - PAD).dp)

}

/** A piece's focus, 0 to 1, on a spring without bounce settled in about [ms] (Vesper Home's 160; [Motion.settle]). */
@Composable
fun cinemaFocus(focused: Boolean, ms: Int = Cinema.FOCUS_MS): State<Float> =
    animateFloatAsState(if (focused) 1f else 0f, Motion.settle(ms), label = "cinema")

/**
 * How much rounder a focused piece's corners grow (Material 3 Expressive's shape morph at Nocte's restraint, the
 * roadmap's): a little, coming with the focus.
 */
const val FOCUS_MORPH = 0

/**
 * A piece's corner [radius] at its focus [p], its morph come in with it; in whole pixels, so its glass's shapes are made
 * a few times over a focus, not in every frame.
 */
fun Density.morphed(radius: Int, p: Float): Float = (radius + FOCUS_MORPH * p).dp.toPx().roundToInt().toFloat()

/** OK on a piece, and its long press when it has one; [onFocus] hears the focus come and go; at an edge, it bumps ([bumps]). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.press(onClick: () -> Unit, onLongClick: (() -> Unit)?, onFocus: (Boolean) -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    return bumps().onFocusChanged { onFocus(it.isFocused) }.then(
        if (onLongClick == null) Modifier.clickable(source, null, onClick = onClick)
        else Modifier.combinedClickable(source, null, onLongClick = onLongClick, onClick = onClick),
    )
}

/** A fill and a rim inside its edge (Android's GradientDrawable: the stroke within the bounds), faded by [alpha]. */
fun DrawScope.rimmed(fill: Color, radius: Float, rim: Color = Color.Transparent, line: Float = 0f, alpha: Float = 1f) {
    if (alpha <= .01f) return
    drawRoundRect(fill.copy(alpha = fill.alpha * alpha), cornerRadius = CornerRadius(radius))
    if (line > 0f && rim.alpha > 0f) innerRing(rim.copy(alpha = rim.alpha * alpha), radius, line)
}

/**
 * Nocte's focus on a piece of glass (a button, a chip, a tab), the premium sketch's frame of light: its edge lit, a sheen
 * across its corner ([focusEdge]) and the light's tight glow round it with a soft shadow ([focusGlow], kept outside the
 * piece as a shadow is), its glass lighter; faded in by [p]. The piece lifts and grows in its own layer ([focusRise]).
 */
fun DrawScope.cinemaGlass(radius: Float, p: Float, fill: Boolean = true) {
    if (p <= .01f) return
    focusGlow(FocusLight.color, p, radius = radius)
    if (fill) drawRoundRect(FOCUS_FILL, cornerRadius = CornerRadius(radius), alpha = p)
    focusEdge(p, radius)
}

/**
 * A row's or a choice's focus in a list (Ajustes, the panels, a menu): lit from within, the focused piece's fill inside
 * the accent's ring on its own edge, a soft halo under it ([focusGlow] at [ROW_GLOW]).
 */
fun DrawScope.cinemaSurface(radius: Float, p: Float) {
    if (p <= .01f) return
    focusGlow(FocusLight.color, p, ROW_GLOW, radius = radius)
    drawRoundRect(FOCUS_FILL, cornerRadius = CornerRadius(radius), alpha = p)
    focusEdge(p, radius, inside = true)
}

/**
 * A card's or a tile's focus, drawn over its picture in the [Cinema.PAD] round it: the frame of light, its glow and shadow
 * kept off the picture ([radius] the picture's corners and the pad), and its edge lit over the picture.
 */
fun DrawScope.cinemaRing(radius: Float, p: Float) {
    if (p <= .01f) return
    val pad = Cinema.PAD.dp.toPx()
    focusGlow(FocusLight.color, p, inset = pad, radius = radius)
    focusEdge(p, radius, inset = pad, gap = CARD_RING_GAP.dp.toPx())
}

/**
 * A small label, a group's or a section's eyebrow: Brisa's ([Type.eyebrow]), 780 in tracked capitals (+15 %), at [size]
 * (the household's sketches, 29 December 2026: «PARA VER», «SEGUIR VIENDO»). [tracking] is ignored.
 */
@Composable
fun Caps(text: String, size: Int, color: Color, modifier: Modifier = Modifier, shadow: Boolean = false, tracking: Float = 0f) {
    val style = inter(size, EYEBROW_WEIGHT, color, tracking = EYEBROW_TRACKING)
    BasicText(text.uppercase(java.util.Locale.ROOT), modifier, style = if (shadow) style.copy(shadow = Cinema.shadow) else style,
        maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** [Caps] in a colour read as it draws ([color]): a focus's glide redraws it alone. */
@Composable
fun Caps(text: String, size: Int, color: () -> Color, modifier: Modifier = Modifier, shadow: Boolean = false) {
    val style = inter(size, EYEBROW_WEIGHT, Cinema.text, tracking = EYEBROW_TRACKING)
    BasicText(text.uppercase(java.util.Locale.ROOT), modifier, style = if (shadow) style.copy(shadow = Cinema.shadow) else style,
        maxLines = 1, overflow = TextOverflow.Ellipsis, color = { color() })
}

/** An eyebrow's weight and tracking (Brisa's: 780, +15 %). */
private const val EYEBROW_WEIGHT = 780
private const val EYEBROW_TRACKING = .15f

/** A label's weight, between the words' and a title's. */
const val LABEL_WEIGHT = 650

/** A settings section's heading: its name at 25/650 (the sketches' «Tema», «Opciones»), its value at the right, quieter. */
@Composable
fun SectionHeading(title: String, value: String? = null, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth()) {
        BasicText(title, Modifier.weight(1f).alignByBaseline(), style = inter(25, LABEL_WEIGHT, Ink.full, tracking = -.01f),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (value != null) BasicText(value, Modifier.alignByBaseline(), style = inter(21, 500, Ink.mid), maxLines = 1)
    }
}

/**
 * An action, every screen's (look.md 5: an action says what it does with an icon and a word; the household, 13 December
 * 2026: «veo botones con solo iconos y otros con icono y texto»): DetailsSheet's pills, Reproducir, Tráiler, Mi lista,
 * Valorar… [primary] the first, a little lighter; [on] while its mark is given (Vista, a rating, Avísame, Mi lista), lighter
 * still and its words full; [danger], what cannot be undone, in red. On a page it is the main action alone ([ActionRow]), or an
 * answer to what is asked; the page's other actions are one [ButtonGroup].
 */
@Composable
fun ActionPill(label: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = false,
               on: Boolean = false, onLongClick: (() -> Unit)? = null, danger: Boolean = false, onFocused: (Boolean) -> Unit = {}) {
    val p = rememberFocusGlide()
    ActionPillFace(label, icon, primary, { p.value }, modifier.press(onClick, onLongClick) { p.focus(it); onFocused(it) }, on = on, danger = danger)
}

/** [ActionPill] at a still focus [p] (the kit's board). */
@Composable
internal fun ActionPillFace(label: String, icon: ImageVector?, primary: Boolean, p: Float, modifier: Modifier = Modifier,
                            on: Boolean = false) = ActionPillFace(label, icon, primary, { p }, modifier, on)

/**
 * An action pill's face, its focus [p] read only where it is drawn: a focus coming or going composes nothing again. In a
 * grid's cell ([LocalPillCell], PillGrid) it fills the cell, its icon and word centred, with less room at its sides.
 */
@Composable
internal fun ActionPillFace(label: String, icon: ImageVector?, primary: Boolean, p: () -> Float, modifier: Modifier = Modifier,
                            on: Boolean = false, danger: Boolean = false) {
    val look = LocalLook.current
    val cell = LocalPillCell.current
    // Brisa's button: a piece, its words full; the primary a solid light fill (white over Noche, ink over Día), the accent
    // the focus's alone; a mark given (Vista, a rating, Mi lista) its icon in the accent
    val ink: () -> Color = if (primary) ({ look.onFill }) else if (danger) ({ look.danger }) else ({ look.text })
    Row(modifier
        .graphicsLayer { focusRise(p(), Grow.PIECE) }
        .height(BUTTON_H.dp)
        .then(if (primary) Modifier.drawBehind {
            val focus = p()
            val r = BUTTON_RADIUS.dp.toPx()
            focusGlow(FocusLight.color, focus, radius = r)
            primaryButton(look, r)
            focusEdge(focus, r)
        } else Modifier.glass(BUTTON_RADIUS.dp).drawBehind {
            cinemaGlass(BUTTON_RADIUS.dp.toPx(), p())
        })
        .padding(start = (if (cell) PILL_CELL_SIDE else PILL_START).dp, end = (if (cell) PILL_CELL_SIDE else PILL_SIDE).dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)) {
        if (icon != null) Icon(icon, if (on && !primary) ({ FocusLight.color }) else ink, 28.dp)
        BasicText(label, style = Type.button, maxLines = 1, color = { ink() })
    }
}

/** Nocte's buttons: 70 high, their corners 14 (the premium sketch's .btn). */
const val BUTTON_H = 70
const val BUTTON_RADIUS = 14

/** The room at an action pill's sides (24 before its icon, 30 after its words), and in a grid's cell (PillGrid). */
private const val PILL_START = 24
private const val PILL_SIDE = 30
private const val PILL_CELL_SIDE = 16

/**
 * The primary button (Brisa's .btn.pri): its rest's shadow ([Lift.E1]; the focus lifts it), [Look.fill] and a fine light
 * along its top (white 55 %).
 */
internal fun DrawScope.primaryButton(look: Look, radius: Float) {
    lift(Lift.E1, radius)
    drawRoundRect(look.fill, cornerRadius = CornerRadius(radius))
    drawPath(GlassLight.topLine(size, radius, 1.dp.toPx()), PRIMARY_LINE)
}

private val PRIMARY_LINE = Color(0x8CFFFFFF)

/** [CreditPill] at a still focus [p] (the kit's board). */
@Composable
internal fun CreditPillFace(text: String, p: Float, modifier: Modifier = Modifier) = CreditPillFace(text, { p }, modifier)

/** A credit pill's face, its focus [p] read only where it is drawn: a focus coming or going composes nothing again. */
@Composable
internal fun CreditPillFace(text: String, p: () -> Float, modifier: Modifier = Modifier) {
    val ink = { Cinema.text }
    Row(modifier
        .graphicsLayer { focusRise(p(), Grow.PIECE) }
        .glass(GLASS_RADIUS.dp)
        .drawBehind { cinemaGlass(GLASS_RADIUS.dp.toPx(), p()) }
        .padding(start = 18.dp, end = 14.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Caps(text, 21, ink)
        // Where it goes: the kit's chevron, never a text arrow
        Spacer(Modifier.width(8.dp))
        Icon(Icons.chevron, ink, 18.dp)
    }
}

/**
 * A link among a page's words (Brisa's ficha, its stage 1 sketch: «Dirigida por Marta Ibáñez ›», «Leer más»): its words on
 * the ground, no piece of its own at rest; focused, the kit's frame of light round them, past them by [LINK_PAD_X] and
 * [LINK_PAD_Y] so they stay where they are. Its [content] reads the focus [p] only as it draws.
 */
@Composable
fun TextLink(onClick: () -> Unit, modifier: Modifier = Modifier, onFocused: (Boolean) -> Unit = {},
             content: @Composable RowScope.(p: () -> Float) -> Unit) {
    val p = rememberFocusGlide()
    Row(modifier
        .press(onClick, null) { p.focus(it); onFocused(it) }
        .drawBehind {
            inset(-LINK_PAD_X.dp.toPx(), -LINK_PAD_Y.dp.toPx()) { cinemaGlass(GLASS_RADIUS.dp.toPx(), p.value) }
        }, verticalAlignment = Alignment.CenterVertically) { content { p.value } }
}

/** «Dirigida por Marta Ibáñez ›»: [lead] quiet, [name] in the words' full tone, the kit's chevron; OK opens the person. */
@Composable
fun CreditLink(lead: String, name: String, onClick: () -> Unit, modifier: Modifier = Modifier,
               onFocused: (Boolean) -> Unit = {}) {
    TextLink(onClick, modifier, onFocused) { p ->
        BasicText(lead, style = Type.note, maxLines = 1)
        Spacer(Modifier.width(Space.S8.dp))
        BasicText(name, style = Type.chip, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = { lerp(Ink.high, Ink.full, p()) })
        Spacer(Modifier.width(Space.S4.dp))
        Icon(Icons.chevron, { lerp(Ink.mid, Ink.full, p()) }, LINK_CHEVRON.dp)
    }
}

/** «Leer más»: its words in the accent, as a title's eyebrow; OK opens the whole text. */
@Composable
fun MoreLink(words: String, onClick: () -> Unit, modifier: Modifier = Modifier, onFocused: (Boolean) -> Unit = {}) {
    TextLink(onClick, modifier, onFocused) {
        BasicText(words, style = Type.chip, maxLines = 1, color = { Brisa.accent })
    }
}

/** A link's frame past its words, and its chevron. */
private const val LINK_PAD_X = Space.S12
private const val LINK_PAD_Y = Space.S8
private const val LINK_CHEVRON = 20

/** The standard poster card from its poster's top to its line's foot, its line's room kept where it has none ([shelfCardHeight]). */
val POSTER_CARD_H = shelfCardHeight(CardShape.POSTER)

/**
 * The standard poster card where a poster has its words under it (look.md: Persona's rows, the ficha's Más como esta):
 * the one card ([ShelfCard]) at the poster's shape, its [name] and [line] under it. [card] goes on the poster, which
 * takes the focus (a row's RowFocus.card); [art] fills it.
 */
@Composable
fun PosterCard(name: String, line: String?, onClick: () -> Unit, modifier: Modifier = Modifier, card: Modifier = Modifier,
               onLongClick: (() -> Unit)? = null, onFocused: (Boolean) -> Unit = {}, art: @Composable BoxScope.() -> Unit) =
    ShelfCard(CardShape.POSTER, name, line, onClick, modifier, card, onLongClick, onFocused, art)

/**
 * The landscape card, the one piece for every 16:9 picture with words (Brisa's board 18: Seguir viendo, Ahora en directo,
 * a row of videos, Seguir jugando, an episode, a saga's film): its picture whole, [width] wide at 16:9 ([stillHeight]),
 * in the cards' corners ([CARD_RADIUS]) and finish ([cardRest], [cardRim]); how far along at its foot ([cardBar]), the
 * tick once [seen] ([seenMark]); under it, on the ground, its [name] and its [line] ([CardWords]: the name in the
 * words' tone, the line quieter, lit with the focus; [rich] a line with a part in white, an episode's «quedan»),
 * readable with the focus or without. Focused, a card's focus ([cinemaRing]): [CARD_ZOOM] larger, the accent's ring
 * round it, lifted in its halo, its words stepping down with its foot ([footDrop]). [chosen], the one in use among them
 * (the episode that plays): the kit's chosen frame round its picture, fading as the focus comes. [art] fills the picture
 * (a still, a channel's face, a game's screen; a title with none, its made cover) and what lies on it (a tag at its top
 * left, a service's mark at its top right).
 */
@Composable
fun StillCard(name: String, line: String?, onClick: () -> Unit, modifier: Modifier = Modifier, width: Int = Cinema.TILE_W,
              progress: Float = 0f, seen: Boolean = false, chosen: Boolean = false, rich: AnnotatedString? = null,
              ways: LineWays? = null, onLongClick: (() -> Unit)? = null, onFocused: (Boolean) -> Unit = {},
              art: @Composable BoxScope.() -> Unit) {
    val p = rememberFocusGlide()
    StillCardFace(name, line, progress, { p.value }, modifier.onTopWhileFocused(p).press(onClick, onLongClick) {
        p.focus(it)
        onFocused(it)
    }, width, seen, chosen, rich, ways, art)
}

/** [StillCardFace] at a still focus [p] (the kit's board). */
@Composable
internal fun StillCardFace(name: String, line: String?, progress: Float, p: Float, modifier: Modifier = Modifier,
                           width: Int = Cinema.TILE_W, seen: Boolean = false, art: @Composable BoxScope.() -> Unit) =
    StillCardFace(name, line, progress, { p }, modifier, width, seen, false, null, null, art)

/** A landscape card's face, its focus [p] read only where it is drawn: a focus coming or going composes nothing again. */
@Composable
internal fun StillCardFace(name: String, line: String?, progress: Float, p: () -> Float, modifier: Modifier, width: Int,
                           seen: Boolean, chosen: Boolean, rich: AnnotatedString?, ways: LineWays?,
                           art: @Composable BoxScope.() -> Unit) {
    val height = stillHeight(width)
    val side = CARD_ZOOM * width / 2f
    Column(modifier.width((width + 2 * Cinema.PAD).dp)) {
        Box(Modifier
            .size((width + 2 * Cinema.PAD).dp, (height + 2 * Cinema.PAD).dp)
            .graphicsLayer { focusRise(p(), Grow.CARD, side) }
            .drawWithContent {
                val focus = p()
                val pad = Cinema.PAD.dp.toPx()
                val r = CARD_RADIUS.dp.toPx()
                cardRest(r, focus, pad)
                drawContent()
                cinemaRing(r + pad, focus)
            }, contentAlignment = Alignment.Center) {
            Box(Modifier.size(width.dp, height.dp).picture(CARD_RADIUS.dp)) {
                art()
                Spacer(Modifier.matchParentSize().drawBehind {
                    val r = CARD_RADIUS.dp.toPx()
                    if (progress > 0f) cardBar(progress)
                    if (seen) seenMark()
                    if (chosen) chosenFrame(r, 1f - p())
                    cardRim(r)
                })
            }
        }
        Spacer(Modifier.height((CARD_WORDS_GAP - Cinema.PAD).dp))
        CardWords(name, line, p, Modifier
            .padding(horizontal = Cinema.PAD.dp)
            .zIndex(2f)
            .graphicsLayer { translationY = footDrop(p(), width, height, side).dp.toPx() }, rich, ways)
    }
}

/**
 * Seguir viendo's plate (the household, 30 December 2026: «me gustaba como eran antes, con el texto a la derecha, pero con
 * el estilo de Brisa»): a surface of Brisa's, its still at the left, whole at 16:9, with how far along at its foot, and at
 * its right its [name], in two lines at most, and its [line]. Focused, a card's focus: a little larger, the accent's ring
 * round it, lifted in its halo. [art] fills the still.
 */
@Composable
fun ContinueCard(name: String, line: String?, onClick: () -> Unit, modifier: Modifier = Modifier, progress: Float = 0f,
                 onLongClick: (() -> Unit)? = null, onFocused: (Boolean) -> Unit = {}, art: @Composable BoxScope.() -> Unit) {
    val p = rememberFocusGlide()
    ContinueCardFace(name, line, progress, { p.value }, modifier.onTopWhileFocused(p).press(onClick, onLongClick) {
        p.focus(it)
        onFocused(it)
    }, art)
}

/** Its face, the focus [p] read only where it is drawn: a focus coming or going composes nothing again. */
@Composable
internal fun ContinueCardFace(name: String, line: String?, progress: Float, p: () -> Float, modifier: Modifier = Modifier,
                              art: @Composable BoxScope.() -> Unit) {
    Box(modifier
        .size((Cinema.CW_W + 2 * Cinema.PAD).dp, (Cinema.CW_H + 2 * Cinema.PAD).dp)
        .graphicsLayer { focusRise(p(), Grow.CARD) }
        .drawWithContent {
            drawContent()
            cinemaRing((CARD_RADIUS + Cinema.PAD).dp.toPx(), p())
        }, contentAlignment = Alignment.Center) {
        Row(Modifier.size(Cinema.CW_W.dp, Cinema.CW_H.dp).glass(CARD_RADIUS.dp).padding(start = CW_IN.dp, end = Space.S20.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(stillWidth(Cinema.CW_H - 2 * CW_IN).dp, (Cinema.CW_H - 2 * CW_IN).dp).picture((CARD_RADIUS - CW_IN / 2).dp)) {
                art()
                Spacer(Modifier.matchParentSize().drawBehind { if (progress > 0f) cardBar(progress) })
            }
            Column(Modifier.padding(start = Space.S20.dp)) {
                BasicText(name, style = Type.cardName, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (line != null) BasicText(line, Modifier.padding(top = CW_LINE_GAP.dp), style = Type.cardLine, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, color = { lerp(Brisa.look.meta, Brisa.look.body, p()) })
            }
        }
    }
}

/** The plate's room round its still, and its line's gap under its name. */
private const val CW_IN = 12
private const val CW_LINE_GAP = 4

/** A still's width at [height]: 16:9. */
private fun stillWidth(height: Int): Int = height * 16 / 9

/** A landscape card's picture's height at [width]: 16:9. */
fun stillHeight(width: Int): Int = width * 9 / 16

/** A landscape card's whole height at [width]: its frame (its picture and the ring's room) and its words under it. */
fun stillCardHeight(width: Int): Int = stillHeight(width) + Cinema.PAD + CARD_WORDS_GAP + CARD_NAME_H + CARD_LINE_H

/**
 * How much larger a focused card grows (Brisa's .card: scale 1.06), whatever its width: a poster, a landscape card and
 * Seguir viendo's wide one alike.
 */
const val CARD_ZOOM = .06f

/**
 * How far a card's words step down at its focus [p] (Brisa's: they keep their gap under the grown picture), the picture
 * [w] x [h] grown [side] a side, in board pixels; none with Menos animaciones, whose focus does not grow.
 */
fun footDrop(p: Float, w: Int, h: Int, side: Float): Float = h * Motion.zoom(2f * side / w) / 2f * p

/** [DockTileFace] at a still focus [p] (the kit's shots). */
@Composable
internal fun DockTileFace(p: Float, modifier: Modifier = Modifier, art: @Composable BoxScope.() -> Unit) = DockTileFace({ p }, modifier, art)

/** A dock tile's face, its focus [p] read only where it is drawn: a walk along the dock composes no tile again. */
@Composable
internal fun DockTileFace(p: () -> Float, modifier: Modifier = Modifier, art: @Composable BoxScope.() -> Unit) {
    Box(modifier
        .size(88.dp)
        .graphicsLayer {
            val focus = p()
            focusRise(focus, Grow.PIECE)
        }
        .drawWithContent { drawContent(); cinemaRing(26.dp.toPx(), p()) }, contentAlignment = Alignment.Center) {
        // The picture dimmed at rest as a layer of its own, drawn once and laid down at its alpha: through the frame's
        // own buffer, each tile cost the TV a pass of its own in every frame Inicio drew, thirteen at rest (the TV's
        // trace, 14 December 2026: "alpha caused saveLayer 76x76"). The cap's two strokes take the alpha each
        Box(Modifier.size(76.dp).graphicsLayer {
            alpha = .82f + .18f * p()
            compositingStrategy = CompositingStrategy.Offscreen
        }.clip(RoundedCornerShape(20.dp)), content = art)
        Spacer(Modifier.size(76.dp).graphicsLayer {
            alpha = 1f - .6f * p()
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }.drawBehind {
            val r = 20.dp.toPx()
            drawRoundRect(DOCK_CAP, cornerRadius = CornerRadius(r))
            innerRing(Cinema.edgeLight, r, 1.5.dp.toPx())
        })
    }
}

/** Nocte's cards' and tiles' corners (the premium sketch's .tile). */
const val CARD_RADIUS = 16

/** The dock's tiles' cap, made once rather than as each tile is composed or drawn. */
private val DOCK_CAP = Brush.verticalGradient(listOf(Color(0x26FFFFFF), Color(0x05FFFFFF), Color(0x00FFFFFF), Color(0x10FFFFFF)))

/**
 * The line under the dock (HomeActivity.updateDockCaption): what is below («↓ Más de Lucía Prado», its arrow the cap:
 * [KeyCaps]), or the focused tile's name; [strong] with one.
 */
@Composable
fun DockCaption(text: String, strong: Boolean, modifier: Modifier = Modifier) {
    KeyCaps(text, modifier, words = if (strong) Brisa.look.text else Brisa.look.body)
}

/**
 * A row of a settings pane (the board «ajustes»): the kit's [ListRow] as a card set into the sheet, its name, what it is for
 * under it ([line]), and at its right what [trailing] draws with the row's focus (a value and its chevron, a [ChoiceValue], a
 * [Toggle]).
 */
@Composable
fun SettingRow(title: String, onClick: () -> Unit, modifier: Modifier = Modifier, line: String? = null, danger: Boolean = false,
               onLongClick: (() -> Unit)? = null, onFocused: (Boolean) -> Unit = {},
               trailing: @Composable RowScope.(() -> Float) -> Unit = {}) =
    ListRow(title, onClick, modifier, line, onLongClick, onFocused, danger = danger, inset = true, trailing = trailing)

/**
 * A row's value that Left and Right change in place: the value and its chevron, as every row's; with the row's focus [p]
 * (read as they draw) the chevron back fades in before it, so the row reads as one to step through.
 */
@Composable
fun ChoiceValue(text: String, p: () -> Float, modifier: Modifier = Modifier) {
    Row(modifier.padding(start = 28.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.chevronLeft, { Ink.full.copy(alpha = p()) }, 26.dp, Modifier.padding(end = 10.dp))
        BasicText(text, Modifier.weight(1f, fill = false), style = VALUE_WORDS, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = { lerp(Ink.mid, Ink.full, p()) })
        Icon(Icons.chevron, { lerp(Ink.low, Ink.full, p()) }, 26.dp, Modifier.padding(start = 10.dp))
    }
}

/**
 * A switch, every on/off row's at its right (Ajustes, Mis servicios, the player's soundbar, Panel rápido's tiles, Reposo's
 * effects; the household, 29 December 2026: «me gustaba tener switches visuales»): Brisa's, a pill 66 x 36 and a round
 * knob (an indicator: one of the few circles). On, the accent's fill and a white knob at the right; off, the track inside
 * its line and the knob quiet at the left; the knob crossing as a focus moves ([Cinema.FOCUS_MS], decelerating).
 */
@Composable
fun Toggle(on: Boolean, modifier: Modifier = Modifier) {
    val k by animateFloatAsState(if (on) 1f else 0f, Motion.fade(Cinema.FOCUS_MS), label = "toggle")
    Spacer(modifier.padding(start = 24.dp).size(66.dp, 36.dp).drawBehind {
        val look = Brisa.look
        val r = size.height / 2
        drawRoundRect(look.track, cornerRadius = CornerRadius(r), alpha = 1f - k)
        innerRing(look.trackLine.copy(alpha = 1f - k), r, 2.dp.toPx())
        drawRoundRect(FocusLight.color, cornerRadius = CornerRadius(r), alpha = k)
        val knob = (24f + 2f * k).dp.toPx()
        val x = (6f + 28f * k).dp.toPx()
        val centre = Offset(x + knob / 2, size.height / 2)
        if (k > .01f) drawCircle(Color.Black.copy(alpha = .3f * k), knob / 2, centre.copy(y = centre.y + 1.dp.toPx()))
        drawCircle(lerp(look.knob, Color.White, k), knob / 2, centre)
    })
}

/**
 * A variant as a small screen (Ajustes › Pantalla y aspecto, the wizard; the board «ajustes»): Inicio itself in it, its
 * board's own picture (Según la hora half one and half the other, cut on a slant); its
 * icon and name under it, and the chosen one's quiet frame and the accent's tick ([chosenFrame]). Focused, a card's ring.
 */
@Composable
fun VariantMini(choice: VariantChoice, label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
                onFocused: (Boolean) -> Unit = {}) {
    val p = rememberFocusGlide()
    VariantMiniFace(choice, label, selected, { p.value }, modifier.press(onClick, null) { p.focus(it); onFocused(it) })
}

/** [VariantMini] at a still focus [p] (the kit's board). */
@Composable
internal fun VariantMiniFace(choice: VariantChoice, label: String, selected: Boolean, p: Float, modifier: Modifier = Modifier) =
    VariantMiniFace(choice, label, selected, { p }, modifier)

/** A variant's miniature, its focus [p] read only where it is drawn: a focus coming or going composes nothing again. */
@Composable
internal fun VariantMiniFace(choice: VariantChoice, label: String, selected: Boolean, p: () -> Float,
                             modifier: Modifier = Modifier) {
    val night = ImageBitmap.imageResource(R.drawable.variant_night)
    val day = ImageBitmap.imageResource(R.drawable.variant_day)
    val icon = when (choice) {
        VariantChoice.NOCHE -> Icons.moon
        VariantChoice.DIA -> Icons.sun
        VariantChoice.HORA -> Icons.clock
    }
    MiniFace(label, icon, selected, p, modifier) { r ->
        when (choice) {
            VariantChoice.NOCHE -> miniScreen(night, r)
            VariantChoice.DIA -> miniScreen(day, r)
            VariantChoice.HORA -> {
                miniScreen(night, r)
                val slant = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width * .58f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width, size.height)
                    lineTo(size.width * .42f, size.height)
                    close()
                }
                clipPath(slant) { miniScreen(day, r) }
            }
        }
    }
}

/** One of the desktop's grounds to choose, as [VariantMini]: its small [picture] (its place kept until it is read) and its name. */
@Composable
fun GroundMini(picture: ImageBitmap?, label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = rememberFocusGlide()
    MiniFace(label, null, selected, { p.value }, modifier.press(onClick, null) { p.focus(it) }) { r ->
        if (picture != null) miniScreen(picture, r) else drawRoundRect(Brisa.look.surface, cornerRadius = CornerRadius(r))
    }
}

/** A small screen to choose: what [screen] draws, its corners given, its ring and the chosen one's frame; its [icon] and name under it. */
@Composable
private fun MiniFace(label: String, icon: ImageVector?, selected: Boolean, p: () -> Float, modifier: Modifier, screen: DrawScope.(Float) -> Unit) {
    Column(modifier.width(VARIANT_MINI_W.dp)) {
        Spacer(Modifier
            .graphicsLayer { focusRise(p(), Grow.CARD) }
            .size(VARIANT_MINI_W.dp, VARIANT_MINI_H.dp)
            .drawBehind {
                val r = MINI_RADIUS.dp.toPx()
                val focus = p()
                focusGlow(FocusLight.color, focus, radius = r)
                lift(Lift.E1, r)
                screen(r)
                // The chosen one's frame, round the picture and never over it (the board's 2 px)
                if (selected && focus < 1f) {
                    val line = CHOSEN_RING.dp.toPx()
                    drawRoundRect(Brisa.look.chosenLine, Offset(-line / 2, -line / 2), Size(size.width + line, size.height + line),
                        CornerRadius(r + line / 2), Stroke(line), alpha = 1f - focus)
                }
                focusEdge(focus, r, gap = CARD_RING_GAP.dp.toPx())
            })
        Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Icon(icon, Brisa.look.body, 24.dp)
            BasicText(label, Modifier.padding(start = if (icon != null) 10.dp else 0.dp).weight(1f), style = Type.cardName, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            if (selected) Icon(Icons.tick, { FocusLight.color }, 22.dp)
        }
    }
}

/** A variant's small screen: Inicio's [picture], its corners [radius], a hairline round it. */
private fun DrawScope.miniScreen(picture: ImageBitmap, radius: Float) {
    clipPath(Path().apply { addRoundRect(roundRect(Offset.Zero, size, radius)) }) {
        drawImage(picture, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Medium)
    }
    drawRoundRect(Brisa.look.edge, cornerRadius = CornerRadius(radius), style = Stroke(1.dp.toPx()))
}

private const val CHOSEN_RING = 2

/** A variant's preview: three to a line in Ajustes' pane, 16:9. */
const val VARIANT_MINI_W = 272
const val VARIANT_MINI_H = 153
const val VARIANT_MINI_GAP = Gaps.CARDS
private const val MINI_RADIUS = 14

/**
 * Vesper Home's nudge (HomeActivity.nudge): Left on a row's [first] card or Right on its [last] keeps the focus in the
 * row and bumps the card 6 dp that way and back, instead of leaving the row; every other edge bumps through the root
 * ([edgeBumps]). Menos animaciones
 * keeps the stop, not the bump.
 */
fun Modifier.nudge(first: Boolean, last: Boolean): Modifier = composed {
    val shift = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val right = event.key == Key.DirectionRight
        if (!(right && last || event.key == Key.DirectionLeft && first)) return@onPreviewKeyEvent false
        if (Motion.moves > 0f) scope.launch {
            shift.animateTo(if (right) 6f else -6f, tween(70, easing = Motion.Decelerate))
            shift.animateTo(0f, tween(140, easing = Motion.Decelerate))
        }
        true
    }.graphicsLayer { translationX = shift.value.dp.toPx() }
}
