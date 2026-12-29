package com.nocte.tv.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.nocte.tv.R
import com.nocte.tv.jellyfin.spokenMinutes
import com.nocte.tv.live.Channel
import com.nocte.tv.live.Favourites
import com.nocte.tv.live.Guide
import com.nocte.tv.live.GuideGrid
import com.nocte.tv.live.LiveChannels
import com.nocte.tv.live.LiveFavourites
import com.nocte.tv.live.LiveKeeper
import com.nocte.tv.live.Origin
import com.nocte.tv.live.Programme
import com.nocte.tv.live.Reminders
import com.nocte.tv.live.Schedule
import com.nocte.tv.live.programmeId
import com.nocte.tv.ui.look.ActionPill
import com.nocte.tv.ui.look.Caps
import com.nocte.tv.ui.look.Cinema
import com.nocte.tv.ui.look.EDGE_LINE
import com.nocte.tv.ui.look.GLASS_RADIUS
import com.nocte.tv.ui.look.Gaps
import com.nocte.tv.ui.look.Grow
import com.nocte.tv.ui.look.HINT_H
import com.nocte.tv.ui.look.Icon
import com.nocte.tv.ui.look.Icons
import com.nocte.tv.ui.look.Ink
import com.nocte.tv.ui.look.KeyHint
import com.nocte.tv.ui.look.ListRowFace
import com.nocte.tv.ui.look.LocalCovered
import com.nocte.tv.ui.look.LocalFrost
import com.nocte.tv.ui.look.LocalLook
import com.nocte.tv.ui.look.Look
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.PANEL_RADIUS
import com.nocte.tv.ui.look.Page
import com.nocte.tv.ui.look.PageEmpty
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.ROW_H as LIST_ROW_H
import com.nocte.tv.ui.look.PageHead
import com.nocte.tv.ui.look.REST_FILL
import com.nocte.tv.ui.look.ScreenLayer
import com.nocte.tv.ui.look.Space
import com.nocte.tv.ui.look.Type
import com.nocte.tv.ui.look.chosenFrame
import com.nocte.tv.ui.look.cinemaFocus
import com.nocte.tv.ui.look.cinemaGlass
import com.nocte.tv.ui.look.focusRise
import com.nocte.tv.ui.look.glass
import com.nocte.tv.ui.look.nudge
import com.nocte.tv.ui.look.rememberPageShade
import com.nocte.tv.ui.look.shelvesScrim
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

// The guide's places, in board pixels: what the focus is on at the page's head, over the canvas (LiveHead, the scaffold's);
// its actions under it; the grid on one glass sheet below, its channels and programmes inside the page's gutters
/** The grid's glass sheet: a shelves' gap outside the gutters, so its channels line up with the words above; under the actions. */
private const val PANEL_X = GUTTER - PageGrid.SHELF_GAP
private const val PANEL_Y = LIVE_CONTENT_TOP
private const val PANEL_W = PageGrid.W - 2 * PANEL_X
/** The ruler (the day, the half hours over their ticks) and its line, where the line of now starts with its dot. */
private const val RULER_Y = PANEL_Y + Space.S16
private const val RULER_H = Space.S48
private const val AXIS_Y = RULER_Y + RULER_H - 2
/**
 * The first row's top, a row's height (the kit's list row's, [LIST_ROW_H]: a channel is one) and the step to the next,
 * a programme's gap between; five rows show at once.
 */
private const val ROWS_Y = RULER_Y + RULER_H + Space.S8
private const val ROW_H = LIST_ROW_H
private const val ROW_STEP = ROW_H + Space.S8
private const val ROWS_SHOWN = 5
/** What OK does, at the sheet's foot; the sheet ends as far under it as the ruler lies inside its top. */
private const val HINT_Y = ROWS_Y + (ROWS_SHOWN - 1) * ROW_STEP + ROW_H + Space.S12
private const val PANEL_H = HINT_Y + HINT_H + (RULER_Y - PANEL_Y) - PANEL_Y
/**
 * The rows are cut here: above, under the ruler's line, room kept for a focused programme's lift; below, at the sheet's
 * foot, so the light beneath a focused programme of the last row shows whole (under the hint's glass).
 */
private const val ROWS_CLIP_Y = ROWS_Y - Space.S12
private const val ROWS_CLIP_H = PANEL_Y + PANEL_H - ROWS_CLIP_Y
/** The last row's foot, where the line of now ends. */
private const val ROWS_FOOT = ROWS_Y + (ROWS_SHOWN - 1) * ROW_STEP + ROW_H
/**
 * The foot pill that says something (a reminder set or taken back) in the hint's place, centred on it (half the hint's
 * height, half the pill's 56): its usual place would lie over the fifth row's foot.
 */
