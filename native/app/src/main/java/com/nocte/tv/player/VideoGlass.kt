package com.nocte.tv.player

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nocte.tv.ui.look.BUTTON_H
import com.nocte.tv.ui.look.Caps
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.EDGE_FADE
import com.nocte.tv.ui.look.GLASS_RADIUS
import com.nocte.tv.ui.look.Grow
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.PANEL_RADIUS
import com.nocte.tv.ui.look.PlayerStyles
import com.nocte.tv.ui.look.RULE
import com.nocte.tv.ui.look.chosenFrame
import com.nocte.tv.ui.look.cinemaSurface
import com.nocte.tv.ui.look.fadingEdges
import com.nocte.tv.ui.look.focusRise
import com.nocte.tv.ui.look.glass

/*
 * Nocte's pieces over the playing video (the household's sketches, 28 December 2026), at the sofa's sizes
 * (native/docs/look.md): the panels' card, the buttons, a row's focus and the choice in use, the labels, the status at
 * the top right and the tags. The Streamer cannot blur playing video (a SurfaceView's pixels never reach the app's
 * window), so here the glass is its translucent tint and its grain, never a blur. The focus is the theme's light glowing
 * beneath a piece that lifts a little; the choice in use, a 3 px line of that light along its edge. No rings, no rims.
 */

/**
 * The floating card over the video (Panel rápido, a game's pause): glass with a panel's corners ([PANEL_RADIUS]), away
 * from the screen's edges, as tall as what it holds up to [MAX_H]. The player's side panels are a section instead
 * ([GlassSheet]): as wide, flush with the right edge from top to bottom ([SPAN]), and En directo's list their mirror at
 * the left. Inside either, a row
 * keeps [PAD] from the sides (room for the focus's light), its words [INSET] more, where titles and headings start too.
 */
internal object VideoSheet {
    const val MARGIN = 72
    const val WIDTH = 820
    const val MAX_H = 1080 - 2 * MARGIN
    const val RADIUS = PANEL_RADIUS
    const val PAD = 44
    const val INSET = 20
    /** What a side panel takes of the screen at its right: the subtitles keep left of this ([PANEL_ASIDE]). */
    const val SPAN = WIDTH
    /** Its left edge on the screen. */
    const val LEFT = 1920 - SPAN
    /** A side panel's room over its list and under it: its first line level with the player's top line (64). */
    const val TOP = 30
    const val BOTTOM = 36
}

/** The screen's side margins over the video, the pages' gutter: the controls, the lines, the cards. */
internal const val EDGE = 128
/** What plays, top left beside a side panel or a floating card (a game's pause), keeps this short of either. */
internal const val PLAYING_W = 1920 - VideoSheet.MARGIN - VideoSheet.WIDTH - EDGE - 48

/** Every button's height over the video: the kit's 68. */
internal const val PILL_H = BUTTON_H
/** A row's corners in a card: Nocte's small pieces'. */
internal const val ROW_RADIUS = GLASS_RADIUS
/** Under a panel over the video, the picture dimmed evenly (the pause dim's 40 %): it stays in view beside it. */
internal val PANEL_DIM = Look.Player.pause[2]
/** A floating card (Panel rápido, a game's pause) grows in from this as it opens (look.md: a sheet opening). */
internal const val SHEET_FROM = .94f

/** The glass over the video: the kit's one ([glass]), the theme's tint over what plays; [radius] its corners, Nocte's 12. */
internal fun Modifier.videoGlass(radius: Dp = GLASS_RADIUS.dp): Modifier = glass(radius)

/**
 * A side panel over the video, as Nocte's rail is at the left (the household, 28 December 2026: «que ocupe todo como si
 * fuera una sección»): a section flush with the screen's right edge from top to bottom, square, the kit's glass (over the
 * video its tint) with a hairline down its left edge ([RULE]); every panel as wide ([VideoSheet.WIDTH]), its content kept
 * [VideoSheet.PAD] from its sides and its list starting at the top's padding. With [left], the same section mirrored,
 * flush with the left edge, its hairline down its right one: En directo's channel list (LiveOverlay.kt).
 */
