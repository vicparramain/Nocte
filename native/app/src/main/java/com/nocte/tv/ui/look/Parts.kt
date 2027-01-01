package com.nocte.tv.ui.look

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How a page or a dialog fades as a whole: its alpha on each of its own draws (ModulateAlpha), never a full-screen buffer
 * that the page is drawn into and then copied out of, each frame of its fade, over the screen under it (MainActivity's
 * PageHost, a page's words, a dialog's dim: the TV, 14 December 2026). Where its pieces overlap, the lower shows through a
 * little more halfway through the fade.
 */
val pageFade: CompositingStrategy get() = CompositingStrategy.ModulateAlpha

/**
 * A list that scrolls as little as it must to show the focused row whole with [before] px over it and [after] px under it
 * (Compose's own rule, plus the room): a focused row grows and lights up, and brought only just into view, its growth was
 * cut at the list's edge (the user, 8 December 2026). The list's content keeps that room at its two ends too, for its
 * first and last rows. Buscar's column keeps a card's row name over it and its line under it so, and a row of chips or
 * pills (PillsRow, the seasons) its chips; a list of rows settles at its pivot instead ([ListPivot]), a row of cards at
 * its leading line ([RowPivot]); all on the one follow (Motion.follow).
 */
@OptIn(ExperimentalFoundationApi::class)
class KeepRoom(private val before: Float, private val after: Float = before, private val ends: ScrollEnds? = null) :
    BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val leading = offset - before
        val trailing = offset + size + after
        val least = when {
            leading >= 0f && trailing <= containerSize -> 0f
            // Taller than the list with its room: its top, with the room over it
            trailing - leading >= containerSize -> leading
            leading < 0f -> leading
            else -> trailing - containerSize
        }
        if (ends == null || trailing - leading >= containerSize) return least
        // Near one of its ends the list rests at that end: a row that shows whole, with its room, with the list at its start
        // takes the list back there, its heading and padding over the first row included. Brought only just into view, the
        // first row left its panel's heading cut at the edge after a trip down and back (the household, 13 December 2026).
        val fromStart = ends.fromStart
        val toEnd = ends.toEnd
        // Whole at an end, whether the list rests there or not, so a move keeps its course as the list scrolls. Counted
        // only once the list had left that end, Ajustes' rail at its start (199 px to its end) sent Trakt to the end;
        // after one frame (26 px) the row showed whole at both ends and the move stopped: a jump of 26 px in one frame
        // between Mis servicios and Trakt, and a glide back (the household, 29 December 2026: «a trompicones»)
        val atStart = trailing + fromStart <= containerSize
        val atEnd = leading - toEnd >= 0f
        return when {
            atStart && !atEnd -> if (fromStart > 0f) -fromStart else least
            atEnd && !atStart -> if (toEnd > 0f) toEnd else least
            else -> least
        }
    }

    /** The app's one follow (Motion.follow), every list's and row's. */
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override val scrollAnimationSpec: AnimationSpec<Float>
        get() = Motion.follow()
}

/**
 * How far a list can still scroll back to its start and on to its end, in pixels, for [KeepRoom]: infinite where it is far
 * (a lazy list whose first, or last, item is out of sight).
 */
interface ScrollEnds {
    val fromStart: Float
    val toEnd: Float
}

/** A scrolling column's or row's ends, exactly. */
fun ScrollState.ends(): ScrollEnds = object : ScrollEnds {
    override val fromStart: Float get() = value.toFloat()
    override val toEnd: Float get() = (maxValue - value).coerceAtLeast(0).toFloat()
}

/** A lazy list's ends, while its first item (its last) is in sight. */
fun LazyListState.ends(): ScrollEnds = object : ScrollEnds {
    override val fromStart: Float
        get() = if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset.toFloat() else Float.POSITIVE_INFINITY
    override val toEnd: Float
        get() {
            val info = layoutInfo
            val last = info.visibleItemsInfo.lastOrNull() ?: return Float.POSITIVE_INFINITY
            if (last.index != info.totalItemsCount - 1) return Float.POSITIVE_INFINITY
            // The items' offsets start after the content's padding before them; the viewport ends the layout's size from there
            return (last.offset + last.size + info.afterContentPadding - info.viewportEndOffset).coerceAtLeast(0).toFloat()
        }
}

