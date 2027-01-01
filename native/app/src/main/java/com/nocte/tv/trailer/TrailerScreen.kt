package com.nocte.tv.trailer

import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.glass
import com.nocte.tv.ui.look.PANEL_RADIUS
import com.nocte.tv.ui.look.NothingState
import android.os.SystemClock
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.nocte.tv.NocteApp
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.player.PlayerLogo
import com.nocte.tv.player.PlayerTime
import com.nocte.tv.player.WaitName
import com.nocte.tv.player.WaitScreen
import com.nocte.tv.ui.look.BUTTON_H
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.KeyHint
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.Tag
import com.nocte.tv.ui.look.VideoClock
import com.nocte.tv.ui.look.VideoGrid
import com.nocte.tv.ui.look.VideoLine
import com.nocte.tv.ui.look.VideoTimeline
import com.nocte.tv.ui.look.VideoTimes
import com.nocte.tv.ui.look.videoGround
import com.nocte.tv.ui.look.videoShade
import com.nocte.tv.youtube.Unplayable
import com.nocte.tv.youtube.YouTubeMedia
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay

/** What opens a trailer over whatever shows: MainActivity's; nothing where no activity stands behind (the shots). */
val LocalTrailers = staticCompositionLocalOf<(TrailerAsk) -> Unit> { {} }

/** How long the controls stay after the last key while the trailer plays, and the steps of Left and Right. */
private const val CONTROLS_MS = 4000L
private const val STEP_MS = 10_000L
/** How long a trailer that could not be opened says so before the screen goes back. */
private const val FAILED_HOLD_MS = 2600L

/**
 * A title's trailer over the screen it was opened from (the household's wish of 8 December 2026; Kodyfin's Trailers),
 * dark in every mode: while it loads, the player's wait with its logo and "Preparando el tráiler…"; then the video, with
 * the controls for 4 s after a key, the player's (what it is, the clock, the logo, the bar and its times, the keys' hint).
 * OK pauses and plays, Left and Right step 10 s, Back goes back to where it was opened, and it closes by itself at its
 * end. It plays in Media3 as it is: no display mode switched for a trailer (no HDMI resync before two minutes of
 * picture), nothing reported to Jellyfin or anyone, and music that played stops for it (its own audio focus).
 */
