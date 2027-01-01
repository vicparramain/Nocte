package com.nocte.tv.ui

import com.nocte.tv.ui.look.CAPSULE_RADIUS
import com.nocte.tv.ui.look.stone
import com.nocte.tv.ui.look.Stones
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import com.nocte.tv.music.MusicRest
import com.nocte.tv.notices.CornerNotice
import com.nocte.tv.notices.NoticeGoes
import com.nocte.tv.notices.NoticeKind
import com.nocte.tv.notices.NoticeRules
import com.nocte.tv.notices.Notices
import com.nocte.tv.quick.DeviceKind
import com.nocte.tv.ui.look.CornerNoticeFace
import com.nocte.tv.ui.look.NoticeSpot
import com.nocte.tv.ui.look.Settles
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.nocte.tv.ui.look.appear
import com.nocte.tv.ui.look.capsuleInk
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.CAPSULE_ICON
import com.nocte.tv.ui.look.CapsuleSquare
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
import com.nocte.tv.R
import com.nocte.tv.music.MusicHub
import com.nocte.tv.quick.QuickLaunch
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
 * page and of the desktop, its right end the clock's (PageGrid's 1856): the time and the weather. Over the desktop alone it
 * holds the music too, while a song is queued (its bars moving as it plays, its name in one line) and no widget tells it: the
 * household, 31 December 2026, «que viva solo en el inicio», as ¿Qué vemos? (the desktop's own, Escritorio.kt), off every page.
 * It grows leftwards as pieces come and go, along Motion's glide; it is out
 * of sight ([hidden]: the player, a game, a trailer, the wizard, Tu resumen, Ajustes).
 *
 * Its keys, the same on every page: Up from the page's top line comes in (for the page's search the strip lies above
 * the screen's top left corner, so whatever of the page stands above the focus comes first, and Left, Right and Down
 * never enter it), on the piece nearest; Inicio's Más info and the screens that take Up themselves hand Up over
 * ([StatusCorner.focus], on its first piece). Left and Right walk it and never leave it; Down
 * and Back go back to the piece the focus came from. OK on the music opens Sonando
 * ahora ([onMusic]), on the square beside it its pause (the play and pause keys keep working anywhere), on the time Panel rápido (NocteOS and the shared Nocte); over Inicio's desktop, whose clock is its own, a button stands
 * in the time's place ([StatusCorner.desktop]).
 * A notice, while there is one, is one more piece at its left end (notices/Notices.kt): the focus never goes to it by itself;
 * Left from the first piece reaches it where it leads somewhere, and OK goes there.
 * Each piece takes the focus inside the strip, concentric with it.
 */
internal object StatusCorner {
    /** Inicio's desktop shows on top: its own clock tells the time and the sky, so the corner's last piece is Panel rápido alone, and the song has its place there. */
    var desktop by mutableStateOf(false)

    /** The desktop tells the song itself (its widget Sonando): the corner leaves it out there. */
    var desktopSong by mutableStateOf(false)

    /** The piece the focus came from (the kit's own handle, Bump.kt), for Down and Back. */
    internal var back: FocusRequesterModifierNode? = null

    /** The focus is in the strip: the page under it leaves it there ([focusAway]). */
    var holds by mutableStateOf(false)
        internal set

    /** The strip was asked for by a key: the focus Android or Compose hands out by itself, with no page to give it to yet, never lands in it. */
    internal var asked = false

    /** Another page on top: the piece the focus came from is of the page before, and the new one takes the focus itself. */
    fun pageChanged() {
        back = null
        holds = false
    }

    /** Into the strip on its first piece, where it shows; false where it does not. */
    internal var enter: () -> Boolean = { false }

    /** Up past a page's top ([com.nocte.tv.ui.look.LocalTopEdge]): in, but from under a dialog or a menu over the page. */
    fun door(): Boolean = !holds && !com.nocte.tv.ui.look.Settles.up && enter()

    /** The focus on the strip's first piece, the focused piece kept for Down and Back: false where it does not show. */
    fun focus(): Boolean = enter()

