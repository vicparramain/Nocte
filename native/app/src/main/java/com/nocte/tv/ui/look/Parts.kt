package com.nocte.tv.ui.look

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
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Text
import com.nocte.tv.Tuning

/**
 * How a page or a dialog fades as a whole: its alpha on each of its own draws (ModulateAlpha), never a full-screen buffer
 * that the page is drawn into and then copied out of, each frame of its fade, over the screen under it (MainActivity's
 * PageHost, a page's words, a dialog's dim: the TV, 14 December 2026). Where its pieces overlap, the lower shows through a
 * little more halfway through the fade. The bench's "pagefade" off brings the buffer back, to measure.
 */
val pageFade: CompositingStrategy
    get() = if (Tuning.on("pagefade")) CompositingStrategy.ModulateAlpha else CompositingStrategy.Auto

/** How far a piece has taken the focus, 0 to 1: Vesper Home's move ([cinemaFocus], 160 ms, decelerating). */
@Composable
fun focusLift(focused: Boolean): State<Float> = cinemaFocus(focused)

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

/**
 * Where a piece of Nocte's one glass lies ([Modifier.glass]): a panel, a sheet, a pill or a menu, its finish its own; or
 * the open rail, whose finish is drawn beside it (TopMenu).
 */
enum class Pane {
    SHEET,

    /** The rail's (TopMenu): no light from above, its own shadow and finish beside it. */
    RAIL;

    /** How strong its finish: the rail's, its own. */
    val depth: Float get() = if (this == RAIL) 0f else 1f
}

/** The rail's finish over its tint (the sketch's .rail.glass): a breath of white across it, 5 % at its left to 2 % at its right. */
val RAIL_SHEEN = listOf(Color(0x0DFFFFFF), Color(0x05FFFFFF))

/**
 * [picture] stretched over whatever the brush fills: a gradient baked into a few pixels ([Baked]) drawn as a picture,
 * which the TV's GPU copies for almost nothing where a gradient's shader costs it dearly. Its shader is made once a size.
 */
class StretchBrush(private val picture: ImageBitmap) : ShaderBrush() {
    override fun createShader(size: Size): Shader = ImageShader(picture).also { shader ->
        shader.setLocalMatrix(android.graphics.Matrix().apply {
            setScale(size.width / picture.width, size.height / picture.height)
        })
    }
}

/** A glass piece's tint, then its finish ([glassFinish]). */
internal fun DrawScope.panel(radius: Float, tint: Color, pane: Pane) {
    drawRoundRect(tint, cornerRadius = CornerRadius(radius))
    glassFinish(radius, pane)
}

/**
 * The smoked glass's finish over its tint (the premium sketch, 28 December 2026), every glass piece's and a fill's of a
 * piece's own (the player's tints over the video, the wizard's tiles): light from above, white 8.5 % at its top, gone by
 * 46 % of its height; a fine line along its top edge, white 14 %; a hairline inside its edge all round, white 5 %; and the
 * faint grain ([Grain]). The light is a baked column drawn stretched, the top line's shape made once a size.
 */
fun DrawScope.glassFinish(radius: Float, pane: Pane = Pane.SHEET, alpha: Float = 1f) {
    val a = alpha * pane.depth
    if (a <= .01f || size.width <= 0f || size.height <= 0f) return
    val hair = 1.dp.toPx()
    drawRoundRect(GlassLight.brush(size), cornerRadius = CornerRadius(radius), alpha = a)
    drawPath(GlassLight.topLine(size, radius, hair), TOP_LINE, alpha = a)
    drawRoundRect(HAIRLINE, topLeft = Offset(hair / 2, hair / 2), size = Size(size.width - hair, size.height - hair),
        cornerRadius = CornerRadius((radius - hair / 2).coerceAtLeast(0f)), style = Stroke(hair), alpha = a)
    grain(radius, a)
}

/**
 * A glass piece's depth, one level of Nocte's ([Depth]): a small piece (a chip, a pill, a hint) rests on the page with its
 * contact alone ([restDepth]), a large panel or sheet takes the ambient depth ([ambientDepth]), the one giving way to the
 * other as a piece grows from [REST_TALLEST] to [AMBIENT_SHORTEST] tall. Drawn before its frost, which covers what of it
 * lies under the piece. Only the focus lifts a piece ([focusGlow]).
 */
