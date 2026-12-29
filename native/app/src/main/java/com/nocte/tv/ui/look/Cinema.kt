package com.nocte.tv.ui.look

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.nocte.tv.R
import com.nocte.tv.Tuning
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
    /** V.java's colours: the text, the ink on a light fill, the glass and its lines, the focus ring. */
    val text = Color(0xFFF4F5F7)
    val ink = Color(0xFF111318)
    val glass = Color(0x14FFFFFF)
    val glassStrong = Color(0x1FFFFFFF)
    val line = Color(0x29FFFFFF)
    val hairline = Color(0x1AFFFFFF)
    val edgeLight = Color(0x3DFFFFFF)
    val focus = Color(0xE6F7F8FA)
    /** "● LIVE" (HomeActivity's red) and the Live TV tile's own. */
    val live = Color(0xFFFF6B6B)
    val liveTile = Color(0xFFFF7A7A)
    /** What dims Home under a modal sheet (DetailsSheet's overlay). */
    val overlay = Color(0xC205070C)
    /** Continue watching's dark grey-blue glass, at rest and focused (HomeActivity: CW_GLASS, CW_GLASS_FOCUS). */
    val cwGlass = Color(0xB81A1F2B)
    val cwGlassFocus = Color(0xD12E3444)
    /** Text over artwork keeps a soft shadow (Vesper Home's setShadowLayer: 4 dp, 1 dp down, 70 % black). */
    val shadow = Shadow(Color(0xB3000000), Offset(0f, 2f), 8f)
    /** Large words over artwork (the spotlight's title): wider and deeper, 5 px down. */
    val titleShadow = Shadow(Color(0xBF000000), Offset(0f, 5f), 24f)
    /** The corner's time and weather over artwork: soft and wide (the sketch's .corner). */
    val cornerShadow = Shadow(Color(0x8C000000), Offset(0f, 2f), 18f)

    const val FOCUS_MS = 160
    /** A fade's time: Motion's, one for every screen (look.md, rule 9). */
    const val FADE_MS = Motion.FADE_MS
    /**
     * The old zoom with the focus, a share of a piece's size: a screen still reading it moves to [Grow] (focusRise), a
     * fixed number of pixels a side whatever the piece's size (look.md 6).
     */
    const val ZOOM = .10f

    /**
     * The screens' gutter, every page's left margin and right: 160, 48 past Nocte's rail (TopMenu's Rail.W, 112) since the
     * rail came on 28 December 2026 (Vesper Home's 128 until then); the gap between cards; a ring's frame.
     */
    const val EDGE = 160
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
    /** A Continue watching card (cwW): three whole ones between the margins (Vesper Home's four were as small). */
    const val CW_W = (SHELF - 2 * GAP) / 3
    const val CW_H = 144

    /**
     * V.switchOn: the fill of a switch that is on. The accent made vivid; for a white or grey accent the theme's; and when
     * that is grey too (Mono), the accent itself, Mono's light grey: Vesper Home's Ember orange there read as another
     * theme's (the household, 14 December 2026: «el switch del tema mono se queda en ember»). On, its dark knob on the
     * light fill still tells it from off, a light knob in an empty rim.
     */
    fun switchOn(accent: Color, theme: Color): Color = when {
        colourful(accent) -> vivid(accent)
        colourful(theme) -> vivid(theme)
        else -> accent.copy(alpha = 1f)
    }

    /** Has a colour to speak of, not a white or a grey (V.colourful): HSV saturation at least 0.1. */
    private fun colourful(c: Color): Boolean {
        val max = maxOf(c.red, c.green, c.blue)
        return max > 0f && max - minOf(c.red, c.green, c.blue) >= .1f * max
    }

    /** The same hue at least 45 % saturated and 85 % bright, opaque (V.vivid). */
    private fun vivid(c: Color): Color {
        var r = c.red
        var g = c.green
        var b = c.blue
        var max = maxOf(r, g, b)
        // Only a colour with some colour comes here (colourful): never black
        if (max <= 0f) return c
        if (max < .85f) {
            val f = .85f / max
            r *= f; g *= f; b *= f
            max = .85f
        }
        val min = minOf(r, g, b)
        if (max - min < .45f * max && max > min) {
            val k = .45f * max / (max - min)
            r = max - (max - r) * k; g = max - (max - g) * k; b = max - (max - b) * k
        }
        return Color(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f))
    }
}

/** A piece's focus, 0 to 1, on a spring without bounce settled in about [ms] (Vesper Home's 160; [Motion.settle]). */
@Composable
fun cinemaFocus(focused: Boolean, ms: Int = Cinema.FOCUS_MS): State<Float> =
    animateFloatAsState(if (focused) 1f else 0f, Motion.settle(ms), label = "cinema")

