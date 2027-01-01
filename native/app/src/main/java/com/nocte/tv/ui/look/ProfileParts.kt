package com.nocte.tv.ui.look

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/*
 * Figures on a page's ground (Tu perfil, ui/TuPerfil.kt): the story's one idea at a time (StoryParts.kt) told in Brisa's
 * surfaces and in the look's own tones, so it reads in Noche and in Día: figures over their names ([FigureRow]), a panel of
 * what a whole is made of ([SharesPanel]), and how far a count has come ([MilestoneTile]). Nothing here takes the focus.
 */

/** The panels' corners, a card's, and the room inside them. */
private const val PANEL_PAD = Space.S28
/** A panel's part: its line, the gap to its bar, the bar. */
private const val PART_H = 28
private const val PART_BAR = 6
private const val PART_GAP = Space.S20
/** A panel of [parts] parts at most, whatever it holds, so those of a row stand level. */
private fun panelHeight(parts: Int) = 2 * PANEL_PAD + PART_H + Space.S24 + parts * (PART_H + Space.S12 + PART_BAR) + (parts - 1) * PART_GAP

/** Counts side by side, each over its name, sharing the row's width; they count on as they change. */
@Composable
fun FigureRow(figures: List<Pair<Int, String>>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(Gaps.CARDS.dp)) {
        for ((value, name) in figures) Column(Modifier.weight(1f)) {
            Counting(value, Type.figure)
            BasicText(name, Modifier.padding(top = Space.S4.dp), style = Type.cardLine, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * What a whole is made of, on a surface of its own: its [icon] and [title], then each of [shares] (a name and its share of
 * a hundred, the greatest first) over its bar, the first in the accent, the rest quieter; the bars glide as the shares
 * change. [parts]: the parts it keeps room for, the same as the panels beside it.
 */
@Composable
fun SharesPanel(icon: ImageVector, title: String, shares: List<Pair<String, Int>>, parts: Int, modifier: Modifier = Modifier,
                text: (Int) -> String) {
    Column(modifier.height(panelHeight(parts).dp).panelFace().padding(PANEL_PAD.dp)) {
        PanelTitle(icon, title)
        Spacer(Modifier.height(Space.S24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(PART_GAP.dp)) {
            shares.take(parts).forEachIndexed { index, (name, share) ->
                val shown by animateFloatAsState(share / 100f, Motion.glide(), label = "share")
                Column {
                    Row(Modifier.fillMaxWidth().height(PART_H.dp), verticalAlignment = Alignment.CenterVertically) {
                        BasicText(name, Modifier.weight(1f).padding(end = Space.S12.dp), style = Type.cardName, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        BasicText(text(share), style = Type.count, maxLines = 1)
                    }
                    Spacer(Modifier.padding(top = Space.S12.dp).fillMaxWidth().height(PART_BAR.dp).drawBehind {
                        pillBar(shown, Brisa.look.track, if (index == 0) Brisa.accent else Brisa.look.quiet)
                    })
                }
            }
        }
    }
}

@Composable
private fun PanelTitle(icon: ImageVector, title: String) {
    Row(Modifier.height(PART_H.dp), Arrangement.spacedBy(Space.S12.dp), Alignment.CenterVertically) {
        Icon(icon, { Brisa.accent }, 24.dp)
        BasicText(title, style = Type.rowNote, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** How far a count has come: its [icon], what is [reached] and [name] of what, and [line] (what comes next) over its bar. */
@Composable
fun MilestoneTile(icon: ImageVector, reached: String, name: String, line: String, progress: Float, modifier: Modifier = Modifier) {
    Column(modifier.panelFace().padding(Space.S24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.S12.dp)) {
            Icon(icon, { Brisa.accent }, 28.dp)
            BasicText(reached, style = Type.sheetName, maxLines = 1)
        }
        BasicText(name, Modifier.padding(top = Space.S8.dp), style = Type.cardName, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.padding(top = Space.S16.dp).fillMaxWidth().height(PART_BAR.dp).drawBehind {
            pillBar(progress, Brisa.look.track, Brisa.accent)
        })
        BasicText(line, Modifier.padding(top = Space.S12.dp), style = Type.note, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A panel's surface at rest: a card's fill, corners and light. */
private fun Modifier.panelFace(): Modifier = drawBehind { surface(Brisa.look.surface, CARD_RADIUS.dp.toPx()) }
