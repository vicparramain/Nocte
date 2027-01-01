package com.nocte.tv.ui.look

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.min
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A piece carried by hand (the household, 30 December 2026: «mover fichas del dock se deberían sentir igual que mover los
 * widgets»): Mover, and it stands a little off the others; the arrows take it straight to its next place, and those in its way
 * make room as quickly. The same for a widget, a cell of the dock and a row of any list the household orders.
 */
object Carries {
    /** How a carried piece goes to its next place, and how those in its way make room: a lazy list's own placement takes it. */
    fun <T> place(): FiniteAnimationSpec<T> = Motion.glide(Motion.MOVE_MS)
}

/**
 * A piece the household may carry, [lifted] while it does. [glides]: it goes to a new place in its parent by itself (the
 * desktop, the dock, a column); in a lazy list the list takes it there ([Carries.place]). On the piece, before its press.
 */
fun Modifier.carried(lifted: Boolean, glides: Boolean = false): Modifier = this.zIndex(if (lifted) 1f else 0f).then(CarriedElement(lifted, glides))

/** A lazy list's item: taken away, it fades where it stands, and the rest close the gap, or open one. */
fun LazyItemScope.givesWay(): Modifier = Modifier.animateItem(fadeInSpec = null, placementSpec = Carries.place(), fadeOutSpec = Motion.fade(Motion.MOVE_MS))

private data class CarriedElement(val lifted: Boolean, val glides: Boolean) : ModifierNodeElement<CarriedNode>() {
    override fun create() = CarriedNode(lifted, glides)
    override fun update(node: CarriedNode) {
        node.glides = glides
        node.hold(lifted)
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "carried"
    }
}

private class CarriedNode(private var lifted: Boolean, var glides: Boolean) : Modifier.Node(), LayoutModifierNode {
    /** 1 in the hand, 0 in its place. */
    private val height = Animatable(if (lifted) 1f else 0f)
    private val shift = Animatable(Offset.Zero, Offset.VectorConverter)
    /** Its own layer only while something of this moves it. */
    private var moving by mutableStateOf(lifted)
    private var last: Offset? = null
    private var hand: Job? = null
    private var glide: Job? = null

    override fun onDetach() {
        last = null
    }

    fun hold(on: Boolean) {
        if (lifted == on) return
        lifted = on
        if (!isAttached) return
        moving = true
        hand?.cancel()
        hand = coroutineScope.launch {
            height.animateTo(if (on) 1f else 0f, Carries.place())
            rest()
        }
    }

    private fun rest() {
        if (!lifted && height.value == 0f && shift.value == Offset.Zero) moving = false
    }

    /** Its place in its parent has changed: it goes there from where it is seen. */
    private fun placed(at: LayoutCoordinates) {
        if (!glides) return
        val to = at.positionInParent()
        val from = last
        last = to
        if (from == null || from == to || Motion.less || !isAttached) return
        moving = true
        val start = shift.value + from - to
        glide?.cancel()
        glide = coroutineScope.launch {
            shift.snapTo(start)
            shift.animateTo(Offset.Zero, Carries.place())
            rest()
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            coordinates?.let(::placed)
            if (moving) placeable.placeWithLayer(0, 0, layerBlock = layer) else placeable.place(0, 0)
        }
    }

    private val layer: GraphicsLayerScope.() -> Unit = {
        val s = 1f + GROWS * height.value * min(1f, WIDEST * density / size.width.coerceAtLeast(1f))
        scaleX = s
        scaleY = s
        translationX = shift.value.x
        translationY = shift.value.y - UP.dp.toPx() * height.value
    }

    private companion object {
        const val GROWS = .04f
        const val UP = 6
        /** A piece wider than this grows by as many pixels as one of this width: a whole row is not a widget. */
        const val WIDEST = 344f
    }
}
