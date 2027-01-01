package com.nocte.tv.player

import com.nocte.tv.ui.look.WaitCard
import com.nocte.tv.ui.look.pageFade
import com.nocte.tv.ui.look.panelComes
import com.nocte.tv.ui.look.FailedState
import com.nocte.tv.ui.look.NothingState
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.nocte.tv.R
import com.nocte.tv.anime.Filler
import com.nocte.tv.anime.FillerKeeper
import com.nocte.tv.jellyfin.Episode
import com.nocte.tv.jellyfin.Kind
import com.nocte.tv.jellyfin.NowPlaying
import com.nocte.tv.jellyfin.Season
import com.nocte.tv.jellyfin.Server
import com.nocte.tv.ui.EpisodeCard
import com.nocte.tv.ui.PlayingAt
import com.nocte.tv.ui.RowFocus
import com.nocte.tv.ui.look.CardShape
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LightRow
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PanelSide
import com.nocte.tv.ui.look.RowPicture
import com.nocte.tv.ui.look.RowPivot
import com.nocte.tv.ui.look.RowValue
import com.nocte.tv.ui.look.SelectChip
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.VideoFacts
import com.nocte.tv.ui.look.VideoGrid
import com.nocte.tv.ui.look.VideoLine
import com.nocte.tv.ui.look.VideoPanel
import com.nocte.tv.ui.look.VideoPanelLazyList
import com.nocte.tv.ui.look.VideoPanelRow
import com.nocte.tv.ui.look.VideoPanelTitle
import com.nocte.tv.ui.look.VideoPanelWords
import com.nocte.tv.ui.look.panelShade
import com.nocte.tv.ui.look.stillCardHeight
import com.nocte.tv.ui.look.topShade
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.withContext

/*
 * The player's panels (board 22): one floating panel ([VideoPanel]) for everything that opens over what plays, its rows the
 * kit's ([VideoPanelRow]). Here what they share, the episodes and the chapters; TracksPanel.kt, InfoPanel.kt,
 * PeoplePanels.kt, ScenesPanel.kt and RecapScreen.kt have the rest.
 */

/** Which side panel is open over the video: Info leaves it playing, the others pause it (What pauses plays again). */
internal enum class PanelKind(val pauses: Boolean) {
    TRACKS(true), EPISODES(true), CHAPTERS(true), INFO(false), CAST(false), MISSED(true), XRAY(true), SCENES(true),
    CATCH_UP(true)
}

/**
 * A panel at the right over the video (board 22): its shade fades in as the panel slides a little from its edge, and what
 * plays stays named at the top left, with «En pausa mientras eliges» where the panel itself holds it ([paused]) and «En
 * pausa» where the household had; [head] in its place (a channel's). [clear]: the picture as it is, without shade nor
 * words (Sincronización, judged by eye). No arrow leaves the panel, whose rows are [content].
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun AnimatedVisibilityScope.SidePanel(playback: Playback, paused: Boolean = false, head: (@Composable () -> Unit)? = null,
                                               clear: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val shade = animateFloatAsState(if (clear) 0f else 1f, Motion.fade(), label = "shade")
    Box(Modifier.fillMaxSize()) {
        PanelGround(PanelSide.RIGHT, { shade.value }) {
            if (head != null) head() else PlayingHead(playback, paused, PLAYING_BESIDE)
        }
        VideoPanel(Modifier.align(Alignment.CenterEnd).then(panelComes()), content = content)
    }
}

/** What lies between the video and a panel on this [side]: the panel's shade, and at the top the words' own, with [head]. */
@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun AnimatedVisibilityScope.PanelGround(side: PanelSide, shown: () -> Float, head: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().animateEnterExit(fadeIn(Motion.fade()), fadeOut(Motion.fade())).panelShade(side, shown).topShade(shown)) {
        Box(Modifier.graphicsLayer {
            alpha = shown()
            compositingStrategy = pageFade
        }) { head() }
    }
}

/**
 * What plays, named at the top left while a panel is open, on [width]; and that it waits: until the panel closes where the
 * panel [paused] it, else as the household left it. What it said stays while it goes with its panel.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun AnimatedVisibilityScope.PlayingHead(playback: Playback, paused: Boolean, width: Int) {
    val now = playback.nowPlaying ?: return
    val waits = if (!playback.paused) null
        else stringResource(if (paused) R.string.player_panel_paused else R.string.player_paused)
    val said = remember { arrayOfNulls<String>(1) }
    if (transition.targetState == EnterExitState.Visible) said[0] = waits
    Column(Modifier.padding(start = VideoGrid.SIDE.dp, top = VideoGrid.CLOCK_TOP.dp).width(width.dp)) {
        VideoFacts(playingLine(now))
        said[0]?.let { VideoLine(it, Modifier.padding(top = Space.S4.dp), Icons.pause) }
    }
}

/** What plays keeps clear of a panel at the right; over one along the foot, half the screen is its. */
private const val PLAYING_BESIDE = PageGrid.W - VideoGrid.SIDE - VideoGrid.PANEL_SPAN - Space.S64
private const val PLAYING_OVER = PageGrid.W / 2

