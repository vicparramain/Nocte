package com.nocte.tv.ui.look

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.ceil
import kotlin.math.floor

/** What opens out of a piece of a screen, as the screen under it sees it: how far it has dimmed, and what is wholly covered. */
internal interface Over {
    /** 0 as it was, 1 as dim as it goes ([STILL_DIM]). */
    fun dim(): Float
    /** The solid box over it on a screen [size] large, and its corners; none while anything shows through it. */
    fun covers(scope: DrawScope): Pair<Rect, Float>?
}

/**
 * The screen under what opens out of one of its pieces, a widget's card ([CardWay]) or an app ([Opens]): while it is [on] it is one
 * picture, drawn once, laid down dimmed in the same stroke and only round what covers it. Drawn whole in every frame, its dim over it and
 * three wide shadows over that, it took the Streamer twice a frame's time (31 December 2026: 31 ms of its GPU, 41 frames a second, and the
 * household's «se siente un poco tosco»).
 */
internal fun Modifier.setBack(on: () -> Boolean, over: () -> Over?): Modifier = this
    .drawWithContent {
        val covered = if (on()) over()?.covers(this) else null
        if (covered == null) drawContent() else round(covered.first, covered.second)
    }
    .graphicsLayer {
        if (!on()) return@graphicsLayer
        compositingStrategy = CompositingStrategy.Offscreen
        val dim = over()?.dim() ?: 0f
        if (dim > .004f) colorFilter = STILL_DIM.let { ColorFilter.tint(it.copy(alpha = it.alpha * dim), BlendMode.SrcAtop) }
    }

/** What is round [box] alone, whose corners are [radius]. */
private fun ContentDrawScope.round(box: Rect, radius: Float) {
    val top = ceil(box.top + radius)
    val foot = floor(box.bottom - radius)
    val left = ceil(box.left + radius)
    val right = floor(box.right - radius)
    if (foot <= top || right <= left) return drawContent()
    fun part(l: Float, t: Float, r: Float, b: Float) {
        if (r > l && b > t) clipRect(l, t, r, b) { this@round.drawContent() }
    }
    // Wholly covered, it stays there all the same, its picture ready for when it shows again
    part(0f, 0f, size.width, top.coerceAtLeast(1f))
    part(0f, foot, size.width, size.height)
    part(0f, top, left, foot)
    part(right, top, size.width, foot)
}

/**
 * The shadow of something that moves over the screen, solid itself: a piece's under the focus ([Lift.E2]), baked, its middle left out,
 * where a panel's three wide ones, drawn live, were each as large as the screen.
 */
internal fun DrawScope.castShadow(box: Rect, radius: Float, alpha: Float) {
    if (alpha <= .01f || box.width <= 0f || box.height <= 0f) return
    Patches.cast(this, box, radius, alpha)
}

/** The drawing's own size as a box. */
internal val DrawScope.whole: Rect get() = Rect(androidx.compose.ui.geometry.Offset.Zero, Size(size.width, size.height))