@Composable
internal fun GlassSheet(modifier: Modifier = Modifier, left: Boolean = false, content: @Composable BoxScope.() -> Unit) {
    Box(modifier
        .width(VideoSheet.WIDTH.dp)
        .fillMaxHeight()
        .videoGlass(0.dp)
        .drawBehind {
            val line = 1.dp.toPx()
            drawRect(RULE, topLeft = Offset(if (left) size.width - line else 0f, 0f), size = Size(line, size.height))
        }
        .padding(start = VideoSheet.PAD.dp, end = VideoSheet.PAD.dp, top = VideoSheet.TOP.dp, bottom = VideoSheet.BOTTOM.dp),
        content = content)
}

/** How far a card's list fades into the card's edge: the kit's ([fadingEdges]). */
internal const val FADE_EDGE = EDGE_FADE

/**
 * A card's list fading into the card at an end where more of it lies past: a row the card's edge cuts reads as more to
 * come, never as the list's end. Its layer reaches [pad] past the list's sides, into the card's padding, so a focused
 * row's lift and the light beneath it are never cut; it is drawn again only as the list moves or a row takes the focus,
 * and its two fades are thin bands, so nothing costs anything per frame over the video.
 */
internal fun Modifier.fadedEdges(state: ScrollableState, pad: Dp = VideoSheet.PAD.dp): Modifier = this
    .layout { measurable, constraints ->
        val side = pad.roundToPx()
        val wide = constraints.copy(minWidth = constraints.minWidth + 2 * side,
            maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + 2 * side else Constraints.Infinity)
        val placeable = measurable.measure(wide)
        layout(placeable.width - 2 * side, placeable.height) { placeable.place(-side, 0) }
    }
    .fadingEdges(state)
    .padding(horizontal = pad)

/**
 * A card's row as it takes the focus, as Ajustes' rows ([com.nocte.tv.ui.look.SettingRow]): it grows the kit's row's
 * few pixels ([Grow.ROW], never raised) in the lit frame ([cinemaSurface]). [chosen], the choice in use (the audio playing,
 * the subtitles on, the episode playing, the chapter, the channel on): the kit's selected look ([chosenFrame]), no light,
 * so it never reads as the focus, whose lit frame takes its place as it takes the focus. Both drawn [inset] in from the
 * row's top and foot (a panel's rows: [ROW_INSET]), so the chosen row and the focused one beside it stand apart.
 * [radius]: its corners.
 */
internal fun Modifier.rowFocus(lift: State<Float>, radius: Dp = ROW_RADIUS.dp, chosen: Boolean = false, inset: Dp = 0.dp): Modifier = this
    .graphicsLayer { focusRise(lift.value, Grow.ROW) }
    .drawBehind {
        val r = radius.toPx()
        val p = lift.value
        inset(0f, inset.toPx()) {
            if (chosen) chosenFrame(r, 1f - p)
            cinemaSurface(r, p)
        }
    }

/**
 * How far a panel's row's surfaces stand in from its top and foot: the chosen row and the focused one beside it keep
 * twice this between them, 14, more than the 12 Episodios asks (the household, 28 December 2026).
 */
internal const val ROW_INSET = 7

/**
 * A label over the video ("Viendo", "Créditos de T1 · E5", "Ponme al día"): sentence case, semibold, in the words' light
 * tone with the soft shadow words keep over a picture; [icon] before it in the same tone (or [color] where one is given,
 * as the label's own): the theme's light is the focus's and the primary's alone.
 */
@Composable
internal fun VideoEyebrow(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, color: Color? = null) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, color ?: Look.Dark.body, size = 24.dp)
            Spacer(Modifier.width(ICON_WORDS.dp))
        }
        Caps(text, EYEBROW, color ?: Look.Dark.body, shadow = true)
    }
}

