package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.geometry.CornerRadius
import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Brisa's board 19, in board pixels: an app's card and a service's, both with every card's corners ([CARD_RADIUS]). */
object AppCards {
    const val W = 320
    const val H = 180
    const val SERVICE_W = 236
    const val SERVICE_H = 135
    /** Five apps across a page, from the gutter to the clock's edge, and the gap between two. */
    const val ACROSS = 5
    const val GAP = (PageGrid.W - PageGrid.GUTTER - PageGrid.RIGHT - ACROSS * W) / (ACROSS - 1)
    /** An app's banner is drawn at the focused card's size, pixel for pixel; its icon at twice the card's. */
    const val BANNER_W = W * 106 / 100
    const val BANNER_H = H * 106 / 100
    const val ICON = 2 * FACE_ICON
}

/**
 * An app's card (board 19): its TV [banner] whole where it has one, else its [icon] and its [name], white, over its own
 * [colour] ([AppGround]). Focused, every card's growth, ring and light. [onHome]: the app is on Inicio too, the kit's house
 * at its corner ([HouseMark]). [quiet]: a hidden one, at 40 % until the focus comes, as the board's «no lo tienes».
 */
@Composable
fun AppCard(name: String, banner: ImageBitmap?, icon: ImageBitmap?, colour: Color, onClick: () -> Unit, modifier: Modifier = Modifier,
            app: String? = null, onHome: Boolean = false, quiet: Boolean = false, onLongClick: (() -> Unit)? = null, onFocused: (Boolean) -> Unit = {}) {
    TileFrame(name, AppCards.W, AppCards.H, { if (quiet) QUIET else 1f }, onClick, modifier, onLongClick, onFocused, app) {
        if (banner != null) Image(banner, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        else NameFace(name, icon, colour, AppCards.W, APP_NAME)
        if (onHome) HouseMark(Modifier.align(Alignment.TopStart).padding(start = SEEN_IN.dp, top = SEEN_IN.dp))
    }
}

/**
 * A service's card (board 19): its [name], white, over its own [colour], the board's slate where it is not known. The one the
 * household has ([have]) carries the kit's watched disc, small; one it has not stands at 40 % until the focus comes, with
 * no disc. Between the two, a fade.
 */
@Composable
fun ServiceCard(name: String, logo: ImageBitmap?, colour: Color?, have: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
                onFocused: (Boolean) -> Unit = {}) {
    val had by animateFloatAsState(if (have) 1f else 0f, Motion.fade(), label = "have")
    TileFrame(name, AppCards.SERVICE_W, AppCards.SERVICE_H, { QUIET + (1f - QUIET) * had }, onClick, modifier, null, onFocused) {
        LogoFace(name, logo, colour ?: AppGround.SLATE)
        Spacer(Modifier.matchParentSize().graphicsLayer {
            alpha = had
            compositingStrategy = pageFade
        }.drawBehind { if (had > .01f) seenMark(size = HAVE.dp) })
    }
}

/**
 * An app among those on Inicio, as Todas las apps orders them: the kit's chip (board 11), the app's own [picture] where a
 * chip has its icon, whole and in its own shape, and its [name] after it. [lifted] while it is carried along: raised off the
 * row, the kit's arrows either side of its name, where Left and Right take it.
 */
@Composable
fun AppCell(name: String, picture: ImageBitmap?, colour: Color, lifted: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
            onFocused: (Boolean) -> Unit = {}) {
    val p = rememberFocusGlide()
    Row(modifier
        .semantics { contentDescription = name }
        .carried(lifted)
        .onTopWhileFocused(p)
        .pressed(onClick, null) { p.focus(it); onFocused(it) }
        .graphicsLayer {
            focusRise(p.value, Grow.PIECE)
        }
        .height(SELECT_H.dp)
        .drawBehind {
            val r = GLASS_RADIUS.dp.toPx()
            surface(Brisa.look.surface, r, Lift.E1)
            cinemaGlass(r, p.value)
        }
        .padding(start = CELL_START.dp, end = CELL_END.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CELL_GAP.dp)) {
        if (lifted) Icon(Icons.chevronLeft, { Brisa.accent }, CELL_ARROW.dp)
        CellPicture(picture, colour)
        BasicText(name, style = Type.chip, maxLines = 1)
        if (lifted) Icon(Icons.chevron, { Brisa.accent }, CELL_ARROW.dp)
    }
}

/** A cell's picture: an icon square, a banner 16:9, as high as each other; the app's colour where it has neither. */
@Composable
private fun CellPicture(picture: ImageBitmap?, colour: Color) {
    val wide = picture != null && picture.width > picture.height
    val frame = Modifier.size((if (wide) CELL_PICTURE * 16 / 9 else CELL_PICTURE).dp, CELL_PICTURE.dp).corners(TAG_RADIUS.dp)
    if (picture != null) Image(picture, contentDescription = null, contentScale = ContentScale.Fit, modifier = frame)
    else Image(remember(colour) { AppGround.of(colour) }, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = frame)
}

/**
 * A card of [w] by [h] with every card's focus (Brisa's .card.f, [LiftCard]'s): 6 % larger, its ring [CARD_RING_GAP] out, its
 * lift and halo; at rest its small shadow and its rim over its [face]. Its face stands at [there] (0 to 1, whole with the
 * focus): what the household has not, or hid. Read as it draws: a press between two cards composes neither.
 */
@Composable
private fun TileFrame(label: String, w: Int, h: Int, there: () -> Float, onClick: () -> Unit, modifier: Modifier,
                      onLongClick: (() -> Unit)?, onFocused: (Boolean) -> Unit, app: String? = null, face: @Composable BoxScope.() -> Unit) {
    val p = rememberFocusGlide()
    Box(modifier
        .semantics { contentDescription = label }
        .onTopWhileFocused(p)
        .pressed(onClick, onLongClick) { p.focus(it); onFocused(it) }
        .size(w.dp, h.dp)
        .graphicsLayer { focusRise(p.value, Grow.CARD, side = CARD_ZOOM * w / 2) }
        .opensFrom(app, CARD_RADIUS.dp)
        .drawWithContent {
            val r = CARD_RADIUS.dp.toPx()
            focusGlow(FocusLight.color, p.value, radius = r)
            // Quiet, a card lets a slate through, never Día's white: its white name still reads
            if (there() < .99f) drawRoundRect(QUIET_GROUND, cornerRadius = CornerRadius(r), alpha = 1f - p.value)
            drawContent()
            focusEdge(p.value, r, gap = CARD_RING_GAP.dp.toPx())
        }) {
        Box(Modifier
            .matchParentSize()
            .graphicsLayer {
                alpha = there().let { it + (1f - it) * p.value }
                compositingStrategy = pageFade
            }
            .drawBehind { cardRest(CARD_RADIUS.dp.toPx(), p.value) }
            .picture(CARD_RADIUS.dp)
            .drawWithContent {
                drawContent()
                cardRim(CARD_RADIUS.dp.toPx())
            }, content = face)
    }
}

/**
 * A [name] in white over its own [colour], after its [picture] where it has one, the two in the card's middle: at [largest]
 * where its words fit on two lines in a card [w] wide, else as large as they do ([faceSize]), so no word is cut in two.
 */
@Composable
private fun BoxScope.NameFace(name: String, picture: ImageBitmap?, colour: Color, w: Int, largest: Int) {
    Image(remember(colour) { AppGround.of(colour) }, contentDescription = null, contentScale = ContentScale.FillBounds,
        filterQuality = FilterQuality.Low, modifier = Modifier.matchParentSize())
    val room = w - 2 * FACE_SIDE - if (picture != null) FACE_ICON + FACE_GAP else 0
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val size = remember(name, room, largest) {
        // Each word's width at the largest size, once: a width goes with its size
        val style = faceName(largest)
        fun width(word: String): Float =
            measurer.measure(word, style, maxLines = 1, softWrap = false).let { it.size.width / it.layoutInput.density.density }
        faceSize(name.split(' ').filter { it.isNotEmpty() }.map(::width), width("\u00a0"), room, largest)
    }
    Row(Modifier.align(Alignment.Center).padding(horizontal = FACE_SIDE.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FACE_GAP.dp)) {
        if (picture != null) Image(picture, contentDescription = null, contentScale = ContentScale.Fit,
            modifier = Modifier.size(FACE_ICON.dp).corners(FACE_ICON_RADIUS.dp))
        BasicText(name, style = if (picture != null) faceName(size) else faceName(size).copy(textAlign = TextAlign.Center),
            maxLines = FACE_LINES, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * A service's face (the household, 30 December 2026: «no hay logos, se ve genérico y feo»): its official [logo], square, over
 * its [name], both in the middle of its own colour; its name alone, as an app's ([NameFace]), until the logo is there.
 */
@Composable
private fun BoxScope.LogoFace(name: String, logo: ImageBitmap?, colour: Color) {
    if (logo == null) return NameFace(name, null, colour, AppCards.SERVICE_W, SERVICE_NAME)
    Image(remember(colour) { AppGround.of(colour) }, contentDescription = null, contentScale = ContentScale.FillBounds,
        modifier = Modifier.matchParentSize())
    Column(Modifier.align(Alignment.Center), Arrangement.spacedBy(LOGO_GAP.dp), Alignment.CenterHorizontally) {
        Image(logo, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(LOGO.dp).corners(LOGO_RADIUS.dp))
        BasicText(name, style = faceName(LOGO_NAME), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A service's logo, its corners, the gap under it and its name's size. */
private const val LOGO = 64
private const val LOGO_RADIUS = 14
private const val LOGO_GAP = 8
private const val LOGO_NAME = 22

/** A face's name: board 19's 800, pressed together by 2 %, white in both variants as it lies on the app's own colour. */
private fun faceName(size: Int): TextStyle = inter(size, 800, Color.White, line = size + 4, tracking = -.02f)

/**
 * The size a face's name takes: [largest], or less by twos down to [NAME_LEAST], the first at which its words ([words], their
 * widths at [largest], [space] between two) fit whole on [FACE_LINES] lines of [room].
 */
internal fun faceSize(words: List<Float>, space: Float, room: Int, largest: Int): Int {
    var size = largest
    while (size > NAME_LEAST && !fits(words, space, room * largest / size.toFloat())) size -= 2
    return size
}

/** Whether the [words] fit on [FACE_LINES] lines of [room], none broken. */
private fun fits(words: List<Float>, space: Float, room: Float): Boolean {
    var lines = 1
    var at = 0f
    for (word in words) {
        if (word > room) return false
        val next = if (at == 0f) word else at + space + word
        if (next <= room) at = next
        else {
            lines++
            at = word
        }
    }
    return lines <= FACE_LINES
}

/**
 * An app's or a service's own colour as the ground of its white name (board 19: a line of light at 135 degrees, from the colour
 * at its top left to less than half of it at its foot's right): no brighter than white words read on, no darker than a card
 * needs on the night, a grey one darker (the board's slate). Baked small, one a colour, and drawn stretched: a card's
 * gradient drawn live, twenty at once, costs the Streamer's GPU dearly.
 */
internal object AppGround {
    private const val W = 32
    private const val H = 18
    /**
     * The brightest channel at the top left, a colour's (the board's #1E3A6E) and a grey's (its #3B3F48), and the share of it
     * at the foot's right (#0E1A33, #1A1C21).
     */
    private const val TOP = .43f
    private const val GREY = .28f
    private const val FOOT = .46f
    /** How colourful it is, from a grey's share to a colour's. */
    private const val DULL = .2f
    private const val VIVID = .6f
    /** Under this a colour is none: the board's slate. */
    private const val LEAST = .1f
    val SLATE = Color(0xFF3B3F48)
    private val made = HashMap<Int, ImageBitmap>()

    fun of(colour: Color): ImageBitmap = synchronized(made) { made.getOrPut(colour.toArgb()) { paint(top(colour)) } }

    /** The colour at a card's top left. */
    fun top(colour: Color): Color {
        val most = maxOf(colour.red, colour.green, colour.blue)
        if (most < LEAST) return SLATE
        val vivid = (((most - minOf(colour.red, colour.green, colour.blue)) / most - DULL) / (VIVID - DULL)).coerceIn(0f, 1f)
        val k = (GREY + (TOP - GREY) * vivid) / most
        return Color(colour.red * k, colour.green * k, colour.blue * k)
    }

    /** The colour at its foot's right. */
    fun foot(top: Color): Color = Color(top.red * FOOT, top.green * FOOT, top.blue * FOOT)

    private fun paint(top: Color): ImageBitmap {
        val foot = foot(top)
        val pixels = IntArray(W * H)
        // CSS's 135 degrees: the light falls across the card's width and height together
        val across = AppCards.W.toFloat() / (AppCards.W + AppCards.H)
        for (y in 0 until H) for (x in 0 until W) {
            val t = across * (x + .5f) / W + (1f - across) * (y + .5f) / H
            pixels[y * W + x] = lerp(top, foot, t).toArgb()
        }
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, W, 0, 0, W, H)
        bitmap.prepareToDraw()
        return bitmap.asImageBitmap()
    }
}

/** Board 19's words and pictures: an app's name at 38 and a service's at 34; the icon 44 and its gap 14; the room at the sides. */
private const val APP_NAME = 38
private const val SERVICE_NAME = 34
private const val NAME_LEAST = 20
private const val FACE_LINES = 2
private const val FACE_ICON = 44
private const val FACE_ICON_RADIUS = 10
private const val FACE_GAP = 14
private const val FACE_SIDE = 16
/** What the household has not, or hid (the board's opacity .4); the disc on what it has (30, its tick 16). */
private const val QUIET = .4f
/** What a quiet card lets through in Día and Noche. */
private val QUIET_GROUND: Color get() = if (Brisa.look.light) Color(0xFF5F6B7A) else Color.Transparent
private const val HAVE = 30
/** A cell's room (board 11's chip with its swatch: 14 before it, 22 after its words, 12 between), its picture and its arrows. */
private const val CELL_START = 14
private const val CELL_END = 22
private const val CELL_GAP = 12
private const val CELL_PICTURE = 32
private const val CELL_ARROW = 20