    /** The same, coming along the page's own line from its left (the desktop's Mi lista and ¿Qué vemos?): on its leftmost piece. */
    fun focusFromLeft(): Boolean = enterLeft().also { if (it) back = null }

    internal var enterLeft: () -> Boolean = { false }

    /** Left from the strip's first piece, where the page's own line goes on there (the desktop's Mi lista and ¿Qué vemos?). */
    var before: (() -> Boolean)? = null
}

/**
 * Whether the focus is where a page leaves it, over it and not in it: the status corner. The pages that take
 * the focus back when they have none read this one alone (the household, 30 December 2026: from Mi lista «no puedo ir al reloj,
 * el foco va y se pierde»: none excepted the corner).
 */
@Composable
internal fun focusAway(): Boolean = StatusCorner.holds

/**
 * What the corner's song opens: Sonando ahora over the place on show (MainActivity gives it), or inside Música its own
 * (MusicaScreen gives that). Nothing where neither does (the shots).
 */
val LocalNowPlaying = compositionLocalOf<() -> Unit> { {} }

/**
 * The corner and the screens that move their focus by hand: [reach] puts the focus on the corner for those that take Up
 * themselves at their top (Juegos, En directo, the Guía); [down], where Down and Back from it go when the piece the focus
 * came from is gone.
 */
internal object CornerWay {
    @Volatile
    var down: (() -> Boolean)? = null

    fun reach(): Boolean = StatusCorner.focus()

    fun toDown(): Boolean = down?.invoke() ?: false
}

