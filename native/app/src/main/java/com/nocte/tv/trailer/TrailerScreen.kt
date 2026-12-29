package com.nocte.tv.trailer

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
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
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
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Scale
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.NocteApp
import com.nocte.tv.player.ClockCapsule
import com.nocte.tv.player.EDGE
import com.nocte.tv.player.PlayerGrid
import com.nocte.tv.player.PlayerLogo
import com.nocte.tv.player.PlayerTime
import com.nocte.tv.player.TOP_LINE
import com.nocte.tv.player.VideoEyebrow
import com.nocte.tv.player.VideoFoot
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.LoadingMark
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.MarkSize
import com.nocte.tv.ui.look.PlayerStyles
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
 * dark in every mode: while it loads, the title's backdrop dimmed with its logo and "Preparando el tráiler…"; then the
 * video, with the controls for 4 s after a key (what it is, the clock, the logo, the bar and its times, the keys' hint).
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

    val controls by animateFloatAsState(if (started && !hidden) 1f else 0f, tween(220), label = "controls")
    val cover by animateFloatAsState(if (started) 0f else 1f, tween(300), label = "cover")
    Box(Modifier
        .fillMaxSize()
        .background(Look.Player.night)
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
        LoadingMark(started && buffering, Modifier.fillMaxSize(), MarkSize.LARGE, Look.Dark.text, halo = Look.Player.knobShadow)
        if (cover > 0.01f) {
            TrailerCover(ask, failure, Modifier.fillMaxSize().graphicsLayer {
                alpha = cover
                compositingStrategy = CompositingStrategy.ModulateAlpha
            })
        }
        if (controls > 0.01f) {
            TrailerControls(ask, current?.ref, paused, position, duration, now, Modifier.fillMaxSize().graphicsLayer {
                alpha = controls
                compositingStrategy = CompositingStrategy.ModulateAlpha
            })
        }
    }
}

/** While the trailer loads, or when none could be opened: the title's backdrop dimmed, its logo and what happens. */
@Composable
internal fun TrailerCover(ask: TrailerAsk, failure: NoTrailer?, modifier: Modifier) {
    val context = LocalPlatformContext.current
    Box(modifier.background(Look.Player.night)) {
        ask.backdrop?.let { url ->
            val request = remember(url) { ImageRequest.Builder(context).data(url).size(1280, 720).scale(Scale.FILL).build() }
            AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = .42f })
        }
        // Flat, as it fades away over the video's first frames
        Box(Modifier.fillMaxSize().background(Look.Player.recapDim.last()))
        // The player's wait: the loading mark, large and light, in the picture's middle (player/PlayerWait.kt)
        LoadingMark(failure == null, Modifier.fillMaxSize(), MarkSize.LARGE, Look.Dark.text, halo = Look.Player.knobShadow)
        TrailerLine(null, ask.shared, Modifier.offset(EDGE.dp, COVER_LINE_TOP.dp))
        PlayerLogo(ask.logo, ask.name, 480, 110, Modifier.offset(EDGE.dp, (COVER_LINE_TOP + TOP_LINE + PlayerGrid.NEAR).dp))
        val words = when {
            failure == null -> stringResource(if (ask.shared) R.string.trailer_shared_loading else R.string.trailer_loading)
            ask.shared -> stringResource(R.string.trailer_shared_failed)
            failure.none -> stringResource(R.string.trailer_none, ask.name)
            else -> stringResource(R.string.trailer_failed)
        }
        BasicText(words, style = PlayerStyles.playingNote, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.offset(EDGE.dp, PlayerGrid.COVER_NOTE_TOP.dp).width(PlayerGrid.WORDS_W.dp))
    }
}

/**
 * "TRÁILER · EN ESPAÑOL" with its clapperboard: what plays, in which language where it is known; a video a phone shared,
 * "DESDE EL MÓVIL" with the phone. Vesper Home's eyebrow over the video ([VideoEyebrow]).
 */
@Composable
private fun TrailerLine(ref: TrailerRef?, shared: Boolean, modifier: Modifier) {
    if (shared) {
        VideoEyebrow(stringResource(R.string.trailer_shared_eyebrow), modifier, icon = Icons.phone)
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
    VideoEyebrow(words, modifier, icon = Icons.clap)
}

/** The controls over the trailer (the player's, Reproductor's places): what it is, the clock, the logo, the bar, the times. */
@Composable
internal fun TrailerControls(ask: TrailerAsk, ref: TrailerRef?, paused: Boolean, position: Long, duration: Long, now: Long,
                            modifier: Modifier) {
    VideoFoot(paused, position, duration, stringResource(R.string.trailer_hint), modifier) {
        TrailerLine(ref, ask.shared, Modifier.offset(EDGE.dp, PlayerGrid.TOP.dp))
        // The clock in its capsule, level with the line
        ClockCapsule(Modifier.align(Alignment.TopEnd)) {
            BasicText(PlayerTime.clock(now), style = PlayerStyles.clock, maxLines = 1)
        }
        // The logo over the paused line, ending where an episode's name ends
        PlayerLogo(ask.logo, ask.name, 320, 80, Modifier.offset(EDGE.dp, (PlayerGrid.PAUSED_TOP - PlayerGrid.TIGHT - LOGO_H).dp))
    }
}

/** The cover's line (what it is), the logo under it; the controls' logo's height. */
private const val COVER_LINE_TOP = 640
private const val LOGO_H = 80
