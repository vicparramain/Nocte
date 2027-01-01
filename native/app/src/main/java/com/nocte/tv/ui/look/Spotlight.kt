package com.nocte.tv.ui.look

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.size.Scale
import com.nocte.tv.Tuning
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/*
 * One head for every page (Brisa's stage 1, the household's bible: native/docs/brisa/make.py's hero_words and ficha): the
 * artwork at the top right, dissolving into the ground ([SpotlightWindow]); beside it the words' column
 * ([SpotlightWords]): the eyebrow in the accent, the title (its logo, else its name on two lines at most), the facts with
 * the rating's star, the tags on a line of their own, the plot's lines; under them the page's own line and its buttons
 * ([SpotlightFoot]), where the grid says, whatever the words' height. Words, a picture and actions, nothing of Jellyfin's:
 * Inicio, a title's page, Directo, Juegos, an artist, a podcast or a person draw their head with it, and [Spotlight] puts
 * the three together where a page has nothing else.
 */

/**
 * Where a head's words stand, in board pixels: their column from ([x], [y]), [w] wide; the title's size ([title]: its name's
 * type, its logo's height on two of its lines); the gaps over the title, the facts, the tags and the plot; and where a
 * page's own [line] and its [actions] stand under the words (the ficha's «Dirigida por» and its buttons).
 */
@Immutable
class SpotGrid private constructor(val x: Int, val y: Int, val w: Int, val title: Int, val titleGap: Int, val factsGap: Int,
                                   val tagsGap: Int, val plotGap: Int, val line: Int, val actions: Int) {
    /** The words' room: from their top to [LINE_GAP] over the line, so a long head gives up lines of its plot first. */
    val room: Int get() = line - LINE_GAP - y

    /** The title's logo at most: as high as its name's two lines stand. */
    val logoH: Int get() = (title * TITLE_LINE * 2).roundToInt()

    companion object {
        /**
         * Inicio's (make.py's hero_words): from (128, 168), 612 wide, the title 80, 16 under the eyebrow, the facts 22 under
         * it, the tags 14 under those, the plot 20 under them, its three lines ending with the window's foot (596); the pick's
         * button 24 under that.
         */
        val HERO = SpotGrid(Cinema.EDGE, 168, 612, 80, 16, 22, 14, 20, line = 621, actions = 621)

        /**
         * A title's page (make.py's ficha): from (128, 150), 620 wide, the title 78, 12 under the eyebrow, the facts 16
         * under it, the tags 12, the plot 16; «Dirigida por» at 596, the buttons at 652.
         */
        val PAGE = SpotGrid(Cinema.EDGE, 150, 620, 78, 12, 16, 12, 16, line = 596, actions = 652)

        /** A widget's mini app's stage ([MiniStage]): under its picture, inside its card, down to the card's foot. */
        val MINI = (MiniGrid.H - MiniGrid.STAGE_ART_H).let { foot -> SpotGrid(32, 26, MiniGrid.STAGE_W - 2 * 32, 46, 10, 12, 12, 14, line = foot, actions = foot) }

        /** Between the words' foot and the line under them, at least. */
        const val LINE_GAP = 24
    }
}

/** A title's name's line height against its size (Brisa's .display: .98). */
const val TITLE_LINE = .98f

/**
 * What a head says: [key] tells one subject from the next (for [SpotlightChange]); its [eyebrow] (why it is here, what it
 * is, where), its [name] and its [logo] (a picture's model: a URL or a request of its own); its [facts] in their order
 * (the year, a genre, the length or the seasons; an episode's numbers and name), [rating] after them with its star; its
 * [tags] (an age rating, 4K, HDR, 5.1); its [plot].
 */
@Immutable
data class SpotWords(val name: String, val key: Any = name, val eyebrow: String? = null, val logo: Any? = null,
                     val facts: List<String> = emptyList(), val rating: String? = null, val tags: List<String> = emptyList(),
                     val plot: String? = null)

/**
 * The head's picture ([picture], filling it) at the screen's top right, dissolving into the ground ([ArtBlended]): one size on
 * every page and over every row; [rise], how far the page has glided to its rows, takes it out.
 */
