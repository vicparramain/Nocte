package com.nocte.tv.ui

import android.os.SystemClock
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Scale
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.NocteApp
import com.nocte.tv.music.Episode
import com.nocte.tv.music.MusicHub
import com.nocte.tv.music.Podcast
import com.nocte.tv.music.PodcastStore
import com.nocte.tv.player.ClockCapsule
import com.nocte.tv.player.PlayerGrid
import com.nocte.tv.player.TOP_LINE
import com.nocte.tv.player.VideoFoot
import com.nocte.tv.player.EDGE
import com.nocte.tv.player.PlayerTime
import com.nocte.tv.player.VideoEyebrow
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.MadeCover
import com.nocte.tv.ui.look.MadeCoverArt
import com.nocte.tv.ui.look.MarkSize
import com.nocte.tv.ui.look.PlayerStyles
import com.nocte.tv.youtube.YouTube
import com.nocte.tv.youtube.YouTubeMedia
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay

/** What opens a pódcast's episode's video over whatever shows: MainActivity's; nothing where no activity stands behind (the shots). */
val LocalEpisodeVideo = staticCompositionLocalOf<(EpisodeVideoAsk) -> Unit> { {} }

/**
 * A YouTube pódcast's episode to watch: its show, the episode, where it starts (ms), and whether its sound plays on from
 * where the video is left once it closes ([resumeSound]: it played as Ver vídeo was pressed).
 */
data class EpisodeVideoAsk(val podcast: Podcast, val episode: Episode, val startAt: Long, val resumeSound: Boolean) {
    companion object {
        /**
         * [episode] of [podcast] watched: where its sound plays now, from there (the sound going on from the video's place
         * after it), else from where it was left (Nocte's place, else YouTube's).
         */
        fun of(podcast: Podcast, episode: Episode): EpisodeVideoAsk {
            val now = MusicHub.episode
            val same = now != null && now.podcast.id == podcast.id && now.episode.id == episode.id && !MusicHub.episodeFailed
            return if (same) EpisodeVideoAsk(podcast, episode, MusicHub.position(), resumeSound = MusicHub.playing || MusicHub.wantsPlay)
            else EpisodeVideoAsk(podcast, episode, PodcastStore.startAt(podcast.id, episode), resumeSound = false)
        }
    }
}

/** How long the controls stay after the last key while it plays, Left's and Right's steps, and how often its place is kept. */
private const val CONTROLS_MS = 4000L
private const val STEP_MS = 10_000L
private const val KEEP_MS = 15_000L
/** How long a video that could not be opened says so before the screen goes back. */
private const val FAILED_HOLD_MS = 2600L

/**
 * A YouTube pódcast's episode watched (the household's wish of 10 December 2026: "suelo escucharlos y verlos en YouTube"),
 * over the screen it was opened from and dark in every mode, with a trailer's places and keys (trailer/TrailerScreen.kt):
 * while it loads, the episode's picture dimmed with its name and "Preparando el vídeo…"; then the video, with the controls
 * for 4 s after a key (PÓDCAST and its show, the clock, the episode's name, the bar and its times, the keys' hint). OK
 * pauses and plays, Left and Right step 10 s, Back goes back. Its place is kept as its sound's (PodcastStore: every 15 s,
 * as it pauses and as it closes), so either goes on where the other was left; opened from Sonando ahora while the sound
 * played, the sound goes on from there as it closes. Seen to its end, it counts as heard and goes back. It plays in
 * Media3 as a trailer does (no display mode switched), and nothing is written to YouTube.
 */
