package com.nocte.tv.ui.look

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Scale
import com.nocte.tv.R
import kotlinx.coroutines.flow.first

/**
 * Every full-screen page's one anatomy, in board pixels (1 dp = 1 px of 1920 x 1080; look.md, rule 4). The household, 28
 * December 2026: «coherencia visual y cohesión y estandarización y componentización y reutilización, necesito que todo se
 * sienta un contínuo». Rejilla, Persona, Buscar, Mi lista, Música, Directo, Guía, Juegos, Tu resumen, Ajustes, Todas las
 * apps and a title's page stand on it ([Page], [PageHead], [Shelf], [ShelfCard], the states): the same gutter, the same
 * first line, the same title, the same place for the content, the clock's box clear on all of them.
 */
object PageGrid {
    const val W = 1920
    const val H = 1080
    /** The gutter after the rail (its 112 and 48, [Cinema.EDGE]): a page's words and its rows' first cards. */
    const val GUTTER = Cinema.EDGE
    /** The first line's top: an eyebrow or a back pill; a page with neither, its title. */
    const val TOP = 104
    /** What a page keeps clear at its foot. */
    const val BOTTOM = 48
    /** The right margin, the clock's: a page's words and a row's padding end inside it. */
    const val RIGHT = 64
    /** Where a page's words end: a plot's lines of 1120 from the gutter (Inicio's spotlight's), within its shade. */
    const val WORDS_END = GUTTER + 1120

    /** The clock at the top right (CornerClock): [RIGHT] from the edge, its box [CLOCK_W] x [CLOCK_H] from [CLOCK_TOP]. */
    const val CLOCK_TOP = 38
    const val CLOCK_W = 240
    const val CLOCK_H = 128
    /** The clock's box's left and foot: nothing of a page is under it, its head's lines ending before [CLOCK_LEFT]. */
    const val CLOCK_LEFT = W - RIGHT - CLOCK_W
    const val CLOCK_BOTTOM = CLOCK_TOP + CLOCK_H
    /** How wide a page's head may run: from the gutter to a piece's gap short of the clock's box. */
    const val HEAD_W = CLOCK_LEFT - Gaps.CARDS - GUTTER

    /**
     * The head's lines (their heights) and the gaps between them: the first line, the title, its line. The first line is
     * an eyebrow's own ([EYEBROW_H], [Type.eyebrow]'s line: [PageEyebrow] right over the title), or a pill's where it holds
     * one ([FIRST_H]: a back pill, a credit pill).
     */
    const val FIRST_H = SELECT_H
    const val EYEBROW_H = 28
    const val FIRST_GAP = 16
    const val TITLE_H = 56
    const val LINE_GAP = 8
    const val LINE_H = 32
    /** From the head's foot to what follows it: its pills, or its content where it has none. */
    const val HEAD_GAP = 18
    /** The pills' line ([PillsRow], [SelectChip]), and from their foot to the content. */
    const val PILLS_H = SELECT_H
    const val CONTENT_GAP = 32
    /** A page with its title alone at its head (a place: Películas, Mi lista, Juegos): its pills' top... */
    const val PILLS_TOP = TOP + TITLE_H + HEAD_GAP
    /** ...its content's, where it has no pills (a sentence, the loader, a list)... */
    const val CONTENT_TOP = PILLS_TOP
    /** ...and its content's under its pills (a grid's first row). */
    const val GRID_TOP = PILLS_TOP + PILLS_H + CONTENT_GAP
    /** Between a page's parts: a hero and its first shelf, a shelf's foot and the next one's heading. */
    const val SHELF_GAP = 32
    /** How far a page's words rise as it comes in, with its host's fade (Menos animaciones: none). */
    const val RISE = 16

    /**
     * The title's top: under the first line where a page has one, an eyebrow ([EYEBROW_H]: the heads placed by these, Mi
     * lista's, Juegos', someone's career's, Música's sign-in's). A head whose first line is a pill places what follows it
     * itself (the full text's, under its Volver).
     */
    fun titleTop(first: Boolean = false): Int = if (first) TOP + EYEBROW_H + FIRST_GAP else TOP

    /** The head's foot: its title's, or its line's. */
    fun headBottom(first: Boolean = false, line: Boolean = false): Int =
        titleTop(first) + TITLE_H + if (line) LINE_GAP + LINE_H else 0

    /** The pills' top, under the head ([PILLS_TOP] for a title alone). */
    fun pillsTop(first: Boolean = false, line: Boolean = false): Int = headBottom(first, line) + HEAD_GAP