/**
 * [KeepRoom] with [before] and [after] in the board's pixels, for a list's LocalBringIntoViewSpec; with the list's [ends],
 * it rests at its start or its end when the focused row shows whole there.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberKeepRoom(before: Dp, after: Dp = before, ends: ScrollEnds? = null): BringIntoViewSpec {
    val density = LocalDensity.current
    val over = with(density) { before.toPx() }
    val under = with(density) { after.toPx() }
    return remember(over, under, ends) { KeepRoom(over, under, ends) }
}

/** [rememberKeepRoom] resting at [scroll]'s ends. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberKeepRoom(before: Dp, after: Dp = before, scroll: ScrollState): BringIntoViewSpec =
    rememberKeepRoom(before, after, remember(scroll) { scroll.ends() })

/** [rememberKeepRoom] resting at [list]'s ends, the lazy list moving on the follow ([FollowedBy]). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberKeepRoom(before: Dp, after: Dp = before, list: LazyListState): BringIntoViewSpec {
    val room = rememberKeepRoom(before, after, remember(list) { list.ends() })
    val follow = rememberLazyFollow(list)
    return remember(room, follow) { FollowedBy(room, follow) }
}

/** The glass's light from above, one baked column stretched over each piece (a brush a size), and its top line's shape a size. */
internal object GlassLight {
    private val lines = HashMap<Triple<Float, Float, Float>, Path>()

    fun topLine(size: Size, radius: Float, width: Float): Path = synchronized(lines) {
        if (lines.size > 64) lines.clear()
        lines.getOrPut(Triple(size.width, size.height, radius)) { edgePath(size, radius, Edge.TOP, width) }
    }

}

/** A focused piece's fill over its own ([cinemaGlass], [insideGlass], [cinemaSurface]): Brisa's [Look.raised]. */
internal val FOCUS_FILL: Color get() = Brisa.look.raised
/** A row's glow, softer than a button's: rows stand close together. */
internal const val ROW_GLOW = .55f

/** A rim just inside a rounded shape's edge (CSS's inset 0 0 0 1px): the stroke wholly within the shape. */
fun DrawScope.innerRing(color: Color, radius: Float, line: Float = 1.dp.toPx()) {
    drawRoundRect(color, topLeft = Offset(line / 2, line / 2), size = Size(size.width - line, size.height - line),
        cornerRadius = CornerRadius((radius - line / 2).coerceAtLeast(0f)), style = Stroke(line))
}

/**
 * True under a layer (a title's page over Inicio, the player over both): the screen stays composed, as
 * it was, drawing nothing, its timers resting. Its controls stay focusable: the layer on top takes the
 * focus with a move, which lets the screen's restorers note where it was ([coverable] keeps it out).
 */
val LocalCovered = compositionLocalOf { false }

/** [LocalCovered], and still seen round what covers it (a widget's mini app, a card over the desktop): it rests, and is drawn as it was. */
val LocalInSight = compositionLocalOf { false }

/**
 * A layer that something may cover: while [covered], focus never enters it, neither from a key's search
 * (a page's Up from its first button would find Inicio's hero button, which only asks whether Inicio is at
 * its top) nor from a requester. Its controls' own canFocus need not know.
 */
fun Modifier.coverable(covered: Boolean): Modifier = this
    .focusProperties { onEnter = { if (covered) cancelFocusChange() } }
    .focusGroup()

