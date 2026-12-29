package com.nocte.tv.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.ui.look.CARD_WORDS_GAP
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.KeyHint
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PlayerStyles

/**
 * The player's grid, as [PageGrid] is a page's: the words' rhythm over the video from the kit's own gaps (a page head's,
 * a card's words', the pieces'), and the places on the board where the player's parts stand, the trailer's and a
 * pódcast's episode's with them. Every number of the player's layout is here or beside the one piece that draws it.
 */
internal object PlayerGrid {
    /** A row's name and its note: two lines of one row, close. */
    const val NOTE = 4
    /** Lines of one block: a title and its note, a heading and its group (a page head's [PageGrid.LINE_GAP]). */
    const val TIGHT = PageGrid.LINE_GAP
    /** Parts of one block a little apart: a logo and its line, a strip's lines (a page head's [PageGrid.FIRST_GAP]). */
    const val NEAR = PageGrid.FIRST_GAP
    /** A head and what follows it: a panel's title and its rows (a page's [PageGrid.HEAD_GAP]). */
    const val PART = PageGrid.HEAD_GAP
    /** Words under a picture or a logo, a card's ([CARD_WORDS_GAP]). */
    const val WORDS = CARD_WORDS_GAP
    /** Two blocks: the rows and a note after them, a button after a list (the cards' [Gaps.CARDS]). */
    const val BLOCK = Gaps.CARDS
    /** Two sections: the pause screen's facts and its bar (a page's [PageGrid.CONTENT_GAP]). */
    const val SECTION = PageGrid.CONTENT_GAP

    /** The top line's top (what plays, the clock's capsule level with it); the foot's keys as far from the bottom. */
    const val TOP = 64
    const val FOOT = TOP
    /** The top's shade's height, and the foot's from where it starts to the bottom. */
    const val TOP_SHADE_H = 240
    const val FOOT_SHADE_TOP = 520
    const val FOOT_SHADE_H = PageGrid.H - FOOT_SHADE_TOP
    /** The line over the bar: the skip pills, the take-back, a trailer's and an episode's paused line. */
    const val OVER_BAR = 764
    const val PAUSED_TOP = 806
    /** A video's bar (a trailer's, an episode's: the player's at its places), its times under it, the keys' hint. */
    const val BAR_TOP = 858
    const val TIMES_TOP = 896
    const val HINT_TOP = 952
    /** A loading cover's note (a trailer's, an episode's), where the bar will be. */
    const val COVER_NOTE_TOP = 818
    /** A line of words at its longest (a recap's foot, a cover's note): a page's plot's lines. */
    const val WORDS_W = PageGrid.WORDS_END - PageGrid.GUTTER
    /** A name over the video at its widest (an episode's, its eyebrow). */
    const val NAME_W = 1500
    /** A bar's line at rest, and the box it lies in with its playhead's room. */
    const val BAR = 6
    const val BAR_BOX = 32
    /** A focus's resting place, out of sight: a point. */
    const val SINK = 1
}

/** The top's shade and the foot's over the video, baked ([bakedShade]): the player's, a trailer's, an episode's. */
@Composable
internal fun BoxScope.VideoShades(top: Int = PlayerGrid.TOP_SHADE_H) {
    Box(Modifier.fillMaxWidth().height(top.dp).bakedShade(vertical = true, TOP_SHADE_STOPS))
    Box(Modifier.offset(y = PlayerGrid.FOOT_SHADE_TOP.dp).fillMaxWidth().height(PlayerGrid.FOOT_SHADE_H.dp)
        .bakedShade(vertical = true, FOOT_SHADE_STOPS))
}

private val TOP_SHADE_STOPS = listOf(0f to Look.Player.topShade, 1f to Color.Transparent)
private val FOOT_SHADE_STOPS = listOf(0f to Color.Transparent, .55f to Look.Player.bottomMid, 1f to Look.Player.bottomShade)

/**
 * A video's controls that are not the player's own (a trailer's, a pódcast's episode's), at the player's places: its
 * shades, then [content], its own words (what plays top left, the clock, its name or logo over the bar), and at the foot
 * the paused line, the bar with its playhead, the times and the keys' [hint], the kit's hint on the small pieces' glass,
 * a tint over the video (Inicio's frost is not it).
 */
@Composable
internal fun VideoFoot(paused: Boolean, position: Long, duration: Long, hint: String, modifier: Modifier = Modifier,
                       content: @Composable BoxScope.() -> Unit) {
    Box(modifier) {
        VideoShades()
        content()
        if (paused) {
            Row(Modifier.offset(EDGE.dp, PlayerGrid.PAUSED_TOP.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.pause, Look.Dark.text, size = PAUSED_ICON.dp)
                Spacer(Modifier.width(ICON_WORDS.dp))
                BasicText(stringResource(R.string.trailer_paused), style = PlayerStyles.playingNote, maxLines = 1)
            }
        }
        Box(Modifier.offset((EDGE - KNOB).dp, PlayerGrid.BAR_TOP.dp).width((TRACK + 2 * KNOB).dp).height(PlayerGrid.BAR_BOX.dp).drawBehind {
            val unit = 1.dp.toPx()
            val left = KNOB * unit
            val width = TRACK * unit
            val height = PlayerGrid.BAR * unit
            val middle = size.height / 2
            val top = middle - height / 2
            val corner = CornerRadius(height / 2)
            // The player's bar: a pill, white at its levels, never the theme's light
            drawRoundRect(BAR_TRACK, Offset(left, top), Size(width, height), corner)
            val fraction = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
            if (fraction > 0f) drawRoundRect(BAR_PLAYED, Offset(left, top), Size(maxOf(height, width * fraction), height), corner)
            playhead(left + width * fraction, middle, 0f)
        })
        BasicText(PlayerTime.of(position), style = PlayerStyles.time, modifier = Modifier.offset(EDGE.dp, PlayerGrid.TIMES_TOP.dp))
        BasicText(PlayerTime.left(position, duration), style = PlayerStyles.timeLeft,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = PlayerGrid.TIMES_TOP.dp, end = EDGE.dp))
        CompositionLocalProvider(LocalFrost provides null) {
            KeyHint(hint, Modifier.offset(EDGE.dp, PlayerGrid.HINT_TOP.dp))
        }
    }
}

/** The bar's track between the screen's margins, and the room its knob takes past each end. */
private const val TRACK = PageGrid.W - 2 * EDGE
private const val KNOB = 12
/** The paused line's icon. */
private const val PAUSED_ICON = 22