@Composable
fun SpotlightWindow(modifier: Modifier = Modifier, rise: () -> Float = { 0f }, picture: @Composable BoxScope.() -> Unit) =
    ArtBlended({ Brisa.art }, modifier, rise, picture)

/**
 * The words' column at the grid's place ([grid]): the eyebrow, after the marks of [lead] (a channel's mark, the live dot, a
 * service's logo), on two lines where it needs them, never cut; the title; the facts on one line, dropping a whole part at
 * their end where they would not fit (never cut either); the tags on theirs, dropping the last that would not fit; the plot
 * on [plotLines] lines at most, ending in an ellipsis, and fewer where the column's [room] (board pixels from its top) runs
 * out, as it is measured last; then [more] (a begun title's bar, a note), measured before it. [compact]: its smaller self
 * over Inicio's rows of posters, the title on one line.
 */
@Composable
fun SpotlightWords(words: SpotWords, modifier: Modifier = Modifier, grid: SpotGrid = SpotGrid.PAGE, compact: Boolean = false,
                   room: Int = grid.room, plotLines: Int = if (compact) COMPACT_PLOT_LINES else PLOT_LINES,
                   lead: (@Composable RowScope.() -> Unit)? = null, more: (@Composable ColumnScope.() -> Unit)? = null) {
    Column(modifier.padding(start = grid.x.dp, top = grid.y.dp).width(grid.w.dp).heightIn(max = room.dp)) {
        val eyebrow = words.eyebrow
        if (eyebrow != null || lead != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                lead?.invoke(this)
                eyebrow?.let { Eyebrow(it, Modifier.weight(1f, fill = false), title = true, lines = if (compact) 1 else 2) }
            }
        }
        SpotTitle(words, grid, compact, Modifier.padding(top = if (eyebrow != null || lead != null) grid.titleGap.dp else 0.dp))
        if (words.facts.isNotEmpty() || words.rating != null) {
            FactsLine(words.facts, words.rating, Modifier.padding(top = grid.factsGap.dp))
        }
        // Over the posters their room goes to the plot's second line
        if (words.tags.isNotEmpty() && !compact) TagsLine(words.tags, Modifier.padding(top = grid.tagsGap.dp))
        words.plot?.let { plot ->
            BasicText(plot, Modifier.padding(top = grid.plotGap.dp).weight(1f, fill = false), style = Type.plot,
                maxLines = plotLines, overflow = TextOverflow.Ellipsis)
        }
        more?.invoke(this)
    }
}

/** The plot's lines in a head, and over Inicio's rows of posters. */
const val PLOT_LINES = 3
const val COMPACT_PLOT_LINES = 2

/**
 * Under a head's words, at the grid's places whatever their height: the page's own [line] at [SpotGrid.line] (the ficha's
 * «Dirigida por X ›» and «Leer más»), its [actions] at [SpotGrid.actions] (its buttons; Inicio's pick's).
 */
@Composable
fun SpotlightFoot(grid: SpotGrid, modifier: Modifier = Modifier, line: (@Composable RowScope.() -> Unit)? = null,
                  actions: (@Composable () -> Unit)? = null) {
    Box(modifier) {
        line?.let {
            Row(Modifier.padding(start = grid.x.dp, top = grid.line.dp).width(grid.w.dp), verticalAlignment = Alignment.CenterVertically,
                content = it)
        }
        actions?.let { Box(Modifier.padding(start = grid.x.dp, top = grid.actions.dp)) { it() } }
    }
}

/**
 * A head whole, where a page has nothing else round it: the window with [picture], the words ([words], changing as
 * [SpotlightChange] says) and under them the page's [line] and [actions]; [rise] lifts it all as the page glides to its rows.
 */
@Composable
fun Spotlight(words: SpotWords?, picture: @Composable BoxScope.() -> Unit, modifier: Modifier = Modifier,
              grid: SpotGrid = SpotGrid.PAGE, rise: () -> Float = { 0f }, lead: (@Composable RowScope.() -> Unit)? = null,
              more: (@Composable ColumnScope.() -> Unit)? = null, line: (@Composable RowScope.() -> Unit)? = null,
              actions: (@Composable () -> Unit)? = null) {
    Box(modifier.fillMaxSize()) {
        SpotlightWindow(rise = rise, picture = picture)
        Box(Modifier.graphicsLayer { translationY = -rise() }) {
            SpotlightChange(words, key = { it.key }, logo = { it.logo }) { SpotlightWords(it, grid = grid, lead = lead, more = more) }
            SpotlightFoot(grid, line = line, actions = actions)
        }
    }
}

