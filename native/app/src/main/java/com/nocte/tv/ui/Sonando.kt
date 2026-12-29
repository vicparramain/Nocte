package com.nocte.tv.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.music.Artist
import com.nocte.tv.music.Collection
import com.nocte.tv.music.CollectionKind
import com.nocte.tv.music.Lrc
import com.nocte.tv.music.Lyrics
import com.nocte.tv.music.MusicHub
import com.nocte.tv.music.MusicLikes
import com.nocte.tv.music.Song
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.EmptyState
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.IconAction
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.MarkSize
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageEmpty
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.SelectChip
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.cinemaSurface
import com.nocte.tv.ui.look.GLASS_RADIUS
import com.nocte.tv.ui.look.rememberListPivot
import com.nocte.tv.ui.look.rememberPageShade
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch

private enum class SonandoPane(val label: Int) { LYRICS(R.string.music_lyrics), QUEUE(R.string.music_queue) }

// Sonando ahora's places, in board pixels: the column of what plays at the left, at the gutter (its picture as wide as
// it, the bar and the buttons spread under it from end to end), its panel at the right ([PagePanel])
internal const val SONANDO_SIDE = 440
/** A YouTube episode's column (its picture 16:9): wider, so its six buttons keep their room. */
internal const val SONANDO_WIDE = 520
/** From the column to the panel: the panel where an album's page has it ([MUSIC_PANEL_X]). */
internal const val SONANDO_PANEL_GAP = MUSIC_PANEL_X - GUTTER - SONANDO_SIDE
/** The column under the picture: the bar the grid's gap under it, its times under the bar, the buttons under them. */
internal const val SONANDO_BAR_GAP = PageGrid.CONTENT_GAP
internal const val SONANDO_TIMES_GAP = Gaps.KEYS
internal const val SONANDO_BUTTONS_GAP = Gaps.CARDS
/** A line of the lyrics, centred: a sheet's title, read from the sofa. */
private val LYRIC = Type.sheetTitle.copy(textAlign = TextAlign.Center)

/**
 * Sonando ahora: the song (a station's, an episode's their own: ui/MusicaRadio.kt, ui/MusicaPodcast.kt) on its cover's
 * light, the rail at the left; its cover, its name, its artists and album (each with a page of its own a link: Up from
 * the controls, OK opens it through [onOpen], the music going on), the bar and its times, and Anterior, Pausa, Siguiente,
 * Detener and, signed in, Me gusta; at the right on a glass panel the lyrics (synced ones follow the song, the line that
 * plays lit) or what comes next (OK plays it). Back goes back where it was opened; the music goes on.
 */
@Composable
internal fun SonandoScreen(onBack: () -> Unit, onOpen: (MusicView) -> Unit = {}) {
    // A live station has its own: no bar, no lyrics, the stations at the right; a podcast's episode too: 15 s back and
    // 30 s on, its notes at the right
    when {
        MusicHub.station != null -> RadioSonando(onBack)
        MusicHub.episode != null -> PodcastSonando(onBack, onOpen)
        else -> SonandoContent(onBack, onOpen)
    }
}

/**
 * Sonando ahora's page (a song's, a station's, an episode's), in Nocte's matte glass, on the scaffold's [Page]: [cover]'s
 * light full screen under the page's shade, its frost the glass of the panel, the controls' discs and the bar's groove;
 * [keys] on every key pressed. Its head is [MusicPageHead], its column and panel under it. The rail and the corner's
 * clock are drawn once over every screen, never here.
 */
@Composable
internal fun SonandoCanvas(cover: String?, outside: Boolean, first: FocusRequester, keys: (KeyEvent) -> Boolean,
                           content: @Composable BoxScope.() -> Unit) {
    val look = LocalLook.current
    val covered = LocalCovered.current
    // The page's shade (the scaffold's): the page draws once it is there, never a frame bright before it
    val shade = rememberPageShade(look)
    // Whether the page's content has come: Page composes it once its shade is made (a few frames late at a cold start)
    var there by remember { mutableStateOf(false) }
    // The focus on [first] (Pausa) as the page comes, and again as what covered it closes
    LaunchedEffect(covered, there) {
        if (covered || !there) return@LaunchedEffect
        awaitFrame()
        runCatching { first.requestFocus() }
    }
    Page(Modifier
        .drawWithContent { if (shade != null) drawContent() }
        .background(look.ground)
        .onPreviewKeyEvent { event -> event.type == KeyEventType.KeyDown && keys(event) },
        canvas = { MusicLight(cover, outside) }) {
        // The page's content has come (Page composes it once its shade is made): the first focus can land
        LaunchedEffect(Unit) { there = true }
        content()
    }
}