/**
 * How much rounder a focused piece's corners grow (Material 3 Expressive's shape morph at Nocte's restraint, the
 * roadmap's): a little, coming with the focus.
 */
const val FOCUS_MORPH = 4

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
 * A piece's focus inside a container (a group's button on its strip, the status corner's pieces on theirs): its glass and
 * its lit edge on [light], a rectangle inside the piece's own box ([insideLight]), and nothing cast round it, no growth,
 * no morph: it never crosses the container's edge, and its corners stay concentric with the container's (look.md 5,
 * pieces inside; the household, 29 December 2026: «el marco de enfoque queda descuadrado y con bordes raros»). A
 * standalone piece keeps [cinemaGlass], its own 4 px out and 4 rounder.
 */
fun DrawScope.insideGlass(light: RoundRect, p: Float) {
    if (p <= .01f) return
    val r = light.topLeftCornerRadius.x
    inset(light.left, light.top, size.width - light.right, size.height - light.bottom) {
        drawRoundRect(FOCUS_FILL, cornerRadius = CornerRadius(r), alpha = p)
        focusEdge(p, r)
    }
}

/**
 * Where a piece inside a container draws its light ([insideGlass]) and a set one's: its box from [left] to [right] in a
 * container [height] high, in by [inset] on every side, its corners the container's [radius] less the inset, so they
 * are concentric with it. Two lit neighbours stay twice the inset apart. In pixels; pure, so a test reads it.
 */
fun insideLight(left: Float, right: Float, height: Float, inset: Float, radius: Float): RoundRect =
    RoundRect(left + inset, inset, right - inset, height - inset, CornerRadius((radius - inset).coerceAtLeast(0f)))

/** A row's or a choice's focus in a list (Ajustes, the panels): [cinemaGlass]'s, its glow softer, the rows standing close. */
fun DrawScope.cinemaSurface(radius: Float, p: Float) {
    if (p <= .01f) return
    focusGlow(FocusLight.color, p, ROW_GLOW, radius = radius)
    drawRoundRect(FOCUS_FILL, cornerRadius = CornerRadius(radius), alpha = p)
    focusEdge(p, radius)
}

/**
 * A card's or a tile's focus, drawn over its picture in the [Cinema.PAD] round it: the frame of light, its glow and shadow
 * kept off the picture ([radius] the picture's corners and the pad), and its edge lit over the picture.
 */
fun DrawScope.cinemaRing(radius: Float, p: Float) {
    if (p <= .01f) return
    val pad = Cinema.PAD.dp.toPx()
    focusGlow(FocusLight.color, p, inset = pad, radius = radius)
    focusEdge(p, radius, inset = pad)
}

/**
 * A small label, a row's or a section's heading: Nocte's are sentence case, never tracked capitals (the household's
 * sketches, 28 December 2026). The name stays for the screens that call it; [tracking] is ignored.
 */
@Composable
fun Caps(text: String, size: Int, color: Color, modifier: Modifier = Modifier, shadow: Boolean = false, tracking: Float = 0f) {
    val style = inter(size, LABEL_WEIGHT, color, tracking = -.005f)
    BasicText(text, modifier, style = if (shadow) style.copy(shadow = Cinema.shadow) else style, maxLines = 1,
        overflow = TextOverflow.Ellipsis)
}

/** [Caps] in a colour read as it draws ([color]): a focus's glide redraws it alone. */
@Composable
fun Caps(text: String, size: Int, color: () -> Color, modifier: Modifier = Modifier, shadow: Boolean = false) {
    val style = inter(size, LABEL_WEIGHT, Cinema.text, tracking = -.005f)
    BasicText(text, modifier, style = if (shadow) style.copy(shadow = Cinema.shadow) else style, maxLines = 1,
        overflow = TextOverflow.Ellipsis, color = { color() })
}

/** A label's weight, between the words' and a title's. */
const val LABEL_WEIGHT = 650

/** A settings section's heading: its name at 25/650 (the sketches' «Tema», «Opciones»), its value at the right, quieter. */
@Composable
fun SectionHeading(title: String, value: String? = null, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth()) {
        BasicText(title, Modifier.weight(1f).alignByBaseline(), style = inter(25, LABEL_WEIGHT, Look.Dark.text, tracking = -.01f),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (value != null) BasicText(value, Modifier.alignByBaseline(), style = inter(21, 500, Look.Dark.meta), maxLines = 1)
    }
}

