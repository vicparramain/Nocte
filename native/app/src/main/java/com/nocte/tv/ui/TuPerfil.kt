package com.nocte.tv.ui

import androidx.annotation.PluralsRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.NocteApp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.jellyfin.Person
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.resumen.Perfil
import com.nocte.tv.resumen.Perfil.Feat
import com.nocte.tv.resumen.Perfil.Span
import com.nocte.tv.resumen.PerfilKeeper
import com.nocte.tv.ui.look.BrisaGround
import com.nocte.tv.ui.look.CardShape
import com.nocte.tv.ui.look.CastFace
import com.nocte.tv.ui.look.CornerRise
import com.nocte.tv.ui.look.FailedState
import com.nocte.tv.ui.look.FigureRow
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.MilestoneTile
import com.nocte.tv.ui.look.NothingState
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageEyebrow
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.PageLoading
import com.nocte.tv.ui.look.PosterCard
import com.nocte.tv.ui.look.RowHeading
import com.nocte.tv.ui.look.SelectChip
import com.nocte.tv.ui.look.SharesPanel
import com.nocte.tv.ui.look.Shelf
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.rememberListPivot
import com.nocte.tv.ui.look.rememberRowPivot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.withContext
import java.util.Locale

/** What Tu perfil has to draw: the record, or none yet ([failed]: none could be made). */
internal class PerfilLoad(val record: Perfil.Record? = null, val failed: Boolean = false)

/**
 * Tu perfil ([Perfil]), opened from Ajustes › Inicio: what is kept at once, and worked out again where it is old; the
 * people's faces and «Uno como este» of the span on show.
 */
@Composable
fun TuPerfilScreen(onOpen: (Title) -> Unit, onPerson: (Person) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val server = remember { NocteApp.of(context).server() }
    var load by remember { mutableStateOf(PerfilLoad()) }
    var asked by remember { mutableIntStateOf(0) }
    LaunchedEffect(asked) {
        val kept = withContext(Dispatchers.IO) { PerfilKeeper.read(context) }
        if (kept != null) load = PerfilLoad(kept)
        if (server == null || !PerfilKeeper.stale(kept)) return@LaunchedEffect
        try {
            load = PerfilLoad(PerfilKeeper.make(context, server))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failed: Exception) {
            Out.failure("perfil: not made", failed)
            // What was kept stays on show
            if (kept == null) load = PerfilLoad(failed = true)
        }
    }
    val picks = remember { HashMap<List<Perfil.Seed>, PerfilKeeper.Picks?>() }
    TuPerfilContent(load, face = { server?.person(it) }, picksOf = { seeds ->
        if (seeds in picks) picks[seeds]
        else if (server == null || seeds.isEmpty()) null
        else try {
            PerfilKeeper.picks(context, server, seeds).also { picks[seeds] = it }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failed: Exception) {
            Out.failure("perfil: titles like one not read", failed)
            null
        }
    }, onOpen = onOpen, onPerson = onPerson, onRetry = {
        load = PerfilLoad()
        asked++
    }, onBack = onBack)
}

