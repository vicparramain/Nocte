package com.nocte.tv.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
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
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.NocteApp
import com.nocte.tv.jellyfin.Part
import com.nocte.tv.jellyfin.PlotText
import com.nocte.tv.jellyfin.Server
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
import com.nocte.tv.ui.look.MadeCover
import com.nocte.tv.ui.look.ActionPill
import com.nocte.tv.ui.look.CARD_WORDS_GAP
import com.nocte.tv.ui.look.CardShape
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.DetailsPage
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.MarkSize
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageEyebrow
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.rememberPageShade
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

// The page, the whole screen (the household, 13 December 2026: a small card «se come espacio útil»), on the page's grid
// (PageGrid): its head at the gutter (where it comes from, its name), then its poster and its words beside it
/** Its poster: the one poster size (look.md: CardShape.POSTER) at the gutter, where the page's content starts. */
private const val POSTER_X = PageGrid.GUTTER
private val POSTER_Y = PageGrid.contentTop(first = true)
/** Its words beside the poster, ending where a title's page's do (within its shade). */
private val SHEET_TEXT_X = POSTER_X + CardShape.POSTER.w + Space.S48
private val SHEET_TEXT_W = DetailsPage.WORDS_END - SHEET_TEXT_X

/**
 * A title of someone's career that neither the library nor the household's services have (docs/redesign:
 * PersonaFicha), over their page, the whole screen as a title's page (13 December 2026): its own artwork as TMDb
 * gives it under a page's shade (the theme's ground until it comes), its poster, its year (its date, still to come),
 * genres and the part they play, its plot, Añadir a Mi lista (kept on the device, unseen in Mi lista until Nocte or
 * a service of theirs has it) and Ver tráiler on YouTube when TMDb has one, and whose data it is. It comes and goes as
 * a page does (MainActivity's PageHost: [Motion.PAGE_IN_MS], [Motion.PAGE_OUT_MS]), never before its shade is there; Back
 * closes it, and the focus stays in it meanwhile.
 */
@Composable
internal fun CareerSheet(credit: CareerCredit, person: String, part: Part?, today: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val look = LocalLook.current
    // The page's shade as the person's page baked it: in the sheet's first frame
    val shade = rememberPageShade(look)?.shade
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val shown = remember { Animatable(0f) }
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

    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            shown.animateTo(0f, Motion.fade(Motion.PAGE_OUT_MS))
            onClose()
        }
    }
    LaunchedEffect(shade != null) {
        if (shade != null && !closing) shown.animateTo(1f, Motion.fade(Motion.PAGE_IN_MS))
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
            when (event.key) {
                Key.Back -> {
                    close()
                    true
                }
                Key.DirectionLeft -> {
                    focusManager.moveFocus(FocusDirection.Left)
                    true
                }
                Key.DirectionRight -> {
                    focusManager.moveFocus(FocusDirection.Right)
                    true
                }
                Key.DirectionUp, Key.DirectionDown -> true
                else -> false
            }
        }
    ) {
        // The title's own artwork full screen under a page's shade, as a title's page, on the kit's scaffold (Page); the
        // glass's frost stays the person's page's (none here), so the picture under their page is theirs again as this
        // closes. The theme's ground over the person's page, whole: no word of it shows through
        Page(Modifier
            .graphicsLayer { alpha = shown.value }
            .background(look.ground)
            // The focus stays in the sheet, but for a trailer opened from it, which takes it over the page
            .focusProperties { onExit = { if (!toTrailer) cancelFocusChange() } }
            .focusGroup(),
            canvas = {
                CompositionLocalProvider(LocalFrost provides null) {
                    HeroBackdrop(details?.backdrop?.let { Tmdb.picture(it, 1280) })
                }
            }) {
            // The focus on its first pill once its words are there (the page composes them with its shade)
            LaunchedEffect(Unit) {
                awaitFrame()
                runCatching { first.requestFocus() }
            }
            // Where it comes from, a quiet label over its name in sentence case (the page's eyebrow), its name the title
            PageHead(credit.name, first = { PageEyebrow(stringResource(R.string.also_career)) })
            SheetPoster(credit.poster, coverOf(credit.name, credit.ref.kind, credit.date.take(4).toIntOrNull(),
                "tmdb:${credit.ref.kind}:${credit.ref.id}"), Modifier.offset(POSTER_X.dp, POSTER_Y.dp))
            Column(Modifier.offset(SHEET_TEXT_X.dp, POSTER_Y.dp).width(SHEET_TEXT_W.dp)) {
                SheetFacts(credit, details, person, part, today)
                val overview = PlotText.shown(details?.overview) ?: PlotText.shown(credit.overview)
                if (overview != null) {
                    Spacer(Modifier.height(PageGrid.HEAD_GAP.dp))
                    BasicText(overview, style = Type.plot, maxLines = 6, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(PageGrid.HEAD_GAP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp)) {
                    ActionPill(stringResource(if (saved) R.string.remove_from_my_list else R.string.add_to_my_list),
                        if (saved) Icons.heartFull else Icons.heart,
                        onClick = {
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
                        },
                        modifier = Modifier.focusRequester(first), primary = true)
                    // Its trailer in Nocte (TMDb's videos, Spanish first), where TMDb has one
                    if (details?.trailer != null) {
                        TrailerPill(TrailerAsk(credit.name, backdrop = details?.backdrop?.let { Tmdb.picture(it, 1280) },
                            kind = credit.ref.kind, tmdb = credit.ref), Modifier.focusRequester(trailerButton),
                            onOpen = { toTrailer = true })
                    } else {
                        LoadingMark(asking, Modifier.size(BUTTON_H.dp), MarkSize.SMALL)
                    }
                }
                Spacer(Modifier.height(PageGrid.CONTENT_GAP.dp))
                BasicText(stringResource(if (saved) R.string.saved_elsewhere_kept else R.string.saved_elsewhere_note),
                    style = Type.note)
            }
            // Whose data it is, under the poster as a card's words are
            BasicText(stringResource(R.string.tmdb_source), style = Type.note.copy(color = Look.Dark.quiet), maxLines = 1,
                modifier = Modifier.offset(POSTER_X.dp, (POSTER_Y + CardShape.POSTER.h + CARD_WORDS_GAP).dp)
                    .width(CardShape.POSTER.w.dp))
        }
    }
}

