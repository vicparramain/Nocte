package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A monogram where there is no picture of someone or of something (the household, 28 December 2026: someone without a
 * photo looks one way everywhere, and a channel without a logo the same way): their initials ([initialsOf]) in the kit's
 * type at Ink.high ([Type.initials]), sized by the piece (a third of its shorter side), on the night's ground ([night]):
 * round for someone ([round]), the kit's rounded square for a channel ([corner]). [letters], where given, show as they
 * are in place of the initials (a channel's own few, its short: «24h», «La 2»), smaller as they are longer
 * ([monogramSize]). A [name] with no letter to begin it shows [mark] in their place, as quiet.
 */
@Composable
fun Monogram(name: String, modifier: Modifier = Modifier, round: Boolean = true, corner: Dp = GLASS_RADIUS.dp,
             mark: ImageVector = Icons.user, letters: String? = null) {
    BoxWithConstraints(modifier.night(round, corner), contentAlignment = Alignment.Center) {
        MonogramWords(name, minOf(maxWidth, maxHeight), mark, letters)
    }
}

/** A monogram's words alone, on a ground already drawn (PersonPhoto's, which holds a photo in their place). */
@Composable
internal fun MonogramWords(name: String, side: Dp, mark: ImageVector = Icons.user, letters: String? = null) {
    val shown = remember(name, letters) { monogramText(name, letters) }
    if (shown.isNotEmpty()) {
        BasicText(shown, style = Type.initials(monogramSize(side.value, shown)), maxLines = 1, softWrap = false)
    } else {
        Icon(mark, Ink.high, side * MARK_SHARE)
    }
}

/** What a monogram shows: [letters] as they are where given (a channel's short), else [name]'s initials ([initialsOf]). */
internal fun monogramText(name: String, letters: String?): String =
    letters?.trim()?.takeIf { it.isNotEmpty() } ?: initialsOf(name)

/**
 * A monogram's type on a piece of [side]: a third of it ([INITIALS_SHARE]) for initials and anything up to three
 * letters, exactly as ever; longer letters smaller, all of them about [LETTERS_SPAN] of it across («La 2», a channel's
 * five-letter short, within a card's corner mark of 40), never under [LETTERS_FLOOR]; initials never under 12.
 */
internal fun monogramSize(side: Float, shown: String): Int {
    val share = min(INITIALS_SHARE, LETTERS_SPAN / shown.length.coerceAtLeast(1))
    return (side * share).roundToInt().coerceAtLeast(if (share < INITIALS_SHARE) LETTERS_FLOOR else INITIALS_FLOOR)
}

/**
 * The night's ground under a monogram or a photo still to come: the night canvas's own light (Look.Night: its glow high
 * on the right, deepening to its foot) under a fine rim, round ([round]) or the kit's rounded square ([corner]).
 */
fun Modifier.night(round: Boolean = true, corner: Dp = GLASS_RADIUS.dp): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val ground = nightGround(w, h)
    val hair = 1.dp.toPx()
    val r = if (round) min(w, h) / 2f else corner.toPx()
    onDrawBehind {
        drawRoundRect(ground, cornerRadius = CornerRadius(r))
        drawRoundRect(NIGHT_RIM, topLeft = Offset(hair / 2f, hair / 2f), size = Size(w - hair, h - hair),
            cornerRadius = CornerRadius((r - hair / 2f).coerceAtLeast(0f)), style = Stroke(hair))
    }
}

/** The night's light over a piece [w] x [h] (Look.Night: its glow high on the right, deepening to its foot). */
internal fun nightGround(w: Float, h: Float): Brush =
    Brush.radialGradient(0f to Look.Night.glow, NIGHT_MIDDLE to Look.Night.middle, 1f to Look.Night.deep,
        center = Offset(w * NIGHT_X, h * NIGHT_Y), radius = max(w, h) * NIGHT_REACH)

/** Someone's or something's initials for their monogram: the first letter of their name's first two words («Lucía Bravo», LB). */
internal fun initialsOf(name: String): String =
    name.split(' ').mapNotNull { word -> word.firstOrNull { it.isLetterOrDigit() } }.take(2).joinToString("") { it.uppercase() }

/** The mark in place of letters fills this much of the piece's shorter side; the letters a third of it (58 on a face of 180). */
private const val MARK_SHARE = .42f
private const val INITIALS_SHARE = .32f
/** Longer letters (four and more) span about this much of the piece's side together, at least so large. */
private const val LETTERS_SPAN = 1.25f
private const val LETTERS_FLOOR = 9
private const val INITIALS_FLOOR = 12
/** The night's ground: its light high on the right (the night canvas's 72 % and 26 %), its middle tone and its reach. */
private const val NIGHT_X = .72f
private const val NIGHT_Y = .26f
private const val NIGHT_MIDDLE = .58f
private const val NIGHT_REACH = 1.1f
/** Its rim, white at 8 %: the piece reads on the darkest page. */
internal val NIGHT_RIM = Color(0x14FFFFFF)
