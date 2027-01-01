package com.nocte.tv.ui

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nocte.tv.Out
import com.nocte.tv.R
import com.nocte.tv.NocteApp
import com.nocte.tv.jellyfin.Title
import com.nocte.tv.live.Channel
import com.nocte.tv.live.EpisodeReminder
import com.nocte.tv.live.LiveChannels
import com.nocte.tv.live.LiveKeeper
import com.nocte.tv.live.Programme
import com.nocte.tv.live.ProgrammeReminder
import com.nocte.tv.live.Reminder
import com.nocte.tv.live.ReminderTexts
import com.nocte.tv.live.Reminders
import com.nocte.tv.notices.NoticeRules
import com.nocte.tv.notices.Notices
import com.nocte.tv.ui.look.Board
import com.nocte.tv.ui.look.Motion
import com.nocte.tv.ui.look.NoticeArt
import com.nocte.tv.ui.look.NoticeCard
import com.nocte.tv.ui.look.PageGrid
import com.nocte.tv.ui.look.SEPARATOR
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.model.serializer.toUUID
import com.nocte.tv.ui.look.bumps
import com.nocte.tv.ui.look.edgeBumps

/** With no key the notice goes by itself after this. */
private const val HOLD_MS = 30_000L

/**
 * Nocte's notices of the household's reminders (live/ReminderAlarms.kt), over whatever shows, the player too: the first
 * one waiting, in a window of its own that takes the keys while it shows, so the screen under it keeps its focus where it
 * was. It tells Reminders whether Nocte is in front, as its activity starts and stops. A programme of the channel already
 * playing is not told ([watching]: the live player's channel). Over what plays alone: over a page or the desktop the status
 * corner tells it ([corner]; notices/Notices.kt), never both.
 */
@Composable
internal fun ReminderHost(watching: () -> String?, corner: Boolean = false, onWatch: (Reminder) -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val app = context.applicationContext
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> Reminders.inFront(app, true)
                Lifecycle.Event.ON_STOP -> Reminders.inFront(app, false)
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val notice = Reminders.notices.firstOrNull() ?: return
    if (notice is ProgrammeReminder && watching() == notice.channel) {
        LaunchedEffect(notice) { Reminders.dismissed(notice) }
        return
    }
    if (corner) {
        LaunchedEffect(notice) {
            Notices.offer(context, NoticeRules.due(notice, System.currentTimeMillis() / 1000))
            Reminders.dismissed(notice)
        }
        return
    }
    key(notice.id) {
        Popup(properties = PopupProperties(focusable = true, dismissOnBackPress = false, dismissOnClickOutside = false,
            clippingEnabled = false), onDismissRequest = { Reminders.dismissed(notice) }) {
            Board {
                // Its own window: its own root bumps the notice where an arrow goes nowhere (ui/look/Bump.kt)
                Box(Modifier.edgeBumps()) {
                    ReminderCard(notice,
                        onWatch = {
                            Reminders.dismissed(notice)
                            onWatch(notice)
                        },
                        onLater = { Reminders.dismissed(notice) })
                }
            }
        }
    }
}

/**
 * A reminder told in Nocte: the kit's notice ([NoticeCard], Brisa's board 22) at the screen's bottom right, where the page's
 * margins end, over the pages as over the player: its picture whole in its own shape (the programme's, the series'; else its
 * channel's face; else the bell), "EMPIEZA AHORA · LA 2" or "YA ESTÁ EN NOCTE" in the accent's capitals over its name, when
 * it is on or which episode, and its two keys. OK watches it ([onWatch]), from a press made while it shows (one held as it
 * came was the screen's under it); Back, or half a minute without a key, lets it go ([onLater]). It fades in rising a
 * little; it has the focus, so an arrow bumps it and moves nothing under it.
 */