/**
 * The sheet's poster, the one poster size (288x432), with the posters' corners everywhere; no rim. Without one, the
 * title's own cover ([cover]: the kit's MadeCoverArt), as its card in the row had.
 */
@Composable
private fun SheetPoster(poster: String?, cover: MadeCover, modifier: Modifier) {
    val shape = CardShape.POSTER
    Box(modifier
        .size(shape.w.dp, shape.h.dp)
        .clip(RoundedCornerShape(shape.radius.dp))
        .background(LocalLook.current.surface)) {
        Picture(poster?.let { Tmdb.picture(it, 342) }, Server.POSTER_W, Server.POSTER_H, Modifier.fillMaxSize(), cover)
    }
}

/** "2017 · Drama · Romance · Timothée Chalamet es Elio": its year or date to come, genres, their part, as a page's facts. */
@Composable
private fun SheetFacts(credit: CareerCredit, details: TitleDetails?, person: String, part: Part?, today: String) {
    val meta = Type.facts
    val strong = Type.facts.copy(color = Look.Dark.text)
    val locale = LocalContext.current.resources.configuration.locales[0]
    val pattern = stringResource(R.string.short_date_pattern)
    val upcoming = credit.date > today
    val date = if (!upcoming) null else runCatching {
        LocalDate.parse(credit.date).format(DateTimeFormatter.ofPattern(pattern, locale)).replace(".", "")
    }.getOrNull()
    val role = credit.role
    val work = when (part) {
        Part.DIRECTING -> stringResource(R.string.career_directed, person)
        Part.WRITING -> stringResource(R.string.career_written, person)
        Part.MUSIC -> stringResource(R.string.career_music, person)
        Part.PRODUCTION -> stringResource(R.string.career_produced, person)
        else -> role?.let { stringResource(R.string.career_plays, person, it) }
    }
    val parts = buildList<@Composable () -> Unit> {
        if (date != null) add { BasicText(date, style = strong, maxLines = 1) }
        else credit.date.take(4).takeIf { it.isNotEmpty() }?.let { add { BasicText(it, style = meta, maxLines = 1) } }
        details?.genres?.take(2)?.takeIf { it.isNotEmpty() }?.let { genres ->
            add { BasicText(genres.joinToString(" · "), style = meta, maxLines = 1) }
        }
        work?.let { text ->
            add {
                // The part they play stands out (.meta b), as the board writes it
                val at = if (role != null && part !in setOf(Part.DIRECTING, Part.WRITING, Part.MUSIC, Part.PRODUCTION))
                    text.lastIndexOf(role).takeIf { it >= 0 } else null
                val line = buildAnnotatedString {
                    if (at == null) append(text) else {
                        append(text.substring(0, at))
                        withStyle(SpanStyle(color = strong.color)) { append(role) }
                        append(text.substring(at + role!!.length))
                    }
                }
                BasicText(line, style = meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    // Its facts in a line, as a title's page writes them
    Row(verticalAlignment = Alignment.CenterVertically) {
        parts.forEachIndexed { index, each ->
            if (index > 0) BasicText("  ·  ", style = meta, maxLines = 1)
            each()
        }
    }
}
