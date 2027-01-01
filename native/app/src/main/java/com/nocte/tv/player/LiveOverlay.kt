package com.nocte.tv.player

import com.nocte.tv.ui.look.Brisa
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.live.Channel
import com.nocte.tv.live.ChannelSet
import com.nocte.tv.live.Guide
import com.nocte.tv.live.LastChannel
import com.nocte.tv.live.LiveArrangement
import com.nocte.tv.live.LiveCatalog.OnYouTube
import com.nocte.tv.live.LiveChannels
import com.nocte.tv.live.LiveFavourites
import com.nocte.tv.live.LiveKeeper
import com.nocte.tv.live.Origin
import com.nocte.tv.live.Schedule
import com.nocte.tv.live.Typed
import com.nocte.tv.ui.ChannelOnPlate
import com.nocte.tv.ui.LiveApps
import com.nocte.tv.ui.Notice
import com.nocte.tv.ui.clockOf
import com.nocte.tv.ui.fullTitle
import com.nocte.tv.ui.inAppLine
import com.nocte.tv.ui.look.Capsule
import com.nocte.tv.ui.look.KeyCaps
import com.nocte.tv.ui.look.Home
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.KeyHint
import com.nocte.tv.ui.look.LineWays
import com.nocte.tv.ui.look.LiveTag
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.NumberBox
import com.nocte.tv.ui.look.PanelSide
import com.nocte.tv.ui.look.RowPicture
import com.nocte.tv.ui.look.RowValue
import com.nocte.tv.ui.look.SEPARATOR
import com.nocte.tv.ui.look.SelectChip
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.VideoClock
import com.nocte.tv.ui.look.VideoFacts
import com.nocte.tv.ui.look.restPoint
import com.nocte.tv.ui.look.VideoGrid
import com.nocte.tv.ui.look.VideoLine
import com.nocte.tv.ui.look.VideoPanel
import com.nocte.tv.ui.look.VideoPanelLazyList
import com.nocte.tv.ui.look.VideoPanelList
import com.nocte.tv.ui.look.VideoPanelRow
import com.nocte.tv.ui.look.VideoPanelTitle
import com.nocte.tv.ui.look.VideoTimeline
import com.nocte.tv.ui.look.VideoTimes
import com.nocte.tv.ui.look.VideoTitle
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.fitWays
import com.nocte.tv.ui.look.panelShade
import com.nocte.tv.ui.look.videoShade
import com.nocte.tv.ui.openApp
import com.nocte.tv.ui.rememberLiveClock
import com.nocte.tv.ui.setLabel
import com.nocte.tv.ui.sourceOf
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The channel's lines go this long after the last key, the list closed. */
private const val STRIP_MS = 8_000L

