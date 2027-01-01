package com.nocte.tv.ui.look

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Where the index of letters stands ([LetterIndex]), in board pixels: in the page's right margin, past the grid's last
 * column with its focused poster grown, its foot where every page's content ends; and a letter's step down it.
 */
object LettersColumn {
    /** A letter's step, and the key the focused one opens into (board 14's, 48 square: it stands in the margin). */
    const val STEP = 28
    const val KEY = 48
    /** How far the letters over and under the focused one stand aside, so its key covers none of them. */
    const val ASIDE = 28

    /** Its left, for [KEY]'s width: its letters in the middle of the page's right margin ([PageGrid.RIGHT]). */
    const val X = PageGrid.W - (PageGrid.RIGHT + KEY) / 2

    /** Its top for [count] letters: the last one ends where a page's content does. */
    fun top(count: Int): Int = PageGrid.H - PageGrid.BOTTOM - count * STEP
}

/**
 * The index of letters beside a grid ordered by its titles: every letter in the counts' type and
 * the third tone, those with no title ([has]) in the fourth and passed over, the one in use ([current]: the focused title's)
 * in the accent. The focused letter opens into a key of the kit (board 14: the raised fill in the accent's ring, its letter
 * in the first tone) and the others stand aside for it, so it covers none. [onFocused] hears each letter the focus reaches;
 * [letter] gives each its requester. The focus and the letter in use are read where they are placed and drawn: a walk down
 * the letters, or along the grid, composes nothing here.
 */
@Composable
fun LetterIndex(letters: String, has: (Char) -> Boolean, current: () -> Char?, modifier: Modifier = Modifier,
                letter: (Char) -> Modifier = { Modifier }, onFocused: (Char) -> Unit = {}) {
    val glides = letters.map { key(it) { rememberFocusGlide() } }
    Layout(content = {
        letters.forEachIndexed { index, char ->
            key(char) { LetterKey(char, has(char), current, glides[index], letter(char)) { onFocused(char) } }
        }
    }, modifier.focusGroup()) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(loose) }
        val step = LettersColumn.STEP.dp.roundToPx()
        layout(LettersColumn.KEY.dp.roundToPx(), step * placeables.size) {
            val aside = LettersColumn.ASIDE.dp.toPx() * Motion.moves
            placeables.forEachIndexed { index, placeable ->
                var shift = 0f
                glides.forEachIndexed { other, glide -> if (other != index) shift += if (index > other) glide.value else -glide.value }
                // The focused one's key over its neighbours' halo
                placeable.place(0, step * index + (shift * aside).roundToInt(), zIndex = glides[index].value)
            }
        }
    }
}

/** A letter of the index, on its own step; focused, the kit's key round it ([LettersColumn.KEY]), past its step. */
@Composable
private fun LetterKey(char: Char, has: Boolean, current: () -> Char?, glide: FocusGlide, modifier: Modifier, onFocus: () -> Unit) {
    Box(Modifier
        .size(LettersColumn.KEY.dp, LettersColumn.STEP.dp)
        .then(modifier)
        .focusProperties { canFocus = has }
        .bumps()
        .onFocusChanged {
            glide.focus(it.isFocused)
            if (it.isFocused) onFocus()
        }
        .focusable()
        .graphicsLayer { focusRise(glide.value, Grow.KEY) }
        .drawBehind {
            val p = glide.value
            if (p <= .01f) return@drawBehind
            val past = ((LettersColumn.KEY - LettersColumn.STEP) / 2f).dp.toPx()
            inset(0f, -past, 0f, -past) {
                val r = GLASS_RADIUS.dp.toPx()
                focusGlow(FocusLight.color, p, radius = r)
                surface(Brisa.look.raised, r, lift = null, alpha = p)
                focusEdge(p, r, gap = KEY_RING_GAP.dp.toPx())
            }
        }, contentAlignment = Alignment.Center) {
        BasicText(char.toString(), Modifier.graphicsLayer {
            // The key's letter, 26, from the count's 22
            val s = 1f + Motion.zoom(KEY_LETTER / Type.count.fontSize.value - 1f) * glide.value
            scaleX = s
            scaleY = s
        }, style = Type.count, maxLines = 1, color = {
            val look = Brisa.look
            when {
                glide.focused -> look.text
                !has -> look.quiet
                char == current() -> Brisa.accent
                else -> look.meta
            }
        })
    }
}

/** A key's ring stands this far out from its edge (board 14's --off), and its letter's size. */
private const val KEY_RING_GAP = 3
private const val KEY_LETTER = 26f