/**
 * The spotlight's page dots (HomeActivity.updateSpotDots): a circle for each pick, the current one a pill, its fill running
 * from the left as the carousel's wait runs ([run], 0 to 1, read only where it is drawn; 1 where it does not move).
 * Vesper Home draws seven at most and puts two picks on one dot past seven: the TV's eight picks shared the first one,
 * which seemed not to move on (the user, 13 December 2026). Past [SpotDotsWindow.MOST], a window of them follows the
 * pick, the dot at an edge with more beyond it smaller.
 */
@Composable
fun SpotDots(count: Int, index: Int, modifier: Modifier = Modifier, run: () -> Float = { 1f }) {
    if (count < 2) return
    val window = SpotDotsWindow.of(count, index)
    // The fill each dot had as its pick was left, kept as it shrinks and fades: one left by hand halfway went whole for its
    // fade, a flash (28 December 2026). Read without composing again at each step of the fill
    val left = remember { HashMap<Int, Float>() }
    val was = remember { intArrayOf(index) }
    if (was[0] != index) {
        left[was[0]] = Snapshot.withoutReadObservation { run() }.coerceIn(0f, 1f)
        left.remove(index)
        was[0] = index
    }
    // A layer of their own (the bench's "dotlayer" off: none): a step of the fill marks their few pixels to draw again, not
    // all the node they would lie in
    Row(modifier.then(if (Tuning.on("dotlayer")) Modifier.graphicsLayer {} else Modifier),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        for (pick in window) {
            val on by animateFloatAsState(if (pick == index) 1f else 0f, tween(Cinema.FADE_MS, easing = Motion.Decelerate), label = "dot")
            val side = if (SpotDotsWindow.edge(window, count, pick)) 7 else 10
            Spacer(Modifier
                .width((side + 44 * on).dp)
                .height(side.dp)
                .drawBehind {
                    // Indicators are circles and a bar that runs is a pill (the household, 29 December 2026): the waiting
                    // ones quiet circles, the picked one a pill whose fill runs over its fainter track, its round end
                    // drawn smooth wherever a frame puts it, a fraction of a pixel at a time. Nothing made as it draws
                    val track = if (on > 0f) lerp(DOT_REST, DOT_TRACK, on) else DOT_REST
                    val filled = when {
                        on <= 0f -> 0f
                        pick == index -> run()
                        else -> left[pick] ?: 1f
                    }
                    // White, never the light, which is the focus's and the main action's (the household, 28 December 2026)
                    pillBar(filled, track, Color.White.copy(alpha = on))
                })
        }
    }
}

/** The carousel's dots at rest, and the picked one's track under its fill. */
/** The dots (the premium sketch's): white 28 % waiting, the picked one's track 22 % under its fill of light. */
private val DOT_REST = Color(0x47FFFFFF)
private val DOT_TRACK = Color(0x38FFFFFF)

/** Which picks [SpotDots] draws a dot for. */
object SpotDotsWindow {
    /** Inicio's carousel holds eight picks and Para esta noche: one dot each, and room to spare. */
    const val MOST = 9

    /** The picks with a dot: every one, or [MOST] around [index], the pick in their middle where it can be. */
    fun of(count: Int, index: Int): IntRange {
        val shown = minOf(count, MOST)
        val first = (index - shown / 2).coerceIn(0, count - shown)
        return first until first + shown
    }

    /** Whether [pick]'s dot is at an edge of [window] with more picks beyond it. */
    fun edge(window: IntRange, count: Int, pick: Int): Boolean =
        pick == window.first && window.first > 0 || pick == window.last && window.last < count - 1
}

/**
 * An action, every screen's (look.md 5: an action says what it does with an icon and a word; the household, 13 December
 * 2026: «veo botones con solo iconos y otros con icono y texto»): DetailsSheet's pills, Reproducir, Tráiler, Mi lista,
 * Valorar… [primary] the first, a little lighter; [on] while its mark is given (Vista, a rating, Avísame, Mi lista), lighter
 * still and its words full. The music's controls show their icon alone, the same rounded square ([IconAction]).
 */
