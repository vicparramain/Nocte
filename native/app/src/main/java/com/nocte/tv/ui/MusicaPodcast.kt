package com.nocte.tv.ui

import com.nocte.tv.ui.look.IconAction
import com.nocte.tv.ui.look.PillGrid
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.music.Episode
import com.nocte.tv.music.EpisodeDay
import com.nocte.tv.music.MusicHub
import com.nocte.tv.music.Podcast
import com.nocte.tv.music.PodcastEpisode
import com.nocte.tv.music.PodcastFeed
import com.nocte.tv.music.PodcastKept
import com.nocte.tv.music.PodcastStore
import com.nocte.tv.music.Podcasts
import com.nocte.tv.ui.look.ActionPill
import com.nocte.tv.ui.look.BegunBar
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.MarkSize
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.RowHeading
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.rememberListPivot
import com.nocte.tv.ui.look.rememberPageShade
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch
import java.time.ZoneId
import kotlin.math.roundToInt
import com.nocte.tv.ui.look.PlayingBars
import com.nocte.tv.ui.look.EmptyState
import com.nocte.tv.ui.look.bumps

/** An episode's line on a podcast's page: its name at 24, its day, length and place at 20, the start of its notes. */
private const val EPISODE_H = 116
/** A YouTube show's next episodes are asked this many from the list's end. */
private const val MORE_AHEAD = 8
private const val SKIP_BACK_MS = 15_000L
private const val SKIP_ON_MS = 30_000L
/** An episode's notes on Sonando ahora's panel: as many lines as its height holds, the last ending in an ellipsis. */
private const val NOTES_LINES = 21

/**
 * A podcast's page, an album's: its artwork's light, its artwork, name, who makes it and what it is at the left with
 * Reproducir (the episode left halfway, else the newest not heard) and Mi lista's heart (its follow) under them; its
 * episodes at the right on a glass panel, newest first, each with its day, its length and how far it was heard (Escuchado
 * once heard to its last minute). OK on one plays it from where it was left and opens Sonando ahora. What it keeps
 * (followed, heard) stays on the device (PodcastStore). A YouTube show's has Escuchar and Ver (its video) for Reproducir,
 * counts YouTube's own places where Nocte keeps none, brings its later episodes as the list nears its end, and OK held
 * on an episode watches it. Back from the episodes goes to Reproducir, the list back at its top; from there, out.
 */