fun DrawScope.glassDepth(radius: Float, alpha: Float = 1f) {
    if (alpha <= .01f || size.width <= 0f || size.height <= 0f) return
    val panel = ((size.height.toDp().value - REST_TALLEST) / (AMBIENT_SHORTEST - REST_TALLEST)).coerceIn(0f, 1f)
    restDepth(radius, alpha * (1f - panel))
    ambientDepth(radius, alpha * panel)
}

/** The tallest piece of glass resting with its contact alone, and the shortest taking a panel's whole ambient depth. */
private const val REST_TALLEST = 96f
private const val AMBIENT_SHORTEST = 200f

/** An app tile's finish over its picture (the premium sketch's .tile): a fine line of light along its top, white 22 %, and the grain. */
fun DrawScope.tileFinish(radius: Float) {
    if (size.width <= 0f || size.height <= 0f) return
    drawPath(GlassLight.topLine(size, radius, 1.dp.toPx()), TILE_LINE)
    grain(radius)
}

private val TOP_LINE = Color(0x24FFFFFF)
private val HAIRLINE = Color(0x0DFFFFFF)
private val TILE_LINE = Color(0x38FFFFFF)

/**
 * An app's own colour as its card's ground where it has no banner (Todas las apps): lit a little at its top left, deep at
 * its foot right, a little translucent over the page's glass.
 */
fun appGround(colour: Color): Brush = Brush.linearGradient(
    listOf(lerp(colour, Color.White, .14f).copy(alpha = .72f), lerp(colour, Color.Black, .55f).copy(alpha = .78f)),
    start = Offset.Zero, end = Offset.Infinite)

/** The glass's light from above, one baked column stretched over each piece (a brush a size), and its top line's shape a size. */
internal object GlassLight {
    private val column: ImageBitmap by lazy {
        val h = 100
        val pixels = IntArray(h) { y ->
            val t = y / (h - 1f)
            val a = if (t >= .46f) 0f else .085f * (1f - t / .46f)
            (Math.round(a * 255f) shl 24) or 0xFFFFFF
        }
        android.graphics.Bitmap.createBitmap(pixels, 1, h, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
    }
    private val brushes = HashMap<Long, Brush>()
    private val lines = HashMap<Triple<Float, Float, Float>, Path>()

    fun brush(size: Size): Brush = synchronized(brushes) {
        if (brushes.size > 64) brushes.clear()
        brushes.getOrPut(packed(size)) { StretchBrush(column) }
    }

    fun topLine(size: Size, radius: Float, width: Float): Path = synchronized(lines) {
        if (lines.size > 64) lines.clear()
        lines.getOrPut(Triple(size.width, size.height, radius)) { edgePath(size, radius, Edge.TOP, width) }
    }

    private fun packed(size: Size): Long = (size.width.toRawBits().toLong() shl 32) or (size.height.toRawBits().toLong() and 0xFFFFFFFFL)
}

/**
 * A plain control's focus where it draws its own (a menu's rows, a field): a faint fill at rest; focused ([p], 0 to 1),
 * a lighter one and the glow beneath it ([focusGlow]).
 */
fun DrawScope.focusGlass(look: Look, radius: Float, p: Float) {
    if (p < .99f) drawRoundRect(REST_FILL, cornerRadius = CornerRadius(radius), alpha = 1f - p)
    if (p <= .01f) return
    focusGlow(look.accent, p, ROW_GLOW, radius = radius)
    drawRoundRect(FOCUS_FILL, cornerRadius = CornerRadius(radius), alpha = p)
    focusEdge(p, radius, light = look.accent)
}

/** A plain control's fill at rest, and focused. */
internal val REST_FILL = Color(0x12FFFFFF)
internal val FOCUS_FILL = Color(0x2BFFFFFF)
/** A thin rule between parts (the bar's dividers): the sketches' white at 14 %. */
internal val RULE = Color(0x24FFFFFF)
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

/**
 * Whether a screen's artwork covers every pixel now (HeroBackdrop's pictures, whole and opaque): the ground under it need
 * not be drawn then, a full-screen fill less for the GPU each frame (Inicio's: the TV, 14 December 2026). Read where the
 * ground draws ([covers]), so it follows the artwork's fades frame for frame. The bench's "groundless" off draws it always.
 */
@androidx.compose.runtime.Stable
class ArtCover {
    internal var whole: (() -> Boolean)? by mutableStateOf(null)