@Composable
internal fun ReminderCard(reminder: Reminder, onWatch: () -> Unit, onLater: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val first = remember { FocusRequester() }
    val appear = remember { Animatable(0f) }
    var leaving by remember { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    var keys by remember { mutableIntStateOf(0) }
    fun leave(then: () -> Unit) {
        if (leaving) return
        leaving = true
        scope.launch {
            appear.animateTo(0f, Motion.fade())
            then()
        }
    }
    LaunchedEffect(Unit) {
        launch { appear.animateTo(1f, Motion.fade()) }
        awaitFrame()
        runCatching { first.requestFocus() }
    }
    LaunchedEffect(keys) {
        delay(HOLD_MS)
        leave(onLater)
    }
    val eyebrow = when (reminder) {
        is ProgrammeReminder -> stringResource(R.string.reminder_now) + SEPARATOR + reminder.channelName
        is EpisodeReminder -> stringResource(R.string.reminder_in_nocte)
    }
    val heading = when (reminder) {
        is ProgrammeReminder -> reminder.title
        is EpisodeReminder -> reminder.name
    }
    val line = when (reminder) {
        is ProgrammeReminder -> listOfNotNull(ReminderTexts.times(reminder.start, reminder.stop), reminder.subtitle)
            .joinToString(SEPARATOR)
        is EpisodeReminder -> ReminderTexts.line(context, reminder)
    }
    val art = remember(reminder) {
        when (reminder) {
            is ProgrammeReminder -> reminder.art
            is EpisodeReminder -> reminder.art
        }
    }
    val channel = remember(reminder) { (reminder as? ProgrammeReminder)?.let { LiveKeeper.find(it.channel) } }
    val shape = if (art != null) shapeOf(art) else NoticeArt.STILL.takeIf { channel != null }
    Box(Modifier
        .fillMaxSize()
        .onPreviewKeyEvent { event ->
            val down = event.type == KeyEventType.KeyDown
            if (down) keys++
            when {
                leaving -> true
                event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter -> {
                    if (down && event.nativeKeyEvent.repeatCount == 0) pressed = true
                    else if (!down && pressed) leave(onWatch)
                    true
                }
                down && event.key == Key.Back -> {
                    leave(onLater)
                    true
                }
                else -> false
            }
        }) {
        NoticeCard(eyebrow, heading, line, stringResource(R.string.reminder_keys), Modifier
            .align(Alignment.BottomEnd)
            .padding(end = PageGrid.RIGHT.dp, bottom = PageGrid.BOTTOM.dp)
            .graphicsLayer {
                alpha = appear.value
                translationY = PageGrid.RISE.dp.toPx() * Motion.moves * (1f - appear.value)
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .bumps()
            .focusRequester(first)
            .focusable(), shape = shape) {
            val side = shape ?: return@NoticeCard
            if (art != null) Picture(artAt(art, side.w, side.h), side.w, side.h, Modifier.matchParentSize())
            else channel?.let { ChannelArt(it, null as Programme?, side.w, side.h, Modifier.matchParentSize()) }
        }
    }
}

/** The shape a picture's own address asks for: a poster stands ([NoticeArt.POSTER]), a still or a backdrop lies. */
private fun shapeOf(art: String): NoticeArt {
    fun side(name: String) = Regex("$name=(\\d+)").find(art)?.groupValues?.get(1)?.toIntOrNull()
    val (w, h) = (side("fillWidth") ?: return NoticeArt.STILL) to (side("fillHeight") ?: return NoticeArt.STILL)
    return if (h > w) NoticeArt.POSTER else NoticeArt.STILL
}

/** A reminder's channel as En directo offers it now: the lineup's, the library's, or an app's while its app is on the TV. */
internal suspend fun reminderChannel(context: Context, key: String): Channel? {
    val app = context.applicationContext
    LiveKeeper.load(app)
    LiveKeeper.find(key)?.let { return it }
    val apps = LiveApps.last ?: withContext(Dispatchers.IO) { LiveApps.read(app) }
    return LiveChannels.offered(LiveKeeper.lineup, apps.labels).firstOrNull { it.key == key }
}

/** What Ver ahora plays of a series that came: the household's next episode of it (as its page's button), null unknown. */
internal suspend fun reminderEpisode(context: Context, seriesId: String): Title? {
    val server = NocteApp.of(context).server() ?: return null
    val id = runCatching { seriesId.toUUID() }.getOrNull() ?: return null
    return try {
        withContext(Dispatchers.IO) { server.episodeToPlay(id) }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failed: Exception) {
        Out.failure("reminders: the series' next episode not read", failed)
        null
    }
}
