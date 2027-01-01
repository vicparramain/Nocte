package com.nocte.tv.ui.look

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.min

/**
 * How a widget's mini app comes and goes (the household, 31 December 2026: «con un efecto como de extenderse desde el widget»): its card
 * stretches out of the widget it was pressed on ([from], in board pixels) to nearly the whole screen, along one soft curve
 * ([Motion.Grow]), the widget itself ([cell]) melting into what it opens, while the desktop round it dims; closed, it draws in and is its
 * widget again. What it holds is there before it moves, so no frame of its way is a long one, and the desktop under it is one picture
 * ([setBack]). With no widget to come out of, or with Menos animaciones, it fades where it stands. [whole]: there already (the shots). A
 * screen of its own never: [MiniCard] draws it.
 */
@Stable
class CardWay(whole: Boolean = false, private val cell: String? = null, private val from: () -> Rect? = { null }) : Over {
    /** How far it is on its way out of the widget: 0 in it, 1 in its place. */
    private val grown = Animatable(if (whole) 1f else 0f)
    private var out by mutableStateOf<Rect?>(null)
    /** The widget it is out of, with its picture, on its way. */
    private var widget by mutableStateOf<CellNode?>(null)

    /** It comes: [whole] once it stands in its place. */
    suspend fun come(whole: () -> Unit = {}) {
        out = if (Motion.less) null else from()
        take()
        // What it holds is on the screen's own memory by now, unseen: its first frame, the longest, is over
        withFrameNanos { }
        Moves.steady(grown, 1f, if (out == null) Motion.PAGE_IN_MS else Motion.GROW_MS, if (out == null) Motion.Glide else Motion.Grow)
        let()
        whole()
    }

    /** It goes back into its widget, wherever that stands now. */
    suspend fun go() {
        out = if (Motion.less) null else from()
        take()
        Moves.steady(grown, 0f, if (out == null) Motion.PAGE_OUT_MS else Motion.DRAW_IN_MS, if (out == null) Motion.Decelerate else Motion.Grow)
        let()
    }

    private suspend fun take() {
        widget = if (out == null) null else cell?.let(Cells::under)?.takeIf { it.taken() }
    }

    private fun let() {
        widget?.drop()
        widget = null
    }

    override fun dim(): Float = grown.value

    override fun covers(scope: DrawScope): Pair<Rect, Float>? = if (out == null && grown.value < 1f) null else box(scope) to radius(scope)

    private fun box(density: Density): Rect {
        val place = PLACE.inPixels(density)
        return out?.let { between(it.inPixels(density), place, grown.value) } ?: place
    }

    private fun radius(density: Density): Float =
        if (out == null) PANEL_RADIUS * density.density else between(WIDGET_RADIUS.toFloat(), PANEL_RADIUS.toFloat(), grown.value) * density.density

    /** How much of what it holds is there to be read: all of it, the card's ground with it, by [READ_BY] of the way. */
    private fun read(): Float = if (out == null) grown.value else ((grown.value - READ_FROM) / (READ_BY - READ_FROM)).coerceIn(0f, 1f)

    /** Under what it holds: its shadow, and until that is whole, the widget's surface turning into the card's. */
    internal fun DrawScope.card() {
        val much = grown.value
        if (much <= 0f && widget == null) return
        val box = box(this)
        castShadow(box, PANEL_RADIUS * density, if (out == null) much else much * (2f - much))
        if (out != null && read() < 1f) drawRoundRect(lerp(Brisa.look.surface, Brisa.look.panel, much), box.topLeft, box.size, CornerRadius(radius(this)))
    }

    /** Over what it holds: the widget it is out of, giving way to it. */
    internal fun DrawScope.widget() {
        val from = widget ?: return
        val picture = from.picture ?: return
        val left = 1f - (grown.value / MELTS_BY)
        if (left <= .01f) return
        val box = box(this)
        val size = min(box.width / from.whole.width, box.height / from.whole.height)
        picture.alpha = left
        picture.pivotOffset = Offset.Zero
        picture.scaleX = size
        picture.scaleY = size
        picture.translationX = box.left
        picture.translationY = box.top
        drawLayer(picture)
    }

    /** What it holds, laid out in the card's place: as large as the card is on its way, cut to it. */
    internal fun GraphicsLayerScope.holds() {
        val much = grown.value
        if (much >= 1f) return
        compositingStrategy = CompositingStrategy.Offscreen
        alpha = read()
        if (out == null) return
        val box = box(this)
        val place = PLACE.inPixels(this)
        val size = box.width / place.width
        transformOrigin = TransformOrigin(0f, 0f)
        scaleX = size
        scaleY = size
        translationX = box.left - place.left * size
        translationY = box.top - place.top * size
        clip = true
        shape = CardCut(Rect(place.left, place.top, place.right, place.top + min(place.height, box.height / size)), radius(this) / size)
    }

    internal companion object {
        /** The card's place, in board pixels. */
        val PLACE = Rect(MiniGrid.CARD_X.toFloat(), MiniGrid.CARD_Y.toFloat(), (MiniGrid.CARD_X + MiniGrid.CARD_W).toFloat(), MiniGrid.FOOT.toFloat())
        /** By here, of its way, the widget has melted, and from the one to the other what it opens comes. */
        private const val MELTS_BY = .4f
        private const val READ_FROM = .1f
        private const val READ_BY = .6f
    }
}

private fun Rect.inPixels(density: Density): Rect = Rect(left * density.density, top * density.density, right * density.density, bottom * density.density)

private class CardCut(private val box: Rect, private val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = Outline.Rounded(RoundRect(box, CornerRadius(radius)))
}

/** The card where it stands, for what fills it whole (El tiempo's sky). */
private object CardPlaceShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(RoundRect(CardWay.PLACE.inPixels(density), CornerRadius(PANEL_RADIUS * density.density)))
}

/** How the card round this comes and goes, its host's (MainActivity's PageHost); without one it stands whole. */
val LocalCardWay = staticCompositionLocalOf { CardWay(whole = true) }

/**
 * A mini app's card, nearly the whole screen, over the desktop, which shows round it: a widget opened, never a page. What it holds is
 * laid out by the screen ([MiniGrid]); [ground], what fills the card under it instead of a panel's surface. Not [seen], it draws nothing.
 */
@Composable
fun MiniCard(seen: Boolean, modifier: Modifier = Modifier, ground: (@Composable () -> Unit)? = null, content: @Composable BoxScope.() -> Unit) {
    val way = LocalCardWay.current
    Box(modifier.fillMaxSize().drawWithContent {
        if (!seen) return@drawWithContent
        with(way) {
            card()
            this@drawWithContent.drawContent()
            widget()
        }
    }) {
        // The card's surface goes with what it holds, one picture on its way
        Box(Modifier.fillMaxSize().graphicsLayer { with(way) { holds() } }.drawBehind {
            if (ground == null) inPlace { surface(Brisa.look.panel, PANEL_RADIUS * density, lift = null) }
        }) {
            if (ground != null) Box(Modifier.fillMaxSize().drawWithContent {
                drawContent()
                inPlace { rim(PANEL_RADIUS * density) }
            }.clip(CardPlaceShape)) { ground() }
            content()
        }
    }
}

private inline fun DrawScope.inPlace(draw: DrawScope.() -> Unit) {
    val place = CardWay.PLACE.inPixels(this)
    inset(place.left, place.top, size.width - place.right, size.height - place.bottom) { draw() }
}