/**
 * Tu perfil as drawn: its name and the spans' tabs (the focus on one shows it, as every page's tabs); the counts; what the
 * hours were of, a panel each; the people watched most, whose page OK opens; the milestones, always the whole of them
 * whatever the span; and «Uno como este». Back from a row goes to the tabs, from the tabs out.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TuPerfilContent(load: PerfilLoad, face: (Perfil.Someone) -> Person?, picksOf: suspend (List<Perfil.Seed>) -> PerfilKeeper.Picks?,
                             onOpen: (Title) -> Unit, onPerson: (Person) -> Unit, onRetry: () -> Unit, onBack: () -> Unit) {
    val covered = LocalCovered.current
    val scroll = rememberScrollState()
    val record = load.record
    var span by remember { mutableStateOf(Span.MONTH) }
    val tabs = remember { RowFocus(Span.MONTH.ordinal) }
    val retry = remember { FocusRequester() }
    val root = remember { FocusRequester() }
    var onTabs by remember { mutableStateOf(true) }
    LaunchedEffect(record != null, load.failed) {
        awaitFrame()
        // While it is worked out the page itself holds the focus, so Back closes it
        if (record != null) tabs.restore() else runCatching { (if (load.failed) retry else root).requestFocus() }
    }
    Box(Modifier
        .fillMaxSize()
        .drawWithContent { if (!covered) drawContent() }
        .onPreviewKeyEvent { event ->
            if (event.key != Key.Back || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            backOnRows(onTabs || record == null, { tabs.restore() }, onBack)
            true
        }
        .focusRequester(root)
        .focusable()) {
        BrisaGround()
        CornerRise.follow(!covered) { scroll.value.toFloat() }
        Page(shade = false, moved = { scroll.value }) {
            if (record == null) {
                PageHead(stringResource(R.string.perfil_title), first = { PageEyebrow(stringResource(R.string.perfil_eyebrow)) })
                PageLoading(!load.failed, line = stringResource(R.string.perfil_wait))
                if (load.failed) FailedState(stringResource(R.string.perfil_failed), onRetry,
                    Modifier.padding(start = PageGrid.GUTTER.dp, top = PageGrid.contentTop(first = true).dp), Modifier.focusRequester(retry))
                return@Page
            }
            // A row's heading, and part of what is over it, stay in sight as the page glides down to it
            CompositionLocalProvider(LocalBringIntoViewSpec provides rememberListPivot(ROW_OVER.dp, ROW_UNDER.dp, scroll = scroll)) {
                Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    Box(Modifier.height(PageGrid.contentTop(first = true, pills = true).dp)) {
                        PageHead(stringResource(R.string.perfil_title), first = { PageEyebrow(stringResource(R.string.perfil_eyebrow)) })
                        Row(tabs.row(Modifier.padding(start = PageGrid.GUTTER.dp, top = PageGrid.pillsTop(first = true).dp)),
                            Arrangement.spacedBy(Gaps.PIECES.dp)) {
                            Span.entries.forEachIndexed { index, each ->
                                SelectChip(stringResource(spanName(each)), on = each == span, onClick = { span = each },
                                    modifier = tabs.card(index, Span.entries.size), tab = true, onFocused = {
                                        onTabs = it
                                        if (it) span = each
                                    }, icon = spanIcon(each))
                            }
                        }
                    }
                    val profile = record.spans.getValue(span)
                    if (profile.empty) {
                        NothingState(Icons.clock, stringResource(R.string.perfil_empty), Modifier.padding(start = PageGrid.GUTTER.dp),
                            line = stringResource(R.string.perfil_empty_line))
                        Spacer(Modifier.height(Space.S48.dp))
                    } else {
                        Counts(profile)
                        Tastes(profile)
                    }
                    key(span) { People(profile.people, face, onPerson) }
                    Milestones(record.milestones)
                    key(span) { OneLikeThis(profile.seeds, picksOf, onOpen) }
                    Spacer(Modifier.height(PageGrid.BOTTOM.dp))
                }
            }
        }
    }
}

/** Over a focused card on the page: its row's heading, and the foot of what stands above; under it, its words. */
private const val ROW_OVER = 220
private const val ROW_UNDER = 130
private val WORDS = Modifier.padding(start = PageGrid.GUTTER.dp, end = PageGrid.RIGHT.dp)

private fun spanIcon(span: Span) = when (span) {
    Span.WEEK -> Icons.clock
    Span.MONTH -> Icons.calendar
    Span.ALWAYS -> Icons.star
}

private fun spanName(span: Span): Int = when (span) {
    Span.WEEK -> R.string.perfil_week
    Span.MONTH -> R.string.perfil_month
    Span.ALWAYS -> R.string.perfil_always
}

@Composable
private fun Counts(profile: Perfil.Profile) {
    @Composable
    fun of(value: Int, @PluralsRes name: Int) = value to pluralStringResource(name, value)
    FigureRow(listOf(of(profile.hours, R.plurals.resumen_hours_unit), of(profile.films, R.plurals.resumen_films_label),
        of(profile.series, R.plurals.perfil_series), of(profile.episodes, R.plurals.resumen_episodes_label),
        profile.liked to stringResource(R.string.perfil_liked), profile.disliked to stringResource(R.string.perfil_disliked)), WORDS)
}

/** What the hours were of; a panel with nothing known in it is left out, the rest taking its room. */
@Composable
private fun Tastes(profile: Perfil.Profile) {
    val locale = LocalConfiguration.current.locales[0]
    @Composable
    fun kind(name: String) = stringResource(when (Perfil.Watched.valueOf(name)) {
        Perfil.Watched.FILMS -> R.string.place_movies
        Perfil.Watched.SERIES -> R.string.place_series
        Perfil.Watched.ANIME -> R.string.place_anime
    })
    val panels = listOf(
        Triple(Icons.clock, R.string.perfil_kinds, profile.kinds.map { kind(it.name) to it.share }),
        Triple(Icons.maskHappy, R.string.perfil_genres, profile.genres.map { it.name to it.share }),
        Triple(Icons.calendar, R.string.perfil_decades, profile.decades.map { stringResource(R.string.perfil_decade, decade(it.name)) to it.share }),
        Triple(Icons.globe, R.string.perfil_languages, profile.languages.map { languageName(it.name, locale) to it.share }),
    ).filter { it.third.isNotEmpty() }
    if (panels.isEmpty()) return
    Row(WORDS.padding(top = Space.S40.dp).fillMaxWidth(), Arrangement.spacedBy(Gaps.CARDS.dp)) {
        for ((icon, title, shares) in panels) {
            SharesPanel(icon, stringResource(title), shares, Perfil.SHARES, Modifier.weight(1f)) { "$it %" }
        }
    }
}

