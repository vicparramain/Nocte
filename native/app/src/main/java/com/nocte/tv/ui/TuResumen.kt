package com.nocte.tv.ui

import com.nocte.tv.ui.look.pageFade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Stable
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.NocteApp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.resumen.Resumen
import com.nocte.tv.resumen.Resumen.Summary
import com.nocte.tv.resumen.ResumenKeeper
import com.nocte.tv.resumen.Story
import com.nocte.tv.ui.look.appear
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.coverable
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.SEPARATOR
import com.nocte.tv.ui.look.StoryCaption
import com.nocte.tv.ui.look.StoryFigure
import com.nocte.tv.ui.look.StoryFigureRow
import com.nocte.tv.ui.look.StoryGrid
import com.nocte.tv.ui.look.StoryGround
import com.nocte.tv.ui.look.StoryHeadline
import com.nocte.tv.ui.look.StoryInk
import com.nocte.tv.ui.look.StoryKeys
import com.nocte.tv.ui.look.StoryLine
import com.nocte.tv.ui.look.StoryName
import com.nocte.tv.ui.look.StoryNote
import com.nocte.tv.ui.look.StoryPage
import com.nocte.tv.ui.look.StoryPaused
import com.nocte.tv.ui.look.StoryPills
import com.nocte.tv.ui.look.StoryPoster
import com.nocte.tv.ui.look.StoryShares
import com.nocte.tv.ui.look.StoryTitle
import com.nocte.tv.ui.look.StoryWait
import com.nocte.tv.ui.look.StoryWeek
import com.nocte.tv.ui.look.StoryWindow
import java.util.UUID
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the story's pages show of the titles: pure, from the summary. */
internal object ResumenCards {
    /** Tu top 5's titles: the period's most watched, five at most. */
    fun top(summary: Summary): List<Resumen.Ranked> = summary.titles.take(Story.TOP_PLACES)