@Composable
internal fun PodcastView(podcast: Podcast, onPlaying: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val look = LocalLook.current
    val covered = LocalCovered.current
    val play = remember { FocusRequester() }
    // Right from the buttons: the first episode in view, not the one level with them
    val firstEpisode = remember { FocusRequester() }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // The focus in the episodes: Back brings it to Reproducir first
    var inList by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val feed by produceState(Podcasts.keptFeed(podcast), podcast.id) {
        PodcastStore.load(context)
        if (value != null) return@produceState
        value = try {
            Podcasts.feed(context, podcast)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Out.i("podcasts: a feed did not come (${e.javaClass.simpleName})")
            failed = true
            null
        }
    }
    // A YouTube show's later episodes, a hundred at a time as the list nears its end (its page gives the first twenty)
    var longer by remember { mutableStateOf<PodcastFeed?>(null) }
    val shown = longer ?: feed
    val episodes = shown?.episodes.orEmpty()
    // The show as its page tells it: a card of Episodios nuevos knows its name alone (no maker, no artwork)
    val show = remember(podcast, feed) {
        podcast.copy(author = podcast.author.ifEmpty { feed?.author.orEmpty() }, cover = podcast.cover ?: feed?.cover)
    }
    val nearEnd by remember {
        derivedStateOf {
            val info = list.layoutInfo
            info.totalItemsCount > 0 && (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - MORE_AHEAD
        }
    }
    LaunchedEffect(nearEnd, shown?.more) {
        val now = shown ?: return@LaunchedEffect
        if (!nearEnd || now.more == null) return@LaunchedEffect
        try {
            longer = Podcasts.more(context, show, now)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Out.i("podcasts: no more episodes (${e.javaClass.simpleName})")
        }
    }
    val videos = LocalEpisodeVideo.current

    /** An episode from where it was left, Sonando ahora over the page; the one that plays already, as it is. */
    fun open(episode: Episode) {
        val now = MusicHub.episode
        if (now == null || now.podcast.id != podcast.id || now.episode.id != episode.id || MusicHub.episodeFailed) {
            MusicHub.playEpisode(context, show, episode)
        }
        onPlaying()
    }

    /** A YouTube episode's video, from where it was left (from where its sound is, where it plays now). */
    fun watch(episode: Episode) {
        videos(EpisodeVideoAsk.of(show, episode))
    }

    /** What Reproducir, Escuchar and Ver take: the one left halfway, else the newest not heard (YouTube's places too). */
    fun next(): Episode? = PodcastKept.next(podcast.id, episodes, PodcastStore.withTube(podcast.id, episodes))

    // Whether the page's content has come: Page composes it once its shade is made (a few frames late at a cold start)
    var there by remember { mutableStateOf(false) }
    LaunchedEffect(covered, there) {
        if (covered || !there) return@LaunchedEffect
        awaitFrame()
        runCatching { play.requestFocus() }
    }
    // The page's shade (the scaffold's, Page): the page draws once it is there
    val shade = rememberPageShade(look)

    /** Back from the episodes: the list back at its top, the focus on Reproducir. */
    fun toStart(): Boolean {
        scope.launch { if (Motion.less) list.scrollToItem(0) else list.animateScrollToItem(0) }
        return runCatching { play.requestFocus() }.getOrDefault(false)
    }
    Page(Modifier
        .drawWithContent { if (!covered && shade != null) drawContent() }
        .background(look.ground)
        .onPreviewKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown && event.key == Key.Back) {
                backOnRows(atStart = !inList, toStart = ::toStart, out = onBack)
                true
            } else false
        },
        // The artwork's light full screen under the page's shade (an album's page's)
        canvas = { MusicLight(show.cover, outside = show.outside) }) {
        // The page's content has come (Page composes it once its shade is made): the first focus can land
        LaunchedEffect(Unit) { there = true }
        MusicPageHead(stringResource(R.string.podcast_kind), podcast.title, show.line())
        Column(Modifier.offset(GUTTER.dp, MUSIC_PAGE_TOP.dp).width(MUSIC_PAGE_COLUMN.dp)) {
            MusicCover(show.cover, PAGE_COVER_ASK, Modifier.size(MUSIC_PAGE_COVER.dp).clip(RoundedCornerShape(MUSIC_COVER_RADIUS.dp)),
                fallback = Icons.mic, outside = show.outside, seed = show.key)
            Spacer(Modifier.height(PageGrid.CONTENT_GAP.dp))
            // Its actions in a grid as wide as the cover (an album's page's): Reproducir and Mi lista's heart; a YouTube
            // show's Escuchar (its sound, as Reproducir) across the whole line, then Ver (its video) and the heart. Right
            // from the grid's right edge, on to the episodes
            PillGrid(listOfNotNull<@Composable (Modifier) -> Unit>(
                { pill ->
                    ActionPill(stringResource(if (podcast.onYouTube) R.string.podcast_listen else R.string.play), Icons.play,
                        onClick = { next()?.let(::open) }, primary = true, modifier = pill.focusRequester(play))
                },
                if (podcast.onYouTube) ({ pill ->
                    ActionPill(stringResource(R.string.podcast_watch), Icons.tv, onClick = { next()?.let(::watch) }, modifier = pill)
                }) else null,
                // Its follow: in Mi lista, and first in Música's row of pódcasts
                { pill -> MyListHeart(show, modifier = pill) },
            ), Modifier.fillMaxWidth(), right = firstEpisode.takeIf { episodes.isNotEmpty() })
            // What it is, in its own words (its feed's), two lines under its buttons
            feed?.summary?.takeIf { it.isNotEmpty() }?.let { words ->
                Spacer(Modifier.height(PageGrid.CONTENT_GAP.dp))
                BasicText(words.replace('\n', ' '), style = SUMMARY, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        PagePanel({
            RowHeading(stringResource(R.string.podcast_episodes_row),
                note = episodes.size.takeIf { it > 0 && shown?.more == null }?.toString())
        }) {
            when {
                failed -> EmptyState(stringResource(R.string.podcast_failed_title), onGlass = false, line = stringResource(R.string.try_again),
                    icon = Icons.mic)
                feed != null && episodes.isEmpty() -> EmptyState(stringResource(R.string.podcast_empty_title), onGlass = false,
                    line = stringResource(R.string.podcast_empty), icon = Icons.mic)
            }
            LoadingMark(feed == null && !failed, Modifier.fillMaxSize())
            // Down at the last episode stays there
            CompositionLocalProvider(LocalBringIntoViewSpec provides rememberListPivot(120.dp, list = list)) {
                LazyColumn(state = list, modifier = Modifier.fillMaxSize().panelFade(list)
                    .onFocusChanged { inList = it.hasFocus }
                    .focusProperties { onExit = { if (requestedFocusDirection == FocusDirection.Down) cancelFocusChange() } },
                    contentPadding = PaddingValues(horizontal = MUSIC_LIST_PAD.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp)) {
                    itemsIndexed(episodes, key = { index, episode -> "${episode.id}#$index" }) { index, episode ->
                        EpisodeLine(podcast, episode,
                            if (index == list.firstVisibleItemIndex) Modifier.focusRequester(firstEpisode) else Modifier,
                            onClick = { open(episode) },
                            // OK held on a YouTube episode: its video
                            onLongClick = if (episode.video != null) ({ watch(episode) }) else null)
                    }
                }
            }
        }
    }
}

/**
 * An episode of a podcast's page: its name at 24, its day and length, how far it was heard (a bar and what is left;
 * Nocte's place, else YouTube's) or Escuchado, and the start of its notes at 20; focused, a list's line's lift and light
 * ([musicLine]); the one that plays with the light's line down its left. OK held ([onLongClick]): a YouTube episode's video.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpisodeLine(podcast: Podcast, episode: Episode, modifier: Modifier, onClick: () -> Unit,
                        onLongClick: (() -> Unit)? = null) {
    var focused by remember { mutableStateOf(false) }
    val p = cinemaFocus(focused)
    val playing = MusicHub.episode?.let { it.podcast.id == podcast.id && it.episode.id == episode.id } == true
    val heard = PodcastStore.shown(podcast.id, episode)
    Row(modifier
        .fillMaxWidth()
        .height(EPISODE_H.dp)
        .bumps()
        .onFocusChanged { focused = it.isFocused }
        .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
            onLongClick = onLongClick, onClick = onClick)
        .musicLine(p, playing)
        .padding(horizontal = LIST_LINE_PAD.dp), verticalAlignment = Alignment.CenterVertically) {
        val quiet = LINE_WORDS
        Column(Modifier.weight(1f)) {
            BasicText(episode.title, style = LINE_NAME, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                val facts = listOfNotNull(episodeDay(episode.published), episode.seconds?.let { minutesOf(it * 1000L) })
                if (facts.isNotEmpty()) BasicText(facts.joinToString(" · "), style = quiet, maxLines = 1)
                when {
                    heard?.heard == true -> {
                        Spacer(Modifier.width(LIST_LINE_GAP.dp))
                        Icon(Icons.check, Cinema.text, size = 20.dp)
                        Spacer(Modifier.width(PageGrid.LINE_GAP.dp))
                        BasicText(stringResource(R.string.podcast_heard), style = LINE_WORDS.copy(color = Ink.full), maxLines = 1)
                    }
                    heard != null && heard.at > 0 && heard.length > 0 -> {
                        Spacer(Modifier.width(LIST_LINE_GAP.dp))
                        // How far it was heard: the kit's bar of a begun title, as the spotlight tells it
                        BegunBar(heard.fraction.coerceAtLeast(.04f))
                        Spacer(Modifier.width(Gaps.KEYS.dp))
                        BasicText(stringResource(R.string.podcast_left, minutesOf(heard.left)), style = quiet, maxLines = 1)
                    }
                }
            }
            if (episode.summary.isNotEmpty()) {
                BasicText(episode.summary.replace('\n', ' '), style = quiet, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (playing) {
            Spacer(Modifier.width(LIST_LINE_GAP.dp))
            PlayingBars(LIST_BARS.dp, Ink.full, moving = MusicHub.playing)
        }
    }
}

/** A podcast's own words on its page, under its line: a plot's, over the light's shadow. */
private val SUMMARY = Type.plot.copy(shadow = Cinema.shadow)

/** A length as the household says it: "53 min", "1 h 2 min" (at least a minute). */
private fun minutesOf(ms: Long): String = spokenMinutes(maxOf(1, (ms / 60_000.0).roundToInt()))

/** The line under an episode's name on a card and the hero: its show, its day and its length ("Xataka · Ayer · 1 h 13 min"). */
@Composable
internal fun episodeLine(item: PodcastEpisode): String {
    val day = episodeDay(item.episode.published)
    return listOfNotNull(item.podcast.title.takeIf { it.isNotEmpty() }, day, item.episode.seconds?.let { minutesOf(it * 1000L) })
        .joinToString(" · ")
}

/** When an episode came out, as its line says it: Hoy, Ayer, "5 dic", "5 dic 2025"; null for no date. */
@Composable
internal fun episodeDay(published: Long): String? {
    val months = stringArrayResource(R.array.months_short)
    val today = stringResource(R.string.podcast_today)
    val yesterday = stringResource(R.string.podcast_yesterday)
    val day = remember(published) { EpisodeDay.of(published, System.currentTimeMillis(), ZoneId.systemDefault()) }
    return when (day) {
        null -> null
        EpisodeDay.Today -> today
        EpisodeDay.Yesterday -> yesterday
        is EpisodeDay.Day -> {
            val month = months.getOrNull(day.month - 1).orEmpty()
            if (day.year == null) stringResource(R.string.podcast_day, day.day, month)
            else stringResource(R.string.podcast_day_year, day.day, month, day.year)
        }
    }
}

/**
 * Sonando ahora for a podcast's episode, as a song's ([SonandoCanvas]): its picture on the podcast's own light (a YouTube
 * episode's its video's, 16:9, in a wider column), its name, the podcast (a link to its page) and its day, the bar and
 * its times, 15 s back, Pausa, 30 s on, Ver vídeo (a YouTube episode's: the video from where the sound is, the sound going
 * on from where the video is left), Detener and the heart; at the right its notes on a glass panel. The media keys pause
 * and play, and rewind and fast-forward (or previous and next) go 15 s back and 30 s on. Back goes back; the episode goes
 * on, its place kept.
 */
@Composable
internal fun PodcastSonando(onBack: () -> Unit, onOpen: (MusicView) -> Unit = {}) {
    val now = MusicHub.episode ?: return
    val podcast = now.podcast
    val episode = now.episode
    val playButton = remember { FocusRequester() }
    // Up from the bar: the podcast's name, which opens its page
    val linkFocus = remember { FocusRequester() }
    var linkThere by remember { mutableStateOf(false) }
    val open by rememberUpdatedState(onOpen)
    // Where the episode is, and where Left and Right on the bar have taken its knob
    val time = rememberMusicTime()
    val bar = remember { FocusRequester() }
    val videos = LocalEpisodeVideo.current
    // A YouTube episode's picture is its video's, whole (16:9), its column wider for its six buttons; a feed's
    // episode's, its square artwork, as a song's cover
    val wide = episode.video != null
    val side = if (wide) SONANDO_WIDE else SONANDO_SIDE
    SonandoCanvas(podcast.cover ?: episode.cover, outside = !podcast.onYouTube, first = playButton, keys = { event ->
        when (event.key) {
            Key.Back -> {
                onBack()
                true
            }
            Key.MediaPlayPause -> { MusicHub.toggle(); true }
            Key.MediaRewind, Key.MediaSkipBackward, Key.MediaPrevious -> { MusicHub.seekBy(-SKIP_BACK_MS); true }
            Key.MediaFastForward, Key.MediaSkipForward, Key.MediaNext -> { MusicHub.seekBy(SKIP_ON_MS); true }
            else -> false
        }
    }) {
        // Its name at the head; under it the podcast's name, which opens its page (its other episodes), the episode going on,
        // and its day; a failure says so instead
        val day = episodeDay(episode.published)
        val parts = remember(podcast, day) {
            listOfNotNull(LinePart(podcast.title) { open(MusicView.PodcastOpen(podcast)) }, day?.let { LinePart(it) })
        }
        MusicPageHead(stringResource(R.string.podcast_kind), episode.title,
            if (MusicHub.episodeFailed) stringResource(R.string.podcast_episode_failed) else null,
            links = if (MusicHub.episodeFailed) null else ({
                LinkLine(parts, Type.pageLine, PageGrid.HEAD_W, linkFocus, onFirst = { linkThere = it }, lines = 1)
            }))
        Column(Modifier.offset(GUTTER.dp, MUSIC_PAGE_TOP.dp).width(side.dp)) {
            Box(Modifier.size(side.dp, (if (wide) side * 9 / 16 else side).dp)) {
                if (wide) EpisodePicture(episode.cover ?: podcast.cover, side,
                    Modifier.matchParentSize().clip(RoundedCornerShape(MUSIC_COVER_RADIUS.dp)), seed = podcast.key)
                else MusicCover(episode.cover ?: podcast.cover, PAGE_COVER_ASK, Modifier.matchParentSize().clip(RoundedCornerShape(MUSIC_COVER_RADIUS.dp)),
                    fallback = Icons.mic, outside = !podcast.onYouTube, seed = podcast.key)
                // The episode's first bytes (a feed's host may be slow): the mark over its picture
                LoadingMark(MusicHub.loading && MusicHub.wantsPlay, Modifier.matchParentSize(), MarkSize.LARGE, Cinema.text,
                    halo = Look.Player.knobShadow)
            }
            Spacer(Modifier.height(SONANDO_BAR_GAP.dp))
            // The bar, as a song's: Left and Right on it go 10 s back and on, Up to the podcast's name, Down to Pausa
            MusicBar(time, bar, up = linkFocus.takeIf { linkThere }, down = playButton)
            Spacer(Modifier.height(SONANDO_TIMES_GAP.dp))
            MusicTimes(time)
            Spacer(Modifier.height(SONANDO_BUTTONS_GAP.dp))
            // On while it plays or its first bytes come; Reproducir once paused, ended or failed
            val on = !MusicHub.episodeFailed && (MusicHub.playing || (MusicHub.loading && MusicHub.wantsPlay))
            // The buttons spread under the bar from end to end, as a song's: 15 s back, Pausa (one button for Pausa and
            // Reproducir, so nothing moves as it pauses), 30 s on, Ver vídeo, Detener and Mi lista's heart (the podcast's
            // follow, as its page's heart). Up from any of them goes to the bar.
            val toBar = Modifier.focusProperties { up = bar }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconAction(stringResource(R.string.podcast_back), MusicIcons.skipBack, onClick = { MusicHub.seekBy(-SKIP_BACK_MS) },
                    modifier = Modifier.focusProperties { left = FocusRequester.Cancel }.then(toBar), first = true)
                IconAction(stringResource(if (on) R.string.music_pause else R.string.music_play), if (on) Icons.pause else Icons.play,
                    onClick = { MusicHub.toggle() }, modifier = Modifier.focusRequester(playButton).then(toBar))
                IconAction(stringResource(R.string.podcast_forward), MusicIcons.skipForward, onClick = { MusicHub.seekBy(SKIP_ON_MS) },
                    modifier = toBar)
                // A YouTube episode's video, from where its sound is (which goes on from where the video is left)
                if (episode.video != null) {
                    IconAction(stringResource(R.string.podcast_watch_video), Icons.tv,
                        onClick = { videos(EpisodeVideoAsk.of(podcast, episode)) }, modifier = toBar)
                }
                IconAction(stringResource(R.string.music_stop), MusicIcons.stop, onClick = {
                    MusicHub.stop()
                    onBack()
                }, modifier = toBar)
                MyListIcon(podcast, modifier = toBar)
            }
        }
        // At the right: the episode's notes, as its feed gives them (nothing scrolls by itself: a long one ends in an ellipsis);
        // none, a sentence
        PagePanel({ RowHeading(stringResource(R.string.podcast_notes)) }, x = GUTTER + side + SONANDO_PANEL_GAP, hug = true) {
            if (episode.summary.isEmpty()) EmptyState(stringResource(R.string.podcast_no_notes), icon = Icons.mic, onGlass = false)
            else BasicText(episode.summary, style = Type.plot, maxLines = NOTES_LINES, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = MUSIC_LIST_PAD.dp))
        }
    }
}


