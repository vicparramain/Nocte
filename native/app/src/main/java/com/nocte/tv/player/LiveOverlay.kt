package com.nocte.tv.player

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.nocte.tv.ui.look.chosenFrame
import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.live.Channel
import com.nocte.tv.live.Favourites
import com.nocte.tv.live.Group
import com.nocte.tv.live.Guide
import com.nocte.tv.live.LiveCatalog.OnYouTube
import com.nocte.tv.live.LiveChannels
import com.nocte.tv.live.LiveFavourites
import com.nocte.tv.live.LiveKeeper
import com.nocte.tv.live.Origin
import com.nocte.tv.live.Schedule
import com.nocte.tv.ui.ChannelMark
import com.nocte.tv.ui.LiveApps
import com.nocte.tv.ui.LiveDot
import com.nocte.tv.ui.LiveProgress
import com.nocte.tv.ui.Notice
import com.nocte.tv.ui.clockOf
import com.nocte.tv.ui.fullTitle
import com.nocte.tv.ui.inAppLine
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.Home
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.SelectChip
import com.nocte.tv.ui.look.Capsule
import com.nocte.tv.ui.look.GLASS_RADIUS
import com.nocte.tv.ui.look.ListRow
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.rememberListPivot
import com.nocte.tv.ui.openApp
import com.nocte.tv.ui.rememberLiveNow
import com.nocte.tv.ui.sourceOf
import com.nocte.tv.ui.look.Caps
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.PlayerStyles
import com.nocte.tv.ui.look.SheetLine
import com.nocte.tv.ui.look.PANEL_RADIUS
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.nocte.tv.ui.look.HintWords
import com.nocte.tv.ui.look.Cinema

// En directo's player (docs/redesign: DirectoReproductor), in board pixels: the list a section of Nocte's glass flush with
// the screen's left edge, the video player's side panels' (GlassSheet) mirrored
/** The strip: 620 wide, at the right margin, 96 over the screen's foot (the next episode's card's place). */
private const val STRIP_W = 620
private const val STRIP_BOTTOM = 96
/** The strip goes this long after the last key, the list closed. */
private const val STRIP_MS = 8_000L
/** The lines keep left of the strip: its width, the margin and 40 between. */
private const val STRIP_ASIDE = STRIP_W + EDGE + 40f

/** The strip's lines. */
private val STRIP_NOW = PlayerStyles.cardTitle
private val STRIP_LEFT = PlayerStyles.skipNote
private val STRIP_NEXT = PlayerStyles.playingNote