@OptIn(UnstableApi::class)
@Composable
fun EpisodeVideoScreen(ask: EpisodeVideoAsk, onClose: () -> Unit) {
    val context = LocalContext.current
    val app = NocteApp.of(context)
    val root = remember { FocusRequester() }
    var failed by remember { mutableStateOf(false) }
    var started by remember { mutableStateOf(false) }
    // It showed a picture once: its place counts from then on
    var played by remember { mutableStateOf(false) }
    var left by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(ask.startAt) }
    var duration by remember { mutableLongStateOf((ask.episode.seconds ?: 0) * 1000L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var lastKey by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    var hidden by remember { mutableStateOf(false) }
    val close by rememberUpdatedState(onClose)

    val player = remember {
        ExoPlayer.Builder(context)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            .build().apply {
                // As a trailer: the display's mode is never switched
                videoChangeFrameRateStrategy = C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS
            }
    }

    /** Its place kept as its sound's ([ended]: seen to its end), once it has shown a picture. */
    fun keep(ended: Boolean) {
        if (!played) return
        val length = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: duration
        val at = if (ended) length else player.currentPosition
        if (at > 0) PodcastStore.note(context, ask.podcast.id, ask.episode.id, at, length)
    }

    /** Back, a failure or its end: its place kept, and its sound on from there where it played as the video opened. */
    fun leave(ended: Boolean = false) {
        if (left) return
        left = true
        keep(ended)
        val sound = MusicHub.episode
        if (played && sound != null && sound.podcast.id == ask.podcast.id && sound.episode.id == ask.episode.id) {
            MusicHub.seekTo(if (ended) Long.MAX_VALUE else player.currentPosition)
            if (ask.resumeSound && !ended) MusicHub.resume()
        }
        close()
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                started = true
                played = true
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                paused = !player.playWhenReady
                // Paused (OK, or Nocte left): its place, as the sound keeps its own
                if (!isPlaying && !player.playWhenReady) keep(false)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_ENDED) leave(ended = true)
            }

            override fun onPlayerError(error: PlaybackException) {
                Out.failure("podcasts: an episode's video failed", error)
                keep(false)
                failed = true
                started = false
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            // Gone without Back (Home, a reminder's Ver ahora): its place still kept
            if (!left) keep(false)
            player.release()
        }
    }
    // Leaving Nocte (another app, the TV asleep) pauses it, as the player does
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val watcher = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) player.pause() }
        lifecycle.addObserver(watcher)
        onDispose { lifecycle.removeObserver(watcher) }
    }
    // Its streams, as a trailer's (the tallest picture up to 1080 lines and its sound), from where it starts
    LaunchedEffect(Unit) {
        val id = ask.episode.video
        val chosen = try {
            if (id == null) throw IllegalStateException("no video")
            YouTube.streams(app.http, id, picture = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Out.i("podcasts: an episode's video not found (${e.javaClass.simpleName})")
            failed = true
            return@LaunchedEffect
        }
        player.setMediaSource(YouTubeMedia.source(app.http, chosen), ask.startAt.coerceAtLeast(0L))
        player.prepare()
        player.playWhenReady = true
        Out.i("podcasts: an episode's video on${if (ask.startAt > 0) ", where it was left" else ""}")
    }
    LaunchedEffect(failed) {
        if (!failed) return@LaunchedEffect
        delay(FAILED_HOLD_MS)
        leave()
    }
    // Where it is, twice a second while the controls may show, the clock with it; its place kept every 15 s it plays
    LaunchedEffect(player) {
        var kept = SystemClock.uptimeMillis()
        while (true) {
            position = player.currentPosition.coerceAtLeast(0L)
            player.duration.takeIf { it != C.TIME_UNSET && it > 0 }?.let { duration = it }
            now = System.currentTimeMillis()
            hidden = started && !paused && SystemClock.uptimeMillis() - lastKey > CONTROLS_MS
            if (player.isPlaying && SystemClock.uptimeMillis() - kept >= KEEP_MS) {
                keep(false)
                kept = SystemClock.uptimeMillis()
            }
            delay(500)
        }
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { root.requestFocus() }
    }

    fun touched() {
        lastKey = SystemClock.uptimeMillis()
        hidden = false
    }

    val controls by animateFloatAsState(if (started && !hidden) 1f else 0f, tween(220), label = "controls")
    val cover by animateFloatAsState(if (started) 0f else 1f, tween(300), label = "cover")
    Box(Modifier
        .fillMaxSize()
        .background(Look.Player.night)
        .focusRequester(root)
        .focusable()
        .onPreviewKeyEvent { event ->
            // Back's release too: the screen under it would take it as its own Back once this is gone
            if (event.key == Key.Back || event.key == Key.Escape) {
                if (event.type == KeyEventType.KeyDown) leave()
                return@onPreviewKeyEvent true
            }
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            touched()
            if (!started) return@onPreviewKeyEvent true
            when (event.key) {
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.MediaPlayPause, Key.Spacebar -> {
                    player.playWhenReady = !player.playWhenReady
                    paused = !player.playWhenReady
                }
                Key.MediaPlay -> player.playWhenReady = true
                Key.MediaPause -> player.playWhenReady = false
                Key.DirectionLeft, Key.MediaRewind -> player.seekTo((player.currentPosition - STEP_MS).coerceAtLeast(0L))
                Key.DirectionRight, Key.MediaFastForward -> {
                    val end = player.duration.takeIf { it != C.TIME_UNSET } ?: Long.MAX_VALUE
                    player.seekTo((player.currentPosition + STEP_MS).coerceAtMost((end - 1000).coerceAtLeast(0L)))
                }
                else -> Unit
            }
            position = player.currentPosition.coerceAtLeast(0L)
            true
        }
    ) {
        AndroidView(factory = { viewContext ->
            PlayerView(viewContext).apply {
                useController = false
                setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                keepScreenOn = true
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                this.player = player
            }
        }, modifier = Modifier.fillMaxSize())
        // A wait once it plays (a seek, the network): the player's mark over the picture
        LoadingMark(started && buffering, Modifier.fillMaxSize(), MarkSize.LARGE, Look.Dark.text, halo = Look.Player.knobShadow)
        if (cover > 0.01f) {
            EpisodeVideoCover(ask, failed, Modifier.fillMaxSize().graphicsLayer {
                alpha = cover
                compositingStrategy = CompositingStrategy.ModulateAlpha
            })
        }
        if (controls > 0.01f) {
            EpisodeVideoControls(ask, paused, position, duration, now, Modifier.fillMaxSize().graphicsLayer {
                alpha = controls
                compositingStrategy = CompositingStrategy.ModulateAlpha
            })
        }
    }
}