/**
 * The status corner over the screens: MainActivity's root and the shots' stage draw it once, over every page. Its notices
 * (notices/Notices.kt) are told while [notices] and nothing covers it; OK on one goes where it leads ([onNotice]).
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun StatusCornerLayer(hidden: Boolean, onMusic: () -> Unit, notices: Boolean = false, onNotice: (NoticeGoes) -> Unit = {}) {
    val context = LocalContext.current
    val shown = animateFloatAsState(if (hidden) 0f else 1f, Motion.fade(), label = "corner")
    if (hidden && shown.value <= .01f) return
    val focusManager = LocalFocusManager.current
    val song = MusicHub.current.takeIf { StatusCorner.desktop && !StatusCorner.desktopSong }
    val musicFocus = remember { FocusRequester() }
    val clockFocus = remember { FocusRequester() }
    var musicFocused by remember { mutableStateOf(false) }
    var pauseFocused by remember { mutableStateOf(false) }
    val clockFocused = remember { mutableStateOf(false) }
    val pauseWords = stringResource(if (MusicHub.on) R.string.music_pause else R.string.music_play)
    val place = remember { StripPlace() }
    val now = minuteNow()
    // Read as the minute changes: a forecast too old goes, and the moon comes at sunset
    val epoch = System.currentTimeMillis() / 1000
    val sky = Weather.shown(WeatherKeeper.sky, WeatherKeeper.spot, epoch)

    /** Back to the page: the piece the focus came from, else the screen's own way down, else the nearest below, else the page itself. */
    fun leave(): Boolean {
        val back = StatusCorner.back
        StatusCorner.back = null
        if (back != null && back.node.isAttached && runCatching { back.requestFocus() }.getOrDefault(false)) return true
        if (CornerWay.toDown()) return true
        if (runCatching { focusManager.moveFocus(FocusDirection.Down) }.getOrDefault(false)) return true
        // A page with nothing to stand on (its list on its way, or empty) held the focus itself: let go, it takes it back
        // ([focusAway])
        focusManager.clearFocus(true)
        return true
    }

    // The notices: one more piece at the left end, over a page or the desktop alone, while Nocte's window is the one in use
    // (none under a menu, a dialog, Panel rápido, the screensaver or a desktop at rest). The last one stays drawn as it goes
    val notice = Notices.shown
    var drawnNotice by remember { mutableStateOf<CornerNotice?>(null) }
    val noticeIn = remember { Animatable(0f) }
    val noticeFocus = remember { FocusRequester() }
    val noticeFocused = remember { mutableStateOf(false) }
    val free = notices && !hidden && !Settles.up && !Stones.away && !MusicRest.shown && LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(free) { if (free) Notices.run { StatusCorner.holds } }

    val hiddenNow by rememberUpdatedState(hidden)
    val first by rememberUpdatedState(if (song != null) musicFocus else clockFocus)
    LaunchedEffect(notice) {
        if (notice != null) {
            // It falls into its place by itself ([falls]); one still going comes back
            if (drawnNotice == null) noticeIn.snapTo(1f)
            drawnNotice = notice
            noticeIn.animateTo(1f, Motion.fade())
        } else {
            // Gone while it had the focus: on to the next piece, else back to the page
            if (noticeFocused.value && !runCatching { first.requestFocus() }.getOrDefault(false)) leave()
            noticeIn.animateTo(0f, Motion.fade())
            drawnNotice = null
        }
    }
    DisposableEffect(Unit) {
        val left: () -> Boolean = left@{
            if (hiddenNow) return@left false
            StatusCorner.asked = true
            if (Notices.shown?.goes != null && runCatching { noticeFocus.requestFocus() }.getOrDefault(false)) return@left true
            runCatching { first.requestFocus() }.getOrDefault(false)
        }
        StatusCorner.enterLeft = left
        onDispose { if (StatusCorner.enterLeft === left) StatusCorner.enterLeft = { false } }
    }
    DisposableEffect(Unit) {
        val enter: () -> Boolean = enter@{
            val piece = first
            if (hiddenNow || piece == null) return@enter false
            StatusCorner.back = EdgeBump.focused
            StatusCorner.asked = true
            runCatching { piece.requestFocus() }.getOrDefault(false)
        }
        StatusCorner.enter = enter
        onDispose {
            if (StatusCorner.enter === enter) StatusCorner.enter = { false }
            StatusCorner.holds = false
        }
    }
    // The queue ended while the music's piece had the focus: on to the time, else back to the page
    LaunchedEffect(song == null) {
        if (song == null && (musicFocused || pauseFocused)) {
            if (!runCatching { clockFocus.requestFocus() }.getOrDefault(false)) leave()
        }
    }
    Box(Modifier.fillMaxSize()) {
        CornerStrip(Modifier
            .align(Alignment.TopEnd)
            .padding(top = PageGrid.CLOCK_TOP.dp, end = PageGrid.RIGHT.dp)
            .stone(turn = 3, back = 3, radius = CAPSULE_RADIUS)
            .graphicsLayer {
                alpha = shown.value
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .onGloballyPositioned { place.coordinates = it }
            .onFocusChanged {
                StatusCorner.holds = it.hasFocus
                if (!it.hasFocus) StatusCorner.asked = false
            }
            .focusProperties {
                // Up alone comes in (and a request: StatusCorner.focus), the piece it came from kept for Down and Back; the
                // focus nobody asked for (Nocte starting on a page still on its way) stays out, for the page to take
                onEnter = {
                    when (requestedFocusDirection) {
                        FocusDirection.Up -> StatusCorner.back = EdgeBump.focused
                        FocusDirection.Enter -> if (!StatusCorner.asked) cancelFocusChange()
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
                    // The first piece's Left goes on along the page's own line, where it has one
                    Key.DirectionLeft -> event.type == KeyEventType.KeyDown &&
                        (if (notice?.goes != null) noticeFocused.value else if (song != null) musicFocused else clockFocused.value) &&
                        StatusCorner.before?.invoke() == true
                    else -> false
                }
            }) {
            drawnNotice?.let { told ->
                val p = cinemaFocus(noticeFocused.value)
                CornerPiece({ p.value }, Modifier
                    .graphicsLayer {
                        alpha = noticeIn.value
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .then(if (told.goes == null) Modifier else Modifier.focusRequester(noticeFocus).pressed({
                        leave()
                        Notices.taken(told)
                        onNotice(told.goes)
                    }, null) { noticeFocused.value = it }), start = NoticeSpot.START, end = NoticeSpot.END) {
                    CornerNoticeFace(noticeIcon(told), noticeName(told), noticeWords(told, now), alert = told.kind == NoticeKind.BATTERY,
                        tight = song != null)
                }
            }
            if (song != null) {
                val p = cinemaFocus(musicFocused)
                CornerPiece({ p.value }, Modifier.focusRequester(musicFocus).pressed(onMusic, null) { musicFocused = it }) {
                    CornerMusicFace(song.title, MusicHub.playing)
                }
                // Its pause (board 15): one more step along the strip, pausing and playing without leaving the page
                CapsuleSquare({ MusicHub.toggle() }, Modifier.semantics { contentDescription = pauseWords }, { pauseFocused = it }) { lit ->
                    Icon(if (MusicHub.on) Icons.pause else Icons.play, { capsuleInk(lit()) }, CAPSULE_ICON.dp)
                }
            }
            val clockP = cinemaFocus(clockFocused.value)
            val time = "%02d:%02d".format(now.hour, now.minute)
            val clock = Modifier.focusRequester(clockFocus)
                .pressed({ QuickLaunch.open(context, "corner") }, null) { clockFocused.value = it }
            if (StatusCorner.desktop) {
                val quick = stringResource(R.string.quick_title)
                CapsuleSquare({ QuickLaunch.open(context, "corner") }, Modifier.appear().focusRequester(clockFocus).semantics { contentDescription = quick }, { clockFocused.value = it }) { lit ->
                    Icon(Icons.sliders, { capsuleInk(lit()) }, CAPSULE_ICON.dp)
                }
            } else CornerPiece({ clockP.value }, Modifier.appear().then(clock)) {
                CornerClockFace(time, sky?.let { skyIcon(it, epoch) }, sky?.let { Weather.degrees(it.temperature) })
            }
        }
    }
}

private fun noticeIcon(notice: CornerNotice): ImageVector = when (notice.kind) {
    NoticeKind.NOW, NoticeKind.SOON -> Icons.live
    NoticeKind.BATTERY -> if (notice.device == DeviceKind.PAD) Icons.game else Icons.headphones
    NoticeKind.CONNECTED -> Icons.bluetooth
    NoticeKind.UPDATE -> Icons.sync
    NoticeKind.KEYS -> Icons.spark
    NoticeKind.FELL -> Icons.restart
    else -> Icons.tv
}

@Composable
private fun noticeName(notice: CornerNotice): String =
    when (notice.kind) {
        NoticeKind.UPDATE -> stringResource(R.string.brand_name) + " " + notice.name
        NoticeKind.KEYS -> stringResource(R.string.brand_name)
        else -> notice.name
    }

/** A notice's few words; a programme's minutes count down as they go ([now], the minute's turn). */
@Composable
private fun noticeWords(notice: CornerNotice, @Suppress("UNUSED_PARAMETER") now: LocalTime): String = when (notice.kind) {
    NoticeKind.NOW -> stringResource(R.string.notice_now)
    NoticeKind.SOON -> stringResource(R.string.notice_soon, NoticeRules.minutesTo(notice.number, System.currentTimeMillis() / 1000))
    NoticeKind.BATTERY -> stringResource(R.string.notice_battery, notice.number)
    NoticeKind.CONNECTED -> stringResource(R.string.notice_connected)
    NoticeKind.ARRIVED -> stringResource(R.string.reminder_in_nocte)
    NoticeKind.EPISODE -> stringResource(R.string.notice_episode)
    NoticeKind.SEASON -> stringResource(R.string.notice_season)
    NoticeKind.TODAY -> stringResource(R.string.notice_today)
    NoticeKind.TODAY_SEASON -> stringResource(R.string.notice_today_season)
    NoticeKind.TODAY_PREMIERE -> stringResource(R.string.notice_today_premiere)
    NoticeKind.UPDATE -> stringResource(R.string.notice_update)
    NoticeKind.KEYS -> stringResource(R.string.notice_keys)
    NoticeKind.FELL -> stringResource(R.string.notice_fell)
}

/**
 * Where the strip stands for the page's search: just above the screen's top left corner, so Up from a page's top line
 * finds it last of all, and nothing else of the page does.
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
