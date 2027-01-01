package com.nocte.tv.ui.look

import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/** The pieces on the screen that something opens out of, and goes back into: an app's icon ([Opens]), a widget ([CardWay]). */
internal object Cells {
    val all = ArrayList<CellNode>()

    /** [key]'s piece where it shows: that of the screen on top. */
    fun shown(key: String): CellNode? = all.lastOrNull { it.key == key && it.onView() }

    /** [key]'s piece, even under what opened out of it. */
    fun under(key: String): CellNode? = all.lastOrNull { it.key == key && it.isAttached }
}

/** What [key] names ([radius] its corners) opens out of here and comes back here ([Cells]). None, a piece nothing opens out of. */
internal fun Modifier.opensFrom(key: String?, radius: Dp): Modifier = if (key == null) this else this then CellElement(key, radius)

private data class CellElement(val key: String, val radius: Dp) : ModifierNodeElement<CellNode>() {
    override fun create() = CellNode(key, radius)
    override fun update(node: CellNode) {
        node.key = key
        node.radius = radius
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "opensFrom"
    }
}

/** A piece something opens out of: it draws as if this were not here, but for the frames what it opened is out of it. */
internal class CellNode(var key: String, var radius: Dp) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    /** Its picture, as it was taken, and how large it was. */
    var picture: GraphicsLayer? = null
        private set
    var whole = Size.Zero
        private set
    private var taking = false
    private var hidden = false

    override fun onAttach() {
        Cells.all += this
    }

    override fun onDetach() {
        Cells.all -= this
        drop()
        hidden = false
    }

    /** Its place on the screen now; none while it is not there. */
    fun place(): Rect? {
        if (!isAttached) return null
        val at = requireLayoutCoordinates()
        return if (at.isAttached && at.size.width > 0 && at.size.height > 0) at.onScreen() else null
    }

    /** Whether its middle is on the screen, and nothing over the page it is in. */
    fun onView(): Boolean {
        val at = place() ?: return false
        if (currentValueOf(LocalCovered)) return false
        val screen = requireLayoutCoordinates().findRootCoordinates().size
        return Rect(0f, 0f, screen.width.toFloat(), screen.height.toFloat()).contains(at.center)
    }

    /** Its corners where it stands at [place], as large as it is there. */
    fun round(place: Rect): Float {
        val own = with(requireDensity()) { radius.toPx() }
        val wide = requireLayoutCoordinates().size.width
        return if (wide > 0) own * place.width / wide else own
    }

    /** Its picture, taken as it next draws: the coming frame or the one after it. False where it does not draw. */
    suspend fun taken(): Boolean {
        if (!isAttached) return false
        taking = true
        invalidateDraw()
        repeat(PICTURE_FRAMES) { if (it == 0 || picture == null) withFrameNanos { } }
        taking = false
        return picture != null
    }

    fun shown(on: Boolean) {
        if (hidden == !on) return
        hidden = !on
        if (isAttached) invalidateDraw()
    }

    fun drop() {
        taking = false
        picture?.let { if (isAttached) requireGraphicsContext().releaseGraphicsLayer(it) }
        picture = null
    }

    override fun ContentDrawScope.draw() {
        if (taking) {
            this@CellNode.whole = this.size
            val made = picture ?: requireGraphicsContext().createGraphicsLayer().also {
                // One picture: it is laid down larger and fainter from frame to frame, its words never drawn again
                it.compositingStrategy = CompositingStrategy.Offscreen
                picture = it
            }
            made.record(IntSize(this.size.width.roundToInt(), this.size.height.roundToInt())) { this@draw.drawContent() }
        }
        if (!hidden) drawContent()
    }

    private companion object {
        const val PICTURE_FRAMES = 3
    }
}