@Composable
fun ActionPill(label: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = false,
               on: Boolean = false, onLongClick: (() -> Unit)? = null, onFocused: (Boolean) -> Unit = {}) {
    var focused by remember { mutableStateOf(false) }
    val p = cinemaFocus(focused)
    ActionPillFace(label, icon, primary, { p.value }, modifier.press(onClick, onLongClick) { focused = it; onFocused(it) }, on = on)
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
                            on: Boolean = false) {
    val look = LocalLook.current
    val cell = LocalPillCell.current
    // The primary lit by the light and its words dark; the others on smoked glass, their words full with the focus, and
    // the icon of a mark given (Vista, a rating, Mi lista) in the light
    val ink: () -> Color = if (primary) ({ look.onLight }) else ({ lerp(Cinema.text.copy(alpha = .86f), Cinema.text, p()) })
    val lit = remember(look.accent) { primaryFill(look.accent) }
    Row(modifier
        .graphicsLayer { focusRise(p(), Grow.PIECE) }
        .height(BUTTON_H.dp)
        // The focus is every glass piece's (cinemaGlass); the primary, lit already, takes no lighter fill
        .then(if (primary) Modifier.drawBehind {
            val focus = p()
            val r = morphed(BUTTON_RADIUS, focus)
            primaryButton(lit, r)
            cinemaGlass(r, focus, fill = false)
        } else Modifier.glass(BUTTON_RADIUS.dp, morph = p).drawBehind {
            val focus = p()
            cinemaGlass(morphed(BUTTON_RADIUS, focus), focus)
        })
        .padding(horizontal = (if (cell) PILL_CELL_SIDE else PILL_SIDE).dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
        if (icon != null) Icon(icon, ink, 26.dp)
        BasicText(label, style = inter(24, 700, Cinema.text, tracking = -.01f), maxLines = 1, color = { ink() })
    }
}

/** Nocte's buttons: 70 high, their corners 14 (the premium sketch's .btn). */
const val BUTTON_H = 70
const val BUTTON_RADIUS = 14

/** The room at an action pill's sides, and in a grid's cell (PillGrid), where the cell's width sets the pill's. */
private const val PILL_SIDE = 30
private const val PILL_CELL_SIDE = 16

/**
 * The primary button's fill (the premium sketch's .btn.primary): from a warm white at its top through the light at 55 %
 * to the light a little darker at its foot (Penumbra's #e2cba3 under its #f1dfbf).
 */
internal fun primaryFill(light: Color): Brush = Brush.verticalGradient(
    0f to Color(0xFFFFF7E8), .55f to light, 1f to Color(light.red * .938f, light.green * .910f, light.blue * .853f))

/**
 * The primary button: its contact at rest as every piece's ([restDepth]; the focus lifts it), its [fill], a fine line of
 * light along its top (white 90 %).
 */
internal fun DrawScope.primaryButton(fill: Brush, radius: Float) {
    restDepth(radius)
    drawRoundRect(fill, cornerRadius = CornerRadius(radius))
    drawPath(GlassLight.topLine(size, radius, 1.dp.toPx()), PRIMARY_LINE)
}

private val PRIMARY_LINE = Color(0xE6FFFFFF)

/** A credit over a sheet's logo, its director's (DetailsSheet's credit pill): OK opens the person. */
@Composable
fun CreditPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, onFocused: (Boolean) -> Unit = {}) {
    var focused by remember { mutableStateOf(false) }
    val p = cinemaFocus(focused)
    CreditPillFace(text, { p.value }, modifier.press(onClick, null) { focused = it; onFocused(it) })
}

/** [CreditPill] at a still focus [p] (the kit's board). */
@Composable
internal fun CreditPillFace(text: String, p: Float, modifier: Modifier = Modifier) = CreditPillFace(text, { p }, modifier)

/** A credit pill's face, its focus [p] read only where it is drawn: a focus coming or going composes nothing again. */
@Composable
internal fun CreditPillFace(text: String, p: () -> Float, modifier: Modifier = Modifier) {
    val ink = { lerp(Cinema.text.copy(alpha = .86f), Cinema.text, p()) }
    Row(modifier
        .graphicsLayer { focusRise(p(), Grow.PIECE) }
        .drawBehind {
            val focus = p()
            val r = minOf(GLASS_RADIUS.dp.toPx(), size.height / 2)
            drawRoundRect(TAG_FILL, cornerRadius = CornerRadius(r), alpha = 1f - focus)
            cinemaGlass(r, focus)
        }
        .padding(start = 18.dp, end = 14.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Caps(text, 21, ink)
        // Where it goes: the kit's chevron, never a text arrow
        Spacer(Modifier.width(8.dp))
        Icon(Icons.chevron, ink, 18.dp)
    }
}

/** The thin line between a sheet's parts (DetailsSheet's divider). */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Spacer(modifier.fillMaxWidth().height(2.dp).background(Color(0x22FFFFFF)))
}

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

