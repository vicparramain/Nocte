package com.nocte.tv.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Scale
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.NocteApp
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.resumen.Resumen
import com.nocte.tv.resumen.Resumen.Summary
import com.nocte.tv.resumen.ResumenKeeper
import com.nocte.tv.resumen.Story
import com.nocte.tv.ui.look.CARD_BAR
import com.nocte.tv.ui.look.CARD_RADIUS
import com.nocte.tv.ui.look.CardShape
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.Counter
import com.nocte.tv.ui.look.HINT_H
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.KeyHint
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageEyebrow
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageLoading
import com.nocte.tv.ui.look.ScreenLayer
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.WallpaperGround
import com.nocte.tv.ui.look.appear
import com.nocte.tv.ui.look.coverable
import com.nocte.tv.ui.look.pillBar
import com.nocte.tv.ui.look.rememberPageShade
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.roundToInt

/** What the story's pages show of the titles: pure, from the summary. */
internal object ResumenCards {
    /** Tu top 5's titles: the period's most watched, five at most. */
    fun top(summary: Summary): List<Resumen.Ranked> = summary.titles.take(Story.TOP_PLACES)

    /**
     * The title a page is about, its artwork under the page, full screen, as on a title's own page: Tu serie, Tu película
     * and anime's most watched; the other pages stand on the night.
     */
    fun art(page: Story.Page, summary: Summary): UUID? = when (page.card) {
        Resumen.FAVOURITES -> if (page.film) summary.topFilm?.brief?.id else summary.topSeries?.brief?.id
        Resumen.ANIME -> summary.animeTitle
        else -> null
    }

    /** Every title the pages draw, read in one request as the screen opens: the top's posters and the pages' artwork. */
    fun ids(summary: Summary): List<UUID> =
        (top(summary).map { it.brief.id } + Story.pagesOf(summary).mapNotNull { art(it, summary) }).distinct()
}

// The story on the one anatomy (PageGrid, look.md 14), the whole screen (no rail nor clock over it: MainActivity's
// BarSlot): its bars between the gutters on the clock's line, the story's name under their start and the pause's sign
// under their end; each page in the band from the first line (PageGrid.TOP) to a gap over the keys' hint at the foot,
// its words from the gutter
private const val BARS_Y = PageGrid.CLOCK_TOP
private const val BARS_W = PageGrid.W - 2 * PageGrid.GUTTER
private const val BARS_GAP = PageGrid.LINE_GAP
private const val LABEL_Y = BARS_Y + CARD_BAR + Space.S16
private const val BAND_TOP = PageGrid.TOP
private const val BAND_BOTTOM = PageGrid.BOTTOM + HINT_H + PageGrid.CONTENT_GAP
/** A page's words at most: a plot's lines from the gutter (PageGrid.WORDS_END). */
private const val WORDS_W = PageGrid.WORDS_END - PageGrid.GUTTER

/**
 * The story's type, the kit's roles at a story's sizes: what a page is about (its hours, anime's share) in the kit's
 * figures ([Type.figures], Top 10's: 800, pressed together), taller than a poster's place; the close's figures side by
 * side and a page's word (the genre, the day) as large as their room lets them be, the genres after the first a size
 * down; its headline as large as a title's name stands ([Type.hero]); its line in a place's title's size
 * ([Type.placeTitle]); the names under its figures as a sheet's title ([Type.sheetTitle]); Gemini's line as a plot.
 * Nothing smaller but the eyebrows (PageEyebrow) and the keys' hint. Over a title's artwork the kit's text shades come
 * with them.
 */
private const val HUGE = 400
private const val HUGE_LONG = 300
private const val HUGE_TRACKING = -.05f
private const val CLOSE = 200
private const val WORD_SHORT = 168
private const val WORD = 136
private const val WORD_LONG = 104
private const val REST = 72
private const val TRACKING = -.03f

private fun hugeSize(text: String) = if (text.length <= 2) HUGE else HUGE_LONG
private fun huge(text: String, art: Boolean = false) = Type.figures(hugeSize(text), HUGE_TRACKING).over(art)
private fun word(text: String) = Type.figures(when {
    text.length <= 8 -> WORD_SHORT
    text.length <= 13 -> WORD
    else -> WORD_LONG
}, TRACKING)
private val CLOSE_FIGURE = Type.figures(CLOSE, TRACKING)
private val REST_WORD = Type.figures(REST, TRACKING).copy(color = Ink.high)
private val REST_SHARE = Type.figures(REST, TRACKING).copy(color = Ink.mid)
private fun headline(text: String, art: Boolean = false) = Type.hero(text).over(art)
private val LINE = Type.placeTitle.copy(color = Ink.high)
private val LINE_ART = Type.pageTitle
private val LABEL = Type.sheetTitle.copy(color = Ink.high)
private val LABEL_ART = LABEL.copy(shadow = Cinema.shadow)
private val LABEL_QUIET = Type.sheetTitle.copy(color = Ink.mid)
private val SPARK_ART = Type.plot.copy(shadow = Cinema.shadow)
private fun TextStyle.over(art: Boolean) = if (art) copy(shadow = Cinema.titleShadow) else this

