package com.nocte.tv.ui.look

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/*
 * The widgets' mini apps (the household, 31 December 2026: «me gustaría mejorar todos los widgets para elevarlos a mini apps»): a
 * widget pressed stretches into one, a card nearly the whole screen ([MiniCard]). What the focus is on stands whole at the left
 * ([MiniStage]); the rest at the right. El tiempo's own pieces after them.
 */

/** Where a mini app's card and its parts stand, in board pixels of the screen. */
object MiniGrid {
    const val CARD_X = PageGrid.GUTTER
    const val CARD_Y = 40
    const val CARD_W = PageGrid.W - 2 * CARD_X
    /** The card's foot, and what it keeps clear inside. */
    const val FOOT = PageGrid.H - CARD_Y
    const val IN = 44
    /** Its name, and its tabs on the same line at the right. */
    const val HEAD_TOP = 72
    const val TABS_TOP = HEAD_TOP
    /** What is under them: the stage at the left, the plates at the right. */
    const val TOP = 192
    const val STAGE_LEFT = CARD_X + IN
    const val STAGE_W = 720
    const val STAGE_ART_H = STAGE_W * 9 / 16
    const val LEFT = STAGE_LEFT + STAGE_W + 36
    const val W = CARD_X + CARD_W - IN - LEFT
    const val H = FOOT - IN - TOP
    /** Between plates: the focused one's ring clear of the next. */
    const val GAP = 28
    /** A plate's: two across. */
    const val PLATE_W = (W - GAP) / 2
}

/**
 * What the focus is on, whole, in one card: its [picture] at the top, 16:9 (a cover or a logo stands in the middle of it, [square]),
 * with how far along it is ([progress]), and its [words] under it. Read, never walked.
 */
@Composable
fun MiniStage(words: SpotWords, modifier: Modifier = Modifier, progress: Float = 0f, square: Boolean = false, lead: (@Composable RowScope.() -> Unit)? = null,
              more: (@Composable ColumnScope.() -> Unit)? = null, picture: @Composable BoxScope.() -> Unit) =
    Column(modifier.size(MiniGrid.STAGE_W.dp, MiniGrid.H.dp).drawBehind { surface(Brisa.look.surface, WIDGET_RADIUS.dp.toPx(), Lift.E1) }) {
        Box(Modifier.size(MiniGrid.STAGE_W.dp, MiniGrid.STAGE_ART_H.dp).picture(WIDGET_RADIUS.dp).drawWithContent {
            if (square) drawRect(Brisa.look.track)
            drawContent()
            if (progress > 0f) cardBar(progress)
            cardRim(WIDGET_RADIUS.dp.toPx())
        }, Alignment.Center) {
            if (square) Box(Modifier.size((MiniGrid.STAGE_ART_H - 2 * STAGE_COVER_IN).dp).picture(WidgetGrid.SONG_RADIUS.dp), content = picture)
            else picture()
        }
        SpotlightWords(words, grid = SpotGrid.MINI, plotLines = STAGE_PLOT, lead = lead, more = more)
    }

/** What a [MiniStage] holds at its foot to walk to ([content], one thing over the other): it stays as the stage changes under it. */
@Composable
fun MiniStageFoot(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Box(modifier.offset(MiniGrid.STAGE_LEFT.dp, MiniGrid.TOP.dp).size(MiniGrid.STAGE_W.dp, MiniGrid.H.dp).padding(SpotGrid.MINI.x.dp), Alignment.BottomStart) {
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.S20.dp), content = content)
    }

private const val STAGE_COVER_IN = 36
private const val STAGE_PLOT = 5

// ----- the weather --------------------------------------------------------------------------------------------------------

/** El tiempo's places: the hours at the right, the days across the foot, what the hour is like under its degrees. */
object SkyGrid {
    const val FACTS_TOP = 432
    const val FACT_W = (MiniGrid.STAGE_W - 3 * WidgetGrid.GAP) / 4
    const val FACT_H = 130
    /** Down to the facts' foot. */
    const val HOURS_H = FACTS_TOP + FACT_H - MiniGrid.TABS_TOP
    const val DAYS_TOP = 622
    const val DAY_W = (MiniGrid.CARD_W - 2 * MiniGrid.IN - 6 * WidgetGrid.GAP) / 7
    const val DAY_H = 300
    /** The sun's hours and whose forecast it is, under the days. */
    const val FOOT_TOP = DAYS_TOP + DAY_H + 40
}