/** [PosterCard] drawn as the focus [p] would have it (the kit's board). */
@Composable
internal fun PosterCardFace(name: String, line: String?, p: Float, art: @Composable BoxScope.() -> Unit) {
    val shape = CardShape.POSTER
    val surface = LocalLook.current.surface
    Column(Modifier.zIndex(p).size(shape.w.dp, POSTER_CARD_H.dp)) {
        Box(Modifier
            .zIndex(1f)
            .size(shape.w.dp, shape.h.dp)
            .graphicsLayer { focusRise(p, Grow.CARD) }
            // LiftCard's light round the poster, and its edge lit over it
            .drawWithContent {
                val r = shape.radius.dp.toPx()
                focusGlow(FocusLight.color, p, radius = r)
                drawContent()
                focusEdge(p, r)
            }) {
            Box(Modifier.matchParentSize().clip(RoundedCornerShape(shape.radius.dp)).background(surface), content = art)
        }
        PosterWords(name, line, p)
    }
}

/** A poster card's [name] and [line] under its poster, light as the card takes the focus ([lit]). */
@Composable
private fun PosterWords(name: String, line: String?, lit: Float) {
    Spacer(Modifier.height(CARD_WORDS_GAP.dp))
    CardWords(name, line, lit, Modifier.zIndex(2f))
}

/**
 * A landscape card of the shelves' grid (HomeActivity.makeTitleCard): its picture rounded, its name and year shown only
 * with the focus, its progress along its foot, the ring round its frame. [art] fills the picture.
 */
@Composable
fun TitleCard(caption: String, onClick: () -> Unit, modifier: Modifier = Modifier, progress: Float = 0f,
              onLongClick: (() -> Unit)? = null, onFocused: (Boolean) -> Unit = {}, art: @Composable BoxScope.() -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val p = cinemaFocus(focused)
    TitleCardFace(caption, progress, { p.value }, modifier.press(onClick, onLongClick) { focused = it; onFocused(it) }, art)
}

/** [TitleCardFace] at a still focus [p] (the kit's shots). */
@Composable
internal fun TitleCardFace(caption: String, progress: Float, p: Float, modifier: Modifier = Modifier, art: @Composable BoxScope.() -> Unit) =
    TitleCardFace(caption, progress, { p }, modifier, art)