@Composable
private fun SonandoContent(onBack: () -> Unit, onOpen: (MusicView) -> Unit) {
    val context = LocalContext.current
    val song = MusicHub.current
    val playButton = remember { FocusRequester() }
    // Up from the bar: the first of the names under the song that opens a page, where one does
    val linkFocus = remember { FocusRequester() }
    var linkThere by remember { mutableStateOf(false) }
    val open by rememberUpdatedState(onOpen)
    var pane by remember { mutableStateOf(SonandoPane.LYRICS) }
    // Where the song is, and where Left and Right on the bar have taken its knob
    val time = rememberMusicTime()
    val bar = remember { FocusRequester() }
    // Me gusta shows signed in alone
    LaunchedEffect(Unit) { MusicLikes.learnAccount(context) }
    // The song's lyrics: asked (the loading mark in the pane), then none (a sentence) or the lyrics
    var lyricsHeard by remember { mutableStateOf(false) }
    val lyrics by produceState<Lyrics?>(null, song?.id) {
        value = null
        lyricsHeard = false
        val now = song ?: return@produceState
        value = runCatching { MusicHub.lyrics(context, now) }.getOrNull()
        lyricsHeard = true
        // The song's Me gusta where no answer said it (the lyrics' own says it, when they are asked rather than kept)
        MusicLikes.read(context, now.id)
    }
    SonandoCanvas(song?.cover, outside = false, first = playButton, keys = { event ->
        when (event.key) {
            Key.Back -> {
                onBack()
                true
            }
            Key.MediaPlayPause -> { MusicHub.toggle(); true }
            Key.MediaNext -> { MusicHub.next(); true }
            Key.MediaPrevious -> { MusicHub.previous(); true }
            else -> false
        }
    }) {
        if (song == null) {
            PageHead(stringResource(R.string.music_now_playing))
            PageEmpty(stringResource(R.string.music_nothing_playing), icon = MusicIcons.note)
            return@SonandoCanvas
        }
        // Its name at the head, its artists and album under it: those with a page of their own open it (the household's
        // "entrar al artista"), on the head's line
        val parts = remember(song) { songParts(song) { view -> open(view) } }
        MusicPageHead(stringResource(R.string.music_now_playing), song.title,
            listOfNotNull(song.byline.takeIf { it.isNotEmpty() }, song.album?.name).joinToString(" · "),
            links = if (parts.none { it.open != null }) null else ({
                LinkLine(parts, Type.pageLine, PageGrid.HEAD_W, linkFocus, onFirst = { linkThere = it }, lines = 1)
            }))
        Column(Modifier.offset(GUTTER.dp, MUSIC_PAGE_TOP.dp).width(SONANDO_SIDE.dp)) {
            Box(Modifier.size(SONANDO_SIDE.dp)) {
                MusicCover(song.cover, PAGE_COVER_ASK, Modifier.size(SONANDO_SIDE.dp).clip(RoundedCornerShape(MUSIC_COVER_RADIUS.dp)),
                    seed = song.key)
                // The song being fetched (its sound resolved, the first bytes): the mark over its cover
                LoadingMark(MusicHub.loading, Modifier.size(SONANDO_SIDE.dp), MarkSize.LARGE, Cinema.text, halo = Look.Player.knobShadow)
            }
            Spacer(Modifier.height(SONANDO_BAR_GAP.dp))
            // The bar (the track, the accent played): Left and Right on it go back and on, Up to the first name that opens
            // a page (the artist's, where they have one), Down to Pausa
            MusicBar(time, bar, up = linkFocus.takeIf { linkThere }, down = playButton)
            Spacer(Modifier.height(SONANDO_TIMES_GAP.dp))
            MusicTimes(time)
            Spacer(Modifier.height(SONANDO_BUTTONS_GAP.dp))
            // The buttons spread under the bar from end to end (the household, 10 December 2026: the bar «no cubre todos
            // los botones de abajo quedando el like fuera»): Anterior, Pausa, Siguiente, Detener and Me gusta. Pausa is one
            // button for Pausa and Reproducir, as the video player's, so nothing moves as it pauses (the
            // household's photo, 9 December 2026: a pill with the word grew with Reproducir and pressed Detener narrow).
            // Up from any of them goes to the bar.
            val toBar = Modifier.focusProperties { up = bar }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconAction(stringResource(R.string.music_previous), MusicIcons.previous, onClick = { MusicHub.previous() },
                    modifier = Modifier.focusProperties { left = FocusRequester.Cancel }.then(toBar), first = true)
                IconAction(stringResource(if (MusicHub.playing) R.string.music_pause else R.string.music_play),
                    if (MusicHub.playing) Icons.pause else Icons.play, onClick = { MusicHub.toggle() },
                    modifier = Modifier.focusRequester(playButton).then(toBar))
                IconAction(stringResource(R.string.music_next), Icons.skip, onClick = { MusicHub.next() }, modifier = toBar)
                IconAction(stringResource(R.string.music_stop), MusicIcons.stop, onClick = {
                    MusicHub.stop()
                    onBack()
                }, modifier = toBar)
                // Me gusta last; signed in alone (a station's screen has none). It comes with the row, or fades in where the
                // account was read after the row came, its place kept meanwhile so nothing moves; signed out, the four
                // others spread over its place
                val canLike = MusicLikes.account == true
                val likeShown by animateFloatAsState(if (canLike) 1f else 0f, Motion.fade(), label = "like")
                if (canLike || likeShown > .01f) LikeButton(song.id, Modifier.graphicsLayer {
                    alpha = likeShown
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }.then(toBar))
                else if (MusicLikes.account == null) Spacer(Modifier.size(MUSIC_ICON.dp))
            }
        }
        // The panel: Letra and A continuación, a choice of two (SelectChip), each focused shows its pane
        PagePanel({
            Row(horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp)) {
                SonandoPane.entries.forEach { each ->
                    SelectChip(stringResource(each.label), on = each == pane, onClick = { pane = each },
                        onFocused = { if (it) pane = each })
                }
            }
        }) {
            when (pane) {
                SonandoPane.LYRICS -> LyricsPane(lyrics, lyricsHeard, time.position)
                SonandoPane.QUEUE -> QueuePane()
            }
        }
        LikeNote()
    }
}

