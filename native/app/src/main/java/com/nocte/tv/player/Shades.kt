package com.nocte.tv.player

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/*
 * The player's shades, baked (CLAUDE.md: a full-screen gradient drawn live cost about 30 ms a frame on the Streamer's GPU):
 * each gradient is drawn once on the CPU into one line of pixels as long as it runs on the screen, then only copied,
 * stretched across the piece. The controls' top and foot, the pause screen's dim, Ponme al día's, the end panel's scrim
 * and the channel list's.
 */

/** The shades' pictures, one per gradient and length: a few, each a single line of pixels. */
internal object Shades {
    private data class Key(val length: Int, val vertical: Boolean, val stops: List<Pair<Float, Color>>)

    private val made = HashMap<Key, ImageBitmap>()

    /** [stops] (where, 0 to 1, and the colour there) along [length] pixels, down ([vertical]) or across. */
    @Synchronized
    fun line(length: Int, vertical: Boolean, stops: List<Pair<Float, Color>>): ImageBitmap =
        made.getOrPut(Key(length, vertical, stops)) {
            val bitmap = if (vertical) Bitmap.createBitmap(1, length, Bitmap.Config.ARGB_8888)
                else Bitmap.createBitmap(length, 1, Bitmap.Config.ARGB_8888)
            val end = length.toFloat()
            val paint = Paint(Paint.DITHER_FLAG).apply {
                shader = LinearGradient(0f, 0f, if (vertical) 0f else end, if (vertical) end else 0f,
                    stops.map { it.second.toArgb() }.toIntArray(), stops.map { it.first }.toFloatArray(), Shader.TileMode.CLAMP)
            }
            Canvas(bitmap).drawRect(0f, 0f, if (vertical) 1f else end, if (vertical) end else 1f, paint)
            bitmap.prepareToDraw()
            bitmap.asImageBitmap()
        }
}

/**
 * This piece's shade: [stops] down it ([vertical]) or across it, baked at the piece's own pixels ([Shades]) and drawn
 * stretched over it, at [alpha] read where it draws.
 */
internal fun Modifier.bakedShade(vertical: Boolean, stops: List<Pair<Float, Color>>, alpha: () -> Float = WHOLE): Modifier =
    drawWithCache {
        val length = (if (vertical) size.height else size.width).roundToInt().coerceAtLeast(1)
        val picture = Shades.line(length, vertical, stops)
        val whole = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
        onDrawBehind {
            val a = alpha()
            if (a > .01f) drawImage(picture, dstSize = whole, alpha = a.coerceAtMost(1f), filterQuality = FilterQuality.Low)
        }
    }

private val WHOLE = { 1f }
