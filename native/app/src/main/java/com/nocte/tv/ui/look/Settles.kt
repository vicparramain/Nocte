package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What opens over the screen and waits there (a dialog, a card's menu, Partidas' sheet, Panel rápido) comes and goes with one
 * quiet move, a page's own ([Arrival]): it fades in a touch nearer the room than it stands, while the screen under it dims, and
 * lands; it is there in [COME_S]; closed, it lifts off as it fades, sooner still ([OUT_S]). Nothing under it moves (the household, 30 December 2026: nothing heavy).
 *
 * The panel is recorded once ([settles]) and drawn over everything by the root ([SettlesSky]), the status corner under its dim
 * too; in a window with no such root it is drawn where it stands. Menos animaciones: it only fades.
 */
object Settles {
    private val moments = mutableStateListOf<Settling>()

    internal fun add(moment: Settling) {
        moments += moment
    }

    internal fun remove(moment: Settling) {
        moments -= moment
    }

    /** Something waits over the screen. */
    val up: Boolean get() = moments.isNotEmpty()

    internal const val COME_S = .18f
    internal const val OUT_S = .13f
    internal const val LAND_S = Motion.LAND_MS / 1000f
}

/** One panel's coming and going ([rememberSettling]). While it goes it takes no key ([leaving]); any key ends it at once. */
@Stable
class Settling internal constructor(private val scope: CoroutineScope) {
    /** How much of it shows, and of the dim under it. */
    internal var shown by mutableFloatStateOf(0f)
        private set
    /** How near the room it is: 1 as it starts to come, 0 in its place. */
    private var near by mutableFloatStateOf(1f)
    var leaving by mutableStateOf(false)
        private set
    internal var moving by mutableStateOf(true)
        private set
    private var gone: (() -> Unit)? = null
    private val come: () -> Unit = { rest() }
    private val left: () -> Unit = { finish() }

    internal suspend fun come() {
        // Opened again as it went
        gone = null
        Moves.over(left)
        leaving = false
        val from = shown
        moving = true
        Moves.begin(come)
        Moves.aloft(come)
        try {
            Moves.play(Settles.LAND_S, { moving && !leaving }) {
                shown = between(from, 1f, Motion.Decelerate.transform((it / Settles.COME_S).coerceIn(0f, 1f)))
                near = between(1f - from, 0f, Motion.Glide.transform((it / Settles.LAND_S).coerceIn(0f, 1f)))
            }
        } finally {
            Moves.over(come)
        }
        if (!leaving) rest()
    }

    private fun rest() {
        if (leaving) return
        shown = 1f
        near = 0f
        moving = false
    }

    /** It goes, then [onGone]: once, however often it is asked. */
    fun leave(onGone: () -> Unit) {
        if (leaving) return
        leaving = true
        gone = onGone
        val from = shown
        moving = true
        Moves.over(come)
        // The focus goes back as it is gone: the key that ends it waits for that (HeldKeys)
        Moves.begin(left, givesBack = true)
        scope.launch {
            Moves.play(Settles.OUT_S, { gone != null }) {
                val left = 1f - Motion.Decelerate.transform((it / Settles.OUT_S).coerceIn(0f, 1f))
                shown = from * left
                near = 1f - left
            }
            finish()
        }
    }

    private fun finish() {
        val then = gone ?: return
        gone = null
        shown = 0f
        Moves.over(left)
        then()
    }

    /** Its size over its own. */
    internal fun size(): Float = 1f + Motion.zoom(Motion.NEAR) * near
}

/** A panel's [Settling], coming as it is first composed; [open], false as it goes by itself, then [onClosed]. */
@Composable
fun rememberSettling(open: Boolean = true, onClosed: () -> Unit = {}): Settling {
    val scope = rememberCoroutineScope()
    val settling = remember { Settling(scope) }
    val closed by rememberUpdatedState(onClosed)
    LaunchedEffect(open) { if (open) settling.come() else settling.leave { closed() } }
    DisposableEffect(settling) {
        Settles.add(settling)
        onDispose { Settles.remove(settling) }
    }
    return settling
}

/** The panels on show, over everything: the root draws them once ([SettlesSky]) and hands this down. */
@Stable
class SettleSky {
    internal val panels = mutableStateListOf<SettleNode>()
}

