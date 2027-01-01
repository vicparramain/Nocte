package com.nocte.tv.ui

import com.nocte.tv.ui.look.fadesWhole
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.text.AnnotatedString
import com.nocte.tv.ui.look.Brisa
import com.nocte.tv.ui.look.BrisaGround
import com.nocte.tv.ui.look.Frost
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.MoreLink
import com.nocte.tv.ui.look.PLOT_LINES
import com.nocte.tv.ui.look.SpotGrid
import com.nocte.tv.ui.look.SpotWords
import com.nocte.tv.ui.look.SpotlightFoot
import com.nocte.tv.ui.look.SpotlightPoster
import com.nocte.tv.ui.look.SpotlightWindow
import com.nocte.tv.ui.look.SpotlightWords
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.NocteApp
import com.nocte.tv.jellyfin.Part
import com.nocte.tv.jellyfin.PlotText
import com.nocte.tv.services.CareerKeeper
import com.nocte.tv.services.Elsewhere
import com.nocte.tv.services.SavedTitle
import com.nocte.tv.services.SavedTitles
import com.nocte.tv.tmdb.CareerCredit
import com.nocte.tv.tmdb.TitleDetails
import com.nocte.tv.tmdb.Tmdb
import com.nocte.tv.trailer.TrailerAsk
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.BUTTON_H
import com.nocte.tv.trailer.LocalTrailers
import com.nocte.tv.ui.look.ActionRow
import com.nocte.tv.ui.look.GroupButton
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.MarkSize
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.Type
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * A title of someone's career that neither the library nor the household's services have, over their page: the ficha's head
 * (Brisa's stage 1, the kit's [Spotlight]) on the plain ground. Its words in the ficha's places (También en su carrera, its
 * name, its year or its date to come with its genres, three lines of its plot), the part they play and Leer más on the line,
 * then Añadir a Mi lista (kept on the device, unseen in Mi lista until Nocte or a service of theirs has it) and Ver tráiler
 * when TMDb has one, and under them what saving it does and whose data it is. Its picture in the framed window; with only a
 * poster, the poster whole at the right ([SpotlightPoster]). It comes and goes as a page does (MainActivity's PageHost:
 * [Motion.PAGE_IN_MS], [Motion.PAGE_OUT_MS]), [shown] the page's own, so the status corner under it comes in step; Back
 * closes it, and the focus stays in it meanwhile. With no [person], a film the cinemas will have (Próximos estrenos' mini app).
 */
@Composable
internal fun CareerSheet(credit: CareerCredit, person: String?, part: Part?, today: String, shown: Animatable<Float, AnimationVector1D>,
                         onClose: () -> Unit) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    val first = remember { FocusRequester() }
    var details by remember { mutableStateOf<TitleDetails?>(null) }
    // A trailer over the page: the focus leaves the sheet for it, and comes back to its button as it closes
    val trailerButton = remember { FocusRequester() }
    var toTrailer by remember { mutableStateOf(false) }
    val covered = LocalCovered.current
    LaunchedEffect(covered) {
        if (covered || !toTrailer) return@LaunchedEffect
        awaitFrame()
        toTrailer = false
        if (!runCatching { trailerButton.requestFocus() }.getOrDefault(false)) runCatching { first.requestFocus() }
    }
    // TMDb asked for its details: the small loading mark where Ver tráiler comes, until they do
    var asking by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }

    // Leer más: the whole plot over the sheet (FullText), the focus back on its link after
    var reading by remember { mutableStateOf(false) }
    val readFirst = remember { FocusRequester() }
    val more = remember { FocusRequester() }
    var readBack by remember { mutableStateOf(false) }
    LaunchedEffect(readBack) {
        if (!readBack) return@LaunchedEffect
        awaitFrame()
        runCatching { more.requestFocus() }
        readBack = false
    }
    fun closeReading() {
        reading = false
        readBack = true
    }
    // The window's colour is its own picture's while the sheet shows, the person's page's again as it goes
    val frost = remember { Frost() }
    DisposableEffect(Unit) {
        val before = Brisa.art
        onDispose { Brisa.art = before }
    }

    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            shown.animateTo(0f, Motion.fade(Motion.PAGE_OUT_MS))
            onClose()
        }
    }
    LaunchedEffect(Unit) {
        if (!closing) shown.animateTo(1f, Motion.fade(Motion.PAGE_IN_MS))
    }
    LaunchedEffect(credit.ref) {
        saved = withContext(Dispatchers.IO) { SavedTitles.has(context, credit.ref) }
        val app = NocteApp.of(context)
        val key = app.server()?.config?.tmdbKey ?: return@LaunchedEffect
        asking = true
        details = CareerKeeper.details(Tmdb(app.http, key), credit.ref)
        asking = false
    }

    Box(Modifier
        .fillMaxSize()
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            // Leer más's text takes the keys while it shows: Back closes it, back on its link
            if (reading) {
                if (event.key == Key.Back) closeReading()
                return@onPreviewKeyEvent event.key == Key.Back
            }
            when (event.key) {
                Key.Back -> {
                    close()
                    true
                }
                Key.DirectionLeft -> focusManager.moves(FocusDirection.Left)
                Key.DirectionRight -> focusManager.moves(FocusDirection.Right)
                Key.DirectionUp -> focusManager.moves(FocusDirection.Up)
                Key.DirectionDown -> focusManager.moves(FocusDirection.Down)
                else -> false
            }
        }
    ) {
        Page(Modifier
            .fadesWhole { shown.value }
            // The focus stays in the sheet, but for a trailer opened from it, which takes it over the page
            .focusProperties { onExit = { if (!toTrailer) cancelFocusChange() } }
            .focusGroup(), shade = false, canvas = { BrisaGround() }) {
            LaunchedEffect(Unit) {
                awaitFrame()
                runCatching { first.requestFocus() }
            }
            val backdrop = (details?.backdrop ?: credit.backdrop)?.let { Tmdb.picture(it, 1280) }
            val year = credit.date.take(4)
            val cover = coverOf(credit.name, credit.ref.kind, year.toIntOrNull(), "tmdb:${credit.ref.kind}:${credit.ref.id}")
            if (backdrop == null) {
                SpotlightPoster { Picture(credit.poster?.let { Tmdb.picture(it, 500) }, POSTER_ASK_W, POSTER_ASK_H, Modifier.matchParentSize(), cover) }
            }
            val overview = PlotText.shown(details?.overview) ?: PlotText.shown(credit.overview)
            val cut = overview != null && rememberPlotCut(overview, Type.plot, PLOT_LINES, SpotGrid.PAGE.w.dp)
            val upcoming = credit.date > today
            val words = SpotWords(credit.name, credit.ref, stringResource(if (person == null) R.string.premiere_cinema else R.string.also_career),
                facts = listOfNotNull(if (upcoming) dateOf(credit.date) else year.ifEmpty { null }) + details?.genres.orEmpty().take(2),
                tags = listOfNotNull(stringResource(R.string.chip_upcoming).takeIf { upcoming }), plot = overview)
            if (backdrop != null) CompositionLocalProvider(LocalFrost provides frost) { SpotlightWindow { HeroBackdrop(backdrop) } }
            SpotlightWords(words)
            val work = person?.let { workOf(credit, it, part) }
            SpotlightFoot(SpotGrid.PAGE, line = if (work == null && !cut) null else ({
                work?.let {
                    BasicText(it, Modifier.weight(1f, fill = false), style = Type.note, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (cut) Spacer(Modifier.width(Space.S28.dp))
                }
                if (cut) MoreLink(stringResource(R.string.plot_more), onClick = { reading = true }, modifier = Modifier.focusRequester(more))
            }), actions = {
                Column(Modifier.width(SpotGrid.PAGE.w.dp)) {
                    // Its trailer in Nocte (TMDb's videos, Spanish first), where TMDb has one
                    val trailer = if (details?.trailer == null) null
                        else TrailerAsk(credit.name, backdrop = backdrop, kind = credit.ref.kind, tmdb = credit.ref)
                    val openTrailer = LocalTrailers.current
                    var trailerFocused by remember { mutableStateOf(false) }
                    WarmTrailer(trailer, trailerFocused)
                    ActionRow(GroupButton(Icons.bookmark, stringResource(if (saved) R.string.remove_from_my_list else R.string.add_to_my_list),
                        Modifier.focusRequester(first)) {
                                val keep = !saved
                                saved = keep
                                scope.launch(Dispatchers.IO) {
                                    if (keep) SavedTitles.add(context, SavedTitle(credit.ref, credit.name, credit.poster, credit.date,
                                        System.currentTimeMillis()))
                                    else SavedTitles.remove(context, credit.ref)
                                    val saved = SavedTitles.all(context).map { it.ref }.toSet()
                                    if (keep) Elsewhere.savedNowhere(context, credit.ref, LocalDate.now().toEpochDay(), details, saved)
                                    else Elsewhere.change(context, saved, emptyMap())
                                    Out.i("persona: a title of no one's ${if (keep) "saved in" else "taken from"} Mi lista")
                                }
                            }, listOfNotNull(trailer?.let { ask ->
                                GroupButton(Icons.clap, stringResource(R.string.watch_trailer), Modifier.focusRequester(trailerButton), key = ask.key) {
                                    toTrailer = true
                                    openTrailer(ask)
                                }
                            }), onFocused = { key, on -> if (key != null) trailerFocused = on }) {
                                if (trailer == null) LoadingMark(asking, Modifier.size(BUTTON_H.dp), MarkSize.SMALL)
                            }
                    BasicText(stringResource(if (saved) R.string.saved_elsewhere_kept else R.string.saved_elsewhere_note),
                        Modifier.padding(top = Space.S28.dp), style = Type.note)
                    BasicText(stringResource(R.string.tmdb_source), Modifier.padding(top = Space.S12.dp), style = Type.note, maxLines = 1)
                }
            })
            AnimatedVisibility(reading, enter = fadeIn(Motion.fade()), exit = fadeOut(Motion.fade())) {
                FullText(credit.name, overview.orEmpty(), first = readFirst, onClose = { closeReading() })
            }
        }
    }
}