    /**
     * The title a page is about, its artwork in the page's window: Tu serie, Tu película and anime's most watched; the other
     * pages show posters, a week or nothing but their words.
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

/**
 * Tu top 5's countdown: its places come one after the other from the last to the first, [COUNTDOWN_FROM_MS] into the page and
 * [COUNTDOWN_STEP_MS] apart, each fading in as it rises [PageGrid.RISE] into its place; all there at once with Menos
 * animaciones.
 */
private const val COUNTDOWN_FROM_MS = 500
private const val COUNTDOWN_STEP_MS = 420
/** The posters beside the period's hours. */
private const val HOURS_POSTERS = 3
/** A run of days worth telling: two at least. */
private const val STREAK_LEAST = 2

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
 * Tu resumen (Kodyfin's Wrapped): the summary of [key] told as a story, full screen, a page at a time, each one idea on the
 * story's own night (Brisa's board 27, ui/look/StoryParts.kt): its great figure and what it counts, and beside it the posters,
 * the title's artwork in its window, the week or the genres. It moves on by itself ([Story]: 6.5 s a page, more with more to
 * read), its pills along the top filling; any key pauses it («En pausa» at the top right), OK pauses and plays on, Right and
 * Left step a page and play on from there, Back leaves. It stops on its last page.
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
 * The story of [summary] once it has come (null: its night and the kit's wait, which already takes Back), with [titles]'
 * pictures: what [TuResumenScreen] draws, and the PC's shots with an invented month.
 */
@Composable
internal fun TuResumenContent(summary: Summary?, titles: Map<UUID, Title>, onBack: () -> Unit) {
    val covered = LocalCovered.current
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
    val pausedShown = animateFloatAsState(if (state?.paused == true) 1f else 0f, Motion.fade(), label = "paused")

    Page(Modifier
        .drawWithContent { if (!covered) drawContent() }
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
        .focusable(), canvas = { StoryGround() }, shade = false) {
        // Until the summary is read: the kit's wait where the words come
        StoryWait(current == null)
        if (current == null || state == null || pages.isEmpty()) return@Page
        CardSwap(state.card) { index -> StoryCard(pages[index], current, titles) }
        // The story's frame (its pills, its pause, the keys) comes in with its first page, after the page has shown
        Box(Modifier.fillMaxSize().appear()) {
            StoryPills(pages.size) { state.story.fill(it) }
            StoryPaused(stringResource(R.string.resumen_paused)) { pausedShown.value }
            StoryKeys(stringResource(when {
                state.ended -> R.string.resumen_keys_end
                state.paused -> R.string.resumen_keys_paused
                else -> R.string.resumen_keys
            }))
        }
    }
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

@Composable
private fun StoryCard(page: Story.Page, s: Summary, titles: Map<UUID, Title>) {
    when (page.card) {
        Resumen.HOURS -> HoursPage(s, page, titles)
        Resumen.TOP -> TopPage(s, titles)
        Resumen.FAVOURITES -> if (page.film) FilmPage(s, page, titles) else SeriesPage(s, page, titles)
        Resumen.GENRES_CARD -> GenresPage(s, page)
        Resumen.DAYS -> DaysPage(s, page)
        Resumen.ANIME -> AnimePage(s, page, titles)
        else -> ClosingPage(s, page)
    }
}

/** The period a summary tells, as an eyebrow says it: «noviembre», «2026». */
@Composable
private fun period(s: Summary): String =
    if (s.kind == Resumen.PeriodKind.YEAR) "${s.start.year}" else ResumenKeeper.monthName(LocalContext.current, s.start.monthValue)

/** A page's eyebrow: what it tells, and of when («Tu top 5 · noviembre»). */
@Composable
private fun eyebrow(name: String, s: Summary): String = name + SEPARATOR + period(s)

/** Gemini's line for a page, its spark before it, where one passed its checks; the page keeps its own words without. */
@Composable
private fun Spark(s: Summary, page: Story.Page) {
    val text = s.texts[page.card].takeIf { page.line }
    if (!text.isNullOrEmpty()) StoryNote(Icons.spark, text)
}

/** A share of a hundred as the pages write it: «38 %». */
@Composable
private fun shares(): (Int) -> String {
    val share = stringResource(R.string.resumen_share)
    return remember(share) { { share.format(it) } }
}

/** A title the server did not send (gone since, or the server away): its card with its name, Nocte's own cover. */
private fun standIn(brief: Resumen.Brief) =
    Title(id = brief.id, kind = if (brief.series) Kind.SERIES else Kind.MOVIE, name = brief.name, year = brief.year)

/** A title's poster, filling its place. */
@Composable
private fun BoxScope.Poster(title: Title) =
    ShelfPicture(title.art, Server.POSTER_W, Server.POSTER_H, Modifier.matchParentSize(), coverOf(title))

/** The window of the page about [brief]'s title: its artwork, its poster's colours where it has none; no glass takes its colour from it. */
@Composable
private fun ColumnScope.Window(brief: Resumen.Brief, titles: Map<UUID, Title>) {
    val title = titles[brief.id]
    StoryWindow {
        CompositionLocalProvider(LocalFrost provides null) { HeroBackdrop(title?.backdrop, standIn = title?.art) }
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
private const val LOGO_W = 880
private const val LOGO_H = 200

/** Tu tiempo: the period's hours, the days they took, and what they went on: the posters of the three watched most. */
@Composable
private fun HoursPage(s: Summary, page: Story.Page, titles: Map<UUID, Title>) {
    val most = ResumenCards.top(s).take(HOURS_POSTERS)
    val name = stringResource(if (s.kind == Resumen.PeriodKind.YEAR) R.string.resumen_your_year else R.string.resumen_your_month)
    StoryPage(eyebrow(name, s), pictures = {
        Row(horizontalArrangement = Arrangement.spacedBy(StoryGrid.ROW_GAP.dp)) {
            for (it in most) StoryPoster { Poster(titles[it.brief.id] ?: standIn(it.brief)) }
        }
        StoryCaption(stringResource(R.string.resumen_most))
    }) {
        StoryFigure(s.hours)
        StoryTitle(pluralStringResource(R.plurals.resumen_hours_watching, s.hours))
        StoryLine(stringResource(R.string.resumen_days_of, s.activeDays, s.periodDays))
        Spark(s, page)
    }
}

/**
 * Tu top 5 (make.py's resumen()): the period's most watched, each poster with its place, its name and the time it took; they
 * come from the last to the first ([COUNTDOWN_FROM_MS]). The row takes no focus: the story keeps it.
 */
@Composable
private fun TopPage(s: Summary, titles: Map<UUID, Title>) {
    val ranked = ResumenCards.top(s)
    val whole = COUNTDOWN_FROM_MS + (ranked.size - 1) * COUNTDOWN_STEP_MS + Motion.FADE_MS
    val less = Motion.less
    val time = remember { Animatable(if (less) whole.toFloat() else 0f) }
    LaunchedEffect(less) { if (less) time.snapTo(whole.toFloat()) else time.animateTo(whole.toFloat(), tween(whole, easing = LinearEasing)) }
    StoryPage(eyebrow(stringResource(R.string.resumen_top_n, ranked.size), s), under = {
        // Its cards' boxes carry their ring's room each side: the pictures stand on the page's own lines
        Row(Modifier.offset(x = -Cinema.PAD.dp, y = -Cinema.PAD.dp).coverable(true), Arrangement.spacedBy((StoryGrid.ROW_GAP - 2 * Cinema.PAD).dp)) {
            ranked.forEachIndexed { index, it ->
                val title = titles[it.brief.id] ?: standIn(it.brief)
                Column(Modifier.graphicsLayer {
                    val since = time.value - COUNTDOWN_FROM_MS - (ranked.lastIndex - index) * COUNTDOWN_STEP_MS
                    val come = Motion.Decelerate.transform((since / Motion.FADE_MS).coerceIn(0f, 1f))
                    alpha = come
                    translationY = (1f - come) * PageGrid.RISE.dp.toPx() * Motion.moves
                    compositingStrategy = pageFade
                }) {
                    RankedTitleCard(index + 1, title, name = title.name, line = duration(it.minutes), marks = false, look = StoryInk.night)
                }
            }
        }
    }) { StoryHeadline(stringResource(R.string.resumen_top_sub)) }
}

/** Tu serie: its logo, how many of its episodes and for how long, beside its artwork. */
@Composable
private fun SeriesPage(s: Summary, page: Story.Page, titles: Map<UUID, Title>) {
    val series = s.topSeries ?: return
    val logo = titles[series.brief.id]?.logo
    StoryPage(eyebrow(stringResource(R.string.resumen_series), s), pictures = { Window(series.brief, titles) }) {
        StoryName(series.brief.name, logo?.let(::storyLogo))
        StoryFigure(series.episodes)
        StoryTitle(pluralStringResource(R.plurals.resumen_episodes_label, series.episodes))
        StoryLine(stringResource(R.string.resumen_in_all, duration(series.minutes)))
        Spark(s, page)
    }
}

/** Tu película: its logo and why (seen again, its times the figure; loved, liked), and how long it was on, beside its artwork. */
@Composable
private fun FilmPage(s: Summary, page: Story.Page, titles: Map<UUID, Title>) {
    val film = s.topFilm ?: return
    val minutes = s.titles.firstOrNull { it.brief.id == film.brief.id }?.minutes ?: 0
    val logo = titles[film.brief.id]?.logo
    StoryPage(eyebrow(stringResource(R.string.resumen_film), s), pictures = { Window(film.brief, titles) }) {
        StoryName(film.brief.name, logo?.let(::storyLogo))
        when (film.why) {
            "again" -> {
                StoryFigure(film.plays)
                StoryTitle(stringResource(R.string.resumen_film_times))
            }
            "loved" -> StoryTitle(stringResource(R.string.resumen_film_loved))
            "liked" -> StoryTitle(stringResource(R.string.resumen_film_liked))
        }
        if (minutes > 0) StoryLine(stringResource(R.string.resumen_in_all, duration(minutes)))
        Spark(s, page)
    }
}

/** Tus géneros: the first one's share of the hours, and beside it every one's, the first in white. */
@Composable
private fun GenresPage(s: Summary, page: Story.Page) {
    val first = s.genres.first()
    val share = shares()
    StoryPage(eyebrow(stringResource(R.string.resumen_genres), s), pictures = {
        StoryShares(s.genres.map { it.name to it.share }, text = share)
    }) {
        StoryFigure(first.share, text = share)
        StoryTitle(stringResource(R.string.resumen_share_genre, withinWords(first.name)))
        Spark(s, page)
    }
}

/** A name as a sentence writes it: its first letter small («Drama» in «fueron drama»), but initials as they are («TV»). */
private fun withinWords(name: String): String =
    if (name.getOrNull(1)?.isUpperCase() == true) name else name.replaceFirstChar { it.lowercase() }

/** Tus días: the share of the weekday watched most, the week in bars beside it, and the longest streak. */
@Composable
private fun DaysPage(s: Summary, page: Story.Page) {
    val days = stringArrayResource(R.array.weekdays)
    val share = shares()
    StoryPage(eyebrow(stringResource(R.string.resumen_days), s), pictures = {
        StoryWeek(s.days, days.map { day -> day.replaceFirstChar { it.uppercase() } }, s.weekday)
    }) {
        StoryFigure(s.weekdayShare, text = share)
        StoryTitle(stringResource(R.string.resumen_share_day, days[s.weekday]))
        if (s.streak >= STREAK_LEAST) StoryNote(Icons.flame, pluralStringResource(R.plurals.resumen_streak_line, s.streak, s.streak))
        Spark(s, page)
    }
}

/** Anime: its share of the hours, and the one watched most, beside its artwork. */
@Composable
private fun AnimePage(s: Summary, page: Story.Page, titles: Map<UUID, Title>) {
    val ranked = s.animeTitle?.let { id -> s.titles.firstOrNull { it.brief.id == id } }
    StoryPage(eyebrow(stringResource(R.string.resumen_anime), s), pictures = ranked?.let { { Window(it.brief, titles) } }) {
        StoryFigure(s.animeShare, text = shares())
        StoryTitle(stringResource(R.string.resumen_anime_share))
        if (ranked != null) StoryLine((titles[ranked.brief.id]?.name ?: ranked.brief.name) + SEPARATOR + duration(ranked.minutes))
        Spark(s, page)
    }
}

/** Y hasta aquí: the period in a sentence, its hours, films, episodes and streak side by side, and when the next one comes. */
@Composable
private fun ClosingPage(s: Summary, page: Story.Page) {
    val next = if (s.kind == Resumen.PeriodKind.YEAR) "${s.start.year + 1}"
        else ResumenKeeper.monthName(LocalContext.current, s.end.monthValue)
    StoryPage(stringResource(R.string.resumen_closing), under = {
        StoryFigureRow(listOfNotNull(
            s.hours to pluralStringResource(R.plurals.resumen_hours_unit, s.hours),
            if (s.films > 0) s.films to pluralStringResource(R.plurals.resumen_films_label, s.films) else null,
            if (s.episodes > 0) s.episodes to pluralStringResource(R.plurals.resumen_episodes_label, s.episodes) else null,
            if (s.streak >= STREAK_LEAST) s.streak to pluralStringResource(R.plurals.resumen_streak_label, s.streak) else null))
        Spark(s, page)
        StoryLine(stringResource(R.string.resumen_see_you, next))
    }) { StoryHeadline(stringResource(R.string.resumen_closing_line, period(s))) }
}