/** A landscape card's face, its focus [p] read only where it is drawn: a focus coming or going composes nothing again. */
@Composable
internal fun TitleCardFace(caption: String, progress: Float, p: () -> Float, modifier: Modifier = Modifier,
                           art: @Composable BoxScope.() -> Unit) {
    val surface = LocalLook.current.surface
    Box(modifier
        .size((Cinema.TILE_W + 2 * Cinema.PAD).dp, (Cinema.TILE_H + 2 * Cinema.PAD).dp)
        .graphicsLayer { focusRise(p(), Grow.CARD) }
        .drawWithContent { drawContent(); cinemaRing((CARD_RADIUS + Cinema.PAD).dp.toPx(), p()) }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(Cinema.TILE_W.dp, Cinema.TILE_H.dp).clip(RoundedCornerShape(CARD_RADIUS.dp)).background(surface)) {
            art()
            // Its name always, at a size the sofa reads: Vesper Home shows it only with the focus, at 19 px, and the household
            // could not tell the cards apart (13 December 2026)
            if (caption.isNotEmpty()) {
                Spacer(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(92.dp).background(CAPTION_SCRIM))
                BasicText(caption, Modifier.align(Alignment.BottomStart)
                    .padding(start = 18.dp, end = 18.dp, bottom = if (progress > 0f) 24.dp else 14.dp),
                    style = inter(25, 700, Cinema.text).copy(shadow = Cinema.shadow), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (progress > 0f) CardBar(progress)
        }
    }
}

/**
 * Continue watching's card (HomeActivity.fillContinue): dark glass, its thumbnail at the left with the progress along
 * its foot, the title and a line ("T2:E5 · Cuarto oscuro", "Quedan 1 h 12 min"). A line too long ends in an ellipsis:
 * Vesper Home scrolls it while focused, and nothing scrolls by itself here (CLAUDE.md). [art] fills the thumbnail.
 */
@Composable
fun ContinueCard(title: String, line: String?, onClick: () -> Unit, modifier: Modifier = Modifier, progress: Float = 0f,
                 onLongClick: (() -> Unit)? = null, onFocused: (Boolean) -> Unit = {}, art: @Composable BoxScope.() -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val p = cinemaFocus(focused)
    ContinueCardFace(title, line, progress, { p.value }, modifier.press(onClick, onLongClick) { focused = it; onFocused(it) }, art)
}

/** [ContinueCardFace] at a still focus [p] (the kit's shots). */
@Composable
internal fun ContinueCardFace(title: String, line: String?, progress: Float, p: Float, modifier: Modifier = Modifier,
                              art: @Composable BoxScope.() -> Unit) = ContinueCardFace(title, line, progress, { p }, modifier, art)

/** Seguir viendo's card's face, its focus [p] read only where it is drawn: a focus coming or going composes nothing again. */
@Composable
internal fun ContinueCardFace(title: String, line: String?, progress: Float, p: () -> Float, modifier: Modifier = Modifier,
                              art: @Composable BoxScope.() -> Unit) {
    val accent = LocalLook.current.accent
    Row(modifier
        .graphicsLayer { focusRise(p(), Grow.CARD) }
        .size(Cinema.CW_W.dp, Cinema.CW_H.dp)
        .drawBehind {
            val r = CARD_RADIUS.dp.toPx()
            val focus = p()
            focusGlow(accent, focus, radius = r)
            drawRoundRect(lerp(Cinema.cwGlass, Cinema.cwGlassFocus, focus), cornerRadius = CornerRadius(r))
            glassFinish(r)
            focusEdge(focus, r, light = accent)
        }
        .padding(start = 16.dp, end = 26.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(180.dp, 112.dp).clip(RoundedCornerShape((CARD_RADIUS - 4).dp)).background(Color(0x1AFFFFFF))) {
            art()
            if (progress > 0f) {
                Spacer(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(28.dp).background(BAR_SCRIM))
                CardBar(progress)
            }
        }
        Column(Modifier.padding(start = 22.dp)) {
            WordLine(title, CONTINUE_TITLE, Modifier.fillMaxWidth()) { Cinema.text }
            if (line != null) {
                BasicText(line, Modifier.padding(top = 8.dp), style = inter(23, 500, Cinema.text.copy(alpha = .88f)).copy(shadow = Cinema.shadow),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * A tile of the dock (HomeActivity.dockIconWrap): a rounded square under a glass cap and its light rim, dimmed a little
 * at rest; with the focus the cap clears, the tile grows 6 % (it never rises) and the ring comes round its frame. In a
 * Row spaced 8 apart, as the dock's, the pictures stand 20 apart, Vesper Home's 10 dp. [art] fills the square.
 */
@Composable
fun DockTile(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null,
             onFocused: (Boolean) -> Unit = {}, art: @Composable BoxScope.() -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val p = cinemaFocus(focused)
    DockTileFace({ p.value }, modifier.semantics { contentDescription = label }.press(onClick, onLongClick) { focused = it; onFocused(it) }, art)
}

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
            if (Tuning.on("docklayer")) compositingStrategy = CompositingStrategy.Offscreen
        }.clip(RoundedCornerShape(20.dp)), content = art)
        Spacer(Modifier.size(76.dp).graphicsLayer {
            alpha = 1f - .6f * p()
            if (Tuning.on("docklayer")) compositingStrategy = CompositingStrategy.ModulateAlpha
        }.drawBehind {
            val r = 20.dp.toPx()
            drawRoundRect(DOCK_CAP, cornerRadius = CornerRadius(r))
            innerRing(Cinema.edgeLight, r, 1.5.dp.toPx())
        })
    }
}

/** Nocte's cards' and tiles' corners (the premium sketch's .tile). */
const val CARD_RADIUS = 16

/** The pictures' and the tiles' gradients, made once rather than as each card is composed or drawn. */
private val CAPTION_SCRIM = Brush.verticalGradient(listOf(Color(0x0006080E), Color(0xD906080E)))
private val BAR_SCRIM = Brush.verticalGradient(listOf(Color.Transparent, Color(0x8C000000)))
private val DOCK_CAP = Brush.verticalGradient(listOf(Color(0x26FFFFFF), Color(0x05FFFFFF), Color(0x00FFFFFF), Color(0x10FFFFFF)))

/** The dock's thin rule before its own tiles (HomeActivity.fillDock): in the dock's Row spaced 8, 14 on each side. */
@Composable
fun DockRule(modifier: Modifier = Modifier) {
    Spacer(modifier.padding(horizontal = 6.dp).size(2.dp, 44.dp).background(Color(0x33FFFFFF), RoundedCornerShape(1.dp)))
}

/** The dock's All apps tile (HomeActivity.fillDock): a three-by-three grid of rounded squares on glass. */
@Composable
fun BoxScope.AppsTileArt() {
    Spacer(Modifier.matchParentSize().background(Color(0x1DFFFFFF)).drawBehind {
        val cell = 8.dp.toPx()
        val gap = 6.dp.toPx()
        val whole = 3 * cell + 2 * gap
        val left = (size.width - whole) / 2
        val top = (size.height - whole) / 2
        for (row in 0 until 3) for (col in 0 until 3) {
            drawRoundRect(Cinema.text, Offset(left + col * (cell + gap), top + row * (cell + gap)), Size(cell, cell),
                CornerRadius(2.dp.toPx()))
        }
    })
}

/**
 * The line under the dock (HomeActivity.updateDockCaption): what is below («↓ Más de Lucía Prado», its arrow the kit's
 * icon: [HintWords]), or the focused tile's name; [strong] with one.
 */
@Composable
fun DockCaption(text: String, strong: Boolean, modifier: Modifier = Modifier) {
    HintWords(text, modifier, style = inter(21, 500, Cinema.text.copy(alpha = if (strong) .92f else .80f))
        .copy(shadow = Cinema.cornerShadow, textAlign = TextAlign.Center))
}

/**
 * A row of a settings pane (the sketches' options): the kit's [ListRow], its name, and at its right what [trailing] draws
 * with the row's focus (a value and its chevron, a [ChoiceValue]).
 */
@Composable
fun SettingRow(title: String, onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null,
               onFocused: (Boolean) -> Unit = {}, trailing: @Composable RowScope.(Float) -> Unit = {}) =
    ListRow(title, onClick, modifier, onLongClick = onLongClick, onFocused = onFocused, trailing = trailing)

/** [SettingRow] at a still focus [p] (the kit's board). */
@Composable
internal fun SettingRowFace(title: String, p: Float, modifier: Modifier = Modifier,
                            trailing: @Composable RowScope.(Float) -> Unit = {}) =
    ListRowFace(title, p, modifier, trailing = trailing)

/**
 * A row's value that Left and Right change in place: the value and its chevron, as every row's; with the row's focus [p]
 * the chevron back fades in before it, so the row reads as one to step through.
 */
@Composable
fun ChoiceValue(text: String, p: Float, modifier: Modifier = Modifier) {
    Row(modifier.padding(start = 28.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.chevronLeft, Ink.full.copy(alpha = p), 26.dp, Modifier.padding(end = 10.dp))
        BasicText(text, Modifier.weight(1f, fill = false), style = VALUE_WORDS, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = { lerp(Ink.mid, Ink.full, p) })
        Icon(Icons.chevron, lerp(Ink.low, Ink.full, p), 26.dp, Modifier.padding(start = 10.dp))
    }
}

/**
 * A switch (SettingsActivity.switchRow), every on/off row's at its right (Ajustes, Mis servicios, the player's soundbar,
 * Panel rápido's tiles, Reposo's effects; the household, 29 December 2026: «me gustaba tener switches visuales»): on,
 * filled white with a dark knob at the right (the theme's light is the focus's); off, an outline and a dim knob at the
 * left ([ToggleInk], read on the one glass over any page: GlassTest); the knob crossing as a focus moves
 * ([Cinema.FOCUS_MS], decelerating).
 */
@Composable
fun Toggle(on: Boolean, modifier: Modifier = Modifier) {
    val k by animateFloatAsState(if (on) 1f else 0f, Motion.fade(Cinema.FOCUS_MS), label = "toggle")
    val fill = Color.White
    Spacer(modifier.padding(start = 24.dp).size(66.dp, 36.dp).drawBehind {
        val r = 10.dp.toPx()
        rimmed(ToggleInk.GROUND, r, ToggleInk.RIM, 2.25.dp.toPx(), 1f - k)
        drawRoundRect(fill.copy(alpha = k), cornerRadius = CornerRadius(r))
        val knob = 27.dp.toPx()
        val x = 4.5.dp.toPx() + 30.dp.toPx() * k
        drawRoundRect(lerp(ToggleInk.KNOB, Cinema.ink, k), topLeft = Offset(x, (size.height - knob) / 2), size = Size(knob, knob),
            cornerRadius = CornerRadius(7.dp.toPx()))
    })
}

/** The switch's inks when off ([Toggle]): its track's faint ground and its rim, and its knob. */
object ToggleInk {
    val GROUND = Color(0x14FFFFFF)
    val RIM = Color(0x73FFFFFF)
    val KNOB = Color(0xA6FFFFFF)
}

/**
 * A theme as a small screen (the sketches' «Tema»): its ground, a bar across its top and two blocks at its foot, the
 * second in its own colour (what it is, shown, not a light of the page's); its name under it, and «En uso» under the one
 * in use, which keeps the quiet chosen frame ([chosenFrame]). Focused, the frame of light and a card's growth.
 */
@Composable
fun ThemeMini(theme: Theme, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, onFocused: (Boolean) -> Unit = {}) {
    var focused by remember { mutableStateOf(false) }
    val p = cinemaFocus(focused)
    ThemeMiniFace(theme, selected, { p.value }, modifier.press(onClick, null) { focused = it; onFocused(it) })
}

/** [ThemeMini] at a still focus [p] (the kit's board). */
@Composable
internal fun ThemeMiniFace(theme: Theme, selected: Boolean, p: Float, modifier: Modifier = Modifier) =
    ThemeMiniFace(theme, selected, { p }, modifier)

/** A theme's miniature, its focus [p] read only where it is drawn: a focus coming or going composes nothing again. */
@Composable
internal fun ThemeMiniFace(theme: Theme, selected: Boolean, p: () -> Float, modifier: Modifier = Modifier) {
    val own = Color(theme.accent)
    val ground = Color(theme.ground)
    Column(modifier.width(THEME_MINI_W.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier
            .graphicsLayer { focusRise(p(), Grow.CARD) }
            .size(THEME_MINI_W.dp, THEME_MINI_H.dp)
            .drawBehind {
                val r = MINI_RADIUS.dp.toPx()
                drawRoundRect(ground, cornerRadius = CornerRadius(r))
                val inset = 12.dp.toPx()
                drawRoundRect(MINI_BAR, topLeft = Offset(inset, inset), size = Size(size.width - 2 * inset, 8.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx()))
                val block = Size((size.width - 3 * inset) / 2f, 32.dp.toPx())
                val foot = size.height - 13.dp.toPx() - block.height
                drawRoundRect(MINI_BLOCK, topLeft = Offset(inset, foot), size = block, cornerRadius = CornerRadius(5.dp.toPx()))
                drawRoundRect(own, topLeft = Offset(2 * inset + block.width, foot), size = block,
                    cornerRadius = CornerRadius(5.dp.toPx()))
                // A hairline, so a ground as dark as the page's still reads as a screen; the one in use, its chosen frame
                drawRoundRect(MINI_EDGE, cornerRadius = CornerRadius(r), style = Stroke(1.dp.toPx()))
                val focus = p()
                if (selected) chosenFrame(r, 1f - focus)
                cinemaGlass(r, focus, fill = false)
            })
        BasicText(theme.title, Modifier.padding(top = 14.dp), style = Type.chip, maxLines = 1,
            color = { if (selected) Ink.full else lerp(Ink.high, Ink.full, p()) })
        if (selected) BasicText(stringResource(R.string.theme_in_use), style = Type.note, maxLines = 1)
    }
}

/**
 * A theme's preview: the sketches' small screen, seven to a line at a card's gap ([Gaps.CARDS]), so a focused one's growth
 * keeps clear of its neighbours; 7 x 144 and 6 gaps of 28 fit the pane's 1192.
 */
const val THEME_MINI_W = 144
const val THEME_MINI_H = 96
const val THEME_MINI_GAP = Gaps.CARDS
private const val MINI_RADIUS = 12
private val MINI_BAR = Color(0x1FFFFFFF)
private val MINI_BLOCK = Color(0x1AFFFFFF)
private val MINI_EDGE = Color(0x1FFFFFFF)

/**
 * Vesper Home's nudge (HomeActivity.nudge): Left on a row's [first] card or Right on its [last] keeps the focus in the
 * row and bumps the card 6 dp that way and back, instead of leaving the row; every other edge bumps through the root
 * ([edgeBumps]). Left on a first card at the screen's left opens the rail instead ([LocalLeftEdge]). Menos animaciones
 * keeps the stop, not the bump.
 */
fun Modifier.nudge(first: Boolean, last: Boolean): Modifier = composed {
    val shift = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val leftEdge = LocalLeftEdge.current
    onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val right = event.key == Key.DirectionRight
        if (!(right && last || event.key == Key.DirectionLeft && first)) return@onPreviewKeyEvent false
        if (!right && leftEdge?.invoke() == true) return@onPreviewKeyEvent true
        if (Motion.moves > 0f) scope.launch {
            shift.animateTo(if (right) 6f else -6f, tween(70, easing = Motion.Decelerate))
            shift.animateTo(0f, tween(140, easing = Motion.Decelerate))
        }
        true
    }.graphicsLayer { translationX = shift.value.dp.toPx() }
}

/** Seguir viendo's card's title: 29 bold over its picture's soft shadow. */
private val CONTINUE_TITLE = inter(29, 700, Cinema.text).copy(shadow = Cinema.shadow)