/**
 * A head's words changing subject ([shown], told apart by [key]): the last fade out as they were, over half a fade, and the
 * next fade in over Motion's fade rising [RISE] once their logo ([logo]'s model) is there, a moment at most
 * ([LOGO_WAIT_MS]), so neither jumps in size as it shows; back to the words on show before they had gone, they come back
 * where they are. Menos animaciones keeps the fades. Their [content] composes the words, as large as they were.
 */
@Composable
fun <T : Any> SpotlightChange(shown: T?, key: (T) -> Any, logo: (T) -> Any?, modifier: Modifier = Modifier,
                              content: @Composable (T) -> Unit) {
    val context = LocalPlatformContext.current
    val nextKey = shown?.let(key)
    var shownKey by remember { mutableStateOf(nextKey) }
    val last = remember { Last<T>() }
    if (nextKey == shownKey) last.value = shown
    val fade = remember { Animatable(1f) }
    val rise = remember { Animatable(0f) }
    LaunchedEffect(nextKey) {
        if (nextKey == shownKey) {
            if (fade.value < 1f) {
                launch { rise.animateTo(0f, Motion.glide(IN_MS)) }
                fade.animateTo(1f, Motion.fade(IN_MS))
            }
            return@LaunchedEffect
        }
        if (shownKey != null && fade.value > 0f) fade.animateTo(0f, Motion.fade((fade.value * OUT_MS).toInt()))
        fade.snapTo(0f)
        rise.snapTo(1f)
        // The next one's logo first, its name standing in where it never comes
        val model = shown?.let(logo)?.takeIf { Tuning.on("pictures") }
        if (model != null) withTimeoutOrNull(LOGO_WAIT_MS) {
            SingletonImageLoader.get(context).execute(logoRequest(context, model))
            LogoMakes.read(context, model)
        }
        shownKey = nextKey
        launch { rise.animateTo(0f, Motion.glide(IN_MS)) }
        fade.animateTo(1f, Motion.fade(IN_MS))
    }
    Box(modifier.graphicsLayer {
        alpha = fade.value
        translationY = RISE.dp.toPx() * rise.value * Motion.moves
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }) {
        last.value?.let { content(it) }
    }
}

/** The words on show, kept as they were while they fade out for the next. */
private class Last<T> {
    var value: T? = null
}

/** The change's fades, its rise and how long the next words wait for their logo. */
private const val OUT_MS = Motion.FADE_MS / 2
private const val IN_MS = Motion.FADE_MS
private const val RISE = 12
private const val LOGO_WAIT_MS = 300L

/**
 * A logo's request: [model]'s own where it is one (a page asking for its size, so what was fetched ahead is found in
 * memory), else its picture whole within [LOGO_REQUEST_W] by [LOGO_REQUEST_H].
 */
fun logoRequest(context: PlatformContext, model: Any): ImageRequest = model as? ImageRequest
    ?: ImageRequest.Builder(context).data(model).size(LOGO_REQUEST_W, LOGO_REQUEST_H).scale(Scale.FIT).build()

private const val LOGO_REQUEST_W = 880
private const val LOGO_REQUEST_H = 320

/**
 * The title: its logo whole within the column's width and the grid's two lines ([SpotGrid.logoH]; [COMPACT_LOGO_H] compact),
 * from the left, in the ink where its own colours would be lost on the ground ([LogoMake], [logoFilter]); its room kept while it comes; its name
 * where it has none, it fails or is a box, in a
 * title's type as large as the grid says (Type.hero), on two lines at most, one compact.
 */
