package com.nocte.tv.ui.look

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale

/**
 * The theme's wallpaper, the canvas of the screens about no title (look.md: a screen about a title shows its artwork, a
 * system screen the theme's wallpaper): Ajustes and its pages, the first-run wizard, Buscar, Inicio with the apps alone
 * (the household, 29 December 2026: Ajustes over the title's artwork was «muy difícil de leer»). Nocte's night
 * ([Look.Night]), its glow up at the right taking a breath of the theme's colour; quiet, no artwork. Baked once a theme
 * at a quarter of the screen, dithered (a dark gradient bands on the TV without it), drawn stretched: a gradient
 * stretched stays the same gradient, where one drawn live costs the Streamer's GPU dearly.
 */
object Wallpaper {
    private const val W = 480
    private const val H = 270
    /** How much of the theme's colour the glow takes, and the night around it. */
    private const val GLOW_TONE = .14f
    private const val MIDDLE_TONE = .05f
    private val made = HashMap<Theme, ImageBitmap>()

    @Synchronized
    fun of(theme: Theme): ImageBitmap = made.getOrPut(theme) { paint(Color(theme.accent)).asImageBitmap() }

    /** The night, its glow in a breath of [accent]: radial-gradient(120% 95% at 72% 26%), a circle scaled down its height. */
    internal fun paint(accent: Color): Bitmap {
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val cx = W * .72f
        val cy = H * .26f
        val rx = W * 1.2f
        val ry = H * .95f
        val colours = intArrayOf(lerp(Look.Night.glow, accent, GLOW_TONE).toArgb(),
            lerp(Look.Night.middle, accent, MIDDLE_TONE).toArgb(), Look.Night.deep.toArgb())
        val gradient = RadialGradient(cx, cy, rx, colours, floatArrayOf(0f, .58f, 1f), Shader.TileMode.CLAMP)
        gradient.setLocalMatrix(android.graphics.Matrix().apply { setScale(1f, ry / rx, cx, cy) })
        Canvas(bitmap).drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint(Paint.DITHER_FLAG).apply { shader = gradient })
        return bitmap
    }
}

/** The theme's wallpaper over the whole screen ([Wallpaper]). */
@Composable
fun WallpaperGround(modifier: Modifier = Modifier) {
    val theme = LocalLook.current.theme
    val picture = remember(theme) { Wallpaper.of(theme) }
    Image(picture, contentDescription = null, contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.Low,
        modifier = modifier.fillMaxSize())
}
