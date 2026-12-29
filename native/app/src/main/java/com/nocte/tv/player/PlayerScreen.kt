package com.nocte.tv.player

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.nocte.tv.R
import com.nocte.tv.ui.look.Board
import com.nocte.tv.jellyfin.Person
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.pillBar
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay

/**
 * The player: Media3's PlayerView (a SurfaceView, so HDR and the video's own plane), the subtitles' layer
 * above it (SubtitleLayer, over the controls' dims when they show), and the controls ([PlayerControls],
 * drawn in the boards' pixels) when the app plays
 * something; for the glass-over-video bench a translucent tinted panel with focusable buttons instead
 * (no live blur: a SurfaceView's pixels never reach the app's window). With the controls, the player
 * closes itself when the film ends or cannot play.
 */
@Composable
fun PlayerScreen(
    activity: ComponentActivity,
    args: PlayerArgs,
    focusStart: FocusRequester,
    onPlayback: (Playback?) -> Unit,
    onBack: () -> Unit,
    onReady: (String) -> Unit,
    /** Someone's page covers the player (its video paused): the keys and Back are the page's. */
    covered: Boolean = false,
    /** Reparto's OK: someone's page over the player, with the title it plays. */
    onPerson: ((Person, Title) -> Unit)? = null,
    /** A card's OK in the end panel: playback has stopped, the title's page opens in its place. */
    onOpen: ((Title) -> Unit)? = null,
) {
    val playback = remember(args) { Playback(activity, args) }
    DisposableEffect(playback) {
        playback.start()
        onPlayback(playback)
        onDispose {
            onPlayback(null)
            playback.stop("left")
        }
    }
    BackHandler(enabled = !covered) { onBack() }
    // Over the video every glass is its tint alone (the kit's glass with no frost): the frost under the player is
    // Inicio's picture, never this video, as a SurfaceView's pixels never reach the app's window
    CompositionLocalProvider(LocalFrost provides null) {
        Box(Modifier.fillMaxSize().background(Look.Player.night)) {
            AndroidView(factory = { playback.view }, modifier = Modifier.fillMaxSize())
            // While it waits (its opening, a stall, the next episode): the loading mark over the video, under the controls
            Board { PlayerWait(playback) }
            // The subtitles' layer: with the controls, theirs places it over their dims; live TV has none
            if (args.overlay != "osd" && args.overlay != "live") Subtitles(playback)
            if (args.overlay == "tint") OsdPanel(focusStart, Modifier.align(Alignment.BottomCenter))
            if (args.overlay == "osd") Board {
                PlayerControls(playback, focusStart, covered,
                    onPerson = onPerson?.let { open -> { person -> playback.nowPlaying?.let { open(person, it.title) } } },
                    onOpen = onOpen)
            }
            // En directo's channel list and strip (LiveOverlay.kt)
            if (args.overlay == "live") Board { LiveControls(playback, focusStart) }
            playback.finished?.takeIf { args.overlay != "osd" && args.overlay != "live" }?.let { verdict ->
                Box(Modifier.fillMaxSize().background(Look.Player.night), contentAlignment = Alignment.Center) {
                    BasicText(verdict, style = Type.emptyLine)
                }
            }
        }
    }
    if (args.overlay == "osd" || args.overlay == "live") {
        LaunchedEffect(playback.finished) {
            if (playback.finished != null) onBack()
        }
    }
    LaunchedEffect(playback) {
        awaitFrame()
        if (args.overlay == "tint" || args.overlay == "osd" || args.overlay == "live") runCatching { focusStart.requestFocus() }
        delay(1500)
        onReady("player/${args.case}")
    }
}

/**
 * The glass-over-video bench's panel (tvspike.py player, overlay tint): the kit's glass, which over the video is its tint
 * alone (a SurfaceView's pixels never reach the app's window), a white bar and six of the kit's buttons.
 */
@Composable
private fun OsdPanel(focusStart: FocusRequester, modifier: Modifier) {
    val labels = listOf(R.string.player_buttons_play, R.string.player_buttons_audio, R.string.player_buttons_subtitles,
        R.string.player_buttons_recap, R.string.player_buttons_episodes, R.string.player_buttons_info)
    Column(modifier.fillMaxWidth().padding(horizontal = EDGE.dp, vertical = PlayerGrid.SECTION.dp).videoGlass(VideoSheet.RADIUS.dp)
        .padding(PlayerGrid.BLOCK.dp)) {
        Box(Modifier.fillMaxWidth().height(PlayerGrid.BAR.dp).drawBehind { pillBar(BENCH_PLAYED, BAR_TRACK, BAR_PLAYED) })
        Row(Modifier.padding(top = PlayerGrid.WORDS.dp), horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp)) {
            labels.forEachIndexed { index, label ->
                PlayerButton(stringResource(label), null, onClick = {},
                    modifier = if (index == 0) Modifier.focusRequester(focusStart) else Modifier)
            }
        }
    }
}

/** How much of the bench's bar has played. */
private const val BENCH_PLAYED = .37f