/**
 * En directo over its channel, the same pieces as over a film (Brisa's boards 22 and 23): the foot of what is on and what
 * comes after ([LiveFoot]), and the channel list, the panel over the video at the left ([VideoPanel]), which Up and Down
 * open and walk without changing anything; OK puts the focused channel on (or
 * opens its app), Back closes it, Right reaches its heart (Canal favorito). The list's pill picks what it lists: all the
 * channels (the favourites first), the favourites, or a group: Left from any row lists the groups in the rows' place at
 * once (the household, 29 December 2026), OK on one lists its channels on the first, and Back goes back to the row left.
 * One list at a time rather than a column of groups beside it: the panel keeps its one width over the video, and the
 * rows their words. There is nothing to seek: live TV plays at its edge.
 * With the list closed, Right opens Audio y subtítulos (LiveTracks.kt) where the stream has anything to choose, and OK shows
 * the channel's lines and, on show, opens the whole guide ([onGuide]; the household, 30 December 2026: «no se puede acceder a la
 * guía estando reproduciendo un canal»), as the remote's own guide key does from anywhere; [covered] while it is over the channel.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LiveControls(playback: Playback, rest: FocusRequester, covered: Boolean = false, onGuide: ((String?) -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apps = LiveApps.last ?: LiveApps.NONE
    val favourites = LiveFavourites.current
    val guide = LiveKeeper.guide
    val now = rememberLiveClock()
    val playing = playback.channel
    val failed = playing != null && playback.channelFailed == playing.key
    val all = remember(LiveKeeper.lineup, apps) { LiveChannels.offered(LiveKeeper.lineup, apps.labels) }
    // The household's dial (Editar canales): their order, the hidden left out, each channel's number
    val arrangement = LiveArrangement.current
    val dial = remember(all, arrangement) { LiveArrangement.dial(all, arrangement) }
    val filters = remember(dial, favourites, arrangement) { listOf<ChannelSet?>(null) + ChannelSet.of(dial, favourites, arrangement) }
    // The favourites while the channel on is one of them (DirectoReproductor), else all of them
    var picked by remember { mutableStateOf(if (playing != null && playing.key in favourites) ChannelSet.FAVOURITES else null) }
    val filter = filters.firstOrNull { it != null && it.id == picked }
    // All of them by their numbers, so the channel keys go from one number to the next
    val list = filter?.channels ?: dial.channels
    var open by remember { mutableStateOf(false) }
    var stripShown by remember { mutableStateOf(true) }
    // Audio y subtítulos, offered while the stream has another sound or any subtitles (its tracks change as it is tuned)
    var tracksOpen by remember { mutableStateOf(false) }
    val trackChanges = playback.trackChanges
    val tracksOffered = remember(trackChanges, playing?.key) { playback.hasTrackChoice() }
    /** A key whose press was taken here: its release goes nowhere else (Back's would leave the player). */
    var swallowed by remember { mutableIntStateOf(-1) }
    var lastKey by remember { mutableIntStateOf(0) }
    var notice by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val rows = remember { HashMap<String, FocusRequester>() }
    val pill = remember { FocusRequester() }
    // The groups in the rows' place ([choosing]): the row the focus left for them ([leftOn]), and the focused row
    var choosing by remember { mutableStateOf(false) }
    var leftOn by remember { mutableStateOf<String?>(null) }
    var focusedRow by remember { mutableStateOf<String?>(null) }
    var landFirst by remember { mutableIntStateOf(0) }
    val groupRows = remember { HashMap<Int, FocusRequester>() }
    // A number typed on the remote's digits or the phone's pad, and what its box shows (kept as it fades)
    var typed by remember { mutableStateOf<Typed?>(null) }
    var boxed by remember { mutableStateOf<Boxed?>(null) }
    var boxLast by remember { mutableStateOf<Boxed?>(null) }
    // The foot's top, in the root's pixels, which the subtitles keep over
    var footTop by remember { mutableFloatStateOf(0f) }

    // Every channel put on, whichever way: the one before it is Left's, and the remote's last channel key's
    LaunchedEffect(playing?.key) { playing?.key?.let { LastChannel.tuned(it) } }

    // The strip goes a moment after the last key while the list is closed
    LaunchedEffect(open, stripShown, lastKey, playing?.key) {
        if (open || !stripShown || failed) return@LaunchedEffect
        delay(STRIP_MS)
        stripShown = false
    }

    fun openOn(target: Channel?) {
        tracksOpen = false
        open = true
        stripShown = true
        scope.launch {
            val index = list.indexOfFirst { it.key == target?.key }.coerceAtLeast(0)
            listState.scrollToItem(maxOf(index - 3, 0))
            awaitFrame()
            list.getOrNull(index)?.let { runCatching { rows[it.key]?.requestFocus() } }
        }
    }

    // A channel that cannot be put on opens the list on its row, which says so
    LaunchedEffect(failed) { if (failed) openOn(playing) }

    fun close() {
        open = false
        choosing = false
        tracksOpen = false
        scope.launch {
            awaitFrame()
            runCatching { rest.requestFocus() }
        }
    }

    /** The guide over the channel, which plays on; false where there is none to open. */
    fun guideOver(): Boolean {
        val go = onGuide ?: return false
        stripShown = false
        close()
        go(playing?.key)
        return true
    }

    // Back from the guide, on the channel left or on the one chosen there
    var under by remember { mutableStateOf(false) }
    LaunchedEffect(covered) {
        if (under && !covered) {
            awaitFrame()
            runCatching { rest.requestFocus() }
        }
        under = covered
    }

    fun put(channel: Channel) {
        when {
            channel.key == playing?.key && !failed -> close()
            channel.origin == Origin.APP -> if (!openApp(context, channel)) {
                notice = context.getString(R.string.live_app_missing, channel.app?.let { apps.labels[it] } ?: channel.name)
            }
            else -> {
                playback.tune(channel)
                stripShown = true
                close()
            }
        }
    }

    /** The groups in the rows' place, on the one listed, the row the focus was on kept for Back. */
    fun chooseGroup() {
        leftOn = focusedRow
        choosing = true
        scope.launch {
            awaitFrame()
            runCatching { groupRows[filters.indexOf(filter).coerceAtLeast(0)]?.requestFocus() }
        }
    }

    /** Back from the groups to the row left, as it was. */
    fun backToRow() {
        choosing = false
        val key = leftOn
        scope.launch {
            awaitFrame()
            awaitFrame()
            val target = key?.let { rows[it] } ?: list.firstOrNull()?.let { rows[it.key] }
            if (target == null || !runCatching { target.requestFocus() }.getOrDefault(false)) runCatching { pill.requestFocus() }
        }
    }

    // A group chosen: its channels, on the first
    LaunchedEffect(landFirst) {
        if (landFirst == 0) return@LaunchedEffect
        awaitFrame()
        listState.scrollToItem(0)
        awaitFrame()
        list.firstOrNull()?.let { runCatching { rows[it.key]?.requestFocus() } }
    }

    /** The channel before or after the one on, in the list's order (the remote's channel keys). */
    fun neighbour(by: Int): Channel? {
        val order = list.ifEmpty { dial.channels.ifEmpty { all } }
        if (order.isEmpty()) return null
        val at = order.indexOfFirst { it.key == playing?.key }
        return order[Math.floorMod((if (at < 0) 0 else at) + by, order.size)]
    }

    /** The channel on before this one back on (Left with the list closed, the remote's last channel key); false: none. */
    fun lastChannel(): Boolean {
        val before = LastChannel.recent.previous ?: return false
        val channel = all.firstOrNull { it.key == before } ?: return false
        if (tracksOpen) close()
        put(channel)
        return true
    }

    /** A digit typed: the box shows the number so far and its channel; it goes on as the number is whole or paused. */
    fun type(digit: Int) {
        val at = SystemClock.uptimeMillis()
        val next = typed?.then(digit, at, dial.size) ?: Typed.first(digit, at)
        typed = next
        boxed = Boxed(next.digits, dial.at(next.number), done = false, waits = !next.whole(dial.size))
    }

    /** The number typed put on (its pause gone, or OK): its channel, or the box says no channel has it. */
    fun putTyped() {
        val number = typed ?: return
        typed = null
        val channel = dial.at(number.number)
        boxed = Boxed(number.digits, channel, done = true, waits = false)
        if (channel != null) put(channel)
    }

    // The number goes on as its pause runs out, at once where no longer one is on the dial
    LaunchedEffect(typed) {
        val number = typed ?: return@LaunchedEffect
        val wait = number.due(dial.size) - SystemClock.uptimeMillis()
        if (wait > 0) delay(wait)
        if (typed == number) putTyped()
    }
    // The box goes a moment after its number was put on; a number with no channel stays a little longer to be read
    LaunchedEffect(boxed) {
        val shown = boxed ?: return@LaunchedEffect
        boxLast = shown
        if (!shown.done) return@LaunchedEffect
        delay(if (shown.channel != null) BOX_DONE_MS else BOX_MISS_MS)
        boxed = null
    }

    // The list's panel, its shade, and the channel's lines: they make way for the list, for Audio y subtítulos and for the box
    // of the number typed. Read where they draw: a fade never composes what is over the channel
    val listed = animateFloatAsState(if (open) 1f else 0f, Motion.fade(), label = "list")
    val foot = animateFloatAsState(if (stripShown && !open && !tracksOpen && boxed == null) 1f else 0f, Motion.fade(), label = "foot")
    Box(Modifier
        .fillMaxSize()
        .onPreviewKeyEvent { event ->
            val code = event.nativeKeyEvent.keyCode
            if (event.type != KeyEventType.KeyDown) {
                if (event.type == KeyEventType.KeyUp && code == swallowed) {
                    swallowed = -1
                    return@onPreviewKeyEvent true
                }
                return@onPreviewKeyEvent false
            }
            lastKey++
            // The remote's digits, and the phone's pad: a channel by its number, wherever the focus is
            Typed.digitOf(code)?.let { digit ->
                type(digit)
                return@onPreviewKeyEvent true
            }
            when (code) {
                // OK while a number is typed puts it on at once; its release goes nowhere else (a row's click)
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> typed != null && run {
                    putTyped()
                    swallowed = code
                    true
                }
                KeyEvent.KEYCODE_GUIDE -> guideOver()
                // The remote's last channel key: the channel on before this one
                KeyEvent.KEYCODE_LAST_CHANNEL -> {
                    if (!lastChannel()) stripShown = true
                    true
                }
                // Nothing to seek nor to pause: live TV plays at its edge
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE,
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, KeyEvent.KEYCODE_MEDIA_REWIND -> {
                    stripShown = true
                    true
                }
                KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                    // Audio y subtítulos lists the channel's own tracks: it goes as another is put on
                    if (tracksOpen) close()
                    neighbour(if (code == KeyEvent.KEYCODE_CHANNEL_UP) -1 else 1)?.let { put(it) }
                    true
                }
                KeyEvent.KEYCODE_BACK -> when {
                    // A number being typed: dropped, the box away
                    typed != null -> {
                        typed = null
                        boxed = null
                        swallowed = code
                        true
                    }
                    choosing -> {
                        backToRow()
                        swallowed = code
                        true
                    }
                    open || tracksOpen -> {
                        close()
                        swallowed = code
                        true
                    }
                    stripShown -> {
                        stripShown = false
                        swallowed = code
                        true
                    }
                    // With nothing on screen Back leaves the player (its BackHandler)
                    else -> false
                }
                else -> false
            }
        }) {
        // Over the channel, which plays on: the shades, each with what it carries
        Box(Modifier.fillMaxSize().videoShade { foot.value }.panelShade(PanelSide.LEFT) { listed.value })
        // Audio y subtítulos over the channel (LiveTracks.kt); Back closes it
        AnimatedVisibility(tracksOpen, enter = fadeIn(Motion.fade()), exit = fadeOut(Motion.fade())) {
            LiveTracksPanel(playback, playing, guide, now)
        }
        // The channel's lines (a library channel's file's; a broadcaster's subtitles or captions once put on): left of the
        // tracks' panel, so a pick there can be judged, over the foot while it shows, and away under the list
        LiveSubtitles(playback, tracksOpen, open, foot, { footTop })

        // The channel on, by its number, its plate and its programme (board 23)
        if (playing != null) {
            Standing({ foot.value }, Modifier.fillMaxSize()) {
                LiveFoot(playing, dial.number(playing.key), guide, now, apps, failed, tracksOffered, Modifier
                    .align(Alignment.BottomStart)
                    .onPlaced { footTop = it.positionInRoot().y })
            }
        }

        // The list, the one panel over the video (board 22) at the left, where the rail is: sliding in a little as its shade
        // comes; its title and the group it lists, the rows, and at its foot the keys. Its rows stay composed while it is
        // away, so it opens on the channel on with the key
        VideoPanel(Modifier
            .align(Alignment.TopStart)
            .graphicsLayer {
                alpha = listed.value
                translationX = -(1f - listed.value) * size.width / PANEL_SLIDES * Motion.moves
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }, side = PanelSide.LEFT) {
            VideoPanelTitle(stringResource(if (choosing) R.string.live_groups else R.string.live_channels), aside = {
                // The group listed; OK lists the groups, as Left from a row does
                if (!choosing) SelectChip(setLabel(filter), on = false, onClick = { chooseGroup() },
                    modifier = Modifier.focusRequester(pill).focusProperties { canFocus = open }, opens = true)
            })
            // The groups in the rows' place, the one listed marked: OK lists its channels, on the first
            if (choosing) Column(Modifier.weight(1f)) { VideoPanelList {
                filters.forEachIndexed { index, group ->
                    VideoPanelRow(setLabel(group), onClick = {
                        picked = group?.id
                        choosing = false
                        landFirst++
                    }, modifier = Modifier.focusRequester(groupRows.getOrPut(index) { FocusRequester() })
                        .then(if (index == 0) Modifier.focusProperties { up = FocusRequester.Cancel } else Modifier)
                        .then(if (index == filters.lastIndex) Modifier.focusProperties { down = FocusRequester.Cancel } else Modifier),
                        current = group?.id == filter?.id,
                        trailing = { p -> RowValue((group?.channels ?: dial.channels).size.toString(), p) })
                }
            } }
            else VideoPanelLazyList(Modifier.weight(1f), state = listState) {
                items(list, key = { it.key }) { channel ->
                    ChannelRow(channel, dial.number(channel.key), guide, now, apps, marked = channel.key in favourites,
                        playing = channel.key == playing?.key, failed = failed && channel.key == playing?.key, open = open,
                        requester = rows.getOrPut(channel.key) { FocusRequester() },
                        onClick = { put(channel) },
                        onHeart = { LiveFavourites.toggle(context, channel.key) },
                        onFocused = { focusedRow = channel.key },
                        onLeft = { chooseGroup() })
                }
            }
            KeyCaps(stringResource(if (choosing) R.string.live_groups_help else R.string.live_list_help), Modifier
                .fillMaxWidth().padding(horizontal = VideoGrid.PANEL_PAD.dp, vertical = VideoGrid.PANEL_PAD.dp), centred = true)
        }

        // Where the focus rests with the list closed: Up and Down open it on the channel on, OK shows the strip, Right opens
        // Audio y subtítulos
        Box(Modifier
            .restPoint()
            .focusRequester(rest)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                        openOn(playing)
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                        if (stripShown && !open && guideOver()) swallowed = event.nativeKeyEvent.keyCode
                        else stripShown = !stripShown || open
                        true
                    }
                    // Right is the one key the channel leaves free: Up and Down are the list's, OK the strip's, the channel
                    // keys zap and Back leaves, while Left and Right only showed the strip. The panel comes in from the
                    // screen's right edge, where Right points, as the video player's side panels do, and the list keeps
                    // the left. With one sound and no subtitles there is nothing to choose: Right shows the strip, as before
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (tracksOffered && !failed) {
                            stripShown = false
                            tracksOpen = true
                        } else stripShown = true
                        true
                    }
                    // Left puts the channel on before this one back on, as a TV's last channel key (the household, 29
                    // December 2026); with none yet, it shows the strip, as it did
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!lastChannel()) stripShown = true
                        true
                    }
                    else -> false
                }
            }
            .focusable())
        // The number typed, at the top right over the channel, which plays on; it fades as its channel goes on
        val box = animateFloatAsState(if (boxed != null) 1f else 0f, Motion.fade(), label = "box")
        (boxed ?: boxLast)?.let { shown ->
            Standing({ box.value }, Modifier.align(Alignment.TopEnd).padding(top = VideoGrid.CLOCK_TOP.dp, end = VideoGrid.SIDE.dp)) {
                NumberBox(shown.digits, typing = shown.waits && !shown.done, name = shown.channel?.name,
                    line = shown.channel?.let { channel -> Schedule.now(guide[channel.key], now())?.let { fullTitle(it) } ?: sourceOf(channel, apps) }
                        ?: stringResource(R.string.live_no_number, shown.digits.trimStart('0').ifEmpty { "0" }))
            }
        }
        Notice(notice, onGone = { notice = null })
    }
}