/**
 * A line of figures' box drawn close round its digits: the type keeps room over its capitals for accents and under its
 * line for descenders, which figures have none of, so the story's 21 stood 130 px under its eyebrow (29 December 2026).
 * Most of it goes, at [DIGITS_TOP] and [DIGITS_BOTTOM] of the figures' size; the baseline stays where it was in the box,
 * so a row still lines its words up on it.
 */
private fun Modifier.digits(size: Int) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val top = (size * DIGITS_TOP).sp.roundToPx()
    val bottom = (size * DIGITS_BOTTOM).sp.roundToPx()
    layout(placeable.width, (placeable.height - top - bottom).coerceAtLeast(0)) { placeable.place(0, -top) }
}
private const val DIGITS_TOP = .2f
private const val DIGITS_BOTTOM = .15f

/** The close's figures side by side, this far apart. */
private const val FIGURES_GAP = 2 * Space.S48
/** Tu top 5's cards as Inicio's Top 10 lays them: the posters a row's gap apart, their frames' pads within it. */
private val RANK_GAP = CardShape.POSTER.gap - 2 * Cinema.PAD
/** A title's logo at most on its page: larger than on its own page (Ficha's 800 by 150), the page's one headline. */
private const val LOGO_W = 880
private const val LOGO_H = 200
/** Tus días' week across the band, its bars as tall as the band allows under the day and over the days' names. */
private const val DAY_BAR_H = 200
private const val DAY_GAP = Space.S32
/** A day without a minute still shows where it is: a sliver of its bar. */
private const val DAY_LEAST = Space.S8

/**
 * How a page settles in (Motion's): its figures count up from nothing ([COUNT_MS]), its week's bars rise one after the
 * other ([RISE_MS], [RISE_STEP_MS] apart); with Menos animaciones all whole at once.
 */
private const val COUNT_MS = 900
private const val RISE_MS = 600
private const val RISE_STEP_MS = 50

/**
 * Tu top 5's countdown, where its row runs past the screen (Story.ROW_FITS): it starts at its last places, its end at the
 * right gutter, and [COUNTDOWN_AT] into the page glides over [COUNTDOWN_GLIDE] to its first at the gutter, as the story's
 * own time runs (still while it waits, again from the start as the page comes again); with Menos animaciones a cut.
 */
private const val COUNTDOWN_AT = 2_400L
private const val COUNTDOWN_GLIDE = 1_400L

/**
 * How the pages change, by position and opacity alone (Motion's glide): the one leaving fades over [OUT_MS] as it slides
 * [OUT_SLIDE] back, the next comes from [IN_SLIDE] on the side it was stepped to, fading in from [IN_FROM_MS] to
 * [SWAP_MS]. The first page fades in where it stands; with Menos animaciones they fade where they stand.
 */
private const val SWAP_MS = Motion.GLIDE_MS
private const val OUT_MS = 120f
private const val IN_FROM_MS = 60f
private const val OUT_SLIDE = 24f
private const val IN_SLIDE = 48f
/** A frame the TV took longer over moves the story on by this much at most. */
private const val LONGEST_FRAME_MS = 100L

@Composable
private fun duration(minutes: Int): String = when {
    minutes < 60 -> stringResource(R.string.resumen_minutes, minutes)
    minutes % 60 == 0 -> stringResource(R.string.resumen_hours, minutes / 60)
    else -> stringResource(R.string.resumen_hours_minutes, minutes / 60, minutes % 60)
}

/**
 * Tu resumen (Kodyfin's Wrapped; the household, 29 December 2026: «queda rarísimo, como incompleto… muy poco premium»):
 * the summary of [key] told as a story, full screen, a page at a time, each one idea filling the screen in Nocte's type
 * (one number or headline, one line under it, the rest large: posters, words, a week), on the night or over the artwork
 * of the title it is about. It moves on by itself ([Story]: 6.5 s a page, more with more to read), its bars along the top
 * filling; any key pauses it ("En pausa" top right), OK pauses and plays on, Right and Left step a page and play on from
 * there, Back leaves. It stops on its last page.
 */
