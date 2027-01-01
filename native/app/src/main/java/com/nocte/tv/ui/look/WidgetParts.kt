package com.nocte.tv.ui.look

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/*
 * The desktop's widgets' pieces (docs/brisa/escritorio.py's widgets(), the household's sketch of 30 December 2026): one card for
 * them all, as wide and as high as they make it (31 December 2026), and what goes in it at each of its sizes ([WidgetShape]). A card
 * is one thing to focus and press; what is in it is read, never walked, but for a song's controls ([WidgetKey]).
 */

/** A widget's cell, the gap between two, and how large a widget of some cells is, in board pixels: the sketch's are two by two. */
object WidgetGrid {
    const val W = 152
    const val H = 86
    const val GAP = 20
    /** What is inside a card, from its sides, and from its top and its foot. */
    const val SIDE = 24
    const val EDGE = 20

    /** A cover's or a logo's corners in a card. */
    const val SONG_RADIUS = 12

    fun width(cells: Int) = cells * W + (cells - 1) * GAP
    fun height(cells: Int) = cells * H + (cells - 1) * GAP
    fun left(column: Int) = column * (W + GAP)
    fun top(row: Int) = row * (H + GAP)

    /** Whether a widget of [w] by [h] cells has room for a song's controls: at its foot, or at the end of a long line. */
    fun songKeys(w: Int, h: Int): Boolean = if (h == 1) w >= SONG_LINE_W else w > 1

    /** A song's cover's side, or a channel's logo's, in a widget of [w] by [h] cells, as [WidgetSong] lays it out. */
    fun songCover(w: Int, h: Int): Int = when {
        h == 1 -> SLIM_ART
        w == 1 -> width(1) - 2 * SONG_IN
        h == 2 -> if (w == 2) SONG_COVER else SONG_COVER_LARGE
        w == 2 -> minOf(width(w) - 2 * SONG_IN, height(h) - 2 * SONG_IN - SONG_UNDER)
        else -> minOf(height(h) - 2 * SONG_IN, width(w) - 2 * SONG_IN - SONG_WORDS)
    }
}

/** How a widget of some cells is laid out: one line, a narrow tower, the sketch's card, or a large one. */
enum class WidgetShape {
    /** One cell high: its mark, its words and what it says at its end, in one line. */
    SLIM,
    /** One cell wide: its mark at the top, what it says under it. */
    TOWER,
    /** Two high: the sketch's. */
    CARD,
    /** Three or four high. */
    LARGE;

    companion object {
        fun of(w: Int, h: Int): WidgetShape = when {
            h == 1 -> SLIM
            w == 1 -> TOWER
            h == 2 -> CARD
            else -> LARGE
        }
    }
}

/**
 * A widget's card, [w] by [h] cells from the cell [x], [y] of its grid, going there on its spring as it is carried or as another makes it
 * give way ([carried]): the piece's surface, its shadow and rim, and with the focus the kit's ring, lift and halo, growing a little, less
 * than its gap. [lifted]: it is being carried (Mover), or [stretching] (Tamaño), which its corner says. [name] says what it is to whoever
 * cannot see it; [opens], what its mini app goes back into ([CardWay]).
 */
@Composable
fun WidgetCard(x: Int, y: Int, w: Int, h: Int, name: String, onClick: () -> Unit, modifier: Modifier = Modifier, lifted: Boolean = false,
               stretching: Boolean = false, opens: String? = null, onLongClick: (() -> Unit)? = null, onFocused: (Boolean) -> Unit = {}, content: @Composable BoxScope.() -> Unit) {
    val p = rememberFocusGlide()
    val wide = animateIntAsState(WidgetGrid.width(w), Motion.glide(), label = "wide")
    val high = animateIntAsState(WidgetGrid.height(h), Motion.glide(), label = "high")
    Box(Modifier.offset(WidgetGrid.left(x).dp, WidgetGrid.top(y).dp)
        .then(modifier).semantics { contentDescription = name }.carried(lifted, glides = true).onTopWhileFocused(p).pressed(onClick, onLongClick) {
            p.focus(it)
            onFocused(it)
        }
        .layout { measurable, _ ->
            val placed = measurable.measure(Constraints.fixed(wide.value.dp.roundToPx(), high.value.dp.roundToPx()))
            layout(placed.width, placed.height) { placed.place(0, 0) }
        }
        .widgetFace { p.value }) {
        Box(Modifier.matchParentSize().opensFrom(opens, WIDGET_RADIUS.dp), content = content)
        if (stretching) StretchMark(Modifier.align(Alignment.BottomEnd))
    }
}