/** How far a panel slides as it comes: this part of its width ([panelComes]'s). */
private const val PANEL_SLIDES = 10

/** What fades over the channel ([alpha], read as it draws): composed only while any of it shows. */
@Composable
private fun Standing(alpha: () -> Float, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val read by rememberUpdatedState(alpha)
    val shows by remember { derivedStateOf { read() > 0f } }
    if (shows) Box(modifier.graphicsLayer {
        this.alpha = alpha()
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }, content = content)
}

/** The channel's subtitles, over its foot as it comes ([foot]) and beside the tracks' panel ([tracksOpen]). */
@Composable
private fun LiveSubtitles(playback: Playback, tracksOpen: Boolean, open: Boolean, foot: State<Float>, footTop: () -> Float) =
    Subtitles(playback, aside = if (tracksOpen) SUBTITLES_ASIDE else 0f, hidden = open, raised = foot.value, above = footTop())

/** What the tracks' panel takes of the screen's right, and room between it and the lines. */
private const val SUBTITLES_ASIDE = (VideoGrid.PANEL_SPAN + Space.S40).toFloat()

/**
 * The channel on over its picture, as a film's controls (board 23): the tag of what is on the air at the top left, the time
 * and when the programme ends at the top right; along the foot the channel's plate, by its number, beside what is on (its
 * name large, under it the channel, where it comes from and what kind), the programme's bar with when it started and how
 * long is left, and the keys the channel takes with what comes next at their end. A broadcaster on YouTube live during what
 * the antenna alone airs (La Séptima's films) says so, and when it is back in place of what comes next; a channel that
 * cannot be put on says that. [tracks]: its stream has audio or subtitles to choose.
 */