@Composable
fun TuResumenScreen(key: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var summary by remember { mutableStateOf<Summary?>(null) }
    var titles by remember { mutableStateOf<Map<UUID, Title>>(emptyMap()) }
    LaunchedEffect(key) {
        val found = withContext(Dispatchers.IO) { ResumenKeeper.summary(context, key) }
        if (found == null) {
            onBack()
            return@LaunchedEffect
        }
        summary = found
        Out.i("resumen: opened, ${Story.pagesOf(found).size} pages")
        titles = withContext(Dispatchers.IO) {
            try {
                NocteApp.of(context).server()?.titles(ResumenCards.ids(found)).orEmpty().associateBy { it.id }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Out.w("resumen: titles not read (${e.javaClass.simpleName})")
                emptyMap()
            }
        }
    }
    TuResumenContent(summary, titles, onBack)
}

/** The story's state as the screen reads it: the page and whether it waits for each recomposition, the bars every frame. */
@Stable
private class StoryState(times: List<Long>) {
    var story by mutableStateOf(Story(times))
    val card by derivedStateOf { story.card }
    val paused by derivedStateOf { story.paused && !story.ended }
    val ended by derivedStateOf { story.ended }
    val running by derivedStateOf { story.running }
}

/**
 * The story of [summary] once it has come (null: the night and the loading mark, which already takes Back), with
 * [titles]' pictures: what [TuResumenScreen] draws, and the PC's shots with an invented month.
 */
@Composable
internal fun TuResumenContent(summary: Summary?, titles: Map<UUID, Title>, onBack: () -> Unit) {
    val context = LocalContext.current
    val covered = LocalCovered.current
    val look = LocalLook.current
    val focus = remember { FocusRequester() }
    val current = summary
    val pages = remember(current) { current?.let(Story::pagesOf).orEmpty() }
    val state = remember(current) { current?.let { StoryState(Story.timesOf(it)) } }
    // The story's clock: the frames' own, so it rests whenever Nocte is not in front (another app, the assistant over
    // it, the TV asleep), while a layer covers it, while it waits and once it has ended
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val awake = !covered && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val running = state?.running == true
    LaunchedEffect(state, running, awake) {
        if (state == null || !running || !awake) return@LaunchedEffect
        var last = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            state.story = state.story.tick((now - last).coerceIn(0L, LONGEST_FRAME_MS))
            last = now
        }
    }
    LaunchedEffect(covered, pages) {
        if (covered || pages.isEmpty()) return@LaunchedEffect
        awaitFrame()
        runCatching { focus.requestFocus() }
    }
    val pausedShown by animateFloatAsState(if (state?.paused == true) 1f else 0f, Motion.fade(), label = "paused")
    // The title the page on show is about, its artwork under it
    val art = state?.let { pages.getOrNull(it.card) }?.let { page -> current?.let { ResumenCards.art(page, it) } }?.let { titles[it] }

    Page(Modifier
        .drawWithContent { if (!covered) drawContent() }
        .background(look.ground)
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            // One step a press: OK held must not pause and play on every repeat, nor Right run through the pages
            val first = event.nativeKeyEvent.repeatCount == 0
            val story = state?.story
            val next: Story? = when (event.key) {
                Key.Back, Key.Escape -> {
                    if (first) onBack()
                    return@onPreviewKeyEvent true
                }
                Key.DirectionRight, Key.MediaNext, Key.MediaFastForward -> story?.next()
                Key.DirectionLeft, Key.MediaPrevious, Key.MediaRewind -> story?.previous()
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.MediaPlayPause, Key.Spacebar -> story?.toggle()
                Key.MediaPlay -> story?.play()
                Key.MediaPause, Key.DirectionUp, Key.DirectionDown, Key.Menu -> story?.pause()
                else -> return@onPreviewKeyEvent false
            }
            if (first && state != null && next != null) state.story = next
            true
        }
        .focusRequester(focus)
        .focusable(), canvas = { StoryCanvas(art) }, shade = false) {
        // Until the summary is read: the kit's loader where the story comes
        PageLoading(current == null)
        if (current == null || state == null || pages.isEmpty()) return@Page
        val hint = stringResource(when {
            state.ended -> R.string.resumen_keys_end
            state.paused -> R.string.resumen_keys_paused
            else -> R.string.resumen_keys
        })
        // The story's frame (its bars, its name, the keys) comes in with its first page, after the page has shown
        Box(Modifier.fillMaxSize().appear()) {
            Bars(state, pages.size)
            // Its name under the bars' start, «Tu resumen de noviembre», and while it waits the pause's quiet sign under
            // their end (any key leaves the story there)
            Row(Modifier.offset(PageGrid.GUTTER.dp, LABEL_Y.dp).width(BARS_W.dp), verticalAlignment = Alignment.CenterVertically) {
                PageEyebrow(remember(current) { ResumenKeeper.title(context, current) }, Modifier.weight(1f))
                Counter(stringResource(R.string.resumen_paused), Modifier.graphicsLayer {
                    alpha = pausedShown
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }, icon = Icons.pause)
            }
            // What the keys do now, at the page's foot: the kit's pill, its glass a tint (the page's frost is the screen
            // under the story, not its light)
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = PageGrid.BOTTOM.dp)) {
                CompositionLocalProvider(LocalFrost provides null) {
                    FadeSwap(hint) { KeyHint(it) }
                }
            }
        }
        CardSwap(state.card) { index ->
            StoryPage(pages[index], current, titles) {
                // Where Tu top 5's countdown stands: its own page's time, whole once the story has gone past it
                val story = state.story
                when {
                    story.card == index -> countdown(story.elapsed)
                    story.card > index -> 1f
                    else -> 0f
                }
            }
        }
    }
}

