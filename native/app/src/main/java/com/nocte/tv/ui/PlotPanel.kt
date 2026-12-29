package com.nocte.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.ui.look.ArtUnder
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.GLASS_RADIUS
import com.nocte.tv.ui.look.BackPill
import com.nocte.tv.ui.look.PANEL_RADIUS
import com.nocte.tv.ui.look.cinemaGlass
import com.nocte.tv.ui.look.glass
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.glideTo
import kotlinx.coroutines.android.awaitFrame

/*
 * Leer más (Kodyfin's, and the design's own rule in Movimiento: "una sinopsis que no cabe termina en puntos suspensivos y
 * la ficha ofrece Leer más"): a page's plot or bio that runs past its lines ends in "… Leer más" and takes the focus, as
 * Vesper Home's synopsis does; OK shows the whole text over the page (FullText) and Back comes back to it.
 */

/** Room round the plot for its focus as it takes it (Vesper Home's synopsis: 6 by 3 dp): the text stays where it was. */
private const val PLOT_PAD_X = Space.S12
private const val PLOT_PAD_Y = Space.S8

/**
 * A page's plot: [maxLines] of [style] in [width]. One that fits is plain text; one cut ends in "… Leer más" (the words
 * cut at a word, "Leer más" in the text's own white), takes the focus as Vesper Home's synopsis (a light fill inside the
 * focus ring, its words whole white) and OK on it is [onRead]. [down] is where Down goes from it (the page's first
 * button), when there is one. [modifier] places it where the plain text would be.
 */
@Composable
internal fun PagePlot(text: String, style: TextStyle, maxLines: Int, width: Dp, onRead: () -> Unit,
                      requester: FocusRequester, down: FocusRequester? = null, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val more = stringResource(R.string.plot_more)
    val widthPx = with(density) { width.roundToPx() }
    val cut = remember(text, style, maxLines, widthPx, more) {
        PlotCut.of(measurer, text, style, maxLines, widthPx, more, Look.Dark.text)
    }
    if (cut == null) {
        BasicText(text, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis, modifier = modifier.width(width))
        return
    }
    var focused by remember { mutableStateOf(false) }
    val p by cinemaFocus(focused)
    Box(modifier
        .focusRequester(requester)
        .focusProperties { if (down != null) this.down = down }
        .onFocusChanged { focused = it.isFocused }
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onRead)
        .drawBehind {
            // Its frame past the words by its padding, so the words take [width] where the plain text would, however
            // narrow the room round them
            inset(-PLOT_PAD_X.dp.toPx(), -PLOT_PAD_Y.dp.toPx()) {
                cinemaGlass(GLASS_RADIUS.dp.toPx(), p)
            }
        }) {
        BasicText(cut, style = style.copy(color = lerp(style.color, Look.Dark.text, p)), maxLines = maxLines,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.width(width))
    }
}

/** Where a plot is cut for "… Leer más": measuring alone, as the plot will draw. */
internal object PlotCut {
    /** Words the cut never ends on before the ellipsis. */
    private const val TRAILING = ",;:.—–-·"

    /**
     * [text] cut so that "… [more]" ends its [maxLines]th line in [width] px, or null when the whole text fits. The cut
     * falls at the end of a word, its punctuation left out; [moreColor] and a heavier weight mark [more].
     */
    fun of(measurer: TextMeasurer, text: String, style: TextStyle, maxLines: Int, width: Int, more: String,
           moreColor: Color): AnnotatedString? {
        if (text.isBlank() || maxLines <= 0 || width <= 0) return null
        val constraints = Constraints(maxWidth = width)
        val whole = measurer.measure(text, style, overflow = TextOverflow.Clip, maxLines = maxLines, constraints = constraints)
        if (!whole.didOverflowHeight) return null
        val last = (whole.lineCount - 1).coerceAtMost(maxLines - 1)
        val lineStart = whole.getLineStart(last)
        val y = (whole.getLineTop(last) + whole.getLineBottom(last)) / 2f
        val tail = measurer.measure(tail(more, moreColor), style, maxLines = 1).size.width
        var end = whole.getOffsetForPosition(Offset((width - tail).toFloat().coerceAtLeast(0f), y)).coerceIn(lineStart, text.length)
        // Back a word at a time until the cut and its "… Leer más" fit the lines: one word too many wraps to a line more
        repeat(12) {
            val shown = shown(text, end, lineStart, more, moreColor)
            val measured = measurer.measure(shown, style, overflow = TextOverflow.Clip, maxLines = maxLines, constraints = constraints)
            if (!measured.didOverflowHeight || end <= lineStart) return shown
            end = wordBefore(text, end, lineStart)
        }
        return shown(text, lineStart, lineStart, more, moreColor)
    }