/**
 * The song's names under its title: its artists, then its album, each with a page of its own on YouTube Music (an
 * artist's channel, an album) opening it over Sonando ahora through [open]; a name without one stays plain words.
 */
private fun songParts(song: Song, open: (MusicView) -> Unit): List<LinePart> =
    song.artists.filter { it.name.isNotEmpty() }.map { artist ->
        LinePart(artist.name, artist.id?.takeIf { it.startsWith("UC") }?.let { channel ->
            { open(MusicView.ArtistOpen(Artist(channel, artist.name, "", null))) }
        })
    } + listOfNotNull(song.album?.takeIf { it.name.isNotEmpty() }?.let { album ->
        LinePart(album.name, album.id?.let { id ->
            { open(MusicView.Page(Collection(id, null, album.name, "", song.cover, CollectionKind.ALBUM))) }
        })
    })

/**
 * Me gusta (YouTube Music's, music/MusicLikes.kt), an icon button as its neighbours: the kit's thumb, lit while the song
 * is in «Canciones que te gustan» (a mark given is told by its light); OK puts it there or takes it out at once.
 */
@Composable
private fun LikeButton(id: String, modifier: Modifier) {
    val context = LocalContext.current
    val liked = MusicLikes.liked(id)
    IconAction(stringResource(if (liked) R.string.music_like_remove else R.string.music_like_add),
        Icons.thumb, onClick = { MusicLikes.toggle(context, id) }, modifier = modifier, on = liked)
}

/**
 * The line that says YouTube Music did not take a Me gusta: the note at the screen's foot, every screen's
 * ([CardMenus.say]), gone by itself.
 */