/**
 * While the video loads, or when it could not be opened: the episode's picture dimmed, its name and what happens. With no
 * picture of it, or one that would not load, the kit's own cover in the show's tone ([MadeCoverArt]): never a dark void.
 */
@Composable
internal fun EpisodeVideoCover(ask: EpisodeVideoAsk, failed: Boolean, modifier: Modifier) {
    val context = LocalPlatformContext.current
    Box(modifier.background(Look.Player.night)) {
        val url = ask.episode.cover ?: ask.podcast.cover
        var broken by remember(url) { mutableStateOf(false) }
        if (url == null || broken) {
            // The episode's words are its own, over it: the tone alone, the show's wherever it shows, deep and shaded at its
            // foot already, so nothing dims it more
            MadeCoverArt(remember(ask.podcast.key) { MadeCover(null, null, ask.podcast.key) }, Modifier.fillMaxSize())
        } else {
            val request = remember(url) { ImageRequest.Builder(context).data(url).size(1280, 720).scale(Scale.FILL).build() }
            AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = .42f }, onError = { broken = true })
            // Flat, as it fades away over the video's first frames
            Box(Modifier.fillMaxSize().background(Look.Player.recapDim.last()))
        }
        LoadingMark(!failed, Modifier.fillMaxSize(), MarkSize.LARGE, Look.Dark.text, halo = Look.Player.knobShadow)
        EpisodeEyebrow(ask, Modifier.offset(EDGE.dp, COVER_EYEBROW_TOP.dp))
        BasicText(ask.episode.title, style = PlayerStyles.name, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.offset(EDGE.dp, (COVER_EYEBROW_TOP + TOP_LINE + PlayerGrid.NEAR).dp).width(PlayerGrid.NAME_W.dp))
        BasicText(stringResource(if (failed) R.string.video_failed else R.string.video_loading), style = PlayerStyles.playingNote,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.offset(EDGE.dp, PlayerGrid.COVER_NOTE_TOP.dp).width(PlayerGrid.WORDS_W.dp))
    }
}

/** "Pódcast · <its show>" with the pódcasts' mic: what plays, Nocte's label over the video ([VideoEyebrow]). */
@Composable
private fun EpisodeEyebrow(ask: EpisodeVideoAsk, modifier: Modifier) {
    val words = listOf(stringResource(R.string.podcast_kind), ask.podcast.title).filter { it.isNotEmpty() }.joinToString(" · ")
    VideoEyebrow(words, modifier.widthIn(max = PlayerGrid.NAME_W.dp), icon = Icons.mic)
}

/**
 * The controls over the video (a trailer's places, the player's: its margins, the clock as words top right, the keys in
 * their hint): what it is, the clock, the episode's name, the bar with its playhead and the times. Its shades are baked.
 */
@Composable
private fun EpisodeVideoControls(ask: EpisodeVideoAsk, paused: Boolean, position: Long, duration: Long, now: Long,
                                 modifier: Modifier) {
    VideoFoot(paused, position, duration, stringResource(R.string.trailer_hint), modifier) {
        EpisodeEyebrow(ask, Modifier.offset(EDGE.dp, PlayerGrid.TOP.dp))
        ClockCapsule(Modifier.align(Alignment.TopEnd)) {
            BasicText(PlayerTime.clock(now), style = CLOCK, maxLines = 1)
        }
        // Its name over the paused line, its last line where a trailer's logo ends
        Box(Modifier.offset(EDGE.dp, (PlayerGrid.PAUSED_TOP - PlayerGrid.TIGHT - NAME_H).dp).width(PlayerGrid.NAME_W.dp)
            .height(NAME_H.dp), contentAlignment = Alignment.BottomStart) {
            BasicText(ask.episode.title, style = PlayerStyles.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The clock top right, brighter as Inicio's time. */
private val CLOCK = PlayerStyles.clock.copy(color = Look.Dark.text, shadow = Cinema.shadow)

/** The cover's eyebrow, the name under it; the controls' name's box, two lines of it, over the paused line. */
private const val COVER_EYEBROW_TOP = 600
private const val NAME_H = 224
