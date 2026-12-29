package com.nocte.tv.ui.look

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp

/**
 * Nocte's depth: one level a use, never two on a piece, never cut by a row (the household, 28 December 2026: «hay recortes
 * y sombras extremadamente pronunciadas que quedan rarísimas»).
 * - Rest ([restDepth]): a piece at rest on the page (a pill, a chip, a button, a tag, a tile) throws no shadow round it,
 *   only its contact: a breath darker along its foot, [CONTACT_DOWN] under it, a [CONTACT_BLUR] blur, black 12 %.
 * - Lift ([liftDepth], drawn by [focusGlow]): the focused piece, as it rises, one soft, short shadow under it, as large as
 *   the piece is: a pill's 4 down, an 8 blur at 24 %, to a poster's 12 down, an 18 blur at 30 %.
 * - Ambient ([ambientDepth]): a large panel or sheet over the artwork, one wide, soft depth, low: 24 in from its sides,
 *   12 down, a 32 blur, black 28 %, so no dark band lies under it. The glass takes rest or ambient as tall as it is
 *   ([glassDepth]).
 * Words over the artwork take the kit's text shades alone ([Cinema.shadow], [Cinema.titleShadow], [Cinema.cornerShadow]).
 * A row that clips what it draws leaves each level's reach round its pieces: [LightRow], [PillsRow].
 */
object Depth {
    /** How far a focused poster's lift shows under its foot: half its 12 down, then one and a half of its 18 blur. */
    const val LIFT_REACH = 34
    /** How far a focused pill's or button's lift shows under its foot: half its 4 down, one and a half of its 8 blur. */
    const val PILL_LIFT_REACH = 14
    /** A resting piece's contact: how far under its foot, its blur, and how far in from its sides. */
    const val CONTACT_DOWN = 1f
    const val CONTACT_BLUR = 2f
    const val CONTACT_IN = 2f
}

/**
 * A resting piece's contact ([Depth]): a breath darker along its foot, [radius] its corners, [inset] in from this draw's
 * edge where it sits in a pad. Drawn before the piece, which covers what of it lies under it.
 */
fun DrawScope.restDepth(radius: Float = 0f, alpha: Float = 1f, inset: Float = 0f) {
    if (alpha <= .01f) return
    val side = Depth.CONTACT_IN.dp.toPx()
    val piece = Rect(inset + side, inset + side, size.width - inset - side, size.height - inset)
    if (piece.width <= 0f || piece.height <= 0f) return
    softRect(piece.translate(0f, Depth.CONTACT_DOWN.dp.toPx()), Depth.CONTACT_BLUR.dp.toPx(), Color.Black,
        CONTACT_ALPHA * alpha, (radius - inset - side).coerceAtLeast(0f))
}

/**
 * The focused piece's lift ([Depth]) under the [piece] (its corners [radius]), at [p] of its strength: deeper, wider and a
 * little darker as the piece is taller, from a pill's ([LIFT_SMALL_H]) to a poster's ([LIFT_LARGE_H]). Drawn round the
 * piece only where the caller clips the piece out ([focusGlow] does), so it never darkens a piece's glass.
 */
fun DrawScope.liftDepth(piece: Rect, radius: Float, p: Float) {
    if (p <= .01f || piece.width <= 0f || piece.height <= 0f) return
    val large = ((piece.height.toDp().value - LIFT_SMALL_H) / (LIFT_LARGE_H - LIFT_SMALL_H)).coerceIn(0f, 1f)
    val down = (LIFT_DOWN + LIFT_MORE_DOWN * large).dp.toPx()
    val blur = (LIFT_BLUR + LIFT_MORE_BLUR * large).dp.toPx()
    softRect(piece.deflate(down).translate(0f, down * 1.5f), blur, Color.Black,
        (LIFT_ALPHA + LIFT_MORE_ALPHA * large) * p, (radius - down).coerceAtLeast(0f))
}

/** A large panel's depth over the artwork ([Depth]): one wide, soft shade under it, low; [radius] its corners. */
fun DrawScope.ambientDepth(radius: Float, alpha: Float = 1f) {
    if (alpha <= .01f || size.width <= 0f || size.height <= 0f) return
    softRect(Rect(Offset.Zero, size).deflate(AMBIENT_IN.dp.toPx()).translate(0f, AMBIENT_DOWN.dp.toPx()),
        AMBIENT_BLUR.dp.toPx(), Color.Black, AMBIENT_ALPHA * alpha, radius)
}

private const val CONTACT_ALPHA = .12f
private const val LIFT_SMALL_H = 56f
private const val LIFT_LARGE_H = 432f
private const val LIFT_DOWN = 4f
private const val LIFT_MORE_DOWN = 8f
private const val LIFT_BLUR = 8f
private const val LIFT_MORE_BLUR = 10f
private const val LIFT_ALPHA = .24f
private const val LIFT_MORE_ALPHA = .06f
private const val AMBIENT_IN = 24f
private const val AMBIENT_DOWN = 12f
private const val AMBIENT_BLUR = 32f
private const val AMBIENT_ALPHA = .28f