    /** The text up to [end], at a word's end (not before [floor]), and its "… [more]". */
    private fun shown(text: String, end: Int, floor: Int, more: String, moreColor: Color): AnnotatedString {
        var stop = end.coerceIn(0, text.length)
        // A word cut in half goes whole: back to the space before it, when the line has one
        if (stop < text.length && !text[stop].isWhitespace()) {
            val space = text.lastIndexOf(' ', stop - 1)
            if (space >= floor && space > 0) stop = space
        }
        val words = text.substring(0, stop).trimEnd().trimEnd { it in TRAILING || it.isWhitespace() }
        return buildAnnotatedString {
            append(words)
            append(tail(more, moreColor))
        }
    }

    private fun tail(more: String, moreColor: Color): AnnotatedString = buildAnnotatedString {
        append("… ")
        withStyle(SpanStyle(color = moreColor, fontWeight = Type.cardName.fontWeight)) { append(more) }
    }

    /** The end of the word before the one that ends at [end], not before [floor]. */
    private fun wordBefore(text: String, end: Int, floor: Int): Int {
        var at = (end - 1).coerceAtMost(text.length - 1)
        while (at > floor && text[at].isWhitespace()) at--
        while (at > floor && !text[at].isWhitespace()) at--
        return at.coerceAtLeast(floor)
    }
}

/** A line of the whole text (Type.reading's), and how many a press of Up or Down moves it. */
private const val FULL_LINE = 38
private const val FULL_STEP = 4
/** The whole text's width at most: lines read in one sweep from the sofa, on a page the whole screen. */
private const val FULL_W = 1200
/** How deep the title's artwork lies under the text: as the page under a dialog, so its colour alone is left. */
private const val FULL_DIM = .72f
/** The text's room inside its panel of glass, each side and over and under it. */
private const val PANEL_SIDE = Space.S28
private const val PANEL_ROOM = Space.S24

/**
 * The whole text over the page (Leer más: Vesper Home's full text, DetailsSheet.openFullText): [heading] and "‹ Volver" at
 * its top, the text on the panels' glass, which takes the focus ([first]), the frame of light showing it does; a text taller than its room
 * moves with Up and Down, a few lines a press, gliding on from where it is as the page's column does ([glideTo]), and Up
 * at its top reaches "‹ Volver". Back (the page's) or "‹ Volver" closes
 * it ([onClose]). It covers the page, the title's artwork frosted under it, its words at the page's gutter, its box as
 * tall as its text ([modifier]).
 */
@Composable
internal fun FullText(heading: String, text: String, first: FocusRequester, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    // Where the text is going: each press moves it on from there, the glide following
    var goal by remember { mutableIntStateOf(0) }
    LaunchedEffect(goal) { scroll.glideTo(goal) }
    var focused by remember { mutableStateOf(false) }
    val p by cinemaFocus(focused)
    // The title's artwork deep in the dark under the text, over the theme's ground: nothing of the page shows through it.
    // The page's one anatomy (Page): Volver its first line, the heading its title, the text's panel under them down to the
    // page's foot
    Page(modifier.background(LocalLook.current.ground), canvas = { ArtUnder(FULL_DIM) }, shade = false) {
        Column(Modifier.fillMaxSize().padding(bottom = PageGrid.BOTTOM.dp)) {
            PageHead(heading, first = { BackPill(stringResource(R.string.full_text_back), onClose) }, pill = true)
            Spacer(Modifier.height(PageGrid.HEAD_GAP.dp))
            Box(Modifier
                .padding(start = PageGrid.GUTTER.dp)
                .widthIn(max = FULL_W.dp)
                .fillMaxWidth()
                // As tall as the text, up to the page's foot (the household, 13 December 2026: an empty box «queda raro y vacío»)
                .weight(1f, fill = false)
                .focusRequester(first)
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val step = with(density) { (FULL_LINE * FULL_STEP).dp.roundToPx() }
                    when (event.key) {
                        // At its top, Up goes on to "‹ Volver"
                        Key.DirectionUp -> if (goal > 0) { goal = (goal - step).coerceAtLeast(0); true } else false
                        Key.DirectionDown -> { goal = (goal + step).coerceIn(0, scroll.maxValue); true }
                        Key.DirectionLeft, Key.DirectionRight -> true
                        else -> false
                    }
                }
                .focusable()
                // The panels' glass, the frame of light on it while it has the focus
                .glass(PANEL_RADIUS.dp)
                .drawBehind { cinemaGlass(PANEL_RADIUS.dp.toPx(), p, fill = false) }
                .padding(horizontal = PANEL_SIDE.dp, vertical = PANEL_ROOM.dp)) {
                Box(Modifier.verticalScroll(scroll, enabled = false)) {
                    BasicText(text, style = Type.reading)
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { first.requestFocus() }
    }
}