/**
 * Under the story: the theme's wallpaper, the canvas of the screens about no title ([WallpaperGround]: Ajustes', the
 * wizard's, Buscar's), and over it the artwork of the title the page on show is about ([title]), full screen under the
 * page's shade, as on a title's own page; each picture fading over the last as the pages change, and away again onto the
 * wallpaper (HeroBackdrop). No glass takes its colour from it.
 */
@Composable
private fun StoryCanvas(title: Title?) {
    val look = LocalLook.current
    WallpaperGround()
    CompositionLocalProvider(LocalFrost provides null) {
        HeroBackdrop(title?.backdrop, standIn = title?.art)
    }
    val shade = rememberPageShade(look)
    val shown by animateFloatAsState(if (title != null) 1f else 0f, Motion.fade(Motion.ART_MS), label = "shade")
    if (shade != null && shown > 0f) ScreenLayer(shade.shade) { shown }
}

/**
 * The pages' places along the top, one a page, the kit's pills ([pillBar], as every bar): those passed whole in white,
 * the one on show filling over its time.
 */
@Composable
private fun Bars(state: StoryState, count: Int) {
    val track = Ink.track
    Spacer(Modifier
        .offset(PageGrid.GUTTER.dp, BARS_Y.dp)
        .size(BARS_W.dp, CARD_BAR.dp)
        // Its own layer: the fill redraws it every frame, and nothing else
        .graphicsLayer()
        .drawBehind {
            val gap = BARS_GAP.dp.toPx()
            val width = (size.width - gap * (count - 1)) / count
            for (index in 0 until count) {
                pillBar(state.story.fill(index), track, Ink.full, topLeft = Offset(index * (width + gap), 0f),
                    size = Size(width, size.height))
            }
        })
}

/** The page leaving where a change under way had it: its opacity and how far it had come. */
private class Leaving(val card: Int, val alpha: Float, val shift: Float)

/** A change of page: the one coming ([shown], from [side]: 1 the right, -1 the left, 0 where it stands) and the one leaving. */
private class Swap(val shown: Int, val side: Int, val leaving: Leaving?)

private fun inAlpha(side: Int, t: Float) = if (side == 0) (t / SWAP_MS).coerceIn(0f, 1f)
    else Motion.Glide.transform(((t - IN_FROM_MS) / (SWAP_MS - IN_FROM_MS)).coerceIn(0f, 1f))

private fun inShift(side: Int, t: Float) = side * IN_SLIDE * Motion.moves * (1f - Motion.Glide.transform((t / SWAP_MS).coerceIn(0f, 1f)))

/**
 * The page on show, and the one it takes over from while they change ([SWAP_MS]): each keyed by its index, so the page
 * leaving keeps its pictures, and each with its opacity applied to its own draws (ModulateAlpha: no offscreen layer).
 * The change and its time are set together, with no suspension between, and each page's layer works out its part from
 * them alone: a frame drawn before the composition catches up (a change just begun, or just ended, the page leaving
 * still composed) draws what the change says, never the last page whole again (a PC strip's frame did, 9 December).
 */
@Composable
private fun CardSwap(card: Int, content: @Composable (Int) -> Unit) {
    var swap by remember { mutableStateOf(Swap(card, 0, null)) }
    // How far the change has come, in ms
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(card) {
        val was = swap
        if (card != was.shown) {
            // A change under way hands its page over where it is
            swap = Swap(card, if (card > was.shown) 1 else -1, Leaving(was.shown, inAlpha(was.side, time), inShift(was.side, time)))
            time = 0f
        }
        var last = withFrameMillis { it }
        while (time < SWAP_MS) {
            val now = withFrameMillis { it }
            time = (time + (now - last)).coerceAtMost(SWAP_MS.toFloat())
            last = now
        }
        swap = Swap(swap.shown, swap.side, null)
    }
    val composed = swap
    for (index in listOfNotNull(composed.leaving?.card, composed.shown)) {
        key(index) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                val now = swap
                val t = time
                val gone = now.leaving
                when {
                    index == now.shown -> {
                        alpha = inAlpha(now.side, t)
                        translationX = inShift(now.side, t).dp.toPx()
                    }
                    gone != null && gone.card == index -> {
                        val out = (t / OUT_MS).coerceIn(0f, 1f)
                        alpha = gone.alpha * (1f - out)
                        translationX = (gone.shift - now.side * OUT_SLIDE * Motion.moves * Motion.Glide.transform(out)).dp.toPx()
                    }
                    else -> alpha = 0f
                }
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }) { content(index) }
        }
    }
}