/** Something an hour is like: its [icon], what it is ([name]) and how much ([value]). Read, never walked. */
@Composable
fun SkyFact(icon: ImageVector, name: String, value: Int?, modifier: Modifier = Modifier, unit: String? = null) =
    Column(modifier.size(SkyGrid.FACT_W.dp, SkyGrid.FACT_H.dp).drawBehind { surface(Brisa.look.surface, WIDGET_RADIUS.dp.toPx(), Lift.E1) }
        .padding(horizontal = FACT_SIDE.dp, vertical = FACT_EDGE.dp), Arrangement.SpaceBetween) {
        WidgetCaption(icon, name)
        Row(horizontalArrangement = Arrangement.spacedBy(UNIT_GAP.dp)) {
            BasicText(value?.toString() ?: UNTOLD, Modifier.alignByBaseline(), style = Type.widgetFigure, maxLines = 1, softWrap = false)
            if (unit != null && value != null) BasicText(unit, Modifier.alignByBaseline(), style = Type.widgetSub, maxLines = 1, softWrap = false)
        }
    }

/** An hour of [SkyHours]: what it is called ([at], empty for one not told), its sky's [icon] and its [degrees], both told with its name; its warmth and its chance of rain, 0 to 100. */
class SkyPoint(val at: String, val icon: ImageVector?, val degrees: String, val warmth: Float, val rain: Int)

/**
 * A day hour by hour in one card, one thing for the focus while the arrows go along it (its [modifier] hears them): the line of its degrees over its light, each third
 * hour told over it, the rain that may come at the foot, and the hour one is on ([on], between two while it glides) marked down all
 * of it. [title] says which day, [note] what may be done.
 */
