package com.nocte.tv.ui.look

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * What a title's own cover says where it has no picture: its [name], a short [line] over it (its kind and year, an
 * episode's season and number) and the [seed] its tone is picked by (the title's id: the same tone wherever it shows).
 * No [name]: the tone alone, where the card writes the name itself (a landscape card's name or logo over
 * its picture, a square cover's caption under it).
 */
@Immutable
data class MadeCover(val name: String?, val line: String?, val seed: String)

/**
 * A title's own cover where Jellyfin keeps no picture of it, or its picture would not load (the household's wish of 10
 * December 2026: such cards were dark, with nothing to say what they were), in Nocte's language (the household, 28
 * December 2026: its pictures speak it, with no brand stamped on them): one of the night's six tones ([NightTone],
 * picked by the title, so a row of them is not one colour and a title keeps its own) under a crescent of light, and at its foot,
 * on the shade that keeps them legible on every tone ([NightArt.made], board 21), its line as an eyebrow and its name in the
 * kit's type ([Type.coverLine], [Type.coverName]), white alone, nothing glowing. The corners stay the cards' marks'.
 * Drawn at the card's size, where a picture would be, and so it moves with the card's lift as a picture does. Its words
 * stay within it ([coverFit]): a name whose longest word would not fit is set smaller, and it takes only the lines the
 * card's height leaves, the last ending in an ellipsis.
 */
@Composable
fun MadeCoverArt(cover: MadeCover, modifier: Modifier) {
    val scale = LocalDensity.current.density
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val w = maxWidth.value.roundToInt().coerceAtLeast(1)
        val h = maxHeight.value.roundToInt().coerceAtLeast(1)
        val tone = remember(cover.seed) { NightTone.of(cover.seed) }
        val ground = remember(tone, w, h, scale) { NightArt.made(tone, w, h, scale) }
        // A poster's (288, the one poster size) name at board 21's 38, a landscape card's and a small tile's smaller
        val type = minOf(w * .132f, h * .142f, 38f).coerceAtLeast(COVER_FLOOR.toFloat()).roundToInt()
        val pad = (minOf(w, h) * .083f).coerceIn(10f, 26f)
        val lineSize = (type * .45f).roundToInt().coerceAtLeast(12)
        val gap = type * .26f
        Image(ground, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
        if (cover.name != null) {
            val fit = remember(cover.name, cover.line, w, h, scale) {
                coverFit(measurer, cover.name, cover.line, w, h, type, lineSize, gap, pad, scale)
            }
            Column(Modifier.align(Alignment.BottomStart).padding(start = pad.dp, end = pad.dp, bottom = pad.dp)) {
                if (cover.line != null) {
                    BasicText(cover.line.uppercase(java.util.Locale.ROOT), style = Type.coverLine(lineSize), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(gap.dp))
                }
                BasicText(cover.name, style = Type.coverName(fit.size), maxLines = fit.lines, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** A made cover's name: its size, and the lines it may take. */
private class CoverFit(val size: Int, val lines: Int)

/**
 * How [name] stays within a made cover [w] x [h] (board pixels; [density] the screen's), [pad] clear of its edges: at
 * [most], or smaller where its longest word would be wider than the card leaves (never under [COVER_FLOOR], where a
 * longer word still breaks), on the lines its height leaves under its [line] (at [lineSize], [gap] over the name): a
 * portrait's five at most, a landscape's three, one at least.
 */
private fun coverFit(measurer: TextMeasurer, name: String, line: String?, w: Int, h: Int, most: Int, lineSize: Int,
                     gap: Float, pad: Float, density: Float): CoverFit {
    val room = (w - 2 * pad) * density
    fun wide(word: String, size: Int) = measurer.measure(word, Type.coverName(size), softWrap = false, maxLines = 1).size.width
    val longest = name.split(' ', '\n').filter { it.isNotEmpty() }.maxByOrNull { wide(it, most) }
    var size = most
    if (longest != null) {
        val at = wide(longest, most)
        if (at > room) size = (most * room / at).toInt().coerceAtLeast(COVER_FLOOR)
        while (size > COVER_FLOOR && wide(longest, size) > room) size--
    }
    val over = if (line == null) 0f
        else measurer.measure(line.uppercase(java.util.Locale.ROOT), Type.coverLine(lineSize), softWrap = false, maxLines = 1).size.height + gap * density
    val oneLine = measurer.measure(name, Type.coverName(size), softWrap = false, maxLines = 1).size.height
    val lines = (((h - 2 * pad) * density - over) / oneLine.coerceAtLeast(1)).toInt().coerceIn(1, if (h > w) 5 else 3)
    return CoverFit(size, lines)
}

/** A made cover's name at its smallest. */
private const val COVER_FLOOR = 15