/** The corner a widget is stretched by (Tamaño): an arc of the accent inside its own. */
@Composable
private fun StretchMark(modifier: Modifier) = Spacer(modifier.padding(STRETCH_IN.dp).size(STRETCH_SIDE.dp).drawBehind {
    drawArc(Brisa.accent, 0f, 90f, useCenter = false, topLeft = Offset(-size.width, -size.height), size = Size(2 * size.width, 2 * size.height),
        style = Stroke(STRETCH_LINE.dp.toPx(), cap = StrokeCap.Round))
})

/** [WidgetCard] at a still focus [p] (the kit's board): its frame alone. */
@Composable
internal fun WidgetFrame(w: Int, h: Int, p: () -> Float, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) =
    Box(modifier.size(WidgetGrid.width(w).dp, WidgetGrid.height(h).dp).widgetFace(p), content = content)

/** A widget's face, and a mini app's cards' (MiniParts.kt): the piece's surface, and with the focus [p] the kit's ring, lift and halo. */
internal fun Modifier.widgetFace(p: () -> Float): Modifier = this
    .graphicsLayer { focusRise(p(), Grow.CARD, side = WIDGET_GROW) }
    .drawWithContent {
        val r = WIDGET_RADIUS.dp.toPx()
        surface(Brisa.look.surface, r, Lift.E1)
        focusGlow(FocusLight.color, p(), radius = r)
        drawContent()
        focusEdge(p(), r, gap = CARD_RING_GAP.dp.toPx())
    }

/** A free cell while a widget is carried: its outline alone, dashed. */
@Composable
fun WidgetCellMark(x: Int, y: Int) = Spacer(Modifier.offset(WidgetGrid.left(x).dp, WidgetGrid.top(y).dp).size(WidgetGrid.W.dp, WidgetGrid.H.dp).appear().drawBehind {
    val line = 2.dp.toPx()
    drawRoundRect(Brisa.look.text, Offset(line / 2, line / 2), Size(size.width - line, size.height - line), CornerRadius(WIDGET_RADIUS.dp.toPx()),
        Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH.dp.toPx(), DASH.dp.toPx()))), alpha = DASH_INK)
})