private const val NOTE_BOTTOM = PageGrid.H - (HINT_Y + HINT_H / 2 + Space.S28)
/** The channels' column, and the grid: five half hours (GuideGrid.SPAN) between it and the right gutter. */
private const val CHANNEL_W = 320
private const val GRID_X = GUTTER + CHANNEL_W + Space.S16
private const val GRID_W = PageGrid.W - GUTTER - GRID_X
/** A channel's row: its mark (its logo, or its monogram) and a favourite's heart after its name. */
private const val CELL_MARK = Space.S48
private const val CELL_HEART = 18
/** A programme's block: its padding, the gap over its times, and the bell before them. */
private const val BLOCK_PAD = Space.S16
private const val BLOCK_LINE_GAP = Space.S4
private const val BLOCK_BELL = Space.S20
/** The gap after a programme that ends inside the ruler; a programme narrower than [NARROW] stays empty. */
private const val BLOCK_GAP = Space.S8
private const val NARROW = 72

/**
 * The guide's words on its glass, the kit's roles (its head is the scaffold's, LiveHead; its channels the kit's list
 * rows'): the ruler's times, and a programme's name and times in Look's tones.
 */
private val RULER = Type.chip.copy(fontFeatureSettings = TABULAR)
private val BLOCK_NAME = Type.cardName
private val BLOCK_TIMES = Type.note.copy(fontFeatureSettings = TABULAR)
/** Figures of one width, so the times stand still as they change. */
private const val TABULAR = "tnum"

/*
 * The grid's surfaces are the kit's, at the glass's corners (GLASS_RADIUS): a programme and a channel's cell the quiet
 * fill (REST_FILL), the part gone of the one on now a white a little stronger (Ink.edge), the current channel in the
 * chosen frame (chosenFrame), the focused programme in the lit frame (cinemaGlass). The theme's light is the focus's
 * alone. The ruler's ticks and line: the kit's track and rule.
 */
/** The line of now: a translucent red behind the programmes, so it never runs through a title; its dot whole. */
private val NOW_LINE = Cinema.live.copy(alpha = .45f)

/**
 * The guide, in Nocte's look: at the top, over what the focus rests on full screen, what the focus is on; under it, on
 * one sheet of matte glass, the channels down the left (the current one with the light's line down its left), the
 * household's favourites first, each programme a block as long as it lasts on a ruler of two and a half hours (its current
 * half hour with the light's line along its foot), the red line of now across them. Up
 * and Down change channel, Left and Right the time; OK puts the channel on (or opens its app), or on a programme still to
 * come asks to be told as it starts (Avísame). It reads only what LiveKeeper keeps. Opened on [start], a channel's key.
 */
@Composable
fun GuiaScreen(start: String?, onWatch: (Channel) -> Unit, onPlace: (Place) -> Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val menus = LocalCardMenus.current
    var apps by remember { mutableStateOf(LiveApps.last ?: LiveApps.NONE) }
    LaunchedEffect(Unit) {
        val app = context.applicationContext
        if (LiveApps.last == null) apps = withContext(Dispatchers.IO) { LiveApps.read(app) }
        withContext(Dispatchers.IO) { Reminders.load(app) }
        LiveKeeper.load(app)
    }
    val lineup = LiveKeeper.lineup
    // The order as the guide opened: marking a channel here does not move its row under the focus
    val channels = remember(lineup, apps) { LiveChannels.favouritesFirst(LiveChannels.offered(lineup, apps.labels), LiveFavourites.current) }
    val kept = Reminders.current
    val reminders = remember(kept) { kept.map { it.id }.toSet() }
    GuiaContent(channels, LiveKeeper.guide, LiveFavourites.current, rememberLiveNow(), start, apps,
        onWatch = { channel ->
            if (channel.origin != Origin.APP) onWatch(channel)
            // A broadcaster's app that did not open: the pill at the foot says so (look.md 8)
            else if (!openApp(context, channel)) {
                menus.say(context.getString(R.string.live_app_missing, channel.app?.let { apps.labels[it] } ?: channel.name))
            }
        },
        onFavourite = { LiveFavourites.toggle(context, it.key) },
        onPlace = onPlace, onBack = onBack,
        reminders = reminders,
        onRemind = { channel, programme ->
            val on = Reminders.toggleProgramme(context, channel, programme)
            menus.say(if (on) context.getString(R.string.live_reminder_set, clockOf(programme.start))
                else context.getString(R.string.live_reminder_off))
        })
}