    /** Where a page's content starts: under its head, and under its pills where it has them ([CONTENT_TOP], [GRID_TOP]). */
    fun contentTop(first: Boolean = false, line: Boolean = false, pills: Boolean = false): Int =
        if (pills) pillsTop(first, line) + PILLS_H + CONTENT_GAP else pillsTop(first, line)
}

/**
 * The steps a layout's own numbers take (look.md 14), where the page's grid ([PageGrid]) and the kit's gaps and growth
 * ([Gaps], [Grow]) name none: four by four to 32, then 40, 48 and 64, so no screen sets a 22 beside another's 24. A
 * piece's own measure (a tile's width, a picture's side) is a constant named for it, in its file or the kit; [HAIRLINE]
 * is a rule's or a rim's width.
 */
object Space {
    const val S4 = 4
    const val S8 = 8
    const val S12 = 12
    const val S16 = 16
    const val S20 = 20
    const val S24 = 24
    const val S28 = 28
    const val S32 = 32
    const val S40 = 40
    const val S48 = 48
    const val S64 = 64
    const val HAIRLINE = 1
}

/**
 * A full-screen page on the one anatomy ([PageGrid]): its [canvas] under everything (the title's artwork, the last
 * picture, the night), the page's shade over it where [shade] says so ([rememberPageShade], Inicio's with its left deeper
 * for the words, the ground deepening as the page moves down: [DetailsPageFrame], [moved] its column's move in pixels),
 * and [content] over them, rising [PageGrid.RISE] into place as the page's host fades it in (the same entry everywhere;
 * none with Menos animaciones). [ready]: what the page shows has come (its words fade in where they stand once it has).
 * The rail and the clock are the root's: a page never draws them, and they never move as pages change.
 */
@Composable
fun Page(modifier: Modifier = Modifier, canvas: (@Composable BoxScope.() -> Unit)? = null, shade: Boolean = true,
         moved: () -> Int = STILL, ready: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    val look = LocalLook.current
    val opening = LocalPageOpening.current
    val rise = remember { Animatable(if (Motion.less) 0f else 1f) }
    LaunchedEffect(Unit) {
        snapshotFlow { !opening.warm && opening.whole }.first { it }
        rise.animateTo(0f, tween(Motion.PAGE_IN_MS, easing = Motion.Decelerate))
    }
    Box(modifier.fillMaxSize()) {
        canvas?.invoke(this)
        val risen: @Composable BoxScope.() -> Unit = {
            Box(Modifier.fillMaxSize().graphicsLayer { translationY = rise.value * PageGrid.RISE.dp.toPx() }) { content() }
        }
        if (shade) {
            // Its content composed at once, so a first focus asked as the page opens finds its pieces (on a cold start
            // its shade is baked off the main thread, frames late); only its drawing waits for the shade's first frame,
            // so its artwork never shows a frame without it (DetailsPageFrame)
            val made = rememberPageShade(look)
            DetailsPageFrame(made, moved, Modifier.drawWithContent { if (made != null) drawContent() }, ready = ready,
                content = risen)
        } else {
            DetailsPageFrame(null, moved, ready = ready, content = risen)
        }
    }
}

private val STILL = { 0 }

/**
 * A page's head at the grid's places ([PageGrid]): at the gutter, [PageGrid.TOP] down, [first] on its own line, an
 * eyebrow's ([PageEyebrow], [PageGrid.EYEBROW_H] high) or, where [pill], a pill's ([BackPill], [PageGrid.FIRST_H]); the
 * [title] in the page's type ([Type.pageTitle]), or the title's official [logo] in its place where it has one ([PageLogo]:
 * CLAUDE.md, a title shows Jellyfin's Logo image, else its name), [after] on its line (a count, [Counter], a hint); the
 * [line] under it ([Type.pageLine]), on [lines] at most (a plot's two, Mi lista's: on the page's words' width,
 * [PageGrid.WORDS_END], ending in an ellipsis). No farther right than [PageGrid.HEAD_W]: clear of the clock's box. A
 * page's pills stand at [PageGrid.pillsTop], its content at [PageGrid.contentTop], each line more a [PageGrid.LINE_H]
 * lower. [placed] false: the head of a list that places it itself (its first item, the list padded to the gutter and the
 * top).
 */