/**
 * En directo over its channel (docs/redesign: DirectoReproductor; Nocte's glass): the strip of what is on and what comes after, and
 * the channel list, which Up and Down open and walk without changing anything; OK puts the focused channel on (or
 * opens its app), Back closes it, Right reaches its heart (Canal favorito). The list's pill picks what it lists: all the
 * channels (the favourites first), the favourites, or a group: Left from any row lists the groups in the rows' place at
 * once (the household, 29 December 2026), OK on one lists its channels on the first, and Back goes back to the row left.
 * One list at a time rather than a column of groups beside it: the panel keeps its one width over the video, and the
 * rows their words. There is nothing to seek: live TV plays at its edge.
 * With the list closed, Right opens Audio y subtítulos (LiveTracks.kt) where the stream has anything to choose.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LiveControls(playback: Playback, rest: FocusRequester) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apps = LiveApps.last ?: LiveApps.NONE
    val favourites = LiveFavourites.current
    val guide = LiveKeeper.guide
    val now = rememberLiveNow()
    val playing = playback.channel
    val failed = playing != null && playback.channelFailed == playing.key
    val all = remember(LiveKeeper.lineup, apps) { LiveChannels.offered(LiveKeeper.lineup, apps.labels) }
    val filters = remember(all, favourites) {
        listOf<Group?>(null) + listOfNotNull(Group.FAVOURITES.takeIf { favourites.of(all).isNotEmpty() }) +
            all.map { it.group }.distinct()
    }
    // The favourites while the channel on is one of them (DirectoReproductor), else all of them
    var picked by remember { mutableStateOf(if (playing != null && playing.key in favourites) Group.FAVOURITES else null) }
    val filter = picked?.takeIf { it in filters }
    val list = remember(all, favourites, filter) {
        when (filter) {
            null -> LiveChannels.favouritesFirst(all, favourites)
            Group.FAVOURITES -> favourites.of(all)
            else -> all.filter { it.group == filter }
        }
    }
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
        val order = list.ifEmpty { all }
        if (order.isEmpty()) return null
        val at = order.indexOfFirst { it.key == playing?.key }
        return order[Math.floorMod((if (at < 0) 0 else at) + by, order.size)]
    }

    // In as the side panels come, out as they go
    val dim by animateFloatAsState(if (open) 1f else 0f, if (open) tween(PANEL_MS, easing = SOFT) else tween(FADE_MS), label = "list")
    // The strip makes way for Audio y subtítulos, which takes the screen's right
    val strip by animateFloatAsState(if ((stripShown || open) && !tracksOpen) 1f else 0f, tween(220), label = "strip")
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
            when (code) {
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
        // Audio y subtítulos over the channel, which plays on (LiveTracks.kt); Back closes it
        AnimatedVisibility(tracksOpen, enter = fadeIn(tween(PANEL_MS, easing = SOFT)), exit = fadeOut(tween(FADE_MS))) {
            LiveTracksPanel(playback, channelLine(playing, guide, now))
        }
        // The channel's lines (a library channel's file's; a broadcaster's subtitles or captions once put on): over the
        // panel's dim and left of it, so a pick there can be judged, as the video player's are; left of the strip while it
        // shows; under the list's dim, away while it is open
        Subtitles(playback, aside = when {
            tracksOpen -> PANEL_ASIDE
            stripShown && !open -> STRIP_ASIDE
            else -> 0f
        }, hidden = open)
        // The list, the side panels' section mirrored (one anatomy for every panel over the video): the video dimmed evenly
        // as under them, the section flush with the screen's left edge, sliding in from it a little as the dim fades in and
        // back as it fades out (with Menos animaciones it only fades); its title and what it lists, the rows passing under
        // the title as they scroll, and at its foot the keys
        if (dim > .01f) Box(Modifier.fillMaxSize().drawBehind { drawRect(PANEL_DIM, alpha = dim) })
        GlassSheet(Modifier.graphicsLayer {
            alpha = dim
            translationX = if (Motion.less) 0f else -(1f - dim) * size.width / PANEL_SLIDE
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }, left = true) {
            Column(Modifier.fillMaxSize().padding(top = PANEL_TOP.dp)) {
                // What it lists, the kit's choice with its chevron: OK lists the next
                PanelTitle(stringResource(if (choosing) R.string.live_groups else R.string.live_channels), aside = {
                    // The group listed; OK lists the groups, as Left from a row does
                    if (!choosing) SelectChip(filter?.let { stringResource(it.label) } ?: stringResource(R.string.live_all), on = false,
                        onClick = { chooseGroup() },
                        modifier = Modifier.focusRequester(pill).focusProperties { canFocus = open }, opens = true)
                })
                // The groups in the rows' place: the one listed ticked, OK listing its channels on the first
                if (choosing) GroupRows(filters, filter, groupRows, Modifier.fillMaxWidth().weight(1f), onPick = { group ->
                    picked = group
                    choosing = false
                    landFirst++
                })
                // The rows as far apart, and as far from the list's ends, as a side panel's ([PanelListRow]'s room)
                else CompositionLocalProvider(LocalBringIntoViewSpec provides rememberListPivot(PANEL_ROOM.dp, list = listState)) {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().weight(1f).fadedEdges(listState),
                        contentPadding = PaddingValues(top = (LIST_TOP + ROW_ROOM).dp, bottom = (LIST_TOP + ROW_ROOM).dp),
                        verticalArrangement = Arrangement.spacedBy((2 * ROW_ROOM).dp)) {
                        items(list, key = { it.key }) { channel ->
                            ChannelRow(channel, guide, now, apps, favourites, playing = channel.key == playing?.key,
                                failed = failed && channel.key == playing?.key, open = open,
                                requester = rows.getOrPut(channel.key) { FocusRequester() },
                                onClick = { put(channel) },
                                onHeart = { LiveFavourites.toggle(context, channel.key) },
                                onFocused = { focusedRow = channel.key },
                                onLeft = { chooseGroup() })
                        }
                    }
                }
                // The keys' words, their arrows the kit's icons, as far over the screen's foot as the title is under its top
                HintWords(stringResource(if (choosing) R.string.live_groups_help else R.string.live_list_help), Modifier.fillMaxWidth()
                    .padding(start = VideoSheet.INSET.dp, end = VideoSheet.INSET.dp, top = PlayerGrid.WORDS.dp, bottom = PANEL_BOTTOM.dp),
                    maxLines = 2)
            }
        }

        // The strip of the channel on (docs/redesign: DirectoReproductor's .tint)
        if (playing != null && strip > .01f) {
            Strip(playing, guide, now, apps, failed, tracksOffered, Modifier
                .align(Alignment.BottomEnd)
                .padding(end = EDGE.dp, bottom = STRIP_BOTTOM.dp)
                .graphicsLayer {
                    alpha = strip
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                })
        }

        // Where the focus rests with the list closed: Up and Down open it on the channel on, OK shows the strip, Right opens
        // Audio y subtítulos
        Box(Modifier
            .size(PlayerGrid.SINK.dp)
            .focusRequester(rest)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                        openOn(playing)
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                        stripShown = !stripShown || open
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
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        stripShown = true
                        true
                    }
                    else -> false
                }
            }
            .focusable())
        Notice(notice, onGone = { notice = null })
    }
}

/**
 * A channel in the list, the kit's list row on the sheet's glass ([ListRow]): its mark first (its logo, or its
 * monogram), its name, and what is on with how long is left; the one on, "Viendo" with the red dot after it, in the kit's
 * quiet chosen frame, as a side panel's row in use ([chosenFrame]); focused, the row's light, with "OK cambia". Right
 * reaches its heart, at the row's end.
 */