val LocalSettleSky = staticCompositionLocalOf<SettleSky?> { null }

/** The panels on show ([Settles]), over the screens, their menus and the status corner: the last thing the root draws. */
@Composable
fun SettlesSky(sky: SettleSky) = Spacer(Modifier.fillMaxSize().drawBehind {
    for (i in sky.panels.indices) sky.panels[i].let { with(it) { settle() } }
})

/**
 * A panel's surface that comes and goes as [settling] has it, [radius] its corners, [inset] the room it keeps round itself; the
 * screen under it dimmed evenly ([STILL_DIM]) where [dims]. Its surface is its own ([Modifier.glass], not lifted: its shadow is
 * drawn here, with it).
 */
fun Modifier.settles(settling: Settling, radius: Dp, inset: Dp = 0.dp, dims: Boolean = true): Modifier =
    this then SettleElement(settling, radius, inset, dims)

/** The surface of what opens over the screen and waits there (a dialog's, a card's menu's), settling with [settling]; at rest without one. */
fun Modifier.floats(settling: Settling?, radius: Dp): Modifier =
    if (settling == null) glass(radius) else settles(settling, radius).glass(radius, lifted = false)

private data class SettleElement(val settling: Settling, val radius: Dp, val inset: Dp, val dims: Boolean) : ModifierNodeElement<SettleNode>() {
    override fun create() = SettleNode(settling, radius, inset, dims)
    override fun update(node: SettleNode) {
        node.settling = settling
        node.radius = radius
        node.inset = inset
        node.dims = dims
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "settles"
    }
}

internal class SettleNode(settling: Settling, var radius: Dp, var inset: Dp, var dims: Boolean) : Modifier.Node(), DrawModifierNode,
    CompositionLocalConsumerModifierNode {
    var settling by mutableStateOf(settling)
    private var layer by mutableStateOf<GraphicsLayer?>(null)
    private var size by mutableStateOf(Size.Zero)
    private var sky: SettleSky? = null

    override fun onAttach() {
        sky = currentValueOf(LocalSettleSky)?.also { it.panels += this }
    }

    override fun onDetach() {
        sky?.panels?.remove(this)
        sky = null
        layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        layer = null
    }

    override fun ContentDrawScope.draw() {
        val made = layer ?: requireGraphicsContext().createGraphicsLayer().also { layer = it }
        this@SettleNode.size = size
        made.record(IntSize(size.width.roundToInt(), size.height.roundToInt())) { this@draw.drawContent() }
        if (sky != null) return
        val at = place() ?: return
        translate(-at.left, -at.top) { settle() }
    }

    private fun place(): Rect? {
        if (!isAttached || size.width <= 0f) return null
        return requireLayoutCoordinates().takeIf { it.isAttached }?.onScreen()
    }

    /** The screen dimmed, the panel's shadow and the panel, in the screen's own coordinates. */
    fun DrawScope.settle() {
        val picture = layer ?: return
        val flat = place() ?: return
        val screen = requireLayoutCoordinates().findRootCoordinates().size
        val shows = settling.shown
        if (dims) drawRect(STILL_DIM, Offset.Zero, Size(screen.width.toFloat(), screen.height.toFloat()), alpha = shows)
        if (shows <= .004f) return
        val s = settling.size()
        val box = Rect(Offset(flat.center.x - flat.width * s / 2, flat.center.y - flat.height * s / 2), Size(flat.width * s, flat.height * s))
        val round = with(requireDensity()) { radius.toPx() }
        val room = with(requireDensity()) { inset.toPx() }
        translate(box.left, box.top) {
            scale(s, s, Offset.Zero) {
                inset(room, room, size.width - flat.width + room, size.height - flat.height + room) { lift(Lift.E3, round, shows) }
            }
        }
        picture.alpha = shows
        // Moving, one picture that fades as a whole; at rest its pieces draw as they are, what reaches past its edges too
        picture.compositingStrategy = if (settling.moving) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        picture.pivotOffset = Offset.Zero
        picture.scaleX = s
        picture.scaleY = s
        picture.translationX = box.left
        picture.translationY = box.top
        drawLayer(picture)
    }
}
