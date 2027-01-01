package com.nocte.tv.ui.look

import android.graphics.NinePatch
import android.graphics.Paint
import android.graphics.Rect as Box
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * What every piece at rest draws in every frame, baked once and stretched: its shadow ([Lift.E1]) and its rim (the light
 * along its top, the fine line all round). A page shows some twenty cards and a search forty keys, and drawing each one's
 * shadow live took eighteen pieces and its rim a path, which doubled the Streamer's render thread (30 December 2026:
 * Películas' 8 ms a frame to 16, Buscar's 10 to 26). A nine-patch is one operation however large the piece: its corners
 * whole, its sides stretched, nothing in the middle.
 */
internal object Patches {
    /** Past the piece: three of [Lift.E1]'s widest blur's sigma (12 / 2) and how far down it lies (4), with room to spare. */
    private const val MARGIN = 24
    /** The same of [Lift.E2]: what is cast by a card or an app on its way ([cast]). */
    private const val CAST_MARGIN = 126
    private const val CAST_INNER = 64
    /** Inside it, what of the same blur still changes along a side: a corner's part is at least this. */
    private const val INNER = 20

    private data class Key(val rim: Boolean, val r: Int, val margin: Int, val one: Color, val other: Color, val light: Boolean)

    private val made = HashMap<Key, NinePatch>()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val at = Box()

    /** A corner's part of a piece whose corners are [r], or null where the piece [w] by [h] is too small for two. */
    private fun corner(r: Int, inner: Int, w: Float, h: Float): Int? = max(r, inner).takeIf { 2 * it <= minOf(w, h) }

    /** [Lift.E1]'s shadow under a piece of this draw's size, [inset] in; false where the piece is too small for its picture. */
    fun shadow(scope: DrawScope, radius: Float, alpha: Float, inset: Float): Boolean = with(scope) {
        val w = size.width - 2 * inset
        val h = size.height - 2 * inset
        val r = radius.roundToInt().coerceAtMost((minOf(w, h) / 2).toInt())
        val part = corner(r, INNER.dp.roundToPx(), w, h) ?: return false
        val look = Brisa.look
        val margin = MARGIN.dp.roundToPx()
        val patch = of(Key(false, r, margin, look.shade, look.shade, look.light)) {
            bake(this, part, margin) { piece -> Lift.E1.draw(this, piece, r.toFloat(), 1f, look) }
        }
        put(patch, inset - margin, inset - margin, w + 2 * margin, h + 2 * margin, alpha)
        true
    }

    /** [Lift.E2]'s shadow round [box], solid itself: nothing is drawn under its middle. */
    fun cast(scope: DrawScope, box: Rect, radius: Float, alpha: Float) = with(scope) {
        val r = radius.roundToInt()
        val look = Brisa.look
        val margin = CAST_MARGIN.dp.roundToPx()
        val patch = of(Key(false, r, margin, look.shade, look.shade, look.light)) {
            bake(this, max(r, CAST_INNER.dp.roundToPx()), margin) { piece -> Lift.E2.draw(this, piece, r.toFloat(), 1f, look) }
        }
        put(patch, box.left - margin, box.top - margin, box.width + 2 * margin, box.height + 2 * margin, alpha)
    }

    /**
     * A rim over this draw's size: its light along the top, thinning round the corners ([top]), and its line all round
     * ([line]); a surface's unless told. False where the piece is too small.
     */
    fun rim(scope: DrawScope, radius: Float, alpha: Float, top: Color = Brisa.look.hi, line: Color = Brisa.look.edge): Boolean = with(scope) {
        val r = radius.roundToInt()
        val part = corner(r, 2.dp.roundToPx(), size.width, size.height) ?: return false
        val patch = of(Key(true, r, 0, top, line, Brisa.look.light)) {
            bake(this, part, 0) { piece ->
                val hair = 1.dp.toPx()
                drawPath(GlassLight.topLine(piece.size, r.toFloat(), hair), top)
                drawRoundRect(line, topLeft = Offset(hair / 2, hair / 2), size = Size(piece.width - hair, piece.height - hair),
                    cornerRadius = CornerRadius((r - hair / 2).coerceAtLeast(0f)), style = Stroke(hair))
            }
        }
        put(patch, 0f, 0f, size.width, size.height, alpha)
        true
    }

    private fun of(key: Key, make: () -> NinePatch): NinePatch = synchronized(made) { made.getOrPut(key, make) }

    private fun DrawScope.put(patch: NinePatch, x: Float, y: Float, w: Float, h: Float, alpha: Float) = drawIntoCanvas { canvas ->
        paint.alpha = (alpha.coerceIn(0f, 1f) * 255).roundToInt()
        // On whole pixels, so its corners stay as they were baked
        at.set(x.roundToInt(), y.roundToInt(), (x + w).roundToInt(), (y + h).roundToInt())
        patch.draw(canvas.nativeCanvas, at, paint)
    }

    /** The picture of the smallest piece with corners' parts of [part] and a pair of pixels between them to stretch, [margin] round it. */
    private fun bake(density: Density, part: Int, margin: Int, draw: DrawScope.(Rect) -> Unit): NinePatch {
        val piece = 2 * part + MIDDLE
        val side = piece + 2 * margin
        val picture = ImageBitmap(side, side)
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(picture), Size(side.toFloat(), side.toFloat())) {
            draw(Rect(Offset(margin.toFloat(), margin.toFloat()), Size(piece.toFloat(), piece.toFloat())))
        }
        val bitmap = picture.asAndroidBitmap()
        bitmap.prepareToDraw()
        return NinePatch(bitmap, chunk(margin + part, margin + part + MIDDLE), null)
    }

    private const val MIDDLE = 2

    /** Android's nine-patch chunk (Res_png_9patch): stretched from [from] to [to] both ways, its middle left out. */
    private fun chunk(from: Int, to: Int): ByteArray = ByteBuffer.allocate(CHUNK_HEAD + 4 * (2 + 2 + PARTS)).order(ByteOrder.nativeOrder()).apply {
        put(1).put(2).put(2).put(PARTS.toByte())
        position(CHUNK_HEAD)
        repeat(2) { putInt(from).putInt(to) }
        repeat(PARTS) { putInt(if (it == PARTS / 2) CLEAR else NO_COLOUR) }
    }.array()

    private const val CHUNK_HEAD = 32
    private const val PARTS = 9
    private const val NO_COLOUR = 1
    private const val CLEAR = 0
}