/** What plays, as a panel's top left says it: "The Last of Us · T1 · E2", a film's name alone. */
@Composable
internal fun playingLine(now: NowPlaying): String {
    val numbers = if (now.title.kind == Kind.EPISODE && now.title.season != null && now.title.episode != null) {
        stringResource(R.string.season_episode, now.title.season, now.title.episode)
    } else null
    return listOfNotNull(now.title.name, numbers).joinToString(" · ")
}

/** The words a track's name takes, in the UI's language. */
@Composable
internal fun trackWords() = TrackWords(mono = stringResource(R.string.track_mono), stereo = stringResource(R.string.track_stereo),
    forced = stringResource(R.string.track_forced), forcedNote = stringResource(R.string.track_forced_note),
    full = stringResource(R.string.track_full), unknown = stringResource(R.string.track_unknown),
    captions = stringResource(R.string.track_captions), captionsNote = stringResource(R.string.track_captions_note))

// ----- where a panel has nothing to list yet ----------------------------------------------------------------------------

/** Where a panel's words start, from its edge: its rows' own. */
internal const val PANEL_WORDS = VideoGrid.PANEL_PAD + VideoGrid.PANEL_INSET

/** A panel at work: the kit's wait in the middle of its width, and beside it what it does ([line]). */
@Composable
internal fun PanelWait(line: String?) = Box(Modifier.fillMaxWidth().padding(horizontal = PANEL_WORDS.dp, vertical = Space.S48.dp),
    contentAlignment = Alignment.Center) {
    if (line == null) LoadingMark(true) else WaitCard(line, bare = true)
}

/** A panel with nothing to show: the kit's state ([NothingState]), where its rows would be. */
@Composable
internal fun PanelEmpty(title: String, line: String? = null, icon: ImageVector) = NothingState(icon, title, PANEL_STATE, line)

/** What failed in a panel: the kit's state ([FailedState]), with Reintentar where it can be asked again ([onRetry]). */
@Composable
internal fun PanelFailed(title: String, retry: FocusRequester? = null, onRetry: (() -> Unit)? = null) {
    if (onRetry != null) FailedState(title, onRetry, PANEL_STATE, if (retry != null) Modifier.focusRequester(retry) else Modifier)
    else NothingState(Icons.cloud, title, PANEL_STATE, stringResource(R.string.try_again))
}

private val PANEL_STATE = Modifier.padding(horizontal = PANEL_WORDS.dp, vertical = Space.S24.dp)

/** What a panel's rows are made from or do, once, under them. */
@Composable
internal fun PanelNote(text: String) =
    VideoPanelWords(text, Modifier.padding(top = Space.S16.dp, bottom = Space.S8.dp), Type.note)

// ----- the episodes -----------------------------------------------------------------------------------------------------