/** A label's size over the video, and a heading's in a card (look.md: nothing under 20). */
internal const val EYEBROW = 22
/** Between an icon and its words in one piece (the kit's chips' 10): they never take the focus apart. */
internal const val ICON_WORDS = 10

/**
 * A side panel's title, one for every panel: its [title], and its [note] under it where it has one, at the rows' inset.
 * [rows]: its rows follow at once, a head's gap under it ([PlayerGrid.PART]); else what follows keeps its own room (a
 * group's heading, X-Ray's line), the head close over it. [aside]: what the title has at its end, on its line (the
 * season's choice in Episodios, what En directo's list lists).
 */
@Composable
internal fun PanelTitle(title: String, note: String? = null, rows: Boolean = true, aside: (@Composable () -> Unit)? = null) {
    val after = if (rows) PlayerGrid.PART else PlayerGrid.TIGHT
    val under = (if (note != null) PlayerGrid.TIGHT else after).dp
    if (aside == null) {
        BasicText(title, style = PlayerStyles.panelTitle, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = VideoSheet.INSET.dp, bottom = under))
    } else Row(Modifier.fillMaxWidth().padding(bottom = under), verticalAlignment = Alignment.CenterVertically) {
        BasicText(title, style = PlayerStyles.panelTitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = VideoSheet.INSET.dp, end = PlayerGrid.NEAR.dp).weight(1f))
        aside()
    }
    if (note != null) BasicText(note, style = PlayerStyles.panelNote,
        modifier = Modifier.padding(start = VideoSheet.INSET.dp, end = VideoSheet.INSET.dp, bottom = after.dp))
}

/** The line top left over the video (how it plays, its height), and the status's row at the top right, level with it. */
internal const val TOP_LINE = 30
internal const val CAPSULE_H = 52
internal const val CAPSULE_TOP = 64 + TOP_LINE / 2 - CAPSULE_H / 2

/**
 * The status top right over the video, as Inicio's (the sketches' weather and time): words alone, no glass, level with
 * the line top left at the right margin, over the top's shade; [content] its parts, [CapsuleRule] between them.
 */
@Composable
internal fun ClockCapsule(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.padding(top = CAPSULE_TOP.dp, end = EDGE.dp).height(CAPSULE_H.dp),
        verticalAlignment = Alignment.CenterVertically, content = content)
}

/** Between the status's parts: a dot, as between a title's facts. */
@Composable
internal fun CapsuleRule() {
    BasicText("·", style = PlayerStyles.clock.copy(shadow = Cinema.shadow), maxLines = 1,
        modifier = Modifier.padding(horizontal = CAPSULE_RULE_ROOM.dp))
}

/** The room each side of the status's dot. */
private const val CAPSULE_RULE_ROOM = 12

/**
 * A bar's playhead at [x], its middle at [middle]: a white dot with no glow (the light is the focus's rim and the primary's
 * alone), a little larger as [grow] (the bar's focus, 0 to 1) goes. The foot's shade keeps it clear at rest.
 */
internal fun DrawScope.playhead(x: Float, middle: Float, grow: Float) {
    val unit = 1.dp.toPx()
    drawCircle(BAR_PLAYED, (HEAD_R + (HEAD_FOCUSED - HEAD_R) * grow) * unit, Offset(x, middle))
}

/** The playhead's radius at rest and focused, in board pixels. */
private const val HEAD_R = 7
private const val HEAD_FOCUSED = 10

/**
 * A bar in white at its levels, never the theme's light (the household, 28 December 2026: «no uses luz de manera
 * excesiva»): what has played, what is loaded ahead of it, the rest (a begun title's track, the kit's), and the
 * chapters' ticks; Ink's whites.
 */
internal val BAR_PLAYED = Ink.full
internal val BAR_LOADED = Ink.low
internal val BAR_TRACK = Ink.track
internal val BAR_TICK = Ink.mid