@Composable
private fun BoxScope.LiveFoot(channel: Channel, number: Int?, guide: Guide, now: () -> Long, apps: LiveApps, failed: Boolean, tracks: Boolean,
                              modifier: Modifier) {
    val programmes = guide[channel.key]
    val on by remember(programmes, now) { derivedStateOf { Schedule.now(programmes, now()) } }
    val showing = on?.takeIf { !failed }
    val antenna = channel.origin == Origin.YOUTUBE && showing != null && OnYouTube.offline(showing)
    val next = showing?.let { if (antenna) OnYouTube.back(programmes, it.start) else Schedule.after(programmes, it.start) }
    if (!failed) LiveTag(stringResource(R.string.live_no_guide), Modifier.padding(start = VideoGrid.SIDE.dp, top = VideoGrid.TAG_TOP.dp))
    val clock by remember(now) { derivedStateOf { clockOf(now()) } }
    VideoClock(clock, showing?.let { stringResource(R.string.player_ends_at, clockOf(it.stop)) })
    Column(modifier
        .fillMaxWidth()
        .padding(start = VideoGrid.SIDE.dp, end = VideoGrid.SIDE.dp, bottom = VideoGrid.FOOT.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.S24.dp)) {
            ChannelOnPlate(channel, FOOT_PLATE_W, FOOT_PLATE_H, radius = FOOT_PLATE_RADIUS, number = number)
            Column(Modifier.weight(1f)) {
                VideoTitle(showing?.let { fullTitle(it) } ?: channel.name)
                val source = sourceOf(channel, apps)
                VideoFacts(when {
                    failed -> stringResource(R.string.live_cannot_play)
                    antenna -> listOf(channel.name, stringResource(R.string.live_antenna_only)).joinToString(SEPARATOR)
                    showing != null -> listOfNotNull(channel.name, source.takeIf { it != channel.name },
                        showing.genre?.let { stringResource(it.label) }?.takeIf { it != source }).joinToString(SEPARATOR)
                    else -> source
                }, Modifier.padding(top = VideoGrid.FACTS_GAP.dp))
            }
        }
        if (showing != null) {
            VideoTimeline({ Schedule.progress(showing, now()) }, Modifier.padding(top = VideoGrid.BAR_GAP.dp), knob = false)
            val left = stringResource(R.string.left)
            VideoTimes({ clockOf(showing.start) }, {
                left.format(spokenMinutes(Schedule.minutesLeft(showing, now())))
            }, Modifier.padding(top = VideoGrid.TIMES_GAP.dp))
        }
        Row(Modifier.padding(top = VideoGrid.GROUP_GAP.dp), verticalAlignment = Alignment.CenterVertically) {
            KeyHint(stringResource(if (tracks && !failed) R.string.live_keys_tracks else R.string.live_keys))
            Spacer(Modifier.weight(1f))
            if (next != null) VideoLine(if (antenna) "${stringResource(R.string.live_back_online)}$SEPARATOR${clockOf(next.start)}$SEPARATOR${fullTitle(next)}"
                else stringResource(R.string.live_next_line, clockOf(next.start), fullTitle(next)), Modifier.padding(start = Space.S40.dp))
        }
    }
}