    /** True while a picture covers the whole screen. */
    fun covers(): Boolean = Tuning.on("groundless") && whole?.invoke() == true
}

/** The [ArtCover] of the screen being composed (Inicio's), null where none asks. */
val LocalArtCover = androidx.compose.runtime.staticCompositionLocalOf<ArtCover?> { null }

/**
 * A layer that something may cover: while [covered], focus never enters it, neither from a key's search
 * (a page's Up from its first button would find Inicio's hero button, which only asks whether Inicio is at
 * its top) nor from a requester. Its controls' own canFocus need not know.
 */
fun Modifier.coverable(covered: Boolean): Modifier = this
    .focusProperties { onEnter = { if (covered) cancelFocusChange() } }
    .focusGroup()

/**
 * A card with Nocte's focus, the premium sketch's frame of light: 10 % larger and lifted as it takes the focus, its
 * edge lit over its picture ([focusEdge]), the light's glow tight round it and a soft shadow ([focusGlow]), over 160 ms,
 * decelerating. No moving picture. [onLongClick], where a card has a menu: OK held (Compose's long press,
 * 400 ms on the TV) opens it, and the press then clicks nothing as it is let go; a short press clicks as before.
 * [fill]: as wide as its place (a grid's column), at its shape's proportions, in place of its shape's size.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiftCard(shape: CardShape, onClick: () -> Unit, modifier: Modifier = Modifier, onFocused: () -> Unit = {},
             onLongClick: (() -> Unit)? = null, fill: Boolean = false, art: @Composable (Modifier) -> Unit,
             overlay: @Composable BoxScope.() -> Unit = {}) {
    val look = LocalLook.current
    var focused by remember { mutableStateOf(false) }
    val lift = cinemaFocus(focused)
    val corner = remember(shape) { RoundedCornerShape(shape.radius.dp) }
    val presses = remember { MutableInteractionSource() }
    Box(modifier
        .zIndex(if (focused) 1f else 0f)
        .then(if (fill) Modifier.fillMaxWidth().aspectRatio(shape.w.toFloat() / shape.h) else Modifier.size(shape.w.dp, shape.h.dp))
        .bumps()
        .onFocusChanged {
            focused = it.isFocused
            if (it.isFocused) onFocused()
        }
        .then(if (onLongClick == null) Modifier.clickable(interactionSource = presses, indication = null, onClick = onClick)
            else Modifier.combinedClickable(interactionSource = presses, indication = null, onLongClick = onLongClick, onClick = onClick))
        .graphicsLayer { focusRise(lift.value, Grow.CARD, shape.side) }
        .drawWithContent {
            val r = shape.radius.dp.toPx()
            focusGlow(look.accent, lift.value, radius = r)
            drawContent()
            focusEdge(lift.value, r, light = look.accent)
        }
    ) {
        Box(Modifier.matchParentSize().then(if (Tuning.on("clip")) Modifier.clip(corner) else Modifier).background(look.surface)) {
            art(Modifier.matchParentSize())
            overlay()
        }
    }
}

/**
 * An action under its old name: the kit's [ActionPill], and [round] (an icon alone, the music's controls) its icon button
 * ([IconAction]), the same rounded square. One height and one manner for every action: [iconColor] and [height] are no
 * longer its own.
 */
@Composable
fun PillButton(label: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier, round: Boolean = false,
               @Suppress("UNUSED_PARAMETER") iconColor: Color? = null, @Suppress("UNUSED_PARAMETER") height: Int = 64) {
    if (round && icon != null) IconAction(label, icon, onClick, modifier) else ActionPill(label, icon, onClick, modifier)
}

/** Something shown over artwork ([TagFace] on art): a notice, a song's bars on its card. */
@Composable
fun GlassPill(modifier: Modifier = Modifier, height: Int = 48, content: @Composable RowScope.() -> Unit) =
    TagFace(modifier, onArt = true, height = height, content = content)

/**
 * A line of facts (docs/redesign: .meta), each part a piece of its own (a rating's star and number), the kit's separator
 * between them written in [style] as every line of words writes it ([SEPARATOR]), never a drawn dot.
 */
@Composable
fun MetaLine(parts: List<@Composable () -> Unit>, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        parts.forEachIndexed { index, part ->
            if (index > 0) BasicText(SEPARATOR, style = style, maxLines = 1)
            part()
        }
    }
}