/** Where Tu top 5's countdown stands [elapsed] ms into its page: 0 at its last places, 1 at its first. */
private fun countdown(elapsed: Long): Float = if (Motion.less) {
    if (elapsed >= COUNTDOWN_AT + COUNTDOWN_GLIDE / 2) 1f else 0f
} else {
    Motion.Glide.transform(((elapsed - COUNTDOWN_AT).toFloat() / COUNTDOWN_GLIDE).coerceIn(0f, 1f))
}

@Composable
private fun StoryPage(page: Story.Page, s: Summary, titles: Map<UUID, Title>, countdown: () -> Float) {
    when (page.card) {
        Resumen.HOURS -> HoursPage(s, page)
        Resumen.TOP -> TopPage(s, titles, countdown)
        Resumen.FAVOURITES -> if (page.film) FilmPage(s, page, titles) else SeriesPage(s, page, titles)
        Resumen.GENRES_CARD -> GenresPage(s, page)
        Resumen.DAYS -> DaysPage(s, page)
        Resumen.ANIME -> AnimePage(s, page, titles)
        else -> ClosingPage(s, page)
    }
}

/** A page on the night: its words from the gutter, the whole of it in the band's middle. */
@Composable
private fun NightPage(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().padding(start = PageGrid.GUTTER.dp, top = BAND_TOP.dp, bottom = BAND_BOTTOM.dp),
        contentAlignment = Alignment.CenterStart) {
        Column(content = content)
    }
}

/** A page over its title's artwork: its words from the gutter at the band's foot, where Inicio's spotlight has them. */
@Composable
private fun ArtPage(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().padding(start = PageGrid.GUTTER.dp, top = BAND_TOP.dp, bottom = BAND_BOTTOM.dp),
        contentAlignment = Alignment.BottomStart) {
        Column(content = content)
    }
}

@Composable
private fun Gap(height: Int) = Spacer(Modifier.height(height.dp))

/** A page's eyebrow, the kit's, and the gap under it to the page's headline (a page head's, PageGrid.FIRST_GAP). */
@Composable
private fun Eyebrow(text: String) {
    PageEyebrow(text)
    Gap(PageGrid.FIRST_GAP)
}

/** Gemini's line for a page, the spark before it, when one passed its checks; the page keeps its own words without. */
@Composable
private fun Spark(text: String?, art: Boolean = false) {
    if (text.isNullOrEmpty()) return
    val words = remember(text) {
        buildAnnotatedString {
            appendInlineContent(SPARK, "*")
            append(" ")
            append(text)
        }
    }
    Gap(Space.S40)
    BasicText(words, Modifier.widthIn(max = WORDS_W.dp), style = if (art) SPARK_ART else Type.plot, maxLines = 2,
        overflow = TextOverflow.Ellipsis, inlineContent = SPARK_INLINE)
}

private const val SPARK = "spark"
private val SPARK_INLINE = mapOf(SPARK to InlineTextContent(
    Placeholder(Type.plot.fontSize, Type.plot.fontSize, PlaceholderVerticalAlign.TextCenter)) {
    Icon(Icons.spark, Ink.high, size = 26.dp)
})

/**
 * [value] counting up as its page settles in ([COUNT_MS], Motion's decelerate), whole at once with Menos animaciones; in
 * the room its last figure takes, so nothing beside it moves while it counts.
 */
@Composable
private fun Counted(value: Int, style: TextStyle, modifier: Modifier = Modifier, text: (Int) -> String = { "$it" }) {
    val less = Motion.less
    val count = remember { Animatable(if (less) value.toFloat() else 0f) }
    LaunchedEffect(value, less) {
        if (less) count.snapTo(value.toFloat()) else count.animateTo(value.toFloat(), tween(COUNT_MS, easing = Motion.Decelerate))
    }
    Box(modifier) {
        BasicText(text(value), Modifier.graphicsLayer { alpha = 0f }, style = style, maxLines = 1)
        BasicText(text(count.value.roundToInt()), style = style, maxLines = 1)
    }
}