/**
 * The guide as GuiaScreen draws it from what it is given (the shots draw it so). [reminders]: the ids of the programmes
 * the household asked to be told of (live/Reminders.kt); OK on a programme still to come asks or stops asking ([onRemind]).
 * The grid is one focus: the programme it is on is drawn focused, lifted over the light.
 */
@Composable
internal fun GuiaContent(channels: List<Channel>, guide: Guide, favourites: Favourites, now: Long, start: String?,
                         apps: LiveApps, onWatch: (Channel) -> Unit, onFavourite: (Channel) -> Unit,
                         onPlace: (Place) -> Boolean, onBack: () -> Unit, reminders: Set<String> = emptySet(),
                         onRemind: (Channel, Programme) -> Unit = { _, _ -> }) {
    val look = LocalLook.current
    val covered = LocalCovered.current
    val menus = LocalCardMenus.current
    DisposableEffect(menus) {
        menus.noteBottom = NOTE_BOTTOM
        onDispose { menus.noteBottom = null }
    }
    val offset = remember(now / 3600) { ZoneId.systemDefault().rules.getOffset(Instant.ofEpochSecond(now)).totalSeconds.toLong() }
    // The ruler starts no earlier than the half hour now is in; its times are counted from there
    val earliest = GuideGrid.halfHour(now, offset)
    val base = remember { earliest }
    var focusKey by remember { mutableStateOf(start ?: channels.firstOrNull()?.key) }
    val row = channels.indexOfFirst { it.key == focusKey }.coerceAtLeast(0)
    var first by remember { mutableIntStateOf((row - 2).coerceIn(0, maxOf(channels.size - ROWS_SHOWN, 0))) }
    var focusTime by remember { mutableLongStateOf(now) }
    var window by remember { mutableLongStateOf(earliest) }
    /** The focus on the actions ([top]) or on the top menu ([bar]), else on the grid. */
    var top by remember { mutableStateOf(false) }
    var bar by remember { mutableStateOf(false) }
    var button by remember { mutableIntStateOf(0) }
    var barButton by remember { mutableIntStateOf(0) }
    val grid = remember { FocusRequester() }
    /** Ver ahora, Canal favorito and Avísame (on a programme still to come), and the menu's three. */
    val buttons = remember { List(3) { FocusRequester() } }
    val bars = remember { List(3) { FocusRequester() } }
    // The ruler never shows the past: as time goes on, it moves on with it
    LaunchedEffect(earliest) { if (window < earliest) window = earliest }
    // The ruler and the rows glide where they go, Motion's one decelerating move a key (Inicio's rows' own), taken on from
    // where they are by the next; with Menos animaciones they are there at once
    val shift = remember { Animatable((window - base).toFloat()) }
    LaunchedEffect(window) { shift.animateTo((window - base).toFloat(), Motion.glide()) }
    val scrolled = remember { Animatable(first.toFloat()) }
    LaunchedEffect(first) { scrolled.animateTo(first.toFloat(), Motion.glide()) }

    val channel = channels.getOrNull(row)
    /** A channel's programmes the focus can take: from the one on now on. */
    fun ahead(of: Channel?) = of?.let { c -> guide[c.key].filter { it.stop > now } }.orEmpty()
    val programmes = ahead(channel)
    val index = GuideGrid.indexAt(programmes, maxOf(focusTime, now))
    val focused = programmes.getOrNull(index)
    // The current half hour on the ruler, the one the focused programme starts in (now's while it is on): the light's line
    // along its foot, as a tab's, gliding to the next with the ruler's own move
    val slot = GuideGrid.halfHour(maxOf(focused?.start ?: now, now), offset)
    val slotAt = remember { Animatable((slot - base).toFloat()) }
    LaunchedEffect(slot) { slotAt.animateTo((slot - base).toFloat(), Motion.glide()) }
    /** A programme still to come has the focus: OK, and Avísame, ask to be told as it starts. */
    val toCome = channel != null && focused != null && focused.start > now
    val reminded = channel != null && focused != null && programmeId(channel.key, focused.start) in reminders

    fun moveTo(next: Int) {
        val target = channels.getOrNull(next) ?: return
        focusKey = target.key
        if (next < first) first = next
        if (next > first + ROWS_SHOWN - 1) first = next - ROWS_SHOWN + 1
        // The time stays; the ruler moves on only for a programme past it
        val there = ahead(target).let { it.getOrNull(GuideGrid.indexAt(it, maxOf(focusTime, now))) }
        if (there != null && there.start > window) window = GuideGrid.follow(window, there.start, earliest, offset)
    }

    fun step(by: Int): Boolean {
        val next = programmes.getOrNull(index + by) ?: return false
        focusTime = maxOf(next.start, now)
        window = GuideGrid.follow(window, maxOf(next.start, earliest), earliest, offset)
        return true
    }

    fun focusTop(which: Int) {
        runCatching { buttons[if (which == 2 && !toCome) 0 else which].requestFocus() }
    }

    fun focusBar(which: Int) {
        runCatching { bars[which].requestFocus() }
    }

    fun focusGrid() {
        runCatching { grid.requestFocus() }
    }

    /**
     * Where the guide opened (on [start], else its first channel) at the programme on now, the ruler at now: Back goes
     * there from anywhere, the rows as they opened, and from there out ([backOnRows]).
     */
    val homeRow = channels.indexOfFirst { it.key == start }.coerceAtLeast(0)
    val atStart = !top && !bar && row == homeRow && focusTime <= now && window == earliest

    fun toStart(): Boolean {
        val home = channels.getOrNull(homeRow) ?: return false
        focusKey = home.key
        first = (homeRow - 2).coerceIn(0, maxOf(channels.size - ROWS_SHOWN, 0))
        focusTime = now
        window = earliest
        focusGrid()
        return true
    }

    // Whether the page's content has come: Page composes it once its shade is made (a few frames late at a cold start)
    var there by remember { mutableStateOf(false) }
    // Back over the guide (the player closed): the focus where it was; first as the page's content comes
    LaunchedEffect(covered, there) {
        if (covered || !there) return@LaunchedEffect
        awaitFrame()
        when {
            bar -> focusBar(barButton)
            top && channel != null -> focusTop(button)
            else -> focusGrid()
        }
    }

    // The canvas follows the programme the focus rests on (Inicio's rule for its hero)
    val shown = channel to focused
    var rested by remember { mutableStateOf(shown) }
    LaunchedEffect(shown) {
        delay(HERO_REST_MS)
        rested = shown
    }
    // The page's shade (the scaffold's, Page): the page draws once it is there, never a frame without it (a first frame
    // brighter than the rest)
    val shade = rememberPageShade(look)
    // A page never opens over the bare ground: the first programme's picture fades in over the one on the screen
    val frost = LocalFrost.current
    val startArt = remember { if (channel != null) frost?.art else null }

    Page(Modifier
        .drawWithContent { if (!covered && shade != null) drawContent() }
        .background(look.ground)
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            if (event.key == Key.Back) {
                backOnRows(atStart, ::toStart, onBack)
                return@onPreviewKeyEvent true
            }
            when {
                bar -> when (event.key) {
                    Key.DirectionUp -> true
                    Key.DirectionDown -> {
                        if (channel != null) focusTop(button) else focusGrid()
                        true
                    }
                    else -> false
                }
                top -> when (event.key) {
                    // The top: the music's mark while a song is queued, else the menu
                    Key.DirectionUp -> {
                        if (!CapsuleKeys.reach()) focusBar(0)
                        true
                    }
                    Key.DirectionDown -> {
                        focusGrid()
                        true
                    }
                    else -> false
                }
                else -> when (event.key) {
                    Key.DirectionUp -> {
                        if (row > 0) moveTo(row - 1) else if (channel != null) focusTop(0)
                        true
                    }
                    Key.DirectionDown -> {
                        moveTo(row + 1)
                        true
                    }
                    // Nothing before the programme on now: the focus stays
                    Key.DirectionLeft -> {
                        step(-1)
                        true
                    }
                    Key.DirectionRight -> {
                        step(1)
                        true
                    }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        if (toCome) onRemind(channel, focused) else channel?.let(onWatch)
                        true
                    }
                    else -> false
                }
            }
        },
        // The canvas: what the focus rests on full screen, else its channel's tone, under the page's shade and the
        // shelves' scrim
        canvas = {
            rested.first?.let { LiveBackdrop(rested.second?.art, it.tone, 1080, start = startArt) }
            ScreenLayer(remember { shelvesScrim() })
        }) {
        // The page's content has come (Page composes it once its shade is made): the first focus can land
        LaunchedEffect(Unit) { there = true }
        if (channel == null) {
            // No channels yet: the page's name, and the kit's message where its content comes, as En directo's
            PageHead(stringResource(R.string.live_guide))
            PageEmpty(stringResource(R.string.live_none), line = stringResource(R.string.try_again), icon = Icons.live)
        } else {
            GuideWords(channel, focused, now, apps, reminded)
        }

        // The grid's sheet, frosted from the canvas (look.md, rule 6), the day the ruler is on and its half hours; none
        // while there is no channel
        if (channel != null) {
            Box(Modifier.offset(PANEL_X.dp, PANEL_Y.dp).size(PANEL_W.dp, PANEL_H.dp).glass(PANEL_RADIUS.dp))
            Caps(dayOf(window, now), 20, Look.Dark.body, Modifier.offset(GUTTER.dp, (RULER_Y + 4).dp))
            Ruler(window, { shift.value }, base, slotAt, Modifier.offset(GRID_X.dp, RULER_Y.dp))
            // The line of now, behind the rows: it never runs through a title
            NowLine({ shift.value }, base, now)
        }

        // The rows: the focused one marked, the five on show whole, those coming in and going out fading. The grid is the
        // page's one focus below the actions, there with no channel too, so Back always reaches the page
        Box(Modifier
            .offset(y = ROWS_CLIP_Y.dp)
            .fillMaxWidth()
            .height(ROWS_CLIP_H.dp)
            .clipToBounds()
            .focusRequester(grid)
            .onFocusChanged {
                if (it.isFocused) {
                    top = false
                    bar = false
                }
            }
            .focusable()) {
            val from = (first - 1).coerceAtLeast(0)
            val to = minOf(first + ROWS_SHOWN, channels.lastIndex)
            for (r in from..to) {
                val rowChannel = channels[r]
                key(rowChannel.key) {
                    val isRow = r == row
                    GuideRow(rowChannel, guide[rowChannel.key], window, base, { shift.value }, now,
                        focusedStart = if (isRow && !top && !bar) focused?.start ?: NO_GUIDE else null,
                        marked = isRow, favourite = rowChannel.key in favourites, apps = apps,
                        reminded = { programmeId(rowChannel.key, it.start) in reminders },
                        modifier = Modifier
                            .offset(y = (ROWS_Y - ROWS_CLIP_Y).dp)
                            .graphicsLayer {
                                val place = r - scrolled.value
                                translationY = (place * ROW_STEP).dp.toPx()
                                alpha = (1f - maxOf(-place, place - (ROWS_SHOWN - 1), 0f)).coerceIn(0f, 1f)
                                compositingStrategy = CompositingStrategy.ModulateAlpha
                            })
                }
            }
        }

        if (channel != null) {
            // What OK does where the focus is: on a programme still to come it asks to be told, or stops asking. It makes
            // way while the pill at the foot says something (a reminder set or taken back), which would lie over it
            val hint = when {
                !toCome || top || bar -> R.string.live_guide_hint
                reminded -> R.string.live_guide_hint_unremind
                else -> R.string.live_guide_hint_remind
            }
            val hintShown by animateFloatAsState(if (menus.note == null) 1f else 0f, Motion.fade(), label = "guide hint")
            KeyHint(stringResource(hint), Modifier.offset(GUTTER.dp, HINT_Y.dp).graphicsLayer {
                alpha = hintShown
                compositingStrategy = CompositingStrategy.ModulateAlpha
            })
        }

        if (channel != null) {
            // The actions, Nocte's buttons: Ver ahora, the heart, and Avísame (or Quitar aviso) on a programme to come,
            // last, so nothing before it moves as it comes and goes
            Row(Modifier.offset(GUTTER.dp, LIVE_ACTIONS_TOP.dp), horizontalArrangement = Arrangement.spacedBy(Gaps.PIECES.dp)) {
                ActionPill(stringResource(R.string.live_watch), Icons.play, onClick = { onWatch(channel) }, primary = true,
                    modifier = Modifier.focusRequester(buttons[0]).nudge(first = true, last = false),
                    onFocused = {
                        if (it) {
                            top = true
                            bar = false
                            button = 0
                        }
                    })
                ActionPill(stringResource(R.string.live_favourite), if (channel.key in favourites) Icons.heartFull else Icons.heart,
                    onClick = { onFavourite(channel) },
                    modifier = Modifier.focusRequester(buttons[1]).nudge(first = false, last = !toCome),
                    onFocused = {
                        if (it) {
                            top = true
                            bar = false
                            button = 1
                        }
                    })
                if (toCome) {
                    ActionPill(stringResource(if (reminded) R.string.live_unremind else R.string.live_remind), Icons.bell,
                        onClick = { onRemind(channel, focused) },
                        modifier = Modifier.focusRequester(buttons[2]).nudge(first = false, last = true),
                        onFocused = {
                            if (it) {
                                top = true
                                bar = false
                                button = 2
                            }
                        })
                }
            }
        }

        // Where the guide is, for the rail drawn at the root (the corner's clock with it): TV marked
        TopButtons(Modifier, bars, canFocus = { true },
            onPlace = { onPlace(it) },
            onFocused = {
                bar = true
                top = false
                barButton = it
            },
            onLeft = { CapsuleKeys.reach() },
            onDown = {
                if (channel != null) focusTop(button) else focusGrid()
                true
            }, current = Place.LIVE)
    }
}

