package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The desktop going to rest and coming back (the household, 30 December 2026: «levantarse de la pantalla hacia fuera, siendo fuera la
 * casa»; and the day after: «recupera el efecto piedras, pero hazlo smooth y fluido»). Each piece lifts off the screen towards the room,
 * larger and fainter, one after another, and leaves the landscape and the hour; a key, and they come back down and settle where they
 * were. No press before it and no bounce after it, as on 30 December: one spring that never passes its end, so a piece turns back from
 * wherever it is with no jolt. Who asks for it is dream/DeskRest.kt; each piece says it goes with [stone].
 *
 * A piece in the air is a picture of itself, on the GPU before anything moves, so a frame draws no piece again; all are laid down over the
 * screen in one place ([StoneSky]), the highest last. A key while they come down puts them all in their places at once ([Moves]).
 */
object Stones {
    enum class Where { SHOWN, GOING, GONE, COMING }

    var where by mutableStateOf(Where.SHOWN)
        private set

    /** The pieces are not all in their places: gone, or on their way. */
    val away: Boolean get() = where != Where.SHOWN

    /** On their way now, going or coming. */
    val moving: Boolean get() = where == Where.GOING || where == Where.COMING

    /** Seconds into the move. */
    internal var clock by mutableFloatStateOf(0f)
        private set
    /** Which pictures of the pieces are wanted: one more as they set off from the screen, or from out of sight. */
    internal var take by mutableIntStateOf(0)
        private set
    /** They are over the screen ([StoneSky]) and no longer where they stand. */
    internal var out by mutableStateOf(false)
        private set
    internal val pieces = ArrayList<StoneNode>()
    private val end: () -> Unit = ::rest

    suspend fun go() {
        if (where != Where.SHOWN) return
        pieces.forEach { it.sets(0f, 0f, it.turn * StoneWay.RISE_STEP) }
        clock = 0f
        take++
        where = Where.GOING
        pictured()
        out = true
        Moves.play(StoneWay.RISE_S, { where == Where.GOING }) { clock = it }
        if (where != Where.GOING) return
        where = Where.GONE
        pieces.forEach { it.drop() }
    }

    /** Back, each from as high as it is and as fast as it goes: a key may come while they lift. */
    suspend fun come() {
        if (where == Where.SHOWN) return
        val turned = where == Where.GOING && out
        pieces.forEach { if (turned) it.sets(height(it), speed(it), 0f) else it.sets(1f, 0f, it.back * StoneWay.FALL_STEP) }
        clock = 0f
        if (!turned) take++
        out = true
        where = Where.COMING
        Moves.begin(end)
        Moves.aloft(end)
        if (!turned) pictured()
        Moves.play(StoneWay.FALL_S, { where == Where.COMING }) { clock = it }
        rest()
    }

    /** Gone from the start: what comes comes without them (Buenos días). */
    fun leave() {
        if (where != Where.SHOWN) return
        out = true
        where = Where.GONE
    }

    /** All there at once: what showed the desktop at rest is gone. */
    fun rest() {
        Moves.over(end)
        if (where == Where.SHOWN) return
        where = Where.SHOWN
        out = false
        pieces.forEach { it.drop() }
    }

    /** The frame that takes their pictures, and the one that puts them on the GPU, before anything moves. */
    private suspend fun pictured() = repeat(2) { withFrameNanos { } }

    /** How high [stone] is now: 0 on the screen, 1 with the household. */
    internal fun height(stone: StoneNode): Float = when (where) {
        Where.SHOWN -> 0f
        Where.GONE -> 1f
        Where.GOING -> StoneWay.at(clock - stone.wait, stone.from, stone.speed, 1f, StoneWay.RISE)
        Where.COMING -> StoneWay.at(clock - stone.wait, stone.from, stone.speed, 0f, StoneWay.FALL)
    }

    private fun speed(stone: StoneNode): Float =
        if (where == Where.GOING) StoneWay.speed(clock - stone.wait, stone.from, stone.speed, 1f, StoneWay.RISE) else 0f
}

/** A piece's way, pure (StoneWayTest): a spring that comes to its end without passing it, its height by the seconds since its turn. */
internal object StoneWay {
    /** How quick the spring is, going and coming. */
    const val RISE = 4.4f
    const val FALL = 9.5f
    /** Between one piece's turn and the next. */
    const val RISE_STEP = .055f
    const val FALL_STEP = .032f
    /** The last one's turn, and its way until nothing of it can be told from its end. */
    const val RISE_S = 6 * RISE_STEP + 3.1f / RISE
    const val FALL_S = 7 * FALL_STEP + 9.5f / FALL
    /** How much nearer the household it is at the top: its size there, over its own. */
    private const val NEARER = .7f
    /** It is out of sight before the top, where the spring is slow. */
    private const val GONE_BY = .76f
    private const val WHOLE_TO = .06f

    fun at(seconds: Float, from: Float, speed: Float, to: Float, pace: Float): Float {
        if (seconds <= 0f) return from
        val far = from - to
        return to + (far + (speed + pace * far) * seconds) * exp(-pace * seconds)
    }

    fun speed(seconds: Float, from: Float, speed: Float, to: Float, pace: Float): Float {
        if (seconds <= 0f) return speed
        val far = from - to
        val b = speed + pace * far
        return (b - pace * (far + b * seconds)) * exp(-pace * seconds)
    }

    fun size(height: Float): Float = 1f + NEARER * height

    fun shows(height: Float): Float = ((GONE_BY - height) / (GONE_BY - WHOLE_TO)).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