/** How far a page's parts have risen as it settles in: 0 to 1 over [ms] from [delayMs]; whole with Menos animaciones. */
@Composable
private fun rememberRise(ms: Int, delayMs: Int = 0): Animatable<Float, AnimationVector1D> {
    val less = Motion.less
    val rise = remember { Animatable(if (less) 1f else 0f) }
    LaunchedEffect(less) {
        if (less) rise.snapTo(1f) else rise.animateTo(1f, tween(ms, delayMillis = delayMs, easing = Motion.Decelerate))
    }
    return rise
}

/**
 * A title's official logo where it has one, as on its own page (Jellyfin's Logo image: CLAUDE.md), standing on the line
 * under it; its name as large as a title's name stands where it has none or the logo would not load.
 */
@Composable
private fun StoryTitle(title: Title?, name: String) {
    val logo = title?.logo
    var failed by remember(logo) { mutableStateOf(false) }
    if (logo != null && !failed) {
        val context = LocalPlatformContext.current
        val request = remember(logo) {
            ImageRequest.Builder(context).data(storyLogo(logo)).size(LOGO_W, LOGO_H).scale(Scale.FIT).build()
        }
        AsyncImage(model = request, contentDescription = name, contentScale = ContentScale.Fit, alignment = Alignment.BottomStart,
            colorFilter = logoFilter(LocalLook.current), onError = { failed = true },
            modifier = Modifier.width(LOGO_W.dp).height(LOGO_H.dp))
    } else {
        BasicText(name, Modifier.widthIn(max = WORDS_W.dp), style = headline(name, art = true), maxLines = 2,
            overflow = TextOverflow.Ellipsis)
    }
}

/**
 * A title's logo as its page draws it: Jellyfin's at the page's own size (the titles' listing asks for a smaller one,
 * which drawn this large would blur), as Inicio's spotlight asks for its own (InicioSpot's spotLogo).
 */
private fun storyLogo(url: String): String =
    url.replace(MAX_WIDTH, "maxWidth=$LOGO_W").replace(MAX_HEIGHT, "maxHeight=$LOGO_H")

private val MAX_WIDTH = Regex("maxWidth=\\d+")
private val MAX_HEIGHT = Regex("maxHeight=\\d+")

/** Tu tiempo: the period's hours, as large as the page allows, the days they took under them. */
@Composable
private fun HoursPage(s: Summary, page: Story.Page) = NightPage {
    Eyebrow(stringResource(R.string.resumen_time))
    val unit = pluralStringResource(R.plurals.resumen_hours_unit, s.hours)
    Row {
        Counted(s.hours, huge("${s.hours}"), Modifier.alignByBaseline().digits(hugeSize("${s.hours}")))
        Spacer(Modifier.width(Space.S24.dp))
        BasicText(unit, Modifier.alignByBaseline(), style = headline(unit), maxLines = 1)
    }
    Gap(Space.S24)
    BasicText(stringResource(R.string.resumen_days_of, s.activeDays, s.periodDays), style = LINE, maxLines = 1)
    Spark(s.texts[Resumen.HOURS].takeIf { page.line })
}

/**
 * Tu top 5: the period's most watched as Inicio's Top 10 shows its places (RankedShelfCard: the place in large figures of
 * glass, the poster over their right side), the time each took under its poster; a countdown where they run past the
 * screen ([countdown]: its last places first, gliding to its first). The row takes no focus: the story keeps it.
 */
@Composable
private fun TopPage(s: Summary, titles: Map<UUID, Title>, countdown: () -> Float) = NightPage {
    val ranked = ResumenCards.top(s)
    Eyebrow(stringResource(R.string.resumen_top_n, ranked.size))
    val head = stringResource(R.string.resumen_top_sub)
    BasicText(head, style = headline(head), maxLines = 1)
    Gap(Space.S40)
    var width by remember { mutableIntStateOf(0) }
    Row(Modifier
        .offset(x = -Cinema.PAD.dp)
        .wrapContentWidth(Alignment.Start, unbounded = true)
        .onSizeChanged { width = it.width }
        .graphicsLayer {
            // From its end at the right gutter to its start at the left one
            val start = (PageGrid.GUTTER - Cinema.PAD).dp.toPx()
            val end = (PageGrid.W - PageGrid.GUTTER).dp.toPx()
            translationX = minOf(0f, end - start - width) * (1f - countdown())
        }
        .coverable(true), horizontalArrangement = Arrangement.spacedBy(RANK_GAP.dp)) {
        ranked.forEachIndexed { index, it ->
            Column(horizontalAlignment = Alignment.End) {
                RankedShelfCard(index + 1, titles[it.brief.id] ?: standIn(it.brief), Modifier, onLongClick = null,
                    onFocused = {}) {}
                Gap(Space.S16)
                BasicText(duration(it.minutes), Modifier.padding(end = Cinema.PAD.dp).width(CardShape.POSTER.w.dp), style = LABEL,
                    maxLines = 1)
            }
        }
    }
}