@Composable
fun SkyHours(title: String, note: String, points: List<SkyPoint>, on: () -> Float, modifier: Modifier = Modifier) {
    val p = rememberFocusGlide()
    Column(modifier.onTopWhileFocused(p).pressed({}, null) { p.focus(it) }.size(MiniGrid.W.dp, SkyGrid.HOURS_H.dp).widgetFace { p.value }.padding(horizontal = HOURS_SIDE.dp, vertical = WidgetGrid.EDGE.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            BasicText(title, style = Type.widgetName, maxLines = 1, overflow = TextOverflow.Ellipsis)
            HintText(note, style = Type.widgetSub)
        }
        if (points.size < 2) return@Column
        val last = points.lastIndex
        val step = (MiniGrid.W - 2 * HOURS_SIDE).toFloat() / last
        val low = remember(points) { points.minOf { it.warmth } }
        val wide = remember(points) { (points.maxOf { it.warmth } - low).coerceAtLeast(3f) }
        /** How far down the line's place an hour's degrees stand. */
        fun high(index: Int) = CURVE_IN + (1f - (points[index].warmth - low) / wide) * (CURVE_H - 2 * CURVE_IN)
        Box(Modifier.padding(top = Space.S12.dp).fillMaxWidth().weight(1f)) {
            points.forEachIndexed { index, point ->
                if (point.at.isEmpty()) return@forEachIndexed
                Column(Modifier.offset((index * step - TOLD_W / 2f).coerceIn(-TOLD_IN, last * step - TOLD_W + TOLD_IN).dp).width(TOLD_W.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    BasicText(point.degrees, style = Type.widgetName, maxLines = 1, softWrap = false)
                    point.icon?.let { Icon(it, { Brisa.look.body }, SKY_TOLD.dp, Modifier.padding(top = Space.S4.dp)) }
                }
                Box(Modifier.align(Alignment.BottomStart).offset((index * step - TOLD_W / 2f).coerceIn(-TOLD_IN, last * step - TOLD_W + TOLD_IN).dp).width(TOLD_W.dp), Alignment.Center) {
                    BasicText(point.at, style = Type.widgetHour, maxLines = 1, softWrap = false)
                }
            }
            Spacer(Modifier.padding(top = CURVE_TOP.dp).fillMaxWidth().height((CURVE_H + RAIN_H).dp).drawWithCache {
                val x = { index: Int -> (index * step).dp.toPx() }
                val y = { index: Int -> high(index).dp.toPx() }
                val foot = CURVE_H.dp.toPx()
                val line = Path().apply {
                    moveTo(x(0), y(0))
                    for (index in 1..last) {
                        // Through every hour with no corner at any, and never past the two it goes between
                        val from = (y(index) - y(maxOf(index - 2, 0))) / 6f
                        val to = (y(minOf(index + 1, last)) - y(index - 1)) / 6f
                        val third = (x(index) - x(index - 1)) / 3f
                        cubicTo(x(index - 1) + third, y(index - 1) + from, x(index) - third, y(index) - to, x(index), y(index))
                    }
                }
                val under = Path().apply {
                    addPath(line)
                    lineTo(x(last), foot)
                    lineTo(0f, foot)
                    close()
                }
                val light = Brush.verticalGradient(listOf(Brisa.accent.copy(alpha = CURVE_LIGHT), Brisa.accent.copy(alpha = 0f)), 0f, foot)
                val stroke = Stroke(CURVE_LINE.dp.toPx(), cap = StrokeCap.Round)
                val bar = RAIN_W.dp.toPx()
                val rain = RAIN_H.dp.toPx() - RAIN_TOP.dp.toPx()
                onDrawBehind {
                    drawPath(under, light)
                    drawPath(line, Brisa.accent, style = stroke)
                    points.forEachIndexed { index, point ->
                        if (point.rain <= 0) return@forEachIndexed
                        val tall = maxOf(bar, rain * point.rain / 100f)
                        drawRoundRect(Brisa.look.body, Offset(x(index) - bar / 2, size.height - tall), Size(bar, tall), CornerRadius(bar / 2), alpha = RAIN_INK)
                    }
                    // The hour one is on: a line down all of it, and its place on the curve
                    val at = on().coerceIn(0f, last.toFloat())
                    val before = at.toInt()
                    val part = at - before
                    val here = Offset((at * step).dp.toPx(), if (part == 0f) y(before) else y(before) + (y(before + 1) - y(before)) * part)
                    drawLine(Brisa.look.text, Offset(here.x, 0f), Offset(here.x, size.height), MARK_LINE.dp.toPx(), StrokeCap.Round, alpha = MARK_INK)
                    drawCircle(Brisa.look.surface, MARK_R.dp.toPx() + MARK_RIM.dp.toPx(), here)
                    drawCircle(Brisa.accent, MARK_R.dp.toPx(), here)
                }
            })
        }
    }
}

/**
 * A day of the forecast, one to walk to: its [name], its sky's [icon], its [high] and its [low], the chance of rain ([rain]) and where
 * its degrees stand in the week ([from] to [to], 0 to 1). [on]: the one being looked at.
 */
@Composable
fun SkyDayCard(name: String, icon: ImageVector, high: String, low: String, rain: String?, from: Float, to: Float, on: Boolean, onClick: () -> Unit,
               modifier: Modifier = Modifier, onFocused: (Boolean) -> Unit = {}) {
    val p = rememberFocusGlide()
    Column(modifier.onTopWhileFocused(p).pressed(onClick, null) {
        p.focus(it)
        onFocused(it)
    }.size(SkyGrid.DAY_W.dp, SkyGrid.DAY_H.dp).widgetFace { p.value }.drawBehind { if (on) chosenFrame(WIDGET_RADIUS.dp.toPx()) }
        .padding(horizontal = WidgetGrid.SIDE.dp, vertical = WidgetGrid.EDGE.dp), Arrangement.SpaceBetween) {
        BasicText(name, style = Type.widgetName, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Icon(icon, { Brisa.look.body }, DAY_ICON.dp)
            Column(horizontalAlignment = Alignment.End) {
                BasicText(high, style = Type.widgetFigure, maxLines = 1, softWrap = false)
                BasicText(low, style = Type.widgetSub, maxLines = 1, softWrap = false)
            }
        }
        Column {
            Spacer(Modifier.fillMaxWidth().height(SPAN_H.dp).drawBehind { spanBar(from, to) })
            Box(Modifier.padding(top = Space.S12.dp).height(RAIN_WORDS_H.dp)) { if (rain != null) WidgetCaption(Icons.rain, rain) }
        }
    }
}

private const val UNIT_GAP = 6
private const val UNTOLD = "–"
private const val FACT_SIDE = 20
private const val FACT_EDGE = 18
private const val HOURS_SIDE = 40
/** What an hour is told in: its room, how far it goes past the line's ends, and its icon. */
private const val TOLD_W = 64
private const val TOLD_IN = 20f
private const val SKY_TOLD = 28
/** The curve: from the card's words, its height, what it keeps clear over and under it, its line and its light. */
private const val CURVE_TOP = 76
private const val CURVE_H = 236
private const val CURVE_IN = 16f
private const val CURVE_LINE = 4
private const val CURVE_LIGHT = .34f
/** The rain's bars under it. */
private const val RAIN_H = 52
private const val RAIN_TOP = 12
private const val RAIN_W = 10
private const val RAIN_INK = .55f
/** The mark of the hour one is on. */
private const val MARK_LINE = 2
private const val MARK_INK = .5f
private const val MARK_R = 9
private const val MARK_RIM = 4
private const val DAY_ICON = 60
private const val SPAN_H = 8
private const val RAIN_WORDS_H = 26
