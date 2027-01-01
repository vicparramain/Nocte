package com.nocte.tv.ui

import android.os.SystemClock
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import com.nocte.tv.NocteApp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.music.Episode
import com.nocte.tv.music.MusicHub
import com.nocte.tv.music.Podcast
import com.nocte.tv.music.PodcastStore
import com.nocte.tv.player.PlayerTime
import com.nocte.tv.ui.look.BrisaGround
import com.nocte.tv.ui.look.HINT_H
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.KeyHint
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.MarkSize
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Tag
import com.nocte.tv.ui.look.VideoClock
import com.nocte.tv.ui.look.VideoFacts
import com.nocte.tv.ui.look.VideoGrid
import com.nocte.tv.ui.look.VideoLine
import com.nocte.tv.ui.look.VideoTimeline
import com.nocte.tv.ui.look.VideoTimes
import com.nocte.tv.ui.look.VideoTitle
import com.nocte.tv.ui.look.screenNight
import com.nocte.tv.ui.look.videoShade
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
/** How the night a video comes out of gives way to it. */
private const val NIGHT_MS = 300

/**
 * A YouTube pódcast's episode watched (the household's wish of 10 December 2026: "suelo escucharlos y verlos en YouTube"),
 * over the screen it was opened from, with a trailer's keys and the player's places (Brisa's board 23): while it loads, its
 * words, its bar where it was left and Nocte's wait, on the night the video comes out of; then the video, its controls for
 * 4 s after a key (the clock and when it ends, the episode's name and its show, the bar and its times, the keys' hint), none
 * of them moving as it begins. One that cannot be opened says so with Reintentar ([EpisodeVideoFailed]). OK pauses and
 * plays, Left and Right step 10 s, Back goes back. Its place is kept as its sound's (PodcastStore: every 15 s,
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
    /** Each time its streams are asked for: as it opens, and at Reintentar. */
    var attempt by remember { mutableIntStateOf(0) }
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
    // Its streams, as a trailer's (the tallest picture up to 1080 lines and its sound), from where it starts, or after
    // Reintentar from where it had got to
    LaunchedEffect(attempt) {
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
        player.setMediaSource(YouTubeMedia.source(app.http, chosen), position.coerceAtLeast(0L))
        player.prepare()
        player.playWhenReady = true
        Out.i("podcasts: an episode's video on${if (ask.startAt > 0) ", where it was left" else ""}")
    }
    // Where it is, twice a second while the controls may show, the clock with it; its place kept every 15 s it plays
    LaunchedEffect(player) {
        var kept = SystemClock.uptimeMillis()
        while (true) {
            if (started) position = player.currentPosition.coerceAtLeast(0L)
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
    // The keys are the video's; Reintentar's while it could not be opened
    LaunchedEffect(failed) {
        if (failed) return@LaunchedEffect
        awaitFrame()
        runCatching { root.requestFocus() }
    }

    fun touched() {
        lastKey = SystemClock.uptimeMillis()
        hidden = false
    }

    val controls by animateFloatAsState(if (!failed && !hidden) 1f else 0f, Motion.fade(), label = "controls")
    val night by animateFloatAsState(if (started) 0f else 1f, Motion.fade(NIGHT_MS), label = "night")
    val shown by remember { derivedStateOf { controls > .01f } }
    Box(Modifier
        .fillMaxSize()
        .screenNight()
        .focusRequester(root)
        .focusable()
        .onPreviewKeyEvent { event ->
            // Back's release too: the screen under it would take it as its own Back once this is gone
            if (event.key == Key.Back || event.key == Key.Escape) {
                if (event.type == KeyEventType.KeyDown) leave()
                return@onPreviewKeyEvent true
            }
            if (failed || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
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
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = night }.screenNight())
        if (shown) {
            EpisodeVideoControls(ask, waiting = !started, paused, { position }, { duration }, { now }, Modifier.graphicsLayer {
                alpha = controls
                compositingStrategy = CompositingStrategy.ModulateAlpha
            })
        }
        EpisodeVideoWait(!failed && (!started || buffering))
        if (failed) EpisodeVideoFailed(onRetry = {
            failed = false
            attempt++
        })
    }
}

/**
 * What stands over an episode's video (Brisa's board 23, the player's pieces): at the top what it is and the clock with when
 * it ends; at the foot its name and its show, its bar with its times and the keys it takes; once [paused], that it is, over
 * the name. As it waits for its first picture ([waiting]), the same in their places, the bar where it was left and what it
 * waits for in the keys' place, so nothing moves as it begins. What moves with the video is read where it is drawn.
 */
@Composable
internal fun EpisodeVideoControls(ask: EpisodeVideoAsk, waiting: Boolean, paused: Boolean, position: () -> Long, duration: () -> Long,
                                  now: () -> Long, modifier: Modifier = Modifier) {
    val clock by remember(now) { derivedStateOf { PlayerTime.clock(now()) } }
    val ends by remember(now, position, duration) {
        derivedStateOf { duration().takeIf { it > 0 }?.let { PlayerTime.endsAt(now(), position(), it) } }
    }
    Box(modifier.fillMaxSize().videoShade()) {
        Tag(stringResource(R.string.podcast_kind), Modifier.offset(VideoGrid.SIDE.dp, VideoGrid.TAG_TOP.dp), icon = Icons.mic, onArt = true)
        VideoClock(clock, ends?.let { stringResource(R.string.player_ends_at, it) })
        Column(Modifier.align(Alignment.BottomStart).padding(start = VideoGrid.SIDE.dp, end = VideoGrid.SIDE.dp, bottom = VideoGrid.FOOT.dp)) {
            if (paused) VideoLine(stringResource(R.string.trailer_paused), Modifier.padding(bottom = VideoGrid.FACTS_GAP.dp), icon = Icons.pause)
            VideoTitle(ask.episode.title)
            VideoFacts(ask.podcast.title, Modifier.padding(top = VideoGrid.FACTS_GAP.dp))
            VideoTimeline({ duration().let { if (it > 0) position().toFloat() / it else 0f } }, Modifier.padding(top = VideoGrid.BAR_GAP.dp))
            VideoTimes({ PlayerTime.of(position()) }, { PlayerTime.left(position(), duration()) }, Modifier.padding(top = VideoGrid.TIMES_GAP.dp))
            Spacer(Modifier.height(VideoGrid.GROUP_GAP.dp))
            Box(Modifier.height(HINT_H.dp), contentAlignment = Alignment.CenterStart) {
                if (waiting) VideoLine(stringResource(R.string.video_loading)) else KeyHint(stringResource(if (paused) R.string.trailer_hint_paused else R.string.trailer_hint))
            }
        }
    }
}

/** Nocte's wait in the video's middle, white over it: its first picture on its way, or a wait once it plays (a seek, the network). */
@Composable
internal fun EpisodeVideoWait(waiting: Boolean) =
    LoadingMark(waiting, Modifier.fillMaxSize(), MarkSize.LARGE, halo = Look.Player.knobShadow)

/** An episode's video that could not be opened (board 28), on the page's ground: what did not come, and Reintentar with the focus. */
@Composable
internal fun EpisodeVideoFailed(onRetry: () -> Unit) {
    val retry = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { retry.requestFocus() }
    }
    Box(Modifier.fillMaxSize()) {
        BrisaGround()
        MusicFailed(stringResource(R.string.video_failed), onRetry, Modifier.align(Alignment.Center), Modifier.focusRequester(retry))
    }
}
