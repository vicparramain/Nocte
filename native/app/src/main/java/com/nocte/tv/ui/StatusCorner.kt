package com.nocte.tv.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusRequesterModifierNode
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.requestFocus
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nocte.tv.Edition
import com.nocte.tv.R
import com.nocte.tv.music.MusicHub
import com.nocte.tv.quick.QuickLaunch
import com.nocte.tv.ui.look.CornerAskFace
import com.nocte.tv.ui.look.CornerClockFace
import com.nocte.tv.ui.look.CornerMusicFace
import com.nocte.tv.ui.look.CornerPiece
import com.nocte.tv.ui.look.CornerStrip
import com.nocte.tv.ui.look.EdgeBump
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.pressed
import com.nocte.tv.weather.Weather
import com.nocte.tv.weather.WeatherKeeper
import java.time.LocalTime
import kotlinx.coroutines.delay

/**
 * The status corner (the household, 29 December 2026: «la música en el riel no me gusta», «no veo el qué vemos por
 * ningún lado», the clock unreadable over a white backdrop): one strip of the app's one glass at the top right of every
 * page that has the rail, its right end the clock's (PageGrid's 1856), holding side by side ¿Qué vemos? on Inicio
 * ([StatusCorner.ask], while Gemini can answer), the music while a song is queued (its bars moving as it plays, its name
 * in one line), and the time over the weather. It grows leftwards as pieces come and go, along Motion's glide; it is out
 * of sight with the rail ([hidden]: the player, a game, a trailer, the wizard, Tu resumen), where Panel rápido shows a
 * clock of its own ([CornerClockState]).
 *
 * Its keys, the same on every page: Up from the page's top line comes in (for the page's search the strip lies above
 * the screen's top left corner, so whatever of the page stands above the focus comes first, and Left, Right and Down
 * never enter it), on the piece nearest; Inicio's Más info and the screens that take Up themselves hand Up over
 * ([StatusCorner.focus], on its first piece: ¿Qué vemos? on Inicio). Left and Right walk it and never leave it; Down
 * and Back go back to the piece the focus came from. OK on ¿Qué vemos? opens Buscar listening, on the music Sonando
 * ahora ([onMusic]; the play and pause keys keep working anywhere), on the time Panel rápido (NocteOS and the shared Nocte).
 * Each piece takes the focus inside the strip, concentric with it.
 */
internal object StatusCorner {
    /** Inicio's ¿Qué vemos?, while Inicio shows on top and Gemini can answer: OK opens Buscar listening. */
    var ask by mutableStateOf<(() -> Unit)?>(null)

    /** The piece the focus came from (the kit's own handle, Bump.kt), for Down and Back. */
    internal var back: FocusRequesterModifierNode? = null

    /** Into the strip on its first piece, where it shows; false where it does not. */
    internal var enter: () -> Boolean = { false }

    /** The focus on the strip's first piece, the focused piece kept for Down and Back: false where it does not show. */
    fun focus(): Boolean = enter()
}