/**
 * A card with Brisa's focus (its .card.f): 6 % larger as it takes the focus ([CardShape.side]), the accent's ring round it
 * ([focusEdge], [CARD_RING_GAP] out), lifted in its halo ([focusGlow]), over 160 ms, decelerating; at rest its small
 * shadow ([cardRest]) and its rim over its picture ([cardRim]). No moving picture. [onLongClick], where a card has a menu: OK held (Compose's long press,
 * 400 ms on the TV) opens it, and the press then clicks nothing as it is let go; a short press clicks as before.
 * [fill]: as wide as its place (a grid's column), at its shape's proportions, in place of its shape's size.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiftCard(shape: CardShape, onClick: () -> Unit, modifier: Modifier = Modifier, onFocused: () -> Unit = {},
             onLongClick: (() -> Unit)? = null, fill: Boolean = false, art: @Composable (Modifier) -> Unit,
             overlay: @Composable BoxScope.() -> Unit = {}) {
    val lift = rememberFocusGlide()
    val presses = remember { MutableInteractionSource() }
    LiftCardFace(shape, { lift.value }, modifier
        .onTopWhileFocused(lift)
        .then(if (fill) Modifier.fillMaxWidth().aspectRatio(shape.w.toFloat() / shape.h) else Modifier.size(shape.w.dp, shape.h.dp))
        .bumps()
        .onFocusChanged {
            lift.focus(it.isFocused)
            if (it.isFocused) onFocused()
        }
        .then(if (onLongClick == null) Modifier.clickable(interactionSource = presses, indication = null, onClick = onClick)
            else Modifier.combinedClickable(interactionSource = presses, indication = null, onLongClick = onLongClick, onClick = onClick))
    ) {
        art(Modifier.matchParentSize())
        overlay()
    }
}

/**
 * [LiftCard]'s face, sized by its [modifier], its focus [p] read only where it is drawn: for a card whose focus is more than
 * its picture's ([RankedPoster]). [look], the tones of a ground of its caller's own; the screen's where none is given.
 */
@Composable
internal fun LiftCardFace(shape: CardShape, p: () -> Float, modifier: Modifier = Modifier, look: Look? = null,
                          content: @Composable BoxScope.() -> Unit) {
    val surface = (look ?: LocalLook.current).surface
    val corner = remember(shape) { RoundedCornerShape(shape.radius.dp) }
    Box(modifier
        .graphicsLayer {
            val focus = p()
            focusRise(focus, Grow.CARD, shape.side)
            // Someone's face grows down from its top, lowered by its ring's room: the heading over it keeps its air
            if (shape == CardShape.PERSON) {
                transformOrigin = TransformOrigin(.5f, 0f)
                translationY = (RING + CARD_RING_GAP).dp.toPx() * focus * Motion.moves
            }
        }
        .drawWithContent {
            val r = shape.radius.dp.toPx()
            val focus = p()
            // Brisa's card: its small shadow at rest, the focus's lift and halo taking over, its rim over its picture
            cardRest(r, focus)
            focusGlow(FocusLight.color, focus, radius = r)
            drawContent()
            cardRim(r, (look ?: Brisa.look).rim)
            focusEdge(focus, r, gap = CARD_RING_GAP.dp.toPx())
        }
    ) {
        Box(Modifier.matchParentSize().clip(corner).background(surface), content = content)
    }
}

