package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp

/**
 * How much of something there is and Left and Right change (the volume): Brisa's slider (board 13), a pill of the accent
 * over the track and a white knob where it stands; focused, the knob alone is lit, a little larger in the accent's ring,
 * never the row round it. [value], 0 to 1, and [focus] are read where it draws: a step or a glide composes nothing.
 */
@Composable
fun Slider(value: () -> Float, modifier: Modifier = Modifier, focus: () -> Float = { 0f }) {
    Spacer(modifier.fillMaxWidth().height(SLIDER_H.dp).drawBehind {
        val shown = value().coerceIn(0f, 1f)
        val bar = SLIDER_BAR.dp.toPx()
        pillBar(shown, Brisa.look.track, FocusLight.color, Offset(0f, (size.height - bar) / 2f), Size(size.width, bar))
        barKnob(Offset(size.width * shown, size.height / 2f), SLIDER_KNOB.dp.toPx() / 2f, focus(), SLIDER_SHADE)
    })
}

/**
 * A row that is a slider (board 13's: the volume): its [icon], the slider and how much it is in [words], figures all as
 * wide. Left and Right step it ([onStep], up or down) and stay in the row; OK is the row's own ([onClick]: the sound off and
 * on). It never fills as the other rows do: its knob says the focus.
 */
@Composable
fun SliderRow(icon: ImageVector, value: () -> Float, words: String, onStep: (up: Boolean) -> Unit, onClick: () -> Unit,
              modifier: Modifier = Modifier, onFocused: (Boolean) -> Unit = {}) {
    val p = rememberFocusGlide()
    SliderRowFace(icon, value, words, { p.value }, modifier
        .onKeyEvent { event ->
            val up = when (event.key) {
                Key.DirectionLeft -> false
                Key.DirectionRight -> true
                else -> return@onKeyEvent false
            }
            if (event.type == KeyEventType.KeyDown) onStep(up)
            true
        }
        .pressed(onClick, null) { p.focus(it); onFocused(it) })
}

/** [SliderRow] at a focus [p] read as it draws (the kit's board draws it still). */
@Composable
internal fun SliderRowFace(icon: ImageVector, value: () -> Float, words: String, p: () -> Float, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(ROW_H.dp).padding(horizontal = Space.S24.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.S24.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, { Ink.high }, ROW_ICON.dp)
        Slider(value, Modifier.weight(1f), p)
        BasicText(words, Modifier.widthIn(min = SLIDER_WORDS_W.dp), style = Type.rowNote.copy(fontFeatureSettings = "tnum"),
            maxLines = 1)
    }
}

/**
 * A bar's knob at [at], [radius] its half: a white disc with its soft shadow (the [shade] of it); as the bar takes the focus
 * ([p], 0 to 1) it grows a little inside a ring of the accent (board 13's lit slider: 4 px, 3 away, 15 % larger). The
 * slider's, and the one of a video's timeline ([VideoTimeline]).
 */
internal fun DrawScope.barKnob(at: Offset, radius: Float, p: Float, shade: Float) {
    val grown = 1f + Motion.zoom(KNOB_ZOOM) * p
    val r = radius * grown
    val down = 2.dp.toPx()
    softRect(Rect(at.x - r, at.y - r + down, at.x + r, at.y + r + down), 3.dp.toPx(), Color.Black, shade, r)
    if (p > .01f) {
        val line = RING.dp.toPx() * grown
        drawCircle(FocusLight.color, r + KNOB_GAP.dp.toPx() * grown + line / 2f, at, alpha = p, style = Stroke(line))
    }
    drawCircle(Color.White, r, at)
}

/** The slider (board 13): its room, its track, its knob and the knob's shadow. */
private const val SLIDER_H = 40
private const val SLIDER_BAR = 8
private const val SLIDER_KNOB = 30
private const val SLIDER_SHADE = .35f
/** What a lit knob grows, and what lies between it and its ring. */
private const val KNOB_ZOOM = .15f
private const val KNOB_GAP = 3
/** A row's value's room, three figures wide: the slider keeps its length from 9 to 100. */
private const val SLIDER_WORDS_W = 40
/** A row's icon (the boards' .ic). */
internal const val ROW_ICON = 28