/** A title the server did not send (gone since, or the server away): its card with its name, Nocte's own cover. */
private fun standIn(brief: Resumen.Brief) =
    Title(id = brief.id, kind = if (brief.series) Kind.SERIES else Kind.MOVIE, name = brief.name, year = brief.year)

/** Tu serie del mes: over its artwork, its logo, its episodes and its time, as its own page's head stands. */
@Composable
private fun SeriesPage(s: Summary, page: Story.Page, titles: Map<UUID, Title>) {
    val series = s.topSeries ?: return
    val year = s.kind == Resumen.PeriodKind.YEAR
    ArtPage {
        Eyebrow(stringResource(if (year) R.string.resumen_series_year else R.string.resumen_series_month))
        StoryTitle(titles[series.brief.id], series.brief.name)
        Gap(Space.S24)
        BasicText(pluralStringResource(R.plurals.resumen_episodes_count, series.episodes, series.episodes) + " · " +
            duration(series.minutes), style = LINE_ART, maxLines = 1)
        Spark(s.texts[Resumen.FAVOURITES].takeIf { page.line }, art = true)
    }
}

/** Tu película del mes: over its artwork, its logo and why (seen again, loved, liked; else its time). */
@Composable
private fun FilmPage(s: Summary, page: Story.Page, titles: Map<UUID, Title>) {
    val film = s.topFilm ?: return
    val year = s.kind == Resumen.PeriodKind.YEAR
    val minutes = s.titles.firstOrNull { it.brief.id == film.brief.id }?.minutes ?: 0
    val why = when (film.why) {
        "again" -> stringResource(R.string.resumen_film_again, film.plays)
        "loved" -> stringResource(R.string.resumen_film_loved)
        "liked" -> stringResource(R.string.resumen_film_liked)
        else -> if (minutes > 0) duration(minutes) else null
    }
    ArtPage {
        Eyebrow(stringResource(if (year) R.string.resumen_film_year else R.string.resumen_film_month))
        StoryTitle(titles[film.brief.id], film.brief.name)
        if (why != null) {
            Gap(Space.S24)
            BasicText(why, style = LINE_ART, maxLines = 1)
        }
        Spark(s.texts[Resumen.FAVOURITES].takeIf { page.line }, art = true)
    }
}

/**
 * Tus géneros, as words: the first as the page's word, its share of the hours under it, and the others after it a size
 * down, one a line, each with its share beside it in a quieter tone, counting up as the page settles in.
 */
@Composable
private fun GenresPage(s: Summary, page: Story.Page) = NightPage {
    val first = s.genres.first()
    // «18 %», as each share counts up
    val share = stringResource(R.string.resumen_share)
    Eyebrow(stringResource(R.string.resumen_genres))
    BasicText(first.name, Modifier.widthIn(max = BARS_W.dp), style = word(first.name), maxLines = 1,
        overflow = TextOverflow.Ellipsis)
    Gap(Space.S16)
    BasicText(stringResource(R.string.resumen_share_hours, first.share), style = LINE, maxLines = 1)
    Gap(Space.S48)
    s.genres.drop(1).forEach { genre ->
        Row(Modifier.widthIn(max = BARS_W.dp)) {
            BasicText(genre.name, Modifier.alignByBaseline().weight(1f, fill = false), style = REST_WORD, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(Space.S24.dp))
            Counted(genre.share, REST_SHARE, Modifier.alignByBaseline()) { share.format(it) }
        }
    }
    Spark(s.texts[Resumen.GENRES_CARD].takeIf { page.line })
}

/**
 * Tus días: the weekday watched most as the page's word, its share of the hours, the week across the band under it (that
 * day's bar in white, the others quiet, rising as the page settles in) and the longest streak.
 */
@Composable
private fun DaysPage(s: Summary, page: Story.Page) = NightPage {
    val names = LocalContext.current.resources.getStringArray(R.array.weekdays).map { day -> day.replaceFirstChar { it.uppercase() } }
    val day = names[s.weekday]
    Eyebrow(stringResource(R.string.resumen_days))
    BasicText(day, style = word(day), maxLines = 1)
    Gap(Space.S16)
    BasicText(stringResource(R.string.resumen_day_is) + " · " + stringResource(R.string.resumen_share_hours, s.weekdayShare),
        style = LINE, maxLines = 1)
    Gap(Space.S48)
    Week(s, names)
    if (s.streak >= 2) {
        Gap(Space.S32)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.flame, Ink.high, size = 34.dp)
            Spacer(Modifier.width(Space.S12.dp))
            BasicText(pluralStringResource(R.plurals.resumen_streak_line, s.streak, s.streak), style = LABEL, maxLines = 1)
        }
    }
    Spark(s.texts[Resumen.DAYS].takeIf { page.line })
}

