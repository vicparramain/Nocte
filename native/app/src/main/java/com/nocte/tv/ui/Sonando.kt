package com.nocte.tv.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import com.nocte.tv.ui.look.CoverFrame
import com.nocte.tv.ui.look.GLASS_RADIUS
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.CoverStrip
import com.nocte.tv.ui.look.GroupButton
import androidx.compose.ui.graphics.vector.ImageVector
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LYRIC_GAP
import com.nocte.tv.ui.look.LYRIC_AT
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.Lyric
import com.nocte.tv.ui.look.LyricLine
import com.nocte.tv.ui.look.LyricRoom
import com.nocte.tv.ui.look.MarkSize
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.MusicGrid
import com.nocte.tv.ui.look.NothingState
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.STATES_TOP
import com.nocte.tv.ui.look.SelectChip
import com.nocte.tv.ui.look.SoundingName
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.cinemaSurface
import com.nocte.tv.ui.look.fadingEdges
import com.nocte.tv.ui.look.rememberFocusGlide
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch

private enum class SonandoPane(val label: Int, val icon: ImageVector) {
    LYRICS(R.string.music_lyrics, MusicIcons.lyrics), QUEUE(R.string.music_queue, Icons.rows)
}

// Sonando ahora's places are the kit's (MusicGrid, board 25): what plays in its column at the left, and beside it, straight
// on the ground, what goes with it
/** A YouTube episode's column (its picture 16:9): wider, so its six controls have their room. */
internal const val SONANDO_WIDE = 520

/**
 * Sonando ahora (board 25): the song (a station's, an episode's their own: ui/MusicaRadio.kt, ui/MusicaPodcast.kt) in its
 * column at the left, its cover's light on the ground round it: its cover, its name with the bars of what plays, its
 * artists and album (each with a page of its own a link: Up from the bar, OK opens it through [onOpen], the music going
 * on), the bar and its times, and Detener, Anterior, Pausa, Siguiente and, signed in, Me gusta; beside it, straight on the
 * ground, the lyrics (synced ones follow the song, the line that plays large) or what comes next (OK plays it). Back goes
 * back where it was opened; the music goes on.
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
 * Sonando ahora's page (a song's, a station's, an episode's), on the scaffold's [Page]: the plain ground with [cover]'s
 * light ([MusicGround], its [seed] where it has no picture); [keys] on every key pressed; the focus on [first] (Pausa) as
 * the page comes. Its column is [SonandoColumn], what goes with it [Beside] it. The rail and the corner's clock are drawn
 * once over every screen, never here.
 */
@Composable
internal fun SonandoCanvas(cover: String?, outside: Boolean, seed: String?, first: FocusRequester, keys: (KeyEvent) -> Boolean,
                           content: @Composable BoxScope.() -> Unit) {
    val covered = LocalCovered.current
    // The focus on [first] (Pausa) as the page comes, and again as what covered it closes
    LaunchedEffect(covered) {
        if (covered) return@LaunchedEffect
        awaitFrame()
        runCatching { first.requestFocus() }
    }
    Page(Modifier.onPreviewKeyEvent { event -> event.type == KeyEventType.KeyDown && keys(event) },
        canvas = { MusicGround(cover, outside, seed) }, shade = false, content = content)
}

/**
 * What plays, at the page's left (board 25): its [picture], [w] by [h], the loader over it while its sound is fetched
 * ([loading]); under it its [name] after its moving bars, in [lines] lines at most, and its [line]; then its [bar] with its
 * times (a station's, that it is live), and its [buttons], one strip ([CoverStrip]): Up from them goes to
 * [up], Right from the last to [right].
 */
