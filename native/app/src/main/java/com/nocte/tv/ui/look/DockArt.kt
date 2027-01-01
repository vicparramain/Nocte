package com.nocte.tv.ui.look

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.asImageBitmap
import com.nocte.tv.apps.DockMark
import kotlin.math.min

/**
 * An app's icon as the dock's cell shows it, [side] pixels square, baked once: [made]'s mark at the one size every mark has, on
 * its ground under the dock's one light. [picture] is the icon as it shows, for one with no mark: it fills the cell whole.
 */
fun dockArt(made: DockMark.Made, picture: Bitmap, side: Int): Bitmap {
    val out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val s = side.toFloat()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    fun light(top: Int, foot: Int) {
        paint.shader = LinearGradient(s * .3f, 0f, s * .7f, s, top, foot, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, s, s, paint)
        paint.shader = null
    }
    val pixels = made.mark
    if (pixels == null) {
        canvas.drawColor(made.ground)
        canvas.drawBitmap(picture, null, RectF(0f, 0f, s, s), paint)
        light(WHOLE_TOP, WHOLE_FOOT)
    } else {
        light(DockMark.mix(made.ground, DockMark.WHITE, .07f), DockMark.mix(made.ground, DockMark.NIGHT, .36f))
        val (l, t, r, b) = DockMark.box(pixels, made.side)
        val scale = min(s * DOCK_MARK_W / (r - l), s * DOCK_MARK_H / (b - t))
        val w = (r - l) * scale
        val h = (b - t) * scale
        val mark = Bitmap.createBitmap(pixels, made.side, made.side, Bitmap.Config.ARGB_8888)
        canvas.drawBitmap(mark, Rect(l, t, r, b), RectF((s - w) / 2, (s - h) / 2, (s + w) / 2, (s + h) / 2), paint)
        mark.recycle()
    }
    out.prepareToDraw()
    return out
}

/** The same app at any size ([Opens]): its ground, to be stretched, and its [mark][DockMark.Made.mark] alone, or its whole [picture] where it has none. */
internal fun dockFace(made: DockMark.Made, picture: Bitmap): AppFace {
    val ground = Bitmap.createBitmap(GROUND_W, GROUND_H, Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    paint.shader = LinearGradient(GROUND_W * .3f, 0f, GROUND_W * .7f, GROUND_H.toFloat(), DockMark.mix(made.ground, DockMark.WHITE, .07f),
        DockMark.mix(made.ground, DockMark.NIGHT, .36f), Shader.TileMode.CLAMP)
    Canvas(ground).drawRect(0f, 0f, GROUND_W.toFloat(), GROUND_H.toFloat(), paint)
    val pixels = made.mark
    val mark = if (pixels != null) {
        val (l, t, r, b) = DockMark.box(pixels, made.side)
        val whole = Bitmap.createBitmap(pixels, made.side, made.side, Bitmap.Config.ARGB_8888)
        Bitmap.createBitmap(whole, l, t, r - l, b - t)
    } else Bitmap.createBitmap(picture.width, picture.height, Bitmap.Config.ARGB_8888).also {
        // An icon that is a picture stays one, its corners the dock's
        paint.shader = BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val round = it.width * DOCK_CELL_RADIUS / DOCK_CELL.toFloat()
        Canvas(it).drawRoundRect(RectF(0f, 0f, it.width.toFloat(), it.height.toFloat()), round, round, paint)
    }
    ground.prepareToDraw()
    mark.prepareToDraw()
    return AppFace(ground.asImageBitmap(), mark.asImageBitmap())
}

/** An app's ground, in pixels: a light of two tones, made to be stretched. */
private const val GROUND_W = 48
private const val GROUND_H = 27

/** The box every mark fits in, of the cell. */
internal const val DOCK_MARK_W = .6f
internal const val DOCK_MARK_H = .5f
/** The same light over a picture that fills its cell. */
private const val WHOLE_TOP = 0x12FFFFFF
private const val WHOLE_FOOT = 0x5C05070A