@Composable
private fun SpotTitle(words: SpotWords, grid: SpotGrid, compact: Boolean, modifier: Modifier) {
    val model = words.logo?.takeIf { Tuning.on("pictures") }
    val maxH = if (compact) COMPACT_LOGO_H else grid.logoH
    if (model != null) {
        val context = LocalPlatformContext.current
        val request = remember(model) { logoRequest(context, model) }
        val painter = rememberAsyncImagePainter(request)
        val state by painter.state.collectAsState()
        val known = painter.intrinsicSize
        val here = state is AsyncImagePainter.State.Success
        val make = rememberLogoMake(model, here)
        val named = make?.stand(Brisa.look) == LogoStand.NAME
        if (here && !named && make != null && known.isSpecified && known.width > 0f && known.height > 0f) {
            val density = LocalDensity.current
            val fit = minOf(with(density) { grid.w.dp.toPx() } / known.width, with(density) { maxH.dp.toPx() } / known.height)
            val (w, h) = with(density) { (known.width * fit).toDp() to (known.height * fit).toDp() }
            Image(painter, contentDescription = words.name, contentScale = ContentScale.Fit, modifier = modifier.size(w, h),
                colorFilter = logoFilter(Brisa.look, make))
            return
        }
        if (state !is AsyncImagePainter.State.Error && !named) {
            Spacer(modifier.height(maxH.dp))
            return
        }
    }
    BasicText(words.name, modifier, style = Type.hero(words.name, compact, grid.title), maxLines = if (compact) 1 else 2,
        overflow = TextOverflow.Ellipsis)
}

/** The title's logo at most over Inicio's rows of posters. */
private const val COMPACT_LOGO_H = 100

/**
 * The facts on one line (Brisa's .facts), one space each side of their dots, the rating last with its star: those that fit
 * the column, a whole part dropped from their end where they would not (never the first; the rating last of all).
 */
@Composable
private fun FactsLine(parts: List<String>, rating: String?, modifier: Modifier) {
    val style = Type.facts
    val shown = parts + listOfNotNull(rating)
    Layout(content = {
        parts.forEach { BasicText(it, style = style, maxLines = 1, softWrap = false) }
        rating?.let { BasicText(buildAnnotatedString { appendRating(it) }, style = style, maxLines = 1, softWrap = false, inlineContent = RatingStar) }
        repeat((shown.size - 1).coerceAtLeast(0)) { BasicText(FACTS_DOT, style = style, maxLines = 1, softWrap = false) }
    }, modifier) { measurables, constraints ->
        val loose = Constraints(maxWidth = Constraints.Infinity)
        val items = measurables.take(shown.size).map { it.measure(loose) }
        val dots = measurables.drop(shown.size).map { it.measure(loose) }
        val dot = dots.firstOrNull()?.width ?: 0
        val kept = items.indices.toMutableList()
        fun width() = kept.sumOf { items[it].width } + dot * (kept.size - 1).coerceAtLeast(0)
        // The parts from the end first, the rating's last; never the first part
        val drop = (if (rating != null) parts.indices.drop(1).reversed() + parts.size else parts.indices.drop(1).reversed())
        for (index in drop) {
            if (width() <= constraints.maxWidth) break
            kept.remove(index)
        }
        val height = items.maxOfOrNull { it.height } ?: 0
        layout(minOf(width(), constraints.maxWidth), height) {
            var x = 0
            kept.forEachIndexed { at, index ->
                if (at > 0) {
                    dots[at - 1].place(x, 0)
                    x += dot
                }
                items[index].place(x, 0)
                x += items[index].width
            }
        }
    }
}

/** Between two facts: a dot with one space each side (the boards'). */
private const val FACTS_DOT = " · "

/** The tags on their line (Brisa's .tag, 10 apart): those that fit the column, the last that would not dropped whole. */
@Composable
private fun TagsLine(tags: List<String>, modifier: Modifier) {
    Layout(content = { tags.forEach { Tag(it) } }, modifier) { measurables, constraints ->
        val gap = TAGS_GAP.dp.roundToPx()
        val placeables = measurables.map { it.measure(Constraints()) }
        var width = 0
        var count = 0
        for (placeable in placeables) {
            val next = width + (if (count > 0) gap else 0) + placeable.width
            if (next > constraints.maxWidth) break
            width = next
            count++
        }
        layout(width, placeables.take(count).maxOfOrNull { it.height } ?: 0) {
            var x = 0
            placeables.take(count).forEach {
                it.place(x, 0)
                x += it.width + gap
            }
        }
    }
}

/** Between two tags in a head. */
private const val TAGS_GAP = 10