/** The status corner over the screens: MainActivity's root and the shots' stage draw it once, over every page. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun StatusCornerLayer(hidden: Boolean, onMusic: () -> Unit) {
    val context = LocalContext.current
    // Told to Panel rápido, which shows a clock of its own exactly where this one is out of sight
    androidx.compose.runtime.SideEffect { CornerClockState.shown = !hidden }
    DisposableEffect(Unit) { onDispose { CornerClockState.shown = false } }
    val shown = animateFloatAsState(if (hidden) 0f else 1f, Motion.fade(), label = "corner")
    if (hidden && shown.value <= .01f) return
    val focusManager = LocalFocusManager.current
    val ask = StatusCorner.ask
    val song = MusicHub.current
    val askFocus = remember { FocusRequester() }
    val musicFocus = remember { FocusRequester() }
    val clockFocus = remember { FocusRequester() }
    var musicFocused by remember { mutableStateOf(false) }
    val place = remember { StripPlace() }
    val now = minuteNow()
    // Read as the minute changes: a forecast too old goes, and the moon comes at sunset
    val epoch = System.currentTimeMillis() / 1000
    val sky = Weather.shown(WeatherKeeper.sky, WeatherKeeper.spot, epoch)

    /** Back to the page: the piece the focus came from, else the screen's own way down, else the nearest below. */
    fun leave(): Boolean {
        val back = StatusCorner.back
        StatusCorner.back = null
        if (back != null && back.node.isAttached && runCatching { back.requestFocus() }.getOrDefault(false)) return true
        if (CapsuleKeys.toDown()) return true
        return runCatching { focusManager.moveFocus(FocusDirection.Down) }.getOrDefault(false)
    }

    val hiddenNow by rememberUpdatedState(hidden)
    val first by rememberUpdatedState(when {
        ask != null -> askFocus
        song != null -> musicFocus
        else -> clockFocus
    })
    DisposableEffect(Unit) {
        val enter: () -> Boolean = enter@{
            val piece = first
            if (hiddenNow || piece == null) return@enter false
            StatusCorner.back = EdgeBump.focused
            runCatching { piece.requestFocus() }.getOrDefault(false)
        }
        StatusCorner.enter = enter
        // The screens that take Up themselves at their top (Juegos, En directo, the Guía) reach it as they reached the mark
        val reach: () -> Boolean = { StatusCorner.focus() }
        CapsuleKeys.mark = reach
        onDispose {
            if (StatusCorner.enter === enter) StatusCorner.enter = { false }
            if (CapsuleKeys.mark === reach) CapsuleKeys.mark = null
        }
    }
    // The queue ended while the music's piece had the focus: on to the time, else back to the page
    LaunchedEffect(song == null) {
        if (song == null && musicFocused) {
            if (!runCatching { clockFocus.requestFocus() }.getOrDefault(false)) leave()
        }
    }
    Box(Modifier.fillMaxSize()) {
        CornerStrip(Modifier
            .align(Alignment.TopEnd)
            .padding(top = PageGrid.CLOCK_TOP.dp, end = PageGrid.RIGHT.dp)
            .graphicsLayer {
                alpha = shown.value
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .onGloballyPositioned { place.coordinates = it }
            .focusProperties {
                // Up alone comes in (and a request: StatusCorner.focus), the piece it came from kept for Down and Back
                onEnter = {
                    when (requestedFocusDirection) {
                        FocusDirection.Up -> StatusCorner.back = EdgeBump.focused
                        FocusDirection.Enter -> Unit
                        else -> cancelFocusChange()
                    }
                }
                // Neither Up, Left nor Right leaves it: Down and Back do, by the keys below
                onExit = {
                    when (requestedFocusDirection) {
                        FocusDirection.Up, FocusDirection.Left, FocusDirection.Right -> cancelFocusChange()
                        else -> Unit
                    }
                }
                focusRect = place.local(SEARCH_AT)
            }
            .focusGroup()
            .onPreviewKeyEvent { event ->
                when (event.key) {
                    Key.DirectionDown, Key.Back, Key.Escape -> {
                        if (event.type == KeyEventType.KeyDown) leave()
                        true
                    }
                    else -> false
                }
            }) {
            if (ask != null) {
                val focused = remember { mutableStateOf(false) }
                val p = cinemaFocus(focused.value)
                CornerPiece({ p.value }, Modifier.focusRequester(askFocus).pressed(ask, null) { focused.value = it }) {
                    CornerAskFace(stringResource(R.string.ask_pill))
                }
            }
            if (song != null) {
                val p = cinemaFocus(musicFocused)
                CornerPiece({ p.value }, Modifier.focusRequester(musicFocus).pressed(onMusic, null) { musicFocused = it }) {
                    CornerMusicFace(song.title, MusicHub.playing)
                }
            }
            val clockFocused = remember { mutableStateOf(false) }
            val clockP = cinemaFocus(clockFocused.value)
            val time = "%02d:%02d".format(now.hour, now.minute)
            val clock = Modifier.focusRequester(clockFocus)
                .pressed({ QuickLaunch.open(context, "corner") }, null) { clockFocused.value = it }
            CornerPiece({ clockP.value }, clock) {
                CornerClockFace(time, sky?.let { skyIcon(it, epoch) }, sky?.let { Weather.degrees(it.temperature) })
            }
        }
    }
}

/**
 * Where the strip stands for the page's search: just above the screen's top left corner, so Up from a page's top line
 * finds it last of all, and nothing else of the page does (TopCapsule's way, which the strip replaces).
 */
private val SEARCH_AT = Rect(0f, -2f, 1f, -1f)

/** Where the strip is on the screen, for the focus's search (read as it searches, never drawn). */
@OptIn(ExperimentalComposeUiApi::class)
private class StripPlace {
    var coordinates: LayoutCoordinates? = null

    /** [root] (the screen's own pixels) in the strip's own, as FocusProperties' focusRect wants it. */
    fun local(root: Rect): Rect {
        val at = coordinates?.takeIf { it.isAttached }?.positionInRoot() ?: return FocusProperties.UnsetFocusRect
        return root.translate(-at.x, -at.y)
    }
}

/** The time now, again at each minute's turn. */
@Composable
internal fun minuteNow(): LocalTime {
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
            now = LocalTime.now()
        }
    }
    return now
}