/** The channel's plate beside its programme: as tall as the name and the facts under it. */
private const val FOOT_PLATE_H = 99
private const val FOOT_PLATE_W = FOOT_PLATE_H * 16 / 9
private const val FOOT_PLATE_RADIUS = Space.S16

/**
 * A channel in the list, a panel's row ([VideoPanelRow]): its plate, its logo alone in it, its name after its number, and
 * what is on with how long is left, whole parts of it where the row is short; the one on, «Viendo», in the accent's fine frame. Right reaches its heart, at the row's
 * end; Left lists the groups.
 */
@Composable
private fun ChannelRow(channel: Channel, number: Int?, guide: Guide, now: () -> Long, apps: LiveApps, marked: Boolean, playing: Boolean,
                       failed: Boolean, open: Boolean, requester: FocusRequester, onClick: () -> Unit, onHeart: () -> Unit,
                       onFocused: () -> Unit, onLeft: () -> Unit) {
    val heart = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    var inside by remember { mutableStateOf(false) }
    val programmes = guide[channel.key]
    val on = Schedule.now(programmes, now())
    val watching = stringResource(R.string.live_watching_mark)
    val left = on?.let { spokenMinutes(Schedule.minutesLeft(it, now())) }
    val leftSaid = left?.let { stringResource(R.string.left, it) }
    val ways = if (failed || on == null) null else fullTitle(on).let { title ->
        when {
            playing -> LineWays(listOf(listOf(watching, title), listOf(title)))
            channel.origin == Origin.YOUTUBE && OnYouTube.offline(on) -> null
            else -> LineWays(listOf(listOfNotNull(title, leftSaid), listOfNotNull(title, left), listOf(title)))
        }
    }
    val measurer = rememberTextMeasurer()
    val room = with(LocalDensity.current) { ROW_WORDS.dp.roundToPx() }
    val said = ways?.let { remember(it.said, room) { fitWays(measurer, it, Type.note, room).layoutInput.text } }
    val note: CharSequence = said ?: when {
        failed -> stringResource(R.string.live_cannot_play)
        playing -> watching + SEPARATOR + sourceOf(channel, apps)
        // La Séptima's films and night shopping: its YouTube live shows a banner meanwhile, and says when it is back
        on != null && channel.origin == Origin.YOUTUBE && OnYouTube.offline(on) -> listOfNotNull(stringResource(R.string.live_antenna_only),
            OnYouTube.back(programmes, now())?.let { stringResource(R.string.live_online_at, clockOf(it.start)) }).joinToString(SEPARATOR)
        channel.origin == Origin.APP -> inAppLine(channel, apps)
        else -> sourceOf(channel, apps)
    }
    VideoPanelRow(listOfNotNull(number?.toString(), channel.name).joinToString(SEPARATOR), onClick, Modifier
        .onFocusChanged { inside = it.hasFocus }
        .focusRequester(requester)
        .focusProperties { canFocus = open }
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.nativeKeyEvent.keyCode) {
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    runCatching { heart.requestFocus() }
                    true
                }
                // Left from the row itself lists the groups; from its heart, back to the row (the heart's own)
                KeyEvent.KEYCODE_DPAD_LEFT -> focused && run {
                    onLeft()
                    true
                }
                else -> false
            }
        }, line = note, current = playing, onFocused = {
            focused = it
            if (it) onFocused()
        }, leading = { RowPicture { ChannelOnPlate(channel, VideoGrid.STILL_W, VideoGrid.STILL_H) } }) { p ->
        // Canal favorito: shown on a favourite, and on the focused row to be reached with Right; its place kept
        // meanwhile, so the words never move as the focus comes
        if (!marked && !inside) Spacer(Modifier.width((HEART + HEART_GAP).dp))
        else HeartButton(marked, p, Modifier.padding(start = HEART_GAP.dp).focusRequester(heart)
            .focusProperties { canFocus = open && inside }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        runCatching { requester.requestFocus() }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> true
                    else -> false
                }
            }, onClick = onHeart)
    }
}