@Composable
private fun LikeNote() {
    val menus = LocalCardMenus.current
    val words = stringResource(R.string.music_like_failed)
    val refusals = MusicLikes.refusals
    // Those before this screen opened are not its to say
    val said = remember { intArrayOf(refusals) }
    LaunchedEffect(refusals) {
        if (refusals == said[0]) return@LaunchedEffect
        said[0] = refusals
        menus.say(words)
    }
}

/**
 * The lyrics: synced ones line by line, the one that plays lit and kept a third of the way down as the song goes (the
 * song moves them: the household's way to sing along; at once with Menos animaciones); plain ones whole, Up and Down
 * along them in the app's glide, the pane's surface and ring while it has the focus. While they are asked ([heard] not
 * yet), the loading mark; where there are none, a sentence. Whose they are at the foot.
 */
@Composable
private fun BoxScope.LyricsPane(lyrics: Lyrics?, heard: Boolean, position: Long) {
    val list = rememberLazyListState()
    if (lyrics == null) {
        if (heard) EmptyState(stringResource(R.string.music_no_lyrics_title), onGlass = false, line = stringResource(R.string.music_no_lyrics),
            icon = MusicIcons.lyrics)
        else LoadingMark(true, Modifier.matchParentSize())
        return
    }
    val playing = if (lyrics.synced) Lrc.at(lyrics.lines, position) else -1
    LaunchedEffect(playing) {
        if (playing < 0) return@LaunchedEffect
        val at = (playing - 3).coerceAtLeast(0)
        if (Motion.less) list.scrollToItem(at) else list.animateScrollToItem(at)
    }
    val scope = rememberCoroutineScope()
    var focused by remember { mutableStateOf(false) }
    val p = cinemaFocus(focused)
    Column(Modifier.fillMaxSize()) {
        // Plain lyrics take the focus, and Up and Down go along them; at their top Up goes back to the chips
        LazyColumn(state = list,
            modifier = Modifier.fillMaxWidth().weight(1f)
                .then(if (lyrics.synced) Modifier else Modifier
                    .onFocusChanged { focused = it.isFocused }
                    .drawBehind { cinemaSurface(GLASS_RADIUS.dp.toPx(), p.value) }
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (event.key) {
                            Key.DirectionDown -> {
                                scope.launch { list.animateScrollBy(240f, Motion.glide()) }
                                true
                            }
                            Key.DirectionUp -> {
                                if (!list.canScrollBackward) return@onPreviewKeyEvent false
                                scope.launch { list.animateScrollBy(-240f, Motion.glide()) }
                                true
                            }
                            else -> false
                        }
                    }
                    .focusable())
                .panelFade(list),
            contentPadding = PaddingValues(start = 18.dp, top = 10.dp, end = 18.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp)) {
            itemsIndexed(lyrics.lines) { index, line ->
                val now = index == playing
                val past = lyrics.synced && index < playing
                // The line that plays comes up whole (its opacity alone, a fade's time); the rest stay quieter
                val alpha by animateFloatAsState(if (now || !lyrics.synced) 1f else if (past) .38f else .6f, Motion.fade(), label = "line")
                // Each line wraps inside the panel, centred in it
                BasicText(line.text.ifEmpty { "♪" }, style = LYRIC, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillParentMaxWidth().graphicsLayer { this.alpha = alpha })
            }
        }
        lyrics.source?.let {
            Spacer(Modifier.height(PageGrid.LINE_GAP.dp))
            BasicText(it, style = Type.note.copy(textAlign = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(horizontal = MUSIC_LIST_PAD.dp))
        }
    }
}

/** What comes next: the queue from the song that plays on, OK plays one. */
@Composable
private fun QueuePane() {
    val queue = MusicHub.queue
    val at = MusicHub.index
    val list = rememberLazyListState(initialFirstVisibleItemIndex = at.coerceAtLeast(0))
    CompositionLocalProvider(LocalBringIntoViewSpec provides rememberListPivot(96.dp, list = list)) {
        LazyColumn(state = list, modifier = Modifier.fillMaxSize().panelFade(list),
            contentPadding = PaddingValues(horizontal = MUSIC_LIST_PAD.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp)) {
            itemsIndexed(queue, key = { index, song -> "${song.id}#$index" }) { index, song ->
                SongLine(song, null, Modifier, showCover = true, onClick = { MusicHub.skipTo(index) })
            }
        }
    }
}