/**
 * A tag: what a title is or has (an age rating, 4K, HDR, Dolby Vision, «Nuevo episodio», «Estás aquí», «En directo»),
 * never pressed; one piece everywhere, [icon] before its words where it has one, solid. Among a page's facts, a faint
 * fill in a hairline, its words in capitals (Brisa's .tag: «16+», «4K», «DOLBY VISION», «ATMOS»); on artwork ([onArt]),
 * the kit's dark glass, so it reads on any picture, its words as written («Nuevo episodio»). White only, never the theme's
 * light, which is the focus's. A reader says its plain words.
 */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onArt: Boolean = false) {
    TagFace(modifier.clearAndSetSemantics { contentDescription = text }, onArt) {
        if (icon != null) Icon(icon, if (onArt) Color.White else TAG_INK, TAG_ICON.dp)
        BasicText(if (onArt) text else text.uppercase(java.util.Locale.ROOT), style = if (onArt) Type.tagOnArt else Type.tag,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * A tag's face around what it shows ([content]: its words, a song's bars): a small rounded rectangle, never a capsule;
 * [onArt] on artwork, [height] its own where it is no tag of words (a notice).
 */
@Composable
fun TagFace(modifier: Modifier = Modifier, onArt: Boolean = false, height: Int = if (onArt) TAG_ART_H else TAG_H,
            content: @Composable RowScope.() -> Unit) {
    Row(modifier.height(height.dp).drawBehind {
        val r = (if (onArt) TAG_ART_RADIUS else TAG_RADIUS).dp.toPx()
        val hair = 1.dp.toPx()
        if (onArt) rimmed(TAG_ART_FILL, r, TAG_ART_LINE, hair)
        else {
            // Brisa's tag: the words' tone at 6 % inside a line of it at 28 %, 1.5 px
            val line = 1.5f * hair
            drawRoundRect(TAG_FILL, cornerRadius = CornerRadius(r))
            drawRoundRect(TAG_LINE, topLeft = Offset(line / 2, line / 2), size = Size(size.width - line, size.height - line),
                cornerRadius = CornerRadius(r - line / 2), style = Stroke(line))
        }
    }.padding(horizontal = (height * TAG_SIDE).dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TAG_GAP.dp), content = content)
}

/**
 * A count («3 de 10», «24 títulos», a rank): quiet words with tabular figures, never a filled bubble; [icon] before them
 * where it has one, solid, in their white.
 */
@Composable
fun Counter(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, Type.count.color, TAG_ICON.dp)
            Spacer(Modifier.width(TAG_GAP.dp))
        }
        BasicText(text, style = Type.count, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * A tag's height, corners, fill, hairline and words' colour, and on artwork its own (the kit's dark glass, a faint rim):
 * small rounded rectangles, never pills; its icon, the room each side (a share of its height) and the gap after an icon.
 */
const val TAG_H = 34
const val TAG_RADIUS = 8
val TAG_FILL: Color get() = Brisa.look.text.copy(alpha = .06f)
val TAG_LINE: Color get() = Brisa.look.text.copy(alpha = .28f)
val TAG_INK: Color get() = Brisa.look.text
const val TAG_ART_H = 34
const val TAG_ART_RADIUS = 8
val TAG_ART_FILL = Color(0xAD080A0E)
val TAG_ART_LINE = Color(0x29FFFFFF)
const val TAG_ICON = 18
private const val TAG_SIDE = .33f
private const val TAG_GAP = 8

/**
 * The library's mark at any size, a solid house on a chip of smoked glass (the player's top line draws it at 30, its house
 * 20 across): [Baked.libraryMark].
 */
@Composable
fun HouseMark(modifier: Modifier = Modifier, side: Int = 34, letter: Int = 23) {
    val look = LocalLook.current
    val context = LocalContext.current
    val scale = LocalDensity.current.density
    val mark = remember(look, scale, side, letter) { Baked.libraryMark(look, scale, Fonts.sansTypeface(context), side, letter) }
    Box(modifier.size(side.dp).drawBehind { drawLibraryMark(mark, 0f, 0f) })
}

/**
 * A progress bar, the same drawing on every one (a card's, a begun title's, the player's, the volume's, a code's life,
 * what is on in Directo, Sonando's): a pill with fully round ends (indicators are circles and every bar that runs a pill,
 * the household, 29 December 2026), its [track] the whole length and its [fill] a pill of its own from the left to
 * [value] (0 to 1), never shorter than it is high, so a begun one starts as a dot. At [topLeft] and [size], the drawing's
 * own by default.
 */
fun DrawScope.pillBar(value: Float, track: Color, fill: Color, topLeft: Offset = Offset.Zero, size: Size = this.size,
                      line: Color? = null) {
    val corner = CornerRadius(size.height / 2f)
    drawRoundRect(track, topLeft, size, corner)
    if (line != null) {
        val hair = 1.dp.toPx()
        drawRoundRect(line, topLeft + Offset(hair / 2, hair / 2), Size(size.width - hair, size.height - hair),
            CornerRadius((size.height - hair) / 2f), Stroke(hair))
    }
    val shown = value.coerceIn(0f, 1f)
    if (shown > 0f) drawRoundRect(fill, topLeft, Size(maxOf(size.height, size.width * shown), size.height), corner)
}

/** A stretch of a pill's track, from [from] to [to] (0 to 1), in the accent: a day's degrees within its week's. */
fun DrawScope.spanBar(from: Float, to: Float) {
    val corner = CornerRadius(size.height / 2f)
    drawRoundRect(Brisa.look.track, cornerRadius = corner)
    val wide = maxOf(size.height, size.width * (to - from).coerceIn(0f, 1f))
    drawRoundRect(Brisa.accent, Offset((size.width * from.coerceIn(0f, 1f)).coerceAtMost(size.width - wide), 0f), Size(wide, size.height), corner)
}

/**
 * A channel's number on its card's picture (Brisa's board 19): at its top left, 22 at 760, white at 75 %, the same in
 * Noche and Día, as it lies on a picture.
 */
@Composable
fun BoxScope.CardNumber(number: Int) {
    BasicText(number.toString(), Modifier.align(Alignment.TopStart).padding(start = CARD_NUMBER_X.dp, top = CARD_NUMBER_Y.dp),
        style = Type.cardNumber, maxLines = 1)
}

private const val CARD_NUMBER_X = 16
private const val CARD_NUMBER_Y = 12

/**
 * How much of a card's title is watched, the same on every card (a poster, a landscape card, an episode, a cover): Brisa's
 * .cbar over the picture's shade ([cardBar]).
 */
@Composable
fun BoxScope.CardBar(progress: Float) {
    Spacer(Modifier.matchParentSize().drawBehind { cardBar(progress) })
}

/**
 * A card's bar where the card draws itself (Brisa's .cbar, board 17): a shade deepening the picture's foot (a poster's from
 * 70 % of its height to black .55, a landscape's from 46 % to .62), and over it a pill [CARD_BAR] high, [CARD_BAR_SIDE]
 * in from the picture's sides and [CARD_BAR_FOOT] from its foot, the accent's fill ([Brisa.accent]) over white at .32
 * ([CARD_BAR_TRACK]): the same in Noche and Día, as it lies on a picture. A begun title starts as a dot ([pillBar]).
 * A card that shades its foot itself (the player's end, its logo over the picture) leaves the [shade] out; a small picture's bar
 * (the desktop's plates) stands nearer its edges ([side], [foot]).
 */
fun DrawScope.cardBar(progress: Float, shade: Boolean = true, side: Int = CARD_BAR_SIDE, foot: Int = CARD_BAR_FOOT) {
    if (shade) drawRect(if (size.height > size.width) POSTER_BAR_SHADE else STILL_BAR_SHADE)
    val x = side.dp.toPx()
    val bar = CARD_BAR.dp.toPx()
    pillBar(progress, CARD_BAR_TRACK, FocusLight.color, Offset(x, size.height - foot.dp.toPx() - bar), Size(size.width - 2 * x, bar))
}

/** The card's bar: its height, how far in from the picture's sides and from its foot, its track and the shades under it. */
const val CARD_BAR = 6
const val CARD_BAR_SIDE = Space.S16
const val CARD_BAR_FOOT = 14
/** The same from the foot, by its older name, where a piece draws a card's bar itself (the player's next title). */
val CARD_BAR_TRACK = Color(0x52FFFFFF)
private val POSTER_BAR_SHADE = Brush.verticalGradient(0f to Color.Transparent, .7f to Color.Transparent, 1f to Color(0x8C000000))
private val STILL_BAR_SHADE = Brush.verticalGradient(0f to Color.Transparent, .46f to Color.Transparent, 1f to Color(0x9E000000))

/**
 * A card at rest (Brisa's .card): the pieces' small shadow under it ([Lift.E1]), giving way as the focus's lift comes
 * ([p]); [radius] its picture's corners, [inset] in from this draw's edge where the card sits in a pad.
 */
fun DrawScope.cardRest(radius: Float, p: Float = 0f, inset: Float = 0f) {
    lift(Lift.E1, radius + inset, 1f - p, inset)
}

/**
 * A card's rim over its picture (Brisa's .card::after): a fine line all round ([rim]: [Look.rim]) and a light along its top
 * (white .12), so a dark picture keeps its edge on the night.
 */
fun DrawScope.cardRim(radius: Float, rim: Color = Brisa.look.rim) {
    // Baked, its light thinning round the corners: a path for each card in every frame cost the render thread dearly, and a
    // straight line in its place stopped dead at them (the household, 30 December 2026: «no llega a los bordes»)
    if (Patches.rim(this, radius, 1f, CARD_TOP_LIGHT, rim)) return
    val hair = 1.dp.toPx()
    drawPath(GlassLight.topLine(size, radius, hair), CARD_TOP_LIGHT)
    innerRing(rim, radius, hair)
}

private val CARD_TOP_LIGHT = Color(0x1FFFFFFF)

/**
 * A watched title's mark (Brisa's .seen, board 17), the same on every card in both variants, as it lies on a picture: a
 * white disc [SEEN] across with the kit's tick in ink ([Look.Mark.seenTick], [SEEN_ICON] of it), a soft shadow under it
 * (0 2px 8px black .4), [SEEN_IN] in from the picture's top right; at [at] where a piece places it itself, [size] its
 * own where it is smaller. Drawn, not composed: one node a card. The kit's: a screen asks for it, never draws its own.
 */
fun DrawScope.seenMark(at: Offset? = null, size: Dp = SEEN.dp, alpha: Float = 1f) {
    val side = size.toPx()
    val origin = at ?: Offset(this.size.width - SEEN_IN.dp.toPx() - side, SEEN_IN.dp.toPx())
    val center = Offset(origin.x + side / 2, origin.y + side / 2)
    softRect(androidx.compose.ui.geometry.Rect(origin.x, origin.y + 2.dp.toPx(), origin.x + side, origin.y + side + 2.dp.toPx()),
        4.dp.toPx(), Look.Mark.seenShade, alpha, side / 2)
    drawCircle(Look.Mark.seen, radius = side / 2, center = center, alpha = alpha)
    val icon = side * SEEN_ICON / SEEN
    translate(center.x - icon / 2, center.y - icon / 2) {
        scale(icon / GLYPH_GRID, pivot = Offset.Zero) { drawPath(SEEN_TICK, Look.Mark.seenTick, alpha) }
    }
}

/** The kit's tick in Phosphor's grid ([Glyphs.tick]), for [seenMark]. */
private val SEEN_TICK = androidx.compose.ui.graphics.vector.PathParser().parsePathString(Glyphs.tick).toPath()
private const val GLYPH_GRID = 256f

/** The watched mark's disc and its tick's side, and how far in from its picture's top right it stands (every card mark's). */
const val SEEN = 36
const val SEEN_ICON = 20f
const val SEEN_IN = Space.S12

/**
 * The kit's rounded square, cut: a picture, an icon or a mark clipped to [radius]'s corners (Brisa's radii: a tag 8, a
 * row's 12, a card's 16, a panel's 28). A screen asks for it, never cuts its own shape.
 */
fun Modifier.corners(radius: Dp): Modifier = clip(RoundedCornerShape(radius))

/**
 * A picture's frame: [radius]'s corners and the surface's tone under it ([Look.surface]), what shows while the picture
 * comes and round one that does not fill it (a poster, a cover, an app's banner).
 */
fun Modifier.picture(radius: Dp): Modifier = clip(RoundedCornerShape(radius)).background(Brisa.look.surface)