/**
 * The row's heart (Canal favorito), the kit's capsule round its icon ([Capsule], as square as it is high): quiet on the
 * row, a little lighter with the row's focus ([rowLit]); focused, the kit's own.
 */
@Composable
private fun HeartButton(marked: Boolean, rowLit: () -> Float, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val lift = cinemaFocus(focused)
    Capsule(onClick, modifier.size(HEART.dp), onFocused = { focused = it }, start = 0, end = 0, arrangement = Arrangement.Center) {
        val look = LocalLook.current
        Icon(if (marked) Icons.heartFull else Icons.heart, { if (marked) Brisa.accent else lerp(lerp(look.meta, look.body, rowLit()), look.text, lift.value) }, HEART_ICON.dp)
    }
}

private const val HEART = Home.BAR_H
/** Between the words and the heart. */
private const val HEART_GAP = Space.S16
/** What a row leaves its words: the panel's width less its rooms, the plate and the gap after it ([VideoPanelRow]), and the heart. */
private const val ROW_WORDS = VideoGrid.PANEL_W - 2 * (VideoGrid.PANEL_PAD + VideoGrid.PANEL_INSET) - VideoGrid.STILL_W - Space.S20 - HEART -
    HEART_GAP - Space.S12
private const val HEART_ICON = 26

/** The box of the number typed stays this long after its channel went on, and longer for a number with none. */
private const val BOX_DONE_MS = 900L
private const val BOX_MISS_MS = 2_400L

/** What the box of the number typed shows: the [digits], their [channel] (none: no channel has it), put on yet ([done]). */
private data class Boxed(val digits: String, val channel: Channel?, val done: Boolean, val waits: Boolean)