    /** Its shadow on what is under it: there as it leaves the screen, gone well before the piece, which would show it through itself. */
    fun shade(height: Float): Float = shows(height).let { it * it * it * it } * min(1f, height.coerceAtLeast(0f) * 5f)
}

/**
 * A piece of the desktop, or of the status corner, that is not there while the desktop rests ([Stones]): [turn] and [back], its turn
 * going (0 to 6) and coming (0 to 7); [solid], a thing with a surface, which casts a shadow (words alone cast none); [radius], its corners.
 */
fun Modifier.stone(turn: Int, back: Int, solid: Boolean = true, radius: Int = CARD_RADIUS): Modifier = this then StoneElement(turn, back.coerceAtMost(7), solid, radius)

private data class StoneElement(val turn: Int, val back: Int, val solid: Boolean, val radius: Int) : ModifierNodeElement<StoneNode>() {
    override fun create() = StoneNode(turn, back, solid, radius)
    override fun update(node: StoneNode) {
        node.turn = turn
        node.back = back
        node.solid = solid
        node.radius = radius
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "stone"
    }
}

internal class StoneNode(var turn: Int, var back: Int, var solid: Boolean, var radius: Int) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    private var place: LayoutCoordinates? = null
    /** Its picture, with room round it for its light and its shadow; there only while it moves. */
    var picture: GraphicsLayer? = null
        private set
    /** The [Stones.take] its picture is of. */
    private var pictured = -1
    var at = Offset.Zero
        private set
    var size = Size.Zero
        private set
    /** Where its move starts, how fast it was going, and its turn in it. */
    var from = 0f
        private set
    var speed = 0f
        private set
    var wait = 0f
        private set
    /** Its height in this frame, kept while the sky orders them. */
    var height = 0f

    fun sets(from: Float, speed: Float, wait: Float) {
        this.from = from
        this.speed = speed
        this.wait = wait
    }

    override fun onAttach() {
        Stones.pieces += this
        // One come while they are away is away too
        sets(if (Stones.where == Stones.Where.GONE) 1f else 0f, 0f, 0f)
    }

    override fun onDetach() {
        Stones.pieces -= this
        drop()
    }

    fun drop() {
        picture?.let { if (isAttached) requireGraphicsContext().releaseGraphicsLayer(it) }
        picture = null
        pictured = -1
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        place = coordinates
    }

    override fun ContentDrawScope.draw() {
        if (!Stones.away) return drawContent()
        if (!Stones.out) drawContent()
        if (Stones.where == Stones.Where.GONE || pictured == Stones.take) return
        pictured = Stones.take
        val room = ROOM.dp.roundToPx()
        val made = picture ?: requireGraphicsContext().createGraphicsLayer().also {
            // One picture, moved as it is: its words are not drawn again at every size
            it.compositingStrategy = CompositingStrategy.Offscreen
            picture = it
        }
        val own = this.size
        this@StoneNode.size = own
        at = place?.takeIf { it.isAttached }?.positionInRoot() ?: Offset.Zero
        made.record(IntSize(own.width.roundToInt() + 2 * room, own.height.roundToInt() + 2 * room)) {
            translate(room.toFloat(), room.toFloat()) { this@draw.drawContent() }
        }
    }

    companion object {
        /** Past the piece, for its shadow at rest, its focus' light and the name over the dock's app. */
        const val ROOM = 72
    }
}

/** The pieces in the air, over everything of the desktop, the status corner's too: dream/DeskRest.kt draws it once. */
@Composable
fun StoneSky() {
    if (Stones.away) Spacer(Modifier.fillMaxSize().drawBehind { stones() })
}

private val HIGHEST_LAST = Comparator<StoneNode> { a, b -> a.height.compareTo(b.height) }
private val flying = ArrayList<StoneNode>()

private fun DrawScope.stones() {
    if (!Stones.moving) return
    // Read here, whatever there is to draw: the next frame follows it
    val first = Stones.clock == 0f
    val less = Motion.less
    flying.clear()
    Stones.pieces.forEach { if (it.picture != null) { it.height = Stones.height(it); flying += it } }
    flying.sortWith(HIGHEST_LAST)
    val middle = Offset(size.width / 2, size.height / 2)
    val room = StoneNode.ROOM.dp.roundToPx()
    for (stone in flying) {
        val picture = stone.picture ?: continue
        val h = stone.height
        val shows = if (!Stones.out) 0f else StoneWay.shows(h)
        // Before the first step each is laid down all but unseen, so that its picture is on the GPU
        if (shows <= .004f && !first) continue
        val scale = if (less) 1f else StoneWay.size(h)
        val own = Offset(stone.at.x + stone.size.width / 2, stone.at.y + stone.size.height / 2)
        val centre = middle + (own - middle) * scale
        if (stone.solid && !less && shows > .004f) {
            val wide = Size(stone.size.width * scale, stone.size.height * scale)
            castShadow(Rect(Offset(centre.x - wide.width / 2, centre.y - wide.height / 2), wide), stone.radius.dp.toPx() * scale, StoneWay.shade(h))
        }
        picture.alpha = shows.coerceAtLeast(PRIMED)
        picture.pivotOffset = Offset(stone.size.width / 2 + room, stone.size.height / 2 + room)
        picture.scaleX = scale
        picture.scaleY = scale
        picture.translationX = centre.x - stone.size.width / 2 - room
        picture.translationY = centre.y - stone.size.height / 2 - room
        drawLayer(picture)
    }
}

/** What nobody sees and the GPU draws all the same. */
private const val PRIMED = .008f