/** The focus goes [way] within the sheet; the key is the sheet's whether it finds something there or not. */
private fun FocusManager.moves(way: FocusDirection): Boolean {
    moveFocus(way)
    return true
}

/** What is asked of a poster shown as high as the window ([SpotlightPoster]). */
private const val POSTER_ASK_W = 299
private const val POSTER_ASK_H = 448

/** "14 feb 2027": the day a title to come arrives. */
@Composable
private fun dateOf(date: String): String? {
    val locale = LocalContext.current.resources.configuration.locales[0]
    val pattern = stringResource(R.string.short_date_pattern)
    return runCatching { LocalDate.parse(date).format(DateTimeFormatter.ofPattern(pattern, locale)).replace(".", "") }.getOrNull()
}

/** "Ana Ferrán es Elio", "Dirigida por ...": what [person] did in it, the part they play standing out. */
@Composable
private fun workOf(credit: CareerCredit, person: String, part: Part?): AnnotatedString? {
    val role = credit.role
    val text = when (part) {
        Part.DIRECTING -> stringResource(R.string.career_directed, person)
        Part.WRITING -> stringResource(R.string.career_written, person)
        Part.MUSIC -> stringResource(R.string.career_music, person)
        Part.PRODUCTION -> stringResource(R.string.career_produced, person)
        else -> role?.let { stringResource(R.string.career_plays, person, it) }
    } ?: return null
    val at = if (role != null && part !in setOf(Part.DIRECTING, Part.WRITING, Part.MUSIC, Part.PRODUCTION))
        text.lastIndexOf(role).takeIf { it >= 0 } else null
    return buildAnnotatedString {
        if (at == null) append(text) else {
            append(text.substring(0, at))
            withStyle(SpanStyle(color = Ink.full, fontWeight = Type.chip.fontWeight)) { append(role) }
            append(text.substring(at + role!!.length))
        }
    }
}