/** What a widget is: its [icon] and its [words], over its picture ([onArt]) or its surface; without words (a tower's) its icon alone. */
@Composable
fun WidgetCaption(icon: ImageVector, words: String, modifier: Modifier = Modifier, onArt: Boolean = false) =
    Row(modifier, Arrangement.spacedBy(CAPTION_GAP.dp), Alignment.CenterVertically) {
        Icon(icon, { if (onArt) Type.widgetCaptionOnArt.color else Brisa.look.meta }, CAPTION_ICON.dp)
        if (words.isNotEmpty()) BasicText(words, style = if (onArt) Type.widgetCaptionOnArt else Type.widgetCaption, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }

// ----- one line -----------------------------------------------------------------------------------------------------------

/**
 * A widget one cell high ([WidgetShape.SLIM]): its mark ([mark]: an icon, a cover, a logo), its [name] and its quieter [line], and
 * at its end what it says at a glance ([value]) or what [end] draws. One cell wide, the mark and the value alone.
 */
@Composable
fun WidgetSlim(w: Int, name: String, line: String?, value: String? = null, end: (@Composable RowScope.() -> Unit)? = null, mark: @Composable () -> Unit) =
    Row(Modifier.fillMaxSize().padding(horizontal = (if (w == 1) SLIM_IN else SLIM_SIDE).dp),
        if (w == 1) Arrangement.spacedBy(SLIM_GAP.dp, Alignment.CenterHorizontally) else Arrangement.spacedBy(SLIM_GAP.dp), Alignment.CenterVertically) {
        mark()
        if (w > 1) Column(Modifier.weight(1f)) {
            BasicText(name, style = Type.widgetName, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (line != null) BasicText(line, style = Type.widgetSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (value != null) BasicText(value, style = Type.widgetDegrees, maxLines = 1, softWrap = false)
        end?.invoke(this)
    }

/** [WidgetSlim]'s mark: an [icon]. */
@Composable
fun SlimIcon(icon: ImageVector) = Icon(icon, { Brisa.look.body }, SLIM_ICON.dp)

/** [WidgetSlim]'s mark: a picture as high as its line, square, or a still ([wide]). */
@Composable
fun SlimArt(wide: Boolean = false, art: @Composable BoxScope.() -> Unit) = WidgetPicture(if (wide) SLIM_ART * 16 / 9 else SLIM_ART, SLIM_ART, SLIM_RADIUS, art)

/** A picture inside a card, [w] by [h], whole in its own corners. */
@Composable
private fun WidgetPicture(w: Int, h: Int, radius: Int, art: @Composable BoxScope.() -> Unit) =
    Box(Modifier.size(w.dp, h.dp).picture(radius.dp).drawWithContent {
        drawContent()
        cardRim(radius.dp.toPx())
    }, content = art)

/** What a card holds, from its top to its foot, within its sides: its first piece at the top, its last at the foot. */
@Composable
private fun WidgetColumn(narrow: Boolean = false, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().padding(horizontal = (if (narrow) TOWER_SIDE else WidgetGrid.SIDE).dp, vertical = WidgetGrid.EDGE.dp), Arrangement.SpaceBetween, content = content)

/**
 * A widget one cell wide that is no picture ([WidgetShape.TOWER]): [top] what it is, and at its foot what it says, large ([value]), and
 * a few quiet words on two lines ([line]).
 */
@Composable
fun WidgetTower(value: String?, line: String?, top: @Composable () -> Unit) = WidgetColumn(narrow = true) {
    top()
    Column {
        if (value != null) BasicText(value, style = Type.widgetFigure, maxLines = 1, softWrap = false)
        if (line != null) BasicText(line, style = Type.widgetLine, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

// ----- a picture ----------------------------------------------------------------------------------------------------------

/** How a widget of a picture shows it: over the whole card, at its left, or at its top, whole wherever the card is not nearly its shape. */
private enum class ArtPlace {
    WHOLE, LEFT, TOP;

    companion object {
        fun of(w: Int, h: Int): ArtPlace {
            val shape = WidgetGrid.width(w).toFloat() / WidgetGrid.height(h)
            return if (shape > 2.8f) LEFT else if (shape < 1.3f) TOP else WHOLE
        }
    }
}

/** How large a widget of [w] by [h] cells draws its landscape picture, for whoever loads it. */
fun widgetArtSize(w: Int, h: Int): Pair<Int, Int> = when (ArtPlace.of(w, h)) {
    // Rounded up: a picture a hair short of its card would leave a line of the card's surface at its edge
    ArtPlace.WHOLE -> maxOf(WidgetGrid.width(w), (WidgetGrid.height(h) * 16 + 8) / 9).let { it to maxOf(WidgetGrid.height(h), it * 9 / 16) }
    ArtPlace.LEFT -> WidgetGrid.height(h).let { it * 16 / 9 to it }
    ArtPlace.TOP -> WidgetGrid.width(w).let { it to it * 9 / 16 }
}

/** How many [WidgetArt]'s `more` lines fit a widget of [w] by [h] cells: none where the picture is the whole of it. */
fun widgetArtLines(w: Int, h: Int): Int = when (ArtPlace.of(w, h)) {
    ArtPlace.WHOLE -> 0
    ArtPlace.LEFT -> (WidgetGrid.height(h) - 2 * WidgetGrid.EDGE - ART_TOP_H - ART_WORDS_H) / MORE_H
    ArtPlace.TOP -> (WidgetGrid.height(h) - WidgetGrid.width(w) * 9 / 16 - 2 * ART_WORDS_TOP - ART_WORDS_H) / MORE_H
}.coerceAtLeast(0)

/**
 * A widget of a picture, [w] by [h] cells: it fills the card ([art]) under the shade its words read on, where the card is nearly its
 * shape; in a wide one it stands whole at the left, in a high one whole at the top, and the words on the surface. [top] what it is
 * ([WidgetCaption], or [LiveTag]); its [name] and its [line]; where there is room beside it, what comes next ([more], each a time and a
 * name: [widgetArtLines]).
 */
@Composable
fun WidgetArt(w: Int, h: Int, name: String, line: String?, top: @Composable (onArt: Boolean) -> Unit,
              more: List<Pair<String, String>> = emptyList(), art: @Composable BoxScope.() -> Unit) {
    val place = ArtPlace.of(w, h)
    if (place == ArtPlace.WHOLE) return Box(Modifier.fillMaxSize().picture(WIDGET_RADIUS.dp).drawWithContent {
        drawContent()
        cardRim(WIDGET_RADIUS.dp.toPx())
    }) {
        Box(Modifier.matchParentSize(), content = art)
        Spacer(Modifier.matchParentSize().drawBehind { drawRect(ART_SHADE) })
        WidgetColumn {
            top(true)
            Column {
                BasicText(name, style = Type.widgetNameOnArt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (line != null) BasicText(line, Modifier.padding(top = 2.dp), style = Type.widgetLineOnArt, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    val (artW, artH) = widgetArtSize(w, h)
    val narrow = w == 1
    val picture: @Composable () -> Unit = {
        Box(Modifier.size(artW.dp, artH.dp).picture(WIDGET_RADIUS.dp).drawWithContent {
            drawContent()
            if (place == ArtPlace.TOP) drawRect(ART_SHADE_TOP)
            cardRim(WIDGET_RADIUS.dp.toPx())
        }, content = art)
    }
    val words: @Composable (Modifier) -> Unit = { within ->
        Column(within) {
            BasicText(name, style = if (narrow) Type.cardLine.copy(color = Type.cardName.color) else Type.widgetWords, maxLines = if (narrow) 2 else 1, overflow = TextOverflow.Ellipsis)
            if (line != null && !(narrow && h < 3)) BasicText(line, Modifier.padding(top = 2.dp), style = Type.widgetLine, maxLines = if (narrow) 2 else 1, overflow = TextOverflow.Ellipsis)
            if (more.isNotEmpty() && !narrow) Column(Modifier.padding(top = MORE_TOP.dp)) {
                for ((at, what) in more) Row(Modifier.height(MORE_H.dp), Arrangement.spacedBy(MORE_GAP.dp), Alignment.CenterVertically) {
                    BasicText(at, style = Type.widgetHourDegrees, maxLines = 1, softWrap = false)
                    BasicText(what, style = Type.widgetSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    if (place == ArtPlace.LEFT) Row(Modifier.fillMaxSize()) {
        picture()
        Column(Modifier.fillMaxHeight().weight(1f).padding(horizontal = WidgetGrid.SIDE.dp, vertical = WidgetGrid.EDGE.dp), Arrangement.SpaceBetween) {
            top(false)
            words(Modifier)
        }
    } else Column(Modifier.fillMaxSize()) {
        Box {
            picture()
            Box(if (narrow) Modifier.padding(TOWER_WORDS_TOP.dp) else Modifier.padding(horizontal = WidgetGrid.SIDE.dp, vertical = WidgetGrid.EDGE.dp)) { top(true) }
        }
        words(Modifier.padding(horizontal = (if (narrow) TOWER_SIDE else WidgetGrid.SIDE).dp).padding(top = (if (narrow) TOWER_WORDS_TOP else ART_WORDS_TOP).dp))
    }
}

/** A widget that says what may be done, or that there is nothing yet: [top] what it is, a sentence, and a quieter one. */
@Composable
fun WidgetWords(title: String, line: String, top: @Composable () -> Unit) = WidgetColumn {
    top()
    Column {
        BasicText(title, style = Type.widgetWords, maxLines = 2, overflow = TextOverflow.Ellipsis)
        BasicText(line, style = Type.widgetLine, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** A widget whose things are still being read: [top] what it is, and the places of a name and its line, still. */
@Composable
fun WidgetWaiting(shape: WidgetShape, top: @Composable () -> Unit) {
    if (shape == WidgetShape.SLIM) return Row(Modifier.fillMaxSize().padding(horizontal = SLIM_SIDE.dp), verticalAlignment = Alignment.CenterVertically) { top() }
    WidgetColumn(narrow = shape == WidgetShape.TOWER) {
        top()
        val wide = if (shape == WidgetShape.TOWER) .5f else 1f
        Spacer(Modifier.size((WAIT_NAME_W * wide).dp, WAIT_H.dp).drawBehind {
            val high = WAIT_BAR.dp.toPx()
            val corner = CornerRadius(high / 2)
            drawRoundRect(Brisa.look.track, size = Size(size.width, high), cornerRadius = corner)
            drawRoundRect(Brisa.look.track, Offset(0f, size.height - high), Size((WAIT_LINE_W * wide).dp.toPx(), high), corner)
        })
    }
}

// ----- the sky ------------------------------------------------------------------------------------------------------------

/** An hour to come of [WidgetSky]: when, its sky's [icon] and its [degrees]. */
class WidgetHour(val at: String, val icon: ImageVector, val degrees: String)

/** A day to come of it: its [name], its sky's [icon], its [low] and its [high], and where the two stand within the week's, 0 to 1. */
class WidgetDay(val name: String, val icon: ImageVector, val low: String, val high: String, val from: Float, val to: Float)

/** How many hours and days a sky of some cells tells, pure (WidgetDataTest). */
object WidgetSkies {
    fun hours(w: Int, h: Int): Int = when (WidgetShape.of(w, h)) {
        WidgetShape.SLIM -> if (w < 4) 0 else (WidgetGrid.width(w) - SLIM_SKY_WORDS) / SLIM_HOUR_W
        WidgetShape.TOWER -> (WidgetGrid.height(h) - TOWER_SKY_H) / TOWER_HOUR_H
        else -> (WidgetGrid.width(w) - 2 * SKY_SIDE) / HOUR_W
    }.coerceAtLeast(0)

    fun days(w: Int, h: Int): Int = if (WidgetShape.of(w, h) != WidgetShape.LARGE) 0 else (WidgetGrid.height(h) - LARGE_SKY_H) / DAY_H
}

/**
 * The sky now, its [icon], what it is like ([words]) and its [degrees], in a widget of [w] by [h] cells: over the [hours] to come and,
 * where it is high enough, the [days]; without the hours, a [line] of the sun's; the day's [range] beside them where there is room.
 */
@Composable
fun WidgetSky(w: Int, h: Int, icon: ImageVector, words: String, degrees: String, range: String?, hours: List<WidgetHour>, days: List<WidgetDay>, line: String?) {
    when (WidgetShape.of(w, h)) {
        WidgetShape.SLIM -> WidgetSlim(w, words, range ?: line, degrees, end = if (hours.isEmpty()) null else ({
            for (hour in hours) Column(Modifier.width((SLIM_HOUR_W - SLIM_GAP).dp), horizontalAlignment = Alignment.CenterHorizontally) {
                BasicText(hour.at, style = Type.widgetHour, maxLines = 1, softWrap = false)
                BasicText(hour.degrees, style = Type.widgetHourDegrees, maxLines = 1, softWrap = false)
            }
        })) { SlimIcon(icon) }
        WidgetShape.TOWER -> Column(Modifier.fillMaxSize().padding(horizontal = TOWER_SIDE.dp, vertical = WidgetGrid.EDGE.dp), Arrangement.SpaceBetween) {
            Icon(icon, { Brisa.look.body }, TOWER_ICON.dp)
            Column {
                BasicText(degrees, style = Type.widgetFigure, maxLines = 1, softWrap = false)
                BasicText(words, style = Type.widgetLine, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (hours.isNotEmpty()) Column {
                for (hour in hours) Row(Modifier.fillMaxWidth().height(TOWER_HOUR_H.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    BasicText(hour.at, style = Type.widgetHour, maxLines = 1, softWrap = false)
                    Icon(hour.icon, { Brisa.look.body }, CAPTION_ICON.dp)
                    BasicText(hour.degrees, style = Type.widgetHourDegrees, maxLines = 1, softWrap = false)
                }
            }
        }
        else -> Column(Modifier.fillMaxSize().padding(horizontal = SKY_SIDE.dp, vertical = SKY_EDGE.dp), Arrangement.SpaceBetween) {
            val large = WidgetShape.of(w, h) == WidgetShape.LARGE
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                if (large) Row(Modifier.weight(1f, fill = false), Arrangement.spacedBy(SLIM_GAP.dp), Alignment.CenterVertically) {
                    Icon(icon, { Brisa.look.body }, TOWER_ICON.dp)
                    Column {
                        BasicText(words, style = Type.widgetName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (range != null) BasicText(range, style = Type.widgetSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else WidgetCaption(icon, words, Modifier.weight(1f, fill = false))
                BasicText(degrees, style = if (large) Type.widgetFigure else Type.widgetDegrees, maxLines = 1, softWrap = false)
            }
            if (hours.isEmpty()) {
                if (line != null) BasicText(line, style = Type.widgetLine, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                for (hour in hours) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    BasicText(hour.at, style = Type.widgetHour, maxLines = 1, softWrap = false)
                    Icon(hour.icon, { Brisa.look.body }, SKY_ICON.dp, Modifier.padding(top = 7.dp, bottom = 3.dp))
                    BasicText(hour.degrees, style = Type.widgetHourDegrees, maxLines = 1, softWrap = false)
                }
            }
            if (days.isNotEmpty()) Column { for (day in days) SkyDayRow(day, Modifier.height(DAY_H.dp)) }
        }
    }
}

/** A day in one line: its name, its sky, its low and its high with the bar between them, where they stand in the week. */
@Composable
private fun SkyDayRow(day: WidgetDay, modifier: Modifier) = Row(modifier.fillMaxWidth(), Arrangement.spacedBy(MORE_GAP.dp), Alignment.CenterVertically) {
    BasicText(day.name, Modifier.weight(1f), style = Type.widgetSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Icon(day.icon, { Brisa.look.body }, SKY_ICON.dp)
    BasicText(day.low, Modifier.width(DAY_FIGURE_W.dp), style = Type.widgetHour, maxLines = 1, softWrap = false)
    Spacer(Modifier.weight(1f).height(DAY_BAR.dp).drawBehind { spanBar(day.from, day.to) })
    BasicText(day.high, Modifier.width(DAY_FIGURE_W.dp), style = Type.widgetHourDegrees, maxLines = 1, softWrap = false)
}

// ----- posters ------------------------------------------------------------------------------------------------------------

/**
 * A widget of posters, whole and in their own shape, in rows across its [w] by [h] cells: [top] what it is, and each of [count]
 * ([WidgetPosters.fit] at most) drawn by [poster] in its frame.
 */
@Composable
fun WidgetPosterRow(w: Int, h: Int, count: Int, top: @Composable () -> Unit, poster: @Composable BoxScope.(index: Int) -> Unit) {
    val narrow = w == 1
    Column(Modifier.fillMaxSize().padding(horizontal = (if (narrow) TOWER_SIDE else SKY_SIDE).dp, vertical = SKY_EDGE.dp)) {
        top()
        Column(Modifier.padding(top = (if (narrow) WidgetPosters.TOP_NARROW else WidgetPosters.TOP).dp), Arrangement.spacedBy(WidgetPosters.DOWN.dp)) {
            val across = WidgetPosters.across(w)
            for (row in 0 until WidgetPosters.rows(h)) Row(horizontalArrangement = Arrangement.spacedBy(WidgetPosters.gap(w).dp)) {
                for (index in row * across until minOf(count, (row + 1) * across)) WidgetPicture(WidgetPosters.w(w), WidgetPosters.w(w) * 3 / 2, POSTER_RADIUS) { poster(index) }
            }
        }
    }
}

/**
 * How large a widget's posters are, 2:3, how many it holds, and how far apart so they end at its sides (WidgetDataTest): one size
 * in every widget, more of them in a larger one; a tower's a little larger, one over the other.
 */
object WidgetPosters {
    const val W = 62
    const val H = 93
    internal const val TOP = Space.S16
    internal const val TOP_NARROW = Space.S12
    internal const val DOWN = Space.S12
    private const val LEAST_GAP = 10
    private const val TOWER_W = 68

    fun w(w: Int) = if (w == 1) TOWER_W else W
    private fun inside(w: Int) = WidgetGrid.width(w) - 2 * SKY_SIDE
    fun across(w: Int) = if (w == 1) 1 else (inside(w) + LEAST_GAP) / (W + LEAST_GAP)
    fun rows(h: Int) = (h - 1).coerceAtLeast(1)
    fun fit(w: Int, h: Int) = across(w) * rows(h)
    fun gap(w: Int) = if (w == 1) 0f else (inside(w) - across(w) * W).toFloat() / (across(w) - 1)
}

// ----- music --------------------------------------------------------------------------------------------------------------

/**
 * What sounds, or sounded last: its [cover], square and whole, its [name] and its [line], under its bars, moving while it plays
 * ([playing]), or under [kept] for what is only kept from last time (not [queued]); its controls ([keys]) at the foot where they
 * have room ([WidgetGrid.songKeys]), joined in one strip as every screen's ([CardGroup]), the one the arrows are on ([lit], its
 * place; -1: on none) open for its word. In a widget of [w] by [h] cells the cover is as large as it leaves the words room
 * ([WidgetGrid.songCover]): at their left, or over them where the widget is higher than wide. [foot], what stands in the controls'
 * place of what has none ([WidgetNext]), across the card.
 */
@Composable
fun WidgetSong(w: Int, h: Int, name: String, line: String?, queued: Boolean, playing: Boolean, kept: @Composable () -> Unit,
               keys: List<GroupButton> = emptyList(), lit: Int = -1, foot: (@Composable () -> Unit)? = null, cover: @Composable BoxScope.() -> Unit) {
    val side = WidgetGrid.songCover(w, h)
    val shape = WidgetShape.of(w, h)
    val picture: @Composable () -> Unit = { WidgetPicture(side, side, WidgetGrid.SONG_RADIUS, cover) }
    if (shape == WidgetShape.SLIM) return WidgetSlim(w, name, line, end = {
        if (queued) SoundingBars(playing, height = SONG_BARS)
        // Its room kept for the longest word, so opening for one never moves the song's
        if (keys.isNotEmpty()) Box(Modifier.width(SONG_KEYS_W.dp), Alignment.CenterEnd) { CardGroup(keys, lit) }
    }, mark = picture)
    if (shape == WidgetShape.TOWER || shape == WidgetShape.LARGE && w == 2) return Column(Modifier.fillMaxSize().padding(horizontal = SONG_IN.dp, vertical = SONG_IN.dp)) {
        picture()
        Column(Modifier.padding(top = (if (w == 1 || foot != null) Space.S8 else Space.S16).dp)) {
            BasicText(name, style = if (w == 1) Type.cardLine.copy(color = Type.cardName.color) else Type.widgetWords, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (line != null && (w > 1 || h > 2)) BasicText(line, style = Type.widgetLine, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (keys.isNotEmpty()) {
            Spacer(Modifier.weight(1f))
            CardGroup(keys, lit)
        } else if (foot != null && w > 1) {
            Spacer(Modifier.weight(1f))
            foot()
        }
    }
    val large = w > 2
    Box(Modifier.fillMaxSize().padding(start = SONG_IN.dp, top = SONG_IN.dp, end = SONG_END.dp, bottom = SONG_FOOT.dp)) {
        picture()
        Column(Modifier.padding(start = (side + (if (h > 2) WidgetGrid.SIDE else SONG_IN)).dp, top = Space.S4.dp)) {
            Box(Modifier.padding(bottom = Space.S12.dp)) { if (queued) SoundingBars(playing, height = SONG_BARS) else kept() }
            BasicText(name, style = if (h > 2) Type.widgetWords else Type.cardName, maxLines = if (h > 2) 2 else 1, overflow = TextOverflow.Ellipsis)
            if (line != null) BasicText(line, style = if (h > 2) Type.widgetLine else Type.cardLine, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        // Where its words begin: beside its cover, or under it
        val under = Modifier.align(Alignment.BottomStart).padding(start = (if (large) side + (if (h > 2) WidgetGrid.SIDE else SONG_IN) else 0).dp)
        if (keys.isNotEmpty()) CardGroup(keys, lit, if (large) under.padding(bottom = (SONG_IN - SONG_FOOT).dp) else under)
        else if (foot != null) Box(under.fillMaxWidth().padding(end = (SONG_IN - SONG_END).dp, bottom = (SONG_IN - SONG_FOOT).dp)) { foot() }
    }
}

/** How far what is on has gone ([progress]) and what comes after it ([next]: its time and its name), at a widget's foot ([WidgetSong]). */
@Composable
fun WidgetNext(progress: Float, next: Pair<String, String>?) = Column {
    BegunBar(progress, Modifier.fillMaxWidth())
    if (next != null) Row(Modifier.padding(top = Space.S12.dp), Arrangement.spacedBy(MORE_GAP.dp), Alignment.CenterVertically) {
        BasicText(next.first, style = Type.widgetHourDegrees, maxLines = 1, softWrap = false)
        BasicText(next.second, style = Type.widgetSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ----- lines --------------------------------------------------------------------------------------------------------------

/** One thing of a widget of lines: its [icon], its [name] and its quieter [line]. */
class WidgetEntry(val icon: ImageVector, val name: String, val line: String?)

/** A widget of [entries] one under the other, in one column or in several ([w] by [h] cells), as many as fit ([WidgetLines.fit]). */
@Composable
fun WidgetEntries(w: Int, h: Int, entries: List<WidgetEntry>, top: @Composable () -> Unit) {
    val across = WidgetLines.across(w)
    val rows = WidgetLines.rows(h)
    if (h == 1) return Row(Modifier.fillMaxSize().padding(horizontal = SLIM_SIDE.dp), Arrangement.spacedBy(WidgetGrid.GAP.dp), Alignment.CenterVertically) {
        for (column in 0 until across) Box(Modifier.weight(1f)) { entries.getOrNull(column)?.let { WidgetEntryRow(it, WidgetLines.h(h)) } }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = WidgetGrid.SIDE.dp).padding(top = WidgetGrid.EDGE.dp)) {
        top()
        Row(Modifier.padding(top = WidgetLines.TOP.dp), Arrangement.spacedBy(WidgetGrid.GAP.dp)) {
            for (column in 0 until across) Column(Modifier.weight(1f)) {
                entries.drop(column * rows).take(rows).forEach { WidgetEntryRow(it, WidgetLines.h(h)) }
            }
        }
    }
}

@Composable
private fun WidgetEntryRow(entry: WidgetEntry, high: Int) =
    Row(Modifier.fillMaxWidth().height(high.dp), Arrangement.spacedBy(ENTRY_GAP.dp), Alignment.CenterVertically) {
        Icon(entry.icon, { Brisa.look.body }, ENTRY_ICON.dp)
        Column {
            BasicText(entry.name, style = Type.widgetName, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (entry.line != null) BasicText(entry.line, Modifier.padding(top = 2.dp), style = Type.widgetSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }

/** How many lines a widget holds, pure (WidgetDataTest). */
object WidgetLines {
    const val TOP = 10
    fun h(cells: Int) = if (cells <= 2) 62 else if (cells == 3) 76 else 82
    fun rows(cells: Int) = cells
    fun across(w: Int) = (w / 2).coerceAtLeast(1)
    fun fit(w: Int, h: Int) = across(w) * rows(h)
}

/** How much of the accent's light a widget's control has while the arrows are on it, on its card in Noche and in Día alike. */

/** A widget's corners, its pictures', and how far it grows with the focus each side. */
internal const val WIDGET_RADIUS = 22
private const val POSTER_RADIUS = 9
private const val WIDGET_GROW = 4f
/** An empty cell's dashes, and how much of the text's ink they take. */
private const val DASH = 10
private const val DASH_INK = .34f
/** Tamaño's arc: from the card's corner, its side and its line. */
private const val STRETCH_IN = 12
private const val STRETCH_SIDE = 18
private const val STRETCH_LINE = 5
private const val CAPTION_ICON = 22
private const val CAPTION_GAP = 10
/** One line's: its sides, what parts its pieces, its icon, its picture and its corners. */
private const val SLIM_IN = 12
private const val SLIM_SIDE = 22
private const val SLIM_GAP = 14
private const val SLIM_ICON = 32
private const val SLIM_ART = 58
private const val SLIM_RADIUS = 10
/** A tower's sides, its sky's icon, and from its picture to its words. */
private const val TOWER_SIDE = 20
private const val TOWER_ICON = 44
private const val TOWER_WORDS_TOP = 12
/** The shade a picture's words read on. */
private val ART_SHADE = Brush.verticalGradient(0f to Color(0x4D000000), .4f to Color(0x0D000000), 1f to Color(0xC2000000))
/** Where the words are under it: what it is alone over it. */
private val ART_SHADE_TOP = Brush.verticalGradient(0f to Color(0x66000000), .5f to Color(0x00000000))
/** Beside or under a picture: what it is, from the picture to its words, how high its name and its line are, and what comes next's lines. */
private const val ART_TOP_H = 34
private const val ART_WORDS_TOP = 16
private const val ART_WORDS_H = 62
private const val MORE_TOP = 6
private const val MORE_H = 34
private const val MORE_GAP = 14
/** A wait's two places: the name's, its line's, their height and both together's. */
private const val WAIT_NAME_W = 200
private const val WAIT_LINE_W = 130
private const val WAIT_BAR = 18
private const val WAIT_H = 50
private const val SKY_SIDE = 22
private const val SKY_EDGE = 18
private const val SKY_ICON = 26
/** An hour's room across, in the card, in one line and down a tower; what else each holds; a day's line, its figures and its bar. */
private const val HOUR_W = 54
private const val SLIM_HOUR_W = 58
private const val SLIM_SKY_WORDS = 350
private const val TOWER_HOUR_H = 38
private const val TOWER_SKY_H = 190
private const val LARGE_SKY_H = 208
private const val DAY_H = 44
private const val DAY_FIGURE_W = 38
private const val DAY_BAR = 6
private const val SONG_COVER = 100
private const val SONG_COVER_LARGE = 156
private const val SONG_IN = 18
private const val SONG_END = 12
private const val SONG_FOOT = 12
private const val SONG_BARS = 22
/** Its controls' room in one line, one of them open for its word; and how many cells wide a line is that holds them. */
private const val SONG_KEYS_W = 290
private const val SONG_LINE_W = 4
/** Under a cover, its words and its controls; beside it, the least its words take. */
private const val SONG_UNDER = 124
private const val SONG_WORDS = 240
private const val ENTRY_GAP = 20
private const val ENTRY_ICON = 28