/** The focus on a channel with no guide: its one block. */
private const val NO_GUIDE = Long.MIN_VALUE

/** "Hoy · lunes 7", "Mañana · martes 8": the day the ruler starts on. */
@Composable
private fun dayOf(window: Long, now: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    val zone = ZoneId.systemDefault()
    val day = Instant.ofEpochSecond(window).atZone(zone).toLocalDate()
    val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
    val named = remember(day, locale) { day.format(DateTimeFormatter.ofPattern("EEEE d", locale)) }
    return when (day) {
        today -> stringResource(R.string.live_today, named)
        today.plusDays(1) -> stringResource(R.string.live_tomorrow, named)
        else -> named.replaceFirstChar { it.uppercase() }
    }
}

/**
 * What the focus is on, as the spotlight tells a card: the live dot while it is on, the channel and where it comes from
 * in the light; its name and episode; when it is (now and how long is left,
 * or tomorrow), what kind, the bell that says the household will be told, or where an app's channel opens; its plot.
 * Each change fades over the last.
 */
@Composable
private fun GuideWords(channel: Channel, programme: Programme?, now: Long, apps: LiveApps, reminded: Boolean) {
    FadeSwap(Triple(channel, programme, reminded)) { (shownChannel, shown, told) ->
        val on = shown?.let { it.start <= now && now < it.stop } == true
        val parts = buildList {
            shown?.let { p ->
                if (on) {
                    add(stringResource(R.string.live_now_line, stringResource(R.string.left, spokenMinutes(Schedule.minutesLeft(p, now)))))
                    add(timesOf(p))
                } else add(whenOf(p, now))
                p.genre?.let { add(stringResource(it.label)) }
            }
            if (shownChannel.origin == Origin.APP) add(inAppLine(shownChannel, apps))
            else if (shown == null) add(stringResource(R.string.live_no_guide))
        }
        // On now: how far along, before when it ends
        LiveHead("${shownChannel.name} · ${sourceOf(shownChannel, apps)}", live = on,
            title = shown?.let { fullTitle(it) } ?: shownChannel.name, line = parts.joinToString("  ·  ").ifEmpty { null },
            progress = shown?.takeIf { on }?.let { Schedule.progress(it, now) }, told = told, more = shown?.plot)
    }
}