@Composable
private fun ChannelRow(channel: Channel, guide: Guide, now: Long, apps: LiveApps, favourites: Favourites, playing: Boolean,
                       failed: Boolean, open: Boolean, requester: FocusRequester, onClick: () -> Unit, onHeart: () -> Unit,
                       onFocused: () -> Unit, onLeft: () -> Unit) {
    val heart = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    var inside by remember { mutableStateOf(false) }
    val lift = cinemaFocus(focused)
    val on = Schedule.now(guide[channel.key], now)
    val marked = channel.key in favourites
    val note = when {
        failed -> stringResource(R.string.live_cannot_play)
        playing -> stringResource(R.string.live_watching, on?.let { fullTitle(it) } ?: sourceOf(channel, apps))
        // La Séptima's films and night shopping: its YouTube live shows a banner meanwhile, and says when it is back
        on != null && channel.origin == Origin.YOUTUBE && OnYouTube.offline(on) -> listOfNotNull(fullTitle(on),
            stringResource(R.string.live_antenna_only),
            OnYouTube.back(guide[channel.key], now)?.let { stringResource(R.string.live_online_at, clockOf(it.start)) })
            .joinToString(" · ")
        on != null -> listOfNotNull(fullTitle(on), stringResource(R.string.left, spokenMinutes(Schedule.minutesLeft(on, now))),
            if (focused) stringResource(R.string.live_ok_changes) else null).joinToString(" · ")
        channel.origin == Origin.APP -> inAppLine(channel, apps)
        else -> listOfNotNull(sourceOf(channel, apps), if (focused) stringResource(R.string.live_ok_changes) else null)
            .joinToString(" · ")
    }
    // The one on, and the row whose heart has the focus, in the chosen frame, giving way to the row's light as it comes
    ListRow(channel.name, onClick, Modifier
        .onFocusChanged { inside = it.hasFocus }
        .drawBehind { if (playing || inside) chosenFrame(GLASS_RADIUS.dp.toPx(), 1f - lift.value) }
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
        }, line = note, onFocused = {
            focused = it
            if (it) onFocused()
        }, glass = false,
        leading = { ChannelMark(channel, apps, side = MARK, radius = GLASS_RADIUS) }) {
        if (playing && !failed) {
            LiveDot()
            Spacer(Modifier.width(Gaps.KEYS.dp))
        }
        // Canal favorito: shown on a favourite, and on the focused row to be reached with Right; its place kept
        // meanwhile, so the words never move as the focus comes
        if (!marked && !inside) Spacer(Modifier.size(Home.BAR_H.dp))
        else {
            HeartButton(marked, Modifier.focusRequester(heart)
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
                }, rowLit = { lift.value }, onClick = onHeart)
        }
    }
}

/**
 * The channel list's groups in the rows' place ([filters]: all of them, the favourites, each group), the one listed
 * ([listed]) ticked; OK lists its channels ([onPick]). Up and Down stay in them.
 */
@Composable
private fun GroupRows(filters: List<Group?>, listed: Group?, requesters: HashMap<Int, FocusRequester>, modifier: Modifier,
                      onPick: (Group?) -> Unit) {
    val scroll = rememberScrollState()
    CompositionLocalProvider(LocalBringIntoViewSpec provides rememberListPivot(PANEL_ROOM.dp, scroll = scroll)) {
        Column(modifier.verticalScroll(scroll).padding(vertical = (LIST_TOP + ROW_ROOM).dp),
            verticalArrangement = Arrangement.spacedBy((2 * ROW_ROOM).dp)) {
            filters.forEachIndexed { index, group ->
                PanelRow(group?.let { stringResource(it.label) } ?: stringResource(R.string.live_all), null, group == listed,
                    onClick = { onPick(group) },
                    modifier = Modifier.focusRequester(requesters.getOrPut(index) { FocusRequester() })
                        .then(if (index == 0) Modifier.focusProperties { up = FocusRequester.Cancel } else Modifier)
                        .then(if (index == filters.lastIndex) Modifier.focusProperties { down = FocusRequester.Cancel } else Modifier))
            }
        }
    }
}

