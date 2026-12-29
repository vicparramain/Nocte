package com.nocte.tv.ui.look

import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusRequesterModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The edge's bump, in the whole app (the household, 13 December 2026: «el efecto de rebote en los bordes de las cosas que
 * hay en Inicio no está en el resto de la aplicación»): a key that finds nothing that way bumps the focused piece
 * [EDGE_BUMP] dp toward it and back, as Vesper Home's nudge does at a row's ends ([nudge]), on every screen and in every
 * direction. The screen's root ([edgeBumps]) asks the focus to move; where it cannot (an edge, or a way a screen closed),
 * the piece that has the focus bumps: each of the kit's pieces registers itself as it takes the focus ([bumps]).
 * Menos animaciones keeps the stop, not the bump.
 */
object EdgeBump {
    /** The focused piece, as it said so; none while the focus is on something that does not bump. */
    internal var focused: BumpNode? = null

    /** A screen's own stop (a key it takes and goes nowhere with, as Left on Ajustes' rail): the focused piece bumps. */
    fun bump(direction: FocusDirection) {
        focused?.bump(direction)
    }

    /**
     * Whether the focused piece stands at the screen's left, by the content's gutter ([Cinema.EDGE] and 48): Left past it
     * opens the rail, and nowhere else (not from a dialog in the middle of the screen, nor from a row's fifth card). A
     * focus on no piece of the kit (an empty page's own) stands nowhere in particular: Left opens it too.
     */
    fun atLeftEdge(): Boolean = focused?.leftWithin(Cinema.EDGE + 48f) ?: true
}

/** How far a piece goes against an edge: Vesper Home's nudge's 6 dp. */
private const val EDGE_BUMP = 6f
private const val OUT_MS = 70
private const val BACK_MS = 140

/**
 * This piece bumps at an edge while it has the focus. It goes first in the piece's modifiers, before its focus target (its
 * clickable or focusable), so it hears that target's focus and moves all the piece draws. It moves the piece where it is
 * placed, with no layer of its own.
 */
fun Modifier.bumps(): Modifier = this then BumpElement

private data object BumpElement : ModifierNodeElement<BumpNode>() {
    override fun create() = BumpNode()
    override fun update(node: BumpNode) {}
}

/**
 * A piece's bump, and its handle on the piece's focus: as a requester node before the piece's focus target, it can give the
 * focus back to the piece (the rail's Right, TopMenu's RailState.leave).
 */
internal class BumpNode : Modifier.Node(), FocusEventModifierNode, FocusRequesterModifierNode, LayoutModifierNode {
    /** Where the bump has the piece now, in dp; read where it is placed, so a bump re-places it alone. */
    private var shift by mutableStateOf(Offset.Zero)
    private var job: Job? = null

    override fun onFocusEvent(focusState: FocusState) {
        if (focusState.isFocused) EdgeBump.focused = this
        else if (EdgeBump.focused === this) EdgeBump.focused = null
    }

    /** Whether the piece's left stands within [reach] dp of the screen's. */
    internal fun leftWithin(reach: Float): Boolean = isAttached && runCatching {
        requireLayoutCoordinates().positionInRoot().x <= with(requireDensity()) { reach.dp.toPx() }
    }.getOrDefault(false)

    override fun onDetach() {
        if (EdgeBump.focused === this) EdgeBump.focused = null
        job = null
        shift = Offset.Zero
    }

    fun bump(direction: FocusDirection) {
        if (!isAttached || Motion.moves <= 0f) return
        val to = when (direction) {
            FocusDirection.Left -> Offset(-EDGE_BUMP, 0f)
            FocusDirection.Right -> Offset(EDGE_BUMP, 0f)
            FocusDirection.Up -> Offset(0f, -EDGE_BUMP)
            FocusDirection.Down -> Offset(0f, EDGE_BUMP)
            else -> return
        }
        job?.cancel()
        job = coroutineScope.launch {
            animate(Offset.VectorConverter, shift, to, animationSpec = tween(OUT_MS, easing = Motion.Decelerate)) { value, _ ->
                shift = value
            }
            animate(Offset.VectorConverter, shift, Offset.Zero, animationSpec = tween(BACK_MS, easing = Motion.Decelerate)) { value, _ ->
                shift = value
            }
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            val at = shift
            placeable.place(at.x.dp.roundToPx(), at.y.dp.roundToPx())
        }
    }
}

/**
 * What Left does past a screen's left edge, where nothing of the screen lies further left: MainActivity's root and the shots'
 * stage give the rail's way in (TopMenu's RailState.focus); true where it took the focus. None elsewhere (Panel rápido).
 */
val LocalLeftEdge = staticCompositionLocalOf<(() -> Boolean)?> { null }

/**
 * The screen's root: an arrow no piece took moves the focus, as Compose would; where the focus cannot move, Left goes to
 * the rail ([LocalLeftEdge]) where there is one, and otherwise the focused piece bumps ([bumps]) and the key goes on as
 * before, so what an unmoved focus did still happens.
 */
fun Modifier.edgeBumps(): Modifier = composed {
    val focus = LocalFocusManager.current
    val leftEdge = LocalLeftEdge.current
    onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
        val direction = when (event.key) {
            Key.DirectionLeft -> FocusDirection.Left
            Key.DirectionRight -> FocusDirection.Right
            Key.DirectionUp -> FocusDirection.Up
            Key.DirectionDown -> FocusDirection.Down
            else -> return@onKeyEvent false
        }
        if (focus.moveFocus(direction)) return@onKeyEvent true
        if (direction == FocusDirection.Left && leftEdge?.invoke() == true) return@onKeyEvent true
        EdgeBump.focused?.bump(direction)
        false
    }
}