/**
 * Episodios (the household, 28 December 2026: every list of pictures a row, «filas bonitas»): the season's episodes as the
 * series' page shows them, the kit's landscape cards ([EpisodeCard], one piece for both), in one row in a panel along the
 * foot, the one playing chosen and focused first; over the row the seasons as the kit's chips, the focus on one showing its
 * episodes (with one season, its name among what the panel says it holds). A pick plays in this same player; the one playing
 * goes back to it.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun AnimatedVisibilityScope.EpisodesPanel(controls: Controls, playback: Playback, onPick: (Episode) -> Unit) {
    val now = playback.nowPlaying ?: return
    var seasons by remember { mutableStateOf<List<Season>>(emptyList()) }
    var season by remember { mutableStateOf(now.seasonId) }
    // The season's episodes, with the season they are of (the row of one never shows under another): null while they come,
    // none where they could not be had
    var episodes by remember { mutableStateOf<Pair<UUID?, List<Episode>>?>(null) }
    var asked by remember { mutableStateOf(0) }
    // The chips are entered at the season on show, whichever it is by then
    val tabs = remember(seasons, season) { RowFocus(seasons.indexOfFirst { it.id == season }.coerceAtLeast(0)) }
    // Each season's row keeps its own place: the season that plays at the episode playing, another at its first
    val rows = remember { HashMap<UUID, RowFocus>() }
    // The focus goes to the episode playing once, as the panel opens; on a season's chip it stays as its row changes
    var placed by remember { mutableStateOf(false) }
    val retry = remember { FocusRequester() }
    val held = remember { controls.pausedByPanel }
    LaunchedEffect(asked) {
        if (seasons.isEmpty()) seasons = quietly { playback.seasons() }.orEmpty()
        if (season == null) season = seasons.firstOrNull()?.id
        // No season to ask for: the panel says so rather than wait for ever
        if (season == null) episodes = null to emptyList()
    }
    LaunchedEffect(season, asked) {
        val id = season ?: return@LaunchedEffect
        episodes = null
        episodes = id to quietly { playback.episodes(id) }.orEmpty()
    }
    Box(Modifier.fillMaxSize()) {
        PanelGround(PanelSide.FOOT, { 1f }) { PlayingHead(playback, held, PLAYING_OVER) }
        VideoPanel(Modifier.align(Alignment.BottomCenter).then(panelComes(PanelSide.FOOT)), PanelSide.FOOT) {
            val shown = seasons.firstOrNull { it.id == season }
            val chips = seasons.size > 1
            // At the title's end what the season on show holds and what of it is watched; with one season, its name first
            val holds = shown?.let { item ->
                listOfNotNull(seasonName(item).takeIf { !chips },
                    pluralStringResource(R.plurals.episodes, item.episodes, item.episodes),
                    if (item.watched > 0) pluralStringResource(R.plurals.watched, item.watched, item.watched) else null)
                    .joinToString(" · ")
            }
            VideoPanelTitle(stringResource(R.string.player_buttons_episodes),
                aside = holds?.let { words -> { BasicText(words, style = Type.rowNote, maxLines = 1) } })
            if (chips) {
                val start = seasons.indexOfFirst { it.id == season }.coerceAtLeast(0)
                SeasonChips(seasons, season, tabs, start, onShow = { season = it })
            }
            val id = season
            val list = episodes?.takeIf { it.first == id }?.second
            Box(Modifier.padding(top = Space.S16.dp, bottom = Space.S24.dp).fillMaxWidth().height(CARDS_H.dp)) {
                LoadingMark(list == null, Modifier.fillMaxWidth().height(CardShape.LAND.h.dp))
                when {
                    list == null || id == null && list.isNotEmpty() -> Unit
                    list.isEmpty() -> Column {
                        PanelFailed(stringResource(R.string.player_failed), retry) { asked++ }
                        LaunchedEffect(Unit) {
                            awaitFrame()
                            if (!placed) runCatching { retry.requestFocus() }
                        }
                    }
                    else -> key(id) {
                        val rowFocus = rows.getOrPut(id!!) { RowFocus(list.indexOfFirst { it.id == now.title.id }.coerceAtLeast(0)) }
                        EpisodeCards(list, rowFocus, controls, playback, now.title.id, toSeasons = chips, onPick)
                        if (!placed) LaunchedEffect(Unit) {
                            awaitFrame()
                            if (rowFocus.restore()) placed = true
                        }
                    }
                }
            }
        }
    }
}

/** What [ask] gives, or null where it failed: the panel says so itself. */
private suspend fun <T> quietly(ask: suspend () -> T): T? = try {
    ask()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

/** The episodes' cards with their words, the kit's; and where the first card's frame starts, its picture at the title's words. */
private val CARDS_H = stillCardHeight(CardShape.LAND.w)
private const val CARDS_START = PANEL_WORDS - Cinema.PAD

/**
 * The seasons over Episodios' row, the kit's choices ([SelectChip]) from the panel's edge to the other as a row: the season
 * on show chosen, the focus on one showing its episodes (OK too); entered at the season on show ([tabs]). Up goes nowhere:
 * the video's resting place is up there.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SeasonChips(seasons: List<Season>, shown: UUID?, tabs: RowFocus, start: Int, onShow: (UUID) -> Unit) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (start - 1).coerceAtLeast(0))
    LightRow(tabs.row(Modifier.padding(top = Space.S20.dp).fillMaxWidth(), state), state,
        contentPadding = PaddingValues(horizontal = PANEL_WORDS.dp), horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp),
        verticalAlignment = Alignment.CenterVertically) {
        itemsIndexed(seasons, key = { _, item -> item.id }) { index, item ->
            SelectChip(seasonName(item), on = item.id == shown, onClick = { onShow(item.id) },
                modifier = tabs.card(index, seasons.size).focusProperties {
                    up = FocusRequester.Cancel
                    if (index == 0) left = FocusRequester.Cancel
                    if (index == seasons.lastIndex) right = FocusRequester.Cancel
                }, onFocused = { if (it) onShow(item.id) })
        }
    }
}

/**
 * The season's episodes ([EpisodeCard]), from the panel's edge to the other, the focused card settling where the title
 * begins: the one playing chosen, where playback is; Relleno or Resumen on an anime's ([Filler]'s marks, as the daily work
 * made them). Up goes to the seasons where there are some ([toSeasons]), else nowhere, as Down does.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpisodeCards(list: List<Episode>, rowFocus: RowFocus, controls: Controls, playback: Playback, playing: UUID,
                         toSeasons: Boolean, onPick: (Episode) -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val series = playback.nowPlaying?.seriesId
    val marks by produceState<Filler.SeriesMarks?>(null, series) {
        value = series?.let { id -> withContext(Dispatchers.IO) { FillerKeeper.marks(context, id) } }
    }
    val fillerWord = stringResource(R.string.filler_tag)
    val recapWord = stringResource(R.string.recap_tag)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = rowFocus.current.coerceIn(0, maxOf(list.size - 1, 0)))
    val pivot = remember(density) { RowPivot(with(density) { CARDS_START.dp.toPx() }) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
        LightRow(rowFocus.row(Modifier.fillMaxWidth(), state), state, contentPadding = Cinema.rowPadding(CARDS_START),
            horizontalArrangement = Arrangement.spacedBy(Cinema.ROW_GAP)) {
            itemsIndexed(list, key = { _, it -> it.id }) { index, episode ->
                val isPlaying = episode.id == playing
                val tag = when (marks?.marks?.get(episode.id)) {
                    Filler.Mark.FILLER -> fillerWord
                    Filler.Mark.RECAP -> recapWord
                    null -> null
                }
                // The one playing shows where playback is, not where the server last heard
                val at = if (isPlaying && controls.duration > 0) PlayingAt(controls.share(controls.position),
                    ((controls.duration - controls.position) / 60_000.0).roundToInt().coerceAtLeast(1)) else null
                EpisodeCard(episode, onClick = { onPick(episode) },
                    modifier = rowFocus.card(index, list.size).focusProperties {
                        down = FocusRequester.Cancel
                        if (!toSeasons) up = FocusRequester.Cancel
                        if (index == 0) left = FocusRequester.Cancel
                        if (index == list.lastIndex) right = FocusRequester.Cancel
                    }, playing = isPlaying, at = at, tag = tag)
            }
        }
    }
}

@Composable
private fun seasonName(season: Season): String = when (season.number) {
    0 -> stringResource(R.string.season_specials)
    null -> season.name
    else -> stringResource(R.string.season_number, season.number)
}

// ----- the chapters -----------------------------------------------------------------------------------------------------

/**
 * Capítulos (the household, 9 December 2026: the chapters marked on the bar could not be reached): the file's chapters
 * beside the paused video, each with its own name or «Capítulo 4» ([Chapters.ownName]) and where it starts; the one playing
 * the current row, focused second from the top as the panel opens. With pictures from Jellyfin ([Chapters.Row.picture]) each
 * row shows its own and its start under its name, a row without one an empty still; with none, the starts are the rows'
 * values. OK goes to the chapter's start ([onPick]: the row, of how many).
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun AnimatedVisibilityScope.ChaptersPanel(controls: Controls, playback: Playback, onPick: (Chapters.Row, Int) -> Unit) {
    val now = playback.nowPlaying ?: return
    val rows = remember(now.chapters, controls.duration) { Chapters.rows(now.chapters, controls.duration) }
    // Where playback waits as the panel opens (it pauses the video): the knob's place while steps were adding up
    val playing = remember(rows) { Chapters.current(rows, controls.at) }
    val pictures = rows.any { it.picture != null }
    val start = playing.coerceAtLeast(0)
    val focus = remember { FocusRequester() }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (start - 1).coerceAtLeast(0))
    SidePanel(playback, remember { controls.pausedByPanel }) {
        VideoPanelTitle(stringResource(R.string.player_chapters))
        VideoPanelLazyList(state = state) {
            itemsIndexed(rows, key = { _, row -> row.number }) { index, row ->
                val time = PlayerTime.of(row.startMs)
                VideoPanelRow(row.name ?: stringResource(R.string.player_chapter_number, row.number), { onPick(row, rows.size) },
                    if (index == start) Modifier.focusRequester(focus) else Modifier,
                    line = time.takeIf { pictures }, current = index == playing,
                    leading = if (pictures) ({ ChapterPicture(row.picture) }) else null,
                    trailing = if (pictures) null else ({ p -> RowValue(time, p) }))
            }
        }
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { focus.requestFocus() }
    }
}

/** A chapter's picture at its row's start, asked only as its row comes into the list, at the size it shows. */
@Composable
private fun ChapterPicture(url: String?) {
    val context = LocalPlatformContext.current
    val request = remember(url) {
        url?.let { ImageRequest.Builder(context).data(it).size(Server.CHAPTER_W, Server.CHAPTER_H).build() }
    }
    RowPicture {
        if (request != null) AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize())
    }
}