/** A channel's mark at the list row's start. */
private const val MARK = Space.S48

/**
 * The row's heart (Canal favorito), the kit's capsule round its icon ([Capsule], as square as it is high): quiet on the
 * row, a little lighter with the row's focus ([rowLit]); focused, the capsule's glass and frame of light.
 */
@Composable
private fun HeartButton(marked: Boolean, modifier: Modifier, rowLit: () -> Float, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val lift = cinemaFocus(focused)
    Capsule(onClick, modifier.size(Home.BAR_H.dp), onFocused = { focused = it }, start = 0, end = 0,
        arrangement = Arrangement.Center) {
        val rest = lerp(Look.Dark.meta, Look.Dark.body, rowLit())
        Icon(if (marked) Icons.heartFull else Icons.heart, lerp(rest, Cinema.text, lift.value), size = 26.dp)
    }
}

/**
 * What is on the channel on and what comes after (DirectoReproductor's strip): the red dot with the channel and where
 * it comes from, "Ahora · …", how much is left, "Después · 22:30 · …"; for a channel that cannot be put on, that.
 * Where its stream has anything to choose ([tracks]), the subtitles' mark and a chevron at its top right say that
 * Right opens Audio y subtítulos.
 */
@Composable
private fun Strip(channel: Channel, guide: Guide, now: Long, apps: LiveApps, failed: Boolean, tracks: Boolean,
                  modifier: Modifier) {
    val programmes = guide[channel.key]
    val on = Schedule.now(programmes, now)
    // A broadcaster on YouTube live during what the antenna alone airs (La Séptima's films): its banner shows, so the
    // strip says so, and when the live is back in place of what comes next
    val antenna = channel.origin == Origin.YOUTUBE && on != null && OnYouTube.offline(on)
    val next = if (antenna) OnYouTube.back(programmes, now) else Schedule.after(programmes, now)
    Column(modifier
        .width(STRIP_W.dp)
        .videoGlass(PANEL_RADIUS.dp)
        .padding(horizontal = PlayerGrid.BLOCK.dp, vertical = PlayerGrid.BLOCK.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!failed) {
                LiveDot()
                Spacer(Modifier.width(ICON_WORDS.dp))
            }
            Caps("${channel.name} · ${sourceOf(channel, apps)}", EYEBROW, Look.Dark.body, Modifier.weight(1f))
            if (tracks && !failed) {
                Spacer(Modifier.width(PlayerGrid.NEAR.dp))
                Icon(Icons.subs, Look.Dark.body, size = 22.dp)
                Icon(Icons.chevron, Look.Dark.body, size = 18.dp)
            }
        }
        Spacer(Modifier.height(PlayerGrid.NEAR.dp))
        val line = when {
            failed -> stringResource(R.string.live_cannot_play)
            on != null -> stringResource(if (antenna) R.string.live_now_antenna else R.string.live_now_line, fullTitle(on))
            else -> channel.name
        }
        BasicText(line, style = STRIP_NOW, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!failed && on != null) {
            Spacer(Modifier.height(PlayerGrid.NEAR.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp)) {
                LiveProgress(Schedule.progress(on, now), 300, 5, BAR_TRACK, BAR_PLAYED)
                BasicText(stringResource(R.string.left, spokenMinutes(Schedule.minutesLeft(on, now))), style = STRIP_LEFT, maxLines = 1)
            }
        }
        if (!failed && next != null) {
            Spacer(Modifier.height(PlayerGrid.NEAR.dp))
            SheetLine(Look.Live.divider)
            Spacer(Modifier.height(PlayerGrid.NEAR.dp))
            val lead = stringResource(if (antenna) R.string.live_back_online else R.string.live_next) + " · " +
                clockOf(next.start) + " · "
            val text = buildAnnotatedString {
                append(lead)
                withStyle(SpanStyle(color = Look.Dark.text, fontWeight = PlayerStyles.playing.fontWeight)) { append(fullTitle(next)) }
            }
            BasicText(text, style = STRIP_NEXT, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** What Audio y subtítulos says top left over a channel: its name and what is on ("La 1 · Telediario 2"). */
private fun channelLine(channel: Channel?, guide: Guide, now: Long): String {
    channel ?: return ""
    return listOfNotNull(channel.name, Schedule.now(guide[channel.key], now)?.let(::fullTitle)).joinToString(" · ")
}