@Composable
fun PageHead(title: String?, modifier: Modifier = Modifier, first: (@Composable () -> Unit)? = null, line: String? = null,
             placed: Boolean = true, lines: Int = 1, pill: Boolean = false, logo: String? = null,
             after: (@Composable RowScope.() -> Unit)? = null) {
    Column((if (placed) modifier.padding(start = PageGrid.GUTTER.dp, top = PageGrid.TOP.dp) else modifier)
        .widthIn(max = PageGrid.HEAD_W.dp)) {
        if (first != null) {
            Row(Modifier.height((if (pill) PageGrid.FIRST_H else PageGrid.EYEBROW_H).dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                first()
            }
            Spacer(Modifier.height(PageGrid.FIRST_GAP.dp))
        }
        Row(Modifier.height(PageGrid.TITLE_H.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            if (logo != null) {
                PageLogo(logo, title.orEmpty(), Modifier.weight(1f, fill = false))
            } else if (title != null) {
                BasicText(title, Modifier.alignByBaseline().weight(1f, fill = false), style = Type.pageTitle, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
            after?.invoke(this)
        }
        if (line != null) {
            Spacer(Modifier.height(PageGrid.LINE_GAP.dp))
            BasicText(line, Modifier
                .height((lines * PageGrid.LINE_H).dp)
                .then(if (lines > 1) Modifier.widthIn(max = (PageGrid.WORDS_END - PageGrid.GUTTER).dp) else Modifier),
                style = Type.pageLine, maxLines = lines, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * A page's eyebrow, its head's first line: its kind, in sentence case (look.md 6), at white 60 % ([Type.eyebrow]), on a
 * line of its own height ([PageGrid.EYEBROW_H]) right over the title, never a pill's.
 */
@Composable
fun PageEyebrow(text: String, modifier: Modifier = Modifier) =
    BasicText(text, modifier, style = Type.eyebrow, maxLines = 1, overflow = TextOverflow.Ellipsis)

/**
 * A title's official logo in a page's head, in its name's place ([PageHead]'s logo): kept whole from the left within
 * the title's line ([PageGrid.TITLE_H] high, [PAGE_LOGO_W] wide at most), nothing in its place while it comes, and the
 * title's [name] in the page's type where it would not load.
 */
@Composable
private fun PageLogo(url: String, name: String, modifier: Modifier) {
    var failed by remember(url) { mutableStateOf(false) }
    if (failed) {
        BasicText(name, modifier, style = Type.pageTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    val context = LocalPlatformContext.current
    val asked = with(LocalDensity.current) { IntSize(PAGE_LOGO_W.dp.roundToPx(), PageGrid.TITLE_H.dp.roundToPx()) }
    val request = remember(url, asked) {
        ImageRequest.Builder(context).data(url).size(asked.width, asked.height).scale(Scale.FIT).build()
    }
    AsyncImage(model = request, contentDescription = name, contentScale = ContentScale.Fit, alignment = Alignment.CenterStart,
        modifier = modifier.width(PAGE_LOGO_W.dp).height(PageGrid.TITLE_H.dp), onError = { failed = true })
}

/** A logo in a page's head at most this wide: a long wordmark's, whole at the title's height. */
private const val PAGE_LOGO_W = 560

/**
 * A row of cards on a page, the one row piece: its heading at the gutter ([RowHeading]: its name, its note, where the
 * focus stands), its cards [shape]'s gap apart under it, the first on the gutter, running from edge to edge as it scrolls
 * ([LightRow]: the focus's light never cut). [row] takes a row's focus handling (RowFocus.row); [state] its scroll. Shelves
 * stand [PageGrid.SHELF_GAP] apart, and as far under a hero. [at] is read where the heading's note composes: a press along
 * the row composes that note alone, not the shelf nor its caller.
 */
@Composable
fun Shelf(title: String, shape: CardShape, modifier: Modifier = Modifier, state: LazyListState = rememberLazyListState(),
          row: Modifier = Modifier, note: String? = null, at: () -> Int? = NOWHERE, of: Int = 0, spark: Boolean = false,
          content: LazyListScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        RowHeading(title, Modifier.padding(start = PageGrid.GUTTER.dp), note, at, of, spark)
        Spacer(Modifier.height(shelfGap(shape).dp))
        LightRow(row.fillMaxWidth(), state, contentPadding = PaddingValues(start = PageGrid.GUTTER.dp, end = PageGrid.RIGHT.dp),
            horizontalArrangement = Arrangement.spacedBy(shape.gap.dp), content = content)
    }
}

private val NOWHERE: () -> Int? = { null }

/** Between a shelf's heading's line and its cards: the room a focused card of [shape] grows into, at least 8. */
fun shelfGap(shape: CardShape): Int = (shape.titleToCards - ROW_HEADING_H).coerceAtLeast(8)

/** A shelf of [shape]'s height, its heading to its cards' foot ([ShelfCard]'s words under them where it has them). */
fun shelfHeight(shape: CardShape, words: Boolean = true): Int =
    ROW_HEADING_H + shelfGap(shape) + if (words) shelfCardHeight(shape) else shape.h

/**
 * The one card with its words under it, at any of the card set's shapes ([CardShape]: a poster's 2:3, a landscape's 16:9,
 * a square, someone's round face, an app's wide banner): [LiftCard]'s focus (it grows [Grow.CARD], rising, its frame of
 * light), and under it at its left its [name] and its [line] (a year, a rating, a date) in the cards' words
 * ([CardWords]), one line each, readable at rest and full with the focus. [card] goes on the picture, which takes the
 * focus (a row's RowFocus.card); [art] fills it.
 */
@Composable
fun ShelfCard(shape: CardShape, name: String, line: String?, onClick: () -> Unit, modifier: Modifier = Modifier,
              card: Modifier = Modifier, onLongClick: (() -> Unit)? = null, onFocused: (Boolean) -> Unit = {},
              art: @Composable BoxScope.() -> Unit) {
    var focused by remember { mutableStateOf(false) }
    // The focus's glide read where the words draw: it composes neither the card nor its words again (December 2026:
    // read here, the two cards a press moves between composed at every frame of it)
    val lit = cinemaFocus(focused)
    Column(modifier
        // Over its neighbours while it has the focus, its growth and light with it
        .zIndex(if (focused) 1f else 0f)
        .onFocusChanged {
            if (it.hasFocus != focused) {
                focused = it.hasFocus
                onFocused(it.hasFocus)
            }
        }
        .size(shape.w.dp, shelfCardHeight(shape).dp)) {
        LiftCard(shape, onClick = onClick, modifier = card, onLongClick = onLongClick, art = {}, overlay = art)
        Spacer(Modifier.height(CARD_WORDS_GAP.dp))
        CardWords(name, line, { lit.value }, Modifier.zIndex(2f))
    }
}

/** A [ShelfCard]'s height: its picture, the gap, its name's line and its line's (kept where it has none). */
fun shelfCardHeight(shape: CardShape): Int = shape.h + CARD_WORDS_GAP + CARD_NAME_H + CARD_LINE_H

/**
 * Under a card: the gap over its words (clear of the focused card's growth and light), its name's line and its line's
 * ([Type.cardName]'s and [Type.cardLine]'s).
 */
const val CARD_WORDS_GAP = 20
const val CARD_NAME_H = 28
const val CARD_LINE_H = 26

/**
 * A page's content waiting: the kit's loader ([LoadingMark]) where the content will come, [left] in (the gutter, or where
 * a pane's own content starts) and [top] down ([PageGrid.contentTop]'s); it shows only once the wait has lasted. [line]
 * says what the wait is beside it, coming and going with it (Gemini at work, the subtitles read for the first time): two
 * lines at most, as far from the right as the loader stands from the left.
 */
@Composable
fun PageLoading(loading: Boolean, modifier: Modifier = Modifier, top: Int = PageGrid.contentTop(),
                left: Int = PageGrid.GUTTER, line: String? = null) {
    if (line == null) {
        LoadingMark(loading, modifier.offset(left.dp, top.dp))
    } else {
        val shown = rememberLoadingShown(loading)
        Row(modifier.padding(start = left.dp, top = top.dp, end = left.dp), verticalAlignment = Alignment.CenterVertically) {
            LoadingMark(loading)
            BasicText(line, Modifier.padding(start = LOADING_WORDS_GAP.dp).graphicsLayer { alpha = shown.value },
                style = Type.pageLine, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Between the loader and the words beside it ([PageLoading]): an icon's gap before its words, as [EmptyState]'s. */
private const val LOADING_WORDS_GAP = Space.S24

/**
 * A page with nothing to show where its content would start ([EmptyState], a sentence on glass, never a blank): what is
 * so in [title], what to do or what comes in [line], [left] in (the gutter, or a pane's start) and [top] down. Inside a
 * panel that is glass already ([onGlass] false: the player's side panels), its words bare on the panel's own glass.
 */
@Composable
fun PageEmpty(title: String, modifier: Modifier = Modifier, line: String? = null, icon: ImageVector? = null,
              top: Int = PageGrid.contentTop(), left: Int = PageGrid.GUTTER, onGlass: Boolean = true) =
    EmptyState(title, modifier.offset(left.dp, top.dp), line, icon, onGlass)

/**
 * A page, or a part of one, that failed, where its content would be: what failed in [title] and the one line every
 * failure says (look.md 11: «Prueba otra vez dentro de un momento»), never a hole; [left] in and [top] down, as
 * [PageEmpty]'s, bare on a panel's glass as its ([onGlass] false).
 */
@Composable
fun PageFailed(title: String, modifier: Modifier = Modifier, top: Int = PageGrid.contentTop(),
               left: Int = PageGrid.GUTTER, onGlass: Boolean = true) =
    EmptyState(title, modifier.offset(left.dp, top.dp), stringResource(R.string.try_again), Icons.cloud, onGlass)