@Composable
internal fun SonandoColumn(name: String, loading: Boolean, picture: @Composable BoxScope.() -> Unit, line: @Composable () -> Unit,
                           bar: @Composable () -> Unit, buttons: List<GroupButton>, w: Int = MusicGrid.COVER, h: Int = w, lines: Int = 1,
                           up: FocusRequester? = null, right: FocusRequester? = null) {
    Column(Modifier.offset(GUTTER.dp, MusicGrid.TOP.dp).width(w.dp)) {
        CoverFrame(w, h = h) {
            picture()
            LoadingMark(loading, Modifier.matchParentSize(), MarkSize.LARGE, halo = Look.Player.knobShadow)
        }
        Spacer(Modifier.height(MusicGrid.NAME_GAP.dp))
        SoundingName(name, MusicHub.playing, lines = lines)
        // Clear of the name's feet, for the ring round a link in it
        Spacer(Modifier.height(MusicGrid.LINE_GAP.dp))
        line()
        Spacer(Modifier.height(MusicGrid.BAR_GAP.dp))
        bar()
        Spacer(Modifier.height(MusicGrid.BUTTONS_GAP.dp))
        CoverStrip(buttons, up, right)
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
    SonandoCanvas(song?.cover, outside = false, seed = song?.key, first = playButton, keys = { event ->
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
            NothingState(MusicIcons.note, stringResource(R.string.music_nothing_playing), Modifier.offset(GUTTER.dp, STATES_TOP.dp))
            return@SonandoCanvas
        }
        // Its artists and album under its name: those with a page of their own open it (the household's "entrar al artista")
        val parts = remember(song) { songParts(song) { view -> open(view) } }
        SonandoColumn(song.title, MusicHub.loading, picture = {
            MusicCover(song.cover, PAGE_COVER_ASK, Modifier.matchParentSize(), seed = song.key)
        }, line = {
            if (MusicHub.songFailed) BasicText(stringResource(R.string.music_failed), style = Type.cardLine, maxLines = 1, overflow = TextOverflow.Ellipsis)
            else LinkLine(parts, MusicGrid.COVER, linkFocus, onFirst = { linkThere = it })
        }, bar = {
            // Left and Right on it go back and on, Up to the first name that opens a page (the artist's, where they have
            // one), Down to Pausa
            MusicBar(time, bar, up = linkFocus.takeIf { linkThere }, down = playButton)
        }, up = bar, buttons = listOfNotNull(
            // Detener, Anterior, Pausa, Siguiente and Me gusta, Pausa in the middle. Pausa is one button for Pausa and Reproducir, as the video
            // player's, so nothing moves as it pauses. Up from any of them goes to the bar.
            GroupButton(MusicIcons.stop, stringResource(R.string.music_stop)) {
                MusicHub.stop()
                onBack()
            },
            GroupButton(MusicIcons.previous, stringResource(R.string.music_previous)) { MusicHub.previous() },
            pauseButton(MusicHub.on, playButton),
            GroupButton(Icons.skip, stringResource(R.string.music_next)) { MusicHub.next() },
            // Me gusta last, signed in alone; there while the account is still being read, so nothing moves as it comes
            likeButton(song.id).takeIf { MusicLikes.account != false },
        ))
        // Beside it, Letra and A continuación, a choice of two (SelectChip), each focused shows its pane; Left from the
        // first goes back to Pausa
        Beside({
            Row(horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp)) {
                SonandoPane.entries.forEachIndexed { index, each ->
                    SelectChip(stringResource(each.label), on = each == pane, tab = true, onClick = { pane = each },
                        modifier = if (index == 0) Modifier.focusProperties { left = playButton } else Modifier,
                        onFocused = { if (it) pane = each }, icon = each.icon)
                }
            }
        }) {
            when (pane) {
                SonandoPane.LYRICS -> LyricsPane(lyrics, lyricsHeard, time)
                SonandoPane.QUEUE -> QueuePane()
            }
        }
        SayLikes()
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

/** Pausa, or Reproducir where it is not [on]: one button for both, a song's, a station's and an episode's, the page's first focus. */
@Composable
internal fun pauseButton(on: Boolean, focus: FocusRequester): GroupButton =
    GroupButton(if (on) Icons.pause else Icons.play, stringResource(if (on) R.string.music_pause else R.string.music_play),
        Modifier.focusRequester(focus)) { MusicHub.toggle() }

/**
 * Me gusta (YouTube Music's, music/MusicLikes.kt): the heart, full while the song is in «Canciones que te gustan»; OK puts it
 * there or takes it out at once.
 */
@Composable
private fun likeButton(id: String): GroupButton {
    val context = LocalContext.current
    val liked = MusicLikes.liked(id)
    return GroupButton(if (liked) Icons.heartFull else Icons.heart, stringResource(if (liked) R.string.music_like_given else R.string.music_like_add),
        on = liked) { if (MusicLikes.account == true) MusicLikes.toggle(context, id) }
}

/**
 * The line that says YouTube Music did not take a Me gusta: the note at the screen's foot, every screen's
 * ([CardMenus.say]), gone by itself.
 */
@Composable
private fun SayLikes() {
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
 * The lyrics, straight on the ground, in the middle of their column (the kit's [LyricLine]): synced ones line by line, the one
 * that plays large and always in the same place, the middle of the screen, those sung going up from it and those to come under
 * it as the song goes (the song moves them: the household's way to sing along; at once with Menos animaciones); plain ones
 * whole, Up and Down along them in the app's glide, in a row's
 * light while they have the focus. While they are asked ([heard] not yet), the loading mark; where there are none, a
 * sentence. Whose they are under their last line.
 */
@Composable
private fun LyricsPane(lyrics: Lyrics?, heard: Boolean, time: MusicTime) {
    if (lyrics == null) {
        val at = Modifier.padding(top = LYRICS_TOP.dp)
        if (heard) NothingState(MusicIcons.lyrics, stringResource(R.string.music_no_lyrics_title), at,
            line = stringResource(R.string.music_no_lyrics))
        else LoadingMark(true, Modifier.fillMaxSize())
        return
    }
    val list = rememberLazyListState()
    val room = remember(lyrics) { LyricRoom() }
    // The line that plays, read four times a second: the pane composes again only as the line changes
    val playing by remember(lyrics, time) {
        derivedStateOf { if (lyrics.synced) Lrc.at(lyrics.lines, time.position) else -1 }
    }
    LaunchedEffect(playing) {
        if (playing < 0) return@LaunchedEffect
        // The lines never change height, so the way there is exact, one of two lines by its middle too; one out of sight (the
        // pane opening mid-song, a jump along the bar) is simply there
        fun line() = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == playing }
        val seen = line()
        if (seen == null) list.scrollToItem(playing)
        val now = seen ?: snapshotFlow { line() }.filterNotNull().first()
        val way = now.offset + now.size / 2f
        if (seen == null || Motion.less) list.scrollBy(way) else list.animateScrollBy(way, Motion.turn())
    }
    val scope = rememberCoroutineScope()
    val p = rememberFocusGlide()
    // Plain lyrics take the focus, and Up and Down go along them; at their top Up goes back to the chips
    val reading = if (lyrics.synced) Modifier else Modifier
        .onFocusChanged { p.focus(it.isFocused) }
        .drawBehind { cinemaSurface(GLASS_RADIUS.dp.toPx(), p.value) }
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                Key.DirectionDown -> {
                    scope.launch { list.animateScrollBy(READ_STEP, Motion.glide()) }
                    true
                }
                Key.DirectionUp -> {
                    if (!list.canScrollBackward) return@onPreviewKeyEvent false
                    scope.launch { list.animateScrollBy(-READ_STEP, Motion.glide()) }
                    true
                }
                else -> false
            }
        }
        .focusable()
    // Synced ones run down to the screen's foot; plain ones stand in a row's light, clear of its foot
    val foot = if (lyrics.synced) 0 else PageGrid.BOTTOM
    // The synced ones' first and last lines reach the middle too
    LazyColumn(state = list, modifier = Modifier.padding(top = LYRICS_TOP.dp, bottom = foot.dp).then(reading).fillMaxSize()
        .fadingEdges(list, LYRICS_FADE.dp),
        contentPadding = PaddingValues(start = LYRICS_SIDE.dp, top = (if (lyrics.synced) LYRIC_AT else LYRICS_SIDE).dp, end = LYRICS_SIDE.dp,
            bottom = (if (lyrics.synced) PageGrid.H / 2 else PageGrid.BOTTOM).dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LYRIC_GAP.dp)) {
        itemsIndexed(lyrics.lines) { index, line ->
            LyricLine(line.text.ifEmpty { "♪" }, when {
                !lyrics.synced -> Lyric.PLAIN
                index == playing -> Lyric.NOW
                index < playing -> Lyric.SUNG
                else -> Lyric.COMING
            }, room, Modifier.fillParentMaxWidth())
        }
        lyrics.source?.let { source ->
            item { BasicText(source, Modifier.padding(top = Space.S16.dp), style = Type.note, maxLines = 1) }
        }
    }
}

/** The lyrics under their chips, how far they fade into their ends, their air at the sides, and a press along plain ones (board pixels). */
private const val LYRICS_TOP = Space.S32
private const val LYRICS_FADE = 140
private const val LYRICS_SIDE = Space.S48
private const val READ_STEP = 240f

/** What comes next: the queue from the song that plays on, OK plays one. */
@Composable
private fun QueuePane() {
    val queue = MusicHub.queue
    val list = rememberLazyListState(initialFirstVisibleItemIndex = MusicHub.index.coerceAtLeast(0))
    BesideList(list, Modifier.padding(top = MUSIC_LIST_TOP.dp)) {
        itemsIndexed(queue, key = { index, song -> "${song.id}#$index" }) { index, song ->
            SongRow(song, null, onClick = { MusicHub.skipTo(index) })
        }
    }
}