@OptIn(UnstableApi::class)
@Composable
fun TrailerScreen(ask: TrailerAsk, onClose: () -> Unit) {
    val context = LocalContext.current
    val app = NocteApp.of(context)
    val root = remember { FocusRequester() }
    var current by remember { mutableStateOf<TrailerStream?>(null) }
    val failedRefs = remember { mutableStateListOf<TrailerRef>() }
    var failure by remember { mutableStateOf<NoTrailer?>(null) }
    var started by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var lastKey by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    var hidden by remember { mutableStateOf(false) }

    val player = remember {
        ExoPlayer.Builder(context)
            // Jellyfin's FFmpeg decoder for a local trailer's sound the device cannot decode
            .setRenderersFactory(DefaultRenderersFactory(context).setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON))
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            .build().apply {
                // A trailer never switches the display's mode: a 24p trailer plays at the screen's rate, with no resync
                videoChangeFrameRateStrategy = C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS
            }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                started = true
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                paused = !player.playWhenReady
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_ENDED) onClose()
            }

            override fun onPlayerError(error: PlaybackException) {
                Out.failure("trailer: playback failed", error)
                // The next of the title's trailers, if any; a stream that plays no more goes on as none
                current?.ref?.let { failedRefs.add(it) } ?: run { failure = NoTrailer(none = false, why = Unplayable.FAILED) }
                started = false
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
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
    // The title's trailers in order: the first that can be had, the next after one that fails in the player
    LaunchedEffect(failedRefs.size) {
        val stream = try {
            TrailerKeeper.stream(context, ask, failedRefs.toSet())
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoTrailer) {
            failure = e
            return@LaunchedEffect
        } catch (e: Exception) {
            Out.failure("trailer: not resolved", e)
            failure = NoTrailer(none = false, why = Unplayable.FAILED)
            return@LaunchedEffect
        }
        current = stream
        val source = when (stream) {
            is TrailerStream.Tube -> YouTubeMedia.source(app.http, stream.chosen)
            is TrailerStream.File -> ProgressiveMediaSource.Factory(OkHttpDataSource.Factory(app.http)
                .setDefaultRequestProperties(stream.headers)).createMediaSource(MediaItem.fromUri(stream.url))
        }
        player.setMediaSource(source)
        player.prepare()
        player.playWhenReady = true
        Out.i("trailer: playing (${if (stream is TrailerStream.File) "local" else "youtube"})")
    }
    LaunchedEffect(failure) {
        if (failure == null) return@LaunchedEffect
        delay(FAILED_HOLD_MS)
        onClose()
    }
    // Where it is, twice a second while the controls may show; the clock with it
    LaunchedEffect(player) {
        while (true) {
            position = player.currentPosition.coerceAtLeast(0L)
            duration = player.duration.takeIf { it != C.TIME_UNSET }?.coerceAtLeast(0L) ?: 0L
            now = System.currentTimeMillis()
            hidden = started && !paused && SystemClock.uptimeMillis() - lastKey > CONTROLS_MS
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

    val controls = animateFloatAsState(if (started && !hidden) 1f else 0f, Motion.fade(), label = "controls")
    val cover = animateFloatAsState(if (started) 0f else 1f, Motion.fade(), label = "cover")
    val controlsShown by remember { derivedStateOf { controls.value > .01f } }
    val coverShown by remember { derivedStateOf { cover.value > .01f } }
    Box(Modifier
        .fillMaxSize()
        .videoGround()
        .focusRequester(root)
        .focusable()
        .onPreviewKeyEvent { event ->
            // Back's release too: the activity would take it as its own Back (the player's, Inicio's) once this is gone
            if (event.key == Key.Back || event.key == Key.Escape) {
                if (event.type == KeyEventType.KeyDown) onClose()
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
        // A wait once it plays (a seek, the network): the player's mark over the picture, after 400 ms of it (PlayerWait.kt)
        WaitScreen(started && buffering, { 0f }) {}
        if (coverShown) {
            TrailerCover(ask, failure, Modifier.fillMaxSize().graphicsLayer {
                alpha = cover.value
                compositingStrategy = CompositingStrategy.ModulateAlpha
            })
        }
        if (controlsShown) {
            TrailerControls(ask, current?.ref, paused, { position }, { duration }, { now }, Modifier.fillMaxSize().graphicsLayer {
                alpha = controls.value
                compositingStrategy = CompositingStrategy.ModulateAlpha
            })
        }
    }
}

/**
 * While the trailer loads: the player's own wait ([WaitScreen]), black, with the title's logo or its name in the middle,
 * what it does under it and the moon; and where none could be opened, what is so (board 28), where the household can read it
 * until the screen goes back.
 */
@Composable
internal fun TrailerCover(ask: TrailerAsk, failure: NoTrailer?, modifier: Modifier) {
    if (failure == null) WaitScreen(true, { 1f }, modifier) {
        WaitName(ask.logo, ask.name, stringResource(if (ask.shared) R.string.trailer_shared_loading else R.string.trailer_loading))
    } else Box(modifier.videoGround(), contentAlignment = Alignment.Center) {
        // On the player's black in every look: the kit's panel keeps the state's words in the look's tones
        Box(Modifier.glass(PANEL_RADIUS.dp).padding(Space.S40.dp)) {
            NothingState(if (ask.shared) Icons.phone else Icons.clap, when {
                ask.shared -> stringResource(R.string.trailer_shared_failed)
                failure.none -> stringResource(R.string.trailer_none, ask.name)
                else -> stringResource(R.string.trailer_failed)
            }, line = stringResource(R.string.trailer_going_back))
        }
    }
}

/**
 * "Tráiler · En español" with its clapperboard: what plays, in which language where it is known; a video a phone shared,
 * "Desde el móvil" with the phone. The tag over a video (board 23).
 */
@Composable
private fun TrailerTag(ref: TrailerRef?, shared: Boolean, modifier: Modifier) {
    if (shared) {
        Tag(stringResource(R.string.trailer_shared_eyebrow), modifier, Icons.phone, onArt = true)
        return
    }
    val language = ref?.let { Trailers.spanish(it) }
    val words = listOfNotNull(stringResource(R.string.trailer_eyebrow),
        when {
            ref is TrailerRef.Local -> stringResource(R.string.trailer_in_nocte)
            language == true -> stringResource(R.string.trailer_spanish)
            language == false -> stringResource(R.string.trailer_english)
            else -> null
        }).joinToString(" · ")
    Tag(words, modifier, Icons.clap, onArt = true)
}

/**
 * The controls over the trailer, the player's own places (board 23): at the top what it is and the time; at the foot the
 * title's logo, the bar with its times and, where the player's buttons stand, the keys. [position], [duration] and [now]
 * are read where they draw.
 */
@Composable
internal fun TrailerControls(ask: TrailerAsk, ref: TrailerRef?, paused: Boolean, position: () -> Long, duration: () -> Long,
                             now: () -> Long, modifier: Modifier) {
    Box(modifier.videoShade()) {
        TrailerTag(ref, ask.shared, Modifier.padding(start = VideoGrid.SIDE.dp, top = VideoGrid.TAG_TOP.dp))
        val time by remember { derivedStateOf { PlayerTime.clock(now()) } }
        val ends by remember { derivedStateOf { if (duration() > 0) PlayerTime.endsAt(now(), position(), duration()) else null } }
        VideoClock(time, ends?.let { stringResource(R.string.player_ends_at, it) })
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()
            .padding(start = VideoGrid.SIDE.dp, end = VideoGrid.SIDE.dp, bottom = VideoGrid.FOOT.dp)) {
            PlayerLogo(ask.logo, ask.name, LOGO_W, LOGO_H)
            VideoTimeline({ if (duration() > 0) position().toFloat() / duration() else 0f }, Modifier.padding(top = VideoGrid.BAR_GAP.dp))
            VideoTimes({ PlayerTime.of(position()) }, { PlayerTime.left(position(), duration()) },
                Modifier.padding(top = VideoGrid.TIMES_GAP.dp)) { if (paused) VideoLine(stringResource(R.string.trailer_paused), icon = Icons.pause) }
            Box(Modifier.padding(top = VideoGrid.GROUP_GAP.dp).height(BUTTON_H.dp), contentAlignment = Alignment.BottomStart) {
                KeyHint(stringResource(if (paused) R.string.trailer_hint_paused else R.string.trailer_hint))
            }
        }
    }
}

/** The title's logo over its trailer, the player's own size. */
private const val LOGO_W = 420
private const val LOGO_H = 80
