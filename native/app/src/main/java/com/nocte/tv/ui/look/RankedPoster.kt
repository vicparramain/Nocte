package com.nocte.tv.ui.look

import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/**
 * A poster with its place in a ranking, the one piece for all of them (Brisa's board 17, «Con su puesto»: Inicio's and
 * Buscar's Top 10, Tu resumen's Tu top 5): the kit's poster whole ([LiftCardFace]), and under it, where any card says its
 * words, its [place] as a figure beside the title's [name] and its [line] ([CardWords]). At rest the figure is in the words'
 * tone; with the focus it takes the accent and steps down with the words under the grown picture ([footDrop]). The household
 * tried it in a notch of the poster's corner first and withdrew it (29 December 2026): it cut the posters' own titles.
 *
 * How far along a begun title is ([progress]) and its tick ([seen]) stay where every card has them. [look], the tones of a
 * ground of its caller's own (Tu resumen's night, the same in Día); the screen's where none is given. [art] fills the poster:
 * its picture, or its made cover. Its box carries [Cinema.PAD] each side for the ring, as a [StillCard]'s, so a row of them
 * has the pitch of any row of cards.
 */
@Composable
fun RankedPoster(place: Int, name: String, line: String?, onClick: () -> Unit, modifier: Modifier = Modifier,
                 progress: Float = 0f, seen: Boolean = false, look: Look? = null, onLongClick: (() -> Unit)? = null,
                 onFocused: (Boolean) -> Unit = {}, art: @Composable BoxScope.() -> Unit) {
    val p = rememberFocusGlide()
    RankedPosterFace(place, name, line, { p.value }, modifier.onTopWhileFocused(p).pressed(onClick, onLongClick) {
        p.focus(it)
        onFocused(it)
    }, progress, seen, look, art)
}

/** A ranked poster's face, its focus [p] read only where it is drawn (a still one, on the kit's board). */
@Composable
internal fun RankedPosterFace(place: Int, name: String, line: String?, p: () -> Float, modifier: Modifier = Modifier,
                              progress: Float = 0f, seen: Boolean = false, look: Look? = null, art: @Composable BoxScope.() -> Unit) {
    val shape = CardShape.POSTER
    Column(modifier.width((shape.w + 2 * Cinema.PAD).dp)) {
        LiftCardFace(shape, p, Modifier.padding(Cinema.PAD.dp).size(shape.w.dp, shape.h.dp), look) {
            art()
            Spacer(Modifier.matchParentSize().drawBehind {
                if (progress > 0f) cardBar(progress)
                if (seen) seenMark()
            })
        }
        Spacer(Modifier.height((CARD_WORDS_GAP - Cinema.PAD).dp))
        Row(Modifier
            .padding(horizontal = Cinema.PAD.dp)
            .zIndex(2f)
            .graphicsLayer { translationY = footDrop(p(), shape.w, shape.h, shape.side).dp.toPx() },
            horizontalArrangement = Arrangement.spacedBy(PlaceFoot.GAP.dp), verticalAlignment = Alignment.CenterVertically) {
            // The figure's own height is more than the board's line: centred in it, as CSS lays it, and never cut
            BasicText(place.toString(), Modifier.height(PlaceFoot.LINE.dp).wrapContentHeight(unbounded = true), style = PLACE_FIGURE,
                softWrap = false, maxLines = 1, color = { lerp((look ?: Brisa.look).text, FocusLight.color, p()) })
            CardWords(name, line, p, Modifier.weight(1f), look = look)
        }
    }
}

/** What stands under a poster with its place, in board pixels (native/docs/brisa, brisa.py: PLACE and place_words). */
internal object PlaceFoot {
    /** The figure's size and its tracking, the height of its line, and the gap between it and the title's words. */
    const val FIGURE = 58
    const val TRACKING = -.05f
    const val LINE = 54
    const val GAP = 16
}

/** A [RankedPoster]'s whole height: its frame (its picture and the ring's room) and what stands under it. */
val RANKED_POSTER_H = CardShape.POSTER.h + Cinema.PAD + CARD_WORDS_GAP + PlaceFoot.LINE

/** The place's figure: 800, pressed together, its digits all as wide; its colour given as it draws. */
private val PLACE_FIGURE = inter(PlaceFoot.FIGURE, 800, Color.Unspecified, tracking = PlaceFoot.TRACKING, tabular = true)