/** A small tag among a title's facts (an age rating, 4K, Dolby Vision): the kit's [Tag]. */
@Composable
fun Badge(text: String) = Tag(text)

/**
 * A tag: what a title is or has (an age rating, 4K, HDR, Dolby Vision, «Nuevo episodio», «Estás aquí», «En directo»),
 * never pressed; one piece everywhere, [icon] before its words where it has one, solid. Among a page's facts, a faint
 * fill in a hairline (the premium sketch's .tag); on artwork ([onArt]), the kit's dark glass, so it reads on any picture.
 * White only, never the theme's light, which is the focus's; its words as written, never tracked capitals.
 */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onArt: Boolean = false) {
    TagFace(modifier, onArt) {
        if (icon != null) Icon(icon, TAG_INK, TAG_ICON.dp)
        BasicText(text, style = if (onArt) Type.tagOnArt else Type.tag, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            drawRoundRect(TAG_FILL, cornerRadius = CornerRadius(r))
            drawRoundRect(TAG_LINE, topLeft = Offset(hair / 2, hair / 2), size = Size(size.width - hair, size.height - hair),
                cornerRadius = CornerRadius(r - hair / 2), style = Stroke(hair))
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
const val TAG_H = 30
const val TAG_RADIUS = 8
val TAG_FILL = Color(0x1AFFFFFF)
val TAG_LINE = Color(0x24FFFFFF)
val TAG_INK = Color(0xE6FFFFFF)
const val TAG_ART_H = 34
const val TAG_ART_RADIUS = 10
val TAG_ART_FILL = Color(0xD60A0B0E)
val TAG_ART_LINE = Color(0x33FFFFFF)
const val TAG_ICON = 18
private const val TAG_SIDE = .34f
private const val TAG_GAP = 8

/** A quiet word on glass, the bar's places at rest (the premium sketch's .bi): white at 66 %. */
val BAR_INK = Color(0xA8FFFFFF)

/** A rating with its star (docs/redesign: .star). */
@Composable
fun Rating(value: String) {
    val look = LocalLook.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.star, look.text, size = 18.dp)
        Spacer(Modifier.width(6.dp))
        Text(value, style = LocalStyles.current.metaStrong, maxLines = 1)
    }
}

/**
 * The library's mark on a card of what Jellyfin has: none since Vesper Home's look (12 December 2026), whose cards carry
 * no mark; Jellyfin's titles come first instead, and a service's carry its logo. Kept for the cards that still call it.
 */
@Suppress("UnusedReceiverParameter")
@Composable
fun BoxScope.LibraryMark() = Unit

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
fun DrawScope.pillBar(value: Float, track: Color, fill: Color, topLeft: Offset = Offset.Zero, size: Size = this.size) {
    val corner = CornerRadius(size.height / 2f)
    drawRoundRect(track, topLeft, size, corner)
    val shown = value.coerceIn(0f, 1f)
    if (shown > 0f) drawRoundRect(fill, topLeft, Size(maxOf(size.height, size.width * shown), size.height), corner)
}

/**
 * How much of a card's title is watched: the same bar on every card (a poster, a landscape card, Seguir viendo's, an
 * episode), a pill 5 px high a little in from the picture's foot and sides ([CARD_BAR_IN], the card's marks'), white
 * over its track ([Ink.track]), never the theme's light, which is the focus's: [pillBar].
 */
@Composable
fun BoxScope.CardBar(progress: Float) {
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
        .padding(start = CARD_BAR_IN.dp, end = CARD_BAR_IN.dp, bottom = CARD_BAR_IN.dp)
        .height(CARD_BAR.dp)
        .drawBehind { pillBar(progress, Ink.track, Ink.full) })
}

/** The watched bar's height on a card, and how far in from the picture's foot and sides it lies. */
const val CARD_BAR = 5
const val CARD_BAR_IN = Space.S12

/** A text cut with an ellipsis at its lines. */
@Composable
fun Lines(text: String, style: androidx.compose.ui.text.TextStyle, lines: Int, modifier: Modifier = Modifier) {
    Text(text, style = style, maxLines = lines, overflow = TextOverflow.Ellipsis, modifier = modifier)
}