/** A decade as it is said: the 90 of 1990, the 2010 whole. */
internal fun decade(year: String): String = if (year.startsWith("19")) year.drop(2) else year

/** A language's name in the app's own, its first letter a capital. */
internal fun languageName(code: String, locale: Locale): String =
    Locale.forLanguageTag(code).getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun People(people: List<Perfil.Face>, face: (Perfil.Someone) -> Person?, onPerson: (Person) -> Unit) {
    if (people.isEmpty()) return
    val focus = remember { RowFocus() }
    val state = rememberLazyListState()
    val shown = remember(people) { people.mapNotNull { each -> face(each.someone)?.let { it to each.titles } } }
    CompositionLocalProvider(LocalBringIntoViewSpec provides rememberRowPivot(PageGrid.GUTTER.dp)) {
        Shelf(stringResource(R.string.perfil_people), CardShape.PERSON, Modifier.padding(top = Space.S48.dp), state, focus.row(Modifier, state)) {
            itemsIndexed(shown, key = { _, (person, _) -> person.id }) { index, (person, titles) ->
                CastFace(person.name, pluralStringResource(R.plurals.perfil_person_titles, titles, titles), person.photo, Server.PHOTO,
                    onClick = { onPerson(person) }, card = focus.card(index, shown.size))
            }
        }
    }
}

@Composable
private fun Milestones(milestones: List<Perfil.Milestone>) {
    val locale = LocalConfiguration.current.locales[0]
    Column(WORDS.padding(top = Space.S64.dp)) {
        RowHeading(stringResource(R.string.perfil_milestones), note = stringResource(R.string.perfil_milestones_note))
        Row(Modifier.fillMaxWidth().padding(top = Space.S12.dp), Arrangement.spacedBy(Space.S24.dp)) {
            for (stone in milestones) {
                val (icon, name) = signOf(stone.feat)
                MilestoneTile(icon, String.format(locale, "%,d", stone.reached), pluralStringResource(name, stone.reached),
                    stone.next?.let { stringResource(R.string.perfil_next, String.format(locale, "%,d", it)) } ?: stringResource(R.string.perfil_last),
                    stone.progress, Modifier.weight(1f))
            }
        }
    }
}

private fun signOf(feat: Feat): Pair<ImageVector, Int> = when (feat) {
    Feat.HOURS -> Icons.clock to R.plurals.resumen_hours_unit
    Feat.FILMS -> Icons.film to R.plurals.resumen_films_label
    Feat.EPISODES -> Icons.tv to R.plurals.resumen_episodes_label
    Feat.STREAK -> Icons.flame to R.plurals.perfil_streak
    Feat.GENRES -> Icons.maskHappy to R.plurals.perfil_genres_seen
    Feat.LANGUAGES -> Icons.globe to R.plurals.perfil_languages_heard
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OneLikeThis(seeds: List<Perfil.Seed>, picksOf: suspend (List<Perfil.Seed>) -> PerfilKeeper.Picks?, onOpen: (Title) -> Unit) {
    var picks by remember { mutableStateOf<PerfilKeeper.Picks?>(null) }
    LaunchedEffect(seeds) { picks = picksOf(seeds) }
    val found = picks ?: return
    val focus = remember(found) { RowFocus() }
    val state = rememberLazyListState()
    val shape = CardShape.POSTER
    CompositionLocalProvider(LocalBringIntoViewSpec provides rememberRowPivot(PageGrid.GUTTER.dp)) {
        Shelf(stringResource(R.string.perfil_like, found.seed.name), shape, Modifier.padding(top = Space.S48.dp), state, focus.row(Modifier, state),
            note = stringResource(R.string.perfil_like_note)) {
            itemsIndexed(found.titles, key = { _, title -> title.id }) { index, title ->
                PosterCard(title.name, posterLine(title.year, title.rating), onClick = { onOpen(title) },
                    card = focus.card(index, found.titles.size)) {
                    Picture(title.art, Server.POSTER_W, Server.POSTER_H, Modifier.matchParentSize(), coverOf(title))
                }
            }
        }
    }
}