/** A programme to come: "Hoy · 21:30 – 22:30", or "Mañana · 9:00 – 9:30". */
@Composable
private fun whenOf(programme: Programme, now: Long): String {
    val zone = ZoneId.systemDefault()
    val day = Instant.ofEpochSecond(programme.start).atZone(zone).toLocalDate()
    val today: LocalDate = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
    return stringResource(if (day.isAfter(today)) R.string.live_tomorrow else R.string.live_today, timesOf(programme))
}

/**
 * The ruler: each half hour's time over its tick, on a hairline, sliding with the grid; a time whose room runs out at
 * either end fades away. The current half hour ([slot], from [base], gliding: where the focused programme starts, else
 * now) is marked quietly, in white: a line along its foot from its tick to the next, its time in the text's tone, both
 * read as they draw (the theme's light is the focus's alone).
 */
@Composable
private fun Ruler(window: Long, shift: () -> Float, base: Long, slot: Animatable<Float, *>, modifier: Modifier) {
    // The marks the ruler may show as it slides to [window]: from a ruler's width before it to two after
    val marks = remember(window) { LongArray(16) { window + (it - 5) * GuideGrid.STEP } }
    Layout(content = {
        for (mark in marks) {
            // Lit as the line reaches its half hour, dimmed as it leaves: the two cross-fade in the line's glide
            BasicText(clockOf(mark), style = RULER, maxLines = 1, color = {
                val near = 1f - abs((mark - base) - slot.value) / GuideGrid.STEP
                lerp(Look.Dark.body, Look.Dark.text, near.coerceIn(0f, 1f))
            })
        }
    }, modifier = modifier.drawBehind {
        val px = size.width / GuideGrid.SPAN
        val s = shift()
        val line = 1.5.dp.toPx()
        drawRect(Ink.rule, topLeft = Offset(0f, size.height - line), size = Size(size.width, line))
        val tick = 2.dp.toPx()
        val tall = 14.dp.toPx()
        for (i in marks.indices) {
            val x = ((marks[i] - base) - s) * px
            if (x >= 0f && x <= size.width) drawRect(Ink.track, topLeft = Offset(x - tick / 2, size.height - tall), size = Size(tick, tall))
        }
        // The current half hour's line, over the hairline, cut where the ruler ends
        val lit = EDGE_LINE.dp.toPx()
        val from = ((slot.value - s) * px).coerceAtLeast(0f)
        val until = ((slot.value + GuideGrid.STEP - s) * px).coerceAtMost(size.width)
        if (until > from) drawRect(Ink.high, topLeft = Offset(from, size.height - lit), size = Size(until - from, lit))
    }) { measurables, _ ->
        val s = shift()
        val px = GRID_W.dp.toPx() / GuideGrid.SPAN
        val width = GRID_W.dp.roundToPx()
        val gap = 10.dp.toPx()
        val fade = 40.dp.toPx()
        val placed = measurables.mapIndexedNotNull { i, measurable ->
            val x = ((marks[i] - base) - s) * px + gap
            if (x < -fade || x > width) null else measurable.measure(Constraints()) to x
        }
        layout(width, RULER_H.dp.roundToPx()) {
            placed.forEach { (placeable, x) ->
                // Faded where it nears either end: the grid's left edge, past the tick, and the right gutter
                val room = minOf(x - gap + fade, width - x - placeable.width)
                val shown = (room / fade).coerceIn(0f, 1f)
                if (shown > 0f) placeable.placeWithLayer(x.roundToInt(), 0) {
                    alpha = shown
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
            }
        }
    }
}

/**
 * The line of now: a translucent red from the ruler's line, where its dot sits whole, down behind the rows, drawn before
 * them so no title is ever crossed.
 */
@Composable
private fun NowLine(shift: () -> Float, base: Long, now: Long) {
    Spacer(Modifier.fillMaxSize().drawBehind {
        val x = GRID_X.dp.toPx() + ((now - base) - shift()) * GRID_W.dp.toPx() / GuideGrid.SPAN
        if (x < GRID_X.dp.toPx() || x > (GRID_X + GRID_W).dp.toPx()) return@drawBehind
        val width = 4.dp.toPx()
        val top = AXIS_Y.dp.toPx()
        val bottom = (ROWS_FOOT + 6).dp.toPx()
        drawRect(NOW_LINE, topLeft = Offset(x - width / 2, top), size = Size(width, bottom - top))
        drawCircle(Cinema.live, 7.dp.toPx(), Offset(x, top))
    })
}

/**
 * A channel's row: its cell (its mark, name and where it comes from, a heart before a favourite's name), the current
 * channel's ([marked], the focus's row) lighter with the light's full line down its left, as a list's chosen row; then its
 * programmes, each as wide as it lasts on the ruler, the one on now a little lighter, the focused one lifted over the light.
 * A channel with no guide has one block: "En directo", or where it opens.
 */
@Composable
private fun GuideRow(channel: Channel, programmes: List<Programme>, window: Long, base: Long, shift: () -> Float, now: Long,
                     focusedStart: Long?, marked: Boolean, favourite: Boolean, apps: LiveApps, reminded: (Programme) -> Boolean,
                     modifier: Modifier) {
    // The line comes and goes in the focus's time as the focus changes channel, read as it draws
    val chosen = cinemaFocus(marked)
    Box(modifier.fillMaxWidth().height(ROW_H.dp)) {
        // The channel, the kit's list row standing still on the sheet's glass (ListRowFace: the focus is in its
        // programmes): its mark first, its name, a favourite's heart after it; the programmes' quiet fill under it, and
        // the chosen frame over it while the focus is in its row. Where it comes from is told at the head, as it is focused.
        ListRowFace(shortName(channel), 0f, Modifier
            .offset(GUTTER.dp, 0.dp)
            .width(CHANNEL_W.dp)
            .drawBehind { drawRoundRect(REST_FILL, cornerRadius = CornerRadius(GLASS_RADIUS.dp.toPx())) }
            .drawWithContent {
                drawContent()
                chosenFrame(GLASS_RADIUS.dp.toPx(), chosen.value)
            }, glass = false,
            leading = { ChannelMark(channel, apps, side = CELL_MARK, radius = GLASS_RADIUS) },
            trailing = if (favourite) ({ Icon(Icons.heartFull, Cinema.text, CELL_HEART.dp) }) else null)
        // What may show as the ruler slides: from a ruler's width before it to two after
        val near = remember(programmes, window) { Schedule.window(programmes, window - GuideGrid.SPAN, window + 2 * GuideGrid.SPAN) }
        val none = near.isEmpty()
        val label = if (channel.origin == Origin.APP) inAppLine(channel, apps) else stringResource(R.string.live_no_guide)
        val blocks = if (none) listOf(Programme(window - GuideGrid.SPAN, window + 3 * GuideGrid.SPAN, label)) else near
        val lit = when {
            focusedStart == null -> -1
            none -> if (focusedStart == NO_GUIDE) 0 else -1
            else -> blocks.indexOfFirst { it.start == focusedStart }
        }
        Layout(content = {
            blocks.forEachIndexed { i, programme ->
                key(programme.start) {
                    val visible = minOf(programme.stop, window + GuideGrid.SPAN) - maxOf(programme.start, window)
                    val onNow = !none && programme.start <= now && now < programme.stop
                    GuideBlock(programme, focused = i == lit, onNow = onNow,
                        narrow = visible * GRID_W / GuideGrid.SPAN < NARROW, times = !none,
                        bell = !none && programme.start > now && reminded(programme),
                        // From the block's left edge, where it is cut by the ruler's start, to now: the seconds gone
                        elapsed = { if (onNow) (now - base) - maxOf((programme.start - base).toFloat(), shift()) else 0f })
                }
            }
        }, modifier = Modifier.offset(GRID_X.dp, 0.dp)) { measurables, _ ->
            val s = shift()
            val px = GRID_W.dp.toPx() / GuideGrid.SPAN
            val gap = BLOCK_GAP.dp.toPx()
            val height = ROW_H.dp.roundToPx()
            val placed = measurables.mapIndexedNotNull { i, measurable ->
                val programme = blocks[i]
                val from = maxOf((programme.start - base).toFloat(), s)
                val until = minOf((programme.stop - base).toFloat(), s + GuideGrid.SPAN)
                val width = (until - from) * px - if ((programme.stop - base) < s + GuideGrid.SPAN) gap else 0f
                if (width < 1f) null
                else Triple(measurable.measure(Constraints.fixed(width.roundToInt(), height)), ((from - s) * px).roundToInt(), i)
            }
            layout(GRID_W.dp.roundToPx(), height) {
                // The focused one over its neighbours, its glass a little outside its edge
                placed.forEach { (placeable, x, i) -> placeable.place(x, 0, zIndex = if (i == lit) 1f else 0f) }
            }
        }
    }
}

/**
 * A programme's block: the kit's quiet fill, the one on now a little whiter where it is gone ([elapsed], in seconds from
 * the block's left edge); focused, the kit's lit frame, grown only as far as the grid's gaps allow (Grow.within); one the
 * household asked to be told of, its bell before its times. Too narrow for a title, it stays empty.
 */
@Composable
private fun GuideBlock(programme: Programme, focused: Boolean, onNow: Boolean, narrow: Boolean, times: Boolean, bell: Boolean,
                       elapsed: () -> Float) {
    val p = cinemaFocus(focused)
    Box(Modifier
        .fillMaxSize()
        .graphicsLayer {
            val q = p.value
            // The grid's gaps are tighter than a piece's growth: the kit's growth within them, the lit frame saying the rest
            if (q > .01f) focusRise(q, Grow.PIECE, side = Grow.PIECE.within(BLOCK_GAP))
        }
        .drawBehind {
            val q = p.value
            val radius = GLASS_RADIUS.dp.toPx()
            if (q < .99f) {
                val corner = CornerRadius(radius)
                // The part gone and the part to come side by side, never one over the other: the focus glass stays the
                // lightest fill of the grid
                val gone = if (onNow) (elapsed() * GRID_W.dp.toPx() / GuideGrid.SPAN).coerceIn(0f, size.width) else 0f
                if (gone > 0f) clipRect(right = gone) { drawRoundRect(Ink.edge, cornerRadius = corner, alpha = 1f - q) }
                if (gone < size.width) clipRect(left = gone) { drawRoundRect(REST_FILL, cornerRadius = corner, alpha = 1f - q) }
            }
            cinemaGlass(radius, q)
        }
        .padding(horizontal = BLOCK_PAD.dp), contentAlignment = Alignment.CenterStart) {
        if (!narrow) Column {
            BasicText(fullTitle(programme), style = BLOCK_NAME, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // Its times (how long is left is told above, in the focused programme's words)
            if (times) {
                Row(Modifier.padding(top = BLOCK_LINE_GAP.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (bell) {
                        Icon(Icons.bell, Cinema.text, BLOCK_BELL.dp)
                        Spacer(Modifier.width(PageGrid.LINE_GAP.dp))
                    }
                    BasicText(timesOf(programme), style = BLOCK_TIMES, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