/** The week across the band, Monday first: each day's minutes as a bar, its name under it; the day watched most in white. */
@Composable
private fun Week(s: Summary, names: List<String>) {
    val most = (s.days.maxOrNull() ?: 0).coerceAtLeast(1)
    Row(Modifier.width(BARS_W.dp), horizontalArrangement = Arrangement.spacedBy(DAY_GAP.dp)) {
        s.days.forEachIndexed { index, minutes ->
            val top = index == s.weekday
            val rise = rememberRise(RISE_MS, index * RISE_STEP_MS)
            Column(Modifier.weight(1f)) {
                Canvas(Modifier.fillMaxWidth().height(DAY_BAR_H.dp)) {
                    val least = DAY_LEAST.dp.toPx()
                    val height = maxOf(least, size.height * minutes / most) * rise.value
                    if (height > 0f) {
                        drawRoundRect(if (top) Ink.full else Ink.track, topLeft = Offset(0f, size.height - height),
                            size = Size(size.width, height), cornerRadius = CornerRadius(minOf(CARD_RADIUS.dp.toPx(), height / 2)))
                    }
                }
                Gap(Space.S16)
                BasicText(names[index], style = if (top) Type.sheetTitle else LABEL_QUIET, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Anime: over the artwork of the anime watched most, its share of the hours, as large as the page allows, and its title. */
@Composable
private fun AnimePage(s: Summary, page: Story.Page, titles: Map<UUID, Title>) {
    val share = stringResource(R.string.resumen_share)
    val ranked = s.animeTitle?.let { id -> s.titles.firstOrNull { it.brief.id == id } }
    ArtPage {
        Eyebrow(stringResource(R.string.resumen_anime))
        val whole = share.format(s.animeShare)
        Counted(s.animeShare, huge(whole, art = true), Modifier.digits(hugeSize(whole))) { share.format(it) }
        Gap(Space.S16)
        BasicText(stringResource(R.string.resumen_anime_share), style = LINE_ART, maxLines = 1)
        if (ranked != null) {
            Gap(Space.S16)
            BasicText("${(titles[ranked.brief.id]?.name ?: ranked.brief.name)} · ${duration(ranked.minutes)}",
                Modifier.widthIn(max = WORDS_W.dp), style = LABEL_ART, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spark(s.texts[Resumen.ANIME].takeIf { page.line }, art = true)
    }
}

/** Y hasta aquí: the period in a sentence, its hours, films, episodes and streak side by side, and the next period's. */
@Composable
private fun ClosingPage(s: Summary, page: Story.Page) = NightPage {
    val context = LocalContext.current
    val year = s.kind == Resumen.PeriodKind.YEAR
    val period = if (year) "${s.start.year}" else ResumenKeeper.monthName(context, s.start.monthValue)
    val next = if (year) "${s.start.year + 1}" else ResumenKeeper.monthName(context, s.end.monthValue)
    Eyebrow(stringResource(R.string.resumen_closing))
    val closing = stringResource(R.string.resumen_closing_line, period)
    BasicText(closing, Modifier.widthIn(max = WORDS_W.dp), style = headline(closing), maxLines = 2, overflow = TextOverflow.Ellipsis)
    Gap(Space.S48)
    Row(horizontalArrangement = Arrangement.spacedBy(FIGURES_GAP.dp)) {
        ClosingFigure(s.hours, pluralStringResource(R.plurals.resumen_hours_unit, s.hours))
        if (s.films > 0) ClosingFigure(s.films, pluralStringResource(R.plurals.resumen_films_label, s.films))
        if (s.episodes > 0) ClosingFigure(s.episodes, pluralStringResource(R.plurals.resumen_episodes_label, s.episodes))
        if (s.streak >= 2) ClosingFigure(s.streak, pluralStringResource(R.plurals.resumen_streak_label, s.streak))
    }
    Spark(s.texts[Resumen.CLOSING].takeIf { page.line })
    Gap(Space.S48)
    BasicText(stringResource(R.string.resumen_see_you, next), style = LINE, maxLines = 1)
}

@Composable
private fun ClosingFigure(value: Int, label: String) {
    Column {
        Counted(value, CLOSE_FIGURE, Modifier.digits(CLOSE))
        Gap(Space.S16)
        BasicText(label, style = LABEL, maxLines = 1)
    }
}
